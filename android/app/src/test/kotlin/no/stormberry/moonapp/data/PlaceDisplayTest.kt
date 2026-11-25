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
}
