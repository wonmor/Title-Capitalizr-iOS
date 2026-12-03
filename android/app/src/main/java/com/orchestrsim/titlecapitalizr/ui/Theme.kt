package com.orchestrsim.titlecapitalizr.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** "Folio": paper canvas, serif for the words, quiet sans chrome, hairline rules. Tokens from DESIGN.md. */
@Immutable
data class FolioColors(
    val ground: Color, val card: Color, val groundSoft: Color, val ink: Color, val inkSecondary: Color,
    val rule: Color, val accent: Color, val onAccent: Color, val highlight: Color, val oxblood: Color,
    val isDark: Boolean,
)

val FolioLight = FolioColors(
    ground = Color(0xFFF6F3EC), card = Color(0xFFFFFDF8), groundSoft = Color(0xFFEFEADF), ink = Color(0xFF1E1C18),
    inkSecondary = Color(0xFF5F594E), rule = Color(0xFFDCD4C4), accent = Color(0xFF23407A), onAccent = Color(0xFFFFFDF8),
    highlight = Color(0xFFF4E6A8), oxblood = Color(0xFF8E2C22), isDark = false,
)

val FolioDark = FolioColors(
    ground = Color(0xFF15140F), card = Color(0xFF1F1D18), groundSoft = Color(0xFF1A1914), ink = Color(0xFFECE6D8),
    inkSecondary = Color(0xFFA59E8F), rule = Color(0xFF39352C), accent = Color(0xFF9BB6EC), onAccent = Color(0xFF15140F),
    highlight = Color(0xFF4A3F17), oxblood = Color(0xFFE58A7C), isDark = true,
)

enum class ThemeChoice(val label: String) { SYSTEM("Follow system"), LIGHT("Light"), DARK("Dark") }

val LocalFolio = staticCompositionLocalOf { FolioLight }

object Folio {
    val colors: FolioColors @Composable get() = LocalFolio.current
    val serif = FontFamily.Serif

    /** Result title 30/36 semibold (tablet 38). */
    fun resultTitle(tablet: Boolean) = TextStyle(fontFamily = serif, fontWeight = FontWeight.SemiBold,
        fontSize = if (tablet) 38.sp else 30.sp, lineHeight = if (tablet) 46.sp else 38.sp)
    val editor = TextStyle(fontFamily = serif, fontSize = 22.sp, lineHeight = 30.sp)
    val display = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp)
    val serifBody = TextStyle(fontFamily = serif, fontSize = 17.sp, lineHeight = 25.sp)
    val serifRow = TextStyle(fontFamily = serif, fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)
    val bodyBold = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val caption = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
    val button = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    val smallCaps = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
    val mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 20.sp)
    val heading = TextStyle(fontFamily = serif, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
fun FolioTheme(choice: ThemeChoice, content: @Composable () -> Unit) {
    val dark = when (choice) { ThemeChoice.SYSTEM -> isSystemInDarkTheme(); ThemeChoice.LIGHT -> false; ThemeChoice.DARK -> true }
    val c = if (dark) FolioDark else FolioLight
    val scheme = if (dark) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, background = c.ground, onBackground = c.ink, surface = c.card,
        onSurface = c.ink, surfaceVariant = c.groundSoft, onSurfaceVariant = c.inkSecondary, outline = c.rule,
        outlineVariant = c.rule, error = c.oxblood, surfaceContainerLow = c.card, surfaceContainer = c.card,
        surfaceContainerHigh = c.card, surfaceContainerHighest = c.groundSoft,
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent, background = c.ground, onBackground = c.ink, surface = c.card,
        onSurface = c.ink, surfaceVariant = c.groundSoft, onSurfaceVariant = c.inkSecondary, outline = c.rule,
        outlineVariant = c.rule, error = c.oxblood, surfaceContainerLow = c.card, surfaceContainer = c.card,
        surfaceContainerHigh = c.card, surfaceContainerHighest = c.groundSoft,
    )
    CompositionLocalProvider(LocalFolio provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
