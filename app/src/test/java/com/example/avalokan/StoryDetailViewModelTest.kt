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

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.example.avalokan.ui.common.ContentState
import com.example.avalokan.ui.detail.StoryDetailViewModel
import com.example.avalokan.ui.navigation.NavDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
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
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class StoryDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        storyId: String = "boudhanath",
        repository: FakeStoryRepository = FakeStoryRepository(),
        placeRepository: FakePlaceRepository = FakePlaceRepository(),
        preferences: FakePreferencesStore = FakePreferencesStore(),
    ) = StoryDetailViewModel(
        repository,
        placeRepository,
        preferences,
        SavedStateHandle(mapOf(NavDestination.StoryDetail.ARG to storyId)),
    )

    @Test
    fun `story begins loading and becomes content`() = runTest {
        val vm = viewModel()
        vm.storyState.test {
            assertEquals(ContentState.Loading, awaitItem())
            assertEquals(ContentState.Content(TestStories.first()), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a missing story becomes empty after the load window`() = runTest {
        val vm = viewModel(storyId = "does-not-exist")
        vm.storyState.test {
            assertEquals(ContentState.Loading, awaitItem())
            expectNoEvents()
            advanceUntilIdle()
            assertEquals(ContentState.Empty, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failed story stream becomes an error`() = runTest {
        val vm = viewModel(
            repository = FakeStoryRepository(
                storyFlow = flow { throw IOException("offline") }
            )
        )
        vm.storyState.test {
            assertEquals(ContentState.Loading, awaitItem())
            advanceUntilIdle()
            assertTrue(awaitItem() is ContentState.Error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `liking a story persists its id and toggles off again`() = runTest {
        val prefs = FakePreferencesStore()
        val vm = viewModel(preferences = prefs)

        assertTrue(vm.toggleLike())
        advanceUntilIdle()
        assertEquals(setOf("boudhanath"), prefs.likedStoryIds.first())

        assertEquals(false, vm.toggleLike())
        advanceUntilIdle()
        assertEquals(emptySet<String>(), prefs.likedStoryIds.first())
    }

    @Test
    fun `saving a story persists its id`() = runTest {
        val prefs = FakePreferencesStore()
        val vm = viewModel(preferences = prefs)

        assertTrue(vm.toggleSave())
        advanceUntilIdle()
        assertEquals(setOf("boudhanath"), prefs.savedStoryIds.first())
    }

    @Test
    fun `linked places resolve in story order and skip unknown ids`() = runTest {
        val story = TestStories.first().copy(
            placeIds = listOf("lumbini-garden", "missing-place", "kathmandu-durbar")
        )
        val vm = viewModel(repository = FakeStoryRepository(listOf(story)))

        backgroundScope.launch { vm.linkedPlaces.collect {} }
        advanceUntilIdle()

        assertEquals(
            listOf("lumbini-garden", "kathmandu-durbar"),
            vm.linkedPlaces.value.map { it.id }
        )
    }

    @Test
    fun `story without place ids exposes no linked places`() = runTest {
        val vm = viewModel()

        backgroundScope.launch { vm.linkedPlaces.collect {} }
        advanceUntilIdle()

        assertTrue(vm.linkedPlaces.value.isEmpty())
    }
}
