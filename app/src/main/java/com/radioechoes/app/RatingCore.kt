package com.radioechoes.app

import org.json.JSONArray
import org.json.JSONObject

/*
 * Star ratings (1 to 5) and short notes on episodes, for the "My best" list. Each rating keeps a copy of the episode,
 * so the list can be played even when the episode is not in any other list. No Android classes here, so it can be tested on a computer.
 */
object RatingCore {
    class Rating(val ep: Episode, val stars: Int, val note: String, val atMs: Long)

    fun clamp(stars: Int): Int = stars.coerceIn(1, 5)

    /** "★★★☆☆" */
    fun starsText(n: Int): String = "★".repeat(clamp(n)) + "☆".repeat(5 - clamp(n))

    /** Adds the rating, replacing an earlier one for the same episode. */
    fun upsert(list: List<Rating>, r: Rating): List<Rating> = list.filter { it.ep.id != r.ep.id } + r

    fun remove(list: List<Rating>, id: Int): List<Rating> = list.filter { it.ep.id != id }

    /** Highest stars first; among equals, the most recently rated first. */
    fun best(list: List<Rating>): List<Rating> =
        list.sortedWith(compareByDescending<Rating> { it.stars }.thenByDescending { it.atMs })

    /** Ratings from [incoming] for episodes that are not rated yet. */
    fun merge(current: List<Rating>, incoming: List<Rating>): List<Rating> =
        current + incoming.filter { n -> current.none { it.ep.id == n.ep.id } }.distinctBy { it.ep.id }

    fun toJson(r: Rating): JSONObject =
        JSONObject().put("ep", Backup.episodeJson(r.ep)).put("n", clamp(r.stars)).put("note", r.note).put("at", r.atMs)

    fun fromJson(o: JSONObject): Rating =
        Rating(Backup.episodeFrom(o.getJSONObject("ep")), clamp(o.optInt("n", 3)), o.optString("note"), o.optLong("at"))

    fun encode(list: List<Rating>): String {
        val a = JSONArray()
        list.forEach { a.put(toJson(it)) }
        return a.toString()
    }

    fun decode(text: String): List<Rating> = try {
        val a = JSONArray(text)
        (0 until a.length()).map { fromJson(a.getJSONObject(it)) }
    } catch (e: Exception) {
        emptyList()
    }
}
