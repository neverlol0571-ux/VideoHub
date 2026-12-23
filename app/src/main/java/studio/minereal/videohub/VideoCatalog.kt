package studio.minereal.videohub

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class VideoCatalog(context: Context) : SQLiteOpenHelper(context, "videohub.db", null, 7) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE videos (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            description TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL,
            visibility TEXT NOT NULL DEFAULT 'private',
            file_name TEXT,
            mime_type TEXT,
            size_bytes INTEGER NOT NULL DEFAULT 0,
            thumbnail_file TEXT,
            duration_ms INTEGER NOT NULL DEFAULT 0,
            width INTEGER NOT NULL DEFAULT 0,
            height INTEGER NOT NULL DEFAULT 0,
            is_short INTEGER NOT NULL DEFAULT 0,
            category TEXT NOT NULL DEFAULT 'Другое',
            channel_id INTEGER
        )""")
        db.execSQL("""CREATE TABLE channels (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            handle TEXT NOT NULL UNIQUE,
            display_name TEXT NOT NULL,
            description TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL
        )""")
        db.execSQL("""CREATE TABLE creator_applications (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            display_name TEXT NOT NULL,
            requested_handle TEXT NOT NULL,
            reason TEXT NOT NULL DEFAULT '',
            status TEXT NOT NULL DEFAULT 'pending',
            created_at INTEGER NOT NULL
        )""")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE videos ADD COLUMN file_name TEXT")
            db.execSQL("ALTER TABLE videos ADD COLUMN mime_type TEXT")
            db.execSQL("ALTER TABLE videos ADD COLUMN size_bytes INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE videos ADD COLUMN thumbnail_file TEXT")
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE videos ADD COLUMN duration_ms INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE videos ADD COLUMN width INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE videos ADD COLUMN height INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE videos ADD COLUMN is_short INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE videos ADD COLUMN category TEXT NOT NULL DEFAULT 'Другое'")
        }
        if (oldVersion < 6) {
            db.execSQL("ALTER TABLE videos ADD COLUMN channel_id INTEGER")
            db.execSQL("""CREATE TABLE channels (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                handle TEXT NOT NULL UNIQUE,
                display_name TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )""")
        }
        if (oldVersion < 7) {
            db.execSQL("""CREATE TABLE creator_applications (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                display_name TEXT NOT NULL,
                requested_handle TEXT NOT NULL,
                reason TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT 'pending',
                created_at INTEGER NOT NULL
            )""")
        }
    }

    fun submitCreatorApplication(displayName: String, handle: String, reason: String): Long {
        val db = writableDatabase
        db.rawQuery("SELECT COUNT(*) FROM creator_applications WHERE status = 'pending'", null).use {
            require(it.moveToFirst() && it.getInt(0) < 100) { "Очередь заявок временно заполнена" }
        }
        db.query("creator_applications", arrayOf("id"), "requested_handle = ? AND status = 'pending'", arrayOf(handle), null, null, null).use {
            require(!it.moveToFirst()) { "Для этого адреса уже есть ожидающая заявка" }
        }
        db.query("channels", arrayOf("id"), "handle = ?", arrayOf(handle), null, null, null).use {
            require(!it.moveToFirst()) { "Этот адрес канала уже занят" }
        }
        val values = ContentValues().apply {
            put("display_name", displayName)
            put("requested_handle", handle)
            put("reason", reason)
            put("status", "pending")
            put("created_at", System.currentTimeMillis())
        }
        return db.insertOrThrow("creator_applications", null, values)
    }

    fun creatorApplicationsJson(): String {
        val items = JSONArray()
        readableDatabase.query("creator_applications",
            arrayOf("id", "display_name", "requested_handle", "reason", "status", "created_at"),
            null, null, null, null, "created_at DESC").use { cursor ->
            while (cursor.moveToNext()) items.put(JSONObject()
                .put("id", cursor.getLong(0))
                .put("display_name", cursor.getString(1))
                .put("requested_handle", cursor.getString(2))
                .put("reason", cursor.getString(3))
                .put("status", cursor.getString(4))
                .put("created_at", cursor.getLong(5)))
        }
        return items.toString()
    }

    fun reviewCreatorApplication(id: Long, approve: Boolean): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val applicant = db.query("creator_applications", arrayOf("display_name", "requested_handle", "status"),
                "id = ?", arrayOf(id.toString()), null, null, null).use { cursor ->
                if (!cursor.moveToFirst() || cursor.getString(2) != "pending") null
                else Pair(cursor.getString(0), cursor.getString(1))
            } ?: return false
            val name = applicant.first
            val handle = applicant.second
            if (approve) {
                db.insertOrThrow("channels", null, ContentValues().apply {
                    put("handle", handle)
                    put("display_name", name)
                    put("description", "")
                    put("created_at", System.currentTimeMillis())
                })
            }
            db.update("creator_applications", ContentValues().apply {
                put("status", if (approve) "approved" else "rejected")
            }, "id = ? AND status = 'pending'", arrayOf(id.toString()))
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    private fun ensureDefaultChannel(): Long {
        val db = writableDatabase
        db.query("channels", arrayOf("id"), "handle = ?", arrayOf("minerealstudio"), null, null, null).use { cursor ->
            if (cursor.moveToFirst()) return cursor.getLong(0)
        }
        val id = db.insertOrThrow("channels", null, ContentValues().apply {
            put("handle", "minerealstudio")
            put("display_name", "MineReal_Studio")
            put("description", "Официальный канал MineReal_Studio")
            put("created_at", System.currentTimeMillis())
        })
        db.execSQL("UPDATE videos SET channel_id = ? WHERE channel_id IS NULL", arrayOf(id))
        return id
    }

    fun channelJson(id: Long): String? {
        ensureDefaultChannel()
        readableDatabase.query("channels", arrayOf("id", "handle", "display_name", "description", "created_at"), "id = ?", arrayOf(id.toString()), null, null, null).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return JSONObject().put("id", cursor.getLong(0)).put("handle", cursor.getString(1))
                .put("display_name", cursor.getString(2)).put("description", cursor.getString(3))
                .put("created_at", cursor.getLong(4)).toString()
        }
    }

    fun channelsJson(): String {
        ensureDefaultChannel()
        val result = JSONArray()
        readableDatabase.query("channels", arrayOf("id", "handle", "display_name", "description", "created_at"), null, null, null, null, "created_at ASC").use { cursor ->
            while (cursor.moveToNext()) result.put(JSONObject().put("id", cursor.getLong(0)).put("handle", cursor.getString(1))
                .put("display_name", cursor.getString(2)).put("description", cursor.getString(3)).put("created_at", cursor.getLong(4)))
        }
        return result.toString()
    }

    fun updateDefaultChannel(displayName: String, description: String): Int {
        val db = writableDatabase
        val id = ensureDefaultChannel()
        return db.update("channels", ContentValues().apply {
            put("display_name", displayName); put("description", description)
        }, "id = ?", arrayOf(id.toString()))
    }

    fun add(title: String, description: String): Long = insert(title, description, null, null, 0L)

    fun insert(title: String, description: String, fileName: String?, mimeType: String?, size: Long, metadata: VideoMetadata.Info? = null, category: String = "Другое"): Long {
        val channelId = ensureDefaultChannel()
        val values = ContentValues().apply {
            put("title", title); put("description", description)
            put("channel_id", channelId)
            put("created_at", System.currentTimeMillis())
            put("file_name", fileName); put("mime_type", mimeType); put("size_bytes", size)
            put("duration_ms", metadata?.durationMs ?: 0L)
            put("width", metadata?.width ?: 0)
            put("height", metadata?.height ?: 0)
            put("is_short", if (metadata?.isShort == true) 1 else 0)
            put("category", category)
        }
        return writableDatabase.insertOrThrow("videos", null, values)
    }

    data class MediaFile(val fileName: String, val mimeType: String, val title: String)

    fun mediaFile(id: Long): MediaFile? {
        readableDatabase.query("videos", arrayOf("file_name", "mime_type", "title"), "id = ?", arrayOf(id.toString()), null, null, null).use { cursor ->
            if (!cursor.moveToFirst() || cursor.isNull(0) || cursor.isNull(1)) return null
            return MediaFile(cursor.getString(0), cursor.getString(1), cursor.getString(2))
        }
    }

    fun updateDetails(id: Long, title: String, description: String, category: String): Int {
        val values = ContentValues().apply {
            put("title", title)
            put("description", description)
            put("category", category)
        }
        return writableDatabase.update("videos", values, "id = ?", arrayOf(id.toString()))
    }

    fun setThumbnail(id: Long, fileName: String) {
        writableDatabase.update("videos", ContentValues().apply { put("thumbnail_file", fileName) },
            "id = ?", arrayOf(id.toString()))
    }

    fun thumbnailFile(id: Long): String? {
        readableDatabase.query("videos", arrayOf("thumbnail_file"), "id = ?", arrayOf(id.toString()),
            null, null, null).use { cursor ->
            if (!cursor.moveToFirst() || cursor.isNull(0)) return null
            return cursor.getString(0)
        }
    }

    fun delete(id: Long): Int = writableDatabase.delete("videos", "id = ?", arrayOf(id.toString()))

    fun listJson(): String {
        val items = JSONArray()
        readableDatabase.query("videos",
            arrayOf("id", "title", "description", "created_at", "visibility", "file_name", "mime_type", "size_bytes", "thumbnail_file", "duration_ms", "width", "height", "is_short", "category", "channel_id"),
            null, null, null, null, "created_at DESC").use { cursor ->
            while (cursor.moveToNext()) {
                items.put(JSONObject()
                    .put("id", cursor.getLong(0))
                    .put("title", cursor.getString(1))
                    .put("description", cursor.getString(2))
                    .put("created_at", cursor.getLong(3))
                    .put("visibility", cursor.getString(4))
                    .put("mime_type", cursor.getString(6) ?: "")
                    .put("size_bytes", cursor.getLong(7))
                    .put("has_file", !cursor.isNull(5))
                    .put("has_thumbnail", !cursor.isNull(8))
                    .put("duration_ms", cursor.getLong(9))
                    .put("width", cursor.getInt(10))
                    .put("height", cursor.getInt(11))
                     .put("is_short", cursor.getInt(12) == 1)
                    .put("category", cursor.getString(13))
                    .put("channel_id", if (cursor.isNull(14)) JSONObject.NULL else cursor.getLong(14)))
            }
        }
        return items.toString()
    }
}
