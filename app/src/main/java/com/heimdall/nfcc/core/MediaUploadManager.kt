package com.heimdall.nfcc.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.firebase.database.ServerValue
import com.heimdall.nfcc.NFCCApplication
import com.heimdall.nfcc.model.Chat
import com.heimdall.nfcc.security.NativeCryptoBridge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

enum class UploadStage(val label: String) {
    PREPARING("Nyiapin file"),
    COMPRESSING("Kompres"),
    UPLOADING("Upload"),
    SENDING("Ngirim"),
    FAILED("Gagal")
}

data class PendingUploadTask(
    val tempId: String,
    val chatId: String,
    val isVideo: Boolean,
    val caption: String,
    val timestamp: Long,
    val width: Int,
    val height: Int,
    val stage: UploadStage,
    val progressPct: Int,
    val previewBitmap: ImageBitmap? = null,
    val errorMessage: String? = null
)

private data class UploadRequest(
    val tempId: String,
    val chat: Chat,
    val threadRefPath: String,
    val hasCustomPath: Boolean,
    val myUid: String,
    val myUsername: String,
    val uri: Uri,
    val isVideo: Boolean,
    val caption: String,
    val width: Int,
    val height: Int,
    val editedBitmap: Bitmap?,
    val timestamp: Long
)

/**
 * Application-scoped media upload pipeline: compresses photos/videos, uploads to presigned S3 URLs,
 * pushes RTDB messages, and primes the local media cache.
 * Runs on [NFCCApplication.appScope] so in-flight uploads survive leaving chat screens or switching tabs.
 */
object MediaUploadManager {
    private const val TAG = "MediaUpload"

    private val _tasksByChat = MutableStateFlow<Map<String, List<PendingUploadTask>>>(emptyMap())
    val tasksByChat: StateFlow<Map<String, List<PendingUploadTask>>> = _tasksByChat.asStateFlow()

    private val activeRequests = ConcurrentHashMap<String, UploadRequest>()
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeCancelHooks = ConcurrentHashMap<String, () -> Unit>()

    fun enqueue(
        context: Context,
        chat: Chat,
        threadRefPath: String,
        hasCustomPath: Boolean,
        myUid: String,
        myUsername: String,
        uri: Uri,
        isVideo: Boolean,
        caption: String,
        width: Int,
        height: Int,
        editedBitmap: Bitmap?
    ) {
        val appCtx = context.applicationContext
        val tempId = "pending_${System.currentTimeMillis()}_${(100..999).random()}"
        val nowTs = FirebaseRepository.serverNowMs()
        val req = UploadRequest(
            tempId = tempId,
            chat = chat,
            threadRefPath = threadRefPath,
            hasCustomPath = hasCustomPath,
            myUid = myUid,
            myUsername = myUsername,
            uri = uri,
            isVideo = isVideo,
            caption = caption.trim(),
            width = width,
            height = height,
            editedBitmap = editedBitmap,
            timestamp = nowTs
        )
        activeRequests[tempId] = req

        val task = PendingUploadTask(
            tempId = tempId,
            chatId = chat.chatId,
            isVideo = isVideo,
            caption = req.caption,
            timestamp = nowTs,
            width = width,
            height = height,
            stage = UploadStage.PREPARING,
            progressPct = 0,
            previewBitmap = editedBitmap?.let { runCatching { it.asImageBitmap() }.getOrNull() }
        )
        upsertTask(chat.chatId, task)
        AppLogger.action(TAG, "enqueue id=$tempId isVideo=$isVideo chat=${chat.chatId}")
        startTask(appCtx, req)
    }

    fun retry(context: Context, tempId: String) {
        val req = activeRequests[tempId] ?: return
        updateTask(req.chat.chatId, tempId) {
            it.copy(stage = UploadStage.PREPARING, progressPct = 0, errorMessage = null)
        }
        AppLogger.action(TAG, "retry id=$tempId")
        startTask(context.applicationContext, req)
    }

    fun cancel(context: Context, chatId: String, tempId: String) {
        activeCancelHooks.remove(tempId)?.invoke()
        activeJobs.remove(tempId)?.cancel()
        activeRequests.remove(tempId)
        removeTask(chatId, tempId)
        syncServiceState(context.applicationContext)
        AppLogger.action(TAG, "cancel id=$tempId")
    }

    private fun mapUploadError(e: Throwable): String {
        val msg = e.message.orEmpty().lowercase()
        return when {
            e is UnknownHostException ||
                e is ConnectException ||
                e is SocketTimeoutException ||
                e is NoRouteToHostException ->
                "Kamu lagi offline atau koneksi putus. Coba lagi nanti."
            e is OutOfMemoryError ||
                (e is AiClient.HttpException && e.statusCode == 413) ||
                msg.contains("413") ||
                msg.contains("too large") ||
                msg.contains("payload too large") ||
                msg.contains("entity too large") ||
                msg.contains("max size") ||
                msg.contains("file size") ->
                "File terlalu besar buat di-upload."
            msg.contains("unsupported") ||
                msg.contains("codec") ||
                msg.contains("decode") ||
                msg.contains("decoder") ||
                msg.contains("format") ||
                msg.contains("mime") ->
                "Format file ini belum didukung."
            e is AiClient.HttpException && e.statusCode in 400..599 ->
                "Server lagi nolak upload ini. Coba lagi, ya."
            else -> "Upload gagal. Coba lagi, ya."
        }
    }

    private fun startTask(appCtx: Context, req: UploadRequest) {
        activeCancelHooks.remove(req.tempId)?.invoke()
        activeJobs.remove(req.tempId)?.cancel()
        syncServiceState(appCtx)
        lateinit var launchedJob: Job
        launchedJob = NFCCApplication.appScope.launch {
            try {
                var w = req.width
                var h = req.height
                if (req.isVideo && w == 0) {
                    val (vw, vh, thumbBmp) = MediaCompressor.extractVideoMetadataAndThumb(appCtx, req.uri)
                    if (vw > 0 && vh > 0) {
                        w = vw
                        h = vh
                    }
                    updateTask(req.chat.chatId, req.tempId) {
                        it.copy(
                            width = if (w > 0) w else it.width,
                            height = if (h > 0) h else it.height,
                            previewBitmap = thumbBmp?.asImageBitmap() ?: it.previewBitmap
                        )
                    }
                }

                // Stage 1: Compress
                updateStage(appCtx, req, UploadStage.COMPRESSING, 0)
                val bytes: ByteArray
                val mimeType: String
                val extension: String
                var durationMs = 0L
                var thumbnailBytes: ByteArray? = null

                if (req.isVideo) {
                    val compressed = MediaCompressor.compressVideoToWebm(
                        context = appCtx,
                        uri = req.uri,
                        onProgress = { pct -> updateStage(appCtx, req, UploadStage.COMPRESSING, pct) },
                        onCancelHandle = { hook -> activeCancelHooks[req.tempId] = hook }
                    )
                    bytes = compressed.bytes
                    mimeType = compressed.mimeType
                    extension = compressed.extension
                    w = compressed.width
                    h = compressed.height
                    durationMs = compressed.durationMs
                    thumbnailBytes = compressed.thumbnailBytes
                } else {
                    val result = if (req.editedBitmap != null) {
                        MediaCompressor.compressBitmapToWebp(req.editedBitmap)
                    } else {
                        val webp = MediaCompressor.compressPhotoToWebp(appCtx, req.uri)
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(webp, 0, webp.size, bounds)
                        Triple(webp, bounds.outWidth.coerceAtLeast(0), bounds.outHeight.coerceAtLeast(0))
                    }
                    bytes = result.first
                    w = result.second
                    h = result.third
                    mimeType = "image/webp"
                    extension = "webp"
                    updateStage(appCtx, req, UploadStage.COMPRESSING, 100)
                }
                activeCancelHooks.remove(req.tempId)

                // Stage 2: Presign & Upload
                coroutineContext.ensureActive()
                updateStage(appCtx, req, UploadStage.UPLOADING, 0)
                val category = if (req.isVideo) "chat_video" else "chat_photo"
                val prefix = if (req.isVideo) "vid" else "img"
                val fileName = "${prefix}_${System.currentTimeMillis()}.$extension"
                val sha = NativeCryptoBridge.nativeSha256Hex(bytes)
                val presign = AiClient.presignS3Upload(fileName, mimeType, category, payloadSha256 = sha).getOrThrow()

                coroutineContext.ensureActive()
                AiClient.uploadBytesToPresignedUrl(
                    uploadUrl = presign.uploadUrl,
                    bytes = bytes,
                    contentType = presign.contentType,
                    extraHeaders = presign.uploadHeaders,
                    onProgress = { pct -> updateStage(appCtx, req, UploadStage.UPLOADING, pct) }
                ).getOrThrow()

                val uploadedThumbUrl = thumbnailBytes?.let { tb ->
                    runCatching {
                        val tName = "vthumb_${System.currentTimeMillis()}.webp"
                        val tSha = NativeCryptoBridge.nativeSha256Hex(tb)
                        val tPresign = AiClient.presignS3Upload(tName, "image/webp", "chat_photo", payloadSha256 = tSha).getOrThrow()
                        AiClient.uploadBytesToPresignedUrl(tPresign.uploadUrl, tb, tPresign.contentType, extraHeaders = tPresign.uploadHeaders).getOrThrow()
                        tPresign.publicUrl
                    }.getOrNull()
                }

                // Stage 3: Push RTDB message (even if user left chat)
                coroutineContext.ensureActive()
                updateStage(appCtx, req, UploadStage.SENDING, 99)
                val fallbackLabel = if (req.isVideo) "Video" else "Foto"
                val displayText = req.caption.ifBlank { fallbackLabel }
                val threadRef = FirebaseRepository.rootRef.child(req.threadRefPath)
                val newRef = threadRef.push()
                val msgId = newRef.key ?: "msg_${System.currentTimeMillis()}"
                val payload = buildMap<String, Any> {
                    put("senderId", req.myUid)
                    put("senderUsername", req.myUsername)
                    put("text", displayText)
                    put("timestamp", req.timestamp)
                    put("isNote", req.chat.isSelfChat)
                    put("mediaType", if (req.isVideo) "VIDEO" else "IMAGE")
                    put("mediaUrl", presign.publicUrl)
                    put("mediaMimeType", mimeType)
                    put("mediaSizeBytes", bytes.size.toLong())
                    put("mediaWidth", w)
                    put("mediaHeight", h)
                    if (durationMs > 0L) put("mediaDurationMs", durationMs)
                    if (!uploadedThumbUrl.isNullOrBlank()) put("mediaThumbnailUrl", uploadedThumbUrl)
                    if (req.caption.isNotBlank()) put("mediaCaption", req.caption)
                }
                newRef.setValue(payload)

                if (!req.hasCustomPath) {
                    val previewText = if (req.caption.isNotBlank()) {
                        "${if (req.isVideo) "Video" else "Foto"}: ${req.caption}"
                    } else fallbackLabel
                    updateChatPreview(req.chat, req.myUid, req.myUsername, previewText, req.timestamp)
                }

                // Prime local media cache so sender sees it instantly
                runCatching {
                    val cacheDir = File(appCtx.cacheDir, "media_cache").apply { mkdirs() }
                    val key = NativeCryptoBridge.nativeSha256Hex(presign.publicUrl.toByteArray(Charsets.UTF_8))
                    File(cacheDir, key).writeBytes(bytes)
                }

                activeRequests.remove(req.tempId)
                removeTask(req.chat.chatId, req.tempId)
                syncServiceState(appCtx)
                AppLogger.info(TAG, "done id=$msgId bytes=${bytes.size} mime=$mimeType")
            } catch (e: CancellationException) {
                removeTask(req.chat.chatId, req.tempId)
                syncServiceState(appCtx)
                throw e
            } catch (e: Throwable) {
                val rawMsg = e.message?.take(180) ?: e::class.java.simpleName
                AppLogger.error(TAG, "fail id=${req.tempId}: ${e::class.java.simpleName}: $rawMsg")
                val userMsg = mapUploadError(e)
                updateTask(req.chat.chatId, req.tempId) {
                    it.copy(stage = UploadStage.FAILED, errorMessage = userMsg)
                }
                syncServiceState(appCtx)
            } finally {
                activeCancelHooks.remove(req.tempId)
                activeJobs.remove(req.tempId, launchedJob)
            }
        }
        activeJobs[req.tempId] = launchedJob
    }

    private fun updateChatPreview(
        chat: Chat,
        myUid: String,
        myUsername: String,
        previewText: String,
        timestamp: Long
    ) {
        val root = FirebaseRepository.rootRef
        val common = mapOf<String, Any>(
            "message" to previewText,
            "timestamp" to timestamp,
            "lastSenderUid" to myUid,
            "lastSenderUsername" to myUsername
        )
        when {
            chat.isSelfChat -> {
                root.child("userChats").child(myUid).child(chat.chatId).updateChildren(common)
            }
            chat.isGroup -> {
                val groupId = chat.chatId.removePrefix("group_")
                root.child("groupChats").child(groupId).child("members").get()
                    .addOnSuccessListener { snap ->
                        val updates = mutableMapOf<String, Any>()
                        snap.children.forEach { child ->
                            val memberUid = child.key ?: return@forEach
                            common.forEach { (k, v) ->
                                updates["userChats/$memberUid/${chat.chatId}/$k"] = v
                            }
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
                updates["userChats/$myUid/${chat.chatId}/recipientUid"] = chat.recipientUid
                updates["userChats/${chat.recipientUid}/${chat.chatId}/recipientUid"] = myUid
                updates["registeredUsers/$myUid/lastSeenTimestamp"] = ServerValue.TIMESTAMP
                root.updateChildren(updates)
            }
        }
    }

    private fun updateStage(ctx: Context, req: UploadRequest, stage: UploadStage, pct: Int) {
        val clamped = pct.coerceIn(0, 100)
        updateTask(req.chat.chatId, req.tempId) {
            if (it.stage == stage && it.progressPct == clamped) it
            else it.copy(stage = stage, progressPct = clamped)
        }
        syncServiceState(ctx)
    }

    private fun upsertTask(chatId: String, task: PendingUploadTask) {
        _tasksByChat.update { current ->
            val list = current[chatId].orEmpty().filterNot { it.tempId == task.tempId } + task
            current + (chatId to list)
        }
    }

    private fun updateTask(chatId: String, tempId: String, transform: (PendingUploadTask) -> PendingUploadTask) {
        _tasksByChat.update { current ->
            val list = current[chatId] ?: return@update current
            val updated = list.map { if (it.tempId == tempId) transform(it) else it }
            current + (chatId to updated)
        }
    }

    private fun removeTask(chatId: String, tempId: String) {
        _tasksByChat.update { current ->
            val list = current[chatId].orEmpty().filterNot { it.tempId == tempId }
            if (list.isEmpty()) current - chatId else current + (chatId to list)
        }
    }

    private fun syncServiceState(ctx: Context) {
        val active = _tasksByChat.value.values.flatten().filter { it.stage != UploadStage.FAILED }
        if (active.isEmpty()) {
            MediaUploadService.stop(ctx)
        } else {
            val top = active.first()
            val noun = if (top.isVideo) "video" else "foto"
            val label = "${top.stage.label} $noun..."
            MediaUploadService.updateProgress(ctx, label, top.progressPct)
        }
    }
}
