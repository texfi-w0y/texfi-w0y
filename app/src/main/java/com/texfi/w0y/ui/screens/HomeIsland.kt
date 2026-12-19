package com.texfi.w0y.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.texfi.w0y.R
import com.texfi.w0y.data.Thumbnails
import com.texfi.w0y.data.db.PinEntity
import com.texfi.w0y.ui.components.CoverImage
import com.texfi.w0y.ui.components.Gutter
import com.texfi.w0y.ui.components.hairSpec
import com.texfi.w0y.ui.components.pickSource
import com.texfi.w0y.ui.components.pressScale
import com.texfi.w0y.ui.icons.HairGlyph
import com.texfi.w0y.ui.icons.HairIcon
import com.texfi.w0y.ui.theme.Contrast
import com.texfi.w0y.ui.theme.GeologicaFamily
import com.texfi.w0y.ui.theme.HairLabelStyle
import com.texfi.w0y.ui.theme.HairTokens
import com.texfi.w0y.ui.theme.LocalW0yColors
import com.texfi.w0y.ui.theme.asLabel
import com.texfi.w0y.ui.theme.matte

/**
 * Шапка главной: крупное «w0y» с бледной последней буквой, как знак almost, и
 * шестерёнка настроек в матовом кружке.
 */
@Composable
internal fun IslandHomeHeader(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val settingsLabel = stringResource(R.string.settings_title)
    // Крупно, как заголовок страницы у Apple Music: главная начинается с имени, а не с полосы.
    Row(modifier.fillMaxWidth().padding(start = Gutter, end = Gutter - 4.dp, top = 14.dp, bottom = 0.dp), verticalAlignment = Alignment.CenterVertically) {
        // Знак как «almost» на сайте: последняя буква бледная — слово будто почти дописано.
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append("w0")
                pushStyle(androidx.compose.ui.text.SpanStyle(color = colors.text.copy(alpha = 0.4f)))
                append("y")
                pop()
            },
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = GeologicaFamily, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-1.1).sp),
            color = colors.text,
        )
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .size(42.dp)
                .pressScale(interaction, pressed = 0.92f)
                .matte(CircleShape)
                .semantics { contentDescription = settingsLabel }
                .combinedClickable(interactionSource = interaction, indication = null, onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            HairIcon(HairGlyph.GEAR, colors.text, Modifier.size(19.dp))
        }
    }
}

/**
 * Быстрый набор: плитки 3×2 прямо на фоне, без панели и таблицы, как у Apple Music. Обложка,
 * под ней название и исполнитель; у закреплённого перед подписью точка акцента.
 *
 * Листание страниц — «волной»: пока страница едет, плитки расходятся по колонкам и рядам и
 * чуть уменьшаются, а на месте снова собираются в сетку. Всё считается в слое отрисовки от
 * положения пейджера — страница не перерисовывается на каждом кадре. Под сеткой — черты страниц.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun IslandDialGrid(
    items: List<DialItem>,
    onOpen: (DialItem) -> Unit,
    onLongPress: (DialItem) -> Unit,
    menuItem: DialItem?,
    columns: Int,
    rows: Int,
    hint: String? = null,
    /** Под треком и альбомом — исполнитель; выключено в настройках — только тип. */
    showArtist: Boolean = true,
) {
    val colors = LocalW0yColors.current
    val perPage = columns * rows
    val pages = items.chunked(perPage).map { page -> page + List(perPage - page.size) { null } }
    val state = rememberPagerState(pageCount = { pages.size })
    val moves = com.texfi.w0y.ui.theme.hairLook.motion.moves
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pageWidth = maxWidth - Gutter * 2
        val cell = (pageWidth - DIAL_GAP * (columns - 1)) / columns
        // Ячейка: квадрат обложки и две строки подписи.
        val cellHeight = cell + 8.dp + 18.dp + 16.dp
        Column {
            HorizontalPager(
                state = state,
                pageSpacing = Gutter,
                contentPadding = PaddingValues(horizontal = Gutter),
                modifier = Modifier.height(cellHeight * rows + DIAL_ROW_GAP * (rows - 1)),
            ) { page ->
                Column(verticalArrangement = Arrangement.spacedBy(DIAL_ROW_GAP)) {
                    pages[page].chunked(columns).forEachIndexed { r, row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(DIAL_GAP)) {
                            row.forEachIndexed { c, item ->
                                Box(
                                    Modifier
                                        .width(cell)
                                        .height(cellHeight)
                                        .graphicsLayer {
                                            if (!moves) return@graphicsLayer
                                            val o = (state.currentPage - page) + state.currentPageOffsetFraction
                                            val a = kotlin.math.abs(o).coerceAtMost(1f)
                                            if (a == 0f) return@graphicsLayer
                                            // Колонки расходятся от середины, ряды — сверху вниз.
                                            val spread = c - (columns - 1) / 2f
                                            translationX = a * spread * WAVE_SPREAD.toPx()
                                            translationY = a * r * WAVE_DROP.toPx()
                                            val k = 1f - WAVE_SCALE * a
                                            scaleX = k
                                            scaleY = k
                                            alpha = 1f - WAVE_FADE * a
                                        },
                                ) {
                                    if (item != null) IslandDialCell(item, lifted = menuItem == item, showArtist = showArtist, onOpen = { onOpen(item) }, onLongPress = { onLongPress(item) })
                                }
                            }
                        }
                    }
                }
            }
            if (pages.size > 1 || hint != null) {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = Gutter), verticalAlignment = Alignment.CenterVertically) {
                    if (pages.size > 1) {
                        repeat(pages.size) { index ->
                            val on = index == state.currentPage
                            val w by animateDpAsState(if (on) 22.dp else 10.dp, hairSpec(HairTokens.SHORT_MS), label = "dialPageWidth")
                            val ink by animateColorAsState(if (on) colors.text else colors.text.copy(alpha = 0.22f), hairSpec(HairTokens.SHORT_MS), label = "dialPageInk")
                            Box(Modifier.padding(end = 5.dp).width(w).height(2.dp).background(ink, RoundedCornerShape(1.dp)))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = colors.textMuted.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
    }
}

private val DIAL_GAP = 12.dp
private val DIAL_ROW_GAP = 14.dp
private val WAVE_SPREAD = 22.dp
private val WAVE_DROP = 10.dp
private const val WAVE_SCALE = 0.1f
private const val WAVE_FADE = 0.55f

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IslandDialCell(item: DialItem, lifted: Boolean, showArtist: Boolean, onOpen: () -> Unit, onLongPress: () -> Unit) {
    val colors = LocalW0yColors.current
    val tone = Contrast.ensure(colors.accent, colors.surface)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed && !lifted) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "dialCellPress")
    // Открыто меню — плитка приподнимается пружиной, как у Apple, пока панель на экране.
    val lift by animateFloatAsState(if (lifted) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 600f), label = "dialCellLift")
    val round = item.kind == PinEntity.KIND_ARTIST
    val kind =
        stringResource(
            when (item.kind) {
                PinEntity.KIND_ARTIST -> R.string.island_kind_artist
                PinEntity.KIND_ALBUM -> R.string.island_kind_album
                PinEntity.KIND_PLAYLIST -> R.string.island_kind_playlist
                else -> R.string.island_kind_song
            },
        )
    val source = com.texfi.w0y.ui.components.rememberPickSource()
    val launch = com.texfi.w0y.ui.components.rememberPickLauncher()
    Column(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    // Трек полетит в мини-плеер; альбом, плейлист и артист открывают страницу.
                    if (item.kind == PinEntity.KIND_SONG) launch(item.id, item.thumbnailUrl, source, 44.dp, com.texfi.w0y.data.Thumbnails.TILE)
                    onOpen()
                },
                onLongClick = onLongPress,
            ),
    ) {
        CoverImage(
            url = item.thumbnailUrl,
            px = Thumbnails.TILE,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .pickSource(source)
                    .graphicsLayer {
                        // Нажатие и меню — обложка чуть отступает внутрь ячейки, ячейка стоит.
                        val k = 1f - 0.05f * press + 0.07f * lift
                        scaleX = k
                        scaleY = k
                        translationY = -6.dp.toPx() * lift
                    },
            circle = round,
        )
        Spacer(Modifier.height(8.dp))
        Text(item.title, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp), color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.height(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.pinned) {
                Box(Modifier.size(4.dp).background(tone, CircleShape))
                Spacer(Modifier.width(6.dp))
            }
            // У трека и альбома под названием — исполнитель; тип пишем только тем, у кого его нет.
            val artist = item.subtitle?.takeIf { showArtist && it.isNotBlank() && (item.kind == PinEntity.KIND_SONG || item.kind == PinEntity.KIND_ALBUM) }
            if (artist != null) {
                Text(artist, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.sp), color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Text(kind, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.sp), color = colors.textMuted, maxLines = 1)
            }
        }
    }
}
