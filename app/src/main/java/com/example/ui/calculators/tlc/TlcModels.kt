package com.example.ui.calculators.tlc

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Stationary phase of the TLC plate, governing the relationship between Rf and chemical polarity.
 */
enum class TlcStationaryPhase(
    val displayName: String,
    val shortLabel: String,
    val polarityRuleDescription: String
) {
    NORMAL_PHASE_SILICA(
        displayName = "Normal Phase (Silica Gel SiO₂)",
        shortLabel = "Silica (Normal)",
        polarityRuleDescription = "Lower Rf = More Polar (stronger adsorption to polar silanol groups)"
    ),
    REVERSE_PHASE_C18(
        displayName = "Reverse Phase (C18 Octadecyl)",
        shortLabel = "C18 (Reverse)",
        polarityRuleDescription = "Higher Rf = More Polar (weaker retention on non-polar C18 chains)"
    );

    companion object {
        fun fromNameOrDefault(value: String?): TlcStationaryPhase {
            if (value.isNullOrBlank()) return NORMAL_PHASE_SILICA
            return entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) }
                ?: NORMAL_PHASE_SILICA
        }
    }
}

/**
 * Chemical role of a spot observed on a TLC plate.
 */
enum class TlcSpotRole(
    val displayName: String,
    val shortCode: String,
    val colorHex: Long
) {
    STARTING_MATERIAL(
        displayName = "Starting Material",
        shortCode = "SM",
        colorHex = 0xFF2563EB // Blue
    ),
    PRODUCT(
        displayName = "Product",
        shortCode = "PROD",
        colorHex = 0xFF16A34A // Green
    ),
    INTERMEDIATE(
        displayName = "Intermediate",
        shortCode = "INT",
        colorHex = 0xFFD97706 // Amber
    ),
    BYPRODUCT(
        displayName = "Byproduct / Impurity",
        shortCode = "BYP",
        colorHex = 0xFFDC2626 // Red
    ),
    UNKNOWN(
        displayName = "Unknown",
        shortCode = "UNK",
        colorHex = 0xFF7C3AED // Purple
    );

    companion object {
        fun fromNameOrDefault(value: String?): TlcSpotRole {
            if (value.isNullOrBlank()) return UNKNOWN
            return entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) }
                ?: UNKNOWN
        }
    }
}

/**
 * Lane classification on a multi-lane TLC plate.
 */
enum class TlcLane(
    val displayName: String,
    val shortLabel: String
) {
    REACTANT_REF(
        displayName = "Reactant Reference",
        shortLabel = "Reactant Ref"
    ),
    REACTION_MIX(
        displayName = "Reaction Mixture",
        shortLabel = "Rxn Mix"
    ),
    CO_SPOT(
        displayName = "Co-Spot",
        shortLabel = "Co-Spot"
    ),
    PRODUCT_REF(
        displayName = "Product Reference",
        shortLabel = "Product Ref"
    ),
    OTHER(
        displayName = "Other Lane",
        shortLabel = "Other"
    );

    companion object {
        fun fromNameOrDefault(value: String?): TlcLane {
            if (value.isNullOrBlank()) return REACTION_MIX
            return entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) }
                ?: REACTION_MIX
        }
    }
}

/**
 * Scientific estimation tier used to calculate reaction conversion from TLC optical densitometry.
 */
enum class ProgressEstimationMethod(
    val displayName: String,
    val badgeLabel: String
) {
    ON_PLATE_SM_REF(
        displayName = "Ref-Calibrated • High Accuracy",
        badgeLabel = "Ref-Calibrated"
    ),
    TIME_ZERO_SM_BASELINE(
        displayName = "t=0 Baseline • Medium Accuracy",
        badgeLabel = "t=0 Baseline"
    ),
    PRODUCT_SM_RATIO(
        displayName = "Product/SM Ratio • Approx.",
        badgeLabel = "Approx. Ratio"
    ),
    PRESENCE_ONLY(
        displayName = "Qualitative",
        badgeLabel = "Qualitative"
    )
}

/**
 * Represents a chemical reaction tracking profile that contains an unlimited timeline of TLC plates.
 */
@Entity(tableName = "tlc_reaction_profiles")
data class TlcReactionProfile(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val reactionName: String,
    val solventSystem: String,
    val stationaryPhase: TlcStationaryPhase = TlcStationaryPhase.NORMAL_PHASE_SILICA,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Represents a single TLC plate snapshot captured at a specific time point during a reaction.
 *
 * Vertical coordinate system uses standard Android normalized coordinates:
 * `y = 0f` at the top of the image and `y = 1f` at the bottom of the image.
 * Typically, [baselineY] is near the bottom (default `0.85f`) and [solventFrontY] is near the top (default `0.15f`).
 */
@Entity(
    tableName = "tlc_plate_entries",
    indices = [Index(value = ["profileId"])]
)
data class TlcPlateEntry(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val profileId: String,
    val timestamp: Long = System.currentTimeMillis(),
    val timeLabel: String = "",
    val imagePath: String = "",
    val baselineY: Float = 0.85f,
    val solventFrontY: Float = 0.15f,
    val notes: String = "",
    val estimatedProgressPercent: Int? = null,
    val progressStatus: String = "0% (Not Started)"
)

/**
 * Represents an individual annotated chemical spot on a [TlcPlateEntry].
 */
@Entity(
    tableName = "tlc_spots",
    indices = [Index(value = ["plateId"])]
)
data class TlcSpot(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val plateId: String,
    val x: Float,
    val y: Float,
    val radius: Float = 0.04f,
    val name: String,
    val role: TlcSpotRole = TlcSpotRole.UNKNOWN,
    val lane: TlcLane = TlcLane.REACTION_MIX,
    val rfValue: Float = 0f,
    val relativeIntensity: Float = 0.5f
)

/**
 * Composite domain model pairing a [TlcPlateEntry] with its ordered list of [TlcSpot]s.
 */
data class TlcPlateWithSpots(
    val plate: TlcPlateEntry,
    val spots: List<TlcSpot>
)

/**
 * Composite domain model pairing a [TlcReactionProfile] with its chronological [TlcPlateWithSpots] entries.
 */
data class TlcProfileWithPlates(
    val profile: TlcReactionProfile,
    val plates: List<TlcPlateWithSpots>
)

/**
 * Ranked polarity entry produced by [TlcAnalyzerEngine.rankPolarity].
 * Sorted from Most Polar (`rank = 1`) to Least Polar.
 */
data class TlcPolarityRankEntry(
    val rank: Int,
    val name: String,
    val role: TlcSpotRole,
    val averageRf: Float,
    val spotCount: Int,
    val polarityLabel: String
)

/**
 * Structured result of analyzing reaction conversion on a single TLC plate via
 * [TlcAnalyzerEngine.analyzePlateProgress].
 */
data class PlateProgressResult(
    val percent: Int?,
    val status: String,
    val method: ProgressEstimationMethod,
    val warnings: List<String> = emptyList(),
    val summaryNote: String = "",
    val startingMaterialIntensity: Float = 0f,
    val productIntensity: Float = 0f,
    val hasIntermediate: Boolean = false,
    val hasByproduct: Boolean = false
) {
    val estimatedProgressPercent: Int?
        get() = percent

    val progressStatus: String
        get() = if (percent != null && !status.contains("%")) {
            "$percent% ($status)"
        } else {
            status
        }
}

typealias TlcProgressAnalysisResult = PlateProgressResult

/**
 * Result of comparing chronological TLC plates across a reaction profile via [TlcAnalyzerEngine.analyzeReactionTimeline].
 */
data class TlcTimelineAnalysisResult(
    val totalPlates: Int,
    val initialProgressPercent: Int?,
    val latestProgressPercent: Int?,
    val overallStatus: String,
    val trendSummary: String,
    val plateSummaries: List<String>
)
