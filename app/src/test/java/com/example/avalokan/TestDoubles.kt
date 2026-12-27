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

import com.example.avalokan.data.local.AvatarStore
import com.example.avalokan.data.local.PreferencesStore
import com.example.avalokan.data.user.UserProfile
import com.example.avalokan.data.user.UserRepository
import com.example.avalokan.domain.location.GeoPoint
import com.example.avalokan.domain.location.LocationResult
import com.example.avalokan.domain.model.Event
import com.example.avalokan.domain.model.Place
import com.example.avalokan.domain.model.Story
import com.example.avalokan.domain.repository.EventRepository
import com.example.avalokan.domain.repository.LocationRepository
import com.example.avalokan.domain.repository.PlaceRepository
import com.example.avalokan.domain.repository.StoryRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/** Places used by the view-model tests: two typologies, one shared group. */
internal val TestPlaces = listOf(
    Place(
        id = "kathmandu-durbar",
        name = "Kathmandu Durbar Square",
        description = "desc",
        meta = "Kathmandu • Historical Site",
        category = "Historical",
        rating = "4.8",
        typologies = listOf("DURBAR", "PAGODA"),
        primaryCategory = "HISTORIC_URBAN_HERITAGE"
    ),
    Place(
        id = "lumbini-garden",
        name = "Lumbini Garden",
        description = "desc",
        meta = "Lumbini • Spiritual Site",
        category = "Cultural",
        rating = "4.9",
        typologies = listOf("BUDDHIST_SACRED_SITE", "PILGRIMAGE_LANDSCAPE"),
        primaryCategory = "BUDDHIST_HERITAGE_SITE"
    )
)

internal val TestEvents = listOf(
    Event(
        id = "dashain-festival",
        title = "Dashain Festival",
        description = "desc",
        meta = "Kathmandu • Cultural",
        date = "Oct 12, 2026"
    ),
    Event(
        id = "heritage-walk",
        title = "Heritage Walk",
        description = "desc",
        meta = "Bhaktapur • Tour",
        date = "Nov 3, 2026"
    )
)

internal val TestStories = listOf(
    Story(
        id = "boudhanath",
        title = "The Sacred Echoes of Boudhanath",
        subtitle = "A living mandala",
        description = "desc"
    )
)

internal class FakeEventRepository(
    private val events: List<Event> = TestEvents,
    private val eventsFlow: Flow<List<Event>> = flowOf(events),
    private val eventFlow: Flow<Event?>? = null,
) : EventRepository {
    override fun observeEvents(): Flow<List<Event>> = eventsFlow
    override fun observeEvent(id: String): Flow<Event?> =
        eventFlow ?: flowOf(events.find { it.id == id })

    override suspend fun clearCache() = Unit
    override suspend fun refresh() = Unit
}

internal class FakePlaceRepository(
    private val places: List<Place> = TestPlaces,
    private val placesFlow: Flow<List<Place>> = flowOf(places),
    private val placeFlow: Flow<Place?>? = null,
) : PlaceRepository {
    override fun observePlaces(): Flow<List<Place>> = placesFlow
    override fun observePlace(id: String): Flow<Place?> =
        placeFlow ?: flowOf(places.find { it.id == id })

    override suspend fun clearCache() = Unit

    override suspend fun refresh() = Unit
}

internal class FakeStoryRepository(
    private val stories: List<Story> = TestStories,
    private val storiesFlow: Flow<List<Story>> = flowOf(stories),
    private val storyFlow: Flow<Story?>? = null,
) : StoryRepository {
    override fun observeStories(): Flow<List<Story>> = storiesFlow
    override fun observeStory(id: String): Flow<Story?> =
        storyFlow ?: flowOf(stories.find { it.id == id })

    override suspend fun clearCache() = Unit
    override suspend fun refresh() = Unit
}

internal class FakeLocationRepository(
    var enabled: Boolean = true,
    var result: LocationResult = LocationResult.Success(GeoPoint(27.6727, 85.3250)),
    var gate: CompletableDeferred<Unit>? = null,
) : LocationRepository {
    var calls: Int = 0
        private set

    override fun isLocationEnabled(): Boolean = enabled

    override suspend fun getCurrentLocation(): LocationResult {
        calls++
        gate?.await()
        return result
    }
}

internal class FakePreferencesStore : PreferencesStore {
    private val saved = MutableStateFlow(emptySet<String>())
    private val favorites = MutableStateFlow(emptySet<String>())
    private val visited = MutableStateFlow(emptySet<String>())
    private val likedStories = MutableStateFlow(emptySet<String>())
    private val savedStories = MutableStateFlow(emptySet<String>())
    private val avatar = MutableStateFlow<String?>(null)
    private val updatedAt = MutableStateFlow(0L)
    private val ownerUid = MutableStateFlow<String?>(null)

    override val notificationsEnabled: Flow<Boolean> = flowOf(true)
    override val themeChoice: Flow<String> = flowOf(PreferencesStore.THEME_SYSTEM)
    override val avatarLocalUri: Flow<String?> = avatar
    override val savedPlaceIds: Flow<Set<String>> = saved
    override val favoriteEventIds: Flow<Set<String>> = favorites
    override val visitedPlaceIds: Flow<Set<String>> = visited
    override val likedStoryIds: Flow<Set<String>> = likedStories
    override val savedStoryIds: Flow<Set<String>> = savedStories
    override val libraryUpdatedAt: Flow<Long> = updatedAt
    override val libraryOwnerUid: Flow<String?> = ownerUid

    private fun bumpTimestamp() {
        updatedAt.value = maxOf(System.currentTimeMillis(), updatedAt.value + 1)
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) = Unit
    override suspend fun setThemeChoice(choice: String) = Unit

    override suspend fun setAvatarLocalUri(uri: String?) {
        avatar.value = uri
    }

    override suspend fun setSavedPlaceIds(ids: Set<String>) {
        saved.value = ids
        bumpTimestamp()
    }

    override suspend fun setFavoriteEventIds(ids: Set<String>) {
        favorites.value = ids
        bumpTimestamp()
    }

    override suspend fun setVisitedPlaceIds(ids: Set<String>) {
        visited.value = ids
        bumpTimestamp()
    }

    override suspend fun setLikedStoryIds(ids: Set<String>) {
        likedStories.value = ids
        bumpTimestamp()
    }

    override suspend fun setSavedStoryIds(ids: Set<String>) {
        savedStories.value = ids
        bumpTimestamp()
    }

    override suspend fun setLibraryOwner(uid: String?) {
        ownerUid.value = uid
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
        saved.value = savedPlaceIds
        favorites.value = favoriteEventIds
        visited.value = visitedPlaceIds
        likedStories.value = likedStoryIds
        savedStories.value = savedStoryIds
        this.updatedAt.value = updatedAt
        this.ownerUid.value = ownerUid
    }

    override suspend fun clearLibrary() {
        saved.value = emptySet()
        favorites.value = emptySet()
        visited.value = emptySet()
        likedStories.value = emptySet()
        savedStories.value = emptySet()
        updatedAt.value = 0L
        ownerUid.value = null
    }

    override suspend fun clearAll() {
        clearLibrary()
        avatar.value = null
    }
}

internal class FakeUserRepository : UserRepository {
    override fun observeUser(uid: String): Flow<UserProfile?> = flowOf(null)
    override suspend fun saveUser(profile: UserProfile) = Unit
}

internal class FakeAvatarStore(
    var localUri: String? = null,
) : AvatarStore {
    var importedUri: String? = null
    var deleted = false

    override suspend fun import(uri: String): String? {
        importedUri = uri
        return localUri
    }

    override suspend fun delete() {
        deleted = true
    }
}
