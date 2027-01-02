package com.heimdall.nfcc.core

import com.heimdall.nfcc.model.AiSubscriptionPlan
import com.heimdall.nfcc.model.Chat
import com.heimdall.nfcc.model.ChatMessage
import com.heimdall.nfcc.model.User
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.prepareGet
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

@Serializable
data class SseEvent(
    val event: String,
    val path: String = "/",
    val data: JsonElement = JsonNull
)

@Serializable
private data class FirebaseAuthRequest(
    val email: String,
    val password: String,
    val returnSecureToken: Boolean = true
)

@Serializable
private data class FirebaseAuthResponse(
    val idToken: String = "",
    val email: String = "",
    val refreshToken: String = "",
    val expiresIn: String = "3600",
    val localId: String = ""
)

@Serializable
private data class SecureTokenRequest(
    @SerialName("grant_type")
    val grantType: String = "refresh_token",
    @SerialName("refresh_token")
    val refreshToken: String
)

@Serializable
private data class SecureTokenResponse(
    @SerialName("id_token")
    val idToken: String = "",
    @SerialName("refresh_token")
    val refreshToken: String = "",
    @SerialName("expires_in")
    val expiresIn: String = "3600",
    @SerialName("user_id")
    val userId: String = ""
)

@Serializable
private data class FirebasePushResponse(
    val name: String = ""
)

/**
 * Ktor-based Firebase Auth + RTDB REST & SSE backend for Desktop (JVM) and Web (WasmJs).
 * Automatically refreshes ID tokens silently every 50 minutes via `securetoken.googleapis.com/v1/token`.
 */
class FirebaseRestBackend(
    private val firebaseApiKey: String,
    databaseUrl: String,
    private val httpClient: HttpClient,
    private val json: Json = DefaultJson,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val tokenRefreshIntervalMs: Long = SILENT_REFRESH_INTERVAL_MS
) : NfccBackend {

    companion object {
        const val SILENT_REFRESH_INTERVAL_MS: Long = 50L * 60L * 1000L

        val DefaultJson: Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            encodeDefaults = true
        }
    }

    private val baseUrl = databaseUrl.trimEnd('/')

    private val _session = MutableStateFlow<AuthSession?>(null)
    override val session: StateFlow<AuthSession?> = _session.asStateFlow()

    private var refreshJob: Job? = null

    // -------------------------------------------------------------------------
    // Auth (Firebase Identity Toolkit REST + 50-min silent SecureToken refresh)
    // -------------------------------------------------------------------------

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthSession> =
        authenticate(
            endpoint = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$firebaseApiKey",
            email = email,
            password = password
        )

    override suspend fun registerWithEmail(email: String, password: String): Result<AuthSession> =
        authenticate(
            endpoint = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$firebaseApiKey",
            email = email,
            password = password
        )

    private suspend fun authenticate(
        endpoint: String,
        email: String,
        password: String
    ): Result<AuthSession> = runCatching {
        val response = httpClient.post(endpoint) {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(FirebaseAuthRequest.serializer(), FirebaseAuthRequest(email, password)))
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            error("Firebase Auth failed (${response.status.value}): $body")
        }
        val auth = json.decodeFromString(FirebaseAuthResponse.serializer(), body)
        val newSession = AuthSession(
            uid = auth.localId,
            email = auth.email.ifBlank { email },
            idToken = auth.idToken,
            refreshToken = auth.refreshToken,
            expiresInSeconds = auth.expiresIn.toLongOrNull() ?: 3600L
        )
        _session.value = newSession
        startSilentTokenRefresh()
        newSession
    }

    override suspend fun refreshSession(): Result<AuthSession> = runCatching {
        val current = _session.value ?: error("No active session to refresh")
        val response = httpClient.post(
            "https://securetoken.googleapis.com/v1/token?key=$firebaseApiKey"
        ) {
            contentType(ContentType.Application.Json)
            setBody(
                json.encodeToString(
                    SecureTokenRequest.serializer(),
                    SecureTokenRequest(refreshToken = current.refreshToken)
                )
            )
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            error("SecureToken refresh failed (${response.status.value}): $body")
        }
        val refreshed = json.decodeFromString(SecureTokenResponse.serializer(), body)
        val updated = current.copy(
            uid = refreshed.userId.ifBlank { current.uid },
            idToken = refreshed.idToken,
            refreshToken = refreshed.refreshToken.ifBlank { current.refreshToken },
            expiresInSeconds = refreshed.expiresIn.toLongOrNull() ?: 3600L
        )
        _session.value = updated
        updated
    }

    override suspend fun signOut() {
        refreshJob?.cancel()
        refreshJob = null
        _session.value = null
    }

    private fun startSilentTokenRefresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            while (isActive && _session.value != null) {
                delay(tokenRefreshIntervalMs)
                if (_session.value != null) {
                    refreshSession()
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // RTDB REST helpers (GET / PUT / POST / PATCH / DELETE + SSE stream)
    // -------------------------------------------------------------------------

    private fun rtdbUrl(path: String): String {
        val normalized = path.trimStart('/')
        val token = _session.value?.idToken
        val authQuery = if (!token.isNullOrBlank()) "?auth=$token" else ""
        return "$baseUrl/$normalized.json$authQuery"
    }

    suspend fun rtdbGet(path: String): Result<JsonElement> = runCatching {
        val response = httpClient.get(rtdbUrl(path))
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            error("RTDB GET $path failed (${response.status.value}): $body")
        }
        if (body.isBlank() || body == "null") JsonNull else json.parseToJsonElement(body)
    }

    suspend fun rtdbPut(path: String, payload: JsonElement): Result<Unit> = runCatching {
        val response = httpClient.put(rtdbUrl(path)) {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(JsonElement.serializer(), payload))
        }
        if (!response.status.isSuccess()) {
            error("RTDB PUT $path failed (${response.status.value}): ${response.bodyAsText()}")
        }
    }

    suspend fun rtdbPost(path: String, payload: JsonElement): Result<String> = runCatching {
        val response = httpClient.post(rtdbUrl(path)) {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(JsonElement.serializer(), payload))
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            error("RTDB POST $path failed (${response.status.value}): $body")
        }
        json.decodeFromString(FirebasePushResponse.serializer(), body).name
    }

    suspend fun rtdbPatch(path: String, payload: JsonObject): Result<Unit> = runCatching {
        val response = httpClient.patch(rtdbUrl(path)) {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(JsonObject.serializer(), payload))
        }
        if (!response.status.isSuccess()) {
            error("RTDB PATCH $path failed (${response.status.value}): ${response.bodyAsText()}")
        }
    }

    suspend fun rtdbDelete(path: String): Result<Unit> = runCatching {
        val response = httpClient.delete(rtdbUrl(path))
        if (!response.status.isSuccess()) {
            error("RTDB DELETE $path failed (${response.status.value}): ${response.bodyAsText()}")
        }
    }

    /**
     * Streams Server-Sent Events (`text/event-stream`) from Firebase RTDB REST endpoint.
     * Emits `put`, `patch`, `keep-alive`, `cancel`, and `auth_revoked` events.
     */
    fun streamSse(path: String): Flow<SseEvent> = flow {
        httpClient.prepareGet(rtdbUrl(path)) {
            header(HttpHeaders.Accept, "text/event-stream")
            header(HttpHeaders.CacheControl, "no-cache")
        }.execute { response ->
            if (!response.status.isSuccess()) {
                error("RTDB SSE $path failed (${response.status.value})")
            }
            val channel = response.bodyAsChannel()
            var currentEvent = ""
            val dataBuffer = StringBuilder()

            while (true) {
                val line = try {
                    channel.readUTF8Line()
                } catch (e: CancellationException) {
                    throw e
                } ?: break

                when {
                    line.startsWith("event:") -> {
                        currentEvent = line.removePrefix("event:").trim()
                    }
                    line.startsWith("data:") -> {
                        if (dataBuffer.isNotEmpty()) dataBuffer.append('\n')
                        dataBuffer.append(line.removePrefix("data:").trim())
                    }
                    line.isBlank() -> {
                        if (currentEvent.isNotEmpty()) {
                            val raw = dataBuffer.toString()
                            if (currentEvent == "put" || currentEvent == "patch") {
                                val parsed = runCatching {
                                    json.parseToJsonElement(raw).jsonObject
                                }.getOrNull()
                                if (parsed != null) {
                                    val eventPath = parsed["path"]?.jsonPrimitive?.content ?: "/"
                                    val eventData = parsed["data"] ?: JsonNull
                                    emit(SseEvent(event = currentEvent, path = eventPath, data = eventData))
                                }
                            } else {
                                emit(SseEvent(event = currentEvent, data = JsonPrimitive(raw)))
                            }
                        }
                        currentEvent = ""
                        dataBuffer.clear()
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // UserDirectory
    // -------------------------------------------------------------------------

    override suspend fun getUser(uid: String): Result<User?> = rtdbGet("registeredUsers/$uid").map { el ->
        if (el is JsonNull) null else json.decodeFromJsonElement(User.serializer(), el)
    }

    override suspend fun listUsers(): Result<List<User>> = rtdbGet("registeredUsers").map { el ->
        if (el !is JsonObject) return@map emptyList()
        el.entries.mapNotNull { (uid, value) ->
            runCatching {
                val user = json.decodeFromJsonElement(User.serializer(), value)
                if (user.userId.isBlank()) user.copy(userId = uid) else user
            }.getOrNull()
        }
    }

    override suspend fun updateUserProfile(uid: String, fields: Map<String, Any?>): Result<Unit> =
        rtdbPatch("registeredUsers/$uid", fields.toJsonObject())

    override suspend fun setOnlineStatus(uid: String, online: Boolean, lastSeenMs: Long): Result<Unit> =
        rtdbPatch(
            "registeredUsers/$uid",
            buildJsonObject {
                put("onlineStatus", online)
                put("lastSeenTimestamp", lastSeenMs)
            }
        )

    // -------------------------------------------------------------------------
    // Chats
    // -------------------------------------------------------------------------

    override suspend fun listChats(uid: String): Result<List<Chat>> = rtdbGet("userChats/$uid").map { el ->
        decodeChats(el)
    }

    override suspend fun upsertChat(uid: String, chat: Chat): Result<Unit> =
        rtdbPut("userChats/$uid/${chat.chatId}", json.encodeToJsonElement(Chat.serializer(), chat))

    override fun observeChats(uid: String): Flow<List<Chat>> = flow {
        val state = linkedMapOf<String, JsonElement>()
        streamSse("userChats/$uid").collect { evt ->
            if (evt.event == "put" || evt.event == "patch") {
                applySseUpdate(state, evt)
                emit(decodeChatMap(state))
            }
        }
    }

    // -------------------------------------------------------------------------
    // Messages
    // -------------------------------------------------------------------------

    private fun messagesPath(chatId: String, pathType: MessageStreamPath): String = when (pathType) {
        MessageStreamPath.DIRECT -> "directMessages/$chatId"
        MessageStreamPath.GROUP -> "groupMessages/$chatId"
        MessageStreamPath.PERSONAL_NOTES -> "personalNotes/$chatId"
    }

    override suspend fun listMessages(
        chatId: String,
        pathType: MessageStreamPath
    ): Result<List<ChatMessage>> = rtdbGet(messagesPath(chatId, pathType)).map { el ->
        decodeMessages(el)
    }

    override suspend fun sendMessage(
        chatId: String,
        message: ChatMessage,
        pathType: MessageStreamPath
    ): Result<String> {
        val basePath = messagesPath(chatId, pathType)
        val payload = json.encodeToJsonElement(ChatMessage.serializer(), message)
        return if (message.messageId.isNotBlank()) {
            rtdbPut("$basePath/${message.messageId}", payload).map { message.messageId }
        } else {
            rtdbPost(basePath, payload)
        }
    }

    override suspend fun patchMessage(
        chatId: String,
        messageId: String,
        fields: Map<String, Any?>,
        pathType: MessageStreamPath
    ): Result<Unit> = rtdbPatch("${messagesPath(chatId, pathType)}/$messageId", fields.toJsonObject())

    override suspend fun deleteMessage(
        chatId: String,
        messageId: String,
        pathType: MessageStreamPath
    ): Result<Unit> = rtdbDelete("${messagesPath(chatId, pathType)}/$messageId")

    override fun observeMessages(
        chatId: String,
        pathType: MessageStreamPath
    ): Flow<List<ChatMessage>> = flow {
        val state = linkedMapOf<String, JsonElement>()
        streamSse(messagesPath(chatId, pathType)).collect { evt ->
            if (evt.event == "put" || evt.event == "patch") {
                applySseUpdate(state, evt)
                emit(decodeMessageMap(state))
            }
        }
    }

    // -------------------------------------------------------------------------
    // Polls
    // -------------------------------------------------------------------------

    override suspend fun votePoll(
        chatId: String,
        messageId: String,
        voterUid: String,
        selectedOptionIndices: List<Int>,
        pathType: MessageStreamPath
    ): Result<Unit> {
        val path = "${messagesPath(chatId, pathType)}/$messageId/pollVotes/$voterUid"
        val payload = buildJsonObject {
            selectedOptionIndices.distinct().forEach { idx ->
                put(idx.toString(), true)
            }
        }
        return if (selectedOptionIndices.isEmpty()) rtdbDelete(path) else rtdbPut(path, payload)
    }

    // -------------------------------------------------------------------------
    // AI Usage
    // -------------------------------------------------------------------------

    override suspend fun getAiUsage(uid: String): Result<AiUsageSnapshot> =
        rtdbGet("aiUsage/$uid").map { el -> decodeAiUsage(el) }

    override suspend fun updateAiUsage(uid: String, usage: AiUsageSnapshot): Result<Unit> =
        rtdbPatch(
            "aiUsage/$uid",
            buildJsonObject {
                put("usd5hMicro", usage.usd5hMicro)
                put("usd30dMicro", usage.usd30dMicro)
                put("window5hStartMs", usage.window5hStartMs)
                put("window30dStartMs", usage.window30dStartMs)
            }
        )

    override fun observeAiUsage(uid: String): Flow<AiUsageSnapshot> = flow {
        streamSse("aiUsage/$uid").collect { evt ->
            if (evt.event == "put" || evt.event == "patch") {
                emit(decodeAiUsage(evt.data))
            }
        }
    }

    // -------------------------------------------------------------------------
    // Internal JSON / SSE decoding helpers
    // -------------------------------------------------------------------------

    private fun decodeAiUsage(el: JsonElement): AiUsageSnapshot {
        if (el !is JsonObject) return AiUsageSnapshot()
        val planRaw = el["activePlan"]?.jsonPrimitive?.content
        return AiUsageSnapshot(
            usd5hMicro = el["usd5hMicro"]?.jsonPrimitive?.longOrNull ?: 0L,
            usd30dMicro = el["usd30dMicro"]?.jsonPrimitive?.longOrNull ?: 0L,
            window5hStartMs = el["window5hStartMs"]?.jsonPrimitive?.longOrNull ?: 0L,
            window30dStartMs = el["window30dStartMs"]?.jsonPrimitive?.longOrNull ?: 0L,
            activePlan = AiSubscriptionPlan.fromId(planRaw)
        )
    }

    private fun decodeChats(el: JsonElement): List<Chat> {
        if (el !is JsonObject) return emptyList()
        return decodeChatMap(el)
    }

    private fun decodeChatMap(map: Map<String, JsonElement>): List<Chat> =
        map.entries.mapNotNull { (id, value) ->
            if (value is JsonNull) return@mapNotNull null
            runCatching {
                val chat = json.decodeFromJsonElement(Chat.serializer(), value)
                if (chat.chatId.isBlank()) chat.copy(chatId = id) else chat
            }.getOrNull()
        }.sortedByDescending { it.timestamp }

    private fun decodeMessages(el: JsonElement): List<ChatMessage> {
        if (el !is JsonObject) return emptyList()
        return decodeMessageMap(el)
    }

    private fun decodeMessageMap(map: Map<String, JsonElement>): List<ChatMessage> =
        map.entries.mapNotNull { (id, value) ->
            if (value is JsonNull) return@mapNotNull null
            runCatching {
                val msg = json.decodeFromJsonElement(ChatMessage.serializer(), value)
                if (msg.messageId.isBlank()) msg.copy(messageId = id) else msg
            }.getOrNull()
        }.sortedBy { it.timestamp }

    private fun applySseUpdate(state: MutableMap<String, JsonElement>, evt: SseEvent) {
        if (evt.path == "/") {
            if (evt.event == "put") {
                state.clear()
            }
            if (evt.data is JsonObject) {
                evt.data.forEach { (k, v) ->
                    if (v is JsonNull) state.remove(k) else state[k] = v
                }
            }
        } else {
            val segments = evt.path.trimStart('/').split('/')
            val topKey = segments.firstOrNull().orEmpty()
            if (topKey.isEmpty()) return
            if (segments.size == 1) {
                if (evt.data is JsonNull) state.remove(topKey) else state[topKey] = evt.data
            } else {
                // Nested field patch under a message/chat node
                val existing = state[topKey] as? JsonObject ?: buildJsonObject {}
                val updated = existing.toMutableMap()
                val leafKey = segments.last()
                if (segments.size == 2) {
                    if (evt.data is JsonNull) updated.remove(leafKey) else updated[leafKey] = evt.data
                }
                state[topKey] = JsonObject(updated)
            }
        }
    }

    private fun Map<String, Any?>.toJsonObject(): JsonObject = buildJsonObject {
        for ((k, v) in this@toJsonObject) {
            when (v) {
                null -> put(k, JsonNull)
                is String -> put(k, v)
                is Boolean -> put(k, v)
                is Number -> put(k, v)
                is JsonElement -> put(k, v)
                else -> put(k, v.toString())
            }
        }
    }
}
