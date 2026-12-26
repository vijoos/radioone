package com.radioechoes.app

/** "Recently played" lists from Online Radio Box, for stations that publish no timetable. */
object RecentCore {
    data class Item(val time: String, val title: String)

    private val pages = mapOf(
        "ROK Classic Adventure Stories" to "uk/rokclassicadventurestories",
        "ROK Classic Crime and Suspense Channel" to "uk/rokclassiccrimesuspensechannel",
        "ROK Classic Drama" to "uk/rokclassicdrama",
        "ROK Classic Mystery" to "uk/rokclassicmystery",
        "ROK Classic Science Fiction Channel" to "uk/rokclassicsciencefiction",
        "ROK Classic Saturn X" to "uk/rokclassicsaturnx",
        "ROK Classic Comedy Gold" to "uk/rokclassiccomedygold",
        "ROK Classic British Comedy 1" to "uk/rokclassicbritishcomedy1",
        "ROK Classic British Comedy 2" to "uk/rokclassicbritishcomedy2",
        "ROK Classic Nostalgia Lane" to "uk/rokclassicnostalgialane",
        "ROK Classic Americen Comedy" to "uk/rokclassiccomedy",
        "ROK Classic Jazz Central" to "uk/rokclassicjazzcentral",
        "Hanks Old Time Radio" to "us/hanksoldtimeradio",
        "Bygolly Old Time Radio" to "us/bygollyoldtimeradio",
        "Conyers Old Time 600 AM" to "us/conyersotr",
        "Old Time Radio USA" to "us/oldtimeradiousa",
        "Mystery and Suspense Radio Network" to "us/mysteryandsuspense",
        "Yesterday USA Radio Red" to "us/yesterdayusaradiored",
        "1640 A.M. America OTR Comedy" to "us/amamericasotrcomedychannel",
        "Wild West OTR Channel" to "us/wildwestoldtime",
        "Crime Fighter Detectives" to "us/crimefighterdetectives",
        "Crimetime Old Time Radio" to "us/crimetime",
        "Crime Time Radio USA" to "us/crimetimeusa",
        "Audio Noir" to "us/audionoir",
        "Amazing Tales" to "us/amazingtales",
        "American Legend Old Time Radio" to "us/americanlegend",
        "Box Old Time Radio" to "uk/boxoldtime",
        "Fibber McGee and Molly" to "us/fibbermcgeeandmolly",
        "CRAGG Horror and Halloween" to "us/cultradioagogo",
        "History Radio org" to "dk/historyradioorg",
        "Vintage Broadcast" to "us/vintagebroadcast",
        "WHAX Spinning Old Time and Big Band" to "us/whax",
        "Yesterday USA Radio Blue" to "us/yesterdayusaradioblue",
        "CJNU 107.9 FM" to "ca/cjnu",
        "Classic Old Time Radio" to "es/classicoldtime",
        "1940s Station" to "uk/1940sradiocom",
        "ROK Classic Crime Radio UK" to "uk/rokclassiccrimesuspensechannel",
        "Hanks Gumshoe OTR" to "us/hanksgumshoeotr",
        "AM 1580 Rumsey Retro Radio" to "ca/rumseyretro",
        "Rumsey Retro" to "ca/rumseyretro",
        "KCEA 89.1 FM" to "us/kcea",
        "WZQR Gold Big Band" to "us/wzqrbigbands",
        "The UK 1940s" to "uk/theuk1940s",
        "Old Time Crimetime" to "us/crimetime",
        "OTR Now Radio Program" to "us/otrnowradioprogram",
        "Old Time Tales Channel" to "us/amamericasotrcomedychannel",
        "ROK Classic American Classic" to "uk/rokclassicamericanclassics",
        "ROK Classic Classical" to "uk/rokclassical",
        "ROK Classic Old Time Gold Radio Channel" to "uk/rokclassicoldtimegoldchannel",
        "Saturn X Radio Radio Network" to "uk/rokclassicsaturnx",
        "Vintage Rokit 1940s" to "uk/rokclassic1940s",
    )

    private val pasted = Regex("^(?:https?://)?(?:www\\.)?onlineradiobox\\.com/([a-z]{2}/[A-Za-z0-9_-]+)(?:[/?#].*)?$")

    /** A pasted Online Radio Box link as its playlist page, or null if it is not a station link. */
    fun fromLink(text: String): String? = pasted.find(text.trim())?.let { "https://onlineradiobox.com/${it.groupValues[1]}/playlist/" }

    /** Stations whose list or timetable is on a site the app cannot read: button label and address. */
    fun webFor(station: String): Pair<String, String>? = when (station) {
        "Mushroom Escape" -> "Open schedule" to "http://mushroomfm.com/escape"
        "CJNU 107.9 FM" -> "Open schedule" to "https://www.cjnu.ca/?p=5171"
        "Relic Radio On The Air" -> "Open recently played" to "https://liveradious.com/58194-relic-radio.html"
        "The 30s and 40s M4D Radio" -> "Open recently played" to "https://radiostay.com/station/90083"
        else -> null
    }

    fun pageFor(station: String): String? = pages[station]?.let { "https://onlineradiobox.com/$it/playlist/" }

    private val time = Regex("^(\\d{1,2}:\\d{2}|Live)\\b")
    private val noise = Regex("ADWTAG|THIS STATION|Station ID|Channel ID|Crime Fighter Detective|1640radio|^Advert|Old Time Radio In|Vintage Advert", RegexOption.IGNORE_CASE)

    /** Table rows of a playlist page to programmes, newest first, without adverts or repeats. */
    fun items(rows: List<List<String>>, count: Int): List<Item> = rows.mapNotNull { row ->
        if (row.size < 2) return@mapNotNull null
        val at = time.find(row[0].trim())?.value ?: return@mapNotNull null
        val title = row[1].trim()
        if (title.isEmpty() || noise.containsMatchIn(title)) null else Item(at, title)
    }.distinctBy { it.title }.take(count)
}
