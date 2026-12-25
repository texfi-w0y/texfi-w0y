package com.texfi.w0y.desktop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.texfi.w0y.data.ArtistCard
import com.texfi.w0y.data.ArtistPage
import com.texfi.w0y.data.PlaylistCard
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.desktop.i18n.S
import kotlinx.coroutines.launch

// ---- общее: прокрутка, заголовки, плитки

/** Страница-лента с полосой прокрутки; [width] внутри это ширина под содержимое. */
@Composable
private fun Feed(gap: Dp = 0.dp, content: LazyListScope.(width: Dp) -> Unit) {
    val state = rememberLazyListState()
    val born = remember { System.currentTimeMillis() }
    androidx.compose.runtime.CompositionLocalProvider(LocalBorn provides born) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val w = maxWidth - 56.dp
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 28.dp), state = state, verticalArrangement = Arrangement.spacedBy(gap)) {
                content(w)
                item { Gap(h = 28) }
            }
            VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 3.dp))
        }
    }
}

/** Заголовок ряда. Если всё не помещается, справа стрелки: колесо мыши остаётся вертикальной прокрутке. */
@Composable
private fun RowHead(title: String, page: Int = 0, pages: Int = 1, onPage: (Int) -> Unit = {}, action: String? = null, onAction: () -> Unit = {}) {
    RowCenter(Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 12.dp).height(34.dp)) {
        Txt(title, size = 24, modifier = Modifier.weight(1f))
        if (action != null) PixelButton(action, onClick = onAction, primary = false)
        if (pages > 1) {
            Gap(w = 10)
            IconButton(Glyph.ChevronLeft, onClick = { if (page > 0) onPage(page - 1) }, color = if (page > 0) C.Text else C.Muted.copy(alpha = 0.35f), size = 20.dp)
            IconButton(Glyph.ChevronRight, onClick = { if (page < pages - 1) onPage(page + 1) }, color = if (page < pages - 1) C.Text else C.Muted.copy(alpha = 0.35f), size = 20.dp)
        }
    }
}

/** Смена страницы ряда: волной, как быстрый набор на телефоне. */
@Composable
private fun <T> Pager(page: Int, items: List<T>, per: Int, content: @Composable (List<T>) -> Unit) = WavePager(page, items, per, content)

private fun pages(count: Int, per: Int) = ((count + per - 1) / per).coerceAtLeast(1)

private const val GAP = 16

/** Сколько плиток шириной около [want] помещается ровно в строку. */
private fun fit(width: Dp, want: Dp): Int = ((width + GAP.dp) / (want + GAP.dp)).toInt().coerceAtLeast(2)

/** Плитка с обложкой: под мышью приподнимается, в углу появляется Play. */
@Composable
internal fun Tile(title: String, subtitle: String?, thumb: String?, width: Dp, circle: Boolean = false, onPlay: (() -> Unit)? = null, art: (@Composable (Dp) -> Unit)? = null, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val lift by animateFloatAsState(if (hovered && Motion.full) 1f else 0f, tween(130, easing = EaseOut))
    Column(Modifier.width(width).hoverable(source).clickable(interactionSource = source, indication = null, onClick = onClick)) {
        Box(Modifier.pressScale(source, 0.95f).graphicsLayer { translationY = -4.dp.toPx() * lift }) {
            val shape = if (circle) CircleShape else RoundedCornerShape(10.dp)
            Box(Modifier.shadow((14 * lift).dp, shape)) { if (art != null) art(width) else Cover(thumb, width, circle = circle) }
            if (onPlay != null && lift > 0f) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(10.dp).graphicsLayer { alpha = lift; scaleX = 0.8f + 0.2f * lift; scaleY = scaleX }
                        .size(42.dp).shadow(6.dp, CircleShape).background(C.Text, CircleShape).clip(CircleShape).clickable(onClick = onPlay),
                    contentAlignment = Alignment.Center,
                ) { Icon(Glyph.Play, C.Background, 20.dp) }
            }
        }
        Txt(title, size = 14, weight = FontWeight.Medium, modifier = Modifier.padding(top = 9.dp).then(if (circle) Modifier.align(Alignment.CenterHorizontally) else Modifier))
        if (!subtitle.isNullOrBlank()) Txt(subtitle.replace(" • ", ", "), size = 12, color = C.Muted, modifier = Modifier.padding(top = 1.dp).then(if (circle) Modifier.align(Alignment.CenterHorizontally) else Modifier))
    }
}

private fun AppState.playCard(card: PlaylistCard) {
    scope.launch {
        val songs = runCatching { if (card.isAlbum) yt.album(card.browseId).songs else yt.playlistSongs(card.browseId, 3) }.getOrDefault(emptyList())
        if (songs.isNotEmpty()) player.play(songs, 0, own = true)
    }
}

@Composable
private fun CardRow(app: AppState, title: String, cards: List<PlaylistCard>, width: Dp) {
    val per = fit(width, 164.dp)
    val tile = (width - (GAP * (per - 1)).dp) / per
    var page by remember(cards) { mutableIntStateOf(0) }
    Column {
        RowHead(title, page.coerceAtMost(pages(cards.size, per) - 1), pages(cards.size, per), { page = it })
        Pager(page.coerceAtMost(pages(cards.size, per) - 1), cards, per) { list ->
            Row(horizontalArrangement = Arrangement.spacedBy(GAP.dp)) { list.forEachIndexed { i, c -> Box(Modifier.wave(i, per).rise(i)) { Tile(c.title, c.subtitle, c.thumbnailUrl, tile, onPlay = { app.playCard(c) }) { app.openCard(c) } } } }
        }
    }
}

@Composable
private fun ArtistRow(app: AppState, title: String, cards: List<ArtistCard>, width: Dp) {
    val per = fit(width, 140.dp)
    val tile = (width - (GAP * (per - 1)).dp) / per
    var page by remember(cards) { mutableIntStateOf(0) }
    Column {
        RowHead(title, page.coerceAtMost(pages(cards.size, per) - 1), pages(cards.size, per), { page = it })
        Pager(page.coerceAtMost(pages(cards.size, per) - 1), cards, per) { list ->
            Row(horizontalArrangement = Arrangement.spacedBy(GAP.dp)) { list.forEachIndexed { i, a -> Box(Modifier.wave(i, per).rise(i)) { Tile(a.name, a.subtitle, a.thumbnailUrl, tile, circle = true) { app.open(Screen.Artist(a.browseId, a.name, a.thumbnailUrl)) } } } }
        }
    }
}

/** Треки столбцами: четыре строки, столбцов сколько помещается. */
@Composable
private fun SongColumns(app: AppState, title: String, songs: List<SongItem>, width: Dp, rows: Int = 4) {
    val cols = (width / 290.dp).toInt().coerceIn(1, 5)
    val per = cols * rows
    val cell = (width - (GAP * (cols - 1)).dp) / cols
    var page by remember(songs) { mutableIntStateOf(0) }
    val count = pages(songs.size, per)
    Column {
        RowHead(title, page.coerceAtMost(count - 1), count, { page = it }, action = S("home_play_all")) { app.player.play(songs, 0) }
        Pager(page.coerceAtMost(count - 1), songs.withIndex().toList(), per) { list ->
            Row(horizontalArrangement = Arrangement.spacedBy(GAP.dp)) {
                list.chunked(rows).forEachIndexed { c, column -> Column(Modifier.width(cell)) { column.forEachIndexed { r, (i, s) -> Box(Modifier.wave(c, cols, r).rise(r)) { MiniRow(app, s, songs, i) } } } }
            }
        }
    }
}

@Composable
private fun MiniRow(app: AppState, song: SongItem, all: List<SongItem>, i: Int) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val current = app.player.current?.id == song.id
    val play = { if (current) app.player.toggle() else app.player.play(all, i) }
    val menu = rowMenu(app, song, all, play)
    androidx.compose.foundation.ContextMenuArea(items = { menu(false) }) {
        RowCenter(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (hovered) C.Text.copy(alpha = 0.05f) else Color.Transparent).hoverable(source)
                .clickable(interactionSource = source, indication = null, onClick = play).padding(6.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Cover(song.thumbnailUrl, 48.dp)
                if (hovered) Box(Modifier.size(48.dp).background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(Look.cover)), contentAlignment = Alignment.Center) { Icon(if (current && app.player.playing) Glyph.Pause else Glyph.Play, Color.White, 20.dp) }
            }
            Gap(w = 12)
            Column(Modifier.weight(1f)) {
                Txt(song.title, size = 14, weight = FontWeight.Medium, color = if (current) C.Blue else C.Text)
                Txt(song.artist, size = 12, color = C.Muted)
            }
            if (hovered) IconButton(Glyph.Plus, onClick = { app.player.enqueue(song, next = false) }, color = C.Muted, size = 16.dp, box = 30.dp)
        }
    }
}

/** Шапка страницы: обложка, имя крупно, кнопки. */
@Composable
private fun PageHead(title: String, meta: String?, art: (@Composable (Dp) -> Unit)?, note: String? = null, circle: Boolean = false, buttons: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 22.dp)) {
        val size = if (maxWidth > 680.dp) 196.dp else 140.dp
        Row(verticalAlignment = Alignment.Bottom) {
            if (art != null) { Box(Modifier.shadow(14.dp, if (circle) CircleShape else RoundedCornerShape(Look.cover))) { art(size) }; Gap(w = 26) }
            Column(Modifier.weight(1f)) {
                Txt(title, size = if (title.length > 26) 34 else 48, maxLines = 2)
                if (!meta.isNullOrBlank()) Txt(meta, size = 14, color = C.Muted, weight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp), maxLines = 2)
                if (!note.isNullOrBlank()) Txt(note, size = 13, color = C.Muted, maxLines = 3, modifier = Modifier.padding(top = 6.dp))
                Gap(h = 18)
                RowCenter { buttons() }
            }
        }
    }
}

@Composable
private fun PlayButtons(app: AppState, songs: List<SongItem>, download: Boolean = true) {
    PixelButton(S("album_play"), onClick = { app.player.play(songs, 0, own = true) }, enabled = songs.isNotEmpty())
    Gap(w = 8)
    PixelButton(S("album_shuffle"), onClick = { app.player.play(songs.shuffled(), 0, own = true) }, primary = false, enabled = songs.isNotEmpty())
    Gap(w = 6)
    if (download && songs.isNotEmpty()) Tip(S("d_download_all")) { IconButton(Glyph.Download, onClick = { app.downloads.downloadAll(songs) }, color = C.Muted, size = 19.dp, box = 38.dp) }
}

/** Пока страница грузится: спокойные плашки на местах будущих строк. */
@Composable
private fun Loading(title: String) {
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp)) {
        Txt(title, size = 32, modifier = Modifier.padding(top = 14.dp, bottom = 26.dp))
        repeat(9) { i ->
            RowCenter(Modifier.padding(vertical = 7.dp)) {
                Box(Modifier.size(40.dp).background(C.Surface, RoundedCornerShape(8.dp)))
                Gap(w = 14)
                Box(Modifier.width((180 + (i * 53) % 160).dp).height(12.dp).background(C.Surface, CircleShape))
            }
        }
    }
}

@Composable
private fun meta(songs: List<SongItem>): String {
    val sec = songs.sumOf { parseDuration(it.durationText) }
    val count = tracks(songs.size)
    // Длительность известна не у всех: сумма по половине списка обманула бы.
    return if (sec < 60 || songs.count { it.durationText != null } < songs.size * 9 / 10) count else count + ", " + (if (sec >= 3600) S("d_hours", sec / 3600, sec % 3600 / 60) else S("d_pl_minutes", (sec + 30) / 60))
}

// ---- главная

@Composable
fun DeskHome(app: AppState) {
    val shelves = app.shelves
    val dial = app.dialEntries()
    Feed { w ->
        if (dial.isNotEmpty()) {
            item {
                val cols = (w / 250.dp).toInt().coerceIn(2, 5)
                val rows = 3
                val per = cols * rows
                var page by remember { mutableIntStateOf(0) }
                val count = pages(dial.size, per)
                RowHead(S("d_home_often"), page.coerceAtMost(count - 1), count, { page = it })
                Pager(page.coerceAtMost(count - 1), dial, per) { list ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        list.chunked(cols).forEachIndexed { r, row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEachIndexed { c, e -> Box(Modifier.weight(1f).wave(c, cols, r).rise(r * cols + c)) { DialCell(app, e, dial) } }
                                repeat(cols - row.size) { Box(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
        if (shelves.isEmpty()) {
            item {
                if (app.homeLoading) Column { RowHead(Sn("home_quick_picks")); repeat(3) { Box(Modifier.fillMaxWidth().padding(vertical = 5.dp).height(50.dp).background(C.Surface, RoundedCornerShape(10.dp))) } }
                else Column {
                    RowHead(S("home_recommendations_failed"))
                    app.homeError?.let { Txt(it, color = C.Muted, size = 13, maxLines = 3) }
                    Gap(h = 12)
                    PixelButton(S("d_try_again"), onClick = app::loadHome)
                }
            }
        }
        if (app.st.showRecommendations) {
            itemsIndexed(shelves) { i, shelf ->
                if (shelf.songs.isNotEmpty()) SongColumns(app, if (i == 0) Sn("home_quick_picks") else shelf.title, shelf.songs, w)
                if (shelf.cards.isNotEmpty()) CardRow(app, shelf.title, shelf.cards, w)
                if (shelf.artists.isNotEmpty()) ArtistRow(app, if (shelf.cards.isEmpty() && shelf.songs.isEmpty()) shelf.title else Sn("search_filter_artists"), shelf.artists, w)
            }
        }
        val recent = app.lib.history.take(24).map { it.toItem() }
        if (recent.size >= 4) item { SongColumns(app, Sn("home_recent"), recent, w) }
    }
}

@Composable
private fun DialCell(app: AppState, e: DialEntry, all: List<DialEntry>) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pin = S(if (e.pinned) "d_unpin" else "d_pin")
    val hide = S("d_hide_here")
    val current = e.song != null && app.player.current?.id == e.song.id
    androidx.compose.foundation.ContextMenuArea(items = { listOf(ContextMenuItem(pin) { app.togglePin(e.key, e.title, e.subtitle, e.thumb) }, ContextMenuItem(hide) { app.hideFromDial(e.key) }) }) {
        RowCenter(
            Modifier.fillMaxWidth().height(60.dp).pressScale(source, 0.97f).matte(RoundedCornerShape(9.dp), on = hovered).hoverable(source)
                .clickable(interactionSource = source, indication = null) {
                    when (e.kind) {
                        "song" -> if (current) app.player.toggle() else { val songs = all.mapNotNull { it.song }; app.player.play(songs, songs.indexOfFirst { it.id == e.song?.id }.coerceAtLeast(0)) }
                        "artist" -> app.open(Screen.Artist(e.artistId ?: e.id, e.title, e.thumb))
                        "album" -> app.open(Screen.Album(e.id, e.title, e.thumb))
                        "remote" -> app.open(Screen.Remote(e.id, e.title, e.thumb))
                        "playlist" -> app.open(Screen.Local(e.id))
                    }
                },
        ) {
            Cover(e.thumb, 60.dp)
            Gap(w = 12)
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Txt(e.title, size = 14, weight = FontWeight.Medium, color = if (current) C.Blue else C.Text)
                e.subtitle?.let { Txt(it, size = 12, color = C.Muted) }
            }
            if (hovered && e.kind == "song") Box(Modifier.padding(end = 14.dp)) { Icon(if (current && app.player.playing) Glyph.Pause else Glyph.Play, C.Text, 18.dp) }
            else if (e.pinned) Box(Modifier.padding(end = 14.dp)) { Icon(Glyph.Pin, C.Muted, 14.dp) }
        }
    }
}

// ---- поиск

@Composable
fun DeskSearch(app: AppState) {
    val model = app.searchModel
    val local = remember(model.query, app.lib) { localMatches(app, model.query, 6) }
    val lists = remember(model.query, app.lib.playlists) { playlistMatches(app, model.query) }
    val done = (model.state as? SearchState.Done)?.results
    Feed { w ->
        item {
            Row(Modifier.padding(top = 6.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchFilter.entries.forEach { f -> ChoiceChip(Sn(f.key), model.filter == f) { model.filter = f } }
            }
        }
        done?.corrected?.let { fixed ->
            item { RowCenter(Modifier.padding(top = 10.dp)) { Txt(S("d_search_fixed", fixed), color = C.Muted, size = 13); Gap(w = 10); PixelButton(S("d_search_as_typed"), onClick = model::searchOriginal, primary = false) } }
        }
        when (val st = model.state) {
            SearchState.Idle -> item { Txt(S("d_search_idle"), color = C.Muted, size = 15, modifier = Modifier.padding(top = 26.dp)) }
            SearchState.Loading -> if (done == null) item { Column(Modifier.padding(top = 20.dp)) { repeat(8) { Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(46.dp).background(C.Surface, RoundedCornerShape(10.dp))) } } }
            SearchState.Empty -> item { Txt(S("d_search_nothing"), size = 21, modifier = Modifier.padding(top = 26.dp)) }
            is SearchState.Failed -> item { Column(Modifier.padding(top = 26.dp)) { Txt(st.message, size = 16, maxLines = 3); Gap(h = 12); PixelButton(S("d_try_again"), onClick = model::retry) } }
            is SearchState.Done -> Unit
        }
        if (model.query.isNotBlank() && (local.isNotEmpty() || lists.isNotEmpty())) {
            item { SongColumnsLocal(app, local, lists, w) }
        }
        done?.let { r ->
            val songs = r.songs
            if (r.artists.isNotEmpty()) item { ArtistRow(app, Sn("search_filter_artists"), r.artists, w) }
            if (songs.isNotEmpty()) {
                item { RowHead(Sn(if (r.videos) "search_filter_videos" else "search_filter_songs")) }
                val cols = columnsFor(w, songs)
                itemsIndexed(songs, key = { i, s -> "s-${s.id}#$i" }) { i, s -> TrackRow(app, s, songs, i, cols, numbers = false) }
            }
            if (r.albums.isNotEmpty()) item { CardRow(app, Sn("search_filter_albums"), r.albums, w) }
        }
    }
}

/** Своё выше чужого: что уже есть в медиатеке. */
@Composable
private fun SongColumnsLocal(app: AppState, songs: List<SongItem>, lists: List<StoredPlaylist>, width: Dp) {
    val cols = (width / 290.dp).toInt().coerceIn(1, 3)
    val cell = (width - (GAP * (cols - 1)).dp) / cols
    Column {
        RowHead(S("d_search_mine"))
        if (songs.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(GAP.dp)) {
            songs.withIndex().toList().chunked((songs.size + cols - 1) / cols).forEach { c -> Column(Modifier.width(cell)) { c.forEach { (i, s) -> MiniRow(app, s, songs, i) } } }
        }
        lists.forEach { pl -> MenuLine(pl.name, Glyph.Queue) { app.open(Screen.Local(pl.id)) } }
    }
}

// ---- медиатека

@Composable
fun DeskLibrary(app: AppState) {
    var naming by remember { mutableStateOf(false) }
    val lists = app.lib.playlists
    val albums = app.accountAlbums
    Feed { w ->
        item {
            PageHead(S("d_library"), if (app.signedIn) app.lib.accountName else null, null) {
                PixelButton(S("d_new_playlist"), onClick = { naming = !naming })
                if (app.signedIn) {
                    Gap(w = 8)
                    PixelButton(if (app.sync.running) S("library_syncing") else S("library_sync"), onClick = { app.syncAccount(force = true) }, primary = false, enabled = !app.sync.running)
                    Gap(w = 8)
                    PixelButton(S("library_sign_out"), onClick = app::signOut, primary = false)
                }
                Gap(w = 8)
                PixelButton(S("library_stats"), onClick = { app.open(Screen.Stats) }, primary = false)
            }
        }
        if (naming) item { Box(Modifier.width(360.dp)) { NewPlaylistField(app) { naming = false } } }
        app.sync.error?.let { e -> item { Txt(e, color = C.Danger, size = 13, maxLines = 3) } }
        if (!app.signedIn) item { SignInCard(app) }
        val per = fit(w, 164.dp)
        val tile = (w - (GAP * (per - 1)).dp) / per
        if (lists.isNotEmpty()) item { RowHead(Sn("library_playlists")) }
        items(lists.chunked(per)) { row ->
            Row(Modifier.padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(GAP.dp)) {
                row.forEach { pl ->
                    Tile(pl.name, tracks(pl.songs.size), null, tile, onPlay = if (pl.songs.isEmpty()) null else ({ app.player.play(pl.songs.map { it.toItem() }, 0, own = true) }), art = { PlaylistTile(pl, it) }) { app.open(Screen.Local(pl.id)) }
                }
            }
        }
        if (albums.isNotEmpty()) item { RowHead(Sn("library_albums")) }
        items(albums.chunked(per)) { row ->
            Row(Modifier.padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(GAP.dp)) { row.forEach { c -> Tile(c.title, c.subtitle, c.thumbnailUrl, tile, onPlay = { app.playCard(c) }) { app.openCard(c) } } }
        }
        if (lists.isEmpty() && albums.isEmpty()) item { Txt(S("library_no_playlists"), color = C.Muted, size = 14, maxLines = 3, modifier = Modifier.padding(top = 20.dp)) }
    }
}

@Composable
private fun SignInCard(app: AppState) {
    var manual by remember { mutableStateOf(false) }
    var cookie by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp).matte(RoundedCornerShape(16.dp)).padding(22.dp)) {
        Txt(S("d_signin_title"), size = 20)
        Txt(S("d_login_google_note"), color = C.Muted, size = 13, maxLines = 4, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
        RowCenter {
            PixelButton(if (app.loggingIn) S("d_waiting_login") else S("d_sign_in_google"), onClick = app::signInWithGoogle, enabled = !app.loggingIn)
            Gap(w = 8)
            PixelButton(S("d_signin_cookie"), onClick = { manual = !manual }, primary = false)
        }
        if (manual) {
            Txt(S("d_login_cookie_hint"), color = C.Muted, size = 12, maxLines = 4, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
            RowCenter {
                Box(Modifier.weight(1f).background(C.SurfaceHigh, RoundedCornerShape(10.dp)).padding(11.dp)) {
                    if (cookie.isEmpty()) Txt("Cookie", color = C.Muted, size = 13)
                    BasicTextField(cookie, { cookie = it }, singleLine = true, textStyle = fieldStyle(13), cursorBrush = SolidColor(C.Blue), modifier = Modifier.fillMaxWidth().textFieldFocus())
                }
                Gap(w = 8)
                PixelButton(S("login_submit"), onClick = { app.signIn(cookie); cookie = "" })
            }
        }
        app.accountStatus?.let { Txt(it, color = C.Muted, size = 13, maxLines = 3, modifier = Modifier.padding(top = 12.dp)) }
    }
}

/** Общая страница своего списка: любимое, история. */
@Composable
private fun OwnList(app: AppState, title: String, songs: List<SongItem>, empty: String, extra: @Composable () -> Unit = {}, note: String? = null, onRemove: ((SongItem) -> Unit)? = null) {
    var filter by remember { mutableStateOf("") }
    TrackTable(app, songs, filter = filter, onRemove = onRemove, header = {
        PageHead(title, if (songs.isEmpty()) null else meta(songs), null, note) {
            if (songs.isNotEmpty()) { PlayButtons(app, songs, download = false); extra(); Box(Modifier.weight(1f)); FilterField(filter, { filter = it }) } else Txt(empty, color = C.Muted, size = 15, maxLines = 4)
        }
    })
}

@Composable
fun DeskLiked(app: AppState) = OwnList(app, Sn("library_likes"), remember(app.lib.liked) { app.lib.liked.map { it.toItem() } }, S("d_liked_empty"), extra = {
    Tip(S("d_download_all")) { IconButton(Glyph.Download, onClick = { app.downloads.downloadAll(app.lib.liked.map { it.toItem() }) }, color = C.Muted, size = 19.dp, box = 38.dp) }
})

@Composable
fun DeskHistory(app: AppState) = OwnList(
    app, Sn("library_history"), remember(app.lib.history) { app.lib.history.map { it.toItem() } }, S("d_history_empty"),
    onRemove = { s -> app.update { it.copy(history = it.history.filterNot { h -> h.id == s.id }) } },
)

@Composable
fun DeskDownloads(app: AppState) {
    val d = app.downloads
    val songs = remember(app.lib.downloads) { app.lib.downloads.values.map { it.song.toItem() }.asReversed() }
    val used by produceState(0L, songs.size) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { d.usedMb() } }
    OwnList(
        app, Sn("library_downloaded"), songs, S("d_downloads_empty"),
        extra = { Tip(S("d_open_folder")) { IconButton(Glyph.Box, onClick = d::openFolder, color = C.Muted, size = 19.dp, box = 38.dp) } },
        note = when {
            d.progress.isNotEmpty() -> S("d_downloads_running", d.progress.size)
            songs.isNotEmpty() -> S("d_downloads_used", used)
            else -> null
        },
        onRemove = { d.remove(it.id) },
    )
}

// ---- альбом, плейлист, исполнитель

@Composable
fun DeskAlbum(app: AppState, s: Screen.Album) {
    val page by produceState<com.texfi.w0y.data.AlbumPage?>(null, s.browseId) { value = null; value = runCatching { app.yt.album(s.browseId) }.getOrNull() ?: com.texfi.w0y.data.AlbumPage(s.browseId, s.title) }
    val p = page ?: return Loading(s.title)
    val cover = p.thumbnailUrl ?: s.thumb
    TrackTable(app, p.songs, covers = false, header = {
        PageHead(p.title.ifBlank { s.title }, listOfNotNull(p.subtitle?.replace(" • ", ", "), meta(p.songs)).joinToString(", "), { Cover(cover, it) }) {
            PlayButtons(app, p.songs)
            PinButton(app, "album:${s.browseId}", s.title, p.subtitle, cover)
        }
        if (p.songs.isEmpty()) Empty(S("d_playlist_empty_or_failed"))
    })
}

@Composable
fun DeskRemote(app: AppState, s: Screen.Remote) {
    val songs by produceState<List<SongItem>?>(null, s.browseId) { value = null; value = runCatching { app.yt.playlistSongs(s.browseId) }.getOrNull() ?: emptyList() }
    val list = songs ?: return Loading(s.title)
    var filter by remember { mutableStateOf("") }
    TrackTable(app, list, filter = filter, header = {
        PageHead(s.title, meta(list), { Cover(s.thumb ?: list.firstOrNull()?.thumbnailUrl, it) }) {
            PlayButtons(app, list)
            PinButton(app, "remote:${s.browseId}", s.title, null, s.thumb)
            Box(Modifier.weight(1f))
            if (list.size > 15) FilterField(filter, { filter = it }, Modifier.width(180.dp))
        }
        if (list.isEmpty()) Empty(S("d_playlist_empty_or_failed"))
    })
}

@Composable
fun DeskPlaylist(app: AppState, s: Screen.Local) {
    val pl = app.playlist(s.id) ?: return
    LaunchedEffect(s.id) { app.sync.refreshPlaylist(s.id) }
    if (app.playlistEditing) {
        LocalScreen(app, s)
        return
    }
    val songs = remember(pl.songs) { pl.songs.map { it.toItem() } }
    var filter by remember(s.id) { mutableStateOf("") }
    TrackTable(app, songs, filter = filter, onRemove = if (pl.editable) ({ app.removeFromPlaylist(pl.id, it.id) }) else null, header = {
        PageHead(pl.name, meta(songs), { PlaylistTile(pl, it) }, pl.note ?: if (!pl.editable) S("playlist_readonly") else null) {
            PlayButtons(app, songs)
            Tip(S("d_edit")) { IconButton(Glyph.Sliders, onClick = { app.playlistEditing = true }, color = C.Muted, size = 19.dp, box = 38.dp) }
            Box(Modifier.weight(1f))
            if (songs.size > 15) FilterField(filter, { filter = it }, Modifier.width(180.dp))
        }
        if (songs.isEmpty()) Empty(S("d_playlist_drop"))
    })
}

@Composable
fun DeskArtist(app: AppState, s: Screen.Artist) {
    val page by produceState<ArtistPage?>(null, s.browseId) { value = null; value = runCatching { app.yt.artist(s.browseId) }.getOrNull() ?: ArtistPage(s.browseId, s.name) }
    val p = page ?: return Loading(s.name)
    var all by remember(s.browseId) { mutableStateOf<List<SongItem>?>(null) }
    var busy by remember(s.browseId) { mutableStateOf(false) }
    val songs = all ?: p.songs
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth - 56.dp
        TrackTable(app, songs, header = {
            PageHead(p.name.ifBlank { s.name }, p.subtitle?.replace(" • ", ", "), { Cover(p.thumbnailUrl ?: s.thumb, it, circle = true) }, circle = true) {
                PlayButtons(app, songs, download = false)
                PinButton(app, "artist:${s.browseId}", p.name, p.subtitle, p.thumbnailUrl ?: s.thumb)
                if (p.allSongsBrowseId != null && all == null) {
                    Gap(w = 6)
                    PixelButton(if (busy) S("d_loading") else S("artist_all_songs"), onClick = {
                        busy = true
                        app.scope.launch {
                            all = runCatching { app.yt.playlistSongs(p.allSongsBrowseId!!, maxPages = 3, params = p.allSongsParams) }.getOrNull()?.takeIf { it.isNotEmpty() }
                            busy = false
                        }
                    }, primary = false, enabled = !busy)
                }
            }
        }, footer = {
            if (p.releases.isNotEmpty()) item { Box(Modifier.padding(horizontal = 10.dp)) { CardRow(app, Sn("artist_releases"), p.releases, w) } }
            if (p.similar.isNotEmpty()) item { Box(Modifier.padding(horizontal = 10.dp)) { ArtistRow(app, Sn("artist_similar"), p.similar, w) } }
        })
    }
}
