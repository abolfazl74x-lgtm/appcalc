package com.example.ui.calculators.calibration

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PrimaryPurple
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
fun CalibrationCurveGraph(
    points: List<DataPoint>,
    regression: RegressionResult?,
    unknowns: List<UnknownSample> = emptyList(),
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val tickFormat = remember {
        DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .padding(12.dp)
            .testTag("calibration_curve_graph_container")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .testTag("calibration_canvas")
        ) {
            if (points.isEmpty()) return@Canvas

            // Calculate min/max data boundaries
            val rawMinX = min(0.0, points.minOf { it.x })
            val rawMaxX = max(points.maxOf { it.x }, rawMinX + 1.0)
            val rangeX = max(rawMaxX - rawMinX, 1.0)
            val minX = rawMinX - rangeX * 0.05
            val maxX = rawMaxX + rangeX * 0.08

            val rawMinY = min(0.0, points.minOf { it.y })
            val rawMaxY = max(points.maxOf { it.y }, rawMinY + 0.1)
            val rangeY = max(rawMaxY - rawMinY, 0.1)
            val minY = rawMinY - rangeY * 0.05
            val maxY = rawMaxY + rangeY * 0.08

            val paddingLeft = 44.dp.toPx()
            val paddingBottom = 32.dp.toPx()
            val paddingTop = 16.dp.toPx()
            val paddingRight = 16.dp.toPx()

            val plotWidth = size.width - paddingLeft - paddingRight
            val plotHeight = size.height - paddingTop - paddingBottom

            fun toCanvasX(x: Double): Float {
                return (paddingLeft + ((x - minX) / (maxX - minX)) * plotWidth).toFloat()
            }

            fun toCanvasY(y: Double): Float {
                return (paddingTop + plotHeight - ((y - minY) / (maxY - minY)) * plotHeight).toFloat()
            }

            val gridColor = Color(0xFFEEEEEE)
            val axisColor = Color(0xFF757575)
            val labelStyle = TextStyle(
                color = Color(0xFF616161),
                fontSize = 9.sp,
                fontFamily = FontFamily.SansSerif
            )

            val numXTicks = 5
            val xStep = (maxX - minX) / numXTicks
            for (i in 0..numXTicks) {
                val tickVal = minX + i * xStep
                val cx = toCanvasX(tickVal)
                if (cx in paddingLeft..(size.width - paddingRight)) {
                    // Vertical grid line
                    drawLine(
                        color = gridColor,
                        start = Offset(cx, paddingTop),
                        end = Offset(cx, paddingTop + plotHeight),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                    // X Tick label
                    val labelText = tickFormat.format(tickVal)
                    val textLayout = textMeasurer.measure(labelText, labelStyle)
                    drawText(
                        textMeasurer = textMeasurer,
                        text = labelText,
                        topLeft = Offset(cx - textLayout.size.width / 2f, paddingTop + plotHeight + 4.dp.toPx()),
                        style = labelStyle
                    )
                }
            }

            val numYTicks = 5
            val yStep = (maxY - minY) / numYTicks
            for (i in 0..numYTicks) {
                val tickVal = minY + i * yStep
                val cy = toCanvasY(tickVal)
                if (cy in paddingTop..(paddingTop + plotHeight)) {
                    // Horizontal grid line
                    drawLine(
                        color = gridColor,
                        start = Offset(paddingLeft, cy),
                        end = Offset(paddingLeft + plotWidth, cy),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                    // Y Tick label
                    val labelText = tickFormat.format(tickVal)
                    val textLayout = textMeasurer.measure(labelText, labelStyle)
                    drawText(
                        textMeasurer = textMeasurer,
                        text = labelText,
                        topLeft = Offset(paddingLeft - textLayout.size.width - 6.dp.toPx(), cy - textLayout.size.height / 2f),
                        style = labelStyle
                    )
                }
            }

            // Draw primary axes
            drawLine(
                color = axisColor,
                start = Offset(paddingLeft, paddingTop),
                end = Offset(paddingLeft, paddingTop + plotHeight),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = axisColor,
                start = Offset(paddingLeft, paddingTop + plotHeight),
                end = Offset(paddingLeft + plotWidth, paddingTop + plotHeight),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Draw linear regression line of best fit: y = m*x + b
            if (regression != null) {
                val startX = minX
                val endX = maxX
                val startY = regression.slope * startX + regression.intercept
                val endY = regression.slope * endX + regression.intercept

                drawLine(
                    color = PrimaryPurple,
                    start = Offset(toCanvasX(startX), toCanvasY(startY)),
                    end = Offset(toCanvasX(endX), toCanvasY(endY)),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Draw standard points
            val pointRadius = 5.dp.toPx()
            for (p in points) {
                val cx = toCanvasX(p.x)
                val cy = toCanvasY(p.y)
                // White outer ring for crisp contrast
                drawCircle(
                    color = Color.White,
                    radius = pointRadius + 2.dp.toPx(),
                    center = Offset(cx, cy)
                )
                // Primary Purple filled center
                drawCircle(
                    color = PrimaryPurple,
                    radius = pointRadius,
                    center = Offset(cx, cy)
                )
            }

            // Draw calculated unknown points along the curve if available
            val unknownColor = Color(0xFFE65100) // Deep Orange
            for (u in unknowns) {
                val calcX = u.calculatedX
                if (calcX != null) {
                    val cx = toCanvasX(calcX)
                    val cy = toCanvasY(u.responseY)
                    if (cx in paddingLeft..(paddingLeft + plotWidth) && cy in paddingTop..(paddingTop + plotHeight)) {
                        drawCircle(
                            color = Color.White,
                            radius = pointRadius + 2.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = unknownColor,
                            radius = pointRadius,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }
        }

        // Legend row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(color = PrimaryPurple, label = "Standard Points (X, Y)")
            Spacer(modifier = Modifier.width(16.dp))
            LegendLine(color = PrimaryPurple, label = "Fit Line (y=mx+b)")
            if (unknowns.any { it.calculatedX != null }) {
                Spacer(modifier = Modifier.width(16.dp))
                LegendItem(color = Color(0xFFE65100), label = "Unknowns")
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF616161)
        )
    }
}

@Composable
private fun LegendLine(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(2.5.dp)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF616161)
        )
    }
}
