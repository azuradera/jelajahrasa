package com.bayu.jelajahrasa.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

data class FirestoreCollectionDto(
    val movieId: Int = 0,
    val collectionType: String = "",
    val addedAt: Long = 0L
)

data class UserProfileDto(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

class FirestoreDataSource(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private fun getCollectionRef(userId: String) =
        firestore.collection("users").document(userId).collection("collections")

    private fun getDocRef(userId: String, movieId: Int, collectionType: String) =
        getCollectionRef(userId).document("${movieId}_${collectionType}")

    suspend fun saveUserProfile(uid: String, displayName: String, email: String): Result<Unit> {
        return try {
            val userDocRef = firestore.collection("users").document(uid)
            val snapshot = userDocRef.get().await()
            val createdAt = snapshot.getLong("createdAt") ?: System.currentTimeMillis()

            val data = mapOf(
                "uid" to uid,
                "displayName" to displayName,
                "email" to email,
                "createdAt" to createdAt,
                "updatedAt" to System.currentTimeMillis()
            )
            userDocRef.set(data, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    suspend fun getUserProfile(uid: String): Result<UserProfileDto> {
        return try {
            val snapshot = firestore.collection("users").document(uid).get().await()
            val displayName = snapshot.getString("displayName") ?: ""
            val email = snapshot.getString("email") ?: ""
            val createdAt = snapshot.getLong("createdAt") ?: System.currentTimeMillis()
            val updatedAt = snapshot.getLong("updatedAt") ?: System.currentTimeMillis()

            Result.success(
                UserProfileDto(
                    uid = uid,
                    displayName = displayName,
                    email = email,
                    createdAt = createdAt,
                    updatedAt = updatedAt
                )
            )
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    suspend fun setCollection(
        userId: String,
        movieId: Int,
        collectionType: String,
        addedAt: Long
    ): Result<Unit> {
        return try {
            val data = mapOf(
                "movieId" to movieId,
                "collectionType" to collectionType,
                "addedAt" to addedAt
            )
            getDocRef(userId, movieId, collectionType).set(data).await()
            Result.success(Unit)
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    suspend fun deleteCollection(
        userId: String,
        movieId: Int,
        collectionType: String
    ): Result<Unit> {
        return try {
            getDocRef(userId, movieId, collectionType).delete().await()
            Result.success(Unit)
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    suspend fun getCollections(
        userId: String
    ): Result<List<FirestoreCollectionDto>> {
        return try {
            val snapshot = getCollectionRef(userId).get().await()
            val collections = snapshot.documents.mapNotNull { doc ->
                val movieId = doc.getLong("movieId")?.toInt() ?: return@mapNotNull null
                val collectionType = doc.getString("collectionType") ?: return@mapNotNull null
                val addedAt = doc.getLong("addedAt") ?: 0L
                FirestoreCollectionDto(
                    movieId = movieId,
                    collectionType = collectionType,
                    addedAt = addedAt
                )
            }
            Result.success(collections)
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    fun listenToUserCollections(
        userId: String,
        onUpdate: (Result<List<FirestoreCollectionDto>>) -> Unit
    ): ListenerRegistration {
        return getCollectionRef(userId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                onUpdate(Result.failure(error))
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val collections = snapshot.documents.mapNotNull { doc ->
                    val movieId = doc.getLong("movieId")?.toInt() ?: return@mapNotNull null
                    val collectionType = doc.getString("collectionType") ?: return@mapNotNull null
                    val addedAt = doc.getLong("addedAt") ?: 0L
                    FirestoreCollectionDto(
                        movieId = movieId,
                        collectionType = collectionType,
                        addedAt = addedAt
                    )
                }
                onUpdate(Result.success(collections))
            }
        }
    }
}
