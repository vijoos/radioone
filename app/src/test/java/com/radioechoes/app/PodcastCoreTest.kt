package com.radioechoes.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastCoreTest {
    private val rss = """<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd" xmlns:content="http://purl.org/rss/1.0/modules/content/">
 <channel>
  <title>Old &amp; Gold Radio</title>
  <description>&lt;p&gt;Great shows from the &lt;b&gt;golden age&lt;/b&gt;.&lt;/p&gt;</description>
  <image><url>https://img.example.com/old.jpg</url><title>ignore me</title></image>
  <itunes:image href="https://img.example.com/cover.jpg"/>
  <item>
    <title>The Older Episode</title>
    <enclosure url="https://cdn.example.com/a.mp3" length="123" type="audio/mpeg"/>
    <guid>g-1</guid>
    <pubDate>Mon, 03 Mar 2025 08:00:00 +0000</pubDate>
    <itunes:duration>45:10</itunes:duration>
    <description>First one</description>
  </item>
  <item>
    <title>The Newer Episode</title>
    <enclosure url="https://cdn.example.com/b.m4a" type="audio/mp4"/>
    <pubDate>Tue, 10 Jun 2025 08:00:00 GMT</pubDate>
    <itunes:duration>1:02:03</itunes:duration>
    <itunes:image href="https://img.example.com/ep.jpg"/>
    <itunes:summary>Second one</itunes:summary>
  </item>
  <item>
    <title>No audio here</title>
    <description>trailer text only</description>
  </item>
 </channel>
</rss>"""

    @Test
    fun feed_isRead_newestFirst_andItemsWithoutAudioAreDropped() {
        val f = PodcastCore.parseFeed(rss)
        assertNotNull(f)
        assertEquals("Old & Gold Radio", f!!.title)
        assertEquals("Great shows from the golden age .", f.description.replace(Regex("\\s+"), " "))
        assertEquals("https://img.example.com/cover.jpg", f.image)
        assertEquals(listOf("The Newer Episode", "The Older Episode"), f.episodes.map { it.title })
        val newer = f.episodes[0]
        assertEquals("https://cdn.example.com/b.m4a", newer.audioUrl)
        assertEquals(3723, newer.durationSec)
        assertEquals("https://img.example.com/ep.jpg", newer.image)
        assertEquals("Second one", newer.description)
        assertEquals(2710, f.episodes[1].durationSec)
        assertEquals("g-1", f.episodes[1].guid)
        assertTrue(newer.publishedMs > f.episodes[1].publishedMs && f.episodes[1].publishedMs > 0)
    }

    @Test
    fun feedImage_fallsBackToTheChannelImageTag() {
        val f = PodcastCore.parseFeed(rss.replace("""<itunes:image href="https://img.example.com/cover.jpg"/>""", ""))
        assertEquals("https://img.example.com/old.jpg", f!!.image)
    }

    @Test
    fun notAFeed_isRefused() {
        assertNull(PodcastCore.parseFeed(""))
        assertNull(PodcastCore.parseFeed("<html><body>Not found</body></html>"))
        assertNull(PodcastCore.parseFeed("this is not xml at all"))
        assertNull(PodcastCore.parseFeed("<rss><nochannel/></rss>"))
        // a feed that defines its own entities (a way to attack the reader) is refused outright
        val evil = """<?xml version="1.0"?><!DOCTYPE rss [<!ENTITY x SYSTEM "file:///etc/passwd">]><rss><channel><title>&x;</title></channel></rss>"""
        assertNull(PodcastCore.parseFeed(evil))
    }

    @Test
    fun aByteOrderMarkAndLeadingSpaces_areTolerated() {
        assertNotNull(PodcastCore.parseFeed("\uFEFF  \n" + rss))
    }

    @Test
    fun episodes_becomeAppEpisodes_withStableIdsInTheirOwnBand() {
        val f = PodcastCore.parseFeed(rss)!!
        val e = PodcastCore.toEpisode(f, f.episodes[0])
        assertEquals("Old & Gold Radio", e.series)
        assertEquals("The Newer Episode", e.title)
        assertEquals("2025.06.10", e.date)
        assertEquals("01:02:03", e.duration)
        assertEquals("https://cdn.example.com/b.m4a", e.url)
        assertEquals("https://img.example.com/ep.jpg", e.art)
        assertEquals(e.id, PodcastCore.episodeId("https://cdn.example.com/b.m4a"))
        assertTrue(e.id <= PODCAST_ID_BASE && e.id > PODCAST_ID_BASE - 0x4000000)
        assertTrue(f.episodes.map { PodcastCore.episodeId(it.audioUrl) }.toSet().size == 2)
        // an episode with no picture of its own uses the podcast's
        val other = PodcastCore.toEpisode(f, f.episodes[1])
        assertEquals("https://img.example.com/cover.jpg", other.art)
    }

    @Test
    fun durationsAndDates_areUnderstood() {
        assertEquals(3723, PodcastCore.parseDuration("1:02:03"))
        assertEquals(2710, PodcastCore.parseDuration("45:10"))
        assertEquals(90, PodcastCore.parseDuration("90"))
        assertEquals(0, PodcastCore.parseDuration(""))
        assertEquals(0, PodcastCore.parseDuration("about an hour"))
        assertEquals("", PodcastCore.durationText(0))
        assertEquals("00:45:10", PodcastCore.durationText(2710))
        assertTrue(PodcastCore.parseDate("Tue, 10 Jun 2025 08:00:00 +0000") > 0)
        assertTrue(PodcastCore.parseDate("2025-06-10T08:00:00+0000") > 0)
        assertTrue(PodcastCore.parseDate("2025-06-10") > 0)
        assertEquals(0L, PodcastCore.parseDate("last Tuesday"))
        assertEquals("", PodcastCore.dateText(0))
        assertEquals("2025.06.10", PodcastCore.dateText(PodcastCore.parseDate("Tue, 10 Jun 2025 08:00:00 +0000")))
    }

    @Test
    fun newEpisodes_areThoseAfterTheLastSeenDate() {
        val f = PodcastCore.parseFeed(rss)!!
        val mid = f.episodes[1].publishedMs
        assertEquals(listOf("The Newer Episode"), PodcastCore.newer(f.episodes, mid).map { it.title })
        assertEquals(0, PodcastCore.newer(f.episodes, PodcastCore.newestMs(f.episodes)).size)
        assertEquals(2, PodcastCore.newer(f.episodes, 0L).size)
        assertEquals(0L, PodcastCore.newestMs(emptyList()))
    }

    @Test
    fun aFeedThatFailed_isHiddenForAWeek() {
        val now = 1_000_000_000_000L
        assertFalse(PodcastCore.isHidden(0L, now))
        assertTrue(PodcastCore.isHidden(now - 1000, now))
        assertTrue(PodcastCore.isHidden(now - PodcastCore.FAIL_HIDE_MS + 1, now))
        assertFalse(PodcastCore.isHidden(now - PodcastCore.FAIL_HIDE_MS - 1, now))
    }

    @Test
    fun list_isReadFromCsv_withQuotesBackticksAndNoDuplicates() {
        val csv = "name,description,url\r\n" +
            "Suspense (OTRR),\"The gold standard, with \"\"quotes\"\" inside.\",`https://otrr.org/rss/OTRR_Suspense_Singles.xml`\r\n" +
            "Same Feed Again,whatever,https://OTRR.org/rss/OTRR_Suspense_Singles.xml\r\n" +
            "No Address,none,\r\n" +
            "Bad Address,none,ftp://example.com/feed\r\n" +
            "Plain,Simple one,https://example.com/feed.xml\r\n"
        val l = PodcastCore.parseList(csv)
        assertEquals(listOf("Suspense (OTRR)", "Plain"), l.map { it.name })
        assertEquals("The gold standard, with \"quotes\" inside.", l[0].description)
        assertEquals("https://otrr.org/rss/OTRR_Suspense_Singles.xml", l[0].url)
        assertEquals(emptyList<PodcastInfo>(), PodcastCore.parseList(""))
    }

    @Test
    fun theBuiltInList_isReadable_hasNoBackticks_andNoRepeats() {
        val f = File("src/main/assets/podcasts.csv")
        val l = PodcastCore.parseList(f.readText())
        assertTrue("expected the whole list, got ${l.size}", l.size >= 140)
        assertEquals(l.size, l.map { it.url.lowercase() }.toSet().size)
        assertTrue(l.all { PodcastCore.isWebAddress(it.url) && !it.url.contains('`') && it.name.isNotBlank() })
        assertTrue(l.first().name.contains("OTRR"))
    }

    @Test
    fun search_needsEveryWord_andAddressesAreChecked() {
        val l = listOf(PodcastInfo("Suspense (OTRR)", "Tales of tension", "https://a.example/s"), PodcastInfo("Gunsmoke", "Dodge City westerns", "https://a.example/g"))
        assertEquals(2, PodCoreSearch(l, "").size)
        assertEquals(listOf("Gunsmoke"), PodCoreSearch(l, "dodge WESTERNS").map { it.name })
        assertEquals(0, PodCoreSearch(l, "dodge tension").size)
        assertTrue(PodcastCore.isWebAddress("`https://x.example/feed`"))
        assertFalse(PodcastCore.isWebAddress("example.com/feed"))
        assertFalse(PodcastCore.isWebAddress("https://has space.example"))
        assertEquals("example.com", PodcastCore.hostOf("https://www.example.com/a/b.xml"))
    }

    @Test
    fun checkingAFeed_removesOnlyWhatIsReallyGone() {
        val good = PodcastCore.parseFeed(rss)
        val empty = PodcastCore.parseFeed(rss.replace(Regex("<item>.*?</item>", RegexOption.DOT_MATCHES_ALL), ""))
        assertNotNull(empty)
        assertTrue(empty!!.episodes.isEmpty())
        // a feed that answers with episodes is fine
        assertEquals(FeedVerdict.OK, PodcastCore.judge(200, good, false))
        // an answer that is not a feed, or a feed without episodes, is a dead podcast
        assertEquals(FeedVerdict.DEAD, PodcastCore.judge(200, null, false))
        assertEquals(FeedVerdict.DEAD, PodcastCore.judge(200, empty, false))
        // the website says it is gone
        for (code in listOf(404, 410, 451)) assertEquals(FeedVerdict.DEAD, PodcastCore.judge(code, null, false))
        // busy, blocking or broken servers and bad connections are never a reason to remove anything
        for (code in listOf(0, 301, 400, 401, 403, 429, 500, 502, 503)) assertEquals(FeedVerdict.UNSURE, PodcastCore.judge(code, null, false))
        assertEquals(FeedVerdict.UNSURE, PodcastCore.judge(200, good, true))
        assertEquals(FeedVerdict.UNSURE, PodcastCore.judge(0, null, true))
    }

    private fun PodCoreSearch(l: List<PodcastInfo>, q: String) = PodcastCore.search(l, q)

    @Test
    fun failedUrls_areReadFromTheSavedKeys_andOnlyThose() {
        val keys = listOf("failed:http://b/feed", "name:http://b/feed", "seen:http://a/x", "failed:http://a/feed", "failed:", "autoRetryAt")
        assertEquals(listOf("http://a/feed", "http://b/feed"), PodcastCore.failedUrls(keys))
        assertEquals(0, PodcastCore.failedUrls(emptyList()).size)
    }

    @Test
    fun autoRetry_isDueWhenNeverRun_aWeekLater_orWhenTheClockWentBack() {
        val now = 1_800_000_000_000L
        assertTrue(PodcastCore.autoRetryDue(0L, now))
        assertFalse(PodcastCore.autoRetryDue(now - 1000, now))
        assertFalse(PodcastCore.autoRetryDue(now - PodcastCore.AUTO_RETRY_EVERY_MS + 1, now))
        assertTrue(PodcastCore.autoRetryDue(now - PodcastCore.AUTO_RETRY_EVERY_MS, now))
        assertTrue(PodcastCore.autoRetryDue(now + 5000, now))
    }
}
