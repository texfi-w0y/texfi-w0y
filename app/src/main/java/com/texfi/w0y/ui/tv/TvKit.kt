package com.texfi.w0y.ui.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.data.Thumbnails
import com.texfi.w0y.ui.components.zoomPastLetterbox
import com.texfi.w0y.ui.icons.HairGlyph
import com.texfi.w0y.ui.icons.HairIcon
import com.texfi.w0y.ui.theme.GeologicaFamily
import com.texfi.w0y.ui.theme.LocalLiteGraphics
import com.texfi.w0y.ui.theme.LocalW0yColors

// Мелочи интерфейса для телевизора. Экран смотрят с дивана и ходят по нему пультом, поэтому
// выбранное видно сразу: карточка подрастает в белой рамке, строка и кнопка заливаются светлым.

/** Поля от края: старые телевизоры обрезают картинку по краям. */
internal val TvEdge = 48.dp
internal val TvEdgeV = 27.dp

internal object TvType {
    val title = TextStyle(fontFamily = GeologicaFamily, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp)
    val section = TextStyle(fontFamily = GeologicaFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.3).sp)
    val row = TextStyle(fontFamily = GeologicaFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp)
    val small = TextStyle(fontFamily = GeologicaFamily, fontSize = 13.sp, lineHeight = 18.sp)
}

/**
 * Управление только клавишами. В сенсорном режиме Compose не даёт фокус кнопкам, а часть приставок
 * его включает (мышь-пульт, случайное касание): без этого пульт оставался бы ни на чём.
 */
@Composable
internal fun TvKeys(content: @Composable () -> Unit) {
    val keys = remember {
        object : InputModeManager {
            override val inputMode = InputMode.Keyboard

            override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Keyboard
        }
    }
    // Телевизоры слабые: всё, что умеет работать без размытия и лишнего движения, так и работает.
    CompositionLocalProvider(LocalInputModeManager provides keys, LocalLiteGraphics provides true, content = content)
}

/** Размеры обложек для телевизора: ровно под экран, лишние точки слабая приставка только грузит и хранит. */
internal const val TV_COVER_PX = 544
internal const val TV_CARD_PX = 264

/** Обложка без проявления и слоёв: одна обрезка, одна картинка. */
@Composable
internal fun TvCover(url: String?, px: Int, modifier: Modifier, shape: Shape = RoundedCornerShape(12.dp)) {
    val colors = LocalW0yColors.current
    Box(modifier.clip(shape).background(colors.surfaceHigh), contentAlignment = Alignment.Center) {
        if (url == null) {
            HairIcon(HairGlyph.NOTE, colors.textMuted, Modifier.size(32.dp))
        } else {
            AsyncImage(
                Thumbnails.sized(url, px),
                null,
                Modifier.fillMaxSize().then(if (Thumbnails.isVideoFrame(url)) Modifier.graphicsLayer { zoomPastLetterbox() } else Modifier),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** Помнит, на чём стоял пульт под плеером. */
internal class TvLastFocus {
    var under by mutableStateOf(true)
    var last: FocusRequester? = null
}

private val LocalTvLastFocus = staticCompositionLocalOf<TvLastFocus?> { null }

/** Кнопка, к которой пульт вернётся, когда плеер закроют. */
@Composable
internal fun Modifier.tvRemembered(): Modifier {
    val memory = LocalTvLastFocus.current ?: return this
    val own = remember { FocusRequester() }
    return focusRequester(own).onFocusChanged { if (it.isFocused && memory.under) memory.last = own }
}

/**
 * Экран и то, что открывается поверх него. Экран остаётся собранным: лента не прыгает в начало,
 * а пульт после «Назад» стоит там же, где стоял.
 */
@Composable
internal fun TvOverlay(shown: Boolean, over: @Composable () -> Unit, under: @Composable () -> Unit) {
    val memory = remember { TvLastFocus() }
    LaunchedEffect(shown) {
        if (shown) {
            memory.under = false
        } else if (!memory.under) {
            memory.under = true
            runCatching { memory.last?.requestFocus() }
        }
    }
    CompositionLocalProvider(LocalTvLastFocus provides memory) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (shown) 0f else 1f }) { under() }
    }
    // Без проявления: полноэкранная прозрачность заставляет слабую графику рисовать экран дважды.
    if (shown) {
        // Стрелки не уводят пульт под плеер, на экран, который остался под ним.
        Box(
            Modifier
                .fillMaxSize()
                .focusProperties {
                    onExit = {
                        if (requestedFocusDirection in listOf(FocusDirection.Left, FocusDirection.Right, FocusDirection.Up, FocusDirection.Down)) cancelFocusChange()
                    }
                }.focusGroup(),
        ) { over() }
    }
}

private const val FOCUS_MS = 120

/** Плоская кнопка под пульт: в фокусе светлая заливка и тёмный текст. */
@Composable
internal fun TvButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: HairGlyph? = null,
    active: Boolean = false,
) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val ink = if (focused) colors.background else if (active) colors.accentText else colors.text
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (focused) colors.text else colors.text.copy(alpha = 0.08f))
            .tvRemembered().clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            HairIcon(glyph, ink, Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, style = TvType.row, color = ink, maxLines = 1)
    }
}

/** Круглая кнопка плеера; главная крупнее. */
@Composable
internal fun TvRound(
    glyph: HairGlyph,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    side: Dp = 52.dp,
    active: Boolean = false,
    fill: Float = 0f,
) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val grow by animateFloatAsState(if (focused) 1.1f else 1f, tween(FOCUS_MS), label = "tvRound")
    val ink = if (focused) colors.background else if (active) colors.accentText else colors.text
    Box(
        modifier
            .size(side)
            .graphicsLayer {
                scaleX = grow
                scaleY = grow
            }.clip(CircleShape)
            .background(if (focused) colors.text else colors.text.copy(alpha = 0.1f))
            .semantics { contentDescription = label }
            .tvRemembered().clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { HairIcon(glyph, ink, Modifier.size(side * 0.4f), fill = { fill }) }
}

/** Карточка в ленте: обложка, название, подпись. */
@Composable
internal fun TvCard(
    title: String,
    subtitle: String?,
    cover: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circle: Boolean = false,
    playing: Boolean = false,
    side: Dp = 132.dp,
) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val grow by animateFloatAsState(if (focused) 1.07f else 1f, tween(FOCUS_MS), label = "tvCard")
    val shape: Shape = if (circle) CircleShape else RoundedCornerShape(12.dp)
    Column(
        modifier
            .width(side)
            .graphicsLayer {
                scaleX = grow
                scaleY = grow
            }.tvRemembered().clickable(interactionSource = interaction, indication = null, onClick = onClick),
        horizontalAlignment = if (circle) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        // Рамка рисуется поверх: размер картинки не меняется, и она не грузится заново на каждом шаге пульта.
        Box(Modifier.size(side)) {
            TvCover(cover, TV_CARD_PX, Modifier.fillMaxSize(), shape)
            if (focused) Box(Modifier.fillMaxSize().border(3.dp, colors.text, shape))
        }
        Spacer(Modifier.height(9.dp))
        Text(title, style = TvType.row, color = if (playing) colors.accentText else colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!subtitle.isNullOrBlank()) Text(subtitle, style = TvType.small, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Лента карточек с заголовком. */
@Composable
internal fun <T> TvShelf(title: String, items: List<T>, modifier: Modifier = Modifier, state: LazyListState = rememberLazyListState(), card: @Composable (Int, T) -> Unit) {
    val colors = LocalW0yColors.current
    Column(modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Text(title, style = TvType.section, color = colors.text, maxLines = 1, modifier = Modifier.padding(start = 24.dp, bottom = 4.dp))
        LazyRow(
            state = state,
            // Поле сверху и снизу: подросшая карточка не обрезается.
            contentPadding = PaddingValues(start = 24.dp, end = TvEdge, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(18.dp),
        ) { itemsIndexed(items) { i, item -> card(i, item) } }
    }
}

/** Трек строкой: в фокусе вся строка светлая. */
@Composable
internal fun TvSongRow(song: SongItem, onClick: () -> Unit, modifier: Modifier = Modifier, playing: Boolean = false) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val ink = if (focused) colors.background else if (playing) colors.accentText else colors.text
    val dim = if (focused) colors.background.copy(alpha = 0.7f) else colors.textMuted
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) colors.text else Color.Transparent)
            .tvRemembered().clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvCover(song.thumbnailUrl, Thumbnails.ROW, Modifier.size(44.dp), RoundedCornerShape(6.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, style = TvType.row, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, style = TvType.small, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        song.durationText?.let {
            Spacer(Modifier.width(14.dp))
            Text(it, style = TvType.small, color = dim)
        }
    }
}
