package studio.minereal.videohub

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID

object ResumableUploads {
    const val MAX_BYTES = 1024L * 1024L * 1024L
    private const val CHUNK_LIMIT = 8L * 1024L * 1024L
    private fun root(context: Context) = File(context.filesDir, "upload_sessions").apply { mkdirs() }
    private fun meta(context: Context, id: String) = File(root(context), "$id.json")
    private fun part(context: Context, id: String) = File(root(context), "$id.part")

    @Synchronized fun create(context: Context, title: String, description: String, mime: String, total: Long, category: String = "Другое"): String {
        require(title.isNotBlank() && title.length <= 100 && description.length <= 10000)
        require(mime in setOf("video/mp4", "video/webm", "video/quicktime", "video/x-matroska"))
        require(total in 1..MAX_BYTES)
        val id = UUID.randomUUID().toString()
        meta(context, id).writeText(JSONObject().put("title", title).put("description", description)
            .put("mime", mime).put("total", total).put("category", category).put("created", System.currentTimeMillis()).toString())
        part(context, id).createNewFile()
        return id
    }

    @Synchronized fun offset(context: Context, id: String): Long {
        require(id.matches(Regex("[0-9a-fA-F-]{36}")))
        check(meta(context, id).isFile) { "Upload session not found" }
        return part(context, id).length()
    }

    @Synchronized fun append(context: Context, id: String, expectedOffset: Long, bytes: ByteArray, count: Int): Long {
        require(count in 1..bytes.size && count <= CHUNK_LIMIT)
        val info = JSONObject(meta(context, id).readText())
        val file = part(context, id)
        check(file.isFile && file.length() == expectedOffset) { "Offset conflict; query current offset" }
        check(expectedOffset + count <= info.getLong("total")) { "Chunk exceeds declared file size" }
        RandomAccessFile(file, "rw").use { raf -> raf.seek(expectedOffset); raf.write(bytes, 0, count) }
        return file.length()
    }

    @Synchronized fun finish(context: Context, id: String): Long {
        val metadata = meta(context, id)
        check(metadata.isFile) { "Upload session not found" }
        val info = JSONObject(metadata.readText())
        val file = part(context, id)
        check(file.isFile && file.length() == info.getLong("total")) { "Upload is incomplete" }
        val folder = File(context.filesDir, "videos").apply { mkdirs() }
        check(folder.usableSpace >= file.length() + 16L * 1024L * 1024L) { "Not enough free storage" }
        val target = File(folder, "$id.media")
        check(file.renameTo(target)) { "Could not finalize media file" }
        return try {
            val catalog = VideoCatalog(context)
            val videoId = catalog.insert(info.getString("title"), info.getString("description"),
                target.name, info.getString("mime"), target.length(), VideoMetadata.inspect(target), info.optString("category", "Другое"))
            VideoThumbnails.create(context, target, videoId)?.let { catalog.setThumbnail(videoId, it) }
            metadata.delete()
            videoId
        } catch (error: Throwable) {
            target.delete()
            throw error
        }
    }

    @Synchronized fun cancel(context: Context, id: String) {
        meta(context, id).delete()
        part(context, id).delete()
    }
}
