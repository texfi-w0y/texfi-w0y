package com.texfi.w0y.ui.screens

import androidx.compose.ui.unit.sp
import com.texfi.w0y.ui.theme.styledClip
import com.texfi.w0y.ui.theme.styledBorder
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.texfi.w0y.BuildConfig
import com.texfi.w0y.R
import com.texfi.w0y.appVersionLabel
import com.texfi.w0y.ui.components.PixelCard
import com.texfi.w0y.ui.components.PixelSprite
import com.texfi.w0y.ui.components.SpriteButton
import com.texfi.w0y.ui.components.Sprites
import com.texfi.w0y.ui.components.pressScale
import com.texfi.w0y.ui.theme.LocalW0yColors
import com.texfi.w0y.ui.theme.screenBackground
import com.texfi.w0y.ui.theme.PixelBigNumber
import com.texfi.w0y.ui.theme.PixelSectionLabel
import com.texfi.w0y.ui.theme.PixelTitle

/**
 * «О приложении» — тот же экран, что в m0ney, и намеренно тот же.
 *
 * Смысл не в версии и не в лицензии: это единственное место, где человек,
 * поставивший w0y из каталога, узнаёт, что у автора есть ещё три
 * приложения. Сайт он не увидит никогда — цепочку замыкает вот этот
 * список, и поэтому он здесь не рекламный блок, а часть продукта.
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    experiments: Boolean,
    onUnlockExperiments: () -> Unit,
) {
    val colors = LocalW0yColors.current
    val context = LocalContext.current
    val open: (String) -> Unit = { url ->
        // Открывать нечем — не падаем: на голой системе без браузера
        // это нормальная ситуация, а не ошибка приложения.
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure { if (it !is ActivityNotFoundException) throw it }
    }

    if (com.texfi.w0y.ui.theme.isIsland) {
        AlmostAbout(onBack, experiments, onUnlockExperiments, open)
        return
    }
    Column(
        Modifier
            .fillMaxSize()
            .screenBackground()
            .statusBarsPadding(),
    ) {
        // Та же шапка, что у всех экранов настроек: назад слева, крупный заголовок, линия.
        com.texfi.w0y.ui.components.ScreenTitle(title = stringResource(R.string.about_title), onBack = onBack)

        LazyColumn(
            Modifier.padding(horizontal = 18.dp),
            contentPadding = com.texfi.w0y.ui.components.bottomContentPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { NumberedSection("01", stringResource(R.string.about_section_app)) }
            item { AppFacts(experiments, onUnlockExperiments) }

            item { NumberedSection("02", stringResource(R.string.about_section_open)) }
            item {
                LinkRow(
                    sprite = Sprites.github,
                    title = stringResource(R.string.about_source_title),
                    subtitle = REPO_SHORT,
                    onClick = { open(REPO_URL) },
                )
            }
            item {
                LinkRow(
                    sprite = Sprites.license,
                    title = stringResource(R.string.about_license_title),
                    subtitle = stringResource(R.string.about_license_text),
                    onClick = { open(LICENSE_URL) },
                )
            }
            item {
                LinkRow(
                    sprite = Sprites.globe,
                    title = stringResource(R.string.about_ecosystem_title),
                    subtitle = HUB_SHORT,
                    onClick = { open(HUB_URL) },
                )
            }

            item { NumberedSection("03", stringResource(R.string.about_section_family)) }
            item {
                LinkRow(
                    sprite = Sprites.markFokus,
                    title = "f0kus",
                    subtitle = stringResource(R.string.about_fokus_text),
                    onClick = { open("$HUB_URL/download/fokus") },
                )
            }
            item {
                LinkRow(
                    sprite = Sprites.markMoney,
                    title = "m0ney",
                    subtitle = stringResource(R.string.about_money_text),
                    onClick = { open("$HUB_URL/download/money") },
                )
            }
            item {
                LinkRow(
                    sprite = Sprites.markFiles,
                    title = "files",
                    subtitle = stringResource(R.string.about_files_text),
                    onClick = { open("$HUB_URL/download/files") },
                )
            }

            item { NumberedSection("04", stringResource(R.string.about_section_support)) }
            item { DonateCard(onClick = { open(DONATE_URL) }) }
            item { MadeByAlmost { open(HUB_URL) } }

        }
    }
}

/**
 * «О приложении» в манере almost: без номеров, линий и карточек. Сверху знак «w0y» с бледной «y»,
 * под ним версия (семь нажатий открывают эксперименты, как раньше) и одна честная фраза. Три факта
 * крупными цифрами, ниже ссылки строками со значками чернилами и одна кнопка поддержки. Всё
 * входит по очереди.
 */
@Composable
private fun AlmostAbout(onBack: () -> Unit, experiments: Boolean, onUnlockExperiments: () -> Unit, open: (String) -> Unit) {
    val colors = LocalW0yColors.current
    val haptic = com.texfi.w0y.ui.components.rememberHaptics()
    val bounce = remember { androidx.compose.animation.core.Animatable(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var versionTaps by remember { mutableIntStateOf(0) }
    var egg by remember { mutableStateOf<Int?>(null) }
    val title = MaterialTheme.typography.titleLarge.copy(fontFamily = com.texfi.w0y.ui.theme.GeologicaFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.3).sp)
    Column(Modifier.fillMaxSize().screenBackground().statusBarsPadding()) {
        com.texfi.w0y.ui.components.ScreenTitle(title = stringResource(R.string.about_title), onBack = onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = com.texfi.w0y.ui.components.bottomContentPadding(start = 22.dp, end = 22.dp)) {
            item(key = "mark") {
                Column(Modifier.fillMaxWidth().hairEnter(0).padding(top = 8.dp, bottom = 8.dp)) {
                    Text(
                        androidx.compose.ui.text.buildAnnotatedString {
                            append("w0")
                            pushStyle(androidx.compose.ui.text.SpanStyle(color = colors.text.copy(alpha = 0.4f)))
                            append("y")
                            pop()
                        },
                        style = MaterialTheme.typography.displayLarge.copy(fontFamily = com.texfi.w0y.ui.theme.GeologicaFamily, fontWeight = FontWeight.ExtraBold, fontSize = 72.sp, letterSpacing = (-3).sp),
                        color = colors.text,
                        modifier =
                            Modifier.pointerInput(Unit) {
                                detectTapGestures(onLongPress = {
                                    haptic(com.texfi.w0y.ui.components.Buzz.EGG)
                                    egg = R.string.egg_feather
                                })
                            },
                    )
                    Text(
                        "v$appVersionLabel",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textMuted,
                        modifier =
                            Modifier
                                .graphicsLayer {
                                    scaleX = bounce.value
                                    scaleY = bounce.value
                                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                                }.clickable(indication = null, interactionSource = null) {
                                    versionTaps++
                                    scope.launch {
                                        bounce.snapTo(0.9f)
                                        bounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.3f, stiffness = 700f))
                                    }
                                    if (versionTaps == UNLOCK_TAPS && !experiments) {
                                        haptic(com.texfi.w0y.ui.components.Buzz.EGG)
                                        onUnlockExperiments()
                                    } else if (versionTaps == MANY_TAPS) {
                                        haptic(com.texfi.w0y.ui.components.Buzz.ERROR)
                                        egg = R.string.egg_many_taps
                                    }
                                },
                    )
                    Text(stringResource(R.string.about_build, BuildConfig.VERSION_CODE), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                    val note =
                        when {
                            egg != null -> stringResource(egg!!)
                            experiments && versionTaps > 0 -> stringResource(R.string.about_experiments_on)
                            !experiments && versionTaps >= UNLOCK_HINT_FROM -> stringResource(R.string.about_experiments_left, UNLOCK_TAPS - versionTaps)
                            else -> null
                        }
                    androidx.compose.animation.AnimatedVisibility(note != null) {
                        Text(note.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.text, modifier = Modifier.padding(top = 4.dp))
                    }
                    Text(stringResource(R.string.about_tagline), style = title, color = colors.text, modifier = Modifier.padding(top = 22.dp))
                    Text(stringResource(R.string.about_blurb), style = MaterialTheme.typography.bodyLarge, color = colors.textMuted, modifier = Modifier.padding(top = 8.dp))
                }
            }
            item(key = "facts") {
                Row(Modifier.fillMaxWidth().hairEnter(1).padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AlmostFact("0", stringResource(R.string.about_fact_ads), Modifier.weight(1f))
                    AlmostFact("0", stringResource(R.string.about_fact_telemetry), Modifier.weight(1f))
                    AlmostFact("AGPL", stringResource(R.string.about_fact_license), Modifier.weight(1f))
                }
            }
            item(key = "open") { Text(stringResource(R.string.about_section_open), style = title, color = colors.text, modifier = Modifier.hairEnter(2).padding(top = 34.dp, bottom = 6.dp)) }
            item(key = "src") { AlmostLink(com.texfi.w0y.ui.icons.HairGlyph.CODE, stringResource(R.string.about_source_title), REPO_SHORT, 3) { open(REPO_URL) } }
            item(key = "lic") { AlmostLink(com.texfi.w0y.ui.icons.HairGlyph.LICENSE, stringResource(R.string.about_license_title), stringResource(R.string.about_license_text), 4) { open(LICENSE_URL) } }
            item(key = "hub") { AlmostLink(com.texfi.w0y.ui.icons.HairGlyph.GLOBE, stringResource(R.string.about_ecosystem_title), HUB_SHORT, 5) { open(HUB_URL) } }
            item(key = "family") { Text(stringResource(R.string.about_section_family), style = title, color = colors.text, modifier = Modifier.hairEnter(6).padding(top = 30.dp, bottom = 6.dp)) }
            item(key = "fokus") { AlmostLink(com.texfi.w0y.ui.icons.HairGlyph.TIMER, "f0kus", stringResource(R.string.about_fokus_text), 7) { open("$HUB_URL/download/fokus") } }
            item(key = "money") { AlmostLink(com.texfi.w0y.ui.icons.HairGlyph.STATS, "m0ney", stringResource(R.string.about_money_text), 8) { open("$HUB_URL/download/money") } }
            item(key = "files") { AlmostLink(com.texfi.w0y.ui.icons.HairGlyph.SHARE, "files", stringResource(R.string.about_files_text), 9) { open("$HUB_URL/download/files") } }
            item(key = "support") {
                Column(Modifier.fillMaxWidth().hairEnter(10).padding(top = 34.dp)) {
                    Text(stringResource(R.string.about_donate_title), style = title, color = colors.text)
                    Text(stringResource(R.string.about_donate_text), style = MaterialTheme.typography.bodyLarge, color = colors.textMuted, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
                    com.texfi.w0y.ui.components.PixelButton(stringResource(R.string.about_section_support), onClick = { open(DONATE_URL) }, modifier = Modifier.fillMaxWidth())
                }
            }
            item(key = "made") { MadeByAlmost { open(HUB_URL) } }
        }
    }
}

/**
 * Подпись «made by almost», та же, что в cl0udly: шрифт знака, последняя «t» бледная и падает на
 * место последней. Не переводится. Нажатие открывает сайт.
 */
@Composable
private fun MadeByAlmost(onClick: () -> Unit) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    val drop = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(200)
        drop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 700f))
    }
    val mark =
        androidx.compose.ui.text.TextStyle(
            fontFamily = androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(R.font.typ0_display_bold, FontWeight.Bold)),
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            letterSpacing = (-0.3).sp,
        )
    Box(Modifier.fillMaxWidth().padding(top = 30.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .pressScale(interaction, pressed = 0.97f)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .clearAndSetSemantics { contentDescription = "made by almost" },
        ) {
            Text("made by almos", style = mark, color = colors.text)
            Text(
                "t",
                style = mark,
                color = colors.text.copy(alpha = 0.4f),
                modifier =
                    Modifier.graphicsLayer {
                        alpha = (drop.value * 1.4f).coerceIn(0f, 1f)
                        translationY = -(1f - drop.value) * 12.dp.toPx()
                    },
            )
        }
    }
}

/** Факт almost: крупная цифра и подпись под ней, на тихой подложке. */
@Composable
private fun AlmostFact(value: String, label: String, modifier: Modifier) {
    val colors = LocalW0yColors.current
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(colors.text.copy(alpha = 0.06f)).padding(horizontal = 14.dp, vertical = 16.dp)) {
        Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = com.texfi.w0y.ui.theme.GeologicaFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp), color = colors.text, maxLines = 1)
        Text(label.lowercase().replaceFirstChar { it.titlecase() }, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 2)
    }
}

/** Ссылка строкой: значок чернилами в тихом круге, название, пояснение; при нажатии чуть сжимается. */
@Composable
private fun AlmostLink(glyph: com.texfi.w0y.ui.icons.HairGlyph, title: String, subtitle: String, index: Int, onClick: () -> Unit) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .hairEnter(index)
            .pressScale(interaction, pressed = 0.98f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).background(colors.text.copy(alpha = 0.07f), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            com.texfi.w0y.ui.icons.HairIcon(glyph, colors.text, Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.text, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 2)
        }
    }
}

/** Заголовок раздела: номер акцентом, дальше подпись и линия до края. */
@Composable
private fun NumberedSection(number: String, title: String) {
    val colors = LocalW0yColors.current
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(number, style = PixelSectionLabel, color = colors.accent)
        Spacer(Modifier.width(10.dp))
        Text(title, style = PixelTitle, color = colors.text)
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .weight(1f)
                .height(2.dp)
                .background(colors.border),
        )
    }
}

/** Карточка с версией и тем, что про приложение можно сказать честно. */
@Composable
private fun AppFacts(
    experiments: Boolean,
    onUnlockExperiments: () -> Unit,
) {
    // Эксперименты открываются семью нажатиями на версию — как режим
    // разработчика в самом Android. Прятать иначе было бы нечестно:
    // это не секрет, просто не то, что стоит показывать каждому.
    var versionTaps by remember { mutableIntStateOf(0) }
    val colors = LocalW0yColors.current
    val haptic = com.texfi.w0y.ui.components.rememberHaptics()
    val bounce = remember { androidx.compose.animation.core.Animatable(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var egg by remember { mutableStateOf<Int?>(null) }
    PixelCard {
        Text(
            text = "texfi w0y",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted,
            modifier =
                Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            haptic(com.texfi.w0y.ui.components.Buzz.EGG)
                            egg = R.string.egg_feather
                        },
                    )
                },
        )
        // Крупный пиксельный шрифт широкий, и длинная версия в него не
        // влезает: у debug-сборки к имени добавляется суффикс, и «v0.0.1
        // beta-1-debug» переносилось посреди слова. Длинное имя набирается
        // на размер меньше — лучше, чем перенос в середине версии.
        val version = "v$appVersionLabel"
        Text(
            text = version,
            style = if (version.length > VERSION_FITS) PixelTitle else PixelBigNumber,
            color = colors.text,
            maxLines = 1,
            modifier =
                Modifier
                    .padding(top = 4.dp)
                    .graphicsLayer {
                        scaleX = bounce.value
                        scaleY = bounce.value
                    }
                    .clickable(indication = null, interactionSource = null) {
                        versionTaps++
                        scope.launch {
                            bounce.snapTo(0.9f)
                            bounce.animateTo(
                                1f,
                                androidx.compose.animation.core.spring(dampingRatio = 0.3f, stiffness = 700f),
                            )
                        }
                        if (versionTaps == UNLOCK_TAPS && !experiments) {
                            haptic(com.texfi.w0y.ui.components.Buzz.EGG)
                            onUnlockExperiments()
                        } else if (versionTaps == MANY_TAPS) {
                            haptic(com.texfi.w0y.ui.components.Buzz.ERROR)
                            egg = R.string.egg_many_taps
                        }
                    },
        )
        egg?.let {
            Text(
                text = stringResource(it),
                style = MaterialTheme.typography.bodySmall,
                color = colors.accent,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        val left = UNLOCK_TAPS - versionTaps
        when {
            experiments && versionTaps > 0 ->
                Text(
                    text = stringResource(R.string.about_experiments_on),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.accent,
                )
            !experiments && versionTaps >= UNLOCK_HINT_FROM ->
                Text(
                    text = stringResource(R.string.about_experiments_left, left),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
        }
        Text(
            text = stringResource(R.string.about_build, BuildConfig.VERSION_CODE),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
        )
        Text(
            text = stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = colors.text,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = stringResource(R.string.about_blurb),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted,
            modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(12.dp))
        // Цифры не переводятся, поэтому в ресурсах лежат только подписи.
        Fact("0", stringResource(R.string.about_fact_ads))
        Fact("0", stringResource(R.string.about_fact_telemetry))
        Fact("AGPL-3.0", stringResource(R.string.about_fact_license))
    }
}

/** Строка факта: квадратная точка, значение пиксельным, подпись обычным. */
@Composable
private fun Fact(value: String, label: String) {
    val colors = LocalW0yColors.current
    Row(
        Modifier.padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(colors.accent))
        Spacer(Modifier.width(8.dp))
        Text(value, style = PixelSectionLabel, color = colors.text)
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = PixelSectionLabel,
            color = colors.textMuted,
        )
    }
}

/** Карточка-ссылка: знак слева, стрелка «наружу» справа. */
@Composable
private fun LinkRow(
    sprite: List<String>,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    PixelCard(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, pressed = 0.985f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelSprite(rows = sprite, color = colors.accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.text,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
            }
            Spacer(Modifier.width(10.dp))
            PixelSprite(
                rows = Sprites.chevronRight,
                color = colors.textMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** Единственная кнопка в приложении, которая просит денег. Без нажима. */
@Composable
private fun DonateCard(onClick: () -> Unit) {
    val colors = LocalW0yColors.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .fillMaxWidth()
            .pressScale(interaction, pressed = 0.985f)
            .styledClip(8)
            .background(colors.surface)
            // Единственная карточка с акцентной рамкой на экране — как
            // в m0ney: просьбу о поддержке видно, но она не кричит.
            .border(2.dp, colors.accent, RoundedCornerShape(8.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(16.dp),
    ) {
        Column {
            Text(
                text = stringResource(R.string.about_section_support),
                style = PixelSectionLabel,
                color = colors.accent,
            )
            Row(
                Modifier.padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelSprite(
                    rows = Sprites.heart,
                    color = colors.secondary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.about_donate_title),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.text,
                )
            }
            Text(
                text = stringResource(R.string.about_donate_text),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
                modifier = Modifier.padding(top = 6.dp),
                textAlign = TextAlign.Start,
            )
        }
    }
}

private const val REPO_URL = "https://github.com/texfi-w0y/texfi-w0y"
private const val REPO_SHORT = "github.com/texfi-w0y/texfi-w0y"
private const val LICENSE_URL = "https://github.com/texfi-w0y/texfi-w0y/blob/main/LICENSE"
private const val HUB_URL = "https://almost-apps.vercel.app"
private const val HUB_SHORT = "almost-apps.vercel.app"

/** Тот же адрес, что у остальных приложений almost: копилка одна на всех. */
private const val DONATE_URL = "https://github.com/sponsors/mistqkw"

/** Сколько знаков версии влезает в строку крупным пиксельным шрифтом. */
private const val VERSION_FITS = 12

private const val MANY_TAPS = 25
private const val UNLOCK_TAPS = 7
private const val UNLOCK_HINT_FROM = 3
