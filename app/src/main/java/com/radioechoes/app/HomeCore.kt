package com.radioechoes.app

/*
 * The thinking behind the Home page rows: which six classic shows (one per genre), and which six live stations
 * (most recently played first). No Android classes here, so it can be tested on a computer.
 */

class ClassicInfo(val name: String, val genres: List<String>, val count: Int)

class ClassicPick(val name: String, val genre: String)

class GenrePlan(val genre: String, val preferred: List<String>)

object ClassicsCore {
    /**
     * The six genres on Home, in order, each with the show to use if the site has it. Change these to change the row.
     * Genre names are the app's own (Comedy, Detective, Western, SciFi, Thriller, Drama, Mystery, Adventure ...).
     */
    val PLAN = listOf(
        GenrePlan("Comedy", listOf("Jack Benny", "Fibber McGee and Molly")),
        GenrePlan("Detective", listOf("Dragnet")),
        GenrePlan("Western", listOf("Gunsmoke")),
        GenrePlan("SciFi", listOf("X Minus One")),
        GenrePlan("Thriller", listOf("Suspense")),
        GenrePlan("Drama", listOf("Lux Radio Theatre"))
    )

    fun label(genre: String): String = if (genre == "SciFi") "Sci-Fi" else genre

    /** Lower case, letters and digits only, single spaces, without a leading "the". */
    fun norm(s: String): String =
        s.lowercase().replace("&", " and ").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim().removePrefix("the ").trim()

    /**
     * One show for each genre of [plan], never the same show twice. For a genre: the preferred show if the site lists it
     * under that genre (same name first, then the shortest name containing it as words), otherwise the genre's biggest
     * show (see below). A genre with no shows at all is skipped, and the gap is filled by the biggest show of a genre not used yet.
     */
    fun pickByGenre(all: List<ClassicInfo>, plan: List<GenrePlan> = PLAN, count: Int = 6): List<ClassicPick> {
        val out = ArrayList<ClassicPick>()
        val planGenres = plan.map { it.genre }.toSet()
        val usedNames = HashSet<String>()
        val usedGenres = HashSet<String>()
        for (p in plan) {
            if (out.size >= count) break
            val cands = all.filter { p.genre in it.genres && it.name !in usedNames }
            if (cands.isEmpty()) continue
            var chosen: ClassicInfo? = null
            for (w in p.preferred) {
                val nw = norm(w)
                if (nw.isEmpty()) continue
                chosen = cands.firstOrNull { norm(it.name) == nw }
                    ?: cands.filter { (" " + norm(it.name) + " ").contains(" $nw ") }.minByOrNull { it.name.length }
                if (chosen != null) break
            }
            // Otherwise the genre's biggest show, preferring shows that belong to only one of the six genres, so that a
            // show listed under two of them is left for the genre that has nothing else.
            val pick = chosen
                ?: cands.sortedWith(compareBy<ClassicInfo> { c -> c.genres.count { it in planGenres } }.thenByDescending { it.count }).firstOrNull()
                ?: continue
            out.add(ClassicPick(pick.name, p.genre))
            usedNames.add(pick.name)
            usedGenres.add(p.genre)
        }
        if (out.size < count) {
            for (s in all.sortedByDescending { it.count }) {
                if (out.size >= count) break
                val g = s.genres.firstOrNull { it !in usedGenres } ?: continue
                if (s.name in usedNames) continue
                out.add(ClassicPick(s.name, g))
                usedNames.add(s.name)
                usedGenres.add(g)
            }
        }
        return out
    }
}

object LiveRowCore {
    /**
     * Six live stations for Home, in this order: the ones you played recently (most recent first, [recentUrls]), the
     * last one played ([lastUrl], for phones that have not recorded any yet), your starred stations (working ones before
     * standby ones), then working stations chosen by [seed] (the same all day, different the next day).
     */
    fun pick(
        all: List<LiveStation>,
        recentUrls: List<String>,
        lastUrl: String,
        favUrls: Collection<String>,
        seed: Long,
        count: Int = 6
    ): List<LiveStation> {
        val out = ArrayList<LiveStation>()
        fun add(s: LiveStation?) {
            if (s != null && out.size < count && out.none { it.url == s.url }) out.add(s)
        }
        recentUrls.forEach { u -> add(all.firstOrNull { it.url == u }) }
        add(all.firstOrNull { it.url == lastUrl })
        val fav = all.filter { it.url in favUrls }
        fav.filter { !it.standby }.forEach { add(it) }
        fav.filter { it.standby }.forEach { add(it) }
        all.filter { !it.standby }.shuffled(java.util.Random(seed)).forEach { add(it) }
        return out
    }
}

/** The six classic shows are worked out once and kept (for a week), so that opening the app does not read the whole show directory. */
object ClassicsCache {
    const val MAX_AGE_MS = 7L * 24 * 3600 * 1000

    /** The saved text: the time on the first line, then one "name, tab, genre" line per show. */
    fun encode(picks: List<ClassicPick>, savedAtMs: Long): String =
        savedAtMs.toString() + "\n" + picks.joinToString("\n") { it.name.replace('\t', ' ').replace('\n', ' ') + "\t" + it.genre.replace('\t', ' ').replace('\n', ' ') }

    /** The saved time and shows, or null when there is nothing usable. */
    fun decode(text: String): Pair<Long, List<ClassicPick>>? {
        val lines = text.lines().filter { it.isNotBlank() }
        val at = lines.firstOrNull()?.trim()?.toLongOrNull() ?: return null
        val picks = lines.drop(1).mapNotNull { l ->
            val parts = l.split('\t')
            if (parts.size >= 2 && parts[0].isNotBlank()) ClassicPick(parts[0], parts[1]) else null
        }
        return if (picks.isEmpty()) null else at to picks
    }

    fun isStale(savedAtMs: Long, nowMs: Long): Boolean = savedAtMs <= 0 || nowMs - savedAtMs >= MAX_AGE_MS || nowMs < savedAtMs
}

/** Keeps a loaded result for a while, so going back to a screen does not load it all again. */
class TtlCache {
    private class Entry(val at: Long, val value: Any?)

    private val map = HashMap<String, Entry>()

    @Suppress("UNCHECKED_CAST")
    fun <T> get(key: String, nowMs: Long, ttlMs: Long): T? {
        val e = map[key] ?: return null
        if (nowMs - e.at >= ttlMs || nowMs < e.at) {
            map.remove(key)
            return null
        }
        return e.value as T?
    }

    fun put(key: String, nowMs: Long, value: Any?) {
        map[key] = Entry(nowMs, value)
        if (map.size > 60) map.entries.minByOrNull { it.value.at }?.let { map.remove(it.key) }
    }
}
