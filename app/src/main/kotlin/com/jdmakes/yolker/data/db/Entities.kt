package com.jdmakes.yolker.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_stickers")
data class FavoriteStickerEntity(
    @PrimaryKey val uri: String,
    val favoritedAtMs: Long,
)

@Entity(tableName = "recent_stickers")
data class RecentStickerEntity(
    @PrimaryKey val uri: String,
    val lastUsedAtMs: Long,
)

@Entity(
    tableName = "packs",
    indices = [
        Index(value = ["name"], unique = true),
    ],
)
data class PackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val updatedAtMs: Long,
)

@Entity(
    tableName = "pack_media",
    primaryKeys = ["packId", "mediaUri"],
    foreignKeys = [
        ForeignKey(
            entity = PackEntity::class,
            parentColumns = ["id"],
            childColumns = ["packId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["packId"]),
        Index(value = ["mediaUri"]),
    ],
)
data class PackMediaEntity(
    val packId: Long,
    val mediaUri: String,
    val sortOrder: Int,
)

data class PackSummary(
    val id: Long,
    val name: String,
    val updatedAtMs: Long,
    val stickerCount: Int,
    val coverUri: String?,
)
