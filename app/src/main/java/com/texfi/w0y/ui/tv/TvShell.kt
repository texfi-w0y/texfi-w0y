package com.texfi.w0y.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.texfi.w0y.BuildConfig
import com.texfi.w0y.R
import com.texfi.w0y.data.ArtistCard
import com.texfi.w0y.data.PlaylistCard
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.data.Thumbnails
import com.texfi.w0y.data.UpdateState
import com.texfi.w0y.playback.PlayerUiState
import com.texfi.w0y.ui.components.CoverImage
import com.texfi.w0y.ui.icons.HairGlyph
import com.texfi.w0y.ui.icons.HairIcon
import com.texfi.w0y.ui.screens.BrowseViewModel
import com.texfi.w0y.ui.screens.HomeViewModel
import com.texfi.w0y.ui.screens.LibraryRoute
import com.texfi.w0y.ui.screens.LibraryViewModel
import com.texfi.w0y.ui.screens.LoginScreen
import com.texfi.w0y.ui.screens.SearchFilter
import com.texfi.w0y.ui.screens.SearchState
import com.texfi.w0y.ui.screens.SearchViewModel
import com.texfi.w0y.ui.screens.sentence
import com.texfi.w0y.ui.shell.ShellViewModel
import com.texfi.w0y.ui.theme.LocalW0yColors
import kotlinx.coroutines.delay

/** Раздел в полосе слева. */
internal enum class TvTab(val label: Int, val glyph: HairGlyph) {
    HOME(R.string.tab_home, HairGlyph.HOME),
    SEARCH(R.string.tab_search, HairGlyph.SEARCH),
    LIBRARY(R.string.tab_library, HairGlyph.YOURS),
}

/** Открытая подборка: свой список, плейлист аккаунта, альбом или артист. */
internal sealed interface TvPage {
    data class Mine(val route: LibraryRoute, val title: String, val cover: String?) : TvPage

    data class Album(val card: PlaylistCard) : TvPage

    data class Artist(val card: ArtistCard) : TvPage
}

/**
 * w0y на телевизоре: разделы полосой слева, ленты справа, плеер на весь экран. Всё ходит с пульта:
 * стрелки, «ОК» и «Назад». Данные и воспроизведение те же, что на телефоне.
 */
@Composable
fun TvShell(shell: ShellViewModel) {
    val library: LibraryViewModel = hiltViewModel()
    val state by shell.player.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(TvTab.HOME) }
    val pages = remember { mutableStateListOf<TvPage>() }
    var player by remember { mutableStateOf(false) }
    var login by remember { mutableStateOf(false) }
    var loginBusy by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { shell.onUpdatesLaunch() }

    val content = remember { FocusRequester() }
    val open: (TvPage) -> Unit = { pages += it }
    val playing: () -> Unit = {
        runCatching { content.saveFocusedChild() }
        player = true
    }

    // Плеер открывается, когда трек уже известен: до этого на экране остаётся список.
    val playerShown = player && state.song != null
    // Плеер закрыли: пульт снова стоит там же, где стоял.
    LaunchedEffect(playerShown) { if (!playerShown) runCatching { content.restoreFocusedChild() } }
    BackHandler(enabled = !login && !playerShown && (pages.isNotEmpty() || tab != TvTab.HOME)) {
        if (pages.isNotEmpty()) pages.removeAt(pages.lastIndex) else tab = TvTab.HOME
    }
    val colors = LocalW0yColors.current
    Box(Modifier.fillMaxSize().background(colors.background).testTag("tv-shell")) {
        if (!login) {
            Row(Modifier.fillMaxSize().graphicsLayer { alpha = if (playerShown) 0f else 1f }.focusRequester(content).focusGroup()) {
                TvRail(tab, state, onTab = { pages.clear(); tab = it }, onPlayer = playing)
                Box(Modifier.weight(1f).fillMaxHeight().focusGroup()) {
                    val page = pages.lastOrNull()
                    if (page != null) {
                        androidx.compose.runtime.key(page) { TvPageScreen(page, library, state.song?.id, open, playing) }
                    } else {
                        Crossfade(tab, animationSpec = tween(120), label = "tvTab") { shown ->
                            when (shown) {
                                TvTab.HOME -> TvHome(library, state.song?.id, open, playing)
                                TvTab.SEARCH -> TvSearch(state.song?.id, open, playing)
                                TvTab.LIBRARY -> TvLibrary(library, shell, open, onLogin = { login = true })
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(playerShown, enter = fadeIn(tween(140)), exit = fadeOut(tween(100))) {
            TvPlayer(state, shell.player, onClose = { player = false })
        }
        if (login) {
            BackHandler { login = false }
            LoginScreen(
                busy = loginBusy,
                error = loginError,
                onCookie = { cookie ->
                    if (!loginBusy) {
                        loginBusy = true
                        loginError = null
                        library.onSignedIn(cookie) { message ->
                            loginBusy = false
                            loginError = message
                            if (message == null) login = false
                        }
                    }
                },
                onClose = { login = false; loginError = null },
            )
        }
    }
}

@Composable
private fun TvRail(tab: TvTab, state: PlayerUiState, onTab: (TvTab) -> Unit, onPlayer: () -> Unit) {
    val colors = LocalW0yColors.current
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    Column(
        Modifier.width(196.dp).fillMaxHeight().padding(start = TvEdge - 16.dp, top = TvEdgeV, bottom = TvEdgeV, end = 8.dp).focusGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("w0y", style = TvType.title.copy(fontWeight = FontWeight.ExtraBold, fontSize = 30.sp), color = colors.text, modifier = Modifier.padding(start = 16.dp, bottom = 22.dp))
        TvTab.entries.forEach { item ->
            RailRow(item.glyph, sentence(stringResource(item.label)), item == tab, { onTab(item) }, if (item == tab) Modifier.focusRequester(first) else Modifier)
        }
        Spacer(Modifier.weight(1f))
        state.song?.let { NowCard(it, state.isPlaying, onPlayer) }
    }
}

@Composable
private fun RailRow(glyph: HairGlyph, label: String, chosen: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val ink = if (focused) colors.background else if (chosen) colors.text else colors.textMuted
    Row(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) colors.text else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HairIcon(glyph, ink, Modifier.size(19.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = TvType.row.copy(fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium), color = ink, maxLines = 1)
    }
}

/** Что играет: внизу полосы, «ОК» открывает плеер. */
@Composable
private fun NowCard(song: SongItem, playing: Boolean, onClick: () -> Unit) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val ink = if (focused) colors.background else colors.text
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) colors.text else colors.text.copy(alpha = 0.07f))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(song.thumbnailUrl, Thumbnails.ROW, Modifier.size(38.dp), outlined = false)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, style = TvType.small.copy(fontWeight = FontWeight.Medium), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, style = TvType.small.copy(fontSize = 11.sp), color = ink.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!playing) HairIcon(HairGlyph.PAUSE, ink, Modifier.size(14.dp))
    }
}

// ---- Главная

@Composable
private fun TvHome(library: LibraryViewModel, playingId: String?, open: (TvPage) -> Unit, onPlay: () -> Unit) {
    val home: HomeViewModel = hiltViewModel()
    val colors = LocalW0yColors.current
    val dial by library.speedDial.collectAsStateWithLifecycle()
    val recent by library.recent.collectAsStateWithLifecycle()
    val playlists by library.playlists.collectAsStateWithLifecycle()
    val covers by library.playlistCovers.collectAsStateWithLifecycle()
    val shelves by home.shelves.collectAsStateWithLifecycle()
    val blocks by home.blocks.collectAsStateWithLifecycle()
    val failed by home.failed.collectAsStateWithLifecycle()
    val loading by home.loading.collectAsStateWithLifecycle()
    val songs = dial.mapNotNull { it.song }
    val quick = blocks.quickPicks.map { it.song }
    val found = blocks.discoveries.map { it.song }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = TvEdgeV, bottom = TvEdgeV)) {
        if (quick.isNotEmpty()) item(key = "quick") {
            TvShelf(stringResource(R.string.tv_quick), quick) { i, s -> TvCard(s.title, s.artist, s.thumbnailUrl, { home.playRecs(blocks.quickPicks, i); onPlay() }, playing = s.id == playingId) }
        }
        if (recent.isNotEmpty()) item(key = "recent") {
            TvShelf(stringResource(R.string.tv_recent), recent.take(20)) { i, s -> TvCard(s.title, s.artist, s.thumbnailUrl, { library.play(recent, i); onPlay() }, playing = s.id == playingId) }
        }
        if (playlists.isNotEmpty()) item(key = "playlists") {
            TvShelf(sentence(stringResource(R.string.library_playlists)), playlists) { _, p -> TvCard(p.name, null, covers[p.id], { open(TvPage.Mine(LibraryRoute.Local(p.id), p.name, covers[p.id])) }) }
        }
        if (songs.isNotEmpty()) item(key = "often") {
            TvShelf(stringResource(R.string.tv_often), songs) { i, s -> TvCard(s.title, s.artist, s.thumbnailUrl, { library.play(songs, i); onPlay() }, playing = s.id == playingId) }
        }
        if (found.isNotEmpty()) item(key = "found") {
            TvShelf(stringResource(R.string.tv_discover), found) { i, s -> TvCard(s.title, s.artist, s.thumbnailUrl, { home.playRecs(blocks.discoveries, i); onPlay() }, playing = s.id == playingId) }
        }
        itemsIndexed(shelves, key = { i, _ -> "shelf-$i" }) { _, shelf ->
            when {
                shelf.songs.isNotEmpty() -> TvShelf(shelf.title, shelf.songs) { i, s -> TvCard(s.title, s.artist, s.thumbnailUrl, { home.play(shelf.songs, i); onPlay() }, playing = s.id == playingId) }
                shelf.cards.isNotEmpty() -> TvShelf(shelf.title, shelf.cards) { _, c -> TvCard(c.title, c.subtitle, c.thumbnailUrl, { open(TvPage.Album(c)) }) }
                else -> TvShelf(shelf.title, shelf.artists) { _, a -> TvCard(a.name, a.subtitle, a.thumbnailUrl, { open(TvPage.Artist(a)) }, circle = true) }
            }
        }
        if (shelves.isEmpty() && (loading || failed)) item(key = "state") {
            Column(Modifier.padding(start = 24.dp, top = 12.dp)) {
                Text(stringResource(if (loading) R.string.common_loading else R.string.tv_no_network), style = TvType.row, color = colors.textMuted)
                if (failed && !loading) {
                    Spacer(Modifier.height(12.dp))
                    TvButton(sentence(stringResource(R.string.common_retry)), home::refresh)
                }
            }
        }
    }
}

// ---- Поиск

@Composable
private fun TvSearch(playingId: String?, open: (TvPage) -> Unit, onPlay: () -> Unit) {
    val search: SearchViewModel = hiltViewModel()
    val colors = LocalW0yColors.current
    val query by search.query.collectAsStateWithLifecycle()
    val filter by search.filter.collectAsStateWithLifecycle()
    val state by search.state.collectAsStateWithLifecycle()
    val before by search.recentQueries.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    var typing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(start = 24.dp, end = TvEdge, top = TvEdgeV)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (typing) colors.text else colors.text.copy(alpha = 0.08f))
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val ink = if (typing) colors.background else colors.text
            HairIcon(HairGlyph.SEARCH, ink, Modifier.size(18.dp))
            Spacer(Modifier.width(14.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(stringResource(R.string.search_placeholder), style = TvType.section.copy(fontWeight = FontWeight.Medium), color = ink.copy(alpha = 0.55f), maxLines = 1)
                BasicTextField(
                    value = query,
                    onValueChange = search::onQueryChange,
                    singleLine = true,
                    textStyle = TvType.section.copy(color = ink, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search.submit(); focus.moveFocus(FocusDirection.Down) }),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag("tv-search")
                            .onFocusChanged { typing = it.isFocused }
                            // Поле съедает стрелки для курсора; вниз и вверх с пульта должны уводить из него.
                            .onPreviewKeyEvent { e ->
                                when {
                                    e.type != KeyEventType.KeyDown -> false
                                    e.key == Key.DirectionDown -> focus.moveFocus(FocusDirection.Down)
                                    e.key == Key.DirectionLeft && query.isEmpty() -> focus.moveFocus(FocusDirection.Left)
                                    else -> false
                                }
                            },
                )
            }
        }
        Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(SearchFilter.SONGS, SearchFilter.ALBUMS, SearchFilter.ARTISTS, SearchFilter.VIDEOS).forEach { f ->
                TvButton(sentence(stringResource(f.label)), { search.onFilterChange(f) }, active = f == filter)
            }
        }
        when (val s = state) {
            SearchState.Idle ->
                LazyColumn(contentPadding = PaddingValues(bottom = TvEdgeV), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(before.take(8)) { _, q -> TvButton(q, { search.submit(q) }, glyph = HairGlyph.TIMER) }
                }

            SearchState.Loading -> TvNote(stringResource(R.string.common_loading))

            SearchState.Empty -> TvNote(stringResource(R.string.search_nothing))

            is SearchState.Error -> {
                TvNote(stringResource(R.string.search_failed))
                TvButton(sentence(stringResource(R.string.common_retry)), search::retry)
            }

            is SearchState.Results ->
                LazyColumn(contentPadding = PaddingValues(bottom = TvEdgeV)) {
                    if (s.artists.isNotEmpty()) item(key = "artists") {
                        TvPlainRow(s.artists) { a -> TvCard(a.name, a.subtitle, a.thumbnailUrl, { open(TvPage.Artist(a)) }, circle = true) }
                    }
                    if (s.albums.isNotEmpty()) {
                        // Альбомов много, поэтому сеткой по пять, а не одной длинной лентой.
                        itemsIndexed(s.albums.chunked(5)) { _, line ->
                            Row(Modifier.padding(top = 10.dp, bottom = 14.dp, start = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                line.forEach { c -> TvCard(c.title, c.subtitle, c.thumbnailUrl, { open(TvPage.Album(c)) }, side = 120.dp) }
                            }
                        }
                    }
                    itemsIndexed(s.songs) { i, song -> TvSongRow(song, { search.playFrom(s.songs, i); onPlay() }, playing = song.id == playingId) }
                }
        }
    }
}

@Composable
private fun <T> TvPlainRow(items: List<T>, card: @Composable (T) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) { itemsIndexed(items) { _, it -> card(it) } }
}

@Composable
private fun TvNote(text: String) {
    Text(text, style = TvType.row, color = LocalW0yColors.current.textMuted, modifier = Modifier.padding(vertical = 14.dp))
}

// ---- Моё

@Composable
private fun TvLibrary(library: LibraryViewModel, shell: ShellViewModel, open: (TvPage) -> Unit, onLogin: () -> Unit) {
    val liked by library.liked.collectAsStateWithLifecycle()
    val recent by library.recent.collectAsStateWithLifecycle()
    val downloaded by library.downloaded.collectAsStateWithLifecycle()
    val playlists by library.playlists.collectAsStateWithLifecycle()
    val covers by library.playlistCovers.collectAsStateWithLifecycle()
    val albums by library.accountAlbums.collectAsStateWithLifecycle()
    val signedIn by library.isSignedIn.collectAsStateWithLifecycle()
    val name by library.accountName.collectAsStateWithLifecycle()
    val syncing by library.syncing.collectAsStateWithLifecycle()
    LaunchedEffect(signedIn) { if (signedIn) library.sync(force = false) }
    val likesTitle = sentence(stringResource(R.string.library_likes))
    val historyTitle = sentence(stringResource(R.string.library_history))
    val savedTitle = sentence(stringResource(R.string.library_downloaded))
    val mine =
        listOfNotNull(
            TvPage.Mine(LibraryRoute.Liked, likesTitle, liked.firstOrNull()?.thumbnailUrl) to liked.size,
            TvPage.Mine(LibraryRoute.History, historyTitle, recent.firstOrNull()?.thumbnailUrl) to recent.size,
            if (downloaded.isEmpty()) null else TvPage.Mine(LibraryRoute.Downloads, savedTitle, downloaded.firstOrNull()?.thumbnailUrl) to downloaded.size,
        )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = TvEdgeV, bottom = TvEdgeV)) {
        item(key = "mine") {
            TvShelf(sentence(stringResource(R.string.tab_library)), mine) { _, (page, count) ->
                TvCard(page.title, stringResource(R.string.collection_meta_tracks, count), page.cover, { open(page) })
            }
        }
        if (playlists.isNotEmpty()) item(key = "playlists") {
            TvShelf(sentence(stringResource(R.string.library_playlists)), playlists) { _, p -> TvCard(p.name, null, covers[p.id], { open(TvPage.Mine(LibraryRoute.Local(p.id), p.name, covers[p.id])) }) }
        }
        if (albums.isNotEmpty()) item(key = "albums") {
            TvShelf(sentence(stringResource(R.string.library_albums)), albums) { _, c -> TvCard(c.title, c.subtitle, c.thumbnailUrl, { open(TvPage.Album(c)) }) }
        }
        item(key = "account") {
            Column(Modifier.padding(start = 24.dp, end = TvEdge, top = 8.dp)) {
                Text(if (signedIn) name ?: stringResource(R.string.library_signed_in) else stringResource(R.string.library_sign_in_hint), style = TvType.row, color = LocalW0yColors.current.textMuted)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (signedIn) {
                        TvButton(sentence(stringResource(if (syncing) R.string.library_syncing else R.string.library_sync)), { if (!syncing) library.sync() }, glyph = HairGlyph.SYNC)
                        TvButton(sentence(stringResource(R.string.library_sign_out)), { library.signOut() })
                    } else {
                        TvButton(sentence(stringResource(R.string.library_sign_in)), onLogin, glyph = HairGlyph.ARTIST)
                    }
                }
                Spacer(Modifier.height(26.dp))
                TvUpdate(shell)
            }
        }
    }
}

@Composable
private fun TvUpdate(shell: ShellViewModel) {
    val colors = LocalW0yColors.current
    val update by shell.updateState.collectAsStateWithLifecycle()
    val text =
        when (val u = update) {
            is UpdateState.Available -> stringResource(R.string.update_desc_available, u.info.label, BuildConfig.VERSION_NAME)
            is UpdateState.Downloading -> stringResource(R.string.update_desc_downloading, u.info.label, if (u.total > 0) (u.done * 100 / u.total).toInt() else 0)
            is UpdateState.Ready -> stringResource(R.string.update_desc_ready, u.info.label)
            UpdateState.Checking -> stringResource(R.string.update_desc_checking)
            UpdateState.UpToDate -> stringResource(R.string.update_desc_latest, BuildConfig.VERSION_NAME)
            else -> stringResource(R.string.update_desc_idle, BuildConfig.VERSION_NAME)
        }
    Text(text, style = TvType.small, color = colors.textMuted)
    Spacer(Modifier.height(10.dp))
    when (val u = update) {
        is UpdateState.Available -> TvButton(stringResource(R.string.update_btn_update), { shell.downloadUpdate(u.info) }, glyph = HairGlyph.DOWNLOAD)
        is UpdateState.Ready -> TvButton(stringResource(R.string.update_btn_install), { shell.installUpdate(u.file) }, glyph = HairGlyph.CHECK)
        is UpdateState.Downloading, UpdateState.Checking -> Unit
        else -> TvButton(stringResource(R.string.update_btn_check), { shell.checkUpdates() }, glyph = HairGlyph.SYNC)
    }
}

// ---- Подборка

@Composable
private fun TvPageScreen(page: TvPage, library: LibraryViewModel, playingId: String?, open: (TvPage) -> Unit, onPlay: () -> Unit) {
    when (page) {
        is TvPage.Mine -> {
            LaunchedEffect(page) { library.open(page.route) }
            val songs by
                when (page.route) {
                    LibraryRoute.Liked -> library.liked
                    LibraryRoute.History -> library.recent
                    LibraryRoute.Downloads -> library.downloaded
                    else -> library.currentPlaylistSongs
                }.collectAsStateWithLifecycle()
            TvCollection(page.title, null, page.cover ?: songs.firstOrNull()?.thumbnailUrl, songs, false, playingId, { i -> library.playCollection(songs, i); onPlay() }, { library.playCollection(songs.shuffled(), 0); onPlay() })
        }

        is TvPage.Album -> {
            val browse: BrowseViewModel = hiltViewModel(key = "tv-" + page.card.browseId)
            LaunchedEffect(page) { browse.loadAlbum(page.card.browseId) }
            val album by browse.album.collectAsStateWithLifecycle()
            val error by browse.error.collectAsStateWithLifecycle()
            val songs = album?.songs.orEmpty()
            TvCollection(page.card.title, album?.subtitle ?: page.card.subtitle, album?.thumbnailUrl ?: page.card.thumbnailUrl, songs, album == null && error == null, playingId, { i -> browse.playCollection(songs, i); onPlay() }, { browse.shuffle(songs); onPlay() }, error = error, onRetry = { browse.retry(page.card.browseId, isArtist = false) })
        }

        is TvPage.Artist -> {
            val browse: BrowseViewModel = hiltViewModel(key = "tv-" + page.card.browseId)
            LaunchedEffect(page) { browse.loadArtist(page.card.browseId) }
            val artist by browse.artist.collectAsStateWithLifecycle()
            val error by browse.error.collectAsStateWithLifecycle()
            val songs = artist?.songs.orEmpty()
            TvCollection(page.card.name, artist?.subtitle ?: page.card.subtitle, artist?.thumbnailUrl ?: page.card.thumbnailUrl, songs, artist == null && error == null, playingId, { i -> browse.play(songs, i); onPlay() }, { browse.shuffle(songs); onPlay() }, circle = true, error = error, onRetry = { browse.retry(page.card.browseId, isArtist = true) }) {
                val releases = artist?.releases.orEmpty()
                if (releases.isNotEmpty()) TvPlainRow(releases) { c -> TvCard(c.title, c.subtitle, c.thumbnailUrl, { open(TvPage.Album(c)) }, side = 116.dp) }
            }
        }
    }
}

@Composable
internal fun TvCollection(
    title: String,
    subtitle: String?,
    cover: String?,
    songs: List<SongItem>,
    loading: Boolean,
    playingId: String?,
    onPlay: (Int) -> Unit,
    onShuffle: () -> Unit,
    circle: Boolean = false,
    error: String? = null,
    onRetry: () -> Unit = {},
    footer: (@Composable () -> Unit)? = null,
) {
    val colors = LocalW0yColors.current
    val play = remember { FocusRequester() }
    // Список пришёл: пульт сразу стоит на «Включить».
    LaunchedEffect(songs.isNotEmpty()) {
        if (songs.isNotEmpty()) {
            delay(60)
            runCatching { play.requestFocus() }
        }
    }
    Row(Modifier.fillMaxSize().padding(start = 24.dp, end = TvEdge)) {
        Column(Modifier.width(236.dp).fillMaxHeight().padding(vertical = TvEdgeV)) {
            CoverImage(cover, Thumbnails.HERO, Modifier.size(200.dp), circle = circle, outlined = false)
            Spacer(Modifier.height(18.dp))
            Text(title, style = TvType.title.copy(fontSize = 24.sp, lineHeight = 29.sp), color = colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = TvType.small, color = colors.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(16.dp))
            if (songs.isNotEmpty()) {
                TvButton(sentence(stringResource(R.string.album_play)), { onPlay(0) }, Modifier.focusRequester(play), glyph = HairGlyph.PLAY)
                Spacer(Modifier.height(8.dp))
                TvButton(sentence(stringResource(R.string.queue_mode_shuffle)), onShuffle, glyph = HairGlyph.SHUFFLE)
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(vertical = TvEdgeV)) {
            if (songs.isEmpty()) item(key = "note") {
                TvNote(error ?: stringResource(if (loading) R.string.common_loading else R.string.library_empty_text))
                if (error != null) TvButton(sentence(stringResource(R.string.common_retry)), onRetry)
            }
            itemsIndexed(songs) { i, song -> TvSongRow(song, { onPlay(i) }, playing = song.id == playingId) }
            if (footer != null) item(key = "footer") { footer() }
        }
    }
}
