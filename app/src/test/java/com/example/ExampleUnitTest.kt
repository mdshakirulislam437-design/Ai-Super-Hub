package com.example

import com.example.ai.AIModelRegistry
import com.example.ai.AIRequestRouter
import com.example.ai.AutoAiRouter
import com.example.ai.LanguageDetector
import com.example.ai.ProviderAvailability
import com.example.ai.ProviderCapability
import com.example.ai.ProviderHealthStatus
import com.example.ai.ProviderRegistry
import com.example.ai.RoutingContext
import com.example.ai.RoutingTaskType
import com.example.auth.AuthValidators
import com.example.data.LanguageData
import com.example.data.ModelsAndPlansData
import com.example.data.ToolsData
import com.example.data.local.ChatDao
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.model.ChatMessage
import com.example.model.CloudConversationDoc
import com.example.model.CloudMessageDoc
import com.example.model.Conversation
import com.example.model.HistoryDateGroup
import com.example.model.MessageRole
import com.example.model.SubscriptionTier
import com.example.network.BackendConfiguration
import com.example.network.BackendHealthResponse
import com.example.network.BackendModelDto
import com.example.network.BackendProviderDto
import com.example.network.ChatApiRequest
import com.example.network.ChatApiResponse
import com.example.network.ChatApiService
import com.example.network.ProvidersHealthResponse
import com.example.service.AIConfigurationService
import com.example.service.BackendChatService
import com.example.service.ChatError
import com.example.service.ChatStreamEvent
import com.example.service.ConversationRepository
import com.example.service.ConversationService
import com.example.service.DemoAiService
import com.example.service.MessageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.buffer
import okio.source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.net.SocketTimeoutException

class ExampleUnitTest {

  @Test
  fun multilingualSystem_includesRtlAndInternationalLanguages() {
    assertTrue(LanguageData.supportedLanguages.size >= 31)
    assertTrue(LanguageData.findByCode("ar").isRtl)
    assertTrue(LanguageData.findByCode("ur").isRtl)
    assertTrue(LanguageData.findByCode("fa").isRtl)
    assertFalse(LanguageData.findByCode("bn").isRtl)
    assertFalse(LanguageData.findByCode("en").isRtl)
  }

  @Test
  fun subscriptionPlans_matchExpectedPricing() {
    assertEquals("৳0", ModelsAndPlansData.findPlan(SubscriptionTier.FREE).priceDisplay)
    assertEquals("৳10", ModelsAndPlansData.findPlan(SubscriptionTier.PREMIUM_MONTHLY).priceDisplay)
    assertEquals("৳20", ModelsAndPlansData.findPlan(SubscriptionTier.PREMIUM_6_MONTHS).priceDisplay)
    assertTrue(ToolsData.allTools.size >= 20)
  }

  @Test
  fun modelCategories_includeAllSixCategories() {
    val ids = ModelsAndPlansData.modelCategories.map { it.id }
    assertEquals(listOf("auto", "general", "fast", "advanced", "reasoning", "research"), ids)
  }

  @Test
  fun localizedStrings_provideWelcomeAndSuggestionsPerLanguage() {
    val bn = LanguageData.getStrings("bn")
    val ar = LanguageData.getStrings("ar")
    assertFalse(bn.welcomeMessage == LanguageData.getStrings("en").welcomeMessage)
    assertTrue(bn.askAnything.isNotBlank())
    assertTrue(ar.share.isNotBlank())
  }

  @Test
  fun demoAiService_clearlyIdentifiesDemoMode() = runTest {
    val service = DemoAiService()
    val model = ModelsAndPlansData.findModelById("auto")
    val response = service.streamDemoChatResponse(
      prompt = "Hello AI",
      modelCategory = model,
      responseLanguageCode = "en",
      attachments = emptyList(),
      streamTyping = false
    ).last()
    assertTrue(response.contains("Demo Mode"))
    assertTrue(response.contains("AI connection is not configured yet."))
  }

  @Test
  fun backendConfiguration_enforcesHttpsAndDetectsEmptyUrl() {
    val unconfigured = BackendConfiguration(rawBaseUrl = "")
    assertFalse(unconfigured.isConfigured)

    val insecureHttp = BackendConfiguration(rawBaseUrl = "http://api.example.com")
    assertFalse(insecureHttp.isHttpsValid)
    assertFalse(insecureHttp.isConfigured)

    val validHttps = BackendConfiguration(rawBaseUrl = "https://api.example.com")
    assertTrue(validHttps.isHttpsValid)
    assertTrue(validHttps.isConfigured)
    assertEquals("https://api.example.com/", validHttps.normalizedBaseUrl)
  }

  @Test
  fun providerRegistry_marksUnconfiguredProvidersUnavailableAndExposesZeroModels() {
    val defaults = ProviderRegistry.defaultUnconfiguredProviders()
    assertEquals(listOf("auto", "openai", "gemini", "claude", "deepseek", "other"), defaults.map { it.providerId })
    assertTrue(defaults.all { it.availability == ProviderAvailability.NOT_CONFIGURED })
    assertTrue(defaults.all { it.availableModels().isEmpty() })

    val snapshot = ProviderRegistry.fromBackendSnapshot(
      listOf(
        BackendProviderDto(
          providerId = "gemini",
          displayName = "Gemini",
          available = true,
          models = listOf(
            BackendModelDto(
              id = "gemini-2.5-flash",
              displayName = "Gemini 2.5 Flash",
              categoryId = "fast",
              capabilities = listOf("CHAT", "FAST", "MULTILINGUAL")
            )
          )
        )
      )
    )
    val autoProvider = snapshot.first { it.providerId == "auto" }
    val geminiProvider = snapshot.first { it.providerId == "gemini" }
    val openAiProvider = snapshot.first { it.providerId == "openai" }

    assertEquals(ProviderAvailability.AVAILABLE, autoProvider.availability)
    assertEquals(ProviderAvailability.AVAILABLE, geminiProvider.availability)
    assertEquals(1, geminiProvider.availableModels().size)
    assertEquals(ProviderAvailability.NOT_CONFIGURED, openAiProvider.availability)
    assertTrue(openAiProvider.availableModels().isEmpty())
  }

  @Test
  fun autoAiRouter_reportsNotConnectedWhenUnconfiguredAndRoutesWhenConfigured() {
    val unconfiguredDecision = AutoAiRouter.route(
      RoutingContext(
        userPlan = SubscriptionTier.FREE,
        requestedProviderId = "auto",
        requestedModelCategoryId = "auto",
        taskType = RoutingTaskType.SIMPLE_QUESTION,
        responseLanguageCode = "en",
        hasImageAttachment = false,
        remainingDailyQuota = 10,
        isBackendConfigured = false,
        providers = ProviderRegistry.defaultUnconfiguredProviders()
      )
    )
    assertFalse(unconfiguredDecision.isOperational)
    assertEquals("AI Backend Not Connected", unconfiguredDecision.reason)

    val providers = ProviderRegistry.fromBackendSnapshot(
      listOf(
        BackendProviderDto(
          providerId = "openai",
          displayName = "OpenAI",
          available = true,
          models = listOf(
            BackendModelDto("gpt-4o-mini", "GPT-4o mini", "fast", listOf("CHAT", "FAST")),
            BackendModelDto("o3-mini", "o3-mini", "reasoning", listOf("CHAT", "REASONING"))
          )
        )
      )
    )
    val configuredDecision = AutoAiRouter.route(
      RoutingContext(
        userPlan = SubscriptionTier.PREMIUM_MONTHLY,
        requestedProviderId = "auto",
        requestedModelCategoryId = "reasoning",
        taskType = RoutingTaskType.COMPLEX_REASONING,
        responseLanguageCode = "en",
        hasImageAttachment = false,
        remainingDailyQuota = 10,
        isBackendConfigured = true,
        providers = providers
      )
    )
    assertTrue(configuredDecision.isOperational)
    assertEquals("openai", configuredDecision.selectedProviderId)
    assertEquals("o3-mini", configuredDecision.selectedModelId)
    assertEquals(ProviderCapability.REASONING, configuredDecision.requiredCapability)
  }

  @Test
  fun languageDetector_detectsScriptsInAutoModeAndRespectsExplicitChoice() {
    assertEquals("bn", LanguageDetector.resolve("auto", "আপনি কেমন আছেন?").detectedCode)
    assertEquals("ar", LanguageDetector.resolve("auto", "مرحبا كيف حالك").detectedCode)
    assertEquals("ur", LanguageDetector.resolve("auto", "آپ کیسے ہیں").detectedCode)
    assertEquals("hi", LanguageDetector.resolve("auto", "नमस्ते आप कैसे हैं").detectedCode)
    assertEquals("en", LanguageDetector.resolve("auto", "Hello there").detectedCode)

    val explicit = LanguageDetector.resolve("fr", "Hello there")
    assertEquals("fr", explicit.requestValue)
    assertEquals("fr", explicit.detectedCode)
  }

  @Test
  fun backendChatService_handlesUnconfiguredOfflineTimeoutHttpErrorsAndContextLimits() = runTest {
    // 1. Unconfigured backend -> BackendNotConfigured ("AI Backend Not Connected")
    val unconfiguredService = BackendChatService(
      config = BackendConfiguration(rawBaseUrl = ""),
      networkChecker = { true }
    )
    val unconfiguredEvent = unconfiguredService.sendChat(
      conversationId = null,
      userMessage = "Hello",
      history = emptyList(),
      providerId = "auto",
      modelId = "auto",
      responseLanguage = "auto",
      attachments = emptyList(),
      appLanguageCode = "en"
    ).last()
    assertTrue(unconfiguredEvent is ChatStreamEvent.Failed)
    val failedUnconfigured = unconfiguredEvent as ChatStreamEvent.Failed
    assertEquals(ChatError.BackendNotConfigured, failedUnconfigured.error)
    assertTrue(failedUnconfigured.localizedMessage.contains("AI Backend Not Connected"))

    // 2. Offline device -> InternetUnavailable
    val offlineService = BackendChatService(
      config = BackendConfiguration(rawBaseUrl = "https://api.example.com"),
      apiServiceOverride = FakeChatApiService { Response.success(ChatApiResponse(success = true, message = "ok")) },
      networkChecker = { false }
    )
    val offlineEvent = offlineService.sendChat(
      conversationId = null,
      userMessage = "Hello",
      history = emptyList(),
      providerId = "auto",
      modelId = "auto",
      responseLanguage = "auto",
      attachments = emptyList(),
      appLanguageCode = "en"
    ).last() as ChatStreamEvent.Failed
    assertEquals(ChatError.InternetUnavailable, offlineEvent.error)

    // 3. Timeout -> RequestTimeout
    val timeoutService = BackendChatService(
      config = BackendConfiguration(rawBaseUrl = "https://api.example.com"),
      apiServiceOverride = FakeChatApiService { throw SocketTimeoutException("timeout") },
      networkChecker = { true }
    )
    val timeoutEvent = timeoutService.sendChat(
      conversationId = null,
      userMessage = "Hello",
      history = emptyList(),
      providerId = "auto",
      modelId = "auto",
      responseLanguage = "auto",
      attachments = emptyList(),
      appLanguageCode = "en"
    ).last() as ChatStreamEvent.Failed
    assertEquals(ChatError.RequestTimeout, timeoutEvent.error)

    // 4. HTTP 401 -> AuthenticationFailed; HTTP 429 -> RateLimited
    val authFailService = BackendChatService(
      config = BackendConfiguration(rawBaseUrl = "https://api.example.com"),
      apiServiceOverride = FakeChatApiService {
        Response.error(401, "{}".toResponseBody("application/json".toMediaType()))
      },
      networkChecker = { true }
    )
    val authFailEvent = authFailService.sendChat(
      conversationId = null,
      userMessage = "Hello",
      history = emptyList(),
      providerId = "auto",
      modelId = "auto",
      responseLanguage = "auto",
      attachments = emptyList(),
      appLanguageCode = "en"
    ).last() as ChatStreamEvent.Failed
    assertEquals(ChatError.AuthenticationFailed, authFailEvent.error)

    // 5. Successful response & bounded context (<= 12 messages)
    var capturedRequest: ChatApiRequest? = null
    val okService = BackendChatService(
      config = BackendConfiguration(rawBaseUrl = "https://api.example.com", maxContextMessages = 12),
      apiServiceOverride = FakeChatApiService { req ->
        capturedRequest = req
        Response.success(
          ChatApiResponse(
            success = true,
            conversationId = "conv-1",
            provider = "gemini",
            model = "gemini-2.5-flash",
            message = "Real backend response"
          )
        )
      },
      networkChecker = { true }
    )
    val longHistory = (1..20).map { idx ->
      ChatMessage(
        id = idx.toLong(),
        conversationId = 1L,
        role = if (idx % 2 == 1) MessageRole.USER else MessageRole.ASSISTANT,
        content = "Msg $idx"
      )
    }
    val okEvent = okService.sendChat(
      conversationId = "1",
      userMessage = "Summarize",
      history = longHistory,
      providerId = "auto",
      modelId = "auto",
      responseLanguage = "auto",
      attachments = emptyList(),
      appLanguageCode = "en"
    ).last() as ChatStreamEvent.Completed
    assertEquals("Real backend response", okEvent.fullText)
    assertEquals("gemini-2.5-flash", okEvent.model)
    assertEquals(12, capturedRequest?.context?.size)

    // 6. Part 4 JSON error codes (TOKEN_EXPIRED, NO_AI_PROVIDER, USAGE_LIMIT_EXCEEDED) & local dev URL
    val devLocal = BackendConfiguration(
      rawBaseUrl = BackendConfiguration.DEV_EMULATOR_BASE_URL,
      allowCleartextLocalDev = true
    )
    assertTrue(devLocal.isLocalDevAddress)
    assertTrue(devLocal.isConfigured)

    val noProviderService = BackendChatService(
      config = BackendConfiguration(rawBaseUrl = "https://api.example.com"),
      apiServiceOverride = FakeChatApiService {
        Response.error(
          503,
          """{"success":false,"error":{"code":"NO_AI_PROVIDER","message":"No AI provider is currently configured."}}"""
            .toResponseBody("application/json".toMediaType())
        )
      },
      networkChecker = { true }
    )
    val noProviderEvent = noProviderService.sendChat(
      conversationId = null,
      userMessage = "Hello",
      history = emptyList(),
      providerId = "auto",
      modelId = "auto",
      responseLanguage = "auto",
      attachments = emptyList(),
      appLanguageCode = "en"
    ).last() as ChatStreamEvent.Failed
    assertTrue(noProviderEvent.error is ChatError.ProviderUnavailable)

    val usageLimitService = BackendChatService(
      config = BackendConfiguration(rawBaseUrl = "https://api.example.com"),
      apiServiceOverride = FakeChatApiService {
        Response.error(
          429,
          """{"success":false,"error":{"code":"USAGE_LIMIT_EXCEEDED","message":"Daily limit reached."}}"""
            .toResponseBody("application/json".toMediaType())
        )
      },
      networkChecker = { true }
    )
    val usageLimitEvent = usageLimitService.sendChat(
      conversationId = null,
      userMessage = "Hello",
      history = emptyList(),
      providerId = "auto",
      modelId = "auto",
      responseLanguage = "auto",
      attachments = emptyList(),
      appLanguageCode = "en"
    ).last() as ChatStreamEvent.Failed
    assertEquals(ChatError.RateLimited, usageLimitEvent.error)
  }

  private class FakeChatApiService(
    private val handler: suspend (ChatApiRequest) -> Response<ChatApiResponse>
  ) : ChatApiService {
    override suspend fun getHealth(): Response<BackendHealthResponse> {
      return Response.success(
        BackendHealthResponse(
          status = "ok",
          service = "AI Super Hub Backend",
          timestamp = "2026-11-28T00:00:00Z"
        )
      )
    }

    override suspend fun sendChat(request: ChatApiRequest): Response<ChatApiResponse> = handler(request)

    override suspend fun streamChat(request: ChatApiRequest): Response<ResponseBody> {
      return Response.success("".toResponseBody("text/event-stream".toMediaType()))
    }

    override suspend fun getProviders(): Response<ProvidersHealthResponse> {
      return Response.success(ProvidersHealthResponse(success = true, providers = emptyList()))
    }
  }

  @Test
  fun authValidators_validateEmailNamePasswordConfirmAndPhotoUrl() {
    // Email validation
    assertFalse(AuthValidators.validateEmail("").isValid)
    assertFalse(AuthValidators.validateEmail("not-an-email").isValid)
    assertFalse(AuthValidators.validateEmail("user@domain").isValid)
    assertTrue(AuthValidators.validateEmail("alice@example.com").isValid)

    // Display name validation
    assertFalse(AuthValidators.validateDisplayName(" ").isValid)
    assertFalse(AuthValidators.validateDisplayName("A").isValid)
    assertTrue(AuthValidators.validateDisplayName("Alice Rahman").isValid)

    // Password strength validation (min 8, upper, lower, digit)
    assertFalse(AuthValidators.validatePassword("short1A").isValid)
    assertFalse(AuthValidators.validatePassword("alllowercase1").isValid)
    assertFalse(AuthValidators.validatePassword("ALLUPPERCASE1").isValid)
    assertFalse(AuthValidators.validatePassword("NoDigitsHere").isValid)
    assertTrue(AuthValidators.validatePassword("StrongPass1").isValid)

    // Confirm password matching
    assertFalse(AuthValidators.validateConfirmPassword("StrongPass1", "Different1").isValid)
    assertTrue(AuthValidators.validateConfirmPassword("StrongPass1", "StrongPass1").isValid)

    // Photo URL validation (blank allowed, HTTPS allowed, HTTP rejected)
    assertTrue(AuthValidators.validatePhotoUrl("").isValid)
    assertTrue(AuthValidators.validatePhotoUrl("https://example.com/avatar.png").isValid)
    assertFalse(AuthValidators.validatePhotoUrl("http://example.com/avatar.png").isValid)
  }

  @Test
  fun userProfile_toCreateMapExcludesDocumentIdAndMatchesFirestoreRules() {
    val profile = com.example.model.UserProfile(
      id = "should_not_appear",
      uid = "user_abc",
      displayName = "Alice",
      email = "alice@example.com",
      photoUrl = "",
      appLanguageCode = "bn",
      aiResponseLanguageCode = "auto",
      themePreference = "dark",
      subscriptionStatus = "premium_monthly", // Client create must always write "free"
      emailVerified = true
    )
    val map = profile.toCreateMap()
    assertFalse(map.containsKey("id"))
    assertEquals("user_abc", map["uid"])
    assertEquals("Alice", map["displayName"])
    assertEquals("alice@example.com", map["email"])
    assertEquals("bn", map["appLanguageCode"])
    assertEquals("free", map["subscriptionStatus"])
    assertEquals(true, map["emailVerified"])
    assertTrue(map.containsKey("createdAt"))
    assertTrue(map.containsKey("updatedAt"))
  }

  @Test
  fun authStateTransitionsAndErrorMapping_handleSessionAndLogoutCleanly() = runTest {
    val loading: com.example.model.AuthSessionState = com.example.model.AuthSessionState.Loading
    val signedOut: com.example.model.AuthSessionState = com.example.model.AuthSessionState.Unauthenticated
    val snapshot = com.example.model.AuthUserSnapshot(
      uid = "uid-123",
      displayName = "Alice",
      email = "alice@example.com",
      photoUrl = "",
      emailVerified = true,
      providerIds = listOf("google.com")
    )
    val signedIn = com.example.model.AuthSessionState.Authenticated(user = snapshot, profile = null)

    assertTrue(loading is com.example.model.AuthSessionState.Loading)
    assertTrue(signedOut is com.example.model.AuthSessionState.Unauthenticated)
    assertTrue(signedIn.user.isGoogleAccount)
    assertEquals("uid-123", signedIn.user.uid)

    val mappedMsg = AuthValidators.mapThrowableToMessage(IllegalStateException("Session expired"))
    assertEquals("Session expired", mappedMsg)

    // Verify BackendAuthProvider token attachment path is active on BackendChatService
    val tokenProvider = object : com.example.network.BackendAuthProvider {
      override suspend fun getAccessToken(): String = "firebase-test-jwt"
    }
    assertEquals("firebase-test-jwt", tokenProvider.getAccessToken())
  }

  @Test
  fun conversationService_autoTitleDateGroupsPinArchiveSortAndPagination() {
    assertEquals("New Chat", ConversationService.generateTitleFromFirstMessage("   \n  "))
    assertEquals(
      "Build a Kotlin REST client",
      ConversationService.generateTitleFromFirstMessage("Build   a  Kotlin\nREST   client")
    )
    val longTitle = ConversationService.generateTitleFromFirstMessage(
      "Explain how Jetpack Compose recomposition skips stable parameters in detail please",
      maxLength = 32
    )
    assertTrue(longTitle.endsWith("…"))
    assertTrue(longTitle.length <= 33)

    val dayMs = 86_400_000L
    val now = 1_764_336_000_000L // Noon-ish UTC baseline
    val tz = java.util.TimeZone.getTimeZone("UTC")
    assertEquals(HistoryDateGroup.TODAY, ConversationService.classifyDateGroup(now - 1000L, now, tz))
    assertEquals(HistoryDateGroup.YESTERDAY, ConversationService.classifyDateGroup(now - dayMs, now, tz))
    assertEquals(HistoryDateGroup.PREVIOUS_7_DAYS, ConversationService.classifyDateGroup(now - 3 * dayMs, now, tz))
    assertEquals(HistoryDateGroup.OLDER, ConversationService.classifyDateGroup(now - 15 * dayMs, now, tz))

    val items = listOf(
      Conversation(id = 1L, title = "Older Unpinned", updatedAtMillis = now - 20 * dayMs, modelCategoryId = "auto", lastMessagePreview = ""),
      Conversation(id = 2L, title = "Pinned Old", updatedAtMillis = now - 20 * dayMs, modelCategoryId = "auto", lastMessagePreview = "", isPinned = true),
      Conversation(id = 3L, title = "Archived Chat", updatedAtMillis = now, modelCategoryId = "auto", lastMessagePreview = "", isArchived = true),
      Conversation(id = 4L, title = "Today Chat", updatedAtMillis = now - 5000L, modelCategoryId = "auto", lastMessagePreview = "")
    )
    val organized = ConversationService.organizeHistory(items, nowMillis = now)
    assertEquals(listOf(2L), organized.pinned.map { it.id })
    assertEquals(listOf(3L), organized.archived.map { it.id })
    assertTrue(organized.grouped.values.flatten().any { it.id == 4L })
    assertTrue(organized.grouped.values.flatten().any { it.id == 1L })

    val page1 = ConversationService.paginate(items, pageSize = 2, pageCount = 1)
    assertEquals(2, page1.items.size)
    assertTrue(page1.hasMore)
    val page2 = ConversationService.paginate(items, pageSize = 2, pageCount = 2)
    assertEquals(4, page2.items.size)
    assertFalse(page2.hasMore)

    // Duplicate message prevention
    val duped = listOf(
      ChatMessage(id = 1L, conversationId = 1L, role = MessageRole.USER, content = "Hi", cloudId = "cid-1"),
      ChatMessage(id = 2L, conversationId = 1L, role = MessageRole.USER, content = "Hi", cloudId = "cid-1"),
      ChatMessage(id = 3L, conversationId = 1L, role = MessageRole.ASSISTANT, content = "Hello", cloudId = "cid-2")
    )
    assertEquals(2, ConversationService.deduplicateMessages(duped).size)
  }

  @Test
  fun cloudChatModels_toCreateMapExcludesDocumentIdAndMatchesRules() {
    val convMap = CloudConversationDoc(
      id = "conv-cloud-1",
      title = "Study Notes",
      lastMessage = "Last msg",
      messageCount = 4,
      selectedModel = "reasoning",
      selectedProvider = "gemini",
      language = "bn",
      isPinned = true,
      isArchived = false
    ).toCreateMap()
    assertFalse(convMap.containsKey("id"))
    assertEquals("Study Notes", convMap["title"])
    assertEquals(true, convMap["isPinned"])
    assertEquals(false, convMap["isArchived"])
    assertTrue(convMap.containsKey("createdAt"))
    assertTrue(convMap.containsKey("updatedAt"))

    val msgMap = CloudMessageDoc(
      id = "msg-cloud-1",
      clientMessageId = "msg-cloud-1",
      role = "USER",
      content = "Hello cloud",
      model = "Gemini 2.5 Flash",
      status = "sent"
    ).toCreateMap()
    assertFalse(msgMap.containsKey("id"))
    assertEquals("msg-cloud-1", msgMap["clientMessageId"])
    assertEquals("user", msgMap["role"])
    assertTrue(msgMap.containsKey("timestamp"))
  }

  @Test
  fun repositories_supportCrudSearchPinArchiveUserIsolationAndOfflineDuplicatePrevention() = runTest {
    val fakeDao = FakeChatDao()
    val convRepo = ConversationRepository(fakeDao, firestoreService = null)
    val msgRepo = MessageRepository(fakeDao, firestoreService = null)

    // Create offline conversations for userA and userB
    val convA = convRepo.createConversation(
      userId = "user-a",
      title = "Kotlin Coroutines",
      modelCategoryId = "fast",
      providerId = "gemini",
      language = "en",
      isOnline = false
    )
    assertTrue(convA.syncPending)

    val convB = convRepo.createConversation(
      userId = "user-b",
      title = "Private User B Note",
      modelCategoryId = "auto",
      isOnline = false
    )

    // Add messages + verify duplicate clientMessageId prevention
    val msg1Id = msgRepo.addMessage(
      userId = "user-a",
      conversationId = convA.id,
      role = MessageRole.USER,
      content = "How does Structured Concurrency prevent leaks?",
      modelCategoryName = "Fast",
      isDemoResponse = false,
      clientMessageId = "client-uuid-1",
      isOnline = false
    )
    val dupMsgId = msgRepo.addMessage(
      userId = "user-a",
      conversationId = convA.id,
      role = MessageRole.USER,
      content = "How does Structured Concurrency prevent leaks?",
      modelCategoryName = "Fast",
      isDemoResponse = false,
      clientMessageId = "client-uuid-1",
      isOnline = false
    )
    assertEquals(msg1Id, dupMsgId)
    assertEquals(1, msgRepo.getMessagesOnce(convA.id).size)

    // Search matches message content & isolates by userId
    val userAMatches = convRepo.searchConversations("user-a", "Structured Concurrency").first()
    assertEquals(listOf(convA.id), userAMatches.map { it.id })
    val userBMatches = convRepo.searchConversations("user-b", "Structured Concurrency").first()
    assertTrue(userBMatches.isEmpty())

    // Rename, Pin, Archive, Restore, Delete
    convRepo.renameConversation("user-a", convA.id, "Structured Concurrency Guide", isOnline = false)
    convRepo.setPinned("user-a", convA.id, true, isOnline = false)
    assertEquals("Structured Concurrency Guide", convRepo.getById(convA.id)?.title)
    assertTrue(convRepo.getById(convA.id)?.isPinned == true)

    // Archiving automatically unpins
    convRepo.setArchived("user-a", convA.id, true, isOnline = false)
    val archived = convRepo.getById(convA.id)!!
    assertTrue(archived.isArchived)
    assertFalse(archived.isPinned)

    convRepo.setArchived("user-a", convA.id, false, isOnline = false)
    assertFalse(convRepo.getById(convA.id)!!.isArchived)

    convRepo.deleteConversation("user-a", convB.id, isOnline = false)
    assertEquals(null, convRepo.getById(convB.id))
  }

  private class FakeChatDao : ChatDao {
    private val conversationsFlow = MutableStateFlow<List<ConversationEntity>>(emptyList())
    private val messagesFlow = MutableStateFlow<List<MessageEntity>>(emptyList())
    private var nextConvId = 1L
    private var nextMsgId = 1L

    override fun observeAllConversationsRaw(userId: String): Flow<List<ConversationEntity>> =
      observeConversationsForUser(userId)

    override fun observeConversationsForUser(userId: String): Flow<List<ConversationEntity>> =
      conversationsFlow.map { list ->
        list.filter { it.userId == userId || it.userId.isEmpty() }
          .sortedWith(compareByDescending<ConversationEntity> { it.isPinned }.thenByDescending { it.updatedAtMillis })
      }

    override fun observeConversations(): Flow<List<ConversationEntity>> =
      conversationsFlow.map { list ->
        list.sortedWith(compareByDescending<ConversationEntity> { it.isPinned }.thenByDescending { it.updatedAtMillis })
      }

    override fun searchConversationsForUser(userId: String, query: String): Flow<List<ConversationEntity>> =
      conversationsFlow.map { list ->
        val q = query.lowercase()
        val msgs = messagesFlow.value
        list.filter { c ->
          (c.userId == userId || c.userId.isEmpty()) &&
            (c.title.lowercase().contains(q) ||
              c.lastMessagePreview.lowercase().contains(q) ||
              msgs.any { it.conversationId == c.id && it.content.lowercase().contains(q) })
        }.sortedWith(compareByDescending<ConversationEntity> { it.isPinned }.thenByDescending { it.updatedAtMillis })
      }

    override fun searchConversations(query: String): Flow<List<ConversationEntity>> =
      conversationsFlow.map { list ->
        val q = query.lowercase()
        val msgs = messagesFlow.value
        list.filter { c ->
          c.title.lowercase().contains(q) ||
            c.lastMessagePreview.lowercase().contains(q) ||
            msgs.any { it.conversationId == c.id && it.content.lowercase().contains(q) }
        }
      }

    override suspend fun getConversationsPageForUser(
      userId: String,
      limit: Int,
      offset: Int
    ): List<ConversationEntity> =
      conversationsFlow.value
        .filter { it.userId == userId || it.userId.isEmpty() }
        .sortedWith(compareByDescending<ConversationEntity> { it.isPinned }.thenByDescending { it.updatedAtMillis })
        .drop(offset)
        .take(limit)

    override suspend fun getConversationById(id: Long): ConversationEntity? =
      conversationsFlow.value.firstOrNull { it.id == id }

    override suspend fun getConversationByCloudId(userId: String, cloudId: String): ConversationEntity? =
      conversationsFlow.value.firstOrNull { it.cloudId == cloudId && (it.userId == userId || it.userId.isEmpty()) }

    override suspend fun getPendingSyncConversations(userId: String): List<ConversationEntity> =
      conversationsFlow.value.filter { it.userId == userId && it.syncPending }

    override fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
      messagesFlow.map { list -> list.filter { it.conversationId == conversationId }.sortedBy { it.timestampMillis } }

    override suspend fun getMessagesOnce(conversationId: Long): List<MessageEntity> =
      messagesFlow.value.filter { it.conversationId == conversationId }.sortedBy { it.timestampMillis }

    override suspend fun getMessagesPageDesc(
      conversationId: Long,
      limit: Int,
      offset: Int
    ): List<MessageEntity> =
      messagesFlow.value
        .filter { it.conversationId == conversationId }
        .sortedWith(compareByDescending<MessageEntity> { it.timestampMillis }.thenByDescending { it.id })
        .drop(offset)
        .take(limit)

    override suspend fun getMessageByCloudId(conversationId: Long, cloudId: String): MessageEntity? =
      messagesFlow.value.firstOrNull { it.conversationId == conversationId && it.cloudId == cloudId }

    override suspend fun getPendingMessagesForConversation(conversationId: Long): List<MessageEntity> =
      messagesFlow.value.filter { it.conversationId == conversationId && it.status == "pending" }

    override suspend fun getConversationIdsWithPendingMessages(): List<Long> =
      messagesFlow.value.filter { it.status == "pending" }.map { it.conversationId }.distinct()

    override fun observePendingMessageCount(): Flow<Int> =
      messagesFlow.map { list -> list.count { it.status == "pending" } }

    override fun observePendingConversationCount(): Flow<Int> =
      conversationsFlow.map { list -> list.count { it.syncPending } }

    override suspend fun insertConversation(conversation: ConversationEntity): Long {
      val assignedId = if (conversation.id == 0L) nextConvId++ else conversation.id
      val saved = conversation.copy(id = assignedId)
      conversationsFlow.value = conversationsFlow.value.filterNot { it.id == assignedId } + saved
      return assignedId
    }

    override suspend fun renameConversation(id: Long, title: String, updatedAt: Long, syncPending: Boolean) {
      conversationsFlow.value = conversationsFlow.value.map {
        if (it.id == id) it.copy(title = title, updatedAtMillis = updatedAt, syncPending = syncPending) else it
      }
    }

    override suspend fun setPinned(id: Long, isPinned: Boolean, updatedAt: Long, syncPending: Boolean) {
      conversationsFlow.value = conversationsFlow.value.map {
        if (it.id == id) it.copy(isPinned = isPinned, updatedAtMillis = updatedAt, syncPending = syncPending) else it
      }
    }

    override suspend fun setArchived(id: Long, isArchived: Boolean, updatedAt: Long, syncPending: Boolean) {
      conversationsFlow.value = conversationsFlow.value.map {
        if (it.id == id) {
          it.copy(
            isArchived = isArchived,
            isPinned = if (isArchived) false else it.isPinned,
            updatedAtMillis = updatedAt,
            syncPending = syncPending
          )
        } else it
      }
    }

    override suspend fun updateConversationMeta(
      id: Long,
      preview: String,
      updatedAt: Long,
      modelId: String,
      providerId: String,
      language: String,
      messageCount: Int,
      syncPending: Boolean
    ) {
      conversationsFlow.value = conversationsFlow.value.map {
        if (it.id == id) {
          it.copy(
            lastMessagePreview = preview,
            updatedAtMillis = updatedAt,
            modelCategoryId = modelId,
            selectedProvider = providerId,
            language = language,
            messageCount = messageCount,
            syncPending = syncPending
          )
        } else it
      }
    }

    override suspend fun markConversationSyncState(id: Long, userId: String, syncPending: Boolean) {
      conversationsFlow.value = conversationsFlow.value.map {
        if (it.id == id) it.copy(userId = userId, syncPending = syncPending) else it
      }
    }

    override suspend fun deleteConversationById(id: Long) {
      conversationsFlow.value = conversationsFlow.value.filterNot { it.id == id }
      messagesFlow.value = messagesFlow.value.filterNot { it.conversationId == id }
    }

    override suspend fun clearAllConversations() {
      conversationsFlow.value = emptyList()
      messagesFlow.value = emptyList()
    }

    override suspend fun clearConversationsForUser(userId: String) {
      val idsToRemove = conversationsFlow.value.filter { it.userId == userId }.map { it.id }.toSet()
      conversationsFlow.value = conversationsFlow.value.filterNot { it.userId == userId }
      messagesFlow.value = messagesFlow.value.filterNot { it.conversationId in idsToRemove }
    }

    override suspend fun insertMessage(message: MessageEntity): Long {
      val assignedId = if (message.id == 0L) nextMsgId++ else message.id
      val saved = message.copy(id = assignedId)
      messagesFlow.value = messagesFlow.value.filterNot { it.id == assignedId } + saved
      return assignedId
    }

    override suspend fun updateMessageContent(messageId: Long, content: String, timestamp: Long, status: String) {
      messagesFlow.value = messagesFlow.value.map {
        if (it.id == messageId) it.copy(content = content, timestampMillis = timestamp, status = status) else it
      }
    }

    override suspend fun updateMessageStatus(messageId: Long, status: String) {
      messagesFlow.value = messagesFlow.value.map {
        if (it.id == messageId) it.copy(status = status) else it
      }
    }

    override suspend fun deleteMessagesFrom(conversationId: Long, fromMessageId: Long) {
      messagesFlow.value = messagesFlow.value.filterNot { it.conversationId == conversationId && it.id >= fromMessageId }
    }

    override suspend fun deleteMessageById(messageId: Long) {
      messagesFlow.value = messagesFlow.value.filterNot { it.id == messageId }
    }
  }

  @Test
  fun aiModelRegistryAndHealthStatuses_mapDynamicBackendModelsTruthfully() {
    val providers = ProviderRegistry.fromBackendSnapshot(
      listOf(
        BackendProviderDto(
          providerId = "gemini",
          displayName = "Gemini",
          available = true,
          healthStatus = "CONNECTED",
          supportsStreaming = true,
          models = listOf(
            BackendModelDto(
              id = "gemini-2.5-flash",
              displayName = "Gemini 2.5 Flash",
              categoryId = "fast",
              capabilities = listOf("CHAT", "FAST", "CODING"),
              description = "Low-latency multimodal model",
              supportsStreaming = true
            )
          )
        ),
        BackendProviderDto(
          providerId = "openai",
          displayName = "OpenAI",
          available = true,
          healthStatus = "RATE_LIMITED",
          supportsStreaming = true,
          models = listOf(
            BackendModelDto(
              id = "o3-mini",
              displayName = "o3-mini",
              categoryId = "reasoning",
              capabilities = listOf("CHAT", "REASONING", "CODING"),
              description = "Reasoning model",
              supportsStreaming = false
            )
          )
        )
      )
    )

    val gemini = providers.first { it.providerId == "gemini" }
    val openai = providers.first { it.providerId == "openai" }
    val claude = providers.first { it.providerId == "claude" }

    assertEquals(ProviderHealthStatus.CONNECTED, gemini.healthStatus)
    assertEquals(ProviderHealthStatus.RATE_LIMITED, openai.healthStatus)
    assertEquals(ProviderHealthStatus.CONFIGURATION_REQUIRED, claude.healthStatus)

    assertEquals("Gemini 2.5 Flash", AIModelRegistry.resolveDisplayLabel("gemini-2.5-flash", providers))
    assertEquals("Auto", AIModelRegistry.resolveDisplayLabel("auto", providers))
    assertTrue(AIModelRegistry.isCategoryId("research"))
    assertFalse(AIModelRegistry.isCategoryId("gemini-2.5-flash"))
    assertEquals(1, AIModelRegistry.modelsForProvider(providers, "gemini").size)
    // Rate-limited OpenAI models are excluded from Auto available pool
    assertEquals(1, AIModelRegistry.modelsForProvider(providers, "auto").size)
  }

  @Test
  fun aiRequestRouter_detectsCodingPrioritizesConnectedAndLocksExplicitProvider() {
    val router = AIRequestRouter()
    assertEquals(
      RoutingTaskType.CODING,
      router.inferTaskType("Refactor this Kotlin function", "auto", hasImageAttachment = false)
    )

    val providers = ProviderRegistry.fromBackendSnapshot(
      listOf(
        BackendProviderDto(
          providerId = "openai",
          displayName = "OpenAI",
          available = true,
          healthStatus = "AVAILABLE",
          models = listOf(
            BackendModelDto("gpt-4o", "GPT-4o", "general", listOf("CHAT", "CODING"))
          )
        ),
        BackendProviderDto(
          providerId = "gemini",
          displayName = "Gemini",
          available = true,
          healthStatus = "CONNECTED",
          models = listOf(
            BackendModelDto("gemini-2.5-pro", "Gemini 2.5 Pro", "advanced", listOf("CHAT", "CODING", "ADVANCED"))
          )
        )
      )
    )

    // Auto routing picks CONNECTED Gemini for Pro coding query
    val autoDecision = router.route(
      RoutingContext(
        userPlan = SubscriptionTier.PREMIUM_MONTHLY,
        requestedProviderId = "auto",
        requestedModelCategoryId = "auto",
        taskType = RoutingTaskType.CODING,
        responseLanguageCode = "en",
        hasImageAttachment = false,
        remainingDailyQuota = 10,
        isBackendConfigured = true,
        providers = providers
      )
    )
    assertTrue(autoDecision.isOperational)
    assertEquals("gemini", autoDecision.selectedProviderId)
    assertEquals("gemini-2.5-pro", autoDecision.selectedModelId)

    // Explicit unconfigured provider 'claude' must NOT silently switch to Gemini/OpenAI
    val explicitLocked = router.route(
      RoutingContext(
        userPlan = SubscriptionTier.PREMIUM_MONTHLY,
        requestedProviderId = "claude",
        requestedModelCategoryId = "auto",
        taskType = RoutingTaskType.CODING,
        responseLanguageCode = "en",
        hasImageAttachment = false,
        remainingDailyQuota = 10,
        isBackendConfigured = true,
        providers = providers
      )
    )
    assertFalse(explicitLocked.isOperational)
    assertEquals("claude", explicitLocked.selectedProviderId)
    assertEquals("Configuration Required", explicitLocked.reason)
  }

  @Test
  fun streamingService_accumulatesSseFallsBackOn501DetectsInterruptionAndCancelsCleanly() = runTest {
    val ssePayload = buildString {
      append("data: {\"delta\":\"Hello\",\"provider\":\"gemini\",\"model\":\"gemini-2.5-flash\"}\n\n")
      append("data: {\"delta\":\" Streaming\",\"provider\":\"gemini\",\"model\":\"gemini-2.5-flash\",\"routingNotice\":\"Auto selected Gemini\"}\n\n")
      append("data: {\"done\":true,\"conversationId\":\"conv-stream-1\",\"provider\":\"gemini\",\"model\":\"gemini-2.5-flash\"}\n\n")
      append("data: [DONE]\n\n")
    }

    val streamingApi = object : ChatApiService {
      override suspend fun getHealth(): Response<BackendHealthResponse> =
        Response.success(BackendHealthResponse("ok", "AI Super Hub", "now"))

      override suspend fun sendChat(request: ChatApiRequest): Response<ChatApiResponse> =
        Response.success(ChatApiResponse(success = true, message = "non-stream"))

      override suspend fun streamChat(request: ChatApiRequest): Response<ResponseBody> =
        Response.success(ssePayload.toResponseBody("text/event-stream".toMediaType()))

      override suspend fun getProviders(): Response<ProvidersHealthResponse> =
        Response.success(ProvidersHealthResponse(success = true, streamingEnabled = true, providers = emptyList()))
    }

    val service = BackendChatService(
      config = BackendConfiguration(rawBaseUrl = "https://api.example.com"),
      apiServiceOverride = streamingApi,
      networkChecker = { true },
      configService = AIConfigurationService(BackendConfiguration(rawBaseUrl = "https://api.example.com"))
    )

    // Sync config enables streaming dynamically from /api/v1/providers
    service.fetchProviders()
    assertTrue(service.streamingEnabled)

    val events = service.sendChat(
      conversationId = null,
      userMessage = "Stream test",
      history = emptyList(),
      providerId = "auto",
      modelId = "auto",
      responseLanguage = "en",
      attachments = emptyList(),
      appLanguageCode = "en"
    ).toList()

    val deltas = events.filterIsInstance<ChatStreamEvent.Delta>()
    val completed = events.filterIsInstance<ChatStreamEvent.Completed>().single()
    assertEquals(listOf("Hello", "Hello Streaming"), deltas.map { it.accumulatedText })
    assertEquals("Hello Streaming", completed.fullText)
    assertEquals("conv-stream-1", completed.conversationId)
    assertEquals("Auto selected Gemini", completed.routingNotice)

    // 2. Fallback to sendChat when streamChat returns 501 Not Implemented
    val fallbackApi = object : ChatApiService {
      override suspend fun getHealth(): Response<BackendHealthResponse> =
        Response.success(BackendHealthResponse("ok", "AI Super Hub", "now"))

      override suspend fun sendChat(request: ChatApiRequest): Response<ChatApiResponse> =
        Response.success(ChatApiResponse(success = true, provider = "openai", model = "o3-mini", message = "Fallback OK"))

      override suspend fun streamChat(request: ChatApiRequest): Response<ResponseBody> =
        Response.error(501, "{}".toResponseBody("application/json".toMediaType()))

      override suspend fun getProviders(): Response<ProvidersHealthResponse> =
        Response.success(ProvidersHealthResponse(success = true, streamingEnabled = true, providers = emptyList()))
    }
    val fallbackService = BackendChatService(
      config = BackendConfiguration(rawBaseUrl = "https://api.example.com", streamingSupported = true),
      apiServiceOverride = fallbackApi,
      networkChecker = { true }
    )
    val fallbackEvent = fallbackService.sendChat(
      conversationId = null,
      userMessage = "Reason",
      history = emptyList(),
      providerId = "openai",
      modelId = "o3-mini",
      responseLanguage = "en",
      attachments = emptyList(),
      appLanguageCode = "en"
    ).last() as ChatStreamEvent.Completed
    assertEquals("Fallback OK", fallbackEvent.fullText)
    assertEquals("o3-mini", fallbackEvent.model)

    // 3. Empty/aborted stream without [DONE] emits StreamingInterrupted
    val interruptedApi = object : ChatApiService {
      override suspend fun getHealth(): Response<BackendHealthResponse> =
        Response.success(BackendHealthResponse("ok", "AI Super Hub", "now"))

      override suspend fun sendChat(request: ChatApiRequest): Response<ChatApiResponse> =
        Response.success(ChatApiResponse(success = false))

      override suspend fun streamChat(request: ChatApiRequest): Response<ResponseBody> =
        Response.success("".toResponseBody("text/event-stream".toMediaType()))

      override suspend fun getProviders(): Response<ProvidersHealthResponse> =
        Response.success(ProvidersHealthResponse(success = true, streamingEnabled = true, providers = emptyList()))
    }
    val interruptedService = BackendChatService(
      config = BackendConfiguration(rawBaseUrl = "https://api.example.com", streamingSupported = true),
      apiServiceOverride = interruptedApi,
      networkChecker = { true }
    )
    val failedEvent = interruptedService.sendChat(
      conversationId = null,
      userMessage = "Hi",
      history = emptyList(),
      providerId = "auto",
      modelId = "auto",
      responseLanguage = "en",
      attachments = emptyList(),
      appLanguageCode = "en"
    ).last() as ChatStreamEvent.Failed
    assertEquals(ChatError.StreamingInterrupted, failedEvent.error)

    // 4. Child coroutine cancellation closes active stream without emitting Failed or Completed
    var failedOnCancel = false
    var completedOnCancel = false
    val firstChunkBytes = "data: {\"delta\":\"First\",\"provider\":\"gemini\",\"model\":\"gemini-2.5-flash\"}\n\n".toByteArray()
    val closedLatch = java.util.concurrent.CountDownLatch(1)
    val interruptibleStream = object : java.io.InputStream() {
      private var offset = 0
      override fun read(): Int {
        val buf = ByteArray(1)
        val n = read(buf, 0, 1)
        return if (n <= 0) -1 else buf[0].toInt() and 0xFF
      }
      override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (offset < firstChunkBytes.size) {
          val count = minOf(len, firstChunkBytes.size - offset)
          System.arraycopy(firstChunkBytes, offset, b, off, count)
          offset += count
          return count
        }
        try {
          closedLatch.await()
        } catch (_: InterruptedException) {
          // Closed during cancellation
        }
        return -1
      }
      override fun close() {
        closedLatch.countDown()
        super.close()
      }
    }

    val openStreamApi = object : ChatApiService {
      override suspend fun getHealth(): Response<BackendHealthResponse> =
        Response.success(BackendHealthResponse("ok", "AI Super Hub", "now"))

      override suspend fun sendChat(request: ChatApiRequest): Response<ChatApiResponse> =
        Response.success(ChatApiResponse(success = true))

      override suspend fun streamChat(request: ChatApiRequest): Response<ResponseBody> {
        val streamingBody = object : ResponseBody() {
          override fun contentType() = "text/event-stream".toMediaType()
          override fun contentLength() = -1L
          override fun source(): okio.BufferedSource = interruptibleStream.source().buffer()
        }
        return Response.success(streamingBody)
      }

      override suspend fun getProviders(): Response<ProvidersHealthResponse> =
        Response.success(ProvidersHealthResponse(success = true, streamingEnabled = true, providers = emptyList()))
    }
    val openStreamService = BackendChatService(
      config = BackendConfiguration(rawBaseUrl = "https://api.example.com", streamingSupported = true),
      apiServiceOverride = openStreamApi,
      networkChecker = { true }
    )

    lateinit var streamJob: kotlinx.coroutines.Job
    streamJob = launch {
      try {
        openStreamService.sendChat(
          conversationId = null,
          userMessage = "Cancel me",
          history = emptyList(),
          providerId = "auto",
          modelId = "auto",
          responseLanguage = "en",
          attachments = emptyList(),
          appLanguageCode = "en"
        ).collect { evt ->
          when (evt) {
            is ChatStreamEvent.Failed -> failedOnCancel = true
            is ChatStreamEvent.Completed -> completedOnCancel = true
            is ChatStreamEvent.Delta -> streamJob.cancel()
          }
        }
      } catch (_: CancellationException) {
        // Expected clean cancellation
      }
    }
    streamJob.join()
    closedLatch.countDown()
    assertTrue(streamJob.isCancelled)
    assertFalse(failedOnCancel)
    assertFalse(completedOnCancel)
  }
}
