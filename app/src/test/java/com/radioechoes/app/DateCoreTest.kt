package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Test

class DateCoreTest {
    @Test
    fun fmtAired_isDayMonthYear() {
        assertEquals("22/06/1937", fmtAired("1937.06.22"))
        assertEquals("02/03/1947", fmtAired("1947-03-02"))
        assertEquals("03/1947", fmtAired("1947.03"))
        assertEquals("1947", fmtAired("1947"))
        assertEquals("", fmtAired(""))
        assertEquals("", fmtAired("nonsense"))
        assertEquals("1947", fmtAired("1947.13.01"))
    }

    @Test
    fun fmtThisDay_usesTodaysDayAndMonthWhenOnlyTheYearIsKnown() {
        assertEquals("22/06/1937", fmtThisDay("1937.06.22", 22, 6))
        assertEquals("19/12/1948", fmtThisDay("1948", 19, 12))
        assertEquals("19/12/1948", fmtThisDay("1948.12", 19, 12))
        assertEquals("05/01/1950", fmtThisDay("1950", 5, 1))
        assertEquals("", fmtThisDay("", 19, 12))
    }

    @Test
    fun siteDatesWithPlaceholders_areHandled() {
        assertEquals("06/1937", fmtAired("1937.06.xx"))
        assertEquals("1937", fmtAired("1937.xx.xx"))
        assertEquals("22/06/1937", fmtThisDay("1937.06.xx", 22, 6))
        assertEquals("22/06/1937", fmtThisDay("1937.xx.xx", 22, 6))
    }
}
