package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.settings.AppScientificPalette
import com.example.data.settings.TextureType
import com.example.data.settings.ThemeMode
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// ============================================================================
// 1. CLASSIC_LABCALC (Default - Royal Lab Purple & Clean Neutral Slate)
// ============================================================================
private val ClassicLabCalcLightScheme = lightColorScheme(
    primary = Color(0xFF5E35B1),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE7F6),
    onPrimaryContainer = Color(0xFF311B92),
    secondary = Color(0xFF7E57C2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    tertiary = Pink40,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF1E293B),
    surface = Color.White,
    onSurface = Color(0xFF1E293B),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFE2E8F0)
)

private val ClassicLabCalcDarkScheme = darkColorScheme(
    primary = Color(0xFFB39DDB),
    onPrimary = Color(0xFF1F103B),
    primaryContainer = Color(0xFF3E276B),
    onPrimaryContainer = Color(0xFFEDE7F6),
    secondary = Color(0xFF9575CD),
    onSecondary = Color(0xFF1F103B),
    secondaryContainer = Color(0xFF4527A0),
    onSecondaryContainer = Color(0xFFD1C4E9),
    tertiary = Pink80,
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF1E293B),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF475569)
)

// ============================================================================
// 2. BIOTECHNOLOGY (Bio-Cyan & Deep Teal)
// ============================================================================
private val BiotechnologyLightScheme = lightColorScheme(
    primary = Color(0xFF00796B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2F1),
    onPrimaryContainer = Color(0xFF004D40),
    secondary = Color(0xFF0288D1),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1F5FE),
    onSecondaryContainer = Color(0xFF01579B),
    tertiary = Color(0xFF00ACC1),
    background = Color(0xFFF2F9F9),
    onBackground = Color(0xFF0F292E),
    surface = Color.White,
    onSurface = Color(0xFF0F292E),
    surfaceVariant = Color(0xFFE6F4F4),
    onSurfaceVariant = Color(0xFF375A5F),
    outline = Color(0xFFCCE5E5)
)

private val BiotechnologyDarkScheme = darkColorScheme(
    primary = Color(0xFF00ACC1),
    onPrimary = Color(0xFF00363D),
    primaryContainer = Color(0xFF004D40),
    onPrimaryContainer = Color(0xFFB2DFDB),
    secondary = Color(0xFF0288D1),
    onSecondary = Color(0xFF00344D),
    secondaryContainer = Color(0xFF01579B),
    onSecondaryContainer = Color(0xFFB3E5FC),
    tertiary = Color(0xFF4DD0E1),
    background = Color(0xFF07171A),
    onBackground = Color(0xFFE6F7F8),
    surface = Color(0xFF0F252A),
    onSurface = Color(0xFFE6F7F8),
    surfaceVariant = Color(0xFF19383F),
    onSurfaceVariant = Color(0xFFB2D8DC),
    outline = Color(0xFF2B545C)
)

// ============================================================================
// 3. GREEN_CHEMISTRY (Emerald & Sustainable Sage)
// ============================================================================
private val GreenChemistryLightScheme = lightColorScheme(
    primary = Color(0xFF2E7D32),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8F5E9),
    onPrimaryContainer = Color(0xFF1B5E20),
    secondary = Color(0xFF558B2F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F8E9),
    onSecondaryContainer = Color(0xFF33691E),
    tertiary = Color(0xFF43A047),
    background = Color(0xFFF6FAF6),
    onBackground = Color(0xFF162919),
    surface = Color.White,
    onSurface = Color(0xFF162919),
    surfaceVariant = Color(0xFFEBF3EB),
    onSurfaceVariant = Color(0xFF3F5943),
    outline = Color(0xFFD2E3D3)
)

private val GreenChemistryDarkScheme = darkColorScheme(
    primary = Color(0xFF43A047),
    onPrimary = Color(0xFF062E0B),
    primaryContainer = Color(0xFF1B5E20),
    onPrimaryContainer = Color(0xFFC8E6C9),
    secondary = Color(0xFF558B2F),
    onSecondary = Color(0xFF1A3300),
    secondaryContainer = Color(0xFF33691E),
    onSecondaryContainer = Color(0xFFDCEDC8),
    tertiary = Color(0xFF66BB6A),
    background = Color(0xFF0A160E),
    onBackground = Color(0xFFE9F5EB),
    surface = Color(0xFF122417),
    onSurface = Color(0xFFE9F5EB),
    surfaceVariant = Color(0xFF1D3624),
    onSurfaceVariant = Color(0xFFBDD4C1),
    outline = Color(0xFF32543B)
)

// ============================================================================
// 4. ANALYTICAL_SPECTROSCOPY (Cobalt Blue & Laser Indigo)
// ============================================================================
private val AnalyticalSpectroscopyLightScheme = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3F2FD),
    onPrimaryContainer = Color(0xFF0D47A1),
    secondary = Color(0xFF5C6BC0),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8EAF6),
    onSecondaryContainer = Color(0xFF283593),
    tertiary = Color(0xFF3949AB),
    background = Color(0xFFF4F7FC),
    onBackground = Color(0xFF111C2D),
    surface = Color.White,
    onSurface = Color(0xFF111C2D),
    surfaceVariant = Color(0xFFE8EFF9),
    onSurfaceVariant = Color(0xFF3B4D6B),
    outline = Color(0xFFD0DDF0)
)

private val AnalyticalSpectroscopyDarkScheme = darkColorScheme(
    primary = Color(0xFF5C6BC0),
    onPrimary = Color(0xFF0A1433),
    primaryContainer = Color(0xFF3949AB),
    onPrimaryContainer = Color(0xFFE8EAF6),
    secondary = Color(0xFF42A5F5),
    onSecondary = Color(0xFF002B4D),
    secondaryContainer = Color(0xFF1565C0),
    onSecondaryContainer = Color(0xFFE3F2FD),
    tertiary = Color(0xFF7986CB),
    background = Color(0xFF09101D),
    onBackground = Color(0xFFEBF1FA),
    surface = Color(0xFF121E33),
    onSurface = Color(0xFFEBF1FA),
    surfaceVariant = Color(0xFF1C2E4A),
    onSurfaceVariant = Color(0xFFBCCCE3),
    outline = Color(0xFF31496E)
)

// ============================================================================
// 5. POLYMER_MATERIALS (Amber Gold & Titanium Slate)
// ============================================================================
private val PolymerMaterialsLightScheme = lightColorScheme(
    primary = Color(0xFFD97706),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF92400E),
    secondary = Color(0xFF475569),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Color(0xFF1E293B),
    tertiary = Color(0xFFB45309),
    background = Color(0xFFFAF8F5),
    onBackground = Color(0xFF231F1C),
    surface = Color.White,
    onSurface = Color(0xFF231F1C),
    surfaceVariant = Color(0xFFF3EFEA),
    onSurfaceVariant = Color(0xFF575049),
    outline = Color(0xFFE5DEC9)
)

private val PolymerMaterialsDarkScheme = darkColorScheme(
    primary = Color(0xFFF59E0B),
    onPrimary = Color(0xFF2D1600),
    primaryContainer = Color(0xFFB45309),
    onPrimaryContainer = Color(0xFFFEF3C7),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF475569),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFFD97706),
    background = Color(0xFF141210),
    onBackground = Color(0xFFF5F2EB),
    surface = Color(0xFF211E1A),
    onSurface = Color(0xFFF5F2EB),
    surfaceVariant = Color(0xFF302B26),
    onSurfaceVariant = Color(0xFFD6CFC7),
    outline = Color(0xFF4A433B)
)

/**
 * Extra theme tokens for the active [AppScientificPalette], exposed via [LocalLabThemeExtras]:
 * - [heroGradient]: Linear gradient brush for the "AI Assistant" hero card, top `[C]` logo badge,
 *   and primary action accents.
 * - [cardTintBlend]: Subtle tint blended at 8-12% with the 8 pastel category card colors on the
 *   main dashboard so category cards gently harmonize with the active scientific theme while
 *   keeping their distinct semantic identities.
 * - [surfaceTexture]: Active background micro-texture (`NONE` when disabled by toggle).
 */
@Immutable
data class LabThemeExtras(
    val palette: AppScientificPalette = AppScientificPalette.CLASSIC_LABCALC,
    val heroGradient: Brush = Brush.linearGradient(listOf(Color(0xFF5E35B1), Color(0xFF7E57C2))),
    val heroGradientColors: List<Color> = listOf(Color(0xFF5E35B1), Color(0xFF7E57C2)),
    val badgeGradientColors: List<Color> = listOf(Color(0xFF5E35B1), Color(0xFF7E57C2)),
    val cardTintBlend: Color = Color(0xFFEDE7F6),
    val swatchPastelAccent: Color = Color(0xFFEDE7F6),
    val surfaceTexture: TextureType = TextureType.NONE
)

fun resolveColorSchemeForPalette(palette: AppScientificPalette, isDark: Boolean): ColorScheme {
    return when (palette) {
        AppScientificPalette.CLASSIC_LABCALC ->
            if (isDark) ClassicLabCalcDarkScheme else ClassicLabCalcLightScheme
        AppScientificPalette.BIOTECHNOLOGY ->
            if (isDark) BiotechnologyDarkScheme else BiotechnologyLightScheme
        AppScientificPalette.GREEN_CHEMISTRY ->
            if (isDark) GreenChemistryDarkScheme else GreenChemistryLightScheme
        AppScientificPalette.ANALYTICAL_SPECTROSCOPY ->
            if (isDark) AnalyticalSpectroscopyDarkScheme else AnalyticalSpectroscopyLightScheme
        AppScientificPalette.POLYMER_MATERIALS ->
            if (isDark) PolymerMaterialsDarkScheme else PolymerMaterialsLightScheme
    }
}

fun resolveLabThemeExtras(
    palette: AppScientificPalette,
    isDark: Boolean,
    enableSurfaceTexture: Boolean
): LabThemeExtras {
    val activeTexture = if (enableSurfaceTexture) palette.defaultTexture else TextureType.NONE
    return when (palette) {
        AppScientificPalette.CLASSIC_LABCALC -> {
            val heroColors = listOf(Color(0xFF6366F1), Color(0xFF9333EA))
            val badgeColors = listOf(Color(0xFF5E35B1), Color(0xFF7E57C2))
            LabThemeExtras(
                palette = palette,
                heroGradient = Brush.linearGradient(heroColors),
                heroGradientColors = heroColors,
                badgeGradientColors = badgeColors,
                cardTintBlend = if (isDark) Color(0xFF5E35B1) else Color(0xFFEDE7F6),
                swatchPastelAccent = Color(0xFFEDE7F6),
                surfaceTexture = activeTexture
            )
        }
        AppScientificPalette.BIOTECHNOLOGY -> {
            val heroColors = listOf(Color(0xFF00695C), Color(0xFF00ACC1))
            LabThemeExtras(
                palette = palette,
                heroGradient = Brush.linearGradient(heroColors),
                heroGradientColors = heroColors,
                badgeGradientColors = heroColors,
                cardTintBlend = if (isDark) Color(0xFF00ACC1) else Color(0xFF80DEEA),
                swatchPastelAccent = Color(0xFFE0F7FA),
                surfaceTexture = activeTexture
            )
        }
        AppScientificPalette.GREEN_CHEMISTRY -> {
            val heroColors = listOf(Color(0xFF1B5E20), Color(0xFF43A047))
            LabThemeExtras(
                palette = palette,
                heroGradient = Brush.linearGradient(heroColors),
                heroGradientColors = heroColors,
                badgeGradientColors = heroColors,
                cardTintBlend = if (isDark) Color(0xFF43A047) else Color(0xFFA5D6A7),
                swatchPastelAccent = Color(0xFFE8F5E9),
                surfaceTexture = activeTexture
            )
        }
        AppScientificPalette.ANALYTICAL_SPECTROSCOPY -> {
            val heroColors = listOf(Color(0xFF0D47A1), Color(0xFF1E88E5))
            LabThemeExtras(
                palette = palette,
                heroGradient = Brush.linearGradient(heroColors),
                heroGradientColors = heroColors,
                badgeGradientColors = heroColors,
                cardTintBlend = if (isDark) Color(0xFF1E88E5) else Color(0xFF90CAF9),
                swatchPastelAccent = Color(0xFFE3F2FD),
                surfaceTexture = activeTexture
            )
        }
        AppScientificPalette.POLYMER_MATERIALS -> {
            val heroColors = listOf(Color(0xFFB45309), Color(0xFFF59E0B))
            LabThemeExtras(
                palette = palette,
                heroGradient = Brush.linearGradient(heroColors),
                heroGradientColors = heroColors,
                badgeGradientColors = heroColors,
                cardTintBlend = if (isDark) Color(0xFFD97706) else Color(0xFFFCD34D),
                swatchPastelAccent = Color(0xFFFEF3C7),
                surfaceTexture = activeTexture
            )
        }
    }
}

val LocalThemeMode = compositionLocalOf { ThemeMode.SYSTEM }
val LocalIsDarkTheme = compositionLocalOf { false }
val LocalLabThemeExtras = compositionLocalOf { LabThemeExtras() }

/**
 * Lightweight, non-interactive `Modifier.drawBehind` that renders a subtle scientific
 * surface texture (2-4% opacity) on the background canvas without blocking touches
 * or affecting 60fps scrolling performance.
 */
fun Modifier.labSurfaceTexture(
    textureType: TextureType,
    isDark: Boolean = false,
    tintColor: Color = Color.Unspecified
): Modifier {
    if (textureType == TextureType.NONE) return this

    return this.drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind

        val baseColor = if (tintColor != Color.Unspecified) {
            tintColor
        } else if (isDark) {
            Color.White
        } else {
            Color(0xFF0F172A)
        }

        when (textureType) {
            TextureType.NONE -> Unit

            TextureType.HEXAGONAL_MESH -> {
                // Subtle hexagonal molecular mesh pattern at 3% alpha
                val meshColor = baseColor.copy(alpha = 0.03f)
                val radius = 18.dp.toPx().coerceAtLeast(12f)
                val hexHeight = sqrt(3f) * radius
                val horizStep = 1.5f * radius
                val strokeWidth = 1.dp.toPx()

                val cols = (size.width / horizStep).toInt() + 2
                val rows = (size.height / hexHeight).toInt() + 2
                val path = Path()

                for (col in 0..cols) {
                    val cx = col * horizStep
                    val yOffset = if (col % 2 == 1) hexHeight / 2f else 0f
                    for (row in 0..rows) {
                        val cy = row * hexHeight + yOffset
                        for (i in 0 until 6) {
                            val angleRad = Math.toRadians((60 * i).toDouble())
                            val vx = cx + (radius * cos(angleRad)).toFloat()
                            val vy = cy + (radius * sin(angleRad)).toFloat()
                            if (i == 0) {
                                path.moveTo(vx, vy)
                            } else {
                                path.lineTo(vx, vy)
                            }
                        }
                        path.close()
                    }
                }
                drawPath(
                    path = path,
                    color = meshColor,
                    style = Stroke(width = strokeWidth)
                )
            }

            TextureType.ORGANIC_GRAIN -> {
                // Subtle organic fine grain / lab filter-paper lines at 3% alpha
                val grainColor = baseColor.copy(alpha = 0.03f)
                val lineSpacing = 6.dp.toPx().coerceAtLeast(4f)
                val segmentWidth = 24.dp.toPx().coerceAtLeast(16f)
                val strokeWidth = 0.9.dp.toPx()

                val rows = (size.height / lineSpacing).toInt() + 1
                val cols = (size.width / segmentWidth).toInt() + 1

                for (row in 0..rows) {
                    val y = row * lineSpacing
                    for (col in 0..cols) {
                        val xStart = col * segmentWidth + ((row % 3) * 3.dp.toPx())
                        val xEnd = (xStart + segmentWidth * 0.72f).coerceAtMost(size.width)
                        if (xStart < size.width) {
                            val yJitter = if ((row + col) % 2 == 0) 0.6.dp.toPx() else -0.6.dp.toPx()
                            drawLine(
                                color = grainColor,
                                start = Offset(xStart, y),
                                end = Offset(xEnd, y + yJitter),
                                strokeWidth = strokeWidth
                            )
                        }
                    }
                }
            }

            TextureType.ENGINEERING_DOT_GRID -> {
                // Subtle engineering dot-grid (16.dp spacing, 1.dp dots at 4% alpha)
                val dotColor = baseColor.copy(alpha = 0.04f)
                val spacing = 16.dp.toPx().coerceAtLeast(10f)
                val dotRadius = 1.dp.toPx()

                val cols = (size.width / spacing).toInt() + 1
                val rows = (size.height / spacing).toInt() + 1

                for (row in 0..rows) {
                    val y = row * spacing
                    for (col in 0..cols) {
                        val x = col * spacing
                        drawCircle(
                            color = dotColor,
                            radius = dotRadius,
                            center = Offset(x, y)
                        )
                    }
                }
            }

            TextureType.CROSS_LINKED_MICRO_GRID -> {
                // Subtle cross-linked diagonal micro-grid at 3% alpha
                val gridColor = baseColor.copy(alpha = 0.03f)
                val step = 20.dp.toPx().coerceAtLeast(14f)
                val strokeWidth = 0.9.dp.toPx()
                val maxDim = size.width + size.height

                var offset = -size.height
                while (offset <= maxDim) {
                    // +45 degree diagonal
                    drawLine(
                        color = gridColor,
                        start = Offset(offset, 0f),
                        end = Offset(offset + size.height, size.height),
                        strokeWidth = strokeWidth
                    )
                    // -45 degree cross-link diagonal
                    drawLine(
                        color = gridColor,
                        start = Offset(offset, size.height),
                        end = Offset(offset + size.height, 0f),
                        strokeWidth = strokeWidth
                    )
                    offset += step
                }
            }
        }
    }
}

@Composable
fun MyApplicationTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    scientificPalette: AppScientificPalette = AppScientificPalette.CLASSIC_LABCALC,
    enableSurfaceTexture: Boolean = true,
    darkTheme: Boolean = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    },
    content: @Composable () -> Unit
) {
    val colorScheme = resolveColorSchemeForPalette(scientificPalette, darkTheme)
    val themeExtras = resolveLabThemeExtras(
        palette = scientificPalette,
        isDark = darkTheme,
        enableSurfaceTexture = enableSurfaceTexture
    )

    CompositionLocalProvider(
        LocalThemeMode provides themeMode,
        LocalIsDarkTheme provides darkTheme,
        LocalLabThemeExtras provides themeExtras
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
