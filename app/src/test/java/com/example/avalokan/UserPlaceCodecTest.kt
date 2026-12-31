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

import com.example.avalokan.data.local.UserPlaceCodec
import com.example.avalokan.domain.model.Place
import com.example.avalokan.domain.model.UserPlaceForm
import com.example.avalokan.domain.model.toPlace
import com.example.avalokan.domain.model.validateUserPlaceForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserPlaceCodecTest {

    private fun place(
        id: String,
        name: String = "Patan Durbar Square",
        description: String = "Artistic heritage.",
        category: String = "Historical",
        province: String = "Bagmati",
        district: String = "Lalitpur",
        locality: String = "Patan",
        significance: String = "Palace square.",
        latitude: Double? = 27.6727,
        longitude: Double? = 85.3250,
    ) = Place(
        id = id,
        name = name,
        description = description,
        meta = listOf(locality, district, province).filter { it.isNotBlank() }.joinToString(" • "),
        category = category,
        province = province,
        district = district,
        locality = locality,
        significance = significance,
        latitude = latitude,
        longitude = longitude,
        sourceLabel = Place.ADDED_BY_YOU_SOURCE,
        verificationStatus = Place.UNVERIFIED_STATUS,
    )

    @Test
    fun `encode and decode round trip preserves every stored field`() {
        val places = listOf(
            place("user-1"),
            place(
                id = "user-2",
                name = "माया देवी मन्दिर",
                description = "Line one\nLine two",
                category = "Spiritual",
                province = "Bagmati",
                district = "Kathmandu",
                locality = "Kashmere Gate",
                significance = "100% local + community | shared",
                latitude = 27.6937,
                longitude = 85.3098,
            ),
        )

        val decoded = UserPlaceCodec.decode(UserPlaceCodec.encode(places))

        assertEquals(places.size, decoded.size)
        places.zip(decoded).forEach { (expected, actual) ->
            assertEquals(expected.id, actual.id)
            assertEquals(expected.name, actual.name)
            assertEquals(expected.description, actual.description)
            assertEquals(expected.category, actual.category)
            assertEquals(expected.province, actual.province)
            assertEquals(expected.district, actual.district)
            assertEquals(expected.locality, actual.locality)
            assertEquals(expected.significance, actual.significance)
            assertEquals(expected.latitude, actual.latitude)
            assertEquals(expected.longitude, actual.longitude)
            assertEquals(expected.meta, actual.meta)
            assertEquals(Place.ADDED_BY_YOU_SOURCE, actual.sourceLabel)
            assertEquals(Place.UNVERIFIED_STATUS, actual.verificationStatus)
            assertTrue(actual.isAddedByYou)
        }
    }

    @Test
    fun `delimiters and percent signs in names cannot corrupt record boundaries`() {
        val place = place(
            id = "user-3",
            name = "Shrine | 100% + Care",
            description = "v1|second|line",
            significance = "a=1&b=2",
        )

        val encoded = UserPlaceCodec.encode(listOf(place))
        assertEquals(1, encoded.lines().size)
        assertTrue('|' in encoded) // field separators remain, but values are escaped

        val decoded = UserPlaceCodec.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals(place.name, decoded.first().name)
        assertEquals(place.description, decoded.first().description)
        assertEquals(place.significance, decoded.first().significance)
    }

    @Test
    fun `records with missing or out of range coordinates are treated as corrupt`() {
        val good = UserPlaceCodec.encode(listOf(place("user-good")))
        val raw = listOf(
            "v1|user-no-coords|Name|desc|Historical|Bagmati|Lalitpur|Patan|sig||",
            "v1|user-junk-coords|Name|desc|Historical|Bagmati|Lalitpur|Patan|sig|north|east",
            "v1|user-out-of-range|Name|desc|Historical|Bagmati|Lalitpur|Patan|sig|91|85.3",
            good,
        ).joinToString("\n")

        val decoded = UserPlaceCodec.decode(raw)

        assertEquals(listOf("user-good"), decoded.map { it.id })
    }

    @Test
    fun `blank and corrupt lines are skipped without dropping valid records`() {
        val good = UserPlaceCodec.encode(listOf(place("user-good")))
        val raw = listOf(
            "",
            "   ",
            "v2|user-old|name|description|Historical|Bagmati|Lalitpur|Patan|sig|27.6|85.3",
            "v1|only|three",
            "v1|user-malformed|%ZZ|description|Historical|Bagmati|Lalitpur|Patan|sig|27.6|85.3",
            "v1||name|description|Historical|Bagmati|Lalitpur|Patan|sig|27.6|85.3",
            good,
        ).joinToString("\n")

        val decoded = UserPlaceCodec.decode(raw)

        assertEquals(listOf("user-good"), decoded.map { it.id })
    }

    @Test
    fun `empty or null input decodes to an empty list`() {
        assertTrue(UserPlaceCodec.decode(null).isEmpty())
        assertTrue(UserPlaceCodec.decode("").isEmpty())
        assertTrue(UserPlaceCodec.decode(" \n \n").isEmpty())
    }

    @Test
    fun `encoded place keeps the honest provenance of the draft`() {
        val draft = validateUserPlaceForm(
            UserPlaceForm(
                name = "My Place",
                category = "Cultural",
                district = "Kaski",
                latitude = "28.2",
                longitude = "83.9",
            )
        ).draft!!

        val encoded = UserPlaceCodec.encode(listOf(draft.toPlace("user-5")))
        val decoded = UserPlaceCodec.decode(encoded).single()

        assertEquals(Place.ADDED_BY_YOU_SOURCE, decoded.sourceLabel)
        assertEquals(Place.UNVERIFIED_STATUS, decoded.verificationStatus)
        assertTrue(decoded.isAddedByYou)
        assertEquals("", decoded.rating)
        assertTrue(decoded.badges().isEmpty())
    }
}
