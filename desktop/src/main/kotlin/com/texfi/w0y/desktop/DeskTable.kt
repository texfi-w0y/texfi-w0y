package com.texfi.w0y.desktop

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.desktop.i18n.S

/** По какому столбцу отсортирована таблица. */
enum class SortBy { NONE, TITLE, ARTIST, ALBUM, TIME }

/** Какие столбцы помещаются: таблица сама решает по ширине. */
internal data class Columns(val artist: Boolean, val album: Boolean, val time: Boolean)

internal fun columnsFor(width: Dp, songs: List<SongItem>) = Columns(width >= 620.dp, width >= 800.dp && songs.count { !it.album.isNullOrBlank() } * 3 >= songs.size && songs.isNotEmpty(), songs.any { it.durationText != null })

internal fun sorted(songs: List<SongItem>, by: SortBy, down: Boolean): List<SongItem> {
    val order = String.CASE_INSENSITIVE_ORDER
    val out = when (by) {
        SortBy.NONE -> return songs
        SortBy.TITLE -> songs.sortedWith(compareBy(order) { it.title })
        SortBy.ARTIST -> songs.sortedWith(compareBy(order) { it.artist })
        SortBy.ALBUM -> songs.sortedWith(compareBy(order) { it.album.orEmpty() })
        SortBy.TIME -> songs.sortedBy { parseDuration(it.durationText) }
    }
    return if (down) out.asReversed() else out
}

private val INDEX = 44.dp
private val TIME = 56.dp

/**
 * Таблица треков. Клик по заголовку столбца сортирует, строку можно тащить мышью в плейлист или очередь,
 * Ctrl и Shift выделяют, правая кнопка открывает меню. [header] лежит в том же списке и уезжает с ним.
 */
@Composable
fun TrackTable(
    app: AppState,
    songs: List<SongItem>,
    state: LazyListState = rememberLazyListState(),
    numbers: Boolean = true,
    filter: String = "",
    covers: Boolean = true,
    header: @Composable () -> Unit = {},
    onRemove: ((SongItem) -> Unit)? = null,
    footer: (androidx.compose.foundation.lazy.LazyListScope.() -> Unit)? = null,
) {
    var by by remember { mutableStateOf(SortBy.NONE) }
    var down by remember { mutableStateOf(false) }
    val shown = remember(songs, by, down, filter) {
        val f = filter.trim()
        sorted(if (f.isEmpty()) songs else songs.filter { it.title.contains(f, true) || it.artist.contains(f, true) || it.album.orEmpty().contains(f, true) }, by, down)
    }
    // Ключ строки не зависит от места: при сортировке и удалении строки переезжают, а не мигают.
    val keys = remember(shown) { val n = HashMap<String, Int>(); shown.map { s -> val k = n.merge(s.id, 1, Int::plus); "${s.id}#$k" } }
    val born = remember { System.currentTimeMillis() }
    androidx.compose.runtime.CompositionLocalProvider(LocalBorn provides born) { BoxWithConstraints(Modifier.fillMaxSize()) {
        val cols = columnsFor(maxWidth, songs)
        LazyColumn(Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp), state = state) {
            item(key = "header") { Box(Modifier.padding(horizontal = 10.dp)) { header() } }
            if (songs.isNotEmpty()) {
                item(key = "columns") {
                    TableHead(cols, by, down) { c ->
                        when {
                            by != c -> { by = c; down = false }
                            !down -> down = true
                            else -> { by = SortBy.NONE; down = false }
                        }
                    }
                }
            }
            itemsIndexed(shown, key = { i, _ -> keys[i] }) { i, song -> Box((if (Motion.full) Modifier.animateItem(tween(140), tween(260, easing = EaseOut), tween(100)) else Modifier).rise(i)) { TrackRow(app, song, shown, i, cols, numbers, covers, onRemove, own = true) } }
            if (shown.isEmpty() && songs.isNotEmpty()) item { Empty(S("d_filter_none")) }
            footer?.invoke(this)
            item { Gap(h = 28) }
        }
        VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 3.dp))
    } }
}

@Composable
private fun TableHead(cols: Columns, by: SortBy, down: Boolean, onSort: (SortBy) -> Unit) {
    Column {
        RowCenter(Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 10.dp)) {
            Box(Modifier.width(INDEX))
            HeadCell(S("d_col_title"), SortBy.TITLE, by, down, Modifier.weight(5f), onSort)
            if (cols.artist) HeadCell(S("d_col_artist"), SortBy.ARTIST, by, down, Modifier.weight(3f), onSort)
            if (cols.album) HeadCell(Sn("card_album"), SortBy.ALBUM, by, down, Modifier.weight(3f), onSort)
            Gap(w = 102)
            if (cols.time) HeadCell(S("d_col_time"), SortBy.TIME, by, down, Modifier.width(TIME), onSort, end = true)
        }
        Divider(Modifier.padding(horizontal = 10.dp))
        Gap(h = 4)
    }
}

@Composable
private fun HeadCell(text: String, c: SortBy, by: SortBy, down: Boolean, modifier: Modifier, onSort: (SortBy) -> Unit, end: Boolean = false) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(modifier.hoverable(source).clickable(interactionSource = source, indication = null) { onSort(c) }, contentAlignment = if (end) Alignment.CenterEnd else Alignment.CenterStart) {
        Txt(text + if (by == c) (if (down) " ↓" else " ↑") else "", size = 12, color = if (hovered || by == c) C.Text else C.Muted, weight = FontWeight.Medium)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun TrackRow(app: AppState, song: SongItem, all: List<SongItem>, i: Int, cols: Columns, numbers: Boolean, covers: Boolean = true, onRemove: ((SongItem) -> Unit)? = null, own: Boolean = false) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val current = app.player.current?.id == song.id
    val selected = song.id in app.selection.ids
    val liked = song.id in app.likedIds
    val keys = LocalWindowInfo.current
    val play = { if (current) app.player.toggle() else app.player.play(all, i, own) }
    val menu = rowMenu(app, song, all, play)
    val shape = RoundedCornerShape(10.dp)
    var origin by remember { mutableStateOf(Offset.Zero) }
    val dragList = rememberUpdatedState(all)
    val tight = app.st.compactRows
    ContextMenuArea(items = { menu(selected) }) {
        RowCenter(
            Modifier.fillMaxWidth().height(if (tight) 40.dp else 56.dp)
                .drawBehind { val x = (54.dp + (if (covers) (if (tight) 40.dp else 52.dp) else 0.dp)).toPx(); drawRect(C.Border.copy(alpha = 0.7f), Offset(x, size.height - 1f), androidx.compose.ui.geometry.Size(size.width - x - 10.dp.toPx(), 1f)) }.clip(shape)
                .background(if (selected) C.SurfaceHigh else if (hovered) C.Text.copy(alpha = 0.05f) else Color.Transparent)
                .then(if (focused) Modifier.border(1.dp, C.Border, shape) else Modifier)
                .onGloballyPositioned { origin = it.positionInRoot() }
                .pointerInput(song.id) {
                    detectDragGestures(
                        onDragStart = { at ->
                            Drag.at = origin + at
                            Drag.songs = if (song.id in app.selection.ids) app.selection.of(dragList.value).ifEmpty { listOf(song) } else listOf(song)
                        },
                        onDragEnd = { Drag.drop(app) },
                        onDragCancel = { Drag.songs = emptyList() },
                    ) { change, _ -> change.consume(); Drag.at = origin + change.position }
                }
                .hoverable(source).focusable(interactionSource = source)
                .onKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter)) { play(); true } else false
                }
                .combinedClickable(
                    interactionSource = source, indication = null,
                    onDoubleClick = if (app.st.doubleClickPlay) play else null,
                    onClick = {
                        val m = keys.keyboardModifiers
                        when {
                            m.isShiftPressed -> app.selection.range(all, i)
                            m.isCtrlPressed || m.isMetaPressed -> app.selection.toggle(song.id, i)
                            app.st.doubleClickPlay -> app.selection.only(song.id, i)
                            else -> { app.selection.clear(); play() }
                        }
                    },
                ).padding(horizontal = 10.dp),
        ) {
            Box(Modifier.width(INDEX), contentAlignment = Alignment.CenterStart) {
                when {
                    hovered -> IconButton(if (current && app.player.playing) Glyph.Pause else Glyph.Play, onClick = play, size = 16.dp, box = 28.dp)
                    current -> Box(Modifier.padding(start = 3.dp)) { PlayingDots(app.player.playing) }
                    numbers -> Txt("${i + 1}", size = 13, color = C.Muted, modifier = Modifier.padding(start = 6.dp))
                }
            }
            Row(Modifier.weight(5f).padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (covers) { Cover(song.thumbnailUrl, if (tight) 28.dp else 40.dp); Gap(w = 12) }
                Column {
                    Txt(song.title, size = 14, weight = FontWeight.Medium, color = if (current) C.Blue else C.Text)
                    if (!cols.artist) Txt(song.artist, size = 12, color = C.Muted)
                }
            }
            if (cols.artist) Box(Modifier.weight(3f).padding(end = 16.dp)) { ArtistText(app, song, 13) }
            if (cols.album) Box(Modifier.weight(3f).padding(end = 16.dp)) { AlbumText(app, song) }
            RowCenter(Modifier.width(102.dp)) {
                Box(Modifier.width(34.dp)) { if (hovered || liked) LikeButton(liked, { app.toggleLike(song) }, C.Muted, size = 17.dp, box = 34.dp) }
                Box(Modifier.width(34.dp)) { DeskDownload(app, song, hovered) }
                Box(Modifier.width(34.dp)) {
                    if (hovered && onRemove != null) Tip(S("d_remove")) { IconButton(Glyph.Close, onClick = { onRemove(song) }, color = C.Muted, size = 14.dp) }
                    else if (hovered) IconButton(Glyph.Plus, onClick = { app.player.enqueue(song, next = false) }, color = C.Muted, size = 16.dp)
                }
            }
            if (cols.time) Box(Modifier.width(TIME), contentAlignment = Alignment.CenterEnd) { Txt(song.durationText.orEmpty(), size = 13, color = C.Muted) }
        }
    }
}

/** Скачивание в строке: стрелка под мышью, проценты в пути, спокойная галочка у готового. */
@Composable
private fun DeskDownload(app: AppState, song: SongItem, hovered: Boolean) {
    if (LocalFiles.isLocal(song.id)) return
    val d = app.downloads
    val p = d.progress[song.id]
    val seen = remember(song.id) { booleanArrayOf(false) }
    if (p != null) seen[0] = true
    when {
        song.id in app.lib.downloads -> Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { DrawnCheck(seen[0]) }
        p != null -> Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { RingProgress(p.coerceAtLeast(0f)) }
        song.id in d.failed -> Tip(d.failReason[song.id]) { IconButton(Glyph.Download, onClick = { d.download(song) }, color = C.Danger, size = 16.dp) }
        hovered -> IconButton(Glyph.Download, onClick = { d.download(song) }, color = C.Muted, size = 16.dp)
    }
}

@Composable
private fun AlbumText(app: AppState, song: SongItem) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val id = song.albumId
    Txt(
        song.album.orEmpty(), size = 13, weight = FontWeight.Medium, color = if (hovered && id != null) C.Text else C.Muted,
        modifier = if (id == null) Modifier else Modifier.hoverable(source).clickable(interactionSource = source, indication = null) { app.open(Screen.Album(id, song.album ?: song.title, song.thumbnailUrl)) },
    )
}

/** Поле «найти в списке»: сразу сужает таблицу. */
@Composable
fun FilterField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier.width(220.dp)) {
    RowCenter(modifier.height(36.dp).matte(RoundedCornerShape(18.dp)).padding(horizontal = 12.dp)) {
        Icon(Glyph.Search, C.Muted, 15.dp)
        Gap(w = 8)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Txt(S("d_filter_hint"), size = 13, color = C.Muted)
            BasicTextField(value, onChange, singleLine = true, textStyle = fieldStyle(13), cursorBrush = SolidColor(C.Blue), modifier = Modifier.fillMaxWidth().textFieldFocus())
        }
        if (value.isNotEmpty()) IconButton(Glyph.Close, onClick = { onChange("") }, color = C.Muted, size = 12.dp, box = 24.dp)
    }
}
