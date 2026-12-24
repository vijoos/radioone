package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Test

class StatsCoreTest {
    @Test fun ordersShowsAndWritesTimes() {
        assertEquals(listOf("B" to 90L, "A" to 10L), StatsCore.top(mapOf("A" to 10L, "B" to 90L, "C" to 5L), 2))
        assertEquals("1 h 5 min", StatsCore.time(3900))
        assertEquals("0 min", StatsCore.time(59))
    }
}
