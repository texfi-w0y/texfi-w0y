package com.texfi.w0y.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.texfi.w0y.ui.theme.LocalW0yColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.texfi.w0y.data.VisualizerStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Физика визуализаторов almost. Спектр не рисуется напрямую: он толкает пружины и
 * мячики, а рисуется уже их движение. Поэтому столбцы подпрыгивают с перелётом и
 * оседают, мячики падают и садятся, струна несёт волну. Шаг считается там же, где
 * спектр (фон), рисование только читает массивы.
 */
internal class AlmostViz(bands: Int) {
    val bar = FloatArray(bands)
    private val barV = FloatArray(bands)
    val ballY = FloatArray(BALLS)
    val ballV = FloatArray(BALLS)
    val str = FloatArray(STRING_POINTS)
    private val strV = FloatArray(STRING_POINTS)
    var bass = 0f
        private set
    private var bassV = 0f
    var turn = 0f
        private set
    private var time = 0f

    /** Пульс: энергия баса, записанная через равные промежутки; каждая запись — расходящаяся волна. */
    val pulse = FloatArray(PULSE_ROWS)
    var pulseHead = 0
        private set

    /** Доля пути до следующей записи: волны движутся плавно, а не шагами. */
    var pulsePhase = 0f
        private set
    private var pulseClock = 0f

    fun step(levels: FloatArray, dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.004f, 0.05f)
        time += dt
        val n = min(levels.size, bar.size)
        // Столбцы: пружина с недодемпфированием — перелёт и отскок.
        for (i in 0 until n) {
            val a = BAR_K * (levels[i] - bar[i]) - BAR_D * barV[i]
            barV[i] += a * dt
            bar[i] = (bar[i] + barV[i] * dt).coerceIn(-0.15f, 1.3f)
        }
        var low = 0f
        for (i in 0 until 4) low += levels.getOrElse(i) { 0f }
        low /= 4f
        // Пульс: раз в PULSE_DT — новая волна с энергией баса в этот миг (без пружины: удар — сразу).
        pulseClock += dt
        while (pulseClock >= PULSE_DT) {
            pulseClock -= PULSE_DT
            pulseHead = (pulseHead + 1) % PULSE_ROWS
            pulse[pulseHead] = low
        }
        pulsePhase = pulseClock / PULSE_DT
        bassV += (BASS_K * (low - bass) - BASS_D * bassV) * dt
        bass = (bass + bassV * dt).coerceIn(-0.2f, 1.4f)
        turn += dt * (0.12f + 0.6f * bass.coerceAtLeast(0f))
        // Мячики: стоят на полу, пока звук не подбросит; в воздухе падают с ускорением.
        val group = n.toFloat() / BALLS
        for (b in 0 until BALLS) {
            var lv = 0f
            val from = (b * group).toInt()
            val to = ((b + 1) * group).toInt().coerceAtMost(n).coerceAtLeast(from + 1)
            for (i in from until to) lv = maxOf(lv, levels[i])
            val grounded = ballY[b] <= 0.001f && ballV[b] <= 0f
            if (grounded && lv > 0.12f) ballV[b] = sqrt(2f * GRAVITY * lv * 0.85f)
            ballV[b] -= GRAVITY * dt
            ballY[b] += ballV[b] * dt
            if (ballY[b] < 0f) {
                ballY[b] = 0f
                ballV[b] = if (-ballV[b] > 0.7f) -ballV[b] * 0.32f else 0f
            }
        }
        // Струна: точки тянутся к бегущей волне от спектра и тянут соседей.
        val last = STRING_POINTS - 1
        for (i in 1 until last) {
            val u = i.toFloat() / last
            val band = ((if (u < 0.5f) u * 2f else (1f - u) * 2f) * (n - 1)).toInt().coerceIn(0, n - 1)
            val target = levels[band] * sin(i * 0.55f - time * 5f) * sin(PI.toFloat() * u)
            val pull = STR_K * (target - str[i]) + STR_C * (str[i - 1] + str[i + 1] - 2f * str[i]) - STR_D * strV[i]
            strV[i] += pull * dt
        }
        for (i in 1 until last) str[i] = (str[i] + strV[i] * dt).coerceIn(-1.4f, 1.4f)
    }

    /** Пауза: всё оседает само, без звука. */
    fun settle(dt: Float) = step(FloatArray(bar.size), dt)

    companion object {
        const val BALLS = 12
        const val PULSE_ROWS = 26
        private const val PULSE_DT = 0.05f
        const val STRING_POINTS = 40
        private const val BAR_K = 260f
        private const val BAR_D = 15f
        private const val BASS_K = 180f
        private const val BASS_D = 12f
        private const val GRAVITY = 9f
        private const val STR_K = 140f
        private const val STR_C = 520f
        private const val STR_D = 9f
    }
}

internal fun DrawScope.almostViz(style: VisualizerStyle, v: AlmostViz, ink: Color) {
    when (style) {
        VisualizerStyle.PILLARS -> almostPillars(v, ink)
        VisualizerStyle.BOUNCE -> almostBounce(v, ink)
        VisualizerStyle.STRING -> almostString(v, ink)
        else -> almostPulse(v, ink)
    }
}


/** Столбцы: толстые капсулы от середины вверх и вниз, по паре полос на каждую. */
private fun DrawScope.almostPillars(v: AlmostViz, ink: Color) {
    val cols = v.bar.size / 2
    val step = size.width * 0.86f / cols
    val w = step * 0.6f
    val left = (size.width - step * cols) / 2f + (step - w) / 2f
    val mid = size.height / 2f
    for (c in 0 until cols) {
        val lv = (v.bar[c * 2] + v.bar[c * 2 + 1]) / 2f
        val h = (w + lv.coerceAtLeast(0f) * size.height * 0.72f).coerceAtMost(size.height * 0.92f)
        drawRoundRect(ink, Offset(left + c * step, mid - h / 2f), Size(w, h), CornerRadius(w / 2f))
    }
}

/** Точки: мячики подпрыгивают от звука и падают; у пола тень сжимается, сам мячик приплющивается. */
private fun DrawScope.almostBounce(v: AlmostViz, ink: Color) {
    val n = AlmostViz.BALLS
    val step = size.width * 0.86f / n
    val r = step * 0.42f
    val floor = size.height * 0.78f
    val rise = size.height * 0.62f
    for (b in 0 until n) {
        val x = (size.width - step * n) / 2f + step * (b + 0.5f)
        val y = v.ballY[b].coerceIn(0f, 1.2f)
        val speed = kotlin.math.abs(v.ballV[b])
        // Тень на полу: чем выше мячик, тем она меньше и бледнее.
        val shadow = (1f - y).coerceIn(0.2f, 1f)
        drawOval(ink.copy(alpha = 0.18f * shadow), Offset(x - r * shadow, floor + r * 0.7f), Size(r * 2f * shadow, r * 0.5f))
        // У пола на скорости — приплюснут, в полёте — чуть вытянут.
        val squash = if (y < 0.06f) (speed * 0.08f).coerceAtMost(0.3f) else -(speed * 0.03f).coerceAtMost(0.15f)
        val rx = r * (1f + squash)
        val ry = r * (1f - squash)
        val cy = floor - y * rise - ry
        drawOval(ink, Offset(x - rx, cy - ry), Size(rx * 2f, ry * 2f))
    }
}

/** Линия: одна толстая струна поперёк, по ней бежит волна от спектра. */
private fun DrawScope.almostString(v: AlmostViz, ink: Color) {
    val n = AlmostViz.STRING_POINTS
    val left = size.width * 0.06f
    val span = size.width * 0.88f
    val mid = size.height / 2f
    val amp = size.height * 0.3f
    fun pt(i: Int) = Offset(left + span * i / (n - 1), mid - v.str[i] * amp)
    val path = Path()
    path.moveTo(pt(0).x, pt(0).y)
    for (i in 1 until n) {
        val a = pt(i - 1)
        val b = pt(i)
        path.quadraticTo(a.x, a.y, (a.x + b.x) / 2f, (a.y + b.y) / 2f)
    }
    path.lineTo(pt(n - 1).x, pt(n - 1).y)
    val w = (size.minDimension * 0.022f).coerceAtLeast(4f)
    drawPath(path, ink, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(ink, w * 1.1f, pt(0))
    drawCircle(ink, w * 1.1f, pt(n - 1))
}

/**
 * Пульс: каждая запись баса — волна, которая расходится от центра, тормозит к краю и тает.
 * Удары видны сразу: сильный — толстая яркая волна, тишина — пусто. Вокруг центра — плотный
 * контур спектра на пружинах, в середине сплошной круг толкается от баса с перелётом.
 */
private fun DrawScope.almostPulse(v: AlmostViz, ink: Color) {
    val c = center
    val m = size.minDimension
    val rows = AlmostViz.PULSE_ROWS
    val start = m * 0.2f
    val reach = m * 0.48f
    for (age in rows - 1 downTo 1) {
        val e = v.pulse[((v.pulseHead - age) % rows + rows) % rows]
        if (e < 0.1f) continue
        val f = ((age - 1 + v.pulsePhase) / (rows - 1)).coerceIn(0f, 1f)
        val out = 1f - (1f - f) * (1f - f)
        val fade = 1f - f
        val r = start + (reach - start) * out
        drawCircle(
            ink.copy(alpha = (e * fade * 1.3f).coerceIn(0f, 1f)),
            r,
            c,
            style = Stroke(m * (0.004f + 0.026f * e * fade)),
        )
    }
    // Контур спектра: полосы туда и обратно по кругу — замкнут без шва, плавная кривая через середины.
    val bands = v.bar.size
    val n = bands * 2
    val base = m * 0.1f * (1f + 0.3f * v.bass.coerceIn(-0.3f, 1.3f))
    fun pt(i: Int): Offset {
        val k = i % n
        val lv = v.bar[if (k < bands) k else n - 1 - k].coerceAtLeast(0f)
        val a = k.toFloat() / n * 2f * PI.toFloat() - PI.toFloat() / 2f + v.turn * 0.3f
        val r = base * 1.55f + m * 0.075f * lv
        return Offset(c.x + cos(a) * r, c.y + sin(a) * r)
    }
    val path = Path()
    for (i in 0..n) {
        val p0 = pt(i)
        val p1 = pt(i + 1)
        val mx = (p0.x + p1.x) / 2f
        val my = (p0.y + p1.y) / 2f
        if (i == 0) path.moveTo(mx, my) else path.quadraticTo(p0.x, p0.y, mx, my)
    }
    path.close()
    drawPath(path, ink, style = Stroke(m * 0.016f, join = StrokeJoin.Round))
    drawCircle(ink, base, c)
}

/**
 * Живое превью визуализатора для выбора: та же физика, но от выдуманного сигнала —
 * бочка раз в полсекунды и плывущая середина. Работает и на паузе, звук не нужен.
 */
@Composable
internal fun AlmostVizPreview(style: VisualizerStyle, ink: Color, modifier: Modifier = Modifier) {
    val viz = remember { AlmostViz(PREVIEW_BANDS) }
    val levels = remember { FloatArray(PREVIEW_BANDS) }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else (now - last) / 1e9f
                last = now
                val t = now / 1e9f
                val beat = (1f - (t * 2f % 1f) * 3f).coerceIn(0f, 1f)
                for (i in levels.indices) {
                    val u = i.toFloat() / levels.size
                    val drift = 0.32f + 0.26f * sin(t * 2.3f + i * 0.55f) * sin(t * 0.7f + i * 0.21f)
                    levels[i] = (drift * (0.5f + u * 0.5f) + beat * (1f - u) * 0.7f).coerceIn(0f, 1f)
                }
                viz.step(levels, dt)
                frame = now
            }
        }
    }
    Canvas(modifier) {
        frame
        almostViz(style, viz, ink)
    }
}

/**
 * Выбор визуализатора almost: плитки с живыми превью, выбранная залита чернилами.
 * Выбранная плитка подпрыгивает и садится.
 */
@Composable
internal fun AlmostVizPicker(title: String, styles: List<VisualizerStyle>, selected: VisualizerStyle, onSelect: (VisualizerStyle) -> Unit) {
    val colors = LocalW0yColors.current
    Column {
        Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.textMuted)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            styles.forEach { style ->
                val on = style == selected
                val fill by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.9f, stiffness = 520f), label = "vizTile")
                val hop = remember { Animatable(0f) }
                LaunchedEffect(on) {
                    if (!on) return@LaunchedEffect
                    hop.snapTo(-1f)
                    hop.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 500f))
                }
                val ink = lerp(colors.text, colors.background, fill)
                Column(
                    Modifier
                        .weight(1f)
                        .graphicsLayer { translationY = hop.value * 14.dp.toPx() }
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(style) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.85f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.text.copy(alpha = 0.1f + 0.9f * fill)),
                    ) {
                        AlmostVizPreview(style, ink, Modifier.fillMaxSize().padding(6.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(style.label),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold),
                        color = colors.text,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private const val PREVIEW_BANDS = 32
