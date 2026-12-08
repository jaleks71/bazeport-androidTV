package io.github.jaleks71.bazeporttv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object BazeColors {
    val Background = Color(0xFF07111C)
    val Surface = Color(0xFF0E1E30)
    val SurfaceElevated = Color(0xFF152B44)
    val SurfaceRail = Color(0xFF0A1726)
    val Accent = Color(0xFF00AEEF)
    val AccentDark = Color(0xFF004781)
    val TextPrimary = Color(0xFFF2F6FA)
    val TextSecondary = Color(0xFF9AB0C6)
    val TextMuted = Color(0xFF6B849E)
    val FocusBorder = Color(0xFF00C2FF)
    val Error = Color(0xFFEF5350)
    val Success = Color(0xFF4CAF50)
}

private val BazeDarkColorScheme = darkColorScheme(
    primary = BazeColors.Accent,
    onPrimary = Color(0xFF04131E),
    secondary = BazeColors.AccentDark,
    onSecondary = BazeColors.TextPrimary,
    background = BazeColors.Background,
    onBackground = BazeColors.TextPrimary,
    surface = BazeColors.Surface,
    onSurface = BazeColors.TextPrimary,
    surfaceVariant = BazeColors.SurfaceElevated,
    onSurfaceVariant = BazeColors.TextSecondary,
    error = BazeColors.Error
)

@Composable
fun BazeportTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BazeDarkColorScheme,
        content = content
    )
}
