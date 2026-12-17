package com.example.ui.wellness.labflow

import java.time.LocalDate
import kotlin.math.abs
import kotlin.random.Random

data class LabFlowLevel(
    val levelNumber: Int,
    val title: String,
    val subtitle: String,
    val requiresCondenser: Boolean,
    val parMoves: Int,
    val availablePieces: List<PieceType>,
    val initialGrid: List<List<Tile>>,
    val solutionGrid: List<List<Tile>>
)

object LabFlowLevels {

    const val GRID_SIZE = 5

    val campaignLevels: List<LabFlowLevel> by lazy { buildCampaignLevels() }

    fun getCampaignLevel(levelNumber: Int): LabFlowLevel {
        return campaignLevels.getOrNull(levelNumber - 1) ?: campaignLevels.first()
    }

    fun verifyAllCampaignLevels(): Boolean {
        return campaignLevels.all { level ->
            LabFlowEngine.simulateFlow(level.solutionGrid, level.requiresCondenser).isSolved
        }
    }

    fun generateDailyLevel(date: LocalDate = LocalDate.now()): LabFlowLevel {
        val seed = date.toEpochDay() * 31_337L + 17L
        val requiresCondenser = (date.dayOfMonth % 2 == 0)
        return generateProceduralLevel(
            seed = seed,
            levelNumber = 0,
            title = "Daily Synthesis (${date})",
            subtitle = if (requiresCondenser) "Daily Reflux & Condensation Challenge" else "Daily Thermal Transfer Challenge",
            includeHeater = true,
            requiresCondenser = requiresCondenser,
            obstacleCount = 3,
            minPathLength = 7
        )
    }

    fun generateRushLevel(round: Int, seedOffset: Long = System.nanoTime()): LabFlowLevel {
        val includeHeater = round >= 2
        val requiresCondenser = round >= 4 && (round % 2 == 0)
        val obstacleCount = when {
            round <= 1 -> 2
            round <= 3 -> 3
            else -> 4
        }
        return generateProceduralLevel(
            seed = seedOffset + round * 997L,
            levelNumber = round,
            title = "Rush Round $round",
            subtitle = when {
                requiresCondenser -> "Rapid Heat + Condense"
                includeHeater -> "Rapid Thermal Route"
                else -> "Rapid Glassware Route"
            },
            includeHeater = includeHeater,
            requiresCondenser = requiresCondenser,
            obstacleCount = obstacleCount,
            minPathLength = if (requiresCondenser) 6 else 5
        )
    }

    fun createArchitectStarterGrid(): List<List<Tile>> {
        val grid = MutableList(GRID_SIZE) { r ->
            MutableList(GRID_SIZE) { c ->
                Tile(row = r, col = c, type = PieceType.EMPTY, isFixed = false)
            }
        }
        grid[2][0] = Tile(row = 2, col = 0, type = PieceType.SOURCE, rotation = 1, isFixed = false)
        grid[2][4] = Tile(
            row = 2,
            col = 4,
            type = PieceType.TARGET,
            rotation = 3,
            isFixed = false,
            requiredFluid = FluidState.PRODUCT
        )
        return grid.map { it.toList() }
    }

    private fun buildCampaignLevels(): List<LabFlowLevel> {
        val rawPieces = listOf(PieceType.STRAIGHT, PieceType.CORNER)
        val heatPieces = listOf(PieceType.STRAIGHT, PieceType.CORNER, PieceType.HEATER)
        val distillPieces = listOf(PieceType.STRAIGHT, PieceType.CORNER, PieceType.HEATER, PieceType.CONDENSER)
        val fullPieces = listOf(
            PieceType.STRAIGHT,
            PieceType.CORNER,
            PieceType.T_SPLIT,
            PieceType.CROSS_BRIDGE,
            PieceType.HEATER,
            PieceType.CONDENSER
        )

        val levels = listOf(
            // Level 1: Simple routing (Straight + Corner + Obstacles)
            makeCampaignLevel(
                number = 1,
                title = "First Transfer",
                subtitle = "Route raw solvent cleanly with zero leaks",
                requiresCondenser = false,
                parMoves = 6,
                pieces = rawPieces,
                solutionTiles = listOf(
                    Tile(0, 0, PieceType.SOURCE, rotation = 1, isFixed = true),
                    Tile(0, 1, PieceType.STRAIGHT, rotation = 0),
                    Tile(0, 2, PieceType.CORNER, rotation = 2),
                    Tile(1, 0, PieceType.BLOCKED, isFixed = true),
                    Tile(1, 1, PieceType.BLOCKED, isFixed = true),
                    Tile(1, 2, PieceType.STRAIGHT, rotation = 1),
                    Tile(2, 2, PieceType.CORNER, rotation = 0),
                    Tile(2, 3, PieceType.STRAIGHT, rotation = 0),
                    Tile(2, 4, PieceType.TARGET, rotation = 3, isFixed = true, requiredFluid = FluidState.RAW_REACTANT),
                    Tile(0, 4, PieceType.BLOCKED, isFixed = true)
                )
            ),
            // Level 2: Bench Detour
            makeCampaignLevel(
                number = 2,
                title = "Bench Detour",
                subtitle = "Navigate around reagent bottles on the bench",
                requiresCondenser = false,
                parMoves = 8,
                pieces = rawPieces,
                solutionTiles = listOf(
                    Tile(4, 0, PieceType.SOURCE, rotation = 0, isFixed = true),
                    Tile(3, 0, PieceType.STRAIGHT, rotation = 1),
                    Tile(2, 0, PieceType.CORNER, rotation = 1),
                    Tile(2, 1, PieceType.STRAIGHT, rotation = 0),
                    Tile(2, 2, PieceType.CORNER, rotation = 3),
                    Tile(1, 2, PieceType.CORNER, rotation = 1),
                    Tile(1, 3, PieceType.STRAIGHT, rotation = 0),
                    Tile(1, 4, PieceType.CORNER, rotation = 2),
                    Tile(2, 4, PieceType.TARGET, rotation = 0, isFixed = true, requiredFluid = FluidState.RAW_REACTANT),
                    Tile(3, 2, PieceType.BLOCKED, isFixed = true),
                    Tile(3, 3, PieceType.BLOCKED, isFixed = true),
                    Tile(0, 2, PieceType.BLOCKED, isFixed = true),
                    Tile(4, 2, PieceType.BLOCKED, isFixed = true)
                )
            ),
            // Level 3: S-Bend Manifold
            makeCampaignLevel(
                number = 3,
                title = "S-Bend Manifold",
                subtitle = "Master tight elbow turns across the glassware grid",
                requiresCondenser = false,
                parMoves = 9,
                pieces = rawPieces,
                solutionTiles = listOf(
                    Tile(0, 4, PieceType.SOURCE, rotation = 2, isFixed = true),
                    Tile(1, 4, PieceType.CORNER, rotation = 3),
                    Tile(1, 3, PieceType.STRAIGHT, rotation = 0),
                    Tile(1, 2, PieceType.CORNER, rotation = 1),
                    Tile(2, 2, PieceType.CORNER, rotation = 3),
                    Tile(2, 1, PieceType.STRAIGHT, rotation = 0),
                    Tile(2, 0, PieceType.CORNER, rotation = 1),
                    Tile(3, 0, PieceType.STRAIGHT, rotation = 1),
                    Tile(4, 0, PieceType.CORNER, rotation = 0),
                    Tile(4, 1, PieceType.STRAIGHT, rotation = 0),
                    Tile(4, 2, PieceType.TARGET, rotation = 3, isFixed = true, requiredFluid = FluidState.RAW_REACTANT),
                    Tile(0, 1, PieceType.BLOCKED, isFixed = true),
                    Tile(3, 2, PieceType.BLOCKED, isFixed = true),
                    Tile(3, 3, PieceType.BLOCKED, isFixed = true)
                )
            ),
            // Level 4: Introduce Heat Flask (no condenser required -> Heater makes PRODUCT)
            makeCampaignLevel(
                number = 4,
                title = "Thermal Activation",
                subtitle = "Route reactant through a Heat Flask to activate",
                requiresCondenser = false,
                parMoves = 3,
                pieces = heatPieces,
                solutionTiles = listOf(
                    Tile(2, 0, PieceType.SOURCE, rotation = 1, isFixed = true),
                    Tile(2, 1, PieceType.STRAIGHT, rotation = 0),
                    Tile(2, 2, PieceType.HEATER, rotation = 0),
                    Tile(2, 3, PieceType.STRAIGHT, rotation = 0),
                    Tile(2, 4, PieceType.TARGET, rotation = 3, isFixed = true, requiredFluid = FluidState.PRODUCT),
                    Tile(1, 2, PieceType.BLOCKED, isFixed = true),
                    Tile(3, 2, PieceType.BLOCKED, isFixed = true)
                )
            ),
            // Level 5: Reflux Loop
            makeCampaignLevel(
                number = 5,
                title = "Reflux Loop",
                subtitle = "Heat the stream mid-route around bench obstacles",
                requiresCondenser = false,
                parMoves = 8,
                pieces = heatPieces,
                solutionTiles = listOf(
                    Tile(0, 0, PieceType.SOURCE, rotation = 2, isFixed = true),
                    Tile(1, 0, PieceType.STRAIGHT, rotation = 1),
                    Tile(2, 0, PieceType.CORNER, rotation = 0),
                    Tile(2, 1, PieceType.HEATER, rotation = 0),
                    Tile(2, 2, PieceType.CORNER, rotation = 3),
                    Tile(1, 2, PieceType.CORNER, rotation = 1),
                    Tile(1, 3, PieceType.STRAIGHT, rotation = 0),
                    Tile(1, 4, PieceType.CORNER, rotation = 2),
                    Tile(2, 4, PieceType.STRAIGHT, rotation = 1),
                    Tile(3, 4, PieceType.TARGET, rotation = 0, isFixed = true, requiredFluid = FluidState.PRODUCT),
                    Tile(0, 2, PieceType.BLOCKED, isFixed = true),
                    Tile(3, 1, PieceType.BLOCKED, isFixed = true),
                    Tile(4, 2, PieceType.BLOCKED, isFixed = true)
                )
            ),
            // Level 6: Vertical Heat Rise
            makeCampaignLevel(
                number = 6,
                title = "Vertical Thermal Rise",
                subtitle = "Orient the Heat Flask vertically on an upward run",
                requiresCondenser = false,
                parMoves = 8,
                pieces = heatPieces,
                solutionTiles = listOf(
                    Tile(4, 4, PieceType.SOURCE, rotation = 3, isFixed = true),
                    Tile(4, 3, PieceType.STRAIGHT, rotation = 0),
                    Tile(4, 2, PieceType.CORNER, rotation = 0),
                    Tile(3, 2, PieceType.HEATER, rotation = 1),
                    Tile(2, 2, PieceType.CORNER, rotation = 2),
                    Tile(2, 1, PieceType.CORNER, rotation = 0),
                    Tile(1, 1, PieceType.STRAIGHT, rotation = 1),
                    Tile(0, 1, PieceType.CORNER, rotation = 1),
                    Tile(0, 2, PieceType.STRAIGHT, rotation = 0),
                    Tile(0, 3, PieceType.TARGET, rotation = 3, isFixed = true, requiredFluid = FluidState.PRODUCT),
                    Tile(3, 4, PieceType.BLOCKED, isFixed = true),
                    Tile(1, 3, PieceType.BLOCKED, isFixed = true),
                    Tile(3, 0, PieceType.BLOCKED, isFixed = true)
                )
            ),
            // Level 7: Introduce Condenser (Source -> Heater -> Condenser -> Target)
            makeCampaignLevel(
                number = 7,
                title = "Distillation Train",
                subtitle = "Heat first, then cool through a Liebig Condenser",
                requiresCondenser = true,
                parMoves = 3,
                pieces = distillPieces,
                solutionTiles = listOf(
                    Tile(2, 0, PieceType.SOURCE, rotation = 1, isFixed = true),
                    Tile(2, 1, PieceType.HEATER, rotation = 0),
                    Tile(2, 2, PieceType.STRAIGHT, rotation = 0),
                    Tile(2, 3, PieceType.CONDENSER, rotation = 0),
                    Tile(2, 4, PieceType.TARGET, rotation = 3, isFixed = true, requiredFluid = FluidState.PRODUCT),
                    Tile(0, 2, PieceType.BLOCKED, isFixed = true),
                    Tile(1, 2, PieceType.BLOCKED, isFixed = true),
                    Tile(3, 2, PieceType.BLOCKED, isFixed = true)
                )
            ),
            // Level 8: Cooling Coil
            makeCampaignLevel(
                number = 8,
                title = "Cooling Coil",
                subtitle = "Vaporize downward, then condense into the receiver",
                requiresCondenser = true,
                parMoves = 7,
                pieces = distillPieces,
                solutionTiles = listOf(
                    Tile(0, 1, PieceType.SOURCE, rotation = 2, isFixed = true),
                    Tile(1, 1, PieceType.HEATER, rotation = 1),
                    Tile(2, 1, PieceType.CORNER, rotation = 0),
                    Tile(2, 2, PieceType.STRAIGHT, rotation = 0),
                    Tile(2, 3, PieceType.CORNER, rotation = 2),
                    Tile(3, 3, PieceType.CONDENSER, rotation = 1),
                    Tile(4, 3, PieceType.CORNER, rotation = 3),
                    Tile(4, 2, PieceType.STRAIGHT, rotation = 0),
                    Tile(4, 1, PieceType.TARGET, rotation = 1, isFixed = true, requiredFluid = FluidState.PRODUCT),
                    Tile(1, 3, PieceType.BLOCKED, isFixed = true),
                    Tile(3, 1, PieceType.BLOCKED, isFixed = true),
                    Tile(0, 3, PieceType.BLOCKED, isFixed = true)
                )
            ),
            // Level 9: Fractionating Tower
            makeCampaignLevel(
                number = 9,
                title = "Fractionating Tower",
                subtitle = "Long-path synthesis around glassware obstacles",
                requiresCondenser = true,
                parMoves = 8,
                pieces = distillPieces,
                solutionTiles = listOf(
                    Tile(4, 0, PieceType.SOURCE, rotation = 0, isFixed = true),
                    Tile(3, 0, PieceType.CORNER, rotation = 1),
                    Tile(3, 1, PieceType.HEATER, rotation = 0),
                    Tile(3, 2, PieceType.CORNER, rotation = 3),
                    Tile(2, 2, PieceType.STRAIGHT, rotation = 1),
                    Tile(1, 2, PieceType.CORNER, rotation = 1),
                    Tile(1, 3, PieceType.CONDENSER, rotation = 0),
                    Tile(1, 4, PieceType.CORNER, rotation = 2),
                    Tile(2, 4, PieceType.STRAIGHT, rotation = 1),
                    Tile(3, 4, PieceType.TARGET, rotation = 0, isFixed = true, requiredFluid = FluidState.PRODUCT),
                    Tile(1, 0, PieceType.BLOCKED, isFixed = true),
                    Tile(4, 2, PieceType.BLOCKED, isFixed = true),
                    Tile(2, 0, PieceType.BLOCKED, isFixed = true),
                    Tile(0, 4, PieceType.BLOCKED, isFixed = true)
                )
            ),
            // Level 10: Dual Flask Split (T-Split)
            makeCampaignLevel(
                number = 10,
                title = "Dual Flask Split",
                subtitle = "Split purified product evenly into twin receivers",
                requiresCondenser = true,
                parMoves = 7,
                pieces = fullPieces,
                solutionTiles = listOf(
                    Tile(2, 0, PieceType.SOURCE, rotation = 1, isFixed = true),
                    Tile(2, 1, PieceType.HEATER, rotation = 0),
                    Tile(2, 2, PieceType.CONDENSER, rotation = 0),
                    Tile(2, 3, PieceType.T_SPLIT, rotation = 1),
                    Tile(1, 3, PieceType.CORNER, rotation = 1),
                    Tile(1, 4, PieceType.TARGET, rotation = 3, isFixed = true, requiredFluid = FluidState.PRODUCT),
                    Tile(3, 3, PieceType.CORNER, rotation = 0),
                    Tile(3, 4, PieceType.TARGET, rotation = 3, isFixed = true, requiredFluid = FluidState.PRODUCT),
                    Tile(0, 1, PieceType.BLOCKED, isFixed = true),
                    Tile(4, 1, PieceType.BLOCKED, isFixed = true),
                    Tile(2, 4, PieceType.BLOCKED, isFixed = true)
                )
            ),
            // Level 11: Overpass Synthesis (Cross Bridge with independent streams!)
            makeCampaignLevel(
                number = 11,
                title = "Overpass Synthesis",
                subtitle = "Cross raw & purified streams using an Overpass Bridge",
                requiresCondenser = true,
                parMoves = 10,
                pieces = fullPieces,
                solutionTiles = listOf(
                    Tile(0, 2, PieceType.SOURCE, rotation = 2, isFixed = true),
                    Tile(1, 2, PieceType.T_SPLIT, rotation = 3),
                    Tile(2, 2, PieceType.CROSS_BRIDGE, rotation = 0),
                    Tile(3, 2, PieceType.STRAIGHT, rotation = 1),
                    Tile(4, 2, PieceType.TARGET, rotation = 0, isFixed = true, requiredFluid = FluidState.RAW_REACTANT),
                    Tile(1, 3, PieceType.HEATER, rotation = 0),
                    Tile(1, 4, PieceType.CORNER, rotation = 2),
                    Tile(2, 4, PieceType.CORNER, rotation = 3),
                    Tile(2, 3, PieceType.CONDENSER, rotation = 0),
                    Tile(2, 1, PieceType.STRAIGHT, rotation = 0),
                    Tile(2, 0, PieceType.TARGET, rotation = 1, isFixed = true, requiredFluid = FluidState.PRODUCT),
                    Tile(0, 0, PieceType.BLOCKED, isFixed = true),
                    Tile(4, 4, PieceType.BLOCKED, isFixed = true)
                )
            ),
            // Level 12: Grand Apparatus (Heater + Bridge + Condenser + T-Split + Twin Receivers)
            makeCampaignLevel(
                number = 12,
                title = "Grand Apparatus",
                subtitle = "Master full organic synthesis with multi-stage glassware",
                requiresCondenser = true,
                parMoves = 15,
                pieces = fullPieces,
                solutionTiles = listOf(
                    Tile(4, 2, PieceType.SOURCE, rotation = 0, isFixed = true),
                    Tile(3, 2, PieceType.HEATER, rotation = 1),
                    Tile(2, 2, PieceType.CROSS_BRIDGE, rotation = 0),
                    Tile(1, 2, PieceType.CONDENSER, rotation = 1),
                    Tile(0, 2, PieceType.T_SPLIT, rotation = 0),
                    // Left branch
                    Tile(0, 1, PieceType.STRAIGHT, rotation = 0),
                    Tile(0, 0, PieceType.CORNER, rotation = 1),
                    Tile(1, 0, PieceType.CORNER, rotation = 0),
                    Tile(1, 1, PieceType.TARGET, rotation = 3, isFixed = true, requiredFluid = FluidState.PRODUCT),
                    // Right branch crossing horizontally through (2,2)
                    Tile(0, 3, PieceType.STRAIGHT, rotation = 0),
                    Tile(0, 4, PieceType.CORNER, rotation = 2),
                    Tile(1, 4, PieceType.STRAIGHT, rotation = 1),
                    Tile(2, 4, PieceType.CORNER, rotation = 3),
                    Tile(2, 3, PieceType.STRAIGHT, rotation = 0),
                    Tile(2, 1, PieceType.CORNER, rotation = 1),
                    Tile(3, 1, PieceType.CORNER, rotation = 3),
                    Tile(3, 0, PieceType.TARGET, rotation = 1, isFixed = true, requiredFluid = FluidState.PRODUCT),
                    Tile(4, 0, PieceType.BLOCKED, isFixed = true),
                    Tile(4, 4, PieceType.BLOCKED, isFixed = true)
                )
            )
        )

        levels.forEach { level ->
            val check = LabFlowEngine.simulateFlow(level.solutionGrid, level.requiresCondenser)
            require(check.isSolved) {
                "Campaign level ${level.levelNumber} (${level.title}) failed solution verification: ${check.feedbackMessage}"
            }
        }
        return levels
    }

    private fun makeCampaignLevel(
        number: Int,
        title: String,
        subtitle: String,
        requiresCondenser: Boolean,
        parMoves: Int,
        pieces: List<PieceType>,
        solutionTiles: List<Tile>
    ): LabFlowLevel {
        val solutionGrid = MutableList(GRID_SIZE) { r ->
            MutableList(GRID_SIZE) { c ->
                Tile(row = r, col = c, type = PieceType.EMPTY, isFixed = false)
            }
        }
        for (tile in solutionTiles) {
            solutionGrid[tile.row][tile.col] = tile
        }

        val initialGrid = solutionGrid.map { row ->
            row.map { tile ->
                if (tile.isFixed) tile else Tile(row = tile.row, col = tile.col, type = PieceType.EMPTY, isFixed = false)
            }
        }

        return LabFlowLevel(
            levelNumber = number,
            title = title,
            subtitle = subtitle,
            requiresCondenser = requiresCondenser,
            parMoves = parMoves,
            availablePieces = pieces,
            initialGrid = initialGrid,
            solutionGrid = solutionGrid.map { it.toList() }
        )
    }

    private fun generateProceduralLevel(
        seed: Long,
        levelNumber: Int,
        title: String,
        subtitle: String,
        includeHeater: Boolean,
        requiresCondenser: Boolean,
        obstacleCount: Int,
        minPathLength: Int
    ): LabFlowLevel {
        val rng = Random(seed)
        val requiredStraightCount = when {
            requiresCondenser -> 2
            includeHeater -> 1
            else -> 0
        }

        for (attempt in 0 until 150) {
            val startRow = rng.nextInt(GRID_SIZE)
            val startCol = rng.nextInt(GRID_SIZE)
            val endRow = rng.nextInt(GRID_SIZE)
            val endCol = rng.nextInt(GRID_SIZE)
            val dist = abs(startRow - endRow) + abs(startCol - endCol)
            if (dist < 4) continue

            val path = carveRandomWalk(
                start = startRow to startCol,
                target = endRow to endCol,
                minLength = minPathLength,
                rng = rng
            ) ?: continue

            val straightIndices = mutableListOf<Int>()
            for (i in 1 until path.size - 1) {
                val prev = path[i - 1]
                val curr = path[i]
                val next = path[i + 1]
                val inDir = directionBetween(curr, prev)
                val outDir = directionBetween(curr, next)
                if (inDir.opposite() == outDir) {
                    straightIndices.add(i)
                }
            }
            if (straightIndices.size < requiredStraightCount) continue

            val heaterIndex = if (includeHeater) straightIndices.first() else -1
            val condenserIndex = if (requiresCondenser) straightIndices.last() else -1
            if (requiresCondenser && heaterIndex >= condenserIndex) continue

            val solutionGrid = MutableList(GRID_SIZE) { r ->
                MutableList(GRID_SIZE) { c ->
                    Tile(row = r, col = c, type = PieceType.EMPTY, isFixed = false)
                }
            }

            // Place SOURCE
            val sourceOut = directionBetween(path[0], path[1])
            solutionGrid[path[0].first][path[0].second] = Tile(
                row = path[0].first,
                col = path[0].second,
                type = PieceType.SOURCE,
                rotation = rotationForSinglePort(sourceOut),
                isFixed = true
            )

            // Place TARGET
            val targetIn = directionBetween(path.last(), path[path.size - 2])
            val reqFluid = if (includeHeater) FluidState.PRODUCT else FluidState.RAW_REACTANT
            solutionGrid[path.last().first][path.last().second] = Tile(
                row = path.last().first,
                col = path.last().second,
                type = PieceType.TARGET,
                rotation = rotationForSinglePort(targetIn),
                isFixed = true,
                requiredFluid = reqFluid
            )

            // Place path glassware
            for (i in 1 until path.size - 1) {
                val (r, c) = path[i]
                val dirA = directionBetween(path[i], path[i - 1])
                val dirB = directionBetween(path[i], path[i + 1])
                val pieceType = when (i) {
                    heaterIndex -> PieceType.HEATER
                    condenserIndex -> PieceType.CONDENSER
                    else -> if (dirA.opposite() == dirB) PieceType.STRAIGHT else PieceType.CORNER
                }
                val rot = rotationForTwoPorts(pieceType, dirA, dirB)
                solutionGrid[r][c] = Tile(
                    row = r,
                    col = c,
                    type = pieceType,
                    rotation = rot,
                    isFixed = false
                )
            }

            // Place BLOCKED obstacles off-path
            val pathSet = path.toSet()
            val freeCells = buildList {
                for (r in 0 until GRID_SIZE) {
                    for (c in 0 until GRID_SIZE) {
                        if ((r to c) !in pathSet) add(r to c)
                    }
                }
            }.shuffled(rng)

            freeCells.take(obstacleCount).forEach { (r, c) ->
                solutionGrid[r][c] = Tile(row = r, col = c, type = PieceType.BLOCKED, isFixed = true)
            }

            val sim = LabFlowEngine.simulateFlow(solutionGrid, requiresCondenser)
            if (sim.isSolved) {
                val initialGrid = solutionGrid.map { row ->
                    row.map { tile ->
                        if (tile.isFixed) tile else Tile(row = tile.row, col = tile.col, type = PieceType.EMPTY, isFixed = false)
                    }
                }
                val pieces = buildList {
                    add(PieceType.STRAIGHT)
                    add(PieceType.CORNER)
                    if (includeHeater) add(PieceType.HEATER)
                    if (requiresCondenser) add(PieceType.CONDENSER)
                }
                return LabFlowLevel(
                    levelNumber = levelNumber,
                    title = title,
                    subtitle = subtitle,
                    requiresCondenser = requiresCondenser,
                    parMoves = path.size - 2,
                    availablePieces = pieces,
                    initialGrid = initialGrid,
                    solutionGrid = solutionGrid.map { it.toList() }
                )
            }
        }

        // Deterministic guaranteed fallback (only if random search exhausts 150 tries)
        return getCampaignLevel(if (requiresCondenser) 8 else if (includeHeater) 5 else 2).copy(
            levelNumber = levelNumber,
            title = title,
            subtitle = subtitle
        )
    }

    private fun carveRandomWalk(
        start: Pair<Int, Int>,
        target: Pair<Int, Int>,
        minLength: Int,
        rng: Random
    ): List<Pair<Int, Int>>? {
        val visited = mutableSetOf(start)
        val path = mutableListOf(start)

        fun dfs(curr: Pair<Int, Int>): Boolean {
            if (curr == target) {
                return path.size >= minLength
            }
            if (path.size >= 14) return false

            val neighbors = Direction.entries
                .map { (curr.first + it.dRow) to (curr.second + it.dCol) }
                .filter { (r, c) -> r in 0 until GRID_SIZE && c in 0 until GRID_SIZE && (r to c) !in visited }
                .shuffled(rng)

            for (next in neighbors) {
                visited.add(next)
                path.add(next)
                if (dfs(next)) return true
                path.removeAt(path.lastIndex)
                visited.remove(next)
            }
            return false
        }

        return if (dfs(start)) path.toList() else null
    }

    private fun directionBetween(from: Pair<Int, Int>, to: Pair<Int, Int>): Direction {
        val dr = to.first - from.first
        val dc = to.second - from.second
        return Direction.entries.first { it.dRow == dr && it.dCol == dc }
    }

    private fun rotationForSinglePort(targetDir: Direction): Int {
        // SOURCE and TARGET have base port TOP (ordinal 0)
        return targetDir.ordinal
    }

    private fun rotationForTwoPorts(pieceType: PieceType, dirA: Direction, dirB: Direction): Int {
        val wanted = setOf(dirA, dirB)
        for (rot in 0..3) {
            val ports = pieceType.basePorts.map { it.rotateCW(rot) }.toSet()
            if (ports == wanted) return rot
        }
        return 0
    }
}
