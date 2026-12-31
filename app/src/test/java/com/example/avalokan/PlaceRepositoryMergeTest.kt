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

import com.example.avalokan.data.place.mergePlaces
import com.example.avalokan.domain.model.Place
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceRepositoryMergeTest {

    @Test
    fun `local user places are appended after curated places`() {
        val remote = listOf(
            Place(id = "patan-durbar", name = "Patan Durbar Square", description = ""),
            Place(id = "swayambhu", name = "Swayambhu", description = ""),
        )
        val local = listOf(
            Place(id = "user-1", name = "My Place", description = ""),
        )

        val merged = mergePlaces(remote, local)

        assertEquals(listOf("patan-durbar", "swayambhu", "user-1"), merged.map { it.id })
    }

    @Test
    fun `an empty local list leaves the curated order untouched`() {
        val remote = listOf(
            Place(id = "b", name = "B", description = ""),
            Place(id = "a", name = "A", description = ""),
        )

        assertEquals(remote, mergePlaces(remote, emptyList()))
    }

    @Test
    fun `a local place wins if its id collides with a cached place`() {
        val remote = listOf(
            Place(id = "same", name = "Curated", description = ""),
            Place(id = "other", name = "Other", description = ""),
        )
        val local = listOf(
            Place(id = "same", name = "Local", description = ""),
        )

        val merged = mergePlaces(remote, local)

        assertEquals(listOf("other", "same"), merged.map { it.id })
        assertEquals("Local", merged.last().name)
    }

    @Test
    fun `multiple local places keep their insertion order`() {
        val local = listOf(
            Place(id = "user-1", name = "One", description = ""),
            Place(id = "user-2", name = "Two", description = ""),
        )

        assertEquals(listOf("user-1", "user-2"), mergePlaces(emptyList(), local).map { it.id })
    }
}
