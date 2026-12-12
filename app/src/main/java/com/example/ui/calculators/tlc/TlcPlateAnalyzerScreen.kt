package com.example.ui.calculators.tlc

import android.app.TimePickerDialog
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

// Design tokens matching SpeciesConcentrationScreen
private val CyanPrimary = Color(0xFF0284C7)
private val EmeraldGreen = Color(0xFF059669)
private val AmberWarn = Color(0xFFD97706)
private val PurpleAccent = Color(0xFF7C3AED)

private enum class CanvasDragTarget {
    NONE,
    SOLVENT_FRONT,
    BASELINE,
    SPOT,
    PAN_CANVAS
}

/**
 * Screen 3 of the TLC Analyzer: "Interactive TLC Plate Analyzer & Editor",
 * refactored to match the clean, numbered section-card design system of Species Concentration Calculator:
 * - Clean TopAppBar with title, colored eluent/phase subtitle, Rotate 90° and Save actions.
 * - Section Card [1]: Plate Capture & Calibration (step badge 1 in mint/green)
 * - Section Card [2]: Marked Spots (step badge 2 in blue)
 * - Section Card [3]: Live Plate Analysis (step badge 3 in purple, highlighted blue conversion pill banner + Polarity Order)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TlcPlateAnalyzerScreen(
    viewModel: TlcAnalyzerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val activePlate by viewModel.activePlateEntry.collectAsStateWithLifecycle()
    val editorBitmap by viewModel.editorBitmap.collectAsStateWithLifecycle()
    val spots by viewModel.activePlateSpots.collectAsStateWithLifecycle()
    val selectedSpotId by viewModel.selectedSpotId.collectAsStateWithLifecycle()
    val polarityRanking by viewModel.activePlatePolarityRanking.collectAsStateWithLifecycle()
    val progressAnalysis by viewModel.activePlateProgressAnalysis.collectAsStateWithLifecycle()
    val previousSpotNames by viewModel.previousProfileSpotNames.collectAsStateWithLifecycle()

    val plate = activePlate
    if (plate == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var timeLabelInput by remember(plate.id) { mutableStateOf(plate.timeLabel) }
    var notesInput by remember(plate.id) { mutableStateOf(plate.notes) }

    // Local live guide line states synced with plate
    var liveBaselineY by remember(plate.id, plate.baselineY) {
        mutableFloatStateOf(plate.baselineY)
    }
    var liveSolventFrontY by remember(plate.id, plate.solventFrontY) {
        mutableFloatStateOf(plate.solventFrontY)
    }

    // Zoom & pan state
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Spot editor modal state
    var showSpotEditorSheet by remember { mutableStateOf(false) }
    var pendingAutoOpenNewestSpot by remember { mutableStateOf(false) }

    // Auto-open the Spot Editor sheet when a new spot is placed via tap
    LaunchedEffect(selectedSpotId, spots.size) {
        if (pendingAutoOpenNewestSpot && selectedSpotId != null) {
            pendingAutoOpenNewestSpot = false
            showSpotEditorSheet = true
        }
    }

    val handleSaveAndExit = {
        viewModel.saveAndFinalizeActivePlate(
            timeLabel = timeLabelInput,
            notes = notesInput,
            onSaved = onBack
        )
    }

    BackHandler {
        handleSaveAndExit()
    }

    val replaceGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.attachImageUriToPlate(plate.id, uri)
        }
    }

    val stationaryPhase = activeProfile?.stationaryPhase ?: TlcStationaryPhase.NORMAL_PHASE_SILICA
    val subtitleText = buildString {
        val eluent = activeProfile?.solventSystem?.ifBlank { "Eluent" } ?: "Eluent"
        append(eluent)
        append(" • ")
        append(stationaryPhase.shortLabel)
    }
    val subtitleColor = if (stationaryPhase == TlcStationaryPhase.NORMAL_PHASE_SILICA) {
        EmeraldGreen
    } else {
        CyanPrimary
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "TLC Plate Analyzer",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = subtitleColor,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = handleSaveAndExit,
                        modifier = Modifier.testTag("tlc_analyzer_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.rotateActivePlateBitmap90() },
                        modifier = Modifier.testTag("tlc_rotate_90_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateRight,
                            contentDescription = "Rotate 90°",
                            tint = CyanPrimary
                        )
                    }

                    Button(
                        onClick = handleSaveAndExit,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("tlc_save_plate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Save",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .testTag("tlc_plate_analyzer_scroll"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            // Section Card [1] — Plate Capture & Calibration
            item {
                PlateCaptureAndCalibrationCard(
                    bitmap = editorBitmap,
                    baselineY = liveBaselineY,
                    solventFrontY = liveSolventFrontY,
                    spots = spots,
                    selectedSpotId = selectedSpotId,
                    zoomScale = zoomScale,
                    panOffset = panOffset,
                    timeLabel = timeLabelInput,
                    notes = notesInput,
                    onTimeLabelChange = { newTime ->
                        timeLabelInput = newTime
                        viewModel.updatePlateTimeLabel(plate.id, newTime)
                    },
                    onNotesChange = { newNotes ->
                        notesInput = newNotes
                        viewModel.updatePlateNotes(plate.id, newNotes)
                    },
                    onOpenTimePicker = {
                        val cal = Calendar.getInstance()
                        TimePickerDialog(
                            context,
                            { _, hourOfDay, minute ->
                                val clockPart = String.format(Locale.US, "%02d:%02d", hourOfDay, minute)
                                val existingElapsed = if (timeLabelInput.contains("•")) {
                                    timeLabelInput.substringAfter("•").trim()
                                } else {
                                    "t = 0m"
                                }
                                val updated = "$clockPart • $existingElapsed"
                                timeLabelInput = updated
                                viewModel.updatePlateTimeLabel(plate.id, updated)
                            },
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                            true
                        ).show()
                    },
                    onZoomChange = { newZoom ->
                        zoomScale = newZoom.coerceIn(1f, 3f)
                        if (zoomScale <= 1.01f) {
                            panOffset = Offset.Zero
                        }
                    },
                    onPanChange = { newPan ->
                        panOffset = newPan
                    },
                    onRotate90 = { viewModel.rotateActivePlateBitmap90() },
                    onReplacePhoto = { replaceGalleryLauncher.launch("image/*") },
                    onGuidesChanged = { newBaseY, newFrontY ->
                        liveBaselineY = newBaseY
                        liveSolventFrontY = newFrontY
                        viewModel.updatePlateGuides(
                            plateId = plate.id,
                            baselineY = newBaseY,
                            solventFrontY = newFrontY
                        )
                    },
                    onTapAddSpot = { normX, normY ->
                        pendingAutoOpenNewestSpot = true
                        val defaultRole = if (spots.none { it.role == TlcSpotRole.STARTING_MATERIAL }) {
                            TlcSpotRole.STARTING_MATERIAL
                        } else {
                            TlcSpotRole.PRODUCT
                        }
                        viewModel.addSpotToActivePlate(
                            x = normX,
                            y = normY,
                            role = defaultRole,
                            lane = TlcLane.REACTION_MIX
                        )
                    },
                    onSelectAndEditSpot = { spotId ->
                        viewModel.selectSpot(spotId)
                        showSpotEditorSheet = true
                    },
                    onMoveSpot = { spotId, newX, newY ->
                        viewModel.moveSpot(spotId, newX, newY)
                    }
                )
            }

            // Section Card [2] — Marked Spots
            item {
                LiveMarkedSpotsCard(
                    spots = spots,
                    selectedSpotId = selectedSpotId,
                    onSelectSpotForEdit = { spot ->
                        viewModel.selectSpot(spot.id)
                        showSpotEditorSheet = true
                    },
                    onDeleteSpot = { spotId ->
                        viewModel.deleteSpot(spotId)
                    },
                    onQuickAddCenterSpot = {
                        pendingAutoOpenNewestSpot = true
                        viewModel.addSpotToActivePlate(
                            x = 0.50f,
                            y = ((liveBaselineY + liveSolventFrontY) / 2f).coerceIn(0.2f, 0.8f),
                            role = TlcSpotRole.PRODUCT,
                            lane = TlcLane.REACTION_MIX
                        )
                    }
                )
            }

            // Section Card [3] — Live Plate Analysis
            item {
                LivePlateAnalysisCard(
                    stationaryPhase = stationaryPhase,
                    analysis = progressAnalysis,
                    ranking = polarityRanking
                )
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }

    val selectedSpot = spots.firstOrNull { it.id == selectedSpotId }
    if (showSpotEditorSheet && selectedSpot != null) {
        SpotEditorBottomSheet(
            spot = selectedSpot,
            previousSpotNames = previousSpotNames,
            onDismiss = { showSpotEditorSheet = false },
            onUpdateSpot = { updatedName, updatedRole, updatedLane, updatedRadius ->
                viewModel.updateSpotProperties(
                    spotId = selectedSpot.id,
                    name = updatedName,
                    role = updatedRole,
                    lane = updatedLane,
                    radius = updatedRadius
                )
            },
            onDeleteSpot = {
                viewModel.deleteSpot(selectedSpot.id)
                showSpotEditorSheet = false
            }
        )
    }
}

/**
 * Section Card [1] — Plate Capture & Calibration (step badge `1` in soft mint/green).
 * Combines the interactive TLC image canvas with zoom/pan/rotate toolbar, draggable Solvent Front
 * & Baseline guides, and compact timestamp/note inputs.
 */
@Composable
private fun PlateCaptureAndCalibrationCard(
    bitmap: Bitmap?,
    baselineY: Float,
    solventFrontY: Float,
    spots: List<TlcSpot>,
    selectedSpotId: String?,
    zoomScale: Float,
    panOffset: Offset,
    timeLabel: String,
    notes: String,
    onTimeLabelChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onOpenTimePicker: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onPanChange: (Offset) -> Unit,
    onRotate90: () -> Unit,
    onReplacePhoto: () -> Unit,
    onGuidesChanged: (baselineY: Float, solventFrontY: Float) -> Unit,
    onTapAddSpot: (normX: Float, normY: Float) -> Unit,
    onSelectAndEditSpot: (spotId: String) -> Unit,
    onMoveSpot: (spotId: String, newX: Float, newY: Float) -> Unit
) {
    val currentSpots by rememberUpdatedState(spots)
    val currentBaselineY by rememberUpdatedState(baselineY)
    val currentSolventFrontY by rememberUpdatedState(solventFrontY)
    val currentZoom by rememberUpdatedState(zoomScale)
    val currentPan by rememberUpdatedState(panOffset)

    val elapsedPresets = remember {
        listOf("t = 0m", "t = 15m", "t = 30m", "t = 1h", "t = 2h", "Overnight")
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header: Numbered Badge [1] + Title + Compact Canvas Toolbar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EmeraldGreen.copy(alpha = 0.15f),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "1",
                                fontWeight = FontWeight.Bold,
                                color = EmeraldGreen,
                                fontSize = 14.sp
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Plate Capture & Calibration",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tap plate to add spots • Drag lines to calibrate Rf",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Compact Zoom / Rotate / Photo toolbar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { onZoomChange((zoomScale - 0.5f).coerceAtLeast(1f)) },
                        enabled = zoomScale > 1.01f,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomOut,
                            contentDescription = "Zoom Out",
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.1fx", zoomScale),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = CyanPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    IconButton(
                        onClick = { onZoomChange((zoomScale + 0.5f).coerceAtMost(3f)) },
                        enabled = zoomScale < 2.99f,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "Zoom In",
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onRotate90,
                        modifier = Modifier
                            .size(30.dp)
                            .testTag("canvas_rotate_90_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateRight,
                            contentDescription = "Rotate 90°",
                            tint = CyanPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onReplacePhoto,
                        modifier = Modifier
                            .size(30.dp)
                            .testTag("canvas_replace_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Replace Plate Image",
                            tint = CyanPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            // Interactive Plate Image & Overlay Box
            val aspectRatio = remember(bitmap) {
                if (bitmap != null && bitmap.height > 0 && bitmap.width > 0) {
                    (bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.55f, 1.35f)
                } else {
                    0.66f
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFA8E098))
                    .border(
                        1.5.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(14.dp)
                    )
                    .testTag("tlc_interactive_canvas")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { tapOffset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val normX = (tapOffset.x / w).coerceIn(0.03f, 0.97f)
                                    val normY = (tapOffset.y / h).coerceIn(0.03f, 0.97f)

                                    val hitThresholdPx = 28.dp.toPx()
                                    val tappedSpot = currentSpots.minByOrNull { spot ->
                                        hypot(
                                            (spot.x * w) - tapOffset.x,
                                            (spot.y * h) - tapOffset.y
                                        )
                                    }?.takeIf { spot ->
                                        val dist = hypot(
                                            (spot.x * w) - tapOffset.x,
                                            (spot.y * h) - tapOffset.y
                                        )
                                        val spotRadiusPx = spot.radius * min(w, h)
                                        dist <= maxOf(hitThresholdPx, spotRadiusPx * 1.2f)
                                    }

                                    if (tappedSpot != null) {
                                        onSelectAndEditSpot(tappedSpot.id)
                                    } else {
                                        onTapAddSpot(normX, normY)
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            var activeTarget = CanvasDragTarget.NONE
                            var activeSpotId: String? = null

                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val hitSpotPx = 30.dp.toPx()
                                    val hitLinePx = 24.dp.toPx()

                                    val nearestSpot = currentSpots.minByOrNull { spot ->
                                        hypot(
                                            (spot.x * w) - startOffset.x,
                                            (spot.y * h) - startOffset.y
                                        )
                                    }
                                    val spotDist = nearestSpot?.let { spot ->
                                        hypot(
                                            (spot.x * w) - startOffset.x,
                                            (spot.y * h) - startOffset.y
                                        )
                                    } ?: Float.MAX_VALUE

                                    val frontY = currentSolventFrontY * h
                                    val baseY = currentBaselineY * h
                                    val frontDist = abs(startOffset.y - frontY)
                                    val baseDist = abs(startOffset.y - baseY)

                                    when {
                                        nearestSpot != null && spotDist <= hitSpotPx -> {
                                            activeTarget = CanvasDragTarget.SPOT
                                            activeSpotId = nearestSpot.id
                                        }
                                        frontDist <= hitLinePx && frontDist <= baseDist -> {
                                            activeTarget = CanvasDragTarget.SOLVENT_FRONT
                                            activeSpotId = null
                                        }
                                        baseDist <= hitLinePx -> {
                                            activeTarget = CanvasDragTarget.BASELINE
                                            activeSpotId = null
                                        }
                                        currentZoom > 1.01f -> {
                                            activeTarget = CanvasDragTarget.PAN_CANVAS
                                            activeSpotId = null
                                        }
                                        else -> {
                                            activeTarget = CanvasDragTarget.NONE
                                            activeSpotId = null
                                        }
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)

                                    when (activeTarget) {
                                        CanvasDragTarget.SPOT -> {
                                            val id = activeSpotId ?: return@detectDragGestures
                                            val newX = (change.position.x / w).coerceIn(0.03f, 0.97f)
                                            val newY = (change.position.y / h).coerceIn(0.03f, 0.97f)
                                            onMoveSpot(id, newX, newY)
                                        }
                                        CanvasDragTarget.SOLVENT_FRONT -> {
                                            val maxFront = (currentBaselineY - 0.06f).coerceAtLeast(0.04f)
                                            val newFrontY = (change.position.y / h).coerceIn(0.03f, maxFront)
                                            onGuidesChanged(currentBaselineY, newFrontY)
                                        }
                                        CanvasDragTarget.BASELINE -> {
                                            val minBase = (currentSolventFrontY + 0.06f).coerceAtMost(0.96f)
                                            val newBaseY = (change.position.y / h).coerceIn(minBase, 0.97f)
                                            onGuidesChanged(newBaseY, currentSolventFrontY)
                                        }
                                        CanvasDragTarget.PAN_CANVAS -> {
                                            val maxPanX = (w * (currentZoom - 1f)) / 2f
                                            val maxPanY = (h * (currentZoom - 1f)) / 2f
                                            onPanChange(
                                                Offset(
                                                    x = (currentPan.x + dragAmount.x * currentZoom).coerceIn(-maxPanX, maxPanX),
                                                    y = (currentPan.y + dragAmount.y * currentZoom).coerceIn(-maxPanY, maxPanY)
                                                )
                                            )
                                        }
                                        CanvasDragTarget.NONE -> Unit
                                    }
                                },
                                onDragEnd = {
                                    activeTarget = CanvasDragTarget.NONE
                                    activeSpotId = null
                                },
                                onDragCancel = {
                                    activeTarget = CanvasDragTarget.NONE
                                    activeSpotId = null
                                }
                            )
                        }
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "TLC Plate Image",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Overlay Canvas: Solvent Front, Baseline, and Spot Markers
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val minDim = min(w, h)
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f)

                        val frontYPx = solventFrontY.coerceIn(0f, 1f) * h
                        val baseYPx = baselineY.coerceIn(0f, 1f) * h

                        val labelTextPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.WHITE
                            textSize = 11.sp.toPx()
                            typeface = android.graphics.Typeface.create(
                                android.graphics.Typeface.DEFAULT,
                                android.graphics.Typeface.BOLD
                            )
                        }

                        // 1. Solvent Front Line (Top Dashed Blue/Teal Line)
                        val solventFrontColor = CyanPrimary
                        drawLine(
                            color = solventFrontColor,
                            start = Offset(0f, frontYPx),
                            end = Offset(w, frontYPx),
                            strokeWidth = 2.5.dp.toPx(),
                            pathEffect = dashEffect
                        )
                        val frontBadgeText = "Solvent Front (Rf = 1.00) ↕"
                        val frontTextWidth = labelTextPaint.measureText(frontBadgeText)
                        val frontPillHeight = 22.dp.toPx()
                        val frontPillTop = (frontYPx - frontPillHeight / 2f).coerceIn(2f, h - frontPillHeight - 2f)
                        drawRoundRect(
                            color = solventFrontColor,
                            topLeft = Offset(8.dp.toPx(), frontPillTop),
                            size = Size(frontTextWidth + 16.dp.toPx(), frontPillHeight),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            frontBadgeText,
                            16.dp.toPx(),
                            frontPillTop + frontPillHeight * 0.70f,
                            labelTextPaint
                        )

                        // 2. Baseline Line (Bottom Dashed Red/Orange Line)
                        val baselineColor = Color(0xFFDC2626)
                        drawLine(
                            color = baselineColor,
                            start = Offset(0f, baseYPx),
                            end = Offset(w, baseYPx),
                            strokeWidth = 2.5.dp.toPx(),
                            pathEffect = dashEffect
                        )
                        val baseBadgeText = "Baseline (Rf = 0.00) ↕"
                        val baseTextWidth = labelTextPaint.measureText(baseBadgeText)
                        val basePillHeight = 22.dp.toPx()
                        val basePillTop = (baseYPx - basePillHeight / 2f).coerceIn(2f, h - basePillHeight - 2f)
                        drawRoundRect(
                            color = baselineColor,
                            topLeft = Offset(8.dp.toPx(), basePillTop),
                            size = Size(baseTextWidth + 16.dp.toPx(), basePillHeight),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            baseBadgeText,
                            16.dp.toPx(),
                            basePillTop + basePillHeight * 0.70f,
                            labelTextPaint
                        )

                        // 3. Interactive Spot Markers
                        val spotLabelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.WHITE
                            textSize = 10.sp.toPx()
                            typeface = android.graphics.Typeface.create(
                                android.graphics.Typeface.MONOSPACE,
                                android.graphics.Typeface.BOLD
                            )
                        }

                        spots.forEach { spot ->
                            val cx = spot.x.coerceIn(0f, 1f) * w
                            val cy = spot.y.coerceIn(0f, 1f) * h
                            val rPx = (spot.radius.coerceIn(0.015f, 0.15f) * minDim).coerceAtLeast(10.dp.toPx())
                            val roleColor = Color(spot.role.colorHex)
                            val isSelected = spot.id == selectedSpotId

                            if (isSelected) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.85f),
                                    radius = rPx * 1.65f,
                                    center = Offset(cx, cy),
                                    style = Stroke(
                                        width = 1.5.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                    )
                                )
                            }

                            drawCircle(
                                color = roleColor.copy(alpha = 0.30f),
                                radius = rPx,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = rPx,
                                center = Offset(cx, cy),
                                style = Stroke(width = if (isSelected) 3.dp.toPx() else 2.dp.toPx())
                            )
                            drawCircle(
                                color = roleColor,
                                radius = rPx,
                                center = Offset(cx, cy),
                                style = Stroke(width = if (isSelected) 2.2.dp.toPx() else 1.5.dp.toPx())
                            )

                            drawCircle(
                                color = roleColor,
                                radius = 3.dp.toPx(),
                                center = Offset(cx, cy)
                            )

                            val shortTag = spot.name.trim().take(10).ifEmpty { spot.role.shortCode }
                            val tagText = String.format(Locale.US, "%s (%.2f)", shortTag, spot.rfValue)
                            val tagW = spotLabelPaint.measureText(tagText) + 12.dp.toPx()
                            val tagH = 18.dp.toPx()
                            val tagLeft = (cx - tagW / 2f).coerceIn(4f, (w - tagW - 4f).coerceAtLeast(4f))
                            val tagTop = (cy - rPx - tagH - 4.dp.toPx()).coerceIn(4f, (h - tagH - 4f).coerceAtLeast(4f))

                            drawRoundRect(
                                color = roleColor,
                                topLeft = Offset(tagLeft, tagTop),
                                size = Size(tagW, tagH),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                            drawContext.canvas.nativeCanvas.drawText(
                                tagText,
                                tagLeft + 6.dp.toPx(),
                                tagTop + tagH * 0.73f,
                                spotLabelPaint
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            )

            // Compact Timestamp & Note Inputs
            OutlinedTextField(
                value = timeLabel,
                onValueChange = onTimeLabelChange,
                label = { Text("Clock Time / Elapsed Time") },
                placeholder = { Text("e.g., 14:30 • t = 1h 15m") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                trailingIcon = {
                    IconButton(
                        onClick = onOpenTimePicker,
                        modifier = Modifier.testTag("tlc_time_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = "Pick Clock Time",
                            tint = CyanPrimary
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tlc_time_label_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick Elapsed:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
                elapsedPresets.forEach { preset ->
                    SuggestionChip(
                        onClick = {
                            val clockPrefix = if (timeLabel.contains("•")) {
                                timeLabel.substringBefore("•").trim()
                            } else {
                                timeLabel.trim().ifEmpty { "12:00" }
                            }
                            onTimeLabelChange("$clockPrefix • $preset")
                        },
                        label = {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = onNotesChange,
                label = { Text("Plate Notes (Optional)") },
                placeholder = { Text("e.g., UV 254nm, KMnO₄ stain, co-spot check...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tlc_plate_notes_input")
            )
        }
    }
}

/**
 * Section Card [2] — Marked Spots (step badge `2` in soft blue).
 */
@Composable
private fun LiveMarkedSpotsCard(
    spots: List<TlcSpot>,
    selectedSpotId: String?,
    onSelectSpotForEdit: (TlcSpot) -> Unit,
    onDeleteSpot: (String) -> Unit,
    onQuickAddCenterSpot: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_marked_spots_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CyanPrimary.copy(alpha = 0.15f),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "2",
                                fontWeight = FontWeight.Bold,
                                color = CyanPrimary,
                                fontSize = 14.sp
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Marked Spots (${spots.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tap any spot row to edit role, lane, or sampling radius",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TextButton(
                    onClick = onQuickAddCenterSpot,
                    modifier = Modifier.testTag("quick_add_spot_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddCircleOutline,
                        contentDescription = null,
                        tint = CyanPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "+ Spot",
                        fontWeight = FontWeight.Bold,
                        color = CyanPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (spots.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No spots marked yet. Tap directly on the TLC plate image above (or tap '+ Spot') to place your first spot.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    spots.forEach { spot ->
                        val roleColor = Color(spot.role.colorHex)
                        val isSelected = spot.id == selectedSpotId
                        val intensityPct = (spot.relativeIntensity.coerceIn(0f, 1f) * 100f).roundToInt()

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                CyanPrimary.copy(alpha = 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    CyanPrimary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectSpotForEdit(spot) }
                                .testTag("spot_row_${spot.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(roleColor)
                                    )

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = spot.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = roleColor.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = spot.role.shortCode,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = roleColor,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = MaterialTheme.colorScheme.surface
                                            ) {
                                                Text(
                                                    text = spot.lane.shortLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                            Text(
                                                text = "Dens: $intensityPct%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = CyanPrimary.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = String.format(Locale.US, "Rf %.2f", spot.rfValue),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = CyanPrimary,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { onSelectSpotForEdit(spot) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit Spot",
                                            tint = CyanPrimary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { onDeleteSpot(spot.id) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete Spot",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Section Card [3] — Live Plate Analysis (step badge `3` in soft purple).
 * Includes the highlighted blue conversion metric pill banner + live Polarity Order list.
 */
@Composable
private fun LivePlateAnalysisCard(
    stationaryPhase: TlcStationaryPhase,
    analysis: PlateProgressResult,
    ranking: List<TlcPolarityRankEntry>
) {
    val pct = analysis.percent
    val method = analysis.method

    val (methodBg, methodText) = when (method) {
        ProgressEstimationMethod.ON_PLATE_SM_REF ->
            Color(0xFFDCFCE7) to EmeraldGreen
        ProgressEstimationMethod.TIME_ZERO_SM_BASELINE ->
            Color(0xFFE0F2FE) to CyanPrimary
        ProgressEstimationMethod.PRODUCT_SM_RATIO ->
            Color(0xFFFEF3C7) to AmberWarn
        ProgressEstimationMethod.PRESENCE_ONLY ->
            Color(0xFFEDE9FE) to PurpleAccent
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_reaction_progress_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header: Numbered Badge [3] + Method Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PurpleAccent.copy(alpha = 0.15f),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "3",
                                fontWeight = FontWeight.Bold,
                                color = PurpleAccent,
                                fontSize = 14.sp
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Live Plate Analysis",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Optical Conversion & Polarity (${stationaryPhase.shortLabel})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Compact single-line badge showing the calculation method used
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = methodBg,
                    border = BorderStroke(1.dp, methodText.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .testTag("tlc_live_method_badge")
                ) {
                    Text(
                        text = method.badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = methodText,
                        fontSize = 10.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Highlighted Metric Banner (matching Species Concentration Calculator blue pill banner)
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = method.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = analysis.progressStatus,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = analysis.summaryNote,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 15.sp
                            )
                        }

                        Surface(
                            color = if (pct != null && pct >= 100) EmeraldGreen else CyanPrimary,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (pct != null) "$pct%" else "—",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "Conversion",
                                    fontSize = 9.sp,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    if (pct != null) {
                        LinearProgressIndicator(
                            progress = { (pct.coerceIn(0, 100)) / 100f },
                            color = if (pct >= 100) EmeraldGreen else CyanPrimary,
                            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            // Returned warnings / chemistry notes cleanly underneath the conversion metric banner
            if (analysis.warnings.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    analysis.warnings.forEach { warningText ->
                        val isAlert = warningText.contains("Byproduct", ignoreCase = true) ||
                            warningText.contains("darker than", ignoreCase = true) ||
                            warningText.contains("intermediate", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isAlert) Color(0xFFFFFBEB) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                            border = BorderStroke(
                                1.dp,
                                if (isAlert) AmberWarn.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isAlert) Icons.Default.WarningAmber else Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = if (isAlert) AmberWarn else CyanPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = warningText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAlert) Color(0xFF92400E) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            )

            // Live Polarity Order section inside Card [3]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_polarity_order_card"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Polarity Order (Most Polar → Least Polar)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = CyanPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (ranking.isEmpty()) {
                    Text(
                        text = "Mark at least one spot on the plate to rank chemical polarity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ranking.forEach { entry ->
                            val roleColor = Color(entry.role.colorHex)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = CyanPrimary.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "#${entry.rank}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = CyanPrimary,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }

                                        Text(
                                            text = entry.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )

                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = roleColor.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = entry.role.shortCode,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = roleColor,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = String.format(Locale.US, "Rf = %.2f", entry.averageRf),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SpotEditorBottomSheet(
    spot: TlcSpot,
    previousSpotNames: List<String>,
    onDismiss: () -> Unit,
    onUpdateSpot: (
        name: String,
        role: TlcSpotRole,
        lane: TlcLane,
        radius: Float
    ) -> Unit,
    onDeleteSpot: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var nameInput by remember(spot.id) { mutableStateOf(spot.name) }
    var selectedRole by remember(spot.id) { mutableStateOf(spot.role) }
    var selectedLane by remember(spot.id) { mutableStateOf(spot.lane) }
    var radiusInput by remember(spot.id) { mutableFloatStateOf(spot.radius.coerceIn(0.015f, 0.12f)) }

    val suggestionNames = remember(previousSpotNames) {
        (previousSpotNames + listOf("Starting Material", "Product", "Intermediate", "Byproduct"))
            .distinct()
            .take(8)
    }

    ModalBottomSheet(
        onDismissRequest = {
            onUpdateSpot(nameInput, selectedRole, selectedLane, radiusInput)
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Edit TLC Spot",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "Live Rf = %.2f • Optical Contrast = %d%%",
                            spot.rfValue,
                            (spot.relativeIntensity * 100f).roundToInt()
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = CyanPrimary
                    )
                }

                IconButton(
                    onClick = onDeleteSpot,
                    modifier = Modifier.testTag("spot_editor_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete Spot",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Spot Name Field + Quick Suggestions from Profile
            OutlinedTextField(
                value = nameInput,
                onValueChange = {
                    nameInput = it
                    onUpdateSpot(it, selectedRole, selectedLane, radiusInput)
                },
                label = { Text("Spot / Compound Name") },
                placeholder = { Text("e.g., 4-Bromoanisole (SM)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("spot_editor_name_input")
            )

            if (suggestionNames.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    suggestionNames.forEach { suggestion ->
                        SuggestionChip(
                            onClick = {
                                nameInput = suggestion
                                onUpdateSpot(suggestion, selectedRole, selectedLane, radiusInput)
                            },
                            label = {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }
            }

            // Role Selector
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Chemical Role",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TlcSpotRole.entries.forEach { role ->
                        val isSelected = selectedRole == role
                        val roleColor = Color(role.colorHex)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedRole = role
                                if (nameInput.isBlank() || TlcSpotRole.entries.any { it.displayName == nameInput }) {
                                    nameInput = role.displayName
                                }
                                onUpdateSpot(nameInput, role, selectedLane, radiusInput)
                            },
                            label = {
                                Text(
                                    text = role.displayName,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = roleColor.copy(alpha = 0.16f),
                                selectedLabelColor = roleColor
                            )
                        )
                    }
                }
            }

            // Lane Selector
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "TLC Plate Lane",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TlcLane.entries.forEach { lane ->
                        val isSelected = selectedLane == lane
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedLane = lane
                                onUpdateSpot(nameInput, selectedRole, lane, radiusInput)
                            },
                            label = {
                                Text(
                                    text = lane.shortLabel,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanPrimary.copy(alpha = 0.15f),
                                selectedLabelColor = CyanPrimary
                            )
                        )
                    }
                }
            }

            // Spot Radius Slider for Optical Intensity Sampling
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Spot Sampling Radius",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f%%", radiusInput * 100f),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = CyanPrimary
                    )
                }
                Slider(
                    value = radiusInput,
                    onValueChange = { newRadius ->
                        radiusInput = newRadius
                        onUpdateSpot(nameInput, selectedRole, selectedLane, newRadius)
                    },
                    valueRange = 0.015f..0.12f,
                    colors = SliderDefaults.colors(
                        thumbColor = CyanPrimary,
                        activeTrackColor = CyanPrimary
                    ),
                    modifier = Modifier.testTag("spot_editor_radius_slider")
                )
            }

            Button(
                onClick = {
                    onUpdateSpot(nameInput, selectedRole, selectedLane, radiusInput)
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("spot_editor_done_button")
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    }
}
