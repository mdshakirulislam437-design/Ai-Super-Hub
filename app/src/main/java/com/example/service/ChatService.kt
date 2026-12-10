package com.example.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.ai.AIProvider
import com.example.ai.AIProviderRegistry
import com.example.ai.ProviderRegistry
import com.example.model.AttachmentItem
import com.example.model.ChatMessage
import com.example.model.MessageRole
import com.example.network.BackendAuthProvider
import com.example.network.BackendConfiguration
import com.example.network.ChatApiFactory
import com.example.network.ChatApiRequest
import com.example.network.ChatApiService
import com.example.network.ChatAttachmentMetaDto
import com.example.network.ChatContextMessageDto
import com.example.network.UnauthenticatedBackendAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

sealed class ChatError {
    data object InternetUnavailable : ChatError()
    data object BackendNotConfigured : ChatError()
    data object BackendUnavailable : ChatError()
    data class ProviderUnavailable(val providerName: String) : ChatError()
    data object InvalidApiConfiguration : ChatError()
    data object AuthenticationFailed : ChatError()
    data object RateLimited : ChatError()
    data class ServerError(val statusCode: Int, val detail: String? = null) : ChatError()
    data object RequestTimeout : ChatError()
    data object StreamingInterrupted : ChatError()
    data class UnsupportedModelOrCapability(val detail: String) : ChatError()
    data object EmptyResponse : ChatError()
}

sealed class ChatStreamEvent {
    data class Delta(
        val accumulatedText: String,
        val provider: String?,
        val model: String?,
        val routingNotice: String? = null
    ) : ChatStreamEvent()

    data class Completed(
        val fullText: String,
        val conversationId: String?,
        val provider: String?,
        val model: String?,
        val fallbackUsed: Boolean = false,
        val routingNotice: String? = null
    ) : ChatStreamEvent()

    data class Failed(val error: ChatError, val localizedMessage: String) : ChatStreamEvent()
}

object ChatErrorLocalizer {
    fun localize(error: ChatError, langCode: String): String {
        val canonical = com.example.i18n.LazyLanguagePackLoader.canonicalizeCode(langCode)
            .lowercase(java.util.Locale.ROOT)
        return when (error) {
            ChatError.BackendNotConfigured -> when (canonical) {
                "bn" -> "AI ব্যাকএন্ড সংযুক্ত নয় — চ্যাট ইন্টারফেস প্রস্তুত, তবে নিরাপদ ব্যাকএন্ড সার্ভার এখনও কনফিগার করা হয়নি।"
                "ar" -> "خادم الذكاء الاصطناعي غير متصل — الواجهة جاهزة ولكن الخادم الآمن غير مُعد بعد."
                "ur" -> "AI بیک اینڈ منسلک نہیں ہے — چیٹ انٹرفیس تیار ہے لیکن محفوظ بیک اینڈ ابھی کنفیگر نہیں ہے۔"
                "hi" -> "AI बैकएंड कनेक्ट नहीं है — चैट इंटरफ़ेस तैयार है, लेकिन सुरक्षित बैकएंड अभी कॉन्फ़िगर नहीं है।"
                "fa" -> "سرور هوش مصنوعی متصل نیست — رابط کاربری آماده است اما پیکربندی سرور انجام نشده است."
                "es" -> "Backend de IA no conectado — configure un servidor HTTPS seguro para respuestas en vivo."
                "fr" -> "Backend IA non connecté — configurez un serveur HTTPS sécurisé pour l'IA en direct."
                else -> "AI Backend Not Connected — Configure a secure HTTPS backend server to enable live AI responses."
            }
            ChatError.InternetUnavailable -> when (canonical) {
                "bn" -> "ইন্টারনেট সংযোগ নেই। অনুগ্রহ করে নেটওয়ার্ক পরীক্ষা করে আবার চেষ্টা করুন।"
                "ar" -> "لا يوجد اتصال بالإنترنت. يرجى التحقق من الشبكة والمحاولة مرة أخرى."
                "ur" -> "انٹرنیٹ کنکشن دستیاب نہیں ہے۔ براہ کرم اپنا کنکشن چیک کریں۔"
                "hi" -> "इंटरनेट कनेक्शन उपलब्ध नहीं है। कृपया नेटवर्क जांचें और पुनः प्रयास करें।"
                "fa" -> "اتصال اینترنت برقرار نیست. لطفاً شبکه را بررسی کرده و دوباره تلاش کنید."
                "es" -> "Sin conexión a Internet. Comprueba tu red e inténtalo de nuevo."
                "fr" -> "Connexion Internet indisponible. Vérifiez votre réseau et réessayez."
                else -> "Internet connection unavailable. Check your connection and retry."
            }
            ChatError.BackendUnavailable -> when (canonical) {
                "bn" -> "AI ব্যাকএন্ড সার্ভার এই মুহূর্তে পৌঁছানো যাচ্ছে না। অনুগ্রহ করে কিছুক্ষণ পর চেষ্টা করুন।"
                "ar" -> "خادم الذكاء الاصطناعي غير متاح حاليًا. يرجى المحاولة لاحقًا."
                "ur" -> "AI بیک اینڈ سرور اس وقت دستیاب نہیں ہے۔ براہ کرم بعد میں کوشش کریں۔"
                "hi" -> "AI बैकएंड सर्वर अभी उपलब्ध नहीं है। कृपया बाद में पुनः प्रयास करें।"
                else -> "AI backend server is unreachable right now. Please try again later."
            }
            is ChatError.ProviderUnavailable -> when (canonical) {
                "bn" -> "কনফিগারেশন প্রয়োজন: ${error.providerName} বর্তমানে অনুপলব্ধ।"
                "ar" -> "الإعداد مطلوب: ${error.providerName} غير متاح حاليًا."
                else -> "Configuration Required: ${error.providerName} is currently unavailable."
            }
            ChatError.InvalidApiConfiguration -> when (canonical) {
                "bn" -> "অবৈধ ব্যাকএন্ড API কনফিগারেশন। আপনার HTTPS এন্ডপয়েন্ট সেটিংস যাচাই করুন।"
                "ar" -> "إعدادات API للخادم غير صالحة. تحقق من عنوان HTTPS."
                else -> "Invalid backend API configuration. Verify your HTTPS endpoint settings."
            }
            ChatError.AuthenticationFailed -> when (canonical) {
                "bn" -> "প্রমাণীকরণ ব্যর্থ হয়েছে। AI সেবা ব্যবহার করতে অনুগ্রহ করে আবার সাইন ইন করুন।"
                "ar" -> "فشلت المصادقة. يرجى تسجيل الدخول مرة أخرى للوصول إلى خدمات الذكاء الاصطناعي."
                "ur" -> "توثیق ناکام ہو گئی۔ براہ کرم دوبارہ سائن ان کریں۔"
                else -> "Authentication failed. Please sign in again to access AI services."
            }
            ChatError.RateLimited -> when (canonical) {
                "bn" -> "অত্যধিক অনুরোধ পাঠানো হয়েছে (রেট লিমিট)। অনুগ্রহ করে একটু অপেক্ষা করে আবার চেষ্টা করুন।"
                "ar" -> "طلبات كثيرة جدًا. يرجى الانتظار قليلًا والمحاولة مرة أخرى."
                "hi" -> "बहुत अधिक अनुरोध (दर सीमा)। कृपया थोड़ी देर बाद पुनः प्रयास करें।"
                else -> "Too many requests (rate limit reached). Please wait a moment and try again."
            }
            is ChatError.ServerError -> when (canonical) {
                "bn" -> "সার্ভার ত্রুটি (${error.statusCode})। অনুগ্রহ করে আবার চেষ্টা করুন।"
                "ar" -> "خطأ في الخادم (${error.statusCode}). يرجى المحاولة مرة أخرى."
                else -> "Server error (${error.statusCode}). Please try again."
            }
            ChatError.RequestTimeout -> when (canonical) {
                "bn" -> "AI ব্যাকএন্ড থেকে উত্তর পেতে সময় শেষ হয়েছে। আবার চেষ্টা করুন।"
                "ar" -> "انتهت مهلة الطلب أثناء انتظار الرد من الخادم."
                else -> "Request timed out while waiting for the AI backend."
            }
            ChatError.StreamingInterrupted -> when (canonical) {
                "bn" -> "লাইভ স্ট্রিমিং সংযোগ বিচ্ছিন্ন হয়েছে। আবার চেষ্টা করুন।"
                "ar" -> "انقطع البث المباشر للرد. يرجى المحاولة مرة أخرى."
                "ur" -> "لائیو اسٹریمنگ منقطع ہو گئی۔ دوبارہ کوشش کریں۔"
                else -> "Live response stream was interrupted. Tap Retry to try again."
            }
            is ChatError.UnsupportedModelOrCapability -> when (canonical) {
                "bn" -> "অসমর্থিত মডেল বা ক্ষমতা: ${error.detail}"
                "ar" -> "نموذج أو ميزة غير مدعومة: ${error.detail}"
                else -> "Unsupported model or capability: ${error.detail}"
            }
            ChatError.EmptyResponse -> when (canonical) {
                "bn" -> "AI ব্যাকএন্ড থেকে কোনো উত্তর পাওয়া যায়নি। অনুগ্রহ করে আবার চেষ্টা করুন।"
                "ar" -> "أعاد الخادم ردًا فارغًا. يرجى المحاولة مرة أخرى."
                else -> "The AI backend returned an empty response. Please retry."
            }
        }
    }
}

interface ChatService {
    val isBackendConfigured: Boolean
    val streamingEnabled: Boolean
    suspend fun fetchProviders(): List<AIProvider>
    suspend fun probeProviders(): List<AIProvider>
    fun sendChat(
        conversationId: String?,
        userMessage: String,
        history: List<ChatMessage>,
        providerId: String,
        modelId: String,
        responseLanguage: String,
        attachments: List<AttachmentItem>,
        appLanguageCode: String
    ): Flow<ChatStreamEvent>
}

class BackendChatService(
    private val context: Context? = null,
    config: BackendConfiguration = BackendConfiguration(),
    private val authProvider: BackendAuthProvider = UnauthenticatedBackendAuthProvider(),
    private val apiServiceOverride: ChatApiService? = null,
    private val networkChecker: (() -> Boolean)? = null,
    private val configService: AIConfigurationService = AIConfigurationService(config),
    private val responseHandler: AIResponseHandler = AIResponseHandler(),
    private val streamingService: AIStreamingService = AIStreamingService(responseHandler)
) : ChatService {

    override val isBackendConfigured: Boolean
        get() = configService.isBackendConfigured || apiServiceOverride != null

    override val streamingEnabled: Boolean
        get() = configService.isStreamingEnabled

    private val apiService: ChatApiService? by lazy {
        apiServiceOverride ?: ChatApiFactory.create(configService.currentConfig, authProvider)
    }

    override suspend fun fetchProviders(): List<AIProvider> {
        val service = apiService ?: return AIProviderRegistry.defaultUnconfiguredProviders()
        return runCatching {
            val resp = service.getProviders()
            val body = resp.body()
            if (resp.isSuccessful && body?.success == true) {
                configService.updateStreamingSupport(body.streamingEnabled)
                AIProviderRegistry.fromBackendSnapshot(body.providers)
            } else {
                AIProviderRegistry.defaultUnconfiguredProviders()
            }
        }.getOrDefault(AIProviderRegistry.defaultUnconfiguredProviders())
    }

    override suspend fun probeProviders(): List<AIProvider> {
        val service = apiService ?: return AIProviderRegistry.defaultUnconfiguredProviders()
        return runCatching {
            val resp = service.probeProviders()
            val body = resp.body()
            if (resp.isSuccessful && body?.success == true) {
                configService.updateStreamingSupport(body.streamingEnabled)
                AIProviderRegistry.fromBackendSnapshot(body.providers)
            } else {
                fetchProviders()
            }
        }.getOrElse { fetchProviders() }
    }

    override fun sendChat(
        conversationId: String?,
        userMessage: String,
        history: List<ChatMessage>,
        providerId: String,
        modelId: String,
        responseLanguage: String,
        attachments: List<AttachmentItem>,
        appLanguageCode: String
    ): Flow<ChatStreamEvent> = flow {
        val cfg = configService.currentConfig
        val trimmed = userMessage.trim()
        if (trimmed.isEmpty() && attachments.isEmpty()) {
            val err = ChatError.EmptyResponse
            emit(ChatStreamEvent.Failed(err, ChatErrorLocalizer.localize(err, appLanguageCode)))
            return@flow
        }

        if (trimmed.length > cfg.maxMessageLength) {
            val err = ChatError.UnsupportedModelOrCapability(
                "Message exceeds ${cfg.maxMessageLength} characters."
            )
            emit(ChatStreamEvent.Failed(err, ChatErrorLocalizer.localize(err, appLanguageCode)))
            return@flow
        }

        val service = apiService
        if (service == null) {
            val err = if (cfg.normalizedBaseUrl.isNotBlank() && !cfg.isHttpsValid) {
                ChatError.InvalidApiConfiguration
            } else {
                ChatError.BackendNotConfigured
            }
            emit(ChatStreamEvent.Failed(err, ChatErrorLocalizer.localize(err, appLanguageCode)))
            return@flow
        }

        if (!hasNetworkConnection()) {
            val err = ChatError.InternetUnavailable
            emit(ChatStreamEvent.Failed(err, ChatErrorLocalizer.localize(err, appLanguageCode)))
            return@flow
        }

        val boundedContext = history
            .takeLast(cfg.maxContextMessages)
            .map { msg ->
                ChatContextMessageDto(
                    role = if (msg.role == MessageRole.USER) "user" else "assistant",
                    content = msg.content.take(cfg.maxMessageLength)
                )
            }

        val request = ChatApiRequest(
            conversationId = conversationId,
            message = trimmed,
            provider = providerId,
            model = modelId,
            responseLanguage = responseLanguage,
            context = boundedContext,
            attachments = attachments.map {
                ChatAttachmentMetaDto(name = it.name, mimeType = it.mimeType, sizeBytes = it.sizeBytes)
            },
            stream = cfg.streamingSupported,
            selectedProvider = providerId,
            selectedModel = modelId
        )

        try {
            if (cfg.streamingSupported) {
                streamingService.executeStreamWithFallback(
                    service = service,
                    request = request,
                    providerId = providerId,
                    appLanguageCode = appLanguageCode,
                    collector = this
                )
            } else {
                val response = service.sendChat(request)
                emit(
                    responseHandler.handleJsonResponse(
                        response = response,
                        conversationId = conversationId,
                        providerId = providerId,
                        appLanguageCode = appLanguageCode
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emit(responseHandler.mapThrowable(e, providerId, appLanguageCode))
        }
    }.flowOn(Dispatchers.IO)

    private fun hasNetworkConnection(): Boolean {
        networkChecker?.let { return it.invoke() }
        val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
