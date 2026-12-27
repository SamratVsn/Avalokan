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

package com.example.avalokan.domain.location

import com.example.avalokan.domain.model.Place
import javax.inject.Inject

/**
 * Pure rule set for "what is near me":
 *  - drop places or a user location with missing/invalid coordinates,
 *  - measure every remaining place with Haversine,
 *  - sort nearest first (ties broken by name/id so results are deterministic),
 *  - optionally filter by category and radius.
 *
 * [rank] and [filter] are separate so the ViewModel can compute the distance
 * list once, derive the available category chips from it, and then re-filter
 * in memory when the user taps a chip without recalculating every distance.
 */
class GetNearbyHeritageUseCase @Inject constructor(
    private val distanceCalculator: DistanceCalculator,
) {
    /** Ranks [places] by distance from [origin], excluding invalid coordinates. */
    fun rank(places: List<Place>, origin: GeoPoint?): List<NearbyPlace> {
        if (origin == null || !origin.isValid) return emptyList()

        return places.mapNotNull { place ->
            val destination = place.geoPointOrNull() ?: return@mapNotNull null
            val distance = distanceCalculator.distanceMeters(origin, destination)
            if (distance.isFinite()) NearbyPlace(place, distance) else null
        }.sortedWith(
            compareBy<NearbyPlace> { it.distanceMeters }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.place.name }
                .thenBy { it.place.id }
        )
    }

    /**
     * Applies the optional category (case-insensitive) and radius filters to an
     * already-ranked list. [radiusMeters] is inclusive; null means no limit.
     */
    fun filter(
        nearby: List<NearbyPlace>,
        category: String? = null,
        radiusMeters: Double? = null,
    ): List<NearbyPlace> {
        val wantedCategory = category?.trim()?.takeIf { it.isNotEmpty() }
        val maxDistance = radiusMeters?.takeIf { it.isFinite() && it >= 0.0 }
        return nearby.filter { item ->
            val categoryMatches = wantedCategory == null ||
                item.place.category.trim().equals(wantedCategory, ignoreCase = true)
            val radiusMatches = maxDistance == null || item.distanceMeters <= maxDistance
            categoryMatches && radiusMatches
        }
    }

    operator fun invoke(
        places: List<Place>,
        origin: GeoPoint?,
        category: String? = null,
        radiusMeters: Double? = null,
    ): List<NearbyPlace> = filter(rank(places, origin), category, radiusMeters)
}

private fun Place.geoPointOrNull(): GeoPoint? {
    val lat = latitude ?: return null
    val lon = longitude ?: return null
    return GeoPoint(lat, lon).takeIf { it.isValid }
}
