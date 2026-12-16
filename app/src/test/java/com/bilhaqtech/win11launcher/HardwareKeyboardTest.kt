package com.bilhaqtech.win11launcher

import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HardwareKeyboardTest {

  @Test
  @Config(qualifiers = "w1333dp-h800dp-land-keyshidden-nokeys")
  fun touch_only_tablet_uses_on_screen_keyboard() {
    assertFalse(HardwareKeyboardGuard.isPhysicalKeyboardConnected(ApplicationProvider.getApplicationContext()))
    Robolectric.buildActivity(MainActivity::class.java).setup().use { controller ->
      val mode = controller.get().window.attributes.softInputMode
      assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE, mode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST)
    }
  }

  @Test
  @Config(qualifiers = "w1333dp-h800dp-land-keysexposed-qwerty")
  fun bluetooth_keyboard_hides_on_screen_keyboard() {
    assertTrue(HardwareKeyboardGuard.isPhysicalKeyboardConnected(ApplicationProvider.getApplicationContext()))
    Robolectric.buildActivity(MainActivity::class.java).setup().use { controller ->
      val mode = controller.get().window.attributes.softInputMode
      assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING, mode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST)
      assertEquals(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN, mode and WindowManager.LayoutParams.SOFT_INPUT_MASK_STATE)
      assertTrue(HardwareKeyboardGuard.connected.value)
    }
  }
}
