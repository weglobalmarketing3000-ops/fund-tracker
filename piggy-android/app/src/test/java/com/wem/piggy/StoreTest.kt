package com.wem.piggy

import org.junit.Assert.assertEquals
import org.junit.Test

class StoreTest {
    private val table = """
        日期,订单,GMV,达人,机构,总收入
        12/2,93,"$1,770.00",$525.14,$57.66,$582.80
        12/3,176,"$3,488.55","$1,022.20",$112.20,"$1,134.40"
        12/4,12,$240.00,$70.00,$8.00,$78.00
    """.trimIndent()

    @Test fun sumsDailyTable() {
        val r = Store.parse(table, today = "12/4")!!
        assertEquals(1795.20, r.total, 0.001)
        assertEquals(12, r.ordersToday)
    }

    @Test fun fullDatesFromSheets() {
        val t = "日期,订单,GMV,达人,机构,总收入\n12/4/2026,9,1,1,1,10\n2026-12-03,5,1,1,1,5"
        assertEquals(9, Store.parse(t, today = "12/4")!!.ordersToday)
        assertEquals(5, Store.parse(t, today = "12/3")!!.ordersToday)
    }

    @Test fun noRowForTodayMeansZero() {
        assertEquals(0, Store.parse(table, today = "12/5")!!.ordersToday)
    }

    @Test fun simpleSummaryRow() {
        val r = Store.parse("total,orders\n1938.10,12")!!
        assertEquals(1938.10, r.total, 0.001); assertEquals(12, r.ordersToday)
    }

    @Test fun sheetLinkToCsv() {
        assertEquals("https://docs.google.com/spreadsheets/d/abc_123/export?format=csv&gid=7",
            Store.csvUrl("https://docs.google.com/spreadsheets/d/abc_123/edit#gid=7"))
    }
}
