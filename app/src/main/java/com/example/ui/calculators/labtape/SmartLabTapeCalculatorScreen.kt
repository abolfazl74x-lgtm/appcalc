package com.example.ui.calculators.labtape

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * SmartLabTapeCalculatorScreen delegates to SmartTapeCalculatorScreen
 * to ensure consistency across routes and avoid black/blank screens.
 */
@Composable
fun SmartLabTapeCalculatorScreen(
    onBack: () -> Unit,
    tapeId: String? = null,
    viewModel: SmartTapeViewModel = viewModel(
        factory = SmartTapeViewModel.Factory(
            LocalContext.current.applicationContext as Application
        )
    )
) {
    SmartTapeCalculatorScreen(
        onBack = onBack,
        tapeId = tapeId,
        viewModel = viewModel
    )
}

/**
 * SmartLabTapeScreen provides the exact composable referenced in specifications.
 */
@Composable
fun SmartLabTapeScreen(
    onBack: () -> Unit,
    tapeId: String? = null,
    viewModel: SmartTapeViewModel = viewModel(
        factory = SmartTapeViewModel.Factory(
            LocalContext.current.applicationContext as Application
        )
    )
) {
    SmartTapeCalculatorScreen(
        onBack = onBack,
        tapeId = tapeId,
        viewModel = viewModel
    )
}
