package com.example.ui.calculators.molarity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class MolarityViewModel : ViewModel() {
    val inputState = MutableStateFlow(MolarityInput())

    fun updateInput(updater: (MolarityInput) -> MolarityInput) {
        inputState.value = updater(inputState.value)
    }

    fun clearAll() {
        inputState.value = MolarityInput()
    }

    val uiState = inputState.map { input ->
        var m = input.mass.toDoubleOrNull()?.times(input.massUnit.multiplier)
        var mw = input.mw.toDoubleOrNull()?.times(input.mwUnit.multiplier)
        var v = input.volume.toDoubleOrNull()?.times(input.volUnit.multiplier)
        var c = input.conc.toDoubleOrNull()?.times(input.concUnit.multiplier)
        var mol = input.molarity.toDoubleOrNull()?.times(input.molarityUnit.multiplier)

        var changed = true
        var iterations = 0
        while (changed && iterations < 5) {
            changed = false
            iterations++

            if (c == null && m != null && v != null && v != 0.0) { c = m / v; changed = true }
            if (m == null && c != null && v != null) { m = c * v; changed = true }
            if (v == null && m != null && c != null && c != 0.0) { v = m / c; changed = true }

            if (c == null && mol != null && mw != null) { c = mol * mw; changed = true }
            if (mol == null && c != null && mw != null && mw != 0.0) { mol = c / mw; changed = true }
            if (mw == null && c != null && mol != null && mol != 0.0) { mw = c / mol; changed = true }
            
            if (m == null && mol != null && v != null && mw != null) { m = mol * v * mw; changed = true }
            if (mol == null && m != null && v != null && v != 0.0 && mw != null && mw != 0.0) { mol = (m / mw) / v; changed = true }
            if (v == null && m != null && mw != null && mw != 0.0 && mol != null && mol != 0.0) { v = (m / mw) / mol; changed = true }
            if (mw == null && m != null && v != null && v != 0.0 && mol != null && mol != 0.0) { mw = m / (mol * v); changed = true }
        }

        fun makeField(raw: String, calcVal: Double?, divider: Double): FieldState {
            return if (raw.isNotEmpty()) {
                FieldState(raw, false)
            } else if (calcVal != null && !calcVal.isNaN() && !calcVal.isInfinite()) {
                FieldState(format(calcVal / divider), true)
            } else {
                FieldState("", false)
            }
        }

        MolarityUiState(
            mass = makeField(input.mass, m, input.massUnit.multiplier),
            massUnit = input.massUnit,
            mw = makeField(input.mw, mw, input.mwUnit.multiplier),
            mwUnit = input.mwUnit,
            volume = makeField(input.volume, v, input.volUnit.multiplier),
            volUnit = input.volUnit,
            conc = makeField(input.conc, c, input.concUnit.multiplier),
            concUnit = input.concUnit,
            molarity = makeField(input.molarity, mol, input.molarityUnit.multiplier),
            molarityUnit = input.molarityUnit
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MolarityUiState())

    private fun format(value: Double): String {
        if (value == 0.0) return "0"
        val abs = kotlin.math.abs(value)
        return if (abs < 1e-4 || abs > 1e6) {
            String.format("%.4e", value)
        } else {
            String.format("%.4f", value).trimEnd('0').trimEnd('.')
        }
    }
}

data class MolarityInput(
    val mass: String = "", val massUnit: MassUnit = MassUnit.g,
    val mw: String = "", val mwUnit: MwUnit = MwUnit.g_mol,
    val volume: String = "", val volUnit: VolUnit = VolUnit.L,
    val conc: String = "", val concUnit: ConcUnit = ConcUnit.g_L,
    val molarity: String = "", val molarityUnit: MolUnit = MolUnit.M
)

data class FieldState(val text: String = "", val isCalculated: Boolean = false)

data class MolarityUiState(
    val mass: FieldState = FieldState(), val massUnit: MassUnit = MassUnit.g,
    val mw: FieldState = FieldState(), val mwUnit: MwUnit = MwUnit.g_mol,
    val volume: FieldState = FieldState(), val volUnit: VolUnit = VolUnit.L,
    val conc: FieldState = FieldState(), val concUnit: ConcUnit = ConcUnit.g_L,
    val molarity: FieldState = FieldState(), val molarityUnit: MolUnit = MolUnit.M
)

enum class MassUnit(val label: String, val multiplier: Double) {
    ug("µg", 1e-6), mg("mg", 1e-3), g("g", 1.0), kg("kg", 1e3)
}
enum class MwUnit(val label: String, val multiplier: Double) {
    g_mol("g/mol", 1.0)
}
enum class VolUnit(val label: String, val multiplier: Double) {
    uL("µL", 1e-6), mL("mL", 1e-3), L("L", 1.0)
}
enum class ConcUnit(val label: String, val multiplier: Double) {
    ug_L("µg/L", 1e-6), mg_L("mg/L", 1e-3), g_L("g/L", 1.0)
}
enum class MolUnit(val label: String, val multiplier: Double) {
    M("M", 1.0), mM("mM", 1e-3), uM("µM", 1e-6), nM("nM", 1e-9), pM("pM", 1e-12)
}
