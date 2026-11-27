package com.jdmakes.yolker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class MediaSyncSnapshot(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
)

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items ORDER BY lastModifiedMs DESC, displayName ASC")
    fun observeAll(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isFavorite = 1 ORDER BY lastModifiedMs DESC, displayName ASC")
    fun observeFavorites(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE lastUsedAtMs IS NOT NULL ORDER BY lastUsedAtMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 60): Flow<List<MediaItemEntity>>

    @Query("SELECT COUNT(*) FROM media_items")
    fun observeCount(): Flow<Int>

    @Query("SELECT uri, displayName, sizeBytes, lastModifiedMs FROM media_items")
    suspend fun getSyncSnapshots(): List<MediaSyncSnapshot>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(items: List<MediaItemEntity>)

    @Query(
        """
        UPDATE media_items
        SET displayName = :displayName,
            sizeBytes = :sizeBytes,
            lastModifiedMs = :lastModifiedMs,
            indexedAtMs = :indexedAtMs
        WHERE uri = :uri
        """,
    )
    suspend fun updateMetadata(
        uri: String,
        displayName: String,
        sizeBytes: Long,
        lastModifiedMs: Long,
        indexedAtMs: Long,
    )

    @Query("DELETE FROM media_items WHERE uri IN (:uris)")
    suspend fun deleteByUris(uris: List<String>)

    @Query("UPDATE media_items SET isFavorite = :isFavorite WHERE uri = :uri")
    suspend fun setFavorite(uri: String, isFavorite: Boolean)

    @Query("UPDATE media_items SET lastUsedAtMs = :usedAtMs WHERE uri = :uri")
    suspend fun markUsed(uri: String, usedAtMs: Long)
}
