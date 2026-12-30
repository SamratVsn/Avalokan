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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.avalokan.navigateTab
import com.example.avalokan.ui.category.CategoryPlacesScreen
import com.example.avalokan.ui.detail.EventDetailScreen
import com.example.avalokan.ui.detail.PlaceDetailScreen
import com.example.avalokan.ui.detail.StoryDetailScreen
import com.example.avalokan.ui.discover.DiscoverScreen
import com.example.avalokan.ui.events.EventScreen
import com.example.avalokan.ui.home.AvalokanHome
import com.example.avalokan.ui.nearby.NearbyHeritageScreen
import com.example.avalokan.ui.auth.LoginScreen
import com.example.avalokan.ui.navigation.NavDestination.CategoryPlaces
import com.example.avalokan.ui.navigation.NavDestination.Discover
import com.example.avalokan.ui.navigation.NavDestination.EditProfile
import com.example.avalokan.ui.navigation.NavDestination.EventDetail
import com.example.avalokan.ui.navigation.NavDestination.Home
import com.example.avalokan.ui.navigation.NavDestination.Events
import com.example.avalokan.ui.navigation.NavDestination.Login
import com.example.avalokan.ui.navigation.NavDestination.NearbyHeritage
import com.example.avalokan.ui.navigation.NavDestination.PlaceDetail
import com.example.avalokan.ui.navigation.NavDestination.Profile
import com.example.avalokan.ui.navigation.NavDestination.SavedPlaces
import com.example.avalokan.ui.navigation.NavDestination.Security
import com.example.avalokan.ui.navigation.NavDestination.Settings
import com.example.avalokan.ui.navigation.NavDestination.StoryDetail
import com.example.avalokan.ui.navigation.NavDestination.Updates
import com.example.avalokan.ui.profile.EditProfileScreen
import com.example.avalokan.ui.profile.ProfileScreen
import com.example.avalokan.ui.profile.ProfileViewModel
import com.example.avalokan.ui.profile.SavedPlacesScreen
import com.example.avalokan.ui.settings.SecurityScreen
import com.example.avalokan.ui.settings.SettingsScreen
import com.example.avalokan.ui.settings.SettingsViewModel
import com.example.avalokan.ui.updates.UpdatesScreen

@Composable
fun AvalokanNavHost(
    navController: NavHostController,
    modifier : Modifier = Modifier
){
    // Safety net for every destination, current and future: a keyboard opened
    // on one screen never survives a navigation onto the next. Screens still
    // dismiss explicitly before navigating; this catches anything they miss.
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    DisposableEffect(navController, keyboard, focusManager) {
        val listener = NavController.OnDestinationChangedListener { _, _, _ ->
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    NavHost(
        navController = navController,
        startDestination = Home.route,
        modifier = modifier
    ){
        composable(route = Home.route){
            AvalokanHome(
                onStoryClick = { id -> navController.navigate(StoryDetail.createRoute(id)) },
                onPlaceClick = { id -> navController.navigate(PlaceDetail.createRoute(id)) },
                onExploreEventsClick = { navController.navigateTab(Events.route) },
                onViewAllCategoryClick = { category ->
                    navController.navigate(CategoryPlaces.createRoute(category))
                },
                onViewAllPlacesClick = { navController.navigateTab(Discover.route) },
                onViewAllNearbyClick = { navController.navigate(NearbyHeritage.route) },
                onNotificationsClick = { navController.navigate(Updates.route) }
            )
        }

        composable(route = Updates.route) {
            UpdatesScreen(
                onBackClick = { navController.navigateUp() },
                onStoryClick = { id -> navController.navigate(StoryDetail.createRoute(id)) },
                onEventClick = { id -> navController.navigate(EventDetail.createRoute(id)) }
            )
        }

        composable(route = NearbyHeritage.route) {
            NearbyHeritageScreen(
                onBackClick = { navController.navigateUp() },
                onPlaceClick = { id -> navController.navigate(PlaceDetail.createRoute(id)) },
                onBrowseAllClick = { navController.navigateTab(Discover.route) }
            )
        }

        composable(route = Discover.route) {
            DiscoverScreen(
                onPlaceClick = { id -> navController.navigate(PlaceDetail.createRoute(id)) },
                onExploreEventsClick = { navController.navigateTab(Events.route) }
            )
        }

        composable(route = Events.route){
            EventScreen(
                onEventClick = { id -> navController.navigate(EventDetail.createRoute(id)) },
                onExplorePlacesClick = { navController.navigateTab(Discover.route) }
            )
        }

        composable(route = Profile.route){
            ProfileScreen(
                onSettingsClick = { navController.navigate(Settings.route) },
                onEditProfileClick = { navController.navigate(EditProfile.route) },
                onLoginClick = { navController.navigate(Login.route) },
                onSeeAllSavedClick = { navController.navigate(SavedPlaces.route) },
                onPlaceClick = { id -> navController.navigate(PlaceDetail.createRoute(id)) },
                onEventClick = { id -> navController.navigate(EventDetail.createRoute(id)) },
                onStoryClick = { id -> navController.navigate(StoryDetail.createRoute(id)) },
                onDiscoverClick = { navController.navigateTab(Discover.route) },
                onEventsClick = { navController.navigateTab(Events.route) }
            )
        }

        composable(route = SavedPlaces.route) {
            SavedPlacesScreen(
                onBackClick = { navController.navigateUp() },
                onPlaceClick = { id -> navController.navigate(PlaceDetail.createRoute(id)) },
                onDiscoverClick = { navController.navigateTab(Discover.route) }
            )
        }

        composable(route = Settings.route){
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            SettingsScreen(
                onBackClick = { navController.navigateUp() },
                onEditProfileClick = { navController.navigate(EditProfile.route) },
                onSecurityClick = { navController.navigate(Security.route) },
                onLoginClick = { navController.navigate(Login.route) },
                onLogoutClick = {
                    settingsViewModel.signOut()
                    navController.navigate(Login.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            inclusive = true
                        }
                    }
                }
            )
        }
        composable(route = Security.route) {
            SecurityScreen(
                onBackClick = { navController.navigateUp() },
                onLoginClick = { navController.navigate(Login.route) }
            )
        }
        composable(route = EditProfile.route){ entry ->
            // Shared with Profile so edits reflect immediately on return.
            // Keyed on this destination's back stack entry so the reference is
            // created once per entry and stays valid across recompositions.
            val profileEntry = remember(entry) {
                navController.getBackStackEntry(Profile.route)
            }
            EditProfileScreen(
                onBackClick = { navController.navigateUp() },
                onSaved = { navController.navigateUp() },
                viewModel = hiltViewModel<ProfileViewModel>(profileEntry)
            )
        }

        composable(
            route = StoryDetail.route,
            arguments = listOf(navArgument(StoryDetail.ARG) { type = NavType.StringType })
        ) {
            StoryDetailScreen(
                onBackClick = { navController.navigateUp() },
                onPlaceClick = { id -> navController.navigate(PlaceDetail.createRoute(id)) }
            )
        }

        composable(
            route = CategoryPlaces.route,
            arguments = listOf(navArgument(CategoryPlaces.ARG) { type = NavType.StringType })
        ) {
            CategoryPlacesScreen(
                onBackClick = { navController.navigateUp() },
                onPlaceClick = { id -> navController.navigate(PlaceDetail.createRoute(id)) },
                onBrowseAllClick = { navController.navigateTab(Discover.route) }
            )
        }

        composable(
            route = PlaceDetail.route,
            arguments = listOf(navArgument(PlaceDetail.ARG) { type = NavType.StringType })
        ) {
            PlaceDetailScreen(
                onBackClick = { navController.navigateUp() },
                onPlaceClick = { id -> navController.navigate(PlaceDetail.createRoute(id)) },
                onStoryClick = { id -> navController.navigate(StoryDetail.createRoute(id)) },
            )
        }

        composable(
            route = EventDetail.route,
            arguments = listOf(navArgument(EventDetail.ARG) { type = NavType.StringType })
        ) {
            EventDetailScreen(
                onBackClick = { navController.navigateUp() },
            )
        }

        composable(route = Login.route){
            LoginScreen(
                onLoggedIn = {
                    navController.navigate(Home.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            inclusive = true
                        }
                    }
                }
            )
        }
    }
}