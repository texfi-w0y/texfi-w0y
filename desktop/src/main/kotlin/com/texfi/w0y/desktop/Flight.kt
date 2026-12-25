package com.texfi.w0y.desktop

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import com.texfi.w0y.data.SongItem
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Полёт обложки, как на телефоне: выбранный трек поднимает свою обложку с места, где на неё нажали
 * (очередь, плейлист, главная, поиск), и она летит дугой в плеер. Каждая [Cover] на экране сама
 * отмечает своё место, поэтому спискам ничего знать о полёте не нужно.
 */
object Flight {
    class Spot(val url: String, val radius: Float) { var at: LayoutCoordinates? = null }

    /** Куда садиться: обложка плеера или строки внизу; [fade] показывает, насколько у неё тает низ. */
    class Goal(val at: LayoutCoordinates, val radius: Float, val fade: Float)

    private val spots = LinkedHashSet<Spot>()
    var panel: Goal? = null
    var strip: Goal? = null

    /** Последнее нажатие мыши в координатах окна: из одинаковых обложек летит ближайшая к нему. */
    var press = Offset.Zero

    /** Обложка в воздухе: плеер до посадки держит прежнюю. */
    var flying by mutableStateOf(false)
        private set
    var progress by mutableFloatStateOf(0f)
        private set

    /** Трек, чья обложка прилетела: плееру не нужно показывать ещё и свою смену. */
    var songId: String? = null
        private set
    internal var url by mutableStateOf<String?>(null)
        private set
    internal var token by mutableIntStateOf(0)
        private set
    private var from = Rect.Zero
    private var fromRadius = 0f

    fun add(spot: Spot) { spots += spot }
    fun remove(spot: Spot) { spots -= spot }

    private fun goal(): Goal? = panel?.takeIf { it.at.isAttached } ?: strip?.takeIf { it.at.isAttached }

    private fun LayoutCoordinates.rect(): Rect = positionInRoot().let { Rect(it.x, it.y, it.x + size.width, it.y + size.height) }

    /** Трек выбрали руками: запомнить, откуда лететь, пока список ещё на месте. */
    fun launch(song: SongItem, playing: SongItem?) {
        if (!Motion.full || song.id == playing?.id || goal() == null) return
        val seen = spots.mapNotNull { s -> s.at?.takeIf { it.isAttached && !it.boundsInRoot().isEmpty }?.let { s to it.rect() } }
        val (spot, rect) = seen.filter { it.first.url == song.thumbnailUrl }.minByOrNull { (it.second.center - press).getDistanceSquared() }
            ?: seen.firstOrNull { it.second.contains(press) } ?: return
        from = rect
        fromRadius = spot.radius
        songId = song.id
        url = song.thumbnailUrl ?: spot.url
        progress = 0f
        flying = true
        token++
    }

    internal suspend fun run() {
        val mine = token
        if (mine == 0) return
        try {
            val start = withFrameNanos { it }
            while (progress < 1f) withFrameNanos { progress = ((it - start) / 1_000_000f / MS).coerceIn(0f, 1f) }
            // Настоящая обложка встаёт на место под прилетевшей, и только потом та уходит.
            flying = false
            repeat(4) { withFrameNanos { } }
        } finally {
            if (token == mine) { flying = false; url = null; songId = null }
        }
    }

    /** Вбок сразу и с торможением, по высоте с разгоном: путь выгибается дугой. */
    internal fun rect(): Rect? {
        val to = goal()?.at?.rect() ?: return null
        val lift = 1f + LIFT * sin(PI.toFloat() * progress)
        val t = EASE.transform(progress)
        val w = lerp(from.width, to.width, t) * lift
        val h = lerp(from.height, to.height, t) * lift
        val x = lerp(from.center.x, to.center.x, t)
        val y = lerp(from.center.y, to.center.y, DROP.transform(progress))
        return Rect(x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f)
    }

    internal fun radius(): Float = lerp(fromRadius, goal()?.radius ?: 0f, EASE.transform(progress))
    internal fun fade(): Float = (goal()?.fade ?: 0f) * EASE.transform(progress)

    private const val MS = 380f
    private const val LIFT = 0.08f
    private val EASE = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    private val DROP = CubicBezierEasing(0.55f, 0f, 0.35f, 1f)
}

/** Обложка отмечает своё место на экране. */
@Composable
internal fun Modifier.flightSpot(url: String?, radiusPx: Float): Modifier {
    if (url == null) return this
    val spot = remember(url, radiusPx) { Flight.Spot(url, radiusPx) }
    DisposableEffect(spot) {
        Flight.add(spot)
        onDispose { Flight.remove(spot) }
    }
    return onPlaced { spot.at = it }
}

/** Низ обложки тает: [amount] от 0 до 1. Одинаково у обложки плеера и у той, что к ней летит. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.meltBottom(amount: Float) {
    if (amount <= 0f) return
    drawRect(
        Brush.verticalGradient(0.55f to Color.Black, 0.80f to Color.Black.copy(alpha = 1f - 0.55f * amount), 1f to Color.Black.copy(alpha = 1f - amount)),
        blendMode = BlendMode.DstIn,
    )
}

/** Слой поверх окна, где летит обложка. */
@Composable
internal fun FlightLayer() {
    LaunchedEffect(Flight.token) { Flight.run() }
    val url = Flight.url ?: return
    Box(
        Modifier.fillMaxSize().layout { m, c ->
            val r = Flight.rect()
            val p = m.measure(Constraints.fixed(r?.width?.roundToInt()?.coerceAtLeast(1) ?: 1, r?.height?.roundToInt()?.coerceAtLeast(1) ?: 1))
            layout(c.maxWidth, c.maxHeight) { if (r != null) p.place(r.left.roundToInt(), r.top.roundToInt()) }
        }.graphicsLayer {
            shape = RoundedCornerShape(Flight.radius().coerceIn(0f, size.minDimension / 2f))
            clip = true
            compositingStrategy = CompositingStrategy.Offscreen
        }.drawWithContent { drawContent(); meltBottom(Flight.fade()) },
    ) {
        // Мелкая картинка из списка уже в памяти и видна сразу; крупная ложится сверху, когда готова.
        listOf(120, 900).forEach { px ->
            sizedThumb(url, px)?.let { AsyncImage(smoothImage(it), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium) }
        }
    }
}
