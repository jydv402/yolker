package com.jdmakes.yolker

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.jdmakes.yolker.data.LiveStickerSource
import com.jdmakes.yolker.data.PrefsStore
import com.jdmakes.yolker.data.SafScanner
import com.jdmakes.yolker.data.StickerRepository
import com.jdmakes.yolker.data.db.YolkerDatabase
import com.jdmakes.yolker.data.update.AppUpdateController
import com.jdmakes.yolker.data.update.AppUpdateRepository
import com.jdmakes.yolker.share.ShareHelper

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val prefsStore: PrefsStore by lazy {
        PrefsStore(appContext)
    }

    val database: YolkerDatabase by lazy {
        Room.databaseBuilder(
            appContext,
            YolkerDatabase::class.java,
            "yolker.db",
        )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .addCallback(
                object : RoomDatabase.Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("PRAGMA foreign_keys=ON;")
                    }
                },
            )
            .build()
    }

    val stickerRepository: StickerRepository by lazy {
        StickerRepository(database)
    }

    val safScanner: SafScanner by lazy {
        SafScanner(appContext, prefsStore)
    }

    val liveStickerSource: LiveStickerSource by lazy {
        LiveStickerSource(safScanner, stickerRepository)
    }

    val shareHelper: ShareHelper by lazy {
        ShareHelper(appContext)
    }

    val appUpdateRepository: AppUpdateRepository by lazy {
        AppUpdateRepository(appContext)
    }

    val appUpdateController: AppUpdateController by lazy {
        AppUpdateController(appUpdateRepository, prefsStore)
    }
}
