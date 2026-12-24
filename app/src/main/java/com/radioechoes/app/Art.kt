package com.radioechoes.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.content.ContextCompat
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/** One piece of default artwork for each of the website's 21 genres (the illustrated covers in res/drawable-nodpi). */
object Art {
    val KEYS = listOf(
        "Adventure", "Comedy", "Detective", "Drama", "Espanol", "Historical", "Kids", "Miscellaneous", "Mystery", "News",
        "Patriotic", "Quiz", "Religion", "SciFi", "Soap", "Sports", "Talk", "Thriller", "Variety", "Western", "WW2"
    )

    /** Turns any genre wording (including the channel names) into one of the 21 genre keys. */
    fun key(genre: String): String {
        val g = genre.substringBefore(',').trim().lowercase().replace(Regex("[^a-z0-9]"), "")
        return when {
            g.isEmpty() -> "Miscellaneous"
            g == "scifi" || g == "sciencefiction" -> "SciFi"
            g == "horror" || g == "thriller" || g == "thrillers" -> "Thriller"
            g == "police" || g == "detectives" -> "Detective"
            g == "ww2" || g == "wwii" -> "WW2"
            g == "espanol" || g == "espaol" || g == "spanish" -> "Espanol"
            else -> KEYS.firstOrNull { it.lowercase() == g }
                ?: KEYS.firstOrNull { g.length >= 4 && it.lowercase().take(5) == g.take(5) }
                ?: "Miscellaneous"
        }
    }

    fun icon(key: String): String = when (key) {
        "Adventure" -> "compass"
        "Comedy" -> "comedy"
        "Detective" -> "detective"
        "Drama" -> "drama"
        "Espanol" -> "chat"
        "Historical" -> "scroll"
        "Kids" -> "balloon"
        "Mystery" -> "mystery"
        "News" -> "news"
        "Patriotic" -> "star"
        "Quiz" -> "bulb"
        "Religion" -> "book"
        "SciFi" -> "scifi"
        "Soap" -> "heart_o"
        "Sports" -> "ball"
        "Talk" -> "mic"
        "Thriller" -> "horror"
        "Variety" -> "shuffle"
        "Western" -> "western"
        "WW2" -> "plane"
        else -> "radio"
    }

    fun colors(key: String): Pair<Color, Color> = when (key) {
        "Adventure" -> Color(0xFF2F6B3D) to Color(0xFF173A22)
        "Comedy" -> Color(0xFFC48A1A) to Color(0xFF7A4E0C)
        "Detective" -> Color(0xFF2F4A7A) to Color(0xFF16233F)
        "Drama" -> Color(0xFF8A2F3F) to Color(0xFF4A1620)
        "Espanol" -> Color(0xFFB5452A) to Color(0xFF6E2414)
        "Historical" -> Color(0xFF7A6335) to Color(0xFF3F3219)
        "Kids" -> Color(0xFF2A9DA8) to Color(0xFF146068)
        "Mystery" -> Color(0xFF6A4FA3) to Color(0xFF352457)
        "News" -> Color(0xFF4A6275) to Color(0xFF26343F)
        "Patriotic" -> Color(0xFF2B3F8F) to Color(0xFF141F4F)
        "Quiz" -> Color(0xFFA3407F) to Color(0xFF541E41)
        "Religion" -> Color(0xFF9A7B3A) to Color(0xFF52401A)
        "SciFi" -> Color(0xFF1F7FA8) to Color(0xFF0E3E57)
        "Soap" -> Color(0xFFC25A7A) to Color(0xFF682A3D)
        "Sports" -> Color(0xFF5E8A2A) to Color(0xFF30470F)
        "Talk" -> Color(0xFF8A5A3A) to Color(0xFF472D1B)
        "Thriller" -> Color(0xFF9A2F2A) to Color(0xFF4C1210)
        "Variety" -> Color(0xFFD2603A) to Color(0xFF7A301A)
        "Western" -> Color(0xFFB5702F) to Color(0xFF6A3C12)
        "WW2" -> Color(0xFF5E6B3A) to Color(0xFF2F361C)
        else -> Color(0xFF5E6B73) to Color(0xFF30383D)
    }

    /** Real series covers found on the Internet Archive (series name, simplified -> "item/file"), from the catalog. */
    var covers by mutableStateOf<Map<String, String>>(emptyMap())

    /** The address of a series' real cover picture, or "" when none was found. */
    fun coverFor(series: String): String {
        if (series.isBlank()) return ""
        val p = covers[SiteMerge.norm(series)] ?: return ""
        return "https://archive.org/download/$p"
    }

    /** The picture address for an episode: its own cover if it has one, otherwise its series' cover, otherwise "". */
    fun artOf(ep: Episode): String = ep.art.ifBlank { coverFor(ep.series) }

    /**
     * The genre of an episode. If the episode's own genre is missing or not one we know, the show is looked up in
     * the website's series list (which fills in a moment after the app opens).
     */
    fun genreOf(ep: Episode): String {
        val own = ep.genre.trim()
        val direct = key(own)
        if (own.isNotEmpty() && (direct != "Miscellaneous" || own.equals("Miscellaneous", true))) return direct
        val fromSeries = SeriesDirectory.genreOf(ep.series)
        return if (fromSeries != null) key(fromSeries) else direct
    }

    private val STYLE_PREFIX = listOf("genre", "anime", "noir", "cine")

    /** The names of the picture styles to choose from in Settings. */
    val STYLE_NAMES = listOf("Illustrated", "Anime", "Noir", "Cinematic")
    private val styleCache = HashMap<String, Int>()

    /** The cover for a genre key in the chosen picture style; falls back to the Illustrated set if a picture is missing. */
    fun coverRes(ctx: Context, key: String, style: Int = Store.genreStyle): Int {
        if (style <= 0 || style >= STYLE_PREFIX.size) return coverRes(key)
        val name = STYLE_PREFIX[style] + "_" + key.lowercase()
        val id = styleCache.getOrPut(name) { ctx.resources.getIdentifier(name, "drawable", ctx.packageName) }
        return if (id != 0) id else coverRes(key)
    }

    /** The illustrated cover for a genre key (one of KEYS). */
    fun coverRes(key: String): Int = when (key) {
        "Adventure" -> R.drawable.genre_adventure
        "Comedy" -> R.drawable.genre_comedy
        "Detective" -> R.drawable.genre_detective
        "Drama" -> R.drawable.genre_drama
        "Espanol" -> R.drawable.genre_espanol
        "Historical" -> R.drawable.genre_historical
        "Kids" -> R.drawable.genre_kids
        "Mystery" -> R.drawable.genre_mystery
        "News" -> R.drawable.genre_news
        "Patriotic" -> R.drawable.genre_patriotic
        "Quiz" -> R.drawable.genre_quiz
        "Religion" -> R.drawable.genre_religion
        "SciFi" -> R.drawable.genre_scifi
        "Soap" -> R.drawable.genre_soap
        "Sports" -> R.drawable.genre_sports
        "Talk" -> R.drawable.genre_talk
        "Thriller" -> R.drawable.genre_thriller
        "Variety" -> R.drawable.genre_variety
        "Western" -> R.drawable.genre_western
        "WW2" -> R.drawable.genre_ww2
        else -> R.drawable.genre_miscellaneous
    }

    /** A picture file for the lock screen and notification: the genre cover, copied out of the app once. */
    fun fileUri(ctx: Context, key: String): Uri? = try {
        val folder = File(ctx.cacheDir, "art")
        folder.mkdirs()
        val f = File(folder, "cover_${Store.genreStyle}_$key.webp")
        if (!f.exists()) {
            ctx.resources.openRawResource(coverRes(ctx, key)).use { input -> f.outputStream().use { out -> input.copyTo(out) } }
        }
        if (Store.bwCovers) {
            // the lock screen and notification follow the black and white setting too
            val g = File(folder, "cover_${Store.genreStyle}_${key}_bw.png")
            Uri.fromFile(if (g.exists() || BwArt.greyCopy(f, g)) g else f)
        } else {
            Uri.fromFile(f)
        }
    } catch (e: Exception) {
        null
    }
}

val GreyFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** The filter that draws covers in black and white (or null for full colour), following the setting. */
@Composable
fun coverFilter(): ColorFilter? = if (Store.bwCovers) GreyFilter else null

/** The default artwork for a genre: its illustrated cover. */
@Composable
fun GenreArt(genre: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Image(
        painterResource(Art.coverRes(ctx, Art.key(genre))),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = coverFilter(),
        modifier = modifier
    )
}

/** The show's real cover from the Internet Archive when it has one, otherwise the genre artwork. */
@Composable
fun EpisodeArt(original: Episode, modifier: Modifier = Modifier) {
    val ep = if (!WrwCore.isWrw(original.url)) original else {
        val shows = original.title.split(" / ").map { it.replace("Adv.", "Adventures") }
        val show = shows.firstOrNull { Art.coverFor(it).isNotBlank() } ?: shows.firstOrNull { WrwCore.genreOf(it).isNotEmpty() } ?: shows.first()
        original.copy(series = show, genre = WrwCore.genreOf(show))
    }
    val genre = Art.genreOf(ep)
    val pic = Art.artOf(ep)
    if (pic.isBlank()) {
        // No cover from the Internet Archive: a public-domain picture from Wikimedia Commons if one was found.
        val found = rememberCommons(ep.series, !ep.isLive && Art.covers.isNotEmpty())
        if (found != null) CommonsImage(found, genre, modifier) else GenreArt(genre, modifier)
        return
    }
    SubcomposeAsyncImage(
        model = pic,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = coverFilter(),
        modifier = modifier,
        loading = { GenreArt(genre, Modifier.fillMaxSize()) },
        error = { GenreArt(genre, Modifier.fillMaxSize()) }
    )
}

/** A picture saved from Wikimedia Commons; the genre artwork shows while it loads or if the file cannot be read. */
@Composable
fun CommonsImage(found: CommonsArt.Found, genre: String, modifier: Modifier = Modifier) {
    SubcomposeAsyncImage(
        model = java.io.File(found.path),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = coverFilter(),
        modifier = modifier,
        loading = { GenreArt(genre, Modifier.fillMaxSize()) },
        error = { GenreArt(genre, Modifier.fillMaxSize()) }
    )
}

/** The credit line under a Commons picture (tap it to open the picture's page); nothing for any other picture. */
@Composable
fun CommonsCredit(ep: Episode, modifier: Modifier = Modifier) {
    if (ep.isLive || Art.artOf(ep).isNotBlank()) return
    val found = rememberCommons(ep.series, Art.covers.isNotEmpty()) ?: return
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    androidx.compose.material3.Text(
        "Picture: " + found.credit,
        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        maxLines = 2,
        modifier = modifier.then(
            if (found.pageUrl.startsWith("https://")) Modifier.clickable { uri.openUri(found.pageUrl) } else Modifier
        )
    )
}

/** A series' real cover from the Internet Archive when one was found, otherwise the genre artwork. */
@Composable
fun SeriesArt(series: String, genre: String, modifier: Modifier = Modifier) {
    val pic = Art.coverFor(series)
    if (pic.isBlank()) {
        val found = rememberCommons(series, Art.covers.isNotEmpty())
        if (found != null) CommonsImage(found, genre, modifier) else GenreArt(genre, modifier)
        return
    }
    SubcomposeAsyncImage(
        model = pic,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = coverFilter(),
        modifier = modifier,
        loading = { GenreArt(genre, Modifier.fillMaxSize()) },
        error = { GenreArt(genre, Modifier.fillMaxSize()) }
    )
}

class SeriesEntry(val name: String, val count: Int, val genres: List<String>)

/** Every series on the website with its genre(s) and episode count, from the 21 genre lists (saved for a day). */
object SeriesDirectory {
    private val lock = Mutex()
    private var list: List<SeriesEntry>? = null
    private val byNorm = HashMap<String, SeriesEntry>()

    /** Goes up when the list has been read, so screens showing artwork redraw with the right genre. */
    var loadedTick by mutableIntStateOf(0)
        private set

    fun genreOf(series: String): String? {
        if (loadedTick < 0) return null
        return byNorm[SiteMerge.norm(series)]?.genres?.firstOrNull()
    }

    suspend fun load(): List<SeriesEntry> = lock.withLock {
        list?.let { return@withLock it }
        val genres = LinkedHashMap<String, MutableList<String>>()
        val counts = HashMap<String, Int>()
        for (g in Site.loadGenres()) {
            try {
                for (s in Site.loadGenreSeries(g.key).series) {
                    genres.getOrPut(s.name) { ArrayList() }.add(g.key)
                    val c = s.count.replace(",", "").toIntOrNull() ?: 0
                    if (c > (counts[s.name] ?: 0)) counts[s.name] = c
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { }
            delay(60)
        }
        val out = genres.map { (n, gs) -> SeriesEntry(n, counts[n] ?: 0, gs) }.sortedBy { it.name.lowercase() }
        if (out.isNotEmpty()) {
            list = out
            out.forEach { byNorm[SiteMerge.norm(it.name)] = it }
            android.os.Handler(android.os.Looper.getMainLooper()).post { loadedTick++ }
        }
        out
    }
}

/** Live radio: the picture of the programme now on air, when its name is one we can match; otherwise the usual art. */
@Composable
fun LiveShowArt(ep: Episode, liveText: String, modifier: Modifier = Modifier) {
    val show = ShowName.showOf(liveText)
    val genre = SeriesDirectory.genreOf(show) ?: WrwCore.genreOf(show)
    if (show.isBlank() || (genre.isBlank() && Art.coverFor(show).isBlank())) {
        EpisodeArt(ep, modifier)
    } else {
        SeriesArt(show, genre, modifier)
        CommonsCredit(Episode(0, "", show, url = ""))
    }
}
