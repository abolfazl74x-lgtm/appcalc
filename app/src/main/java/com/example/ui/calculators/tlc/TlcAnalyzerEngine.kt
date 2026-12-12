package com.example.ui.calculators.tlc

import android.graphics.Bitmap
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Core scientific calculation and optical analysis engine for Thin-Layer Chromatography (TLC).
 *
 * Responsibilities:
 * 1. Retention Factor (Rf) calculation in Android normalized image coordinates (`y = 0` top, `y = 1` bottom).
 * 2. Chemical polarity ranking based on stationary phase (`NORMAL_PHASE_SILICA` vs. `REVERSE_PHASE_C18`).
 * 3. Integrated Optical Density (`sampleSpotIntensity`) capturing both spot pixel darkness/absorbance
 *    and spot area (`PI * radius * radius`), normalized against a local background annulus (`1.3r..1.8r`).
 * 4. 3-Tier Scientific Reaction Progress calculation (`analyzePlateProgress`):
 *    - Tier 1: On-Plate Starting Material Reference (`ON_PLATE_SM_REF`)
 *    - Tier 2: Time-Zero (t=0) Baseline Comparison (`TIME_ZERO_SM_BASELINE`)
 *    - Tier 3: Product vs. SM Optical Ratio (`PRODUCT_SM_RATIO`) & Qualitative Presence (`PRESENCE_ONLY`).
 * 5. Multi-plate chronological reaction timeline trend analysis (`analyzeReactionTimeline`).
 */
object TlcAnalyzerEngine {

    /**
     * Computes the Retention Factor (Rf) for a spot given normalized vertical positions (`0f..1f`).
     *
     * In Android screen/bitmap coordinates:
     * - `y = 0f` is the top of the image.
     * - `y = 1f` is the bottom of the image.
     * Therefore, the spotting baseline is near the bottom (`baselineY` ~ 0.85f) and the
     * solvent front is near the top (`solventFrontY` ~ 0.15f), meaning `baselineY > solventFrontY`.
     *
     * Formula: `((baselineY - spotY) / (baselineY - solventFrontY)).coerceIn(0f, 1f)`
     * Returns `0f` safely if `baselineY <= solventFrontY`.
     */
    fun calculateRf(
        spotY: Float,
        baselineY: Float,
        solventFrontY: Float
    ): Float {
        if (baselineY.isNaN() || solventFrontY.isNaN() || spotY.isNaN()) {
            return 0f
        }
        val travelDistance = baselineY - solventFrontY
        if (travelDistance <= 1e-5f) {
            return 0f
        }
        val spotDistance = baselineY - spotY
        return (spotDistance / travelDistance).coerceIn(0f, 1f)
    }

    /**
     * Ranks chemical species observed on a TLC plate from **Most Polar** (`rank = 1`)
     * to **Least Polar** (`rank = N`), grouping duplicate species across lanes by name and
     * computing their average Rf value.
     *
     * - For [TlcStationaryPhase.NORMAL_PHASE_SILICA]: Lower Rf = More Polar (sorted ascending by Rf).
     * - For [TlcStationaryPhase.REVERSE_PHASE_C18]: Higher Rf = More Polar (sorted descending by Rf).
     */
    fun rankPolarity(
        spots: List<TlcSpot>,
        stationaryPhase: TlcStationaryPhase
    ): List<TlcPolarityRankEntry> {
        if (spots.isEmpty()) return emptyList()

        // Group spots representing the same chemical species by normalized name
        val grouped = spots.groupBy { spot ->
            val cleanName = spot.name.trim()
            if (cleanName.isNotEmpty()) {
                cleanName.lowercase(Locale.US)
            } else {
                "${spot.role.name}_${spot.id}"
            }
        }

        data class SpeciesAggregate(
            val displayName: String,
            val primaryRole: TlcSpotRole,
            val averageRf: Float,
            val count: Int
        )

        val aggregates = grouped.values.map { groupSpots ->
            val representative = groupSpots.first()
            val displayName = representative.name.trim().ifEmpty { representative.role.displayName }
            val avgRf = groupSpots.map { it.rfValue.coerceIn(0f, 1f) }.average().toFloat()
            val preferredRole = groupSpots
                .map { it.role }
                .firstOrNull { it != TlcSpotRole.UNKNOWN }
                ?: representative.role

            SpeciesAggregate(
                displayName = displayName,
                primaryRole = preferredRole,
                averageRf = avgRf,
                count = groupSpots.size
            )
        }

        val sorted = when (stationaryPhase) {
            TlcStationaryPhase.NORMAL_PHASE_SILICA ->
                aggregates.sortedWith(compareBy<SpeciesAggregate> { it.averageRf }.thenBy { it.displayName })
            TlcStationaryPhase.REVERSE_PHASE_C18 ->
                aggregates.sortedWith(compareByDescending<SpeciesAggregate> { it.averageRf }.thenBy { it.displayName })
        }

        val total = sorted.size
        return sorted.mapIndexed { index, item ->
            val rank = index + 1
            val polarityLabel = when {
                total == 1 -> "Reference Polarity"
                rank == 1 -> "Most Polar"
                rank == total -> "Least Polar"
                rank <= (total + 1) / 2 -> "Moderately Polar"
                else -> "Less Polar"
            }
            TlcPolarityRankEntry(
                rank = rank,
                name = item.displayName,
                role = item.primaryRole,
                averageRf = item.averageRf,
                spotCount = item.count,
                polarityLabel = polarityLabel
            )
        }
    }

    /**
     * Computes the Integrated Optical Density of a spot by capturing both per-pixel optical darkness/contrast
     * and spot size (`PI * radius * radius`), normalized against a local plate background ring (`1.3 * radius` to `1.8 * radius`):
     *
     * 1. Converts pixels to grayscale luminance (`0..255`).
     * 2. Samples the outer background ring (`1.3 * radius` to `1.8 * radius`) around the spot to obtain
     *    local background median/mean luminance `bgLum` (compensating for uneven UV lamp lighting).
     * 3. For every pixel inside the spot circle (`<= radius`), computes normalized optical absorbance/darkness:
     *    `contrast = ((bgLum - pixelLum) / bgLum.coerceAtLeast(1f)).coerceAtLeast(0f)`
     *    (or for bright fluorescent spots on a dark background where `meanSpotLum > bgLum`, uses
     *    `((pixelLum - bgLum) / (255f - bgLum).coerceAtLeast(1f)).coerceAtLeast(0f)`).
     * 4. Computes `integratedIntensity = meanContrast * spotAreaNormalized` (where `spotAreaNormalized = PI * radius * radius`),
     *    normalized to a clean float scale so shrinking/fading spots accurately lose intensity.
     */
    fun sampleSpotIntensity(
        bitmap: Bitmap,
        spotX: Float,
        spotY: Float,
        radius: Float = 0.04f
    ): Float {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 2 || height <= 2) return 0.5f

        val clampedX = spotX.coerceIn(0f, 1f)
        val clampedY = spotY.coerceIn(0f, 1f)
        val clampedRadius = radius.coerceIn(0.01f, 0.25f)

        val centerX = clampedX * (width - 1)
        val centerY = clampedY * (height - 1)
        val minDim = min(width, height).toFloat()

        val innerRadiusPx = (clampedRadius * minDim).coerceAtLeast(2f)
        val bgInnerRadiusPx = innerRadiusPx * 1.3f
        val bgOuterRadiusPx = innerRadiusPx * 1.8f

        val minX = max(0, (centerX - bgOuterRadiusPx).toInt())
        val maxX = min(width - 1, (centerX + bgOuterRadiusPx).toInt())
        val minY = max(0, (centerY - bgOuterRadiusPx).toInt())
        val maxY = min(height - 1, (centerY + bgOuterRadiusPx).toInt())

        val innerRadiusSq = innerRadiusPx * innerRadiusPx
        val bgInnerSq = bgInnerRadiusPx * bgInnerRadiusPx
        val bgOuterSq = bgOuterRadiusPx * bgOuterRadiusPx

        val spotLuminances = ArrayList<Float>(256)
        val bgLuminances = ArrayList<Float>(256)

        // Step by 1 or 2 pixels depending on radius to keep sampling fast on high-res bitmaps
        val step = if (bgOuterRadiusPx > 45f) 2 else 1

        var py = minY
        while (py <= maxY) {
            val dy = py - centerY
            val dySq = dy * dy
            var px = minX
            while (px <= maxX) {
                val dx = px - centerX
                val distSq = dx * dx + dySq
                if (distSq <= innerRadiusSq) {
                    spotLuminances.add(pixelLuminance255(bitmap.getPixel(px, py)))
                } else if (distSq in bgInnerSq..bgOuterSq) {
                    bgLuminances.add(pixelLuminance255(bitmap.getPixel(px, py)))
                }
                px += step
            }
            py += step
        }

        if (spotLuminances.isEmpty()) return 0.5f

        val meanSpotLum = spotLuminances.average().toFloat()
        val bgLum = if (bgLuminances.isNotEmpty()) {
            bgLuminances.sort()
            val mid = bgLuminances.size / 2
            val medianBg = if (bgLuminances.size % 2 == 0) {
                (bgLuminances[mid - 1] + bgLuminances[mid]) * 0.5f
            } else {
                bgLuminances[mid]
            }
            val meanBg = bgLuminances.average().toFloat()
            // Blend median and mean for robustness against adjacent spot bleed
            (medianBg * 0.6f) + (meanBg * 0.4f)
        } else {
            215f
        }

        val isBrightFluorescentSpot = meanSpotLum > bgLum + 1.5f
        var contrastSum = 0.0
        for (i in 0 until spotLuminances.size) {
            val pixelLum = spotLuminances[i]
            val contrast = if (isBrightFluorescentSpot) {
                ((pixelLum - bgLum) / (255f - bgLum).coerceAtLeast(1f)).coerceAtLeast(0f)
            } else {
                ((bgLum - pixelLum) / bgLum.coerceAtLeast(1f)).coerceAtLeast(0f)
            }
            contrastSum += contrast
        }

        val meanContrast = (contrastSum / spotLuminances.size).toFloat()
        val spotAreaNormalized = (Math.PI * clampedRadius * clampedRadius).toFloat()
        val integratedIntensity = meanContrast * spotAreaNormalized

        // Normalize against a reference spot area (r_ref = 0.048) so integratedIntensity maps to a clean float scale
        val referenceSpotArea = (Math.PI * 0.048 * 0.048).toFloat()
        val scaledIntensity = (integratedIntensity / referenceSpotArea) * 1.45f

        return if (abs(bgLum - meanSpotLum) < 1.5f) {
            0.02f
        } else {
            scaledIntensity.coerceIn(0.02f, 1.0f)
        }
    }

    /**
     * 3-Tier Scientific Reaction Progress calculation:
     *
     * - **Edge Case — Complete Reaction**:
     *   If `REACTION_MIX` has at least one `PRODUCT` spot and NO `STARTING_MATERIAL` spot ->
     *   `100%`, status `"Complete"`, method `PRESENCE_ONLY`.
     * - **Tier 1 (Highest Priority) — On-Plate Starting Material Reference (`ON_PLATE_SM_REF`)**:
     *   Both a `STARTING_MATERIAL` spot in `REACTION_MIX` AND a `STARTING_MATERIAL` spot in `REACTANT_REF`
     *   exist on the current plate (matched by species name if possible, or summed).
     *   `ratio = mixSmIntensity / refSmIntensity`, `conversion = ((1f - ratio.coerceIn(0f, 1f)) * 100f).roundToInt()`.
     * - **Tier 2 (Second Priority) — Time-Zero (t=0) Baseline Comparison (`TIME_ZERO_SM_BASELINE`)**:
     *   No `REACTANT_REF` on the current plate, `STARTING_MATERIAL` exists in `REACTION_MIX`, AND
     *   `earliestPlateSpots` (from an earlier plate in the same profile, excluding the current plate)
     *   contains a `STARTING_MATERIAL` spot in `REACTION_MIX` with `t0SmIntensity > 0f`.
     *   `conversion = ((1f - (mixSmIntensity / t0SmIntensity).coerceIn(0f, 1f)) * 100f).roundToInt()`.
     * - **Tier 3 (Fallback) — Product vs. SM Optical Ratio (`PRODUCT_SM_RATIO` / `PRESENCE_ONLY`)**:
     *   If only `STARTING_MATERIAL` in `REACTION_MIX` -> `0%`, `"Not Started"`.
     *   If both `STARTING_MATERIAL` and `PRODUCT` in `REACTION_MIX` ->
     *   `conversion = ((prodIntensity / (prodIntensity + smIntensity)) * 100f).roundToInt()`, method `PRODUCT_SM_RATIO`.
     */
    fun analyzePlateProgress(
        spots: List<TlcSpot>,
        earliestPlateSpots: List<TlcSpot>? = null
    ): PlateProgressResult {
        if (spots.isEmpty()) {
            return PlateProgressResult(
                percent = null,
                status = "No Spots Annotated",
                method = ProgressEstimationMethod.PRESENCE_ONLY,
                warnings = emptyList(),
                summaryNote = "Tap on the TLC plate to mark spots in the Reaction Mixture lane.",
                startingMaterialIntensity = 0f,
                productIntensity = 0f,
                hasIntermediate = false,
                hasByproduct = false
            )
        }

        val currentPlateId = spots.firstOrNull()?.plateId

        // Reaction Mixture lane spots (fallback to non-reference spots if user didn't explicitly tag REACTION_MIX)
        val explicitMixSpots = spots.filter { it.lane == TlcLane.REACTION_MIX }
        val reactionMixSpots = explicitMixSpots.ifEmpty {
            spots.filter { it.lane != TlcLane.REACTANT_REF && it.lane != TlcLane.PRODUCT_REF }
        }.ifEmpty { spots }

        val mixSmSpots = reactionMixSpots.filter { it.role == TlcSpotRole.STARTING_MATERIAL }
        val mixProductSpots = reactionMixSpots.filter { it.role == TlcSpotRole.PRODUCT }
        val mixIntermediateSpots = reactionMixSpots.filter { it.role == TlcSpotRole.INTERMEDIATE }
        val mixByproductSpots = reactionMixSpots.filter { it.role == TlcSpotRole.BYPRODUCT }

        // On-plate Reactant Reference Starting Material spots
        val refSmSpots = spots.filter {
            it.lane == TlcLane.REACTANT_REF && it.role == TlcSpotRole.STARTING_MATERIAL
        }

        val smIntensity = mixSmSpots.sumOf { it.relativeIntensity.coerceAtLeast(0.001f).toDouble() }.toFloat()
        val prodIntensity = mixProductSpots.sumOf { it.relativeIntensity.coerceAtLeast(0.001f).toDouble() }.toFloat()

        val hasSm = mixSmSpots.isNotEmpty()
        val hasProduct = mixProductSpots.isNotEmpty()
        val hasIntermediate = mixIntermediateSpots.isNotEmpty()
        val hasByproduct = mixByproductSpots.isNotEmpty()

        val warnings = mutableListOf<String>()

        fun appendSideSpeciesWarnings() {
            if (hasIntermediate) {
                val intNames = mixIntermediateSpots.map { it.name.ifBlank { "Intermediate" } }.distinct().joinToString(", ")
                warnings.add("Reaction intermediate present in mixture ($intNames).")
            }
            if (hasByproduct) {
                val bypNames = mixByproductSpots.map { it.name.ifBlank { "Byproduct" } }.distinct().joinToString(", ")
                warnings.add("Byproduct/impurity spot detected ($bypNames) — monitor for side-reactions.")
            }
        }

        // Edge Case — Complete Reaction: REACTION_MIX has >= 1 PRODUCT spot and NO STARTING_MATERIAL spot
        if (!hasSm && hasProduct) {
            appendSideSpeciesWarnings()
            return PlateProgressResult(
                percent = 100,
                status = "Complete",
                method = ProgressEstimationMethod.PRESENCE_ONLY,
                warnings = warnings,
                summaryNote = "Starting material completely consumed; only product remains in the Reaction Mixture lane.",
                startingMaterialIntensity = 0f,
                productIntensity = prodIntensity,
                hasIntermediate = hasIntermediate,
                hasByproduct = hasByproduct
            )
        }

        // Tier 1 (Highest Priority) — On-Plate Starting Material Reference
        if (hasSm && refSmSpots.isNotEmpty()) {
            val (matchedMixSm, matchedRefSm) = matchOrSumSmIntensities(mixSmSpots, refSmSpots)
            if (matchedRefSm > 1e-5f) {
                val ratio = matchedMixSm / matchedRefSm
                val conversion = ((1f - ratio.coerceIn(0f, 1f)) * 100f).roundToInt().coerceIn(0, 100)

                if (ratio > 1.15f) {
                    warnings.add(
                        "Reaction mix spot appears darker than reference—ensure equal spotting volume for best accuracy."
                    )
                }
                if (conversion >= 20 && !hasProduct) {
                    warnings.add(
                        "Starting material decreased with no visible product spot (product may be UV-inactive or require staining)."
                    )
                }
                appendSideSpeciesWarnings()

                val status = when {
                    conversion <= 0 -> "Not Started"
                    conversion >= 100 -> "Complete"
                    else -> "In Progress"
                }
                val summary = String.format(
                    Locale.US,
                    "Calibrated against on-plate Reactant Reference lane (%d%% SM consumed, residual SM/Ref ratio = %.2f).",
                    conversion,
                    ratio.coerceIn(0f, 2f)
                )

                return PlateProgressResult(
                    percent = conversion,
                    status = status,
                    method = ProgressEstimationMethod.ON_PLATE_SM_REF,
                    warnings = warnings,
                    summaryNote = summary,
                    startingMaterialIntensity = matchedMixSm,
                    productIntensity = prodIntensity,
                    hasIntermediate = hasIntermediate,
                    hasByproduct = hasByproduct
                )
            }
        }

        // Tier 2 (Second Priority) — Time-Zero (t=0) Baseline Comparison
        val validEarliestSpots = earliestPlateSpots
            ?.filter { currentPlateId == null || it.plateId != currentPlateId }
            .orEmpty()
        val earliestMixSpots = validEarliestSpots.filter { it.lane == TlcLane.REACTION_MIX }
            .ifEmpty {
                validEarliestSpots.filter {
                    it.lane != TlcLane.REACTANT_REF && it.lane != TlcLane.PRODUCT_REF
                }
            }
            .ifEmpty { validEarliestSpots }
        val earliestSmSpots = earliestMixSpots.filter { it.role == TlcSpotRole.STARTING_MATERIAL }

        if (hasSm && refSmSpots.isEmpty() && earliestSmSpots.isNotEmpty()) {
            val (matchedMixSm, t0SmIntensity) = matchOrSumSmIntensities(mixSmSpots, earliestSmSpots)
            if (t0SmIntensity > 0f) {
                val ratio = matchedMixSm / t0SmIntensity
                val conversion = ((1f - ratio.coerceIn(0f, 1f)) * 100f).roundToInt().coerceIn(0, 100)

                warnings.add(
                    "Compared against earliest saved TLC plate (keep lighting & spotting volume consistent)."
                )
                if (ratio > 1.15f) {
                    warnings.add(
                        "Reaction mix spot appears darker than t=0 baseline—ensure equal spotting volume for best accuracy."
                    )
                }
                if (conversion >= 20 && !hasProduct) {
                    warnings.add(
                        "Starting material decreased with no visible product spot (product may be UV-inactive or require staining)."
                    )
                }
                appendSideSpeciesWarnings()

                val status = when {
                    conversion <= 0 -> "Not Started"
                    conversion >= 100 -> "Complete"
                    else -> "In Progress"
                }
                val summary = String.format(
                    Locale.US,
                    "Estimated %d%% SM consumption relative to earliest (t=0) TLC plate baseline.",
                    conversion
                )

                return PlateProgressResult(
                    percent = conversion,
                    status = status,
                    method = ProgressEstimationMethod.TIME_ZERO_SM_BASELINE,
                    warnings = warnings,
                    summaryNote = summary,
                    startingMaterialIntensity = matchedMixSm,
                    productIntensity = prodIntensity,
                    hasIntermediate = hasIntermediate,
                    hasByproduct = hasByproduct
                )
            }
        }

        // Tier 3 (Fallback) — Product vs. SM Optical Ratio / Qualitative Presence
        return when {
            hasSm && !hasProduct -> {
                appendSideSpeciesWarnings()
                val baseNote = if (hasIntermediate) {
                    "Starting material is present alongside reaction intermediate; product spot not yet observed."
                } else {
                    "Only starting material detected in Reaction Mixture lane; conversion has not started."
                }
                PlateProgressResult(
                    percent = 0,
                    status = "Not Started",
                    method = ProgressEstimationMethod.PRESENCE_ONLY,
                    warnings = warnings,
                    summaryNote = baseNote,
                    startingMaterialIntensity = smIntensity,
                    productIntensity = 0f,
                    hasIntermediate = hasIntermediate,
                    hasByproduct = hasByproduct
                )
            }

            hasSm && hasProduct -> {
                val totalIntensity = (prodIntensity + smIntensity).coerceAtLeast(1e-5f)
                val conversion = ((prodIntensity / totalIntensity) * 100f).roundToInt().coerceIn(1, 99)
                warnings.add(
                    "Approximate estimate (assumes equal UV/stain response between SM and Product). Spot a Reactant Ref lane for higher accuracy."
                )
                appendSideSpeciesWarnings()
                val baseNote = String.format(
                    Locale.US,
                    "Both Starting Material and Product present in Reaction Mixture (optical ratio ~%d%% Product : %d%% SM).",
                    conversion,
                    100 - conversion
                )
                PlateProgressResult(
                    percent = conversion,
                    status = "In Progress",
                    method = ProgressEstimationMethod.PRODUCT_SM_RATIO,
                    warnings = warnings,
                    summaryNote = baseNote,
                    startingMaterialIntensity = smIntensity,
                    productIntensity = prodIntensity,
                    hasIntermediate = hasIntermediate,
                    hasByproduct = hasByproduct
                )
            }

            !hasSm && !hasProduct && hasIntermediate -> {
                appendSideSpeciesWarnings()
                PlateProgressResult(
                    percent = 50,
                    status = "In Progress",
                    method = ProgressEstimationMethod.PRESENCE_ONLY,
                    warnings = warnings,
                    summaryNote = "Starting material consumed into intermediate species; final product not yet formed.",
                    startingMaterialIntensity = 0f,
                    productIntensity = 0f,
                    hasIntermediate = true,
                    hasByproduct = hasByproduct
                )
            }

            else -> {
                appendSideSpeciesWarnings()
                PlateProgressResult(
                    percent = null,
                    status = "Awaiting Role Assignment",
                    method = ProgressEstimationMethod.PRESENCE_ONLY,
                    warnings = warnings,
                    summaryNote = "Assign Starting Material and/or Product roles to spots in the Reaction Mixture lane to estimate conversion.",
                    startingMaterialIntensity = 0f,
                    productIntensity = 0f,
                    hasIntermediate = hasIntermediate,
                    hasByproduct = hasByproduct
                )
            }
        }
    }

    /**
     * Pairs `REACTION_MIX` Starting Material spots against reference Starting Material spots
     * (either on-plate `REACTANT_REF` or `t=0` baseline `REACTION_MIX`).
     * If both sets share normalized species names, matches by species name; otherwise sums all SM spots.
     */
    private fun matchOrSumSmIntensities(
        mixSmSpots: List<TlcSpot>,
        referenceSmSpots: List<TlcSpot>
    ): Pair<Float, Float> {
        val mixByName = mixSmSpots.groupBy { it.name.trim().lowercase(Locale.US) }
        val refByName = referenceSmSpots.groupBy { it.name.trim().lowercase(Locale.US) }
        val matchedKeys = mixByName.keys.intersect(refByName.keys).filter { it.isNotEmpty() }

        return if (matchedKeys.isNotEmpty()) {
            val mixSum = matchedKeys.sumOf { key ->
                mixByName[key].orEmpty().sumOf { it.relativeIntensity.coerceAtLeast(0.001f).toDouble() }
            }.toFloat()
            val refSum = matchedKeys.sumOf { key ->
                refByName[key].orEmpty().sumOf { it.relativeIntensity.coerceAtLeast(0.001f).toDouble() }
            }.toFloat()
            mixSum to refSum
        } else {
            val mixSum = mixSmSpots.sumOf { it.relativeIntensity.coerceAtLeast(0.001f).toDouble() }.toFloat()
            val refSum = referenceSmSpots.sumOf { it.relativeIntensity.coerceAtLeast(0.001f).toDouble() }.toFloat()
            mixSum to refSum
        }
    }

    /**
     * Compares chronological TLC plates in a reaction profile to generate a human-readable
     * reaction timeline and conversion trend summary.
     */
    fun analyzeReactionTimeline(plates: List<TlcPlateEntry>): TlcTimelineAnalysisResult {
        if (plates.isEmpty()) {
            return TlcTimelineAnalysisResult(
                totalPlates = 0,
                initialProgressPercent = null,
                latestProgressPercent = null,
                overallStatus = "No TLC Plates Recorded",
                trendSummary = "Add your first TLC plate snapshot to begin tracking reaction progress over time.",
                plateSummaries = emptyList()
            )
        }

        val sortedPlates = plates.sortedBy { it.timestamp }
        val plateSummaries = sortedPlates.mapIndexed { idx, plate ->
            val label = plate.timeLabel.ifBlank { "Plate #${idx + 1}" }
            val status = plate.progressStatus.ifBlank {
                plate.estimatedProgressPercent?.let { "$it%" } ?: "Unanalyzed"
            }
            val notePart = if (plate.notes.isNotBlank()) " — ${plate.notes.trim()}" else ""
            "$label: $status$notePart"
        }

        val analyzedPlates = sortedPlates.filter { it.estimatedProgressPercent != null }
        val firstPct = analyzedPlates.firstOrNull()?.estimatedProgressPercent
        val latestPct = analyzedPlates.lastOrNull()?.estimatedProgressPercent
        val latestPlate = sortedPlates.last()

        if (sortedPlates.size == 1) {
            val singleStatus = latestPlate.progressStatus.ifBlank {
                latestPct?.let { "$it%" } ?: "In Progress"
            }
            val singleLabel = latestPlate.timeLabel.ifBlank { "Initial TLC" }
            return TlcTimelineAnalysisResult(
                totalPlates = 1,
                initialProgressPercent = firstPct,
                latestProgressPercent = latestPct,
                overallStatus = singleStatus,
                trendSummary = "1 TLC plate recorded ($singleLabel: $singleStatus). Capture additional time points to compare conversion trend.",
                plateSummaries = plateSummaries
            )
        }

        val firstPlate = sortedPlates.first()
        val firstLabel = firstPlate.timeLabel.ifBlank { "Plate #1" }
        val latestLabel = latestPlate.timeLabel.ifBlank { "Plate #${sortedPlates.size}" }

        val overallStatus = latestPlate.progressStatus.ifBlank {
            when (latestPct) {
                null -> "Monitoring"
                0 -> "0% (Not Started)"
                100 -> "100% (Complete)"
                else -> "$latestPct% (In Progress)"
            }
        }

        val trendSummary = if (firstPct != null && latestPct != null) {
            val delta = latestPct - firstPct
            when {
                latestPct >= 100 ->
                    "Reaction reached 100% completion across ${sortedPlates.size} TLC plates (progressed from $firstPct% at [$firstLabel] to 100% at [$latestLabel])."
                delta > 0 ->
                    "Conversion increased by +$delta% across ${sortedPlates.size} TLC plates (from $firstPct% at [$firstLabel] to $latestPct% at [$latestLabel]). Reaction is actively progressing."
                delta == 0 && latestPct == 0 ->
                    "Reaction remains at 0% conversion across ${sortedPlates.size} TLC plates (from [$firstLabel] to [$latestLabel]). Consider checking temperature, catalyst, or reagent activation."
                delta == 0 ->
                    "Conversion plateaued at ~$latestPct% between [$firstLabel] and [$latestLabel] (${sortedPlates.size} plates). Consider additional reaction time or reagent equivalents."
                else ->
                    "Estimated conversion shifted from $firstPct% at [$firstLabel] to $latestPct% at [$latestLabel] across ${sortedPlates.size} plates; check for byproduct formation or spotting volume differences."
            }
        } else {
            "Tracked ${sortedPlates.size} chronological TLC plates from [$firstLabel] to [$latestLabel]. Latest status: $overallStatus."
        }

        return TlcTimelineAnalysisResult(
            totalPlates = sortedPlates.size,
            initialProgressPercent = firstPct,
            latestProgressPercent = latestPct,
            overallStatus = overallStatus,
            trendSummary = trendSummary,
            plateSummaries = plateSummaries
        )
    }

    /**
     * Converts an ARGB pixel integer into grayscale luminance in `0f..255f`.
     */
    private fun pixelLuminance255(colorInt: Int): Float {
        val r = (colorInt shr 16) and 0xFF
        val g = (colorInt shr 8) and 0xFF
        val b = colorInt and 0xFF
        return 0.299f * r + 0.587f * g + 0.114f * b
    }
}
