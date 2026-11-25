package no.stormberry.moonapp.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.pow

/**
 * Round 8, M2, and Round 9, M7. Every text colour of the alarm screens is at least 4.5 to 1 (WCAG, normal text)
 * against every surface they are drawn on. The place line on an alarm card was 2.1 to 1
 * (Moon.TextMuted on the card).
 *
 * The surfaces are the page ([Moon.Background]), a card ([Moon.Card], 75 per cent opaque), a
 * raised card or the banner ([Moon.CardHover], 88 per cent) and the plain surface, all over the
 * page, composited as Android does (per channel, in sRGB).
 */
class AlarmColoursTest {

    private fun rgb(c: Color) = doubleArrayOf(c.red.toDouble(), c.green.toDouble(), c.blue.toDouble())

    private fun over(fg: Color, bg: DoubleArray): DoubleArray {
        val a = fg.alpha.toDouble()
        val f = rgb(fg)
        return DoubleArray(3) { a * f[it] + (1 - a) * bg[it] }
    }

    private fun lin(v: Double) = if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    private fun lum(c: DoubleArray) = 0.2126 * lin(c[0]) + 0.7152 * lin(c[1]) + 0.0722 * lin(c[2])
    private fun contrast(a: DoubleArray, b: DoubleArray): Double {
        val la = lum(a)
        val lb = lum(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private val page = rgb(Moon.Background)
    private val surfaces = mapOf(
        "Background" to page,
        "Card" to over(Moon.Card, page),
        "CardHover" to over(Moon.CardHover, page),
        "Surface" to over(Moon.Surface, page),
    )

    private val textColours = mapOf(
        "TextPrimary" to Moon.TextPrimary, "TextSecondary" to Moon.TextSecondary,
        "TextHint" to Moon.TextHint, "Blue" to Moon.Blue, "Silver" to Moon.Silver, "Error" to Moon.Error,
    )

    private fun source(path: String): String {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { dir ->
                sequenceOf("src/main/kotlin/no/stormberry/moonapp", "app/src/main/kotlin/no/stormberry/moonapp",
                    "android/app/src/main/kotlin/no/stormberry/moonapp").map { File(dir, it) }
            }
            .firstOrNull { it.isDirectory } ?: error("main sources not found")
        return File(root, path).readText()
    }

    @Test fun `the card is the colour the review measured`() {
        val card = surfaces.getValue("Card")
        assertEquals(8.0, card[0] * 255, 0.6)
        assertEquals(12.0, card[1] * 255, 0.6)
        assertEquals(28.0, card[2] * 255, 0.6)
        // The old place line colour, for the record: it was the faintest text and failed.
        assertTrue(contrast(rgb(Moon.TextMuted), card) < 2.2)
    }

    @Test fun `every text colour of the alarm screens is at least 4_5 to 1 on every surface`() {
        for ((name, colour) in textColours) {
            for ((surface, bg) in surfaces) {
                val ratio = contrast(rgb(colour), bg)
                assertTrue("$name on $surface is $ratio", ratio >= 4.5)
            }
        }
        // The hint stays the quietest of them.
        val card = surfaces.getValue("Card")
        assertTrue(contrast(rgb(Moon.TextHint), card) < contrast(rgb(Moon.TextSecondary), card))
    }

    @Test fun `button labels are at least 4_5 to 1 on their buttons`() {
        // "New alarm" and "Save": Moon.Background on Moon.Silver. "Cancel": TextSecondary on Surface.
        assertTrue(contrast(rgb(Moon.Background), rgb(Moon.Silver)) >= 4.5)
        assertTrue(contrast(rgb(Moon.TextSecondary), surfaces.getValue("Surface")) >= 4.5)
    }

    @Test fun `the ring screen's own colours pass`() {
        // RingActivity draws on 0F172A with white, 94A3B8 and (on its button) 0F172A on 38BDF8.
        val ring = source("alarm/RingActivity.kt")
        for (literal in listOf("0xFF0F172A", "0xFF94A3B8", "0xFF38BDF8")) assertTrue(literal, literal in ring)
        fun hex(v: Long) = rgb(Color(v))
        assertTrue(contrast(hex(0xFFFFFFFF), hex(0xFF0F172A)) >= 4.5)
        assertTrue(contrast(hex(0xFF94A3B8), hex(0xFF0F172A)) >= 4.5)
        assertTrue(contrast(hex(0xFF0F172A), hex(0xFF38BDF8)) >= 4.5)
    }

    @Test fun `the alarms screen uses only colours this test has checked`() {
        val used = Regex("""Moon\.(\w+)""").findAll(source("ui/AlarmsScreen.kt")).map { it.groupValues[1] }.toSet()
        val checked = textColours.keys + surfaces.keys + setOf("Silver")
        assertTrue("unchecked colours: ${used - checked}", (used - checked).isEmpty())
        assertTrue("TextMuted is 2.1 to 1 and may not be used for text", "TextMuted" !in used)
    }

    /** Round 9, M7: no text in the app is Moon.TextMuted, on any screen, card or page. */
    @Test fun `no text anywhere in the app uses TextMuted`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { dir ->
                sequenceOf("src/main/kotlin", "app/src/main/kotlin", "android/app/src/main/kotlin").map { File(dir, it) }
            }
            .firstOrNull { it.isDirectory } ?: error("main sources not found")
        val files = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("sources found", files.size > 20)
        val users = files.filter { Regex("""Moon\.TextMuted\b""").containsMatchIn(it.readText()) }.map { it.name }
        assertTrue("Moon.TextMuted is used in: $users", users.isEmpty())
    }

    /** The "Times shown in <zone>." line sits on the times card; its colour passes on it. */
    @Test fun `the times screen's zone line is readable on its card`() {
        val times = source("ui/MoonTimesScreen.kt")
        val line = times.substringAfter("\"Times shown in \${zone.id}.\"").substringBefore(")")
        assertTrue(line, "color = Moon.TextHint" in line)
        for ((surface, bg) in surfaces) assertTrue(surface, contrast(rgb(Moon.TextHint), bg) >= 4.5)
    }

    /** The footer's small print is TextSecondary's value, which passes on the page and the cards. */
    @Test fun `the footer's text colours pass on every surface`() {
        for ((surface, bg) in surfaces) {
            assertTrue(surface, contrast(rgb(Moon.TextMutedReadable), bg) >= 4.5)
            assertTrue(surface, contrast(rgb(Moon.TextSoft), bg) >= 4.5)
        }
    }
}
