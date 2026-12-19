package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks reading the Internet Archive's answers (search results, item file lists) and merging the Series list. */
class ArchiveParseTest {
    @Test
    fun searchAddress_hasEveryWordAndNothingWhenEmpty() {
        val u = ArchiveParse.searchUrl("Boston Blackie!", 2)!!
        assertTrue(u.contains("title%3A%28boston+AND+blackie%29"))
        assertTrue(u.contains("page=2") && u.contains("rows=50") && u.contains("output=json"))
        assertNull(ArchiveParse.searchUrl("  !! ", 1))
    }

    @Test
    fun searchWords_leaveOutLittleWords() {
        assertEquals(listOf("fred", "allen", "show"), ArchiveParse.terms("The Fred Allen Show"))
        assertEquals(listOf("adventures", "maisie"), ArchiveParse.terms("The Adventures of Maisie"))
        assertEquals(listOf("the", "of"), ArchiveParse.terms("The of"))
    }

    @Test
    fun searchAnswer_isRead_evenWhenTitleIsAListOrMissing() {
        val s = """{"response":{"numFound":123,"docs":[
          {"identifier":"a","title":"Boston Blackie Singles","downloads":1166119},
          {"identifier":"b","title":["Boston Blackie 2","x"],"downloads":"55"},
          {"identifier":"c"},{"title":"no id"}]}}"""
        val h = ArchiveParse.parseSearch(s)
        assertEquals(123, h.total)
        assertEquals(3, h.items.size)
        assertEquals(1166119L, h.items[0].downloads)
        assertEquals("Boston Blackie 2", h.items[1].title)
        assertEquals(55L, h.items[1].downloads)
        assertEquals("c", h.items[2].title)
    }

    @Test
    fun seriesList_mergesBothSourcesAndSortsByName() {
        val norm = { x: String -> x.lowercase().replace(Regex("[^a-z0-9]"), "").removePrefix("the") }
        val rows = ArchiveParse.mergeSeries(
            listOf(SeriesEntry("The Shadow", 300, listOf("Mystery")), SeriesEntry("Dragnet", 90, listOf("Detective"))),
            listOf(ArchiveShow("Shadow", "shadow", 80), ArchiveShow("Boston Blackie", "bb", 40)),
            norm
        )
        assertEquals(listOf("Boston Blackie", "Dragnet", "The Shadow"), rows.map { it.name })
        assertEquals("Internet Archive", rows[0].availability())
        assertEquals("RadioEchoes", rows[1].availability())
        assertEquals("RadioEchoes + Internet Archive", rows[2].availability())
    }

    @Test
    fun indexShows_withTooFewItemsAreLeftOut() {
        val idx = """{"shows":[{"name":"Suspense","key":"suspense","items":120},{"name":"Rare","key":"rare","items":2},{"name":"","items":50}]}"""
        assertEquals(listOf("Suspense"), ArchiveParse.parseIndex(idx).map { it.name })
    }

    @Test
    fun dates_areFoundInFileNames() {
        assertEquals("1949.08.04", ArchiveParse.dateFrom("Suspense_1949-08-04_Ep123"))
        assertEquals("1952.04.26", ArchiveParse.dateFrom("Gunsmoke_520426_001_Billy"))
        assertEquals("1937.11.11", ArchiveParse.dateFrom("Calling All Cars 37-11-11 Title"))
        assertEquals("", ArchiveParse.dateFrom("cbsrmt-74-02-08-33-conspiracy"))
    }

    @Test
    fun itemFiles_becomeEpisodes_skippingCopiesAndTinyClips() {
        val item = """{"files":[
          {"name":"cover.jpg","source":"original","format":"JPEG"},
          {"name":"__ia_thumb.jpg","source":"original","format":"JPEG"},
          {"name":"Boston_Blackie_490804_The_Ring.mp3","source":"original","format":"VBR MP3","length":"1790.5","title":"The Ring"},
          {"name":"Boston_Blackie_490804_The_Ring_64kb.mp3","source":"derivative","format":"64Kbps MP3","length":"1790.5"},
          {"name":"Boston_Blackie_490811_Dead_Man.mp3","source":"original","format":"VBR MP3","length":"29:41"},
          {"name":"promo.mp3","source":"original","format":"VBR MP3","length":"45"},
          {"name":"notes.txt","source":"original","format":"Text"}]}"""
        val eps = ArchiveParse.parseItem(item, "OTRR_Boston", "Boston Blackie", "Boston Blackie Singles")
        assertEquals(2, eps.size)
        assertEquals("The Ring", eps[0].title)
        assertEquals("1949.08.04", eps[0].date)
        assertEquals("https://archive.org/download/OTRR_Boston/Boston_Blackie_490804_The_Ring.mp3", eps[0].url)
        assertEquals("https://archive.org/download/OTRR_Boston/cover.jpg", eps[0].art)
        assertEquals("1949.08.11", eps[1].date)
        assertTrue(eps.all { it.id < 0 && !it.isLive })
    }

    @Test
    fun singleFileItem_usesTheItemTitle() {
        val one = ArchiveParse.parseItem("""{"files":[{"name":"a b.mp3","source":"original","length":"1800"}]}""", "x", "S", "My Item Title")
        assertEquals(1, one.size)
        assertEquals("My Item Title", one[0].title)
        assertTrue(one[0].url.endsWith("/a%20b.mp3"))
    }

    @Test
    fun dateFrom_readsMonthNames() {
        assertEquals("1947.03.02", ArchiveParse.dateFrom("Suspense March 2, 1947 Cabin B-13"))
        assertEquals("1947.03.02", ArchiveParse.dateFrom("Dragnet 2nd Mar 1947"))
        assertEquals("1949.12.25", ArchiveParse.dateFrom("Lux Radio Theatre Dec-25-1949"))
        assertEquals("", ArchiveParse.dateFrom("Marching 1947 band"))
        assertEquals("", ArchiveParse.dateFrom("Dec 45 1949"))
    }

    @Test
    fun itemDate_usesTheArchivesDate_notTheUploadDate() {
        fun root(meta: String) = org.json.JSONObject("{\"metadata\":{$meta}}")
        assertEquals("1948.03.02", ArchiveParse.itemDate(root("\"date\":\"1948-03-02\"")))
        assertEquals("1948.03.02", ArchiveParse.itemDate(root("\"date\":\"1948-03-02T00:00:00Z\"")))
        assertEquals("1948.03", ArchiveParse.itemDate(root("\"date\":\"1948-03\"")))
        assertEquals("1948", ArchiveParse.itemDate(root("\"date\":\"1948\"")))
        assertEquals("", ArchiveParse.itemDate(root("\"publicdate\":\"2012-05-06 10:11:12\"")))
        assertEquals("", ArchiveParse.itemDate(root("\"date\":\"2011\"")))
        assertEquals("", ArchiveParse.itemDate(org.json.JSONObject("{}")))
    }

    @Test
    fun parseItem_aOneEpisodeItemTakesTheItemDate_butARunOfEpisodesDoesNot() {
        val one = ArchiveParse.parseItem(
            """{"metadata":{"date":"1948-03-02"},"files":[{"name":"abc123.mp3","source":"original","length":"1800"}]}""", "x", "S", "My Item"
        )
        assertEquals("1948.03.02", one[0].date)
        val run = ArchiveParse.parseItem(
            """{"metadata":{"date":"1948"},"files":[{"name":"a1.mp3","source":"original","length":"1800"},{"name":"a2.mp3","source":"original","length":"1800"}]}""", "x", "S", "My Item"
        )
        assertEquals(listOf("", ""), run.map { it.date })
        val named = ArchiveParse.parseItem(
            """{"metadata":{"date":"1999"},"files":[{"name":"Suspense_1949-08-04_Ep1.mp3","source":"original","length":"1800"}]}""", "x", "S", "My Item"
        )
        assertEquals("1949.08.04", named[0].date)
    }

    @Test
    fun thumbUrl_isTheArchivesPictureAddress() {
        assertEquals("https://archive.org/services/img/OTRR_Boston", ArchiveParse.thumbUrl("OTRR_Boston"))
        assertEquals("https://archive.org/services/img/a%20b", ArchiveParse.thumbUrl("a b"))
    }
}
