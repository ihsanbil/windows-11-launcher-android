package com.bilhaqtech.win11launcher

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowLayoutTest {

  // Tecno Megapad 11: 2000x1200 px panel, roughly 1333x800 dp in landscape.
  private val tabletW = 1333.dp
  private val tabletH = 800.dp

  @Test
  fun `windows are larger on a tablet but fit the screen`() {
    val size = defaultWindowSize(tabletW, tabletH)
    assertTrue(size.width > 340.dp)
    assertTrue(size.height > 440.dp)
    assertTrue(size.height <= tabletH - TaskbarHeight)
  }

  @Test
  fun `windows fit on a small landscape phone`() {
    val size = defaultWindowSize(740.dp, 360.dp)
    assertTrue(size.height <= 360.dp - TaskbarHeight)
  }

  @Test
  fun `dragging can never push the title bar off screen`() {
    val size = defaultWindowSize(tabletW, tabletH)
    val (x, y) = clampWindowPosition(5000.dp, 5000.dp, size, tabletW, tabletH)
    assertTrue(x < tabletW)
    assertTrue(y < tabletH - TaskbarHeight)
    val (x2, y2) = clampWindowPosition((-5000).dp, (-5000).dp, size, tabletW, tabletH)
    assertTrue(x2 + size.width > 0.dp)
    assertEquals(0.dp, y2)
  }
}
