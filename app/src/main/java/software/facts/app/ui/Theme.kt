package software.facts.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Same accent as the iOS app and the web.
private val Light = lightColorScheme(
    primary = Color(0xFF0E7A4E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3F0E1),
    onPrimaryContainer = Color(0xFF00391F),
    secondary = Color(0xFF4E6356),
    secondaryContainer = Color(0xFFD0E8D8),
    onSecondaryContainer = Color(0xFF0B1F15),
    background = Color(0xFFF4F6F4),
    surface = Color(0xFFF4F6F4),
    onSurfaceVariant = Color(0xFF5A635C),
    surfaceVariant = Color(0xFFDDE5DE),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFECF0EC),
    surfaceContainerHigh = Color(0xFFE8EDE8),
    surfaceContainerHighest = Color(0xFFE1E7E2),
    outline = Color(0xFF727B74),
    outlineVariant = Color(0xFFC3CBC4),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF17A46A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF00522F),
    onPrimaryContainer = Color(0xFFD3F0E1),
    secondaryContainer = Color(0xFF1F3A2C),
    onSecondaryContainer = Color(0xFFD0E8D8),
    background = Color(0xFF101411),
    surface = Color(0xFF101411),
    surfaceContainerLowest = Color(0xFF0B0F0C),
    surfaceContainerLow = Color(0xFF1A1F1B),
    surfaceContainer = Color(0xFF1C211D),
    surfaceContainerHigh = Color(0xFF272B28),
    surfaceContainerHighest = Color(0xFF313632),
)

/** Report and advance states. Lightened in the dark theme, where the darker tones lose their contrast. */
object StatusColors {
    val accepted: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFF4CCB84) else Color(0xFF1E9E57)

    val pending: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFFB24D) else Color(0xFFE08600)

    val denied: Color
        @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFF6F63) else Color(0xFFD93025)
}

@Composable
fun FactsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
