package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
