package com.example.ui.calculators.structure

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot

class Smiles2DLayoutEngineTest {

    private val bondLen = 110f

    private fun dist(a: Atom, b: Atom): Float =
        hypot(a.position.x - b.position.x, a.position.y - b.position.y)

    private fun minPairwiseDistance(atoms: List<Atom>): Float {
        var minDist = Float.MAX_VALUE
        for (i in atoms.indices) {
            for (j in i + 1 until atoms.size) {
                val d = dist(atoms[i], atoms[j])
                if (d < minDist) minDist = d
            }
        }
        return minDist
    }

    private fun assertAllBondLengthsAccurate(graph: MoleculeGraphState, tolerance: Float = 2.0f) {
        val atomById = graph.atoms.associateBy { it.id }
        for (bond in graph.bonds) {
            val a = atomById.getValue(bond.atom1Id)
            val b = atomById.getValue(bond.atom2Id)
            val d = dist(a, b)
            assertTrue(
                "Bond ${a.element}(${a.id})-${b.element}(${b.id}) has unexpected length $d (expected $bondLen)",
                abs(d - bondLen) <= tolerance
            )
        }
    }

    private fun assertNoAtomOverlaps(graph: MoleculeGraphState, minAllowed: Float = bondLen * 0.55f) {
        val minD = minPairwiseDistance(graph.atoms)
        assertTrue(
            "Atoms overlap! min pairwise distance = $minD (expected >= $minAllowed)",
            minD >= minAllowed
        )
    }

    @Test
    fun benzene_isRegularHexagonWithThreeDoubleBonds() {
        val graph = Smiles2DLayoutEngine.parseAndLayout("c1ccccc1", Offset(400f, 400f), bondLen)
        assertEquals(6, graph.atoms.size)
        assertEquals(6, graph.bonds.size)
        assertEquals(3, graph.bonds.count { it.type == BondType.DOUBLE })
        assertEquals(3, graph.bonds.count { it.type == BondType.SINGLE })
        assertAllBondLengthsAccurate(graph)
        assertNoAtomOverlaps(graph, bondLen * 0.95f)

        // Check every internal angle is 120 degrees
        val atomById = graph.atoms.associateBy { it.id }
        val adj = mutableMapOf<Int, MutableList<Int>>()
        graph.bonds.forEach {
            adj.getOrPut(it.atom1Id) { mutableListOf() }.add(it.atom2Id)
            adj.getOrPut(it.atom2Id) { mutableListOf() }.add(it.atom1Id)
        }
        for (atom in graph.atoms) {
            val nbs = adj.getValue(atom.id)
            assertEquals(2, nbs.size)
            val p = atom.position
            val v1 = atomById.getValue(nbs[0]).position - p
            val v2 = atomById.getValue(nbs[1]).position - p
            val dot = (v1.x * v2.x + v1.y * v2.y) / (hypot(v1.x, v1.y) * hypot(v2.x, v2.y))
            val deg = Math.toDegrees(acos(dot.coerceIn(-1f, 1f).toDouble()))
            assertEquals(120.0, deg, 1.0)
        }
    }

    @Test
    fun naphthalene_hasTwoOutwardFusedHexagonsAndFiveDoubleBonds() {
        val graph = Smiles2DLayoutEngine.parseAndLayout("c1ccc2ccccc2c1", Offset(400f, 400f), bondLen)
        assertEquals(10, graph.atoms.size)
        assertEquals(11, graph.bonds.size)
        assertEquals(5, graph.bonds.count { it.type == BondType.DOUBLE })
        assertAllBondLengthsAccurate(graph)
        assertNoAtomOverlaps(graph, bondLen * 0.95f)
    }

    @Test
    fun ibuprofen_hasCleanHexagonAndNonOverlappingSubstituents() {
        val graph = Smiles2DLayoutEngine.parseAndLayout("CC(C)Cc1ccc(cc1)C(C)C(=O)O", Offset(400f, 400f), bondLen)
        assertEquals(15, graph.atoms.size)
        assertEquals(15, graph.bonds.size)
        assertEquals(4, graph.bonds.count { it.type == BondType.DOUBLE }) // 3 ring + 1 C=O
        assertAllBondLengthsAccurate(graph)
        assertNoAtomOverlaps(graph, bondLen * 0.80f)
    }

    @Test
    fun aspirin_hasCleanOrthoSubstituentsWithoutOverlap() {
        val graph = Smiles2DLayoutEngine.parseAndLayout("CC(=O)Oc1ccccc1C(=O)O", Offset(400f, 400f), bondLen)
        assertEquals(13, graph.atoms.size)
        assertEquals(13, graph.bonds.size)
        assertEquals(5, graph.bonds.count { it.type == BondType.DOUBLE }) // 3 ring + 2 C=O
        assertAllBondLengthsAccurate(graph)
        assertNoAtomOverlaps(graph, bondLen * 0.65f)
    }

    @Test
    fun indole_fusesHexagonAndPentagonOutwardly() {
        val graph = Smiles2DLayoutEngine.parseAndLayout("c1ccc2[nH]ccc2c1", Offset(400f, 400f), bondLen)
        assertEquals(9, graph.atoms.size)
        assertEquals(10, graph.bonds.size)
        assertEquals(4, graph.bonds.count { it.type == BondType.DOUBLE })
        assertAllBondLengthsAccurate(graph)
        assertNoAtomOverlaps(graph, bondLen * 0.90f)
    }

    @Test
    fun spiroDecane_placesBothRingsOutwardly() {
        val graph = Smiles2DLayoutEngine.parseAndLayout("C1CCCC12CCCCC2", Offset(400f, 400f), bondLen)
        assertEquals(10, graph.atoms.size)
        assertEquals(11, graph.bonds.size)
        assertAllBondLengthsAccurate(graph)
        assertNoAtomOverlaps(graph, bondLen * 0.85f)
    }

    @Test
    fun caffeine_fusedPurineSystemWithSubstituents() {
        val graph = Smiles2DLayoutEngine.parseAndLayout("Cn1cnc2c1c(=O)n(C)c(=O)n2C", Offset(400f, 400f), bondLen)
        assertEquals(14, graph.atoms.size)
        assertEquals(15, graph.bonds.size)
        assertAllBondLengthsAccurate(graph)
        assertNoAtomOverlaps(graph, bondLen * 0.60f)
    }
}
