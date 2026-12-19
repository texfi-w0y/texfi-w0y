package com.texfi.w0y.ui.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.texfi.w0y.data.Accent
import com.texfi.w0y.data.SettingsRepository
import com.texfi.w0y.data.StartTab
import com.texfi.w0y.data.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.texfi.w0y.playback.DownloadsRepository
import com.texfi.w0y.playback.PlayerConnection
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** То, из чего собирается вид Hairline; уровень движения решается уже в окне, по системе. */
data class LookState(
    val weight: com.texfi.w0y.data.LineWeight = com.texfi.w0y.data.LineWeight.THIN,
    val corners: com.texfi.w0y.data.CornerStyle = com.texfi.w0y.data.CornerStyle.SHARP,
    val cover: com.texfi.w0y.data.CoverShape = com.texfi.w0y.data.CoverShape.ROUNDED,
    val layout: com.texfi.w0y.data.PlayerLayout = com.texfi.w0y.data.PlayerLayout.COVER,
    val caps: com.texfi.w0y.data.CapsMode = com.texfi.w0y.data.CapsMode.TITLES_LABELS,
    val density: com.texfi.w0y.data.Density = com.texfi.w0y.data.Density.COMFORTABLE,
    val motion: com.texfi.w0y.data.MotionMode = com.texfi.w0y.data.MotionMode.AUTO,
    val icons: com.texfi.w0y.data.IconStyle = com.texfi.w0y.data.IconStyle.LINE,
)

@HiltViewModel
class ShellViewModel @Inject constructor(
    val player: PlayerConnection,
    private val settings: SettingsRepository,
    val downloads: DownloadsRepository,
    private val stats: com.texfi.w0y.data.StatsRepository,
    private val updates: com.texfi.w0y.data.UpdateManager,
    playback: com.texfi.w0y.playback.PlaybackStarter,
) : ViewModel() {
    /** Играет очередь fl0w — для метки в мини-плеере. */
    val flow: StateFlow<com.texfi.w0y.recs.FlowNow?> = playback.flow

    val updateState: StateFlow<com.texfi.w0y.data.UpdateState> = updates.state
    val updateDeferred: StateFlow<String?> = updates.deferredTag
    val whatsNew: StateFlow<com.texfi.w0y.data.WhatsNew?> = updates.whatsNew

    /** Настройки целиком: заставка, магнит панелей, выбор новинок после обновления. Null — ещё не прочитаны. */
    val prefs: StateFlow<com.texfi.w0y.data.W0ySettings?> =
        settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Переключатель из окна «что оставить» после обновления — та же настройка, что в Настройках. */
    fun setReleaseChoice(choice: com.texfi.w0y.data.ReleaseChoice, on: Boolean) {
        viewModelScope.launch { choice.set(settings, on) }
    }

    /** Один раз за запуск, когда приветствие позади: проверка обновлений и «что нового». */
    fun onUpdatesLaunch() {
        viewModelScope.launch { updates.onLaunch(autoCheck = settings.settings.first().updateCheck) }
    }

    fun downloadUpdate(info: com.texfi.w0y.data.UpdateInfo) = updates.download(info)

    fun installUpdate(file: java.io.File) = updates.install(file)

    fun deferUpdate(info: com.texfi.w0y.data.UpdateInfo) = updates.defer(info)

    fun dismissWhatsNew() = updates.dismissWhatsNew()

    init {
        // Первый запуск после обновления: прослушивания, не дописанные в историю,
        // восстанавливаются по её меткам времени. Фоном, интерфейс не ждёт.
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                if (settings.statsBackfillVersion() < STATS_BACKFILL_VERSION) {
                    stats.backfill()
                    settings.setStatsBackfillVersion(STATS_BACKFILL_VERSION)
                }
            }.onFailure { timber.log.Timber.w(it, "Статистика: восстановление не удалось") }
        }
        viewModelScope.launch { runCatching { settings.migrateBackdropToPaper() } }
    }

    val smoothGlass: StateFlow<Boolean> =
        settings.settings
            .map { it.smoothGlass }
            .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun setSmoothGlass(value: Boolean) = viewModelScope.launch { settings.setSmoothGlass(value) }

    /** null, пока настройки не прочитаны: показывать приветствие вслепую нельзя. */
    val welcomeSeen: StateFlow<Boolean?> =
        settings.settings
            .map { it.welcomeSeen }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Первый запуск кончился. Выбора стиля больше нет — флаги старого выбора и предложения
     * Hairline New закрываются тут же, чтобы ни то ни другое не всплыло после.
     */
    fun completeWelcome() =
        viewModelScope.launch {
            settings.setIslandOffered(true)
            settings.setStylePicked(true)
            settings.setWelcomeSeen(true)
        }

    /**
     * Первый запуск начался: Hairline New ставится по-настоящему — с плеером-постером, точечным
     * фоном и подписями, а не только значением по умолчанию.
     */
    fun beginOnboarding() =
        viewModelScope.launch {
            if (settings.settings.first().uiStyle == com.texfi.w0y.data.UiStyle.ISLAND) settings.setUiStyle(com.texfi.w0y.data.UiStyle.ISLAND)
        }

    /** null, пока не прочитано: знакомство с жестами вслепую не показываем. */
    val tourSeen: StateFlow<Boolean?> =
        settings.settings
            .map { it.tourSeen }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun completeTour() = viewModelScope.launch { settings.setTourSeen(true) }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settings.setTheme(mode) }

    fun setStartTab(tab: StartTab) = viewModelScope.launch { settings.setStartTab(tab) }

    /** null, пока настройки не прочитаны: до этого экран не переключаем. */
    val startTab: StateFlow<StartTab?> =
        settings.settings
            .map { it.startTab }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Куда идти на старте: выбранная вкладка или последняя открытая. null, пока не прочитано. */
    val launchTab: StateFlow<StartTab?> =
        settings.settings
            .map { if (it.startTab == StartTab.LAST) it.lastTab else it.startTab }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setLastTab(tab: StartTab) = viewModelScope.launch { settings.setLastTab(tab) }

    val lyricsDelayMs: StateFlow<Int> =
        settings.settings
            .map { it.lyricsDelayMs }
            .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val compactRows: StateFlow<Boolean> =
        settings.settings
            .map { it.compactRows }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val look: StateFlow<LookState> =
        settings.settings
            .map {
                LookState(it.lineWeight, it.corners, it.coverShape, it.playerLayout, it.caps, it.density, it.motion, it.iconStyle)
            }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, LookState())

    val hapticLevel: StateFlow<com.texfi.w0y.data.HapticLevel> =
        settings.settings
            .map { it.hapticLevel }
            .stateIn(viewModelScope, SharingStarted.Eagerly, com.texfi.w0y.data.HapticLevel.FULL)

    val deleteProtection: StateFlow<Boolean> =
        settings.settings
            .map { it.deleteProtection }
            .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val swipeDismiss: StateFlow<Boolean> =
        settings.settings
            .map { it.swipeDismiss }
            .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val dockConfig: StateFlow<com.texfi.w0y.ui.components.DockConfig> =
        settings.settings
            .map { com.texfi.w0y.ui.components.DockConfig(it.dockShape, it.dockTint, it.dockLabels) }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, com.texfi.w0y.ui.components.DockConfig())

    /** Сезон и сила эффектов на фоне: снег зимой, туман и летучие мыши на Хэллоуин. */
    val seasonFx: StateFlow<Pair<com.texfi.w0y.data.SeasonMode, com.texfi.w0y.data.SeasonFx>> =
        settings.settings
            .map { it.seasonMode to it.seasonFx }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, com.texfi.w0y.data.SeasonMode.AUTO to com.texfi.w0y.data.SeasonFx.FULL)

    val backdropMode: StateFlow<com.texfi.w0y.data.BackdropMode> =
        settings.settings
            .map { it.backdropMode }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.texfi.w0y.data.BackdropMode.PAPER)

    val backdropImage: StateFlow<String?> =
        settings.settings
            .map { it.backdropImage }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val animatedBackground: StateFlow<Boolean> =
        settings.settings
            .map { it.animatedBackground }
            .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val accent: StateFlow<Accent> =
        settings.settings
            .map { it.accent }
            .stateIn(viewModelScope, SharingStarted.Eagerly, Accent.SAND)

    val customAccent: StateFlow<Int> =
        settings.settings
            .map { it.customAccent }
            .stateIn(viewModelScope, SharingStarted.Eagerly, 0xFFA06CFF.toInt())

    val haptics: StateFlow<Boolean> =
        settings.settings
            .map { it.haptics }
            .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val uiStyle: StateFlow<com.texfi.w0y.data.UiStyle> =
        settings.settings
            .map { it.uiStyle }
            .stateIn(viewModelScope, SharingStarted.Eagerly, com.texfi.w0y.data.UiStyle.HAIRLINE)

    /** null, пока настройки не прочитаны: выбор стиля вслепую не показываем. */
    val stylePicked: StateFlow<Boolean?> =
        settings.settings
            .map { it.stylePicked }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setUiStyle(style: com.texfi.w0y.data.UiStyle) = viewModelScope.launch { settings.setUiStyle(style) }

    fun setAccent(accent: Accent) = viewModelScope.launch { settings.setAccent(accent) }

    /** Выбор стиля закрыт — выбором или пропуском; больше не показываем. */
    fun completeStylePick() =
        viewModelScope.launch {
            // Новый пользователь видел Hairline New в самом выборе — отдельно не предлагаем.
            // Сначала этот флаг: иначе между двумя записями предложение успевает мелькнуть.
            settings.setIslandOffered(true)
            settings.setStylePicked(true)
        }

    /**
     * Показать ли предложение Hairline New. Считается из одного снимка настроек: флаги из разных
     * потоков обновляются вразнобой, и предложение успевало мелькнуть сразу после выбора стиля.
     */
    val showIslandOffer: StateFlow<Boolean> =
        settings.settings
            .map { it.welcomeSeen && it.stylePicked && !it.islandOffered && it.uiStyle != com.texfi.w0y.data.UiStyle.ISLAND }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Ответ на предложение Hairline New: попробовать — включить стиль; так или иначе больше не спрашивать. */
    fun answerIslandOffer(tryIt: Boolean) =
        viewModelScope.launch {
            if (tryIt) settings.setUiStyle(com.texfi.w0y.data.UiStyle.ISLAND)
            settings.setIslandOffered(true)
        }

    val theme: StateFlow<ThemeMode> =
        settings.settings
            .map { it.theme }
            .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.DARK)
}

private const val STATS_BACKFILL_VERSION = 1
