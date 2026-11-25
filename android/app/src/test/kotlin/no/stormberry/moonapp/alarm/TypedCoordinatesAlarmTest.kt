package no.stormberry.moonapp.alarm

import no.stormberry.moonapp.alarm.model.MoonAlarmRule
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
            val raw = RingingAlarm("r1", city, "Moonrise", city, true, 1L, 1L)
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
            val raw = RingingAlarm("r1", "Moonrise Alert", "Moonrise", city, true, 1L, 1L)
            assertEquals("Location: Your coordinates. Tap to dismiss.", AlarmTexts.text(raw))
            assertEquals("Moonrise Alert (Moonrise)", AlarmTexts.title(raw))
        }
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
        assertTrue(source("alarm/RingActivity.kt").contains("PlaceDisplay.placeName("))
        assertTrue(notifications.contains("PlaceDisplay.placeName(alarm.cityName)"))
        assertTrue(notifications.contains("PlaceDisplay.placeName(intent.getStringExtra(EXTRA_CITY)"))
        // A new rule and a moved rule never store the numbers.
        assertTrue(source("ui/AlarmsScreen.kt").contains("cityName = PlaceDisplay.placeName(defaultPlace.label)"))
        assertTrue(source("ui/App.kt").contains("cityName = PlaceDisplay.placeName(chosen.label)"))
    }
}
