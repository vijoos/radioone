package com.radioechoes.app

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks reading "what is playing" from radio streams, and the helpers for recording a station. */
class IcyAndRecordingTest {
    private fun stream(metaInt: Int, vararg blocks: String): ByteArray {
        val o = ByteArrayOutputStream()
        for (b in blocks) {
            o.write(ByteArray(metaInt) { 7 })
            if (b.isEmpty()) {
                o.write(0)
            } else {
                val bytes = b.toByteArray()
                val len = (bytes.size + 15) / 16
                o.write(len)
                o.write(bytes)
                o.write(ByteArray(len * 16 - bytes.size))
            }
        }
        return o.toByteArray()
    }

    @Test
    fun streamTitle_isReadFromTheMetadataBlock() {
        assertEquals("Suspense - The Hitch-Hiker", IcyParse.streamTitle("StreamTitle='Suspense - The Hitch-Hiker';StreamUrl='';"))
        assertEquals("It's a Wonderful Life", IcyParse.streamTitle("StreamTitle='It's a Wonderful Life';"))
        assertEquals("", IcyParse.streamTitle("StreamTitle='';"))
        assertEquals("", IcyParse.streamTitle("nothing here"))
    }

    @Test
    fun readTitle_skipsEmptyBlocksAndGivesUpEventually() {
        assertEquals("Dragnet - The Big Set-Up", IcyParse.readTitle(ByteArrayInputStream(stream(8, "", "StreamTitle='Dragnet - The Big Set-Up';")), 8))
        assertEquals("", IcyParse.readTitle(ByteArrayInputStream(stream(8, "", "", "", "", "StreamTitle='too late';")), 8))
        assertEquals("", IcyParse.readTitle(ByteArrayInputStream(ByteArray(5)), 8))
        assertEquals("", IcyParse.readTitle(ByteArrayInputStream(ByteArray(0)), 0))
    }

    @Test
    fun nowPlaying_isTidiedAndPlaceholdersAreDropped() {
        assertEquals("Suspense - The Dark Tower", LiveParse.cleanNowPlaying("  Suspense  -  The Dark Tower ", "Some Station"))
        assertEquals("", LiveParse.cleanNowPlaying("some station", "Some Station"))
        assertEquals("", LiveParse.cleanNowPlaying("Unknown", "Some Station"))
    }

    @Test
    fun recordingFileNames_areSafeAndReadable() {
        val t = ZonedDateTime.of(2026, 12, 12, 15, 16, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        val name = RecordingCore.fileName("Antioch OTR!", t, "mp3", ZoneId.of("UTC"))
        assertEquals("Antioch_OTR_2026-12-12_1516.mp3", name)
        assertEquals("Antioch OTR" to "2026.12.12 15:16", RecordingCore.titleFromFileName(name))
        assertEquals("aac", RecordingCore.extensionFor("audio/aacp", "x"))
        assertEquals("mp3", RecordingCore.extensionFor("audio/mpeg", "x"))
        assertEquals("aac", RecordingCore.extensionFor(null, "http://a/b.aac?x=1"))
        assertEquals("mp3", RecordingCore.extensionFor(null, "http://a/b"))
    }

    @Test
    fun clock_showsMinutesAndHours() {
        assertEquals("0:05", RecordingCore.clock(5))
        assertEquals("23:41", RecordingCore.clock(23 * 60 + 41))
        assertEquals("1:02:03", RecordingCore.clock(3723))
        assertEquals("0:00", RecordingCore.clock(-4))
    }

    @Test
    fun copy_stopsWhenAskedOrWhenFull() {
        val src = ByteArray(100_000) { (it % 251).toByte() }
        val out = ByteArrayOutputStream()
        assertEquals(100_000L, RecordingCore.copy(ByteArrayInputStream(src), out, { false }))
        assertTrue(out.toByteArray().contentEquals(src))
        var calls = 0
        assertEquals(2 * 16384L, RecordingCore.copy(ByteArrayInputStream(src), ByteArrayOutputStream(), { calls++ >= 2 }))
        val capped = RecordingCore.copy(ByteArrayInputStream(src), ByteArrayOutputStream(), { false }, maxBytes = 20_000)
        assertTrue(capped in 20_000L..(20_000L + 16384))
    }
}
