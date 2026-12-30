package app.bdstudios.videogenerator.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.bdstudios.videogenerator.R
import app.bdstudios.videogenerator.data.ThemeMode

/** The BD Studios palette: near-black page, graphite panels, violet accent. */
@Immutable
data class BdColors(
    val page: Color,
    val panel: Color,
    val raised: Color,
    val field: Color,
    val line: Color,
    val lineStrong: Color,
    val fg: Color,
    val fgMuted: Color,
    val fgDim: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val green: Color,
    val warn: Color,
    val danger: Color,
    val kindVideo: Color,
    val kindImage: Color,
    val kindAudio: Color,
    val kindText: Color,
)

val BdDark = BdColors(
    page = Color(0xFF0A0A0A),
    panel = Color(0xFF111215),
    raised = Color(0xFF1A1C20),
    field = Color(0xFF202228),
    line = Color(0xFF25272C),
    lineStrong = Color(0xFF3A3D44),
    fg = Color(0xFFF5F5F3),
    fgMuted = Color(0xFF9C9D9C),
    fgDim = Color(0xFF6B6865),
    accent = Color(0xFF7C3AED),
    accentSoft = Color(0x2E7C3AED),
    onAccent = Color(0xFFFFFFFF),
    green = Color(0xFF30D158),
    warn = Color(0xFFFFB340),
    danger = Color(0xFFFF453A),
    kindVideo = Color(0xFF3373D1),
    kindImage = Color(0xFF9F63D6),
    kindAudio = Color(0xFF34C46F),
    kindText = Color(0xFFCF5A99),
)

val BdLight = BdColors(
    page = Color(0xFFF5F5F3),
    panel = Color(0xFFFFFFFF),
    raised = Color(0xFFECECEA),
    field = Color(0xFFF0F0EE),
    line = Color(0xFFE1E1DE),
    lineStrong = Color(0xFFC9C9C5),
    fg = Color(0xFF141416),
    fgMuted = Color(0xFF5E5E60),
    fgDim = Color(0xFF8A8A8C),
    accent = Color(0xFF6D28D9),
    accentSoft = Color(0x1F6D28D9),
    onAccent = Color(0xFFFFFFFF),
    green = Color(0xFF1E9E45),
    warn = Color(0xFFB26B00),
    danger = Color(0xFFD92D20),
    kindVideo = Color(0xFF2A5FB4),
    kindImage = Color(0xFF7D45B5),
    kindAudio = Color(0xFF1E9E45),
    kindText = Color(0xFFB0457E),
)

val LocalBd = staticCompositionLocalOf { BdDark }

private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private fun scheme(c: BdColors) = darkColorScheme(
    primary = c.accent,
    onPrimary = c.onAccent,
    primaryContainer = c.accentSoft,
    onPrimaryContainer = c.fg,
    secondary = c.lineStrong,
    onSecondary = c.fg,
    background = c.page,
    onBackground = c.fg,
    surface = c.page,
    onSurface = c.fg,
    surfaceVariant = c.raised,
    onSurfaceVariant = c.fgMuted,
    surfaceContainer = c.panel,
    surfaceContainerLow = c.panel,
    surfaceContainerHigh = c.raised,
    surfaceContainerHighest = c.field,
    outline = c.lineStrong,
    outlineVariant = c.line,
    error = c.danger,
    onError = Color.White,
)

private fun typography(): Typography {
    val base = Typography()
    fun TextStyle.inter() = copy(fontFamily = Inter)
    return base.copy(
        displaySmall = base.displaySmall.inter(),
        headlineMedium = base.headlineMedium.inter().copy(fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.inter().copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.inter().copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.inter().copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.inter().copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.inter(),
        bodyMedium = base.bodyMedium.inter(),
        bodySmall = base.bodySmall.inter(),
        labelLarge = base.labelLarge.inter().copy(fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.inter(),
        labelSmall = base.labelSmall.inter().copy(fontSize = 11.sp, letterSpacing = 0.3.sp),
    )
}

@Composable
fun BdTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (dark) BdDark else BdLight
    androidx.compose.runtime.CompositionLocalProvider(LocalBd provides colors) {
        MaterialTheme(colorScheme = scheme(colors), typography = typography(), content = content)
    }
}

/** Shorthand: `bd.accent`. */
val bd: BdColors
    @Composable get() = LocalBd.current
