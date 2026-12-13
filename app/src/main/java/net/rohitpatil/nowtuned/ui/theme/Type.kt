package net.rohitpatil.nowtuned.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import net.rohitpatil.nowtuned.R

// Lexend Deca, the Chrome extension's font (bundled from Google Fonts, OFL).
val LexendDeca = FontFamily(
    Font(R.font.lexend_deca_regular, FontWeight.Normal),
    Font(R.font.lexend_deca_regular, FontWeight.W400),
    Font(R.font.lexend_deca_medium, FontWeight.Medium),
    Font(R.font.lexend_deca_semibold, FontWeight.SemiBold),
    Font(R.font.lexend_deca_bold, FontWeight.Bold)
)

private val defaults = Typography()

private fun TextStyle.lexend() = copy(fontFamily = LexendDeca)

// Material typography with every style set in Lexend Deca, matching the
// extension's font-lexend-deca on all popup text.
val Typography = Typography(
    displayLarge = defaults.displayLarge.lexend(),
    displayMedium = defaults.displayMedium.lexend(),
    displaySmall = defaults.displaySmall.lexend(),
    headlineLarge = defaults.headlineLarge.lexend(),
    headlineMedium = defaults.headlineMedium.lexend(),
    headlineSmall = defaults.headlineSmall.lexend(),
    titleLarge = defaults.titleLarge.lexend(),
    titleMedium = defaults.titleMedium.lexend(),
    titleSmall = defaults.titleSmall.lexend(),
    bodyLarge = defaults.bodyLarge.lexend(),
    bodyMedium = defaults.bodyMedium.lexend(),
    bodySmall = defaults.bodySmall.lexend(),
    labelLarge = defaults.labelLarge.lexend(),
    labelMedium = defaults.labelMedium.lexend(),
    labelSmall = defaults.labelSmall.lexend()
)
