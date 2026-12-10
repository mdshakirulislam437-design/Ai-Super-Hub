package com.example.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.data.local.AttachmentSerializer
import com.example.data.local.ChatDao
import com.example.model.CloudConversationDoc
import com.example.model.CloudMessageDoc
import com.example.model.MessageSyncStatus
import com.example.model.SyncStatusState
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatHistoryService(
    private val context: Context,
    private val chatDao: ChatDao,
    private val firestoreService: FirestoreService,
    private val conversationRepository: ConversationRepository,
    private val messageRepository: MessageRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val connectivityManager: ConnectivityManager? by lazy {
        runCatching {
            context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }.getOrNull()
    }

    private val _syncStatus = MutableStateFlow(
        SyncStatusState(
            isOffline = !checkNetworkAvailable(),
            isCloudConfigured = firestoreService.isConfigured
        )
    )
    val syncStatus: StateFlow<SyncStatusState> = _syncStatus.asStateFlow()

    private var activeUserId: String = ""
    private var cloudSyncJob: Job? = null
    private var pendingCountJob: Job? = null
    private var oldestLoadedTimestamp: Timestamp? = null
    private var networkCallbackRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _syncStatus.update { it.copy(isOffline = false, lastSyncError = null) }
            val uid = activeUserId
            if (uid.isNotBlank()) {
                scope.launch { syncPendingChanges(uid) }
            }
        }

        override fun onLost(network: Network) {
            val online = checkNetworkAvailable()
            _syncStatus.update { it.copy(isOffline = !online) }
        }
    }

    fun checkNetworkAvailable(): Boolean {
        val cm = connectivityManager ?: return true
        return runCatching {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    fun startSyncForUser(uid: String) {
        if (uid.isBlank()) return
        if (activeUserId == uid && cloudSyncJob?.isActive == true) return
        activeUserId = uid
        registerNetworkMonitor()

        pendingCountJob?.cancel()
        pendingCountJob = scope.launch {
            combine(
                chatDao.observePendingConversationCount(),
                chatDao.observePendingMessageCount()
            ) { pendingConvs, pendingMsgs ->
                pendingConvs + pendingMsgs
            }.collect { count ->
                _syncStatus.update { it.copy(pendingCount = count) }
            }
        }

        cloudSyncJob?.cancel()
        cloudSyncJob = scope.launch {
            if (checkNetworkAvailable()) {
                syncPendingChanges(uid)
            }
            firestoreService.observeConversations(uid, limit = 50L).collect { result ->
                result.fold(
                    onSuccess = { docs ->
                        if (docs.isNotEmpty()) {
                            oldestLoadedTimestamp = docs.lastOrNull()?.updatedAt
                            conversationRepository.mergeRemoteConversations(uid, docs)
                        }
                        _syncStatus.update {
                            it.copy(
                                isCloudConfigured = true,
                                lastSyncError = null
                            )
                        }
                    },
                    onFailure = { err ->
                        _syncStatus.update {
                            it.copy(lastSyncError = err.localizedMessage)
                        }
                    }
                )
            }
        }
    }

    fun stopSync() {
        activeUserId = ""
        oldestLoadedTimestamp = null
        cloudSyncJob?.cancel()
        cloudSyncJob = null
        pendingCountJob?.cancel()
        pendingCountJob = null
        unregisterNetworkMonitor()
        _syncStatus.update {
            it.copy(isSyncing = false, pendingCount = 0, lastSyncError = null)
        }
    }

    suspend fun syncPendingChanges(uid: String): Result<Int> {
        if (uid.isBlank() || !firestoreService.isConfigured) return Result.success(0)
        if (!checkNetworkAvailable()) {
            _syncStatus.update { it.copy(isOffline = true) }
            return Result.failure(IllegalStateException("Device is offline."))
        }
        _syncStatus.update { it.copy(isSyncing = true, lastSyncError = null) }
        var syncedItems = 0
        return try {
            val pendingConvs = chatDao.getPendingSyncConversations(uid)
            for (conv in pendingConvs) {
                if (conv.cloudId.isBlank()) continue
                val messages = chatDao.getMessagesOnce(conv.id)
                val res = firestoreService.upsertConversation(
                    uid = uid,
                    conversationCloudId = conv.cloudId,
                    doc = CloudConversationDoc(
                        id = conv.cloudId,
                        title = conv.title,
                        lastMessage = conv.lastMessagePreview,
                        messageCount = messages.size,
                        selectedModel = conv.modelCategoryId,
                        selectedProvider = conv.selectedProvider,
                        language = conv.language,
                        isPinned = conv.isPinned,
                        isArchived = conv.isArchived
                    )
                )
                if (res.isSuccess) {
                    chatDao.markConversationSyncState(conv.id, uid, false)
                    syncedItems++
                }
            }

            // Also flush pending messages across all conversations with pending messages
            val msgConvIds = chatDao.getConversationIdsWithPendingMessages()
            val candidateConvIds = (pendingConvs.map { it.id } + msgConvIds).distinct()
            for (convId in candidateConvIds) {
                val conv = chatDao.getConversationById(convId) ?: continue
                if (conv.userId.isNotBlank() && conv.userId != uid) continue
                if (conv.cloudId.isBlank()) continue
                val pendingMsgs = chatDao.getPendingMessagesForConversation(convId)
                for (msg in pendingMsgs) {
                    val cid = msg.cloudId.ifBlank { continue }
                    val res = firestoreService.upsertMessage(
                        uid = uid,
                        conversationCloudId = conv.cloudId,
                        messageCloudId = cid,
                        doc = CloudMessageDoc(
                            id = cid,
                            clientMessageId = cid,
                            role = msg.role.lowercase(),
                            content = msg.content,
                            model = msg.modelCategoryName,
                            attachments = CloudMessageDoc.attachmentMetaList(
                                AttachmentSerializer.deserialize(msg.attachmentsJson)
                            ),
                            status = MessageSyncStatus.SENT.wireValue,
                            isDemoResponse = msg.isDemoResponse
                        )
                    )
                    if (res.isSuccess) {
                        chatDao.updateMessageStatus(msg.id, MessageSyncStatus.SENT.wireValue)
                        syncedItems++
                    }
                }
            }

            _syncStatus.update { it.copy(isSyncing = false, isOffline = false, lastSyncError = null) }
            Result.success(syncedItems)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _syncStatus.update {
                it.copy(isSyncing = false, lastSyncError = e.localizedMessage)
            }
            Result.failure(e)
        }
    }

    suspend fun fetchMessagesForConversationIfNeeded(uid: String, localConvId: Long) {
        if (uid.isBlank() || !checkNetworkAvailable() || !firestoreService.isConfigured) return
        val conv = chatDao.getConversationById(localConvId) ?: return
        if (conv.cloudId.isBlank()) return
        firestoreService.fetchMessages(uid, conv.cloudId).onSuccess { remoteMsgs ->
            messageRepository.mergeRemoteMessages(localConvId, remoteMsgs)
        }
    }

    suspend fun loadOlderCloudHistoryPage(uid: String, pageSize: Long = 20L): Result<Boolean> {
        if (uid.isBlank() || !checkNetworkAvailable()) return Result.success(false)
        val result = firestoreService.fetchConversationsPage(
            uid = uid,
            limit = pageSize,
            lastUpdatedAt = oldestLoadedTimestamp
        )
        return result.map { docs ->
            if (docs.isNotEmpty()) {
                oldestLoadedTimestamp = docs.lastOrNull()?.updatedAt
                conversationRepository.mergeRemoteConversations(uid, docs)
            }
            docs.size >= pageSize
        }
    }

    private fun registerNetworkMonitor() {
        if (networkCallbackRegistered) return
        val cm = connectivityManager ?: return
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, networkCallback)
            networkCallbackRegistered = true
        }
    }

    private fun unregisterNetworkMonitor() {
        if (!networkCallbackRegistered) return
        val cm = connectivityManager ?: return
        runCatching {
            withContextSafeUnregister(cm)
        }
        networkCallbackRegistered = false
    }

    private fun withContextSafeUnregister(cm: ConnectivityManager) {
        cm.unregisterNetworkCallback(networkCallback)
    }
}
