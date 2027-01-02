package com.heimdall.nfcc.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Client-side media decoding (EXIF/HEIC/Ultra-HDR safe), WebP photo compression,
 * dual-size profile pictures, and Jetpack Media3 Transformer hardware H.264 + AAC MP4 transcoding.
 */
object MediaCompressor {
    private const val TAG = "MediaCompressor"

    data class CompressedVideo(
        val bytes: ByteArray,
        val mimeType: String,
        val extension: String,
        val width: Int,
        val height: Int,
        val durationMs: Long,
        val thumbnailBytes: ByteArray? = null
    )

    fun decodeOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDim: Int = 1920
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val w = info.size.width
                    val h = info.size.height
                    val largest = max(w, h)
                    if (maxDim > 0 && largest > maxDim) {
                        val ratio = maxDim.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            max(1, (w * ratio).roundToInt()),
                            max(1, (h * ratio).roundToInt())
                        )
                    }
                }
            } catch (e: Throwable) {
                Log.w(TAG, "ImageDecoder failed for $uri, falling back to BitmapFactory: ${e.message}")
            }
        }

        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            if (rawBytes.isEmpty()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            val decoded = BitmapFactory.decodeByteArray(
                rawBytes,
                0,
                rawBytes.size,
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            ) ?: return null

            val orientation = runCatching {
                ExifInterface(ByteArrayInputStream(rawBytes))
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val matrix = Matrix().apply {
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                }
            }
            val rotated = if (!matrix.isIdentity) {
                val out = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                if (out !== decoded && !decoded.isRecycled) decoded.recycle()
                out
            } else {
                decoded
            }
            val scaled = scaleDownIfNeeded(rotated, maxDim)
            if (scaled !== rotated && !rotated.isRecycled) rotated.recycle()
            scaled
        } catch (e: Throwable) {
            AppLogger.error(TAG, "decodeOrientedBitmap failed: ${e.message}")
            null
        }
    }

    fun extractVideoMetadataAndThumb(context: Context, uri: Uri): Triple<Int, Int, Bitmap?> {
        var width = 0
        var height = 0
        var rotation = 0
        var thumb: Bitmap? = null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            thumb = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { frame ->
                val scaled = scaleDownIfNeeded(frame, 480)
                if (scaled !== frame && !frame.isRecycled) frame.recycle()
                scaled
            }
        } catch (e: Exception) {
            AppLogger.warn(TAG, "extractVideoMetadataAndThumb failed: ${e.message}")
        } finally {
            runCatching { retriever.release() }
        }
        val displayW = if (rotation == 90 || rotation == 270) height else width
        val displayH = if (rotation == 90 || rotation == 270) width else height
        return Triple(displayW, displayH, thumb)
    }

    fun compressBitmapToWebp(bitmap: Bitmap, maxDim: Int = 1920, quality: Int = 80): Triple<ByteArray, Int, Int> {
        val t0 = System.currentTimeMillis()
        val scaled = scaleDownIfNeeded(bitmap, maxDim)
        val outW = scaled.width
        val outH = scaled.height
        val bytes = encodeWebp(scaled, quality)
        if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
        AppLogger.file(TAG, "webp encode ${outW}x${outH} bytes=${bytes.size} ${System.currentTimeMillis() - t0}ms")
        return Triple(bytes, outW, outH)
    }

    fun compressPhotoToWebp(context: Context, uri: Uri, maxDim: Int = 1920, quality: Int = 80): ByteArray {
        val decoded = decodeOrientedBitmap(context, uri, maxDim)
            ?: throw IllegalStateException("Gagal membaca gambar dari perangkat")
        return try {
            val (bytes, _, _) = compressBitmapToWebp(decoded, maxDim, quality)
            bytes
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
    }

    fun compressProfilePictureDual(context: Context, uri: Uri, quality: Int = 82): Pair<ByteArray, ByteArray> {
        val decoded = decodeOrientedBitmap(context, uri, 1024)
            ?: throw IllegalStateException("Gagal membaca foto profil")
        return try {
            val large = centerCropScale(decoded, 512)
            val small = centerCropScale(large, 128)
            val bytes512 = encodeWebp(large, quality)
            val bytes128 = encodeWebp(small, quality)
            if (small !== large && !small.isRecycled) small.recycle()
            if (large !== decoded && !large.isRecycled) large.recycle()
            bytes512 to bytes128
        } finally {
            if (!decoded.isRecycled) decoded.recycle()
        }
    }

    fun compressVideoToWebm(
        context: Context,
        uri: Uri,
        onProgress: (Int) -> Unit = {},
        onCancelHandle: ((() -> Unit) -> Unit)? = null
    ): CompressedVideo {
        val originalMime = resolveMimeType(context, uri, fallback = "video/mp4")
        val originalExt = resolveExtension(originalMime)

        var srcWidth = 0
        var srcHeight = 0
        var durationMs = 0L
        var rotation = 0
        var thumbBytes: ByteArray? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            srcWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            srcHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { frame ->
                val scaled = scaleDownIfNeeded(frame, 480)
                thumbBytes = encodeWebp(scaled, 75)
                if (scaled !== frame && !scaled.isRecycled) scaled.recycle()
                if (!frame.isRecycled) frame.recycle()
            }
        } catch (e: Exception) {
            AppLogger.warn(TAG, "Video metadata inspect failed: ${e.message}")
        } finally {
            runCatching { retriever.release() }
        }

        val displayW = if (rotation == 90 || rotation == 270) srcHeight else srcWidth
        val displayH = if (rotation == 90 || rotation == 270) srcWidth else srcHeight
        val targetShortSide = selectTargetShortSide(displayW, displayH)
        val cancelled = AtomicBoolean(false)

        val result = transcodeWithMedia3(
            context = context,
            uri = uri,
            displayW = displayW,
            displayH = displayH,
            durationMs = durationMs,
            targetShortSide = targetShortSide,
            thumbBytes = thumbBytes,
            onProgress = onProgress,
            onCancelHandle = { innerCancel ->
                onCancelHandle?.invoke {
                    cancelled.set(true)
                    innerCancel()
                }
            }
        )
        if (cancelled.get()) {
            throw CancellationException("Video compression cancelled")
        }
        if (result != null) return result

        AppLogger.warn(TAG, "Media3 transcode failed; falling back to original stream")
        onProgress(100)
        val originalBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Gagal membaca file video")
        return CompressedVideo(
            bytes = originalBytes,
            mimeType = originalMime,
            extension = originalExt,
            width = displayW,
            height = displayH,
            durationMs = durationMs,
            thumbnailBytes = thumbBytes
        )
    }

    @OptIn(UnstableApi::class)
    private fun transcodeWithMedia3(
        context: Context,
        uri: Uri,
        displayW: Int,
        displayH: Int,
        durationMs: Long,
        targetShortSide: Int,
        thumbBytes: ByteArray?,
        onProgress: (Int) -> Unit,
        onCancelHandle: ((() -> Unit) -> Unit)? = null
    ): CompressedVideo? {
        val tempOut = File.createTempFile("nfcc_m3_", ".mp4", context.cacheDir)
        val latch = CountDownLatch(1)
        val mainHandler = Handler(Looper.getMainLooper())
        val cancelled = AtomicBoolean(false)
        var success = false
        var errorMsg: String? = null
        var transformerRef: Transformer? = null
        val t0 = System.currentTimeMillis()
        var lastPct = -1

        onCancelHandle?.invoke {
            if (cancelled.compareAndSet(false, true)) {
                mainHandler.post { runCatching { transformerRef?.cancel() } }
                latch.countDown()
            }
        }

        val progressHolder = ProgressHolder()
        val pollRunnable = object : Runnable {
            override fun run() {
                val tr = transformerRef ?: return
                val state = runCatching { tr.getProgress(progressHolder) }.getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val pct = progressHolder.progress.coerceIn(0, 99)
                    if (pct != lastPct) {
                        lastPct = pct
                        onProgress(pct)
                    }
                }
                if (latch.count > 0) {
                    mainHandler.postDelayed(this, 200L)
                }
            }
        }

        return try {
            val (outW, outH) = computeTargetDimensions(
                width = if (displayW > 0) displayW else 1280,
                height = if (displayH > 0) displayH else 720,
                maxShortSide = targetShortSide
            )
            AppLogger.file(TAG, "Media3 start ${displayW}x${displayH} -> ${outW}x${outH} dur=${durationMs}ms")

            mainHandler.post {
                try {
                    val listener = object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            success = true
                            latch.countDown()
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            errorMsg = "${exportException.errorCodeName}: ${exportException.message}"
                            latch.countDown()
                        }
                    }

                    val transformer = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(listener)
                        .build()
                    transformerRef = transformer

                    val effects = Effects(
                        emptyList(),
                        listOf(
                            Presentation.createForWidthAndHeight(
                                outW,
                                outH,
                                Presentation.LAYOUT_SCALE_TO_FIT
                            )
                        )
                    )
                    val editedItem = EditedMediaItem.Builder(MediaItem.fromUri(uri))
                        .setEffects(effects)
                        .build()

                    transformer.start(editedItem, tempOut.absolutePath)
                    mainHandler.postDelayed(pollRunnable, 200L)
                } catch (e: Throwable) {
                    errorMsg = "${e::class.java.simpleName}: ${e.message}"
                    latch.countDown()
                }
            }

            val finished = latch.await(120, TimeUnit.SECONDS)
            mainHandler.removeCallbacks(pollRunnable)
            val elapsed = System.currentTimeMillis() - t0

            if (cancelled.get()) {
                AppLogger.file(TAG, "Media3 cancelled after ${elapsed}ms")
                return null
            }
            if (!finished) {
                mainHandler.post { runCatching { transformerRef?.cancel() } }
                AppLogger.error(TAG, "Media3 timeout after ${elapsed}ms")
                return null
            }
            if (!success || !tempOut.exists() || tempOut.length() == 0L) {
                AppLogger.error(TAG, "Media3 fail ${elapsed}ms | ${errorMsg ?: "empty output"}")
                return null
            }

            val bytes = tempOut.readBytes()
            onProgress(100)
            AppLogger.file(TAG, "Media3 ok outBytes=${bytes.size} ${elapsed}ms")
            CompressedVideo(
                bytes = bytes,
                mimeType = "video/mp4",
                extension = "mp4",
                width = outW,
                height = outH,
                durationMs = durationMs,
                thumbnailBytes = thumbBytes
            )
        } catch (e: Throwable) {
            AppLogger.error(TAG, "Media3 exception: ${e::class.java.simpleName}: ${e.message}")
            null
        } finally {
            mainHandler.removeCallbacks(pollRunnable)
            runCatching { tempOut.delete() }
        }
    }

    private fun selectTargetShortSide(width: Int, height: Int): Int {
        val shortSide = min(width, height)
        val longSide = max(width, height)
        return when {
            shortSide >= 1080 || longSide >= 1920 -> 720
            shortSide >= 720 || longSide >= 1280 -> 720
            else -> 480
        }
    }

    private fun computeTargetDimensions(width: Int, height: Int, maxShortSide: Int): Pair<Int, Int> {
        val safeW = max(width, 2)
        val safeH = max(height, 2)
        val shortSide = min(safeW, safeH)
        val scale = if (shortSide > maxShortSide) maxShortSide.toDouble() / shortSide.toDouble() else 1.0
        val outW = makeEven((safeW * scale).roundToInt())
        val outH = makeEven((safeH * scale).roundToInt())
        return outW to outH
    }

    private fun makeEven(value: Int): Int {
        val clamped = max(2, value)
        return if (clamped % 2 == 0) clamped else clamped - 1
    }

    private fun computeInSampleSize(rawW: Int, rawH: Int, maxDim: Int): Int {
        var sample = 1
        if (rawW <= 0 || rawH <= 0 || maxDim <= 0) return sample
        while ((rawW / (sample * 2)) >= maxDim && (rawH / (sample * 2)) >= maxDim) {
            sample *= 2
        }
        return sample
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val largest = max(w, h)
        if (largest <= maxDim || maxDim <= 0) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newW = max(1, (w * ratio).roundToInt())
        val newH = max(1, (h * ratio).roundToInt())
        return scaleBitmapBilinear(bitmap, newW, newH)
    }

    private fun centerCropScale(bitmap: Bitmap, size: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val square = min(w, h)
        val xOffset = (w - square) / 2
        val yOffset = (h - square) / 2
        NativeMediaBridge.cropResizeBitmapFast(bitmap, xOffset, yOffset, square, square, size, size)?.let {
            return it
        }
        val cropped = if (w == square && h == square) bitmap else Bitmap.createBitmap(bitmap, xOffset, yOffset, square, square)
        val scaled = scaleBitmapBilinear(cropped, size, size)
        if (cropped !== bitmap && scaled !== cropped && !cropped.isRecycled) cropped.recycle()
        return scaled
    }

    // Iterative 2x halving before the final pass avoids aliasing when downscaling >2x.
    internal fun scaleBitmapBilinear(src: Bitmap, dstW: Int, dstH: Int): Bitmap {
        val targetW = max(1, dstW)
        val targetH = max(1, dstH)
        if (src.width == targetW && src.height == targetH) return src
        NativeMediaBridge.resizeBitmapFast(src, targetW, targetH)?.let { return it }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        var current = src
        while (current.width > targetW * 2 || current.height > targetH * 2) {
            val nextW = max(targetW, current.width / 2)
            val nextH = max(targetH, current.height / 2)
            val step = drawBitmapScaled(current, nextW, nextH, paint)
            if (current !== src && !current.isRecycled) current.recycle()
            current = step
        }
        val finalBitmap = drawBitmapScaled(current, targetW, targetH, paint)
        if (current !== src && !current.isRecycled) current.recycle()
        return finalBitmap
    }

    private fun drawBitmapScaled(src: Bitmap, dstW: Int, dstH: Int, paint: Paint): Bitmap {
        val out = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(
            src,
            Rect(0, 0, src.width, src.height),
            Rect(0, 0, dstW, dstH),
            paint
        )
        return out
    }

    @Suppress("DEPRECATION")
    private fun encodeWebp(bitmap: Bitmap, quality: Int): ByteArray {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        val out = ByteArrayOutputStream()
        bitmap.compress(format, quality.coerceIn(1, 100), out)
        return out.toByteArray()
    }

    private fun resolveMimeType(context: Context, uri: Uri, fallback: String): String {
        return context.contentResolver.getType(uri)?.takeIf { it.isNotBlank() } ?: fallback
    }

    private fun resolveExtension(mimeType: String): String {
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
            ?.takeIf { it.isNotBlank() }
            ?: when {
                mimeType.contains("webm", ignoreCase = true) -> "webm"
                mimeType.contains("quicktime", ignoreCase = true) -> "mov"
                mimeType.contains("3gpp", ignoreCase = true) -> "3gp"
                else -> "mp4"
            }
    }
}
