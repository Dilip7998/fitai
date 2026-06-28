package com.fitai.app

import android.content.Context
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

data class AuthResult(val success: Boolean, val message: String = "")

class AuthManager(private val context: Context) {
    private val app: FirebaseApp? = FirebaseApp.initializeApp(context)
    private val auth: FirebaseAuth? = app?.let { FirebaseAuth.getInstance(it) }

    init {
        if (auth?.currentUser != null) createUserDocument()
    }

    val isConfigured: Boolean get() = app != null
    val isSignedIn: Boolean get() = auth?.currentUser != null
    val userId: String get() = auth?.currentUser?.uid.orEmpty()
    val email: String get() = auth?.currentUser?.email.orEmpty()
    val displayName: String
        get() = auth?.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth?.currentUser?.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: "Athlete"

    suspend fun signInWithGoogle(): AuthResult {
        val firebaseAuth = auth ?: return missingConfig()
        val clientIdResource = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (clientIdResource == 0) return missingConfig()

        return try {
            val googleOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(context.getString(clientIdResource))
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder().addCredentialOption(googleOption).build()
            val credential = CredentialManager.create(context).getCredential(context, request).credential
            if (credential !is CustomCredential || credential.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                AuthResult(false, "The selected credential is not a Google account.")
            } else {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val result = awaitAuth { callback ->
                    firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                        .addOnCompleteListener { callback(it.isSuccessful, it.exception?.localizedMessage) }
                }
                if (result.success) createUserDocument()
                result
            }
        } catch (_: NoCredentialException) {
            AuthResult(false, "No Google account is available on this device.")
        } catch (error: Exception) {
            AuthResult(false, error.localizedMessage ?: "Google sign-in was cancelled.")
        }
    }

    suspend fun signInWithEmail(email: String, password: String): AuthResult {
        val firebaseAuth = auth ?: return missingConfig()
        if (email.isBlank() || password.length < 6) return AuthResult(false, "Enter a valid email and at least 6 password characters.")
        val result = awaitAuth { callback ->
            firebaseAuth.signInWithEmailAndPassword(email.trim(), password)
                .addOnCompleteListener { callback(it.isSuccessful, it.exception?.localizedMessage) }
        }
        if (result.success) createUserDocument()
        return result
    }

    suspend fun createAccount(name: String, email: String, password: String): AuthResult {
        val firebaseAuth = auth ?: return missingConfig()
        if (name.isBlank()) return AuthResult(false, "Enter your name.")
        if (email.isBlank() || password.length < 6) return AuthResult(false, "Enter a valid email and at least 6 password characters.")
        val result = awaitAuth { callback ->
            firebaseAuth.createUserWithEmailAndPassword(email.trim(), password)
                .addOnCompleteListener { callback(it.isSuccessful, it.exception?.localizedMessage) }
        }
        if (result.success) {
            val profile = UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()
            suspendCoroutine<Unit> { continuation -> auth.currentUser?.updateProfile(profile)?.addOnCompleteListener { continuation.resume(Unit) } ?: continuation.resume(Unit) }
            createUserDocument()
        }
        return result
    }

    fun signOut() = auth?.signOut()

    private fun createUserDocument() {
        val user = auth?.currentUser ?: return
        val name = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: "Athlete"
        val db = FirebaseFirestore.getInstance(app!!)
        db.collection("users").document(user.uid).set(
            mapOf("name" to name, "email" to user.email, "updatedAt" to System.currentTimeMillis()),
            com.google.firebase.firestore.SetOptions.merge()
        )
        db.collection("publicProfiles").document(user.uid).set(
            mapOf("name" to name, "updatedAt" to System.currentTimeMillis()),
            com.google.firebase.firestore.SetOptions.merge()
        )
    }

    private suspend fun awaitAuth(block: (((Boolean, String?) -> Unit)) -> Unit): AuthResult =
        suspendCoroutine { continuation ->
            block { success, error -> continuation.resume(AuthResult(success, error ?: if (success) "Success" else "Authentication failed.")) }
        }

    private fun missingConfig() = AuthResult(false, "Firebase is not configured. Add app/google-services.json, sync, and rebuild.")
}
