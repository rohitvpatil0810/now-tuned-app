package net.rohitpatil.nowtuned.ui.theme

import androidx.compose.ui.graphics.Color

// Palette matched to the Chrome extension (tailwind.config.js):
// charcoal-black #121212, light-green #ACF39D, orange-web #F9A620.
val CharcoalBlack = Color(0xFF121212)
val LightGreen = Color(0xFFACF39D)

// LightGreen at 5% alpha composited over CharcoalBlack — the extension
// popup card's tinted background, blended to an opaque full-screen color.
val LightGreenTint = Color(0xFF1A1D19)
val OrangeWeb = Color(0xFFF9A620)

// Tailwind gray-300 / gray-400 used for secondary text in the popup.
val Gray300 = Color(0xFFD1D5DB)
val Gray400 = Color(0xFF9CA3AF)

// Tailwind green-400, used for the "Saved" confirmation.
val Green400 = Color(0xFF4ADE80)
