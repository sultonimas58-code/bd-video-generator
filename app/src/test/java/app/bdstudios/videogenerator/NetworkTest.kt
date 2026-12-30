package app.bdstudios.videogenerator

import app.bdstudios.videogenerator.discovery.CatalogueUnavailable
import app.bdstudios.videogenerator.discovery.ModelCategory
import app.bdstudios.videogenerator.net.AdapterKind
import app.bdstudios.videogenerator.net.ApiError
import app.bdstudios.videogenerator.net.ApiException
import app.bdstudios.videogenerator.net.Http
import app.bdstudios.videogenerator.net.Provider
import app.bdstudios.videogenerator.security.SecretKey
import app.bdstudios.videogenerator.video.JobStatus
import app.bdstudios.videogenerator.video.MorteraVideoAdapter
import app.bdstudios.videogenerator.video.VideoRequest
import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test

class NetworkTest {
    private lateinit var server: MockWebServer
    private lateinit var http: Http
    private lateinit var provider: Provider
    private val key = SecretKey.of("mrt-test-key-1234")

    @Before fun setUp() {
        server = MockWebServer().also { it.start() }
        http = Http(okhttp3.OkHttpClient())
        provider = Provider(id = "p1", name = "Tes", baseUrl = server.url("/v1").toString().trimEnd('/'), adapter = AdapterKind.MORTERA, keyHint = "1234", secret = key)
    }

    @After fun tearDown() = server.shutdown()

    private fun body(request: RecordedRequest) = JSONObject(request.body.readUtf8())

    @Test fun `models are read with a bearer key`() = runBlocking {
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """{"object":"list","data":[
                   {"id":"m/veo","display_name":"Veo","architecture":{"input_modalities":["text","image"],"output_modalities":["video"]},"generation_spec":{"duration":{"values":[5,8]},"aspect_ratio":{"values":["16:9"]}}},
                   {"id":"m/chat","architecture":{"input_modalities":["text"],"output_modalities":["text"]}}]}""",
            ),
        )
        val catalogue = app.bdstudios.videogenerator.discovery.MorteraCatalogue(http)
        val models = catalogue.models(provider, key)
        val request = server.takeRequest()
        assertThat(request.path).isEqualTo("/v1/models")
        assertThat(request.getHeader("Authorization")).isEqualTo("Bearer mrt-test-key-1234")
        assertThat(models.map { it.id }).containsExactly("m/veo", "m/chat")
        assertThat(models.first().category).isEqualTo(ModelCategory.VIDEO)
    }

    @Test fun `a catalogue that is not a list is reported as unavailable`() = runBlocking {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"models":"text only"}"""))
        val result = runCatching { app.bdstudios.videogenerator.discovery.MorteraCatalogue(http).models(provider, key) }
        assertThat(result.exceptionOrNull()).isInstanceOf(CatalogueUnavailable::class.java)
    }

    @Test fun `a rejected key is an auth error`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"message":"Invalid API key","code":"unauthorized"}}"""))
        val error = runCatching { app.bdstudios.videogenerator.discovery.MorteraCatalogue(http).models(provider, key) }.exceptionOrNull()
        assertThat((error as ApiException).error.kind).isEqualTo(ApiError.Kind.AUTH)
    }

    @Test fun `only supported fields are sent on create`() = runBlocking {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"id":"vid_1","status":"queued"}"""))
        val adapter = MorteraVideoAdapter(http)
        val state = adapter.create(provider, key, VideoRequest(model = "m/veo", prompt = "kucing berjalan", durationSec = 6, aspectRatio = "16:9"))
        val request = server.takeRequest()
        val json = body(request)
        assertThat(request.method).isEqualTo("POST")
        assertThat(request.path).isEqualTo("/v1/videos")
        assertThat(request.getHeader("Idempotency-Key")).isNotEmpty()
        assertThat(json.getString("model")).isEqualTo("m/veo")
        assertThat(json.getInt("duration")).isEqualTo(6)
        assertThat(json.getString("aspect_ratio")).isEqualTo("16:9")
        assertThat(json.has("resolution")).isFalse()
        assertThat(json.has("negative_prompt")).isFalse()
        assertThat(json.has("start_image")).isFalse()
        assertThat(state.taskId).isEqualTo("vid_1")
        assertThat(state.status).isEqualTo(JobStatus.PENDING)
    }

    @Test fun `start image travels as a data url`() = runBlocking {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"id":"vid_2","status":"queued"}"""))
        MorteraVideoAdapter(http).create(provider, key, VideoRequest(model = "m/veo", prompt = "p", startImage = byteArrayOf(1, 2, 3)))
        val json = body(server.takeRequest())
        assertThat(json.getJSONObject("start_image").getString("url")).startsWith("data:image/jpeg;base64,")
    }

    @Test fun `polling reads status and failure reason`() = runBlocking {
        val adapter = MorteraVideoAdapter(http)
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"id":"vid_3","status":"processing","progress":40}"""))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"id":"vid_3","status":"failed","error":{"message":"Konten ditolak"}}"""))
        val running = adapter.status(provider, key, "vid_3")
        assertThat(running.status).isEqualTo(JobStatus.PROCESSING)
        assertThat(running.progress).isEqualTo(40)
        val failed = adapter.status(provider, key, "vid_3")
        assertThat(failed.status).isEqualTo(JobStatus.FAILED)
        assertThat(failed.error).isEqualTo("Konten ditolak")
        assertThat(server.takeRequest().path).isEqualTo("/v1/videos/vid_3")
    }

    @Test fun `download streams the mp4`() = runBlocking {
        server.enqueue(MockResponse().setBody("MP4DATA"))
        val out = ByteArrayOutputStream()
        val bytes = MorteraVideoAdapter(http).download(provider, key, "vid_4", out) { }
        assertThat(bytes).isEqualTo(7)
        assertThat(out.toByteArray().toString(Charsets.UTF_8)).isEqualTo("MP4DATA")
        assertThat(server.takeRequest().path).isEqualTo("/v1/videos/vid_4/content")
    }

    @Test fun `rate limit carries the retry delay`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "9").setBody("""{"error":{"message":"Pelan sedikit","code":"rate_limited","isRetryable":true}}"""))
        val error = runCatching { MorteraVideoAdapter(http).status(provider, key, "v") }.exceptionOrNull() as ApiException
        assertThat(error.error.retryable).isTrue()
        assertThat(error.error.retryAfterSec).isEqualTo(9)
    }
}
