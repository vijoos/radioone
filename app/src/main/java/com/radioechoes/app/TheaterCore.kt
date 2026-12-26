package com.radioechoes.app

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Theater Channel's daily line-up: half hours from midnight US Eastern, repeating at noon. */
object TheaterCore {
    const val STATION = "Theater Channel"
    private val zone = ZoneId.of("America/New_York")
    private val week = ("Suspense|Superman / Ma Perkins|Prime Time|Prime Time|Prime Time|Prime Time|Jack Benny|Amos & Andy|Soap Time|Soap Time|" +
        "Fibber McGee & Molly|Fibber McGee & Molly|Great Gildersleeve|Great Gildersleeve|Dragnet|Sam Spade|Gunsmoke|FBI|Sherlock Holmes|" +
        "Philip Marlowe|Inner Sanctum|My Favorite Husband|Romance|Aunt Mary / Vic & Sade").split("|")
    private val saturday = ("Martin & Lewis|The Life of Riley|Father Knows Best|Duffy's Tavern|Academy Award|Breakfast in Hollywood|Jack Benny|" +
        "Amos & Andy|The Saint|Our Miss Brooks|Cavalcade of America|Cavalcade of America|Command Performance|Jubilee|Good News|Good News|" +
        "Information Please|Quiz Kids|The Navy Lark|Dad's Army|Fear of Four|My Word|Beyond Our Ken|Mystery Is My Hobby").split("|")
    private val sunday = ("Treasures Old and New|Treasures Old and New|Same Time Same Station|Same Time Same Station|Same Time Same Station|" +
        "Same Time Same Station|Jack Benny|Amos & Andy|Lux Radio Theater|Lux Radio Theater|Mr. & Mrs. North|The Halls of Ivy|Richard Diamond|" +
        "Burns & Allen|Screen Guild Theater|Misc. OTR|Escape|Misc. OTR|The Black Museum|Information Please|The Big Show|The Big Show|" +
        "The Big Show|Bob & Ray").split("|")

    /** The programme on now and those of the next eight days; repeats of a show are joined. */
    fun upcoming(now: Long): List<GridCore.Slot> {
        val today: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val all = ArrayList<GridCore.Slot>()
        for (d in -1L..8L) {
            val date = today.plusDays(d)
            val list = when (date.dayOfWeek) { DayOfWeek.SATURDAY -> saturday; DayOfWeek.SUNDAY -> sunday; else -> week }
            for (half in 0 until 48) {
                val start = date.atTime(half / 2, half % 2 * 30).atZone(zone).toInstant().toEpochMilli()
                var show = list[half % 24]
                if (show == "Prime Time" && date.dayOfWeek == DayOfWeek.MONDAY) show = "Prime Time: Mystery"
                if (show == "Prime Time" && date.dayOfWeek == DayOfWeek.TUESDAY) show = "Prime Time: Detective"
                all.add(GridCore.Slot(start, show))
            }
        }
        val first = all.indexOfLast { it.start <= now }.coerceAtLeast(0)
        val out = ArrayList<GridCore.Slot>()
        for (s in all.drop(first)) if (out.lastOrNull()?.show != s.show) out.add(s)
        return out
    }
}
