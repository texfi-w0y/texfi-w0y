package com.texfi.w0y.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.texfi.w0y.R
import com.texfi.w0y.data.Lyrics
import com.texfi.w0y.data.Thumbnails
import com.texfi.w0y.playback.PlayerConnection
import com.texfi.w0y.playback.PlayerUiState
import com.texfi.w0y.ui.components.CoverImage
import com.texfi.w0y.ui.icons.HairGlyph
import com.texfi.w0y.ui.screens.PlayerViewModel
import com.texfi.w0y.ui.screens.sentence
import com.texfi.w0y.ui.theme.LocalW0yColors
import kotlinx.coroutines.delay

private const val SEEK_STEP_MS = 10_000L

/** Плеер во весь телевизор: обложка слева, справа название, текст песни, полоса и кнопки. */
@Composable
internal fun TvPlayer(state: PlayerUiState, player: PlayerConnection, onClose: () -> Unit) {
    val vm: PlayerViewModel = hiltViewModel()
    val song = state.song ?: return
    val liked by vm.isLiked.collectAsStateWithLifecycle()
    val lyrics by vm.lyrics.collectAsStateWithLifecycle()
    LaunchedEffect(song.id) { vm.ensureLyrics(song) }
    var position by remember { mutableLongStateOf(player.positionMs()) }
    LaunchedEffect(song.id, state.isPlaying) {
        position = player.positionMs()
        while (state.isPlaying) {
            delay(250)
            position = player.positionMs()
        }
    }
    BackHandler(onBack = onClose)
    TvPlayerContent(
        state = state,
        position = position,
        liked = liked,
        lyrics = lyrics,
        onToggle = player::togglePlayPause,
        onNext = { player.skipNext() },
        onPrevious = { player.skipPrevious() },
        onSeek = { by -> player.seekBy(by); position = (position + by).coerceIn(0L, state.durationMs.coerceAtLeast(0L)) },
        onShuffle = { player.toggleShuffle() },
        onRepeat = { player.cycleRepeat() },
        onLike = { vm.toggleLike(song) },
        onPick = { player.playAt(it) },
    )
}

@Composable
internal fun TvPlayerContent(
    state: PlayerUiState,
    position: Long,
    liked: Boolean,
    lyrics: Lyrics?,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onLike: () -> Unit,
    onPick: (Int) -> Unit,
) {
    val song = state.song ?: return
    val colors = LocalW0yColors.current
    val play = remember { FocusRequester() }
    var queueOpen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { play.requestFocus() }
    }
    BackHandler(queueOpen) { queueOpen = false }
    // Стрелки не уводят фокус под плеер, на список, который остался под ним.
    Box(Modifier.fillMaxSize().focusProperties { onExit = { cancelFocusChange() } }.focusGroup().background(Color(0xFF0B0B0D)).testTag("tv-player")) {
        // Цвет обложки фоном. Крошечная картинка растягивается и так мягкая: старым приставкам без
        // размытия хватает её самой, новым её ещё размывает система.
        AsyncImage(Thumbnails.sized(song.thumbnailUrl, 24), null, Modifier.fillMaxSize().blur(48.dp), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0D).copy(alpha = 0.72f)))
        Row(Modifier.fillMaxSize().padding(horizontal = TvEdge, vertical = TvEdgeV + 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CoverImage(song.thumbnailUrl, Thumbnails.HERO, Modifier.size(320.dp), outlined = false)
            Spacer(Modifier.width(44.dp))
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                Text(song.title, style = TvType.title, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(song.artist, style = TvType.section.copy(fontWeight = FontWeight.Medium), color = Color.White.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                Box(Modifier.fillMaxWidth().height(168.dp).padding(vertical = 14.dp), contentAlignment = Alignment.CenterStart) {
                    if (queueOpen) TvQueue(state, onPick) else TvLyrics(lyrics, position)
                }
                SeekBar(position, state.durationMs, onSeek)
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvRound(HairGlyph.SHUFFLE, stringResource(R.string.player_cd_shuffle), onShuffle, side = 44.dp, active = state.shuffle)
                    TvRound(HairGlyph.PREVIOUS, stringResource(R.string.tv_previous), onPrevious)
                    TvRound(if (state.isPlaying) HairGlyph.PAUSE else HairGlyph.PLAY, stringResource(if (state.isPlaying) R.string.tv_pause else R.string.tv_play), onToggle, Modifier.focusRequester(play), side = 64.dp)
                    TvRound(HairGlyph.NEXT, stringResource(R.string.tv_next), onNext)
                    TvRound(
                        if (state.repeatMode == Player.REPEAT_MODE_ONE) HairGlyph.REPEAT_ONE else HairGlyph.REPEAT,
                        stringResource(R.string.player_cd_repeat),
                        onRepeat,
                        side = 44.dp,
                        active = state.repeatMode != Player.REPEAT_MODE_OFF,
                    )
                    Spacer(Modifier.width(8.dp))
                    TvRound(HairGlyph.HEART, stringResource(R.string.player_cd_like), onLike, side = 44.dp, active = liked, fill = if (liked) 1f else 0f)
                    TvRound(HairGlyph.QUEUE, stringResource(R.string.tv_queue), { queueOpen = !queueOpen }, side = 44.dp, active = queueOpen)
                }
                state.error?.let { Text(it, style = TvType.small, color = colors.secondary, modifier = Modifier.padding(top = 12.dp)) }
            }
        }
    }
}

/** Полоса: в фокусе толще, влево и вправо по десять секунд. */
@Composable
private fun SeekBar(position: Long, duration: Long, onSeek: (Long) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val label = stringResource(R.string.tv_seek)
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(22.dp)
                .semantics { contentDescription = label }
                .testTag("tv-seek")
                .onKeyEvent { e ->
                    val by =
                        when (e.key) {
                            Key.DirectionLeft -> -SEEK_STEP_MS
                            Key.DirectionRight -> SEEK_STEP_MS
                            else -> return@onKeyEvent false
                        }
                    if (e.type == KeyEventType.KeyDown) onSeek(by)
                    true
                }
                .focusable(interactionSource = interaction)
                .drawBehind {
                    val h = (if (focused) 8.dp else 4.dp).toPx()
                    val y = (size.height - h) / 2f
                    val r = CornerRadius(h / 2f)
                    val done = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
                    drawRoundRect(Color.White.copy(alpha = 0.22f), androidx.compose.ui.geometry.Offset(0f, y), Size(size.width, h), r)
                    drawRoundRect(Color.White, androidx.compose.ui.geometry.Offset(0f, y), Size(size.width * done, h), r)
                },
        )
        Row(Modifier.fillMaxWidth()) {
            Text(clock(position), style = TvType.small, color = Color.White.copy(alpha = 0.7f))
            Spacer(Modifier.weight(1f))
            Text(clock(duration), style = TvType.small, color = Color.White.copy(alpha = 0.7f))
        }
    }
}

internal fun clock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/** Строка, которая поётся, крупно; соседние бледнее. Без таймкодов текст не показываем: листать его пультом нечем. */
@Composable
private fun TvLyrics(lyrics: Lyrics?, position: Long) {
    val lines = lyrics?.synced.orEmpty()
    if (lines.isEmpty()) return
    val now = lines.indexOfLast { it.timeMs <= position }.coerceAtLeast(0)
    val list = rememberLazyListState()
    LaunchedEffect(now) { list.animateScrollToItem((now - 1).coerceAtLeast(0)) }
    LazyColumn(Modifier.fillMaxSize(), list, userScrollEnabled = false) {
        itemsIndexed(lines) { i, line ->
            val ink by animateColorAsState(Color.White.copy(alpha = if (i == now) 1f else 0.34f), tween(160), label = "tvLine")
            Text(line.text.ifBlank { " " }, style = TvType.section.copy(fontSize = 22.sp, lineHeight = 28.sp), color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 5.dp))
        }
    }
}

@Composable
private fun TvQueue(state: PlayerUiState, onPick: (Int) -> Unit) {
    val list = rememberLazyListState(state.currentIndex.coerceAtLeast(0))
    LazyColumn(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)), list, contentPadding = PaddingValues(vertical = 2.dp)) {
        itemsIndexed(state.queue) { i, song -> TvSongRow(song, { onPick(i) }, playing = i == state.currentIndex) }
    }
}
