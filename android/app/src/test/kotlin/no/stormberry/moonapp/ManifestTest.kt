package no.stormberry.moonapp

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * One manifest for both editions (2.0.0). Called PlayManifestTest from 1.0.7 to 1.0.8.
 *
 * 1.0.7 and 1.0.8 merged `src/play/AndroidManifest.xml` over the main manifest under
 * `-PplayBuild=true` to strip every alarm permission and component from the Google Play package.
 * 2.0.0 brings the alarms to Play (Marcos, 2026-10-30, full parity; the overlay deleted on
 * 2026-11-17), so the Zapstore APK and the Play bundle are built from the same manifest and the
 * same code, and differ only in the application ID, the signing and the versionCode. This test
 * keeps it so: no overlay, no edition switch in the build or in the code. It also pins what the
 * Play review forms describe (the alarm permissions, the systemExempted service) and the widget
 * rules of 1.0.8.
 *
 * It reads source files; tools/check-play-bundle.sh checks the merged manifest of a real bundle.
 */
class ManifestTest {

    private val androidNs = "http://schemas.android.com/apk/res/android"
    private val toolsNs = "http://schemas.android.com/tools"

    private fun find(rel: String): File? =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .flatMap { sequenceOf(File(it, "app/$rel"), File(it, "android/app/$rel")) }
            .firstOrNull { it.exists() }

    /** The app module directory (android/app). */
    private val appDir: File = find("src/main/AndroidManifest.xml")?.parentFile?.parentFile?.parentFile
        ?: error("src/main/AndroidManifest.xml not found above the working directory")

    private fun manifest(file: File): Element {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        return f.newDocumentBuilder().parse(file).documentElement
    }

    private val main = manifest(File(appDir, "src/main/AndroidManifest.xml"))

    private fun Element.kids(tag: String): List<Element> =
        (0 until childNodes.length).map { childNodes.item(it) }.filterIsInstance<Element>().filter { it.tagName == tag }

    private fun Element.name(): String = getAttributeNS(androidNs, "name")
    private fun Element.node(): String = getAttributeNS(toolsNs, "node")

    private val components = listOf("activity", "service", "receiver", "provider")

    private fun Element.application(): Element = kids("application").single()

    private fun mainPermissions(): List<String> =
        main.kids("uses-permission").filter { it.node() != "remove" }.map { it.name() }

    private fun mainComponent(name: String): Element =
        components.flatMap { main.application().kids(it) }.single { it.name() == name }

    // ---- One edition ------------------------------------------------------------------------

    @Test fun thereIsNoPlayManifestOverlay() {
        assertFalse("src/play/AndroidManifest.xml must not come back", File(appDir, "src/play/AndroidManifest.xml").exists())
        assertFalse("src/play must not come back", File(appDir, "src/play").exists())
        // Every manifest in the module: main, plus androidTest's (instrumentation only, never in the app).
        val manifests = File(appDir, "src").walkTopDown().filter { it.name == "AndroidManifest.xml" }
            .map { it.relativeTo(appDir).invariantSeparatorsPath }.toSet()
        assertEquals(setOf("src/main/AndroidManifest.xml", "src/androidTest/AndroidManifest.xml"), manifests)
    }

    @Test fun theBuildChangesOnlyTheIdTheSigningTheCodeTheGuardsAndTheName() {
        // The code only: the comments tell the history of the switch and may name it.
        val gradle = File(appDir, "build.gradle.kts").readLines().joinToString("\n") { it.substringBefore("//") }
        assertFalse("no manifest overlay is attached", gradle.contains("manifest.srcFile"))
        assertFalse("no BuildConfig field", gradle.contains("buildConfigField"))
        assertFalse("no PLAY_BUILD", gradle.contains("PLAY_BUILD"))
        assertTrue("BuildConfig is not generated", Regex("""buildConfig\s*=\s*false""").containsMatchIn(gradle))
        assertFalse("no product flavours", gradle.contains("productFlavors") || gradle.contains("flavorDimensions"))
        assertTrue(gradle.contains("""applicationId = if (playBuild) "no.stormberry.moonapp.play" else "no.stormberry.moonapp""""))
        assertTrue(gradle.contains("versionCode = playVersionCodeOffset + versionCode!!"))
    }

    @Test fun noSourceAsksWhichEditionItIs() {
        val hits = File(appDir, "src").walkTopDown()
            .filter { it.isFile && it.extension == "kt" && !it.path.contains("${File.separator}test${File.separator}") }
            .filter { f -> f.readText().let { it.contains("BuildConfig") || it.contains("PLAY_BUILD") } }
            .map { it.relativeTo(appDir).path }
            .toList()
        assertEquals("no app source reads BuildConfig", emptyList<String>(), hits)
    }

    // ---- What the Play review forms describe ------------------------------------------------

    @Test fun mainAsksForExactlyTheNineAlarmPermissions() {
        assertEquals(
            setOf(
                "android.permission.USE_EXACT_ALARM", "android.permission.SCHEDULE_EXACT_ALARM",
                "android.permission.POST_NOTIFICATIONS", "android.permission.RECEIVE_BOOT_COMPLETED",
                "android.permission.WAKE_LOCK", "android.permission.VIBRATE",
                "android.permission.USE_FULL_SCREEN_INTENT", "android.permission.FOREGROUND_SERVICE",
                "android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED",
            ),
            mainPermissions().toSet(),
        )
        assertEquals(9, mainPermissions().size)
    }

    @Test fun scheduleExactAlarmStopsAtAndroid12L() {
        val p = main.kids("uses-permission").single { it.name() == "android.permission.SCHEDULE_EXACT_ALARM" }
        assertEquals("32", p.getAttributeNS(androidNs, "maxSdkVersion"))
    }

    @Test fun theRingServiceIsSystemExempted() {
        val service = mainComponent(".alarm.AlarmService")
        assertEquals("service", service.tagName)
        assertEquals("systemExempted", service.getAttributeNS(androidNs, "foregroundServiceType"))
        assertEquals("false", service.getAttributeNS(androidNs, "exported"))
    }

    @Test fun theFiveAlarmComponentsAreDeclared() {
        for (name in listOf(
            ".alarm.AlarmIntentActivity", ".alarm.RingActivity", ".alarm.AlarmService",
            ".alarm.AlarmFireReceiver", ".alarm.SystemEventReceiver",
        )) mainComponent(name)
    }

    @Test fun theInternetStaysRemoved() {
        for (p in listOf(
            "android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
            "android.permission.ACCESS_COARSE_LOCATION", "android.permission.ACCESS_FINE_LOCATION",
        )) {
            assertTrue("$p stays tools:node=\"remove\"", main.kids("uses-permission").any { it.name() == p && it.node() == "remove" })
        }
    }

    // ---- The home screen widgets (1.0.8) ------------------------------------------------------

    private val widgetReceivers = listOf(
        ".widget.MoonWidgetSmall", ".widget.MoonWidgetMedium", ".widget.MoonWidgetLarge", ".widget.WidgetEventReceiver",
    )

    private val widgetProviders = listOf(".widget.MoonWidgetSmall", ".widget.MoonWidgetMedium", ".widget.MoonWidgetLarge")

    @Test fun theWidgetsNeedNoPermission() {
        // Actions only a receiver holding a permission may get; none may reach a widget receiver.
        val needPermission = setOf(
            "android.intent.action.BOOT_COMPLETED",
            "android.intent.action.LOCKED_BOOT_COMPLETED",
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
        for (name in widgetReceivers) {
            val receiver = mainComponent(name)
            assertEquals("$name is a receiver", "receiver", receiver.tagName)
            assertEquals("$name must not require a permission", "", receiver.getAttributeNS(androidNs, "permission"))
            val actions = receiver.kids("intent-filter").flatMap { it.kids("action") }.map { it.name() }
            for (a in actions) assertFalse("$name listens for $a, which needs a permission", a in needPermission)
        }
    }

    /**
     * No widget receiver is exported (the system's broadcasts reach them anyway), so no other app
     * can drive a refresh loop; and the clock receiver is off until a widget is placed, so the
     * system never starts the app for TIME_SET when there is no widget.
     */
    @Test fun theWidgetReceiversAreNotExportedAndTheClockReceiverStartsDisabled() {
        for (name in widgetReceivers) {
            assertEquals("$name must not be exported", "false", mainComponent(name).getAttributeNS(androidNs, "exported"))
        }
        assertEquals(
            ".widget.WidgetEventReceiver must be disabled in the manifest",
            "false",
            mainComponent(".widget.WidgetEventReceiver").getAttributeNS(androidNs, "enabled"),
        )
        for (name in widgetProviders) {
            assertEquals("$name must be enabled", "", mainComponent(name).getAttributeNS(androidNs, "enabled"))
        }
    }

    @Test fun everyWidgetProviderHasItsInfo() {
        for (name in widgetProviders) {
            val receiver = mainComponent(name)
            val meta = receiver.kids("meta-data").singleOrNull { it.name() == "android.appwidget.provider" }
            assertTrue("$name has no android.appwidget.provider meta-data", meta != null)
            assertTrue("$name points at no provider info", meta!!.getAttributeNS(androidNs, "resource").startsWith("@xml/widget_"))
            val actions = receiver.kids("intent-filter").flatMap { it.kids("action") }.map { it.name() }
            assertEquals("$name filters APPWIDGET_UPDATE only", listOf("android.appwidget.action.APPWIDGET_UPDATE"), actions)
        }
    }
}
