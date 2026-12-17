package com.example.ui.wellness.ergonomics

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun DrawScope.drawThumbExtensionPull(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val stroke = 3.dp.toPx()
    val thin = 2.dp.toPx()

    // Extended forearm & palm line-art
    val wrist = Offset(w * 0.28f, h * 0.60f)
    val palmMid = Offset(w * 0.45f, h * 0.54f)
    val fingerBase = Offset(w * 0.56f, h * 0.50f)

    // Forearm contour
    drawLine(StretchDrawPalette.bodyStroke, Offset(w * 0.14f, h * 0.65f), wrist, stroke, StrokeCap.Round)
    // Palm & fingers
    val handPath = Path().apply {
        moveTo(wrist.x, wrist.y)
        lineTo(palmMid.x, palmMid.y)
        lineTo(fingerBase.x + w * 0.13f, fingerBase.y - h * 0.05f)
        moveTo(fingerBase.x, fingerBase.y)
        lineTo(fingerBase.x + w * 0.15f, fingerBase.y + h * 0.01f)
        moveTo(fingerBase.x - w * 0.01f, fingerBase.y + h * 0.05f)
        lineTo(fingerBase.x + w * 0.12f, fingerBase.y + h * 0.08f)
    }
    drawPath(handPath, StretchDrawPalette.bodyStroke, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // Animated thumb abducting downward/backward (angle increases with t)
    val thumbBase = Offset(w * 0.39f, h * 0.59f)
    val thumbAngle = (0.55f + 0.52f * t) // radians downward
    val thumbLen = h * 0.25f
    val thumbTip = Offset(
        thumbBase.x + thumbLen * cos(thumbAngle),
        thumbBase.y + thumbLen * sin(thumbAngle)
    )
    drawTensionZone(Offset(thumbBase.x + w * 0.02f, thumbBase.y + h * 0.04f), h * 0.12f, pulse)
    drawLine(StretchDrawPalette.primaryLine, thumbBase, thumbTip, stroke * 1.1f, StrokeCap.Round)

    // Opposing hand gentle pull indicator near thumb tip
    val assistGrip = Offset(thumbTip.x - w * 0.04f, thumbTip.y + h * 0.05f)
    drawLine(StretchDrawPalette.assistLine, Offset(assistGrip.x - w * 0.09f, assistGrip.y + h * 0.07f), thumbTip, thin, StrokeCap.Round)
    drawCircle(StretchDrawPalette.assistLine, radius = 3.5.dp.toPx(), center = thumbTip)

    // Curved directional motion arrow
    drawCurvedArcArrow(
        topLeft = Offset(thumbBase.x - w * 0.04f, thumbBase.y - h * 0.02f),
        arcSize = Size(w * 0.16f, h * 0.32f),
        startAngle = 25f,
        sweepAngle = 55f
    )
}

internal fun DrawScope.drawPrayerWristFlexor(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val stroke = 3.dp.toPx()

    // Wrist lowers from upper chest toward waist as t -> 1
    val wristY = h * (0.48f + 0.22f * t)
    val fingerTopY = wristY - h * 0.26f

    // Highlighted wrist flexion zone
    drawTensionZone(Offset(cx, wristY), h * 0.13f, pulse)

    // Pressed palms in center
    drawLine(StretchDrawPalette.primaryLine, Offset(cx - 2.dp.toPx(), fingerTopY), Offset(cx - 2.dp.toPx(), wristY), stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.primaryLine, Offset(cx + 2.dp.toPx(), fingerTopY), Offset(cx + 2.dp.toPx(), wristY), stroke, StrokeCap.Round)

    // Left & right forearms angling outward toward elbows
    val elbowSpread = w * (0.14f + 0.09f * t)
    val elbowY = h * 0.72f
    drawLine(StretchDrawPalette.bodyStroke, Offset(cx - 2.dp.toPx(), wristY), Offset(cx - elbowSpread, elbowY), stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, Offset(cx + 2.dp.toPx(), wristY), Offset(cx + elbowSpread, elbowY), stroke, StrokeCap.Round)

    // Downward directional arrow beside prayer hands
    drawDirectionalArrow(
        start = Offset(cx + w * 0.12f, h * 0.34f),
        end = Offset(cx + w * 0.12f, h * 0.64f)
    )
}

internal fun DrawScope.drawWristExtensorPress(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val stroke = 3.dp.toPx()

    // Extended horizontal arm
    val shoulder = Offset(w * 0.18f, h * 0.45f)
    val wrist = Offset(w * 0.52f, h * 0.45f)
    drawLine(StretchDrawPalette.bodyStroke, shoulder, wrist, stroke, StrokeCap.Round)

    // Dorsal forearm tension glow
    drawTensionZone(Offset(w * 0.44f, h * 0.42f), h * 0.12f, pulse)

    // Hand flexing downward toward bench (angle increases with t)
    val flexAngle = (0.35f + 0.95f * t) // downward from horizontal
    val handLen = h * 0.28f
    val fingerTip = Offset(
        wrist.x + handLen * cos(flexAngle),
        wrist.y + handLen * sin(flexAngle)
    )
    drawLine(StretchDrawPalette.primaryLine, wrist, fingerTip, stroke * 1.05f, StrokeCap.Round)

    // Opposite hand pressing gently on back of hand
    val pressPoint = Offset(
        wrist.x + handLen * 0.62f * cos(flexAngle),
        wrist.y + handLen * 0.62f * sin(flexAngle)
    )
    drawLine(
        StretchDrawPalette.assistLine,
        Offset(pressPoint.x + w * 0.13f, pressPoint.y - h * 0.08f),
        pressPoint,
        2.2.dp.toPx(),
        StrokeCap.Round
    )

    // Bench baseline + curved arc
    drawFloorOrBenchBaseline(h * 0.84f, w * 0.15f, w * 0.85f)
    drawCurvedArcArrow(
        topLeft = Offset(wrist.x - w * 0.04f, wrist.y - h * 0.04f),
        arcSize = Size(w * 0.18f, h * 0.34f),
        startAngle = 5f,
        sweepAngle = 58f
    )
}

internal fun DrawScope.drawMedianNerveGlide(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val stroke = 3.dp.toPx()

    val shoulder = Offset(w * 0.30f, h * 0.52f)
    // Upper torso & head tilting subtly away as arm extends
    val torsoBottom = Offset(w * 0.30f, h * 0.86f)
    drawLine(StretchDrawPalette.bodyStroke, torsoBottom, shoulder, stroke, StrokeCap.Round)

    val headCenter = Offset(w * (0.30f - 0.06f * t), h * 0.28f)
    drawLine(StretchDrawPalette.bodyStroke, shoulder, Offset(headCenter.x, headCenter.y + h * 0.10f), stroke, StrokeCap.Round)
    drawCircle(StretchDrawPalette.bodyStroke, radius = h * 0.10f, center = headCenter, style = Stroke(stroke))

    // Arm opening outward from bent to extended with wrist extended back
    val elbow = Offset(
        w * (0.44f + 0.08f * t),
        h * (0.58f - 0.04f * t)
    )
    val wrist = Offset(
        w * (0.54f + 0.18f * t),
        h * (0.48f + 0.04f * t)
    )
    val palmTip = Offset(
        wrist.x + w * (0.04f + 0.05f * t),
        wrist.y - h * (0.10f - 0.03f * t)
    )

    // Median nerve pulse along forearm-wrist path
    drawTensionZone(wrist, h * 0.11f, pulse)
    drawLine(StretchDrawPalette.tensionZone.copy(alpha = 0.55f), shoulder, wrist, 1.5.dp.toPx(), StrokeCap.Round)

    drawLine(StretchDrawPalette.primaryLine, shoulder, elbow, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.primaryLine, elbow, wrist, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.primaryLine, wrist, palmTip, stroke, StrokeCap.Round)

    // Opposite tilt arrow at head & glide arrow at wrist
    drawDirectionalArrow(Offset(w * 0.28f, h * 0.14f), Offset(w * 0.18f, h * 0.18f))
    drawDirectionalArrow(Offset(w * 0.62f, h * 0.64f), Offset(w * 0.78f, h * 0.56f))
}

internal fun DrawScope.drawCervicalChinTuck(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val stroke = 3.dp.toPx()

    // Side profile upright spine & torso
    val spineBase = Offset(w * 0.44f, h * 0.88f)
    val neckBase = Offset(w * 0.44f, h * 0.56f)
    drawLine(StretchDrawPalette.bodyStroke, spineBase, neckBase, stroke, StrokeCap.Round)
    // Shoulder hint
    drawLine(StretchDrawPalette.bodyStroke, Offset(w * 0.36f, h * 0.60f), Offset(w * 0.52f, h * 0.60f), stroke, StrokeCap.Round)

    // Head glides horizontally backward (leftward in profile facing right) from forward posture
    val headX = w * (0.53f - 0.09f * t)
    val headY = h * 0.33f
    drawTensionZone(Offset(w * 0.44f, h * 0.46f), h * 0.12f, pulse)

    drawLine(StretchDrawPalette.primaryLine, neckBase, Offset(headX, headY + h * 0.11f), stroke, StrokeCap.Round)
    drawCircle(StretchDrawPalette.bodyStroke, radius = h * 0.13f, center = Offset(headX, headY), style = Stroke(stroke))
    // Nose/chin cue facing right
    drawLine(
        StretchDrawPalette.bodyStroke,
        Offset(headX + h * 0.12f, headY),
        Offset(headX + h * 0.17f, headY + h * 0.03f),
        2.dp.toPx(),
        StrokeCap.Round
    )

    // Horizontal retraction arrow
    drawDirectionalArrow(
        start = Offset(w * 0.68f, headY + h * 0.06f),
        end = Offset(w * 0.54f, headY + h * 0.06f)
    )
}

internal fun DrawScope.drawLateralNeckTilt(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val stroke = 3.dp.toPx()

    // Level shoulders (left shoulder anchored low)
    val leftShoulder = Offset(cx - w * 0.18f, h * 0.62f)
    val rightShoulder = Offset(cx + w * 0.18f, h * 0.62f)
    val neckBase = Offset(cx, h * 0.58f)

    drawLine(StretchDrawPalette.bodyStroke, Offset(cx, h * 0.88f), neckBase, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, leftShoulder, neckBase, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, neckBase, rightShoulder, stroke, StrokeCap.Round)

    // Upper trapezius highlight on stretched side
    drawTensionZone(Offset(cx - w * 0.09f, h * 0.54f), h * 0.12f, pulse)

    // Head tilting smoothly toward right shoulder
    val tiltAngle = 0.42f * t
    val neckLen = h * 0.24f
    val headCenter = Offset(
        neckBase.x + neckLen * sin(tiltAngle),
        neckBase.y - neckLen * cos(tiltAngle)
    )
    drawLine(StretchDrawPalette.primaryLine, neckBase, headCenter, stroke, StrokeCap.Round)
    drawCircle(StretchDrawPalette.bodyStroke, radius = h * 0.12f, center = headCenter, style = Stroke(stroke))

    // Curved arc showing lateral ear-to-shoulder tilt
    drawCurvedArcArrow(
        topLeft = Offset(cx - w * 0.04f, h * 0.14f),
        arcSize = Size(w * 0.22f, h * 0.34f),
        startAngle = -85f,
        sweepAngle = 52f
    )
}

internal fun DrawScope.drawScapularChestOpener(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val stroke = 3.dp.toPx()

    val neckBase = Offset(cx, h * 0.50f)
    val spineBottom = Offset(cx, h * 0.86f)
    drawCircle(StretchDrawPalette.bodyStroke, radius = h * 0.10f, center = Offset(cx, h * 0.28f), style = Stroke(stroke))
    drawLine(StretchDrawPalette.bodyStroke, spineBottom, Offset(cx, h * 0.38f), stroke, StrokeCap.Round)

    // Chest / scapular opening zone
    drawTensionZone(Offset(cx, h * 0.52f), h * 0.16f, pulse)

    // Goalpost arms opening outward & back as t -> 1
    val shoulderW = w * 0.12f
    val elbowW = w * (0.20f + 0.08f * t)
    val elbowY = h * (0.56f - 0.04f * t)
    val handW = elbowW + w * 0.03f * t
    val handY = h * 0.32f

    val armPath = Path().apply {
        moveTo(cx - handW, handY)
        lineTo(cx - elbowW, elbowY)
        lineTo(cx - shoulderW, h * 0.50f)
        lineTo(cx + shoulderW, h * 0.50f)
        lineTo(cx + elbowW, elbowY)
        lineTo(cx + handW, handY)
    }
    drawPath(armPath, StretchDrawPalette.primaryLine, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // Dual outward expansion arrows
    drawDirectionalArrow(Offset(cx - w * 0.16f, h * 0.26f), Offset(cx - w * 0.28f, h * 0.22f))
    drawDirectionalArrow(Offset(cx + w * 0.16f, h * 0.26f), Offset(cx + w * 0.28f, h * 0.22f))
}

internal fun DrawScope.drawCrossBodyShoulder(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val stroke = 3.dp.toPx()

    drawCircle(StretchDrawPalette.bodyStroke, radius = h * 0.10f, center = Offset(cx, h * 0.26f), style = Stroke(stroke))
    drawLine(StretchDrawPalette.bodyStroke, Offset(cx, h * 0.36f), Offset(cx, h * 0.86f), stroke, StrokeCap.Round)
    val leftShoulder = Offset(cx - w * 0.13f, h * 0.48f)
    val rightShoulder = Offset(cx + w * 0.13f, h * 0.48f)
    drawLine(StretchDrawPalette.bodyStroke, leftShoulder, rightShoulder, stroke, StrokeCap.Round)

    // Posterior deltoid highlight
    drawTensionZone(rightShoulder, h * 0.12f, pulse)

    // Right arm pulling horizontally across chest toward left
    val handEndX = cx - w * (0.06f + 0.14f * t)
    val armY = h * 0.53f
    drawLine(StretchDrawPalette.primaryLine, rightShoulder, Offset(handEndX, armY), stroke * 1.05f, StrokeCap.Round)

    // Left forearm hooking & drawing it closer
    val hookX = cx - w * (0.01f + 0.05f * t)
    drawLine(StretchDrawPalette.assistLine, leftShoulder, Offset(hookX, h * 0.64f), 2.5.dp.toPx(), StrokeCap.Round)
    drawLine(StretchDrawPalette.assistLine, Offset(hookX, h * 0.64f), Offset(hookX, armY - h * 0.05f), 2.5.dp.toPx(), StrokeCap.Round)

    // Horizontal pull arrow
    drawDirectionalArrow(Offset(cx + w * 0.08f, h * 0.42f), Offset(cx - w * 0.16f, h * 0.42f))
}

internal fun DrawScope.drawLumbarExtensionArch(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val stroke = 3.dp.toPx()

    val feet = Offset(w * 0.48f, h * 0.88f)
    val hip = Offset(w * (0.48f + 0.05f * t), h * 0.60f)
    val shoulder = Offset(w * (0.48f - 0.09f * t), h * 0.38f)
    val head = Offset(w * (0.48f - 0.13f * t), h * 0.22f)

    drawFloorOrBenchBaseline(feet.y, w * 0.25f, w * 0.72f)
    // Legs
    drawLine(StretchDrawPalette.bodyStroke, feet, hip, stroke, StrokeCap.Round)

    // Lumbar curve highlight
    drawTensionZone(Offset(hip.x - w * 0.02f, hip.y - h * 0.08f), h * 0.12f, pulse)

    // Curved arched spine (Quadratic Bezier)
    val spinePath = Path().apply {
        moveTo(hip.x, hip.y)
        quadraticTo(
            hip.x + w * 0.03f * t,
            (hip.y + shoulder.y) / 2f,
            shoulder.x,
            shoulder.y
        )
    }
    drawPath(spinePath, StretchDrawPalette.primaryLine, style = Stroke(stroke * 1.1f, cap = StrokeCap.Round))
    drawCircle(StretchDrawPalette.bodyStroke, radius = h * 0.09f, center = head, style = Stroke(stroke))

    // Hands supporting lower back
    drawLine(StretchDrawPalette.assistLine, shoulder, Offset(hip.x - w * 0.04f, hip.y - h * 0.04f), 2.2.dp.toPx(), StrokeCap.Round)

    // Backward arch directional arc
    drawCurvedArcArrow(
        topLeft = Offset(w * 0.28f, h * 0.18f),
        arcSize = Size(w * 0.20f, h * 0.34f),
        startAngle = -55f,
        sweepAngle = -68f
    )
}

internal fun DrawScope.drawSpinalCatCowWave(t: Float, pulse: Float) {
    // t ranges from -1f (Cat round) to +1f (Cow arch)
    val w = size.width
    val h = size.height
    val stroke = 3.dp.toPx()

    val benchY = h * 0.56f
    // Lab bench outline on the right
    drawFloorOrBenchBaseline(h * 0.88f, w * 0.18f, w * 0.84f)
    drawLine(StretchDrawPalette.benchLine, Offset(w * 0.62f, benchY), Offset(w * 0.82f, benchY), 3.dp.toPx(), StrokeCap.Round)
    drawLine(StretchDrawPalette.benchLine, Offset(w * 0.65f, benchY), Offset(w * 0.65f, h * 0.88f), 2.5.dp.toPx(), StrokeCap.Round)

    val hip = Offset(w * 0.32f, h * 0.56f)
    val shoulder = Offset(w * 0.54f, h * 0.52f)
    // Legs + arms supporting on bench
    drawLine(StretchDrawPalette.bodyStroke, Offset(w * 0.30f, h * 0.88f), hip, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, shoulder, Offset(w * 0.64f, benchY), stroke, StrokeCap.Round)

    // Spine curving up (Cat, t < 0) or down (Cow, t > 0)
    val midX = (hip.x + shoulder.x) / 2f
    val curveOffset = h * 0.14f * t // +t drops belly (Cow), -t arches spine up (Cat)
    val midSpine = Offset(midX, (hip.y + shoulder.y) / 2f + curveOffset)

    drawTensionZone(midSpine, h * 0.12f, pulse)

    val spinePath = Path().apply {
        moveTo(hip.x, hip.y)
        quadraticTo(midX, midSpine.y, shoulder.x, shoulder.y)
    }
    drawPath(spinePath, StretchDrawPalette.primaryLine, style = Stroke(stroke * 1.15f, cap = StrokeCap.Round))

    // Head gently lifts on Cow, tucks on Cat
    val head = Offset(shoulder.x + w * 0.06f, shoulder.y - h * (0.11f + 0.05f * t))
    drawCircle(StretchDrawPalette.bodyStroke, radius = h * 0.085f, center = head, style = Stroke(stroke))

    // Vertical spine wave indicator arrows
    drawDirectionalArrow(
        start = Offset(midX, h * 0.24f),
        end = Offset(midX, if (t >= 0f) h * 0.38f else h * 0.15f)
    )
}

internal fun DrawScope.drawCalfStepStretch(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val floorY = h * 0.88f
    val stroke = 3.dp.toPx()

    drawFloorOrBenchBaseline(floorY, w * 0.14f, w * 0.86f)
    // Lab bench / wall on the right
    drawLine(StretchDrawPalette.benchLine, Offset(w * 0.72f, h * 0.20f), Offset(w * 0.72f, floorY), 3.dp.toPx(), StrokeCap.Round)

    val backFoot = Offset(w * 0.26f, floorY)
    val frontFoot = Offset(w * 0.56f, floorY)

    // Torso & front knee lean forward with t while back heel stays planted
    val hip = Offset(w * (0.45f + 0.06f * t), h * 0.52f)
    val frontKnee = Offset(w * (0.55f + 0.07f * t), h * 0.69f)
    val shoulder = Offset(w * (0.52f + 0.06f * t), h * 0.30f)

    // Back calf tension highlight
    val calfMid = Offset((backFoot.x + hip.x) / 2f, (backFoot.y + hip.y) / 2f + h * 0.05f)
    drawTensionZone(calfMid, h * 0.12f, pulse)

    // Back straight leg + front bent leg + torso + arms pushing wall
    drawLine(StretchDrawPalette.primaryLine, backFoot, hip, stroke * 1.1f, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, hip, frontKnee, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, frontKnee, frontFoot, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, hip, shoulder, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.assistLine, shoulder, Offset(w * 0.72f, h * 0.34f), 2.5.dp.toPx(), StrokeCap.Round)
    drawCircle(StretchDrawPalette.bodyStroke, radius = h * 0.08f, center = Offset(shoulder.x + w * 0.01f, h * 0.16f), style = Stroke(stroke))

    // Forward lean arrow
    drawDirectionalArrow(Offset(w * 0.52f, h * 0.56f), Offset(w * 0.65f, h * 0.56f))
}

internal fun DrawScope.drawStandingQuadPull(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val floorY = h * 0.88f
    val stroke = 3.dp.toPx()

    drawFloorOrBenchBaseline(floorY, w * 0.20f, w * 0.80f)
    // Bench edge for balance on left
    drawLine(StretchDrawPalette.benchLine, Offset(w * 0.22f, h * 0.52f), Offset(w * 0.34f, h * 0.52f), 3.dp.toPx(), StrokeCap.Round)

    val hip = Offset(w * 0.48f, h * 0.54f)
    val shoulder = Offset(w * 0.48f, h * 0.30f)
    // Standing leg + torso + balance hand
    drawLine(StretchDrawPalette.bodyStroke, Offset(w * 0.48f, floorY), hip, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, hip, shoulder, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.assistLine, shoulder, Offset(w * 0.30f, h * 0.52f), 2.2.dp.toPx(), StrokeCap.Round)
    drawCircle(StretchDrawPalette.bodyStroke, radius = h * 0.08f, center = Offset(w * 0.48f, h * 0.17f), style = Stroke(stroke))

    // Quad muscle highlight
    val knee = Offset(w * 0.50f, h * 0.75f)
    drawTensionZone(Offset(w * 0.50f, h * 0.64f), h * 0.11f, pulse)
    drawLine(StretchDrawPalette.primaryLine, hip, knee, stroke * 1.1f, StrokeCap.Round)

    // Rear lower leg flexing up toward glutes as t -> 1
    val shinAngle = 0.45f + 1.25f * t // bends upward behind
    val shinLen = h * 0.24f
    val ankle = Offset(
        knee.x + shinLen * cos(shinAngle),
        knee.y - shinLen * sin(shinAngle) * 0.55f
    )
    drawLine(StretchDrawPalette.primaryLine, knee, ankle, stroke * 1.05f, StrokeCap.Round)
    // Hand holding ankle
    drawLine(StretchDrawPalette.assistLine, shoulder, ankle, 2.2.dp.toPx(), StrokeCap.Round)

    // Upward heel pull arc
    drawCurvedArcArrow(
        topLeft = Offset(w * 0.54f, h * 0.56f),
        arcSize = Size(w * 0.18f, h * 0.26f),
        startAngle = 60f,
        sweepAngle = -75f
    )
}

internal fun DrawScope.drawPlantarToeLift(t: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val floorY = h * 0.82f
    val stroke = 3.dp.toPx()

    drawFloorOrBenchBaseline(floorY, w * 0.16f, w * 0.84f)

    // Lower shin & heel planted on floor
    val ankle = Offset(w * 0.34f, h * 0.54f)
    val heel = Offset(w * 0.30f, floorY)
    val ballOfFoot = Offset(w * 0.54f, floorY)

    drawLine(StretchDrawPalette.bodyStroke, Offset(w * 0.34f, h * 0.22f), ankle, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, ankle, heel, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, heel, ballOfFoot, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, ankle, ballOfFoot, stroke, StrokeCap.Round)

    // Plantar fascia highlight under arch
    drawTensionZone(Offset(w * 0.44f, floorY - h * 0.04f), h * 0.12f, pulse)

    // Toes lifting upward smoothly off floor as t -> 1
    val toeTip = Offset(w * 0.68f, floorY - h * (0.04f + 0.16f * t))
    drawLine(StretchDrawPalette.primaryLine, ballOfFoot, toeTip, stroke * 1.15f, StrokeCap.Round)
    drawCircle(StretchDrawPalette.primaryLine, radius = 4.dp.toPx(), center = toeTip)

    // Upward toe lift arrow
    drawDirectionalArrow(
        start = Offset(w * 0.68f, floorY - h * 0.02f),
        end = Offset(w * 0.68f, floorY - h * 0.28f)
    )
}

internal fun DrawScope.drawAnkleMobilityCircles(cycle: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val floorY = h * 0.88f
    val stroke = 3.dp.toPx()

    drawFloorOrBenchBaseline(floorY, w * 0.16f, w * 0.84f)

    // Lifted shin & ankle
    val knee = Offset(w * 0.42f, h * 0.20f)
    val ankle = Offset(w * 0.42f, h * 0.56f)
    val heel = Offset(w * 0.36f, h * 0.64f)
    drawLine(StretchDrawPalette.bodyStroke, knee, ankle, stroke, StrokeCap.Round)
    drawLine(StretchDrawPalette.bodyStroke, ankle, heel, stroke, StrokeCap.Round)

    drawTensionZone(ankle, h * 0.13f, pulse)

    // Foot rotating in smooth circular mobility orbit
    val theta = cycle * 2f * PI.toFloat()
    val orbitCenter = Offset(w * 0.58f, h * 0.64f)
    val rx = w * 0.07f
    val ry = h * 0.10f
    val toe = Offset(orbitCenter.x + rx * cos(theta), orbitCenter.y + ry * sin(theta))

    drawLine(StretchDrawPalette.primaryLine, heel, toe, stroke * 1.1f, StrokeCap.Round)
    drawLine(StretchDrawPalette.primaryLine, ankle, toe, stroke, StrokeCap.Round)
    drawCircle(StretchDrawPalette.primaryLine, radius = 4.dp.toPx(), center = toe)

    // Circular arrow around toe path
    drawCurvedArcArrow(
        topLeft = Offset(orbitCenter.x - rx * 1.3f, orbitCenter.y - ry * 1.3f),
        arcSize = Size(rx * 2.6f, ry * 2.6f),
        startAngle = -40f,
        sweepAngle = 250f
    )
}
