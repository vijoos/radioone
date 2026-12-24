package com.radioechoes.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** A soft wash of the cover's average colour behind Now Playing. Left off when covers are set to black and white. */
@Composable
fun coverTint(ep: Episode): Modifier {
    val ctx = LocalContext.current
    val pic = Pictures.of(ctx, ep, Playback.nowPlaying)
    val colour by produceState<Color?>(null, pic) {
        value = Pictures.bitmap(ctx, pic)?.let { Color(android.graphics.Bitmap.createScaledBitmap(it, 1, 1, true).getPixel(0, 0)) }
    }
    val c = colour
    if (c == null || Store.bwCovers) return Modifier
    return Modifier.background(Brush.verticalGradient(listOf(c.copy(alpha = 0.45f), c.copy(alpha = 0.08f))))
}

@Composable
fun BigModeButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(Icons.Filled.Fullscreen, "Big buttons") }
}

@Composable
private fun Big(icon: ImageVector, label: String, size: Int, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.size(size.dp), shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
        Icon(icon, label, Modifier.size((size * 0.6f).dp))
    }
}

/** One simple screen with very large controls; the display stays on while it is open. */
@Composable
fun BigScreen(ep: Episode, close: () -> Unit) {
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler(onBack = close)
    val fav = if (ep.isLive) Store.isFavStation(ep.url) else Store.isFavorite(ep.id)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.SpaceEvenly, Alignment.CenterHorizontally) {
            if (ep.isLive) LiveShowArt(ep, Playback.nowPlaying, Modifier.fillMaxWidth(0.6f).aspectRatio(1f))
            else EpisodeArt(ep, Modifier.fillMaxWidth(0.6f).aspectRatio(1f))
            Text(
                if (ep.isLive) Playback.nowPlaying.ifBlank { ep.title } else ep.title,
                style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, maxLines = 3
            )
            Big(if (Playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play or pause", 144) { Playback.toggle() }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                Big(Icons.Filled.SkipPrevious, "Previous", 88) { if (ep.isLive) Playback.nextLive(-1) else Playback.previous() }
                Big(if (fav) Icons.Filled.Star else Icons.Filled.StarBorder, "Favourite", 88) {
                    if (ep.isLive) Store.toggleFavStation(ep.url) else Store.toggleFavorite(ep)
                }
                Big(Icons.Filled.SkipNext, "Next", 88) { if (ep.isLive) Playback.nextLive(1) else Playback.next() }
            }
            TextButton(onClick = close) { Text("Close", style = MaterialTheme.typography.titleLarge) }
        }
    }
}
