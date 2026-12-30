package com.heimdall.nfcc.core

import com.heimdall.nfcc.security.NativeRustBridge
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.Socket
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Enforces TLS 1.2/1.3 and filters loopback/private/link-local hosts against SSRF
 * via Rust (`NativeRustBridge`) with Kotlin fallback.
 */
object NetworkSecurityHelper {
    val ALLOWED_PROTOCOLS = arrayOf("TLSv1.3", "TLSv1.2")

    private val RFC1918_172_REGEX = Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*")
    private val CGNAT_100_REGEX = Regex("^100\\.(6[4-9]|[7-9][0-9]|1[0-1][0-9]|12[0-7])\\..*")
    private val MULTICAST_OR_RESERVED_REGEX = Regex("^(22[4-9]|23[0-9]|24[0-9]|25[0-5])\\..*")
    private val NUMERIC_HOST_REGEX = Regex("^(0x[0-9a-f]+|0[0-7]+|\\d+)$")

    private val baseTlsSocketFactory: SSLSocketFactory by lazy {
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(null, null, null)
        ctx.socketFactory
    }

    private val strictTlsSocketFactory: SSLSocketFactory by lazy {
        StrictTlsSocketFactory(baseTlsSocketFactory)
    }

    private class StrictTlsSocketFactory(
        private val delegate: SSLSocketFactory
    ) : SSLSocketFactory() {
        override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites
        override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

        override fun createSocket(s: Socket?, host: String?, port: Int, autoClose: Boolean): Socket =
            restrictProtocols(delegate.createSocket(s, host, port, autoClose))

        override fun createSocket(host: String?, port: Int): Socket =
            restrictProtocols(delegate.createSocket(host, port))

        override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket =
            restrictProtocols(delegate.createSocket(host, port, localHost, localPort))

        override fun createSocket(host: InetAddress?, port: Int): Socket =
            restrictProtocols(delegate.createSocket(host, port))

        override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): Socket =
            restrictProtocols(delegate.createSocket(address, port, localAddress, localPort))

        private fun restrictProtocols(socket: Socket): Socket {
            if (socket is SSLSocket) {
                val supported = socket.supportedProtocols.toSet()
                val allowed = ALLOWED_PROTOCOLS.filter { it in supported }.toTypedArray()
                if (allowed.isNotEmpty()) {
                    socket.enabledProtocols = allowed
                }
            }
            return socket
        }
    }

    fun applyTlsDefaults(connection: HttpsURLConnection) {
        try {
            connection.sslSocketFactory = strictTlsSocketFactory
        } catch (_: Exception) {
        }
        connection.useCaches = false
    }

    /**
     * Upgrades an already-connected TCP socket (e.g., to a DoH-resolved IP) to TLS 1.2/1.3
     * with explicit SNI and strict hostname verification against [host].
     */
    fun createVerifiedTlsSocket(
        rawSocket: Socket,
        host: String,
        port: Int,
        readTimeoutMs: Int
    ): SSLSocket {
        val sslSocket = strictTlsSocketFactory.createSocket(rawSocket, host, port, true) as SSLSocket
        sslSocket.soTimeout = readTimeoutMs
        val params = sslSocket.sslParameters
        params.endpointIdentificationAlgorithm = "HTTPS"
        if (!host.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$""")) && !host.contains(':')) {
            params.serverNames = listOf(SNIHostName(host))
        }
        sslSocket.sslParameters = params
        sslSocket.startHandshake()
        val verifier = HttpsURLConnection.getDefaultHostnameVerifier()
        if (!verifier.verify(host, sslSocket.session)) {
            runCatching { sslSocket.close() }
            throw SSLPeerUnverifiedException("Hostname verification failed for $host")
        }
        return sslSocket
    }

    fun isDisallowedHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return true
        NativeRustBridge.isDisallowedHost(host)?.let { return it }
        val normalized = host.lowercase(Locale.ROOT)
            .trim()
            .removePrefix("[")
            .removeSuffix("]")
            .trimEnd('.')

        if (normalized.isEmpty() ||
            normalized == "localhost" ||
            normalized.endsWith(".localhost") ||
            normalized.endsWith(".local") ||
            normalized.endsWith(".internal") ||
            NUMERIC_HOST_REGEX.matches(normalized)
        ) {
            return true
        }

        if (normalized.startsWith("::ffff:") || normalized.contains(":ffff:")) {
            val mapped = normalized.substringAfterLast(':')
            if (mapped.isNotEmpty() && mapped.contains('.') && isDisallowedHost(mapped)) {
                return true
            }
        }

        return normalized == "0.0.0.0" ||
            normalized == "::1" ||
            normalized == "::" ||
            normalized.startsWith("127.") ||
            normalized.startsWith("10.") ||
            normalized.startsWith("192.168.") ||
            normalized.startsWith("169.254.") ||
            normalized.startsWith("198.18.") ||
            normalized.startsWith("198.19.") ||
            normalized.startsWith("0.") ||
            ((normalized.startsWith("fc") || normalized.startsWith("fd")) && normalized.contains(':')) ||
            normalized.startsWith("fe80:") ||
            RFC1918_172_REGEX.matches(normalized) ||
            CGNAT_100_REGEX.matches(normalized) ||
            MULTICAST_OR_RESERVED_REGEX.matches(normalized)
    }

    /** Reads at most [maxBytes] from [input] to prevent OOM/DoS on oversized responses. */
    fun readBounded(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream(minOf(maxBytes, 8192))
        val buf = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    fun isPublicResolvableHost(host: String?): Boolean {
        if (isDisallowedHost(host)) return false
        return try {
            val addresses = InetAddress.getAllByName(host!!.trim())
            if (addresses.isEmpty()) return false
            addresses.all { addr ->
                if (addr.isAnyLocalAddress ||
                    addr.isLoopbackAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress ||
                    addr.isMulticastAddress
                ) {
                    return@all false
                }
                val bytes = addr.address
                when (addr) {
                    is Inet4Address -> {
                        if (bytes.size != 4) return@all false
                        val a = bytes[0].toInt() and 0xFF
                        val b = bytes[1].toInt() and 0xFF
                        a != 0 &&
                            !(a == 100 && b in 64..127) &&
                            !(a == 198 && (b == 18 || b == 19)) &&
                            a < 240
                    }
                    is Inet6Address -> bytes.size == 16 && (bytes[0].toInt() and 0xFE) != 0xFC
                    else -> false
                }
            }
        } catch (_: Exception) {
            false
        }
    }
}
