package no.stormberry.moonapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 8, M1 and M4. The rename dialog ("Name this place") must not let the card behind it show
 * through, and the picker's name field must be empty again once a place has been applied.
 *
 * The colour is checked as a value; the rest are source checks, like the other screens' tests
 * here, because no Compose UI test runs in this project.
 */
class PlaceDialogAndPickerTest {

    private fun source(path: String): String {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { dir ->
                sequenceOf("src/main/kotlin/no/stormberry/moonapp", "app/src/main/kotlin/no/stormberry/moonapp",
                    "android/app/src/main/kotlin/no/stormberry/moonapp").map { File(dir, it) }
            }
            .firstOrNull { it.isDirectory } ?: error("main sources not found")
        return File(root, path).readText()
    }

    @Test fun `the surface colour of a dialog is fully opaque`() {
        assertEquals(1f, Moon.Surface.alpha, 0f)
        // The card colour is the see-through one that the dialog used to have.
        assertTrue(Moon.Card.alpha < 1f)
    }

    @Test fun `the rename dialog takes the opaque surface colour as the first-run notice does`() {
        val times = source("ui/MoonTimesScreen.kt")
        val dialog = times.substringAfter("AlertDialog(").substringBefore("confirmButton")
        assertTrue(dialog.contains("containerColor = Moon.Surface"))
        assertTrue(!dialog.contains("containerColor = Moon.Card"))
        assertTrue(!dialog.contains("containerColor = Moon.CardHover"))
        val notice = source("ui/FirstRunNotice.kt")
        assertTrue(notice.substringAfter("AlertDialog(").contains("containerColor = Moon.Surface"))
    }

    @Test fun `the name field is cleared after a typed place and after a catalogue place`() {
        val picker = source("ui/CityPicker.kt")
        val typed = picker.substringAfter("MoonPhase.formatCoordinates(la, lo), la, lo, tz,")
        assertTrue("the name is cleared after the typed place is applied",
            typed.substringAfter("PlaceDisplay.sanitiseName(nameText)").contains("onNameTextChange(\"\")"))
        val catalogue = picker.substringAfter("for (c in matches)").substringBefore("if (table == null)")
        assertTrue(catalogue.contains("onNameTextChange(\"\")"))
    }

    @Test fun `the latitude and longitude fields are left as they were`() {
        val picker = source("ui/CityPicker.kt")
        assertTrue(!picker.contains("onLatTextChange(\"\")") && !picker.contains("onLonTextChange(\"\")"))
    }

    @Test fun `neither the picker field nor the rename dialog refuses a name`() {
        // Marcos, 2026-11-19: a name is free text, "it's up to the user".
        val picker = source("ui/CityPicker.kt")
        assertFalse(picker.contains("nameProblem") || picker.contains("NAME_NEEDS_LETTER"))
        val times = source("ui/MoonTimesScreen.kt")
        val dialog = times.substringAfter("if (renaming)").substringBefore("dismissButton")
        assertFalse(dialog.contains("nameProblem"))
        assertFalse("the Save button is always enabled", dialog.contains("enabled ="))
        assertTrue(dialog.contains("PlaceDisplay.sanitiseName(renameText)"))
        assertTrue(picker.contains("PlaceDisplay.sanitiseName(nameText)"))
    }
}
