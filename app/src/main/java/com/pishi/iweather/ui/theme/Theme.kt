package com.pishi.iweather.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * iWeather redesign tokens, translated from Farzad's reference image:
 * a deep-navy atmosphere, restrained sky-blue accent, translucent glass cards,
 * hairline borders and a clear numeric hierarchy. The day palette is the same
 * system in lighter blue glass rather than a separate visual language.
 *
 * Existing call sites still read [Luna]. New code should prefer the semantic
 * names (Accent, GlassHighlight, GlassPressed, Warning) over legacy hue names.
 */
data class LunaPalette(
    val Bg: Color, val BgDeep: Color, val BgGlow: Color,
    val CardTop: Color, val CardBottom: Color,
    val StrokeA: Color, val StrokeB: Color, val StrokeC: Color,
    val StrokeCyanA: Color, val StrokeCyanB: Color, val StrokeCyanC: Color,
    val Text: Color, val TextSoft: Color, val TextMuted: Color, val TextDim: Color,
    val NavIdle: Color, val Content: Color,
    val Lavender: Color, val Violet: Color, val VioletLight: Color,
    val Teal: Color, val Pink: Color, val Lilac: Color, val Blue: Color,
    val Cyan: Color, val Gold: Color,
    val RingA: Color, val RingB: Color, val RingC: Color, val RingD: Color,
    val IconBoxA: Color, val IconBoxB: Color,
    val Accent: Color, val AccentSoft: Color,
    val GlassHighlight: Color, val GlassPressed: Color, val Warning: Color,
)

val NightPalette = LunaPalette(
    Bg = Color(0xFF07182E), BgDeep = Color(0xFF030D1A), BgGlow = Color(0xFF14507F),
    CardTop = Color(0xFF24547F).copy(alpha = 0.54f),
    CardBottom = Color(0xFF0A2745).copy(alpha = 0.82f),
    StrokeA = Color(0xFFD8EEFF).copy(alpha = 0.42f),
    StrokeB = Color(0xFF7FB8DC).copy(alpha = 0.18f),
    StrokeC = Color(0xFFB9DCF5).copy(alpha = 0.34f),
    StrokeCyanA = Color(0xFFA5E3FF).copy(alpha = 0.62f),
    StrokeCyanB = Color(0xFF38BDF8).copy(alpha = 0.28f),
    StrokeCyanC = Color(0xFF7DD3FC).copy(alpha = 0.50f),
    Text = Color(0xFFF4F9FF), TextSoft = Color(0xFFD7E6F5),
    TextMuted = Color(0xFFA9BED2), TextDim = Color(0xFFB8CBDD),
    NavIdle = Color(0xFFA9BED2), Content = Color(0xFFF7FBFF),
    Lavender = Color(0xFFA9CDEB), Violet = Color(0xFF1D7FC4), VioletLight = Color(0xFF7DD3FC),
    Teal = Color(0xFF2DD4BF), Pink = Color(0xFFF0A6B8), Lilac = Color(0xFF9CC8EA),
    Blue = Color(0xFF38BDF8), Cyan = Color(0xFF67E8F9), Gold = Color(0xFFFACC15),
    RingA = Color(0xFFBAE6FD), RingB = Color(0xFF38BDF8),
    RingC = Color(0xFF2563EB), RingD = Color(0xFF67E8F9),
    IconBoxA = Color(0xFF1D4E79).copy(alpha = 0.72f),
    IconBoxB = Color(0xFF0B2B4E).copy(alpha = 0.88f),
    Accent = Color(0xFF38BDF8), AccentSoft = Color(0xFF38BDF8).copy(alpha = 0.18f),
    GlassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.16f),
    GlassPressed = Color(0xFF7DD3FC).copy(alpha = 0.20f),
    Warning = Color(0xFFFBBF24),
)

val DayPalette = LunaPalette(
    Bg = Color(0xFFBCDCF5), BgDeep = Color(0xFF8FC3EA), BgGlow = Color(0xFFE8F6FF),
    CardTop = Color(0xFFFFFFFF).copy(alpha = 0.64f),
    CardBottom = Color(0xFFDCEEFF).copy(alpha = 0.82f),
    StrokeA = Color(0xFFFFFFFF).copy(alpha = 0.78f),
    StrokeB = Color(0xFF2F7FB8).copy(alpha = 0.24f),
    StrokeC = Color(0xFF5FA8D3).copy(alpha = 0.42f),
    StrokeCyanA = Color(0xFF0369A1).copy(alpha = 0.58f),
    StrokeCyanB = Color(0xFF0284C7).copy(alpha = 0.30f),
    StrokeCyanC = Color(0xFF38BDF8).copy(alpha = 0.48f),
    Text = Color(0xFF0B2742), TextSoft = Color(0xFF173F5F),
    TextMuted = Color(0xFF315B78), TextDim = Color(0xFF274E6B),
    NavIdle = Color(0xFF315B78), Content = Color(0xFF0B2742),
    Lavender = Color(0xFF256B96), Violet = Color(0xFF0369A1), VioletLight = Color(0xFF0284C7),
    Teal = Color(0xFF0F766E), Pink = Color(0xFFBE4B6B), Lilac = Color(0xFF2F7FB8),
    Blue = Color(0xFF0284C7), Cyan = Color(0xFF0891B2), Gold = Color(0xFFB45309),
    RingA = Color(0xFF7DD3FC), RingB = Color(0xFF0284C7),
    RingC = Color(0xFF2563EB), RingD = Color(0xFF0891B2),
    IconBoxA = Color(0xFFFFFFFF).copy(alpha = 0.58f),
    IconBoxB = Color(0xFFBFE3FA).copy(alpha = 0.72f),
    Accent = Color(0xFF0369A1), AccentSoft = Color(0xFF0284C7).copy(alpha = 0.16f),
    GlassHighlight = Color(0xFFFFFFFF).copy(alpha = 0.34f),
    GlassPressed = Color(0xFF0284C7).copy(alpha = 0.18f),
    Warning = Color(0xFF92400E),
)

/** Active-palette facade: existing `Luna.X` call sites keep working; values follow the theme. */
object Luna {
    internal var palette: LunaPalette = NightPalette
    val isDark: Boolean get() = palette === NightPalette
    val Bg: Color get() = palette.Bg
    val BgDeep: Color get() = palette.BgDeep
    val BgGlow: Color get() = palette.BgGlow
    val CardTop: Color get() = palette.CardTop
    val CardBottom: Color get() = palette.CardBottom
    val StrokeA: Color get() = palette.StrokeA
    val StrokeB: Color get() = palette.StrokeB
    val StrokeC: Color get() = palette.StrokeC
    val StrokeCyanA: Color get() = palette.StrokeCyanA
    val StrokeCyanB: Color get() = palette.StrokeCyanB
    val StrokeCyanC: Color get() = palette.StrokeCyanC
    val Text: Color get() = palette.Text
    val TextSoft: Color get() = palette.TextSoft
    val TextMuted: Color get() = palette.TextMuted
    val TextDim: Color get() = palette.TextDim
    val NavIdle: Color get() = palette.NavIdle
    val Content: Color get() = palette.Content
    val Lavender: Color get() = palette.Lavender
    val Violet: Color get() = palette.Violet
    val VioletLight: Color get() = palette.VioletLight
    val Teal: Color get() = palette.Teal
    val Pink: Color get() = palette.Pink
    val Lilac: Color get() = palette.Lilac
    val Blue: Color get() = palette.Blue
    val Cyan: Color get() = palette.Cyan
    val Gold: Color get() = palette.Gold
    val RingA: Color get() = palette.RingA
    val RingB: Color get() = palette.RingB
    val RingC: Color get() = palette.RingC
    val RingD: Color get() = palette.RingD
    val IconBoxA: Color get() = palette.IconBoxA
    val IconBoxB: Color get() = palette.IconBoxB
    val Accent: Color get() = palette.Accent
    val AccentSoft: Color get() = palette.AccentSoft
    val GlassHighlight: Color get() = palette.GlassHighlight
    val GlassPressed: Color get() = palette.GlassPressed
    val Warning: Color get() = palette.Warning
}

object LunaRadii {
    val Card = 24.dp
    val Sheet = 28.dp
    val Tile = 18.dp
    val Pill = 999.dp
}

object LunaSpacing {
    val Screen = 18.dp
    val CardPadding = 18.dp
    val CardGap = 12.dp
    val TileGap = 10.dp
}

object LunaType {
    val HeroTemp = 88.sp
    val ScreenTitle = 24.sp
    val CardTitle = 16.sp
    val Body = 14.sp
    val Caption = 12.sp
}

/** True when the effective UI mood is the dark (night) palette. */
fun themeIsDark(mode: com.pishi.iweather.util.ThemeMode, isDay: Boolean, systemDark: Boolean = true): Boolean = when (mode) {
    com.pishi.iweather.util.ThemeMode.SYSTEM -> systemDark
    com.pishi.iweather.util.ThemeMode.DAY -> false
    com.pishi.iweather.util.ThemeMode.NIGHT -> true
    com.pishi.iweather.util.ThemeMode.AUTO -> !isDay
}

private val DarkScheme = darkColorScheme(
    primary = NightPalette.Accent,
    onPrimary = Color(0xFF03263D),
    secondary = NightPalette.Cyan,
    background = NightPalette.Bg,
    surface = Color(0xFF0B2745),
    surfaceVariant = Color(0xFF12365C),
    secondaryContainer = Color(0xFF164E7A),
    onSecondaryContainer = Color.White,
    primaryContainer = Color(0xFF164E7A),
    onPrimaryContainer = Color.White,
    onBackground = NightPalette.Text,
    onSurface = NightPalette.Text,
    onSurfaceVariant = NightPalette.TextDim,
    outline = Color(0x99B9DCF5),
    outlineVariant = Color(0x557FB8DC),
)

private val LightScheme = lightColorScheme(
    primary = DayPalette.Accent,
    onPrimary = Color.White,
    secondary = DayPalette.Cyan,
    background = DayPalette.Bg,
    surface = Color(0xFFEAF6FF),
    surfaceVariant = Color(0xFFD3EAFB),
    secondaryContainer = Color(0xFFBFE3FA),
    onSecondaryContainer = Color(0xFF0B2742),
    primaryContainer = Color(0xFFBFE3FA),
    onPrimaryContainer = Color(0xFF0B2742),
    onBackground = DayPalette.Text,
    onSurface = DayPalette.Text,
    onSurfaceVariant = DayPalette.TextDim,
    outline = Color(0x8A2F7FB8),
    outlineVariant = Color(0x4D2F7FB8),
)

private val IWeatherTypography = Typography(
    displayLarge = TextStyle(fontSize = LunaType.HeroTemp, lineHeight = 92.sp, fontWeight = FontWeight.Light),
    headlineMedium = TextStyle(fontSize = LunaType.ScreenTitle, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = LunaType.CardTitle, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = LunaType.Body, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = LunaType.Caption, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun IWeatherTheme(
    mode: com.pishi.iweather.util.ThemeMode = com.pishi.iweather.util.ThemeMode.AUTO,
    isDay: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = themeIsDark(mode, isDay, isSystemInDarkTheme())
    // Set before MaterialTheme composes its children: every Luna.* read below follows.
    Luna.palette = if (dark) NightPalette else DayPalette
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        typography = IWeatherTypography,
        content = content,
    )
}

/**
 * Reference-image atmosphere: vertical navy depth with one restrained sky glow.
 * This is a hierarchy device, not decoration on every surface.
 */
fun Modifier.lunaBackdrop(): Modifier = this
    .background(Brush.verticalGradient(listOf(Luna.BgGlow.copy(alpha = 0.72f), Luna.Bg, Luna.BgDeep)))
    .drawBehind {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Luna.BgGlow.copy(alpha = 0.42f), Color.Transparent),
                center = Offset(size.width * 0.82f, size.height * 0.04f),
                radius = size.maxDimension * 0.62f,
            ),
            radius = size.maxDimension * 0.62f,
            center = Offset(size.width * 0.82f, size.height * 0.04f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Luna.Accent.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(size.width * 0.08f, size.height * 0.72f),
                radius = size.maxDimension * 0.48f,
            ),
            radius = size.maxDimension * 0.48f,
            center = Offset(size.width * 0.08f, size.height * 0.72f),
        )
    }

/**
 * Glass surface from the reference: translucent navy/blue fill, hairline edge,
 * soft elevation. [cyan] is the selected/emphasis variant, not a second theme.
 */
fun Modifier.lunaGlass(radius: Dp = LunaRadii.Card, cyan: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    val border = if (cyan) {
        Brush.linearGradient(listOf(Luna.StrokeCyanA, Luna.StrokeCyanB, Luna.StrokeCyanC))
    } else {
        Brush.linearGradient(listOf(Luna.StrokeA, Luna.StrokeB, Luna.StrokeC))
    }
    return this
        .shadow(
            elevation = 10.dp,
            shape = shape,
            ambientColor = Luna.BgDeep.copy(alpha = 0.34f),
            spotColor = Luna.BgDeep.copy(alpha = 0.28f),
        )
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    if (cyan) Luna.GlassPressed else Luna.CardTop,
                    Luna.CardBottom,
                ),
            ),
            shape,
        )
        .border(1.dp, border, shape)
}
