package com.texfi.w0y.ui.icons

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.texfi.w0y.data.IconStyle
import com.texfi.w0y.ui.components.Sprites
import com.texfi.w0y.ui.theme.hairLook

object HairIcons {
    private val bySprite: Map<List<String>, HairGlyph> by lazy {
        val s = Sprites
        mapOf(
            s.home to HairGlyph.HOME, s.search to HairGlyph.SEARCH, s.library to HairGlyph.YOURS,
            s.play to HairGlyph.PLAY, s.pause to HairGlyph.PAUSE, s.next to HairGlyph.NEXT,
            s.previous to HairGlyph.PREVIOUS, s.shuffle to HairGlyph.SHUFFLE, s.repeat to HairGlyph.REPEAT,
            s.collapse to HairGlyph.COLLAPSE, s.gear to HairGlyph.GEAR, s.plus to HairGlyph.PLUS,
            s.heart to HairGlyph.HEART, s.download to HairGlyph.DOWNLOAD, s.trash to HairGlyph.TRASH,
            s.timer to HairGlyph.TIMER, s.pin to HairGlyph.PIN, s.artist to HairGlyph.ARTIST,
            s.release to HairGlyph.RELEASE, s.chevronRight to HairGlyph.CHEVRON_RIGHT,
            s.chevronLeft to HairGlyph.CHEVRON_LEFT, s.sliders to HairGlyph.SLIDERS, s.wave to HairGlyph.WAVE,
            s.stats to HairGlyph.STATS, s.close to HairGlyph.CLOSE, s.rotate to HairGlyph.ROTATE,
            s.check to HairGlyph.CHECK, s.github to HairGlyph.CODE, s.license to HairGlyph.LICENSE,
            s.globe to HairGlyph.GLOBE, s.headphones to HairGlyph.HEADPHONES, s.sync to HairGlyph.SYNC,
            s.palette to HairGlyph.PALETTE, s.shield to HairGlyph.SHIELD, s.rocket to HairGlyph.ROCKET,
            s.box to HairGlyph.BOX, s.share to HairGlyph.SHARE, s.chevronUp to HairGlyph.EXPAND,
            s.note to HairGlyph.NOTE, s.grip to HairGlyph.GRIP, s.stand to HairGlyph.STAND,
            s.fullscreen to HairGlyph.FULLSCREEN,
        )
    }

    /** Линейная пара к пиксельному спрайту; null — фирменные знаки без пары. */
    fun forSprite(rows: List<String>): HairGlyph? = bySprite[rows]

    /** Сколько спрайтов имеют пару — для теста полноты набора. */
    internal val mappedCount: Int get() = bySprite.size

    private val paths = HashMap<HairGlyph, List<Path>>()

    /** Контуры глифа в сетке 24×24, разобранные один раз. */
    fun pathsOf(glyph: HairGlyph): List<Path> =
        synchronized(paths) {
            paths.getOrPut(glyph) { glyph.d.map { PathParser().parsePathString(it).toPath() } }
        }
}

/**
 * Иконка Hairline. [weight] — толщина штриха в пикселях экрана, а не в
 * единицах сетки: линия остаётся одинаковой при любом размере иконки.
 */
@Composable
fun HairIcon(
    glyph: HairGlyph,
    color: Color,
    modifier: Modifier = Modifier,
    description: String? = null,
    /** Заливка замкнутых контуров 0..1: сердце и закрепление заполняются, когда включены. */
    fill: () -> Float = { 0f },
    /** Если задан — контуры «рисуются» от нуля до целого (галочка загрузки); читается при рисовании. */
    reveal: (() -> Float)? = null,
    /** Толщина линии вместо общей: плеер almost рисует знаки жирнее. */
    weight: androidx.compose.ui.unit.Dp? = null,
) {
    val look = hairLook
    val style = look.iconStyle
    val weightDp = weight ?: look.line
    Spacer(
        modifier
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .drawWithCache {
                val parts = HairIcons.pathsOf(glyph)
                val closed = glyph.closedFlags
                val k = minOf(size.width, size.height) / GRID
                val px = weightDp.toPx() / k
                val stroke =
                    Stroke(
                        width = px,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = if (style == IconStyle.DOTS) PathEffect.dashPathEffect(floatArrayOf(0.01f, px * 2.4f)) else null,
                    )
                val dx = (size.width - GRID * k) / 2f
                val dy = (size.height - GRID * k) / 2f
                val measures = if (reveal != null) parts.map { p -> androidx.compose.ui.graphics.PathMeasure().also { it.setPath(p, false) } } else null
                val seg = Path()
                onDrawBehind {
                    translate(dx, dy) {
                        scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                            parts.forEachIndexed { i, p ->
                                val f = fill()
                                val base = if (style == IconStyle.FILLED_OUTLINE) FILL_ALPHA else 0f
                                if (closed[i] && (base > 0f || f > 0f)) drawPath(p, color.copy(alpha = maxOf(base, f)), style = Fill)
                                val r = reveal?.invoke() ?: 1f
                                if (measures != null && r < 1f) {
                                    seg.rewind()
                                    measures[i].getSegment(0f, measures[i].length * r, seg, true)
                                    drawPath(seg, color, style = stroke)
                                } else {
                                    drawPath(p, color, style = stroke)
                                }
                            }
                        }
                    }
                }
            },
    )
}

private const val GRID = 24f
private const val FILL_ALPHA = 0.22f
