package com.texfi.w0y.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.composed
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.stringResource
import com.texfi.w0y.R
import com.texfi.w0y.ui.components.PixelButton
import com.texfi.w0y.data.ListeningStats
import com.texfi.w0y.data.Thumbnails
import com.texfi.w0y.ui.components.CoverImage
import com.texfi.w0y.ui.components.hairSpec
import com.texfi.w0y.ui.components.hairStagger
import com.texfi.w0y.ui.components.pressScale
import com.texfi.w0y.ui.icons.HairGlyph
import com.texfi.w0y.ui.icons.HairIcon
import com.texfi.w0y.ui.theme.Contrast
import com.texfi.w0y.ui.theme.HairLabelStyle
import com.texfi.w0y.ui.theme.HairScreenTitleStyle
import com.texfi.w0y.ui.theme.HairTokens
import com.texfi.w0y.ui.theme.LocalW0yColors
import com.texfi.w0y.ui.theme.asLabel
import com.texfi.w0y.ui.theme.hairLook
import com.texfi.w0y.ui.theme.matte

/** Шапка «Моё» в Hairline New: заголовок и аватар аккаунта в матовом кружке справа. */
@Composable
internal fun IslandLibraryHeader(title: String, avatar: String?, avatarLabel: String, onAvatar: () -> Unit) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = HairScreenTitleStyle, color = colors.text, maxLines = 1, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .size(44.dp)
                .pressScale(interaction, pressed = 0.92f)
                .matte(CircleShape)
                .semantics { contentDescription = avatarLabel }
                .clickable(interactionSource = interaction, indication = null, onClick = onAvatar),
            contentAlignment = Alignment.Center,
        ) {
            if (avatar != null) {
                CoverImage(url = avatar, px = Thumbnails.ROW, circle = true, modifier = Modifier.size(40.dp))
            } else {
                HairIcon(HairGlyph.ARTIST, colors.text, Modifier.size(19.dp))
            }
        }
    }
}

internal class IslandTile(val glyph: HairGlyph, val label: String, val count: Int, val covers: List<String>, val onClick: () -> Unit)

/**
 * Библиотека одной матовой панелью: плитки 2×2 через тонкие линии, как таблица, снизу во
 * всю ширину «Итоги» — время за неделю и столбики по дням, сегодняшний акцентом.
 */
@Composable
internal fun IslandLibraryGrid(tiles: List<IslandTile>, statsLabel: String, weekLabel: String?, week: ListeningStats?, onStats: () -> Unit) {
    val colors = LocalW0yColors.current
    val divider = colors.text.copy(alpha = 0.07f)
    Column(Modifier.fillMaxWidth().matte(RoundedCornerShape(18.dp), alpha = 0.6f)) {
        tiles.chunked(2).forEachIndexed { r, row ->
            if (r > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(divider))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                row.forEachIndexed { c, tile ->
                    if (c > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(divider))
                    IslandTileCell(tile, r * 2 + c, Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(divider))
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val press by animateFloatAsState(if (pressed) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "statsPress")
        Row(
            Modifier
                .fillMaxWidth()
                .background(colors.text.copy(alpha = 0.05f * press))
                .clickable(interactionSource = interaction, indication = null, onClick = onStats)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .hairStagger(tiles.size),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HairIcon(HairGlyph.STATS, colors.text, Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(statsLabel, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, modifier = Modifier.weight(1f))
            if (weekLabel != null) {
                Text(weekLabel.asLabel(), style = HairLabelStyle, color = colors.textMuted, maxLines = 1)
                Spacer(Modifier.width(12.dp))
            }
            WeekBars(week?.bars?.map { it.minutes } ?: emptyList())
        }
    }
}

@Composable
private fun IslandTileCell(tile: IslandTile, index: Int, modifier: Modifier) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "tilePress")
    Column(
        modifier
            .background(colors.text.copy(alpha = 0.05f * press))
            .clickable(interactionSource = interaction, indication = null, onClick = tile.onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .hairStagger(index),
    ) {
        // Последние обложки стопкой: видно, что внутри. Под пальцем стопка приподнимается.
        Box(Modifier.height(56.dp).graphicsLayer { translationY = -3.dp.toPx() * press }, contentAlignment = Alignment.CenterStart) {
            if (tile.covers.isNotEmpty()) CoverPile(tile.covers, 48.dp) else HairIcon(tile.glyph, colors.text, Modifier.size(24.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(tile.label, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text("%,d".format(tile.count).replace(',', ' '), style = MaterialTheme.typography.bodyMedium, color = colors.textMuted, maxLines = 1)
    }
}

/** Столбики недели: высота — минуты за день, последний (сегодня) — акцентом; вырастают при показе. */
@Composable
private fun WeekBars(minutes: List<Int>) {
    val colors = LocalW0yColors.current
    val tone = Contrast.ensure(colors.accent, colors.surface)
    val days = (List((7 - minutes.size).coerceAtLeast(0)) { 0 } + minutes).takeLast(7)
    val top = days.maxOrNull()?.takeIf { it > 0 } ?: 1
    val moves = hairLook.motion.moves
    val grow = remember { Animatable(if (moves) 0f else 1f) }
    LaunchedEffect(top) { grow.animateTo(1f, tween(HairTokens.LONG_MS * 2, easing = HairTokens.EaseOut)) }
    val dim = colors.text.copy(alpha = 0.7f)
    val empty = colors.text.copy(alpha = 0.16f)
    Canvas(Modifier.width(56.dp).height(22.dp)) {
        val gap = 3.dp.toPx()
        val w = (size.width - gap * 6) / 7
        days.forEachIndexed { i, m ->
            val k = (m.toFloat() / top).coerceIn(0f, 1f)
            val h = (size.height * (0.12f + 0.88f * k) * grow.value).coerceAtLeast(2.dp.toPx())
            val color = when {
                i == days.lastIndex -> tone
                m == 0 -> empty
                else -> dim
            }
            drawRoundRect(color, Offset(i * (w + gap), size.height - h), Size(w, h), CornerRadius(1.dp.toPx()))
        }
    }
}

/**
 * Плейлист строкой: обложка, название, моно-подпись (свой, в YouTube, только чтение) и
 * шеврон, под строкой тонкая линия. Долгое нажатие — переложить в папку.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun IslandPlaylistRow(
    cover: String?,
    name: String,
    subtitle: String,
    tint: Color?,
    index: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Удержание с переносом; без него долгое нажатие — просто [onLongClick]. */
    hold: Modifier? = null,
) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    Column(modifier.fillMaxWidth().hairStagger(index)) {
        Row(
            Modifier
                .fillMaxWidth()
                .pressScale(interaction, pressed = 0.975f)
                .then(
                    if (hold != null) {
                        Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick).then(hold)
                    } else {
                        Modifier.combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = onLongClick)
                    },
                ).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shape = RoundedCornerShape(8.dp)
            CoverImage(
                url = cover,
                px = Thumbnails.ROW,
                modifier = Modifier.size(52.dp).then(if (tint != null) Modifier.border(1.5.dp, tint, shape) else Modifier),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            HairIcon(HairGlyph.CHEVRON_RIGHT, colors.textMuted, Modifier.size(16.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.text.copy(alpha = 0.07f)))
    }
}

/** Матовый кружок с плюсом — действие в заголовке раздела. */
@Composable
internal fun IslandPlusCircle(label: String, onClick: () -> Unit) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(36.dp)
            .pressScale(interaction, pressed = 0.9f)
            .matte(CircleShape)
            .semantics { contentDescription = label }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        HairIcon(HairGlyph.PLUS, colors.text, Modifier.size(16.dp))
    }
}

/**
 * «Создать» в «Моё»: панель с выбором — плейлист или папка, имя и куда положить плейлист:
 * в аккаунт YouTube Music или только в w0y. Папки есть только в w0y.
 */
@Composable
internal fun IslandCreateSheet(
    visible: Boolean,
    signedIn: Boolean,
    toAccountByDefault: Boolean,
    onDismiss: () -> Unit,
    onPlaylist: (String, Boolean) -> Unit,
    onFolder: (String) -> Unit,
    /** 0 — плейлист, 1 — папка: «+» у папок открывает панель сразу на папке. */
    initialKind: Int = 0,
) {
    val colors = LocalW0yColors.current
    var kind by remember { androidx.compose.runtime.mutableIntStateOf(initialKind) }
    androidx.compose.runtime.LaunchedEffect(visible, initialKind) { if (visible) kind = initialKind }
    var name by remember { androidx.compose.runtime.mutableStateOf("") }
    var toAccount by remember(toAccountByDefault) { androidx.compose.runtime.mutableStateOf(toAccountByDefault) }
    androidx.compose.runtime.LaunchedEffect(visible) { if (visible) name = "" }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    HairSheetFrame(visible = visible, onDismiss = onDismiss, heightFraction = null) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(260)
            runCatching { focus.requestFocus() }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(stringResource(R.string.create_title), style = MaterialTheme.typography.titleLarge, color = colors.text)
            Spacer(Modifier.height(14.dp))
            com.texfi.w0y.ui.components.IslandSegmented(
                listOf(stringResource(R.string.create_kind_playlist), stringResource(R.string.create_kind_folder)),
                kind,
                { kind = it },
            )
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.text.copy(alpha = 0.06f))
                    .border(1.dp, colors.text.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                androidx.compose.foundation.text.BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.text),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                if (name.isEmpty()) {
                    Text(
                        stringResource(if (kind == 0) R.string.library_playlist_name else R.string.folder_name),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textMuted,
                    )
                }
            }
            androidx.compose.animation.AnimatedContent(targetState = kind == 0 && signedIn, label = "createWhere") { where ->
                Column(Modifier.padding(top = 14.dp)) {
                    if (where) {
                        WhereOption(stringResource(R.string.create_where_account), stringResource(R.string.create_where_account_desc), toAccount) { toAccount = true }
                        WhereOption(stringResource(R.string.create_where_local), stringResource(R.string.create_where_local_desc), !toAccount) { toAccount = false }
                    } else if (kind == 1) {
                        Text(stringResource(R.string.create_folder_note), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            PixelButton(
                stringResource(R.string.create_button),
                onClick = {
                    val clean = name.trim()
                    if (clean.isNotEmpty()) {
                        if (kind == 0) onPlaylist(clean, toAccount && signedIn) else onFolder(clean)
                        onDismiss()
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WhereOption(title: String, text: String, chosen: Boolean, onClick: () -> Unit) {
    val colors = LocalW0yColors.current
    val tone = com.texfi.w0y.ui.theme.Contrast.ensure(colors.accent, colors.surface)
    val ring by androidx.compose.animation.animateColorAsState(if (chosen) tone else colors.text.copy(alpha = 0.25f), com.texfi.w0y.ui.components.hairSpec(), label = "whereRing")
    val dot by androidx.compose.animation.core.animateFloatAsState(if (chosen) 1f else 0f, com.texfi.w0y.ui.components.hairSpec(), label = "whereDot")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(20.dp)
                .border(1.5.dp, ring, CircleShape)
                .padding(5.dp)
                .graphicsLayer { scaleX = dot; scaleY = dot }
                .background(tone, CircleShape),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.text)
            Text(text, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
    }
}

/**
 * Аккаунт в «Моё»: кто вошёл, сверка сейчас и настройки аккаунта — зеркало плейлистов,
 * куда по умолчанию идут новые плейлисты, видны ли сохранённые альбомы; внизу — выход.
 */
@Composable
internal fun IslandAccountSheet(
    visible: Boolean,
    name: String?,
    avatar: String?,
    syncing: Boolean,
    syncError: String?,
    mirror: Boolean,
    newToAccount: Boolean,
    showAlbums: Boolean,
    onSync: () -> Unit,
    onMirror: (Boolean) -> Unit,
    onNewToAccount: (Boolean) -> Unit,
    onShowAlbums: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalW0yColors.current
    HairSheetFrame(visible = visible, onDismiss = onDismiss, heightFraction = null) {
        // Как карточка аккаунта у Apple: аватар и имя по центру, ниже настройки одной сгруппированной
        // карточкой, выход отдельной строкой. Ничего не сжимается в одну линию с кнопкой.
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CoverImage(url = avatar, px = com.texfi.w0y.data.Thumbnails.ROW, modifier = Modifier.size(76.dp), circle = true)
            Spacer(Modifier.height(12.dp))
            Text(
                name ?: stringResource(R.string.library_signed_in),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("YouTube Music", style = MaterialTheme.typography.bodySmall, color = colors.textMuted, modifier = Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(20.dp))
            AccountGroup {
                val accent = Contrast.ensure(colors.accent, colors.surface)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !syncing, onClick = onSync)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.library_sync), style = MaterialTheme.typography.bodyLarge, color = accent, modifier = Modifier.weight(1f))
                    if (syncing) com.texfi.w0y.ui.components.HairLoader(Modifier.size(18.dp))
                }
                syncError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.secondary, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            AccountGroup {
                AccountToggle(stringResource(R.string.settings_sync_playlists_title), stringResource(R.string.settings_sync_playlists_desc), mirror, onMirror)
                AccountDivider()
                AccountToggle(stringResource(R.string.account_new_to_account), stringResource(R.string.account_new_to_account_desc), newToAccount, onNewToAccount)
                AccountDivider()
                AccountToggle(stringResource(R.string.account_show_albums), stringResource(R.string.account_show_albums_desc), showAlbums, onShowAlbums)
            }
            Spacer(Modifier.height(14.dp))
            AccountGroup {
                Text(
                    stringResource(R.string.library_sign_out),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFFF6B6B),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onSignOut)
                            .padding(vertical = 14.dp),
                )
            }
        }
    }
}

/** Сгруппированная карточка настроек: плоская подложка, скруглённая, без рамки. */
@Composable
private fun AccountGroup(content: @Composable () -> Unit) {
    val colors = LocalW0yColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.text.copy(alpha = 0.06f)),
    ) { content() }
}

@Composable
private fun AccountDivider() {
    Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(LocalW0yColors.current.text.copy(alpha = 0.07f)))
}

@Composable
private fun AccountToggle(title: String, text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalW0yColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.text)
            Text(text, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(12.dp))
        com.texfi.w0y.ui.components.PixelSwitch(checked = checked, onCheckedChange = onChange)
    }
}

/**
 * Только что созданное появляется заметно: выезжает сверху, подрастает и проявляется на
 * пружине. Остальное стоит на месте с первого кадра.
 */
internal fun Modifier.freshAppear(fresh: Boolean): Modifier =
    composed {
        val k = remember { Animatable(if (fresh) 0f else 1f) }
        LaunchedEffect(Unit) {
            if (k.value < 1f) k.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 520f))
        }
        graphicsLayer {
            val v = k.value
            alpha = v.coerceIn(0f, 1f)
            val s = 0.86f + 0.14f * v
            scaleX = s
            scaleY = s
            translationY = (1f - v) * -18.dp.toPx()
        }
    }

/** Папки одной карточкой с тонкими разделителями внутри, как список в настройках iOS. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun IslandFolderGroup(
    folders: List<com.texfi.w0y.data.db.FolderEntity>,
    count: (Long) -> Int,
    fresh: (Long) -> Boolean,
    onSeen: (Long) -> Unit,
    onOpen: (com.texfi.w0y.data.db.FolderEntity) -> Unit,
    onMenu: (com.texfi.w0y.data.db.FolderEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalW0yColors.current
    val accent = Contrast.ensure(colors.accent, colors.background)
    val fallback = stringResource(R.string.folder_new)
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.text.copy(alpha = 0.06f))
            .animateContentSize(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 600f)),
    ) {
        folders.forEachIndexed { i, folder ->
            androidx.compose.runtime.key(folder.id) {
                val isFresh = remember { fresh(folder.id) }
                androidx.compose.runtime.SideEffect { onSeen(folder.id) }
                if (i > 0) Box(Modifier.padding(start = 54.dp).fillMaxWidth().height(1.dp).background(colors.text.copy(alpha = 0.07f)))
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val press by animateFloatAsState(if (pressed) 1f else 0f, hairSpec(HairTokens.SHORT_MS), label = "folderPress")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .freshAppear(isFresh)
                        .background(colors.text.copy(alpha = 0.06f * press))
                        .combinedClickable(interactionSource = interaction, indication = null, onClick = { onOpen(folder) }, onLongClick = { onMenu(folder) })
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HairIcon(HairGlyph.FOLDER, accent, Modifier.size(22.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(
                        folder.name.ifBlank { fallback },
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(count(folder.id).toString(), style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                    Spacer(Modifier.width(8.dp))
                    HairIcon(HairGlyph.CHEVRON_RIGHT, colors.textMuted, Modifier.size(15.dp))
                }
            }
        }
    }
}

/** Строка сгруппированной карточки в панели: текст, справа галочка или ничего. */
@Composable
private fun SheetGroupRow(text: String, onClick: () -> Unit, checked: Boolean = false, color: Color? = null, glyph: HairGlyph? = null) {
    val colors = LocalW0yColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            HairIcon(glyph, color ?: colors.text, Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, color = color ?: colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (checked) HairIcon(HairGlyph.CHECK, Contrast.ensure(colors.accent, colors.surface), Modifier.size(18.dp))
    }
}

@Composable
private fun SheetGroup(content: @Composable () -> Unit) {
    val colors = LocalW0yColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.text.copy(alpha = 0.06f))
            .animateContentSize(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 600f)),
    ) { content() }
}

@Composable
private fun SheetDivider(start: androidx.compose.ui.unit.Dp = 16.dp) {
    Box(Modifier.padding(start = start).fillMaxWidth().height(1.dp).background(LocalW0yColors.current.text.copy(alpha = 0.07f)))
}

/** Поле имени в панели: плоское, со скруглением, плейсхолдер серым. */
@Composable
private fun SheetNameField(value: String, onChange: (String) -> Unit, hint: String, onDone: () -> Unit) {
    val colors = LocalW0yColors.current
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(200)
        runCatching { focus.requestFocus() }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.text.copy(alpha = 0.06f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.text),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = colors.textMuted)
    }
}

/** Заголовок панели: крупно по центру, под ним мелко имя, к чему относится меню. */
@Composable
private fun SheetTitle(title: String, subtitle: String?) {
    val colors = LocalW0yColors.current
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
    }
}

/** «Переместить в папку»: без папки, папки с галочкой у текущей, новая папка с полем прямо в панели. */
@Composable
internal fun IslandMoveSheet(
    visible: Boolean,
    playlist: com.texfi.w0y.data.db.PlaylistEntity,
    folders: List<com.texfi.w0y.data.db.FolderEntity>,
    onMove: (Long?) -> Unit,
    onNewFolder: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalW0yColors.current
    val accent = Contrast.ensure(colors.accent, colors.surface)
    var creating by remember(visible) { androidx.compose.runtime.mutableStateOf(false) }
    var name by remember(visible) { androidx.compose.runtime.mutableStateOf("") }
    val fallback = stringResource(R.string.folder_new)
    HairSheetFrame(visible = visible, onDismiss = onDismiss, heightFraction = null) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
        ) {
            SheetTitle(stringResource(R.string.folder_move), playlist.name)
            SheetGroup {
                SheetGroupRow(stringResource(R.string.folder_none), { onMove(null) }, checked = playlist.folderId == null)
                folders.forEach { f ->
                    SheetDivider(50.dp)
                    SheetGroupRow(f.name.ifBlank { fallback }, { onMove(f.id) }, checked = playlist.folderId == f.id, glyph = HairGlyph.FOLDER)
                }
            }
            Spacer(Modifier.height(14.dp))
            androidx.compose.animation.AnimatedContent(
                targetState = creating,
                transitionSpec = {
                    (androidx.compose.animation.fadeIn(tween(HairTokens.MID_MS)) + androidx.compose.animation.scaleIn(tween(HairTokens.MID_MS), initialScale = 0.96f))
                        .togetherWith(androidx.compose.animation.fadeOut(tween(HairTokens.SHORT_MS)))
                },
                label = "moveNew",
            ) { open ->
                if (open) {
                    Column {
                        SheetNameField(name, { name = it }, stringResource(R.string.folder_name)) { if (name.isNotBlank()) onNewFolder(name.trim()) }
                        Spacer(Modifier.height(12.dp))
                        PixelButton(stringResource(R.string.folder_create), onClick = { onNewFolder(name.trim()) }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    SheetGroup { SheetGroupRow(stringResource(R.string.folder_new), { creating = true }, color = accent, glyph = HairGlyph.PLUS) }
                }
            }
        }
    }
}

/** Меню папки: переименовать полем прямо в панели, удалить — со вторым нажатием. */
@Composable
internal fun IslandFolderSheet(
    visible: Boolean,
    folder: com.texfi.w0y.data.db.FolderEntity,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalW0yColors.current
    var renaming by remember(visible) { androidx.compose.runtime.mutableStateOf(false) }
    var name by remember(visible, folder.id) { androidx.compose.runtime.mutableStateOf(folder.name) }
    var armed by remember(visible) { androidx.compose.runtime.mutableStateOf(false) }
    val danger = Color(0xFFFF6B6B)
    HairSheetFrame(visible = visible, onDismiss = onDismiss, heightFraction = null) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
        ) {
            SheetTitle(folder.name.ifBlank { stringResource(R.string.folder_new) }, null)
            androidx.compose.animation.AnimatedContent(
                targetState = renaming,
                transitionSpec = {
                    (androidx.compose.animation.fadeIn(tween(HairTokens.MID_MS)) + androidx.compose.animation.scaleIn(tween(HairTokens.MID_MS), initialScale = 0.96f))
                        .togetherWith(androidx.compose.animation.fadeOut(tween(HairTokens.SHORT_MS)))
                },
                label = "folderMenu",
            ) { editing ->
                if (editing) {
                    Column {
                        SheetNameField(name, { name = it }, stringResource(R.string.folder_name)) { if (name.isNotBlank()) onRename(name.trim()) }
                        Spacer(Modifier.height(12.dp))
                        PixelButton(stringResource(R.string.folder_rename), onClick = { onRename(name.trim()) }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    SheetGroup {
                        SheetGroupRow(stringResource(R.string.folder_rename), { renaming = true }, glyph = HairGlyph.NOTE)
                        SheetDivider(50.dp)
                        SheetGroupRow(
                            if (armed) stringResource(R.string.pl_delete_sure) else stringResource(R.string.folder_delete),
                            { if (armed) onDelete() else armed = true },
                            color = danger,
                            glyph = HairGlyph.TRASH,
                        )
                    }
                }
            }
        }
    }
}
