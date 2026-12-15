package com.example.screenshotbutton

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * A SEPARATE accessibility service whose only job is to track the current browser URL
 * and publish it to [CurrentPage]. It never takes screenshots, so it can safely use
 * canRetrieveWindowContent without breaking the screenshot service on Samsung.
 *
 * While a browser is foreground, the URL is kept up to date; when any other app comes
 * forward, the URL is cleared so a later non-web capture doesn't get a stale link.
 */
class UrlReaderService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        if (pkg in BROWSERS) {
            val url = readUrl()
            if (url != null) {
                CurrentPage.set(url)
                Log.d(TAG, "url=$url")
            }
        } else {
            // Left the browser -> forget the URL.
            CurrentPage.clear()
        }
    }

    private fun readUrl(): String? {
        val root = rootInActiveWindow ?: return null
        // 1) Known address-bar view ids.
        for (id in URL_BAR_IDS) {
            val nodes: List<AccessibilityNodeInfo>? =
                try { root.findAccessibilityNodeInfosByViewId(id) } catch (_: Exception) { null }
            val text = nodes?.firstOrNull { !it.text.isNullOrBlank() }?.text?.toString()
            if (!text.isNullOrBlank()) return normalizeUrl(text)
        }
        // 2) Fallback: scan for a node whose id looks like an address bar.
        val found = scanForUrl(root, 0)
        if (!found.isNullOrBlank()) return normalizeUrl(found)
        return null
    }

    /** Breadth-limited scan for an address-bar-like node. */
    private fun scanForUrl(node: AccessibilityNodeInfo?, depth: Int): String? {
        if (node == null || depth > 25) return null
        val vid = try { node.viewIdResourceName } catch (_: Exception) { null }
        if (vid != null) {
            val lv = vid.lowercase()
            if (lv.contains("url") || lv.contains("location_bar") || lv.contains("omnibox") || lv.contains("address")) {
                val t = node.text?.toString()
                if (!t.isNullOrBlank()) return t
            }
        }
        for (i in 0 until node.childCount) {
            val r = scanForUrl(node.getChild(i), depth + 1)
            if (r != null) return r
        }
        return null
    }

    private fun normalizeUrl(raw: String): String {
        val t = raw.trim()
        return if (t.startsWith("http://") || t.startsWith("https://")) t
        else if (t.contains(" ") || !t.contains(".")) t
        else "https://$t"
    }

    override fun onInterrupt() {}

    companion object {
        private const val TAG = "UrlReaderService"
        private val BROWSERS = setOf(
            "com.android.chrome", "com.chrome.beta", "com.chrome.dev",
            "org.mozilla.firefox", "com.microsoft.emmx", "com.opera.browser",
            "com.opera.mini.native", "com.brave.browser", "com.sec.android.app.sbrowser",
            "com.sec.android.app.sbrowser.beta",
            "com.duckduckgo.mobile.android", "com.kiwibrowser.browser", "com.UCMobile.intl"
        )
        private val URL_BAR_IDS = listOf(
            "com.android.chrome:id/url_bar",
            "com.sec.android.app.sbrowser:id/location_bar_edit_text",
            "com.sec.android.app.sbrowser:id/url_bar_text",
            "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
            "com.microsoft.emmx:id/url_bar",
            "com.brave.browser:id/url_bar",
            "com.opera.browser:id/url_field",
            "com.opera.mini.native:id/url_field",
            "com.kiwibrowser.browser:id/url_bar",
            "com.duckduckgo.mobile.android:id/omnibarTextInput"
        )
    }
}
