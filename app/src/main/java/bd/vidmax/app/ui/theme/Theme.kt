package bd.vidmax.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val VidMaxDark = darkColorScheme(
    primary = Color(0xFFFF3B45),
    secondary = Color(0xFFFF7A45),
    background = Color(0xFF101014),
    surface = Color(0xFF1A1A21)
)

private val VidMaxLight = lightColorScheme(
    primary = Color(0xFFD92332),
    secondary = Color(0xFFB84B2C),
    background = Color(0xFFF7F7FA),
    surface = Color(0xFFFFFFFF)
)

@Composable
fun VidMaxTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) VidMaxDark else VidMaxLight,
        content = content
    )
}
