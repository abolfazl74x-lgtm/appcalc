package com.example.colorimeter.difference

import androidx.compose.ui.graphics.Color
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Scientific Colorimetric Mathematics for CIELAB (L*a*b*) conversions
 * and Delta E (ΔE*ab) color difference computation.
 */
object ColorDifferenceMath {

    data class DeltaEResult(
        val deltaE: Double,
        val deltaL: Double, // L2 - L1 (positive: lighter, negative: darker)
        val deltaA: Double, // a2 - a1 (positive: redder, negative: greener)
        val deltaB: Double, // b2 - b1 (positive: yellower, negative: bluer)
        val deltaC: Double, // Chroma difference (C2 - C1)
        val deltaH: Double, // Metric Hue difference
        val perceptionRating: String,
        val description: String,
        val toleranceLevel: ToleranceLevel
    )

    enum class ToleranceLevel {
        EXCELLENT,      // < 1.0
        GOOD,           // 1.0 - 2.0
        ACCEPTABLE,     // 2.0 - 5.0
        NOTICEABLE,     // 5.0 - 10.0
        SIGNIFICANT     // > 10.0
    }

    /**
     * Converts sRGB (0-255) to CIE XYZ under standard CIE D65 illuminant (2° standard observer).
     */
    fun rgbToXyz(rInput: Int, gInput: Int, bInput: Int): Triple<Double, Double, Double> {
        val r = rInput.coerceIn(0, 255)
        val g = gInput.coerceIn(0, 255)
        val b = bInput.coerceIn(0, 255)

        // 1. Linearize sRGB with gamma companding inversion
        var rLin = r / 255.0
        var gLin = g / 255.0
        var bLin = b / 255.0

        rLin = if (rLin > 0.04045) ((rLin + 0.055) / 1.055).pow(2.4) else rLin / 12.92
        gLin = if (gLin > 0.04045) ((gLin + 0.055) / 1.055).pow(2.4) else gLin / 12.92
        bLin = if (bLin > 0.04045) ((bLin + 0.055) / 1.055).pow(2.4) else bLin / 12.92

        rLin *= 100.0
        gLin *= 100.0
        bLin *= 100.0

        // 2. Transform linear RGB to CIE XYZ (D65, 2° observer)
        val x = rLin * 0.4124 + gLin * 0.3576 + bLin * 0.1805
        val y = rLin * 0.2126 + gLin * 0.7152 + bLin * 0.0722
        val z = rLin * 0.0193 + gLin * 0.1192 + bLin * 0.9505

        return Triple(x, y, z)
    }

    /**
     * Converts CIE XYZ to CIELAB (L*a*b*) using standard D65 reference white.
     */
    fun xyzToLab(x: Double, y: Double, z: Double): Triple<Double, Double, Double> {
        // Standard D65 white point references (Xn, Yn, Zn)
        val xN = 95.047
        val yN = 100.000
        val zN = 108.883

        var xP = x / xN
        var yP = y / yN
        var zP = z / zN

        val epsilon = 0.008856 // (216/24389)
        val kappa = 903.3      // (24389/27)

        xP = if (xP > epsilon) xP.pow(1.0 / 3.0) else (7.787 * xP) + (16.0 / 116.0)
        yP = if (yP > epsilon) yP.pow(1.0 / 3.0) else (7.787 * yP) + (16.0 / 116.0)
        zP = if (zP > epsilon) zP.pow(1.0 / 3.0) else (7.787 * zP) + (16.0 / 116.0)

        val l = (116.0 * yP) - 16.0
        val a = 500.0 * (xP - yP)
        val b = 200.0 * (yP - zP)

        return Triple(l, a, b)
    }

    /**
     * Direct conversion from sRGB components to CIELAB (L*a*b*).
     */
    fun rgbToLab(r: Int, g: Int, b: Int): Triple<Double, Double, Double> {
        val (x, y, z) = rgbToXyz(r, g, b)
        return xyzToLab(x, y, z)
    }

    /**
     * Parses a hex color string (e.g. "#FF5722", "FF5722", "#F00") to RGB components.
     * Returns null if invalid.
     */
    fun hexToRgb(hexString: String): Triple<Int, Int, Int>? {
        var clean = hexString.trim().removePrefix("#")
        if (clean.length == 3) {
            clean = "${clean[0]}${clean[0]}${clean[1]}${clean[1]}${clean[2]}${clean[2]}"
        }
        if (clean.length != 6) return null

        return try {
            val r = clean.substring(0, 2).toInt(16)
            val g = clean.substring(2, 4).toInt(16)
            val b = clean.substring(4, 6).toInt(16)
            Triple(r, g, b)
        } catch (_: NumberFormatException) {
            null
        }
    }

    /**
     * Formats RGB components into standard "#RRGGBB" uppercase string.
     */
    fun rgbToHex(r: Int, g: Int, b: Int): String {
        return String.format("#%02X%02X%02X", r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }

    /**
     * Calculates the standard CIE 1976 Delta E (ΔE*ab) Euclidean distance between two CIELAB colors:
     * ΔE*ab = sqrt( (ΔL*)^2 + (Δa*)^2 + (Δb*)^2 )
     */
    fun calculateDeltaE76(
        lab1: Triple<Double, Double, Double>,
        lab2: Triple<Double, Double, Double>
    ): DeltaEResult {
        val (l1, a1, b1) = lab1
        val (l2, a2, b2) = lab2

        val deltaL = l2 - l1
        val deltaA = a2 - a1
        val deltaB = b2 - b1

        val deltaE = sqrt(deltaL.pow(2) + deltaA.pow(2) + deltaB.pow(2))

        // Chroma computation
        val c1 = sqrt(a1.pow(2) + b1.pow(2))
        val c2 = sqrt(a2.pow(2) + b2.pow(2))
        val deltaC = c2 - c1

        // Metric hue difference: ΔH* = sqrt(max(0, (ΔE*)^2 - (ΔL*)^2 - (ΔC*)^2))
        val deltaHRaw = deltaE.pow(2) - deltaL.pow(2) - deltaC.pow(2)
        val deltaH = sqrt(max(0.0, deltaHRaw))

        val (rating, desc, tolerance) = when {
            deltaE < 1.0 -> Triple(
                "Imperceptible",
                "Color difference is not perceptible by the human eye. Passes strict ISO/DIN color reproduction tolerances.",
                ToleranceLevel.EXCELLENT
            )
            deltaE < 2.0 -> Triple(
                "Perceptible (Close Look)",
                "Difference is perceptible only through close side-by-side observation. Acceptable commercial match in textile and paint.",
                ToleranceLevel.GOOD
            )
            deltaE < 5.0 -> Triple(
                "Perceptible at a Glance",
                "Color difference is noticeable at a glance. Standard industrial printing and plastics commercial tolerance limit.",
                ToleranceLevel.ACCEPTABLE
            )
            deltaE < 10.0 -> Triple(
                "Significant Difference",
                "Noticeable difference across observation conditions. Colors appear distinctly non-identical.",
                ToleranceLevel.NOTICEABLE
            )
            else -> Triple(
                "Completely Different",
                "Large color divergence. The two samples represent completely different color shades or opposite hues.",
                ToleranceLevel.SIGNIFICANT
            )
        }

        return DeltaEResult(
            deltaE = deltaE,
            deltaL = deltaL,
            deltaA = deltaA,
            deltaB = deltaB,
            deltaC = deltaC,
            deltaH = deltaH,
            perceptionRating = rating,
            description = desc,
            toleranceLevel = tolerance
        )
    }
}
