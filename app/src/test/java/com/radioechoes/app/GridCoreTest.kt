package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Test

class GridCoreTest {
    private val rows = listOf(
        listOf("GMT", "Monday"),
        listOf("00:00", "A", "B", "C", "D", "E", "F", "G"),
        listOf("12:00", "H", "H", "H", "*NOW PLAYING* I", "J", "K", "L")
    )

    @Test fun findsTheShowOnNow() {
        // Thursday 24 December 2026, 13:00 GMT
        assertEquals(listOf("I", "E", "J"), GridCore.upcoming(rows, 1798117200000L, 3).map { it.show })
    }

    @Test fun knowsSchedulePages() {
        assertEquals("https://pumpkinfm.com/crime-inc-schedule/", GridCore.pageFor("https://cast2.asurahosting.com/proxy/crimeinc/stream/"))
        assertEquals(null, GridCore.pageFor("https://s6.yesstreaming.net:18000/listen"))
    }
}
