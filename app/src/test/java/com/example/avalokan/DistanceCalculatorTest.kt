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

import com.example.avalokan.domain.location.DistanceCalculator
import com.example.avalokan.domain.location.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceCalculatorTest {

    private val calculator = DistanceCalculator()

    @Test
    fun `identical coordinates have zero distance`() {
        val point = GeoPoint(27.6727, 85.3250)
        assertEquals(0.0, calculator.distanceMeters(point, point), 1e-9)
    }

    @Test
    fun `one degree of latitude is about 111 km`() {
        val distance = calculator.distanceMeters(GeoPoint(0.0, 0.0), GeoPoint(1.0, 0.0))
        assertEquals(111_194.93, distance, 1.0)
    }

    @Test
    fun `one degree of longitude at the equator matches one degree of latitude`() {
        val latitudeDegree = calculator.distanceMeters(GeoPoint(0.0, 0.0), GeoPoint(1.0, 0.0))
        val longitudeDegree = calculator.distanceMeters(GeoPoint(0.0, 0.0), GeoPoint(0.0, 1.0))
        assertEquals(latitudeDegree, longitudeDegree, 1e-6)
    }

    @Test
    fun `longitude degrees shrink toward the poles unlike Euclidean distance`() {
        val equator = calculator.distanceMeters(GeoPoint(0.0, 0.0), GeoPoint(0.0, 1.0))
        val nearPole = calculator.distanceMeters(GeoPoint(89.0, 0.0), GeoPoint(89.0, 1.0))
        assertTrue(nearPole < equator / 10.0)
    }

    @Test
    fun `nearby heritage sites in Kathmandu Valley`() {
        // Patan Durbar Square to Kathmandu Durbar Square, ~3.89 km.
        val distance = calculator.distanceMeters(
            GeoPoint(27.6727, 85.3250),
            GeoPoint(27.7041, 85.3076),
        )
        assertEquals(3_889.2, distance, 2.0)
    }

    @Test
    fun `distant cities across Nepal`() {
        // Kathmandu Durbar Square to Pokhara, ~141.5 km great-circle.
        val distance = calculator.distanceMeters(
            GeoPoint(27.7041, 85.3076),
            GeoPoint(28.2096, 83.9856),
        )
        assertEquals(141_487.8, distance, 10.0)
    }

    @Test
    fun `distance is symmetric`() {
        val a = GeoPoint(27.6727, 85.3250)
        val b = GeoPoint(28.2096, 83.9856)
        assertEquals(calculator.distanceMeters(a, b), calculator.distanceMeters(b, a), 1e-9)
    }
}
