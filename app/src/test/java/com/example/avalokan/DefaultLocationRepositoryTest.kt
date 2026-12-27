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

import com.example.avalokan.data.location.DefaultLocationRepository
import com.example.avalokan.domain.location.GeoPoint
import com.example.avalokan.domain.location.LocationResult
import com.example.avalokan.domain.repository.LocationProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultLocationRepositoryTest {

    private class FakeProvider(
        var enabled: Boolean = true,
        var response: suspend () -> GeoPoint?,
    ) : LocationProvider {
        override fun isLocationEnabled(): Boolean = enabled
        override suspend fun getCurrentLocation(): GeoPoint? = response()
    }

    @Test
    fun `services disabled short-circuits without calling the provider`() = runTest {
        var called = false
        val repository = DefaultLocationRepository(
            FakeProvider(enabled = false) {
                called = true
                GeoPoint(27.7, 85.3)
            }
        )
        assertEquals(LocationResult.ServicesDisabled, repository.getCurrentLocation())
        assertTrue(!called)
    }

    @Test
    fun `success returns validated coordinates`() = runTest {
        val point = GeoPoint(27.6727, 85.3250)
        val repository = DefaultLocationRepository(FakeProvider { point })
        assertEquals(LocationResult.Success(point), repository.getCurrentLocation())
    }

    @Test
    fun `null location is mapped to unavailable`() = runTest {
        val repository = DefaultLocationRepository(FakeProvider { null })
        assertEquals(LocationResult.Unavailable, repository.getCurrentLocation())
    }

    @Test
    fun `invalid coordinates are mapped to unavailable`() = runTest {
        val repository = DefaultLocationRepository(FakeProvider { GeoPoint(95.0, 85.0) })
        assertEquals(LocationResult.Unavailable, repository.getCurrentLocation())
    }

    @Test
    fun `security exception is mapped to permission denied`() = runTest {
        val repository = DefaultLocationRepository(
            FakeProvider { throw SecurityException("denied") }
        )
        assertEquals(LocationResult.PermissionDenied, repository.getCurrentLocation())
    }

    @Test
    fun `unexpected exception is mapped to error`() = runTest {
        val repository = DefaultLocationRepository(
            FakeProvider { throw IllegalStateException("play services unavailable") }
        )
        val result = repository.getCurrentLocation()
        assertTrue(result is LocationResult.Error)
        assertEquals("play services unavailable", (result as LocationResult.Error).message)
    }

    @Test
    fun `timeout maps to unavailable and cancels the provider call`() = runTest {
        var cancelled = false
        val repository = DefaultLocationRepository(
            FakeProvider {
                try {
                    delay(Long.MAX_VALUE)
                    null
                } catch (e: CancellationException) {
                    cancelled = true
                    throw e
                }
            }
        )
        assertEquals(LocationResult.Unavailable, repository.getCurrentLocation())
        assertTrue(cancelled)
    }
}
