package com.bilhaqtech.win11launcher.browser

import java.net.URLEncoder

/** [added] (epoch ms) lets sync tell a re-added favorite from one deleted on another device. */
data class Bookmark(val title: String, val url: String, val added: Long = 0L)

data class HistoryEntry(val title: String, val url: String, val time: Long)

/** An article saved for later. */
data class ReadingItem(val title: String, val url: String, val added: Long, val read: Boolean = false)

/** Colours a tab group can take (Windows accent palette). */
enum class GroupColor(val argb: Long) {
    BLUE(0xFF4CC2FF), GREEN(0xFF6CCB5F), YELLOW(0xFFFFC83D), ORANGE(0xFFFF8C64),
    RED(0xFFFF99A4), PINK(0xFFE48BD9), PURPLE(0xFFB4A0FF), CYAN(0xFF4FD8E0), GREY(0xFFA0A0A0),
}

enum class SearchEngine(val label: String, val queryUrl: String, val suggestUrl: String) {
    GOOGLE("Google", "https://www.google.com/search?q=", "https://suggestqueries.google.com/complete/search?client=firefox&q="),
    BING("Bing", "https://www.bing.com/search?q=", "https://api.bing.com/osjson.aspx?query="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=", "https://duckduckgo.com/ac/?type=list&q="),
}

enum class RunAt { DOCUMENT_START, DOCUMENT_END, DOCUMENT_IDLE }

/**
 * A browser extension. Android WebView cannot load Chrome Web Store (.crx) extensions, so extensions
 * here are userscripts (the Tampermonkey / Greasemonkey format), plus a few built-in ones implemented
 * natively (ad blocker, dark mode).
 */
data class UserScript(
    val id: String,
    val name: String,
    val description: String,
    val version: String,
    val matches: List<String>, // @match patterns (Chrome match-pattern syntax)
    val includes: List<String>, // @include globs (* wildcards)
    val excludes: List<String>,
    val runAt: RunAt,
    val code: String,
    val enabled: Boolean = true,
    val sourceUrl: String? = null,
) {
    fun appliesTo(url: String): Boolean {
        if (excludes.any { globMatches(it, url) || matchPatternMatches(it, url) }) return false
        if (matches.isEmpty() && includes.isEmpty()) return true
        return matches.any { matchPatternMatches(it, url) } || includes.any { globMatches(it, url) }
    }

    companion object {
        /**
         * Parses a userscript with a `// ==UserScript==` metadata block. Returns null if there is no
         * metadata block or no code.
         */
        fun parse(source: String, sourceUrl: String? = null, id: String = "us_${System.currentTimeMillis()}"): UserScript? {
            val start = source.indexOf("==UserScript==")
            val end = source.indexOf("==/UserScript==")
            if (start == -1 || end == -1 || end < start) return null
            val meta = source.substring(start, end).lines()
            var name = ""
            var description = ""
            var version = ""
            var runAt = RunAt.DOCUMENT_END
            val matches = mutableListOf<String>()
            val includes = mutableListOf<String>()
            val excludes = mutableListOf<String>()
            val metaLine = Regex("""^\s*//\s*@([\w:-]+)\s+(.*?)\s*$""")
            for (line in meta) {
                val m = metaLine.find(line) ?: continue
                val (key, value) = m.destructured
                when (key) {
                    "name" -> if (name.isEmpty()) name = value
                    "description" -> if (description.isEmpty()) description = value
                    "version" -> version = value
                    "match" -> matches += value
                    "include" -> includes += value
                    "exclude", "exclude-match" -> excludes += value
                    "run-at" -> runAt = when (value) {
                        "document-start" -> RunAt.DOCUMENT_START
                        "document-idle" -> RunAt.DOCUMENT_IDLE
                        else -> RunAt.DOCUMENT_END
                    }
                }
            }
            if (source.substring(end).lines().drop(1).all { it.isBlank() }) return null
            return UserScript(
                id = id,
                name = name.ifBlank { "Userscript" },
                description = description,
                version = version,
                matches = matches,
                includes = includes,
                excludes = excludes,
                runAt = runAt,
                code = source,
                sourceUrl = sourceUrl,
            )
        }

        // Chrome match pattern, e.g. <all_urls>, "*://*.example.com/path*" or "https://example.com/*".
        // (Written as line comments: Kotlin block comments nest, and these patterns contain slash-star.)
        fun matchPatternMatches(pattern: String, url: String): Boolean {
            if (pattern == "<all_urls>") return url.startsWith("http://") || url.startsWith("https://")
            val schemeSep = pattern.indexOf("://")
            if (schemeSep == -1) return false
            val scheme = pattern.substring(0, schemeSep)
            val rest = pattern.substring(schemeSep + 3)
            val slash = rest.indexOf('/')
            val host = if (slash == -1) rest else rest.substring(0, slash)
            val path = if (slash == -1) "/*" else rest.substring(slash)

            val urlSchemeSep = url.indexOf("://")
            if (urlSchemeSep == -1) return false
            val urlScheme = url.substring(0, urlSchemeSep)
            val urlRest = url.substring(urlSchemeSep + 3)
            val urlSlash = urlRest.indexOfAny(charArrayOf('/', '?', '#'))
            val urlHost = (if (urlSlash == -1) urlRest else urlRest.substring(0, urlSlash)).substringBefore(':').lowercase()
            val urlPath = if (urlSlash == -1) "/" else urlRest.substring(urlSlash).let { if (it.startsWith("/")) it else "/$it" }

            val schemeOk = when (scheme) {
                "*" -> urlScheme == "http" || urlScheme == "https"
                else -> scheme == urlScheme
            }
            if (!schemeOk) return false
            val hostOk = when {
                host == "*" -> true
                host.startsWith("*.") -> {
                    val base = host.substring(2).lowercase()
                    urlHost == base || urlHost.endsWith(".$base")
                }
                else -> host.lowercase() == urlHost
            }
            return hostOk && globMatches(path, urlPath)
        }

        /** Simple glob: `*` matches anything; everything else is literal. */
        fun globMatches(glob: String, text: String): Boolean {
            val regex = glob.split('*').joinToString(".*") { Regex.escape(it) }
            return Regex("^$regex$", RegexOption.IGNORE_CASE).matches(text)
        }
    }
}

/**
 * Turns what the user typed into the address bar into a URL: a URL as-is, a domain gets https://,
 * anything else becomes a web search.
 */
fun addressToUrl(input: String, engine: SearchEngine): String {
    val text = input.trim()
    if (text.isEmpty()) return ""
    val lower = text.lowercase()
    if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("file://") ||
        lower.startsWith("about:") || lower.startsWith("data:") || lower.startsWith("javascript:") ||
        lower.startsWith("content://")
    ) return text
    if (lower.startsWith(PortalPage.SCHEME)) return lower
    val looksLikeHost = !text.contains(' ') && (
        Regex("""^[\w-]+(\.[\w-]+)+(:\d+)?(/.*)?$""").matches(text) ||
            Regex("""^localhost(:\d+)?(/.*)?$""").matches(lower) ||
            Regex("""^\d{1,3}(\.\d{1,3}){3}(:\d+)?(/.*)?$""").matches(text)
        )
    return if (looksLikeHost) "https://$text" else engine.queryUrl + URLEncoder.encode(text, "UTF-8")
}

/** Host shown in the address bar / tab when there is no title yet. */
fun displayHost(url: String): String =
    url.substringAfter("://", url).substringBefore('/').substringBefore('?').removePrefix("www.")
