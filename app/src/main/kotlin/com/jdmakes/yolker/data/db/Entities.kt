package com.jdmakes.yolker.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "media_items")
data class MediaItemEntity(
    @PrimaryKey val uri: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val isFavorite: Boolean = false,
    val lastUsedAtMs: Long? = null,
    val indexedAtMs: Long,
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
    val createdAtMs: Long,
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
        ForeignKey(
            entity = MediaItemEntity::class,
            parentColumns = ["uri"],
            childColumns = ["mediaUri"],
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
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val stickerCount: Int,
    val coverUri: String?,
)
