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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.BuildConfig
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.data.ProviderDraft
import app.bdstudios.videogenerator.ui.BdButton
import app.bdstudios.videogenerator.ui.BdCard
import app.bdstudios.videogenerator.ui.BdHeader
import app.bdstudios.videogenerator.ui.BdTextButton
import app.bdstudios.videogenerator.ui.CatalogActions
import app.bdstudios.videogenerator.ui.JobLines
import app.bdstudios.videogenerator.ui.SectionTitle
import androidx.compose.material.icons.filled.FolderOpen
import app.bdstudios.videogenerator.ui.theme.bd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val TELEGRAM_URL = "https://t.me/bangdjack"
const val INSTAGRAM_URL = "https://instagram.com/bangdjack.real"

@Composable
fun HomeScreen(app: BdApp, onGenerate: () -> Unit, onConnect: () -> Unit, onSettings: () -> Unit, onHistory: () -> Unit, onRefs: () -> Unit) {
    val providers by app.providers.providers().collectAsStateWithLifecycle(initialValue = null)
    val active = providers?.firstOrNull { it.isActive } ?: providers?.firstOrNull()
    when {
        providers == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = bd.accent) }
        active == null -> Welcome(app, onConnect = onConnect, onSettings = onSettings)
        else -> Dashboard(app, activeName = active.name, balance = active.balanceText, onGenerate = onGenerate, onSettings = onSettings, onHistory = onHistory, onRefs = onRefs)
    }
}

@Composable
private fun secretField(value: String, onChange: (String) -> Unit, label: String, secret: Boolean) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation('•') else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else KeyboardType.Uri),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = bd.field,
            unfocusedContainerColor = bd.field,
            focusedBorderColor = bd.accent,
            unfocusedBorderColor = bd.lineStrong,
            focusedTextColor = bd.fg,
            unfocusedTextColor = bd.fg,
            focusedLabelColor = bd.accent,
            unfocusedLabelColor = bd.fgMuted,
            cursorColor = bd.accent,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The BD Studios lock screen: enter the API token (Base URL + key) to start. */
@Composable
private fun Welcome(app: BdApp, onConnect: () -> Unit, onSettings: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("Jack") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun open(url: String) = runCatching {
        app.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(32.dp))
        Image(painterResource(R.mipmap.ic_launcher), contentDescription = null, modifier = Modifier.size(96.dp).clip(RoundedCornerShape(26.dp)))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.app_name).uppercase(), color = bd.fg, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
        Spacer(Modifier.height(6.dp))
        Text("APPS · v${BuildConfig.VERSION_NAME}", color = bd.fgDim, fontSize = 12.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(36.dp))
        Icon(Icons.Filled.VpnKey, contentDescription = null, tint = bd.warn, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.welcome_title), color = bd.fg, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.welcome_subtitle), color = bd.fgMuted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)

        BdCard(modifier = Modifier.padding(top = 20.dp).widthIn(max = 520.dp)) {
            secretField(name, { name = it }, stringResource(R.string.api_name), secret = false)
            Spacer(Modifier.height(10.dp))
            secretField(url, { url = it.trim() }, stringResource(R.string.welcome_url), secret = false)
            Spacer(Modifier.height(10.dp))
            secretField(key, { key = it.trim() }, stringResource(R.string.welcome_token), secret = true)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BdButton(text = stringResource(R.string.welcome_paste), icon = Icons.Filled.ContentPaste, enabled = !busy, modifier = Modifier.weight(1f)) {
                    val clip = clipboard.getText()?.text?.trim().orEmpty()
                    if (clip.startsWith("http")) url = clip else if (clip.isNotEmpty()) key = clip
                }
                BdButton(text = stringResource(R.string.welcome_enter), enabled = !busy && key.isNotBlank() && url.isNotBlank(), modifier = Modifier.weight(1f)) {
                    busy = true
                    error = null
                    scope.launch {
                        val id = withContext(Dispatchers.IO) {
                            app.providers.save(ProviderDraft(name = name.trim().ifBlank { "Jack" }, baseUrl = url, newKey = key))
                        }
                        if (id == null) {
                            error = app.getString(R.string.welcome_failed)
                        } else {
                            withContext(Dispatchers.IO) { CatalogActions.refresh(app, id) }
                            val check = withContext(Dispatchers.IO) { CatalogActions.check(app, id) }
                            if (!check.ok) {
                                withContext(Dispatchers.IO) { app.providers.delete(id) }
                                error = check.note
                            } else {
                                key = ""
                                onConnect()
                            }
                        }
                        busy = false
                    }
                }
            }
            if (busy) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = bd.accent)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.welcome_checking), color = bd.fgMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = bd.danger, style = MaterialTheme.typography.bodySmall)
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.welcome_help), color = bd.fgDim, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        TextButton(onClick = { open(TELEGRAM_URL) }) { Text("@bangdjack", color = bd.accent, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(24.dp))
        BdTextButton(text = stringResource(R.string.home_settings), icon = Icons.Filled.Settings, color = bd.fgMuted, onClick = onSettings)
    }
}

/** Greeting, balance in points, quick create, and the latest jobs. Secrets are never shown. */
@Composable
private fun Dashboard(app: BdApp, activeName: String, balance: String?, onGenerate: () -> Unit, onSettings: () -> Unit, onHistory: () -> Unit, onRefs: () -> Unit) {
    val providers by app.providers.providers().collectAsStateWithLifecycle(initialValue = emptyList())
    val jobs by app.jobs.recent(4).collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    val active = providers.firstOrNull { it.isActive } ?: providers.firstOrNull()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
        item {
            BdHeader(title = stringResource(R.string.home_hello), subtitle = "AI Cinematic Studio · BD Studios") {
                Surface(shape = RoundedCornerShape(50), color = bd.accentSoft, contentColor = bd.accent) {
                    Text(balance ?: stringResource(R.string.home_balance_none), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), maxLines = 1)
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(bd.accent.copy(alpha = 0.35f), bd.accentSoft, bd.panel)))
                        .padding(20.dp),
                ) {
                    Column {
                        Text(stringResource(R.string.home_hello), style = MaterialTheme.typography.headlineSmall, color = bd.fg, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.home_tagline), style = MaterialTheme.typography.bodyMedium, color = bd.fgMuted)
                        Spacer(Modifier.height(16.dp))
                        BdButton(text = stringResource(R.string.home_create), icon = Icons.Filled.Movie, onClick = onGenerate)
                        Spacer(Modifier.height(8.dp))
                        BdButton(text = stringResource(R.string.refs_title), icon = Icons.Filled.FolderOpen, onClick = onRefs)
                    }
                }
                BdCard {
                    SectionTitle(stringResource(R.string.home_active_provider)) {
                        if (refreshing) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = bd.accent)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.mipmap.ic_launcher), contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(activeName, style = MaterialTheme.typography.titleMedium, color = bd.fg)
                            Text("${stringResource(R.string.account_user)}: $activeName · ${stringResource(R.string.account_models)}: ${active?.modelCount ?: 0} ${stringResource(R.string.account_models_unit)}", style = MaterialTheme.typography.bodySmall, color = bd.fgDim, maxLines = 1)
                            Text("${stringResource(R.string.account_status)}: ${stringResource(R.string.account_active_connected)} · ${balance ?: "—"}", style = MaterialTheme.typography.bodySmall, color = bd.green, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    BdTextButton(text = stringResource(R.string.api_refresh), icon = Icons.Filled.Refresh, enabled = !refreshing && active != null) {
                        val id = active?.id ?: return@BdTextButton
                        scope.launch {
                            refreshing = true
                            withContext(Dispatchers.IO) { CatalogActions.refresh(app, id) }
                            refreshing = false
                        }
                    }
                }
                SectionTitle(stringResource(R.string.home_recent)) {
                    BdTextButton(text = stringResource(R.string.nav_history), onClick = onHistory)
                }
            }
        }
        if (jobs.isEmpty()) {
            item {
                Text(stringResource(R.string.home_no_jobs), color = bd.fgMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
            }
        } else {
            items(jobs, key = { it.id }) { job ->
                BdCard(onClick = onHistory, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { JobLines(job) }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BdTextButton(text = stringResource(R.string.home_settings), icon = Icons.Filled.Settings, color = bd.fgMuted, onClick = onSettings)
            }
        }
    }
}

