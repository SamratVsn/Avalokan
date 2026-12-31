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

package com.example.avalokan.ui.addplace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.avalokan.R
import com.example.avalokan.domain.model.UserPlaceCategories
import com.example.avalokan.domain.model.UserPlaceError
import com.example.avalokan.domain.model.UserPlaceField
import com.example.avalokan.domain.model.UserPlaceForm
import com.example.avalokan.ui.components.CircleIconButton
import com.example.avalokan.ui.theme.AvalokanTheme
import com.example.avalokan.ui.theme.BadgeShape
import com.example.avalokan.ui.theme.Spacing
import com.example.avalokan.ui.theme.StandardButtonShape

@Composable
fun AddPlaceScreen(
    onBackClick: () -> Unit = {},
    onPlaceAdded: (String) -> Unit = {},
    viewModel: AddPlaceViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.savedPlaceId) {
        state.savedPlaceId?.let(onPlaceAdded)
    }

    AddPlaceContent(
        state = state,
        onBackClick = onBackClick,
        onFormChange = viewModel::onFormChange,
        onCategorySelect = viewModel::onCategorySelect,
        onSubmit = viewModel::submit,
    )
}

@Composable
private fun AddPlaceContent(
    state: AddPlaceUiState,
    onBackClick: () -> Unit,
    onFormChange: (UserPlaceForm) -> Unit,
    onCategorySelect: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val form = state.form
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding(),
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
                    text = stringResource(R.string.add_place_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.add_place_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.sidePadding)
                .padding(bottom = Spacing.large),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FormField(
                label = stringResource(R.string.add_place_name),
                value = form.name,
                onValueChange = { onFormChange(form.copy(name = it)) },
                error = state.errors[UserPlaceField.NAME],
            )

            Text(
                text = stringResource(R.string.add_place_category),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(UserPlaceCategories) { category ->
                    val selected = category == form.category
                    FilterChip(
                        selected = selected,
                        onClick = { onCategorySelect(category) },
                        label = {
                            Text(
                                text = category,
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
                    )
                }
            }
            state.errors[UserPlaceField.CATEGORY]?.let { error ->
                Text(
                    text = userPlaceErrorText(error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            FormField(
                label = stringResource(R.string.add_place_district),
                value = form.district,
                onValueChange = { onFormChange(form.copy(district = it)) },
                error = state.errors[UserPlaceField.DISTRICT],
            )
            FormField(
                label = stringResource(R.string.add_place_province),
                value = form.province,
                onValueChange = { onFormChange(form.copy(province = it)) },
            )
            FormField(
                label = stringResource(R.string.add_place_locality),
                value = form.locality,
                onValueChange = { onFormChange(form.copy(locality = it)) },
            )
            FormField(
                label = stringResource(R.string.add_place_latitude),
                value = form.latitude,
                onValueChange = { onFormChange(form.copy(latitude = it)) },
                error = state.errors[UserPlaceField.LATITUDE],
                keyboardType = KeyboardType.Decimal,
            )
            FormField(
                label = stringResource(R.string.add_place_longitude),
                value = form.longitude,
                onValueChange = { onFormChange(form.copy(longitude = it)) },
                error = state.errors[UserPlaceField.LONGITUDE],
                keyboardType = KeyboardType.Decimal,
            )
            FormField(
                label = stringResource(R.string.add_place_description),
                value = form.description,
                onValueChange = { onFormChange(form.copy(description = it)) },
                singleLine = false,
                minLines = 3,
            )
            FormField(
                label = stringResource(R.string.add_place_significance),
                value = form.significance,
                onValueChange = { onFormChange(form.copy(significance = it)) },
                singleLine = false,
                minLines = 2,
            )

            Text(
                text = stringResource(R.string.add_place_provenance_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.saveFailed) {
                Text(
                    text = stringResource(R.string.add_place_save_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = onSubmit,
                enabled = !state.isSaving,
                shape = StandardButtonShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) {
                Text(
                    text = stringResource(
                        if (state.isSaving) R.string.add_place_saving else R.string.add_place_save
                    ),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: UserPlaceError? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let {
            {
                Text(
                    text = userPlaceErrorText(it),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun userPlaceErrorText(error: UserPlaceError): String = when (error) {
    UserPlaceError.REQUIRED -> stringResource(R.string.add_place_error_required)
    UserPlaceError.UNKNOWN_CATEGORY -> stringResource(R.string.add_place_error_category)
    UserPlaceError.INVALID_LATITUDE -> stringResource(R.string.add_place_error_latitude)
    UserPlaceError.INVALID_LONGITUDE -> stringResource(R.string.add_place_error_longitude)
}

@Preview(name = "Add Place — Light")
@Preview(
    name = "Add Place — Dark",
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun AddPlacePreview() {
    AvalokanTheme {
        AddPlaceContent(
            state = AddPlaceUiState(
                form = UserPlaceForm(
                    name = "Patan Durbar Square",
                    category = "Historical",
                    district = "Lalitpur",
                    latitude = "27.6727",
                    longitude = "85.3250",
                ),
            ),
            onBackClick = {},
            onFormChange = {},
            onCategorySelect = {},
            onSubmit = {},
        )
    }
}
