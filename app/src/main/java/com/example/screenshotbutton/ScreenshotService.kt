package com.example.screenshotbutton

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.hardware.HardwareBuffer
import android.media.AudioManager
import android.media.MediaActionSound
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * An AccessibilityService that:
 *  1. Draws a persistent floating button over every app (WindowManager + SYSTEM_ALERT_WINDOW).
 *  2. On tap, captures the screen with takeScreenshot() — no MediaProjection, no repeated prompts.
 *
 * Size, opacity and visibility are driven live by the settings screen via SharedPreferences.
 * Saving happens on a background thread and the button reappears immediately, so rapid
 * successive captures are possible.
 */
class ScreenshotService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private var floatingButton: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val shutterSound = MediaActionSound()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val saveExecutor = Executors.newSingleThreadExecutor()

    // Live-update the button whenever the settings change.
    private val prefListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                Prefs.KEY_SIZE, Prefs.KEY_OPACITY -> applyAppearance()
                Prefs.KEY_HIDDEN -> applyHidden()
            }
        }

    override fun onServiceConnected() {
        super.onServiceConnected()
        shutterSound.load(MediaActionSound.SHUTTER_CLICK)
        addFloatingButton()
        Prefs.prefs(this).registerOnSharedPreferenceChangeListener(prefListener)
    }

    private fun addFloatingButton() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        // Self-heal: if a button is already attached, keep it; otherwise clear any
        // stale reference (e.g. after Samsung restarted the service) and re-add.
        val existing = floatingButton
        if (existing != null && existing.isAttachedToWindow) return
        if (existing != null) {
            try { windowManager.removeView(existing) } catch (_: Exception) {}
            floatingButton = null
        }

        floatingButton = LayoutInflater.from(this).inflate(R.layout.overlay_button, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 300
        }
        layoutParams = params

        // Make the button draggable, and distinguish a drag from a tap.
        floatingButton!!.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var touchX = 0f
            private var touchY = 0f
            private var moved = false

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        moved = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) moved = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        windowManager.updateViewLayout(floatingButton, params)
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            v.performClick()
                        }
                        return true
                    }
                }
                return false
            }
        })

        floatingButton!!.setOnClickListener { captureScreen() }

        try {
            windowManager.addView(floatingButton, params)
            applyAppearance()
            applyHidden()
        } catch (e: Exception) {
            Log.e(TAG, "Unable to add floating button", e)
            Toast.makeText(this, R.string.overlay_permission_missing, Toast.LENGTH_LONG).show()
        }
    }

    /** Apply the stored size and opacity to the floating button. */
    private fun applyAppearance() {
        val btn = floatingButton ?: return
        val label = btn.findViewById<TextView>(R.id.button_text) ?: return
        val p = Prefs.prefs(this)

        val density = resources.displayMetrics.density
        val px = (Prefs.sizeDp(p.getInt(Prefs.KEY_SIZE, Prefs.DEFAULT_SIZE)) * density).toInt()
        label.layoutParams = label.layoutParams.apply { width = px; height = px }
        val pad = (px * 0.08f).toInt()
        label.setPadding(pad, pad, pad, pad)
        // Scale the text with the button so it always fits.
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, px * 0.16f)

        btn.alpha = Prefs.alpha(p.getInt(Prefs.KEY_OPACITY, Prefs.DEFAULT_OPACITY))

        label.requestLayout()
        try {
            windowManager.updateViewLayout(btn, layoutParams)
        } catch (_: Exception) {
        }
    }

    /** Show or hide the floating button per the stored preference. */
    private fun applyHidden() {
        val btn = floatingButton ?: return
        val hidden = Prefs.prefs(this).getBoolean(Prefs.KEY_HIDDEN, false)
        btn.visibility = if (hidden) View.GONE else View.VISIBLE
    }

    private fun captureScreen() {
        // Native mode: trigger Android's own screenshot (keeps its clickable source link).
        if (Prefs.nativeCapture(this)) {
            captureNative()
            return
        }
        // Hide our own button, then wait for the screen to actually repaint
        // without it before capturing.
        val button = floatingButton
        if (button != null) {
            button.visibility = View.INVISIBLE
            button.postDelayed({ doCapture() }, 60)
        } else {
            doCapture()
        }
    }

    /** Fires the system screenshot (same as Power+VolDown) so native features are kept. */
    private fun captureNative() {
        val button = floatingButton
        if (button != null) {
            button.visibility = View.INVISIBLE
            // Short delay just so the button is gone from the frame before the system grabs it.
            mainHandler.postDelayed({
                performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
                mainHandler.postDelayed({ restoreButton() }, 600)
            }, 45)
        } else {
            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        }
    }

    private fun doCapture() {
        // Camera shutter sound — only when the ringer is in normal mode.
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            shutterSound.play(MediaActionSound.SHUTTER_CLICK)
        }

        // If we're on a web page and the option is on, take the URL the reader service cached.
        val capturedUrl = if (Prefs.webLink(this)) CurrentPage.recentUrl() else null

        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    // Bring the button back IMMEDIATELY so the user can capture again
                    // right away; the file is encoded and saved off the main thread.
                    restoreButton()

                    val buffer = screenshot.hardwareBuffer
                    val colorSpace = screenshot.colorSpace
                    saveExecutor.execute {
                        try {
                            val bitmap = Bitmap.wrapHardwareBuffer(buffer, colorSpace)
                            if (bitmap != null) {
                                val software = bitmap.copy(Bitmap.Config.ARGB_8888, false)
                                bitmap.recycle()
                                buffer.close()
                                saveBitmap(software, capturedUrl)
                            } else {
                                buffer.close()
                                toast(getString(R.string.capture_failed))
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error processing screenshot", e)
                            try { buffer.close() } catch (_: Exception) {}
                            toast(getString(R.string.capture_failed))
                        }
                    }
                }

                override fun onFailure(errorCode: Int) {
                    Log.e(TAG, "takeScreenshot failed, code=$errorCode")
                    restoreButton()
                    toast(getString(R.string.capture_failed_code, errorCode))
                }
            }
        )
    }

    /** Make the button visible again, respecting the hidden preference. */
    private fun restoreButton() {
        val hidden = Prefs.prefs(this).getBoolean(Prefs.KEY_HIDDEN, false)
        floatingButton?.visibility = if (hidden) View.GONE else View.VISIBLE
    }

    private fun saveBitmap(bitmap: Bitmap, url: String?) {
        // When a web URL was captured, paint a link bar at the bottom of the image.
        val finalBitmap = if (url != null) drawUrlBar(bitmap, url) else bitmap

        val name = "Screenshot_" +
            SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date()) + ".png"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Screenshots")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)

        if (uri == null) {
            toast(getString(R.string.save_failed))
            finalBitmap.recycle()
            return
        }

        try {
            val out: OutputStream? = resolver.openOutputStream(uri)
            out?.use { finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            // (No "saved" toast — it was distracting after every capture.)
            if (url != null) {
                LinkHistory.add(this, url)
                notifyWebLink(url)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error saving bitmap", e)
            toast(getString(R.string.save_failed))
        } finally {
            finalBitmap.recycle()
        }
    }

    /** Returns a new bitmap with a dark link bar (🔗 + URL) added under the screenshot. */
    private fun drawUrlBar(src: Bitmap, url: String): Bitmap {
        val density = resources.displayMetrics.density
        val barH = (46 * density).toInt()
        val result = Bitmap.createBitmap(src.width, src.height + barH, Bitmap.Config.ARGB_8888)
        val c = Canvas(result)
        c.drawBitmap(src, 0f, 0f, null)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1C1C24") }
        c.drawRect(0f, src.height.toFloat(), src.width.toFloat(), (src.height + barH).toFloat(), barPaint)

        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f * density
        }
        val margin = 14f * density
        val text = "🔗  $url"
        val maxW = src.width - margin * 2
        val shown = TextUtils.ellipsize(text, tp, maxW, TextUtils.TruncateAt.END)
        val baseline = src.height + barH * 0.63f
        c.drawText(shown, 0, shown.length, margin, baseline, tp)

        src.recycle()
        return result
    }

    /** Posts a notification whose tap/action reopens the captured page. */
    private fun notifyWebLink(url: String) {
        try {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val existing = nm.getNotificationChannel(CHANNEL_ID)
                if (existing == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(CHANNEL_ID, getString(R.string.weblink_channel), NotificationManager.IMPORTANCE_DEFAULT)
                    )
                }
            }
            val open = PendingIntent.getActivity(
                this, url.hashCode(),
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notif = NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_camera)
                .setContentTitle(getString(R.string.weblink_title))
                .setContentText(url)
                .setStyle(NotificationCompat.BigTextStyle().bigText(url))
                .setContentIntent(open)
                .addAction(0, getString(R.string.weblink_reopen), open)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(this).notify(url.hashCode(), notif)
        } catch (e: Exception) {
            Log.e(TAG, "notifyWebLink failed", e)
        }
    }

    /** Toasts may be posted from the background save thread, so hop to the main thread. */
    private fun toast(msg: String) {
        mainHandler.post { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* not used */ }

    override fun onInterrupt() { /* not used */ }

    override fun onDestroy() {
        super.onDestroy()
        try {
            Prefs.prefs(this).unregisterOnSharedPreferenceChangeListener(prefListener)
        } catch (_: Exception) {
        }
        shutterSound.release()
        saveExecutor.shutdown()
        floatingButton?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        floatingButton = null
    }

    companion object {
        private const val TAG = "ScreenshotService"
        private const val CHANNEL_ID = "weblink"
    }
}
