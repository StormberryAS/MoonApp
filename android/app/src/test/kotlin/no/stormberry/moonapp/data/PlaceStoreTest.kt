package no.stormberry.moonapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The saved place (2.0.0, W5: the name of a place typed as coordinates). The preferences file is
 * stood in for by a map, so the encoding and the migration are checked on the JVM.
 */
class PlaceStoreTest {

    private val typed = "59.9139°, 10.7522°"

    /** A preferences file as a map: what [PlaceStore.encode] writes is what [PlaceStore.decode] reads. */
    private class FakePrefs(val values: MutableMap<String, Any?> = linkedMapOf()) : PlaceStore.RawPrefs {
        override fun string(key: String, default: String?): String? = if (key in values) values[key] as String? else default
        override fun long(key: String, default: Long): Long = if (key in values) values[key] as Long else default

        fun write(entries: Map<String, Any?>) {
            for ((k, v) in entries) if (v == null) values.remove(k) else values[k] = v
        }
    }

    private fun roundTrip(city: String, lat: Double, lon: Double, tz: String?, name: String?): PlaceStore.SavedLocation {
        val prefs = FakePrefs()
        prefs.write(PlaceStore.encode(city, lat, lon, tz, name))
        return PlaceStore.decode(prefs)
    }

    @Test fun `a named typed place survives a round trip`() {
        val saved = roundTrip(typed, 59.9139, 10.7522, "Europe/Oslo", "Bunker")
        assertEquals(typed, saved.city)
        assertEquals(59.9139, saved.lat, 0.0)
        assertEquals(10.7522, saved.lon, 0.0)
        assertEquals("Europe/Oslo", saved.tz)
        assertEquals("Bunker", saved.name)
    }

    @Test fun `a name with a comma stays whole and the label is untouched`() {
        val saved = roundTrip(typed, 59.9139, 10.7522, "Europe/Oslo", "Home, sweet home")
        assertEquals("Home, sweet home", saved.name)
        // The coordinate label is still the label, so the typed place is still known as one.
        assertEquals(typed, saved.city)
        assertTrue(PlaceDisplay.isTypedPlace(saved.city))
    }

    @Test fun `the name is cleaned when it is saved and again when it is read`() {
        assertEquals("Home base", roundTrip(typed, 1.0, 2.0, null, "  Home\n  base  ").name)
        assertEquals(20, roundTrip(typed, 1.0, 2.0, null, "abcdefghijklmnopqrstuvwxyz").name.length)
        // Something stored by a later or a broken version is cleaned on the way out.
        val prefs = FakePrefs()
        prefs.write(PlaceStore.encode(typed, 1.0, 2.0, null, "Home"))
        prefs.values["loc_name"] = "  Hy\u0000tte  \n"
        assertEquals("Hytte", PlaceStore.decode(prefs).name)
        prefs.values["loc_name"] = "x".repeat(500)
        assertEquals(20, PlaceStore.decode(prefs).name.length)
    }

    @Test fun `a name that looks like numbers is stored and read as typed`() {
        // Marcos, 2026-11-19: a name is free text, "it's up to the user".
        for (name in listOf("24", "59.9139, 10.7522", "Hut 59.9139", "Cabin, north")) {
            val saved = roundTrip(typed, 59.9139, 10.7522, "Europe/Oslo", name)
            assertEquals(name, saved.name)
            assertEquals(typed, saved.city)
            // A place saved by 1.0.0 (no degree signs) takes the name too.
            assertEquals(name, roundTrip("59.9139, 10.7522", 59.9139, 10.7522, null, name).name)
        }
    }

    @Test fun `a blank name stores no name`() {
        val prefs = FakePrefs()
        prefs.write(PlaceStore.encode(typed, 1.0, 2.0, "Europe/Oslo", "Bunker"))
        assertEquals("Bunker", PlaceStore.decode(prefs).name)
        // Removing the name takes the key away; the coordinates stay.
        prefs.write(PlaceStore.encode(typed, 1.0, 2.0, "Europe/Oslo", "  "))
        assertFalse("loc_name" in prefs.values)
        val saved = PlaceStore.decode(prefs)
        assertEquals("", saved.name)
        assertEquals(typed, saved.city)
        assertEquals(1.0, saved.lat, 0.0)
    }

    @Test fun `a catalogue place has no name, and choosing one drops the old name`() {
        val prefs = FakePrefs()
        prefs.write(PlaceStore.encode(typed, 1.0, 2.0, "Europe/Oslo", "Bunker"))
        prefs.write(PlaceStore.encode("Tromsø, Norway", 69.65, 18.96, "Europe/Oslo", "Bunker"))
        assertFalse("loc_name" in prefs.values)
        val saved = PlaceStore.decode(prefs)
        assertEquals("Tromsø, Norway", saved.city)
        assertEquals("", saved.name)
    }

    @Test fun `a place saved before 2_0_0 has no name key and reads as unnamed`() {
        // Exactly what 1.0.8 wrote: four keys, no name.
        val old = FakePrefs(
            linkedMapOf(
                "loc_city" to typed,
                "loc_lat" to java.lang.Double.doubleToRawLongBits(59.9139),
                "loc_lon" to java.lang.Double.doubleToRawLongBits(10.7522),
                "loc_tz" to "Europe/Oslo",
            ),
        )
        val saved = PlaceStore.decode(old)
        assertEquals(PlaceStore.SavedLocation(typed, 59.9139, 10.7522, "Europe/Oslo", ""), saved)
        // Nothing was converted or written.
        assertEquals(4, old.values.size)
        // A catalogue place of 1.0.8 is read as before.
        old.values["loc_city"] = "Oslo, Norway"
        assertEquals("", PlaceStore.decode(old).name)
        assertEquals("Oslo, Norway", PlaceStore.decode(old).city)
        // And a store with nothing in it is the default, Oslo.
        val empty = PlaceStore.decode(FakePrefs())
        assertEquals("Oslo", empty.city)
        assertEquals("", empty.name)
        assertNull(PlaceStore.encode("Oslo", 1.0, 2.0, null, "x")["loc_tz"])
    }

    @Test fun `a name stored beside a catalogue place is not read`() {
        val prefs = FakePrefs()
        prefs.write(PlaceStore.encode("Oslo, Norway", 59.9, 10.7, "Europe/Oslo", null))
        prefs.values["loc_name"] = "Bunker"
        assertEquals("", PlaceStore.decode(prefs).name)
    }

    @Test fun `the zone and the key set are as before, plus the name`() {
        val keys = PlaceStore.encode(typed, 1.0, 2.0, "Europe/Oslo", "Bunker").keys
        assertEquals(setOf("loc_tz", "loc_city", "loc_lat", "loc_lon", "loc_name"), keys)
    }
}
