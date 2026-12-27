package com.texfi.w0y.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.texfi.w0y.HiltTestActivity
import com.texfi.w0y.data.BackdropMode
import com.texfi.w0y.data.UiStyle
import com.texfi.w0y.ui.components.HairWelcome
import com.texfi.w0y.ui.shell.Onboarding
import com.texfi.w0y.ui.theme.ProvideBackdrop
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

/** Снимки первого запуска в виде с островом (build/onboarding-shots): привет, аккаунт, экран после входа. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = HiltTestApplication::class, qualifiers = "ru-w411dp-h891dp-xxhdpi")
class OnboardingShotsTest {
    private val hilt = HiltAndroidRule(this)
    private val compose = createAndroidComposeRule<HiltTestActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(hilt).around(compose)

    private fun shot(name: String) {
        compose.mainClock.advanceTimeBy(3000)
        compose.waitForIdle()
        val dir = File("build/onboarding-shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun helloAndAccount() {
        hilt.inject()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            W0yTheme(style = UiStyle.ISLAND) {
                ProvideBackdrop(BackdropMode.PAPER, null, null) { Onboarding(signedIn = false, accountName = null, onSignIn = {}, onDone = {}) }
            }
        }
        shot("hello")
        compose.onNode(hasText("Начать", ignoreCase = true)).performClick()
        shot("account")
    }

    @Test
    fun welcome() {
        hilt.inject()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            W0yTheme(style = UiStyle.ISLAND) {
                ProvideBackdrop(BackdropMode.PAPER, null, null) { HairWelcome(name = "mistqwk", avatar = null, syncing = false, playlists = 2, likes = 23, albums = 0, onDone = {}) }
            }
        }
        compose.mainClock.advanceTimeBy(5000)
        shot("welcome")
    }

    @Test
    fun about() {
        hilt.inject()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            W0yTheme(style = UiStyle.ISLAND) {
                ProvideBackdrop(BackdropMode.PAPER, null, null) { com.texfi.w0y.ui.screens.AboutScreen(onBack = {}, experiments = false, onUnlockExperiments = {}) }
            }
        }
        shot("about")
    }

    /** Весь экран «О приложении» одним высоким кадром: подпись «made by almost» стоит в самом низу. */
    @Test
    @Config(qualifiers = "ru-w411dp-h1500dp-xhdpi")
    fun aboutWhole() {
        hilt.inject()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            W0yTheme(style = UiStyle.ISLAND) {
                ProvideBackdrop(BackdropMode.PAPER, null, null) { com.texfi.w0y.ui.screens.AboutScreen(onBack = {}, experiments = false, onUnlockExperiments = {}) }
            }
        }
        shot("about-whole")
        compose.onNodeWithContentDescription("made by almost").assertIsDisplayed()
    }
}
