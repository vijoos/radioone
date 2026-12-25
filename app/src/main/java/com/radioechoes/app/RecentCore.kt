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
    )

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
