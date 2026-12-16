package com.example.ui.dashboard

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom 24dp Compose ImageVector icons for the "Spectroscopy & Analysis" category,
 * crafted to match the crisp line-art and typographic badge style of "Solution / Analytical Chem".
 */

/**
 * Custom vector icon for 31P / 19F NMR Analyzer:
 * Stylized superscript "31" + bold "P" nucleus badge paired with a characteristic NMR doublet peak.
 */
val HeteroatomNmrVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "HeteroatomNmrIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Superscript "31" (top-left)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.55f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Digit '3'
            moveTo(2.8f, 4.4f)
            curveTo(3.4f, 3.6f, 5.8f, 3.6f, 5.8f, 5.0f)
            curveTo(5.8f, 5.9f, 4.8f, 6.4f, 3.8f, 6.4f)
            curveTo(5.1f, 6.4f, 6.1f, 7.0f, 6.1f, 8.0f)
            curveTo(6.1f, 9.3f, 3.6f, 9.5f, 2.7f, 8.6f)

            // Digit '1'
            moveTo(8.0f, 4.8f)
            lineTo(9.0f, 3.9f)
            lineTo(9.0f, 9.1f)
        }
        // Bold capital "P" (right)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.4f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12.2f, 19.6f)
            lineTo(12.2f, 6.4f)
            lineTo(16.2f, 6.4f)
            curveTo(19.0f, 6.4f, 19.6f, 8.1f, 19.6f, 9.8f)
            curveTo(19.6f, 11.6f, 18.8f, 13.2f, 16.2f, 13.2f)
            lineTo(12.2f, 13.2f)
        }
        // Characteristic NMR doublet resonance peak at bottom-left
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.65f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(2.6f, 19.6f)
            lineTo(4.0f, 19.6f)
            lineTo(5.1f, 13.2f)
            lineTo(6.2f, 19.4f)
            lineTo(7.4f, 14.6f)
            lineTo(8.5f, 19.6f)
            lineTo(9.8f, 19.6f)
        }
    }.build()
}

/**
 * Custom vector icon for 13C-NMR Analyzer:
 * Stylized superscript "13" paired with a bold capital "C" matching the app's typographic badges.
 */
val CarbonNmrVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "CarbonNmrIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Superscript "13" (top-left)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.65f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Digit '1'
            moveTo(2.9f, 4.9f)
            lineTo(4.0f, 3.8f)
            lineTo(4.0f, 9.4f)

            // Digit '3'
            moveTo(6.6f, 4.5f)
            curveTo(7.3f, 3.6f, 9.9f, 3.6f, 9.9f, 5.1f)
            curveTo(9.9f, 6.0f, 8.8f, 6.5f, 7.7f, 6.5f)
            curveTo(9.1f, 6.5f, 10.1f, 7.2f, 10.1f, 8.2f)
            curveTo(10.1f, 9.6f, 7.4f, 9.8f, 6.4f, 8.8f)
        }
        // Bold capital "C" (center-right)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.7f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(20.2f, 10.1f)
            curveTo(19.2f, 8.3f, 17.4f, 7.4f, 15.3f, 7.4f)
            curveTo(11.8f, 7.4f, 9.5f, 10.2f, 9.5f, 13.8f)
            curveTo(9.5f, 17.4f, 11.8f, 20.2f, 15.3f, 20.2f)
            curveTo(17.4f, 20.2f, 19.2f, 19.3f, 20.2f, 17.5f)
        }
    }.build()
}

/**
 * Custom vector icon for 1H-NMR Peak Analyzer:
 * Stylized "¹H" nucleus badge with a 1:2:1 triplet proton NMR peak cluster on a baseline.
 */
val ProtonNmrVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ProtonNmrIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Superscript "1" (top-left)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(2.8f, 4.6f)
            lineTo(3.9f, 3.6f)
            lineTo(3.9f, 8.6f)
        }
        // Bold capital "H" (upper-left-center)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(6.9f, 4.8f)
            lineTo(6.9f, 13.6f)
            moveTo(12.3f, 4.8f)
            lineTo(12.3f, 13.6f)
            moveTo(6.9f, 9.2f)
            lineTo(12.3f, 9.2f)
        }
        // Baseline + characteristic 1:2:1 NMR triplet peak cluster (lower-right)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(2.8f, 20.2f)
            lineTo(11.4f, 20.2f)
            lineTo(13.2f, 14.2f)
            lineTo(14.5f, 19.8f)
            lineTo(16.4f, 9.8f)
            lineTo(18.3f, 19.8f)
            lineTo(19.6f, 14.2f)
            lineTo(21.2f, 20.2f)
        }
    }.build()
}

/**
 * Custom vector icon for Raman Peak Analyzer:
 * Excitation laser beam striking a sample node with scattered light ray and sharp Stokes peaks.
 */
val RamanVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "RamanIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Incident monochromatic laser beam from top-left to sample point
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(2.8f, 4.0f)
            lineTo(8.5f, 9.7f)
            // Small laser direction chevron near impact point
            moveTo(6.3f, 9.7f)
            lineTo(8.5f, 9.7f)
            lineTo(8.5f, 7.5f)
        }
        // Sample scattering node (filled circle)
        path(
            fill = SolidColor(Color.Black)
        ) {
            moveTo(10.0f, 9.6f)
            arcTo(1.7f, 1.7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.0f, 13.0f)
            arcTo(1.7f, 1.7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.0f, 9.6f)
            close()
        }
        // Inelastically scattered wave emanating upward-right
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12.2f, 9.6f)
            curveTo(13.2f, 7.2f, 14.4f, 10.2f, 15.6f, 7.4f)
            curveTo(16.8f, 4.8f, 18.0f, 7.8f, 19.6f, 5.0f)
        }
        // Raman shift spectrum baseline and upward Stokes peaks at bottom
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(3.0f, 20.0f)
            lineTo(7.4f, 20.0f)
            lineTo(9.4f, 16.0f)
            lineTo(11.2f, 20.0f)
            lineTo(13.2f, 20.0f)
            lineTo(15.2f, 12.2f)
            lineTo(17.1f, 20.0f)
            lineTo(18.6f, 15.6f)
            lineTo(20.0f, 20.0f)
            lineTo(21.4f, 20.0f)
        }
    }.build()
}

/**
 * Custom vector icon for IR Frequency Lookup:
 * Classic inverted FT-IR transmittance spectrum with broad O-H band, sharp C=O peak, and fingerprint dips.
 */
val IrSpectrumVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "IrSpectrumIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Top 100% Transmittance baseline and left axis tick
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(2.8f, 4.2f)
            lineTo(2.8f, 19.8f)
            moveTo(2.8f, 4.8f)
            lineTo(21.2f, 4.8f)
        }
        // Inverted FT-IR transmittance curve (broad O-H, deep sharp C=O, fingerprint region)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.95f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(3.2f, 5.2f)
            lineTo(4.6f, 5.2f)
            // Broad O-H stretch trough
            curveTo(5.2f, 14.5f, 8.8f, 14.5f, 9.6f, 5.5f)
            lineTo(11.2f, 5.5f)
            // Sharp strong C=O carbonyl absorption spike
            lineTo(12.6f, 19.6f)
            lineTo(14.1f, 5.5f)
            lineTo(15.4f, 5.5f)
            // Fingerprint double bands
            lineTo(16.7f, 13.8f)
            lineTo(17.9f, 7.8f)
            lineTo(19.2f, 16.0f)
            lineTo(20.4f, 5.5f)
            lineTo(21.4f, 5.5f)
        }
    }.build()
}

/**
 * Custom vector icon for Free Chemical Databases:
 * Stacked database cylinder discs paired with a search magnifying glass at bottom-right.
 */
val ChemicalDatabasesVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ChemicalDatabasesIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Stacked database cylinder
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Top oval
            moveTo(3.2f, 5.8f)
            curveTo(3.2f, 4.2f, 6.2f, 3.2f, 9.6f, 3.2f)
            curveTo(13.0f, 3.2f, 16.0f, 4.2f, 16.0f, 5.8f)
            curveTo(16.0f, 7.4f, 13.0f, 8.4f, 9.6f, 8.4f)
            curveTo(6.2f, 8.4f, 3.2f, 7.4f, 3.2f, 5.8f)
            close()

            // Left wall
            moveTo(3.2f, 5.8f)
            lineTo(3.2f, 17.6f)
            // Bottom arc (left half before magnifying glass)
            curveTo(3.2f, 19.1f, 6.0f, 20.1f, 9.5f, 20.1f)

            // Middle tier arc
            moveTo(3.2f, 11.7f)
            curveTo(3.2f, 13.1f, 6.0f, 14.1f, 9.4f, 14.1f)

            // Right wall upper segment
            moveTo(16.0f, 5.8f)
            lineTo(16.0f, 9.8f)
        }
        // Search magnifying glass at lower-right
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.95f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Lens circle centered at (15.4, 15.2), radius 3.6
            moveTo(15.4f, 11.6f)
            arcTo(3.6f, 3.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.4f, 18.8f)
            arcTo(3.6f, 3.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.4f, 11.6f)
            close()

            // Handle
            moveTo(18.1f, 17.9f)
            lineTo(21.0f, 20.8f)
        }
    }.build()
}

/**
 * Custom vector icon for Solvent & Miscibility Guide:
 * Pear-shaped separatory funnel with a biphasic liquid boundary and stopcock.
 */
val SolventMiscibilityVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SolventMiscibilityIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Separatory funnel outline, stopper rim, stem, and stopcock valve
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Top rim / stopper
            moveTo(9.4f, 2.8f)
            lineTo(14.6f, 2.8f)
            // Funnel neck and pear bulb tapering to stem
            moveTo(10.4f, 2.8f)
            lineTo(10.4f, 4.8f)
            curveTo(6.4f, 6.0f, 5.6f, 9.8f, 7.6f, 13.0f)
            lineTo(10.8f, 16.8f)
            lineTo(10.8f, 21.2f)

            moveTo(13.6f, 2.8f)
            lineTo(13.6f, 4.8f)
            curveTo(17.6f, 6.0f, 18.4f, 9.8f, 16.4f, 13.0f)
            lineTo(13.2f, 16.8f)
            lineTo(13.2f, 21.2f)

            // Stopcock horizontal valve bar
            moveTo(8.8f, 18.6f)
            lineTo(15.2f, 18.6f)
            moveTo(15.2f, 17.7f)
            lineTo(15.2f, 19.5f)
        }
        // Upper liquid surface meniscus
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round
        ) {
            moveTo(7.2f, 8.6f)
            curveTo(9.6f, 8.0f, 14.4f, 9.2f, 16.8f, 8.6f)
        }
        // Lower denser immiscible liquid phase (filled cone tip below biphasic meniscus)
        path(
            fill = SolidColor(Color.Black)
        ) {
            moveTo(7.8f, 12.2f)
            curveTo(10.2f, 11.4f, 13.8f, 13.0f, 16.2f, 12.2f)
            lineTo(13.2f, 16.4f)
            lineTo(10.8f, 16.4f)
            close()
        }
    }.build()
}

/**
 * Custom vector icon for EDS Peak Analyzer:
 * Sharp characteristic X-ray elemental emission spikes (Lα, Kα, Kβ) rising over an energy axis.
 */
val EdsSpectrumVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "EdsSpectrumIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Axes (Counts vs Energy keV)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(3.0f, 3.8f)
            lineTo(3.0f, 19.8f)
            lineTo(21.2f, 19.8f)
        }
        // Characteristic X-ray emission peaks (Lα, tall Kα, companion Kβ, secondary peak)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.85f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(4.2f, 19.4f)
            lineTo(5.5f, 19.4f)
            // Lα spike
            lineTo(6.9f, 12.0f)
            lineTo(8.3f, 19.4f)
            lineTo(9.8f, 19.4f)
            // Primary tall Kα spike
            lineTo(11.4f, 4.4f)
            lineTo(13.0f, 19.4f)
            // Adjacent Kβ spike
            lineTo(14.7f, 10.2f)
            lineTo(16.2f, 19.4f)
            lineTo(17.4f, 19.4f)
            // Minor elemental spike
            lineTo(18.7f, 14.4f)
            lineTo(20.0f, 19.4f)
        }
    }.build()
}

/**
 * Custom vector icon for Material Analysis Recommender:
 * Isometric crystalline material block probed by an incoming analytical diffraction/characterization beam.
 */
val MaterialAnalysisVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MaterialAnalysisIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Isometric crystalline material block (lower-left)
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Top diamond face
            moveTo(9.6f, 8.4f)
            lineTo(15.4f, 11.4f)
            lineTo(9.6f, 14.4f)
            lineTo(3.8f, 11.4f)
            close()

            // Left face
            moveTo(3.8f, 11.4f)
            lineTo(3.8f, 17.8f)
            lineTo(9.6f, 20.8f)
            lineTo(9.6f, 14.4f)

            // Right face
            moveTo(15.4f, 11.4f)
            lineTo(15.4f, 17.8f)
            lineTo(9.6f, 20.8f)
        }
        // Incoming analytical beam from top-right + scattered diffraction ray
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.85f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Incident beam
            moveTo(20.4f, 3.4f)
            lineTo(13.6f, 8.8f)
            // Small arrowhead at probe impact
            moveTo(14.1f, 6.4f)
            lineTo(13.6f, 8.8f)
            lineTo(16.0f, 8.6f)

            // Reflected / scattered signal ray
            moveTo(16.2f, 10.6f)
            lineTo(20.8f, 9.8f)
            moveTo(18.0f, 13.8f)
            lineTo(20.8f, 14.8f)
        }
    }.build()
}

/**
 * Custom vector icon for pKa Calculator:
 * Clean typographic "pKa" badge above a reversible acid-dissociation equilibrium arrow pair (⇌).
 */
val PkaVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "PkaIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Stylized "pKa" typography
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Lowercase 'p'
            moveTo(3.2f, 6.8f)
            lineTo(3.2f, 15.0f)
            moveTo(3.2f, 7.2f)
            curveTo(6.6f, 7.0f, 6.8f, 11.4f, 3.2f, 11.4f)

            // Capital 'K'
            moveTo(9.3f, 4.4f)
            lineTo(9.3f, 12.8f)
            moveTo(13.9f, 4.6f)
            lineTo(9.5f, 8.8f)
            moveTo(11.0f, 7.6f)
            lineTo(14.1f, 12.8f)

            // Subscript 'a'
            moveTo(16.6f, 9.2f)
            curveTo(17.4f, 8.3f, 19.8f, 8.4f, 19.8f, 10.0f)
            lineTo(19.8f, 12.8f)
            moveTo(19.8f, 10.6f)
            curveTo(17.8f, 10.4f, 16.2f, 10.9f, 16.2f, 11.8f)
            curveTo(16.2f, 12.8f, 18.2f, 13.1f, 19.8f, 12.1f)
        }
        // Reversible dissociation equilibrium harpoons (⇌) underneath
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.65f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Top forward arrow (left -> right)
            moveTo(4.6f, 17.2f)
            lineTo(19.4f, 17.2f)
            lineTo(17.2f, 15.5f)

            // Bottom reverse arrow (right -> left)
            moveTo(19.4f, 19.8f)
            lineTo(4.6f, 19.8f)
            lineTo(6.8f, 21.5f)
        }
    }.build()
}
