package com.racikode.browser.download

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DownloadDatabase(context: Context) : SQLiteOpenHelper(context, "racikode_downloads.db", null, 1) {

    private val lock = Any()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE downloads (
                id TEXT PRIMARY KEY,
                url TEXT NOT NULL,
                file_name TEXT NOT NULL,
                mime_type TEXT NOT NULL,
                total_bytes INTEGER NOT NULL DEFAULT -1,
                downloaded_bytes INTEGER NOT NULL DEFAULT 0,
                thread_count INTEGER NOT NULL DEFAULT 8,
                supports_ranges INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL,
                part_file_path TEXT NOT NULL DEFAULT '',
                final_file_path TEXT NOT NULL DEFAULT '',
                content_uri TEXT NOT NULL DEFAULT '',
                user_agent TEXT NOT NULL DEFAULT '',
                referer TEXT NOT NULL DEFAULT '',
                error_message TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE download_chunks (
                download_id TEXT NOT NULL,
                chunk_index INTEGER NOT NULL,
                start_byte INTEGER NOT NULL,
                current_byte INTEGER NOT NULL,
                end_byte INTEGER NOT NULL,
                PRIMARY KEY (download_id, chunk_index)
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun upsertDownload(item: DownloadItem) {
        synchronized(lock) {
            val values = ContentValues().apply {
                put("id", item.id)
                put("url", item.url)
                put("file_name", item.fileName)
                put("mime_type", item.mimeType)
                put("total_bytes", item.totalBytes)
                put("downloaded_bytes", item.downloadedBytes)
                put("thread_count", item.threadCount)
                put("supports_ranges", if (item.supportsRanges) 1 else 0)
                put("status", item.status.dbValue)
                put("part_file_path", item.partFilePath)
                put("final_file_path", item.finalFilePath)
                put("content_uri", item.contentUri)
                put("user_agent", item.userAgent)
                put("referer", item.referer)
                put("error_message", item.errorMessage)
                put("created_at", item.createdAt)
                put("updated_at", item.updatedAt)
            }
            writableDatabase.insertWithOnConflict("downloads", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun getAllDownloads(): List<DownloadItem> {
        synchronized(lock) {
            val out = ArrayList<DownloadItem>()
            readableDatabase.rawQuery(
                "SELECT id, url, file_name, mime_type, total_bytes, downloaded_bytes, thread_count, supports_ranges, status, part_file_path, final_file_path, content_uri, user_agent, referer, error_message, created_at, updated_at FROM downloads ORDER BY created_at DESC",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val rawStatus = DownloadStatus.fromDb(cursor.getString(8))
                    // If process died while running, restore as PAUSED so user can cleanly resume
                    val normalizedStatus = if (rawStatus == DownloadStatus.RUNNING || rawStatus == DownloadStatus.QUEUED) {
                        DownloadStatus.PAUSED
                    } else rawStatus
                    out.add(
                        DownloadItem(
                            id = cursor.getString(0),
                            url = cursor.getString(1),
                            fileName = cursor.getString(2),
                            mimeType = cursor.getString(3),
                            totalBytes = cursor.getLong(4),
                            downloadedBytes = cursor.getLong(5),
                            threadCount = cursor.getInt(6),
                            supportsRanges = cursor.getInt(7) == 1,
                            status = normalizedStatus,
                            partFilePath = cursor.getString(9),
                            finalFilePath = cursor.getString(10),
                            contentUri = cursor.getString(11),
                            userAgent = cursor.getString(12),
                            referer = cursor.getString(13),
                            errorMessage = cursor.getString(14),
                            createdAt = cursor.getLong(15),
                            updatedAt = cursor.getLong(16)
                        )
                    )
                }
            }
            return out
        }
    }

    fun saveChunks(downloadId: String, chunks: List<DownloadChunk>) {
        synchronized(lock) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                db.delete("download_chunks", "download_id = ?", arrayOf(downloadId))
                for (chunk in chunks) {
                    val values = ContentValues().apply {
                        put("download_id", chunk.downloadId)
                        put("chunk_index", chunk.chunkIndex)
                        put("start_byte", chunk.startByte)
                        put("current_byte", chunk.currentByte)
                        put("end_byte", chunk.endByte)
                    }
                    db.insert("download_chunks", null, values)
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    fun getChunks(downloadId: String): List<DownloadChunk> {
        synchronized(lock) {
            val out = ArrayList<DownloadChunk>()
            readableDatabase.rawQuery(
                "SELECT download_id, chunk_index, start_byte, current_byte, end_byte FROM download_chunks WHERE download_id = ? ORDER BY chunk_index ASC",
                arrayOf(downloadId)
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    out.add(
                        DownloadChunk(
                            downloadId = cursor.getString(0),
                            chunkIndex = cursor.getInt(1),
                            startByte = cursor.getLong(2),
                            currentByte = cursor.getLong(3),
                            endByte = cursor.getLong(4)
                        )
                    )
                }
            }
            return out
        }
    }

    fun deleteDownload(downloadId: String) {
        synchronized(lock) {
            writableDatabase.delete("download_chunks", "download_id = ?", arrayOf(downloadId))
            writableDatabase.delete("downloads", "id = ?", arrayOf(downloadId))
        }
    }
}
