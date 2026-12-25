package com.texfi.w0y.ui.screens

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.texfi.w0y.R
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.data.Thumbnails
import com.texfi.w0y.playback.DownloadFailure
import com.texfi.w0y.playback.DownloadProgress
import com.texfi.w0y.playback.DownloadState
import com.texfi.w0y.ui.components.ConfirmDialog
import com.texfi.w0y.ui.components.CoverImage
import com.texfi.w0y.ui.components.DownloadButton
import com.texfi.w0y.ui.components.HairIconButton
import com.texfi.w0y.ui.components.HairProgressLine
import com.texfi.w0y.ui.components.RowAction
import com.texfi.w0y.ui.components.SongRow
import com.texfi.w0y.ui.components.bottomContentPadding
import com.texfi.w0y.ui.components.pressScale
import com.texfi.w0y.ui.icons.HairGlyph
import com.texfi.w0y.ui.icons.HairIcon
import com.texfi.w0y.ui.theme.Contrast
import com.texfi.w0y.ui.theme.HairScreenTitleStyle
import com.texfi.w0y.ui.theme.HairTitleStyle
import com.texfi.w0y.ui.theme.LocalW0yColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** «ЛАЙКИ» из общих строк → «Лайки»: заглавными подписи нужны только старым видам. */
internal fun sentence(text: String): String =
    (if (text.any { it.isLowerCase() }) text else text.lowercase()).replaceFirstChar { it.uppercase() }

/** Список внутри страницы: совпало название, исполнитель или альбом. */
internal fun filterSongs(songs: List<SongItem>, query: String): List<SongItem> {
    val words = query.trim().lowercase().split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return songs
    return songs.filter { s ->
        val text = "${s.title} ${s.artist} ${s.album.orEmpty()}".lowercase()
        words.all(text::contains)
    }
}

/** С какого числа треков на странице появляется поиск по ней. */
private const val FILTER_FROM = 15

/**
 * Общая страница «Моё»: Лайки, История, Скачанное, Мои файлы. Имя крупно слева, рядом стопка
 * последних обложек, под ними включить и перемешать, дальше сразу список. Всё прокручивается
 * вместе, под часами строки мягко гаснут.
 */
@Composable
internal fun CollectionPage(
    title: String,
    meta: String?,
    songs: List<SongItem>,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    /** Блок между кнопками и списком: папка, ход добавления. */
    below: (@Composable () -> Unit)? = null,
    /** Что сказать, когда показывать нечего. */
    empty: (@Composable () -> Unit)? = null,
    content: LazyListScope.(shown: List<SongItem>) -> Unit,
) {
    val colors = LocalW0yColors.current
    val list = rememberLazyListState()
    var query by remember { mutableStateOf("") }
    val shown = remember(songs, query) { filterSongs(songs, query) }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    LazyColumn(
        state = list,
        modifier = modifier.fillMaxSize().statusScrim(list, true).testTag("collection-page"),
        contentPadding = bottomContentPadding(start = IslandListGutter, top = statusTop + 8.dp, end = IslandListGutter),
    ) {
        item(key = "page-bar") {
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundAction(HairGlyph.CHEVRON_LEFT, stringResource(R.string.common_back), onBack)
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
            }
        }
        item(key = "page-title") {
            Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = HairScreenTitleStyle, color = colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (meta != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(meta, style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                    }
                }
                val covers = remember(songs) { recentCovers(songs) }
                if (covers.isNotEmpty()) {
                    Spacer(Modifier.width(14.dp))
                    CoverPile(covers, 76.dp)
                }
            }
        }
        if (songs.isNotEmpty()) {
            item(key = "page-play") {
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigAction(HairGlyph.PLAY, sentence(stringResource(R.string.album_play)), filled = true, onPlay, Modifier.weight(1f))
                    BigAction(HairGlyph.SHUFFLE, sentence(stringResource(R.string.queue_mode_shuffle)), filled = false, onShuffle, Modifier.weight(1f))
                }
            }
        }
        if (below != null) item(key = "page-below") { below() }
        if (songs.size > FILTER_FROM) {
            item(key = "page-filter") { FilterField(query, { query = it }, Modifier.padding(top = 2.dp, bottom = 8.dp)) }
        }
        if (songs.isEmpty() && empty != null) item(key = "page-empty") { empty() }
        if (songs.isNotEmpty() && shown.isEmpty()) {
            item(key = "page-nothing") { PageNote(stringResource(R.string.collection_nothing)) }
        }
        content(shown)
    }
}

/** Обложки для стопки: первые разные. */
internal fun recentCovers(songs: List<SongItem>, count: Int = 3): List<String> =
    songs.asSequence().mapNotNull { it.thumbnailUrl }.distinct().take(count).toList()

/**
 * Стопка обложек веером: первая сверху, остальные выглядывают из-под неё. Глубина тенью и
 * наклоном, без подложек и рамок.
 */
@Composable
internal fun CoverPile(covers: List<String>, side: Dp, modifier: Modifier = Modifier) {
    val step = side * 0.24f
    Box(modifier.width(side + step * (covers.size - 1)).height(side + 8.dp), contentAlignment = Alignment.CenterStart) {
        covers.forEachIndexed { i, url ->
            val scale = 1f - 0.1f * i
            Box(
                Modifier
                    .zIndex((covers.size - i).toFloat())
                    .offset(x = step * i + side * (1f - scale) / 2f)
                    .size(side)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationZ = 4f * i
                    }
                    .shadow(6.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp)),
            ) {
                CoverImage(url, Thumbnails.ROW * 2, Modifier.fillMaxSize(), corner = 0, outlined = false)
                // Нижние темнее: видно, какая сверху.
                if (i > 0) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f * i)))
            }
        }
    }
}

@Composable
internal fun RoundAction(glyph: HairGlyph, label: String, onClick: () -> Unit) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(44.dp)
            .pressScale(interaction, pressed = 0.9f)
            .clip(CircleShape)
            .background(colors.text.copy(alpha = 0.07f))
            .semantics {
                contentDescription = label
                role = Role.Button
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { HairIcon(glyph, colors.text, Modifier.size(18.dp)) }
}

/** Крупная кнопка страницы: главная залита цветом текста, вторая тихая. */
@Composable
private fun BigAction(glyph: HairGlyph, label: String, filled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val ink = if (filled) colors.background else colors.text
    Row(
        modifier
            .height(50.dp)
            .pressScale(interaction, pressed = 0.96f)
            .clip(RoundedCornerShape(25.dp))
            .background(if (filled) colors.text else colors.text.copy(alpha = 0.07f))
            .semantics { role = Role.Button }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HairIcon(glyph, ink, Modifier.size(16.dp))
        Spacer(Modifier.width(9.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Действие строкой: «Сохранить в музыку», «Выбрать». */
@Composable
private fun QuietAction(label: String, onClick: () -> Unit, enabled: Boolean = true, danger: Boolean = false) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .height(40.dp)
            .pressScale(interaction, pressed = 0.95f)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(RoundedCornerShape(20.dp))
            .background(colors.text.copy(alpha = 0.07f))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = if (danger) colors.secondary else colors.text, maxLines = 1)
    }
}

@Composable
private fun FilterField(query: String, onQuery: (String) -> Unit, modifier: Modifier) {
    val colors = LocalW0yColors.current
    Row(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.text.copy(alpha = 0.06f))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HairIcon(HairGlyph.SEARCH, colors.textMuted, Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(stringResource(R.string.collection_filter), style = MaterialTheme.typography.bodyLarge, color = colors.textMuted, maxLines = 1)
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.text),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth().testTag("collection-filter"),
            )
        }
        if (query.isNotEmpty()) HairIconButton(HairGlyph.CLOSE, stringResource(R.string.library_cancel), { onQuery("") }, size = 14.dp)
    }
}

/** Раздел внутри списка: крупное слово и число рядом. */
@Composable
private fun PageSection(label: String, count: Int, modifier: Modifier = Modifier) {
    val colors = LocalW0yColors.current
    Row(modifier.fillMaxWidth().padding(top = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
        Text(label, style = HairTitleStyle, color = colors.text, maxLines = 1)
        Spacer(Modifier.width(8.dp))
        Text(count.toString(), style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
    }
}

@Composable
private fun PageNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = LocalW0yColors.current.textMuted, modifier = Modifier.padding(vertical = 14.dp))
}

@Composable
private fun tracksMeta(songs: List<SongItem>, extra: String? = null): String {
    val minutes = remember(songs) { songs.sumOf { durationSeconds(it.durationText) } / 60 }
    val length =
        when {
            minutes <= 0 -> null
            minutes < 60 -> "$minutes ${stringResource(R.string.island_unit_minutes)}"
            else -> "${minutes / 60} ${stringResource(R.string.island_unit_hours)} ${minutes % 60} ${stringResource(R.string.island_unit_minutes)}"
        }
    return listOfNotNull(stringResource(R.string.collection_meta_tracks, songs.size), length, extra).joinToString(", ")
}

// ---- Лайки

@Composable
internal fun LikedPage(viewModel: LibraryViewModel) {
    val songs by viewModel.liked.collectAsStateWithLifecycle()
    CollectionPage(
        title = sentence(stringResource(R.string.library_likes)),
        meta = if (songs.isEmpty()) null else tracksMeta(songs),
        songs = songs,
        onBack = viewModel::back,
        onPlay = { viewModel.playCollection(songs, 0) },
        onShuffle = { viewModel.playCollection(songs.shuffled(), 0) },
        actions = { if (songs.isNotEmpty()) RoundAction(HairGlyph.DOWNLOAD, stringResource(R.string.collection_download_all)) { viewModel.downloadAll(songs) } },
        empty = { PageNote(stringResource(R.string.liked_empty)) },
    ) { shown ->
        itemsIndexed(shown, key = { _, s -> s.id }) { i, song ->
            SongRow(
                song = song,
                onClick = { viewModel.playCollection(shown, i) },
                modifier = Modifier.animateItem(),
                actions = { DownloadButton(song.id, onDownload = { viewModel.download(song) }) },
            )
        }
    }
}

// ---- История

@Composable
internal fun HistoryPage(viewModel: LibraryViewModel) {
    val songs by viewModel.recent.collectAsStateWithLifecycle()
    val times by viewModel.recentTimes.collectAsStateWithLifecycle()
    var askClear by remember { mutableStateOf(false) }
    if (askClear) {
        ConfirmDialog(
            title = stringResource(R.string.rm_clear_history_title),
            text = stringResource(R.string.rm_clear_history_text, songs.size),
            confirm = stringResource(R.string.rm_clear_button),
            dismiss = stringResource(R.string.library_cancel),
            onConfirm = { askClear = false; viewModel.clearHistory() },
            onDismiss = { askClear = false },
        )
    }
    HistoryPageContent(
        songs = songs,
        times = times,
        onBack = viewModel::back,
        onPlay = { list, i -> viewModel.play(list, i) },
        onClear = { askClear = true },
        onDownload = { viewModel.download(it) },
    )
}

@Composable
internal fun HistoryPageContent(
    songs: List<SongItem>,
    times: Map<String, Long>,
    onBack: () -> Unit,
    onPlay: (List<SongItem>, Int) -> Unit,
    onClear: () -> Unit,
    onDownload: (SongItem) -> Unit,
) {
    val colors = LocalW0yColors.current
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val dayFormat = remember(locale) { DateTimeFormatter.ofPattern("d MMMM", locale) }
    val timeFormat = remember(locale) { DateTimeFormatter.ofPattern("HH:mm", locale) }
    val labelToday = stringResource(R.string.day_today)
    val labelYesterday = stringResource(R.string.day_yesterday)
    val labelEarlier = stringResource(R.string.day_earlier)
    CollectionPage(
        title = sentence(stringResource(R.string.library_history)),
        meta = if (songs.isEmpty()) null else stringResource(R.string.collection_meta_tracks, songs.size),
        songs = songs,
        onBack = onBack,
        onPlay = { onPlay(songs, 0) },
        onShuffle = { onPlay(songs.shuffled(), 0) },
        actions = { if (songs.isNotEmpty()) RoundAction(HairGlyph.TRASH, stringResource(R.string.rm_clear_button), onClear) },
        empty = { PageNote(stringResource(R.string.history_empty)) },
    ) { shown ->
        // Дни собираются до списка: один день один раз, каким бы ни был порядок записей.
        val days = HistoryDays.group(shown, times, zone)
        val flat = days.flatMap { it.songs }
        var start = 0
        days.forEach { group ->
            val label =
                when (group.day) {
                    null -> labelEarlier
                    today -> labelToday
                    today.minusDays(1) -> labelYesterday
                    else -> group.day.format(dayFormat)
                }
            item(key = "day-${group.day?.toEpochDay() ?: "x"}") { PageSection(label, group.songs.size, Modifier.animateItem()) }
            val from = start
            itemsIndexed(group.songs, key = { _, song -> song.id }) { i, song ->
                SongRow(
                    song = song,
                    onClick = { onPlay(flat, from + i) },
                    modifier = Modifier.animateItem(),
                    // Здесь важнее, когда трек играл, чем сколько он длится.
                    badge = times[song.id]?.let { at ->
                        { Text(Instant.ofEpochMilli(at).atZone(zone).format(timeFormat), style = MaterialTheme.typography.bodySmall, color = colors.textMuted) }
                    },
                    actions = {
                        DownloadButton(song.id, onDownload = { onDownload(song) })
                    },
                )
            }
            start += group.songs.size
        }
    }
}

// ---- Скачанное

@Composable
internal fun DownloadsPage(viewModel: LibraryViewModel) {
    val songs by viewModel.downloaded.collectAsStateWithLifecycle()
    val queued by viewModel.downloading.collectAsStateWithLifecycle()
    val failed by viewModel.failedDownloads.collectAsStateWithLifecycle()
    val reasons by viewModel.downloadFailures.collectAsStateWithLifecycle()
    val progress by viewModel.downloads.progress.collectAsStateWithLifecycle()
    val exporting by viewModel.exporting.collectAsStateWithLifecycle()
    val exportStatus by viewModel.exportStatus.collectAsStateWithLifecycle()
    val exportProgress by viewModel.exportProgress.collectAsStateWithLifecycle()
    val folder by viewModel.exportFolder.collectAsStateWithLifecycle()
    val folderLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? -> uri?.let(viewModel::answerExportFolder) }
    val usedMb = remember(songs.size) { (viewModel.downloads.usedBytes() / 1024 / 1024).toInt() }
    DownloadsPageContent(
        songs = songs,
        queued = queued,
        failed = failed,
        reasons = reasons,
        progress = progress,
        usedMb = usedMb,
        exportLabel =
            if (exporting) stringResource(R.string.downloads_exporting, exportProgress.first, exportProgress.second).let(::sentence)
            else sentence(stringResource(R.string.downloads_export)),
        exporting = exporting,
        exportStatus = exportStatus,
        folderName = folder?.let { folderName(it.tree) } ?: stringResource(R.string.dl_folder_default),
        onFolder = { folderLauncher.launch(null) },
        onBack = viewModel::back,
        onPlay = viewModel::playCollection,
        onExport = viewModel::exportDownloads,
        onRedownload = { viewModel.redownload(it) },
        onDelete = { viewModel.deleteDownloads(it) },
        onDismissFailure = { viewModel.dismissFailure(it) },
    )
}

@Composable
internal fun DownloadsPageContent(
    songs: List<SongItem>,
    queued: List<SongItem>,
    failed: List<SongItem>,
    reasons: Map<String, String>,
    progress: Map<String, DownloadProgress>,
    usedMb: Int,
    exportLabel: String,
    exporting: Boolean,
    exportStatus: String?,
    folderName: String,
    onFolder: () -> Unit,
    onBack: () -> Unit,
    onPlay: (List<SongItem>, Int) -> Unit,
    onExport: (List<SongItem>) -> Unit,
    onRedownload: (Collection<String>) -> Unit,
    onDelete: (Collection<String>) -> Unit,
    onDismissFailure: (String) -> Unit,
) {
    val colors = LocalW0yColors.current
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var askDelete by remember { mutableStateOf(false) }
    fun toggle(id: String) {
        selected = if (id in selected) selected - id else selected + id
    }
    fun stop() {
        selecting = false
        selected = emptySet()
    }
    BackHandler(selecting) { stop() }
    if (askDelete) {
        ConfirmDialog(
            title = stringResource(R.string.rm_delete_downloads_title),
            text = stringResource(R.string.rm_delete_downloads_text, selected.size),
            confirm = stringResource(R.string.rm_delete_button),
            dismiss = stringResource(R.string.library_cancel),
            onConfirm = { askDelete = false; onDelete(selected); stop() },
            onDismiss = { askDelete = false },
        )
    }
    // Качается то, что ещё не сохранено и не сорвалось; первым то, что идёт прямо сейчас.
    val failedIds = remember(failed) { failed.mapTo(HashSet()) { it.id } }
    val savedIds = remember(songs) { songs.mapTo(HashSet()) { it.id } }
    val active =
        queued.filter { it.id !in failedIds && it.id !in savedIds }
            .distinctBy { it.id }
            .sortedBy { if (progress[it.id]?.state == DownloadState.RUNNING) 0 else 1 }
    CollectionPage(
        title = sentence(stringResource(R.string.library_downloaded)),
        meta = if (songs.isEmpty()) null else tracksMeta(songs, "$usedMb ${stringResource(R.string.stat_mb)}"),
        songs = songs,
        onBack = { if (selecting) stop() else onBack() },
        onPlay = { onPlay(songs, 0) },
        onShuffle = { onPlay(songs.shuffled(), 0) },
        actions = {
            if (songs.isNotEmpty()) {
                if (selecting) RoundAction(HairGlyph.CLOSE, stringResource(R.string.library_cancel)) { stop() }
                else RoundAction(HairGlyph.CHECK, stringResource(R.string.downloads_select)) { selecting = true }
            }
        },
        below =
            if (songs.isEmpty()) null
            else {
                {
                    Column(Modifier.padding(bottom = 6.dp)) {
                        if (selecting) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.downloads_selected, selected.size), style = MaterialTheme.typography.bodyLarge, color = colors.text, modifier = Modifier.weight(1f))
                                val all = selected.size == songs.size
                                QuietAction(stringResource(if (all) R.string.downloads_select_none else R.string.downloads_select_all), { selected = if (all) emptySet() else savedIds })
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QuietAction(sentence(stringResource(R.string.downloads_redownload)), { onRedownload(selected); stop() }, enabled = selected.isNotEmpty())
                                QuietAction(sentence(stringResource(R.string.rm_delete_button)), { askDelete = true }, enabled = selected.isNotEmpty(), danger = true)
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        // Куда ложатся копии для других приложений: кнопка и папка одной строкой.
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val target = if (selecting) songs.filter { it.id in selected } else songs
                            QuietAction(exportLabel, { onExport(target) }, enabled = !exporting && target.isNotEmpty())
                            Spacer(Modifier.width(12.dp))
                            Row(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onFolder).padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HairIcon(HairGlyph.FOLDER, colors.textMuted, Modifier.size(15.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(folderName, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        exportStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, modifier = Modifier.padding(top = 6.dp)) }
                    }
                }
            },
        empty = if (active.isEmpty() && failed.isEmpty()) ({ PageNote(stringResource(R.string.downloads_empty_text)) }) else null,
    ) { shown ->
        if (active.isNotEmpty()) {
            item(key = "active-title") { PageSection(stringResource(R.string.downloads_active), active.size, Modifier.animateItem()) }
            itemsIndexed(active, key = { _, s -> "a-" + s.id }) { _, song ->
                ActiveDownload(song, progress[song.id], onCancel = { onDelete(listOf(song.id)) }, Modifier.animateItem())
            }
        }
        if (failed.isNotEmpty()) {
            item(key = "failed-title") { PageSection(stringResource(R.string.downloads_failed), failed.size, Modifier.animateItem()) }
            itemsIndexed(failed.distinctBy { it.id }, key = { _, s -> "f-" + s.id }) { _, song ->
                val reason = reasons[song.id]?.let { name -> DownloadFailure.entries.firstOrNull { it.name == name } } ?: DownloadFailure.UNKNOWN
                SongRow(
                    song = song,
                    onClick = { onRedownload(listOf(song.id)) },
                    modifier = Modifier.animateItem(),
                    tag = stringResource(reason.label),
                    tagWarn = true,
                    actions = {
                        HairIconButton(HairGlyph.SYNC, sentence(stringResource(R.string.common_retry)), { onRedownload(listOf(song.id)) }, size = 18.dp)
                        HairIconButton(HairGlyph.CLOSE, stringResource(R.string.library_cancel), { onDismissFailure(song.id) }, size = 16.dp)
                    },
                )
            }
        }
        if (shown.isNotEmpty() && (active.isNotEmpty() || failed.isNotEmpty())) {
            item(key = "saved-title") { PageSection(stringResource(R.string.downloads_saved), shown.size, Modifier.animateItem()) }
        }
        itemsIndexed(shown, key = { _, s -> s.id }) { i, song ->
            val remove =
                RowAction(
                    label = stringResource(R.string.rm_remove_download),
                    danger = true,
                    confirmTitle = stringResource(R.string.rm_remove_download),
                    confirmText = stringResource(R.string.rm_remove_download_text, song.title),
                    confirmButton = stringResource(R.string.rm_delete_button),
                    run = { onDelete(listOf(song.id)) },
                )
            val several = RowAction(label = stringResource(R.string.rm_select_several)) { selecting = true; toggle(song.id) }
            SongRow(
                song = song,
                onClick = { if (selecting) toggle(song.id) else onPlay(shown, i) },
                modifier = Modifier.animateItem(),
                rowActions = if (selecting) emptyList() else listOf(remove, several),
                onLongClick = { selecting = true; toggle(song.id) },
                actions = { if (selecting) SelectMark(song.id in selected) },
            )
        }
    }
}

/** Трек, который качается: полоса, проценты и сколько осталось; крестик отменяет. */
@Composable
private fun ActiveDownload(song: SongItem, state: DownloadProgress?, onCancel: () -> Unit, modifier: Modifier) {
    val colors = LocalW0yColors.current
    val running = state?.state == DownloadState.RUNNING
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        CoverImage(song.thumbnailUrl, Thumbnails.ROW, Modifier.size(48.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(7.dp))
            HairProgressLine(if (running) (state?.percent ?: 0f) / 100f else 0f)
            Spacer(Modifier.height(5.dp))
            val speed = state?.bytesPerSecond ?: 0L
            val left = state?.remainingMs?.let(::formatEta)
            Text(
                when {
                    running && speed > 0 && left != null -> stringResource(R.string.downloads_speed, state?.percent?.toInt() ?: 0, Formatter.formatShortFileSize(LocalContext.current, speed), left)
                    running -> "${state?.percent?.toInt() ?: 0}%"
                    state?.state == DownloadState.PAUSED -> stringResource(R.string.downloads_paused)
                    else -> stringResource(R.string.downloads_waiting)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (running) Contrast.ensure(colors.accent, colors.background) else colors.textMuted,
                maxLines = 1,
            )
        }
        HairIconButton(HairGlyph.CLOSE, stringResource(R.string.library_cancel), onCancel, size = 16.dp)
    }
}

// ---- Мои файлы

@Composable
internal fun FilesPage(
    songs: List<SongItem>,
    viewModel: LibraryViewModel,
    onAdd: () -> Unit,
    onEdit: (SongItem) -> Unit,
    importing: Boolean,
    banner: @Composable () -> Unit,
) {
    CollectionPage(
        title = stringResource(R.string.lm_card),
        meta = if (songs.isEmpty()) null else tracksMeta(songs),
        songs = songs,
        onBack = viewModel::back,
        onPlay = { viewModel.playCollection(songs, 0) },
        onShuffle = { viewModel.playCollection(songs.shuffled(), 0) },
        actions = { RoundAction(HairGlyph.PLUS, stringResource(R.string.lm_add), onAdd) },
        below = banner,
        empty = if (importing) null else ({ HairDropCard(onClick = onAdd) }),
    ) { shown ->
        itemsIndexed(shown, key = { _, s -> s.id }) { _, song ->
            SongRow(
                song = song,
                onClick = { viewModel.play(listOf(song), 0) },
                modifier = Modifier.animateItem(),
                onLongClick = { onEdit(song) },
                actions = { HairIconButton(HairGlyph.SLIDERS, stringResource(R.string.lm_edit), { onEdit(song) }) },
            )
        }
    }
}
