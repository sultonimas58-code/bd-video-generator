package app.bdstudios.videogenerator.net

import app.bdstudios.videogenerator.data.ProviderEntity
import app.bdstudios.videogenerator.security.SecretKey
import java.net.URI

/** Which conversation an API speaks. AUTO is settled from the base URL. */
enum class AdapterKind(val key: String) {
    AUTO("auto"),
    MORTERA("mortera"),
    OPENPIX("openpix"),
    OPENAI("openai");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

/** A provider with its key opened for one request; [secret] may be null when the vault could not open it. */
data class Provider(
    val id: String,
    val name: String,
    val baseUrl: String,
    val adapter: AdapterKind,
    val keyHint: String,
    val secret: SecretKey?,
    val isActive: Boolean = false,
    val createdAt: Long = 0,
    val lastCheckAt: Long? = null,
    val lastCheckOk: Boolean? = null,
    val lastCheckNote: String? = null,
    val balanceText: String? = null,
    val modelsRefreshedAt: Long? = null,
    val modelCount: Int = 0,
) {
    /** The adapter that actually answers: AUTO resolved to what the URL looks like. */
    val resolved: AdapterKind get() = if (adapter == AdapterKind.AUTO) Endpoints.detect(baseUrl) else adapter

    /** The base URL with no trailing slash and, for gateways that serve under /v1, with /v1. */
    val root: String get() = Endpoints.root(baseUrl)
}

object Endpoints {
    /**
     * The API root: "https://mortera.cloud" and "https://mortera.cloud/" both
     * become "https://mortera.cloud/v1"; a URL that already names a path is
     * used as it is, minus the trailing slash.
     */
    fun root(baseUrl: String): String {
        val url = baseUrl.trim()
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return url.trimEnd('/')
        }
        val host = uri.host?.lowercase() ?: return url.trimEnd('/')
        val path = (uri.path ?: "").trimEnd('/')
        val base = "${uri.scheme}://$host${if (uri.port > 0) ":${uri.port}" else ""}"
        if (host == "openpix.cc" || host.endsWith(".openpix.cc")) {
            return if (path.isEmpty() || path == "/") "$base/v1" else "$base$path"
        }
        if (host == "mortera.cloud" || host.endsWith(".mortera.cloud")) {
            return if (path.isEmpty() || path == "/") "$base/v1" else "$base$path"
        }
        return "$base$path"
    }

    fun detect(baseUrl: String): AdapterKind {
        val host = try { URI(baseUrl.trim()).host?.lowercase() } catch (_: Exception) { null } ?: return AdapterKind.OPENAI
        return when {
            host == "openpix.cc" || host.endsWith(".openpix.cc") -> AdapterKind.OPENPIX
            host == "mortera.cloud" || host.endsWith(".mortera.cloud") -> AdapterKind.MORTERA
            else -> AdapterKind.OPENAI
        }
    }

    /** A URL is usable only when it is an absolute https address. */
    fun problem(baseUrl: String): String? {
        val uri = try { URI(baseUrl.trim()) } catch (_: Exception) { return "api_bad_url" }
        if (uri.scheme != "https") return "api_bad_url"
        if (uri.host.isNullOrBlank()) return "api_bad_url"
        return null
    }
}

fun ProviderEntity.toProvider(secret: SecretKey?): Provider = Provider(
    id = id,
    name = name,
    baseUrl = baseUrl,
    adapter = AdapterKind.of(adapter),
    keyHint = keyHint,
    secret = secret,
    isActive = isActive,
    createdAt = createdAt,
    lastCheckAt = lastCheckAt,
    lastCheckOk = lastCheckOk,
    lastCheckNote = lastCheckNote,
    balanceText = balanceText,
    modelsRefreshedAt = modelsRefreshedAt,
    modelCount = modelCount,
)
