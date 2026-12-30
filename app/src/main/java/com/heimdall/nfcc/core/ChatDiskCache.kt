package com.heimdall.nfcc.core

import android.content.Context
import com.heimdall.nfcc.NFCCApplication
import com.heimdall.nfcc.model.Announcement
import com.heimdall.nfcc.model.BasicInfo
import com.heimdall.nfcc.model.Chat
import com.heimdall.nfcc.model.ChatMessage
import com.heimdall.nfcc.model.LinkPreviewInfo
import com.heimdall.nfcc.model.User
import com.heimdall.nfcc.security.NativeCryptoBridge
import com.heimdall.nfcc.security.NativeRustBridge
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Persists user profile, chats, announcements, and conversations as GZIP-compressed JSON
 * under `<noBackupFilesDir>/nfcc_chat_cache/<sanitized_uid>/`.
 */
object ChatDiskCache {
    private const val MAX_GUNZIP_BYTES = 16 * 1024 * 1024
    private val ENC_MAGIC = byteArrayOf(0x45, 0x4E, 0x43, 0x31) // "ENC1"
    private val UNSAFE_PATH_CHARS = Regex("[^a-zA-Z0-9_-]")

    fun getUserCacheDir(context: Context, uid: String): File {
        val base = context.noBackupFilesDir ?: context.filesDir
        val root = File(base, "nfcc_chat_cache")
        val safeUid = NativeRustBridge.sanitizeFilename(uid, 64)
            ?.replace('.', '_')
            ?.takeIf { it.isNotEmpty() }
            ?: UNSAFE_PATH_CHARS.replace(uid, "_").take(64).ifEmpty { "anon" }
        return File(root, safeUid)
    }

    fun getConversationFile(context: Context, uid: String, chatId: String): File {
        val dir = getUserCacheDir(context, uid)
        val hex = NativeRustBridge.sha256Hex(chatId.toByteArray(Charsets.UTF_8))
            ?: MessageDigest.getInstance("SHA-256").digest(chatId.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        val shortHex = hex.take(32)
        return File(dir, "conv_${shortHex}.json")
    }

    fun getCacheSizeBytes(context: Context): Long = try {
        context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    } catch (_: Exception) {
        0L
    }

    fun formatByteSize(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1_048_576L -> "${bytes / 1024L} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
    }

    fun writeGzipAtomic(file: File, content: String) {
        val parent = file.parentFile ?: return
        if (!parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${file.name}.tmp")
        try {
            val raw = content.toByteArray(Charsets.UTF_8)
            val baos = ByteArrayOutputStream(raw.size / 2)
            GZIPOutputStream(baos).use { it.write(raw) }
            val compressed = baos.toByteArray()
            val toWrite = runCatching {
                val encrypted = NativeCryptoBridge.nativeEncryptWithMasterKey(
                    NFCCApplication.appContext,
                    compressed,
                    file.name.toByteArray(Charsets.UTF_8)
                )
                ENC_MAGIC + encrypted
            }.getOrDefault(compressed)
            tmp.writeBytes(toWrite)
            if (!tmp.renameTo(file)) {
                file.writeBytes(toWrite)
                tmp.delete()
            }
        } catch (e: Exception) {
            AppLogger.warn("ChatDiskCache", "gzip/encrypt fallback for ${file.name}: ${e.message}")
            writePlainAtomic(file, content)
        }
    }

    fun writePlainAtomic(file: File, content: String) {
        val parent = file.parentFile ?: return
        if (!parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${file.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun readPossiblyGzipped(file: File): String {
        if (!file.exists() || file.length() == 0L) return ""
        return try {
            val storedBytes = file.readBytes()
            val rawBytes = if (
                storedBytes.size > 4 &&
                storedBytes[0] == ENC_MAGIC[0] &&
                storedBytes[1] == ENC_MAGIC[1] &&
                storedBytes[2] == ENC_MAGIC[2] &&
                storedBytes[3] == ENC_MAGIC[3]
            ) {
                NativeCryptoBridge.nativeDecryptWithMasterKey(
                    NFCCApplication.appContext,
                    storedBytes.copyOfRange(4, storedBytes.size),
                    file.name.toByteArray(Charsets.UTF_8)
                ) ?: return ""
            } else {
                storedBytes
            }
            if (rawBytes.size >= 2 && rawBytes[0] == 0x1F.toByte() && rawBytes[1] == 0x8B.toByte()) {
                NativeRustBridge.gunzipBounded(rawBytes, MAX_GUNZIP_BYTES)?.let {
                    return String(it, Charsets.UTF_8)
                }
                GZIPInputStream(rawBytes.inputStream()).bufferedReader(Charsets.UTF_8).use { reader ->
                    val chars = CharArray(8192)
                    val sb = StringBuilder()
                    var total = 0
                    while (true) {
                        val read = reader.read(chars)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_GUNZIP_BYTES) return ""
                        sb.append(chars, 0, read)
                    }
                    sb.toString()
                }
            } else {
                String(rawBytes, Charsets.UTF_8)
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun encodeUser(user: User): JSONObject = JSONObject().apply {
        put("userId", user.userId)
        put("username", user.username)
        put("onlineStatus", user.onlineStatus)
        put("lastSeenTimestamp", user.lastSeenTimestamp)
        put("name", user.basicInfo.name)
        put("dateOfBirth", user.basicInfo.dateOfBirth)
        put("gender", user.basicInfo.gender)
    }

    fun decodeUser(json: JSONObject): User = User(
        userId = json.optString("userId", ""),
        basicInfo = BasicInfo(
            name = json.optString("name", ""),
            dateOfBirth = json.optString("dateOfBirth", ""),
            gender = json.optString("gender", "")
        ),
        username = json.optString("username", ""),
        onlineStatus = json.optBoolean("onlineStatus", false),
        lastSeenTimestamp = json.optLong("lastSeenTimestamp", 0L)
    )

    fun encodeAnnouncements(list: List<Announcement>): JSONArray = JSONArray().apply {
        list.forEach { a ->
            put(JSONObject().apply {
                put("id", a.id)
                put("title", a.title)
                put("contentMarkdown", a.contentMarkdown)
                put("author", a.author)
                put("authorUid", a.authorUid)
                put("tag", a.tag)
                put("timestamp", a.timestamp)
            })
        }
    }

    fun decodeAnnouncements(array: JSONArray): List<Announcement> = buildList(array.length()) {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            add(
                Announcement(
                    id = obj.optString("id", ""),
                    title = obj.optString("title", ""),
                    contentMarkdown = obj.optString("contentMarkdown", ""),
                    author = obj.optString("author", "Rizky"),
                    authorUid = obj.optString("authorUid", ""),
                    tag = obj.optString("tag", ""),
                    timestamp = obj.optLong("timestamp", 0L)
                )
            )
        }
    }

    fun encodeChats(list: List<Chat>): JSONArray = JSONArray().apply {
        list.forEach { c ->
            put(JSONObject().apply {
                put("chatId", c.chatId)
                put("sender", c.sender)
                put("message", c.message)
                put("timestamp", c.timestamp)
                put("isSelfChat", c.isSelfChat)
                put("recipientUid", c.recipientUid)
                put("recipientUsername", c.recipientUsername)
                put("lastSenderUid", c.lastSenderUid)
                put("isOnline", c.isOnline)
                put("isGroup", c.isGroup)
                put("groupName", c.groupName)
                put("groupDescription", c.groupDescription)
                put("groupInviteCode", c.groupInviteCode)
            })
        }
    }

    fun decodeChats(array: JSONArray): List<Chat> = buildList(array.length()) {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            add(
                Chat(
                    chatId = obj.optString("chatId", ""),
                    sender = obj.optString("sender", ""),
                    message = obj.optString("message", ""),
                    timestamp = obj.optLong("timestamp", 0L),
                    isSelfChat = obj.optBoolean("isSelfChat", false),
                    recipientUid = obj.optString("recipientUid", ""),
                    recipientUsername = obj.optString("recipientUsername", ""),
                    lastSenderUid = obj.optString("lastSenderUid", ""),
                    isOnline = obj.optBoolean("isOnline", false),
                    isGroup = obj.optBoolean("isGroup", false),
                    groupName = obj.optString("groupName", ""),
                    groupDescription = obj.optString("groupDescription", ""),
                    groupInviteCode = obj.optString("groupInviteCode", "")
                )
            )
        }
    }

    fun encodeMessages(list: List<ChatMessage>): JSONArray = JSONArray().apply {
        list.forEach { m ->
            put(JSONObject().apply {
                put("messageId", m.messageId)
                put("senderId", m.senderId)
                put("senderUsername", m.senderUsername)
                put("text", m.text)
                put("timestamp", m.timestamp)
                put("isNote", m.isNote)
                put("status", m.status)
                put("isEdited", m.isEdited)
                m.repliedToMessageId?.let { put("repliedToMessageId", it) }
                m.repliedToMessageText?.let { put("repliedToMessageText", it) }
                m.repliedToSenderId?.let { put("repliedToSenderId", it) }
                m.repliedToSenderName?.let { put("repliedToSenderName", it) }
                if (m.reactions.isNotEmpty()) {
                    put("reactions", JSONObject().apply {
                        m.reactions.forEach { (k, v) -> put(k, v) }
                    })
                }
                m.linkPreview?.let { lp ->
                    put("linkPreview", JSONObject().apply {
                        put("url", lp.url)
                        put("domain", lp.domain)
                        put("title", lp.title)
                        put("description", lp.description)
                        put("imageUrl", lp.imageUrl)
                    })
                }
                m.gifUrl?.let { put("gifUrl", it) }
                m.gifPreviewUrl?.let { put("gifPreviewUrl", it) }
                if (m.gifWidth > 0) put("gifWidth", m.gifWidth)
                if (m.gifHeight > 0) put("gifHeight", m.gifHeight)
                m.gifSource?.let { put("gifSource", it) }
                m.mediaType?.let { put("mediaType", it) }
                m.mediaUrl?.let { put("mediaUrl", it) }
                m.mediaThumbnailUrl?.let { put("mediaThumbnailUrl", it) }
                if (m.mediaWidth > 0) put("mediaWidth", m.mediaWidth)
                if (m.mediaHeight > 0) put("mediaHeight", m.mediaHeight)
                if (m.mediaSizeBytes > 0) put("mediaSizeBytes", m.mediaSizeBytes)
                if (m.mediaDurationMs > 0) put("mediaDurationMs", m.mediaDurationMs)
                m.mediaCaption?.let { put("mediaCaption", it) }
                if (m.isSystemEvent) put("isSystemEvent", true)
                if (m.isPinned) put("isPinned", true)
                m.pinnedBy?.let { put("pinnedBy", it) }
                if (m.pinnedAt > 0) put("pinnedAt", m.pinnedAt)
                if (m.isForwarded) put("isForwarded", true)
            })
        }
    }

    fun decodeMessages(array: JSONArray): List<ChatMessage> = buildList(array.length()) {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val reactions = obj.optJSONObject("reactions")?.let { r ->
                buildMap(r.length()) {
                    r.keys().forEach { key -> put(key, r.optString(key, "")) }
                }
            } ?: emptyMap()

            val linkPreview = obj.optJSONObject("linkPreview")?.let { lp ->
                val url = lp.optString("url", "")
                if (url.isNotEmpty()) {
                    LinkPreviewInfo(
                        url = url,
                        domain = lp.optString("domain", ""),
                        title = lp.optString("title", ""),
                        description = lp.optString("description", ""),
                        imageUrl = lp.optString("imageUrl", "")
                    )
                } else null
            }

            fun optNonEmpty(key: String): String? =
                if (obj.has(key)) obj.optString(key).takeIf { it.isNotEmpty() } else null

            add(
                ChatMessage(
                    messageId = obj.optString("messageId", ""),
                    senderId = obj.optString("senderId", ""),
                    senderUsername = obj.optString("senderUsername", ""),
                    text = obj.optString("text", ""),
                    timestamp = obj.optLong("timestamp", 0L),
                    isNote = obj.optBoolean("isNote", false),
                    status = obj.optString("status", "SENT"),
                    reactions = reactions,
                    repliedToMessageId = if (obj.has("repliedToMessageId")) obj.optString("repliedToMessageId") else null,
                    repliedToMessageText = if (obj.has("repliedToMessageText")) obj.optString("repliedToMessageText") else null,
                    repliedToSenderId = if (obj.has("repliedToSenderId")) obj.optString("repliedToSenderId") else null,
                    repliedToSenderName = if (obj.has("repliedToSenderName")) obj.optString("repliedToSenderName") else null,
                    isEdited = obj.optBoolean("isEdited", false),
                    linkPreview = linkPreview,
                    isSystemEvent = obj.optBoolean("isSystemEvent", false),
                    gifUrl = optNonEmpty("gifUrl"),
                    gifPreviewUrl = optNonEmpty("gifPreviewUrl"),
                    gifWidth = obj.optInt("gifWidth", 0),
                    gifHeight = obj.optInt("gifHeight", 0),
                    gifSource = optNonEmpty("gifSource"),
                    mediaType = optNonEmpty("mediaType"),
                    mediaUrl = optNonEmpty("mediaUrl"),
                    mediaThumbnailUrl = optNonEmpty("mediaThumbnailUrl"),
                    mediaWidth = obj.optInt("mediaWidth", 0),
                    mediaHeight = obj.optInt("mediaHeight", 0),
                    mediaSizeBytes = obj.optLong("mediaSizeBytes", 0L),
                    mediaDurationMs = obj.optLong("mediaDurationMs", 0L),
                    mediaCaption = optNonEmpty("mediaCaption"),
                    isPinned = obj.optBoolean("isPinned", false),
                    pinnedBy = optNonEmpty("pinnedBy"),
                    pinnedAt = obj.optLong("pinnedAt", 0L),
                    isForwarded = obj.optBoolean("isForwarded", false)
                )
            )
        }
    }
}
