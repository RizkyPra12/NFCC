package com.heimdall.nfcc.core

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.heimdall.nfcc.NFCCApplication
import com.heimdall.nfcc.model.AiModel
import com.heimdall.nfcc.model.AiTier
import com.heimdall.nfcc.model.Chat
import com.heimdall.nfcc.model.ChatMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class ActiveAiJob(
    val chatId: String,
    val model: AiModel,
    val statusText: String? = null,
    val partialText: String = ""
)

/**
 * Application-scoped Heimdall AI streaming manager.
 * Runs on NFCCApplication.appScope so leaving a chat does not drop an in-flight AI reply.
 */
object AiGenerationManager {
    private const val TAG = "AiGenMgr"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val runningJobs = ConcurrentHashMap<String, Job>()

    private val _activeJobsByChat = MutableStateFlow<Map<String, ActiveAiJob>>(emptyMap())
    val activeJobsByChat: StateFlow<Map<String, ActiveAiJob>> = _activeJobsByChat.asStateFlow()

    private val _isApiOnline = MutableStateFlow(true)
    val isApiOnline: StateFlow<Boolean> = _isApiOnline.asStateFlow()

    fun cancel(chatId: String) {
        runningJobs.remove(chatId)?.cancel()
        _activeJobsByChat.update { it - chatId }
        AppLogger.action(TAG, "cancel chat=$chatId")
    }

    fun enqueue(
        context: Context,
        chat: Chat,
        threadRefPath: String,
        hasCustomPath: Boolean,
        myUid: String,
        myUsername: String,
        peerDisplayTitle: String,
        model: AiModel,
        activeTier: AiTier,
        isDirectAiChat: Boolean,
        userMsgId: String,
        userText: String,
        rawPrompt: String,
        recentMessages: List<ChatMessage>,
        attachments: List<AiClient.MediaAttachment> = emptyList(),
        repliedContext: String? = null
    ) {
        val appCtx = context.applicationContext
        val chatId = chat.chatId
        runningJobs.remove(chatId)?.cancel()

        val (commandMode, cmdPrompt) = WebSearchClient.parseCommand(rawPrompt, isDirectAiChat)
        val prompt = cmdPrompt.ifBlank { rawPrompt }

        _activeJobsByChat.update {
            it + (chatId to ActiveAiJob(chatId = chatId, model = model, statusText = null, partialText = ""))
        }

        val job = NFCCApplication.appScope.launch {
            try {
                val webContext = when {
                    commandMode == WebSearchClient.CommandMode.FACT_CHECK -> {
                        updateJob(chatId) { it.copy(statusText = "Cek sumber kredibel...") }
                        WebSearchClient.searchContext(
                            rawQuery = cmdPrompt.ifBlank { repliedContext.orEmpty() },
                            credibleOnly = true
                        )
                    }
                    WebSearchClient.shouldSearchWeb(cmdPrompt, model, commandMode) -> {
                        updateJob(chatId) { it.copy(statusText = "Nyari di web...") }
                        WebSearchClient.searchContext(
                            rawQuery = cmdPrompt.ifBlank { prompt },
                            credibleOnly = false
                        )
                    }
                    else -> ""
                }
                updateJob(chatId) { it.copy(statusText = null) }

                val dynamicContext = AiContextBuilder.buildSystemContext(
                    context = appCtx,
                    chat = chat,
                    peerDisplayTitle = peerDisplayTitle,
                    senderUsername = myUsername,
                    activeTier = activeTier,
                    isDirectAiChat = isDirectAiChat,
                    commandMode = commandMode,
                    webContext = webContext,
                    repliedContext = repliedContext
                )
                val systemPrompt = "${model.systemPrompt}\n\n$dynamicContext"
                val historyTurns = AiContextBuilder.buildHistoryTurns(
                    messages = recentMessages,
                    excludeMsgId = userMsgId,
                    isDirectAiChat = isDirectAiChat
                )

                var lastEmitMs = 0L
                val result = AiClient.chatCompletion(
                    model = model,
                    systemPrompt = systemPrompt,
                    userPrompt = prompt,
                    attachments = attachments,
                    history = historyTurns,
                    onDelta = { partial ->
                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastEmitMs >= 50L) {
                            lastEmitMs = nowMs
                            updateJob(chatId) { it.copy(statusText = null, partialText = partial) }
                        }
                    }
                )
                _isApiOnline.value = true

                recordAiSpend(appCtx, result.usage.costMicroUsd)
                if (myUid.isNotBlank() && result.usage.costMicroUsd > 0L) {
                    FirebaseRepository.syncAiUsage(myUid, result.usage.costMicroUsd)
                }

                val threadRef = FirebaseRepository.rootRef.child(threadRefPath)
                val newRef = threadRef.push()
                val aiMsgId = newRef.key ?: "ai_${System.currentTimeMillis()}"
                val nowTs = FirebaseRepository.serverNowMs()
                val aiText = result.content.ifBlank { "(Tidak ada respons dari AI)" }
                val aiMessage = ChatMessage(
                    messageId = aiMsgId,
                    senderId = model.botUid,
                    senderUsername = model.displayName,
                    text = aiText,
                    timestamp = nowTs,
                    isNote = chat.isSelfChat,
                    status = "SENT",
                    repliedToMessageId = userMsgId,
                    repliedToMessageText = userText,
                    repliedToSenderId = myUid,
                    repliedToSenderName = myUsername
                )
                val existing = AppMemoryCache.messagesByChat[chatId].orEmpty()
                if (existing.none { it.messageId == aiMsgId }) {
                    AppMemoryCache.messagesByChat[chatId] = (existing + aiMessage).sortedBy { it.timestamp }
                }

                val aiPayload = mapOf(
                    "messageId" to aiMsgId,
                    "senderId" to model.botUid,
                    "senderUsername" to model.displayName,
                    "text" to aiText,
                    "timestamp" to nowTs,
                    "isNote" to chat.isSelfChat,
                    "status" to "SENT",
                    "repliedToMessageId" to userMsgId,
                    "repliedToMessageText" to userText,
                    "repliedToSenderId" to myUid,
                    "repliedToSenderName" to myUsername
                )
                newRef.setValue(aiPayload)

                if (!hasCustomPath) {
                    updateChatPreview(chat, myUid, model.displayName, aiText.take(120), nowTs, model.botUid)
                }
                AppLogger.info(TAG, "done chat=$chatId model=${model.modelId} chars=${aiText.length}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isApiOnline.value = false
                AppLogger.error(TAG, "fail chat=$chatId model=${model.modelId}: ${e.message}")
                val errText = "Gagal menghubungi ${model.displayName}. Coba lagi, ya."
                mainHandler.post { Toast.makeText(appCtx, errText, Toast.LENGTH_LONG).show() }
            } finally {
                runningJobs.remove(chatId)
                _activeJobsByChat.update { it - chatId }
            }
        }
        runningJobs[chatId] = job
    }

    private fun updateJob(chatId: String, transform: (ActiveAiJob) -> ActiveAiJob) {
        _activeJobsByChat.update { map ->
            val current = map[chatId] ?: return@update map
            map + (chatId to transform(current))
        }
    }

    private fun recordAiSpend(context: Context, deltaMicroUsd: Long) {
        if (deltaMicroUsd <= 0L) return
        val prefs = context.getSharedPreferences(AppSettingsPrefs.PREFS_NAME, Context.MODE_PRIVATE)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val thisMonth = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
        val raw = prefs.getString(AppSettingsPrefs.KEY_AI_USD_LEDGER, null)
        var dayMicro = 0L
        var monthMicro = 0L
        if (!raw.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(raw)
                if (obj.optString("dayKey") == today) dayMicro = obj.optLong("dayMicroUsd", 0L).coerceAtLeast(0L)
                if (obj.optString("monthKey") == thisMonth) monthMicro = obj.optLong("monthMicroUsd", 0L).coerceAtLeast(0L)
            }
        }
        val updated = JSONObject().apply {
            put("dayKey", today)
            put("monthKey", thisMonth)
            put("dayMicroUsd", dayMicro + deltaMicroUsd)
            put("monthMicroUsd", monthMicro + deltaMicroUsd)
        }
        prefs.edit().putString(AppSettingsPrefs.KEY_AI_USD_LEDGER, updated.toString()).apply()
    }

    private fun updateChatPreview(
        chat: Chat,
        myUid: String,
        senderName: String,
        previewText: String,
        timestamp: Long,
        lastSenderUid: String
    ) {
        val root = FirebaseRepository.rootRef
        val common = mapOf<String, Any>(
            "message" to previewText,
            "timestamp" to timestamp,
            "lastSenderUid" to lastSenderUid,
            "lastSenderUsername" to senderName
        )
        when {
            chat.isSelfChat || chat.recipientUid == "bot_heimdall" -> {
                root.child("userChats").child(myUid).child(chat.chatId).updateChildren(common)
            }
            chat.isGroup -> {
                val groupId = chat.chatId.removePrefix("group_")
                root.child("groupChats").child(groupId).child("members").get()
                    .addOnSuccessListener { snap ->
                        val updates = mutableMapOf<String, Any>()
                        snap.children.forEach { child ->
                            val memberUid = child.key ?: return@forEach
                            common.forEach { (k, v) -> updates["userChats/$memberUid/${chat.chatId}/$k"] = v }
                        }
                        if (updates.isNotEmpty()) root.updateChildren(updates)
                    }
            }
            chat.recipientUid.isNotBlank() -> {
                val updates = mutableMapOf<String, Any>()
                common.forEach { (k, v) ->
                    updates["userChats/$myUid/${chat.chatId}/$k"] = v
                    updates["userChats/${chat.recipientUid}/${chat.chatId}/$k"] = v
                }
                root.updateChildren(updates)
            }
        }
    }
}
