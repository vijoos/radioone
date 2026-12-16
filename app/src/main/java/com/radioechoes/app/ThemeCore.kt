package com.radioechoes.app

/*
 * Colour theme choices (numbers saved on the phone). No Android classes here, so it can be tested on a computer.
 * 1 and 2 were the old sepia looks; they no longer exist and anyone who had them moves to White.
 */
object ThemeCore {
    const val PHONE = 0
    const val WHITE = 3
    const val BLACK = 4
    const val MIDNIGHT = 5
    const val FOREST = 6
    const val BURGUNDY = 7
    const val SKY = 8

    /** The choices in the order Settings shows them. */
    val CHOICES = listOf(WHITE, MIDNIGHT, FOREST, BURGUNDY, SKY, BLACK, PHONE)

    /** Turns whatever was saved (nothing, an old sepia number, or a current one) into a choice that exists. */
    fun migrate(saved: Int?): Int = if (saved != null && saved in CHOICES) saved else WHITE

    fun label(mode: Int): String = when (mode) {
        WHITE -> "White"
        MIDNIGHT -> "Midnight blue"
        FOREST -> "Forest green"
        BURGUNDY -> "Burgundy"
        SKY -> "Sky blue"
        BLACK -> "Black"
        else -> "Match my phone"
    }
}
