package conduit.app

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BrokenStorageTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun calculatorOpensWhenNothingCanBeSaved() {
        // A folder where the database file should be makes every read and save fail.
        ApplicationProvider.getApplicationContext<android.content.Context>().getDatabasePath("conduit.db").mkdirs()
        ActivityScenario.launch(MainActivity::class.java).use {
            for (text in listOf("Could not read or save", "90° stub-up")) {
                ui.waitUntil(10_000) { ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
            }
        }
    }
}
