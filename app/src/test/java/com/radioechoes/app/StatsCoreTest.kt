package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Test

class StatsCoreTest {
    @Test fun ordersShowsAndWritesTimes() {
        val at = mapOf("A" to 3L, "B" to 1L, "C" to 2L)
        assertEquals(listOf("A" to 10L, "C" to 5L), StatsCore.recent(mapOf("A" to 10L, "B" to 90L, "C" to 5L), { at.getValue(it) }, 2))
        assertEquals("1 h 5 min", StatsCore.time(3900))
        assertEquals("0 min", StatsCore.time(59))
    }
}
