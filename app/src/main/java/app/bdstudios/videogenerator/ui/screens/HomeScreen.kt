package app.bdstudios.videogenerator.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.BuildConfig
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.discovery.ModelCategory
import app.bdstudios.videogenerator.net.Provider
import app.bdstudios.videogenerator.ui.BdButton
import app.bdstudios.videogenerator.ui.BdCard
import app.bdstudios.videogenerator.ui.BdHeader
import app.bdstudios.videogenerator.ui.BdTextButton
import app.bdstudios.videogenerator.ui.CatalogActions
import app.bdstudios.videogenerator.ui.EmptyState
import app.bdstudios.videogenerator.ui.JobLines
import app.bdstudios.videogenerator.ui.SectionTitle
import app.bdstudios.videogenerator.ui.theme.bd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(app: BdApp, onGenerate: () -> Unit, onConnect: () -> Unit, onSettings: () -> Unit, onHistory: () -> Unit) {
    val providers by app.providers.providers().collectAsStateWithLifecycle(initialValue = emptyList())
    val models by app.models.all().collectAsStateWithLifecycle(initialValue = emptyList())
    val jobs by app.jobs.recent(3).collectAsStateWithLifecycle(initialValue = emptyList())
    val active = providers.firstOrNull { it.isActive }
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        item {
            BdHeader(
                title = stringResource(R.string.app_name),
                subtitle = "BD Studios · ${stringResource(R.string.settings_version, BuildConfig.VERSION_NAME)}",
            ) {
                IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.home_settings), tint = bd.fg) }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Hero(onGenerate, active != null)
                ProviderCard(
                    active = active,
                    onConnect = onConnect,
                    busy = busy,
                    note = note,
                    onRefresh = active?.let { provider ->
                        {
                            scope.launch {
                                busy = true
                                val result = withContext(Dispatchers.IO) { CatalogActions.refresh(app, provider.id) }
                                note = result.note
                                busy = false
                            }
                        }
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat(stringResource(R.string.home_models), models.count { it.providerId == active?.id }.toString(), Modifier.weight(1f))
                    Stat(stringResource(R.string.home_video_models), models.count { it.providerId == active?.id && it.category == ModelCategory.VIDEO.key }.toString(), Modifier.weight(1f))
                    Stat(stringResource(R.string.home_balance), active?.balanceText ?: "—", Modifier.weight(1f))
                }
                SectionTitle(stringResource(R.string.home_recent)) {
                    BdTextButton(text = stringResource(R.string.nav_history), onClick = onHistory)
                }
            }
        }
        if (jobs.isEmpty()) {
            item { EmptyState(stringResource(R.string.home_no_jobs), action = { BdTextButton(text = stringResource(R.string.home_create), onClick = onGenerate) }) }
        } else {
            items(jobs, key = { it.id }) { job ->
                BdCard(onClick = onHistory, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { JobLines(job) }
            }
        }
    }
}

@Composable
private fun Hero(onGenerate: () -> Unit, hasProvider: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(bd.accent.copy(alpha = 0.35f), bd.accentSoft, bd.panel),
                ),
            )
            .padding(20.dp),
    ) {
        Column {
            Text(stringResource(R.string.home_hello), style = MaterialTheme.typography.headlineSmall, color = bd.fg, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.home_tagline), style = MaterialTheme.typography.bodyMedium, color = bd.fgMuted)
            Spacer(Modifier.height(16.dp))
            BdButton(text = stringResource(R.string.home_create), icon = if (hasProvider) Icons.Filled.Movie else Icons.Filled.Add, onClick = onGenerate)
        }
    }
}

@Composable
private fun ProviderCard(active: Provider?, onConnect: () -> Unit, busy: Boolean, note: String?, onRefresh: (() -> Unit)?) {
    BdCard {
        SectionTitle(stringResource(R.string.home_active_provider)) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = bd.accent)
        }
        if (active == null) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.home_no_provider), color = bd.fgMuted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            BdButton(text = stringResource(R.string.home_connect), icon = Icons.Filled.Add, onClick = onConnect)
        } else {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.mipmap.ic_launcher), contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(active.name, style = MaterialTheme.typography.titleMedium, color = bd.fg)
                    Text(active.baseUrl + " · " + stringResource(R.string.key_masked, active.keyHint), style = MaterialTheme.typography.bodySmall, color = bd.fgDim, maxLines = 1)
                }
                when (active.lastCheckOk) {
                    true -> Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = bd.green)
                    false -> Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = bd.danger)
                    null -> Unit
                }
            }
            Spacer(Modifier.height(8.dp))
            val line = note ?: active.lastCheckNote
            if (!line.isNullOrBlank()) Text(line, style = MaterialTheme.typography.bodySmall, color = if (note != null) bd.fg else bd.fgMuted)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onRefresh != null) BdTextButton(text = stringResource(R.string.api_refresh), icon = Icons.Filled.Refresh, enabled = !busy, onClick = onRefresh)
                BdTextButton(text = stringResource(R.string.api_add), icon = Icons.Filled.Add, onClick = onConnect)
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bd.panel)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = bd.fg, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = bd.fgDim, maxLines = 1)
    }
}
