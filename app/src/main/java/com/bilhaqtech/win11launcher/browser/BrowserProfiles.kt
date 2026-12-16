package com.bilhaqtech.win11launcher.browser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class ProfileKind { NORMAL, INCOGNITO, GUEST }

/**
 * A browser profile: its own favorites, history, extensions, Google account and (where the
 * system WebView supports it) its own cookies and site data. Each profile opens in its own window.
 */
data class BrowserProfile(
    val id: String,
    val name: String,
    val color: GroupColor = GroupColor.BLUE,
    val kind: ProfileKind = ProfileKind.NORMAL,
) {
    /** Incognito and Guest keep nothing once their window closes. */
    val ephemeral: Boolean get() = kind != ProfileKind.NORMAL

    /** SharedPreferences file; the first profile keeps the file used before profiles existed. */
    val prefsName: String get() = if (id == DEFAULT_ID) "win11_browser" else "win11_browser_$id"

    /** Name of the WebView profile holding this profile's cookies and storage. */
    val webProfileName: String get() = if (id == DEFAULT_ID) androidx.webkit.Profile.DEFAULT_PROFILE_NAME else "w11_$id"

    companion object {
        const val DEFAULT_ID = "default"
        val Incognito = BrowserProfile("incognito", "Incognito", GroupColor.GREY, ProfileKind.INCOGNITO)
        val Guest = BrowserProfile("guest", "Guest", GroupColor.GREY, ProfileKind.GUEST)
    }
}

/** The list of profiles on this device and the "who's using the browser?" picker setting. */
class BrowserProfiles(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("win11_browser_profiles", Context.MODE_PRIVATE)

    fun list(): List<BrowserProfile> {
        val arr = prefs.getString(KEY_LIST, null)?.let { runCatching { JSONArray(it) }.getOrNull() }
        val saved = (0 until (arr?.length() ?: 0)).mapNotNull { i ->
            val o = arr!!.getJSONObject(i)
            runCatching {
                BrowserProfile(o.getString("id"), o.getString("name"), GroupColor.valueOf(o.optString("color", "BLUE")))
            }.getOrNull()
        }
        return if (saved.none { it.id == BrowserProfile.DEFAULT_ID }) listOf(BrowserProfile(BrowserProfile.DEFAULT_ID, "")) + saved else saved
    }

    private fun save(list: List<BrowserProfile>) {
        prefs.edit().putString(KEY_LIST, JSONArray(list.map {
            JSONObject().put("id", it.id).put("name", it.name).put("color", it.color.name)
        }).toString()).apply()
    }

    fun add(name: String): BrowserProfile {
        val list = list()
        val used = list.map { it.color }.toSet()
        val color = GroupColor.entries.firstOrNull { it !in used } ?: GroupColor.entries[list.size % GroupColor.entries.size]
        val p = BrowserProfile("p" + System.currentTimeMillis().toString(36), name, color)
        save(list + p)
        return p
    }

    fun rename(profile: BrowserProfile, name: String) = save(list().map { if (it.id == profile.id) it.copy(name = name) else it })

    /** Deletes a profile and everything it stored on this device (not what is synced to its account). */
    fun remove(profile: BrowserProfile) {
        if (profile.id == BrowserProfile.DEFAULT_ID) return
        save(list().filter { it.id != profile.id })
        app.getSharedPreferences(profile.prefsName, Context.MODE_PRIVATE).edit().clear().apply()
        app.deleteSharedPreferences(profile.prefsName)
        photoFile(profile).delete()
        deleteWebProfile(profile)
        if (lastUsedId == profile.id) lastUsedId = BrowserProfile.DEFAULT_ID
    }

    fun find(id: String): BrowserProfile? = list().firstOrNull { it.id == id }

    var showOnStartup: Boolean
        get() = prefs.getBoolean(KEY_PICKER, true)
        set(v) { prefs.edit().putBoolean(KEY_PICKER, v).apply() }

    var lastUsedId: String
        get() = prefs.getString(KEY_LAST, BrowserProfile.DEFAULT_ID) ?: BrowserProfile.DEFAULT_ID
        set(v) { prefs.edit().putString(KEY_LAST, v).apply() }

    fun lastUsed(): BrowserProfile = find(lastUsedId) ?: list().first()

    fun account(profile: BrowserProfile): GoogleAccount? = BrowserStore(app, profile).loadAccount()

    /** Name shown for a profile: its own, else the signed-in account's, else "Person N". */
    fun displayName(profile: BrowserProfile, personLabel: (Int) -> String): String =
        profile.name.ifBlank { account(profile)?.name?.ifBlank { null } ?: personLabel(list().indexOfFirst { it.id == profile.id } + 1) }

    /** Picker on start: once someone is signed in, or when there is more than one profile. */
    fun shouldShowPicker(): Boolean = showOnStartup && list().let { l -> l.size > 1 || l.any { account(it) != null } }

    fun photoFile(profile: BrowserProfile) = File(app.filesDir, "profiles/${profile.id}.png")

    fun photo(profile: BrowserProfile): Bitmap? =
        photoFile(profile).takeIf { it.isFile }?.let { runCatching { BitmapFactory.decodeFile(it.path) }.getOrNull() }

    companion object {
        private const val KEY_LIST = "profiles"
        private const val KEY_PICKER = "show_picker"
        private const val KEY_LAST = "last"

        /** True when this device's WebView can keep cookies and storage apart per profile. */
        val separateSiteData: Boolean by lazy {
            runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) }.getOrDefault(false)
        }

        /** Puts [wv] in [profile]'s cookie jar; must run before the WebView loads anything. */
        fun attach(wv: WebView, profile: BrowserProfile) {
            if (!separateSiteData || profile.id == BrowserProfile.DEFAULT_ID) return
            runCatching {
                ProfileStore.getInstance().getOrCreateProfile(profile.webProfileName)
                WebViewCompat.setProfile(wv, profile.webProfileName)
            }
        }

        /** [profile]'s own cookie jar (the shared one when profiles can't be kept apart). */
        fun cookieManager(profile: BrowserProfile): android.webkit.CookieManager {
            if (!separateSiteData || profile.id == BrowserProfile.DEFAULT_ID) return android.webkit.CookieManager.getInstance()
            return runCatching { ProfileStore.getInstance().getOrCreateProfile(profile.webProfileName).cookieManager }
                .getOrElse { android.webkit.CookieManager.getInstance() }
        }

        /** Signs the profile out of Google sites (what signing out of the browser does), best effort. */
        fun clearGoogleCookies(profile: BrowserProfile) {
            val cm = cookieManager(profile)
            val sites = listOf(
                "https://accounts.google.com" to ".google.com",
                "https://www.google.com" to ".google.com",
                "https://myaccount.google.com" to ".google.com",
                "https://mail.google.com" to ".google.com",
                "https://www.youtube.com" to ".youtube.com",
            )
            sites.forEach { (url, domain) ->
                val names = cm.getCookie(url).orEmpty().split(';').map { it.substringBefore('=').trim() }.filter { it.isNotEmpty() }
                names.forEach { name ->
                    cm.setCookie(url, "$name=; Max-Age=0; Path=/; Secure; Domain=$domain")
                    cm.setCookie(url, "$name=; Max-Age=0; Path=/; Secure")
                }
            }
            cm.flush()
        }

        /** Throws away a profile's cookies and site data (after its WebViews are destroyed). */
        fun deleteWebProfile(profile: BrowserProfile) {
            if (!separateSiteData || profile.id == BrowserProfile.DEFAULT_ID) return
            runCatching { ProfileStore.getInstance().deleteProfile(profile.webProfileName) }
        }
    }
}
