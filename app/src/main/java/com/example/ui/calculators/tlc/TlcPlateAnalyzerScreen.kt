package com.example.ui.calculators.tlc

import android.app.TimePickerDialog
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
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
                        onClick = {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                            viewModel.rotateActivePlateBitmap90()
                        },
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
                    onTransformChange = { newZoom, newPan ->
                        val clampedZoom = newZoom.coerceIn(1f, 4f)
                        zoomScale = clampedZoom
                        panOffset = if (clampedZoom <= 1.01f) Offset.Zero else newPan
                    },
                    onReplacePhoto = { replaceGalleryLauncher.launch("image/*") },
                    onGuidesPreview = { newBaseY, newFrontY ->
                        liveBaselineY = newBaseY
                        liveSolventFrontY = newFrontY
                    },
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
                    onSelectSpot = { spotId ->
                        viewModel.selectSpot(spotId)
                    },
                    onOpenSpotEditor = { spotId ->
                        viewModel.selectSpot(spotId)
                        showSpotEditorSheet = true
                    },
                    onUpdateSpotRadius = { spotId, newRadius ->
                        viewModel.updateSpotRadius(spotId, newRadius)
                    },
                    onDeleteSpot = { spotId ->
                        viewModel.deleteSpot(spotId)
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
 * Combines the interactive TLC image canvas with pinch-to-zoom, zoom-aware spot/guide dragging,
 * floating quick-action/resize pill toolbar, and compact timestamp/note inputs.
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
    onTransformChange: (newZoom: Float, newPan: Offset) -> Unit,
    onReplacePhoto: () -> Unit,
    onGuidesPreview: (baselineY: Float, solventFrontY: Float) -> Unit,
    onGuidesChanged: (baselineY: Float, solventFrontY: Float) -> Unit,
    onTapAddSpot: (normX: Float, normY: Float) -> Unit,
    onSelectSpot: (spotId: String?) -> Unit,
    onOpenSpotEditor: (spotId: String) -> Unit,
    onUpdateSpotRadius: (spotId: String, newRadius: Float) -> Unit,
    onDeleteSpot: (spotId: String) -> Unit,
    onMoveSpot: (spotId: String, newX: Float, newY: Float) -> Unit
) {
    val currentSpots by rememberUpdatedState(spots)
    val currentSelectedSpotId by rememberUpdatedState(selectedSpotId)
    val currentBaselineY by rememberUpdatedState(baselineY)
    val currentSolventFrontY by rememberUpdatedState(solventFrontY)
    val currentZoom by rememberUpdatedState(zoomScale)
    val currentPan by rememberUpdatedState(panOffset)

    // Viewport dimensions for exact screen <-> image coordinate math
    var canvasViewportSize by remember { mutableStateOf(IntSize.Zero) }

    // 60fps local visual overrides during active drags & diameter resize
    var activeDragSpotPos by remember { mutableStateOf<Pair<String, Offset>?>(null) }
    var activeResizeRadius by remember { mutableStateOf<Pair<String, Float>?>(null) }

    // Keep last non-null selected spot cached for smooth exit animation of the floating pill bar
    val currentSelectedSpot = remember(spots, selectedSpotId) {
        spots.firstOrNull { it.id == selectedSpotId }
    }
    var lastSelectedSpotForToolbar by remember { mutableStateOf<TlcSpot?>(null) }
    if (currentSelectedSpot != null) {
        lastSelectedSpotForToolbar = currentSelectedSpot
    }

    // Clear stale radius override once DB catches up or selection changes
    LaunchedEffect(selectedSpotId) {
        activeResizeRadius = null
    }

    fun clampPanOffset(pan: Offset, scale: Float, viewportW: Float, viewportH: Float): Offset {
        if (scale <= 1.001f || viewportW <= 0f || viewportH <= 0f) return Offset.Zero
        val minX = viewportW * (1f - scale)
        val minY = viewportH * (1f - scale)
        return Offset(
            x = pan.x.coerceIn(minX, 0f),
            y = pan.y.coerceIn(minY, 0f)
        )
    }

    fun applyCenteredZoom(targetScale: Float) {
        val clampedScale = targetScale.coerceIn(1f, 4f)
        if (clampedScale <= 1.01f) {
            onTransformChange(1f, Offset.Zero)
            return
        }
        val vw = canvasViewportSize.width.toFloat().coerceAtLeast(1f)
        val vh = canvasViewportSize.height.toFloat().coerceAtLeast(1f)
        val center = Offset(vw / 2f, vh / 2f)
        val focalImage = (center - panOffset) / zoomScale
        val rawPan = center - focalImage * clampedScale
        onTransformChange(clampedScale, clampPanOffset(rawPan, clampedScale, vw, vh))
    }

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
            // Card Header: Numbered Badge [1] + Title + Compact Toolbar (no 1.0x text, no duplicate Rotate)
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Plate Capture & Calibration",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Pinch to zoom • Tap to add or select spots",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Compact Zoom Out / Zoom In / Replace Photo buttons (no numeric 1.0x readout)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { applyCenteredZoom((zoomScale - 0.5f).coerceAtLeast(1f)) },
                        enabled = zoomScale > 1.01f,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("canvas_zoom_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomOut,
                            contentDescription = "Zoom Out",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { applyCenteredZoom((zoomScale + 0.5f).coerceAtMost(4f)) },
                        enabled = zoomScale < 3.99f,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("canvas_zoom_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "Zoom In",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onReplacePhoto,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("canvas_replace_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Replace Plate Image",
                            tint = CyanPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Interactive Plate Image & Overlay Viewport Box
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
                    .onSizeChanged { canvasViewportSize = it }
                    .testTag("tlc_interactive_canvas")
            ) {
                // Unified Screen-Space Gesture Layer wrapping the Transformed Image + Canvas
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val minDim = min(w, h)
                                val touchSlop = viewConfiguration.touchSlop

                                var localZoom = currentZoom
                                var localPan = currentPan
                                var localBaseY = currentBaselineY
                                var localFrontY = currentSolventFrontY

                                val downScreen = down.position

                                // Helper to convert screen space -> image space:
                                // imagePoint = (screenPoint - panOffset) / zoomScale
                                fun screenToImage(screenPt: Offset): Offset {
                                    return (screenPt - localPan) / localZoom
                                }

                                // Hit-test spots in screen space (generous touch radius adjusted for zoomScale)
                                val spotMinHitScreenPx = 28.dp.toPx()
                                val hitSpot = currentSpots
                                    .mapNotNull { spot ->
                                        val spotScreenX = spot.x * w * localZoom + localPan.x
                                        val spotScreenY = spot.y * h * localZoom + localPan.y
                                        val spotVisualRadiusPx = (spot.radius.coerceIn(0.015f, 0.15f) * minDim)
                                            .coerceAtLeast(10.dp.toPx()) * localZoom
                                        val hitRadiusPx = maxOf(spotMinHitScreenPx, spotVisualRadiusPx * 1.25f)
                                        val dist = hypot(spotScreenX - downScreen.x, spotScreenY - downScreen.y)
                                        if (dist <= hitRadiusPx) spot to dist else null
                                    }
                                    .minByOrNull { it.second }
                                    ?.first

                                // Hit-test Solvent Front & Baseline handles in screen space
                                val hitLinePx = 24.dp.toPx()
                                val frontScreenY = localFrontY * h * localZoom + localPan.y
                                val baseScreenY = localBaseY * h * localZoom + localPan.y
                                val frontDist = abs(downScreen.y - frontScreenY)
                                val baseDist = abs(downScreen.y - baseScreenY)

                                var activeTarget = when {
                                    hitSpot != null -> CanvasDragTarget.SPOT
                                    frontDist <= hitLinePx && frontDist <= baseDist -> CanvasDragTarget.SOLVENT_FRONT
                                    baseDist <= hitLinePx -> CanvasDragTarget.BASELINE
                                    localZoom > 1.01f -> CanvasDragTarget.PAN_CANVAS
                                    else -> CanvasDragTarget.NONE
                                }

                                var activeSpotId: String? = hitSpot?.id
                                var dragSpotX = hitSpot?.x ?: 0.5f
                                var dragSpotY = hitSpot?.y ?: 0.5f

                                var totalDragDist = 0f
                                var isDragging = false
                                var wasMultiTouch = false
                                var wasConsumedByParent = false
                                var lastPersistTimeMs = 0L

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) {
                                        if (event.changes.any { it.isConsumed }) {
                                            wasConsumedByParent = true
                                        }
                                        break
                                    }

                                    // Priority 1: Two or more fingers -> always pinch-to-zoom & pan canvas smoothly
                                    if (pressed.size >= 2) {
                                        if (!wasMultiTouch) {
                                            wasMultiTouch = true
                                            // If a single-finger spot drag had started, commit cleanly
                                            if (isDragging && activeTarget == CanvasDragTarget.SPOT && activeSpotId != null) {
                                                onMoveSpot(activeSpotId!!, dragSpotX, dragSpotY)
                                                activeDragSpotPos = null
                                            }
                                            activeTarget = CanvasDragTarget.NONE
                                            isDragging = true
                                        }

                                        val zoomChange = event.calculateZoom()
                                        val panDelta = event.calculatePan()
                                        val centroid = event.calculateCentroid(useCurrent = true)

                                        if (centroid != Offset.Unspecified) {
                                            val newScale = (localZoom * zoomChange).coerceIn(1f, 4f)
                                            val focalImage = (centroid - localPan) / localZoom
                                            val rawPan = (centroid + panDelta) - focalImage * newScale
                                            localZoom = newScale
                                            localPan = clampPanOffset(rawPan, newScale, w, h)
                                            onTransformChange(localZoom, localPan)
                                        }

                                        event.changes.forEach { it.consume() }
                                        continue
                                    }

                                    // Ignore leftover single finger release after a 2-finger pinch
                                    if (wasMultiTouch) {
                                        event.changes.forEach { it.consume() }
                                        continue
                                    }

                                    val change = pressed.first()
                                    val delta = change.positionChange()
                                    totalDragDist += delta.getDistance()

                                    if (activeTarget != CanvasDragTarget.NONE) {
                                        // Consume immediately so LazyColumn never hijacks spot/guide/zoomed-pan drags
                                        change.consume()

                                        if (!isDragging && totalDragDist > touchSlop * 0.45f) {
                                            isDragging = true
                                            if (activeTarget == CanvasDragTarget.SPOT && activeSpotId != null) {
                                                onSelectSpot(activeSpotId)
                                            }
                                        }

                                        if (isDragging && delta != Offset.Zero) {
                                            val nowMs = System.currentTimeMillis()
                                            when (activeTarget) {
                                                // Priority 2: Single finger on Spot -> 1:1 normalized drag, no canvas pan
                                                CanvasDragTarget.SPOT -> {
                                                    val id = activeSpotId
                                                    if (id != null) {
                                                        dragSpotX = (dragSpotX + delta.x / (w * localZoom)).coerceIn(0.03f, 0.97f)
                                                        dragSpotY = (dragSpotY + delta.y / (h * localZoom)).coerceIn(0.03f, 0.97f)
                                                        activeDragSpotPos = id to Offset(dragSpotX, dragSpotY)
                                                        if (nowMs - lastPersistTimeMs >= 100L) {
                                                            lastPersistTimeMs = nowMs
                                                            onMoveSpot(id, dragSpotX, dragSpotY)
                                                        }
                                                    }
                                                }

                                                // Priority 3: Single finger on Solvent Front -> vertical drag, no canvas pan
                                                CanvasDragTarget.SOLVENT_FRONT -> {
                                                    val maxFront = (localBaseY - 0.06f).coerceAtLeast(0.04f)
                                                    localFrontY = (localFrontY + delta.y / (h * localZoom)).coerceIn(0.03f, maxFront)
                                                    onGuidesPreview(localBaseY, localFrontY)
                                                    if (nowMs - lastPersistTimeMs >= 100L) {
                                                        lastPersistTimeMs = nowMs
                                                        onGuidesChanged(localBaseY, localFrontY)
                                                    }
                                                }

                                                // Priority 3: Single finger on Baseline -> vertical drag, no canvas pan
                                                CanvasDragTarget.BASELINE -> {
                                                    val minBase = (localFrontY + 0.06f).coerceAtMost(0.96f)
                                                    localBaseY = (localBaseY + delta.y / (h * localZoom)).coerceIn(minBase, 0.97f)
                                                    onGuidesPreview(localBaseY, localFrontY)
                                                    if (nowMs - lastPersistTimeMs >= 100L) {
                                                        lastPersistTimeMs = nowMs
                                                        onGuidesChanged(localBaseY, localFrontY)
                                                    }
                                                }

                                                // Priority 4: Single finger on empty canvas while zoomed in -> pan within bounds
                                                CanvasDragTarget.PAN_CANVAS -> {
                                                    localPan = clampPanOffset(localPan + delta, localZoom, w, h)
                                                    onTransformChange(localZoom, localPan)
                                                }

                                                CanvasDragTarget.NONE -> Unit
                                            }
                                        }
                                    } else {
                                        // Unzoomed empty area: do NOT consume movement so parent LazyColumn scrolls naturally
                                        if (change.isConsumed) {
                                            wasConsumedByParent = true
                                        }
                                    }
                                }

                                // Gesture ended: finalize any active drag
                                if (isDragging) {
                                    when (activeTarget) {
                                        CanvasDragTarget.SPOT -> {
                                            val id = activeSpotId
                                            if (id != null) {
                                                onMoveSpot(id, dragSpotX, dragSpotY)
                                            }
                                            activeDragSpotPos = null
                                        }
                                        CanvasDragTarget.SOLVENT_FRONT,
                                        CanvasDragTarget.BASELINE -> {
                                            onGuidesChanged(localBaseY, localFrontY)
                                        }
                                        else -> Unit
                                    }
                                } else if (!wasMultiTouch && !wasConsumedByParent && totalDragDist <= touchSlop) {
                                    // Quick Tap handling
                                    if (hitSpot != null) {
                                        // Priority 5: Quick tap on existing Spot -> select it (show floating toolbar)
                                        onSelectSpot(hitSpot.id)
                                    } else if (activeTarget != CanvasDragTarget.SOLVENT_FRONT &&
                                        activeTarget != CanvasDragTarget.BASELINE
                                    ) {
                                        // Priority 6: Quick tap on empty area -> deselect if selected, else add new spot
                                        if (currentSelectedSpotId != null) {
                                            onSelectSpot(null)
                                        } else {
                                            val imgPt = screenToImage(downScreen)
                                            val normX = (imgPt.x / w).coerceIn(0.03f, 0.97f)
                                            val normY = (imgPt.y / h).coerceIn(0.03f, 0.97f)
                                            onTapAddSpot(normX, normY)
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    // Transformed Visual Layer using Top-Left TransformOrigin(0f, 0f) matching
                    // screenPoint = imagePoint * zoomScale + panOffset
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = panOffset.x
                                translationY = panOffset.y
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
                            val invZoom = (1f / zoomScale.coerceAtLeast(1f))
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(16f * invZoom, 10f * invZoom), 0f)

                            val frontYPx = solventFrontY.coerceIn(0f, 1f) * h
                            val baseYPx = baselineY.coerceIn(0f, 1f) * h

                            val labelTextPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.WHITE
                                textSize = 11.sp.toPx() * invZoom.coerceIn(0.45f, 1f)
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
                                strokeWidth = 2.5.dp.toPx() * invZoom,
                                pathEffect = dashEffect
                            )
                            val pillScale = invZoom.coerceIn(0.45f, 1f)
                            val frontBadgeText = "Solvent Front (Rf = 1.00) ↕"
                            val frontTextWidth = labelTextPaint.measureText(frontBadgeText)
                            val frontPillHeight = 22.dp.toPx() * pillScale
                            val frontPillTop = (frontYPx - frontPillHeight / 2f).coerceIn(2f, h - frontPillHeight - 2f)
                            drawRoundRect(
                                color = solventFrontColor,
                                topLeft = Offset(8.dp.toPx() * pillScale, frontPillTop),
                                size = Size(frontTextWidth + 16.dp.toPx() * pillScale, frontPillHeight),
                                cornerRadius = CornerRadius(6.dp.toPx() * pillScale, 6.dp.toPx() * pillScale)
                            )
                            drawContext.canvas.nativeCanvas.drawText(
                                frontBadgeText,
                                16.dp.toPx() * pillScale,
                                frontPillTop + frontPillHeight * 0.70f,
                                labelTextPaint
                            )

                            // 2. Baseline Line (Bottom Dashed Red/Orange Line)
                            val baselineColor = Color(0xFFDC2626)
                            drawLine(
                                color = baselineColor,
                                start = Offset(0f, baseYPx),
                                end = Offset(w, baseYPx),
                                strokeWidth = 2.5.dp.toPx() * invZoom,
                                pathEffect = dashEffect
                            )
                            val baseBadgeText = "Baseline (Rf = 0.00) ↕"
                            val baseTextWidth = labelTextPaint.measureText(baseBadgeText)
                            val basePillHeight = 22.dp.toPx() * pillScale
                            val basePillTop = (baseYPx - basePillHeight / 2f).coerceIn(2f, h - basePillHeight - 2f)
                            drawRoundRect(
                                color = baselineColor,
                                topLeft = Offset(8.dp.toPx() * pillScale, basePillTop),
                                size = Size(baseTextWidth + 16.dp.toPx() * pillScale, basePillHeight),
                                cornerRadius = CornerRadius(6.dp.toPx() * pillScale, 6.dp.toPx() * pillScale)
                            )
                            drawContext.canvas.nativeCanvas.drawText(
                                baseBadgeText,
                                16.dp.toPx() * pillScale,
                                basePillTop + basePillHeight * 0.70f,
                                labelTextPaint
                            )

                            // 3. Interactive Spot Markers
                            val spotLabelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.WHITE
                                textSize = 10.sp.toPx() * pillScale
                                typeface = android.graphics.Typeface.create(
                                    android.graphics.Typeface.MONOSPACE,
                                    android.graphics.Typeface.BOLD
                                )
                            }

                            spots.forEach { spot ->
                                val livePos = if (activeDragSpotPos?.first == spot.id) {
                                    activeDragSpotPos?.second
                                } else {
                                    null
                                }
                                val displayX = livePos?.x ?: spot.x
                                val displayY = livePos?.y ?: spot.y
                                val displayRadius = if (activeResizeRadius?.first == spot.id) {
                                    activeResizeRadius?.second ?: spot.radius
                                } else {
                                    spot.radius
                                }
                                val displayRf = if (livePos != null) {
                                    TlcAnalyzerEngine.calculateRf(
                                        spotY = displayY,
                                        baselineY = baselineY,
                                        solventFrontY = solventFrontY
                                    )
                                } else {
                                    spot.rfValue
                                }

                                val cx = displayX.coerceIn(0f, 1f) * w
                                val cy = displayY.coerceIn(0f, 1f) * h
                                val rPx = (displayRadius.coerceIn(0.015f, 0.15f) * minDim)
                                    .coerceAtLeast(8.dp.toPx())
                                val roleColor = Color(spot.role.colorHex)
                                val isSelected = spot.id == selectedSpotId

                                // Crisp dashed selection halo ring around selected spot
                                if (isSelected) {
                                    val haloRadius = rPx + 6.dp.toPx() * pillScale
                                    val selDash = PathEffect.dashPathEffect(
                                        floatArrayOf(10f * pillScale, 6f * pillScale),
                                        0f
                                    )
                                    drawCircle(
                                        color = Color.Black.copy(alpha = 0.45f),
                                        radius = haloRadius,
                                        center = Offset(cx, cy),
                                        style = Stroke(
                                            width = 3.dp.toPx() * invZoom,
                                            pathEffect = selDash
                                        )
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = haloRadius,
                                        center = Offset(cx, cy),
                                        style = Stroke(
                                            width = 2.dp.toPx() * invZoom,
                                            pathEffect = selDash
                                        )
                                    )
                                }

                                drawCircle(
                                    color = roleColor.copy(alpha = if (isSelected) 0.34f else 0.28f),
                                    radius = rPx,
                                    center = Offset(cx, cy)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = rPx,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = (if (isSelected) 3.dp else 2.dp).toPx() * invZoom)
                                )
                                drawCircle(
                                    color = roleColor,
                                    radius = rPx,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = (if (isSelected) 2.2.dp else 1.5.dp).toPx() * invZoom)
                                )

                                drawCircle(
                                    color = roleColor,
                                    radius = 3.dp.toPx() * pillScale,
                                    center = Offset(cx, cy)
                                )

                                val shortTag = spot.name.trim().take(10).ifEmpty { spot.role.shortCode }
                                val tagText = String.format(Locale.US, "%s (%.2f)", shortTag, displayRf)
                                val tagW = spotLabelPaint.measureText(tagText) + 12.dp.toPx() * pillScale
                                val tagH = 18.dp.toPx() * pillScale
                                val tagLeft = (cx - tagW / 2f).coerceIn(4f, (w - tagW - 4f).coerceAtLeast(4f))
                                val tagTop = (cy - rPx - tagH - 6.dp.toPx() * pillScale)
                                    .coerceIn(4f, (h - tagH - 4f).coerceAtLeast(4f))

                                drawRoundRect(
                                    color = roleColor,
                                    topLeft = Offset(tagLeft, tagTop),
                                    size = Size(tagW, tagH),
                                    cornerRadius = CornerRadius(5.dp.toPx() * pillScale, 5.dp.toPx() * pillScale)
                                )
                                drawContext.canvas.nativeCanvas.drawText(
                                    tagText,
                                    tagLeft + 6.dp.toPx() * pillScale,
                                    tagTop + tagH * 0.73f,
                                    spotLabelPaint
                                )
                            }
                        }
                    }
                }

                // Floating Quick-Action & Diameter Resize Pill Toolbar for Selected Spot
                androidx.compose.animation.AnimatedVisibility(
                    visible = currentSelectedSpot != null,
                    enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                    exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    val toolbarSpot = currentSelectedSpot ?: lastSelectedSpotForToolbar
                    if (toolbarSpot != null) {
                        val effectiveRadius = if (activeResizeRadius?.first == toolbarSpot.id) {
                            activeResizeRadius?.second ?: toolbarSpot.radius
                        } else {
                            toolbarSpot.radius
                        }.coerceIn(0.015f, 0.15f)
                        var lastSliderSyncMs by remember(toolbarSpot.id) { mutableLongStateOf(0L) }

                        SpotFloatingQuickToolbar(
                            spot = toolbarSpot,
                            currentRadius = effectiveRadius,
                            onDecreaseRadius = {
                                val next = (effectiveRadius - 0.006f).coerceIn(0.015f, 0.15f)
                                activeResizeRadius = toolbarSpot.id to next
                                onUpdateSpotRadius(toolbarSpot.id, next)
                            },
                            onIncreaseRadius = {
                                val next = (effectiveRadius + 0.006f).coerceIn(0.015f, 0.15f)
                                activeResizeRadius = toolbarSpot.id to next
                                onUpdateSpotRadius(toolbarSpot.id, next)
                            },
                            onRadiusSliderChange = { next ->
                                val clamped = next.coerceIn(0.015f, 0.15f)
                                activeResizeRadius = toolbarSpot.id to clamped
                                val now = System.currentTimeMillis()
                                if (now - lastSliderSyncMs >= 80L) {
                                    lastSliderSyncMs = now
                                    onUpdateSpotRadius(toolbarSpot.id, clamped)
                                }
                            },
                            onRadiusSliderFinished = {
                                val finalRadius = (activeResizeRadius?.second ?: effectiveRadius)
                                    .coerceIn(0.015f, 0.15f)
                                onUpdateSpotRadius(toolbarSpot.id, finalRadius)
                            },
                            onEdit = { onOpenSpotEditor(toolbarSpot.id) },
                            onDelete = {
                                activeResizeRadius = null
                                onDeleteSpot(toolbarSpot.id)
                            },
                            onDone = {
                                activeResizeRadius = null
                                onSelectSpot(null)
                            }
                        )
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
 * Compact floating pill toolbar anchored at the bottom of the TLC canvas when a spot is selected.
 * Provides direct spot diameter resizing (- / Slider / +) plus Edit, Delete, and Done actions.
 */
@Composable
private fun SpotFloatingQuickToolbar(
    spot: TlcSpot,
    currentRadius: Float,
    onDecreaseRadius: () -> Unit,
    onIncreaseRadius: () -> Unit,
    onRadiusSliderChange: (Float) -> Unit,
    onRadiusSliderFinished: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDone: () -> Unit
) {
    val roleColor = Color(spot.role.colorHex)
    val displayTitle = spot.name.trim().ifEmpty { spot.role.displayName }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 6.dp,
        tonalElevation = 4.dp,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 340.dp)
            .pointerInput(Unit) {
                // Absorb background taps inside the floating pill so they never leak to the canvas underneath
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                }
            }
            .testTag("spot_floating_quick_toolbar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Top Row: Selected spot identity + Quick Actions (Edit, Delete, Done)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(roleColor)
                    )
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = String.format(Locale.US, "Rf %.2f", spot.rfValue),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("spot_toolbar_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Spot Details",
                            tint = CyanPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("spot_toolbar_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete Spot",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    VerticalDivider(
                        modifier = Modifier
                            .height(18.dp)
                            .padding(horizontal = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    )
                    IconButton(
                        onClick = onDone,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("spot_toolbar_done_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Done Editing Spot",
                            tint = EmeraldGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )

            // Bottom Row: Direct Spot Diameter Resize (- / Slider / +)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onDecreaseRadius,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("spot_toolbar_decrease_radius")
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Decrease Spot Diameter",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Slider(
                    value = currentRadius.coerceIn(0.015f, 0.15f),
                    onValueChange = onRadiusSliderChange,
                    onValueChangeFinished = onRadiusSliderFinished,
                    valueRange = 0.015f..0.15f,
                    colors = SliderDefaults.colors(
                        thumbColor = roleColor,
                        activeTrackColor = roleColor,
                        inactiveTrackColor = roleColor.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("spot_toolbar_radius_slider")
                )

                IconButton(
                    onClick = onIncreaseRadius,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("spot_toolbar_increase_radius")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Increase Spot Diameter",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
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
                        text = "Add Spot",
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
    var radiusInput by remember(spot.id) { mutableFloatStateOf(spot.radius.coerceIn(0.015f, 0.15f)) }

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
                    valueRange = 0.015f..0.15f,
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
