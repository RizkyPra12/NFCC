package com.heimdall.nfcc.core

import com.google.firebase.auth.FirebaseAuth
import com.heimdall.nfcc.BuildConfig
import com.heimdall.nfcc.model.AiModel
import com.heimdall.nfcc.model.AiUsageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Client for the NFCC Cloudflare Worker AI/media proxy.
 * No API key is hardcoded in this file or in the APK.
 */
object AiClient {
    val PROXY_ORIGIN: String get() = BuildConfig.NFCC_PROXY_ORIGIN
    val DEFAULT_PROXY_URL: String get() = "$PROXY_ORIGIN/v1/chat/completions"
    const val DEFAULT_BASE_URL = "https://ai.databyte.co.id/v1"
    const val CHAT_COMPLETIONS_PATH = "/chat/completions"

    private const val MAX_SMALL_RESPONSE_BYTES = 64 * 1024
    private const val MAX_GIFS_RESPONSE_BYTES = 512 * 1024
    private const val MAX_CHAT_RESPONSE_BYTES = 2 * 1024 * 1024

    private fun readBoundedText(stream: InputStream?, maxBytes: Int): String =
        stream?.use { String(NetworkSecurityHelper.readBounded(it, maxBytes), Charsets.UTF_8) }.orEmpty()

    data class GiphyGif(
        val id: String,
        val title: String,
        val url: String,
        val previewUrl: String,
        val width: Int,
        val height: Int
    )

    data class RedeemResult(
        val planId: String,
        val tier: String,
        val expiresAt: Long,
        val codeHash: String,
        val subscriptionToken: String = ""
    )

    data class PresignResult(
        val uploadUrl: String,
        val publicUrl: String,
        val key: String,
        val contentType: String,
        val uploadHeaders: Map<String, String> = emptyMap()
    )

    suspend fun redeemCode(
        code: String,
        authTokenProvider: suspend () -> String = { getFirebaseIdToken() }
    ): Result<RedeemResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bearerToken = authTokenProvider()
            val body = JSONObject().put("code", code.trim())
            val conn = (URL("$PROXY_ORIGIN/v1/redeem").openConnection() as HttpURLConnection).apply {
                if (this is HttpsURLConnection) NetworkSecurityHelper.applyTlsDefaults(this)
                instanceFollowRedirects = false
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $bearerToken")
            }
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = conn.responseCode
                val stream = if (status in 200..299) conn.inputStream else conn.errorStream
                val raw = readBoundedText(stream, MAX_SMALL_RESPONSE_BYTES)
                AppLogger.info("AiClient", "POST /v1/redeem status=$status")
                if (status !in 200..299) {
                    val errMsg = runCatching { JSONObject(raw).optString("error") }.getOrNull().orEmpty()
                    throw HttpException(status, errMsg.ifBlank { raw.take(180) })
                }
                val root = JSONObject(raw)
                RedeemResult(
                    planId = root.getString("planId"),
                    tier = root.getString("tier"),
                    expiresAt = root.getLong("expiresAt"),
                    codeHash = root.getString("codeHash"),
                    subscriptionToken = root.optString("subscriptionToken", "")
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun presignS3Upload(
        fileName: String,
        contentType: String,
        category: String,
        payloadSha256: String,
        authTokenProvider: suspend () -> String = { getFirebaseIdToken() }
    ): Result<PresignResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bearerToken = authTokenProvider()
            val body = JSONObject()
                .put("fileName", fileName)
                .put("contentType", contentType)
                .put("category", category)
                .put("payloadSha256", payloadSha256)
            val conn = (URL("$PROXY_ORIGIN/v1/s3/presign").openConnection() as HttpURLConnection).apply {
                if (this is HttpsURLConnection) NetworkSecurityHelper.applyTlsDefaults(this)
                instanceFollowRedirects = false
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $bearerToken")
            }
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = conn.responseCode
                val stream = if (status in 200..299) conn.inputStream else conn.errorStream
                val raw = readBoundedText(stream, MAX_SMALL_RESPONSE_BYTES)
                AppLogger.info("AiClient", "POST /v1/s3/presign cat=$category status=$status")
                if (status !in 200..299) {
                    val errMsg = runCatching { JSONObject(raw).optString("error") }.getOrNull().orEmpty()
                    throw HttpException(status, errMsg.ifBlank { raw.take(180) })
                }
                val root = JSONObject(raw)
                val headersObj = root.optJSONObject("uploadHeaders")
                val headers = buildMap {
                    if (headersObj != null) {
                        val keys = headersObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            put(k, headersObj.optString(k, ""))
                        }
                    }
                }
                PresignResult(
                    uploadUrl = root.getString("uploadUrl"),
                    publicUrl = root.getString("publicUrl"),
                    key = root.optString("key", ""),
                    contentType = root.optString("contentType", contentType),
                    uploadHeaders = headers
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun uploadBytesToPresignedUrl(
        uploadUrl: String,
        bytes: ByteArray,
        contentType: String,
        extraHeaders: Map<String, String> = emptyMap(),
        onProgress: (Int) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val t0 = System.currentTimeMillis()
            val logUrl = uploadUrl.substringBefore('?')
            val targetUrl = URL(uploadUrl)
            require(
                targetUrl.protocol.equals("https", ignoreCase = true) &&
                    NetworkSecurityHelper.isPublicResolvableHost(targetUrl.host)
            ) { "Blocked unsafe upload URL" }
            AppLogger.netOut("AiClient", "PUT", logUrl, bytes.size.toLong())
            val conn = (targetUrl.openConnection() as HttpURLConnection).apply {
                if (this is HttpsURLConnection) NetworkSecurityHelper.applyTlsDefaults(this)
                instanceFollowRedirects = false
                requestMethod = "PUT"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 90_000
                setFixedLengthStreamingMode(bytes.size)
                setRequestProperty("Content-Type", contentType)
                extraHeaders.forEach { (k, v) -> if (v.isNotBlank()) setRequestProperty(k, v) }
            }
            try {
                var writeError: java.io.IOException? = null
                try {
                    conn.outputStream.use { out ->
                        val chunkSize = 32 * 1024
                        var offset = 0
                        var lastPct = -1
                        while (offset < bytes.size) {
                            val end = minOf(offset + chunkSize, bytes.size)
                            out.write(bytes, offset, end - offset)
                            offset = end
                            val pct = if (bytes.isNotEmpty()) ((offset * 100L) / bytes.size).toInt().coerceIn(0, 100) else 100
                            if (pct != lastPct && (pct == 100 || pct - lastPct >= 2)) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                        out.flush()
                    }
                } catch (e: java.io.IOException) {
                    writeError = e
                }
                val status = runCatching { conn.responseCode }.getOrElse {
                    val ex = writeError ?: it
                    AppLogger.netIn("AiClient", "PUT", logUrl, -1, ms = System.currentTimeMillis() - t0, detail = ex.message.orEmpty())
                    throw ex
                }
                val elapsed = System.currentTimeMillis() - t0
                if (status !in 200..299) {
                    val err = runCatching {
                        readBoundedText(conn.errorStream, MAX_SMALL_RESPONSE_BYTES)
                    }.getOrDefault("")
                    val msg = formatS3Error(err).ifBlank { writeError?.message.orEmpty() }
                    AppLogger.netIn("AiClient", "PUT", logUrl, status, ms = elapsed, detail = msg)
                    throw HttpException(status, msg.take(300))
                }
                if (writeError != null) {
                    AppLogger.netIn("AiClient", "PUT", logUrl, status, ms = elapsed, detail = writeError.message.orEmpty())
                    throw writeError
                }
                AppLogger.netIn("AiClient", "PUT", logUrl, status, ms = elapsed)
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun formatS3Error(body: String): String {
        val code = Regex("<Code>([^<]+)</Code>").find(body)?.groupValues?.getOrNull(1)
        val msg = Regex("<Message>([^<]+)</Message>").find(body)?.groupValues?.getOrNull(1)
        return when {
            code != null && msg != null -> "$code: $msg"
            code != null -> code
            msg != null -> msg
            else -> body.take(300)
        }
    }

    suspend fun fetchGifs(
        query: String,
        limit: Int = 24,
        authTokenProvider: suspend () -> String = { getFirebaseIdToken() }
    ): Result<List<GiphyGif>> = withContext(Dispatchers.IO) {
        runCatching {
            val bearerToken = authTokenProvider()
            require(bearerToken.isNotBlank()) { "Authorization token is empty" }
            val trimmed = query.trim()
            val urlStr = if (trimmed.isEmpty()) {
                "$PROXY_ORIGIN/v1/gifs/trending?limit=$limit"
            } else {
                "$PROXY_ORIGIN/v1/gifs/search?q=${URLEncoder.encode(trimmed, "UTF-8")}&limit=$limit"
            }
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                if (this is HttpsURLConnection) NetworkSecurityHelper.applyTlsDefaults(this)
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Bearer $bearerToken")
            }
            val t0 = System.currentTimeMillis()
            AppLogger.netOut("AiClient", "GET", urlStr)
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = readBoundedText(stream, MAX_GIFS_RESPONSE_BYTES)
                AppLogger.netIn("AiClient", "GET", urlStr, code, bytes = raw.length.toLong(), ms = System.currentTimeMillis() - t0)
                if (code !in 200..299) {
                    throw HttpException(code, raw.take(200))
                }
                val data = JSONObject(raw).optJSONArray("data") ?: JSONArray()
                buildList(data.length()) {
                    for (i in 0 until data.length()) {
                        val obj = data.optJSONObject(i) ?: continue
                        val url = obj.optString("url", "")
                        if (url.isBlank()) continue
                        add(
                            GiphyGif(
                                id = obj.optString("id", ""),
                                title = obj.optString("title", ""),
                                url = url,
                                previewUrl = obj.optString("previewUrl", url).ifBlank { url },
                                width = obj.optInt("width", 200),
                                height = obj.optInt("height", 200)
                            )
                        )
                    }
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun getFirebaseIdToken(forceRefresh: Boolean = false): String {
        val user = FirebaseAuth.getInstance().currentUser
            ?: throw IllegalStateException("User must be signed in to call AI")
        return suspendCancellableCoroutine { cont ->
            user.getIdToken(forceRefresh)
                .addOnSuccessListener { result ->
                    val token = result.token
                    if (!token.isNullOrBlank()) {
                        cont.resume(token)
                    } else {
                        cont.resumeWithException(IllegalStateException("Firebase ID token was empty"))
                    }
                }
                .addOnFailureListener { err -> cont.resumeWithException(err) }
        }
    }

    private val THINK_BLOCK_REGEX = Regex("<think>[\\s\\S]*?</think>\\s*")

    class HttpException(val statusCode: Int, message: String) :
        IllegalStateException("AI HTTP $statusCode: $message")

    data class CompletionResult(
        val content: String,
        val usage: AiUsageStats
    )

    data class MediaAttachment(
        val mimeType: String,
        val base64Data: String,
        val isVideo: Boolean = false
    )

    data class ChatTurn(
        val role: String,
        val content: String
    )

    fun stripThinkingTags(text: String): String {
        if (!text.contains("<think>", ignoreCase = true)) return text
        val stripped = THINK_BLOCK_REGEX.replace(text, "")
        val openIdx = stripped.indexOf("<think>", ignoreCase = true)
        return if (openIdx < 0) stripped.trim() else stripped.substring(0, openIdx).trimEnd()
    }

    fun extractReportedCostMicroUsd(root: JSONObject, usage: JSONObject?): Long {
        for (key in listOf("cost", "total_cost", "cost_usd")) {
            val fromUsage = usage?.optDouble(key, Double.NaN) ?: Double.NaN
            if (!fromUsage.isNaN() && fromUsage > 0.0) {
                return Math.rint(fromUsage * 1_000_000.0).toLong().coerceAtLeast(1L)
            }
            val fromRoot = root.optDouble(key, Double.NaN)
            if (!fromRoot.isNaN() && fromRoot > 0.0) {
                return Math.rint(fromRoot * 1_000_000.0).toLong().coerceAtLeast(1L)
            }
        }
        return -1L
    }

    suspend fun chatCompletion(
        model: AiModel,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = model.maxTokens,
        endpointUrl: String = DEFAULT_PROXY_URL,
        authTokenProvider: suspend () -> String = { getFirebaseIdToken() },
        attachments: List<MediaAttachment> = emptyList(),
        history: List<ChatTurn> = emptyList(),
        onDelta: ((String) -> Unit)? = null
    ): CompletionResult = withContext(Dispatchers.IO) {
        val bearerToken = authTokenProvider()
        require(bearerToken.isNotBlank()) { "AI authorization token is empty" }

        val messages = JSONArray().apply {
            if (systemPrompt.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
            }
            history.forEach { turn ->
                if (turn.content.isNotBlank() && (turn.role == "user" || turn.role == "assistant")) {
                    put(JSONObject().put("role", turn.role).put("content", turn.content))
                }
            }
            if (attachments.isEmpty()) {
                put(JSONObject().put("role", "user").put("content", userPrompt))
            } else {
                val contentParts = JSONArray().apply {
                    if (userPrompt.isNotBlank()) {
                        put(JSONObject().put("type", "text").put("text", userPrompt))
                    }
                    attachments.forEach { att ->
                        val dataUrl = "data:${att.mimeType};base64,${att.base64Data}"
                        if (att.isVideo) {
                            put(
                                JSONObject()
                                    .put("type", "video_url")
                                    .put("video_url", JSONObject().put("url", dataUrl))
                            )
                        } else {
                            put(
                                JSONObject()
                                    .put("type", "image_url")
                                    .put("image_url", JSONObject().put("url", dataUrl))
                            )
                        }
                    }
                }
                put(JSONObject().put("role", "user").put("content", contentParts))
            }
        }

        val wantStream = onDelta != null
        val body = JSONObject().apply {
            put("model", model.modelId)
            put("messages", messages)
            put("max_tokens", maxTokens)
            put("temperature", model.temperature)
            put("stream", wantStream)
        }

        val targetUrl = URL(endpointUrl)
        require(
            targetUrl.protocol.equals("https", ignoreCase = true) &&
                !NetworkSecurityHelper.isDisallowedHost(targetUrl.host)
        ) { "Blocked unsafe AI endpoint URL" }

        val conn = (targetUrl.openConnection() as HttpURLConnection).apply {
            if (this is HttpsURLConnection) NetworkSecurityHelper.applyTlsDefaults(this)
            instanceFollowRedirects = false
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $bearerToken")
            val appCtx = com.heimdall.nfcc.NFCCApplication.appContext
            val subHeader = AppSettingsPrefs.buildSubscriptionHeader(appCtx)
            if (subHeader.isNotBlank()) {
                setRequestProperty("X-NFCC-Subscription", subHeader)
            }
        }

        val t0 = System.currentTimeMillis()
        val bodyBytes = body.toString().toByteArray(Charsets.UTF_8)
        AppLogger.netOut("AiClient", "POST", endpointUrl, bodyBytes.size.toLong())
        try {
            conn.outputStream.use { it.write(bodyBytes) }

            val code = conn.responseCode
            val contentType = conn.contentType.orEmpty().lowercase()
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream

            if (code !in 200..299) {
                val errBody = readBoundedText(stream, 64 * 1024)
                AppLogger.netIn(
                    "AiClient",
                    "POST",
                    endpointUrl,
                    code,
                    bytes = errBody.length.toLong(),
                    ms = System.currentTimeMillis() - t0,
                    detail = errBody.take(160)
                )
                throw HttpException(code, errBody.take(300))
            }

            if (wantStream && contentType.contains("text/event-stream") && stream != null) {
                val rawContent = StringBuilder()
                var lastUsageObj: JSONObject? = null
                var lastRootObj: JSONObject? = null
                var totalBytes = 0L
                stream.bufferedReader(Charsets.UTF_8).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        totalBytes += line.length + 1
                        if (totalBytes > MAX_CHAT_RESPONSE_BYTES) break
                        val trimmed = line.trim()
                        if (!trimmed.startsWith("data:")) continue
                        val payload = trimmed.removePrefix("data:").trim()
                        if (payload == "[DONE]" || payload.isEmpty()) break
                        val obj = runCatching { JSONObject(payload) }.getOrNull() ?: continue
                        lastRootObj = obj
                        obj.optJSONObject("usage")?.let { lastUsageObj = it }
                        val delta = obj.optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("delta")
                            ?.optString("content", "")
                            .orEmpty()
                        if (delta.isNotEmpty()) {
                            rawContent.append(delta)
                            val visible = stripThinkingTags(rawContent.toString())
                            if (visible.isNotEmpty()) onDelta?.invoke(visible)
                        }
                    }
                }
                val cleaned = stripThinkingTags(rawContent.toString())
                AppLogger.netIn(
                    "AiClient",
                    "POST",
                    endpointUrl,
                    code,
                    bytes = totalBytes,
                    ms = System.currentTimeMillis() - t0,
                    detail = "stream model=${model.modelId}"
                )
                val reportedCost = lastRootObj?.let { extractReportedCostMicroUsd(it, lastUsageObj) } ?: -1L
                val promptTokens = lastUsageObj?.optLong("prompt_tokens", 0L)?.takeIf { it > 0L }
                    ?: ((systemPrompt.length + userPrompt.length) / 4L).coerceAtLeast(16L)
                val completionTokens = lastUsageObj?.optLong("completion_tokens", 0L)?.takeIf { it > 0L }
                    ?: (cleaned.length / 4L).coerceAtLeast(1L)
                val totalTokens = lastUsageObj?.optLong("total_tokens", 0L)?.takeIf { it > 0L }
                    ?: (promptTokens + completionTokens)
                val cachedTokens = lastUsageObj?.optJSONObject("prompt_tokens_details")
                    ?.optLong("cached_tokens", 0L) ?: 0L
                val costMicroUsd = if (reportedCost > 0L) {
                    Math.rint(reportedCost * AiModel.PROFIT_MARGIN_MULTIPLIER).toLong().coerceAtLeast(1L)
                } else {
                    model.estimateCostMicroUsd(promptTokens, cachedTokens, completionTokens)
                }
                return@withContext CompletionResult(
                    content = cleaned,
                    usage = AiUsageStats(
                        promptTokens = promptTokens,
                        completionTokens = completionTokens,
                        totalTokens = totalTokens,
                        costMicroUsd = costMicroUsd,
                        cachedTokens = cachedTokens,
                        modelId = model.modelId
                    )
                )
            }

            val rawResponse = readBoundedText(stream, MAX_CHAT_RESPONSE_BYTES)
            AppLogger.netIn(
                "AiClient",
                "POST",
                endpointUrl,
                code,
                bytes = rawResponse.length.toLong(),
                ms = System.currentTimeMillis() - t0,
                detail = "model=${model.modelId}"
            )

            val root = JSONObject(rawResponse)
            val contentRaw = root.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content", "")
                .orEmpty()
            val cleaned = stripThinkingTags(contentRaw)
            if (cleaned.isNotEmpty()) onDelta?.invoke(cleaned)

            val usageObj = root.optJSONObject("usage")
            val reportedCost = extractReportedCostMicroUsd(root, usageObj)
            val promptTokens = usageObj?.optLong("prompt_tokens", 0L)?.takeIf { it > 0L }
                ?: ((systemPrompt.length + userPrompt.length) / 4L).coerceAtLeast(16L)
            val completionTokens = usageObj?.optLong("completion_tokens", 0L)?.takeIf { it > 0L }
                ?: (cleaned.length / 4L).coerceAtLeast(1L)
            val totalTokens = usageObj?.optLong("total_tokens", 0L)?.takeIf { it > 0L }
                ?: (promptTokens + completionTokens)
            val cachedTokens = usageObj?.optJSONObject("prompt_tokens_details")
                ?.optLong("cached_tokens", 0L) ?: 0L
            val costMicroUsd = if (reportedCost > 0L) {
                Math.rint(reportedCost * AiModel.PROFIT_MARGIN_MULTIPLIER).toLong().coerceAtLeast(1L)
            } else {
                model.estimateCostMicroUsd(promptTokens, cachedTokens, completionTokens)
            }

            CompletionResult(
                content = cleaned,
                usage = AiUsageStats(
                    promptTokens = promptTokens,
                    completionTokens = completionTokens,
                    totalTokens = totalTokens,
                    costMicroUsd = costMicroUsd,
                    cachedTokens = cachedTokens,
                    modelId = model.modelId
                )
            )
        } finally {
            conn.disconnect()
        }
    }
}
