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

package com.example.avalokan.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.avalokan.R
import com.example.avalokan.domain.model.Place
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Nearby variant of [HeritageCard]: image, name, "Category · District" and the
 * distance line. Built on the existing card so Home and the Nearby screen keep
 * Avalokan's visual identity.
 */
@Composable
fun NearbyHeritageCard(
    place: Place,
    distanceMeters: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp? = null,
    cardContainer: Boolean = false,
    imageHeight: Dp = 110.dp,
    showSave: Boolean = false,
    isSaved: Boolean = false,
    onSaveClick: (() -> Unit)? = null,
) {
    HeritageCard(
        title = place.name.ifBlank { stringResource(R.string.untitled) },
        subtitle = nearbyPlaceMeta(place),
        description = distanceAwayLabel(distanceMeters),
        descriptionLines = 1,
        imageUrl = place.imageUrl,
        cardWidth = cardWidth,
        imageHeight = imageHeight,
        imageCorner = 24.dp,
        showSave = showSave,
        isSaved = isSaved,
        onSaveClick = onSaveClick,
        onCardClick = onClick,
        cardContainer = cardContainer,
        modifier = modifier,
    )
}

/** "Historical · Lalitpur", falling back to locality/meta when district is blank. */
@Composable
fun nearbyPlaceMeta(place: Place): String {
    val category = place.category.trim()
    val location = place.district.trim()
        .ifBlank { place.locality.trim() }
        .ifBlank { place.meta.trim() }
    val parts = listOf(category, location).filter { it.isNotEmpty() }
    return parts.joinToString(" · ").ifBlank { stringResource(R.string.no_location) }
}

/** Human-readable distance: metres below 1 km, one-decimal kilometres above. */
@Composable
fun distanceAwayLabel(distanceMeters: Double): String {
    if (!distanceMeters.isFinite() || distanceMeters < 0.0) {
        return stringResource(R.string.distance_unknown)
    }
    val roundedMeters = distanceMeters.roundToInt()
    return if (roundedMeters < 1_000) {
        stringResource(R.string.distance_meters_away, roundedMeters)
    } else {
        val km = String.format(Locale.getDefault(), "%.1f", distanceMeters / 1_000.0)
        stringResource(R.string.distance_km_away, km)
    }
}
