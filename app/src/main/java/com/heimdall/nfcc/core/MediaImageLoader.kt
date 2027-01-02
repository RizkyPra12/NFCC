package com.heimdall.nfcc.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.heimdall.nfcc.security.NativeRustBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlin.math.roundToInt

/**
 * Shared memory + disk image & animated GIF loader with TLS defaults, timeouts,
 * separate thumbnail vs full-res cache keys, and bounded disk cache eviction.
 */
object MediaImageLoader {
    private const val TAG = "MediaImageLoader"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val MAX_REDIRECTS = 3
    private const val MAX_DOWNLOAD_BYTES = 25L * 1024L * 1024L
    private const val MAX_DISK_CACHE_BYTES = 150L * 1024L * 1024L

    private val bitmapCache = LruCache<String, ImageBitmap>(64)

    fun getCachedBitmap(url: String, maxDim: Int): ImageBitmap? {
        if (url.isBlank()) return null
        return bitmapCache.get(cacheKey(url, maxDim))
    }

    suspend fun loadBitmap(
        context: Context,
        url: String,
        maxDim: Int = 720
    ): ImageBitmap? {
        if (url.isBlank()) return null
        val key = cacheKey(url, maxDim)
        bitmapCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            val file = getOrDownloadFile(context, url) ?: return@withContext null
            val decoded = decodeFileSampled(file, maxDim) ?: return@withContext null
            val imageBitmap = decoded.asImageBitmap()
            bitmapCache.put(key, imageBitmap)
            imageBitmap
        }
    }

    suspend fun loadAnimatedDrawable(
        context: Context,
        url: String
    ): Drawable? {
        if (url.isBlank()) return null
        return withContext(Dispatchers.IO) {
            val file = getOrDownloadFile(context, url) ?: return@withContext null
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(file)
                    ImageDecoder.decodeDrawable(source).also { drawable ->
                        if (drawable is AnimatedImageDrawable) {
                            drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                        }
                    }
                } else {
                    null
                }
            }.onFailure {
                Log.w(TAG, "Animated drawable decode failed: ${it.message}")
            }.getOrNull()
        }
    }

    fun getOrDownloadFile(context: Context, urlStr: String): File? {
        val dir = File(context.cacheDir, "media_cache")
        if (!dir.exists()) dir.mkdirs()
        val fileName = sha256Hex(urlStr.toByteArray(Charsets.UTF_8))
        val target = File(dir, fileName)
        if (target.exists() && target.length() > 0L) {
            runCatching { target.setLastModified(System.currentTimeMillis()) }
            return target
        }

        val t0 = System.currentTimeMillis()
        var currentUrl = urlStr.trim()
        repeat(MAX_REDIRECTS + 1) {
            var conn: HttpURLConnection? = null
            try {
                val url = URL(currentUrl)
                if (!url.protocol.equals("https", ignoreCase = true) ||
                    !NetworkSecurityHelper.isPublicResolvableHost(url.host)
                ) {
                    AppLogger.warn("MediaLoader", "Blocked unsafe media URL")
                    return null
                }
                AppLogger.netOut("MediaLoader", "GET", currentUrl)
                conn = (url.openConnection() as? HttpURLConnection) ?: return null
                if (conn is HttpsURLConnection) NetworkSecurityHelper.applyTlsDefaults(conn)
                conn.connectTimeout = CONNECT_TIMEOUT_MS
                conn.readTimeout = READ_TIMEOUT_MS
                conn.instanceFollowRedirects = false
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")?.takeIf { it.isNotBlank() } ?: return null
                    currentUrl = runCatching { URL(url, location).toString() }.getOrNull() ?: return null
                    return@repeat
                }
                if (code !in 200..299) {
                    Log.w(TAG, "HTTP $code loading media")
                    AppLogger.netIn("MediaLoader", "GET", currentUrl, code, ms = System.currentTimeMillis() - t0)
                    return null
                }
                if (conn.contentLengthLong > MAX_DOWNLOAD_BYTES) {
                    AppLogger.warn("MediaLoader", "Rejected oversized media (${conn.contentLengthLong}B)")
                    return null
                }
                val tmp = File(dir, "$fileName.tmp")
                var totalRead = 0L
                var exceeded = false
                conn.inputStream.use { input ->
                    tmp.outputStream().use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            totalRead += read
                            if (totalRead > MAX_DOWNLOAD_BYTES) {
                                exceeded = true
                                break
                            }
                            output.write(buf, 0, read)
                        }
                    }
                }
                if (exceeded) {
                    tmp.delete()
                    AppLogger.warn("MediaLoader", "Aborted oversized media download (>$MAX_DOWNLOAD_BYTES B)")
                    return null
                }
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                trimDiskCacheIfNeeded(dir, maxBytes = MAX_DISK_CACHE_BYTES)
                AppLogger.netIn("MediaLoader", "GET", currentUrl, code, bytes = target.length(), ms = System.currentTimeMillis() - t0)
                return target
            } catch (e: Exception) {
                Log.w(TAG, "Failed downloading media: ${e.message}")
                AppLogger.netIn("MediaLoader", "GET", currentUrl, -1, ms = System.currentTimeMillis() - t0, detail = e.message.orEmpty())
                return null
            } finally {
                conn?.disconnect()
            }
        }
        return null
    }

    private fun decodeFileSampled(file: File, maxDim: Int): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(file)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val largest = maxOf(w, h)
                if (maxDim > 0 && largest > maxDim) {
                    val ratio = maxDim.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (w * ratio).roundToInt().coerceAtLeast(1),
                        (h * ratio).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val largest = maxOf(decoded.width, decoded.height)
        if (maxDim > 0 && largest > maxDim) {
            val ratio = maxDim.toFloat() / largest.toFloat()
            val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
            val scaled = MediaCompressor.scaleBitmapBilinear(decoded, targetW, targetH)
            if (scaled !== decoded && !decoded.isRecycled) decoded.recycle()
            scaled
        } else {
            decoded
        }
    }.onFailure {
        Log.w(TAG, "Bitmap decode failed for ${file.name}: ${it.message}")
    }.getOrNull()

    private fun computeInSampleSize(srcW: Int, srcH: Int, maxDim: Int): Int {
        var sample = 1
        while ((srcW / (sample * 2)) >= maxDim || (srcH / (sample * 2)) >= maxDim) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun trimDiskCacheIfNeeded(
        dir: File,
        maxBytes: Long = MAX_DISK_CACHE_BYTES
    ) {
        runCatching {
            val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: return
            var total = files.sumOf { it.length() }
            if (total <= maxBytes) return
            val targetBytes = (maxBytes * 9L) / 10L
            val oldestFirst = files.sortedBy { it.lastModified() }
            for (f in oldestFirst) {
                if (total <= targetBytes) break
                total -= f.length()
                f.delete()
            }
        }
    }

    private fun cacheKey(url: String, maxDim: Int): String = "${maxDim}_$url"

    private fun sha256Hex(bytes: ByteArray): String {
        NativeRustBridge.sha256Hex(bytes)?.let { return it }
        return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
