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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExploreOff
import androidx.compose.material.icons.filled.LocationDisabled
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.avalokan.R
import com.example.avalokan.domain.location.GeoPoint
import com.example.avalokan.domain.location.NearbyPlace
import com.example.avalokan.domain.model.Place
import com.example.avalokan.ui.components.CircleIconButton
import com.example.avalokan.ui.components.NearbyHeritageCard
import com.example.avalokan.ui.components.StateMessage
import com.example.avalokan.ui.location.rememberLocationUiActions
import com.example.avalokan.ui.theme.AvalokanTheme
import com.example.avalokan.ui.theme.BadgeShape
import com.example.avalokan.ui.theme.Spacing

/** Radius choices in kilometres; null means no distance limit. */
internal val NearbyRadiusOptionsKm: List<Int?> = listOf(null, 5, 10, 25, 50)

@Composable
fun NearbyHeritageScreen(
    onBackClick: () -> Unit = {},
    onPlaceClick: (String) -> Unit = {},
    onBrowseAllClick: () -> Unit = {},
    viewModel: NearbyHeritageViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val savedIds by viewModel.savedIds.collectAsState()
    val locationActions = rememberLocationUiActions(
        onPermissionChecked = viewModel::onPermissionChecked,
        onPermissionRequestResult = viewModel::onPermissionRequestResult,
    )

    NearbyHeritageContent(
        state = state,
        savedIds = savedIds,
        onBackClick = onBackClick,
        onPlaceClick = onPlaceClick,
        onBrowseAllClick = onBrowseAllClick,
        onRefreshLocation = viewModel::refreshLocation,
        onToggleSave = viewModel::toggleSave,
        onCategorySelect = viewModel::onCategorySelect,
        onRadiusSelect = viewModel::onRadiusSelect,
        onClearFilters = viewModel::clearFilters,
        onEnableLocation = locationActions.requestPermission,
        onOpenAppSettings = locationActions.openAppSettings,
        onOpenLocationSettings = locationActions.openLocationSettings,
        onRetry = viewModel::refreshLocation,
    )
}

@Composable
private fun NearbyHeritageContent(
    state: NearbyHeritageUiState,
    savedIds: Set<String>,
    onBackClick: () -> Unit,
    onPlaceClick: (String) -> Unit,
    onBrowseAllClick: () -> Unit,
    onRefreshLocation: () -> Unit,
    onToggleSave: (String) -> Unit,
    onCategorySelect: (String?) -> Unit,
    onRadiusSelect: (Int?) -> Unit,
    onClearFilters: () -> Unit,
    onEnableLocation: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onRetry: () -> Unit,
) {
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
            CircleIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                onClick = onBackClick,
                containerSize = 36.dp,
                iconSize = 16.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.nearby_heritage_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.nearby_heritage_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.showsRefreshAction) {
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

        when (state) {
            is NearbyHeritageUiState.Content -> {
                NearbyFilters(
                    state = state,
                    onCategorySelect = onCategorySelect,
                    onRadiusSelect = onRadiusSelect,
                )
                Spacer(Modifier.height(8.dp))
                if (state.places.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 24.dp,
                            end = 24.dp,
                            top = 4.dp,
                            bottom = Spacing.large,
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.places_count,
                                    state.places.size,
                                    state.places.size,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        items(state.places, key = { it.place.id }) { nearby ->
                            NearbyHeritageCard(
                                place = nearby.place,
                                distanceMeters = nearby.distanceMeters,
                                onClick = { onPlaceClick(nearby.place.id) },
                                cardContainer = true,
                                imageHeight = 170.dp,
                                showSave = true,
                                isSaved = savedIds.contains(nearby.place.id),
                                onSaveClick = { onToggleSave(nearby.place.id) },
                            )
                        }
                    }
                } else {
                    StateMessage(
                        icon = Icons.Default.ExploreOff,
                        title = stringResource(R.string.nearby_no_matches_title),
                        message = stringResource(R.string.nearby_no_matches_message),
                        actionLabel = stringResource(R.string.nearby_show_all),
                        onAction = onClearFilters,
                    )
                }
            }

            NearbyHeritageUiState.LoadingLocation -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = stringResource(R.string.location_loading_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            NearbyHeritageUiState.PermissionNotRequested -> StateMessage(
                icon = Icons.Default.LocationOn,
                title = stringResource(R.string.location_rationale_title),
                message = stringResource(R.string.location_rationale_message),
                actionLabel = stringResource(R.string.nearby_enable_location),
                onAction = onEnableLocation,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )

            NearbyHeritageUiState.PermissionDenied -> StateMessage(
                icon = Icons.Default.LocationOff,
                title = stringResource(R.string.location_denied_title),
                message = stringResource(R.string.location_denied_message),
                actionLabel = stringResource(R.string.nearby_enable_location),
                onAction = onEnableLocation,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )

            NearbyHeritageUiState.PermissionPermanentlyDenied -> StateMessage(
                icon = Icons.Default.LocationOff,
                title = stringResource(R.string.location_permanently_denied_title),
                message = stringResource(R.string.location_permanently_denied_message),
                actionLabel = stringResource(R.string.nearby_open_settings),
                onAction = onOpenAppSettings,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )

            NearbyHeritageUiState.LocationServicesDisabled -> StateMessage(
                icon = Icons.Default.LocationDisabled,
                title = stringResource(R.string.location_services_disabled_title),
                message = stringResource(R.string.location_services_disabled_message),
                actionLabel = stringResource(R.string.nearby_location_settings),
                onAction = onOpenLocationSettings,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )

            NearbyHeritageUiState.LocationUnavailable -> StateMessage(
                icon = Icons.Default.LocationOff,
                title = stringResource(R.string.location_unavailable_title),
                message = stringResource(R.string.location_unavailable_message),
                actionLabel = stringResource(R.string.nearby_try_again),
                onAction = onRetry,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )

            NearbyHeritageUiState.NoPlaces -> StateMessage(
                icon = Icons.Default.ExploreOff,
                title = stringResource(R.string.nearby_no_places_title),
                message = stringResource(R.string.nearby_no_places_message),
                actionLabel = stringResource(R.string.nearby_try_again),
                onAction = onRetry,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )

            is NearbyHeritageUiState.Error -> StateMessage(
                icon = Icons.Default.ErrorOutline,
                title = stringResource(R.string.nearby_error_title),
                message = stringResource(R.string.nearby_error_message),
                actionLabel = stringResource(R.string.nearby_try_again),
                onAction = onRetry,
                secondaryActionLabel = stringResource(R.string.browse_all_places),
                onSecondaryAction = onBrowseAllClick,
            )
        }
    }
}

private val NearbyHeritageUiState.showsRefreshAction: Boolean
    get() = this is NearbyHeritageUiState.Content ||
        this is NearbyHeritageUiState.LocationServicesDisabled ||
        this is NearbyHeritageUiState.LocationUnavailable ||
        this is NearbyHeritageUiState.NoPlaces ||
        this is NearbyHeritageUiState.Error

@Composable
private fun NearbyFilters(
    state: NearbyHeritageUiState.Content,
    onCategorySelect: (String?) -> Unit,
    onRadiusSelect: (Int?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "all") {
                NearbyFilterChip(
                    label = stringResource(R.string.nearby_filter_all),
                    selected = state.selectedCategory == null,
                    onClick = { onCategorySelect(null) },
                )
            }
            items(state.categories, key = { it.lowercase() }) { category ->
                NearbyFilterChip(
                    label = category,
                    selected = state.selectedCategory.equals(category, ignoreCase = true),
                    onClick = { onCategorySelect(category) },
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(NearbyRadiusOptionsKm) { radius ->
                NearbyFilterChip(
                    label = if (radius == null) {
                        stringResource(R.string.nearby_radius_any)
                    } else {
                        stringResource(R.string.nearby_radius_km, radius)
                    },
                    selected = state.radiusKm == radius,
                    onClick = { onRadiusSelect(radius) },
                )
            }
        }
    }
}

@Composable
private fun NearbyFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        },
        shape = BadgeShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            containerColor = Color.Transparent,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
            selectedBorderColor = Color.Transparent,
            borderWidth = 1.dp,
        ),
    )
}

@Preview(name = "Nearby — Content")
@Composable
private fun NearbyHeritagePreview() {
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
        NearbyHeritageContent(
            state = NearbyHeritageUiState.Content(
                places = listOf(NearbyPlace(place, 2_400.0)),
                categories = listOf("Historical"),
                selectedCategory = null,
                radiusKm = null,
                location = GeoPoint(27.67, 85.32),
            ),
            savedIds = emptySet(),
            onBackClick = {},
            onPlaceClick = {},
            onBrowseAllClick = {},
            onRefreshLocation = {},
            onToggleSave = {},
            onCategorySelect = {},
            onRadiusSelect = {},
            onClearFilters = {},
            onEnableLocation = {},
            onOpenAppSettings = {},
            onOpenLocationSettings = {},
            onRetry = {},
        )
    }
}
