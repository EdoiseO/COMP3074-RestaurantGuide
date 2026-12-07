package ca.gbc.comp3074.p12.restaurantguide.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import ca.gbc.comp3074.p12.restaurantguide.data.DemoRestaurants
import ca.gbc.comp3074.p12.restaurantguide.ui.theme.RestaurantGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RestaurantMapLookupTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun retryAndRestorationAreIndependentOfTheDeviceGeocoder() {
        var calls = 0
        val restoration = StateRestorationTester(compose)
        val record = DemoRestaurants.restaurants.first().copy(address = "100 Demo Street", mapRes = null, fullMapRes = null)
        restoration.setContent {
            RestaurantGuideTheme {
                RestaurantMapEntry(record, {}, mapsConfigured = true) { _, address ->
                    assertEquals(record.address, address)
                    if (++calls == 1) AddressLookup.Unavailable else AddressLookup.NoMatch
                }
            }
        }

        compose.onNodeWithTag("full-map-preview").assertIsDisplayed()
        compose.onNodeWithTag("map-lookup-status")
            .assertTextEquals("Address lookup is unavailable. Check your connection and retry.")
        compose.onNodeWithTag("map-lookup-retry").performClick()
        compose.onNodeWithTag("map-lookup-status")
            .assertTextEquals("No map match. Check the saved street address.")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("map-lookup-status")
            .assertTextEquals("No map match. Check the saved street address.")
        compose.runOnIdle { assertEquals(2, calls) }
    }
}
