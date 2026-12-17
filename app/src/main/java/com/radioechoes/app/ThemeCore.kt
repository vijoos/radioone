package com.radioechoes.app

/*
 * Colour theme choices (numbers saved on the phone). No Android classes here, so it can be tested on a computer.
 * 1 and 2 were the old sepia looks and no longer exist. Version 2 of the theme list (app 2.8) made Black and white
 * (light) the default, and moved everybody to it once.
 */
object ThemeCore {
    const val PHONE = 0
    const val WHITE = 3
    const val BLACK = 4
    const val MIDNIGHT = 5
    const val FOREST = 6
    const val BURGUNDY = 7
    const val SKY = 8
    const val MONO_LIGHT = 9
    const val MONO_DARK = 10

    /** Bumped when the default look changes, so that the change reaches phones that already saved a choice. */
    const val VERSION = 2

    /** The choices in the order Settings shows them. */
    val CHOICES = listOf(MONO_LIGHT, MONO_DARK, WHITE, MIDNIGHT, FOREST, BURGUNDY, SKY, BLACK, PHONE)

    /**
     * Turns what was saved (nothing, an old number, or a current one) into a choice that exists.
     * Anything saved before theme list version 2 moves to Black and white (light), once.
     */
    fun migrate(saved: Int?, savedVersion: Int): Int = when {
        savedVersion < VERSION -> MONO_LIGHT
        saved != null && saved in CHOICES -> saved
        else -> MONO_LIGHT
    }

    /** The looks that are black and white all through (the whole app is then drawn without colour). */
    fun isMono(mode: Int): Boolean = mode == MONO_LIGHT || mode == MONO_DARK || mode == PHONE

    fun label(mode: Int): String = when (mode) {
        MONO_LIGHT -> "Black and white, light"
        MONO_DARK -> "Black and white, dark"
        WHITE -> "White"
        MIDNIGHT -> "Midnight blue"
        FOREST -> "Forest green"
        BURGUNDY -> "Burgundy"
        SKY -> "Sky blue"
        BLACK -> "Black"
        else -> "Match my phone"
    }
}
