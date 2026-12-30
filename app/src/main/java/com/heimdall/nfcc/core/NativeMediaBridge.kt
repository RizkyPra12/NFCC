package com.heimdall.nfcc.core

import android.graphics.Bitmap
import android.util.Log

/**
 * JNI bridge to `libnfcc_media.so` for fast RGBA bitmap crop/resize.
 */
object NativeMediaBridge {
    private const val TAG = "NativeMediaBridge"

    val isAvailable: Boolean = runCatching {
        System.loadLibrary("nfcc_media")
        true
    }.onFailure {
        Log.w(TAG, "libnfcc_media unavailable, using Kotlin fallbacks: ${it.message}")
    }.getOrDefault(false)

    @JvmStatic
    private external fun nativeResizeRgbaBitmap(srcBitmap: Bitmap, dstBitmap: Bitmap): Boolean

    @JvmStatic
    private external fun nativeCropResizeRgbaBitmap(
        srcBitmap: Bitmap,
        dstBitmap: Bitmap,
        srcX: Int,
        srcY: Int,
        srcW: Int,
        srcH: Int
    ): Boolean

    fun resizeBitmapFast(src: Bitmap, dstWidth: Int, dstHeight: Int): Bitmap? {
        if (!isAvailable || src.isRecycled || dstWidth <= 0 || dstHeight <= 0) return null
        if (src.config != Bitmap.Config.ARGB_8888) return null
        val dst = runCatching {
            Bitmap.createBitmap(dstWidth, dstHeight, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return null

        val ok = runCatching {
            nativeResizeRgbaBitmap(src, dst)
        }.getOrDefault(false)

        return if (ok) dst else {
            if (!dst.isRecycled) dst.recycle()
            null
        }
    }

    fun cropResizeBitmapFast(
        src: Bitmap,
        srcX: Int,
        srcY: Int,
        srcW: Int,
        srcH: Int,
        dstWidth: Int,
        dstHeight: Int
    ): Bitmap? {
        if (!isAvailable || src.isRecycled || srcW <= 0 || srcH <= 0 || dstWidth <= 0 || dstHeight <= 0) {
            return null
        }
        if (src.config != Bitmap.Config.ARGB_8888) return null
        val dst = runCatching {
            Bitmap.createBitmap(dstWidth, dstHeight, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: return null

        val ok = runCatching {
            nativeCropResizeRgbaBitmap(src, dst, srcX, srcY, srcW, srcH)
        }.getOrDefault(false)

        return if (ok) dst else {
            if (!dst.isRecycled) dst.recycle()
            null
        }
    }
}
