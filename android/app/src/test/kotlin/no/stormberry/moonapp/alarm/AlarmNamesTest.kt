package no.stormberry.moonapp.alarm

import no.stormberry.moonapp.alarm.model.AlarmNames
import no.stormberry.moonapp.alarm.model.MoonAlarmRule
import no.stormberry.moonapp.lunar.LunarEvent
import no.stormberry.moonapp.lunar.MoonPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 8, M3. The generated name of an alarm follows the chosen event until the person types a
 * name; a name the person typed never changes; a rule saved by 1.0.8 with the generated name of
 * another event is shown with the generated name of its own.
 */
class AlarmNamesTest {

    private fun rule(label: String, event: LunarEvent) = MoonAlarmRule(
        id = "r1", label = label, event = event, cityName = "Your coordinates",
    )

    private fun ringing(rule: MoonAlarmRule) = RingingAlarm(
        ruleId = rule.id, label = rule.label, eventName = rule.event.displayName,
        cityName = rule.cityName, vibrate = true, fireAtMillis = 1L, startedAtMillis = 1L,
    )

    @Test fun `every event has its own generated name and Moonrise keeps the old one`() {
        val names = LunarEvent.entries.map { AlarmNames.defaultFor(it) }
        assertEquals(LunarEvent.entries.size, names.toSet().size)
        assertEquals("Moonrise alarm", AlarmNames.defaultFor(LunarEvent.MOONRISE))
        assertEquals("New moon alarm", AlarmNames.defaultFor(LunarEvent.NEW_MOON))
    }

    @Test fun `an untouched name field follows the event`() {
        for (e in LunarEvent.entries) assertEquals(AlarmNames.defaultFor(e), AlarmNames.editorName(null, e))
        // Rise, then the person picks Lunar Transit (Peak) and then New Moon Night.
        assertEquals("Lunar transit alarm", AlarmNames.editorName(null, LunarEvent.LUNAR_TRANSIT))
        assertEquals("New moon alarm", AlarmNames.editorName(null, LunarEvent.NEW_MOON))
    }

    @Test fun `a name the person typed never changes with the event`() {
        for (e in LunarEvent.entries) assertEquals("Wake me", AlarmNames.editorName("Wake me", e))
        // Cleared by the person: stays blank (the editor then saves the event's name).
        assertEquals("", AlarmNames.editorName("", LunarEvent.FULL_MOON))
    }

    @Test fun `a stored rule starts the editor following its event only when its name is generated`() {
        assertNull(AlarmNames.editorStart(rule("Moonrise alarm", LunarEvent.MOONRISE)))
        assertNull(AlarmNames.editorStart(rule("Moonrise alarm", LunarEvent.NEW_MOON)))
        assertEquals("Wake me", AlarmNames.editorStart(rule("Wake me", LunarEvent.NEW_MOON)))
        assertEquals("Your coordinates",
            AlarmNames.editorStart(rule(MoonPhase.formatCoordinates(59.9139, 10.7522), LunarEvent.MOONSET)))
    }

    @Test fun `a rule saved by 1_0_8 with the name of another event shows the name of its own`() {
        assertEquals("New moon alarm", rule("Moonrise alarm", LunarEvent.NEW_MOON).displayLabel())
        assertEquals("Lunar transit alarm", rule("Moonrise alarm", LunarEvent.LUNAR_TRANSIT).displayLabel())
        assertEquals("Moonrise alarm", rule("Moonrise alarm", LunarEvent.MOONRISE).displayLabel())
        // Any generated name, on any other event.
        assertEquals("Moonset alarm", rule("Full moon alarm", LunarEvent.MOONSET).displayLabel())
        // The stored rule is not rewritten.
        assertEquals("Moonrise alarm", rule("Moonrise alarm", LunarEvent.NEW_MOON).label)
    }

    @Test fun `a user-edited name is shown as it is`() {
        for (e in LunarEvent.entries) {
            assertEquals("Wake me", rule("Wake me", e).displayLabel())
            assertEquals("Moonrise", rule("Moonrise", e).displayLabel())
            assertEquals("Bunker", rule("Bunker", e).displayLabel())
        }
    }

    @Test fun `the notification title carries the name of the real event once`() {
        val bug = rule("Moonrise alarm", LunarEvent.LUNAR_TRANSIT)
        assertEquals("Lunar transit alarm", AlarmTexts.title(ringing(bug)))
        assertFalse(AlarmTexts.title(ringing(bug)).contains("Moonrise alarm"))
        val own = rule("Wake me", LunarEvent.LUNAR_TRANSIT)
        assertEquals("Wake me (Lunar Transit (Peak))", AlarmTexts.title(ringing(own)))
        // A generated name holds the event already, so no bracket follows it (Round 9, M8).
        val rise = rule("Moonrise alarm", LunarEvent.MOONRISE)
        assertEquals("Moonrise alarm", AlarmTexts.title(ringing(rise)))
    }

    @Test fun `a generated name stands alone in the title and a typed name keeps the event`() {
        for (e in LunarEvent.entries) {
            val generated = AlarmTexts.title(ringing(rule(AlarmNames.defaultFor(e), e)))
            assertEquals(AlarmNames.defaultFor(e), generated)
            assertFalse(generated, generated.contains("("))
            // The generated name of another event (a rule saved by 1.0.8) shows the real event's name, alone.
            val bug = AlarmTexts.title(ringing(rule("Moonrise alarm", e)))
            assertEquals(AlarmNames.defaultFor(e), bug)
            val typed = AlarmTexts.title(ringing(rule("Wake me", e)))
            assertEquals("Wake me (${e.displayName})", typed)
        }
        // The title that was cut in the collapsed shade.
        assertEquals("New moon alarm", AlarmTexts.title(ringing(rule("New moon alarm", LunarEvent.NEW_MOON))))
        assertFalse(AlarmTexts.title(ringing(rule("New moon alarm", LunarEvent.NEW_MOON))).contains("New Moon Night"))
    }

    @Test fun `namesEvent needs a generated name and an event it knows`() {
        assertTrue(AlarmNames.namesEvent("Full moon alarm", LunarEvent.FULL_MOON.displayName))
        assertTrue(AlarmNames.namesEvent(" Moonset alarm ", LunarEvent.NEW_MOON.displayName))
        assertFalse(AlarmNames.namesEvent("Bunker", LunarEvent.NEW_MOON.displayName))
        assertFalse(AlarmNames.namesEvent("Moonrise alarm", "Moon Event"))
    }

    @Test fun `forEventName leaves a name alone for an event name it does not know`() {
        assertEquals("Moonrise alarm", AlarmNames.forEventName("Moonrise alarm", "Moon Event"))
    }

    private fun source(path: String): String {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { dir ->
                sequenceOf("src/main/kotlin/no/stormberry/moonapp", "app/src/main/kotlin/no/stormberry/moonapp",
                    "android/app/src/main/kotlin/no/stormberry/moonapp").map { File(dir, it) }
            }
            .firstOrNull { it.isDirectory } ?: error("main sources not found")
        return File(root, path).readText()
    }

    @Test fun `the editor and the ring screen use the rule`() {
        val editor = source("ui/AlarmsScreen.kt")
        assertTrue(editor.contains("AlarmNames.editorName(typedLabel, event)"))
        assertTrue(editor.contains("AlarmNames.editorStart(rule)"))
        assertTrue(editor.contains("onValueChange = { typedLabel = it }"))
        assertFalse(editor.contains("\"Moonrise alarm\""))
        assertTrue(source("alarm/RingActivity.kt").contains("AlarmNames.forEventName("))
    }
}
