package com.texfi.w0y.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.texfi.w0y.R
import com.texfi.w0y.data.ArtistCard
import com.texfi.w0y.data.PlaylistCard
import com.texfi.w0y.data.Shelf
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.data.Thumbnails
import com.texfi.w0y.recs.HomeBlocks
import com.texfi.w0y.ui.components.CoverImage
import com.texfi.w0y.ui.components.Gutter
import com.texfi.w0y.ui.components.HairIconButton
import com.texfi.w0y.ui.components.HairPlayingMark
import com.texfi.w0y.ui.components.LocalPlayingSongId
import com.texfi.w0y.ui.components.LocalSongActions
import com.texfi.w0y.ui.components.pickSource
import com.texfi.w0y.ui.components.pressScale
import com.texfi.w0y.ui.icons.HairGlyph
import com.texfi.w0y.ui.theme.Contrast
import com.texfi.w0y.ui.theme.GeologicaFamily
import com.texfi.w0y.ui.theme.LocalW0yColors
import com.texfi.w0y.ui.theme.HairTokens
import com.texfi.w0y.ui.theme.hairLook

/**
 * Главная с островами. Строится как у Apple Music: крупные заголовки разделов, большие
 * квадратные обложки по две на экран и списки треков с тонкими линиями. Разделов немного и
 * у страницы есть конец: быстрый набор, «Продолжить», «Быстрый выбор», свои плейлисты,
 * подборки по вкусу и не больше двух лент YouTube. В подборках трек не повторяется, и
 * включённый трек остаётся на своём месте.
 *
 * Разделы появляются один раз — когда страница собралась. При прокрутке назад они стоят на
 * месте: раньше лента заново выезжала снизу каждый раз, как попадала на экран, и прокрутка
 * дёргалась.
 */
@Composable
internal fun HomeFeed(
    header: @Composable () -> Unit,
    dial: @Composable () -> Unit,
    recent: List<SongItem>,
    onPlayRecent: (List<SongItem>, Int) -> Unit,
    blocks: HomeBlocks,
    shelves: List<Shelf>,
    showShelves: Boolean,
    myPlaylists: (@Composable () -> Unit)?,
    onPlay: (List<SongItem>, Int) -> Unit,
    onOpenCard: (PlaylistCard) -> Unit,
    onOpenArtist: (ArtistCard) -> Unit,
    contentPadding: PaddingValues,
) {
    // Что уже показано выше по странице: ниже это не повторяется.
    // Подборки без повторов между собой. Считаются только от самих подборок: то, что ты включил,
    // их не меняет — нажатый трек остаётся на своём месте, а не уезжает в «Продолжить».
    val sections =
        remember(blocks, shelves, showShelves) {
            val seen = HashSet<String>()
            fun fresh(list: List<SongItem>): List<SongItem> = list.filter { seen.add(it.id) }
            val seenCards = HashSet<String>()
            fun freshCards(list: List<PlaylistCard>): List<PlaylistCard> = list.filter { seenCards.add(it.browseId) }
            val quickSource = blocks.quickPicks.map { it.song }.ifEmpty { shelves.firstOrNull { it.songs.isNotEmpty() }?.songs.orEmpty() }
            FeedSections(
                quick = fresh(quickSource),
                forgotten = fresh(blocks.forgotten.map { it.song }),
                discoveries = fresh(blocks.discoveries.map { it.song }),
                timeOfDay = fresh(blocks.timeOfDay.map { it.song }),
                releases = freshCards(blocks.releases),
                shelves =
                    if (!showShelves) {
                        emptyList()
                    } else {
                        shelves
                            .map { shelf -> shelf.copy(songs = fresh(shelf.songs), cards = freshCards(shelf.cards)) }
                            .filter { it.songs.size >= 2 || it.cards.size >= 2 || it.artists.size >= 2 }
                            .take(SHELVES_MAX)
                    },
            )
        }
    // «Продолжить» — просто недавнее; подборки ниже у него ничего не отнимают, и наоборот.
    val continueList = remember(recent) { recent.distinctBy { it.id }.take(RECENT_MAX) }
    val shown = remember { HashSet<String>() }
    LazyColumn(Modifier.fillMaxSize().testTag("home-feed"), contentPadding = contentPadding) {
        item(key = "header", contentType = "header") { header() }
        item(key = "dial-title", contentType = "title") { FeedTitle(stringResource(R.string.home_t_dial)) }
        item(key = "dial", contentType = "dial") { dial() }

        coverRow("recent", R.string.home_t_continue, continueList, shown, onPlayRecent)
        // Первый запуск: истории ещё нет, и «Быстрый выбор» встаёт рядом больших обложек,
        // иначе сверху была бы одна сетка и список, как на старой главной.
        if (continueList.isEmpty()) {
            coverRow("quick-big", R.string.home_quick_picks, sections.quick, shown, onPlay)
        } else {
            songList("quick", R.string.home_quick_picks, sections.quick, shown, onPlay)
        }
        if (myPlaylists != null) {
            item(key = "my-playlists", contentType = "playlists") {
                Box(Modifier.firstShow("my-playlists", shown)) { myPlaylists() }
            }
        }
        coverRow("forgotten", R.string.home_block_forgotten, sections.forgotten, shown, onPlay)
        songList("discoveries", R.string.home_block_discoveries, sections.discoveries, shown, onPlay)
        coverRow("time", R.string.home_block_time, sections.timeOfDay, shown, onPlay)
        cardRow("releases", stringResourceKey = R.string.home_block_releases, title = null, cards = sections.releases, shown = shown, onOpen = onOpenCard)
        sections.shelves.forEach { shelf ->
            val key = "shelf-${shelf.title}"
            if (shelf.songs.isNotEmpty()) songList(key, null, shelf.songs, shown, onPlay, title = shelf.title)
            if (shelf.cards.isNotEmpty()) cardRow("$key-cards", null, if (shelf.songs.isEmpty()) shelf.title else null, shelf.cards, shown, onOpenCard)
            if (shelf.artists.isNotEmpty()) artistRow("$key-artists", if (shelf.songs.isEmpty() && shelf.cards.isEmpty()) shelf.title else null, shelf.artists, shown, onOpenArtist)
        }
        item(key = "end", contentType = "end") { Spacer(Modifier.height(24.dp)) }
    }
}

private class FeedSections(
    val quick: List<SongItem>,
    val forgotten: List<SongItem>,
    val discoveries: List<SongItem>,
    val timeOfDay: List<SongItem>,
    val releases: List<PlaylistCard>,
    val shelves: List<Shelf>,
)

/** Заголовок раздела: крупно и жирно, как у Apple Music; справа — действие, если есть. */
@Composable
internal fun FeedTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val colors = LocalW0yColors.current
    Row(
        modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 30.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = GeologicaFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp, letterSpacing = (-0.4).sp),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (action != null) action()
    }
}

/** Ряд больших квадратных обложек: две на экран и край третьей — видно, что дальше есть ещё. */
private fun LazyListScope.coverRow(
    key: String,
    title: Int,
    songs: List<SongItem>,
    shown: MutableSet<String>,
    onPlay: (List<SongItem>, Int) -> Unit,
) {
    if (songs.size < 2) return
    item(key = key, contentType = "cover-row") {
        Column(Modifier.firstShow(key, shown)) {
            FeedTitle(stringResource(title))
            BigRow(songs.size) { index, width ->
                val song = songs[index]
                BigCover(song.thumbnailUrl, song.title, song.artist, width, playingId = song.id) { onPlay(songs, index) }
            }
        }
    }
}

private fun LazyListScope.cardRow(
    key: String,
    stringResourceKey: Int?,
    title: String?,
    cards: List<PlaylistCard>,
    shown: MutableSet<String>,
    onOpen: (PlaylistCard) -> Unit,
) {
    if (cards.isEmpty()) return
    item(key = key, contentType = "cover-row") {
        Column(Modifier.firstShow(key, shown)) {
            val name = title ?: stringResourceKey?.let { stringResource(it) }
            if (name != null) FeedTitle(name) else Spacer(Modifier.height(16.dp))
            BigRow(cards.size) { index, width ->
                val card = cards[index]
                val sub = card.subtitle ?: stringResource(if (card.isAlbum) R.string.card_album else R.string.card_playlist)
                BigCover(card.thumbnailUrl, card.title, sub, width) { onOpen(card) }
            }
        }
    }
}

private fun LazyListScope.artistRow(
    key: String,
    title: String?,
    artists: List<ArtistCard>,
    shown: MutableSet<String>,
    onOpen: (ArtistCard) -> Unit,
) {
    item(key = key, contentType = "cover-row") {
        Column(Modifier.firstShow(key, shown)) {
            if (title != null) FeedTitle(title) else Spacer(Modifier.height(16.dp))
            BigRow(artists.size) { index, width ->
                val artist = artists[index]
                BigCover(artist.thumbnailUrl, artist.name, null, width, circle = true) { onOpen(artist) }
            }
        }
    }
}

@Composable
private fun BigRow(count: Int, cell: @Composable (index: Int, width: Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Две обложки и краешек третьей.
        val width = (maxWidth - Gutter - BIG_GAP * 2) / 2.18f
        val state = rememberLazyListState()
        LazyRow(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start),
            contentPadding = PaddingValues(horizontal = Gutter),
            horizontalArrangement = Arrangement.spacedBy(BIG_GAP),
        ) {
            items(count, key = { it }) { index -> cell(index, width) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BigCover(
    url: String?,
    title: String,
    subtitle: String?,
    width: Dp,
    circle: Boolean = false,
    playingId: String? = null,
    onClick: () -> Unit,
) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val playing = playingId != null && playingId == LocalPlayingSongId.current
    val source = com.texfi.w0y.ui.components.rememberPickSource()
    val launch = com.texfi.w0y.ui.components.rememberPickLauncher()
    Column(
        Modifier
            .width(width)
            .pressScale(interaction, pressed = 0.97f)
            .combinedClickable(interactionSource = interaction, indication = null) {
                // Трек — обложка летит в мини-плеер; альбом и артист открывают страницу.
                if (playingId != null) launch(playingId, url, source, 44.dp, com.texfi.w0y.data.Thumbnails.TILE)
                onClick()
            },
    ) {
        Box(Modifier.size(width).pickSource(source)) {
            CoverImage(url = url, px = Thumbnails.TILE, circle = circle, modifier = Modifier.size(width))
            if (playing) HairPlayingMark(Modifier.size(width), rect = false)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
            color = if (playing) Contrast.ensure(colors.accent, colors.background) else colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Место под вторую строку есть всегда: ряд одной высоты и не прыгает.
        Text(
            subtitle.orEmpty(),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Список треков колонками по четыре, как «Best New Songs» у Apple Music: строки разделены
 * тонкой линией от начала названия, колонки листаются вбок и встают по краю. Справа от
 * заголовка — «слушать всё».
 */
private fun LazyListScope.songList(
    key: String,
    titleRes: Int?,
    songs: List<SongItem>,
    shown: MutableSet<String>,
    onPlay: (List<SongItem>, Int) -> Unit,
    title: String? = null,
) {
    if (songs.size < 2) return
    item(key = key, contentType = "song-list") {
        val colors = LocalW0yColors.current
        val actions = LocalSongActions.current
        val columns = remember(songs) { songs.withIndex().chunked(LIST_ROWS) }
        Column(Modifier.firstShow(key, shown).testTag(if (key == "quick") "quick-picks" else "list-$key")) {
            val tone = Contrast.ensure(colors.accent, colors.background)
            FeedTitle(title ?: stringResource(titleRes!!)) {
                Text(
                    stringResource(R.string.home_play_all),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = tone,
                    maxLines = 1,
                    modifier =
                        Modifier
                            .combinedClickable(onClick = { onPlay(songs, 0) })
                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp)
                            .testTag(if (key == "quick") "quick-picks-play-all" else "play-all-$key"),
                )
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val peek = if (columns.size > 1) 34.dp else 0.dp
                val columnWidth = maxWidth - Gutter * 2 - peek
                val state = rememberLazyListState()
                LazyRow(
                    state = state,
                    flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start),
                    contentPadding = PaddingValues(horizontal = Gutter),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(columns, key = { i, _ -> i }) { _, column ->
                        Column(Modifier.width(columnWidth)) {
                            column.forEachIndexed { i, (index, song) ->
                                ListRow(
                                    song = song,
                                    divider = i < column.size - 1,
                                    onClick = { onPlay(songs, index) },
                                    onMenu = actions?.let { host -> { host.openMenu(song) } },
                                    modifier = Modifier.testTag(if (key == "quick") "quick-pick-$index" else "row-$key-$index"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListRow(song: SongItem, divider: Boolean, onClick: () -> Unit, onMenu: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val playing = song.id == LocalPlayingSongId.current
    val source = com.texfi.w0y.ui.components.rememberPickSource()
    val launch = com.texfi.w0y.ui.components.rememberPickLauncher()
    Row(
        modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .pressScale(interaction, pressed = 0.98f)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    launch(song.id, song.thumbnailUrl, source, 44.dp, com.texfi.w0y.data.Thumbnails.ROW)
                    onClick()
                },
                onLongClick = onMenu,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).pickSource(source)) {
            CoverImage(url = song.thumbnailUrl, px = Thumbnails.ROW, modifier = Modifier.size(52.dp))
            if (playing) HairPlayingMark(Modifier.size(52.dp), rect = false)
        }
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f).height(ROW_HEIGHT)) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 19.sp),
                        color = if (playing) Contrast.ensure(colors.accent, colors.background) else colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    // Без числа прослушиваний и просмотров: что включить, оно не подсказывает.
                    Text(
                        song.artist,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 17.sp),
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onMenu != null) HairIconButton(HairGlyph.DOTS, stringResource(R.string.row_menu_more), onMenu, size = 20.dp)
            }
            if (divider) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(hairLook.line).background(colors.text.copy(alpha = 0.08f)))
            }
        }
    }
}

/**
 * Раздел проявляется и чуть поднимается один раз за жизнь страницы. Ушёл за край и вернулся —
 * стоит на месте, без повторной анимации: именно повтор делал прокрутку дёрганой.
 */
@Composable
private fun Modifier.firstShow(key: String, shown: MutableSet<String>): Modifier {
    val moves = hairLook.motion.moves
    val first = remember(key) { moves && key !in shown }
    val progress = remember(key) { Animatable(if (first) 0f else 1f) }
    LaunchedEffect(key) {
        shown += key
        if (first) progress.animateTo(1f, androidx.compose.animation.core.tween(HairTokens.MID_MS, easing = HairTokens.EaseOut))
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 14.dp.toPx()
    }
}

private val BIG_GAP = 12.dp
private val ROW_HEIGHT = 66.dp
private const val LIST_ROWS = 4
private const val RECENT_MAX = 12
private const val SHELVES_MAX = 2
