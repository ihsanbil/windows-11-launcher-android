package com.bilhaqtech.win11launcher

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class WallpaperDrawTest {
  /**
   * Crash report from the tablet: "ending radius must be > 0". An acrylic surface (8 x 8 here)
   * painted the wallpaper at the desktop's size before the desktop had been measured.
   */
  @Test
  fun acrylic_draws_before_the_desktop_has_a_size() {
    val canvas = Canvas(ImageBitmap(8, 8))
    WallpaperTheme.entries.forEach { theme ->
      listOf(Size.Zero, Size(0f, 600f), Size(8f, 8f)).forEach { desktop ->
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(8f, 8f)) {
          drawWallpaper(theme, desktop.width, desktop.height)
        }
      }
    }
  }
}
