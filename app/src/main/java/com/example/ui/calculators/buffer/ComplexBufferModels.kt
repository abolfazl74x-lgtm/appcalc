package com.example.ui.calculators.buffer

import java.util.Locale
import kotlin.math.abs

enum class BufferCategorySection(val title: String, val subtitle: String) {
    SIMPLE_HH(
        title = "Simple Buffers (Henderson-Hasselbalch)",
        subtitle = "Single acid/conjugate-base systems (Citrate, Tris, POPSO, Goods buffers)"
    ),
    COMPLEX_BIOLOGICAL(
        title = "Complex & Biological Buffers",
        subtitle = "Multi-component saline, electrophoresis, and empirical universal buffers"
    )
}

enum class ComplexBufferMode {
    CONCENTRATION_SCALING,
    EMPIRICAL_STOCK_MIX,
    UNIVERSAL_TITRATION
}

enum class ComplexBufferIconType {
    CELL_BIOLOGY,
    DNA_HELIX,
    UNIVERSAL,
    EMPIRICAL_MIX,
    ALKALINE_MIX
}

data class ComplexComponentItem(
    val id: String,
    val name: String,
    val roleOrFormula: String,
    val primaryAmountFormatted: String,
    val secondaryDetailFormatted: String = ""
)

data class ComplexBufferDefinition(
    val id: String,
    val name: String,
    val shortName: String,
    val description: String,
    val mode: ComplexBufferMode,
    val iconType: ComplexBufferIconType,
    val minPh: Double,
    val maxPh: Double,
    val defaultPh: Double,
    val pKas: List<Double>,
    val effectiveMolarityAt1X: Double,
    val molarityReferenceLabel: String
) {
    val formattedPkaRange: String
        get() = "pH ${String.format(Locale.US, "%.1f", minPh)} – ${String.format(Locale.US, "%.1f", maxPh)}"
}

data class ComplexBufferCalculationResult(
    val definition: ComplexBufferDefinition,
    val volumeLiters: Double,
    val targetMolarity: Double,
    val concentrationX: Double,
    val equivalentXBadgeText: String,
    val targetPh: Double,
    val isOptimalPh: Boolean,
    val checklistHeader: String,
    val checklistSummaryText: String,
    val components: List<ComplexComponentItem>,
    val protocolSteps: List<String>,
    val empiricalRatioNote: String? = null
)

object ComplexBufferEngine {

    // Empirical McIlvaine table (pH 2.2 to 8.0):
    // Percentage of 0.2 M Na2HPO4 (remainder is 0.1 M Citric Acid)
    private val mcIlvainePhToNa2HPO4Percent: List<Pair<Double, Double>> = listOf(
        2.2 to 2.00,
        2.4 to 6.20,
        2.6 to 10.90,
        2.8 to 15.85,
        3.0 to 20.55,
        3.2 to 24.70,
        3.4 to 28.50,
        3.6 to 32.20,
        3.8 to 35.50,
        4.0 to 38.55,
        4.2 to 41.40,
        4.4 to 44.10,
        4.6 to 46.75,
        4.8 to 49.30,
        5.0 to 51.50,
        5.2 to 53.60,
        5.4 to 55.75,
        5.6 to 58.00,
        5.8 to 60.45,
        6.0 to 63.15,
        6.2 to 66.10,
        6.4 to 69.25,
        6.6 to 72.75,
        6.8 to 77.25,
        7.0 to 82.35,
        7.2 to 86.95,
        7.4 to 90.85,
        7.6 to 93.65,
        7.8 to 95.75,
        8.0 to 97.25
    )

    // Empirical Britton-Robinson titration table (pH 2.0 to 13.0):
    // mL of 0.2 M NaOH added per 100 mL of 1X universal acid mix (0.04 M H3BO3, 0.04 M H3PO4, 0.04 M CH3COOH)
    // Extends up to pH 13.0 utilizing phosphoric acid's third dissociation constant (pKa3 ≈ 12.32).
    private val brittonRobinsonPhToNaohMlPer100MlMix: List<Pair<Double, Double>> = listOf(
        2.0 to 2.5,
        2.5 to 15.0,
        3.0 to 20.5,
        3.5 to 25.0,
        4.0 to 29.0,
        4.5 to 33.5,
        5.0 to 38.0,
        5.5 to 41.5,
        6.0 to 44.5,
        6.5 to 48.5,
        7.0 to 52.5,
        7.5 to 56.5,
        8.0 to 60.0,
        8.5 to 63.5,
        9.0 to 67.5,
        9.5 to 72.5,
        10.0 to 77.5,
        10.5 to 81.5,
        11.0 to 85.0,
        11.5 to 90.0,
        12.0 to 98.0,
        12.32 to 104.5,
        12.5 to 108.0,
        13.0 to 120.0
    )

    // Empirical Boric Acid-Phosphate Buffer table (pH 2.0 to 13.0):
    // Percentage of Sodium Phosphate (0.2 M Na2HPO4) solution mixed with Boric Acid (0.2 M H3BO3) solution
    private val boricAcidPhosphatePhToPhosphatePercent: List<Pair<Double, Double>> = listOf(
        2.0 to 1.5,
        2.5 to 2.2,
        3.0 to 3.0,
        3.5 to 4.0,
        4.0 to 5.0,
        4.5 to 6.2,
        5.0 to 7.4,
        5.5 to 8.6,
        6.0 to 10.0,
        6.2 to 15.5,
        6.4 to 22.0,
        6.6 to 29.5,
        6.8 to 38.0,
        7.0 to 47.5,
        7.2 to 56.5,
        7.4 to 65.0,
        7.6 to 72.5,
        7.8 to 79.0,
        8.0 to 84.5,
        8.2 to 89.0,
        8.4 to 92.5,
        8.6 to 95.0,
        8.8 to 97.0,
        9.0 to 98.5,
        9.2 to 99.2,
        9.5 to 95.0,
        10.0 to 90.0,
        10.5 to 85.0,
        11.0 to 80.0,
        11.5 to 75.0,
        12.0 to 70.0,
        12.32 to 67.0,
        12.5 to 65.0,
        13.0 to 60.0
    )

    // High-alkaline Boric Acid-Phosphate titration table (pH 9.2 to 13.0):
    // mL of 0.2 M NaOH added per 100 mL of Boric Acid-Phosphate mix to titrate across borate (pKa 9.24)
    // and the 3rd dissociation constant of phosphoric acid (pKa3 ≈ 12.32) up to pH 13.0.
    private val boricAcidPhosphateAlkalinePhToNaohMlPer100Ml: List<Pair<Double, Double>> = listOf(
        9.2 to 0.0,
        9.5 to 6.5,
        10.0 to 14.0,
        10.5 to 21.0,
        11.0 to 28.0,
        11.5 to 36.5,
        12.0 to 46.0,
        12.32 to 53.0,
        12.5 to 57.5,
        13.0 to 72.0
    )

    // Acidic-range Boric Acid-Phosphate titration table (pH 2.0 to 6.0):
    // mL of 0.2 M H3PO4 / HCl added per 100 mL of Boric Acid-Phosphate mix to buffer down to pH 2.0 (pKa1 ≈ 2.15).
    private val boricAcidPhosphateAcidicPhToAcidMlPer100Ml: List<Pair<Double, Double>> = listOf(
        2.0 to 45.0,
        2.5 to 32.0,
        3.0 to 22.0,
        3.5 to 15.0,
        4.0 to 10.0,
        4.5 to 6.5,
        5.0 to 3.8,
        5.5 to 1.8,
        6.0 to 0.0
    )

    val complexBuffers: List<ComplexBufferDefinition> = listOf(
        ComplexBufferDefinition(
            id = "pbs",
            name = "PBS (Phosphate Buffered Saline)",
            shortName = "PBS",
            description = "Isotonic 4-salt biological buffer (137 mM NaCl, 2.7 mM KCl, 10 mM Na₂HPO₄, 1.8 mM KH₂PO₄)",
            mode = ComplexBufferMode.CONCENTRATION_SCALING,
            iconType = ComplexBufferIconType.CELL_BIOLOGY,
            minPh = 6.8,
            maxPh = 7.8,
            defaultPh = 7.4,
            pKas = listOf(7.20),
            effectiveMolarityAt1X = 0.01,
            molarityReferenceLabel = "1X PBS = 0.01 M total phosphate"
        ),
        ComplexBufferDefinition(
            id = "mcilvaine",
            name = "Citrate-Phosphate Buffer (McIlvaine Buffer)",
            shortName = "McIlvaine Buffer",
            description = "Wide-range empirical buffer (pH 2.2 – 8.0) mixing 0.1 M Citric Acid & 0.2 M Na₂HPO₄",
            mode = ComplexBufferMode.EMPIRICAL_STOCK_MIX,
            iconType = ComplexBufferIconType.EMPIRICAL_MIX,
            minPh = 2.2,
            maxPh = 8.0,
            defaultPh = 5.0,
            pKas = listOf(3.13, 4.76, 6.40, 7.20),
            effectiveMolarityAt1X = 0.1,
            molarityReferenceLabel = "1X McIlvaine = 0.1 M reference stock"
        ),
        ComplexBufferDefinition(
            id = "britton_robinson",
            name = "Britton-Robinson Buffer (Universal Buffer)",
            shortName = "Britton-Robinson",
            description = "Universal 3-acid system (0.04 M Boric, Phosphoric & Acetic Acid) titrated with 0.2 M NaOH (pH 2.0 – 13.0)",
            mode = ComplexBufferMode.UNIVERSAL_TITRATION,
            iconType = ComplexBufferIconType.UNIVERSAL,
            minPh = 2.0,
            maxPh = 13.0,
            defaultPh = 7.0,
            pKas = listOf(2.15, 4.76, 7.20, 9.24, 12.32),
            effectiveMolarityAt1X = 0.04,
            molarityReferenceLabel = "1X Britton-Robinson = 0.04 M per acid"
        ),
        ComplexBufferDefinition(
            id = "boric_acid_phosphate",
            name = "Boric Acid-Phosphate Buffer",
            shortName = "Boric Acid-Phosphate",
            description = "Wide-range buffer (pH 2.0 – 13.0) mixing Boric Acid (H₃BO₃) & Sodium Phosphate (Na₂HPO₄) with NaOH titration (pKa₃ ≈ 12.32)",
            mode = ComplexBufferMode.EMPIRICAL_STOCK_MIX,
            iconType = ComplexBufferIconType.ALKALINE_MIX,
            minPh = 2.0,
            maxPh = 13.0,
            defaultPh = 8.0,
            pKas = listOf(2.15, 7.20, 9.24, 12.32),
            effectiveMolarityAt1X = 0.1,
            molarityReferenceLabel = "1X Boric Acid-Phosphate = 0.1 M reference"
        ),
        ComplexBufferDefinition(
            id = "te",
            name = "TE Buffer (Tris-EDTA)",
            shortName = "TE Buffer",
            description = "Molecular biology DNA/RNA storage buffer (1X: 10 mM Tris-HCl, 1 mM EDTA, pH 8.0)",
            mode = ComplexBufferMode.CONCENTRATION_SCALING,
            iconType = ComplexBufferIconType.DNA_HELIX,
            minPh = 7.2,
            maxPh = 8.6,
            defaultPh = 8.0,
            pKas = listOf(8.06),
            effectiveMolarityAt1X = 0.01,
            molarityReferenceLabel = "1X TE = 0.01 M (10 mM) Tris"
        ),
        ComplexBufferDefinition(
            id = "tae",
            name = "TAE Buffer (Tris-Acetate-EDTA)",
            shortName = "TAE Buffer",
            description = "Agarose gel electrophoresis buffer (1X: 40 mM Tris, 20 mM Acetic Acid, 1 mM EDTA, pH 8.3)",
            mode = ComplexBufferMode.CONCENTRATION_SCALING,
            iconType = ComplexBufferIconType.DNA_HELIX,
            minPh = 7.6,
            maxPh = 8.8,
            defaultPh = 8.3,
            pKas = listOf(4.76, 8.06),
            effectiveMolarityAt1X = 0.04,
            molarityReferenceLabel = "1X TAE = 0.04 M (40 mM) Tris"
        ),
        ComplexBufferDefinition(
            id = "hbs",
            name = "HBS (HEPES Buffered Saline)",
            shortName = "HBS",
            description = "Cell signaling & transfection buffer (1X: 20 mM HEPES, 150 mM NaCl, 1.5 mM Na₂HPO₄, pH 7.4)",
            mode = ComplexBufferMode.CONCENTRATION_SCALING,
            iconType = ComplexBufferIconType.CELL_BIOLOGY,
            minPh = 6.8,
            maxPh = 8.2,
            defaultPh = 7.4,
            pKas = listOf(7.48),
            effectiveMolarityAt1X = 0.02,
            molarityReferenceLabel = "1X HBS = 0.02 M (20 mM) HEPES"
        ),
        ComplexBufferDefinition(
            id = "tbe",
            name = "TBE Buffer (Tris-Borate-EDTA)",
            shortName = "TBE Buffer",
            description = "High-resolution nucleic acid electrophoresis buffer (1X: 89 mM Tris, 89 mM Boric Acid, 2 mM EDTA, pH 8.3)",
            mode = ComplexBufferMode.CONCENTRATION_SCALING,
            iconType = ComplexBufferIconType.DNA_HELIX,
            minPh = 7.6,
            maxPh = 8.8,
            defaultPh = 8.3,
            pKas = listOf(8.06, 9.24),
            effectiveMolarityAt1X = 0.089,
            molarityReferenceLabel = "1X TBE = 0.089 M (89 mM) Tris"
        ),
        ComplexBufferDefinition(
            id = "tbs",
            name = "TBS (Tris-Buffered Saline)",
            shortName = "TBS",
            description = "Immunoassay & Western blot wash buffer (1X: 50 mM Tris, 150 mM NaCl, pH 7.6)",
            mode = ComplexBufferMode.CONCENTRATION_SCALING,
            iconType = ComplexBufferIconType.CELL_BIOLOGY,
            minPh = 7.0,
            maxPh = 8.4,
            defaultPh = 7.6,
            pKas = listOf(8.06),
            effectiveMolarityAt1X = 0.05,
            molarityReferenceLabel = "1X TBS = 0.05 M (50 mM) Tris"
        )
    )

    fun isComplexBuffer(id: String?): Boolean {
        if (id == null) return false
        return getDefinition(id) != null
    }

    fun isWideRangeUniversalBuffer(idOrName: String?): Boolean {
        if (idOrName.isNullOrBlank()) return false
        val lower = idOrName.lowercase(Locale.US).trim()
        return lower == "boric_acid_phosphate" ||
            lower == "borate_phosphate" ||
            lower == "britton_robinson" ||
            lower.contains("boric acid-phosphate") ||
            lower.contains("borate-phosphate") ||
            lower.contains("britton-robinson")
    }

    fun getDefinition(id: String?): ComplexBufferDefinition? {
        if (id == null) return null
        val normalizedId = when (id.lowercase(Locale.US).trim()) {
            "borate_phosphate", "boric_phosphate", "boric_acid_phosphate_buffer" -> "boric_acid_phosphate"
            "britton_robinson_buffer", "universal_buffer" -> "britton_robinson"
            else -> id.lowercase(Locale.US).trim()
        }
        return complexBuffers.find { it.id == normalizedId }
    }

    fun calculateEquivalentX(definition: ComplexBufferDefinition, targetMolarity: Double): Double {
        val baseMolarity = definition.effectiveMolarityAt1X.coerceAtLeast(1e-6)
        return targetMolarity / baseMolarity
    }

    fun formatEquivalentXBadge(concentrationX: Double): String {
        return "[ Equivalent to ${formatNum(concentrationX)}X ]"
    }

    fun calculate(
        definition: ComplexBufferDefinition,
        volumeLiters: Double,
        targetMolarity: Double,
        targetPh: Double
    ): ComplexBufferCalculationResult? {
        if (volumeLiters <= 0.0 || targetMolarity <= 0.0 || targetPh.isNaN()) return null

        val concentrationX = calculateEquivalentX(definition, targetMolarity)
        val badgeText = formatEquivalentXBadge(concentrationX)
        // Universal / wide-range buffers (Boric Acid-Phosphate & Britton-Robinson) buffer across pH 2.0 to 13.0
        // thanks to multi-acid dissociation steps including phosphoric acid's pKa3 ≈ 12.32.
        val isOptimal = if (isWideRangeUniversalBuffer(definition.id)) {
            targetPh in 2.0..13.0
        } else {
            targetPh >= definition.minPh && targetPh <= definition.maxPh
        }
        val scale = volumeLiters * concentrationX
        val volFormatted = formatNum(volumeLiters)
        val molFormatted = formatNum(targetMolarity)
        val xFormatted = formatNum(concentrationX)
        val phFormatted = formatPh(targetPh)

        return when (definition.id) {
            "pbs" -> {
                // Standard 1X PBS per 1 L (where 1X = 0.01 M phosphate):
                // NaCl: 8.0 g/L
                // KCl: 0.2 g/L
                // Na2HPO4 (anhydrous, MW 141.96): 1.44 g/L
                // KH2PO4 (anhydrous, MW 136.09): 0.24 g/L
                val naclG = 8.0 * scale
                val kclG = 0.2 * scale
                val na2hpo4G = 1.44 * scale
                val kh2po4G = 0.24 * scale

                val items = listOf(
                    ComplexComponentItem(
                        id = "nacl",
                        name = "NaCl (Sodium Chloride)",
                        roleOrFormula = "Isotonic salt • ${formatNum(137.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(naclG)} g",
                        secondaryDetailFormatted = "MW: 58.44 g/mol"
                    ),
                    ComplexComponentItem(
                        id = "kcl",
                        name = "KCl (Potassium Chloride)",
                        roleOrFormula = "Potassium balance • ${formatNum(2.7 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(kclG)} g",
                        secondaryDetailFormatted = "MW: 74.55 g/mol"
                    ),
                    ComplexComponentItem(
                        id = "na2hpo4",
                        name = "Na₂HPO₄ (Disodium Phosphate, anhydrous)",
                        roleOrFormula = "Conjugate base • ${formatNum(10.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(na2hpo4G)} g",
                        secondaryDetailFormatted = "Or ${formatNum(1.78 * scale)} g of Na₂HPO₄·2H₂O"
                    ),
                    ComplexComponentItem(
                        id = "kh2po4",
                        name = "KH₂PO₄ (Monopotassium Phosphate)",
                        roleOrFormula = "Weak acid • ${formatNum(1.8 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(kh2po4G)} g",
                        secondaryDetailFormatted = "MW: 136.09 g/mol"
                    )
                )

                val header = "To make $volFormatted Liters of $molFormatted M (${xFormatted}X) PBS:"
                val summary = buildString {
                    appendLine(header)
                    appendLine(" - NaCl: ${formatNum(naclG)} g")
                    appendLine(" - KCl: ${formatNum(kclG)} g")
                    appendLine(" - Na2HPO4: ${formatNum(na2hpo4G)} g")
                    appendLine(" - KH2PO4: ${formatNum(kh2po4G)} g")
                    append("Adjust to pH $phFormatted and top up with ultra-pure water.")
                }

                val initVol = formatVolumeWithUnit(volumeLiters * 0.8)
                val finalVol = formatVolumeWithUnit(volumeLiters)
                val protocol = listOf(
                    "1. Add $initVol (~80% of final volume) of ultra-pure deionized water to a clean beaker.",
                    "2. Weigh and add ${formatNum(naclG)} g NaCl, ${formatNum(kclG)} g KCl, ${formatNum(na2hpo4G)} g Na₂HPO₄, and ${formatNum(kh2po4G)} g KH₂PO₄.",
                    "3. Stir on a magnetic stirrer until all four salts are completely dissolved.",
                    "4. Adjust to pH $phFormatted with 1 M HCl or 1 M NaOH using a calibrated pH meter.",
                    "5. Top up with ultra-pure water to a final volume of $finalVol. Autoclave or filter-sterilize (0.22 μm)."
                )

                ComplexBufferCalculationResult(
                    definition = definition,
                    volumeLiters = volumeLiters,
                    targetMolarity = targetMolarity,
                    concentrationX = concentrationX,
                    equivalentXBadgeText = badgeText,
                    targetPh = targetPh,
                    isOptimalPh = isOptimal,
                    checklistHeader = header,
                    checklistSummaryText = summary,
                    components = items,
                    protocolSteps = protocol
                )
            }

            "mcilvaine" -> {
                val clampedPh = targetPh.coerceIn(definition.minPh, definition.maxPh)
                val na2hpo4Percent = interpolateTable(mcIlvainePhToNa2HPO4Percent, clampedPh)
                val citricPercent = (100.0 - na2hpo4Percent).coerceAtLeast(0.0)

                val totalMl = volumeLiters * 1000.0
                val volNa2HPO4Ml = totalMl * (na2hpo4Percent / 100.0)
                val volCitricMl = totalMl * (citricPercent / 100.0)

                val stockCitricM = 0.1 * concentrationX
                val stockPhosM = 0.2 * concentrationX

                // Solid equivalents if preparing directly from anhydrous powders:
                val citricMassG = (volCitricMl / 1000.0) * stockCitricM * 192.12
                val citricMonohydrateG = (volCitricMl / 1000.0) * stockCitricM * 210.14
                val na2hpo4MassG = (volNa2HPO4Ml / 1000.0) * stockPhosM * 141.96

                val items = listOf(
                    ComplexComponentItem(
                        id = "citric_acid_stock",
                        name = "${formatNum(stockCitricM)} M Citric Acid Stock",
                        roleOrFormula = "${formatNum(citricPercent)}% of volume • Acid stock",
                        primaryAmountFormatted = formatVolumeMlOrL(volCitricMl),
                        secondaryDetailFormatted = "Or ${formatNum(citricMassG)} g anhydrous citric acid (${formatNum(citricMonohydrateG)} g monohydrate)"
                    ),
                    ComplexComponentItem(
                        id = "na2hpo4_stock",
                        name = "${formatNum(stockPhosM)} M Na₂HPO₄ Stock",
                        roleOrFormula = "${formatNum(na2hpo4Percent)}% of volume • Base stock",
                        primaryAmountFormatted = formatVolumeMlOrL(volNa2HPO4Ml),
                        secondaryDetailFormatted = "Or ${formatNum(na2hpo4MassG)} g anhydrous Na₂HPO₄"
                    )
                )

                val header = "To make $volFormatted Liters of $molFormatted M (${xFormatted}X) McIlvaine Buffer (pH $phFormatted):"
                val summary = buildString {
                    appendLine(header)
                    appendLine(" - ${formatNum(stockCitricM)} M Citric Acid: ${formatVolumeMlOrL(volCitricMl)} (${formatNum(citricMassG)} g anhydrous)")
                    appendLine(" - ${formatNum(stockPhosM)} M Na2HPO4: ${formatVolumeMlOrL(volNa2HPO4Ml)} (${formatNum(na2hpo4MassG)} g anhydrous)")
                    append("Mix stocks thoroughly and verify pH $phFormatted.")
                }

                val protocol = listOf(
                    "1. Stock Mix Method: Measure ${formatVolumeMlOrL(volCitricMl)} of ${formatNum(stockCitricM)} M Citric Acid and ${formatVolumeMlOrL(volNa2HPO4Ml)} of ${formatNum(stockPhosM)} M Na₂HPO₄.",
                    "2. Direct Powder Method: Dissolve ${formatNum(citricMassG)} g anhydrous citric acid and ${formatNum(na2hpo4MassG)} g anhydrous Na₂HPO₄ in ~80% ultra-pure water.",
                    "3. Stir thoroughly and verify pH $phFormatted with a calibrated pH meter.",
                    "4. Top up to ${formatVolumeWithUnit(volumeLiters)} with ultra-pure water if prepared from solid powders."
                )

                ComplexBufferCalculationResult(
                    definition = definition,
                    volumeLiters = volumeLiters,
                    targetMolarity = targetMolarity,
                    concentrationX = concentrationX,
                    equivalentXBadgeText = badgeText,
                    targetPh = targetPh,
                    isOptimalPh = isOptimal,
                    checklistHeader = header,
                    checklistSummaryText = summary,
                    components = items,
                    protocolSteps = protocol,
                    empiricalRatioNote = "Empirical McIlvaine ratio at pH $phFormatted: ${formatNum(na2hpo4Percent)}% Na₂HPO₄ stock + ${formatNum(citricPercent)}% Citric Acid stock"
                )
            }

            "britton_robinson" -> {
                // Equal parts of 0.04 M Boric Acid, 0.04 M Phosphoric Acid, and 0.04 M Acetic Acid at 1X
                // Supports pH 2.0 up to 13.0 (via H3PO4 pKa3 ≈ 12.32)
                val clampedPh = targetPh.coerceIn(2.0, 13.0)
                val naohMlPer100Ml = interpolateTable(brittonRobinsonPhToNaohMlPer100MlMix, clampedPh)
                val acidMolarityEach = targetMolarity // Since 1X = 0.04 M per acid

                // Moles of each acid in final volume:
                val molesEachAcid = acidMolarityEach * volumeLiters
                val boricAcidMassG = molesEachAcid * 61.83
                val phosphoricAcidMassG = molesEachAcid * 98.00
                // 85% H3PO4 is ~14.8 M; glacial acetic acid is ~17.4 M
                val h3po485Ml = (molesEachAcid / 14.8) * 1000.0
                val aceticAcidMassG = molesEachAcid * 60.05
                val glacialAceticMl = (molesEachAcid / 17.4) * 1000.0

                val naohMolarity = 0.2 * concentrationX
                val estimatedNaohMl = (volumeLiters * 10.0) * naohMlPer100Ml

                val items = listOf(
                    ComplexComponentItem(
                        id = "boric_acid",
                        name = "Boric Acid (H₃BO₃)",
                        roleOrFormula = "Universal acid 1 • ${formatNum(acidMolarityEach)} M (pKa 9.24)",
                        primaryAmountFormatted = "${formatNum(boricAcidMassG)} g",
                        secondaryDetailFormatted = "MW: 61.83 g/mol"
                    ),
                    ComplexComponentItem(
                        id = "phosphoric_acid",
                        name = "Phosphoric Acid (H₃PO₄)",
                        roleOrFormula = "Universal acid 2 • ${formatNum(acidMolarityEach)} M (pKa 2.15, 7.20, 12.32)",
                        primaryAmountFormatted = "${formatNum(phosphoricAcidMassG)} g",
                        secondaryDetailFormatted = "Or ~${formatNum(h3po485Ml)} mL of 85% H₃PO₄ (14.8 M)"
                    ),
                    ComplexComponentItem(
                        id = "acetic_acid",
                        name = "Acetic Acid (CH₃COOH)",
                        roleOrFormula = "Universal acid 3 • ${formatNum(acidMolarityEach)} M (pKa 4.76)",
                        primaryAmountFormatted = "${formatNum(aceticAcidMassG)} g",
                        secondaryDetailFormatted = "Or ~${formatNum(glacialAceticMl)} mL of glacial acetic acid (17.4 M)"
                    ),
                    ComplexComponentItem(
                        id = "naoh_titrant",
                        name = "Titrate with 0.2 M NaOH to reach target pH",
                        roleOrFormula = "Empirical titrant for pH $phFormatted",
                        primaryAmountFormatted = "~${formatVolumeMlOrL(estimatedNaohMl)}",
                        secondaryDetailFormatted = "Using ${formatNum(naohMolarity)} M NaOH (${formatNum(naohMlPer100Ml)} mL per 100 mL acid mix)"
                    )
                )

                val header = "To make $volFormatted Liters of $molFormatted M (${xFormatted}X) Britton-Robinson Buffer:"
                val summary = buildString {
                    appendLine(header)
                    appendLine(" - Boric Acid (H3BO3): ${formatNum(boricAcidMassG)} g (${formatNum(acidMolarityEach)} M)")
                    appendLine(" - Phosphoric Acid (H3PO4): ${formatNum(phosphoricAcidMassG)} g (~${formatNum(h3po485Ml)} mL of 85% H3PO4)")
                    appendLine(" - Acetic Acid (CH3COOH): ${formatNum(aceticAcidMassG)} g (~${formatNum(glacialAceticMl)} mL glacial)")
                    append("Titrate with 0.2 M NaOH to reach target pH $phFormatted (~${formatVolumeMlOrL(estimatedNaohMl)}) and top up with ultra-pure water.")
                }

                val protocol = listOf(
                    "1. Add ~70% of target volume (${formatVolumeWithUnit(volumeLiters * 0.7)}) of ultra-pure water to a beaker.",
                    "2. Dissolve ${formatNum(boricAcidMassG)} g Boric Acid, ${formatNum(phosphoricAcidMassG)} g Phosphoric Acid (~${formatNum(h3po485Ml)} mL of 85% H₃PO₄), and ${formatNum(aceticAcidMassG)} g Acetic Acid (~${formatNum(glacialAceticMl)} mL glacial).",
                    "3. Titrate with 0.2 M NaOH to reach target pH $phFormatted (empirical guide: ~${formatVolumeMlOrL(estimatedNaohMl)} of ${formatNum(naohMolarity)} M NaOH).",
                    "4. Transfer to a volumetric flask and bring to final volume (${formatVolumeWithUnit(volumeLiters)}) with ultra-pure water."
                )

                ComplexBufferCalculationResult(
                    definition = definition,
                    volumeLiters = volumeLiters,
                    targetMolarity = targetMolarity,
                    concentrationX = concentrationX,
                    equivalentXBadgeText = badgeText,
                    targetPh = targetPh,
                    isOptimalPh = isOptimal,
                    checklistHeader = header,
                    checklistSummaryText = summary,
                    components = items,
                    protocolSteps = protocol
                )
            }

            "boric_acid_phosphate", "borate_phosphate" -> {
                // Supports full pH 2.0 to 13.0 range:
                // - pH 6.0 to 9.2: Direct empirical mix of 0.2 M Boric Acid (H3BO3) and 0.2 M Sodium Phosphate (Na2HPO4).
                // - pH > 9.2 up to 13.0: High-alkaline buffering via Borate (pKa 9.24) and Phosphate 3rd dissociation (pKa3 ≈ 12.32)
                //   using 0.2 M NaOH (Strong Base) titration.
                // - pH 2.0 to < 6.0: Acidic buffering via Phosphate 1st dissociation (pKa1 ≈ 2.15) with 0.2 M H3PO4/HCl titration.
                val clampedPh = targetPh.coerceIn(2.0, 13.0)
                val phosphatePercent = interpolateTable(boricAcidPhosphatePhToPhosphatePercent, clampedPh)
                val boricAcidPercent = (100.0 - phosphatePercent).coerceAtLeast(0.0)

                val totalMl = volumeLiters * 1000.0
                val volBoricAcidMl = totalMl * (boricAcidPercent / 100.0)
                val volPhosphateMl = totalMl * (phosphatePercent / 100.0)

                val stockBoricM = 0.2 * concentrationX
                val stockPhosM = 0.2 * concentrationX

                // Solid masses of Boric Acid (H3BO3, MW 61.83) and Sodium Phosphate Dibasic (Na2HPO4, MW 141.96)
                val boricAcidG = (volBoricAcidMl / 1000.0) * stockBoricM * 61.83
                val na2hpo4G = (volPhosphateMl / 1000.0) * stockPhosM * 141.96

                val items = mutableListOf(
                    ComplexComponentItem(
                        id = "boric_acid_stock",
                        name = "${formatNum(stockBoricM)} M Boric Acid (H₃BO₃) Solution",
                        roleOrFormula = "${formatNum(boricAcidPercent)}% of base mix • Weak acid component (pKa 9.24)",
                        primaryAmountFormatted = formatVolumeMlOrL(volBoricAcidMl),
                        secondaryDetailFormatted = "Or ${formatNum(boricAcidG)} g solid Boric Acid (MW: 61.83 g/mol)"
                    ),
                    ComplexComponentItem(
                        id = "sodium_phosphate_stock",
                        name = "${formatNum(stockPhosM)} M Sodium Phosphate (Na₂HPO₄) Solution",
                        roleOrFormula = "${formatNum(phosphatePercent)}% of base mix • Phosphate component (pKa₂ 7.20, pKa₃ 12.32)",
                        primaryAmountFormatted = formatVolumeMlOrL(volPhosphateMl),
                        secondaryDetailFormatted = "Or ${formatNum(na2hpo4G)} g anhydrous Na₂HPO₄ (MW: 141.96 g/mol)"
                    )
                )

                val isHighAlkaline = clampedPh > 9.2
                val isAcidicRange = clampedPh < 6.0
                val naohMlPer100Ml = if (isHighAlkaline) {
                    interpolateTable(boricAcidPhosphateAlkalinePhToNaohMlPer100Ml, clampedPh)
                } else 0.0
                val volNaohMl = (volumeLiters * 10.0) * naohMlPer100Ml
                val naohMassG = (volNaohMl / 1000.0) * stockPhosM * 40.00

                val acidMlPer100Ml = if (isAcidicRange) {
                    interpolateTable(boricAcidPhosphateAcidicPhToAcidMlPer100Ml, clampedPh)
                } else 0.0
                val volAcidMl = (volumeLiters * 10.0) * acidMlPer100Ml

                if (isHighAlkaline) {
                    items.add(
                        ComplexComponentItem(
                            id = "naoh_titrant",
                            name = "Titrate with ${formatNum(stockPhosM)} M NaOH (Strong Base)",
                            roleOrFormula = "Alkaline titrant (H₃PO₄ pKa₃ ≈ 12.32) for pH $phFormatted",
                            primaryAmountFormatted = "~${formatVolumeMlOrL(volNaohMl)}",
                            secondaryDetailFormatted = "Or ${formatNum(naohMassG)} g solid NaOH (${formatNum(naohMlPer100Ml)} mL per 100 mL mix)"
                        )
                    )
                } else if (isAcidicRange) {
                    items.add(
                        ComplexComponentItem(
                            id = "acid_titrant",
                            name = "Titrate with ${formatNum(stockPhosM)} M H₃PO₄ / HCl",
                            roleOrFormula = "Acidic titrant (H₃PO₄ pKa₁ ≈ 2.15) for pH $phFormatted",
                            primaryAmountFormatted = "~${formatVolumeMlOrL(volAcidMl)}",
                            secondaryDetailFormatted = "${formatNum(acidMlPer100Ml)} mL per 100 mL mix to reach pH $phFormatted"
                        )
                    )
                }

                val header = "To make $volFormatted Liters of $molFormatted M (${xFormatted}X) Boric Acid-Phosphate Buffer (pH $phFormatted):"
                val summary = buildString {
                    appendLine(header)
                    appendLine(" - ${formatNum(stockBoricM)} M Boric Acid (H3BO3): ${formatVolumeMlOrL(volBoricAcidMl)} (${formatNum(boricAcidG)} g)")
                    appendLine(" - ${formatNum(stockPhosM)} M Sodium Phosphate (Na2HPO4): ${formatVolumeMlOrL(volPhosphateMl)} (${formatNum(na2hpo4G)} g)")
                    if (isHighAlkaline) {
                        appendLine(" - Titrate with ${formatNum(stockPhosM)} M NaOH: ~${formatVolumeMlOrL(volNaohMl)} (${formatNum(naohMassG)} g NaOH)")
                    } else if (isAcidicRange) {
                        appendLine(" - Titrate with ${formatNum(stockPhosM)} M H3PO4 / HCl: ~${formatVolumeMlOrL(volAcidMl)}")
                    }
                    append("Mix solutions thoroughly and verify pH $phFormatted.")
                }

                val protocol = if (isHighAlkaline) {
                    listOf(
                        "1. Stock Mix Method: Combine ${formatVolumeMlOrL(volBoricAcidMl)} of ${formatNum(stockBoricM)} M Boric Acid (H₃BO₃) solution and ${formatVolumeMlOrL(volPhosphateMl)} of ${formatNum(stockPhosM)} M Sodium Phosphate (Na₂HPO₄) solution.",
                        "2. Direct Powder Method: Dissolve ${formatNum(boricAcidG)} g Boric Acid and ${formatNum(na2hpo4G)} g anhydrous Na₂HPO₄ in ~75% ultra-pure water.",
                        "3. High-Alkaline Titration (pKa₃ ≈ 12.32): Titrate with ~${formatVolumeMlOrL(volNaohMl)} of ${formatNum(stockPhosM)} M NaOH (or add ${formatNum(naohMassG)} g solid NaOH) to reach pH $phFormatted.",
                        "4. Verify pH $phFormatted with a calibrated high-alkaline pH electrode and top up to ${formatVolumeWithUnit(volumeLiters)} with ultra-pure water."
                    )
                } else if (isAcidicRange) {
                    listOf(
                        "1. Combine ${formatVolumeMlOrL(volBoricAcidMl)} of ${formatNum(stockBoricM)} M Boric Acid (H₃BO₃) and ${formatVolumeMlOrL(volPhosphateMl)} of ${formatNum(stockPhosM)} M Sodium Phosphate (Na₂HPO₄).",
                        "2. Titrate with ~${formatVolumeMlOrL(volAcidMl)} of ${formatNum(stockPhosM)} M H₃PO₄ or HCl to reach target acidic pH $phFormatted (pKa₁ ≈ 2.15).",
                        "3. Verify pH $phFormatted with a calibrated pH meter and bring to ${formatVolumeWithUnit(volumeLiters)}."
                    )
                } else {
                    listOf(
                        "1. Stock Mix Method: Combine ${formatVolumeMlOrL(volBoricAcidMl)} of ${formatNum(stockBoricM)} M Boric Acid (H₃BO₃) solution and ${formatVolumeMlOrL(volPhosphateMl)} of ${formatNum(stockPhosM)} M Sodium Phosphate (Na₂HPO₄) solution.",
                        "2. Direct Powder Method: Dissolve ${formatNum(boricAcidG)} g Boric Acid and ${formatNum(na2hpo4G)} g anhydrous Na₂HPO₄ in ~80% ultra-pure water.",
                        "3. Mix thoroughly and verify pH $phFormatted with a calibrated pH meter.",
                        "4. Top up to ${formatVolumeWithUnit(volumeLiters)} with ultra-pure water."
                    )
                }

                val ratioNote = if (isHighAlkaline) {
                    "High-alkaline Boric Acid-Phosphate at pH $phFormatted: ${formatNum(boricAcidPercent)}% Boric Acid + ${formatNum(phosphatePercent)}% Sodium Phosphate + ~${formatVolumeMlOrL(volNaohMl)} of ${formatNum(stockPhosM)} M NaOH (pKa₃ ≈ 12.32)"
                } else {
                    "Empirical Boric Acid-Phosphate ratio at pH $phFormatted: ${formatNum(boricAcidPercent)}% Boric Acid + ${formatNum(phosphatePercent)}% Sodium Phosphate"
                }

                ComplexBufferCalculationResult(
                    definition = definition,
                    volumeLiters = volumeLiters,
                    targetMolarity = targetMolarity,
                    concentrationX = concentrationX,
                    equivalentXBadgeText = badgeText,
                    targetPh = targetPh,
                    isOptimalPh = isOptimal,
                    checklistHeader = header,
                    checklistSummaryText = summary,
                    components = items,
                    protocolSteps = protocol,
                    empiricalRatioNote = ratioNote
                )
            }

            "te" -> {
                // 1X TE Buffer (0.01 M Tris): 10 mM Tris (MW 121.14 -> 1.2114 g/L), 1 mM EDTA·Na2·2H2O (MW 372.24 -> 0.37224 g/L)
                val trisG = 1.2114 * scale
                val edtaG = 0.37224 * scale
                val trisStock1MMl = 10.0 * scale
                val edtaStock05MMl = 2.0 * scale

                val items = listOf(
                    ComplexComponentItem(
                        id = "tris_base",
                        name = "Tris Base",
                        roleOrFormula = "Primary buffer • ${formatNum(10.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(trisG)} g",
                        secondaryDetailFormatted = "Or ${formatVolumeMlOrL(trisStock1MMl)} of 1 M Tris-HCl (pH $phFormatted)"
                    ),
                    ComplexComponentItem(
                        id = "edta_na2",
                        name = "EDTA·Na₂·2H₂O",
                        roleOrFormula = "Divalent cation chelator • ${formatNum(1.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(edtaG)} g",
                        secondaryDetailFormatted = "Or ${formatVolumeMlOrL(edtaStock05MMl)} of 0.5 M EDTA (pH 8.0)"
                    )
                )

                val header = "To make $volFormatted Liters of $molFormatted M (${xFormatted}X) TE Buffer:"
                val summary = buildString {
                    appendLine(header)
                    appendLine(" - Tris Base: ${formatNum(trisG)} g (or ${formatVolumeMlOrL(trisStock1MMl)} of 1 M Tris-HCl)")
                    appendLine(" - EDTA·Na2·2H2O: ${formatNum(edtaG)} g (or ${formatVolumeMlOrL(edtaStock05MMl)} of 0.5 M EDTA)")
                    append("Adjust to pH $phFormatted and top up with ultra-pure water.")
                }

                val protocol = listOf(
                    "1. Stock Dilution Method: Combine ${formatVolumeMlOrL(trisStock1MMl)} of 1 M Tris-HCl (pH $phFormatted) and ${formatVolumeMlOrL(edtaStock05MMl)} of 0.5 M EDTA (pH 8.0) in ~80% ultra-pure water.",
                    "2. Powder Method: Dissolve ${formatNum(trisG)} g Tris Base and ${formatNum(edtaG)} g EDTA·Na₂·2H₂O in ~80% ultra-pure water and adjust to pH $phFormatted with HCl.",
                    "3. Bring to a final volume of ${formatVolumeWithUnit(volumeLiters)} with nuclease-free ultra-pure water."
                )

                ComplexBufferCalculationResult(
                    definition = definition,
                    volumeLiters = volumeLiters,
                    targetMolarity = targetMolarity,
                    concentrationX = concentrationX,
                    equivalentXBadgeText = badgeText,
                    targetPh = targetPh,
                    isOptimalPh = isOptimal,
                    checklistHeader = header,
                    checklistSummaryText = summary,
                    components = items,
                    protocolSteps = protocol
                )
            }

            "tae" -> {
                // 1X TAE (0.04 M Tris): 40 mM Tris Base (4.8456 g/L), 20 mM Glacial Acetic Acid (1.1438 mL/L or 1.201 g/L), 1 mM EDTA·Na2·2H2O (0.37224 g/L)
                // At 50X (2.0 M Tris) for 1 L: 242.28 g Tris, 57.19 mL Glacial Acetic Acid, 100 mL of 0.5 M EDTA (18.612 g)
                val trisG = 4.8456 * scale
                val glacialAceticMl = 1.1438 * scale
                val aceticG = 1.201 * scale
                val edtaG = 0.37224 * scale
                val edtaStock05MMl = 2.0 * scale

                val items = listOf(
                    ComplexComponentItem(
                        id = "tris_base",
                        name = "Tris Base",
                        roleOrFormula = "Buffering base • ${formatNum(40.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(trisG)} g",
                        secondaryDetailFormatted = "MW: 121.14 g/mol"
                    ),
                    ComplexComponentItem(
                        id = "glacial_acetic_acid",
                        name = "Glacial Acetic Acid (17.4 M)",
                        roleOrFormula = "Counter-ion acid • ${formatNum(20.0 * concentrationX)} mM",
                        primaryAmountFormatted = formatVolumeMlOrL(glacialAceticMl),
                        secondaryDetailFormatted = "Mass equivalent: ${formatNum(aceticG)} g"
                    ),
                    ComplexComponentItem(
                        id = "edta_na2",
                        name = "EDTA·Na₂·2H₂O",
                        roleOrFormula = "Mg²⁺/DNase chelator • ${formatNum(1.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(edtaG)} g",
                        secondaryDetailFormatted = "Or ${formatVolumeMlOrL(edtaStock05MMl)} of 0.5 M EDTA (pH 8.0)"
                    )
                )

                val header = "To make $volFormatted Liters of $molFormatted M (${xFormatted}X) TAE Buffer:"
                val summary = buildString {
                    appendLine(header)
                    appendLine(" - Tris Base: ${formatNum(trisG)} g")
                    appendLine(" - Glacial Acetic Acid: ${formatVolumeMlOrL(glacialAceticMl)} (${formatNum(aceticG)} g)")
                    appendLine(" - EDTA·Na2·2H2O: ${formatNum(edtaG)} g (or ${formatVolumeMlOrL(edtaStock05MMl)} of 0.5 M EDTA)")
                    append("Adjust to pH $phFormatted and top up with ultra-pure water.")
                }

                val protocol = listOf(
                    "1. Add ~75% of final volume (${formatVolumeWithUnit(volumeLiters * 0.75)}) of ultra-pure water to a beaker.",
                    "2. Add ${formatNum(trisG)} g Tris Base and ${formatVolumeMlOrL(glacialAceticMl)} of glacial acetic acid.",
                    "3. Add ${formatNum(edtaG)} g EDTA·Na₂·2H₂O (or ${formatVolumeMlOrL(edtaStock05MMl)} of 0.5 M EDTA pH 8.0).",
                    "4. Stir until dissolved, verify pH $phFormatted, and top up to ${formatVolumeWithUnit(volumeLiters)} with ultra-pure water."
                )

                ComplexBufferCalculationResult(
                    definition = definition,
                    volumeLiters = volumeLiters,
                    targetMolarity = targetMolarity,
                    concentrationX = concentrationX,
                    equivalentXBadgeText = badgeText,
                    targetPh = targetPh,
                    isOptimalPh = isOptimal,
                    checklistHeader = header,
                    checklistSummaryText = summary,
                    components = items,
                    protocolSteps = protocol
                )
            }

            "hbs" -> {
                // 1X HBS (0.02 M HEPES): 20 mM HEPES (4.766 g/L), 150 mM NaCl (8.766 g/L), 1.5 mM Na2HPO4 (0.213 g/L)
                val hepesG = 4.766 * scale
                val naclG = 8.766 * scale
                val na2hpo4G = 0.213 * scale

                val items = listOf(
                    ComplexComponentItem(
                        id = "hepes",
                        name = "HEPES (Free Acid)",
                        roleOrFormula = "Zwitterionic buffer • ${formatNum(20.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(hepesG)} g",
                        secondaryDetailFormatted = "MW: 238.30 g/mol"
                    ),
                    ComplexComponentItem(
                        id = "nacl",
                        name = "NaCl (Sodium Chloride)",
                        roleOrFormula = "Physiological saline • ${formatNum(150.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(naclG)} g",
                        secondaryDetailFormatted = "MW: 58.44 g/mol"
                    ),
                    ComplexComponentItem(
                        id = "na2hpo4",
                        name = "Na₂HPO₄ (Anhydrous)",
                        roleOrFormula = "Phosphate supplement • ${formatNum(1.5 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(na2hpo4G)} g",
                        secondaryDetailFormatted = "MW: 141.96 g/mol"
                    )
                )

                val header = "To make $volFormatted Liters of $molFormatted M (${xFormatted}X) HBS:"
                val summary = buildString {
                    appendLine(header)
                    appendLine(" - HEPES: ${formatNum(hepesG)} g")
                    appendLine(" - NaCl: ${formatNum(naclG)} g")
                    appendLine(" - Na2HPO4: ${formatNum(na2hpo4G)} g")
                    append("Adjust to pH $phFormatted and top up with ultra-pure water.")
                }

                val protocol = listOf(
                    "1. Dissolve ${formatNum(hepesG)} g HEPES, ${formatNum(naclG)} g NaCl, and ${formatNum(na2hpo4G)} g Na₂HPO₄ in ~80% ultra-pure water.",
                    "2. Carefully titrate to pH $phFormatted with 1 M NaOH (exact pH is critical for transfection applications).",
                    "3. Bring to a final volume of ${formatVolumeWithUnit(volumeLiters)} with ultra-pure water and filter-sterilize (0.22 μm)."
                )

                ComplexBufferCalculationResult(
                    definition = definition,
                    volumeLiters = volumeLiters,
                    targetMolarity = targetMolarity,
                    concentrationX = concentrationX,
                    equivalentXBadgeText = badgeText,
                    targetPh = targetPh,
                    isOptimalPh = isOptimal,
                    checklistHeader = header,
                    checklistSummaryText = summary,
                    components = items,
                    protocolSteps = protocol
                )
            }

            "tbe" -> {
                // 1X TBE (0.089 M Tris): 89 mM Tris Base (10.78 g/L), 89 mM Boric Acid (5.50 g/L), 2 mM EDTA·Na2·2H2O (0.744 g/L)
                val trisG = 10.78 * scale
                val boricG = 5.50 * scale
                val edtaG = 0.744 * scale
                val edtaStock05MMl = 4.0 * scale

                val items = listOf(
                    ComplexComponentItem(
                        id = "tris_base",
                        name = "Tris Base",
                        roleOrFormula = "Primary buffer • ${formatNum(89.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(trisG)} g",
                        secondaryDetailFormatted = "MW: 121.14 g/mol"
                    ),
                    ComplexComponentItem(
                        id = "boric_acid",
                        name = "Boric Acid (H₃BO₃)",
                        roleOrFormula = "Counter-ion acid • ${formatNum(89.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(boricG)} g",
                        secondaryDetailFormatted = "MW: 61.83 g/mol"
                    ),
                    ComplexComponentItem(
                        id = "edta_na2",
                        name = "EDTA·Na₂·2H₂O",
                        roleOrFormula = "Divalent chelator • ${formatNum(2.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(edtaG)} g",
                        secondaryDetailFormatted = "Or ${formatVolumeMlOrL(edtaStock05MMl)} of 0.5 M EDTA (pH 8.0)"
                    )
                )

                val header = "To make $volFormatted Liters of $molFormatted M (${xFormatted}X) TBE Buffer:"
                val summary = buildString {
                    appendLine(header)
                    appendLine(" - Tris Base: ${formatNum(trisG)} g")
                    appendLine(" - Boric Acid: ${formatNum(boricG)} g")
                    appendLine(" - EDTA·Na2·2H2O: ${formatNum(edtaG)} g")
                    append("Adjust to pH $phFormatted and top up with ultra-pure water.")
                }

                val protocol = listOf(
                    "1. Add ~80% of target volume (${formatVolumeWithUnit(volumeLiters * 0.8)}) of ultra-pure water to a beaker.",
                    "2. Add ${formatNum(trisG)} g Tris Base, ${formatNum(boricG)} g Boric Acid, and ${formatNum(edtaG)} g EDTA·Na₂·2H₂O.",
                    "3. Stir with gentle warming if preparing 5X or 10X stock until completely dissolved.",
                    "4. Verify pH $phFormatted and top up to ${formatVolumeWithUnit(volumeLiters)} with ultra-pure water."
                )

                ComplexBufferCalculationResult(
                    definition = definition,
                    volumeLiters = volumeLiters,
                    targetMolarity = targetMolarity,
                    concentrationX = concentrationX,
                    equivalentXBadgeText = badgeText,
                    targetPh = targetPh,
                    isOptimalPh = isOptimal,
                    checklistHeader = header,
                    checklistSummaryText = summary,
                    components = items,
                    protocolSteps = protocol
                )
            }

            "tbs" -> {
                // 1X TBS (0.05 M Tris): 50 mM Tris Base (6.057 g/L), 150 mM NaCl (8.766 g/L)
                val trisG = 6.057 * scale
                val naclG = 8.766 * scale

                val items = listOf(
                    ComplexComponentItem(
                        id = "tris_base",
                        name = "Tris Base",
                        roleOrFormula = "Primary buffer • ${formatNum(50.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(trisG)} g",
                        secondaryDetailFormatted = "MW: 121.14 g/mol"
                    ),
                    ComplexComponentItem(
                        id = "nacl",
                        name = "NaCl (Sodium Chloride)",
                        roleOrFormula = "Isotonic salt • ${formatNum(150.0 * concentrationX)} mM",
                        primaryAmountFormatted = "${formatNum(naclG)} g",
                        secondaryDetailFormatted = "MW: 58.44 g/mol"
                    )
                )

                val header = "To make $volFormatted Liters of $molFormatted M (${xFormatted}X) TBS:"
                val summary = buildString {
                    appendLine(header)
                    appendLine(" - Tris Base: ${formatNum(trisG)} g")
                    appendLine(" - NaCl: ${formatNum(naclG)} g")
                    append("Adjust to pH $phFormatted with HCl and top up with ultra-pure water.")
                }

                val protocol = listOf(
                    "1. Dissolve ${formatNum(trisG)} g Tris Base and ${formatNum(naclG)} g NaCl in ~80% ultra-pure water.",
                    "2. Adjust pH to $phFormatted using concentrated or 6 M HCl.",
                    "3. Bring to a final volume of ${formatVolumeWithUnit(volumeLiters)} with ultra-pure water."
                )

                ComplexBufferCalculationResult(
                    definition = definition,
                    volumeLiters = volumeLiters,
                    targetMolarity = targetMolarity,
                    concentrationX = concentrationX,
                    equivalentXBadgeText = badgeText,
                    targetPh = targetPh,
                    isOptimalPh = isOptimal,
                    checklistHeader = header,
                    checklistSummaryText = summary,
                    components = items,
                    protocolSteps = protocol
                )
            }

            else -> null
        }
    }

    private fun interpolateTable(table: List<Pair<Double, Double>>, x: Double): Double {
        if (table.isEmpty()) return 0.0
        if (x <= table.first().first) return table.first().second
        if (x >= table.last().first) return table.last().second

        for (i in 0 until table.size - 1) {
            val (x0, y0) = table[i]
            val (x1, y1) = table[i + 1]
            if (x in x0..x1) {
                val t = if (abs(x1 - x0) < 1e-9) 0.0 else (x - x0) / (x1 - x0)
                return y0 + t * (y1 - y0)
            }
        }
        return table.last().second
    }

    fun formatNum(value: Double): String {
        if (value == 0.0) return "0"
        val roundedInt = kotlin.math.round(value)
        if (abs(value - roundedInt) < 1e-6) {
            return roundedInt.toLong().toString()
        }
        return String.format(Locale.US, "%.3f", value).trimEnd('0').trimEnd('.')
    }

    private fun formatPh(value: Double): String {
        return String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.').let {
            if (!it.contains('.')) "$it.0" else it
        }
    }

    private fun formatVolumeMlOrL(volumeMl: Double): String {
        return if (volumeMl >= 1000.0) {
            "${formatNum(volumeMl / 1000.0)} L"
        } else {
            "${formatNum(volumeMl)} mL"
        }
    }

    private fun formatVolumeWithUnit(volumeLiters: Double): String {
        return if (volumeLiters < 1.0) {
            "${formatNum(volumeLiters * 1000.0)} mL"
        } else {
            "${formatNum(volumeLiters)} L"
        }
    }
}
