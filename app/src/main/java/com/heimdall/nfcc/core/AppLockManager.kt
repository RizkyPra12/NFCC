package com.heimdall.nfcc.core

import android.content.Context
import android.os.SystemClock
import androidx.biometric.BiometricManager
import com.heimdall.nfcc.security.NativeCryptoBridge
import com.heimdall.nfcc.security.NativeRustBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays

/**
 * Manages PIN (PBKDF2-HMAC-SHA256) and biometric app lock, auto-lock timeouts,
 * and dual-clock (monotonic + wall) escalating lockout against brute-force attempts.
 */
object AppLockManager {
    private const val PREFS_NAME = "nfcc_app_lock_prefs"
    private const val KEY_LOCK_ENABLED = "key_lock_enabled"
    private const val KEY_PIN_HASH = "key_pin_hash"
    private const val KEY_PIN_SALT = "key_pin_salt"
    private const val KEY_BIOMETRIC_ENABLED = "key_biometric_enabled"
    private const val KEY_AUTO_LOCK_TIMEOUT = "key_auto_lock_timeout"
    private const val KEY_FAILED_ATTEMPTS = "key_failed_attempts"
    private const val KEY_LOCKOUT_UNTIL_ELAPSED = "key_lockout_until_elapsed"
    private const val KEY_LOCKOUT_UNTIL_WALL = "key_lockout_until_wall"

    private const val PBKDF2_ITERATIONS = 120_000
    private const val MAX_FAILED_ATTEMPTS = 3
    private const val MAX_LOCKOUT_DURATION_MS = 7_200_000L // 2 hours
    private const val GRACE_PERIOD_MS = 180_000L

    private fun lockoutDurationForAttempts(attempts: Int): Long = when {
        attempts >= 12 -> 7_200_000L // 2 hours
        attempts >= 9 -> 1_800_000L  // 30 minutes
        attempts >= 6 -> 300_000L    // 5 minutes
        else -> 60_000L              // 1 minute
    }

    @Volatile
    private var pausedAtElapsed: Long = 0L

    @Volatile
    private var bypassUntilElapsed: Long = 0L

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _isLockEnabled = MutableStateFlow(false)
    val isLockEnabled: StateFlow<Boolean> = _isLockEnabled.asStateFlow()

    fun isEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_LOCK_ENABLED, false) &&
            !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()
        if (_isLockEnabled.value != enabled) {
            _isLockEnabled.value = enabled
        }
        return enabled
    }

    fun getAutoLockTimeoutMs(context: Context): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_AUTO_LOCK_TIMEOUT, 0L)

    fun setAutoLockTimeoutMs(context: Context, timeoutMs: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_AUTO_LOCK_TIMEOUT, timeoutMs.coerceAtLeast(0L))
            .apply()
    }

    @Synchronized
    fun setupPin(context: Context, pin: String, enableBiometric: Boolean) {
        val salt = generateSaltHex()
        val hash = hashPinPbkdf2(pin, salt)
        val actualBiometric = enableBiometric && isBiometricAvailable(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .putBoolean(KEY_LOCK_ENABLED, true)
            .putBoolean(KEY_BIOMETRIC_ENABLED, actualBiometric)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_ELAPSED, 0L)
            .putLong(KEY_LOCKOUT_UNTIL_WALL, 0L)
            .apply()
        _isLockEnabled.value = true
        _isUnlocked.value = true
    }

    @Synchronized
    fun disableLock(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOCK_ENABLED, false)
            .remove(KEY_PIN_HASH)
            .remove(KEY_PIN_SALT)
            .putBoolean(KEY_BIOMETRIC_ENABLED, false)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_ELAPSED, 0L)
            .putLong(KEY_LOCKOUT_UNTIL_WALL, 0L)
            .apply()
        bypassUntilElapsed = 0L
        pausedAtElapsed = 0L
        _isLockEnabled.value = false
        _isUnlocked.value = true
    }

    fun lockNow() {
        bypassUntilElapsed = 0L
        _isUnlocked.value = false
    }

    fun isBiometricAvailable(context: Context): Boolean =
        BiometricManager.from(context)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL) ==
            BiometricManager.BIOMETRIC_SUCCESS

    fun isBiometricEnabled(context: Context): Boolean =
        isBiometricAvailable(context) &&
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_BIOMETRIC_ENABLED, false)

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        val actual = enabled && isBiometricAvailable(context)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BIOMETRIC_ENABLED, actual)
            .apply()
    }

    fun onAppPaused() {
        pausedAtElapsed = SystemClock.elapsedRealtime()
    }

    fun onAppStopped(context: Context) {
        if (!isEnabled(context)) return
        pausedAtElapsed = SystemClock.elapsedRealtime()
        if (pausedAtElapsed >= bypassUntilElapsed && getAutoLockTimeoutMs(context) == 0L) {
            _isUnlocked.value = false
        }
    }

    fun evaluateLockOnResume(context: Context): Boolean {
        if (!isEnabled(context)) return false
        val now = SystemClock.elapsedRealtime()
        if (now < bypassUntilElapsed) {
            bypassUntilElapsed = 0L
        } else {
            val timeout = getAutoLockTimeoutMs(context)
            if (timeout == 0L) {
                _isUnlocked.value = false
            } else if (pausedAtElapsed > 0L) {
                val elapsed = now - pausedAtElapsed
                if (elapsed < 0L || elapsed >= timeout) {
                    _isUnlocked.value = false
                }
            }
        }
        return !_isUnlocked.value
    }

    fun markUnlocked() {
        _isUnlocked.value = true
    }

    fun grantTemporaryBypass() {
        bypassUntilElapsed = SystemClock.elapsedRealtime() + GRACE_PERIOD_MS
    }

    fun getRemainingLockoutMs(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lockoutUntilElapsed = prefs.getLong(KEY_LOCKOUT_UNTIL_ELAPSED, 0L)
        val lockoutUntilWall = prefs.getLong(KEY_LOCKOUT_UNTIL_WALL, 0L)
        if (lockoutUntilElapsed <= 0L && lockoutUntilWall <= 0L) return 0L

        val attempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)
        val maxForTier = lockoutDurationForAttempts(attempts).coerceAtMost(MAX_LOCKOUT_DURATION_MS)
        val elapsedRem = if (lockoutUntilElapsed > 0L) {
            (lockoutUntilElapsed - SystemClock.elapsedRealtime()).coerceAtMost(maxForTier)
        } else 0L
        val wallRem = if (lockoutUntilWall > 0L) {
            (lockoutUntilWall - System.currentTimeMillis()).coerceAtMost(maxForTier)
        } else 0L
        val remaining = maxOf(elapsedRem, wallRem)
        return if (remaining > 0L) remaining else 0L
    }

    fun getRemainingLockoutSeconds(context: Context): Int {
        val ms = getRemainingLockoutMs(context)
        return if (ms > 0L) ((ms + 999L) / 1000L).toInt() else 0
    }

    @Synchronized
    fun verifyPin(context: Context, pin: String): Boolean {
        if (getRemainingLockoutMs(context) > 0L) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val salt = prefs.getString(KEY_PIN_SALT, "") ?: ""
        val storedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false

        val isPbkdf2 = storedHash.startsWith("pbkdf2$$PBKDF2_ITERATIONS$")
        val matches = if (isPbkdf2) {
            val expectedHex = storedHash.substringAfterLast('$')
            val pinBytes = pin.toByteArray(Charsets.UTF_8)
            val saltBytes = salt.toByteArray(Charsets.UTF_8)
            try {
                NativeRustBridge.verifyPinPbkdf2(pinBytes, saltBytes, PBKDF2_ITERATIONS, expectedHex)
                    ?: run {
                        val computedHash = hashPinPbkdf2(pin, salt)
                        MessageDigest.isEqual(
                            computedHash.toByteArray(Charsets.UTF_8),
                            storedHash.toByteArray(Charsets.UTF_8)
                        )
                    }
            } finally {
                Arrays.fill(pinBytes, 0.toByte())
                Arrays.fill(saltBytes, 0.toByte())
            }
        } else {
            val legacyInput = "$pin:$salt".toByteArray(Charsets.UTF_8)
            val digest = try {
                MessageDigest.getInstance("SHA-256").digest(legacyInput)
            } finally {
                Arrays.fill(legacyInput, 0.toByte())
            }
            try {
                val computed = digest.toHex()
                val a = computed.toByteArray(Charsets.UTF_8)
                val b = storedHash.toByteArray(Charsets.UTF_8)
                NativeRustBridge.constantTimeEquals(a, b) ?: MessageDigest.isEqual(a, b)
            } finally {
                Arrays.fill(digest, 0.toByte())
            }
        }
        if (matches) {
            if (!isPbkdf2) {
                val newSalt = generateSaltHex()
                prefs.edit()
                    .putString(KEY_PIN_SALT, newSalt)
                    .putString(KEY_PIN_HASH, hashPinPbkdf2(pin, newSalt))
                    .apply()
            }
            resetFailedAttempts(context)
            _isUnlocked.value = true
            return true
        }

        val attempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
        if (attempts < MAX_FAILED_ATTEMPTS) {
            prefs.edit().putInt(KEY_FAILED_ATTEMPTS, attempts).apply()
        } else {
            val lockoutMs = lockoutDurationForAttempts(attempts)
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, attempts)
                .putLong(KEY_LOCKOUT_UNTIL_ELAPSED, SystemClock.elapsedRealtime() + lockoutMs)
                .putLong(KEY_LOCKOUT_UNTIL_WALL, System.currentTimeMillis() + lockoutMs)
                .apply()
            AppMemoryCache.reset()
        }
        return false
    }

    @Synchronized
    fun resetFailedAttempts(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL_ELAPSED, 0L)
            .putLong(KEY_LOCKOUT_UNTIL_WALL, 0L)
            .apply()
    }

    @Synchronized
    fun clearAll(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        bypassUntilElapsed = 0L
        pausedAtElapsed = 0L
        _isLockEnabled.value = false
        _isUnlocked.value = false
    }

    private fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    private fun hashPinPbkdf2(pin: String, salt: String): String {
        val chars = pin.toCharArray()
        val saltBytes = salt.toByteArray(Charsets.UTF_8)
        var hash: ByteArray? = null
        return try {
            hash = NativeCryptoBridge.nativePbkdf2Hash(chars, saltBytes, PBKDF2_ITERATIONS)
            "pbkdf2$$PBKDF2_ITERATIONS$${hash.toHex()}"
        } finally {
            Arrays.fill(chars, '\u0000')
            Arrays.fill(saltBytes, 0.toByte())
            hash?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
