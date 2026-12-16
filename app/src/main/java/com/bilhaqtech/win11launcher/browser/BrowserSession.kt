package com.bilhaqtech.win11launcher.browser

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.app.Activity
import android.content.ContextWrapper
import android.view.DragEvent
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** One browser tab. Its WebView is created when the tab is first shown. */
class BrowserTab(val id: Long, initialUrl: String) {
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf("")
    var favicon by mutableStateOf<Bitmap?>(null)
    var progress by mutableIntStateOf(100)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var desktopMode by mutableStateOf(false)
    var inspecting by mutableStateOf(false)
    var findMatches by mutableIntStateOf(0)
    var findActive by mutableIntStateOf(0)
    var zoom by mutableIntStateOf(100)
    var pinned by mutableStateOf(false)
    var groupId by mutableStateOf<Long?>(null)
    /** The page is playing sound (reported by the page's media elements). */
    var audible by mutableStateOf(false)
    var muted by mutableStateOf(false)
    internal var webView: WebView? = null

    /** The new-tab page is drawn natively, not as a web page. */
    val isNewTab: Boolean get() = url.isEmpty()
    val isLoading: Boolean get() = progress < 100
}

/** A named, coloured set of tabs kept next to each other in the strip. */
class TabGroup(val id: Long, name: String, color: GroupColor) {
    var name by mutableStateOf(name)
    var color by mutableStateOf(color)
    var collapsed by mutableStateOf(false)
}

/** What the user is asked about by a page (file upload, userscript install). */
sealed interface BrowserPrompt {
    class FileChooser(val intent: Intent, val callback: ValueCallback<Array<Uri>>) : BrowserPrompt
    class InstallScript(val script: UserScript) : BrowserPrompt
}

/**
 * All tabs of the built-in browser. Lives outside the window's composition so pages keep running
 * while the window is minimized; [closeAll] frees everything when the window is closed.
 */
class BrowserSession(context: Context, val profile: BrowserProfile = BrowserProfile(BrowserProfile.DEFAULT_ID, "")) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    val store = BrowserStore(app, profile)
    val profiles = BrowserProfiles(app)

    /** Set by the desktop: opens (or focuses) the window of another profile. */
    var onOpenProfile: (BrowserProfile) -> Unit = {}
    /** Set when a new profile's window opens, so it starts on the sign-in panel. */
    var showProfilePanel by mutableStateOf(false)
    val isIncognito: Boolean get() = profile.kind == ProfileKind.INCOGNITO

    val tabs = mutableStateListOf<BrowserTab>()
    var activeIndex by mutableIntStateOf(0)
    val bookmarks = mutableStateListOf<Bookmark>().apply { addAll(store.loadBookmarks()) }
    val history = mutableStateListOf<HistoryEntry>().apply { addAll(store.loadHistory()) }
    val scripts = mutableStateListOf<UserScript>().apply { addAll(store.loadScripts()) }
    val readingList = mutableStateListOf<ReadingItem>().apply { addAll(store.loadReadingList()) }
    val groups = mutableStateListOf<TabGroup>()
    private val closedTabs = ArrayDeque<String>()
    var settings by mutableStateOf(store.loadSettings())
        private set
    // ---- Google account and sync ----

    enum class SyncState { IDLE, SYNCING, ERROR, NEEDS_SIGN_IN }

    var account by mutableStateOf(store.loadAccount())
        private set
    var syncState by mutableStateOf(SyncState.IDLE)
        private set
    var syncError by mutableStateOf("")
        private set
    private val syncLater = Runnable { syncNow() }

    /** After the consent screen: remember who signed in, then sync. */
    fun onSignedIn(token: String) {
        syncState = SyncState.SYNCING
        thread(isDaemon = true) {
            val info = runCatching { GoogleAuth.userInfo(token) }
            main.post {
                info.onSuccess { a ->
                    account = a
                    loadPhoto(a.photoUrl)
                    store.saveAccount(a)
                    runSync(token)
                }.onFailure { failSync(it) }
            }
        }
    }

    var accountPhoto by mutableStateOf<Bitmap?>(null)
        private set

    private fun loadPhoto(url: String) {
        profiles.photo(profile)?.let { accountPhoto = it }
        if (url.isBlank() || android.os.Build.FINGERPRINT == "robolectric") return
        thread(isDaemon = true) {
            val bmp = runCatching { URL(url).openStream().use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull()
            if (bmp != null) {
                // Kept for the profile picker, which shows every profile's picture
                runCatching {
                    val f = profiles.photoFile(profile)
                    f.parentFile?.mkdirs()
                    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
                main.post { accountPhoto = bmp }
            }
        }
    }

    fun signOut() {
        val a = account ?: return
        GoogleAuth.revoke(app, a.email)
        account = null
        accountPhoto = null
        profiles.photoFile(profile).delete()
        store.saveAccount(null)
        syncState = SyncState.IDLE
    }

    /** Pulls the copy in Drive, merges it with this device and pushes the result back. */
    fun syncNow() {
        val a = account ?: return
        if (syncState == SyncState.SYNCING) return
        syncState = SyncState.SYNCING
        GoogleAuth.authorize(app, a.email) { outcome ->
            when (outcome) {
                is GoogleAuth.Outcome.Token -> runSync(outcome.accessToken)
                is GoogleAuth.Outcome.NeedsUser -> syncState = SyncState.NEEDS_SIGN_IN
                is GoogleAuth.Outcome.Failed -> failSync(IOException(outcome.message))
            }
        }
    }

    /** Syncs a little after a change, so a burst of edits becomes one upload. */
    private fun requestSync() {
        if (account == null) return
        main.removeCallbacks(syncLater)
        main.postDelayed(syncLater, 8_000)
    }

    private fun runSync(token: String) {
        syncState = SyncState.SYNCING
        val local = store.exportAll()
        thread(isDaemon = true) {
            val result = runCatching {
                val id = DriveAppData.findFile(token)
                val remote = id?.let { DriveAppData.download(token, it) }
                val merged = SyncMerge.merge(local, remote)
                if (merged != remote) DriveAppData.upload(token, id, merged)
                merged
            }
            main.post {
                result.onSuccess { merged ->
                    applyData(merged)
                    account = account?.copy(lastSync = System.currentTimeMillis())?.also { store.saveAccount(it) }
                    syncState = SyncState.IDLE
                    syncError = ""
                }.onFailure { failSync(it) }
            }
        }
    }

    private fun failSync(e: Throwable) {
        syncState = if (e is Http.Status && e.code == 401) SyncState.NEEDS_SIGN_IN else SyncState.ERROR
        syncError = e.message.orEmpty().take(160)
    }

    fun exportData(): String = store.exportAll()

    /** Replaces favorites, history, extensions, settings and profile with a backup. */
    fun importData(json: String): Boolean {
        if (!applyData(json)) return false
        requestSync()
        return true
    }

    private fun applyData(json: String): Boolean {
        if (!store.importAll(json)) return false
        bookmarks.clear(); bookmarks.addAll(store.loadBookmarks())
        history.clear(); history.addAll(store.loadHistory())
        scripts.clear(); scripts.addAll(store.loadScripts())
        readingList.clear(); readingList.addAll(store.loadReadingList())
        settings = store.loadSettings()
        return true
    }

    // ---- Zoom ----

    fun setZoom(tab: BrowserTab, percent: Int) {
        tab.zoom = percent.coerceIn(30, 300)
        tab.webView?.settings?.textZoom = tab.zoom
    }

    /** Hands [view] to the system print dialog (print or save as PDF). */
    fun print(tab: BrowserTab, activityContext: Context) {
        val wv = tab.webView ?: return
        val pm = activityContext.getSystemService(Context.PRINT_SERVICE) as? android.print.PrintManager ?: return
        val name = tab.title.ifBlank { displayHost(tab.url) }
        runCatching { pm.print(name, wv.createPrintDocumentAdapter(name), null) }
    }
    var prompt by mutableStateOf<BrowserPrompt?>(null)
    /** Full-screen video view from the page (onShowCustomView). */
    var fullscreenView by mutableStateOf<View?>(null)
        private set
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var nextId = 1L
    /** Set by the window: texts in the current language and the keyboard shortcut handler. */
    var strings: BrowserStrings = EnglishBrowserStrings
    var onShortcut: (KeyEvent) -> Boolean = { false }
    private var erudaSource: String? = null

    val activeTab: BrowserTab? get() = tabs.getOrNull(activeIndex)

    // ---- Site icons (favicons remembered per host, shown on the new tab page and in lists) ----

    private val iconDir = File(app.filesDir, "favicons")
    private val siteIcons = mutableStateMapOf<String, Bitmap?>()

    /** Last favicon seen for the site of [url], or null. */
    fun siteIcon(url: String): Bitmap? {
        val host = displayHost(url)
        if (host.isEmpty()) return null
        if (host !in siteIcons) {
            siteIcons[host] = runCatching {
                File(iconDir, "$host.png").takeIf { it.isFile }?.let { android.graphics.BitmapFactory.decodeFile(it.path) }
            }.getOrNull()
        }
        return siteIcons[host]
    }

    private val iconFetches = HashSet<String>()

    /** Downloads a site's /favicon.ico once, for shortcut tiles of sites not visited yet. */
    fun prefetchIcon(url: String) {
        val host = displayHost(url)
        if (host.isEmpty() || siteIcon(url) != null || !iconFetches.add(host)) return
        if (android.os.Build.FINGERPRINT == "robolectric") return // unit tests stay offline
        val origin = url.substringBefore("://", "https") + "://" + url.substringAfter("://").substringBefore('/')
        thread(isDaemon = true) {
            val bitmap = runCatching {
                val conn = URL("$origin/favicon.ico").openConnection() as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.instanceFollowRedirects = true
                try {
                    if (conn.responseCode == 200) conn.inputStream.use { android.graphics.BitmapFactory.decodeStream(it) } else null
                } finally { conn.disconnect() }
            }.getOrNull()
            if (bitmap != null && bitmap.width >= 8) main.post { rememberIcon(url, bitmap) }
        }
    }

    private fun rememberIcon(url: String, icon: Bitmap) {
        val host = displayHost(url)
        if (host.isEmpty() || siteIcons[host] === icon) return
        siteIcons[host] = icon
        Thread {
            runCatching {
                iconDir.mkdirs()
                val scaled = if (icon.width > 64) Bitmap.createScaledBitmap(icon, 64, 64 * icon.height / icon.width, true) else icon
                File(iconDir, "$host.png").outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }.start()
    }

    /** Most visited sites (by host), newest visit's URL and title; for the new tab page. */
    fun topSites(limit: Int = 8): List<Bookmark> =
        history.groupBy { displayHost(it.url) }
            .filterKeys { it.isNotEmpty() }
            .entries
            .sortedByDescending { it.value.size }
            .take(limit)
            .map { (host, visits) ->
                val latest = visits.first()
                Bookmark(latest.title.takeIf { it.isNotBlank() && it.length <= 24 } ?: host.substringBefore('.').replaceFirstChar { it.uppercase() }, "https://$host")
            }

    init {
        newTab()
        account?.let { a ->
            loadPhoto(a.photoUrl)
            main.post { syncNow() }
        }
    }

    // ---- Tabs ----

    fun newTab(url: String = "", select: Boolean = true, after: BrowserTab? = null): BrowserTab {
        val tab = BrowserTab(nextId++, url).also { it.desktopMode = settings.desktopMode }
        val at = when {
            after != null -> tabs.indexOf(after) + 1
            select -> tabs.size
            else -> activeIndex + 1
        }.coerceIn(0, tabs.size)
        val activeTab = activeTab
        tabs.add(at, tab)
        // A tab opened inside a group joins it, like in desktop browsers
        if (after != null && after.groupId != null) tab.groupId = after.groupId
        arrange(activeTab)
        if (select) select(tabs.indexOf(tab))
        return tab
    }

    fun select(index: Int) {
        if (index !in tabs.indices) return
        tabs.getOrNull(activeIndex)?.webView?.onPause()
        activeIndex = index
        val tab = tabs[index]
        groupOf(tab)?.collapsed = false
        tab.webView?.onResume()
    }

    fun select(tab: BrowserTab) = select(tabs.indexOf(tab))

    fun closeTab(tab: BrowserTab) {
        val index = tabs.indexOf(tab)
        if (index == -1) return
        val wasActive = index == activeIndex
        if (!tab.isNewTab && !tab.url.startsWith("about:")) {
            closedTabs.addLast(tab.url)
            while (closedTabs.size > MAX_CLOSED) closedTabs.removeFirst()
        }
        tab.webView?.destroy()
        tabs.removeAt(index)
        dropEmptyGroups()
        if (tabs.isEmpty()) {
            activeIndex = 0
            newTab()
            return
        }
        activeIndex = when {
            index < activeIndex -> activeIndex - 1
            wasActive -> index.coerceAtMost(tabs.lastIndex)
            else -> activeIndex
        }
        groupOf(tabs[activeIndex])?.collapsed = false
        tabs[activeIndex].webView?.onResume()
    }

    fun closeOtherTabs(keep: BrowserTab) = tabs.filter { it !== keep && !it.pinned }.forEach { closeTab(it) }

    fun closeTabsToRight(of: BrowserTab) {
        val i = tabs.indexOf(of)
        if (i >= 0) tabs.drop(i + 1).filter { !it.pinned }.forEach { closeTab(it) }
    }

    /** Ctrl+Shift+T: brings back the last closed tab. */
    fun reopenClosedTab(): Boolean {
        val url = closedTabs.removeLastOrNull() ?: return false
        newTab(url)
        return true
    }

    val canReopenClosedTab: Boolean get() = closedTabs.isNotEmpty()

    fun duplicate(tab: BrowserTab) {
        val copy = newTab(tab.url, select = true, after = tab)
        copy.zoom = tab.zoom
        copy.desktopMode = tab.desktopMode
    }

    fun nextTab(step: Int = 1) {
        if (tabs.isNotEmpty()) select(((activeIndex + step) % tabs.size + tabs.size) % tabs.size)
    }

    // ---- Pinning, groups and mute ----

    fun setPinned(tab: BrowserTab, pinned: Boolean) {
        val active = activeTab
        tab.pinned = pinned
        if (pinned) tab.groupId = null
        tabs.remove(tab)
        // Pinned tabs go to the end of the pinned run; unpinned ones right after it
        tabs.add(tabs.count { it.pinned }, tab)
        dropEmptyGroups()
        arrange(active)
    }

    fun groupOf(tab: BrowserTab): TabGroup? = tab.groupId?.let { id -> groups.firstOrNull { it.id == id } }

    fun tabsIn(group: TabGroup): List<BrowserTab> = tabs.filter { it.groupId == group.id }

    fun addToNewGroup(tab: BrowserTab): TabGroup {
        val used = groups.map { it.color }.toSet()
        val color = GroupColor.entries.firstOrNull { it !in used } ?: GroupColor.entries[groups.size % GroupColor.entries.size]
        val group = TabGroup(nextId++, "", color)
        groups.add(group)
        addToGroup(tab, group)
        return group
    }

    fun addToGroup(tab: BrowserTab, group: TabGroup) {
        val active = activeTab
        tab.pinned = false
        tab.groupId = group.id
        group.collapsed = false
        // Move next to the group's other tabs
        val last = tabs.indexOfLast { it.groupId == group.id && it !== tab }
        if (last >= 0) {
            tabs.remove(tab)
            tabs.add(tabs.indexOfLast { it.groupId == group.id } + 1, tab)
        }
        dropEmptyGroups()
        arrange(active)
    }

    fun removeFromGroup(tab: BrowserTab) {
        val group = groupOf(tab) ?: return
        val active = activeTab
        tab.groupId = null
        tabs.remove(tab)
        // Lands just right of the group it left
        tabs.add((tabs.indexOfLast { it.groupId == group.id } + 1).coerceAtLeast(tabs.count { it.pinned }), tab)
        dropEmptyGroups()
        arrange(active)
    }

    fun ungroup(group: TabGroup) {
        tabs.forEach { if (it.groupId == group.id) it.groupId = null }
        groups.remove(group)
    }

    fun closeGroup(group: TabGroup) = tabsIn(group).forEach { closeTab(it) }

    /** Collapsing hides the group's tabs behind its chip; the active tab moves out of it first. */
    fun toggleCollapsed(group: TabGroup) {
        if (!group.collapsed && activeTab?.groupId == group.id) {
            val outside = tabs.indexOfFirst { it.groupId != group.id }
            if (outside == -1) return
            select(tabs.indices.filter { tabs[it].groupId != group.id }.minBy { kotlin.math.abs(it - activeIndex) })
        }
        group.collapsed = !group.collapsed
    }

    fun toggleMute(tab: BrowserTab) {
        tab.muted = !tab.muted
        tab.webView?.evaluateJavascript(BrowserScripts.mute(tab.muted), null)
    }

    private fun dropEmptyGroups() {
        groups.removeAll { g -> tabs.none { it.groupId == g.id } }
    }

    /** Keeps pinned tabs first and each group's tabs side by side, then restores the selection. */
    private fun arrange(keepActive: BrowserTab?) {
        val pinned = tabs.filter { it.pinned }
        val rest = tabs.filter { !it.pinned }
        val ordered = ArrayList<BrowserTab>(tabs.size)
        ordered += pinned
        val placed = HashSet<Long>()
        for (t in rest) {
            val g = t.groupId
            if (g == null) ordered += t
            else if (placed.add(g)) ordered += rest.filter { it.groupId == g }
        }
        if (ordered != tabs.toList()) {
            tabs.clear()
            tabs.addAll(ordered)
        }
        keepActive?.let { k -> tabs.indexOf(k).takeIf { it >= 0 }?.let { activeIndex = it } }
    }

    // ---- Search suggestions ----

    /** Asks the search engine for completions of [query] (OpenSearch JSON); [onResult] runs on the main thread. */
    fun fetchSuggestions(query: String, onResult: (List<String>) -> Unit) {
        if (query.isBlank() || query.startsWith("@") || !settings.searchSuggestions) return
        if (android.os.Build.FINGERPRINT == "robolectric") return // unit tests stay offline
        val engine = settings.searchEngine
        thread(isDaemon = true) {
            val list = runCatching {
                val conn = URL(engine.suggestUrl + java.net.URLEncoder.encode(query, "UTF-8")).openConnection() as HttpURLConnection
                conn.connectTimeout = 3000
                conn.readTimeout = 3000
                try {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val arr = org.json.JSONArray(body).getJSONArray(1)
                    (0 until arr.length()).map { arr.getString(it) }.filter { !it.equals(query, true) }.take(5)
                } finally { conn.disconnect() }
            }.getOrDefault(emptyList())
            main.post { onResult(list) }
        }
    }

    // ---- Reading list ----

    fun isInReadingList(url: String) = readingList.any { it.url == url }

    fun addToReadingList(tab: BrowserTab) {
        if (tab.isNewTab || isInReadingList(tab.url)) return
        readingList.add(0, ReadingItem(tab.title.ifBlank { displayHost(tab.url) }, tab.url, System.currentTimeMillis()))
        store.saveReadingList(readingList)
        requestSync()
    }

    fun setRead(item: ReadingItem, read: Boolean) {
        val i = readingList.indexOfFirst { it.url == item.url }
        if (i < 0) return
        // Re-stamped so the change wins when merged with another device
        readingList[i] = item.copy(read = read, added = System.currentTimeMillis())
        store.saveReadingList(readingList)
        requestSync()
    }

    fun removeFromReadingList(item: ReadingItem) {
        readingList.removeAll { it.url == item.url }
        store.markReadingRemoved(item.url)
        store.saveReadingList(readingList)
        requestSync()
    }

    // ---- Dropped files and links ----

    /** Opens something dragged onto the browser: a file (content: URI), a link or plain text. */
    fun openDropped(uri: Uri?, text: CharSequence?) {
        when {
            uri != null -> newTab(uri.toString())
            !text.isNullOrBlank() -> newTab(addressToUrl(text.toString().trim().lineSequence().first(), settings.searchEngine))
        }
    }

    /** Window minimized / restored. */
    fun pause() = activeTab?.webView?.onPause()
    fun resume() = activeTab?.webView?.onResume()

    fun closeAll() {
        // Send what changed before the window goes away
        if (account != null) { main.removeCallbacks(syncLater); syncNow() }
        exitFullscreen()
        tabs.forEach { it.webView?.destroy() }
        tabs.clear()
        groups.clear()
        if (profile.ephemeral) {
            // Nothing from an Incognito or Guest window outlives it
            store.clear()
            history.clear(); bookmarks.clear(); readingList.clear(); closedTabs.clear()
            main.postDelayed({ BrowserProfiles.deleteWebProfile(profile) }, 500)
        }
        activeIndex = 0
        newTab()
    }

    // ---- Navigation ----

    fun navigate(tab: BrowserTab, input: String) {
        val url = addressToUrl(input, settings.searchEngine)
        if (url.isEmpty()) return
        tab.url = url
        tab.title = ""
        tab.webView?.loadUrl(url)
    }

    fun goHome(tab: BrowserTab) {
        tab.webView?.let { it.stopLoading(); it.loadUrl("about:blank") }
        tab.url = ""
        tab.title = ""
        tab.favicon = null
        tab.progress = 100
    }

    fun back(tab: BrowserTab) {
        val wv = tab.webView
        if (wv != null && wv.canGoBack()) wv.goBack() else if (!tab.isNewTab) goHome(tab)
    }

    fun forward(tab: BrowserTab) = tab.webView?.goForward()

    fun reloadOrStop(tab: BrowserTab) {
        val wv = tab.webView ?: return
        if (tab.isLoading) wv.stopLoading() else wv.reload()
    }

    // ---- Settings & extensions ----

    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        val old = settings
        settings = transform(old)
        store.saveSettings(settings)
        requestSync()
        if (BuiltInExtension.DARK_MODE in old.enabledExtensions != BuiltInExtension.DARK_MODE in settings.enabledExtensions) {
            val js = if (BuiltInExtension.DARK_MODE in settings.enabledExtensions) BrowserScripts.DARK_MODE else BrowserScripts.DARK_MODE_OFF
            tabs.forEach { it.webView?.evaluateJavascript(js, null) }
        }
    }

    fun toggleExtension(ext: BuiltInExtension) = updateSettings {
        it.copy(enabledExtensions = if (ext in it.enabledExtensions) it.enabledExtensions - ext else it.enabledExtensions + ext)
    }

    fun setDesktopMode(tab: BrowserTab, on: Boolean) {
        tab.desktopMode = on
        tab.webView?.let { applyUserAgent(it, on); if (!tab.isNewTab) it.reload() }
    }

    fun installScript(script: UserScript) {
        val existing = scripts.indexOfFirst { it.name == script.name && (it.sourceUrl == script.sourceUrl || script.sourceUrl == null) }
        if (existing >= 0) scripts[existing] = script.copy(id = scripts[existing].id) else scripts.add(script)
        store.saveScripts(scripts)
        activeTab?.webView?.reload()
        requestSync()
    }

    fun setScriptEnabled(script: UserScript, enabled: Boolean) {
        val i = scripts.indexOfFirst { it.id == script.id }
        if (i >= 0) { scripts[i] = scripts[i].copy(enabled = enabled); store.saveScripts(scripts) }
    }

    fun removeScript(script: UserScript) {
        scripts.removeAll { it.id == script.id }
        store.markScriptRemoved(script.id)
        store.saveScripts(scripts)
        requestSync()
    }

    /** Downloads a .user.js and asks to install it. [onError] runs on the main thread. */
    fun fetchScript(url: String, onError: () -> Unit) {
        thread(name = "userscript-fetch") {
            val source = runCatching {
                (URL(url).openConnection() as HttpURLConnection).run {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    inputStream.bufferedReader().use { it.readText() }
                }
            }.getOrNull()
            val script = source?.let { UserScript.parse(it, url) }
            main.post { if (script != null) prompt = BrowserPrompt.InstallScript(script) else onError() }
        }
    }

    // ---- Bookmarks & history ----

    fun isBookmarked(url: String) = bookmarks.any { it.url == url }

    fun toggleBookmark(tab: BrowserTab) {
        if (tab.isNewTab) return
        if (isBookmarked(tab.url)) {
            bookmarks.removeAll { it.url == tab.url }
            store.markBookmarkRemoved(tab.url)
        } else bookmarks.add(Bookmark(tab.title.ifBlank { displayHost(tab.url) }, tab.url, System.currentTimeMillis()))
        store.saveBookmarks(bookmarks)
        requestSync()
    }

    fun removeBookmark(bookmark: Bookmark) {
        bookmarks.remove(bookmark)
        store.markBookmarkRemoved(bookmark.url)
        store.saveBookmarks(bookmarks)
        requestSync()
    }

    fun clearHistory() {
        history.clear()
        store.markHistoryCleared()
        store.saveHistory(history)
        requestSync()
    }

    private fun recordHistory(tab: BrowserTab) {
        if (profile.ephemeral) return
        val url = tab.url
        if (url.isEmpty() || url.startsWith("about:") || url.startsWith("data:")) return
        val title = tab.title.ifBlank { displayHost(url) }
        if (history.firstOrNull()?.url == url) history[0] = HistoryEntry(title, url, System.currentTimeMillis())
        else history.add(0, HistoryEntry(title, url, System.currentTimeMillis()))
        while (history.size > BrowserStore.MAX_HISTORY) history.removeAt(history.lastIndex)
        store.saveHistory(history)
    }

    // ---- Developer tools ----

    /** Opens / closes the Eruda console, elements, network and sources panels in the page. */
    fun toggleInspect(tab: BrowserTab) {
        val wv = tab.webView ?: return
        if (tab.inspecting) {
            wv.evaluateJavascript("if(window.eruda){eruda.hide()}", null)
            tab.inspecting = false
            return
        }
        val source = erudaSource ?: runCatching {
            app.assets.open("browser/eruda.js").bufferedReader().use { it.readText() }
        }.getOrNull()?.also { erudaSource = it } ?: return
        wv.evaluateJavascript("if(!window.eruda){$source\n;eruda.init({defaults:{theme:'Dark'}})}eruda.show()", null)
        tab.inspecting = true
    }

    fun viewSource(tab: BrowserTab, onResult: (String) -> Unit) {
        val wv = tab.webView ?: return
        wv.evaluateJavascript("document.documentElement.outerHTML") { json ->
            val html = runCatching { org.json.JSONArray("[$json]").getString(0) }.getOrDefault(json ?: "")
            onResult(html)
        }
    }

    fun find(tab: BrowserTab, query: String) {
        val wv = tab.webView ?: return
        if (query.isEmpty()) { wv.clearMatches(); tab.findMatches = 0; tab.findActive = 0 } else wv.findAllAsync(query)
    }

    fun findNext(tab: BrowserTab, forward: Boolean) = tab.webView?.findNext(forward)

    fun clearFind(tab: BrowserTab) {
        tab.webView?.clearMatches()
        tab.findMatches = 0
        tab.findActive = 0
    }

    // ---- Full-screen video ----

    fun exitFullscreen() {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView = null
    }

    // ---- WebView ----

    private fun applyUserAgent(wv: WebView, desktop: Boolean) {
        val base = android.webkit.WebSettings.getDefaultUserAgent(app)
        wv.settings.userAgentString = if (desktop) BrowserScripts.desktopUserAgent(base) else base
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = desktop
    }

    /** Returns the tab's WebView, creating it (and loading its URL) the first time. */
    @SuppressLint("SetJavaScriptEnabled")
    fun webViewFor(tab: BrowserTab, context: Context): WebView {
        tab.webView?.let { return it }
        val wv = WebView(context)
        BrowserProfiles.attach(wv, profile)
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = false
        }
        applyUserAgent(wv, tab.desktopMode)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
        WebView.setWebContentsDebuggingEnabled(true)
        wv.setBackgroundColor(android.graphics.Color.WHITE)
        wv.setOnKeyListener { _, _, event -> event.action == KeyEvent.ACTION_DOWN && onShortcut(event) }
        wv.setFindListener { active, count, _ ->
            tab.findActive = if (count == 0) 0 else active + 1
            tab.findMatches = count
        }
        wv.setDownloadListener { url, userAgent, disposition, mimeType, _ -> download(url, userAgent, disposition, mimeType) }
        // Ctrl + mouse wheel / touchpad scroll zooms the page
        wv.setOnGenericMotionListener { _, e ->
            if (e.action == MotionEvent.ACTION_SCROLL && e.metaState and KeyEvent.META_CTRL_ON != 0) {
                val v = e.getAxisValue(MotionEvent.AXIS_VSCROLL)
                if (v != 0f) setZoom(tab, tab.zoom + if (v > 0) 10 else -10)
                true
            } else false
        }
        // Files dragged in from other apps open in a new tab; text drops into fields stay with the page
        wv.setOnDragListener { v, e ->
            when (e.action) {
                DragEvent.ACTION_DRAG_STARTED -> e.clipDescription?.let { d ->
                    (0 until d.mimeTypeCount).any { !d.getMimeType(it).startsWith("text/") }
                } ?: false
                DragEvent.ACTION_DROP -> {
                    val uri = e.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                    if (uri == null) false else {
                        (v.context.findActivity())?.requestDragAndDropPermissions(e)
                        openDropped(uri, null)
                        true
                    }
                }
                else -> true
            }
        }
        wv.addJavascriptInterface(TabBridge(tab), "W11Tab")
        wv.webViewClient = Client(tab)
        wv.webChromeClient = Chrome(tab)
        tab.webView = wv
        if (!tab.isNewTab) wv.loadUrl(tab.url)
        return wv
    }

    private fun download(url: String, userAgent: String, disposition: String?, mimeType: String?) {
        if (url.startsWith("blob:") || url.startsWith("data:")) {
            Toast.makeText(app, strings.downloadUnsupported, Toast.LENGTH_SHORT).show()
            return
        }
        val name = URLUtil.guessFileName(url, disposition, mimeType)
        runCatching {
            val request = DownloadManager.Request(Uri.parse(url))
                .setMimeType(mimeType)
                .addRequestHeader("User-Agent", userAgent)
                .apply { CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) } }
                .setTitle(name)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
            app.getSystemService(DownloadManager::class.java).enqueue(request)
            Toast.makeText(app, strings.downloading(name), Toast.LENGTH_SHORT).show()
        }
    }

    /** Lets a page report whether it is playing sound (for the speaker icon in its tab). */
    private inner class TabBridge(private val tab: BrowserTab) {
        @JavascriptInterface
        fun audio(playing: Boolean) { main.post { tab.audible = playing } }
    }

    private fun injectExtensions(wv: WebView, url: String, documentStart: Boolean) {
        if (!url.startsWith("http") && !url.startsWith("content:") && !url.startsWith("file:")) return
        wv.evaluateJavascript(BrowserScripts.AUDIO_WATCH, null)
        if (tabFor(wv)?.muted == true) wv.evaluateJavascript(BrowserScripts.mute(true), null)
        if (!url.startsWith("http")) return
        val ext = settings.enabledExtensions
        if (!documentStart) {
            if (BuiltInExtension.DARK_MODE in ext) wv.evaluateJavascript(BrowserScripts.DARK_MODE, null)
            if (BuiltInExtension.ALLOW_COPY in ext) wv.evaluateJavascript(BrowserScripts.ALLOW_COPY, null)
            if (BuiltInExtension.VIDEO_SPEED in ext) wv.evaluateJavascript(BrowserScripts.VIDEO_SPEED, null)
        }
        scripts.filter { it.enabled && it.appliesTo(url) && (it.runAt == RunAt.DOCUMENT_START) == documentStart }
            .forEach { wv.evaluateJavascript(BrowserScripts.wrapUserScript(it), null) }
    }

    private fun tabFor(wv: WebView) = tabs.firstOrNull { it.webView === wv }

    private fun updateNav(tab: BrowserTab, wv: WebView) {
        tab.canGoBack = wv.canGoBack()
        tab.canGoForward = wv.canGoForward()
    }

    private inner class Client(private val tab: BrowserTab) : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            val scheme = uri.scheme?.lowercase()
            if (scheme == "http" || scheme == "https") {
                if (uri.path?.endsWith(".user.js") == true && request.isForMainFrame) {
                    fetchScript(uri.toString()) {}
                    return true
                }
                return false
            }
            if (scheme == "about" || scheme == "data" || scheme == "javascript" || scheme == "blob" || scheme == "content") return false
            // intent:, mailto:, tel:, market: … hand over to the matching app
            runCatching {
                val intent = if (scheme == "intent") Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME) else Intent(Intent.ACTION_VIEW, uri)
                intent.addCategory(Intent.CATEGORY_BROWSABLE).component = null
                intent.selector = null
                app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure {
                // intent: links can name a web fallback
                if (scheme == "intent") runCatching {
                    Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url")
                }.getOrNull()?.let { view.loadUrl(it) }
            }
            return true
        }

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            if (BuiltInExtension.AD_BLOCKER in settings.enabledExtensions && !request.isForMainFrame &&
                BrowserScripts.isAdHost(request.url.host)
            ) return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            return null
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            if (url == "about:blank" && tab.isNewTab) return
            tab.url = url
            tab.favicon = favicon
            tab.inspecting = false
            tab.audible = false
            updateNav(tab, view)
            injectExtensions(view, url, documentStart = true)
        }

        override fun onPageFinished(view: WebView, url: String) {
            if (url == "about:blank" && tab.isNewTab) return
            tab.url = url
            view.title?.takeIf { it.isNotBlank() && it != url }?.let { tab.title = it }
            updateNav(tab, view)
            injectExtensions(view, url, documentStart = false)
            recordHistory(tab)
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            if (url != "about:blank") tab.url = url
            updateNav(tab, view)
        }
    }

    private inner class Chrome(private val tab: BrowserTab) : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) { tab.progress = newProgress }
        override fun onReceivedTitle(view: WebView, title: String?) {
            if (!title.isNullOrBlank() && !tab.isNewTab) tab.title = title
        }
        override fun onReceivedIcon(view: WebView, icon: Bitmap?) {
            tab.favicon = icon
            if (icon != null) rememberIcon(tab.url, icon)
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            fullscreenCallback?.onCustomViewHidden()
            fullscreenView = view
            fullscreenCallback = callback
        }

        override fun onHideCustomView() {
            fullscreenView = null
            fullscreenCallback = null
        }

        override fun onShowFileChooser(
            webView: WebView,
            filePathCallback: ValueCallback<Array<Uri>>,
            fileChooserParams: FileChooserParams
        ): Boolean {
            prompt = BrowserPrompt.FileChooser(fileChooserParams.createIntent(), filePathCallback)
            return true
        }

        /** target=_blank / window.open: open as a new tab. */
        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
            if (!isUserGesture) return false
            val newTab = newTab(select = true, after = tab)
            val wv = webViewFor(newTab, view.context)
            newTab.url = "about:blank#loading"
            (resultMsg.obj as WebView.WebViewTransport).webView = wv
            resultMsg.sendToTarget()
            return true
        }
    }

    private companion object {
        const val MAX_CLOSED = 25
    }
}

internal fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
