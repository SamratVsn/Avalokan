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

package com.example.avalokan.data.local

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.avalokan.domain.model.Place
import com.example.avalokan.domain.model.userPlaceFromStored
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import javax.inject.Inject

private const val USER_PLACES_STORE = "user_places"
private val USER_PLACES = stringPreferencesKey("places")

private val Context.userPlacesDataStore by preferencesDataStore(
    name = USER_PLACES_STORE,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/**
 * Device-local storage for places the user added themselves. It deliberately
 * uses its own DataStore file so clearing the Firestore cache or resetting
 * preferences never removes user-created content.
 */
interface UserPlaceStore {
    val places: Flow<List<Place>>
    suspend fun add(place: Place)
}

/** Pure record codec: one URL-encoded record per line, no extra dependency. */
internal object UserPlaceCodec {
    private const val VERSION = "v1"
    private const val FIELD_COUNT = 11

    private fun encodeField(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun decodeField(value: String): String? =
        try {
            URLDecoder.decode(value, Charsets.UTF_8.name())
        } catch (_: IllegalArgumentException) {
            null
        }

    fun encode(places: List<Place>): String = places.joinToString("\n") { place ->
        listOf(
            VERSION,
            place.id,
            place.name,
            place.description,
            place.category,
            place.province,
            place.district,
            place.locality,
            place.significance,
            place.latitude?.toString().orEmpty(),
            place.longitude?.toString().orEmpty(),
        ).joinToString("|") { encodeField(it) }
    }

    fun decode(raw: String?): List<Place> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val rawFields = line.split('|')
            if (rawFields.size != FIELD_COUNT) return@mapNotNull null
            val fields = rawFields.map { decodeField(it) ?: return@mapNotNull null }
            if (fields[0] != VERSION) return@mapNotNull null
            val id = fields[1].takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val latitude = fields[9].toDoubleOrNull() ?: return@mapNotNull null
            val longitude = fields[10].toDoubleOrNull() ?: return@mapNotNull null
            if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
                return@mapNotNull null
            }
            userPlaceFromStored(
                id = id,
                name = fields[2],
                description = fields[3],
                category = fields[4],
                province = fields[5],
                district = fields[6],
                locality = fields[7],
                significance = fields[8],
                latitude = latitude,
                longitude = longitude,
            )
        }.toList()
    }
}

class LocalUserPlaceStore @Inject constructor(
    @ApplicationContext appContext: Context,
) : UserPlaceStore {

    private val context: Context = appContext.applicationContext

    override val places: Flow<List<Place>> = context.userPlacesDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> UserPlaceCodec.decode(prefs[USER_PLACES]) }

    override suspend fun add(place: Place) {
        context.userPlacesDataStore.edit { prefs ->
            val current = UserPlaceCodec.decode(prefs[USER_PLACES])
                .filterNot { it.id == place.id }
            prefs[USER_PLACES] = UserPlaceCodec.encode(current + place)
        }
    }
}
