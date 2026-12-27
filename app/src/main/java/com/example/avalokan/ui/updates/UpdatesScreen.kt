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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.avalokan.R
import com.example.avalokan.domain.model.Event
import com.example.avalokan.domain.model.Story
import com.example.avalokan.ui.common.ContentState
import com.example.avalokan.ui.components.CircleIconButton
import com.example.avalokan.ui.components.HeritageCard
import com.example.avalokan.ui.components.StateMessage
import com.example.avalokan.ui.theme.AvalokanTheme
import com.example.avalokan.ui.theme.Spacing

@Composable
fun UpdatesScreen(
    onBackClick: () -> Unit = {},
    onStoryClick: (String) -> Unit = {},
    onEventClick: (String) -> Unit = {},
    viewModel: UpdatesViewModel = hiltViewModel(),
) {
    val state by viewModel.feedState.collectAsState()
    Column(
        modifier = Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(Spacing.extraSmall))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.sidePadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                onClick = onBackClick,
                containerSize = 36.dp,
                iconSize = 16.dp,
            )
            Text(
                text = "Updates",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        when (val current = state) {
            ContentState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            is ContentState.Error -> StateMessage(
                icon = Icons.Default.Notifications,
                title = "Updates are unavailable right now",
                message = "Check your connection and try again. Previously loaded content stays available offline.",
                actionLabel = "Try again",
                onAction = viewModel::retry,
            )

            ContentState.Empty -> StateMessage(
                icon = Icons.Default.Notifications,
                title = "No updates yet",
                message = "New stories and upcoming events will appear here as they are published.",
            )

            is ContentState.Content -> UpdatesList(
                feed = current.data,
                onStoryClick = onStoryClick,
                onEventClick = onEventClick,
            )
        }
    }
}

@Composable
private fun UpdatesList(
    feed: UpdatesFeed,
    onStoryClick: (String) -> Unit,
    onEventClick: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (feed.stories.isNotEmpty()) {
            item(key = "stories-header") {
                Text(
                    text = "Latest stories".uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(feed.stories.size, key = { "story-${feed.stories[it].id}" }) { index ->
                val story = feed.stories[index]
                HeritageCard(
                    title = story.title.ifBlank { "Untitled" },
                    subtitle = story.subtitle.ifBlank { story.badge.ifBlank { "Editorial story" } },
                    badge = story.badge.takeIf { it.isNotBlank() },
                    imageUrl = story.imageUrl,
                    imageHeight = 140.dp,
                    cardContainer = true,
                    onCardClick = { onStoryClick(story.id) },
                )
            }
        }
        if (feed.events.isNotEmpty()) {
            item(key = "events-header") {
                Text(
                    text = "Upcoming events".uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(feed.events.size, key = { "event-${feed.events[it].id}" }) { index ->
                val event = feed.events[index]
                HeritageCard(
                    title = event.title.ifBlank { "Untitled" },
                    subtitle = event.meta.ifBlank { event.date.ifBlank { "Heritage event" } },
                    badge = event.date.takeIf { it.isNotBlank() },
                    imageUrl = event.imageUrl,
                    imageHeight = 140.dp,
                    cardContainer = true,
                    onCardClick = { onEventClick(event.id) },
                )
            }
        }
        item(key = "footer-space") { Spacer(Modifier.height(16.dp)) }
    }
}

@Preview
@Composable
private fun UpdatesPreview() {
    AvalokanTheme {
        UpdatesList(
            feed = UpdatesFeed(
                stories = listOf(
                    Story(
                        id = "boudhanath",
                        title = "The Sacred Echoes of Boudhanath",
                        subtitle = "A living mandala",
                        badge = "Cultural Insight",
                    )
                ),
                events = listOf(
                    Event(
                        id = "dashain",
                        title = "Dashain Festival",
                        description = "desc",
                        meta = "Kathmandu • Cultural",
                        date = "Oct 12, 2026",
                    )
                ),
            ),
            onStoryClick = {},
            onEventClick = {},
        )
    }
}
