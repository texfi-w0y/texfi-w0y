package com.texfi.w0y.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.texfi.w0y.data.CoverShape
import com.texfi.w0y.data.Thumbnails
import com.texfi.w0y.ui.theme.coverRadiusPx
import com.texfi.w0y.ui.theme.hairLook
import kotlin.math.roundToInt

/**
 * Общее состояние «полёта обложки»: пока шторка плеера едет, обложка не прячется вместе с ним, а
 * перелетает с места на обложке плеера на место обложки в мини-плеере (и обратно при открытии).
 *
 * Держатель знает три вещи: насколько шторка раскрыта, где сейчас обложка мини-плеера и где обложка
 * плеера. Положение обложки плеера берётся «как в покое»: с него снимается сдвиг и сжатие самой
 * шторки, поэтому полёт строится правильно и когда шторку тянут пальцем, и при самом первом
 * открытии. Рисует полёт [CoverFlightLayer] поверх всего; настоящие обложки на это время прозрачны,
 * так что двойной картинки нет. Если одной из обложек нет (другая раскладка плеера, виден
 * визуализатор или текст), полёта нет и шторка едет как обычно.
 */
@Stable
class CoverFlight {
    /** 0 — плеер закрыт, 1 — открыт. Пишет шторка. */
    var openness by mutableFloatStateOf(0f)

    var miniReady by mutableStateOf(false)
    var playerReady by mutableStateOf(false)

    internal var miniCoords: LayoutCoordinates? = null
    internal var miniRadiusPx = 0f

    internal var playerCoords: LayoutCoordinates? = null
    internal var playerInsetPx = 0f
    internal var playerRadiusPx = 0f
    internal var playerFadePx = 0f

    /**
     * На месте обложки в плеере сейчас не она (визуализатор, видео): полёт всё равно есть, но
     * копия обложки проявляется по пути, а визуализатор не гаснет — он уезжает вместе со шторкой.
     */
    @JvmField var playerGhost = false

    /** «Дыхание» и пауза обложки плеера: в полёте стартуем с того же вида, чтобы не было скачка. */
    @JvmField var playerScale = 1f
    @JvmField var playerAlpha = 1f

    /** Преобразование, которое шторка сейчас применила к себе (пишется при отрисовке). */
    @JvmField var curtainTy = 0f
    @JvmField var curtainScale = 1f
    @JvmField var curtainW = 0f
    @JvmField var curtainH = 0f

    val flying: Boolean get() = miniReady && playerReady && openness > OPEN_EDGE_LOW && openness < OPEN_EDGE_HIGH

    /** Обложка плеера в покое (шторка раскрыта, без «дыхания»), в координатах окна. */
    internal fun playerRest(): Rect? {
        val c = playerCoords?.takeIf { it.isAttached } ?: return null
        val p = c.positionInRoot()
        val s = curtainScale.coerceAtLeast(0.01f)
        val ox = curtainW / 2f
        val oy = curtainH
        // Шторка: окно = O + s·(точка − O) + (0, ty); обратное преобразование.
        val left = ox + (p.x - ox) / s
        val top = oy + (p.y - oy - curtainTy) / s
        val inset = playerInsetPx
        val r = Rect(left + inset, top + inset, left + c.size.width - inset, top + c.size.height - inset)
        val sc = playerScale
        val cx = r.center.x
        val cy = r.center.y
        return Rect(cx - r.width / 2f * sc, cy - r.height / 2f * sc, cx + r.width / 2f * sc, cy + r.height / 2f * sc)
    }

    // ── Полёт с главной: нажал на трек — его обложка летит в мини-плеер. ──

    /** Обложка, которая сейчас летит с главной; null — полёта нет. */
    var pickUrl by mutableStateOf<String?>(null)
        internal set
    internal var pickFrom: Rect? = null
    internal var pickFromRadius = 0f

    /** Растёт на каждый запуск полёта: слой ловит его и запускает анимацию. */
    var pickToken by mutableIntStateOf(0)
        internal set

    /** 0..1 — где сейчас летящая обложка. */
    var pickProgress by mutableFloatStateOf(0f)
        internal set

    /** Обложка уже в воздухе или ждёт, пока появится мини-плеер: настоящая в мини-плеере прозрачна. */
    var picking by mutableStateOf(false)
        internal set

    /** Растёт, когда обложка села: мини-плеер отвечает лёгким толчком. */
    var landed by mutableIntStateOf(0)
        internal set

    private var tapId: String? = null
    private var tapUrl: String? = null
    private var tapRect: Rect? = null
    private var tapRadius = 0f
    private var tapPx = Thumbnails.ROW
    private var tapAt = 0L

    /** Размер картинки, которую показывает источник: полёт берёт ту же — она уже в памяти. */
    internal var pickPx = Thumbnails.ROW

    /**
     * Нажали на трек где угодно: запомнить, откуда лететь. Сам полёт начнётся, когда этот трек
     * заиграет ([onSongChanged]) — так обложка не летит, если касание ничего не включило.
     */
    fun noteTap(songId: String, url: String?, source: Rect?, radiusPx: Float, px: Int = Thumbnails.ROW) {
        tapId = songId
        tapPx = px
        tapUrl = url
        tapRect = source
        tapRadius = radiusPx
        tapAt = android.os.SystemClock.uptimeMillis()
    }

    /** Сменился играющий трек: если это только что нажатый — его обложка летит в мини-плеер. */
    fun onSongChanged(songId: String?) {
        val id = tapId ?: return
        if (songId == id && android.os.SystemClock.uptimeMillis() - tapAt < TAP_TTL_MS) launchPick(tapUrl, tapRect, tapRadius, tapPx)
        if (songId == id) tapId = null
    }

    /** Запустить полёт с места [source] (в координатах окна). */
    fun launchPick(url: String?, source: Rect?, radiusPx: Float, px: Int = Thumbnails.ROW) {
        pickPx = px
        if (url == null || source == null || source.width < 1f) return
        pickUrl = url
        pickFrom = source
        pickFromRadius = radiusPx
        pickProgress = 0f
        picking = true
        pickToken++
    }

    internal fun miniRect(): Rect? {
        val c = miniCoords?.takeIf { it.isAttached } ?: return null
        val p = c.positionInRoot()
        return Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height)
    }

    private companion object {
        /** Сколько ждать, пока нажатый трек заиграет: дольше — полёт уже не к месту. */
        const val TAP_TTL_MS = 2_500L
        const val OPEN_EDGE_LOW = 0.001f
        const val OPEN_EDGE_HIGH = 0.999f
    }
}

val LocalCoverFlight = staticCompositionLocalOf<CoverFlight?> { null }

/** Обложка мини-плеера: сообщает своё место и гаснет на время полёта. [sizeDp] — сторона для расчёта скругления. */
@Composable
fun Modifier.coverFlightMini(flight: CoverFlight?, sizeDp: Dp): Modifier {
    if (flight == null) return this
    val density = LocalDensity.current.density
    val look = hairLook
    val side = sizeDp.value * density
    val radius =
        when (look.coverShape) {
            CoverShape.DISC -> side / 2f
            CoverShape.ROUNDED -> coverRadiusPx(side, density)
            CoverShape.SQUARE -> 0f
        }
    DisposableEffect(flight) {
        onDispose {
            flight.miniCoords = null
            flight.miniReady = false
        }
    }
    return this
        .onGloballyPositioned {
            flight.miniCoords = it
            flight.miniRadiusPx = radius
            flight.miniReady = true
        }
        .graphicsLayer { alpha = if (flight.flying || flight.picking) 0f else 1f }
}

/** Где на экране стоит обложка, с которой может начаться полёт в мини-плеер. */
class PickSource {
    internal var coords: LayoutCoordinates? = null

    fun rect(): Rect? {
        val c = coords?.takeIf { it.isAttached } ?: return null
        val p = c.positionInRoot()
        return Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height)
    }
}

@Composable
fun rememberPickSource(): PickSource = remember { PickSource() }

fun Modifier.pickSource(source: PickSource): Modifier = onGloballyPositioned { source.coords = it }

/**
 * Касание трека: запоминает обложку [source]; когда трек заиграет, она полетит в мини-плеер.
 * Скругление берётся по виду обложек, как у мини-плеера.
 */
@Composable
fun rememberPickLauncher(): (songId: String, url: String?, source: PickSource, sideDp: Dp, px: Int) -> Unit {
    val flight = LocalCoverFlight.current
    val density = LocalDensity.current.density
    val look = hairLook
    val context = LocalContext.current
    return remember(flight, density, look, context) {
        { songId, url, source, sideDp, px ->
            if (flight != null && look.motion.moves) {
                // Картинку для полёта грузим сразу при касании: пока трек заводится, она уже в памяти,
                // и обложка видна с первого кадра, а не проявляется к концу пути.
                if (url != null) coil3.SingletonImageLoader.get(context).enqueue(pickRequest(context, url, px))
                val side = sideDp.value * density
                val radius =
                    when (look.coverShape) {
                        CoverShape.DISC -> side / 2f
                        CoverShape.ROUNDED -> coverRadiusPx(side, density)
                        CoverShape.SQUARE -> 0f
                    }
                flight.noteTap(songId, url, source.rect(), radius, px)
            }
        }
    }
}

/**
 * Рисует обложку, летящую с главной в мини-плеер. Летит дугой: вбок она уходит сразу, вниз —
 * с разгоном, поэтому путь изгибается, а не тянется по линейке; по дороге обложка чуть
 * приподнимается (растёт) и к посадке сжимается до размера мини-плеера. Если мини-плеера ещё нет
 * (ничего не играло), полёт ждёт, пока он выедет, и садится в него на ходу.
 */
@Composable
fun PickFlightLayer(flight: CoverFlight) {
    val appContext = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(flight.pickToken) {
        val token = flight.pickToken
        if (token == 0) return@LaunchedEffect
        try {
            var frames = 0
            while (flight.miniRect() == null && frames < PICK_WAIT_FRAMES) {
                androidx.compose.runtime.withFrameNanos { }
                frames++
            }
            if (flight.miniRect() == null) return@LaunchedEffect
            // Мини-плеер только что выехал (ничего не играло) — даём ему встать на место, иначе
            // полёт садился в уезжающую цель и обрывался.
            var last = flight.miniRect()
            var still = 0
            frames = 0
            while (still < 2 && frames < PICK_WAIT_FRAMES) {
                androidx.compose.runtime.withFrameNanos { }
                val now = flight.miniRect()
                still = if (now != null && last != null && (now.top - last.top).let { kotlin.math.abs(it) } < 0.5f) still + 1 else 0
                last = now
                frames++
            }
            // Картинка ещё не в памяти — ждём её чуть-чуть, чтобы обложка летела видимой с начала.
            flight.pickUrl?.let { url ->
                kotlinx.coroutines.withTimeoutOrNull(PICK_IMAGE_WAIT_MS) { coil3.SingletonImageLoader.get(appContext).execute(pickRequest(appContext, url, flight.pickPx)) }
            }
            val start = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                val t = ((now - start) / 1_000_000f / PICK_MS).coerceIn(0f, 1f)
                flight.pickProgress = t
                if (t >= 1f) break
            }
            flight.landed++
        } finally {
            // Новый полёт уже начался (нажали другой трек) — его не трогаем.
            if (flight.pickToken == token) {
                flight.picking = false
                flight.pickUrl = null
            }
        }
    }
    val url = flight.pickUrl ?: return
    if (!flight.picking) return
    val context = LocalContext.current
    val request = remember(url, flight.pickPx) { pickRequest(context, url, flight.pickPx) }
    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .fillMaxSize()
                    .layout { measurable, constraints ->
                        val rect = pickRect(flight)
                        val w = rect?.width?.roundToInt()?.coerceAtLeast(1) ?: 1
                        val h = rect?.height?.roundToInt()?.coerceAtLeast(1) ?: 1
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            if (rect != null) placeable.place(rect.left.roundToInt(), rect.top.roundToInt())
                        }
                    }
                    .graphicsLayer {
                        val t = PICK_EASE.transform(flight.pickProgress)
                        val radius = lerp(flight.pickFromRadius, flight.miniRadiusPx, t)
                        shape = RoundedCornerShape(radius.coerceAtLeast(0f).coerceAtMost(minOf(size.width, size.height) / 2f))
                        clip = true
                        // Ещё не взлетела — не видна: пока ждём мини-плеер, на месте стоит сама обложка.
                        alpha = if (pickRect(flight) == null) 0f else 1f
                    },
        )
    }
}

private fun pickRect(flight: CoverFlight): Rect? {
    val from = flight.pickFrom ?: return null
    val to = flight.miniRect() ?: return null
    val p = flight.pickProgress
    // Вбок — сразу и с торможением, вниз — с разгоном: путь выгибается дугой.
    val tx = PICK_EASE.transform(p)
    val ty = PICK_DROP.transform(p)
    val ts = PICK_EASE.transform(p)
    val lift = 1f + PICK_LIFT * kotlin.math.sin(Math.PI.toFloat() * p)
    val cx = lerp(from.center.x, to.center.x, tx)
    val cy = lerp(from.center.y, to.center.y, ty)
    val w = lerp(from.width, to.width, ts) * lift
    val h = lerp(from.height, to.height, ts) * lift
    return Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
}

/**
 * Запрос той же картинки, что уже показывает источник (тот же адрес — тот же ключ в памяти Coil):
 * обложка видна с первого кадра полёта. Раньше полёт просил другой размер, картинка шла из сети
 * и проявлялась к концу пути — «обрывалась».
 */
private fun pickRequest(context: android.content.Context, url: String, px: Int): ImageRequest =
    ImageRequest.Builder(context).data(Thumbnails.sized(url, px)).build()

private const val PICK_IMAGE_WAIT_MS = 350L
private const val PICK_MS = 380f
private const val PICK_WAIT_FRAMES = 40
private const val PICK_LIFT = 0.08f
private val PICK_EASE = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val PICK_DROP = androidx.compose.animation.core.CubicBezierEasing(0.55f, 0f, 0.35f, 1f)

/**
 * Обложка в плеере: сообщает место (без «дыхания» и входной анимации, которые идут слоями ниже по
 * цепочке). [insetDp] — рамка вокруг самой картинки, [fadeDp] — высота растворения книзу у постера.
 * [enabled] = false, когда вместо обложки показаны визуализатор, текст или видео.
 */
@Composable
fun Modifier.coverFlightPlayer(flight: CoverFlight?, enabled: Boolean, insetDp: Dp = 0.dp, radiusDp: Dp = 0.dp, fadeDp: Dp = 0.dp, ghost: Boolean = false): Modifier {
    if (flight == null) return this
    val density = LocalDensity.current.density
    DisposableEffect(enabled) {
        if (!enabled) {
            flight.playerCoords = null
            flight.playerReady = false
        }
        onDispose {
            flight.playerCoords = null
            flight.playerReady = false
        }
    }
    if (!enabled) return this
    return this.onGloballyPositioned {
        flight.playerCoords = it
        flight.playerInsetPx = insetDp.value * density
        flight.playerRadiusPx = radiusDp.value * density
        flight.playerFadePx = fadeDp.value * density
        flight.playerGhost = ghost
        flight.playerReady = true
    }
}

/** Прячет содержимое на время полёта: вместо него в воздухе летит копия. */
fun Modifier.coverFlightHide(flight: CoverFlight?): Modifier =
    if (flight == null) this else graphicsLayer { alpha = if (flight.flying && !flight.playerGhost) 0f else 1f }

/** Рисует летящую обложку поверх всего. Вне полёта не занимает ничего. */
@Composable
fun CoverFlightLayer(flight: CoverFlight, url: String?) {
    val active by remember { derivedStateOf { flight.flying } }
    if (!active || url == null) return
    val context = LocalContext.current
    val request = remember(url) { ImageRequest.Builder(context).data(Thumbnails.sized(url, Thumbnails.HERO)).build() }
    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .fillMaxSize()
                    .layout { measurable, constraints ->
                        val rect = flightRect(flight)
                        val w = rect?.width?.roundToInt()?.coerceAtLeast(1) ?: 1
                        val h = rect?.height?.roundToInt()?.coerceAtLeast(1) ?: 1
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            if (rect != null) placeable.place(rect.left.roundToInt(), rect.top.roundToInt())
                        }
                    }
                    .graphicsLayer {
                        val t = 1f - flight.openness
                        val radius = lerp(flight.playerRadiusPx, flight.miniRadiusPx, t)
                        shape = RoundedCornerShape(radius.coerceAtLeast(0f).coerceAtMost(minOf(size.width, size.height) / 2f))
                        clip = true
                        alpha =
                            if (flight.playerGhost) {
                                // Из визуализатора: обложка проявляется, пока летит, и к мини-плееру уже целиком.
                                val k = ((t - 0.08f) / 0.55f).coerceIn(0f, 1f)
                                k * k * (3f - 2f * k)
                            } else {
                                lerp(flight.playerAlpha, 1f, t)
                            }
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        // У постера низ обложки растворяется в фоне; в полёте растворение уходит по мере сжатия.
                        val fade = lerp(flight.playerFadePx, 0f, 1f - flight.openness)
                        if (fade > 1f && size.height > 1f) {
                            val f = (fade / size.height).coerceIn(0.02f, 0.9f)
                            drawRect(Brush.verticalGradient(0f to Color.Black, (1f - f) to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                        }
                    },
        )
    }
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t.coerceIn(0f, 1f)

private fun flightRect(flight: CoverFlight): Rect? {
    val from = flight.playerRest() ?: return null
    val to = flight.miniRect() ?: return null
    val t = 1f - flight.openness
    return Rect(
        lerp(from.left, to.left, t),
        lerp(from.top, to.top, t),
        lerp(from.right, to.right, t),
        lerp(from.bottom, to.bottom, t),
    )
}
