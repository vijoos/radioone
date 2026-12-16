package com.radioechoes.app

import java.net.URLEncoder
import org.json.JSONObject

/*
 * Pictures for shows that have no cover: asking Wikimedia Commons, and deciding which answer (if any) may be used.
 * Only public-domain / CC0 pictures are accepted, and only when the show's name appears in the picture's own title,
 * description or categories together with the word "radio". No Android classes here, so it can be tested on a computer.
 */
class CommonsPick(
    /** A 600-pixel-wide copy of the picture on upload.wikimedia.org. */
    val thumbUrl: String,
    /** The picture's page on Commons (where its author and licence are written). */
    val pageUrl: String,
    /** The line shown under the picture, e.g. "Jane Doe · Wikimedia Commons, public domain". */
    val credit: String,
    val fileTitle: String
)

object CommonsParse {
    private const val API = "https://commons.wikimedia.org/w/api.php"
    private val IMAGE_TYPES = setOf("image/jpeg", "image/png", "image/webp")

    /** The show name without bracketed extras such as "(1937)". */
    fun cleanName(series: String): String = series.replace(Regex("\\([^)]*\\)"), " ").replace(Regex("\\s+"), " ").trim()

    /** Lower case, letters and digits only, single spaces, without a leading "the". */
    fun norm(s: String): String {
        val t = s.lowercase().replace("&", " and ").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        return t.removePrefix("the ").trim()
    }

    /** Only real show names are looked up (not blanks, very short names or the live stations). */
    fun searchable(series: String): Boolean {
        val n = norm(cleanName(series))
        if (n.length < 4) return false
        if (series.startsWith("Live radio", ignoreCase = true)) return false
        return true
    }

    /** The web address that asks Commons for raster pictures matching "<show> radio" (a few results, with licence details). */
    fun searchUrl(series: String): String {
        val q = "\"" + cleanName(series) + "\" radio filetype:bitmap"
        fun e(s: String) = URLEncoder.encode(s, "UTF-8")
        return API + "?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=10" +
            "&gsrsearch=" + e(q) +
            "&prop=imageinfo&iiprop=" + e("url|mime|extmetadata") + "&iiurlwidth=600" +
            "&iiextmetadatafilter=" + e("LicenseShortName|License|Artist|ImageDescription|NonFree|Restrictions|Categories")
    }

    fun stripHtml(s: String): String =
        s.replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#039;", "'")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ").trim()

    /** True only for public domain and CC0 (not for CC BY, CC BY-SA, GFDL or anything else). */
    fun isPublicDomain(shortName: String, license: String): Boolean {
        fun ok(x: String): Boolean {
            val t = x.trim().lowercase()
            if (t.isEmpty()) return false
            return t.startsWith("public domain") || t.startsWith("cc0") || t.startsWith("cc-pd") ||
                t == "pd" || t.startsWith("pd-") || t.startsWith("pd ")
        }
        return ok(shortName) || ok(license)
    }

    /** The whole show name appears as separate words in [haystack], and the text mentions radio. */
    fun matches(series: String, haystack: String): Boolean {
        val n = norm(cleanName(series))
        if (n.length < 4) return false
        val h = " " + norm(haystack) + " "
        return h.contains(" $n ") && h.contains("radio")
    }

    fun creditLine(artist: String): String {
        val a = stripHtml(artist).replace("\t", " ").replace("|", " ").trim().take(80)
        return if (a.isEmpty()) "Wikimedia Commons, public domain" else "$a · Wikimedia Commons, public domain"
    }

    /** The best acceptable picture in a Commons answer (best search rank first), or null when none may be used. */
    fun pick(json: String, series: String): CommonsPick? {
        val pages = try {
            JSONObject(json).optJSONObject("query")?.optJSONObject("pages")
        } catch (e: Exception) {
            null
        } ?: return null
        val list = ArrayList<Pair<Int, JSONObject>>()
        val keys = pages.keys()
        while (keys.hasNext()) {
            val p = pages.optJSONObject(keys.next()) ?: continue
            list.add((if (p.has("index")) p.optInt("index", 9999) else 9999) to p)
        }
        for ((_, p) in list.sortedBy { it.first }) {
            val ii = p.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            if (ii.optString("mime") !in IMAGE_TYPES) continue
            val thumb = ii.optString("thumburl").ifEmpty { ii.optString("url") }
            if (!thumb.startsWith("https://upload.wikimedia.org/")) continue
            val meta = ii.optJSONObject("extmetadata")
            fun m(k: String): String = meta?.optJSONObject(k)?.optString("value").orEmpty()
            if (!isPublicDomain(m("LicenseShortName"), m("License"))) continue
            if (m("NonFree").equals("true", ignoreCase = true)) continue
            if (m("Restrictions").isNotBlank()) continue
            val title = p.optString("title").removePrefix("File:").substringBeforeLast('.')
            val hay = title + " " + stripHtml(m("ImageDescription")) + " " + stripHtml(m("Categories").replace('|', ' '))
            if (!matches(series, hay)) continue
            return CommonsPick(thumb, ii.optString("descriptionurl"), creditLine(m("Artist")), p.optString("title"))
        }
        return null
    }
}
