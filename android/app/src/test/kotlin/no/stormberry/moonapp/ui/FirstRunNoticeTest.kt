package no.stormberry.moonapp.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Google Play edition of 1.0.7 and 1.0.8 showed the first-run notice as version 1, without
 * the paragraph that an Android alarm is best effort. 2.0.0 gives Play the alarms, so a Play
 * user who updates must see the notice again before setting an alarm. Only fresh installs were
 * tested on the device, so this test is what stops the version from slipping back to 1.
 */
class FirstRunNoticeTest {

    private fun source(rel: String): String =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { sequenceOf(File(it, "app/$rel"), File(it, "android/app/$rel")) }
            .firstOrNull { it.exists() }
            ?.readText()
            ?: error("$rel not found above the working directory")

    @Test fun theNoticeIsVersionTwo() {
        assertEquals(2, FIRST_RUN_NOTICE_VERSION)
    }

    @Test fun anInstallThatAcceptedVersionOneSeesItAgain() {
        assertTrue("fresh install", shouldShowFirstRunNotice(0))
        assertTrue("an update from 1.0.7 or 1.0.8", shouldShowFirstRunNotice(1))
        assertFalse("already accepted", shouldShowFirstRunNotice(2))
        assertFalse("a newer notice was accepted", shouldShowFirstRunNotice(3))
    }

    @Test fun theNoticeCarriesTheAlarmParagraphInEveryEdition() {
        val notice = source("src/main/kotlin/no/stormberry/moonapp/ui/FirstRunNotice.kt")
        assertTrue("the alarm paragraph", notice.contains("\"An Android alarm is best effort."))
        // No edition switch is left that could hide it.
        assertFalse(notice.contains("BuildConfig"))
    }
}
