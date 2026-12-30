package app.bdstudios.videogenerator

import app.bdstudios.videogenerator.data.JobEntity
import app.bdstudios.videogenerator.data.ProviderEntity
import app.bdstudios.videogenerator.net.Http
import app.bdstudios.videogenerator.security.KeyVault
import app.bdstudios.videogenerator.security.SecretKey
import app.bdstudios.videogenerator.video.FileStore
import app.bdstudios.videogenerator.video.JobEngine
import app.bdstudios.videogenerator.video.JobParams
import app.bdstudios.videogenerator.video.JobStatus
import app.bdstudios.videogenerator.video.JobStore
import app.bdstudios.videogenerator.video.MediaInfo
import app.bdstudios.videogenerator.video.ProviderStore
import app.bdstudios.videogenerator.video.Step
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test

/** In-memory stand-ins for Room and the app's folders. */
private class MemoryJobs : JobStore {
    val rows = mutableMapOf<String, JobEntity>()
    override suspend fun byId(id: String) = rows[id]
    override suspend fun put(job: JobEntity) { rows[job.id] = job }
}

private class FixedProvider(val entity: ProviderEntity, val key: SecretKey) : ProviderStore {
    override suspend fun withKey(id: String) = if (id == entity.id) entity to key else null
}

private class TempFiles(val root: File) : FileStore {
    val cleaned = mutableListOf<String>()
    override fun video(jobId: String) = File(root, "videos/$jobId.mp4").also { it.parentFile.mkdirs() }
    override fun thumb(jobId: String) = File(root, "thumbs/$jobId.jpg").also { it.parentFile.mkdirs() }
    override fun part(jobId: String) = File(root, "tmp/${jobId}_download.mp4").also { it.parentFile.mkdirs() }
    override fun cleanInputs(jobId: String) { cleaned += jobId }
}

/** create → poll → download, driven step by step against a mock provider. */
class EngineTest {
    private lateinit var server: MockWebServer
    private lateinit var jobs: MemoryJobs
    private lateinit var files: TempFiles
    private lateinit var engine: JobEngine
    private val finished = mutableListOf<JobEntity>()

    @Before fun setUp() {
        server = MockWebServer().also { it.start() }
        jobs = MemoryJobs()
        files = TempFiles(Files.createTempDirectory("bdvg").toFile())
        val vault = KeyVault(MemoryCipher())
        val key = SecretKey.of("mrt-xyz-9876")
        val provider = ProviderEntity(
            id = "p1", name = "Mortera", baseUrl = server.url("/v1").toString().trimEnd('/'), adapter = "mortera",
            keyCipher = vault.seal(key), keyHint = "9876", isActive = true, createdAt = 1,
        )
        jobs.put(JobEntity(
            id = "j1", providerId = "p1", providerName = "Mortera", modelId = "m/veo", modelName = "Veo",
            prompt = "awan bergerak", negative = null,
            params = JobParams(prompt = "awan bergerak", durationSec = 5, aspectRatio = "16:9").toJson(),
            status = JobStatus.PENDING.name, createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis(),
        ))
        engine = JobEngine(
            jobs = jobs, providers = FixedProvider(provider, key), http = Http(okhttp3.OkHttpClient()), files = files,
            pollSeconds = { 5 }, onFinished = { finished += it },
            probe = { MediaInfo(durationSec = 5) }, thumbnail = { _, target -> target.writeText("jpg"); true },
        )
    }

    @After fun tearDown() = server.shutdown()

    private fun row() = jobs.rows.getValue("j1")

    @Test fun `create, poll, download and finish`() = runBlocking {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"id":"vid_9","status":"queued"}"""))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"id":"vid_9","status":"processing"}"""))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"id":"vid_9","status":"completed","url":"https://mortera.cloud/v1/videos/vid_9/content"}"""))
        server.enqueue(MockResponse().setBody("fake-mp4-bytes"))

        assertThat(engine.step("j1")).isEqualTo(Step.Wait(5))
        assertThat(row().taskId).isEqualTo("vid_9")
        assertThat(engine.step("j1")).isEqualTo(Step.Wait(5))
        assertThat(row().status).isEqualTo(JobStatus.PROCESSING.name)
        assertThat(engine.step("j1")).isEqualTo(Step.Finished)

        val job = row()
        assertThat(job.status).isEqualTo(JobStatus.COMPLETED.name)
        assertThat(File(job.localPath!!).readText()).isEqualTo("fake-mp4-bytes")
        assertThat(job.sizeBytes).isEqualTo(14L)
        assertThat(job.durationSec).isEqualTo(5)
        assertThat(job.thumbPath).isNotNull()
        assertThat(job.remoteUrl).isEqualTo("https://mortera.cloud/v1/videos/vid_9/content")
        assertThat(finished.single().id).isEqualTo("j1")
        assertThat(files.cleaned).containsExactly("j1")
        assertThat(files.part("j1").exists()).isFalse()

        val create = server.takeRequest()
        assertThat(create.getHeader("Authorization")).isEqualTo("Bearer mrt-xyz-9876")
        val body = JSONObject(create.body.readUtf8())
        assertThat(body.getString("prompt")).isEqualTo("awan bergerak")
        assertThat(body.getInt("duration")).isEqualTo(5)
        assertThat(body.has("seed")).isFalse()
        assertThat(server.takeRequest().path).isEqualTo("/v1/videos/vid_9")
        assertThat(server.takeRequest().path).isEqualTo("/v1/videos/vid_9/content")
    }

    @Test fun `a finished job is not run again`() = runBlocking {
        jobs.put(row().copy(status = JobStatus.COMPLETED.name, taskId = "vid_1", localPath = files.video("j1").also { it.writeText("x") }.absolutePath))
        assertThat(engine.step("j1")).isEqualTo(Step.Finished)
        assertThat(server.requestCount).isEqualTo(0)
    }

    @Test fun `a failed task records the reason`() = runBlocking {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"id":"vid_8","status":"queued"}"""))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"id":"vid_8","status":"failed","error":{"message":"Prompt melanggar aturan"}}"""))
        engine.step("j1")
        engine.step("j1")
        assertThat(row().status).isEqualTo(JobStatus.FAILED.name)
        assertThat(row().error).isEqualTo("Prompt melanggar aturan")
        assertThat(files.cleaned).isEmpty()
    }

    @Test fun `a cancelled job is not sent`() = runBlocking {
        jobs.put(row().copy(cancelRequested = true))
        assertThat(engine.step("j1")).isEqualTo(Step.Finished)
        assertThat(row().status).isEqualTo(JobStatus.CANCELLED.name)
        assertThat(server.requestCount).isEqualTo(0)
    }

    @Test fun `a retryable error waits instead of failing`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setHeader("Retry-After", "7").setBody("""{"error":{"message":"Model sibuk","code":"model_unavailable","isRetryable":true}}"""))
        assertThat(engine.step("j1")).isEqualTo(Step.Retry(7, "Model sibuk"))
        assertThat(row().status).isEqualTo(JobStatus.PENDING.name)
        assertThat(row().taskId).isNull()
    }

    @Test fun `a rejected request fails at once`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":{"message":"Durasi tidak didukung","code":"invalid_request"}}"""))
        assertThat(engine.step("j1")).isEqualTo(Step.Finished)
        assertThat(row().status).isEqualTo(JobStatus.FAILED.name)
        assertThat(row().error).isEqualTo("Durasi tidak didukung")
    }

    @Test fun `a connection error is retried`() = runBlocking {
        server.shutdown()
        assertThat(engine.step("j1")).isInstanceOf(Step.Retry::class.java)
        assertThat(row().status).isEqualTo(JobStatus.PENDING.name)
        server = MockWebServer().also { it.start() }
    }

    @Test fun `the download waits for wifi when asked`() = runBlocking {
        jobs.put(row().copy(status = JobStatus.PROCESSING.name, taskId = "vid_5"))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"id":"vid_5","status":"completed"}"""))
        val step = engine.step("j1", mayDownload = false)
        assertThat(step).isEqualTo(Step.Retry(60, "Menunggu Wi-Fi"))
        assertThat(row().status).isEqualTo(JobStatus.DOWNLOADING.name)
    }

    @Test fun `a missing provider fails the job`() = runBlocking {
        val orphan = JobEngine(jobs, FixedProvider(ProviderEntity("other", "x", "", "mortera", "", "", createdAt = 0), SecretKey.of("k")), Http(okhttp3.OkHttpClient()), files, { 5 })
        orphan.step("j1")
        assertThat(row().status).isEqualTo(JobStatus.FAILED.name)
        assertThat(row().error).contains("Provider")
    }
}
