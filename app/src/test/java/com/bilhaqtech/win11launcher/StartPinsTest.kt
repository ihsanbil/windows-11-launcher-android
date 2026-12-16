package com.bilhaqtech.win11launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class StartPinsTest {
  private fun app(label: String, pkg: String = label.lowercase()) = InstalledApp(pkg, "$pkg.Main", label, null)

  @Test
  fun `default pins pick common apps by name in preference order`() {
    val apps = listOf(app("Notes"), app("Kamera", "com.transsion.camera"), app("Chrome"), app("Play Store"), app("Calculator Pro"))
    assertEquals(
      listOf(app("Chrome").key, app("Play Store").key, app("Kamera", "com.transsion.camera").key),
      defaultStartPins(apps),
    )
  }
}
