package app.bdstudios.videogenerator

import android.app.Application
import app.bdstudios.videogenerator.data.AppDatabase
import app.bdstudios.videogenerator.data.JobFiles
import app.bdstudios.videogenerator.data.JobRepository
import app.bdstudios.videogenerator.data.ModelRepository
import app.bdstudios.videogenerator.data.ProviderRepository
import app.bdstudios.videogenerator.data.RefLibrary
import app.bdstudios.videogenerator.data.Settings
import app.bdstudios.videogenerator.net.Http
import app.bdstudios.videogenerator.security.KeyVault
import app.bdstudios.videogenerator.security.KeystoreCipher
import app.bdstudios.videogenerator.video.JobEngine
import app.bdstudios.videogenerator.video.JobScheduler
import app.bdstudios.videogenerator.video.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** One place that owns the database, the vault and the HTTP client, made once per process. */
open class BdApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase by lazy { AppDatabase.build(this) }
    val vault: KeyVault by lazy { KeyVault(KeystoreCipher()) }
    val http: Http by lazy { Http() }
    val settings: Settings by lazy { Settings(this) }
    val files: JobFiles by lazy { JobFiles(this) }
    val providers: ProviderRepository by lazy { ProviderRepository(database, vault) }
    val models: ModelRepository by lazy { ModelRepository(database) }
    val jobs: JobRepository by lazy { JobRepository(database) }
    val refs: RefLibrary by lazy { RefLibrary(this) }

    private val notifier by lazy { Notifier(this, settings) }

    fun engine(): JobEngine = JobEngine(
        jobs = jobs,
        providers = providers,
        http = http,
        files = files,
        pollSeconds = { settings.pollSeconds },
        onFinished = { job -> notifier.finished(job) },
    )

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        appScope.launch { runCatching { refs.cleanup() } }
        // A task that was under way when the app was closed carries on.
        appScope.launch {
            runCatching {
                database.jobs().running().forEach { JobScheduler.enqueue(this@BdApp, it.id) }
            }
        }
    }
}
