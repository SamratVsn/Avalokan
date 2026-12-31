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

package com.example.avalokan.ui.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.avalokan.data.di.ComputationDispatcher
import com.example.avalokan.data.local.PreferencesStore
import com.example.avalokan.domain.location.GeoPoint
import com.example.avalokan.domain.location.GetNearbyHeritageUseCase
import com.example.avalokan.domain.location.LocationResult
import com.example.avalokan.domain.model.Place
import com.example.avalokan.domain.repository.LocationRepository
import com.example.avalokan.domain.repository.PlaceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Owns the one-shot location lifecycle and combines it with Room's cached
 * places. No location request is made until the UI has both explained the
 * permission and received a grant; recomposition never triggers a request.
 */
@HiltViewModel
class NearbyHeritageViewModel @Inject constructor(
    placeRepository: PlaceRepository,
    private val locationRepository: LocationRepository,
    private val getNearbyHeritage: GetNearbyHeritageUseCase,
    private val userPreferences: PreferencesStore,
    @ComputationDispatcher private val computationDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private sealed interface LocationStatus {
        data object PermissionNotRequested : LocationStatus
        data object PermissionDenied : LocationStatus
        data object PermissionPermanentlyDenied : LocationStatus
        data object LocationServicesDisabled : LocationStatus
        data object Loading : LocationStatus
        data object Unavailable : LocationStatus
        data class Error(val message: String?) : LocationStatus
        data class Available(val coordinates: GeoPoint) : LocationStatus
    }

    private val locationStatus = MutableStateFlow<LocationStatus>(
        LocationStatus.PermissionNotRequested
    )

    /**
     * Last location fix, kept even when the UI state moves to loading, an error,
     * or [NearbyHeritageUiState.NoPlaces]. The map uses it to keep showing the
     * user's marker and to recenter on demand.
     */
    private val lastLocation = MutableStateFlow<GeoPoint?>(null)
    val currentLocation: StateFlow<GeoPoint?> = lastLocation.asStateFlow()

    private val selectedCategory = MutableStateFlow<String?>(null)
    private val radiusKm = MutableStateFlow<Int?>(null)

    /** Mirrors the runtime permission so retries never call the provider without it. */
    private var hasPermission = false

    /** Distinguishes "never asked" from "system will no longer show the dialog". */
    private var hasRequestedPermission = false
    private var locationJob: Job? = null

    val uiState: StateFlow<NearbyHeritageUiState> = combine(
        locationStatus,
        placeRepository.observePlaces(),
        selectedCategory,
        radiusKm,
    ) { status, places, category, radius ->
        status.toUiState(places, category, radius)
    }.flowOn(computationDispatcher)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            NearbyHeritageUiState.PermissionNotRequested,
        )

    val savedIds: StateFlow<Set<String>> = userPreferences.savedPlaceIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Called when the screen starts/resumes and checks the current permission. */
    fun onPermissionChecked(granted: Boolean, canAskAgain: Boolean) {
        if (granted) {
            hasPermission = true
            val current = locationStatus.value
            val needsLocation = current is LocationStatus.PermissionNotRequested ||
                current is LocationStatus.PermissionDenied ||
                current is LocationStatus.PermissionPermanentlyDenied ||
                current is LocationStatus.LocationServicesDisabled
            if (needsLocation) requestLocation()
        } else {
            hasPermission = false
            val current = locationStatus.value
            if (current is LocationStatus.Available ||
                current is LocationStatus.Loading ||
                current is LocationStatus.Unavailable ||
                current is LocationStatus.LocationServicesDisabled ||
                current is LocationStatus.Error
            ) {
                cancelLocationRequest()
                locationStatus.value = when {
                    hasRequestedPermission && !canAskAgain ->
                        LocationStatus.PermissionPermanentlyDenied
                    else -> LocationStatus.PermissionNotRequested
                }
            }
        }
    }

    /** Called once with the system permission dialog's result. */
    fun onPermissionRequestResult(granted: Boolean, canAskAgain: Boolean) {
        hasRequestedPermission = true
        cancelLocationRequest()
        if (granted) {
            hasPermission = true
            requestLocation()
        } else {
            hasPermission = false
            locationStatus.value = if (canAskAgain) {
                LocationStatus.PermissionDenied
            } else {
                LocationStatus.PermissionPermanentlyDenied
            }
        }
    }

    /** Explicit user action: refresh the current location. */
    fun refreshLocation() {
        if (!hasPermission) {
            locationStatus.value = LocationStatus.PermissionNotRequested
            return
        }
        requestLocation()
    }

    fun onCategorySelect(category: String?) {
        selectedCategory.value = category
    }

    fun onRadiusSelect(radiusKm: Int?) {
        this.radiusKm.value = radiusKm
    }

    fun clearFilters() {
        selectedCategory.value = null
        radiusKm.value = null
    }

    fun toggleSave(placeId: String) {
        val current = savedIds.value.toMutableSet()
        if (!current.add(placeId)) current.remove(placeId)
        viewModelScope.launch { userPreferences.setSavedPlaceIds(current) }
    }

    private fun requestLocation() {
        cancelLocationRequest()
        if (!hasPermission) {
            locationStatus.value = LocationStatus.PermissionNotRequested
            return
        }
        if (!locationRepository.isLocationEnabled()) {
            locationStatus.value = LocationStatus.LocationServicesDisabled
            return
        }
        locationStatus.value = LocationStatus.Loading
        locationJob = viewModelScope.launch {
            locationStatus.value = when (val result = locationRepository.getCurrentLocation()) {
                is LocationResult.Success -> {
                    lastLocation.value = result.coordinates
                    LocationStatus.Available(result.coordinates)
                }
                LocationResult.PermissionDenied -> {
                    hasPermission = false
                    LocationStatus.PermissionDenied
                }
                LocationResult.ServicesDisabled -> LocationStatus.LocationServicesDisabled
                LocationResult.Unavailable -> LocationStatus.Unavailable
                is LocationResult.Error -> LocationStatus.Error(result.message)
            }
        }
    }

    private fun cancelLocationRequest() {
        locationJob?.cancel()
        locationJob = null
    }

    private fun LocationStatus.toUiState(
        places: List<Place>,
        category: String?,
        radius: Int?,
    ): NearbyHeritageUiState = when (this) {
        LocationStatus.PermissionNotRequested -> NearbyHeritageUiState.PermissionNotRequested
        LocationStatus.PermissionDenied -> NearbyHeritageUiState.PermissionDenied
        LocationStatus.PermissionPermanentlyDenied -> NearbyHeritageUiState.PermissionPermanentlyDenied
        LocationStatus.LocationServicesDisabled -> NearbyHeritageUiState.LocationServicesDisabled
        LocationStatus.Loading -> NearbyHeritageUiState.LoadingLocation
        LocationStatus.Unavailable -> NearbyHeritageUiState.LocationUnavailable
        is LocationStatus.Error -> NearbyHeritageUiState.Error(message)
        is LocationStatus.Available -> {
            // Distance is calculated once; filters then work in memory.
            val ranked = getNearbyHeritage.rank(places, coordinates)
            if (ranked.isEmpty()) {
                NearbyHeritageUiState.NoPlaces
            } else {
                val categories = ranked
                    .map { it.place.category.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .sortedBy { it.lowercase() }
                NearbyHeritageUiState.Content(
                    places = getNearbyHeritage.filter(
                        nearby = ranked,
                        category = category,
                        radiusMeters = radius?.toDouble()?.times(1_000.0),
                    ),
                    categories = categories,
                    selectedCategory = category,
                    radiusKm = radius,
                    location = coordinates,
                )
            }
        }
    }
}
