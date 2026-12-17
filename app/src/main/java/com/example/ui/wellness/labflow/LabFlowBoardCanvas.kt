package com.example.ui.wellness.labflow

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.max

@Composable
fun LabFlowBoardCanvas(
    grid: List<List<Tile>>,
    simulationResult: FlowSimulationResult?,
    lastHintedCell: Pair<Int, Int>?,
    onTileTapped: (row: Int, col: Int) -> Unit,
    onTileLongPressed: (row: Int, col: Int) -> Unit,
    modifier: Modifier = Modifier,
    boardResetKey: Any = Unit
) {
    val flowProgress = remember { Animatable(0f) }

    LaunchedEffect(simulationResult) {
        if (simulationResult == null) {
            flowProgress.snapTo(0f)
        } else {
            flowProgress.snapTo(0f)
            val targetProgress = (simulationResult.maxStep + 1).toFloat()
            val durationMs = max(240, (simulationResult.maxStep + 1) * 115)
            flowProgress.animateTo(
                targetValue = targetProgress,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "lab_flow_ambient")
    val ambientPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient_phase"
    )
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_phase"
    )

    val leaksByCell = remember(simulationResult) {
        simulationResult?.leaks?.groupBy { it.row to it.col }.orEmpty()
    }

    val rowCount = grid.size.coerceAtLeast(5)
    val colCount = grid.firstOrNull()?.size?.coerceAtLeast(5) ?: 5

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(LabFlowPalette.BoardFrameBg)
            .border(1.5.dp, LabFlowPalette.BoardFrameBorder, RoundedCornerShape(18.dp))
            .padding(8.dp)
            .testTag("lab_flow_board_canvas")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            for (r in 0 until rowCount) {
                val rowTiles = grid.getOrNull(r)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (c in 0 until colCount) {
                        val tile = rowTiles?.getOrNull(c) ?: Tile(r, c)
                        val step = simulationResult?.cellSteps?.getOrNull(r)?.getOrNull(c) ?: -1
                        val tileFill = if (simulationResult != null && step >= 0) {
                            (flowProgress.value - step.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val cellFluid = if (tileFill > 0.01f) {
                            simulationResult?.cellFluids?.getOrNull(r)?.getOrNull(c) ?: FluidState.EMPTY
                        } else {
                            FluidState.EMPTY
                        }
                        val bridgeHFluid = if (tileFill > 0.01f) {
                            simulationResult?.bridgeHorizontalFluids?.get(r to c) ?: FluidState.EMPTY
                        } else {
                            FluidState.EMPTY
                        }
                        val bridgeVFluid = if (tileFill > 0.01f) {
                            simulationResult?.bridgeVerticalFluids?.get(r to c) ?: FluidState.EMPTY
                        } else {
                            FluidState.EMPTY
                        }
                        val targetSatisfied = simulationResult?.targetStatuses?.get(r to c)?.isSatisfied == true
                        val cellLeaks = if (tileFill >= 0.35f) {
                            leaksByCell[r to c].orEmpty()
                        } else {
                            emptyList()
                        }

                        val connectedDirs = remember(grid, r, c, tile) {
                            val ports = tile.openPorts()
                            ports.filterTo(mutableSetOf()) { dir ->
                                val nr = r + dir.dRow
                                val nc = c + dir.dCol
                                val neighbor = grid.getOrNull(nr)?.getOrNull(nc)
                                neighbor != null && neighbor.openPorts().contains(dir.opposite())
                            }
                        }

                        LabFlowTileCell(
                            tile = tile,
                            connectedDirs = connectedDirs,
                            fluidState = cellFluid,
                            fillFraction = tileFill,
                            bridgeHFluid = bridgeHFluid,
                            bridgeVFluid = bridgeVFluid,
                            targetSatisfied = targetSatisfied,
                            leaks = cellLeaks,
                            isHinted = (lastHintedCell == (r to c)),
                            ambientPhase = ambientPhase,
                            pulsePhase = pulsePhase,
                            boardResetKey = boardResetKey,
                            onTap = { onTileTapped(r, c) },
                            onLongPress = { onTileLongPressed(r, c) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LabFlowTileCell(
    tile: Tile,
    connectedDirs: Set<Direction>,
    fluidState: FluidState,
    fillFraction: Float,
    bridgeHFluid: FluidState,
    bridgeVFluid: FluidState,
    targetSatisfied: Boolean,
    leaks: List<Leak>,
    isHinted: Boolean,
    ambientPhase: Float,
    pulsePhase: Float,
    boardResetKey: Any,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    // Cumulative quarter-turn tracking so 3 -> 0 animates smoothly +90° clockwise
    var cumulativeQuarterTurns by remember(tile.row, tile.col, tile.type, boardResetKey) {
        mutableIntStateOf(tile.normalizedRotation)
    }
    LaunchedEffect(tile.normalizedRotation, tile.type, boardResetKey) {
        val currentMod = ((cumulativeQuarterTurns % 4) + 4) % 4
        val delta = ((tile.normalizedRotation - currentMod) + 4) % 4
        if (delta != 0) {
            cumulativeQuarterTurns += delta
        }
    }

    val animatedRotation by animateFloatAsState(
        targetValue = cumulativeQuarterTurns * 90f,
        animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
        label = "tile_rotation_${tile.row}_${tile.col}"
    )

    val cellShape = RoundedCornerShape(10.dp)
    val slotColor = if (tile.isFixed) LabFlowPalette.SlotFixedBg else LabFlowPalette.SlotEmptyBg
    val borderColor = when {
        isHinted -> LabFlowPalette.HintGold.copy(alpha = 0.55f + 0.45f * pulsePhase)
        leaks.isNotEmpty() -> LabFlowPalette.LeakRed.copy(alpha = 0.65f + 0.35f * pulsePhase)
        tile.type == PieceType.TARGET && targetSatisfied && fillFraction > 0.5f -> LabFlowPalette.FluidProductEmerald
        tile.isFixed -> LabFlowPalette.BoardFrameBorder
        else -> LabFlowPalette.SlotBorder
    }
    val borderWidth = if (isHinted || leaks.isNotEmpty()) 2.dp else 1.dp

    val accessibilityLabel = buildString {
        append("Row ${tile.row + 1}, Column ${tile.col + 1}: ")
        append(tile.type.displayName)
        if (tile.isFixed) append(", fixed fixture")
        if (leaks.isNotEmpty()) append(", leak warning")
        if (isHinted) append(", hinted cell")
    }

    Box(
        modifier = modifier
            .clip(cellShape)
            .background(slotColor)
            .border(borderWidth, borderColor, cellShape)
            .semantics { contentDescription = accessibilityLabel }
            .testTag("lab_flow_cell_${tile.row}_${tile.col}")
            .combinedClickable(
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTap()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Faint center '+' marker on empty slots
            if (tile.type == PieceType.EMPTY) {
                val plusHalf = w * 0.11f
                val cx = w / 2f
                val cy = h / 2f
                drawLine(
                    color = LabFlowPalette.SlotPlusMarker,
                    start = Offset(cx - plusHalf, cy),
                    end = Offset(cx + plusHalf, cy),
                    strokeWidth = w * 0.032f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = LabFlowPalette.SlotPlusMarker,
                    start = Offset(cx, cy - plusHalf),
                    end = Offset(cx, cy + plusHalf),
                    strokeWidth = w * 0.032f,
                    cap = StrokeCap.Round
                )
            }

            // Soft gold hint aura inside the hinted cell
            if (isHinted) {
                drawRoundRect(
                    color = LabFlowPalette.HintGold.copy(alpha = 0.14f + 0.16f * pulsePhase),
                    cornerRadius = CornerRadius(w * 0.14f)
                )
            }

            // Glassware piece drawing
            drawLabFlowPiece(
                tile = tile,
                animatedDegrees = animatedRotation,
                fluidState = fluidState,
                fillFraction = fillFraction,
                bridgeHFluid = bridgeHFluid,
                bridgeVFluid = bridgeVFluid,
                targetSatisfied = targetSatisfied,
                ambientPhase = ambientPhase
            )

            // Open port notches rendered directly from Tile.openPorts()
            val ports = tile.openPorts()
            if (ports.isNotEmpty()) {
                for (dir in ports) {
                    val isConnected = dir in connectedDirs
                    drawOpenPortNotch(
                        dir = dir,
                        isConnected = isConnected,
                        w = w,
                        h = h
                    )
                }
            }

            // Pulsing red droplet + warning ring on leaking open ports
            for (leak in leaks) {
                drawLeakWarningBadge(
                    dir = leak.direction,
                    pulsePhase = pulsePhase,
                    w = w,
                    h = h
                )
            }
        }
    }
}

private fun DrawScope.drawOpenPortNotch(
    dir: Direction,
    isConnected: Boolean,
    w: Float,
    h: Float
) {
    val notchSpan = w * 0.34f
    val notchDepth = w * 0.075f
    val halfSpan = notchSpan / 2f
    val cx = w / 2f
    val cy = h / 2f

    val topLeft: Offset
    val rectSize: Size
    when (dir) {
        Direction.TOP -> {
            topLeft = Offset(cx - halfSpan, 0f)
            rectSize = Size(notchSpan, notchDepth)
        }
        Direction.BOTTOM -> {
            topLeft = Offset(cx - halfSpan, h - notchDepth)
            rectSize = Size(notchSpan, notchDepth)
        }
        Direction.LEFT -> {
            topLeft = Offset(0f, cy - halfSpan)
            rectSize = Size(notchDepth, notchSpan)
        }
        Direction.RIGHT -> {
            topLeft = Offset(w - notchDepth, cy - halfSpan)
            rectSize = Size(notchDepth, notchSpan)
        }
    }

    if (isConnected) {
        drawRoundRect(
            color = LabFlowPalette.PortConnectedGlow,
            topLeft = Offset(topLeft.x - w * 0.02f, topLeft.y - h * 0.02f),
            size = Size(rectSize.width + w * 0.04f, rectSize.height + h * 0.04f),
            cornerRadius = CornerRadius(w * 0.04f)
        )
        drawRoundRect(
            color = LabFlowPalette.PortConnectedTeal,
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = CornerRadius(w * 0.03f)
        )
    } else {
        drawRoundRect(
            color = LabFlowPalette.PortOpenRim,
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = CornerRadius(w * 0.025f)
        )
    }
}

private fun DrawScope.drawLeakWarningBadge(
    dir: Direction,
    pulsePhase: Float,
    w: Float,
    h: Float
) {
    val edgeOffset = w * 0.14f
    val center = when (dir) {
        Direction.TOP -> Offset(w / 2f, edgeOffset)
        Direction.BOTTOM -> Offset(w / 2f, h - edgeOffset)
        Direction.LEFT -> Offset(edgeOffset, h / 2f)
        Direction.RIGHT -> Offset(w - edgeOffset, h / 2f)
    }

    val ringRadius = w * (0.11f + 0.055f * pulsePhase)
    drawCircle(
        color = LabFlowPalette.LeakRed.copy(alpha = 0.85f - 0.45f * pulsePhase),
        radius = ringRadius,
        center = center,
        style = Stroke(width = w * 0.035f)
    )

    // Bright red droplet silhouette
    val r = w * 0.065f
    val dropPath = Path().apply {
        moveTo(center.x, center.y - r * 1.25f)
        cubicTo(
            center.x + r * 0.9f, center.y - r * 0.2f,
            center.x + r * 0.95f, center.y + r * 0.9f,
            center.x, center.y + r * 0.95f
        )
        cubicTo(
            center.x - r * 0.95f, center.y + r * 0.9f,
            center.x - r * 0.9f, center.y - r * 0.2f,
            center.x, center.y - r * 1.25f
        )
        close()
    }
    drawPath(dropPath, color = LabFlowPalette.LeakRed)
    drawCircle(
        color = Color.White.copy(alpha = 0.75f),
        radius = r * 0.22f,
        center = Offset(center.x - r * 0.22f, center.y + r * 0.15f)
    )
}
