package com.jdmakes.yolker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PackDao {
    @Query(
        """
        SELECT p.id, p.name, p.updatedAtMs,
               COUNT(pm.mediaUri) AS stickerCount,
               (SELECT pm2.mediaUri FROM pack_media pm2
                WHERE pm2.packId = p.id
                ORDER BY pm2.sortOrder ASC
                LIMIT 1) AS coverUri
        FROM packs p
        LEFT JOIN pack_media pm ON p.id = pm.packId
        GROUP BY p.id
        ORDER BY p.updatedAtMs DESC, p.id DESC
        """,
    )
    fun observePackSummaries(): Flow<List<PackSummary>>

    @Query("SELECT * FROM packs WHERE id = :packId")
    fun observePack(packId: Long): Flow<PackEntity?>

    @Query("SELECT mediaUri FROM pack_media WHERE packId = :packId ORDER BY sortOrder ASC")
    fun observePackMediaUris(packId: Long): Flow<List<String>>

    @Query("SELECT DISTINCT mediaUri FROM pack_media")
    suspend fun getAllReferencedUris(): List<String>

    @Query("DELETE FROM pack_media WHERE mediaUri IN (:uris)")
    suspend fun deleteByMediaUris(uris: List<String>): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPack(pack: PackEntity): Long

    @Query("UPDATE packs SET name = :newName, updatedAtMs = :updatedAtMs WHERE id = :packId")
    suspend fun renamePack(packId: Long, newName: String, updatedAtMs: Long): Int

    @Query("DELETE FROM packs WHERE id = :packId")
    suspend fun deletePack(packId: Long): Int

    @Query("SELECT MAX(sortOrder) FROM pack_media WHERE packId = :packId")
    suspend fun getMaxSortOrder(packId: Long): Int?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPackMediaIgnore(entries: List<PackMediaEntity>): List<Long>

    @Query("DELETE FROM pack_media WHERE packId = :packId AND mediaUri = :mediaUri")
    suspend fun deletePackMedia(packId: Long, mediaUri: String): Int

    @Query("SELECT mediaUri FROM pack_media WHERE packId = :packId ORDER BY sortOrder ASC")
    suspend fun getPackMediaUrisOrdered(packId: Long): List<String>

    @Query("UPDATE pack_media SET sortOrder = :sortOrder WHERE packId = :packId AND mediaUri = :mediaUri")
    suspend fun updateSortOrder(packId: Long, mediaUri: String, sortOrder: Int)

    @Query("UPDATE packs SET updatedAtMs = :updatedAtMs WHERE id = :packId")
    suspend fun touchPack(packId: Long, updatedAtMs: Long)
}
