package com.edro08.vistra.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class VistraDatabase private constructor(
    context: Context,
) : SQLiteOpenHelper(context.applicationContext, "vistra.db", null, 1) {

    private val rootDao = RootFolderDao { writableDatabase }
    private val collectionDao = MediaCollectionDao { writableDatabase }
    private val progressDao = CbzProgressDao { writableDatabase }

    fun rootFolderDao(): RootFolderDao = rootDao
    fun mediaCollectionDao(): MediaCollectionDao = collectionDao
    fun cbzProgressDao(): CbzProgressDao = progressDao

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS root_folders (
                path TEXT PRIMARY KEY NOT NULL,
                displayName TEXT NOT NULL,
                explorationMode TEXT NOT NULL,
                addedAt INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS media_collections (
                path TEXT PRIMARY KEY NOT NULL,
                rootPath TEXT NOT NULL,
                parentPath TEXT NOT NULL,
                name TEXT NOT NULL,
                type TEXT NOT NULL,
                itemCount INTEGER NOT NULL,
                directImageCount INTEGER NOT NULL,
                coverKind TEXT,
                coverPath TEXT,
                coverEntry TEXT,
                coverLastModified INTEGER NOT NULL,
                lastModified INTEGER NOT NULL,
                isHiddenDot INTEGER NOT NULL,
                hasNomedia INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_mc_root ON media_collections(rootPath)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_mc_parent ON media_collections(parentPath)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS cbz_progress (
                cbzPath TEXT PRIMARY KEY NOT NULL,
                lastPageIndex INTEGER NOT NULL,
                totalPages INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    companion object {
        fun create(context: Context): VistraDatabase = VistraDatabase(context)
    }
}
