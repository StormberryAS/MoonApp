package no.stormberry.moonapp.data

import android.content.Context
import android.content.SharedPreferences

/**
 * The chosen place: the city's name, its coordinates and its IANA zone (1.0.8: moved here
 * unchanged from alarm/AlarmCapability).
 *
 * It moved because the home screen widgets read it too, in both editions. Kept in the alarm
 * package, the Google Play build (which has no alarms) carried the alarm class AlarmCapability in
 * its dex once the place had two readers, and the Play kit's bundle check refuses any class from
 * no/stormberry/moonapp/alarm/. The storage itself is exactly as before, so nothing a user saved
 * moves or is lost: the same preferences file, the same keys, the same device-protected store and
 * the same one-time move out of the old credential-encrypted location.
 *
 * Device-protected, not the default store, because the alarm receivers are directBootAware and
 * read the same file before the first unlock (see AlarmCapability). Device-protected storage is
 * still private to the app; it is readable before unlock, not readable by anything else.
 */
object PlaceStore {

    /** The file AlarmCapability keeps its rules in too. */
    private const val PREFS_NAME = "moonapp_alarms"
    private const val KEY_CITY = "loc_city"
    private const val KEY_LAT = "loc_lat"
    private const val KEY_LON = "loc_lon"
    private const val KEY_TZ = "loc_tz"

    /**
     * The user's own name for a place typed as coordinates ("Bunker", "Home"), 2.0.0, W5. A key of
     * its own: the city key keeps the coordinate label, which is how a typed place is told from a
     * catalogue place, and a comma in a name is never cut. A place saved before W5 has no such key,
     * which reads as no name; nothing is converted or rewritten. Only a typed place has a name: it
     * is read and written through [PlaceDisplay.typedNameOf].
     */
    private const val KEY_NAME = "loc_name"

    /**
     * The chosen location, which used to live only in a Compose `remember` and was therefore
     * reset to a hardcoded Oslo on every app start. An app whose whole purpose is
     * location-specific moon times must not forget where the user is. Fixed 2026-09-04.
     *
     * [name] is the user's name for a place typed as coordinates, already cleaned
     * ([PlaceDisplay.sanitiseName]), or "" (a catalogue place, an unnamed typed place, a place
     * saved before 2.0.0).
     */
    data class SavedLocation(
        val city: String,
        val lat: Double,
        val lon: Double,
        val tz: String?,
        val name: String = "",
    )

    /** What the preferences file offers, so the encoding below can be tested on the JVM. */
    internal interface RawPrefs {
        fun string(key: String, default: String?): String?
        fun long(key: String, default: Long): Long
    }

    private fun prefs(context: Context): SharedPreferences {
        val dp = context.createDeviceProtectedStorageContext()
        // One-time move for anyone who still has the file in the old location.
        dp.moveSharedPreferencesFrom(context, PREFS_NAME)
        return dp.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    internal fun decode(raw: RawPrefs): SavedLocation {
        val city = raw.string(KEY_CITY, "Oslo") ?: "Oslo"
        return SavedLocation(
            city,
            java.lang.Double.longBitsToDouble(raw.long(KEY_LAT, java.lang.Double.doubleToRawLongBits(59.9139))),
            java.lang.Double.longBitsToDouble(raw.long(KEY_LON, java.lang.Double.doubleToRawLongBits(10.7522))),
            raw.string(KEY_TZ, "Europe/Oslo"),
            PlaceDisplay.typedNameOf(city, raw.string(KEY_NAME, null)),
        )
    }

    /** The values to store, by key; a null value removes the key. */
    internal fun encode(city: String, lat: Double, lon: Double, tz: String?, name: String?): Map<String, Any?> =
        linkedMapOf(
            KEY_TZ to tz,
            KEY_CITY to city,
            KEY_LAT to java.lang.Double.doubleToRawLongBits(lat),
            KEY_LON to java.lang.Double.doubleToRawLongBits(lon),
            // A catalogue place, and a typed place without a name, store no name at all.
            KEY_NAME to PlaceDisplay.typedNameOf(city, name).ifEmpty { null },
        )

    fun loadLocation(context: Context): SavedLocation {
        val p = prefs(context)
        return decode(object : RawPrefs {
            override fun string(key: String, default: String?): String? = p.getString(key, default)
            override fun long(key: String, default: Long): Long = p.getLong(key, default)
        })
    }

    /**
     * The saved place's own name, "" when it has none or is a catalogue place: what an alarm shows
     * for a place typed as coordinates ([PlaceDisplay.placeName]). Read from the device-protected
     * store, so the alarm service and the ring screen can read it before the first unlock.
     */
    fun typedName(context: Context): String = loadLocation(context).name

    /**
     * commit(), not apply(): a process death between the return and the flush would lose the
     * place, and the widgets read it straight after this returns. [name] is kept only for a place
     * typed as coordinates, cleaned to [PlaceDisplay.MAX_NAME_LENGTH] characters.
     */
    fun saveLocation(context: Context, city: String, lat: Double, lon: Double, tz: String?, name: String = "") {
        val edit = prefs(context).edit()
        for ((key, value) in encode(city, lat, lon, tz, name)) {
            when (value) {
                null -> edit.remove(key)
                is String -> edit.putString(key, value)
                is Long -> edit.putLong(key, value)
            }
        }
        edit.commit()
    }
}
