package com.texfi.w0y.desktop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.DefaultContextMenuRepresentation
import androidx.compose.foundation.LocalContextMenuRepresentation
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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.isForwardPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.desktop.i18n.S
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/*
 * Окно ПК. Три части, и ни одна не пришла с телефона:
 *  • слева медиатека и плейлисты, на них можно бросать треки мышью;
 *  • в середине таблицы и страницы, сверху «Назад», «Вперёд» и общий поиск;
 *  • справа колонка «Сейчас играет»: обложка, управление, очередь и текст. По клику на обложку она
 *    растёт на всё окно. В узком окне колонка сворачивается в строку внизу.
 */

enum class NowTab(val key: String) { QUEUE("player_queue"), LYRICS("player_lyrics"), SIMILAR("d_tab_similar"), SOUND("player_sound") }

/** Колонка «Сейчас играет»: раскрыта ли на всё окно и что показывает снизу. */
object Now {
    var open by mutableStateOf(false)
    var tab by mutableStateOf(NowTab.QUEUE)
}

/** Перетаскивание треков мышью: что тащат, где курсор и куда можно бросить. */
object Drag {
    var songs by mutableStateOf<List<SongItem>>(emptyList())
    var at by mutableStateOf(Offset.Zero)
    val targets = mutableStateMapOf<String, Rect>()
    val on: Boolean get() = songs.isNotEmpty()
    val over: String? get() = if (on) targets.entries.firstOrNull { it.value.contains(at) }?.key else null

    fun drop(app: AppState) {
        val target = over
        val list = songs
        songs = emptyList()
        when {
            target == null -> Unit
            target == QUEUE -> list.forEach { app.player.enqueue(it, next = false) }
            target == LIKED -> list.filter { it.id !in app.likedIds }.forEach(app::toggleLike)
            else -> list.forEach { app.addToPlaylist(target, it) }
        }
    }

    const val QUEUE = "@queue"
    const val LIKED = "@liked"
}

/** Сюда можно бросить трек. */
fun Modifier.dropTarget(id: String): Modifier = onGloballyPositioned { Drag.targets[id] = it.boundsInRoot() }

private val SIDE = 228.dp
private val SIDE_SMALL = 68.dp
private val TOP = 60.dp
private val STRIP = 86.dp

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AlmostShell(app: AppState) {
    val menuLook = DefaultContextMenuRepresentation(backgroundColor = C.SurfaceHigh, textColor = C.Text, itemHoverColor = C.Border)
    val bar = androidx.compose.foundation.ScrollbarStyle(
        minimalHeight = 40.dp, thickness = 7.dp, shape = CircleShape, hoverDurationMillis = 120,
        unhoverColor = C.Text.copy(alpha = 0.13f), hoverColor = C.Text.copy(alpha = 0.38f),
    )
    CompositionLocalProvider(LocalContextMenuRepresentation provides menuLook, androidx.compose.foundation.LocalScrollbarStyle provides bar) {
        BoxWithConstraints(
            Modifier.fillMaxSize().onPointerEvent(PointerEventType.Press, androidx.compose.ui.input.pointer.PointerEventPass.Initial) { Flight.press = it.changes.first().position }.onPointerEvent(PointerEventType.Press) {
                // Боковые кнопки мыши: назад и вперёд.
                if (it.buttons.isBackPressed) app.back() else if (it.buttons.isForwardPressed) app.forward()
            },
        ) {
            val full = maxWidth
            val column = full >= 960.dp
            val small = full < 1180.dp || app.st.sidebarHidden
            val side = if (small) SIDE_SMALL else SIDE
            val now = app.st.nowWidth.dp.coerceIn(300.dp, minOf(460.dp, full * 0.36f))
            val open by animateFloatAsState(if (Now.open) 1f else 0f, tween(Motion.ms(240), easing = EaseOut))
            Row(Modifier.fillMaxSize().padding(end = if (column) now else 0.dp, bottom = if (column) 0.dp else STRIP)) {
                Side(app, side, small)
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    TopLine(app)
                    Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) { Pages(app) }
                }
            }
            if (column) {
                NowPanel(app, Modifier.align(Alignment.CenterEnd).width(lerp(now, full, open)).fillMaxHeight(), now, full, maxHeight, open)
                if (open == 0f) WidthHandle(app, Modifier.align(Alignment.CenterEnd).offset(x = -now + 4.dp), now)
            } else {
                NowStrip(app, Modifier.align(Alignment.BottomCenter))
                AnimatedVisibility(
                    visible = Now.open,
                    enter = slideInVertically(tween(Motion.ms(240), easing = EaseOut)) { it } + fadeIn(tween(Motion.ms(120))),
                    exit = slideOutVertically(tween(Motion.ms(200), easing = EaseOut)) { it } + fadeOut(tween(Motion.ms(200))),
                ) { NowPanel(app, Modifier.fillMaxSize(), full, full, this@BoxWithConstraints.maxHeight, 1f) }
            }
            FlightLayer()
            DragGhost()
        }
    }
}

/** Ширину колонки плеера можно менять мышью. */
@Composable
private fun WidthHandle(app: AppState, modifier: Modifier, now: Dp) {
    val density = LocalDensity.current
    val current = rememberUpdatedState(now)
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(
        modifier.width(8.dp).fillMaxHeight().hoverable(source)
            .pointerHoverIcon(PointerIcon(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.W_RESIZE_CURSOR)))
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    val next = current.value - with(density) { drag.x.toDp() }
                    app.setSt { it.copy(nowWidth = next.value.roundToInt().coerceIn(300, 460)) }
                }
            }.drawBehind { if (hovered) drawRect(C.Border, Offset(size.width / 2 - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height)) },
    )
}

@Composable
private fun DragGhost() {
    val list = Drag.songs
    if (list.isEmpty()) return
    val target = Drag.over
    Box(Modifier.offset { IntOffset(Drag.at.x.roundToInt() + 14, Drag.at.y.roundToInt() + 10) }.shadow(8.dp, RoundedCornerShape(10.dp)).background(if (target != null) C.Blue else C.SurfaceHigh, RoundedCornerShape(10.dp)).padding(6.dp)) {
        RowCenter {
            Cover(list.first().thumbnailUrl, 30.dp)
            Gap(w = 10)
            Txt(if (list.size == 1) list.first().title else tracks(list.size), size = 13, weight = FontWeight.Medium, color = if (target != null) C.OnAccent else C.Text, modifier = Modifier.widthIn(max = 200.dp).padding(end = 8.dp))
        }
    }
}

// ---- страницы

@Composable
private fun Pages(app: AppState) {
    AnimatedContent(
        app.screen,
        transitionSpec = {
            if (Motion.off) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            else (fadeIn(tween(Motion.ms(130))) + slideInVertically(tween(Motion.ms(160), easing = EaseOut)) { 14 }) togetherWith fadeOut(tween(Motion.ms(70)))
        },
        label = "pages",
    ) { s ->
        when (s) {
            Screen.Home -> DeskHome(app)
            Screen.Search -> DeskSearch(app)
            Screen.Library -> DeskLibrary(app)
            Screen.Liked -> DeskLiked(app)
            Screen.History -> DeskHistory(app)
            Screen.Downloaded -> DeskDownloads(app)
            is Screen.Album -> DeskAlbum(app, s)
            is Screen.Remote -> DeskRemote(app, s)
            is Screen.Artist -> DeskArtist(app, s)
            is Screen.Local -> DeskPlaylist(app, s)
            Screen.LocalFiles -> LocalFilesScreen(app)
            Screen.Settings -> SettingsScreen(app)
            Screen.Stats -> StatsScreen(app)
            Screen.Taste -> TasteScreen(app)
            Screen.Queue, Screen.Player -> Unit
        }
    }
}

// ---- слева: медиатека и плейлисты

@Composable
private fun Side(app: AppState, width: Dp, small: Boolean) {
    var naming by remember { mutableStateOf(false) }
    Column(Modifier.width(width).fillMaxHeight().padding(horizontal = 10.dp).padding(top = if (Platform.isMac) 34.dp else 0.dp)) {
        Box(Modifier.height(TOP).padding(start = if (small) 4.dp else 12.dp), contentAlignment = Alignment.CenterStart) {
            RowCenter {
                Txt("w0", size = if (small) 20 else 26)
                Txt("y", size = if (small) 20 else 26, color = C.Text.copy(alpha = 0.42f))
            }
        }
        SideItem(S("d_home"), Glyph.Home, app.screen == Screen.Home, small) { app.tab(Screen.Home) }
        SideItem(S("d_library"), Glyph.Library, app.screen == Screen.Library, small) { app.tab(Screen.Library) }
        SideItem(Sn("library_likes"), Glyph.HeartOff, app.screen == Screen.Liked, small, app.lib.liked.size, Modifier.dropTarget(Drag.LIKED), Drag.over == Drag.LIKED) { app.tab(Screen.Liked) }
        SideItem(Sn("library_downloaded"), Glyph.Download, app.screen == Screen.Downloaded, small, app.lib.downloads.size, busy = app.downloads.progress.size) { app.tab(Screen.Downloaded) }
        SideItem(Sn("library_history"), Glyph.Timer, app.screen == Screen.History, small) { app.tab(Screen.History) }
        if (app.lib.localFiles.isNotEmpty() || !small) SideItem(Sn("lm_card"), Glyph.Note, app.screen == Screen.LocalFiles, small, app.lib.localFiles.size) { app.tab(Screen.LocalFiles) }
        Gap(h = 14)
        if (!small) {
            RowCenter(Modifier.fillMaxWidth().padding(start = 12.dp)) {
                Txt(Sn("library_playlists"), color = C.Muted, size = 13, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
                IconButton(Glyph.Plus, onClick = { naming = true }, color = C.Muted, size = 16.dp, box = 30.dp)
            }
            if (naming) NewPlaylistField(app) { naming = false }
        }
        Box(Modifier.weight(1f)) {
            val state = rememberLazyListState()
            LazyColumn(Modifier.fillMaxSize(), state = state) {
                items(app.lib.playlists, key = { it.id }) { pl -> SidePlaylist(app, pl, small) }
            }
        }
        if (app.signedIn) {
            SideAccount(app, small)
        } else {
            SideItem(Sn("d_sign_in"), Glyph.Artist, false, small) { app.tab(Screen.Library) }
        }
        SideItem(Sn("settings_title"), Glyph.Gear, app.screen == Screen.Settings, small) { app.tab(Screen.Settings) }
        Gap(h = 10)
    }
}

/** Короткая черта под выбранным: вырастает слева за 140 мс. */
@Composable
fun Modifier.activeLine(on: Boolean): Modifier {
    val k by animateFloatAsState(if (on) 1f else 0f, tween(Motion.ms(140), easing = EaseOut))
    return drawBehind { if (k > 0f) drawRoundRect(C.Blue, Offset(0f, size.height + 2.dp.toPx()), Size(size.width * k, 2.dp.toPx()), CornerRadius(1.dp.toPx())) }
}

@Composable
private fun SideItem(label: String, glyph: Glyph, active: Boolean, small: Boolean, count: Int = 0, modifier: Modifier = Modifier, drop: Boolean = false, busy: Int = 0, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Tip(if (small) label else null) {
        RowCenter(
            modifier.fillMaxWidth().padding(vertical = 1.dp).clip(RoundedCornerShape(10.dp))
                .background(if (drop) C.Blue else if (hovered) C.Text.copy(alpha = 0.06f) else Color.Transparent)
                .hoverable(source).clickable(interactionSource = source, indication = null, onClick = onClick).height(38.dp).padding(horizontal = 12.dp),
        ) {
            // Выбранный значок подпрыгивает на пружине, как в нижней панели телефона.
            val pop by animateFloatAsState(if (active) 1f else 0f, if (Motion.full) androidx.compose.animation.core.spring(0.38f, 520f) else tween(0))
            Box(Modifier.graphicsLayer { scaleX = 1f + 0.12f * pop; scaleY = scaleX }) { Icon(glyph, if (drop) C.OnAccent else if (active) C.Text else C.Muted, 19.dp) }
            if (!small) {
                Gap(w = 12)
                Box(Modifier.weight(1f)) { Txt(label, size = 15, weight = if (active) FontWeight.SemiBold else FontWeight.Medium, color = if (drop) C.OnAccent else if (active || hovered) C.Text else C.Muted, modifier = Modifier.activeLine(active && !drop)) }
                if (busy > 0) Txt("$busy", size = 12, color = C.Blue) else if (count > 0) Txt("$count", size = 12, color = C.Muted.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun SidePlaylist(app: AppState, pl: StoredPlaylist, small: Boolean) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val active = (app.screen as? Screen.Local)?.id == pl.id
    val drop = pl.editable && Drag.over == pl.id
    if (pl.editable) DisposableEffect(pl.id) { onDispose { Drag.targets.remove(pl.id) } }
    Tip(if (small) pl.name else null) {
        RowCenter(
            (if (pl.editable) Modifier.dropTarget(pl.id) else Modifier).fillMaxWidth().padding(vertical = 1.dp).clip(RoundedCornerShape(10.dp))
                .background(if (drop) C.Blue else if (hovered) C.Text.copy(alpha = 0.06f) else Color.Transparent)
                .graphicsLayer { alpha = if (Drag.on && !pl.editable) 0.4f else 1f }
                .hoverable(source).clickable(interactionSource = source, indication = null) { app.tab(Screen.Local(pl.id)) }.height(44.dp).padding(horizontal = 8.dp),
        ) {
            PlaylistTile(pl, 32.dp)
            if (!small) {
                Gap(w = 10)
                Box(Modifier.weight(1f)) { Txt(pl.name, size = 14, weight = if (active) FontWeight.SemiBold else FontWeight.Medium, color = if (drop) C.OnAccent else if (active || hovered) C.Text else C.Muted, modifier = Modifier.activeLine(active && !drop)) }
            }
        }
    }
}

@Composable
private fun SideAccount(app: AppState, small: Boolean) {
    val source = remember { MutableInteractionSource() }
    RowCenter(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(hoverBackground(source)).hoverable(source)
            .clickable(interactionSource = source, indication = null) { app.tab(Screen.Library) }.height(42.dp).padding(horizontal = 10.dp),
    ) {
        Cover(app.lib.accountAvatar, 24.dp, circle = true)
        if (!small) {
            Gap(w = 10)
            Txt(if (app.sync.running) S("library_syncing") else app.lib.accountName ?: S("library_signed_in"), size = 13, weight = FontWeight.Medium, color = C.Muted, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun NewPlaylistField(app: AppState, onDone: () -> Unit) {
    var value by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(C.Surface, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (value.isEmpty()) Txt(S("library_playlist_name"), color = C.Muted, size = 14)
        BasicTextField(
            value, { value = it }, singleLine = true, textStyle = fieldStyle(), cursorBrush = SolidColor(C.Blue),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).textFieldFocus().onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (it.key) {
                    Key.Enter, Key.NumPadEnter -> { app.createPlaylist(value); onDone(); true }
                    Key.Escape -> { onDone(); true }
                    else -> false
                }
            },
        )
    }
}

@Composable
internal fun fieldStyle(size: Int = 14) = TextStyle(color = C.Text, fontSize = size.sp, fontFamily = Geologica, fontWeight = FontWeight.Medium)

// ---- сверху: назад, вперёд, поиск

@Composable
private fun TopLine(app: AppState) {
    val model = app.searchModel
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(-1) }
    LaunchedEffect(Actions.searchFocusTick) { if (Actions.searchFocusTick > 0) runCatching { focus.requestFocus() } }
    LaunchedEffect(model.query, model.filter, model.retryTick) {
        picked = -1
        if (model.query.isBlank()) { model.run(); return@LaunchedEffect }
        if (!model.immediate) delay(SEARCH_DEBOUNCE_MS)
        model.immediate = false
        if (app.screen != Screen.Search && focused) app.open(Screen.Search)
        model.run()
    }
    val suggestions by produceState<List<String>>(emptyList(), model.query, app.st.searchSuggestions) {
        val q = model.query.trim()
        value = emptyList()
        if (app.st.searchSuggestions && q.length >= 2) {
            delay(SUGGEST_DEBOUNCE_MS)
            value = runCatching { app.yt.suggestions(q) }.getOrDefault(emptyList()).take(7)
        }
    }
    val history = if (model.query.isBlank()) app.lib.searchHistory.take(7) else emptyList()
    val tips = if (model.query.isBlank()) history else if (model.query.trim() != model.searched) suggestions else emptyList()
    fun go(q: String) { model.submit(q); if (app.screen != Screen.Search) app.open(Screen.Search); focusManager.clearFocus() }
    RowCenter(Modifier.fillMaxWidth().height(TOP).padding(start = 18.dp, end = 24.dp)) {
        IconButton(Glyph.ChevronLeft, onClick = app::back, color = if (app.stack.size > 1) C.Text else C.Muted.copy(alpha = 0.4f), size = 20.dp)
        IconButton(Glyph.ChevronRight, onClick = app::forward, color = if (app.ahead.isNotEmpty()) C.Text else C.Muted.copy(alpha = 0.4f), size = 20.dp)
        Gap(w = 12)
        Box(Modifier.weight(1f, fill = false).widthIn(max = 520.dp)) {
            RowCenter(Modifier.fillMaxWidth().height(40.dp).matte(CircleShape, on = focused).padding(horizontal = 15.dp)) {
                Icon(Glyph.Search, C.Muted, 17.dp)
                Gap(w = 10)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (model.query.isEmpty()) Txt(S("d_search_hint"), color = C.Muted, size = 14)
                    BasicTextField(
                        model.query, { model.query = it }, singleLine = true, textStyle = fieldStyle(), cursorBrush = SolidColor(C.Blue),
                        modifier = Modifier.fillMaxWidth().testTag("desk-search").focusRequester(focus).textFieldFocus().onFocusChanged { focused = it.isFocused }
                            .onPreviewKeyEvent {
                                if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (it.key) {
                                    Key.Enter, Key.NumPadEnter -> { go(tips.getOrNull(picked) ?: model.query); true }
                                    Key.DirectionDown -> { picked = (picked + 1).coerceAtMost(tips.lastIndex); true }
                                    Key.DirectionUp -> { picked = (picked - 1).coerceAtLeast(-1); true }
                                    Key.Escape -> { if (model.query.isNotEmpty()) model.clear() else focusManager.clearFocus(); true }
                                    else -> false
                                }
                            },
                    )
                }
                if (model.query.isNotEmpty()) IconButton(Glyph.Close, onClick = { model.clear() }, color = C.Muted, size = 13.dp, box = 26.dp)
                else if (!focused) Txt(if (Platform.isMac) "⌘K" else "Ctrl K", color = C.Muted.copy(alpha = 0.7f), size = 12)
            }
            if (focused && tips.isNotEmpty()) {
                Popup(alignment = Alignment.TopStart, offset = with(LocalDensity.current) { IntOffset(0, 44.dp.roundToPx()) }) {
                    Column(Modifier.width(420.dp).shadow(12.dp, RoundedCornerShape(14.dp)).matte(RoundedCornerShape(14.dp), on = true, solid = true).padding(6.dp)) {
                        tips.forEachIndexed { i, tip ->
                            MenuLine(tip, if (model.query.isBlank()) Glyph.Timer else Glyph.Search, active = i == picked) { go(tip) }
                        }
                    }
                }
            }
        }
        Box(Modifier.weight(1f))
        if (app.updater.bannerVisible) PixelButton(S("update_btn_update"), onClick = { app.updater.update() }, primary = false)
    }
}

// ---- меню и подсказки

@Composable
fun MenuLine(text: String, glyph: Glyph? = null, active: Boolean = false, color: Color = C.Text, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    RowCenter(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(if (hovered || active) C.Text.copy(alpha = 0.09f) else Color.Transparent).hoverable(source)
            .clickable(interactionSource = source, indication = null, onClick = onClick).height(36.dp).padding(horizontal = 10.dp),
    ) {
        if (glyph != null) { Icon(glyph, C.Muted, 16.dp); Gap(w = 10) }
        Txt(text, size = 14, color = color, weight = FontWeight.Medium)
    }
}

/** Кнопка с выпадающим меню; [items] собираются только при открытии. */
@Composable
fun MenuButton(glyph: Glyph, color: Color = C.Muted, box: Dp = 34.dp, size: Dp = 18.dp, up: Boolean = false, tip: String? = null, items: () -> List<ContextMenuItem>) {
    var open by remember { mutableStateOf(false) }
    var list by remember { mutableStateOf<List<ContextMenuItem>>(emptyList()) }
    Box {
        Tip(tip) { IconButton(glyph, onClick = { list = items(); open = true }, color = if (open) C.Text else color, size = size, box = box) }
        if (open) {
            val gap = with(LocalDensity.current) { (box + 6.dp).roundToPx() }
            Popup(
                alignment = if (up) Alignment.BottomEnd else Alignment.TopEnd,
                offset = IntOffset(0, if (up) -gap else gap),
                onDismissRequest = { open = false },
                properties = PopupProperties(focusable = true),
            ) {
                Column(Modifier.width(250.dp).shadow(12.dp, RoundedCornerShape(14.dp)).matte(RoundedCornerShape(14.dp), on = true, solid = true).padding(6.dp)) {
                    list.forEach { item -> MenuLine(item.label) { open = false; item.onClick() } }
                }
            }
        }
    }
}

/** Подпись под курсором: у кнопок без слов. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Tip(text: String?, content: @Composable () -> Unit) {
    if (text == null) { content(); return }
    androidx.compose.foundation.TooltipArea(
        tooltip = { Box(Modifier.shadow(6.dp, RoundedCornerShape(8.dp)).background(C.Text, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp)) { Txt(text.replaceFirstChar(Char::uppercase), size = 12, color = C.Background) } },
        delayMillis = 450,
        tooltipPlacement = androidx.compose.foundation.TooltipPlacement.CursorPoint(offset = DpOffset(0.dp, 18.dp)),
        content = content,
    )
}
