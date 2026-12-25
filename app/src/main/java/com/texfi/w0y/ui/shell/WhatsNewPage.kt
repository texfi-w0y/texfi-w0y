package com.texfi.w0y.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.texfi.w0y.R
import com.texfi.w0y.data.NotesText
import com.texfi.w0y.data.UiStyle
import com.texfi.w0y.data.WhatsNew
import com.texfi.w0y.ui.components.rememberAnimationPhase
import com.texfi.w0y.ui.theme.GeologicaFamily
import com.texfi.w0y.ui.theme.LocalW0yColors
import com.texfi.w0y.ui.theme.hairLook
import kotlinx.coroutines.launch

/**
 * «Что нового» после обновления — страница во весь экран, как в cl0udly: сверху знак этого
 * обновления, версия и крупный заголовок, ниже простые строки «название + что даёт», внизу у
 * большого пальца одна кнопка. Без плиток, цветных блоков и подписей заглавными.
 *
 * Строки берутся из описания релиза на GitHub: пункт `**Название** текст` делится на название и
 * пояснение, остальное идёт строкой как есть.
 *
 * Если в версии есть новинки на выбор — второй шаг с переключателями. Кто ещё не на almost —
 * последний шаг предлагает перейти: стиль меняется кругом прямо от кнопки.
 */
@Composable
fun WhatsNewPage(
    whatsNew: WhatsNew,
    choices: List<com.texfi.w0y.data.ReleaseChoice>,
    prefs: com.texfi.w0y.data.W0ySettings?,
    onChoice: (com.texfi.w0y.data.ReleaseChoice, Boolean) -> Unit,
    /** Предложить переход на almost последним шагом. */
    offerAlmost: Boolean,
    /** Предложение показано и отвечено (как угодно): больше не спрашивать. Стиль ставит сам переход. */
    onOfferAnswered: () -> Unit,
    onClose: () -> Unit,
    /** Новинки этой версии на языке человека; пусто: описание релиза с GitHub. */
    news: List<com.texfi.w0y.data.NewsLine> = com.texfi.w0y.data.ReleaseNews.of(com.texfi.w0y.BuildConfig.VERSION_CODE),
) {
    val colors = LocalW0yColors.current
    val scope = rememberCoroutineScope()
    val moves = hairLook.motion.moves
    val switcher = LocalStyleSwitcher.current
    val enter = remember { Animatable(if (moves) 0f else 1f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(PAGE_MS, easing = FastOutSlowInEasing)) }
    val withChoices = choices.isNotEmpty() && prefs != null
    val steps = buildList {
        add(NotePage.NOTES)
        if (withChoices) add(NotePage.CHOICES)
        if (offerAlmost) add(NotePage.ALMOST)
    }
    var index by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    val step = steps[index.coerceIn(0, steps.lastIndex)]

    fun close(after: () -> Unit = {}) =
        scope.launch {
            if (moves) enter.animateTo(0f, tween(CLOSE_MS, easing = FastOutSlowInEasing))
            onClose()
            after()
        }
    fun next() {
        if (index < steps.lastIndex) index++ else close()
    }

    BackHandler { close { if (offerAlmost) onOfferAnswered() } }
    Box(
        Modifier
            .fillMaxSize()
            .testTag("whatsnew-dialog")
            .graphicsLayer { alpha = enter.value }
            .background(colors.background)
            .clickable(remember { MutableInteractionSource() }, null) {},
        contentAlignment = Alignment.TopCenter,
    ) {
        androidx.compose.animation.AnimatedContent(
            targetState = step,
            transitionSpec = {
                (androidx.compose.animation.fadeIn(tween(PAGE_MS)) + androidx.compose.animation.slideInVertically(tween(PAGE_MS)) { it / 24 })
                    .togetherWith(androidx.compose.animation.fadeOut(tween(CLOSE_MS)))
            },
            label = "whatsNewStep",
        ) { shown ->
            Column(
                Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 168.dp)
                    .graphicsLayer { translationY = (1f - enter.value) * 24.dp.toPx() },
            ) {
                when (shown) {
                    NotePage.NOTES -> NotesStep(whatsNew, news)
                    NotePage.CHOICES -> ChoicesStep(choices, prefs, onChoice)
                    NotePage.ALMOST -> AlmostStep()
                }
            }
        }
        // Кнопка у большого пальца; список уходит под неё в цвет страницы.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to colors.background.copy(alpha = 0f), 0.35f to colors.background, 1f to colors.background))
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 36.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (step == NotePage.ALMOST) {
                var from by remember { mutableStateOf<Offset?>(null) }
                Pill(
                    stringResource(R.string.island_offer_try),
                    {
                        // Круг нового стиля расходится прямо от кнопки; страница уходит вместе со старым видом.
                        // Сначала переход (он снимает старый вид и ставит стиль), потом остальное.
                        switcher.switch(UiStyle.ISLAND, from)
                        onOfferAnswered()
                        onClose()
                    },
                    Modifier
                        .widthIn(max = 512.dp)
                        .fillMaxWidth()
                        .testTag("island-offer-try")
                        .onGloballyPositioned { from = it.boundsInWindow().center }
                        .riseIn(0),
                )
                Spacer(Modifier.height(10.dp))
                Pill(
                    stringResource(R.string.island_offer_stay),
                    { close { onOfferAnswered() } },
                    Modifier.widthIn(max = 512.dp).fillMaxWidth().testTag("island-offer-stay").riseIn(1),
                    filled = false,
                )
            } else {
                val last = index >= steps.lastIndex
                Pill(
                    stringResource(if (last) R.string.whatsnew_ok_almost else R.string.whatsnew_next_almost),
                    { next() },
                    Modifier.widthIn(max = 512.dp).fillMaxWidth().testTag(if (last) "whatsnew-ok" else "whatsnew-continue").riseIn(6),
                )
            }
        }
    }
}

private enum class NotePage { NOTES, CHOICES, ALMOST }

@Composable
private fun NotesStep(whatsNew: WhatsNew, news: List<com.texfi.w0y.data.NewsLine>) {
    val colors = LocalW0yColors.current
    Spacer(Modifier.height(12.dp))
    UpdateBanner(Modifier.fillMaxWidth().height(BANNER_HEIGHT).riseIn(0))
    Spacer(Modifier.height(22.dp))
    Text(whatsNew.label, Modifier.riseIn(0), style = TextStyle(fontFamily = GeologicaFamily, fontSize = 14.sp, fontWeight = FontWeight.Medium), color = colors.textMuted)
    Spacer(Modifier.height(4.dp))
    Text(stringResource(R.string.whatsnew_headline), Modifier.riseIn(0), style = headline(), color = colors.text)
    Spacer(Modifier.height(26.dp))
    val fromGitHub = remember(whatsNew.notes) { featureLines(whatsNew.notes) }
    val lines = if (news.isEmpty()) fromGitHub else news.map { stringResource(it.title) to stringResource(it.text) }
    lines.forEachIndexed { i, (title, text) ->
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp).riseIn(i + 1, 12.dp)) {
            if (title != null) {
                Text(title, style = TextStyle(fontFamily = GeologicaFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp), color = colors.text)
                Spacer(Modifier.height(2.dp))
            }
            if (text.isNotBlank()) {
                Text(text, style = TextStyle(fontFamily = GeologicaFamily, fontSize = 15.sp, lineHeight = 21.sp), color = if (title != null) colors.textMuted else colors.text)
            }
        }
    }
}

@Composable
private fun ChoicesStep(
    choices: List<com.texfi.w0y.data.ReleaseChoice>,
    prefs: com.texfi.w0y.data.W0ySettings?,
    onChoice: (com.texfi.w0y.data.ReleaseChoice, Boolean) -> Unit,
) {
    val colors = LocalW0yColors.current
    Spacer(Modifier.height(48.dp))
    Text(stringResource(R.string.whatsnew_choices_title), Modifier.riseIn(0), style = headline(), color = colors.text)
    Spacer(Modifier.height(10.dp))
    Text(stringResource(R.string.whatsnew_choices_hint), Modifier.riseIn(0), style = TextStyle(fontFamily = GeologicaFamily, fontSize = 15.sp, lineHeight = 21.sp), color = colors.textMuted)
    Spacer(Modifier.height(18.dp))
    choices.forEachIndexed { i, choice ->
        Box(Modifier.riseIn(i + 1)) { ChoiceRow(choice, prefs?.let(choice.get) ?: true) { onChoice(choice, it) } }
    }
}

@Composable
private fun AlmostStep() {
    val colors = LocalW0yColors.current
    UpdateSign(Modifier.fillMaxWidth().height(SIGN_HEIGHT).riseIn(0), colors.text)
    Text(stringResource(R.string.island_offer_title), Modifier.riseIn(0), style = headline(), color = colors.text)
    Spacer(Modifier.height(14.dp))
    Text(stringResource(R.string.island_offer_text), Modifier.riseIn(1), style = TextStyle(fontFamily = GeologicaFamily, fontSize = 16.sp, lineHeight = 23.sp), color = colors.textMuted)
}

private fun headline() = TextStyle(fontFamily = GeologicaFamily, fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp, letterSpacing = (-0.4).sp)

/**
 * Пункты описания релиза как строки страницы. `**Название** текст` — название и пояснение,
 * подзаголовки и прочее — строкой как есть; звёздочки не показываются.
 */
internal fun featureLines(notes: String): List<Pair<String?, String>> =
    NotesText.blocks(notes).mapNotNull { block ->
        val raw = block.text.trim()
        if (raw.isEmpty()) return@mapNotNull null
        when (block.kind) {
            NotesText.Kind.HEADING -> raw.replace("**", "") to ""
            else -> {
                val bold = Regex("""^\*\*(.+?)\*\*[\s:.,-]*(.*)$""").find(raw)
                if (bold != null) bold.groupValues[1].trim() to bold.groupValues[2].trim() else null to raw.replace("**", "")
            }
        }
    }

/**
 * Баннер обновления — его символ, картина, которую выбрал автор (у каждого обновления своя:
 * меняется файл whatsnew_banner и заголовок whatsnew_headline). Кадр — рука и бабочки над ней.
 * При открытии картина медленно оседает из лёгкого приближения, как будто камера отъезжает.
 */
@Composable
private fun UpdateBanner(modifier: Modifier) {
    val colors = LocalW0yColors.current
    val moves = hairLook.motion.moves
    val settle = remember { Animatable(if (moves) 0f else 1f) }
    LaunchedEffect(Unit) { if (moves) settle.animateTo(1f, tween(BANNER_SETTLE_MS, easing = FastOutSlowInEasing)) }
    val shape = RoundedCornerShape(28.dp)
    Box(modifier.clip(shape).background(colors.surface)) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(R.drawable.whatsnew_banner),
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            alignment = androidx.compose.ui.BiasAlignment(0f, BANNER_FOCUS),
            modifier =
                Modifier.fillMaxSize().graphicsLayer {
                    val zoom = 1.1f - 0.1f * settle.value
                    scaleX = zoom
                    scaleY = zoom
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.7f)
                },
        )
    }
}

/**
 * Знак обновления: главная новинка версии, нарисованная линиями. Мини-плеер со вкладками под
 * ним сжимается в капсулу, по бокам выходят два круга, держится — и раскрывается обратно.
 * Один цвет, плоско, без свечений. Без движения в системе — стоит сжатым.
 */
@Composable
private fun UpdateSign(modifier: Modifier, ink: Color) {
    val moves = hairLook.motion.moves
    val phase by rememberAnimationPhase(SIGN_LOOP_MS, framesPerSecond = 60, enabled = moves)
    Canvas(modifier) {
        val turn = phase / (2f * kotlin.math.PI.toFloat())
        val t = if (moves) tuckAt(turn) else 1f
        drawDockSign(t, ink)
    }
}

/** Цикл знака: развёрнут, сжимается, держится сжатым, раскрывается. */
private fun tuckAt(u: Float): Float {
    fun ease(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }
    return when {
        u < 0.22f -> 0f
        u < 0.42f -> ease((u - 0.22f) / 0.2f)
        u < 0.78f -> 1f
        else -> 1f - ease((u - 0.78f) / 0.22f)
    }
}

private fun DrawScope.drawDockSign(t: Float, ink: Color) {
    val line = 1.5.dp.toPx()
    val w = size.width.coerceAtMost(300.dp.toPx())
    val left0 = (size.width - w) / 2f
    val cy = size.height * 0.52f
    val circle = 46.dp.toPx()
    val gap = 8.dp.toPx()
    val side = (circle + gap) * t
    // Корпус: сверху мини-плеер, под ним вкладки; сжатый — только капсула.
    val miniH = 56.dp.toPx() - 10.dp.toPx() * t
    val tabsH = 46.dp.toPx() * (1f - t)
    val bodyH = miniH + tabsH
    val left = left0 + side
    val right = left0 + w - side
    val top = cy - bodyH / 2f
    val r = 26.dp.toPx().coerceAtMost(bodyH / 2f)
    drawRoundRect(ink.copy(alpha = 0.5f), Offset(left, top), Size(right - left, bodyH), CornerRadius(r), style = Stroke(line))
    // Обложка и две строки текста.
    val pad = 10.dp.toPx() - 2.dp.toPx() * t
    val cover = miniH - pad * 2f
    drawRoundRect(ink.copy(alpha = 0.72f), Offset(left + pad, top + pad), Size(cover, cover), CornerRadius(8.dp.toPx()))
    val textX = left + pad + cover + 12.dp.toPx()
    val textY = top + miniH / 2f
    val textW = ((right - left) * 0.34f).coerceAtLeast(10.dp.toPx())
    drawLine(ink.copy(alpha = 0.8f), Offset(textX, textY - 6.dp.toPx()), Offset(textX + textW, textY - 6.dp.toPx()), 5.dp.toPx(), StrokeCap.Round)
    drawLine(ink.copy(alpha = 0.38f), Offset(textX, textY + 6.dp.toPx()), Offset(textX + textW * 0.65f, textY + 6.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
    // Пауза; «дальше» уходит при сжатии.
    val keyX = right - 22.dp.toPx() - 26.dp.toPx() * (1f - t)
    val barH = 14.dp.toPx()
    drawLine(ink, Offset(keyX - 3.5.dp.toPx(), textY - barH / 2f), Offset(keyX - 3.5.dp.toPx(), textY + barH / 2f), 4.dp.toPx(), StrokeCap.Round)
    drawLine(ink, Offset(keyX + 3.5.dp.toPx(), textY - barH / 2f), Offset(keyX + 3.5.dp.toPx(), textY + barH / 2f), 4.dp.toPx(), StrokeCap.Round)
    if (t < 0.98f) {
        val nx = right - 22.dp.toPx()
        val a = 1f - t
        val tri = androidx.compose.ui.graphics.Path().apply {
            moveTo(nx - 5.dp.toPx(), textY - 6.dp.toPx())
            lineTo(nx + 3.dp.toPx(), textY)
            lineTo(nx - 5.dp.toPx(), textY + 6.dp.toPx())
            close()
        }
        drawPath(tri, ink.copy(alpha = a))
    }
    // Вкладки: три точки, под первой — короткая линия.
    if (tabsH > 1f) {
        val a = (1f - t * 1.6f).coerceIn(0f, 1f)
        val ty = top + miniH + tabsH / 2f
        val span = right - left
        for (k in 0 until 3) {
            val x = left + span * (k + 0.5f) / 3f
            drawCircle(ink.copy(alpha = 0.6f * a), 4.dp.toPx(), Offset(x, ty - 3.dp.toPx()))
        }
        val x0 = left + span / 6f
        drawLine(ink.copy(alpha = a), Offset(x0 - 12.dp.toPx(), ty + 9.dp.toPx()), Offset(x0 + 12.dp.toPx(), ty + 9.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
    }
    // Круги по бокам выходят из-под капсулы.
    if (t > 0.01f) {
        val s = 0.6f + 0.4f * t
        val cr = circle / 2f * s
        val a = ((t - 0.2f) / 0.8f).coerceIn(0f, 1f)
        val ccy = top + bodyH / 2f
        drawCircle(ink.copy(alpha = 0.5f * a), cr, Offset(left0 + circle / 2f, ccy), style = Stroke(line))
        drawCircle(ink.copy(alpha = 0.5f * a), cr, Offset(left0 + w - circle / 2f, ccy), style = Stroke(line))
        drawCircle(ink.copy(alpha = 0.75f * a), 4.dp.toPx() * s, Offset(left0 + circle / 2f, ccy))
        drawCircle(ink.copy(alpha = 0.75f * a), 4.dp.toPx() * s, Offset(left0 + w - circle / 2f, ccy))
    }
}

/** Кнопка-капсула: залитая — чернилами по бумаге, пустая — тонкой линией. */
@Composable
private fun Pill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true) {
    val colors = LocalW0yColors.current
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .clip(shape)
            .then(if (filled) Modifier.background(colors.text) else Modifier.border(1.dp, colors.border, shape))
            .clickable(onClick = onClick)
            .height(52.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = TextStyle(fontFamily = GeologicaFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold), color = if (filled) colors.background else colors.text)
    }
}

/** Поднимается на [dy] и проявляется один раз; [index] — по очереди, через 30 мс (первые восемь). */
private fun Modifier.riseIn(index: Int, dy: Dp = 10.dp): Modifier =
    composed {
        if (!hairLook.motion.moves) return@composed this
        val a = remember { Animatable(0f) }
        LaunchedEffect(Unit) { a.animateTo(1f, tween(RISE_MS, delayMillis = 30 * index.coerceAtMost(8), easing = FastOutSlowInEasing)) }
        val px = with(LocalDensity.current) { dy.toPx() }
        graphicsLayer {
            alpha = a.value
            translationY = (1f - a.value) * px
        }
    }

private val SIGN_HEIGHT = 240.dp
private val BANNER_HEIGHT = 380.dp

/** Куда смотрит кадр баннера по высоте картины: чуть ниже середины — рука и бабочки над ней. */
private const val BANNER_FOCUS = 0.55f
private const val BANNER_SETTLE_MS = 1_400
private const val SIGN_LOOP_MS = 4_200
private const val PAGE_MS = 240
private const val CLOSE_MS = 140
private const val RISE_MS = 220
