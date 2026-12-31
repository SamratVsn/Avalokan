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

package com.example.avalokan.domain.model

/** Broad editorial buckets a user-added place can choose from. */
val UserPlaceCategories: List<String> = listOf(
    "Historical",
    "Cultural",
    "Spiritual",
    "Nature",
    "Adventure",
)

/** Validated, trimmed values ready to be persisted as a user-added place. */
data class UserPlaceDraft(
    val name: String,
    val category: String,
    val district: String,
    val latitude: Double,
    val longitude: Double,
    val description: String = "",
    val significance: String = "",
    val province: String = "",
    val locality: String = "",
)

/** Raw form values before validation. */
data class UserPlaceForm(
    val name: String = "",
    val category: String = UserPlaceCategories.first(),
    val district: String = "",
    val province: String = "",
    val locality: String = "",
    val latitude: String = "",
    val longitude: String = "",
    val description: String = "",
    val significance: String = "",
)

enum class UserPlaceField {
    NAME,
    CATEGORY,
    DISTRICT,
    LATITUDE,
    LONGITUDE,
}

enum class UserPlaceError {
    REQUIRED,
    UNKNOWN_CATEGORY,
    INVALID_LATITUDE,
    INVALID_LONGITUDE,
}

data class UserPlaceValidationResult(
    val draft: UserPlaceDraft? = null,
    val errors: Map<UserPlaceField, UserPlaceError> = emptyMap(),
) {
    val isValid: Boolean get() = draft != null && errors.isEmpty()
}

private const val MAX_NAME_LENGTH = 120
private const val MAX_TEXT_LENGTH = 2_000

/**
 * Pure validation for the Add Place form. Required fields are name, category,
 * district, and valid latitude/longitude; prose fields are optional.
 */
fun validateUserPlaceForm(form: UserPlaceForm): UserPlaceValidationResult {
    val errors = mutableMapOf<UserPlaceField, UserPlaceError>()
    val name = form.name.trim()
    val district = form.district.trim()
    val category = UserPlaceCategories.firstOrNull {
        it.equals(form.category.trim(), ignoreCase = true)
    }

    if (name.isEmpty()) errors[UserPlaceField.NAME] = UserPlaceError.REQUIRED
    if (category == null) errors[UserPlaceField.CATEGORY] = UserPlaceError.UNKNOWN_CATEGORY
    if (district.isEmpty()) errors[UserPlaceField.DISTRICT] = UserPlaceError.REQUIRED

    val latitude = form.latitude.trim().toDoubleOrNull()
    val longitude = form.longitude.trim().toDoubleOrNull()
    if (latitude == null || !latitude.isFinite() || latitude !in -90.0..90.0) {
        errors[UserPlaceField.LATITUDE] = UserPlaceError.INVALID_LATITUDE
    }
    if (longitude == null || !longitude.isFinite() || longitude !in -180.0..180.0) {
        errors[UserPlaceField.LONGITUDE] = UserPlaceError.INVALID_LONGITUDE
    }

    if (errors.isNotEmpty()) return UserPlaceValidationResult(errors = errors)
    return UserPlaceValidationResult(
        draft = UserPlaceDraft(
            name = name.take(MAX_NAME_LENGTH),
            category = category!!,
            district = district.take(MAX_TEXT_LENGTH),
            latitude = latitude!!,
            longitude = longitude!!,
            description = form.description.trim().take(MAX_TEXT_LENGTH),
            significance = form.significance.trim().take(MAX_TEXT_LENGTH),
            province = form.province.trim().take(MAX_TEXT_LENGTH),
            locality = form.locality.trim().take(MAX_TEXT_LENGTH),
        )
    )
}

/**
 * Builds the domain place with honest provenance. User-added entries are never
 * given a rating, verification badge, or curated classification.
 */
fun UserPlaceDraft.toPlace(id: String): Place {
    val meta = listOf(locality, district, province)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" • ")
    return Place(
        id = id,
        name = name,
        description = description,
        meta = meta,
        category = category,
        province = province,
        district = district,
        latitude = latitude,
        longitude = longitude,
        significance = significance,
        locality = locality,
        sourceLabel = Place.ADDED_BY_YOU_SOURCE,
        verificationStatus = Place.UNVERIFIED_STATUS,
    )
}

/**
 * Rebuilds a persisted user place from its encoded fields. Kept next to
 * [toPlace] so stored and newly added entries share the same provenance rules.
 */
fun userPlaceFromStored(
    id: String,
    name: String,
    description: String,
    category: String,
    province: String,
    district: String,
    locality: String,
    significance: String,
    latitude: Double?,
    longitude: Double?,
): Place = Place(
    id = id,
    name = name,
    description = description,
    meta = listOf(locality, district, province)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" • "),
    category = category,
    province = province,
    district = district,
    latitude = latitude,
    longitude = longitude,
    significance = significance,
    locality = locality,
    sourceLabel = Place.ADDED_BY_YOU_SOURCE,
    verificationStatus = Place.UNVERIFIED_STATUS,
)
