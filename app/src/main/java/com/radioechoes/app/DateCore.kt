package com.radioechoes.app

/*
 * How dates are shown: day, month, year (the Indian order), e.g. 22/06/1937. No Android classes here, so it can be tested on a computer.
 */

/** An episode's date ("1937.06.22", "1937.06" or "1937") as "22/06/1937", "06/1937" or "1937"; empty when there is no year. */
fun fmtAired(d: String): String {
    val p = d.split(".", "-")
    val y = p.getOrNull(0)?.takeIf { it.length == 4 && it.all(Char::isDigit) } ?: return ""
    val m = p.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 } ?: return y
    val day = p.getOrNull(2)?.toIntOrNull()?.takeIf { it in 1..31 }
    return if (day != null) "%02d/%02d/%s".format(day, m, y) else "%02d/%s".format(m, y)
}

/**
 * For "This Day That Year": every show listed there first aired on today's day and month, so when the site gives only the year
 * (or the year and month) the card shows today's day and month with that year.
 */
fun fmtThisDay(d: String, todayDay: Int, todayMonth: Int): String {
    val full = fmtAired(d)
    if (full.length == 10) return full
    val y = Regex("^\\d{4}").find(d)?.value ?: return ""
    return "%02d/%02d/%s".format(todayDay, todayMonth, y)
}
