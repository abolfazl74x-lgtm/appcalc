package com.example.ui.calculators.calibration

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

class CalibrationViewModel : ViewModel() {

    private val _standardPoints = MutableStateFlow<List<DataPoint>>(emptyList())
    val standardPoints: StateFlow<List<DataPoint>> = _standardPoints.asStateFlow()

    private val _unknownSamples = MutableStateFlow<List<UnknownSample>>(emptyList())
    val unknownSamples: StateFlow<List<UnknownSample>> = _unknownSamples.asStateFlow()

    private val _regressionResult = MutableStateFlow<RegressionResult?>(null)
    val regressionResult: StateFlow<RegressionResult?> = _regressionResult.asStateFlow()

    private val _inputPointX = MutableStateFlow("")
    val inputPointX: StateFlow<String> = _inputPointX.asStateFlow()

    private val _inputPointY = MutableStateFlow("")
    val inputPointY: StateFlow<String> = _inputPointY.asStateFlow()

    private val _inputUnknownY = MutableStateFlow("")
    val inputUnknownY: StateFlow<String> = _inputUnknownY.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        // Load an initial illustrative standard curve for instant visualization
        loadExampleData()
    }

    fun setInputPointX(value: String) {
        if (value.isEmpty() || value.matches(Regex("^-?\\d*\\.?\\d*$"))) {
            _inputPointX.value = value
            _errorMessage.value = null
        }
    }

    fun setInputPointY(value: String) {
        if (value.isEmpty() || value.matches(Regex("^-?\\d*\\.?\\d*$"))) {
            _inputPointY.value = value
            _errorMessage.value = null
        }
    }

    fun setInputUnknownY(value: String) {
        if (value.isEmpty() || value.matches(Regex("^-?\\d*\\.?\\d*$"))) {
            _inputUnknownY.value = value
            _errorMessage.value = null
        }
    }

    fun addPointFromInput() {
        val xVal = _inputPointX.value.toDoubleOrNull()
        val yVal = _inputPointY.value.toDoubleOrNull()

        if (xVal == null || yVal == null) {
            _errorMessage.value = "Please enter valid numbers for both X and Y."
            return
        }

        addStandardPoint(xVal, yVal)
        _inputPointX.value = ""
        _inputPointY.value = ""
        _errorMessage.value = null
    }

    fun addStandardPoint(x: Double, y: Double) {
        val updated = _standardPoints.value + DataPoint(x = x, y = y)
        // Sort points by concentration (X) for cleaner table & graph traversal
        _standardPoints.value = updated.sortedBy { it.x }
        recalculate()
    }

    fun removeStandardPoint(id: String) {
        _standardPoints.value = _standardPoints.value.filter { it.id != id }
        recalculate()
    }

    fun clearStandardPoints() {
        _standardPoints.value = emptyList()
        recalculate()
    }

    fun addUnknownSampleFromInput() {
        val yVal = _inputUnknownY.value.toDoubleOrNull()
        if (yVal == null) {
            _errorMessage.value = "Please enter a valid response (Y) value."
            return
        }

        addUnknownSample(yVal)
        _inputUnknownY.value = ""
        _errorMessage.value = null
    }

    fun addUnknownSample(responseY: Double) {
        val regression = _regressionResult.value
        val calculatedX = if (regression != null && regression.slope != 0.0) {
            (responseY - regression.intercept) / regression.slope
        } else {
            null
        }

        _unknownSamples.value = _unknownSamples.value + UnknownSample(
            responseY = responseY,
            calculatedX = calculatedX
        )
    }

    fun removeUnknownSample(id: String) {
        _unknownSamples.value = _unknownSamples.value.filter { it.id != id }
    }

    fun clearUnknownSamples() {
        _unknownSamples.value = emptyList()
    }

    fun loadExampleData() {
        // Standard protein assay calibration curve (e.g. BSA at 595 nm)
        val examplePoints = listOf(
            DataPoint(x = 0.0, y = 0.045),
            DataPoint(x = 20.0, y = 0.225),
            DataPoint(x = 40.0, y = 0.410),
            DataPoint(x = 60.0, y = 0.605),
            DataPoint(x = 80.0, y = 0.795),
            DataPoint(x = 100.0, y = 0.990)
        )
        _standardPoints.value = examplePoints.sortedBy { it.x }

        // Example unknowns
        _unknownSamples.value = listOf(
            UnknownSample(responseY = 0.315),
            UnknownSample(responseY = 0.710)
        )

        recalculate()
    }

    private fun recalculate() {
        val points = _standardPoints.value
        if (points.size < 2) {
            _regressionResult.value = null
            updateUnknownsWithRegression(null)
            return
        }

        val n = points.size.toDouble()
        val meanX = points.map { it.x }.average()
        val meanY = points.map { it.y }.average()

        var ssXX = 0.0
        var ssYY = 0.0
        var ssXY = 0.0

        for (p in points) {
            val dx = p.x - meanX
            val dy = p.y - meanY
            ssXX += dx * dx
            ssYY += dy * dy
            ssXY += dx * dy
        }

        if (ssXX == 0.0) {
            // Degenerate case: all X are identical
            _regressionResult.value = null
            updateUnknownsWithRegression(null)
            return
        }

        val slope = ssXY / ssXX
        val intercept = meanY - (slope * meanX)

        val rSquared = if (ssXX > 0.0 && ssYY > 0.0) {
            val r = (ssXY * ssXY) / (ssXX * ssYY)
            r.coerceIn(0.0, 1.0)
        } else if (ssYY == 0.0) {
            1.0 // Flat horizontal line with zero variance in Y
        } else {
            0.0
        }

        val result = RegressionResult(
            slope = slope,
            intercept = intercept,
            rSquared = rSquared,
            count = points.size
        )

        _regressionResult.value = result
        updateUnknownsWithRegression(result)
    }

    private fun updateUnknownsWithRegression(regression: RegressionResult?) {
        val currentUnknowns = _unknownSamples.value
        _unknownSamples.value = currentUnknowns.map { unknown ->
            val calcX = if (regression != null && regression.slope != 0.0) {
                (unknown.responseY - regression.intercept) / regression.slope
            } else {
                null
            }
            unknown.copy(calculatedX = calcX)
        }
    }

    companion object {
        fun formatNumber(value: Double, decimals: Int = 4): String {
            val absVal = abs(value)
            val symbols = DecimalFormatSymbols(Locale.US)
            return if ((absVal >= 10000.0 || (absVal < 0.001 && absVal > 0.0))) {
                DecimalFormat("0.###E0", symbols).format(value)
            } else {
                val pattern = "#,##0." + "#".repeat(decimals)
                DecimalFormat(pattern, symbols).format(value)
            }
        }
    }
}
