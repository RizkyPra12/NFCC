/**
 * Core domain and RTDB data models for NFCC (Kotlin Multiplatform commonMain).
 * Uses kotlinx.serialization instead of Firebase Android SDK annotations.
 */
package com.heimdall.nfcc.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BasicInfo(
    val name: String = "",
    val dateOfBirth: String = "",
    val gender: String = ""
)

@Serializable
data class User(
    val userId: String = "",
    val basicInfo: BasicInfo = BasicInfo(),
    val username: String = "",
    val onlineStatus: Boolean = false,
    val lastSeenTimestamp: Long = 0L
)

@Serializable
data class Announcement(
    val id: String = "",
    val title: String = "",
    val contentMarkdown: String = "",
    val author: String = "Rizky",
    val authorUid: String = "",
    val tag: String = "",
    val timestamp: Long = 0L
)

/** Conversation preview row under `userChats/<uid>/<chatId>`; `@SerialName` preserves RTDB boolean keys. */
@Serializable
data class Chat(
    val chatId: String = "",
    val sender: String = "",
    val message: String = "",
    val timestamp: Long = 0L,
    @SerialName("isSelfChat")
    val isSelfChat: Boolean = false,
    val recipientUid: String = "",
    val recipientUsername: String = "",
    val lastSenderUid: String = "",
    @SerialName("isOnline")
    val isOnline: Boolean = false,
    @SerialName("isGroup")
    val isGroup: Boolean = false,
    val groupName: String = "",
    val groupDescription: String = "",
    val groupInviteCode: String = ""
)

@Serializable
data class LinkPreviewInfo(
    val url: String = "",
    val domain: String = "",
    val title: String = "",
    val description: String = "",
    val imageUrl: String = ""
)

/** Message payload under `directMessages/`, `groupMessages/`, or `personalNotes/`. */
@Serializable
data class ChatMessage(
    val messageId: String = "",
    val senderId: String = "",
    val senderUsername: String = "",
    val text: String = "",
    val timestamp: Long = 0L,
    val isNote: Boolean = false,
    val status: String = "SENT",
    val reactions: Map<String, String> = emptyMap(),
    val repliedToMessageId: String? = null,
    val repliedToMessageText: String? = null,
    val repliedToSenderId: String? = null,
    val repliedToSenderName: String? = null,
    val isEdited: Boolean = false,
    val linkPreview: LinkPreviewInfo? = null,
    val isSystemEvent: Boolean = false,
    val gifUrl: String? = null,
    val gifPreviewUrl: String? = null,
    val gifWidth: Int = 0,
    val gifHeight: Int = 0,
    val gifSource: String? = null,
    val mediaType: String? = null,
    val mediaUrl: String? = null,
    val mediaThumbnailUrl: String? = null,
    val mediaWidth: Int = 0,
    val mediaHeight: Int = 0,
    val mediaSizeBytes: Long = 0L,
    val mediaDurationMs: Long = 0L,
    val mediaCaption: String? = null,
    val isPinned: Boolean = false,
    val pinnedBy: String? = null,
    val pinnedAt: Long = 0L,
    val isForwarded: Boolean = false,
    val pollQuestion: String = "",
    val pollOptions: List<String> = emptyList(),
    val pollAllowMultiple: Boolean = false,
    val pollVotes: Map<String, List<Int>> = emptyMap(),
    val aiSources: List<String> = emptyList()
)

@Serializable
data class UserSanction(
    val targetUid: String = "",
    val sanctionType: String = "",
    val reason: String = "",
    val issuedAt: Long = 0L,
    val expiresAt: Long = 0L,
    val isActive: Boolean = false
) {
    fun isCurrentlyActive(nowMs: Long): Boolean {
        if (!isActive) return false
        return expiresAt >= Long.MAX_VALUE || expiresAt == 0L || nowMs <= expiresAt
    }

    fun isFrozen(nowMs: Long): Boolean = isCurrentlyActive(nowMs) && sanctionType == "FREEZE"
    fun isMuted(nowMs: Long): Boolean = isCurrentlyActive(nowMs) && sanctionType == "MUTE"
    fun isBanned(nowMs: Long): Boolean = isCurrentlyActive(nowMs) && sanctionType == "BAN"
}

@Serializable
data class ResourceSentinelState(
    val isMeteredActive: Boolean = false,
    val isMobileData: Boolean = false,
    val isUserBypassed: Boolean = false,
    val isThermalThrottled: Boolean = false,
    val isPowerSaveMode: Boolean = false,
    val isLowMemoryMode: Boolean = false,
    val isConnectionStalled: Boolean = false,
    val downstreamKbps: Int = 10_000,
    val meteredSubtitle: String = "Tidak aktif pada Wi-Fi"
)

/** AI usage tier; `dailyLimit` and `monthlyLimit` are in micro-USD (1 USD = 1,000,000). */
@Serializable
enum class AiTier(
    val level: Int,
    val label: String,
    val displayName: String,
    val maxTokens: Int,
    val dailyLimit: Int,
    val monthlyLimit: Int,
    val modelDescription: String
) {
    FREE(0, "FREE", "Tingkat Gratis", 1536, 30_000, 300_000, "Qwen 3.8 Flash"),
    TIER_1(1, "TIER 1", "Tingkat Premium 1", 2048, 150_000, 1_100_000, "Heimdall AI & Pro (Gemini Helium)"),
    TIER_2(2, "TIER 2", "Tingkat Premium 2", 2560, 350_000, 2_500_000, "Heimdall AI, Pro & Pro Plus (Qwen 4 Max)"),
    TIER_3(3, "TIER 3", "Tingkat Premium 3", 3072, 800_000, 5_500_000, "Semua Model AI (termasuk Max · Gemini 4 Neon)")
}

@Serializable
enum class AiSubscriptionPlan(
    val id: String,
    val tier: AiTier,
    val displayLabel: String,
    val durationDays: Long,
    val isLifetime: Boolean
) {
    ONE_MONTH("ONE_MONTH", AiTier.TIER_1, "Tingkat 1 · 1 Bulan", 30L, false),
    THREE_MONTHS("THREE_MONTHS", AiTier.TIER_1, "Tingkat 1 · 3 Bulan", 90L, false),
    LIFETIME("LIFETIME", AiTier.TIER_1, "Tingkat 1 · Seumur Hidup", Long.MAX_VALUE, true),
    TIER_2_ONE_MONTH("TIER_2_ONE_MONTH", AiTier.TIER_2, "Tingkat 2 · 1 Bulan", 30L, false),
    TIER_2_THREE_MONTHS("TIER_2_THREE_MONTHS", AiTier.TIER_2, "Tingkat 2 · 3 Bulan", 90L, false),
    TIER_2_LIFETIME("TIER_2_LIFETIME", AiTier.TIER_2, "Tingkat 2 · Seumur Hidup", Long.MAX_VALUE, true),
    TIER_3_ONE_MONTH("TIER_3_ONE_MONTH", AiTier.TIER_3, "Tingkat 3 · 1 Bulan", 30L, false),
    TIER_3_THREE_MONTHS("TIER_3_THREE_MONTHS", AiTier.TIER_3, "Tingkat 3 · 3 Bulan", 90L, false),
    TIER_3_LIFETIME("TIER_3_LIFETIME", AiTier.TIER_3, "Tingkat 3 · Seumur Hidup", Long.MAX_VALUE, true);

    companion object {
        fun fromId(raw: String?): AiSubscriptionPlan? {
            if (raw.isNullOrBlank()) return null
            val normalized = raw.trim().uppercase()
            return when (normalized) {
                "TIER_1_ONE_MONTH" -> ONE_MONTH
                "TIER_1_THREE_MONTHS" -> THREE_MONTHS
                "TIER_1_LIFETIME" -> LIFETIME
                else -> entries.firstOrNull { it.id.equals(normalized, ignoreCase = true) }
            }
        }
    }
}

/** Databyte multimodal AI models; per-1M token rates are in micro-USD (1 USD = 1,000,000) with a +25% margin. */
@Serializable
enum class AiModel(
    val modelId: String,
    val displayName: String,
    val botUid: String,
    val badge: String,
    val requiredTier: AiTier,
    val inputCostPerMillionMicroUsd: Long,
    val outputCostPerMillionMicroUsd: Long,
    val cachedInputCostPerMillionMicroUsd: Long,
    val maxTokens: Int,
    val temperature: Double,
    val systemPrompt: String
) {
    STANDARD(
        "qwen/qwen3.8-flash",
        "Heimdall AI",
        "bot_heimdall",
        "AI",
        AiTier.FREE,
        187_500L,
        587_500L,
        20_000L,
        1536,
        0.3,
        "Kamu adalah Heimdall AI, asisten chatbot standar di NFCC. Jawab santai, ringkas, jelas, dan membantu dalam bahasa yang sama dengan pengguna."
    ),
    PRO(
        "google/gemini-helium",
        "Heimdall AI Pro",
        "bot_heimdall_pro",
        "PRO",
        AiTier.TIER_1,
        937_500L,
        4_687_500L,
        462_500L,
        2048,
        0.25,
        "Kamu adalah Heimdall AI Pro di NFCC. Selalu periksa ulang fakta sebelum menjawab. Pisahkan dengan tegas antara informasi terverifikasi, klaim belum pasti, misinformasi, dan hoaks. Jika bukti belum cukup, katakan jujur dan sebutkan sumber yang tersedia. Jawab dalam bahasa yang sama dengan pengguna."
    ),
    PRO_PLUS(
        "qwen/qwen4-max",
        "Heimdall AI Pro Plus",
        "bot_heimdall_pro_plus",
        "PRO+",
        AiTier.TIER_2,
        1_781_250L,
        5_343_750L,
        89_063L,
        2560,
        0.3,
        "Kamu adalah Heimdall AI Pro Plus di NFCC. Terapkan verifikasi fakta ketat seperti Pro untuk memisahkan kebenaran, misinformasi, dan hoaks, ditambah penalaran yang lebih dalam, kontekstual, terstruktur, dan kritis. Bandingkan sudut pandang bila relevan dan jelaskan alasannya secara ringkas. Jawab dalam bahasa yang sama dengan pengguna."
    ),
    MAX(
        "google/gemini-4-neon:flex",
        "Heimdall AI Max",
        "bot_heimdall_max",
        "MAX",
        AiTier.TIER_3,
        1_875_000L,
        9_375_000L,
        93_750L,
        3072,
        0.25,
        "Kamu adalah Heimdall AI Max di NFCC. Lakukan analisis tingkat maksimum: olah informasi kompleks, data mentah, dan konteks multi-sumber menjadi fakta yang akurat, jernih, dan mudah dipahami. Verifikasi silang klaim terhadap hoaks/misinformasi, susun penalaran langkah demi langkah bila diperlukan, dan berikan kesimpulan yang tajam. Jawab dalam bahasa yang sama dengan pengguna."
    );

    companion object {
        const val PROFIT_MARGIN_MULTIPLIER = 1.25

        private val COMPLEX_PROMPT_REGEX = Regex(
            """(\blatex\b|\$\$|\\\(|\\\[|\bhitung\b|\bbuktikan\b|\bturunan\b|\bintegral\b|\bkode\b|\bcode\b|\bdebug\b|\banalisis\b|\balgoritma\b|\bexplain\b|\bcompare\b|```)""",
            RegexOption.IGNORE_CASE
        )

        fun selectAuto(
            activeTier: AiTier,
            prompt: String,
            hasPhoto: Boolean = false,
            hasVideo: Boolean = false,
            remaining5hFraction: Float = 1f
        ): AiModel {
            if (remaining5hFraction < 0.25f || activeTier == AiTier.FREE) return STANDARD

            val trimmed = prompt.trim()
            val isComplex = trimmed.length > 260 || COMPLEX_PROMPT_REGEX.containsMatchIn(trimmed)
            val level = activeTier.level

            if (hasVideo || hasPhoto) {
                return when {
                    isComplex && level >= AiTier.TIER_3.level && remaining5hFraction >= 0.5f -> MAX
                    isComplex && level >= AiTier.TIER_2.level -> PRO_PLUS
                    level >= AiTier.TIER_1.level -> PRO
                    else -> STANDARD
                }
            }

            if (isComplex) {
                return when {
                    level >= AiTier.TIER_3.level -> MAX
                    level >= AiTier.TIER_2.level -> PRO_PLUS
                    level >= AiTier.TIER_1.level -> PRO
                    else -> STANDARD
                }
            }

            return STANDARD
        }
    }

    fun estimateCostMicroUsd(promptTokens: Long, cachedTokens: Long, completionTokens: Long): Long {
        val uncached = (promptTokens - cachedTokens).coerceAtLeast(0L)
        val cached = cachedTokens.coerceAtLeast(0L)
        val completion = completionTokens.coerceAtLeast(0L)
        val raw = completion * outputCostPerMillionMicroUsd +
            cached * cachedInputCostPerMillionMicroUsd +
            uncached * inputCostPerMillionMicroUsd
        if (raw <= 0L) return 0L
        return ((raw + 999_999L) / 1_000_000L).coerceAtLeast(1L)
    }
}

@Serializable
data class AiUsageStats(
    val promptTokens: Long,
    val completionTokens: Long,
    val totalTokens: Long,
    val costMicroUsd: Long,
    val cachedTokens: Long,
    val modelId: String
)

@Serializable
enum class SuperGroupCategory(val label: String) {
    ORGANIZATION("Organization"),
    ROLEPLAY("Roleplay Group")
}

@Serializable
enum class SuperGroupJoinSafety(val label: String) {
    ALLOW_ALL("Terbuka untuk Semua"),
    REQUEST_TO_JOIN("Minta Bergabung"),
    CLOSE_VISIBLE("Tertutup · Terlihat"),
    CLOSE_INVISIBLE("Tertutup · Tersembunyi")
}

@Serializable
enum class SuperGroupChannelType(val label: String) {
    TEXT("Teks"),
    ANNOUNCEMENT("Pengumuman"),
    PRIVATE("Privat")
}

@Serializable
data class SuperGroupRole(
    val id: String = "",
    val name: String = "",
    val order: Int = 0,
    val permissions: List<String> = emptyList(),
    val colorHex: Long = 0L
)

@Serializable
data class SuperGroupRule(
    val id: String = "",
    val number: Int = 1,
    val title: String = "",
    val detail: String = ""
)

@Serializable
data class SuperGroupChannel(
    val id: String = "umum",
    val name: String = "umum",
    val description: String = "",
    val categoryName: String = "Umum",
    val type: SuperGroupChannelType = SuperGroupChannelType.TEXT,
    val allowedRoleIds: List<String> = emptyList()
)

/** Community / super-group entity under `superGroups/<id>` with roles, rules, and channel definitions. */
@Serializable
data class SuperGroup(
    val id: String = "",
    val name: String = "",
    val shortId: String = "",
    val category: SuperGroupCategory = SuperGroupCategory.ORGANIZATION,
    val roleplayTheme: String = "",
    val description: String = "",
    val ownerUid: String = "",
    val inviteCode: String = "",
    val memberCount: Int = 1,
    val roles: List<SuperGroupRole> = emptyList(),
    val rules: List<SuperGroupRule> = emptyList(),
    val channels: List<SuperGroupChannel> = listOf(SuperGroupChannel()),
    val joinSafety: SuperGroupJoinSafety = SuperGroupJoinSafety.ALLOW_ALL
)
