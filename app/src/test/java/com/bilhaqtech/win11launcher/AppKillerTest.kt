package com.bilhaqtech.win11launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppKillerTest {
  @Test
  fun finds_force_stop_and_its_confirmation() {
    val page = listOf(
      ScreenNode("Open", "com.android.settings:id/button1", null),
      ScreenNode("Uninstall", "com.android.settings:id/button2", null),
      ScreenNode("Paksa berhenti", null, null),
    )
    assertEquals(2, forceStopButton(page))
    assertNull(forceStopButton(page.take(2)))
    assertEquals(0, forceStopButton(listOf(ScreenNode(null, "com.android.settings:id/force_stop_button", null, enabled = false))))

    val dialog = listOf(ScreenNode("Batal", "android:id/button2", null), ScreenNode("Oke", "android:id/button1", null))
    assertEquals(1, forceStopConfirm(dialog))
    // Skins that label the confirmation "Force stop", next to the page's own (pressed, so disabled) button
    val skin = listOf(ScreenNode("Force stop", null, null, enabled = false), ScreenNode("Cancel", null, null), ScreenNode("FORCE STOP", null, null))
    assertEquals(2, forceStopConfirm(skin))
    assertNull(forceStopConfirm(page.take(1).map { it.copy(viewId = null) }))
  }
}
