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

        /**
         * Daily table (header has 日期 / 订单 / 总收入): total = sum of 总收入,
         * orders today = 订单 on today's M/d row.
         * Fallback: first numeric row = total commission, orders today.
         */
        fun parse(csv: String, today: String = todayKey()): Reading? {
            val rows = csv.lineSequence().filter { it.isNotBlank() }.map { splitCsv(it) }.toList()
            val header = rows.indexOfFirst { r -> r.any { it.trim() == "总收入" } }
            if (header >= 0) {
                val h = rows[header].map { it.trim() }
                val iDate = h.indexOf("日期"); val iOrders = h.indexOf("订单"); val iTotal = h.indexOf("总收入")
                var total = 0.0; var ordersToday = 0
                for (r in rows.drop(header + 1)) {
                    total += r.getOrNull(iTotal)?.let { num(it) } ?: 0.0
                    if (iDate >= 0 && sameDay(r.getOrNull(iDate), today))
                        ordersToday = r.getOrNull(iOrders)?.let { num(it)?.toInt() } ?: 0
                }
                return Reading(total, ordersToday)
            }
            for (cells in rows) {
                val total = cells.getOrNull(0)?.let { num(it) } ?: continue
                val orders = cells.getOrNull(1)?.let { num(it)?.toInt() } ?: 0
                return Reading(total, orders)
            }
            return null
        }

        fun todayKey(): String {
            val c = Calendar.getInstance()
            return "${c.get(Calendar.MONTH) + 1}/${c.get(Calendar.DAY_OF_MONTH)}"
        }

        /** Matches "12/4", "12/04", "2026/12/4", "2026-12-04". */
        private fun sameDay(cell: String?, today: String): Boolean {
            val parts = cell?.trim()?.split('/', '-')?.mapNotNull { it.trim().toIntOrNull() } ?: return false
            if (parts.size < 2) return false
            // Y/M/D when the first part is a year, otherwise M/D or M/D/Y
            val (m, d) = if (parts.size >= 3 && parts[0] > 31) parts[1] to parts[2] else parts[0] to parts[1]
            return "$m/$d" == today
        }

        private fun num(s: String): Double? = s.replace("$", "").replace(",", "").replace("–", "").trim().toDoubleOrNull()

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
