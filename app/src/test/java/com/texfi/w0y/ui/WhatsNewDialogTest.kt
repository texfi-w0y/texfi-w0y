package com.texfi.w0y.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.texfi.w0y.data.ReleaseChoices
import com.texfi.w0y.data.W0ySettings
import com.texfi.w0y.data.WhatsNew
import com.texfi.w0y.ui.shell.WhatsNewPage
import com.texfi.w0y.ui.shell.featureLines
import com.texfi.w0y.ui.theme.W0yTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Страница «что нового» → «Дальше» → переключатели новинок; выключенное уходит в настройки, «Понятно» закрывает. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class WhatsNewDialogTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun continueLeadsToChoicesAndTogglesSettings() {
        val picked = mutableListOf<Pair<String, Boolean>>()
        var closed = 0
        rule.setContent {
            W0yTheme {
                WhatsNewPage(
                    whatsNew = WhatsNew("v0.0.4 beta-4", "## Fixes\n\n- **Reverb** works."),
                    choices = ReleaseChoices.of(17),
                    prefs = W0ySettings(),
                    onChoice = { c, on -> picked += c.id to on },
                    offerAlmost = false,
                    onOfferAnswered = {},
                    onClose = { closed++ },
                )
            }
        }
        rule.onNodeWithTag("whatsnew-continue").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("choice-set_intro").performClick()
        rule.waitForIdle()
        assertEquals(listOf("set_intro" to false), picked)
        rule.onNodeWithTag("whatsnew-ok").performClick()
        rule.waitForIdle()
        assertEquals(1, closed)
    }

    @Test
    fun boldLeadBecomesTitle() {
        assertEquals(
            listOf<Pair<String?, String>>("Fixes" to "", "Reverb" to "works.", null to "Plain line"),
            featureLines("![w0y](https://example.com/banner.jpg)\n\n## Fixes\n\n- **Reverb** works.\n- Plain line"),
        )
    }
}
