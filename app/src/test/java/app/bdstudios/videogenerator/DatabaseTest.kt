package app.bdstudios.videogenerator

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.bdstudios.videogenerator.data.AppDatabase
import app.bdstudios.videogenerator.data.JobEntity
import app.bdstudios.videogenerator.data.ModelEntity
import app.bdstudios.videogenerator.data.ProviderDraft
import app.bdstudios.videogenerator.data.ProviderEntity
import app.bdstudios.videogenerator.data.ProviderRepository
import app.bdstudios.videogenerator.security.KeyVault
import app.bdstudios.videogenerator.video.JobStatus
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Room storage: providers, catalogue and history. Runs on Robolectric (Android SQLite). */
@RunWith(RobolectricTestRunner::class)
class DatabaseTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: ProviderRepository
    private val vault = KeyVault(MemoryCipher())

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).allowMainThreadQueries().build()
        repo = ProviderRepository(db, vault)
    }

    @After fun tearDown() = db.close()

    @Test fun `the first provider becomes active and its key stays sealed`() = runBlocking {
        val id = repo.save(ProviderDraft(name = "Mortera", baseUrl = "https://mortera.cloud/v1/", newKey = "mrt-abcdef-4321"))!!
        val row = db.providers().byId(id)!!
        assertThat(row.isActive).isTrue()
        assertThat(row.baseUrl).isEqualTo("https://mortera.cloud/v1")
        assertThat(row.keyCipher).doesNotContain("mrt-abcdef-4321")
        assertThat(row.keyHint).isEqualTo("4321")
        assertThat(repo.withKey(id)!!.second.reveal()).isEqualTo("mrt-abcdef-4321")
        assertThat(repo.providers().first().single().keyHint).isEqualTo("4321")
    }

    @Test fun `a second provider is not active until chosen, and deleting the active one hands over`() = runBlocking {
        val a = repo.save(ProviderDraft(name = "A", baseUrl = "https://a.example.com/v1", newKey = "key-a-1111"))!!
        val b = repo.save(ProviderDraft(name = "B", baseUrl = "https://b.example.com/v1", newKey = "key-b-2222"))!!
        assertThat(db.providers().byId(b)!!.isActive).isFalse()
        repo.setActive(b)
        assertThat(repo.activeWithKey()!!.first.id).isEqualTo(b)
        repo.delete(b)
        assertThat(repo.activeWithKey()!!.first.id).isEqualTo(a)
        assertThat(db.providers().list()).hasSize(1)
    }

    @Test fun `editing without a new key keeps the old one`() = runBlocking {
        val id = repo.save(ProviderDraft(name = "A", baseUrl = "https://a.example.com/v1", newKey = "key-a-1111"))!!
        val before = db.providers().byId(id)!!.keyCipher
        repo.save(ProviderDraft(id = id, name = "A2", baseUrl = "https://a.example.com/v1"))
        assertThat(db.providers().byId(id)!!.keyCipher).isEqualTo(before)
        assertThat(db.providers().byId(id)!!.name).isEqualTo("A2")
    }

    @Test fun `catalogue rows are replaced and cleared with their provider`() = runBlocking {
        val id = repo.save(ProviderDraft(name = "A", baseUrl = "https://a.example.com/v1", newKey = "key-a-1111"))!!
        db.models().putAll(listOf(ModelEntity(id, "m1", "M1", "video", "text_to_video", "text", "video", "", "", "", "{}", "{}", null)))
        assertThat(db.models().forProvider(id)).hasSize(1)
        db.models().clear(id)
        assertThat(db.models().forProvider(id)).isEmpty()
    }

    @Test fun `history keeps the prompt and status without any key`() = runBlocking {
        db.jobs().put(JobEntity("j1", "p1", "Mortera", "m/veo", "Veo", "prompt rahasia", null, "{}", JobStatus.PROCESSING.name, createdAt = 1, updatedAt = 1))
        db.jobs().put(JobEntity("j2", "p1", "Mortera", "m/veo", "Veo", "p2", null, "{}", JobStatus.COMPLETED.name, createdAt = 2, updatedAt = 2))
        assertThat(db.jobs().running().map { it.id }).containsExactly("j1")
        assertThat(db.jobs().recent(1).first().single().id).isEqualTo("j2")
        assertThat(db.jobs().byId("j1").toString()).doesNotContain("mrt-")
    }
}
