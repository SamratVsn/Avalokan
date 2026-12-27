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

package com.example.avalokan.data.user

import android.util.Log
import com.example.avalokan.data.auth.observeAuthState
import com.example.avalokan.data.firestore.asStringList
import com.example.avalokan.data.local.PreferencesStore
import com.example.avalokan.data.security.isSafeDocumentId
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The five user-curated collections kept locally and mirrored to Firestore. */
data class UserLibrary(
    val savedPlaceIds: Set<String> = emptySet(),
    val favoriteEventIds: Set<String> = emptySet(),
    val visitedPlaceIds: Set<String> = emptySet(),
    val likedStoryIds: Set<String> = emptySet(),
    val savedStoryIds: Set<String> = emptySet(),
    val updatedAt: Long = 0L,
) {
    val isEmpty: Boolean
        get() = savedPlaceIds.isEmpty() &&
            favoriteEventIds.isEmpty() &&
            visitedPlaceIds.isEmpty() &&
            likedStoryIds.isEmpty() &&
            savedStoryIds.isEmpty()

    /** Content equality that ignores the sync timestamp. */
    fun sameCollections(other: UserLibrary): Boolean =
        savedPlaceIds == other.savedPlaceIds &&
            favoriteEventIds == other.favoriteEventIds &&
            visitedPlaceIds == other.visitedPlaceIds &&
            likedStoryIds == other.likedStoryIds &&
            savedStoryIds == other.savedStoryIds

    companion object {
        private fun parseIds(value: Any?): Set<String> =
            value.asStringList().filter(::isSafeDocumentId).toSet()

        /**
         * Maps a `users/{uid}` document's fields to a library. Kept free of
         * [com.google.firebase.firestore.DocumentSnapshot] so it can be tested
         * without Firestore.
         */
        fun fromField(field: (String) -> Any?): UserLibrary = UserLibrary(
            savedPlaceIds = parseIds(field("savedPlaceIds")),
            favoriteEventIds = parseIds(field("favoriteEventIds")),
            visitedPlaceIds = parseIds(field("visitedPlaceIds")),
            likedStoryIds = parseIds(field("likedStoryIds")),
            savedStoryIds = parseIds(field("savedStoryIds")),
            updatedAt = (field("collectionsUpdatedAt") as? Number)?.toLong() ?: 0L,
        )
    }

    /** Firestore merge payload. IDs are sorted so writes stay deterministic. */
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "savedPlaceIds" to savedPlaceIds.sorted(),
        "favoriteEventIds" to favoriteEventIds.sorted(),
        "visitedPlaceIds" to visitedPlaceIds.sorted(),
        "likedStoryIds" to likedStoryIds.sorted(),
        "savedStoryIds" to savedStoryIds.sorted(),
        "collectionsUpdatedAt" to updatedAt,
    )
}

private data class UserLibraryCollections(
    val savedPlaceIds: Set<String>,
    val favoriteEventIds: Set<String>,
    val visitedPlaceIds: Set<String>,
    val likedStoryIds: Set<String>,
    val savedStoryIds: Set<String>,
)

private data class RemoteLibrary(
    val library: UserLibrary?,
    val fromCache: Boolean,
)

enum class LibrarySyncAction { NONE, PUSH_LOCAL, APPLY_REMOTE }

/**
 * Last-writer-wins reconciliation between the offline-first local library and
 * the Firestore copy. A missing or timestamp-less remote document is treated as
 * "nothing stored yet", so an existing local library is pushed rather than
 * wiped. Equal timestamps with different content prefer the server copy so two
 * devices converge deterministically.
 */
fun decideLibrarySync(local: UserLibrary, remote: UserLibrary?): LibrarySyncAction {
    if (remote == null || remote.updatedAt == 0L) {
        return if (local.isEmpty) LibrarySyncAction.NONE else LibrarySyncAction.PUSH_LOCAL
    }
    if (local.sameCollections(remote)) return LibrarySyncAction.NONE
    return if (remote.updatedAt >= local.updatedAt) {
        LibrarySyncAction.APPLY_REMOTE
    } else {
        LibrarySyncAction.PUSH_LOCAL
    }
}

/**
 * One-time union used when a guest library on this device is claimed by a new
 * account. Union prevents a guest's saved items from overwriting an existing
 * account library on first sign-in.
 */
fun mergeUserLibraries(local: UserLibrary, remote: UserLibrary, now: Long): UserLibrary =
    UserLibrary(
        savedPlaceIds = local.savedPlaceIds + remote.savedPlaceIds,
        favoriteEventIds = local.favoriteEventIds + remote.favoriteEventIds,
        visitedPlaceIds = local.visitedPlaceIds + remote.visitedPlaceIds,
        likedStoryIds = local.likedStoryIds + remote.likedStoryIds,
        savedStoryIds = local.savedStoryIds + remote.savedStoryIds,
        updatedAt = maxOf(now, local.updatedAt, remote.updatedAt) + 1,
    )

/**
 * Keeps the DataStore library and the signed-in account's `users/{uid}` fields
 * in sync for as long as the app process lives.
 *
 * - Guests never touch Firestore; their library stays strictly local.
 * - On sign-in the remote snapshot is read first so an empty new-device cache
 *   can never overwrite an existing account library.
 * - Local changes are pushed with a monotonic timestamp; remote snapshots that
 *   carry a newer timestamp are applied back into DataStore atomically.
 * - Signing out clears the local library once the account-owned snapshot is no
 *   longer active, so one account's saved items cannot leak to another user.
 */
@Singleton
class UserLibrarySync @Inject constructor(
    private val preferences: PreferencesStore,
) {
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)

    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            auth.observeAuthState().collectLatest { state ->
                val accountUid = state.uid?.takeIf { !state.isAnonymous && it.isNotBlank() }
                if (accountUid == null) {
                    releaseAccountLibrary()
                } else {
                    syncForAccount(accountUid)
                }
            }
        }
    }

    /**
     * When no account is signed in, a library still marked with an owner was
     * left behind by a previous account (e.g. after sign-out). Drop it; guest
     * libraries have a null owner and are intentionally preserved.
     */
    private suspend fun releaseAccountLibrary() {
        if (preferences.libraryOwnerUid.first() != null) {
            preferences.clearLibrary()
        }
    }

    private suspend fun syncForAccount(uid: String) = coroutineScope {
        val previousOwner = preferences.libraryOwnerUid.first()
        val isGuestClaim = previousOwner == null
        if (previousOwner != null && previousOwner != uid) {
            // A different account left a library on this device; drop it before
            // syncing so one account's saved items never leak into another.
            preferences.clearLibrary()
            preferences.setLibraryOwner(uid)
        }

        val mutex = Mutex()
        var lastSynced: UserLibrary? = null
        var latestRemote: UserLibrary? = null
        var hasRemoteSnapshot = false
        var hasAuthoritativeRemote = false
        var mergedGuestClaim = false

        // combine() has typed overloads only up to five flows; group the five
        // collections first so the timestamp is read in one atomic snapshot.
        fun collectionsFlow(): Flow<UserLibraryCollections> = combine(
            preferences.savedPlaceIds,
            preferences.favoriteEventIds,
            preferences.visitedPlaceIds,
            preferences.likedStoryIds,
            preferences.savedStoryIds,
        ) { saved, favorites, visited, likedStories, savedStories ->
            UserLibraryCollections(saved, favorites, visited, likedStories, savedStories)
        }

        fun localLibraryFlow(): Flow<UserLibrary> = combine(
            collectionsFlow(),
            preferences.libraryUpdatedAt,
        ) { collections, updatedAt ->
            UserLibrary(
                savedPlaceIds = collections.savedPlaceIds,
                favoriteEventIds = collections.favoriteEventIds,
                visitedPlaceIds = collections.visitedPlaceIds,
                likedStoryIds = collections.likedStoryIds,
                savedStoryIds = collections.savedStoryIds,
                updatedAt = updatedAt,
            )
        }

        suspend fun readLocal(): UserLibrary = localLibraryFlow().first()

        suspend fun reconcile(local: UserLibrary, remote: UserLibrary?) {
            if (lastSynced?.sameCollections(local) == true) return

            // A guest library being claimed must wait for a server answer so a
            // stale cache or an offline timeout cannot push guest data over the
            // account's existing remote library.
            if (isGuestClaim && !hasAuthoritativeRemote) return

            if (isGuestClaim && !mergedGuestClaim && remote != null &&
                remote.updatedAt > 0L && !local.isEmpty && !remote.isEmpty &&
                !local.sameCollections(remote)
            ) {
                mergedGuestClaim = true
                val merged = mergeUserLibraries(local, remote, System.currentTimeMillis())
                if (push(uid, merged)) {
                    preferences.applySyncedLibrary(
                        savedPlaceIds = merged.savedPlaceIds,
                        favoriteEventIds = merged.favoriteEventIds,
                        visitedPlaceIds = merged.visitedPlaceIds,
                        likedStoryIds = merged.likedStoryIds,
                        savedStoryIds = merged.savedStoryIds,
                        updatedAt = merged.updatedAt,
                        ownerUid = uid,
                    )
                    lastSynced = merged
                } else {
                    // Retry the union on the next snapshot/local change.
                    mergedGuestClaim = false
                }
                return
            }

            when (decideLibrarySync(local, remote)) {
                LibrarySyncAction.NONE -> {
                    lastSynced = if (remote != null && local.sameCollections(remote)) {
                        local.copy(updatedAt = maxOf(local.updatedAt, remote.updatedAt))
                    } else {
                        local
                    }
                    if (isGuestClaim) preferences.setLibraryOwner(uid)
                }

                LibrarySyncAction.APPLY_REMOTE -> {
                    val incoming = remote ?: return
                    preferences.applySyncedLibrary(
                        savedPlaceIds = incoming.savedPlaceIds,
                        favoriteEventIds = incoming.favoriteEventIds,
                        visitedPlaceIds = incoming.visitedPlaceIds,
                        likedStoryIds = incoming.likedStoryIds,
                        savedStoryIds = incoming.savedStoryIds,
                        updatedAt = incoming.updatedAt,
                        ownerUid = uid,
                    )
                    lastSynced = incoming
                }

                LibrarySyncAction.PUSH_LOCAL -> {
                    val toPush = if (local.updatedAt > 0L) {
                        local
                    } else {
                        local.copy(updatedAt = System.currentTimeMillis())
                    }
                    if (push(uid, toPush)) {
                        if (toPush != local) {
                            preferences.applySyncedLibrary(
                                savedPlaceIds = toPush.savedPlaceIds,
                                favoriteEventIds = toPush.favoriteEventIds,
                                visitedPlaceIds = toPush.visitedPlaceIds,
                                likedStoryIds = toPush.likedStoryIds,
                                savedStoryIds = toPush.savedStoryIds,
                                updatedAt = toPush.updatedAt,
                                ownerUid = uid,
                            )
                        }
                        if (isGuestClaim) preferences.setLibraryOwner(uid)
                        lastSynced = toPush
                    }
                }
            }
        }

        val initialSnapshot = CompletableDeferred<Unit>()
        val remoteJob = launch {
            remoteSnapshots(uid).collect { remote ->
                initialSnapshot.complete(Unit)
                mutex.withLock {
                    hasRemoteSnapshot = true
                    hasAuthoritativeRemote = hasAuthoritativeRemote || !remote.fromCache
                    latestRemote = remote.library
                    reconcile(readLocal(), remote.library)
                }
            }
        }

        // Wait briefly for Firestore's initial snapshot so local startup data
        // does not race ahead of an existing account library. Offline reads
        // usually answer from Firestore's cache immediately.
        withTimeoutOrNull(INITIAL_SNAPSHOT_TIMEOUT_MS) { initialSnapshot.await() }

        try {
            localLibraryFlow().collect { local ->
                mutex.withLock {
                    reconcile(local, if (hasRemoteSnapshot) latestRemote else null)
                }
            }
        } finally {
            remoteJob.cancel()
        }
    }

    private fun remoteSnapshots(uid: String): Flow<RemoteLibrary> = callbackFlow {
        val registration = firestore.collection("users").document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Library listen failed for $uid", error)
                    return@addSnapshotListener
                }
                val remote = snapshot?.takeIf { it.exists() }?.let { doc ->
                    UserLibrary.fromField { doc.get(it) }
                }
                trySend(
                    RemoteLibrary(
                        library = remote,
                        fromCache = snapshot?.metadata?.isFromCache ?: true,
                    )
                )
            }
        awaitClose { registration.remove() }
    }

    private suspend fun push(uid: String, library: UserLibrary): Boolean {
        val payload = library.toFirestoreMap()
        val acknowledged = try {
            withTimeoutOrNull(WRITE_TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    firestore.collection("users").document(uid)
                        .set(payload, SetOptions.merge())
                        .addOnSuccessListener { cont.resume(Unit) { _, _, _ -> } }
                        .addOnFailureListener { cont.resumeWithException(it) }
                }
                true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Library push failed for $uid", e)
            false
        }
        if (acknowledged == null) {
            Log.w(TAG, "Library push timed out for $uid")
        }
        return acknowledged == true
    }

    private companion object {
        const val TAG = "AvalokanRepo"
        const val INITIAL_SNAPSHOT_TIMEOUT_MS = 5_000L
        const val WRITE_TIMEOUT_MS = 10_000L
    }
}
