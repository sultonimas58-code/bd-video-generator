package app.bdstudios.videogenerator.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where this app keeps its own files: finished videos, their thumbnails, and inputs still on their way. */
class JobFiles(context: Context) : app.bdstudios.videogenerator.video.FileStore {
    val videos = File(context.filesDir, "videos").apply { mkdirs() }
    val thumbs = File(context.filesDir, "thumbs").apply { mkdirs() }
    val inputs = File(context.filesDir, "inputs").apply { mkdirs() }
    val tmp = File(context.cacheDir, "tmp").apply { mkdirs() }

    override fun video(jobId: String) = File(videos, "$jobId.mp4")
    override fun thumb(jobId: String) = File(thumbs, "$jobId.jpg")
    override fun part(jobId: String) = File(tmp, "${jobId}_download.mp4").also { tmp.mkdirs() }
    fun input(jobId: String, name: String) = File(inputs, "${jobId}_$name.jpg")

    /** Removes inputs once a task is created, and any temp file left by a download. */
    override fun cleanInputs(jobId: String) {
        inputs.listFiles { file -> file.name.startsWith("${jobId}_") }?.forEach { it.delete() }
        tmp.listFiles { file -> file.name.startsWith("${jobId}_") }?.forEach { it.delete() }
    }

    /** Everything temporary: the tmp folder, plus thumbnails whose video is gone. */
    fun sizeOnDisk(): Long = videos.listFiles()?.sumOf { it.length() } ?: 0L

    fun clearTemp(): Long {
        var freed = 0L
        tmp.listFiles()?.forEach { freed += it.length(); it.deleteRecursively() }
        val known = videos.listFiles()?.map { it.nameWithoutExtension }?.toSet().orEmpty()
        thumbs.listFiles()?.forEach { if (it.nameWithoutExtension !in known) { freed += it.length(); it.delete() } }
        inputs.listFiles()?.forEach { freed += it.length(); it.delete() }
        return freed
    }

    fun delete(jobId: String) {
        video(jobId).delete()
        thumb(jobId).delete()
        cleanInputs(jobId)
    }
}

/** Reads a picture the person picked, small enough to send (long side 1280, JPEG 85). */
object Images {
    suspend fun bytes(context: Context, uri: Uri, maxSide: Int = 1280): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return@withContext null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return@withContext null
            val scale = maxSide.toFloat() / maxOf(decoded.width, decoded.height)
            val bitmap = if (scale < 1f) Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt(), (decoded.height * scale).toInt(), true) else decoded
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                if (bitmap !== decoded) bitmap.recycle()
                out.toByteArray()
            }
        } catch (_: Exception) {
            null
        }
    }
}

/** A frame from the middle of a finished video, and how long it is. */
object VideoMeta {
    data class Info(val durationSec: Int?, val width: Int?, val height: Int?)

    fun probe(file: File): Info {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            Info(
                durationSec = ms?.let { (it / 1000).toInt() },
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull(),
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull(),
            )
        } catch (_: Exception) {
            Info(null, null, null)
        } finally {
            retriever.release()
        }
    }

    fun thumbnail(file: File, target: File): Boolean = try {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val frame = retriever.getFrameAtTime(ms * 1000 / 2, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0)
            if (frame == null) false else {
                val width = 480
                val height = (frame.height * width / frame.width.toFloat()).toInt().coerceAtLeast(2)
                val scaled = Bitmap.createScaledBitmap(frame, width, height, true)
                target.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 80, it) }
                scaled.recycle()
                if (scaled !== frame) frame.recycle()
                true
            }
        } finally {
            retriever.release()
        }
    } catch (_: Exception) {
        false
    }
}
