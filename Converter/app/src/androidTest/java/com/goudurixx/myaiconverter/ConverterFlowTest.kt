package com.goudurixx.myaiconverter

import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.goudurixx.myaiconverter.core.parseAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import java.util.Locale

/** Goes through the whole app with live rates, so the device needs network access. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33) // per-app language
class ConverterFlowTest {

    // French amounts use a decimal comma, which used to be dropped when editing
    @get:Rule(order = 0)
    val frenchApp = object : ExternalResource() {
        override fun before() = setAppLanguage("fr-FR")
        override fun after() = setAppLanguage("")
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun selectCurrencyThenConvert() {
        // First launch downloads the currencies
        waitForText("EUR")
        assertEquals("fr", Locale.getDefault().language)
        screenshot("1-first-launch")

        // Selecting a search result keeps the search
        compose.onNode(hasSetTextAction()).performTextInput("us dollar")
        waitForText("USD")
        waitUntilGone("AED")
        screenshot("2-search")
        compose.onAllNodesWithText("USD").onFirst().performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction() and hasText("us dollar")).assertExists()
        assertTrue(compose.onAllNodesWithText("AED").fetchSemanticsNodes().isEmpty())

        compose.onNodeWithContentDescription("Converter").performClick()
        compose.waitUntil(10_000) { amountFields() == 2 }
        val eur = amountField("EUR")
        val usd = amountField("USD")
        eur.assertIsDisplayed()

        // Typed text stays as typed, the other currency follows
        eur.performTextInput("10")
        compose.waitUntil(5_000) { usd.text().isNotEmpty() }
        assertEquals("10", eur.text())
        val usdForTen = parseAmount(usd.text())!!
        assertTrue("implausible rate: ${usd.text()}", usdForTen in 5.0..20.0)
        assertTrue("expected a decimal comma: ${usd.text()}", "," in usd.text())
        screenshot("3-convert")

        // Editing an amount keeps its decimal comma
        eur.performTextReplacement("12,50")
        compose.waitForIdle()
        assertEquals("12,50", eur.text())
        assertEquals(usdForTen * 1.25, parseAmount(usd.text())!!, 0.02)
        screenshot("4-decimal-comma")

        // Converting the other way
        usd.performTextReplacement("12,50")
        compose.waitForIdle()
        assertEquals(12.5 / usdForTen * 10, parseAmount(eur.text())!!, 0.02)

        // Emptying a field empties the other
        usd.performTextClearance()
        compose.waitForIdle()
        assertEquals("", eur.text())
    }

    private fun amountField(code: String) =
        compose.onNode(hasSetTextAction() and hasText(code))

    private fun amountFields() =
        compose.onAllNodes(hasSetTextAction() and (hasText("EUR") or hasText("USD")))
            .fetchSemanticsNodes().size

    private fun SemanticsNodeInteraction.text(): String =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    private fun waitForText(text: String) = compose.waitUntil(90_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitUntilGone(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        shell("screencap -p /sdcard/Download/$name.png")
    }

    private fun setAppLanguage(tag: String) {
        shell("cmd locale set-app-locales com.goudurixx.myaiconverter --user 0 --locales $tag")
    }

    private fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }
}
