package app.bdstudios.videogenerator.video

import app.bdstudios.videogenerator.data.JobEntity
import app.bdstudios.videogenerator.data.VideoMeta
import app.bdstudios.videogenerator.net.ApiException
import app.bdstudios.videogenerator.net.Http
import app.bdstudios.videogenerator.net.toProvider
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** What a job was asked for, as stored with it. Images live beside it as files, not in the row. */
data class JobParams(
    val prompt: String,
    val negative: String? = null,
    val durationSec: Int? = null,
    val resolution: String? = null,
    val aspectRatio: String? = null,
    val fps: Int? = null,
    val seed: Long? = null,
    val generateAudio: Boolean? = null,
    val startImage: String? = null,
    val endImage: String? = null,
    val referenceImages: List<String> = emptyList(),
    val referenceVideos: List<String> = emptyList(),
    val library: List<String> = emptyList(),
) {
    fun toJson(): String = JSONObject()
        .put("prompt", prompt)
        .put("negative", negative ?: JSONObject.NULL)
        .put("duration", durationSec ?: JSONObject.NULL)
        .put("resolution", resolution ?: JSONObject.NULL)
        .put("aspect", aspectRatio ?: JSONObject.NULL)
        .put("fps", fps ?: JSONObject.NULL)
        .put("seed", seed ?: JSONObject.NULL)
        .put("audio", generateAudio ?: JSONObject.NULL)
        .put("start", startImage ?: JSONObject.NULL)
        .put("end", endImage ?: JSONObject.NULL)
        .put("refs", JSONArray(referenceImages))
        .put("refVideos", JSONArray(referenceVideos))
        .put("lib", JSONArray(library))
        .toString()

    companion object {
        fun of(json: String): JobParams {
            val o = try { JSONObject(json) } catch (_: Exception) { JSONObject() }
            fun text(key: String): String? = if (o.has(key) && !o.isNull(key)) o.optString(key).takeIf { it.isNotBlank() } else null
            fun int(key: String): Int? = if (o.has(key) && !o.isNull(key)) o.optInt(key) else null
            val refs = o.optJSONArray("refs")
            val refVideos = o.optJSONArray("refVideos")
            fun paths(array: JSONArray?): List<String> = buildList { for (i in 0 until (array?.length() ?: 0)) array!!.optString(i).let { if (it.isNotBlank()) add(it) } }
            return JobParams(
                prompt = o.optString("prompt"),
                negative = text("negative"),
                durationSec = int("duration"),
                resolution = text("resolution"),
                aspectRatio = text("aspect"),
                fps = int("fps"),
                seed = if (o.has("seed") && !o.isNull("seed")) o.optLong("seed") else null,
                generateAudio = if (o.has("audio") && !o.isNull("audio")) o.optBoolean("audio") else null,
                startImage = text("start"),
                endImage = text("end"),
                referenceImages = paths(refs),
                referenceVideos = paths(refVideos),
                library = paths(o.optJSONArray("lib")),
            )
        }
    }
}

/** The outcome of one pass: done, or worth another pass after a wait. */
sealed interface Step {
    data object Finished : Step
    data class Wait(val seconds: Long) : Step
    data class Retry(val seconds: Long, val reason: String) : Step
}

/**
 * One generation's life: create the task, poll it, fetch the mp4, read its
 * thumbnail and length. Every step is written to the row as it happens, so
 * a phone that sleeps or an app that is killed picks up where it was.
 */
class JobEngine(
    private val jobs: JobStore,
    private val providers: ProviderStore,
    private val http: Http,
    private val files: FileStore,
    private val pollSeconds: () -> Int,
    private val onFinished: (JobEntity) -> Unit = {},
    private val probe: (File) -> MediaInfo = ::androidMediaInfo,
    private val thumbnail: (File, File) -> Boolean = ::androidThumbnail,
) {

    suspend fun step(jobId: String, mayDownload: Boolean = true): Step {
        val job = jobs.byId(jobId) ?: return Step.Finished
        if (job.status in setOf(JobStatus.COMPLETED.name, JobStatus.FAILED.name, JobStatus.CANCELLED.name) && !(job.status == JobStatus.COMPLETED.name && job.localPath == null && job.taskId != null)) {
            return Step.Finished
        }
        if (job.cancelRequested) return finish(job, JobStatus.CANCELLED, error = null)
        val (entity, key) = providers.withKey(job.providerId) ?: return finish(job, JobStatus.FAILED, error = "Provider dihapus atau key tidak bisa dibuka.")
        val provider = entity.toProvider(key)
        val adapter = VideoAdapters.forProvider(http, provider)
        val params = JobParams.of(job.params)
        val adapterRequests: VideoRequest = VideoRequest(
            model = job.modelId,
            prompt = params.prompt,
            negative = params.negative,
            durationSec = params.durationSec,
            resolution = params.resolution,
            aspectRatio = params.aspectRatio,
            fps = params.fps,
            seed = params.seed,
            generateAudio = params.generateAudio,
            startImage = params.startImage?.let { File(it).takeIf(File::isFile)?.readBytes() },
            endImage = params.endImage?.let { File(it).takeIf(File::isFile)?.readBytes() },
            referenceImages = params.referenceImages.mapNotNull { File(it).takeIf(File::isFile)?.readBytes() },
            referenceVideos = params.referenceVideos.mapNotNull { File(it).takeIf(File::isFile)?.readBytes() },
        )
        val state = try {
            val taskId = job.taskId
            if (taskId == null) {
                adapter.create(provider, key, adapterRequests)
            } else {
                adapter.status(provider, key, taskId)
            }
        } catch (error: ApiException) {
            val reason = error.error.friendly
            if (error.error.retryable && (job.createdAt + MAX_AGE_MS) > System.currentTimeMillis()) {
                jobs.put(job.copy(error = reason, updatedAt = now()))
                return Step.Retry(error.error.retryAfterSec ?: 15, reason)
            }
            return finish(job, JobStatus.FAILED, error = reason)
        } catch (error: Exception) {
            jobs.put(job.copy(error = error.reason(), updatedAt = now()))
            return Step.Retry(15, error.reason())
        }
        var current = job.copy(taskId = state.taskId.ifBlank { job.taskId }, updatedAt = now(), error = state.error)
        if (current.status == JobStatus.PENDING.name && state.status != JobStatus.PENDING) current = current.copy(status = state.status.name, progress = state.progress)
        else current = current.copy(progress = state.progress ?: current.progress)
        if (state.resultUrl != null) current = current.copy(remoteUrl = state.resultUrl)
        when (state.status) {
            JobStatus.FAILED -> return finish(current, JobStatus.FAILED, error = state.error ?: "Task gagal di provider.")
            JobStatus.CANCELLED -> return finish(current, JobStatus.CANCELLED, error = null)
            JobStatus.COMPLETED -> {
                if (current.localPath != null && File(current.localPath).isFile) return finish(current, JobStatus.COMPLETED, error = null, notify = false)
                if (!mayDownload) {
                    jobs.put(current.copy(status = JobStatus.DOWNLOADING.name, progress = null))
                    return Step.Retry(60, "Menunggu Wi-Fi")
                }
                jobs.put(current.copy(status = JobStatus.DOWNLOADING.name, progress = 0, error = null))
                val target = files.video(jobId)
                val part = files.part(jobId)
                var lastBytes = 0L
                try {
                    part.outputStream().use { out ->
                        adapter.download(provider, key, current.taskId!!, out) { percent ->
                            // Kept in memory only for the screen; the row is written once the file is in place.
                            if (percent >= 0) downloads[jobId] = percent.toInt()
                            lastBytes = percent
                        }
                    }
                    downloads.remove(jobId)
                    if (target.exists()) target.delete()
                    if (!part.renameTo(target)) throw java.io.IOException("Tidak bisa menyimpan video")
                } catch (error: ApiException) {
                    part.delete()
                    jobs.put(current.copy(status = JobStatus.PROCESSING.name, progress = 100))
                    if (error.error.retryable) return Step.Retry(error.error.retryAfterSec ?: 20, error.error.friendly)
                    return finish(current, JobStatus.FAILED, error = "Unduhan gagal: ${error.error.friendly}")
                } catch (error: Exception) {
                    part.delete()
                    jobs.put(current.copy(status = JobStatus.PROCESSING.name, progress = 100))
                    return Step.Retry(20, "Unduhan terputus: ${error.reason()}")
                }
                val info = probe(target)
                val thumb = files.thumb(jobId)
                if (!thumbnail(target, thumb)) thumb.delete()
                return finish(
                    current.copy(
                        localPath = target.absolutePath,
                        thumbPath = thumb.takeIf { it.isFile }?.absolutePath,
                        sizeBytes = target.length(),
                        durationSec = info.durationSec ?: params.durationSec,
                    ),
                    JobStatus.COMPLETED,
                    error = null,
                )
            }
            else -> {
                jobs.put(current)
                if (current.createdAt + MAX_AGE_MS < System.currentTimeMillis()) return finish(current, JobStatus.FAILED, error = "Waktu tunggu habis.")
                return Step.Wait(pollSeconds().toLong())
            }
        }
    }

    /** Download percentage per job, for the screen only. */
    val downloads = java.util.concurrent.ConcurrentHashMap<String, Int>()

    private suspend fun finish(job: JobEntity, status: JobStatus, error: String?, notify: Boolean = true): Step {
        val done = job.copy(status = status.name, error = error, updatedAt = now(), finishedAt = now(), progress = if (status == JobStatus.COMPLETED) 100 else job.progress)
        jobs.put(done)
        // Inputs are kept after a failure so "Coba lagi" can send them again.
        if (status != JobStatus.FAILED) files.cleanInputs(job.id)
        if (notify) onFinished(done)
        return Step.Finished
    }

    private fun now() = System.currentTimeMillis()

    companion object {
        /** A task older than this is not worth waiting for. */
        const val MAX_AGE_MS = 6L * 60 * 60 * 1000
    }
}

/** Reads length and thumbnail with MediaMetadataRetriever; best effort, never throws. */
internal fun androidMediaInfo(file: File): MediaInfo = MediaInfo(VideoMeta.probe(file).durationSec)

internal fun androidThumbnail(file: File, target: File): Boolean = VideoMeta.thumbnail(file, target)
