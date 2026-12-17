package com.example.ui.wellness.labflow

enum class Direction(val dRow: Int, val dCol: Int) {
    TOP(-1, 0),
    RIGHT(0, 1),
    BOTTOM(1, 0),
    LEFT(0, -1);

    fun opposite(): Direction = when (this) {
        TOP -> BOTTOM
        RIGHT -> LEFT
        BOTTOM -> TOP
        LEFT -> RIGHT
    }

    fun rotateCW(steps: Int): Direction {
        val norm = ((steps % 4) + 4) % 4
        val order = entries
        return order[(ordinal + norm) % 4]
    }
}

enum class FluidState(val rank: Int, val displayLabel: String) {
    EMPTY(0, "Empty"),
    RAW_REACTANT(1, "Raw Reactant"),
    HEATED_INTERMEDIATE(2, "Heated Intermediate"),
    PRODUCT(3, "Purified Product")
}

enum class PieceType(
    val displayName: String,
    val basePorts: Set<Direction>
) {
    EMPTY("Empty", emptySet()),
    BLOCKED("Lab Bench Obstacle", emptySet()),
    SOURCE("Feed Flask", setOf(Direction.TOP)),
    TARGET("Target Flask", setOf(Direction.TOP)),
    STRAIGHT("Straight Tube", setOf(Direction.LEFT, Direction.RIGHT)),
    CORNER("90° Elbow", setOf(Direction.TOP, Direction.RIGHT)),
    T_SPLIT("T-Junction", setOf(Direction.LEFT, Direction.RIGHT, Direction.BOTTOM)),
    CROSS_BRIDGE("Overpass Bridge", setOf(Direction.TOP, Direction.RIGHT, Direction.BOTTOM, Direction.LEFT)),
    HEATER("Heat Flask", setOf(Direction.LEFT, Direction.RIGHT)),
    CONDENSER("Liebig Condenser", setOf(Direction.LEFT, Direction.RIGHT))
}

data class Tile(
    val row: Int,
    val col: Int,
    val type: PieceType = PieceType.EMPTY,
    val rotation: Int = 0,
    val isFixed: Boolean = false,
    val requiredFluid: FluidState = FluidState.RAW_REACTANT
) {
    val normalizedRotation: Int
        get() = ((rotation % 4) + 4) % 4
}

/**
 * Single source of truth for tile port orientations.
 * BOTH LabFlowEngine and the Canvas Renderer MUST use this exact function.
 */
fun Tile.openPorts(): Set<Direction> {
    if (type.basePorts.isEmpty()) return emptySet()
    val steps = normalizedRotation
    return type.basePorts.map { it.rotateCW(steps) }.toSet()
}

data class Leak(
    val row: Int,
    val col: Int,
    val direction: Direction
)

data class TargetStatus(
    val row: Int,
    val col: Int,
    val requiredFluid: FluidState,
    val reachedFluid: FluidState,
    val isSatisfied: Boolean
)

data class FlowSimulationResult(
    val cellFluids: List<List<FluidState>>,
    val cellSteps: List<List<Int>>,
    val bridgeHorizontalFluids: Map<Pair<Int, Int>, FluidState>,
    val bridgeVerticalFluids: Map<Pair<Int, Int>, FluidState>,
    val leaks: List<Leak>,
    val targetStatuses: Map<Pair<Int, Int>, TargetStatus>,
    val maxStep: Int,
    val isSolved: Boolean,
    val feedbackMessage: String
)
