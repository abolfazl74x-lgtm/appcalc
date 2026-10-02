package com.example.ui.calculators.labtape

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.calctape.CalcTapeDao
import com.example.data.calctape.CalcTapeEntity
import com.example.data.calctape.toCalculationStep
import com.example.data.calctape.toTapeStep
import com.example.data.db.DatabaseProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.objecthunter.exp4j.ExpressionBuilder
import net.objecthunter.exp4j.function.Function
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import java.util.UUID

/**
 * Data model representing a single calculation step in the lab tape.
 */
data class TapeStep(
    val id: String = UUID.randomUUID().toString(),
    val variableName: String = "R1",
    val title: String = "",
    val expression: String = "",
    val result: Double? = null,
    val resultFormatted: String = "",
    val unit: String = "none",
    val isValid: Boolean = true,
    val errorMessage: String? = null
)

/**
 * UI State for the Smart Lab Tape Calculator.
 */
data class SmartTapeUiState(
    val currentTapeId: String? = null,
    val sessionTitle: String = "Solution Preparation & Stoichiometry",
    val steps: List<TapeStep> = emptyList(),
    val currentInput: String = "",
    val livePreview: String = "",
    val activeUnit: String = "none",
    val activeStepIndex: Int? = null, // null means drafting new step, non-null means editing existing
    val isKeypadExpanded: Boolean = true,
    val showUnitPicker: Boolean = false,
    val showConstantsPicker: Boolean = false,
    val showExportDialog: Boolean = false,
    val showSavedTapesSheet: Boolean = false,
    val showSaveTapeDialog: Boolean = false,
    val toastMessage: String? = null
)

/**
 * 100% Native Jetpack Compose ViewModel for the Smart Lab Tape Calculator.
 * Evaluates mathematical expressions using exp4j with cascading variables (R1, R2...),
 * laboratory constants, and scientific functions.
 * Also manages independent saving, searching, and archiving of calculator tapes via Room [CalcTapeDao].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SmartTapeViewModel @JvmOverloads constructor(
    application: Application,
    private val calcTapeDao: CalcTapeDao = DatabaseProvider.getDatabase(application).calcTapeDao()
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SmartTapeUiState())
    val uiState: StateFlow<SmartTapeUiState> = _uiState.asStateFlow()

    // --- Saved Tapes Archive Search & Retrieval State ---
    private val _savedTapesSearchQuery = MutableStateFlow("")
    val savedTapesSearchQuery: StateFlow<String> = _savedTapesSearchQuery.asStateFlow()

    val savedTapes: StateFlow<List<CalcTapeEntity>> = _savedTapesSearchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) {
                calcTapeDao.getAllTapes()
            } else {
                calcTapeDao.searchTapes(query.trim())
            }
        }
        .catch { emit(emptyList()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Predefined Scientific Constants
    companion object {
        val CONSTANTS = mapOf(
            "NA" to 6.02214076e23,       // Avogadro's number [mol^-1]
            "R_gas" to 0.082057,         // Ideal gas constant [L·atm/(mol·K)]
            "R_si" to 8.314462,          // Universal gas constant [J/(mol·K)]
            "F_const" to 96485.33,       // Faraday constant [C/mol]
            "h_const" to 6.62607015e-34, // Planck constant [J·s]
            "c_light" to 2.99792458e8,   // Speed of light [m/s]
            "pi" to Math.PI,
            "e" to Math.E
        )

        val UNIT_CATEGORIES = listOf(
            "Mass & Amount of Substance" to listOf("g", "mg", "µg", "kg", "g/mol", "mol", "mmol"),
            "Volume" to listOf("mL", "L", "µL", "cm³"),
            "Concentration & Solution" to listOf("M", "mM", "µM", "N", "ppm", "ppb", "% (w/v)"),
            "Temperature & Pressure" to listOf("°C", "K", "atm", "bar", "kPa", "Pa", "J", "kJ"),
            "Dimensionless & pH" to listOf("none", "%", "pH")
        )

        fun Factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                    return SmartTapeViewModel(application) as T
                }
            }
    }

    init {
        loadDefaultSession()
    }

    private fun loadDefaultSession() {
        val initialSteps = listOf(
            TapeStep(
                variableName = "R1",
                title = "Molar mass of Potassium Permanganate (KMnO4)",
                expression = "39.098 + 54.938 + (4 * 15.999)",
                result = 158.032,
                resultFormatted = formatNumber(158.032),
                unit = "g/mol"
            ),
            TapeStep(
                variableName = "R2",
                title = "Moles required for 500 mL of 0.02 M solution",
                expression = "0.02 * 0.500",
                result = 0.01,
                resultFormatted = formatNumber(0.01),
                unit = "mol"
            ),
            TapeStep(
                variableName = "R3",
                title = "Required mass in grams (R1 * R2)",
                expression = "R1 * R2",
                result = 1.58032,
                resultFormatted = formatNumber(1.58032),
                unit = "g"
            )
        )
        _uiState.update { it.copy(steps = initialSteps) }
        recalculateAllSteps()
    }

    // =========================================================================
    // Saved Tape Operations (Room Database Archive)
    // =========================================================================

    fun searchSavedTapes(query: String) {
        _savedTapesSearchQuery.value = query
    }

    fun openSavedTapes() {
        _uiState.update { it.copy(showSavedTapesSheet = true) }
    }

    fun closeSavedTapes() {
        _uiState.update { it.copy(showSavedTapesSheet = false) }
    }

    fun promptSaveTape() {
        _uiState.update { it.copy(showSaveTapeDialog = true) }
    }

    fun dismissSavePrompt() {
        _uiState.update { it.copy(showSaveTapeDialog = false) }
    }

    fun saveCurrentTape(title: String) {
        val trimmedTitle = title.trim().ifBlank { _uiState.value.sessionTitle }
        val currentSteps = _uiState.value.steps.map { it.toCalculationStep() }
        val tapeId = _uiState.value.currentTapeId ?: UUID.randomUUID().toString()

        viewModelScope.launch(Dispatchers.IO) {
            val tape = CalcTapeEntity(
                id = tapeId,
                title = trimmedTitle,
                timestamp = System.currentTimeMillis(),
                steps = currentSteps
            )
            calcTapeDao.insertTape(tape)
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        sessionTitle = trimmedTitle,
                        currentTapeId = tapeId,
                        showSaveTapeDialog = false,
                        toastMessage = "Calculations saved successfully"
                    )
                }
            }
        }
    }

    fun loadTapeById(tapeId: String) {
        if (tapeId == "new" || tapeId.isBlank()) {
            newSession(notifyUser = false)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val tape = calcTapeDao.getTapeById(tapeId)
            withContext(Dispatchers.Main) {
                if (tape != null) {
                    loadTape(tape)
                } else {
                    newSession(notifyUser = false)
                }
            }
        }
    }

    fun loadTape(tape: CalcTapeEntity) {
        val loadedSteps = tape.steps.map { it.toTapeStep() }
        _uiState.update {
            it.copy(
                sessionTitle = tape.title,
                currentTapeId = tape.id,
                steps = loadedSteps,
                currentInput = "",
                livePreview = "",
                activeStepIndex = null,
                showSavedTapesSheet = false,
                toastMessage = "Session \"${tape.title}\" loaded"
            )
        }
        recalculateAllSteps()
    }

    fun deleteSavedTape(tapeId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            calcTapeDao.deleteTapeById(tapeId)
            withContext(Dispatchers.Main) {
                if (_uiState.value.currentTapeId == tapeId) {
                    _uiState.update { it.copy(currentTapeId = null) }
                }
            }
        }
    }

    // =========================================================================
    // Core Calculator Actions
    // =========================================================================

    fun appendToken(token: String) {
        _uiState.update { state ->
            val newInput = state.currentInput + token
            val preview = evaluateLivePreview(newInput, state.steps)
            state.copy(currentInput = newInput, livePreview = preview)
        }
    }

    fun backspace() {
        _uiState.update { state ->
            if (state.currentInput.isEmpty()) return@update state
            val newInput = state.currentInput.dropLast(1)
            val preview = evaluateLivePreview(newInput, state.steps)
            state.copy(currentInput = newInput, livePreview = preview)
        }
    }

    fun clearInput() {
        _uiState.update { it.copy(currentInput = "", livePreview = "") }
    }

    fun toggleNegate() {
        _uiState.update { state ->
            val current = state.currentInput
            val newInput = when {
                current.isEmpty() -> "-"
                current.startsWith("-") -> current.removePrefix("-")
                else -> "-$current"
            }
            val preview = evaluateLivePreview(newInput, state.steps)
            state.copy(currentInput = newInput, livePreview = preview)
        }
    }

    fun calculate() {
        val state = _uiState.value
        val rawExpr = state.currentInput.trim()
        if (rawExpr.isEmpty()) return

        val editIndex = state.activeStepIndex
        if (editIndex != null && editIndex in state.steps.indices) {
            // Updating an existing step
            val updatedList = state.steps.toMutableList()
            val existing = updatedList[editIndex]
            updatedList[editIndex] = existing.copy(expression = rawExpr)
            _uiState.update {
                it.copy(
                    steps = updatedList,
                    currentInput = "",
                    livePreview = "",
                    activeStepIndex = null,
                    toastMessage = "Step ${existing.variableName} updated"
                )
            }
            recalculateAllSteps()
        } else {
            // Adding a new step
            val nextVarName = "R${state.steps.size + 1}"
            val newStep = TapeStep(
                variableName = nextVarName,
                title = "",
                expression = rawExpr,
                unit = if (state.activeUnit != "none") state.activeUnit else "none"
            )
            val updatedList = state.steps + newStep
            _uiState.update {
                it.copy(
                    steps = updatedList,
                    currentInput = "",
                    livePreview = "",
                    toastMessage = "Step $nextVarName calculated"
                )
            }
            recalculateAllSteps()
        }
    }

    fun selectStepForEditing(index: Int) {
        val state = _uiState.value
        if (index in state.steps.indices) {
            val step = state.steps[index]
            _uiState.update {
                it.copy(
                    activeStepIndex = index,
                    currentInput = step.expression,
                    livePreview = step.resultFormatted,
                    activeUnit = step.unit
                )
            }
        }
    }

    fun cancelEditing() {
        _uiState.update {
            it.copy(activeStepIndex = null, currentInput = "", livePreview = "")
        }
    }

    fun deleteStep(index: Int) {
        val state = _uiState.value
        if (index in state.steps.indices) {
            val removed = state.steps[index]
            val updatedList = state.steps.toMutableList().apply { removeAt(index) }
            _uiState.update {
                it.copy(
                    steps = updatedList,
                    activeStepIndex = null,
                    currentInput = "",
                    livePreview = "",
                    toastMessage = "Step ${removed.variableName} deleted"
                )
            }
            recalculateAllSteps()
        }
    }

    fun updateStepTitle(index: Int, newTitle: String) {
        _uiState.update { state ->
            if (index !in state.steps.indices) return@update state
            val updatedList = state.steps.toMutableList()
            updatedList[index] = updatedList[index].copy(title = newTitle)
            state.copy(steps = updatedList)
        }
    }

    fun updateStepUnit(index: Int, newUnit: String) {
        _uiState.update { state ->
            if (index !in state.steps.indices) return@update state
            val updatedList = state.steps.toMutableList()
            updatedList[index] = updatedList[index].copy(unit = newUnit)
            state.copy(steps = updatedList, activeUnit = newUnit)
        }
    }

    fun setActiveUnit(unit: String) {
        _uiState.update { it.copy(activeUnit = unit, showUnitPicker = false) }
        val editIdx = _uiState.value.activeStepIndex
        if (editIdx != null) {
            updateStepUnit(editIdx, unit)
        }
    }

    fun insertConstant(constKey: String) {
        appendToken(constKey)
        _uiState.update { it.copy(showConstantsPicker = false) }
    }

    fun setSessionTitle(title: String) {
        _uiState.update { it.copy(sessionTitle = title) }
    }

    fun toggleKeypad() {
        _uiState.update { it.copy(isKeypadExpanded = !it.isKeypadExpanded) }
    }

    fun openUnitPicker() {
        _uiState.update { it.copy(showUnitPicker = true) }
    }

    fun closeUnitPicker() {
        _uiState.update { it.copy(showUnitPicker = false) }
    }

    fun openConstantsPicker() {
        _uiState.update { it.copy(showConstantsPicker = true) }
    }

    fun closeConstantsPicker() {
        _uiState.update { it.copy(showConstantsPicker = false) }
    }

    fun openExportDialog() {
        _uiState.update { it.copy(showExportDialog = true) }
    }

    fun closeExportDialog() {
        _uiState.update { it.copy(showExportDialog = false) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun newSession(notifyUser: Boolean = true) {
        _uiState.update {
            it.copy(
                currentTapeId = null,
                sessionTitle = "New Laboratory Session",
                steps = emptyList(),
                currentInput = "",
                livePreview = "",
                activeStepIndex = null,
                toastMessage = if (notifyUser) "New session created" else null
            )
        }
    }

    fun clearAll() {
        _uiState.update {
            it.copy(
                steps = emptyList(),
                currentInput = "",
                livePreview = "",
                activeStepIndex = null,
                toastMessage = "All calculation steps cleared"
            )
        }
    }

    // =========================================================================
    // Math Evaluation Engine using exp4j
    // =========================================================================

    private fun recalculateAllSteps() {
        viewModelScope.launch {
            val steps = _uiState.value.steps
            val cumulativeScope = mutableMapOf<String, Double>()
            cumulativeScope.putAll(CONSTANTS)

            val updatedSteps = steps.mapIndexed { idx, step ->
                val varName = "R${idx + 1}"
                val expr = step.expression.trim()
                if (expr.isEmpty()) {
                    step.copy(
                        variableName = varName,
                        result = null,
                        resultFormatted = "—",
                        isValid = true,
                        errorMessage = null
                    )
                } else {
                    try {
                        val result = evaluateWithScope(expr, cumulativeScope)
                        cumulativeScope[varName] = result
                        cumulativeScope[varName.lowercase(Locale.ROOT)] = result
                        step.copy(
                            variableName = varName,
                            result = result,
                            resultFormatted = formatNumber(result),
                            isValid = true,
                            errorMessage = null
                        )
                    } catch (e: Exception) {
                        step.copy(
                            variableName = varName,
                            result = null,
                            resultFormatted = "Error",
                            isValid = false,
                            errorMessage = e.message
                        )
                    }
                }
            }

            _uiState.update { it.copy(steps = updatedSteps) }
        }
    }

    private fun evaluateLivePreview(input: String, existingSteps: List<TapeStep>): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""

        val cumulativeScope = mutableMapOf<String, Double>()
        cumulativeScope.putAll(CONSTANTS)
        existingSteps.forEachIndexed { idx, s ->
            s.result?.let {
                cumulativeScope["R${idx + 1}"] = it
                cumulativeScope["r${idx + 1}"] = it
            }
        }

        return try {
            val res = evaluateWithScope(trimmed, cumulativeScope)
            "= ${formatNumber(res)}"
        } catch (_: Exception) {
            "..."
        }
    }

    private fun evaluateWithScope(expressionStr: String, scope: Map<String, Double>): Double {
        // Normalize scientific and display characters
        val sanitized = expressionStr
            .replace('×', '*')
            .replace('÷', '/')
            .replace('−', '-')
            .replace("π", "pi")

        // Custom Functions
        val lnFunc = object : Function("ln", 1) {
            override fun apply(vararg args: Double): Double = Math.log(args[0])
        }
        val logFunc = object : Function("log", 1) {
            override fun apply(vararg args: Double): Double = Math.log10(args[0])
        }

        // Identify which variables are actually present in the expression
        val activeVariables = scope.keys.filter { varKey ->
            sanitized.contains(varKey, ignoreCase = false)
        }.toSet()

        val builder = ExpressionBuilder(sanitized)
            .functions(lnFunc, logFunc)

        if (activeVariables.isNotEmpty()) {
            builder.variables(activeVariables)
        }

        val expression = builder.build()

        activeVariables.forEach { key ->
            scope[key]?.let { value ->
                expression.setVariable(key, value)
            }
        }

        return expression.evaluate()
    }

    private fun formatNumber(value: Double): String {
        if (value.isNaN()) return "NaN"
        if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
        if (value == 0.0) return "0"

        val abs = Math.abs(value)
        return if (abs >= 1e9 || abs < 1e-4) {
            String.format(Locale.US, "%.5e", value)
                .replace("e+0", "e")
                .replace("e+", "e")
        } else {
            BigDecimal.valueOf(value)
                .setScale(6, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
        }
    }
}
