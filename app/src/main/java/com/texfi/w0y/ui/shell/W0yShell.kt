package com.texfi.w0y.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.platform.testTag
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.LaunchedEffect
import com.texfi.w0y.ui.components.trackTouchOrigin
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import com.texfi.w0y.ui.theme.screenBackdrop
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.texfi.w0y.R
import com.texfi.w0y.data.StartTab
import com.texfi.w0y.data.UiStyle
import com.texfi.w0y.ui.components.LocalCompactRows
import com.texfi.w0y.ui.components.Buzz
import com.texfi.w0y.ui.components.LocalHaptics
import com.texfi.w0y.ui.components.rememberHaptics
import com.texfi.w0y.ui.components.LocalPlayingSongId
import com.texfi.w0y.ui.components.AddToPlaylistPanel
import com.texfi.w0y.ui.components.LocalSongActions
import com.texfi.w0y.ui.components.MiniPlayer
import com.texfi.w0y.ui.components.FloatingNavBar
import com.texfi.w0y.ui.components.NavItem
import androidx.compose.foundation.layout.widthIn
import com.texfi.w0y.ui.components.SongActions
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.ui.components.softEnter
import com.texfi.w0y.ui.components.W0yMotion
import com.texfi.w0y.ui.components.pressScale
import com.texfi.w0y.ui.components.popWhenActivated
import com.texfi.w0y.ui.components.PixelSprite
import com.texfi.w0y.ui.components.DownloadToast
import com.texfi.w0y.ui.components.LocalDownloadProgress
import com.texfi.w0y.ui.components.Starfield
import com.texfi.w0y.ui.components.Sprites
import com.texfi.w0y.ui.nav.BrowseNavigator
import com.texfi.w0y.ui.nav.BrowseRoute
import com.texfi.w0y.ui.nav.LocalBrowseNavigator
import com.texfi.w0y.ui.screens.AlbumScreen
import com.texfi.w0y.ui.screens.ArtistScreen
import com.texfi.w0y.ui.screens.HomeScreen
import com.texfi.w0y.ui.screens.copyLinkAction
import com.texfi.w0y.ui.screens.LibraryScreen
import com.texfi.w0y.ui.screens.LibraryRoute
import com.texfi.w0y.ui.screens.LibraryViewModel
import com.texfi.w0y.ui.screens.LoginScreen
import com.texfi.w0y.ui.screens.PlayerScreen
import com.texfi.w0y.ui.screens.SearchScreen
import com.texfi.w0y.ui.screens.SettingsScreen
import com.texfi.w0y.ui.theme.LocalW0yColors
import com.texfi.w0y.ui.theme.screenBackground
import kotlinx.coroutines.flow.map

private enum class Tab(val labelRes: Int, val sprite: List<String>) {
    HOME(R.string.tab_home, Sprites.home),
    SEARCH(R.string.tab_search, Sprites.search),
    LIBRARY(R.string.tab_library, Sprites.library),
}

@Composable
fun W0yShell(viewModel: ShellViewModel = hiltViewModel()) {
    val colors = LocalW0yColors.current
    var tab by remember { mutableStateOf(Tab.HOME) }
    val startTab by viewModel.startTab.collectAsStateWithLifecycle()
    val launchTab by viewModel.launchTab.collectAsStateWithLifecycle()
    val compactRows by viewModel.compactRows.collectAsStateWithLifecycle()
    val lyricsDelayMs by viewModel.lyricsDelayMs.collectAsStateWithLifecycle()
    var startTabApplied by remember { mutableStateOf(false) }
    // Стартовый экран применяется один раз за запуск: иначе возврат на
    // «дом» перекидывал бы обратно при каждом чтении настроек.
    LaunchedEffect(launchTab) {
        if (!startTabApplied && launchTab != null) {
            tab = when (launchTab) {
                StartTab.SEARCH -> Tab.SEARCH
                StartTab.LIBRARY -> Tab.LIBRARY
                else -> Tab.HOME
            }
            startTabApplied = true
        }
    }
    // Последняя вкладка запоминается после применения стартовой, иначе
    // начальное «дом» затёрло бы сохранённое значение.
    LaunchedEffect(tab, startTabApplied) {
        if (startTabApplied) {
            viewModel.setLastTab(
                when (tab) {
                    Tab.HOME -> StartTab.HOME
                    Tab.SEARCH -> StartTab.SEARCH
                    Tab.LIBRARY -> StartTab.LIBRARY
                },
            )
        }
    }
    val playerState by viewModel.player.state.collectAsStateWithLifecycle()
    var playerExpanded by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var standOpen by remember { mutableStateOf(false) }
    var loginOpen by remember { mutableStateOf(false) }
    // Приветствие после входа: один раз, сразу за экраном входа.
    var welcomeOpen by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var loginBusy by remember { mutableStateOf(false) }
    val libraryViewModel: LibraryViewModel = hiltViewModel()
    val welcomeSeen by viewModel.welcomeSeen.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val updateDeferred by viewModel.updateDeferred.collectAsStateWithLifecycle()
    val whatsNew by viewModel.whatsNew.collectAsStateWithLifecycle()
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val stylePicked by viewModel.stylePicked.collectAsStateWithLifecycle()
    val showIslandOffer by viewModel.showIslandOffer.collectAsStateWithLifecycle()
    val uiStyle by viewModel.uiStyle.collectAsStateWithLifecycle()
    val smoothGlass by viewModel.smoothGlass.collectAsStateWithLifecycle()
    val accent by viewModel.accent.collectAsStateWithLifecycle()
    val customAccent by viewModel.customAccent.collectAsStateWithLifecycle()
    val animatedBackground by viewModel.animatedBackground.collectAsStateWithLifecycle()
    val backdropMode by viewModel.backdropMode.collectAsStateWithLifecycle()
    val dockConfig by viewModel.dockConfig.collectAsStateWithLifecycle()
    val backdropImage by viewModel.backdropImage.collectAsStateWithLifecycle()
    val haptics by viewModel.haptics.collectAsStateWithLifecycle()
    val hapticLevel by viewModel.hapticLevel.collectAsStateWithLifecycle()
    // Заставка играет один раз за запуск, а не при каждом повороте экрана.
    var introDone by rememberSaveable { mutableStateOf(false) }
    val shellPrefs by viewModel.prefs.collectAsStateWithLifecycle()
    val libraryRoute by libraryViewModel.route.collectAsStateWithLifecycle()
    val browseStack = remember { mutableStateListOf<BrowseRoute>() }
    val navigator = remember { BrowseNavigator { route -> browseStack.add(route) } }
    // Верхний экран стека нужен и во время анимации закрытия, когда стек
    // уже пуст, — иначе на последнем кадре рисовать нечего.
    var lastBrowse by remember { mutableStateOf<BrowseRoute?>(null) }
    browseStack.lastOrNull()?.let { lastBrowse = it }

    // «Назад» по слоям: закрывается то, что открыто последним.
    //
    // Система отдаёт жест самому новому из включённых обработчиков. Один общий
    // обработчик, заведённый при старте, оказывался старше всего, что открывали
    // потом, — и любой слой, заведённый позже (папка, панель, экран внутри),
    // перехватывал жест не в свою очередь. Поэтому у каждого слоя свой
    // обработчик, и заводится он в момент открытия слоя: порядок регистрации
    // совпадает с порядком на экране. Плеер заводит свой в PlayerSheet.
    //
    // Нижний уровень — вкладки и разделы «Моё»: он самый старый и срабатывает,
    // когда сверху ничего не открыто.
    BackHandler(enabled = libraryRoute != LibraryRoute.Root || tab != Tab.HOME) {
        if (libraryRoute != LibraryRoute.Root) libraryViewModel.back() else tab = Tab.HOME
    }
    if (browseStack.isNotEmpty()) BackHandler { browseStack.removeAt(browseStack.lastIndex) }
    if (settingsOpen) BackHandler { settingsOpen = false }
    if (loginOpen) BackHandler { loginOpen = false }

    // Нажатие на плеер в шторке или на виджет: окно уже открыто — открываем плеер в нём.
    val openPlayerRequest by OpenRequests.player.collectAsStateWithLifecycle()
    LaunchedEffect(openPlayerRequest, playerState.song != null) {
        if (openPlayerRequest && playerState.song != null) {
            OpenRequests.player.value = false
            browseStack.clear()
            settingsOpen = false
            playerExpanded = true
        }
    }

    val downloadProgress by viewModel.downloads.progress.collectAsStateWithLifecycle()
    val menuViewModel: SongMenuViewModel = hiltViewModel()
    val menuPlaylists by menuViewModel.playlists.collectAsStateWithLifecycle()
    var menuSong by remember { mutableStateOf<SongItem?>(null) }
    var menuNewName by remember { mutableStateOf<String?>(null) }
    val songActions =
        remember(menuViewModel) {
            SongActions(
                playNext = menuViewModel.player::playNext,
                enqueue = menuViewModel.player::enqueue,
                openMenu = { menuSong = it },
            )
        }

    val deleteProtection by viewModel.deleteProtection.collectAsStateWithLifecycle()
    val undoController = remember { com.texfi.w0y.ui.components.UndoController() }
    val generalUndo by undoController.current.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(generalUndo?.id) {
        val item = generalUndo ?: return@LaunchedEffect
        kotlinx.coroutines.delay(com.texfi.w0y.ui.components.UndoController.VISIBLE_MS)
        undoController.dismiss(item.id)
    }
    val modalDim = remember { com.texfi.w0y.ui.screens.ModalDim() }
    val coverFlight = remember { com.texfi.w0y.ui.components.CoverFlight() }
    // Лёгкий режим: по настройке, а в «Авто» — сам на слабом телефоне.
    val shellContext = androidx.compose.ui.platform.LocalContext.current
    val lite =
        when (shellPrefs?.liteMode ?: com.texfi.w0y.data.LiteMode.AUTO) {
            com.texfi.w0y.data.LiteMode.ON -> true
            com.texfi.w0y.data.LiteMode.OFF -> false
            com.texfi.w0y.data.LiteMode.AUTO -> {
                // По памяти — сразу; если телефон всё равно не тянет — замер кадров включит сам.
                val byMemory = remember { com.texfi.w0y.ui.theme.DeviceClass.isWeak(shellContext) }
                byMemory || com.texfi.w0y.ui.theme.DeviceClass.janky.value
            }
        }
    com.texfi.w0y.ui.theme.SixtyHz(lite)
    com.texfi.w0y.ui.theme.JankWatch(enabled = (shellPrefs?.liteMode ?: com.texfi.w0y.data.LiteMode.AUTO) == com.texfi.w0y.data.LiteMode.AUTO && !lite)
    CompositionLocalProvider(
        com.texfi.w0y.ui.components.LocalPlaylistMembership provides remember(menuViewModel) {
            com.texfi.w0y.ui.components.PlaylistMembership(
                of = { id -> menuViewModel.playlistsWith(id).map { list -> list.map { it.id }.toSet() } },
                remove = menuViewModel::removeFromPlaylist,
            )
        },
        com.texfi.w0y.ui.theme.LocalLiteGraphics provides lite,
        com.texfi.w0y.ui.components.LocalCoverFlight provides coverFlight,
        com.texfi.w0y.ui.screens.LocalModalDim provides modalDim,
        LocalDownloadProgress provides downloadProgress,
        LocalBrowseNavigator provides navigator,
        LocalCompactRows provides com.texfi.w0y.ui.theme.hairLook.compact,
        LocalHaptics provides haptics,
        com.texfi.w0y.ui.components.LocalLyricsDelayMs provides lyricsDelayMs,
        com.texfi.w0y.ui.components.LocalHapticLevel provides hapticLevel,
        LocalPlayingSongId provides playerState.song?.id,
        com.texfi.w0y.ui.components.LocalIsPlaying provides playerState.isPlaying,
        LocalSongActions provides songActions,
        com.texfi.w0y.ui.components.LocalDeleteProtection provides deleteProtection,
        com.texfi.w0y.ui.components.LocalUndo provides undoController,
    ) {
    com.texfi.w0y.ui.theme.ProvideBackdrop(backdropMode, playerState.song?.thumbnailUrl, backdropImage) {
    val haptic = rememberHaptics()
    val hair = com.texfi.w0y.ui.theme.isHair
    val swipeDismiss by viewModel.swipeDismiss.collectAsStateWithLifecycle()
    var undoVisible by remember { mutableStateOf(false) }
    val dismissPlayer: () -> Unit = {
        playerExpanded = false
        if (viewModel.player.dismissPlayer()) {
            haptic(Buzz.MINIMIZE)
            undoVisible = true
        }
    }
    // Окно «Отменить» закрывается само: очередь после него больше не хранится.
    LaunchedEffect(undoVisible) {
        if (undoVisible) {
            kotlinx.coroutines.delay(com.texfi.w0y.playback.MiniDismiss.UNDO_MS)
            viewModel.player.commitDismiss()
            undoVisible = false
        }
    }
    // Любой запущенный трек возвращает плеер и убирает «Отменить».
    LaunchedEffect(playerState.song?.id) { if (playerState.song != null) undoVisible = false }
    // Стеклянный Smooth: экран уходит под нижние панели, а они его размывают
    // и преломляют. В остальных стилях панели стоят под экраном, как раньше:
    // список кончается над ними, и под непрозрачной панелью ничего не прячется.
    val glassBars = com.texfi.w0y.ui.theme.isSmooth && com.texfi.w0y.ui.theme.styleTokens.glass
    // Hairline New: матовый остров тоже размывает экран под собой.
    val island = com.texfi.w0y.ui.theme.isIsland
    val barBackdrop = com.texfi.w0y.ui.theme.rememberScreenBackdrop()
    // Остров парит над экраном: на Главной, в поиске и в корне «Моё» экран идёт под ним до самого низа
    // (последняя строка достаётся отступом). А в «Скачанном», «Моих файлах», «Истории», «Лайках» и в
    // настройках экран обрезается по острову: он занимает место, и список физически кончается над ним.
    val overlayBars = true
    val cutBars =
        !glassBars &&
            (
                settingsOpen ||
                    (
                        !island && tab == Tab.LIBRARY && browseStack.isEmpty() &&
                            (libraryRoute == LibraryRoute.Downloads || libraryRoute == LibraryRoute.Files || libraryRoute == LibraryRoute.History || libraryRoute == LibraryRoute.Liked)
                    )
            )
    androidx.compose.runtime.SideEffect {
        com.texfi.w0y.data.CrashReporter.screen = when {
            standOpen -> "STAND"
            playerExpanded -> "PLAYER"
            settingsOpen -> "SETTINGS"
            browseStack.isNotEmpty() -> "BROWSE"
            else -> tab.name
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    // almost: листаешь вниз — вкладки прячутся, вверх — возвращаются. Ловится любая прокрутка
    // вложенных списков; смена вкладки или страницы возвращает их сразу.
    var dockTucked by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(tab, browseStack.size, settingsOpen) { dockTucked = false }
    val tuckStep = with(density) { 28.dp.toPx() }
    val dockScroll = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            var run = 0f
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                val dy = consumed.y
                if (dy == 0f) return androidx.compose.ui.geometry.Offset.Zero
                run = if (kotlin.math.sign(dy) == kotlin.math.sign(run)) run + dy else dy
                if (run < -tuckStep) dockTucked = true
                if (run > tuckStep) dockTucked = false
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    var barsHeightPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val barsHeightTarget = with(density) { barsHeightPx.toDp() }
    // Мини-плеер появляется и исчезает: отступ списков едет плавно, а не рывком.
    val barsHeight by androidx.compose.animation.core.animateDpAsState(barsHeightTarget, androidx.compose.animation.core.tween(220), label = "barsInset")
    val bars: @Composable (Modifier) -> Unit = { modifier ->
        CompositionLocalProvider(com.texfi.w0y.ui.theme.LocalBarBackdrop provides if (glassBars || island) barBackdrop else null) {
        Column(
            modifier
                .fillMaxWidth()
                .testTag("island")
                .onSizeChanged { barsHeightPx = it.height },
        ) {
            DownloadToast(
                notices = viewModel.downloads.notices,
                onOpen = {
                    browseStack.clear()
                    playerExpanded = false
                    settingsOpen = false
                    libraryViewModel.open(LibraryRoute.Downloads)
                    tab = Tab.LIBRARY
                },
            )
            val mini: @Composable () -> Unit = {
                MiniPlayer(
                    state = playerState,
                    positionProvider = viewModel.player::positionMs,
                    onToggle = viewModel.player::togglePlayPause,
                    onNext = { viewModel.player.skipNext() },
                    onPrevious = { viewModel.player.skipPrevious() },
                    onExpand = { playerExpanded = true },
                    onDismiss = if (hair && swipeDismiss) dismissPlayer else null,
                    docked = hair,
                )
            }
            val navItems = Tab.entries.map { NavItem(stringResource(it.labelRes), it.sprite) }
            if (hair) {
                // Hairline: парящая панель — мини-плеер и навигация в одном корпусе.
                com.texfi.w0y.ui.components.HairDock(
                    state = playerState,
                    positionProvider = viewModel.player::positionMs,
                    items = navItems,
                    selected = tab.ordinal,
                    onSelect = {
                        browseStack.clear()
                        tab = Tab.entries[it]
                        settingsOpen = false
                    },
                    modifier = Modifier.navigationBarsPadding(),
                    config = dockConfig,
                    tucked = island && dockTucked && playerState.song != null,
                    searchIndex = Tab.SEARCH.ordinal,
                    homeIndex = Tab.HOME.ordinal,
                    libraryIndex = Tab.LIBRARY.ordinal,
                    mini = mini,
                )
            } else {
                // Мини-плеер и навигация — плавающие блоки в одной колонке с
                // контентом: список заканчивается над ними и ничем не закрыт.
                // На широком экране блоки стоят по центру, не растягиваясь.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = BAR_MAX_WIDTH)) {
                        mini()
                        FloatingNavBar(
                            items = navItems,
                            selected = tab.ordinal,
                            onSelect = {
                                browseStack.clear()
                                tab = Tab.entries[it]
                                settingsOpen = false
                            },
                            standalone = Tab.SEARCH.ordinal,
                        )
                    }
                }
            }
        }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .trackTouchOrigin()
            .screenBackground(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .screenBackdrop(barBackdrop)
                // Фон — внутри записи: без него текст на прозрачном размывался
                // в бледное пятно, и сквозь стекло читался чёткий оригинал.
                .screenBackground(),
        ) {
        // Фон экосистемы: он виден в промежутках между карточками и
        // строками — как на сайте, где чёрный тоже не пустой.
        if (hair) {
            // Hairline: «чертёжный лист» — сетка, холодный отсвет и свет обложки. Градиенты, без размытия.
            com.texfi.w0y.ui.components.HairBackdrop(playerState.song?.thumbnailUrl, Modifier.fillMaxSize())
        } else if (com.texfi.w0y.ui.theme.isSmooth) {
            com.texfi.w0y.ui.components.SmoothBackdrop(playerState.song?.thumbnailUrl, Modifier.fillMaxSize())
        } else {
            Starfield(Modifier.fillMaxSize(), animated = animatedBackground && !lite)
        }
        // Праздник на фоне: снег зимой, туман и летучие мыши на Хэллоуин. Пока плеер раскрыт — замирает.
        val season by viewModel.seasonFx.collectAsStateWithLifecycle()
        if (!lite) com.texfi.w0y.ui.components.SeasonLayer(season.first, season.second, active = !playerExpanded && !standOpen, modifier = Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                // Строку состояния каждый слой отступает сам: шапки артиста и плейлиста в Hairline New
                // заходят под неё до самого верха экрана, остальные экраны начинаются ниже, как раньше.
                .padding(bottom = if (cutBars) barsHeight else 0.dp)
                .then(if (island) Modifier.nestedScroll(dockScroll) else Modifier),
        ) {
            CompositionLocalProvider(com.texfi.w0y.ui.components.LocalBottomInset provides if (cutBars) 0.dp else barsHeight, com.texfi.w0y.ui.components.LocalCutBottom provides if (cutBars) barsHeight else 0.dp) {
                // Смена вкладки — спокойное ступенчатое проявление: экран стоит
                // на месте с первого кадра, без ожидания и без цветных блоков.
                Box(Modifier.fillMaxSize().softEnter(tab).then(if (tab == Tab.LIBRARY) Modifier else Modifier.statusBarsPadding())) {
                when (tab) {
                    Tab.HOME ->
                        HomeScreen(
                            onOpenSettings = { settingsOpen = true },
                            onOpenPlayer = { playerExpanded = true },
                            onOpenLocalPlaylist = { id ->
                                libraryViewModel.open(LibraryRoute.Local(id))
                                tab = Tab.LIBRARY
                            },
                        )
                    Tab.SEARCH -> SearchScreen()
                    Tab.LIBRARY -> LibraryScreen(onOpenLogin = { loginOpen = true })
                }
                }

                // Артист и альбом ложатся поверх вкладки, но не поверх
                // мини-плеера: на этих страницах чаще всего и переключают
                // трек, прятать управление на них было бы издевательством.
                BrowseOverlay(
                    visible = browseStack.isNotEmpty(),
                    route = lastBrowse,
                    onBack = { if (browseStack.isNotEmpty()) browseStack.removeAt(browseStack.lastIndex) },
                )
                // Настройки открываются внутри экрана, под нижними панелями: те
                // остаются на месте (со стеклом — размывают их), вкладка
                // закрывает настройки.
                SettingsLayer(settingsOpen, onClose = { settingsOpen = false }, onOpenLogin = { loginOpen = true })
            }
        }
        }
        if (hair && !cutBars) {
            // Экран идёт под островом; полоса под ним и у жестовой планки гаснет в фон, чтобы строки не торчали из-под острова.
            val fade = com.texfi.w0y.ui.theme.LocalW0yColors.current.background
            val inset = androidx.compose.foundation.layout.WindowInsets.Companion.navigationBars.asPaddingValues().calculateBottomPadding()
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(inset + 28.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, fade.copy(alpha = 0.92f)))),
            )
        }
        // Открыта нижняя панель — остров уезжает вниз, панель встаёт до низа экрана и ничем не обрезана.
        val barsAway by androidx.compose.animation.core.animateFloatAsState(
            if (modalDim.owner != null && !cutBars) 1f else 0f,
            androidx.compose.animation.core.tween(180, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            label = "barsAway",
        )
        if (overlayBars) {
            bars(
                Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer {
                        translationY = barsAway * (size.height + 24.dp.toPx())
                        alpha = 1f - barsAway
                    },
            )
        }
        // Где остров обрезает экран, панель кончается над ним: вуаль доходит до низа и ложится на островок.
        if (modalDim.alpha > 0f && cutBars) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(barsHeight)
                    .background(Color.Black.copy(alpha = modalDim.alpha))
                    .testTag("island-dim")
                    .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { modalDim.dismiss?.invoke() },
            )
        }

        val snackEnter =
            androidx.compose.animation.slideInVertically(androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 620f, visibilityThreshold = androidx.compose.ui.unit.IntOffset.VisibilityThreshold)) { it } +
                androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 620f), initialScale = 0.92f) +
                fadeIn(tween(120))
        val snackExit = androidx.compose.animation.slideOutVertically(tween(160)) { it / 2 } + fadeOut(tween(140))
        // «Остановлено · Отменить» — четыре секунды после того, как плеер убрали жестом.
        AnimatedVisibility(
            visible = undoVisible,
            // Плашка выезжает снизу пружиной и чуть подрастает, уходит вниз быстрее.
            enter = snackEnter,
            exit = snackExit,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = barsHeight + 12.dp),
        ) {
            com.texfi.w0y.ui.components.HairSnack(
                message = stringResource(R.string.hl_mini_stopped),
                action = stringResource(R.string.hl_undo),
                onAction = {
                    undoVisible = false
                    viewModel.player.undoDismiss()
                },
            )
        }

        // «Убрано · Вернуть» после лёгкого удаления: над островом, ~6 секунд.
        AnimatedVisibility(
            visible = generalUndo != null,
            // Плашка выезжает снизу пружиной и чуть подрастает, уходит вниз быстрее.
            enter = snackEnter,
            exit = snackExit,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = barsHeight + 12.dp + if (undoVisible) 56.dp else 0.dp),
        ) {
            val item = generalUndo
            com.texfi.w0y.ui.components.HairSnack(
                message = item?.message.orEmpty(),
                action = stringResource(R.string.hl_undo),
                onAction = undoController::undo,
            )
        }

        PlayerSheet(
            expanded = playerExpanded && playerState.song != null,
            onCollapse = { playerExpanded = false },
        ) {
            PlayerScreen(onCollapse = { playerExpanded = false }, onStand = { standOpen = true })
        }
        // Обложка перелетает между плеером и мини-плеером, пока шторка едет.
        com.texfi.w0y.ui.components.CoverFlightLayer(coverFlight, playerState.song?.thumbnailUrl)
        // Нажатый трек (где угодно): когда он заиграл, его обложка летит в мини-плеер.
        LaunchedEffect(playerState.song?.id) { coverFlight.onSongChanged(playerState.song?.id) }
        com.texfi.w0y.ui.components.PickFlightLayer(coverFlight)

        menuSong?.let { song ->
            val close = {
                menuSong = null
                menuNewName = null
            }
            CompositionLocalProvider(com.texfi.w0y.ui.theme.LocalPanelBackdrop provides if (glassBars) barBackdrop else null) {
            AddToPlaylistPanel(
                song = song,
                playlists = menuPlaylists.map { it.id to it.name },
                newName = menuNewName,
                onNewNameChange = { menuNewName = it },
                onPick = {
                    menuViewModel.addToPlaylist(it, song)
                    close()
                },
                onCreate = {
                    menuViewModel.createPlaylistWith(it, song)
                    close()
                },
                onDismiss = close,
                onPlayNext = {
                    menuViewModel.player.playNext(song)
                    close()
                },
                onEnqueue = {
                    menuViewModel.player.enqueue(song)
                    close()
                },
                onDownload = {
                    menuViewModel.download(song)
                    close()
                },
                onArtist = { artist ->
                    navigator.open(BrowseRoute.Artist(artist.id, artist.name, song.thumbnailUrl))
                    close()
                },
                onCopyLink = copyLinkAction(song),
                onAlbum =
                    song.albumId?.let { id ->
                        {
                            navigator.open(BrowseRoute.Album(id, song.album ?: song.title, song.thumbnailUrl))
                            close()
                        }
                    },
            )
            }
        }


        // Приветствие поверх всего: на первом запуске за ним ещё нечего
        // смотреть, а сразу после него — уже настроенное приложение.
        if (welcomeSeen == false) {
            androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.beginOnboarding() }
            val signedIn by libraryViewModel.isSignedIn.collectAsStateWithLifecycle()
            val accountName by libraryViewModel.accountName.collectAsStateWithLifecycle()
            Onboarding(
                signedIn = signedIn,
                accountName = accountName,
                onSignIn = { loginOpen = true },
                onDone = viewModel::completeWelcome,
            )
        }

        // Обновления: после приветствия, поверх всего — «что нового» после обновления или «доступна новая версия».
        if (welcomeSeen == true) {
            androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.onUpdatesLaunch() }
            UpdateDialogs(
                state = updateState,
                deferredTag = updateDeferred,
                whatsNew = whatsNew,
                onDownload = viewModel::downloadUpdate,
                onInstall = viewModel::installUpdate,
                onDefer = viewModel::deferUpdate,
                onCloseWhatsNew = viewModel::dismissWhatsNew,
                choices = com.texfi.w0y.data.ReleaseChoices.of(com.texfi.w0y.BuildConfig.VERSION_CODE),
                prefs = shellPrefs,
                onChoice = viewModel::setReleaseChoice,
            )
        }

        // Hairline New (бета) — один раз тем, кто обновился: после «что нового», не поверх него.
        // Ответ прячет окно сразу, не дожидаясь записи настроек на диск.
        var islandAnswered by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
        // «Что нового» после обновления — страницей во весь экран; переход на almost — её последним шагом.
        val whatsNewNow = whatsNew
        if (welcomeSeen == true && whatsNewNow != null) {
            WhatsNewPage(
                whatsNew = whatsNewNow,
                choices = com.texfi.w0y.data.ReleaseChoices.of(com.texfi.w0y.BuildConfig.VERSION_CODE),
                prefs = shellPrefs,
                onChoice = viewModel::setReleaseChoice,
                offerAlmost = showIslandOffer && !islandAnswered,
                onOfferAnswered = { islandAnswered = true; viewModel.answerIslandOffer(false) },
                onClose = viewModel::dismissWhatsNew,
            )
        }
        if (showIslandOffer && whatsNew == null && !islandAnswered) {
            IslandOfferDialog(
                onTry = { islandAnswered = true; viewModel.answerIslandOffer(true) },
                onStay = { islandAnswered = true; viewModel.answerIslandOffer(false) },
            )
        }

        // Знакомство с жестами — на главной после первого запуска; обновившимся тоже один раз.
        // Не поверх «что нового» и предложения Hairline New: по очереди.
        val tourSeen by viewModel.tourSeen.collectAsStateWithLifecycle()
        var tourClosed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
        if (welcomeSeen == true && tourSeen == false && !tourClosed && whatsNew == null && !(showIslandOffer && !islandAnswered) && introDone) {
            GestureTour(onDone = { tourClosed = true; viewModel.completeTour() })
        }

        // Подставка — поверх всего, включая плеер и навигацию.
        if (standOpen && playerState.song != null) {
            val context = androidx.compose.ui.platform.LocalContext.current
            StandScreen(
                onExit = { reason ->
                    standOpen = false
                    reason.message?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() }
                },
            )
        }

        if (welcomeOpen) {
            val name by libraryViewModel.accountName.collectAsStateWithLifecycle()
            val avatar by libraryViewModel.accountAvatar.collectAsStateWithLifecycle()
            val syncing by libraryViewModel.syncing.collectAsStateWithLifecycle()
            val lists by libraryViewModel.playlists.collectAsStateWithLifecycle()
            val liked by libraryViewModel.liked.collectAsStateWithLifecycle()
            val albums by libraryViewModel.accountAlbums.collectAsStateWithLifecycle()
            com.texfi.w0y.ui.components.HairWelcome(
                name = name,
                avatar = avatar,
                syncing = syncing,
                playlists = lists.count { it.remoteId != null },
                likes = liked.size,
                albums = albums.size,
                onDone = { welcomeOpen = false },
            )
        }

        // Пиксельное перо — заставка Pixel/Smooth; в Hairline экран открывается сразу.
        // Заставку можно выключить (Настройки → Вид или окно после обновления). Пока настройки
        // не прочитаны, она идёт: выключенная оборвётся через кадр-другой, а не мигнёт позже.
        if (!introDone && shellPrefs?.introAnimation == false) introDone = true
        if (!introDone && hair) {
            com.texfi.w0y.ui.components.HairIntro(onFinished = { introDone = true }, icon = shellPrefs?.appIcon ?: com.texfi.w0y.data.AppIcon.W)
        } else if (!introDone) {
            FeatherIntro(onFinished = { introDone = true })
        }

        AnimatedVisibility(
            visible = loginOpen,
            enter = slideInVertically(tween(W0yMotion.MID_MS, easing = W0yMotion.StepBack)) { it / 2 },
            exit = slideOutVertically(tween(W0yMotion.FAST_MS, easing = W0yMotion.Step)) { it / 2 },
        ) {
            LoginScreen(
                busy = loginBusy,
                error = loginError,
                onCookie = { cookie ->
                    if (!loginBusy) {
                        loginBusy = true
                        loginError = null
                        libraryViewModel.onSignedIn(cookie) { message ->
                            loginBusy = false
                            loginError = message
                            haptic(if (message == null) Buzz.DONE else Buzz.ERROR)
                            if (message == null) {
                                loginOpen = false
                                // Hairline: после входа — экран приветствия с итогом сверки.
                                if (hair) welcomeOpen = true
                            }
                        }
                    }
                },
                onClose = {
                    loginOpen = false
                    loginError = null
                },
            )
        }
    }
    }
}
}

/**
 * Слой страниц артиста и альбома.
 *
 * Вынесен в отдельную функцию не для красоты: внутри `Column` компилятор
 * выбирает `ColumnScope.AnimatedVisibility`, а здесь нужен обычный.
 */
@Composable
private fun BrowseOverlay(visible: Boolean, route: BrowseRoute?, onBack: () -> Unit) {
    val colors = LocalW0yColors.current
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(tween(W0yMotion.FAST_MS, easing = W0yMotion.StepWide)) { it / 3 },
        exit = slideOutHorizontally(tween(W0yMotion.FAST_MS, easing = W0yMotion.StepWide)) { it / 3 },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .screenBackground()
                // Артист в Hairline New — портрет до самого верха; альбом и прочие стили — ниже строки состояния.
                .then(if (route is BrowseRoute.Artist && com.texfi.w0y.ui.theme.isIsland) Modifier else Modifier.statusBarsPadding()),
        ) {
            when (route) {
                is BrowseRoute.Artist -> ArtistScreen(route = route, onBack = onBack)
                is BrowseRoute.Album -> AlbumScreen(route = route, onBack = onBack)
                null -> Unit
            }
        }
    }
}

private val BAR_MAX_WIDTH = 560.dp

/** Настройки с выездом снизу — одна обёртка для обоих мест, где они живут. */
@Composable
private fun SettingsLayer(visible: Boolean, onClose: () -> Unit, onOpenLogin: () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(tween(W0yMotion.MID_MS, easing = W0yMotion.StepBack)) { it / 3 },
        exit = slideOutVertically(tween(W0yMotion.FAST_MS, easing = W0yMotion.Step)) { it / 3 },
    ) {
        // Фон под строкой состояния тоже свой: иначе там просвечивал бы экран под настройками.
        Box(Modifier.fillMaxSize().screenBackground()) {
            // almost: фото на корне настроек уходит под строку состояния, отступ сверху настройки ставят сами.
            Box(if (com.texfi.w0y.ui.theme.isIsland) Modifier else Modifier.statusBarsPadding()) {
                SettingsScreen(onClose = onClose, onOpenLogin = onOpenLogin)
            }
        }
    }
}
