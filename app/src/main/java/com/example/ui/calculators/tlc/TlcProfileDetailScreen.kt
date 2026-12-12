package com.example.ui.calculators.tlc

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.BackgroundLight
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.TextDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val CyanPrimary = Color(0xFF0284C7)
private val EmeraldGreen = Color(0xFF059669)
private val AmberWarn = Color(0xFFD97706)
private val PurpleAccent = Color(0xFF7C3AED)

/**
 * Deduplicated species summary chip model for a single TLC plate card.
 */
private data class DeduplicatedPlateSpeciesChip(
    val displayLabel: String,
    val role: TlcSpotRole,
    val averageRf: Float
)

/**
 * Screen 2 of the TLC Analyzer: "Reaction Profile Detail", styled to match the
 * sectioned design system of the Species Concentration Calculator screen:
 * - Clean Top App Bar with title on top, colored subtitle underneath (`"Hexane:EtOAc 8:2 • Silica (Normal)"`),
 *   and compact Edit & Info icon actions on the right.
 * - Top 2-Tab Segmented Pill Control: `TLC Plates (N)` | `Analysis & Polarity`.
 * - Numbered Section Cards (`1` in soft mint/green, `2` in soft blue) with `16dp` rounded corners,
 *   `1dp` subtle border, `16dp` internal padding, and `16dp` vertical spacing.
 * - Highlighted Metric Banner with bold blue pill badge (`64%` / `Conversion`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TlcProfileDetailScreen(
    viewModel: TlcAnalyzerViewModel,
    onBack: () -> Unit,
    onOpenPlateEditor: (plateId: String) -> Unit = { plateId ->
        viewModel.openPlateInEditor(plateId)
    }
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val platesWithSpots by viewModel.activeProfilePlatesWithSpots.collectAsStateWithLifecycle()
    val polarityRanking by viewModel.activeProfilePolarityRanking.collectAsStateWithLifecycle()
    val timelineAnalysis by viewModel.activeProfileTimelineAnalysis.collectAsStateWithLifecycle()
    val latestPlateProgress by viewModel.activeProfileLatestPlateProgress.collectAsStateWithLifecycle()

    val profile = activeProfile
    if (profile == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var selectedTabIndex by rememberSaveable(profile.id) { mutableIntStateOf(0) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showTheoryGuideDialog by remember { mutableStateOf(false) }
    var showAddPlateSheet by remember { mutableStateOf(false) }
    var platePendingDelete by remember { mutableStateOf<TlcPlateEntry?>(null) }

    // Camera capture staging state
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val capturedUri = pendingCameraUri
        val capturedFile = pendingCameraFile
        if (success && capturedUri != null) {
            viewModel.createNewPlate(
                profileId = profile.id,
                sourceImageUri = capturedUri,
                openInEditor = true,
                onCreated = { createdPlate ->
                    capturedFile?.delete()
                    onOpenPlateEditor(createdPlate.id)
                }
            )
        } else {
            capturedFile?.delete()
        }
        pendingCameraFile = null
        pendingCameraUri = null
    }

    fun launchCameraCapture() {
        try {
            val (tempFile, uri) = TlcImageStorage.createTempCameraCaptureFileAndUri(context)
            pendingCameraFile = tempFile
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Could not launch camera: ${e.localizedMessage ?: "FileProvider error"}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) {
            launchCameraCapture()
        } else {
            Toast.makeText(
                context,
                "Camera permission is required to photograph a TLC plate.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.createNewPlate(
                profileId = profile.id,
                sourceImageUri = uri,
                openInEditor = true,
                onCreated = { createdPlate ->
                    onOpenPlateEditor(createdPlate.id)
                }
            )
        }
    }

    val isNormalPhase = profile.stationaryPhase == TlcStationaryPhase.NORMAL_PHASE_SILICA

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = profile.reactionName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${profile.solventSystem} • ${profile.stationaryPhase.shortLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isNormalPhase) EmeraldGreen else CyanPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("tlc_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Reaction Profiles"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showEditProfileDialog = true },
                        modifier = Modifier.testTag("tlc_detail_edit_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Reaction Profile",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { showTheoryGuideDialog = true },
                        modifier = Modifier.testTag("tlc_detail_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "TLC Theory & Guide"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddPlateSheet = true },
                icon = { Icon(Icons.Default.AddAPhoto, contentDescription = null) },
                text = {
                    Text(
                        text = "+ Add TLC Plate",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                containerColor = PrimaryPurple,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_tlc_plate_fab")
            )
        },
        containerColor = BackgroundLight
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .testTag("tlc_profile_detail_list"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 92.dp)
        ) {
            // Top 2-Tab Segmented Pill Control (identical to Species Concentration Calculator)
            item {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tlc_detail_segmented_tabs")
                ) {
                    SegmentedButton(
                        selected = selectedTabIndex == 0,
                        onClick = { selectedTabIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("tlc_tab_plates")
                    ) {
                        Text(
                            text = "TLC Plates (${platesWithSpots.size})",
                            fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    SegmentedButton(
                        selected = selectedTabIndex == 1,
                        onClick = { selectedTabIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Analytics,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("tlc_tab_analysis")
                    ) {
                        Text(
                            text = "Analysis & Polarity",
                            fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (selectedTabIndex == 0) {
                // =============================================================
                // TAB 1: TLC PLATES (N)
                // =============================================================

                // Section Card [1] — Latest Status (Compact Highlighted Metric Banner)
                item {
                    LatestStatusCompactSectionCard(
                        profile = profile,
                        platesWithSpots = platesWithSpots,
                        timelineAnalysis = timelineAnalysis
                    )
                }

                // Section Card [2] — Chronological TLC Plates
                item {
                    ChronologicalPlatesSectionCard(
                        platesWithSpots = platesWithSpots,
                        onOpenEditor = { plateId -> onOpenPlateEditor(plateId) },
                        onRequestDelete = { plate -> platePendingDelete = plate },
                        onAddFirstPlate = { showAddPlateSheet = true }
                    )
                }
            } else {
                // =============================================================
                // TAB 2: ANALYSIS & POLARITY
                // =============================================================

                // Section Card [1] — Reaction Progress & Timeline
                item {
                    ReactionProgressTimelineSectionCard(
                        timelineAnalysis = timelineAnalysis,
                        platesWithSpots = platesWithSpots,
                        latestPlateProgress = latestPlateProgress
                    )
                }

                // Section Card [2] — Species Polarity Ranking
                item {
                    SpeciesPolarityRankingSectionCard(
                        stationaryPhase = profile.stationaryPhase,
                        ranking = polarityRanking
                    )
                }
            }
        }
    }

    // Edit Reaction Profile Dialog
    if (showEditProfileDialog) {
        TlcReactionProfileEditorDialog(
            initialProfile = profile,
            onDismiss = { showEditProfileDialog = false },
            onSave = { reactionName, solventSystem, stationaryPhase, notes ->
                viewModel.updateReactionProfile(
                    profileId = profile.id,
                    reactionName = reactionName,
                    solventSystem = solventSystem,
                    stationaryPhase = stationaryPhase,
                    notes = notes
                )
                showEditProfileDialog = false
            }
        )
    }

    // Theory & Guide Dialog
    if (showTheoryGuideDialog) {
        TlcTheoryGuideDialog(
            onDismiss = { showTheoryGuideDialog = false }
        )
    }

    // Delete Plate Confirmation Dialog
    val targetDeletePlate = platePendingDelete
    if (targetDeletePlate != null) {
        AlertDialog(
            onDismissRequest = { platePendingDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = "Delete Plate Warning",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Delete TLC Plate?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                val label = targetDeletePlate.timeLabel.ifBlank { "this TLC plate" }
                Text(
                    text = "Are you sure you want to delete \"$label\"? Its saved plate image and all annotated spots will be permanently removed.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePlate(targetDeletePlate.id)
                        platePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_tlc_plate_button")
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { platePendingDelete = null },
                    modifier = Modifier.testTag("cancel_delete_tlc_plate_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Add New TLC Plate Bottom Sheet (Camera vs Gallery)
    if (showAddPlateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddPlateSheet = false },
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
                Text(
                    text = "Add New TLC Plate",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Text(
                    text = "Photograph your developed TLC plate directly or choose an existing photo from your device gallery.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Option 1: Take Photo (Camera)
                Button(
                    onClick = {
                        showAddPlateSheet = false
                        val hasCamPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasCamPerm) {
                            launchCameraCapture()
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_plate_take_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Take Photo (Camera)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                // Option 2: Choose from Gallery
                OutlinedButton(
                    onClick = {
                        showAddPlateSheet = false
                        galleryPickerLauncher.launch("image/*")
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, PrimaryPurple),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_plate_choose_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = PrimaryPurple,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Choose from Gallery",
                        fontWeight = FontWeight.Bold,
                        color = PrimaryPurple,
                        fontSize = 15.sp
                    )
                }

                // Option 3: Synthetic UV-254 Silica Canvas
                TextButton(
                    onClick = {
                        showAddPlateSheet = false
                        viewModel.createNewPlate(
                            profileId = profile.id,
                            sourceImageUri = null,
                            openInEditor = true,
                            onCreated = { createdPlate ->
                                onOpenPlateEditor(createdPlate.id)
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_plate_synthetic_uv_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Science,
                        contentDescription = null,
                        tint = PrimaryPurple,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Use Synthetic UV-254 Silica Canvas",
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryPurple
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberedSectionHeader(
    stepNumber: String,
    badgeColor: Color,
    title: String,
    subtitle: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = badgeColor.copy(alpha = 0.15f),
            modifier = Modifier.size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stepNumber,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    fontSize = 14.sp
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Tab 1 — Section Card [1]: Latest Status (Compact Highlighted Metric Banner).
 */
@Composable
private fun LatestStatusCompactSectionCard(
    profile: TlcReactionProfile,
    platesWithSpots: List<TlcPlateWithSpots>,
    timelineAnalysis: TlcTimelineAnalysisResult
) {
    val latestPlate = platesWithSpots.lastOrNull()?.plate
    val latestPct = timelineAnalysis.latestProgressPercent
    val pctDisplay = if (latestPct != null) "$latestPct%" else "—"
    val plateCountText = if (platesWithSpots.size == 1) "1 TLC Plate" else "${platesWithSpots.size} TLC Plates"
    val latestTimeText = latestPlate?.timeLabel?.ifBlank { "Latest Plate" } ?: "No plates recorded"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("section_latest_status_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NumberedSectionHeader(
                stepNumber = "1",
                badgeColor = EmeraldGreen,
                title = "Latest Reaction Status",
                subtitle = "${profile.solventSystem} • ${profile.stationaryPhase.shortLabel}"
            )

            // Highlighted Metric Banner (matching Species Concentration Calculator style)
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = timelineAnalysis.overallStatus,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$plateCountText • Latest: $latestTimeText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Bold Primary/Blue Pill Badge displaying Conversion %
                    Surface(
                        color = CyanPrimary,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = pctDisplay,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 17.sp,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "Conversion",
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (profile.notes.isNotBlank()) {
                Text(
                    text = profile.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Tab 1 — Section Card [2]: Chronological TLC Plates.
 */
@Composable
private fun ChronologicalPlatesSectionCard(
    platesWithSpots: List<TlcPlateWithSpots>,
    onOpenEditor: (plateId: String) -> Unit,
    onRequestDelete: (plate: TlcPlateEntry) -> Unit,
    onAddFirstPlate: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("section_chronological_plates_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NumberedSectionHeader(
                stepNumber = "2",
                badgeColor = CyanPrimary,
                title = "Chronological TLC Plates (${platesWithSpots.size})",
                subtitle = "Tap any plate to open the interactive Rf & spot analyzer"
            )

            if (platesWithSpots.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BackgroundLight,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddAPhoto,
                            contentDescription = null,
                            tint = PrimaryPurple.copy(alpha = 0.65f),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No TLC Plates Recorded Yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = "Use the '+ Add TLC Plate' button below to capture a photo or import from your gallery.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onAddFirstPlate,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PrimaryPurple)
                        ) {
                            Text("Add First TLC Plate", color = PrimaryPurple, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    platesWithSpots.forEachIndexed { index, item ->
                        TlcPlateTimelineRowCard(
                            sequenceNumber = index + 1,
                            plateWithSpots = item,
                            onOpenEditor = { onOpenEditor(item.plate.id) },
                            onRequestDelete = { onRequestDelete(item.plate) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TlcPlateTimelineRowCard(
    sequenceNumber: Int,
    plateWithSpots: TlcPlateWithSpots,
    onOpenEditor: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val plate = plateWithSpots.plate
    val spots = plateWithSpots.spots

    val thumbnailBitmap by produceState<Bitmap?>(initialValue = null, key1 = plate.imagePath) {
        value = withContext(Dispatchers.IO) {
            TlcImageStorage.loadBitmap(plate.imagePath)
        }
    }

    val pct = plate.estimatedProgressPercent
    val (statusBgColor, statusTextColor) = when {
        pct != null && pct >= 100 -> Color(0xFFDCFCE7) to Color(0xFF15803D)
        pct != null && pct > 0 -> Color(0xFFFEF3C7) to Color(0xFFB45309)
        pct != null && pct == 0 -> Color(0xFFE0E7FF) to Color(0xFF4338CA)
        else -> Color(0xFFF1F5F9) to Color(0xFF475569)
    }

    // Deduplicate spot chips by unique species (normalized name) + average Rf
    val deduplicatedChips = remember(spots) {
        if (spots.isEmpty()) {
            emptyList()
        } else {
            spots
                .groupBy { spot ->
                    val clean = spot.name.trim()
                    if (clean.isNotEmpty()) clean.lowercase(Locale.US) else spot.role.name
                }
                .values
                .map { group ->
                    val representative = group.first()
                    val avgRf = group.map { it.rfValue.coerceIn(0f, 1f) }.average().toFloat()
                    val role = group.map { it.role }.firstOrNull { it != TlcSpotRole.UNKNOWN }
                        ?: representative.role
                    val cleanName = representative.name.trim().ifEmpty { role.shortCode }
                    val compactLabel = if (cleanName.length > 16) {
                        role.shortCode
                    } else {
                        cleanName
                    }
                    DeduplicatedPlateSpeciesChip(
                        displayLabel = compactLabel,
                        role = role,
                        averageRf = avgRf
                    )
                }
                .sortedBy { it.averageRf }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BackgroundLight,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenEditor() }
            .testTag("tlc_plate_card_${plate.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Saved TLC Thumbnail Image with Mini Guides & Spot Dots
            Box(
                modifier = Modifier
                    .width(68.dp)
                    .height(96.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFA8E098))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            ) {
                val bmp = thumbnailBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "TLC Plate Thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                    val frontY = plate.solventFrontY.coerceIn(0f, 1f) * size.height
                    val baseY = plate.baselineY.coerceIn(0f, 1f) * size.height

                    drawLine(
                        color = CyanPrimary,
                        start = Offset(0f, frontY),
                        end = Offset(size.width, frontY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    drawLine(
                        color = Color(0xFFDC2626),
                        start = Offset(0f, baseY),
                        end = Offset(size.width, baseY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = dashEffect
                    )

                    spots.forEach { spot ->
                        val cx = spot.x.coerceIn(0f, 1f) * size.width
                        val cy = spot.y.coerceIn(0f, 1f) * size.height
                        val dotColor = Color(spot.role.colorHex)
                        drawCircle(
                            color = Color.White,
                            radius = 4.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = dotColor,
                            radius = 2.8.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                    }
                }
            }

            // Right Column: Timestamp, Status Pill, Max-2-line Note, and Deduplicated Species Rf Chips
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = PrimaryPurple,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = plate.timeLabel.ifBlank { "Plate #$sequenceNumber" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onRequestDelete,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("delete_tlc_plate_${plate.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete TLC Plate",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Single clean status pill
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusBgColor
                ) {
                    Text(
                        text = plate.progressStatus.ifBlank {
                            pct?.let { "$it% Conversion" } ?: "Tap to Analyze"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusTextColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // Max-2-line note
                if (plate.notes.isNotBlank()) {
                    Text(
                        text = plate.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Deduplicated Species Rf Chips (1 chip per unique species)
                if (deduplicatedChips.isEmpty()) {
                    Text(
                        text = "Tap to mark baseline, solvent front & spots",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryPurple,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        deduplicatedChips.forEach { chip ->
                            val chipColor = Color(chip.role.colorHex)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, chipColor.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%s • %.2f",
                                        chip.displayLabel,
                                        chip.averageRf
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = chipColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tab 2 — Section Card [1]: Reaction Progress & Timeline.
 */
@Composable
private fun ReactionProgressTimelineSectionCard(
    timelineAnalysis: TlcTimelineAnalysisResult,
    platesWithSpots: List<TlcPlateWithSpots>,
    latestPlateProgress: PlateProgressResult? = null
) {
    val latestPct = latestPlateProgress?.percent ?: timelineAnalysis.latestProgressPercent ?: 0
    val hasProgress = (latestPlateProgress?.percent ?: timelineAnalysis.latestProgressPercent) != null
    val method = latestPlateProgress?.method
    val warnings = latestPlateProgress?.warnings.orEmpty()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("overall_reaction_progress_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    NumberedSectionHeader(
                        stepNumber = "1",
                        badgeColor = EmeraldGreen,
                        title = "Reaction Progress & Timeline",
                        subtitle = "Optical conversion estimate across chronological TLC plates"
                    )
                }

                if (method != null) {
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
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = methodBg,
                        border = BorderStroke(1.dp, methodText.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .testTag("tlc_timeline_method_badge")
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
            }

            // Highlighted Metric Banner with Bold Blue Pill Badge
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = method?.displayName ?: "Overall Conversion Status",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = timelineAnalysis.overallStatus,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            color = if (hasProgress && latestPct >= 100) EmeraldGreen else CyanPrimary,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = if (hasProgress) "$latestPct%" else "—",
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 17.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "Conversion",
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (latestPct.coerceIn(0, 100)) / 100f },
                        color = if (latestPct >= 100) EmeraldGreen else CyanPrimary,
                        trackColor = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )

                    Text(
                        text = timelineAnalysis.trendSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Chemistry Warnings / Calibration Info Rows underneath the metric banner
            if (warnings.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    warnings.forEach { warningText ->
                        val isAlert = warningText.contains("Byproduct", ignoreCase = true) ||
                            warningText.contains("darker than", ignoreCase = true) ||
                            warningText.contains("intermediate", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isAlert) Color(0xFFFFFBEB) else BackgroundLight,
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

            // Clean Horizontal Scrollable Timeline Chips (e.g. "09:30 → 0%", "10:15 → 64%")
            if (platesWithSpots.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    platesWithSpots.forEachIndexed { idx, item ->
                        val plate = item.plate
                        val pctText = plate.estimatedProgressPercent?.let { "$it%" } ?: "—"
                        val timeText = plate.timeLabel
                            .substringBefore("•")
                            .trim()
                            .ifBlank { "Plate #${idx + 1}" }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BackgroundLight,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "$timeText →",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = pctText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        if (idx < platesWithSpots.lastIndex) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tab 2 — Section Card [2]: Species Polarity Ranking.
 */
@Composable
private fun SpeciesPolarityRankingSectionCard(
    stationaryPhase: TlcStationaryPhase,
    ranking: List<TlcPolarityRankEntry>
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("overall_polarity_ranking_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NumberedSectionHeader(
                stepNumber = "2",
                badgeColor = CyanPrimary,
                title = "Species Polarity Ranking",
                subtitle = "Most Polar → Least Polar (${stationaryPhase.shortLabel})"
            )

            if (ranking.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BackgroundLight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No chemical spots annotated yet. Open a TLC plate and mark spots to rank their relative polarity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ranking.forEach { entry ->
                        val roleColor = Color(entry.role.colorHex)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BackgroundLight,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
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
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                ) {
                                    // Rank Circle (#1, #2, ...)
                                    Surface(
                                        shape = CircleShape,
                                        color = CyanPrimary.copy(alpha = 0.14f),
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "#${entry.rank}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = CyanPrimary,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    // Species Name & Polarity Subtitle
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = TextDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${entry.polarityLabel} • ${entry.spotCount} spot(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Single-line role chip (never wraps mid-word)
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
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                // Crisp monospaced Rf pill on the right
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = PrimaryPurple.copy(alpha = 0.10f)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "Rf = %.2f", entry.averageRf),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryPurple,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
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
