package com.wem.piggy

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

/** Saved state + reading the Google Sheet. */
class Store(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("piggy", Context.MODE_PRIVATE)

    var sheetUrl: String
        get() = prefs.getString("sheetUrl", "") ?: ""
        set(v) = prefs.edit().putString("sheetUrl", v.trim()).apply()

    var total: Double
        get() = java.lang.Double.longBitsToDouble(prefs.getLong("total", 0L))
        set(v) = prefs.edit().putLong("total", java.lang.Double.doubleToRawLongBits(v)).apply()

    var orders: Int
        get() = prefs.getInt("orders", 0)
        set(v) = prefs.edit().putInt("orders", v).apply()

    var updatedAt: Long
        get() = prefs.getLong("updatedAt", 0L)
        set(v) = prefs.edit().putLong("updatedAt", v).apply()

    data class Reading(val total: Double, val ordersToday: Int)

    companion object {
        fun money(v: Double): String = "$" + NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2; maximumFractionDigits = 2
        }.format(v)

        fun updatedLabel(ts: Long): String =
            if (ts == 0L) "还没同步" else "更新于 " + SimpleDateFormat("M/d HH:mm", Locale.getDefault()).format(Date(ts))

        /** Turns a normal Google Sheets link into its CSV download link. */
        fun csvUrl(link: String): String {
            val m = Regex("/spreadsheets/d/([a-zA-Z0-9_-]+)").find(link) ?: return link
            val gid = Regex("[#&?]gid=([0-9]+)").find(link)?.groupValues?.get(1)
            return "https://docs.google.com/spreadsheets/d/${m.groupValues[1]}/export?format=csv" +
                (if (gid != null) "&gid=$gid" else "")
        }

        /** First row whose first cell is a number: total commission, orders today. */
        fun parse(csv: String): Reading? {
            for (line in csv.lineSequence()) {
                val cells = splitCsv(line)
                val total = cells.getOrNull(0)?.let { num(it) } ?: continue
                val orders = cells.getOrNull(1)?.let { num(it)?.toInt() } ?: 0
                return Reading(total, orders)
            }
            return null
        }

        private fun num(s: String): Double? = s.replace("$", "").replace(",", "").trim().toDoubleOrNull()

        private fun splitCsv(line: String): List<String> {
            val out = mutableListOf<String>(); val sb = StringBuilder(); var q = false
            for (ch in line) when {
                ch == '"' -> q = !q
                ch == ',' && !q -> { out.add(sb.toString()); sb.clear() }
                else -> sb.append(ch)
            }
            out.add(sb.toString()); return out
        }

        fun fetch(link: String): Reading? {
            val conn = URL(csvUrl(link)).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000; conn.readTimeout = 15000; conn.instanceFollowRedirects = true
            return try {
                if (conn.responseCode != 200) null else parse(conn.inputStream.bufferedReader().readText())
            } finally { conn.disconnect() }
        }
    }
}
