package com.heimdall.nfcc.core

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Reuses MediaImageLoader disk cache to save photos/videos to gallery (API 29+ MediaStore,
 * zero permissions) or share them with proper file extension via FileProvider.
 */
object MediaSaver {
    private const val TAG = "MediaSaver"
    private const val SHARED_CACHE_DIR = "shared_media"
    private const val SHARE_RETENTION_MS = 24L * 60L * 60L * 1000L

    suspend fun saveToGallery(
        context: Context,
        url: String,
        isVideo: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cached = MediaImageLoader.getOrDownloadFile(context, url)
                ?: throw IllegalStateException("Media kedaluwarsa atau gagal diunduh")
            val (ext, mime) = detectExtensionAndMime(cached, isVideo)
            val fileName = "NFCC_${System.currentTimeMillis()}.$ext"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = if (isVideo) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
                val relPath = if (isVideo) "${Environment.DIRECTORY_MOVIES}/NFCC" else "${Environment.DIRECTORY_PICTURES}/NFCC"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(collection, values)
                    ?: throw IllegalStateException("Gagal membuat entri galeri")
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        cached.inputStream().use { input -> input.copyTo(out, 32 * 1024) }
                    } ?: throw IllegalStateException("Gagal menulis file galeri")
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                } catch (e: Throwable) {
                    runCatching { context.contentResolver.delete(uri, null, null) }
                    throw e
                }
                AppLogger.file(TAG, "saved MediaStore $relPath/$fileName bytes=${cached.length()}")
                fileName
            } else {
                val dir = context.getExternalFilesDir(
                    if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
                ) ?: context.filesDir
                val nfccDir = File(dir, "NFCC").apply { mkdirs() }
                val out = File(nfccDir, fileName)
                cached.copyTo(out, overwrite = true)
                AppLogger.file(TAG, "saved legacy ${out.absolutePath} bytes=${out.length()}")
                fileName
            }
        }.onFailure {
            AppLogger.error(TAG, "saveToGallery fail: ${it.message}")
        }
    }

    suspend fun shareMedia(
        context: Context,
        url: String,
        isVideo: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cached = MediaImageLoader.getOrDownloadFile(context, url)
                ?: throw IllegalStateException("Media kedaluwarsa atau gagal diunduh")
            val (ext, mime) = detectExtensionAndMime(cached, isVideo)
            val shareDir = File(context.cacheDir, SHARED_CACHE_DIR).apply { mkdirs() }
            pruneOldShares(shareDir)
            val outFile = File(shareDir, "NFCC_${System.currentTimeMillis()}.$ext")
            cached.copyTo(outFile, overwrite = true)

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            AppLogger.file(TAG, "share ${outFile.name} mime=$mime bytes=${outFile.length()}")
            withContext(Dispatchers.Main) {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    clipData = ClipData.newUri(context.contentResolver, "NFCC Media", contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(
                    Intent.createChooser(sendIntent, "Bagikan media")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }.onFailure {
            AppLogger.error(TAG, "shareMedia fail: ${it.message}")
        }
    }

    private fun pruneOldShares(dir: File) {
        val cutoff = System.currentTimeMillis() - SHARE_RETENTION_MS
        runCatching {
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.lastModified() < cutoff) f.delete()
            }
        }
    }

    private fun detectExtensionAndMime(file: File, isVideo: Boolean): Pair<String, String> {
        val header = ByteArray(12)
        val read = runCatching {
            file.inputStream().use { it.read(header) }
        }.getOrDefault(0)
        if (read >= 12) {
            // RIFF....WEBP
            if (header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
                header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
                header[8] == 'W'.code.toByte() && header[9] == 'E'.code.toByte() &&
                header[10] == 'B'.code.toByte() && header[11] == 'P'.code.toByte()
            ) return "webp" to "image/webp"
            // ....ftyp (MP4/M4V/MOV)
            if (header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
                header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte()
            ) return "mp4" to "video/mp4"
        }
        if (read >= 4) {
            if (header[0] == 0x1A.toByte() && header[1] == 0x45.toByte() &&
                header[2] == 0xDF.toByte() && header[3] == 0xA3.toByte()
            ) return "webm" to "video/webm"
            if (header[0] == 0x89.toByte() && header[1] == 0x50.toByte() &&
                header[2] == 0x4E.toByte() && header[3] == 0x47.toByte()
            ) return "png" to "image/png"
            if (header[0] == 0x47.toByte() && header[1] == 0x49.toByte() &&
                header[2] == 0x46.toByte()
            ) return "gif" to "image/gif"
        }
        if (read >= 3 && header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()) {
            return "jpg" to "image/jpeg"
        }
        return if (isVideo) "mp4" to "video/mp4" else "webp" to "image/webp"
    }
}
