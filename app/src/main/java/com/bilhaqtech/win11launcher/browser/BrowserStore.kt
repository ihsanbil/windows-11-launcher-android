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
    /** Send what is typed in the address bar to the search engine for suggestions. */
    val searchSuggestions: Boolean = true,
    /** Memory Saver: background tabs idle this long are put to sleep; 0 turns it off. */
    val memorySaverMinutes: Int = 10,
    /** Experiments switched away from their default on portal://flags (id -> on). */
    val experiments: Map<String, Boolean> = emptyMap(),
    /** Accessibility: zoom new tabs start at (%), smallest font pages may use (0 = the page decides), focus ring. */
    val defaultZoom: Int = 100,
    val minFontSize: Int = 0,
    val focusHighlight: Boolean = false,
)

/** Favorites, history, extensions and settings, kept in SharedPreferences as JSON. */
class BrowserStore(context: Context, profile: BrowserProfile = BrowserProfile(BrowserProfile.DEFAULT_ID, "")) {
    private val prefs = context.applicationContext.getSharedPreferences(profile.prefsName, Context.MODE_PRIVATE)

    init {
        // Incognito and Guest always start empty
        if (profile.ephemeral) clear()
    }

    fun clear() = prefs.edit().clear().apply()

    fun loadBookmarks(): List<Bookmark> = readArray(KEY_BOOKMARKS) { Bookmark(it.getString("t"), it.getString("u"), it.optLong("a")) }

    fun saveBookmarks(list: List<Bookmark>) =
        writeArray(KEY_BOOKMARKS, list) { JSONObject().put("t", it.title).put("u", it.url).put("a", it.added) }

    fun loadReadingList(): List<ReadingItem> = readArray(KEY_READING) {
        ReadingItem(it.getString("t"), it.getString("u"), it.optLong("a"), it.optBoolean("r"))
    }

    fun saveReadingList(list: List<ReadingItem>) = writeArray(KEY_READING, list) {
        JSONObject().put("t", it.title).put("u", it.url).put("a", it.added).put("r", it.read)
    }

    fun markReadingRemoved(url: String) = updateTombstones { it.put("rl", (it.optJSONObject("rl") ?: JSONObject()).put(url, now())) }

    // ---- Deletion markers, so a sync doesn't bring back what was removed on another device ----

    private fun tombstones(): JSONObject =
        prefs.getString(KEY_TOMBSTONES, null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()

    fun markBookmarkRemoved(url: String) = updateTombstones { it.put("bm", (it.optJSONObject("bm") ?: JSONObject()).put(url, now())) }

    fun markScriptRemoved(id: String) = updateTombstones { it.put("us", (it.optJSONObject("us") ?: JSONObject()).put(id, now())) }

    fun markHistoryCleared() = updateTombstones { it.put("hist", now()) }

    private fun updateTombstones(change: (JSONObject) -> Unit) {
        val t = tombstones()
        change(t)
        prefs.edit().putString(KEY_TOMBSTONES, t.toString()).apply()
    }

    private fun now() = System.currentTimeMillis()

    // ---- Google account (this device only; never part of a backup) ----

    fun loadAccount(): GoogleAccount? {
        val o = prefs.getString(KEY_ACCOUNT, null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        val email = o.optString("email").ifBlank { return null }
        return GoogleAccount(email, o.optString("name"), o.optString("photo"), o.optLong("synced"), o.optBoolean("web"))
    }

    fun saveAccount(a: GoogleAccount?) {
        if (a == null) prefs.edit().remove(KEY_ACCOUNT).apply()
        else prefs.edit().putString(
            KEY_ACCOUNT,
            JSONObject().put("email", a.email).put("name", a.name).put("photo", a.photoUrl).put("synced", a.lastSync).put("web", a.web).toString()
        ).apply()
    }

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
            searchSuggestions = o.optBoolean("suggest", true),
            memorySaverMinutes = o.optInt("ms", 10).coerceAtLeast(0),
            defaultZoom = o.optInt("dz", 100).coerceIn(30, 300),
            minFontSize = o.optInt("mf", 0).coerceIn(0, 72),
            focusHighlight = o.optBoolean("fh", false),
            experiments = o.optJSONObject("exp")?.let { e -> e.keys().asSequence().associateWith { e.optBoolean(it) } }.orEmpty(),
            enabledExtensions = if (ext == null) BrowserSettings().enabledExtensions else
                (0 until ext.length()).mapNotNull { runCatching { BuiltInExtension.valueOf(ext.getString(it)) }.getOrNull() }.toSet(),
        )
    }

    fun saveSettings(s: BrowserSettings) {
        val o = JSONObject()
            .put("engine", s.searchEngine.name)
            .put("desktop", s.desktopMode)
            .put("suggest", s.searchSuggestions)
            .put("ms", s.memorySaverMinutes)
            .put("ext", JSONArray(s.enabledExtensions.map { it.name }))
            .put("exp", JSONObject(s.experiments))
            .put("dz", s.defaultZoom)
            .put("mf", s.minFontSize)
            .put("fh", s.focusHighlight)
            .put("mt", now())
        prefs.edit().putString(KEY_SETTINGS, o.toString()).apply()
    }

    /** Everything the profile holds, as one JSON document (backup / move to another device). */
    fun exportAll(): String {
        val o = JSONObject().put("format", EXPORT_FORMAT).put("version", 1).put("exported", System.currentTimeMillis())
        for (key in EXPORT_KEYS) prefs.getString(key, null)?.let { raw ->
            o.put(key, if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw))
        }
        return o.toString(2)
    }

    /** Restores a backup made by [exportAll]. Returns false (and changes nothing) if it isn't one. */
    fun importAll(json: String): Boolean {
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return false
        if (o.optString("format") != EXPORT_FORMAT) return false
        val edit = prefs.edit()
        for (key in EXPORT_KEYS) o.opt(key)?.let { edit.putString(key, it.toString()) }
        edit.apply()
        return true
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
        private const val KEY_TOMBSTONES = "tombstones"
        private const val KEY_READING = "reading"
        private const val KEY_ACCOUNT = "account"
        private const val EXPORT_FORMAT = "bilhaqtech-browser-backup"
        private val EXPORT_KEYS = listOf(KEY_SETTINGS, KEY_BOOKMARKS, KEY_HISTORY, KEY_SCRIPTS, KEY_READING, KEY_TOMBSTONES)
        const val MAX_HISTORY = 500
    }
}
