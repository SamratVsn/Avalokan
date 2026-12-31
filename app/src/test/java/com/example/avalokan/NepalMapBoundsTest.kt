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
import com.example.avalokan.ui.map.NepalBounds
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NepalMapBoundsTest {

    @Test
    fun `major Nepali cities and heritage sites are inside the map bounds`() {
        assertTrue(NepalBounds.contains(GeoPoint(27.7172, 85.3240))) // Kathmandu
        assertTrue(NepalBounds.contains(GeoPoint(27.6727, 85.3250))) // Patan
        assertTrue(NepalBounds.contains(GeoPoint(28.2096, 83.9856))) // Pokhara
        assertTrue(NepalBounds.contains(GeoPoint(27.9881, 86.9250))) // Everest
        assertTrue(NepalBounds.contains(GeoPoint(29.5936, 80.5184))) // Far-west Nepal
        assertTrue(NepalBounds.contains(GeoPoint(26.6420, 88.0800))) // Far-east Nepal
    }

    @Test
    fun `places outside Nepal are excluded`() {
        assertFalse(NepalBounds.contains(GeoPoint(28.6139, 77.2090))) // Delhi
        assertFalse(NepalBounds.contains(GeoPoint(29.6520, 91.1721))) // Lhasa
        assertFalse(NepalBounds.contains(GeoPoint(22.5726, 88.3639))) // Kolkata
    }

    @Test
    fun `missing or invalid coordinates are excluded`() {
        assertFalse(NepalBounds.contains(GeoPoint(28.0, 84.0).copy(latitude = Double.NaN)))
        assertFalse(NepalBounds.contains(GeoPoint(28.0, 84.0).copy(longitude = Double.POSITIVE_INFINITY)))
        assertFalse(NepalBounds.contains(latitude = null, longitude = 84.0))
        assertFalse(NepalBounds.contains(latitude = 28.0, longitude = null))
    }
}
