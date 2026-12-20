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
     * The six genres on Home, in order, each with its shortlist of shows (the first one is the favourite). Each day one show
     * of the shortlist is shown for each genre. Change these to change the row.
     * Genre names are the app's own (Comedy, Detective, Western, SciFi, Thriller, Drama, Mystery, Adventure ...).
     */
    val PLAN = listOf(
        GenrePlan("Comedy", listOf("Jack Benny", "Fibber McGee and Molly", "Burns and Allen", "Fred Allen")),
        GenrePlan("Detective", listOf("Dragnet", "Sam Spade", "Philip Marlowe", "Yours Truly Johnny Dollar", "Nero Wolfe", "Richard Diamond")),
        GenrePlan("Western", listOf("Gunsmoke", "Have Gun Will Travel", "The Six Shooter", "Tales of the Texas Rangers", "Frontier Gentleman")),
        GenrePlan("SciFi", listOf("X Minus One", "Dimension X", "2000 Plus", "Escape")),
        GenrePlan("Thriller", listOf("Suspense", "The Whistler", "Lights Out", "Inner Sanctum", "Quiet Please")),
        GenrePlan("Drama", listOf("Lux Radio Theatre", "Cavalcade of America", "Screen Guild Theater"))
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

    /** The show of [shortlist] that the site lists under [genre]: same name first, then the shortest name containing it as words. */
    private fun resolve(cands: List<ClassicInfo>, shortlist: String): ClassicInfo? {
        val nw = norm(shortlist)
        if (nw.isEmpty()) return null
        return cands.firstOrNull { norm(it.name) == nw }
            ?: cands.filter { (" " + norm(it.name) + " ").contains(" $nw ") }.minByOrNull { it.name.length }
    }

    /**
     * Every show that may appear on Home: for each genre of [plan], all the shows of its shortlist that the site has (or,
     * when it has none of them, the genre's biggest show), then a few big shows of other genres that only fill a gap when a
     * genre has nothing at all. Worked out from the whole show directory, so it is kept for a week; [pickDaily] chooses from it.
     */
    fun candidatePool(all: List<ClassicInfo>, plan: List<GenrePlan> = PLAN): List<ClassicPick> {
        val out = ArrayList<ClassicPick>()
        val names = HashSet<String>()
        val planGenres = plan.map { it.genre }.toSet()
        for (p in plan) {
            val cands = all.filter { p.genre in it.genres }
            val found = p.preferred.mapNotNull { resolve(cands, it) }.distinctBy { it.name }.filter { it.name !in names }
            if (found.isNotEmpty()) {
                found.forEach { out.add(ClassicPick(it.name, p.genre)); names.add(it.name) }
            } else {
                val big = cands.filter { it.name !in names }
                    .sortedWith(compareBy<ClassicInfo> { c -> c.genres.count { it in planGenres } }.thenByDescending { it.count })
                    .firstOrNull()
                if (big != null) { out.add(ClassicPick(big.name, p.genre)); names.add(big.name) }
            }
        }
        var fill = 0
        for (s in all.sortedByDescending { it.count }) {
            if (fill >= 6) break
            val g = s.genres.firstOrNull { it !in planGenres } ?: continue
            if (s.name in names) continue
            out.add(ClassicPick(s.name, g)); names.add(s.name); fill++
        }
        return out
    }

    /**
     * "Show of the day": one more show of the pool for [seed], preferring one that is not among [today]'s six, so that the
     * card and the row never show the same thing. Null when the pool has no show of the plan's genres.
     */
    fun showOfTheDay(pool: List<ClassicPick>, today: List<ClassicPick>, seed: Long, plan: List<GenrePlan> = PLAN): ClassicPick? {
        val planGenres = plan.map { it.genre }.toSet()
        val own = pool.filter { it.genre in planGenres }
        val fresh = own.filter { c -> today.none { it.name == c.name } }
        val from = if (fresh.isNotEmpty()) fresh else own
        if (from.isEmpty()) return null
        return from[java.util.Random(seed * 17L + 7L).nextInt(from.size)]
    }

    /**
     * The six shows for one day: for each genre of [plan] one show of the pool, chosen by [seed] (the same all day, another
     * one the next day), never the same show twice. A genre with no show is skipped and the gap is filled from the pool's
     * other-genre shows. The favourite (first of the shortlist) is not treated differently: every show of the shortlist can come up.
     */
    fun pickDaily(pool: List<ClassicPick>, seed: Long, plan: List<GenrePlan> = PLAN, count: Int = 6): List<ClassicPick> {
        val out = ArrayList<ClassicPick>()
        val planGenres = plan.map { it.genre }.toSet()
        for (p in plan) {
            if (out.size >= count) break
            val cands = pool.filter { it.genre == p.genre && out.none { o -> o.name == it.name } }
            if (cands.isEmpty()) continue
            out.add(cands[java.util.Random(seed * 31L + p.genre.hashCode()).nextInt(cands.size)])
        }
        if (out.size < count) {
            for (c in pool.filter { it.genre !in planGenres }) {
                if (out.size >= count) break
                if (out.none { it.name == c.name }) out.add(c)
            }
        }
        return out
    }
}

/** Where a show is hosted and where to support it. */
class Credit(val name: String, val text: String, val url: String)

object CreditCore {
    val ECHO = Credit("RadioEchoes", "These shows come from RadioEchoes. Please support them by visiting radioechoes.com.", "https://radioechoes.com/?page=support")
    val ARCHIVE = Credit("Internet Archive", "This show is hosted by the Internet Archive, a non-profit library. Please support it by visiting archive.org.", "https://archive.org/donate")
    val OTRCAT = Credit("OTRCAT", "These episodes come from OTRCAT. Please support them by visiting otrcat.com.", "https://www.otrcat.com")
    val ALL = listOf(ECHO, ARCHIVE, OTRCAT)

    /** The credit for what is playing: "RADIOECHOES", "ARCHIVE" or "OTRCAT" (the names of the app's audio sources); none for live radio. */
    fun forSource(name: String): Credit? = when (name) {
        "RADIOECHOES" -> ECHO
        "ARCHIVE" -> ARCHIVE
        "OTRCAT" -> OTRCAT
        else -> null
    }
}

object EpisodeOrder {
    /** "1937.06.22", "1937.06", "1937.06.xx" or "1937" as a sortable number (1937_06_22); 0 parts when unknown; Int.MAX_VALUE when there is no year. */
    fun key(date: String): Int {
        val p = date.split(".", "-")
        val y = p.getOrNull(0)?.takeIf { it.length == 4 && it.all(Char::isDigit) }?.toInt() ?: return Int.MAX_VALUE
        val m = p.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 } ?: 0
        val d = p.getOrNull(2)?.toIntOrNull()?.takeIf { it in 1..31 } ?: 0
        return y * 10000 + m * 100 + d
    }

    /** Broadcast order: oldest first; episodes without a date stay at the end, and equal dates keep their order. */
    fun oldestFirst(eps: List<Episode>): List<Episode> = eps.sortedBy { key(it.date) }

    /** Newest first; episodes without a date stay at the end, and equal dates keep their order. */
    fun newestFirst(eps: List<Episode>): List<Episode> =
        eps.sortedWith(compareBy<Episode> { if (key(it.date) == Int.MAX_VALUE) 1 else 0 }.thenByDescending { key(it.date) })

    /** [mode]: 0 as listed, 1 oldest first, 2 newest first. */
    fun apply(eps: List<Episode>, mode: Int): List<Episode> = when (mode) {
        1 -> oldestFirst(eps)
        2 -> newestFirst(eps)
        else -> eps
    }
}

object PlayedCore {
    /** The episodes to list when "hide played" is on: those not marked played, plus the one playing now. */
    fun visible(eps: List<Episode>, playedIds: Collection<Int>, currentId: Int?): List<Episode> {
        if (playedIds.isEmpty()) return eps
        val played = playedIds.toHashSet()
        return eps.filter { it.id !in played || it.id == currentId }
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
