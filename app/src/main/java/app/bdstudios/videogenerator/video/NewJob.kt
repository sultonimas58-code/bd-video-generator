package app.bdstudios.videogenerator.video

import android.content.Context
import android.net.Uri
import app.bdstudios.videogenerator.data.AppDatabase
import app.bdstudios.videogenerator.data.JobEntity
import app.bdstudios.videogenerator.data.JobFiles
import app.bdstudios.videogenerator.discovery.ModelInfo
import app.bdstudios.videogenerator.discovery.Points
import app.bdstudios.videogenerator.data.Images
import java.io.File
import java.util.UUID

/** What the generator form holds when "Generate" is pressed. */
data class VideoForm(
    val prompt: String,
    val negative: String? = null,
    val durationSec: Int? = null,
    val resolution: String? = null,
    val aspectRatio: String? = null,
    val fps: Int? = null,
    val seed: Long? = null,
    val generateAudio: Boolean? = null,
    val startImage: Uri? = null,
    val endImage: Uri? = null,
    val referenceImages: List<Uri> = emptyList(),
    val referenceVideos: List<Uri> = emptyList(),
)

/** A reading of the published rates, in Poin Kredit. Null when the provider published none. */
object Estimate {
    fun of(model: ModelInfo, durationSec: Int?, resolution: String?): String? {
        if (model.priceTiers.isEmpty()) return model.priceText?.let { "$it (harga tercantum)" }
        val tier = model.priceTiers.firstOrNull { tier ->
            resolution != null && tier.tier?.equals(resolution, ignoreCase = true) == true
        } ?: model.priceTiers.first()
        val seconds = durationSec ?: model.durationDefault ?: model.durationMax
        return if (seconds != null) "≈ " + Points.withRupiah(tier.amount * seconds) else "≈ " + Points.text(tier.amount) + "/dtk"
    }

    /** The price of the estimate as a number of points, for comparison with the balance. */
    fun points(model: ModelInfo, durationSec: Int?, resolution: String?): Double? {
        if (model.priceTiers.isEmpty()) return null
        val tier = model.priceTiers.firstOrNull { resolution != null && it.tier?.equals(resolution, ignoreCase = true) == true } ?: model.priceTiers.first()
        val seconds = durationSec ?: model.durationDefault ?: model.durationMax ?: return null
        return Points.of(tier.amount * seconds)
    }
}

/** Turns a form into a job row: images are copied beside it, then the job is queued. */
class JobLauncher(
    private val context: Context,
    private val db: AppDatabase,
    private val files: JobFiles,
    private val refsLibrary: app.bdstudios.videogenerator.data.RefLibrary? = null,
) {
    suspend fun submit(providerId: String, providerName: String, model: ModelInfo, form: VideoForm): String {
        val id = UUID.randomUUID().toString()
        val start = form.startImage?.let { uri -> Images.bytes(context, uri)?.let { bytes -> files.input(id, "start").also { it.writeBytes(bytes) }.absolutePath } }
        val end = form.endImage?.let { uri -> Images.bytes(context, uri)?.let { bytes -> files.input(id, "end").also { it.writeBytes(bytes) }.absolutePath } }
        val refVideos = form.referenceVideos.take(3).mapIndexedNotNull { index, uri ->
            runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                ?.let { bytes -> files.input(id, "vid$index").also { it.writeBytes(bytes) }.absolutePath }
        }
        val refs = form.referenceImages.take(30).mapIndexedNotNull { index, uri ->
            Images.bytes(context, uri)?.let { bytes -> files.input(id, "ref$index").also { it.writeBytes(bytes) }.absolutePath }
        }
        val picked = listOfNotNull(form.startImage, form.endImage) + form.referenceImages
        val read = listOfNotNull(start, end).size + refs.size
        if (picked.size > read) throw IllegalStateException("${picked.size - read} gambar referensi tidak terbaca. Pilih ulang (JPG/PNG).")
        val library = mutableListOf<String>()
        fun keep(bytes: ByteArray?, video: Boolean) { bytes?.let { refsLibrary?.ingest(it, video)?.let { item -> library += item.name } } }
        fun keepFile(path: String?, video: Boolean) { path?.let { File(it).takeIf(File::isFile)?.readBytes()?.let { bytes -> keep(bytes, video) } } }
        listOfNotNull(start, end).forEach { keepFile(it, false) }
        refs.forEach { keepFile(it, false) }
        refVideos.forEach { keepFile(it, true) }
        val params = JobParams(
            prompt = form.prompt.trim(),
            negative = form.negative?.trim()?.takeIf { it.isNotEmpty() },
            durationSec = form.durationSec,
            resolution = form.resolution,
            aspectRatio = form.aspectRatio,
            fps = form.fps,
            seed = form.seed,
            generateAudio = form.generateAudio,
            startImage = start,
            endImage = end,
            referenceImages = refs,
            referenceVideos = refVideos,
            library = library,
        )
        val now = System.currentTimeMillis()
        db.jobs().put(
            JobEntity(
                id = id,
                providerId = providerId,
                providerName = providerName,
                modelId = model.id,
                modelName = model.name,
                prompt = params.prompt,
                negative = params.negative,
                params = params.toJson(),
                status = JobStatus.PENDING.name,
                createdAt = now,
                updatedAt = now,
                estimateText = Estimate.of(model, form.durationSec, form.resolution),
            ),
        )
        JobScheduler.enqueue(context, id)
        return id
    }
}
