package com.example.ui.calculators.phadjuster

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class TargetPhAdjusterUiState(
    val isBuffered: Boolean = false,
    val bufferName: String? = null,
    val bufferPkaInput: String = "7.20",
    val bufferMolarityInput: String = "0.10",
    val initialVolumeInput: String = "100.0",
    val initialPhInput: String = "7.00",
    val targetPhInput: String = "4.00",
    val stockMolarityInput: String = "1.00",
    val nominalStockMolarityInput: String = "1.00",
    val actualVolumeUsedInput: String = "",
    val actualVolumeError: String? = null,
    val calibrationInfo: StockCalibrationInfo? = null,
    val result: TargetPhAdjustmentResult? = null,
    val initialVolumeError: String? = null,
    val initialPhError: String? = null,
    val targetPhError: String? = null,
    val stockMolarityError: String? = null,
    val bufferPkaError: String? = null,
    val bufferMolarityError: String? = null
)

class TargetPhAdjusterViewModel : ViewModel() {

    private var prefs: SharedPreferences? = null

    private val _uiState = MutableStateFlow(TargetPhAdjusterUiState())
    val uiState: StateFlow<TargetPhAdjusterUiState> = _uiState.asStateFlow()

    init {
        recalculate()
    }

    fun attachPreferences(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            loadSavedCalibrationIfPresent()
        }
    }

    private fun loadSavedCalibrationIfPresent() {
        val sp = prefs ?: return
        val hasCalibration = sp.getBoolean(KEY_HAS_CALIBRATION, false)
        if (!hasCalibration) return
        val calibratedM = sp.getString(KEY_CALIBRATED_MOLARITY, null)?.toDoubleOrNull() ?: return
        val previousM = sp.getString(KEY_PREVIOUS_MOLARITY, null)?.toDoubleOrNull() ?: calibratedM
        val factor = sp.getString(KEY_CORRECTION_FACTOR, null)?.toDoubleOrNull() ?: 1.0
        val actualVolMl = sp.getString(KEY_ACTUAL_VOLUME_ML, null)?.toDoubleOrNull() ?: 1.0
        val nominalInput = sp.getString(KEY_NOMINAL_INPUT, String.format(Locale.US, "%.2f", previousM))
            ?: String.format(Locale.US, "%.2f", previousM)
        val stockInput = sp.getString(KEY_STOCK_INPUT, String.format(Locale.US, "%.3f", calibratedM))
            ?: String.format(Locale.US, "%.3f", calibratedM)

        val restoredInfo = StockCalibrationInfo(
            calibratedMolarity = calibratedM,
            previousMolarity = previousM,
            correctionFactor = factor,
            actualVolumeMl = actualVolMl
        )
        _uiState.update {
            it.copy(
                stockMolarityInput = stockInput,
                nominalStockMolarityInput = nominalInput,
                calibrationInfo = restoredInfo
            )
        }
        recalculate()
    }

    private fun saveCalibrationToPreferences(
        calibInfo: StockCalibrationInfo?,
        stockInput: String,
        nominalInput: String
    ) {
        val sp = prefs ?: return
        if (calibInfo == null) {
            sp.edit()
                .putBoolean(KEY_HAS_CALIBRATION, false)
                .remove(KEY_CALIBRATED_MOLARITY)
                .remove(KEY_PREVIOUS_MOLARITY)
                .remove(KEY_CORRECTION_FACTOR)
                .remove(KEY_ACTUAL_VOLUME_ML)
                .putString(KEY_STOCK_INPUT, stockInput)
                .putString(KEY_NOMINAL_INPUT, nominalInput)
                .apply()
        } else {
            sp.edit()
                .putBoolean(KEY_HAS_CALIBRATION, true)
                .putString(KEY_CALIBRATED_MOLARITY, calibInfo.calibratedMolarity.toString())
                .putString(KEY_PREVIOUS_MOLARITY, calibInfo.previousMolarity.toString())
                .putString(KEY_CORRECTION_FACTOR, calibInfo.correctionFactor.toString())
                .putString(KEY_ACTUAL_VOLUME_ML, calibInfo.actualVolumeMl.toString())
                .putString(KEY_STOCK_INPUT, stockInput)
                .putString(KEY_NOMINAL_INPUT, nominalInput)
                .putLong(KEY_CALIBRATED_TIMESTAMP, System.currentTimeMillis())
                .apply()
        }
    }

    companion object {
        const val PREFS_NAME = "target_ph_adjuster_prefs"
        const val KEY_HAS_CALIBRATION = "has_empirical_calibration"
        const val KEY_CALIBRATED_MOLARITY = "calibrated_molarity"
        const val KEY_PREVIOUS_MOLARITY = "previous_molarity"
        const val KEY_CORRECTION_FACTOR = "correction_factor"
        const val KEY_ACTUAL_VOLUME_ML = "actual_volume_ml"
        const val KEY_STOCK_INPUT = "stock_molarity_input"
        const val KEY_NOMINAL_INPUT = "nominal_stock_molarity_input"
        const val KEY_CALIBRATED_TIMESTAMP = "calibrated_timestamp"
    }

    fun setFromNavigation(
        isBuffered: Boolean,
        bufferName: String?,
        pKa: Double?,
        initialPh: Double?,
        bufferMolarity: Double?,
        initialVolumeMl: Double?
    ) {
        _uiState.update { current ->
            current.copy(
                isBuffered = isBuffered,
                bufferName = bufferName ?: current.bufferName,
                bufferPkaInput = pKa?.let { String.format(Locale.US, "%.2f", it) } ?: current.bufferPkaInput,
                initialPhInput = initialPh?.let { String.format(Locale.US, "%.2f", it) } ?: current.initialPhInput,
                targetPhInput = initialPh?.let {
                    String.format(Locale.US, "%.2f", it + 0.20)
                } ?: current.targetPhInput,
                bufferMolarityInput = bufferMolarity?.let { String.format(Locale.US, "%.3f", it) } ?: current.bufferMolarityInput,
                initialVolumeInput = initialVolumeMl?.let {
                    if (it % 1.0 == 0.0) it.toInt().toString() else String.format(Locale.US, "%.1f", it)
                } ?: current.initialVolumeInput
            )
        }
        recalculate()
    }

    fun onModeToggle(isBuffered: Boolean) {
        _uiState.update { it.copy(isBuffered = isBuffered, actualVolumeError = null) }
        recalculate()
    }

    fun onBufferPkaChange(input: String) {
        _uiState.update { it.copy(bufferPkaInput = input) }
        recalculate()
    }

    fun onBufferMolarityChange(input: String) {
        _uiState.update { it.copy(bufferMolarityInput = input) }
        recalculate()
    }

    fun onInitialVolumeChange(input: String) {
        _uiState.update { it.copy(initialVolumeInput = input) }
        recalculate()
    }

    fun onInitialPhChange(input: String) {
        _uiState.update { it.copy(initialPhInput = input) }
        recalculate()
    }

    fun onTargetPhChange(input: String) {
        _uiState.update { it.copy(targetPhInput = input) }
        recalculate()
    }

    fun onStockMolarityChange(input: String) {
        _uiState.update {
            it.copy(
                stockMolarityInput = input,
                nominalStockMolarityInput = input,
                calibrationInfo = null
            )
        }
        saveCalibrationToPreferences(null, input, input)
        recalculate()
    }

    fun onActualVolumeUsedChange(input: String) {
        _uiState.update {
            it.copy(
                actualVolumeUsedInput = input,
                actualVolumeError = null
            )
        }
    }

    /**
     * Empirical Stock Calibration (In-situ Standardization):
     * Back-calculates the true stock concentration from the actual volume used to reach target pH,
     * updates the Stock Solution Concentration field (3 decimal places), and stores the calibration badge.
     */
    fun calibrateStockMolarity(isInputInMicroliters: Boolean? = null) {
        val state = _uiState.value
        val currentResult = state.result
        if (currentResult == null || currentResult.errorMessage != null || currentResult.volumeMl <= 0.0) {
            _uiState.update { it.copy(actualVolumeError = "Calculate a valid adjustment volume first") }
            return
        }

        val rawVal = state.actualVolumeUsedInput.trim().toDoubleOrNull()
        if (rawVal == null || rawVal <= 0.0) {
            _uiState.update { it.copy(actualVolumeError = "Enter an actual volume > 0") }
            return
        }

        val useMicroliters = isInputInMicroliters ?: (currentResult.volumeMl < 1.0)
        val actualVolumeMl = if (useMicroliters) rawVal / 1000.0 else rawVal

        val previousReferenceMolarity = state.nominalStockMolarityInput.toDoubleOrNull()
            ?: currentResult.stockMolarity

        val calibResult = TargetPhAdjusterEngine.calculateEmpiricalStockCalibration(
            currentResult = currentResult,
            actualVolumeMl = actualVolumeMl,
            referenceStockMolarity = previousReferenceMolarity
        )

        if (calibResult == null) {
            _uiState.update {
                it.copy(actualVolumeError = "Unable to calibrate with the provided volume (invalid stoichiometry).")
            }
            return
        }

        val formattedActualMolarity = String.format(Locale.US, "%.3f", calibResult.calibratedMolarity)
        val savedNominal = if (state.calibrationInfo == null) state.stockMolarityInput else state.nominalStockMolarityInput

        _uiState.update {
            it.copy(
                stockMolarityInput = formattedActualMolarity,
                nominalStockMolarityInput = savedNominal,
                calibrationInfo = calibResult,
                actualVolumeUsedInput = "",
                actualVolumeError = null
            )
        }
        saveCalibrationToPreferences(calibResult, formattedActualMolarity, savedNominal)
        recalculate()
    }

    /**
     * Resets the calibrated stock concentration back to the nominal bottle concentration
     * when switching to a fresh reagent bottle.
     */
    fun resetStockCalibration() {
        val nominal = _uiState.value.nominalStockMolarityInput
        _uiState.update {
            it.copy(
                stockMolarityInput = it.nominalStockMolarityInput,
                calibrationInfo = null,
                actualVolumeUsedInput = "",
                actualVolumeError = null
            )
        }
        saveCalibrationToPreferences(null, nominal, nominal)
        recalculate()
    }

    fun applyPreset(
        initialVol: Double,
        initialPh: Double,
        targetPh: Double,
        stockM: Double
    ) {
        val formattedStock = String.format(Locale.US, "%.2f", stockM)
        _uiState.update {
            it.copy(
                isBuffered = false,
                initialVolumeInput = if (initialVol % 1.0 == 0.0) initialVol.toInt().toString() else initialVol.toString(),
                initialPhInput = String.format(Locale.US, "%.2f", initialPh),
                targetPhInput = String.format(Locale.US, "%.2f", targetPh),
                stockMolarityInput = formattedStock,
                nominalStockMolarityInput = formattedStock,
                calibrationInfo = null,
                actualVolumeUsedInput = "",
                actualVolumeError = null
            )
        }
        recalculate()
    }

    fun applyBufferPreset(
        name: String,
        pKa: Double,
        initialPh: Double,
        targetPh: Double,
        bufferM: Double,
        initialVol: Double,
        stockM: Double
    ) {
        val formattedStock = String.format(Locale.US, "%.2f", stockM)
        _uiState.update {
            it.copy(
                isBuffered = true,
                bufferName = name,
                bufferPkaInput = String.format(Locale.US, "%.2f", pKa),
                initialPhInput = String.format(Locale.US, "%.2f", initialPh),
                targetPhInput = String.format(Locale.US, "%.2f", targetPh),
                bufferMolarityInput = String.format(Locale.US, "%.3f", bufferM),
                initialVolumeInput = if (initialVol % 1.0 == 0.0) initialVol.toInt().toString() else initialVol.toString(),
                stockMolarityInput = formattedStock,
                nominalStockMolarityInput = formattedStock,
                calibrationInfo = null,
                actualVolumeUsedInput = "",
                actualVolumeError = null
            )
        }
        recalculate()
    }

    fun resetDefaults() {
        _uiState.value = TargetPhAdjusterUiState()
        recalculate()
    }

    private fun recalculate() {
        val state = _uiState.value

        var volError: String? = null
        var initPhError: String? = null
        var tgtPhError: String? = null
        var stockError: String? = null
        var pkaError: String? = null
        var bufMolarityError: String? = null

        val volume = state.initialVolumeInput.toDoubleOrNull()
        if (volume == null || volume <= 0.0) {
            volError = "Enter volume > 0 mL"
        }

        val initPh = state.initialPhInput.toDoubleOrNull()
        if (initPh == null || initPh < 0.0 || initPh > 14.0) {
            initPhError = "pH must be between 0.0 and 14.0"
        }

        val targetPh = state.targetPhInput.toDoubleOrNull()
        if (targetPh == null || targetPh < 0.0 || targetPh > 14.0) {
            tgtPhError = "pH must be between 0.0 and 14.0"
        }

        val stockM = state.stockMolarityInput.toDoubleOrNull()
        if (stockM == null || stockM <= 0.0) {
            stockError = "Enter molarity > 0 M"
        }

        val bufPka = if (state.isBuffered) state.bufferPkaInput.toDoubleOrNull() else null
        if (state.isBuffered && (bufPka == null || bufPka < 0.0 || bufPka > 14.0)) {
            pkaError = "pKa must be between 0.0 and 14.0"
        }

        val bufM = if (state.isBuffered) state.bufferMolarityInput.toDoubleOrNull() else null
        if (state.isBuffered && (bufM == null || bufM <= 0.0)) {
            bufMolarityError = "Enter buffer molarity > 0 M"
        }

        val hasError = volError != null || initPhError != null || tgtPhError != null ||
            stockError != null || pkaError != null || bufMolarityError != null

        val calculatedResult = if (!hasError && volume != null && initPh != null && targetPh != null && stockM != null) {
            if (state.isBuffered && bufPka != null && bufM != null) {
                TargetPhAdjusterEngine.calculateBufferedAdjustment(
                    initialVolumeMl = volume,
                    initialPh = initPh,
                    targetPh = targetPh,
                    stockMolarity = stockM,
                    bufferPka = bufPka,
                    bufferMolarity = bufM,
                    bufferName = state.bufferName
                )
            } else {
                TargetPhAdjusterEngine.calculateAdjustment(
                    initialVolumeMl = volume,
                    initialPh = initPh,
                    targetPh = targetPh,
                    stockMolarity = stockM
                )
            }
        } else {
            null
        }

        _uiState.update {
            it.copy(
                initialVolumeError = volError,
                initialPhError = initPhError,
                targetPhError = tgtPhError,
                stockMolarityError = stockError,
                bufferPkaError = pkaError,
                bufferMolarityError = bufMolarityError,
                result = calculatedResult
            )
        }
    }
}
