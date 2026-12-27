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

package com.example.avalokan.data.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.example.avalokan.data.security.isValidEmail
import com.example.avalokan.data.security.signUpPasswordError
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface AuthResult {
    data object Success : AuthResult
    data class Error(val message: String) : AuthResult
}

/** Read-only view of the signed-in account for the Security screen. */
data class AccountInfo(
    val email: String? = null,
    val isEmailVerified: Boolean = false,
    val hasPasswordSignIn: Boolean = false,
    val isAnonymous: Boolean = true,
)

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { value -> cont.resume(value) { _, _, _ -> } }
    addOnFailureListener { error -> cont.resumeWithException(error) }
}

internal fun authErrorMessageFor(code: String?): String? = when (code) {
    "ERROR_INVALID_EMAIL" ->
        "That email address doesn’t look right. Please check it and try again."
    "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
        "Incorrect email or password. Please double-check and try again."
    "ERROR_USER_NOT_FOUND" ->
        "We couldn’t find an account with that email. Try creating one instead."
    "ERROR_USER_DISABLED" ->
        "This account has been disabled. Please contact support for help."
    "ERROR_EMAIL_ALREADY_IN_USE", "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
        "That email is already registered. Try logging in instead."
    "ERROR_WEAK_PASSWORD" ->
        "Your password is too weak. Use at least 8 characters with letters and numbers."
    "ERROR_NETWORK_REQUEST_FAILED" ->
        "No internet connection. Check your network and try again."
    "ERROR_TOO_MANY_REQUESTS" ->
        "Too many attempts. Please wait a few minutes and try again."
    "ERROR_OPERATION_NOT_ALLOWED" ->
        "This sign-in method isn’t available right now. Please try another."
    "ERROR_REQUIRES_RECENT_LOGIN", "ERROR_CREDENTIAL_TOO_OLD_LOGIN_AGAIN" ->
        "Please sign in again before changing your password."
    else -> null
}

internal fun friendlyMessage(e: Throwable) : String {
    if(e is GetCredentialCancellationException){
        return "Google sign-in was cancelled. You can try again anytime."
    }
    authErrorMessageFor((e as? FirebaseAuthException)?.errorCode)?.let { return it }
    return when(e){
        is java.net.UnknownHostException, is java.io.IOException -> "No internet connection. Check your network and try again."
        else -> "Something went wrong. Please try again later."
    }
}

@Singleton
class AuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val loginAttemptLimiter: LoginAttemptLimiter,
){
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private val _currentUser = MutableStateFlow(auth.currentUser)
    val currentUser: Flow<FirebaseUser?> = _currentUser.asStateFlow()

    private val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        _currentUser.value = firebaseAuth.currentUser
    }

    init {
        auth.addAuthStateListener(listener)
    }

    val isSignedInWithAccount: Boolean
        get() = auth.currentUser?.let { !it.isAnonymous } ?: false

    val accountInfo: Flow<AccountInfo?> = currentUser.map { user ->
        user?.let {
            AccountInfo(
                email = it.email?.takeIf { value -> value.isNotBlank() },
                isEmailVerified = it.isEmailVerified,
                hasPasswordSignIn = it.providerData.any { provider ->
                    provider.providerId == EmailAuthProvider.PROVIDER_ID
                },
                isAnonymous = it.isAnonymous,
            )
        }
    }

    suspend fun signInEmail(email: String, password: String) : AuthResult {
        if(!isValidEmail(email)){
            return AuthResult.Error(
                authErrorMessageFor("ERROR_INVALID_EMAIL")
                    ?: "That email address doesn’t look right. Please check it and try again.",
            )
        }
        loginAttemptLimiter.blockReasonIfLocked(email)?.let {
            return AuthResult.Error(it)
        }
        return runCatching {
            suspendCancellableCoroutine { cont ->
                auth.signInWithEmailAndPassword(email.trim(), password)
                    .addOnSuccessListener { cont.resume(Unit) {} }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
            loginAttemptLimiter.clearAttempts(email)
            AuthResult.Success
        }.getOrElse { error ->
            if (isCredentialFailure(error)) {
                loginAttemptLimiter.recordFailedAttempt(email)
                loginAttemptLimiter.blockReasonIfLocked(email)?.let { locked ->
                    return AuthResult.Error(locked)
                }
            }
            AuthResult.Error(friendlyMessage(error))
        }
    }
    //sp cd
    suspend fun signUpEmail(email: String, password: String): AuthResult {
        if (!isValidEmail(email)) {
            return AuthResult.Error(
                authErrorMessageFor("ERROR_INVALID_EMAIL")
                    ?: "That email address doesn’t look right. Please check it and try again.",
            )
        }
        signUpPasswordError(password)?.let { return AuthResult.Error(it) }
        return runCatching {
            suspendCancellableCoroutine { cont ->
                auth.createUserWithEmailAndPassword(email.trim(), password)
                    .addOnSuccessListener { cont.resume(Unit) {} }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
            // Ask Firebase to send the verification link after sign-up. A
            // failure here must not turn a successful account creation into an
            // error; the Security screen can resend it later.
            auth.currentUser?.sendEmailVerification()
                ?.addOnFailureListener { e ->
                    Log.w("AvalokanRepo", "Verification email failed to send", e)
                }
            AuthResult.Success
        }.getOrElse { AuthResult.Error(friendlyMessage(it)) }
    }

    /**
     * Sends a Firebase password-reset email. Unknown addresses report success so
     * the screen cannot be used to probe which emails have accounts.
     */
    suspend fun sendPasswordResetEmail(email: String): AuthResult {
        if (!isValidEmail(email)) {
            return AuthResult.Error(
                authErrorMessageFor("ERROR_INVALID_EMAIL")
                    ?: "That email address doesn’t look right. Please check it and try again.",
            )
        }
        return runCatching {
            auth.sendPasswordResetEmail(email.trim()).awaitResult()
            AuthResult.Success
        }.getOrElse { error ->
            val code = (error as? FirebaseAuthException)?.errorCode
            if (code == "ERROR_USER_NOT_FOUND") {
                AuthResult.Success
            } else {
                AuthResult.Error(friendlyMessage(error))
            }
        }
    }

    /**
     * Re-authenticates with the current password and updates it. Firebase
     * requires a recent login for this sensitive operation.
     */
    suspend fun changePassword(currentPassword: String, newPassword: String): AuthResult {
        signUpPasswordError(newPassword)?.let { return AuthResult.Error(it) }
        val user = auth.currentUser
        if (user == null || user.isAnonymous) {
            return AuthResult.Error("Sign in with an account before changing your password.")
        }
        val email = user.email
        if (email.isNullOrBlank()) {
            return AuthResult.Error(
                "This account doesn’t use an email and password. Use “Reset password” with your email instead."
            )
        }
        if (currentPassword.isEmpty()) {
            return AuthResult.Error("Enter your current password.")
        }
        return runCatching {
            val credential = EmailAuthProvider.getCredential(email, currentPassword)
            user.reauthenticate(credential).awaitResult()
            user.updatePassword(newPassword).awaitResult()
            AuthResult.Success
        }.getOrElse { AuthResult.Error(friendlyMessage(it)) }
    }

    /** Resends Firebase's verification link to the signed-in email account. */
    suspend fun sendVerificationEmail(): AuthResult {
        val user = auth.currentUser
        if (user == null || user.isAnonymous || user.email.isNullOrBlank()) {
            return AuthResult.Error("Sign in with an email account first.")
        }
        if (user.isEmailVerified) {
            return AuthResult.Success
        }
        return runCatching {
            user.sendEmailVerification().awaitResult()
            AuthResult.Success
        }.getOrElse { AuthResult.Error(friendlyMessage(it)) }
    }

    suspend fun signInGoogle(serverClientId: String): AuthResult =
        runCatching {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = CredentialManager.create(context).getCredential(context, request)
            val googleCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
            val firebaseCredential =
                GoogleAuthProvider.getCredential(googleCredential.idToken, null)
            linkOrSignIn(firebaseCredential)
            AuthResult.Success
        }.getOrElse { AuthResult.Error(friendlyMessage(it)) }

    private suspend fun linkOrSignIn(credential: AuthCredential) {
        val user = auth.currentUser
        if (user != null && user.isAnonymous) {
            suspendCancellableCoroutine { cont ->
                user.linkWithCredential(credential)
                    .addOnSuccessListener { cont.resume(Unit) {} }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
        } else {
            suspendCancellableCoroutine { cont ->
                auth.signInWithCredential(credential)
                    .addOnSuccessListener { cont.resume(Unit) {} }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
        }
    }

    fun signOut() {
        auth.signOut()
        auth.signInAnonymously()
            .addOnFailureListener { e ->
                Log.w("AvalokanRepo", "Anonymous re-sign-in failed", e)
            }
    }
}