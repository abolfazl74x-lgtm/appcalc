package com.example.ui.wellness.ergonomics

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class StretchAnimationType {
    THUMB_EXTENSION_PULL,
    PRAYER_WRIST_FLEXOR,
    WRIST_EXTENSOR_PRESS,
    MEDIAN_NERVE_GLIDE,
    CERVICAL_CHIN_TUCK,
    LATERAL_NECK_TILT,
    SCAPULAR_CHEST_OPENER,
    CROSS_BODY_SHOULDER,
    LUMBAR_EXTENSION_ARCH,
    SPINAL_CAT_COW_WAVE,
    CALF_STEP_STRETCH,
    STANDING_QUAD_PULL,
    PLANTAR_TOE_LIFT,
    ANKLE_MOBILITY_CIRCLES
}

private val AnimSagePrimary = Color(0xFF2E7D6E)
private val AnimSageDark = Color(0xFF1B4332)
private val AnimSageSoft = Color(0xFFEAF5F0)
private val AnimLavenderBg = Color(0xFFF3F0FF)
private val AnimPurpleAccent = Color(0xFF6D28D9)

@Composable
fun StretchAnimationGuide(
    animationType: StretchAnimationType,
    isPlaying: Boolean,
    isCompleted: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "stretch_guide_transition")
    val cycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isPlaying) 3600 else 5400,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "stretch_cycle"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tension_pulse"
    )

    val (stretchFactor, phaseCue) = computePhaseAndCue(
        animationType = animationType,
        cycle = cycle,
        isPlaying = isPlaying,
        isCompleted = isCompleted
    )

    val boxShape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(boxShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(AnimSageSoft, AnimLavenderBg.copy(alpha = 0.72f))
                )
            )
            .border(
                width = 1.dp,
                color = AnimSagePrimary.copy(alpha = 0.16f),
                shape = boxShape
            )
            .testTag("stretch_animation_guide")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            when (animationType) {
                StretchAnimationType.THUMB_EXTENSION_PULL ->
                    drawThumbExtensionPull(stretchFactor, pulse)
                StretchAnimationType.PRAYER_WRIST_FLEXOR ->
                    drawPrayerWristFlexor(stretchFactor, pulse)
                StretchAnimationType.WRIST_EXTENSOR_PRESS ->
                    drawWristExtensorPress(stretchFactor, pulse)
                StretchAnimationType.MEDIAN_NERVE_GLIDE ->
                    drawMedianNerveGlide(stretchFactor, pulse)
                StretchAnimationType.CERVICAL_CHIN_TUCK ->
                    drawCervicalChinTuck(stretchFactor, pulse)
                StretchAnimationType.LATERAL_NECK_TILT ->
                    drawLateralNeckTilt(stretchFactor, pulse)
                StretchAnimationType.SCAPULAR_CHEST_OPENER ->
                    drawScapularChestOpener(stretchFactor, pulse)
                StretchAnimationType.CROSS_BODY_SHOULDER ->
                    drawCrossBodyShoulder(stretchFactor, pulse)
                StretchAnimationType.LUMBAR_EXTENSION_ARCH ->
                    drawLumbarExtensionArch(stretchFactor, pulse)
                StretchAnimationType.SPINAL_CAT_COW_WAVE ->
                    drawSpinalCatCowWave(stretchFactor, pulse)
                StretchAnimationType.CALF_STEP_STRETCH ->
                    drawCalfStepStretch(stretchFactor, pulse)
                StretchAnimationType.STANDING_QUAD_PULL ->
                    drawStandingQuadPull(stretchFactor, pulse)
                StretchAnimationType.PLANTAR_TOE_LIFT ->
                    drawPlantarToeLift(stretchFactor, pulse)
                StretchAnimationType.ANKLE_MOBILITY_CIRCLES ->
                    drawAnkleMobilityCircles(cycle, pulse)
            }
        }

        // Compact live phase chip in top-right corner
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.White.copy(alpha = 0.88f),
            shadowElevation = 0.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .border(
                    width = 1.dp,
                    color = (if (isPlaying) AnimSagePrimary else AnimPurpleAccent).copy(alpha = 0.25f),
                    shape = RoundedCornerShape(999.dp)
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCompleted) Color(0xFF16A34A)
                            else if (isPlaying) AnimSagePrimary
                            else AnimPurpleAccent.copy(alpha = 0.75f)
                        )
                )
                Text(
                    text = phaseCue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AnimSageDark,
                    maxLines = 1
                )
            }
        }
    }
}

private fun computePhaseAndCue(
    animationType: StretchAnimationType,
    cycle: Float,
    isPlaying: Boolean,
    isCompleted: Boolean
): Pair<Float, String> {
    if (isCompleted) return 0f to "Routine Complete"

    if (animationType == StretchAnimationType.SPINAL_CAT_COW_WAVE) {
        val factor = sin(cycle * 2f * PI.toFloat())
        val cue = when {
            factor > 0.25f -> "Inhale • Arch"
            factor < -0.25f -> "Exhale • Round"
            else -> "Neutral Spine"
        }
        return factor to if (isPlaying) cue else "Preview • $cue"
    }

    if (animationType == StretchAnimationType.ANKLE_MOBILITY_CIRCLES) {
        val cue = if (cycle < 0.65f) "Circle Slow" else "Point & Flex"
        return cycle to if (isPlaying) cue else "Preview • $cue"
    }

    val (factor, phaseWord) = when {
        cycle < 0.32f -> {
            val t = cycle / 0.32f
            val eased = 0.5f - 0.5f * cos(t * PI.toFloat())
            eased to "Extend"
        }
        cycle < 0.70f -> 1f to "Hold • Breathe"
        else -> {
            val t = (cycle - 0.70f) / 0.30f
            val eased = 0.5f + 0.5f * cos(t * PI.toFloat())
            eased to "Release"
        }
    }

    val label = if (isPlaying) {
        phaseWord
    } else {
        if (phaseWord == "Hold • Breathe") "Extend → Hold → Release" else "Preview • $phaseWord"
    }
    return factor to label
}

internal object StretchDrawPalette {
    val bodyStroke = AnimSageDark
    val primaryLine = AnimSagePrimary
    val assistLine = Color(0xFF475569)
    val benchLine = AnimSagePrimary.copy(alpha = 0.35f)
    val tensionZone = AnimPurpleAccent
}

internal fun DrawScope.drawTensionZone(center: Offset, radius: Float, pulse: Float) {
    drawCircle(
        color = StretchDrawPalette.tensionZone.copy(alpha = 0.14f * pulse),
        radius = radius * (1.15f + 0.25f * pulse),
        center = center
    )
    drawCircle(
        color = StretchDrawPalette.tensionZone.copy(alpha = 0.28f * pulse),
        radius = radius * 0.68f,
        center = center
    )
}

internal fun DrawScope.drawFloorOrBenchBaseline(y: Float, startX: Float, endX: Float) {
    drawLine(
        color = StretchDrawPalette.benchLine,
        start = Offset(startX, y),
        end = Offset(endX, y),
        strokeWidth = 2.5.dp.toPx(),
        cap = StrokeCap.Round
    )
}

internal fun DrawScope.drawDirectionalArrow(
    start: Offset,
    end: Offset,
    color: Color = StretchDrawPalette.tensionZone,
    dashed: Boolean = false
) {
    val strokeW = 2.dp.toPx()
    drawLine(
        color = color,
        start = start,
        end = end,
        strokeWidth = strokeW,
        cap = StrokeCap.Round,
        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null
    )
    val angle = kotlin.math.atan2(end.y - start.y, end.x - start.x)
    val headLen = 7.dp.toPx()
    val spread = 0.52f
    val left = Offset(
        end.x - headLen * cos(angle - spread),
        end.y - headLen * sin(angle - spread)
    )
    val right = Offset(
        end.x - headLen * cos(angle + spread),
        end.y - headLen * sin(angle + spread)
    )
    val tipPath = Path().apply {
        moveTo(left.x, left.y)
        lineTo(end.x, end.y)
        lineTo(right.x, right.y)
    }
    drawPath(
        path = tipPath,
        color = color,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

internal fun DrawScope.drawCurvedArcArrow(
    topLeft: Offset,
    arcSize: Size,
    startAngle: Float,
    sweepAngle: Float,
    color: Color = StretchDrawPalette.tensionZone
) {
    val strokeW = 2.dp.toPx()
    drawArc(
        color = color,
        startAngle = startAngle,
        sweepAngle = sweepAngle,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeW, cap = StrokeCap.Round)
    )
    val endAngleRad = ((startAngle + sweepAngle) * PI / 180.0).toFloat()
    val rx = arcSize.width / 2f
    val ry = arcSize.height / 2f
    val cx = topLeft.x + rx
    val cy = topLeft.y + ry
    val tip = Offset(cx + rx * cos(endAngleRad), cy + ry * sin(endAngleRad))
    val tangent = if (sweepAngle >= 0f) endAngleRad + (PI.toFloat() / 2f) else endAngleRad - (PI.toFloat() / 2f)
    val headLen = 6.dp.toPx()
    val spread = 0.55f
    val p1 = Offset(tip.x - headLen * cos(tangent - spread), tip.y - headLen * sin(tangent - spread))
    val p2 = Offset(tip.x - headLen * cos(tangent + spread), tip.y - headLen * sin(tangent + spread))
    val path = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(tip.x, tip.y)
        lineTo(p2.x, p2.y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}
