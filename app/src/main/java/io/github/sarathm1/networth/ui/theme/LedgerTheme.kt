package io.github.sarathm1.networth.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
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
import io.github.sarathm1.networth.R

/**
 * The "Ledger" palette (decided in "What visual style should NetWorth have?"): a fixed
 * paper/ink palette — no Material You dynamic colour — that follows the system light/dark setting.
 */
@Immutable
data class LedgerColors(
    val paper: Color, val ink: Color, val muted: Color, val rule: Color,
    val gain: Color, val owe: Color, val tint: Color,
)

val LedgerLight = LedgerColors(
    paper = Color(0xFFF5F0E6), ink = Color(0xFF1C2320), muted = Color(0xFF6E6B60), rule = Color(0xFFD9D0BE),
    gain = Color(0xFF1F5A43), owe = Color(0xFFA2382B), tint = Color(0xFFEDE6D8),
)
val LedgerDark = LedgerColors(
    paper = Color(0xFF121512), ink = Color(0xFFECE6D8), muted = Color(0xFF9A9585), rule = Color(0xFF2E322C),
    gain = Color(0xFF86C9A5), owe = Color(0xFFE39080), tint = Color(0xFF1B1F1B),
)

val LocalLedgerColors = staticCompositionLocalOf { LedgerLight }

/** DM Serif Display for headline numerals and headings. It has no ₹ glyph; set ₹ in [Inter]. */
val SerifDisplay = FontFamily(Font(R.font.dm_serif_display))

private fun inter(weight: Int) =
    Font(R.font.inter, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** Inter (variable) for everything else. */
val Inter = FontFamily(inter(400), inter(500), inter(600))

/** Ledger text styles not covered by the Material type scale. Amounts always use tabular figures. */
object LedgerType {
    @Composable fun serif(size: Float) =
        TextStyle(fontFamily = SerifDisplay, fontSize = size.sp, lineHeight = (size * 1.12f).sp, color = LocalLedgerColors.current.ink)
    @Composable fun caps() =
        TextStyle(fontFamily = Inter, fontSize = 11.sp, letterSpacing = 0.14.em, fontWeight = FontWeight.Medium, color = LocalLedgerColors.current.muted)
}

private fun typography(): Typography {
    val base = Typography()
    fun TextStyle.inter() = copy(fontFamily = Inter, fontFeatureSettings = "tnum")
    fun TextStyle.serif() = copy(fontFamily = SerifDisplay, fontWeight = FontWeight.Normal)
    return base.copy(
        displayLarge = base.displayLarge.serif(), displayMedium = base.displayMedium.serif(), displaySmall = base.displaySmall.serif(),
        headlineLarge = base.headlineLarge.serif(), headlineMedium = base.headlineMedium.serif(), headlineSmall = base.headlineSmall.serif(),
        titleLarge = base.titleLarge.serif(), titleMedium = base.titleMedium.inter(), titleSmall = base.titleSmall.inter(),
        bodyLarge = base.bodyLarge.inter(), bodyMedium = base.bodyMedium.inter(), bodySmall = base.bodySmall.inter(),
        labelLarge = base.labelLarge.inter(), labelMedium = base.labelMedium.inter(), labelSmall = base.labelSmall.inter(),
    )
}

/** Material 3 mapped onto the Ledger palette, so system chrome (sheets, menus, fields) matches. */
@Composable
fun LedgerTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val p = if (dark) LedgerDark else LedgerLight
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = p.ink, onPrimary = p.paper, secondary = p.muted, onSecondary = p.paper,
        background = p.paper, onBackground = p.ink, surface = p.paper, onSurface = p.ink,
        surfaceVariant = p.tint, onSurfaceVariant = p.muted,
        surfaceContainerLowest = p.paper, surfaceContainerLow = p.tint, surfaceContainer = p.tint,
        surfaceContainerHigh = p.tint, surfaceContainerHighest = p.tint,
        outline = p.muted, outlineVariant = p.rule, error = p.owe, onError = p.paper,
    )
    MaterialTheme(colorScheme = scheme, typography = typography()) {
        CompositionLocalProvider(LocalLedgerColors provides p, LocalContentColor provides p.ink, content = content)
    }
}
