package com.texfi.w0y.ui.icons

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.texfi.w0y.R
import com.texfi.w0y.data.AppIcon
import kotlin.math.PI
import kotlin.math.sin

private val PAPER = Color(0xFFF0EEE6)
private val INK = Color(0xFF141413)
private val SKETCH_INK = Color(0xFFF6F4EE)

/**
 * Значок приложения, нарисованный в самом приложении, с анимацией входа: [progress] от 0 до 1.
 * Геометрия та же, что у значка на рабочем столе (AlmostIconGeometry, поле 108×108); видна
 * середина 72×72, как под маской лаунчера. У каждого значка свой вход:
 *
 * - «Набросок» — мелок проявляется, W выводится рукой, котик дорисовывается чёрточками;
 * - «Бумага» — лист разворачивается сверху, по нему чернилами пишется W;
 * - «Знак» — буквы поднимаются по очереди, «y» в конце бледнеет;
 * - «Остров» — мини-плеер выезжает снизу с пружиной, строки дописываются, кнопка выскакивает;
 * - «Дыхание» — кружок раскрывается, три точки встают и делают один вдох;
 * - «Точки» — W собирается точка за точкой.
 */
@Composable
internal fun AlmostAppIcon(icon: AppIcon, progress: Float, modifier: Modifier = Modifier) {
    val paths = remember { IconPaths() }
    Box(modifier.clip(RoundedCornerShape(percent = 28))) {
        if (icon == AppIcon.W) {
            Image(
                painterResource(R.drawable.ic_icon_sketch_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = span(progress, 0f, 0.25f) },
            )
        } else if (icon != AppIcon.LEAF) {
            Box(Modifier.fillMaxSize().background(INK))
        }
        Canvas(Modifier.fillMaxSize()) {
            val k = size.minDimension / 72f
            withTransform({
                scale(k, k, Offset.Zero)
                translate(-18f, -18f)
            }) {
                when (icon) {
                    AppIcon.W -> sketch(paths, progress, SKETCH_INK, 0.08f)
                    AppIcon.LEAF -> {
                        // Лист разворачивается сверху вниз, потом по нему пишется W.
                        val unroll = ease(span(progress, 0f, 0.35f))
                        drawRect(PAPER, Offset(0f, 0f), Size(108f, 108f * unroll))
                        sketch(paths, progress, INK, 0.3f)
                    }
                    AppIcon.W_RING -> mark(paths, progress)
                    AppIcon.BARS -> island(paths, progress)
                    AppIcon.RINGS -> breath(progress)
                    AppIcon.LEAF_LINE -> dots(progress)
                }
            }
        }
    }
}

private class IconPaths {
    val w = parse(AlmostIconGeometry.W_PATH)
    val cat = AlmostIconGeometry.CAT.map(::parse)
    val word = AlmostIconGeometry.WORD.map(::parse)
    val title = parse("M49 51 H66")
    val artist = parse("M49 57.5 H61")
    val play = parse("M71.9 50.8 L77.6 54 L71.9 57.2 Z")

    private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()
}

private fun span(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)

private fun ease(x: Float) = FastOutSlowInEasing.transform(x.coerceIn(0f, 1f))

/** Выход с небольшим перелётом — для того, что выскакивает. */
private fun back(x: Float): Float {
    val c1 = 1.70158f
    val y = x.coerceIn(0f, 1f) - 1f
    return 1f + (c1 + 1f) * y * y * y + c1 * y * y
}

private fun trimmed(path: Path, fraction: Float): Path {
    val m = PathMeasure().apply { setPath(path, false) }
    return Path().also { m.getSegment(0f, m.length * fraction.coerceIn(0f, 1f), it, true) }
}

private fun round(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** W рукой и котик чёрточками; [from] — когда начинает писаться W. */
private fun DrawScope.sketch(p: IconPaths, t: Float, ink: Color, from: Float) {
    val wEnd = from + 0.5f
    drawPath(trimmed(p.w, ease(span(t, from, wEnd))), ink, style = round(4.8f))
    val catFrom = wEnd - 0.05f
    val step = (1f - catFrom) / p.cat.size
    p.cat.forEachIndexed { i, path ->
        val a = span(t, catFrom + i * step * 0.7f, catFrom + (i + 1) * step)
        if (a > 0f) drawPath(trimmed(path, a), ink, style = round(1.15f))
    }
}

/** «w0y»: буквы поднимаются по очереди, «y» в конце уходит в бледность — как знак almost. */
private fun DrawScope.mark(p: IconPaths, t: Float) {
    p.word.forEachIndexed { i, path ->
        val q = span(t, i * 0.15f, 0.45f + i * 0.15f)
        if (q <= 0f) return@forEachIndexed
        val alpha = if (i == 2) 1f - 0.6f * ease(span(t, 0.75f, 1f)) else 1f
        translate(0f, (1f - back(q)) * 14f) { drawPath(path, PAPER.copy(alpha = alpha * q)) }
    }
}

/** Мини-плеер: подложка выезжает снизу, обложка проявляется, строки дописываются, кнопка выскакивает. */
private fun DrawScope.island(p: IconPaths, t: Float) {
    val rise = back(span(t, 0f, 0.55f))
    val shown = span(t, 0f, 0.2f)
    translate(0f, (1f - rise) * 40f) {
        drawRoundRect(PAPER.copy(alpha = 0.16f * shown), Offset(24f, 42f), Size(60f, 24f), CornerRadius(12f))
        drawRoundRect(PAPER.copy(alpha = 0.6f * span(t, 0.35f, 0.7f)), Offset(28f, 46f), Size(16f, 16f), CornerRadius(4f))
        val title = span(t, 0.45f, 0.8f)
        if (title > 0f) drawPath(trimmed(p.title, ease(title)), PAPER, style = round(2.8f))
        val artist = span(t, 0.55f, 0.9f)
        if (artist > 0f) drawPath(trimmed(p.artist, ease(artist)), PAPER.copy(alpha = 0.5f), style = round(2.4f))
        val pop = back(span(t, 0.6f, 1f))
        if (pop > 0f) {
            scale(pop, pop, Offset(74f, 54f)) {
                drawCircle(PAPER, 7f, Offset(74f, 54f))
                drawPath(p.play, INK)
            }
        }
    }
}

/** Бумажный кружок раскрывается, точки встают по очереди и делают один вдох. */
private fun DrawScope.breath(t: Float) {
    val open = back(span(t, 0f, 0.45f))
    drawCircle(PAPER, 22f * open, Offset(54f, 54f))
    val base = listOf(45f to 55f, 54f to 51.5f, 63f to 55f)
    base.forEachIndexed { i, (x, y) ->
        val show = back(span(t, 0.35f + i * 0.1f, 0.6f + i * 0.1f))
        if (show <= 0f) return@forEachIndexed
        val lift = 3.5f * sin(PI.toFloat() * span(t, 0.6f + i * 0.08f, 1f))
        drawCircle(INK, 3.4f * show, Offset(x, y - lift))
    }
}

/** W из точек: каждая выскакивает по ходу линии. */
private fun DrawScope.dots(t: Float) {
    val all = AlmostIconGeometry.W_DOTS
    all.forEachIndexed { i, (x, y) ->
        val from = i.toFloat() / all.size * 0.75f
        val r = back(span(t, from, from + 0.25f))
        if (r > 0f) drawCircle(PAPER, 2.7f * r, Offset(x, y))
    }
}
