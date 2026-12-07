package ca.gbc.comp3074.p12.restaurantguide.ui

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ComposeTimeoutException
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
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val serviceInfo = automation.serviceInfo
        val originalFlags = serviceInfo.flags
        serviceInfo.flags = originalFlags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
            AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        automation.serviceInfo = serviceInfo
        try {
            compose.onNodeWithTag("get-directions").performClick()
            compose.waitUntil(10_000) {
                automation.windows.any { window ->
                    window.root?.let(::denyPermission) == true
                }
            }
        } catch (failure: ComposeTimeoutException) {
            val windows = automation.windows.mapNotNull { it.root?.packageName }.distinct()
            throw AssertionError("Could not dismiss the Android permission dialog. Window packages: $windows", failure)
        } finally {
            serviceInfo.flags = originalFlags
            automation.serviceInfo = serviceInfo
        }
        compose.onNodeWithText("Location permission was not granted.").assertIsDisplayed()
        compose.onNodeWithText("Got it").performClick()
        compose.onNodeWithTag("full-map-screen").assertIsDisplayed()
        compose.onNodeWithTag("get-directions").assertIsEnabled()
    }

    private fun denyPermission(root: AccessibilityNodeInfo): Boolean {
        val controller = root.packageName ?: return false
        if (!controller.endsWith("permissioncontroller")) return false
        val button = root.findAccessibilityNodeInfosByViewId("$controller:id/permission_deny_button")
            .firstOrNull() ?: root.findAccessibilityNodeInfosByText("allow")
            .firstOrNull { it.text?.toString() in setOf("Don’t allow", "Don't allow", "Deny") }
            ?: return false
        val clickable = if (button.isClickable) button else button.parent
        return clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }
}
