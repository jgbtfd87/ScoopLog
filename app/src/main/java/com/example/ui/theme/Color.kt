package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.data.model.PaletteId

// Semantic status accents tuned for clean legibility on light & dark surfaces
val StatusFreshLight = Color(0xFF1F8A4C)
val StatusFreshDark = Color(0xFF28B86A)
val StatusWarningLight = Color(0xFFC26A00)
val StatusWarningDark = Color(0xFFFFB020)
val StatusOverdueLight = Color(0xFFC62828)
val StatusOverdueDark = Color(0xFFFF5252)

private val DarkInk = Color(0xFF0F1114)
private val LightInk = Color(0xFFFFFFFF)

private data class PaletteTokens(
    val darkAccent: Color,
    val lightAccent: Color,
    val tertiaryHueShift: Float = 40f,
    val surfaceTintSat: Float = 0.14f,
    val borderSat: Float = 0.34f,
    val isAchromatic: Boolean = false
)

private val PALETTE_TOKENS: Map<PaletteId, PaletteTokens> = mapOf(
    PaletteId.CRIMSON to PaletteTokens(
        darkAccent = Color(0xFFE53935),
        lightAccent = Color(0xFFD32F2F),
        tertiaryHueShift = 36f,
        surfaceTintSat = 0.16f,
        borderSat = 0.38f
    ),
    PaletteId.ROSE to PaletteTokens(
        darkAccent = Color(0xFFDF226C),
        lightAccent = Color(0xFFD81B60),
        tertiaryHueShift = -34f,
        surfaceTintSat = 0.16f,
        borderSat = 0.38f
    ),
    PaletteId.CORAL to PaletteTokens(
        darkAccent = Color(0xFFFF6B2B),
        lightAccent = Color(0xFFE65100),
        tertiaryHueShift = 38f,
        surfaceTintSat = 0.15f,
        borderSat = 0.38f
    ),
    PaletteId.TERRACOTTA to PaletteTokens(
        darkAccent = Color(0xFFB8522C),
        lightAccent = Color(0xFF8E4427),
        tertiaryHueShift = 58f,
        surfaceTintSat = 0.14f,
        borderSat = 0.30f
    ),
    PaletteId.HONEY to PaletteTokens(
        darkAccent = Color(0xFFF5B800),
        lightAccent = Color(0xFFD99B00),
        tertiaryHueShift = 72f,
        surfaceTintSat = 0.14f,
        borderSat = 0.36f
    ),
    PaletteId.SAGE to PaletteTokens(
        darkAccent = Color(0xFF28B86A),
        lightAccent = Color(0xFF1F8A4C),
        tertiaryHueShift = -48f,
        surfaceTintSat = 0.14f,
        borderSat = 0.34f
    ),
    PaletteId.TEAL to PaletteTokens(
        darkAccent = Color(0xFF00C8D7),
        lightAccent = Color(0xFF008996),
        tertiaryHueShift = 44f,
        surfaceTintSat = 0.15f,
        borderSat = 0.36f
    ),
    PaletteId.OCEAN to PaletteTokens(
        darkAccent = Color(0xFF1677AA),
        lightAccent = Color(0xFF155E75),
        tertiaryHueShift = 48f,
        surfaceTintSat = 0.15f,
        borderSat = 0.34f
    ),
    PaletteId.COBALT to PaletteTokens(
        darkAccent = Color(0xFF2F6BFF),
        lightAccent = Color(0xFF1D4ED8),
        tertiaryHueShift = 42f,
        surfaceTintSat = 0.16f,
        borderSat = 0.38f
    ),
    PaletteId.INDIGO to PaletteTokens(
        darkAccent = Color(0xFF6B4EFF),
        lightAccent = Color(0xFF4F35B8),
        tertiaryHueShift = 44f,
        surfaceTintSat = 0.16f,
        borderSat = 0.38f
    ),
    PaletteId.LAVENDER to PaletteTokens(
        darkAccent = Color(0xFFC4A7FF),
        lightAccent = Color(0xFF9575CD),
        tertiaryHueShift = 38f,
        surfaceTintSat = 0.14f,
        borderSat = 0.32f
    ),
    PaletteId.PLUM to PaletteTokens(
        darkAccent = Color(0xFFAE24A4),
        lightAccent = Color(0xFF9C1F8B),
        tertiaryHueShift = 34f,
        surfaceTintSat = 0.16f,
        borderSat = 0.38f
    ),
    PaletteId.SLATE to PaletteTokens(
        darkAccent = Color(0xFF6E8CA6),
        lightAccent = Color(0xFF4E6478),
        tertiaryHueShift = 36f,
        surfaceTintSat = 0.12f,
        borderSat = 0.24f
    ),
    PaletteId.MONOCHROME to PaletteTokens(
        darkAccent = Color(0xFFE4E7EB),
        lightAccent = Color(0xFF2D3136),
        isAchromatic = true
    )
)

/**
 * Picks high-contrast foreground ink (near-black or pure white) for any accent fill.
 */
fun contrastInkFor(background: Color): Color =
    if (background.luminance() > 0.24f) DarkInk else LightInk

/**
 * Single accent source shared by Settings palette swatches and applied Material 3 themes.
 */
fun paletteSwatchColor(palette: PaletteId, darkTheme: Boolean): Color {
    val tokens = PALETTE_TOKENS[palette] ?: return Color(palette.seedHex)
    return if (darkTheme) tokens.darkAccent else tokens.lightAccent
}

private fun rgbToHsl(color: Color): FloatArray {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    if (max == min) return floatArrayOf(0f, 0f, l)
    val d = max - min
    val s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    val h = when (max) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
        g -> ((b - r) / d + 2f) * 60f
        else -> ((r - g) / d + 4f) * 60f
    }
    return floatArrayOf(h, s, l)
}

private fun hslToColor(h: Float, s: Float, l: Float): Color {
    val hue = ((h % 360f) + 360f) % 360f
    val sat = s.coerceIn(0f, 1f)
    val light = l.coerceIn(0f, 1f)
    if (sat == 0f) return Color(light, light, light, 1f)
    val q = if (light < 0.5f) light * (1f + sat) else light + sat - light * sat
    val p = 2f * light - q
    fun hue2rgb(tRaw: Float): Float {
        var t = tRaw
        if (t < 0f) t += 1f
        if (t > 1f) t -= 1f
        return when {
            t < 1f / 6f -> p + (q - p) * 6f * t
            t < 1f / 2f -> q
            t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
            else -> p
        }
    }
    val hk = hue / 360f
    return Color(hue2rgb(hk + 1f / 3f), hue2rgb(hk), hue2rgb(hk - 1f / 3f), 1f)
}

private val MonochromeLight = lightColorScheme(
    primary = Color(0xFF2D3136),
    onPrimary = LightInk,
    primaryContainer = Color(0xFFE3E5E8),
    onPrimaryContainer = Color(0xFF141618),
    secondary = Color(0xFF52565B),
    onSecondary = LightInk,
    secondaryContainer = Color(0xFFE8EAED),
    onSecondaryContainer = Color(0xFF1A1C1E),
    tertiary = Color(0xFF474D54),
    onTertiary = LightInk,
    tertiaryContainer = Color(0xFFDFE3E8),
    onTertiaryContainer = Color(0xFF161A1E),
    background = Color(0xFFF7F8F9),
    onBackground = Color(0xFF16181A),
    surface = Color(0xFFF7F8F9),
    onSurface = Color(0xFF16181A),
    surfaceVariant = Color(0xFFE3E5E8),
    onSurfaceVariant = Color(0xFF45484D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F2F4),
    surfaceContainer = Color(0xFFECEEEF),
    surfaceContainerHigh = Color(0xFFE5E7EA),
    surfaceContainerHighest = Color(0xFFDFE1E5),
    outline = Color(0xFF72767B),
    outlineVariant = Color(0xFFC5C8CD)
)

private val MonochromeDark = darkColorScheme(
    primary = Color(0xFFE4E7EB),
    onPrimary = DarkInk,
    primaryContainer = Color(0xFF222529),
    onPrimaryContainer = Color(0xFFF4F6F8),
    secondary = Color(0xFFB5BAC0),
    onSecondary = DarkInk,
    secondaryContainer = Color(0xFF1E2024),
    onSecondaryContainer = Color(0xFFE4E7EB),
    tertiary = Color(0xFFCDD2D8),
    onTertiary = DarkInk,
    tertiaryContainer = Color(0xFF262A2F),
    onTertiaryContainer = Color(0xFFF0F2F5),
    background = Color(0xFF0A0B0C),
    onBackground = Color(0xFFECEEF1),
    surface = Color(0xFF0A0B0C),
    onSurface = Color(0xFFECEEF1),
    surfaceVariant = Color(0xFF202226),
    onSurfaceVariant = Color(0xFFA9AFB7),
    surfaceContainerLowest = Color(0xFF060708),
    surfaceContainerLow = Color(0xFF121315),
    surfaceContainer = Color(0xFF17191C),
    surfaceContainerHigh = Color(0xFF1E2024),
    surfaceContainerHighest = Color(0xFF272A2F),
    outline = Color(0xFF5A5F66),
    outlineVariant = Color(0xFF2E3137)
)

private fun buildDirectAccentDarkScheme(tokens: PaletteTokens): ColorScheme {
    val accent = tokens.darkAccent
    val hsl = rgbToHsl(accent)
    val h = hsl[0]
    val s = hsl[1]
    val surfSat = tokens.surfaceTintSat
    val borderSat = tokens.borderSat
    val tHue = (h + tokens.tertiaryHueShift) % 360f
    val tertiaryAccent = hslToColor(tHue, (s * 0.80f).coerceIn(0.45f, 0.85f), 0.62f)

    return darkColorScheme(
        primary = accent,
        onPrimary = contrastInkFor(accent),
        primaryContainer = hslToColor(h, (s * 0.55f).coerceIn(0.24f, 0.56f), 0.145f),
        onPrimaryContainer = Color(0xFFF3F5F8),
        secondary = hslToColor(h, (s * 0.65f).coerceIn(0.26f, 0.68f), 0.68f),
        onSecondary = DarkInk,
        secondaryContainer = hslToColor(h, (s * 0.42f).coerceIn(0.18f, 0.44f), 0.155f),
        onSecondaryContainer = hslToColor(h, (s * 0.35f).coerceIn(0.15f, 0.40f), 0.90f),
        tertiary = tertiaryAccent,
        onTertiary = contrastInkFor(tertiaryAccent),
        tertiaryContainer = hslToColor(tHue, (s * 0.45f).coerceIn(0.20f, 0.46f), 0.17f),
        onTertiaryContainer = hslToColor(tHue, (s * 0.35f).coerceIn(0.16f, 0.42f), 0.90f),
        background = hslToColor(h, surfSat, 0.042f),
        onBackground = Color(0xFFEDEFF2),
        surface = hslToColor(h, surfSat, 0.042f),
        onSurface = Color(0xFFEDEFF2),
        surfaceVariant = hslToColor(h, surfSat * 1.1f, 0.13f),
        onSurfaceVariant = hslToColor(h, (surfSat * 0.6f).coerceAtMost(0.10f), 0.68f),
        surfaceContainerLowest = hslToColor(h, surfSat, 0.028f),
        surfaceContainerLow = hslToColor(h, surfSat * 1.05f, 0.075f),
        surfaceContainer = hslToColor(h, surfSat * 1.1f, 0.095f),
        surfaceContainerHigh = hslToColor(h, surfSat * 1.15f, 0.125f),
        surfaceContainerHighest = hslToColor(h, surfSat * 1.15f, 0.16f),
        outline = hslToColor(h, borderSat, 0.40f),
        outlineVariant = hslToColor(h, borderSat, 0.24f),
        error = StatusOverdueDark,
        onError = DarkInk,
        errorContainer = Color(0xFF3D1316),
        onErrorContainer = Color(0xFFFFDAD6)
    )
}

private fun buildDirectAccentLightScheme(tokens: PaletteTokens): ColorScheme {
    val accent = tokens.lightAccent
    val hsl = rgbToHsl(accent)
    val h = hsl[0]
    val pSat = hsl[1].coerceIn(0.32f, 0.88f)
    val secSat = (pSat * 0.32f).coerceIn(0.12f, 0.28f)
    val tHue = (h + tokens.tertiaryHueShift) % 360f
    val tSat = (pSat * 0.52f).coerceIn(0.24f, 0.48f)

    return lightColorScheme(
        primary = accent,
        onPrimary = contrastInkFor(accent),
        primaryContainer = hslToColor(h, (pSat * 0.78f).coerceAtMost(0.76f), 0.90f),
        onPrimaryContainer = hslToColor(h, pSat, 0.14f),
        secondary = hslToColor(h, secSat, 0.38f),
        onSecondary = LightInk,
        secondaryContainer = hslToColor(h, (secSat * 1.15f).coerceAtMost(0.34f), 0.90f),
        onSecondaryContainer = hslToColor(h, secSat, 0.14f),
        tertiary = hslToColor(tHue, tSat, 0.38f),
        onTertiary = LightInk,
        tertiaryContainer = hslToColor(tHue, (tSat * 1.1f).coerceAtMost(0.54f), 0.90f),
        onTertiaryContainer = hslToColor(tHue, tSat, 0.14f),
        background = hslToColor(h, 0.14f, 0.975f),
        onBackground = hslToColor(h, 0.10f, 0.11f),
        surface = hslToColor(h, 0.14f, 0.975f),
        onSurface = hslToColor(h, 0.10f, 0.11f),
        surfaceVariant = hslToColor(h, 0.14f, 0.895f),
        onSurfaceVariant = hslToColor(h, 0.10f, 0.28f),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = hslToColor(h, 0.13f, 0.95f),
        surfaceContainer = hslToColor(h, 0.12f, 0.93f),
        surfaceContainerHigh = hslToColor(h, 0.11f, 0.91f),
        surfaceContainerHighest = hslToColor(h, 0.10f, 0.885f),
        outline = hslToColor(h, 0.10f, 0.46f),
        outlineVariant = hslToColor(h, 0.14f, 0.78f)
    )
}

fun colorSchemeForPalette(palette: PaletteId, darkTheme: Boolean): ColorScheme {
    val tokens = PALETTE_TOKENS[palette] ?: PALETTE_TOKENS.getValue(PaletteId.SAGE)
    if (tokens.isAchromatic) {
        return if (darkTheme) MonochromeDark else MonochromeLight
    }
    return if (darkTheme) {
        buildDirectAccentDarkScheme(tokens)
    } else {
        buildDirectAccentLightScheme(tokens)
    }
}
