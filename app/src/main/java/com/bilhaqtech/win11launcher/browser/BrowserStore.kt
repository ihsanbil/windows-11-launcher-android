package com.bilhaqtech.win11launcher.browser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Built-in extensions, implemented natively so they work on every site without setup. */
enum class BuiltInExtension { AD_BLOCKER, DARK_MODE, VIDEO_SPEED, ALLOW_COPY }

data class BrowserSettings(
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val desktopMode: Boolean = false,
    val enabledExtensions: Set<BuiltInExtension> = setOf(BuiltInExtension.AD_BLOCKER),
)

/** Favorites, history, extensions and settings, kept in SharedPreferences as JSON. */
class BrowserStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("win11_browser", Context.MODE_PRIVATE)

    fun loadBookmarks(): List<Bookmark> = readArray(KEY_BOOKMARKS) { Bookmark(it.getString("t"), it.getString("u")) }

    fun saveBookmarks(list: List<Bookmark>) = writeArray(KEY_BOOKMARKS, list) { JSONObject().put("t", it.title).put("u", it.url) }

    fun loadHistory(): List<HistoryEntry> =
        readArray(KEY_HISTORY) { HistoryEntry(it.getString("t"), it.getString("u"), it.getLong("d")) }

    fun saveHistory(list: List<HistoryEntry>) =
        writeArray(KEY_HISTORY, list.take(MAX_HISTORY)) { JSONObject().put("t", it.title).put("u", it.url).put("d", it.time) }

    fun loadScripts(): List<UserScript> = readArray(KEY_SCRIPTS) { o ->
        UserScript.parse(o.getString("code"), o.optString("src").ifBlank { null }, o.getString("id"))
            ?.copy(enabled = o.optBoolean("on", true))
    }

    fun saveScripts(list: List<UserScript>) = writeArray(KEY_SCRIPTS, list) {
        JSONObject().put("id", it.id).put("code", it.code).put("on", it.enabled).put("src", it.sourceUrl ?: "")
    }

    fun loadSettings(): BrowserSettings {
        val o = prefs.getString(KEY_SETTINGS, null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return BrowserSettings()
        val ext = o.optJSONArray("ext")
        return BrowserSettings(
            searchEngine = runCatching { SearchEngine.valueOf(o.getString("engine")) }.getOrDefault(SearchEngine.GOOGLE),
            desktopMode = o.optBoolean("desktop", false),
            enabledExtensions = if (ext == null) BrowserSettings().enabledExtensions else
                (0 until ext.length()).mapNotNull { runCatching { BuiltInExtension.valueOf(ext.getString(it)) }.getOrNull() }.toSet(),
        )
    }

    fun saveSettings(s: BrowserSettings) {
        val o = JSONObject()
            .put("engine", s.searchEngine.name)
            .put("desktop", s.desktopMode)
            .put("ext", JSONArray(s.enabledExtensions.map { it.name }))
        prefs.edit().putString(KEY_SETTINGS, o.toString()).apply()
    }

    private fun <T> readArray(key: String, map: (JSONObject) -> T?): List<T> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { i -> runCatching { map(array.getJSONObject(i)) }.getOrNull() }
    }

    private fun <T> writeArray(key: String, list: List<T>, map: (T) -> JSONObject) {
        val array = JSONArray()
        list.forEach { array.put(map(it)) }
        prefs.edit().putString(key, array.toString()).apply()
    }

    companion object {
        private const val KEY_BOOKMARKS = "bookmarks"
        private const val KEY_HISTORY = "history"
        private const val KEY_SCRIPTS = "scripts"
        private const val KEY_SETTINGS = "settings"
        const val MAX_HISTORY = 500
    }
}
