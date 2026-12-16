package com.radioechoes.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommonsParseTest {
    private fun page(
        index: Int, title: String, license: String, desc: String,
        mime: String = "image/jpeg", artist: String = "Jane Doe", nonFree: String = "", restrictions: String = "",
        cats: String = "", thumb: String = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/x.jpg/600px-x.jpg"
    ) = """
        "$index": {"pageid": $index, "ns": 6, "title": "$title", "index": $index,
          "imageinfo": [{"thumburl": "$thumb", "url": "https://upload.wikimedia.org/x.jpg",
            "descriptionurl": "https://commons.wikimedia.org/wiki/$title", "mime": "$mime",
            "extmetadata": {
              "LicenseShortName": {"value": "$license"}, "License": {"value": ""},
              "Artist": {"value": "<a href=\"//x\">$artist</a>"},
              "ImageDescription": {"value": "$desc"}, "NonFree": {"value": "$nonFree"},
              "Restrictions": {"value": "$restrictions"}, "Categories": {"value": "$cats"}}}]}
    """

    private fun answer(vararg pages: String) = "{\"query\": {\"pages\": {" + pages.joinToString(",") + "}}}"

    @Test
    fun publicDomainPictureWithTheShowNameAndRadio_isPicked_withCredit() {
        val p = CommonsParse.pick(
            answer(page(1, "File:The Shadow radio promo 1938.jpg", "Public domain", "Publicity photo for the radio drama The Shadow")),
            "The Shadow"
        )
        assertNotNull(p)
        assertTrue(p!!.thumbUrl.startsWith("https://upload.wikimedia.org/"))
        assertEquals("Jane Doe · Wikimedia Commons, public domain", p.credit)
        assertTrue(p.pageUrl.startsWith("https://commons.wikimedia.org/"))
    }

    @Test
    fun licencesThatNeedAnythingElse_areRefused() {
        for (lic in listOf("CC BY-SA 4.0", "CC BY 2.0", "GFDL", "Fair use", "")) {
            assertNull(lic, CommonsParse.pick(answer(page(1, "File:Dragnet radio cast.jpg", lic, "Dragnet radio cast")), "Dragnet"))
        }
        for (lic in listOf("Public domain", "CC0", "PD-US", "PD old", "CC-PD-Mark")) {
            assertNotNull(lic, CommonsParse.pick(answer(page(1, "File:Dragnet radio cast.jpg", lic, "Dragnet radio cast")), "Dragnet"))
        }
    }

    @Test
    fun nonFreeOrRestrictedOrWrongTypeOrWrongHost_areRefused() {
        val base = { extra: String -> answer(extra) }
        assertNull(CommonsParse.pick(base(page(1, "File:Dragnet radio.jpg", "Public domain", "Dragnet radio", nonFree = "true")), "Dragnet"))
        assertNull(CommonsParse.pick(base(page(1, "File:Dragnet radio.jpg", "Public domain", "Dragnet radio", restrictions = "trademarked")), "Dragnet"))
        assertNull(CommonsParse.pick(base(page(1, "File:Dragnet radio.svg", "Public domain", "Dragnet radio", mime = "image/svg+xml")), "Dragnet"))
        assertNull(CommonsParse.pick(base(page(1, "File:Dragnet radio.jpg", "Public domain", "Dragnet radio", thumb = "https://example.com/x.jpg")), "Dragnet"))
    }

    @Test
    fun theShowNameMustBeWholeWords_andRadioMustBeMentioned() {
        // the name inside another word, or no mention of radio: refused
        assertNull(CommonsParse.pick(answer(page(1, "File:Suspenseful radio set.jpg", "Public domain", "an old radio set")), "Suspense"))
        assertNull(CommonsParse.pick(answer(page(1, "File:Suspense film poster 1940.jpg", "Public domain", "Poster of the film Suspense")), "Suspense"))
        // the radio word can come from the categories
        assertNotNull(CommonsParse.pick(answer(page(1, "File:Suspense 1943.jpg", "Public domain", "Cast photo", cats = "Old-time radio programs")), "Suspense"))
    }

    @Test
    fun theBestSearchRankThatPassesWins() {
        val a = page(2, "File:Lights Out radio B.jpg", "Public domain", "Lights Out radio B")
        val bad = page(1, "File:Lights Out radio A.jpg", "CC BY-SA 3.0", "Lights Out radio A")
        val p = CommonsParse.pick(answer(a, bad), "Lights Out")
        assertEquals("File:Lights Out radio B.jpg", p!!.fileTitle)
    }

    @Test
    fun badAnswers_giveNothing() {
        assertNull(CommonsParse.pick("not json", "Dragnet"))
        assertNull(CommonsParse.pick("{\"batchcomplete\": \"\"}", "Dragnet"))
    }

    @Test
    fun whichShowsAreLookedUp_andTheSearchAddress() {
        assertTrue(CommonsParse.searchable("The Shadow"))
        assertFalse(CommonsParse.searchable(""))
        assertFalse(CommonsParse.searchable("Live radio · Chicago"))
        assertFalse(CommonsParse.searchable("X"))
        val u = CommonsParse.searchUrl("Dragnet (1949)")
        assertTrue(u.startsWith("https://commons.wikimedia.org/w/api.php?"))
        assertTrue(u.contains("Dragnet%22+radio") || u.contains("Dragnet%22%20radio"))
        assertFalse(u.contains("1949"))
    }
}
