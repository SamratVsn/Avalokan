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

package com.example.avalokan.data.location

import com.example.avalokan.domain.location.LocationResult
import com.example.avalokan.domain.repository.LocationProvider
import com.example.avalokan.domain.repository.LocationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Turns the raw provider call into a safe, bounded, one-shot request:
 *  - refuses to start if location services are off,
 *  - cancels the provider request after [LOCATION_TIMEOUT_MS],
 *  - validates the returned coordinates,
 *  - maps Android/Play Services failures to domain [LocationResult]s.
 */
class DefaultLocationRepository @Inject constructor(
    private val provider: LocationProvider,
) : LocationRepository {

    override fun isLocationEnabled(): Boolean = provider.isLocationEnabled()

    override suspend fun getCurrentLocation(): LocationResult {
        if (!provider.isLocationEnabled()) return LocationResult.ServicesDisabled

        return try {
            val point = withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
                provider.getCurrentLocation()
            }
            when {
                point == null -> LocationResult.Unavailable
                !point.isValid -> LocationResult.Unavailable
                else -> LocationResult.Success(point)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            LocationResult.PermissionDenied
        } catch (e: Exception) {
            LocationResult.Error(e.message)
        }
    }

    companion object {
        /** A cold GPS fix can take a few seconds, but never keep the user waiting forever. */
        const val LOCATION_TIMEOUT_MS = 12_000L
    }
}
