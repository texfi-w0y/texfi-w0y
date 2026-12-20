package com.texfi.w0y.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.texfi.w0y.data.db.ArtistPlays
import com.texfi.w0y.data.ListeningStats
import com.texfi.w0y.data.SongItem
import com.texfi.w0y.data.UiStyle
import com.texfi.w0y.ui.components.SongRow
import com.texfi.w0y.ui.icons.HairGlyph
import com.texfi.w0y.ui.screens.IslandCollectionHero
import com.texfi.w0y.ui.screens.islandStats
import com.texfi.w0y.ui.theme.LocalW0yColors
import com.texfi.w0y.ui.theme.W0yTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Снимки страниц «Моё» в Hairline New (build/library-shots): шапка подборки и итоги. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ru-w411dp-h891dp-xxhdpi")
class LibraryShotsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val songs = listOf("Претендент на убийство" to "VILLIAN", "Общество мертвых поэтов" to "VILLIAN & Aarne", "Blood Oceans" to "Ghostemane & Pharaoh", "С деньгами" to "Yung Trappa", "типичная ситуация" to "madk1d")
        .mapIndexed { i, (t, a) -> SongItem(id = "s$i", title = t, artist = a, durationText = "2:4$i") }

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            W0yTheme(style = UiStyle.ISLAND) {
                Box(Modifier.fillMaxSize().background(LocalW0yColors.current.background)) { content() }
            }
        }
        compose.mainClock.advanceTimeBy(1500)
    }

    private fun shot(name: String) {
        val dir = File("build/library-shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun likes() {
        show {
            LazyColumn(Modifier.padding(horizontal = 18.dp)) {
                item {
                    IslandCollectionHero(
                        title = "Лайки", kind = "Подборка", owner = null, note = null, coverUrl = null, songs = songs,
                        onBack = {}, onPlay = {}, onShuffle = {}, onDownload = {}, coverGlyph = HairGlyph.HEART,
                        modifier = Modifier,
                    )
                }
                items(songs) { SongRow(song = it, onClick = {}) }
            }
        }
        shot("likes")
    }

    @Test
    fun stats() {
        val stats =
            ListeningStats(
                plays = 214, minutes = 812, listenedMs = 812 * 60_000L, loaded = true, newArtists = 7,
                hourly = List(24) { if (it in 20..23) 40 + it else it },
                topSongs = songs.take(4).mapIndexed { i, s -> s to 30 - i * 5 },
                topArtists = listOf(ArtistPlays("VILLIAN", 61), ArtistPlays("madk1d", 34), ArtistPlays("Aarne", 20)),
            )
        show { LazyColumn(Modifier.padding(horizontal = 18.dp)) { islandStats(stats, {}, {}) } }
        shot("stats")
    }

    @Test
    fun playingMark() {
        show {
            androidx.compose.runtime.CompositionLocalProvider(com.texfi.w0y.ui.components.LocalIsPlaying provides true) {
                androidx.compose.foundation.layout.Row(Modifier.padding(18.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(170.dp).background(androidx.compose.ui.graphics.Color(0xFF6B6F78))) { com.texfi.w0y.ui.components.HairPlayingMark(Modifier.size(170.dp), rect = false) }
                    Box(Modifier.size(52.dp).background(androidx.compose.ui.graphics.Color(0xFF8A5A44))) { com.texfi.w0y.ui.components.HairPlayingMark(Modifier.size(52.dp), rect = false) }
                    com.texfi.w0y.ui.components.HairPlayingMark(Modifier.size(24.dp), rect = true, boxed = false)
                }
            }
        }
        shot("playing-mark")
    }


    @Test
    fun appIcons() {
        show {
            androidx.compose.foundation.layout.Column(Modifier.padding(12.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                com.texfi.w0y.data.AppIcon.entries.forEach { icon ->
                    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                        listOf(0.3f, 0.6f, 1f).forEach { t -> com.texfi.w0y.ui.icons.AlmostAppIcon(icon, t, Modifier.size(82.dp)) }
                        // Как на рабочем столе: фон и передний слой из ресурсов, середина 72 из 108.
                        val bgColor = androidx.compose.ui.graphics.Color(if (icon == com.texfi.w0y.data.AppIcon.LEAF) 0xFFF0EEE6 else 0xFF141413)
                        Box(Modifier.size(82.dp).clipToBounds().background(bgColor), contentAlignment = androidx.compose.ui.Alignment.Center) {
                            icon.background?.let { androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(it), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.matchParentSize()) }
                            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(icon.foreground), null, modifier = Modifier.requiredSize(123.dp))
                        }
                    }
                }
            }
        }
        shot("app-icons")
    }
}
