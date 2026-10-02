package com.example.ui.calculators.ruler

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import com.example.ui.components.MeasurementCanvasView
import com.example.ui.components.MeasurementMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.filled.Share
import com.example.ui.utils.ShareUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DigitalRulerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var selectedMode by remember { mutableStateOf(MeasurementMode.LINE) }
    var currentLengthMm by remember { mutableStateOf<Float?>(null) }
    var currentAreaMm2 by remember { mutableStateOf<Float?>(null) }
    var resetMaskTrigger by remember { mutableIntStateOf(0) }
    
    var backgroundImageBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var customPixelsPerMm by remember { mutableStateOf<Float?>(null) }
    var showCalibrationDialog by remember { mutableStateOf(false) }
    var pendingCalibrationPixelDistance by remember { mutableStateOf(0f) }
    var calibrationInputValue by remember { mutableStateOf("") }
    
    var isAxisLocked by remember { mutableStateOf(false) }
    var imageRotation by remember { mutableFloatStateOf(0f) }
    var selectedUnit by remember { mutableStateOf("mm") }
    
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                try {
                    context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (e: Exception) {}
                
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                // Ensure the bitmap is mutable and uses a standard config if needed
                backgroundImageBitmap = bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, true)
                selectedMode = MeasurementMode.CALIBRATE
            }
        }
    )

    if (showCalibrationDialog) {
        AlertDialog(
            onDismissRequest = { showCalibrationDialog = false },
            title = { Text("Calibrate Image") },
            text = {
                Column {
                    Text("Enter the real-world length of the line you just drew:")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = calibrationInputValue,
                        onValueChange = { calibrationInputValue = it },
                        label = { Text("Length") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("Select Unit:")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("nm", "μm", "mm", "cm").forEach { unit ->
                            FilterChip(
                                selected = selectedUnit == unit,
                                onClick = { selectedUnit = unit },
                                label = { Text(unit) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val lengthMm = calibrationInputValue.toFloatOrNull()
                    if (lengthMm != null && lengthMm > 0) {
                        customPixelsPerMm = pendingCalibrationPixelDistance / lengthMm
                        showCalibrationDialog = false
                        selectedMode = MeasurementMode.LINE // switch back to normal measurement
                    }
                }) { Text("Calibrate") }
            },
            dismissButton = {
                TextButton(onClick = { showCalibrationDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Digital Ruler") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        imagePickerLauncher.launch(
                            androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = "Load Image")
                    }
                    if (selectedMode == MeasurementMode.MASK_ERASER) {
                        IconButton(onClick = { 
                            resetMaskTrigger++
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset Mask")
                        }
                    }
                    IconButton(onClick = { 
                        ShareUtils.shareMeasurementResult(
                            context = context,
                            mode = selectedMode.name,
                            lengthMm = currentLengthMm,
                            areaMm2 = currentAreaMm2
                        )
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 0.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                    if (backgroundImageBitmap != null) {
                        FilterChip(
                            selected = false,
                            onClick = { imageRotation = (imageRotation + 90f) % 360f },
                            label = { Text("Rotate") },
                            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = "Rotate", modifier = Modifier.size(18.dp)) }
                        )
                        FilterChip(
                            selected = selectedMode == MeasurementMode.CALIBRATE,
                            onClick = { selectedMode = MeasurementMode.CALIBRATE },
                            label = { Text("Calibrate") }
                        )
                    }
                    if (selectedMode == MeasurementMode.LINE) {
                        FilterChip(
                            selected = isAxisLocked,
                            onClick = { isAxisLocked = !isAxisLocked },
                            label = { Text("Lock Axis") },
                            leadingIcon = { 
                                Icon(
                                    imageVector = if (isAxisLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = "Lock Axis",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                    FilterChip(
                        selected = selectedMode == MeasurementMode.LINE,
                        onClick = { selectedMode = MeasurementMode.LINE },
                        label = { Text("Line") }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    FilterChip(
                        selected = selectedMode == MeasurementMode.CIRCLE,
                        onClick = { selectedMode = MeasurementMode.CIRCLE },
                        label = { Text("Circle") }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    FilterChip(
                        selected = selectedMode == MeasurementMode.MASK_ERASER,
                        onClick = { selectedMode = MeasurementMode.MASK_ERASER },
                        label = { Text("Eraser") }
                    )
                }

            Text(
                text = when (selectedMode) {
                    MeasurementMode.LINE -> "Drag to measure length."
                    MeasurementMode.CIRCLE -> "Drag from center to measure radius/area."
                    MeasurementMode.MASK_ERASER -> "Erase the mask around the object."
                    MeasurementMode.CALIBRATE -> "Draw or adjust the calibration line over a known reference (e.g., a real ruler in photo)."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            
            Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Card(
                    modifier = Modifier.fillMaxSize(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AndroidView(
                    factory = { context ->
                        MeasurementCanvasView(context).apply {
                            currentMode = selectedMode
                            measurementUnit = selectedUnit
                            onMeasurementUpdated = { length, area ->
                                currentLengthMm = length
                                currentAreaMm2 = area
                            }
                            onCalibrationLineDrawn = { pixelDistance ->
                                pendingCalibrationPixelDistance = pixelDistance
                                // Don't show dialog immediately, wait for "Done" button
                            }
                        }
                    },
                    update = { view ->
                        view.currentMode = selectedMode
                        view.backgroundImage = backgroundImageBitmap
                        view.customPixelsPerUnit = customPixelsPerMm
                        view.measurementUnit = selectedUnit
                        view.imageRotation = imageRotation
                        view.isAxisLocked = isAxisLocked
                        view.onMeasurementUpdated = { length, area ->
                            currentLengthMm = length
                            currentAreaMm2 = area
                        }
                        // Use a class property to track if we need to reset
                        if (view.lastMaskResetTrigger != resetMaskTrigger) {
                            view.resetMaskArea()
                            view.lastMaskResetTrigger = resetMaskTrigger
                        }
                        
                        view.invalidate()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            
            if (selectedMode == MeasurementMode.CALIBRATE) {
                ExtendedFloatingActionButton(
                    onClick = {
                        if (pendingCalibrationPixelDistance > 0) {
                            calibrationInputValue = ""
                            showCalibrationDialog = true
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                    icon = { Icon(Icons.Default.Refresh, contentDescription = "Done") },
                    text = { Text("Done / Set Length") },
                    containerColor = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
}
