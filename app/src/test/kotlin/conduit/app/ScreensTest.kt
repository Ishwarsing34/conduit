package conduit.app

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Uses the real app, tapping what a person would tap. Pictures go to build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w393dp-h852dp-420dpi")
class ScreensTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    /** AndroidX keeps the first Application it sees. Forget it, or the next test would use this test's database. */
    @org.junit.After fun forgetApplication() {
        androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory::class.java.getDeclaredField("_instance").apply { isAccessible = true }.set(null, null)
    }

    private fun assertFreshStart() {
        val model = androidx.lifecycle.ViewModelProvider(ui.activity)[AppModel::class.java]
        ui.waitUntil(5000) { ui.waitForIdle(); model.state.loaded }
        assertEquals(len("5"), model.state.bender.takeUp)
        assertEquals(emptyList<SavedBend>(), model.state.history)
    }
    @Test fun freshStartOne() { assertFreshStart(); changeEverything() }
    @Test fun freshStartTwo() { assertFreshStart(); changeEverything() }
    private fun changeEverything() {
        val model = androidx.lifecycle.ViewModelProvider(ui.activity)[AppModel::class.java]
        val b = model.state.bender
        ui.runOnUiThread { model.saveBender(b.id, b.name, b.conduit, len("6-1/4")) }
        ui.waitUntil(5000) { ui.waitForIdle(); model.state.bender.takeUp == len("6-1/4") }
    }

    private fun ready() = ui.waitUntil(10_000) { ui.onAllNodesWithText("Your bender").fetchSemanticsNodes().isNotEmpty() }
    private fun tap(text: String) { ui.onAllNodesWithText(text).onFirst().performClick(); ui.waitForIdle() }
    private fun scrollTap(text: String) { ui.onNodeWithText(text).performScrollTo().performClick(); ui.waitForIdle() }
    private fun key(name: String) { ui.onNodeWithContentDescription(name).apply { if (name.first().isDigit()) performScrollTo() }.performClick(); ui.waitForIdle() }
    private fun see(text: String) = ui.waitUntil(5_000) { ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun photo(name: String) {
        ui.waitForIdle()
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { ui.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The PRD's example O7: 20" away, 6" deep, 45 degrees. */
    private fun offset(name: String = "2") {
        ready(); scrollTap("Offset"); key("2"); key("0"); key("Next"); key("6"); photo("$name-pad"); key("Done"); scrollTap("45°")
        see("22-1/2\""); see("14\"")
    }

    @Test fun offsetFromStartToHistory() {
        ready(); see("Wireman Bend"); assertEquals("Wireman Bend", ui.activity.getString(R.string.app_name)); photo("1-bends"); offset(); photo("3-offset")
        ui.onNodeWithText("Bend 1: mark 2, at 22-1/2\"").performScrollTo()
        ui.onNodeWithText("Turn the pipe over", substring = true).performScrollTo(); photo("4-steps")
        scrollTap("Show the maths"); see("1.4142"); ui.onNodeWithText("Total bend").performScrollTo(); photo("5-maths")
        scrollTap("Save to history"); see("Saved"); scrollTap("Add to bend counter"); see("90° from 1 bend"); scrollTap("Add to bend counter"); see("180° from 2 bends")
        key("Back"); tap("History"); see("Offset, 45°"); photo("6-history"); tap("Offset, 45°"); see("20\"")
        key("Back"); tap("Delete all history"); ui.onNodeWithText("Delete all").performClick(); see("No saved bends yet")
        tap("Bends"); offset(); see("Save to history"); key("Back")
        tap("Tools"); see("180° in this run"); photo("7-tools")
    }

    @Test fun answersSurviveRotation() {
        offset(); ui.activityRule.scenario.recreate(); see("22-1/2\"")
    }

    @Test fun impossibleBendExplainsWhy() {
        ready(); scrollTap("Offset"); key("5"); key("Next"); key("9"); key("Done"); see("fall off the end of the pipe"); photo("8-rejected")
    }

    @Test fun calibrationAsksBeforeSavingAnOddNumber() {
        ready(); tap("Tools"); tap("Calibrate bender"); key("5"); key("Next"); key("9"); key("0"); key("Done")
        see("unusual"); scrollTap("Use this take-up"); ui.onNode(isDialog()).assertIsDisplayed(); photo("9-odd-take-up")
        ui.onNodeWithText("Cancel").performClick(); key("Back"); tap("Bends"); see("take-up 5\"")
    }

    @Test fun angleHelperSuggestsThePrdAnswer() {
        ready(); tap("Tools"); tap("Angle helper"); key("2"); key("0"); key("Next"); key("6"); key("Next"); key("6"); key("Done")
        see("Best fit: 30°"); photo("10-angles")
    }

    @Test fun darkModeAndBenders() {
        ready(); tap("Settings"); photo("11-settings"); tap("Dark"); offsetFromSettings(); photo("12-dark-saddle")
        key("Back"); scrollTap("Your bender"); tap("Add a bender"); photo("13-add-bender"); scrollTap("1\" rigid"); scrollTap("Save bender"); see("take-up 11\"")
    }

    private fun offsetFromSettings() {
        tap("Bends"); scrollTap("Three-point saddle"); key("2"); key("0"); key("Next"); key("2"); key("Done"); see("20-3/8\"")
        ui.onNode(hasText("Mark the pipe here (3 marks)")).performScrollTo()
    }

    @Test fun worksAtDoubleTextSize() {
        RuntimeEnvironment.setFontScale(2f); ui.activityRule.scenario.recreate()
        ready(); photo("14-large-bends"); offset("15"); photo("15-large-offset")
    }

    @Test fun closedFormsForgetOldNumbers() {
        ready(); tap("Tools"); tap("My benders"); key("Edit 1/2\" EMT hand bender"); see("5\""); key("Back"); key("Back")
        tap("Calibrate bender"); key("5"); key("Next"); key("1"); key("1"); key("Fraction 1/4"); key("Done"); see("6-1/4\""); scrollTap("Use this take-up")
        ui.waitUntil(5_000) { model.state.bender.takeUp == len("6-1/4") }
        tap("My benders"); key("Edit 1/2\" EMT hand bender"); see("6-1/4\"")
        scrollTap("1/2\" EMT"); see("6-1/4\""); scrollTap("Save bender"); ui.waitForIdle(); key("Back")
        assertEquals(len("6-1/4"), model.state.bender.takeUp)
        tap("Calibrate bender"); key("Next"); key("Done"); assertEquals(0, ui.onAllNodesWithText("Use this take-up").fetchSemanticsNodes().size)
    }

    @Test fun fillFindsTheSmallestPipe() {
        ready(); tap("Tools"); tap("Conduit fill"); see("Add your wires"); see("Copper THHN")
        repeat(3) { more("#12") }; more("#10"); see("20.1%, fits"); see("Smallest pipe for 4 wires"); photo("19-fill")
        repeat(9) { more("4/0") }; see("will not fit"); scrollTap("Clear all wires"); see("Add your wires")
    }

    private fun more(wire: String) { ui.onNodeWithContentDescription("One more $wire").performScrollTo().performClick(); ui.waitForIdle() }

    @Test fun parallelPipesShowEveryMark() {
        ready(); tap("Tools"); tap("Parallel offsets"); key("2"); key("0"); key("Next"); key("6"); key("Next"); key("4"); key("Done"); scrollTap("45°")
        for (m in listOf("14\"", "22-1/2\"", "12-5/16\"", "20-13/16\"", "10-11/16\"", "19-3/16\"")) see(m)
        ui.onNodeWithText("Pipe 3").performScrollTo(); photo("20-parallel"); scrollTap("6"); see("Pipe 6"); scrollTap("10°"); see("At least one pipe will not work")
    }

    @Test fun angleFinderMeasuresABend() {
        val manager = ui.activity.getSystemService(android.content.Context.SENSOR_SERVICE) as android.hardware.SensorManager
        val shadow = org.robolectric.Shadows.shadowOf(manager)
        ready(); tap("Tools"); tap("Angle finder"); see("no tilt sensor"); key("Back")
        val sensor = org.robolectric.shadows.SensorBuilder.newBuilder().setType(android.hardware.Sensor.TYPE_ACCELEROMETER).build()
        shadow.addSensor(sensor)
        tap("Angle finder"); see("Waiting for the sensor"); assertEquals(1, shadow.listeners.size)
        fun lean(angle: Double) {
            val pull = floatArrayOf((9.81 * Math.cos(Math.toRadians(angle))).toFloat(), (9.81 * Math.sin(Math.toRadians(angle))).toFloat(), 0f)
            val event = org.robolectric.shadows.SensorEventBuilder.newBuilder(sensor, pull).build()
            ui.runOnIdle { repeat(80) { shadow.sendSensorEventToListeners(event) } }; ui.waitForIdle()
        }
        lean(-2.0); see("Steady"); tap("Set the straight part"); lean(28.0); see("30°"); photo("21-finder"); lean(93.0); see("95°"); lean(170.0); see("turned around")
        assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LOCKED, ui.activity.requestedOrientation)
        key("Back"); assertEquals(0, shadow.listeners.size)
    }

    @Test fun jobNamesAndSharing() {
        offset(); scrollTap("Save to history"); see("Saved"); key("Back"); tap("History"); tap("Offset, 45°")
        ui.onNode(androidx.compose.ui.test.hasSetTextAction()).performScrollTo().performTextInput("Shop, north wall")
        scrollTap("Save job name"); see("Name saved"); photo("22-job"); scrollTap("Share marks")
        val chooser = org.robolectric.Shadows.shadowOf(ui.activity).nextStartedActivity
        @Suppress("DEPRECATION") val sent = chooser.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!
        val text = sent.getStringExtra(android.content.Intent.EXTRA_TEXT)!!
        assertEquals(true, "Job: Shop, north wall" in text && "Mark 1: 14\"" in text)
        assertEquals(true, ui.activity.window.decorView.let { v -> generateSequence(listOf(v)) { l -> l.flatMap { p -> (p as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).map(g::getChildAt) }.orEmpty() }.ifEmpty { null } }.flatten().any { it.keepScreenOn } })
        key("Back"); see("Shop, north wall"); photo("23-history")
        tap("Offset, 45°"); scrollTap("Delete from history"); see("Delete Shop, north wall?"); ui.onNodeWithText("Delete").performClick(); see("No saved bends yet")
    }

    private val model get() = ViewModelProvider(ui.activity)[AppModel::class.java]

    @Test @Config(qualifiers = "w800dp-h360dp-land-320dpi") fun worksSideways() { offset("17"); photo("17-sideways") }

    @Test @Config(qualifiers = "w320dp-h568dp-320dpi") fun worksOnASmallPhone() { offset("16"); photo("16-small-offset") }
}
