package com.jdmakes.yolker.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.jdmakes.yolker.data.db.MediaItemEntity
import com.jdmakes.yolker.data.db.PackEntity
import com.jdmakes.yolker.data.db.PackMediaEntity
import com.jdmakes.yolker.data.db.PackSummary
import com.jdmakes.yolker.data.db.YolkerDatabase
import kotlinx.coroutines.flow.Flow

data class ScannedSticker(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
)

data class SyncResult(
    val insertedCount: Int,
    val updatedCount: Int,
    val deletedCount: Int,
    val totalCount: Int,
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

class StickerRepository(
    private val database: YolkerDatabase,
) {
    private val mediaDao = database.mediaDao()
    private val packDao = database.packDao()

    fun observeAllStickers(): Flow<List<MediaItemEntity>> = mediaDao.observeAll()
    fun observeFavoriteStickers(): Flow<List<MediaItemEntity>> = mediaDao.observeFavorites()
    fun observeRecentStickers(limit: Int = 60): Flow<List<MediaItemEntity>> = mediaDao.observeRecent(limit)
    fun observeStickerCount(): Flow<Int> = mediaDao.observeCount()

    fun observePackSummaries(): Flow<List<PackSummary>> = packDao.observePackSummaries()
    fun observePackCount(): Flow<Int> = packDao.observePackCount()
    fun observePack(packId: Long): Flow<PackEntity?> = packDao.observePack(packId)
    fun observePackStickers(packId: Long): Flow<List<MediaItemEntity>> = packDao.observePackMedia(packId)

    suspend fun setFavorite(uri: String, isFavorite: Boolean) {
        mediaDao.setFavorite(uri, isFavorite)
    }

    suspend fun markStickerUsed(uri: String, usedAtMs: Long = System.currentTimeMillis()) {
        mediaDao.markUsed(uri, usedAtMs)
    }

    suspend fun syncScannedStickers(
        scanned: List<ScannedSticker>,
        nowMs: Long = System.currentTimeMillis(),
    ): SyncResult {
        val uniqueScanned = scanned.distinctBy { it.uri }
        return database.withTransaction {
            val existingByUri = mediaDao.getSyncSnapshots().associateBy { it.uri }
            val scannedUris = HashSet<String>(uniqueScanned.size)
            val toInsert = ArrayList<MediaItemEntity>()
            var updatedCount = 0

            for (item in uniqueScanned) {
                scannedUris.add(item.uri)
                val existing = existingByUri[item.uri]
                if (existing == null) {
                    toInsert.add(
                        MediaItemEntity(
                            uri = item.uri,
                            displayName = item.displayName,
                            sizeBytes = item.sizeBytes,
                            lastModifiedMs = item.lastModifiedMs,
                            isFavorite = false,
                            lastUsedAtMs = null,
                            indexedAtMs = nowMs,
                        ),
                    )
                } else if (
                    existing.displayName != item.displayName ||
                    existing.sizeBytes != item.sizeBytes ||
                    existing.lastModifiedMs != item.lastModifiedMs
                ) {
                    mediaDao.updateMetadata(
                        uri = item.uri,
                        displayName = item.displayName,
                        sizeBytes = item.sizeBytes,
                        lastModifiedMs = item.lastModifiedMs,
                        indexedAtMs = nowMs,
                    )
                    updatedCount++
                }
            }

            if (toInsert.isNotEmpty()) {
                mediaDao.insertIgnore(toInsert)
            }

            val missingUris = existingByUri.keys.filter { it !in scannedUris }
            for (batch in missingUris.chunked(SQLITE_IN_BATCH_SIZE)) {
                mediaDao.deleteByUris(batch)
            }

            SyncResult(
                insertedCount = toInsert.size,
                updatedCount = updatedCount,
                deletedCount = missingUris.size,
                totalCount = uniqueScanned.size,
            )
        }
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
                        createdAtMs = nowMs,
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
