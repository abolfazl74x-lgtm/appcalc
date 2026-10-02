package com.example.colorimeter

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraCalibrationScreen(
    onBack: () -> Unit,
    viewModel: ColorMeterViewModel
) {
    BackHandler { onBack() }

    val calibration by viewModel.calibrationSettings.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Camera Calibration",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Hardware sensor & white balance tuning",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("calibration_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Colorimeter"
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { viewModel.resetCalibration() },
                        modifier = Modifier.testTag("reset_calibration_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Live Calibration Response Preview Card
            CalibrationPreviewCard(calibration = calibration)

            // 2. Optical Sensor / Lens Selection
            LensSelectionSection(
                selectedLens = calibration.selectedLens,
                onLensSelected = { viewModel.updateSelectedLens(it) }
            )

            // 3. Sensor Brightness (Exposure Compensation EV)
            BrightnessCalibrationSection(
                brightness = calibration.brightness,
                onBrightnessChanged = { viewModel.updateBrightness(it) }
            )

            // 4. Tone Contrast
            ContrastCalibrationSection(
                contrast = calibration.contrast,
                onContrastChanged = { viewModel.updateContrast(it) }
            )

            // 5. White Balance & Color Temperature
            ColorTemperatureSection(
                colorTemperature = calibration.colorTemperature,
                onTemperatureChanged = { viewModel.updateColorTemperature(it) }
            )

            // Information notice
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Calibration parameters are bound directly to CameraX hardware controls (CameraControl.setExposureCompensationIndex, Camera2Interop AWB) and apply live to color extraction.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CalibrationPreviewCard(calibration: CameraCalibrationSettings) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calibration_preview_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Calibration Response Preview",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${calibration.selectedLens.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Simulated standard test swatches with calibration adjustment
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp)),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val baseColors = listOf(
                    Color(0xFF808080), // 18% Neutral Gray
                    Color(0xFFE0E0E0), // White
                    Color(0xFFE53935), // Red
                    Color(0xFF43A047), // Green
                    Color(0xFF1E88E5), // Blue
                    Color(0xFFFDD835)  // Yellow
                )

                baseColors.forEach { base ->
                    // Apply visual simulation of contrast, brightness, and temperature
                    val adjusted = simulateColorAdjustment(
                        base = base,
                        brightness = calibration.brightness,
                        contrast = calibration.contrast,
                        colorTemp = calibration.colorTemperature
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(adjusted)
                            .border(0.5.dp, Color.Black.copy(alpha = 0.15f))
                    )
                }
            }

            // Quick live readouts row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricChip(
                    label = "Exposure",
                    value = String.format(Locale.US, "%+.1f EV", calibration.brightness)
                )
                MetricChip(
                    label = "Contrast",
                    value = String.format(Locale.US, "%.2fx", calibration.contrast)
                )
                MetricChip(
                    label = "White Balance",
                    value = "${calibration.colorTemperature.roundToInt()} K"
                )
            }
        }
    }
}

@Composable
private fun MetricChip(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LensSelectionSection(
    selectedLens: CameraLensOption,
    onLensSelected: (CameraLensOption) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Camera Sensor / Lens",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = selectedLens.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Segmented options
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lens_selector_row")
            ) {
                CameraLensOption.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = selectedLens == option,
                        onClick = { onLensSelected(option) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = CameraLensOption.entries.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        Text(
                            text = when (option) {
                                CameraLensOption.BACK_STANDARD -> "1x"
                                CameraLensOption.BACK_WIDE -> "0.5x"
                                CameraLensOption.FRONT -> "Front"
                                CameraLensOption.MACRO -> "Macro"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrightnessCalibrationSection(
    brightness: Float,
    onBrightnessChanged: (Float) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sensor Brightness (Exposure EV)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = String.format(Locale.US, "%+.1f EV", brightness),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "Controls CameraControl.setExposureCompensationIndex to counter over/underexposure in dark hoods or bright sunlight.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Slider(
                value = brightness,
                onValueChange = onBrightnessChanged,
                valueRange = -2.0f..2.0f,
                steps = 39, // 0.1 EV increments
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("brightness_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("-2.0 EV", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("0.0 EV (Neutral)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("+2.0 EV", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Quick preset chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                FilterChip(
                    selected = brightness == -1.0f,
                    onClick = { onBrightnessChanged(-1.0f) },
                    label = { Text("-1.0 EV") }
                )
                FilterChip(
                    selected = brightness == 0.0f,
                    onClick = { onBrightnessChanged(0.0f) },
                    label = { Text("0.0 EV (Default)") }
                )
                FilterChip(
                    selected = brightness == 1.0f,
                    onClick = { onBrightnessChanged(1.0f) },
                    label = { Text("+1.0 EV") }
                )
            }
        }
    }
}

@Composable
private fun ContrastCalibrationSection(
    contrast: Float,
    onContrastChanged: (Float) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tone Contrast",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = String.format(Locale.US, "%.2fx", contrast),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "Modulates sensor tone map gamma curve to enhance subtle chromatic differences across sample boundaries.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Slider(
                value = contrast,
                onValueChange = onContrastChanged,
                valueRange = 0.5f..2.0f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("contrast_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("0.50x (Soft)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("1.00x (Neutral)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("2.00x (Vivid)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Quick preset chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                FilterChip(
                    selected = (contrast - 0.8f) in -0.05f..0.05f,
                    onClick = { onContrastChanged(0.8f) },
                    label = { Text("0.80x") }
                )
                FilterChip(
                    selected = (contrast - 1.0f) in -0.05f..0.05f,
                    onClick = { onContrastChanged(1.0f) },
                    label = { Text("1.00x (Default)") }
                )
                FilterChip(
                    selected = (contrast - 1.3f) in -0.05f..0.05f,
                    onClick = { onContrastChanged(1.3f) },
                    label = { Text("1.30x") }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorTemperatureSection(
    colorTemperature: Float,
    onTemperatureChanged: (Float) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "White Balance / Temperature",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${colorTemperature.roundToInt()} K",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "Compensates for warm artificial lighting or cool blue outdoor skylight via Camera2 AWB parameters.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Slider(
                value = colorTemperature,
                onValueChange = onTemperatureChanged,
                valueRange = 2500f..10000f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("temp_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("2500K (Warm)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("5500K (D55)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("10000K (Cool)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Text(
                text = "Standard Illuminant Presets:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            // Illuminant presets
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val presets = listOf(
                    Pair(2800f, "Tungsten (2800K)"),
                    Pair(4000f, "Fluorescent (4000K)"),
                    Pair(5500f, "Daylight (5500K)"),
                    Pair(6500f, "Cloudy (6500K)"),
                    Pair(8000f, "Shade (8000K)")
                )

                presets.forEach { (temp, label) ->
                    val isSelected = (colorTemperature - temp) in -100f..100f
                    FilterChip(
                        selected = isSelected,
                        onClick = { onTemperatureChanged(temp) },
                        label = { Text(label, fontSize = 11.sp) },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null
                    )
                }
            }
        }
    }
}

/**
 * Simulates how the calibrated contrast, brightness, and color temperature
 * transform a baseline RGB color swatch in real time.
 */
private fun simulateColorAdjustment(
    base: Color,
    brightness: Float,
    contrast: Float,
    colorTemp: Float
): Color {
    // 1. Contrast adjustment around neutral 0.5
    var r = (base.red - 0.5f) * contrast + 0.5f
    var g = (base.green - 0.5f) * contrast + 0.5f
    var b = (base.blue - 0.5f) * contrast + 0.5f

    // 2. Brightness translation
    val bOffset = brightness * 0.12f
    r += bOffset
    g += bOffset
    b += bOffset

    // 3. Temperature shift (5500K neutral)
    val tempShift = ((colorTemp - 5500f) / 4500f).coerceIn(-1f, 1f)
    if (tempShift < 0) {
        // Warmer: boost red, suppress blue
        r += (-tempShift * 0.10f)
        b -= (-tempShift * 0.10f)
    } else {
        // Cooler: boost blue, suppress red
        b += (tempShift * 0.10f)
        r -= (tempShift * 0.10f)
    }

    return Color(
        red = r.coerceIn(0f, 1f),
        green = g.coerceIn(0f, 1f),
        blue = b.coerceIn(0f, 1f),
        alpha = base.alpha
    )
}
