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
    fun sync_preservesFavoritesRecentsAndPackMemberships() = runTest {
        val initial = listOf(
            ScannedSticker("uri://a", "a.webp", 100L, 1_000L),
            ScannedSticker("uri://b", "b.webp", 200L, 2_000L),
        )
        repository.syncScannedStickers(initial, nowMs = 10L)
        repository.setFavorite("uri://a", true)
        repository.markStickerUsed("uri://a", usedAtMs = 500L)
        val created = repository.createPack("Reactions", listOf("uri://a", "uri://b"), nowMs = 20L)
        assertTrue(created is PackWriteResult.Created)
        val packId = (created as PackWriteResult.Created).packId

        // Re-scan with updated size on uri://a and uri://c added: favorites/recents/pack must survive.
        val rescan = repository.syncScannedStickers(
            listOf(
                ScannedSticker("uri://a", "a.webp", 150L, 1_500L),
                ScannedSticker("uri://b", "b.webp", 200L, 2_000L),
                ScannedSticker("uri://c", "c.webp", 300L, 3_000L),
            ),
            nowMs = 30L,
        )

        assertEquals(1, rescan.insertedCount)
        assertEquals(1, rescan.updatedCount)
        assertEquals(0, rescan.deletedCount)

        val favs = repository.observeFavoriteStickers().first()
        assertEquals(listOf("uri://a"), favs.map { it.uri })
        assertEquals(150L, favs.first().sizeBytes)

        val recents = repository.observeRecentStickers().first()
        assertEquals(listOf("uri://a"), recents.map { it.uri })

        val packItems = repository.observePackStickers(packId).first()
        assertEquals(listOf("uri://a", "uri://b"), packItems.map { it.uri })
    }

    @Test
    fun sync_prunesLargeMissingBatchAndCascadesFromPacks() = runTest {
        val items = (1..1200).map { i ->
            ScannedSticker("uri://$i", "$i.webp", 100L, i.toLong())
        }
        repository.syncScannedStickers(items, nowMs = 10L)
        val packId = (repository.createPack("Large", listOf("uri://1", "uri://1200"), nowMs = 20L) as PackWriteResult.Created).packId

        // Keep only uri://1; 1199 missing URIs exceed SQLite's 999 bind limit and must be chunked.
        val rescan = repository.syncScannedStickers(
            listOf(ScannedSticker("uri://1", "1.webp", 100L, 1L)),
            nowMs = 30L,
        )
        assertEquals(1199, rescan.deletedCount)

        val packItems = repository.observePackStickers(packId).first()
        assertEquals(listOf("uri://1"), packItems.map { it.uri })
    }

    @Test
    fun packCrud_validatesNamesSkipsDuplicatesAndReorders() = runTest {
        repository.syncScannedStickers(
            listOf(
                ScannedSticker("uri://1", "1.webp", 10L, 1L),
                ScannedSticker("uri://2", "2.webp", 10L, 2L),
                ScannedSticker("uri://3", "3.webp", 10L, 3L),
            ),
            nowMs = 10L,
        )

        assertEquals(PackWriteResult.BlankName, repository.createPack("   "))
        val first = repository.createPack("  Cats ", listOf("uri://1", "uri://1"))
        assertTrue(first is PackWriteResult.Created)
        val packId = (first as PackWriteResult.Created).packId

        // Case-insensitive duplicate blocked.
        assertEquals(PackWriteResult.DuplicateName, repository.createPack("cats"))

        val addResult = repository.addStickersToPack(packId, listOf("uri://1", "uri://2", "uri://3"))
        assertEquals(2, addResult.addedCount)
        assertEquals(1, addResult.alreadyPresentCount)

        repository.reorderPackStickers(packId, listOf("uri://3", "uri://1", "uri://2"))
        assertEquals(
            listOf("uri://3", "uri://1", "uri://2"),
            repository.observePackStickers(packId).first().map { it.uri },
        )

        repository.removeStickerFromPack(packId, "uri://1")
        assertEquals(
            listOf("uri://3", "uri://2"),
            repository.observePackStickers(packId).first().map { it.uri },
        )

        val summaries = repository.observePackSummaries().first()
        assertEquals(1, summaries.size)
        assertEquals("Cats", summaries.first().name)
        assertEquals(2, summaries.first().stickerCount)
        assertEquals("uri://3", summaries.first().coverUri)
    }
}
