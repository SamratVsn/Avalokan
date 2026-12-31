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

package com.example.avalokan.ui.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExploreOff
import androidx.compose.material.icons.filled.LocationDisabled
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.avalokan.R
import com.example.avalokan.domain.location.GeoPoint
import com.example.avalokan.domain.location.NearbyPlace
import com.example.avalokan.domain.model.Place
import com.example.avalokan.ui.components.CircleIconButton
import com.example.avalokan.ui.components.distanceAwayLabel
import com.example.avalokan.ui.components.nearbyPlaceMeta
import com.example.avalokan.ui.location.rememberLocationUiActions
import com.example.avalokan.ui.nearby.NearbyHeritageUiState
import com.example.avalokan.ui.nearby.NearbyHeritageViewModel
import com.example.avalokan.ui.theme.AvalokanTheme
import com.example.avalokan.ui.theme.Spacing
import com.example.avalokan.ui.theme.StandardButtonShape
import com.example.avalokan.ui.theme.StandardCardShape

@Composable
fun MapScreen(
    onPlaceClick: (String) -> Unit = {},
    onBrowseAllClick: () -> Unit = {},
    viewModel: NearbyHeritageViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val currentLocation by viewModel.currentLocation.collectAsState()
    var permissionChecked by rememberSaveable { mutableStateOf(false) }
    var autoPrompted by rememberSaveable { mutableStateOf(false) }
    val locationActions = rememberLocationUiActions(
        onPermissionChecked = { granted, canAskAgain ->
            permissionChecked = true
            viewModel.onPermissionChecked(granted, canAskAgain)
        },
        onPermissionRequestResult = viewModel::onPermissionRequestResult,
    )

    // Ask once when the map is opened without a location grant. After a denial
    // the status card offers an explicit retry instead of prompting in a loop.
    LaunchedEffect(permissionChecked, state) {
        if (permissionChecked &&
            !autoPrompted &&
            state == NearbyHeritageUiState.PermissionNotRequested
        ) {
            autoPrompted = true
            locationActions.requestPermission()
        }
    }

    MapContent(
        state = state,
        currentLocation = currentLocation,
        onPlaceClick = onPlaceClick,
        onBrowseAllClick = onBrowseAllClick,
        onRefreshLocation = viewModel::refreshLocation,
        onEnableLocation = locationActions.requestPermission,
        onOpenAppSettings = locationActions.openAppSettings,
        onOpenLocationSettings = locationActions.openLocationSettings,
        onRetry = viewModel::refreshLocation,
    )
}

@Composable
private fun MapContent(
    state: NearbyHeritageUiState,
    currentLocation: GeoPoint?,
    onPlaceClick: (String) -> Unit,
    onBrowseAllClick: () -> Unit,
    onRefreshLocation: () -> Unit,
    onEnableLocation: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onRetry: () -> Unit,
) {
    val content = state as? NearbyHeritageUiState.Content
    val location = currentLocation ?: content?.location
    val mapPlaces = remember(content?.places) {
        content?.places.orEmpty().filter { nearby ->
            NepalBounds.contains(nearby.place.latitude, nearby.place.longitude)
        }
    }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = mapPlaces.firstOrNull { it.place.id == selectedId }
        ?: mapPlaces.firstOrNull()
    var recenterSignal by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Spacer(Modifier.height(Spacing.extraSmall))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.sidePadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.map),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.map_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (location != null) {
                CircleIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.nearby_refresh_location),
                    onClick = onRefreshLocation,
                    containerSize = 36.dp,
                    iconSize = 16.dp,
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            val mapShape = StandardCardShape
            val mapBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            NepalHeritageMapView(
                location = location,
                places = mapPlaces,
                selectedId = selected?.place?.id,
                recenterSignal = recenterSignal,
                onMarkerClick = { id -> selectedId = id },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(mapShape)
                    .border(1.dp, mapBorder, mapShape),
            )

            Text(
                text = stringResource(R.string.map_attribution),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(6.dp),
                    )
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )

            CircleIconButton(
                icon = Icons.Default.MyLocation,
                contentDescription = stringResource(R.string.map_current_location),
                onClick = {
                    when (state) {
                        NearbyHeritageUiState.PermissionNotRequested,
                        NearbyHeritageUiState.PermissionDenied -> onEnableLocation()

                        NearbyHeritageUiState.PermissionPermanentlyDenied -> onOpenAppSettings()

                        NearbyHeritageUiState.LocationServicesDisabled -> onOpenLocationSettings()

                        NearbyHeritageUiState.LocationUnavailable,
                        is NearbyHeritageUiState.Error -> {
                            recenterSignal += 1
                            onRetry()
                        }

                        NearbyHeritageUiState.LoadingLocation -> Unit

                        is NearbyHeritageUiState.Content,
                        NearbyHeritageUiState.NoPlaces -> {
                            recenterSignal += 1
                            onRefreshLocation()
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                containerSize = 40.dp,
                iconSize = 20.dp,
                elevation = 2.dp,
            )
        }

        Spacer(Modifier.height(12.dp))

        when (state) {
            is NearbyHeritageUiState.Content -> {
                if (selected != null) {
                    SelectedPlaceCard(
                        nearby = selected,
                        onPlaceClick = onPlaceClick,
                    )
                } else {
                    MapStatusCard(
                        icon = Icons.Default.ExploreOff,
                        title = stringResource(R.string.map_no_pins_title),
                        message = stringResource(R.string.map_no_pins_message),
                        secondaryActionLabel = stringResource(R.string.browse_all_places),
                        onSecondaryAction = onBrowseAllClick,
                    )
                }
            }

            NearbyHeritageUiState.LoadingLocation -> MapStatusCard(
                title = stringResource(R.string.location_loading_message),
                message = stringResource(R.string.map_loading_message),
                loading = true,
            )

            NearbyHeritageUiState.PermissionNotRequested -> MapStatusCard(
                icon = Icons.Default.LocationOn,
                title = stringResource(R.string.location_rationale_title),
                message = stringResource(R.string.location_rationale_message),
                actionLabel = stringResource(R.string.nearby_enable_location),
                onAction = onEnableLocation,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )

            NearbyHeritageUiState.PermissionDenied -> MapStatusCard(
                icon = Icons.Default.LocationOff,
                title = stringResource(R.string.location_denied_title),
                message = stringResource(R.string.location_denied_message),
                actionLabel = stringResource(R.string.nearby_enable_location),
                onAction = onEnableLocation,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )

            NearbyHeritageUiState.PermissionPermanentlyDenied -> MapStatusCard(
                icon = Icons.Default.LocationOff,
                title = stringResource(R.string.location_permanently_denied_title),
                message = stringResource(R.string.location_permanently_denied_message),
                actionLabel = stringResource(R.string.nearby_open_settings),
                onAction = onOpenAppSettings,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )

            NearbyHeritageUiState.LocationServicesDisabled -> MapStatusCard(
                icon = Icons.Default.LocationDisabled,
                title = stringResource(R.string.location_services_disabled_title),
                message = stringResource(R.string.location_services_disabled_message),
                actionLabel = stringResource(R.string.nearby_location_settings),
                onAction = onOpenLocationSettings,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )

            NearbyHeritageUiState.LocationUnavailable -> MapStatusCard(
                icon = Icons.Default.LocationOff,
                title = stringResource(R.string.location_unavailable_title),
                message = stringResource(R.string.location_unavailable_message),
                actionLabel = stringResource(R.string.nearby_try_again),
                onAction = onRetry,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )

            // The map stays usable when the catalogue has no located places;
            // nearby-only empty messaging belongs on the Nearby screen.
            NearbyHeritageUiState.NoPlaces -> Unit

            is NearbyHeritageUiState.Error -> MapStatusCard(
                icon = Icons.Default.ErrorOutline,
                title = stringResource(R.string.nearby_error_title),
                message = stringResource(R.string.nearby_error_message),
                actionLabel = stringResource(R.string.nearby_try_again),
                onAction = onRetry,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SelectedPlaceCard(
    nearby: NearbyPlace,
    onPlaceClick: (String) -> Unit,
) {
    val place = nearby.place
    Card(
        shape = StandardCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = place.name.ifBlank { stringResource(R.string.untitled) },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = nearbyPlaceMeta(place),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = distanceAwayLabel(nearby.distanceMeters),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Button(
                    onClick = { onPlaceClick(place.id) },
                    shape = StandardButtonShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.map_view_place),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            val about = place.description.trim().ifBlank { place.significance.trim() }
            if (about.isNotEmpty()) {
                Text(
                    text = about,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (place.isAddedByYou) {
                Text(
                    text = stringResource(R.string.map_added_by_you_unverified),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun MapStatusCard(
    title: String,
    message: String? = null,
    icon: ImageVector? = null,
    loading: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    Card(
        shape = StandardCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(36.dp),
                        strokeWidth = 3.dp,
                    )
                } else if (icon != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
            }
            if (!message.isNullOrBlank()) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    shape = StandardButtonShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = actionLabel,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                TextButton(
                    onClick = onSecondaryAction,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = secondaryActionLabel,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Preview(name = "Map — Light")
@Preview(
    name = "Map — Dark",
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun MapPreview() {
    val place = Place(
        id = "patan-durbar",
        name = "Patan Durbar Square",
        description = "Artistic heritage of Lalitpur.",
        category = "Historical",
        district = "Lalitpur",
        latitude = 27.6727,
        longitude = 85.3250,
    )
    AvalokanTheme {
        MapContent(
            state = NearbyHeritageUiState.Content(
                places = listOf(NearbyPlace(place, 2_400.0)),
                categories = listOf("Historical"),
                selectedCategory = null,
                radiusKm = null,
                location = GeoPoint(27.67, 85.32),
            ),
            currentLocation = GeoPoint(27.67, 85.32),
            onPlaceClick = {},
            onBrowseAllClick = {},
            onRefreshLocation = {},
            onEnableLocation = {},
            onOpenAppSettings = {},
            onOpenLocationSettings = {},
            onRetry = {},
        )
    }
}
