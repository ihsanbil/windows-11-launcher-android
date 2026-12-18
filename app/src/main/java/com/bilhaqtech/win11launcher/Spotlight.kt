package com.bilhaqtech.win11launcher

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Today's picture: what it shows, who made it and where to read more. */
data class SpotlightInfo(
    val day: String,
    val title: String,
    val credit: String,
    val pageUrl: String,
)

/** A candidate from the daily feed, before it is downloaded. */
data class SpotlightPick(val info: SpotlightInfo, val imageUrl: String, val width: Int, val height: Int)

/**
 * Windows Spotlight: a new desktop and lock screen picture every day. Pictures come from Wikimedia
 * Commons' Picture of the Day, which is freely licensed and credits its author. Only landscape ones
 * are used; on a portrait day the last landscape picture of the past week is taken instead.
 */
object Spotlight {
    private const val FEED = "https://api.wikimedia.org/feed/v1/wikipedia/en/featured/"
    private const val USER_AGENT = "Win11Launcher/1.0 (Android home screen)"
    private const val LOOK_BACK_DAYS = 7
    private const val IMAGE_FILE = "spotlight.jpg"
    private const val INFO_FILE = "spotlight.json"

    private val _image = MutableStateFlow<ImageBitmap?>(null)
    val image: StateFlow<ImageBitmap?> = _image
    private val _info = MutableStateFlow<SpotlightInfo?>(null)
    val info: StateFlow<SpotlightInfo?> = _info

    private fun dayKey(cal: Calendar) = SimpleDateFormat("yyyy/MM/dd", Locale.US).format(cal.time)

    /** Reads the feed entry of one day; null when it has no picture or the picture is not landscape. */
    fun parse(json: String, day: String): SpotlightPick? = runCatching {
        val image = JSONObject(json).optJSONObject("image") ?: return null
        val full = image.getJSONObject("image")
        val width = full.getInt("width")
        val height = full.getInt("height")
        if (width <= height) return null
        // A wide enough copy for a tablet screen, without downloading a 40-megapixel original
        val url = image.optJSONObject("thumbnail")?.optString("source")
            ?.replace(Regex("/\\d+px-"), "/1920px-")
            ?.takeIf { width > 1920 }
            ?: full.getString("source")
        val title = image.optJSONObject("description")?.optString("text").orEmpty()
            .ifBlank { image.optString("title").removePrefix("File:").substringBeforeLast('.') }
        val artist = image.optJSONObject("artist")?.optString("text").orEmpty()
        val license = image.optJSONObject("license")?.optString("type").orEmpty()
        SpotlightPick(
            info = SpotlightInfo(
                day = day,
                title = title.lines().first().take(160),
                credit = listOf(artist, license).filter { it.isNotBlank() }.joinToString(" · "),
                pageUrl = image.optString("file_page"),
            ),
            imageUrl = url,
            width = width,
            height = height,
        )
    }.getOrNull()

    /** Shows the last downloaded picture, if any (no network). */
    suspend fun load(context: Context, maxWidth: Int) = withContext(Dispatchers.IO) {
        val dir = context.filesDir
        val info = runCatching { File(dir, INFO_FILE).readText() }.getOrNull()?.let { text ->
            runCatching {
                val o = JSONObject(text)
                SpotlightInfo(o.getString("day"), o.optString("title"), o.optString("credit"), o.optString("page"))
            }.getOrNull()
        }
        val bitmap = decode(File(dir, IMAGE_FILE), maxWidth)
        if (bitmap != null) {
            _image.value = bitmap
            _info.value = info
        }
    }

    /**
     * Gets today's picture unless it is already here. Returns false when offline or the feed had nothing
     * usable; the previous picture then stays.
     */
    suspend fun refresh(context: Context, maxWidth: Int, fetch: (String) -> ByteArray = ::download): Boolean =
        withContext(Dispatchers.IO) {
            val today = Calendar.getInstance()
            if (_info.value?.day == dayKey(today) && _image.value != null) return@withContext true
            val pick = (0 until LOOK_BACK_DAYS).firstNotNullOfOrNull { back ->
                val cal = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -back) }
                val day = dayKey(cal)
                runCatching { parse(String(fetch(FEED + day)), day) }.getOrNull()
            } ?: return@withContext false
            val bytes = runCatching { fetch(pick.imageUrl) }.getOrNull() ?: return@withContext false
            val dir = context.filesDir
            // Write to a temporary file first, so a cut download never replaces a good picture
            val tmp = File(dir, "$IMAGE_FILE.tmp").apply { writeBytes(bytes) }
            val bitmap = decode(tmp, maxWidth) ?: return@withContext false.also { tmp.delete() }
            tmp.renameTo(File(dir, IMAGE_FILE))
            // Saved under today's date even when the picture is older, so the feed is asked once a day
            val info = pick.info.copy(day = dayKey(today))
            File(dir, INFO_FILE).writeText(
                JSONObject().put("day", info.day).put("title", info.title).put("credit", info.credit)
                    .put("page", info.pageUrl).toString()
            )
            _image.value = bitmap
            _info.value = info
            true
        }

    /** Decodes at about the screen's width, so a big photo does not take tens of MB of memory. */
    private fun decode(file: File, maxWidth: Int): ImageBitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxWidth) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(file.path, options)?.asImageBitmap()
    }

    private fun download(url: String): ByteArray {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        try {
            check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
            return connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }
}

/**
 * "Learn about this picture" in the desktop's top right corner: what the photo shows, who took it,
 * and a link to its page.
 */
@Composable
fun SpotlightBadge(onLearnMore: (String) -> Unit) {
    val strings = LocalStrings.current
    val info by Spotlight.info.collectAsState()
    var open by remember { mutableStateOf(false) }
    Box(Modifier.desktopArea().padding(12.dp), contentAlignment = Alignment.TopEnd) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .acrylic(Color(0x991B2133).tone)
                    .clickable { open = !open }
                    .testTag("spotlight_badge")
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(strings.aboutThisPicture, color = Color.White, fontSize = 12.sp)
            }
            if (open) Column(
                Modifier
                    .widthIn(max = 320.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .acrylic(Color(0xCC1B2133).tone)
                    .testTag("spotlight_card")
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val current = info
                if (current == null) {
                    Text(strings.spotlightWaiting, color = Color(0xFFB8C2CF).tone, fontSize = 12.sp)
                } else {
                    Text(current.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    if (current.credit.isNotBlank()) Text(current.credit, color = Color(0xFFB8C2CF).tone, fontSize = 11.sp)
                    if (current.pageUrl.isNotBlank()) Text(
                        strings.learnMore,
                        color = Appearance.accent,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clickable { open = false; onLearnMore(current.pageUrl) }
                            .testTag("spotlight_learn_more"),
                    )
                }
            }
        }
    }
}
