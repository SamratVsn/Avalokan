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
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR
 * A PARTICULAR PURPOSE. See the GNU Affero General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with Avalokan. If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package com.example.avalokan

import com.example.avalokan.data.user.LibrarySyncAction
import com.example.avalokan.data.user.UserLibrary
import com.example.avalokan.data.user.decideLibrarySync
import com.example.avalokan.data.user.mergeUserLibraries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserLibrarySyncTest {

    @Test
    fun `missing remote document pushes a non-empty local library`() {
        val local = UserLibrary(savedPlaceIds = setOf("patan-durbar"), updatedAt = 10L)
        assertEquals(LibrarySyncAction.PUSH_LOCAL, decideLibrarySync(local, null))
    }

    @Test
    fun `missing remote document and empty local does nothing`() {
        assertEquals(LibrarySyncAction.NONE, decideLibrarySync(UserLibrary(), null))
    }

    @Test
    fun `newer remote snapshot is applied over older local content`() {
        val local = UserLibrary(savedPlaceIds = setOf("patan-durbar"), updatedAt = 10L)
        val remote = UserLibrary(savedPlaceIds = setOf("swayambhu"), updatedAt = 20L)
        assertEquals(LibrarySyncAction.APPLY_REMOTE, decideLibrarySync(local, remote))
    }

    @Test
    fun `newer local snapshot is pushed over older remote content`() {
        val local = UserLibrary(favoriteEventIds = setOf("heritage-walk"), updatedAt = 30L)
        val remote = UserLibrary(favoriteEventIds = setOf("dashain-festival"), updatedAt = 20L)
        assertEquals(LibrarySyncAction.PUSH_LOCAL, decideLibrarySync(local, remote))
    }

    @Test
    fun `identical collections need no sync even at different timestamps`() {
        val local = UserLibrary(savedPlaceIds = setOf("patan-durbar"), updatedAt = 10L)
        val remote = UserLibrary(savedPlaceIds = setOf("patan-durbar"), updatedAt = 20L)
        assertEquals(LibrarySyncAction.NONE, decideLibrarySync(local, remote))
    }

    @Test
    fun `guest claim unions local and remote collections without dropping items`() {
        val local = UserLibrary(savedPlaceIds = setOf("patan-durbar"), updatedAt = 50L)
        val remote = UserLibrary(savedPlaceIds = setOf("swayambhu"), updatedAt = 40L)

        val merged = mergeUserLibraries(local, remote, now = 100L)

        assertEquals(setOf("patan-durbar", "swayambhu"), merged.savedPlaceIds)
        assertEquals(101L, merged.updatedAt)
    }

    @Test
    fun `firestore field mapping rejects unsafe ids and malformed timestamps`() {
        val fields = mapOf(
            "savedPlaceIds" to listOf("patan-durbar", "../bad", ""),
            "favoriteEventIds" to "dashain-festival",
            "visitedPlaceIds" to listOf("swayambhu"),
            "likedStoryIds" to null,
            "savedStoryIds" to listOf("boudhanath"),
            "collectionsUpdatedAt" to 1234L,
        )
        val library = UserLibrary.fromField { fields[it] }

        assertEquals(setOf("patan-durbar"), library.savedPlaceIds)
        assertEquals(setOf("dashain-festival"), library.favoriteEventIds)
        assertEquals(setOf("swayambhu"), library.visitedPlaceIds)
        assertEquals(emptySet<String>(), library.likedStoryIds)
        assertEquals(setOf("boudhanath"), library.savedStoryIds)
        assertEquals(1234L, library.updatedAt)
    }

    @Test
    fun `firestore payload contains sorted ids and timestamp`() {
        val library = UserLibrary(
            savedPlaceIds = setOf("swayambhu", "patan-durbar"),
            likedStoryIds = setOf("boudhanath"),
            updatedAt = 99L,
        )
        val payload = library.toFirestoreMap()

        assertEquals(listOf("patan-durbar", "swayambhu"), payload["savedPlaceIds"])
        assertEquals(listOf("boudhanath"), payload["likedStoryIds"])
        assertEquals(99L, payload["collectionsUpdatedAt"])
        assertTrue((payload["favoriteEventIds"] as List<*>).isEmpty())
    }
}
