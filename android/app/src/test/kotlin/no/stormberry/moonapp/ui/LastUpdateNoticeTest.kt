package no.stormberry.moonapp.ui

import java.io.File
import no.stormberry.moonapp.ui.components.FooterLinks
import no.stormberry.moonapp.ui.components.FooterText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.0.0 is MoonApp's last release (Marcos, 2026-11-17), and the footer says so in one short line,
 * in both editions. The new app that brings SunApp and MoonApp together is Twinlit, at
 * twinlit.stormberry.as (Marcos, 2026-11-17). The line names it and links to that address, gives
 * no date, and promises nothing about it beyond "sun and moon times and alarms in one app".
 */
class LastUpdateNoticeTest {

    private fun source(rel: String): String =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { sequenceOf(File(it, "app/$rel"), File(it, "android/app/$rel")) }
            .firstOrNull { it.exists() }
            ?.readText()
            ?: error("$rel not found above the working directory")

    @Test fun theLineIsTheApprovedWording() {
        assertEquals(
            "This is the last update of MoonApp. Twinlit puts sun and moon times and alarms in one app:",
            FooterText.LAST_UPDATE,
        )
        assertEquals("twinlit.stormberry.as", FooterText.TWINLIT_ADDRESS)
        assertEquals(
            "This is the last update of MoonApp. Twinlit puts sun and moon times and alarms in one app: " +
                "twinlit.stormberry.as",
            FooterText.LAST_UPDATE_LINE,
        )
    }

    @Test fun theAddressIsTwinlitsWebHome() {
        assertEquals("https://twinlit.stormberry.as", FooterLinks.TWINLIT)
        assertEquals(FooterLinks.TWINLIT, "https://" + FooterText.TWINLIT_ADDRESS)
        assertTrue(FooterLinks.TWINLIT in FooterLinks.ALL)
    }

    @Test fun theLinePromisesOnlySunAndMoonTimesAndAlarmsAndNoDate() {
        val line = FooterText.LAST_UPDATE_LINE
        assertTrue(line.contains("Twinlit puts sun and moon times and alarms in one app"))
        assertFalse("no year", Regex("""\b20\d\d\b""").containsMatchIn(line))
        for (word in listOf("January", "February", "March", "April", "May", "June", "July", "August",
            "September", "October", "November", "December", "soon", "spring", "summer", "autumn", "winter",
            "will", "theme", "feature", "widget", "more")) {
            assertFalse("the line names no time and no feature: $word", line.contains(word, ignoreCase = true))
        }
        // No store address and no package name: the web home is the only address.
        for (word in listOf("play.google", "zapstore.dev", "no.stormberry.twinlit", "http")) {
            assertFalse("the line carries no store link or package: $word", line.contains(word))
        }
        // The only old app it names is this one.
        val names = Regex("""\b[A-Z][a-z]+App\b""").findAll(line).map { it.value }.toSet()
        assertEquals(setOf("MoonApp"), names)
    }

    @Test fun theFooterShowsTheLineAndTheLinkInEveryEdition() {
        val chrome = source("src/main/kotlin/no/stormberry/moonapp/ui/components/Chrome.kt")
        assertTrue("Chrome.kt shows FooterText.LAST_UPDATE", chrome.contains("append(FooterText.LAST_UPDATE)"))
        assertTrue(
            "Chrome.kt links the address to Twinlit",
            chrome.contains("footerLink(FooterText.TWINLIT_ADDRESS, FooterLinks.TWINLIT, open)"),
        )
        // The space between the sentence and the address, in the same annotated string.
        val block = chrome.substringAfter("append(FooterText.LAST_UPDATE)")
            .substringBefore("footerLink(FooterText.TWINLIT_ADDRESS")
        assertEquals("append(\" \")", block.trim())
    }
}
