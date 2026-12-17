package com.example.ui.wellness.timeline

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AudioGuidePlaceholderSheet
import com.example.ui.components.ToolScienceSheet
import kotlinx.coroutines.launch
import java.util.UUID

// Modern Lab Instrument Theme Colors
private val DarkInstrumentBg = Color(0xFF0F172A)
private val InstrumentSurface = Color(0xFF1E293B)
private val NeonEmerald = Color(0xFF10B981)
private val NeonCyan = Color(0xFF06B6D4)
private val NeonAmber = Color(0xFFF59E0B)
private val NeonRose = Color(0xFFF43F5E)
private val CardBorderColor = Color(0xFF334155)

private val TaskColorOptions = listOf(
    "#10B981", // Emerald
    "#3B82F6", // Royal Blue
    "#8B5CF6", // Purple
    "#F59E0B", // Amber
    "#EC4899", // Pink
    "#06B6D4", // Cyan
    "#EF4444", // Crimson
    "#6366F1"  // Indigo
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabTimelineScreen(
    viewModel: LabTimelineViewModel,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showMenu by remember { mutableStateOf(false) }
    var showRoutineDropdown by remember { mutableStateOf(false) }
    var showDeleteRoutineConfirm by remember { mutableStateOf(false) }
    var showAudioGuideSheet by remember { mutableStateOf(false) }
    var showScienceSheet by remember { mutableStateOf(false) }

    val currentRoutine = uiState.currentRoutine

    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { /* permission handled */ }

        LaunchedEffect(Unit) {
            TimelineNotificationHelper.ensureChannel(context)
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    } else {
        LaunchedEffect(Unit) {
            TimelineNotificationHelper.ensureChannel(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 4.dp)
                    ) {
                        Text(
                            text = "Lab Timeline & Routine Scheduler",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Concurrent Gantt & parallel lab tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("timeline_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showAudioGuideSheet = true },
                            modifier = Modifier.testTag("timeline_audio_guide_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.HelpOutline,
                                contentDescription = "Audio Guide"
                            )
                        }
                        IconButton(
                            onClick = { showScienceSheet = true },
                            modifier = Modifier.testTag("timeline_science_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = "Science Behind Lab Timeline"
                            )
                        }

                        // More Options Menu
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.testTag("timeline_more_menu_button")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More options")
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (uiState.soundEnabled) "Sound Alerts: On" else "Sound Alerts: Off"
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        viewModel.toggleSound()
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (uiState.soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                            contentDescription = null
                                        )
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("New Routine") },
                                    onClick = {
                                        showMenu = false
                                        viewModel.openCreateRoutineDialog()
                                    },
                                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) }
                                )
                                if (currentRoutine != null) {
                                    DropdownMenuItem(
                                        text = { Text("Rename Routine") },
                                        onClick = {
                                            showMenu = false
                                            viewModel.openEditRoutineDialog(currentRoutine)
                                        },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Duplicate Routine") },
                                        onClick = {
                                            showMenu = false
                                            viewModel.duplicateRoutine(currentRoutine.id)
                                        },
                                        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) }
                                    )
                                    if (uiState.routines.size > 1) {
                                        DropdownMenuItem(
                                            text = { Text("Delete Routine", color = MaterialTheme.colorScheme.error) },
                                            onClick = {
                                                showMenu = false
                                                showDeleteRoutineConfirm = true
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        )
                                    }
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Reset to Preset Protocols") },
                                    onClick = {
                                        showMenu = false
                                        viewModel.resetToDefaults()
                                    },
                                    leadingIcon = { Icon(Icons.Default.Restore, contentDescription = null) }
                                )
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.openAddTaskDialog() },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add Task") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("timeline_add_task_fab")
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // In-App Alert Banner (Task Started or Completed)
            item {
                AnimatedVisibility(
                    visible = uiState.activeAlert != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    uiState.activeAlert?.let { alert ->
                        AlertBanner(
                            alert = alert,
                            onDismiss = { viewModel.dismissAlert() }
                        )
                    }
                }
            }

            // Routine Selector & Manage Bar
            item {
                RoutineSwitcherBar(
                    routines = uiState.routines,
                    selectedRoutine = currentRoutine,
                    showDropdown = showRoutineDropdown,
                    onToggleDropdown = { showRoutineDropdown = !showRoutineDropdown },
                    onSelectRoutine = {
                        showRoutineDropdown = false
                        viewModel.selectRoutine(it.id)
                    },
                    onCreateNew = {
                        showRoutineDropdown = false
                        viewModel.openCreateRoutineDialog()
                    }
                )
            }

            // Live Digital Instrument Timer Card
            item {
                LiveSessionDashboardCard(
                    status = uiState.sessionStatus,
                    elapsedSeconds = uiState.elapsedSeconds,
                    routine = currentRoutine,
                    onStart = { viewModel.startSession() },
                    onPause = { viewModel.pauseSession() },
                    onResume = { viewModel.resumeSession() },
                    onReset = { viewModel.resetSession() },
                    onJump = { deltaSec -> viewModel.jumpSeconds(deltaSec) }
                )
            }

            // Timeline View Section Header with Integrated 2-Option Segmented View Switcher
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        ) {
                            Text(
                                text = if (uiState.viewMode == TimelineViewMode.GANTT_CHART) {
                                    "Multi-Track Concurrent Timeline"
                                } else {
                                    "Chronological Task Schedule"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val activeCount = currentRoutine?.tasks?.count {
                                it.getState(uiState.elapsedSeconds) == TaskState.ACTIVE
                            } ?: 0
                            Text(
                                text = "$activeCount active • ${currentRoutine?.tasks?.size ?: 0} total scheduled",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        TimelineViewModeSegmentedPill(
                            selectedMode = uiState.viewMode,
                            onSelectMode = { viewModel.setViewMode(it) }
                        )
                    }

                    if (uiState.viewMode == TimelineViewMode.TASK_CARDS) {
                        TrackFilterRow(
                            selectedTrack = uiState.filterTrack,
                            onSelectTrack = { viewModel.setFilterTrack(it) }
                        )
                    }
                }
            }

            // Main Content: Gantt Chart or Task Cards
            if (currentRoutine == null || currentRoutine.tasks.isEmpty()) {
                item {
                    EmptyTimelineCard(onAddTask = { viewModel.openAddTaskDialog() })
                }
            } else {
                if (uiState.viewMode == TimelineViewMode.GANTT_CHART) {
                    item {
                        GanttTimelineChart(
                            routine = currentRoutine,
                            elapsedSeconds = uiState.elapsedSeconds,
                            sessionStatus = uiState.sessionStatus,
                            sessionStartTime = uiState.sessionStartTime,
                            onTaskClick = { viewModel.openEditTaskDialog(it) },
                            onJumpToMinute = { viewModel.setSessionMinute(it) }
                        )
                    }
                } else {
                    val filteredTasks = currentRoutine.tasks
                        .filter { uiState.filterTrack == null || it.track == uiState.filterTrack }
                        .sortedBy { it.startMinute }

                    items(filteredTasks, key = { it.id }) { task ->
                        TaskScheduleCard(
                            task = task,
                            elapsedSeconds = uiState.elapsedSeconds,
                            sessionStartTime = uiState.sessionStartTime,
                            onEdit = { viewModel.openEditTaskDialog(task) },
                            onDelete = { viewModel.deleteTask(task.id) }
                        )
                    }
                }
            }

            // Bottom Spacing for FAB clearance
            item {
                Spacer(modifier = Modifier.height(88.dp))
            }
        }
    }

    if (showAudioGuideSheet) {
        AudioGuidePlaceholderSheet(
            toolName = "Concurrent Gantt & parallel lab tracks",
            title = "Audio Guide — Lab Timeline",
            accentColor = NeonEmerald,
            onDismiss = { showAudioGuideSheet = false }
        )
    }

    if (showScienceSheet) {
        ToolScienceSheet(
            title = "Science Behind Lab Timeline",
            accentColor = NeonEmerald,
            onDismiss = { showScienceSheet = false }
        )
    }

    // Add Task Dialog
    if (uiState.isAddingTask) {
        TaskEditDialog(
            task = null,
            onDismiss = { viewModel.closeAddTaskDialog() },
            onSave = { newTask -> viewModel.saveTask(newTask, isEdit = false) }
        )
    }

    // Edit Task Dialog
    uiState.editingTask?.let { taskToEdit ->
        TaskEditDialog(
            task = taskToEdit,
            onDismiss = { viewModel.closeEditTaskDialog() },
            onSave = { updatedTask -> viewModel.saveTask(updatedTask, isEdit = true) }
        )
    }

    // Create Routine Dialog
    if (uiState.isCreatingRoutine) {
        RoutineEditDialog(
            routine = null,
            onDismiss = { viewModel.closeCreateRoutineDialog() },
            onSave = { name, desc -> viewModel.createRoutine(name, desc) }
        )
    }

    // Edit Routine Dialog
    uiState.editingRoutine?.let { routineToEdit ->
        RoutineEditDialog(
            routine = routineToEdit,
            onDismiss = { viewModel.closeEditRoutineDialog() },
            onSave = { name, desc -> viewModel.updateRoutine(routineToEdit.id, name, desc) }
        )
    }

    // Confirm Delete Routine Dialog
    if (showDeleteRoutineConfirm && currentRoutine != null) {
        AlertDialog(
            onDismissRequest = { showDeleteRoutineConfirm = false },
            title = { Text("Delete Routine?") },
            text = { Text("Are you sure you want to delete \"${currentRoutine.name}\"? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteRoutineConfirm = false
                        viewModel.deleteRoutine(currentRoutine.id)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteRoutineConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ----------------------------------------------------
// Alert Banner Component
// ----------------------------------------------------

@Composable
private fun AlertBanner(
    alert: TimelineAlert,
    onDismiss: () -> Unit
) {
    val isCompleted = alert.type == TimelineAlertType.TASK_COMPLETED
    val containerBg = if (isCompleted) Color(0xFF065F46) else Color(0xFF1E3A8A)
    val accentColor = if (isCompleted) NeonEmerald else NeonCyan

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = containerBg),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RocketLaunch,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    text = alert.message,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Text(
                    text = "${alert.track} • Alert Chime Triggered",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }

            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color.White.copy(alpha = 0.8f))
            }
        }
    }
}

// ----------------------------------------------------
// Routine Switcher Bar
// ----------------------------------------------------

@Composable
private fun RoutineSwitcherBar(
    routines: List<LabTimelineRoutine>,
    selectedRoutine: LabTimelineRoutine?,
    showDropdown: Boolean,
    onToggleDropdown: () -> Unit,
    onSelectRoutine: (LabTimelineRoutine) -> Unit,
    onCreateNew: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleDropdown)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f, fill = false)) {
                        Text(
                            text = selectedRoutine?.name ?: "Select Routine",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = "Expand Routines",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DropdownMenu(
                    expanded = showDropdown,
                    onDismissRequest = onToggleDropdown
                ) {
                    routines.forEach { r ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        r.name,
                                        fontWeight = if (r.id == selectedRoutine?.id) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (!r.description.isNullOrBlank()) {
                                        Text(
                                            r.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            trailingIcon = {
                                if (r.id == selectedRoutine?.id) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            },
                            onClick = { onSelectRoutine(r) }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("+ Create New Routine") },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                        onClick = onCreateNew
                    )
                }
            }

            OutlinedButton(
                onClick = onCreateNew,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

// ----------------------------------------------------
// Live Session Timer Dashboard Card
// ----------------------------------------------------

@Composable
private fun LiveSessionDashboardCard(
    status: TimelineSessionStatus,
    elapsedSeconds: Int,
    routine: LabTimelineRoutine?,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReset: () -> Unit,
    onJump: (Int) -> Unit
) {
    val isRunning = status == TimelineSessionStatus.RUNNING
    val isPaused = status == TimelineSessionStatus.PAUSED

    val hours = elapsedSeconds / 3600
    val minutes = (elapsedSeconds % 3600) / 60
    val seconds = elapsedSeconds % 60
    val timeFormatted = String.format("%02d:%02d:%02d", hours, minutes, seconds)

    val activeTasks = routine?.tasks?.filter { it.getState(elapsedSeconds) == TaskState.ACTIVE } ?: emptyList()
    val upcomingTasks = routine?.tasks?.filter { it.getState(elapsedSeconds) == TaskState.UPCOMING }?.sortedBy { it.startMinute } ?: emptyList()
    val completedTasks = routine?.tasks?.filter { it.getState(elapsedSeconds) == TaskState.COMPLETED } ?: emptyList()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = DarkInstrumentBg),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, CardBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Status and Track summary row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Session State Pill
                val (statusText, statusBg, statusColor) = when (status) {
                    TimelineSessionStatus.IDLE -> Triple("SESSION READY", Color(0xFF334155), Color(0xFF94A3B8))
                    TimelineSessionStatus.RUNNING -> Triple("🟢 Session in Progress ($timeFormatted)", Color(0xFF065F46), NeonEmerald)
                    TimelineSessionStatus.PAUSED -> Triple("SESSION PAUSED", Color(0xFF78350F), NeonAmber)
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = statusBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor
                        )
                    }
                }

                // Quick stats + Reset Session button neatly anchored top-right
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${completedTasks.size}/${routine?.tasks?.size ?: 0} Finished",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier.testTag("timeline_reset_session_btn")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(InstrumentSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Reset Session",
                                tint = Color(0xFFCBD5E1),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Big Digital Lab Clock: T + 00:00:00
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "T + ",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B)
                    )
                )
                Text(
                    text = timeFormatted,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        color = if (isRunning) NeonEmerald else if (isPaused) NeonAmber else Color.White
                    )
                )
            }

            Spacer(Modifier.height(10.dp))

            // Concurrent Tasks Overview Pill Chips
            if (activeTasks.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = InstrumentSurface,
                    border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.4f))
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = NeonEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Currently Running (${activeTasks.size}):",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = NeonEmerald
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        activeTasks.forEach { task ->
                            val remSec = task.getRemainingSeconds(elapsedSeconds)
                            val remM = remSec / 60
                            val remS = remSec % 60
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "• ${task.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${remM}m ${remS}s left",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = NeonCyan
                                )
                            }
                        }
                    }
                }
            } else if (upcomingTasks.isNotEmpty()) {
                val next = upcomingTasks.first()
                val secUntil = next.getSecondsUntilStart(elapsedSeconds)
                val uM = secUntil / 60
                val uS = secUntil % 60
                Text(
                    text = "Next: \"${next.title}\" starts in ${uM}m ${uS}s",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8)
                )
            } else if (completedTasks.isNotEmpty() && completedTasks.size == (routine?.tasks?.size ?: 0)) {
                Text(
                    text = "🎉 All protocol steps completed!",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = NeonEmerald
                )
            }

            Spacer(Modifier.height(16.dp))

            // Action Buttons Row (-5m | Start Lab Session | +5m) with generous breathing room
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // -5 Min Jump
                FilledTonalButton(
                    onClick = { onJump(-300) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = InstrumentSurface,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("timeline_jump_minus_5m")
                ) {
                    Text(
                        text = "-5m",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // Primary Start / Pause / Resume Button
                Button(
                    onClick = {
                        when (status) {
                            TimelineSessionStatus.IDLE -> onStart()
                            TimelineSessionStatus.RUNNING -> onPause()
                            TimelineSessionStatus.PAUSED -> onResume()
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("timeline_start_pause_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) NeonRose else NeonEmerald,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when (status) {
                            TimelineSessionStatus.IDLE -> "Start Lab Session"
                            TimelineSessionStatus.RUNNING -> "Pause Session"
                            TimelineSessionStatus.PAUSED -> "Resume Session"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // +5 Min Jump
                FilledTonalButton(
                    onClick = { onJump(300) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = InstrumentSurface,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("timeline_jump_plus_5m")
                ) {
                    Text(
                        text = "+5m",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

// ----------------------------------------------------
// Multi-Track Visual Gantt Timeline Chart
// ----------------------------------------------------

@Composable
private fun GanttTimelineChart(
    routine: LabTimelineRoutine,
    elapsedSeconds: Int,
    sessionStatus: TimelineSessionStatus,
    sessionStartTime: java.time.LocalTime,
    onTaskClick: (TimelineTask) -> Unit,
    onJumpToMinute: (Int) -> Unit
) {
    val totalMins = maxOf(60, routine.totalDurationMinutes + 15)
    val minuteWidthDp = 5.5.dp // Width per minute in horizontal scroll
    val chartWidthDp = (totalMins * minuteWidthDp.value).dp

    val elapsedMinutes = elapsedSeconds / 60f
    val scrubberOffsetDp = (elapsedMinutes * minuteWidthDp.value).dp

    val scrollState = rememberScrollState()
    val timeFormatter = remember { java.time.format.DateTimeFormatter.ofPattern("HH:mm") }
    val secondsFormatter = remember { java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Professional Legend & Clock Needle Header
            val currentPlayheadFormatted = remember(sessionStartTime, elapsedSeconds) {
                sessionStartTime.plusSeconds(elapsedSeconds.toLong()).format(secondsFormatter)
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Current Needle Clock Time Indicator
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444))
                        )
                        Text(
                            text = "Current Time: ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = currentPlayheadFormatted,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = Color(0xFFEF4444)
                        )
                    }

                    // Right: Legend Instruction (clean, single-line, no squished scroll helper)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Tap block to edit",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Horizontally Scrollable Gantt Canvas with Dedicated Top Playhead Cap Lane
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            ) {
                Column(
                    modifier = Modifier
                        .width(chartWidthDp)
                        .padding(top = 22.dp)
                ) {
                    // Time Axis Header with Real Clock Time
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                RoundedCornerShape(6.dp)
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (m in 0..totalMins step 15) {
                            val boxWidth = (15 * minuteWidthDp.value).dp
                            val tickTime = sessionStartTime.plusMinutes(m.toLong())
                            val clockFormatted = tickTime.format(timeFormatter)
                            Box(
                                modifier = Modifier
                                    .width(boxWidth)
                                    .clickable { onJumpToMinute(m) },
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = clockFormatted,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Swimlane Tracks
                    TimelineTrack.entries.forEach { track ->
                        val trackTasks = routine.tasks.filter { it.track == track.label }
                        SwimlaneTrackRow(
                            track = track,
                            tasks = trackTasks,
                            minuteWidthDp = minuteWidthDp.value,
                            elapsedSeconds = elapsedSeconds,
                            onTaskClick = onTaskClick
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }

                // Continuous Vertical Red Line Overlay (DAW / Video Editor Playhead)
                Box(
                    modifier = Modifier.matchParentSize()
                ) {
                    val needleLineX = scrubberOffsetDp.coerceIn(1.dp, (chartWidthDp - 2.dp).coerceAtLeast(1.dp))
                    val badgeMaxX = (chartWidthDp - 58.dp).coerceAtLeast(4.dp)
                    val clampedBadgeX = (scrubberOffsetDp - 24.dp).coerceIn(4.dp, badgeMaxX)

                    // Continuous thin vertical red needle (2.dp wide) starting right under the playhead pill
                    Box(
                        modifier = Modifier
                            .offset(x = needleLineX, y = 18.dp)
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(Color(0xFFEF4444))
                    )

                    // Scrubber Top Playhead Cap clamped safely inside the ruler so it never clips or overlaps ticks
                    val needleClockTime = remember(sessionStartTime, elapsedSeconds) {
                        sessionStartTime.plusSeconds(elapsedSeconds.toLong()).format(timeFormatter)
                    }
                    Surface(
                        modifier = Modifier
                            .offset(x = clampedBadgeX, y = 0.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFEF4444),
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = needleClockTime,
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Sleek Elongated Horizontal Scroll Track & Arrow Indicator
            TimelineScrollTrackIndicator(
                scrollState = scrollState,
                totalMinutes = totalMins
            )
        }
    }
}

@Composable
private fun TimelineScrollTrackIndicator(
    scrollState: ScrollState,
    totalMinutes: Int
) {
    val coroutineScope = rememberCoroutineScope()
    val maxScroll = scrollState.maxValue
    val currentScroll = scrollState.value
    val viewportSize = scrollState.viewportSize

    val scrollFraction = if (maxScroll > 0) {
        (currentScroll.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val viewportFraction = if (maxScroll + viewportSize > 0 && viewportSize > 0) {
        (viewportSize.toFloat() / (maxScroll + viewportSize).toFloat()).coerceIn(0.14f, 1f)
    } else {
        0.25f
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val activeTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val subtleTickColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val canScrollLeft = currentScroll > 4
    val canScrollRight = maxScroll == 0 || currentScroll < maxScroll - 4

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TIMELINE SCROLL TRACK",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (maxScroll > 0) {
                        "${(scrollFraction * 100).toInt()}% • ${totalMinutes}m span"
                    } else {
                        "${totalMinutes}m span"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(5.dp))

            // Elongated Track Line with Arrow Heads & Dynamic Thumb
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .pointerInput(maxScroll) {
                        if (maxScroll > 0) {
                            detectTapGestures { offset ->
                                val targetFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                coroutineScope.launch {
                                    scrollState.animateScrollTo((targetFraction * maxScroll).toInt())
                                }
                            }
                        }
                    }
                    .pointerInput(maxScroll) {
                        if (maxScroll > 0) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val targetFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                coroutineScope.launch {
                                    scrollState.scrollTo((targetFraction * maxScroll).toInt())
                                }
                            }
                        }
                    }
            ) {
                val centerY = size.height / 2f
                val arrowSize = 5.dp.toPx()
                val strokeWidth = 2.2.dp.toPx()
                val trackStartX = arrowSize + 4.dp.toPx()
                val trackEndX = size.width - arrowSize - 4.dp.toPx()
                val trackLength = (trackEndX - trackStartX).coerceAtLeast(1f)

                // 1. Subtle graduation ticks along the elongated track
                val tickCount = 12
                for (i in 0..tickCount) {
                    val tickX = trackStartX + (trackLength * i / tickCount.toFloat())
                    val tickHalfHeight = if (i % 3 == 0) 3.5.dp.toPx() else 2.dp.toPx()
                    drawLine(
                        color = subtleTickColor,
                        start = Offset(tickX, centerY - tickHalfHeight),
                        end = Offset(tickX, centerY + tickHalfHeight),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // 2. Full-length base track line
                drawLine(
                    color = trackColor,
                    start = Offset(0f, centerY),
                    end = Offset(size.width, centerY),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )

                // 3. Dynamic viewport thumb & active progress line
                val thumbWidth = (trackLength * viewportFraction).coerceIn(28.dp.toPx(), trackLength)
                val availableTravel = (trackLength - thumbWidth).coerceAtLeast(0f)
                val thumbStartX = trackStartX + availableTravel * scrollFraction
                val thumbCenterX = thumbStartX + thumbWidth / 2f

                // Active trail line from start to thumb
                if (thumbStartX > trackStartX) {
                    drawLine(
                        color = activeTrackColor,
                        start = Offset(0f, centerY),
                        end = Offset(thumbStartX, centerY),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                }

                // Sleek elongated pill thumb on the track
                val thumbHeight = 6.dp.toPx()
                drawRoundRect(
                    color = primaryColor,
                    topLeft = Offset(thumbStartX, centerY - thumbHeight / 2f),
                    size = Size(thumbWidth, thumbHeight),
                    cornerRadius = CornerRadius(thumbHeight / 2f, thumbHeight / 2f)
                )

                // Subtle directional arrow chevron inside or at the leading edge of the thumb
                val miniArrow = 2.2.dp.toPx()
                drawLine(
                    color = Color.White.copy(alpha = 0.9f),
                    start = Offset(thumbCenterX - miniArrow, centerY - miniArrow),
                    end = Offset(thumbCenterX + miniArrow, centerY),
                    strokeWidth = 1.3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.9f),
                    start = Offset(thumbCenterX - miniArrow, centerY + miniArrow),
                    end = Offset(thumbCenterX + miniArrow, centerY),
                    strokeWidth = 1.3.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // 4. Left Arrow Head (start of track line)
                val leftArrowColor = if (canScrollLeft) primaryColor else trackColor
                val leftArrowPath = Path().apply {
                    moveTo(arrowSize, centerY - arrowSize * 0.85f)
                    lineTo(0f, centerY)
                    lineTo(arrowSize, centerY + arrowSize * 0.85f)
                }
                drawPath(
                    path = leftArrowPath,
                    color = leftArrowColor,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // 5. Right Arrow Head (end of track line, pointing right along scroll axis)
                val rightArrowColor = if (canScrollRight) primaryColor else trackColor
                val rightArrowPath = Path().apply {
                    moveTo(size.width - arrowSize, centerY - arrowSize * 0.85f)
                    lineTo(size.width, centerY)
                    lineTo(size.width - arrowSize, centerY + arrowSize * 0.85f)
                }
                drawPath(
                    path = rightArrowPath,
                    color = rightArrowColor,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun SwimlaneTrackRow(
    track: TimelineTrack,
    tasks: List<TimelineTask>,
    minuteWidthDp: Float,
    elapsedSeconds: Int,
    onTaskClick: (TimelineTask) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // Track Name Label
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(android.graphics.Color.parseColor(track.defaultColor)))
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = track.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Track Swimlane Container
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    RoundedCornerShape(8.dp)
                )
                .border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    RoundedCornerShape(8.dp)
                )
        ) {
            tasks.forEach { task ->
                val leftOffsetDp = (task.startMinute * minuteWidthDp).dp
                val blockWidthDp = (maxOf(1, task.durationMinutes) * minuteWidthDp).dp
                val state = task.getState(elapsedSeconds)
                val progress = task.getProgress(elapsedSeconds)

                val blockColor = try {
                    Color(android.graphics.Color.parseColor(task.color))
                } catch (_: Exception) {
                    Color(android.graphics.Color.parseColor(track.defaultColor))
                }

                Surface(
                    modifier = Modifier
                        .offset(x = leftOffsetDp, y = 4.dp)
                        .width(blockWidthDp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onTaskClick(task) },
                    shape = RoundedCornerShape(8.dp),
                    color = blockColor.copy(alpha = if (state == TaskState.COMPLETED) 0.5f else 0.85f),
                    border = BorderStroke(
                        if (state == TaskState.ACTIVE) 2.dp else 1.dp,
                        if (state == TaskState.ACTIVE) Color.White else blockColor
                    ),
                    shadowElevation = if (state == TaskState.ACTIVE) 4.dp else 1.dp
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Progress Fill for Active task
                        if (state == TaskState.ACTIVE && progress > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(progress)
                                    .background(Color.White.copy(alpha = 0.28f))
                            )
                        }

                        // Content
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state == TaskState.COMPLETED) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            } else if (state == TaskState.ACTIVE) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            }

                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${task.durationMinutes}m",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------
// Chronological Task List View Cards
// ----------------------------------------------------

@Composable
private fun TimelineViewModeSegmentedPill(
    selectedMode: TimelineViewMode,
    onSelectMode: (TimelineViewMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag("timeline_view_mode_switcher")
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val isGantt = selectedMode == TimelineViewMode.GANTT_CHART
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(width = 36.dp, height = 30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isGantt) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelectMode(TimelineViewMode.GANTT_CHART) }
                    .testTag("timeline_mode_gantt_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ViewTimeline,
                    contentDescription = "Gantt Timeline View",
                    tint = if (isGantt) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(width = 36.dp, height = 30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (!isGantt) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelectMode(TimelineViewMode.TASK_CARDS) }
                    .testTag("timeline_mode_list_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ViewList,
                    contentDescription = "Task List View",
                    tint = if (!isGantt) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun TrackFilterRow(
    selectedTrack: String?,
    onSelectTrack: (String?) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            FilterChip(
                selected = selectedTrack == null,
                onClick = { onSelectTrack(null) },
                label = { Text("All") },
                modifier = Modifier.height(32.dp)
            )
        }
        items(TimelineTrack.entries) { track ->
            FilterChip(
                selected = selectedTrack == track.label,
                onClick = { onSelectTrack(if (selectedTrack == track.label) null else track.label) },
                label = { Text(track.label.substringBefore(" ")) },
                modifier = Modifier.height(32.dp)
            )
        }
    }
}

@Composable
private fun TaskScheduleCard(
    task: TimelineTask,
    elapsedSeconds: Int,
    sessionStartTime: java.time.LocalTime,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val state = task.getState(elapsedSeconds)
    val timeFormatter = remember { java.time.format.DateTimeFormatter.ofPattern("HH:mm") }
    val startClock = sessionStartTime.plusMinutes(task.startMinute.toLong()).format(timeFormatter)
    val endClock = sessionStartTime.plusMinutes(task.endMinute.toLong()).format(timeFormatter)
    val progress = task.getProgress(elapsedSeconds)

    val blockColor = try {
        Color(android.graphics.Color.parseColor(task.color))
    } catch (_: Exception) {
        MaterialTheme.colorScheme.primary
    }

    val (badgeText, badgeBg, badgeTextColor) = when (state) {
        TaskState.UPCOMING -> Triple("UPCOMING", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        TaskState.ACTIVE -> Triple("ACTIVE NOW", Color(0xFF065F46), NeonEmerald)
        TaskState.COMPLETED -> Triple("COMPLETED", Color(0xFF1E293B), Color(0xFF94A3B8))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            if (state == TaskState.ACTIVE) 1.5.dp else 1.dp,
            if (state == TaskState.ACTIVE) NeonEmerald else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Header Row: Track Badge, Status Badge & Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(blockColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = task.track,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = blockColor
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = badgeTextColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Task", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Task", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Task Title
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )

            if (!task.description.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))

            // Time Info & Live Countdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$startClock → $endClock (${task.durationMinutes} min)",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (state) {
                    TaskState.ACTIVE -> {
                        val remSec = task.getRemainingSeconds(elapsedSeconds)
                        val rM = remSec / 60
                        val rS = remSec % 60
                        Text(
                            text = "Ends in ${rM}m ${rS}s",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = NeonEmerald
                        )
                    }
                    TaskState.UPCOMING -> {
                        val untilSec = task.getSecondsUntilStart(elapsedSeconds)
                        val uM = untilSec / 60
                        val uS = untilSec % 60
                        Text(
                            text = "Starts in ${uM}m ${uS}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                    TaskState.COMPLETED -> {
                        Text(
                            text = "Completed",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }

            // Progress Bar if running
            if (state == TaskState.ACTIVE) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = NeonEmerald,
                    trackColor = NeonEmerald.copy(alpha = 0.2f)
                )
            }
        }
    }
}

@Composable
private fun EmptyTimelineCard(onAddTask: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Outlined.ViewTimeline,
                contentDescription = null,
                modifier = Modifier.size(54.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "No Tasks Scheduled Yet",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Add concurrent tasks across Track A, Track B, and Track C to start plotting your laboratory session.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAddTask) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add First Task")
            }
        }
    }
}

// ----------------------------------------------------
// Dialogs: Task Edit & Routine Edit
// ----------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskEditDialog(
    task: TimelineTask?,
    onDismiss: () -> Unit,
    onSave: (TimelineTask) -> Unit
) {
    val isEdit = task != null
    var title by remember { mutableStateOf(task?.title ?: "") }
    var description by remember { mutableStateOf(task?.description ?: "") }
    var startMinuteText by remember { mutableStateOf((task?.startMinute ?: 0).toString()) }
    var durationMinutesText by remember { mutableStateOf((task?.durationMinutes ?: 15).toString()) }
    var selectedTrack by remember { mutableStateOf(task?.track ?: TimelineTrack.TRACK_A.label) }
    var selectedColor by remember { mutableStateOf(task?.color ?: "#10B981") }
    var showTrackMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isEdit) "Edit Lab Task" else "Add New Task")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title *") },
                    placeholder = { Text("e.g. Quench & Separatory Funnel Wash") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Track Selection Dropdown
                ExposedDropdownMenuBox(
                    expanded = showTrackMenu,
                    onExpandedChange = { showTrackMenu = it }
                ) {
                    OutlinedTextField(
                        value = selectedTrack,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Swimlane Track") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showTrackMenu) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = showTrackMenu,
                        onDismissRequest = { showTrackMenu = false }
                    ) {
                        TimelineTrack.entries.forEach { tr ->
                            DropdownMenuItem(
                                text = { Text(tr.label) },
                                onClick = {
                                    selectedTrack = tr.label
                                    selectedColor = tr.defaultColor
                                    showTrackMenu = false
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = startMinuteText,
                        onValueChange = { if (it.all { c -> c.isDigit() }) startMinuteText = it },
                        label = { Text("Start Minute (+min)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = durationMinutesText,
                        onValueChange = { if (it.all { c -> c.isDigit() }) durationMinutesText = it },
                        label = { Text("Duration (min)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }

                // Color Picker Chips
                Text("Color Tag:", style = MaterialTheme.typography.labelSmall)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(TaskColorOptions) { hex ->
                        val chipColor = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(chipColor)
                                .border(
                                    2.dp,
                                    if (selectedColor == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    CircleShape
                                )
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedColor == hex) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Protocol Notes / Reagents") },
                    placeholder = { Text("e.g. 50 mL brine wash, anhydrous Na2SO4") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sMin = startMinuteText.toIntOrNull() ?: 0
                    val durMin = maxOf(1, durationMinutesText.toIntOrNull() ?: 15)
                    val finalizedTask = TimelineTask(
                        id = task?.id ?: "task_${UUID.randomUUID()}",
                        title = title.trim().ifEmpty { "Untitled Task" },
                        description = description.trim().ifEmpty { null },
                        startMinute = sMin,
                        durationMinutes = durMin,
                        track = selectedTrack,
                        color = selectedColor
                    )
                    onSave(finalizedTask)
                },
                enabled = title.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun RoutineEditDialog(
    routine: LabTimelineRoutine?,
    onDismiss: () -> Unit,
    onSave: (String, String?) -> Unit
) {
    val isEdit = routine != null
    var name by remember { mutableStateOf(routine?.name ?: "") }
    var description by remember { mutableStateOf(routine?.description ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isEdit) "Rename Routine" else "Create Lab Routine")
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine Name *") },
                    placeholder = { Text("e.g. Suzuki Coupling Workup") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    placeholder = { Text("Summary of the experiment sequence") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, description) },
                enabled = name.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
