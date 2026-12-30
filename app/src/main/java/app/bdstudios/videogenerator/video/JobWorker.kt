package app.bdstudios.videogenerator.video

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.content.ContentValues
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.data.JobEntity
import app.bdstudios.videogenerator.data.Settings
import app.bdstudios.videogenerator.ui.MainActivity
import java.io.File
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/**
 * Runs one job for as long as WorkManager lets a normal worker run (under
 * ten minutes), then hands back to WorkManager with a backoff so a long
 * generation is never cut off by the phone sleeping. Each pass reads and
 * writes the job row, so nothing is lost if the process dies.
 */
class JobWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as BdApp
        val jobId = inputData.getString(KEY_JOB_ID) ?: return Result.failure()
        val engine = app.engine()
        val deadline = System.currentTimeMillis() + WORK_WINDOW_MS
        while (!isStopped) {
            val step = engine.step(jobId, mayDownload = !app.settings.wifiOnly || onWifi())
            val waitMs = when (step) {
                Step.Finished -> return Result.success()
                is Step.Wait -> step.seconds * 1000
                is Step.Retry -> if (step.reason == WAIT_WIFI) return Result.retry() else step.seconds * 1000
            }
            if (System.currentTimeMillis() + waitMs > deadline) return Result.retry()
            delay(waitMs)
        }
        return Result.retry()
    }

    private fun onWifi(): Boolean {
        val manager = getApplicationContext().getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    companion object {
        const val KEY_JOB_ID = "job_id"
        private const val WORK_WINDOW_MS = 8L * 60 * 1000
        private const val WAIT_WIFI = "Menunggu Wi-Fi"
    }
}

/** Queues jobs, one work item per job, never two for the same job. */
object JobScheduler {
    fun enqueue(context: Context, jobId: String, onlyWifi: Boolean = Settings(context).wifiOnly): Unit {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (onlyWifi) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<JobWorker>()
            .setInputData(androidx.work.workDataOf(JobWorker.KEY_JOB_ID to jobId))
            .setConstraints(constraints)
            .setBackoffCriteria(androidx.work.BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("job-$jobId", ExistingWorkPolicy.KEEP, request)
    }
}

/** "Video selesai" / "Video gagal" once a job reaches its end. */
class Notifier(private val context: Context, private val settings: Settings) {

    fun finished(job: JobEntity): Unit {
        if (!settings.notify) return
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context,
            job.id.hashCode(),
            Intent(context, MainActivity::class.java).setData(Uri.parse("bdvg://history/${job.id}")).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val done = job.status == JobStatus.COMPLETED.name
        val text = if (done) job.prompt.take(120) else (job.error ?: "").take(160)
        val notification: Notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_bd)
            .setContentTitle(context.getString(if (done) R.string.notif_done_title else R.string.notif_failed_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(job.id.hashCode(), notification) }
    }

    companion object {
        const val CHANNEL = "bdvg_status"
    }
}

/** Copies a finished video into the phone's gallery, Videos/BD Video Generator. */
object MediaSaver {
    private const val FOLDER = "BD Video Generator"

    /** Returns a content URI, or null when the gallery refused. */
    fun save(context: Context, video: File, displayName: String): Uri? {
        return try {
        val resolver = context.contentResolver
        val name = displayName.take(60).replace(Regex("[\\\\/:*?\"<>|\\n]"), "_").ifBlank { "BD Video" }
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, "$name.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/$FOLDER")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out -> video.inputStream().use { it.copyTo(out) } } ?: return null
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            val folder = File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MOVIES), FOLDER).apply { mkdirs() }
            val target = File(folder, "$name.mp4")
            video.copyTo(target, overwrite = true)
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        } catch (_: Exception) {
            null
        }
    }
}
