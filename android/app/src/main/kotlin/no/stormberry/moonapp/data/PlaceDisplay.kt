package no.stormberry.moonapp.data

/**
 * How a place is named wherever someone other than its owner can see it: on the home screen
 * widgets, and in the alarm rule list, the alarm notifications and the ring screen, which show on
 * the lock screen and in screenshots (2.0.0, W3).
 *
 * A place the user typed as coordinates has the app's own coordinate label as its name,
 * "59.9139°, 10.7522°" (see [no.stormberry.moonapp.lunar.MoonPhase.formatCoordinates]), perhaps a
 * home position. Those numbers are never printed there: the place is called [YOUR_COORDINATES]
 * instead. A catalogue place keeps its name; the widgets then shorten it to the city
 * ([no.stormberry.moonapp.widget.WidgetText.placeName]), the alarms do not.
 *
 * Pure, so the tests can check it without a device. It is in `data`, not in `alarm`, because the
 * Google Play kit refuses any class from `no/stormberry/moonapp/alarm/` and the widgets use it in
 * both editions.
 */
object PlaceDisplay {

    /** The name given to a place typed as coordinates. */
    const val YOUR_COORDINATES = "Your coordinates"

    /**
     * Whether [label] is the app's own coordinate label. That label is written in the phone's
     * language at the time the place was typed, so its digits, decimal sign and minus sign vary:
     * "59,9139°" in Norwegian, Arabic-Indic digits and the Arabic decimal sign in Arabic,
     * Devanagari digits in Marathi. What never varies is the degree sign, which no catalogue name
     * has, and the absence of any letter.
     */
    fun isCoordinateLabel(label: String): Boolean = '°' in label && label.none { it.isLetter() }

    /**
     * Whether [place], an alarm's stored place name, is a place typed as coordinates. Besides
     * [isCoordinateLabel] this knows the label of 1.0.0, "59.9139, 10.7522", which had no degree
     * signs (1.0.1 added them); a rule saved by 1.0.0 still holds it if its place was never
     * changed. No catalogue name is without a letter, so a place name with digits and no letter is
     * typed coordinates. Only for place names: an alarm's own name such as "05:30" is no place.
     */
    fun isTypedPlace(place: String): Boolean =
        isCoordinateLabel(place) || (place.any { it.isDigit() } && place.none { it.isLetter() })

    /**
     * [label] as anyone may see it: [YOUR_COORDINATES] when it is the app's coordinate label,
     * otherwise [label] unchanged. Used for an alarm's name, which the user may have typed.
     */
    fun name(label: String): String = if (isCoordinateLabel(label.trim())) YOUR_COORDINATES else label

    /**
     * An alarm's place as anyone may see it: [YOUR_COORDINATES] for a place typed as coordinates
     * ([isTypedPlace]), otherwise the place's full name unchanged.
     */
    fun placeName(place: String): String = if (isTypedPlace(place.trim())) YOUR_COORDINATES else place
}
