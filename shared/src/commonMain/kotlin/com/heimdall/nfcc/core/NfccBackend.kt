package com.heimdall.nfcc.core

import com.heimdall.nfcc.model.AiSubscriptionPlan
import com.heimdall.nfcc.model.Chat
import com.heimdall.nfcc.model.ChatMessage
import com.heimdall.nfcc.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

@Serializable
data class AuthSession(
    val uid: String,
    val email: String,
    val idToken: String,
    val refreshToken: String,
    val expiresInSeconds: Long = 3600L
)

@Serializable
data class AiUsageSnapshot(
    val usd5hMicro: Long = 0L,
    val usd30dMicro: Long = 0L,
    val window5hStartMs: Long = 0L,
    val window30dStartMs: Long = 0L,
    val activePlan: AiSubscriptionPlan? = null
)

enum class MessageStreamPath {
    DIRECT,
    GROUP,
    PERSONAL_NOTES
}

/**
 * Multiplatform backend contract for NFCC (Android, Desktop JVM, Web WasmJs).
 * Covers Auth, UserDirectory, Chats, Messages, Polls, and AI usage.
 */
interface NfccBackend {
    // --- Auth ---
    val session: StateFlow<AuthSession?>
    val isAuthenticated: Boolean
        get() = session.value != null

    suspend fun signInWithEmail(email: String, password: String): Result<AuthSession>
    suspend fun registerWithEmail(email: String, password: String): Result<AuthSession>
    suspend fun refreshSession(): Result<AuthSession>
    suspend fun signOut()

    // --- UserDirectory ---
    suspend fun getUser(uid: String): Result<User?>
    suspend fun listUsers(): Result<List<User>>
    suspend fun updateUserProfile(uid: String, fields: Map<String, Any?>): Result<Unit>
    suspend fun setOnlineStatus(uid: String, online: Boolean, lastSeenMs: Long): Result<Unit>

    // --- Chats ---
    suspend fun listChats(uid: String): Result<List<Chat>>
    suspend fun upsertChat(uid: String, chat: Chat): Result<Unit>
    fun observeChats(uid: String): Flow<List<Chat>>

    // --- Messages ---
    suspend fun listMessages(
        chatId: String,
        pathType: MessageStreamPath = MessageStreamPath.DIRECT
    ): Result<List<ChatMessage>>

    suspend fun sendMessage(
        chatId: String,
        message: ChatMessage,
        pathType: MessageStreamPath = MessageStreamPath.DIRECT
    ): Result<String>

    suspend fun patchMessage(
        chatId: String,
        messageId: String,
        fields: Map<String, Any?>,
        pathType: MessageStreamPath = MessageStreamPath.DIRECT
    ): Result<Unit>

    suspend fun deleteMessage(
        chatId: String,
        messageId: String,
        pathType: MessageStreamPath = MessageStreamPath.DIRECT
    ): Result<Unit>

    fun observeMessages(
        chatId: String,
        pathType: MessageStreamPath = MessageStreamPath.DIRECT
    ): Flow<List<ChatMessage>>

    // --- Polls ---
    suspend fun votePoll(
        chatId: String,
        messageId: String,
        voterUid: String,
        selectedOptionIndices: List<Int>,
        pathType: MessageStreamPath = MessageStreamPath.GROUP
    ): Result<Unit>

    // --- AI Usage ---
    suspend fun getAiUsage(uid: String): Result<AiUsageSnapshot>
    suspend fun updateAiUsage(uid: String, usage: AiUsageSnapshot): Result<Unit>
    fun observeAiUsage(uid: String): Flow<AiUsageSnapshot>
}
