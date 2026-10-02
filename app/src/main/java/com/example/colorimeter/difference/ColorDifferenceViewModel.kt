package com.example.colorimeter.difference

import android.app.Application
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

data class DeltaEMeasurement(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val referenceColorHex: String,
    val sampleColorHex: String,
    val deltaEValue: Double,
    val timestamp: Long = System.currentTimeMillis()
)

data class ColorSlotState(
    val hex: String,
    val r: Int,
    val g: Int,
    val b: Int,
    val color: Color,
    val lab: Triple<Double, Double, Double>
)

class ColorDifferenceViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("delta_e_measurements_pref", Context.MODE_PRIVATE)

    // Default reference color: Baseline Blue (#4A90E2)
    private val _referenceState = MutableStateFlow(createSlotState("#4A90E2"))
    val referenceState: StateFlow<ColorSlotState> = _referenceState.asStateFlow()

    // Default sample color: Altered Sample (#509CEB)
    private val _sampleState = MutableStateFlow(createSlotState("#509CEB"))
    val sampleState: StateFlow<ColorSlotState> = _sampleState.asStateFlow()

    private val _deltaEResult = MutableStateFlow(computeDeltaE(_referenceState.value, _sampleState.value))
    val deltaEResult: StateFlow<ColorDifferenceMath.DeltaEResult> = _deltaEResult.asStateFlow()

    private val _savedMeasurements = MutableStateFlow<List<DeltaEMeasurement>>(loadPersistedMeasurements())
    val savedMeasurements: StateFlow<List<DeltaEMeasurement>> = _savedMeasurements.asStateFlow()

    fun updateReferenceHex(newHex: String) {
        val parsed = ColorDifferenceMath.hexToRgb(newHex) ?: return
        val newState = ColorSlotState(
            hex = ColorDifferenceMath.rgbToHex(parsed.first, parsed.second, parsed.third),
            r = parsed.first,
            g = parsed.second,
            b = parsed.third,
            color = Color(parsed.first, parsed.second, parsed.third),
            lab = ColorDifferenceMath.rgbToLab(parsed.first, parsed.second, parsed.third)
        )
        _referenceState.value = newState
        recalculate()
    }

    fun updateReferenceRgb(r: Int, g: Int, b: Int) {
        val cr = r.coerceIn(0, 255)
        val cg = g.coerceIn(0, 255)
        val cb = b.coerceIn(0, 255)
        _referenceState.value = ColorSlotState(
            hex = ColorDifferenceMath.rgbToHex(cr, cg, cb),
            r = cr,
            g = cg,
            b = cb,
            color = Color(cr, cg, cb),
            lab = ColorDifferenceMath.rgbToLab(cr, cg, cb)
        )
        recalculate()
    }

    fun updateSampleHex(newHex: String) {
        val parsed = ColorDifferenceMath.hexToRgb(newHex) ?: return
        val newState = ColorSlotState(
            hex = ColorDifferenceMath.rgbToHex(parsed.first, parsed.second, parsed.third),
            r = parsed.first,
            g = parsed.second,
            b = parsed.third,
            color = Color(parsed.first, parsed.second, parsed.third),
            lab = ColorDifferenceMath.rgbToLab(parsed.first, parsed.second, parsed.third)
        )
        _sampleState.value = newState
        recalculate()
    }

    fun updateSampleRgb(r: Int, g: Int, b: Int) {
        val cr = r.coerceIn(0, 255)
        val cg = g.coerceIn(0, 255)
        val cb = b.coerceIn(0, 255)
        _sampleState.value = ColorSlotState(
            hex = ColorDifferenceMath.rgbToHex(cr, cg, cb),
            r = cr,
            g = cg,
            b = cb,
            color = Color(cr, cg, cb),
            lab = ColorDifferenceMath.rgbToLab(cr, cg, cb)
        )
        recalculate()
    }

    fun swapColors() {
        val temp = _referenceState.value
        _referenceState.value = _sampleState.value
        _sampleState.value = temp
        recalculate()
    }

    fun applyPreset(refHex: String, sampleHex: String) {
        updateReferenceHex(refHex)
        updateSampleHex(sampleHex)
    }

    fun saveCurrentReading(title: String = "Untitled Sample") {
        val ref = _referenceState.value
        val sample = _sampleState.value
        val result = _deltaEResult.value
        val measurement = DeltaEMeasurement(
            id = System.currentTimeMillis(),
            title = title.trim().ifBlank { "Sample ${_savedMeasurements.value.size + 1}" },
            referenceColorHex = ref.hex,
            sampleColorHex = sample.hex,
            deltaEValue = result.deltaE,
            timestamp = System.currentTimeMillis()
        )
        _savedMeasurements.update { listOf(measurement) + it }
        persistMeasurements(_savedMeasurements.value)
    }

    fun deleteMeasurement(id: Long) {
        _savedMeasurements.update { list -> list.filterNot { it.id == id } }
        persistMeasurements(_savedMeasurements.value)
    }

    fun updateMeasurementTitle(id: Long, newTitle: String) {
        val trimmed = newTitle.trim().ifBlank { "Untitled Sample" }
        _savedMeasurements.update { list ->
            list.map { if (it.id == id) it.copy(title = trimmed) else it }
        }
        persistMeasurements(_savedMeasurements.value)
    }

    fun loadMeasurementIntoCalculator(measurement: DeltaEMeasurement) {
        updateReferenceHex(measurement.referenceColorHex)
        updateSampleHex(measurement.sampleColorHex)
    }

    private fun recalculate() {
        _deltaEResult.value = computeDeltaE(_referenceState.value, _sampleState.value)
    }

    private fun computeDeltaE(ref: ColorSlotState, sample: ColorSlotState): ColorDifferenceMath.DeltaEResult {
        return ColorDifferenceMath.calculateDeltaE76(ref.lab, sample.lab)
    }

    private fun createSlotState(hex: String): ColorSlotState {
        val (r, g, b) = ColorDifferenceMath.hexToRgb(hex) ?: Triple(128, 128, 128)
        return ColorSlotState(
            hex = ColorDifferenceMath.rgbToHex(r, g, b),
            r = r,
            g = g,
            b = b,
            color = Color(r, g, b),
            lab = ColorDifferenceMath.rgbToLab(r, g, b)
        )
    }

    private fun loadPersistedMeasurements(): List<DeltaEMeasurement> {
        val json = prefs.getString("saved_measurements_json", null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            val list = mutableListOf<DeltaEMeasurement>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    DeltaEMeasurement(
                        id = obj.getLong("id"),
                        title = obj.getString("title"),
                        referenceColorHex = obj.getString("referenceColorHex"),
                        sampleColorHex = obj.getString("sampleColorHex"),
                        deltaEValue = obj.getDouble("deltaEValue"),
                        timestamp = obj.getLong("timestamp")
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun persistMeasurements(list: List<DeltaEMeasurement>) {
        try {
            val array = JSONArray()
            for (m in list) {
                val obj = JSONObject().apply {
                    put("id", m.id)
                    put("title", m.title)
                    put("referenceColorHex", m.referenceColorHex)
                    put("sampleColorHex", m.sampleColorHex)
                    put("deltaEValue", m.deltaEValue)
                    put("timestamp", m.timestamp)
                }
                array.put(obj)
            }
            prefs.edit().putString("saved_measurements_json", array.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
