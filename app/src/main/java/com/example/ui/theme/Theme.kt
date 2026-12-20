package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Accent
import com.example.data.DensityMode
import com.example.data.Settings
import com.example.data.SurfaceStyle
import com.example.data.TextScaleMode
import com.example.data.ThumbSize

val VelourBg = Color(0xFF0C0D10)
val VelourSurface = Color(0xFF16181D)
val VelourSurface2 = Color(0xFF22252C)
val VelourFg = Color(0xFFF4F0E6)
val VelourMuted = Color(0xFF9C968C)
val VelourFaint = Color(0xFF6E695F)
val VelourLine = Color(0xFF2C2E34)
val VelourDanger = Color(0xFFD98984)

val AccentBrass = Color(0xFFE0A15C)
val AccentBrassInk = Color(0xFF24170C)
val AccentSage = Color(0xFF9CBA90)
val AccentSageInk = Color(0xFF142016)
val AccentIce = Color(0xFF97C0D4)
val AccentIceInk = Color(0xFF0E1C24)
val AccentRose = Color(0xFFE0A09A)
val AccentRoseInk = Color(0xFF2A1412)

val FrauncesFontFamily = FontFamily(
    Font(R.font.fraunces, FontWeight.Normal),
    Font(R.font.fraunces, FontWeight.Medium),
    Font(R.font.fraunces, FontWeight.SemiBold),
    Font(R.font.fraunces, FontWeight.Normal, FontStyle.Italic),
)

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit, FontWeight.Normal),
    Font(R.font.outfit, FontWeight.Medium),
    Font(R.font.outfit, FontWeight.SemiBold),
)

@Immutable
data class VelourTokens(
    val bg: Color = VelourBg,
    val surface: Color = VelourSurface,
    val surface2: Color = VelourSurface2,
    val fg: Color = VelourFg,
    val muted: Color = VelourMuted,
    val faint: Color = VelourFaint,
    val line: Color = VelourLine,
    val danger: Color = VelourDanger,
    val accent: Color = AccentBrass,
    val accentInk: Color = AccentBrassInk,
    val ambient1: Color = AccentBrass,
    val ambient2: Color = Color(0xFF3A2A1C),
    val panelAlpha: Float = 0.82f,
    val cardRadius: Dp = 20.dp,
    val artRadius: Dp = 18.dp,
    val rowMinHeight: Dp = 70.dp,
    val pagePaddingX: Dp = 20.dp,
    val stackGap: Dp = 18.dp,
    val thumbSize: Dp = 48.dp,
    val fontScale: Float = 1f,
) {
    val panelColor: Color
        get() = surface.copy(alpha = panelAlpha.coerceIn(0.35f, 1f))

    val panelBorder: Color
        get() = fg.copy(alpha = 0.08f)
}

val LocalVelourTokens = staticCompositionLocalOf { VelourTokens() }

object Velour {
    val tokens: VelourTokens
        @Composable get() = LocalVelourTokens.current
}

fun accentColors(accent: Accent): Pair<Color, Color> = when (accent) {
    Accent.BRASS -> AccentBrass to AccentBrassInk
    Accent.SAGE -> AccentSage to AccentSageInk
    Accent.ICE -> AccentIce to AccentIceInk
    Accent.ROSE -> AccentRose to AccentRoseInk
}

private fun velourTypography(scale: Float): Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = (46f * scale).sp,
        lineHeight = (50f * scale).sp,
        letterSpacing = (-0.5).sp,
        color = VelourFg,
    ),
    headlineLarge = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = (34f * scale).sp,
        lineHeight = (39f * scale).sp,
        letterSpacing = (-0.3).sp,
        color = VelourFg,
    ),
    headlineMedium = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = (28f * scale).sp,
        lineHeight = (33f * scale).sp,
        color = VelourFg,
    ),
    titleLarge = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = (23f * scale).sp,
        lineHeight = (28f * scale).sp,
        color = VelourFg,
    ),
    titleMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = (16f * scale).sp,
        lineHeight = (22f * scale).sp,
        color = VelourFg,
    ),
    bodyLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = (15.5f * scale).sp,
        lineHeight = (22f * scale).sp,
        color = VelourFg,
    ),
    bodyMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = (14f * scale).sp,
        lineHeight = (20f * scale).sp,
        color = VelourMuted,
    ),
    labelLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = (13.5f * scale).sp,
        lineHeight = (18f * scale).sp,
        color = VelourFg,
    ),
    labelMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = (12f * scale).sp,
        lineHeight = (16f * scale).sp,
        color = VelourMuted,
    ),
    labelSmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = (11f * scale).sp,
        lineHeight = (14f * scale).sp,
        letterSpacing = 2.2.sp,
        color = VelourMuted,
    ),
)

@Composable
fun VelourTheme(
    settings: Settings,
    ambientPair: Pair<Color, Color>?,
    content: @Composable () -> Unit,
) {
    val (accent, accentInk) = accentColors(settings.accent)
    val scale = when (settings.textScale) {
        TextScaleMode.COMPACT -> 0.91f
        TextScaleMode.DEFAULT -> 1f
        TextScaleMode.LARGE -> 1.1f
    }
    val density = settings.density
    val thumbDp = when (settings.thumbSize) {
        ThumbSize.SM -> 40.dp
        ThumbSize.MD -> 48.dp
        ThumbSize.LG -> 56.dp
    }
    val panelAlpha = if (settings.surfaceStyle == SurfaceStyle.SOLID) 1f else settings.panel
    val tokens = VelourTokens(
        accent = accent,
        accentInk = accentInk,
        ambient1 = ambientPair?.first ?: accent,
        ambient2 = ambientPair?.second ?: accent.copy(alpha = 0.4f),
        panelAlpha = panelAlpha,
        cardRadius = settings.cardRadius.dp,
        artRadius = settings.artRadius.dp,
        rowMinHeight = if (density == DensityMode.COMPACT) 58.dp else 70.dp,
        pagePaddingX = if (density == DensityMode.COMPACT) 16.dp else 20.dp,
        stackGap = if (density == DensityMode.COMPACT) 12.dp else 20.dp,
        thumbSize = thumbDp,
        fontScale = scale,
    )

    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = accentInk,
        secondary = accent,
        onSecondary = accentInk,
        background = VelourBg,
        onBackground = VelourFg,
        surface = VelourSurface,
        onSurface = VelourFg,
        surfaceVariant = VelourSurface2,
        onSurfaceVariant = VelourMuted,
        outline = VelourLine,
        error = VelourDanger,
        onError = VelourBg,
    )

    CompositionLocalProvider(LocalVelourTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = velourTypography(scale),
            content = content,
        )
    }
}
