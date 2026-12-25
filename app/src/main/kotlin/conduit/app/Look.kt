package conduit.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Tape-measure yellow marks a choice or a pipe mark, and nothing else.
val Tape = Color(0xFFFFC629)
private val Ink = Color(0xFF172126)

private val Light = lightColorScheme(
    primary = Color(0xFF1F4E5F), onPrimary = Color.White, primaryContainer = Tape, onPrimaryContainer = Ink,
    secondary = Color(0xFF4A5B63), onSecondary = Color.White, secondaryContainer = Tape, onSecondaryContainer = Ink,
    background = Color(0xFFF1F4F5), onBackground = Ink, surface = Color(0xFFF1F4F5), onSurface = Ink,
    surfaceVariant = Color(0xFFDDE4E7), onSurfaceVariant = Color(0xFF45555D),
    surfaceContainer = Color.White, surfaceContainerLow = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFE3E9EC),
    outline = Color(0xFF6B7B83), outlineVariant = Color(0xFFC3CED3),
    error = Color(0xFFA62B1F), errorContainer = Color(0xFFFBE0DB), onErrorContainer = Color(0xFF5E140C),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF9CCBDB), onPrimary = Color(0xFF07323F), primaryContainer = Tape, onPrimaryContainer = Ink,
    secondary = Color(0xFFB4C5CD), onSecondary = Ink, secondaryContainer = Tape, onSecondaryContainer = Ink,
    background = Color(0xFF10181C), onBackground = Color(0xFFE6EDF0), surface = Color(0xFF10181C), onSurface = Color(0xFFE6EDF0),
    surfaceVariant = Color(0xFF2B383E), onSurfaceVariant = Color(0xFFB4C2C9),
    surfaceContainer = Color(0xFF1B262B), surfaceContainerLow = Color(0xFF1B262B), surfaceContainerHigh = Color(0xFF223036), surfaceContainerHighest = Color(0xFF2B383E),
    outline = Color(0xFF8A9AA2), outlineVariant = Color(0xFF3B4A51),
    error = Color(0xFFFFB4A8), errorContainer = Color(0xFF5E1B13), onErrorContainer = Color(0xFFFFDAD3),
)

private val Type = Typography().let { t ->
    fun TextStyle.even() = copy(fontFeatureSettings = "tnum")
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold).even(),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold).even(),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp).even(),
        bodyLarge = t.bodyLarge.even(), bodyMedium = t.bodyMedium.even(),
        labelLarge = t.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold).even(),
    )
}

@Composable
fun isDark(theme: Theme): Boolean = when (theme) {
    Theme.SYSTEM -> isSystemInDarkTheme()
    Theme.LIGHT -> false
    Theme.DARK -> true
}

@Composable
fun ConduitTheme(theme: Theme, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isDark(theme)) Dark else Light, typography = Type, content = content)
