package com.jdmakes.yolker.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.jdmakes.yolker.data.db.FavoriteStickerEntity
import com.jdmakes.yolker.data.db.PackEntity
import com.jdmakes.yolker.data.db.PackMediaEntity
import com.jdmakes.yolker.data.db.PackSummary
import com.jdmakes.yolker.data.db.RecentStickerEntity
import com.jdmakes.yolker.data.db.YolkerDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ScannedSticker(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
)

sealed interface PackWriteResult {
    data class Created(val packId: Long) : PackWriteResult
    data object Renamed : PackWriteResult
    data object BlankName : PackWriteResult
    data object DuplicateName : PackWriteResult
}

data class AddToPackResult(
    val addedCount: Int,
    val alreadyPresentCount: Int,
)

data class PruneResult(
    val favoritesRemoved: Int,
    val recentsRemoved: Int,
    val packItemsRemoved: Int,
)

class StickerRepository(
    private val database: YolkerDatabase,
) {
    private val favoriteDao = database.favoriteDao()
    private val recentDao = database.recentDao()
    private val packDao = database.packDao()

    fun observeFavoriteStickers(): Flow<List<FavoriteStickerEntity>> = favoriteDao.observeAll()

    fun observeFavoriteUris(): Flow<Set<String>> =
        favoriteDao.observeAll().map { items -> items.mapTo(HashSet(items.size)) { it.uri } }

    fun observeRecentUris(limit: Int = 60): Flow<List<String>> = recentDao.observeRecentUris(limit)

    fun observePackSummaries(): Flow<List<PackSummary>> = packDao.observePackSummaries()

    fun observePack(packId: Long): Flow<PackEntity?> = packDao.observePack(packId)

    fun observePackMediaUris(packId: Long): Flow<List<String>> = packDao.observePackMediaUris(packId)

    suspend fun setFavorite(
        uri: String,
        isFavorite: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        if (isFavorite) {
            favoriteDao.upsert(FavoriteStickerEntity(uri = uri, favoritedAtMs = nowMs))
        } else {
            favoriteDao.delete(uri)
        }
    }

    suspend fun markStickerUsed(
        uri: String,
        usedAtMs: Long = System.currentTimeMillis(),
    ) {
        recentDao.upsert(RecentStickerEntity(uri = uri, lastUsedAtMs = usedAtMs))
    }

    suspend fun removeStickerReferences(uri: String) {
        database.withTransaction {
            favoriteDao.delete(uri)
            recentDao.deleteByUris(listOf(uri))
            packDao.deleteByMediaUris(listOf(uri))
        }
    }

    suspend fun pruneMissingUris(validUris: Set<String>): PruneResult = database.withTransaction {
        val missingFavorites = favoriteDao.getAllUris().filter { it !in validUris }
        val missingRecents = recentDao.getAllUris().filter { it !in validUris }
        val missingPackUris = packDao.getAllReferencedUris().filter { it !in validUris }

        var favDeleted = 0
        for (batch in missingFavorites.chunked(SQLITE_IN_BATCH_SIZE)) {
            favDeleted += favoriteDao.deleteByUris(batch)
        }

        var recentDeleted = 0
        for (batch in missingRecents.chunked(SQLITE_IN_BATCH_SIZE)) {
            recentDeleted += recentDao.deleteByUris(batch)
        }

        var packItemsDeleted = 0
        for (batch in missingPackUris.chunked(SQLITE_IN_BATCH_SIZE)) {
            packItemsDeleted += packDao.deleteByMediaUris(batch)
        }

        PruneResult(
            favoritesRemoved = favDeleted,
            recentsRemoved = recentDeleted,
            packItemsRemoved = packItemsDeleted,
        )
    }

    suspend fun createPack(
        rawName: String,
        initialUris: List<String> = emptyList(),
        nowMs: Long = System.currentTimeMillis(),
    ): PackWriteResult {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return PackWriteResult.BlankName

        return try {
            val packId = database.withTransaction {
                val id = packDao.insertPack(
                    PackEntity(
                        name = trimmed,
                        updatedAtMs = nowMs,
                    ),
                )
                val distinctUris = initialUris.distinct()
                if (distinctUris.isNotEmpty()) {
                    val entries = distinctUris.mapIndexed { index, uri ->
                        PackMediaEntity(
                            packId = id,
                            mediaUri = uri,
                            sortOrder = index,
                        )
                    }
                    packDao.insertPackMediaIgnore(entries)
                }
                id
            }
            PackWriteResult.Created(packId)
        } catch (_: SQLiteConstraintException) {
            PackWriteResult.DuplicateName
        }
    }

    suspend fun renamePack(
        packId: Long,
        rawName: String,
        nowMs: Long = System.currentTimeMillis(),
    ): PackWriteResult {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return PackWriteResult.BlankName

        return try {
            packDao.renamePack(packId, trimmed, nowMs)
            PackWriteResult.Renamed
        } catch (_: SQLiteConstraintException) {
            PackWriteResult.DuplicateName
        }
    }

    suspend fun deletePack(packId: Long) {
        packDao.deletePack(packId)
    }

    suspend fun addStickersToPack(
        packId: Long,
        uris: List<String>,
        nowMs: Long = System.currentTimeMillis(),
    ): AddToPackResult {
        val distinctUris = uris.distinct()
        if (distinctUris.isEmpty()) return AddToPackResult(addedCount = 0, alreadyPresentCount = 0)

        return database.withTransaction {
            val startOrder = (packDao.getMaxSortOrder(packId) ?: -1) + 1
            val entries = distinctUris.mapIndexed { index, uri ->
                PackMediaEntity(
                    packId = packId,
                    mediaUri = uri,
                    sortOrder = startOrder + index,
                )
            }
            val rowIds = packDao.insertPackMediaIgnore(entries)
            val addedCount = rowIds.count { it != -1L }
            if (addedCount > 0) {
                packDao.touchPack(packId, nowMs)
            }
            AddToPackResult(
                addedCount = addedCount,
                alreadyPresentCount = distinctUris.size - addedCount,
            )
        }
    }

    suspend fun removeStickerFromPack(
        packId: Long,
        uri: String,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        database.withTransaction {
            val deleted = packDao.deletePackMedia(packId, uri)
            if (deleted > 0) {
                val remaining = packDao.getPackMediaUrisOrdered(packId)
                remaining.forEachIndexed { index, mediaUri ->
                    packDao.updateSortOrder(packId, mediaUri, index)
                }
                packDao.touchPack(packId, nowMs)
            }
        }
    }

    suspend fun reorderPackStickers(
        packId: Long,
        orderedUris: List<String>,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val distinctOrder = orderedUris.distinct()
        database.withTransaction {
            distinctOrder.forEachIndexed { index, uri ->
                packDao.updateSortOrder(packId, uri, index)
            }
            packDao.touchPack(packId, nowMs)
        }
    }

    private companion object {
        const val SQLITE_IN_BATCH_SIZE = 500
    }
}
