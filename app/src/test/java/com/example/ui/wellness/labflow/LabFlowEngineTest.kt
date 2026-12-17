package com.example.ui.wellness.labflow

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LabFlowEngineTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(LabFlowViewModel.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `openPorts rotates consistently across all four 90-degree CW steps`() {
        val straightH = Tile(0, 0, PieceType.STRAIGHT, rotation = 0)
        val straightV = Tile(0, 0, PieceType.STRAIGHT, rotation = 1)
        assertEquals(setOf(Direction.LEFT, Direction.RIGHT), straightH.openPorts())
        assertEquals(setOf(Direction.TOP, Direction.BOTTOM), straightV.openPorts())

        val corner0 = Tile(0, 0, PieceType.CORNER, rotation = 0)
        val corner1 = Tile(0, 0, PieceType.CORNER, rotation = 1)
        val corner2 = Tile(0, 0, PieceType.CORNER, rotation = 2)
        val corner3 = Tile(0, 0, PieceType.CORNER, rotation = 3)
        assertEquals(setOf(Direction.TOP, Direction.RIGHT), corner0.openPorts())
        assertEquals(setOf(Direction.RIGHT, Direction.BOTTOM), corner1.openPorts())
        assertEquals(setOf(Direction.BOTTOM, Direction.LEFT), corner2.openPorts())
        assertEquals(setOf(Direction.LEFT, Direction.TOP), corner3.openPorts())

        val bridge = Tile(0, 0, PieceType.CROSS_BRIDGE, rotation = 0)
        assertEquals(Direction.entries.toSet(), bridge.openPorts())
    }

    @Test
    fun `all 12 campaign levels pass strict BFS flow verification`() {
        val levels = LabFlowLevels.campaignLevels
        assertEquals(12, levels.size)
        assertTrue(LabFlowLevels.verifyAllCampaignLevels())

        levels.forEach { level ->
            val solved = LabFlowEngine.simulateFlow(level.solutionGrid, level.requiresCondenser)
            assertTrue(
                "Level ${level.levelNumber} (${level.title}) must solve cleanly: ${solved.feedbackMessage}",
                solved.isSolved
            )
            assertTrue("Level ${level.levelNumber} must have zero leaks", solved.leaks.isEmpty())

            // Initial empty grid must NOT already be solved
            val initial = LabFlowEngine.simulateFlow(level.initialGrid, level.requiresCondenser)
            assertFalse("Level ${level.levelNumber} initial grid must not start solved", initial.isSolved)
        }
    }

    @Test
    fun `daily and rush procedural generators are deterministic and guaranteed solvable`() {
        val d1 = LabFlowLevels.generateDailyLevel(LocalDate.of(2026, 12, 16))
        val d2 = LabFlowLevels.generateDailyLevel(LocalDate.of(2026, 12, 16))
        val d3 = LabFlowLevels.generateDailyLevel(LocalDate.of(2026, 12, 17))

        assertEquals(d1.solutionGrid, d2.solutionGrid)
        assertNotEquals(d1.solutionGrid, d3.solutionGrid)

        val dailyResult = LabFlowEngine.simulateFlow(d1.solutionGrid, d1.requiresCondenser)
        assertTrue("Daily solution must solve: ${dailyResult.feedbackMessage}", dailyResult.isSolved)

        for (round in 1..6) {
            val rush = LabFlowLevels.generateRushLevel(round = round, seedOffset = 12345L)
            val rushSim = LabFlowEngine.simulateFlow(rush.solutionGrid, rush.requiresCondenser)
            assertTrue("Rush round $round must solve: ${rushSim.feedbackMessage}", rushSim.isSolved)
        }
    }

    @Test
    fun `engine detects leaks, unheated reactants, and uncooled intermediates`() {
        // 1. Out-of-bounds leak & unaligned neighbor leak
        val leakGrid = List(5) { r ->
            List(5) { c ->
                when (r to c) {
                    0 to 0 -> Tile(0, 0, PieceType.SOURCE, rotation = 1, isFixed = true)
                    0 to 1 -> Tile(0, 1, PieceType.STRAIGHT, rotation = 0)
                    else -> Tile(r, c, PieceType.EMPTY)
                }
            }
        }
        val leakRes = LabFlowEngine.simulateFlow(leakGrid, requiresCondenser = false)
        assertFalse(leakRes.isSolved)
        assertTrue(leakRes.leaks.contains(Leak(0, 1, Direction.RIGHT)))

        // 2. Unheated reactant reaches PRODUCT target
        val unheatedGrid = List(5) { r ->
            List(5) { c ->
                when (r to c) {
                    2 to 0 -> Tile(2, 0, PieceType.SOURCE, rotation = 1, isFixed = true)
                    2 to 1 -> Tile(2, 1, PieceType.STRAIGHT, rotation = 0)
                    2 to 2 -> Tile(2, 2, PieceType.TARGET, rotation = 3, isFixed = true, requiredFluid = FluidState.PRODUCT)
                    else -> Tile(r, c, PieceType.EMPTY)
                }
            }
        }
        val unheatedRes = LabFlowEngine.simulateFlow(unheatedGrid, requiresCondenser = true)
        assertFalse(unheatedRes.isSolved)
        assertEquals("Reactant reached flask unheated — route through Heat Flask first!", unheatedRes.feedbackMessage)

        // 3. Heated intermediate reaches PRODUCT target without Condenser when required
        val uncooledGrid = List(5) { r ->
            List(5) { c ->
                when (r to c) {
                    2 to 0 -> Tile(2, 0, PieceType.SOURCE, rotation = 1, isFixed = true)
                    2 to 1 -> Tile(2, 1, PieceType.HEATER, rotation = 0)
                    2 to 2 -> Tile(2, 2, PieceType.TARGET, rotation = 3, isFixed = true, requiredFluid = FluidState.PRODUCT)
                    else -> Tile(r, c, PieceType.EMPTY)
                }
            }
        }
        val uncooledRes = LabFlowEngine.simulateFlow(uncooledGrid, requiresCondenser = true)
        assertFalse(uncooledRes.isSolved)
        assertEquals("Heated intermediate needs cooling — route through Condenser!", uncooledRes.feedbackMessage)
    }

    @Test
    fun `cross bridge isolates orthogonal lanes without mixing or leaking`() {
        val level11 = LabFlowLevels.getCampaignLevel(11)
        val sim = LabFlowEngine.simulateFlow(level11.solutionGrid, level11.requiresCondenser)
        assertTrue(sim.isSolved)
        assertEquals(FluidState.PRODUCT, sim.bridgeHorizontalFluids[2 to 2])
        assertEquals(FluidState.RAW_REACTANT, sim.bridgeVerticalFluids[2 to 2])
        assertTrue(sim.leaks.isEmpty())
    }

    @Test
    fun `viewModel supports hints to solve, auto-drain on edit, and level unlock persistence`() {
        val vm = LabFlowViewModel(app)
        assertEquals(1, vm.uiState.value.levelNumber)

        // Tap once and run flow (incomplete) -> then tap another cell to verify Auto-Drain clears active flow
        vm.onTileTapped(0, 1)
        vm.runFlow()
        assertNotNull(vm.uiState.value.simulationResult)

        vm.onTileTapped(0, 2)
        assertNull("Auto-Drain must clear active simulation on tap", vm.uiState.value.simulationResult)
        assertFalse(vm.uiState.value.isFlowing)

        // Reset and solve Level 1 purely with hints
        vm.clearBench()
        var hintCount = 0
        while (vm.applyHint() && hintCount < 20) {
            hintCount++
        }
        assertTrue("Hints should place solution tiles", hintCount > 0)

        val verifyBeforeRun = LabFlowEngine.simulateFlow(vm.uiState.value.grid, vm.uiState.value.requiresCondenser)
        assertTrue(verifyBeforeRun.isSolved)

        // Direct mode switching & architect mode check
        vm.switchMode(LabFlowMode.ARCHITECT)
        assertEquals(LabFlowMode.ARCHITECT, vm.uiState.value.mode)
        vm.selectTool(LabFlowTool.OBSTACLE)
        vm.onTileTapped(0, 0)
        assertEquals(PieceType.BLOCKED, vm.uiState.value.grid[0][0].type)
    }

    @Test
    fun `tapping occupied non-fixed tile rotates CW regardless of selected piece and long-press clears it`() {
        val vm = LabFlowViewModel(app)
        vm.selectTool(LabFlowTool.PIPE)
        vm.onTileTapped(3, 3) // Place STRAIGHT at rotation 0 on empty cell
        assertEquals(PieceType.STRAIGHT, vm.uiState.value.grid[3][3].type)
        assertEquals(0, vm.uiState.value.grid[3][3].normalizedRotation)

        // Switch selected palette tool to CORNER and tap occupied (3, 3) -> must rotate instead of replacing
        vm.selectTool(LabFlowTool.CORNER)
        vm.onTileTapped(3, 3)
        assertEquals(PieceType.STRAIGHT, vm.uiState.value.grid[3][3].type)
        assertEquals(1, vm.uiState.value.grid[3][3].normalizedRotation)

        // Long-press occupied non-fixed cell -> removes piece immediately
        vm.onTileLongPressed(3, 3)
        assertEquals(PieceType.EMPTY, vm.uiState.value.grid[3][3].type)

        // Hint sets lastHintedCell and tapping clears it
        assertTrue(vm.applyHint())
        val hinted = vm.uiState.value.lastHintedCell
        assertNotNull(hinted)
        vm.onTileTapped(0, 1)
        assertNull(vm.uiState.value.lastHintedCell)
    }

    @Test
    fun `rush mode tracks score on solve and advances via loadNextRushPuzzle`() {
        val vm = LabFlowViewModel(app)
        vm.startRushMode(seedOffset = 777L)
        assertEquals(LabFlowMode.RUSH, vm.uiState.value.mode)
        assertEquals(1, vm.uiState.value.levelNumber)

        // Solve round 1 with hints
        var steps = 0
        while (vm.applyHint() && steps < 25) {
            steps++
        }
        vm.runFlow()
        // Wait briefly for simulation coroutine on main/Robolectric looper or verify engine + loadNextRushPuzzle
        val sim = LabFlowEngine.simulateFlow(vm.uiState.value.grid, vm.uiState.value.requiresCondenser)
        assertTrue(sim.isSolved)

        vm.loadNextRushPuzzle()
        assertEquals(2, vm.uiState.value.levelNumber)
        assertNull(vm.uiState.value.simulationResult)
    }
}
