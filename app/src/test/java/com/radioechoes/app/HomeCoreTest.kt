package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCoreTest {
    private fun st(name: String, standby: Boolean = false) =
        LiveStation(name, "Internet only", emptyList(), "http://x/$name", "Variety", standby)

    private fun show(name: String, count: Int, vararg genres: String) = ClassicInfo(name, genres.toList(), count)

    @Test
    fun classics_useTheWantedShowOfEachGenre_andLabelItWithThatGenre() {
        val all = listOf(
            show("The Jack Benny Program", 900, "Comedy"), show("Burns and Allen", 1200, "Comedy"),
            show("Dragnet", 500, "Detective"), show("Gunsmoke", 480, "Western"), show("Wild Wild West", 700, "Western"),
            show("X Minus One", 120, "SciFi"), show("Suspense", 1500, "Thriller", "Mystery"), show("Lux Radio Theatre", 800, "Drama")
        )
        val got = ClassicsCore.pickByGenre(all)
        assertEquals(listOf("Comedy", "Detective", "Western", "SciFi", "Thriller", "Drama"), got.map { it.genre })
        assertEquals(
            listOf("The Jack Benny Program", "Dragnet", "Gunsmoke", "X Minus One", "Suspense", "Lux Radio Theatre"),
            got.map { it.name }
        )
    }

    @Test
    fun classics_fallBackToTheBiggestShowOfTheGenre_andNeverRepeatAShow() {
        val all = listOf(
            show("Small Comedy", 10, "Comedy"), show("Big Comedy", 99, "Comedy"),
            show("Cowboys", 50, "Western", "Detective"), show("Detective Two", 20, "Detective"),
            show("Space", 5, "SciFi"), show("Chills", 8, "Thriller"), show("Plays", 7, "Drama")
        )
        val got = ClassicsCore.pickByGenre(all)
        assertEquals(6, got.size)
        assertEquals(got.map { it.name }.toSet().size, got.size)
        assertEquals("Big Comedy", got[0].name)
        // "Cowboys" is a Western; the Detective slot then takes the next detective show
        assertEquals("Cowboys", got.first { it.genre == "Western" }.name)
        assertEquals("Detective Two", got.first { it.genre == "Detective" }.name)
        assertEquals(got.map { it.genre }.toSet().size, got.size)
    }

    @Test
    fun classics_aGenreWithNoShows_isFilledFromAnotherGenre_andSmallListsWork() {
        val all = listOf(show("A", 5, "Comedy"), show("B", 4, "Detective"), show("C", 3, "Adventure"), show("D", 2, "Mystery"))
        val got = ClassicsCore.pickByGenre(all)
        assertEquals(listOf("A", "B", "C", "D"), got.map { it.name })
        assertEquals(got.map { it.genre }.toSet().size, got.size)
        assertEquals(0, ClassicsCore.pickByGenre(emptyList()).size)
        assertEquals("Sci-Fi", ClassicsCore.label("SciFi"))
    }

    @Test
    fun liveRow_isRecentFirst_thenLast_thenStarred_thenDailyPicks() {
        val all = (1..30).map { st("S$it", standby = it % 5 == 0) }
        val favs = listOf("http://x/S7", "http://x/S5", "http://x/S20")
        val recents = listOf("http://x/S12", "http://x/S3")
        val out = LiveRowCore.pick(all, recents, "http://x/S9", favs, 100L)
        assertEquals(6, out.size)
        assertEquals(listOf("S12", "S3", "S9", "S7"), out.take(4).map { it.title })
        // not alphabetical: the order of playing is kept
        assertEquals(listOf("S12", "S3"), out.take(2).map { it.title })
        assertEquals(out.map { it.url }.toSet().size, out.size)
    }

    @Test
    fun liveRow_recentsKeepTheirOrder_evenWhenThereAreSix() {
        val all = (1..30).map { st("S$it") }
        val recents = listOf("http://x/S30", "http://x/S2", "http://x/S17", "http://x/S9", "http://x/S1", "http://x/S25", "http://x/S4")
        val out = LiveRowCore.pick(all, recents, "", emptyList(), 5L)
        assertEquals(listOf("S30", "S2", "S17", "S9", "S1", "S25"), out.map { it.title })
    }

    @Test
    fun liveRow_sameSeedSameRow_newSeedNewRow_andSmallOrOddListsWork() {
        val all = (1..60).map { st("S$it") }
        val a = LiveRowCore.pick(all, emptyList(), "", emptyList(), 1L).map { it.title }
        assertEquals(a, LiveRowCore.pick(all, emptyList(), "", emptyList(), 1L).map { it.title })
        assertTrue(a != LiveRowCore.pick(all, emptyList(), "", emptyList(), 2L).map { it.title })
        assertEquals(6, a.size)
        assertEquals(2, LiveRowCore.pick(listOf(st("A"), st("B")), emptyList(), "", emptyList(), 1L).size)
        assertEquals(0, LiveRowCore.pick(emptyList(), listOf("http://x/A"), "http://x/A", listOf("http://x/A"), 1L).size)
        // a station that is no longer in the list is ignored; the same station is never shown twice
        val one = LiveRowCore.pick(listOf(st("A")), listOf("http://gone", "http://x/A"), "http://x/A", listOf("http://x/A"), 1L)
        assertEquals(1, one.size)
        assertFalse(one.isEmpty())
    }

    @Test
    fun classicsCache_keepsTheShowsBetweenLaunches() {
        val picks = listOf(ClassicPick("Dragnet", "Detective"), ClassicPick("X Minus One", "SciFi"), ClassicPick("The Jack Benny Program", "Comedy"))
        val text = ClassicsCache.encode(picks, 1_700_000_000_000L)
        val back = ClassicsCache.decode(text)
        assertEquals(1_700_000_000_000L, back!!.first)
        assertEquals(listOf("Dragnet", "X Minus One", "The Jack Benny Program"), back.second.map { it.name })
        assertEquals(listOf("Detective", "SciFi", "Comedy"), back.second.map { it.genre })
        // nothing, rubbish or a list without shows give nothing
        assertEquals(null, ClassicsCache.decode(""))
        assertEquals(null, ClassicsCache.decode("not a time\nA\tB"))
        assertEquals(null, ClassicsCache.decode("1700000000000\n"))
        // odd characters in a name cannot break the saved text
        val odd = ClassicsCache.decode(ClassicsCache.encode(listOf(ClassicPick("Tab\there\nand line", "Drama")), 5L))
        assertEquals(1, odd!!.second.size)
        assertEquals("Drama", odd.second[0].genre)
    }

    @Test
    fun classicsCache_isStaleAfterAWeek_orWhenTheClockWentBack() {
        val now = 10_000_000_000_000L
        assertFalse(ClassicsCache.isStale(now - 1000, now))
        assertFalse(ClassicsCache.isStale(now - ClassicsCache.MAX_AGE_MS + 1, now))
        assertTrue(ClassicsCache.isStale(now - ClassicsCache.MAX_AGE_MS, now))
        assertTrue(ClassicsCache.isStale(0L, now))
        assertTrue(ClassicsCache.isStale(now + 5000, now))
    }

    @Test
    fun ttlCache_givesBackFreshResultsOnly_andStaysSmall() {
        val c = TtlCache()
        val t0 = 1_000_000L
        c.put("a", t0, listOf(1, 2, 3))
        assertEquals(listOf(1, 2, 3), c.get<List<Int>>("a", t0 + 5_000, 600_000))
        assertEquals(null, c.get<List<Int>>("a", t0 + 600_000, 600_000))      // too old: gone
        assertEquals(null, c.get<List<Int>>("a", t0 + 5_000, 600_000))        // and stays gone
        assertEquals(null, c.get<String>("never", t0, 600_000))
        c.put("b", t0, "x")
        assertEquals(null, c.get<String>("b", t0 - 10, 600_000))              // a clock that went back is not trusted
        for (i in 1..200) c.put("k$i", t0 + i, i)
        var kept = 0
        for (i in 1..200) if (c.get<Int>("k$i", t0 + 300, 600_000) != null) kept++
        assertTrue("the cache must not grow without limit, kept $kept", kept <= 61)
        assertEquals(200, c.get<Int>("k200", t0 + 300, 600_000))
    }

    private val bigSite = listOf(
        show("The Jack Benny Program", 900, "Comedy"), show("Burns and Allen", 1200, "Comedy"), show("Fred Allen Show", 300, "Comedy"),
        show("Dragnet", 500, "Detective", "Police"), show("Sam Spade", 250, "Detective"), show("Nero Wolfe", 100, "Detective"),
        show("Gunsmoke", 480, "Western"), show("Have Gun Will Travel", 300, "Western"), show("Wild Wild West", 700, "Western"),
        show("X Minus One", 120, "SciFi"), show("Dimension X", 50, "SciFi"),
        show("Suspense", 1500, "Thriller", "Mystery"), show("The Whistler", 600, "Thriller"), show("Lights Out", 200, "Thriller", "Horror"),
        show("Lux Radio Theatre", 800, "Drama"), show("Cavalcade of America", 400, "Drama"),
        show("Cinnamon Bear", 26, "Children")
    )

    @Test
    fun pool_holdsTheShortlistShowsTheSiteHas_andNothingElseOfThosePlanGenres() {
        val pool = ClassicsCore.candidatePool(bigSite)
        val of = { g: String -> pool.filter { it.genre == g }.map { it.name } }
        assertEquals(listOf("The Jack Benny Program", "Burns and Allen", "Fred Allen Show"), of("Comedy"))
        assertEquals(listOf("Dragnet", "Sam Spade", "Nero Wolfe"), of("Detective"))
        assertEquals(listOf("Gunsmoke", "Have Gun Will Travel"), of("Western"))
        assertEquals(listOf("X Minus One", "Dimension X"), of("SciFi"))
        assertEquals(listOf("Suspense", "The Whistler", "Lights Out"), of("Thriller"))
        assertEquals(listOf("Lux Radio Theatre", "Cavalcade of America"), of("Drama"))
        assertFalse("Wild Wild West is not on a shortlist", pool.any { it.name == "Wild Wild West" })
    }

    @Test
    fun pool_usesTheBiggestShowWhenNoShortlistShowIsOnTheSite() {
        val site = listOf(show("Some Western A", 40, "Western"), show("Some Western B", 90, "Western"), show("Dragnet", 500, "Detective"))
        val pool = ClassicsCore.candidatePool(site)
        assertEquals(listOf("Some Western B"), pool.filter { it.genre == "Western" }.map { it.name })
    }

    @Test
    fun daily_oneShowPerGenre_inOrder_neverTwice_andSameAllDay() {
        val pool = ClassicsCore.candidatePool(bigSite)
        for (day in 20000L..20060L) {
            val a = ClassicsCore.pickDaily(pool, day)
            val b = ClassicsCore.pickDaily(pool, day)
            assertEquals(listOf("Comedy", "Detective", "Western", "SciFi", "Thriller", "Drama"), a.map { it.genre })
            assertEquals("same day, same shows", a.map { it.name }, b.map { it.name })
            assertEquals("no show twice", 6, a.map { it.name }.distinct().size)
            for (p in a) assertTrue("${p.name} must be in the pool for ${p.genre}", pool.any { it.name == p.name && it.genre == p.genre })
        }
    }

    @Test
    fun daily_changesFromDayToDay_andEveryShortlistShowComesUpSometime() {
        val pool = ClassicsCore.candidatePool(bigSite)
        val seen = HashSet<String>()
        val rows = HashSet<String>()
        for (day in 20000L..20400L) {
            val a = ClassicsCore.pickDaily(pool, day)
            rows.add(a.joinToString("|") { it.name })
            a.forEach { seen.add(it.name) }
        }
        assertTrue("the row must vary, saw ${rows.size} different rows", rows.size > 20)
        for (p in pool.filter { it.genre != "Children" }) assertTrue("${p.name} never came up", p.name in seen)
    }

    @Test
    fun daily_aGenreWithNoShowIsSkipped_andTheGapIsFilledFromOtherGenres() {
        val site = bigSite.filter { "Drama" !in it.genres }
        val pool = ClassicsCore.candidatePool(site)
        val a = ClassicsCore.pickDaily(pool, 20123L)
        assertEquals(6, a.size)
        assertFalse(a.any { it.genre == "Drama" })
        assertTrue(a.any { it.name == "Cinnamon Bear" || it.genre == "Children" })
        assertEquals(0, ClassicsCore.pickDaily(emptyList(), 1L).size)
        assertEquals(0, ClassicsCore.candidatePool(emptyList()).size)
    }

    @Test
    fun poolSurvivesTheCacheRoundTrip() {
        val pool = ClassicsCore.candidatePool(bigSite)
        val back = ClassicsCore.pickDaily(ClassicsCache.decode(ClassicsCache.encode(pool, 5L))!!.second, 20200L)
        assertEquals(ClassicsCore.pickDaily(pool, 20200L).map { it.name }, back.map { it.name })
    }

    @Test
    fun showOfTheDay_isNotInTodaysRow_whenAnotherShowIsAvailable_andSameAllDay() {
        val pool = ClassicsCore.candidatePool(bigSite)
        for (day in 20000L..20100L) {
            val row = ClassicsCore.pickDaily(pool, day)
            val a = ClassicsCore.showOfTheDay(pool, row, day)!!
            assertEquals(a.name, ClassicsCore.showOfTheDay(pool, row, day)!!.name)
            assertFalse("${a.name} is already in the row", row.any { it.name == a.name })
            assertTrue(pool.any { it.name == a.name })
        }
    }

    @Test
    fun showOfTheDay_fallsBackToAnyShow_andIsNullWithoutOne() {
        val pool = listOf(ClassicPick("Dragnet", "Detective"))
        val row = ClassicsCore.pickDaily(pool, 1L)
        assertEquals("Dragnet", ClassicsCore.showOfTheDay(pool, row, 1L)!!.name)
        assertEquals(null, ClassicsCore.showOfTheDay(emptyList(), emptyList(), 1L))
        assertEquals(null, ClassicsCore.showOfTheDay(listOf(ClassicPick("Cinnamon Bear", "Children")), emptyList(), 1L))
    }

    private fun ep(id: Int) = Episode(id, "t$id", "s")

    @Test
    fun hidePlayed_dropsPlayedEpisodes_butKeepsTheOnePlayingNow() {
        val eps = (1..5).map { ep(it) }
        assertEquals(listOf(1, 3, 5), PlayedCore.visible(eps, listOf(2, 4), null).map { it.id })
        assertEquals(listOf(1, 2, 3, 5), PlayedCore.visible(eps, listOf(2, 4), 2).map { it.id })
        assertEquals(eps.map { it.id }, PlayedCore.visible(eps, emptyList(), null).map { it.id })
        assertEquals(0, PlayedCore.visible(eps, listOf(1, 2, 3, 4, 5), null).size)
    }

    private fun dated(id: Int, date: String) = Episode(id, "t$id", "s", date)

    @Test
    fun broadcastOrder_isOldestFirst_undatedLast_andStableForEqualDates() {
        val eps = listOf(
            dated(1, "1948.03.02"), dated(2, ""), dated(3, "1937.06.22"), dated(4, "1948.03.02"),
            dated(5, "1937"), dated(6, "1948.xx.xx"), dated(7, "1937.06.xx"), dated(8, "1949.01.15")
        )
        assertEquals(listOf(5, 7, 3, 6, 1, 4, 8, 2), EpisodeOrder.oldestFirst(eps).map { it.id })
        assertEquals(0, EpisodeOrder.oldestFirst(emptyList()).size)
    }

    @Test
    fun broadcastOrderKey_readsTheSiteAndArchiveDateForms() {
        assertEquals(19370622, EpisodeOrder.key("1937.06.22"))
        assertEquals(19370600, EpisodeOrder.key("1937.06.xx"))
        assertEquals(19370000, EpisodeOrder.key("1937.xx.xx"))
        assertEquals(19370000, EpisodeOrder.key("1937"))
        assertEquals(Int.MAX_VALUE, EpisodeOrder.key(""))
        assertEquals(Int.MAX_VALUE, EpisodeOrder.key("unknown"))
    }

    @Test
    fun credits_pointToTheRightPlaces_andLiveRadioHasNone() {
        assertEquals("https://radioechoes.com/?page=support", CreditCore.forSource("RADIOECHOES")!!.url)
        assertEquals("https://archive.org/donate", CreditCore.forSource("ARCHIVE")!!.url)
        assertEquals("https://www.otrcat.com", CreditCore.forSource("OTRCAT")!!.url)
        assertEquals(null, CreditCore.forSource("LIVE"))
        assertEquals(null, CreditCore.forSource("NONE"))
        assertTrue(CreditCore.forSource("ARCHIVE")!!.text.contains("Internet Archive"))
        assertEquals(3, CreditCore.ALL.size)
        for (c in CreditCore.ALL) assertTrue(c.url.startsWith("https://") && c.text.isNotBlank())
    }

    @Test
    fun newestFirst_andModes() {
        val eps = listOf(dated(1, "1948.03.02"), dated(2, ""), dated(3, "1937.06.22"), dated(4, "1948.03.02"), dated(5, "1949.01.15"))
        assertEquals(listOf(5, 1, 4, 3, 2), EpisodeOrder.newestFirst(eps).map { it.id })
        assertEquals(listOf(3, 1, 4, 5, 2), EpisodeOrder.apply(eps, 1).map { it.id })
        assertEquals(listOf(5, 1, 4, 3, 2), EpisodeOrder.apply(eps, 2).map { it.id })
        assertEquals(listOf(1, 2, 3, 4, 5), EpisodeOrder.apply(eps, 0).map { it.id })
        assertEquals(listOf(1, 2, 3, 4, 5), EpisodeOrder.apply(eps, 7).map { it.id })
    }
}
