package app.bdstudios.videogenerator.video

import app.bdstudios.videogenerator.data.JobEntity
import app.bdstudios.videogenerator.data.ProviderEntity
import app.bdstudios.videogenerator.security.SecretKey
import java.io.File

/**
 * What [JobEngine] needs from storage. Room and the app's folders implement
 * these; tests use in-memory stand-ins, so the engine can be exercised
 * without a phone.
 */
interface JobStore {
    suspend fun byId(id: String): JobEntity?
    suspend fun put(job: JobEntity)
}

interface ProviderStore {
    /** The provider with its key opened, or null when it is gone or the key no longer opens. */
    suspend fun withKey(id: String): Pair<ProviderEntity, SecretKey>?
}

interface FileStore {
    fun video(jobId: String): File
    fun thumb(jobId: String): File
    /** A file for the download before it is moved into place. */
    fun part(jobId: String): File
    fun cleanInputs(jobId: String)
}

/** What the engine learns from a finished video file. */
data class MediaInfo(val durationSec: Int? = null)
