package app.bdstudios.videogenerator.discovery

import app.bdstudios.videogenerator.data.ModelEntity
import java.text.NumberFormat
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

enum class ModelCategory(val key: String) {
    VIDEO("video"),
    IMAGE("image"),
    TEXT("text"),
    AUDIO("audio"),
    TTS("tts"),
    STT("stt"),
    MULTIMODAL("multimodal");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: TEXT
    }
}

/** What a model can be asked for. Only the ones it says it has are offered. */
enum class Cap(val key: String) {
    TEXT_TO_VIDEO("text_to_video"),
    IMAGE_TO_VIDEO("image_to_video"),
    START_IMAGE("start_image"),
    END_IMAGE("end_image"),
    REFERENCE_IMAGES("reference_images"),
    NEGATIVE_PROMPT("negative_prompt"),
    DURATION("duration"),
    RESOLUTION("resolution"),
    ASPECT_RATIO("aspect_ratio"),
    SIZE("size"),
    FPS("fps"),
    SEED("seed"),
    AUDIO("audio"),
    VISION("vision"),
    REASONING("reasoning"),
    TOOLS("tools");

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: TEXT_TO_VIDEO
    }
}

/** One published rate, e.g. Rp 3.500 per second at 720p. */
data class PriceTier(val tier: String?, val amount: Double)

/** A model as a provider's catalogue described it. */
data class ModelInfo(
    val providerId: String,
    val id: String,
    val name: String,
    val owner: String?,
    val category: ModelCategory,
    val caps: Set<Cap>,
    val inputs: List<String>,
    val outputs: List<String>,
    val parameters: List<String>,
    val durations: List<Int> = emptyList(),
    val durationMin: Int? = null,
    val durationMax: Int? = null,
    val durationDefault: Int? = null,
    val resolutions: List<String> = emptyList(),
    val ratios: List<String> = emptyList(),
    val fpsMax: Int? = null,
    val maxReferenceImages: Int? = null,
    val priceText: String? = null,
    val priceTiers: List<PriceTier> = emptyList(),
    val specJson: String = "",
) {
    val isVideo: Boolean get() = category == ModelCategory.VIDEO

    /** "4–12 dtk", "5 dtk" or null when the provider did not say. */
    fun durationText(): String? = when {
        durations.isNotEmpty() -> durations.joinToString(", ")
        durationMin != null && durationMax != null && durationMin != durationMax -> "$durationMin–$durationMax dtk"
        durationMax != null -> "maks $durationMax dtk"
        else -> null
    }

    fun toEntity() = ModelEntity(
        providerId = providerId,
        id = id,
        name = name,
        category = category.key,
        capabilities = caps.joinToString(",") { it.key },
        inputModalities = inputs.joinToString(","),
        outputModalities = outputs.joinToString(","),
        parameters = parameters.joinToString(","),
        resolutions = resolutions.joinToString(","),
        ratios = ratios.joinToString(","),
        durations = JSONObject()
            .put("values", JSONArray(durations))
            .put("min", durationMin ?: JSONObject.NULL)
            .put("max", durationMax ?: JSONObject.NULL)
            .put("default", durationDefault ?: JSONObject.NULL)
            .put("fpsMax", fpsMax ?: JSONObject.NULL)
            .put("maxRef", maxReferenceImages ?: JSONObject.NULL)
            .toString(),
        spec = JSONObject().put("raw", specJson).put("tiers", tiersJson()).toString(),
        priceText = priceText,
    )

    private fun tiersJson() = JSONArray().apply { priceTiers.forEach { put(JSONObject().put("tier", it.tier ?: JSONObject.NULL).put("amount", it.amount)) } }

    companion object {
        fun of(entity: ModelEntity): ModelInfo {
            val durations = try { JSONObject(entity.durations) } catch (_: Exception) { JSONObject() }
            fun list(json: JSONArray?): List<Int> = buildList { for (i in 0 until (json?.length() ?: 0)) add(json!!.getInt(i)) }
            fun opt(key: String): Int? = if (durations.has(key) && !durations.isNull(key)) durations.optInt(key) else null
            val spec = try { JSONObject(entity.spec) } catch (_: Exception) { JSONObject() }
            val tiers = spec.optJSONArray("tiers")?.let { array ->
                buildList {
                    for (i in 0 until array.length()) {
                        val tier = array.getJSONObject(i)
                        add(PriceTier(if (tier.isNull("tier")) null else tier.optString("tier"), tier.optDouble("amount")))
                    }
                }
            }.orEmpty()
            return ModelInfo(
                providerId = entity.providerId,
                id = entity.id,
                name = entity.name,
                owner = null,
                category = ModelCategory.of(entity.category),
                caps = entity.capabilities.split(',').filter { it.isNotBlank() }.map { Cap.of(it) }.toSet(),
                inputs = entity.inputModalities.split(',').filter { it.isNotBlank() },
                outputs = entity.outputModalities.split(',').filter { it.isNotBlank() },
                parameters = entity.parameters.split(',').filter { it.isNotBlank() },
                durations = list(durations.optJSONArray("values")),
                durationMin = opt("min"),
                durationMax = opt("max"),
                durationDefault = opt("default"),
                resolutions = entity.resolutions.split(',').filter { it.isNotBlank() },
                ratios = entity.ratios.split(',').filter { it.isNotBlank() },
                fpsMax = opt("fpsMax"),
                maxReferenceImages = opt("maxRef"),
                priceText = entity.priceText,
                priceTiers = tiers,
                specJson = spec.optString("raw", ""),
            )
        }
    }
}

/** Rupiah, as the Mortera Cloud gateway bills. */
object Rupiah {
    private val format = NumberFormat.getNumberInstance(Locale("id", "ID")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 0
    }

    fun of(amount: Double): String = "Rp ${format.format(amount)}"

    fun isZero(amount: Double) = kotlin.math.abs(amount) < 1e-9
}
