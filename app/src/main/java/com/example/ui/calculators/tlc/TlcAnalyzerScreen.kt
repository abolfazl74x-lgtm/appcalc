package com.example.ui.calculators.tlc

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Top-level host Composable for the TLC Analyzer feature, coordinating navigation across:
 * - **Screen 1**: [TlcProfilesScreen] ("TLC Reaction Profiles" landing list)
 * - **Screen 2**: [TlcProfileDetailScreen] ("Reaction Profile Detail" with overall progress, polarity ranking, and chronological TLC plates)
 * - **Screen 3**: [TlcPlateAnalyzerScreen] ("Interactive TLC Plate Analyzer & Editor" with draggable baseline/solvent front, spot markers, and live Rf/polarity/conversion analysis)
 */
@Composable
fun TlcAnalyzerScreen(
    viewModel: TlcAnalyzerViewModel,
    onBack: () -> Unit
) {
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val activePlateId by viewModel.activePlateId.collectAsStateWithLifecycle()

    when {
        activeProfile == null -> {
            TlcProfilesScreen(
                viewModel = viewModel,
                onBack = onBack,
                onSelectProfile = { profile ->
                    viewModel.selectProfile(profile.id)
                }
            )
        }

        activePlateId != null -> {
            TlcPlateAnalyzerScreen(
                viewModel = viewModel,
                onBack = {
                    viewModel.closePlateEditor()
                }
            )
        }

        else -> {
            TlcProfileDetailScreen(
                viewModel = viewModel,
                onBack = {
                    viewModel.selectProfile(profileId = null)
                },
                onOpenPlateEditor = { plateId ->
                    viewModel.openPlateInEditor(plateId)
                }
            )
        }
    }
}
