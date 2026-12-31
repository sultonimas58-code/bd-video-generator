package app.bdstudios.videogenerator.video

import app.bdstudios.videogenerator.net.ApiException
import app.bdstudios.videogenerator.net.Http
import app.bdstudios.videogenerator.net.Provider
import app.bdstudios.videogenerator.security.SecretKey
import java.io.OutputStream
import org.json.JSONArray
import org.json.JSONObject

/** Where a job stands. */
enum class JobStatus {
    PENDING, PROCESSING, DOWNLOADING, COMPLETED, FAILED, CANCELLED;

    val terminal get() = this == COMPLETED || this == FAILED || this == CANCELLED

    companion object {
        /** Maps a provider's own word for a state. Unknown words stay PENDING until something changes. */
        fun of(raw: String?): JobStatus = when (raw?.trim()?.lowercase()?.replace('-', '_')) {
            null, "", "queued", "pending", "submitted", "created", "waiting" -> PENDING
            "processing", "in_progress", "running", "generating", "rendering", "started" -> PROCESSING
            "completed", "complete", "succeeded", "success", "done", "finished" -> COMPLETED
            "failed", "error", "failure" -> FAILED
            "cancelled", "canceled", "cancelling" -> CANCELLED
            else -> PENDING
        }
    }
}

/** Everything the person asked for. Only fields the model supports are set. */
data class VideoRequest(
    val model: String,
    val prompt: String,
    val negative: String? = null,
    val durationSec: Int? = null,
    val resolution: String? = null,
    val aspectRatio: String? = null,
    val fps: Int? = null,
    val seed: Long? = null,
    val generateAudio: Boolean? = null,
    val startImage: ByteArray? = null,
    val endImage: ByteArray? = null,
    val referenceImages: List<ByteArray> = emptyList(),
    val referenceVideos: List<ByteArray> = emptyList(),
) {
    override fun equals(other: Any?) = this === other
    override fun hashCode() = System.identityHashCode(this)
}

/** A provider's view of one task. */
data class TaskState(
    val taskId: String,
    val status: JobStatus,
    val progress: Int? = null,
    val error: String? = null,
    val resultUrl: String? = null,
)

/** One kind of provider's video API: create, poll, fetch, cancel. */
interface VideoAdapter {
    suspend fun create(provider: Provider, key: SecretKey, request: VideoRequest): TaskState
    suspend fun status(provider: Provider, key: SecretKey, taskId: String): TaskState
    suspend fun download(provider: Provider, key: SecretKey, taskId: String, out: OutputStream, onProgress: (Long) -> Unit): Long
    suspend fun cancel(provider: Provider, key: SecretKey, taskId: String): Boolean
}

object VideoAdapters {
    /**
     * The task API (`POST /videos`, poll `GET /videos/{id}`, `GET /videos/{id}/content`)
     * is the shape most gateways expose, so every provider uses it; which web the key
     * came from does not change it.
     */
    fun forProvider(http: Http, provider: Provider): VideoAdapter = MorteraVideoAdapter(http)

    /** Inline images are sent as data URLs, which Mortera Cloud accepts for start_image and reference_images. */
    fun dataUrl(bytes: ByteArray, type: String = "image/jpeg") = "data:$type;base64," + java.util.Base64.getEncoder().encodeToString(bytes)
}

/**
 * Mortera Cloud's video task API, as documented:
 * `POST /v1/videos` {model, prompt, duration|seconds, aspect_ratio, resolution,
 * size, width, height, fps, seed, generate_audio, start_image{url},
 * end_image{url}, reference_images[{url}]} → {id, status}; `GET /v1/videos/{id}`
 * → {status: queued|processing|completed|failed}; `GET /v1/videos/{id}/content`
 * streams the mp4. Only the fields the request carries are sent.
 */
class MorteraVideoAdapter(private val http: Http) : VideoAdapter {

    override suspend fun create(provider: Provider, key: SecretKey, request: VideoRequest): TaskState {
        val body = JSONObject().put("model", request.model).put("prompt", request.prompt)
        request.durationSec?.let { body.put("duration", it) }
        request.resolution?.let { body.put("resolution", it) }
        request.aspectRatio?.let { body.put("aspect_ratio", it) }
        request.fps?.let { body.put("fps", it) }
        request.seed?.let { body.put("seed", it) }
        request.generateAudio?.let { body.put("generate_audio", it) }
        request.negative?.takeIf { it.isNotBlank() }?.let { body.put("negative_prompt", it) }
        request.startImage?.let { body.put("start_image", JSONObject().put("url", VideoAdapters.dataUrl(it))) }
        request.endImage?.let { body.put("end_image", JSONObject().put("url", VideoAdapters.dataUrl(it))) }
        if (request.referenceImages.isNotEmpty()) {
            body.put("reference_images", JSONArray().apply {
                request.referenceImages.take(30).forEach { put(JSONObject().put("url", VideoAdapters.dataUrl(it))) }
            })
        }
        if (request.referenceVideos.isNotEmpty()) {
            body.put("reference_videos", JSONArray().apply {
                request.referenceVideos.take(3).forEach { put(JSONObject().put("url", VideoAdapters.dataUrl(it, "video/mp4"))) }
            })
        }
        val answer = http.json(provider, key, "POST", "/videos", body, idempotent = true)
        return parse(answer)
    }

    override suspend fun status(provider: Provider, key: SecretKey, taskId: String): TaskState =
        parse(http.json(provider, key, "GET", "/videos/$taskId").also { it.putOpt("id", it.optString("id").ifBlank { taskId }) })

    override suspend fun download(provider: Provider, key: SecretKey, taskId: String, out: OutputStream, onProgress: (Long) -> Unit): Long {
        http.stream(provider, key, "/videos/$taskId/content").use { response ->
            val expected = response.body?.contentLength() ?: -1
            response.body?.byteStream()?.use { input ->
                val buffer = ByteArray(1 shl 16)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    total += read
                    if (total % (1 shl 20) < buffer.size) onProgress(if (expected > 0) total * 100 / expected else -1)
                }
                return total
            }
        }
        return 0
    }

    /** Mortera Cloud documents no cancel route for video tasks; an abandoned task's reserve is released within two hours. */
    override suspend fun cancel(provider: Provider, key: SecretKey, taskId: String) = false

    fun parse(answer: JSONObject): TaskState {
        val status = JobStatus.of(answer.optString("status", answer.optString("state")))
        val progress = progressOf(answer)
        val url = listOf("url", "video_url", "result_url", "content_url", "output_url")
            .firstNotNullOfOrNull { key -> answer.optString(key).takeIf { it.startsWith("https://") } }
            ?: answer.optJSONArray("output")?.let { array ->
                (0 until array.length()).firstNotNullOfOrNull { i -> array.optJSONObject(i)?.optString("url")?.takeIf { it.startsWith("https://") } }
            }
        val error = answer.optString("error").takeIf { it.isNotBlank() && it != "null" }
            ?: answer.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        return TaskState(
            taskId = answer.optString("id").ifBlank { answer.optString("task_id") },
            status = if (status == JobStatus.COMPLETED && error != null) JobStatus.FAILED else status,
            progress = progress,
            error = error,
            resultUrl = url,
        )
    }

    private fun progressOf(answer: JSONObject): Int? {
        for (key in listOf("progress", "percent", "progress_percent", "percentage")) {
            if (answer.has(key) && !answer.isNull(key)) {
                val raw = answer.optDouble(key, -1.0)
                if (raw >= 0) return (if (raw <= 1.0 && answer.opt(key) !is Int) raw * 100 else raw).toInt().coerceIn(0, 100)
                if (answer.opt(key) is Number) return (answer.optInt(key)).coerceIn(0, 100)
            }
        }
        return null
    }
}

/** Wraps a provider error into a one-line reason for the history row. */
fun Throwable.reason(): String = when (this) {
    is ApiException -> error.friendly
    else -> message ?: javaClass.simpleName
}
