package com.example.ui.calculators.buffer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.BufferPhTheoryContent
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BufferCalculatorScreen(
    bufferId: String,
    viewModel: BufferViewModel,
    onBack: () -> Unit,
    onNavigateToPhAdjuster: (isBuffered: Boolean, bufferName: String, pKa: Double, initialPh: Double, bufferMolarity: Double, initialVolumeMl: Double) -> Unit = { _, _, _, _, _, _ -> }
) {
    LaunchedEffect(bufferId) {
        viewModel.setBuffer(bufferId)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prepMethod by viewModel.prepMethod.collectAsStateWithLifecycle()
    val volume by viewModel.volume.collectAsStateWithLifecycle()
    val molarity by viewModel.molarity.collectAsStateWithLifecycle()
    val targetPh by viewModel.targetPh.collectAsStateWithLifecycle()
    val customMwA by viewModel.customMwA.collectAsStateWithLifecycle()
    val customMwB by viewModel.customMwB.collectAsStateWithLifecycle()
    val customPrecursorMw by viewModel.customPrecursorMw.collectAsStateWithLifecycle()
    val titrantMolarity by viewModel.titrantMolarity.collectAsStateWithLifecycle()

    var showTheorySheet by remember { mutableStateOf(false) }

    if (showTheorySheet) {
        ModalBottomSheet(onDismissRequest = { showTheorySheet = false }) {
            BufferPhTheoryContent()
        }
    }

    val screenTitle = when {
        uiState.isComplexBuffer -> uiState.complexDefinition?.name ?: "Complex Buffer"
        uiState.buffer != null -> uiState.buffer?.name ?: "Buffer Preparation Library"
        else -> "Buffer Preparation Library"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = screenTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showTheorySheet = true }) {
                        Icon(Icons.Outlined.Info, contentDescription = "Theory")
                    }
                }
            )
        }
    ) { padding ->
        if (uiState.isComplexBuffer && uiState.complexDefinition != null) {
            val def = uiState.complexDefinition!!
            val complexRes = uiState.complexResult

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Summary Card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ComplexBufferCategoryIcon(
                                iconType = def.iconType,
                                modifier = Modifier.size(48.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = BufferCategorySection.COMPLEX_BIOLOGICAL.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = def.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                // Target Parameters Card (Strictly Final Volume, Target Molarity (M), and Target pH)
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Target Parameters",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = volume,
                                    onValueChange = { viewModel.volume.value = it },
                                    label = { Text("Final Volume (L)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("buffer_volume_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                OutlinedTextField(
                                    value = molarity,
                                    onValueChange = { viewModel.molarity.value = it },
                                    label = { Text("Target Molarity (M)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("buffer_molarity_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }

                            OutlinedTextField(
                                value = targetPh,
                                onValueChange = { viewModel.targetPh.value = it },
                                label = { Text("Target pH") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("buffer_target_ph_input"),
                                shape = RoundedCornerShape(12.dp),
                                supportingText = {
                                    Text(
                                        text = when (def.mode) {
                                            ComplexBufferMode.EMPIRICAL_STOCK_MIX ->
                                                "Dynamic empirical mixing range: ${def.formattedPkaRange} (${def.molarityReferenceLabel})"
                                            ComplexBufferMode.UNIVERSAL_TITRATION ->
                                                "Universal Britton-Robinson range: ${def.formattedPkaRange} (${def.molarityReferenceLabel})"
                                            ComplexBufferMode.CONCENTRATION_SCALING ->
                                                "Standard working pH: ${def.defaultPh} (${def.molarityReferenceLabel})"
                                        }
                                    )
                                }
                            )
                        }
                    }
                }

                // Recipe Checklist Results Card
                if (uiState.isCalculated && complexRes != null) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("buffer_results_card"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Checklist,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "Recipe Checklist",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }

                                    // Dynamic X-Factor Badge (e.g., [ Equivalent to 1X ], [ Equivalent to 10X ])
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("equivalent_x_badge")
                                    ) {
                                        Text(
                                            text = complexRes.equivalentXBadgeText,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = complexRes.checklistHeader,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = def.molarityReferenceLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }

                                // Interactive Component Checklist Items
                                complexRes.components.forEach { component ->
                                    val isChecked = uiState.checkedComponentIds.contains(component.id)
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.toggleChecklistItem(component.id) }
                                            .testTag("checklist_item_${component.id}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = { viewModel.toggleChecklistItem(component.id) }
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(horizontal = 8.dp)
                                            ) {
                                                Text(
                                                    text = component.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = component.roleOrFormula,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (component.secondaryDetailFormatted.isNotEmpty()) {
                                                    Text(
                                                        text = component.secondaryDetailFormatted,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                            Text(
                                                text = component.primaryAmountFormatted,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                // Formatted Lab Recipe Summary Block
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("complex_buffer_recipe_summary_card"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = complexRes.checklistSummaryText,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .padding(14.dp)
                                            .testTag("complex_buffer_recipe_summary_text")
                                    )
                                }

                                if (!uiState.isOptimalRange) {
                                    Text(
                                        text = "Warning: Target pH is outside this buffer's recommended working window (${def.minPh} – ${def.maxPh}).",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    // Navigate to Target pH Adjuster Action Button
                    item {
                        Button(
                            onClick = {
                                val bufferName = def.name
                                val pKa = uiState.activePka
                                val initPh = complexRes.targetPh
                                val bufM = complexRes.targetMolarity.coerceAtLeast(0.005)
                                val volMl = complexRes.volumeLiters * 1000.0
                                onNavigateToPhAdjuster(true, bufferName, pKa, initPh, bufM, volMl)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("adjust_buffer_ph_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                Icons.Default.Science,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Adjust pH of this Buffer ->",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Step-by-Step Laboratory Protocol Card
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("buffer_protocol_card"),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Laboratory Protocol",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                complexRes.protocolSteps.forEach { step ->
                                    Text(
                                        text = step,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Enter valid Final Volume, Target Molarity (M), and Target pH to generate recipe.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else if (uiState.buffer != null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Preparation Method Toggle
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Preparation Method",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("buffer_prep_method_toggle")
                        ) {
                            BufferPrepMethod.entries.forEachIndexed { index, method ->
                                SegmentedButton(
                                    selected = prepMethod == method,
                                    onClick = { viewModel.setPrepMethod(method) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = BufferPrepMethod.entries.size
                                    ),
                                    modifier = Modifier.testTag("prep_method_${method.name.lowercase()}")
                                ) {
                                    Text(
                                        text = method.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Core Parameters
                item {
                    Text(
                        "Target Parameters",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = volume,
                            onValueChange = { viewModel.volume.value = it },
                            label = { Text("Final Volume (L)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("buffer_volume_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = molarity,
                            onValueChange = { viewModel.molarity.value = it },
                            label = { Text("Target Molarity (M)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("buffer_molarity_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = targetPh,
                        onValueChange = { viewModel.targetPh.value = it },
                        label = { Text("Target pH") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("buffer_target_ph_input"),
                        shape = RoundedCornerShape(12.dp),
                        supportingText = {
                            val buffer = uiState.buffer
                            if (buffer != null) {
                                Text(
                                    if (buffer.pKas.size > 1) {
                                        "pKa values: ${buffer.formattedPkas} (using closest pKa = ${String.format(Locale.US, "%.2f", uiState.activePka)})"
                                    } else {
                                        "pKa for this buffer is ${buffer.formattedPkas}"
                                    }
                                )
                            }
                        }
                    )
                }

                // Custom MW / Titrant Override depending on selected Preparation Method
                if (prepMethod == BufferPrepMethod.TWO_COMPONENT) {
                    item {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Text(
                            "Component Molecular Weights (g/mol)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Edit these if using hydrated salts or varying reagents.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = customMwA,
                            onValueChange = { viewModel.customMwA.value = it },
                            label = { Text("${uiState.buffer?.componentA} MW") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = customMwB,
                            onValueChange = { viewModel.customMwB.value = it },
                            label = { Text("${uiState.buffer?.componentB} MW") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                } else {
                    item {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Text(
                            "Precursor & Titrant Parameters",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Select your starting precursor; the required titrant (${uiState.titrantType.ifEmpty { "acid or base" }}) adapts automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    item {
                        var precursorMenuExpanded by remember { mutableStateOf(false) }
                        val selectedOption = uiState.precursorOptions.find {
                            it.form == uiState.selectedPrecursorForm
                        } ?: uiState.precursorOptions.firstOrNull()

                        ExposedDropdownMenuBox(
                            expanded = precursorMenuExpanded,
                            onExpandedChange = { precursorMenuExpanded = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("precursor_selector_dropdown")
                        ) {
                            OutlinedTextField(
                                value = selectedOption?.let { "${it.name} (${it.form.roleLabel})" } ?: uiState.precursorName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Select Starting Precursor") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = precursorMenuExpanded)
                                },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("precursor_selector_field"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            ExposedDropdownMenu(
                                expanded = precursorMenuExpanded,
                                onDismissRequest = { precursorMenuExpanded = false }
                            ) {
                                uiState.precursorOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = option.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${option.form.roleLabel} • MW: ${option.defaultMw} g/mol",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        onClick = {
                                            viewModel.selectPrecursorForm(option.form)
                                            precursorMenuExpanded = false
                                        },
                                        modifier = Modifier.testTag("precursor_option_${option.form.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customPrecursorMw,
                                onValueChange = { viewModel.customPrecursorMw.value = it },
                                label = { Text("${uiState.precursorName} MW") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("precursor_mw_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = titrantMolarity,
                                onValueChange = { viewModel.titrantMolarity.value = it },
                                label = { Text("${uiState.titrantShortName.ifEmpty { "Titrant" }} Conc. (M)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("titrant_molarity_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                // Results Card
                if (uiState.isCalculated) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("buffer_results_card"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(20.dp)
                                    .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (prepMethod == BufferPrepMethod.TWO_COMPONENT) {
                                        "Required Components"
                                    } else {
                                        "Single Precursor + Titrant"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(16.dp))

                                if (prepMethod == BufferPrepMethod.TWO_COMPONENT) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            uiState.buffer!!.componentA,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            "${uiState.massA} g",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 12.dp),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            uiState.buffer!!.componentB,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            "${uiState.massB} g",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = uiState.precursorName,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "${uiState.selectedPrecursorForm.roleLabel} • Total: ${uiState.totalMoles} mol",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                                            )
                                        }
                                        Text(
                                            text = "${uiState.precursorMass} g",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 12.dp),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = uiState.titrantType,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "~${uiState.titrantMoles} mol ([A⁻]/[HA] = ${uiState.acidBaseRatio})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                                            )
                                        }
                                        Text(
                                            text = "~${uiState.titrantVolumeFormatted}",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Navigate to Target pH Adjuster Action Button
                    item {
                        Button(
                            onClick = {
                                val bufferName = uiState.buffer?.name ?: "Buffer"
                                val pKa = uiState.buffer?.defaultPka ?: 7.0
                                val initPh = targetPh.toDoubleOrNull() ?: uiState.buffer?.defaultPka ?: 7.0
                                val bufM = molarity.toDoubleOrNull() ?: 0.1
                                val volL = volume.toDoubleOrNull() ?: 1.0
                                val volMl = volL * 1000.0
                                onNavigateToPhAdjuster(true, bufferName, pKa, initPh, bufM, volMl)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("adjust_buffer_ph_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                Icons.Default.Science,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Adjust pH of this Buffer ->",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Buffer Capacity
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    "Buffer Capacity (β)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))

                                val capacityColor = if (uiState.isOptimalRange) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error

                                Text(
                                    text = uiState.bufferCapacity,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = capacityColor
                                )

                                if (!uiState.isOptimalRange) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Warning: Target pH is outside this specific buffer's optimal range (${uiState.buffer?.minPh} - ${uiState.buffer?.maxPh})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    // Dynamic Laboratory Protocol
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("buffer_protocol_card"),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Laboratory Protocol",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )

                                val volVal = volume.toDoubleOrNull() ?: 1.0
                                val volStr = if (volVal < 1.0) "${volVal * 1000} mL" else "$volVal L"
                                val initVol = if (volVal < 1.0) "${volVal * 800} mL" else "${volVal * 0.8} L"

                                if (prepMethod == BufferPrepMethod.TWO_COMPONENT) {
                                    Text("1. Add roughly $initVol (~80% of final volume) of distilled/deionized water to a beaker.")
                                    Text("2. Weigh out ${uiState.massA} g of ${uiState.buffer!!.componentA} and add to the beaker.")
                                    Text("3. Weigh out ${uiState.massB} g of ${uiState.buffer!!.componentB} and add to the beaker.")
                                    Text("4. Place on a magnetic stirrer and mix until fully dissolved.")
                                    Text("5. Monitor pH with a calibrated pH meter and adjust to exactly $targetPh using concentrated acid or base as necessary.")
                                    Text("6. Transfer to a volumetric flask and top up to the final volume of $volStr with distilled water.")
                                } else {
                                    Text("1. Weigh exactly ${uiState.precursorMass} g of ${uiState.precursorName}.")
                                    Text("2. Dissolve completely in ~80% of the target solvent volume ($initVol).")
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("3. Monitor with a calibrated pH meter. Slowly add ${uiState.titrantType} to adjust the pH to $targetPh.")
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp)
                                                .background(
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = "Theoretical estimate: ~${uiState.titrantMoles} mol of ${uiState.titrantType} required.",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontStyle = FontStyle.Italic,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Text("4. Once pH is stable, transfer to a volumetric flask and top up to the final volume of $volStr.")
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Enter Volume, Molarity, and pH to calculate.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }
}
