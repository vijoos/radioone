package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCoreTest {
    @Test
    fun nothingSaved_givesBlackAndWhiteLight() {
        assertEquals(ThemeCore.MONO_LIGHT, ThemeCore.migrate(null, 0))
        assertEquals(ThemeCore.MONO_LIGHT, ThemeCore.migrate(null, ThemeCore.VERSION))
    }

    @Test
    fun everythingSavedBeforeTheNewDefault_movesToBlackAndWhiteLight_once() {
        // old sepia, white (the 2.6 and 2.7 default), or a coloured look chosen before version 2
        for (old in listOf(1, 2, ThemeCore.WHITE, ThemeCore.MIDNIGHT, ThemeCore.BLACK, 99)) {
            assertEquals(ThemeCore.MONO_LIGHT, ThemeCore.migrate(old, 0))
            assertEquals(ThemeCore.MONO_LIGHT, ThemeCore.migrate(old, 1))
        }
    }

    @Test
    fun choicesMadeAfterwards_areKept()  {
        ThemeCore.CHOICES.forEach { assertEquals(it, ThemeCore.migrate(it, ThemeCore.VERSION)) }
        assertEquals(ThemeCore.MONO_LIGHT, ThemeCore.migrate(2, ThemeCore.VERSION))
    }

    @Test
    fun everyChoiceHasItsOwnLabel_blackAndWhiteComesFirst_andNoSepiaIsLeft() {
        val labels = ThemeCore.CHOICES.map { ThemeCore.label(it) }
        assertEquals(labels.size, labels.toSet().size)
        assertFalse(labels.any { it.contains("sepia", ignoreCase = true) })
        assertEquals(ThemeCore.MONO_LIGHT, ThemeCore.CHOICES.first())
        assertTrue(ThemeCore.CHOICES.contains(ThemeCore.MONO_DARK))
    }

    @Test
    fun onlyTheBlackAndWhiteLooks_areDrawnWithoutColour() {
        assertTrue(ThemeCore.isMono(ThemeCore.MONO_LIGHT))
        assertTrue(ThemeCore.isMono(ThemeCore.MONO_DARK))
        assertTrue(ThemeCore.isMono(ThemeCore.PHONE))
        listOf(ThemeCore.WHITE, ThemeCore.BLACK, ThemeCore.MIDNIGHT, ThemeCore.FOREST, ThemeCore.BURGUNDY, ThemeCore.SKY)
            .forEach { assertFalse(ThemeCore.isMono(it)) }
    }
}
