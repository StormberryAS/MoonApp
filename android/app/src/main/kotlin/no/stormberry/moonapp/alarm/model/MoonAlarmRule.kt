package no.stormberry.moonapp.alarm.model

import no.stormberry.moonapp.data.PlaceDisplay
import no.stormberry.moonapp.lunar.LunarEvent

/**
 * Data class defining a user's Lunar Alarm rule in MoonApp.
 *
 * For entry-level programmers:
 * A data class in Kotlin holds state without boilerplate getters/setters.
 * This class represents a single alarm configured by the user, such as:
 * "Wake me 30 minutes before Moonrise in Oslo".
 *
 * @param id Unique identifier string for the rule.
 * @param label Descriptive title for the alarm shown on screen.
 * @param event The target lunar astronomical event (e.g., Moonrise, Full Moon).
 * @param offsetMinutes Minutes offset relative to the event (-30 = 30 mins before, 0 = exact time).
 * @param cityName Name of the location selected for lunar calculations.
 * @param latDeg Latitude of the location in degrees.
 * @param lonDeg Longitude of the location in degrees.
 * @param enabled Whether the alarm is currently active or toggled off.
 * @param vibrate Whether to vibrate when the alarm fires.
 */
data class MoonAlarmRule(
    val id: String,
    val label: String,
    val event: LunarEvent,
    val offsetMinutes: Int = 0,
    val cityName: String = "Oslo",
    val latDeg: Double = 59.9139,
    val lonDeg: Double = 10.7522,
    val enabled: Boolean = true,
    val vibrate: Boolean = true
) {
    /**
     * The rule's name as anyone may see it (2.0.0, W3): [PlaceDisplay.YOUR_COORDINATES] if the
     * name is the app's coordinate label, else the name. The stored rule is not rewritten.
     *
     * A generated name follows the rule's own event ([AlarmNames.forEvent], Round 8, M3): a rule
     * of the New Moon Night that 1.0.8 saved as "Moonrise alarm" is shown as "New moon alarm".
     */
    fun displayLabel(): String = PlaceDisplay.name(AlarmNames.forEvent(label, event))

    /**
     * The rule's place as anyone may see it (2.0.0, W3): [PlaceDisplay.YOUR_COORDINATES] for a
     * place typed as coordinates, never the numbers, else the place's full name. Rules saved by
     * 1.0.8 and earlier hold the numbers (1.0.0 wrote them without degree signs), so this is
     * applied wherever a rule is shown.
     *
     * [typedName] is the user's own name for the saved place when it is typed as coordinates
     * (2.0.0, W5, [no.stormberry.moonapp.data.PlaceStore.typedName]): a rule at such a place shows
     * that name, whole, else "Your coordinates". The rule stores no name, so renaming the place
     * renames it in every alarm.
     */
    fun displayCityName(typedName: String = ""): String = PlaceDisplay.placeName(cityName, typedName)
}
