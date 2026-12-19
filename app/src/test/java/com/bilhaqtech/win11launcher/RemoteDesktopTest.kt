package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.ServerSocket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.concurrent.thread

/**
 * A tiny VNC server: RFB 3.8, VNC password "secret", a 4x2 screen. It sends one raw update and one
 * CopyRect, then reports every pointer event it gets.
 */
private class FakeVncServer(private val password: String = "secret") {
    val socket = ServerSocket(0)
    val port get() = socket.localPort
    val pointers = LinkedBlockingQueue<Triple<Int, Int, Int>>()
    val keys = LinkedBlockingQueue<Pair<Int, Boolean>>()
    @Volatile var authOk: Boolean? = null
    /** How far the conversation got, for failure messages. */
    @Volatile var stage = "waiting"

    fun start() = thread(isDaemon = true) {
        socket.accept().use { s ->
            val input = DataInputStream(s.getInputStream())
            val out = DataOutputStream(s.getOutputStream())
            out.writeBytes("RFB 003.008\n"); out.flush()
            input.readFully(ByteArray(12))
            out.writeByte(1); out.writeByte(2); out.flush() // VNC authentication only
            if (input.readUnsignedByte() != 2) return@thread
            val challenge = ByteArray(16) { it.toByte() }
            out.write(challenge); out.flush()
            val response = ByteArray(16).also { input.readFully(it) }
            authOk = response.contentEquals(expected(challenge))
            if (authOk != true) {
                out.writeInt(1); val why = "bad password".toByteArray(); out.writeInt(why.size); out.write(why); out.flush()
                return@thread
            }
            out.writeInt(0); out.flush()
            stage = "auth ok"
            input.readUnsignedByte() // ClientInit
            out.writeShort(4); out.writeShort(2); out.write(ByteArray(16))
            val name = "Kantor PC".toByteArray(); out.writeInt(name.size); out.write(name); out.flush()
            input.readFully(ByteArray(20)) // SetPixelFormat
            input.readUnsignedByte(); input.readUnsignedByte(); val n = input.readUnsignedShort(); input.readFully(ByteArray(4 * n))
            stage = "init sent"
            input.readFully(ByteArray(10)) // first update request
            // Raw 4x2: red, green, blue, white / then black
            out.writeByte(0); out.writeByte(0); out.writeShort(1)
            out.writeShort(0); out.writeShort(0); out.writeShort(4); out.writeShort(2); out.writeInt(0)
            val px = listOf(0xFF0000, 0x00FF00, 0x0000FF, 0xFFFFFF, 0, 0, 0, 0)
            px.forEach { c -> out.writeByte(c and 0xFF); out.writeByte(c shr 8 and 0xFF); out.writeByte(c shr 16 and 0xFF); out.writeByte(0) }
            out.flush()
            stage = "raw sent"
            input.readFully(ByteArray(10)) // incremental request
            // CopyRect: the top-left 2x1 to the bottom-right
            out.writeByte(0); out.writeByte(0); out.writeShort(1)
            out.writeShort(2); out.writeShort(1); out.writeShort(2); out.writeShort(1); out.writeInt(1)
            out.writeShort(0); out.writeShort(0); out.flush()
            stage = "reading input"
            val types = mutableListOf<Int>()
            while (true) {
                val type = input.readUnsignedByte()
                types += type
                when (type) {
                    3 -> input.readFully(ByteArray(9))
                    4 -> { val down = input.readUnsignedByte() == 1; input.readUnsignedShort(); keys.put(input.readInt() to down) }
                    5 -> pointers.put(Triple(input.readUnsignedByte(), input.readUnsignedShort(), input.readUnsignedShort()))
                    else -> {
                        val rest = ByteArray(minOf(input.available(), 24)).also { input.readFully(it) }
                        stage = "stopped at message $type after $types, then ${rest.joinToString(",")}"
                        return@thread
                    }
                }
            }
        }
    }

    private fun expected(challenge: ByteArray): ByteArray {
        val key = ByteArray(8)
        password.toByteArray().forEachIndexed { i, b ->
            var v = b.toInt() and 0xFF; var r = 0
            repeat(8) { r = (r shl 1) or (v and 1); v = v shr 1 }
            key[i] = r.toByte()
        }
        return Cipher.getInstance("DES/ECB/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "DES")) }.doFinal(challenge)
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class RemoteDesktopTest {
    @get:Rule val compose = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Before fun setUp() {
        context.getSharedPreferences("remote_desktop", Context.MODE_PRIVATE).edit().clear().commit()
        RemoteHosts.load(context)
    }

    @After fun tearDown() = RemoteDesktops.session.disconnect()

    @Test fun addresses_read_like_vnc_viewers() {
        assertEquals(RemoteHost("pc", 5900), RemoteHosts.parse("pc"))
        assertEquals(RemoteHost("pc", 5901), RemoteHosts.parse("pc:1"))
        assertEquals(RemoteHost("192.168.1.10", 5905), RemoteHosts.parse("vnc://192.168.1.10:5905/"))
        assertEquals(RemoteHost("fe80::1", 5900), RemoteHosts.parse("[fe80::1]"))
        assertNull(RemoteHosts.parse(""))
        assertNull(RemoteHosts.parse("pc:abc"))
        assertEquals("pc:5901", RemoteHost("pc", 5901).address)
        assertEquals(0xFF0D, RfbClient.keysym('\n'.code))
        assertEquals('a'.code, RfbClient.keysym('a'.code))
        assertEquals(0x01000000 or 0x20AC, RfbClient.keysym(0x20AC))
    }

    @Test fun signs_in_reads_the_screen_and_sends_input() {
        val server = FakeVncServer().apply { start() }
        val client = RfbClient.connect("127.0.0.1", server.port, "secret")
        assertEquals(true, server.authOk)
        assertEquals(4, client.width)
        assertEquals("Kantor PC", client.name)
        val frames = LinkedBlockingQueue<Unit>()
        thread(isDaemon = true) { runCatching { client.run(onFrame = { frames.put(Unit) }) } }
        frames.poll(5, TimeUnit.SECONDS)!!
        frames.poll(5, TimeUnit.SECONDS)!!
        // Raw then CopyRect (red, green copied to the bottom right)
        assertArrayEquals(
            intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), -1, 0xFF000000.toInt(), 0xFF000000.toInt(), 0xFFFF0000.toInt(), 0xFF00FF00.toInt()),
            client.pixels,
        )
        client.pointer(3, 1, RfbClient.BUTTON_LEFT)
        client.pointer(99, -5, 0) // kept on the screen
        assertEquals(Triple(1, 3, 1), server.pointers.poll(5, TimeUnit.SECONDS))
        assertEquals(Triple(0, 3, 0), server.pointers.poll(5, TimeUnit.SECONDS))
        client.chord(0xFFE3, 0xFFE9, 0xFFFF)
        val keys = List(6) { server.keys.poll(5, TimeUnit.SECONDS) }
        assertEquals(listOf(0xFFE3 to true, 0xFFE9 to true, 0xFFFF to true, 0xFFFF to false, 0xFFE9 to false, 0xFFE3 to false), keys)
        client.close()
    }

    @Test fun wrong_or_missing_password_is_told_apart() {
        val wrong = FakeVncServer().apply { start() }
        try { RfbClient.connect("127.0.0.1", wrong.port, "nope"); fail() } catch (e: RfbException) {
            assertEquals(RfbException.Reason.AUTH_FAILED, e.reason)
        }
        val none = FakeVncServer().apply { start() }
        try { RfbClient.connect("127.0.0.1", none.port, null); fail() } catch (e: RfbException) {
            assertEquals(RfbException.Reason.PASSWORD_NEEDED, e.reason)
        }
    }

    private fun waitFor(tag: String) = compose.waitUntil(8_000) {
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun window_connects_and_a_tap_clicks_on_the_remote_screen() {
        val server = FakeVncServer().apply { start() }
        compose.setContent {
            Win11Theme { Box(Modifier.fillMaxSize().background(Color(0xFF1E263E))) { RemoteDesktopContent() } }
        }
        compose.onNodeWithTag("remote_address").performTextInput("127.0.0.1:${server.port}")
        compose.onNodeWithTag("remote_password").performTextInput("secret")
        compose.onNodeWithTag("remote_connect_button").performClick()
        waitFor("remote_screen")
        // Both test frames arrive before the tap
        val end = System.currentTimeMillis() + 10_000
        while (!server.stage.startsWith("reading input")) {
          if (System.currentTimeMillis() > end) throw AssertionError(
            "the screen never finished loading: server stage=${server.stage}, state=${RemoteDesktops.session.state}, connection thread: " +
              Thread.getAllStackTraces().entries.filter { it.key.name.startsWith("vnc-127") }
                .joinToString { (t, st) -> "${t.state} " + st.take(14).joinToString(" < ") }
          )
          compose.waitForIdle()
          Thread.sleep(20)
        }
        assertEquals("127.0.0.1", RemoteHosts.all.value.single().host)
        compose.onRoot().captureRoboImage("build/screenshots/remote_desktop.png")

        // The 4x2 screen fills the view's width: a tap in the middle lands near (2, 1)
        compose.onNodeWithTag("remote_screen").performTouchInput { click(center) }
        compose.waitForIdle()
        val events = List(3) { i ->
          server.pointers.poll(10, TimeUnit.SECONDS) ?: run {
            // Tell a gesture that never fired apart from input that never left
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val ran = java.util.concurrent.CountDownLatch(1)
            RemoteDesktops.session.send { ran.countDown(); pointer(1, 1, 0) }
            val sent = ran.await(5, TimeUnit.SECONDS)
            val direct = server.pointers.poll(5, TimeUnit.SECONDS)
            throw AssertionError(
              "pointer event $i never reached the server: state=${RemoteDesktops.session.state}, " +
                "connected=${RemoteDesktops.session.client != null}, input thread ran=$sent, " +
                "direct send arrived=${direct != null}, server stage=${server.stage}, connection thread: " +
                Thread.getAllStackTraces().entries.filter { it.key.name.startsWith("vnc-127") }
                  .joinToString { (t, st) -> "${t.state} " + st.take(12).joinToString(" < ") }
            )
          }
        }
        assertEquals(listOf(0, 1, 0), events.map { it.first })
        assertTrue(events.all { it.second in 1..2 && it.third in 0..1 })

        compose.onNodeWithTag("remote_disconnect").performClick()
        waitFor("remote_connect")
    }
}
