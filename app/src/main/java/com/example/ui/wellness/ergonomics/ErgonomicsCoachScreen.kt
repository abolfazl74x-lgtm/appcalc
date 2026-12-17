package com.example.ui.wellness.ergonomics

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AudioGuidePlaceholderSheet
import com.example.ui.components.ToolScienceSheet
import com.example.ui.wellness.tracker.WellnessTimePickerDialog
import kotlinx.coroutines.launch

private val SagePrimary = Color(0xFF2E7D6E)
private val SageContainer = Color(0xFFE2EFE9)
private val LavenderLight = Color(0xFFEDE9FE)
private val PurpleDeep = Color(0xFF6D28D9)

private enum class StretchTimeDialogMode {
    ACTIVE_START,
    ACTIVE_END
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ErgonomicsCoachScreen(
    viewModel: ErgonomicsCoachViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val exercises = uiState.currentRoutine.exercises
    val currentExercise = exercises.getOrNull(uiState.currentExerciseIndex) ?: exercises.first()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showAudioGuideSheet by remember { mutableStateOf(false) }
    var showScienceSheet by remember { mutableStateOf(false) }
    var showAddReminderSheet by remember { mutableStateOf(false) }
    var activeTimeDialogMode by remember { mutableStateOf<StretchTimeDialogMode?>(null) }

    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingNotificationAction
        pendingNotificationAction = null
        action?.invoke()
        if (!granted) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = "Notification permission denied. Enable notifications in Settings to receive stretch alerts.",
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingNotificationAction = action
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        action()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Stretch Coach & Ergonomics",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Pipetting, Microscopy & Fume Hood Relief",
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
                        modifier = Modifier.testTag("stretch_coach_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showAudioGuideSheet = true },
                            modifier = Modifier.testTag("stretch_audio_guide_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.HelpOutline,
                                contentDescription = "Audio Guide"
                            )
                        }
                        IconButton(
                            onClick = { showScienceSheet = true },
                            modifier = Modifier.testTag("stretch_science_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = "Science Behind Stretch Coach & Ergonomics"
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .testTag("stretch_coach_scroll_container"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Routine Selector Carousel
                item {
                    Text(
                        text = "Select Lab Routine:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ERGONOMIC_ROUTINES, key = { it.id }) { routine ->
                            val isSelected = routine.id == uiState.currentRoutine.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.selectRoutine(routine) },
                                label = { Text(routine.title, maxLines = 1) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null
                            )
                        }
                    }
                }

                // Routine Description Header
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = SageContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(SagePrimary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.SelfImprovement, contentDescription = null, tint = SagePrimary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = uiState.currentRoutine.title,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1B4332),
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = uiState.currentRoutine.subtitle,
                                    fontSize = 12.sp,
                                    color = Color(0xFF2D6A4F)
                                )
                            }
                        }
                    }
                }

                // Active Stretch Player Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Step counter + compact Reset button inside Exercise Card
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "EXERCISE ${uiState.currentExerciseIndex + 1} OF ${exercises.size}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SagePrimary,
                                    letterSpacing = 1.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 48.dp)
                                )
                                IconButton(
                                    onClick = { viewModel.resetRoutine() },
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .testTag("stretch_reset_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Restart Routine",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            Text(
                                text = currentExercise.name,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(6.dp))

                            // Target Muscle Pill
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = LavenderLight,
                                contentColor = PurpleDeep
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = currentExercise.targetMuscles,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            // Smooth Compose Canvas Stretch Guide directly above countdown timer
                            StretchAnimationGuide(
                                animationType = currentExercise.animationType,
                                isPlaying = uiState.isPlaying,
                                isCompleted = uiState.isCompleted
                            )

                            Spacer(Modifier.height(16.dp))

                            // Timer Circle
                            val totalExSec = currentExercise.defaultSeconds.coerceAtLeast(1)
                            val progress = (uiState.secondsRemaining.toFloat() / totalExSec.toFloat()).coerceIn(0f, 1f)

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(140.dp)
                            ) {
                                CircularProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxSize(),
                                    strokeWidth = 8.dp,
                                    color = if (uiState.isCompleted) Color(0xFF16A34A) else SagePrimary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (uiState.isCompleted) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(36.dp))
                                        Text("Done!", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF16A34A))
                                    } else {
                                        Text(
                                            text = "${uiState.secondsRemaining}s",
                                            fontSize = 32.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (uiState.isPlaying) "Hold stretch" else "Paused",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(18.dp))

                            // Media Controls
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.previousExercise() },
                                    enabled = uiState.currentExerciseIndex > 0,
                                    modifier = Modifier.testTag("stretch_previous_button")
                                ) {
                                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous")
                                }

                                Button(
                                    onClick = { viewModel.togglePlayPause() },
                                    colors = ButtonDefaults.buttonColors(containerColor = SagePrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("stretch_play_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (uiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (uiState.isPlaying) "Pause" else "Start"
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (uiState.isPlaying) "Pause" else if (uiState.isCompleted) "Replay" else "Start Stretch",
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.nextExercise() },
                                    enabled = uiState.currentExerciseIndex < exercises.size - 1,
                                    modifier = Modifier.testTag("stretch_next_button")
                                ) {
                                    Icon(Icons.Default.SkipNext, contentDescription = "Next")
                                }
                            }
                        }
                    }
                }

                // Step-by-Step Instructions
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.FormatListNumbered, contentDescription = null, tint = SagePrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("How To Perform:", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }

                            currentExercise.instructions.forEachIndexed { idx, instruction ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "${idx + 1}.",
                                        fontWeight = FontWeight.Bold,
                                        color = SagePrimary,
                                        fontSize = 13.sp,
                                        modifier = Modifier.width(20.dp)
                                    )
                                    Text(
                                        text = instruction,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Equipment Ergonomic Cue Callout
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF9C3)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = Color(0xFFCA8A04), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Lab Equipment Ergonomic Tip",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color(0xFF854D0E)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = currentExercise.ergonomicsCues,
                                    fontSize = 12.sp,
                                    color = Color(0xFF713F12)
                                )
                            }
                        }
                    }
                }

                // Stretch Break Reminders Card
                item {
                    StretchRemindersCard(
                        settings = uiState.reminderSettings,
                        onTogglePeriodic = { enabled ->
                            if (enabled) {
                                runWithNotificationPermission {
                                    viewModel.togglePeriodicStretchAlert(true)
                                }
                            } else {
                                viewModel.togglePeriodicStretchAlert(false)
                            }
                        },
                        onSelectInterval = { minutes ->
                            viewModel.setStretchInterval(minutes)
                        },
                        onEditActiveStartTime = { activeTimeDialogMode = StretchTimeDialogMode.ACTIVE_START },
                        onEditActiveEndTime = { activeTimeDialogMode = StretchTimeDialogMode.ACTIVE_END },
                        onSelectPreferredRoutine = { routineId ->
                            viewModel.setPeriodicRoutinePreference(routineId)
                        },
                        onOpenAddReminder = { showAddReminderSheet = true },
                        onToggleCustomReminder = { id, enabled ->
                            if (enabled) {
                                runWithNotificationPermission {
                                    viewModel.toggleCustomReminder(id, true)
                                }
                            } else {
                                viewModel.toggleCustomReminder(id, false)
                            }
                        },
                        onDeleteCustomReminder = { id ->
                            viewModel.deleteCustomReminder(id)
                        }
                    )
                }

                item {
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        }
    }

    if (showAudioGuideSheet) {
        AudioGuidePlaceholderSheet(
            toolName = "Pipetting, Microscopy & Fume Hood Relief",
            title = "Audio Guide — Stretch Coach & Ergonomics",
            accentColor = SagePrimary,
            onDismiss = { showAudioGuideSheet = false }
        )
    }

    if (showScienceSheet) {
        ToolScienceSheet(
            title = "Science Behind Stretch Coach & Ergonomics",
            accentColor = SagePrimary,
            onDismiss = { showScienceSheet = false }
        )
    }

    if (showAddReminderSheet) {
        AddStretchReminderSheet(
            initialRoutineId = uiState.currentRoutine.id,
            onDismiss = { showAddReminderSheet = false },
            onSave = { routineId, hour, minute, note, repeatDaily ->
                showAddReminderSheet = false
                runWithNotificationPermission {
                    viewModel.addCustomReminder(
                        routineId = routineId,
                        hour = hour,
                        minute = minute,
                        note = note,
                        repeatDaily = repeatDaily
                    )
                }
            }
        )
    }

    activeTimeDialogMode?.let { mode ->
        val (title, initH, initM) = when (mode) {
            StretchTimeDialogMode.ACTIVE_START -> Triple(
                "Active Lab Start Time",
                uiState.reminderSettings.activeStartHour,
                uiState.reminderSettings.activeStartMinute
            )
            StretchTimeDialogMode.ACTIVE_END -> Triple(
                "Active Lab End Time",
                uiState.reminderSettings.activeEndHour,
                uiState.reminderSettings.activeEndMinute
            )
        }
        WellnessTimePickerDialog(
            title = title,
            initialHour = initH,
            initialMinute = initM,
            onDismiss = { activeTimeDialogMode = null },
            onConfirm = { hour, minute ->
                when (mode) {
                    StretchTimeDialogMode.ACTIVE_START -> viewModel.setActiveStartTime(hour, minute)
                    StretchTimeDialogMode.ACTIVE_END -> viewModel.setActiveEndTime(hour, minute)
                }
                activeTimeDialogMode = null
            }
        )
    }
}
