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

import com.example.avalokan.domain.model.UserPlaceError
import com.example.avalokan.domain.model.UserPlaceField
import com.example.avalokan.domain.model.UserPlaceForm
import com.example.avalokan.ui.addplace.AddPlaceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddPlaceViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun validForm() = UserPlaceForm(
        name = "Patan Durbar Square",
        category = "Historical",
        district = "Lalitpur",
        province = "Bagmati",
        locality = "Patan",
        latitude = "27.6727",
        longitude = "85.3250",
        description = "Artistic heritage of Lalitpur.",
        significance = "Malla-era palace square.",
    )

    @Test
    fun `invalid form does not save and exposes field errors`() = runTest {
        val repository = FakePlaceRepository()
        val vm = AddPlaceViewModel(repository)

        vm.submit()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(UserPlaceError.REQUIRED, state.errors[UserPlaceField.NAME])
        assertEquals(UserPlaceError.REQUIRED, state.errors[UserPlaceField.DISTRICT])
        assertEquals(UserPlaceError.INVALID_LATITUDE, state.errors[UserPlaceField.LATITUDE])
        assertEquals(UserPlaceError.INVALID_LONGITUDE, state.errors[UserPlaceField.LONGITUDE])
        assertFalse(state.isSaving)
        assertNull(state.savedPlaceId)
        assertTrue(repository.addedDrafts.isEmpty())
    }

    @Test
    fun `valid form saves once and reports the new place id`() = runTest {
        val repository = FakePlaceRepository()
        val vm = AddPlaceViewModel(repository)

        vm.onFormChange(validForm())
        vm.submit()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.errors.isEmpty())
        assertFalse(state.isSaving)
        assertFalse(state.saveFailed)
        assertEquals("user-place-1", state.savedPlaceId)
        assertEquals(1, repository.addedDrafts.size)
        val draft = repository.addedDrafts.single()
        assertEquals("Patan Durbar Square", draft.name)
        assertEquals("Historical", draft.category)
        assertEquals("Lalitpur", draft.district)
        assertEquals(27.6727, draft.latitude, 0.000001)

        // A second submit after success must not add a duplicate.
        vm.submit()
        advanceUntilIdle()
        assertEquals(1, repository.addedDrafts.size)
    }

    @Test
    fun `editing a field clears only its error`() = runTest {
        val vm = AddPlaceViewModel(FakePlaceRepository())
        vm.submit()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.errors.containsKey(UserPlaceField.NAME))
        assertTrue(vm.uiState.value.errors.containsKey(UserPlaceField.DISTRICT))

        vm.onFormChange(vm.uiState.value.form.copy(name = "Patan"))

        val errors = vm.uiState.value.errors
        assertFalse(errors.containsKey(UserPlaceField.NAME))
        assertTrue(errors.containsKey(UserPlaceField.DISTRICT))
    }

    @Test
    fun `a failing save keeps the form and allows retry`() = runTest {
        val repository = FakePlaceRepository(addFailure = IllegalStateException("disk full"))
        val vm = AddPlaceViewModel(repository)

        vm.onFormChange(validForm())
        vm.submit()
        advanceUntilIdle()

        val failed = vm.uiState.value
        assertFalse(failed.isSaving)
        assertTrue(failed.saveFailed)
        assertNull(failed.savedPlaceId)
        assertEquals("Patan Durbar Square", failed.form.name)
        assertTrue(repository.addedDrafts.isEmpty())

        // Editing after a failure clears the error banner.
        vm.onFormChange(failed.form.copy(description = "Updated"))
        assertFalse(vm.uiState.value.saveFailed)
    }
}
