package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** An in-memory share: paths map to contents, folders map to null. */
private class FakeShare : RemoteFolder {
    val items = linkedMapOf<String, String?>("Docs" to null, "Docs\\plan.txt" to "plan", "photo.jpg" to "jpg")
    @Volatile var closed = false
    override fun list(path: String) = synchronized(items) {
        items.keys
            .filter { NetworkAddress.parent(it) == path }
            .map { RemoteEntry(it.substringAfterLast('\\'), it, items[it] == null, items[it]?.length?.toLong() ?: 0, 0) }
            .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }
    override fun download(path: String, to: File) = to.writeText(items[path]!!)
    override fun upload(from: File, path: String) { synchronized(items) { items[path] = from.readText() } }
    override fun mkdir(path: String) { synchronized(items) { items[path] = null } }
    override fun delete(entry: RemoteEntry) {
        synchronized(items) { items.keys.removeAll { it == entry.path || it.startsWith(entry.path + "\\") } }
    }
    override fun close() { closed = true }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class NetworkSharesTest {
    @get:Rule val compose = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val share = FakeShare()
    private val opened = mutableListOf<Pair<NetworkLocation, String>>()

    @Before fun setUp() {
        context.getSharedPreferences("network_locations", Context.MODE_PRIVATE).edit().clear().commit()
        NetworkLocations.load(context)
    }

    @After fun tearDown() {
        ExplorerClipboard.files = emptyList()
    }

    @Test fun addresses_read_like_windows() {
        assertEquals(Triple("192.168.1.10", "Users", ""), NetworkAddress.parse("\\\\192.168.1.10\\Users"))
        assertEquals(Triple("nas", "media", "Movies\\2024"), NetworkAddress.parse("smb://nas/media/Movies/2024"))
        assertEquals(Triple("pc", "share", ""), NetworkAddress.parse("  //pc/share/ "))
        assertNull(NetworkAddress.parse("\\\\pc"))
        assertNull(NetworkAddress.parse(""))
        assertEquals("a\\b", NetworkAddress.join("a", "b"))
        assertEquals("b", NetworkAddress.join("", "b"))
        assertEquals("a", NetworkAddress.parent("a\\b"))
        assertEquals("", NetworkAddress.parent("a"))
    }

    @Test fun locations_are_kept_between_launches() {
        val loc = NetworkLocation(host = "pc", share = "Users", user = "budi", domain = "HOME")
        NetworkLocations.add(context, loc, null)
        NetworkLocations.load(context)
        assertEquals(listOf(loc), NetworkLocations.all.value)
        assertNull(NetworkLocations.savedPassword(context, loc))
        NetworkLocations.remove(context, loc)
        NetworkLocations.load(context)
        assertTrue(NetworkLocations.all.value.isEmpty())
    }

    private fun show() {
        compose.setContent {
            Win11Theme {
                CompositionLocalProvider(LocalShareOpener provides { loc, pw -> opened += loc to pw; share }) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF1C1C1C))) { FileExplorerWindow(ExplorerState()) }
                }
            }
        }
    }

    private fun waitFor(tag: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun add_a_share_browse_it_and_copy_into_it() {
        show()
        compose.onNodeWithTag("explorer_nav_network").performClick()
        compose.onNodeWithTag("network_add").performClick()
        compose.onNodeWithTag("network_address_field").performTextInput("\\\\192.168.1.10\\Users")
        compose.onNodeWithTag("network_connect").performClick()
        waitFor("network_entry_Docs")
        assertEquals("192.168.1.10", opened.single().first.host)
        assertEquals("", opened.single().first.user)
        assertEquals(1, NetworkLocations.all.value.size)
        compose.onRoot().captureRoboImage("build/screenshots/network_share.png")

        compose.onNodeWithTag("network_entry_Docs").performClick()
        waitFor("network_entry_plan.txt")
        compose.onNodeWithTag("network_address").assertIsDisplayed()

        // Paste a file from the tablet into the share
        val local = File(context.cacheDir, "song.mp3").apply { writeText("mp3") }
        ExplorerClipboard.files = listOf(local)
        compose.onNodeWithTag("network_paste").performClick()
        waitFor("network_entry_song.mp3")
        assertEquals("mp3", share.items["Docs\\song.mp3"])

        compose.onNodeWithTag("network_new_folder").performClick()
        waitFor("network_entry_New folder")
        assertTrue(share.items.containsKey("Docs\\New folder"))

        compose.onNodeWithTag("network_delete_plan.txt").performClick()
        compose.onNodeWithTag("network_delete_confirm").performClick()
        compose.waitUntil(5_000) { !share.items.containsKey("Docs\\plan.txt") }

        compose.onNodeWithTag("network_up").performClick()
        waitFor("network_entry_photo.jpg")
        compose.onNodeWithTag("network_disconnect").performClick()
        waitFor("network_location_0")
        compose.waitUntil(5_000) { share.closed }
    }

    @Test fun signed_in_share_asks_for_the_password_when_not_kept() {
        NetworkLocations.add(context, NetworkLocation(host = "nas", share = "media", user = "budi"), null)
        show()
        compose.onNodeWithTag("explorer_nav_network").performClick()
        compose.onNodeWithTag("network_location_0").performClick()
        compose.onNodeWithTag("network_password_field").performTextInput("rahasia")
        compose.onNodeWithTag("network_connect").performClick()
        waitFor("network_entry_photo.jpg")
        assertEquals("rahasia", opened.single().second)
        assertEquals("budi", opened.single().first.user)
    }
}
