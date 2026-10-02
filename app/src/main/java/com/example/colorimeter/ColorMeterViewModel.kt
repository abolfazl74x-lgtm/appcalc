package com.example.colorimeter

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.ColorMeasurementDao
import com.example.data.db.ColorMeasurementEntity
import com.example.data.db.DatabaseProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max

enum class CameraLensOption(val displayName: String, val description: String) {
    BACK_STANDARD("Standard (1x)", "Primary rear sensor with standard field of view"),
    BACK_WIDE("Ultra-Wide (0.5x)", "Wide-angle lens for larger observation fields"),
    FRONT("Front Camera", "Front sensor for reflection or bench inspection"),
    MACRO("Close-Up / Macro", "High-detail close focus for small test samples")
}

data class CameraCalibrationSettings(
    val selectedLens: CameraLensOption = CameraLensOption.BACK_STANDARD,
    val brightness: Float = 0f, // -2.0 EV to +2.0 EV
    val contrast: Float = 1.0f, // 0.5x to 2.0x (1.0 = neutral)
    val colorTemperature: Float = 5500f // 2500K to 10000K, 5500K daylight neutral
)

class ColorMeterViewModel(application: Application) : AndroidViewModel(application) {

    private val dao: ColorMeasurementDao = DatabaseProvider.getDatabase(application).colorMeasurementDao()

    val savedMeasurements: StateFlow<List<ColorMeasurementEntity>> = dao.getAllMeasurements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Auto-incrementing sample counter for sequential naming (sample_1.jpg, sample_2.jpg, etc.)
    private val _sampleCounter = MutableStateFlow(1)
    val sampleCounter: StateFlow<Int> = _sampleCounter.asStateFlow()

    init {
        viewModelScope.launch {
            savedMeasurements.collect { list ->
                if (list.isNotEmpty()) {
                    _sampleCounter.value = max(_sampleCounter.value, list.size + 1)
                }
            }
        }
    }

    // Hoisted ROI and Sampling Size state preserved across recompositions
    private val _activeRoi = MutableStateFlow<RoiConfiguration>(RoiConfiguration.Circle(radius = 0.12f))
    val activeRoi: StateFlow<RoiConfiguration> = _activeRoi.asStateFlow()

    // Camera Calibration & Hardware Settings state
    private val _calibrationSettings = MutableStateFlow(CameraCalibrationSettings())
    val calibrationSettings: StateFlow<CameraCalibrationSettings> = _calibrationSettings.asStateFlow()

    fun updateSelectedLens(lens: CameraLensOption) {
        _calibrationSettings.update { it.copy(selectedLens = lens) }
    }

    fun updateBrightness(brightness: Float) {
        _calibrationSettings.update { it.copy(brightness = brightness) }
    }

    fun updateContrast(contrast: Float) {
        _calibrationSettings.update { it.copy(contrast = contrast) }
    }

    fun updateColorTemperature(colorTemp: Float) {
        _calibrationSettings.update { it.copy(colorTemperature = colorTemp) }
    }

    fun resetCalibration() {
        _calibrationSettings.value = CameraCalibrationSettings()
    }

    fun updateRoi(newRoi: RoiConfiguration) {
        _activeRoi.value = newRoi
    }

    fun updateRoiCenter(newCenter: Offset) {
        _activeRoi.value = _activeRoi.value.copyWithCenter(newCenter)
    }

    fun updateSamplingSize(newSize: Float) {
        _activeRoi.value = _activeRoi.value.copyWithSize(newSize)
    }

    /**
     * Saves measurement data alongside the safely cropped sample image file.
     * Auto-increments [sampleCounter] and returns the generated filename.
     */
    fun saveMeasurement(
        sampleName: String,
        result: ColorAnalysisResult,
        croppedBitmap: Bitmap? = null
    ): String {
        val counter = _sampleCounter.value
        val fileName = "sample_$counter.jpg"
        _sampleCounter.value = counter + 1

        var savedPath: String? = null
        if (croppedBitmap != null) {
            savedPath = SampleImageManager.saveBitmapToGalleryViaMediaStore(
                context = getApplication(),
                bitmap = croppedBitmap,
                fileName = fileName
            )
        }

        viewModelScope.launch {
            val title = sampleName.trim().ifBlank { "Sample $counter" }
            val entity = ColorMeasurementEntity(
                sampleName = title,
                hex = result.hex,
                red = result.rgb.first,
                green = result.rgb.second,
                blue = result.rgb.third,
                hue = result.hsv.first,
                saturation = result.hsv.second,
                value = result.hsv.third,
                cyan = result.cmyk.first,
                magenta = result.cmyk.second,
                yellow = result.cmyk.third,
                black = result.cmyk.fourth,
                cielabL = result.lab.first,
                cielabA = result.lab.second,
                cielabB = result.lab.third,
                timestamp = System.currentTimeMillis(),
                imagePath = savedPath
            )
            dao.insert(entity)
        }

        return fileName
    }

    fun saveCurrentReading(sampleName: String, result: ColorAnalysisResult) {
        saveMeasurement(sampleName, result, null)
    }

    fun deleteMeasurement(id: Long) {
        viewModelScope.launch {
            dao.deleteById(id)
        }
    }

    fun clearAllMeasurements() {
        viewModelScope.launch {
            dao.clearAll()
        }
    }
}
