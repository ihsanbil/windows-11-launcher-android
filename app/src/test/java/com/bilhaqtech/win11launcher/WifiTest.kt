package com.bilhaqtech.win11launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
class WifiTest {
  @get:Rule val compose = createComposeRule()

  @Test fun reads_android_wifi_command_output() {
    val scan = """
          BSSID              Frequency      RSSI           Age(sec)     SSID                                 Flags
      aa:bb:cc:dd:ee:01       5180        -48          1.204    Rumah 5G                             [WPA2-PSK-CCMP][RSN-PSK-CCMP][ESS]
      aa:bb:cc:dd:ee:02       2437        -71          1.204    Rumah 5G                             [WPA2-PSK-CCMP][RSN-PSK-CCMP][ESS]
      aa:bb:cc:dd:ee:03       2412        -80          2.010    Kafe Gratis                          [ESS]
      aa:bb:cc:dd:ee:04       5745        -60          0.500    Kantor                               [RSN-SAE-CCMP][ESS]
      aa:bb:cc:dd:ee:05       5745        -60          0.500                                         [RSN-PSK-CCMP][ESS]
    """.trimIndent()
    val nets = parseScanResults(scan)
    assertEquals(listOf("Rumah 5G", "Kantor", "Kafe Gratis"), nets.map { it.ssid })
    assertEquals(-48, nets[0].rssi)
    assertEquals(listOf("wpa2", "wpa3", "open"), nets.map { it.security })
    assertEquals(4, signalLevel(-48))
    assertEquals(1, signalLevel(-80))

    val saved = parseSavedNetworks("Network Id      SSID                         Security type\n0            Rumah 5G                         wpa2\n3            Kantor                           wpa3\n")
    assertEquals(listOf(SavedWifi(0, "Rumah 5G", "wpa2"), SavedWifi(3, "Kantor", "wpa3")), saved)

    val status = "Wifi is enabled\nWifi scanning is always available\n==== Primary ClientModeManager instance ====\nWifi is connected to \"Rumah 5G\"\nWifiInfo: SSID: \"Rumah 5G\""
    assertEquals(true, parseWifiEnabled(status))
    assertEquals("Rumah 5G", parseConnectedSsid(status))
    assertEquals(false, parseWifiEnabled("Wifi is disabled"))
    assertNull(parseConnectedSsid("Wifi is enabled\nWifi is not connected"))

    assertEquals("cmd wifi connect-network 'Rumah 5G' wpa2 'it'\\''s secret'", wifiConnectCommand("Rumah 5G", "wpa2", "it's secret"))
    assertEquals("cmd wifi connect-network 'Kafe' open", wifiConnectCommand("Kafe", "open", null))
  }

  @Test fun wifi_page_lists_networks_and_asks_for_a_password() {
    val state = WifiState(
      enabled = true, connected = "Rumah 5G",
      networks = listOf(WifiNetwork("Rumah 5G", -48, 5180, "wpa2"), WifiNetwork("Kantor", -63, 5745, "wpa3"), WifiNetwork("Kafe Gratis", -80, 2412, "open")),
      saved = listOf(SavedWifi(0, "Rumah 5G", "wpa2"), SavedWifi(4, "Rumah Nenek", "wpa2")),
    )
    var connected: Pair<String, String?>? = null
    compose.setContent {
      Win11Theme {
        CompositionLocalProvider(LocalStrings provides IndonesianStrings) {
          Column(Modifier.background(Color(0xFF1C1C1C)).padding(16.dp)) {
            WifiPageContent(
              state, ready = true, scanning = false, busy = null, failed = null, storedPassword = { null },
              onToggle = {}, onRescan = {}, onConnect = { n, p -> connected = n.ssid to p }, onForget = {}, openShizuku = {}, openAdvanced = {},
            )
          }
        }
      }
    }
    compose.onNodeWithTag("wifi_toggle").assertExists()
    compose.onNodeWithTag("wifi_forget_Rumah Nenek").assertExists()
    compose.onNodeWithTag("wifi_net_Kantor").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("wifi_password").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_wifi.png")
    // Too short a password does nothing
    compose.onNodeWithTag("wifi_connect").performClick()
    assertNull(connected)
    compose.onNodeWithTag("wifi_net_Kafe Gratis").performClick()
    compose.waitForIdle()
    assertFalse(connected != null)
    assertTrue(wifiSecurity("[WPA2-EAP-CCMP][ESS]") == "eap")
  }

  @Test fun without_shizuku_it_explains_and_offers_the_android_panel() {
    compose.setContent {
      Win11Theme {
        Column(Modifier.background(Color(0xFF1C1C1C)).padding(16.dp)) {
          WifiPageContent(null, ready = false, scanning = false, busy = null, failed = null, storedPassword = { null },
            onToggle = {}, onRescan = {}, onConnect = { _, _ -> }, onForget = {}, openShizuku = {}, openAdvanced = {})
        }
      }
    }
    compose.onNodeWithTag("wifi_setup_shizuku").assertExists()
    compose.onNodeWithTag("wifi_panel").assertExists()
  }

  @Test fun settings_pages_switch_things_in_place() {
    @Suppress("DEPRECATION") // how Android delivers the battery state; Robolectric has none of its own
    androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().sendStickyBroadcast(
      android.content.Intent(android.content.Intent.ACTION_BATTERY_CHANGED)
        .putExtra(android.os.BatteryManager.EXTRA_LEVEL, 73).putExtra(android.os.BatteryManager.EXTRA_SCALE, 100)
        .putExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 312).putExtra(android.os.BatteryManager.EXTRA_VOLTAGE, 4120)
        .putExtra(android.os.BatteryManager.EXTRA_HEALTH, android.os.BatteryManager.BATTERY_HEALTH_GOOD)
    )
    compose.setContent {
      Win11Theme {
        CompositionLocalProvider(LocalStrings provides IndonesianStrings) {
          androidx.compose.foundation.layout.Box(Modifier.background(Color(0xFF1B2030))) {
            SettingsWindowContent(AppLanguage.INDONESIAN, {}, WallpaperTheme.BLOOM_DARK, {}, IconSize.MEDIUM, {})
          }
        }
      }
    }
    compose.onNodeWithTag("settings_nav_network").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("tile_wifi").assertExists()
    compose.onNodeWithTag("tile_airplane").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_network.png")
    compose.onNodeWithTag("settings_nav_devices").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("settings_bluetooth").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("bluetooth_page").assertExists()
    compose.onNodeWithTag("settings_nav_time_language").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("switch_auto_time").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_time.png")
    compose.onNodeWithTag("settings_nav_accessibility").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("font_scale_1.15").assertExists()
    compose.onNodeWithTag("settings_nav_system").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("settings_display").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("display_brightness").assertExists()
    compose.onNodeWithTag("tile_dark_mode").assertExists()
    compose.onNodeWithTag("timeout_60000").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_display.png")
    compose.onNodeWithTag("settings_breadcrumb_parent").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("settings_sound").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("ringer_vibrate").assertExists()
    compose.onNodeWithTag("tile_do_not_disturb").assertExists()
    compose.onNodeWithTag("volume_media_mute").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_sound.png")
    compose.onNodeWithTag("settings_breadcrumb_parent").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("settings_power").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("switch_battery_saver").assertExists()
    compose.onNodeWithTag("power_percent").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_power.png")
    compose.onNodeWithTag("settings_breadcrumb_parent").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("settings_notifications").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("tile_lock_screen_notifications").assertExists()
    compose.onNodeWithTag("notify_search").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_notifications.png")
    compose.onNodeWithTag("settings_breadcrumb_parent").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("settings_storage").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("storage_trim_caches").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_storage.png")
    compose.onNodeWithTag("settings_breadcrumb_parent").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("settings_rename_device").performClick()
    compose.waitForIdle()
    compose.onNodeWithText("Ganti nama perangkat").assertExists()
  }

  @Test fun storage_categories_and_notification_commands() {
    assertEquals(0, storageCategory(android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE, "image/jpeg"))
    assertEquals(1, storageCategory(android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO, null))
    assertEquals(2, storageCategory(android.provider.MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO, "audio/mpeg"))
    assertEquals(3, storageCategory(0, "application/pdf"))
    assertEquals(4, storageCategory(0, null))
    assertEquals(
      "pm revoke com.x android.permission.POST_NOTIFICATIONS; pm set-permission-flags com.x android.permission.POST_NOTIFICATIONS user-set user-fixed",
      notifyCommand("com.x", false)
    )
    assertEquals("settings put secure lock_screen_show_notifications 0", SystemSwitch.LOCK_SCREEN_NOTIFICATIONS.command(false))
  }

  @Test fun battery_saver_and_health_labels() {
    assertEquals("cmd power set-mode 1 || settings put global low_power 1", SystemSwitch.BATTERY_SAVER.command(true))
    assertEquals("Baik", batteryHealthLabel(android.os.BatteryManager.BATTERY_HEALTH_GOOD, true))
    assertEquals("Overheating", batteryHealthLabel(android.os.BatteryManager.BATTERY_HEALTH_OVERHEAT, false))
  }

  @Test fun brightness_slider_and_timeouts() {
    assertEquals(255, sliderToBrightness(brightnessToSlider(255)))
    assertEquals(1, sliderToBrightness(0f))
    assertEquals(64, sliderToBrightness(brightnessToSlider(64)))
    assertEquals("30 dtk", timeoutLabel(30_000, true))
    assertEquals("2 min", timeoutLabel(120_000, false))
    assertEquals("cmd uimode night yes", SystemSwitch.DARK_MODE.command(true))
    assertEquals("settings put system accelerometer_rotation 0", SystemSwitch.AUTO_ROTATE.command(false))
    assertEquals("settings put system time_12_24 24", SystemSwitch.CLOCK_24H.command(true))
  }

  @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
  @Test fun right_click_opens_the_menu_without_opening_the_app() {
    var menu = 0
    var opened = 0
    compose.setContent {
      androidx.compose.foundation.layout.Box(
        Modifier.padding(20.dp).size(80.dp).onRightClick { menu++ }.clickable { opened++ }.testTag("target")
      )
    }
    compose.onNodeWithTag("target").performMouseInput { rightClick() }
    compose.waitForIdle()
    assertEquals(1, menu)
    assertEquals(0, opened)
    compose.onNodeWithTag("target").performClick()
    assertEquals(1, opened)
  }
}
