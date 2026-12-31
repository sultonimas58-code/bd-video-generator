package app.bdstudios.videogenerator.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.data.JobEntity
import app.bdstudios.videogenerator.discovery.ModelCategory
import app.bdstudios.videogenerator.discovery.ModelInfo
import app.bdstudios.videogenerator.ui.BdButton
import app.bdstudios.videogenerator.ui.BdCard
import app.bdstudios.videogenerator.ui.BdField
import app.bdstudios.videogenerator.ui.BdHeader
import app.bdstudios.videogenerator.ui.BdTextButton
import app.bdstudios.videogenerator.ui.CatalogActions
import app.bdstudios.videogenerator.ui.DropdownField
import app.bdstudios.videogenerator.ui.Option
import app.bdstudios.videogenerator.ui.Pill
import app.bdstudios.videogenerator.ui.PlayGlyph
import app.bdstudios.videogenerator.ui.SectionTitle
import app.bdstudios.videogenerator.ui.durationText
import app.bdstudios.videogenerator.ui.player.PlayerActivity
import app.bdstudios.videogenerator.ui.theme.bd
import app.bdstudios.videogenerator.video.Estimate
import app.bdstudios.videogenerator.video.JobLauncher
import app.bdstudios.videogenerator.video.JobStatus
import app.bdstudios.videogenerator.video.VideoForm
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_REFS = 10
private const val MAX_REF_VIDEOS = 3
private val DURATIONS = listOf(10, 15, 20, 30)
private val RESOLUTIONS = listOf("480p", "720p", "1080p")
private val DEFAULT_RATIOS = listOf("9:16", "16:9", "1:1", "3:4", "4:3", "21:9")

/** The model's own ratios first, then the common ones it did not list. */
private fun ratiosFor(info: ModelInfo): List<String> = (info.ratios + DEFAULT_RATIOS).map { it.trim() }.filter { ':' in it }.distinct()

/** The 10/15/20/30 choices this model accepts; all four when it says nothing. */
private fun durationsFor(info: ModelInfo): List<Int> = when {
    info.durations.isNotEmpty() -> info.durations.filter { it in DURATIONS }.ifEmpty { DURATIONS }
    info.durationMax != null -> {
        val min = info.durationMin ?: 1
        DURATIONS.filter { it in min..info.durationMax }.ifEmpty { DURATIONS }
    }
    else -> DURATIONS
}

private fun resolutionsFor(info: ModelInfo): List<String> {
    val own = info.resolutions.filter { 'x' !in it }
    if (own.isEmpty()) return RESOLUTIONS
    return (RESOLUTIONS.filter { r -> own.any { it.equals(r, ignoreCase = true) } } + own).distinct()
}

/**
 * One page for every video model, from every connected provider. With a start image
 * it is image to video, with none text to video; the API takes the same fields either way.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeneratorScreen(app: BdApp, initialModel: String, initialProvider: String, onOpenApi: () -> Unit, onOpenHistory: () -> Unit) {
    val providers by app.providers.providers().collectAsStateWithLifecycle(initialValue = emptyList())
    val allModels by app.models.all().collectAsStateWithLifecycle(initialValue = emptyList())
    val providerIds = remember(providers) { providers.map { it.id }.toSet() }
    val providersById = remember(providers) { providers.associateBy { it.id } }
    val videoModels = remember(allModels, providerIds) {
        allModels.filter { it.providerId in providerIds && ModelCategory.of(it.category) == ModelCategory.VIDEO }.map { ModelInfo.of(it) }
    }
    var modelKey by remember { mutableStateOf(initialModel.takeIf { it.isNotBlank() }?.let { "$initialProvider/$it" }) }
    val selected = videoModels.firstOrNull { "${it.providerId}/${it.id}" == modelKey }
        ?: videoModels.firstOrNull { it.providerId == initialProvider && it.id == initialModel }
        ?: videoModels.firstOrNull { it.providerId == providersById.values.firstOrNull { p -> p.isActive }?.id }
        ?: videoModels.firstOrNull()
    val provider = selected?.let { providersById[it.providerId] }
    val info = selected
    val key = selected?.let { "${it.providerId}/${it.id}" }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val catalogueEmpty = allModels.isEmpty()
    LaunchedEffect(catalogueEmpty) {
        if (catalogueEmpty && providers.any { it.modelCount > 0 }) {
            providers.filter { it.modelCount > 0 }.forEach { p -> withContext(Dispatchers.IO) { CatalogActions.refresh(app, p.id) } }
        }
    }

    var prompt by remember(key) { mutableStateOf("") }
    var start by remember(key) { mutableStateOf<Uri?>(null) }
    var end by remember(key) { mutableStateOf<Uri?>(null) }
    var refs by remember(key) { mutableStateOf<List<Uri>>(emptyList()) }
    var refVideos by remember(key) { mutableStateOf<List<Uri>>(emptyList()) }
    var duration by remember(key) { mutableStateOf(info?.let { durationsFor(it).firstOrNull() }) }
    var ratio by remember(key) { mutableStateOf<String?>(null) }
    var resolution by remember(key) { mutableStateOf(info?.let { resolutionsFor(it).firstOrNull() }) }
    var previewId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { }
    val pickStart = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) start = uri }
    val pickEnd = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) end = uri }
    val pickRefs = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_REFS)) { uris ->
        if (uris.isNotEmpty()) refs = (refs + uris).distinct().take(MAX_REFS)
    }
    val pickVideos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_REF_VIDEOS)) { uris ->
        if (uris.isNotEmpty()) refVideos = (refVideos + uris).distinct().take(MAX_REF_VIDEOS)
    }
    pickImage // keeps the launcher referenced for older Compose versions

    val modelOptions = videoModels.map { m ->
        val name = providersById[m.providerId]?.name
        Option("${m.providerId}/${m.id}", if (name != null) "$name · ${m.name}" else m.name)
    }
    val modeLabel = when {
        start != null && end != null -> stringResource(R.string.gen_mode_i2v_ends)
        start != null -> stringResource(R.string.gen_mode_i2v)
        else -> stringResource(R.string.gen_mode_t2v)
    }
    val canSubmit = provider != null && info != null

    fun refresh() {
        scope.launch {
            refreshing = true
            val targets = if (provider != null) listOf(provider.id) else providers.map { it.id }
            targets.forEach { id -> withContext(Dispatchers.IO) { CatalogActions.refresh(app, id) } }
            refreshing = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            item { BdHeader(title = stringResource(R.string.gen_title), subtitle = "AI Cinematic Studio") }

            if (provider == null || info == null) {
                item {
                    BdCard(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.gen_no_models), color = bd.fgMuted)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            BdButton(text = stringResource(R.string.home_connect), icon = Icons.Filled.Cloud, onClick = onOpenApi)
                            BdTextButton(text = stringResource(R.string.api_refresh), icon = Icons.Filled.Refresh, enabled = !refreshing, onClick = { refresh() })
                        }
                    }
                }
                return@LazyColumn
            }

            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(modeLabel, selected = true)
                        Pill("${stringResource(R.string.account_models)}: ${videoModels.size}", color = bd.green)
                    }
                    DropdownField(
                        label = stringResource(R.string.gen_model),
                        options = modelOptions,
                        selected = key,
                        onSelect = { modelKey = it },
                    )

                    // Prompt: no length limit.
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bd.panel).padding(4.dp)) {
                        BdField(prompt, { prompt = it }, stringResource(R.string.gen_prompt), placeholder = stringResource(R.string.gen_prompt_hint), singleLine = false, minLines = 6)
                    }
                    Row {
                        Text("${prompt.length} ${stringResource(R.string.gen_chars)}", color = bd.fgDim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        BdTextButton(text = stringResource(R.string.gen_clear), onClick = { prompt = "" })
                    }

                    // Start and end frames: empty start means text to video.
                    BdCard {
                        SectionTitle(stringResource(R.string.gen_frames))
                        Text(stringResource(R.string.gen_frames_hint), color = bd.fgDim, style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FrameSlot(
                                label = stringResource(R.string.gen_start_image),
                                uri = start,
                                onPick = { pickStart.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                onClear = { start = null },
                                modifier = Modifier.weight(1f),
                            )
                            FrameSlot(
                                label = stringResource(R.string.gen_end_image),
                                uri = end,
                                onPick = { pickEnd.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                onClear = { end = null },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Up to ten character references.
                    BdCard {
                        SectionTitle("${stringResource(R.string.gen_characters)} · ${refs.size}/$MAX_REFS") {
                            if (refs.isNotEmpty()) BdTextButton(text = stringResource(R.string.gen_ref_clear), onClick = { refs = emptyList() })
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            refs.forEachIndexed { index, uri ->
                                Box {
                                    AsyncImage(uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(80.dp).clip(RoundedCornerShape(10.dp)))
                                    Box(
                                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(RoundedCornerShape(50)).background(bd.page.copy(alpha = 0.75f)).clickable { refs = refs.filterIndexed { i, _ -> i != index } },
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Filled.Close, contentDescription = null, tint = bd.fg, modifier = Modifier.size(14.dp)) }
                                }
                            }
                            if (refs.size < MAX_REFS) {
                                AddSlot(Icons.Filled.AddPhotoAlternate, stringResource(R.string.gen_ref_add)) { pickRefs.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                            }
                        }
                    }

                    // Reference videos, sent as reference_videos.
                    BdCard {
                        SectionTitle("${stringResource(R.string.gen_ref_videos)} · ${refVideos.size}/$MAX_REF_VIDEOS") {
                            if (refVideos.isNotEmpty()) BdTextButton(text = stringResource(R.string.gen_ref_clear), onClick = { refVideos = emptyList() })
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            refVideos.forEachIndexed { index, uri ->
                                Box(
                                    modifier = Modifier.size(width = 120.dp, height = 68.dp).clip(RoundedCornerShape(10.dp)).background(bd.raised),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AsyncImage(model = null, contentDescription = null, placeholder = null, error = null, fallback = null, modifier = Modifier.size(0.dp))
                                    Icon(Icons.Filled.Movie, contentDescription = null, tint = bd.fgMuted)
                                    Text("${index + 1}", color = bd.fgDim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.BottomStart).padding(4.dp))
                                    Box(
                                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(RoundedCornerShape(50)).background(bd.page.copy(alpha = 0.75f)).clickable { refVideos = refVideos.filterIndexed { i, _ -> i != vid@ index } },
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Filled.Close, contentDescription = null, tint = bd.fg, modifier = Modifier.size(14.dp)) }
                                }
                            }
                            if (refVideos.size < MAX_REF_VIDEOS) {
                                AddSlot(Icons.Filled.VideoLibrary, stringResource(R.string.gen_ref_video_add), Modifier.size(width = 120.dp, height = 68.dp)) {
                                    pickVideos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.gen_ref_video_hint), color = bd.fgDim, style = MaterialTheme.typography.labelSmall)
                    }

                    BdCard {
                        SectionTitle(stringResource(R.string.gen_duration))
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            durationsFor(info).forEach { seconds -> Pill("${seconds}s", selected = duration == seconds, onClick = { duration = seconds }) }
                        }
                        Spacer(Modifier.height(14.dp))
                        SectionTitle(stringResource(R.string.gen_ratio))
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill(stringResource(R.string.gen_auto), selected = ratio == null, onClick = { ratio = null })
                            ratiosFor(info).forEach { r -> Pill(ratioLabel(r), selected = ratio == r, onClick = { ratio = r }) }
                        }
                        Spacer(Modifier.height(14.dp))
                        SectionTitle(stringResource(R.string.gen_resolution))
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            resolutionsFor(info).forEach { r -> Pill(r, selected = resolution == r, onClick = { resolution = r }) }
                        }
                    }

                    BdCard {
                        SectionTitle(stringResource(R.string.gen_estimate))
                        Spacer(Modifier.height(6.dp))
                        Text(Estimate.of(info, duration, resolution) ?: stringResource(R.string.model_price_none), color = bd.fg, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.gen_estimate_note), color = bd.fgDim, style = MaterialTheme.typography.labelSmall)
                    }

                    BdButton(
                        text = stringResource(R.string.gen_submit),
                        icon = Icons.Filled.AutoAwesome,
                        enabled = canSubmit && !busy && prompt.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val p = provider
                        val m = info
                        if (p != null && m != null) {
                            scope.launch {
                                busy = true
                                val form = VideoForm(
                                    prompt = prompt,
                                    durationSec = duration,
                                    resolution = resolution,
                                    aspectRatio = ratio,
                                    startImage = start,
                                    endImage = end,
                                    referenceImages = refs,
                                    referenceVideos = refVideos,
                                )
                                val id = withContext(Dispatchers.IO) { JobLauncher(app, app.database, app.files).submit(p.id, p.name, m, form) }
                                previewId = id
                                busy = false
                                val result = snackbar.showSnackbar(app.getString(R.string.gen_queued), actionLabel = app.getString(R.string.nav_history), withDismissAction = true)
                                if (result == SnackbarResult.ActionPerformed) onOpenHistory()
                            }
                        }
                    }

                    SectionTitle(stringResource(R.string.gen_preview))
                }
            }
            previewId?.let { id -> item(key = "preview-$id") { PreviewPanel(app, id, onOpenHistory) } }
            item {
                val jobs by app.jobs.recent(12).collectAsStateWithLifecycle(initialValue = emptyList())
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(R.string.gen_recent)) {
                        BdTextButton(text = stringResource(R.string.nav_history), onClick = onOpenHistory)
                    }
                    if (jobs.isEmpty()) Text(stringResource(R.string.home_no_jobs), color = bd.fgDim, style = MaterialTheme.typography.bodySmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(jobs, key = { it.id }) { job ->
                            Box(
                                modifier = Modifier.width(112.dp).aspectRatio(9f / 16f).clip(RoundedCornerShape(12.dp)).background(bd.raised).clickable { previewId = job.id },
                            ) {
                                AsyncImage(job.thumbPath, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                Text(job.modelName, color = bd.fg, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
                                durationText(job.durationSec)?.let {
                                    Text(it, color = bd.fg, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).background(bd.page.copy(alpha = 0.6f), RoundedCornerShape(6.dp)).padding(horizontal = 5.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun AddSlot(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier = Modifier.size(80.dp), onClick: () -> Unit) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(bd.field).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = bd.accent)
            Spacer(Modifier.height(2.dp))
            Text(label, color = bd.fgDim, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun FrameSlot(label: String, uri: Uri?, onPick: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = bd.fgMuted, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(6.dp))
        if (uri == null) {
            AddSlot(Icons.Filled.AddPhotoAlternate, stringResource(R.string.gen_pick), Modifier.fillMaxWidth().height(120.dp), onPick)
        } else {
            Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp))) {
                AsyncImage(uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SmallButton(stringResource(R.string.gen_change), onPick)
                    SmallButton(stringResource(R.string.gen_start_image_remove), onClear)
                }
            }
        }
    }
}

@Composable
private fun SmallButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bd.page.copy(alpha = 0.7f)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
    ) { Text(text, color = bd.fg, style = MaterialTheme.typography.labelSmall) }
}

@Composable
private fun PreviewPanel(app: BdApp, id: String, onOpenHistory: () -> Unit) {
    val job by app.jobs.flow(id).collectAsStateWithLifecycle(initialValue = null)
    val current = job ?: return
    val context = LocalContext.current
    val status = JobStatus.of(current.status)
    val done = status == JobStatus.COMPLETED && current.localPath != null
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(bd.panel).padding(12.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(12.dp)).background(bd.raised)
                .then(if (done) Modifier.clickable { context.startActivity(PlayerActivity.intent(context, current.localPath!!, current.modelName)) } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            when {
                done -> {
                    AsyncImage(current.thumbPath, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    PlayGlyph(52)
                }
                status == JobStatus.FAILED || status == JobStatus.CANCELLED -> {
                    Text(current.error ?: stringResource(R.string.gen_preview_failed), color = bd.danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(16.dp))
                }
                else -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = bd.accent)
                        Spacer(Modifier.height(10.dp))
                        Text(previewLoading(current), color = bd.fgMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        current.progress?.let {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(progress = { it / 100f }, modifier = Modifier.fillMaxWidth(), color = bd.accent, trackColor = bd.line)
        }
        Spacer(Modifier.height(8.dp))
        Text(current.prompt, color = bd.fg, style = MaterialTheme.typography.bodySmall, maxLines = 3)
        Spacer(Modifier.height(4.dp))
        Text(listOfNotNull(current.providerName, current.modelName, current.estimateText).joinToString(" · "), color = bd.fgDim, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(4.dp))
        BdTextButton(text = stringResource(R.string.nav_history), onClick = onOpenHistory)
    }
}

@Composable
private fun previewLoading(job: JobEntity): String = when (JobStatus.of(job.status)) {
    JobStatus.PENDING -> stringResource(R.string.gen_preview_queued)
    JobStatus.DOWNLOADING -> stringResource(R.string.gen_preview_download)
    else -> stringResource(R.string.gen_preview_working)
}

private fun ratioLabel(ratio: String): String {
    val name = when (ratio) {
        "9:16" -> "Vertikal"
        "16:9" -> "Horizontal"
        "1:1" -> "Kotak"
        "3:4" -> "Portrait"
        "4:3" -> "Landscape"
        "21:9" -> "Sinema"
        else -> null
    }
    return if (name != null) "$ratio ($name)" else ratio
}
