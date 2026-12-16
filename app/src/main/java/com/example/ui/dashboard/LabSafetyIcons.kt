package com.example.ui.dashboard

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom 24dp Compose ImageVector icons for the "Lab Safety" category,
 * crafted to match the crisp line-art and typographic badge style of
 * "Solution / Analytical Chem" and "Spectroscopy & Analysis".
 */

/**
 * Custom vector icon for NFPA 704 Diamond Guide:
 * Classic 4-quadrant rotated fire diamond split cleanly into four nested mini-diamonds.
 */
val NfpaDiamondVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "NfpaDiamondIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Outer NFPA 704 diamond outline
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.95f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12.0f, 2.4f)
            lineTo(21.6f, 12.0f)
            lineTo(12.0f, 21.6f)
            lineTo(2.4f, 12.0f)
            close()
        }
        // Internal diagonal quadrant dividers creating the 4 inner diamonds
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.65f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(7.2f, 7.2f)
            lineTo(16.8f, 16.8f)
            moveTo(16.8f, 7.2f)
            lineTo(7.2f, 16.8f)
        }
    }.build()
}

/**
 * Custom vector icon for Chemical Incompatibility:
 * Two small laboratory flasks separated by a sharp warning lightning bolt down the center.
 */
val ChemicalIncompatibilityVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ChemicalIncompatibilityIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Left & right small reagent flasks
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.65f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Left flask
            moveTo(4.0f, 7.8f)
            lineTo(7.6f, 7.8f)
            moveTo(4.7f, 7.8f)
            lineTo(4.7f, 11.4f)
            lineTo(2.4f, 18.4f)
            curveTo(2.1f, 19.3f, 2.7f, 20.2f, 3.6f, 20.2f)
            lineTo(8.0f, 20.2f)
            curveTo(8.9f, 20.2f, 9.5f, 19.3f, 9.2f, 18.4f)
            lineTo(6.9f, 11.4f)
            lineTo(6.9f, 7.8f)
            // Left liquid line
            moveTo(3.4f, 16.4f)
            lineTo(8.2f, 16.4f)

            // Right flask
            moveTo(16.4f, 7.8f)
            lineTo(20.0f, 7.8f)
            moveTo(17.1f, 7.8f)
            lineTo(17.1f, 11.4f)
            lineTo(14.8f, 18.4f)
            curveTo(14.5f, 19.3f, 15.1f, 20.2f, 16.0f, 20.2f)
            lineTo(20.4f, 20.2f)
            curveTo(21.3f, 20.2f, 21.9f, 19.3f, 21.6f, 18.4f)
            lineTo(19.3f, 11.4f)
            lineTo(19.3f, 7.8f)
            // Right liquid line
            moveTo(15.8f, 16.4f)
            lineTo(20.6f, 16.4f)
        }
        // Central reactive hazard lightning bolt separating the two flasks
        path(
            fill = SolidColor(Color.Black)
        ) {
            moveTo(13.4f, 2.8f)
            lineTo(9.8f, 9.8f)
            lineTo(12.2f, 9.8f)
            lineTo(10.6f, 16.0f)
            lineTo(14.4f, 8.6f)
            lineTo(12.0f, 8.6f)
            close()
        }
    }.build()
}

/**
 * Custom vector icon for Emergency First-Aid:
 * Clean safety shield outline housing a bold medical cross (+).
 */
val EmergencyFirstAidVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "EmergencyFirstAidIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Protective shield outline
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12.0f, 2.6f)
            lineTo(19.4f, 5.4f)
            lineTo(19.4f, 11.4f)
            curveTo(19.4f, 16.0f, 16.2f, 19.6f, 12.0f, 21.4f)
            curveTo(7.8f, 19.6f, 4.6f, 16.0f, 4.6f, 11.4f)
            lineTo(4.6f, 5.4f)
            close()
        }
        // Bold medical cross centered inside shield
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12.0f, 7.6f)
            lineTo(12.0f, 15.2f)
            moveTo(8.2f, 11.4f)
            lineTo(15.8f, 11.4f)
        }
    }.build()
}

/**
 * Custom vector icon for GHS Hazard Symbols:
 * Rotated GHS hazard diamond frame containing a crisp exclamation mark (!).
 */
val GhsHazardVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "GhsHazardIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Rotated GHS hazard diamond frame
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.1f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12.0f, 2.5f)
            lineTo(21.5f, 12.0f)
            lineTo(12.0f, 21.5f)
            lineTo(2.5f, 12.0f)
            close()
        }
        // Exclamation mark stem
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Round
        ) {
            moveTo(12.0f, 7.2f)
            lineTo(12.0f, 13.0f)
        }
        // Exclamation mark dot
        path(
            fill = SolidColor(Color.Black)
        ) {
            moveTo(12.0f, 15.3f)
            arcTo(1.35f, 1.35f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12.0f, 18.0f)
            arcTo(1.35f, 1.35f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12.0f, 15.3f)
            close()
        }
    }.build()
}

/**
 * Custom vector icon for Labware Cleaning Protocols:
 * Erlenmeyer flask with sparkling clean stars and water rinse droplets.
 */
val LabwareCleaningVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "LabwareCleaningIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Erlenmeyer flask outline
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.85f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Top rim
            moveTo(7.4f, 6.8f)
            lineTo(12.6f, 6.8f)
            // Neck and conical body
            moveTo(8.4f, 6.8f)
            lineTo(8.4f, 11.0f)
            lineTo(4.0f, 18.8f)
            curveTo(3.4f, 19.8f, 4.1f, 21.0f, 5.3f, 21.0f)
            lineTo(14.7f, 21.0f)
            curveTo(15.9f, 21.0f, 16.6f, 19.8f, 16.0f, 18.8f)
            lineTo(11.6f, 11.0f)
            lineTo(11.6f, 6.8f)
        }
        // Clean rinse meniscus wave inside flask
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round
        ) {
            moveTo(6.1f, 16.8f)
            curveTo(8.2f, 15.9f, 11.8f, 17.7f, 13.9f, 16.8f)
        }
        // Crisp 4-point cleaning sparkle at upper-right
        path(
            fill = SolidColor(Color.Black)
        ) {
            moveTo(18.4f, 3.0f)
            quadTo(18.6f, 5.6f, 21.2f, 5.8f)
            quadTo(18.6f, 6.0f, 18.4f, 8.6f)
            quadTo(18.2f, 6.0f, 15.6f, 5.8f)
            quadTo(18.2f, 5.6f, 18.4f, 3.0f)
            close()

            // Secondary sparkle dot / water bubble near neck
            moveTo(14.6f, 3.2f)
            arcTo(1.0f, 1.0f, 0f, isMoreThanHalf = true, isPositiveArc = true, 14.6f, 5.2f)
            arcTo(1.0f, 1.0f, 0f, isMoreThanHalf = true, isPositiveArc = true, 14.6f, 3.2f)
            close()

            // Falling water rinse droplet on right
            moveTo(19.4f, 10.6f)
            curveTo(19.4f, 10.6f, 17.7f, 12.7f, 17.7f, 13.8f)
            curveTo(17.7f, 14.7f, 18.5f, 15.5f, 19.4f, 15.5f)
            curveTo(20.3f, 15.5f, 21.1f, 14.7f, 21.1f, 13.8f)
            curveTo(21.1f, 12.7f, 19.4f, 10.6f, 19.4f, 10.6f)
            close()
        }
    }.build()
}

/**
 * Custom vector icon for Offline SDS Library:
 * Folded-corner document sheet containing a crisp "SDS" typographic badge.
 */
val OfflineSdsVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "OfflineSdsIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Folded-corner document outline
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.85f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(5.6f, 2.8f)
            lineTo(14.6f, 2.8f)
            lineTo(19.8f, 8.0f)
            lineTo(19.8f, 19.8f)
            curveTo(19.8f, 20.6f, 19.2f, 21.2f, 18.4f, 21.2f)
            lineTo(5.6f, 21.2f)
            curveTo(4.8f, 21.2f, 4.2f, 20.6f, 4.2f, 19.8f)
            lineTo(4.2f, 4.2f)
            curveTo(4.2f, 3.4f, 4.8f, 2.8f, 5.6f, 2.8f)
            close()

            // Folded corner crease
            moveTo(14.6f, 2.8f)
            lineTo(14.6f, 8.0f)
            lineTo(19.8f, 8.0f)

            // Subtle top title line inside document
            moveTo(7.2f, 6.8f)
            lineTo(11.8f, 6.8f)
        }
        // Crisp stylized "SDS" typographic badge across lower half of document
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            // Left 'S'
            moveTo(9.1f, 12.1f)
            curveTo(8.7f, 11.4f, 6.8f, 11.3f, 6.6f, 12.6f)
            curveTo(6.4f, 13.7f, 9.3f, 13.9f, 9.2f, 15.5f)
            curveTo(9.1f, 16.9f, 7.1f, 17.0f, 6.5f, 16.2f)

            // Center 'D'
            moveTo(11.1f, 11.6f)
            lineTo(11.1f, 16.6f)
            moveTo(11.1f, 11.6f)
            lineTo(12.2f, 11.6f)
            curveTo(14.0f, 11.6f, 14.0f, 16.6f, 12.2f, 16.6f)
            lineTo(11.1f, 16.6f)

            // Right 'S'
            moveTo(17.5f, 12.1f)
            curveTo(17.1f, 11.4f, 15.2f, 11.3f, 15.0f, 12.6f)
            curveTo(14.8f, 13.7f, 17.7f, 13.9f, 17.6f, 15.5f)
            curveTo(17.5f, 16.9f, 15.5f, 17.0f, 14.9f, 16.2f)
        }
    }.build()
}
