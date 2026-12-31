/*
 * Copyright (C) 2026 Samrat Parajuli
 *
 * This file is part of Avalokan.
 *
 * Avalokan is free software: you can redistribute it and/or modify it under
 * the terms of the GNU Affero General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 *
 * Avalokan is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. See the GNU Affero General Public License for
 * more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with Avalokan. If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.example.avalokan.ui.map

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.avalokan.R
import com.example.avalokan.domain.location.GeoPoint
import com.example.avalokan.domain.location.NearbyPlace
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import java.io.IOException

private const val MAP_STYLE_ASSET = "map_style.json"
private const val OPENFREEMAP_FALLBACK_STYLE_URL =
    "https://tiles.openfreemap.org/styles/liberty"
private const val OVERVIEW_PADDING_PX = 24
private const val LOCATION_CENTER_DURATION_MS = 450

private const val PLACES_SOURCE_ID = "avalokan-heritage-places"
private const val PLACES_LAYER_ID = "avalokan-heritage-pins"
private const val SELECTED_PLACE_LAYER_ID = "avalokan-selected-heritage-pin"
private const val USER_SOURCE_ID = "avalokan-user-location"
private const val USER_LAYER_ID = "avalokan-user-location-pin"

private const val ICON_PIN = "avalokan-pin"
private const val ICON_PIN_SELECTED = "avalokan-pin-selected"
private const val ICON_USER = "avalokan-user-location"

private const val PLACE_ID_PROPERTY = "placeId"
private const val SELECTED_PROPERTY = "selected"

private fun NepalMapBounds.toLatLngBounds(): LatLngBounds =
    LatLngBounds.from(north, east, south, west)

/**
 * Owns the MapLibre map and its style so the Compose layer can stay stateless.
 * MapLibre loads the OpenFreeMap Liberty vector style; no OpenStreetMap
 * volunteer tile servers are contacted.
 */
private class NepalHeritageMapController(context: Context) {
    private val appContext = context.applicationContext

    val mapView: MapView

    private var map: MapLibreMap? = null
    private var placesSource: GeoJsonSource? = null
    private var userSource: GeoJsonSource? = null

    private var desiredLocation: GeoPoint? = null
    private var desiredPlaces: List<NearbyPlace> = emptyList()
    private var desiredSelectedId: String? = null
    private var desiredRecenterSignal: Int = 0
    private var onMarkerClick: (String) -> Unit = {}

    private var renderedPlaces: List<NearbyPlace>? = null
    private var renderedSelectedId: String? = null
    private var renderedLocation: GeoPoint? = null
    private var centeredLocation: GeoPoint? = null
    private var lastRecenterSignal: Int? = null
    private var hasFittedOverview = false

    private var started = false
    private var resumed = false
    private var destroyed = false

    init {
        MapLibre.getInstance(appContext)
        val options = MapLibreMapOptions.createFromAttributes(context)
            .attributionEnabled(false)
            .logoEnabled(false)
            .compassEnabled(false)
            .rotateGesturesEnabled(false)
            .textureMode(true)
        mapView = MapView(context, options)
        mapView.onCreate(null)
        mapView.getMapAsync { mapLibreMap ->
            map = mapLibreMap
            configureMap(mapLibreMap)
            mapLibreMap.addOnMapClickListener { latLng ->
                selectPlaceAt(mapLibreMap, latLng)
            }
            mapLibreMap.setStyle(loadStyleBuilder()) { loadedStyle ->
                installOverlay(loadedStyle)
                renderMarkers()
                applyCamera()
                fitOverviewIfNeeded()
            }
            applyCamera()
            mapView.post { fitOverviewIfNeeded() }
        }
    }

    /**
     * Loads the bundled minimal style, which keeps OpenFreeMap geometry,
     * roads, water, buildings, boundaries and place names but drops POI
     * layers (schools, shops, hospitals, transit stops and similar labels).
     */
    private fun loadStyleBuilder(): Style.Builder = try {
        val json = appContext.assets.open(MAP_STYLE_ASSET)
            .bufferedReader()
            .use { it.readText() }
        Style.Builder().fromJson(json)
    } catch (_: IOException) {
        Style.Builder().fromUri(OPENFREEMAP_FALLBACK_STYLE_URL)
    }

    fun render(
        location: GeoPoint?,
        places: List<NearbyPlace>,
        selectedId: String?,
        recenterSignal: Int,
        onMarkerClick: (String) -> Unit,
    ) {
        this.onMarkerClick = onMarkerClick
        desiredLocation = location
        desiredPlaces = places
        desiredSelectedId = selectedId
        desiredRecenterSignal = recenterSignal
        renderMarkers()
        applyCamera()
    }

    fun onStart() {
        if (!started && !destroyed) {
            mapView.onStart()
            started = true
        }
    }

    fun onResume() {
        if (!resumed && !destroyed) {
            mapView.onResume()
            resumed = true
        }
    }

    fun onPause() {
        if (resumed && !destroyed) {
            mapView.onPause()
            resumed = false
        }
    }

    fun onStop() {
        if (started && !destroyed) {
            mapView.onStop()
            started = false
        }
    }

    fun destroy() {
        if (destroyed) return
        onPause()
        onStop()
        mapView.onDestroy()
        destroyed = true
    }

    private fun configureMap(mapLibreMap: MapLibreMap) {
        mapLibreMap.setMinZoomPreference(NEPAL_MIN_ZOOM)
        mapLibreMap.setMaxZoomPreference(NEPAL_MAX_ZOOM)
        mapLibreMap.setLatLngBoundsForCameraTarget(NepalBounds.toLatLngBounds())
        mapLibreMap.uiSettings.apply {
            setCompassEnabled(false)
            setLogoEnabled(false)
            setAttributionEnabled(false)
            setRotateGesturesEnabled(false)
            setZoomGesturesEnabled(true)
            setScrollGesturesEnabled(true)
        }
        mapLibreMap.cameraPosition = CameraPosition.Builder()
            .target(LatLng(NepalBounds.centerLatitude, NepalBounds.centerLongitude))
            .zoom(NEPAL_OVERVIEW_ZOOM)
            .build()
    }

    private fun installOverlay(loadedStyle: Style) {
        val pin = checkNotNull(ContextCompat.getDrawable(appContext, R.drawable.ic_map_pin))
        val selectedPin = checkNotNull(
            ContextCompat.getDrawable(appContext, R.drawable.ic_map_pin_selected)
        )
        val userPin = checkNotNull(
            ContextCompat.getDrawable(appContext, R.drawable.ic_map_user_location)
        )
        loadedStyle.addImage(ICON_PIN, pin)
        loadedStyle.addImage(ICON_PIN_SELECTED, selectedPin)
        loadedStyle.addImage(ICON_USER, userPin)

        val places = GeoJsonSource(PLACES_SOURCE_ID, FeatureCollection.fromFeatures(emptyList()))
        loadedStyle.addSource(places)
        placesSource = places

        loadedStyle.addLayer(
            SymbolLayer(PLACES_LAYER_ID, PLACES_SOURCE_ID)
                .withProperties(
                    PropertyFactory.iconImage(ICON_PIN),
                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                    PropertyFactory.iconSize(1.0f),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                )
                .apply {
                    setFilter(Expression.eq(Expression.get(SELECTED_PROPERTY), false))
                }
        )
        loadedStyle.addLayer(
            SymbolLayer(SELECTED_PLACE_LAYER_ID, PLACES_SOURCE_ID)
                .withProperties(
                    PropertyFactory.iconImage(ICON_PIN_SELECTED),
                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                    PropertyFactory.iconSize(1.0f),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                )
                .apply {
                    setFilter(Expression.eq(Expression.get(SELECTED_PROPERTY), true))
                }
        )

        val user = GeoJsonSource(USER_SOURCE_ID, FeatureCollection.fromFeatures(emptyList()))
        loadedStyle.addSource(user)
        userSource = user
        loadedStyle.addLayer(
            SymbolLayer(USER_LAYER_ID, USER_SOURCE_ID)
                .withProperties(
                    PropertyFactory.iconImage(ICON_USER),
                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                    PropertyFactory.iconSize(1.0f),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                )
        )
    }

    private fun renderMarkers() {
        val places = placesSource ?: return
        val user = userSource ?: return

        val visiblePlaces = desiredPlaces.filter { nearby ->
            NepalBounds.contains(nearby.place.latitude, nearby.place.longitude)
        }
        if (renderedPlaces != visiblePlaces || renderedSelectedId != desiredSelectedId) {
            val features = visiblePlaces.mapNotNull { nearby ->
                val latitude = nearby.place.latitude ?: return@mapNotNull null
                val longitude = nearby.place.longitude ?: return@mapNotNull null
                Feature.fromGeometry(Point.fromLngLat(longitude, latitude)).apply {
                    addStringProperty(PLACE_ID_PROPERTY, nearby.place.id)
                    addBooleanProperty(SELECTED_PROPERTY, nearby.place.id == desiredSelectedId)
                }
            }
            places.setGeoJson(FeatureCollection.fromFeatures(features))
            renderedPlaces = visiblePlaces
            renderedSelectedId = desiredSelectedId
        }

        if (renderedLocation != desiredLocation) {
            val userFeatures = desiredLocation?.let { location ->
                listOf(
                    Feature.fromGeometry(
                        Point.fromLngLat(location.longitude, location.latitude)
                    )
                )
            }.orEmpty()
            user.setGeoJson(FeatureCollection.fromFeatures(userFeatures))
            renderedLocation = desiredLocation
        }
    }

    private fun selectPlaceAt(mapLibreMap: MapLibreMap, latLng: LatLng): Boolean {
        val screenPoint = mapLibreMap.projection.toScreenLocation(latLng)
        val features = mapLibreMap.queryRenderedFeatures(
            screenPoint,
            PLACES_LAYER_ID,
            SELECTED_PLACE_LAYER_ID,
        )
        val placeId = features.firstNotNullOfOrNull { feature ->
            feature.getStringProperty(PLACE_ID_PROPERTY)?.takeIf(String::isNotBlank)
        }
        if (placeId == null) return false
        onMarkerClick(placeId)
        return true
    }

    private fun applyCamera() {
        val mapLibreMap = map ?: return
        val inNepalLocation = desiredLocation?.takeIf(NepalBounds::contains)
        val recenterRequested = lastRecenterSignal != null &&
            lastRecenterSignal != desiredRecenterSignal

        if (inNepalLocation != null &&
            (centeredLocation != inNepalLocation || recenterRequested)
        ) {
            val update = CameraUpdateFactory.newLatLngZoom(
                LatLng(inNepalLocation.latitude, inNepalLocation.longitude),
                NEPAL_LOCATION_ZOOM,
            )
            if (mapView.width > 0 && mapView.height > 0) {
                mapLibreMap.animateCamera(update, LOCATION_CENTER_DURATION_MS)
            } else {
                mapLibreMap.moveCamera(update)
            }
            centeredLocation = inNepalLocation
        } else if (recenterRequested) {
            fitNepalOverview(animate = true)
        }
        lastRecenterSignal = desiredRecenterSignal
    }

    private fun fitOverviewIfNeeded() {
        if (centeredLocation == null && !hasFittedOverview) {
            fitNepalOverview(animate = false)
            hasFittedOverview = true
        }
    }

    private fun fitNepalOverview(animate: Boolean) {
        val mapLibreMap = map ?: return
        val fallbackCamera = CameraPosition.Builder()
            .target(LatLng(NepalBounds.centerLatitude, NepalBounds.centerLongitude))
            .zoom(NEPAL_OVERVIEW_ZOOM)
            .build()
        val camera = if (mapView.width > 0 && mapView.height > 0) {
            val padding = intArrayOf(
                OVERVIEW_PADDING_PX,
                OVERVIEW_PADDING_PX,
                OVERVIEW_PADDING_PX,
                OVERVIEW_PADDING_PX,
            )
            mapLibreMap.getCameraForLatLngBounds(
                NepalBounds.toLatLngBounds(),
                padding,
            ) ?: fallbackCamera
        } else {
            fallbackCamera
        }
        val update = CameraUpdateFactory.newCameraPosition(camera)
        if (animate) {
            mapLibreMap.animateCamera(update, LOCATION_CENTER_DURATION_MS)
        } else {
            mapLibreMap.moveCamera(update)
        }
    }
}

/**
 * MapLibre Native view limited to Nepal, using OpenFreeMap vector tiles. Shows
 * the user's current location and nearby heritage places as pins; tapping a
 * heritage pin only selects it, leaving navigation to the selected-place card.
 */
@Composable
internal fun NepalHeritageMapView(
    location: GeoPoint?,
    places: List<NearbyPlace>,
    selectedId: String?,
    recenterSignal: Int,
    onMarkerClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Map,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember(context) { NepalHeritageMapController(context) }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> controller.onStart()
                Lifecycle.Event.ON_RESUME -> controller.onResume()
                Lifecycle.Event.ON_PAUSE -> controller.onPause()
                Lifecycle.Event.ON_STOP -> controller.onStop()
                Lifecycle.Event.ON_DESTROY -> controller.destroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            controller.onStart()
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            controller.onResume()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.destroy()
        }
    }

    AndroidView(
        factory = { controller.mapView },
        modifier = modifier,
        update = { _ ->
            controller.render(
                location = location,
                places = places,
                selectedId = selectedId,
                recenterSignal = recenterSignal,
                onMarkerClick = onMarkerClick,
            )
        },
    )
}
