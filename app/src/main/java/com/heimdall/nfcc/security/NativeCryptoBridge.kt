package com.heimdall.nfcc.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-Kotlin replacement for the prebuilt `libnfcc_native.so` binary.
 *
 * Works across all ABIs (arm64-v8a, armeabi-v7a, x86, x86_64) and lower Android
 * versions down to API 23/24 (including a pure-Kotlin PBKDF2-HMAC-SHA256 fallback
 * for Android < 8.0 / API 26 where `PBKDF2WithHmacSHA256` may not be registered).
 *
 * No API keys or secrets are embedded in this class.
 */
object NativeCryptoBridge {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val HMAC_KEY_ALIAS = "nfcc_hmac_master_key"
    private const val AES_KEY_ALIAS = "nfcc_aes_master_key"
    private const val FALLBACK_PREFS = "nfcc_crypto_fallback_prefs"
    private const val KEY_FALLBACK_HMAC = "fallback_hmac_key_hex"

    @JvmStatic
    fun nativeComputeSubscriptionSig(context: Any?, tier: String, expiresAt: Long): String {
        val ctx = context as? Context ?: return ""
        val key = getOrCreateHmacKey(ctx)
        val payload = "$tier|$expiresAt".toByteArray(Charsets.UTF_8)
        return hmacSha256(key, payload).toHex()
    }

    @JvmStatic
    fun nativeVerifySubscriptionSig(
        context: Any?,
        tier: String,
        expiresAt: Long,
        signature: String
    ): Boolean {
        if (signature.isBlank()) return false
        val expected = nativeComputeSubscriptionSig(context, tier, expiresAt)
        if (expected.isEmpty()) return false
        val a = expected.lowercase().toByteArray(Charsets.UTF_8)
        val b = signature.lowercase().toByteArray(Charsets.UTF_8)
        return NativeRustBridge.constantTimeEquals(a, b) ?: MessageDigest.isEqual(a, b)
    }

    @JvmStatic
    fun nativeEncryptWithMasterKey(context: Any?, plaintext: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val key = getOrCreateAesKey()
        cipher.init(Cipher.ENCRYPT_MODE, key)
        if (aad.isNotEmpty()) cipher.updateAAD(aad)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(4 + iv.size + ciphertext.size)
            .putInt(iv.size)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    @JvmStatic
    fun nativeDecryptWithMasterKey(context: Any?, payload: ByteArray, aad: ByteArray): ByteArray? {
        if (payload.size < 4 + 12 + 16) return null
        return runCatching {
            val buf = ByteBuffer.wrap(payload)
            val ivLen = buf.int
            if (ivLen !in 12..32 || payload.size < 4 + ivLen + 16) return@runCatching null
            val iv = ByteArray(ivLen)
            buf.get(iv)
            val ciphertext = ByteArray(buf.remaining())
            buf.get(ciphertext)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
            if (aad.isNotEmpty()) cipher.updateAAD(aad)
            cipher.doFinal(ciphertext)
        }.getOrNull()
    }

    @JvmStatic
    fun nativePbkdf2Hash(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val pwBytes = String(password).toByteArray(Charsets.UTF_8)
        try {
            NativeRustBridge.pbkdf2Sha256(pwBytes, salt, iterations, 32)?.let { return it }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val spec = PBEKeySpec(password, salt, iterations, 256)
                try {
                    return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                        .generateSecret(spec)
                        .encoded
                } catch (_: Exception) {
                    // Fall through to pure-Kotlin HMAC-SHA256 implementation
                } finally {
                    spec.clearPassword()
                }
            }
            return pbkdf2HmacSha256Pure(pwBytes, salt, iterations, 32)
        } finally {
            pwBytes.fill(0)
        }
    }

    @JvmStatic
    fun nativePbkdf2Verify(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
        expectedHash: ByteArray
    ): Boolean {
        val actual = nativePbkdf2Hash(password, salt, iterations)
        return try {
            NativeRustBridge.constantTimeEquals(actual, expectedHash)
                ?: MessageDigest.isEqual(actual, expectedHash)
        } finally {
            actual.fill(0)
        }
    }

    @JvmStatic
    fun nativeSha256Hex(data: ByteArray): String {
        NativeRustBridge.sha256Hex(data)?.let { return it }
        return MessageDigest.getInstance("SHA-256").digest(data).toHex()
    }

    private fun getOrCreateHmacKey(context: Context): SecretKey {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                (ks.getKey(HMAC_KEY_ALIAS, null) as? SecretKey)?.let { return it }
                val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
                gen.init(
                    KeyGenParameterSpec.Builder(
                        HMAC_KEY_ALIAS,
                        KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                    ).build()
                )
                return gen.generateKey()
            } catch (_: Exception) {
                // Fall back to app-private generated key on devices with broken Keystore implementations
            }
        }
        val prefs = context.getSharedPreferences(FALLBACK_PREFS, Context.MODE_PRIVATE)
        val existingHex = prefs.getString(KEY_FALLBACK_HMAC, null)
        val raw = if (!existingHex.isNullOrBlank()) {
            existingHex.hexToBytes()
        } else {
            ByteArray(32).also {
                SecureRandom().nextBytes(it)
                prefs.edit().putString(KEY_FALLBACK_HMAC, it.toHex()).apply()
            }
        }
        return SecretKeySpec(raw, "HmacSHA256")
    }

    private fun getOrCreateAesKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(AES_KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                AES_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun hmacSha256(key: SecretKey, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").apply { init(key) }.doFinal(data)

    private fun hmacSha256(keyBytes: ByteArray, data: ByteArray): ByteArray {
        NativeRustBridge.hmacSha256(keyBytes, data)?.let { return it }
        return hmacSha256(SecretKeySpec(keyBytes, "HmacSHA256"), data)
    }

    /** RFC 2898 PBKDF2-HMAC-SHA256 for Android < 8.0 (API 26) compatibility. */
    private fun pbkdf2HmacSha256Pure(
        password: ByteArray,
        salt: ByteArray,
        iterations: Int,
        keyLengthBytes: Int
    ): ByteArray {
        val hLen = 32
        val blocks = (keyLengthBytes + hLen - 1) / hLen
        val out = ByteArray(blocks * hLen)
        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(password, "HmacSHA256"))
        }

        for (block in 1..blocks) {
            val intBlock = byteArrayOf(
                ((block ushr 24) and 0xFF).toByte(),
                ((block ushr 16) and 0xFF).toByte(),
                ((block ushr 8) and 0xFF).toByte(),
                (block and 0xFF).toByte()
            )
            mac.reset()
            mac.update(salt)
            var u = mac.doFinal(intBlock)
            val t = u.copyOf()
            for (i in 1 until iterations) {
                mac.reset()
                u = mac.doFinal(u)
                for (j in 0 until hLen) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, out, (block - 1) * hLen, hLen)
            u.fill(0)
            t.fill(0)
        }
        return out.copyOf(keyLengthBytes)
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytes(): ByteArray =
        ByteArray(length / 2) { i -> substring(i * 2, i * 2 + 2).toInt(16).toByte() }
}
