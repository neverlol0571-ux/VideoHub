package studio.minereal.videohub

import android.media.MediaMetadataRetriever
import java.io.File

object VideoMetadata {
    data class Info(
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val isShort: Boolean
    )

    fun inspect(file: File): Info? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            var width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            var height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                val swap = width
                width = height
                height = swap
            }
            if (duration <= 0L || width <= 0 || height <= 0) return null
            val portraitRatio = height.toFloat() / width.toFloat()
            val isShort = portraitRatio >= 1.2f && duration <= 180_000L
            Info(duration, width, height, isShort)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
