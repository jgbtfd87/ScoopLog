package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.example.data.model.PaletteId

// Semantic status accents tuned for clean legibility on light & dark surfaces
val StatusFreshLight = Color(0xFF2E6F4E)
val StatusFreshDark = Color(0xFF8CD6AA)
val StatusWarningLight = Color(0xFFA05B00)
val StatusWarningDark = Color(0xFFFFC170)
val StatusOverdueLight = Color(0xFFB3261E)
val StatusOverdueDark = Color(0xFFF2B8B5)

private val SageLight = lightColorScheme(
    primary = Color(0xFF3F6A52),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC1EED1),
    onPrimaryContainer = Color(0xFF002112),
    secondary = Color(0xFF506356),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E8D8),
    onSecondaryContainer = Color(0xFF0D1F15),
    tertiary = Color(0xFF8C5A3C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCC7),
    onTertiaryContainer = Color(0xFF341604),
    background = Color(0xFFF4F7F3),
    onBackground = Color(0xFF181D1A),
    surface = Color(0xFFF4F7F3),
    onSurface = Color(0xFF181D1A),
    surfaceVariant = Color(0xFFDCE5DD),
    onSurfaceVariant = Color(0xFF404943),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF3EE),
    surfaceContainer = Color(0xFFE7EDE8),
    surfaceContainerHigh = Color(0xFFE1E8E2),
    surfaceContainerHighest = Color(0xFFDBE2DC),
    outline = Color(0xFF707972),
    outlineVariant = Color(0xFFC0C9C1)
)

private val SageDark = darkColorScheme(
    primary = Color(0xFFA5D2B5),
    onPrimary = Color(0xFF0F3825),
    primaryContainer = Color(0xFF27503B),
    onPrimaryContainer = Color(0xFFC1EED1),
    secondary = Color(0xFFB6CCBC),
    onSecondary = Color(0xFF223529),
    secondaryContainer = Color(0xFF384B3F),
    onSecondaryContainer = Color(0xFFD2E8D8),
    tertiary = Color(0xFFF2BC9B),
    onTertiary = Color(0xFF4B2811),
    tertiaryContainer = Color(0xFF6B3F24),
    onTertiaryContainer = Color(0xFFFFDCC7),
    background = Color(0xFF111512),
    onBackground = Color(0xFFE0E6E1),
    surface = Color(0xFF111512),
    onSurface = Color(0xFFE0E6E1),
    surfaceVariant = Color(0xFF404943),
    onSurfaceVariant = Color(0xFFC0C9C1),
    surfaceContainerLowest = Color(0xFF0C100D),
    surfaceContainerLow = Color(0xFF171D19),
    surfaceContainer = Color(0xFF1B211D),
    surfaceContainerHigh = Color(0xFF252C27),
    surfaceContainerHighest = Color(0xFF303732),
    outline = Color(0xFF8A938C),
    outlineVariant = Color(0xFF404943)
)

private val TerracottaLight = lightColorScheme(
    primary = Color(0xFF9C4D34),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBCF),
    onPrimaryContainer = Color(0xFF3A0D01),
    secondary = Color(0xFF77574D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDBCF),
    onSecondaryContainer = Color(0xFF2C160F),
    tertiary = Color(0xFF536345),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD6E9C3),
    onTertiaryContainer = Color(0xFF121F08),
    background = Color(0xFFFFF8F5),
    onBackground = Color(0xFF231A17),
    surface = Color(0xFFFFF8F5),
    onSurface = Color(0xFF231A17),
    surfaceVariant = Color(0xFFF3DDD6),
    onSurfaceVariant = Color(0xFF53433E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCF1EC),
    surfaceContainer = Color(0xFFF6EAE5),
    surfaceContainerHigh = Color(0xFFF0E4DF),
    surfaceContainerHighest = Color(0xFFEADED9),
    outline = Color(0xFF85736D),
    outlineVariant = Color(0xFFD8C2BA)
)

private val TerracottaDark = darkColorScheme(
    primary = Color(0xFFFFB59D),
    onPrimary = Color(0xFF5B200E),
    primaryContainer = Color(0xFF7D3620),
    onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFFE7BEB1),
    onSecondary = Color(0xFF442A22),
    secondaryContainer = Color(0xFF5D4037),
    onSecondaryContainer = Color(0xFFFFDBCF),
    tertiary = Color(0xFFBACDA7),
    onTertiary = Color(0xFF26351A),
    tertiaryContainer = Color(0xFF3C4C2F),
    onTertiaryContainer = Color(0xFFD6E9C3),
    background = Color(0xFF191210),
    onBackground = Color(0xFFF0DFDA),
    surface = Color(0xFF191210),
    onSurface = Color(0xFFF0DFDA),
    surfaceVariant = Color(0xFF53433E),
    onSurfaceVariant = Color(0xFFD8C2BA),
    surfaceContainerLowest = Color(0xFF130D0B),
    surfaceContainerLow = Color(0xFF221A17),
    surfaceContainer = Color(0xFF261E1B),
    surfaceContainerHigh = Color(0xFF312825),
    surfaceContainerHighest = Color(0xFF3D322F),
    outline = Color(0xFFA08D86),
    outlineVariant = Color(0xFF53433E)
)

private val OceanLight = lightColorScheme(
    primary = Color(0xFF216477),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBEEAF8),
    onPrimaryContainer = Color(0xFF001F28),
    secondary = Color(0xFF4C626B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFE6F1),
    onSecondaryContainer = Color(0xFF071E26),
    tertiary = Color(0xFF6B577B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF0DBFF),
    onTertiaryContainer = Color(0xFF251434),
    background = Color(0xFFF3F9FB),
    onBackground = Color(0xFF171D1F),
    surface = Color(0xFFF3F9FB),
    onSurface = Color(0xFF171D1F),
    surfaceVariant = Color(0xFFDCE4E8),
    onSurfaceVariant = Color(0xFF40484C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFECF3F6),
    surfaceContainer = Color(0xFFE6EEF1),
    surfaceContainerHigh = Color(0xFFE0E8EB),
    surfaceContainerHighest = Color(0xFFDAE2E6),
    outline = Color(0xFF70787D),
    outlineVariant = Color(0xFFC0C8CD)
)

private val OceanDark = darkColorScheme(
    primary = Color(0xFF91D0E4),
    onPrimary = Color(0xFF003543),
    primaryContainer = Color(0xFF004D60),
    onPrimaryContainer = Color(0xFFBEEAF8),
    secondary = Color(0xFFB3CAD4),
    onSecondary = Color(0xFF1E333B),
    secondaryContainer = Color(0xFF354A53),
    onSecondaryContainer = Color(0xFFCFE6F1),
    tertiary = Color(0xFFD5BEE8),
    onTertiary = Color(0xFF3B294A),
    tertiaryContainer = Color(0xFF534062),
    onTertiaryContainer = Color(0xFFF0DBFF),
    background = Color(0xFF0F1417),
    onBackground = Color(0xFFDEE3E6),
    surface = Color(0xFF0F1417),
    onSurface = Color(0xFFDEE3E6),
    surfaceVariant = Color(0xFF40484C),
    onSurfaceVariant = Color(0xFFC0C8CD),
    surfaceContainerLowest = Color(0xFF0A0F11),
    surfaceContainerLow = Color(0xFF161D20),
    surfaceContainer = Color(0xFF1B2225),
    surfaceContainerHigh = Color(0xFF252C2F),
    surfaceContainerHighest = Color(0xFF30373A),
    outline = Color(0xFF8A9297),
    outlineVariant = Color(0xFF40484C)
)

private val LavenderLight = lightColorScheme(
    primary = Color(0xFF5E508A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5DEFF),
    onPrimaryContainer = Color(0xFF1B0943),
    secondary = Color(0xFF605B71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6DFF9),
    onSecondaryContainer = Color(0xFF1C192B),
    tertiary = Color(0xFF7D5260),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD9E3),
    onTertiaryContainer = Color(0xFF31101D),
    background = Color(0xFFF9F6FD),
    onBackground = Color(0xFF1C1B20),
    surface = Color(0xFFF9F6FD),
    onSurface = Color(0xFF1C1B20),
    surfaceVariant = Color(0xFFE5E0ED),
    onSurfaceVariant = Color(0xFF48454F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3EFF8),
    surfaceContainer = Color(0xFFEDE9F2),
    surfaceContainerHigh = Color(0xFFE7E3EC),
    surfaceContainerHighest = Color(0xFFE1DDE6),
    outline = Color(0xFF797580),
    outlineVariant = Color(0xFFC9C4D1)
)

private val LavenderDark = darkColorScheme(
    primary = Color(0xFFC9B8FA),
    onPrimary = Color(0xFF302059),
    primaryContainer = Color(0xFF463871),
    onPrimaryContainer = Color(0xFFE5DEFF),
    secondary = Color(0xFFCAC3DC),
    onSecondary = Color(0xFF322E41),
    secondaryContainer = Color(0xFF484458),
    onSecondaryContainer = Color(0xFFE6DFF9),
    tertiary = Color(0xFFEEB8C8),
    onTertiary = Color(0xFF492532),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD9E3),
    background = Color(0xFF141218),
    onBackground = Color(0xFFE6E1EA),
    surface = Color(0xFF141218),
    onSurface = Color(0xFFE6E1EA),
    surfaceVariant = Color(0xFF48454F),
    onSurfaceVariant = Color(0xFFC9C4D1),
    surfaceContainerLowest = Color(0xFF0E0D12),
    surfaceContainerLow = Color(0xFF1C1A20),
    surfaceContainer = Color(0xFF201E25),
    surfaceContainerHigh = Color(0xFF2B2830),
    surfaceContainerHighest = Color(0xFF36333B),
    outline = Color(0xFF938F9A),
    outlineVariant = Color(0xFF48454F)
)

private val HoneyLight = lightColorScheme(
    primary = Color(0xFF8A6212),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDF9B),
    onPrimaryContainer = Color(0xFF2A1C00),
    secondary = Color(0xFF6E5D3F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF8E0BB),
    onSecondaryContainer = Color(0xFF261A04),
    tertiary = Color(0xFF4D6648),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCFEBC6),
    onTertiaryContainer = Color(0xFF0B210A),
    background = Color(0xFFFFF9F0),
    onBackground = Color(0xFF201B13),
    surface = Color(0xFFFFF9F0),
    onSurface = Color(0xFF201B13),
    surfaceVariant = Color(0xFFEEE2CC),
    onSurfaceVariant = Color(0xFF4E4637),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF2E6),
    surfaceContainer = Color(0xFFF4ECDF),
    surfaceContainerHigh = Color(0xFFEEE6D9),
    surfaceContainerHighest = Color(0xFFE8E0D3),
    outline = Color(0xFF807665),
    outlineVariant = Color(0xFFD1C5B1)
)

private val HoneyDark = darkColorScheme(
    primary = Color(0xFFF4C86A),
    onPrimary = Color(0xFF452E00),
    primaryContainer = Color(0xFF664600),
    onPrimaryContainer = Color(0xFFFFDF9B),
    secondary = Color(0xFFDBC4A0),
    onSecondary = Color(0xFF3C2F15),
    secondaryContainer = Color(0xFF554529),
    onSecondaryContainer = Color(0xFFF8E0BB),
    tertiary = Color(0xFFB3CFAA),
    onTertiary = Color(0xFF20371D),
    tertiaryContainer = Color(0xFF364E32),
    onTertiaryContainer = Color(0xFFCFEBC6),
    background = Color(0xFF17130C),
    onBackground = Color(0xFFECE1D2),
    surface = Color(0xFF17130C),
    onSurface = Color(0xFFECE1D2),
    surfaceVariant = Color(0xFF4E4637),
    onSurfaceVariant = Color(0xFFD1C5B1),
    surfaceContainerLowest = Color(0xFF110E08),
    surfaceContainerLow = Color(0xFF201B14),
    surfaceContainer = Color(0xFF241F18),
    surfaceContainerHigh = Color(0xFF2F2A21),
    surfaceContainerHighest = Color(0xFF3A342B),
    outline = Color(0xFF9A907D),
    outlineVariant = Color(0xFF4E4637)
)

private val SlateLight = lightColorScheme(
    primary = Color(0xFF445B6E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCFE5F7),
    onPrimaryContainer = Color(0xFF061E2F),
    secondary = Color(0xFF52606C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5E4F3),
    onSecondaryContainer = Color(0xFF0E1D27),
    tertiary = Color(0xFF675878),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEDDCFF),
    onTertiaryContainer = Color(0xFF221631),
    background = Color(0xFFF6F8FA),
    onBackground = Color(0xFF191C1F),
    surface = Color(0xFFF6F8FA),
    onSurface = Color(0xFF191C1F),
    surfaceVariant = Color(0xFFDEE3E8),
    onSurfaceVariant = Color(0xFF42474C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F3F6),
    surfaceContainer = Color(0xFFEAEDF0),
    surfaceContainerHigh = Color(0xFFE4E7EA),
    surfaceContainerHighest = Color(0xFFDDE1E4),
    outline = Color(0xFF72787D),
    outlineVariant = Color(0xFFC2C7CC)
)

private val SlateDark = darkColorScheme(
    primary = Color(0xFFB3C9DB),
    onPrimary = Color(0xFF193041),
    primaryContainer = Color(0xFF2F4557),
    onPrimaryContainer = Color(0xFFCFE5F7),
    secondary = Color(0xFFB9C8D6),
    onSecondary = Color(0xFF24323D),
    secondaryContainer = Color(0xFF3B4954),
    onSecondaryContainer = Color(0xFFD5E4F3),
    tertiary = Color(0xFFD1BFE3),
    onTertiary = Color(0xFF382A48),
    tertiaryContainer = Color(0xFF4F415F),
    onTertiaryContainer = Color(0xFFEDDCFF),
    background = Color(0xFF111417),
    onBackground = Color(0xFFE0E3E6),
    surface = Color(0xFF111417),
    onSurface = Color(0xFFE0E3E6),
    surfaceVariant = Color(0xFF42474C),
    onSurfaceVariant = Color(0xFFC2C7CC),
    surfaceContainerLowest = Color(0xFF0C0F11),
    surfaceContainerLow = Color(0xFF191C1F),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF282B2E),
    surfaceContainerHighest = Color(0xFF32363A),
    outline = Color(0xFF8C9297),
    outlineVariant = Color(0xFF42474C)
)

fun colorSchemeForPalette(palette: PaletteId, darkTheme: Boolean): ColorScheme =
    when (palette) {
        PaletteId.SAGE -> if (darkTheme) SageDark else SageLight
        PaletteId.TERRACOTTA -> if (darkTheme) TerracottaDark else TerracottaLight
        PaletteId.OCEAN -> if (darkTheme) OceanDark else OceanLight
        PaletteId.LAVENDER -> if (darkTheme) LavenderDark else LavenderLight
        PaletteId.HONEY -> if (darkTheme) HoneyDark else HoneyLight
        PaletteId.SLATE -> if (darkTheme) SlateDark else SlateLight
    }
