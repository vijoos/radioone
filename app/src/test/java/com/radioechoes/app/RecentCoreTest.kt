package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentCoreTest {
    @Test fun keepsProgrammesOnly() {
        val rows = listOf(listOf("Live", "Suspense - A"), listOf("12:00", "ADWTAG 1 - x"), listOf("11:30", "Suspense - A"),
            listOf("Sat", "no"), listOf("11:00", "Dragnet - B"))
        assertEquals(listOf("Suspense - A", "Dragnet - B"), RecentCore.items(rows, 10).map { it.title })
    }

    @Test fun findsPages() {
        assertEquals("https://onlineradiobox.com/us/audionoir/playlist/", RecentCore.pageFor("Audio Noir"))
        assertEquals(null, RecentCore.pageFor("Pumpkin BritCom 1"))
    }
}
