package no.stormberry.moonapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2.0.0, M10. After a place is applied (a city or typed coordinates) the picker lets go of the
 * focus and hides the keyboard, so the keyboard does not open again when the app comes back to
 * the front. No Compose UI test runs in this project: the order of the two steps is a pure
 * function and the two apply points are source checks.
 *
 * Manual check (device or emulator): type two letters in the search field, tap a city; the
 * keyboard closes and the field shows no cursor. Leave the app and return; the keyboard stays
 * closed. Type coordinates and tap "Use these coordinates"; the same.
 */
class PickerFocusTest {

    private fun picker(): String {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { dir ->
                sequenceOf("src/main/kotlin/no/stormberry/moonapp", "app/src/main/kotlin/no/stormberry/moonapp",
                    "android/app/src/main/kotlin/no/stormberry/moonapp").map { File(dir, it) }
            }
            .firstOrNull { it.isDirectory } ?: error("main sources not found")
        return File(root, "ui/CityPicker.kt").readText()
    }

    private val oslo = ChosenPlace("Oslo, NO", 59.9139, 10.7522, "Europe/Oslo")

    @Test fun `the focus and keyboard are released once, before the place is handed on`() {
        val steps = mutableListOf<String>()
        applyChosenPlace(oslo, { steps += "release" }) { steps += "chosen:${it.label}" }
        assertEquals(listOf("release", "chosen:Oslo, NO"), steps)
    }

    @Test fun `the place is handed on unchanged`() {
        var got: ChosenPlace? = null
        applyChosenPlace(oslo, {}) { got = it }
        assertEquals(oslo, got)
    }

    @Test fun `the picker clears the focus and hides the keyboard`() {
        val text = picker()
        assertTrue(text.contains("LocalFocusManager.current"))
        assertTrue(text.contains("LocalSoftwareKeyboardController.current"))
        assertTrue(text.contains("focusManager.clearFocus()"))
        assertTrue(text.contains("keyboard?.hide()"))
    }

    @Test fun `both apply points go through applyChosenPlace and none calls onPlaceChosen directly`() {
        val text = picker()
        val body = text.substringAfter("fun CityPicker(")
        assertEquals("a city and typed coordinates", 2, Regex("""applyChosenPlace\(""").findAll(body).count())
        assertEquals(0, Regex("""\bonPlaceChosen\(""").findAll(body).count())
    }
}
