package com.example.screenshotbutton

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Keeps the recent web-page URLs captured, so the user can always reopen them from the app. */
object LinkHistory {
    private const val NAME = "settings"
    private const val KEY = "link_history"
    private const val MAX = 40

    data class Entry(val url: String, val time: Long)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun add(ctx: Context, url: String) {
        val arr = runCatching { JSONArray(prefs(ctx).getString(KEY, "[]")) }.getOrDefault(JSONArray())
        // newest first; drop a previous identical URL so it moves to the top
        val out = JSONArray()
        out.put(JSONObject().put("u", url).put("t", System.currentTimeMillis()))
        var count = 1
        for (i in 0 until arr.length()) {
            if (count >= MAX) break
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("u") == url) continue
            out.put(o); count++
        }
        prefs(ctx).edit().putString(KEY, out.toString()).apply()
    }

    fun recent(ctx: Context): List<Entry> {
        val arr = runCatching { JSONArray(prefs(ctx).getString(KEY, "[]")) }.getOrDefault(JSONArray())
        val list = mutableListOf<Entry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(Entry(o.optString("u"), o.optLong("t")))
        }
        return list
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().remove(KEY).apply()
    }
}
