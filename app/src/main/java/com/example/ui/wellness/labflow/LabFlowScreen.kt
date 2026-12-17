package com.example.ui.wellness.labflow

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AudioGuidePlaceholderSheet
import com.example.ui.components.ToolScienceSheet
import kotlinx.coroutines.delay

private val LabFlowSurfaceDark = Color(0xFF0A121E)
private val LabFlowCardDark = Color(0xFF111B2B)
private val LabFlowBorderDark = Color(0xFF22334D)
private val LabFlowTextPrimary = Color(0xFFF8FAFC)
private val LabFlowTextMuted = Color(0xFF94A3B8)
private val LabFlowTealActive = Color(0xFF0F766E)
private val LabFlowEmerald = Color(0xFF10B981)
private val LabFlowErrorBg = Color(0xFF3F151A)
private val LabFlowErrorFg = Color(0xFFFCA5A5)
private val LabFlowWarnBg = Color(0xFF3B240E)
private val LabFlowWarnFg = Color(0xFFFCD34D)

@Composable
fun LabFlowScreen(
    viewModel: LabFlowViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val view = LocalView.current

    var showAudioGuideSheet by remember { mutableStateOf(false) }
    var showScienceSheet by remember { mutableStateOf(false) }
    var showWinDialog by remember { mutableStateOf(false) }

    // Ensure white status bar icons over the dark LabFlow top bar and restore cleanly on exit
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        val previousLightStatus = controller?.isAppearanceLightStatusBars ?: true
        controller?.isAppearanceLightStatusBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = previousLightStatus
        }
    }

    // Trigger celebration dialog cleanly right after the liquid flow finishes filling Target flask(s)
    LaunchedEffect(uiState.simulationResult, uiState.isFlowing) {
        val result = uiState.simulationResult
        if (result != null && result.isSolved && !uiState.isFlowing) {
            delay(260L)
            showWinDialog = true
        } else if (result == null) {
            showWinDialog = false
        }
    }

    val paletteTools = remember(uiState.mode, uiState.availablePieces) {
        if (uiState.mode == LabFlowMode.ARCHITECT) {
            listOf(
                LabFlowTool.PIPE,
                LabFlowTool.CORNER,
                LabFlowTool.T_SPLIT,
                LabFlowTool.BRIDGE,
                LabFlowTool.HEATER,
                LabFlowTool.CONDENSER,
                LabFlowTool.SOURCE,
                LabFlowTool.TARGET_PRODUCT,
                LabFlowTool.TARGET_RAW,
                LabFlowTool.OBSTACLE,
                LabFlowTool.ERASER
            )
        } else {
            buildList {
                uiState.availablePieces.forEach { piece ->
                    LabFlowTool.entries.firstOrNull { it.pieceType == piece }?.let(::add)
                }
                add(LabFlowTool.ERASER)
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = LabFlowSurfaceDark
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(bottom = 6.dp)
            ) {
                // 1. Compact Single-Line Top App Bar
                LabFlowTopBar(
                    isHintEnabled = uiState.mode != LabFlowMode.ARCHITECT && !uiState.isFlowing,
                    soundEnabled = uiState.soundEnabled,
                    onBack = onBack,
                    onHint = { viewModel.applyHint() },
                    onToggleSound = { viewModel.toggleSound() },
                    onOpenAudioGuide = { showAudioGuideSheet = true },
                    onOpenScience = { showScienceSheet = true }
                )

                // 2. Slim Mode Switcher Row
                LabFlowModeBar(
                    selectedMode = uiState.mode,
                    onSelectMode = viewModel::switchMode,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(Modifier.height(6.dp))

                // 3. Compact Objective & Status Strip
                LabFlowStatusStrip(
                    uiState = uiState,
                    onPrevLevel = {
                        if (uiState.levelNumber > 1) {
                            viewModel.loadCampaignLevel(uiState.levelNumber - 1)
                        }
                    },
                    onNextLevel = {
                        if (uiState.levelNumber < LabFlowLevels.campaignLevels.size) {
                            viewModel.loadCampaignLevel(uiState.levelNumber + 1)
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                // 4. Centered Square 5x5 Apparatus Board (maximizes without clipping controls)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val boardSize = minOf(maxWidth, maxHeight)
                    LabFlowBoardCanvas(
                        grid = uiState.grid,
                        simulationResult = uiState.simulationResult,
                        lastHintedCell = uiState.lastHintedCell,
                        onTileTapped = viewModel::onTileTapped,
                        onTileLongPressed = viewModel::onTileLongPressed,
                        boardResetKey = "${uiState.mode}-${uiState.levelNumber}-${uiState.levelTitle}",
                        modifier = Modifier.size(boardSize)
                    )
                }

                // 5. Compact Thumb-Friendly Glassware Palette + Pinned Clear Button
                LabFlowPaletteBar(
                    tools = paletteTools,
                    selectedTool = uiState.selectedTool,
                    onSelectTool = viewModel::selectTool,
                    onClear = viewModel::clearBench,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(Modifier.height(6.dp))

                // 6. Bottom Primary Action Bar + Mini 1-Line Fluid Legend
                LabFlowBottomActions(
                    isFlowing = uiState.isFlowing,
                    hasSimulation = uiState.simulationResult != null,
                    onStartFlow = viewModel::runFlow,
                    onDrain = viewModel::drainFlow,
                    onReset = viewModel::clearBench,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                LabFlowMiniLegend(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 12.dp, end = 12.dp)
                )
            }
        }
    }

    if (showAudioGuideSheet) {
        AudioGuidePlaceholderSheet(
            toolName = "Glassware synthesis puzzle & fluid flow challenge",
            title = "Audio Guide — LabFlow",
            accentColor = LabFlowEmerald,
            onDismiss = { showAudioGuideSheet = false },
            extraContent = { LabFlowHowToPlayContent() }
        )
    }

    if (showScienceSheet) {
        ToolScienceSheet(
            title = "Science Behind LabFlow",
            accentColor = LabFlowEmerald,
            sections = labFlowScienceSections(),
            onDismiss = { showScienceSheet = false }
        )
    }

    if (showWinDialog && uiState.simulationResult?.isSolved == true) {
        LabFlowCelebrationDialog(
            uiState = uiState,
            onPrimaryAction = {
                showWinDialog = false
                when (uiState.mode) {
                    LabFlowMode.CAMPAIGN -> {
                        if (uiState.levelNumber < LabFlowLevels.campaignLevels.size) {
                            viewModel.loadNextCampaignLevel()
                        } else {
                            viewModel.loadCampaignLevel(1)
                        }
                    }
                    LabFlowMode.RUSH -> viewModel.loadNextRushPuzzle()
                    LabFlowMode.DAILY, LabFlowMode.ARCHITECT -> viewModel.clearBench()
                }
            },
            onDismiss = { showWinDialog = false }
        )
    }

    if (uiState.mode == LabFlowMode.RUSH && uiState.rushFinished) {
        LabFlowRushFinishedDialog(
            uiState = uiState,
            onPlayAgain = { viewModel.startRushMode() },
            onSwitchToCampaign = { viewModel.switchMode(LabFlowMode.CAMPAIGN) }
        )
    }
}

@Composable
private fun LabFlowTopBar(
    isHintEnabled: Boolean,
    soundEnabled: Boolean,
    onBack: () -> Unit,
    onHint: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenAudioGuide: () -> Unit,
    onOpenScience: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("lab_flow_back_btn")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = LabFlowTextPrimary
            )
        }

        Text(
            text = "LabFlow",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            ),
            color = LabFlowTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 4.dp)
                .testTag("lab_flow_title")
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onHint,
                enabled = isHintEnabled,
                modifier = Modifier.testTag("lab_flow_hint_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lightbulb,
                    contentDescription = "Hint",
                    tint = if (isHintEnabled) LabFlowPalette.HintGold else LabFlowTextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onToggleSound,
                modifier = Modifier.testTag("lab_flow_sound_btn")
            ) {
                Icon(
                    imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = if (soundEnabled) "Mute sound effects" else "Enable sound effects",
                    tint = if (soundEnabled) LabFlowTextPrimary else LabFlowTextMuted,
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onOpenAudioGuide,
                modifier = Modifier.testTag("lab_flow_audio_guide_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.HelpOutline,
                    contentDescription = "Audio Guide and How to Play",
                    tint = LabFlowTextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onOpenScience,
                modifier = Modifier.testTag("lab_flow_science_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = "Science Behind LabFlow",
                    tint = LabFlowTextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun LabFlowModeBar(
    selectedMode: LabFlowMode,
    onSelectMode: (LabFlowMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LabFlowCardDark)
            .border(1.dp, LabFlowBorderDark, RoundedCornerShape(12.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LabFlowMode.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            val label = when (mode) {
                LabFlowMode.CAMPAIGN -> "Campaign"
                LabFlowMode.DAILY -> "Daily"
                LabFlowMode.RUSH -> "Rush"
                LabFlowMode.ARCHITECT -> "Architect"
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) LabFlowTealActive else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelectMode(mode) }
                    .testTag("lab_flow_mode_${mode.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) Color.White else LabFlowTextMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LabFlowStatusStrip(
    uiState: LabFlowUiState,
    onPrevLevel: () -> Unit,
    onNextLevel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sim = uiState.simulationResult
    val hasFlowError = sim != null && !sim.isSolved && !uiState.isFlowing

    AnimatedContent(
        targetState = hasFlowError,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "lab_flow_status_strip",
        modifier = modifier.fillMaxWidth()
    ) { showError ->
        if (showError && sim != null) {
            val isLeak = sim.leaks.isNotEmpty()
            val errorText = if (isLeak) {
                val leak = sim.leaks.first()
                "Leak at Row ${leak.row + 1}, Col ${leak.col + 1} — tap tile to rotate"
            } else {
                sim.feedbackMessage
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isLeak) LabFlowErrorBg else LabFlowWarnBg)
                    .border(
                        width = 1.dp,
                        color = (if (isLeak) LabFlowPalette.LeakRed else LabFlowPalette.FluidRawAmber).copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 10.dp)
                    .testTag("lab_flow_error_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = if (isLeak) LabFlowErrorFg else LabFlowWarnFg,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isLeak) LabFlowErrorFg else LabFlowWarnFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LabFlowCardDark)
                    .border(1.dp, LabFlowBorderDark, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (uiState.mode) {
                    LabFlowMode.CAMPAIGN -> {
                        val canPrev = uiState.levelNumber > 1
                        val canNext = uiState.levelNumber < LabFlowLevels.campaignLevels.size
                        IconButton(
                            onClick = onPrevLevel,
                            enabled = canPrev,
                            modifier = Modifier.testTag("lab_flow_prev_level_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChevronLeft,
                                contentDescription = "Previous Level",
                                tint = if (canPrev) LabFlowTextPrimary else LabFlowTextMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "Level ${uiState.levelNumber}/${LabFlowLevels.campaignLevels.size}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = LabFlowEmerald,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (uiState.levelNumber in uiState.completedLevels) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Level Completed",
                                tint = LabFlowEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        IconButton(
                            onClick = onNextLevel,
                            enabled = canNext,
                            modifier = Modifier.testTag("lab_flow_next_level_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Next Level",
                                tint = if (canNext) LabFlowTextPrimary else LabFlowTextMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = uiState.levelSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabFlowTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LabFlowMode.RUSH -> {
                        val timerUrgent = uiState.rushSecondsRemaining <= 15
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (timerUrgent) LabFlowErrorBg else Color(0xFF0E2A33)
                        ) {
                            Text(
                                text = "${uiState.rushSecondsRemaining}s",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (timerUrgent) LabFlowErrorFg else LabFlowPalette.CondenserJacket,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "Score: ${uiState.rushScore}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = LabFlowEmerald,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "Round ${uiState.levelNumber} • Best ${uiState.rushHighScore}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabFlowTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LabFlowMode.DAILY -> {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (uiState.dailyCompletedToday) LabFlowEmerald.copy(alpha = 0.18f) else Color(0xFF1E293B)
                        ) {
                            Text(
                                text = if (uiState.dailyCompletedToday) "Solved ✓" else "Today",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (uiState.dailyCompletedToday) LabFlowEmerald else LabFlowPalette.FluidRawHighlight,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = uiState.levelSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabFlowTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.dailyStreak > 0) {
                            Text(
                                text = "${uiState.dailyStreak}d",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = LabFlowPalette.FluidRawAmber,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    LabFlowMode.ARCHITECT -> {
                        Text(
                            text = "Sandbox: tap to place/rotate • long-press to remove",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabFlowTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabFlowPaletteBar(
    tools: List<LabFlowTool>,
    selectedTool: LabFlowTool,
    onSelectTool: (LabFlowTool) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(tools, key = { it.name }) { tool ->
                val isSelected = tool == selectedTool
                val chipLabel = when (tool) {
                    LabFlowTool.HEATER -> "Heat"
                    else -> tool.label
                }
                val chipIcon = iconForLabFlowTool(tool)

                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) LabFlowTealActive else LabFlowCardDark)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) LabFlowEmerald else LabFlowBorderDark,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable(role = Role.Button) { onSelectTool(tool) }
                        .padding(horizontal = 10.dp)
                        .testTag("lab_flow_tool_${tool.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = chipIcon,
                        contentDescription = null,
                        tint = if (isSelected) Color.White else LabFlowTextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = chipLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) Color.White else LabFlowTextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Pinned single-line Clear button with no vertical wrapping
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(LabFlowCardDark)
                .border(1.dp, LabFlowBorderDark, RoundedCornerShape(10.dp))
                .clickable(role = Role.Button, onClick = onClear)
                .padding(horizontal = 10.dp)
                .testTag("lab_flow_clear_btn"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Clear Bench",
                tint = LabFlowErrorFg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Clear",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = LabFlowErrorFg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun LabFlowBottomActions(
    isFlowing: Boolean,
    hasSimulation: Boolean,
    onStartFlow: () -> Unit,
    onDrain: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onStartFlow,
            enabled = !isFlowing,
            colors = ButtonDefaults.buttonColors(
                containerColor = LabFlowEmerald,
                contentColor = Color(0xFF03231D),
                disabledContainerColor = LabFlowEmerald.copy(alpha = 0.45f),
                disabledContentColor = Color(0xFF03231D)
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1.35f)
                .height(48.dp)
                .testTag("lab_flow_run_btn")
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (isFlowing) "Flowing..." else "Start Flow",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false
            )
        }

        OutlinedButton(
            onClick = if (hasSimulation) onDrain else onReset,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = LabFlowTextPrimary
            ),
            border = androidx.compose.foundation.BorderStroke(1.dp, LabFlowBorderDark),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag(if (hasSimulation) "lab_flow_drain_btn" else "lab_flow_reset_btn")
        ) {
            Icon(
                imageVector = if (hasSimulation) Icons.Default.WaterDrop else Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (hasSimulation) "Drain" else "Reset",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun LabFlowMiniLegend(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        MiniLegendDot(color = LabFlowPalette.FluidRawAmber, label = "Raw")
        Spacer(Modifier.width(16.dp))
        MiniLegendDot(color = LabFlowPalette.FluidHeatedOrange, label = "Heated")
        Spacer(Modifier.width(16.dp))
        MiniLegendDot(color = LabFlowPalette.FluidProductEmerald, label = "Product")
    }
}

@Composable
private fun MiniLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LabFlowTextMuted,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun iconForLabFlowTool(tool: LabFlowTool): ImageVector = when (tool) {
    LabFlowTool.HEATER -> Icons.Outlined.LocalFireDepartment
    LabFlowTool.CONDENSER -> Icons.Outlined.Waves
    LabFlowTool.ERASER -> Icons.Outlined.AutoFixHigh
    LabFlowTool.OBSTACLE -> Icons.Outlined.Block
    else -> Icons.Outlined.Science
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
