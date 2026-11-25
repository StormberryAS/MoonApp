package no.stormberry.moonapp.alarm.model

import no.stormberry.moonapp.lunar.LunarEvent

/**
 * The generated name of an alarm, and the rule that it follows the lunar event (Round 8, M3).
 *
 * A new alarm is named after its event ("Moonrise alarm"). Until 2.0.0 the editor filled that
 * name once, for Moonrise, and kept it when the event was changed, so a rule for the New Moon
 * Night was saved as "Moonrise alarm" and rang as "Moonrise alarm (Lunar Transit (Peak))".
 *
 * Now, while the name is still a generated one (the person has not typed in the field), it is the
 * generated name of the event chosen. A name the person typed is never changed. The place is not
 * part of a generated name: the card shows it on its own line.
 *
 * Rules saved by 1.0.8 and earlier hold the bug as stored text: a rule whose name is the generated
 * name of a DIFFERENT event than its own is shown with the generated name of its real event
 * ([forEvent]). The stored rule is not rewritten. The cost: a name the person typed that is
 * exactly the generated name of another event, "Moonrise alarm" on a New Moon rule, cannot be told
 * from the bug and is shown as the generated name of its event.
 *
 * Pure, so the tests can check it without a device.
 */
object AlarmNames {

    /** The generated name of an alarm for [event]. */
    fun defaultFor(event: LunarEvent): String = when (event) {
        LunarEvent.MOONRISE -> "Moonrise alarm"
        LunarEvent.MOONSET -> "Moonset alarm"
        LunarEvent.LUNAR_TRANSIT -> "Lunar transit alarm"
        LunarEvent.FULL_MOON -> "Full moon alarm"
        LunarEvent.NEW_MOON -> "New moon alarm"
    }

    /** Whether [label] is the generated name of some event (any one). */
    fun isGenerated(label: String): Boolean {
        val trimmed = label.trim()
        return LunarEvent.entries.any { defaultFor(it) == trimmed }
    }

    /**
     * [label] as it is shown for a rule of [event]: the generated name of [event] when [label] is
     * the generated name of any event, otherwise [label] unchanged.
     */
    fun forEvent(label: String, event: LunarEvent): String =
        if (isGenerated(label)) defaultFor(event) else label

    /** As [forEvent], for a caller that holds the event's display name ([LunarEvent.displayName]). */
    fun forEventName(label: String, eventName: String): String {
        val event = LunarEvent.entries.firstOrNull { it.displayName == eventName } ?: return label
        return forEvent(label, event)
    }

    /**
     * Whether the name of a rule already names its event, so that nothing needs to be added after
     * it (Round 9, M8): [label] is a generated name, which shows as the generated name of the
     * rule's own event ([forEvent]), and [eventName] is an event's display name. A name the person
     * typed does not name the event, and keeps the event in brackets after it.
     */
    fun namesEvent(label: String, eventName: String): Boolean =
        isGenerated(label) && LunarEvent.entries.any { it.displayName == eventName }

    /**
     * What the editor's name field holds. [typed] is what the person typed, or null while they have
     * not touched the field: then it is the generated name of [event], so it follows the event.
     */
    fun editorName(typed: String?, event: LunarEvent): String = typed ?: defaultFor(event)

    /**
     * What the editor starts with for a stored [rule]: null (follow the event) when its stored name
     * is a generated name, else the name as it is shown, which is the person's own.
     */
    fun editorStart(rule: MoonAlarmRule): String? =
        if (isGenerated(rule.label)) null else rule.displayLabel()
}
