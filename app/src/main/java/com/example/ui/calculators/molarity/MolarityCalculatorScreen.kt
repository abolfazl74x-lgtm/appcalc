package com.example.ui.calculators.molarity

import androidx.compose.material.icons.outlined.Info
import com.example.ui.components.*
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.dashboard.LocalDashboardViewModel
import com.example.ui.theme.OutlineColor
import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import com.example.ui.components.ShareAction

import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MolarityCalculatorScreen(
    viewModel: MolarityViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    
    val dashboardViewModel = LocalDashboardViewModel.current
    val favorites by dashboardViewModel.favorites.collectAsStateWithLifecycle()
    val isFavorite = favorites.contains("molarity")
    
        var showTheorySheet by remember { mutableStateOf(false) }

    if (showTheorySheet) {
        @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { showTheorySheet = false }) {
            MolarityTheoryContent()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Molarity Calculator") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val shareText = "Molarity Calculator\n\nMass: ${uiState.mass.text} ${uiState.massUnit.label}\nMolar Mass: ${uiState.mw.text} ${uiState.mwUnit.label}\nVolume: ${uiState.volume.text} ${uiState.volUnit.label}\nConcentration: ${uiState.conc.text} ${uiState.concUnit.label}\nMolarity: ${uiState.molarity.text} ${uiState.molarityUnit.label}"
                    ShareAction(text = shareText)
                    IconButton(onClick = { showTheorySheet = true }) {
                        Icon(androidx.compose.material.icons.Icons.Outlined.Info, contentDescription = "Theory")
                    }

                    IconButton(onClick = { dashboardViewModel.toggleFavorite("molarity") }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) Color(0xFFFFC107) else OutlineColor
                        )
                    }
                    IconButton(onClick = { viewModel.clearAll() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Clear All")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Text(
                        text = "Omni-directional: Enter any known values. Missing fields will auto-calculate instantly (highlighted in bold).",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            item {
                OmniInputRow(
                    label = "Mass",
                    fieldState = uiState.mass,
                    onValueChange = { v -> viewModel.updateInput { it.copy(mass = v) } },
                    selectedUnit = uiState.massUnit,
                    units = MassUnit.values(),
                    onUnitSelected = { u -> viewModel.updateInput { it.copy(massUnit = u) } },
                    unitLabel = { it.label }
                )
            }
            
            item {
                OmniInputRow(
                    label = "Molecular Weight",
                    fieldState = uiState.mw,
                    onValueChange = { v -> viewModel.updateInput { it.copy(mw = v) } },
                    selectedUnit = uiState.mwUnit,
                    units = MwUnit.values(),
                    onUnitSelected = { u -> viewModel.updateInput { it.copy(mwUnit = u) } },
                    unitLabel = { it.label }
                )
            }

            item {
                OmniInputRow(
                    label = "Volume",
                    fieldState = uiState.volume,
                    onValueChange = { v -> viewModel.updateInput { it.copy(volume = v) } },
                    selectedUnit = uiState.volUnit,
                    units = VolUnit.values(),
                    onUnitSelected = { u -> viewModel.updateInput { it.copy(volUnit = u) } },
                    unitLabel = { it.label }
                )
            }

            item {
                OmniInputRow(
                    label = "Concentration (m/v)",
                    fieldState = uiState.conc,
                    onValueChange = { v -> viewModel.updateInput { it.copy(conc = v) } },
                    selectedUnit = uiState.concUnit,
                    units = ConcUnit.values(),
                    onUnitSelected = { u -> viewModel.updateInput { it.copy(concUnit = u) } },
                    unitLabel = { it.label }
                )
            }

            item {
                OmniInputRow(
                    label = "Molarity",
                    fieldState = uiState.molarity,
                    onValueChange = { v -> viewModel.updateInput { it.copy(molarity = v) } },
                    selectedUnit = uiState.molarityUnit,
                    units = MolUnit.values(),
                    onUnitSelected = { u -> viewModel.updateInput { it.copy(molarityUnit = u) } },
                    unitLabel = { it.label }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T : Enum<T>> OmniInputRow(
    label: String,
    fieldState: FieldState,
    onValueChange: (String) -> Unit,
    selectedUnit: T,
    units: Array<T>,
    onUnitSelected: (T) -> Unit,
    unitLabel: (T) -> String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val textColor = if (fieldState.isCalculated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        val textWeight = if (fieldState.isCalculated) FontWeight.Bold else FontWeight.Normal

        OutlinedTextField(
            value = fieldState.text,
            onValueChange = onValueChange,
            label = { Text(label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
            textStyle = LocalTextStyle.current.copy(
                color = textColor,
                fontWeight = textWeight
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = textColor,
                unfocusedTextColor = textColor,
            )
        )

        var expanded by remember { mutableStateOf(false) }

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.weight(0.5f)
        ) {
            OutlinedTextField(
                value = unitLabel(selectedUnit),
                onValueChange = {},
                readOnly = true,
                shape = RoundedCornerShape(12.dp),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier.menuAnchor()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                units.forEach { unit ->
                    DropdownMenuItem(
                        text = { Text(unitLabel(unit)) },
                        onClick = {
                            onUnitSelected(unit)
                            expanded = false
                        }
                    )
                }
            }
        }
    }

}
