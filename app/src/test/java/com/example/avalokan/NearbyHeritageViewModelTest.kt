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

package com.example.avalokan

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.example.avalokan.domain.location.DistanceCalculator
import com.example.avalokan.domain.location.GeoPoint
import com.example.avalokan.domain.location.GetNearbyHeritageUseCase
import com.example.avalokan.domain.location.LocationResult
import com.example.avalokan.domain.model.Place
import com.example.avalokan.ui.nearby.NearbyHeritageUiState
import com.example.avalokan.ui.nearby.NearbyHeritageViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NearbyHeritageViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val patanPoint = GeoPoint(27.6727, 85.3250)

    private fun place(
        id: String,
        name: String = id,
        category: String = "Historical",
        latitude: Double? = 27.6727,
        longitude: Double? = 85.3250,
    ) = Place(
        id = id,
        name = name,
        description = "",
        category = category,
        district = "Lalitpur",
        latitude = latitude,
        longitude = longitude,
    )

    private val patan = place("near", "Patan Durbar Square", "Historical", 27.6727, 85.3250)
    private val kathmandu = place("kathmandu", "Kathmandu Durbar Square", "Historical", 27.7041, 85.3076)
    private val swayambhu = place("swayambhu", "Swayambhu", "Cultural", 27.7149, 85.2906)
    private val boudha = place("boudha", "Boudha Stupa", "Spiritual", 27.7215, 85.3620)
    private val locatedPlaces = listOf(boudha, swayambhu, kathmandu, patan)

    private fun viewModel(
        places: List<Place> = locatedPlaces,
        location: FakeLocationRepository = FakeLocationRepository(),
        preferences: FakePreferencesStore = FakePreferencesStore(),
    ) = NearbyHeritageViewModel(
        placeRepository = FakePlaceRepository(places),
        locationRepository = location,
        getNearbyHeritage = GetNearbyHeritageUseCase(DistanceCalculator()),
        userPreferences = preferences,
        computationDispatcher = dispatcher,
    )

    /** Skips the transient LoadingLocation emission while a one-shot fix resolves. */
    private suspend fun ReceiveTurbine<NearbyHeritageUiState>.awaitSettled(): NearbyHeritageUiState {
        while (true) {
            val state = awaitItem()
            if (state != NearbyHeritageUiState.LoadingLocation) return state
        }
    }

    @Test
    fun `launch starts without permission and never requests location on its own`() = runTest {
        val location = FakeLocationRepository()
        val vm = viewModel(location = location)

        vm.uiState.test {
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitItem())
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(0, location.calls)
    }

    @Test
    fun `granted permission loads location and shows places sorted nearest first`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val location = FakeLocationRepository(gate = gate)
        val vm = viewModel(location = location)

        vm.uiState.test {
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitItem())

            vm.onPermissionRequestResult(granted = true, canAskAgain = true)
            advanceUntilIdle()
            assertEquals(NearbyHeritageUiState.LoadingLocation, awaitItem())

            gate.complete(Unit)
            advanceUntilIdle()
            val content = awaitItem() as NearbyHeritageUiState.Content
            assertEquals(
                listOf("near", "kathmandu", "swayambhu", "boudha"),
                content.places.map { it.place.id },
            )
            assertTrue(content.places.zipWithNext().all { (a, b) -> a.distanceMeters <= b.distanceMeters })
            assertEquals(listOf("Cultural", "Historical", "Spiritual"), content.categories)
            assertEquals(null, content.selectedCategory)
            assertEquals(null, content.radiusKm)
            assertEquals(patanPoint, content.location)

            // A resume check while content is shown must not trigger another GPS request.
            vm.onPermissionChecked(granted = true, canAskAgain = true)
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(1, location.calls)
    }

    @Test
    fun `permission denied is reported with permission state and no provider call`() = runTest {
        val location = FakeLocationRepository()
        val vm = viewModel(location = location)

        vm.uiState.test {
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitItem())
            vm.onPermissionRequestResult(granted = false, canAskAgain = true)
            assertEquals(NearbyHeritageUiState.PermissionDenied, awaitItem())

            // Lifecycle resume after the dialog closes must keep the denied state.
            vm.onPermissionChecked(granted = false, canAskAgain = true)
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(0, location.calls)
    }

    @Test
    fun `permanently denied permission asks for settings and recovers after a grant`() = runTest {
        val location = FakeLocationRepository()
        val vm = viewModel(location = location)

        vm.uiState.test {
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitItem())
            vm.onPermissionRequestResult(granted = false, canAskAgain = false)
            assertEquals(NearbyHeritageUiState.PermissionPermanentlyDenied, awaitItem())

            vm.onPermissionChecked(granted = false, canAskAgain = false)
            advanceUntilIdle()
            expectNoEvents()

            vm.onPermissionChecked(granted = true, canAskAgain = false)
            advanceUntilIdle()
            assertTrue(awaitSettled() is NearbyHeritageUiState.Content)
        }
        assertEquals(1, location.calls)
    }

    @Test
    fun `location services disabled short-circuits until the user turns them on and refreshes`() = runTest {
        val location = FakeLocationRepository(enabled = false)
        val vm = viewModel(location = location)

        vm.uiState.test {
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitItem())
            vm.onPermissionRequestResult(granted = true, canAskAgain = true)
            assertEquals(NearbyHeritageUiState.LocationServicesDisabled, awaitItem())
            assertEquals(0, location.calls)

            location.enabled = true
            vm.refreshLocation()
            advanceUntilIdle()
            assertTrue(awaitSettled() is NearbyHeritageUiState.Content)
        }
        assertEquals(1, location.calls)
    }

    @Test
    fun `unavailable location can be retried successfully`() = runTest {
        val location = FakeLocationRepository(result = LocationResult.Unavailable)
        val vm = viewModel(location = location)

        vm.uiState.test {
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitItem())
            vm.onPermissionRequestResult(granted = true, canAskAgain = true)
            advanceUntilIdle()
            assertEquals(NearbyHeritageUiState.LocationUnavailable, awaitSettled())

            location.result = LocationResult.Success(patanPoint)
            vm.refreshLocation()
            advanceUntilIdle()
            assertTrue(awaitSettled() is NearbyHeritageUiState.Content)
        }
        assertEquals(2, location.calls)
    }

    @Test
    fun `unexpected location error is surfaced as error state`() = runTest {
        val location = FakeLocationRepository(result = LocationResult.Error("gps exploded"))
        val vm = viewModel(location = location)

        vm.uiState.test {
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitItem())
            vm.onPermissionRequestResult(granted = true, canAskAgain = true)
            advanceUntilIdle()
            assertEquals(NearbyHeritageUiState.Error("gps exploded"), awaitSettled())
        }
    }

    @Test
    fun `provider permission denial returns to the denied state`() = runTest {
        val location = FakeLocationRepository(result = LocationResult.PermissionDenied)
        val vm = viewModel(location = location)

        vm.uiState.test {
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitItem())
            vm.onPermissionRequestResult(granted = true, canAskAgain = true)
            advanceUntilIdle()
            assertEquals(NearbyHeritageUiState.PermissionDenied, awaitSettled())

            // The ViewModel remembered that permission is gone.
            vm.refreshLocation()
            advanceUntilIdle()
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitSettled())
        }
        assertEquals(1, location.calls)
    }

    @Test
    fun `no located places shows the empty state instead of content`() = runTest {
        val vm = viewModel(places = listOf(place("no-coords", latitude = null, longitude = null)))

        vm.uiState.test {
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitItem())
            vm.onPermissionRequestResult(granted = true, canAskAgain = true)
            advanceUntilIdle()
            assertEquals(NearbyHeritageUiState.NoPlaces, awaitSettled())
        }
        assertEquals(patanPoint, vm.currentLocation.value)
    }

    @Test
    fun `category and radius filters narrow content and clearing restores everything`() = runTest {
        val vm = viewModel()

        vm.uiState.test {
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitItem())
            vm.onPermissionRequestResult(granted = true, canAskAgain = true)
            advanceUntilIdle()
            val all = awaitSettled() as NearbyHeritageUiState.Content
            assertEquals(4, all.places.size)

            vm.onCategorySelect("Historical")
            advanceUntilIdle()
            val historical = awaitItem() as NearbyHeritageUiState.Content
            assertEquals(listOf("near", "kathmandu"), historical.places.map { it.place.id })
            assertEquals("Historical", historical.selectedCategory)

            vm.onRadiusSelect(5)
            advanceUntilIdle()
            val withinFive = awaitItem() as NearbyHeritageUiState.Content
            assertEquals(listOf("near", "kathmandu"), withinFive.places.map { it.place.id })
            assertEquals(5, withinFive.radiusKm)

            vm.onCategorySelect("cultural")
            advanceUntilIdle()
            val cultural = awaitItem() as NearbyHeritageUiState.Content
            // Swayambhu is ~5.79 km away, so a 5 km radius excludes it.
            assertTrue(cultural.places.isEmpty())
            assertEquals(listOf("Cultural", "Historical", "Spiritual"), cultural.categories)

            vm.clearFilters()
            advanceUntilIdle()
            val cleared = awaitItem() as NearbyHeritageUiState.Content
            assertEquals(4, cleared.places.size)
            assertEquals(null, cleared.selectedCategory)
            assertEquals(null, cleared.radiusKm)
        }
    }

    @Test
    fun `refresh requests a fresh fix and re-ranks from the new position`() = runTest {
        val location = FakeLocationRepository(result = LocationResult.Success(patanPoint))
        val vm = viewModel(location = location)

        vm.uiState.test {
            assertEquals(NearbyHeritageUiState.PermissionNotRequested, awaitItem())
            vm.onPermissionRequestResult(granted = true, canAskAgain = true)
            advanceUntilIdle()
            val first = awaitSettled() as NearbyHeritageUiState.Content
            assertEquals("near", first.places.first().place.id)

            location.result = LocationResult.Success(GeoPoint(27.7041, 85.3076))
            vm.refreshLocation()
            advanceUntilIdle()
            val second = awaitSettled() as NearbyHeritageUiState.Content
            assertEquals("kathmandu", second.places.first().place.id)
            assertEquals(GeoPoint(27.7041, 85.3076), second.location)
        }
        assertEquals(2, location.calls)
    }

    @Test
    fun `saving toggles a place id on and off`() = runTest {
        val preferences = FakePreferencesStore()
        val vm = viewModel(preferences = preferences)

        vm.savedIds.test {
            assertEquals(emptySet<String>(), awaitItem())

            vm.toggleSave("near")
            advanceUntilIdle()
            assertEquals(setOf("near"), awaitItem())

            vm.toggleSave("near")
            advanceUntilIdle()
            assertEquals(emptySet<String>(), awaitItem())
        }
    }
}
