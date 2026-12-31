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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import app.bdstudios.videogenerator.ui.Drafts
import app.bdstudios.videogenerator.ui.ElapsedText
import app.bdstudios.videogenerator.ui.ConfirmDialog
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
/** Durations up to 45 s; a model's own list wins when it is short. */
private const val MAX_DURATION = 45
private val DURATIONS = listOf(5, 10, 15, 20, 25, 30, 35, 40, 45)
private val RESOLUTIONS = listOf("480p", "720p", "1080p")
private val DEFAULT_RATIOS = listOf("9:16", "16:9", "1:1", "3:4", "4:3", "21:9")

/** The model's own ratios first, then the common ones it did not list. */
private fun ratiosFor(info: ModelInfo): List<String> = (info.ratios + DEFAULT_RATIOS).map { it.trim() }.filter { ':' in it }.distinct()

private fun durationsFor(info: ModelInfo): List<Int> {
    if (info.durations.isNotEmpty()) {
        val allowed = info.durations.filter { it in 1..MAX_DURATION }.distinct().sorted()
        if (allowed.isEmpty()) return DURATIONS
        return if (allowed.size <= 8) allowed else DURATIONS.filter { it in allowed }.ifEmpty { allowed }
    }
    if (info.durationMax != null) {
        val min = info.durationMin ?: 1
        val max = minOf(MAX_DURATION, info.durationMax)
        return DURATIONS.filter { it in min..max }.ifEmpty { listOf(max) }
    }
    return DURATIONS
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
fun GeneratorScreen(app: BdApp, initialModel: String, initialProvider: String, onOpenApi: () -> Unit, onOpenHistory: () -> Unit, onOpenPrompt: (String) -> Unit, onOpenHistoryRefs: () -> Unit, initialNonce: String = "") {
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
    val key = selected?.let { "${it.providerId}/${it.id}#$initialNonce" }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val catalogueEmpty = allModels.isEmpty()
    LaunchedEffect(catalogueEmpty) {
        if (catalogueEmpty && providers.any { it.modelCount > 0 }) {
            providers.filter { it.modelCount > 0 }.forEach { p -> withContext(Dispatchers.IO) { CatalogActions.refresh(app, p.id) } }
        }
    }

    // "Generate ulang" from history, read once.
    val regen = remember { Drafts.regen?.also { Drafts.regen = null } }
    fun libUris(names: List<String>?, videos: Boolean) = names.orEmpty().mapNotNull { name ->
        app.refs.byName(listOf(name)).firstOrNull()?.takeIf { it.video == videos }?.let { app.refs.uri(it) }
    }
    var prompt by remember(key) { mutableStateOf(regen?.prompt.orEmpty()) }
    var showAllPrompt by remember(key) { mutableStateOf(false) }
    var builtin by remember(key) { mutableStateOf<Set<Int>>(emptySet()) }
    var refs by remember(key) { mutableStateOf(libUris(regen?.images, false).take(MAX_REFS)) }
    var refVideos by remember(key) { mutableStateOf(libUris(regen?.videos, true).take(MAX_REF_VIDEOS)) }
    var duration by remember(key) { mutableStateOf(regen?.durationSec ?: info?.let { durationsFor(it).firstOrNull() }) }
    var ratio by remember(key) { mutableStateOf(regen?.aspectRatio) }
    var resolution by remember(key) { mutableStateOf(regen?.resolution ?: info?.let { resolutionsFor(it).firstOrNull() }) }

    // References picked on the Referensi screen.
    LaunchedEffect(Unit) {
        val names = Drafts.picked
        if (names.isNotEmpty()) {
            Drafts.picked = emptyList()
            val items = app.refs.byName(names)
            refs = (refs + items.filterNot { it.video }.map { app.refs.uri(it) }).distinct().take(MAX_REFS)
            refVideos = (refVideos + items.filter { it.video }.map { app.refs.uri(it) }).distinct().take(MAX_REF_VIDEOS)
        }
    }
    // Back from the prompt editor.
    val lifecycleState by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState(initial = androidx.lifecycle.Lifecycle.State.CREATED)
    LaunchedEffect(lifecycleState) {
        if (lifecycleState == androidx.lifecycle.Lifecycle.State.RESUMED) Drafts.prompt?.let { prompt = it; Drafts.prompt = null }
    }
    var previewId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { }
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
        refVideos.isNotEmpty() -> stringResource(R.string.gen_mode_v2v)
        refs.isNotEmpty() -> stringResource(R.string.gen_mode_i2v)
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

                    // Prompt stays short on screen; "SELENGKAPNYA" opens the editor.
                    BdCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SectionTitle(stringResource(R.string.gen_prompt), modifier = Modifier.weight(1f))
                            Text("${prompt.length} ${stringResource(R.string.gen_chars)}", color = bd.fgDim, style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.height(6.dp))
                        // Always an editable field (pasted text shows at once), capped at about six lines; long text opens in the editor.
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            placeholder = { Text(stringResource(R.string.gen_prompt_hint), color = bd.fgDim) },
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodySmall,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = bd.field,
                                unfocusedContainerColor = bd.field,
                                focusedBorderColor = bd.accent,
                                unfocusedBorderColor = bd.lineStrong,
                                cursorColor = bd.accent,
                                focusedTextColor = bd.fg,
                                unfocusedTextColor = bd.fg,
                            ),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp, max = if (showAllPrompt) 360.dp else 132.dp),
                        )
                        Row {
                            if (prompt.isNotBlank()) BdTextButton(text = stringResource(R.string.gen_prompt_more), onClick = { onOpenPrompt(prompt) })
                            if (prompt.length > 120 || prompt.count { it == '\n' } > 3) BdTextButton(text = stringResource(if (showAllPrompt) R.string.gen_prompt_less else R.string.gen_prompt_show), onClick = { showAllPrompt = !showAllPrompt })
                            Spacer(Modifier.weight(1f))
                            if (prompt.isNotBlank()) BdTextButton(text = stringResource(R.string.gen_clear), color = bd.danger, onClick = { prompt = "" })
                        }
                    }

                    // Built-in references: kept inside the app, sent to the server like any uploaded image.
                    BdCard {
                        SectionTitle(stringResource(R.string.gen_builtin)) {
                            BdTextButton(text = stringResource(R.string.refs_title), icon = Icons.Filled.FolderOpen, onClick = onOpenHistoryRefs)
                        }
                        Text(stringResource(R.string.gen_builtin_hint), color = bd.fgDim, style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BuiltinRefs.ids.forEach { res ->
                                val on = res in builtin
                                val uri = remember(res) { BuiltinRefs.uri(app, res) }
                                Box(
                                    modifier = Modifier.size(80.dp).clip(RoundedCornerShape(10.dp)).clickable {
                                        builtin = if (on) builtin - res else (builtin + res).take(MAX_REFS).toSet()
                                    },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AsyncImage(uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    if (on) Box(Modifier.fillMaxSize().background(bd.accent.copy(alpha = 0.35f))) { Icon(Icons.Filled.Check, contentDescription = null, tint = bd.fg, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) }
                                }
                            }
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
                                    referenceImages = (refs + builtin.sorted().mapNotNull { BuiltinRefs.uri(app, it) }).take(MAX_REFS),
                                    referenceVideos = refVideos,
                                )
                                val outcome = runCatching { withContext(Dispatchers.IO) { JobLauncher(app, app.database, app.files, app.refs).submit(p.id, p.name, m, form) } }
                                busy = false
                                val id = outcome.getOrNull()
                                if (id == null) {
                                    snackbar.showSnackbar(outcome.exceptionOrNull()?.message ?: "Gagal mengirim")
                                    return@launch
                                }
                                previewId = id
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
        val live = JobStatus.of(current.status)
        val scope = rememberCoroutineScope()
        var confirmCancel by remember { mutableStateOf(false) }
        if (!live.terminal) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ElapsedText(current.createdAt, color = bd.accent)
                Text(current.progress?.let { "$it%" } ?: stringResource(R.string.job_waiting), color = bd.fgMuted, style = MaterialTheme.typography.labelSmall)
            }
        }
        current.progress?.let {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(progress = { it / 100f }, modifier = Modifier.fillMaxWidth(), color = bd.accent, trackColor = bd.line)
        }
        if (!live.terminal) {
            BdTextButton(text = stringResource(R.string.job_cancel), color = bd.danger, icon = Icons.Filled.Cancel) { confirmCancel = true }
        }
        if (confirmCancel) ConfirmDialog(
            title = stringResource(R.string.job_cancel),
            text = stringResource(R.string.job_cancel_confirm),
            confirm = stringResource(R.string.job_cancel),
            danger = true,
            onDismiss = { confirmCancel = false },
            onConfirm = {
                confirmCancel = false
                scope.launch {
                    withContext(Dispatchers.IO) {
                        app.database.jobs().put(current.copy(status = JobStatus.CANCELLED.name, cancelRequested = true, finishedAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()))
                    }
                }
            },
        )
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

/** Sample references that ship inside the app; copied to the cache and handed out as content URIs. */
object BuiltinRefs {
    val ids = listOf(R.drawable.ref_1, R.drawable.ref_2, R.drawable.ref_3, R.drawable.ref_4, R.drawable.ref_5)
    private val cache = java.util.concurrent.ConcurrentHashMap<Int, Uri>()

    fun uri(context: android.content.Context, res: Int): Uri? = cache[res] ?: runCatching {
        val dir = java.io.File(context.cacheDir, "tmp").apply { mkdirs() }
        val file = java.io.File(dir, "ref_$res.jpg")
        if (!file.exists()) {
            context.resources.openRawResource(res).use { input -> file.outputStream().use { input.copyTo(it) } }
        }
        androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", file).also { cache[res] = it }
    }.getOrNull()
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
