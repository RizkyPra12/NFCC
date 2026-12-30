package com.heimdall.nfcc.security

import android.util.Log

/**
 * JNI bridge to `libnfcc_rust.so` for memory-safe cryptography (with automatic zeroization
 * and constant-time comparisons) and bounded/non-regex parsers for untrusted inputs.
 */
object NativeRustBridge {
    private const val TAG = "NativeRustBridge"

    val isAvailable: Boolean = runCatching {
        System.loadLibrary("nfcc_rust")
        true
    }.onFailure {
        Log.w(TAG, "libnfcc_rust unavailable, using Kotlin fallbacks: ${it.message}")
    }.getOrDefault(false)

    @JvmStatic
    private external fun nativeSha256Hex(data: ByteArray): String?

    @JvmStatic
    private external fun nativeHmacSha256(key: ByteArray, data: ByteArray): ByteArray?

    @JvmStatic
    private external fun nativePbkdf2Sha256(
        password: ByteArray,
        salt: ByteArray,
        iterations: Int,
        keyLen: Int
    ): ByteArray?

    @JvmStatic
    private external fun nativeVerifyPinPbkdf2(
        pin: ByteArray,
        salt: ByteArray,
        iterations: Int,
        expectedHex: String
    ): Boolean

    @JvmStatic
    private external fun nativeConstantTimeEquals(a: ByteArray, b: ByteArray): Boolean

    @JvmStatic
    private external fun nativeParseOpenGraphHtml(htmlBytes: ByteArray): Array<String>?

    @JvmStatic
    private external fun nativeIsDisallowedHost(host: String): Boolean

    @JvmStatic
    private external fun nativeSanitizeFilename(raw: String, maxLen: Int): String?

    @JvmStatic
    private external fun nativeGunzipBounded(input: ByteArray, maxOutputBytes: Int): ByteArray?

    fun sha256Hex(data: ByteArray): String? {
        if (!isAvailable) return null
        return runCatching { nativeSha256Hex(data) }.getOrNull()
    }

    fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray? {
        if (!isAvailable) return null
        return runCatching { nativeHmacSha256(key, data) }.getOrNull()
    }

    fun pbkdf2Sha256(password: ByteArray, salt: ByteArray, iterations: Int, keyLen: Int): ByteArray? {
        if (!isAvailable || iterations <= 0 || keyLen <= 0) return null
        return runCatching { nativePbkdf2Sha256(password, salt, iterations, keyLen) }.getOrNull()
    }

    fun verifyPinPbkdf2(pin: ByteArray, salt: ByteArray, iterations: Int, expectedHex: String): Boolean? {
        if (!isAvailable || iterations <= 0 || expectedHex.isBlank()) return null
        return runCatching { nativeVerifyPinPbkdf2(pin, salt, iterations, expectedHex) }.getOrNull()
    }

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean? {
        if (!isAvailable) return null
        return runCatching { nativeConstantTimeEquals(a, b) }.getOrNull()
    }

    fun parseOpenGraphHtml(htmlBytes: ByteArray): Triple<String, String, String>? {
        if (!isAvailable) return null
        return runCatching {
            val arr = nativeParseOpenGraphHtml(htmlBytes) ?: return@runCatching null
            if (arr.size < 3) return@runCatching null
            Triple(arr[0], arr[1], arr[2])
        }.getOrNull()
    }

    fun isDisallowedHost(host: String): Boolean? {
        if (!isAvailable) return null
        return runCatching { nativeIsDisallowedHost(host) }.getOrNull()
    }

    fun sanitizeFilename(raw: String, maxLen: Int = 64): String? {
        if (!isAvailable) return null
        return runCatching { nativeSanitizeFilename(raw, maxLen) }.getOrNull()
    }

    fun gunzipBounded(input: ByteArray, maxOutputBytes: Int): ByteArray? {
        if (!isAvailable || maxOutputBytes <= 0) return null
        return runCatching { nativeGunzipBounded(input, maxOutputBytes) }.getOrNull()
    }
}
