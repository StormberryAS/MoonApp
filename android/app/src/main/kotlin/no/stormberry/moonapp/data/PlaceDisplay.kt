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
     * typed coordinates. Only for STORED place labels: never for the name a user gave a place (Round 9:
     * a name is free text), and never for an alarm's own name such as "05:30".
     */
    fun isTypedPlace(place: String): Boolean =
        isCoordinateLabel(place) || (place.any { it.isDigit() } && place.none { it.isLetter() })

    /**
     * [label] as anyone may see it: [YOUR_COORDINATES] when it is the app's coordinate label,
     * otherwise [label] unchanged. Used for an alarm's name, which the user may have typed.
     */
    fun name(label: String): String = if (isCoordinateLabel(label.trim())) YOUR_COORDINATES else label

    /**
     * An alarm's place as anyone may see it: for a place typed as coordinates ([isTypedPlace], or
     * [YOUR_COORDINATES] itself, which is what a rule stores since W3) the user's own name for it,
     * [typedName], when there is one (2.0.0, W5), else [YOUR_COORDINATES]; never the numbers.
     * Otherwise the place's full name unchanged.
     *
     * [typedName] is the name of the SAVED place ([typedNameOf]). Every rule sits at the saved
     * place (a change of place moves every stored rule, see `MoonApp` in ui/App.kt), so a rule at
     * a typed place takes the saved place's current name, and renaming the place renames the
     * place in every alarm without rewriting a rule. The name is cleaned again here, so a stored
     * value that was not cleaned cannot reach a lock screen as it is.
     */
    fun placeName(place: String, typedName: String = ""): String {
        val trimmed = place.trim()
        return if (isTypedPlace(trimmed) || trimmed == YOUR_COORDINATES) {
            sanitiseName(typedName).ifEmpty { YOUR_COORDINATES }
        } else {
            place
        }
    }

    // ------------------------------------------------------------------ the name of a typed place

    /** The longest name, in characters as a person counts them (2.0.0, W5). */
    const val MAX_NAME_LENGTH = 20

    /**
     * The most UTF-16 units a name may take, whatever it is made of. A person-perceived character
     * (an emoji with a skin tone, a letter with many accents) can be many units; without this a
     * pasted string of such characters would be a long name.
     */
    private const val MAX_NAME_UNITS = 80

    /**
     * What the user types for the name of a place typed as coordinates, kept to what the field may
     * hold while the user is still typing (2.0.0, W5): control characters are dropped and the
     * length is cut at [MAX_NAME_LENGTH] characters as a person counts them. Spaces are left as
     * they are, so a space between two words can be typed; [sanitiseName] cleans them on save.
     */
    fun limitNameInput(raw: String): String = cutName(stripUnwanted(raw, keepSpaceKinds = true))

    /**
     * The name to store and show (2.0.0, W5), or "" for no name. In this order: line breaks, tabs
     * and every kind of space become one space, other control characters and the invisible
     * direction overrides are dropped, runs of spaces collapse to one, the ends are trimmed, the
     * result is cut at [MAX_NAME_LENGTH] user-perceived characters (a surrogate pair, an emoji
     * sequence or a letter with its accents is never split), and the ends are trimmed again.
     * Nothing else is refused or changed: a name is free text, so "24", "59.9139, 10.7522" and
     * "Hut 59.9139" are names like any other (Marcos, 2026-11-19: "it's up to the user"). Whether a
     * place is "typed coordinates" is told by its stored label ([isTypedPlace] on the label), never
     * by the name, so no display rule ever runs a coordinate test on a name.
     */
    fun sanitiseName(raw: String?): String = if (raw == null) "" else cleaned(raw)

    private fun cleaned(raw: String): String =
        cutName(collapseSpaces(stripUnwanted(raw, keepSpaceKinds = false)).trim()).trim()

    /**
     * The name that belongs to a saved place: [name] cleaned, when [city] is a place typed as
     * coordinates, else "". A catalogue place has no name of its own.
     */
    fun typedNameOf(city: String, name: String?): String =
        if (isTypedPlace(city.trim())) sanitiseName(name) else ""

    /**
     * The place as the app's main screen names it (2.0.0, W5): a place typed as coordinates is the
     * user's own name for it, whole, or [YOUR_COORDINATES] when it has none; a catalogue place is
     * [city], its full label, as always. The coordinates are shown under it in numbers.
     */
    fun appPlaceName(city: String, name: String?): String =
        if (isTypedPlace(city.trim())) sanitiseName(name).ifEmpty { YOUR_COORDINATES } else city

    /**
     * The place as a widget names it: a place typed as coordinates is named [typedName] whole
     * (never cut at a comma, never shortened) or [YOUR_COORDINATES]; a catalogue place is cut to
     * its city by the caller.
     */
    fun widgetTypedName(typedName: String): String = sanitiseName(typedName).ifEmpty { YOUR_COORDINATES }

    private fun isSpaceKind(cp: Int): Boolean =
        Character.isWhitespace(cp) || Character.isSpaceChar(cp)

    private fun isUnwanted(cp: Int): Boolean {
        val type = Character.getType(cp)
        return type == Character.CONTROL.toInt() ||
            type == Character.LINE_SEPARATOR.toInt() ||
            type == Character.PARAGRAPH_SEPARATOR.toInt() ||
            type == Character.UNASSIGNED.toInt() ||
            type == Character.SURROGATE.toInt() ||
            // Bidirectional embeddings, overrides and isolates (they can turn a line round), and
            // the invisible marks that would make a name look empty. The joiners U+200C and U+200D
            // stay: emoji sequences and some scripts need them.
            cp in 0x202A..0x202E || cp in 0x2066..0x2069 || cp == 0x200B || cp == 0x200E ||
            cp == 0x200F || cp == 0x061C || cp == 0x2060 || cp == 0xFEFF
    }

    /**
     * Drops control characters and the like. With [keepSpaceKinds] false every space, tab and line
     * break becomes one plain space; with it true spaces are left as typed (a field must let the
     * user type a space) and tabs and line breaks, which are controls, go.
     */
    private fun stripUnwanted(raw: String, keepSpaceKinds: Boolean): String {
        val out = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val cp = raw.codePointAt(i)
            i += Character.charCount(cp)
            when {
                // A space, a tab or a line break is one plain space when the name is cleaned.
                !keepSpaceKinds && isSpaceKind(cp) -> out.append(' ')
                isUnwanted(cp) -> Unit
                else -> out.appendCodePoint(cp)
            }
        }
        return out.toString()
    }

    private fun collapseSpaces(s: String): String {
        val out = StringBuilder(s.length)
        var previousSpace = false
        for (ch in s) {
            if (ch == ' ') {
                if (!previousSpace) out.append(ch)
                previousSpace = true
            } else {
                out.append(ch)
                previousSpace = false
            }
        }
        return out.toString()
    }

    /**
     * [s] cut after at most [MAX_NAME_LENGTH] user-perceived characters, and at most
     * [MAX_NAME_UNITS] UTF-16 units, always at a character boundary of the platform's text
     * rules (on Android that is ICU's, which keeps an emoji sequence together).
     */
    private fun cutName(s: String): String {
        if (s.length <= MAX_NAME_LENGTH && s.none { Character.isHighSurrogate(it) }) return s
        val breaks = java.text.BreakIterator.getCharacterInstance(java.util.Locale.ROOT)
        breaks.setText(s)
        var end = 0
        var count = 0
        var next = breaks.next()
        while (next != java.text.BreakIterator.DONE && count < MAX_NAME_LENGTH && next <= MAX_NAME_UNITS) {
            end = next
            count++
            next = breaks.next()
        }
        return s.substring(0, end)
    }
}
