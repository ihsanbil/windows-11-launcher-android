package com.bilhaqtech.win11launcher.terminal

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.Windows11SimulatorApp
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w1333dp-h800dp-land-hdpi", sdk = [36])
class TerminalTest {

  @get:Rule val compose = createComposeRule()

  private val context: Context get() = ApplicationProvider.getApplicationContext()
  private var session: TerminalSession? = null

  @After fun tearDown() { session?.close() }

  /** Runs the main looper until [done] holds; the shell answers on its own thread. */
  private fun waitFor(timeoutMs: Long = 10_000, done: () -> Boolean) {
    val end = System.currentTimeMillis() + timeoutMs
    while (!done()) {
      shadowOf(Looper.getMainLooper()).idle()
      if (System.currentTimeMillis() > end) throw AssertionError("timed out")
      Thread.sleep(20)
    }
  }

  private fun output(s: TerminalSession) = s.lines.filter { it.kind == LineKind.OUTPUT }.map { it.text }

  @Test
  fun translates_cmd_and_powershell_names() {
    val dir = File(context.filesDir, "t").apply { mkdirs() }
    File(dir, "notes.txt").writeText("hi")
    assertEquals("ls -la", TerminalSession.translate("dir", dir.path))
    assertEquals("ls -la /sdcard", TerminalSession.translate("Get-ChildItem /sdcard", dir.path))
    assertEquals("rm a.txt", TerminalSession.translate("del a.txt", dir.path))
    assertEquals("pwd", TerminalSession.translate("cd", dir.path))
    assertEquals("cd ../x", TerminalSession.translate("cd ..\\x", dir.path))
    assertEquals("cat notes.txt", TerminalSession.translate("type notes.txt", dir.path))
    assertEquals("type ls", TerminalSession.translate("type ls", dir.path)) // shell builtin
    assertEquals("echo hi | grep h", TerminalSession.translate("echo hi | grep h", dir.path))
    assertEquals("'it'\\''s'", TerminalSession.shellQuote("it's"))
    assertEquals("red", TerminalSession.stripAnsi("\u001B[31mred\u001B[0m"))
  }

  @Test
  fun runs_commands_in_a_real_shell_and_tracks_the_folder() {
    val s = TerminalSession(context).also { session = it }
    s.start()
    s.submit("echo 'it''s alive' && echo second")
    waitFor { !s.busy && output(s).contains("second") }
    assertTrue(output(s).contains("its alive"))

    s.submit("mkdir -p work && cd work")
    waitFor { !s.busy && s.cwd.endsWith("/work") }
    assertEquals("PS ~/work> ", s.prompt())

    s.submit("false")
    waitFor { !s.busy && s.lastExitCode == 1 }

    // Built-ins never reach the shell
    s.submit("cls")
    assertTrue(s.lines.isEmpty())
    s.submit("systeminfo")
    assertTrue(output(s).any { it.startsWith("Android") })
  }

  @Test
  fun history_completion_and_interrupt() {
    val s = TerminalSession(context).also { session = it }
    s.start()
    File(context.filesDir, "readme-one.txt").writeText("1")
    File(context.filesDir, "readme-two.txt").writeText("2")
    assertEquals("cat readme-", s.complete("cat rea"))
    assertEquals("cat readme-one.txt", s.complete("cat readme-o"))

    s.submit("echo a"); waitFor { !s.busy }
    s.submit("echo b"); waitFor { !s.busy }
    assertEquals("echo b", s.historyUp())
    assertEquals("echo a", s.historyUp())
    assertEquals("echo b", s.historyDown())
    assertEquals("", s.historyDown())

    // A program waiting on stdin gets the typed line; Ctrl+C gives a fresh shell
    s.submit("read x; echo got:\$x")
    assertTrue(s.busy)
    // A person types the answer once the program is waiting; typed in the same instant, the shell
    // could still be reading its own next line and take the answer for a command
    Thread.sleep(500)
    s.submit("ping")
    waitFor { !s.busy && output(s).contains("got:ping") }
    s.submit("sleep 30")
    assertTrue(s.busy)
    s.interrupt()
    assertFalse(s.busy)
    s.submit("echo back")
    waitFor { !s.busy && output(s).contains("back") }
  }

  @Test
  fun agents_start_in_termux_or_explain_what_is_missing() {
    val script = TermuxAgents.script(TermuxAgents.Agent.GEMINI, listOf("-p", "it's"))
    assertTrue(script.contains("npm install -g @google/gemini-cli"))
    assertTrue(script.endsWith("exec gemini '-p' 'it'\\''s'"))
    assertEquals(TermuxAgents.Agent.OPENCODE, TermuxAgents.agent("opencode"))
    // opencode has no Android build: it runs inside Debian (proot-distro)
    val oc = TermuxAgents.script(TermuxAgents.Agent.OPENCODE, emptyList())
    assertTrue(oc.contains("proot-distro install debian"))
    assertTrue(oc.contains("npm install -g opencode-ai"))

    // Without Termux the menu says so instead of failing quietly
    compose.setContent { Win11Theme { TerminalContent(TerminalSession(context).also { session = it }, EnglishTerminalStrings) } }
    compose.onNodeWithTag("terminal_agents").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("terminal_agent_opencode").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/terminal_agents.png")
    compose.onNodeWithTag("terminal_agent_gemini").performClick()
    compose.waitForIdle()
    assertTrue(session!!.lines.any { it.kind == LineKind.ERROR && it.text.startsWith("Termux is not installed") })
  }

  @Test
  fun terminal_window_from_taskbar() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("taskbar_terminal").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("terminal_input").assertIsDisplayed()
    compose.onNodeWithTag("terminal_input").performTextInput("help")
    compose.onNodeWithTag("terminal_input").performImeAction()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/terminal.png")
  }
}
