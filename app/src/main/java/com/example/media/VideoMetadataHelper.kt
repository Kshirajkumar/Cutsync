package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ClipMetadata(
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sampleFrames: List<Bitmap>,
)

object VideoMetadataHelper {

    suspend fun inspectClip(
        context: Context,
        uri: Uri,
        maxFrames: Int = 2,
    ): ClipMetadata = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri)
        val retriever = MediaMetadataRetriever()
        var durationMs = 4000L
        var width = 1080
        var height = 1920
        val frames = mutableListOf<Bitmap>()

        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(500L)
                ?: 4000L
            width = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
                ?.coerceAtLeast(1)
                ?: 1080
            height = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
                ?.coerceAtLeast(1)
                ?: 1920

            val count = maxFrames.coerceIn(1, 10)
            for (i in 0 until count) {
                val fraction = if (count == 1) 0.25 else (i + 0.5) / count.toDouble()
                val timeUs = (durationMs * 1000L * fraction).toLong().coerceAtLeast(0L)
                val rawBitmap = retriever.getFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
                if (rawBitmap != null) {
                    frames.add(scaleBitmapDown(rawBitmap, maxDimension = 512))
                }
            }
        } catch (_: Exception) {
            // Keep safe defaults if codec/URI lacks metadata
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        ClipMetadata(
            uri = uri,
            displayName = displayName,
            durationMs = durationMs,
            width = width,
            height = height,
            sampleFrames = frames,
        )
    }

    suspend fun readInlineVideoIfSmall(
        context: Context,
        uri: Uri,
        maxBytes: Long = 16L * 1024L * 1024L,
    ): Pair<ByteArray, String>? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val declaredSize = resolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else -1L
            } else -1L
        } ?: -1L

        if (declaredSize > maxBytes) {
            return@withContext null
        }

        val mimeType = resolver.getType(uri)?.takeIf { it.startsWith("video/") } ?: "video/mp4"
        resolver.openInputStream(uri)?.use { input ->
            val buffer = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    return@withContext null
                }
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray() to mimeType
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Video Clip"
        } catch (_: Exception) {
            "Video Clip"
        }
    }

    private fun scaleBitmapDown(source: Bitmap, maxDimension: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDimension && h <= maxDimension) return source
        val scale = maxDimension.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * scale).toInt().coerceAtLeast(1)
        val newH = (h * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, newW, newH, true)
        if (scaled !== source) {
            source.recycle()
        }
        return scaled
    }
}
