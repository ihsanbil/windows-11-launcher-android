package com.example

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists the simulated desktop (files, recycle bin, personalization) between app launches.
 * Uses SharedPreferences + JSON: the data set is tiny, so a database would be overkill.
 */
class DesktopStore(context: Context) {

    data class Snapshot(
        val desktopFiles: List<DesktopFile>,
        val recycleBinFiles: List<DesktopFile>,
        val wallpaperTheme: WallpaperTheme,
        val iconSize: IconSize,
        val nightLightEnabled: Boolean,
        val language: AppLanguage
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
                language = enumOrDefault(json.optString("language"), AppLanguage.fromSystem())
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
        prefs.edit().putString(KEY_STATE, json.toString()).apply()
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
            )
        }
    }

    private fun JSONArray.toFiles(): List<DesktopFile> = (0 until length()).mapNotNull { i ->
        val o = optJSONObject(i) ?: return@mapNotNull null
        val type = runCatching { DesktopFileType.valueOf(o.getString("type")) }.getOrNull()
            ?: return@mapNotNull null
        DesktopFile(
            id = o.getString("id"),
            name = o.optString("name"),
            content = o.optString("content"),
            isSystem = o.optBoolean("isSystem", false),
            type = type
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(default)

    private companion object {
        const val PREFS_NAME = "win11_desktop"
        const val KEY_STATE = "state_v1"
    }
}
