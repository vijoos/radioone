package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkCoreTest {
    private fun ep(id: Int) = Episode(id, "Show $id", "Series", "1948.03.02", "00:29:30", "", "Thriller", "https://x/$id.mp3")

    @Test
    fun labels_areMinutesAndSeconds_orHours() {
        assertEquals("0:00", BookmarkCore.label(0))
        assertEquals("12:34", BookmarkCore.label(754_000))
        assertEquals("1:02:03", BookmarkCore.label(3_723_000))
        assertEquals("0:00", BookmarkCore.label(-5))
    }

    @Test
    fun newBookmarksGoFirst_andADoubleTapSavesOnce() {
        var l = BookmarkCore.add(emptyList(), ep(1), 60_000, 1L)
        l = BookmarkCore.add(l, ep(2), 10_000, 2L)
        assertEquals(listOf(2, 1), l.map { it.ep.id })
        l = BookmarkCore.add(l, ep(1), 62_000, 3L)          // within five seconds of the first: replaces it
        assertEquals(listOf(1, 2), l.map { it.ep.id })
        assertEquals(62_000L, l[0].posMs)
        l = BookmarkCore.add(l, ep(1), 200_000, 4L)          // far from it: a second bookmark in the same episode
        assertEquals(3, l.size)
    }

    @Test
    fun theListIsCapped_removalWorks_andMergingSkipsRepeats() {
        var l: List<Bookmark> = emptyList()
        for (i in 1..(BookmarkCore.MAX + 20)) l = BookmarkCore.add(l, ep(i), 0, i.toLong())
        assertEquals(BookmarkCore.MAX, l.size)
        assertEquals(BookmarkCore.MAX + 20, l[0].ep.id)
        val gone = BookmarkCore.remove(l, l[0])
        assertEquals(BookmarkCore.MAX - 1, gone.size)
        val have = listOf(Bookmark(ep(1), 10_000, 1L))
        val inc = listOf(Bookmark(ep(1), 12_000, 2L), Bookmark(ep(1), 90_000, 3L), Bookmark(ep(2), 12_000, 4L))
        assertEquals(listOf(90_000L, 12_000L), BookmarkCore.missing(have, inc).map { it.posMs })
        assertTrue(BookmarkCore.missing(have, emptyList()).isEmpty())
    }
}
