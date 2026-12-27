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

package com.example.avalokan.ui.navigation

import android.net.Uri
import androidx.annotation.StringRes
import com.example.avalokan.R

sealed interface NavDestination {
    val route: String
    @get:StringRes val titleRes: Int

    data object Home : NavDestination {
        override val route = "home"
        override val titleRes = R.string.home
    }
    data object Discover : NavDestination {
        override val route = "discover"
        override val titleRes = R.string.discover
    }
    data object Events : NavDestination {
        override val route = "events"
        override val titleRes = R.string.events
    }
    data object Profile : NavDestination {
        override val route = "profile"
        override val titleRes = R.string.profile
    }
    data object Settings : NavDestination {
        override val route = "settings"
        override val titleRes = R.string.settings
    }
    data object Login : NavDestination {
        override val route = "login"
        override val titleRes = R.string.logIn
    }
    data object EditProfile : NavDestination {
        override val route = "edit_profile"
        override val titleRes = R.string.editProfile
    }

    /** Account security: password, email verification, reset links. */
    data object Security : NavDestination {
        override val route = "security"
        override val titleRes = R.string.security
    }

    /** In-app updates feed opened from the Home notification bell. */
    data object Updates : NavDestination {
        override val route = "updates"
        override val titleRes = R.string.notifications
    }

    /** Full list of saved places, reached from Profile's "See all". */
    data object SavedPlaces : NavDestination {
        override val route = "saved_places"
        override val titleRes = R.string.savedPlaces
    }

    /** All heritage places sorted by distance from the user. */
    data object NearbyHeritage : NavDestination {
        override val route = "nearby_heritage"
        override val titleRes = R.string.nearby_heritage_title
    }

    data object EventDetail : NavDestination {
        const val ARG = "eventId"
        override val route = "event_detail/{eventId}"
        override val titleRes = R.string.event_detail
        fun createRoute(eventId: String) = "event_detail/$eventId"
    }

    data object PlaceDetail : NavDestination {
        const val ARG = "placeId"
        override val route = "place_detail/{placeId}"
        override val titleRes = R.string.place_detail
        fun createRoute(placeId: String) = "place_detail/$placeId"
    }

    data object StoryDetail : NavDestination {
        const val ARG = "storyId"
        override val route = "story_detail/{storyId}"
        override val titleRes = R.string.story_detail
        fun createRoute(storyId: String) = "story_detail/$storyId"
    }

    /**
     * "View All" listing for one place category. The category travels as a
     * navigation argument so every category card reuses the same destination.
     */
    data object CategoryPlaces : NavDestination {
        const val ARG = "category"
        override val route = "category/{category}"
        override val titleRes = R.string.explore_places
        fun createRoute(category: String) = "category/${Uri.encode(category)}"
    }
}