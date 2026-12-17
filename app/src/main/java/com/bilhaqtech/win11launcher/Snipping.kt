package com.bilhaqtech.win11launcher

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.annotation.RequiresApi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Snipping Tool (Win+Shift+S): the screen freezes, the user drags a rectangle, and that part is saved to
 * Pictures/Screenshots and copied to the clipboard. Needs the desktop service (Android 11+); without it a
 * full-screen screenshot is taken instead.
 */
object Snipping {
    /** The desktop's language, read from the saved desktop (the service has no Compose locals). */
    fun indonesian(context: Context): Boolean =
        (runCatching { DesktopStore(context).load()?.language }.getOrNull() ?: AppLanguage.fromSystem()) == AppLanguage.INDONESIAN

    fun start(context: Context) {
        val service = WinPowerService.instance
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && service != null) capture(service)
        else Shortcuts.takeScreenshot(context)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun capture(service: AccessibilityService) {
        service.takeScreenshot(
            Display.DEFAULT_DISPLAY, service.mainExecutor,
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    val hardware = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                    val bitmap = hardware?.copy(Bitmap.Config.ARGB_8888, false)
                    hardware?.recycle()
                    result.hardwareBuffer.close()
                    if (bitmap != null) show(service, bitmap) else Shortcuts.takeScreenshot(service)
                }

                override fun onFailure(errorCode: Int) = Shortcuts.takeScreenshot(service)
            }
        )
    }

    private fun show(service: AccessibilityService, shot: Bitmap) {
        val wm = service.getSystemService(WindowManager::class.java) ?: return
        val view = SnipView(service, shot)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        view.onDone = { area ->
            runCatching { wm.removeView(view) }
            if (area != null) save(service, Bitmap.createBitmap(shot, area.left, area.top, area.width(), area.height()))
            shot.recycle()
        }
        runCatching { wm.addView(view, params) }.onFailure { shot.recycle() }
        view.requestFocus()
    }

    /** The part of the screen between two touch points, inside the screenshot; null when it is too small. */
    fun selection(x0: Float, y0: Float, x1: Float, y1: Float, width: Int, height: Int, minSize: Int = 8): Rect? {
        val r = Rect(
            min(x0, x1).toInt().coerceIn(0, width), min(y0, y1).toInt().coerceIn(0, height),
            max(x0, x1).toInt().coerceIn(0, width), max(y0, y1).toInt().coerceIn(0, height)
        )
        return r.takeIf { it.width() >= minSize && it.height() >= minSize }
    }

    private fun save(context: Context, snip: Bitmap) {
        val indonesian = Snipping.indonesian(context)
        val name = "Snip_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.png"
        val uri = runCatching { writeToPictures(context, snip, name) }.getOrNull()
        snip.recycle()
        if (uri == null) {
            Toast.makeText(context, if (indonesian) "Cuplikan gagal disimpan" else "Couldn't save the snip", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            context.getSystemService(ClipboardManager::class.java)
                ?.setPrimaryClip(ClipData.newUri(context.contentResolver, name, uri))
        }
        Toast.makeText(
            context,
            if (indonesian) "Cuplikan disimpan ke Gambar/Screenshots dan disalin" else "Snip saved to Pictures/Screenshots and copied",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun writeToPictures(context: Context, bitmap: Bitmap, name: String): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Screenshots")
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        val ok = resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } == true
        if (!ok) resolver.delete(uri, null, null)
        return uri.takeIf { ok }
    }
}

/** The frozen screen with the rectangle being dragged; a tap or Esc cancels. */
@SuppressLint("ViewConstructor")
private class SnipView(context: Context, private val shot: Bitmap) : View(context) {
    var onDone: (Rect?) -> Unit = {}

    private var start: Pair<Float, Float>? = null
    private var area: RectF? = null
    private val dim = Paint().apply { color = Color.argb(110, 0, 0, 0) }
    private val border = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2f * resources.displayMetrics.density
    }
    private val hintBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 32, 32, 32) }
    private val hintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 14f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.CENTER
    }
    private val hint = if (Snipping.indonesian(context)) "Seret untuk memotong bagian layar. Ketuk untuk batal."
    else "Drag to snip part of the screen. Tap to cancel."

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawBitmap(shot, 0f, 0f, null)
        val a = area
        if (a == null) {
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dim)
        } else {
            // Dim everything around the selection
            canvas.drawRect(0f, 0f, width.toFloat(), a.top, dim)
            canvas.drawRect(0f, a.bottom, width.toFloat(), height.toFloat(), dim)
            canvas.drawRect(0f, a.top, a.left, a.bottom, dim)
            canvas.drawRect(a.right, a.top, width.toFloat(), a.bottom, dim)
            canvas.drawRect(a, border)
        }
        if (start == null) {
            val d = resources.displayMetrics.density
            val w = hintText.measureText(hint) + 32 * d
            val top = 24 * d
            canvas.drawRoundRect(RectF((width - w) / 2, top, (width + w) / 2, top + 36 * d), 8 * d, 8 * d, hintBg)
            canvas.drawText(hint, width / 2f, top + 23 * d, hintText)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> start = event.x to event.y
            MotionEvent.ACTION_MOVE -> start?.let { (x, y) ->
                area = RectF(min(x, event.x), min(y, event.y), max(x, event.x), max(y, event.y))
            }
            MotionEvent.ACTION_UP -> {
                val (x, y) = start ?: return true
                val moved = abs(event.x - x) + abs(event.y - y) > 4 * resources.displayMetrics.density
                onDone(if (moved) Snipping.selection(x, y, event.x, event.y, shot.width, shot.height) else null)
            }
            MotionEvent.ACTION_CANCEL -> onDone(null)
        }
        invalidate()
        return true
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_ESCAPE || event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) onDone(null)
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
