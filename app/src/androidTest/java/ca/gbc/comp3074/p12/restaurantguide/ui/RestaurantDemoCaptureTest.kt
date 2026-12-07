package ca.gbc.comp3074.p12.restaurantguide.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso.closeSoftKeyboard
import ca.gbc.comp3074.p12.restaurantguide.MainActivity
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** Captures a short core-flow run against the real app on a clean QA emulator. */
class RestaurantDemoCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun addReopenInspectAndDeleteSample() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("demoCapture") == "true")
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("add-restaurant")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("add-restaurant").performClick()
        compose.onNodeWithTag("add-name").performScrollTo().performTextInput("QA Cafe")
        compose.onNodeWithTag("add-notes").performScrollTo().performTextInput("Sample visit note")
        closeSoftKeyboard()
        Thread.sleep(1200)
        compose.onNodeWithTag("add-save").performClick()
        compose.onNodeWithText("QA Cafe").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("restaurant-card-5")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("restaurant-card-5").performClick()
        compose.onNodeWithText("Sample visit note").performScrollTo().assertIsDisplayed()
        Thread.sleep(1200)
        compose.onNodeWithTag("details-full-map").performClick()
        compose.onNodeWithTag("full-map-preview").assertIsDisplayed()
        compose.onNodeWithTag("get-directions").assertIsDisplayed()
        Thread.sleep(1200)
        compose.onNodeWithTag("map-back").performClick()
        compose.onNodeWithTag("details-delete").performClick()
        Thread.sleep(1200)
        compose.onNodeWithTag("confirm-delete").performClick()
        compose.onNodeWithText("QA Cafe").assertDoesNotExist()
    }
}
