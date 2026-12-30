package app.bdstudios.videogenerator.discovery

import org.json.JSONArray
import org.json.JSONObject

/**
 * What a catalogue entry says about how it generates: durations, resolutions,
 * aspect ratios, frame rate, sound, seed, reference images and unit rates.
 *
 * Mortera Cloud documents a `generation_spec` object on generation models
 * ("Accepted duration, aspect_ratio and resolution values are the model's
 * own - read them from the model's generation_spec in /v1/models") but not
 * its exact member names, so nothing here is keyed to one spelling. The
 * spec is walked instead: lists of seconds, of ratio-like strings, of
 * resolution-like strings and of rates are recognised by their shape and by
 * a hint in their key, at any depth. Whatever is not there is not offered.
 */
data class SpecFields(
    val durations: List<Int> = emptyList(),
    val durationMin: Int? = null,
    val durationMax: Int? = null,
    val durationDefault: Int? = null,
    val resolutions: List<String> = emptyList(),
    val ratios: List<String> = emptyList(),
    val fpsMin: Int? = null,
    val fpsMax: Int? = null,
    val seed: Boolean = false,
    val audio: Boolean = false,
    val negativePrompt: Boolean = false,
    val startImage: Boolean = false,
    val endImage: Boolean = false,
    val referenceImages: Boolean = false,
    val maxReferenceImages: Int? = null,
    /** Rates with the tier they belong to ("720p"), in the order found. */
    val rates: List<PriceTier> = emptyList(),
    /** "second", "video", "image", "request", "character", "minute" or null. */
    val rateUnit: String? = null,
) {
    val isEmpty: Boolean get() = durations.isEmpty() && resolutions.isEmpty() && ratios.isEmpty() && rates.isEmpty()
}

object GenerationSpec {
    private val RATIO = Regex("^\\d{1,2}:\\d{1,2}$")
    private val RESOLUTION = Regex("^(\\d{3,4}p|\\d+k|\\d{3,4}x\\d{3,4}|\\d+px|sd|hd|fhd|uhd)$", RegexOption.IGNORE_CASE)
    private val SECOND_KEYS = Regex("dur|sec|length|time|detik", RegexOption.IGNORE_CASE)
    private val RATIO_KEYS = Regex("ratio|aspect|orientation", RegexOption.IGNORE_CASE)
    private val RES_KEYS = Regex("res|size|quality|tier|height|output", RegexOption.IGNORE_CASE)
    private val FPS_KEYS = Regex("fps|frame", RegexOption.IGNORE_CASE)
    private val PRICE_KEYS = Regex("price|rate|cost|tariff|idr|rupiah", RegexOption.IGNORE_CASE)

    /** The object a catalogue entry carries its spec in, if any. */
    fun specOf(model: JSONObject): JSONObject? {
        for (key in listOf("generation_spec", "generationSpec", "generation", "spec")) {
            model.optJSONObject(key)?.let { return it }
        }
        return null
    }

    /** The spec carried by a catalogue entry, or nothing when it has none. */
    fun fromModel(model: JSONObject): SpecFields {
        val spec = specOf(model) ?: return SpecFields()
        return parse(spec)
    }

    fun parse(spec: JSONObject): SpecFields {
        val found = Found()
        val names = spec.keys()
        while (names.hasNext()) walk(spec, found, names.next(), "", "", 0)
        val durations = found.seconds.distinct().filter { it in 1..600 }.sorted()
        return SpecFields(
            durations = durations,
            durationMin = found.durationMin,
            durationMax = found.durationMax,
            durationDefault = found.durationDefault,
            resolutions = found.resolutions.distinct().sorted(),
            ratios = found.ratios.distinct(),
            fpsMin = found.fpsMin,
            fpsMax = found.fpsMax,
            seed = found.seed,
            audio = found.audio,
            negativePrompt = found.negativePrompt,
            startImage = found.startImage,
            endImage = found.endImage,
            referenceImages = found.referenceImages,
            maxReferenceImages = found.maxReferenceImages,
            rates = found.rates.distinctBy { it.tier to it.amount },
            rateUnit = found.rateUnit,
        )
    }

    private class Found {
        val seconds = mutableListOf<Int>()
        var durationMin: Int? = null
        var durationMax: Int? = null
        var durationDefault: Int? = null
        val resolutions = mutableListOf<String>()
        val ratios = mutableListOf<String>()
        var fpsMin: Int? = null
        var fpsMax: Int? = null
        var seed = false
        var audio = false
        var negativePrompt = false
        var startImage = false
        var endImage = false
        var referenceImages = false
        var maxReferenceImages: Int? = null
        val rates = mutableListOf<PriceTier>()
        var rateUnit: String? = null
    }

    private fun norm(key: String) = key.lowercase().replace('-', '_')

    /** Names of the ends of a range; they take their meaning from the member holding them. */
    private val BOUNDS = setOf("min", "max", "min_value", "max_value", "minimum", "maximum")

    /** Members whose meaning comes from the object that holds them: {"resolution": {"values": [...]}}. */
    private val GENERIC = setOf("values", "value", "options", "allowed", "supported", "available", "items", "list", "choices", "min", "max", "min_value", "max_value", "minimum", "maximum", "default", "default_value")

    private val UNIT = Regex("second|detik|dtk|video|image|gambar|request|character|minute|menit", RegexOption.IGNORE_CASE)

    /**
     * One member of a spec object. [key] is the member's name, [parent] the name of the object
     * holding it; generic names take their meaning from [parent].
     */
    private fun walk(node: JSONObject, out: Found, key: String, parent: String, tier: String, depth: Int) {
        if (depth > 8) return
        val k = norm(key)
        val p = norm(parent)
        val meaning = if (k in GENERIC) p else k
        val priced = tier.isNotEmpty() || PRICE_KEYS.containsMatchIn(p) || PRICE_KEYS.containsMatchIn(k)
        when (val value = node.opt(key)) {
            is Boolean -> when {
                meaning.contains("negative") -> if (value) out.negativePrompt = true
                meaning.contains("end_image") || meaning.contains("last_frame") || meaning.contains("tail_frame") -> if (value) out.endImage = true
                meaning.contains("start_image") || meaning.contains("first_frame") || meaning.contains("init_image") -> if (value) out.startImage = true
                meaning.contains("audio") || meaning.contains("sound") -> if (value) out.audio = true
                meaning == "seed" -> if (value) out.seed = true
            }
            is Number -> {
                val number = value.toInt()
                when {
                    k.contains("fps") || (FPS_KEYS.containsMatchIn(meaning) && k in BOUNDS && number in 1..240) ->
                        if (k.startsWith("min")) out.fpsMin = number else out.fpsMax = maxOf(out.fpsMax ?: 0, number)
                    k.startsWith("max") && meaning.contains("reference") -> if (number > 0) { out.referenceImages = true; out.maxReferenceImages = maxOf(out.maxReferenceImages ?: 0, number) }
                    meaning.contains("reference") && !k.startsWith("max") && number in 1..30 -> { out.referenceImages = true; out.maxReferenceImages = maxOf(out.maxReferenceImages ?: 0, number) }
                    priced && number > 0 && !k.contains("max") && !k.contains("min") -> out.rates += PriceTier(tier.ifEmpty { k.ifBlank { null } }, value.toDouble())
                    SECOND_KEYS.containsMatchIn(meaning) && number in 1..600 -> when {
                        k.startsWith("min") -> out.durationMin = number
                        k.startsWith("max") -> out.durationMax = number
                        k.startsWith("default") -> out.durationDefault = number
                        k in GENERIC -> Unit
                        else -> out.seconds += number
                    }
                }
            }
            is String -> {
                val text = value.trim()
                when {
                    RATIO.matches(text) && RATIO_KEYS.containsMatchIn(meaning) -> out.ratios += text
                    RESOLUTION.matches(text) && RES_KEYS.containsMatchIn(meaning) -> out.resolutions += text
                    (k.contains("unit") || k == "per") && UNIT.containsMatchIn(text) -> out.rateUnit = UNIT.find(text)!!.value.lowercase()
                }
            }
            is JSONArray -> for (i in 0 until value.length()) {
                when (val item = value.opt(i)) {
                    is Number -> when {
                        SECOND_KEYS.containsMatchIn(meaning) && item.toInt() in 1..600 -> out.seconds += item.toInt()
                        FPS_KEYS.containsMatchIn(meaning) && item.toInt() in 1..240 -> out.fpsMax = maxOf(out.fpsMax ?: 0, item.toInt())
                        priced && item.toDouble() > 0 -> out.rates += PriceTier(tier.ifEmpty { null }, item.toDouble())
                    }
                    is String -> {
                        val text = item.trim()
                        if (RATIO.matches(text) && RATIO_KEYS.containsMatchIn(meaning)) out.ratios += text
                        if (RESOLUTION.matches(text) && RES_KEYS.containsMatchIn(meaning)) out.resolutions += text
                    }
                    is JSONObject -> { val names = item.keys(); while (names.hasNext()) walk(item, out, names.next(), key, tier, depth + 1) }
                }
            }
            is JSONObject -> {
                if (RESOLUTION.matches(k)) {
                    // {"pricing": {"720p": 3500}}: the key names the tier.
                    val names = value.keys()
                    while (names.hasNext()) walk(value, out, names.next(), key, k, depth + 1)
                } else {
                    val names = value.keys()
                    while (names.hasNext()) walk(value, out, names.next(), key, tier, depth + 1)
                }
            }
        }
    }
}
