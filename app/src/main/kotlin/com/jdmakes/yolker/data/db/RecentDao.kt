package com.jdmakes.yolker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentDao {
    @Query("SELECT uri FROM recent_stickers ORDER BY lastUsedAtMs DESC, uri ASC LIMIT :limit")
    fun observeRecentUris(limit: Int = 60): Flow<List<String>>

    @Query("SELECT uri FROM recent_stickers")
    suspend fun getAllUris(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: RecentStickerEntity)

    @Query("DELETE FROM recent_stickers WHERE uri IN (:uris)")
    suspend fun deleteByUris(uris: List<String>): Int
}
