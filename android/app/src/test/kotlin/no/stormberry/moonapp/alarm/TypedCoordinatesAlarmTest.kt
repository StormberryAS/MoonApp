package no.stormberry.moonapp.alarm

import no.stormberry.moonapp.alarm.model.MoonAlarmRule
import no.stormberry.moonapp.data.PlaceDisplay
import no.stormberry.moonapp.lunar.LunarEvent
import no.stormberry.moonapp.lunar.MoonPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * 2.0.0, W3: a place typed as coordinates is never shown as numbers in an alarm, in the rule list,
 * the notifications or the ring screen, even for a rule saved by 1.0.8 that holds the numbers.
 */
class TypedCoordinatesAlarmTest {

    private val typed = MoonPhase.formatCoordinates(59.9139, 10.7522)

    private fun rule(city: String, label: String = "Moonrise alarm") = MoonAlarmRule(
        id = "r1", label = label, event = LunarEvent.MOONRISE, offsetMinutes = -15,
        cityName = city, latDeg = 59.9139, lonDeg = 10.7522,
    )

    private fun ringing(rule: MoonAlarmRule) = RingingAlarm(
        ruleId = rule.id, label = rule.displayLabel(), eventName = rule.event.displayName,
        cityName = rule.displayCityName(), vibrate = true, fireAtMillis = 1L, startedAtMillis = 1L,
    )

    private fun assertNoNumbers(text: String) {
        assertFalse(text, '°' in text)
        assertFalse(text, Regex("""\d\d?[.,٫]\d{4}""").containsMatchIn(text))
    }

    @Test fun `a rule saved with typed coordinates is shown as Your coordinates`() {
        val r = rule(typed)
        assertEquals("Your coordinates", r.displayCityName())
        assertEquals("Moonrise alarm", r.displayLabel())
    }

    @Test fun `a rule whose name is the coordinates is shown as Your coordinates`() {
        assertEquals("Your coordinates", rule("Oslo, Norway", label = typed).displayLabel())
    }

    @Test fun `a catalogue place keeps its full name in an alarm`() {
        val r = rule("Oslo, Norway")
        assertEquals("Oslo, Norway", r.displayCityName())
        assertEquals("Oslo, Norway", AlarmTexts.text(ringing(r)).substringAfter("Location: ").substringBefore(". Tap"))
    }

    @Test fun `the notifications never carry the numbers, in any language of the label`() {
        val labels = listOf(typed, "59,9139°, 10,7522°") +
            listOf("ar-EG", "mr", "fa", "bn").map { "%.4f°, %.4f°".format(Locale.forLanguageTag(it), 59.9139, 10.7522) }
        for (city in labels) {
            // Straight from a rule or a fire intent that holds the numbers: the texts still hide them.
            // AlarmService.alarmFor turns the stored place into words once: PlaceDisplay.placeName.
            val raw = RingingAlarm("r1", city, "Moonrise", PlaceDisplay.placeName(city), true, 1L, 1L)
            assertEquals("Your coordinates (Moonrise)", AlarmTexts.title(raw))
            assertEquals("Location: Your coordinates. Tap to dismiss.", AlarmTexts.text(raw))
            assertNoNumbers(AlarmTexts.title(raw))
            assertNoNumbers(AlarmTexts.text(raw))
            assertNoNumbers(AlarmTexts.title(ringing(rule(city))))
            assertNoNumbers(AlarmTexts.text(ringing(rule(city, label = city))))
        }
    }

    @Test fun `a rule saved by 1_0_0 for a typed place is shown as Your coordinates`() {
        // 1.0.0 wrote a typed place without degree signs, "59.9139, 10.7522".
        val arabic = "%.4f, %.4f".format(Locale.forLanguageTag("ar-EG"), 59.9139, 10.7522)
        for (city in listOf("59.9139, 10.7522", "59,9139, 10,7522", arabic)) {
            val r = rule(city)
            assertEquals("Your coordinates", r.displayCityName())
            assertEquals("Location: Your coordinates. Tap to dismiss.", AlarmTexts.text(ringing(r)))
            // Straight from a fire intent armed by an older version.
            val raw = RingingAlarm("r1", "Moonrise Alert", "Moonrise", PlaceDisplay.placeName(city), true, 1L, 1L)
            assertEquals("Location: Your coordinates. Tap to dismiss.", AlarmTexts.text(raw))
            assertEquals("Moonrise Alert (Moonrise)", AlarmTexts.title(raw))
        }
    }

    @Test fun `an alarm at a named place typed as coordinates shows the name, whole`() {
        // The rule stores "Your coordinates" (or the numbers of 1.0.8 or 1.0.0); the name of the
        // saved place is read when the rule is shown, so renaming the place renames it everywhere.
        for (city in listOf(typed, "59,9139°, 10,7522°", "59.9139, 10.7522", "Your coordinates")) {
            val r = rule(city)
            assertEquals("Bunker", r.displayCityName("Bunker"))
            assertEquals("Home, sweet home", r.displayCityName("Home, sweet home"))
            assertEquals("Your coordinates", r.displayCityName(""))
            assertEquals("Your coordinates", r.displayCityName("   "))
            // A name is free text (Marcos, 2026-11-19): shown as typed, whatever it looks like.
            assertEquals("24", r.displayCityName("24"))
            assertEquals("59.9139, 10.7522", r.displayCityName("59.9139, 10.7522"))
            assertEquals("Hut 59.9139", r.displayCityName("Hut 59.9139"))
            assertEquals("Cabin, north", r.displayCityName("Cabin, north"))
            assertEquals("Your coordinates", r.displayCityName())
        }
        // The same rule, renamed: no rule is rewritten.
        val r = rule("Your coordinates")
        assertEquals("Home", r.displayCityName("Home"))
        assertEquals("Cabin", r.displayCityName("Cabin"))
        // The texts that reach the lock screen: the name, never the numbers.
        val a = ringing(r).copy(cityName = r.displayCityName("Home, sweet home"))
        assertEquals("Location: Home, sweet home. Tap to dismiss.", AlarmTexts.text(a))
        assertEquals("Moonrise alarm (Moonrise)", AlarmTexts.title(a))
        assertNoNumbers(AlarmTexts.text(a))
        // The texts print the place as it is, with no second pass over a name.
        assertEquals("Location: Bunker. Tap to dismiss.", AlarmTexts.text(RingingAlarm("r1", "x", "Moonrise", "Bunker", true, 1L, 1L)))
    }

    @Test fun `a name that looks like numbers is shown as typed in the list, the editor, the notifications and the ring screen`() {
        for (name in listOf("24", "59.9139, 10.7522", "Hut 59.9139", "Cabin, north")) {
            for (stored in listOf(typed, "59.9139, 10.7522", "Your coordinates")) {
                val r = rule(stored)
                // The alarm list and the editor line.
                assertEquals(name, r.displayCityName(name))
                // What the ring builds from the stored place and the saved name (AlarmService.alarmFor),
                // printed by the notification and the ring screen as it is.
                val a = RingingAlarm("r1", "Moonrise alarm", "Moonrise", PlaceDisplay.placeName(stored, name), true, 1L, 1L)
                assertEquals(name, a.cityName)
                assertEquals("Location: $name. Tap to dismiss.", AlarmTexts.text(a))
            }
            // A typed place with no name is "Your coordinates", and a catalogue place is unchanged.
            assertEquals("Your coordinates", rule(typed).displayCityName(""))
            assertEquals("Oslo, Norway", rule("Oslo, Norway").displayCityName(name))
        }
    }

    @Test fun `a name that looks like coordinates survives every hop from the plan to the ring screen`() {
        // Marcos, 2026-11-19: a name is free text. The chain: the fire intent carries the stored
        // place (AndroidAlarmSink), the ring turns it into words once with the saved name
        // (AlarmService.alarmFor), and the service and ring screen intents carry those words on
        // (putAlarm, alarmFrom, RingActivity) without a second test. A second pass would turn
        // "24" or "59.9139, 10.7522" into "Your coordinates".
        for (name in listOf("24", "59.9139, 10.7522")) {
            val armed = rule("Your coordinates").displayCityName()
            val rung = PlaceDisplay.placeName(armed, name)
            assertEquals(name, rung)
            assertFalse(PlaceDisplay.YOUR_COORDINATES == rung)
            assertEquals("Location: $name. Tap to dismiss.", AlarmTexts.text(RingingAlarm("r1", "Moonrise alarm", "Moonrise", rung, true, 1L, 1L)))
        }
        val service = source("alarm/AlarmService.kt")
        val alarmFrom = service.substringAfter("fun alarmFrom(intent: Intent)").substringBefore("\n        }\n")
        assertFalse(alarmFrom, alarmFrom.contains("placeName") || alarmFrom.contains("alarmFor("))
        assertFalse(source("alarm/RingActivity.kt").contains("PlaceDisplay.placeName("))
        assertEquals(1, Regex("""PlaceDisplay\.placeName\(""").findAll(service).count())
    }

    @Test fun `a catalogue place keeps its full name in an alarm whatever the saved name is`() {
        val r = rule("Oslo, Norway")
        assertEquals("Oslo, Norway", r.displayCityName("Bunker"))
        assertEquals("Bergen", rule("Bergen").displayCityName("Home"))
    }

    @Test fun `an alarm label the user typed is not replaced by the place name`() {
        assertEquals("Wake me", rule("Your coordinates", label = "Wake me").displayLabel())
        assertEquals("Bunker", rule("Your coordinates", label = "Bunker").displayLabel())
    }

    @Test fun `the notification wording is unchanged for a catalogue place`() {
        val a = ringing(rule("Bergen, Norway"))
        assertEquals("Moonrise alarm (Moonrise)", AlarmTexts.title(a))
        assertEquals("Location: Bergen, Norway. Tap to dismiss.", AlarmTexts.text(a))
    }

    // The views and the services read a rule's label and place only through the helpers.
    private fun source(path: String): String {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "src/main/kotlin/no/stormberry/moonapp") }
            .firstOrNull { it.isDirectory }
            ?: generateSequence(File("").absoluteFile) { it.parentFile }
                .map { File(it, "app/src/main/kotlin/no/stormberry/moonapp") }
                .firstOrNull { it.isDirectory }
            ?: error("main sources not found")
        return File(root, path).readText()
    }

    @Test fun `no view or service reads the raw label or place of a rule`() {
        val shown = listOf(
            "ui/AlarmsScreen.kt", "alarm/AlarmService.kt", "alarm/RingActivity.kt", "alarm/AndroidAlarmSink.kt",
        )
        for (f in shown) {
            val text = source(f)
            assertFalse("$f reads rule.label", Regex("""\brule\.label\b""").containsMatchIn(text))
            assertFalse("$f reads rule.cityName", Regex("""\brule\.cityName\b""").containsMatchIn(text))
            assertFalse("$f reads planned.rule.label", "planned.rule.label" in text)
            assertFalse("$f reads planned.rule.cityName", "planned.rule.cityName" in text)
        }
        val notifications = source("alarm/AlarmService.kt")
        assertFalse(Regex("""setContent(Title|Text)\(\s*"[^"]*\$\{alarm\.""").containsMatchIn(notifications))
        assertTrue(notifications.contains("AlarmTexts.title(alarm)") && notifications.contains("AlarmTexts.text(alarm)"))
        assertTrue(source("alarm/RingActivity.kt").contains("PlaceDisplay.name("))
        // The ring screen prints the words it is given; it never runs the place test on them.
        assertFalse(source("alarm/RingActivity.kt").contains("PlaceDisplay.placeName("))
        // The place is turned into words once, when the ring is built from the intent; the texts and
        // the ring screen print it as it is, so a name is never run through the test for coordinates.
        assertTrue(notifications.contains("PlaceDisplay.placeName(intent.getStringExtra(EXTRA_CITY)"))
        assertFalse(notifications.contains("PlaceDisplay.placeName(alarm.cityName)"))
        assertTrue(notifications.contains("Location: \${alarm.cityName}."))
        assertTrue(source("alarm/RingActivity.kt").contains("val cityName = ringing?.cityName ?: intent.getStringExtra(\"CITY_NAME\") ?: \"Local\"\n"))
        // W5: the fire intent carries the stored place; the saved place's name is read when it rings.
        assertTrue(source("alarm/AndroidAlarmSink.kt").contains("planned.rule.displayCityName()"))
        assertFalse(source("alarm/AndroidAlarmSink.kt").contains("savedTypedName"))
        assertTrue(notifications.contains("typedName)"))
        assertTrue(source("alarm/AlarmFireReceiver.kt").contains("AlarmService.savedTypedName(context)"))
        assertTrue(source("ui/AlarmsScreen.kt").contains("rule.displayCityName(typedName)"))
        assertFalse(source("ui/AlarmsScreen.kt").contains("displayCityName()"))
        // A new rule and a moved rule never store the numbers.
        assertTrue(source("ui/AlarmsScreen.kt").contains("cityName = PlaceDisplay.placeName(defaultPlace.label)"))
        assertTrue(source("ui/App.kt").contains("cityName = PlaceDisplay.placeName(chosen.label)"))
    }
}
