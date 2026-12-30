package app.bdstudios.videogenerator

import app.bdstudios.videogenerator.discovery.Cap
import app.bdstudios.videogenerator.discovery.GenerationSpec
import app.bdstudios.videogenerator.discovery.ModelCategory
import app.bdstudios.videogenerator.discovery.ModelMapper
import app.bdstudios.videogenerator.net.AdapterKind
import app.bdstudios.videogenerator.net.ApiError
import app.bdstudios.videogenerator.net.Endpoints
import app.bdstudios.videogenerator.security.KeyVault
import app.bdstudios.videogenerator.security.SecretCipher
import app.bdstudios.videogenerator.security.SecretKey
import com.google.common.truth.Truth.assertThat
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject
import org.junit.Test

/** AES-GCM with an in-memory key, the same construction as the Keystore cipher. */
class MemoryCipher : SecretCipher {
    private val key = KeyGenerator.getInstance("AES", "SunJCE").apply { init(256) }.generateKey()
    private val random = SecureRandom.getInstance("SHA1PRNG")

    override fun encrypt(plain: ByteArray): ByteArray {
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding", "SunJCE")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        return iv + cipher.doFinal(plain)
    }

    override fun decrypt(stored: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding", "SunJCE")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, stored.copyOfRange(0, 12)))
        return cipher.doFinal(stored, 12, stored.size - 12)
    }
}

class EndpointsTest {
    @Test fun `mortera root gets v1`() {
        assertThat(Endpoints.root("https://mortera.cloud")).isEqualTo("https://mortera.cloud/v1")
        assertThat(Endpoints.root("https://mortera.cloud/")).isEqualTo("https://mortera.cloud/v1")
        assertThat(Endpoints.root("https://mortera.cloud/v1")).isEqualTo("https://mortera.cloud/v1")
    }

    @Test fun `other roots are kept as typed`() {
        assertThat(Endpoints.root("https://api.example.com/v1/")).isEqualTo("https://api.example.com/v1")
        assertThat(Endpoints.root("https://gw.example.com/openai")).isEqualTo("https://gw.example.com/openai")
    }

    @Test fun `adapter is detected from the host`() {
        assertThat(Endpoints.detect("https://mortera.cloud/v1")).isEqualTo(AdapterKind.MORTERA)
        assertThat(Endpoints.detect("https://api.openai.com/v1")).isEqualTo(AdapterKind.OPENAI)
    }

    @Test fun `http is refused`() {
        assertThat(Endpoints.problem("http://mortera.cloud")).isEqualTo("api_bad_url")
        assertThat(Endpoints.problem("https://mortera.cloud")).isNull()
    }
}

class KeyVaultTest {
    @Test fun `round trip keeps the key and stores no plain text`() {
        val vault = KeyVault(MemoryCipher())
        val sealed = vault.seal(SecretKey.of("mrt-abc123-secret"))
        assertThat(sealed).startsWith("v1:")
        assertThat(sealed).doesNotContain("secret")
        assertThat(vault.open(sealed)!!.reveal()).isEqualTo("mrt-abc123-secret")
    }

    @Test fun `a tampered value opens nothing`() {
        val vault = KeyVault(MemoryCipher())
        val sealed = vault.seal(SecretKey.of("mrt-abc123-secret"))
        val tampered = sealed.dropLast(2) + if (sealed.endsWith("AA")) "BB" else "AA"
        assertThat(vault.open(tampered)).isNull()
        assertThat(vault.open("garbage")).isNull()
    }

    @Test fun `the key never prints and shows only its tail`() {
        val key = SecretKey.of("mrt-0123456789abcd")
        assertThat(key.toString()).isEqualTo("SecretKey(***)")
        assertThat(key.hint).isEqualTo("abcd")
    }
}

class ApiErrorTest {
    @Test fun `openai error shape`() {
        val error = ApiError.from(429, """{"error":{"message":"Terlalu cepat","type":"rate_limited","code":"rate_limited","isRetryable":true}}""", 7)
        assertThat(error.kind).isEqualTo(ApiError.Kind.RATE_LIMIT)
        assertThat(error.retryable).isTrue()
        assertThat(error.retryAfterSec).isEqualTo(7)
        assertThat(error.friendly).isEqualTo("Terlalu cepat")
    }

    @Test fun `401 is an auth problem and not retried`() {
        val error = ApiError.from(401, """{"error":{"message":"Invalid API key"}}""")
        assertThat(error.kind).isEqualTo(ApiError.Kind.AUTH)
        assertThat(error.retryable).isFalse()
    }

    @Test fun `non json body still maps by status`() {
        assertThat(ApiError.from(502, "<html>bad gateway</html>").kind).isEqualTo(ApiError.Kind.SERVER)
        assertThat(ApiError.from(402, "").kind).isEqualTo(ApiError.Kind.QUOTA)
        assertThat(ApiError.from(503, "").kind).isEqualTo(ApiError.Kind.UNAVAILABLE)
    }
}

class GenerationSpecTest {
    private val model = JSONObject(
        """
        {"id":"m/video-pro","display_name":"Video Pro","owned_by":"mortera",
         "architecture":{"input_modalities":["text","image"],"output_modalities":["video"]},
         "generation_spec":{
           "duration":{"values":[4,6,8],"min":2,"max":12,"default":6},
           "aspect_ratio":{"values":["16:9","9:16"]},
           "resolution":{"values":["720p","1080p"]},
           "fps":{"max":30},
           "seed":true,
           "generate_audio":true,
           "reference_images":{"max":3},
           "start_image":true,
           "pricing":{"unit":"second","per_tier":{"720p":3500,"1080p":7000}}}}
        """,
    )

    @Test fun `spec values are read from the provider`() {
        val spec = GenerationSpec.fromModel(model)
        assertThat(spec.durations).containsExactly(4, 6, 8)
        assertThat(spec.durationMin).isEqualTo(2)
        assertThat(spec.durationMax).isEqualTo(12)
        assertThat(spec.durationDefault).isEqualTo(6)
        assertThat(spec.ratios).containsExactly("16:9", "9:16")
        assertThat(spec.resolutions).containsExactly("720p", "1080p")
        assertThat(spec.fpsMax).isEqualTo(30)
        assertThat(spec.seed).isTrue()
        assertThat(spec.audio).isTrue()
        assertThat(spec.startImage).isTrue()
        assertThat(spec.maxReferenceImages).isEqualTo(3)
        assertThat(spec.rateUnit).isEqualTo("second")
        assertThat(spec.rates.map { it.tier }).containsExactly("720p", "1080p")
    }

    @Test fun `mortera entry becomes a video model with its capabilities`() {
        val info = ModelMapper.fromMortera("p1", model)!!
        assertThat(info.category).isEqualTo(ModelCategory.VIDEO)
        assertThat(info.caps).containsAtLeast(Cap.TEXT_TO_VIDEO, Cap.START_IMAGE, Cap.REFERENCE_IMAGES, Cap.DURATION, Cap.RESOLUTION, Cap.ASPECT_RATIO, Cap.FPS, Cap.SEED, Cap.AUDIO)
        assertThat(info.caps).doesNotContain(Cap.END_IMAGE)
        assertThat(info.priceText).contains("Rp 3.500/dtk")
        assertThat(info.name).isEqualTo("Video Pro")
    }

    @Test fun `a model without a spec offers no video parameters`() {
        val plain = JSONObject("""{"id":"m/chat","architecture":{"input_modalities":["text"],"output_modalities":["text"]},"capabilities":{"reasoning":true},"pricing":{"price_per_1m_idr":{"in":1000,"out":2000,"cache":0}}}""")
        val info = ModelMapper.fromMortera("p1", plain)!!
        assertThat(info.category).isEqualTo(ModelCategory.TEXT)
        assertThat(info.caps).containsExactly(Cap.REASONING)
        assertThat(info.priceText).contains("Rp 1.000")
    }
}

class CategorizeTest {
    @Test fun `categories from modalities and ids`() {
        assertThat(ModelMapper.categorize("x", listOf("text"), listOf("video"))).isEqualTo(ModelCategory.VIDEO)
        assertThat(ModelMapper.categorize("x", listOf("text"), listOf("image"))).isEqualTo(ModelCategory.IMAGE)
        assertThat(ModelMapper.categorize("x", listOf("text"), listOf("image", "text"))).isEqualTo(ModelCategory.MULTIMODAL)
        assertThat(ModelMapper.categorize("openai/tts-1", emptyList(), emptyList())).isEqualTo(ModelCategory.TTS)
        assertThat(ModelMapper.categorize("openai/whisper-1", emptyList(), emptyList())).isEqualTo(ModelCategory.STT)
        assertThat(ModelMapper.categorize("kling-v2", emptyList(), emptyList())).isEqualTo(ModelCategory.VIDEO)
        assertThat(ModelMapper.categorize("gpt-4o-mini", emptyList(), emptyList())).isEqualTo(ModelCategory.TEXT)
    }
}

