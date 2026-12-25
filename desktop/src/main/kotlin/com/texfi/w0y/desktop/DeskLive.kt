package com.texfi.w0y.desktop

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.texfi.w0y.ui.icons.HairGlyph
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.texfi.w0y.desktop.i18n.S
import kotlin.math.abs
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Вторая половина движения с телефона: вкладки, сердечко, загрузка, текст песни, входы списков.
 * Длительности и пружины те же: 120, 220 и 360 мс, кривая EaseOut.
 */

/** Когда появился список вокруг: строки выходят лесенкой только вместе с ним, а при прокрутке стоят на месте. */
internal val LocalBorn = compositionLocalOf { 0L }

/** Лесенка: строка приезжает снизу и проявляется, шаг 20 мс, не больше шести шагов. */
fun Modifier.rise(index: Int): Modifier =
    composed {
        val born = LocalBorn.current
        val play = remember { Motion.full && index < 14 && System.currentTimeMillis() - born < 350 }
        val k = remember { Animatable(if (play) 0f else 1f) }
        LaunchedEffect(Unit) {
            if (!play) return@LaunchedEffect
            delay(minOf(index, 5) * 20L)
            k.animateTo(1f, tween(220, easing = EaseOut))
        }
        graphicsLayer { alpha = k.value; translationY = (1f - k.value) * 10.dp.toPx() }
    }

// ---- листание волной

internal class Wave(val away: State<Float>, val dir: Int)

internal val LocalWave = compositionLocalOf<Wave?> { null }

/** Пока страница сменяется, её плитки расходятся по колонкам и рядам и чуть меньше, а на месте собираются в сетку. */
@Composable
internal fun Modifier.wave(col: Int, cols: Int, row: Int = 0): Modifier {
    val w = LocalWave.current ?: return this
    return graphicsLayer {
        val a = abs(w.away.value)
        if (a == 0f) return@graphicsLayer
        translationX = w.away.value * w.dir * 46.dp.toPx() + a * (col - (cols - 1) / 2f) * 22.dp.toPx()
        translationY = a * row * 10.dp.toPx()
        scaleX = 1f - 0.1f * a; scaleY = scaleX
        alpha = 1f - a
    }
}

@Composable
internal fun <T> WavePager(page: Int, items: List<T>, per: Int, content: @Composable (List<T>) -> Unit) {
    val dir = remember { intArrayOf(1) }
    val old = remember { intArrayOf(page) }
    if (old[0] != page) { dir[0] = if (page > old[0]) 1 else -1; old[0] = page }
    AnimatedContent(
        page,
        transitionSpec = { EnterTransition.None togetherWith ExitTransition.None using SizeTransform(clip = false) },
        label = "wave",
    ) { p ->
        val away = transition.animateFloat({ if (Motion.off) tween(0) else tween(Motion.ms(260), easing = EaseOut) }, label = "away") {
            when (it) { EnterExitState.PreEnter -> 1f; EnterExitState.Visible -> 0f; EnterExitState.PostExit -> -1f }
        }
        androidx.compose.runtime.CompositionLocalProvider(LocalWave provides Wave(away, dir[0])) { content(items.drop(p * per).take(per)) }
    }
}

// ---- вкладки

/**
 * Вкладки словами. Черта под ними перетекает: передний край спешит, задний догоняет, на ходу она
 * вытягивается и у новой вкладки снова собирается.
 */
@Composable
internal fun FlowTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val spots = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val head = remember { Animatable(selected.toFloat()) }
    val tail = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(selected) {
        coroutineScope {
            launch { if (Motion.full) head.animateTo(selected.toFloat(), spring(0.7f, 600f)) else head.snapTo(selected.toFloat()) }
            launch { if (Motion.full) tail.animateTo(selected.toFloat(), spring(0.9f, 220f)) else tail.snapTo(selected.toFloat()) }
        }
    }
    Row(
        Modifier.drawBehind {
            fun at(p: Float, side: Int): Float? {
                val i = p.toInt().coerceIn(0, labels.lastIndex); val j = (i + 1).coerceAtMost(labels.lastIndex)
                val a = spots[i] ?: return null; val b = spots[j] ?: return null
                val k = (p - i).coerceIn(-0.2f, 1.2f)
                return if (side == 0) a.first + (b.first - a.first) * k else a.second + (b.second - a.second) * k
            }
            val l = at(minOf(head.value, tail.value), 0) ?: return@drawBehind
            val r = at(maxOf(head.value, tail.value), 1) ?: return@drawBehind
            val y = size.height - 1.dp.toPx()
            drawLine(C.Text, Offset(l, y), Offset(r, y), 2.dp.toPx(), StrokeCap.Round)
        },
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val source = remember { MutableInteractionSource() }
            val hovered by source.collectIsHoveredAsState()
            val ink by animateColorAsState(if (i == selected) C.Text else C.Text.copy(alpha = if (hovered) 0.8f else 0.5f), tween(Motion.ms(220), easing = EaseOut))
            Txt(
                label, size = 16, weight = FontWeight.Bold, color = ink,
                modifier = Modifier.onPlaced { spots[i] = it.positionInParent().x to it.positionInParent().x + it.size.width }
                    .hoverable(source).clickable(interactionSource = source, indication = null) { onSelect(i) }.padding(top = 6.dp, bottom = 8.dp),
            )
        }
    }
}

/** Содержимое вкладок: новое въезжает с той стороны, куда переключили, старое уходит в другую. */
@Composable
internal fun <T : Comparable<T>> TabBody(tab: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    AnimatedContent(
        tab, modifier,
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            if (!Motion.full) EnterTransition.None togetherWith ExitTransition.None
            else (slideInHorizontally(tween(360, easing = EaseOut)) { it * dir / 4 } + fadeIn(tween(360, easing = EaseOut)))
                .togetherWith(slideOutHorizontally(tween(220, easing = EaseOut)) { -it * dir / 4 } + fadeOut(tween(120)))
        },
        label = "tab",
    ) { content(it) }
}

// ---- сердечко и загрузка

private val pieces = HashMap<HairGlyph, List<Path>>()

private fun paths(glyph: Glyph) = paths(glyph.line)

private fun paths(line: HairGlyph) = pieces.getOrPut(line) { line.d.map { androidx.compose.ui.graphics.vector.PathParser().parsePathString(it).toPath() } }

/** Лайк: заливка вырастает из середины контура, сердечко на миг подпрыгивает. */
@Composable
internal fun LikeButton(liked: Boolean, onClick: () -> Unit, idle: Color, size: Dp = 20.dp, box: Dp = 36.dp) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val fill by animateFloatAsState(if (liked) 1f else 0f, tween(Motion.ms(220), easing = EaseOut))
    val ink by animateColorAsState(if (liked) C.Danger else if (hovered) C.Text else idle, tween(Motion.ms(120)))
    val pop = remember { Animatable(1f) }
    val was = remember { booleanArrayOf(liked) }
    LaunchedEffect(liked) {
        if (was[0] == liked) return@LaunchedEffect
        was[0] = liked
        if (Motion.full) { pop.snapTo(if (liked) 0.7f else 0.86f); pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f)) }
    }
    Box(Modifier.size(box).pressScale(source).hoverable(source).clickable(interactionSource = source, indication = null, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size).graphicsLayer { scaleX = pop.value; scaleY = pop.value }.drawBehind {
            val k = this.size.minDimension / 24f
            scale(k, k, Offset.Zero) {
                paths(Glyph.Heart).forEach { p ->
                    if (fill > 0f) scale(fill, fill, Offset(12f, 12.5f)) { drawPath(p, ink) }
                    drawPath(p, ink, style = Stroke(1.6.dp.toPx() / k, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        })
    }
}

/** Ход загрузки кольцом: догоняет проценты плавно, а не скачками. */
@Composable
internal fun RingProgress(fraction: Float) {
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(Motion.ms(360), easing = EaseOut))
    Box(Modifier.size(17.dp).drawBehind {
        val w = 1.4.dp.toPx(); val r = Size(size.width - w * 2, size.height - w * 2)
        drawArc(C.Text.copy(alpha = 0.18f), 0f, 360f, false, Offset(w, w), r, style = Stroke(w))
        drawArc(C.Text, -90f, 360f * shown, false, Offset(w, w), r, style = Stroke(w * 1.5f, cap = StrokeCap.Round))
    })
}

/** Галочка: сразу после загрузки рисуется линией, в остальных случаях просто стоит. */
@Composable
internal fun DrawnCheck(justDone: Boolean) {
    val k = remember { Animatable(if (justDone && Motion.full) 0f else 1f) }
    LaunchedEffect(Unit) { if (k.value < 1f) k.animateTo(1f, tween(220, easing = EaseOut)) }
    Box(Modifier.size(15.dp).drawBehind {
        val z = size.minDimension / 24f
        scale(z, z, Offset.Zero) {
            paths(Glyph.Check).forEach { p ->
                val m = PathMeasure().also { it.setPath(p, false) }
                val part = Path().also { m.getSegment(0f, m.length * k.value, it, true) }
                drawPath(part, C.Muted, style = Stroke(1.6.dp.toPx() / z, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    })
}

/** Переключатель almost: точка. Закрашена, когда включено, пустое кольцо, когда нет; на щелчок подрастает и садится. */
@Composable
internal fun DotToggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val fill by animateFloatAsState(if (checked) 1f else 0f, tween(Motion.ms(120)))
    val pop = remember { Animatable(1f) }
    val was = remember { booleanArrayOf(checked) }
    LaunchedEffect(checked) {
        if (was[0] == checked) return@LaunchedEffect
        was[0] = checked
        if (Motion.full) { pop.snapTo(1.45f); pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 700f)) }
    }
    Box(
        Modifier.size(34.dp).hoverable(source).clickable(interactionSource = source, indication = null, role = androidx.compose.ui.semantics.Role.Switch) { onChange(!checked) },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(16.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }.drawBehind {
            val r = size.minDimension / 2f
            drawCircle(C.Text.copy(alpha = maxOf(if (hovered) 0.85f else 0.55f, fill)), r - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
            drawCircle(C.Text, r * fill)
        })
    }
}

// ---- переключатели над очередью

/** Перемешать, повтор (весь список, один трек) и «без конца»: список кончится, дальше пойдут похожие. */
@Composable
internal fun QueueChips(app: AppState) {
    val p = app.player
    val one = app.st.repeat == RepeatMode.ONE
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp, end = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QueueChip(HairGlyph.SHUFFLE, S("player_cd_shuffle"), p.shuffled, Modifier.weight(1f), p::toggleShuffle)
        QueueChip(if (one) HairGlyph.REPEAT_ONE else HairGlyph.REPEAT, S(if (one) "queue_chip_repeat_one" else "player_cd_repeat"), app.st.repeat != RepeatMode.OFF, Modifier.weight(1f), p::cycleRepeat)
        QueueChip(HairGlyph.INFINITY, S("queue_chip_endless"), p.endless, Modifier.weight(1f)) { p.changeEndless(!p.endless) }
    }
}

/** Включённый заливается кругом от знака, а сам знак подпрыгивает и садится. */
@Composable
private fun QueueChip(glyph: HairGlyph, label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val fill by animateFloatAsState(if (on) 1f else 0f, if (Motion.full) spring(0.9f, 520f) else tween(0))
    val hop = remember { Animatable(0f) }
    val was = remember { booleanArrayOf(on) }
    LaunchedEffect(on) {
        if (was[0] == on) return@LaunchedEffect
        was[0] = on
        if (on && Motion.full) { hop.snapTo(-1f); hop.animateTo(0f, spring(0.4f, 600f)) }
    }
    val ink = androidx.compose.ui.graphics.lerp(C.Text, C.Background, fill.coerceIn(0f, 1f))
    Column(
        modifier.height(60.dp).pressScale(source, 0.96f).clip(RoundedCornerShape(16.dp)).background(C.Text.copy(alpha = if (hovered) 0.15f else 0.1f))
            .drawBehind { if (fill > 0f) drawCircle(C.Text, kotlin.math.hypot(size.width, size.height) * fill, Offset(size.width / 2, 22.dp.toPx())) }
            .hoverable(source).clickable(interactionSource = source, indication = null, role = androidx.compose.ui.semantics.Role.Switch, onClick = onClick).padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(20.dp).graphicsLayer { translationY = hop.value * 9.dp.toPx(); rotationZ = hop.value * 12f }.drawBehind {
            val k = size.minDimension / 24f
            scale(k, k, Offset.Zero) { paths(glyph).forEach { drawPath(it, ink, style = Stroke(1.8.dp.toPx() / k, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
        })
        Txt(label, size = 12, weight = FontWeight.Bold, color = ink, modifier = Modifier.padding(top = 4.dp))
    }
}

// ---- текст песни

/** Место в треке, мс, каждый кадр: mpv сообщает его рывками, между ними считаем сами. */
@Composable
private fun smoothPosition(app: AppState): State<Long> {
    val p = app.player
    val now = remember { mutableLongStateOf((p.position * 1000).toLong()) }
    LaunchedEffect(p.playing, p.current?.id) {
        var base = p.position; var at = withFrameNanos { it }
        now.longValue = (base * 1000).toLong()
        while (p.playing) withFrameNanos { t ->
            if (p.position != base) { base = p.position; at = t }
            val ran = ((t - at) / 1e9 * p.soundNow.speed).coerceAtMost(1.2)
            now.longValue = ((base + ran) * 1000).toLong()
        }
        now.longValue = (p.position * 1000).toLong()
    }
    return now
}

private const val DIM = 0.4f

/**
 * Строка текста, как на телефоне: звучащая заливается слева направо по ходу пения и садится с лёгким
 * отскоком, спетые уходят вверх и бледнеют, следующие ждут чуть ниже.
 */
@Composable
internal fun SungLine(app: AppState, line: LyricLine, next: Long?, place: Int, translation: String?, sizeSp: Int, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val on = place == 0
    val alpha by animateFloatAsState(if (on || hovered) 1f else if (place == 1) DIM else if (place < 0) 0.2f else 0.28f, tween(Motion.ms(220)))
    val size by animateFloatAsState(if (on) 1f else 0.92f, if (Motion.full) spring(0.55f, 380f) else tween(0))
    val lift by animateFloatAsState(if (on) 0f else if (place < 0) -1f else 1f, if (Motion.full) spring(0.7f, 220f) else tween(0))
    var laid by remember { mutableStateOf<TextLayoutResult?>(null) }
    val now = if (on) smoothPosition(app) else null
    Column(
        Modifier.fillMaxWidth().hoverable(source).clickable(interactionSource = source, indication = null, onClick = onClick)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = size; scaleY = size
                translationY = lift * 6.dp.toPx()
                rotationZ = if (lift < 0f) lift * 0.8f else 0f
                transformOrigin = TransformOrigin(0f, 0.5f)
            }.padding(vertical = 9.dp),
    ) {
        BasicText(
            line.text,
            style = TextStyle(color = C.Text, fontSize = sizeSp.sp, fontFamily = Geologica, fontWeight = FontWeight.ExtraBold, lineHeight = (sizeSp * 1.18f).sp, letterSpacing = (-0.4).sp),
            onTextLayout = { laid = it },
            modifier = if (now == null) Modifier else Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                drawContent()
                val l = laid ?: return@drawWithContent
                val from = line.timeMs + app.st.lyricsDelayMs
                val span = ((next?.plus(app.st.lyricsDelayMs) ?: (from + 4000L)) - from).coerceIn(600L, maxOf(1500L, line.text.length * 110L))
                val filled = ((now.value - from).toFloat() / span).coerceIn(0f, 1f) * line.text.length
                for (i in 0 until l.lineCount) {
                    val start = l.getLineStart(i); val end = l.getLineEnd(i, visibleEnd = true)
                    val left = l.getLineLeft(i); val right = l.getLineRight(i)
                    val edge = when {
                        filled >= end -> right
                        filled <= start -> left
                        else -> {
                            val c = filled.toInt().coerceIn(start, end - 1)
                            val a = l.getHorizontalPosition(c, true); val b = l.getHorizontalPosition((c + 1).coerceAtMost(end), true)
                            a + (b - a) * (filled - c)
                        }
                    }
                    if (edge >= right) continue
                    val soft = 18.dp.toPx(); val top = l.getLineTop(i); val h = l.getLineBottom(i) - top
                    drawRect(Brush.horizontalGradient(0f to Color.Black, 1f to Color.Black.copy(alpha = DIM), startX = edge - soft, endX = edge), Offset(edge - soft, top), Size(soft, h), blendMode = BlendMode.DstIn)
                    drawRect(Color.Black.copy(alpha = DIM), Offset(edge, top), Size(this.size.width - edge, h), blendMode = BlendMode.DstIn)
                }
            },
        )
        if (translation != null) Txt(translation, color = C.Text.copy(alpha = 0.7f), size = (sizeSp * 0.5f).toInt().coerceIn(13, 20), maxLines = 3, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Что поют сейчас, одной строкой над перемоткой. Новая поднимается снизу, старая уходит вверх; клик открывает весь текст. */
@Composable
internal fun LyricNow(app: AppState) {
    val song = app.player.current ?: return
    val text by produceState<Lyrics?>(null, song.id) { value = null; value = app.lyrics.lyrics(song) }
    val line by remember(song.id) {
        // Проигрыш без слов держит последнюю строку, а до первой места под неё нет вовсе.
        derivedStateOf { text?.synced?.lastOrNull { it.text.isNotBlank() && it.timeMs + app.st.lyricsDelayMs <= (app.player.position * 1000).toLong() }?.text }
    }
    val shown = Now.tab != NowTab.LYRICS && line != null
    AnimatedVisibility(shown, enter = fadeIn(tween(Motion.ms(220))) + androidx.compose.animation.expandVertically(tween(Motion.ms(220), easing = EaseOut)), exit = fadeOut(tween(Motion.ms(120))) + androidx.compose.animation.shrinkVertically(tween(Motion.ms(220), easing = EaseOut))) {
        AnimatedContent(
            line.orEmpty(),
            Modifier.fillMaxWidth().height(28.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { Now.tab = NowTab.LYRICS },
            contentAlignment = Alignment.CenterStart,
            transitionSpec = {
                if (!Motion.full) EnterTransition.None togetherWith ExitTransition.None
                else (slideInVertically(tween(220, easing = EaseOut)) { it / 2 } + fadeIn(tween(220))) togetherWith (slideOutVertically(tween(220, easing = EaseOut)) { -it / 2 } + fadeOut(tween(120)))
            },
            label = "line",
        ) { Txt(it, size = 15, weight = FontWeight.SemiBold, color = C.Text.copy(alpha = 0.9f)) }
    }
}
