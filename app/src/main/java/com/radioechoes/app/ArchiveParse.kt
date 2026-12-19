package com.radioechoes.app

import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

/*
 * The Internet Archive side of Browse and Search: building search addresses and reading the Archive's answers.
 * No Android classes are used here (only org.json), so it can be tested on a plain computer.
 */

/** One Internet Archive item found by a search. An item can hold a single episode or a whole run of them. */
class ArchiveItem(val identifier: String, val title: String, val downloads: Long)

class ArchiveHits(val items: List<ArchiveItem>, val total: Int)

/** A show found in the monthly Internet Archive index (assets/series_index.json). */
class ArchiveShow(val name: String, val key: String, val items: Int)

/** One line of the Series list: a show that is on RadioEchoes, on the Internet Archive, or on both. */
class SeriesLine(val name: String, val siteCount: Int, val archiveItems: Int, val genres: List<String>) {
    val onSite: Boolean get() = siteCount > 0
    val onArchive: Boolean get() = archiveItems > 0

    /** "RadioEchoes", "Internet Archive" or "RadioEchoes + Internet Archive". */
    fun availability(): String = when {
        onSite && onArchive -> "RadioEchoes + Internet Archive"
        onSite -> "RadioEchoes"
        else -> "Internet Archive"
    }
}

object ArchiveParse {
    const val COLLECTION = "oldtimeradio"
    const val PAGE_SIZE = 50

    /** The words of a search that can go into the Archive's query; empty when nothing usable was typed. */
    fun terms(q: String): List<String> {
        val all = q.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim().split(' ').filter { it.length >= 2 }
        // Little words like "the" or "of" are dropped (titles often leave them out), unless nothing else is left.
        val main = all.filter { it !in SMALL_WORDS }
        return (if (main.isNotEmpty()) main else all).take(6)
    }

    private val SMALL_WORDS = setOf("the", "an", "of", "and", "in", "on", "to", "with", "for", "at", "is", "or")

    /** The address for one page (1, 2, ...) of results, most downloaded first; null when the search has no usable words. */
    fun searchUrl(q: String, page: Int): String? {
        val t = terms(q)
        if (t.isEmpty()) return null
        val query = "collection:$COLLECTION AND mediatype:audio AND title:(" + t.joinToString(" AND ") + ")"
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        return "https://archive.org/advancedsearch.php?q=" + enc(query) +
            "&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=downloads" +
            "&sort%5B%5D=" + enc("downloads desc") +
            "&rows=$PAGE_SIZE&page=${maxOf(1, page)}&output=json"
    }

    private fun text(o: JSONObject, key: String): String {
        val v = o.opt(key)
        return when (v) {
            is JSONArray -> if (v.length() > 0) v.optString(0, "") else ""
            null -> ""
            else -> if (v == JSONObject.NULL) "" else v.toString()
        }.trim()
    }

    /** Reads the answer to a search. */
    fun parseSearch(json: String): ArchiveHits {
        val resp = JSONObject(json).optJSONObject("response") ?: return ArchiveHits(emptyList(), 0)
        val docs = resp.optJSONArray("docs")
        val out = ArrayList<ArchiveItem>()
        if (docs != null) {
            for (i in 0 until docs.length()) {
                val d = docs.optJSONObject(i) ?: continue
                val id = text(d, "identifier")
                if (id.isEmpty()) continue
                val title = text(d, "title").ifEmpty { id.replace('_', ' ') }
                out.add(ArchiveItem(id, title, text(d, "downloads").toDoubleOrNull()?.toLong() ?: 0L))
            }
        }
        return ArchiveHits(out, resp.optInt("numFound", out.size))
    }

    /** Reads the monthly index of Archive shows; shows with fewer than [minItems] items are left out as noise. */
    fun parseIndex(json: String, minItems: Int = 3): List<ArchiveShow> {
        val arr = JSONObject(json).optJSONArray("shows") ?: return emptyList()
        val out = ArrayList<ArchiveShow>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name", "").trim()
            val items = o.optInt("items", 0)
            if (name.isEmpty() || items < minItems) continue
            out.add(ArchiveShow(name, o.optString("key", ""), items))
        }
        return out
    }

    /** Joins the website's series list and the Archive's shows into one list, sorted by name. */
    fun mergeSeries(site: List<SeriesEntry>, archive: List<ArchiveShow>, norm: (String) -> String): List<SeriesLine> {
        val onArchive = HashMap<String, Int>()
        for (a in archive) {
            val k = norm(a.name)
            if (k.isNotEmpty()) onArchive[k] = maxOf(onArchive[k] ?: 0, a.items)
        }
        val out = ArrayList<SeriesLine>()
        val used = HashSet<String>()
        for (s in site) {
            val k = norm(s.name)
            used.add(k)
            out.add(SeriesLine(s.name, maxOf(1, s.count), onArchive[k] ?: 0, s.genres))
        }
        for (a in archive) {
            val k = norm(a.name)
            if (k.isEmpty() || !used.add(k)) continue
            out.add(SeriesLine(a.name, 0, onArchive[k] ?: a.items, emptyList()))
        }
        return out.sortedBy { it.name.lowercase().removePrefix("the ") }
    }

    private fun secs(v: String): Int {
        val s = v.trim()
        if (s.isEmpty()) return 0
        return try {
            if (s.contains(':')) s.split(':').fold(0.0) { acc, p -> acc * 60 + p.toDouble() }.toInt() else s.toDouble().toInt()
        } catch (e: NumberFormatException) {
            0
        }
    }

    private fun validDay(m: Int, d: Int) = m in 1..12 && d in 1..31

    /** Finds a broadcast date in a file name or title and returns it as "YYYY.MM.DD", or "" when there is none. */
    fun dateFrom(s: String): String {
        Regex("(?<!\\d)(19[2-6]\\d|20\\d\\d)[-._ /](\\d{2})[-._ /](\\d{2})(?!\\d)").find(s)?.let {
            val (y, m, d) = it.destructured
            if (validDay(m.toInt(), d.toInt())) return "$y.$m.$d"
        }
        Regex("(?<!\\d)(\\d{2})[-._](\\d{2})[-._](\\d{2})(?!\\d)").find(s)?.let {
            val (y, m, d) = it.destructured
            if (y.toInt() in 25..65 && validDay(m.toInt(), d.toInt())) return "19$y.$m.$d"
        }
        Regex("(?<!\\d)(\\d{2})(\\d{2})(\\d{2})(?!\\d)").find(s)?.let {
            val (y, m, d) = it.destructured
            if (y.toInt() in 25..65 && validDay(m.toInt(), d.toInt())) return "19$y.$m.$d"
        }
        // "March 2, 1947", "Mar 2 1947" and "2 March 1947"
        Regex("(?i)(?<![a-z])(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\.?[ ._-]+(\\d{1,2})(?:st|nd|rd|th)?,?[ ._-]+(19[2-6]\\d)(?!\\d)").find(s)?.let {
            val (mon, d, y) = it.destructured
            monthNo(mon)?.let { m -> if (validDay(m, d.toInt())) return "%s.%02d.%02d".format(y, m, d.toInt()) }
        }
        Regex("(?i)(?<!\\d)(\\d{1,2})(?:st|nd|rd|th)?[ ._-]+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\.?,?[ ._-]+(19[2-6]\\d)(?!\\d)").find(s)?.let {
            val (d, mon, y) = it.destructured
            monthNo(mon)?.let { m -> if (validDay(m, d.toInt())) return "%s.%02d.%02d".format(y, m, d.toInt()) }
        }
        return ""
    }

    private fun monthNo(three: String): Int? =
        listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec").indexOf(three.lowercase()).let { if (it < 0) null else it + 1 }

    /**
     * The date the Archive itself gives for an item ("date" in its details, never the upload date): a full date, a month, or just
     * a year, as "YYYY.MM.DD", "YYYY.MM" or "YYYY". Empty when there is none or it does not look like a radio date (1920 to 1989).
     */
    fun itemDate(root: JSONObject): String {
        val raw = text(root.optJSONObject("metadata") ?: return "", "date")
        if (raw.isEmpty()) return ""
        val full = dateFrom(raw)
        if (full.isNotEmpty()) return full
        Regex("^(19[2-8]\\d)-(\\d{2})(?!\\d)").find(raw)?.let { if (it.groupValues[2].toInt() in 1..12) return it.groupValues[1] + "." + it.groupValues[2] }
        Regex("^(19[2-8]\\d)(?!\\d)").find(raw)?.let { return it.groupValues[1] }
        return ""
    }

    /** The Archive's own small picture of an item (a cover when it has one, otherwise a generated tile). */
    fun thumbUrl(identifier: String): String = "https://archive.org/services/img/" + URLEncoder.encode(identifier, "UTF-8").replace("+", "%20")

    /** Reads an item's file list and returns its playable episodes (MP3 files of two minutes or more). */
    fun parseItem(json: String, identifier: String, series: String, itemTitle: String): List<Episode> {
        val root = JSONObject(json)
        val files = root.optJSONArray("files") ?: return emptyList()
        val images = ArrayList<String>()
        val mp3 = LinkedHashMap<String, JSONObject>()
        for (i in 0 until files.length()) {
            val f = files.optJSONObject(i) ?: continue
            val name = f.optString("name", "")
            val low = name.lowercase()
            val format = f.optString("format", "").uppercase()
            if (f.optString("source", "") == "original" && (format == "JPEG" || format == "PNG" || format == "GIF") && !name.startsWith("__ia_")) {
                images.add(name)
            }
            if (!low.endsWith(".mp3") || Regex("_\\d+kb\\.mp3$").containsMatchIn(low)) continue
            if (secs(f.optString("length", "")) < 120) continue
            val stem = name.substringBeforeLast('.')
            val have = mp3[stem]
            if (have == null || (have.optString("source", "") != "original" && f.optString("source", "") == "original")) mp3[stem] = f
        }
        val art = images.sortedBy { if (Regex("cover|front|folder|art|poster", RegexOption.IGNORE_CASE).containsMatchIn(it)) 0 else 1 }
            .firstOrNull()?.let { "https://archive.org/download/$identifier/" + enc(it) }.orEmpty()
        val one = mp3.size == 1
        // Only a one-episode item can use the item's own date for its episode; a run of episodes would all get the same date.
        val itemDay = if (one) itemDate(root) else ""
        return mp3.values.sortedBy { it.optString("name", "").lowercase() }.map { f ->
            val name = f.optString("name", "")
            val stem = name.substringAfterLast('/').substringBeforeLast('.')
            val tag = f.optString("title", "").trim()
            val title = when {
                tag.isNotEmpty() -> tag
                one && itemTitle.isNotBlank() -> itemTitle
                else -> stem.replace('_', ' ').trim()
            }
            val url = "https://archive.org/download/$identifier/" + enc(name)
            Episode(
                id = -1 - (url.hashCode() and 0x3fffffff),
                title = title,
                series = series,
                date = dateFrom("$name $title").ifEmpty { itemDay },
                duration = secs(f.optString("length", "")).let { "%d:%02d:%02d".format(it / 3600, it % 3600 / 60, it % 60) },
                url = url,
                art = art
            )
        }
    }

    /** Percent-encodes a file name for an address, keeping the folder slashes. */
    private fun enc(name: String): String = name.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
}
