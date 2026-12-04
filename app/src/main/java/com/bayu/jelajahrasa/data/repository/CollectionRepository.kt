package com.bayu.jelajahrasa.data.repository

import androidx.room.withTransaction
import com.bayu.jelajahrasa.data.local.AppDatabase
import com.bayu.jelajahrasa.data.local.entity.CollectionEntity
import com.bayu.jelajahrasa.data.local.entity.MovieEntity
import com.bayu.jelajahrasa.data.remote.FirestoreCollectionDto
import com.bayu.jelajahrasa.data.remote.FirestoreDataSource
import com.bayu.jelajahrasa.data.remote.MovieRemoteDataSource
import com.bayu.jelajahrasa.model.CollectionType
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CollectionRepository(
    private val database: AppDatabase,
    private val authRepository: AuthRepository,
    private val firestoreDataSource: FirestoreDataSource = FirestoreDataSource(),
    private val remoteDataSource: MovieRemoteDataSource = MovieRemoteDataSource()
) {

    private val movieDao = database.movieDao()
    private val collectionDao = database.collectionDao()
    private val syncMutex = Mutex()

    private var realtimeListenerRegistration: ListenerRegistration? = null
    private var activeListenerUserId: String? = null

    val currentUserId: String?
        get() = authRepository.currentUser?.uid

    fun startRealtimeSync(userId: String, scope: CoroutineScope) {
        if (userId.isBlank()) return
        if (activeListenerUserId == userId && realtimeListenerRegistration != null) return

        stopRealtimeSync()
        activeListenerUserId = userId

        realtimeListenerRegistration = firestoreDataSource.listenToUserCollections(userId) { result ->
            if (result.isSuccess) {
                val remoteCollections = result.getOrNull() ?: emptyList()
                scope.launch {
                    processRealtimeSnapshot(userId, remoteCollections)
                }
            }
        }
    }

    fun stopRealtimeSync() {
        realtimeListenerRegistration?.remove()
        realtimeListenerRegistration = null
        activeListenerUserId = null
    }

    private suspend fun processRealtimeSnapshot(userId: String, remoteCollections: List<FirestoreCollectionDto>) {
        if (authRepository.currentUser?.uid != userId) {
            stopRealtimeSync()
            return
        }

        try {
            database.withTransaction {
                val remoteMap = remoteCollections.associateBy { "${it.movieId}_${it.collectionType}" }

                for (remoteItem in remoteCollections) {
                    val localRecord = collectionDao.getCollectionRecord(userId, remoteItem.movieId, remoteItem.collectionType)

                    if (localRecord == null || localRecord.syncStatus == "SYNCED") {
                        var movieEntity = movieDao.getMovieById(remoteItem.movieId)
                        if (movieEntity == null || movieEntity.posterPath.isNullOrBlank()) {
                            try {
                                val detail = remoteDataSource.getMovieDetails(remoteItem.movieId, "id-ID")
                                movieEntity = MovieEntity(
                                    movieId = remoteItem.movieId,
                                    title = detail.title.ifBlank { "Film #${remoteItem.movieId}" },
                                    overview = detail.overview,
                                    posterPath = detail.posterPath,
                                    backdropPath = detail.backdropPath,
                                    releaseDate = detail.releaseDate.orEmpty(),
                                    voteAverage = detail.voteAverage,
                                    genreIds = detail.genres.joinToString(",") { it.id.toString() },
                                    keywords = ""
                                )
                                movieDao.insertMovie(movieEntity)
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                if (movieEntity == null) {
                                    movieEntity = MovieEntity(
                                        movieId = remoteItem.movieId,
                                        title = "Film #${remoteItem.movieId}",
                                        overview = "",
                                        posterPath = null,
                                        backdropPath = null,
                                        releaseDate = "",
                                        voteAverage = 0.0,
                                        genreIds = "",
                                        keywords = ""
                                    )
                                    movieDao.insertMovie(movieEntity)
                                }
                            }
                        }

                        val newCollection = CollectionEntity(
                            id = localRecord?.id ?: 0,
                            userId = userId,
                            movieId = remoteItem.movieId,
                            collectionType = remoteItem.collectionType,
                            addedAt = remoteItem.addedAt,
                            syncStatus = "SYNCED"
                        )

                        val insertResult = collectionDao.insertCollection(newCollection)
                        if (insertResult == -1L) {
                            collectionDao.updateSyncStatus(userId, remoteItem.movieId, remoteItem.collectionType, "SYNCED")
                        }
                    }
                }

                val syncedLocalCollections = collectionDao.getSyncedCollections(userId)
                for (localItem in syncedLocalCollections) {
                    val key = "${localItem.movieId}_${localItem.collectionType}"
                    if (!remoteMap.containsKey(key)) {
                        collectionDao.hardDeleteCollection(userId, localItem.movieId, localItem.collectionType)
                    }
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
    }

    suspend fun getWatchedMovieIds(userId: String): List<Int> {
        return collectionDao.getCollectionMovieIds(userId, "WATCHED")
    }

    suspend fun addToCollection(
        userId: String,
        movie: MovieEntity,
        collectionType: String
    ) {
        database.withTransaction {
            movieDao.insertMovie(movie)

            when (collectionType) {
                CollectionType.WATCHLIST.value -> {
                    val result = collectionDao.insertCollection(
                        CollectionEntity(
                            userId = userId,
                            movieId = movie.movieId,
                            collectionType = CollectionType.WATCHLIST.value,
                            syncStatus = "PENDING"
                        )
                    )
                    if (result == -1L) {
                        collectionDao.updateSyncStatus(
                            userId = userId,
                            movieId = movie.movieId,
                            collectionType = CollectionType.WATCHLIST.value,
                            syncStatus = "PENDING"
                        )
                    }
                    collectionDao.markAsDeleted(
                        userId = userId,
                        movieId = movie.movieId,
                        collectionType = CollectionType.WATCHED.value
                    )
                }
                CollectionType.WATCHED.value -> {
                    val result = collectionDao.insertCollection(
                        CollectionEntity(
                            userId = userId,
                            movieId = movie.movieId,
                            collectionType = CollectionType.WATCHED.value,
                            syncStatus = "PENDING"
                        )
                    )
                    if (result == -1L) {
                        collectionDao.updateSyncStatus(
                            userId = userId,
                            movieId = movie.movieId,
                            collectionType = CollectionType.WATCHED.value,
                            syncStatus = "PENDING"
                        )
                    }
                    collectionDao.markAsDeleted(
                        userId = userId,
                        movieId = movie.movieId,
                        collectionType = CollectionType.WATCHLIST.value
                    )
                }
                CollectionType.FAVORITE.value -> {
                    val result = collectionDao.insertCollection(
                        CollectionEntity(
                            userId = userId,
                            movieId = movie.movieId,
                            collectionType = CollectionType.FAVORITE.value,
                            syncStatus = "PENDING"
                        )
                    )
                    if (result == -1L) {
                        collectionDao.updateSyncStatus(
                            userId = userId,
                            movieId = movie.movieId,
                            collectionType = CollectionType.FAVORITE.value,
                            syncStatus = "PENDING"
                        )
                    }
                }
            }
        }
    }

    suspend fun batchAddToCollection(
        userId: String,
        movies: List<MovieEntity>,
        collectionType: String
    ) {
        database.withTransaction {
            for (movie in movies) {
                movieDao.insertMovie(movie)
                when (collectionType) {
                    CollectionType.WATCHLIST.value -> {
                        val result = collectionDao.insertCollection(
                            CollectionEntity(
                                userId = userId,
                                movieId = movie.movieId,
                                collectionType = CollectionType.WATCHLIST.value,
                                syncStatus = "PENDING"
                            )
                        )
                        if (result == -1L) {
                            collectionDao.updateSyncStatus(
                                userId = userId,
                                movieId = movie.movieId,
                                collectionType = CollectionType.WATCHLIST.value,
                                syncStatus = "PENDING"
                            )
                        }
                        collectionDao.markAsDeleted(
                            userId = userId,
                            movieId = movie.movieId,
                            collectionType = CollectionType.WATCHED.value
                        )
                    }
                    CollectionType.WATCHED.value -> {
                        val result = collectionDao.insertCollection(
                            CollectionEntity(
                                userId = userId,
                                movieId = movie.movieId,
                                collectionType = CollectionType.WATCHED.value,
                                syncStatus = "PENDING"
                            )
                        )
                        if (result == -1L) {
                            collectionDao.updateSyncStatus(
                                userId = userId,
                                movieId = movie.movieId,
                                collectionType = CollectionType.WATCHED.value,
                                syncStatus = "PENDING"
                            )
                        }
                        collectionDao.markAsDeleted(
                            userId = userId,
                            movieId = movie.movieId,
                            collectionType = CollectionType.WATCHLIST.value
                        )
                    }
                    CollectionType.FAVORITE.value -> {
                        val result = collectionDao.insertCollection(
                            CollectionEntity(
                                userId = userId,
                                movieId = movie.movieId,
                                collectionType = CollectionType.FAVORITE.value,
                                syncStatus = "PENDING"
                            )
                        )
                        if (result == -1L) {
                            collectionDao.updateSyncStatus(
                                userId = userId,
                                movieId = movie.movieId,
                                collectionType = CollectionType.FAVORITE.value,
                                syncStatus = "PENDING"
                            )
                        }
                    }
                }
            }
        }
    }

    fun getCollections(
        userId: String,
        collectionType: String,
        sortOrder: String = "DESC"
    ): Flow<List<MovieEntity>> {
        return collectionDao.getCollections(userId, collectionType, sortOrder)
    }

    fun getCollectionCount(
        userId: String,
        collectionType: String
    ): Flow<Int> {
        return collectionDao.getCollectionCount(userId, collectionType)
    }

    suspend fun removeFromCollection(
        userId: String,
        movieId: Int,
        collectionType: String
    ) {
        collectionDao.markAsDeleted(userId, movieId, collectionType)
    }

    suspend fun isInCollection(
        userId: String,
        movieId: Int,
        collectionType: String
    ): Boolean {
        return collectionDao.isInCollection(
            userId,
            movieId,
            collectionType
        )
    }

    suspend fun syncWithCloud(userId: String): Result<Unit> {
        if (userId.isBlank()) {
            return Result.failure(IllegalArgumentException("User ID tidak boleh kosong."))
        }

        if (syncMutex.isLocked) {
            return Result.success(Unit)
        }

        return try {
            syncMutex.withLock {
                if (authRepository.currentUser?.uid != userId) {
                    return Result.failure(IllegalStateException("User ID tidak cocok atau pengguna telah keluar."))
                }

                var hasFailures = false

                val deletedCollections = collectionDao.getDeletedCollections(userId)
                for (item in deletedCollections) {
                    if (authRepository.currentUser?.uid != userId) {
                        return Result.failure(IllegalStateException("Sesi pengguna berubah saat proses sinkronisasi."))
                    }

                    val result = firestoreDataSource.deleteCollection(userId, item.movieId, item.collectionType)
                    if (result.isSuccess) {
                        collectionDao.hardDeleteCollection(userId, item.movieId, item.collectionType)
                    } else {
                        hasFailures = true
                    }
                }

                val pendingCollections = collectionDao.getPendingCollections(userId)
                for (item in pendingCollections) {
                    if (authRepository.currentUser?.uid != userId) {
                        return Result.failure(IllegalStateException("Sesi pengguna berubah saat proses sinkronisasi."))
                    }

                    val result = firestoreDataSource.setCollection(userId, item.movieId, item.collectionType, item.addedAt)
                    if (result.isSuccess) {
                        val currentRecord = collectionDao.getCollectionRecord(userId, item.movieId, item.collectionType)
                        if (currentRecord != null && currentRecord.syncStatus == "PENDING") {
                            collectionDao.updateSyncStatus(userId, item.movieId, item.collectionType, "SYNCED")
                        }
                    } else {
                        hasFailures = true
                    }
                }

                val pullResult = firestoreDataSource.getCollections(userId)
                if (pullResult.isSuccess) {
                    val remoteCollections = pullResult.getOrNull() ?: emptyList()
                    processRealtimeSnapshot(userId, remoteCollections)
                } else {
                    hasFailures = true
                }

                if (hasFailures) {
                    Result.failure(Exception("Beberapa operasi sinkronisasi Cloud gagal."))
                } else {
                    Result.success(Unit)
                }
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }
}
