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

package com.example.avalokan.ui.addplace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.avalokan.domain.model.UserPlaceError
import com.example.avalokan.domain.model.UserPlaceField
import com.example.avalokan.domain.model.UserPlaceForm
import com.example.avalokan.domain.model.validateUserPlaceForm
import com.example.avalokan.domain.repository.PlaceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddPlaceUiState(
    val form: UserPlaceForm = UserPlaceForm(),
    val errors: Map<UserPlaceField, UserPlaceError> = emptyMap(),
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val savedPlaceId: String? = null,
)

@HiltViewModel
class AddPlaceViewModel @Inject constructor(
    private val placeRepository: PlaceRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddPlaceUiState())
    val uiState: StateFlow<AddPlaceUiState> = _uiState.asStateFlow()

    fun onFormChange(form: UserPlaceForm) {
        _uiState.update { current ->
            val old = current.form
            val changed = buildList {
                if (form.name != old.name) add(UserPlaceField.NAME)
                if (form.category != old.category) add(UserPlaceField.CATEGORY)
                if (form.district != old.district) add(UserPlaceField.DISTRICT)
                if (form.latitude != old.latitude) add(UserPlaceField.LATITUDE)
                if (form.longitude != old.longitude) add(UserPlaceField.LONGITUDE)
            }
            current.copy(
                form = form,
                errors = current.errors - changed.toSet(),
                saveFailed = false,
            )
        }
    }

    fun onCategorySelect(category: String) {
        _uiState.update { current ->
            current.copy(
                form = current.form.copy(category = category),
                errors = current.errors - UserPlaceField.CATEGORY,
                saveFailed = false,
            )
        }
    }

    fun submit() {
        val current = _uiState.value
        if (current.isSaving || current.savedPlaceId != null) return
        val result = validateUserPlaceForm(current.form)
        val draft = result.draft
        if (!result.isValid || draft == null) {
            _uiState.update { it.copy(errors = result.errors, saveFailed = false) }
            return
        }
        _uiState.update { it.copy(isSaving = true, errors = emptyMap(), saveFailed = false) }
        viewModelScope.launch {
            try {
                val place = placeRepository.addUserPlace(draft)
                _uiState.update { it.copy(isSaving = false, savedPlaceId = place.id) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }
}
