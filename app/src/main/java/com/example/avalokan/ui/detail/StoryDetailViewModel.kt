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

package com.example.avalokan.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.avalokan.data.local.PreferencesStore
import com.example.avalokan.domain.model.Place
import com.example.avalokan.domain.model.Story
import com.example.avalokan.domain.repository.PlaceRepository
import com.example.avalokan.domain.repository.StoryRepository
import com.example.avalokan.ui.common.ContentState
import com.example.avalokan.ui.common.asItemContentState
import com.example.avalokan.ui.navigation.NavDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StoryDetailViewModel @Inject constructor(
    private val storyRepository: StoryRepository,
    placeRepository: PlaceRepository,
    private val userPreferences: PreferencesStore,
    savedStateHandle: SavedStateHandle
) : ViewModel() {
    private val storyId: String =
        savedStateHandle.get<String>(NavDestination.StoryDetail.ARG).orEmpty()

    private val reload = MutableStateFlow(0)

    val storyState: StateFlow<ContentState<Story>> = reload
        .flatMapLatest { storyRepository.observeStory(storyId).asItemContentState() }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ContentState.Loading
        )

    /**
     * Places referenced by the story, resolved against the live place
     * catalogue and kept in the order the story lists them. Unknown ids are
     * ignored instead of rendering dead links.
     */
    val linkedPlaces: StateFlow<List<Place>> = combine(
        storyState,
        placeRepository.observePlaces()
    ) { storyContent, places ->
        val placeIds = (storyContent as? ContentState.Content)?.data?.placeIds.orEmpty()
        val byId = places.associateBy { it.id }
        placeIds.mapNotNull { byId[it] }.distinctBy { it.id }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    // Mutable local mirrors so a tap is reflected immediately, before the
    // DataStore write round-trips, while still following synced remote changes.
    private val _likedStoryIds = MutableStateFlow<Set<String>>(emptySet())
    val likedStoryIds: StateFlow<Set<String>> = _likedStoryIds.asStateFlow()

    private val _savedStoryIds = MutableStateFlow<Set<String>>(emptySet())
    val savedStoryIds: StateFlow<Set<String>> = _savedStoryIds.asStateFlow()

    init {
        viewModelScope.launch {
            userPreferences.likedStoryIds.collect { _likedStoryIds.value = it }
        }
        viewModelScope.launch {
            userPreferences.savedStoryIds.collect { _savedStoryIds.value = it }
        }
    }

    /** Toggles like; returns true when the story is now liked. */
    fun toggleLike(): Boolean {
        if (storyId.isBlank()) return false
        val current = _likedStoryIds.value.toMutableSet()
        val nowLiked = if (!current.add(storyId)) {
            current.remove(storyId)
            false
        } else {
            true
        }
        _likedStoryIds.value = current
        viewModelScope.launch { userPreferences.setLikedStoryIds(current) }
        return nowLiked
    }

    /** Toggles save; returns true when the story is now saved. */
    fun toggleSave(): Boolean {
        if (storyId.isBlank()) return false
        val current = _savedStoryIds.value.toMutableSet()
        val nowSaved = if (!current.add(storyId)) {
            current.remove(storyId)
            false
        } else {
            true
        }
        _savedStoryIds.value = current
        viewModelScope.launch { userPreferences.setSavedStoryIds(current) }
        return nowSaved
    }

    /** Restarts the item stream and forces a server read. */
    fun retry() {
        reload.value += 1
        viewModelScope.launch {
            try {
                storyRepository.refresh()
            } catch (_: Exception) {
                // Snapshot listeners keep streaming; the retry just ends.
            }
        }
    }
}
