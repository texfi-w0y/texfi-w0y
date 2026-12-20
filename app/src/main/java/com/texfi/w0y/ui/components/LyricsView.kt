package com.texfi.w0y.ui.components

import androidx.compose.ui.draw.drawBehind

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.texfi.w0y.data.LrcParser
import com.texfi.w0y.data.LyricLine
import com.texfi.w0y.data.LyricsSize
import com.texfi.w0y.ui.theme.LocalW0yColors
import com.texfi.w0y.ui.theme.isSmooth
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop

/**
 * Текст песни крупно — общий для плеера, полноэкранного текста и режима
 * подставки.
 *
 * Звучащая строка яркая и крупнее, соседние тускнеют тем сильнее, чем
 * дальше; края списка растворяются. Список сам плавно держит звучащую
 * строку в верхней трети, но если человек листает сам — не мешает ему
 * несколько секунд. Перевод — под строкой. Нажатие на строку перематывает
 * к ней. Если у строки есть пословные метки, подсвечивается звучащее слово.
 */
@Composable
fun LyricsView(
    lines: List<LyricLine>,
    translation: List<String>?,
    positionProvider: () -> Long,
    playing: Boolean,
    size: LyricsSize,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    /** Hairline-страница текста: строки крупнее и жирнее. */
    big: Boolean = false,
) {
    val colors = LocalW0yColors.current
    val list = rememberLazyListState()
    val lag = LocalLyricsDelayMs.current
    val shifted = { (positionProvider() - lag).coerceAtLeast(0L) }
    var position by remember { mutableLongStateOf(shifted()) }
    val uiVisible = rememberUiVisible()
    LaunchedEffect(playing, lines, uiVisible) {
        position = shifted()
        while (playing && uiVisible) {
            delay(TICK_MS)
            position = shifted()
        }
    }
    val active = LrcParser.activeIndex(lines, position)
    // Ручная прокрутка ставит автопрокрутку на паузу.
    var userScrollAt by remember { mutableLongStateOf(0L) }
    // Прокрутку делает сам компонент — её не считаем ручной.
    val auto = remember { booleanArrayOf(false) }
    LaunchedEffect(list) {
        snapshotFlow { list.isScrollInProgress }.drop(1).collect { scrolling ->
            if (scrolling && !auto[0]) userScrollAt = System.currentTimeMillis()
        }
    }
    LaunchedEffect(active) {
        if (active < 0) return@LaunchedEffect
        if (System.currentTimeMillis() - userScrollAt < USER_PAUSE_MS) return@LaunchedEffect
        val viewport = list.layoutInfo.viewportSize.height
        auto[0] = true
        list.animateScrollToItem(active, scrollOffset = -(viewport / 3))
        auto[0] = false
    }

    val base = size.sp.sp * (if (big) 1.2f else 1f)
    val hair = com.texfi.w0y.ui.theme.isHair
    val island = com.texfi.w0y.ui.theme.isIsland
    val accentLine = com.texfi.w0y.ui.theme.Contrast.ensure(colors.accent, colors.background)
    LazyColumn(
        state = list,
        modifier =
            modifier
                // Края растворяются: строки уходят в фон, а не обрезаются линейкой.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            FADE to Color.Black,
                            1f - FADE to Color.Black,
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        // Черта акцента у звучащей строки рисуется левее текста — оставляем ей место.
        contentPadding = PaddingValues(start = if (island && !centered) 16.dp else 0.dp, top = 120.dp, bottom = 120.dp),
    ) {
        itemsIndexed(lines, key = { i, line -> "$i-${line.timeMs}" }) { index, line ->
            val distance = if (active < 0) 3 else abs(index - active)
            val isActive = index == active
            val almost = big && island && !centered
            val color by animateColorAsState(
                when {
                    isActive -> colors.text
                    almost -> colors.text.copy(alpha = if (index < active) 0.2f else if (distance == 1) 0.4f else 0.28f)
                    big -> colors.text.copy(alpha = if (distance == 1) 0.42f else 0.26f)
                    distance == 1 -> colors.textMuted
                    else -> colors.textMuted.copy(alpha = 0.45f)
                },
                tween(220),
                label = "lyricColor",
            )
            val style =
                TextStyle(
                    // Hairline New: текст песни тем же гротеском, что весь экран.
                    fontFamily = if (island) com.texfi.w0y.ui.theme.GeologicaFamily else null,
                    letterSpacing = if (big && island && !centered) (-0.8).sp else if (island) (-0.3).sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                    fontSize = if (almost) base * ALMOST_SIZE else if (isActive && !big) base * (if (hair) 1.2f else 1.12f) else base,
                    lineHeight = if (almost) base * ALMOST_SIZE * 1.16f else base * 1.35f,
                    fontWeight = if (big) FontWeight.ExtraBold else if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                )
            // Крупная страница: размер не меняется скачком (перенос строк не прыгает),
            // звучащая строка плавно «подъезжает» масштабом от левого края.
            val scale by androidx.compose.animation.core.animateFloatAsState(
                if (almost) (if (isActive) 1f else ALMOST_REST_SCALE) else if (big && isActive) BIG_ACTIVE_SCALE else 1f,
                // almost: звучащая строка «садится» с лёгким отскоком.
                androidx.compose.animation.core.spring(dampingRatio = if (almost) 0.55f else 0.8f, stiffness = if (almost) 380f else 260f),
                label = "lyricScale",
            )
            // almost: спетая строка уходит вверх и тает, будто её сдувает; следующие ждут чуть ниже.
            val lift by androidx.compose.animation.core.animateFloatAsState(
                when {
                    !almost || isActive -> 0f
                    index < active -> -1f
                    else -> 1f
                },
                androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 220f),
                label = "lyricLift",
            )
            val bar by androidx.compose.animation.core.animateFloatAsState(
                if (isActive) 1f else 0f,
                com.texfi.w0y.ui.components.hairSpec(com.texfi.w0y.ui.theme.HairTokens.MID_MS),
                label = "lyricBar",
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (big) Modifier.hairStagger(index) else Modifier)
                    .then(
                        if (big) {
                            Modifier.padding(end = 28.dp).graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationY = lift * 6.dp.toPx()
                                rotationZ = if (lift < 0f) lift * 0.8f else 0f
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                            }
                        } else {
                            Modifier
                        },
                    )
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSeek(line.timeMs) }
                    // Hairline New: звучащая строка отмечена чертой акцента слева (у выровненных влево).
                    .then(
                        if (island && !centered && !almost) {
                            // Черта растёт от середины строки, когда строка начинает звучать, и так же сходит.
                            Modifier.drawBehind {
                                if (bar > 0f) {
                                    val mid = this.size.height / 2f
                                    val half = (mid - 12.dp.toPx()).coerceAtLeast(0f) * bar
                                    drawLine(accentLine, androidx.compose.ui.geometry.Offset(-12.dp.toPx(), mid - half), androidx.compose.ui.geometry.Offset(-12.dp.toPx(), mid + half), 2.dp.toPx())
                                }
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(vertical = 8.dp),
            ) {
                if (almost && isActive) {
                    KaraokeLine(line, lines.getOrNull(index + 1)?.timeMs, shifted, playing, style, colors.text)
                } else if (isActive && line.words.isNotEmpty()) {
                    Text(
                        buildAnnotatedString {
                            line.words.forEachIndexed { i, word ->
                                val sung = word.timeMs <= position
                                withStyle(SpanStyle(color = if (sung) colors.accentText else colors.text.copy(alpha = 0.55f))) {
                                    append(word.text)
                                }
                                if (i != line.words.lastIndex) append(' ')
                            }
                        },
                        style = style,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(line.text, style = style, color = if (isActive && isSmooth) colors.text else color, modifier = Modifier.fillMaxWidth())
                }
                translation?.getOrNull(index)?.takeIf { it.isNotBlank() && it != line.text }?.let {
                    Text(
                        it,
                        style = style.copy(fontSize = base * 0.68f, lineHeight = base * 0.95f, fontWeight = FontWeight.Normal),
                        color = if (isActive) colors.accentText else color,
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

/**
 * Одна звучащая строка — бегущей строкой, для режима подставки. Тот же
 * расчёт текущей строки, что у [LyricsView].
 */
@Composable
fun LyricsTicker(
    lines: List<LyricLine>,
    positionProvider: () -> Long,
    playing: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle,
    color: Color,
) {
    val lag = LocalLyricsDelayMs.current
    val shifted = { (positionProvider() - lag).coerceAtLeast(0L) }
    var position by remember { mutableLongStateOf(shifted()) }
    val uiVisible = rememberUiVisible()
    LaunchedEffect(playing, lines, uiVisible) {
        position = shifted()
        while (playing && uiVisible) {
            delay(TICK_MS)
            position = shifted()
        }
    }
    val index = LrcParser.activeIndex(lines, position)
    var shown by remember { mutableStateOf("") }
    shown = lines.getOrNull(index)?.text ?: ""
    Text(shown, style = style, color = color, maxLines = 1, modifier = modifier.basicMarquee())
}

/** Задержка текста из настроек, мс: строка подсвечивается позже голоса на это время. */
val LocalLyricsDelayMs = androidx.compose.runtime.compositionLocalOf { 0 }

private const val TICK_MS = 120L
private const val USER_PAUSE_MS = 3_500L
private const val FADE = 0.12f
private const val BIG_ACTIVE_SCALE = 1.1f
private const val ALMOST_SIZE = 1.3f
private const val ALMOST_REST_SCALE = 0.92f

/**
 * Звучащая строка almost: чернила заливают её слева направо по ходу пения, строка за
 * строкой переноса. С пословными метками заливка идёт по словам, без них — равномерно
 * до начала следующей строки (не дольше, чем строку можно спеть). Ход берётся каждый
 * кадр, поэтому заливка течёт, а не прыгает тиками.
 */
@Composable
private fun KaraokeLine(line: LyricLine, nextMs: Long?, position: () -> Long, playing: Boolean, style: TextStyle, ink: Color) {
    var now by remember { mutableLongStateOf(position()) }
    LaunchedEffect(playing, line) {
        now = position()
        while (playing) androidx.compose.runtime.withFrameMillis { now = position() }
    }
    var layout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    val text = line.text
    Text(
        text,
        style = style,
        color = ink,
        onTextLayout = { layout = it },
        modifier =
            Modifier
                .fillMaxWidth()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val l = layout ?: return@drawWithContent
                    val filled = karaokeChars(line, nextMs, now) * text.length
                    // Незалитое гасим: по каждой строке переноса — от залитого края до конца.
                    for (i in 0 until l.lineCount) {
                        val start = l.getLineStart(i)
                        val end = l.getLineEnd(i, visibleEnd = true)
                        val left = l.getLineLeft(i)
                        val right = l.getLineRight(i)
                        val edge = when {
                            filled >= end -> right
                            filled <= start -> left
                            else -> {
                                val c = filled.toInt().coerceIn(start, end - 1)
                                val a = l.getHorizontalPosition(c, true)
                                val b = l.getHorizontalPosition((c + 1).coerceAtMost(end), true)
                                a + (b - a) * (filled - c)
                            }
                        }
                        if (edge >= right) continue
                        val soft = 18.dp.toPx()
                        drawRect(
                            Brush.horizontalGradient(
                                0f to Color.Black,
                                1f to Color.Black.copy(alpha = KARAOKE_DIM),
                                startX = edge - soft,
                                endX = edge,
                            ),
                            topLeft = androidx.compose.ui.geometry.Offset(edge - soft, l.getLineTop(i)),
                            size = androidx.compose.ui.geometry.Size(soft, l.getLineBottom(i) - l.getLineTop(i)),
                            blendMode = BlendMode.DstIn,
                        )
                        drawRect(
                            Color.Black.copy(alpha = KARAOKE_DIM),
                            topLeft = androidx.compose.ui.geometry.Offset(edge, l.getLineTop(i)),
                            size = androidx.compose.ui.geometry.Size(this.size.width - edge, l.getLineBottom(i) - l.getLineTop(i)),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
    )
}

private const val KARAOKE_DIM = 0.4f

/** Доля строки, которая уже спета, от 0 до 1. */
internal fun karaokeChars(line: LyricLine, nextMs: Long?, now: Long): Float {
    val text = line.text
    if (text.isEmpty()) return 1f
    if (line.words.isNotEmpty()) {
        // Слово заливается от своей метки до метки следующего.
        var chars = 0
        line.words.forEachIndexed { i, w ->
            val from = w.timeMs
            val to = line.words.getOrNull(i + 1)?.timeMs ?: (nextMs ?: (from + 600L)).coerceAtMost(from + 1200L)
            val k = ((now - from).toFloat() / (to - from).coerceAtLeast(1L)).coerceIn(0f, 1f)
            val len = w.text.length + if (i != line.words.lastIndex) 1 else 0
            if (k <= 0f) return (chars.toFloat() / text.length).coerceIn(0f, 1f)
            if (k < 1f) return ((chars + w.text.length * k) / text.length).coerceIn(0f, 1f)
            chars += len
        }
        return 1f
    }
    val span = ((nextMs ?: (line.timeMs + 4000L)) - line.timeMs).coerceIn(600L, maxOf(1500L, text.length * 110L))
    return ((now - line.timeMs).toFloat() / span).coerceIn(0f, 1f)
}
