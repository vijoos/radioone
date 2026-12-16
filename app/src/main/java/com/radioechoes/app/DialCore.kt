package com.radioechoes.app

/*
 * The Dial on the Home page: which stops there are, and how turning moves between them.
 * No Android classes here, so it can be tested on a computer.
 */
object DialCore {
    /** A turn of the dial that is not a whole number of stops wraps round: 0..n-1, also for negative turns. */
    fun stopAt(turns: Int, count: Int): Int = if (count <= 0) 0 else Math.floorMod(turns, count)

    /** The turn count that lands on [index] when the dial is now at [turns], taking the shortest way round. */
    fun turnsTo(turns: Int, index: Int, count: Int): Int {
        if (count <= 0) return 0
        val diff = Math.floorMod(index - stopAt(turns, count), count)
        return if (diff <= count / 2) turns + diff else turns + diff - count
    }

    /**
     * The live stations on the dial: every starred one (in the order the live list shows them, up to [limit]), plus the
     * last station played when it is not starred. Addresses only; the caller looks the stations up.
     */
    fun liveStops(all: List<LiveStation>, favUrls: Collection<String>, lastUrl: String, limit: Int = 20): List<LiveStation> {
        val fav = all.filter { it.url in favUrls }.take(limit)
        val last = all.firstOrNull { it.url == lastUrl && it.url !in favUrls }
        return if (last == null) fav else fav + last
    }

    /** How many whole stops a drag of [dx] pixels is worth when one stop takes [stepPx] pixels. */
    fun stepsFor(dx: Float, stepPx: Float): Int = if (stepPx <= 0f) 0 else (-dx / stepPx).toInt()
}
