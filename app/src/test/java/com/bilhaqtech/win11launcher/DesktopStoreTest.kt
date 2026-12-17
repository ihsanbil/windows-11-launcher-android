package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DesktopStoreTest {

  private val context = ApplicationProvider.getApplicationContext<Context>()

  @Test
  fun `first launch has no saved state`() {
    assertNull(DesktopStore(context).load())
  }

  @Test
  fun `desktop survives save and reload`() {
    val snapshot =
      DesktopStore.Snapshot(
        desktopFiles = listOf(DesktopFile("n1", "Not.txt", "merhaba\nçok satır", type = DesktopFileType.NOTEPAD)),
        recycleBinFiles = listOf(DesktopFile("n2", "Eski.txt", "x", type = DesktopFileType.NOTEPAD)),
        wallpaperTheme = WallpaperTheme.WAVES_EMERALD,
        iconSize = IconSize.LARGE,
        nightLightEnabled = true,
        language = AppLanguage.INDONESIAN,
      )
    DesktopStore(context).save(snapshot)
    assertEquals(snapshot, DesktopStore(context).load())
  }

  @Test
  fun `backup restores the desktop and rejects other files`() {
    val store = DesktopStore(context)
    val snapshot = DesktopStore.Snapshot(desktopFiles = listOf(DesktopFile("b1", "Cadangan.txt", "isi", type = DesktopFileType.NOTEPAD)), recycleBinFiles = emptyList(), wallpaperTheme = WallpaperTheme.WAVES_EMERALD, iconSize = IconSize.LARGE, nightLightEnabled = false, language = AppLanguage.INDONESIAN)
    store.save(snapshot)
    val backup = store.exportJson()!!
    store.save(snapshot.copy(desktopFiles = emptyList()))
    org.junit.Assert.assertFalse(store.importJson("{\"bukan\":1}"))
    org.junit.Assert.assertFalse(store.importJson("bukan json"))
    org.junit.Assert.assertTrue(store.importJson(backup))
    assertEquals(snapshot.desktopFiles, DesktopStore(context).load()!!.desktopFiles)
  }

  @Test
  fun `open windows and desktops survive save and reload`() {
    val snapshot =
      DesktopStore.Snapshot(
        desktopFiles = emptyList(),
        recycleBinFiles = emptyList(),
        wallpaperTheme = WallpaperTheme.BLOOM_DARK,
        iconSize = IconSize.MEDIUM,
        nightLightEnabled = false,
        language = AppLanguage.ENGLISH,
        windows = listOf(
          DesktopStore.SavedWindow(
            OpenWindow("n1", "Not.txt", WindowType.NOTEPAD, xDp = 120.dp, yDp = 80.dp, widthDp = 500.dp,
              heightDp = 360.dp, associatedFileId = "n1", draftContent = "belum disimpan", desktopId = "d2")
          ),
          DesktopStore.SavedWindow(
            OpenWindow("BROWSER", "Portal", WindowType.BROWSER, snap = SnapRect.LEFT, isMinimized = true),
            profileId = "default", tabs = listOf("https://example.com/", ""), pinnedTabs = 1, activeTab = 1
          ),
        ),
        desktops = listOf(FIRST_DESKTOP, "d2"),
        currentDesktop = "d2",
      )
    DesktopStore(context).save(snapshot)
    assertEquals(snapshot, DesktopStore(context).load())
  }
}
