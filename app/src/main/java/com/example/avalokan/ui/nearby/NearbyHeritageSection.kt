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

package com.example.avalokan.ui.nearby

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExploreOff
import androidx.compose.material.icons.filled.LocationDisabled
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.avalokan.R
import com.example.avalokan.ui.components.NearbyHeritageCard
import com.example.avalokan.ui.components.SectionHeader
import com.example.avalokan.ui.theme.Spacing
import com.example.avalokan.ui.theme.StandardCardShape

/**
 * Home's "Nearby Heritage" section. Stateless so the Home preview and tests can
 * render every state without a ViewModel; permission and retry actions are
 * passed from the screen that owns [NearbyHeritageViewModel].
 */
@Composable
fun NearbyHeritageSection(
    state: NearbyHeritageUiState,
    onPlaceClick: (String) -> Unit,
    onViewAllClick: () -> Unit,
    onEnableLocation: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        SectionHeader(
            title = stringResource(R.string.nearby_heritage_title),
            actionLabel = stringResource(R.string.viewAll),
            onAction = onViewAllClick,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Text(
            text = stringResource(R.string.nearby_heritage_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        when (state) {
            is NearbyHeritageUiState.Content -> {
                if (state.places.isEmpty()) {
                    CompactNearbyStatus(
                        icon = Icons.Default.ExploreOff,
                        title = stringResource(R.string.nearby_no_matches_title),
                        message = stringResource(R.string.nearby_no_matches_message),
                        actionLabel = stringResource(R.string.nearby_try_again),
                        onAction = onRetry,
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(
                            items = state.places.take(HOME_NEARBY_LIMIT),
                            key = { it.place.id },
                        ) { nearby ->
                            NearbyHeritageCard(
                                place = nearby.place,
                                distanceMeters = nearby.distanceMeters,
                                cardWidth = 150.dp,
                                imageHeight = 110.dp,
                                onClick = { onPlaceClick(nearby.place.id) },
                            )
                        }
                    }
                }
            }

            NearbyHeritageUiState.LoadingLocation -> CompactNearbyLoading()

            NearbyHeritageUiState.PermissionNotRequested -> CompactNearbyStatus(
                icon = Icons.Default.LocationOn,
                title = stringResource(R.string.location_rationale_title),
                message = stringResource(R.string.location_rationale_message),
                actionLabel = stringResource(R.string.nearby_enable_location),
                onAction = onEnableLocation,
            )

            NearbyHeritageUiState.PermissionDenied -> CompactNearbyStatus(
                icon = Icons.Default.LocationOff,
                title = stringResource(R.string.location_denied_title),
                message = stringResource(R.string.location_denied_message),
                actionLabel = stringResource(R.string.nearby_enable_location),
                onAction = onEnableLocation,
            )

            NearbyHeritageUiState.PermissionPermanentlyDenied -> CompactNearbyStatus(
                icon = Icons.Default.LocationOff,
                title = stringResource(R.string.location_permanently_denied_title),
                message = stringResource(R.string.location_permanently_denied_message),
                actionLabel = stringResource(R.string.nearby_open_settings),
                onAction = onOpenAppSettings,
            )

            NearbyHeritageUiState.LocationServicesDisabled -> CompactNearbyStatus(
                icon = Icons.Default.LocationDisabled,
                title = stringResource(R.string.location_services_disabled_title),
                message = stringResource(R.string.location_services_disabled_message),
                actionLabel = stringResource(R.string.nearby_location_settings),
                onAction = onOpenLocationSettings,
            )

            NearbyHeritageUiState.LocationUnavailable -> CompactNearbyStatus(
                icon = Icons.Default.LocationOff,
                title = stringResource(R.string.location_unavailable_title),
                message = stringResource(R.string.location_unavailable_message),
                actionLabel = stringResource(R.string.nearby_try_again),
                onAction = onRetry,
            )

            NearbyHeritageUiState.NoPlaces -> CompactNearbyStatus(
                icon = Icons.Default.ExploreOff,
                title = stringResource(R.string.nearby_no_places_title),
                message = stringResource(R.string.nearby_no_places_message),
                actionLabel = stringResource(R.string.nearby_try_again),
                onAction = onRetry,
            )

            is NearbyHeritageUiState.Error -> CompactNearbyStatus(
                icon = Icons.Default.ErrorOutline,
                title = stringResource(R.string.nearby_error_title),
                message = stringResource(R.string.nearby_error_message),
                actionLabel = stringResource(R.string.nearby_try_again),
                onAction = onRetry,
            )
        }
    }
}

private const val HOME_NEARBY_LIMIT = 5

@Composable
private fun CompactNearbyLoading() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
        )
        Text(
            text = stringResource(R.string.location_loading_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CompactNearbyStatus(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        shape = StandardCardShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
