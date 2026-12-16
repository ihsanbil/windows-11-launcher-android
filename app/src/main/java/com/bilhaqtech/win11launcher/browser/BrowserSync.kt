package com.bilhaqtech.win11launcher.browser

import android.accounts.Account
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.Scope
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** The Google account the browser syncs with. */
/** [web]: signed in on Google's own sign-in page in the browser, not through Google Play services. */
data class GoogleAccount(
    val email: String,
    val name: String,
    val photoUrl: String,
    val lastSync: Long = 0L,
    val web: Boolean = false,
) {
    val initial: String get() = (name.ifBlank { email }).trim().firstOrNull()?.uppercase() ?: ""
}

/**
 * Sign in with Google through Google Play services. Only the hidden app folder of the user's
 * Drive is requested (drive.appdata): the browser can't see any of their other files.
 *
 * Needs an OAuth client of type "Android" in a Google Cloud project, registered with this app's
 * package name and the SHA-1 of the key the APK is signed with (see README).
 */
object GoogleAuth {
    private val scopes = listOf(
        Scope("https://www.googleapis.com/auth/drive.appdata"),
        Scope("openid"),
        Scope("email"),
        Scope("profile"),
    )

    sealed interface Outcome {
        class Token(val accessToken: String) : Outcome
        /** Google needs to show its account picker / consent screen. */
        class NeedsUser(val intent: PendingIntent) : Outcome
        /** [notConfigured]: Google rejected this app (no OAuth client for its package and signing key). */
        class Failed(val message: String, val notConfigured: Boolean = false) : Outcome
    }

    private fun failure(e: Throwable): Outcome.Failed = Outcome.Failed(
        e.message ?: e.javaClass.simpleName,
        notConfigured = (e as? ApiException)?.statusCode == CommonStatusCodes.DEVELOPER_ERROR,
    )

    /** Asks for a token; returns [Outcome.NeedsUser] when the user must pick an account or agree. */
    fun authorize(context: Context, email: String?, onResult: (Outcome) -> Unit) {
        val request = AuthorizationRequest.Builder()
            .setRequestedScopes(scopes)
            .apply { if (email != null) setAccount(Account(email, "com.google")) }
            .build()
        runCatching {
            Identity.getAuthorizationClient(context).authorize(request)
                .addOnSuccessListener { r ->
                    val token = r.accessToken
                    when {
                        r.hasResolution() && r.pendingIntent != null -> onResult(Outcome.NeedsUser(r.pendingIntent!!))
                        token != null -> onResult(Outcome.Token(token))
                        else -> onResult(Outcome.Failed("No access token"))
                    }
                }
                .addOnFailureListener { onResult(failure(it)) }
        }.onFailure { onResult(failure(it)) }
    }

    /** Reads the result of the consent screen started from [Outcome.NeedsUser]. */
    fun resultFromIntent(context: Context, data: Intent?): Outcome = runCatching {
        val r = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
        r.accessToken?.let { Outcome.Token(it) } ?: Outcome.Failed("No access token")
    }.getOrElse { failure(it) }

    /** Withdraws the browser's access to the account (sign out). */
    fun revoke(context: Context, email: String) {
        runCatching {
            Identity.getAuthorizationClient(context).revokeAccess(
                RevokeAccessRequest.builder().setAccount(Account(email, "com.google")).setScopes(scopes).build()
            )
        }
    }

    /** Name, e-mail and photo of the signed-in user. Network: call off the main thread. */
    fun userInfo(token: String): GoogleAccount {
        val o = JSONObject(Http.request("GET", "https://www.googleapis.com/oauth2/v3/userinfo", token))
        return GoogleAccount(o.getString("email"), o.optString("name"), o.optString("picture"))
    }
}

/** The sync file in the hidden app folder of the user's Google Drive (Drive REST v3). */
object DriveAppData {
    private const val FILE_NAME = "browser-sync.json"
    private const val API = "https://www.googleapis.com/drive/v3/files"
    private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"

    /** Id of the sync file, or null when this account has never synced. */
    fun findFile(token: String): String? {
        val q = URLEncoder.encode("name = '$FILE_NAME' and trashed = false", "UTF-8")
        val body = Http.request("GET", "$API?spaces=appDataFolder&fields=files(id)&q=$q", token)
        val files = JSONObject(body).optJSONArray("files") ?: return null
        return if (files.length() > 0) files.getJSONObject(0).getString("id") else null
    }

    fun download(token: String, id: String): String = Http.request("GET", "$API/$id?alt=media", token)

    fun upload(token: String, id: String?, json: String) {
        if (id != null) {
            Http.request("PATCH", "$UPLOAD/$id?uploadType=media", token, json, "application/json")
            return
        }
        val boundary = "bilhaqtech${System.nanoTime()}"
        val meta = JSONObject().put("name", FILE_NAME).put("parents", JSONArray().put("appDataFolder"))
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/json\r\n\r\n$json\r\n--$boundary--"
        Http.request("POST", "$UPLOAD?uploadType=multipart", token, body, "multipart/related; boundary=$boundary")
    }
}

/**
 * Who is signed in to Google in a profile, from the cookies of Google's own sign-in page: the same
 * account list Chromium reads to show the signed-in person. Needs no app registration with Google.
 */
object GoogleWebAccounts {
    const val SIGN_IN_URL = "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmyaccount.google.com%2F"
    private const val LIST_URL = "https://accounts.google.com/ListAccounts?gpsia=1&source=ChromiumBrowser&json=standard"

    fun isGoogle(url: String): Boolean {
        val host = runCatching { java.net.URI(url).host }.getOrNull()?.lowercase() ?: return false
        return host == "google.com" || host.endsWith(".google.com")
    }

    /** Signed-in accounts, first is the default one. Network: call off the main thread. */
    fun fetch(cookie: String, userAgent: String): List<GoogleAccount> {
        val conn = URL(LIST_URL).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("Cookie", cookie)
            conn.setRequestProperty("User-Agent", userAgent)
            if (conn.responseCode !in 200..299) return emptyList()
            return parse(conn.inputStream.use { it.readBytes().decodeToString() })
        } finally {
            conn.disconnect()
        }
    }

    /**
     * `["gaia.l.a.r",[["gaia.l.a",1,"Name","email",photo,...,signedOut(9),...],...]]`, sometimes
     * behind an anti-JSON prefix. Signed-out entries (still listed for the account chooser) are skipped.
     */
    fun parse(body: String): List<GoogleAccount> = runCatching {
        val root = JSONArray(body.substring(body.indexOf('[').coerceAtLeast(0)))
        val list = root.optJSONArray(1) ?: return emptyList()
        (0 until list.length()).mapNotNull { i ->
            val a = list.optJSONArray(i) ?: return@mapNotNull null
            fun str(index: Int) = if (a.isNull(index)) "" else a.optString(index)
            val email = str(3)
            if (!email.contains('@') || a.optInt(9, 0) == 1) null
            else GoogleAccount(email, str(2), str(4), web = true)
        }
    }.getOrDefault(emptyList())
}

internal object Http {
    class Status(val code: Int, message: String) : IOException("HTTP $code: $message")

    fun request(method: String, url: String, token: String, body: String? = null, type: String? = null): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            // HttpURLConnection has no PATCH; Google APIs accept the override header
            if (method == "PATCH") {
                conn.requestMethod = "POST"
                conn.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            } else conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", type ?: "application/json")
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { it.readBytes().decodeToString() }.orEmpty()
            if (code !in 200..299) throw Status(code, text.take(200))
            return text
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * Merges two backups (this device and the copy in Drive) into one that both keep:
 * favorites and extensions are united, deletions win over older copies, history is combined,
 * and the most recently changed settings are kept.
 */
object SyncMerge {
    fun merge(localJson: String, remoteJson: String?): String {
        val local = JSONObject(localJson)
        val remote = remoteJson?.let { runCatching { JSONObject(it) }.getOrNull() }
            ?.takeIf { it.optString("format") == local.optString("format") }
            ?: return localJson
        val out = JSONObject()
            .put("format", local.getString("format"))
            .put("version", 1)
            .put("exported", System.currentTimeMillis())

        // Deletion markers: newest time per key
        val lt = local.optJSONObject("tombstones") ?: JSONObject()
        val rt = remote.optJSONObject("tombstones") ?: JSONObject()
        val bmRemoved = maxMap(lt.optJSONObject("bm"), rt.optJSONObject("bm"))
        val usRemoved = maxMap(lt.optJSONObject("us"), rt.optJSONObject("us"))
        val rlRemoved = maxMap(lt.optJSONObject("rl"), rt.optJSONObject("rl"))
        val histCleared = maxOf(lt.optLong("hist"), rt.optLong("hist"))
        out.put(
            "tombstones",
            JSONObject()
                .put("bm", JSONObject(bmRemoved as Map<*, *>))
                .put("us", JSONObject(usRemoved as Map<*, *>))
                .put("rl", JSONObject(rlRemoved as Map<*, *>))
                .put("hist", histCleared)
        )

        // Favorites and reading list: this device's order first, then ones only the other device has
        out.put("bookmarks", mergeByUrl(local.optJSONArray("bookmarks"), remote.optJSONArray("bookmarks"), bmRemoved))
        out.put("reading", mergeByUrl(local.optJSONArray("reading"), remote.optJSONArray("reading"), rlRemoved))

        // History: union, newest first, after the last "clear history"
        val history = (objects(local.optJSONArray("history")) + objects(remote.optJSONArray("history")))
            .filter { it.optLong("d") > histCleared }
            .distinctBy { it.optString("u") + "|" + it.optLong("d") }
            .sortedByDescending { it.optLong("d") }
            .take(BrowserStore.MAX_HISTORY)
        out.put("history", JSONArray(history))

        // Extensions: union by id, this device's copy wins
        val scripts = LinkedHashMap<String, JSONObject>()
        for (o in objects(local.optJSONArray("scripts")) + objects(remote.optJSONArray("scripts"))) {
            val id = o.optString("id")
            if (id.isBlank()) continue
            if (id !in scripts && id !in usRemoved) scripts[id] = o
        }
        out.put("scripts", JSONArray(scripts.values.toList()))

        // Settings: last changed wins
        val ls = local.optJSONObject("settings")
        val rs = remote.optJSONObject("settings")
        val settings = when {
            ls == null -> rs
            rs == null -> ls
            rs.optLong("mt") > ls.optLong("mt") -> rs
            else -> ls
        }
        if (settings != null) out.put("settings", settings)
        return out.toString()
    }

    /** Union by "u"; the newer "a" (added) wins; entries deleted after they were added are dropped. */
    private fun mergeByUrl(local: JSONArray?, remote: JSONArray?, removed: Map<String, Long>): JSONArray {
        val items = LinkedHashMap<String, JSONObject>()
        for (o in objects(local) + objects(remote)) {
            val url = o.optString("u")
            if (url.isBlank()) continue
            val prev = items[url]
            if (prev == null || o.optLong("a") > prev.optLong("a")) items[url] = o
        }
        return JSONArray(items.values.filter { (removed[it.getString("u")] ?: -1L) < it.optLong("a") })
    }

    private fun objects(a: JSONArray?): List<JSONObject> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }

    private fun maxMap(a: JSONObject?, b: JSONObject?): Map<String, Long> {
        val m = HashMap<String, Long>()
        for (o in listOfNotNull(a, b)) for (k in o.keys()) m[k] = maxOf(m[k] ?: 0L, o.optLong(k))
        return m
    }
}
