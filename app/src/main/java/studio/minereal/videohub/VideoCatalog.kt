package studio.minereal.videohub

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local metadata store. Media bytes are deliberately not accepted by this
 * metadata endpoint; resumable, quota-checked file uploads are a later stage.
 */
class VideoCatalog(context: Context) : SQLiteOpenHelper(context, "videohub.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE videos (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                visibility TEXT NOT NULL DEFAULT 'private'
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Schema migrations will be added before changing the database version.
    }

    fun add(title: String, description: String): Long {
        val values = ContentValues().apply {
            put("title", title)
            put("description", description)
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("videos", null, values)
    }

    fun listJson(): String {
        val items = JSONArray()
        readableDatabase.query(
            "videos",
            arrayOf("id", "title", "description", "created_at", "visibility"),
            null, null, null, null, "created_at DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items.put(JSONObject()
                    .put("id", cursor.getLong(0))
                    .put("title", cursor.getString(1))
                    .put("description", cursor.getString(2))
                    .put("created_at", cursor.getLong(3))
                    .put("visibility", cursor.getString(4)))
            }
        }
        return items.toString()
    }
}
