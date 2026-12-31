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

package com.example.avalokan.ui.updates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.avalokan.domain.model.Story
import com.example.avalokan.domain.repository.StoryRepository
import com.example.avalokan.ui.common.ContentState
import com.example.avalokan.ui.common.asItemContentState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** In-app updates feed built from cached editorial stories. */
data class UpdatesFeed(
    val stories: List<Story> = emptyList(),
) {
    val isEmpty: Boolean get() = stories.isEmpty()
}

@HiltViewModel
class UpdatesViewModel @Inject constructor(
    private val storyRepository: StoryRepository,
) : ViewModel() {
    private val reload = MutableStateFlow(0)

    val feedState: StateFlow<ContentState<UpdatesFeed>> = reload
        .flatMapLatest {
            storyRepository.observeStories()
                .map { stories -> UpdatesFeed(stories = stories).takeUnless { it.isEmpty } }
                .asItemContentState()
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ContentState.Loading,
        )

    /** Refreshes stories from Firestore; cached content stays on screen on failure. */
    fun retry() {
        reload.value += 1
        viewModelScope.launch {
            try {
                storyRepository.refresh()
            } catch (_: Exception) {
                // Room cache remains readable.
            }
        }
    }
}
