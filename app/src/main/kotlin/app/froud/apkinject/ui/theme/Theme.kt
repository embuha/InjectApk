package app.froud.apkinject.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val InjectApkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Bg,
    primaryContainer = AccentDark,
    onPrimaryContainer = TextPrimary,
    secondary = Accent,
    onSecondary = Bg,
    background = Bg,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = Outline,
    error = Danger,
    onError = TextPrimary,
)

@Composable
fun InjectApkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = InjectApkColors,
        typography = InjectApkTypography,
        content = content,
    )
}
