package studio.minereal.videohub

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import java.io.File
import java.io.FileOutputStream

object VideoThumbnails {
    fun create(context: Context, mediaFile: File, videoId: Long): String? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(mediaFile.absolutePath)
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            val width = 480
            val height = (frame.height * (width.toFloat() / frame.width)).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(frame, width.coerceAtMost(frame.width), height, true)
            if (scaled !== frame) frame.recycle()
            val folder = File(context.filesDir, "thumbnails").apply { mkdirs() }
            val name = "$videoId.jpg"
            FileOutputStream(File(folder, name)).use { output ->
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, 78, output)) return null
            }
            scaled.recycle()
            name
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
