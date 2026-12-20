package com.texfi.w0y.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.texfi.w0y.R
import com.texfi.w0y.data.Lyrics
import com.texfi.w0y.data.LyricsSize
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.ui.components.HairIconButton
import com.texfi.w0y.ui.components.HairLoader
import com.texfi.w0y.ui.components.LyricsView
import com.texfi.w0y.ui.icons.HairGlyph
import com.texfi.w0y.ui.theme.GeologicaFamily
import com.texfi.w0y.ui.theme.LocalW0yColors
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Страница текста almost: сверху маленькая обложка, название и исполнитель, «Aa» и
 * «свернуть»; обложка падает на место с отскоком. Дальше крупные жирные строки:
 * звучащая заливается чернилами по ходу пения, спетые уходят вверх. Внизу — откуда
 * текст и перевод, ровная линия хода и три кнопки.
 */
@Composable
internal fun IslandLyricsPage(
    song: SongItem,
    lyrics: Lyrics?,
    translation: List<String>?,
    positionProvider: () -> Long,
    playing: Boolean,
    onSeekLine: (Long) -> Unit,
    loading: Boolean,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    size: LyricsSize,
    onCycleSize: () -> Unit,
    positionMs: Long,
    durationMs: Long,
    onDrag: (Long) -> Unit,
    onDragEnd: () -> Unit,
    translate: @Composable () -> Unit,
) {
    val colors = LocalW0yColors.current
    val closeNow = rememberUpdatedState(onClose)
    val closePx = with(LocalDensity.current) { 56.dp.toPx() }
    val sizeLabel = stringResource(R.string.lyrics_size_title)
    val still = com.texfi.w0y.ui.theme.hairLook.motion == com.texfi.w0y.ui.theme.MotionLevel.OFF
    val land = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (still) 0f else -1f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        land.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 420f))
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        // Шапку можно смахнуть вверх — туда же, откуда текст пришёл.
        Row(
            Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(onDragStart = { total = 0f }) { _, dy ->
                        total += dy
                        if (total < -closePx) { total = 0f; closeNow.value() }
                    }
                }
                .clickable(interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onClose)
                .padding(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlainCover(
                song.thumbnailUrl,
                Modifier
                    .size(52.dp)
                    .graphicsLayer {
                        val d = land.value
                        translationY = d * 90.dp.toPx()
                        rotationZ = d * -10f
                        alpha = (1f + d * 1.4f).coerceIn(0f, 1f)
                        val squash = (d * 2f).coerceIn(0f, 0.1f)
                        scaleX = 1f + squash; scaleY = 1f - squash
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.text.copy(alpha = 0.12f)),
            )
            Column(Modifier.weight(1f).padding(horizontal = 14.dp).hairEnter(0)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = GeologicaFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, letterSpacing = (-0.2).sp),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(song.artist, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, fontSize = 16.sp), color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                Modifier
                    .size(44.dp)
                    .semantics { contentDescription = sizeLabel }
                    .clickable(onClick = onCycleSize),
                contentAlignment = Alignment.Center,
            ) {
                // Буквы растут вместе с выбранным размером — видно, что поменялось.
                val k = when (size) { LyricsSize.SMALL -> 0.86f; LyricsSize.MEDIUM -> 1f; LyricsSize.LARGE -> 1.16f }
                Text("Aa", style = MaterialTheme.typography.bodyLarge.copy(fontFamily = GeologicaFamily, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp * k), color = colors.text)
            }
            HairIconButton(HairGlyph.COLLAPSE, stringResource(R.string.player_collapse), onClose, tint = colors.text, size = 24.dp, weight = 2.2.dp)
        }
        Box(Modifier.weight(1f).fillMaxWidth().hairEnter(1).padding(start = 8.dp, end = 4.dp)) {
            when {
                lyrics != null && lyrics.synced.isNotEmpty() ->
                    LyricsView(
                        lines = lyrics.synced,
                        translation = translation,
                        positionProvider = positionProvider,
                        playing = playing,
                        size = size,
                        onSeek = onSeekLine,
                        big = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                lyrics?.plain != null ->
                    Text(
                        text = lyrics.plain.orEmpty(),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = GeologicaFamily, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.6).sp),
                        color = colors.text,
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
                    )
                loading -> HairLoader(Modifier.size(44.dp).align(Alignment.Center))
                else ->
                    Text(
                        stringResource(R.string.hl_lyrics_none),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = GeologicaFamily, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp),
                        color = colors.textMuted,
                        modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 16.dp),
                    )
            }
        }
        Column(Modifier.fillMaxWidth().hairEnter(2).padding(start = 24.dp, end = 16.dp, top = 4.dp)) {
            lyrics?.source?.let { src ->
                val it = if (src == com.texfi.w0y.data.EmbeddedLyrics.SOURCE) stringResource(R.string.lyrics_source_file) else src
                Text(it, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = colors.textMuted, maxLines = 1, modifier = Modifier.padding(bottom = 4.dp))
            }
            translate()
        }
        Column(Modifier.fillMaxWidth().hairEnter(3).padding(horizontal = 24.dp).padding(top = 4.dp, bottom = 6.dp)) {
            AlmostSeekLine(positionMs, durationMs, onDrag, onDragEnd)
            AlmostKeys(playing, onPrevious, onToggle, onNext, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}
