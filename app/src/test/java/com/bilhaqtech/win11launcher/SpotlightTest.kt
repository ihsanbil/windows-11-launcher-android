package com.bilhaqtech.win11launcher

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class SpotlightTest {
  @get:Rule val compose = createComposeRule()
  private val context = ApplicationProvider.getApplicationContext<Context>()

  private fun feed(width: Int, height: Int, name: String) = """
    {"image": {
      "title": "File:$name.jpg",
      "thumbnail": {"source": "https://upload.wikimedia.org/thumb/a/ab/$name.jpg/640px-$name.jpg", "width": 640, "height": 400},
      "image": {"source": "https://upload.wikimedia.org/a/ab/$name.jpg", "width": $width, "height": $height},
      "file_page": "https://commons.wikimedia.org/wiki/File:$name.jpg",
      "artist": {"text": "A. Photographer"},
      "license": {"type": "CC BY-SA 4.0"},
      "description": {"text": "Lake at dawn, $name"}
    }}
  """.trimIndent()

  private fun png(): ByteArray {
    val bitmap = Bitmap.createBitmap(64, 40, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF3A7BD5.toInt()) }
    return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
  }

  @Test fun only_landscape_pictures_are_taken_at_screen_size() {
    val pick = Spotlight.parse(feed(6000, 4000, "Lake"), "2026/12/17")!!
    assertEquals("https://upload.wikimedia.org/thumb/a/ab/Lake.jpg/1920px-Lake.jpg", pick.imageUrl)
    assertEquals("Lake at dawn, Lake", pick.info.title)
    assertEquals("A. Photographer · CC BY-SA 4.0", pick.info.credit)
    assertNull(Spotlight.parse(feed(3000, 4500, "Tower"), "2026/12/17"))
    // A small original is used as it is
    assertEquals("https://upload.wikimedia.org/a/ab/Small.jpg", Spotlight.parse(feed(1600, 900, "Small"), "d")!!.imageUrl)
  }

  @Test fun a_portrait_day_falls_back_to_an_earlier_picture_and_the_feed_is_asked_once() {
    val asked = mutableListOf<String>()
    val fetch: (String) -> ByteArray = { url ->
      asked += url
      when {
        url.endsWith(".jpg") -> png()
        asked.count { !it.endsWith(".jpg") } == 1 -> feed(3000, 4500, "Tower").toByteArray()
        else -> feed(6000, 4000, "Lake").toByteArray()
      }
    }
    assertTrue(runBlocking { Spotlight.refresh(context, 1920, fetch) })
    assertEquals(3, asked.size) // today (portrait), yesterday, the picture
    assertEquals("Lake at dawn, Lake", Spotlight.info.value?.title)
    assertNotNull(Spotlight.image.value)
    assertTrue(runBlocking { Spotlight.refresh(context, 1920, fetch) })
    assertEquals(3, asked.size)

    // The desktop shows the photo and what it is
    DesktopStore(context).save(
      DesktopStore.Snapshot(
        desktopFiles = emptyList(), recycleBinFiles = emptyList(), wallpaperTheme = WallpaperTheme.SPOTLIGHT,
        iconSize = IconSize.MEDIUM, nightLightEnabled = false, language = AppLanguage.ENGLISH,
      )
    )
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("spotlight_badge").performClick()
    compose.onRoot().captureRoboImage("build/screenshots/spotlight.png")
    compose.onNodeWithText("Lake at dawn, Lake").assertIsDisplayed()
  }
}
