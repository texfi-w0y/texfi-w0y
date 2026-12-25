package com.texfi.w0y.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.texfi.w0y.desktop.i18n.S
import com.texfi.w0y.ui.icons.HairGlyph
import java.awt.image.BufferedImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Материалы Android-версии (Hairline New), перенесённые на ПК: бумага с зерном, матовая подложка
 * с тонкой кромкой, фон плеера из самой обложки и крупные белые знаки управления.
 */

/** Плитка шума: сид постоянный, зерно не «кипит». */
private fun noise(side: Int, max: Int): ImageBitmap {
    val random = java.util.Random(7)
    val img = BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until side) for (x in 0 until side) img.setRGB(x, y, (random.nextInt(max) shl 24) or 0xFFFFFF)
    return img.toComposeImageBitmap()
}

private val grain by lazy { ShaderBrush(ImageShader(noise(128, 256), TileMode.Repeated, TileMode.Repeated)) }

fun DrawScope.drawGrain(alpha: Float) = drawRect(grain, alpha = alpha, colorFilter = if (C.isLight) ColorFilter.tint(Color.Black) else null)

/** Лист под всем окном: тёплый почти чёрный (или бумага на светлой теме) с еле заметным зерном. */
fun Modifier.paper(): Modifier = drawBehind {
    drawRect(C.Background)
    drawGrain(if (C.isLight) 0.05f else 0.03f)
}

/** Матовая подложка: зерно и линия в 1 dp, сверху чуть светлее. */
@Composable
fun Modifier.matte(shape: Shape, on: Boolean = false, solid: Boolean = false): Modifier {
    val light = C.isLight
    val base = when {
        light -> if (on) Color(0xFFE6E2D6) else Color(0xFFFAF9F5)
        on -> Color(0xFF29282A)
        else -> Color(0xFF1C1B1D)
    }
    val edge = if (light) listOf(Color.Black.copy(alpha = 0.08f), Color.Black.copy(alpha = 0.11f)) else listOf(Color.White.copy(alpha = 0.15f), Color.White.copy(alpha = 0.07f))
    return clip(shape).drawBehind {
        drawRect(base.copy(alpha = if (solid) 1f else 0.9f))
        drawGrain(0.03f)
    }.border(1.dp, Brush.verticalGradient(edge), shape)
}

/** Тонкая кромка поверх обложки: тёмная картинка не сливается с тёмным листом. */
fun Modifier.coverEdge(shape: Shape): Modifier = drawWithContent {
    drawContent()
    drawOutline(shape.createOutline(size, layoutDirection, this), if (C.isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.12f), style = Stroke(1.dp.toPx() * 2))
}

/** Строка интерфейса обычным регистром: в общих с телефоном строках часть подписей набрана капсом. */
@Composable
fun Sn(key: String, vararg args: Any?): String = plain(S(key, *args))

/** «33 трека», «5 треков», «1 трек»: число с правильной формой слова на всех четырёх языках. */
@Composable
fun tracks(n: Int): String {
    val few = n % 10 in 2..4 && n % 100 !in 12..14
    val one = when (com.texfi.w0y.desktop.i18n.Strings.tag.take(2)) {
        "ru", "uk" -> n % 10 == 1 && n % 100 != 11
        else -> n == 1
    }
    return S(if (one) "d_track_one" else if (few) "d_track_few" else "d_track_many", n)
}

internal fun plain(text: String): String {
    val letters = text.filter(Char::isLetter)
    val calm = if (letters.length > 1 && letters.count(Char::isUpperCase) > letters.length * 0.8) text.lowercase().replace("google", "Google").replace("youtube", "YouTube") else text
    return calm.replaceFirstChar(Char::uppercase)
}

/** Одинокие кадры обложек лежат рядом на диске у Coil; здесь только крошечная размытая копия. */
private val washes = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()

/**
 * Размытая копия обложки 20×20. Она растягивается на панель сглаженной, поэтому размытие ничего
 * не стоит видеокарте. Яркость прижата к теме: подписи читаются поверх любой обложки.
 */
private fun wash(img: BufferedImage, light: Boolean): ImageBitmap {
    val n = 20
    val small = BufferedImage(n, n, BufferedImage.TYPE_INT_RGB)
    small.createGraphics().apply {
        setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        // В два приёма: сразу до 20 точек усреднение пропускает детали.
        val mid = BufferedImage(60, 60, BufferedImage.TYPE_INT_RGB)
        mid.createGraphics().apply { setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR); drawImage(img, 0, 0, 60, 60, null); dispose() }
        drawImage(mid, 0, 0, n, n, null)
        dispose()
    }
    var px = Array(n * n) { i -> small.getRGB(i % n, i / n).let { floatArrayOf((it shr 16 and 255) / 255f, (it shr 8 and 255) / 255f, (it and 255) / 255f) } }
    repeat(5) {
        px = Array(n * n) { i ->
            val x = i % n; val y = i / n
            val out = FloatArray(3); var k = 0
            for (dy in -1..1) for (dx in -1..1) { val nx = x + dx; val ny = y + dy; if (nx in 0 until n && ny in 0 until n) { val p = px[ny * n + nx]; for (c in 0..2) out[c] += p[c]; k++ } }
            for (c in 0..2) out[c] /= k
            out
        }
    }
    val res = BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB)
    px.forEachIndexed { i, p ->
        val lum = 0.3f * p[0] + 0.59f * p[1] + 0.11f * p[2]
        // Чуть насыщеннее и к спокойной яркости: тёмной под белый текст, светлой под чернила.
        val want = if (light) 0.80f + lum * 0.1f else 0.10f + lum * 0.24f
        val v = FloatArray(3) { c -> (want + (p[c] - lum) * (if (light) 0.45f else 0.85f)).coerceIn(0f, 1f) }
        res.setRGB(i % n, i / n, (255 shl 24) or ((v[0] * 255).toInt() shl 16) or ((v[1] * 255).toInt() shl 8) or (v[2] * 255).toInt())
    }
    return res.toComposeImageBitmap()
}

private suspend fun loadWash(url: String?, light: Boolean): ImageBitmap? {
    val model = sizedThumb(url, 120) ?: return null
    val key = "$light$model"
    washes[key]?.let { return it }
    return withContext(Dispatchers.IO) {
        runCatching {
            val src = if (model.contains("://")) java.net.URI(model).toURL() else java.io.File(model).toURI().toURL()
            javax.imageio.ImageIO.read(src)?.let { wash(it, light) }
        }.getOrNull()?.also { if (washes.size > 60) washes.clear(); washes[key] = it }
    }
}

/** Фон плеера: цвета текущей обложки. При смене трека старые переходят в новые. */
@Composable
fun CoverWash(url: String?, modifier: Modifier, playing: Boolean = false) {
    var old by remember { mutableStateOf<ImageBitmap?>(null) }
    var now by remember { mutableStateOf<ImageBitmap?>(null) }
    val mix = remember { Animatable(1f) }
    val light = C.isLight
    // Пока играет, цвета медленно текут, как в плеере телефона: три слоя, полный оборот за 24, 31 и 38 с.
    // Картинка крошечная, двадцати пяти кадров в секунду глазу хватает.
    val clock = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    if (playing && Motion.full) {
        LaunchedEffect(Unit) {
            var last = System.nanoTime()
            while (true) {
                kotlinx.coroutines.delay(40)
                val t = System.nanoTime()
                clock.floatValue += ((t - last) / 1e9f).coerceAtMost(0.2f)
                last = t
            }
        }
    }
    LaunchedEffect(url, light) {
        val next = loadWash(url, light)
        if (next === now) return@LaunchedEffect
        old = now
        now = next
        mix.snapTo(0f)
        mix.animateTo(1f, tween(Motion.ms(700)))
    }
    Box(modifier) {
        Box(
            Modifier.fillMaxSize().clipToBounds().drawBehind {
                drawRect(C.Surface)
                fun put(img: ImageBitmap?, a: Float) {
                    if (img == null || a <= 0f) return
                    // Верхние слои к краям сходят на нет: иначе при повороте видны их прямые стороны.
                    val soft = softened(img)
                    val side = maxOf(size.width, size.height)
                    for (i in 0..2) {
                        val angle = clock.floatValue / FLOW[i] * 360f * (if (i == 1) -1f else 1f)
                        val k = side * (1.9f - i * 0.25f)
                        val at = Offset(center.x + FLOW_X[i] * size.width, center.y + FLOW_Y[i] * size.height)
                        rotate(angle, at) {
                            drawImage(if (i == 0) img else soft, IntOffset(1, 1), IntSize(img.width - 2, img.height - 2), IntOffset((at.x - k / 2).toInt(), (at.y - k / 2).toInt()), IntSize(k.toInt(), k.toInt()), alpha = a * FLOW_A[i], filterQuality = FilterQuality.High)
                        }
                    }
                }
                if (mix.value < 1f) put(old, 1f)
                put(now, mix.value)
            },
        )
        Box(Modifier.fillMaxSize().drawBehind { drawGrain(0.05f) })
    }
}

private val softs = java.util.Collections.synchronizedMap(java.util.WeakHashMap<ImageBitmap, ImageBitmap>())

/** Та же крошечная картинка, но к краям круга прозрачная. */
private fun softened(img: ImageBitmap): ImageBitmap = softs.getOrPut(img) {
    val n = img.width
    val px = IntArray(n * n).also { img.readPixels(it) }
    val out = BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until n) for (x in 0 until n) {
        val dx = (x + 0.5f) / n * 2f - 1f; val dy = (y + 0.5f) / n * 2f - 1f
        val t = ((1f - kotlin.math.sqrt(dx * dx + dy * dy) / 0.86f) / 0.75f).coerceIn(0f, 1f)
        val a = (t * t * (3f - 2f * t) * 255).toInt()
        out.setRGB(x, y, (a shl 24) or (px[y * n + x] and 0xFFFFFF))
    }
    out.toComposeImageBitmap()
}

private val FLOW = floatArrayOf(24f, 31f, 38f)
private val FLOW_X = floatArrayOf(0f, -0.28f, 0.3f)
private val FLOW_Y = floatArrayOf(0f, 0.22f, -0.18f)
private val FLOW_A = floatArrayOf(1f, 0.6f, 0.45f)

/** Пара к каждой кнопке из линейного набора телефона (HairGlyph). */
internal val Glyph.line: HairGlyph get() = when (this) {
    Glyph.More -> HairGlyph.DOTS
    Glyph.Play -> HairGlyph.PLAY
    Glyph.Pause -> HairGlyph.PAUSE
    Glyph.Next -> HairGlyph.NEXT
    Glyph.Prev -> HairGlyph.PREVIOUS
    Glyph.Heart, Glyph.HeartOff -> HairGlyph.HEART
    Glyph.Volume -> HairGlyph.SOUND
    Glyph.Queue -> HairGlyph.QUEUE
    Glyph.Home -> HairGlyph.HOME
    Glyph.Search -> HairGlyph.SEARCH
    Glyph.Library -> HairGlyph.YOURS
    Glyph.Github -> HairGlyph.CODE
    Glyph.ChevronRight -> HairGlyph.CHEVRON_RIGHT
    Glyph.ChevronLeft -> HairGlyph.CHEVRON_LEFT
    Glyph.ChevronUp -> HairGlyph.EXPAND
    else -> HairGlyph.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: HairGlyph.DISC
}

private val linePaths = HashMap<HairGlyph, List<Path>>()

/** Линейный значок: штрих одной толщины при любом размере. Залиты только включённое сердце, Play и три точки. */
@Composable
fun LineIcon(glyph: Glyph, color: Color, size: Dp, modifier: Modifier = Modifier) {
    val line = glyph.line
    val parts = linePaths.getOrPut(line) { line.d.map { androidx.compose.ui.graphics.vector.PathParser().parsePathString(it).toPath() } }
    val solid = glyph == Glyph.Heart || glyph == Glyph.Play || glyph == Glyph.More
    Box(
        modifier.size(size).drawBehind {
            val k = this.size.minDimension / 24f
            val stroke = Stroke(1.6.dp.toPx() / k, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = StrokeJoin.Round)
            scale(k, k, pivot = Offset.Zero) {
                parts.forEach { p ->
                    if (solid) drawPath(p, color)
                    drawPath(p, color, style = stroke)
                }
            }
        },
    )
}
