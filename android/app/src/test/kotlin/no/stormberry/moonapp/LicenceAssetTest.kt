package no.stormberry.moonapp

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The repository's LICENSE travels inside the APK and the Play bundle as assets/legal/LICENSE
 * (decision D20, Marcos, 2026-11-21). The BSD 2-Clause licence of SunCalc asks that a binary
 * carries its copyright lines and disclaimer, and a Play download never sees the repository.
 *
 * The copyLicence task in build.gradle.kts copies the file into the generated assets folder
 * before every build, and preBuild runs before this test is compiled, so the copy must exist
 * here and must be the repository file byte for byte.
 */
class LicenceAssetTest {

    private fun find(rel: String): File? =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { sequenceOf(File(it, rel), File(it, "android/$rel")) }
            .firstOrNull { it.isFile }

    @Test fun theApkCarriesTheRepositoryLicenceWithTheSunCalcDisclaimer() {
        val repo = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "LICENSE") }
            .firstOrNull { it.isFile && File(it.parentFile, "suncalc.js").isFile }
            ?: error("the repository's LICENSE was not found above the working directory")
        val asset = find("app/build/generated/assets/cities/legal/LICENSE")
            ?: error("assets/legal/LICENSE is missing: copyLicence must run before every build")

        assertArrayEquals(
            "assets/legal/LICENSE differs from the repository's LICENSE",
            repo.readBytes(),
            asset.readBytes(),
        )
        val text = asset.readText()
        assertTrue("the licence lacks the BSD disclaimer", text.contains("IN NO EVENT SHALL"))
        assertTrue("the licence lacks the SunCalc notice", text.contains("SunCalc"))

        val gradle = find("app/build.gradle.kts")!!.readLines().joinToString("\n") { it.substringBefore("//") }
        assertTrue("copyLicence must copy LICENSE", Regex("""include\("LICENSE"\)""").containsMatchIn(gradle))
        assertTrue("copyLicence must write to legal/", gradle.contains("""it.dir("legal")"""))
        assertTrue("preBuild must depend on copyLicence", Regex("""dependsOn\([^)]*copyLicence""").containsMatchIn(gradle))
    }
}
