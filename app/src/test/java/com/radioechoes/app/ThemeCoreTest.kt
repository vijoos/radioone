package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCoreTest {
    @Test
    fun nothingSaved_givesWhite() {
        assertEquals(ThemeCore.WHITE, ThemeCore.migrate(null))
    }

    @Test
    fun oldSepiaChoices_moveToWhite() {
        assertEquals(ThemeCore.WHITE, ThemeCore.migrate(1))
        assertEquals(ThemeCore.WHITE, ThemeCore.migrate(2))
        assertEquals(ThemeCore.WHITE, ThemeCore.migrate(99))
    }

    @Test
    fun currentChoices_areKept() {
        ThemeCore.CHOICES.forEach { assertEquals(it, ThemeCore.migrate(it)) }
    }

    @Test
    fun everyChoiceHasItsOwnLabel_andNoSepiaIsLeft() {
        val labels = ThemeCore.CHOICES.map { ThemeCore.label(it) }
        assertEquals(labels.size, labels.toSet().size)
        assertFalse(labels.any { it.contains("sepia", ignoreCase = true) })
        assertTrue(ThemeCore.CHOICES.first() == ThemeCore.WHITE)
    }
}
