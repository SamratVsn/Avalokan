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

package com.example.avalokan.ui.map

import com.example.avalokan.domain.location.GeoPoint

/**
 * Geographic bounds that keep the map centred on Nepal. The small margin around
 * the country's borders lets markers sit on the edge without clipping.
 */
internal data class NepalMapBounds(
    val south: Double = 26.20,
    val west: Double = 79.90,
    val north: Double = 30.55,
    val east: Double = 88.55,
) {
    val centerLatitude: Double get() = (south + north) / 2.0
    val centerLongitude: Double get() = (west + east) / 2.0

    fun contains(latitude: Double?, longitude: Double?): Boolean {
        if (latitude == null || longitude == null) return false
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        return latitude in south..north && longitude in west..east
    }

    fun contains(point: GeoPoint): Boolean = contains(point.latitude, point.longitude)
}

internal val NepalBounds = NepalMapBounds()

/**
 * Zoom levels that keep the viewport focused on Nepal rather than the wider
 * region. The minimum allows the full country width to fit on a phone screen.
 */
internal const val NEPAL_MIN_ZOOM = 5.0
internal const val NEPAL_OVERVIEW_ZOOM = 6.0
internal const val NEPAL_LOCATION_ZOOM = 12.0
internal const val NEPAL_MAX_ZOOM = 18.5
