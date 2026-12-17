package com.radioechoes.app

/* The gentle fade at the end of the sleep timer. No Android classes here, so it can be tested on a computer. */
object SleepCore {
    /** The volume fades over this long before the timer ends. */
    const val FADE_MS = 60_000L

    /** 1.0 until the last minute, then down to nearly silent at the end (squared, so it sounds even to the ear). */
    fun fadeVolume(remainingMs: Long, fadeMs: Long = FADE_MS): Float {
        if (fadeMs <= 0 || remainingMs >= fadeMs) return 1f
        if (remainingMs <= 0) return 0f
        val x = remainingMs.toFloat() / fadeMs.toFloat()
        return (x * x).coerceIn(0f, 1f)
    }
}
