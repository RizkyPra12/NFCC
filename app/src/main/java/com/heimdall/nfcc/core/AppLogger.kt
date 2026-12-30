package com.heimdall.nfcc.core

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.heimdall.nfcc.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dev-build-only append-only logger.
 * Every public method immediately returns when BuildConfig.ENABLE_APP_LOG is false.
 * Writes batched lines to Documents/NFCC/log/nfcc-YYYY-MM-DD.log via MediaStore (API 29+),
 * with automatic fallback to app-external log/ if MediaStore append fails.
 */
object AppLogger {
    private const val MAX_RING_LINES = 1000
    private const val FLUSH_BATCH_SIZE = 16
    private const val FLUSH_INTERVAL_MS = 2_500L
    private const val MAX_FILE_BYTES = 5L * 1024L * 1024L
    private const val RETENTION_MS = 7L * 24L * 60L * 60L * 1000L
    private const val RELATIVE_LOG_DIR = "Documents/NFCC/log"

    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val BEARER_REGEX = Regex("""(?i)\b(Bearer|Basic)\s+[A-Za-z0-9._~+/=-]+""")
    private val AUTH_HEADER_REGEX = Regex("""(?i)\bAuthorization\s*[:=]\s*[^\s,;]+""")
    private val JWT_REGEX = Regex("""\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b""")
    private val EMAIL_REGEX = Regex("""\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b""")
    private val SECRET_KV_REGEX = Regex("""(?i)\b(pin|password|passcode|token|secret|apikey|api_key|code)\s*[:=]\s*[^\s,&;]+""")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lineChannel = Channel<String>(capacity = 512, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val ringBuffer = ArrayDeque<String>(MAX_RING_LINES)
    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines: StateFlow<List<String>> = _lines.asStateFlow()

    @Volatile
    private var appContext: Context? = null
    @Volatile
    private var initialized = false
    @Volatile
    private var cachedDay: String = ""
    @Volatile
    private var cachedMediaUri: Uri? = null
    @Volatile
    private var useFallbackDir = false

    fun init(context: Context) {
        if (!BuildConfig.ENABLE_APP_LOG || initialized) return
        initialized = true
        appContext = context.applicationContext

        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val msg = redactSensitive("${throwable::class.java.simpleName}: ${throwable.message.orEmpty()}").take(240)
            val line = formatLine("CRASH", thread.name, msg)
            appendRing(line)
            writeBatchSync(listOf(line))
            prevHandler?.uncaughtException(thread, throwable)
        }

        scope.launch {
            pruneOldLogs()
            val pending = ArrayList<String>(FLUSH_BATCH_SIZE)
            while (true) {
                val first = lineChannel.receiveCatching().getOrNull() ?: break
                pending.add(first)
                val urgent = first.contains("| WARN |") || first.contains("| ERROR |") || first.contains("| CRASH |")
                if (!urgent) {
                    val deadline = System.currentTimeMillis() + FLUSH_INTERVAL_MS
                    while (pending.size < FLUSH_BATCH_SIZE) {
                        val next = lineChannel.tryReceive().getOrNull()
                        if (next != null) {
                            pending.add(next)
                            if (next.contains("| WARN |") || next.contains("| ERROR |") || next.contains("| CRASH |")) break
                        } else if (System.currentTimeMillis() >= deadline) {
                            break
                        } else {
                            delay(250L)
                        }
                    }
                }
                writeBatchSync(pending)
                pending.clear()
            }
        }
        info("AppLogger", "init channel=${BuildConfig.BUILD_CHANNEL} label=${BuildConfig.BUILD_PHASE_LABEL}")
    }

    fun action(tag: String, msg: String) = log("ACTION", tag, msg)
    fun nav(tag: String, msg: String) = log("NAV", tag, msg)
    fun info(tag: String, msg: String) = log("INFO", tag, msg)
    fun warn(tag: String, msg: String) = log("WARN", tag, msg)
    fun error(tag: String, msg: String) = log("ERROR", tag, msg)
    fun notif(tag: String, msg: String) = log("NOTIF", tag, msg)
    fun file(tag: String, msg: String) = log("FILE", tag, msg)

    fun netOut(tag: String, method: String, rawUrl: String, bytes: Long = -1L) {
        if (!BuildConfig.ENABLE_APP_LOG) return
        val sizePart = if (bytes >= 0L) " reqBytes=$bytes" else ""
        log("NET-OUT", tag, "$method ${sanitizeUrl(rawUrl)}$sizePart")
    }

    fun netIn(
        tag: String,
        method: String,
        rawUrl: String,
        status: Int,
        bytes: Long = -1L,
        ms: Long = -1L,
        detail: String = ""
    ) {
        if (!BuildConfig.ENABLE_APP_LOG) return
        val sizePart = if (bytes >= 0L) " resBytes=$bytes" else ""
        val msPart = if (ms >= 0L) " ${ms}ms" else ""
        val detailPart = if (detail.isNotBlank()) " | ${detail.take(180)}" else ""
        val level = when {
            status < 0 || status >= 500 -> "ERROR"
            status >= 400 -> "WARN"
            else -> "NET-IN"
        }
        log(level, tag, "$method ${sanitizeUrl(rawUrl)} status=$status$sizePart$msPart$detailPart")
    }

    private fun sanitizeUrl(rawUrl: String): String {
        val base = rawUrl.trim().substringBefore('?').substringBefore('#')
        return try {
            val u = java.net.URI(base)
            val port = if (u.port > 0) ":${u.port}" else ""
            val path = u.rawPath.orEmpty().ifBlank { "/" }
            "${u.scheme ?: "https"}://${u.host.orEmpty()}$port$path"
        } catch (_: Exception) {
            base.take(120)
        }
    }

    private fun log(level: String, tag: String, msg: String) {
        if (!BuildConfig.ENABLE_APP_LOG) return
        val sanitized = redactSensitive(msg.replace('\n', ' ').replace('\r', ' ')).take(320)
        val line = formatLine(level, tag, sanitized)
        appendRing(line)
        lineChannel.trySend(line)
    }

    private fun redactSensitive(input: String): String {
        var s = BEARER_REGEX.replace(input, "$1 [REDACTED]")
        s = AUTH_HEADER_REGEX.replace(s, "Authorization:[REDACTED]")
        s = JWT_REGEX.replace(s, "[JWT]")
        s = EMAIL_REGEX.replace(s, "[EMAIL]")
        s = SECRET_KV_REGEX.replace(s, "$1=[REDACTED]")
        return s
    }

    fun currentLogFileName(): String = "nfcc-${today()}.log"

    fun clearLogs() {
        if (!BuildConfig.ENABLE_APP_LOG) return
        synchronized(ringBuffer) {
            ringBuffer.clear()
            _lines.value = emptyList()
        }
        scope.launch {
            val ctx = appContext ?: return@launch
            try {
                val file = fallbackLogFile(ctx)
                if (file.exists()) file.delete()
            } catch (_: Exception) {
            }
            cachedMediaUri?.let { uri ->
                runCatching { ctx.contentResolver.delete(uri, null, null) }
            }
            cachedMediaUri = null
        }
    }

    fun getShareableUri(context: Context): Uri? {
        if (!BuildConfig.ENABLE_APP_LOG) return null
        cachedMediaUri?.let { return it }
        val fallback = fallbackLogFile(context)
        if (!fallback.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", fallback)
        }.getOrNull()
    }

    private fun formatLine(level: String, tag: String, msg: String): String {
        val ts = synchronized(timeFmt) { timeFmt.format(Date()) }
        return "$ts | $level | $tag | $msg"
    }

    private fun today(): String = synchronized(dateFmt) { dateFmt.format(Date()) }

    private fun appendRing(line: String) {
        synchronized(ringBuffer) {
            if (ringBuffer.size >= MAX_RING_LINES) ringBuffer.removeFirst()
            ringBuffer.addLast(line)
            _lines.value = ringBuffer.toList()
        }
    }

    private fun writeBatchSync(batch: List<String>) {
        if (batch.isEmpty()) return
        val ctx = appContext ?: return
        val payload = (batch.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8)
        val day = today()
        if (day != cachedDay) {
            cachedDay = day
            cachedMediaUri = null
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !useFallbackDir) {
            try {
                val uri = ensureMediaStoreUri(ctx, "nfcc-$day.log")
                if (uri != null) {
                    ctx.contentResolver.openOutputStream(uri, "wa")?.use { out ->
                        out.write(payload)
                        out.flush()
                    }
                    return
                }
            } catch (_: Exception) {
                // Some OEM ROMs throw on MediaStore "wa" append; fall back cleanly.
                useFallbackDir = true
            }
        }

        runCatching {
            val file = fallbackLogFile(ctx, day)
            if (file.exists() && file.length() > MAX_FILE_BYTES) {
                file.writeText("--- rotated (>5MB) ---\n", Charsets.UTF_8)
            }
            FileOutputStream(file, true).use { out ->
                out.write(payload)
                out.flush()
            }
        }
    }

    private fun ensureMediaStoreUri(ctx: Context, fileName: String): Uri? {
        cachedMediaUri?.let { return it }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
        val args = arrayOf(fileName, "$RELATIVE_LOG_DIR/")
        ctx.contentResolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            selection,
            args,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(0)
                val uri = ContentUris.withAppendedId(collection, id)
                cachedMediaUri = uri
                return uri
            }
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_LOG_DIR)
        }
        val inserted = ctx.contentResolver.insert(collection, values)
        cachedMediaUri = inserted
        return inserted
    }

    private fun fallbackLogFile(ctx: Context, day: String = today()): File {
        val dir = File(ctx.getExternalFilesDir("log") ?: File(ctx.cacheDir, "log"), "nfcc_log")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "nfcc-$day.log")
    }

    private fun pruneOldLogs() {
        val ctx = appContext ?: return
        val cutoff = System.currentTimeMillis() - RETENTION_MS
        runCatching {
            val dir = fallbackLogFile(ctx).parentFile ?: return
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.lastModified() < cutoff) f.delete()
            }
        }
    }
}
