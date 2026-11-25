package no.stormberry.moonapp.data

import no.stormberry.moonapp.cities.CityTable
import no.stormberry.moonapp.lunar.MoonPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class PlaceDisplayTest {

    private fun typedLabels(): List<String> {
        val app = listOf(
            MoonPhase.formatCoordinates(59.9139, 10.7522),
            MoonPhase.formatCoordinates(-33.8688, 151.2093),
            MoonPhase.formatCoordinates(0.0, -0.1),
        )
        // Written in the phone's language when the place was typed, so its digits, decimal sign and
        // minus sign follow that language.
        val localised = listOf("ar-EG", "fa", "mr", "bn", "my", "nb-NO", "en-GB", "de-DE").map { tag ->
            "%.4f°, %.4f°".format(Locale.forLanguageTag(tag), -59.9139, 10.7522)
        }
        return app + localised + listOf(" 59,9139°, 10,7522° ", "−33.8688°, 151.2093°")
    }

    @Test fun `a place typed as coordinates is called Your coordinates`() {
        for (label in typedLabels()) {
            val shown = PlaceDisplay.name(label)
            assertEquals(label, "Your coordinates", shown)
            assertFalse(label, shown.any { it.isDigit() } || '°' in shown)
        }
    }

    @Test fun `a catalogue place keeps its full name`() {
        for (name in listOf("Oslo, Norway", "Tromsø, Norway", "Portland, Oregon, United States", "Bergen", "Area 51, Nevada")) {
            assertEquals(name, PlaceDisplay.name(name))
        }
    }

    @Test fun `an alarm name the user typed is left alone`() {
        for (label in listOf("Moonrise alarm", "Full moon, 59 min before", "Wake at 5°", "Moonrise")) {
            assertEquals(label, PlaceDisplay.name(label))
        }
        assertEquals("Your coordinates", PlaceDisplay.name("Your coordinates"))
    }

    @Test fun `no catalogue place is taken for coordinates and none is shortened`() {
        val tsv = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "data/cities.tsv") }
            .firstOrNull { it.isFile }
            ?: error("data/cities.tsv not found; the copyCityData task keeps it in sync")
        val cities = tsv.reader().use { CityTable.parse(it) }.cities
        assertTrue(cities.size > 20000)
        for (c in cities) {
            val label = "${c.name}, ${c.country}"
            assertEquals(label, label, PlaceDisplay.name(label))
            assertEquals(label, label, PlaceDisplay.placeName(label))
            // 1.0.0 stored a catalogue place by its name alone.
            assertEquals(c.name, c.name, PlaceDisplay.placeName(c.name))
        }
    }

    @Test fun `a place typed in 1_0_0, without degree signs, is Your coordinates in an alarm`() {
        // 1.0.0 wrote "%.4f, %.4f" in the phone's language; a rule saved then keeps it.
        val old = listOf("en-GB", "nb-NO", "ar-EG", "mr", "fa").map { tag ->
            "%.4f, %.4f".format(Locale.forLanguageTag(tag), -59.9139, 10.7522)
        }
        for (place in old + typedLabels()) {
            assertEquals(place, "Your coordinates", PlaceDisplay.placeName(place))
        }
        // An alarm's own name is a different matter: digits alone do not make it a place.
        assertEquals("05:30", PlaceDisplay.name("05:30"))
        assertEquals("", PlaceDisplay.placeName(""))
    }

    @Test fun `the widgets and the alarms agree on what typed coordinates are`() {
        for (label in typedLabels()) {
            assertEquals(label, PlaceDisplay.name(label), no.stormberry.moonapp.widget.WidgetText.placeName(label))
        }
        // They differ on a catalogue place: the widgets keep the city, the alarms the full name.
        assertEquals("Oslo", no.stormberry.moonapp.widget.WidgetText.placeName("Oslo, Norway"))
        assertNotEquals("Oslo", PlaceDisplay.name("Oslo, Norway"))
    }

    // ------------------------------------------------------------ the name of a typed place (W5)

    private fun graphemes(s: String): Int {
        val it = java.text.BreakIterator.getCharacterInstance(Locale.ROOT)
        it.setText(s)
        var n = 0
        while (it.next() != java.text.BreakIterator.DONE) n++
        return n
    }

    private fun assertWellFormed(s: String) {
        // Never a lone surrogate: a cut that split a pair would leave one.
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (Character.isHighSurrogate(c)) {
                assertTrue(s, i + 1 < s.length && Character.isLowSurrogate(s[i + 1]))
                i += 2
            } else {
                assertFalse(s, Character.isLowSurrogate(c))
                i++
            }
        }
    }

    @Test fun `a name is trimmed and its inner spaces collapse`() {
        assertEquals("Bunker", PlaceDisplay.sanitiseName("Bunker"))
        assertEquals("Bunker", PlaceDisplay.sanitiseName("   Bunker  "))
        assertEquals("My old cabin", PlaceDisplay.sanitiseName(" My   old \u00A0 cabin "))
        assertEquals("Home, sweet home", PlaceDisplay.sanitiseName("Home,  sweet home"))
    }

    @Test fun `a blank name, or none, is no name`() {
        for (raw in listOf(null, "", " ", "   ", "\n", "\t \n \r", "\u00A0", "\u200B")) {
            assertEquals(raw.toString(), "", PlaceDisplay.sanitiseName(raw))
        }
    }

    @Test fun `control characters and line breaks never stay in a name`() {
        assertEquals("Home", PlaceDisplay.sanitiseName("Home\u0000"))
        assertEquals("Home", PlaceDisplay.sanitiseName("\u0007Ho\u0000me\u001B"))
        assertEquals("Home base", PlaceDisplay.sanitiseName("Home\nbase"))
        assertEquals("Home base", PlaceDisplay.sanitiseName("Home\r\n\tbase"))
        assertEquals("Home base", PlaceDisplay.sanitiseName("Home\u2028base\u2029"))
        assertEquals("Home", PlaceDisplay.sanitiseName("Ho\u202Eme"))
        for (raw in listOf("a\nb", "a\u0085b", "\u2028a", "a\u0001")) {
            val clean = PlaceDisplay.sanitiseName(raw)
            assertTrue(clean, clean.none { Character.isISOControl(it) || it == '\u2028' || it == '\u2029' })
        }
    }

    @Test fun `a name is at most 20 characters`() {
        assertEquals(20, PlaceDisplay.MAX_NAME_LENGTH)
        val twenty = "abcdefghijklmnopqrst"
        assertEquals(twenty, PlaceDisplay.sanitiseName(twenty))
        assertEquals(twenty, PlaceDisplay.sanitiseName(twenty + "uvwxyz"))
        // The cut is trimmed again: no name ends in a space.
        assertEquals("abcdefghijklmnopqrs", PlaceDisplay.sanitiseName("abcdefghijklmnopqrs tuvw"))
        assertEquals(twenty, PlaceDisplay.limitNameInput(twenty + "uvwxyz"))
    }

    @Test fun `an emoji counts as one character and is never split`() {
        val house = "\uD83C\uDFE0" // a surrogate pair
        assertEquals(2, house.length)
        // Twenty emoji fit, the twenty-first does not, and no pair is cut in two.
        val twenty = house.repeat(20)
        assertEquals(twenty, PlaceDisplay.sanitiseName(twenty))
        assertEquals(twenty, PlaceDisplay.sanitiseName(twenty + house))
        assertEquals(twenty, PlaceDisplay.limitNameInput(twenty + house))
        assertEquals(20, graphemes(PlaceDisplay.sanitiseName(house.repeat(30))))
        // Mixed with letters: "Home " and then emoji up to the 20th character.
        val mixed = PlaceDisplay.sanitiseName("Home " + house.repeat(30))
        assertEquals(20, graphemes(mixed))
        assertTrue(mixed.startsWith("Home "))
        assertWellFormed(mixed)
        // A sequence with a joiner (a family, one character to a person) and one with a skin tone.
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
        val tone = "\uD83D\uDC4B\uD83C\uDFFD"
        val cut = PlaceDisplay.sanitiseName((family + tone).repeat(15))
        assertWellFormed(cut)
        assertTrue(cut, graphemes(cut) <= 20)
        // A letter and a combining accent are one character, and are not parted.
        val accented = "e\u0301".repeat(25)
        assertEquals(20, graphemes(PlaceDisplay.sanitiseName(accented)))
        assertWellFormed(PlaceDisplay.sanitiseName(accented))
        // Whatever the input, the name is short in UTF-16 units too.
        assertTrue(PlaceDisplay.sanitiseName("e" + "\u0301".repeat(500)).length <= 80)
    }

    @Test fun `a name is free text, even when it looks like coordinates or numbers`() {
        // Marcos, 2026-11-19: "i dont have a problem if the user wants to name the location exactly
        // as the coordinates, it's up to the user." Nothing is refused, hidden or dropped.
        val own = MoonPhase.formatCoordinates(59.9139, 10.7522)
        for (raw in listOf("24", "7-11", "05:30", "59.9139, 10.7522", "59,9139\u00B0", "45\u00B0", own,
            "Hut 59.9139", "Cabin, north", "Camp 7.5", "1,500 m", "Spot 0.12345678",
            "Cabin 2", "Home", "Bunker", "\uD83C\uDFE0", "Hytta", "Hjem", "\u5BB6", "\u0414\u043E\u043C", "A1", "Your coordinates")) {
            assertEquals(raw, raw, PlaceDisplay.sanitiseName(raw))
            assertEquals(raw, raw, PlaceDisplay.limitNameInput(raw))
        }
        // Only the usual cleaning applies: trimmed, spaces collapsed.
        assertEquals("59.9139, 10.7522", PlaceDisplay.sanitiseName("  59.9139,   10.7522 "))
    }

    @Test fun `no source of the app refuses or hides a name`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { dir -> sequenceOf("src/main/kotlin", "app/src/main/kotlin", "android/app/src/main/kotlin").map { File(dir, it) } }
            .firstOrNull { it.isDirectory } ?: error("main sources not found")
        val code = root.walkTopDown().filter { it.isFile && it.extension == "kt" }
            .flatMap { f -> f.readLines().filterNot { it.trimStart().let { l -> l.startsWith("*") || l.startsWith("/*") || l.startsWith("//") } }.asSequence() }
            .joinToString("\n")
        for (gone in listOf("nameNeedsLetter", "nameProblem", "holdsCoordinates", "NAME_NEEDS_LETTER", "NAME_HOLDS_COORDINATES",
            "Add a letter to the name", "Leave coordinates out of the name")) {
            assertFalse(gone, code.contains(gone))
        }
    }

    @Test fun `the field keeps spaces while the user types but drops control characters`() {
        assertEquals("Home ", PlaceDisplay.limitNameInput("Home "))
        assertEquals("My  cabin", PlaceDisplay.limitNameInput("My  cabin"))
        assertEquals("Home", PlaceDisplay.limitNameInput("Ho\nme\u0000"))
        assertEquals("", PlaceDisplay.limitNameInput(""))
    }

    @Test fun `only a place typed as coordinates has a name`() {
        val typed = MoonPhase.formatCoordinates(59.9139, 10.7522)
        assertEquals("Bunker", PlaceDisplay.typedNameOf(typed, " Bunker "))
        assertEquals("Bunker", PlaceDisplay.typedNameOf("59.9139, 10.7522", "Bunker"))
        assertEquals("", PlaceDisplay.typedNameOf(typed, null))
        assertEquals("", PlaceDisplay.typedNameOf("Oslo, Norway", "Bunker"))
        assertEquals("", PlaceDisplay.typedNameOf("Bergen", "Home"))
    }

    @Test fun `the app names a typed place by its name and a catalogue place by its label`() {
        val typed = MoonPhase.formatCoordinates(59.9139, 10.7522)
        assertEquals("Bunker", PlaceDisplay.appPlaceName(typed, "Bunker"))
        assertEquals("Home, sweet home", PlaceDisplay.appPlaceName(typed, "Home, sweet home"))
        // Without a name the app screen says "Your coordinates" (the numbers are on the line below).
        assertEquals("Your coordinates", PlaceDisplay.appPlaceName(typed, ""))
        assertEquals("Your coordinates", PlaceDisplay.appPlaceName(typed, null))
        // A name is shown as it was typed, even one that looks like numbers.
        assertEquals("24", PlaceDisplay.appPlaceName(typed, "24"))
        assertEquals("59.9139, 10.7522", PlaceDisplay.appPlaceName(typed, "59.9139, 10.7522"))
        assertEquals("Hut 59.9139", PlaceDisplay.appPlaceName("59.9139, 10.7522", "Hut 59.9139"))
        assertEquals("Cabin, north", PlaceDisplay.appPlaceName(typed, "Cabin, north"))
        assertEquals("Your coordinates", PlaceDisplay.appPlaceName("59.9139, 10.7522", ""))
        assertEquals("Bunker", PlaceDisplay.appPlaceName("59.9139, 10.7522", "Bunker"))
        assertEquals("Oslo, Norway", PlaceDisplay.appPlaceName("Oslo, Norway", "Bunker"))
    }

    @Test fun `an alarm names a typed place by its name, whole, and never shows numbers`() {
        for (place in typedLabels() + listOf("59.9139, 10.7522", "Your coordinates")) {
            assertEquals(place, "Bunker", PlaceDisplay.placeName(place, "Bunker"))
            assertEquals(place, "Home, sweet home", PlaceDisplay.placeName(place, "  Home,  sweet home "))
            assertEquals(place, "Your coordinates", PlaceDisplay.placeName(place, ""))
            assertEquals(place, "Your coordinates", PlaceDisplay.placeName(place))
            // A name is shown as typed, whatever it looks like.
            for (name in listOf("24", "59.9139, 10.7522", "Hut 59.9139", "Cabin, north")) {
                assertEquals(place, name, PlaceDisplay.placeName(place, name))
            }
        }
        // A catalogue place is unchanged whatever name is saved.
        assertEquals("Oslo, Norway", PlaceDisplay.placeName("Oslo, Norway", "Bunker"))
    }
}
