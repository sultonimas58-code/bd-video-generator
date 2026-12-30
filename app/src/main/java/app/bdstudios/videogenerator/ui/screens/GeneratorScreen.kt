package app.bdstudios.videogenerator.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import app.bdstudios.videogenerator.data.ModelEntity
import app.bdstudios.videogenerator.discovery.Cap
import app.bdstudios.videogenerator.discovery.ModelInfo
import app.bdstudios.videogenerator.net.AdapterKind
import app.bdstudios.videogenerator.net.toProvider
import app.bdstudios.videogenerator.ui.BdButton
import app.bdstudios.videogenerator.ui.BdCard
import app.bdstudios.videogenerator.ui.BdField
import app.bdstudios.videogenerator.ui.BdHeader
import app.bdstudios.videogenerator.ui.BdTextButton
import app.bdstudios.videogenerator.ui.DropdownField
import app.bdstudios.videogenerator.ui.Label
import app.bdstudios.videogenerator.ui.Option
import app.bdstudios.videogenerator.ui.Pill
import app.bdstudios.videogenerator.ui.SectionTitle
import app.bdstudios.videogenerator.ui.theme.bd
import app.bdstudios.videogenerator.video.Estimate
import app.bdstudios.videogenerator.video.JobLauncher
import app.bdstudios.videogenerator.video.VideoForm
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** Values a model starts from, taken only from what its catalogue entry said. */
private fun defaults(model: ModelInfo) = FormState(
    duration = when {
        model.durationDefault != null -> model.durationDefault
        model.durations.isNotEmpty() -> model.durations[model.durations.size / 2]
        else -> model.durationMin ?: model.durationMax
    },
    resolution = model.resolutions.firstOrNull(),
    ratio = model.ratios.firstOrNull(),
    fps = model.fpsMax,
)

private data class FormState(
    val prompt: String = "",
    val negative: String = "",
    val duration: Int? = null,
    val resolution: String? = null,
    val ratio: String? = null,
    val fps: Int? = null,
    val seed: String = "",
    val audio: Boolean? = null,
    val start: Uri? = null,
    val refs: List<Uri> = emptyList(),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeneratorScreen(app: BdApp, initialModel: String, initialProvider: String, onOpenApi: () -> Unit, onOpenHistory: () -> Unit) {
    val providers by app.providers.providers().collectAsStateWithLifecycle(initialValue = emptyList())
    val models by app.models.video().collectAsStateWithLifecycle(initialValue = emptyList())
    val providerIds = providers.map { it.id }.toSet()
    val videoModels = remember(models, providerIds) { models.filter { it.providerId in providerIds } }
    val provider = remember(providers, initialProvider, videoModels) {
        providers.firstOrNull { it.id == initialProvider && it.id in videoModels.map { m -> m.providerId } }
            ?: providers.firstOrNull { it.isActive && it.id in videoModels.map { m -> m.providerId } }
            ?: providers.firstOrNull { it.id in videoModels.map { m -> m.providerId } }
    }
    val providerModels = remember(videoModels, provider) { videoModels.filter { it.providerId == provider?.id } }
    val selected = remember(providerModels, initialModel) {
        providerModels.firstOrNull { it.id == initialModel } ?: providerModels.firstOrNull()
    }
    val model = selected?.let { ModelInfo.of(it) }
    val canVideo = provider != null && provider.resolved == AdapterKind.MORTERA

    var providerChoice by remember { mutableStateOf<String?>(null) }
    val shownProvider = providerChoice?.let { id -> providers.firstOrNull { it.id == id } } ?: provider
    val shownModels = remember(videoModels, shownProvider) { videoModels.filter { it.providerId == shownProvider?.id } }
    var modelChoice by remember { mutableStateOf<String?>(null) }
    val shownModel = shownModels.firstOrNull { it.id == modelChoice } ?: shownModels.firstOrNull { it.id == selected?.id } ?: shownModels.firstOrNull()
    val info = shownModel?.let { ModelInfo.of(it) }
    var form by remember(shownModel?.let { "${it.providerId}/${it.id}" }) { mutableStateOf(info?.let { defaults(it) } ?: FormState()) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val pickStart = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) form = form.copy(start = uri) }
    val pickRefs = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris -> if (uris.isNotEmpty()) form = form.copy(refs = (form.refs + uris).take(info?.maxReferenceImages ?: 30)) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            item { BdHeader(title = stringResource(R.string.gen_title), subtitle = shownProvider?.name ?: stringResource(R.string.gen_need_provider)) }
            if (provider == null || info == null || shownModel == null) {
                item {
                    BdCard(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.gen_no_video_models), color = bd.fgMuted)
                        Spacer(Modifier.height(10.dp))
                        BdButton(text = stringResource(R.string.home_connect), icon = Icons.Filled.Cloud, onClick = onOpenApi)
                    }
                }
                return@LazyColumn
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (providers.count { p -> p.id in videoModels.map { it.providerId } } > 1) {
                        DropdownField(
                            label = stringResource(R.string.model_provider),
                            options = providers.filter { p -> p.id in videoModels.map { it.providerId } }.map { Option(it.id, it.name + if (it.isActive) " · " + stringResource(R.string.api_active) else "") },
                            selected = shownProvider?.id,
                            onSelect = { providerChoice = it; modelChoice = null },
                        )
                    }
                    DropdownField(
                        label = stringResource(R.string.gen_model),
                        options = shownModels.map { Option(it.id, it.name) },
                        selected = shownModel.id,
                        onSelect = { modelChoice = it },
                    )
                    val facts = listOfNotNull(
                        info.durationText(),
                        info.resolutions.takeIf { it.isNotEmpty() }?.joinToString(", "),
                        info.priceText,
                    )
                    if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = bd.fgDim)

                    BdCard {
                        BdField(form.prompt, { form = form.copy(prompt = it) }, stringResource(R.string.gen_prompt), placeholder = stringResource(R.string.gen_prompt_hint), singleLine = false, minLines = 3)
                        Spacer(Modifier.height(8.dp))
                        if (Cap.NEGATIVE_PROMPT in info.caps) {
                            BdField(form.negative, { form = form.copy(negative = it) }, stringResource(R.string.gen_negative), singleLine = false, minLines = 2)
                        } else {
                            Label(stringResource(R.string.gen_unsupported_negative))
                        }
                    }

                    if (Cap.START_IMAGE in info.caps || Cap.IMAGE_TO_VIDEO in info.caps) {
                        BdCard {
                            SectionTitle(stringResource(R.string.gen_start_image))
                            Spacer(Modifier.height(8.dp))
                            if (form.start == null) {
                                OutlinedPick(onClick = { pickStart.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(form.start, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)))
                                    Spacer(Modifier.width(8.dp))
                                    BdTextButton(text = stringResource(R.string.gen_start_image_remove), icon = Icons.Filled.Close, onClick = { form = form.copy(start = null) })
                                }
                            }
                        }
                    }

                    if (Cap.REFERENCE_IMAGES in info.caps) {
                        val max = info.maxReferenceImages ?: 30
                        BdCard {
                            SectionTitle("${stringResource(R.string.gen_reference)} · ${form.refs.size}/$max")
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                form.refs.forEachIndexed { index, uri ->
                                    Box {
                                        AsyncImage(uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)))
                                        IconButton(onClick = { form = form.copy(refs = form.refs.filterIndexed { i, _ -> i != index }) }, modifier = Modifier.align(Alignment.TopEnd).size(24.dp).background(bd.page.copy(alpha = 0.7f), RoundedCornerShape(50))) {
                                            Icon(Icons.Filled.Close, contentDescription = null, tint = bd.fg, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                                if (form.refs.size < max) {
                                    OutlinedPick(modifier = Modifier.size(72.dp), onClick = { pickRefs.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
                                }
                            }
                        }
                    }

                    BdCard {
                        if (Cap.DURATION in info.caps) {
                            SectionTitle(stringResource(R.string.gen_duration))
                            Spacer(Modifier.height(8.dp))
                            when {
                                info.durations.isNotEmpty() -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    info.durations.forEach { seconds ->
                                        Pill(stringResource(R.string.gen_seconds, seconds), selected = form.duration == seconds, onClick = { form = form.copy(duration = seconds) })
                                    }
                                }
                                info.durationMax != null && (info.durationMin ?: 1) < info.durationMax -> {
                                    val min = (info.durationMin ?: 1).coerceAtLeast(1)
                                    val max = info.durationMax
                                    val value = (form.duration ?: max).coerceIn(min, max)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Slider(
                                            value = value.toFloat(),
                                            onValueChange = { form = form.copy(duration = it.toInt()) },
                                            valueRange = min.toFloat()..max.toFloat(),
                                            steps = (max - min - 1).coerceAtLeast(0),
                                            colors = SliderDefaults.colors(thumbColor = bd.accent, activeTrackColor = bd.accent, inactiveTrackColor = bd.line),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.gen_seconds, value), color = bd.fg)
                                    }
                                }
                                else -> Unit
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        if (Cap.RESOLUTION in info.caps && info.resolutions.any { 'x' !in it }) {
                            SectionTitle(stringResource(R.string.gen_resolution))
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                info.resolutions.filter { 'x' !in it }.forEach { resolution ->
                                    Pill(resolution, selected = form.resolution == resolution, onClick = { form = form.copy(resolution = resolution) })
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        if (Cap.ASPECT_RATIO in info.caps) {
                            SectionTitle(stringResource(R.string.gen_ratio))
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                info.ratios.forEach { ratio ->
                                    Pill(ratio, selected = form.ratio == ratio, onClick = { form = form.copy(ratio = ratio) })
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        if (Cap.FPS in info.caps && info.fpsMax != null) {
                            val options = listOfNotNull(info.fpsMax, 24, 30, 60).filter { it <= info.fpsMax!! }.distinct().sortedDescending()
                            DropdownField(
                                label = stringResource(R.string.gen_fps),
                                options = options.map { Option(it.toString(), "$it fps") },
                                selected = form.fps?.toString(),
                                onSelect = { form = form.copy(fps = it?.toIntOrNull()) },
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                        if (Cap.SEED in info.caps) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BdField(form.seed, { text -> form = form.copy(seed = text.filter(Char::isDigit).take(12)) }, stringResource(R.string.gen_seed), number = true, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Pill(stringResource(R.string.gen_seed_random), onClick = { form = form.copy(seed = Random.nextInt(0, 1_000_000).toString()) })
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        if (Cap.AUDIO in info.caps) {
                            SectionTitle(stringResource(R.string.gen_audio))
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill(stringResource(R.string.gen_audio_on), selected = form.audio == true, onClick = { form = form.copy(audio = true) })
                                Pill(stringResource(R.string.gen_audio_off), selected = form.audio == false, onClick = { form = form.copy(audio = false) })
                            }
                        }
                    }

                    BdCard {
                        SectionTitle(stringResource(R.string.gen_estimate))
                        Spacer(Modifier.height(6.dp))
                        Text(Estimate.of(info, form.duration, form.resolution) ?: stringResource(R.string.model_price_none), color = bd.fg, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }

                    if (!canVideo) Text(stringResource(R.string.gen_not_video_adapter), color = bd.danger, style = MaterialTheme.typography.bodySmall)
                    BdButton(
                        text = stringResource(R.string.gen_submit),
                        icon = Icons.Filled.Movie,
                        enabled = canVideo && form.prompt.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val shown = shownProvider!!
                        val modelInfo = info
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                JobLauncher(app, app.database, app.files).submit(
                                    shown.id,
                                    shown.name,
                                    modelInfo,
                                    VideoForm(
                                        prompt = form.prompt,
                                        negative = form.negative.takeIf { Cap.NEGATIVE_PROMPT in modelInfo.caps },
                                        durationSec = form.duration.takeIf { Cap.DURATION in modelInfo.caps },
                                        resolution = form.resolution.takeIf { Cap.RESOLUTION in modelInfo.caps },
                                        aspectRatio = form.ratio.takeIf { Cap.ASPECT_RATIO in modelInfo.caps },
                                        fps = form.fps.takeIf { Cap.FPS in modelInfo.caps },
                                        seed = form.seed.toLongOrNull().takeIf { Cap.SEED in modelInfo.caps },
                                        generateAudio = form.audio.takeIf { Cap.AUDIO in modelInfo.caps },
                                        startImage = form.start.takeIf { Cap.START_IMAGE in modelInfo.caps || Cap.IMAGE_TO_VIDEO in modelInfo.caps },
                                        referenceImages = form.refs.takeIf { Cap.REFERENCE_IMAGES in modelInfo.caps }.orEmpty(),
                                    ),
                                )
                            }
                            onOpenHistory()
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun OutlinedPick(modifier: Modifier = Modifier.size(96.dp), onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bd.field)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = stringResource(R.string.gen_start_image_pick), tint = bd.accent)
    }
}

