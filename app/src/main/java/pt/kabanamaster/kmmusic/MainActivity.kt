package pt.kabanamaster.kmmusic

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

private data class Track(val uri: Uri, val title: String, val subtitle: String = "Ficheiro local")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val exo = ExoPlayer.Builder(this).build()
        setContent {
            KMTheme {
                KMHome(
                    player = exo,
                    disposePlayer = { exo.release() }
                )
            }
        }
    }
}

@Composable
private fun KMTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Color(0xFFB7F36B),
        secondary = Color(0xFF8FD34F),
        background = Color(0xFF080A09),
        surface = Color(0xFF111512),
        surfaceVariant = Color(0xFF1B211D)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun KMHome(player: ExoPlayer, disposePlayer: () -> Unit) {
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var selected by remember { mutableIntStateOf(-1) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                selected = player.currentMediaItemIndex
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); disposePlayer() }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            val added = uris.map { uri ->
                val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBefore('?') ?: "Áudio"
                Track(uri, name)
            }
            tracks = (tracks + added).distinctBy { it.uri }
            if (selected < 0 && tracks.isEmpty()) selected = 0
        }
    }

    LaunchedEffect(player, selected, playing) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.takeIf { it > 0 } ?: 0L
            kotlinx.coroutines.delay(500)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF080A09))) {
        val wide = maxWidth > 700.dp
        if (wide) {
            Row(Modifier.fillMaxSize().padding(28.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(1.15f).fillMaxHeight()) {
                    Header(onAdd = { picker.launch(arrayOf("audio/*")) })
                    Spacer(Modifier.height(24.dp))
                    FeaturedPlayer(tracks.getOrNull(selected), playing, position, duration,
                        onToggle = { if (player.isPlaying) player.pause() else player.play() },
                        onPrevious = { player.seekToPreviousMediaItem() },
                        onNext = { player.seekToNextMediaItem() })
                }
                LibraryPanel(tracks, selected, Modifier.weight(1f).fillMaxHeight()) { index ->
                    selected = index
                    player.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) }, index, 0L)
                    player.prepare()
                    player.play()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 22.dp)) {
                Header(onAdd = { picker.launch(arrayOf("audio/*")) })
                Spacer(Modifier.height(18.dp))
                FeaturedPlayer(tracks.getOrNull(selected), playing, position, duration,
                    onToggle = { if (player.isPlaying) player.pause() else player.play() },
                    onPrevious = { player.seekToPreviousMediaItem() },
                    onNext = { player.seekToNextMediaItem() })
                Spacer(Modifier.height(20.dp))
                LibraryPanel(tracks, selected, Modifier.weight(1f)) { index ->
                    selected = index
                    player.setMediaItems(tracks.map { MediaItem.fromUri(it.uri) }, index, 0L)
                    player.prepare()
                    player.play()
                }
            }
        }
    }
}

@Composable
private fun Header(onAdd: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFB7F36B), Color(0xFF5A9B38)))),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Default.GraphicEq, null, tint = Color(0xFF091006), modifier = Modifier.size(26.dp))
            }
            Column {
                Text("KM MUSIC", fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("A tua música. Sem limites.", color = Color(0xFF89928B), fontSize = 11.sp)
            }
        }
        FilledTonalIconButton(onClick = onAdd, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Add, contentDescription = "Adicionar música")
        }
    }
}

@Composable
private fun FeaturedPlayer(
    track: Track?, playing: Boolean, position: Long, duration: Long,
    onToggle: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF202B20), Color(0xFF111713), Color(0xFF111512))))
        .padding(22.dp).animateContentSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("A REPRODUZIR", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Icon(Icons.Default.GraphicEq, null, tint = Color(0xFFB7F36B))
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().aspectRatio(1.35f).clip(RoundedCornerShape(22.dp))
            .background(Brush.radialGradient(listOf(Color(0xFF394C32), Color(0xFF172019), Color(0xFF0D110E)))),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Album, null, tint = Color(0xFFB7F36B).copy(alpha = .8f), modifier = Modifier.size(92.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(track?.title ?: "Escolhe a tua música", fontSize = 22.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(track?.subtitle ?: "Adiciona ficheiros para começar", color = Color(0xFF8E9990), fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        Slider(value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
            onValueChange = { }, valueRange = 0f..(duration.coerceAtLeast(1L).toFloat()),
            colors = SliderDefaults.colors(thumbColor = Color(0xFFB7F36B), activeTrackColor = Color(0xFFB7F36B)))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(timeText(position), color = Color(0xFF89928B), fontSize = 10.sp)
            Text(timeText(duration), color = Color(0xFF89928B), fontSize = 10.sp)
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Default.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
            FilledIconButton(onClick = onToggle, modifier = Modifier.size(64.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFB7F36B), contentColor = Color(0xFF0A1007))) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
    }
}

@Composable
private fun LibraryPanel(tracks: List<Track>, selected: Int, modifier: Modifier, onSelect: (Int) -> Unit) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("A TUA BIBLIOTECA", fontSize = 11.sp, color = Color(0xFFB7F36B), fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("Músicas", fontSize = 23.sp, fontWeight = FontWeight.Bold)
            }
            Text("${tracks.size} faixas", color = Color(0xFF89928B), fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        if (tracks.isEmpty()) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(Color(0xFF111512)).padding(24.dp),
                contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.LibraryMusic, null, tint = Color(0xFF78847A), modifier = Modifier.size(42.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("A biblioteca está vazia", fontWeight = FontWeight.SemiBold)
                    Text("Toca no + para escolher ficheiros de áudio.", color = Color(0xFF89928B), fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                itemsIndexed(tracks) { index, track ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(if (index == selected) Color(0xFF263324) else Color(0xFF111512))
                        .clickable { onSelect(index) }.focusable().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF202B20)), contentAlignment = Alignment.Center) {
                            Icon(if (index == selected) Icons.Default.Equalizer else Icons.Default.MusicNote, null,
                                tint = Color(0xFFB7F36B))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(track.subtitle, color = Color(0xFF89928B), fontSize = 11.sp)
                        }
                        if (index == selected) Icon(Icons.Default.VolumeUp, null, tint = Color(0xFFB7F36B))
                    }
                }
            }
        }
    }
}

private fun timeText(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
