package dev.hyperkit.demo

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class DemoLaunchTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun openCatalogAndExerciseWorkflowWithBlur() {
        ui.waitUntil(10_000) {
            ui.onAllNodesWithText("Onboarding").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Onboarding").performClick()
        ui.onNodeWithContentDescription("Continue").performClick()
        ui.onNodeWithText("Skip").performClick()
        ui.onNodeWithText("Done").performClick()
        ui.onNodeWithText("Text input").performClick()
        ui.onNode(hasSetTextAction()).assertIsFocused()
        ui.onNodeWithText("Cancel").performClick()
        ui.onNodeWithText("Sample").assertIsDisplayed()
    }
}
