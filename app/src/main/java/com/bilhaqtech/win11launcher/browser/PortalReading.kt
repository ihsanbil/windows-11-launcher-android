package com.bilhaqtech.win11launcher.browser

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import org.json.JSONTokener
import java.util.Locale

// ---------------------------------------------------------------------------------------------
// Page scripts
// ---------------------------------------------------------------------------------------------

object ReadingScripts {
    /** Finds the main text of the page and returns it as JSON: {title, blocks: [{k: h|p|li|q, t}]}. */
    const val EXTRACT = """(function(){
  var root=document.querySelector('article')||document.querySelector('main')||document.querySelector('[role=main]');
  if(!root){var best=null,most=0;document.querySelectorAll('div,section').forEach(function(d){
    var n=0;for(var i=0;i<d.children.length;i++){if(d.children[i].tagName=='P')n+=d.children[i].innerText.length;}
    if(n>most){most=n;best=d;}});root=best||document.body;}
  var skip='nav,footer,aside,form,noscript,[aria-hidden=true],[hidden]';var out=[];
  root.querySelectorAll('h1,h2,h3,h4,p,li,blockquote,pre').forEach(function(e){
    if(out.length>=600||e.closest(skip))return;
    if(e.parentElement&&e.parentElement.closest('li,blockquote'))return;
    var t=(e.innerText||'').replace(/\s+/g,' ').trim();if(!t)return;
    var k=/^H/.test(e.tagName)?'h':e.tagName=='LI'?'li':e.tagName=='BLOCKQUOTE'?'q':'p';
    out.push({k:k,t:t});});
  return JSON.stringify({title:(document.title||'').trim(),blocks:out});})();"""

    const val FOCUS_ON = """(function(){if(document.getElementById('w11-focus'))return;
  var s=document.createElement('style');s.id='w11-focus';
  s.textContent='*:focus,*:focus-visible{outline:3px solid #4CC2FF !important;outline-offset:2px !important;}';
  (document.head||document.documentElement).appendChild(s);})();"""

    const val FOCUS_OFF = """(function(){var s=document.getElementById('w11-focus');if(s)s.remove();})();"""
}

/** The readable part of a page, as reading mode shows and reads it. */
data class ReadableArticle(val title: String, val blocks: List<Block>) {
    enum class Kind { HEADING, PARAGRAPH, ITEM, QUOTE }
    data class Block(val kind: Kind, val text: String)

    companion object {
        /** [raw] is what evaluateJavascript hands back: the JSON text, itself quoted as a JSON string. */
        fun parse(raw: String?): ReadableArticle? = runCatching {
            val json = JSONTokener(raw ?: return null).nextValue() as? String ?: return null
            val o = JSONObject(json)
            val arr = o.optJSONArray("blocks")
            val blocks = (0 until (arr?.length() ?: 0)).mapNotNull { i ->
                val b = arr!!.optJSONObject(i) ?: return@mapNotNull null
                val text = b.optString("t").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val kind = when (b.optString("k")) {
                    "h" -> Kind.HEADING
                    "li" -> Kind.ITEM
                    "q" -> Kind.QUOTE
                    else -> Kind.PARAGRAPH
                }
                Block(kind, text)
            }
            ReadableArticle(o.optString("title"), blocks)
        }.getOrNull()
    }
}

// ---------------------------------------------------------------------------------------------
// Read aloud (Android text-to-speech)
// ---------------------------------------------------------------------------------------------

/** Reads blocks of text aloud one after another and tells which one is being spoken. */
class ReadAloud(context: Context) {
    /** null while the voice engine starts, false when the device has none. */
    var ready by mutableStateOf<Boolean?>(null)
        private set
    var speaking by mutableStateOf(false)
        private set
    /** Index of the block being read, or where reading resumes. */
    var current by mutableIntStateOf(0)
        private set
    var rate by mutableFloatStateOf(1f)
    private var count = 0
    private val main = Handler(Looper.getMainLooper())
    private val tts = TextToSpeech(context.applicationContext) { status -> main.post { ready = status == TextToSpeech.SUCCESS } }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) { main.post { id.toIntOrNull()?.let { current = it } } }
            override fun onDone(id: String) {
                main.post { if (id.toIntOrNull() == count - 1) { speaking = false; current = 0 } }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String) { main.post { speaking = false } }
        })
    }

    fun play(texts: List<String>, from: Int = current, locale: Locale? = null) {
        if (ready != true || texts.isEmpty()) return
        count = texts.size
        val start = from.coerceIn(0, texts.lastIndex)
        locale?.let { runCatching { tts.language = it } }
        tts.setSpeechRate(rate)
        for (i in start until texts.size) {
            tts.speak(texts[i], if (i == start) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, i.toString())
        }
        current = start
        speaking = true
    }

    /** Stops where it is; play() carries on from the same block. */
    fun pause() {
        tts.stop()
        speaking = false
    }

    fun stop() {
        pause()
        current = 0
    }

    fun release() {
        tts.stop()
        tts.shutdown()
    }
}

// ---------------------------------------------------------------------------------------------
// Texts
// ---------------------------------------------------------------------------------------------

class A11yStrings(
    val accessibility: String,
    val readingMode: String,
    val pageZoom: String,
    val pageZoomHint: String,
    val minFont: String,
    val minFontHint: String,
    val off: String,
    val focusHighlight: String,
    val focusHighlightHint: String,
    val openReadingMode: String,
    val androidAccessibility: String,
    val androidAccessibilityHint: String,
    val readingUnavailable: String,
    val readingLoading: String,
    val readAloud: String,
    val pause: String,
    val stop: String,
    val speed: String,
    val smallerText: String,
    val largerText: String,
    val voiceUnavailable: String,
)

private val EnglishA11y = A11yStrings(
    accessibility = "Accessibility",
    readingMode = "Reading mode",
    pageZoom = "Page zoom",
    pageZoomHint = "New tabs open at this size. Ctrl + scroll still zooms one tab.",
    minFont = "Minimum font size",
    minFontHint = "Text on pages is never drawn smaller than this.",
    off = "Off",
    focusHighlight = "Highlight the focused item",
    focusHighlightHint = "Shows a ring around the link or button the keyboard is on.",
    openReadingMode = "Open reading mode",
    androidAccessibility = "Android accessibility settings",
    androidAccessibilityHint = "TalkBack, magnification, color correction and captions are set up by Android.",
    readingUnavailable = "Reading mode can't find the main text of this page.",
    readingLoading = "Reading the page",
    readAloud = "Read aloud",
    pause = "Pause",
    stop = "Stop",
    speed = "Speed",
    smallerText = "Smaller text",
    largerText = "Larger text",
    voiceUnavailable = "No text-to-speech voice is installed on this device.",
)

private val IndonesianA11y = A11yStrings(
    accessibility = "Aksesibilitas",
    readingMode = "Mode baca",
    pageZoom = "Zoom halaman",
    pageZoomHint = "Tab baru dibuka dengan ukuran ini. Ctrl + scroll tetap mengubah zoom satu tab.",
    minFont = "Ukuran font minimum",
    minFontHint = "Teks di halaman tidak pernah ditampilkan lebih kecil dari ini.",
    off = "Mati",
    focusHighlight = "Sorot item yang difokuskan",
    focusHighlightHint = "Menampilkan bingkai di sekitar tautan atau tombol yang dipilih dengan keyboard.",
    openReadingMode = "Buka mode baca",
    androidAccessibility = "Pengaturan aksesibilitas Android",
    androidAccessibilityHint = "TalkBack, pembesaran, koreksi warna, dan teks otomatis diatur oleh Android.",
    readingUnavailable = "Mode baca tidak menemukan teks utama di halaman ini.",
    readingLoading = "Membaca halaman",
    readAloud = "Baca nyaring",
    pause = "Jeda",
    stop = "Berhenti",
    speed = "Kecepatan",
    smallerText = "Perkecil teks",
    largerText = "Perbesar teks",
    voiceUnavailable = "Tidak ada suara text-to-speech yang terpasang di perangkat ini.",
)

fun a11yStrings(strings: BrowserStrings): A11yStrings = if (strings.langCode == "id") IndonesianA11y else EnglishA11y

private val Primary = Color(0xFFFFFFFF)
private val Secondary = Color(0xFFCFCFCF)
private val Dim = Color(0xFF9D9D9D)
private val Blue = Color(0xFF4CC2FF)
private val Field = Color(0xFF1D1D1D)
private val FieldEdge = Color(0xFF3B3B3B)

@Composable
private fun Chip(label: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.height(28.dp).clip(RoundedCornerShape(14.dp))
            .background(if (on) Blue else Field)
            .border(1.dp, if (on) Blue else FieldEdge, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).testTag(tag).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (on) Color.Black else Secondary, fontSize = 12.sp) }
}

@Composable
private fun SectionTitle(title: String, hint: String) {
    Text(title, color = Primary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    Text(hint, color = Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
}

// ---------------------------------------------------------------------------------------------
// Accessibility panel
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccessibilityPanel(session: BrowserSession, strings: BrowserStrings, onReadingMode: () -> Unit) {
    val a = a11yStrings(strings)
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("a11y_panel")) {
        SectionTitle(a.pageZoom, a.pageZoomHint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(75, 90, 100, 110, 125, 150, 175, 200).forEach { z ->
                Chip("$z%", session.settings.defaultZoom == z, "a11y_zoom_$z") { session.setDefaultZoom(z) }
            }
        }
        HorizontalDivider(color = Color(0x14FFFFFF), modifier = Modifier.padding(vertical = 14.dp))
        SectionTitle(a.minFont, a.minFontHint)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0, 10, 12, 14, 18, 24).forEach { f ->
                Chip(if (f == 0) a.off else "$f px", session.settings.minFontSize == f, "a11y_font_$f") { session.setMinFontSize(f) }
            }
        }
        HorizontalDivider(color = Color(0x14FFFFFF), modifier = Modifier.padding(vertical = 14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { SectionTitle(a.focusHighlight, a.focusHighlightHint) }
            Switch(
                checked = session.settings.focusHighlight,
                onCheckedChange = { session.setFocusHighlight(it) },
                colors = SwitchDefaults.colors(checkedTrackColor = Blue, checkedThumbColor = Color.Black),
                modifier = Modifier.testTag("a11y_focus"),
            )
        }
        HorizontalDivider(color = Color(0x14FFFFFF), modifier = Modifier.padding(vertical = 14.dp))
        LinkRow(Icons.AutoMirrored.Outlined.MenuBook, a.openReadingMode, null, "a11y_reading", onReadingMode)
        Spacer(Modifier.height(6.dp))
        LinkRow(Icons.AutoMirrored.Outlined.OpenInNew, a.androidAccessibility, a.androidAccessibilityHint, "a11y_android") {
            runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

@Composable
private fun LinkRow(icon: ImageVector, title: String, hint: String?, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).testTag(tag).padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Blue, modifier = Modifier.size(18.dp))
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, color = Primary, fontSize = 13.sp)
            if (hint != null) Text(hint, color = Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Reading mode panel
// ---------------------------------------------------------------------------------------------

@Composable
fun ReadingModePanel(session: BrowserSession, tab: BrowserTab, strings: BrowserStrings) {
    val a = a11yStrings(strings)
    val context = LocalContext.current
    val reader = remember { ReadAloud(context) }
    DisposableEffect(reader) { onDispose { reader.release() } }
    var article by remember { mutableStateOf<ReadableArticle?>(null) }
    var loading by remember { mutableStateOf(true) }
    var textSize by remember { mutableIntStateOf(16) }
    // Read the page again when it changes or finishes loading
    LaunchedEffect(tab.id, tab.url, tab.isLoading) {
        reader.stop()
        loading = true
        session.readPage(tab) { article = it; loading = false }
    }
    val blocks = article?.blocks.orEmpty()
    val list = rememberLazyListState()
    LaunchedEffect(reader.current, reader.speaking) {
        if (reader.speaking && reader.current < blocks.size) list.animateScrollToItem(reader.current + 1)
    }
    Column(Modifier.fillMaxSize().testTag("reading_panel")) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val canPlay = reader.ready == true && blocks.isNotEmpty()
            RoundButton(
                if (reader.speaking) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                if (reader.speaking) a.pause else a.readAloud, canPlay, "reading_play", filled = true,
            ) {
                if (reader.speaking) reader.pause()
                else reader.play(blocks.map { it.text }, locale = tab.pageLanguage.takeIf { it.isNotBlank() }?.let(Locale::forLanguageTag))
            }
            RoundButton(Icons.Outlined.Stop, a.stop, reader.speaking || reader.current > 0, "reading_stop") { reader.stop() }
            Text(
                "${a.speed} ${reader.rate}x",
                color = Secondary, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Field)
                    .clickable {
                        val rates = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
                        reader.rate = rates[(rates.indexOf(reader.rate) + 1) % rates.size]
                        if (reader.speaking) reader.play(blocks.map { it.text }, reader.current)
                    }
                    .testTag("reading_speed").padding(horizontal = 10.dp, vertical = 5.dp),
            )
            Spacer(Modifier.weight(1f))
            RoundButton(Icons.Outlined.TextDecrease, a.smallerText, textSize > 12, "reading_smaller") { textSize -= 2 }
            RoundButton(Icons.Outlined.TextIncrease, a.largerText, textSize < 30, "reading_larger") { textSize += 2 }
        }
        HorizontalDivider(color = Color(0x14FFFFFF))
        if (reader.ready == false) Note(a.voiceUnavailable)
        when {
            loading -> Note(a.readingLoading)
            blocks.isEmpty() -> Note(a.readingUnavailable)
            else -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), state = list) {
                item {
                    Text(
                        article?.title.orEmpty(), color = Primary, fontSize = (textSize + 6).sp, fontWeight = FontWeight.SemiBold,
                        lineHeight = (textSize + 12).sp, modifier = Modifier.padding(vertical = 14.dp),
                    )
                }
                itemsIndexed(blocks) { i, b ->
                    val spoken = reader.speaking && reader.current == i
                    Text(
                        if (b.kind == ReadableArticle.Kind.ITEM) "•  ${b.text}" else b.text,
                        color = if (b.kind == ReadableArticle.Kind.QUOTE) Secondary else Primary,
                        fontSize = (if (b.kind == ReadableArticle.Kind.HEADING) textSize + 3 else textSize).sp,
                        fontWeight = if (b.kind == ReadableArticle.Kind.HEADING) FontWeight.SemiBold else FontWeight.Normal,
                        lineHeight = (textSize * 1.6f).sp,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (spoken) Color(0x264CC2FF) else Color.Transparent)
                            // Tap a paragraph to read from there
                            .clickable(enabled = reader.ready == true) { reader.play(blocks.map { it.text }, i) }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) = Text(text, color = Dim, fontSize = 12.sp, modifier = Modifier.padding(16.dp))

@Composable
private fun RoundButton(icon: ImageVector, label: String, enabled: Boolean, tag: String, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).clip(CircleShape)
            .background(if (filled && enabled) Blue else Color(0x14FFFFFF))
            .clickable(enabled = enabled, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, label,
            tint = when { !enabled -> Color(0x55FFFFFF); filled -> Color.Black; else -> Primary },
            modifier = Modifier.size(18.dp),
        )
    }
}
