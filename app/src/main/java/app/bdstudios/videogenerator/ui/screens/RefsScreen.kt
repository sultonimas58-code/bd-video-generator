package app.bdstudios.videogenerator.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.data.RefItem
import app.bdstudios.videogenerator.ui.BdButton
import app.bdstudios.videogenerator.ui.BdField
import app.bdstudios.videogenerator.ui.BdTextButton
import app.bdstudios.videogenerator.ui.BdHeader
import app.bdstudios.videogenerator.ui.ConfirmDialog
import app.bdstudios.videogenerator.ui.Drafts
import app.bdstudios.videogenerator.ui.EmptyState
import app.bdstudios.videogenerator.ui.Pill
import app.bdstudios.videogenerator.ui.timeText
import app.bdstudios.videogenerator.ui.theme.bd
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

/** "Referensi": everything uploaded so far, kept inside the app so it never goes missing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RefsScreen(app: BdApp, onBack: () -> Unit, onUse: (List<String>) -> Unit) {
    val items by app.refs.items.collectAsStateWithLifecycle(initialValue = emptyList())
    var filter by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var deleting by remember { mutableStateOf<RefItem?>(null) }
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)
    val snackbar = remember { SnackbarHostState() }
    val shown = items.filter { when (filter) { 1 -> !it.video; 2 -> it.video; else -> true } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                BdHeader(title = stringResource(R.string.refs_title), subtitle = stringResource(R.string.refs_subtitle), showBack = true, onBack = onBack)
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(stringResource(R.string.refs_all), selected = filter == 0, onClick = { filter = 0 })
                        Pill(stringResource(R.string.refs_images), selected = filter == 1, onClick = { filter = 1 })
                        Pill(stringResource(R.string.refs_videos), selected = filter == 2, onClick = { filter = 2 })
                    }
                    Text(stringResource(R.string.refs_hint), color = bd.fgDim, style = MaterialTheme.typography.labelSmall)
                }
            }
            if (shown.isEmpty()) item { EmptyState(stringResource(R.string.refs_empty)) }
            item {
                FlowRow(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    shown.forEach { item ->
                        val on = item.name in selected
                        Box(
                            modifier = Modifier.size(100.dp).clip(RoundedCornerShape(12.dp)).background(bd.raised)
                                .clickable { selected = if (on) selected - item.name else selected + item.name },
                        ) {
                            AsyncImage(app.refs.uri(item), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            if (item.video) Icon(Icons.Filled.Movie, contentDescription = null, tint = bd.fg, modifier = Modifier.align(Alignment.Center).size(28.dp))
                            if (on) {
                                Box(Modifier.fillMaxSize().background(bd.accent.copy(alpha = 0.35f)))
                                Icon(Icons.Filled.Check, contentDescription = null, tint = bd.fg, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
                            }
                            SmallIcon(
                                icon = if (item.saved) Icons.Filled.Star else Icons.Filled.StarBorder,
                                tint = if (item.saved) bd.accent else bd.fg,
                                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                            ) {
                                app.refs.setSaved(item.name, !item.saved)
                                scope.launch { snackbar.showSnackbar(app.getString(if (!item.saved) R.string.refs_marked else R.string.refs_unmarked)) }
                            }
                            SmallIcon(icon = Icons.Filled.Close, tint = bd.fg, modifier = Modifier.align(Alignment.TopStart).padding(4.dp)) { deleting = item }
                            if (item.saved) Text("★", color = bd.accent, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))
                            else Text(timeText(item.createdAt), color = bd.fg, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).background(bd.page.copy(alpha = 0.6f), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp))
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Spacer(Modifier.height(4.dp))
                    BdButton(
                        text = "${stringResource(R.string.refs_use)} (${selected.size})",
                        icon = Icons.Filled.AutoAwesome,
                        enabled = selected.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val names = shown.map { it.name }.filter { it in selected }
                        Drafts.picked = names
                        onUse(names)
                    }
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }

    deleting?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.refs_delete),
            text = stringResource(R.string.refs_delete_confirm),
            confirm = stringResource(R.string.refs_delete),
            danger = true,
            onDismiss = { deleting = null },
            onConfirm = {
                app.refs.delete(item.name)
                selected = selected - item.name
                deleting = null
            },
        )
    }
}

@Composable
private fun SmallIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(24.dp).clip(RoundedCornerShape(50)).background(bd.page.copy(alpha = 0.7f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
    }
}

/** Full-screen prompt editor; hands the text back through [Drafts.prompt]. */
@Composable
fun PromptScreen(initial: String, onBack: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        BdHeader(title = stringResource(R.string.prompt_title), subtitle = "${text.length} ${stringResource(R.string.gen_chars)}", showBack = true, onBack = { Drafts.prompt = text; onBack() })
        BdField(text, { text = it }, stringResource(R.string.gen_prompt), placeholder = stringResource(R.string.gen_prompt_hint), singleLine = false, minLines = 14, modifier = Modifier.weight(1f))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BdTextButton(text = stringResource(R.string.gen_clear), onClick = { text = "" })
            Spacer(Modifier.weight(1f))
            BdButton(text = stringResource(R.string.prompt_save), icon = Icons.Filled.Check) { Drafts.prompt = text; onBack() }
        }
        Spacer(Modifier.height(16.dp))
    }
}
