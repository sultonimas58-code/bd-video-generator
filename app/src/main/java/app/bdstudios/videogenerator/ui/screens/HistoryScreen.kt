package app.bdstudios.videogenerator.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.data.JobEntity
import app.bdstudios.videogenerator.ui.BdCard
import app.bdstudios.videogenerator.ui.BdHeader
import app.bdstudios.videogenerator.ui.ConfirmDialog
import app.bdstudios.videogenerator.ui.EmptyState
import app.bdstudios.videogenerator.ui.JobLines
import app.bdstudios.videogenerator.ui.PlayGlyph
import app.bdstudios.videogenerator.ui.durationText
import app.bdstudios.videogenerator.ui.player.PlayerActivity
import app.bdstudios.videogenerator.ui.theme.bd
import app.bdstudios.videogenerator.video.JobScheduler
import app.bdstudios.videogenerator.video.JobStatus
import app.bdstudios.videogenerator.video.MediaSaver
import coil.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HistoryScreen(app: BdApp, onOpenApi: () -> Unit) {
    val jobs by app.jobs.all().collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var deleting by remember { mutableStateOf<JobEntity?>(null) }
    var cancelling by remember { mutableStateOf<JobEntity?>(null) }
    val saved = stringResource(R.string.history_saved)
    val notDownloaded = stringResource(R.string.history_not_downloaded)
    val requeued = stringResource(R.string.history_requeued)

    fun say(message: String) = scope.launch { snackbar.showSnackbar(message) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { BdHeader(title = stringResource(R.string.history_title), subtitle = "${jobs.size} item") }
            if (jobs.isEmpty()) item { EmptyState(stringResource(R.string.history_empty)) }
            items(jobs, key = { it.id }) { job ->
                val file = job.localPath?.let(::File)?.takeIf { it.isFile }
                BdCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(width = 108.dp, height = 64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bd.field),
                            contentAlignment = Alignment.Center,
                        ) {
                            val thumb = job.thumbPath?.let(::File)?.takeIf { it.isFile }
                            if (thumb != null) AsyncImage(
                                model = thumb,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (file != null) PlayGlyph(32)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            JobLines(job)
                            durationText(job.durationSec)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = bd.fgDim) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (file != null) {
                            IconButton(onClick = { context.startActivity(PlayerActivity.intent(context, file.absolutePath, job.modelName)) }) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.history_play), tint = bd.accent)
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    val uri = withContext(Dispatchers.IO) { MediaSaver.save(context, file, job.prompt.take(40).ifBlank { job.modelName }) }
                                    say(if (uri != null) saved else notDownloaded)
                                }
                            }) { Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.history_download), tint = bd.fgMuted) }
                            IconButton(onClick = {
                                val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                                        job.modelName,
                                    ),
                                )
                            }) { Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.history_share), tint = bd.fgMuted) }
                        }
                        val status = JobStatus.of(job.status)
                        if (!status.terminal) {
                            IconButton(onClick = { cancelling = job }) { Icon(Icons.Filled.Cancel, contentDescription = stringResource(R.string.history_cancel), tint = bd.warn) }
                        }
                        if (status == JobStatus.FAILED) {
                            IconButton(onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        app.database.jobs().put(job.copy(status = JobStatus.PENDING.name, error = null, finishedAt = null, cancelRequested = false, localPath = null, updatedAt = System.currentTimeMillis()))
                                    }
                                    JobScheduler.enqueue(context, job.id)
                                    say(requeued)
                                }
                            }) { Icon(Icons.Filled.Replay, contentDescription = stringResource(R.string.history_retry), tint = bd.accent) }
                        }
                        IconButton(onClick = { deleting = job }) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.history_delete), tint = bd.danger) }
                    }
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }

    deleting?.let { job ->
        ConfirmDialog(
            title = stringResource(R.string.history_delete),
            text = stringResource(R.string.history_delete_confirm),
            confirm = stringResource(R.string.history_delete),
            danger = true,
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                scope.launch {
                    withContext(Dispatchers.IO) {
                        app.files.delete(job.id)
                        app.jobs.delete(job.id)
                    }
                }
            },
        )
    }
    cancelling?.let { job ->
        ConfirmDialog(
            title = stringResource(R.string.history_cancel),
            text = "Tugas akan dihentikan di HP ini. Mortera Cloud tidak menyediakan pembatalan tugas video; saldo yang ditahan otomatis dilepas paling lambat 2 jam.",
            confirm = stringResource(R.string.history_cancel),
            onDismiss = { cancelling = null },
            onConfirm = {
                cancelling = null
                scope.launch {
                    withContext(Dispatchers.IO) {
                        app.database.jobs().put(job.copy(status = JobStatus.CANCELLED.name, cancelRequested = true, finishedAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()))
                    }
                }
            },
        )
    }
}

