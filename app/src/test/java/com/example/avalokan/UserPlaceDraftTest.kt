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

import com.example.avalokan.domain.model.Place
import com.example.avalokan.domain.model.UserPlaceError
import com.example.avalokan.domain.model.UserPlaceField
import com.example.avalokan.domain.model.UserPlaceForm
import com.example.avalokan.domain.model.toPlace
import com.example.avalokan.domain.model.userPlaceFromStored
import com.example.avalokan.domain.model.validateUserPlaceForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserPlaceDraftTest {

    private fun validForm() = UserPlaceForm(
        name = "  Patan Durbar Square  ",
        category = "historical",
        district = "  Lalitpur ",
        province = " Bagmati ",
        locality = " Patan ",
        latitude = " 27.6727 ",
        longitude = "85.3250",
        description = "  Artistic heritage of Lalitpur.  ",
        significance = "  Malla-era palace square. ",
    )

    @Test
    fun `valid form trims values and normalises the category`() {
        val result = validateUserPlaceForm(validForm())

        assertTrue(result.isValid)
        val draft = result.draft
        assertNotNull(draft)
        draft!!
        assertEquals("Patan Durbar Square", draft.name)
        assertEquals("Historical", draft.category)
        assertEquals("Lalitpur", draft.district)
        assertEquals("Bagmati", draft.province)
        assertEquals("Patan", draft.locality)
        assertEquals(27.6727, draft.latitude, 0.000001)
        assertEquals(85.3250, draft.longitude, 0.000001)
        assertEquals("Artistic heritage of Lalitpur.", draft.description)
        assertEquals("Malla-era palace square.", draft.significance)
    }

    @Test
    fun `blank required fields are reported per field`() {
        val result = validateUserPlaceForm(
            UserPlaceForm(
                name = "   ",
                category = "",
                district = "",
                latitude = "",
                longitude = "",
            )
        )

        assertFalse(result.isValid)
        assertNull(result.draft)
        assertEquals(UserPlaceError.REQUIRED, result.errors[UserPlaceField.NAME])
        assertEquals(UserPlaceError.UNKNOWN_CATEGORY, result.errors[UserPlaceField.CATEGORY])
        assertEquals(UserPlaceError.REQUIRED, result.errors[UserPlaceField.DISTRICT])
        assertEquals(UserPlaceError.INVALID_LATITUDE, result.errors[UserPlaceField.LATITUDE])
        assertEquals(UserPlaceError.INVALID_LONGITUDE, result.errors[UserPlaceField.LONGITUDE])
    }

    @Test
    fun `out of range and non numeric coordinates are rejected`() {
        val outOfRange = validateUserPlaceForm(
            validForm().copy(latitude = "90.1", longitude = "-180.1")
        )
        assertEquals(UserPlaceError.INVALID_LATITUDE, outOfRange.errors[UserPlaceField.LATITUDE])
        assertEquals(UserPlaceError.INVALID_LONGITUDE, outOfRange.errors[UserPlaceField.LONGITUDE])

        val junk = validateUserPlaceForm(validForm().copy(latitude = "north", longitude = "east"))
        assertEquals(UserPlaceError.INVALID_LATITUDE, junk.errors[UserPlaceField.LATITUDE])
        assertEquals(UserPlaceError.INVALID_LONGITUDE, junk.errors[UserPlaceField.LONGITUDE])
    }

    @Test
    fun `boundary coordinates and an unknown category are handled correctly`() {
        val boundaries = validateUserPlaceForm(
            validForm().copy(category = "Spiritual", latitude = "-90", longitude = "180")
        )
        assertTrue(boundaries.isValid)
        assertEquals("Spiritual", boundaries.draft!!.category)

        val unknown = validateUserPlaceForm(validForm().copy(category = "Made Up"))
        assertEquals(UserPlaceError.UNKNOWN_CATEGORY, unknown.errors[UserPlaceField.CATEGORY])
    }

    @Test
    fun `optional prose fields may be blank and long input is truncated`() {
        val minimal = validateUserPlaceForm(
            UserPlaceForm(
                name = "A".repeat(130),
                category = "Nature",
                district = "D".repeat(2_100),
                latitude = "27.7",
                longitude = "85.3",
            )
        )
        assertTrue(minimal.isValid)
        val draft = minimal.draft!!
        assertEquals(120, draft.name.length)
        assertEquals(2_000, draft.district.length)
        assertEquals("", draft.description)
        assertEquals("", draft.significance)
        assertEquals("", draft.province)
        assertEquals("", draft.locality)
    }

    @Test
    fun `draft becomes an honest unverified place with no invented metadata`() {
        val draft = validateUserPlaceForm(validForm()).draft!!
        val place = draft.toPlace("user-1")

        assertEquals("user-1", place.id)
        assertEquals("Patan Durbar Square", place.name)
        assertEquals("Patan • Lalitpur • Bagmati", place.meta)
        assertEquals("Historical", place.category)
        assertEquals("Patan", place.locality)
        assertEquals("Lalitpur", place.district)
        assertEquals("Bagmati", place.province)
        assertEquals(27.6727, place.latitude!!, 0.000001)
        assertEquals(85.3250, place.longitude!!, 0.000001)

        assertEquals(Place.ADDED_BY_YOU_SOURCE, place.sourceLabel)
        assertEquals("Added by you", place.sourceLabel)
        assertEquals(Place.UNVERIFIED_STATUS, place.verificationStatus)
        assertEquals("UNVERIFIED", place.verificationStatus)
        assertTrue(place.isAddedByYou)
        // Unverified entries must never look curated or rated.
        assertEquals("", place.rating)
        assertEquals("", place.badge)
        assertEquals("", place.primaryCategory)
        assertTrue(place.typologies.isEmpty())
        assertTrue(place.tags.isEmpty())
        assertTrue(place.badges().isEmpty())
        assertNull(place.sourcedRating)
        assertFalse(place.canShowPracticalInfo)
    }

    @Test
    fun `stored user places keep the same provenance rules`() {
        val place = userPlaceFromStored(
            id = "user-2",
            name = "Quiet Hill Shrine",
            description = "",
            category = "Spiritual",
            province = "",
            district = "Kaski",
            locality = "Sarangkot",
            significance = "",
            latitude = 28.245,
            longitude = 83.949,
        )

        assertEquals("Sarangkot • Kaski", place.meta)
        assertTrue(place.isAddedByYou)
        assertEquals(Place.ADDED_BY_YOU_SOURCE, place.sourceLabel)
        assertEquals(Place.UNVERIFIED_STATUS, place.verificationStatus)
        assertFalse(place.canShowPracticalInfo)
        assertNull(place.latitude?.takeIf { it != 28.245 })
        assertNull(place.longitude?.takeIf { it != 83.949 })
    }

    @Test
    fun `meta skips blank and duplicate location parts`() {
        val draft = validateUserPlaceForm(
            validForm().copy(province = "Lalitpur", locality = "")
        ).draft!!
        val place = draft.toPlace("user-3")

        assertEquals("Lalitpur", place.meta)
    }
}
