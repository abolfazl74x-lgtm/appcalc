package com.example.ui.wellness.labflow

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
fun LabFlowCelebrationDialog(
    uiState: LabFlowUiState,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit
) {
    val primaryLabel = when (uiState.mode) {
        LabFlowMode.CAMPAIGN -> if (uiState.levelNumber < LabFlowLevels.campaignLevels.size) "Next Level" else "Replay Campaign"
        LabFlowMode.RUSH -> "Next Puzzle"
        LabFlowMode.DAILY, LabFlowMode.ARCHITECT -> "Play Again"
    }

    val summaryText = when (uiState.mode) {
        LabFlowMode.CAMPAIGN -> {
            val parText = if (uiState.parMoves > 0) " • Par ${uiState.parMoves}" else ""
            "Level ${uiState.levelNumber}: ${uiState.levelTitle}\nSolved in ${uiState.moveCount} moves$parText"
        }
        LabFlowMode.RUSH -> {
            "+${uiState.lastSolvedPoints} pts earned! Total Score: ${uiState.rushScore} • Streak ${uiState.rushStreak}"
        }
        LabFlowMode.DAILY -> {
            "Daily synthesis verified in ${uiState.moveCount} moves!\nCurrent Streak: ${uiState.dailyStreak} day(s)"
        }
        LabFlowMode.ARCHITECT -> {
            "All target flasks filled cleanly with zero leaks in ${uiState.moveCount} moves!"
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF111B2B),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, LabFlowPalette.FluidProductEmerald.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                .testTag("lab_flow_win_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(LabFlowPalette.FluidProductEmerald.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Synthesis Complete",
                        tint = LabFlowPalette.FluidProductEmerald,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = LabFlowPalette.FluidProductEmerald.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Reaction Verified • 0 Leaks",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LabFlowPalette.FluidProductGlow,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "Synthesis Complete!",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onPrimaryAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LabFlowPalette.FluidProductEmerald,
                        contentColor = Color(0xFF03231D)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("lab_flow_win_primary_btn")
                ) {
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("lab_flow_win_inspect_btn")
                ) {
                    Text(
                        text = "Inspect Board",
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }
    }
}

@Composable
fun LabFlowRushFinishedDialog(
    uiState: LabFlowUiState,
    onPlayAgain: () -> Unit,
    onSwitchToCampaign: () -> Unit
) {
    Dialog(onDismissRequest = onSwitchToCampaign) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF111B2B),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, LabFlowPalette.FluidRawAmber.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                .testTag("lab_flow_rush_finished_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(LabFlowPalette.FluidRawAmber.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = "Rush Complete",
                        tint = LabFlowPalette.FluidRawAmber,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = "60s Rush Complete!",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Final Score: ${uiState.rushScore} pts\nBest Score: ${uiState.rushHighScore} pts • Puzzles Cleared: ${uiState.rushStreak}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LabFlowPalette.FluidProductEmerald,
                        contentColor = Color(0xFF03231D)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("lab_flow_rush_again_btn")
                ) {
                    Text(
                        text = "Play Again",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                TextButton(
                    onClick = onSwitchToCampaign,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = "Back to Campaign",
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }
    }
}

@Composable
fun LabFlowHowToPlayContent() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Science,
                    contentDescription = null,
                    tint = LabFlowPalette.FluidProductEmerald,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "How to Play LabFlow",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = "1. Select a glassware piece below and tap any empty bench slot to place it.\n" +
                    "2. Tap any placed piece to rotate it 90° clockwise; long-press to remove it.\n" +
                    "3. Connect every open port cleanly (teal notches indicate sealed junctions) with zero leaks, then tap Start Flow.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Fluid Color & Reaction Legend",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LegendGuideRow(
                    dotColor = LabFlowPalette.FluidRawAmber,
                    label = "Raw Reactant",
                    detail = "Starting reagent from feed flask"
                )
                LegendGuideRow(
                    dotColor = LabFlowPalette.FluidHeatedOrange,
                    label = "Heated Intermediate",
                    detail = "Activated after passing through Heat Flask"
                )
                LegendGuideRow(
                    dotColor = LabFlowPalette.FluidProductEmerald,
                    label = "Purified Product",
                    detail = "Condensed after Heat Flask → Liebig Condenser"
                )
            }
        }
    }
}

@Composable
private fun LegendGuideRow(
    dotColor: Color,
    label: String,
    detail: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun labFlowScienceSections(): List<Pair<String, String>> = listOf(
    "Laminar Routing & Sealed Joints" to
        "Continuous borosilicate glassware trains require aligned ground-glass joints. Any unsealed open branch breaks containment and leaks reagent onto the bench.",
    "Reflux & Thermal Activation" to
        "Passing raw feedstock through a Heat Flask supplies activation energy, converting starting reactant into a hot intermediate that must be cooled before collection.",
    "Liebig Condensation" to
        "Counter-current cooling jackets condense hot vapor intermediates into purified liquid product without diluting or mixing separate bridge streams."
)
