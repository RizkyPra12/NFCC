package com.heimdall.nfcc.core

import android.content.Context
import com.heimdall.nfcc.NFCCApplication
import com.heimdall.nfcc.model.AiSubscriptionPlan
import com.heimdall.nfcc.security.NativeCryptoBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * SharedPreferences store for reactive UI settings (theme/font scale), HMAC-verified AI subscription cache,
 * master-key-encrypted chat drafts, and per-user chat metadata (read cursors, pins, mutes, blocks).
 * Call [clearAllUserDataOnLogout] on sign-out to wipe cached credentials, drafts, and local media caches.
 */
object AppSettingsPrefs {
    const val PREFS_NAME = "nfcc_settings_prefs"
    const val DRAFTS_PREFS_NAME = "nfcc_chat_drafts_prefs"

    const val KEY_THEME_MODE = "key_theme_mode"
    const val KEY_FONT_SCALE = "key_font_scale"
    const val KEY_METERED_OVERRIDE = "key_metered_override"
    const val KEY_UPDATE_CHANNEL = "update_channel"
    const val KEY_MY_REPORT_TICKETS = "key_my_report_tickets"
    const val KEY_BLOCKED_UIDS_SET = "key_blocked_uids_set"

    const val KEY_AI_PREMIUM_EXPIRES_AT = "key_ai_premium_expires_at"
    const val KEY_AI_TIER = "key_ai_tier"
    const val KEY_AI_SIGNATURE = "key_ai_signature"
    const val KEY_AI_SUB_TOKEN = "key_ai_sub_token"
    const val KEY_REDEEMED_CODES_SET = "key_redeemed_codes_set"
    const val KEY_AI_QUERY_TIMESTAMPS = "key_ai_query_timestamps"
    const val KEY_AI_CREDIT_LEDGER = "key_ai_credit_ledger"
    const val KEY_AI_USD_LEDGER = "key_ai_usd_ledger"
    const val KEY_REDEEM_FAILURES = "key_redeem_failures"
    const val KEY_REDEEM_LOCKOUT_ELAPSED = "key_redeem_lockout_elapsed"

    private val _themeMode = MutableStateFlow("system")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _fontScale = MutableStateFlow("default")
    val fontScale: StateFlow<String> = _fontScale.asStateFlow()

    private val _chatMetaVersion = MutableStateFlow(0)
    val chatMetaVersion: StateFlow<Int> = _chatMetaVersion.asStateFlow()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _themeMode.value = prefs.getString(KEY_THEME_MODE, "system") ?: "system"
        _fontScale.value = prefs.getString(KEY_FONT_SCALE, "default") ?: "default"
    }

    fun setThemeMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode)
            .apply()
        _themeMode.value = mode
    }

    fun setFontScale(context: Context, scale: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FONT_SCALE, scale)
            .apply()
        _fontScale.value = scale
    }

    fun getMeteredOverride(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_METERED_OVERRIDE, "auto") ?: "auto"

    fun getUpdateChannel(context: Context): OtaUpdateManager.UpdateChannel {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_UPDATE_CHANNEL, OtaUpdateManager.UpdateChannel.STABLE.key)
        return OtaUpdateManager.UpdateChannel.fromKey(raw)
    }

    fun setUpdateChannel(context: Context, channel: OtaUpdateManager.UpdateChannel) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_UPDATE_CHANNEL, channel.key)
            .apply()
    }

    fun isDataSaverActive(context: Context): Boolean = when (getMeteredOverride(context)) {
        "enabled" -> true
        "disabled" -> false
        else -> ResourceSentinel.state.value.isMeteredActive
    }

    fun getAiExpiresAt(context: Context): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_AI_PREMIUM_EXPIRES_AT, 0L)

    fun isAiPremiumActive(context: Context): Boolean {
        val expiresAt = getAiExpiresAt(context)
        if (expiresAt <= System.currentTimeMillis() && expiresAt != Long.MAX_VALUE) {
            return false
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val tier = prefs.getString(KEY_AI_TIER, "") ?: return false
        val sig = prefs.getString(KEY_AI_SIGNATURE, null)
        if (sig.isNullOrBlank()) return false

        val valid = try {
            NativeCryptoBridge.nativeVerifySubscriptionSig(
                NFCCApplication.appContext,
                tier,
                expiresAt,
                sig
            )
        } catch (_: SecurityException) {
            false
        }
        if (!valid) {
            clearAiSubscription(context)
        }
        return valid
    }

    fun getActiveAiPlan(context: Context): AiSubscriptionPlan? {
        if (!isAiPremiumActive(context)) return null
        val tier = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_AI_TIER, null)
        return AiSubscriptionPlan.fromId(tier) ?: AiSubscriptionPlan.ONE_MONTH
    }

    fun saveAiSubscription(
        context: Context,
        tier: String,
        expiresAt: Long,
        signature: String,
        subscriptionToken: String = ""
    ) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_AI_PREMIUM_EXPIRES_AT, expiresAt)
            .putString(KEY_AI_TIER, tier)
            .putString(KEY_AI_SIGNATURE, signature)
        if (subscriptionToken.isNotBlank()) {
            editor.putString(KEY_AI_SUB_TOKEN, subscriptionToken)
        } else {
            editor.remove(KEY_AI_SUB_TOKEN)
        }
        editor.apply()
    }

    fun buildSubscriptionHeader(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val token = prefs.getString(KEY_AI_SUB_TOKEN, "").orEmpty()
        if (token.isBlank()) return ""
        val plan = getActiveAiPlan(context) ?: return ""
        val expiresAt = getAiExpiresAt(context)
        return "${plan.tier.name}|${plan.id}|$expiresAt|$token"
    }

    fun clearAiSubscription(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_AI_PREMIUM_EXPIRES_AT)
            .remove(KEY_AI_TIER)
            .remove(KEY_AI_SIGNATURE)
            .remove(KEY_AI_SUB_TOKEN)
            .apply()
    }

    fun getChatDraft(context: Context, chatId: String): String {
        if (chatId.isBlank()) return ""
        val raw = context.getSharedPreferences(DRAFTS_PREFS_NAME, Context.MODE_PRIVATE)
            .getString("draft_$chatId", "") ?: ""
        if (raw.isEmpty() || !raw.startsWith("enc:")) return raw
        return runCatching {
            val payload = android.util.Base64.decode(raw.removePrefix("enc:"), android.util.Base64.NO_WRAP)
            val plain = NativeCryptoBridge.nativeDecryptWithMasterKey(
                context,
                payload,
                "draft_$chatId".toByteArray(Charsets.UTF_8)
            )
            if (plain != null) String(plain, Charsets.UTF_8) else ""
        }.getOrDefault("")
    }

    fun saveChatDraft(context: Context, chatId: String, text: String) {
        if (chatId.isBlank()) return
        val prefs = context.getSharedPreferences(DRAFTS_PREFS_NAME, Context.MODE_PRIVATE)
        if (text.isEmpty()) {
            prefs.edit().remove("draft_$chatId").apply()
            return
        }
        val stored = runCatching {
            val enc = NativeCryptoBridge.nativeEncryptWithMasterKey(
                context,
                text.toByteArray(Charsets.UTF_8),
                "draft_$chatId".toByteArray(Charsets.UTF_8)
            )
            "enc:" + android.util.Base64.encodeToString(enc, android.util.Base64.NO_WRAP)
        }.getOrDefault(text)
        prefs.edit().putString("draft_$chatId", stored).apply()
    }

    fun getChatClearedTimestamp(context: Context, chatId: String): Long =
        if (chatId.isBlank()) 0L else {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong("chat_cleared_ts_$chatId", 0L)
        }

    fun getChatLastReadAt(context: Context, uid: String, chatId: String): Long {
        if (uid.isBlank() || chatId.isBlank()) return 0L
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong("chat_last_read_${uid}_$chatId", 0L)
    }

    fun markChatRead(context: Context, uid: String, chatId: String, ts: Long) {
        if (uid.isBlank() || chatId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "chat_last_read_${uid}_$chatId"
        if (ts <= prefs.getLong(key, 0L)) return
        prefs.edit().putLong(key, ts).apply()
        _chatMetaVersion.value += 1
    }

    fun getPinnedChatIds(context: Context, uid: String): Set<String> {
        if (uid.isBlank()) return emptySet()
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet("pinned_chats_$uid", emptySet())
            ?.toSet()
            .orEmpty()
    }

    fun togglePinChat(context: Context, uid: String, chatId: String): Boolean {
        if (uid.isBlank() || chatId.isBlank()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "pinned_chats_$uid"
        val updated = (prefs.getStringSet(key, emptySet()) ?: emptySet()).toMutableSet()
        val nowPinned = if (updated.contains(chatId)) {
            updated.remove(chatId)
            false
        } else {
            updated.add(chatId)
            true
        }
        prefs.edit().putStringSet(key, updated).apply()
        _chatMetaVersion.value += 1
        return nowPinned
    }

    fun getMutedChatIds(context: Context, uid: String): Set<String> {
        if (uid.isBlank()) return emptySet()
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet("muted_chats_$uid", emptySet())
            ?.toSet()
            .orEmpty()
    }

    fun toggleMuteChat(context: Context, uid: String, chatId: String): Boolean {
        if (uid.isBlank() || chatId.isBlank()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "muted_chats_$uid"
        val updated = (prefs.getStringSet(key, emptySet()) ?: emptySet()).toMutableSet()
        val nowMuted = if (updated.contains(chatId)) {
            updated.remove(chatId)
            false
        } else {
            updated.add(chatId)
            true
        }
        prefs.edit().putStringSet(key, updated).apply()
        _chatMetaVersion.value += 1
        return nowMuted
    }

    fun getChatClearedAt(context: Context, uid: String, chatId: String): Long {
        if (uid.isBlank() || chatId.isBlank()) return 0L
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong("chat_cleared_${uid}_$chatId", 0L)
    }

    fun setChatClearedAt(context: Context, uid: String, chatId: String, ts: Long) {
        if (uid.isBlank() || chatId.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong("chat_cleared_${uid}_$chatId", ts)
            .apply()
        _chatMetaVersion.value += 1
    }

    fun getCustomNickname(context: Context, uid: String): String? {
        if (uid.isBlank()) return null
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("custom_nick_$uid", null)
            ?.takeIf { it.isNotBlank() }
    }

    fun isUserBlocked(context: Context, uid: String): Boolean {
        if (uid.isBlank()) return false
        val blocked = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_BLOCKED_UIDS_SET, emptySet()) ?: emptySet()
        return blocked.contains(uid)
    }

    fun setUserBlocked(context: Context, uid: String, blocked: Boolean) {
        if (uid.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_BLOCKED_UIDS_SET, emptySet()) ?: emptySet()).toMutableSet()
        if (blocked) updated.add(uid) else updated.remove(uid)
        prefs.edit().putStringSet(KEY_BLOCKED_UIDS_SET, updated).apply()
    }

    fun getMyReportTickets(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MY_REPORT_TICKETS, "") ?: ""
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun clearAllUserDataOnLogout(context: Context) {
        val app = context.applicationContext
        AppMemoryCache.reset()

        val chatCacheDir = File(app.noBackupFilesDir ?: app.filesDir, "nfcc_chat_cache")
        chatCacheDir.deleteRecursively()

        AppLockManager.clearAll(app)

        File(app.cacheDir, "updates").deleteRecursively()
        app.getSharedPreferences("nfcc_ota_update_prefs", Context.MODE_PRIVATE).edit().clear().apply()

        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_AI_PREMIUM_EXPIRES_AT)
            .remove(KEY_AI_TIER)
            .remove(KEY_AI_SIGNATURE)
            .remove(KEY_AI_SUB_TOKEN)
            .remove(KEY_REDEEMED_CODES_SET)
            .remove(KEY_AI_QUERY_TIMESTAMPS)
            .remove(KEY_AI_CREDIT_LEDGER)
            .remove(KEY_AI_USD_LEDGER)
            .remove(KEY_REDEEM_FAILURES)
            .remove(KEY_REDEEM_LOCKOUT_ELAPSED)
            .apply()

        app.getSharedPreferences(DRAFTS_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        File(app.cacheDir, "link_previews").deleteRecursively()
        File(app.cacheDir, "gif_cache").deleteRecursively()
        File(app.cacheDir, "preview_heimdall_id.pdf").delete()
    }
}
