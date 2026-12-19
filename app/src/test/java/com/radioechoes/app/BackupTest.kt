package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val a = Episode(1, "The Hungry Dead", "Inner Sanctum", "1948.03.02", "00:29:30", "6 MB", "Thriller")
    private val b = Episode(2, "Trapped In The Sky", "Thunderbirds", "1990.11.05", "00:23:53", "5 MB", "Adventure",
        "https://example.org/b.mp3", listOf("re://episode/2"))
    private val c = Episode(3, "Cat Wife", "Lights Out", "1942.01.02", "00:29:00", "6 MB", "Thriller")

    @Test
    fun exportThenParse_keepsEverything() {
        val text = Backup.export(listOf(a, b), listOf("Dragnet"), listOf(Playlist("Night", listOf(c))), listOf(5, 6))
        val d = Backup.parse(text)
        assertEquals(listOf(a, b), d.favorites)
        assertEquals(listOf("Dragnet"), d.favSeries)
        assertEquals("Night", d.playlists[0].name)
        assertEquals(listOf(c), d.playlists[0].eps)
        assertEquals(listOf(5, 6), d.played)
        assertEquals(listOf("re://episode/2"), d.favorites[1].alts)
    }

    @Test
    fun favouriteStations_surviveABackup_andOldBackupsStillLoad() {
        val text = Backup.export(listOf(a), emptyList(), emptyList(), emptyList(), listOf("http://x/1", "https://y/2"))
        assertEquals(listOf("http://x/1", "https://y/2"), Backup.parse(text).favStations)
        // a backup made before 2.5 has no station list
        val old = Backup.export(listOf(a), emptyList(), emptyList(), emptyList())
        val stripped = org.json.JSONObject(old).apply { remove("favStations") }.toString()
        assertEquals(emptyList<String>(), Backup.parse(stripped).favStations)
    }

    @Test
    fun followedPodcastsAndRecentStations_surviveABackup_andOldBackupsWithBookmarksStillLoad() {
        val text = Backup.export(
            listOf(a), emptyList(), emptyList(), emptyList(), emptyList(),
            listOf("https://f.example/1.xml"), listOf("https://f.example/mine.xml"), listOf("http://s/1", "http://s/2")
        )
        val d = Backup.parse(text)
        assertEquals(listOf("https://f.example/1.xml"), d.followedFeeds)
        assertEquals(listOf("https://f.example/mine.xml"), d.customFeeds)
        assertEquals(listOf("http://s/1", "http://s/2"), d.recentStations)
        // a backup made before 3.0 has none of these and still loads
        val old = org.json.JSONObject(text).apply { remove("followedFeeds"); remove("customFeeds"); remove("recentStations") }.toString()
        val d2 = Backup.parse(old)
        assertTrue(d2.followedFeeds.isEmpty() && d2.customFeeds.isEmpty() && d2.recentStations.isEmpty())
        // a backup made before this version has a bookmarks list; it is simply ignored
        val withBookmarks = org.json.JSONObject(text).put("bookmarks", org.json.JSONArray("[{\"ep\":{},\"p\":1,\"at\":2}]")).toString()
        assertEquals(listOf("https://f.example/1.xml"), Backup.parse(withBookmarks).followedFeeds)
    }

    @Test
    fun removedPodcasts_surviveABackup() {
        val text = Backup.export(
            listOf(a), emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), listOf("https://dead.example/1.xml", "https://dead.example/2.xml")
        )
        assertEquals(listOf("https://dead.example/1.xml", "https://dead.example/2.xml"), Backup.parse(text).removedFeeds)
        val old = org.json.JSONObject(text).apply { remove("removedFeeds") }.toString()
        assertTrue(Backup.parse(old).removedFeeds.isEmpty())
    }

    @Test
    fun mergeEpisodes_skipsOnesYouAlreadyHave() {
        assertEquals(listOf(a, b, c), Backup.mergeEpisodes(listOf(a, b), listOf(b, c, c)))
    }

    @Test
    fun mergePlaylists_combinesByNameIgnoringCase() {
        val merged = Backup.mergePlaylists(
            listOf(Playlist("Night", listOf(a))),
            listOf(Playlist("night", listOf(a, b)), Playlist("Day", listOf(c)))
        )
        assertEquals(2, merged.size)
        assertEquals(listOf(a, b), merged[0].eps)
        assertEquals("Day", merged[1].name)
    }

    @Test
    fun parse_rejectsFilesThatAreNotBackups() {
        var failed = false
        try { Backup.parse("{\"hello\": 1}") } catch (e: Exception) { failed = true }
        assertTrue(failed)
    }
}

class EpisodeKeyTest {
    @Test
    fun sameShowAndDate_matchAcrossSpellings() {
        val x = Episode(1, "A", "Lux Radio Theatre", "1946.12.16")
        val y = Episode(-5, "Different title", "Lux Radio Theater", "1946.12.16")
        assertEquals(x.matchKey(), y.matchKey())
    }

    @Test
    fun differentDates_doNotMatch() {
        val x = Episode(1, "A", "The Shadow", "1938.10.02")
        val y = Episode(2, "A", "Shadow", "1938.10.09")
        assertFalse(x.matchKey() == y.matchKey())
    }

    @Test
    fun partialDates_fallBackToTheTitle() {
        val x = Episode(1, "Buried Alive", "The Hermit's Cave", "1940.xx.xx")
        val y = Episode(2, "Buried  Alive!", "Hermits Cave", "1940.xx.xx")
        assertEquals(x.matchKey(), y.matchKey())
    }
}
