package ca.gbc.comp3074.p12.restaurantguide.ui

import android.Manifest
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.ContextCompat
import androidx.test.platform.app.InstrumentationRegistry
import ca.gbc.comp3074.p12.restaurantguide.data.DemoRestaurants
import ca.gbc.comp3074.p12.restaurantguide.ui.theme.RestaurantGuideTheme
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class RestaurantMapPermissionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun denyingLocationPermissionKeepsDirectionsInTheApp() {
        assumeTrue(
            ContextCompat.checkSelfPermission(compose.activity, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED,
        )
        val record = DemoRestaurants.restaurants.first()
        compose.setContent {
            RestaurantGuideTheme {
                RestaurantMapEntry(record, {}, directionsOrigin = { error("Location was requested after denial") })
            }
        }
        compose.onNodeWithTag("get-directions").performClick()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        compose.waitUntil(5_000) {
            val window = automation.rootInActiveWindow ?: return@waitUntil false
            val controller = window.packageName ?: return@waitUntil false
            window.findAccessibilityNodeInfosByViewId("$controller:id/permission_deny_button")
                .firstOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        }
        compose.onNodeWithText("Location permission was not granted.").assertIsDisplayed()
        compose.onNodeWithText("Got it").performClick()
        compose.onNodeWithTag("full-map-screen").assertIsDisplayed()
        compose.onNodeWithTag("get-directions").assertIsEnabled()
    }
}
