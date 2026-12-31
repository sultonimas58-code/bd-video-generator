package app.bdstudios.videogenerator.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.data.JobEntity
import app.bdstudios.videogenerator.discovery.ModelCategory
import app.bdstudios.videogenerator.ui.theme.bd
import app.bdstudios.videogenerator.video.JobStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The BD Studios header: mark, name, and the screen's own actions. */
@Composable
fun BdHeader(title: String, subtitle: String? = null, showBack: Boolean = false, onBack: () -> Unit = {}, actions: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) }
        } else {
            Image(
                painter = painterResource(R.mipmap.ic_launcher),
                contentDescription = null,
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)),
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = bd.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = bd.fgMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

@Composable
fun BdCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bd.panel)
            .border(1.dp, bd.line, RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = bd.fgMuted, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = bd.fgMuted) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = color, modifier = modifier)
}

@Composable
fun BdButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = bd.accent, contentColor = bd.onAccent, disabledContainerColor = bd.raised, disabledContentColor = bd.fgDim),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun BdTextButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, color: Color = bd.accent, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = if (enabled) color else bd.fgDim, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun BdField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supporting: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    secret: Boolean = false,
    number: Boolean = false,
    enabled: Boolean = true,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = bd.fgDim) } },
        supportingText = supporting?.let { { Text(it, color = bd.fgMuted) } },
        singleLine = singleLine,
        minLines = minLines,
        enabled = enabled,
        visualTransformation = if (secret && !visible) PasswordVisualTransformation('•') else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else if (number) KeyboardType.Number else KeyboardType.Text),
        trailingIcon = if (secret) {
            {
                TextButton(onClick = { visible = !visible }) {
                    Text(if (visible) "Sembunyikan" else "Lihat", fontSize = 12.sp, color = bd.accent)
                }
            }
        } else null,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = bd.field,
            unfocusedContainerColor = bd.field,
            disabledContainerColor = bd.raised,
            focusedBorderColor = bd.accent,
            unfocusedBorderColor = bd.lineStrong,
            focusedLabelColor = bd.accent,
            unfocusedLabelColor = bd.fgMuted,
            cursorColor = bd.accent,
            focusedTextColor = bd.fg,
            unfocusedTextColor = bd.fg,
            disabledTextColor = bd.fgDim,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

data class Option(val value: String, val label: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropdownField(label: String, options: List<Option>, selected: String?, onSelect: (String?) -> Unit, modifier: Modifier = Modifier, allowClear: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.value == selected }?.label ?: selected ?: ""
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }, modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = current,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = bd.field,
                unfocusedContainerColor = bd.field,
                focusedBorderColor = bd.accent,
                unfocusedBorderColor = bd.lineStrong,
                focusedLabelColor = bd.accent,
                unfocusedLabelColor = bd.fgMuted,
                focusedTextColor = bd.fg,
                unfocusedTextColor = bd.fg,
            ),
            modifier = Modifier.menuAnchor().fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = bd.raised) {
            if (allowClear) {
                DropdownMenuItem(text = { Text("—", color = bd.fgMuted) }, onClick = { onSelect(null); open = false })
            }
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label, color = bd.fg) },
                    onClick = { onSelect(option.value); open = false },
                )
            }
        }
    }
}

@Composable
fun Pill(text: String, selected: Boolean = false, color: Color = bd.accent, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(50)
    Surface(
        shape = shape,
        color = if (selected) color.copy(alpha = 0.22f) else bd.raised,
        contentColor = if (selected) color else bd.fgMuted,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) color.copy(alpha = 0.6f) else bd.line),
        modifier = if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), maxLines = 1)
    }
}

@Composable
fun statusLabel(status: String): String = when (JobStatus.of(status)) {
    JobStatus.PENDING -> stringResource(R.string.status_pending)
    JobStatus.PROCESSING -> stringResource(R.string.status_processing)
    JobStatus.DOWNLOADING -> stringResource(R.string.status_downloading)
    JobStatus.COMPLETED -> stringResource(R.string.status_completed)
    JobStatus.FAILED -> stringResource(R.string.status_failed)
    JobStatus.CANCELLED -> stringResource(R.string.status_cancelled)
}

@Composable
fun statusColor(status: String): Color = when (JobStatus.of(status)) {
    JobStatus.PENDING -> bd.fgMuted
    JobStatus.PROCESSING, JobStatus.DOWNLOADING -> bd.accent
    JobStatus.COMPLETED -> bd.green
    JobStatus.FAILED -> bd.danger
    JobStatus.CANCELLED -> bd.warn
}

@Composable
fun StatusBadge(status: String) {
    Pill(text = statusLabel(status), selected = true, color = statusColor(status))
}

@Composable
fun categoryLabel(category: String): String = when (ModelCategory.of(category)) {
    ModelCategory.VIDEO -> stringResource(R.string.cat_video)
    ModelCategory.IMAGE -> stringResource(R.string.cat_image)
    ModelCategory.TEXT -> stringResource(R.string.cat_text)
    ModelCategory.AUDIO -> stringResource(R.string.cat_audio)
    ModelCategory.TTS -> stringResource(R.string.cat_tts)
    ModelCategory.STT -> stringResource(R.string.cat_stt)
    ModelCategory.MULTIMODAL -> stringResource(R.string.cat_multimodal)
}

@Composable
fun categoryColor(category: String): Color = when (ModelCategory.of(category)) {
    ModelCategory.VIDEO -> bd.kindVideo
    ModelCategory.IMAGE, ModelCategory.MULTIMODAL -> bd.kindImage
    ModelCategory.AUDIO, ModelCategory.TTS, ModelCategory.STT -> bd.kindAudio
    ModelCategory.TEXT -> bd.kindText
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Image(painterResource(R.mipmap.ic_launcher), contentDescription = null, modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)))
        Spacer(Modifier.height(14.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = bd.fgMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            action()
        }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = false) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = bd.raised,
        titleContentColor = bd.fg,
        textContentColor = bd.fgMuted,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = if (danger) bd.danger else bd.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel), color = bd.fgMuted) } },
    )
}

@Composable
fun PlayGlyph(size: Int = 40) {
    Box(
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape(50)).background(Color(0xB3000000)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size((size * 0.6).toInt().dp))
    }
}

/** The model name, status, and one line of context for a job row. */
@Composable
fun JobLines(job: JobEntity, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(job.modelName, style = MaterialTheme.typography.titleSmall, color = bd.fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(8.dp))
            StatusBadge(job.status)
        }
        Spacer(Modifier.height(2.dp))
        Text(job.prompt, style = MaterialTheme.typography.bodySmall, color = bd.fgMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        val detail = when (JobStatus.of(job.status)) {
            JobStatus.FAILED -> job.error ?: ""
            JobStatus.PROCESSING, JobStatus.DOWNLOADING -> job.progress?.let { "$it%" } ?: timeText(job.createdAt)
            else -> listOfNotNull(job.providerName, timeText(job.createdAt)).joinToString(" · ")
        }
        Text(detail, style = MaterialTheme.typography.labelSmall, color = bd.fgDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun timeText(ms: Long): String = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(ms))

fun bytesText(bytes: Long): String = when {
    bytes >= 1 shl 30 -> String.format(Locale("id", "ID"), "%.1f GB", bytes / (1 shl 30).toDouble())
    bytes >= 1 shl 20 -> String.format(Locale("id", "ID"), "%.1f MB", bytes / (1 shl 20).toDouble())
    bytes >= 1 shl 10 -> String.format(Locale("id", "ID"), "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

fun durationText(seconds: Int?): String? = seconds?.let { String.format(Locale.US, "%d:%02d", it / 60, it % 60) }


/** A live "02:15" since [since], ticking every second while on screen. */
@Composable
fun ElapsedText(since: Long, modifier: Modifier = Modifier, color: Color = bd.fgMuted) {
    val now by androidx.compose.runtime.produceState(initialValue = System.currentTimeMillis(), since) {
        while (true) {
            value = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000)
        }
    }
    val seconds = ((now - since).coerceAtLeast(0)) / 1000
    Text(String.format(java.util.Locale.US, "%02d:%02d", seconds / 60, seconds % 60), modifier = modifier, color = color, style = MaterialTheme.typography.labelSmall)
}
