package com.texfi.w0y.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

/**
 * Лёгкий режим включён: без живого размытия (острова и панели плотные), фон плеера стоит,
 * сезонные эффекты и живой фон выключены. Решается в оболочке по настройке и [DeviceClass].
 */
val LocalLiteGraphics = staticCompositionLocalOf { false }

/**
 * Слабый ли телефон — для лёгкого режима «Авто». Живое размытие считает видеокарта, и у
 * недорогих телефонов (часто 4–6 ГБ памяти, слабый Mali) именно оно даёт лаги.
 *
 * Слабым считается: «телефон с малой памятью» по мнению самой системы; меньше ~5 ГБ памяти;
 * 6 ГБ без заявленного класса производительности (его заявляют быстрые телефоны, Pixel — да,
 * бюджетные — обычно нет). Ответ не меняется за время работы, считается один раз.
 */
object DeviceClass {
    @Volatile private var cached: Boolean? = null

    /**
     * Телефон на деле не тянет: замер кадров ([JankWatch]) увидел много пропущенных. Бывает у
     * телефонов с большой памятью, но слабой видеокартой — по памяти их не узнать. Запоминается.
     */
    val janky = androidx.compose.runtime.mutableStateOf(false)
    private var jankyLoaded = false

    fun isWeak(context: Context): Boolean {
        loadJanky(context)
        return janky.value || (cached ?: detect(context.applicationContext).also { cached = it })
    }

    private fun loadJanky(context: Context) {
        if (jankyLoaded) return
        jankyLoaded = true
        janky.value = prefs(context).getBoolean(KEY_JANKY, false)
    }

    internal fun markJanky(context: Context) {
        if (janky.value) return
        janky.value = true
        prefs(context).edit().putBoolean(KEY_JANKY, true).apply()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("w0y_device", Context.MODE_PRIVATE)

    private const val KEY_JANKY = "janky"

    private fun detect(context: Context): Boolean {
        val am = context.getSystemService(ActivityManager::class.java) ?: return false
        if (am.isLowRamDevice) return true
        val info = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val gib = info.totalMem / (1024.0 * 1024.0 * 1024.0)
        if (gib < WEAK_GIB) return true
        // Класс производительности заявляют с Android 12; ноль — не заявлен.
        val declared = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Build.VERSION.MEDIA_PERFORMANCE_CLASS > 0
        return !declared && gib < UNDECLARED_GIB
    }

    /** 4 ГБ телефон показывает ~3,6 ГиБ, 6 ГБ — ~5,6 ГиБ. */
    private const val WEAK_GIB = 5.0

    /** 8 ГБ показывает ~7,4 ГиБ: до него без заявленного класса — слабый. */
    private const val UNDECLARED_GIB = 7.0
}

/**
 * Рисует содержимое в 1/[factor] размера и растягивает обратно. Для сильно размытых слоёв: на
 * глаз то же самое, а видеокарте в factor² раз меньше работы. Радиус размытия внутри — тоже
 * делить на [factor].
 */
fun Modifier.lowRes(factor: Int): Modifier =
    layout { measurable, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val small = measurable.measure(Constraints.fixed((w / factor).coerceAtLeast(1), (h / factor).coerceAtLeast(1)))
        layout(w, h) {
            small.placeWithLayer(0, 0) {
                scaleX = w.toFloat() / small.width
                scaleY = h.toFloat() / small.height
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }

/**
 * Замер плавности для лёгкого режима «Авто». Считает кадры, нарисованные дольше полутора
 * интервалов экрана. Если в двух окнах подряд (по [WINDOW] кадров, пока что-то движется) таких
 * больше [JANK_SHARE], телефон помечается как слабый — живое размытие уходит, анимации остаются.
 * После [GIVE_UP] спокойных кадров замер выключается: телефон тянет.
 */
@androidx.compose.runtime.Composable
fun JankWatch(enabled: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(enabled, view) {
        val activity = view.context as? android.app.Activity
        if (!enabled || activity == null || DeviceClass.janky.value) return@DisposableEffect onDispose {}
        val window = activity.window
        @Suppress("DEPRECATION")
        val hz = (activity.windowManager.defaultDisplay?.refreshRate ?: 60f).coerceAtLeast(30f)
        val budgetNs = (1_000_000_000L / hz * 1.5f).toLong()
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        var frames = 0
        var slow = 0
        var badWindows = 0
        var total = 0
        var listener: android.view.Window.OnFrameMetricsAvailableListener? = null
        listener =
            android.view.Window.OnFrameMetricsAvailableListener { w, metrics, _ ->
                // Первые кадры после запуска тяжёлые у всех: их не считаем.
                if (++total <= WARMUP) return@OnFrameMetricsAvailableListener
                val duration = metrics.getMetric(android.view.FrameMetrics.TOTAL_DURATION)
                frames++
                if (duration > budgetNs) slow++
                if (frames >= WINDOW) {
                    badWindows = if (slow.toFloat() / frames > JANK_SHARE) badWindows + 1 else 0
                    frames = 0
                    slow = 0
                    val done = badWindows >= 2 || total >= GIVE_UP
                    if (badWindows >= 2) DeviceClass.markJanky(activity)
                    if (done) listener?.let { l -> handler.post { runCatching { w.removeOnFrameMetricsAvailableListener(l) } } }
                }
            }
        window.addOnFrameMetricsAvailableListener(listener, handler)
        onDispose { runCatching { window.removeOnFrameMetricsAvailableListener(listener) } }
    }
}

private const val WINDOW = 240
private const val JANK_SHARE = 0.3f
private const val WARMUP = 180
private const val GIVE_UP = 6_000

/**
 * Лёгкий режим держит экран на 60 Гц. На 90–120 Гц слабый телефон не успевает рисовать каждый
 * кадр, и анимации рвутся; ровные 60 кадров глазу плавнее рваных 120. Анимации остаются те же.
 */
@androidx.compose.runtime.Composable
fun SixtyHz(on: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(on, view) {
        val activity = view.context as? android.app.Activity
        val window = activity?.window
        if (!on || window == null) return@DisposableEffect onDispose {}
        @Suppress("DEPRECATION")
        val display = activity.windowManager.defaultDisplay
        val current = display?.mode
        val pick =
            display?.supportedModes
                ?.filter { it.physicalWidth == current?.physicalWidth && it.physicalHeight == current.physicalHeight && it.refreshRate >= 58f }
                ?.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
        if (pick == null || current == null || pick.modeId == current.modeId) {
            return@DisposableEffect onDispose {}
        }
        window.attributes = window.attributes.apply { preferredDisplayModeId = pick.modeId }
        onDispose { window.attributes = window.attributes.apply { preferredDisplayModeId = 0 } }
    }
}
