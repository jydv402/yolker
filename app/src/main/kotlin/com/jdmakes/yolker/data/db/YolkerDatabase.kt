package com.jdmakes.yolker.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteStickerEntity::class,
        RecentStickerEntity::class,
        PackEntity::class,
        PackMediaEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class YolkerDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun recentDao(): RecentDao
    abstract fun packDao(): PackDao
}
