package app.bdstudios.videogenerator.ui

/** Small hand-offs between screens: the prompt editor, "generate ulang", and the Reference picker. */
object Drafts {
    /** The prompt being edited; the generator takes it back when it resumes. */
    var prompt: String? = null

    /** Names (in the library) picked on the Referensi screen. */
    var picked: List<String> = emptyList()

    data class Regen(
        val providerId: String,
        val modelId: String,
        val prompt: String,
        val images: List<String> = emptyList(),
        val videos: List<String> = emptyList(),
        val durationSec: Int? = null,
        val resolution: String? = null,
        val aspectRatio: String? = null,
    )

    /** Set by history's "Generate ulang"; the next generator reads and clears it. */
    var regen: Regen? = null
}
