package com.example.ui.wellness.tracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AudioGuidePlaceholderSheet
import com.example.ui.components.ToolScienceSheet
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val WaterCyan = Color(0xFF0284C7)
private val WaterBg = Color(0xFFE0F2FE)
private val CaffeineAmber = Color(0xFFB45309)
private val CaffeineBg = Color(0xFFFEF3C7)
private val SageGreen = Color(0xFF2E7D6E)

private enum class ActiveTimeDialogMode {
    ACTIVE_START,
    ACTIVE_END,
    BEDTIME
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaffeineHydrationScreen(
    viewModel: CaffeineHydrationViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showCustomCaffeineDialog by remember { mutableStateOf(false) }
    var customDrinkName by remember { mutableStateOf("") }
    var customDrinkMg by remember { mutableStateOf("80") }

    var showAudioGuideSheet by remember { mutableStateOf(false) }
    var showScienceSheet by remember { mutableStateOf(false) }
    var showAddReminderSheet by remember { mutableStateOf(false) }
    var activeTimeDialogMode by remember { mutableStateOf<ActiveTimeDialogMode?>(null) }

    // Pending action to run once POST_NOTIFICATIONS permission is granted on Android 13+
    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingNotificationAction
        pendingNotificationAction = null
        if (granted) {
            action?.invoke()
        } else {
            // Still allow saving UI settings gracefully, and inform user politely
            action?.invoke()
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = "Notification permission denied. Enable notifications in Settings to receive alerts.",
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

    fun showUndoSnackbar(message: String, onUndo: () -> Unit) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                onUndo()
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Caffeine & Hydration",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Bench Fluid Balance & Half-Life Kinetics",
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
                        modifier = Modifier.testTag("caffeine_hydration_back_button")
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
                            modifier = Modifier.testTag("caffeine_audio_guide_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.HelpOutline,
                                contentDescription = "Audio Guide"
                            )
                        }
                        IconButton(
                            onClick = { showScienceSheet = true },
                            modifier = Modifier.testTag("caffeine_science_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = "Science Behind Caffeine & Hydration"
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("caffeine_hydration_scroll_container"),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section 1: Hydration Tracker Card
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = WaterBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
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
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(WaterCyan.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.WaterDrop, contentDescription = null, tint = WaterCyan)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Lab Hydration Tracker",
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0369A1),
                                        fontSize = 16.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Target: ${uiState.waterGoalMl} mL / day",
                                        fontSize = 12.sp,
                                        color = Color(0xFF0284C7),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            TextButton(
                                onClick = { viewModel.resetWater() },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Reset", fontSize = 12.sp, color = WaterCyan)
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Water Metrics
                        val waterProgress = (uiState.waterIntakeMl.toFloat() / uiState.waterGoalMl.toFloat()).coerceIn(0f, 1f)
                        val ozEquivalent = (uiState.waterIntakeMl * 0.033814).toInt()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    "${uiState.waterIntakeMl} mL",
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0C4A6E)
                                )
                                Text(
                                    "≈ $ozEquivalent fl oz (${(waterProgress * 100).toInt()}% of goal)",
                                    fontSize = 13.sp,
                                    color = Color(0xFF0284C7),
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            if (waterProgress >= 1f) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFDCFCE7),
                                    contentColor = Color(0xFF166534)
                                ) {
                                    Text(
                                        "Goal Achieved! ✓",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        LinearProgressIndicator(
                            progress = { waterProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = WaterCyan,
                            trackColor = Color.White
                        )

                        Spacer(Modifier.height(16.dp))

                        // Quick Log Buttons
                        Text(
                            "Quick Add Bench Water:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0369A1)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                200 to "Glass",
                                350 to "Cup",
                                500 to "Lab Bottle",
                                750 to "Flask"
                            ).forEach { (amount, label) ->
                                Button(
                                    onClick = {
                                        viewModel.addWater(amount)
                                        showUndoSnackbar("Logged +$amount mL water") {
                                            viewModel.undoLastWater()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = WaterCyan
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("+$amount", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(label, fontSize = 9.sp, color = Color.Gray, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                // Section 2: Caffeine Pharmacokinetics & Sleep Readiness
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = CaffeineBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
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
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(CaffeineAmber.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Coffee, contentDescription = null, tint = CaffeineAmber)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Caffeine Pharmacokinetics",
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF78350F),
                                        fontSize = 16.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Elimination Half-Life: 5.0h",
                                        fontSize = 12.sp,
                                        color = CaffeineAmber,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            TextButton(
                                onClick = { viewModel.resetCaffeine() },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Clear", fontSize = 12.sp, color = CaffeineAmber)
                            }
                        }

                        // FDA 400 mg daily limit in-app warning banner
                        AnimatedVisibility(visible = uiState.totalCaffeineConsumedTodayMg >= 300.0) {
                            val isOverLimit = uiState.totalCaffeineConsumedTodayMg >= uiState.fdaSafetyLimitMg
                            val bannerBg = if (isOverLimit) Color(0xFFFEE2E2) else Color(0xFFFFEDD5)
                            val bannerTint = if (isOverLimit) Color(0xFFB91C1C) else Color(0xFF9A3412)
                            val warningMsg = if (isOverLimit) {
                                "FDA 400 mg limit reached (${uiState.totalCaffeineConsumedTodayMg.toInt()} mg today). Avoid extra caffeine."
                            } else {
                                "Approaching 400 mg FDA daily limit (${uiState.totalCaffeineConsumedTodayMg.toInt()} / 400 mg)."
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = bannerBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                                    .testTag("fda_caffeine_warning_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = "Caffeine Limit Warning",
                                        tint = bannerTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = warningMsg,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = bannerTint
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Active Systemic Caffeine + Sleep window
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Card(
                                modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("Active in Blood", fontSize = 11.sp, color = Color.Gray)
                                    Text(
                                        String.format(Locale.US, "%.1f mg", uiState.activeSystemicCaffeineMg),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 20.sp,
                                        color = Color(0xFF78350F)
                                    )
                                    Text(
                                        "Consumed: ${uiState.totalCaffeineConsumedTodayMg.toInt()} mg",
                                        fontSize = 10.sp,
                                        color = Color.DarkGray
                                    )
                                }
                            }

                            Card(
                                modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("Sleep Window (<25mg)", fontSize = 11.sp, color = Color.Gray)
                                    if (uiState.sleepReadinessHoursRemaining > 0) {
                                        Text(
                                            String.format(Locale.US, "≈ %.1fh", uiState.sleepReadinessHoursRemaining),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 20.sp,
                                            color = Color(0xFF4338CA)
                                        )
                                        Text("to deep sleep zone", fontSize = 10.sp, color = Color.DarkGray)
                                    } else {
                                        Text(
                                            "Clear to Sleep ✓",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = SageGreen
                                        )
                                        Text("Active < 25 mg", fontSize = 10.sp, color = SageGreen)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // FDA Safety Progress Bar
                        val fdaFraction = (uiState.totalCaffeineConsumedTodayMg / uiState.fdaSafetyLimitMg).toFloat().coerceIn(0f, 1.2f)
                        val fdaBarColor = when {
                            uiState.totalCaffeineConsumedTodayMg > 400.0 -> Color(0xFFDC2626)
                            uiState.totalCaffeineConsumedTodayMg > 250.0 -> Color(0xFFD97706)
                            else -> SageGreen
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Daily Safety Limit (FDA 400 mg):",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF92400E)
                            )
                            Text(
                                "${uiState.totalCaffeineConsumedTodayMg.toInt()} / 400 mg",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = fdaBarColor
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { fdaFraction.coerceAtMost(1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = fdaBarColor,
                            trackColor = Color.White
                        )

                        Spacer(Modifier.height(16.dp))

                        // Log Beverage Presets
                        Text(
                            "Log Coffee / Tea Preset:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF78350F)
                        )
                        Spacer(Modifier.height(8.dp))

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CAFFEINE_PRESETS) { preset ->
                                FilledTonalButton(
                                    onClick = {
                                        viewModel.logCaffeinePreset(preset)
                                        showUndoSnackbar("Logged ${preset.name} (${preset.caffeineMg.toInt()} mg)") {
                                            viewModel.undoLastCaffeine()
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF78350F)
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(preset.name, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("${preset.caffeineMg.toInt()} mg", fontSize = 10.sp, color = CaffeineAmber)
                                    }
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { showCustomCaffeineDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("+ Custom")
                                }
                            }
                        }
                    }
                }

                // Section 3: Lab Reminders & Alerts
                WellnessRemindersCard(
                    settings = uiState.reminderSettings,
                    cutoffHour = uiState.cutoffHour,
                    cutoffMinute = uiState.cutoffMinute,
                    isInCaffeineCutoffWindow = uiState.isInCaffeineCutoffWindow,
                    onToggleHydration = { enabled ->
                        if (enabled) {
                            runWithNotificationPermission { viewModel.toggleHydrationReminder(true) }
                        } else {
                            viewModel.toggleHydrationReminder(false)
                        }
                    },
                    onSelectInterval = { minutes -> viewModel.setHydrationInterval(minutes) },
                    onEditActiveStartTime = { activeTimeDialogMode = ActiveTimeDialogMode.ACTIVE_START },
                    onEditActiveEndTime = { activeTimeDialogMode = ActiveTimeDialogMode.ACTIVE_END },
                    onOpenAddReminder = {
                        runWithNotificationPermission { showAddReminderSheet = true }
                    },
                    onToggleCustomReminder = { id, enabled ->
                        if (enabled) {
                            runWithNotificationPermission { viewModel.toggleCustomReminder(id, true) }
                        } else {
                            viewModel.toggleCustomReminder(id, false)
                        }
                    },
                    onDeleteCustomReminder = { id -> viewModel.deleteCustomReminder(id) },
                    onToggleCaffeineCutoff = { enabled ->
                        if (enabled) {
                            runWithNotificationPermission { viewModel.toggleCaffeineCutoffAlert(true) }
                        } else {
                            viewModel.toggleCaffeineCutoffAlert(false)
                        }
                    },
                    onEditBedtime = { activeTimeDialogMode = ActiveTimeDialogMode.BEDTIME }
                )

                // Section 4: Today's Beverage History
                if (uiState.caffeineLogs.isNotEmpty()) {
                    Text(
                        text = "Today's Caffeine Timeline",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )

                    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.caffeineLogs.reversed().forEach { log ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = log.name,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${log.caffeineMg.toInt()} mg • Logged at ${timeFormat.format(Date(log.timestampMs))}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { viewModel.removeCaffeineEntry(log.id) }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = Color.Gray,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showCustomCaffeineDialog) {
        AlertDialog(
            onDismissRequest = { showCustomCaffeineDialog = false },
            title = { Text("Log Custom Caffeine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = customDrinkName,
                        onValueChange = { customDrinkName = it },
                        label = { Text("Beverage Name") },
                        placeholder = { Text("e.g., Energy Chew, Chemex") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customDrinkMg,
                        onValueChange = { customDrinkMg = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Caffeine Amount (mg)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = customDrinkName.ifBlank { "Custom Beverage" }
                        val mg = customDrinkMg.toDoubleOrNull() ?: 50.0
                        viewModel.logCustomCaffeine(name, mg)
                        customDrinkName = ""
                        showCustomCaffeineDialog = false
                        showUndoSnackbar("Logged $name (${mg.toInt()} mg)") {
                            viewModel.undoLastCaffeine()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SageGreen)
                ) {
                    Text("Add Entry")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomCaffeineDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddReminderSheet) {
        AddWellnessReminderSheet(
            onDismiss = { showAddReminderSheet = false },
            onSave = { type, hour, minute, note, repeatDaily ->
                viewModel.addCustomReminder(
                    type = type,
                    hour = hour,
                    minute = minute,
                    note = note,
                    repeatDaily = repeatDaily
                )
                showAddReminderSheet = false
            }
        )
    }

    activeTimeDialogMode?.let { mode ->
        val settings = uiState.reminderSettings
        val (title, initHour, initMinute) = when (mode) {
            ActiveTimeDialogMode.ACTIVE_START -> Triple(
                "Active Lab Hours — Start",
                settings.activeStartHour,
                settings.activeStartMinute
            )
            ActiveTimeDialogMode.ACTIVE_END -> Triple(
                "Active Lab Hours — End",
                settings.activeEndHour,
                settings.activeEndMinute
            )
            ActiveTimeDialogMode.BEDTIME -> Triple(
                "Target Bedtime",
                settings.bedtimeHour,
                settings.bedtimeMinute
            )
        }
        WellnessTimePickerDialog(
            title = title,
            initialHour = initHour,
            initialMinute = initMinute,
            onDismiss = { activeTimeDialogMode = null },
            onConfirm = { h, m ->
                when (mode) {
                    ActiveTimeDialogMode.ACTIVE_START -> viewModel.setActiveStartTime(h, m)
                    ActiveTimeDialogMode.ACTIVE_END -> viewModel.setActiveEndTime(h, m)
                    ActiveTimeDialogMode.BEDTIME -> viewModel.setBedtime(h, m)
                }
                activeTimeDialogMode = null
            }
        )
    }

    if (showAudioGuideSheet) {
        AudioGuidePlaceholderSheet(
            title = "Audio Guide — Caffeine & Hydration",
            toolName = "Bench Fluid Balance & Half-Life Kinetics",
            accentColor = WaterCyan,
            onDismiss = { showAudioGuideSheet = false }
        )
    }

    if (showScienceSheet) {
        ToolScienceSheet(
            title = "Science Behind Caffeine & Hydration",
            accentColor = CaffeineAmber,
            onDismiss = { showScienceSheet = false }
        )
    }
}
