package com.bilhaqtech.win11launcher.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserModelsTest {

  @Test
  fun `address bar turns domains into https urls and text into searches`() {
    val g = SearchEngine.GOOGLE
    assertEquals("https://example.com", addressToUrl("example.com", g))
    assertEquals("https://github.com/user/repo", addressToUrl("github.com/user/repo", g))
    assertEquals("http://192.168.1.1", addressToUrl("http://192.168.1.1", g))
    assertEquals("https://192.168.1.1:8080/x", addressToUrl("192.168.1.1:8080/x", g))
    assertEquals("https://www.google.com/search?q=cara+masak+nasi", addressToUrl("cara masak nasi", g))
    assertEquals("https://duckduckgo.com/?q=kotlin", addressToUrl("kotlin", SearchEngine.DUCKDUCKGO))
    assertEquals("", addressToUrl("   ", g))
  }

  @Test
  fun `chrome match patterns`() {
    val m = UserScript::matchPatternMatches
    assertTrue(m("*://*.youtube.com/*", "https://www.youtube.com/watch?v=1"))
    assertTrue(m("*://*.youtube.com/*", "https://youtube.com/"))
    assertFalse(m("*://*.youtube.com/*", "https://notyoutube.com/"))
    assertTrue(m("https://example.com/*", "https://example.com"))
    assertFalse(m("https://example.com/*", "http://example.com/"))
    assertTrue(m("<all_urls>", "http://a.b/c"))
    assertTrue(m("*://*/*", "https://anything.org/page"))
    assertTrue(m("https://github.com/*/issues*", "https://github.com/foo/issues/12"))
    assertFalse(m("https://github.com/*/issues*", "https://github.com/foo/pulls"))
  }

  @Test
  fun `parses userscript metadata`() {
    val src = """
      // ==UserScript==
      // @name         Sembunyikan Shorts
      // @description  Hides shorts
      // @version      1.2
      // @match        *://*.youtube.com/*
      // @exclude      *://music.youtube.com/*
      // @run-at       document-start
      // ==/UserScript==
      console.log('hi');
    """.trimIndent()
    val s = UserScript.parse(src, "https://greasyfork.org/x.user.js", id = "a")
    assertNotNull(s)
    s!!
    assertEquals("Sembunyikan Shorts", s.name)
    assertEquals("1.2", s.version)
    assertEquals(RunAt.DOCUMENT_START, s.runAt)
    assertTrue(s.appliesTo("https://www.youtube.com/watch"))
    assertFalse(s.appliesTo("https://music.youtube.com/"))
    assertFalse(s.appliesTo("https://example.com/"))
  }

  @Test
  fun `rejects text without metadata or code`() {
    assertNull(UserScript.parse("console.log(1)"))
    assertNull(UserScript.parse("// ==UserScript==\n// @name x\n// ==/UserScript==\n\n"))
  }

  @Test
  fun `include globs`() {
    val s = UserScript("i", "n", "", "", emptyList(), listOf("https://*.wikipedia.org/wiki/*"), emptyList(), RunAt.DOCUMENT_END, "x")
    assertTrue(s.appliesTo("https://id.wikipedia.org/wiki/Indonesia"))
    assertFalse(s.appliesTo("https://wikipedia.org/"))
  }

  @Test
  fun `display host`() {
    assertEquals("youtube.com", displayHost("https://www.youtube.com/watch?v=1"))
  }
}
