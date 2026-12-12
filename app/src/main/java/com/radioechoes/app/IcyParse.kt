package com.radioechoes.app

import java.io.InputStream

/*
 * Reading "what is playing now" straight from a radio stream (Icecast / Shoutcast "ICY" metadata).
 * No Android classes here, so it can be tested on a plain computer.
 */
object IcyParse {

    /** Pulls the title out of a metadata block such as `StreamTitle='Artist - Song';StreamUrl='';`. */
    fun streamTitle(block: String): String {
        val key = "StreamTitle='"
        val a = block.indexOf(key)
        if (a < 0) return ""
        val start = a + key.length
        var end = block.indexOf("';", start)
        if (end < 0) end = block.lastIndexOf('\'').let { if (it >= start) it else block.length }
        return block.substring(start, end).trim()
    }

    private fun readFully(input: InputStream, n: Int): ByteArray? {
        val buf = ByteArray(n)
        var got = 0
        while (got < n) {
            val r = input.read(buf, got, n - got)
            if (r < 0) return null
            got += r
        }
        return buf
    }

    /**
     * Reads a stream that carries a metadata block every [metaInt] bytes and returns the first non-empty title,
     * looking at no more than [maxBlocks] blocks. Returns "" when there is none.
     */
    fun readTitle(input: InputStream, metaInt: Int, maxBlocks: Int = 4): String {
        if (metaInt <= 0) return ""
        for (i in 0 until maxBlocks) {
            if (readFully(input, metaInt) == null) return ""
            val lenByte = input.read()
            if (lenByte < 0) return ""
            val len = lenByte * 16
            if (len == 0) continue
            val block = readFully(input, len) ?: return ""
            val title = streamTitle(String(block, Charsets.UTF_8).trimEnd('\u0000'))
            if (title.isNotEmpty()) return title
        }
        return ""
    }
}
