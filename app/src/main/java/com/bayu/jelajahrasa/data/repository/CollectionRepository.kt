package com.bayu.jelajahrasa.data.repository

import androidx.room.withTransaction
import com.bayu.jelajahrasa.data.local.AppDatabase
import com.bayu.jelajahrasa.data.local.entity.CollectionEntity
import com.bayu.jelajahrasa.data.local.entity.MovieEntity
import com.bayu.jelajahrasa.data.remote.FirestoreDataSource
import com.bayu.jelajahrasa.model.CollectionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CollectionRepository(
    private val database: AppDatabase,
    private val authRepository: AuthRepository,
    private val firestoreDataSource: FirestoreDataSource = FirestoreDataSource()
) {

    private val movieDao = database.movieDao()
    private val collectionDao = database.collectionDao()
    private val syncMutex = Mutex()

    val currentUserId: String?
        get() = authRepository.currentUser?.uid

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
                    for (remoteItem in remoteCollections) {
                        if (authRepository.currentUser?.uid != userId) {
                            return Result.failure(IllegalStateException("Sesi pengguna berubah saat proses sinkronisasi."))
                        }

                        val localRecord = collectionDao.getCollectionRecord(userId, remoteItem.movieId, remoteItem.collectionType)

                        if (localRecord == null || localRecord.syncStatus == "SYNCED") {
                            var movieEntity = movieDao.getMovieById(remoteItem.movieId)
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
