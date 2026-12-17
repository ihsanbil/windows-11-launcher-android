package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class StoreTest {
  @get:Rule val compose = createComposeRule()
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val arm64 = listOf("arm64-v8a", "armeabi-v7a", "armeabi")

  @Test fun ram_label_falls_back_to_meminfo() {
    val meminfo = "MemTotal:        7812345 kB\nMemFree:          123456 kB\nMemAvailable:    3456789 kB\n"
    assertEquals(7812345L, meminfoKb(meminfo, "MemTotal"))
    assertEquals(3456789L, meminfoKb(meminfo, "MemAvailable"))
    assertEquals(0L, meminfoKb(meminfo, "SwapTotal"))
    assertEquals("8 GB (7.45 GB usable)", installedRamLabel(7812345L * 1024, "usable"))
    assertEquals("-", installedRamLabel(0, "usable"))
  }

  @Test fun picks_the_apk_for_this_cpu() {
    val names = listOf("app-x86_64-release.apk", "app-armeabi-v7a-release.apk", "app-arm64-v8a-release.apk", "app-universal-release.apk", "checksums.txt")
    assertEquals("app-arm64-v8a-release.apk", GitHubStore.pickApk(names, arm64))
    assertEquals("app-universal-release.apk", GitHubStore.pickApk(listOf("app-x86-release.apk", "app-universal-release.apk"), arm64))
    assertEquals("NewPipe_v0.29.3.apk", GitHubStore.pickApk(listOf("NewPipe_v0.29.3.apk", "NewPipe_v0.29.3-debug.apk"), arm64))
    assertNull(GitHubStore.pickApk(listOf("app-x86_64.apk", "source.zip"), arm64))
  }

  @Test fun versions_compare_by_number() {
    assertEquals(1, compareVersions("v1.10.0", "1.9.3"))
    assertEquals(0, compareVersions("v13.6.0", "13.6.0"))
    assertEquals(-1, compareVersions("0.29.2", "0.29.3"))
    assertEquals(0, compareVersions("1.2.0-beta", "1.2"))
    assertNull(compareVersions("nightly", "1.0"))
  }

  @Test fun updates_are_found_by_version_or_date() {
    val release = StoreRelease("v2.1.0", "", "a.apk", "https://x/a.apk", 1, publishedAt = 2_000_000_000_000)
    assertTrue(isUpdate("2.0.5", 0, release))
    assertFalse(isUpdate("2.1.0", 0, release))
    // A tag without a version number: by date
    val build = release.copy(tag = "build_2101")
    assertTrue(isUpdate("14.0", installedAt = 1_000_000_000_000, release = build))
    assertFalse(isUpdate("14.0", installedAt = 2_100_000_000_000, release = build))
    // No APK in the release: nothing to update to
    assertFalse(isUpdate("1.0", 0, release.copy(apkUrl = null)))
  }

  @Test fun release_json_reads_the_right_asset() {
    val r = GitHubStore.parseRelease(
      """{"tag_name":"v1.2","body":"Fixes","published_at":"2026-01-02T03:04:05Z","assets":[
        {"name":"app-x86_64.apk","size":5,"browser_download_url":"https://e/x86"},
        {"name":"app-arm64-v8a.apk","size":7,"browser_download_url":"https://e/arm"}]}"""
    )
    assertEquals("v1.2", r.tag)
    assertEquals("Fixes", r.notes)
    assertTrue(r.publishedAt > 0)
  }

  @Test fun bundled_catalog_is_valid() {
    val apps = StoreCatalog.load(context)
    assertEquals(39, apps.size)
    val autocad = apps.first { it.name == "AutoCAD" }
    assertTrue(autocad.playStore)
    assertEquals("play:com.autodesk.autocadws", autocad.repo)
    assertEquals(StoreCategory.WORK, autocad.category)
    assertEquals("Autodesk", autocad.owner)
    assertEquals("", autocad.iconUrl)
    assertEquals("W", initials("Microsoft Word", "Microsoft"))
    assertEquals("365", initials("Microsoft 365 (Office)", "Microsoft"))
    assertEquals("SP", initials("Shattered Pixel Dungeon"))
    val shizuku = apps.first { it.name == "Shizuku" }
    assertEquals("moe.shizuku.privileged.api", shizuku.packageName)
    assertTrue(shizuku.curated && shizuku.featured)
    assertEquals("https://github.com/RikkaApps.png?size=128", shizuku.iconUrl)
    assertEquals(
      "https://raw.githubusercontent.com/termux/termux-app/HEAD/fastlane/metadata/android/en-US/images/icon.png",
      apps.first { it.name == "Termux" }.iconUrl
    )
    assertEquals(apps.size, apps.map { it.repo }.toSet().size)
  }

  @Test fun store_window_opens_from_start() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.runOnIdle { StoreNav.open(StorePage.HOME) }
    compose.waitUntil(5_000) { runCatching { compose.onNodeWithTag("store_tile_RikkaApps/Shizuku").assertExists() }.isSuccess }
    compose.onAllNodesWithTag("store_quick_RikkaApps/Shizuku")[0].assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_store_home.png")
    compose.onNodeWithTag("store_chip_games").performClick()
    compose.onNodeWithTag("store_tile_Anuken/Mindustry").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_store_games.png")
    compose.onNodeWithTag("store_chip_work").performClick()
    compose.onNodeWithTag("store_quick_play:com.autodesk.autocadws").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_store_work.png")
    compose.onNodeWithTag("store_chip_tools").performClick()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_store_tools.png")
    compose.onNodeWithTag("store_chip_all").performClick()
    compose.onNodeWithTag("store_tile_RikkaApps/Shizuku").performClick()
    compose.onNodeWithTag("store_app_page", useUnmergedTree = true).assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_store_app.png")
    compose.onNodeWithTag("store_nav_library").performClick()
    compose.onNodeWithTag("store_check_updates").assertExists()
  }

  @Test fun github_token_page_shows_the_field() {
    compose.setContent {
      Win11Theme { androidx.compose.foundation.layout.Column(Modifier.background(Color(0xFF1C1C1C)).padding(16.dp)) { StoreSettingsPage() } }
    }
    compose.onNodeWithTag("store_token_input").assertExists()
    compose.onNodeWithTag("store_token_status").assertExists()
    compose.onNodeWithTag("store_token_create").assertExists()
    compose.onAllNodesWithTag("store_token_remove").assertCountEquals(0)
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_store_token.png")
  }

  @Test fun apk_files_open_bdecks_installer() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val apk = java.io.File(context.cacheDir, "broken.apk").apply { writeText("not an app") }
    assertTrue(openFile(context, apk))
    assertEquals(apk, ApkInstall.pending.value)
    compose.setContent { Win11Theme { ApkInstallDialogHost() } }
    compose.waitUntil(5_000) { compose.onAllNodesWithTag("apk_install_dialog", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    compose.waitUntil(5_000) { compose.onAllNodesWithText("File ini bukan aplikasi yang valid atau rusak.", substring = false).fetchSemanticsNodes().isNotEmpty() ||
      compose.onAllNodesWithText("This file is not a valid app or is damaged.").fetchSemanticsNodes().isNotEmpty() }
    compose.onAllNodesWithTag("apk_install_confirm").assertCountEquals(0)
    compose.onNodeWithTag("apk_install_cancel").performClick()
    compose.runOnIdle { assertNull(ApkInstall.pending.value) }
    assertTrue(apk.exists())
  }
}
