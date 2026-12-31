package app.bdstudios.videogenerator.net

import app.bdstudios.videogenerator.security.SecretKey
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject

/**
 * Every call to a provider. The key travels in the Authorization header
 * only; there is deliberately no logging interceptor, and errors carry the
 * provider's own message, never the request.
 */
class Http(val client: OkHttpClient = defaultClient()) {

    suspend fun json(
        provider: Provider,
        key: SecretKey,
        method: String,
        path: String,
        body: JSONObject? = null,
        query: Map<String, String> = emptyMap(),
        idempotent: Boolean = false,
    ): JSONObject = withContext(Dispatchers.IO) {
        val text = text(provider, key, method, path, body, query, idempotent).first
        try {
            JSONObject(text)
        } catch (_: Exception) {
            throw ApiException(ApiError(ApiError.Kind.UNKNOWN, 200, message = "Jawaban bukan JSON: ${text.take(120)}"))
        }
    }

    /** Status code and body as text; non-2xx answers become [ApiException]. */
    suspend fun text(
        provider: Provider,
        key: SecretKey,
        method: String,
        path: String,
        body: JSONObject? = null,
        query: Map<String, String> = emptyMap(),
        idempotent: Boolean = false,
    ): Pair<String, Int> = withContext(Dispatchers.IO) {
        val builder = request(provider, key, method, path, body, query, idempotent)
        val response = try {
            client.newCall(builder.build()).execute()
        } catch (error: IOException) {
            throw ApiException(ApiError.network(error))
        }
        response.use { read(it) }
    }

    /** A raw octet-stream PUT (media upload); the answer is JSON. */
    suspend fun putBytes(provider: Provider, key: SecretKey, path: String, bytes: ByteArray, type: String = "application/octet-stream"): JSONObject =
        withContext(Dispatchers.IO) {
            val media = type.toMediaType()
            val request = request(provider, key, "PUT", path, null, emptyMap())
                .header("Content-Type", type)
                .put(bytes.toRequestBody(media))
                .build()
            val response = try {
                client.newCall(request).execute()
            } catch (error: IOException) {
                throw ApiException(ApiError.network(error))
            }
            val text = response.use { read(it) }.first
            try {
                JSONObject(text)
            } catch (_: Exception) {
                throw ApiException(ApiError(ApiError.Kind.UNKNOWN, 200, message = "Jawaban bukan JSON: ${text.take(120)}"))
            }
        }

    /** The body stream of a 2xx answer; the caller closes it. */
    suspend fun stream(provider: Provider, key: SecretKey, path: String, query: Map<String, String> = emptyMap()): Response =
        withContext(Dispatchers.IO) {
            val request = request(provider, key, "GET", path, null, query).build()
            val response = try {
                client.newCall(request).execute()
            } catch (error: IOException) {
                throw ApiException(ApiError.network(error))
            }
            if (!response.isSuccessful) {
                val error = response.use {
                    val seconds = it.header("Retry-After")?.toLongOrNull()
                    ApiError.from(it.code, it.body?.string()?.take(4000).orEmpty(), seconds)
                }
                throw ApiException(error)
            }
            response
        }

    private fun read(response: Response): Pair<String, Int> {
        val text = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            val seconds = response.header("Retry-After")?.toLongOrNull()
            throw ApiException(ApiError.from(response.code, text.take(4000), seconds))
        }
        return text to response.code
    }

    fun request(
        provider: Provider,
        key: SecretKey,
        method: String,
        path: String,
        body: JSONObject?,
        query: Map<String, String>,
        idempotent: Boolean = false,
    ): Request.Builder {
        val url = okhttp3.HttpUrl.Builder().let { base ->
            val root = provider.root.toHttpUrl()
            base.scheme(root.scheme).host(root.host).port(root.port)
            val segments = root.pathSegments.filter { it.isNotEmpty() } + path.split('/').filter { it.isNotEmpty() }
            segments.forEach { base.addPathSegment(it) }
            query.forEach { (name, value) -> base.addQueryParameter(name, value) }
            base.build()
        }
        val builder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${key.reveal()}")
            .header("X-Title", "BD Video Generator")
            .header("Accept", "application/json")
        if (method != "GET") builder.header("Content-Type", "application/json")
        if (idempotent) builder.header("Idempotency-Key", UUID.randomUUID().toString())
        return when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post((body ?: JSONObject()).toString().toRequestBody(JSON))
            "DELETE" -> builder.delete((body ?: JSONObject()).toString().toRequestBody(JSON))
            else -> builder.method(method, (body ?: JSONObject()).toString().toRequestBody(JSON))
        }
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
