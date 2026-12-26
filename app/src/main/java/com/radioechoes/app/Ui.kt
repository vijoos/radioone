package com.radioechoes.app

import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.filled.Replay
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.ColorScheme
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import android.app.Activity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.res.painterResource
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- theme

private val WhiteScheme = lightColorScheme(
    primary = Color(0xFF3949AB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3E7FA),
    onPrimaryContainer = Color(0xFF111A4D),
    secondary = Color(0xFF5C6BC0),
    secondaryContainer = Color(0xFFE8EAF6),
    onSecondaryContainer = Color(0xFF1A2050),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFF6F7F9),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE9ECF1),
    onSurfaceVariant = Color(0xFF44474F),
    outline = Color(0xFF74777F)
)

private val BlackScheme = darkColorScheme(
    primary = Color(0xFF9DB7FF),
    onPrimary = Color(0xFF0B1B4D),
    primaryContainer = Color(0xFF1B2A5A),
    onPrimaryContainer = Color(0xFFDDE5FF),
    secondary = Color(0xFFB4C2F0),
    secondaryContainer = Color(0xFF1E2230),
    onSecondaryContainer = Color(0xFFE1E6FA),
    background = Color(0xFF000000),
    onBackground = Color(0xFFEDEDED),
    surface = Color(0xFF0D0D0D),
    onSurface = Color(0xFFEDEDED),
    surfaceVariant = Color(0xFF1B1B1B),
    onSurfaceVariant = Color(0xFFBDBDBD),
    outline = Color(0xFF5C5C5C)
)

private val MidnightScheme = darkColorScheme(
    primary = Color(0xFF7DB4FF),
    onPrimary = Color(0xFF06203F),
    primaryContainer = Color(0xFF1F3A66),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFF5FC8D8),
    secondaryContainer = Color(0xFF17334A),
    onSecondaryContainer = Color(0xFFD6EEF5),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE6EBF5),
    surface = Color(0xFF121B2E),
    onSurface = Color(0xFFE6EBF5),
    surfaceVariant = Color(0xFF1C2842),
    onSurfaceVariant = Color(0xFFB7C3DA),
    outline = Color(0xFF5B6C8C)
)

private val ForestScheme = darkColorScheme(
    primary = Color(0xFF7FD39A),
    onPrimary = Color(0xFF07261A),
    primaryContainer = Color(0xFF1F4A33),
    onPrimaryContainer = Color(0xFFD7F3E1),
    secondary = Color(0xFFC6D77A),
    secondaryContainer = Color(0xFF26361F),
    onSecondaryContainer = Color(0xFFECF4CF),
    background = Color(0xFF0C1510),
    onBackground = Color(0xFFE4EFE7),
    surface = Color(0xFF132019),
    onSurface = Color(0xFFE4EFE7),
    surfaceVariant = Color(0xFF1E3226),
    onSurfaceVariant = Color(0xFFB4CABB),
    outline = Color(0xFF5E7867)
)

private val BurgundyScheme = darkColorScheme(
    primary = Color(0xFFF08FA6),
    onPrimary = Color(0xFF3D0A1B),
    primaryContainer = Color(0xFF6A1E36),
    onPrimaryContainer = Color(0xFFFFDCE5),
    secondary = Color(0xFFE3B7A0),
    secondaryContainer = Color(0xFF4A2430),
    onSecondaryContainer = Color(0xFFFBE3EA),
    background = Color(0xFF1A0B10),
    onBackground = Color(0xFFF5E6EA),
    surface = Color(0xFF25121A),
    onSurface = Color(0xFFF5E6EA),
    surfaceVariant = Color(0xFF3A1B28),
    onSurfaceVariant = Color(0xFFD9BCC5),
    outline = Color(0xFF85606C)
)

private val SkyScheme = lightColorScheme(
    primary = Color(0xFF0B5CAD),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCFE4FA),
    onPrimaryContainer = Color(0xFF062B54),
    secondary = Color(0xFF2C7FB8),
    secondaryContainer = Color(0xFFCDE7F7),
    onSecondaryContainer = Color(0xFF0B2E4A),
    background = Color(0xFFF1F8FE),
    onBackground = Color(0xFF0E1D2B),
    surface = Color(0xFFE3F0FB),
    onSurface = Color(0xFF0E1D2B),
    surfaceVariant = Color(0xFFD3E6F6),
    onSurfaceVariant = Color(0xFF3C5670),
    outline = Color(0xFF6B8499)
)

private val MonoLightScheme = lightColorScheme(
    primary = Color(0xFF000000),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE6E6E6),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF3A3A3A),
    secondaryContainer = Color(0xFFEDEDED),
    onSecondaryContainer = Color(0xFF111111),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFF5F5F5),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE4E4E4),
    onSurfaceVariant = Color(0xFF333333),
    outline = Color(0xFF777777)
)

private val MonoDarkScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF2B2B2B),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFCFCFCF),
    secondaryContainer = Color(0xFF1F1F1F),
    onSecondaryContainer = Color(0xFFEDEDED),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF0D0D0D),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1C1C1C),
    onSurfaceVariant = Color(0xFFBDBDBD),
    outline = Color(0xFF666666)
)

private fun schemeFor(mode: Int, phoneDark: Boolean): ColorScheme = when (mode) {
    ThemeCore.MONO_LIGHT -> MonoLightScheme
    ThemeCore.MONO_DARK -> MonoDarkScheme
    ThemeCore.WHITE -> WhiteScheme
    ThemeCore.BLACK -> BlackScheme
    ThemeCore.MIDNIGHT -> MidnightScheme
    ThemeCore.FOREST -> ForestScheme
    ThemeCore.BURGUNDY -> BurgundyScheme
    ThemeCore.SKY -> SkyScheme
    else -> if (phoneDark) MonoDarkScheme else MonoLightScheme
}

/** Two colours (page, accent) used for the small round swatch next to each choice in Settings. */
fun themeSwatch(mode: Int): Pair<Color, Color> {
    val s = schemeFor(mode, true)
    return if (mode == ThemeCore.PHONE) MonoDarkScheme.background to MonoLightScheme.background else s.background to s.primary
}

/** Theme choices: see ThemeCore. The status and navigation bars follow the chosen page colour. */
@Composable
fun RadioTheme(content: @Composable () -> Unit) {
    val scheme = schemeFor(Store.themeMode, isSystemInDarkTheme())
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = scheme.background.toArgb()
                window.navigationBarColor = scheme.surface.toArgb()
                val dark = scheme.background.luminance() < 0.5f
                val ctl = WindowCompat.getInsetsController(window, view)
                ctl.isAppearanceLightStatusBars = !dark
                ctl.isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * Store.textScale)) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

// ---------------------------------------------------------------- genre artwork

private val genrePalette = listOf(
    Color(0xFF8C4A2F), Color(0xFF2F5D62), Color(0xFF5B3A70), Color(0xFF3D6B3D),
    Color(0xFF8A6D1F), Color(0xFF7A2E3A), Color(0xFF2E4A7A), Color(0xFF5E5E5E)
)

fun genreStyle(name: String): Pair<String, Color> {
    val styled = genreStyleColoured(name)
    // coloured emoji cannot be drawn in black and white, so the black and white looks go without them
    return if (ThemeCore.isMono(Store.themeMode)) "" to styled.second else styled
}

private fun genreStyleColoured(name: String): Pair<String, Color> {
    val n = name.lowercase()
    return when {
        "western" in n -> "🤠" to Color(0xFF9A5B2E)
        "detective" in n || "crime" in n -> "🔍" to Color(0xFF3B4A6B)
        "mystery" in n || "suspense" in n -> "🕵️" to Color(0xFF4A3B6B)
        "comedy" in n -> "😂" to Color(0xFFB07A10)
        "drama" in n -> "🎭" to Color(0xFF7A2E3A)
        "histor" in n -> "📜" to Color(0xFF6B5B3A)
        "ww2" in n || "war" in n -> "🎖️" to Color(0xFF4A5A3A)
        "talk" in n || "news" in n -> "🎙️" to Color(0xFF2F5D62)
        "variety" in n -> "🎪" to Color(0xFF9A3B5A)
        "music" in n -> "🎵" to Color(0xFF3B5A9A)
        "religion" in n -> "⛪" to Color(0xFF5A4A7A)
        "sci" in n || "fantasy" in n -> "🚀" to Color(0xFF2E4A7A)
        "horror" in n -> "👻" to Color(0xFF3A3A3A)
        "adventure" in n -> "🗺️" to Color(0xFF3D6B3D)
        "child" in n || "kid" in n -> "🎈" to Color(0xFFB0502F)
        "romance" in n -> "❤️" to Color(0xFF9A2E4A)
        "sport" in n -> "⚾" to Color(0xFF2F6B4A)
        "misc" in n -> "📻" to Color(0xFF6B4A2F)
        else -> "📻" to genrePalette[(name.hashCode() and 0x7fffffff) % genrePalette.size]
    }
}


// ---------------------------------------------------------------- navigation

sealed class Screen {
    object Home : Screen()
    object Radio : Screen()
    object Guide : Screen()
    object Stations : Screen()
    object Browse : Screen()
    object Search : Screen()
    object Library : Screen()
    object AllSeries : Screen()
    object Recent : Screen()
    object Collections : Screen()
    object OnThisDay : Screen()
    object Settings : Screen()
    object AntiochGuide : Screen()
    object Wrw : Screen()
    object OnNow : Screen()
    data class Magnify(val queries: List<String>) : Screen()
    data class Genre(val name: String) : Screen()
    data class ArchiveItemPage(val identifier: String, val title: String) : Screen()
    data class ArchiveSearch(val query: String) : Screen()
    data class SeriesEps(val name: String) : Screen()
    data class Collection(val slug: String, val title: String) : Screen()
    data class Playlist(val name: String) : Screen()
    data class Podcast(val url: String) : Screen()
}

object Nav {
    val stack = mutableStateListOf<Screen>(Screen.Home)
    var showPlayer by mutableStateOf(false)
    var showQueue by mutableStateOf(false)
    var reloadTick by mutableStateOf(0)

    /** Which Browse tab is open: 0 Genres, 1 Series, 2 Today, 3 More (Home's View more cards set this before opening Browse). */
    var browseTab by mutableStateOf(0)

    /** Which Library tab to open next (3 = History); read once when Library opens. */
    var libraryTab by mutableStateOf(0)

    /** What was typed in Home's search box; the search page starts with it. */
    var searchQuery by mutableStateOf("")

    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun tab(s: Screen) { stack.clear(); stack.add(s) }
}

private class NavTab(val screen: Screen, val label: String, val icon: ImageVector)

private val tabs = listOf(
    NavTab(Screen.Home, "Home", Icons.Filled.Home),
    NavTab(Screen.Radio, "Radio", Icons.Filled.Radio),
    NavTab(Screen.Browse, "Browse", Icons.Filled.GridView),
    NavTab(Screen.Library, "Library", Icons.Filled.LibraryMusic)
)

// ---------------------------------------------------------------- helpers

fun fmt(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

fun fmtBytes(b: Long): String = "%.1f MB".format(b / 1048576.0)

sealed interface Load<out T> {
    object Loading : Load<Nothing>
    data class Ok<T>(val v: T) : Load<T>
    data class Err(val msg: String) : Load<Nothing>
}

@Composable
fun <T> rememberLoad(key: Any?, block: suspend () -> T): State<Load<T>> {
    val tick = Nav.reloadTick
    return produceState<Load<T>>(Load.Loading, key, tick) {
        value = Load.Loading
        value = try {
            Load.Ok(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Load.Err(e.message ?: e.javaClass.simpleName)
        }
    }
}

/** Where each long list was scrolled to, kept while you open something from it and come back. */
object ScrollMemory {
    val positions = HashMap<String, Pair<Int, Int>>()
    val texts = HashMap<String, String>()
}

/** A list state that starts where the list was left (the same [key]) and saves its place when the screen goes away. */
@Composable
fun rememberKeptListState(key: String): LazyListState {
    val start = ScrollMemory.positions[key]
    val state = rememberLazyListState(start?.first ?: 0, start?.second ?: 0)
    DisposableEffect(key) {
        onDispose { ScrollMemory.positions[key] = state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
    }
    return state
}

/** A piece of text (a search box, say) that comes back as it was when you return to the screen. */
@Composable
fun rememberKeptString(key: String): MutableState<String> {
    val state = remember(key) { mutableStateOf(ScrollMemory.texts[key].orEmpty()) }
    DisposableEffect(key) { onDispose { ScrollMemory.texts[key] = state.value } }
    return state
}

/** Results kept in memory for a short time, so going back to Home does not read the websites again. */
val MemoryCache = TtlCache()

/** Like [rememberLoad], but a result less than [ttlMs] old is shown at once and not loaded again ("Try again" always loads). */
@Composable
fun <T> rememberCachedLoad(key: String, ttlMs: Long = 10 * 60_000L, block: suspend () -> T): State<Load<T>> {
    val ck = key + "#" + Nav.reloadTick
    val hit: T? = remember(ck) { MemoryCache.get<T>(ck, System.currentTimeMillis(), ttlMs) }
    return produceState<Load<T>>(if (hit != null) Load.Ok(hit) else Load.Loading, ck) {
        if (hit != null) return@produceState
        value = Load.Loading
        value = try {
            val v = block()
            MemoryCache.put(ck, System.currentTimeMillis(), v)
            Load.Ok(v)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Load.Err(e.message ?: e.javaClass.simpleName)
        }
    }
}

/** In the black and white looks a colour becomes the look's own accent; in the coloured looks it is left as it is. */
@Composable
fun tone(c: Color): Color = if (ThemeCore.isMono(Store.themeMode)) MaterialTheme.colorScheme.primary else c

/** The colour for text or an icon drawn on top of [tone]. */
@Composable
fun onTone(c: Color): Color = if (ThemeCore.isMono(Store.themeMode)) MaterialTheme.colorScheme.onPrimary else c

@Composable
fun Center(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
fun Spinner() = Center { CircularProgressIndicator() }

@Composable
fun ErrorBox(msg: String) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Couldn't load this page.", fontWeight = FontWeight.SemiBold)
        Text(msg, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        Spacer(Modifier.padding(6.dp))
        Button(onClick = { Nav.reloadTick++ }) { Text("Try again") }
    }
}

@Composable
fun <T> LoadView(state: Load<T>, content: @Composable (T) -> Unit) {
    when (state) {
        is Load.Loading -> Spinner()
        is Load.Err -> ErrorBox(state.msg)
        is Load.Ok -> content(state.v)
    }
}

@Composable
fun Header(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        } else {
            Spacer(Modifier.width(14.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        actions()
    }
}

@Composable
fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun BrowserButton(url: String) {
    val ctx = LocalContext.current
    IconButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) {
        Icon(Icons.Filled.OpenInBrowser, "Open on the website")
    }
}

/** Library > History: what was played, newest first, with a button to clear the list. */
@Composable
fun HistoryTab() {
    val list = Store.history.toList()
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Clear history?") },
            text = { Text("This empties the History list and the Continue listening row on Home. Your favourites, playlists and downloads stay.") },
            confirmButton = { TextButton(onClick = { Store.clearHistory(); confirm = false }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
    LazyColumn(Modifier.fillMaxSize()) {
        if (list.isEmpty()) {
            item(key = "none") { Center { Text("Nothing played yet.") } }
        } else {
            item(key = "clear") { SectionTitle("${list.size} played", "Clear history") { confirm = true } }
        }
        itemsIndexed(list, key = { _, e -> "hi:" + e.id }) { i, e -> EpisodeRow(e, list, i) }
    }
}

// ---------------------------------------------------------------- dialogs

@Composable
fun NewPlaylistDialog(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("New playlist") },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Playlist name") })
        },
        confirmButton = {
            TextButton(onClick = {
                if (Store.createPlaylist(name)) {
                    onDone()
                } else {
                    Toast.makeText(ctx, "Type a new name (that one may already exist)", Toast.LENGTH_SHORT).show()
                }
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } }
    )
}

@Composable
fun PlaylistPicker(ep: Episode, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to playlist") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Store.playlists.forEach { p ->
                    TextButton(onClick = {
                        Store.addToPlaylist(p.name, ep)
                        Toast.makeText(ctx, "Added to ${p.name}", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }) { Text(p.name) }
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text("Or make a new playlist") }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = newName.trim()
                if (n.isEmpty()) {
                    Toast.makeText(ctx, "Pick a playlist or type a new name", Toast.LENGTH_SHORT).show()
                } else {
                    Store.createPlaylist(n)
                    Store.addToPlaylist(n, ep)
                    Toast.makeText(ctx, "Added to $n", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            }) { Text("Create & add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ---------------------------------------------------------------- rows

@Composable
fun EpisodeRow(ep: Episode, queue: List<Episode>, index: Int, showSeries: Boolean = true, playlist: String? = null) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val playing = Playback.current?.id == ep.id
    val fav = Store.favorites.any { it.id == ep.id }
    val dl = Store.downloads.firstOrNull { it.ep.id == ep.id }
    val played = Store.played.containsKey(ep.id)
    val resumeMs = remember(ep.id) { Store.position(ep.id) }
    var menu by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    val accent = when {
        playing -> MaterialTheme.colorScheme.primary
        played -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        Modifier
            .fillMaxWidth()
            .stripe(index)
            .clickable { Playback.play(queue, index) }
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (playing && Playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            null,
            tint = accent
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(ep.title, color = accent, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(
                if (played) "✓ Played" else null,
                ep.subtitle(showSeries).ifBlank { null }
            ).joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (resumeMs > 30_000) {
                Text("Resume at ${fmt(resumeMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
        IconButton(modifier = Modifier.size(38.dp), onClick = { Store.toggleFavorite(ep) }) {
            Icon(
                if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                "Favorite",
                modifier = Modifier.size(22.dp),
                tint = if (fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(modifier = Modifier.size(38.dp), onClick = {
            if (dl == null) {
                scope.launch {
                    val msg = try { Store.download(ep) } catch (e: Exception) { "Download failed: ${e.message}" }
                    Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                }
            } else {
                Store.removeDownload(dl)
                Toast.makeText(ctx, "Download removed", Toast.LENGTH_SHORT).show()
            }
        }) {
            Icon(
                when {
                    dl == null -> Icons.Filled.Download
                    dl.done -> Icons.Filled.DownloadDone
                    else -> Icons.Filled.CloudDownload
                },
                "Download",
                modifier = Modifier.size(22.dp),
                tint = if (dl?.done == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            IconButton(modifier = Modifier.size(38.dp), onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, "More options", modifier = Modifier.size(22.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Play next") }, onClick = { menu = false; Playback.addToQueue(ep, true) })
                DropdownMenuItem(text = { Text("Add to queue") }, onClick = { menu = false; Playback.addToQueue(ep, false) })
                DropdownMenuItem(text = { Text("Add to playlist…") }, onClick = { menu = false; picker = true })
                DropdownMenuItem(
                    text = { Text(if (played) "Mark as unplayed" else "Mark as played") },
                    onClick = { menu = false; Store.setPlayed(ep.id, !played) }
                )
                if (playlist != null) {
                    DropdownMenuItem(
                        text = { Text("Remove from this playlist") },
                        onClick = { menu = false; Store.removeFromPlaylist(playlist, ep.id) }
                    )
                }
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    if (picker) PlaylistPicker(ep) { picker = false }
}

@Composable
fun SeriesRow(item: SeriesItem, band: Int = -1) {
    Row(
        Modifier
            .fillMaxWidth()
            .stripe(band)
            .clickable { Nav.push(Screen.SeriesEps(item.name)) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(item.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        if (item.count.isNotBlank()) {
            Text("${item.count} eps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
}

@Composable
fun LinkRow(title: String, subtitle: String = "", band: Int = -1, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .stripe(band)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(title, fontWeight = FontWeight.SemiBold)
        if (subtitle.isNotBlank()) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
}

// ---------------------------------------------------------------- root

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    LaunchedEffect(Playback.message) {
        Playback.message?.let {
            Toast.makeText(ctx, it, Toast.LENGTH_LONG).show()
            Playback.message = null
        }
    }
    RecorderMessages()
    BackHandler(enabled = Nav.showQueue || Nav.showPlayer || Nav.stack.size > 1) {
        if (Nav.showQueue) {
            Nav.showQueue = false
        } else if (Nav.showPlayer) {
            Nav.showPlayer = false
        } else {
            Nav.pop()
        }
    }
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                Column {
                    if (Playback.hasMedia) MiniPlayer()
                    NavigationBar {
                        tabs.forEach { t ->
                            NavigationBarItem(
                                selected = Nav.stack.first() == t.screen,
                                onClick = { Nav.tab(t.screen) },
                                icon = { Icon(t.icon, null) },
                                label = { Text(t.label) }
                            )
                        }
                    }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                val s = Nav.stack.last()
                key(s) { ScreenHost(s) }
            }
        }
        if (Nav.showPlayer) PlayerScreen()
        if (Nav.showPlayer && Nav.showQueue) QueueScreen()
    }
}

@Composable
fun ScreenHost(s: Screen) {
    when (s) {
        is Screen.Home -> HomeScreen()
        is Screen.Radio -> RadioScreen()
        is Screen.Guide -> GuideScreen()
        is Screen.Stations -> StationsScreen()
        is Screen.Browse -> BrowseScreen()
        is Screen.Search -> SearchScreen()
        is Screen.Library -> LibraryScreen()
        is Screen.Settings -> SettingsScreen()
        is Screen.AntiochGuide -> AntiochGuideScreen()
        is Screen.Wrw -> WrwScreen()
        is Screen.OnNow -> OnNowScreen()
        is Screen.Magnify -> MagnifyScreen(s.queries)
        is Screen.AllSeries -> PageScreen("All series A–Z", Site.ALL_SERIES, seriesAreItems = true)
        is Screen.Recent -> PageScreen("Recent additions", Site.RECENT)
        is Screen.Collections -> CollectionsScreen()
        is Screen.OnThisDay -> PageScreen("On this day in radio", Site.onThisDayUrl())
        is Screen.Genre -> GenreScreen(s.name)
        is Screen.ArchiveItemPage -> ArchiveItemScreen(s.identifier, s.title)
        is Screen.ArchiveSearch -> ArchiveSearchScreen(s.query)
        is Screen.Playlist -> PlaylistScreen(s.name)
        is Screen.Podcast -> PodcastScreen(s.url)
        is Screen.SeriesEps -> PageScreen(
            s.name, Site.seriesUrl(s.name), defaultSeries = s.name,
            extra = {
                val fav = Store.favSeries.contains(s.name)
                IconButton(onClick = { Nav.push(Screen.ArchiveSearch(s.name)) }) {
                    Icon(
                        painterResource(R.drawable.ic_src_archive),
                        "Look for this show on the Internet Archive",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { Store.toggleFavSeries(s.name) }) {
                    Icon(
                        if (fav) Icons.Filled.Star else Icons.Filled.StarBorder,
                        "Favorite series",
                        tint = if (fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
        is Screen.Collection -> PageScreen(s.title, Site.collectionUrl(s.slug))
    }
}

// ---------------------------------------------------------------- generic list page

@Composable
fun PageScreen(
    title: String,
    url: String,
    defaultSeries: String? = null,
    seriesAreItems: Boolean = false,
    extra: @Composable RowScope.() -> Unit = {}
) {
    val st by rememberLoad(url) { Site.loadPage(url, defaultSeries, seriesAreItems) }
    Column(Modifier.fillMaxSize()) {
        Header(title, onBack = { Nav.pop() }) {
            extra()
            BrowserButton(url)
        }
        LoadView(st) { page -> PageBody(page, showFilter = true, scrollKey = "page:$url", orderSwitch = defaultSeries != null) }
    }
}

@Composable
fun PageBody(page: Page, showFilter: Boolean, scrollKey: String = "", orderSwitch: Boolean = false) {
    var q by rememberSaveable { mutableStateOf("") }
    val allEps = remember(page, q) {
        if (q.isBlank()) page.episodes
        else page.episodes.filter { it.title.contains(q, true) || it.series.contains(q, true) }
    }
    val ordered = if (orderSwitch) EpisodeOrder.apply(allEps, Store.orderMode) else allEps
    val eps = if (Store.hidePlayed) PlayedCore.visible(ordered, Store.played.keys, Playback.current?.id) else ordered
    val ser = remember(page, q) {
        if (q.isBlank()) page.series else page.series.filter { it.name.contains(q, true) }
    }
    // On a series page: the next episode not yet heard after the furthest one that was heard.
    val cont: Int? = if (orderSwitch) SeriesCore.continueIndex(ordered.map { it.id }, Store.played.keys) else null
    if (page.episodes.isEmpty() && page.series.isEmpty()) {
        Center {
            Text(
                "Nothing found on this page. Tap the browser icon to open it on the website.",
                textAlign = TextAlign.Center
            )
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = if (scrollKey.isNotEmpty()) rememberKeptListState(scrollKey) else rememberLazyListState()
    ) {
        if (showFilter && (page.episodes.size + page.series.size) > 8) {
            item(key = "filter") {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    singleLine = true,
                    label = { Text("Filter this list") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }
        if (orderSwitch && allEps.size > 1) {
            item(key = "order") { OrderSwitch() }
        }
        if (cont != null) {
            item(key = "continue") {
                Button(
                    onClick = { Playback.play(ordered, cont) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Continue: " + ordered[cont].title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (eps.isNotEmpty()) {
            item(key = "playall") {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { Playback.play(eps, 0) }) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Play all")
                    }
                    OutlinedButton(onClick = { Playback.play(eps.shuffled(), 0) }) {
                        Icon(Icons.Filled.Shuffle, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Shuffle")
                    }
                }
            }
        }
        itemsIndexed(ser, key = { _, s -> "s:" + s.name }) { i, s -> SeriesRow(s, i) }
        if (allEps.size > eps.size) {
            item(key = "hidden-note") {
                Text(
                    "${allEps.size - eps.size} played episodes are hidden (Settings > Played episodes).",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        itemsIndexed(eps, key = { _, e -> e.id }) { i, e -> EpisodeRow(e, eps, i, showSeries = e.series.isNotBlank()) }
    }
}

// ---------------------------------------------------------------- home

private fun LazyListScope.previewSection(prefix: String, state: Load<Page>, count: Int) {
    when (state) {
        is Load.Loading -> item(key = "$prefix-load") { Spinner() }
        is Load.Err -> item(key = "$prefix-err") { ErrorBox(state.msg) }
        is Load.Ok -> {
            val list = state.v.episodes.take(count)
            itemsIndexed(list, key = { _, e -> prefix + e.id }) { i, e -> EpisodeRow(e, list, i) }
        }
    }
}

// ---------------------------------------------------------------- browse


@Composable
fun CollectionsScreen() {
    val cols by rememberLoad("collections") { Site.loadCollections() }
    Column(Modifier.fillMaxSize()) {
        Header("Collections", onBack = { Nav.pop() }) { BrowserButton(Site.COLLECTIONS) }
        LoadView(cols) { list ->
            if (list.isEmpty()) {
                Center { Text("No collections found. Tap the browser icon to open them on the website.", textAlign = TextAlign.Center) }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(list, key = { _, l -> l.key }) { i, l ->
                        LinkRow(l.label, "", i) { Nav.push(Screen.Collection(l.key, l.label.take(40))) }
                    }
                }
            }
        }
    }
}

@Composable
fun GenreScreen(key: String) {
    val st by rememberLoad("genre:$key") { Site.loadGenreSeries(key) }
    Column(Modifier.fillMaxSize()) {
        Header((genreStyle(key).first + " " + key).trim(), onBack = { Nav.pop() }) { BrowserButton(Site.GENRES) }
        LoadView(st) { page -> PageBody(page, showFilter = true, scrollKey = "genre:$key") }
    }
}

// ---------------------------------------------------------------- search

/** Search results, 50 at a time, with a "Load 50 more" bar under the list. */
@Composable
fun SearchResults(q: String, preloaded: Page? = null) {
    val first: Load<Page> = if (preloaded != null) Load.Ok(preloaded) else rememberLoad(q) { Site.loadPage(Site.searchPageUrl(q, 1), null, false) }.value
    var extra by remember(q) { mutableStateOf<List<Episode>>(emptyList()) }
    var nextPage by remember(q) { mutableStateOf(2) }
    var busy by remember(q) { mutableStateOf(false) }
    var err by remember(q) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LoadView(first) { page ->
        val all = remember(page, extra) { (page.episodes + extra).distinctBy { it.id } }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { PageBody(Page(all, page.series, page.pages, page.total), showFilter = false) }
            if (page.pages > 1) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (err.isNotEmpty()) err else "Showing ${all.size} of ${page.total}",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (nextPage <= page.pages) {
                            Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    err = ""
                                    try {
                                        val p = Site.loadPage(Site.searchPageUrl(q, nextPage), null, false)
                                        extra = extra + p.episodes
                                        nextPage += 1
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        err = e.message ?: "Could not load more"
                                    }
                                    busy = false
                                }
                            }) { Text(if (busy) "Loading..." else "Load 50 more") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BackupSection() {
    val ctx = LocalContext.current
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(Store.exportAll().toByteArray()) }
                true
            } catch (e: Exception) {
                false
            }
            android.widget.Toast.makeText(ctx, if (ok) "Library saved to the file" else "Could not save the file", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val msg = try {
                val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                Store.importAll(text)
            } catch (e: Exception) {
                "Could not read that file"
            }
            android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    Text(
        "Save your favourites, favourite series, playlists and played marks to a file, or load them back here or on another phone. Loading adds to what you already have.",
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { exporter.launch("radioechoes-library.json") }) { Text("Save to file") }
        OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "*/*")) }) { Text("Load from file") }
    }
}

/** The search box at the top of Home: typing a name and pressing search opens the results. */
@Composable
fun HomeSearchBar() {
    var text by rememberSaveable { mutableStateOf("") }
    val go: () -> Unit = {
        val q = text.trim()
        if (q.isNotEmpty()) {
            Nav.searchQuery = q
            Nav.push(Screen.Search)
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = true,
        placeholder = { Text("Search shows and episodes") },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { go() }),
        trailingIcon = { IconButton(onClick = { go() }) { Icon(Icons.Filled.Search, "Search") } },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

@Composable
fun SearchScreen() {
    var text by rememberSaveable { mutableStateOf(Nav.searchQuery) }
    var submitted by rememberSaveable { mutableStateOf(Nav.searchQuery.trim()) }
    Column(Modifier.fillMaxSize()) {
        Header("Search", onBack = { Nav.pop() })
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            label = { Text("Show or episode name") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submitted = text.trim() }),
            trailingIcon = {
                IconButton(onClick = { submitted = text.trim() }) { Icon(Icons.Filled.Search, "Search") }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
        )
        if (submitted.isNotBlank()) {
            SearchEverywhere(submitted)
        } else {
            Center { Text("Type a name above, for example “Lone Ranger”.", textAlign = TextAlign.Center) }
        }
    }
}

/** One search: the Internet Archive first; when it finds nothing or cannot be reached, RadioEchoes is searched instead. */
@Composable
fun SearchEverywhere(q: String) {
    val archive by rememberLoad("search-ia:$q") { ArchiveSite.search(q, 1) }
    when (val r = archive) {
        is Load.Loading -> Center { Text("Searching…", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        is Load.Ok -> {
            if (r.v.items.isNotEmpty()) ArchiveResults(q)
            else SiteFallback(q, "The Internet Archive has nothing for “$q”, so this is from RadioEchoes.")
        }
        is Load.Err -> SiteFallback(q, "The Internet Archive could not be reached, so this is from RadioEchoes.")
    }
}

@Composable
private fun SiteFallback(q: String, note: String) {
    Column(Modifier.fillMaxSize()) {
        Text(
            note,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(Modifier.weight(1f)) { SearchResults(q) }
    }
}

// ---------------------------------------------------------------- library

@Composable
fun LibraryScreen() {
    var tab by rememberSaveable { mutableStateOf(Nav.libraryTab.also { Nav.libraryTab = 0 }) }
    LaunchedEffect(Unit) { Store.reconcileDownloads() }
    Column(Modifier.fillMaxSize()) {
        Header("Library") {
            IconButton(onClick = { Nav.push(Screen.Settings) }) { Icon(Icons.Filled.Settings, "Settings") }
        }
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
            listOf("Favorites", "Downloads", "Playlists", "History", "Recordings", "My best").forEachIndexed { i, name ->
                Tab(selected = tab == i, onClick = { tab = i }) {
                    Text(name, maxLines = 1, softWrap = false, fontSize = 12.sp, modifier = Modifier.padding(vertical = 14.dp))
                }
            }
        }
        when (tab) {
            0 -> LazyColumn(Modifier.fillMaxSize()) {
                if (Store.favSeries.isNotEmpty()) {
                    item(key = "fs") { SectionTitle("Favorite series") }
                    itemsIndexed(Store.favSeries.toList(), key = { _, n -> "fs:" + n }) { i, n -> SeriesRow(SeriesItem(n), i) }
                }
                if (Store.favorites.isNotEmpty()) {
                    item(key = "fe") { SectionTitle("Favorite episodes") }
                    val list = Store.favorites.toList()
                    itemsIndexed(list, key = { _, e -> "fe:" + e.id }) { i, e -> EpisodeRow(e, list, i) }
                }
                if (Store.favSeries.isEmpty() && Store.favorites.isEmpty()) {
                    item(key = "none") { Center { Text("Tap the heart on an episode, or the star on a series, to keep it here.", textAlign = TextAlign.Center) } }
                }
            }
            1 -> DownloadsTab()
            2 -> PlaylistsTab()
            4 -> RecordingsTab()
            5 -> RatedTab()
            else -> HistoryTab()
        }
    }
}

@Composable
fun DownloadsTab() {
    val list = Store.downloads.filter { it.done }.map { it.ep }
    val busy = Store.downloads.count { !it.done }
    val bytes = remember(list.size, busy) { Store.downloadBytes() }
    var confirm by remember { mutableStateOf("") }

    if (confirm.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { confirm = "" },
            title = { Text(if (confirm == "all") "Delete all downloads?" else "Delete played downloads?") },
            text = { Text("This frees up space on your phone. You can download episodes again any time.") },
            confirmButton = {
                TextButton(onClick = {
                    if (confirm == "all") Store.removeDownloads { true }
                    else Store.removeDownloads { Store.played.containsKey(it.ep.id) }
                    confirm = ""
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirm = "" }) { Text("Cancel") } }
        )
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "info") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("${list.size} episode(s) · ${fmtBytes(bytes)} used", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (list.isNotEmpty()) {
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { confirm = "played" }) { Text("Delete played") }
                        OutlinedButton(onClick = { confirm = "all" }) {
                            Icon(Icons.Filled.Delete, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete all")
                        }
                    }
                }
            }
        }
        if (busy > 0) item(key = "busy") { Center { Text("$busy download(s) in progress…") } }
        if (list.isEmpty() && busy == 0) {
            item(key = "none") { Center { Text("Downloaded episodes play without internet. Tap the download arrow on any episode.", textAlign = TextAlign.Center) } }
        }
        itemsIndexed(list, key = { _, e -> "d:" + e.id }) { i, e -> EpisodeRow(e, list, i) }
    }
}

@Composable
fun PlaylistsTab() {
    var creating by remember { mutableStateOf(false) }
    if (creating) NewPlaylistDialog { creating = false }
    val lists = Store.playlists.toList()
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "new") {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Button(onClick = { creating = true }) {
                    Icon(Icons.Filled.PlaylistAdd, null)
                    Spacer(Modifier.width(6.dp))
                    Text("New playlist")
                }
            }
        }
        if (lists.isEmpty()) {
            item(key = "none") {
                Center { Text("Make a playlist, then use the ⋮ menu on any episode and choose “Add to playlist”.", textAlign = TextAlign.Center) }
            }
        }
        itemsIndexed(lists, key = { _, p -> "pl:" + p.name }) { i, p ->
            LinkRow(p.name, "${p.eps.size} episode(s)", i) { Nav.push(Screen.Playlist(p.name)) }
        }
    }
}

@Composable
fun PlaylistScreen(name: String) {
    val p = Store.playlists.firstOrNull { it.name == name }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete “$name”?") },
            text = { Text("The episodes stay on the website; only this list is removed.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    Store.deletePlaylist(name)
                    Nav.pop()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
    Column(Modifier.fillMaxSize()) {
        Header(name, onBack = { Nav.pop() }) {
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete playlist") }
        }
        if (p == null || p.eps.isEmpty()) {
            Center { Text("This playlist is empty. Use the ⋮ menu on any episode and choose “Add to playlist”.", textAlign = TextAlign.Center) }
        } else {
            val eps = p.eps
            LazyColumn(Modifier.fillMaxSize()) {
                item(key = "pl-buttons") {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { Playback.play(eps, 0) }) {
                            Icon(Icons.Filled.PlayArrow, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Play all")
                        }
                        OutlinedButton(onClick = { Playback.play(eps.shuffled(), 0) }) {
                            Icon(Icons.Filled.Shuffle, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Shuffle")
                        }
                    }
                }
                itemsIndexed(eps, key = { _, e -> "pe:" + e.id }) { i, e -> EpisodeRow(e, eps, i, playlist = name) }
            }
        }
    }
}

// ---------------------------------------------------------------- settings

@Composable
fun ChoiceRow(options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEachIndexed { i, label ->
            if (i == selected) {
                Button(onClick = { onPick(i) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(label, maxLines = 2, textAlign = TextAlign.Center)
                }
            } else {
                OutlinedButton(onClick = { onPick(i) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(label, maxLines = 2, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen() {
    val bytes = remember { Store.downloadBytes() }
    val settingsCtx = LocalContext.current.applicationContext
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Settings", onBack = { Nav.pop() })
        SectionTitle("History")
        ListeningSection()
        SectionTitle("Appearance")
        ThemeSection()
        SectionTitle("Genre pictures")
        ChoiceRow(Art.STYLE_NAMES, Store.genreStyle) { i -> Store.chooseGenreStyle(i) }
        GenreStylePreview()
        SectionTitle("Text size")
        ChoiceRow(
            listOf("Normal", "Large", "Extra large"),
            when { Store.textScale >= 1.25f -> 2; Store.textScale >= 1.1f -> 1; else -> 0 }
        ) { i -> Store.changeTextScale(listOf(1f, 1.15f, 1.3f)[i]) }
        SectionTitle("Played episodes")
        ChoiceRow(listOf("Show them", "Hide them"), if (Store.hidePlayed) 1 else 0) { i -> Store.changeHidePlayed(i == 1) }
        Text(
            "Hidden episodes are left out of show and podcast lists. They stay in History and Favourites.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SectionTitle("Credits and support")
        val creditUri = LocalUriHandler.current
        CreditCore.ALL.forEach { c -> LinkRow(c.name, "Support " + c.name) { creditUri.openUri(c.url) } }
        SectionTitle("Storage")
        val recCtx = LocalContext.current.applicationContext
        val recBytes = remember(Recorder.version) { Recorder.list(recCtx).sumOf { it.length() } }
        Text(
            "Recordings use ${fmtBytes(recBytes)}. Manage them in Library > Recordings.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text("Keep recordings", modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), fontWeight = FontWeight.SemiBold)
        ChoiceRow(TidyCore.LABELS, RecTidy.index) { i -> RecTidy.choose(recCtx, i) }
        Text(
            "Older recordings are removed automatically under this rule. Favourites and recordings in a playlist are never removed.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Downloads use ${fmtBytes(bytes)} on this phone. Manage them in Library > Downloads.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SectionTitle("Channel sources")
        ChannelSourcesSection()
        SectionTitle("Back up your library")
        BackupSection()
        SectionTitle("About")
        Text(
            "Radio One is a personal, unofficial app for listening to old time radio. Episodes come from the Internet Archive and RadioEchoes.com, and live stations stream directly from their own broadcasters. The free daily episodes link to OTRCAT.com. Please support RadioEchoes.com if you can.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------------------------------------------------------------- players

@Composable
fun MiniPlayer() {
    val ep = Playback.current ?: return
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().clickable { Nav.showPlayer = true }) {
        Row(Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            EpisodeArt(ep, Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(ep.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                Text(
                    if (ep.isLive && Playback.nowPlaying.isNotEmpty()) Playback.nowPlaying else ep.series,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { Playback.toggle() }) {
                Icon(if (Playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play or pause", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = { Playback.stop() }) { Icon(Icons.Filled.Close, "Close player") }
        }
    }
}

@Composable
fun QueueScreen() {
    Surface(Modifier.fillMaxSize().pointerInput(Unit) {}, color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Header("Up next", onBack = { Nav.showQueue = false }) {
                TextButton(onClick = { Playback.clearUpcoming() }) { Text("Clear upcoming") }
            }
            if (Playback.queue.isEmpty()) {
                Center { Text("The queue is empty.") }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(Playback.queue, key = { i, e -> "$i:${e.id}" }) { i, e ->
                        val now = i == Playback.queueIndex
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .stripe(i)
                                .clickable { Playback.jumpTo(i) }
                                .padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (now && Playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                null,
                                tint = if (now) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    e.title,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (now) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                if (e.series.isNotBlank()) {
                                    Text(e.series, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(modifier = Modifier.size(38.dp), onClick = { Playback.moveInQueue(i, i - 1) }) {
                                Icon(Icons.Filled.KeyboardArrowUp, "Move up", modifier = Modifier.size(22.dp))
                            }
                            IconButton(modifier = Modifier.size(38.dp), onClick = { Playback.moveInQueue(i, i + 1) }) {
                                Icon(Icons.Filled.KeyboardArrowDown, "Move down", modifier = Modifier.size(22.dp))
                            }
                            IconButton(modifier = Modifier.size(38.dp), onClick = { Playback.removeFromQueue(i) }) {
                                Icon(Icons.Filled.Close, "Remove", modifier = Modifier.size(22.dp))
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerScreen() {
    val ep = Playback.current
    if (ep == null) {
        LaunchedEffect(Unit) {
            Nav.showQueue = false
            Nav.showPlayer = false
        }
        return
    }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var drag by remember { mutableStateOf<Float?>(null) }
    var speedMenu by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    var big by remember { mutableStateOf(false) }
    if (big) {
        BigScreen(ep) { big = false }
        return
    }
    val dur = Playback.durationMs.coerceAtLeast(1L)
    val fav = Store.favorites.any { it.id == ep.id }
    val dl = Store.downloads.firstOrNull { it.ep.id == ep.id }
    val sleepLeft = if (Playback.sleepEndAt > 0) ((Playback.sleepEndAt - System.currentTimeMillis()) / 60_000).coerceAtLeast(0) + 1 else 0L

    if (picker) PlaylistPicker(ep) { picker = false }

    Surface(Modifier.fillMaxSize().pointerInput(Unit) {}, color = MaterialTheme.colorScheme.background) {
        // The content scrolls when it is taller than the screen; the flexible gaps still spread it out on tall screens (min height).
        BoxWithConstraints(Modifier.fillMaxSize().then(coverTint(ep))) {
        val minH = maxHeight
        Column(
            Modifier.fillMaxWidth().heightIn(min = minH).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // What the magnifier searches for: the series (or title) of an episode; for a live station the show on now.
            val isAntiochLive = ep.isLive && AntiochCore.isAntioch(ep.title)
            val liveText = when {
                !ep.isLive -> ""
                isAntiochLive -> AntiochSchedule.rows(AntiochData.entries, System.currentTimeMillis(), 1).firstOrNull()?.title.orEmpty().ifEmpty { Playback.nowPlaying }
                else -> Playback.nowPlaying
            }
            val searchName = ShowName.searchFor(ep.isLive, ep.series, ep.title, liveText)
            var showRate by remember { mutableStateOf(false) }
            val rated = !ep.isLive && Ratings.get(ep.id) != null
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { Nav.showPlayer = false }) { Icon(Icons.Filled.KeyboardArrowDown, "Minimise") }
                Text("Now playing", modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (ep.isLive) Spacer(Modifier.size(48.dp)) else Box {
                    var more by remember { mutableStateOf(false) }
                    val uri = LocalUriHandler.current
                    IconButton(onClick = { more = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    SleepMenu(sleepMenu) { sleepMenu = false }
                    DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                        DropdownMenuItem(text = { Text("Sleep timer" + when { Playback.sleepAtEnd -> " (end of episode)"; sleepLeft > 0 -> " ($sleepLeft min left)"; else -> "" }) }, onClick = { more = false; sleepMenu = true })
                        DropdownMenuItem(text = { Text("Open in browser") }, onClick = { uri.openUri(if (WrwCore.isWrw(ep.url)) WrwCore.SITE else Site.playUrl(ep.id)); more = false })
                    }
                }
            }
            BigModeButton { big = true }
            if (showRate) RatingDialog(ep) { showRate = false }
            Spacer(Modifier.weight(1f))
            // The Antioch station also shows its programme under the buttons, so its picture is a little smaller to leave room.
            val antioch = ep.isLive && AntiochCore.isAntioch(ep.title)
            if (ep.isLive) LiveShowArt(ep, liveText, Modifier.fillMaxWidth(if (antioch) 0.42f else 0.62f).aspectRatio(1f).clip(RoundedCornerShape(24.dp)))
            else EpisodeArt(ep, Modifier.fillMaxWidth(if (antioch) 0.42f else 0.62f).aspectRatio(1f).clip(RoundedCornerShape(24.dp)))
            CommonsCredit(ep, Modifier.fillMaxWidth(0.8f).padding(top = 4.dp))
            Spacer(Modifier.padding(8.dp))
            Text(ep.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.padding(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ep.series.isNotBlank()) {
                    if (ep.isLive || WrwCore.isWrw(ep.url)) Text(ep.series, color = MaterialTheme.colorScheme.primary)
                    else TextButton(onClick = { Nav.showPlayer = false; Nav.push(Screen.SeriesEps(ep.series)) }) { Text(ep.series, color = MaterialTheme.colorScheme.primary) }
                }
                val queries = ShowName.queries(ep.isLive, ep.series, ep.title, liveText)
                if (queries.isNotEmpty()) IconButton(onClick = {
                    Nav.showPlayer = false
                    Nav.push(Screen.Magnify(queries))
                }) { Icon(Icons.Filled.Search, "Search for this show") }
            }
            if (ep.date.isNotBlank()) Text("Broadcast ${fmtAired(ep.date).ifBlank { ep.date }}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            SourceBadge(Playback.source)
            SourceCredit()
            if (WrwCore.isWrw(ep.url)) Text("Free daily show from Radio Spirits", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.weight(1f))

            if (ep.isLive) {
                Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("● LIVE", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    if (Playback.nowPlaying.isNotEmpty()) {
                        Text(
                            Playback.nowPlaying,
                            modifier = Modifier.padding(top = 8.dp),
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
            Slider(
                value = (drag ?: (Playback.positionMs.toFloat() / dur)).coerceIn(0f, 1f),
                onValueChange = { drag = it },
                onValueChangeFinished = {
                    drag?.let { Playback.seekTo((it * dur).toLong()) }
                    drag = null
                }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmt(((drag ?: (Playback.positionMs.toFloat() / dur)) * dur).toLong()), style = MaterialTheme.typography.bodySmall)
                Text(if (Playback.durationMs > 0) fmt(Playback.durationMs) else "--:--", style = MaterialTheme.typography.bodySmall)
            }
            }

            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                if (ep.isLive) {
                    IconButton(onClick = { Playback.nextLive(-1) }) { Icon(Icons.Filled.SkipPrevious, "Previous station") }
                } else {
                    IconButton(onClick = { Playback.previous() }) { Icon(Icons.Filled.SkipPrevious, "Previous") }
                }
                if (!ep.isLive) IconButton(onClick = { Playback.skip(-10_000) }) { Icon(Icons.Filled.Replay10, "Back 10 seconds") }
                Button(onClick = { Playback.toggle() }) {
                    Icon(if (Playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play or pause")
                }
                if (!ep.isLive) IconButton(onClick = { Playback.skip(30_000) }) { Icon(Icons.Filled.Forward30, "Forward 30 seconds") }
                if (ep.isLive) {
                    IconButton(onClick = { Playback.nextLive(1) }) { Icon(Icons.Filled.SkipNext, "Next station") }
                } else {
                    IconButton(onClick = { Playback.next() }) { Icon(Icons.Filled.SkipNext, "Next") }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                if (!ep.isLive) Box {
                    Labelled(Icons.Filled.Speed, "${Playback.speed}x") { speedMenu = true }
                    DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                        listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                            DropdownMenuItem(text = { Text("${s}x") }, onClick = { Playback.changeSpeed(s); speedMenu = false })
                        }
                    }
                }
                if (!ep.isLive) BoostButton()
                if (ep.isLive) Box {
                    Labelled(Icons.Filled.Bedtime, "Sleep timer") { sleepMenu = true }
                    SleepMenu(sleepMenu) { sleepMenu = false }
                } else Labelled(Icons.Filled.Replay, "Restart") { Playback.restart() }
                if (ep.isLive) {
                    val starred = Store.isFavStation(ep.url)
                    Labelled(if (starred) Icons.Filled.Star else Icons.Filled.StarBorder, "Favourite") { Store.toggleFavStation(ep.url) }
                    RecordPill(ep)
                } else Labelled(Icons.Filled.QueueMusic, "Queue") { Nav.showQueue = true }
            }

            if (ep.isLive) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = if (antioch) 0.dp else 16.dp), horizontalArrangement = Arrangement.Center) {
                    BoostButton()
                    Spacer(Modifier.width(16.dp))
                    SchedulePill(ep)
                }
                if (antioch) AntiochBlock(count = 3, playable = false, modifier = Modifier.padding(bottom = 8.dp))
                else if (GridCore.pageFor(ep.url) != null) GridBlock(ep.url, ep.title)
                else if (ep.title == TheaterCore.STATION) TheaterBlock()
                else RecentBlock(ep.title)
            } else Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Labelled(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favorite") { Store.toggleFavorite(ep) }
                Labelled(Icons.Filled.PlaylistAdd, "Playlist") { picker = true }
                Labelled(if (rated) Icons.Filled.Star else Icons.Filled.StarBorder, "Rate") { showRate = true }
                if (!WrwCore.isWrw(ep.url)) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = {
                    if (dl == null) {
                        scope.launch {
                            val msg = try { Store.download(ep) } catch (e: Exception) { "Download failed: ${e.message}" }
                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Store.removeDownload(dl)
                        Toast.makeText(ctx, "Download removed", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Icon(
                        when {
                            dl == null -> Icons.Filled.Download
                            dl.done -> Icons.Filled.DownloadDone
                            else -> Icons.Filled.CloudDownload
                        },
                        "Download",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                }
            }
        }
        }
    }
}

/** A short line under the player: where the show is hosted and a tap-through to support it (nothing for live radio). */
@Composable
fun SourceCredit(color: Color = MaterialTheme.colorScheme.onSurfaceVariant, modifier: Modifier = Modifier) {
    val credit = CreditCore.forSource(Playback.source.name) ?: return
    val uri = LocalUriHandler.current
    Text(
        credit.text,
        color = color,
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier.clickable { uri.openUri(credit.url) }.padding(vertical = 4.dp)
    )
}

/** "As listed / Oldest first / Newest first": the choice is kept for every show, podcast and Archive item. */
@Composable
fun OrderSwitch() {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton("As listed", Store.orderMode == 0) { Store.changeOrderMode(0) }
        PillButton("Oldest first", Store.orderMode == 1) { Store.changeOrderMode(1) }
        PillButton("Newest first", Store.orderMode == 2) { Store.changeOrderMode(2) }
    }
}



@Composable
private fun Labelled(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: androidx.compose.ui.graphics.Color? = null, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label, tint = tint ?: MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun BoostButton() {
    var menu by remember { mutableStateOf(false) }
    val ctx = LocalContext.current.applicationContext
    val on = Boost.index > 0
    Box(Modifier.background(if (on) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent, androidx.compose.foundation.shape.CircleShape)) {
        Labelled(Icons.Filled.VolumeUp, "Volume boost", if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)) { menu = true }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            Boost.LABELS.forEachIndexed { i, l -> DropdownMenuItem(text = { Text(if (i == Boost.index) "✓ Boost: $l" else "Boost: $l") }, onClick = { Boost.choose(ctx, i); menu = false }) }
        }
    }
}

@Composable
private fun SleepMenu(expanded: Boolean, onDismiss: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        listOf(15, 30, 45, 60, 90).forEach { m ->
            DropdownMenuItem(text = { Text("$m minutes") }, onClick = { Playback.setSleep(m); onDismiss() })
        }
        DropdownMenuItem(text = { Text("End of this episode") }, onClick = { Playback.setSleepAtEnd(); onDismiss() })
        DropdownMenuItem(text = { Text("Sleep timer off") }, onClick = { Playback.setSleep(0); onDismiss() })
    }
}
