package com.heimdall.nfcc.core

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.heimdall.nfcc.BuildConfig
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.regex.Pattern
import java.util.zip.GZIPInputStream
import javax.net.ssl.HttpsURLConnection

/**
 * Version parsing, SSRF-safe HTTPS URL validation, SHA-256 / ZIP-magic / APK signing
 * certificate verification, and MediaFire redirect resolution for OTA updates.
 */
object OtaUpdateManager {
    enum class UpdateChannel(val key: String, val label: String) {
        STABLE("stable", "Stable"),
        INSIDER("insider", "Insider");

        companion object {
            fun fromKey(raw: String?): UpdateChannel =
                entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: STABLE
        }
    }

    val BUILD_CHANNEL: String = BuildConfig.BUILD_PHASE_LABEL
    private const val PINNED_CERT_SHA256 =
        "9412946bafa54fdf6da3cc57234a6afc6f2d24f67b0bacb0f3cf3684e361e2ba"

    private val VERSION_REGEX =
        Regex("^v?(\\d+(?:\\.\\d+)*)(?:[-_+])?([A-Za-z0-9._-]*?)(?:\\s*\\(Build\\s+(\\d+)\\))?$")
    private val UNSAFE_VERSION_CHARS = Regex("[^0-9A-Za-z._-]")

    private val MEDIAFIRE_PATTERNS = listOf(
        Pattern.compile("href\\s*=\\s*[\"'](https?://download\\d*\\.mediafire\\.com/[^\"'\\s<>]+)[\"']", Pattern.CASE_INSENSITIVE),
        Pattern.compile("[\"'](https?://download\\d*\\.mediafire\\.com/[^\"'\\s<>]+)[\"']", Pattern.CASE_INSENSITIVE),
        Pattern.compile("id\\s*=\\s*[\"']downloadButton[\"'][^>]*href\\s*=\\s*[\"']([^\"'\\s<>]+)[\"']", Pattern.CASE_INSENSITIVE),
        Pattern.compile("href\\s*=\\s*[\"']([^\"'\\s<>]+)[\"'][^>]*id\\s*=\\s*[\"']downloadButton[\"']", Pattern.CASE_INSENSITIVE),
        Pattern.compile("aria-label\\s*=\\s*[\"']Download file[\"'][^>]*href\\s*=\\s*[\"']([^\"'\\s<>]+)[\"']", Pattern.CASE_INSENSITIVE)
    )

    data class ParsedVersion(val numbers: List<Int>, val suffix: String, val buildNumber: Long)

    fun parseVersion(raw: String): ParsedVersion? {
        val match = VERSION_REGEX.matchEntire(raw.trim()) ?: return null
        val nums = match.groupValues[1].split(".").mapNotNull { it.toIntOrNull() }
        if (nums.isEmpty()) return null
        val suffix = match.groupValues[2]
        val build = match.groupValues[3].toLongOrNull() ?: 0L
        return ParsedVersion(nums, suffix, build)
    }

    fun getAppVersionCode(context: Context): Long = try {
        val info = getPackageInfoCompat(context.packageManager, context.packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
    } catch (_: Exception) {
        BuildConfig.VERSION_CODE.toLong()
    }

    fun getAppVersionName(context: Context): String = try {
        val raw = getPackageInfoCompat(context.packageManager, context.packageName, 0).versionName?.trim().orEmpty()
        if (raw.isNotEmpty()) raw.removePrefix("v") else "1.0.0"
    } catch (_: Exception) {
        "1.0.0"
    }

    fun formatVersionBuild(context: Context): String {
        val versionName = getAppVersionName(context)
        val versionCode = getAppVersionCode(context)
        return if (BuildConfig.BUILD_CHANNEL == "GA") {
            "$versionName (Build $versionCode)"
        } else {
            "$versionName $BUILD_CHANNEL (Build $versionCode)"
        }
    }

    fun phaseLabel(rawPhase: String?): String =
        when (rawPhase?.trim()?.uppercase(Locale.ROOT).orEmpty()) {
            "DEV" -> "Dev Build"
            "NIGHTLY" -> "Nightly"
            "ALPHA" -> "Alpha"
            "BETA" -> "Beta"
            "PR" -> "Pre-release"
            "RC" -> "Release Candidate"
            "GA", "" -> "Stable"
            else -> rawPhase!!.trim()
        }

    fun isPhaseAllowedForChannel(rawPhase: String?, channel: UpdateChannel): Boolean {
        val normalized = rawPhase?.trim()?.uppercase(Locale.ROOT).orEmpty()
        return when (channel) {
            UpdateChannel.STABLE -> normalized.isEmpty() || normalized == "GA"
            UpdateChannel.INSIDER -> normalized.isEmpty() || normalized in setOf("BETA", "PR", "RC", "GA")
        }
    }

    fun sanitizeVersionTag(raw: String): String {
        val cleaned = UNSAFE_VERSION_CHARS.replace(
            raw.trim().removePrefix("v").removePrefix("V"),
            "_"
        ).trimStart('.').take(32)
        return cleaned.ifEmpty { "unknown" }
    }

    fun isSafeHttpsUrl(rawUrl: String): Boolean {
        if (rawUrl.isBlank()) return false
        return try {
            val uri = URI(rawUrl.trim())
            uri.scheme.equals("https", ignoreCase = true) && !NetworkSecurityHelper.isDisallowedHost(uri.host)
        } catch (_: Exception) {
            false
        }
    }

    fun isMarkdownUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.contains('\n') || trimmed.contains(' ') || !isSafeHttpsUrl(trimmed)) return false
        val path = trimmed.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        return path.endsWith(".md") || path.endsWith(".markdown")
    }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        BufferedInputStream(FileInputStream(file), 65_536).use { input ->
            val buf = ByteArray(65_536)
            while (true) {
                val read = input.read(buf)
                if (read == -1) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun isValidApkZipMagic(file: File): Boolean = try {
        FileInputStream(file).use { input ->
            val hdr = ByteArray(4)
            input.read(hdr) == 4 &&
                hdr[0] == 0x50.toByte() &&
                hdr[1] == 0x4B.toByte() &&
                hdr[2] == 0x03.toByte() &&
                hdr[3] == 0x04.toByte()
        }
    } catch (_: Exception) {
        false
    }

    fun isInsideDirectory(file: File, dir: File): Boolean = try {
        file.canonicalPath.startsWith(dir.canonicalPath + File.separator)
    } catch (_: Exception) {
        false
    }

    fun verifyApkSignature(context: Context, apkFile: File): Boolean {
        return try {
            val pm = context.packageManager
            val installed = getSignerDigests(pm, context.packageName, isArchive = false)
            val candidate = getSignerDigests(pm, apkFile.absolutePath, isArchive = true)
            if (candidate.isEmpty()) return false
            if (installed.isNotEmpty() &&
                candidate.any { cand -> installed.any { inst -> MessageDigest.isEqual(cand, inst) } }
            ) {
                return true
            }
            candidate.any { it.toHex().equals(PINNED_CERT_SHA256, ignoreCase = true) }
        } catch (_: Exception) {
            false
        }
    }

    fun resolveMediafireDirectUrl(initialUrl: String): String? {
        var current = initialUrl
        repeat(5) {
            if (!isSafeHttpsUrl(current)) return null
            val url = URL(current)
            if (!NetworkSecurityHelper.isPublicResolvableHost(url.host)) return null
            val conn = (url.openConnection() as HttpURLConnection).apply {
                if (this is HttpsURLConnection) NetworkSecurityHelper.applyTlsDefaults(this)
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                )
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Encoding", "gzip, deflate")
            }
            try {
                when (val code = conn.responseCode) {
                    in 300..399 -> {
                        val location = conn.getHeaderField("Location") ?: return null
                        current = URL(url, location).toString()
                    }
                    200 -> {
                        val html = conn.inputStream.use { raw ->
                            val stream = if ("gzip".equals(conn.contentEncoding, ignoreCase = true)) {
                                GZIPInputStream(raw)
                            } else raw
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var total = 0
                            while (true) {
                                val r = stream.read(buf)
                                if (r == -1) break
                                total += r
                                if (total > 524_288) break
                                out.write(buf, 0, r)
                            }
                            out.toString("UTF-8")
                        }
                        for (pattern in MEDIAFIRE_PATTERNS) {
                            val m = pattern.matcher(html)
                            if (m.find()) {
                                val match = m.group(1)
                                if (!match.isNullOrBlank() && isSafeHttpsUrl(match)) return match
                            }
                        }
                        return null
                    }
                    else -> return null
                }
            } finally {
                conn.disconnect()
            }
        }
        return null
    }

    private fun getSignerDigests(pm: PackageManager, target: String, isArchive: Boolean): List<ByteArray> {
        val digest = MessageDigest.getInstance("SHA-256")
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (isArchive) {
                pm.getPackageArchiveInfo(target, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(target, PackageManager.GET_SIGNING_CERTIFICATES)
            }
        } else {
            @Suppress("DEPRECATION")
            if (isArchive) {
                pm.getPackageArchiveInfo(target, PackageManager.GET_SIGNATURES)
            } else {
                pm.getPackageInfo(target, PackageManager.GET_SIGNATURES)
            }
        } ?: return emptyList()

        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            if (signingInfo != null) {
                if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
                else signingInfo.signingCertificateHistory
            } else {
                @Suppress("DEPRECATION")
                info.signatures
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: emptyArray()

        return sigs.map { digest.digest(it.toByteArray()) }
    }

    private fun getPackageInfoCompat(pm: PackageManager, pkg: String, flags: Int): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, flags)
        }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
