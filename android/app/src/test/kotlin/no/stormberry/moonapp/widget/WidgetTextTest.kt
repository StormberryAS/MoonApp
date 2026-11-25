package no.stormberry.moonapp.widget

import no.stormberry.moonapp.cities.CityTable
import no.stormberry.moonapp.lunar.LunarDayKind
import no.stormberry.moonapp.lunar.MoonPhase
import no.stormberry.moonapp.lunar.MoonPhase.PrincipalPhase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** The widgets' words and formats (1.0.8), exactly, and the house style they keep. */
class WidgetTextTest {

    private var saved: Locale = Locale.getDefault()

    /** The phone's language must not reach the widget's dates (D4): run as a Norwegian phone. */
    @Before fun norwegianPhone() { saved = Locale.getDefault(); Locale.setDefault(Locale.forLanguageTag("nb-NO")) }
    @After fun restore() { Locale.setDefault(saved) }

    private val oslo = ZoneId.of("Europe/Oslo")
    private val today = LocalDate.parse("2026-10-30")

    private fun state(
        kind: LunarDayKind = LunarDayKind.NORMAL,
        rise: Instant? = Instant.parse("2026-10-30T17:42:00Z"),
        transit: Instant? = Instant.parse("2026-10-31T00:10:00Z"),
        set: Instant? = Instant.parse("2026-10-31T07:55:00Z"),
        zoneDiffers: Boolean = false,
    ) = WidgetState(
        placeLabel = "Bergen", zone = oslo, zoneDiffers = zoneDiffers, today = today,
        fraction = 0.78, phase = 0.36, percent = 78, phaseName = "Waxing Gibbous", litOnRight = true,
        dayKind = kind, rise = rise, transit = transit, set = set,
        phases = listOf(
            MoonPhase.PhaseEvent(PrincipalPhase.FULL, LocalDate.parse("2026-11-05"), Instant.parse("2026-11-05T13:00:00Z")),
            MoonPhase.PhaseEvent(PrincipalPhase.LAST_QUARTER, LocalDate.parse("2026-11-12"), Instant.parse("2026-11-12T13:00:00Z")),
            MoonPhase.PhaseEvent(PrincipalPhase.NEW, LocalDate.parse("2026-11-20"), Instant.parse("2026-11-20T13:00:00Z")),
            MoonPhase.PhaseEvent(PrincipalPhase.FIRST_QUARTER, LocalDate.parse("2026-11-27"), Instant.parse("2026-11-27T13:00:00Z")),
        ),
    )

    @Test fun `the widgets name a catalogue place by its city only`() {
        assertEquals("Oslo", WidgetText.placeName("Oslo, Norway"))
        assertEquals("Tromsø", WidgetText.placeName("Tromsø, Norway"))
        assertEquals("Portland", WidgetText.placeName("Portland, Oregon, United States"))
        assertEquals("Bergen", WidgetText.placeName("Bergen"))
        assertEquals("Oslo", WidgetText.placeName("  Oslo ,  Norway  "))
        assertEquals("Oslo", WidgetText.placeName("  Oslo  "))
        // Nothing before the comma: the label is kept rather than shown empty.
        assertEquals(", Norway", WidgetText.placeName(", Norway"))
    }

    @Test fun `a place typed as coordinates is never shown as numbers`() {
        for (label in listOf(
            "59.9139°, 10.7522°", "-33.8688°, 151.2093°", "59,9139°, 10,7522°", " 0.0000°, -0.1000° ",
            "\u221233.8688°, 151.2093°",
        )) {
            assertEquals(label, "Your coordinates", WidgetText.placeName(label))
        }
        // The label is written in the phone's language when the place is typed, so its digits,
        // decimal sign and minus sign follow that language: none of them may reach the widget.
        for (tag in listOf("ar-EG", "fa", "mr", "bn", "my", "nb-NO", "en-GB")) {
            val label = "%.4f°, %.4f°".format(Locale.forLanguageTag(tag), -59.9139, 10.7522)
            assertEquals("$tag $label", "Your coordinates", WidgetText.placeName(label))
        }
        assertTrue(
            "the Arabic label must exercise non-ASCII digits",
            "%.4f°".format(Locale.forLanguageTag("ar-EG"), 59.9139).none { it in '0'..'9' },
        )
        assertEquals("Your coordinates", WidgetText.placeName("Your coordinates"))
        // A city name with digits is not coordinates.
        assertEquals("Area 51", WidgetText.placeName("Area 51, Nevada"))
    }

    /**
     * MoonApp 1.0.0 wrote a typed place as "%.4f, %.4f", with no degree signs (1.0.1 added them),
     * so a place saved then and never changed still has that label. The widget uses the same
     * test as the alarms (PlaceDisplay.isTypedPlace) and must not show "59.9139" for it.
     */
    @Test fun `a place saved by 1_0_0 without degree signs is shown as your coordinates`() {
        for (label in listOf("59.9139, 10.7522", "-33.8688, 151.2093", "59,9139, 10,7522", " 0.0000, -0.1000 ")) {
            assertEquals(label, "Your coordinates", WidgetText.placeName(label))
        }
        val now = Instant.parse("2026-10-30T12:00:00Z")
        val old = WidgetModel.build(now, "59.9139, 10.7522", 59.9139, 10.7522, "Europe/Oslo", oslo)
        assertEquals("Your coordinates", old.placeLabel)
        assertFalse(WidgetText.describeLarge(old).contains("59.9"))
        // Names with a letter are places, whatever digits they hold.
        assertEquals("Area 51", WidgetText.placeName("Area 51, Nevada"))
        assertEquals("Oslo", WidgetText.placeName("Oslo, Norway"))
    }

    @Test fun `every catalogue place keeps a name and is never taken for coordinates`() {
        val tsv = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "data/cities.tsv") }
            .firstOrNull { it.isFile }
            ?: error("data/cities.tsv not found; the copyCityData task keeps it in sync")
        val cities = tsv.reader().use { CityTable.parse(it) }.cities
        assertTrue(cities.size > 20000)
        for (c in cities) {
            // The label the city picker stores for a catalogue place.
            val name = WidgetText.placeName("${c.name}, ${c.country}")
            assertEquals(c.name, c.name.substringBefore(',').trim(), name)
            assertTrue(c.name, name.isNotEmpty() && name != WidgetText.YOUR_COORDINATES)
        }
    }

    @Test fun `the state and the spoken description carry the city only`() {
        val now = Instant.parse("2026-10-30T12:00:00Z")
        val city = WidgetModel.build(now, "Oslo, Norway", 59.9139, 10.7522, "Europe/Oslo", oslo)
        assertEquals("Oslo", city.placeLabel)
        assertTrue(WidgetText.describeSmall(city).startsWith("Oslo: "))
        assertFalse(WidgetText.describeLarge(city).contains("Norway"))
        val typed = WidgetModel.build(now, "59.9139°, 10.7522°", 59.9139, 10.7522, "Europe/Oslo", oslo)
        assertEquals("Your coordinates", typed.placeLabel)
        assertTrue(WidgetText.describeMedium(typed).startsWith("Your coordinates: "))
        assertFalse(WidgetText.describeMedium(typed).contains("59"))
    }

    @Test fun `a place typed as coordinates with a name is shown by that name, whole`() {
        val typed = "59.9139°, 10.7522°"
        // The name, whole: no cut at a comma, not shortened to a city, nothing added.
        assertEquals("Bunker", WidgetText.placeName(typed, "Bunker"))
        assertEquals("Home, sweet home", WidgetText.placeName(typed, "Home, sweet home"))
        assertEquals("Cabin 2, north", WidgetText.placeName(typed, "  Cabin   2, north "))
        assertEquals("Oslo, Norway", WidgetText.placeName(typed, "Oslo, Norway"))
        // No name or a blank name: "Your coordinates", never the numbers.
        for (name in listOf("", "   ", "\n\t")) {
            assertEquals(name, "Your coordinates", WidgetText.placeName(typed, name))
        }
        // A name is free text (Marcos, 2026-11-19): one that looks like numbers or coordinates is
        // shown as it was typed.
        for (name in listOf("24", "59.9139, 10.7522", "Hut 59.9139", "Cabin, north", "59.9139\u00B0")) {
            assertEquals(name, name, WidgetText.placeName(typed, name))
            assertEquals(name, name, WidgetText.placeName("59.9139, 10.7522", name))
        }
        // The label of 1.0.0 (no degree signs) takes the name too.
        assertEquals("Bunker", WidgetText.placeName("59.9139, 10.7522", "Bunker"))
        // A catalogue place has no name of its own: a name is ignored and the city is shown.
        assertEquals("Oslo", WidgetText.placeName("Oslo, Norway", "Bunker"))
        assertEquals("Portland", WidgetText.placeName("Portland, Oregon, United States", "Home"))
    }

    @Test fun `the state and the spoken description carry the name of a named place`() {
        val now = Instant.parse("2026-10-30T12:00:00Z")
        val named = WidgetModel.build(now, "59.9139°, 10.7522°", 59.9139, 10.7522, "Europe/Oslo", oslo, "Home, sweet home")
        assertEquals("Home, sweet home", named.placeLabel)
        assertTrue(WidgetText.describeSmall(named).startsWith("Home, sweet home: "))
        assertTrue(WidgetText.describeMedium(named).startsWith("Home, sweet home: "))
        assertTrue(WidgetText.describeLarge(named).startsWith("Home, sweet home: "))
        for (text in listOf(WidgetText.describeLarge(named), named.placeLabel)) {
            assertFalse(text, '°' in text || text.contains("59.9") || text.contains("10.75"))
        }
        val unnamed = WidgetModel.build(now, "59.9139°, 10.7522°", 59.9139, 10.7522, "Europe/Oslo", oslo, "")
        assertEquals("Your coordinates", unnamed.placeLabel)
        assertTrue(WidgetText.describeMedium(unnamed).startsWith("Your coordinates: "))
        // A name that looks like numbers is spoken and shown as typed, in every size.
        for (name in listOf("24", "59.9139, 10.7522", "Hut 59.9139", "Cabin, north")) {
            val s = WidgetModel.build(now, "59.9139\u00B0, 10.7522\u00B0", 59.9139, 10.7522, "Europe/Oslo", oslo, name)
            assertEquals(name, s.placeLabel)
            assertTrue(WidgetText.describeSmall(s).startsWith("$name: "))
            assertTrue(WidgetText.describeMedium(s).startsWith("$name: "))
            assertTrue(WidgetText.describeLarge(s).startsWith("$name: "))
        }
        // A catalogue place is unchanged, and a leftover name does not reach it.
        val city = WidgetModel.build(now, "Oslo, Norway", 59.9139, 10.7522, "Europe/Oslo", oslo, "Bunker")
        assertEquals("Oslo", city.placeLabel)
    }

    @Test fun `percent at both ends`() {
        assertEquals("0%", WidgetText.percent(0))
        assertEquals("78%", WidgetText.percent(78))
        assertEquals("100%", WidgetText.percent(100))
    }

    @Test fun `times in the place's zone, an en dash when there is none`() {
        assertEquals("18:42", WidgetText.time(Instant.parse("2026-10-30T17:42:00Z"), oslo))
        assertEquals("02:42", WidgetText.time(Instant.parse("2026-10-30T17:42:00Z"), ZoneId.of("Asia/Tokyo")))
        assertEquals("–", WidgetText.time(null, oslo))
    }

    @Test fun `dates in British English whatever the phone's language`() {
        assertEquals("Thu 12 Nov", WidgetText.shortDate(LocalDate.parse("2026-11-12")))
        assertEquals("Thursday 12 November", WidgetText.longDate(LocalDate.parse("2026-11-12")))
        assertEquals("Today", WidgetText.phaseDate(today, today))
        assertEquals("Fri 20 Nov", WidgetText.phaseDate(LocalDate.parse("2026-11-20"), today))
        assertEquals("Fri 30 Oct", WidgetText.wideHeaderDate(state()))
        assertEquals("Fri 30 Oct · Europe/Oslo", WidgetText.wideHeaderDate(state(zoneDiffers = true)))
        assertEquals("Times shown in Europe/Oslo.", WidgetText.zoneNote(oslo))
        // The compact arrangement: no weekday.
        assertEquals("12 Nov", WidgetText.compactPhaseDate(LocalDate.parse("2026-11-12"), today))
        assertEquals("1 Dec", WidgetText.compactPhaseDate(LocalDate.parse("2026-12-01"), today))
        assertEquals("Today", WidgetText.compactPhaseDate(today, today))
    }

    /** A day the moon stays below the horizon shows no time, so no zone either (emulator check). */
    @Test fun `no zone note on a day without times`() {
        val down = state(kind = LunarDayKind.ALWAYS_DOWN, rise = null, transit = null, set = null, zoneDiffers = true)
        assertFalse(WidgetText.showsZoneNote(down))
        assertEquals("Fri 30 Oct", WidgetText.wideHeaderDate(down))
        assertEquals(
            "Bergen: Waxing Gibbous, 78% lit. The moon stays below the horizon all day. " +
                "Next full moon Thursday 5 November. Next last quarter Thursday 12 November. " +
                "Next new moon Friday 20 November. Next first quarter Friday 27 November.",
            WidgetText.describeLarge(down),
        )
        // Always up has a transit, so the zone stays.
        val up = state(kind = LunarDayKind.ALWAYS_UP, rise = null, set = null, zoneDiffers = true)
        assertTrue(WidgetText.showsZoneNote(up))
        assertTrue(WidgetText.describeLarge(up).contains("Times shown in Europe/Oslo."))
        assertEquals("Fri 30 Oct · Europe/Oslo", WidgetText.wideHeaderDate(up))
        // Same zone as the phone: no note on the widget (the description still names it).
        assertFalse(WidgetText.showsZoneNote(state()))
        assertTrue(WidgetText.showsZoneNote(state(zoneDiffers = true)))
    }

    @Test fun `phase labels`() {
        assertEquals(
            listOf("New moon", "First quarter", "Full moon", "Last quarter"),
            PrincipalPhase.entries.map { WidgetText.phaseLabel(it) },
        )
    }

    @Test fun `content descriptions, word for word`() {
        assertEquals("Bergen: Waxing Gibbous, 78% lit.", WidgetText.describeSmall(state()))
        assertEquals(
            "Bergen: Waxing Gibbous, 78% lit. Moonrise 18:42. Transit 01:10. Moonset 08:55.",
            WidgetText.describeMedium(state()),
        )
        assertEquals(
            "Bergen: Waxing Gibbous, 78% lit. No moonrise today. No transit today. No moonset today.",
            WidgetText.describeMedium(state(rise = null, transit = null, set = null)),
        )
        assertEquals(
            "Bergen: Waxing Gibbous, 78% lit. The moon is above the horizon all day. Transit 01:10.",
            WidgetText.describeMedium(state(kind = LunarDayKind.ALWAYS_UP, rise = null, set = null)),
        )
        assertEquals(
            "Bergen: Waxing Gibbous, 78% lit. The moon is above the horizon all day. No transit today.",
            WidgetText.describeMedium(state(kind = LunarDayKind.ALWAYS_UP, rise = null, transit = null, set = null)),
        )
        assertEquals(
            "Bergen: Waxing Gibbous, 78% lit. The moon stays below the horizon all day.",
            WidgetText.describeMedium(state(kind = LunarDayKind.ALWAYS_DOWN, rise = null, transit = null, set = null)),
        )
        assertEquals(
            "Bergen: Waxing Gibbous, 78% lit. Moonrise 18:42. Transit 01:10. Moonset 08:55. " +
                "Times shown in Europe/Oslo. Next full moon Thursday 5 November. Next last quarter Thursday 12 November. " +
                "Next new moon Friday 20 November. Next first quarter Friday 27 November.",
            WidgetText.describeLarge(state()),
        )
        assertEquals(
            "Next full moon today.",
            WidgetText.describePhase(MoonPhase.PhaseEvent(PrincipalPhase.FULL, today, Instant.parse("2026-10-30T12:00:00Z")), today),
        )
    }

    /** The resource file in this module, found from the working directory Gradle gives the test. */
    private fun res(rel: String): File =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { sequenceOf(File(it, "app/src/main/res/$rel"), File(it, "android/app/src/main/res/$rel"), File(it, "src/main/res/$rel")) }
            .firstOrNull { it.exists() } ?: error("$rel not found above the working directory")

    @Test fun `no widget string carries an em dash or a double hyphen`() {
        val texts = WidgetText.ALL_FIXED + listOf(
            WidgetText.describeLarge(state()),
            WidgetText.describeMedium(state(kind = LunarDayKind.ALWAYS_UP, rise = null, set = null)),
            WidgetText.describeMedium(state(kind = LunarDayKind.ALWAYS_DOWN)),
            WidgetText.describeMedium(state(rise = null, transit = null, set = null)),
        )
        val strings = Regex("<string name=\"widget_[^\"]*\">([^<]*)</string>").findAll(res("values/strings.xml").readText()).map { it.groupValues[1] }.toList()
        assertEquals("six widget picker strings and the placeholder hint", 7, strings.size)
        for (t in texts + strings) {
            assertFalse("em dash in: $t", t.contains('\u2014'))
            assertFalse("double hyphen in: $t", t.contains("--"))
        }
    }
}
