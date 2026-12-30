package app.bdstudios.videogenerator.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.BuildConfig
import app.bdstudios.videogenerator.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
fun SettingsScreen(app: BdApp, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mode by app.settings.theme.collectAsStateWithLifecycle()
    var poll by remember { mutableIntStateOf(app.settings.pollSeconds) }
    var wifi by remember { mutableStateOf(app.settings.wifiOnly) }
    var notify by remember { mutableStateOf(app.settings.notify) }
    var size by remember { mutableStateOf(0L) }
    var freed by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { size = withContext(Dispatchers.IO) { app.files.sizeOnDisk() } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
        item { BdHeader(title = stringResource(R.string.settings_title), showBack = true, onBack = onBack) }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BdCard {
                    SectionTitle(stringResource(R.string.settings_theme))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(stringResource(R.string.settings_dark), selected = mode == ThemeMode.DARK, onClick = { app.settings.setTheme(ThemeMode.DARK) })
                        Pill(stringResource(R.string.settings_light), selected = mode == ThemeMode.LIGHT, onClick = { app.settings.setTheme(ThemeMode.LIGHT) })
                        Pill(stringResource(R.string.settings_system), selected = mode == ThemeMode.SYSTEM, onClick = { app.settings.setTheme(ThemeMode.SYSTEM) })
                    }
                }
                BdCard {
                    Row {
                        Column(Modifier.weight(1f)) {
                            SectionTitle(stringResource(R.string.settings_poll))
                            Text(stringResource(R.string.settings_poll_value, poll), color = bd.fgMuted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Slider(
                        value = poll.toFloat(),
                        onValueChange = { poll = it.toInt() },
                        onValueChangeFinished = { app.settings.pollSeconds = poll },
                        valueRange = 5f..60f,
                        steps = 10,
                        colors = SliderDefaults.colors(thumbColor = bd.accent, activeTrackColor = bd.accent, inactiveTrackColor = bd.line),
                    )
                }
                BdCard {
                    SwitchRow(stringResource(R.string.settings_wifi), wifi) { wifi = it; app.settings.wifiOnly = it }
                    SwitchRow(stringResource(R.string.settings_notif), notify) { notify = it; app.settings.notify = it }
                }
                BdCard {
                    SectionTitle(stringResource(R.string.settings_cache))
                    Spacer(Modifier.height(4.dp))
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
                BdCard {
                    SectionTitle(stringResource(R.string.settings_security))
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.settings_security_note), color = bd.fgMuted, style = MaterialTheme.typography.bodySmall)
                }
                BdCard {
                    SectionTitle(stringResource(R.string.settings_about))
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), color = bd.fg, style = MaterialTheme.typography.bodyMedium)
                    Text("BD Studios", color = bd.fgMuted, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    BdTextButton(text = stringResource(R.string.settings_telegram)) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/bangdjack"))) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = bd.fg, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = bd.accent, uncheckedTrackColor = bd.line))
    }
}
