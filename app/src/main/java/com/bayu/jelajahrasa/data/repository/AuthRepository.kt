package com.bayu.jelajahrasa.data.repository

import com.bayu.jelajahrasa.data.remote.FirestoreDataSource
import com.bayu.jelajahrasa.data.remote.UserProfileDto
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestoreDataSource: FirestoreDataSource = FirestoreDataSource()
) {

    val currentUser: FirebaseUser?
        get() = firebaseAuth.currentUser

    val authState: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }

        firebaseAuth.addAuthStateListener(listener)
        trySend(firebaseAuth.currentUser)

        awaitClose {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }.distinctUntilChanged()

    suspend fun register(nickname: String, email: String, password: String): FirebaseUser {
        val result = firebaseAuth.createUserWithEmailAndPassword(email, password).await()
        val user = result.user ?: throw IllegalStateException("Pendaftaran akun gagal.")

        val profileUpdates = UserProfileChangeRequest.Builder()
            .setDisplayName(nickname.trim())
            .build()

        user.updateProfile(profileUpdates).await()

        try {
            firestoreDataSource.saveUserProfile(
                uid = user.uid,
                displayName = nickname.trim(),
                email = email.trim()
            )
        } catch (e: Exception) {
            // Profile save failed, but Firebase Auth user is created.
        }

        return user
    }

    suspend fun updateNickname(nickname: String): FirebaseUser {
        val user = firebaseAuth.currentUser ?: throw IllegalStateException("Pengguna belum login.")
        val cleanNickname = nickname.trim()

        val profileUpdates = UserProfileChangeRequest.Builder()
            .setDisplayName(cleanNickname)
            .build()

        user.updateProfile(profileUpdates).await()

        firestoreDataSource.saveUserProfile(
            uid = user.uid,
            displayName = cleanNickname,
            email = user.email.orEmpty()
        )

        return user
    }

    suspend fun getUserProfileFromFirestore(): UserProfileDto? {
        val uid = currentUser?.uid ?: return null
        val result = firestoreDataSource.getUserProfile(uid)
        return result.getOrNull()
    }

    suspend fun login(email: String, password: String): FirebaseUser {
        return firebaseAuth
            .signInWithEmailAndPassword(email.trim(), password)
            .await()
            .user ?: throw IllegalStateException("Login gagal.")
    }

    suspend fun resetPassword(email: String) {
        firebaseAuth.sendPasswordResetEmail(email.trim()).await()
    }

    fun logout() {
        firebaseAuth.signOut()
    }
}
