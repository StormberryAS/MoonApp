package no.stormberry.moonapp

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The repository's NOTICE travels inside the APK and the Play bundle as assets/legal/NOTICE
 * (decision D20, Marcos, 2026-11-21). The BSD 2-Clause licence of SunCalc asks that a binary
 * carries its copyright lines and disclaimer, and a Play download never sees the repository.
 * The notices moved out of LICENSE into NOTICE so that licence scanners detect the MIT licence.
 *
 * The copyNotice task in build.gradle.kts copies the file into the generated assets folder
 * before every build, and preBuild runs before this test is compiled, so the copy must exist
 * here and must be the repository file byte for byte.
 */
class LicenceAssetTest {

    private fun find(rel: String): File? =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { sequenceOf(File(it, rel), File(it, "android/$rel")) }
            .firstOrNull { it.isFile }

    @Test fun theApkCarriesTheRepositoryNoticeWithTheSunCalcDisclaimer() {
        val repo = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "NOTICE") }
            .firstOrNull { it.isFile && File(it.parentFile, "suncalc.js").isFile }
            ?: error("the repository's NOTICE was not found above the working directory")
        val asset = find("app/build/generated/assets/cities/legal/NOTICE")
            ?: error("assets/legal/NOTICE is missing: copyNotice must run before every build")

        assertArrayEquals(
            "assets/legal/NOTICE differs from the repository's NOTICE",
            repo.readBytes(),
            asset.readBytes(),
        )
        val text = asset.readText()
        assertTrue("NOTICE lacks the BSD disclaimer", text.contains("IN NO EVENT SHALL"))
        assertTrue("NOTICE lacks the SunCalc notice", text.contains("SunCalc"))

        val gradle = find("app/build.gradle.kts")!!.readLines().joinToString("\n") { it.substringBefore("//") }
        assertTrue("copyNotice must copy NOTICE", Regex("""include\("NOTICE"\)""").containsMatchIn(gradle))
        assertTrue("copyNotice must write to legal/", gradle.contains("""it.dir("legal")"""))
        assertTrue("preBuild must depend on copyNotice", Regex("""dependsOn\([^)]*copyNotice""").containsMatchIn(gradle))
    }
}
