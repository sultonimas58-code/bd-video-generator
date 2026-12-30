package app.bdstudios.videogenerator.data

import app.bdstudios.videogenerator.discovery.ModelCategory
import app.bdstudios.videogenerator.discovery.ModelInfo
import app.bdstudios.videogenerator.net.AdapterKind
import app.bdstudios.videogenerator.net.Provider
import app.bdstudios.videogenerator.net.toProvider
import app.bdstudios.videogenerator.security.KeyVault
import app.bdstudios.videogenerator.security.SecretKey
import app.bdstudios.videogenerator.video.JobStore
import app.bdstudios.videogenerator.video.ProviderStore
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** What a provider edit asked for; [newKey] is null when the saved key stays. */
data class ProviderDraft(
    val id: String? = null,
    val name: String,
    val baseUrl: String,
    val adapter: AdapterKind = AdapterKind.AUTO,
    val newKey: String? = null,
)

class ProviderRepository(private val db: AppDatabase, private val vault: KeyVault) : ProviderStore {

    /** The providers for screens; the key is not opened for listing. */
    fun providers(): Flow<List<Provider>> = db.providers().all().map { list -> list.map { it.toProvider(null) } }

    /** The stored rows, for editing; the key stays sealed. */
    fun entities(): Flow<List<ProviderEntity>> = db.providers().all()

    fun active(): Flow<Provider?> = db.providers().activeFlow().map { it?.toProvider(null) }

    suspend fun byId(id: String): ProviderEntity? = db.providers().byId(id)

    suspend fun secret(entity: ProviderEntity): SecretKey? = vault.open(entity.keyCipher)

    /** The active provider with its key open, or null when there is none or the vault no longer opens it. */
    suspend fun activeWithKey(): Pair<ProviderEntity, SecretKey>? {
        val entity = db.providers().active() ?: return null
        val key = secret(entity) ?: return null
        return entity to key
    }

    override suspend fun withKey(id: String): Pair<ProviderEntity, SecretKey>? {
        val entity = db.providers().byId(id) ?: return null
        val key = secret(entity) ?: return null
        return entity to key
    }

    /** Saves a provider; the first one saved becomes active. Returns its id, or null when a new key was missing. */
    suspend fun save(draft: ProviderDraft): String? {
        val existing = draft.id?.let { db.providers().byId(it) }
        val sealed = when {
            draft.newKey != null -> vault.seal(SecretKey.of(draft.newKey))
            existing != null -> existing.keyCipher
            else -> return null
        }
        val hint = when {
            draft.newKey != null -> SecretKey.of(draft.newKey).hint
            existing != null -> existing.keyHint
            else -> ""
        }
        val id = existing?.id ?: UUID.randomUUID().toString()
        val first = existing == null && db.providers().list().isEmpty()
        db.providers().put(
            (existing ?: ProviderEntity(id, "", "", "auto", sealed, hint, createdAt = System.currentTimeMillis())).copy(
                name = draft.name.trim(),
                baseUrl = draft.baseUrl.trim().trimEnd('/'),
                adapter = draft.adapter.key,
                keyCipher = sealed,
                keyHint = hint,
                isActive = existing?.isActive ?: first,
                // A new key or URL makes the last check stale.
                lastCheckOk = if (existing != null && draft.newKey == null && existing.baseUrl == draft.baseUrl.trim().trimEnd('/')) existing.lastCheckOk else null,
                balanceText = if (draft.newKey == null) existing?.balanceText else null,
            ),
        )
        return id
    }

    suspend fun setActive(id: String) {
        db.providers().clearActive()
        db.providers().byId(id)?.let { db.providers().put(it.copy(isActive = true)) }
    }

    suspend fun delete(id: String) {
        val wasActive = db.providers().byId(id)?.isActive == true
        db.providers().delete(id)
        db.models().clear(id)
        if (wasActive) db.providers().list().firstOrNull()?.let { db.providers().put(it.copy(isActive = true)) }
    }

    suspend fun recordCheck(id: String, ok: Boolean, note: String, balance: String?) {
        val entity = db.providers().byId(id) ?: return
        db.providers().put(entity.copy(lastCheckAt = System.currentTimeMillis(), lastCheckOk = ok, lastCheckNote = note, balanceText = balance ?: entity.balanceText))
    }

    suspend fun recordRefresh(id: String, count: Int) {
        val entity = db.providers().byId(id) ?: return
        db.providers().put(entity.copy(modelsRefreshedAt = System.currentTimeMillis(), modelCount = count))
    }
}

class ModelRepository(private val db: AppDatabase) {
    fun all(): Flow<List<ModelEntity>> = db.models().all()

    fun video(): Flow<List<ModelEntity>> = db.models().all().map { list -> list.filter { it.category == ModelCategory.VIDEO.key } }

    suspend fun forProvider(providerId: String): List<ModelEntity> = db.models().forProvider(providerId)

    suspend fun find(providerId: String, id: String): ModelEntity? = db.models().find(providerId, id)

    /** Replaces a provider's catalogue in one step, so a refresh never leaves half of two catalogues. */
    suspend fun replace(providerId: String, models: List<ModelInfo>) {
        db.models().clear(providerId)
        db.models().putAll(models.map { it.toEntity() })
    }
}

class JobRepository(private val db: AppDatabase) : JobStore {
    fun all(): Flow<List<JobEntity>> = db.jobs().all()

    fun recent(limit: Int): Flow<List<JobEntity>> = db.jobs().recent(limit)

    fun flow(id: String): Flow<JobEntity?> = db.jobs().flow(id)

    override suspend fun byId(id: String): JobEntity? = db.jobs().byId(id)

    suspend fun running(): List<JobEntity> = db.jobs().running()

    override suspend fun put(job: JobEntity) = db.jobs().put(job)

    suspend fun delete(id: String) = db.jobs().delete(id)
}
