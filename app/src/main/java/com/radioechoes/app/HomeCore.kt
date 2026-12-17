package com.radioechoes.app

/*
 * The thinking behind the Home page rows: which six classic shows, and which six live stations. No Android classes
 * here, so it can be tested on a computer.
 */

object ClassicsCore {
    /** The six classic shows on Home, in order. Change these names to change the row (they are matched to the site's list). */
    val DEFAULT_SIX = listOf("The Shadow", "Dragnet", "Gunsmoke", "Suspense", "X Minus One", "Escape")

    /** Lower case, letters and digits only, single spaces, without a leading "the". */
    fun norm(s: String): String =
        s.lowercase().replace("&", " and ").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim().removePrefix("the ").trim()

    /**
     * Matches each wanted show to a name in [available] (same name first, then the shortest name that contains the
     * whole wanted name as words). Shows that cannot be found are replaced by the first unused names in [available],
     * so the row is full whenever the list has enough shows. Never more than [count], never the same show twice.
     */
    fun pick(available: List<String>, wanted: List<String>, count: Int = 6): List<String> {
        val out = LinkedHashSet<String>()
        for (w in wanted) {
            if (out.size >= count) break
            val nw = norm(w)
            if (nw.isEmpty()) continue
            val exact = available.firstOrNull { norm(it) == nw }
            val found = exact ?: available.filter { (" " + norm(it) + " ").contains(" $nw ") }.minByOrNull { it.length }
            if (found != null) out.add(found)
        }
        for (a in available) {
            if (out.size >= count) break
            out.add(a)
        }
        return out.toList()
    }
}

object LiveRowCore {
    /**
     * Six live stations for Home: your starred stations first (working ones before standby ones), then the last one
     * you played, then working stations chosen by [seed] (so the same all day, different the next day).
     */
    fun pick(all: List<LiveStation>, favUrls: Collection<String>, lastUrl: String, seed: Long, count: Int = 6): List<LiveStation> {
        val out = ArrayList<LiveStation>()
        fun add(s: LiveStation?) {
            if (s != null && out.size < count && out.none { it.url == s.url }) out.add(s)
        }
        val fav = all.filter { it.url in favUrls }
        fav.filter { !it.standby }.forEach { add(it) }
        fav.filter { it.standby }.forEach { add(it) }
        add(all.firstOrNull { it.url == lastUrl })
        all.filter { !it.standby }.shuffled(java.util.Random(seed)).forEach { add(it) }
        return out
    }
}
