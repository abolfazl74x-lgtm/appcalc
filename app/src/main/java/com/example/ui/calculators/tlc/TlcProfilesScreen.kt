package com.example.ui.calculators.tlc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.BackgroundLight
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.TextDark

/**
 * Screen 1 of the TLC Analyzer: "TLC Reaction Profiles" list screen.
 *
 * Mirrors the Material 3 layout, styling, search bar, profile cards, and purple Extended FAB
 * of the "pH Strip Profiles" screen (`PhStripScreen.kt`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TlcProfilesScreen(
    viewModel: TlcAnalyzerViewModel,
    onBack: () -> Unit,
    onSelectProfile: (TlcReactionProfile) -> Unit = { viewModel.selectProfile(it) }
) {
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filteredProfiles by viewModel.filteredProfileSummaries.collectAsStateWithLifecycle()

    var showInfoGuideDialog by remember { mutableStateOf(false) }
    var showCreateOrEditDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<TlcReactionProfile?>(null) }
    var profilePendingDelete by remember { mutableStateOf<TlcReactionProfile?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "TLC Reaction Profiles",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("tlc_profiles_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showInfoGuideDialog = true },
                        modifier = Modifier.testTag("tlc_profiles_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "TLC Guide & Theory"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingProfile = null
                    showCreateOrEditDialog = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("+ New Reaction Profile", fontWeight = FontWeight.Bold) },
                containerColor = PrimaryPurple,
                contentColor = Color.White,
                modifier = Modifier.testTag("new_reaction_profile_fab")
            )
        },
        containerColor = BackgroundLight
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = {
                    Text("Search reaction profiles or solvent systems...")
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tlc_profiles_search_bar")
            )

            if (filteredProfiles.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Science,
                            contentDescription = null,
                            tint = PrimaryPurple.copy(alpha = 0.6f),
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = if (searchQuery.isBlank()) {
                                "No TLC reaction profiles yet"
                            } else {
                                "No matching TLC reaction profiles"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = "Create a reaction profile to track chronological TLC plates, calculate Rf values, rank species polarity, and monitor reaction completion.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                editingProfile = null
                                showCreateOrEditDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple)
                        ) {
                            Text("+ New Reaction Profile")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("tlc_profiles_list"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(filteredProfiles, key = { it.profile.id }) { summary ->
                        TlcReactionProfileCard(
                            summary = summary,
                            onSelect = { onSelectProfile(summary.profile) },
                            onEdit = {
                                editingProfile = summary.profile
                                showCreateOrEditDialog = true
                            },
                            onRequestDelete = {
                                profilePendingDelete = summary.profile
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCreateOrEditDialog) {
        TlcReactionProfileEditorDialog(
            initialProfile = editingProfile,
            onDismiss = {
                showCreateOrEditDialog = false
                editingProfile = null
            },
            onSave = { reactionName, solventSystem, stationaryPhase, notes ->
                val existing = editingProfile
                if (existing == null) {
                    viewModel.createReactionProfile(
                        reactionName = reactionName,
                        solventSystem = solventSystem,
                        stationaryPhase = stationaryPhase,
                        notes = notes,
                        selectAfterCreate = true,
                        onCreated = { created ->
                            onSelectProfile(created)
                        }
                    )
                } else {
                    viewModel.updateReactionProfile(
                        profileId = existing.id,
                        reactionName = reactionName,
                        solventSystem = solventSystem,
                        stationaryPhase = stationaryPhase,
                        notes = notes
                    )
                }
                showCreateOrEditDialog = false
                editingProfile = null
            }
        )
    }

    val targetDelete = profilePendingDelete
    if (targetDelete != null) {
        AlertDialog(
            onDismissRequest = { profilePendingDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = "Delete Warning",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Delete Reaction Profile?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete \"${targetDelete.reactionName}\"? All saved TLC plates, spot annotations, and plate images for this reaction will be permanently removed.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteReactionProfile(targetDelete.id)
                        profilePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_tlc_profile_button")
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { profilePendingDelete = null },
                    modifier = Modifier.testTag("cancel_delete_tlc_profile_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showInfoGuideDialog) {
        TlcTheoryGuideDialog(
            onDismiss = { showInfoGuideDialog = false }
        )
    }
}

@Composable
private fun TlcReactionProfileCard(
    summary: TlcProfileCardSummary,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val profile = summary.profile
    val isNormalPhase = profile.stationaryPhase == TlcStationaryPhase.NORMAL_PHASE_SILICA

    val (statusBgColor, statusTextColor) = when {
        summary.plateCount == 0 -> Color(0xFFF1F5F9) to Color(0xFF475569)
        summary.latestProgressPercent != null && summary.latestProgressPercent >= 100 ->
            Color(0xFFDCFCE7) to Color(0xFF15803D)
        summary.latestProgressPercent != null && summary.latestProgressPercent > 0 ->
            Color(0xFFFEF3C7) to Color(0xFFB45309)
        else ->
            Color(0xFFE0E7FF) to Color(0xFF4338CA)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .testTag("tlc_profile_card_${profile.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = profile.reactionName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Text(
                        text = "Solvent: ${profile.solventSystem}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (profile.notes.isNotBlank()) {
                        Text(
                            text = profile.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("edit_tlc_profile_${profile.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Reaction Profile",
                            tint = PrimaryPurple,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onRequestDelete,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("delete_tlc_profile_${profile.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete Reaction Profile",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Badges row: Stationary Phase badge, Saved TLC plates count, and Latest Progress status chip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Stationary phase badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isNormalPhase) {
                        PrimaryPurple.copy(alpha = 0.12f)
                    } else {
                        Color(0xFFE0F2FE)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = if (isNormalPhase) PrimaryPurple else Color(0xFF0369A1),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = profile.stationaryPhase.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isNormalPhase) PrimaryPurple else Color(0xFF0369A1)
                        )
                    }
                }

                // Saved TLC plates count badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BackgroundLight
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timeline,
                            contentDescription = null,
                            tint = TextDark,
                            modifier = Modifier.size(13.dp)
                        )
                        val platesLabel = if (summary.plateCount == 1) {
                            "1 TLC plate"
                        } else {
                            "${summary.plateCount} TLC plates"
                        }
                        Text(
                            text = platesLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextDark
                        )
                    }
                }

                // Latest progress status chip (e.g., "In Progress • 64%" / "Complete • 100%")
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusBgColor
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusTextColor)
                        )
                        Text(
                            text = summary.formattedProgressBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusTextColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TlcReactionProfileEditorDialog(
    initialProfile: TlcReactionProfile?,
    onDismiss: () -> Unit,
    onSave: (
        reactionName: String,
        solventSystem: String,
        stationaryPhase: TlcStationaryPhase,
        notes: String
    ) -> Unit
) {
    var reactionName by remember(initialProfile) {
        mutableStateOf(initialProfile?.reactionName.orEmpty())
    }
    var solventSystem by remember(initialProfile) {
        mutableStateOf(initialProfile?.solventSystem ?: "Hexane:EtOAc 7:3")
    }
    var stationaryPhase by remember(initialProfile) {
        mutableStateOf(initialProfile?.stationaryPhase ?: TlcStationaryPhase.NORMAL_PHASE_SILICA)
    }
    var notes by remember(initialProfile) {
        mutableStateOf(initialProfile?.notes.orEmpty())
    }

    val isEditing = initialProfile != null
    val solventPresets = remember {
        listOf(
            "Hexane:EtOAc 7:3",
            "Hexane:EtOAc 8:2",
            "Hexane:EtOAc 1:1",
            "DCM:MeOH 95:5",
            "MeCN:H₂O 6:4"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "Edit Reaction Profile" else "New Reaction Profile",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = reactionName,
                    onValueChange = { reactionName = it },
                    label = { Text("Reaction Name") },
                    placeholder = { Text("e.g., Suzuki Coupling of 4-Bromoanisole") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tlc_profile_name_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = solventSystem,
                        onValueChange = { solventSystem = it },
                        label = { Text("Solvent System (Eluent)") },
                        placeholder = { Text("e.g., Hexane:EtOAc 7:3") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tlc_profile_solvent_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        solventPresets.forEach { preset ->
                            SuggestionChip(
                                onClick = { solventSystem = preset },
                                label = {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Stationary Phase",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    TlcStationaryPhase.entries.forEach { phase ->
                        val isSelected = stationaryPhase == phase
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                PrimaryPurple.copy(alpha = 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 0.5.dp,
                                color = if (isSelected) PrimaryPurple else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { stationaryPhase = phase }
                                .testTag("stationary_phase_${phase.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { stationaryPhase = phase },
                                    colors = RadioButtonDefaults.colors(selectedColor = PrimaryPurple)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = phase.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) PrimaryPurple else TextDark
                                    )
                                    Text(
                                        text = phase.polarityRuleDescription,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Reaction Notes (Optional)") },
                    placeholder = { Text("Catalyst, temperature, stain or UV wavelength...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tlc_profile_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        reactionName,
                        solventSystem,
                        stationaryPhase,
                        notes
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                modifier = Modifier.testTag("save_tlc_profile_button")
            ) {
                Text(
                    text = if (isEditing) "Save Changes" else "Create & Open",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun TlcTheoryGuideDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Science,
                contentDescription = null,
                tint = PrimaryPurple
            )
        },
        title = {
            Text(
                text = "TLC Analyzer Guide",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GuideSectionCard(
                    title = "1. Retention Factor (Rf)",
                    formula = "Rf = (BaselineY − SpotY) / (BaselineY − SolventFrontY)",
                    description = "The Retention Factor (Rf) is the ratio of the distance traveled by a compound spot from the spotting baseline to the total distance traveled by the solvent front. Rf always ranges from 0.00 to 1.00."
                )

                GuideSectionCard(
                    title = "2. Baseline & Solvent Front Alignment",
                    formula = "Solvent Front (top) < Spot < Baseline (bottom)",
                    description = "Drag the horizontal Baseline guide to the pencil spotting line near the bottom of your TLC plate, and the Solvent Front guide to the top wetting edge before marking spots."
                )

                GuideSectionCard(
                    title = "3. Normal vs. Reverse Phase Polarity",
                    formula = "Silica (Normal): Lower Rf = More Polar\nC18 (Reverse): Higher Rf = More Polar",
                    description = "On Normal-Phase Silica (SiO₂), polar compounds hydrogen-bond strongly with surface silanol (–SiOH) groups and travel slower (lower Rf). On Reverse-Phase C18, polar compounds elute faster with polar mobile phases (higher Rf)."
                )

                GuideSectionCard(
                    title = "4. Calibrated Conversion & 3-Tier Tracking",
                    formula = "Tier 1 (Ref-Calibrated): 1 − [I(SM_mix) / I(SM_ref)]\nTier 2 (t=0 Baseline): 1 − [I(SM_t) / I(SM_t0)]\nTier 3 (Approx. Ratio): I(Prod) / [I(Prod) + I(SM)]",
                    description = "Spotting a Reactant Ref lane on the same TLC plate using the same capillary volume enables calibrated conversion tracking (Tier 1) by comparing integrated spot density (darkness × area) directly against the unconsumed reference. If no reference lane is present, the engine compares against your earliest (t=0) plate or falls back to the Product/SM optical ratio."
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple)
            ) {
                Text("Got It", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun GuideSectionCard(
    title: String,
    formula: String,
    description: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = BackgroundLight,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = PrimaryPurple
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = PrimaryPurple.copy(alpha = 0.08f)
            ) {
                Text(
                    text = formula,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = TextDark,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
