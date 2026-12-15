package com.example.screenshotbutton

import android.content.Context
import android.content.SharedPreferences

/** Shared settings between the settings screen and the floating-button service. */
object Prefs {
    const val NAME = "settings"

    const val KEY_SIZE = "button_size"        // SeekBar progress 0..100
    const val KEY_OPACITY = "button_opacity"  // SeekBar progress 0..100
    const val KEY_HIDDEN = "button_hidden"    // boolean
    const val KEY_WEBLINK = "web_link"        // capture the web page URL with the screenshot
    const val KEY_NATIVE = "native_capture"   // trigger Android's native screenshot (keeps its clickable link)

    const val DEFAULT_SIZE = 35               // ~52 dp
    const val DEFAULT_OPACITY = 100           // fully opaque

    // Size range in dp that the slider maps to.
    private const val MIN_DP = 32f
    private const val MAX_DP = 110f

    // Opacity range (never fully invisible).
    private const val MIN_ALPHA = 0.25f
    private const val MAX_ALPHA = 1.0f

    fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun sizeDp(progress: Int): Float = MIN_DP + (progress / 100f) * (MAX_DP - MIN_DP)

    fun alpha(progress: Int): Float = MIN_ALPHA + (progress / 100f) * (MAX_ALPHA - MIN_ALPHA)

    fun webLink(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_WEBLINK, true)

    fun nativeCapture(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_NATIVE, false)
}
