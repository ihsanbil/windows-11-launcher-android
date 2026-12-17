package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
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
class UserProfileTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun names_are_tidied_and_limited_like_windows_accounts() {
    assertEquals("Ihsan Bil", UserProfile.clean("  Ihsan    Bil "))
    assertEquals(UserProfile.MAX_LENGTH, UserProfile.clean("a".repeat(40))!!.length)
    assertNull(UserProfile.clean("   "))
  }

  @Test
  fun first_start_asks_for_a_name_and_keeps_it() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    var saved: String? = null
    rule.setContent {
      CompositionLocalProvider(LocalStrings provides IndonesianStrings) {
        UserNameDialog(initial = "", onDone = { saved = it; UserProfile.setName(context, it) }, onCancel = null)
      }
    }
    rule.onNodeWithText("Siapa yang akan menggunakan perangkat ini?").assertIsDisplayed()
    rule.onNodeWithTag("user_name_cancel").assertDoesNotExist()
    rule.onNodeWithTag("user_name_next").performClick()
    assertNull(saved)
    rule.onNodeWithTag("user_name_field").performTextInput("  Budi ")
    rule.onNodeWithTag("user_name_next").performClick()
    assertEquals("Budi", saved)
    assertEquals("Budi", UserProfile.name(context).value)
  }
}
