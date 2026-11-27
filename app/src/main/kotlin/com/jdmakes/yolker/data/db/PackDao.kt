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
        SELECT p.id, p.name, p.createdAtMs, p.updatedAtMs,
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

    @Query("SELECT COUNT(*) FROM packs")
    fun observePackCount(): Flow<Int>

    @Query("SELECT * FROM packs WHERE id = :packId")
    fun observePack(packId: Long): Flow<PackEntity?>

    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN pack_media pm ON m.uri = pm.mediaUri
        WHERE pm.packId = :packId
        ORDER BY pm.sortOrder ASC
        """,
    )
    fun observePackMedia(packId: Long): Flow<List<MediaItemEntity>>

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
