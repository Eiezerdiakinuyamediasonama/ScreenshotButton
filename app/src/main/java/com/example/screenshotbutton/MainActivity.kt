package com.example.screenshotbutton

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.util.TypedValue
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

/**
 * Settings screen: grant the two permissions once, then tune the floating button's
 * size, opacity and visibility. Changes are written to SharedPreferences and the
 * running service applies them live.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var setupCard: LinearLayout
    private lateinit var overlayButton: Button
    private lateinit var accessibilityButton: Button
    private lateinit var statusText: TextView
    private lateinit var preview: TextView
    private lateinit var seekSize: SeekBar
    private lateinit var seekOpacity: SeekBar
    private lateinit var switchHide: Switch
    private lateinit var switchWeb: Switch
    private lateinit var switchNative: Switch
    private lateinit var linkHistory: LinearLayout
    private lateinit var linksHeader: TextView
    private lateinit var linksEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        setupCard = findViewById(R.id.setup_card)
        overlayButton = findViewById(R.id.btn_overlay)
        accessibilityButton = findViewById(R.id.btn_accessibility)
        statusText = findViewById(R.id.status)
        preview = findViewById(R.id.preview)
        seekSize = findViewById(R.id.seek_size)
        seekOpacity = findViewById(R.id.seek_opacity)
        switchHide = findViewById(R.id.switch_hide)
        switchWeb = findViewById(R.id.switch_web)
        switchNative = findViewById(R.id.switch_native)
        linkHistory = findViewById(R.id.link_history)
        linksHeader = findViewById(R.id.links_header)
        linksEmpty = findViewById(R.id.links_empty)

        overlayButton.setOnClickListener {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
        accessibilityButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        val p = Prefs.prefs(this)
        seekSize.progress = p.getInt(Prefs.KEY_SIZE, Prefs.DEFAULT_SIZE)
        seekOpacity.progress = p.getInt(Prefs.KEY_OPACITY, Prefs.DEFAULT_OPACITY)
        switchHide.isChecked = p.getBoolean(Prefs.KEY_HIDDEN, false)

        seekSize.setOnSeekBarChangeListener(object : SimpleSeekListener() {
            override fun onProgressChanged(sb: SeekBar, value: Int, fromUser: Boolean) {
                p.edit().putInt(Prefs.KEY_SIZE, value).apply()
                updatePreview()
            }
        })
        seekOpacity.setOnSeekBarChangeListener(object : SimpleSeekListener() {
            override fun onProgressChanged(sb: SeekBar, value: Int, fromUser: Boolean) {
                p.edit().putInt(Prefs.KEY_OPACITY, value).apply()
                updatePreview()
            }
        })
        switchHide.setOnCheckedChangeListener { _, checked ->
            p.edit().putBoolean(Prefs.KEY_HIDDEN, checked).apply()
        }

        switchWeb.isChecked = Prefs.webLink(this)
        switchWeb.setOnCheckedChangeListener { _, checked ->
            p.edit().putBoolean(Prefs.KEY_WEBLINK, checked).apply()
            if (checked) requestNotificationPermission()
        }

        switchNative.isChecked = Prefs.nativeCapture(this)
        switchNative.setOnCheckedChangeListener { _, checked ->
            p.edit().putBoolean(Prefs.KEY_NATIVE, checked).apply()
        }

        if (Prefs.webLink(this)) requestNotificationPermission()
        updatePreview()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        updatePreview()
        populateLinks()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun populateLinks() {
        val links = LinkHistory.recent(this)
        linkHistory.removeAllViews()
        linksHeader.visibility = if (links.isEmpty()) View.GONE else View.VISIBLE
        linksEmpty.visibility = if (links.isEmpty()) View.VISIBLE else View.GONE

        for (e in links) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setBackgroundColor(0xFF1E1E28.toInt())
                setPadding(dp(14), dp(12), dp(14), dp(12))
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                )
                lp.bottomMargin = dp(8)
                layoutParams = lp
                isClickable = true
            }
            val tv = TextView(this).apply {
                text = "🔗  ${e.url}"
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 14f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val btn = Button(this).apply {
                text = getString(R.string.links_open)
                textSize = 12f
                setPadding(dp(16), 0, dp(16), 0)
            }
            val open = View.OnClickListener { openUrl(e.url) }
            row.setOnClickListener(open)
            btn.setOnClickListener(open)
            row.addView(tv); row.addView(btn)
            linkHistory.addView(row)
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    private fun updatePreview() {
        val density = resources.displayMetrics.density
        val px = (Prefs.sizeDp(seekSize.progress) * density).toInt()
        preview.layoutParams = preview.layoutParams.apply { width = px; height = px }
        val pad = (px * 0.08f).toInt()
        preview.setPadding(pad, pad, pad, pad)
        preview.setTextSize(TypedValue.COMPLEX_UNIT_PX, px * 0.16f)
        preview.alpha = Prefs.alpha(seekOpacity.progress)
        preview.requestLayout()
    }

    private fun refreshStatus() {
        val canOverlay = Settings.canDrawOverlays(this)
        val accessibilityOn = isAccessibilityServiceEnabled()

        overlayButton.isEnabled = !canOverlay
        accessibilityButton.isEnabled = !accessibilityOn

        if (canOverlay && accessibilityOn) {
            // Everything granted — hide the setup card entirely.
            setupCard.visibility = View.GONE
        } else {
            setupCard.visibility = View.VISIBLE
            statusText.text = buildString {
                append(getString(R.string.status_overlay, yesNo(canOverlay)))
                append("\n")
                append(getString(R.string.status_accessibility, yesNo(accessibilityOn)))
            }
        }
    }

    private fun yesNo(b: Boolean) =
        if (b) getString(R.string.yes) else getString(R.string.no)

    private fun isAccessibilityServiceEnabled(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        val target = "$packageName/${ScreenshotService::class.java.name}"
        return enabled.any { it.id.equals(target, ignoreCase = true) }
    }

    /** SeekBar listener with no-op start/stop callbacks. */
    private abstract class SimpleSeekListener : SeekBar.OnSeekBarChangeListener {
        override fun onStartTrackingTouch(sb: SeekBar) {}
        override fun onStopTrackingTouch(sb: SeekBar) {}
    }
}
