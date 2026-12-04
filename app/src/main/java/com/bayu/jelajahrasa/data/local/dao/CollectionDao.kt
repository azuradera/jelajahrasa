package com.bayu.jelajahrasa.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bayu.jelajahrasa.data.local.entity.CollectionEntity
import com.bayu.jelajahrasa.data.local.entity.MovieEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollection(collection: CollectionEntity): Long

    @Query("""
        SELECT movies.* FROM movies
        INNER JOIN collections ON movies.movieId = collections.movieId
        WHERE collections.userId = :userId
        AND collections.collectionType = :collectionType
        AND collections.syncStatus != 'DELETED'
        ORDER BY 
            CASE WHEN :sortOrder = 'ASC' THEN collections.addedAt END ASC,
            CASE WHEN :sortOrder = 'DESC' THEN collections.addedAt END DESC
    """)
    fun getCollections(
        userId: String,
        collectionType: String,
        sortOrder: String = "DESC"
    ): Flow<List<MovieEntity>>

    @Query("""
        DELETE FROM collections
        WHERE userId = :userId
        AND movieId = :movieId
        AND collectionType = :collectionType
    """)
    suspend fun removeCollection(
        userId: String,
        movieId: Int,
        collectionType: String
    )

    @Query("""
        UPDATE collections
        SET syncStatus = 'DELETED'
        WHERE userId = :userId
        AND movieId = :movieId
        AND collectionType = :collectionType
    """)
    suspend fun markAsDeleted(
        userId: String,
        movieId: Int,
        collectionType: String
    )

    @Query("""
        DELETE FROM collections
        WHERE userId = :userId
        AND movieId = :movieId
        AND collectionType = :collectionType
    """)
    suspend fun hardDeleteCollection(
        userId: String,
        movieId: Int,
        collectionType: String
    )

    @Query("""
        SELECT EXISTS(
            SELECT 1 FROM collections
            WHERE userId = :userId
            AND movieId = :movieId
            AND collectionType = :collectionType
            AND syncStatus != 'DELETED'
        )
    """)
    suspend fun isInCollection(
        userId: String,
        movieId: Int,
        collectionType: String
    ): Boolean

    @Query("""
        SELECT movieId FROM collections
        WHERE userId = :userId
        AND collectionType = :collectionType
        AND syncStatus != 'DELETED'
    """)
    suspend fun getCollectionMovieIds(
        userId: String,
        collectionType: String
    ): List<Int>

    @Query("""
        SELECT COUNT(*) FROM collections
        WHERE userId = :userId
        AND collectionType = :collectionType
        AND syncStatus != 'DELETED'
    """)
    fun getCollectionCount(
        userId: String,
        collectionType: String
    ): Flow<Int>

    @Query("""
        SELECT * FROM collections
        WHERE userId = :userId
        AND syncStatus = 'PENDING'
    """)
    suspend fun getPendingCollections(userId: String): List<CollectionEntity>

    @Query("""
        SELECT * FROM collections
        WHERE userId = :userId
        AND syncStatus = 'DELETED'
    """)
    suspend fun getDeletedCollections(userId: String): List<CollectionEntity>

    @Query("""
        SELECT * FROM collections
        WHERE userId = :userId
        AND syncStatus = 'SYNCED'
    """)
    suspend fun getSyncedCollections(userId: String): List<CollectionEntity>

    @Query("""
        UPDATE collections
        SET syncStatus = :syncStatus
        WHERE userId = :userId
        AND movieId = :movieId
        AND collectionType = :collectionType
    """)
    suspend fun updateSyncStatus(
        userId: String,
        movieId: Int,
        collectionType: String,
        syncStatus: String
    )

    @Query("""
        SELECT * FROM collections
        WHERE userId = :userId
        AND movieId = :movieId
        AND collectionType = :collectionType
        LIMIT 1
    """)
    suspend fun getCollectionRecord(
        userId: String,
        movieId: Int,
        collectionType: String
    ): CollectionEntity?

    @Query("DELETE FROM collections WHERE userId = :userId")
    suspend fun clearUserCollections(userId: String)
}
