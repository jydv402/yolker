package com.jdmakes.yolker.data

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdmakes.yolker.data.db.YolkerDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StickerRepositoryTest {
    private lateinit var database: YolkerDatabase
    private lateinit var repository: StickerRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, YolkerDatabase::class.java)
            .addCallback(
                object : RoomDatabase.Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("PRAGMA foreign_keys=ON;")
                    }
                },
            )
            .allowMainThreadQueries()
            .build()
        repository = StickerRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun favoritesAndRecents_storeMinimalistUrisInOrder() = runTest {
        repository.setFavorite("uri://a", true, nowMs = 100L)
        repository.setFavorite("uri://b", true, nowMs = 200L)
        repository.setFavorite("uri://a", false, nowMs = 300L)

        assertEquals(listOf("uri://b"), repository.observeFavoriteStickers().first().map { it.uri })

        repository.markStickerUsed("uri://x", usedAtMs = 100L)
        repository.markStickerUsed("uri://y", usedAtMs = 200L)
        repository.markStickerUsed("uri://x", usedAtMs = 500L)

        assertEquals(listOf("uri://x", "uri://y"), repository.observeRecentUris().first())
    }

    @Test
    fun pruneMissingUris_deletesLargeMissingBatchesAcrossAllTables() = runTest {
        for (i in 1..1150) {
            repository.setFavorite("uri://$i", true, nowMs = i.toLong())
            repository.markStickerUsed("uri://$i", usedAtMs = i.toLong())
        }
        val packId = (
            repository.createPack(
                "Large",
                listOf("uri://1", "uri://500", "uri://1150"),
                nowMs = 20L,
            ) as PackWriteResult.Created
        ).packId

        val prune = repository.pruneMissingUris(validUris = setOf("uri://1", "uri://2"))
        assertEquals(1148, prune.favoritesRemoved)
        assertEquals(1148, prune.recentsRemoved)
        assertEquals(2, prune.packItemsRemoved)

        assertEquals(setOf("uri://1", "uri://2"), repository.observeFavoriteUris().first())
        assertEquals(listOf("uri://1"), repository.observePackMediaUris(packId).first())
    }

    @Test
    fun packCrud_validatesNamesSkipsDuplicatesAndReordersWithoutMediaCache() = runTest {
        assertEquals(PackWriteResult.BlankName, repository.createPack("   "))
        val first = repository.createPack("  Cats ", listOf("uri://1", "uri://1"))
        assertTrue(first is PackWriteResult.Created)
        val packId = (first as PackWriteResult.Created).packId

        assertEquals(PackWriteResult.DuplicateName, repository.createPack("cats"))

        val addResult = repository.addStickersToPack(packId, listOf("uri://1", "uri://2", "uri://3"))
        assertEquals(2, addResult.addedCount)
        assertEquals(1, addResult.alreadyPresentCount)

        repository.reorderPackStickers(packId, listOf("uri://3", "uri://1", "uri://2"))
        assertEquals(
            listOf("uri://3", "uri://1", "uri://2"),
            repository.observePackMediaUris(packId).first(),
        )

        repository.removeStickerFromPack(packId, "uri://1")
        assertEquals(
            listOf("uri://3", "uri://2"),
            repository.observePackMediaUris(packId).first(),
        )

        val summaries = repository.observePackSummaries().first()
        assertEquals(1, summaries.size)
        assertEquals("Cats", summaries.first().name)
        assertEquals(2, summaries.first().stickerCount)
        assertEquals("uri://3", summaries.first().coverUri)
    }
}
