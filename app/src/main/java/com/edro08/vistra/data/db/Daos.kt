package com.edro08.vistra.data.db

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RootFolderDao(
    private val dbProvider: () -> SQLiteDatabase,
) {
    private val changeTick = MutableStateFlow(0L)

    fun observeAll(): Flow<List<RootFolderEntity>> =
        changeTick.map { withContext(Dispatchers.IO) { getAll() } }.distinctUntilChanged()

    suspend fun getAll(): List<RootFolderEntity> = withContext(Dispatchers.IO) {
        val db = dbProvider()
        val list = mutableListOf<RootFolderEntity>()
        db.rawQuery(
            "SELECT path, displayName, explorationMode, addedAt, isPinned FROM root_folders ORDER BY isPinned DESC, addedAt ASC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(c.toRootFolderEntity())
            }
        }
        list
    }

    suspend fun getByPath(path: String): RootFolderEntity? = withContext(Dispatchers.IO) {
        val db = dbProvider()
        db.rawQuery(
            "SELECT path, displayName, explorationMode, addedAt, isPinned FROM root_folders WHERE path = ? LIMIT 1",
            arrayOf(path),
        ).use { c ->
            if (c.moveToFirst()) c.toRootFolderEntity() else null
        }
    }

    suspend fun upsert(entity: RootFolderEntity) {
        withContext(Dispatchers.IO) {
            val existingPinned = getByPath(entity.path)?.isPinned ?: entity.isPinned
            val cv = ContentValues().apply {
                put("path", entity.path)
                put("displayName", entity.displayName)
                put("explorationMode", entity.explorationMode)
                put("addedAt", entity.addedAt)
                put("isPinned", if (existingPinned) 1 else 0)
            }
            dbProvider().insertWithOnConflict("root_folders", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
        changeTick.value++
    }

    suspend fun updatePinned(path: String, pinned: Boolean) {
        withContext(Dispatchers.IO) {
            val cv = ContentValues().apply { put("isPinned", if (pinned) 1 else 0) }
            dbProvider().update("root_folders", cv, "path = ?", arrayOf(path))
        }
        changeTick.value++
    }

    suspend fun updateExplorationMode(path: String, mode: String) {
        withContext(Dispatchers.IO) {
            val cv = ContentValues().apply { put("explorationMode", mode) }
            dbProvider().update("root_folders", cv, "path = ?", arrayOf(path))
        }
        changeTick.value++
    }

    suspend fun deleteByPath(path: String) {
        withContext(Dispatchers.IO) {
            dbProvider().delete("root_folders", "path = ?", arrayOf(path))
        }
        changeTick.value++
    }

    private fun Cursor.toRootFolderEntity() = RootFolderEntity(
        path = getString(0),
        displayName = getString(1),
        explorationMode = getString(2),
        addedAt = getLong(3),
        isPinned = getInt(4) != 0,
    )
}

class MediaCollectionDao(
    private val dbProvider: () -> SQLiteDatabase,
) {
    private val changeTick = MutableStateFlow(0L)

    fun observeRootCollections(): Flow<List<MediaCollectionEntity>> = changeTick.map {
        withContext(Dispatchers.IO) {
            queryList("SELECT * FROM media_collections WHERE path IN (SELECT path FROM root_folders)", emptyArray())
        }
    }.distinctUntilChanged()

    fun observeChildren(parentPath: String): Flow<List<MediaCollectionEntity>> = changeTick.map {
        withContext(Dispatchers.IO) {
            queryList("SELECT * FROM media_collections WHERE parentPath = ?", arrayOf(parentPath))
        }
    }.distinctUntilChanged()

    fun observeFlattened(rootPath: String): Flow<List<MediaCollectionEntity>> = changeTick.map {
        withContext(Dispatchers.IO) {
            queryList("SELECT * FROM media_collections WHERE rootPath = ? AND directImageCount > 0", arrayOf(rootPath))
        }
    }.distinctUntilChanged()

    fun observeByPath(path: String): Flow<MediaCollectionEntity?> = changeTick.map {
        withContext(Dispatchers.IO) {
            queryList("SELECT * FROM media_collections WHERE path = ? LIMIT 1", arrayOf(path)).firstOrNull()
        }
    }.distinctUntilChanged()

    suspend fun getByPath(path: String): MediaCollectionEntity? = withContext(Dispatchers.IO) {
        queryList("SELECT * FROM media_collections WHERE path = ? LIMIT 1", arrayOf(path)).firstOrNull()
    }

    suspend fun getByRootPath(rootPath: String): List<MediaCollectionEntity> = withContext(Dispatchers.IO) {
        queryList("SELECT * FROM media_collections WHERE rootPath = ?", arrayOf(rootPath))
    }

    suspend fun deleteByRootPath(rootPath: String) {
        withContext(Dispatchers.IO) {
            dbProvider().delete("media_collections", "rootPath = ?", arrayOf(rootPath))
        }
        changeTick.value++
    }

    suspend fun replaceRootCollections(rootPath: String, entities: List<MediaCollectionEntity>) {
        withContext(Dispatchers.IO) {
            val db = dbProvider()
            db.beginTransaction()
            try {
                db.delete("media_collections", "rootPath = ?", arrayOf(rootPath))
                val stmt = db.compileStatement(
                    """
                    INSERT OR REPLACE INTO media_collections (
                        path, rootPath, parentPath, name, type,
                        itemCount, directImageCount, coverKind, coverPath, coverEntry,
                        coverLastModified, lastModified, isHiddenDot, hasNomedia
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                )
                stmt.use { insert ->
                    for (e in entities) {
                        insert.clearBindings()
                        insert.bindString(1, e.path)
                        insert.bindString(2, e.rootPath)
                        insert.bindString(3, e.parentPath)
                        insert.bindString(4, e.name)
                        insert.bindString(5, e.type)
                        insert.bindLong(6, e.itemCount.toLong())
                        insert.bindLong(7, e.directImageCount.toLong())
                        if (e.coverKind != null) insert.bindString(8, e.coverKind) else insert.bindNull(8)
                        if (e.coverPath != null) insert.bindString(9, e.coverPath) else insert.bindNull(9)
                        if (e.coverEntry != null) insert.bindString(10, e.coverEntry) else insert.bindNull(10)
                        insert.bindLong(11, e.coverLastModified)
                        insert.bindLong(12, e.lastModified)
                        insert.bindLong(13, if (e.isHiddenDot) 1L else 0L)
                        insert.bindLong(14, if (e.hasNomedia) 1L else 0L)
                        insert.executeInsert()
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        changeTick.value++
    }

    private fun queryList(sql: String, args: Array<String>): List<MediaCollectionEntity> {
        val list = mutableListOf<MediaCollectionEntity>()
        dbProvider().rawQuery(sql, args).use { c ->
            val idxPath = c.getColumnIndexOrThrow("path")
            val idxRoot = c.getColumnIndexOrThrow("rootPath")
            val idxParent = c.getColumnIndexOrThrow("parentPath")
            val idxName = c.getColumnIndexOrThrow("name")
            val idxType = c.getColumnIndexOrThrow("type")
            val idxItemCount = c.getColumnIndexOrThrow("itemCount")
            val idxDirectCount = c.getColumnIndexOrThrow("directImageCount")
            val idxCoverKind = c.getColumnIndexOrThrow("coverKind")
            val idxCoverPath = c.getColumnIndexOrThrow("coverPath")
            val idxCoverEntry = c.getColumnIndexOrThrow("coverEntry")
            val idxCoverLastMod = c.getColumnIndexOrThrow("coverLastModified")
            val idxLastMod = c.getColumnIndexOrThrow("lastModified")
            val idxHidden = c.getColumnIndexOrThrow("isHiddenDot")
            val idxNomedia = c.getColumnIndexOrThrow("hasNomedia")

            while (c.moveToNext()) {
                list.add(
                    MediaCollectionEntity(
                        path = c.getString(idxPath),
                        rootPath = c.getString(idxRoot),
                        parentPath = c.getString(idxParent),
                        name = c.getString(idxName),
                        type = c.getString(idxType),
                        itemCount = c.getInt(idxItemCount),
                        directImageCount = c.getInt(idxDirectCount),
                        coverKind = c.getString(idxCoverKind),
                        coverPath = c.getString(idxCoverPath),
                        coverEntry = c.getString(idxCoverEntry),
                        coverLastModified = c.getLong(idxCoverLastMod),
                        lastModified = c.getLong(idxLastMod),
                        isHiddenDot = c.getInt(idxHidden) != 0,
                        hasNomedia = c.getInt(idxNomedia) != 0,
                    ),
                )
            }
        }
        return list
    }
}

data class RecentWithCollectionRow(
    val collection: MediaCollectionEntity,
    val lastPageIndex: Int,
    val totalPages: Int,
    val updatedAt: Long,
)

class CbzProgressDao(
    private val dbProvider: () -> SQLiteDatabase,
) {
    private val changeTick = MutableStateFlow(0)

    fun observeRecentWithCollections(limit: Int): Flow<List<RecentWithCollectionRow>> = changeTick.map {
        withContext(Dispatchers.IO) {
            val list = mutableListOf<RecentWithCollectionRow>()
            dbProvider().rawQuery(
                """
                SELECT
                    mc.path, mc.rootPath, mc.parentPath, mc.name, mc.type,
                    mc.itemCount, mc.directImageCount, mc.coverKind, mc.coverPath, mc.coverEntry,
                    mc.coverLastModified, mc.lastModified, mc.isHiddenDot, mc.hasNomedia,
                    cp.lastPageIndex, cp.totalPages, cp.updatedAt
                FROM cbz_progress cp
                INNER JOIN media_collections mc ON mc.path = cp.cbzPath
                ORDER BY cp.updatedAt DESC
                LIMIT ?
                """.trimIndent(),
                arrayOf(limit.toString()),
            ).use { c ->
                while (c.moveToNext()) {
                    list.add(
                        RecentWithCollectionRow(
                            collection = MediaCollectionEntity(
                                path = c.getString(0),
                                rootPath = c.getString(1),
                                parentPath = c.getString(2),
                                name = c.getString(3),
                                type = c.getString(4),
                                itemCount = c.getInt(5),
                                directImageCount = c.getInt(6),
                                coverKind = c.getString(7),
                                coverPath = c.getString(8),
                                coverEntry = c.getString(9),
                                coverLastModified = c.getLong(10),
                                lastModified = c.getLong(11),
                                isHiddenDot = c.getInt(12) != 0,
                                hasNomedia = c.getInt(13) != 0,
                            ),
                            lastPageIndex = c.getInt(14),
                            totalPages = c.getInt(15),
                            updatedAt = c.getLong(16),
                        ),
                    )
                }
            }
            list
        }
    }.distinctUntilChanged()

    fun observeRecent(limit: Int): Flow<List<CbzProgressEntity>> = changeTick.map {
        withContext(Dispatchers.IO) {
            val list = mutableListOf<CbzProgressEntity>()
            dbProvider().rawQuery(
                "SELECT cbzPath, lastPageIndex, totalPages, updatedAt FROM cbz_progress ORDER BY updatedAt DESC LIMIT ?",
                arrayOf(limit.toString()),
            ).use { c ->
                while (c.moveToNext()) {
                    list.add(
                        CbzProgressEntity(
                            cbzPath = c.getString(0),
                            lastPageIndex = c.getInt(1),
                            totalPages = c.getInt(2),
                            updatedAt = c.getLong(3),
                        ),
                    )
                }
            }
            list
        }
    }

    suspend fun getByPath(cbzPath: String): CbzProgressEntity? = withContext(Dispatchers.IO) {
        dbProvider().rawQuery(
            "SELECT cbzPath, lastPageIndex, totalPages, updatedAt FROM cbz_progress WHERE cbzPath = ? LIMIT 1",
            arrayOf(cbzPath),
        ).use { c ->
            if (c.moveToFirst()) {
                CbzProgressEntity(
                    cbzPath = c.getString(0),
                    lastPageIndex = c.getInt(1),
                    totalPages = c.getInt(2),
                    updatedAt = c.getLong(3),
                )
            } else {
                null
            }
        }
    }

    suspend fun upsert(entity: CbzProgressEntity) {
        withContext(Dispatchers.IO) {
            val cv = ContentValues().apply {
                put("cbzPath", entity.cbzPath)
                put("lastPageIndex", entity.lastPageIndex)
                put("totalPages", entity.totalPages)
                put("updatedAt", entity.updatedAt)
            }
            dbProvider().insertWithOnConflict("cbz_progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
        changeTick.value++
    }

    suspend fun deleteByPath(cbzPath: String) {
        withContext(Dispatchers.IO) {
            dbProvider().delete("cbz_progress", "cbzPath = ?", arrayOf(cbzPath))
        }
        changeTick.value++
    }

    suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            dbProvider().delete("cbz_progress", null, null)
        }
        changeTick.value++
    }
}

class ViewerPreferencesDao(
    private val dbProvider: () -> SQLiteDatabase,
) {
    suspend fun getByPath(targetPath: String): ViewerWorkPreferencesEntity? = withContext(Dispatchers.IO) {
        dbProvider().rawQuery(
            "SELECT targetPath, viewerMode, isRtl, updatedAt FROM viewer_preferences WHERE targetPath = ? LIMIT 1",
            arrayOf(targetPath),
        ).use { c ->
            if (c.moveToFirst()) {
                ViewerWorkPreferencesEntity(
                    targetPath = c.getString(0),
                    viewerMode = c.getString(1),
                    isRtl = c.getInt(2) != 0,
                    updatedAt = c.getLong(3),
                )
            } else {
                null
            }
        }
    }

    suspend fun upsert(entity: ViewerWorkPreferencesEntity) {
        withContext(Dispatchers.IO) {
            val cv = ContentValues().apply {
                put("targetPath", entity.targetPath)
                put("viewerMode", entity.viewerMode)
                put("isRtl", if (entity.isRtl) 1 else 0)
                put("updatedAt", entity.updatedAt)
            }
            dbProvider().insertWithOnConflict("viewer_preferences", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }
}

class VideoMetadataCacheDao(
    private val dbProvider: () -> SQLiteDatabase,
) {
    suspend fun getByPath(path: String): VideoMetadataCacheEntity? = withContext(Dispatchers.IO) {
        dbProvider().rawQuery(
            "SELECT path, lastModified, durationMs, widthPx, heightPx FROM video_metadata_cache WHERE path = ? LIMIT 1",
            arrayOf(path),
        ).use { c ->
            if (c.moveToFirst()) {
                VideoMetadataCacheEntity(
                    path = c.getString(0),
                    lastModified = c.getLong(1),
                    durationMs = c.getLong(2),
                    widthPx = if (c.isNull(3)) null else c.getInt(3),
                    heightPx = if (c.isNull(4)) null else c.getInt(4),
                )
            } else {
                null
            }
        }
    }

    suspend fun upsert(entity: VideoMetadataCacheEntity) {
        withContext(Dispatchers.IO) {
            val cv = ContentValues().apply {
                put("path", entity.path)
                put("lastModified", entity.lastModified)
                put("durationMs", entity.durationMs)
                if (entity.widthPx != null) put("widthPx", entity.widthPx) else putNull("widthPx")
                if (entity.heightPx != null) put("heightPx", entity.heightPx) else putNull("heightPx")
            }
            dbProvider().insertWithOnConflict("video_metadata_cache", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            dbProvider().delete("video_metadata_cache", null, null)
        }
    }
}
