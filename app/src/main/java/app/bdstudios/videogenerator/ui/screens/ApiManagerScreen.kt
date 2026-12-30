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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.data.ProviderDraft
import app.bdstudios.videogenerator.data.ProviderEntity
import app.bdstudios.videogenerator.net.AdapterKind
import app.bdstudios.videogenerator.net.Endpoints
import app.bdstudios.videogenerator.net.toProvider
import app.bdstudios.videogenerator.ui.BdButton
import app.bdstudios.videogenerator.ui.BdCard
import app.bdstudios.videogenerator.ui.BdField
import app.bdstudios.videogenerator.ui.BdHeader
import app.bdstudios.videogenerator.ui.BdTextButton
import app.bdstudios.videogenerator.ui.ConfirmDialog
import app.bdstudios.videogenerator.ui.DropdownField
import app.bdstudios.videogenerator.ui.EmptyState
import app.bdstudios.videogenerator.ui.Label
import app.bdstudios.videogenerator.ui.Option
import app.bdstudios.videogenerator.ui.Pill
import app.bdstudios.videogenerator.ui.SectionTitle
import app.bdstudios.videogenerator.ui.CatalogActions
import app.bdstudios.videogenerator.ui.theme.bd
import app.bdstudios.videogenerator.ui.timeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApiManagerScreen(app: BdApp) {
    val providers by app.providers.entities().collectAsStateWithLifecycle(initialValue = emptyList())
    var editing by remember { mutableStateOf<ProviderEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ProviderEntity?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun act(provider: ProviderEntity, block: suspend () -> String) {
        scope.launch {
            busyId = provider.id
            note = withContext(Dispatchers.IO) { block() }
            busyId = null
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
        item { BdHeader(title = stringResource(R.string.api_title), subtitle = "${providers.size} provider") }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (providers.isEmpty()) EmptyState(stringResource(R.string.api_empty))
                BdButton(text = stringResource(R.string.api_add), icon = Icons.Filled.Add, onClick = { adding = true })
            }
        }
        items(providers, key = { it.id }) { provider ->
            val p = provider.toProvider(null)
            val entity = provider
            BdCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(entity.name, style = MaterialTheme.typography.titleMedium, color = bd.fg)
                            if (provider.isActive) {
                                Spacer(Modifier.height(0.dp))
                                Text("  ", style = MaterialTheme.typography.bodySmall)
                                Pill(stringResource(R.string.api_active), selected = true, color = bd.green)
                            }
                        }
                        Text(entity.baseUrl, style = MaterialTheme.typography.bodySmall, color = bd.fgMuted)
                        Text(
                            stringResource(R.string.key_masked, entity.keyHint) + " · " + adapterLabel(p.resolved.key) +
                                " · " + stringResource(R.string.api_catalog_count, entity.modelCount),
                            style = MaterialTheme.typography.bodySmall, color = bd.fgDim,
                        )
                    }
                    when (entity.lastCheckOk) {
                        true -> Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = bd.green)
                        false -> Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = bd.danger)
                        null -> Unit
                    }
                }
                val status = if (busyId == entity.id) note ?: stringResource(R.string.common_loading) else note.takeIf { busyId == null } ?: entity.lastCheckNote
                if (!status.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(status, style = MaterialTheme.typography.bodySmall, color = bd.fg)
                }
                entity.lastCheckAt?.let {
                    Text(stringResource(R.string.api_last_refresh, timeText(it)), style = MaterialTheme.typography.labelSmall, color = bd.fgDim)
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (busyId == entity.id) CircularProgressIndicator(Modifier.padding(12.dp).height(20.dp), strokeWidth = 2.dp, color = bd.accent)
                    BdTextButton(text = stringResource(R.string.api_test), enabled = busyId == null) {
                        act(entity) { CatalogActions.check(app, entity.id).note }
                    }
                    BdTextButton(text = stringResource(R.string.api_refresh), icon = Icons.Filled.Refresh, enabled = busyId == null) {
                        act(entity) { CatalogActions.refresh(app, entity.id).note }
                    }
                    if (!entity.isActive) BdTextButton(text = stringResource(R.string.api_set_active), icon = Icons.Filled.SwapHoriz) {
                        scope.launch { withContext(Dispatchers.IO) { app.providers.setActive(entity.id) } }
                    }
                }
                Row {
                    BdTextButton(text = stringResource(R.string.api_edit), icon = Icons.Filled.Edit, onClick = { editing = entity })
                    BdTextButton(text = stringResource(R.string.api_delete), icon = Icons.Filled.Delete, color = bd.danger, onClick = { deleting = entity })
                }
            }
        }
        item {
            BdCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = bd.warn)
                    Spacer(Modifier.height(0.dp))
                    Text("  " + stringResource(R.string.settings_security), style = MaterialTheme.typography.titleSmall, color = bd.fg)
                }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.api_warning), style = MaterialTheme.typography.bodySmall, color = bd.fgMuted)
            }
        }
    }

    if (adding || editing != null) {
        ProviderDialog(
            app = app,
            existing = editing,
            onDismiss = { adding = false; editing = null },
            onSaved = { message -> adding = false; editing = null; note = message },
        )
    }
    deleting?.let { provider ->
        ConfirmDialog(
            title = stringResource(R.string.api_delete),
            text = stringResource(R.string.api_delete_confirm),
            confirm = stringResource(R.string.api_delete),
            danger = true,
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                scope.launch {
                    withContext(Dispatchers.IO) { app.providers.delete(provider.id) }
                    note = null
                }
            },
        )
    }
}

@Composable
private fun adapterLabel(key: String) = when (AdapterKind.of(key)) {
    AdapterKind.AUTO -> stringResource(R.string.api_adapter_auto)
    AdapterKind.MORTERA -> "Mortera Cloud"
    AdapterKind.OPENAI -> "OpenAI-compatible"
}

@Composable
private fun ProviderDialog(app: BdApp, existing: ProviderEntity?, onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var base by remember { mutableStateOf(existing?.baseUrl ?: "https://mortera.cloud/v1") }
    var key by remember { mutableStateOf("") }
    var adapter by remember { mutableStateOf(existing?.adapter ?: AdapterKind.AUTO.key) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val badUrl = stringResource(R.string.api_bad_url)
    val nameRequired = stringResource(R.string.api_name_required)
    val keyRequired = stringResource(R.string.api_key_required)
    val keySaved = stringResource(R.string.api_key_saved)

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = bd.raised,
        titleContentColor = bd.fg,
        textContentColor = bd.fgMuted,
        title = { Text(stringResource(if (existing == null) R.string.api_connect else R.string.api_edit)) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BdField(name, { name = it }, stringResource(R.string.api_name), placeholder = "Mortera Cloud")
                        BdField(base, { base = it }, stringResource(R.string.api_base), placeholder = stringResource(R.string.api_base_hint))
                        DropdownField(
                            label = stringResource(R.string.api_adapter),
                            options = AdapterKind.entries.map { Option(it.key, adapterLabel(it.key)) },
                            selected = adapter,
                            onSelect = { adapter = it ?: AdapterKind.AUTO.key },
                        )
                        BdField(key, { key = it }, stringResource(R.string.api_key), secret = true, supporting = existing?.let { stringResource(R.string.api_key_keep) } ?: keySaved)
                        error?.let { Text(it, color = bd.danger, style = MaterialTheme.typography.bodySmall) }
                        if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.height(18.dp), strokeWidth = 2.dp, color = bd.accent)
                            Text("  " + stringResource(R.string.common_loading), color = bd.fgMuted)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    val problem = when {
                        name.isBlank() || base.isBlank() -> nameRequired
                        Endpoints.problem(base) != null -> badUrl
                        existing == null && key.isBlank() -> keyRequired
                        else -> null
                    }
                    if (problem != null) {
                        error = problem
                        return@TextButton
                    }
                    scope.launch {
                        busy = true
                        val id = withContext(Dispatchers.IO) {
                            app.providers.save(ProviderDraft(existing?.id, name, base, AdapterKind.of(adapter), key.takeIf { it.isNotBlank() }))
                        }
                        if (id == null) {
                            busy = false
                            error = keyRequired
                            return@launch
                        }
                        val result = withContext(Dispatchers.IO) {
                            val check = CatalogActions.check(app, id)
                            if (check.ok) {
                                val refresh = CatalogActions.refresh(app, id)
                                check.note + " · " + refresh.note
                            } else check.note
                        }
                        busy = false
                        onSaved(result)
                    }
                },
            ) { Text(stringResource(R.string.api_save), color = bd.accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.common_cancel), color = bd.fgMuted) } },
    )
}

