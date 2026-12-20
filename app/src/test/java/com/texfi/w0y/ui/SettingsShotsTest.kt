package com.texfi.w0y.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.texfi.w0y.HiltTestActivity
import com.texfi.w0y.data.UiStyle
import com.texfi.w0y.ui.screens.SettingsScreen
import com.texfi.w0y.ui.theme.W0yTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Снимки настроек в Hairline New (build/settings-shots): корень, раздел и поиск. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = HiltTestApplication::class, qualifiers = "ru-w411dp-h891dp-xxhdpi")
class SettingsShotsTest {
    private val hilt = HiltAndroidRule(this)
    private val compose = createAndroidComposeRule<HiltTestActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(hilt).around(compose)

    private fun show() {
        hilt.inject()
        compose.setContent {
            W0yTheme(style = UiStyle.ISLAND) {
                com.texfi.w0y.ui.theme.ProvideBackdrop(com.texfi.w0y.data.BackdropMode.PAPER, null, null) { SettingsScreen(onClose = {}, onOpenLogin = {}) }
            }
        }
        compose.waitForIdle()
    }

    private fun shot(name: String) {
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        val dir = File("build/settings-shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun root() {
        show()
        shot("root")
    }

    @Test
    fun section() {
        show()
        compose.onNodeWithTag("settings-section-LOOK").performClick()
        shot("look")
    }

    @Test
    fun search() {
        show()
        compose.onNodeWithTag("settings-search-open").performClick()
        compose.onNodeWithTag("settings-search").performTextInput("кэш")
        shot("search")
    }
}
