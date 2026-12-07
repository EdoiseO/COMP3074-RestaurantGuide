package ca.gbc.comp3074.p12.restaurantguide.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.location.Address
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.provider.Settings
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import ca.gbc.comp3074.p12.restaurantguide.BuildConfig
import ca.gbc.comp3074.p12.restaurantguide.R
import ca.gbc.comp3074.p12.restaurantguide.data.Restaurant

internal sealed interface AddressLookup {
    data class Found(val position: LatLng) : AddressLookup
    data object NoMatch : AddressLookup
    data object Unavailable : AddressLookup
}

private suspend fun resolveMapAddress(context: Context, address: String): AddressLookup {
    if (!Geocoder.isPresent()) return AddressLookup.Unavailable
    val geocoder = Geocoder(context)
    fun result(addresses: List<Address>): AddressLookup {
        val match = addresses.firstOrNull { it.hasLatitude() && it.hasLongitude() }
            ?: return AddressLookup.NoMatch
        return AddressLookup.Found(LatLng(match.latitude, match.longitude))
    }
    return try {
        if (Build.VERSION.SDK_INT >= 33) {
            withTimeoutOrNull(8_000) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocationName(address, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            continuation.resume(result(addresses))
                        }

                        override fun onError(errorMessage: String?) {
                            continuation.resume(AddressLookup.Unavailable)
                        }
                    })
                }
            } ?: AddressLookup.Unavailable
        } else {
            runInterruptible(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                result(geocoder.getFromLocationName(address, 1).orEmpty())
            }
        }
    } catch (failure: CancellationException) {
        throw failure
    } catch (_: Exception) {
        AddressLookup.Unavailable
    }
}

private suspend fun findDirectionsOrigin(context: Context): LatLng? {
    val manager = context.getSystemService(LocationManager::class.java) ?: return null
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        != PackageManager.PERMISSION_GRANTED
    ) return null
    return try {
        val provider = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            manager.isProviderEnabled(LocationManager.FUSED_PROVIDER)
        ) {
            LocationManager.FUSED_PROVIDER
        } else LocationManager.NETWORK_PROVIDER.takeIf(manager::isProviderEnabled) ?: return null
        withTimeoutOrNull(8_000) {
            suspendCancellableCoroutine { continuation ->
                val cancellation = CancellationSignal()
                continuation.invokeOnCancellation { cancellation.cancel() }
                LocationManagerCompat.getCurrentLocation(
                    manager, provider, cancellation, ContextCompat.getMainExecutor(context),
                ) { fix -> continuation.resume(fix?.let { LatLng(it.latitude, it.longitude) }) }
            }
        }
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** The selected saved location, with a preview and an external directions handoff. */
@Composable
internal fun RestaurantMapEntry(
    restaurant: Restaurant,
    onBack: () -> Unit,
    mapsConfigured: Boolean = BuildConfig.MAPS_CONFIGURED,
    directionsOrigin: suspend (Context) -> LatLng? = ::findDirectionsOrigin,
    lookup: suspend (Context, String) -> AddressLookup = ::resolveMapAddress,
) {
    val context = LocalContext.current
    val selectedMap = restaurant.fullMapRes ?: restaurant.mapRes
    val address = restaurant.address.trim()
    val canLookUpAddress = mapsConfigured && address.isNotEmpty()
    var location by rememberSaveable(address) { mutableStateOf<LatLng?>(null) }
    var lookupError by rememberSaveable(address) { mutableStateOf<Int?>(null) }
    var lookupAttempt by rememberSaveable(address) { mutableStateOf(0) }
    LaunchedEffect(address, lookupAttempt, canLookUpAddress) {
        if (!canLookUpAddress || location != null || lookupError != null) return@LaunchedEffect
        when (val result = lookup(context, address)) {
            is AddressLookup.Found -> location = result.position
            AddressLookup.NoMatch -> lookupError = R.string.map_lookup_not_found
            AddressLookup.Unavailable -> lookupError = R.string.map_lookup_unavailable
        }
    }
    val resolvedLocation = location
    val permission = Manifest.permission.ACCESS_COARSE_LOCATION
    val locationManager = remember(context) { context.getSystemService(LocationManager::class.java) }
    fun locationGranted() =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    fun locationEnabled() = locationManager?.let(LocationManagerCompat::isLocationEnabled) == true

    var locationAllowed by remember { mutableStateOf(locationGranted()) }
    var deviceLocationEnabled by remember { mutableStateOf(locationEnabled()) }
    var locationDenied by rememberSaveable { mutableStateOf(false) }
    var requestingDirectionsPermission by rememberSaveable(restaurant.id) { mutableStateOf(false) }
    var findingDirectionsOrigin by rememberSaveable(restaurant.id) { mutableStateOf(false) }
    var directionsError by rememberSaveable(restaurant.id) { mutableStateOf<Int?>(null) }
    LifecycleResumeEffect(context) {
        locationAllowed = locationGranted()
        deviceLocationEnabled = locationEnabled()
        if (locationAllowed) locationDenied = false
        onPauseOrDispose {}
    }
    val requestLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        locationAllowed = granted
        locationDenied = !granted
        deviceLocationEnabled = locationEnabled()
        if (requestingDirectionsPermission) {
            requestingDirectionsPermission = false
            if (granted) findingDirectionsOrigin = true
            else directionsError = R.string.map_permission_denied
        }
    }
    fun openSettings(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Some devices do not expose a settings activity.
        }
    }
    LaunchedEffect(findingDirectionsOrigin, locationAllowed, address, restaurant.id) {
        if (!findingDirectionsOrigin) return@LaunchedEffect
        val origin = if (locationGranted() && locationEnabled()) directionsOrigin(context) else null
        findingDirectionsOrigin = false
        directionsError = when {
            !locationGranted() -> R.string.map_permission_denied
            !locationEnabled() -> R.string.map_location_disabled
            origin == null -> R.string.map_current_location_unavailable
            else -> try {
                context.startActivity(Intent(Intent.ACTION_VIEW, getDirectionsUri(restaurant, origin)))
                null
            } catch (_: ActivityNotFoundException) {
                R.string.details_directions_unavailable_message
            }
        }
    }
    BackHandler(onBack = onBack)

    Scaffold(containerColor = Color.White) { insets ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(insets).testTag("full-map-screen")) {
            // Only the saved information scrolls. Back and directions remain available
            // when a long address or a short window leaves less room for the map.
            val infoMaxHeight = maxOf(48.dp, maxHeight * .22f)
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack, modifier = Modifier.testTag("map-back")) {
                        Text(stringResource(R.string.destination_back), fontSize = 16.sp)
                    }
                    Text(stringResource(R.string.details_map_title),
                        Modifier.padding(start = 8.dp).weight(1f).semantics { heading() },
                        fontSize = 18.sp, lineHeight = 24.sp,
                        fontWeight = FontWeight.Medium, color = Color(0xFF4F378A))
                }
                Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp)
                    .padding(top = 8.dp, bottom = 12.dp)
                    .clip(RoundedCornerShape(24.dp)).background(Color(0xFFF1F2EF))) {
                    if (resolvedLocation != null) {
                        val camera = rememberCameraPositionState {
                            position = CameraPosition.fromLatLngZoom(resolvedLocation, 16f)
                        }
                        GoogleMap(modifier = Modifier.fillMaxSize().testTag("full-map-live"), cameraPositionState = camera,
                            properties = MapProperties(isMyLocationEnabled = locationAllowed && deviceLocationEnabled),
                            uiSettings = MapUiSettings(myLocationButtonEnabled = locationAllowed && deviceLocationEnabled)) {
                            Marker(state = rememberUpdatedMarkerState(position = resolvedLocation), title = restaurant.name,
                                snippet = stringResource(R.string.map_pin_approximate))
                        }
                    } else {
                        RestaurantMapPreview(
                            restaurant.copy(mapRes = selectedMap),
                            Modifier.fillMaxSize().testTag("full-map-preview"),
                            showPreviewLabel = false,
                        )
                        Surface(Modifier.align(Alignment.TopEnd).padding(12.dp),
                            shape = RoundedCornerShape(12.dp), color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE7E0EC))) {
                            Text(stringResource(R.string.details_map_preview_label),
                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp).testTag("map-static-label"),
                                color = Color(0xFF4F378A), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Surface(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp),
                    shape = RoundedCornerShape(20.dp), color = Color(0xFFF1ECF7)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.fillMaxWidth().heightIn(max = infoMaxHeight)
                            .verticalScroll(rememberScrollState()).testTag("map-info"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(restaurant.name, Modifier.testTag("map-name").semantics { heading() },
                                fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold,
                                color = Color(0xFF4F378A))
                            if (selectedMap == null && resolvedLocation == null) {
                                Text(stringResource(R.string.details_map_illustrative_note),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(restaurant.address.ifBlank { stringResource(R.string.details_map_missing_address) },
                                Modifier.testTag("map-address"), style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF49454F))
                        }
                        if (canLookUpAddress && resolvedLocation == null) {
                            Text(stringResource(lookupError ?: R.string.map_lookup_loading),
                                Modifier.testTag("map-lookup-status").semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodySmall)
                            if (lookupError != null) TextButton(onClick = {
                                lookupError = null
                                lookupAttempt++
                            }, modifier = Modifier.testTag("map-lookup-retry")) {
                                Text(stringResource(R.string.map_lookup_retry))
                            }
                        }
                        if (resolvedLocation != null && !locationAllowed) {
                            TextButton(onClick = { requestLocation.launch(permission) }) {
                                Text(stringResource(R.string.map_show_location))
                            }
                            if (locationDenied) {
                                Text(stringResource(R.string.map_permission_denied), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = {
                                    openSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)))
                                }) { Text(stringResource(R.string.map_open_app_settings)) }
                            }
                        }
                        if (resolvedLocation != null && locationAllowed && !deviceLocationEnabled) {
                            Text(stringResource(R.string.map_location_disabled), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { openSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }) {
                                Text(stringResource(R.string.map_open_location_settings))
                            }
                        }
                        Button(onClick = {
                            locationAllowed = locationGranted()
                            deviceLocationEnabled = locationEnabled()
                            if (locationAllowed) findingDirectionsOrigin = true
                            else {
                                requestingDirectionsPermission = true
                                requestLocation.launch(permission)
                            }
                        }, enabled = address.isNotEmpty() && !findingDirectionsOrigin,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("get-directions"),
                            shape = RoundedCornerShape(24.dp)) {
                            Icon(painterResource(R.drawable.ic_map_pin), null, Modifier.size(20.dp))
                            val label = if (findingDirectionsOrigin) {
                                R.string.map_finding_current_location
                            } else R.string.details_get_directions
                            Text(stringResource(label), Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
    }
    directionsError?.let { message ->
        AlertDialog(onDismissRequest = { directionsError = null },
            shape = RoundedCornerShape(24.dp), containerColor = Color.White,
            title = { Text(stringResource(R.string.details_directions_unavailable_title),
                fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(message)) },
            confirmButton = { TextButton(onClick = { directionsError = null }) {
                Text(stringResource(R.string.details_got_it))
            } },
            dismissButton = {
                if (message == R.string.map_permission_denied) TextButton(onClick = {
                    directionsError = null
                    openSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)))
                }) { Text(stringResource(R.string.map_open_app_settings)) }
                if (message == R.string.map_location_disabled) TextButton(onClick = {
                    directionsError = null
                    openSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }) { Text(stringResource(R.string.map_open_location_settings)) }
            })
    }
}
