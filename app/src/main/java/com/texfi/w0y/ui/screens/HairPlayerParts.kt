package com.texfi.w0y.ui.screens

import androidx.compose.foundation.layout.fillMaxHeight

import com.texfi.w0y.ui.theme.matte

import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import com.texfi.w0y.ui.theme.HairTitleStyle
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.basicMarquee
import com.texfi.w0y.ui.components.fadeEdges
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.texfi.w0y.R
import com.texfi.w0y.data.NumberText
import com.texfi.w0y.data.PlayerLayout
import com.texfi.w0y.data.Reverb
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.data.SoundProfile
import com.texfi.w0y.ui.components.Buzz
import com.texfi.w0y.ui.components.DownloadButton
import com.texfi.w0y.ui.components.ExplicitBadge
import com.texfi.w0y.ui.components.HairIconButton
import com.texfi.w0y.ui.components.HairMath
import com.texfi.w0y.ui.components.HairPlayButton
import com.texfi.w0y.ui.components.VersionBadge
import com.texfi.w0y.ui.components.hairSpec
import com.texfi.w0y.ui.components.rememberHaptics
import com.texfi.w0y.ui.icons.HairGlyph
import com.texfi.w0y.ui.icons.HairIcon
import com.texfi.w0y.ui.theme.Contrast
import com.texfi.w0y.ui.theme.HairTokens
import com.texfi.w0y.ui.theme.HairScreenTitleStyle
import com.texfi.w0y.ui.theme.LocalW0yColors
import com.texfi.w0y.ui.theme.PixelSectionLabel
import com.texfi.w0y.ui.theme.asLabel
import com.texfi.w0y.ui.theme.asTitle
import com.texfi.w0y.ui.theme.hairLook
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Верхняя строка плеера Hairline: свернуть, «играет · N из M», визуализатор, подставка. */
@Composable
internal fun HairPlayerHeader(
    onCollapse: () -> Unit,
    position: String?,
    visualizerOn: Boolean,
    onToggleArt: () -> Unit,
    onMenu: () -> Unit,
    lyricsOn: Boolean,
    onToggleLyrics: () -> Unit,
    videoAvailable: Boolean,
    videoOn: Boolean,
    onToggleVideo: () -> Unit,
) {
    val colors = LocalW0yColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        HairIconButton(HairGlyph.COLLAPSE, stringResource(R.string.player_collapse), onCollapse, tint = colors.text)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.player_now_playing).removePrefix("❯ ").asLabel(),
                style = PixelSectionLabel,
                color = Contrast.ensure(colors.accent, colors.background),
            )
            if (position != null) Text(position, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
        val on = Contrast.ensure(colors.accent, colors.background)
        if (videoAvailable) {
            LabelledIcon(HairGlyph.VIDEO, R.string.hl_cd_video, R.string.tip_video, onToggleVideo, if (videoOn) on else colors.textMuted)
        }
        LabelledIcon(HairGlyph.LYRICS, R.string.player_lyrics, R.string.tip_lyrics, onToggleLyrics, if (lyricsOn) on else colors.textMuted)
        LabelledIcon(HairGlyph.WAVE, R.string.player_visualizer, R.string.tip_visual, onToggleArt, if (visualizerOn) on else colors.textMuted)
        LabelledIcon(HairGlyph.DOTS, R.string.player_menu, R.string.tip_more, onMenu, colors.textMuted)
    }
}

/**
 * Шапка постера Hairline New: слева «свернуть», справа «···». Видео — ещё один кружок,
 * только у треков с клипом. Визуализатор включается касанием обложки.
 */
@Composable
internal fun IslandPlayerHeader(
    onCollapse: () -> Unit,
    onMenu: () -> Unit,
    videoAvailable: Boolean,
    videoOn: Boolean,
    onToggleVideo: () -> Unit,
) {
    val colors = LocalW0yColors.current
    // almost: просто знаки на обложке, без кружков; читаются за счёт вуали под шапкой.
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        HairIconButton(HairGlyph.COLLAPSE, stringResource(R.string.player_collapse), onCollapse, tint = colors.text, size = 24.dp, weight = ALMOST_STROKE)
        Spacer(Modifier.weight(1f))
        if (videoAvailable) {
            HairIconButton(HairGlyph.VIDEO, stringResource(R.string.hl_cd_video), onToggleVideo, tint = if (videoOn) colors.text else colors.text.copy(alpha = 0.6f), size = 26.dp, weight = ALMOST_STROKE)
        }
    }
}

/** Название постера и лайк справа от него, на одной линии. */
@Composable
internal fun IslandTitleRow(
    liked: Boolean,
    onLike: () -> Unit,
    modifier: Modifier = Modifier,
    onMenu: (() -> Unit)? = null,
    title: @Composable (Modifier) -> Unit,
) {
    val colors = LocalW0yColors.current
    val likeFill by animateFloatAsState(if (liked) 1f else 0f, hairSpec(HairTokens.MID_MS), label = "islandLike")
    // Лайк и «…» справа от названия, как у Apple; оба в цвет текста.
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        title(Modifier.weight(1f))
        HairIconButton(HairGlyph.HEART, stringResource(R.string.player_cd_like), onLike, tint = colors.text, size = 24.dp, fill = { likeFill }, weight = ALMOST_STROKE)
        if (onMenu != null) HairIconButton(HairGlyph.DOTS, stringResource(R.string.player_menu), onMenu, tint = colors.text, size = 24.dp, weight = ALMOST_STROKE)
    }
}

/**
 * Низ плеера almost, как у Apple: три знака, текст, куда играет, очередь. Под средним
 * подписано устройство, если звук идёт не в динамик телефона. Включённый текст
 * отмечен мягким кругом под знаком.
 */
@Composable
internal fun AlmostPlayerDock(
    lyricsOn: Boolean,
    onLyrics: () -> Unit,
    output: String?,
    onOutput: () -> Unit,
    onQueue: () -> Unit,
) {
    val colors = LocalW0yColors.current
    val on by animateFloatAsState(if (lyricsOn) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "dockLyrics")
    Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(44.dp)
                    .graphicsLayer { alpha = on; scaleX = 0.7f + 0.3f * on; scaleY = 0.7f + 0.3f * on }
                    .background(colors.text.copy(alpha = 0.14f), androidx.compose.foundation.shape.CircleShape),
            )
            HairIconButton(HairGlyph.LYRICS, stringResource(R.string.player_lyrics), onLyrics, tint = androidx.compose.ui.graphics.lerp(colors.text.copy(alpha = 0.85f), colors.text, on), size = 26.dp, weight = ALMOST_STROKE)
        }
        Column(Modifier.weight(1.4f), horizontalAlignment = Alignment.CenterHorizontally) {
            HairIconButton(HairGlyph.HEADPHONES, stringResource(R.string.player_cd_output), onOutput, tint = colors.text.copy(alpha = if (output != null) 1f else 0.85f), size = 26.dp, weight = ALMOST_STROKE)
            androidx.compose.animation.AnimatedVisibility(output != null) {
                Text(
                    output.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.offset(y = (-6).dp),
                )
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            HairIconButton(HairGlyph.QUEUE, stringResource(R.string.sheet_queue), onQueue, tint = colors.text.copy(alpha = 0.85f), size = 26.dp, weight = ALMOST_STROKE)
        }
    }
}

/** Иконка с короткой подписью под ней: новичку видно, что она делает, без долгого нажатия. */
@Composable
private fun LabelledIcon(glyph: HairGlyph, description: Int, label: Int, onClick: () -> Unit, tint: androidx.compose.ui.graphics.Color) {
    val colors = LocalW0yColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HairIconButton(glyph, stringResource(description), onClick, tint = tint)
        Text(
            stringResource(label).asLabel(),
            style = com.texfi.w0y.ui.theme.HairLabelStyle.copy(fontSize = 10.sp, letterSpacing = 0.3.sp),
            color = if (tint == colors.textMuted) colors.textMuted.copy(alpha = 0.8f) else tint,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.offset(y = (-8).dp),
        )
    }
}

@Composable
internal fun MenuChips(title: String, hint: String?, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = LocalW0yColors.current
    val look = hairLook
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(look.pillRadius.coerceAtMost(6.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            Text(title.asLabel(), style = com.texfi.w0y.ui.theme.HairLabelStyle, color = colors.text, modifier = Modifier.weight(1f))
            if (hint != null) Text(hint, style = com.texfi.w0y.ui.theme.HairLabelStyle, color = Contrast.ensure(colors.accent, colors.surface))
        }
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, label ->
                val active = i == selected
                Box(
                    Modifier
                        .heightIn(min = 40.dp)
                        .clip(shape)
                        .background(if (active) colors.text else androidx.compose.ui.graphics.Color.Transparent)
                        .then(if (active) Modifier else Modifier.border(look.line, colors.outline, shape))
                        .clickable { onSelect(i) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label.asLabel(), style = com.texfi.w0y.ui.theme.HairLabelStyle, color = if (active) colors.background else colors.text, maxLines = 1)
                }
            }
        }
    }
}

/**
 * Название и исполнитель. В раскладке «диск» — по центру под диском, в
 * «минимум» — крупно (широкий гротеск, заглавными, до трёх строк), в
 * «компакт» — слева, рядом с маленьким диском.
 */
@Composable
internal fun HairTitleBlock(
    song: SongItem,
    layout: PlayerLayout,
    own: SoundProfile?,
    modifier: Modifier = Modifier,
    onArtist: ((com.texfi.w0y.data.ArtistLink) -> Unit)? = null,
    onAlbum: (() -> Unit)? = null,
) {
    val colors = LocalW0yColors.current
    // almost: исполнитель того же размера, что название, только тоньше и тише.
    val artistStyle = if (com.texfi.w0y.ui.theme.isIsland) MaterialTheme.typography.bodyLarge.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium) else MaterialTheme.typography.bodyMedium
    // Hairline New: постер выровнен влево — подпись, название и линейка по одному краю.
    val centered = layout == PlayerLayout.RING && !com.texfi.w0y.ui.theme.isIsland
    val align = if (centered) Alignment.CenterHorizontally else Alignment.Start
    // Название ведёт в альбом, имя — к исполнителю; долгое нажатие по-прежнему копирует.
    val toAlbum = onAlbum?.takeIf { song.albumId != null }
    val links = if (onArtist != null) song.artistLinks() else emptyList()
    Column(modifier.fillMaxWidth(), horizontalAlignment = align) {
        if (song.explicit) {
            ExplicitBadge()
            Spacer(Modifier.height(6.dp))
        }
        if (layout == PlayerLayout.MINIMAL) {
            Text(
                text = song.title.asTitle(),
                style = HairScreenTitleStyle,
                color = colors.text,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.copyOnLongPress(song.title, toAlbum).testTag("player-title"),
            )
        } else {
            // Края гаснут только у названия, которое правда едет: короткому они съедали буквы.
            var overflows by remember(song.title) { mutableStateOf(false) }
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart) {
            val roomPx = constraints.maxWidth
            Text(
                text = song.title,
                // Hairline New: название — заголовок постера, крупно и в одну строку; длинное едет.
                style = if (com.texfi.w0y.ui.theme.isIsland) HairTitleStyle.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp) else HairTitleStyle.copy(fontSize = 21.sp, lineHeight = 28.sp),
                // Долгое нажатие копирует название — чтобы найти трек где-то ещё.
                modifier = Modifier.copyOnLongPress(song.title, toAlbum).testTag("player-title").then(if (overflows) Modifier.fadeEdges() else Modifier).basicMarquee(),
                onTextLayout = { overflows = it.size.width > roomPx },
                color = colors.text,
                maxLines = 1,
                textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            )
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (links.isEmpty()) {
                Text(
                    text = song.artist,
                    style = artistStyle,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).copyOnLongPress(song.artist),
                )
            } else {
                // У фита каждое имя — своя ссылка. Имена ярче подписи: видно, что они нажимаются.
                Row(
                    Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    links.forEachIndexed { i, link ->
                        if (i > 0) Text(", ", style = artistStyle, color = colors.textMuted)
                        Text(
                            text = link.name,
                            style = artistStyle.copy(fontWeight = FontWeight.Medium),
                            color = colors.text.copy(alpha = 0.9f),
                            maxLines = 1,
                            modifier = Modifier.copyOnLongPress(link.name) { onArtist?.invoke(link) }.testTag("player-artist-$i").padding(vertical = if (com.texfi.w0y.ui.theme.isIsland) 0.dp else 6.dp),
                        )
                    }
                }
            }
            own?.takeIf { !it.isPlain }?.let {
                Spacer(Modifier.width(8.dp))
                VersionBadge(it.label)
            }
        }
    }
}

/** Ряд действий над треком: лайк, закрепить, в плейлист, скачать, поделиться, таймер сна. */
@Composable
internal fun HairActionsRow(
    song: SongItem,
    liked: Boolean,
    pinned: Boolean,
    sharing: Boolean,
    sleepLeftMs: Long?,
    onLike: () -> Unit,
    onPin: () -> Unit,
    onAdd: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onSleep: () -> Unit,
    onCopyLink: (() -> Unit)? = null,
    /** Hairline New ставит лайк рядом с названием — здесь его тогда нет. */
    showLike: Boolean = true,
) {
    val colors = LocalW0yColors.current
    val tone = Contrast.ensure(colors.accent, colors.background)
    val likeFill by animateFloatAsState(if (liked) 1f else 0f, hairSpec(HairTokens.MID_MS), label = "likeFill")
    val pinFill by animateFloatAsState(if (pinned) 1f else 0f, hairSpec(HairTokens.MID_MS), label = "pinFill")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        if (showLike) HairIconButton(HairGlyph.HEART, stringResource(R.string.player_cd_like), onLike, tint = if (liked) tone else colors.textMuted, fill = { likeFill })
        HairIconButton(HairGlyph.PIN, stringResource(R.string.player_cd_pin), onPin, tint = if (pinned) tone else colors.textMuted, fill = { pinFill })
        HairIconButton(HairGlyph.PLUS, stringResource(R.string.player_cd_playlist), onAdd)
        Box(Modifier.size(HairTokens.TOUCH), contentAlignment = Alignment.Center) { DownloadButton(song.id, onDownload = onDownload) }
        HairIconButton(HairGlyph.SHARE, stringResource(R.string.player_cd_share), onShare, tint = if (sharing) tone else colors.textMuted)
        if (onCopyLink != null) HairIconButton(HairGlyph.LINK, stringResource(R.string.copy_link), onCopyLink)
        HairSleepButton(sleepLeftMs, onSleep)
    }
}

/** Луна таймера сна; пока идёт отсчёт — вокруг неё дуга, которая убывает. */
@Composable
internal fun HairSleepButton(leftMs: Long?, onClick: () -> Unit) {
    val colors = LocalW0yColors.current
    val look = hairLook
    val tone = Contrast.ensure(colors.accent, colors.background)
    // Исходная длина — первое значение, с которого пошёл отсчёт.
    var total by remember { mutableStateOf(0L) }
    if (leftMs == null) total = 0L else if (leftMs > total) total = leftMs
    val fraction = if (leftMs != null && total > 0) (leftMs.toFloat() / total).coerceIn(0f, 1f) else 0f
    Box(contentAlignment = Alignment.Center) {
        HairIconButton(
            HairGlyph.MOON,
            stringResource(R.string.player_cd_sleep),
            onClick,
            tint = if (leftMs != null) tone else colors.textMuted,
        )
        if (leftMs != null) {
            Canvas(Modifier.size(HairTokens.TOUCH)) {
                val w = look.line.toPx()
                val inset = 4.dp.toPx() + w
                val rect = Size(size.width - inset * 2, size.height - inset * 2)
                drawArc(colors.border, 0f, 360f, false, Offset(inset, inset), rect, style = Stroke(w))
                drawArc(colors.progress, -90f, 360f * fraction, false, Offset(inset, inset), rect, style = Stroke(w * 1.4f, cap = StrokeCap.Round))
            }
        }
    }
}

/**
 * Линия перемотки для раскладок без диска: тонкая дорожка, синий прогресс,
 * бегунок-кольцо, который растёт под пальцем. Позиция пальца показывается,
 * пока тянут, а не то, что у плеера, — иначе бегунок дёргался бы назад.
 */
@Composable
internal fun HairSeekLine(positionMs: Long, durationMs: Long, onDrag: (Long) -> Unit, onDragEnd: () -> Unit) {
    if (com.texfi.w0y.ui.theme.isIsland) {
        AlmostSeekLine(positionMs, durationMs, onDrag, onDragEnd)
        return
    }
    val colors = LocalW0yColors.current
    val look = hairLook
    var dragging by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(if (dragging) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "seekGrow")
    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(HairTokens.TOUCH)
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { at ->
                        dragging = true
                        if (durationMs > 0) onDrag(((at.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                    },
                    onDragEnd = { dragging = false; onDragEnd() },
                    onDragCancel = { dragging = false; onDragEnd() },
                ) { change, _ ->
                    change.consume()
                    if (durationMs > 0) onDrag(((change.position.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                }
            }
            .pointerInput(durationMs) {
                detectTapGestures { at ->
                    if (durationMs > 0) {
                        onDrag(((at.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                        onDragEnd()
                    }
                }
            },
    ) {
        val w = look.line.toPx() * (1f + 1.2f * grow)
        val pad = 10.dp.toPx()
        val y = size.height / 2f
        drawLine(colors.border, Offset(pad, y), Offset(size.width - pad, y), w, StrokeCap.Round)
        val x = pad + (size.width - pad * 2) * progress
        if (progress > 0f) drawLine(colors.progress, Offset(pad, y), Offset(x, y), w, StrokeCap.Round)
        val r = (6.dp.toPx() + 3.dp.toPx() * grow)
        drawCircle(colors.background, r, Offset(x, y))
        drawCircle(colors.progress, r, Offset(x, y), style = Stroke(look.line.toPx() * (1f + grow)))
    }
}

/**
 * Перемотка almost: ровная линия со скруглёнными концами, без бегунка. Под пальцем она
 * становится толще, а время под ней ярче, чтобы было видно, куда попадёшь.
 */
@Composable
internal fun AlmostSeekLine(positionMs: Long, durationMs: Long, onDrag: (Long) -> Unit, onDragEnd: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalW0yColors.current
    var dragging by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(if (dragging) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "almostSeek")
    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val seekLabel = stringResource(R.string.island_seek)
    val times = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold)
    Column(modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(32.dp)
                .semantics {
                    contentDescription = seekLabel
                    progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                    setProgress { target ->
                        if (durationMs <= 0) return@setProgress false
                        onDrag((target.coerceIn(0f, 1f) * durationMs).toLong())
                        onDragEnd()
                        true
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { at ->
                            dragging = true
                            if (durationMs > 0) onDrag(((at.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                        },
                        onDragEnd = { dragging = false; onDragEnd() },
                        onDragCancel = { dragging = false; onDragEnd() },
                    ) { change, _ ->
                        change.consume()
                        if (durationMs > 0) onDrag(((change.position.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                    }
                }
                .pointerInput(durationMs) {
                    detectTapGestures { at ->
                        if (durationMs > 0) {
                            onDrag(((at.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                            onDragEnd()
                        }
                    }
                },
        ) {
            val w = 7.dp.toPx() + 5.dp.toPx() * grow
            val y = size.height / 2f
            val half = w / 2f
            drawLine(colors.text.copy(alpha = 0.2f), Offset(half, y), Offset(size.width - half, y), w, StrokeCap.Round)
            val x = half + (size.width - w) * progress
            if (progress > 0f) drawLine(colors.text.copy(alpha = 0.75f + 0.25f * grow), Offset(half, y), Offset(x, y), w, StrokeCap.Round)
        }
        Row(Modifier.fillMaxWidth().offset(y = (-4).dp)) {
            val ink = colors.text.copy(alpha = 0.6f + 0.4f * grow)
            Text(HairMath.formatTime(positionMs), style = times, color = ink)
            Spacer(Modifier.weight(1f))
            val left = if (durationMs > 0) durationMs - positionMs else 0L
            Text(if (durationMs > 0) "-" + HairMath.formatTime(left.coerceAtLeast(0L)) else HairMath.formatTime(durationMs), style = times, color = ink)
        }
    }
}

/**
 * Перемотка Hairline New — линейка. Штрих через каждые 6 dp, каждый восьмой длиннее;
 * сыгранное светлее, текущее место — черта акцента с квадратиком сверху. Пока тянут,
 * штрихи у пальца вытягиваются, как под лупой, а квадратик растёт — видно, куда попадёшь.
 */
@Composable
internal fun IslandRuler(positionMs: Long, durationMs: Long, onDrag: (Long) -> Unit, onDragEnd: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalW0yColors.current
    val tone = Contrast.ensure(colors.accent, colors.background)
    var dragging by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(if (dragging) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "rulerGrow")
    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val seekLabel = stringResource(R.string.island_seek)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(HairTokens.TOUCH)
            .semantics {
                contentDescription = seekLabel
                progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(progress, 0f..1f)
                setProgress { target ->
                    if (durationMs <= 0) return@setProgress false
                    onDrag((target.coerceIn(0f, 1f) * durationMs).toLong())
                    onDragEnd()
                    true
                }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { at ->
                        dragging = true
                        if (durationMs > 0) onDrag(((at.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                    },
                    onDragEnd = { dragging = false; onDragEnd() },
                    onDragCancel = { dragging = false; onDragEnd() },
                ) { change, _ ->
                    change.consume()
                    if (durationMs > 0) onDrag(((change.position.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                }
            }
            .pointerInput(durationMs) {
                detectTapGestures { at ->
                    if (durationMs > 0) {
                        onDrag(((at.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                        onDragEnd()
                    }
                }
            },
    ) {
        val base = size.height / 2f + 9.dp.toPx()
        val step = 6.dp.toPx()
        val n = (size.width / step).toInt().coerceAtLeast(8)
        val gap = (size.width - 1f) / n
        val head = 0.5f + (size.width - 1f) * progress
        val lens = 40.dp.toPx()
        val line = 1.dp.toPx()
        for (i in 0..n) {
            val x = 0.5f + i * gap
            val major = i % 8 == 0
            val played = x <= head
            // Лупа: ближе к пальцу — длиннее, по плавной кривой, на краю лупы — как было.
            val near = (1f - kotlin.math.abs(x - head) / lens).coerceIn(0f, 1f)
            val k = 1f + 0.8f * grow * near * near * (3f - 2f * near)
            val h = (if (major) 9.dp.toPx() else 4.5.dp.toPx()) * k
            val ink =
                when {
                    played -> colors.text.copy(alpha = 0.78f)
                    major -> colors.text.copy(alpha = 0.3f)
                    else -> colors.text.copy(alpha = 0.16f)
                }
            drawLine(ink, Offset(x, base - h), Offset(x, base), line)
        }
        drawLine(colors.text.copy(alpha = 0.14f), Offset(0f, base + line / 2f), Offset(size.width, base + line / 2f), line)
        drawLine(colors.text, Offset(0f, base + line / 2f), Offset(head, base + line / 2f), line)
        val top = base - 18.dp.toPx() - 4.dp.toPx() * grow
        drawLine(tone, Offset(head, top), Offset(head, base + 4.dp.toPx()), 1.5.dp.toPx())
        val sq = 5.dp.toPx() + 2.dp.toPx() * grow
        drawRect(tone, Offset(head - sq / 2f, top - sq / 2f), androidx.compose.ui.geometry.Size(sq, sq))
    }
}

/** Время слева и справа и шаг перемотки по краям: «0:42  −10  +10  3:15». */
@Composable
internal fun HairTimeRow(
    positionMs: Long,
    durationMs: Long,
    stepSec: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
) {
    // almost: время уже под линией перемотки, а пилюли «−10/+10» там не нужны.
    if (com.texfi.w0y.ui.theme.isIsland) return
    val colors = LocalW0yColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(HairMath.formatTime(positionMs), style = MaterialTheme.typography.labelMedium, color = colors.progress.let { Contrast.ensure(it, colors.background) })
        Spacer(Modifier.weight(1f))
        HairStepChip(stringResource(R.string.player_seek_back, stepSec), onBack)
        Spacer(Modifier.width(10.dp))
        HairStepChip(stringResource(R.string.player_seek_forward, stepSec), onForward)
        Spacer(Modifier.weight(1f))
        Text(HairMath.formatTime(durationMs), style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
    }
}

/** Пилюля-контур «−10» / «+10»; нажатие даёт короткий импульс — заполнение на миг. */
@Composable
private fun HairStepChip(text: String, onClick: () -> Unit) {
    val colors = LocalW0yColors.current
    val look = hairLook
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "stepChip")
    val tone = Contrast.ensure(colors.accent, colors.background)
    val tap = com.texfi.w0y.ui.components.rememberTapHaptic()
    Box(
        Modifier
            .heightInTouch()
            .clickable(interactionSource = interaction, indication = null) {
                tap()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .border(look.line, androidx.compose.ui.graphics.lerp(colors.outline, tone, press), RoundedCornerShape(look.pillRadius))
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) { Text(text, style = MaterialTheme.typography.labelMedium, color = androidx.compose.ui.graphics.lerp(colors.text, tone, press)) }
    }
}

private fun Modifier.heightInTouch(): Modifier = this.then(Modifier.height(HairTokens.TOUCH).padding(horizontal = 0.dp))

/** Транспорт Hairline: shuffle · prev · большая круглая Play · next · repeat. */
@Composable
internal fun HairTransport(
    playing: Boolean,
    shuffle: Boolean,
    repeatActive: Boolean,
    repeatOne: Boolean,
    onShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
    playSize: Dp = 88.dp,
    /** У fl0w «перемешать» нет: порядок собран под настроение. Место остаётся — ряд не сдвигается. */
    showShuffle: Boolean = true,
) {
    if (com.texfi.w0y.ui.theme.isIsland) {
        AlmostTransport(playing, shuffle, repeatActive, repeatOne, onShuffle, onPrevious, onToggle, onNext, onRepeat, showShuffle)
        return
    }
    val colors = LocalW0yColors.current
    val tone = Contrast.ensure(colors.accent, colors.background)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            val shuffleAlpha by animateFloatAsState(if (showShuffle) 1f else 0f, hairSpec(HairTokens.MID_MS), label = "shuffleOut")
            Box(Modifier.size(HairTokens.TOUCH).graphicsLayer { alpha = shuffleAlpha; scaleX = 0.6f + 0.4f * shuffleAlpha; scaleY = 0.6f + 0.4f * shuffleAlpha }) {
                if (shuffleAlpha > 0.01f) HairIconButton(HairGlyph.SHUFFLE, stringResource(R.string.player_cd_shuffle), if (showShuffle) onShuffle else ({}), tint = if (shuffle) tone else colors.textMuted)
            }
            HairIconButton(HairGlyph.PREVIOUS, stringResource(R.string.hl_cd_prev), onPrevious, tint = colors.text, size = 28.dp)
            HairPlayButton(playing = playing, onClick = onToggle, size = playSize)
            HairIconButton(HairGlyph.NEXT, stringResource(R.string.hl_cd_next), onNext, tint = colors.text, size = 28.dp)
            // Повтор одного — «1» внутри петли, как принято везде; подпись под кнопкой не нужна.
            HairIconButton(
                if (repeatOne) HairGlyph.REPEAT_ONE else HairGlyph.REPEAT,
                stringResource(if (repeatOne) R.string.player_repeat_one else R.string.player_cd_repeat),
                onRepeat,
                tint = if (repeatActive) tone else colors.textMuted,
            )
        }
    }
}

/**
 * Круглый регулятор тонкой дугой: шкала 270°, деления, значение в центре.
 * Тянется по кругу (угол пальца — значение) и ставится тапом по дуге.
 * Значение уходит наружу, когда палец поднят; во время движения показывается
 * то, что под пальцем. Для TalkBack — обычный диапазон со шагом.
 */
@Composable
internal fun HairDial(
    label: String,
    valueText: (Float) -> String,
    fraction: Float,
    steps: Int,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
) {
    val colors = LocalW0yColors.current
    val look = hairLook
    val haptic = rememberHaptics()
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = drag ?: fraction
    val grow by animateFloatAsState(if (drag != null) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "dialGrow")
    val tone = Contrast.ensure(colors.accent, colors.background)
    fun snap(f: Float): Float = if (steps > 0) (Math.round(f * steps) / steps.toFloat()) else f
    val description = "$label ${valueText(shown)}"
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f, if (steps > 0) steps - 1 else 0)
                    setProgress { target -> onCommit(snap(target.coerceIn(0f, 1f))); true }
                }
                .pointerInput(steps) {
                    detectTapGestures { at ->
                        val f = snap(HairMath.dialFraction(at.x - this.size.width / 2f, at.y - this.size.height / 2f))
                        haptic(Buzz.SELECT)
                        onCommit(f)
                    }
                }
                .pointerInput(steps) {
                    var last = -1f
                    detectDragGestures(
                        onDragStart = { at ->
                            val f = snap(HairMath.dialFraction(at.x - this.size.width / 2f, at.y - this.size.height / 2f))
                            drag = f
                            last = f
                        },
                        onDragEnd = {
                            drag?.let(onCommit)
                            drag = null
                        },
                        onDragCancel = { drag = null },
                    ) { change, _ ->
                        change.consume()
                        val f = snap(HairMath.dialFraction(change.position.x - this.size.width / 2f, change.position.y - this.size.height / 2f))
                        // Не перескакивать с одного края на другой через пустой сектор.
                        if (kotlin.math.abs(f - (drag ?: f)) < 0.6f) {
                            drag = f
                            if (f != last) {
                                last = f
                                haptic(Buzz.TAP)
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(size)) {
                val w = look.line.toPx()
                val inset = 8.dp.toPx()
                val rect = Size(this.size.width - inset * 2, this.size.height - inset * 2)
                val topLeft = Offset(inset, inset)
                drawArc(colors.border, 135f, 270f, false, topLeft, rect, style = Stroke(w, cap = StrokeCap.Round))
                if (shown > 0f) {
                    drawArc(tone, 135f, 270f * shown, false, topLeft, rect, style = Stroke(w * (1f + 0.8f * grow), cap = StrokeCap.Round))
                }
                // Метки шкалы: деления по числу шагов (или 11 у плавной шкалы).
                val marks = if (steps > 0) steps + 1 else 11
                val r = rect.width / 2f
                val c = center
                for (i in 0 until marks) {
                    val a = (135f + 270f * i / (marks - 1)) * (PI.toFloat() / 180f)
                    val outer = r + 5.dp.toPx()
                    val inner = r + 1.dp.toPx()
                    drawLine(
                        if (i / (marks - 1f) <= shown + 0.001f) tone else colors.outline,
                        Offset(c.x + cos(a) * inner, c.y + sin(a) * inner),
                        Offset(c.x + cos(a) * outer, c.y + sin(a) * outer),
                        w,
                        StrokeCap.Round,
                    )
                }
                // Бегунок на конце дуги.
                val ta = (135f + 270f * shown) * (PI.toFloat() / 180f)
                val tp = Offset(c.x + cos(ta) * r, c.y + sin(ta) * r)
                drawCircle(colors.background, 5.dp.toPx() + 2.dp.toPx() * grow, tp)
                drawCircle(tone, 5.dp.toPx() + 2.dp.toPx() * grow, tp, style = Stroke(w * (1f + grow)))
            }
            Text(valueText(shown), style = MaterialTheme.typography.labelMedium, color = colors.text, textAlign = TextAlign.Center)
        }
        Text(label.asLabel(), style = PixelSectionLabel, color = colors.textMuted)
    }
}

/** Какие ручки показать: все, только скорость или только тон и эхо. */
enum class DialSet { ALL, TONE, SPEED }

/** Три регулятора звука трека: скорость, тон, эхо. Запоминаются за треком. */
@Composable
internal fun HairDials(
    dials: DialSet = DialSet.ALL,
    sound: SoundProfile,
    reverbLabel: (Reverb) -> String,
    onSpeed: (Float) -> Unit,
    onPitch: (Float) -> Unit,
    onReverb: (Reverb) -> Unit,
) {
    val speedSteps = 36 // 0.2..2.0 шагом 0.05
    val pitchSteps = 12 // 0.7..1.3 шагом 0.05
    val reverbs = Reverb.entries
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        if (dials != DialSet.TONE) HairDial(
            label = stringResource(R.string.hl_dial_speed),
            valueText = { NumberText.speed(0.2f + it * 1.8f) },
            fraction = ((sound.speed - 0.2f) / 1.8f).coerceIn(0f, 1f),
            steps = speedSteps,
            onCommit = { onSpeed((0.2f + it * 1.8f).let { v -> Math.round(v * 20) / 20f }) },
        )
        if (dials != DialSet.SPEED) HairDial(
            label = stringResource(R.string.hl_dial_pitch),
            valueText = { NumberText.pitch(0.7f + it * 0.6f) },
            fraction = ((sound.pitch - 0.7f) / 0.6f).coerceIn(0f, 1f),
            steps = pitchSteps,
            onCommit = { onPitch((0.7f + it * 0.6f).let { v -> Math.round(v * 20) / 20f }) },
        )
        if (dials != DialSet.SPEED) HairDial(
            label = stringResource(R.string.hl_dial_reverb),
            valueText = { reverbLabel(reverbs[(it * (reverbs.size - 1)).let(Math::round).coerceIn(0, reverbs.lastIndex)]) },
            fraction = reverbs.indexOf(sound.reverb).coerceAtLeast(0).toFloat() / (reverbs.size - 1),
            steps = reverbs.size - 1,
            onCommit = { onReverb(reverbs[(it * (reverbs.size - 1)).let(Math::round).coerceIn(0, reverbs.lastIndex)]) },
        )
    }
}

/** Ссылка на трек в YouTube Music; у своих файлов её нет. */
fun songLink(song: SongItem): String? =
    if (song.id.startsWith("local:")) null else "https://music.youtube.com/watch?v=${song.id}"

/** Действие «скопировать ссылку» или null для своих файлов; закрывает меню сам вызывающий. */
@Composable
fun copyLinkAction(song: SongItem, after: () -> Unit = {}): (() -> Unit)? {
    val link = songLink(song) ?: return null
    val context = androidx.compose.ui.platform.LocalContext.current
    val done = stringResource(R.string.link_copied)
    return {
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("w0y", link))
        android.widget.Toast.makeText(context, done, android.widget.Toast.LENGTH_SHORT).show()
        after()
    }
}

/** Долгое нажатие кладёт [text] в буфер обмена; до Android 13 ещё и говорит об этом сам. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.copyOnLongPress(text: String, onClick: (() -> Unit)? = null): Modifier {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = com.texfi.w0y.ui.components.rememberSelectHaptic()
    val copied = stringResource(R.string.hl_copied, text)
    return combinedClickable(
        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
        indication = null,
        role = if (onClick != null) androidx.compose.ui.semantics.Role.Button else null,
        onClick = { onClick?.invoke() },
        onLongClick = {
            haptic()
            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("w0y", text))
            // С Android 13 система сама показывает, что скопировано.
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
                android.widget.Toast.makeText(context, copied, android.widget.Toast.LENGTH_SHORT).show()
            }
        },
    )
}

/** Плитка панели «Трек»: линейная иконка и подпись под ней. */
private class TrackTile(val label: String, val glyph: HairGlyph?, val active: Boolean, val onClick: () -> Unit, val icon: (@Composable () -> Unit)? = null)

/**
 * Hairline New: всё, что раньше стояло рядом иконок под линейкой, — в одной панели. Открывается
 * кнопкой «⋯» в шапке и удержанием на обложке; в плеере остаются только название, линейка и кнопки.
 */
@Composable
internal fun IslandTrackPanel(
    visible: Boolean,
    song: SongItem,
    pinned: Boolean,
    sharing: Boolean,
    sleepLeftMs: Long?,
    onPin: () -> Unit,
    /** Трек уже лежит хотя бы в одном плейлисте: плитка отмечена. */
    inPlaylist: Boolean = false,
    onAdd: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: (() -> Unit)?,
    onSleep: () -> Unit,
    onSound: () -> Unit,
    onLook: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalW0yColors.current
    val look = hairLook
    val tone = Contrast.ensure(colors.accent, colors.background)
    val progress = com.texfi.w0y.ui.components.LocalDownloadProgress.current[song.id]
    val downloadLabel =
        when (progress?.state) {
            com.texfi.w0y.playback.DownloadState.DONE -> stringResource(R.string.track_downloaded)
            com.texfi.w0y.playback.DownloadState.RUNNING, com.texfi.w0y.playback.DownloadState.WAITING, com.texfi.w0y.playback.DownloadState.PAUSED -> stringResource(R.string.track_downloading)
            else -> stringResource(R.string.track_download)
        }
    val tiles =
        listOfNotNull(
            TrackTile(stringResource(if (pinned) R.string.track_pinned else R.string.track_pin), HairGlyph.PIN, pinned, onPin),
            TrackTile(stringResource(if (inPlaylist) R.string.track_in_playlist else R.string.player_cd_playlist), if (inPlaylist) HairGlyph.CHECK else HairGlyph.PLUS, inPlaylist, onAdd),
            TrackTile(downloadLabel, null, progress?.state == com.texfi.w0y.playback.DownloadState.DONE, onDownload) { DownloadButton(song.id, onDownload = onDownload) },
            TrackTile(stringResource(R.string.player_cd_share), HairGlyph.SHARE, sharing, onShare),
            onCopyLink?.let { TrackTile(stringResource(R.string.track_link), HairGlyph.LINK, false, it) },
            TrackTile(
                sleepLeftMs?.let { "${it / 60_000}:${"%02d".format(it / 1000 % 60)}" } ?: stringResource(R.string.track_sleep),
                HairGlyph.MOON,
                sleepLeftMs != null,
                onSleep,
            ),
            TrackTile(stringResource(R.string.sheet_sound), HairGlyph.SLIDERS, false, onSound),
            TrackTile(stringResource(R.string.sheet_look), HairGlyph.WAVE, false, onLook),
        )
    HairSheetFrame(visible = visible, onDismiss = onDismiss, heightFraction = null) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp).testTag("track-panel")) {
            Text(song.title, style = MaterialTheme.typography.titleMedium, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(16.dp))
            val shape = RoundedCornerShape(look.cardRadius.coerceIn(8.dp, 14.dp))
            tiles.chunked(TRACK_COLUMNS).forEachIndexed { r, row ->
                if (r > 0) Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { tile ->
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(shape)
                                .border(look.line, if (tile.active) tone.copy(alpha = 0.6f) else colors.border, shape)
                                .clickable(onClick = tile.onClick)
                                .padding(top = 6.dp, bottom = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.size(HairTokens.TOUCH), contentAlignment = Alignment.Center) {
                                if (tile.icon != null) {
                                    tile.icon.invoke()
                                } else if (tile.glyph != null) {
                                    HairIcon(tile.glyph, if (tile.active) tone else colors.text, Modifier.size(22.dp))
                                }
                            }
                            Text(tile.label, style = MaterialTheme.typography.bodySmall, color = if (tile.active) tone else colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat(TRACK_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private const val TRACK_COLUMNS = 4


/**
 * Системный выбор, куда играть: с Android 14 это окно самой системы, раньше панель
 * «Вывод звука» из настроек; если нет ни того, ни другого, открываются настройки Bluetooth.
 */
internal fun openOutputSwitcher(context: android.content.Context) {
    if (android.os.Build.VERSION.SDK_INT >= 34) {
        val shown = runCatching { android.media.MediaRouter2.getInstance(context).showSystemOutputSwitcher() }.getOrDefault(false)
        if (shown) return
    }
    val panel =
        android.content.Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
            .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(panel) }.isSuccess) return
    runCatching {
        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private enum class AlmostKey { PREV, NEXT }

/**
 * Кнопки almost: сплошные знаки без кругов. У каждой своя физика на пружинах:
 *
 * - «вперёд» — пара треугольников вылетает вправо с подъёмом, новая падает сверху и
 *   приземляется с отскоком; «назад» — то же зеркально;
 * - Play и пауза — старый знак проваливается вниз с наклоном, новый падает сверху.
 *
 */
@Composable
private fun AlmostTransport(
    playing: Boolean,
    shuffle: Boolean,
    repeatActive: Boolean,
    repeatOne: Boolean,
    onShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
    showShuffle: Boolean,
) {
    val colors = LocalW0yColors.current
    // Перемешать и повтор живут над очередью (AlmostQueueChips): здесь только три кнопки.
    Row(Modifier.fillMaxWidth().height(84.dp).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        AlmostSkipButton(AlmostKey.PREV, stringResource(R.string.hl_cd_prev), onPrevious, colors.text)
        AlmostPlayButton(playing, stringResource(if (playing) R.string.hl_cd_pause else R.string.hl_cd_play), onToggle, colors.text)
        AlmostSkipButton(AlmostKey.NEXT, stringResource(R.string.hl_cd_next), onNext, colors.text)
    }
}

/** Три кнопки без перемешать и повтора, мельче: для страницы текста. */
@Composable
internal fun AlmostKeys(playing: Boolean, onPrevious: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalW0yColors.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        AlmostSkipButton(AlmostKey.PREV, stringResource(R.string.hl_cd_prev), onPrevious, colors.text, scale = 0.75f)
        AlmostPlayButton(playing, stringResource(if (playing) R.string.hl_cd_pause else R.string.hl_cd_play), onToggle, colors.text, box = 60.dp, glyph = 30.dp)
        AlmostSkipButton(AlmostKey.NEXT, stringResource(R.string.hl_cd_next), onNext, colors.text, scale = 0.75f)
    }
}

/**
 * Мини-плеер: Play/пауза и «вперёд» теми же сплошными знаками, что в плеере. Смена
 * play/пауза — переворот знака монетой (пол-оборота), «вперёд» по нажатию делает полный
 * оборот. Пока знак повёрнут, за ним сбоку виден тёмный дубль — толщина.
 */
@Composable
internal fun AlmostMiniKeys(
    playing: Boolean,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    /** 1 — «дальше» на месте; к 0 сжимается и гаснет (панель сложена в капсулу). */
    nextShown: Float = 1f,
) {
    val colors = LocalW0yColors.current
    val still = com.texfi.w0y.ui.theme.hairLook.motion == com.texfi.w0y.ui.theme.MotionLevel.OFF
    val pi = kotlin.math.PI.toFloat()
    val flip = remember { androidx.compose.animation.core.Animatable(if (playing) pi else 0f) }
    androidx.compose.runtime.LaunchedEffect(playing) {
        val target = if (playing) pi else 0f
        if (still) flip.snapTo(target) else flip.animateTo(target, androidx.compose.animation.core.tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    val spin = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Row(verticalAlignment = Alignment.CenterVertically) {
        AlmostKeyButton(stringResource(if (playing) R.string.hl_cd_pause else R.string.hl_cd_play), onToggle, 48.dp) {
            Box(contentAlignment = Alignment.Center) {
                FlipLayer(flip.value, colors.text) { ink -> AlmostPlayGlyph(kotlin.math.cos(flip.value) < 0f, ink, 24.dp) }
            }
        }
        if (nextShown > 0.01f) Box(
            Modifier
                .layout { measurable, constraints ->
                    val p = measurable.measure(constraints)
                    layout((p.width * nextShown).toInt(), p.height) { p.placeRelative(0, 0) }
                }.graphicsLayer {
                    alpha = ((nextShown - 0.3f) / 0.7f).coerceIn(0f, 1f)
                    scaleX = 0.7f + 0.3f * nextShown
                    scaleY = 0.7f + 0.3f * nextShown
                },
        ) {
        AlmostKeyButton(stringResource(R.string.hl_cd_next), {
            onNext()
            if (!still) scope.launch {
                spin.snapTo(0f)
                spin.animateTo(2f * pi, androidx.compose.animation.core.tween(460, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                spin.snapTo(0f)
            }
        }, 48.dp) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.graphicsLayer { scaleX = 0.62f; scaleY = 0.62f }) {
                FlipLayer(spin.value, colors.text) { ink -> AlmostSkipGlyph(AlmostKey.NEXT, ink) }
            }
        }
        }
    }
}

/** Знак, повёрнутый на [angle] вокруг вертикальной оси: сжат по |cos|, сбоку тёмная толщина. */
@Composable
private fun FlipLayer(angle: Float, ink: androidx.compose.ui.graphics.Color, glyph: @Composable (androidx.compose.ui.graphics.Color) -> Unit) {
    val squeeze = kotlin.math.abs(kotlin.math.cos(angle)).coerceAtLeast(0.04f)
    val side = kotlin.math.sin(angle)
    Box(contentAlignment = Alignment.Center) {
        if (kotlin.math.abs(side) > 0.02f) {
            Box(Modifier.graphicsLayer { scaleX = squeeze; translationX = side * 3.dp.toPx() }) { glyph(ink.copy(alpha = 0.4f)) }
        }
        Box(Modifier.graphicsLayer { scaleX = squeeze }) { glyph(ink) }
    }
}

/** Пружина приземления: заметный, но короткий отскок. */
private fun <T> landing() = androidx.compose.animation.core.spring<T>(dampingRatio = 0.42f, stiffness = 520f)

/**
 * Play/пауза. Смена состояния (по нажатию или снаружи, с наушников) роняет старый знак
 * вниз с наклоном, новый падает сверху и садится с отскоком.
 */
@Composable
private fun AlmostPlayButton(playing: Boolean, description: String, onClick: () -> Unit, ink: androidx.compose.ui.graphics.Color, box: Dp = 84.dp, glyph: Dp = 40.dp) {
    val still = com.texfi.w0y.ui.theme.hairLook.motion == com.texfi.w0y.ui.theme.MotionLevel.OFF
    var old by remember { mutableStateOf<Boolean?>(null) }
    var shown by remember { mutableStateOf(playing) }
    val out = remember { androidx.compose.animation.core.Animatable(1f) }
    val drop = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(playing) {
        if (playing == shown) return@LaunchedEffect
        if (still) { shown = playing; return@LaunchedEffect }
        old = shown
        shown = playing
        out.snapTo(0f)
        drop.snapTo(-1f)
        kotlinx.coroutines.coroutineScope {
            launch { out.animateTo(1f, androidx.compose.animation.core.tween(240, easing = androidx.compose.animation.core.FastOutLinearInEasing)) }
            launch { kotlinx.coroutines.delay(50); drop.animateTo(0f, landing()) }
        }
        old = null
    }
    AlmostKeyButton(description, onClick, box) {
        old?.let { was ->
            Box(Modifier.graphicsLayer {
                val t = out.value
                translationY = t * t * size.height * 1.1f
                rotationZ = 14f * t
                alpha = 1f - t
                val k = 1f - 0.2f * t
                scaleX = k; scaleY = k
            }) { AlmostPlayGlyph(was, ink, glyph) }
        }
        Box(Modifier.graphicsLayer {
            val d = drop.value
            translationY = d * size.height * 1.3f
            alpha = (1f + d * 1.6f).coerceIn(0f, 1f)
            // Касание земли: знак на миг приплющивается, пока пружина под нулём.
            val squash = (d * 2.2f).coerceIn(0f, 0.12f)
            scaleX = 1f + squash; scaleY = 1f - squash
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
        }) { AlmostPlayGlyph(shown, ink, glyph) }
    }
}

/**
 * «Вперёд»/«назад»: по нажатию пара треугольников улетает по ходу с подъёмом и
 * поворотом, а новая падает сверху и приземляется. Частые нажатия не копятся —
 * каждое начинает полёт заново.
 */
@Composable
private fun AlmostSkipButton(key: AlmostKey, description: String, onClick: () -> Unit, ink: androidx.compose.ui.graphics.Color, scale: Float = 1f) {
    val still = com.texfi.w0y.ui.theme.hairLook.motion == com.texfi.w0y.ui.theme.MotionLevel.OFF
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val fly = remember { androidx.compose.animation.core.Animatable(1f) }
    val drop = remember { androidx.compose.animation.core.Animatable(0f) }
    val dir = if (key == AlmostKey.NEXT) 1f else -1f
    AlmostKeyButton(description, {
        onClick()
        if (!still) scope.launch {
            fly.snapTo(0f)
            drop.snapTo(-1f)
            launch { fly.animateTo(1f, androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutLinearInEasing)) }
            kotlinx.coroutines.delay(70)
            drop.animateTo(0f, landing())
        }
    }, maxOf(48.dp, 64.dp * scale)) {
        Box(Modifier.graphicsLayer {
            val t = fly.value
            if (t >= 1f) { alpha = 0f; return@graphicsLayer }
            translationX = dir * t * size.width * 1.4f
            scaleX = scale; scaleY = scale
            translationY = -t * t * size.height * 0.9f
            rotationZ = dir * 22f * t
            alpha = 1f - t
        }) { AlmostSkipGlyph(key, ink) }
        Box(Modifier.graphicsLayer {
            val d = drop.value
            // Уменьшение идёт к нижнему краю (там «земля») — поднимаем обратно в середину.
            translationY = d * size.height * 2.2f - (1f - scale) * size.height / 2f
            alpha = (1f + d * 1.6f).coerceIn(0f, 1f)
            val squash = (d * 2.2f).coerceIn(0f, 0.14f)
            scaleX = scale * (1f + squash); scaleY = scale * (1f - squash)
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
        }) { AlmostSkipGlyph(key, ink) }
    }
}

@Composable
private fun AlmostKeyButton(description: String, onClick: () -> Unit, size: Dp, content: @Composable () -> Unit) {
    val colors = LocalW0yColors.current
    val tap = com.texfi.w0y.ui.components.rememberTapHaptic()
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "almostKey")
    Box(
        Modifier
            .size(size)
            .semantics { contentDescription = description }
            .clickable(interactionSource = interaction, indication = null) { tap(); onClick() }
            .drawBehind { if (press > 0f) drawCircle(colors.text.copy(alpha = 0.12f * press), this.size.minDimension / 2f * (0.7f + 0.3f * press)) }
            .graphicsLayer { val k = 1f - 0.12f * press; scaleX = k; scaleY = k },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Play — треугольник со скруглёнными углами, пауза — две закруглённые черты. */
@Composable
private fun AlmostPlayGlyph(playing: Boolean, ink: androidx.compose.ui.graphics.Color, glyph: Dp = 40.dp) {
    Canvas(Modifier.size(glyph)) {
        val w = size.width
        if (playing) {
            val bar = w * 0.22f
            val r = androidx.compose.ui.geometry.CornerRadius(bar * 0.3f)
            drawRoundRect(ink, Offset(w * 0.2f, w * 0.1f), Size(bar, w * 0.8f), r)
            drawRoundRect(ink, Offset(w * 0.58f, w * 0.1f), Size(bar, w * 0.8f), r)
        } else {
            drawPath(roundedTriangle(Offset(w * 0.2f, w * 0.08f), w * 0.84f, w * 0.72f), ink)
        }
    }
}

/** Два треугольника вплотную: «назад» смотрят влево, «вперёд» — вправо. */
@Composable
private fun AlmostSkipGlyph(key: AlmostKey, ink: androidx.compose.ui.graphics.Color) {
    Canvas(Modifier.size(width = 40.dp, height = 26.dp)) {
        val h = size.height
        val tw = size.width / 2f
        val flip = key == AlmostKey.PREV
        scaleFlip(flip) {
            drawPath(roundedTriangle(Offset(0f, 0f), h, tw), ink)
            drawPath(roundedTriangle(Offset(tw, 0f), h, tw), ink)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.scaleFlip(flip: Boolean, block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    if (flip) scale(-1f, 1f, center) { block() } else block()
}

/** Треугольник остриём вправо со слегка скруглёнными вершинами: [h] — высота, [w] — ширина. */
private fun roundedTriangle(at: Offset, h: Float, w: Float): androidx.compose.ui.graphics.Path {
    val r = h * 0.09f
    val a = Offset(at.x, at.y)
    val b = Offset(at.x + w, at.y + h / 2f)
    val c = Offset(at.x, at.y + h)
    fun towards(p: Offset, q: Offset, d: Float): Offset {
        val dx = q.x - p.x
        val dy = q.y - p.y
        val len = kotlin.math.sqrt(dx * dx + dy * dy)
        return Offset(p.x + dx / len * d, p.y + dy / len * d)
    }
    return androidx.compose.ui.graphics.Path().apply {
        moveTo(towards(a, b, r).x, towards(a, b, r).y)
        lineTo(towards(b, a, r).x, towards(b, a, r).y)
        quadraticTo(b.x, b.y, towards(b, c, r).x, towards(b, c, r).y)
        lineTo(towards(c, b, r).x, towards(c, b, r).y)
        quadraticTo(c.x, c.y, towards(c, a, r).x, towards(c, a, r).y)
        lineTo(towards(a, c, r).x, towards(a, c, r).y)
        quadraticTo(a.x, a.y, towards(a, b, r).x, towards(a, b, r).y)
        close()
    }
}

/**
 * Громкость телефона (музыкальный поток): та же линия, что у перемотки, с тихим и громким
 * динамиком по краям. Следит за кнопками громкости, пока плеер открыт.
 */
@Composable
internal fun AlmostVolume(modifier: Modifier = Modifier) {
    val colors = LocalW0yColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val audio = remember { context.getSystemService(android.media.AudioManager::class.java) }
    val max = remember { audio?.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1 }
    var level by remember { mutableStateOf(audio?.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) ?: 0) }
    var drag by remember { mutableStateOf<Float?>(null) }
    androidx.compose.runtime.DisposableEffect(audio) {
        val receiver =
            object : android.content.BroadcastReceiver() {
                override fun onReceive(c: android.content.Context?, i: android.content.Intent?) {
                    level = audio?.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) ?: level
                }
            }
        androidx.core.content.ContextCompat.registerReceiver(context, receiver, android.content.IntentFilter("android.media.VOLUME_CHANGED_ACTION"), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    fun set(f: Float) {
        val v = (f.coerceIn(0f, 1f) * max).let { kotlin.math.round(it).toInt() }
        if (v != level) {
            runCatching { audio?.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, v, 0) }
            level = v
        }
    }
    val shown = drag ?: (level.toFloat() / max)
    val grow by animateFloatAsState(if (drag != null) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "almostVolume")
    val label = stringResource(R.string.player_cd_volume)
    Row(modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        AlmostSpeaker(0, colors.text.copy(alpha = 0.6f))
        Canvas(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 12.dp)
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f, max - 1)
                    setProgress { t -> set(t); true }
                }
                .pointerInput(max) {
                    detectHorizontalDragGestures(
                        onDragStart = { at -> drag = (at.x / size.width).coerceIn(0f, 1f); set(drag!!) },
                        onDragEnd = { drag = null },
                        onDragCancel = { drag = null },
                    ) { change, _ ->
                        change.consume()
                        drag = (change.position.x / size.width).coerceIn(0f, 1f)
                        set(drag!!)
                    }
                }
                .pointerInput(max) { detectTapGestures { at -> set(at.x / size.width) } },
        ) {
            val w = 7.dp.toPx() + 5.dp.toPx() * grow
            val y = size.height / 2f
            val half = w / 2f
            drawLine(colors.text.copy(alpha = 0.2f), Offset(half, y), Offset(size.width - half, y), w, StrokeCap.Round)
            if (shown > 0f) drawLine(colors.text.copy(alpha = 0.75f + 0.25f * grow), Offset(half, y), Offset(half + (size.width - w) * shown, y), w, StrokeCap.Round)
        }
        AlmostSpeaker(2, colors.text.copy(alpha = 0.6f))
    }
}

/** Динамик с [waves] дугами звука. */
@Composable
private fun AlmostSpeaker(waves: Int, ink: androidx.compose.ui.graphics.Color) {
    Canvas(Modifier.size(width = 22.dp, height = 16.dp)) {
        val h = size.height
        val body = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h * 0.34f)
            lineTo(h * 0.28f, h * 0.34f)
            lineTo(h * 0.62f, h * 0.06f)
            lineTo(h * 0.62f, h * 0.94f)
            lineTo(h * 0.28f, h * 0.66f)
            lineTo(0f, h * 0.66f)
            close()
        }
        drawPath(body, ink)
        for (i in 1..waves) {
            val r = h * (0.16f + 0.2f * i)
            drawArc(ink, -50f, 100f, false, Offset(h * 0.62f - r, h / 2f - r), Size(r * 2f, r * 2f), style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/**
 * Строка, которую поют сейчас, над перемоткой. Новая строка поднимается снизу, старая
 * уходит вверх; касание открывает весь текст. Без синхронного текста строки нет.
 */
@Composable
internal fun AlmostLyricLine(line: String?, onClick: () -> Unit) {
    val colors = LocalW0yColors.current
    val slide = hairSpec<androidx.compose.ui.unit.IntOffset>(HairTokens.MID_MS)
    val fadeIn = hairSpec<Float>(HairTokens.MID_MS)
    val fadeOut = hairSpec<Float>(HairTokens.SHORT_MS)
    androidx.compose.animation.AnimatedVisibility(line != null) {
        Row(
            Modifier.fillMaxWidth().height(32.dp).clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.animation.AnimatedContent(
                targetState = line.orEmpty(),
                transitionSpec = {
                    (androidx.compose.animation.slideInVertically(slide) { it / 2 } + androidx.compose.animation.fadeIn(fadeIn))
                        .togetherWith(androidx.compose.animation.slideOutVertically(slide) { -it / 2 } + androidx.compose.animation.fadeOut(fadeOut))
                },
                modifier = Modifier.weight(1f),
                label = "almostLyricLine",
            ) { text ->
                Text(
                    text,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
                    color = colors.text.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HairIconButton(HairGlyph.CHEVRON_RIGHT, stringResource(R.string.player_lyrics), onClick, tint = colors.text.copy(alpha = 0.6f), size = 16.dp, weight = ALMOST_STROKE)
        }
    }
}

/** Толщина знаков в плеере almost: жирнее общей, как сплошные кнопки рядом. */
private val ALMOST_STROKE = 2.2.dp
