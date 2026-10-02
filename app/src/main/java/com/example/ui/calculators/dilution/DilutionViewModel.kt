package com.example.ui.calculators.dilution

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class DilutionViewModel : ViewModel() {
    val c1Input = MutableStateFlow("")
    val v1Input = MutableStateFlow("")
    val c2Input = MutableStateFlow("")
    val v2Input = MutableStateFlow("")

    val v1Unit = MutableStateFlow(VolumeUnit.Milliliters)
    val v2Unit = MutableStateFlow(VolumeUnit.Milliliters)

    val result: StateFlow<String> = combine<Any, String>(
        c1Input, v1Input, c2Input, v2Input, v1Unit, v2Unit
    ) { params ->
        val c1 = params[0] as String
        val v1 = params[1] as String
        val c2 = params[2] as String
        val v2 = params[3] as String
        val v1u = params[4] as VolumeUnit
        val v2u = params[5] as VolumeUnit
        calculateDilution(c1, v1, c2, v2, v1u, v2u)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    private fun calculateDilution(
        c1Str: String, v1Str: String, c2Str: String, v2Str: String,
        v1Unit: VolumeUnit, v2Unit: VolumeUnit
    ): String {
        val c1 = c1Str.toDoubleOrNull()
        val v1 = v1Str.toDoubleOrNull()
        val c2 = c2Str.toDoubleOrNull()
        val v2 = v2Str.toDoubleOrNull()

        val emptyCount = listOf(c1, v1, c2, v2).count { it == null }

        if (emptyCount != 1) {
            return "Leave exactly one field empty to calculate"
        }

        return when {
            c1 == null -> {
                val v1Liters = if (v1Unit == VolumeUnit.Milliliters) v1!! / 1000.0 else v1!!
                val v2Liters = if (v2Unit == VolumeUnit.Milliliters) v2!! / 1000.0 else v2!!
                val res = (c2!! * v2Liters) / v1Liters
                String.format("C1 = %.4f M", res)
            }
            v1 == null -> {
                val v2Liters = if (v2Unit == VolumeUnit.Milliliters) v2!! / 1000.0 else v2!!
                val resLiters = (c2!! * v2Liters) / c1!!
                val res = if (v1Unit == VolumeUnit.Milliliters) resLiters * 1000.0 else resLiters
                String.format("V1 = %.4f %s", res, v1Unit.label)
            }
            c2 == null -> {
                val v1Liters = if (v1Unit == VolumeUnit.Milliliters) v1!! / 1000.0 else v1!!
                val v2Liters = if (v2Unit == VolumeUnit.Milliliters) v2!! / 1000.0 else v2!!
                val res = (c1!! * v1Liters) / v2Liters
                String.format("C2 = %.4f M", res)
            }
            v2 == null -> {
                val v1Liters = if (v1Unit == VolumeUnit.Milliliters) v1!! / 1000.0 else v1!!
                val resLiters = (c1!! * v1Liters) / c2!!
                val res = if (v2Unit == VolumeUnit.Milliliters) resLiters * 1000.0 else resLiters
                String.format("V2 = %.4f %s", res, v2Unit.label)
            }
            else -> ""
        }
    }
}

enum class VolumeUnit(val label: String) {
    Milliliters("mL"),
    Liters("L")
}
