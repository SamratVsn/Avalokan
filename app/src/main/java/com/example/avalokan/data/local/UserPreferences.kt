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

package com.example.avalokan.data.local

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.avalokan.data.security.isSafeDocumentId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private const val PREFS_NAME = "user_prefs"
private val AVATAR_URI = stringPreferencesKey("avatar_uri")
private val SAVED_PLACE_IDS = stringPreferencesKey("saved_place_ids")
private val FAVORITE_EVENT_IDS = stringPreferencesKey("favorite_event_ids")
private val VISITED_PLACE_IDS = stringPreferencesKey("visited_place_ids")
private val LIKED_STORY_IDS = stringPreferencesKey("liked_story_ids")
private val SAVED_STORY_IDS = stringPreferencesKey("saved_story_ids")
private val LIBRARY_UPDATED_AT = longPreferencesKey("library_updated_at")
private val LIBRARY_OWNER_UID = stringPreferencesKey("library_owner_uid")
private val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
private val THEME_CHOICE = stringPreferencesKey("theme_choice")

private fun parseIds(raw: String?): Set<String> =
    raw?.split(",")
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() && isSafeDocumentId(it) }
        ?.toSet()
        .orEmpty()

private fun MutablePreferences.bumpLibraryTimestamp() {
    val previous = this[LIBRARY_UPDATED_AT] ?: 0L
    this[LIBRARY_UPDATED_AT] = maxOf(System.currentTimeMillis(), previous + 1)
}

private val Context.userPrefsStore by preferencesDataStore(
    name = PREFS_NAME,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class UserPreferences(private val context: Context) : PreferencesStore {

    override val notificationsEnabled: Flow<Boolean> = context.userPrefsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> prefs[NOTIFICATIONS_ENABLED] ?: true }

    override val themeChoice: Flow<String> = context.userPrefsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> prefs[THEME_CHOICE] ?: PreferencesStore.THEME_SYSTEM }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.userPrefsStore.edit { prefs -> prefs[NOTIFICATIONS_ENABLED] = enabled }
    }

    override suspend fun setThemeChoice(choice: String) {
        if (choice !in setOf(
                PreferencesStore.THEME_SYSTEM,
                PreferencesStore.THEME_LIGHT,
                PreferencesStore.THEME_DARK,
            )
        ) {
            return
        }
        context.userPrefsStore.edit { prefs -> prefs[THEME_CHOICE] = choice }
    }

    override val avatarLocalUri: Flow<String?> = context.userPrefsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        // Older builds stored the picker's content:// URI here. It is not
        // readable after a process restart or on another device, so ignore it.
        .map { prefs -> prefs[AVATAR_URI]?.takeIf { it.startsWith("file://") } }

    override val savedPlaceIds: Flow<Set<String>> = context.userPrefsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> parseIds(prefs[SAVED_PLACE_IDS]) }

    override suspend fun setSavedPlaceIds(ids: Set<String>) {
        val safe = ids.filter { isSafeDocumentId(it) }.toSet()
        context.userPrefsStore.edit { prefs ->
            prefs[SAVED_PLACE_IDS] = safe.joinToString(",")
            prefs.bumpLibraryTimestamp()
        }
    }

    override val favoriteEventIds: Flow<Set<String>> = context.userPrefsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> parseIds(prefs[FAVORITE_EVENT_IDS]) }

    override suspend fun setFavoriteEventIds(ids: Set<String>) {
        val safe = ids.filter { isSafeDocumentId(it) }.toSet()
        context.userPrefsStore.edit { prefs ->
            prefs[FAVORITE_EVENT_IDS] = safe.joinToString(",")
            prefs.bumpLibraryTimestamp()
        }
    }

    override val visitedPlaceIds: Flow<Set<String>> = context.userPrefsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> parseIds(prefs[VISITED_PLACE_IDS]) }

    override suspend fun setVisitedPlaceIds(ids: Set<String>) {
        val safe = ids.filter { isSafeDocumentId(it) }.toSet()
        context.userPrefsStore.edit { prefs ->
            prefs[VISITED_PLACE_IDS] = safe.joinToString(",")
            prefs.bumpLibraryTimestamp()
        }
    }

    override val likedStoryIds: Flow<Set<String>> = context.userPrefsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> parseIds(prefs[LIKED_STORY_IDS]) }

    override suspend fun setLikedStoryIds(ids: Set<String>) {
        val safe = ids.filter { isSafeDocumentId(it) }.toSet()
        context.userPrefsStore.edit { prefs ->
            prefs[LIKED_STORY_IDS] = safe.joinToString(",")
            prefs.bumpLibraryTimestamp()
        }
    }

    override val savedStoryIds: Flow<Set<String>> = context.userPrefsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> parseIds(prefs[SAVED_STORY_IDS]) }

    override suspend fun setSavedStoryIds(ids: Set<String>) {
        val safe = ids.filter { isSafeDocumentId(it) }.toSet()
        context.userPrefsStore.edit { prefs ->
            prefs[SAVED_STORY_IDS] = safe.joinToString(",")
            prefs.bumpLibraryTimestamp()
        }
    }

    override val libraryUpdatedAt: Flow<Long> = context.userPrefsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> prefs[LIBRARY_UPDATED_AT] ?: 0L }

    override val libraryOwnerUid: Flow<String?> = context.userPrefsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> prefs[LIBRARY_OWNER_UID]?.takeIf { it.isNotBlank() } }

    override suspend fun setLibraryOwner(uid: String?) {
        val safe = uid?.takeIf { isSafeDocumentId(it) }
        context.userPrefsStore.edit { prefs ->
            if (safe == null) prefs.remove(LIBRARY_OWNER_UID) else prefs[LIBRARY_OWNER_UID] = safe
        }
    }

    override suspend fun applySyncedLibrary(
        savedPlaceIds: Set<String>,
        favoriteEventIds: Set<String>,
        visitedPlaceIds: Set<String>,
        likedStoryIds: Set<String>,
        savedStoryIds: Set<String>,
        updatedAt: Long,
        ownerUid: String,
    ) {
        fun Set<String>.safeSorted() = filter { isSafeDocumentId(it) }.sorted().joinToString(",")
        context.userPrefsStore.edit { prefs ->
            prefs[SAVED_PLACE_IDS] = savedPlaceIds.safeSorted()
            prefs[FAVORITE_EVENT_IDS] = favoriteEventIds.safeSorted()
            prefs[VISITED_PLACE_IDS] = visitedPlaceIds.safeSorted()
            prefs[LIKED_STORY_IDS] = likedStoryIds.safeSorted()
            prefs[SAVED_STORY_IDS] = savedStoryIds.safeSorted()
            prefs[LIBRARY_UPDATED_AT] = updatedAt
            if (isSafeDocumentId(ownerUid)) prefs[LIBRARY_OWNER_UID] = ownerUid
        }
    }

    override suspend fun clearLibrary() {
        context.userPrefsStore.edit { prefs ->
            prefs.remove(SAVED_PLACE_IDS)
            prefs.remove(FAVORITE_EVENT_IDS)
            prefs.remove(VISITED_PLACE_IDS)
            prefs.remove(LIKED_STORY_IDS)
            prefs.remove(SAVED_STORY_IDS)
            prefs.remove(LIBRARY_UPDATED_AT)
            prefs.remove(LIBRARY_OWNER_UID)
        }
    }

    override suspend fun setAvatarLocalUri(uri: String?) {
        val local = uri?.takeIf { it.startsWith("file://") }
        context.userPrefsStore.edit { prefs ->
            if (local == null) prefs.remove(AVATAR_URI) else prefs[AVATAR_URI] = local
        }
    }

    override suspend fun clearAll() {
        context.userPrefsStore.edit { it.clear() }
    }
}