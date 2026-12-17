package com.example.ui.wellness.labflow

/**
 * Deterministic BFS fluid flow simulation engine for LabFlow.
 *
 * Enforces mutual port connections (`dir in A.openPorts()` and `dir.opposite() in B.openPorts()`),
 * non-mixing independent lanes for `CROSS_BRIDGE` (`LEFT<->RIGHT` vs `TOP<->BOTTOM`),
 * strict leak detection, chemical transformations (`HEATER`, `CONDENSER`), and clear chemistry feedback.
 */
object LabFlowEngine {

    private enum class FlowLane {
        MAIN,
        BRIDGE_HORIZONTAL,
        BRIDGE_VERTICAL
    }

    private data class FlowNode(
        val row: Int,
        val col: Int,
        val lane: FlowLane,
        val fluid: FluidState,
        val step: Int,
        val incomingDir: Direction? = null
    )

    fun simulateFlow(
        grid: List<List<Tile>>,
        requiresCondenser: Boolean = grid.flatten().any { it.type == PieceType.CONDENSER }
    ): FlowSimulationResult {
        val rows = grid.size
        val cols = grid.firstOrNull()?.size ?: 0
        if (rows == 0 || cols == 0) {
            return FlowSimulationResult(
                cellFluids = emptyList(),
                cellSteps = emptyList(),
                bridgeHorizontalFluids = emptyMap(),
                bridgeVerticalFluids = emptyMap(),
                leaks = emptyList(),
                targetStatuses = emptyMap(),
                maxStep = 0,
                isSolved = false,
                feedbackMessage = "Bench grid is empty."
            )
        }

        val cellFluids = MutableList(rows) { MutableList(cols) { FluidState.EMPTY } }
        val cellSteps = MutableList(rows) { MutableList(cols) { -1 } }
        val bridgeHFluids = mutableMapOf<Pair<Int, Int>, FluidState>()
        val bridgeVFluids = mutableMapOf<Pair<Int, Int>, FluidState>()
        val leaks = LinkedHashSet<Leak>()
        val bestLaneFluid = mutableMapOf<Triple<Int, Int, FlowLane>, FluidState>()
        val queue = ArrayDeque<FlowNode>()

        var hasSource = false
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val tile = grid[r][c]
                if (tile.type == PieceType.SOURCE) {
                    hasSource = true
                    val startFluid = FluidState.RAW_REACTANT
                    cellFluids[r][c] = startFluid
                    cellSteps[r][c] = 0
                    bestLaneFluid[Triple(r, c, FlowLane.MAIN)] = startFluid
                    queue.addLast(FlowNode(r, c, FlowLane.MAIN, startFluid, 0, incomingDir = null))
                }
            }
        }

        var maxStep = 0

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val tile = grid[current.row][current.col]
            if (current.step > maxStep) {
                maxStep = current.step
            }

            // TARGET flasks accept flow and do not emit downstream
            if (tile.type == PieceType.TARGET) {
                continue
            }

            val activePorts = when {
                tile.type == PieceType.CROSS_BRIDGE && current.lane == FlowLane.BRIDGE_HORIZONTAL ->
                    setOf(Direction.LEFT, Direction.RIGHT)
                tile.type == PieceType.CROSS_BRIDGE && current.lane == FlowLane.BRIDGE_VERTICAL ->
                    setOf(Direction.TOP, Direction.BOTTOM)
                else -> tile.openPorts()
            }

            for (dir in activePorts) {
                if (dir == current.incomingDir) continue

                val nr = current.row + dir.dRow
                val nc = current.col + dir.dCol
                if (nr !in 0 until rows || nc !in 0 until cols) {
                    leaks.add(Leak(current.row, current.col, dir))
                    continue
                }

                val neighbor = grid[nr][nc]
                val incomingPort = dir.opposite()
                if (incomingPort !in neighbor.openPorts()) {
                    leaks.add(Leak(current.row, current.col, dir))
                    continue
                }

                val nextLane = when (neighbor.type) {
                    PieceType.CROSS_BRIDGE -> {
                        if (incomingPort == Direction.LEFT || incomingPort == Direction.RIGHT) {
                            FlowLane.BRIDGE_HORIZONTAL
                        } else {
                            FlowLane.BRIDGE_VERTICAL
                        }
                    }
                    else -> FlowLane.MAIN
                }

                val transformedFluid = transformFluidForTile(
                    incomingFluid = current.fluid,
                    tileType = neighbor.type,
                    requiresCondenser = requiresCondenser
                )

                val laneKey = Triple(nr, nc, nextLane)
                val previousLaneFluid = bestLaneFluid[laneKey] ?: FluidState.EMPTY
                if (transformedFluid.rank > previousLaneFluid.rank) {
                    bestLaneFluid[laneKey] = transformedFluid
                    val nextStep = current.step + 1
                    if (cellSteps[nr][nc] == -1 || nextStep < cellSteps[nr][nc]) {
                        cellSteps[nr][nc] = nextStep
                    }
                    if (transformedFluid.rank > cellFluids[nr][nc].rank) {
                        cellFluids[nr][nc] = transformedFluid
                    }
                    if (neighbor.type == PieceType.CROSS_BRIDGE) {
                        val pos = nr to nc
                        if (nextLane == FlowLane.BRIDGE_HORIZONTAL) {
                            bridgeHFluids[pos] = transformedFluid
                        } else if (nextLane == FlowLane.BRIDGE_VERTICAL) {
                            bridgeVFluids[pos] = transformedFluid
                        }
                    }
                    queue.addLast(
                        FlowNode(
                            row = nr,
                            col = nc,
                            lane = nextLane,
                            fluid = transformedFluid,
                            step = nextStep,
                            incomingDir = incomingPort
                        )
                    )
                }
            }
        }

        val targetStatuses = linkedMapOf<Pair<Int, Int>, TargetStatus>()
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val tile = grid[r][c]
                if (tile.type == PieceType.TARGET) {
                    val reached = cellFluids[r][c]
                    val satisfied = reached == tile.requiredFluid
                    targetStatuses[r to c] = TargetStatus(
                        row = r,
                        col = c,
                        requiredFluid = tile.requiredFluid,
                        reachedFluid = reached,
                        isSatisfied = satisfied
                    )
                }
            }
        }

        val hasTargets = targetStatuses.isNotEmpty()
        val allTargetsSatisfied = hasTargets && targetStatuses.values.all { it.isSatisfied }
        val isSolved = hasSource && hasTargets && leaks.isEmpty() && allTargetsSatisfied

        val feedbackMessage = buildFeedbackMessage(
            hasSource = hasSource,
            leaks = leaks.toList(),
            targetStatuses = targetStatuses.values.toList(),
            isSolved = isSolved
        )

        return FlowSimulationResult(
            cellFluids = cellFluids.map { it.toList() },
            cellSteps = cellSteps.map { it.toList() },
            bridgeHorizontalFluids = bridgeHFluids.toMap(),
            bridgeVerticalFluids = bridgeVFluids.toMap(),
            leaks = leaks.toList(),
            targetStatuses = targetStatuses,
            maxStep = maxStep,
            isSolved = isSolved,
            feedbackMessage = feedbackMessage
        )
    }

    private fun transformFluidForTile(
        incomingFluid: FluidState,
        tileType: PieceType,
        requiresCondenser: Boolean
    ): FluidState {
        return when (tileType) {
            PieceType.HEATER -> {
                if (incomingFluid == FluidState.RAW_REACTANT) {
                    if (requiresCondenser) FluidState.HEATED_INTERMEDIATE else FluidState.PRODUCT
                } else {
                    incomingFluid
                }
            }
            PieceType.CONDENSER -> {
                if (incomingFluid == FluidState.HEATED_INTERMEDIATE) {
                    FluidState.PRODUCT
                } else {
                    incomingFluid
                }
            }
            else -> incomingFluid
        }
    }

    private fun buildFeedbackMessage(
        hasSource: Boolean,
        leaks: List<Leak>,
        targetStatuses: List<TargetStatus>,
        isSolved: Boolean
    ): String {
        if (!hasSource) {
            return "Place a Feed Flask (Source) on the bench to begin flow."
        }
        if (targetStatuses.isEmpty()) {
            return "Place at least one Target Flask on the bench."
        }
        if (leaks.isNotEmpty()) {
            val first = leaks.first()
            return "Leak at row ${first.row + 1}, col ${first.col + 1} (${first.direction.name.lowercase()}) — seal open ports!"
        }
        if (isSolved) {
            return "Synthesis complete! Pure yield collected with zero leaks."
        }

        val unheatedTarget = targetStatuses.firstOrNull {
            it.reachedFluid == FluidState.RAW_REACTANT &&
                (it.requiredFluid == FluidState.PRODUCT || it.requiredFluid == FluidState.HEATED_INTERMEDIATE)
        }
        if (unheatedTarget != null) {
            return "Reactant reached flask unheated — route through Heat Flask first!"
        }

        val uncooledTarget = targetStatuses.firstOrNull {
            it.reachedFluid == FluidState.HEATED_INTERMEDIATE && it.requiredFluid == FluidState.PRODUCT
        }
        if (uncooledTarget != null) {
            return "Heated intermediate needs cooling — route through Condenser!"
        }

        val wrongOverprocessedTarget = targetStatuses.firstOrNull {
            it.reachedFluid != FluidState.EMPTY && it.reachedFluid != it.requiredFluid
        }
        if (wrongOverprocessedTarget != null) {
            return "Target expected ${wrongOverprocessedTarget.requiredFluid.displayLabel}, received ${wrongOverprocessedTarget.reachedFluid.displayLabel}."
        }

        return "Flow stopped short — connect tubing to all target flasks."
    }
}
