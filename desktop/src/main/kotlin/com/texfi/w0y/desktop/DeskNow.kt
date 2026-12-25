package com.texfi.w0y.desktop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import coil3.compose.AsyncImage
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.desktop.i18n.S
import kotlin.math.roundToInt

/**
 * Колонка «Сейчас играет». [e] это доля раскрытия: 0 колонка у правого края, 1 всё окно. Обложка лежит
 * во всю ширину колонки и растворяется в своих же цветах, как плеер на телефоне; при раскрытии она
 * отрывается от краёв и становится пластинкой слева, а справа проступают очередь и текст.
 */
@Composable
internal fun NowPanel(app: AppState, modifier: Modifier, narrow: Dp, full: Dp, height: Dp, e: Float) {
    val song = app.player.current
    val block = remember { MutableInteractionSource() }
    Box(modifier.clickable(interactionSource = block, indication = null) {}.clipToBounds()) {
        CoverWash(song?.thumbnailUrl, Modifier.fillMaxSize(), app.player.playing)
        val roomy = full >= 900.dp
        val left = lerp(narrow, if (roomy) full * 0.46f else full, e)
        val smallH = minOf(narrow, height * 0.42f)
        val big = minOf(full * (if (roomy) 0.36f else 0.7f), height - 320.dp, 560.dp).coerceAtLeast(150.dp)
        val top = lerp(0.dp, ((height - big - 236.dp) / 2).coerceAtLeast(20.dp), e)
        Column(Modifier.width(left).fillMaxHeight().padding(top = top), horizontalAlignment = Alignment.CenterHorizontally) {
            NowArt(app, song, lerp(narrow, big, e), lerp(smallH, big, e), e)
            Column(Modifier.width(lerp(narrow - 44.dp, maxOf(big, 340.dp), e))) {
                Gap(h = (2 + 20 * e).roundToInt())
                NowTitle(app, song, e)
                Gap(h = 6)
                LyricNow(app)
                Gap(h = 4)
                SeekLine(app)
                Gap(h = 4)
                NowControls(app)
                Gap(h = 2)
                NowTools(app)
            }
            if (e < 1f) {
                Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer { alpha = (1f - e * 3f).coerceAtLeast(0f) }) { NowLower(app) }
            }
        }
        if (e > 0f && roomy) {
            Box(Modifier.offset(x = left).width(full - left).fillMaxHeight().graphicsLayer { alpha = ((e - 0.45f) / 0.55f).coerceIn(0f, 1f); translationX = (1f - e) * 40.dp.toPx() }) { NowWide(app) }
        }
        if (e > 0.5f) Box(Modifier.align(Alignment.TopEnd).padding(18.dp)) { Tip(S("d_now_close")) { IconButton(Glyph.Collapse, onClick = { Now.open = false }, color = C.Text, size = 20.dp, box = 38.dp) } }
    }
}

/** Обложка. В колонке её низ тает; раскрытая слегка поворачивается к курсору. Смена трека: старая уезжает, новая выходит. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun NowArt(app: AppState, playing: SongItem?, w: Dp, h: Dp, e: Float) {
    // Пока обложка выбранного трека летит, здесь остаётся прежняя.
    val kept = remember { arrayOf(playing) }
    val held = Flight.flying
    val song = if (held) kept[0] else playing.also { kept[0] = it }
    val corner = with(androidx.compose.ui.platform.LocalDensity.current) { (16.dp * e).toPx() }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { Flight.panel = null } }
    var tx by remember { mutableFloatStateOf(0f) }
    var ty by remember { mutableFloatStateOf(0f) }
    val soft = spring<Float>(Spring.DampingRatioNoBouncy, 380f)
    val rx by animateFloatAsState(tx, soft)
    val ry by animateFloatAsState(ty, soft)
    var last by remember { mutableIntStateOf(app.player.index) }
    val dir = if (app.player.index >= last) 1 else -1
    LaunchedEffect(app.player.index) { last = app.player.index }
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp * e)
    // Пауза, как на телефоне: обложка чуть отходит и гаснет.
    val rest by animateFloatAsState(if (app.player.playing || app.player.loading || song == null) 0f else 1f, tween(Motion.ms(360), easing = EaseOut))
    val viz = SpectrumCapture.available && app.st.playerArt == PlayerArt.VISUALIZER && song != null
    val dim by animateFloatAsState(if (viz) 0.28f else 1f, tween(Motion.ms(220), easing = EaseOut))
    Tip(if (Now.open || song == null) null else S("d_now_open")) {
        Box(
            Modifier.width(w).height(h).onPlaced { Flight.panel = Flight.Goal(it, corner, 1f - e) }
                .onPointerEvent(PointerEventType.Move) {
                    if (!Motion.full) return@onPointerEvent
                    val c = it.changes.first().position
                    tx = (c.x / size.width - 0.5f) * 8f
                    ty = -(c.y / size.height - 0.5f) * 8f
                }.onPointerEvent(PointerEventType.Exit) { tx = 0f; ty = 0f }
                .graphicsLayer {
                    rotationY = rx * e; rotationX = ry * e; cameraDistance = 14f * density
                    alpha = 1f - 0.28f * rest
                    scaleX = 1f + (0.03f - 0.06f * e) * rest; scaleY = scaleX
                    compositingStrategy = if (e < 1f) androidx.compose.ui.graphics.CompositingStrategy.Offscreen else androidx.compose.ui.graphics.CompositingStrategy.Auto
                }
                .then(if (e == 1f) Modifier.shadow(22.dp, shape) else Modifier)
                .clip(shape)
                .drawWithContent {
                    drawContent()
                    meltBottom(1f - e)
                }
                .clickable(interactionSource = source, indication = null, enabled = song != null) { Now.open = !Now.open }.testTag("now-art"),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                song?.id to song?.thumbnailUrl,
                transitionSpec = {
                    if (!Motion.full || targetState.first == Flight.songId) ContentTransform(EnterTransition.None, ExitTransition.None)
                    else (slideInHorizontally(tween(220, easing = EaseOut)) { it * dir }) togetherWith (slideOutHorizontally(tween(220, easing = EaseOut)) { -it / 3 * dir } + fadeOut(tween(220)))
                },
                label = "art",
            ) { (_, url) ->
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = dim * (if (held) 1f - Flight.progress else 1f) }, contentAlignment = Alignment.Center) {
                    val model = sizedThumb(url, 900)
                    if (model != null) AsyncImage(smoothImage(model), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
                    else Icon(Glyph.Wave, C.Text.copy(alpha = 0.25f), h / 5)
                }
            }
            if (viz) Visualizer(app.st.visualizerStyle, app.player.playing, app.st.visualizerSensitivity, app.st.visualizerFps, Modifier.fillMaxSize().padding(top = 14.dp, bottom = 14.dp + h * 0.18f * (1f - e)))
        }
    }
}

@Composable
private fun NowTitle(app: AppState, song: SongItem?, e: Float) {
    val p = app.player
    if (song == null) {
        Txt(p.error ?: S("d_now_empty"), size = 20, maxLines = 2)
        Txt(S("d_now_empty_hint"), size = 13, color = C.Text.copy(alpha = 0.62f), maxLines = 3, modifier = Modifier.padding(top = 6.dp))
        return
    }
    // Смена трека: название въезжает справа и проявляется.
    val swap = remember { androidx.compose.animation.core.Animatable(1f) }
    val named = remember { arrayOf(song.id) }
    LaunchedEffect(song.id) {
        if (named[0] == song.id) return@LaunchedEffect
        named[0] = song.id
        if (Motion.full) { swap.snapTo(0f); swap.animateTo(1f, tween(360, easing = EaseOut)) }
    }
    RowCenter(Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f).graphicsLayer { alpha = 0.2f + 0.8f * swap.value; translationX = (1f - swap.value) * 18.dp.toPx() }) {
            Txt(song.title, size = (21 + 9 * e).roundToInt(), maxLines = if (e > 0.5f) 2 else 1)
            ArtistText(app, song, (15 + 2 * e).roundToInt(), Modifier.padding(top = 2.dp), override = p.error ?: if (p.loading) S("d_loading") else null)
        }
        val liked = song.id in app.likedIds
        Gap(w = 6)
        Tip(S(if (liked) "d_menu_unlike" else "d_menu_like")) {
            LikeButton(liked, { app.toggleLike(song) }, C.Text.copy(alpha = 0.62f))
        }
    }
}

/** Имя исполнителя: под мышью подчёркивается, клик открывает его страницу. */
@Composable
fun ArtistText(app: AppState, song: SongItem, size: Int, modifier: Modifier = Modifier, override: String? = null) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val link = song.artistId != null && override == null
    Txt(
        override ?: song.artist, size = size, color = if (hovered && link) C.Text else C.Text.copy(alpha = 0.62f), weight = FontWeight.Medium,
        modifier = modifier.then(
            if (link) Modifier.hoverable(source).drawBehind { if (hovered) drawRect(C.Text, Offset(0f, this.size.height - 1.dp.toPx()), Size(this.size.width, 1.dp.toPx())) }
                .clickable(interactionSource = source, indication = null) { app.open(Screen.Artist(song.artistId!!, song.artist, null)) }
            else Modifier,
        ),
    )
}

/** Перемотка: под мышью линия толще и видно время, куда попадёшь. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SeekLine(app: AppState, times: Boolean = true) {
    val p = app.player
    var hover by remember { mutableFloatStateOf(-1f) }
    var drag by remember { mutableFloatStateOf(-1f) }
    var width by remember { mutableIntStateOf(1) }
    val thick by animateDpAsState(if (hover >= 0 || drag >= 0) 9.dp else 6.dp, tween(Motion.ms(110)))
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(18.dp).testTag("seek").onSizeChanged { width = it.width.coerceAtLeast(1) }
                .onPointerEvent(PointerEventType.Move) { hover = (it.changes.first().position.x / size.width).coerceIn(0f, 1f) }
                .onPointerEvent(PointerEventType.Exit) { hover = -1f }
                .pointerInput(Unit) { detectTapGestures { p.seekFraction((it.x / size.width).toDouble().coerceIn(0.0, 1.0)) } }
                .pointerInput(Unit) {
                    detectDragGestures(onDragEnd = { if (drag >= 0) p.seekFraction(drag.toDouble()); drag = -1f }, onDragCancel = { drag = -1f }) { c, _ -> drag = (c.position.x / size.width).coerceIn(0f, 1f) }
                }.drawBehind {
                    val f = if (drag >= 0) drag else if (p.duration > 0) (p.position / p.duration).coerceIn(0.0, 1.0).toFloat() else 0f
                    val h = thick.toPx()
                    val y = (size.height - h) / 2
                    val r = CornerRadius(h / 2)
                    drawRoundRect(C.Text.copy(alpha = 0.2f), Offset(0f, y), Size(size.width, h), r)
                    if (hover >= 0) drawRoundRect(C.Text.copy(alpha = 0.16f), Offset(0f, y), Size(size.width * hover, h), r)
                    drawRoundRect(C.Text.copy(alpha = 0.92f), Offset(0f, y), Size((size.width * f).coerceAtLeast(if (f > 0) h else 0f), h), r)
                },
        ) {
            val show = if (drag >= 0) drag else hover
            if (show >= 0 && p.duration > 0) {
                Box(Modifier.offset { IntOffset((show * width).roundToInt() - 22.dp.roundToPx(), -24.dp.roundToPx()) }.background(C.Text, RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 3.dp)) {
                    Txt(fmtTime(show * p.duration), size = 12, color = C.Background)
                }
            }
        }
        if (times) RowCenter(Modifier.fillMaxWidth()) {
            Txt(fmtTime(p.position), size = 12, color = C.Text.copy(alpha = 0.62f), modifier = Modifier.weight(1f))
            Txt(if (p.duration > 0) "-" + fmtTime((p.duration - p.position).coerceAtLeast(0.0)) else p.current?.durationText.orEmpty(), size = 12, color = C.Text.copy(alpha = 0.62f))
        }
    }
}

@Composable
private fun NowControls(app: AppState) {
    val p = app.player
    // Перемешать, повтор и «без конца» живут над очередью (QueueChips): здесь только три кнопки, как на телефоне.
    RowCenter(Modifier.fillMaxWidth()) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            SkipButton(false, 54.dp, p::previous)
            Gap(w = 6)
            PlayButton(app, 66.dp)
            Gap(w = 6)
            SkipButton(true, 54.dp) { p.nextClick() }
        }
    }
}

@Composable
private fun NowTools(app: AppState) {
    val p = app.player
    val song = p.current
    val menu = if (song != null) rowMenu(app, song, null) { p.toggle() } else null
    RowCenter(Modifier.fillMaxWidth()) {
        IconButton(Glyph.Volume, onClick = p::toggleMute, color = if (p.muted) C.Danger else C.Text.copy(alpha = 0.62f), size = 18.dp, box = 34.dp)
        LevelLine(p.volume, p::changeVolume, Modifier.weight(1f))
        Gap(w = 8)
        VisualizerButton(app)
        SleepButton(app)
        if (menu != null) MenuButton(Glyph.Plus, tip = S("d_to_playlist")) { app.editablePlaylists.map { pl -> androidx.compose.foundation.ContextMenuItem(pl.name) { app.addToPlaylist(pl.id, song!!) } } }
        if (menu != null) MenuButton(Glyph.More, tip = S("d_more")) { menu(false).drop(1).filterNot { it.label.startsWith("+ ") } }
    }
}

/** Визуализатор поверх обложки: первое нажатие включает, меню меняет вид. */
@Composable
private fun VisualizerButton(app: AppState) {
    if (!SpectrumCapture.available) return
    val on = app.st.playerArt == PlayerArt.VISUALIZER
    val off = S("d_viz_off")
    val names = VisualizerStyle.of(UiStyle.ALMOST).associateWith { Sn(it.key) }
    MenuButton(Glyph.Wave, color = if (on) C.Text else C.Text.copy(alpha = 0.62f), tip = S("d_art_visualizer")) {
        buildList {
            names.forEach { (v, label) -> add(androidx.compose.foundation.ContextMenuItem(label) { app.setSt { it.copy(playerArt = PlayerArt.VISUALIZER, visualizerStyle = v) } }) }
            if (on) add(androidx.compose.foundation.ContextMenuItem(off) { app.setSt { it.copy(playerArt = PlayerArt.COVER) } })
        }
    }
}

@Composable
private fun SleepButton(app: AppState) {
    val p = app.player
    val active = p.sleepRemaining != null || p.sleepAfterTrack
    val off = S("player_sleep_off")
    val track = S("player_sleep_track")
    val names = listOf(15, 30, 45, 60).associateWith { S("settings_sleep_minutes", it) }
    MenuButton(Glyph.Timer, color = if (active) C.Blue else C.Text.copy(alpha = 0.62f), tip = p.sleepRemaining?.let { fmtTime(it.toDouble()) } ?: S("player_sleep_title")) {
        buildList {
            if (active) add(androidx.compose.foundation.ContextMenuItem(off) { p.cancelSleep() })
            names.forEach { (m, label) -> add(androidx.compose.foundation.ContextMenuItem(label) { p.startSleep(m) }) }
            add(androidx.compose.foundation.ContextMenuItem(track) { p.sleepUntilTrackEnds() })
        }
    }
}

/** Громкость: клик, перетаскивание и колесо мыши. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LevelLine(value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val now = androidx.compose.runtime.rememberUpdatedState(value)
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(
        modifier.height(28.dp).hoverable(source)
            .onPointerEvent(PointerEventType.Scroll) { onChange((now.value - it.changes.first().scrollDelta.y.let { d -> if (d > 0) 4 else -4 }).coerceIn(0, 100)) }
            .pointerInput(Unit) { detectTapGestures { onChange((it.x / size.width * 100).roundToInt().coerceIn(0, 100)) } }
            .pointerInput(Unit) { detectDragGestures { c, _ -> onChange((c.position.x / size.width * 100).roundToInt().coerceIn(0, 100)) } }
            .drawBehind {
                val h = (if (hovered) 6.dp else 4.dp).toPx()
                val y = (size.height - h) / 2
                drawRoundRect(C.Text.copy(alpha = 0.2f), Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
                drawRoundRect(C.Text.copy(alpha = if (hovered) 1f else 0.6f), Offset(0f, y), Size(size.width * value / 100f, h), CornerRadius(h / 2))
            },
    )
}

@Composable
private fun NowTabs(tabs: List<NowTab>) {
    FlowTabs(tabs.map { if (it == NowTab.LYRICS) S("d_lyrics") else Sn(it.key) }, tabs.indexOf(Now.tab).coerceAtLeast(0)) { Now.tab = tabs[it] }
}

@Composable
private fun NowLower(app: AppState) {
    val tab = if (Now.tab == NowTab.LYRICS) NowTab.LYRICS else NowTab.QUEUE
    Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 8.dp, top = 10.dp)) {
        NowTabs(listOf(NowTab.QUEUE, NowTab.LYRICS))
        TabBody(tab, Modifier.weight(1f).fillMaxWidth()) { if (it == NowTab.LYRICS) LyricsPane(app, 0.62f) else DeskQueue(app) }
    }
}

@Composable
private fun NowWide(app: AppState) {
    Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 32.dp, top = 24.dp)) {
        NowTabs(NowTab.entries)
        Gap(h = 6)
        TabBody(Now.tab, Modifier.weight(1f).fillMaxWidth()) { tab ->
            when (tab) {
                NowTab.QUEUE -> DeskQueue(app)
                NowTab.LYRICS -> LyricsPane(app)
                NowTab.SIMILAR -> SimilarPane(app)
                NowTab.SOUND -> SoundPane(app)
            }
        }
    }
}

/** Очередь: сейчас, дальше. Перестановка за ручку, сюда же можно бросить трек из таблицы. */
@Composable
fun DeskQueue(app: AppState) {
    val p = app.player
    val state = rememberLazyListState()
    val now = p.index
    LaunchedEffect(now) { state.scrollToItem(0) }
    val drop = Drag.over == Drag.QUEUE
    Box(Modifier.fillMaxSize().dropTarget(Drag.QUEUE).clip(RoundedCornerShape(12.dp)).background(if (drop) C.Blue.copy(alpha = 0.18f) else Color.Transparent)) {
        if (p.queue.isEmpty()) { Empty(S("d_queue_empty")); return@Box }
        val from = now.coerceAtLeast(0)
        fun keyOf(i: Int) = p.queue.getOrNull(i)?.let { s -> "${s.id}#${p.queue.take(i).count { it.id == s.id }}" } ?: "gone#$i"
        val border = (from + 1..p.queue.lastIndex).firstOrNull { p.queue[it].id in p.similar }
        Column(Modifier.fillMaxSize()) {
        QueueChips(app)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(end = 10.dp), state = state) {
            items((from until (border ?: p.queue.size)).toList(), key = { keyOf(it) }) { i ->
                Box(if (Motion.full) Modifier.animateItem(tween(140), tween(260, easing = EaseOut), tween(100)) else Modifier) { DeskQueueRow(app, i, keyOf(i), state, i == now) }
            }
            if (border != null) {
                item(key = "similar") {
                    Txt(S("d_queue_similar"), size = 14, weight = FontWeight.Bold, color = C.Text.copy(alpha = 0.62f), modifier = Modifier.animateItem().padding(start = 6.dp, top = 16.dp, bottom = 6.dp))
                }
                items((border..p.queue.lastIndex).toList(), key = { keyOf(it) }) { i ->
                    Box(if (Motion.full) Modifier.animateItem(tween(140), tween(260, easing = EaseOut), tween(100)) else Modifier) { DeskQueueRow(app, i, keyOf(i), state, i == now) }
                }
            }
            item(key = "tail") {
                if (from == p.queue.lastIndex) Txt(S("d_now_last"), color = C.Text.copy(alpha = 0.62f), size = 13, maxLines = 3, modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp))
                Gap(h = 16)
            }
        }
        }
        VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(top = 82.dp))
    }
}

@Composable
private fun DeskQueueRow(app: AppState, i: Int, key: String, state: androidx.compose.foundation.lazy.LazyListState, current: Boolean) {
    val p = app.player
    val song = p.queue.getOrNull(i) ?: return
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    RowCenter(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (hovered) C.Text.copy(alpha = 0.07f) else Color.Transparent).hoverable(source)
            .clickable(interactionSource = source, indication = null) { if (current) p.toggle() else p.jump(i) }.padding(horizontal = 6.dp, vertical = 5.dp),
    ) {
        Cover(song.thumbnailUrl, 38.dp)
        Gap(w = 10)
        Column(Modifier.weight(1f)) {
            Txt(song.title, size = 14, weight = FontWeight.Medium, color = if (current) C.Blue else C.Text)
            Txt(song.artist, size = 12, color = C.Text.copy(alpha = 0.62f))
        }
        if (current) PlayingDots(p.playing)
        else {
            if (hovered) IconButton(Glyph.Close, onClick = { p.removeFromQueue(i) }, color = C.Text.copy(alpha = 0.62f), size = 13.dp, box = 28.dp)
            Box(Modifier.graphicsLayer { alpha = if (hovered) 1f else 0f }) { DragHandle(i, key, p, state) }
        }
    }
}

/** Узкое окно: колонке нет места, плеер строкой внизу. Клик раскрывает его на всё окно. */
@Composable
internal fun NowStrip(app: AppState, modifier: Modifier) {
    val p = app.player
    val song = p.current
    Column(modifier.fillMaxWidth().padding(8.dp).height(70.dp).matte(RoundedCornerShape(14.dp), solid = true).padding(horizontal = 12.dp)) {
        SeekLine(app, times = false)
        RowCenter(Modifier.fillMaxWidth().weight(1f)) {
            val corner = with(androidx.compose.ui.platform.LocalDensity.current) { Look.cover.toPx() }
            androidx.compose.runtime.DisposableEffect(Unit) { onDispose { Flight.strip = null } }
            Cover(song?.thumbnailUrl, 42.dp, Modifier.onPlaced { Flight.strip = Flight.Goal(it, corner, 0f) }.graphicsLayer { alpha = if (Flight.flying) 0f else 1f }.clickable { Now.open = true })
            Gap(w = 12)
            Column(Modifier.weight(1f).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { Now.open = true }) {
                Txt(song?.title ?: S("d_now_empty"), size = 14, weight = FontWeight.Medium)
                if (song != null) Txt(song.artist, size = 12, color = C.Text.copy(alpha = 0.62f))
            }
            SkipButton(false, 42.dp, p::previous)
            PlayButton(app, 48.dp)
            SkipButton(true, 42.dp) { p.nextClick() }
            Gap(w = 10)
            LevelLine(p.volume, p::changeVolume, Modifier.width(90.dp))
        }
    }
}
