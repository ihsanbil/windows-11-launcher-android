package com.bilhaqtech.win11launcher

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class KeyguardPinTest {
  @get:Rule val rule = createComposeRule()

  private fun key(d: Int) = BouncerNode(null, "com.android.systemui:id/key$d", d.toString())

  @Test
  fun pin_is_typed_on_androids_number_pad() {
    val pad = (0..9).map(::key) + BouncerNode(null, "com.android.systemui:id/key_enter", "Enter") +
      BouncerNode(null, "com.android.systemui:id/delete_button", "Delete")
    assertEquals(PinPlan.Keys(listOf(1, 9, 0, 3, 10)), pinPlan(pad, "1903"))

    // Skins without view ids: keys read "2 ABC", enter is labelled OK
    val skin = listOf(BouncerNode("OK", null, null)) + (0..9).map { BouncerNode("$it ABC", null, null) }
    assertEquals(PinPlan.Keys(listOf(3, 1, 0)), pinPlan(skin, "20"))

    // Password screens get the text in their box; no screen yet means wait
    val password = listOf(BouncerNode(null, "com.android.systemui:id/passwordEntry", null, passwordField = true))
    assertEquals(PinPlan.Field(0), pinPlan(password, "secret1"))
    assertNull(pinPlan(emptyList(), "1234"))
    assertNull(pinPlan(pad.take(5), "1999"))
  }

  @Test
  fun windows_lock_screen_takes_the_pin() {
    var entered: String? = null
    var options = 0
    rule.setContent {
      WindowsLockScreen(WallpaperTheme.BLOOM_DARK, "Budi", onSignIn = { options++ }, pinSignIn = true, onPin = { entered = it })
    }
    rule.onNodeWithTag("lock_screen").performClick()
    rule.waitForIdle()
    rule.onNodeWithTag("lock_pin_field").performTextInput("2468")
    rule.onNodeWithTag("lock_pin_submit").performClick()
    assertEquals("2468", entered)

    // Without any keyboard: the number pad on the screen
    listOf("1", "9", "9", "<", "0").forEach { rule.onNodeWithTag("lock_pin_key_$it").performClick() }
    rule.onNodeWithTag("lock_pin_submit").performClick()
    assertEquals("190", entered)
    rule.onNodeWithTag("lock_sign_in_options").performClick()
    assertEquals(1, options)
  }
}
