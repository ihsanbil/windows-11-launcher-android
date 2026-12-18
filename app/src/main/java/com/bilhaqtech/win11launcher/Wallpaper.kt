package com.bilhaqtech.win11launcher

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * Draws the wallpaper as if the screen were [width] x [height] px. Spotlight shows [photo] filling the
 * screen; until the first one has been downloaded it shows the dark bloom.
 */
fun DrawScope.drawWallpaper(theme: WallpaperTheme, width: Float, height: Float, photo: ImageBitmap? = null) {
    // Nothing to paint, and a gradient with a zero radius would crash (a surface not laid out yet)
    if (width < 1f || height < 1f) return
    val maxDim = maxOf(width, height)
    when (theme) {
        WallpaperTheme.SPOTLIGHT -> if (photo != null) {
            // Centre crop, like "Fill" in Windows
            val scale = maxOf(width / photo.width, height / photo.height)
            val w = photo.width * scale
            val h = photo.height * scale
            drawImage(
                photo,
                dstOffset = IntOffset(((width - w) / 2).roundToInt(), ((height - h) / 2).roundToInt()),
                dstSize = IntSize(w.roundToInt(), h.roundToInt()),
            )
        } else drawWallpaper(WallpaperTheme.BLOOM_DARK, width, height)
        WallpaperTheme.BLOOM_DARK -> {
            // Windows 11 signature dark radial bloom
            drawRect(
                size = Size(width, height),
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF2A4280), Color(0xFF101832), Color(0xFF060914)),
                    center = Offset(width * 0.5f, height * 0.4f),
                    radius = maxDim * 0.95f
                )
            )

            // Background bloom ribbons
            val ribbon1 = Path().apply {
                moveTo(width * 0.1f, height * 0.9f)
                cubicTo(width * 0.25f, height * 0.35f, width * 0.7f, height * 0.4f, width * 0.9f, height * 0.85f)
                cubicTo(width * 0.95f, height * 0.95f, width * 0.65f, height * 1.0f, width * 0.2f, height * 1.0f)
                close()
            }
            drawPath(
                path = ribbon1,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x5500A2ED), Color(0x187B52F9)),
                    start = Offset(width * 0.3f, height * 0.4f),
                    end = Offset(width * 0.8f, height * 0.9f)
                )
            )

            val ribbon2 = Path().apply {
                moveTo(width * 0.25f, height * 0.82f)
                cubicTo(width * 0.45f, height * 0.42f, width * 0.8f, height * 0.35f, width * 0.95f, height * 0.65f)
                cubicTo(width * 1.0f, height * 0.8f, width * 0.85f, height * 0.95f, width * 0.4f, height * 0.95f)
                close()
            }
            drawPath(
                path = ribbon2,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x3A8F4DFF), Color(0x0CC0392B)),
                    start = Offset(width * 0.4f, height * 0.45f),
                    end = Offset(width * 0.9f, height * 0.85f)
                )
            )
        }
        WallpaperTheme.BLOOM_LIGHT -> {
            // Windows 11 light blue backdrop
            drawRect(
                size = Size(width, height),
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFD9E9FC), Color(0xFFC7DCF8), Color(0xFFAEC6E8)),
                    center = Offset(width * 0.6f, height * 0.3f),
                    radius = maxDim * 1.05f
                )
            )

            val lightRibbon = Path().apply {
                moveTo(width * 0.15f, height * 0.95f)
                cubicTo(width * 0.35f, height * 0.45f, width * 0.75f, height * 0.4f, width * 0.9f, height * 0.75f)
                cubicTo(width * 0.95f, height * 0.85f, width * 0.78f, height * 0.95f, width * 0.35f, height * 0.95f)
                close()
            }
            drawPath(
                path = lightRibbon,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x6A91D3FF), Color(0x2A6258E2)),
                    start = Offset(width * 0.3f, height * 0.45f),
                    end = Offset(width * 0.85f, height * 0.85f)
                )
            )
        }
        WallpaperTheme.GLOW_PURPLE -> {
            // Vibrant Aurora Glow Purple
            drawRect(
                size = Size(width, height),
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF5A2578), Color(0xFF1B082E), Color(0xFF0B0314)),
                    center = Offset(width * 0.5f, height * 0.35f),
                    radius = maxDim * 1.0f
                )
            )

            val purpleRibbon = Path().apply {
                moveTo(0f, height * 0.65f)
                cubicTo(width * 0.4f, height * 0.25f, width * 0.7f, height * 0.85f, width, height * 0.55f)
                lineTo(width, height)
                lineTo(0f, height)
                close()
            }
            drawPath(
                path = purpleRibbon,
                brush = Brush.verticalGradient(listOf(Color(0x4AE841B8), Color(0x133742FA)))
            )
        }
        WallpaperTheme.DUNE -> drawDunes(width, height)
        WallpaperTheme.WAVES_EMERALD -> {
            // Calm Forest Emerald
            drawRect(
                size = Size(width, height),
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF194236), Color(0xFF091C17), Color(0xFF030A08)),
                    center = Offset(width * 0.4f, height * 0.3f),
                    radius = maxDim * 0.9f
                )
            )

            val greenRibbon = Path().apply {
                moveTo(0f, height * 0.7f)
                cubicTo(width * 0.3f, height * 0.4f, width * 0.65f, height * 0.9f, width, height * 0.45f)
                lineTo(width, height)
                lineTo(0f, height)
                close()
            }
            drawPath(
                path = greenRibbon,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x444CD137), Color(0x0E0097E6)),
                    start = Offset(0f, height * 0.5f),
                    end = Offset(width, height)
                )
            )
        }
    }
}

@Composable
fun DesktopWallpaper(theme: WallpaperTheme) {
    val photo by Spotlight.image.collectAsState()
    Canvas(modifier = Modifier.fillMaxSize()) { drawWallpaper(theme, size.width, size.height, photo) }
}

/**
 * What acrylic surfaces show through: the wallpaper as laid out on the whole screen ([size] in px).
 * [enabled] follows "Transparency effects" in Settings.
 */
class Backdrop(val theme: WallpaperTheme, val size: Size, val enabled: Boolean, val photo: ImageBitmap? = null)

val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * Acrylic and Mica: the wallpaper right behind the surface, blurred, under a [tint]. Falls back to the
 * tint alone, nearly opaque, when transparency is off or blur is not available (before Android 12).
 * Put it after the clip so the blur follows the surface's shape. An inactive surface (an unfocused
 * window, as on Windows) is drawn solid, which also spares the blur.
 */
fun Modifier.acrylic(tint: Color, active: Boolean = true, blurRadius: Float = 90f): Modifier = composed {
    val backdrop = LocalBackdrop.current
    if (!active || backdrop == null || !backdrop.enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return@composed drawBehind { drawRect(tint.copy(alpha = maxOf(tint.alpha, 0.96f))) }
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Set once: assigning an effect invalidates the layer, so doing it while drawing would redraw forever
    val layer = rememberGraphicsLayer().apply {
        if (renderEffect == null) renderEffect = BlurEffect(blurRadius, blurRadius, TileMode.Clamp)
    }
    onGloballyPositioned { origin = it.positionInRoot() }.drawBehind {
        layer.record {
            translate(-origin.x, -origin.y) { drawWallpaper(backdrop.theme, backdrop.size.width, backdrop.size.height, backdrop.photo) }
        }
        // The blur reaches past the layer's edges: keep it on the surface, or the wallpaper paints over
        // whatever is next to it (it covered the windows above the taskbar)
        clipRect { drawLayer(layer) }
        drawRect(tint)
    }
}

/** Personalization > Colors: the accent every highlight uses and "Transparency effects". */
class AppearanceState(accent: Color, transparency: Boolean) {
    var accent by mutableStateOf(accent)
    var transparency by mutableStateOf(transparency)
}

val LocalAppearance = staticCompositionLocalOf { AppearanceState(Appearance.accents.first(), true) }

object Appearance {
    val accents = listOf(
        0xFF4CC2FF, 0xFF3DD6C4, 0xFF6CCB5F, 0xFFFFC83D, 0xFFFF9F5A, 0xFFFF7A85, 0xFFFF8CD9, 0xFFB794FF,
    ).map(::Color)

    /** The accent of the launcher being drawn. */
    val accent: Color
        @Composable @ReadOnlyComposable get() = LocalAppearance.current.accent
}

/** Dunes at dusk: a warm sky over overlapping sand ridges in violet and amber, drawn on the device. */
private fun DrawScope.drawDunes(width: Float, height: Float) {
    drawRect(
        size = Size(width, height),
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF1B1F4A), Color(0xFF5B3A7A), Color(0xFFE08A6A), Color(0xFFF6C38E)),
            startY = 0f, endY = height * 0.7f
        )
    )
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0x99FFE2B8), Color(0x00FFE2B8)), center = Offset(width * 0.68f, height * 0.5f), radius = height * 0.35f),
        radius = height * 0.35f, center = Offset(width * 0.68f, height * 0.5f)
    )
    val ridges = listOf(
        Triple(0.52f, Color(0xFFB0577A), Color(0xFF7A3C6E)),
        Triple(0.62f, Color(0xFF8A3F72), Color(0xFF4E2A5E)),
        Triple(0.74f, Color(0xFF5A2D63), Color(0xFF2B1A44)),
        Triple(0.86f, Color(0xFF2F1C48), Color(0xFF140E26)),
    )
    ridges.forEachIndexed { i, (top, light, dark) ->
        val y = height * top
        val path = Path().apply {
            moveTo(0f, y + height * 0.06f)
            cubicTo(width * 0.25f, y - height * (0.08f - i * 0.01f), width * 0.45f, y + height * 0.07f, width * (0.62f + i * 0.04f), y)
            cubicTo(width * 0.8f, y - height * 0.05f, width * 0.9f, y + height * 0.03f, width, y - height * 0.02f)
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        drawPath(path, Brush.verticalGradient(listOf(light, dark), startY = y - height * 0.08f, endY = height))
    }
}
