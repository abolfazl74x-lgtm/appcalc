package com.example.ui.references

import androidx.compose.runtime.Composable

/**
 * Compatibility wrapper delegating to the rewritten [ScientificReferenceScreen].
 */
@Composable
fun ScientificReferenceCenterScreen(
    onBack: () -> Unit,
    viewModel: ScientificReferenceViewModel? = null
) {
    ScientificReferenceScreen(onBack = onBack)
}
