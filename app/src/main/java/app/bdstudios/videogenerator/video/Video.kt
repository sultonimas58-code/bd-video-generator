package app.bdstudios.videogenerator.video

import app.bdstudios.videogenerator.net.AdapterKind
import app.bdstudios.videogenerator.net.ApiError
import app.bdstudios.videogenerator.net.ApiException
import app.bdstudios.videogenerator.net.Http
import app.bdstudios.videogenerator.net.Provider
import app.bdstudios.videogenerator.security.SecretKey
import java.io.OutputStream
import okhttp3.HttpUrl.Companion.toHttpUrl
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
    fun forProvider(http: Http, provider: Provider): VideoAdapter = when (provider.resolved) {
        AdapterKind.OPENPIX -> OpenPixVideoAdapter(http)
        else -> MorteraVideoAdapter(http)
    }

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
        val answer = try {
            http.json(provider, key, "POST", "/videos", body, idempotent = true)
        } catch (error: ApiException) {
            val first = request.referenceImages.firstOrNull()
            if (request.startImage == null && first != null && (error.error.http == 400 || error.error.http == 422 || error.error.kind == ApiError.Kind.INVALID)) {
                // Gateways that only take an opening frame: retry once with the first reference as start_image.
                body.put("start_image", JSONObject().put("url", VideoAdapters.dataUrl(first)))
                return parse(http.json(provider, key, "POST", "/videos", body, idempotent = true))
            }
            throw error
        }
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

/**
 * The unified video API of openpix.cc gateways. Media must be HTTPS URLs the
 * server can read, so images and videos are uploaded first:
 * `POST /v1/video-uploads {sha256, bytes, mime}` then resumable
 * `PUT /v1/video-uploads/{id}/{offset}` (octet-stream) until it answers `url`.
 * The job goes in through `POST /v1/videos/requests/{request_id}`
 * {model, prompt, duration, resolution, aspect_ratio, generate_audio,
 * media[{role, url}]}, then the receipt is polled until it names `remote_id`;
 * `GET /v1/videos/{id}` reports queued|in_progress|completed|failed and
 * `GET /v1/videos/{id}/content` streams the mp4. Task ids of receipts are
 * kept as "req:<uuid>" so a create that was interrupted is resumed by
 * polling the receipt, never by creating twice.
 */
class OpenPixVideoAdapter(private val http: Http) : VideoAdapter {

    private val uploaded = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val plain = http.client.newBuilder().followRedirects(false).followSslRedirects(false).build()

    /** How images are mapped for one model. */
    private enum class Mode { REFERENCES, FIRST, FIRST_LAST }

    override suspend fun create(provider: Provider, key: SecretKey, request: VideoRequest): TaskState {
        val mode = if (request in forcedFirstFrame) Mode.FIRST else frameMode(provider, key, request)
        val media = JSONArray()
        suspend fun add(role: String, bytes: ByteArray, fallback: String) {
            media.put(JSONObject().put("role", role).put("url", upload(provider, key, bytes, sniff(bytes, fallback))))
        }
        request.startImage?.let { add("first_frame", it, "image/jpeg") }
        val images = request.referenceImages.take(10)
        when (mode) {
            // The model only takes an opening (and maybe a closing) frame: extra references are dropped, not sent as reference_image.
            Mode.FIRST, Mode.FIRST_LAST -> {
                if (request.startImage == null) images.firstOrNull()?.let { add("first_frame", it, "image/jpeg") }
                if (mode == Mode.FIRST_LAST && request.endImage == null) images.getOrNull(1)?.let { add("last_frame", it, "image/jpeg") }
            }
            Mode.REFERENCES -> images.forEach { add("reference_image", it, "image/jpeg") }
        }
        request.endImage?.let { if (mode != Mode.FIRST) add("last_frame", it, "image/jpeg") }
        request.referenceVideos.take(3).forEach { add("reference_video", it, "video/mp4") }
        val body = JSONObject().put("model", request.model).put("prompt", request.prompt)
        request.durationSec?.let { body.put("duration", it) }
        request.resolution?.let { body.put("resolution", it) }
        request.aspectRatio?.let { body.put("aspect_ratio", it) }
        request.generateAudio?.let { body.put("generate_audio", it) }
        if (media.length() > 0) body.put("media", media)
        val requestId = java.util.UUID.randomUUID().toString()
        val receipt = try {
            http.json(provider, key, "POST", "/videos/requests/$requestId", body)
        } catch (error: ApiException) {
            if (mode == Mode.REFERENCES && refusedReferences(error.error.message) && images.isNotEmpty()) {
                forcedFirstFrame.add(request)
                return create(provider, key, request)
            }
            throw error
        }
        val state = receiptState(requestId, receipt)
        if (mode == Mode.REFERENCES && state.status == JobStatus.FAILED && images.isNotEmpty() && refusedReferences(state.error.orEmpty())) {
            forcedFirstFrame.add(request)
            return create(provider, key, request)
        }
        return state
    }

    private fun refusedReferences(text: String): Boolean =
        ("reference_image" in text || "参考图" in text || "first_frame" in text || "首帧" in text) &&
            (text.contains("instead", true) || text.contains("unsupported", true) || text.contains("不支持", true) || "first_frame" in text || "首帧" in text)

    /** Reads the model's capability table: does it take references, an opening frame only, or opening and closing frames. */
    private suspend fun frameMode(provider: Provider, key: SecretKey, request: VideoRequest): Mode {
        if (request.startImage != null) return Mode.REFERENCES
        if (request.referenceImages.isEmpty()) return Mode.REFERENCES
        val table = runCatching { http.json(provider, key, "GET", "/videos/models") }.getOrNull() ?: return Mode.REFERENCES
        val list = table.optJSONArray("data") ?: return Mode.REFERENCES
        val entry = (0 until list.length()).mapNotNull { list.optJSONObject(it) }.firstOrNull { it.optString("id") == request.model } ?: return Mode.REFERENCES
        val media = entry.optJSONObject("media") ?: return Mode.REFERENCES
        val needsFrame = entry.optJSONArray("needs")?.let { a -> (0 until a.length()).any { a.optString(it) == "first_frame" } } == true
        val refsOn = media.optBoolean("reference_image") || media.optJSONObject("reference_image") != null
        if (refsOn && !needsFrame) return Mode.REFERENCES
        return if (media.optBoolean("last_frame")) Mode.FIRST_LAST else Mode.FIRST
    }

    private val forcedFirstFrame: MutableSet<VideoRequest> = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap())

    override suspend fun status(provider: Provider, key: SecretKey, taskId: String): TaskState {
        if (taskId.startsWith("req:")) {
            val id = taskId.removePrefix("req:")
            return receiptState(id, http.json(provider, key, "GET", "/videos/requests/$id"))
        }
        val answer = http.json(provider, key, "GET", "/videos/$taskId")
        val status = JobStatus.of(answer.optString("status", answer.optString("state")))
        val progress = answer.optInt("progress", -1).takeIf { it in 0..100 }
        val error = answer.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() && it != "null" }
            ?: answer.optString("failure_reason").takeIf { it.isNotBlank() }
        return TaskState(taskId, if (error != null && status != JobStatus.COMPLETED) JobStatus.FAILED else status, progress, error)
    }

    private fun receiptState(requestId: String, receipt: JSONObject): TaskState {
        val remote = receipt.optString("remote_id").ifBlank { receipt.optString("task_id") }
        val state = receipt.optString("state").lowercase()
        val error = receipt.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
            ?: receipt.optString("error_code").takeIf { it.isNotBlank() }?.let { code ->
                receipt.optString("message").takeIf { it.isNotBlank() }?.let { "$code: $it" } ?: code
            }
        return when {
            state == "rejected" -> TaskState("req:$requestId", JobStatus.FAILED, error = error ?: "Ditolak provider")
            remote.isNotBlank() -> TaskState(remote, JobStatus.PENDING)
            else -> TaskState("req:$requestId", JobStatus.PENDING, error = error)
        }
    }

    override suspend fun download(provider: Provider, key: SecretKey, taskId: String, out: OutputStream, onProgress: (Long) -> Unit): Long {
        val host = try { java.net.URI(provider.root).host } catch (_: Exception) { null }
        var url = provider.root.trimEnd('/') + "/videos/$taskId/content"
        repeat(6) {
            val builder = okhttp3.Request.Builder().url(url).header("X-Title", "BD Video Generator")
            val same = try { url.toHttpUrl().host == host } catch (_: Exception) { false }
            if (same) builder.header("Authorization", "Bearer ${key.reveal()}")
            val response = plain.newCall(builder.build()).execute()
            val location = if (response.isRedirect) response.header("Location") else null
            if (location != null) {
                response.close()
                url = url.toHttpUrl().resolve(location)?.toString() ?: location
                return@repeat
            }
            response.use {
                if (!it.isSuccessful) throw ApiException(ApiError.from(it.code, it.body?.string()?.take(4000).orEmpty()))
                val expected = it.body?.contentLength() ?: -1
                it.body?.byteStream()?.use { input ->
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
        throw ApiException(ApiError(ApiError.Kind.NETWORK, 0, message = "Terlalu banyak pengalihan unduhan"))
    }

    override suspend fun cancel(provider: Provider, key: SecretKey, taskId: String) = false

    private suspend fun upload(provider: Provider, key: SecretKey, bytes: ByteArray, mime: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        uploaded[digest]?.let { return it }
        val ticket = http.json(provider, key, "POST", "/video-uploads",
            JSONObject().put("sha256", digest).put("bytes", bytes.size.toLong()).put("mime", mime))
        val id = ticket.optString("id").ifBlank { throw ApiException(ApiError(ApiError.Kind.UNKNOWN, 200, message = "Upload referensi ditolak")) }
        val chunk = ticket.optLong("chunk_bytes", 8L shl 20).coerceIn(64L shl 10, 8L shl 20)
        var offset = ticket.optLong("offset", 0L).coerceIn(0L, bytes.size.toLong())
        var url = ticket.optString("url").takeIf { it.startsWith("https://") }
        var tries = 0
        while (url == null && offset < bytes.size && tries++ < 200) {
            val end = minOf(bytes.size.toLong(), offset + chunk).toInt()
            val answer = http.putBytes(provider, key, "/video-uploads/$id/$offset", bytes.copyOfRange(offset.toInt(), end))
            url = answer.optString("url").takeIf { it.startsWith("https://") }
            val next = answer.optLong("offset", -1L)
            if (next <= offset) break
            offset = next
        }
        url = url ?: ticket.optString("url").takeIf { it.startsWith("https://") }
            ?: throw ApiException(ApiError(ApiError.Kind.UNKNOWN, 200, message = "Upload referensi tidak selesai"))
        uploaded[digest] = url
        return url
    }

    private fun sniff(bytes: ByteArray, fallback: String): String = when {
        bytes.size > 12 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() -> "image/png"
        bytes.size > 12 && bytes[0] == 'R'.code.toByte() && bytes[8] == 'W'.code.toByte() -> "image/webp"
        bytes.size > 12 && bytes[4] == 'f'.code.toByte() && bytes[8].toInt() != 0 -> "video/mp4"
        else -> fallback
    }
}

/** Wraps a provider error into a one-line reason for the history row. */
fun Throwable.reason(): String = when (this) {
    is ApiException -> error.friendly
    else -> message ?: javaClass.simpleName
}
