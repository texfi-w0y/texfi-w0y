package com.texfi.w0y.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.texfi.w0y.data.LyricLine
import com.texfi.w0y.data.Lyrics
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.data.UiStyle
import com.texfi.w0y.data.UpdateParsing
import com.texfi.w0y.data.UpdateVersion
import com.texfi.w0y.playback.PlayerUiState
import com.texfi.w0y.ui.theme.LocalW0yColors
import com.texfi.w0y.ui.theme.W0yTheme
import com.texfi.w0y.ui.tv.TvCard
import com.texfi.w0y.ui.tv.TvCollection
import com.texfi.w0y.ui.tv.TvKeys
import com.texfi.w0y.ui.tv.TvOverlay
import com.texfi.w0y.ui.tv.TvPlayerContent
import com.texfi.w0y.ui.tv.TvShelf
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Телевизор: экран 960×540 dp, управление только клавишами пульта. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ru-w960dp-h540dp-land-television-xhdpi")
class TvTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val songs = List(12) { SongItem(id = "s$it", title = "Трек номер $it", artist = "Исполнитель", durationText = "2:4${it % 10}") }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { W0yTheme(style = UiStyle.ISLAND) { Box(Modifier.fillMaxSize().background(LocalW0yColors.current.background)) { TvKeys(content) } } }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
    }

    private fun shot(name: String) {
        val dir = File("build/library-shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun press(keys: List<Key>) = keys.forEach { k ->
        compose.onRoot().performKeyInput { pressKey(k) }
        compose.mainClock.advanceTimeBy(200)
        compose.waitForIdle()
    }

    @Test
    fun collectionIsDrivenByRemote() {
        val played = mutableListOf<Int>()
        show { TvCollection("Вечер", "12 треков", null, songs, false, "s2", { played += it }, {}) }
        shot("tv-collection-start")
        // Пульт сразу стоит на «Включить», вправо список треков.
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf(0), played)
        press(listOf(Key.DirectionRight))
        press(listOf(Key.DirectionCenter))
        assertEquals(2, played.size)
        shot("tv-collection")
    }

    @Test
    fun playerButtonsAndSeek() {
        var toggled = 0
        var next = 0
        val seeks = mutableListOf<Long>()
        val lyrics = Lyrics(null, List(6) { LyricLine(it * 4000L, "Строка песни номер ${it + 1}") })
        show {
            TvPlayerContent(
                PlayerUiState(song = songs[1], isPlaying = true, durationMs = 160_000, queue = songs, currentIndex = 1),
                { 9_000L }, true, lyrics, { toggled++ }, { next++ }, {}, { seeks += it }, {}, {}, {}, {},
            )
        }
        shot("tv-player-start")
        press(listOf(Key.DirectionCenter))
        assertEquals(1, toggled)
        press(listOf(Key.DirectionRight, Key.DirectionCenter))
        assertEquals(1, next)
        press(listOf(Key.DirectionUp, Key.DirectionRight, Key.DirectionLeft))
        assertEquals(listOf(10_000L, -10_000L), seeks)
        shot("tv-player")
    }

    /** Плеер поверх списка: стрелки не выводят пульт под него, а после закрытия он стоит на том же треке. */
    @Test
    fun remoteComesBackToTheSameTrack() {
        val shown = mutableStateOf(false)
        val played = mutableListOf<Int>()
        show {
            TvOverlay(shown.value, over = {
                TvPlayerContent(PlayerUiState(song = songs[1], isPlaying = true, durationMs = 160_000, queue = songs, currentIndex = 1), { 0L }, false, null, {}, {}, {}, {}, {}, {}, {}, {})
            }) { TvCollection("Вечер", "12 треков", null, songs, false, null, { played += it }, {}) }
        }
        press(listOf(Key.DirectionRight, Key.DirectionDown, Key.DirectionDown, Key.DirectionCenter))
        assertEquals(1, played.size)
        shown.value = true
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(400)
        press(List(4) { Key.DirectionLeft } + List(3) { Key.DirectionDown })
        shown.value = false
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(400)
        press(listOf(Key.DirectionCenter))
        assertEquals(2, played.size)
        assertEquals(played[0], played[1])
        shot("tv-back")
    }

    @Test
    fun shelves() {
        show { Column { repeat(2) { n -> TvShelf("Лента $n", songs) { _, s -> TvCard(s.title, s.artist, null, {}) } } } }
        press(listOf(Key.DirectionDown))
        shot("tv-shelves")
    }

    /** Телевизор берёт только свои релизы и из них самый новый, телефон про них не знает. */
    @Test
    fun tvReleaseIsPickedFromTheList() {
        fun release(tag: String, apk: String) =
            """{"tag_name":"$tag","body":"","assets":[{"name":"$apk","size":1,"browser_download_url":"https://github.com/${UpdateParsing.REPO}/releases/download/$tag/$apk"}]}"""
        val list = listOf(release("v0.0.4-beta-9", "TexFi-w0y-android.apk"), release("tv-v0.0.4-beta-7", "w0y-android-tv.apk"), release("tv-v0.0.4-beta-8", "w0y-android-tv.apk")).joinToString(",", "[", "]")
        val info = UpdateParsing.latestTv(list)!!
        assertEquals("tv-v0.0.4-beta-8", info.tag)
        assertEquals("0.0.4 beta-8", info.label)
        assertEquals(true, UpdateVersion.isNewer(info.tag, "0.0.4-beta-7"))
        assertNull(UpdateParsing.latestTv("[${release("v0.0.4-beta-9", "TexFi-w0y-android.apk")}]"))
    }
}
