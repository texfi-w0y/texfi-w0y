package com.texfi.w0y.desktop

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import java.io.File
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/** Кадры нового окна для просмотра глазами: ./gradlew test --tests '*DeskShots*' -Dw0y.shots=папка -Dw0y.lib=папка-с-library.json */
@OptIn(ExperimentalTestApi::class)
class DeskShots {
    private fun ComposeUiTest.shot(dir: File, name: String, wait: Long = 400) {
        val end = System.currentTimeMillis() + wait
        while (System.currentTimeMillis() < end) { mainClock.advanceTimeBy(50); Thread.sleep(20) }
        val img = onRoot().captureToImage().asSkiaBitmap()
        File(dir, "$name.png").writeBytes(Image.makeFromBitmap(img).encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    @Test
    fun shots() {
        val dir = System.getProperty("w0y.shots")?.let(::File) ?: return
        val lib = System.getProperty("w0y.lib") ?: return
        dir.mkdirs()
        System.setProperty("w0y.data", lib)
        System.setProperty("w0y.ao", "null")
        val app = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), Yt(), Store())
        val only = System.getProperty("w0y.only")?.split(',')
        // Для баннеров кадр вдвое чётче: -Dw0y.scale=2.
        val scale = System.getProperty("w0y.scale")?.toInt() ?: 1
        runDesktopComposeUiTest(1440 * scale, 900 * scale) {
            mainClock.autoAdvance = false
            app.setSt { it.copy(uiStyle = UiStyle.ALMOST, deskLook = 1, language = if (System.getProperty("w0y.lang") == "en") Language.EN else Language.RU, theme = ThemeMode.DARK) }
            app.player.start(app.lib.queue.map { it.toItem() }, app.lib.queueIndex, 0)
            app.player.demoShow(app.lib.queue.map { it.toItem() }, app.lib.queueIndex, true)
            app.loadHome()
            setContent { androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(scale.toFloat())) { App(app) } }
            fun go(name: String, wait: Long = 1500, block: () -> Unit) { if (only == null || name in only) { block(); shot(dir, name, wait) } }
            go("home", 7000) { app.tab(Screen.Home) }
            go("liked", 4000) { app.tab(Screen.Liked) }
            go("playlist") { app.lib.playlists.maxByOrNull { it.songs.size }?.let { app.tab(Screen.Local(it.id)) } }
            go("downloads") { app.tab(Screen.Downloaded) }
            go("library") { app.tab(Screen.Library) }
            go("search", 5000) { app.open(Screen.Search); app.searchModel.submit("Radiohead") }
            go("artist", 5000) { (app.searchModel.state as? SearchState.Done)?.results?.artists?.firstOrNull()?.let { app.open(Screen.Artist(it.browseId, it.name, it.thumbnailUrl)) } }
            go("settings") { app.tab(Screen.Settings) }
            go("now", 4000) { Now.tab = NowTab.LYRICS; Now.open = true }
            go("nowqueue") { Now.open = true; Now.tab = NowTab.QUEUE }
            go("paused", 900) { app.player.demoShow(app.lib.queue.map { it.toItem() }, app.lib.queueIndex, false) }
            app.player.demoShow(app.lib.queue.map { it.toItem() }, app.lib.queueIndex, true)
            Now.open = false
            // Полёт обложки: клик по треку в очереди, кадры по пути.
            if (only == null || "fly" in only) {
                app.tab(Screen.Liked); Now.tab = NowTab.QUEUE
                shot(dir, "fly0", 1500)
                onRoot().performMouseInput { click(androidx.compose.ui.geometry.Offset(1230f, 755f)) }
                mainClock.advanceTimeByFrame()
                for (k in 1..5) { repeat(5) { mainClock.advanceTimeByFrame() }; Thread.sleep(60)
                    println("полёт $k: в воздухе=${Flight.flying} путь=${Flight.progress}")
                    File(dir, "fly$k.png").writeBytes(Image.makeFromBitmap(onRoot().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes) }
            }
            // Движение по кадрам: вкладка, текст, лайк, волна.
            fun film(name: String, n: Int, step: Int = 3, act: () -> Unit) {
                if (only != null && name !in only) return
                act(); mainClock.advanceTimeByFrame()
                for (k in 1..n) { repeat(step) { mainClock.advanceTimeByFrame() }; Thread.sleep(40)
                    File(dir, "$name$k.png").writeBytes(Image.makeFromBitmap(onRoot().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes) }
            }
            film("tabs", 4) { shot(dir, "tabs0", 900); Now.tab = NowTab.LYRICS }
            Now.tab = NowTab.QUEUE
            film("like", 4, 2) { shot(dir, "like0", 900); app.player.current?.let { app.toggleLike(it) } }
            film("chips", 4, 2) {
                Now.tab = NowTab.QUEUE
                val q = app.player.queue.take(5)
                app.setSt { it.copy(recEndMode = RecEndMode.STOP, shuffle = false) }
                app.player.demoShow(q, 0, true, q.takeLast(2).map { it.id }.toSet()); shot(dir, "chips0", 900)
                app.setSt { it.copy(recEndMode = RecEndMode.CONTINUE) }
            }
            film("wave", 4) { app.tab(Screen.Home); shot(dir, "wave0", 5000); onRoot().performMouseInput { click(androidx.compose.ui.geometry.Offset(1051f, 103f)) } }
            go("light", 1500) { app.setSt { it.copy(theme = ThemeMode.LIGHT) }; app.tab(Screen.Home) }
            app.setSt { it.copy(theme = ThemeMode.DARK) }
        }
        runDesktopComposeUiTest(860, 620) {
            mainClock.autoAdvance = false
            setContent { App(app) }
            app.tab(Screen.Liked)
            shot(dir, "narrow", 2500)
            Now.open = true
            shot(dir, "narrownow", 1200)
            Now.open = false
        }
        runDesktopComposeUiTest(1060, 700) {
            mainClock.autoAdvance = false
            setContent { App(app) }
            app.tab(Screen.Liked)
            shot(dir, "mid", 2000)
        }
    }
}
