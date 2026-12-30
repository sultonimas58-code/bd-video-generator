package app.bdstudios.videogenerator.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.CrashLog
import app.bdstudios.videogenerator.BuildConfig
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.data.ThemeMode
import app.bdstudios.videogenerator.ui.BdCard
import app.bdstudios.videogenerator.ui.BdHeader
import app.bdstudios.videogenerator.ui.BdTextButton
import app.bdstudios.videogenerator.ui.Pill
import app.bdstudios.videogenerator.ui.SectionTitle
import app.bdstudios.videogenerator.ui.bytesText
import app.bdstudios.videogenerator.ui.theme.bd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(app: BdApp, onBack: () -> Unit, onOpenApi: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mode by app.settings.theme.collectAsStateWithLifecycle()
    val providers by app.providers.providers().collectAsStateWithLifecycle(initialValue = emptyList())
    val active = providers.firstOrNull { it.isActive } ?: providers.firstOrNull()
    var poll by remember { mutableIntStateOf(app.settings.pollSeconds) }
    var wifi by remember { mutableStateOf(app.settings.wifiOnly) }
    var notify by remember { mutableStateOf(app.settings.notify) }
    var size by remember { mutableStateOf(0L) }
    var freed by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { size = withContext(Dispatchers.IO) { app.files.sizeOnDisk() } }

    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
        item { BdHeader(title = stringResource(R.string.settings_title), showBack = true, onBack = onBack) }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // App card
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bd.panel).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(painterResource(R.mipmap.ic_launcher), contentDescription = null, modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.app_name).uppercase(), color = bd.fg, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                        Text("v${BuildConfig.VERSION_NAME} · ${stringResource(R.string.settings_engine, BuildConfig.VERSION_NAME)}", color = bd.fgDim, style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(6.dp))
                        Pill(stringResource(R.string.settings_studio), selected = true)
                    }
                }

                SectionTitle(stringResource(R.string.settings_account))
                BdCard {
                    Text(active?.name ?: stringResource(R.string.settings_no_account), color = bd.fg, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when (active?.lastCheckOk) {
                            true -> stringResource(R.string.settings_connected)
                            false -> stringResource(R.string.settings_disconnected)
                            else -> stringResource(R.string.settings_not_checked)
                        },
                        color = bd.fgMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.home_balance), color = bd.fgDim, style = MaterialTheme.typography.labelSmall)
                            Text(active?.balanceText ?: "—", color = bd.accent, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        BdTextButton(text = stringResource(R.string.settings_manage_api), icon = Icons.Filled.Cloud, onClick = onOpenApi)
                    }
                }

                SectionTitle(stringResource(R.string.settings_display))
                BdCard {
                    SectionTitle(stringResource(R.string.settings_theme))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(stringResource(R.string.settings_dark), selected = mode == ThemeMode.DARK, onClick = { app.settings.setTheme(ThemeMode.DARK) })
                        Pill(stringResource(R.string.settings_light), selected = mode == ThemeMode.LIGHT, onClick = { app.settings.setTheme(ThemeMode.LIGHT) })
                        Pill(stringResource(R.string.settings_system), selected = mode == ThemeMode.SYSTEM, onClick = { app.settings.setTheme(ThemeMode.SYSTEM) })
                    }
                    Spacer(Modifier.height(14.dp))
                    SectionTitle(stringResource(R.string.settings_language))
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.settings_language_value), color = bd.fgMuted, style = MaterialTheme.typography.bodySmall)
                }

                SectionTitle(stringResource(R.string.settings_task))
                BdCard {
                    SectionTitle(stringResource(R.string.settings_poll))
                    Text(stringResource(R.string.settings_poll_value, poll), color = bd.fgMuted, style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = poll.toFloat(),
                        onValueChange = { poll = it.toInt() },
                        onValueChangeFinished = { app.settings.pollSeconds = poll },
                        valueRange = 5f..60f,
                        steps = 10,
                        colors = SliderDefaults.colors(thumbColor = bd.accent, activeTrackColor = bd.accent, inactiveTrackColor = bd.line),
                    )
                    SwitchRow(stringResource(R.string.settings_wifi), wifi) { wifi = it; app.settings.wifiOnly = it }
                    SwitchRow(stringResource(R.string.settings_notif), notify) { notify = it; app.settings.notify = it }
                }

                SectionTitle(stringResource(R.string.settings_storage))
                BdCard {
                    Text(stringResource(R.string.settings_storage) + ": " + bytesText(size), color = bd.fgMuted, style = MaterialTheme.typography.bodySmall)
                    freed?.let { Text(stringResource(R.string.settings_cache_done, it), color = bd.green, style = MaterialTheme.typography.bodySmall) }
                    Spacer(Modifier.height(4.dp))
                    BdTextButton(text = stringResource(R.string.settings_cache)) {
                        scope.launch {
                            val bytes = withContext(Dispatchers.IO) { app.files.clearTemp() }
                            size = withContext(Dispatchers.IO) { app.files.sizeOnDisk() }
                            freed = bytesText(bytes)
                        }
                    }
                }

                SectionTitle(stringResource(R.string.settings_about))
                BdCard {
                    AboutRow(stringResource(R.string.settings_creator), "Bang D'Jack")
                    AboutRow(stringResource(R.string.settings_full_name), "Muhammad Zakaria Sultoni")
                    AboutRow(stringResource(R.string.settings_studio_label), "BD Studios Blitar")
                    AboutRow(stringResource(R.string.settings_version_label), BuildConfig.VERSION_NAME)
                    AboutRow(stringResource(R.string.settings_engine_label), BuildConfig.VERSION_NAME)
                    Spacer(Modifier.height(6.dp))
                    val noCrashLog = stringResource(R.string.settings_no_crash_log, BuildConfig.VERSION_NAME)
                    BdTextButton(text = stringResource(R.string.settings_share_log)) {
                        val log = CrashLog.read() ?: noCrashLog
                        val dir = java.io.File(context.cacheDir, "log").apply { mkdirs() }
                        val f = java.io.File(dir, "bd-video-generator-log.txt").apply { writeText(log) }
                        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", f)
                        context.startActivity(
                            Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), context.getString(R.string.settings_share_log)),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Surface(shape = RoundedCornerShape(50), color = bd.raised, contentColor = bd.fgMuted) {
                        Text(
                            stringResource(R.string.settings_copyright),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                SectionTitle(stringResource(R.string.settings_contact))
                BdCard {
                    ContactRow(Icons.Filled.Send, "Telegram", "@bangdjack") { open(TELEGRAM_URL) }
                    Spacer(Modifier.height(4.dp))
                    ContactRow(Icons.Filled.CameraAlt, "Instagram", "@bangdjack.real") { open(INSTAGRAM_URL) }
                }
            }
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = bd.fgDim, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, color = bd.fg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ContactRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, handle: String, onClick: () -> Unit) {
    BdTextButton(text = "$label $handle", icon = icon, onClick = onClick)
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = bd.fg, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = bd.accent, uncheckedTrackColor = bd.line))
    }
}
