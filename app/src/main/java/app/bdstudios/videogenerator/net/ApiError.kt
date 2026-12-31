package app.bdstudios.videogenerator.net

import org.json.JSONObject

/**
 * What went wrong, in the provider's own words where it gave any.
 *
 * Both error shapes the Mortera Cloud gateway documents are read: the
 * OpenAI one (`error.message/type/code/isRetryable`) and the Anthropic one
 * (`type: "error"`, `error.type/message`). Nothing here ever contains the key.
 */
data class ApiError(
    val kind: Kind,
    val http: Int = 0,
    val code: String? = null,
    val message: String,
    val retryable: Boolean = false,
    val retryAfterSec: Long? = null,
) {
    enum class Kind { NETWORK, TIMEOUT, AUTH, FORBIDDEN, NOT_FOUND, RATE_LIMIT, QUOTA, INVALID, SERVER, UNAVAILABLE, UNKNOWN }

    /** A short, user-facing line: the provider's message, or what the status means. */
    val friendly: String
        get() = when (kind) {
            Kind.NETWORK -> "Tidak bisa menghubungi provider. Periksa internet dan URL."
            Kind.TIMEOUT -> "Provider tidak menjawab tepat waktu."
            Kind.AUTH -> "API Key ditolak (401). Periksa key-nya."
            Kind.FORBIDDEN -> message.ifBlank { "Akses ditolak (403)." }
            Kind.NOT_FOUND -> message.ifBlank { "Tidak ditemukan (404)." }
            Kind.RATE_LIMIT -> message.ifBlank { "Terlalu banyak permintaan. Coba lagi nanti." }
            Kind.QUOTA -> message.ifBlank { "Saldo tidak cukup." }
            Kind.INVALID -> message.ifBlank { "Permintaan ditolak (400)." }
            Kind.SERVER -> message.ifBlank { "Provider sedang bermasalah ($http)." }
            Kind.UNAVAILABLE -> message.ifBlank { "Model sedang tidak tersedia." }
            Kind.UNKNOWN -> message.ifBlank { "Gagal ($http)." }
        }

    companion object {
        fun network(error: Throwable): ApiError {
            val timeout = error is java.net.SocketTimeoutException ||
                (error.cause is java.net.SocketTimeoutException)
            return ApiError(
                if (timeout) Kind.TIMEOUT else Kind.NETWORK,
                message = (error.message ?: error.javaClass.simpleName).take(200),
            )
        }

        /** Reads an error body; `text` is what the server sent, which may be empty or HTML. */
        fun from(http: Int, text: String, retryAfterSec: Long? = null): ApiError {
            var code: String? = null
            var message = ""
            var retryable: Boolean? = null
            try {
                val body = JSONObject(text)
                val error = body.optJSONObject("error")
                if (error != null) {
                    message = error.optString("message", "")
                    code = error.optString("code", "").ifBlank { error.optString("type", "") }.ifBlank { null }
                    if (error.has("isRetryable")) retryable = error.optBoolean("isRetryable")
                } else {
                    code = body.optString("error_code", "").ifBlank { null }
                    // Some gateways answer {"message": "..."} or {"detail": "..."} instead.
                    message = body.optString("message", "").ifBlank { body.optString("detail", "") }
                    code = body.optString("code", "").ifBlank { null }
                }
            } catch (_: Exception) {
                message = text.trim().take(200).let { if (it.startsWith("<")) "" else it }
            }
            val kind = when {
                code == "insufficient_quota" || code == "spend_cap_reached" -> Kind.QUOTA
                code == "model_unavailable" -> Kind.UNAVAILABLE
                code == "rate_limited" || code == "mortera_cloud_rate_limited" -> Kind.RATE_LIMIT
                http == 401 -> Kind.AUTH
                http == 402 -> Kind.QUOTA
                http == 403 -> Kind.FORBIDDEN
                http == 404 -> Kind.NOT_FOUND
                http == 408 -> Kind.TIMEOUT
                http == 429 -> Kind.RATE_LIMIT
                http in 500..599 -> if (http == 503 || http == 529) Kind.UNAVAILABLE else Kind.SERVER
                http in 400..499 -> Kind.INVALID
                else -> Kind.UNKNOWN
            }
            return ApiError(kind, http, code, message, retryable ?: (kind == Kind.SERVER || kind == Kind.UNAVAILABLE || kind == Kind.RATE_LIMIT), retryAfterSec)
        }
    }
}

class ApiException(val error: ApiError) : Exception(error.friendly)
