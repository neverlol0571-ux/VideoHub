package studio.minereal.videohub

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class VideoCatalog(context: Context) : SQLiteOpenHelper(context, "videohub.db", null, 3) {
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
            thumbnail_file TEXT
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
    }

    fun add(title: String, description: String): Long = insert(title, description, null, null, 0L)

    fun insert(title: String, description: String, fileName: String?, mimeType: String?, size: Long): Long {
        val values = ContentValues().apply {
            put("title", title); put("description", description)
            put("created_at", System.currentTimeMillis())
            put("file_name", fileName); put("mime_type", mimeType); put("size_bytes", size)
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
            arrayOf("id", "title", "description", "created_at", "visibility", "file_name", "mime_type", "size_bytes", "thumbnail_file"),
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
                    .put("has_thumbnail", !cursor.isNull(8)))
            }
        }
        return items.toString()
    }
}
