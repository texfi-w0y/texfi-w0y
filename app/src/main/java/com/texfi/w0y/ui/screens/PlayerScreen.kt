package com.texfi.w0y.ui.screens

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.verticalScroll
import com.texfi.w0y.ui.theme.styledClip
import com.texfi.w0y.ui.theme.styledBorder
import androidx.compose.foundation.gestures.detectTapGestures
import com.texfi.w0y.ui.components.forUi
import com.texfi.w0y.ui.components.Visualizer
import com.texfi.w0y.ui.components.LyricsView
import com.texfi.w0y.data.LyricsSize
import com.texfi.w0y.data.PlayerArt
import androidx.activity.compose.BackHandler
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.texfi.w0y.ui.components.SwipeRow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import com.texfi.w0y.ui.theme.drawGrain
import com.texfi.w0y.ui.theme.screenBackdrop
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Color
import com.texfi.w0y.ui.theme.asLabel
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import com.texfi.w0y.R
import com.texfi.w0y.data.QueueMode
import com.texfi.w0y.data.EditKind
import com.texfi.w0y.data.Reverb
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.data.SoundPreset
import com.texfi.w0y.ui.components.PixelSlider
import com.texfi.w0y.data.Thumbnails
import com.texfi.w0y.playback.OutputKind
import androidx.compose.ui.graphics.graphicsLayer
import com.texfi.w0y.ui.components.Buzz
import com.texfi.w0y.ui.components.DownloadButton
import com.texfi.w0y.ui.components.AddToPlaylistPanel
import com.texfi.w0y.ui.components.CoverImage
import com.texfi.w0y.ui.components.ExplicitBadge
import com.texfi.w0y.ui.components.PixelButton
import com.texfi.w0y.ui.components.holdToDrag
import com.texfi.w0y.ui.components.PixelSegmented
import com.texfi.w0y.ui.components.PixelSprite
import com.texfi.w0y.ui.components.PlayPauseButton
import com.texfi.w0y.ui.components.SpriteButton
import com.texfi.w0y.ui.components.Sprites
import com.texfi.w0y.ui.components.TransportButton
import com.texfi.w0y.ui.components.VersionBadge
import com.texfi.w0y.ui.components.asGlow
import com.texfi.w0y.ui.components.rememberCoverTint
import com.texfi.w0y.ui.nav.BrowseRoute
import com.texfi.w0y.ui.nav.LocalBrowseNavigator
import com.texfi.w0y.ui.theme.LocalW0yColors
import com.texfi.w0y.ui.theme.PixelSectionLabel
import kotlinx.coroutines.delay

/** Что показано под управлением. Три вкладки вместо одной длинной простыни. */
private enum class PlayerTab(@StringRes val label: Int) {
    QUEUE(R.string.player_queue),
    LYRICS(R.string.player_lyrics),
    SOUND(R.string.player_sound),
}

/**
 * Полноэкранный плеер.
 *
 * Раньше это была одна колонка на пять экранов прокрутки: очередь лежала
 * за звучанием и лирикой, и добраться до неё во время прослушивания было
 * невозможно. Теперь под управлением три вкладки, а их полоса липнет к
 * верху, пока список едет под ней. Обложку можно смахнуть в сторону —
 * это то движение, которым трек переключают, не глядя на экран.
 *
 * Полоса прогресса пиксельная и тянется пальцем; во время перетаскивания
 * показывается позиция пальца, а не то, что сейчас у плеера, — иначе
 * ползунок «дёргается» назад между кадрами.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayerScreen(
    onCollapse: () -> Unit,
    onStand: () -> Unit = {},
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val colors = LocalW0yColors.current
    val haptic = com.texfi.w0y.ui.components.rememberHaptics()
    val navigator = LocalBrowseNavigator.current
    val state by viewModel.player.state.collectAsStateWithLifecycle()
    // Перетаскивание очереди: какая строка поднята и насколько сдвинута.
    // Ключи строк — id трека (с номером повтора), а не позиция: иначе при
    // каждой перестановке строка «менялась» бы на новую и жест обрывался.
    var dragFrom by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var rowPx by remember { mutableFloatStateOf(0f) }
    val queueKeys =
        remember(state.queue) {
            val seen = HashMap<String, Int>()
            state.queue.map { song ->
                val n = seen.merge(song.id, 1, Int::plus) ?: 1
                "q-${song.id}-$n"
            }
        }
    val liked by viewModel.isLiked.collectAsStateWithLifecycle()
    val pinned by viewModel.isPinned.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val queueMode by viewModel.queueMode.collectAsStateWithLifecycle()
    val radioLoading by viewModel.loadingRadio.collectAsStateWithLifecycle()
    val findingClean by viewModel.findingClean.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val translation by viewModel.translation.collectAsStateWithLifecycle()
    val lyricsLang by viewModel.lyricsLang.collectAsStateWithLifecycle()
    val translating by viewModel.translating.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val sleepLeft by viewModel.player.sleepRemainingMs.collectAsStateWithLifecycle()
    val songPlaylists by viewModel.songPlaylists.collectAsStateWithLifecycle()
    val output by viewModel.activeOutput.collectAsStateWithLifecycle()
    val trackSound by viewModel.trackSound.collectAsStateWithLifecycle()
    val effectiveSound by viewModel.effectiveSound.collectAsStateWithLifecycle()
    val sleepAfterTrack by viewModel.player.sleepAfterTrack.collectAsStateWithLifecycle()
    val shareFile by viewModel.shareFile.collectAsStateWithLifecycle()
    val sharing by viewModel.sharing.collectAsStateWithLifecycle()
    val edit by viewModel.edit.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val current = state.song ?: return
    val lyricsLoading by viewModel.lyricsLoading.collectAsStateWithLifecycle()
    val details by viewModel.details.collectAsStateWithLifecycle()
    LaunchedEffect(current.id) { viewModel.ensureDetails(current) }
    val song =
        details?.takeIf { it.id == current.id }?.let { d ->
            current.copy(
                artists = current.artists.ifEmpty { d.artists },
                artistId = current.artistId ?: d.artistId,
                albumId = current.albumId ?: d.albumId,
                album = current.album ?: d.album,
            )
        } ?: current

    // Карточка уходит через системное окно выбора: куда именно её отправить,
    // решает человек, а не приложение.
    LaunchedEffect(shareFile) {
        val file = shareFile ?: return@LaunchedEffect
        runCatching {
            val uri =
                FileProvider.getUriForFile(context, "${context.packageName}.share", file)
            val send =
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, "${song.title} — ${song.artist}")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            context.startActivity(Intent.createChooser(send, null))
        }
        viewModel.consumeShare()
    }

    var position by remember { mutableLongStateOf(0L) }
    var dragPosition by remember { mutableStateOf<Long?>(null) }
    var showPlaylists by remember { mutableStateOf(false) }
    // Одна открытая панель за раз: таймер сна, очередь с «похожим» или «ещё».
    var panel by remember { mutableStateOf<PlayerPanel?>(null) }
    var queueTab by remember { mutableStateOf(PlayerPanelMemory.queueTab) }
    var moreTab by remember { mutableStateOf(PlayerPanelMemory.moreTab) }
    val similar by viewModel.similar.collectAsStateWithLifecycle()
    val similarLoading by viewModel.similarLoading.collectAsStateWithLifecycle()
    var newPlaylistName by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(PlayerTab.QUEUE) }
    var lyricsFull by remember { mutableStateOf(false) }
    val art = settings.playerArt
    // Что вместо обложки: текст и видео живут только на этом треке, визуализатор — в настройке.
    var lyricsOn by remember { mutableStateOf(false) }
    var videoOn by remember(song.id) { mutableStateOf(false) }
    // «Назад» с текста или видео возвращает к обложке, а не закрывает плеер целиком.
    val playerOpen = com.texfi.w0y.ui.shell.LocalPlayerOpen.current
    if (playerOpen && (lyricsOn || videoOn)) {
        BackHandler {
            lyricsOn = false
            videoOn = false
        }
    }
    var video by remember(song.id) { mutableStateOf<com.texfi.w0y.data.VideoSource?>(null) }
    var videoLoading by remember(song.id) { mutableStateOf(false) }
    var isVideoTrack by remember(song.id) { mutableStateOf(false) }
    // Обработчики касаний живут дольше одной перерисовки (pointerInput(Unit)), поэтому читаем
    // текущий режим через State, а не значение, запомненное при первом кадре: иначе второе
    // касание снова включало визуализатор вместо того, чтобы его убрать.
    val artNow = rememberUpdatedState(art)
    // Из названия в плеере — к исполнителю и в альбом: плеер сворачивается, открывается страница.
    val openArtist: (com.texfi.w0y.data.ArtistLink) -> Unit = { artist ->
        onCollapse()
        navigator.open(BrowseRoute.Artist(artist.id, artist.name, song.thumbnailUrl))
    }
    val openAlbum: () -> Unit = {
        song.albumId?.let { id ->
            onCollapse()
            navigator.open(BrowseRoute.Album(id, song.album ?: song.title, song.thumbnailUrl))
        }
    }
    val toggleArt: () -> Unit = {
        lyricsOn = false
        videoOn = false
        viewModel.setPlayerArt(if (artNow.value == PlayerArt.COVER) PlayerArt.VISUALIZER else PlayerArt.COVER)
    }
    LaunchedEffect(song.id) {
        if (com.texfi.w0y.data.LocalMusic.isLocal(song.id)) return@LaunchedEffect
        // Поток получается вместе с запуском трека: ждём, пока в нём появится тип записи.
        repeat(VIDEO_PROBES) {
            viewModel.isVideoTrack(song.id)?.let { isVideoTrack = it; return@LaunchedEffect }
            delay(500)
        }
        // Тип так и не пришёл (ролики с обычного YouTube его не дают). Трек из альбома — это
        // песня YouTube Music без клипа: кнопку не показываем. Ролик без альбома — показываем,
        // а если видео не окажется — переключатель честно скажет об этом.
        isVideoTrack = song.albumId == null
    }
    val videoFailed = androidx.compose.ui.res.stringResource(R.string.hl_video_failed)
    LaunchedEffect(videoOn, song.id) {
        if (videoOn && video == null) {
            videoLoading = true
            video = viewModel.videoSource(song.id)
            videoLoading = false
            if (video == null) {
                videoOn = false
                android.widget.Toast.makeText(context, videoFailed, android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(song.id) { viewModel.ensureLyrics(song) }
    val uiVisible = com.texfi.w0y.ui.components.rememberUiVisible()
    LaunchedEffect(song.id, state.isPlaying, uiVisible) {
        // На паузе позиция не меняется, и опрос четыре раза в секунду был
        // просто работой вхолостую: экран перерисовывался, ничего не
        // показывая нового.
        position = viewModel.player.positionMs()
        while (state.isPlaying && uiVisible) {
            delay(POSITION_POLL_MS)
            position = viewModel.player.positionMs()
        }
    }
    // Перемотка сразу двигает показанную позицию: на паузе опроса нет, и
    // раньше экран оставался на старом месте — казалось, что перемотка
    // на паузе не работает.
    // Пока трек после запуска не подготовлен, плеер длительности не знает —
    // берём её из данных трека, иначе ползунок мёртв до первого Play.
    val knownDuration = state.durationMs.takeIf { it > 0 } ?: parseDurationMs(song.durationText)
    val seekNow: (Long) -> Unit = { ms ->
        val target = if (knownDuration > 0) ms.coerceIn(0L, knownDuration) else ms.coerceAtLeast(0L)
        viewModel.player.seekTo(target)
        position = target
    }
    val seekStep: (Long) -> Unit = { delta -> seekNow(position + delta) }
    // Тап по строке текста: тайминги из другой версии записи могут оказаться за
    // концом трека — перемотка туда включала бы следующий, поэтому такие строки
    // игнорируем, а у самого края оставляем запас.
    val seekLine: (Long) -> Unit = { ms ->
        if (knownDuration <= 0 || ms < knownDuration - LINE_SEEK_MARGIN_MS) seekNow(ms)
    }

    // Текст во весь экран: тот же компонент, крупнее и по центру.
    val syncedLyrics = lyrics?.synced.orEmpty()
    if (lyricsFull && syncedLyrics.isNotEmpty()) {
        BackHandler { lyricsFull = false }
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            LyricsView(
                lines = syncedLyrics,
                translation = translation,
                positionProvider = viewModel.player::positionMs,
                playing = state.isPlaying,
                size = settings.lyricsSize,
                onSeek = seekLine,
                centered = true,
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            )
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                SpriteButton(Sprites.collapse, onClick = { lyricsFull = false }, size = 24)
                Spacer(Modifier.weight(1f))
                Text(song.title, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1)
            }
        }
        return
    }

    val hair = com.texfi.w0y.ui.theme.isHair
    val island = com.texfi.w0y.ui.theme.isIsland
    val layout = com.texfi.w0y.ui.theme.hairLook.layout
    val tint by rememberCoverTint(song.thumbnailUrl, colors.accent)
    val glow by animateColorAsState(
        targetValue = Color.Transparent,
        animationSpec = tween(420),
        label = "coverGlow",
    )

    // Быстрые значения скорости и ручка — вкладка «Скорость» нижней панели.
    fun LazyListScope.speedItems() {
        item(key = "sheet-speed") {
            val quick = listOf(0.75f, 1f, 1.25f, 1.5f)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(stringResource(R.string.sheet_speed_hint), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                HairDials(
                    dials = DialSet.SPEED,
                    sound = effectiveSound,
                    reverbLabel = { "" },
                    onSpeed = viewModel::setTrackSpeed,
                    onPitch = {},
                    onReverb = {},
                )
                MenuChips(
                    title = stringResource(R.string.sheet_speed),
                    hint = null,
                    options = quick.map { com.texfi.w0y.data.NumberText.speed(it) },
                    selected = quick.indexOfFirst { kotlin.math.abs(it - effectiveSound.speed) < 0.001f },
                    onSelect = { viewModel.setTrackSpeed(quick[it]) },
                )
            }
        }
    }

    // Стиль визуализатора и подставка — вкладка «Вид» панели «Ещё».
    fun LazyListScope.lookItems() {
        item(key = "sheet-look") {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                // Раскладку плеера можно сменить прямо здесь, не уходя в настройки: видно сразу.
                val layouts = com.texfi.w0y.data.PlayerLayout.entries
                MenuChips(
                    title = stringResource(R.string.hl_set_layout),
                    hint = null,
                    options = layouts.map { stringResource(it.label) },
                    selected = layouts.indexOf(layout),
                    onSelect = { viewModel.setPlayerLayout(layouts[it]) },
                )
                val styles = com.texfi.w0y.ui.components.visualizerChoices(settings.uiStyle)
                if (island) {
                    // almost: выбор плитками с живыми превью, а не словами.
                    com.texfi.w0y.ui.components.AlmostVizPicker(
                        title = stringResource(R.string.player_visualizer),
                        styles = styles,
                        selected = settings.visualizerStyle.forUi(settings.uiStyle),
                        onSelect = viewModel::setVisualizerStyle,
                    )
                } else {
                    MenuChips(
                        title = stringResource(R.string.player_visualizer),
                        hint = null,
                        options = styles.map { stringResource(it.label) },
                        selected = styles.indexOf(settings.visualizerStyle.forUi(settings.uiStyle)),
                        onSelect = { viewModel.setVisualizerStyle(styles[it]) },
                    )
                }
                PixelButton(
                    stringResource(R.string.player_stand),
                    onClick = { panel = null; onStand() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // Содержимое вкладок плеера. Один и тот же код кормит и вкладки под управлением (не Hairline),
    // и нижнюю панель Hairline.
    fun LazyListScope.tabItems(tab: PlayerTab, dials: DialSet) {
            when (tab) {
                PlayerTab.QUEUE -> {
                    if (island) {
                        item(key = "queue-chips") {
                            AlmostQueueChips(
                                shuffle = state.shuffle,
                                repeatMode = state.repeatMode,
                                endless = queueMode == QueueMode.RADIO,
                                onShuffle = viewModel.player::toggleShuffle,
                                onRepeat = viewModel.player::cycleRepeat,
                                onEndless = { viewModel.setQueueMode(if (queueMode == QueueMode.RADIO) QueueMode.ORDER else QueueMode.RADIO) },
                                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                            )
                        }
                    }
                    itemsIndexed(state.queue, key = { index, _ -> queueKeys.getOrElse(index) { "q$index" } }) { index, item ->
                        val removable = index != state.currentIndex
                        val protection = com.texfi.w0y.ui.components.LocalDeleteProtection.current
                        // Смахнуть трек вбок — убрать из очереди; играющий не
                        // трогаем: это не «убрать из очереди», а «выключить».
                        SwipeRow(
                            onSwipeRight = if (removable && !protection) ({ viewModel.removeFromQueue(index) }) else null,
                            rightLabel = stringResource(R.string.swipe_remove),
                            onSwipeLeft = if (removable && !protection) ({ viewModel.removeFromQueue(index) }) else null,
                            leftLabel = stringResource(R.string.swipe_remove),
                        ) {
                            QueueRow(
                                index = index,
                                song = item,
                                active = index == state.currentIndex,
                                played = index < state.currentIndex,
                                lifted = dragFrom == index,
                                liftOffset = { if (dragFrom == index) dragOffset else 0f },
                                onClick = { viewModel.player.playAt(index) },
                                rowActions =
                                    if (removable) {
                                        listOf(
                                            com.texfi.w0y.ui.components.RowAction(
                                                label = stringResource(R.string.rm_remove_from_queue),
                                                undoMessage = stringResource(R.string.rm_removed_from_queue),
                                                onUndo = { viewModel.insertInQueue(index, item) },
                                                run = { viewModel.removeFromQueue(index) },
                                            ),
                                        )
                                    } else {
                                        emptyList()
                                    },
                                onMeasured = { rowPx = it },
                                // Перетаскивать можно только то, что ещё не играло:
                                // очередь до играющего трека — уже прошлое.
                                onDragStart = if (index > state.currentIndex) ({ dragFrom = index; dragOffset = 0f }) else null,
                                onDrag = { dy ->
                                    dragOffset += dy
                                    val step = rowPx.coerceAtLeast(1f)
                                    while (dragOffset > step / 2 && dragFrom + 1 < state.queue.size) {
                                        viewModel.moveInQueue(dragFrom, dragFrom + 1)
                                        dragFrom += 1
                                        dragOffset -= step
                                    }
                                    while (dragOffset < -step / 2 && dragFrom - 1 > state.currentIndex) {
                                        viewModel.moveInQueue(dragFrom, dragFrom - 1)
                                        dragFrom -= 1
                                        dragOffset += step
                                    }
                                },
                                onDragEnd = {
                                    dragFrom = -1
                                    dragOffset = 0f
                                },
                            )
                        }
                    }
                    item {
                        Spacer(Modifier.height(14.dp))
                        SectionLabel(stringResource(R.string.player_next_mode))
                        Spacer(Modifier.height(8.dp))
                        PixelSegmented(
                            options = QueueMode.entries.map { stringResource(it.label) },
                            selectedIndex = QueueMode.entries.indexOf(queueMode),
                            onSelect = { viewModel.setQueueMode(QueueMode.entries[it]) },
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text =
                                if (radioLoading) {
                                    stringResource(R.string.player_finding_similar)
                                } else {
                                    stringResource(queueMode.hint)
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (radioLoading) colors.accent else colors.textMuted,
                        )
                        if (!com.texfi.w0y.ui.theme.isHair) {
                            // Таймер сна живёт здесь, а не в углу шапки: это
                            // ответ на вопрос «что будет дальше», а дальше —
                            // тишина. «До конца трека» важнее круглых минут:
                            // засыпают именно так.
                            Spacer(Modifier.height(18.dp))
                            SectionLabel(stringResource(R.string.player_sleep_title))
                            Spacer(Modifier.height(8.dp))
                            val sleepOptions = listOf(null, 0, 15, 30, 60)
                            val selectedSleep =
                                when {
                                    sleepAfterTrack -> 1
                                    sleepLeft != null -> -1
                                    else -> 0
                                }
                            PixelSegmented(
                                options =
                                    sleepOptions.map { minutes ->
                                        when (minutes) {
                                            null -> stringResource(R.string.player_sleep_off)
                                            0 -> stringResource(R.string.player_sleep_track)
                                            else -> stringResource(R.string.settings_sleep_minutes, minutes)
                                        }
                                    },
                                selectedIndex = selectedSleep,
                                onSelect = { index ->
                                    when (val minutes = sleepOptions[index]) {
                                        null -> viewModel.cancelSleepTimer()
                                        0 -> viewModel.sleepAfterTrack()
                                        else -> viewModel.startSleepTimer(minutes)
                                    }
                                },
                            )
                        }
                    }
                }

                PlayerTab.LYRICS -> {
                    val text = lyrics
                    if (text != null) {
                        item(key = "lang-chips") {
                            LyricsLangRow(
                                selected = lyricsLang,
                                failed = lyricsLang.isNotBlank() && translation == null && !translating,
                                onSelect = viewModel::setLyricsLang,
                            )
                        }
                    }
                    when {
                        text == null ->
                            item {
                                Text(
                                    text = stringResource(R.string.player_lyrics_none),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted,
                                )
                            }

                        text.synced.isNotEmpty() -> {
                            item(key = "lyrics-view") {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        PixelSegmented(
                                            options = LyricsSize.entries.map { stringResource(it.label) },
                                            selectedIndex = settings.lyricsSize.ordinal,
                                            onSelect = { viewModel.setLyricsSize(LyricsSize.entries[it]) },
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        SpriteButton(Sprites.fullscreen, onClick = { lyricsFull = true }, size = 22)
                                    }
                                    LyricsView(
                                        lines = text.synced,
                                        translation = translation,
                                        positionProvider = viewModel.player::positionMs,
                                        playing = state.isPlaying,
                                        size = settings.lyricsSize,
                                        onSeek = seekLine,
                                        modifier = Modifier.fillMaxWidth().height(LYRICS_HEIGHT),
                                    )
                                }
                            }
                        }

                        else ->
                            item {
                                Text(
                                    text =
                                        translation?.let { tr ->
                                            text.plain.orEmpty().lines().mapIndexed { i, l ->
                                                val t = tr.getOrNull(i).orEmpty()
                                                if (l.isBlank() || t.isBlank() || t == l) l else "$l\n$t"
                                            }.joinToString("\n")
                                        } ?: text.plain.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted,
                                )
                            }
                    }
                }

                PlayerTab.SOUND ->
                    item {
                        Text(
                            text = stringResource(R.string.player_version_title),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.text,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.player_version_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                        Spacer(Modifier.height(12.dp))
                        PixelSegmented(
                            options = SoundPreset.entries.map { stringResource(it.label) },
                            // −1 значит «ни один»: когда скорость подкручена
                            // руками в настройках, подсвечивать готовый пресет
                            // было бы враньём.
                            selectedIndex = SoundPreset.entries.indexOfFirst { it.matches(effectiveSound) },
                            onSelect = { viewModel.setSoundPreset(SoundPreset.entries[it]) },
                        )
                        Spacer(Modifier.height(12.dp))
                        if (hair) {
                            val reverbNames = Reverb.entries.associateWith { stringResource(it.label) }
                            HairDials(
                                dials = dials,
                                sound = effectiveSound,
                                reverbLabel = { reverbNames.getValue(it) },
                                onSpeed = viewModel::setTrackSpeed,
                                onPitch = viewModel::setTrackPitch,
                                onReverb = viewModel::setTrackReverb,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.player_speed_custom) + "  " + com.texfi.w0y.data.NumberText.speed(effectiveSound.speed),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                            )
                            PixelSlider(
                                value = effectiveSound.speed,
                                range = 0.2f..2.0f,
                                step = 0.05f,
                                onValueChange = viewModel::setTrackSpeed,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text =
                                    buildString {
                                        append(
                                            stringResource(
                                                R.string.player_sound_speed,
                                                com.texfi.w0y.data.NumberText.speed(effectiveSound.speed).removeSuffix("\u00d7"),
                                            ),
                                        )
                                        if (effectiveSound.pitch != 1f) {
                                            append(" ")
                                            append(
                                                stringResource(
                                                    R.string.player_sound_pitch,
                                                    effectiveSound.pitch.toString(),
                                                ),
                                            )
                                        }
                                        if (effectiveSound.reverb != Reverb.OFF) {
                                            append(" ")
                                            append(
                                                stringResource(
                                                    R.string.player_sound_reverb,
                                                    stringResource(effectiveSound.reverb.label).lowercase(),
                                                ),
                                            )
                                        }
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                modifier = Modifier.weight(1f),
                            )
                            // Кнопка есть только когда есть что снимать:
                            // «сбросить» при отсутствии версии — пустышка.
                            if (trackSound != null) {
                                Spacer(Modifier.width(10.dp))
                                PixelButton(
                                    text = stringResource(R.string.player_version_clear),
                                    onClick = viewModel::clearTrackSound,
                                    fill = colors.surfaceHigh,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text =
                                if (trackSound == null) {
                                    stringResource(R.string.player_version_global)
                                } else {
                                    stringResource(R.string.player_version_own)
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (trackSound == null) colors.textMuted else colors.accent,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.player_sound_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                        Spacer(Modifier.height(20.dp))
                        EditFinder(songId = song.id, edit = edit, onFind = viewModel::findEdit)
                    }
            }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            // Свечение цвета обложки: один мягкий градиент сверху, без
            // блюра. Размытие поверх пиксельной графики читается как
            // чужой эффект, а плоский градиент — как её же фон.
            .drawBehind {
                drawRect(
                    if (hair) {
                        // Hairline: один плавный спуск цвета обложки в фон, без шва.
                        Brush.verticalGradient(
                            0f to glow.asGlow(GLOW_ALPHA),
                            0.5f to glow.asGlow(GLOW_ALPHA * 0.3f),
                            1f to Color.Transparent,
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to glow.asGlow(GLOW_ALPHA),
                            GLOW_STOP to Color.Transparent,
                        )
                    },
                )
            },
    ) {
        // Содержимое диска: обложка, видео, текст или визуализатор — сменяются плавно.
        val stage = when {
            videoOn -> 3
            lyricsOn -> 2
            art == PlayerArt.VISUALIZER -> 1
            else -> 0
        }
        val stageContent: @Composable (String?) -> Unit = { coverUrl ->
            androidx.compose.animation.Crossfade(targetState = stage, animationSpec = com.texfi.w0y.ui.components.hairSpec(com.texfi.w0y.ui.theme.HairTokens.SHORT_MS), label = "discStage") { s ->
                when (s) {
                    1 -> {
                        // Обложка прилетает и садится — только потом на её месте проявляется визуализатор:
                        // растёт из центра на пружине, а обложка под ним тает. Перед сворачиванием он уходит
                        // быстро, и улетает уже обложка.
                        val flight = com.texfi.w0y.ui.components.LocalCoverFlight.current
                        val landed by remember(flight) { androidx.compose.runtime.derivedStateOf { flight == null || (!flight.flying && flight.openness >= 0.999f) } }
                        // Всегда с нуля: и после полёта, и при включении визуализатора в открытом плеере.
                        val reveal = remember { androidx.compose.animation.core.Animatable(0f) }
                        LaunchedEffect(landed) {
                            if (landed) {
                                // Короткая пауза: обложка успевает сесть на глазах, потом раскрывается круг.
                                kotlinx.coroutines.delay(REVEAL_PAUSE_MS)
                                reveal.animateTo(1f, androidx.compose.animation.core.tween(REVEAL_MS, easing = com.texfi.w0y.ui.theme.HairTokens.EaseOut))
                            } else {
                                reveal.animateTo(0f, androidx.compose.animation.core.tween(120))
                            }
                        }
                        val poster = layout == com.texfi.w0y.data.PlayerLayout.POSTER
                        Box(Modifier.fillMaxSize()) {
                            if (!poster && reveal.value < 0.999f) {
                                // Обложка уходит, когда круг её почти закрыл, и чуть отступает вглубь.
                                val coverLayer = Modifier.fillMaxSize().graphicsLayer {
                                    alpha = (1f - (reveal.value - 0.55f) / 0.45f).coerceIn(0f, 1f)
                                    val sc = 1f - 0.04f * reveal.value
                                    scaleX = sc
                                    scaleY = sc
                                }
                                if (layout == com.texfi.w0y.data.PlayerLayout.COVER) PlainCover(coverUrl, coverLayer) else com.texfi.w0y.ui.components.CoverImage(url = coverUrl, px = com.texfi.w0y.data.Thumbnails.HERO, modifier = coverLayer)
                            }
                            Visualizer(
                                bus = viewModel.spectrum,
                                style = settings.visualizerStyle.forUi(settings.uiStyle),
                                playing = state.isPlaying,
                                sensitivity = settings.visualizerSensitivity,
                                fps = settings.visualizerFps,
                                // В «постере» визуализатор стоит прямо на приглушённой обложке, без своей плашки.
                                backdropUrl = song.thumbnailUrl.takeIf { settings.visualizerCoverBackdrop && !poster },
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            val r = reveal.value
                                            alpha = if (r <= 0.001f) 0f else 1f
                                            val sc = 0.94f + 0.06f * r
                                            scaleX = sc
                                            scaleY = sc
                                        }.drawWithContent {
                                            // Раскрытие кругом из центра, до углов.
                                            val r = reveal.value
                                            if (r >= 0.999f) {
                                                drawContent()
                                            } else if (r > 0.001f) {
                                                val far = kotlin.math.hypot(size.width, size.height) / 2f
                                                val hole = androidx.compose.ui.graphics.Path().apply {
                                                    addOval(androidx.compose.ui.geometry.Rect(center, far * r))
                                                }
                                                clipPath(hole) { this@drawWithContent.drawContent() }
                                            }
                                        }.then(if (poster) Modifier else Modifier.background(colors.surface)),
                            )
                        }
                    }
                    2 ->
                        Box(Modifier.fillMaxSize().background(colors.background.copy(alpha = 0.92f))) {
                            val text = lyrics
                            if (text != null && text.synced.isNotEmpty()) {
                                LyricsView(
                                    lines = text.synced,
                                    translation = translation,
                                    positionProvider = viewModel.player::positionMs,
                                    playing = state.isPlaying,
                                    size = LyricsSize.SMALL,
                                    onSeek = seekLine,
                                    centered = true,
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                )
                            } else {
                                Text(
                                    text = text?.plain ?: stringResource(R.string.hl_lyrics_none),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.align(Alignment.Center).padding(20.dp).then(if (text?.plain != null) Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()) else Modifier),
                                )
                            }
                        }
                    3 ->
                        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                            val source = video
                            if (source != null) {
                                com.texfi.w0y.ui.components.HairVideoSurface(
                                    source = source,
                                    sabrFactory = remember { viewModel.videoFactory() },
                                    playing = state.isPlaying,
                                    positionProvider = viewModel.player::positionMs,
                                    modifier = Modifier.fillMaxSize(),
                                    onError = {
                                        videoOn = false
                                        video = null
                                        android.widget.Toast.makeText(context, videoFailed, android.widget.Toast.LENGTH_SHORT).show()
                                    },
                                )
                            } else if (videoLoading) {
                                com.texfi.w0y.ui.components.HairLoader(Modifier.size(44.dp))
                            }
                        }
                    else -> if (layout == com.texfi.w0y.data.PlayerLayout.COVER || layout == com.texfi.w0y.data.PlayerLayout.POSTER) PlainCover(coverUrl, Modifier.fillMaxSize()) else com.texfi.w0y.ui.components.CoverImage(url = coverUrl, px = com.texfi.w0y.data.Thumbnails.HERO, modifier = Modifier.fillMaxSize())
                }
            }
        }

        // Текст песни опускается сверху, как шторка, а плеер под ним чуть отступает вниз и гаснет;
        // при закрытии — наоборот: текст уходит вверх, плеер поднимается на место.
        val lyrIn = com.texfi.w0y.ui.components.hairSpec<androidx.compose.ui.unit.IntOffset>(com.texfi.w0y.ui.theme.HairTokens.LONG_MS)
        val lyrOut = com.texfi.w0y.ui.components.hairSpec<androidx.compose.ui.unit.IntOffset>(com.texfi.w0y.ui.theme.HairTokens.MID_MS)
        val lyrFadeIn = com.texfi.w0y.ui.components.hairSpec<Float>(com.texfi.w0y.ui.theme.HairTokens.LONG_MS)
        val lyrFadeOut = com.texfi.w0y.ui.components.hairSpec<Float>(com.texfi.w0y.ui.theme.HairTokens.MID_MS)
        // Пока открыта панель, плеер под ней чуть отступает вглубь — видно, что панель над ним.
        val recede by androidx.compose.animation.core.animateFloatAsState(
            if (hair && (panel != null || showPlaylists)) 1f else 0f,
            com.texfi.w0y.ui.components.hairSpec(com.texfi.w0y.ui.theme.HairTokens.LONG_MS),
            label = "playerRecede",
        )
        androidx.compose.animation.AnimatedContent(
            targetState = hair && lyricsOn,
            modifier =
                Modifier.graphicsLayer {
                    val sc = 1f - 0.06f * recede
                    scaleX = sc
                    scaleY = sc
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.3f)
                },
            transitionSpec = {
                if (targetState) {
                    (androidx.compose.animation.slideInVertically(lyrIn) { -it / 4 } + androidx.compose.animation.fadeIn(lyrFadeIn))
                        .togetherWith(
                            androidx.compose.animation.slideOutVertically(lyrOut) { it / 12 } + androidx.compose.animation.fadeOut(lyrFadeOut) +
                                androidx.compose.animation.scaleOut(lyrFadeOut, targetScale = 0.96f),
                        )
                } else {
                    (androidx.compose.animation.slideInVertically(lyrIn) { it / 12 } + androidx.compose.animation.fadeIn(lyrFadeIn) +
                        androidx.compose.animation.scaleIn(lyrFadeIn, initialScale = 0.96f))
                        .togetherWith(androidx.compose.animation.slideOutVertically(lyrOut) { -it / 4 } + androidx.compose.animation.fadeOut(lyrFadeOut))
                }.apply { targetContentZIndex = if (targetState) 1f else 0f }
            },
            label = "lyricsPage",
        ) { lyricsPage ->
            if (lyricsPage && island) {
                val lyricsBackdrop = com.texfi.w0y.ui.theme.rememberScreenBackdrop()
                // Нажатия по пустому месту текста остаются здесь: раньше они проходили сквозь
                // страницу к экрану под плеером.
                Box(Modifier.fillMaxSize().clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {}) {
                    Box(Modifier.matchParentSize().then(Modifier.screenBackdrop(lyricsBackdrop))) {
                        PlayerBlurBackdrop(song.thumbnailUrl, state.isPlaying)
                        Box(Modifier.matchParentSize().drawBehind { drawGrain(0.7f) })
                    }
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalW0yColors provides overBlurColors(),
                        com.texfi.w0y.ui.theme.LocalIslandBackdrop provides lyricsBackdrop,
                    ) {
                        IslandLyricsPage(
                            song = song,
                            lyrics = lyrics,
                            translation = translation,
                            positionProvider = viewModel.player::positionMs,
                            playing = state.isPlaying,
                            onSeekLine = seekLine,
                            loading = lyricsLoading,
                            onClose = { lyricsOn = false },
                            onToggle = viewModel.player::togglePlayPause,
                            onPrevious = viewModel.player::skipPrevious,
                            onNext = { viewModel.player.skipNext() },
                            size = settings.lyricsSize,
                            onCycleSize = { viewModel.setLyricsSize(LyricsSize.entries[(settings.lyricsSize.ordinal + 1) % LyricsSize.entries.size]) },
                            positionMs = dragPosition ?: position,
                            durationMs = knownDuration,
                            onDrag = { dragPosition = it },
                            onDragEnd = {
                                dragPosition?.let(seekNow)
                                dragPosition = null
                            },
                            translate = {
                                if (lyrics != null) {
                                    LyricsLangRow(
                                        selected = lyricsLang,
                                        failed = lyricsLang.isNotBlank() && translation == null && !translating,
                                        onSelect = viewModel::setLyricsLang,
                                    )
                                }
                            },
                        )
                    }
                }
            } else if (lyricsPage) {
                Box(Modifier.fillMaxSize().clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {}) {
                PlayerBlurBackdrop(song.thumbnailUrl, state.isPlaying)
                androidx.compose.runtime.CompositionLocalProvider(LocalW0yColors provides overBlurColors()) {
                HairLyricsPage(
                    song = song,
                    lyrics = lyrics,
                    translation = translation,
                    positionProvider = viewModel.player::positionMs,
                    playing = state.isPlaying,
                    onSeekLine = seekLine,
                    loading = lyricsLoading,
                    onClose = { lyricsOn = false },
                    onToggle = viewModel.player::togglePlayPause,
                    durationMs = knownDuration,
                    translate = {
                        if (lyrics != null) {
                            LyricsLangRow(
                                selected = lyricsLang,
                                failed = lyricsLang.isNotBlank() && translation == null && !translating,
                                onSelect = viewModel::setLyricsLang,
                            )
                        }
                    },
                    controls = {
                        HairSeekLine(
                            positionMs = dragPosition ?: position,
                            durationMs = knownDuration,
                            onDrag = { dragPosition = it },
                            onDragEnd = {
                                dragPosition?.let(seekNow)
                                dragPosition = null
                            },
                        )
                        HairTimeRow(
                            positionMs = dragPosition ?: position,
                            durationMs = knownDuration,
                            stepSec = settings.seekStepSec,
                            onBack = { seekStep(-settings.seekStepSec * 1000L) },
                            onForward = { seekStep(settings.seekStepSec * 1000L) },
                        )
                        HairTransport(
                            playing = state.isPlaying,
                            shuffle = state.shuffle,
                            repeatActive = state.repeatMode != Player.REPEAT_MODE_OFF,
                            repeatOne = state.repeatMode == Player.REPEAT_MODE_ONE,
                            onShuffle = viewModel.player::toggleShuffle,
                            onPrevious = viewModel.player::skipPrevious,
                            onToggle = viewModel.player::togglePlayPause,
                            onNext = { viewModel.player.skipNext() },
                            onRepeat = viewModel.player::cycleRepeat,
                            showShuffle = true,
                        )
                        Spacer(Modifier.height(10.dp))
                    },
                )
                }
                }
            } else if (hair && (layout == com.texfi.w0y.data.PlayerLayout.COVER || layout == com.texfi.w0y.data.PlayerLayout.POSTER)) {
                CoverPlayerPage(
                    song = song,
                    poster = layout == com.texfi.w0y.data.PlayerLayout.POSTER,
                    visualizerOn = art == PlayerArt.VISUALIZER && !lyricsOn && !videoOn,
                    coverShown = stage == 0,
                    isPlaying = state.isPlaying,
                    positionMs = dragPosition ?: position,
                    durationMs = knownDuration,
                    stage = stageContent,
                    number = if (state.queue.size > 1) "№ ${state.currentIndex + 1} / ${state.queue.size}" else null,
                    // Скорость и тон видны, только когда они не обычные; иначе строки нет — меньше шума.
                    soundLine =
                        if (island) {
                            listOfNotNull(
                                com.texfi.w0y.data.NumberText.speed(effectiveSound.speed).takeIf { kotlin.math.abs(effectiveSound.speed - 1f) > 0.001f },
                                stringResource(R.string.island_tone, com.texfi.w0y.data.NumberText.pitch(effectiveSound.pitch)).takeIf { kotlin.math.abs(effectiveSound.pitch - 1f) > 0.001f },
                                sleepLeft?.let { stringResource(R.string.island_sleep_left, "${it / 60_000}:${"%02d".format(it / 1000 % 60)}") },
                            ).joinToString("   ").ifEmpty { null }
                        } else {
                            null
                        },
                    onSoundLine = {
                        PlayerPanelMemory.moreTab = MoreTab.SPEED
                        moreTab = MoreTab.SPEED
                        panel = PlayerPanel.MORE
                    },
                    header = {
                        if (island) {
                            IslandPlayerHeader(
                                onCollapse = onCollapse,
                                onMenu = { panel = PlayerPanel.TRACK },
                                videoAvailable = isVideoTrack,
                                videoOn = videoOn,
                                onToggleVideo = { videoOn = !videoOn; lyricsOn = false },
                            )
                        } else HairPlayerHeader(
                            onCollapse = onCollapse,
                            position = if (state.queue.size > 1) stringResource(R.string.player_position, state.currentIndex + 1, state.queue.size) else null,
                            visualizerOn = art == PlayerArt.VISUALIZER && !lyricsOn && !videoOn,
                            onToggleArt = toggleArt,
                            onMenu = { moreTab = PlayerPanelMemory.moreTab; panel = PlayerPanel.MORE },
                            lyricsOn = lyricsOn,
                            onToggleLyrics = { lyricsOn = !lyricsOn; videoOn = false },
                            videoAvailable = isVideoTrack,
                            videoOn = videoOn,
                            onToggleVideo = { videoOn = !videoOn; lyricsOn = false },
                        )
                    },
                    titleBlock = { m ->
                        if (island) {
                            IslandTitleRow(liked, { haptic(if (liked) Buzz.OFF else Buzz.LIKE); viewModel.toggleLike(song) }, m, onMenu = { panel = PlayerPanel.TRACK }) { tm ->
                                HairTitleBlock(song, com.texfi.w0y.data.PlayerLayout.RING, trackSound, tm, openArtist, openAlbum)
                            }
                        } else {
                            HairTitleBlock(song, com.texfi.w0y.data.PlayerLayout.RING, trackSound, m, openArtist, openAlbum)
                        }
                    },
                    actions = {
                        // almost: вместо ряда действий строка текста, которую поют сейчас.
                        if (island) {
                            val now = dragPosition ?: position
                            val line = lyrics?.synced?.lastOrNull { it.timeMs <= now }?.text?.takeIf { it.isNotBlank() }
                            AlmostLyricLine(line) { lyricsOn = true; videoOn = false }
                        }
                        if (!island) HairActionsRow(
                            song = song,
                            liked = liked,
                            pinned = pinned,
                            sharing = sharing,
                            sleepLeftMs = sleepLeft,
                            onLike = { haptic(if (liked) Buzz.OFF else Buzz.LIKE); viewModel.toggleLike(song) },
                            onPin = { viewModel.togglePin(song) },
                            onAdd = { showPlaylists = true },
                            onDownload = { viewModel.download(song) },
                            onShare = viewModel::shareCard,
                            onSleep = { panel = PlayerPanel.SLEEP },
                            onCopyLink = copyLinkAction(song),
                            showLike = !island,
                        )
                    },
                    transport = {
                        HairTransport(
                            playing = state.isPlaying,
                            shuffle = state.shuffle,
                            repeatActive = state.repeatMode != Player.REPEAT_MODE_OFF,
                            repeatOne = state.repeatMode == Player.REPEAT_MODE_ONE,
                            onShuffle = viewModel.player::toggleShuffle,
                            onPrevious = viewModel.player::skipPrevious,
                            onToggle = viewModel.player::togglePlayPause,
                            onNext = { viewModel.player.skipNext() },
                            onRepeat = viewModel.player::cycleRepeat,
                            showShuffle = true,
                            playSize = 76.dp,
                        )
                    },
                    plate = {
                        if (island) {
                            AlmostPlayerDock(
                                lyricsOn = lyricsOn,
                                onLyrics = { lyricsOn = !lyricsOn; videoOn = false },
                                output = output?.takeIf { it.kind != OutputKind.SPEAKER }?.let { it.name ?: stringResource(it.kind.label) },
                                onOutput = { openOutputSwitcher(context) },
                                onQueue = { queueTab = QueueTab.QUEUE; PlayerPanelMemory.queueTab = QueueTab.QUEUE; panel = PlayerPanel.QUEUE },
                            )
                            return@CoverPlayerPage
                        }
                        val badge =
                            if (settings.playerStateBadge) {
                                stateBadge(effectiveSound.speed, effectiveSound.pitch, effectiveSound.reverb != com.texfi.w0y.data.Reverb.OFF, stringResource(R.string.badge_eq))
                            } else {
                                null
                            }
                        PlayerSheetHandle(
                            label = stringResource(R.string.sheet_handle_queue, state.queue.size),
                            badge = badge,
                            onOpen = { queueTab = PlayerPanelMemory.queueTab; panel = PlayerPanel.QUEUE },
                            onBadge = {
                                PlayerPanelMemory.moreTab = MoreTab.SPEED
                                moreTab = MoreTab.SPEED
                                panel = PlayerPanel.MORE
                            },
                        )
                    },
                    onCoverTap = { if (lyricsOn) { if (lyrics?.synced?.isNotEmpty() == true) lyricsFull = true } else toggleArt() },
                    onCoverLongPress = if (island) ({ haptic(Buzz.TRACK); panel = PlayerPanel.TRACK }) else null,
                    onSwipe = { dir -> haptic(Buzz.TRACK); if (dir > 0) viewModel.player.skipNext() else viewModel.player.skipPrevious() },
                    onDrag = { dragPosition = it },
                    onDragEnd = {
                        dragPosition?.let(seekNow)
                        dragPosition = null
                    },
                )
            } else androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            LazyColumn(
            // Низ списка растворяется перед закреплённой плашкой очереди, а не обрезается под ней.
            Modifier
                .weight(1f)
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (hair) {
                        val fade = 36.dp.toPx()
                        drawRect(
                            Brush.verticalGradient(0f to Color.Black, ((size.height - fade) / size.height).coerceIn(0f, 1f) to Color.Black, 1f to Color.Transparent),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                        )
                    }
                },
            contentPadding = com.texfi.w0y.ui.components.bottomContentPadding(start = 20.dp, end = 20.dp),
        ) {
            if (hair) item {
                HairPlayerHeader(
                    onCollapse = onCollapse,
                    position = if (state.queue.size > 1) stringResource(R.string.player_position, state.currentIndex + 1, state.queue.size) else null,
                    visualizerOn = art == PlayerArt.VISUALIZER && !lyricsOn && !videoOn,
                    onToggleArt = toggleArt,
                    onMenu = { moreTab = PlayerPanelMemory.moreTab; panel = PlayerPanel.MORE },
                    lyricsOn = lyricsOn,
                    onToggleLyrics = { lyricsOn = !lyricsOn; videoOn = false },
                    videoAvailable = isVideoTrack,
                    videoOn = videoOn,
                    onToggleVideo = { videoOn = !videoOn; lyricsOn = false },
                )
                if (findingClean) {
                    Text(
                        text = stringResource(R.string.player_finding_clean),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accent,
                    )
                }
            } else item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SpriteButton(Sprites.collapse, onClick = onCollapse)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.player_now_playing),
                            style = PixelSectionLabel,
                            color = colors.accent,
                        )
                        if (state.queue.size > 1) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.player_position,
                                        state.currentIndex + 1,
                                        state.queue.size,
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                    SpriteButton(rows = Sprites.wave, onClick = toggleArt, active = art == PlayerArt.VISUALIZER)
                    Spacer(Modifier.width(16.dp))
                    SpriteButton(rows = Sprites.stand, onClick = onStand)
                    Spacer(Modifier.width(16.dp))
                    SpriteButton(
                        rows = Sprites.timer,
                        onClick = { if (sleepLeft == null) viewModel.startSleepTimer() else viewModel.cancelSleepTimer() },
                        active = sleepLeft != null,
                    )
                }
                if (findingClean) {
                    Text(
                        text = stringResource(R.string.player_finding_clean),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accent,
                    )
                }
                sleepLeft?.let {
                    Text(
                        text = stringResource(R.string.player_sleep_timer, it / 60_000, (it / 1000) % 60),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondary,
                    )
                }
            }

            if (hair) item {
                val progressNow = { if (state.durationMs > 0) ((dragPosition ?: position).toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f }
                val visualizer: (@Composable (String?) -> Unit)? = stageContent
                when (layout) {
                    com.texfi.w0y.data.PlayerLayout.RING ->
                        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp), contentAlignment = Alignment.Center) {
                            com.texfi.w0y.ui.components.HairDisc(
                                coverUrl = song.thumbnailUrl,
                                songId = song.id,
                                progress = progressNow,
                                durationMs = state.durationMs,
                                speed = effectiveSound.speed,
                                size = minOf(maxWidth * com.texfi.w0y.ui.theme.HairTokens.DISC_SHARE, 340.dp),
                                onToggle = viewModel.player::togglePlayPause,
                                onNext = { viewModel.player.skipNext() },
                                onPrevious = { viewModel.player.skipPrevious() },
                                onTap = { if (lyricsOn) { if (lyrics?.synced?.isNotEmpty() == true) lyricsFull = true } else toggleArt() },
                                onSeek = seekNow,
                                content = visualizer,
                            )
                        }

                    com.texfi.w0y.data.PlayerLayout.COMPACT ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            com.texfi.w0y.ui.components.HairDisc(
                                coverUrl = song.thumbnailUrl,
                                songId = song.id,
                                progress = progressNow,
                                durationMs = state.durationMs,
                                speed = effectiveSound.speed,
                                size = 148.dp,
                                onToggle = viewModel.player::togglePlayPause,
                                onNext = { viewModel.player.skipNext() },
                                onPrevious = { viewModel.player.skipPrevious() },
                                onTap = { if (lyricsOn) { if (lyrics?.synced?.isNotEmpty() == true) lyricsFull = true } else toggleArt() },
                                onSeek = seekNow,
                                content = visualizer,
                            )
                            Spacer(Modifier.width(14.dp))
                            HairTitleBlock(song, layout, trackSound, Modifier.weight(1f), openArtist, openAlbum)
                        }

                    com.texfi.w0y.data.PlayerLayout.MINIMAL -> Spacer(Modifier.height(18.dp))
                    com.texfi.w0y.data.PlayerLayout.COVER, com.texfi.w0y.data.PlayerLayout.POSTER -> Unit
                }
                if (lyricsOn && lyrics != null) {
                    LyricsLangRow(
                        selected = lyricsLang,
                        failed = lyricsLang.isNotBlank() && translation == null && !translating,
                        onSelect = viewModel::setLyricsLang,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (!settings.gestureHintSeen && layout != com.texfi.w0y.data.PlayerLayout.MINIMAL) {
                    LaunchedEffect(Unit) {
                        delay(HINT_MS)
                        viewModel.markGestureHintSeen()
                    }
                    Text(
                        text = stringResource(R.string.hl_hint_gestures),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    )
                }
            } else item {
                // Обложка «дышит»: на паузе чуть сжимается, при смене трека
                // подпрыгивает пружиной. Оба движения читаются только в слое.
                val pop = remember { androidx.compose.animation.core.Animatable(1f) }
                LaunchedEffect(song.id) {
                    pop.snapTo(0.9f)
                    pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 380f))
                }
                val rest by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (state.isPlaying) 1f else 0.94f,
                    animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 300f),
                    label = "coverRest",
                )
                // Обложка на весь экран — единственное место, где нужен
                // самый крупный вариант картинки.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val scale = pop.value * rest
                            scaleX = scale
                            scaleY = scale
                        }
                        // Смахивание по обложке переключает трек: на ходу
                        // и в кармане так удобнее, чем попадать в кнопку.
                        .pointerInput(song.id) {
                            var total = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { total = 0f },
                                onDragEnd = {
                                    when {
                                        total <= -SWIPE_THRESHOLD_PX -> { haptic(Buzz.TRACK); viewModel.player.skipNext() }
                                        total >= SWIPE_THRESHOLD_PX -> { haptic(Buzz.TRACK); viewModel.player.skipPrevious() }
                                    }
                                },
                            ) { _, dragAmount -> total += dragAmount }
                        },
                ) {
                    if (!com.texfi.w0y.ui.theme.isSmooth) Box(
                        Modifier
                            .matchParentSize()
                            .offset(5.dp, 5.dp)
                            .styledClip(10)
                            .background(colors.shadow),
                    )
                    if (art == PlayerArt.VISUALIZER) {
                        // Визуализатор на месте обложки; нажатие возвращает обложку.
                        Visualizer(
                            bus = viewModel.spectrum,
                            style = settings.visualizerStyle.forUi(settings.uiStyle),
                            playing = state.isPlaying,
                            sensitivity = settings.visualizerSensitivity,
                            fps = settings.visualizerFps,
                            backdropUrl = song.thumbnailUrl.takeIf { settings.visualizerCoverBackdrop },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .styledClip(10)
                                    .background(colors.surface)
                                    .pointerInput(Unit) { detectTapGestures { toggleArt() } },
                        )
                    } else {
                        CoverImage(
                            url = song.thumbnailUrl,
                            px = Thumbnails.HERO,
                            corner = 10,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .styledBorder(10)
                                    .pointerInput(Unit) { detectTapGestures { toggleArt() } },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            item {
                if (hair) {
                    if (layout != com.texfi.w0y.data.PlayerLayout.COMPACT) {
                        HairTitleBlock(song, layout, trackSound, onArtist = openArtist, onAlbum = openAlbum)
                        Spacer(Modifier.height(6.dp))
                    }
                    HairActionsRow(
                        song = song,
                        liked = liked,
                        pinned = pinned,
                        sharing = sharing,
                        sleepLeftMs = sleepLeft,
                        onLike = { haptic(if (liked) Buzz.OFF else Buzz.LIKE); viewModel.toggleLike(song) },
                        onPin = { viewModel.togglePin(song) },
                        onAdd = { showPlaylists = true },
                        onDownload = { viewModel.download(song) },
                        onShare = viewModel::shareCard,
                        onSleep = { panel = PlayerPanel.SLEEP },
                        onCopyLink = copyLinkAction(song),
                    )
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        if (song.explicit) {
                            ExplicitBadge()
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(
                            text = song.title,
                            style =
                                MaterialTheme.typography.bodyLarge
                                    .copy(fontWeight = FontWeight.SemiBold),
                            color = colors.text,
                            maxLines = 1,
                            // Длинное название едет само, а не обрывается
                            // многоточием: у трека с длинным именем важна
                            // как раз вторая половина.
                            modifier = Modifier.basicMarquee(),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            trackSound?.takeIf { !it.isPlain }?.let { own ->
                                Spacer(Modifier.width(8.dp))
                                VersionBadge(own.label)
                            }
                        }
                    }
                    SpriteButton(Sprites.heart, onClick = { haptic(if (liked) Buzz.OFF else Buzz.LIKE); viewModel.toggleLike(song) }, active = liked)
                    Spacer(Modifier.width(14.dp))
                    SpriteButton(Sprites.pin, onClick = { viewModel.togglePin(song) }, active = pinned)
                    Spacer(Modifier.width(14.dp))
                    DownloadButton(song.id, onDownload = { viewModel.download(song) })
                    Spacer(Modifier.width(14.dp))
                    SpriteButton(Sprites.plus, onClick = { showPlaylists = true })
                    Spacer(Modifier.width(14.dp))
                    SpriteButton(
                        rows = Sprites.share,
                        onClick = viewModel::shareCard,
                        active = sharing,
                    )
                }
                // Переход к артисту и альбому прямо из плеера: из него чаще
                // всего и хочется уйти «послушать, что ещё у них есть».
                // У фита — кнопка на каждого исполнителя.
                val artists = song.artistLinks()
                if (!hair && (artists.isNotEmpty() || song.albumId != null)) {
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        com.texfi.w0y.ui.components.ArtistButtons(artists) { artist ->
                            onCollapse()
                            navigator.open(BrowseRoute.Artist(artist.id, artist.name, song.thumbnailUrl))
                        }
                        song.albumId?.let { id ->
                            PixelButton(
                                text = stringResource(R.string.player_to_album),
                                fill = colors.surfaceHigh,
                                onClick = {
                                    onCollapse()
                                    navigator.open(
                                        BrowseRoute.Album(id, song.album ?: song.title, song.thumbnailUrl),
                                    )
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            if (hair) item {
                run {
                    HairSeekLine(
                        positionMs = dragPosition ?: position,
                        durationMs = knownDuration,
                        onDrag = { dragPosition = it },
                        onDragEnd = {
                            dragPosition?.let(seekNow)
                            dragPosition = null
                        },
                    )
                }
                HairTimeRow(
                    positionMs = dragPosition ?: position,
                    durationMs = knownDuration,
                    stepSec = settings.seekStepSec,
                    onBack = { seekStep(-settings.seekStepSec * 1000L) },
                    onForward = { seekStep(settings.seekStepSec * 1000L) },
                )
                Spacer(Modifier.height(8.dp))
            } else item {
                Seekbar(
                    positionMs = dragPosition ?: position,
                    durationMs = state.durationMs,
                    onDrag = { dragPosition = it },
                    onDragEnd = {
                        dragPosition?.let(seekNow)
                        dragPosition = null
                    },
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatTime(dragPosition ?: position),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                    Spacer(Modifier.weight(1f))
                    // Шаг перемотки берётся из настроек: у подкаста и у
                    // трека на две минуты удобный шаг разный.
                    StepButton(
                        text = stringResource(R.string.player_seek_back, settings.seekStepSec),
                        onClick = { seekStep(-settings.seekStepSec * 1000L) },
                    )
                    Spacer(Modifier.width(8.dp))
                    StepButton(
                        text = stringResource(R.string.player_seek_forward, settings.seekStepSec),
                        onClick = { seekStep(settings.seekStepSec * 1000L) },
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatTime(state.durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                }
                Spacer(Modifier.height(16.dp))
            }

            if (hair) item {
                HairTransport(
                    playing = state.isPlaying,
                    shuffle = state.shuffle,
                    repeatActive = state.repeatMode != Player.REPEAT_MODE_OFF,
                    repeatOne = state.repeatMode == Player.REPEAT_MODE_ONE,
                    onShuffle = viewModel.player::toggleShuffle,
                    onPrevious = viewModel.player::skipPrevious,
                    onToggle = viewModel.player::togglePlayPause,
                    onNext = { viewModel.player.skipNext() },
                    onRepeat = viewModel.player::cycleRepeat,
                )
            } else item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SpriteButton(Sprites.shuffle, onClick = viewModel.player::toggleShuffle, active = state.shuffle)
                    TransportButton(Sprites.previous, size = 30, onClick = viewModel.player::skipPrevious)
                    PlayPauseButton(
                        isPlaying = state.isPlaying,
                        size = 46,
                        onClick = viewModel.player::togglePlayPause,
                    )
                    TransportButton(Sprites.next, size = 30, onClick = viewModel.player::skipNext)
                    SpriteButton(
                        rows = Sprites.repeat,
                        onClick = viewModel.player::cycleRepeat,
                        active = state.repeatMode != Player.REPEAT_MODE_OFF,
                    )
                }
                if (state.repeatMode == Player.REPEAT_MODE_ONE) {
                    Text(
                        text = stringResource(R.string.player_repeat_one),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                // Куда идёт звук. Показываем только когда это не сам
                // телефон: «играет через динамик» — очевидность, а вот
                // «играет через колонку на кухне» объясняет тишину в
                // наушниках.
                output?.takeIf { it.kind != OutputKind.SPEAKER }?.let { active ->
                    Row(
                        Modifier.padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PixelSprite(
                            rows = Sprites.headphones,
                            color = colors.accent,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text =
                                stringResource(
                                    R.string.player_output,
                                    active.name ?: stringResource(active.kind.label),
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            // Полоса вкладок. В Hairline — обычная строка без подложки: липкая
            // полоса требовала фона, а он рисовался тёмным прямоугольником.
            val tabsBar: @Composable () -> Unit = {
                val tabs = if (hair) PlayerTab.entries.filter { it != PlayerTab.LYRICS } else PlayerTab.entries
                PixelSegmented(
                    options = tabs.map { stringResource(it.label) },
                    selectedIndex = tabs.indexOf(tab).coerceAtLeast(0),
                    onSelect = { tab = tabs[it] },
                )
            }
            if (!hair) {
                stickyHeader {
                    // Липнет к верху: список под ней едет, переключиться можно не возвращаясь наверх.
                    Box(Modifier.background(colors.background).padding(bottom = 10.dp)) { tabsBar() }
                }
            }

            // Для Hairline содержимое вкладок живёт в нижней панели, а не под управлением.
            if (!hair) tabItems(tab, DialSet.ALL)
            item { Spacer(Modifier.height(30.dp)) }
        }
            // Плашка очереди закреплена внизу: до очереди и рекомендаций не нужно листать экран.
            if (hair) {
                Box(Modifier.padding(horizontal = 20.dp)) {
                    val badge =
                        if (settings.playerStateBadge) {
                            stateBadge(
                                effectiveSound.speed,
                                effectiveSound.pitch,
                                effectiveSound.reverb != com.texfi.w0y.data.Reverb.OFF,
                                stringResource(R.string.badge_eq),
                            )
                        } else {
                            null
                        }
                    PlayerSheetHandle(
                        label = stringResource(R.string.sheet_handle_queue, state.queue.size),
                        badge = badge,
                        onOpen = { queueTab = PlayerPanelMemory.queueTab; panel = PlayerPanel.QUEUE },
                        onBadge = {
                            PlayerPanelMemory.moreTab = MoreTab.SPEED
                            moreTab = MoreTab.SPEED
                            panel = PlayerPanel.MORE
                        },
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
            }
        }
        }

        if (hair) {
            SleepPanel(
                visible = panel == PlayerPanel.SLEEP,
                remainingMs = sleepLeft,
                afterTrack = sleepAfterTrack,
                onChoose = { choice ->
                    when (val minutes = choice.minutes) {
                        null -> viewModel.cancelSleepTimer()
                        0 -> viewModel.sleepAfterTrack()
                        else -> viewModel.startSleepTimer(minutes)
                    }
                },
                onDismiss = { panel = null },
            )
            QueuePanel(
                visible = panel == PlayerPanel.QUEUE,
                tab = queueTab,
                tabs = QueueTab.entries,
                onTab = { queueTab = it; PlayerPanelMemory.queueTab = it },
                onDismiss = { panel = null },
            ) { t ->
                when (t) {
                    QueueTab.QUEUE -> tabItems(PlayerTab.QUEUE, DialSet.ALL)

                    QueueTab.SIMILAR ->
                        similarItems(
                            set = similar,
                            loading = similarLoading,
                            onRefresh = viewModel::refreshSimilar,
                            onPlay = { viewModel.moreLikeThis(it); panel = null },
                            onEnqueue = viewModel::enqueue,
                            onNext = viewModel::playNextSong,
                            onMore = { viewModel.moreLikeThis(it); panel = null },
                            onLess = viewModel::lessLikeThis,
                        )
                }
            }
            if (island) {
                IslandTrackPanel(
                    visible = panel == PlayerPanel.TRACK,
                    song = song,
                    pinned = pinned,
                    sharing = sharing,
                    sleepLeftMs = sleepLeft,
                    onPin = { viewModel.togglePin(song) },
                    inPlaylist = songPlaylists.isNotEmpty(),
                    onAdd = { panel = null; showPlaylists = true },
                    onDownload = { viewModel.download(song) },
                    onShare = { panel = null; viewModel.shareCard() },
                    onCopyLink = copyLinkAction(song, after = { panel = null }),
                    onSleep = { panel = PlayerPanel.SLEEP },
                    onSound = { moreTab = MoreTab.SOUND; PlayerPanelMemory.moreTab = MoreTab.SOUND; panel = PlayerPanel.MORE },
                    onLook = { moreTab = MoreTab.LOOK; PlayerPanelMemory.moreTab = MoreTab.LOOK; panel = PlayerPanel.MORE },
                    onDismiss = { panel = null },
                )
            }
            MorePanel(
                visible = panel == PlayerPanel.MORE,
                tab = moreTab,
                onTab = { moreTab = it; PlayerPanelMemory.moreTab = it },
                onDismiss = { panel = null },
            ) { t ->
                when (t) {
                    MoreTab.SOUND -> tabItems(PlayerTab.SOUND, DialSet.TONE)
                    MoreTab.SPEED -> speedItems()
                    MoreTab.LOOK -> lookItems()
                }
            }
        }
        if (showPlaylists) {
            AddToPlaylistPanel(
                song = song,
                playlists = playlists.map { it.id to it.name },
                newName = newPlaylistName,
                onNewNameChange = { newPlaylistName = it },
                onPick = { id ->
                    viewModel.addToPlaylist(id, song)
                    showPlaylists = false
                },
                onCreate = { name ->
                    viewModel.createPlaylistWith(name, song)
                    newPlaylistName = null
                    showPlaylists = false
                },
                onDismiss = {
                    showPlaylists = false
                    newPlaylistName = null
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QueueRow(
    index: Int,
    song: SongItem,
    active: Boolean,
    played: Boolean = false,
    lifted: Boolean,
    liftOffset: () -> Float,
    onClick: () -> Unit,
    rowActions: List<com.texfi.w0y.ui.components.RowAction>,
    onMeasured: (Float) -> Unit,
    onDragStart: (() -> Unit)?,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val colors = LocalW0yColors.current
    val hair = com.texfi.w0y.ui.theme.isHair
    val tone = com.texfi.w0y.ui.theme.Contrast.ensure(colors.accent, colors.background)
    var menuOpen by remember { mutableStateOf(false) }
    if (menuOpen) {
        com.texfi.w0y.ui.components.RowActionsMenu(
            title = song.title,
            actions = rowActions,
            cancel = stringResource(R.string.library_cancel),
            onDismiss = { menuOpen = false },
        )
    }
    if (com.texfi.w0y.ui.theme.isIsland) {
        AlmostQueueRow(index, song, active, played, lifted, liftOffset, onClick, if (rowActions.isNotEmpty()) ({ menuOpen = true }) else null, onMeasured, onDragStart, onDrag, onDragEnd)
        return
    }
    Column(Modifier.fillMaxWidth().graphicsLayer { translationY = liftOffset() }) {
    Row(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { onMeasured(it.height.toFloat()) }
            // Поднятая строка едет за пальцем и заметно светлее соседей.
            .background(if (lifted) colors.surfaceHigh else Color.Transparent)
            // Hairline New: играющий трек отмечен чертой акцента у левого края строки.
            .then(
                if (active && com.texfi.w0y.ui.theme.isIsland) {
                    Modifier.drawBehind { drawLine(tone, Offset(1.dp.toPx(), 12.dp.toPx()), Offset(1.dp.toPx(), size.height - 12.dp.toPx()), 2.dp.toPx()) }
                } else {
                    Modifier
                },
            )
            .combinedClickable(onClick = onClick, onLongClick = if (rowActions.isNotEmpty()) ({ menuOpen = true }) else null)
            .padding(vertical = if (hair) com.texfi.w0y.ui.theme.hairLook.rowPad else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hair) {
            // Номер — моно; у играющего вместо него качаются четыре линии.
            Box(Modifier.width(36.dp).height(24.dp), contentAlignment = Alignment.CenterStart) {
                if (active) {
                    com.texfi.w0y.ui.components.HairPlayingMark(Modifier.size(24.dp), rect = true, boxed = false)
                } else {
                    Text(
                        text = (index + 1).toString().padStart(2, '0'),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted,
                    )
                }
            }
        } else Text(
            text = "${index + 1}",
            style = MaterialTheme.typography.bodySmall,
            color = if (active) colors.accent else colors.textMuted,
            modifier = Modifier.width(28.dp),
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (active) (if (hair) tone else colors.accent) else colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                song.sound?.takeIf { !it.isPlain }?.let {
                    Spacer(Modifier.width(6.dp))
                    VersionBadge(it.label)
                }
            }
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Ручка переноса: зажал и повёл вверх-вниз, трек меняется местами
        // с соседями на ходу. Только у треков после играющего.
        onDragStart?.let { start ->
            Spacer(Modifier.width(6.dp))
            DragGrip(onStart = start, onDrag = onDrag, onEnd = onDragEnd)
        }
    }
    if (hair) {
        Box(Modifier.fillMaxWidth().height(com.texfi.w0y.ui.theme.hairLook.line).background(colors.border.copy(alpha = 0.6f)))
    }
    }
}

/**
 * Строка очереди almost: обложка, название жирнее, исполнитель тише. Играющая — с
 * качающимися линиями поверх обложки, сыгранные бледнеют. При открытии строки падают
 * сверху по очереди и садятся с отскоком.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AlmostQueueRow(
    index: Int,
    song: SongItem,
    active: Boolean,
    played: Boolean,
    lifted: Boolean,
    liftOffset: () -> Float,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onMeasured: (Float) -> Unit,
    onDragStart: (() -> Unit)?,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val colors = LocalW0yColors.current
    val motion = com.texfi.w0y.ui.theme.hairLook.motion
    val drop = remember { androidx.compose.animation.core.Animatable(if (motion.moves && index < 14) -1f else 0f) }
    LaunchedEffect(Unit) {
        if (drop.value < 0f) {
            kotlinx.coroutines.delay(index * 28L)
            drop.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 420f))
        }
    }
    val dim by androidx.compose.animation.core.animateFloatAsState(if (played) 0.45f else 1f, com.texfi.w0y.ui.components.hairSpec(com.texfi.w0y.ui.theme.HairTokens.MID_MS), label = "queueDim")
    val lift by androidx.compose.animation.core.animateFloatAsState(if (lifted) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 500f), label = "queueLift")
    Row(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { onMeasured(it.height.toFloat()) }
            .graphicsLayer {
                val d = drop.value
                translationY = liftOffset() + d * 28.dp.toPx()
                alpha = (1f + d * 1.5f).coerceIn(0f, 1f) * dim
                rotationZ = d * -2f
                val k = 1f + 0.03f * lift
                scaleX = k; scaleY = k
            }
            .clip(RoundedCornerShape(14.dp))
            .background(colors.text.copy(alpha = 0.08f * lift))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(50.dp).clip(RoundedCornerShape(10.dp)).background(colors.text.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
            coil3.compose.AsyncImage(
                model = coil3.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current).data(com.texfi.w0y.data.Thumbnails.sized(song.thumbnailUrl, com.texfi.w0y.data.Thumbnails.ROW)).build(),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            if (active) {
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.4f)))
                com.texfi.w0y.ui.components.HairPlayingMark(Modifier.size(24.dp), rect = true, boxed = false)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold, fontSize = 17.sp),
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        onDragStart?.let { start ->
            Spacer(Modifier.width(6.dp))
            DragGrip(onStart = start, onDrag = onDrag, onEnd = onDragEnd)
        }
    }
}

/**
 * Три переключателя над очередью: перемешать, повтор (весь список, один трек) и «без
 * конца» — когда список кончится, дальше пойдут похожие. Включённый заливается чернилами
 * кругом от знака, а сам знак подпрыгивает и садится.
 */
@Composable
internal fun AlmostQueueChips(
    shuffle: Boolean,
    repeatMode: Int,
    endless: Boolean,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onEndless: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AlmostChip(com.texfi.w0y.ui.icons.HairGlyph.SHUFFLE, stringResource(R.string.player_cd_shuffle), shuffle, onShuffle, Modifier.weight(1f))
        val one = repeatMode == Player.REPEAT_MODE_ONE
        AlmostChip(
            if (one) com.texfi.w0y.ui.icons.HairGlyph.REPEAT_ONE else com.texfi.w0y.ui.icons.HairGlyph.REPEAT,
            stringResource(if (one) R.string.queue_chip_repeat_one else R.string.player_cd_repeat),
            repeatMode != Player.REPEAT_MODE_OFF,
            onRepeat,
            Modifier.weight(1f),
        )
        AlmostChip(com.texfi.w0y.ui.icons.HairGlyph.INFINITY, stringResource(R.string.queue_chip_endless), endless, onEndless, Modifier.weight(1f))
    }
}

@Composable
private fun AlmostChip(glyph: com.texfi.w0y.ui.icons.HairGlyph, label: String, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalW0yColors.current
    val still = com.texfi.w0y.ui.theme.hairLook.motion == com.texfi.w0y.ui.theme.MotionLevel.OFF
    val fill by androidx.compose.animation.core.animateFloatAsState(
        if (on) 1f else 0f,
        if (still) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 520f),
        label = "chipFill",
    )
    val hop = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(on) {
        if (!on || still || hop.isRunning) return@LaunchedEffect
        hop.snapTo(-1f)
        hop.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.4f, stiffness = 600f))
    }
    val ink = androidx.compose.ui.graphics.lerp(colors.text, colors.background, fill)
    val tap = com.texfi.w0y.ui.components.rememberTapHaptic()
    Column(
        modifier
            .height(68.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.text.copy(alpha = 0.1f))
            .drawBehind {
                // Заливка растёт кругом от знака.
                if (fill > 0f) {
                    val c = Offset(size.width / 2f, 24.dp.toPx())
                    val r = kotlin.math.hypot(size.width, size.height) * fill
                    drawCircle(colors.text, r, c)
                }
            }
            .semantics { selected = on }
            .clickable { tap(); onClick() }
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        com.texfi.w0y.ui.icons.HairIcon(
            glyph,
            ink,
            Modifier.size(22.dp).graphicsLayer {
                translationY = hop.value * 10.dp.toPx()
                rotationZ = hop.value * 12f
            },
            weight = 2.2.dp,
        )
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Ручка перетаскивания: два ряда квадратов, область нажатия шире рисунка. */
@Composable
private fun DragGrip(onStart: () -> Unit, onDrag: (Float) -> Unit, onEnd: () -> Unit) {
    val colors = LocalW0yColors.current
    val start by rememberUpdatedState(onStart)
    val drag by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onEnd)
    Box(
        Modifier
            .size(36.dp)
            .holdToDrag(key = Unit, onStart = { start() }, onDrag = { drag(it) }, onEnd = { end() }),
        contentAlignment = Alignment.Center,
    ) {
        if (com.texfi.w0y.ui.theme.isHair) {
            com.texfi.w0y.ui.icons.HairIcon(com.texfi.w0y.ui.icons.HairGlyph.GRIP, colors.textMuted, Modifier.size(18.dp))
        } else Canvas(Modifier.size(14.dp, 12.dp)) {
            val cell = 4.dp.toPx()
            val gap = 2.dp.toPx()
            for (row in 0 until 3) {
                for (col in 0 until 2) {
                    drawRect(
                        color = colors.textMuted,
                        topLeft = Offset(col * (cell + gap), row * (cell + gap) - if (row == 2) 2.dp.toPx() else 0f),
                        size = Size(cell, cell),
                    )
                }
            }
        }
    }
}

/** Маленькая кнопка перемотки на фиксированный шаг. */
@Composable
private fun StepButton(text: String, onClick: () -> Unit) {
    val colors = LocalW0yColors.current
    Box(
        Modifier
            .styledClip(6)
            .background(colors.surfaceHigh)
            .styledBorder(6)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = colors.text)
    }
}

@Composable
private fun Seekbar(
    positionMs: Long,
    durationMs: Long,
    onDrag: (Long) -> Unit,
    onDragEnd: () -> Unit,
) {
    val colors = LocalW0yColors.current
    val density = LocalDensity.current
    var widthPx by remember { mutableIntStateOf(1) }
    var dragging by remember { mutableStateOf(false) }
    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    // Своя анимация на перемотку: пока тянут, бегунок и полоса вырастают.
    // Палец закрывает бегунок собой, и без этого непонятно, ведёшь ты
    // перемотку или просто скроллишь экран.
    val thumb by animateDpAsState(
        targetValue = if (dragging) 18.dp else 12.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "seekThumb",
    )
    val track by animateDpAsState(
        targetValue = if (dragging) 8.dp else 6.dp,
        animationSpec = tween(140),
        label = "seekTrack",
    )

    Box(
        Modifier
            .fillMaxWidth()
            .height(20.dp)
            // Ширина берётся из измерения, а не из жеста: иначе бегунок
            // стоит в левом краю, пока по нему не проведут пальцем.
            .onSizeChanged { widthPx = it.width }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        // Первое касание сразу ставит позицию под палец:
                        // иначе перемотка начинается с того места, где
                        // трек и был, и палец «догоняет» бегунок.
                        if (durationMs > 0) {
                            onDrag(((offset.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                        }
                    },
                    onDragEnd = {
                        dragging = false
                        onDragEnd()
                    },
                    onDragCancel = {
                        dragging = false
                        onDragEnd()
                    },
                ) { change, _ ->
                    if (durationMs > 0) {
                        val ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                        onDrag((ratio * durationMs).toLong())
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(track)
                .background(colors.surfaceHigh),
        )
        Box(
            Modifier
                .fillMaxWidth(progress)
                .height(track)
                .background(colors.secondary),
        )
        // Квадратный бегунок вместо круглой Material-ручки: круг здесь
        // читается как чужой элемент поверх пиксельной графики.
        Box(
            Modifier
                .padding(start = with(density) { (widthPx * progress).toDp() })
                .size(thumb)
                .background(colors.text),
        )
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

/** Пока играет — четыре раза в секунду; на паузе опроса нет вовсе. */
private const val POSITION_POLL_MS = 250L

/** Сколько раз по полсекунды ждём тип записи, пока поток не получен. */
private const val VIDEO_PROBES = 24
private const val LINE_SEEK_MARGIN_MS = 2_000L

/** Подсказка жестов висит, пока её не прочтут, но не дольше. */
private const val HINT_MS = 9_000L
private val LYRICS_HEIGHT = 440.dp

/** Смахивание короче этого — случайное движение, а не переключение трека. */
private const val SWIPE_THRESHOLD_PX = 120f

private const val GLOW_ALPHA = 0.3f
private const val GLOW_STOP = 0.55f

/**
 * Готовые переделки с YouTube — вторая дорога к slowed рядом со своей.
 *
 * Своя версия замедляет оригинал; здесь — чужой залитый эдит, со своим
 * сведением и эхом. Ответ показывается только для того трека, к которому
 * он относится: «не нашлось» от прошлой песни на новой было бы враньём.
 */
@Composable
private fun EditFinder(
    songId: String,
    edit: EditSearch,
    onFind: (EditKind) -> Unit,
) {
    val colors = LocalW0yColors.current
    SectionLabel(stringResource(R.string.player_edit_title))
    Text(
        text = stringResource(R.string.player_edit_desc),
        style = MaterialTheme.typography.bodySmall,
        color = colors.textMuted,
    )
    Spacer(Modifier.height(10.dp))
    val searching = edit is EditSearch.Searching
    Row {
        PixelButton(
            text = "SLOWED",
            onClick = { onFind(EditKind.SLOWED) },
            enabled = !searching,
            fill = colors.surfaceHigh,
        )
        Spacer(Modifier.width(12.dp))
        PixelButton(
            text = "SPED UP",
            onClick = { onFind(EditKind.SPED_UP) },
            enabled = !searching,
            fill = colors.surfaceHigh,
        )
    }
    val status =
        when (edit) {
            is EditSearch.Searching -> if (edit.songId == songId) stringResource(R.string.player_edit_searching) else null
            is EditSearch.NotFound -> if (edit.songId == songId) stringResource(R.string.player_edit_none) else null
            is EditSearch.Playing -> if (edit.songId == songId) stringResource(R.string.player_edit_playing, edit.title) else null
            EditSearch.Idle -> null
        }
    if (status != null) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = status,
            style = MaterialTheme.typography.bodySmall,
            color = if (edit is EditSearch.NotFound) colors.secondary else colors.accent,
        )
    }
}

private val LYRICS_LANGS = listOf("en", "ru", "uk", "pl", "es", "de", "fr", "it", "pt", "tr", "ja", "ko", "zh-CN")

@Composable
private fun LyricsLangRow(selected: String, failed: Boolean, onSelect: (String) -> Unit) {
    val colors = LocalW0yColors.current
    if (com.texfi.w0y.ui.theme.isHair) {
        // Hairline: тихая строка моно-подписей, выбранный язык — в мягкой капсуле. Языков много —
        // строка прокручивается вбок, а выбранный сразу виден.
        val langs = listOf("") + LYRICS_LANGS
        val listState = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = (langs.indexOf(selected) - 2).coerceAtLeast(0))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (failed) R.string.player_lyrics_translate_fail else R.string.player_lyrics_translate).asLabel(),
                style = com.texfi.w0y.ui.theme.HairLabelStyle,
                color = if (failed) com.texfi.w0y.ui.theme.Contrast.ensure(colors.accent, colors.background) else colors.textMuted,
                maxLines = 1,
            )
            Spacer(Modifier.width(10.dp))
            androidx.compose.foundation.lazy.LazyRow(state = listState, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                items(langs) { code ->
                    val active = code == selected
                    val bg by animateColorAsState(if (active) colors.text.copy(alpha = 0.14f) else Color.Transparent, com.texfi.w0y.ui.components.hairSpec(), label = "lyrLang")
                    Text(
                        text = if (code.isEmpty()) stringResource(R.string.player_lyrics_translate_off).asLabel() else code.substringBefore('-').uppercase(),
                        style = com.texfi.w0y.ui.theme.HairLabelStyle,
                        color = if (active) colors.text else colors.textMuted,
                        modifier =
                            Modifier
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                                .background(bg)
                                .clickable { onSelect(code) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
        }
        return
    }
    Column(Modifier.padding(bottom = 10.dp)) {
        Text(
            text =
                if (failed) {
                    stringResource(R.string.player_lyrics_translate_fail)
                } else {
                    stringResource(R.string.player_lyrics_translate)
                },
            style = MaterialTheme.typography.bodySmall,
            color = if (failed) colors.accent else colors.textMuted,
        )
        Spacer(Modifier.height(6.dp))
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("") + LYRICS_LANGS) { code ->
                val active = code == selected
                Text(
                    text = if (code.isEmpty()) stringResource(R.string.player_lyrics_translate_off) else code.substringBefore('-').uppercase(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (active) colors.text else colors.textMuted,
                    modifier =
                        Modifier
                            .background(if (active) colors.accentDeep else colors.surface)
                            .border(2.dp, if (active) colors.accent else colors.border)
                            .clickable { onSelect(code) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** «3:15» или «1:02:03» в миллисекундах; непонятное — ноль. */
private fun parseDurationMs(text: String?): Long {
    val parts = text?.trim()?.split(':')?.map { it.toLongOrNull() ?: return 0L } ?: return 0L
    if (parts.isEmpty() || parts.size > 3) return 0L
    return parts.fold(0L) { acc, v -> acc * 60 + v } * 1000L
}

/** Визуализатор после посадки обложки: пауза, чтобы посадку было видно, и раскрытие кругом. */
private const val REVEAL_PAUSE_MS = 120L
private const val REVEAL_MS = 420
