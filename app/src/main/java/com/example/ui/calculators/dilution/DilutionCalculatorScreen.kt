package com.example.ui.calculators.dilution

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import com.example.ui.components.ShareAction

import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.calculators.speciesconcentration.SpeciesConcentrationContent
import com.example.ui.calculators.speciesconcentration.SpeciesConcentrationViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DilutionCalculatorScreen(
    viewModel: DilutionViewModel,
    onBack: () -> Unit
) {
    val c1Input by viewModel.c1Input.collectAsStateWithLifecycle()
    val v1Input by viewModel.v1Input.collectAsStateWithLifecycle()
    val c2Input by viewModel.c2Input.collectAsStateWithLifecycle()
    val v2Input by viewModel.v2Input.collectAsStateWithLifecycle()
    val v1Unit by viewModel.v1Unit.collectAsStateWithLifecycle()
    val v2Unit by viewModel.v2Unit.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()

    
    val dashboardViewModel = LocalDashboardViewModel.current
    val favorites by dashboardViewModel.favorites.collectAsStateWithLifecycle()
    val isFavorite = favorites.contains("solution_dilution")
    
    var showTheorySheet by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    val speciesViewModel: SpeciesConcentrationViewModel = viewModel()

    if (showTheorySheet) {
        @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { showTheorySheet = false }) {
            SolutionDilutionTheoryContent()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (selectedTab == 0) "Dilution (C1V1 = C2V2)" else "Species Concentration") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (selectedTab == 0) {
                        val shareText = "Dilution (C1V1 = C2V2)\n\nInitial Concentration (C1): ${c1Input} M\nInitial Volume (V1): ${v1Input} ${v1Unit.label}\nFinal Concentration (C2): ${c2Input} M\nFinal Volume (V2): ${v2Input} ${v2Unit.label}\n\nResult: ${result}"
                        ShareAction(text = shareText)
                        IconButton(onClick = { showTheorySheet = true }) {
                            Icon(androidx.compose.material.icons.Icons.Outlined.Info, contentDescription = "Theory")
                        }
                    } else {
                        ShareAction(text = speciesViewModel.getPreparationProtocol())
                    }

                    IconButton(onClick = { dashboardViewModel.toggleFavorite("solution_dilution") }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) Color(0xFFFFC107) else OutlineColor
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Standard (C1V1)") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Species Concentration (Formula)") }
                )
            }

            if (selectedTab == 1) {
                SpeciesConcentrationContent(
                    viewModel = speciesViewModel,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
            Text(
                "Leave exactly one field empty to calculate its value.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = c1Input,
                onValueChange = { viewModel.c1Input.value = it },
                label = { Text("Initial Concentration (C1) in M") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            InputRow(
                label = "Initial Volume (V1)",
                value = v1Input,
                onValueChange = { viewModel.v1Input.value = it },
                selectedUnit = v1Unit.label,
                units = VolumeUnit.values().map { it.label },
                onUnitSelected = { label ->
                    viewModel.v1Unit.value = VolumeUnit.values().first { it.label == label }
                }
            )

            OutlinedTextField(
                value = c2Input,
                onValueChange = { viewModel.c2Input.value = it },
                label = { Text("Final Concentration (C2) in M") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            InputRow(
                label = "Final Volume (V2)",
                value = v2Input,
                onValueChange = { viewModel.v2Input.value = it },
                selectedUnit = v2Unit.label,
                units = VolumeUnit.values().map { it.label },
                onUnitSelected = { label ->
                    viewModel.v2Unit.value = VolumeUnit.values().first { it.label == label }
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = androidx.compose.ui.graphics.Color.White
                )
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Result",
                        style = MaterialTheme.typography.labelSmall,
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = result.ifEmpty { "..." },
                        style = MaterialTheme.typography.headlineLarge,
                        color = androidx.compose.ui.graphics.Color.White
                    )
                }
            }
        }
    }
}
}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InputRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    selectedUnit: String,
    units: List<String>,
    onUnitSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )
        
        var expanded by remember { mutableStateOf(false) }
        
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.weight(0.5f)
        ) {
            OutlinedTextField(
                value = selectedUnit,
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
                        text = { Text(unit) },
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
