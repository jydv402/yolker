package com.jdmakes.yolker.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        MediaItemEntity::class,
        PackEntity::class,
        PackMediaEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class YolkerDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun packDao(): PackDao
}
