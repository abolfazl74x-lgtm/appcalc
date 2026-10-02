package com.example.ui.calculators.calibration

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.dashboard.DashboardViewModel
import com.example.ui.dashboard.LocalDashboardViewModel
import com.example.ui.theme.BackgroundLight
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.TextDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    viewModel: CalibrationViewModel,
    onBack: () -> Unit,
    dashboardViewModel: DashboardViewModel = LocalDashboardViewModel.current
) {
    val standardPoints by viewModel.standardPoints.collectAsStateWithLifecycle()
    val unknownSamples by viewModel.unknownSamples.collectAsStateWithLifecycle()
    val regressionResult by viewModel.regressionResult.collectAsStateWithLifecycle()
    val inputPointX by viewModel.inputPointX.collectAsStateWithLifecycle()
    val inputPointY by viewModel.inputPointY.collectAsStateWithLifecycle()
    val inputUnknownY by viewModel.inputUnknownY.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var showTheorySheet by remember { mutableStateOf(false) }
    val favorites by dashboardViewModel.favorites.collectAsStateWithLifecycle()
    val isFavorite = favorites.contains("calibration_curve")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calibration Curve", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("calibration_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showTheorySheet = true }) {
                        Icon(Icons.Outlined.Info, contentDescription = "Theory")
                    }
                    IconButton(
                        onClick = { dashboardViewModel.toggleFavorite("calibration_curve") },
                        modifier = Modifier.testTag("calibration_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                            tint = if (isFavorite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        containerColor = BackgroundLight
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Error banner if any
            if (errorMessage != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // -------------------------------------------------------------
            // Section 1: Standard Points Input
            // -------------------------------------------------------------
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("section_standard_points"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Science,
                                    contentDescription = null,
                                    tint = PrimaryPurple,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Standard Calibration Points",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryPurple
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = { viewModel.loadExampleData() },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Example", fontSize = 12.sp)
                                }
                                if (standardPoints.isNotEmpty()) {
                                    TextButton(
                                        onClick = { viewModel.clearStandardPoints() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("Clear", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Add known standards with known concentration (X) and instrument response (Y).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Input Row: Concentration (X), Response (Y), Add Point Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = inputPointX,
                                onValueChange = { viewModel.setInputPointX(it) },
                                label = { Text("Conc. (X)") },
                                placeholder = { Text("e.g. 20.0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_point_x"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = inputPointY,
                                onValueChange = { viewModel.setInputPointY(it) },
                                label = { Text("Resp. (Y)") },
                                placeholder = { Text("e.g. 0.225") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_point_y"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            IconButton(
                                onClick = { viewModel.addPointFromInput() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(PrimaryPurple, shape = RoundedCornerShape(12.dp))
                                    .testTag("add_point_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add Point",
                                    tint = Color.White
                                )
                            }
                        }

                        // Added Points Table/List
                        if (standardPoints.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            Text(
                                text = "Standard Points (${standardPoints.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = TextDark
                            )

                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                standardPoints.forEachIndexed { index, point ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = BackgroundLight,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Surface(
                                                    color = PrimaryPurple.copy(alpha = 0.15f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "S${index + 1}",
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = PrimaryPurple
                                                    )
                                                }
                                                Text(
                                                    text = "X: ${CalibrationViewModel.formatNumber(point.x, 4)}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = TextDark
                                                )
                                                Text(
                                                    text = "Y: ${CalibrationViewModel.formatNumber(point.y, 4)}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = TextDark
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.removeStandardPoint(point.id) },
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .testTag("delete_point_${point.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete point",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // -------------------------------------------------------------
            // Section 2: Regression Results & Graph (Only shown if points >= 2)
            // -------------------------------------------------------------
            if (standardPoints.size >= 2 && regressionResult != null) {
                val regression = regressionResult!!
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("section_regression_results"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoGraph,
                                    contentDescription = null,
                                    tint = PrimaryPurple,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Regression Results & Plot",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryPurple
                                )
                            }

                            // Linear Equation & R² Cards
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Equation Card
                                Surface(
                                    modifier = Modifier.weight(1.2f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = BackgroundLight
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Best-Fit Equation",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val slopeFormatted = CalibrationViewModel.formatNumber(regression.slope, 4)
                                        val interceptFormatted = CalibrationViewModel.formatNumber(regression.intercept, 4)
                                        val sign = if (regression.intercept >= 0) "+" else "-"
                                        val absIntercept = CalibrationViewModel.formatNumber(kotlin.math.abs(regression.intercept), 4)

                                        Text(
                                            text = "y = ${slopeFormatted}x $sign $absIntercept",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            color = PrimaryPurple
                                        )
                                        Text(
                                            text = "Slope (m): $slopeFormatted",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextDark
                                        )
                                        Text(
                                            text = "Intercept (b): $interceptFormatted",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextDark
                                        )
                                    }
                                }

                                // R² Card with color coding
                                val r2 = regression.rSquared
                                val r2Color = when {
                                    r2 >= 0.99 -> Color(0xFF2E7D32) // Green: Excellent linearity
                                    r2 >= 0.95 -> Color(0xFFE65100) // Amber: Moderate linearity
                                    else -> Color(0xFFC62828)       // Red: Poor linearity (< 0.95)
                                }
                                val r2Status = when {
                                    r2 >= 0.995 -> "Excellent"
                                    r2 >= 0.99 -> "Good"
                                    r2 >= 0.95 -> "Moderate"
                                    else -> "Poor Fit"
                                }

                                Surface(
                                    modifier = Modifier.weight(0.8f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = r2Color.copy(alpha = 0.08f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Coefficient (R²)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = String.format(java.util.Locale.US, "%.4f", r2),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = FontFamily.Monospace,
                                            color = r2Color
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = r2Color.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = r2Status,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = r2Color,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Native Compose 2D Scatter Plot Canvas Graph
                            Text(
                                text = "Concentration (X) vs. Response (Y)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = TextDark
                            )

                            CalibrationCurveGraph(
                                points = standardPoints,
                                regression = regression,
                                unknowns = unknownSamples
                            )
                        }
                    }
                }
            } else if (standardPoints.size < 2) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Regression and Graph require at least 2 standard points.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = { viewModel.loadExampleData() }) {
                                Text("Load Example Curve")
                            }
                        }
                    }
                }
            }

            // -------------------------------------------------------------
            // Section 3: Unknown Samples Calculator
            // -------------------------------------------------------------
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("section_unknown_samples"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Unknown Samples Calculator",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryPurple
                                )
                            }
                            if (unknownSamples.isNotEmpty()) {
                                TextButton(
                                    onClick = { viewModel.clearUnknownSamples() },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Clear", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        Text(
                            text = "Calculate unknown concentration X from measured response Y using formula: X = (Y - b) / m",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = inputUnknownY,
                                onValueChange = { viewModel.setInputUnknownY(it) },
                                label = { Text("Response (Y)") },
                                placeholder = { Text("e.g. 0.450") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_unknown_y"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            Button(
                                onClick = { viewModel.addUnknownSampleFromInput() },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                                modifier = Modifier
                                    .height(56.dp)
                                    .testTag("add_unknown_button")
                            ) {
                                Text("Add Sample", fontWeight = FontWeight.Bold)
                            }
                        }

                        // Unknown Samples List
                        if (unknownSamples.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                unknownSamples.forEachIndexed { index, sample ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = BackgroundLight,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Surface(
                                                        color = Color(0xFFE65100).copy(alpha = 0.15f),
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "Unknown #${index + 1}",
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFFE65100)
                                                        )
                                                    }
                                                    Text(
                                                        text = "Input Y = ${CalibrationViewModel.formatNumber(sample.responseY, 4)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TextDark.copy(alpha = 0.8f)
                                                    )
                                                }

                                                val calculatedX = sample.calculatedX
                                                if (calculatedX != null) {
                                                    Text(
                                                        text = "Conc. X = ${CalibrationViewModel.formatNumber(calculatedX, 4)}",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = PrimaryPurple
                                                    )
                                                } else {
                                                    Text(
                                                        text = "Awaiting >= 2 standard points",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }

                                            IconButton(
                                                onClick = { viewModel.removeUnknownSample(sample.id) },
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .testTag("delete_unknown_${sample.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete unknown sample",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTheorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showTheorySheet = false }
        ) {
            LazyColumn(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        text = "The Science Behind It",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                item {
                    Text(
                        text = "Principle",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "A calibration curve (or standard curve) is a method used in analytical chemistry to determine the concentration of an unknown sample by comparing it to a set of standard samples of known concentration. It often relies on principles like the Beer-Lambert Law (Absorbance ∝ Concentration), assuming a linear relationship within a specific dynamic range.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                item {
                    Text(
                        text = "Formulas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = """Linear Regression (Method of Least Squares):
y = mx + b

Where:
• y = Instrument response (e.g., Absorbance)
• x = Concentration of the analyte
• m = Slope (Sensitivity)
• b = y-intercept (Blank response)

Beer-Lambert Law:
A = εbc

Where A is absorbance, ε is molar absorptivity, b is path length, and c is concentration.""",
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    )
                }
                item {
                    Text(
                        text = "Practical Lab Tip",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Always blank your instrument and ensure your unknown samples fall within the linear dynamic range of your standard curve. Extrapolating beyond the highest standard often leads to inaccurate results due to detector saturation or chemical deviations.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                item { Spacer(modifier = Modifier.height(32.dp)) }
            }
        }
    }
}
