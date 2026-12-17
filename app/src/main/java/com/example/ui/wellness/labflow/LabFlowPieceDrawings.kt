package com.example.ui.wellness.labflow

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object LabFlowPalette {
    val BoardFrameBg = Color(0xFF0A121E)
    val BoardFrameBorder = Color(0xFF1F324D)
    val SlotEmptyBg = Color(0xFF111B2B)
    val SlotFixedBg = Color(0xFF152236)
    val SlotBorder = Color(0xFF22334D)
    val SlotPlusMarker = Color(0xFF2D4363)

    val GlassOutline = Color(0xFFB8ECFF)
    val GlassHighlight = Color(0x66FFFFFF)
    val GlassTubeInner = Color(0x2238BDF8)

    val PortOpenRim = Color(0xFF64748B)
    val PortConnectedTeal = Color(0xFF10B981)
    val PortConnectedGlow = Color(0x5514B8A6)

    val FluidEmpty = Color.Transparent
    val FluidRawAmber = Color(0xFFF59E0B)
    val FluidRawHighlight = Color(0xFFFCD34D)
    val FluidHeatedOrange = Color(0xFFEF4444)
    val FluidHeatedCore = Color(0xFFF97316)
    val FluidProductEmerald = Color(0xFF10B981)
    val FluidProductGlow = Color(0xFF6EE7B7)

    val HeaterMantle = Color(0xFFF97316)
    val CondenserJacket = Color(0xFF38BDF8)
    val LeakRed = Color(0xFFEF4444)
    val HintGold = Color(0xFFFBBF24)
    val ObstacleSlate = Color(0xFF1E293B)
    val ObstacleStripe = Color(0xFF334155)
    val ObstacleHazard = Color(0xFFF59E0B)
}

fun fluidPrimaryColor(state: FluidState): Color = when (state) {
    FluidState.EMPTY -> LabFlowPalette.FluidEmpty
    FluidState.RAW_REACTANT -> LabFlowPalette.FluidRawAmber
    FluidState.HEATED_INTERMEDIATE -> LabFlowPalette.FluidHeatedOrange
    FluidState.PRODUCT -> LabFlowPalette.FluidProductEmerald
}

fun fluidHighlightColor(state: FluidState): Color = when (state) {
    FluidState.EMPTY -> LabFlowPalette.FluidEmpty
    FluidState.RAW_REACTANT -> LabFlowPalette.FluidRawHighlight
    FluidState.HEATED_INTERMEDIATE -> LabFlowPalette.FluidHeatedCore
    FluidState.PRODUCT -> LabFlowPalette.FluidProductGlow
}

internal fun DrawScope.drawLabFlowPiece(
    tile: Tile,
    animatedDegrees: Float,
    fluidState: FluidState,
    fillFraction: Float,
    bridgeHFluid: FluidState,
    bridgeVFluid: FluidState,
    targetSatisfied: Boolean,
    ambientPhase: Float
) {
    val w = size.width
    val h = size.height
    val center = Offset(w / 2f, h / 2f)
    val tubeWidth = w * 0.30f
    val fluidWidth = w * 0.17f

    when (tile.type) {
        PieceType.EMPTY -> Unit
        PieceType.BLOCKED -> drawBlockedTile(w, h)
        PieceType.CROSS_BRIDGE -> drawCrossBridgePiece(
            w = w,
            h = h,
            tubeWidth = tubeWidth,
            fluidWidth = fluidWidth,
            hFluid = bridgeHFluid,
            vFluid = bridgeVFluid,
            fillFraction = fillFraction
        )
        else -> {
            withTransform({
                rotate(degrees = animatedDegrees, pivot = center)
            }) {
                when (tile.type) {
                    PieceType.STRAIGHT -> drawStraightTube(w, h, tubeWidth, fluidWidth, fluidState, fillFraction)
                    PieceType.CORNER -> drawCornerTube(w, h, tubeWidth, fluidWidth, fluidState, fillFraction)
                    PieceType.T_SPLIT -> drawTSplitTube(w, h, tubeWidth, fluidWidth, fluidState, fillFraction)
                    PieceType.SOURCE -> drawSourceFlask(w, h, tubeWidth, fluidWidth, ambientPhase)
                    PieceType.TARGET -> drawTargetFlask(
                        w = w,
                        h = h,
                        tubeWidth = tubeWidth,
                        requiredFluid = tile.requiredFluid,
                        reachedFluid = fluidState,
                        fillFraction = fillFraction,
                        isSatisfied = targetSatisfied,
                        ambientPhase = ambientPhase
                    )
                    PieceType.HEATER -> drawHeaterPiece(w, h, tubeWidth, fluidWidth, fluidState, fillFraction, ambientPhase)
                    PieceType.CONDENSER -> drawCondenserPiece(w, h, tubeWidth, fluidWidth, fluidState, fillFraction, ambientPhase)
                    PieceType.EMPTY, PieceType.BLOCKED, PieceType.CROSS_BRIDGE -> Unit
                }
            }
        }
    }
}

private fun DrawScope.drawBlockedTile(w: Float, h: Float) {
    val pad = w * 0.10f
    val rectSize = Size(w - pad * 2f, h - pad * 2f)
    drawRoundRect(
        color = LabFlowPalette.ObstacleSlate,
        topLeft = Offset(pad, pad),
        size = rectSize,
        cornerRadius = CornerRadius(w * 0.12f)
    )
    // Diagonal bench hazard hatching clipped inside the block
    val clip = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = pad,
                top = pad,
                right = w - pad,
                bottom = h - pad,
                cornerRadius = CornerRadius(w * 0.12f)
            )
        )
    }
    clipPath(clip) {
        val step = w * 0.18f
        var x = -h
        while (x < w + h) {
            drawLine(
                color = LabFlowPalette.ObstacleStripe,
                start = Offset(x, h),
                end = Offset(x + h, 0f),
                strokeWidth = w * 0.055f
            )
            x += step
        }
    }
    drawRoundRect(
        color = LabFlowPalette.ObstacleHazard.copy(alpha = 0.45f),
        topLeft = Offset(pad, pad),
        size = rectSize,
        cornerRadius = CornerRadius(w * 0.12f),
        style = Stroke(width = w * 0.03f)
    )
    // Center small bolt / anchor dot
    drawCircle(
        color = LabFlowPalette.ObstacleHazard.copy(alpha = 0.75f),
        radius = w * 0.06f,
        center = Offset(w / 2f, h / 2f)
    )
}

private fun DrawScope.drawStraightTube(
    w: Float,
    h: Float,
    tubeWidth: Float,
    fluidWidth: Float,
    fluidState: FluidState,
    fillFraction: Float
) {
    val cy = h / 2f
    val path = Path().apply {
        moveTo(0f, cy)
        lineTo(w, cy)
    }
    drawGlassTubePath(path, tubeWidth)
    if (fluidState != FluidState.EMPTY && fillFraction > 0.02f) {
        val fluidPath = Path().apply {
            moveTo(0f, cy)
            lineTo(w * fillFraction.coerceIn(0f, 1f), cy)
        }
        drawFluidPath(fluidPath, fluidWidth, fluidState)
    }
    drawGlassSpecHighlight(Offset(w * 0.2f, cy - tubeWidth * 0.24f), Offset(w * 0.8f, cy - tubeWidth * 0.24f), w * 0.025f)
}

private fun DrawScope.drawCornerTube(
    w: Float,
    h: Float,
    tubeWidth: Float,
    fluidWidth: Float,
    fluidState: FluidState,
    fillFraction: Float
) {
    val cx = w / 2f
    val cy = h / 2f
    val path = Path().apply {
        moveTo(cx, 0f)
        quadraticTo(cx, cy, w, cy)
    }
    drawGlassTubePath(path, tubeWidth)
    if (fluidState != FluidState.EMPTY && fillFraction > 0.02f) {
        val f = fillFraction.coerceIn(0f, 1f)
        val fluidPath = Path().apply {
            moveTo(cx, 0f)
            if (f < 0.5f) {
                lineTo(cx, cy * (f * 2f))
            } else {
                val t = (f - 0.5f) * 2f
                quadraticTo(cx, cy, cx + (w - cx) * t, cy)
            }
        }
        drawFluidPath(fluidPath, fluidWidth, fluidState)
    }
}

private fun DrawScope.drawTSplitTube(
    w: Float,
    h: Float,
    tubeWidth: Float,
    fluidWidth: Float,
    fluidState: FluidState,
    fillFraction: Float
) {
    val cx = w / 2f
    val cy = h / 2f
    val horizontalPath = Path().apply {
        moveTo(0f, cy)
        lineTo(w, cy)
    }
    val stemPath = Path().apply {
        moveTo(cx, cy)
        lineTo(cx, h)
    }
    // Outer wall
    drawPath(horizontalPath, color = LabFlowPalette.GlassOutline, style = Stroke(width = tubeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Round))
    drawPath(stemPath, color = LabFlowPalette.GlassOutline, style = Stroke(width = tubeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Round))
    // Inner hollow cavity
    val innerWidth = tubeWidth * 0.72f
    drawPath(horizontalPath, color = LabFlowPalette.SlotEmptyBg, style = Stroke(width = innerWidth, cap = StrokeCap.Butt))
    drawPath(stemPath, color = LabFlowPalette.SlotEmptyBg, style = Stroke(width = innerWidth, cap = StrokeCap.Butt))
    drawPath(horizontalPath, color = LabFlowPalette.GlassTubeInner, style = Stroke(width = innerWidth, cap = StrokeCap.Butt))
    drawPath(stemPath, color = LabFlowPalette.GlassTubeInner, style = Stroke(width = innerWidth, cap = StrokeCap.Butt))

    if (fluidState != FluidState.EMPTY && fillFraction > 0.02f) {
        val f = fillFraction.coerceIn(0f, 1f)
        val reach = (w * 0.5f) * f
        val fHoriz = Path().apply {
            moveTo(cx - reach, cy)
            lineTo(cx + reach, cy)
        }
        val fStem = Path().apply {
            moveTo(cx, cy)
            lineTo(cx, cy + (h - cy) * f)
        }
        drawFluidPath(fHoriz, fluidWidth, fluidState)
        drawFluidPath(fStem, fluidWidth, fluidState)
    }
    drawGlassSpecHighlight(Offset(w * 0.16f, cy - tubeWidth * 0.24f), Offset(w * 0.84f, cy - tubeWidth * 0.24f), w * 0.022f)
}

private fun DrawScope.drawCrossBridgePiece(
    w: Float,
    h: Float,
    tubeWidth: Float,
    fluidWidth: Float,
    hFluid: FluidState,
    vFluid: FluidState,
    fillFraction: Float
) {
    val cx = w / 2f
    val cy = h / 2f

    // 1. Under-pipe (LEFT <-> RIGHT)
    val hPath = Path().apply {
        moveTo(0f, cy)
        lineTo(w, cy)
    }
    drawGlassTubePath(hPath, tubeWidth * 0.92f)
    if (hFluid != FluidState.EMPTY && fillFraction > 0.02f) {
        val f = fillFraction.coerceIn(0f, 1f)
        val activeH = Path().apply {
            moveTo(0f, cy)
            lineTo(w * f, cy)
        }
        drawFluidPath(activeH, fluidWidth * 0.92f, hFluid)
    }

    // 2. Dark drop-shadow gap separating the overpass from the under-pipe
    val gapPath = Path().apply {
        moveTo(cx, 0f)
        lineTo(cx, h)
    }
    drawPath(
        path = gapPath,
        color = Color(0xCC060B13),
        style = Stroke(width = tubeWidth * 1.24f, cap = StrokeCap.Butt)
    )

    // 3. Arched over-pipe (TOP <-> BOTTOM)
    val archOffset = w * 0.055f
    val vPath = Path().apply {
        moveTo(cx, 0f)
        cubicTo(
            cx - archOffset, h * 0.32f,
            cx - archOffset, h * 0.68f,
            cx, h
        )
    }
    drawGlassTubePath(vPath, tubeWidth)
    if (vFluid != FluidState.EMPTY && fillFraction > 0.02f) {
        val f = fillFraction.coerceIn(0f, 1f)
        val activeV = Path().apply {
            moveTo(cx, 0f)
            if (f >= 0.98f) {
                cubicTo(
                    cx - archOffset, h * 0.32f,
                    cx - archOffset, h * 0.68f,
                    cx, h
                )
            } else {
                lineTo(cx - archOffset * 0.6f * sin(f * PI).toFloat(), h * f)
            }
        }
        drawFluidPath(activeV, fluidWidth, vFluid)
    }
    // Overpass highlight rim
    drawCircle(
        color = LabFlowPalette.GlassHighlight,
        radius = w * 0.03f,
        center = Offset(cx - archOffset * 0.45f, cy)
    )
}

private fun DrawScope.drawSourceFlask(
    w: Float,
    h: Float,
    tubeWidth: Float,
    fluidWidth: Float,
    ambientPhase: Float
) {
    val cx = w / 2f
    val bulbCenter = Offset(cx, h * 0.58f)
    val bulbRadius = w * 0.27f

    // Neck connecting center to TOP edge
    val neckPath = Path().apply {
        moveTo(cx, bulbCenter.y - bulbRadius * 0.65f)
        lineTo(cx, 0f)
    }
    drawGlassTubePath(neckPath, tubeWidth * 0.88f)
    drawFluidPath(neckPath, fluidWidth * 0.85f, FluidState.RAW_REACTANT)

    // Round-bottom boiling flask bulb
    drawCircle(
        color = LabFlowPalette.SlotFixedBg,
        radius = bulbRadius,
        center = bulbCenter
    )
    val bulbClip = Path().apply {
        addOval(
            Rect(
                left = bulbCenter.x - bulbRadius * 0.84f,
                top = bulbCenter.y - bulbRadius * 0.84f,
                right = bulbCenter.x + bulbRadius * 0.84f,
                bottom = bulbCenter.y + bulbRadius * 0.84f
            )
        )
    }
    clipPath(bulbClip) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(LabFlowPalette.FluidRawHighlight, LabFlowPalette.FluidRawAmber),
                startY = bulbCenter.y - bulbRadius * 0.35f,
                endY = bulbCenter.y + bulbRadius
            ),
            topLeft = Offset(bulbCenter.x - bulbRadius, bulbCenter.y - bulbRadius * 0.25f),
            size = Size(bulbRadius * 2f, bulbRadius * 1.4f)
        )
        // Animated rising reactant bubbles
        val b1Y = bulbCenter.y + bulbRadius * (0.45f - 0.6f * ((ambientPhase + 0.1f) % 1f))
        val b2Y = bulbCenter.y + bulbRadius * (0.45f - 0.6f * ((ambientPhase + 0.55f) % 1f))
        drawCircle(Color.White.copy(alpha = 0.65f), radius = w * 0.03f, center = Offset(cx - bulbRadius * 0.28f, b1Y))
        drawCircle(Color.White.copy(alpha = 0.55f), radius = w * 0.022f, center = Offset(cx + bulbRadius * 0.26f, b2Y))
    }

    drawCircle(
        color = LabFlowPalette.GlassOutline,
        radius = bulbRadius,
        center = bulbCenter,
        style = Stroke(width = w * 0.042f)
    )

    // Glowing output directional chevron pointing toward TOP port
    val pulse = 0.72f + 0.28f * sin(ambientPhase * 2f * PI).toFloat()
    val arrowTipY = h * 0.10f
    val arrowPath = Path().apply {
        moveTo(cx - w * 0.075f, arrowTipY + h * 0.09f)
        lineTo(cx, arrowTipY)
        lineTo(cx + w * 0.075f, arrowTipY + h * 0.09f)
    }
    drawPath(
        path = arrowPath,
        color = Color.White.copy(alpha = pulse),
        style = Stroke(width = w * 0.045f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawTargetFlask(
    w: Float,
    h: Float,
    tubeWidth: Float,
    requiredFluid: FluidState,
    reachedFluid: FluidState,
    fillFraction: Float,
    isSatisfied: Boolean,
    ambientPhase: Float
) {
    val cx = w / 2f
    val targetColor = fluidPrimaryColor(requiredFluid)

    // Neck from TOP edge to flask shoulder
    val neckPath = Path().apply {
        moveTo(cx, 0f)
        lineTo(cx, h * 0.34f)
    }
    drawGlassTubePath(neckPath, tubeWidth * 0.85f)
    if (reachedFluid != FluidState.EMPTY && fillFraction > 0.02f) {
        val neckFill = Path().apply {
            moveTo(cx, 0f)
            lineTo(cx, h * 0.34f * (fillFraction * 2f).coerceIn(0f, 1f))
        }
        drawFluidPath(neckFill, w * 0.14f, reachedFluid)
    }

    // Erlenmeyer conical body
    val bodyPath = Path().apply {
        moveTo(cx - tubeWidth * 0.36f, h * 0.31f)
        lineTo(cx + tubeWidth * 0.36f, h * 0.31f)
        lineTo(cx + w * 0.34f, h * 0.81f)
        quadraticTo(cx + w * 0.34f, h * 0.89f, cx + w * 0.24f, h * 0.89f)
        lineTo(cx - w * 0.24f, h * 0.89f)
        quadraticTo(cx - w * 0.34f, h * 0.89f, cx - w * 0.34f, h * 0.81f)
        close()
    }
    drawPath(bodyPath, color = LabFlowPalette.SlotFixedBg)

    // Fill from bottom up inside Erlenmeyer body
    if (reachedFluid != FluidState.EMPTY && fillFraction > 0.05f) {
        val level = ((fillFraction - 0.2f) / 0.8f).coerceIn(0.15f, 0.92f)
        val fillTopY = h * (0.89f - 0.54f * level)
        clipPath(bodyPath) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(fluidHighlightColor(reachedFluid), fluidPrimaryColor(reachedFluid)),
                    startY = fillTopY,
                    endY = h * 0.90f
                ),
                topLeft = Offset(0f, fillTopY),
                size = Size(w, h - fillTopY)
            )
            if (isSatisfied) {
                val b1Y = h * (0.84f - 0.38f * ((ambientPhase + 0.2f) % 1f))
                val b2Y = h * (0.84f - 0.38f * ((ambientPhase + 0.7f) % 1f))
                drawCircle(Color.White.copy(alpha = 0.8f), radius = w * 0.03f, center = Offset(cx - w * 0.11f, b1Y))
                drawCircle(Color.White.copy(alpha = 0.7f), radius = w * 0.025f, center = Offset(cx + w * 0.10f, b2Y))
            }
        }
    }

    // Glass wall + target-colored ring indicator
    drawPath(
        path = bodyPath,
        color = if (isSatisfied && fillFraction > 0.5f) LabFlowPalette.FluidProductEmerald else LabFlowPalette.GlassOutline,
        style = Stroke(width = w * 0.042f, join = StrokeJoin.Round)
    )

    // Target fluid color badge ring in the center of the flask
    val badgeCenter = Offset(cx, h * 0.65f)
    drawCircle(
        color = LabFlowPalette.BoardFrameBg.copy(alpha = 0.88f),
        radius = w * 0.125f,
        center = badgeCenter
    )
    drawCircle(
        color = targetColor,
        radius = w * 0.095f,
        center = badgeCenter,
        style = Stroke(width = w * 0.045f)
    )
    if (isSatisfied && fillFraction > 0.5f) {
        drawCircle(
            color = LabFlowPalette.FluidProductGlow,
            radius = w * 0.045f,
            center = badgeCenter
        )
    }
}

private fun DrawScope.drawHeaterPiece(
    w: Float,
    h: Float,
    tubeWidth: Float,
    fluidWidth: Float,
    fluidState: FluidState,
    fillFraction: Float,
    ambientPhase: Float
) {
    val cx = w / 2f
    val cy = h / 2f
    val glowPulse = 0.45f + 0.25f * sin(ambientPhase * 2f * PI).toFloat()

    // Glowing warm orange heating mantle cradle behind center coil
    drawRoundRect(
        color = LabFlowPalette.HeaterMantle.copy(alpha = glowPulse * 0.45f),
        topLeft = Offset(w * 0.20f, h * 0.24f),
        size = Size(w * 0.60f, h * 0.54f),
        cornerRadius = CornerRadius(w * 0.14f)
    )
    drawRoundRect(
        color = LabFlowPalette.HeaterMantle,
        topLeft = Offset(w * 0.24f, h * 0.66f),
        size = Size(w * 0.52f, h * 0.14f),
        cornerRadius = CornerRadius(w * 0.06f)
    )

    // Straight inlet/outlet arms + coiled reactor path
    val coilPath = Path().apply {
        moveTo(0f, cy)
        lineTo(w * 0.24f, cy)
        cubicTo(w * 0.30f, cy - h * 0.22f, w * 0.38f, cy + h * 0.22f, cx, cy)
        cubicTo(w * 0.62f, cy - h * 0.22f, w * 0.70f, cy + h * 0.22f, w * 0.76f, cy)
        lineTo(w, cy)
    }
    drawGlassTubePath(coilPath, tubeWidth * 0.82f)
    if (fluidState != FluidState.EMPTY && fillFraction > 0.02f) {
        drawFluidPath(coilPath, fluidWidth * 0.85f, fluidState)
    }

    // Small glowing heating coil filament dots under the glass coil
    for (i in -1..1) {
        drawCircle(
            color = LabFlowPalette.FluidRawHighlight.copy(alpha = 0.85f),
            radius = w * 0.028f,
            center = Offset(cx + i * w * 0.12f, h * 0.73f)
        )
    }
}

private fun DrawScope.drawCondenserPiece(
    w: Float,
    h: Float,
    tubeWidth: Float,
    fluidWidth: Float,
    fluidState: FluidState,
    fillFraction: Float,
    ambientPhase: Float
) {
    val cy = h / 2f

    // Cool blue outer Liebig cooling jacket
    val jacketLeft = w * 0.20f
    val jacketWidth = w * 0.60f
    val jacketTop = h * 0.23f
    val jacketHeight = h * 0.54f

    drawRoundRect(
        color = LabFlowPalette.CondenserJacket.copy(alpha = 0.20f),
        topLeft = Offset(jacketLeft, jacketTop),
        size = Size(jacketWidth, jacketHeight),
        cornerRadius = CornerRadius(w * 0.11f)
    )

    // Inner straight vapor/condensate tube
    val innerTube = Path().apply {
        moveTo(0f, cy)
        lineTo(w, cy)
    }
    drawGlassTubePath(innerTube, tubeWidth * 0.78f)
    if (fluidState != FluidState.EMPTY && fillFraction > 0.02f) {
        val f = fillFraction.coerceIn(0f, 1f)
        val active = Path().apply {
            moveTo(0f, cy)
            lineTo(w * f, cy)
        }
        drawFluidPath(active, fluidWidth * 0.82f, fluidState)
    }

    // Cooling spiral waves wrapped around the inner tube inside the Liebig jacket
    val spiralPath = Path().apply {
        moveTo(w * 0.24f, cy)
        cubicTo(w * 0.30f, jacketTop + h * 0.05f, w * 0.36f, jacketTop + jacketHeight - h * 0.05f, w * 0.42f, cy)
        cubicTo(w * 0.48f, jacketTop + h * 0.05f, w * 0.54f, jacketTop + jacketHeight - h * 0.05f, w * 0.60f, cy)
        cubicTo(w * 0.66f, jacketTop + h * 0.05f, w * 0.72f, jacketTop + jacketHeight - h * 0.05f, w * 0.76f, cy)
    }
    val waveAlpha = 0.55f + 0.25f * sin(ambientPhase * 2f * PI).toFloat()
    drawPath(
        path = spiralPath,
        color = LabFlowPalette.CondenserJacket.copy(alpha = waveAlpha),
        style = Stroke(width = w * 0.036f, cap = StrokeCap.Round)
    )

    // Jacket border + coolant side nozzles
    drawRoundRect(
        color = LabFlowPalette.CondenserJacket.copy(alpha = 0.85f),
        topLeft = Offset(jacketLeft, jacketTop),
        size = Size(jacketWidth, jacketHeight),
        cornerRadius = CornerRadius(w * 0.11f),
        style = Stroke(width = w * 0.034f)
    )
    drawLine(
        color = LabFlowPalette.CondenserJacket,
        start = Offset(w * 0.32f, jacketTop),
        end = Offset(w * 0.32f, jacketTop - h * 0.09f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = LabFlowPalette.CondenserJacket,
        start = Offset(w * 0.68f, jacketTop + jacketHeight),
        end = Offset(w * 0.68f, jacketTop + jacketHeight + h * 0.09f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawGlassTubePath(path: Path, tubeWidth: Float) {
    drawPath(
        path = path,
        color = LabFlowPalette.GlassOutline,
        style = Stroke(width = tubeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        color = LabFlowPalette.SlotEmptyBg,
        style = Stroke(width = tubeWidth * 0.72f, cap = StrokeCap.Butt, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        color = LabFlowPalette.GlassTubeInner,
        style = Stroke(width = tubeWidth * 0.72f, cap = StrokeCap.Butt, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawFluidPath(path: Path, fluidWidth: Float, fluidState: FluidState) {
    drawPath(
        path = path,
        color = fluidPrimaryColor(fluidState).copy(alpha = 0.90f),
        style = Stroke(width = fluidWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        color = fluidHighlightColor(fluidState).copy(alpha = 0.65f),
        style = Stroke(width = fluidWidth * 0.38f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawGlassSpecHighlight(start: Offset, end: Offset, width: Float) {
    drawLine(
        color = LabFlowPalette.GlassHighlight,
        start = start,
        end = end,
        strokeWidth = width,
        cap = StrokeCap.Round
    )
}
