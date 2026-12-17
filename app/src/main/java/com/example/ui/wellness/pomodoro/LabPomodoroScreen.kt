package com.example.ui.wellness.pomodoro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AudioGuidePlaceholderSheet
import com.example.ui.components.ToolScienceSheet

private val SagePrimary = Color(0xFF2E7D6E)
private val SageContainer = Color(0xFFE2EFE9)
private val CoralBreak = Color(0xFFE07A5F)
private val AlertAmber = Color(0xFFD97706)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabPomodoroScreen(
    viewModel: LabPomodoroViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showCustomIncubationDialog by remember { mutableStateOf(false) }
    var customMinutesInput by remember { mutableStateOf("45") }
    var showAudioGuideSheet by remember { mutableStateOf(false) }
    var showScienceSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Lab Pomodoro",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Sync Focus Sprints with Bench Protocols",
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
                        modifier = Modifier.testTag("pomodoro_back_button")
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
                            modifier = Modifier.testTag("pomodoro_audio_guide_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.HelpOutline,
                                contentDescription = "Audio Guide"
                            )
                        }
                        IconButton(
                            onClick = { showScienceSheet = true },
                            modifier = Modifier.testTag("pomodoro_science_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = "Science Behind Lab Pomodoro"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("pomodoro_scroll_container"),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Incubation Alert Banner (if completed)
                uiState.incubationAlertMessage?.let { alert ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = AlertAmber)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Bench Incubation Alert",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF92400E)
                                )
                                Text(alert, fontSize = 13.sp, color = Color(0xFF78350F))
                            }
                            IconButton(onClick = { viewModel.dismissIncubationAlert() }) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color(0xFF92400E))
                            }
                        }
                    }
                }

                // Mode Selector Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PomodoroMode.entries.forEach { mode ->
                        val selected = uiState.currentMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) SagePrimary else Color.Transparent)
                                .clickable { viewModel.selectMode(mode) }
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                                .testTag("pomodoro_mode_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.title,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Primary Pomodoro Display Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SageContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val minutes = uiState.totalSecondsRemaining / 60
                        val seconds = uiState.totalSecondsRemaining % 60
                        val timeFormatted = String.format("%02d:%02d", minutes, seconds)
                        val progress = if (uiState.initialTotalSeconds > 0) {
                            uiState.totalSecondsRemaining.toFloat() / uiState.initialTotalSeconds.toFloat()
                        } else 0f

                        Text(
                            text = uiState.currentMode.title.uppercase(),
                            letterSpacing = 1.5.sp,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SagePrimary
                        )

                        Spacer(Modifier.height(16.dp))

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(200.dp)
                        ) {
                            CircularProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxSize(),
                                color = if (uiState.currentMode == PomodoroMode.FOCUS) SagePrimary else CoralBreak,
                                trackColor = Color.White.copy(alpha = 0.6f),
                                strokeWidth = 10.dp
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = timeFormatted,
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF1B4332)
                                )
                                Text(
                                    text = when (uiState.timerStatus) {
                                        TimerStatus.RUNNING -> "In Progress"
                                        TimerStatus.PAUSED -> "Paused"
                                        TimerStatus.COMPLETED -> "Session Complete!"
                                        TimerStatus.IDLE -> "Ready"
                                    },
                                    fontSize = 13.sp,
                                    color = Color(0xFF2D6A4F)
                                )
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        // Balanced Timer Controls: Reset (↻) — Start/Pause — Skip (⏭)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { viewModel.resetPomodoro() },
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.7f), CircleShape)
                                    .testTag("pomodoro_reset_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Reset Timer",
                                    tint = SagePrimary
                                )
                            }

                            if (uiState.timerStatus == TimerStatus.RUNNING) {
                                FilledTonalButton(
                                    onClick = { viewModel.pausePomodoro() },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = SagePrimary,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("pomodoro_start_pause_button")
                                ) {
                                    Icon(Icons.Default.Pause, contentDescription = "Pause")
                                    Spacer(Modifier.width(8.dp))
                                    Text("Pause", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.startPomodoro() },
                                    colors = ButtonDefaults.buttonColors(containerColor = SagePrimary),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("pomodoro_start_pause_button")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Start")
                                    Spacer(Modifier.width(8.dp))
                                    Text("Start Focus", fontWeight = FontWeight.Bold)
                                }
                            }

                            IconButton(
                                onClick = { viewModel.skipSession() },
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.7f), CircleShape)
                                    .testTag("pomodoro_skip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SkipNext,
                                    contentDescription = "Skip Session",
                                    tint = SagePrimary
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Clean single-plus "+5m" extension chip/button
                        OutlinedButton(
                            onClick = { viewModel.addFiveMinutes() },
                            shape = RoundedCornerShape(999.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SagePrimary.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White.copy(alpha = 0.65f),
                                contentColor = SagePrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pomodoro_add_5m_button")
                        ) {
                            Text(
                                text = "+5m",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        // Cycle tracker dots
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Daily Completed Cycles:",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            (1..4).forEach { index ->
                                val active = uiState.completedSessions % 4 >= index ||
                                    (uiState.completedSessions > 0 && uiState.completedSessions % 4 == 0)
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(if (active) SagePrimary else Color.White)
                                )
                            }
                            Text(
                                "(${uiState.completedSessions} total)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SagePrimary
                            )
                        }
                    }
                }

                // Non-Intrusive 1-Tap Focus Quality Prompt (shown after completing a focus sprint)
                AnimatedVisibility(visible = uiState.pendingQualitySessionId != null) {
                    FocusQualityPromptCard(
                        durationMinutes = uiState.pendingQualityDurationMinutes,
                        onSelectQuality = { rating -> viewModel.submitFocusQuality(rating) },
                        onSkip = { viewModel.dismissFocusQualityPrompt() }
                    )
                }

                // Section 2: Parallel Bench Incubation Sync
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    )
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
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Science, contentDescription = null, tint = SagePrimary)
                                Spacer(Modifier.width(10.dp))
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp)
                                ) {
                                    Text(
                                        text = "Parallel Bench Incubation",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Sync a wet-lab timer while focusing",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Switch(
                                checked = uiState.incubationEnabled,
                                onCheckedChange = { viewModel.toggleIncubation(it) },
                                modifier = Modifier.testTag("pomodoro_incubation_switch")
                            )
                        }

                        AnimatedVisibility(visible = uiState.incubationEnabled) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    "Select Incubation Protocol:",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(INCUBATION_PRESETS) { preset ->
                                        val isSelected = uiState.selectedIncubationName == preset.name
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { viewModel.setIncubationPreset(preset) },
                                            label = { Text("${preset.name} (${preset.durationMinutes}m)") }
                                        )
                                    }
                                    item {
                                        AssistChip(
                                            onClick = { showCustomIncubationDialog = true },
                                            label = { Text("+ Custom Min") },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.Tune,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        )
                                    }
                                }

                                // Incubation active status display
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                        ) {
                                            Text(
                                                text = uiState.selectedIncubationName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val incMinutes = uiState.incubationSecondsRemaining / 60
                                            val incSeconds = uiState.incubationSecondsRemaining % 60
                                            Text(
                                                text = String.format("%02d:%02d remaining", incMinutes, incSeconds),
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (uiState.incubationStatus == TimerStatus.RUNNING) {
                                                    SagePrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (uiState.incubationStatus == TimerStatus.RUNNING) {
                                                IconButton(onClick = { viewModel.pauseIncubation() }) {
                                                    Icon(Icons.Default.Pause, contentDescription = "Pause Incubation", tint = SagePrimary)
                                                }
                                            } else {
                                                IconButton(onClick = { viewModel.startIncubation() }) {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = "Start Incubation", tint = SagePrimary)
                                                }
                                            }
                                            IconButton(onClick = { viewModel.resetIncubation() }) {
                                                Icon(Icons.Default.Refresh, contentDescription = "Reset Incubation")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Section 3: Focus Evaluation & Daily/Weekly Analytics
                FocusEvaluationCard(
                    summary = uiState.analyticsSummary,
                    selectedPeriod = uiState.selectedChartPeriod,
                    onSelectPeriod = { period -> viewModel.selectChartPeriod(period) }
                )

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showCustomIncubationDialog) {
        AlertDialog(
            onDismissRequest = { showCustomIncubationDialog = false },
            title = { Text("Set Custom Incubation") },
            text = {
                OutlinedTextField(
                    value = customMinutesInput,
                    onValueChange = { customMinutesInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Duration in Minutes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val min = customMinutesInput.toIntOrNull() ?: 30
                        viewModel.setCustomIncubationMinutes(min)
                        showCustomIncubationDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SagePrimary)
                ) {
                    Text("Set Timer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomIncubationDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAudioGuideSheet) {
        AudioGuidePlaceholderSheet(
            toolName = "Lab Pomodoro",
            accentColor = SagePrimary,
            onDismiss = { showAudioGuideSheet = false }
        )
    }

    if (showScienceSheet) {
        ToolScienceSheet(
            title = "Science Behind Lab Pomodoro",
            accentColor = SagePrimary,
            onDismiss = { showScienceSheet = false }
        )
    }
}

@Composable
private fun FocusQualityPromptCard(
    durationMinutes: Int,
    onSelectQuality: (FocusQualityRating) -> Unit,
    onSkip: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("focus_quality_prompt_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = SageContainer.copy(alpha = 0.65f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = SagePrimary.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sprint Complete (${durationMinutes}m)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF1B4332),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Rate your focus quality for today's score",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF2D6A4F),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("pomodoro_quality_skip")
                ) {
                    Text("Skip", color = SagePrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    FocusQualityRating.DEEP_FOCUS,
                    FocusQualityRating.STEADY,
                    FocusQualityRating.DISTRACTED
                ).forEach { rating ->
                    OutlinedButton(
                        onClick = { onSelectQuality(rating) },
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SagePrimary.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = SagePrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pomodoro_quality_${rating.shortLabel.lowercase()}")
                    ) {
                        Text(
                            text = rating.shortLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
