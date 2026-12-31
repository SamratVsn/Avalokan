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

package com.example.avalokan.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.avalokan.R
import com.example.avalokan.domain.classification.HeritageGroup
import com.example.avalokan.domain.classification.PlaceBadge
import com.example.avalokan.domain.classification.StoryCategory
import com.example.avalokan.domain.model.Place

/**
 * Localisation boundary for classification labels. Domain and data layers
 * carry stable keys only; every user-visible word is resolved here.
 */

@StringRes
fun heritageFilterLabelRes(key: String): Int = when (HeritageGroup.fromKey(key)) {
    HeritageGroup.PAGODA_NEWA -> R.string.heritage_pagoda_newa
    HeritageGroup.STUPA_MONASTERY -> R.string.heritage_stupa_monastery
    HeritageGroup.SHIKHARA_GRANTHAKUTA -> R.string.heritage_shikhara_granthakuta
    HeritageGroup.SACRED_WATER -> R.string.heritage_sacred_water
    HeritageGroup.SACRED_LANDSCAPE -> R.string.heritage_sacred_landscape
    null -> R.string.filter_all
}

@Composable
fun heritageFilterLabel(key: String): String = stringResource(heritageFilterLabelRes(key))

/** A short, educational explanation shown under the selected Discover filter. */
@StringRes
fun heritageFilterHelpRes(key: String): Int? = when (HeritageGroup.fromKey(key)) {
    HeritageGroup.PAGODA_NEWA -> R.string.heritage_pagoda_newa_help
    HeritageGroup.STUPA_MONASTERY -> R.string.heritage_stupa_monastery_help
    HeritageGroup.SHIKHARA_GRANTHAKUTA -> R.string.heritage_shikhara_granthakuta_help
    HeritageGroup.SACRED_WATER -> R.string.heritage_sacred_water_help
    HeritageGroup.SACRED_LANDSCAPE -> R.string.heritage_sacred_landscape_help
    null -> null
}

@StringRes
fun placeBadgeLabelRes(badge: PlaceBadge): Int = when (badge) {
    PlaceBadge.UNESCO_HERITAGE -> R.string.badge_unesco_heritage
    PlaceBadge.BUDDHIST_HERITAGE -> R.string.badge_buddhist_heritage
    PlaceBadge.NEWA_ARCHITECTURE -> R.string.badge_newa_architecture
    PlaceBadge.SACRED_WATER_SYSTEM -> R.string.badge_sacred_water_system
    PlaceBadge.LIVING_HERITAGE -> R.string.badge_living_heritage
    PlaceBadge.ARCHAEOLOGICAL_SITE -> R.string.badge_archaeological_site
    PlaceBadge.HISTORIC_MONUMENT -> R.string.badge_historic_monument
    PlaceBadge.NATURAL_HERITAGE -> R.string.badge_natural_heritage
}

/**
 * Compact badge for any place card: the first verified classification badge,
 * falling back to the legacy editorial label when nothing is classified yet.
 */
@Composable
fun placeBadgeLabel(place: Place): String? =
    place.badges().firstOrNull()?.let { stringResource(placeBadgeLabelRes(it)) }
        ?: place.badge.takeIf { it.isNotBlank() }

@StringRes
fun storyCategoryLabelRes(category: StoryCategory): Int = when (category) {
    StoryCategory.HISTORY_CIVILIZATION -> R.string.story_category_history
    StoryCategory.ARCHITECTURE_HERITAGE -> R.string.story_category_architecture
    StoryCategory.RELIGION_PHILOSOPHY -> R.string.story_category_religion
    StoryCategory.FESTIVALS_TRADITIONS -> R.string.story_category_festivals
    StoryCategory.ART_CRAFTSMANSHIP -> R.string.story_category_art
    StoryCategory.PEOPLE_LEGENDS -> R.string.story_category_people
    StoryCategory.FOOD_CULTURE -> R.string.story_category_food
    StoryCategory.NATURE_SACRED_LANDSCAPES -> R.string.story_category_nature
    StoryCategory.LOCAL_COMMUNITIES -> R.string.story_category_communities
    StoryCategory.ARCHAEOLOGY -> R.string.story_category_archaeology
}
