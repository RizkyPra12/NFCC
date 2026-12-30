package com.heimdall.nfcc.core

import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HttpsURLConnection

/**
 * Resolves domains over Cloudflare DNS-over-HTTPS (1.1.1.1 / 1.0.0.1) using raw IP literals
 * to bypass ISP UDP-53 DNS poisoning/blocking and defeat DNS-rebinding SSRF.
 */
object CloudflareDohClient {
    private val DOH_ENDPOINTS = listOf(
        "https://1.1.1.1/dns-query",
        "https://1.0.0.1/dns-query"
    )
    private const val DOH_TIMEOUT_MS = 3_000
    private const val MIN_CACHE_TTL_MS = 60_000L
    private const val MAX_CACHE_TTL_MS = 900_000L
    private const val MAX_REDIRECTS = 3
    private const val MAX_RESPONSE_HEADERS = 100

    private data class CacheEntry(
        val ips: List<String>,
        val expiresAtMs: Long
    )

    private val dnsCache = ConcurrentHashMap<String, CacheEntry>()

    /**
     * Resolves public IPv4 addresses for [host] via Cloudflare DoH (with SSRF-filtered system fallback).
     */
    fun resolvePublicIps(host: String): List<String> {
        val cleanHost = host.trim().lowercase()
        if (cleanHost.isEmpty() || NetworkSecurityHelper.isDisallowedHost(cleanHost)) {
            return emptyList()
        }
        if (cleanHost.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$"""))) {
            return listOf(cleanHost)
        }

        val now = System.currentTimeMillis()
        dnsCache[cleanHost]?.let { cached ->
            if (cached.expiresAtMs > now && cached.ips.isNotEmpty()) {
                return cached.ips
            }
        }

        for (endpoint in DOH_ENDPOINTS) {
            val resolved = queryDohJson(endpoint, cleanHost)
            if (resolved.isNotEmpty()) {
                val (ips, ttlSec) = resolved
                val safeIps = ips.filterNot { NetworkSecurityHelper.isDisallowedHost(it) }
                if (safeIps.isNotEmpty()) {
                    val ttlMs = (ttlSec * 1_000L).coerceIn(MIN_CACHE_TTL_MS, MAX_CACHE_TTL_MS)
                    dnsCache[cleanHost] = CacheEntry(safeIps, now + ttlMs)
                    return safeIps
                }
            }
        }

        // System fallback only if both Cloudflare DoH endpoints fail; still strictly SSRF-filtered.
        return runCatching {
            InetAddress.getAllByName(cleanHost)
                .mapNotNull { it.hostAddress }
                .filterNot { NetworkSecurityHelper.isDisallowedHost(it) }
        }.getOrDefault(emptyList())
    }

    /**
     * Performs an HTTPS GET pinned directly to the Cloudflare DoH-resolved IP with SNI & strict
     * certificate hostname verification. Returns `(contentType, bodyBytes)` or `null` on failure.
     */
    fun getBytes(
        rawUrl: String,
        maxBytes: Int,
        headers: Map<String, String> = emptyMap(),
        connectTimeoutMs: Int = 4_500,
        readTimeoutMs: Int = 5_000
    ): Pair<String, ByteArray>? {
        var currentUrl = rawUrl.trim()
        repeat(MAX_REDIRECTS + 1) {
            val url = runCatching { URL(currentUrl) }.getOrNull() ?: return null
            if (!url.protocol.equals("https", ignoreCase = true)) return null
            val host = url.host?.trim().orEmpty()
            if (host.isEmpty() || NetworkSecurityHelper.isDisallowedHost(host)) return null

            val port = if (url.port > 0) url.port else 443
            val ips = resolvePublicIps(host)
            val targetIp = ips.firstOrNull() ?: return null

            val pathAndQuery = buildString {
                append(url.path.ifEmpty { "/" })
                if (!url.query.isNullOrEmpty()) {
                    append('?').append(url.query)
                }
            }

            val t0 = System.currentTimeMillis()
            AppLogger.netOut("DohClient", "GET", currentUrl)
            val tcpSocket = Socket()
            try {
                tcpSocket.connect(InetSocketAddress(targetIp, port), connectTimeoutMs)
                NetworkSecurityHelper.createVerifiedTlsSocket(
                    rawSocket = tcpSocket,
                    host = host,
                    port = port,
                    readTimeoutMs = readTimeoutMs
                ).use { ssl ->
                    val out = ssl.outputStream
                    val req = buildString {
                        append("GET ").append(pathAndQuery).append(" HTTP/1.1\r\n")
                        append("Host: ").append(if (port == 443) host else "$host:$port").append("\r\n")
                        append("Accept-Encoding: identity\r\n")
                        append("Connection: close\r\n")
                        headers.forEach { (k, v) ->
                            val cleanK = k.replace("\r", "").replace("\n", "")
                            val cleanV = v.replace("\r", "").replace("\n", "")
                            if (cleanK.isNotBlank()) {
                                append(cleanK).append(": ").append(cleanV).append("\r\n")
                            }
                        }
                        append("\r\n")
                    }
                    out.write(req.toByteArray(Charsets.US_ASCII))
                    out.flush()

                    val input = BufferedInputStream(ssl.inputStream, 8 * 1024)
                    val statusLine = readAsciiLine(input) ?: run {
                        AppLogger.netIn("DohClient", "GET", currentUrl, -1, ms = System.currentTimeMillis() - t0, detail = "empty status line")
                        return null
                    }
                    val statusCode = statusLine.split(' ').getOrNull(1)?.toIntOrNull() ?: return null

                    val respHeaders = HashMap<String, String>()
                    var headerCount = 0
                    while (true) {
                        val line = readAsciiLine(input) ?: break
                        if (line.isEmpty()) break
                        if (++headerCount > MAX_RESPONSE_HEADERS) return null
                        val colon = line.indexOf(':')
                        if (colon > 0) {
                            val name = line.substring(0, colon).trim().lowercase()
                            val value = line.substring(colon + 1).trim()
                            respHeaders[name] = value
                        }
                    }

                    if (statusCode in listOf(301, 302, 303, 307, 308)) {
                        val location = respHeaders["location"]?.takeIf { it.isNotBlank() } ?: return null
                        AppLogger.netIn("DohClient", "GET", currentUrl, statusCode, ms = System.currentTimeMillis() - t0, detail = "redirect")
                        currentUrl = runCatching { URL(url, location).toString() }.getOrNull() ?: return null
                        return@repeat
                    }

                    if (statusCode !in 200..299) {
                        AppLogger.netIn("DohClient", "GET", currentUrl, statusCode, ms = System.currentTimeMillis() - t0)
                        return null
                    }

                    val contentType = respHeaders["content-type"].orEmpty()
                    val isChunked = respHeaders["transfer-encoding"]?.contains("chunked", ignoreCase = true) == true
                    val body = if (isChunked) {
                        readChunkedBounded(input, maxBytes)
                    } else {
                        readBounded(input, maxBytes)
                    }
                    AppLogger.netIn("DohClient", "GET", currentUrl, statusCode, bytes = body.size.toLong(), ms = System.currentTimeMillis() - t0)
                    return contentType to body
                }
            } catch (e: Exception) {
                runCatching { tcpSocket.close() }
                AppLogger.netIn("DohClient", "GET", currentUrl, -1, ms = System.currentTimeMillis() - t0, detail = e.message.orEmpty())
                return null
            }
        }
        return null
    }

    private fun queryDohJson(endpoint: String, host: String): DohResult {
        var conn: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(host, "UTF-8")
            val url = URL("$endpoint?name=$encoded&type=A")
            conn = (url.openConnection() as? HttpURLConnection) ?: return DohResult.EMPTY
            if (conn is HttpsURLConnection) NetworkSecurityHelper.applyTlsDefaults(conn)
            conn.instanceFollowRedirects = false
            conn.requestMethod = "GET"
            conn.connectTimeout = DOH_TIMEOUT_MS
            conn.readTimeout = DOH_TIMEOUT_MS
            conn.setRequestProperty("Accept", "application/dns-json")
            if (conn.responseCode !in 200..299) return DohResult.EMPTY

            val raw = conn.inputStream.use { readBounded(it, 16 * 1024) }
            val json = JSONObject(String(raw, Charsets.UTF_8))
            if (json.optInt("Status", -1) != 0) return DohResult.EMPTY
            val answers = json.optJSONArray("Answer") ?: return DohResult.EMPTY
            val ips = mutableListOf<String>()
            var minTtl = 300L
            for (i in 0 until answers.length()) {
                val ans = answers.optJSONObject(i) ?: continue
                if (ans.optInt("type", 0) == 1) { // A record
                    val ip = ans.optString("data", "").trim()
                    if (ip.isNotEmpty()) {
                        ips.add(ip)
                        val ttl = ans.optLong("TTL", 300L)
                        if (ttl > 0 && ttl < minTtl) minTtl = ttl
                    }
                }
            }
            DohResult(ips, minTtl)
        } catch (_: Exception) {
            DohResult.EMPTY
        } finally {
            conn?.disconnect()
        }
    }

    private data class DohResult(val ips: List<String>, val ttlSec: Long) {
        fun isNotEmpty(): Boolean = ips.isNotEmpty()
        companion object {
            val EMPTY = DohResult(emptyList(), 0L)
        }
    }

    private fun readAsciiLine(input: InputStream): String? {
        val buf = ByteArrayOutputStream(64)
        var gotAny = false
        while (true) {
            val b = input.read()
            if (b == -1) return if (gotAny) buf.toString("US-ASCII") else null
            gotAny = true
            if (b == '\n'.code) break
            if (b != '\r'.code) {
                buf.write(b)
                if (buf.size() > 8192) return null
            }
        }
        return buf.toString("US-ASCII")
    }

    private fun readBounded(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream(minOf(maxBytes, 8192))
        val buf = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buf.size, maxBytes - total)
            val read = input.read(buf, 0, toRead)
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun readChunkedBounded(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream(minOf(maxBytes, 8192))
        val buf = ByteArray(4096)
        while (out.size() < maxBytes) {
            val sizeLine = readAsciiLine(input) ?: break
            val chunkSize = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: break
            if (chunkSize <= 0) break
            var remaining = chunkSize
            while (remaining > 0) {
                val toRead = minOf(buf.size, remaining)
                val read = input.read(buf, 0, toRead)
                if (read <= 0) return out.toByteArray()
                val spaceLeft = maxBytes - out.size()
                if (spaceLeft > 0) {
                    out.write(buf, 0, minOf(read, spaceLeft))
                }
                remaining -= read
            }
            readAsciiLine(input) // consume trailing CRLF after chunk
        }
        return out.toByteArray()
    }
}
