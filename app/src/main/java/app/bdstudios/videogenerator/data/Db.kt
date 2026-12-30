package app.bdstudios.videogenerator.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * One API the person brought: where it is, the key (encrypted, never in
 * clear text), which adapter speaks to it, and how the last check went.
 */
@Entity(tableName = "providers")
data class ProviderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val baseUrl: String,
    val adapter: String,
    val keyCipher: String,
    val keyHint: String,
    val isActive: Boolean = false,
    val createdAt: Long,
    val lastCheckAt: Long? = null,
    val lastCheckOk: Boolean? = null,
    val lastCheckNote: String? = null,
    val balanceText: String? = null,
    val modelsRefreshedAt: Long? = null,
    val modelCount: Int = 0,
)

/** A model from a provider's catalogue, as the provider described it. */
@Entity(tableName = "models", primaryKeys = ["providerId", "id"])
data class ModelEntity(
    val providerId: String,
    val id: String,
    val name: String,
    val category: String,
    val capabilities: String,
    val inputModalities: String,
    val outputModalities: String,
    val parameters: String,
    val resolutions: String,
    val ratios: String,
    val durations: String,
    val spec: String,
    val priceText: String?,
)

/**
 * One generation: what was asked, who was asked, and how far it got. No key
 * is ever written here.
 */
@Entity(tableName = "jobs")
data class JobEntity(
    @PrimaryKey val id: String,
    val providerId: String,
    val providerName: String,
    val modelId: String,
    val modelName: String,
    val prompt: String,
    val negative: String?,
    val params: String,
    val status: String,
    val progress: Int? = null,
    val taskId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val finishedAt: Long? = null,
    val localPath: String? = null,
    val thumbPath: String? = null,
    val remoteUrl: String? = null,
    val durationSec: Int? = null,
    val sizeBytes: Long? = null,
    val error: String? = null,
    val estimateText: String? = null,
    val cancelRequested: Boolean = false,
)

@Dao
interface ProviderDao {
    @Query("SELECT * FROM providers ORDER BY createdAt")
    fun all(): Flow<List<ProviderEntity>>

    @Query("SELECT * FROM providers ORDER BY createdAt")
    suspend fun list(): List<ProviderEntity>

    @Query("SELECT * FROM providers WHERE isActive = 1 LIMIT 1")
    fun activeFlow(): Flow<ProviderEntity?>

    @Query("SELECT * FROM providers WHERE isActive = 1 LIMIT 1")
    suspend fun active(): ProviderEntity?

    @Query("SELECT * FROM providers WHERE id = :id")
    suspend fun byId(id: String): ProviderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(provider: ProviderEntity)

    @Query("UPDATE providers SET isActive = 0")
    suspend fun clearActive()

    @Query("DELETE FROM providers WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ModelDao {
    @Query("SELECT * FROM models ORDER BY name COLLATE NOCASE")
    fun all(): Flow<List<ModelEntity>>

    @Query("SELECT * FROM models WHERE providerId = :providerId")
    suspend fun forProvider(providerId: String): List<ModelEntity>

    @Query("SELECT * FROM models WHERE providerId = :providerId AND id = :id")
    suspend fun find(providerId: String, id: String): ModelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putAll(models: List<ModelEntity>)

    @Query("DELETE FROM models WHERE providerId = :providerId")
    suspend fun clear(providerId: String)
}

@Dao
interface JobDao {
    @Query("SELECT * FROM jobs ORDER BY createdAt DESC")
    fun all(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs ORDER BY createdAt DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE id = :id")
    suspend fun byId(id: String): JobEntity?

    @Query("SELECT * FROM jobs WHERE id = :id")
    fun flow(id: String): Flow<JobEntity?>

    @Query("SELECT * FROM jobs WHERE status IN ('PENDING', 'PROCESSING', 'DOWNLOADING')")
    suspend fun running(): List<JobEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(job: JobEntity)

    @Query("DELETE FROM jobs WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(entities = [ProviderEntity::class, ModelEntity::class, JobEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun providers(): ProviderDao
    abstract fun models(): ModelDao
    abstract fun jobs(): JobDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "bd-video-generator.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
