package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WrwCoreTest {
    @Test fun address() {
        assertEquals("http://www.radiospirits.com/wrwshows/wrw_12_03_26.mp3", WrwCore.url(LocalDate.of(2026, 12, 3)))
    }

    @Test fun showNames() {
        val html = "<b>Monday&nbsp;12-21</b><b>Red Skelton Show</b><br><font>Originally broadcast: 12/24/1950</font><b>Suspense</b><i>Some Episode</i>Original Air Date - 1/1/1946"
        assertEquals(listOf("Red Skelton Show", "Suspense"), WrwCore.parse(html)["12-21"])
    }

    @Test fun magnifierTriesShowAndEpisodeFirst() {
        assertEquals(listOf("Back For Christmas Suspense", "Suspense"), ShowName.queries(false, "Suspense", "Back For Christmas", ""))
    }

    @Test fun magnifierOnLiveUsesShowAlongWithEpisode() {
        assertEquals(listOf("Aunt Emma The Six Shooter", "The Six Shooter"), ShowName.queries(true, "", "Box", "The Six Shooter - Aunt Emma"))
        assertEquals(listOf("Suspense"), ShowName.queries(true, "", "Box", "Suspense"))
    }

    @Test fun magnifierDropsNumbers() {
        assertEquals("The Big Sleep", ShowName.wordsOnly("480112 The Big Sleep Ep 12"))
    }

    @Test fun genres() {
        assertEquals("Comedy", WrwCore.genreOf("Burns & Allen"))
        assertEquals("Thriller", WrwCore.genreOf("Suspense"))
        assertEquals("Detective", WrwCore.genreOf("Yours Truly, Johnny Dollar"))
    }

    @Test fun bothWaysOfFollowing() {
        assertEquals(FollowCore.BOTH, FollowCore.modeFor(true, true))
        assertEquals(FollowCore.BOTH, FollowCore.decode(FollowCore.encode(listOf(FollowCore.Follow("X", FollowCore.BOTH))))[0].mode)
        // a 4.1 reminder still waiting may still be recorded
        assertEquals(false, FollowCore.isDone(FollowCore.RECORD, "k", setOf("k"), setOf("k")))
        assertEquals(true, FollowCore.isDone(FollowCore.NOTIFY, "k", setOf("k"), setOf("k")))
    }
}
