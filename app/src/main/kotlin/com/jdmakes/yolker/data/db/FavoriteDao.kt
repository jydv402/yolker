package com.jdmakes.yolker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorite_stickers ORDER BY favoritedAtMs DESC, uri ASC")
    fun observeAll(): Flow<List<FavoriteStickerEntity>>

    @Query("SELECT uri FROM favorite_stickers")
    suspend fun getAllUris(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: FavoriteStickerEntity)

    @Query("DELETE FROM favorite_stickers WHERE uri = :uri")
    suspend fun delete(uri: String)

    @Query("DELETE FROM favorite_stickers WHERE uri IN (:uris)")
    suspend fun deleteByUris(uris: List<String>): Int
}
