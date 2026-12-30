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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.data.JobEntity
import app.bdstudios.videogenerator.discovery.Cap
import app.bdstudios.videogenerator.discovery.ModelCategory
import app.bdstudios.videogenerator.discovery.ModelInfo
import app.bdstudios.videogenerator.net.AdapterKind
import app.bdstudios.videogenerator.ui.BdButton
import app.bdstudios.videogenerator.ui.CatalogActions
import app.bdstudios.videogenerator.ui.BdCard
import app.bdstudios.videogenerator.ui.BdField
import app.bdstudios.videogenerator.ui.BdHeader
import app.bdstudios.videogenerator.ui.BdTextButton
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

private enum class Mode(val label: Int) {
    T2V(R.string.gen_tab_t2v),
    I2V(R.string.gen_tab_i2v),
    V2V(R.string.gen_tab_v2v),
    T2I(R.string.gen_tab_t2i),
}

private const val MAX_REFS = 30
private val DURATIONS = listOf(10, 15, 20, 30)
private val RESOLUTIONS = listOf("480p", "720p", "1080p")
private val DEFAULT_RATIOS = listOf("9:16", "16:9", "1:1", "3:4", "4:3", "21:9")

/** The model's own ratios first, then the common ones it did not list. */
private fun ratiosFor(info: ModelInfo): List<String> = (info.ratios + DEFAULT_RATIOS).map { it.trim() }.filter { ':' in it }.distinct()

/** The durations this model accepts, from the 10/15/20/30 list; all four when it sets none. */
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

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun GeneratorScreen(app: BdApp, initialModel: String, initialProvider: String, onOpenApi: () -> Unit, onOpenHistory: () -> Unit) {
    val providers by app.providers.providers().collectAsStateWithLifecycle(initialValue = emptyList())
    val allModels by app.models.all().collectAsStateWithLifecycle(initialValue = emptyList())
    val providerIds = remember(providers) { providers.map { it.id }.toSet() }
    val models = remember(allModels, providerIds) { allModels.filter { it.providerId in providerIds }.map { ModelInfo.of(it) } }
    val provider = remember(providers, initialProvider) {
        providers.firstOrNull { it.id == initialProvider } ?: providers.firstOrNull { it.isActive } ?: providers.firstOrNull()
    }
    val mine = remember(models, provider) { models.filter { it.providerId == provider?.id } }
    val videoModels = remember(mine) { mine.filter { it.category == ModelCategory.VIDEO } }
    val byMode = remember(mine, videoModels) {
        mapOf(
            Mode.T2V to videoModels.filter { Cap.TEXT_TO_VIDEO in it.caps },
            Mode.I2V to videoModels.filter { Cap.START_IMAGE in it.caps || Cap.IMAGE_TO_VIDEO in it.caps },
            Mode.V2V to emptyList(),
            Mode.T2I to mine.filter { it.category == ModelCategory.IMAGE || it.category == ModelCategory.MULTIMODAL },
        )
    }
    var mode by remember {
        mutableStateOf(
            byMode.entries.firstOrNull { list -> list.value.any { it.id == initialModel } }?.key
                ?: Mode.entries.firstOrNull { byMode[it].orEmpty().isNotEmpty() }
                ?: Mode.T2V,
        )
    }
    // A stored provider whose catalogue never made it to the phone is read again once.
    val catalogueEmpty = models.isEmpty()
    val scopeEarly = rememberCoroutineScope()
    LaunchedEffect(catalogueEmpty, provider?.id, provider?.modelCount) {
        if (catalogueEmpty && provider != null && (provider.modelCount ?: 0) > 0) {
            withContext(Dispatchers.IO) { CatalogActions.refresh(app, provider.id) }
        }
    }
    val tabModels = byMode[mode].orEmpty()
    var modelId by remember { mutableStateOf<String?>(null) }
    val info = tabModels.firstOrNull { it.id == modelId && it.providerId == provider?.id } ?: tabModels.firstOrNull { it.providerId == provider?.id } ?: tabModels.firstOrNull()
    val scope = rememberCoroutineScope()
    val snackbar = androidx.compose.material3.SnackbarHostState()

    var prompt by remember(info?.let { "${it.providerId}/${it.id}" }) { mutableStateOf("") }
    var duration by remember(info?.let { "${it.providerId}/${it.id}" }) { mutableStateOf(info?.let { durationsFor(it).firstOrNull() } ?: info?.durationDefault) }
    var ratio by remember(info?.let { "${it.providerId}/${it.id}" }) { mutableStateOf<String?>(null) }
    var resolution by remember(info?.let { "${it.providerId}/${it.id}" }) { mutableStateOf(info?.let { resolutionsFor(it).firstOrNull() }) }
    var start by remember(info?.let { "${it.providerId}/${it.id}" }) { mutableStateOf<Uri?>(null) }
    var refs by remember(info?.let { "${it.providerId}/${it.id}" }) { mutableStateOf<List<Uri>>(emptyList()) }
    var previewId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val pickStart = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) start = uri }
    val pickRefs = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_REFS)) { uris -> if (uris.isNotEmpty()) refs = (refs + uris).distinct().take(MAX_REFS) }
    val canSubmit = provider?.resolved == AdapterKind.MORTERA && (mode == Mode.T2V || mode == Mode.I2V) && info != null
    val needsImage = mode == Mode.I2V

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            item { BdHeader(title = stringResource(R.string.gen_title), subtitle = "AI Cinematic Studio") }
            item {
                androidx.compose.material3.ScrollableTabRow(
                    selectedTabIndex = mode.ordinal,
                    containerColor = bd.page,
                    contentColor = bd.fg,
                    edgePadding = 8.dp,
                    divider = {},
                ) {
                    Mode.entries.forEach { m ->
                        Tab(
                            selected = mode == m,
                            onClick = { mode = m; modelId = null; previewId = null },
                            text = { Text(stringResource(m.label), maxLines = 1, softWrap = false) },
                            selectedContentColor = bd.fg,
                            unselectedContentColor = bd.fgDim,
                        )
                    }
                }
            }
            if (provider == null) {
                item {
                    BdCard(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.gen_need_provider), color = bd.fgMuted)
                        Spacer(Modifier.height(10.dp))
                        BdButton(text = stringResource(R.string.home_connect), icon = Icons.Filled.Cloud, onClick = onOpenApi)
                    }
                }
                return@LazyColumn
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DropdownField(
                        label = "",
                        options = tabModels.map { Option(it.id, it.name) },
                        selected = info?.id,
                        onSelect = { modelId = it; previewId = null },
                    )
                    if (info == null) {
                        Text(stringResource(R.string.gen_tab_empty), color = bd.fgMuted, style = MaterialTheme.typography.bodySmall)
                        BdTextButton(text = stringResource(R.string.api_refresh), icon = Icons.Filled.Refresh) {
                            scopeEarly.launch { withContext(Dispatchers.IO) { provider?.let { CatalogActions.refresh(app, it.id) } } }
                        }
                    }

                    // Prompt: no length limit.
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bd.panel).padding(4.dp)) {
                        BdField(prompt, { prompt = it }, stringResource(R.string.gen_prompt), placeholder = stringResource(R.string.gen_prompt_hint), singleLine = false, minLines = 6)
                    }
                    Text("${prompt.length} ${stringResource(R.string.gen_chars)}", color = bd.fgDim, style = MaterialTheme.typography.labelSmall)

                    if (canSubmit) {
                        BdCard {
                            if (needsImage) {
                                SectionTitle(stringResource(R.string.gen_start_image))
                                Spacer(Modifier.height(8.dp))
                                if (start == null) {
                                    Box(
                                        modifier = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)).background(bd.field).clickable {
                                            pickStart.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Filled.AddPhotoAlternate, contentDescription = stringResource(R.string.gen_start_image_pick), tint = bd.accent) }
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        AsyncImage(start, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)))
                                        Spacer(Modifier.width(8.dp))
                                        BdTextButton(text = stringResource(R.string.gen_start_image_remove), icon = Icons.Filled.Close, onClick = { start = null })
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                            }
                            SectionTitle("${stringResource(R.string.gen_reference)} · ${refs.size}/$MAX_REFS") {
                                if (refs.isNotEmpty()) BdTextButton(text = stringResource(R.string.gen_ref_clear), enabled = !busy, onClick = { refs = emptyList() })
                            }
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                refs.forEachIndexed { index, uri ->
                                    Box {
                                        AsyncImage(uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(84.dp).clip(RoundedCornerShape(10.dp)))
                                        Box(
                                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(RoundedCornerShape(50)).background(bd.page.copy(alpha = 0.75f)).clickable { refs = refs.filterIndexed { i, _ -> i != index } },
                                            contentAlignment = Alignment.Center,
                                        ) { Icon(Icons.Filled.Close, contentDescription = null, tint = bd.fg, modifier = Modifier.size(14.dp)) }
                                    }
                                }
                                if (refs.size < MAX_REFS) {
                                    Box(
                                        modifier = Modifier.size(84.dp).clip(RoundedCornerShape(10.dp)).background(bd.field).clickable {
                                            pickRefs.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Icons.Filled.AddPhotoAlternate, contentDescription = stringResource(R.string.gen_ref_add), tint = bd.accent) }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(stringResource(R.string.gen_ref_hint), color = bd.fgDim, style = MaterialTheme.typography.labelSmall)
                        }

                        BdCard {
                            SectionTitle(stringResource(R.string.gen_duration))
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                durationsFor(info).forEach { seconds ->
                                    Pill("${seconds}s", selected = duration == seconds, onClick = { duration = seconds })
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            SectionTitle(stringResource(R.string.gen_ratio))
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill(stringResource(R.string.gen_auto), selected = ratio == null, onClick = { ratio = null })
                                ratiosFor(info).forEach { r ->
                                    Pill(r, selected = ratio == r, onClick = { ratio = r })
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            SectionTitle(stringResource(R.string.gen_resolution))
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                resolutionsFor(info).forEach { r ->
                                    Pill(r, selected = resolution == r, onClick = { resolution = r })
                                }
                            }
                        }
                        BdCard {
                            SectionTitle(stringResource(R.string.gen_estimate))
                            Spacer(Modifier.height(6.dp))
                            Text(Estimate.of(info, duration, resolution) ?: stringResource(R.string.model_price_none), color = bd.fg, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        }
                    } else if (mode == Mode.V2V || mode == Mode.T2I) {
                        BdCard { Text(stringResource(R.string.gen_mode_unsupported), color = bd.warn, style = MaterialTheme.typography.bodySmall) }
                    }

                    BdButton(
                        text = stringResource(R.string.gen_submit),
                        icon = Icons.Filled.AutoAwesome,
                        enabled = canSubmit && !busy && prompt.isNotBlank() && (!needsImage || start != null),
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
                                    referenceImages = refs,
                                )
                                val id = withContext(Dispatchers.IO) { JobLauncher(app, app.database, app.files).submit(p.id, p.name, m, form) }
                                previewId = id
                                busy = false
                                val result = snackbar.showSnackbar(app.getString(R.string.gen_queued), actionLabel = app.getString(R.string.nav_history), withDismissAction = true)
                                if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) onOpenHistory()
                            }
                        }
                    }

                    SectionTitle(stringResource(R.string.gen_preview))
                }
            }
            previewId?.let { id ->
                item(key = "preview-$id") { PreviewPanel(app, id, onOpenHistory) }
            }
            item {
                val jobs by app.jobs.recent(12).collectAsStateWithLifecycle(initialValue = emptyList())
                val providerJobs = jobs.filter { it.providerId == provider?.id }
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(R.string.gen_recent)) {
                        BdTextButton(text = stringResource(R.string.nav_history), onClick = onOpenHistory)
                    }
                    if (providerJobs.isEmpty()) Text(stringResource(R.string.home_no_jobs), color = bd.fgDim, style = MaterialTheme.typography.bodySmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(providerJobs, key = { it.id }) { job ->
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
        androidx.compose.material3.SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun PreviewPanel(app: BdApp, id: String, onOpenHistory: () -> Unit) {
    val job by app.jobs.flow(id).collectAsStateWithLifecycle(initialValue = null)
    val current = job ?: return
    val context = androidx.compose.ui.platform.LocalContext.current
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
        Text(listOfNotNull(current.modelName, current.estimateText).joinToString(" · "), color = bd.fgDim, style = MaterialTheme.typography.labelSmall)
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
        "2:3" -> "Portrait"
        "3:2" -> "Landscape"
        "4:5" -> "Instagram"
        "5:4" -> "Foto"
        "2:1" -> "Wide"
        "1:2" -> "Tall"
        else -> null
    }
    return if (name != null) "$ratio ($name)" else ratio
}
