package com.bilhaqtech.win11launcher.browser

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.Windows11SimulatorApp
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w1333dp-h800dp-land-hdpi", sdk = [36])
class BrowserTest {

  @get:Rule val compose = createComposeRule()

  private fun openBrowser() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("taskbar_browser").performClick()
    compose.waitForIdle()
  }

  @Test
  fun new_tab_page_and_navigation() {
    openBrowser()
    compose.onNodeWithTag("ntp_search").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_new_tab.png")

    compose.onNodeWithTag("ntp_search").performTextInput("example.com")
    compose.onNodeWithTag("ntp_search").performImeAction()
    compose.waitForIdle()
    compose.onNodeWithTag("browser_page").assertExists()
    compose.onAllNodesWithTag("ntp_search").assertCountEquals(0)
  }

  @Test
  fun tabs_open_and_close() {
    openBrowser()
    compose.onNodeWithTag("browser_new_tab").performClick()
    compose.onNodeWithTag("browser_new_tab").performClick()
    compose.onAllNodesWithTag("browser_tab").assertCountEquals(3)
    compose.onAllNodesWithTag("browser_tab_close")[0].performClick()
    compose.onAllNodesWithTag("browser_tab").assertCountEquals(2)
  }

  @Test
  fun tab_menu_pins_and_groups() {
    openBrowser()
    compose.onNodeWithTag("ntp_search").performTextInput("example.com")
    compose.onNodeWithTag("ntp_search").performImeAction()
    compose.onNodeWithTag("browser_new_tab").performClick()
    compose.onNodeWithTag("browser_new_tab").performClick()
    compose.waitForIdle()

    compose.onAllNodesWithTag("browser_tab")[0].performTouchInput { longClick() }
    compose.onNodeWithText("Pin tab").performClick()
    compose.onAllNodesWithTag("browser_tab_pinned").assertCountEquals(1)
    compose.onAllNodesWithTag("browser_tab").assertCountEquals(2)

    compose.onAllNodesWithTag("browser_tab")[0].performTouchInput { longClick() }
    compose.onNodeWithText("Add tab to new group").performClick()
    compose.onAllNodesWithTag("browser_group").assertCountEquals(1)
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_tab_groups.png")

    // Collapsing hides the group's tab behind its chip
    compose.onNodeWithTag("browser_group").performClick()
    compose.waitForIdle()
    compose.onAllNodesWithTag("browser_tab").assertCountEquals(1)
  }

  @Test
  fun tab_session_order_reading_list_and_reopen() {
    val session = BrowserSession(ApplicationProvider.getApplicationContext())
    val a = session.activeTab!!
    val b = session.newTab("https://b.example/")
    val c = session.newTab("https://c.example/")
    val d = session.newTab("https://d.example/")

    // Pinned tabs move to the front
    session.setPinned(d, true)
    assertEquals(listOf(d, a, b, c), session.tabs.toList())
    assertEquals(d, session.activeTab)

    // A group keeps its tabs together, and new tabs opened from a grouped tab join it
    val g = session.addToNewGroup(a)
    session.addToGroup(c, g)
    assertEquals(listOf(d, a, c, b), session.tabs.toList())
    val e = session.newTab("https://e.example/", after = a)
    assertEquals(g.id, e.groupId)
    assertEquals(listOf(d, a, e, c, b), session.tabs.toList())

    // Collapsing moves the selection out of the group; closing the last tab drops the group
    session.select(a)
    session.toggleCollapsed(g)
    assertTrue(g.collapsed)
    assertTrue(session.activeTab!!.groupId != g.id)
    session.closeGroup(g)
    assertTrue(session.groups.isEmpty())
    assertEquals(listOf(d, b), session.tabs.toList())

    // Ctrl+Shift+T brings back the last closed page
    assertTrue(session.reopenClosedTab())
    assertEquals("https://c.example/", session.activeTab!!.url)

    // Reading list survives a restart and its removals are remembered for sync
    session.addToReadingList(b)
    session.setRead(session.readingList.first(), true)
    val again = BrowserSession(ApplicationProvider.getApplicationContext())
    assertEquals(1, again.readingList.size)
    assertTrue(again.readingList.first().read)
    again.removeFromReadingList(again.readingList.first())
    val merged = org.json.JSONObject(SyncMerge.merge(again.exportData(), session.exportData()))
    assertEquals(0, merged.getJSONArray("reading").length())
  }

  @Test
  fun omnibox_answers_and_scopes() {
    assertEquals(14.0, Calculator.evaluate("2+3*4")!!, 1e-9)
    assertEquals(20.0, Calculator.evaluate("(2+3)*4")!!, 1e-9)
    assertEquals(1024.0, Calculator.evaluate("2^10")!!, 1e-9)
    assertEquals(0.5, Calculator.evaluate("50%")!!, 1e-9)
    assertEquals(3.0, Calculator.evaluate("sqrt(9)")!!, 1e-9)
    assertEquals(null, Calculator.evaluate("2+"))
    assertEquals(null, Calculator.evaluate("hello"))
    assertEquals("= 14" to "2+3*4", Omnibox.answer("2+3*4"))
    assertEquals(null, Omnibox.answer("42"))
    assertEquals(null, Omnibox.answer("example.com"))

    assertEquals("6.2137 mi" to "10 km", UnitConverter.convert("10 km to mi"))
    assertEquals("37.7778 °C" to "100 °F", UnitConverter.convert("100 f in c"))
    assertEquals("2,048 MB" to "2 GB", UnitConverter.convert("2 gb ke mb"))
    assertEquals(null, UnitConverter.convert("10 km to kg"))

    assertEquals(OmniboxScope.HISTORY to "news", OmniboxScope.parse("@history news"))
    assertEquals(OmniboxScope.FAVORITES to "", OmniboxScope.parse("@bookmarks "))
    assertEquals(null, OmniboxScope.parse("@history"))
    assertEquals(listOf(OmniboxScope.HISTORY), OmniboxScope.matching("@hi"))

    val history = listOf(HistoryEntry("Kotlin news", "https://kotlinlang.org/news", 2), HistoryEntry("Other", "https://other.example", 1))
    val all = Omnibox.suggest("kot", emptyList(), emptyList(), emptyList(), history, SearchEngine.GOOGLE, EnglishBrowserStrings)
    assertEquals(Suggestion.Kind.SEARCH, all.first().kind)
    assertTrue(all.any { it.kind == Suggestion.Kind.HISTORY && it.url == "https://kotlinlang.org/news" })
    val scoped = Omnibox.suggest("@history ", emptyList(), emptyList(), emptyList(), history, SearchEngine.GOOGLE, EnglishBrowserStrings)
    assertEquals(2, scoped.size)
    val ai = Omnibox.suggest("@claude hi there", emptyList(), emptyList(), emptyList(), history, SearchEngine.GOOGLE, EnglishBrowserStrings)
    assertEquals("https://claude.ai/new?q=hi+there", ai.single().url)
  }

  @Test
  fun address_bar_shows_suggestions() {
    openBrowser()
    compose.onNodeWithTag("browser_address").performClick()
    compose.onNodeWithTag("browser_address").performTextInput("12*(3+4)")
    compose.waitForIdle()
    compose.onNodeWithTag("omnibox_suggestions").assertIsDisplayed()
    compose.onNodeWithText("= 84").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_omnibox.png")
  }

  @Test
  fun profile_picker_and_incognito_window() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    // Someone is signed in on the first profile, and there is a second, local one
    BrowserStore(ctx).saveAccount(GoogleAccount("ana@example.com", "Ana Putri", ""))
    val profiles = BrowserProfiles(ctx)
    val work = profiles.add("Work")
    assertTrue(profiles.shouldShowPicker())

    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("taskbar_browser").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("profile_picker", useUnmergedTree = true).assertIsDisplayed()
    compose.onNodeWithText("Who's using Portal?", useUnmergedTree = true).assertIsDisplayed()
    compose.onNodeWithText("ana@example.com", useUnmergedTree = true).assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_profile_picker.png")

    compose.onNodeWithText("Work", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("ntp_search").assertIsDisplayed()
    assertEquals(work.id, profiles.lastUsedId)

    // A private window opens next to it, with its own taskbar button
    compose.onNodeWithTag("browser_menu").performClick()
    compose.onNodeWithText("New Incognito window").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_incognito.png")
    compose.onNodeWithTag("private_notice", useUnmergedTree = true).assertIsDisplayed()
    compose.onNodeWithTag("taskbar_window_BROWSER:incognito").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_incognito.png")
  }

  @Test
  fun profiles_keep_data_apart_and_private_ones_forget() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val profiles = BrowserProfiles(ctx)
    assertFalse(profiles.shouldShowPicker())
    val second = profiles.add("")
    assertEquals("Person 2", profiles.displayName(second, EnglishBrowserStrings.person))

    BrowserStore(ctx, second).saveBookmarks(listOf(Bookmark("A", "https://a.example/", 1)))
    assertTrue(BrowserStore(ctx).loadBookmarks().isEmpty())
    assertEquals(1, BrowserStore(ctx, second).loadBookmarks().size)

    BrowserStore(ctx, BrowserProfile.Incognito).saveBookmarks(listOf(Bookmark("B", "https://b.example/", 1)))
    assertTrue(BrowserStore(ctx, BrowserProfile.Incognito).loadBookmarks().isEmpty())

    profiles.remove(second)
    assertEquals(1, profiles.list().size)
    assertTrue(BrowserStore(ctx, second).loadBookmarks().isEmpty())
  }

  @Test
  fun translate_addresses_round_trip() {
    assertEquals("en", PageTranslate.primaryLanguage("\"en-US\""))
    assertEquals("", PageTranslate.primaryLanguage("\"\""))
    assertTrue(PageTranslate.shouldOffer("https://example.com/", "en", "id"))
    assertFalse(PageTranslate.shouldOffer("https://example.com/", "id", "id"))
    assertFalse(PageTranslate.shouldOffer("https://example.com/", "", "id"))

    val url = "https://my-site.example.com/a/b?q=1"
    assertTrue(PageTranslate.translateUrl(url, "id").startsWith("https://translate.google.com/translate?sl=auto&tl=id"))
    val proxied = "https://my--site-example-com.translate.goog/a/b?q=1&_x_tr_sl=auto&_x_tr_tl=id&_x_tr_hl=id"
    assertTrue(PageTranslate.isTranslated(proxied))
    assertFalse(PageTranslate.canTranslate(proxied))
    assertEquals(url, PageTranslate.originalUrl(proxied))
    assertEquals(null, PageTranslate.originalUrl(url))
  }

  @Test
  fun memory_saver_sleeps_idle_background_tabs() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val session = BrowserSession(context)
    val a = session.activeTab!!
    session.navigate(a, "https://a.example/")
    session.webViewFor(a, context)
    val b = session.newTab("https://b.example/")
    session.webViewFor(b, context)
    assertEquals(b, session.activeTab)

    // The tab in front, and background tabs that were used recently, keep running
    assertEquals(0, session.sleepIdleTabs())
    val later = System.currentTimeMillis() + 11 * 60_000L
    assertEquals(1, session.sleepIdleTabs(later))
    assertTrue(a.sleeping)
    assertEquals(null, a.webView)
    assertFalse(b.sleeping)

    // Opening the tab again wakes it
    session.select(a)
    session.webViewFor(a, context)
    assertFalse(a.sleeping)

    // Off means never
    session.updateSettings { it.copy(memorySaverMinutes = 0) }
    assertEquals(0, session.sleepIdleTabs(later + 60 * 60_000L))
    assertEquals("1.5 MB", formatBytes(1_572_864))
    assertEquals("–", formatBytes(-1))
  }

  @Test
  fun cast_and_task_manager_dialogs() {
    openBrowser()
    compose.onNodeWithTag("ntp_search").performTextInput("example.com")
    compose.onNodeWithTag("ntp_search").performImeAction()
    compose.waitForIdle()

    compose.onNodeWithTag("browser_menu").performClick()
    compose.onNodeWithText("Cast…").performClick()
    compose.onNodeWithTag("cast_dialog").assertExists()
    compose.onNodeWithTag("cast_screen").assertExists()
    compose.onNodeWithTag("cast_media").assertExists()
    compose.onNodeWithTag("cast_dialog").captureRoboImage(filePath = "build/screenshots/browser_cast.png")
  }

  @Test
  fun task_manager_lists_tabs_and_sets_memory_saver() {
    openBrowser()
    compose.onNodeWithTag("ntp_search").performTextInput("example.com")
    compose.onNodeWithTag("ntp_search").performImeAction()
    compose.waitForIdle()

    compose.onNodeWithTag("browser_menu").performClick()
    compose.onNodeWithText("Task Manager").performClick()
    compose.onNodeWithTag("task_manager").assertExists()
    compose.onNodeWithTag("task_row_app").assertExists()
    compose.onAllNodesWithTag("task_row").assertCountEquals(1)
    compose.onNodeWithTag("memory_saver_30").performClick()
    compose.waitForIdle()
    val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("win11_browser", Context.MODE_PRIVATE)
    assertTrue(prefs.getString("settings", "")!!.contains("\"ms\":30"))
    compose.onNodeWithTag("task_manager").captureRoboImage(filePath = "build/screenshots/browser_task_manager.png")
  }

  @Test
  fun menu_lists_developer_tools() {
    openBrowser()
    compose.onNodeWithTag("browser_menu").performClick()
    compose.onNodeWithText("Inspect").assertExists()
    compose.onNodeWithText("View page source").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_menu.png")
  }

  @Test
  fun extensions_panel() {
    openBrowser()
    compose.onNodeWithTag("browser_extensions").performClick()
    compose.onNodeWithTag("browser_panel", useUnmergedTree = true).assertExists()
    compose.onNodeWithText("Ad blocker").assertIsDisplayed()
    compose.onNodeWithTag("ext_ad_blocker").assertExists()
    compose.onNodeWithTag("ext_dark_mode").performClick()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_extensions.png")
    val saved = BrowserStore(ApplicationProvider.getApplicationContext()).loadSettings()
    assertTrue(BuiltInExtension.DARK_MODE in saved.enabledExtensions)
  }

  @Test
  fun account_panel_and_backup() {
    openBrowser()
    compose.onNodeWithTag("browser_profile").performClick()
    compose.onNodeWithTag("google_sign_in").assertExists()
    compose.onNodeWithText("Sign in with Google").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_profile.png")

    // A backup restores; foreign JSON is refused
    val store = BrowserStore(ApplicationProvider.getApplicationContext())
    store.saveBookmarks(listOf(Bookmark("Wiki", "https://www.wikipedia.org", 5L)))
    val backup = store.exportAll()
    store.saveBookmarks(emptyList())
    assertFalse(store.importAll("{\"hello\": 1}"))
    assertTrue(store.importAll(backup))
    assertEquals("Wiki", store.loadBookmarks().single().title)
  }

  @Test
  fun browser_does_not_announce_itself_as_an_embedded_webview() {
    val webView = "Mozilla/5.0 (Linux; Android 13; TECNO T1101 Build/TP1A.220624.014; wv) AppleWebKit/537.36 " +
      "(KHTML, like Gecko) Version/4.0 Chrome/131.0.6778.135 Safari/537.36"
    assertEquals(
      "Mozilla/5.0 (Linux; Android 13; TECNO T1101 Build/TP1A.220624.014) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/131.0.6778.135 Safari/537.36",
      BrowserScripts.browserUserAgent(webView)
    )
  }

  @Test
  fun google_account_list_is_read_like_chromium() {
    val body = ")]}'\n[\"gaia.l.a.r\",[" +
      "[\"gaia.l.a\",1,\"Ihsan B\",\"ihsan@example.com\",\"https://lh3.googleusercontent.com/a/photo\",1,1,0,null,0,\"111\",null,null,1]," +
      "[\"gaia.l.a\",1,\"Old\",\"old@example.com\",null,1,1,0,null,1,\"222\",null,null,1]" +
      "]]"
    val accounts = GoogleWebAccounts.parse(body)
    // The signed-out second account is not offered
    assertEquals(1, accounts.size)
    val a = accounts.single()
    assertEquals("ihsan@example.com", a.email)
    assertEquals("Ihsan B", a.name)
    assertEquals("https://lh3.googleusercontent.com/a/photo", a.photoUrl)
    assertTrue(a.web)
    assertTrue(GoogleWebAccounts.parse("<html>sign in</html>").isEmpty())
    assertTrue(GoogleWebAccounts.isGoogle("https://myaccount.google.com/?pli=1"))
    assertFalse(GoogleWebAccounts.isGoogle("https://google.com.evil.example/"))
  }

  @Test
  fun signing_in_on_googles_page_sets_the_profile_account() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val session = BrowserSession(context)
    session.startWebSignIn()
    assertTrue(session.webSignInPending)
    assertEquals(GoogleWebAccounts.SIGN_IN_URL, session.activeTab?.url)

    session.onWebSignedIn(GoogleAccount("ihsan@example.com", "Ihsan B", "", web = true))
    assertFalse(session.webSignInPending)
    assertEquals("ihsan@example.com", session.account?.email)
    assertTrue(session.showProfilePanel)
    // Kept across restarts, and still known as a web sign-in
    val stored = BrowserStore(context).loadAccount()!!
    assertTrue(stored.web)

    session.signOut()
    assertEquals(null, session.account)
    session.closeAll()
  }

  @Test
  fun sync_merge_keeps_both_sides_and_respects_deletions() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val store = BrowserStore(ctx)
    // Device A
    store.saveBookmarks(listOf(Bookmark("A", "https://a.com", 100L), Bookmark("Gone", "https://gone.com", 100L)))
    store.saveHistory(listOf(HistoryEntry("old", "https://old.com", 50L), HistoryEntry("new", "https://new.com", 300L)))
    store.saveSettings(BrowserSettings(SearchEngine.BING))
    val deviceA = store.exportAll()

    // Device B removed "Gone", added "B", cleared history at t=200, changed settings later
    store.saveBookmarks(listOf(Bookmark("B", "https://b.com", 150L)))
    store.markBookmarkRemoved("https://gone.com")
    store.saveHistory(listOf(HistoryEntry("b-visit", "https://b.com", 250L)))
    store.markHistoryCleared()
    Thread.sleep(5)
    store.saveSettings(BrowserSettings(SearchEngine.DUCKDUCKGO))
    val deviceB = store.exportAll()

    val merged = SyncMerge.merge(deviceA, deviceB)
    assertTrue(store.importAll(merged))
    assertEquals(listOf("https://a.com", "https://b.com"), store.loadBookmarks().map { it.url })
    assertEquals(SearchEngine.DUCKDUCKGO, store.loadSettings().searchEngine)
    // History cleared on B (now) drops everything recorded before it
    assertTrue(store.loadHistory().isEmpty())

    // Re-adding a deleted favorite later beats the old deletion
    val readded = org.json.JSONObject(merged).apply {
      getJSONArray("bookmarks").put(org.json.JSONObject().put("t", "Gone").put("u", "https://gone.com").put("a", System.currentTimeMillis() + 1000))
    }.toString()
    val again = org.json.JSONObject(SyncMerge.merge(readded, merged)).getJSONArray("bookmarks")
    assertTrue((0 until again.length()).any { again.getJSONObject(it).getString("u") == "https://gone.com" })
    // Nothing in Drive yet: local data is uploaded as is
    assertEquals(deviceA, SyncMerge.merge(deviceA, null))
  }

  @Test
  fun store_round_trip() {
    val store = BrowserStore(ApplicationProvider.getApplicationContext<Context>())
    store.saveBookmarks(listOf(Bookmark("Wiki", "https://www.wikipedia.org")))
    store.saveHistory(listOf(HistoryEntry("A", "https://a.com", 1L)))
    val script = UserScript.parse("// ==UserScript==\n// @name Demo\n// @match https://*.example.com/*\n// ==/UserScript==\nconsole.log(1)", "https://x/demo.user.js", "id1")!!
    store.saveScripts(listOf(script.copy(enabled = false)))
    store.saveSettings(BrowserSettings(SearchEngine.DUCKDUCKGO, desktopMode = true, enabledExtensions = emptySet()))

    assertEquals("Wiki", store.loadBookmarks().single().title)
    assertEquals("https://a.com", store.loadHistory().single().url)
    val loaded = store.loadScripts().single()
    assertEquals("Demo", loaded.name)
    assertFalse(loaded.enabled)
    val settings = store.loadSettings()
    assertEquals(SearchEngine.DUCKDUCKGO, settings.searchEngine)
    assertTrue(settings.desktopMode)
    assertTrue(settings.enabledExtensions.isEmpty())
  }

  @Test
  fun ad_hosts_and_userscript_wrapping() {
    assertTrue(BrowserScripts.isAdHost("securepubads.g.doubleclick.net"))
    assertTrue(BrowserScripts.isAdHost("cdn.taboola.com"))
    assertFalse(BrowserScripts.isAdHost("www.youtube.com"))
    assertFalse(BrowserScripts.isAdHost("notdoubleclick.net"))
    val script = UserScript.parse("// ==UserScript==\n// @name Demo\n// ==/UserScript==\nalert(GM_getValue('x', 1))", null, "my-id")!!
    val js = BrowserScripts.wrapUserScript(script)
    assertTrue(js.contains("window.__w11us_my_id"))
    assertTrue(js.contains("alert(GM_getValue('x', 1))"))
    assertTrue(BrowserScripts.desktopUserAgent("Mozilla/5.0 (Linux; Android 13) Chrome/120.0.1 Mobile Safari/537.36").contains("Windows NT 10.0"))
  }
}
