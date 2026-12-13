package net.rohitpatil.nowtuned.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Always-dark scheme matching the Chrome extension popup:
// charcoal-black background, light-green primary, gray-300 secondary text.
private val NowTunedColorScheme = darkColorScheme(
    primary = LightGreen,
    onPrimary = Color.Black,
    secondary = OrangeWeb,
    onSecondary = Color.Black,
    tertiary = LightGreen,
    background = CharcoalBlack,
    onBackground = Color.White,
    surface = CharcoalBlack,
    onSurface = Color.White,
    surfaceVariant = CharcoalBlack,
    onSurfaceVariant = Gray300,
    outline = Gray400,
    error = OrangeWeb,
    onError = Color.Black
)

@Composable
fun NowTunedTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NowTunedColorScheme,
        typography = Typography,
        content = content
    )
}
