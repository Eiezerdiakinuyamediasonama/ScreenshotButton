package com.example.screenshotbutton

/**
 * Shared in-process bridge: the URL-reader accessibility service writes the current
 * browser URL here (and clears it when you leave the browser), and the screenshot
 * service reads it at capture time. Keeping screenshot vs. window-content in SEPARATE
 * services is required on Samsung — combining them in one service breaks takeScreenshot().
 */
object CurrentPage {
    @Volatile private var url: String? = null
    @Volatile private var time: Long = 0L

    fun set(url: String?) {
        this.url = url
        this.time = System.currentTimeMillis()
    }

    fun clear() {
        this.url = null
    }

    /** The current browser URL (set while a browser is foreground, cleared on leaving it). */
    fun recentUrl(maxAgeMs: Long = 120_000L): String? {
        val u = url ?: return null
        return if (System.currentTimeMillis() - time <= maxAgeMs) u else null
    }
}
