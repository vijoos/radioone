package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCoreTest {
    private fun st(name: String, standby: Boolean = false) =
        LiveStation(name, "Internet only", emptyList(), "http://x/$name", "Variety", standby)

    @Test
    fun classics_matchTheWantedNames_evenWithExtrasInTheSiteName() {
        val avail = listOf("Escape", "Gunsmoke", "The Shadow", "Dragnet", "Suspense", "X Minus One", "Lights Out")
        assertEquals(ClassicsCore.DEFAULT_SIX, ClassicsCore.pick(avail, ClassicsCore.DEFAULT_SIX))
        // a site name with an extra word still matches, and the shortest such name wins
        val odd = listOf("Gunsmoke (Radio)", "Gunsmoke Gold Edition", "Shadow", "Dragnet 1950")
        val got = ClassicsCore.pick(odd, listOf("Gunsmoke", "The Shadow", "Dragnet"), 3)
        assertEquals(listOf("Gunsmoke (Radio)", "Shadow", "Dragnet 1950"), got)
    }

    @Test
    fun classics_fillGapsFromTheListAndNeverRepeat() {
        val avail = listOf("Aaa", "Bbb", "Ccc", "Ddd", "Eee", "Fff", "Ggg", "Dragnet")
        val got = ClassicsCore.pick(avail, ClassicsCore.DEFAULT_SIX)
        assertEquals(6, got.size)
        assertEquals(got.toSet().size, got.size)
        assertEquals("Dragnet", got.first())
        assertEquals(listOf("Aaa", "Bbb"), ClassicsCore.pick(listOf("Aaa", "Bbb"), ClassicsCore.DEFAULT_SIX))
        assertEquals(emptyList<String>(), ClassicsCore.pick(emptyList(), ClassicsCore.DEFAULT_SIX))
    }

    @Test
    fun liveRow_putsStarredFirst_thenLastPlayed_thenWorkingOnes() {
        val all = (1..30).map { st("S$it", standby = it % 5 == 0) }
        val favs = listOf("http://x/S7", "http://x/S5", "http://x/S20")
        val out = LiveRowCore.pick(all, favs, "http://x/S3", 100L)
        assertEquals(6, out.size)
        // working favourites, then the standby ones, then the last played
        assertEquals(listOf("S7", "S5", "S20", "S3"), out.take(4).map { it.title })
        assertTrue(out.drop(4).none { it.standby })
        assertEquals(out.map { it.url }.toSet().size, out.size)
    }

    @Test
    fun liveRow_sameSeedSameRow_newSeedNewRow_andSmallListsWork() {
        val all = (1..60).map { st("S$it") }
        val a = LiveRowCore.pick(all, emptyList(), "", 1L).map { it.title }
        assertEquals(a, LiveRowCore.pick(all, emptyList(), "", 1L).map { it.title })
        assertTrue(a != LiveRowCore.pick(all, emptyList(), "", 2L).map { it.title })
        assertEquals(6, a.size)
        assertEquals(2, LiveRowCore.pick(listOf(st("A"), st("B")), emptyList(), "", 1L).size)
        assertEquals(0, LiveRowCore.pick(emptyList(), listOf("http://x/A"), "http://x/A", 1L).size)
        // a favourite that is not in the list is ignored; the last played is only used once
        val one = LiveRowCore.pick(listOf(st("A")), listOf("http://x/A", "http://nowhere"), "http://x/A", 1L)
        assertEquals(1, one.size)
        assertFalse(one.isEmpty())
    }
}
