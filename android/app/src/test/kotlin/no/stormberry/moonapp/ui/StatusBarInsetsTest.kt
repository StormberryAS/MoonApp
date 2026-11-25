package no.stormberry.moonapp.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round 8, M5. Text must never sit behind the status bar. The cause was the window panning up when
 * the keyboard opened (no soft-input mode set); the fix is a source property, so it is pinned here.
 * No emulator or device was used for this round, so the effect itself is not tested.
 */
class StatusBarInsetsTest {

    private fun main(): String {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { dir ->
                sequenceOf("src/main/kotlin/no/stormberry/moonapp", "app/src/main/kotlin/no/stormberry/moonapp",
                    "android/app/src/main/kotlin/no/stormberry/moonapp").map { File(dir, it) }
            }
            .firstOrNull { it.isDirectory } ?: error("main sources not found")
        return File(root, "MainActivity.kt").readText()
    }

    @Test fun `the keyboard resizes the content and never pans the window`() {
        val text = main()
        assertTrue(text.contains("window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)"))
        assertTrue(text.contains(".imePadding()"))
    }

    @Test fun `the content is padded by the system bars before the keyboard`() {
        val text = main()
        val bars = text.indexOf(".windowInsetsPadding(WindowInsets.systemBars)")
        val consume = text.indexOf(".consumeWindowInsets(WindowInsets.systemBars)")
        val ime = text.indexOf(".imePadding()")
        assertTrue(bars in 0 until consume && consume < ime)
    }
}
