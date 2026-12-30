package app.bdstudios.videogenerator.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.data.ModelEntity
import app.bdstudios.videogenerator.discovery.Cap
import app.bdstudios.videogenerator.discovery.ModelCategory
import app.bdstudios.videogenerator.discovery.ModelInfo
import app.bdstudios.videogenerator.ui.BdCard
import app.bdstudios.videogenerator.ui.BdField
import app.bdstudios.videogenerator.ui.BdHeader
import app.bdstudios.videogenerator.ui.BdTextButton
import app.bdstudios.videogenerator.ui.DropdownField
import app.bdstudios.videogenerator.ui.EmptyState
import app.bdstudios.videogenerator.ui.Label
import app.bdstudios.videogenerator.ui.Option
import app.bdstudios.videogenerator.ui.Pill
import app.bdstudios.videogenerator.ui.categoryColor
import app.bdstudios.videogenerator.ui.categoryLabel
import app.bdstudios.videogenerator.ui.theme.bd

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExplorerScreen(app: BdApp, onUseForVideo: (String, String) -> Unit) {
    val providers by app.providers.providers().collectAsStateWithLifecycle(initialValue = emptyList())
    val all by app.models.all().collectAsStateWithLifecycle(initialValue = emptyList())
    val names = remember(providers) { providers.associate { it.id to it.name } }
    val known = remember(all, providers) { all.filter { it.providerId in names } }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var providerFilter by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<ModelEntity?>(null) }

    val shown = remember(known, query, category, providerFilter) {
        known.filter { model ->
            (category == null || model.category == category) &&
                (providerFilter == null || model.providerId == providerFilter) &&
                (query.isBlank() || model.id.contains(query.trim(), ignoreCase = true) || model.name.contains(query.trim(), ignoreCase = true))
        }
    }
    val present = remember(known) { ModelCategory.entries.filter { cat -> known.any { it.category == cat.key } } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        item { BdHeader(title = stringResource(R.string.explorer_title), subtitle = "${shown.size} / ${known.size} model") }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BdField(query, { query = it }, stringResource(R.string.explorer_search))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Pill(stringResource(R.string.explorer_all), selected = category == null, onClick = { category = null }) }
                    items(present) { cat -> Pill(categoryLabel(cat.key), selected = category == cat.key, color = categoryColor(cat.key), onClick = { category = if (category == cat.key) null else cat.key }) }
                }
                if (providers.size > 1) {
                    DropdownField(
                        label = stringResource(R.string.explorer_filter_provider),
                        options = providers.map { Option(it.id, it.name) },
                        selected = providerFilter,
                        onSelect = { providerFilter = it },
                        allowClear = true,
                    )
                }
            }
        }
        if (shown.isEmpty()) {
            item { EmptyState(stringResource(R.string.explorer_empty)) }
        }
        items(shown, key = { it.providerId + "/" + it.id }) { model ->
            val info = remember(model) { ModelInfo.of(model) }
            BdCard(onClick = { detail = model }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(categoryLabel(model.category), selected = true, color = categoryColor(model.category))
                    if (providers.size > 1) Label(names[model.providerId].orEmpty(), Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(6.dp))
                Text(model.name, style = MaterialTheme.typography.titleSmall, color = bd.fg)
                Text(model.id, style = MaterialTheme.typography.bodySmall, color = bd.fgDim)
                val facts = listOfNotNull(info.durationText(), info.resolutions.take(4).joinToString(", ").ifBlank { null }, info.priceText)
                if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = bd.fgMuted, maxLines = 2)
            }
        }
    }

    detail?.let { entity ->
        val info = ModelInfo.of(entity)
        AlertDialog(
            onDismissRequest = { detail = null },
            containerColor = bd.raised,
            titleContentColor = bd.fg,
            textContentColor = bd.fgMuted,
            title = { Text(info.name) },
            text = {
                LazyColumn(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { DetailLine(stringResource(R.string.model_id), info.id) }
                    item { DetailLine(stringResource(R.string.model_provider), names[info.providerId].orEmpty()) }
                    item { DetailLine(stringResource(R.string.model_price), info.priceText ?: stringResource(R.string.model_price_none)) }
                    if (info.caps.isNotEmpty()) item { DetailLine(stringResource(R.string.model_caps), info.caps.joinToString(", ") { capLabel(it) }) }
                    if (info.resolutions.isNotEmpty()) item { DetailLine(stringResource(R.string.model_res), info.resolutions.joinToString(", ")) }
                    if (info.ratios.isNotEmpty()) item { DetailLine(stringResource(R.string.model_ratios), info.ratios.joinToString(", ")) }
                    info.durationText()?.let { item { DetailLine(stringResource(R.string.model_duration), it) } }
                    if (info.parameters.isNotEmpty()) item { DetailLine(stringResource(R.string.model_params), info.parameters.joinToString(", ")) }
                    if (info.specJson.isNotBlank()) item {
                        Spacer(Modifier.height(4.dp))
                        Label(stringResource(R.string.model_spec_raw))
                        Text(info.specJson.take(2000), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = bd.fgMuted)
                    }
                }
            },
            confirmButton = {
                if (info.isVideo) {
                    TextButton(onClick = { detail = null; onUseForVideo(info.providerId, info.id) }) {
                        Text(stringResource(R.string.explorer_use), color = bd.accent)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { detail = null }) { Text(stringResource(R.string.common_close), color = bd.fgMuted) } },
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = bd.fgDim)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = bd.fg)
    }
}

private fun capLabel(cap: Cap) = when (cap) {
    Cap.TEXT_TO_VIDEO -> "text-to-video"
    Cap.IMAGE_TO_VIDEO -> "image-to-video"
    Cap.START_IMAGE -> "start image"
    Cap.END_IMAGE -> "end image"
    Cap.REFERENCE_IMAGES -> "reference images"
    Cap.NEGATIVE_PROMPT -> "negative prompt"
    Cap.DURATION -> "durasi"
    Cap.RESOLUTION -> "resolusi"
    Cap.ASPECT_RATIO -> "rasio"
    Cap.SIZE -> "ukuran"
    Cap.FPS -> "fps"
    Cap.SEED -> "seed"
    Cap.AUDIO -> "audio"
    Cap.VISION -> "vision"
    Cap.REASONING -> "reasoning"
    Cap.TOOLS -> "tools"
}

