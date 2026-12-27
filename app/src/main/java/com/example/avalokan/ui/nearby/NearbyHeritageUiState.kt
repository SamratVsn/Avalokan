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

import com.example.avalokan.domain.location.GeoPoint
import com.example.avalokan.domain.location.NearbyPlace

/**
 * Everything the Nearby Heritage UI can show. Each failure has its own state
 * because each one needs a different action from the user:
 *  - not requested -> explain and ask,
 *  - denied -> ask again,
 *  - permanently denied -> open app settings,
 *  - services off -> open device location settings,
 *  - unavailable / error -> retry the one-shot request.
 */
sealed interface NearbyHeritageUiState {
    data object PermissionNotRequested : NearbyHeritageUiState
    data object PermissionDenied : NearbyHeritageUiState
    data object PermissionPermanentlyDenied : NearbyHeritageUiState
    data object LocationServicesDisabled : NearbyHeritageUiState
    data object LoadingLocation : NearbyHeritageUiState
    data object LocationUnavailable : NearbyHeritageUiState
    data object NoPlaces : NearbyHeritageUiState
    data class Error(val message: String? = null) : NearbyHeritageUiState

    /**
     * [places] are already filtered by [selectedCategory] and [radiusKm]; an
     * empty list here means the filters excluded everything (not that the
     * catalogue has no located places, which is [NoPlaces]).
     */
    data class Content(
        val places: List<NearbyPlace>,
        val categories: List<String>,
        val selectedCategory: String?,
        val radiusKm: Int?,
        val location: GeoPoint,
    ) : NearbyHeritageUiState
}
