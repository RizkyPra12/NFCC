package com.heimdall.nfcc.core

import com.heimdall.nfcc.model.AiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar

/**
 * Zero-key, client-side web search fetching concise snippets from DuckDuckGo HTML Lite
 * and Wikipedia (ID with EN fallback) directly from the user's device. Fail-open on errors.
 *
 * Commands:
 * - `/cek-fakta <klaim>`: available everywhere, filters strictly to credible sources only.
 * - `/search <query>`: available everywhere, forces web search.
 * - Other commands (`/ringkas`, `/jelasin`, `/kode`): allowed only in private Heimdall AI chat.
 */
object WebSearchClient {
    data class WebSource(val title: String, val domain: String, val url: String)
    data class SearchResult(val contextText: String, val sources: List<WebSource>)

    enum class CommandMode {
        NONE,
        SEARCH,
        FACT_CHECK,
        PRIVATE_SUMMARIZE,
        PRIVATE_EXPLAIN,
        PRIVATE_CODE
    }

    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 6_000
    private const val MAX_HTML_BYTES = 128 * 1024
    private const val MAX_CONTEXT_CHARS = 2_800

    private val CREDIBLE_EXACT_DOMAINS = setOf(
        "wikipedia.org",
        "cekfakta.com",
        "turnbackhoax.id",
        "mafindo.or.id",
        "kompas.com",
        "kompas.id",
        "tempo.co",
        "detik.com",
        "cnnindonesia.com",
        "cnbcindonesia.com",
        "antaranews.com",
        "liputan6.com",
        "republika.co.id",
        "tirto.id",
        "bbc.com",
        "bbc.co.uk",
        "reuters.com",
        "apnews.com",
        "theguardian.com",
        "nytimes.com",
        "who.int",
        "un.org",
        "worldbank.org",
        "bps.go.id",
        "bmkg.go.id",
        "kemkes.go.id",
        "kemdikbud.go.id",
        "komdigi.go.id",
        "kemenkeu.go.id",
        "bi.go.id",
        "ojk.go.id",
        "bpom.go.id",
        "kpu.go.id"
    )

    private val CREDIBLE_SUFFIXES = listOf(
        ".go.id",
        ".gov",
        ".gov.uk",
        ".ac.id",
        ".edu",
        ".mil",
        ".who.int",
        ".wikipedia.org"
    )

    private val SEARCH_CUE_REGEX: Regex by lazy {
        val y = Calendar.getInstance().get(Calendar.YEAR)
        val years = "${y - 1}|$y|${y + 1}"
        Regex(
            """(\bcari\s|\bsearch\s|\bcek fakta\b|\bhoax\b|\bhoaks\b|\bberita\b|\bterbaru\b|\bhari ini\b|\bbesok\b|\bkemarin\b|\bminggu ini\b|\btahun ini\b|\bsekarang\b|\bsiapa\b|\bberapa\b|\bkapan\b|\bharga\b|\bkurs\b|\bskor\b|\bjadwal\b|\brilis\b|\bcuaca\b|\b($years)\b|\bfakta\b|\bbenarkah\b)""",
            RegexOption.IGNORE_CASE
        )
    }
    private val RSS_ITEM_REGEX = Regex("""<item>([\s\S]*?)</item>""", RegexOption.IGNORE_CASE)
    private val RSS_TITLE_REGEX = Regex("""<title>(?:<!\[CDATA\[)?([\s\S]*?)(?:\]\]>)?</title>""", RegexOption.IGNORE_CASE)
    private val RSS_LINK_REGEX = Regex("""<link>(?:<!\[CDATA\[)?([\s\S]*?)(?:\]\]>)?</link>""", RegexOption.IGNORE_CASE)
    private val RSS_PUBDATE_REGEX = Regex("""<pubDate>([\s\S]*?)</pubDate>""", RegexOption.IGNORE_CASE)
    private val RSS_SOURCE_REGEX = Regex("""<source(?:\s+url="([^"]*)")?[^>]*>([\s\S]*?)</source>""", RegexOption.IGNORE_CASE)
    private val DDG_LINK_REGEX = Regex(
        """class="result__a"[^>]*href="([^"]+)"[^>]*>([\s\S]*?)</a>""",
        RegexOption.IGNORE_CASE
    )
    private val DDG_SNIPPET_REGEX = Regex(
        """class="result__snippet"[^>]*>([\s\S]*?)</(?:a|div|span)>""",
        RegexOption.IGNORE_CASE
    )
    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun parseCommand(rawPrompt: String, isDirectAiChat: Boolean): Pair<CommandMode, String> {
        val trimmed = rawPrompt.trim()
        return when {
            trimmed.startsWith("/cek-fakta", ignoreCase = true) -> {
                val body = trimmed.removePrefix("/cek-fakta").trimStart(':', ' ')
                CommandMode.FACT_CHECK to body
            }
            trimmed.startsWith("/search", ignoreCase = true) -> {
                val body = trimmed.substringAfter(' ', "").trim()
                CommandMode.SEARCH to if (trimmed.equals("/search", ignoreCase = true)) "" else body
            }
            isDirectAiChat && trimmed.startsWith("/ringkas", ignoreCase = true) -> {
                CommandMode.PRIVATE_SUMMARIZE to trimmed.substringAfter(' ', "").trim()
            }
            isDirectAiChat && trimmed.startsWith("/jelasin", ignoreCase = true) -> {
                CommandMode.PRIVATE_EXPLAIN to trimmed.substringAfter(' ', "").trim()
            }
            isDirectAiChat && trimmed.startsWith("/kode", ignoreCase = true) -> {
                CommandMode.PRIVATE_CODE to trimmed.substringAfter(' ', "").trim()
            }
            else -> CommandMode.NONE to trimmed
        }
    }

    fun shouldSearchWeb(
        prompt: String,
        model: AiModel,
        commandMode: CommandMode = CommandMode.NONE
    ): Boolean {
        if (commandMode == CommandMode.SEARCH || commandMode == CommandMode.FACT_CHECK) return true
        if (commandMode == CommandMode.PRIVATE_SUMMARIZE || commandMode == CommandMode.PRIVATE_CODE) return false
        val trimmed = prompt.trim()
        if (trimmed.length < 4) return false
        if (SEARCH_CUE_REGEX.containsMatchIn(trimmed)) return true
        return model != AiModel.STANDARD && trimmed.length >= 14 && trimmed.contains('?')
    }

    fun isCredibleHost(host: String): Boolean {
        val h = host.lowercase().removePrefix("www.").trim()
        if (h.isBlank()) return false
        if (h in CREDIBLE_EXACT_DOMAINS) return true
        if (CREDIBLE_EXACT_DOMAINS.any { h.endsWith(".$it") }) return true
        return CREDIBLE_SUFFIXES.any { h.endsWith(it) }
    }

    fun cleanQuery(raw: String): String = raw.trim()
        .replace(Regex("""\A/(?:cek-fakta|search|cari)\s*""", RegexOption.IGNORE_CASE), "")
        .trim()
        .take(160)

    suspend fun searchContext(
        rawQuery: String,
        credibleOnly: Boolean = false
    ): String = searchWithSources(rawQuery, credibleOnly).contextText

    suspend fun searchWithSources(
        rawQuery: String,
        credibleOnly: Boolean = false
    ): SearchResult = coroutineScope {
        val query = cleanQuery(rawQuery)
        if (query.isBlank()) return@coroutineScope SearchResult("", emptyList())

        val ddgQuery = if (credibleOnly) {
            "$query (site:go.id OR site:gov OR site:kompas.com OR site:tempo.co OR site:antaranews.com OR site:reuters.com OR site:bbc.com OR site:cekfakta.com OR site:turnbackhoax.id)"
        } else {
            query
        }
        val newsDeferred = async(Dispatchers.IO) { fetchGoogleNewsRss(query, credibleOnly) }
        val ddgDeferred = async(Dispatchers.IO) { fetchDuckDuckGo(ddgQuery, credibleOnly) }
        val wikiDeferred = async(Dispatchers.IO) { fetchWikipedia(query) }

        val entries = buildList {
            addAll(newsDeferred.await())
            addAll(ddgDeferred.await())
            addAll(wikiDeferred.await())
        }

        val combined = entries.map { it.first }.distinctBy { it.lowercase().take(48) }
        val sb = StringBuilder()
        for (line in combined) {
            if (sb.length + line.length + 1 > MAX_CONTEXT_CHARS) break
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(line)
        }

        val sources = entries
            .mapNotNull { it.second }
            .filter { it.url.startsWith("https://", ignoreCase = true) && it.domain.isNotBlank() }
            .distinctBy { it.url.lowercase() }
            .take(4)

        SearchResult(contextText = sb.toString(), sources = sources)
    }

    private fun fetchGoogleNewsRss(query: String, credibleOnly: Boolean): List<Pair<String, WebSource?>> {
        val idNews = fetchGoogleNewsLocale(query, "id", "ID", "ID:id", credibleOnly)
        if (idNews.isNotEmpty()) return idNews
        return fetchGoogleNewsLocale(query, "en-US", "US", "US:en", credibleOnly)
    }

    private fun fetchGoogleNewsLocale(
        query: String,
        hl: String,
        gl: String,
        ceid: String,
        credibleOnly: Boolean
    ): List<Pair<String, WebSource?>> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://news.google.com/rss/search?q=$encoded&hl=$hl&gl=$gl&ceid=$ceid"
        val xml = httpGetBounded(url, MAX_HTML_BYTES) ?: return@runCatching emptyList()
        buildList {
            for (match in RSS_ITEM_REGEX.findAll(xml)) {
                if (size >= 5) break
                val item = match.groupValues[1]
                val title = RSS_TITLE_REGEX.find(item)?.groupValues?.get(1)?.let(::stripHtml)?.take(140).orEmpty()
                if (title.isBlank()) continue
                val pubDate = RSS_PUBDATE_REGEX.find(item)?.groupValues?.get(1)?.let(::stripHtml)?.take(25).orEmpty()
                val linkUrl = RSS_LINK_REGEX.find(item)?.groupValues?.get(1)?.let(::stripHtml).orEmpty()
                val srcMatch = RSS_SOURCE_REGEX.find(item)
                val srcUrl = srcMatch?.groupValues?.get(1).orEmpty()
                val srcName = srcMatch?.groupValues?.get(2)?.let(::stripHtml).orEmpty()
                val domain = extractHost(srcUrl)
                if (credibleOnly && !isCredibleHost(domain)) continue
                val tag = domain.ifBlank { srcName.ifBlank { "news" } }
                val datePart = if (pubDate.isNotBlank()) " ($pubDate)" else ""
                val resolvedUrl = decodeHref(linkUrl.ifBlank { srcUrl })
                val source = if (resolvedUrl.startsWith("https://", ignoreCase = true)) {
                    WebSource(
                        title = title,
                        domain = domain.ifBlank { extractHost(resolvedUrl) }.ifBlank { tag },
                        url = resolvedUrl
                    )
                } else null
                add("- [$tag]$datePart $title" to source)
            }
        }
    }.getOrDefault(emptyList())

    private fun fetchDuckDuckGo(query: String, credibleOnly: Boolean): List<Pair<String, WebSource?>> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val html = httpGetBounded("https://html.duckduckgo.com/html/?q=$encoded", MAX_HTML_BYTES)
            ?: return@runCatching emptyList()

        val titles = DDG_LINK_REGEX.findAll(html).take(10).toList()
        val snippets = DDG_SNIPPET_REGEX.findAll(html).take(10).toList()
        buildList {
            titles.forEachIndexed { idx, match ->
                if (size >= 4) return@forEachIndexed
                val rawHref = match.groupValues[1]
                val resolvedUrl = decodeHref(rawHref)
                val domain = extractHost(resolvedUrl)
                if (credibleOnly && !isCredibleHost(domain)) return@forEachIndexed
                val title = stripHtml(match.groupValues[2]).take(100)
                val snippet = snippets.getOrNull(idx)?.groupValues?.get(1)
                    ?.let { stripHtml(it) }?.take(260).orEmpty()
                if (title.isNotBlank()) {
                    val prefix = if (domain.isNotBlank()) "[$domain] " else ""
                    val source = if (resolvedUrl.startsWith("https://", ignoreCase = true) && domain.isNotBlank()) {
                        WebSource(title = title, domain = domain, url = resolvedUrl)
                    } else null
                    add("- $prefix$title: $snippet".trimEnd(':', ' ') to source)
                }
            }
        }
    }.getOrDefault(emptyList())

    private fun fetchWikipedia(query: String): List<Pair<String, WebSource?>> {
        val idResults = fetchWikiLang("id", query)
        if (idResults.isNotEmpty()) return idResults
        return fetchWikiLang("en", query)
    }

    private fun fetchWikiLang(lang: String, query: String): List<Pair<String, WebSource?>> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=2&format=json&utf8=1"
        val raw = httpGetBounded(url, 32 * 1024) ?: return@runCatching emptyList()
        val arr = JSONObject(raw).optJSONObject("query")?.optJSONArray("search")
            ?: return@runCatching emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                val snippet = stripHtml(obj.optString("snippet", "")).take(260)
                if (title.isNotBlank() && snippet.isNotBlank()) {
                    val wikiUrl = "https://$lang.wikipedia.org/wiki/${URLEncoder.encode(title.replace(' ', '_'), "UTF-8")}"
                    val source = WebSource(title = title, domain = "$lang.wikipedia.org", url = wikiUrl)
                    add("- [wikipedia.$lang] $title: $snippet" to source)
                }
            }
        }
    }.getOrDefault(emptyList())

    private fun httpGetBounded(rawUrl: String, maxBytes: Int): String? {
        val (_, bytes) = CloudflareDohClient.getBytes(
            rawUrl = rawUrl,
            maxBytes = maxBytes,
            headers = mapOf(
                "User-Agent" to "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
                "Accept-Language" to "id-ID,id;q=0.9,en;q=0.8"
            ),
            connectTimeoutMs = CONNECT_TIMEOUT_MS,
            readTimeoutMs = READ_TIMEOUT_MS
        ) ?: return null
        return String(bytes, Charsets.UTF_8)
    }

    private fun decodeHref(href: String): String = runCatching {
        val decoded = if (href.contains("uddg=")) {
            val part = href.substringAfter("uddg=").substringBefore('&')
            java.net.URLDecoder.decode(part, "UTF-8")
        } else {
            href.trim()
        }
        when {
            decoded.startsWith("https://", ignoreCase = true) -> decoded
            decoded.startsWith("//") -> "https:$decoded"
            else -> decoded
        }
    }.getOrDefault("")

    private fun extractHost(href: String): String = runCatching {
        val decoded = decodeHref(href)
        URL(decoded).host.removePrefix("www.")
    }.getOrDefault("")

    private fun stripHtml(raw: String): String = raw
        .replace(HTML_TAG_REGEX, " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&nbsp;", " ")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()
}
