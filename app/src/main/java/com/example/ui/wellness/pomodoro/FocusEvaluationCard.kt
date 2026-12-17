package com.example.ui.wellness.pomodoro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.roundToInt

private val EvalSagePrimary = Color(0xFF2E7D6E)
private val EvalSageContainer = Color(0xFFE2EFE9)

@Composable
fun FocusEvaluationCard(
    summary: FocusEvaluationSummary,
    selectedPeriod: FocusChartPeriod,
    onSelectPeriod: (FocusChartPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("focus_evaluation_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = EvalSagePrimary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Focus Score / Evaluation badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                ) {
                    Text(
                        text = "Focus Evaluation",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Daily progress, cadence & streak",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FocusScoreBadge(
                    score = summary.focusScore,
                    label = summary.evaluationLabel
                )
            }

            // Compact KPI Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FocusKpiPill(
                    icon = Icons.Outlined.Schedule,
                    value = "${summary.todayMinutes}m",
                    label = "Today",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_today_minutes")
                )
                FocusKpiPill(
                    icon = Icons.Outlined.BarChart,
                    value = "${summary.weeklyTotalMinutes}m",
                    label = "Weekly Total",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_weekly_total")
                )
                FocusKpiPill(
                    icon = Icons.Outlined.LocalFireDepartment,
                    value = "${summary.currentStreakDays}d",
                    label = "Streak",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_current_streak")
                )
            }

            // Daily | Weekly Segmented Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FocusChartPeriod.entries.forEach { period ->
                    val isSelected = selectedPeriod == period
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) EvalSagePrimary else Color.Transparent)
                            .clickable { onSelectPeriod(period) }
                            .testTag("pomodoro_chart_${period.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = period.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // Vertical Bar Chart (Daily 6-block or Weekly 7-day)
            val bars = if (selectedPeriod == FocusChartPeriod.DAILY) {
                summary.dailyBars
            } else {
                summary.weeklyBars
            }
            val referenceValue = if (selectedPeriod == FocusChartPeriod.DAILY) {
                summary.dailyBlockGoalMinutes.toFloat()
            } else {
                summary.weeklyAverageMinutes
            }
            val referenceLabel = if (selectedPeriod == FocusChartPeriod.DAILY) {
                "Goal ${summary.dailyBlockGoalMinutes}m"
            } else if (summary.weeklyAverageMinutes > 0f) {
                "Avg ${summary.weeklyAverageMinutes.roundToInt()}m"
            } else {
                null
            }
            val hasAnyMinutes = bars.any { it.minutes > 0 }

            FocusBarChart(
                bars = bars,
                referenceLineMinutes = referenceValue,
                referenceLineLabel = referenceLabel,
                highlightPrimaryOnly = selectedPeriod == FocusChartPeriod.WEEKLY
            )

            if (!hasAnyMinutes) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TrendingUp,
                        contentDescription = null,
                        tint = EvalSagePrimary.copy(alpha = 0.75f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = "Complete a focus sprint to see your focus trends",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusScoreBadge(
    score: Int,
    label: String
) {
    val hasScore = score > 0
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (hasScore) EvalSageContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.testTag("focus_score_badge")
    ) {
        Text(
            text = if (hasScore) "$score • $label" else label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (hasScore) EvalSagePrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun FocusKpiPill(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = EvalSagePrimary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FocusBarChart(
    bars: List<FocusChartBar>,
    referenceLineMinutes: Float,
    referenceLineLabel: String?,
    highlightPrimaryOnly: Boolean
) {
    val maxDataMinutes = bars.maxOfOrNull { it.minutes } ?: 0
    val scaleMax = max(30f, max(maxDataMinutes.toFloat(), referenceLineMinutes) * 1.15f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val guideColor = EvalSagePrimary.copy(alpha = 0.45f)
    val baselineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("focus_bar_chart")
    ) {
        // Reference caption row above chart
        if (referenceLineLabel != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = referenceLineLabel,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EvalSagePrimary.copy(alpha = 0.85f)
                )
            }
        }

        // Plot Area: minute labels + bars + dashed reference line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            // Background baseline & dashed reference line
            Canvas(modifier = Modifier.fillMaxSize()) {
                val topReservePx = 18.dp.toPx()
                val usableHeight = (size.height - topReservePx).coerceAtLeast(1f)

                // Bottom axis line
                drawLine(
                    color = baselineColor,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )

                // Subtle dashed goal / average reference line
                if (referenceLineMinutes > 0f) {
                    val ratio = (referenceLineMinutes / scaleMax).coerceIn(0f, 1f)
                    val lineY = size.height - (usableHeight * ratio)
                    drawLine(
                        color = guideColor,
                        start = Offset(0f, lineY),
                        end = Offset(size.width, lineY),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }
            }

            // Bars Row
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                bars.forEach { bar ->
                    val barFraction = (bar.minutes.toFloat() / scaleMax).coerceIn(0f, 1f)
                    val barColor = when {
                        bar.minutes <= 0 -> Color.Transparent
                        highlightPrimaryOnly && bar.isHighlighted -> EvalSagePrimary
                        highlightPrimaryOnly -> EvalSagePrimary.copy(alpha = 0.42f)
                        else -> EvalSagePrimary
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .height(18.dp)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bar.minutes > 0) {
                                Text(
                                    text = "${bar.minutes}m",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (bar.isHighlighted || !highlightPrimaryOnly) {
                                        EvalSagePrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(0.62f)
                                .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                .background(trackColor),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (bar.minutes > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(barFraction.coerceAtLeast(0.06f))
                                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                        .background(barColor)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // X-axis labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            bars.forEach { bar ->
                Text(
                    text = bar.label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 11.sp,
                    fontWeight = if (bar.isHighlighted) FontWeight.Bold else FontWeight.Medium,
                    color = if (bar.isHighlighted) EvalSagePrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
