package com.texfi.w0y.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.texfi.w0y.data.Thumbnails
import com.texfi.w0y.ui.theme.MotionLevel
import com.texfi.w0y.ui.theme.hairLook
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/*
 * Глубина almost без 3D: предмет — это лицо и торец под ним (тот же цвет темнее), мягкая
 * тень и блик по верхнему краю, будто свет сверху. Нажатие опускает лицо на торец. Смена
 * состояния — поворот монетой: ширина сжимается по |cos|, на обороте другое лицо. Всё —
 * несколько плоских фигур, телефону это ничего не стоит.
 */

/** Обложка с торцом снизу и тенью: лежит на карточке, а не нарисована на ней. */
@Composable
fun DepthCover(url: String?, size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .size(size)
            .drawBehind {
                // Торец — та же форма ниже на 3 dp, почти чёрная.
                drawRoundRect(Color(0xFF0A0A09), Offset(0f, 3.dp.toPx()), this.size, CornerRadius(10.dp.toPx()))
            }
            .shadow(8.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape),
    ) {
        CoverImage(url = url, px = Thumbnails.ROW, corner = 0, modifier = Modifier.fillMaxSize())
    }
}

/**
 * Play: светлая клавиша-диск. Лицо в два тона (низ чуть темнее — свет сверху), под ним торец.
 * Под пальцем лицо опускается на торец; смена play/пауза переворачивает его монетой.
 */
@Composable
fun DepthPlay(
    playing: Boolean,
    description: String,
    onClick: () -> Unit,
    size: Dp,
    face: Color,
    ink: Color,
    modifier: Modifier = Modifier,
) {
    val motion = hairLook.motion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, if (motion.moves) spring(0.5f, 900f) else tween(0), label = "playPress")
    val angle = remember { Animatable(if (playing) PI.toFloat() else 0f) }
    LaunchedEffect(playing) {
        val target = if (playing) PI.toFloat() else 0f
        if (motion == MotionLevel.OFF) angle.snapTo(target) else angle.animateTo(target, tween(FLIP_MS, easing = FastOutSlowInEasing))
    }
    val tap = rememberTapHaptic()
    val edge = lerp(face, Color.Black, 0.36f)
    val lower = lerp(face, Color.Black, 0.07f)
    Box(
        modifier
            .size(size)
            .semantics { contentDescription = description; role = Role.Button }
            .clickable(interactionSource = interaction, indication = null) { tap(); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val depth = 3.dp.toPx()
            val r = this.size.minDimension / 2f - depth / 2f
            val c = Offset(center.x, center.y - depth / 2f)
            val sink = depth * press
            val squeeze = abs(cos(angle.value)).coerceAtLeast(0.05f)
            // Тень лежит на карточке и не поворачивается; торец крутится вместе с лицом и в
            // повороте выглядывает сбоку — это толщина монеты.
            val shadowAt = c + Offset(0f, depth + 5.dp.toPx())
            scale(squeeze.coerceAtLeast(0.55f), 1f, shadowAt) { drawCircle(Color.Black.copy(alpha = 0.32f * (1f - press * 0.6f)), r * 1.02f, shadowAt) }
            val side = kotlin.math.sin(angle.value) * r * 0.22f
            scale(squeeze, 1f, c + Offset(side, depth)) { drawCircle(edge, r, c + Offset(side, depth)) }
            scale(squeeze, 1f, c + Offset(0f, sink)) {
                val fc = c + Offset(0f, sink)
                drawCircle(face, r, fc)
                clipRect(top = fc.y + r * 0.1f) { drawCircle(lower, r, fc) }
                val back = cos(angle.value) < 0f
                if (back) scale(-1f, 1f, fc) { pauseGlyph(fc, r, ink) } else playGlyph(fc, r, ink)
            }
        }
    }
}

/**
 * «Вперёд» знаком без подложки: по нажатию делает полный оборот монетой и чуть
 * проседает под пальцем.
 */
@Composable
fun DepthNext(description: String, onClick: () -> Unit, size: Dp, ink: Color, modifier: Modifier = Modifier) {
    val motion = hairLook.motion
    var spins by remember { mutableIntStateOf(0) }
    val angle = remember { Animatable(0f) }
    LaunchedEffect(spins) {
        if (spins == 0 || motion == MotionLevel.OFF) return@LaunchedEffect
        angle.snapTo(0f)
        angle.animateTo(2f * PI.toFloat(), tween(SPIN_MS, easing = FastOutSlowInEasing))
        angle.snapTo(0f)
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(0.5f, 900f), label = "nextPress")
    val tap = rememberTapHaptic()
    Box(
        modifier
            .size(size)
            .semantics { contentDescription = description; role = Role.Button }
            .clickable(interactionSource = interaction, indication = null) { tap(); spins++; onClick() }
            .graphicsLayer { translationY = press * 2.dp.toPx() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val squeeze = abs(cos(angle.value)).coerceAtLeast(0.05f)
            // Ширина по |cos| без знака: и на обороте стрелки смотрят вперёд.
            scale(squeeze, 1f, center) { nextGlyph(center, this.size.minDimension * 0.3f, ink) }
        }
    }
}

private const val FLIP_MS = 420
private const val SPIN_MS = 520

private fun DrawScope.solid(path: Path, ink: Color, round: Float) {
    drawPath(path, ink, style = Stroke(round, join = StrokeJoin.Round))
    drawPath(path, ink)
}

private fun DrawScope.playGlyph(c: Offset, r: Float, ink: Color) {
    val h = r * 0.8f
    val w = h * 0.86f
    val x0 = c.x - w * 0.4f
    solid(Path().apply { moveTo(x0, c.y - h / 2f); lineTo(x0 + w, c.y); lineTo(x0, c.y + h / 2f); close() }, ink, r * 0.12f)
}

private fun DrawScope.pauseGlyph(c: Offset, r: Float, ink: Color) {
    val h = r * 0.76f
    val w = r * 0.22f
    val gap = r * 0.2f
    val cr = CornerRadius(w / 2f)
    drawRoundRect(ink, Offset(c.x - gap / 2f - w, c.y - h / 2f), Size(w, h), cr)
    drawRoundRect(ink, Offset(c.x + gap / 2f, c.y - h / 2f), Size(w, h), cr)
}

private fun DrawScope.nextGlyph(c: Offset, r: Float, ink: Color) {
    val h = r * 1.2f
    val w = r * 0.95f
    for (i in 0..1) {
        val x0 = c.x - w + i * w
        solid(Path().apply { moveTo(x0, c.y - h / 2f); lineTo(x0 + w, c.y); lineTo(x0, c.y + h / 2f); close() }, ink, r * 0.16f)
    }
}
