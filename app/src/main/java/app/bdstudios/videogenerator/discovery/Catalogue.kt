package app.bdstudios.videogenerator.discovery

import app.bdstudios.videogenerator.net.AdapterKind
import app.bdstudios.videogenerator.net.ApiError
import app.bdstudios.videogenerator.net.ApiException
import app.bdstudios.videogenerator.net.Http
import app.bdstudios.videogenerator.net.Provider
import app.bdstudios.videogenerator.security.SecretKey
import org.json.JSONArray
import org.json.JSONObject

/** The answer to "Tes koneksi". */
data class CheckResult(val ok: Boolean, val note: String, val balance: String? = null)

/** A provider answered, but has no machine-readable catalogue. */
class CatalogueUnavailable(override val message: String) : Exception(message)

/** Model discovery for one kind of API. */
interface Catalogue {
    suspend fun models(provider: Provider, key: SecretKey): List<ModelInfo>
    suspend fun check(provider: Provider, key: SecretKey): CheckResult
}

object Catalogues {
    fun forProvider(http: Http, provider: Provider): Catalogue = when (provider.resolved) {
        AdapterKind.MORTERA -> MorteraCatalogue(http)
        AdapterKind.OPENPIX -> OpenPixCatalogue(http)
        else -> OpenAiCatalogue(http)
    }
}

/**
 * Reads `/v1/models` and says what each entry can do.
 *
 * Fields read from Mortera Cloud's documented catalogue entry: `id`,
 * `name`/`display_name`, `owned_by`, `architecture.input_modalities` and
 * `output_modalities`, `supported_parameters`, `capabilities`,
 * `pricing.price_per_1m_idr.{in,out,cache}`, and, on generation models,
 * `generation_spec` (walked by [GenerationSpec]) and unit pricing.
 * Anything else a provider adds is ignored rather than guessed at.
 */
object ModelMapper {

    fun fromMortera(providerId: String, model: JSONObject): ModelInfo? {
        val id = model.optString("id").ifBlank { return null }
        val arch = model.optJSONObject("architecture")
        val inputs = strings(arch?.optJSONArray("input_modalities"))
        val outputs = strings(arch?.optJSONArray("output_modalities"))
        val params = strings(model.optJSONArray("supported_parameters"))
        val caps = model.optJSONObject("capabilities") ?: JSONObject()
        val spec = GenerationSpec.fromModel(model)
        val category = categorize(id, inputs, outputs, spec)
        val features = mutableSetOf<Cap>()
        if (category == ModelCategory.VIDEO) {
            features += Cap.TEXT_TO_VIDEO
            if ("image" in inputs || spec.startImage) features += Cap.IMAGE_TO_VIDEO
            if (spec.startImage || "image" in inputs) features += Cap.START_IMAGE
            if (spec.endImage) features += Cap.END_IMAGE
            if (spec.referenceImages || "image" in inputs) features += Cap.REFERENCE_IMAGES
            if (spec.negativePrompt || params.any { it.contains("negative") }) features += Cap.NEGATIVE_PROMPT
            if (spec.durations.isNotEmpty() || spec.durationMax != null) features += Cap.DURATION
            if (spec.resolutions.isNotEmpty()) features += Cap.RESOLUTION
            if (spec.ratios.isNotEmpty()) features += Cap.ASPECT_RATIO
            if (spec.resolutions.any { 'x' in it }) features += Cap.SIZE
            if (spec.fpsMax != null) features += Cap.FPS
            if (spec.seed || "seed" in params) features += Cap.SEED
            if (spec.audio) features += Cap.AUDIO
        }
        if (caps.optBoolean("vision")) features += Cap.VISION
        if (caps.optBoolean("reasoning")) features += Cap.REASONING
        if (caps.optBoolean("tools") || "tools" in params) features += Cap.TOOLS
        val (priceText, tiers) = morteraPrice(model, spec, category)
        return ModelInfo(
            providerId = providerId,
            id = id,
            name = model.optString("display_name").ifBlank { model.optString("name").ifBlank { id } },
            owner = model.optString("owned_by").ifBlank { null },
            category = category,
            caps = features,
            inputs = inputs,
            outputs = outputs,
            parameters = params,
            durations = spec.durations,
            durationMin = spec.durationMin,
            durationMax = spec.durationMax,
            durationDefault = spec.durationDefault,
            resolutions = spec.resolutions,
            ratios = spec.ratios,
            fpsMax = spec.fpsMax,
            maxReferenceImages = spec.maxReferenceImages,
            priceText = priceText,
            priceTiers = tiers,
            specJson = GenerationSpec.specOf(model)?.toString(2).orEmpty(),
        )
    }

    /**
     * OpenAI's own `/models` entries carry an id and an owner; newer
     * gateways add `architecture`, `supported_parameters` and pricing in
     * other spellings (OpenRouter's `modality` and `pricing`, for one).
     * Only what is there is used; the id is the last resort for the kind.
     */
    fun fromOpenAi(providerId: String, model: JSONObject): ModelInfo? {
        val id = model.optString("id").ifBlank { return null }
        val arch = model.optJSONObject("architecture")
        var inputs = strings(arch?.optJSONArray("input_modalities"))
        var outputs = strings(arch?.optJSONArray("output_modalities"))
        if (inputs.isEmpty() && outputs.isEmpty()) {
            val modality = model.optString("modality").ifBlank { arch?.optString("modality").orEmpty() }
            if ("->" in modality) {
                val (from, to) = modality.split("->", limit = 2)
                inputs = from.split('+').map { it.trim() }.filter { it.isNotEmpty() }
                outputs = to.split('+').map { it.trim() }.filter { it.isNotEmpty() }
            }
        }
        val spec = GenerationSpec.fromModel(model)
        val category = categorize(id, inputs, outputs, spec)
        val features = mutableSetOf<Cap>()
        if (category == ModelCategory.VIDEO) {
            features += Cap.TEXT_TO_VIDEO
            if (spec.startImage || "image" in inputs) features += Cap.START_IMAGE
            if (spec.durations.isNotEmpty()) features += Cap.DURATION
            if (spec.resolutions.isNotEmpty()) features += Cap.RESOLUTION
            if (spec.ratios.isNotEmpty()) features += Cap.ASPECT_RATIO
            if (spec.seed) features += Cap.SEED
            if (spec.audio) features += Cap.AUDIO
        }
        val (priceText, tiers) = openPrice(model, spec)
        return ModelInfo(
            providerId = providerId,
            id = id,
            name = model.optString("name").ifBlank { id },
            owner = model.optString("owned_by").ifBlank { null },
            category = category,
            caps = features,
            inputs = inputs,
            outputs = outputs,
            parameters = strings(model.optJSONArray("supported_parameters")),
            durations = spec.durations,
            durationMin = spec.durationMin,
            durationMax = spec.durationMax,
            durationDefault = spec.durationDefault,
            resolutions = spec.resolutions,
            ratios = spec.ratios,
            fpsMax = spec.fpsMax,
            maxReferenceImages = spec.maxReferenceImages,
            priceText = priceText,
            priceTiers = tiers,
            specJson = (GenerationSpec.specOf(model) ?: model.optJSONObject("pricing"))?.toString(2).orEmpty(),
        )
    }

    private val VIDEO_HINTS = Regex("(^|[/_-])(veo|kling|sora|hailuo|wan[0-9]|minimax[-_]?video|seedance|runway|pika|luma|video|t2v|i2v|omni)", RegexOption.IGNORE_CASE)
    private val IMAGE_HINTS = Regex("(^|[/_-])(dall-?e|gpt-image|imagen|flux|sdxl|sd[0-9]|image|stable-diffusion|ideogram|midjourney)", RegexOption.IGNORE_CASE)
    private val TTS_HINTS = Regex("(^|[/_-])(tts|speech|voice)", RegexOption.IGNORE_CASE)
    private val STT_HINTS = Regex("(^|/|-)(whisper|transcribe|transcription|stt)", RegexOption.IGNORE_CASE)
    private val AUDIO_HINTS = Regex("(^|[/_-])(music|audio|suno)", RegexOption.IGNORE_CASE)

    /**
     * The bucket a model is shown under. Modalities the provider lists win;
     * a catalogue without them is read from the id's words, which is all an
     * OpenAI-style `/models` list usually gives.
     */
    fun categorize(id: String, inputs: List<String>, outputs: List<String>, spec: SpecFields = SpecFields()): ModelCategory {
        val out = outputs.toSet()
        val into = inputs.toSet()
        return when {
            out.any { it.equals("video", true) || it.equals("videos", true) || it.equals("movie", true) || it.equals("clip", true) } -> ModelCategory.VIDEO
            "image" in out && "text" in out -> ModelCategory.MULTIMODAL
            "image" in out -> ModelCategory.IMAGE
            "audio" in out && "text" !in out -> if ("text" in into || "input" in into) ModelCategory.TTS else ModelCategory.AUDIO
            "text" in out && "audio" in into -> ModelCategory.STT
            "text" in out && (into - "text").isNotEmpty() && "text" in into -> ModelCategory.MULTIMODAL
            "text" in out -> ModelCategory.TEXT
            out.isNotEmpty() -> ModelCategory.TEXT
            else -> when {
                !spec.isEmpty && spec.ratios.isNotEmpty() && spec.durations.isNotEmpty() -> ModelCategory.VIDEO
                STT_HINTS.containsMatchIn(id) -> ModelCategory.STT
                TTS_HINTS.containsMatchIn(id) -> ModelCategory.TTS
                VIDEO_HINTS.containsMatchIn(id) -> ModelCategory.VIDEO
                IMAGE_HINTS.containsMatchIn(id) -> ModelCategory.IMAGE
                AUDIO_HINTS.containsMatchIn(id) -> ModelCategory.AUDIO
                else -> ModelCategory.TEXT
            }
        }
    }

    private fun morteraPrice(model: JSONObject, spec: SpecFields, category: ModelCategory): Pair<String?, List<PriceTier>> {
        val pricing = model.optJSONObject("pricing")
        val perMillion = pricing?.optJSONObject("price_per_1m_idr")
        if (perMillion != null) {
            val input = perMillion.optDouble("in", 0.0)
            val output = perMillion.optDouble("out", 0.0)
            val cache = perMillion.optDouble("cache", 0.0)
            val text = if (Rupiah.isZero(input) && Rupiah.isZero(output) && Rupiah.isZero(cache)) "Gratis"
            else "In ${Rupiah.of(input)} · Out ${Rupiah.of(output)} / 1 jt token" + if (!Rupiah.isZero(cache)) " · Cache ${Rupiah.of(cache)}" else ""
            return text to emptyList()
        }
        if (spec.rates.isNotEmpty()) {
            val unit = spec.rateUnit ?: if (category == ModelCategory.VIDEO) "second" else "unit"
            val label = when (unit) {
                "second" -> "/dtk"
                "video" -> "/video"
                "image" -> "/gambar"
                "request" -> "/permintaan"
                "character" -> "/karakter"
                "minute" -> "/menit"
                else -> "/unit"
            }
            val text = spec.rates.take(4).joinToString(" · ") { rate -> (rate.tier?.let { "$it " } ?: "") + Rupiah.of(rate.amount) + label }
            return text to spec.rates
        }
        return null to emptyList()
    }

    private fun openPrice(model: JSONObject, spec: SpecFields): Pair<String?, List<PriceTier>> {
        val pricing = model.optJSONObject("pricing")
        if (pricing != null && (pricing.has("prompt") || pricing.has("completion"))) {
            val prompt = pricing.optDouble("prompt", 0.0)
            val completion = pricing.optDouble("completion", 0.0)
            if (prompt == 0.0 && completion == 0.0) return "Gratis" to emptyList()
            return "In ${money(prompt)} · Out ${money(completion)} / 1 jt token" to emptyList()
        }
        if (spec.rates.isNotEmpty()) {
            return spec.rates.take(4).joinToString(" · ") { Rupiah.of(it.amount) } to spec.rates
        }
        return null to emptyList()
    }

    private fun money(amount: Double): String =
        if (amount < 0.0001) "<0,0001" else String.format(java.util.Locale("id", "ID"), "%.4f", amount).trimEnd('0').trimEnd(',')

    fun strings(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList { for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let { add(it) } }
    }

    /** The `data` array of a list answer, or null when the body is not one. */
    fun dataArray(body: JSONObject): JSONArray? = body.optJSONArray("data") ?: body.optJSONArray("models")?.takeIf { false }
}

/** Mortera Cloud: the catalogue at /v1/models, balance at /v1/credits, key at /v1/key. */
class MorteraCatalogue(private val http: Http) : Catalogue {

    override suspend fun models(provider: Provider, key: SecretKey): List<ModelInfo> {
        val body = try {
            http.json(provider, key, "GET", "/models")
        } catch (error: ApiException) {
            if (error.error.kind == ApiError.Kind.NOT_FOUND) throw CatalogueUnavailable("Provider ini tidak punya /models.")
            throw error
        }
        val data = body.optJSONArray("data") ?: throw CatalogueUnavailable("Jawaban /models tidak berisi daftar data.")
        return (0 until data.length()).mapNotNull { index -> data.optJSONObject(index)?.let { ModelMapper.fromMortera(provider.id, it) } }
    }

    override suspend fun check(provider: Provider, key: SecretKey): CheckResult {
        val info = runCatching { http.json(provider, key, "GET", "/key") }.getOrNull()
        val credits = runCatching { http.json(provider, key, "GET", "/credits") }.getOrNull()
        val models = runCatching { models(provider, key) }.getOrElse { error ->
            return CheckResult(false, (error as? ApiException)?.error?.friendly ?: (error.message ?: "Gagal"))
        }
        val data = info?.optJSONObject("data")
        val label = data?.optString("label")?.takeIf { it.isNotBlank() }
        val tier = data?.optString("tier")?.takeIf { it.isNotBlank() }
        val available = credits?.optJSONObject("data")?.optDouble("available_idr", Double.NaN)?.takeIf { !it.isNaN() }
        val notes = buildList {
            add("Terhubung · ${models.size} model")
            if (!label.isNullOrBlank()) add("Key \"$label\"")
            if (!tier.isNullOrBlank()) add("Tier $tier")
        }
        return CheckResult(true, notes.joinToString(" · "), available?.let { Points.text(it) })
    }
}

/** Any OpenAI-compatible API: `GET {root}/models` answering `{"data": [...]}`. */
class OpenAiCatalogue(private val http: Http) : Catalogue {
    override suspend fun models(provider: Provider, key: SecretKey): List<ModelInfo> {
        val body = try {
            http.json(provider, key, "GET", "/models")
        } catch (error: ApiException) {
            if (error.error.kind == ApiError.Kind.NOT_FOUND) throw CatalogueUnavailable("Provider ini tidak menyediakan /models.")
            throw error
        }
        val data = body.optJSONArray("data") ?: throw CatalogueUnavailable("Jawaban /models tidak berisi daftar data.")
        return (0 until data.length()).mapNotNull { index -> data.optJSONObject(index)?.let { ModelMapper.fromOpenAi(provider.id, it) } }
    }

    override suspend fun check(provider: Provider, key: SecretKey): CheckResult {
        val models = runCatching { models(provider, key) }.getOrElse { error ->
            return when (error) {
                is CatalogueUnavailable -> CheckResult(false, error.message ?: "Katalog otomatis tidak tersedia.")
                is ApiException -> CheckResult(false, error.error.friendly)
                else -> CheckResult(false, error.message ?: "Gagal")
            }
        }
        val video = models.count { it.isVideo }
        return CheckResult(true, "Terhubung · ${models.size} model · $video video")
    }
}

/**
 * openpix.cc gateways: `/models` is the plain OpenAI list, while the public
 * capability table `/videos/models` says per id whether it does
 * text_to_video, which `needs` (first_frame/last_frame), the media roles and
 * counts, `durations`, `resolutions` and `aspect_ratios`. Both are merged; the
 * capability table alone is used for ids that /models does not list.
 */
class OpenPixCatalogue(private val http: Http) : Catalogue {

    override suspend fun models(provider: Provider, key: SecretKey): List<ModelInfo> {
        val table = runCatching {
            val body = http.json(provider, key, "GET", "/videos/models")
            val array = body.optJSONArray("data") ?: body.optJSONArray("models") ?: body.optJSONArray("video_models")
            (0 until (array?.length() ?: 0)).mapNotNull { array?.optJSONObject(it) }
        }.getOrElse { emptyList() }
        val byId = table.associateBy { it.optString("id") }
        val list = runCatching { http.json(provider, key, "GET", "/models") }.getOrNull()
            ?.optJSONArray("data") ?: JSONArray()
        val models = (0 until list.length()).mapNotNull { index ->
            val raw = list.optJSONObject(index) ?: return@mapNotNull null
            val id = raw.optString("id").ifBlank { return@mapNotNull null }
            merge(ModelMapper.fromOpenAi(provider.id, raw) ?: return@mapNotNull null, byId[id])
        }.toMutableList()
        val known = models.map { it.id }.toSet()
        table.filter { it.optString("id") !in known }.forEach { caps ->
            val id = caps.optString("id")
            if (id.isBlank()) return@forEach
            models += merge(ModelInfo(provider.id, id, id, null, ModelCategory.VIDEO, emptySet(), listOf("text", "image"), listOf("video"), emptyList()), caps)
        }
        return models
    }

    private fun merge(info: ModelInfo, caps: JSONObject?): ModelInfo {
        if (caps == null || !caps.optBoolean("video", true) && caps.optBoolean("chat", false)) return info
        val features = info.caps.toMutableSet()
        features += Cap.TEXT_TO_VIDEO
        val needs = caps.optJSONArray("needs")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
        if ("first_frame" in needs || "image" in needs) features += Cap.START_IMAGE
        if ("last_frame" in needs) features += Cap.END_IMAGE
        if (needs.any { it.startsWith("image") } || "first_frame" in needs || "last_frame" in needs) features += Cap.IMAGE_TO_VIDEO
        var maxRefs: Int? = null
        // media is an object map {role: true|false|{min,max}} on openpix, an array of {role, max} elsewhere.
        caps.optJSONObject("media")?.let { map ->
            fun maxOf(key: String): Int? = (map.optJSONObject(key)?.optInt("max", 0) ?: 0).takeIf { it > 0 }
            val on = { key: String -> map.optBoolean(key) || map.optJSONObject(key) != null }
            if (on("first_frame")) features += Cap.START_IMAGE
            if (on("last_frame")) features += Cap.END_IMAGE
            if (on("reference_image") || on("character_image")) {
                features += Cap.REFERENCE_IMAGES
                maxRefs = maxOf("reference_image") ?: maxOf("character_image")
            }
            if (on("first_frame") || on("last_frame") || on("reference_image") || on("character_image")) features += Cap.IMAGE_TO_VIDEO
        }
        val media = caps.optJSONArray("media")
        for (i in 0 until (media?.length() ?: 0)) {
            val entry = media?.optJSONObject(i) ?: continue
            val role = entry.optString("role")
            when (role) {
                "first_frame" -> features += Cap.START_IMAGE
                "last_frame" -> features += Cap.END_IMAGE
                "reference_image", "character_image" -> {
                    features += Cap.REFERENCE_IMAGES
                    val max = entry.optInt("max", entry.optInt("max_count", 0))
                    if (max > 0) maxRefs = max
                }
            }
            if (role.endsWith("_image") || role.endsWith("_frame")) features += Cap.IMAGE_TO_VIDEO
        }
        val durations = caps.optJSONArray("durations")?.let { a -> (0 until a.length()).mapNotNull { a.opt(it).let { v -> (v as? Number)?.toInt() ?: v.toString().toIntOrNull() } } } ?: emptyList()
        if (durations.isNotEmpty() || caps.has("duration_min")) features += Cap.DURATION
        val resolutions = caps.optJSONArray("resolutions")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
        if (resolutions.isNotEmpty()) features += Cap.RESOLUTION
        val ratios = caps.optJSONArray("aspect_ratios")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
        if (ratios.isNotEmpty()) features += Cap.ASPECT_RATIO
        val audio = caps.opt("generate_audio")
        if (audio == true || (audio as? JSONArray)?.length()?.let { it > 0 } == true) features += Cap.AUDIO
        return info.copy(
            category = ModelCategory.VIDEO,
            caps = features,
            durations = info.durations.ifEmpty { durations },
            durationMin = info.durationMin ?: caps.optInt("duration_min", 0).takeIf { it > 0 },
            durationMax = info.durationMax ?: caps.optInt("duration_max", 0).takeIf { it > 0 },
            resolutions = info.resolutions.ifEmpty { resolutions },
            ratios = info.ratios.ifEmpty { ratios },
            maxReferenceImages = info.maxReferenceImages ?: maxRefs,
        )
    }

    override suspend fun check(provider: Provider, key: SecretKey): CheckResult {
        val models = runCatching { models(provider, key) }.getOrElse { error ->
            return when (error) {
                is CatalogueUnavailable -> CheckResult(false, error.message ?: "Katalog otomatis tidak tersedia.")
                is ApiException -> CheckResult(false, error.error.friendly)
                else -> CheckResult(false, error.message ?: "Gagal")
            }
        }
        val video = models.count { it.isVideo }
        return CheckResult(true, "Terhubung · ${models.size} model · $video video")
    }
}
