package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.os.Looper
import java.io.File
import java.net.InetAddress
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.security.auth.x500.X500Principal

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class PhoneLinkTest {
    @get:Rule val compose = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val engines = mutableListOf<PhoneLinkEngine>()

    @Before fun setUp() {
        context.getSharedPreferences("phone_link_paired", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After fun tearDown() = engines.forEach { it.close() }

    private fun engine(name: String, id: String = java.util.UUID.randomUUID().toString().replace("-", "")) =
        PhoneLinkEngine(context, LinkIdentity.create(id, name)).also {
            it.start(ports = 0..0, listenUdp = false)
            engines += it
        }

    /** [from] hears [to] announce itself and connects to it. */
    private fun hear(from: PhoneLinkEngine, to: PhoneLinkEngine) =
        from.onAnnouncement(LinkPacket("kdeconnect.identity", to.identityBody()).serialize(), InetAddress.getLoopbackAddress())

    private fun until(what: String, check: () -> Boolean) {
        val end = System.currentTimeMillis() + 8000
        while (!check()) {
            if (System.currentTimeMillis() > end) throw AssertionError("Timed out waiting for $what")
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    @Test fun certificate_is_self_signed_for_the_device_id() {
        val identity = LinkIdentity.create("abc123def456abc123def456abc123de", "Tab")
        val cert = identity.certificate
        assertEquals(X500Principal("OU=Kde connect, O=KDE, CN=abc123def456abc123def456abc123de"), cert.subjectX500Principal)
        assertEquals(cert.subjectX500Principal, cert.issuerX500Principal)
        cert.verify(cert.publicKey)
        cert.checkValidity()
        val packet = LinkPacket.parse(LinkPacket("kdeconnect.share.request", payloadSize = 5, payloadPort = 1739).serialize())!!
        assertEquals(1739, packet.payloadPort)
        assertEquals(5L, packet.payloadSize)
    }

    @Test fun pair_share_and_unpair_over_tls() {
        val tablet = engine("Tablet")
        val phone = engine("Phone")
        hear(phone, tablet)
        until("link") { tablet.devices.value[phone.identity.deviceId]?.connected == true && phone.devices.value[tablet.identity.deviceId]?.connected == true }
        val phoneId = phone.identity.deviceId
        val tabletId = tablet.identity.deviceId
        assertEquals("Phone", tablet.devices.value[phoneId]?.name)

        // Nothing but pairing before the devices are paired
        phone.ping(tabletId)
        phone.requestPair(tabletId)
        until("pair request") { tablet.devices.value[phoneId]?.incomingPair == true }
        tablet.answerPair(phoneId, true)
        until("paired") { phone.devices.value[tabletId]?.paired == true }
        assertTrue(tablet.devices.value[phoneId]!!.paired)

        val clips = LinkedBlockingQueue<String>()
        tablet.onClipboard = { clips.put(it) }
        phone.shareClipboard("halo dari ponsel")
        assertEquals("halo dari ponsel", clips.poll(5, TimeUnit.SECONDS))

        tablet.ping(phoneId)
        until("ping") { phone.events.value.any { it is LinkEvent.Ping } }

        // A file from the tablet lands in the phone's downloads
        val inbox = File(context.cacheDir, "inbox").apply { deleteRecursively(); mkdirs() }
        phone.downloads = inbox
        val bytes = ByteArray(200_000) { (it % 251).toByte() }
        assertTrue(tablet.sendFile(phoneId, "foto.jpg", bytes.size.toLong()) { bytes.inputStream() })
        until("file") { phone.events.value.any { it is LinkEvent.FileReceived } }
        val got = (phone.events.value.first { it is LinkEvent.FileReceived } as LinkEvent.FileReceived).file
        assertEquals("foto.jpg", got.name)
        assertTrue(got.readBytes().contentEquals(bytes))

        tablet.unpair(phoneId)
        until("unpaired") { phone.devices.value[tabletId]?.paired == false }
        assertFalse(tablet.devices.value[phoneId]!!.paired)
    }

    @Test fun a_different_certificate_with_a_paired_id_is_turned_away() {
        val tablet = engine("Tablet")
        val phone = engine("Phone")
        hear(phone, tablet)
        until("link") { phone.devices.value[tablet.identity.deviceId]?.connected == true }
        phone.requestPair(tablet.identity.deviceId)
        until("request") { tablet.devices.value[phone.identity.deviceId]?.incomingPair == true }
        tablet.answerPair(phone.identity.deviceId, true)
        until("paired") { phone.devices.value[tablet.identity.deviceId]?.paired == true }
        phone.close()
        until("gone") { tablet.devices.value[phone.identity.deviceId]?.connected == false }

        // Someone else claiming the phone's id
        val impostor = engine("Phone", id = phone.identity.deviceId)
        hear(impostor, tablet)
        Thread.sleep(500)
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(tablet.devices.value[phone.identity.deviceId]!!.connected)
    }

    @Test fun window_shows_a_pair_request_and_accepts_it() {
        val tablet = engine("Tablet")
        val phone = engine("Pixel")
        compose.setContent {
            Win11Theme { Box(Modifier.fillMaxSize().background(Color(0xFF1E263E))) { PhoneLinkPane(tablet) } }
        }
        hear(phone, tablet)
        until("link") { phone.devices.value[tablet.identity.deviceId]?.connected == true }
        phone.requestPair(tablet.identity.deviceId)
        try {
            compose.waitUntil(8000) { compose.onAllNodesWithTag("link_accept").fetchSemanticsNodes().isNotEmpty() }
        } catch (e: Throwable) {
            throw AssertionError("no Accept button; the tablet sees ${tablet.devices.value.values}", e)
        }
        compose.onRoot().captureRoboImage("build/screenshots/phone_link_pair.png")
        compose.onNodeWithTag("link_accept").performClick()
        until("paired") { phone.devices.value[tablet.identity.deviceId]?.paired == true }
        try {
            compose.waitUntil(8000) { compose.onAllNodesWithTag("link_ring").fetchSemanticsNodes().isNotEmpty() }
        } catch (e: Throwable) {
            val tags = compose.onAllNodesWithTag("link_accept").fetchSemanticsNodes().size to
                compose.onAllNodesWithTag("link_pair").fetchSemanticsNodes().size
            throw AssertionError("no Ring button; the tablet sees ${tablet.devices.value.values}, accept/pair buttons=$tags", e)
        }
        compose.onRoot().captureRoboImage("build/screenshots/phone_link_paired.png")
    }
}
