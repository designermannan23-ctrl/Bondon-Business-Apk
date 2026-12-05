package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.BondhonApp
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class AuthRepository(
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(fsError ?: error, OperationType.GET, "users/$uid")
                }
                throw error
            }

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser> {
        return try {
            val cleanEmail = email.trim()
            require(cleanEmail.isNotBlank()) { "ইমেইল প্রদান করুন।" }
            require(password.isNotEmpty()) { "পাসওয়ার্ড প্রদান করুন।" }
            val res = auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = res.user ?: error("ব্যবহারকারীর তথ্য পাওয়া যায়নি।")
            ensureUserProfileBootstrapped(user)
            syncFcmToken(user.uid)
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AuthRepository", "Email sign-in failed", e)
            Result.failure(e)
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        return try {
            val cleanEmail = email.trim()
            require(cleanEmail.isNotBlank()) { "পাসওয়ার্ড রিসেটের জন্য ইমেইল লিখুন।" }
            auth.sendPasswordResetEmail(cleanEmail).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithGoogle(context: Context): Result<FirebaseUser> {
        return try {
            val clientId = context.getString(R.string.default_web_client_id)
            val credentialManager = CredentialManager.create(context)
            val option = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val activity = context as? Activity
                ?: return Result.failure(IllegalStateException("অ্যাক্টিভিটি পাওয়া যায়নি।"))
            val result = credentialManager.getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authRes = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                val user = authRes.user ?: error("Google লগইন ব্যর্থ হয়েছে।")
                ensureUserProfileBootstrapped(user)
                syncFcmToken(user.uid)
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("অপ্রত্যাশিত ক্রেডেনশিয়াল ধরন।"))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled: ${e.message}", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfileBootstrapped(user: FirebaseUser): Result<Unit> {
        val docRef = db.collection("users").document(user.uid)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val isRootSuperAdmin = user.uid == BondhonApp.SUPER_ADMIN_UID
                val assignedRole = if (isRootSuperAdmin) UserRole.SUPER_ADMIN.key else UserRole.MEMBER.key
                val payload = mapOf(
                    "uid" to user.uid,
                    "email" to (user.email ?: ""),
                    "displayName" to (user.displayName?.takeIf { it.isNotBlank() }
                        ?: if (isRootSuperAdmin) "সুপার অ্যাডমিন" else "বন্ধন সদস্য"),
                    "role" to assignedRole,
                    "organizationId" to BondhonApp.ORG_ID,
                    "assignedBusinessIds" to emptyList<String>(),
                    "fcmTokens" to emptyList<String>(),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                if (isRootSuperAdmin) {
                    ensureOrganizationInitialized()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun ensureOrganizationInitialized() {
        val orgRef = db.collection("organizations").document(BondhonApp.ORG_ID)
        try {
            val snap = orgRef.get().await()
            if (!snap.exists()) {
                orgRef.set(
                    mapOf(
                        "name" to "বন্ধন বিজনেস গ্রুপ",
                        "tagline" to "সম্মিলিত বিনিয়োগ, স্বচ্ছ হিসাব ও টেকসই সমৃদ্ধি",
                        "monthlyDueAmountPoisha" to 100000L,
                        "retainedEarningsPoisha" to 0L,
                        "reserveFundPoisha" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, orgRef.path)
        }
    }

    suspend fun syncFcmToken(uid: String) {
        try {
            val token = Firebase.messaging.token.await()
            if (token.isNotBlank()) {
                db.collection("users").document(uid)
                    .update(
                        mapOf(
                            "fcmTokens" to FieldValue.arrayUnion(token),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
        } catch (e: Exception) {
            Log.w("AuthRepository", "FCM token sync skipped: ${e.message}")
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Clear credential state failed: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }
}
