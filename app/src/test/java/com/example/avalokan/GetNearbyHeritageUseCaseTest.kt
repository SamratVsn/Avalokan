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

import com.example.avalokan.domain.location.GeoPoint
import com.example.avalokan.domain.location.GetNearbyHeritageUseCase
import com.example.avalokan.domain.location.DistanceCalculator
import com.example.avalokan.domain.model.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GetNearbyHeritageUseCaseTest {

    private val useCase = GetNearbyHeritageUseCase(DistanceCalculator())
    private val patan = GeoPoint(27.6727, 85.3250)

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
        latitude = latitude,
        longitude = longitude,
    )

    private val near = place("near", "Patan Durbar Square", "Historical", 27.6727, 85.3250)
    private val kathmandu = place("kathmandu", "Kathmandu Durbar Square", "Historical", 27.7041, 85.3076)
    private val swayambhu = place("swayambhu", "Swayambhu", "Cultural", 27.7149, 85.2906)
    private val boudha = place("boudha", "Boudha Stupa", "Spiritual", 27.7215, 85.3620)

    @Test
    fun `empty heritage list returns empty`() {
        assertTrue(useCase.rank(emptyList(), patan).isEmpty())
        assertTrue(useCase(emptyList(), patan).isEmpty())
    }

    @Test
    fun `missing user location returns empty`() {
        assertTrue(useCase.rank(listOf(near, kathmandu), null).isEmpty())
        assertTrue(useCase(listOf(near, kathmandu), null).isEmpty())
    }

    @Test
    fun `invalid user location returns empty`() {
        assertTrue(useCase.rank(listOf(near), GeoPoint(91.0, 85.0)).isEmpty())
        assertTrue(useCase.rank(listOf(near), GeoPoint(27.0, 181.0)).isEmpty())
        assertTrue(useCase.rank(listOf(near), GeoPoint(Double.NaN, 85.0)).isEmpty())
    }

    @Test
    fun `places with missing or invalid coordinates are excluded`() {
        val invalid = listOf(
            place("no-lat", latitude = null, longitude = 85.3),
            place("no-lon", latitude = 27.7, longitude = null),
            place("lat-too-high", latitude = 91.0, longitude = 85.3),
            place("lon-too-low", latitude = 27.7, longitude = -181.0),
            place("nan", latitude = Double.NaN, longitude = 85.3),
            place("infinite", latitude = 27.7, longitude = Double.POSITIVE_INFINITY),
        )
        val ranked = useCase.rank(invalid + near, patan)
        assertEquals(listOf("near"), ranked.map { it.place.id })
    }

    @Test
    fun `places are sorted by ascending distance`() {
        val ranked = useCase.rank(listOf(boudha, swayambhu, kathmandu, near), patan)
        assertEquals(
            listOf("near", "kathmandu", "swayambhu", "boudha"),
            ranked.map { it.place.id },
        )
        assertEquals(0.0, ranked.first().distanceMeters, 1e-9)
        assertTrue(ranked.zipWithNext().all { (a, b) -> a.distanceMeters <= b.distanceMeters })
    }

    @Test
    fun `equal distances are ordered deterministically by name then id`() {
        val b = place("b", "Beta", latitude = 27.68, longitude = 85.33)
        val a = place("a", "Alpha", latitude = 27.68, longitude = 85.33)
        val ranked = useCase.rank(listOf(b, a), patan)
        assertEquals(listOf("a", "b"), ranked.map { it.place.id })
    }

    @Test
    fun `radius filtering keeps places inside and on the boundary`() {
        val ranked = useCase.rank(listOf(near, kathmandu, swayambhu, boudha), patan)

        val withinFiveKm = useCase.filter(ranked, radiusMeters = 5_000.0)
        assertEquals(listOf("near", "kathmandu"), withinFiveKm.map { it.place.id })

        val atZero = useCase.filter(ranked, radiusMeters = 0.0)
        assertEquals(listOf("near"), atZero.map { it.place.id })

        // Inclusive boundary: the exact distance must still be included.
        val exact = useCase.filter(ranked, radiusMeters = ranked.first().distanceMeters)
        assertEquals(listOf("near"), exact.map { it.place.id })
    }

    @Test
    fun `null radius means no distance limit`() {
        val ranked = useCase.rank(listOf(near, kathmandu, swayambhu, boudha), patan)
        assertEquals(4, useCase.filter(ranked, radiusMeters = null).size)
    }

    @Test
    fun `category filtering is case-insensitive and optional`() {
        val ranked = useCase.rank(listOf(near, kathmandu, swayambhu, boudha), patan)

        val cultural = useCase.filter(ranked, category = "cultural")
        assertEquals(listOf("swayambhu"), cultural.map { it.place.id })

        val all = useCase.filter(ranked, category = null)
        assertEquals(4, all.size)

        val blank = useCase.filter(ranked, category = "   ")
        assertEquals(4, blank.size)

        val unknown = useCase.filter(ranked, category = "Adventure")
        assertTrue(unknown.isEmpty())
    }

    @Test
    fun `invoke combines ranking with category and radius filters`() {
        val places = listOf(boudha, swayambhu, kathmandu, near)

        val result = useCase(
            places = places,
            origin = patan,
            category = "Historical",
            radiusMeters = 5_000.0,
        )

        assertEquals(listOf("near", "kathmandu"), result.map { it.place.id })
    }
}
