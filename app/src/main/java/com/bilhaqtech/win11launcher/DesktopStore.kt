package com.bilhaqtech.win11launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

/**
 * Persists the simulated desktop (files, recycle bin, personalization) between app launches.
 * Uses SharedPreferences + JSON: the data set is tiny, so a database would be overkill.
 */
class DesktopStore(context: Context) {

    /** An open window to bring back; a browser window also keeps its profile and tabs. */
    data class SavedWindow(
        val window: OpenWindow,
        val profileId: String? = null,
        val tabs: List<String> = emptyList(),
        val pinnedTabs: Int = 0,
        val activeTab: Int = 0
    )

    data class Snapshot(
        val desktopFiles: List<DesktopFile>,
        val recycleBinFiles: List<DesktopFile>,
        val wallpaperTheme: WallpaperTheme,
        val iconSize: IconSize,
        val nightLightEnabled: Boolean,
        val language: AppLanguage,
        /** Apps pinned to the Start menu / taskbar, as "package/activity" keys (see InstalledApp.key). */
        val pinnedStart: List<String> = emptyList(),
        val pinnedTaskbar: List<String> = emptyList(),
        /** False until default Start pins were chosen once, so unpinning everything is respected. */
        val pinsInitialized: Boolean = false,
        val showDesktopIcons: Boolean = true,
        /** Where the user dragged desktop icons, by file id. */
        val iconPositions: Map<String, GridCell> = emptyMap(),
        val autoArrange: Boolean = false,
        /** Personalization > Colors; null accent means the default blue. */
        val accent: Color? = null,
        val transparency: Boolean = true,
        /** Open windows and virtual desktops, so they come back after the launcher was closed. */
        val windows: List<SavedWindow> = emptyList(),
        val desktops: List<String> = listOf(FIRST_DESKTOP),
        val currentDesktop: String = FIRST_DESKTOP
    )

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Returns null on first launch (or if stored data is unreadable), so callers use defaults. */
    fun load(): Snapshot? {
        val raw = prefs.getString(KEY_STATE, null) ?: return null
        return try {
            val json = JSONObject(raw)
            Snapshot(
                desktopFiles = json.getJSONArray("desktopFiles").toFiles(),
                recycleBinFiles = json.getJSONArray("recycleBinFiles").toFiles(),
                wallpaperTheme = enumOrDefault(json.optString("wallpaperTheme"), WallpaperTheme.BLOOM_DARK),
                iconSize = enumOrDefault(json.optString("iconSize"), IconSize.MEDIUM),
                nightLightEnabled = json.optBoolean("nightLightEnabled", false),
                language = enumOrDefault(json.optString("language"), AppLanguage.fromSystem()),
                pinnedStart = json.optJSONArray("pinnedStart").toStrings(),
                pinnedTaskbar = json.optJSONArray("pinnedTaskbar").toStrings(),
                pinsInitialized = json.optBoolean("pinsInitialized", false),
                showDesktopIcons = json.optBoolean("showDesktopIcons", true),
                iconPositions = json.optJSONObject("iconPositions").toCells(),
                autoArrange = json.optBoolean("autoArrange", false),
                accent = if (json.has("accent")) Color(json.getLong("accent")) else null,
                transparency = json.optBoolean("transparency", true),
                windows = json.optJSONArray("windows").toWindows(),
                desktops = json.optJSONArray("desktops").toStrings().ifEmpty { listOf(FIRST_DESKTOP) },
                currentDesktop = json.optString("currentDesktop", FIRST_DESKTOP)
            )
        } catch (e: Exception) {
            null
        }
    }

    fun save(snapshot: Snapshot) {
        val json = JSONObject()
            .put("version", 1)
            .put("desktopFiles", snapshot.desktopFiles.toJson())
            .put("recycleBinFiles", snapshot.recycleBinFiles.toJson())
            .put("wallpaperTheme", snapshot.wallpaperTheme.name)
            .put("iconSize", snapshot.iconSize.name)
            .put("nightLightEnabled", snapshot.nightLightEnabled)
            .put("language", snapshot.language.name)
            .put("pinnedStart", JSONArray(snapshot.pinnedStart))
            .put("pinnedTaskbar", JSONArray(snapshot.pinnedTaskbar))
            .put("pinsInitialized", snapshot.pinsInitialized)
            .put("showDesktopIcons", snapshot.showDesktopIcons)
            .put("iconPositions", JSONObject().also { o -> snapshot.iconPositions.forEach { (id, c) -> o.put(id, "${c.col},${c.row}") } })
            .put("autoArrange", snapshot.autoArrange)
            .putOpt("accent", snapshot.accent?.toArgb()?.toLong()?.and(0xFFFFFFFFL))
            .put("transparency", snapshot.transparency)
            .put("windows", JSONArray().also { a -> snapshot.windows.forEach { a.put(it.toJson()) } })
            .put("desktops", JSONArray(snapshot.desktops))
            .put("currentDesktop", snapshot.currentDesktop)
        prefs.edit().putString(KEY_STATE, json.toString()).apply()
    }

    /** The whole saved desktop as JSON, for Settings > Accounts > Backup. Null before the first save. */
    fun exportJson(): String? = prefs.getString(KEY_STATE, null)

    /** Replaces the saved desktop with a backup; false (and nothing changed) when it is not one. */
    fun importJson(raw: String): Boolean {
        if (!runCatching { JSONObject(raw).has("desktopFiles") }.getOrDefault(false)) return false
        val previous = prefs.getString(KEY_STATE, null)
        prefs.edit().putString(KEY_STATE, raw).commit()
        if (load() != null) return true
        prefs.edit().putString(KEY_STATE, previous).commit()
        return false
    }

    private fun List<DesktopFile>.toJson(): JSONArray = JSONArray().also { array ->
        forEach { file ->
            array.put(
                JSONObject()
                    .put("id", file.id)
                    .put("name", file.name)
                    .put("content", file.content)
                    .put("isSystem", file.isSystem)
                    .put("type", file.type.name)
                    .put("modified", file.modified)
            )
        }
    }

    private fun SavedWindow.toJson(): JSONObject {
        val w = window
        return JSONObject()
            .put("id", w.id).put("title", w.title).put("type", w.type.name)
            .put("max", w.isMaximized).put("min", w.isMinimized)
            .put("x", w.xDp.value.toDouble()).put("y", w.yDp.value.toDouble())
            .putOpt("w", w.widthDp?.value?.toDouble()).putOpt("h", w.heightDp?.value?.toDouble())
            .putOpt("snap", w.snap?.let { JSONArray(listOf(it.left, it.top, it.right, it.bottom).map(Float::toDouble)) })
            .putOpt("file", w.associatedFileId)
            .put("draft", w.draftContent)
            .put("desk", w.desktopId)
            .putOpt("profile", profileId)
            .put("tabs", JSONArray(tabs))
            .put("pinned", pinnedTabs)
            .put("active", activeTab)
    }

    private fun JSONArray?.toWindows(): List<SavedWindow> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { i ->
            val o = optJSONObject(i) ?: return@mapNotNull null
            val type = runCatching { WindowType.valueOf(o.getString("type")) }.getOrNull() ?: return@mapNotNull null
            val snap = o.optJSONArray("snap")?.takeIf { it.length() == 4 }?.let {
                SnapRect(it.getDouble(0).toFloat(), it.getDouble(1).toFloat(), it.getDouble(2).toFloat(), it.getDouble(3).toFloat())
            }
            SavedWindow(
                window = OpenWindow(
                    id = o.getString("id"),
                    title = o.optString("title"),
                    type = type,
                    isMaximized = o.optBoolean("max"),
                    isMinimized = o.optBoolean("min"),
                    xDp = o.optDouble("x", 40.0).toFloat().dp,
                    yDp = o.optDouble("y", 100.0).toFloat().dp,
                    widthDp = o.optDouble("w").takeUnless { it.isNaN() }?.toFloat()?.dp,
                    heightDp = o.optDouble("h").takeUnless { it.isNaN() }?.toFloat()?.dp,
                    snap = snap,
                    associatedFileId = o.optString("file").ifEmpty { null },
                    draftContent = o.optString("draft"),
                    desktopId = o.optString("desk", FIRST_DESKTOP)
                ),
                profileId = o.optString("profile").ifEmpty { null },
                tabs = o.optJSONArray("tabs").toStrings(keepEmpty = true),
                pinnedTabs = o.optInt("pinned"),
                activeTab = o.optInt("active")
            )
        }
    }

    private fun JSONObject?.toCells(): Map<String, GridCell> {
        if (this == null) return emptyMap()
        return keys().asSequence().mapNotNull { id ->
            val parts = optString(id).split(',').mapNotNull { it.toIntOrNull() }
            if (parts.size == 2) id to GridCell(parts[0], parts[1]) else null
        }.toMap()
    }

    private fun JSONArray?.toStrings(keepEmpty: Boolean = false): List<String> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf { s -> keepEmpty || s.isNotEmpty() } }

    private fun JSONArray.toFiles(): List<DesktopFile> = (0 until length()).mapNotNull { i ->
        val o = optJSONObject(i) ?: return@mapNotNull null
        val type = runCatching { DesktopFileType.valueOf(o.getString("type")) }.getOrNull()
            ?: return@mapNotNull null
        DesktopFile(
            id = o.getString("id"),
            name = o.optString("name"),
            content = o.optString("content"),
            isSystem = o.optBoolean("isSystem", false),
            type = type,
            modified = o.optLong("modified", 0L)
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(default)

    private companion object {
        const val PREFS_NAME = "win11_desktop"
        const val KEY_STATE = "state_v1"
    }
}
