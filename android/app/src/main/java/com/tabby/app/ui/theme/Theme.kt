package com.tabby.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.tabby.app.R

/** Tabby's palette, from the design canvas. */
@Immutable
data class TabbyColors(
    val bg: Color, val card: Color, val ink: Color, val ink2: Color, val line: Color,
    val brand: Color, val onBrand: Color, val brandSoft: Color, val brandText: Color,
    val owed: Color, val owedSoft: Color, val owe: Color, val oweSoft: Color, val field: Color,
    val mute: Color, val dark: Boolean,
)

val Light = TabbyColors(
    bg = Color(0xFFFFFFFF), card = Color(0xFFF7F5F2), ink = Color(0xFF1C1B1A), ink2 = Color(0xFF6B6863), line = Color(0xFFECEAE6),
    brand = Color(0xFFF2683C), onBrand = Color(0xFF1C1B1A), brandSoft = Color(0xFFFFEDE4), brandText = Color(0xFFC94F24),
    owed = Color(0xFF11795B), owedSoft = Color(0xFFE6F3EE), owe = Color(0xFFC2410C), oweSoft = Color(0xFFFDEBE3), field = Color(0xFFE3E0DB),
    mute = Color(0xFFDAD6D0), dark = false,
)
val Dark = TabbyColors(
    bg = Color(0xFF141312), card = Color(0xFF1F1D1B), ink = Color(0xFFF4F1EC), ink2 = Color(0xFFA8A39C), line = Color(0xFF2A2826),
    brand = Color(0xFFF2683C), onBrand = Color(0xFF1C1B1A), brandSoft = Color(0xFF3A2218), brandText = Color(0xFFFF8A5C),
    owed = Color(0xFF4CC49A), owedSoft = Color(0xFF17342A), owe = Color(0xFFFF8A5C), oweSoft = Color(0xFF3A2218), field = Color(0xFF3A3734),
    mute = Color(0xFF45413D), dark = true,
)

val LocalTabby = staticCompositionLocalOf { Light }
object Tabby { val c: TabbyColors @Composable get() = LocalTabby.current }

private fun geist(w: Int) = Font(R.font.geist, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Geist = FontFamily(geist(400), geist(500), geist(600), geist(700))

private fun t(size: Int, w: Int, track: Double = -0.011, lh: Double = 1.35) =
    TextStyle(fontFamily = Geist, fontSize = size.sp, fontWeight = FontWeight(w), letterSpacing = track.em, lineHeight = (size * lh).sp)

val TabbyType = Typography(
    displayLarge = t(56, 700, -0.05, 1.0), displayMedium = t(48, 700, -0.05, 1.05), displaySmall = t(34, 700, -0.04, 1.1),
    headlineLarge = t(32, 700, -0.04, 1.15), headlineMedium = t(26, 700, -0.03, 1.2), headlineSmall = t(20, 600, -0.02, 1.25),
    titleLarge = t(18, 600, -0.02), titleMedium = t(16, 600), titleSmall = t(15, 600),
    bodyLarge = t(16, 400, lh = 1.5), bodyMedium = t(15, 400, lh = 1.45), bodySmall = t(13, 400, lh = 1.4),
    labelLarge = t(16, 600), labelMedium = t(13, 500), labelSmall = t(11, 500),
)

@Composable
fun TabbyTheme(mode: String = "system", content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val c = if (dark) Dark else Light
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = c.brand, onPrimary = c.onBrand, background = c.bg, onBackground = c.ink, surface = c.bg, onSurface = c.ink,
        surfaceVariant = c.card, onSurfaceVariant = c.ink2, outline = c.field, outlineVariant = c.line, secondaryContainer = c.brandSoft,
    )
    CompositionLocalProvider(LocalTabby provides c) {
        MaterialTheme(colorScheme = scheme, typography = TabbyType, content = content)
    }
}
