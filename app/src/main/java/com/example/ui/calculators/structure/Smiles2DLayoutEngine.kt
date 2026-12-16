package com.example.ui.calculators.structure

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Graph-based SMILES parser and 2D Coordinate Layout Engine for MolSketch.
 *
 * Pipeline:
 * 1. Parse SMILES topology into atoms, bonds, branches, ring closures, and disconnected components.
 * 2. Perform backtracking maximum-matching Kekulization on aromatic systems so rings (including
 *    fused aromatics like naphthalene and heteroaromatics like indole/pyridine) get valid
 *    alternating single/double bonds.
 * 3. Detect the Smallest Set of Smallest Rings (SSSR / Minimal Cycle Basis) using 2-core pruning,
 *    shortest-path cycle discovery, and GF(2) linear independence over edge bitsets.
 * 4. Group overlapping rings into Ring Systems and lay out each ring as an exact regular n-gon
 *    (standard bond length = [bondLength]), attaching fused rings outward across shared edges,
 *    spiro rings along the exterior bisector, and bridged rings along outward arcs.
 * 5. Place acyclic substituents radially outward along exterior angle bisectors and continue
 *    chains in 120° zigzag geometry (+60° / -60° alternation) with collision avoidance.
 * 6. Pack disconnected fragments neatly and center the final structure on [startOffset].
 */
object Smiles2DLayoutEngine {

    private const val STANDARD_BOND_LENGTH = 110f

    private data class RawAtom(
        val id: Int,
        val element: String,
        val charge: Int = 0,
        val isAromatic: Boolean = false,
        val explicitHydrogens: Int = 0
    )

    private data class RawBond(
        val id: Int,
        val atom1Id: Int,
        val atom2Id: Int,
        val type: BondType,
        val isAromaticBond: Boolean = false
    )

    fun parseAndLayout(
        smiles: String,
        startOffset: Offset,
        bondLength: Float = STANDARD_BOND_LENGTH
    ): MoleculeGraphState {
        val cleaned = smiles.trim()
        if (cleaned.isEmpty()) return MoleculeGraphState()

        val (rawAtoms, rawBonds) = parseSmilesTopology(cleaned)
        if (rawAtoms.isEmpty()) return MoleculeGraphState()

        val kekulizedBonds = kekulizeAromaticSystems(rawAtoms, rawBonds)

        // Split into connected components (handles '.' salts / multi-fragment SMILES)
        val components = findConnectedComponents(rawAtoms, kekulizedBonds)
        val finalPositions = mutableMapOf<Int, Offset>()

        var nextComponentLeftX = 0f
        for ((compIndex, compAtomIds) in components.withIndex()) {
            val compSet = compAtomIds.toSet()
            val compAtoms = rawAtoms.filter { it.id in compSet }
            val compBonds = kekulizedBonds.filter { it.atom1Id in compSet && it.atom2Id in compSet }

            val compPositions = layoutConnectedComponent(compAtoms, compBonds, bondLength)

            // Normalize component vertical center to y = 0 and pack left-to-right
            val minX = compPositions.values.minOf { it.x }
            val maxX = compPositions.values.maxOf { it.x }
            val minY = compPositions.values.minOf { it.y }
            val maxY = compPositions.values.maxOf { it.y }
            val midY = (minY + maxY) * 0.5f

            val shiftX = if (compIndex == 0) -minX else nextComponentLeftX - minX
            for ((id, pos) in compPositions) {
                finalPositions[id] = Offset(pos.x + shiftX, pos.y - midY)
            }
            nextComponentLeftX = (maxX - minX) + shiftX + bondLength * 1.6f
        }

        // Center entire molecule bounding box cleanly on startOffset
        val allMinX = finalPositions.values.minOf { it.x }
        val allMaxX = finalPositions.values.maxOf { it.x }
        val allMinY = finalPositions.values.minOf { it.y }
        val allMaxY = finalPositions.values.maxOf { it.y }
        val currentCenter = Offset((allMinX + allMaxX) * 0.5f, (allMinY + allMaxY) * 0.5f)
        val centerShift = startOffset - currentCenter

        val finalAtoms = rawAtoms.map { raw ->
            val pos = (finalPositions[raw.id] ?: Offset.Zero) + centerShift
            Atom(
                id = raw.id,
                element = raw.element,
                position = pos,
                showExplicitCarbon = false,
                charge = raw.charge
            )
        }

        val finalBonds = kekulizedBonds.map { raw ->
            Bond(
                id = raw.id,
                atom1Id = raw.atom1Id,
                atom2Id = raw.atom2Id,
                type = raw.type,
                flipDoubleBond = false
            )
        }

        return MoleculeGraphState(
            atoms = finalAtoms,
            bonds = finalBonds,
            nextAtomId = (rawAtoms.maxOfOrNull { it.id } ?: 0) + 1,
            nextBondId = (kekulizedBonds.maxOfOrNull { it.id } ?: 0) + 1
        )
    }

    // =========================================================================
    // 1. SMILES Topology Parser
    // =========================================================================

    private fun parseSmilesTopology(cleaned: String): Pair<List<RawAtom>, List<RawBond>> {
        val atoms = mutableListOf<RawAtom>()
        val bonds = mutableListOf<RawBond>()
        val atomById = mutableMapOf<Int, RawAtom>()

        var nextAtomId = 1
        var nextBondId = 1
        var currentAtomId: Int? = null
        val branchStack = ArrayDeque<Int>()
        var pendingBondType: BondType? = null
        var pendingExplicitBond = false
        val ringOpenings = mutableMapOf<Int, Triple<Int, BondType?, Boolean>>()

        fun addBondIfMissing(a1: Int, a2: Int, explicitType: BondType?, wasExplicit: Boolean) {
            if (a1 == a2) return
            val alreadyExists = bonds.any {
                (it.atom1Id == a1 && it.atom2Id == a2) || (it.atom1Id == a2 && it.atom2Id == a1)
            }
            if (alreadyExists) return

            val atom1 = atomById[a1]
            val atom2 = atomById[a2]
            val bothAromatic = (atom1?.isAromatic == true) && (atom2?.isAromatic == true)
            val isAromaticBond = (explicitType == BondType.DELOCALIZED) || (bothAromatic && !wasExplicit)
            val resolvedType = when {
                explicitType == BondType.DELOCALIZED -> BondType.SINGLE
                explicitType != null -> explicitType
                else -> BondType.SINGLE
            }
            bonds.add(
                RawBond(
                    id = nextBondId++,
                    atom1Id = a1,
                    atom2Id = a2,
                    type = resolvedType,
                    isAromaticBond = isAromaticBond
                )
            )
        }

        fun appendAtom(
            element: String,
            charge: Int = 0,
            isAromatic: Boolean = false,
            explicitHydrogens: Int = 0
        ) {
            val newId = nextAtomId++
            val rawAtom = RawAtom(
                id = newId,
                element = element,
                charge = charge,
                isAromatic = isAromatic,
                explicitHydrogens = explicitHydrogens
            )
            atoms.add(rawAtom)
            atomById[newId] = rawAtom

            val parentId = currentAtomId
            if (parentId != null) {
                addBondIfMissing(parentId, newId, pendingBondType, pendingExplicitBond)
            }
            currentAtomId = newId
            pendingBondType = null
            pendingExplicitBond = false
        }

        val twoLetterOrganic = setOf(
            "Cl", "Br", "Na", "Fe", "Mg", "Ca", "Zn", "Cu", "Si", "Al", "Ag", "Au", "Li", "Se", "Sn", "Pb", "Hg", "Pt", "Pd", "Ni", "Co", "Mn", "Cr", "Ti"
        )

        var i = 0
        val len = cleaned.length
        while (i < len) {
            val ch = cleaned[i]
            when {
                ch.isWhitespace() -> i++
                ch == '(' -> {
                    currentAtomId?.let { branchStack.addLast(it) }
                    i++
                }
                ch == ')' -> {
                    if (branchStack.isNotEmpty()) {
                        currentAtomId = branchStack.removeLast()
                    }
                    pendingBondType = null
                    pendingExplicitBond = false
                    i++
                }
                ch == '.' -> {
                    currentAtomId = null
                    pendingBondType = null
                    pendingExplicitBond = false
                    i++
                }
                ch == '=' -> {
                    pendingBondType = BondType.DOUBLE
                    pendingExplicitBond = true
                    i++
                }
                ch == '#' -> {
                    pendingBondType = BondType.TRIPLE
                    pendingExplicitBond = true
                    i++
                }
                ch == '-' -> {
                    pendingBondType = BondType.SINGLE
                    pendingExplicitBond = true
                    i++
                }
                ch == ':' -> {
                    pendingBondType = BondType.DELOCALIZED
                    pendingExplicitBond = true
                    i++
                }
                ch == '/' || ch == '\\' -> {
                    // SMILES cis/trans directional single bonds
                    pendingBondType = BondType.SINGLE
                    pendingExplicitBond = true
                    i++
                }
                ch.isDigit() || ch == '%' -> {
                    val rNum: Int
                    if (ch == '%' && i + 2 < len && cleaned[i + 1].isDigit() && cleaned[i + 2].isDigit()) {
                        rNum = cleaned.substring(i + 1, i + 3).toInt()
                        i += 3
                    } else if (ch.isDigit()) {
                        rNum = ch.digitToInt()
                        i++
                    } else {
                        i++
                        continue
                    }

                    val curId = currentAtomId
                    if (curId != null) {
                        val existing = ringOpenings.remove(rNum)
                        if (existing == null) {
                            ringOpenings[rNum] = Triple(curId, pendingBondType, pendingExplicitBond)
                        } else {
                            val (openAtomId, openBondType, openExplicit) = existing
                            val chosenType = pendingBondType ?: openBondType
                            val wasExplicit = pendingExplicitBond || openExplicit
                            addBondIfMissing(openAtomId, curId, chosenType, wasExplicit)
                        }
                    }
                    pendingBondType = null
                    pendingExplicitBond = false
                }
                ch == '[' -> {
                    val closeIdx = cleaned.indexOf(']', startIndex = i + 1)
                    if (closeIdx > i) {
                        val content = cleaned.substring(i + 1, closeIdx)
                        var idx = 0
                        while (idx < content.length && content[idx].isDigit()) idx++

                        var parsedElement = "C"
                        var isArom = false
                        if (idx < content.length) {
                            val c0 = content[idx]
                            if (c0.isUpperCase()) {
                                if (idx + 1 < content.length && content[idx + 1].isLowerCase() && content[idx + 1] != 'h') {
                                    parsedElement = "${c0}${content[idx + 1]}"
                                    idx += 2
                                } else {
                                    parsedElement = "$c0"
                                    idx += 1
                                }
                            } else if (c0.isLowerCase()) {
                                if (idx + 1 < content.length && content[idx + 1].isLowerCase() &&
                                    (content.substring(idx, idx + 2) == "se" || content.substring(idx, idx + 2) == "as")
                                ) {
                                    parsedElement = c0.uppercaseChar().toString() + content[idx + 1]
                                    isArom = true
                                    idx += 2
                                } else {
                                    parsedElement = c0.uppercaseChar().toString()
                                    isArom = true
                                    idx += 1
                                }
                            }
                        }

                        // Skip chirality markers (@, @@)
                        while (idx < content.length && content[idx] == '@') idx++

                        // Parse explicit H count inside brackets (e.g., [nH], [NH4+], [CH2])
                        var explicitH = 0
                        if (idx < content.length && content[idx] == 'H') {
                            idx++
                            val hDigits = StringBuilder()
                            while (idx < content.length && content[idx].isDigit()) {
                                hDigits.append(content[idx])
                                idx++
                            }
                            explicitH = if (hDigits.isEmpty()) 1 else hDigits.toString().toIntOrNull() ?: 1
                        }

                        // Parse formal charge (+, ++, +2, -, --, -2)
                        var parsedCharge = 0
                        val plusIdx = content.indexOf('+', startIndex = idx)
                        val minusIdx = content.indexOf('-', startIndex = idx)
                        if (plusIdx >= 0) {
                            val after = content.substring(plusIdx + 1)
                            parsedCharge = when {
                                after.startsWith("+") -> after.takeWhile { it == '+' }.length + 1
                                after.firstOrNull()?.isDigit() == true -> after.takeWhile { it.isDigit() }.toIntOrNull() ?: 1
                                else -> 1
                            }
                        } else if (minusIdx >= 0) {
                            val after = content.substring(minusIdx + 1)
                            parsedCharge = -when {
                                after.startsWith("-") -> after.takeWhile { it == '-' }.length + 1
                                after.firstOrNull()?.isDigit() == true -> after.takeWhile { it.isDigit() }.toIntOrNull() ?: 1
                                else -> 1
                            }
                        }

                        appendAtom(
                            element = parsedElement,
                            charge = parsedCharge,
                            isAromatic = isArom,
                            explicitHydrogens = explicitH
                        )
                        i = closeIdx + 1
                    } else {
                        i++
                    }
                }
                ch.isUpperCase() -> {
                    val twoChar = if (i + 1 < len) cleaned.substring(i, i + 2) else ""
                    if (twoChar in twoLetterOrganic) {
                        appendAtom(element = twoChar)
                        i += 2
                    } else {
                        appendAtom(element = ch.toString())
                        i += 1
                    }
                }
                ch.isLowerCase() -> {
                    if (ch in charArrayOf('c', 'n', 'o', 's', 'p', 'b')) {
                        appendAtom(
                            element = ch.uppercaseChar().toString(),
                            isAromatic = true
                        )
                    }
                    i++
                }
                else -> i++
            }
        }

        return atoms to bonds
    }

    // =========================================================================
    // 2. Backtracking Kekulization for Aromatic Systems
    // =========================================================================

    private fun kekulizeAromaticSystems(
        atoms: List<RawAtom>,
        bonds: List<RawBond>
    ): List<RawBond> {
        val aromaticBonds = bonds.withIndex().filter { it.value.isAromaticBond }
        if (aromaticBonds.isEmpty()) return bonds

        val atomById = atoms.associateBy { it.id }
        val degreeMap = mutableMapOf<Int, Int>()
        val hasExplicitMultipleBond = mutableSetOf<Int>()
        for (b in bonds) {
            degreeMap[b.atom1Id] = (degreeMap[b.atom1Id] ?: 0) + 1
            degreeMap[b.atom2Id] = (degreeMap[b.atom2Id] ?: 0) + 1
            if (b.type == BondType.DOUBLE || b.type == BondType.TRIPLE) {
                hasExplicitMultipleBond.add(b.atom1Id)
                hasExplicitMultipleBond.add(b.atom2Id)
            }
        }

        // Determine which aromatic atoms need one pi-bond in the Kekule structure:
        // - Aromatic C without an exocyclic double bond (e.g. not carbonyl c=O)
        // - Aromatic N/P with degree == 2, charge == 0, and 0 explicit H (pyridine-like; excludes pyrrole [nH] & N-oxide)
        // - Aromatic N+ with degree == 3 and 0 explicit H
        val piAtomIds = mutableSetOf<Int>()
        for (atom in atoms) {
            if (!atom.isAromatic || atom.id in hasExplicitMultipleBond) continue
            val deg = degreeMap[atom.id] ?: 0
            val needsDouble = when (atom.element) {
                "C" -> deg <= 3 && atom.explicitHydrogens == 0 || (deg == 2 && atom.explicitHydrogens <= 1)
                "N", "P" -> (deg == 2 && atom.explicitHydrogens == 0 && atom.charge == 0) ||
                    (deg == 3 && atom.explicitHydrogens == 0 && atom.charge == 1)
                else -> false
            }
            if (needsDouble) piAtomIds.add(atom.id)
        }

        // Build adjacency of aromatic bonds restricted to piAtomIds
        val piAdj = mutableMapOf<Int, MutableList<Pair<Int, Int>>>() // atomId -> list of (neighborId, bondIndex)
        for ((bIdx, b) in aromaticBonds) {
            if (b.atom1Id in piAtomIds && b.atom2Id in piAtomIds) {
                piAdj.getOrPut(b.atom1Id) { mutableListOf() }.add(b.atom2Id to bIdx)
                piAdj.getOrPut(b.atom2Id) { mutableListOf() }.add(b.atom1Id to bIdx)
            }
        }

        // Split aromatic pi-atoms into connected subcomponents and solve each with exact backtracking
        val visitedComp = mutableSetOf<Int>()
        val selectedDoubleBondIndices = mutableSetOf<Int>()

        for (startId in piAtomIds) {
            if (startId in visitedComp) continue
            val subNodes = mutableListOf<Int>()
            val queue = ArrayDeque<Int>()
            queue.add(startId)
            visitedComp.add(startId)
            while (queue.isNotEmpty()) {
                val u = queue.removeFirst()
                subNodes.add(u)
                for ((v, _) in piAdj[u].orEmpty()) {
                    if (v !in visitedComp) {
                        visitedComp.add(v)
                        queue.add(v)
                    }
                }
            }

            if (subNodes.size < 2) continue

            // Order by lowest degree first to prune backtracking rapidly
            val orderedNodes = subNodes.sortedBy { piAdj[it]?.size ?: 0 }
            val matched = mutableSetOf<Int>()
            val currentChosen = mutableListOf<Int>()
            var bestChosen = emptyList<Int>()
            var foundPerfect = false
            var backtrackSteps = 0

            fun dfs(nodeIdx: Int) {
                if (foundPerfect || backtrackSteps > 4000) return
                backtrackSteps++

                var nextIdx = nodeIdx
                while (nextIdx < orderedNodes.size && orderedNodes[nextIdx] in matched) {
                    nextIdx++
                }
                if (nextIdx >= orderedNodes.size) {
                    if (currentChosen.size > bestChosen.size) {
                        bestChosen = currentChosen.toList()
                        if (bestChosen.size * 2 == orderedNodes.size) {
                            foundPerfect = true
                        }
                    }
                    return
                }

                // Prune if even matching all remaining nodes cannot beat bestChosen
                val remainingUnmatched = orderedNodes.size - matched.size
                if (currentChosen.size + remainingUnmatched / 2 <= bestChosen.size) return

                val u = orderedNodes[nextIdx]
                matched.add(u)
                val neighbors = piAdj[u].orEmpty().sortedBy { (v, _) -> piAdj[v]?.size ?: 0 }
                for ((v, bondIdx) in neighbors) {
                    if (v !in matched) {
                        matched.add(v)
                        currentChosen.add(bondIdx)
                        dfs(nextIdx + 1)
                        currentChosen.removeAt(currentChosen.lastIndex)
                        matched.remove(v)
                        if (foundPerfect) break
                    }
                }
                // Allow skipping u only if a perfect matching isn't strictly required (e.g., odd-atom radical)
                if (!foundPerfect && orderedNodes.size % 2 == 1) {
                    dfs(nextIdx + 1)
                }
                matched.remove(u)
            }

            dfs(0)
            selectedDoubleBondIndices.addAll(bestChosen)
        }

        return bonds.mapIndexed { idx, bond ->
            if (idx in selectedDoubleBondIndices) {
                bond.copy(type = BondType.DOUBLE)
            } else {
                bond
            }
        }
    }

    // =========================================================================
    // 3. Connected Components & SSSR (Minimal Cycle Basis) Ring Detection
    // =========================================================================

    private fun findConnectedComponents(
        atoms: List<RawAtom>,
        bonds: List<RawBond>
    ): List<List<Int>> {
        val adj = mutableMapOf<Int, MutableList<Int>>()
        for (a in atoms) adj[a.id] = mutableListOf()
        for (b in bonds) {
            adj[b.atom1Id]?.add(b.atom2Id)
            adj[b.atom2Id]?.add(b.atom1Id)
        }

        val visited = mutableSetOf<Int>()
        val result = mutableListOf<List<Int>>()
        for (a in atoms) {
            if (a.id in visited) continue
            val comp = mutableListOf<Int>()
            val q = ArrayDeque<Int>()
            q.add(a.id)
            visited.add(a.id)
            while (q.isNotEmpty()) {
                val u = q.removeFirst()
                comp.add(u)
                for (v in adj[u].orEmpty()) {
                    if (v !in visited) {
                        visited.add(v)
                        q.add(v)
                    }
                }
            }
            result.add(comp)
        }
        return result
    }

    /**
     * Detects the Smallest Set of Smallest Rings (SSSR) in a connected component
     * using 2-core pruning, shortest-path cycle discovery, and GF(2) linear independence.
     * Each returned ring is an ordered list of atom IDs forming a simple cycle.
     */
    private fun detectSmallestRings(
        compAtoms: List<RawAtom>,
        compBonds: List<RawBond>
    ): List<List<Int>> {
        if (compBonds.size < compAtoms.size) return emptyList() // Tree: 0 rings

        // 1. Iteratively prune degree <= 1 leaves to isolate the 2-core (ring atoms & ring bonds)
        val activeAdj = mutableMapOf<Int, MutableSet<Int>>()
        for (a in compAtoms) activeAdj[a.id] = mutableSetOf()
        for (b in compBonds) {
            activeAdj[b.atom1Id]?.add(b.atom2Id)
            activeAdj[b.atom2Id]?.add(b.atom1Id)
        }

        val leafQueue = ArrayDeque<Int>()
        for ((id, nbrs) in activeAdj) {
            if (nbrs.size <= 1) leafQueue.add(id)
        }
        while (leafQueue.isNotEmpty()) {
            val leaf = leafQueue.removeFirst()
            val nbrs = activeAdj.remove(leaf) ?: continue
            for (n in nbrs) {
                val nSet = activeAdj[n] ?: continue
                nSet.remove(leaf)
                if (nSet.size <= 1) leafQueue.add(n)
            }
        }

        if (activeAdj.size < 3) return emptyList()

        // Extract 2-core edges
        val coreEdges = mutableListOf<Pair<Int, Int>>()
        val edgeToIndex = mutableMapOf<Long, Int>()
        fun edgeKey(u: Int, v: Int): Long {
            val lo = min(u, v).toLong()
            val hi = max(u, v).toLong()
            return (lo shl 32) or hi
        }

        for (b in compBonds) {
            if (b.atom1Id in activeAdj && b.atom2Id in activeAdj) {
                val key = edgeKey(b.atom1Id, b.atom2Id)
                if (key !in edgeToIndex) {
                    edgeToIndex[key] = coreEdges.size
                    coreEdges.add(b.atom1Id to b.atom2Id)
                }
            }
        }

        // Count connected components inside the 2-core to compute exact cyclomatic number (SSSR size)
        val coreVisited = mutableSetOf<Int>()
        var coreCompCount = 0
        for (id in activeAdj.keys) {
            if (id in coreVisited) continue
            coreCompCount++
            val q = ArrayDeque<Int>()
            q.add(id)
            coreVisited.add(id)
            while (q.isNotEmpty()) {
                val u = q.removeFirst()
                for (v in activeAdj[u].orEmpty()) {
                    if (v !in coreVisited) {
                        coreVisited.add(v)
                        q.add(v)
                    }
                }
            }
        }
        val expectedRingCount = coreEdges.size - activeAdj.size + coreCompCount
        if (expectedRingCount <= 0) return emptyList()

        // 2. Discover candidate smallest cycles via Horton shortest-path BFS from every core edge and vertex
        data class CandidateCycle(
            val vertices: List<Int>,
            val edgeIndices: Set<Int>
        )

        val candidatesByEdgeSet = linkedMapOf<Set<Int>, CandidateCycle>()

        // 2a. For each edge (u, v), BFS shortest path from u to v excluding direct edge (u, v)
        for ((u, v) in coreEdges) {
            val parent = mutableMapOf<Int, Int>()
            val q = ArrayDeque<Int>()
            q.add(u)
            parent[u] = -1
            var found = false
            while (q.isNotEmpty() && !found) {
                val cur = q.removeFirst()
                for (nxt in activeAdj[cur].orEmpty()) {
                    if (cur == u && nxt == v) continue
                    if (nxt !in parent) {
                        parent[nxt] = cur
                        if (nxt == v) {
                            found = true
                            break
                        }
                        q.add(nxt)
                    }
                }
            }
            if (found) {
                val path = mutableListOf<Int>()
                var cur = v
                while (cur != -1) {
                    path.add(cur)
                    cur = parent[cur] ?: -1
                }
                if (path.size in 3..14) {
                    val eSet = mutableSetOf<Int>()
                    for (k in path.indices) {
                        val a = path[k]
                        val b = path[(k + 1) % path.size]
                        edgeToIndex[edgeKey(a, b)]?.let { eSet.add(it) }
                    }
                    if (eSet.size == path.size && eSet !in candidatesByEdgeSet) {
                        candidatesByEdgeSet[eSet] = CandidateCycle(path, eSet)
                    }
                }
            }
        }

        // 2b. Also run BFS from every core vertex to catch odd/even cycles where two shortest paths meet
        for (root in activeAdj.keys) {
            val dist = mutableMapOf<Int, Int>()
            val parent = mutableMapOf<Int, Int>()
            val q = ArrayDeque<Int>()
            q.add(root)
            dist[root] = 0
            parent[root] = -1

            while (q.isNotEmpty()) {
                val u = q.removeFirst()
                val du = dist[u]!!
                if (du >= 6) continue
                for (v in activeAdj[u].orEmpty()) {
                    if (v !in dist) {
                        dist[v] = du + 1
                        parent[v] = u
                        q.add(v)
                    } else if (parent[u] != v && dist[v]!! >= du) {
                        // Reconstruct paths root -> u and root -> v
                        val pathU = mutableListOf<Int>()
                        var cur = u
                        while (cur != -1) {
                            pathU.add(cur)
                            cur = parent[cur] ?: -1
                        }
                        val pathV = mutableListOf<Int>()
                        cur = v
                        while (cur != -1) {
                            pathV.add(cur)
                            cur = parent[cur] ?: -1
                        }
                        // Ensure paths share ONLY root (simple cycle)
                        val setU = pathU.toSet()
                        val shared = pathV.filter { it in setU }
                        if (shared.size == 1 && shared[0] == root) {
                            val cycle = pathU.reversed() + pathV.dropLast(1)
                            if (cycle.size in 3..14) {
                                val eSet = mutableSetOf<Int>()
                                for (k in cycle.indices) {
                                    val a = cycle[k]
                                    val b = cycle[(k + 1) % cycle.size]
                                    edgeToIndex[edgeKey(a, b)]?.let { eSet.add(it) }
                                }
                                if (eSet.size == cycle.size && eSet !in candidatesByEdgeSet) {
                                    candidatesByEdgeSet[eSet] = CandidateCycle(cycle, eSet)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Select minimal linearly independent cycle basis over GF(2) (Gaussian elimination on edge sets)
        val sortedCandidates = candidatesByEdgeSet.values.sortedBy { it.vertices.size }
        val basisPivots = mutableMapOf<Int, MutableSet<Int>>() // highestEdgeIdx -> reduced vector
        val selectedRings = mutableListOf<List<Int>>()

        for (cand in sortedCandidates) {
            val vec = cand.edgeIndices.toMutableSet()
            while (vec.isNotEmpty()) {
                val pivot = vec.max()
                val existingBasis = basisPivots[pivot]
                if (existingBasis == null) {
                    basisPivots[pivot] = vec
                    selectedRings.add(cand.vertices)
                    break
                } else {
                    // XOR vec with existingBasis
                    for (bit in existingBasis) {
                        if (!vec.add(bit)) vec.remove(bit)
                    }
                }
            }
            if (selectedRings.size >= expectedRingCount) break
        }

        return selectedRings
    }

    // =========================================================================
    // 4. Connected Component 2D Coordinate Placement
    // =========================================================================

    private fun layoutConnectedComponent(
        compAtoms: List<RawAtom>,
        compBonds: List<RawBond>,
        bondLength: Float
    ): Map<Int, Offset> {
        if (compAtoms.size == 1) {
            return mapOf(compAtoms[0].id to Offset.Zero)
        }

        val adj = mutableMapOf<Int, MutableList<Pair<Int, BondType>>>()
        for (a in compAtoms) adj[a.id] = mutableListOf()
        for (b in compBonds) {
            adj[b.atom1Id]?.add(b.atom2Id to b.type)
            adj[b.atom2Id]?.add(b.atom1Id to b.type)
        }

        val rings = detectSmallestRings(compAtoms, compBonds)
        val placedPositions = mutableMapOf<Int, Offset>()
        val placedRings = mutableSetOf<Int>() // indices into rings

        // Map each atom to the rings it participates in
        val atomToRings = mutableMapOf<Int, MutableList<Int>>()
        rings.forEachIndexed { rIdx, ring ->
            for (atomId in ring) {
                atomToRings.getOrPut(atomId) { mutableListOf() }.add(rIdx)
            }
        }

        // Group rings into ring systems (rings sharing >= 1 atom)
        val ringSystemOfRing = mutableMapOf<Int, Int>()
        val ringSystems = mutableListOf<List<Int>>()
        val visitedRing = mutableSetOf<Int>()
        for (rIdx in rings.indices) {
            if (rIdx in visitedRing) continue
            val sysRings = mutableListOf<Int>()
            val q = ArrayDeque<Int>()
            q.add(rIdx)
            visitedRing.add(rIdx)
            while (q.isNotEmpty()) {
                val cur = q.removeFirst()
                sysRings.add(cur)
                ringSystemOfRing[cur] = ringSystems.size
                for (aId in rings[cur]) {
                    for (otherRing in atomToRings[aId].orEmpty()) {
                        if (otherRing !in visitedRing) {
                            visitedRing.add(otherRing)
                            q.add(otherRing)
                        }
                    }
                }
            }
            ringSystems.add(sysRings)
        }

        // Helper: place an entire ring system given at least one already-placed anchor ring or anchor atom
        fun layoutRingSystem(systemRings: List<Int>, seedAtomId: Int? = null, seedOutwardAngle: Double? = null) {
            // 1. Place the first ring of this system
            val unplacedInSys = systemRings.filter { it !in placedRings }.toMutableList()
            if (unplacedInSys.isEmpty()) return

            // Pick seed ring: if seedAtomId is provided, pick the ring containing seedAtomId (preferring 6-membered)
            val firstRingIdx = if (seedAtomId != null) {
                unplacedInSys.filter { seedAtomId in rings[it] }
                    .maxByOrNull { ringPriorityScore(rings[it].size) }
                    ?: unplacedInSys.maxByOrNull { ringPriorityScore(rings[it].size) }!!
            } else {
                unplacedInSys.maxByOrNull { ringPriorityScore(rings[it].size) }!!
            }

            val seedRing = rings[firstRingIdx]
            if (seedAtomId != null && seedAtomId in placedPositions && seedOutwardAngle != null) {
                // Anchor ring so seedAtomId stays at its placed position and ring center extends outward
                placeAnchoredRing(
                    ring = seedRing,
                    anchorAtomId = seedAtomId,
                    outwardAngle = seedOutwardAngle,
                    bondLength = bondLength,
                    placedPositions = placedPositions
                )
            } else {
                // Root ring of the whole molecule: upright textbook regular polygon centered at origin
                placeRegularPolygon(
                    ring = seedRing,
                    center = Offset.Zero,
                    startAngle = -PI / 2.0,
                    bondLength = bondLength,
                    placedPositions = placedPositions
                )
            }
            placedRings.add(firstRingIdx)
            unplacedInSys.remove(firstRingIdx)

            // 2. Iteratively place remaining rings in this ring system (fused first, then bridged, then spiro)
            while (unplacedInSys.isNotEmpty()) {
                // Prefer rings that share the MOST already-placed atoms (fused edges before spiro vertices)
                val nextRingIdx = unplacedInSys.maxByOrNull { rIdx ->
                    val r = rings[rIdx]
                    val sharedCount = r.count { it in placedPositions }
                    sharedCount * 100 + ringPriorityScore(r.size)
                } ?: break

                val ring = rings[nextRingIdx]
                val sharedAtoms = ring.filter { it in placedPositions }

                when {
                    sharedAtoms.size == 2 && areAdjacentInCycle(ring, sharedAtoms[0], sharedAtoms[1]) -> {
                        placeFusedRing(
                            ring = ring,
                            bondLength = bondLength,
                            placedPositions = placedPositions,
                            placedRings = placedRings.map { rings[it] }
                        )
                    }
                    sharedAtoms.size >= 3 -> {
                        placeMultiSharedRing(
                            ring = ring,
                            bondLength = bondLength,
                            placedPositions = placedPositions
                        )
                    }
                    sharedAtoms.size == 2 -> {
                        // Bridged bicyclic ring (2 non-adjacent bridgehead atoms already placed)
                        placeBridgedRing(
                            ring = ring,
                            bondLength = bondLength,
                            placedPositions = placedPositions
                        )
                    }
                    sharedAtoms.size == 1 -> {
                        // Spiro ring sharing 1 vertex
                        val spiroId = sharedAtoms[0]
                        val spiroPos = placedPositions[spiroId]!!
                        val placedNbrs = adj[spiroId].orEmpty()
                            .map { it.first }
                            .filter { it in placedPositions }
                        val outwardAngle = computeOutwardAngle(spiroPos, placedNbrs.mapNotNull { placedPositions[it] })
                        placeAnchoredRing(
                            ring = ring,
                            anchorAtomId = spiroId,
                            outwardAngle = outwardAngle,
                            bondLength = bondLength,
                            placedPositions = placedPositions
                        )
                    }
                    else -> {
                        // Fallback (should not happen within a connected ring system)
                        placeRegularPolygon(
                            ring = ring,
                            center = Offset(bondLength * 2.5f, 0f),
                            startAngle = -PI / 2.0,
                            bondLength = bondLength,
                            placedPositions = placedPositions
                        )
                    }
                }

                placedRings.add(nextRingIdx)
                unplacedInSys.remove(nextRingIdx)
            }
        }

        // Track zigzag sign per placed atom so chains alternate cleanly +60° / -60°
        val zigzagSign = mutableMapOf<Int, Int>()

        // Compute subtree weights (for acyclic branching heuristic: put heavier branch along preferred continuation)
        val allAtomIds = compAtoms.map { it.id }.toSet()
        fun estimateSubtreeSize(start: Int, blocked: Set<Int>): Int {
            val seen = mutableSetOf<Int>()
            val q = ArrayDeque<Int>()
            q.add(start)
            seen.add(start)
            while (q.isNotEmpty() && seen.size < 40) {
                val u = q.removeFirst()
                for ((v, _) in adj[u].orEmpty()) {
                    if (v !in blocked && v !in seen && v in allAtomIds) {
                        seen.add(v)
                        q.add(v)
                    }
                }
            }
            return seen.size
        }

        // Step A: Place the primary seed (largest ring system if cyclic, or longest chain root if acyclic)
        if (ringSystems.isNotEmpty()) {
            val primarySystem = ringSystems.maxByOrNull { sys ->
                sys.sumOf { rings[it].size } * 10 + sys.size
            }!!
            layoutRingSystem(primarySystem)
        } else {
            // Pure acyclic molecule: find graph diameter endpoints so main backbone lays out horizontally
            val startNode = findTreeDiameterStart(compAtoms, adj)
            placedPositions[startNode] = Offset.Zero
            zigzagSign[startNode] = 1
        }

        // Step B: BFS expansion outward from all placed atoms to lay out substituents, chains, and linked ring systems
        val bfsQueue = ArrayDeque<Int>()
        val expanded = mutableSetOf<Int>()
        for (id in placedPositions.keys) {
            bfsQueue.add(id)
        }

        while (bfsQueue.isNotEmpty()) {
            val u = bfsQueue.removeFirst()
            if (u in expanded) continue
            expanded.add(u)

            val uPos = placedPositions[u] ?: continue
            val allNbrs = adj[u].orEmpty()
            val placedNbrs = allNbrs.filter { it.first in placedPositions }
            val unplacedNbrs = allNbrs.filter { it.first !in placedPositions }
            if (unplacedNbrs.isEmpty()) continue

            // Sort unplaced neighbors: ring-system attachments & heavier subtrees first
            val sortedUnplaced = unplacedNbrs.sortedByDescending { (v, bType) ->
                val isRing = if (atomToRings[v].isNullOrEmpty()) 0 else 100
                val weight = estimateSubtreeSize(v, placedPositions.keys)
                val multiBonus = if (bType == BondType.DOUBLE || bType == BondType.TRIPLE) 2 else 0
                isRing + weight + multiBonus
            }

            val candidateAngles = computeChildAngles(
                parentId = u,
                parentPos = uPos,
                placedNbrs = placedNbrs,
                unplacedNbrs = sortedUnplaced,
                placedPositions = placedPositions,
                zigzagSign = zigzagSign,
                bondLength = bondLength
            )

            for (idx in sortedUnplaced.indices) {
                val (v, _) = sortedUnplaced[idx]
                if (v in placedPositions) continue

                val preferredAngle = candidateAngles[idx]
                val chosenPos = chooseCollisionFreePosition(
                    origin = uPos,
                    preferredAngle = preferredAngle,
                    bondLength = bondLength,
                    placedPositions = placedPositions,
                    ignoreAtomId = u
                )
                placedPositions[v] = chosenPos

                // Propagate alternating zigzag sign
                val actualAngle = atan2((chosenPos.y - uPos.y).toDouble(), (chosenPos.x - uPos.x).toDouble())
                val incomingParentPos = placedNbrs.firstOrNull()?.first?.let { placedPositions[it] }
                if (incomingParentPos != null && placedNbrs.size == 1) {
                    val inAngle = atan2((uPos.y - incomingParentPos.y).toDouble(), (uPos.x - incomingParentPos.x).toDouble())
                    val turn = normalizeAngle(actualAngle - inAngle)
                    zigzagSign[v] = if (turn >= 0.0) -1 else 1
                } else {
                    zigzagSign[v] = -(zigzagSign[u] ?: 1)
                }

                // If v belongs to an unplaced ring system (e.g., biphenyl or pendant phenyl), lay out that ring system now!
                val vRings = atomToRings[v].orEmpty()
                val unplacedRingForV = vRings.firstOrNull { it !in placedRings }
                if (unplacedRingForV != null) {
                    val sysIdx = ringSystemOfRing[unplacedRingForV]
                    if (sysIdx != null) {
                        layoutRingSystem(
                            systemRings = ringSystems[sysIdx],
                            seedAtomId = v,
                            seedOutwardAngle = actualAngle
                        )
                        // Enqueue all newly placed atoms in this ring system so their substituents expand too
                        for (rIdx in ringSystems[sysIdx]) {
                            for (rAtom in rings[rIdx]) {
                                if (rAtom !in expanded) bfsQueue.add(rAtom)
                            }
                        }
                    }
                } else {
                    bfsQueue.add(v)
                }
            }
        }

        // Safety net: ensure every atom in component received a coordinate
        for (a in compAtoms) {
            if (a.id !in placedPositions) {
                placedPositions[a.id] = Offset(placedPositions.size * bondLength * 0.5f, 0f)
            }
        }

        return placedPositions
    }

    // =========================================================================
    // 5. Polygon, Fused, Spiro, Bridged & Substituent Geometry Primitives
    // =========================================================================

    private fun ringPriorityScore(size: Int): Int = when (size) {
        6 -> 100
        5 -> 90
        7 -> 70
        4 -> 60
        3 -> 50
        8 -> 40
        else -> 30 - abs(size - 6)
    }

    private fun placeRegularPolygon(
        ring: List<Int>,
        center: Offset,
        startAngle: Double,
        bondLength: Float,
        placedPositions: MutableMap<Int, Offset>
    ) {
        val n = ring.size
        val radius = bondLength / (2.0 * sin(PI / n))
        val step = 2.0 * PI / n
        for (k in 0 until n) {
            val angle = startAngle + k * step
            val pos = Offset(
                x = center.x + (radius * cos(angle)).toFloat(),
                y = center.y + (radius * sin(angle)).toFloat()
            )
            placedPositions[ring[k]] = pos
        }
    }

    /**
     * Places a regular n-gon so that [anchorAtomId] stays fixed at its existing coordinate
     * and the ring's center lies at distance R along [outwardAngle].
     */
    private fun placeAnchoredRing(
        ring: List<Int>,
        anchorAtomId: Int,
        outwardAngle: Double,
        bondLength: Float,
        placedPositions: MutableMap<Int, Offset>
    ) {
        val n = ring.size
        val anchorIdx = ring.indexOf(anchorAtomId).coerceAtLeast(0)
        val anchorPos = placedPositions[anchorAtomId] ?: Offset.Zero
        val radius = bondLength / (2.0 * sin(PI / n))
        val center = Offset(
            x = anchorPos.x + (radius * cos(outwardAngle)).toFloat(),
            y = anchorPos.y + (radius * sin(outwardAngle)).toFloat()
        )
        val anchorAngleFromCenter = outwardAngle + PI
        val step = 2.0 * PI / n

        for (offset in 1 until n) {
            val atomId = ring[(anchorIdx + offset) % n]
            if (atomId !in placedPositions) {
                val angle = anchorAngleFromCenter + offset * step
                placedPositions[atomId] = Offset(
                    x = center.x + (radius * cos(angle)).toFloat(),
                    y = center.y + (radius * sin(angle)).toFloat()
                )
            }
        }
    }

    /**
     * Places a fused ring sharing exactly one edge (a, b) with already-placed ring(s).
     * Constructs an exact regular n-gon on the OUTWARD side of the shared edge so rings never fold back.
     */
    private fun placeFusedRing(
        ring: List<Int>,
        bondLength: Float,
        placedPositions: MutableMap<Int, Offset>,
        placedRings: List<List<Int>>
    ) {
        val n = ring.size
        // Rotate ring vertex list so index 0 and index 1 are the two shared adjacent atoms (a -> b)
        val ordered = rotateCycleToPlacedEdge(ring, placedPositions) ?: return
        val aId = ordered[0]
        val bId = ordered[1]
        val pA = placedPositions[aId] ?: return
        val pB = placedPositions[bId] ?: return

        val edge = pB - pA
        val edgeLen = edge.getDistance().coerceAtLeast(1f)
        val mid = Offset((pA.x + pB.x) * 0.5f, (pA.y + pB.y) * 0.5f)

        // Two candidate unit normals perpendicular to edge (pA -> pB)
        val nPlus = Offset(-edge.y / edgeLen, edge.x / edgeLen)
        val nMinus = Offset(edge.y / edgeLen, -edge.x / edgeLen)

        val apothem = (edgeLen / (2.0 * tan(PI / n))).toFloat()
        val radius = (edgeLen / (2.0 * sin(PI / n))).toFloat()

        val centerPlus = mid + nPlus * apothem
        val centerMinus = mid + nMinus * apothem

        // Compute centroid of existing ring(s) sharing edge (aId, bId) so we choose the OPPOSITE side
        val parentRingCentroids = placedRings
            .filter { r -> aId in r && bId in r }
            .mapNotNull { r ->
                val pts = r.mapNotNull { placedPositions[it] }
                if (pts.isEmpty()) null
                else Offset(pts.map { it.x }.average().toFloat(), pts.map { it.y }.average().toFloat())
            }

        val chosenCenter = if (parentRingCentroids.isNotEmpty()) {
            val avgExistingCenter = Offset(
                x = parentRingCentroids.map { it.x }.average().toFloat(),
                y = parentRingCentroids.map { it.y }.average().toFloat()
            )
            val distPlus = (centerPlus - avgExistingCenter).getDistance()
            val distMinus = (centerMinus - avgExistingCenter).getDistance()
            if (distPlus >= distMinus) centerPlus else centerMinus
        } else {
            // Pick candidate center with greater minimum clearance from all placed atoms
            val minDistPlus = placedPositions.values.minOfOrNull { (it - centerPlus).getDistance() } ?: 0f
            val minDistMinus = placedPositions.values.minOfOrNull { (it - centerMinus).getDistance() } ?: 0f
            if (minDistPlus >= minDistMinus) centerPlus else centerMinus
        }

        val angleA = atan2((pA.y - chosenCenter.y).toDouble(), (pA.x - chosenCenter.x).toDouble())
        val angleB = atan2((pB.y - chosenCenter.y).toDouble(), (pB.x - chosenCenter.x).toDouble())
        val deltaAB = normalizeAngle(angleB - angleA)
        val step = if (deltaAB >= 0.0) (2.0 * PI / n) else -(2.0 * PI / n)

        for (k in 2 until n) {
            val atomId = ordered[k]
            if (atomId !in placedPositions) {
                val angle = angleB + (k - 1) * step
                placedPositions[atomId] = Offset(
                    x = chosenCenter.x + (radius * cos(angle)).toFloat(),
                    y = chosenCenter.y + (radius * sin(angle)).toFloat()
                )
            }
        }
    }

    /**
     * Places a ring that already has >= 3 placed vertices (e.g., peri-fused rings like pyrene/phenalene).
     */
    private fun placeMultiSharedRing(
        ring: List<Int>,
        bondLength: Float,
        placedPositions: MutableMap<Int, Offset>
    ) {
        val n = ring.size
        val unplacedIndices = ring.indices.filter { ring[it] !in placedPositions }
        if (unplacedIndices.isEmpty()) return

        // Find contiguous run of unplaced vertices and its boundary placed atoms
        val placedPts = ring.mapNotNull { placedPositions[it] }
        val centroid = Offset(
            x = placedPts.map { it.x }.average().toFloat(),
            y = placedPts.map { it.y }.average().toFloat()
        )

        // Find start of an unplaced run (vertex right after a placed vertex)
        var startIdx = -1
        for (k in ring.indices) {
            val prev = (k - 1 + n) % n
            if (ring[k] !in placedPositions && ring[prev] in placedPositions) {
                startIdx = k
                break
            }
        }
        if (startIdx == -1) return

        val run = mutableListOf<Int>()
        var cur = startIdx
        while (ring[cur] !in placedPositions && run.size < n) {
            run.add(ring[cur])
            cur = (cur + 1) % n
        }
        val anchorStart = placedPositions[ring[(startIdx - 1 + n) % n]] ?: centroid
        val anchorEnd = placedPositions[ring[cur]] ?: centroid

        placeArcChainBetween(
            unplacedIds = run,
            startPos = anchorStart,
            endPos = anchorEnd,
            avoidCenter = centroid,
            bondLength = bondLength,
            placedPositions = placedPositions
        )
    }

    /**
     * Places a bridged ring sharing 2 non-adjacent bridgehead atoms (e.g., norbornane / bicyclo[2.2.1]).
     */
    private fun placeBridgedRing(
        ring: List<Int>,
        bondLength: Float,
        placedPositions: MutableMap<Int, Offset>
    ) {
        val n = ring.size
        val placedIndices = ring.indices.filter { ring[it] in placedPositions }
        if (placedIndices.size < 2) return

        val allPlacedCentroid = Offset(
            x = placedPositions.values.map { it.x }.average().toFloat(),
            y = placedPositions.values.map { it.y }.average().toFloat()
        )

        // Split ring into unplaced chains between consecutive placed bridgeheads
        for (pIdxPos in placedIndices.indices) {
            val i1 = placedIndices[pIdxPos]
            val i2 = placedIndices[(pIdxPos + 1) % placedIndices.size]
            val chain = mutableListOf<Int>()
            var cur = (i1 + 1) % n
            while (cur != i2) {
                if (ring[cur] !in placedPositions) chain.add(ring[cur])
                cur = (cur + 1) % n
            }
            if (chain.isNotEmpty()) {
                val p1 = placedPositions[ring[i1]]!!
                val p2 = placedPositions[ring[i2]]!!
                placeArcChainBetween(
                    unplacedIds = chain,
                    startPos = p1,
                    endPos = p2,
                    avoidCenter = allPlacedCentroid,
                    bondLength = bondLength,
                    placedPositions = placedPositions
                )
            }
        }
    }

    private fun placeArcChainBetween(
        unplacedIds: List<Int>,
        startPos: Offset,
        endPos: Offset,
        avoidCenter: Offset,
        bondLength: Float,
        placedPositions: MutableMap<Int, Offset>
    ) {
        val chord = endPos - startPos
        val chordLen = chord.getDistance().coerceAtLeast(1f)
        val mid = Offset((startPos.x + endPos.x) * 0.5f, (startPos.y + endPos.y) * 0.5f)
        val n1 = Offset(-chord.y / chordLen, chord.x / chordLen)
        val n2 = Offset(chord.y / chordLen, -chord.x / chordLen)
        val outwardNormal = if ((mid + n1 * bondLength - avoidCenter).getDistance() >=
            (mid + n2 * bondLength - avoidCenter).getDistance()
        ) n1 else n2

        val k = unplacedIds.size
        val archHeight = max(bondLength * 0.65f, (k * bondLength * 0.35f))
        for (idx in 0 until k) {
            val t = (idx + 1).toFloat() / (k + 1).toFloat()
            val basePt = Offset(
                x = startPos.x + chord.x * t,
                y = startPos.y + chord.y * t
            )
            val bulge = sin(t * PI).toFloat() * archHeight
            placedPositions[unplacedIds[idx]] = basePt + outwardNormal * bulge
        }
    }

    private fun areAdjacentInCycle(ring: List<Int>, a: Int, b: Int): Boolean {
        val ia = ring.indexOf(a)
        val ib = ring.indexOf(b)
        if (ia < 0 || ib < 0) return false
        val diff = abs(ia - ib)
        return diff == 1 || diff == ring.size - 1
    }

    private fun rotateCycleToPlacedEdge(
        ring: List<Int>,
        placedPositions: Map<Int, Offset>
    ): List<Int>? {
        val n = ring.size
        for (k in 0 until n) {
            val a = ring[k]
            val b = ring[(k + 1) % n]
            if (a in placedPositions && b in placedPositions) {
                return List(n) { offset -> ring[(k + offset) % n] }
            }
        }
        return null
    }

    // =========================================================================
    // 6. Acyclic Substituent Angles, 120° Zigzag & Collision Avoidance
    // =========================================================================

    private fun computeOutwardAngle(origin: Offset, placedNeighborPositions: List<Offset>): Double {
        if (placedNeighborPositions.isEmpty()) return 0.0
        if (placedNeighborPositions.size == 1) {
            val v = origin - placedNeighborPositions[0]
            return atan2(v.y.toDouble(), v.x.toDouble())
        }
        var sumX = 0.0
        var sumY = 0.0
        for (p in placedNeighborPositions) {
            val dx = (p.x - origin.x).toDouble()
            val dy = (p.y - origin.y).toDouble()
            val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-6)
            sumX += dx / d
            sumY += dy / d
        }
        return if (sqrt(sumX * sumX + sumY * sumY) > 1e-3) {
            atan2(-sumY, -sumX)
        } else {
            // Neighbors are exactly opposite (180°): pick perpendicular
            val dx = (placedNeighborPositions[0].x - origin.x).toDouble()
            val dy = (placedNeighborPositions[0].y - origin.y).toDouble()
            atan2(dx, -dy)
        }
    }

    private fun computeChildAngles(
        parentId: Int,
        parentPos: Offset,
        placedNbrs: List<Pair<Int, BondType>>,
        unplacedNbrs: List<Pair<Int, BondType>>,
        placedPositions: Map<Int, Offset>,
        zigzagSign: Map<Int, Int>,
        bondLength: Float
    ): List<Double> {
        val count = unplacedNbrs.size
        val placedPositionsList = placedNbrs.mapNotNull { placedPositions[it.first] }

        // Case 0: Root atom of an acyclic molecule
        if (placedPositionsList.isEmpty()) {
            return when (count) {
                1 -> listOf(Math.toRadians(-30.0))
                2 -> listOf(Math.toRadians(-30.0), Math.toRadians(210.0))
                3 -> listOf(Math.toRadians(-30.0), Math.toRadians(90.0), Math.toRadians(210.0))
                else -> List(count) { idx -> Math.toRadians(-90.0 + idx * (360.0 / count)) }
            }
        }

        // Case 1: 1 placed neighbor (chain continuation / terminal branching)
        if (placedPositionsList.size == 1) {
            val pPos = placedPositionsList[0]
            val incomingBondType = placedNbrs[0].second
            val inAngle = atan2((parentPos.y - pPos.y).toDouble(), (parentPos.x - pPos.x).toDouble())

            if (count == 1) {
                val outBondType = unplacedNbrs[0].second
                // Linear 180° geometry for alkynes, nitriles, and allenes
                if (incomingBondType == BondType.TRIPLE || outBondType == BondType.TRIPLE ||
                    (incomingBondType == BondType.DOUBLE && outBondType == BondType.DOUBLE)
                ) {
                    return listOf(inAngle)
                }

                // Textbook 120° zigzag: alternate +60° and -60° relative to incoming vector
                val sign = zigzagSign[parentId] ?: 1
                val preferred = inAngle + sign * Math.toRadians(60.0)
                val alternate = inAngle - sign * Math.toRadians(60.0)

                val prefPos = parentPos + unitOffset(preferred) * bondLength
                val altPos = parentPos + unitOffset(alternate) * bondLength
                val prefClearance = minClearanceToPlaced(prefPos, placedPositions, parentId)
                val altClearance = minClearanceToPlaced(altPos, placedPositions, parentId)

                // Respect zigzag alternation unless the preferred side collides significantly closer than alternate
                val chosen = if (prefClearance < bondLength * 0.72f && altClearance > prefClearance + 12f) {
                    alternate
                } else {
                    preferred
                }
                return listOf(chosen)
            }

            if (count == 2) {
                // Exact 120° trigonal fork: +60° and -60° relative to incoming vector
                val sign = zigzagSign[parentId] ?: 1
                val a1 = inAngle + sign * Math.toRadians(60.0)
                val a2 = inAngle - sign * Math.toRadians(60.0)
                // Assign the first (heavier) child to the side with better clearance if there is a clash
                val c1 = minClearanceToPlaced(parentPos + unitOffset(a1) * bondLength, placedPositions, parentId)
                val c2 = minClearanceToPlaced(parentPos + unitOffset(a2) * bondLength, placedPositions, parentId)
                return if (c1 < bondLength * 0.68f && c2 > c1 + 10f) listOf(a2, a1) else listOf(a1, a2)
            }

            if (count == 3) {
                // Clean 90° cross / tetrahedral 2D projection (e.g., tert-butyl, -CF3, -SO3H)
                return listOf(inAngle, inAngle + Math.toRadians(90.0), inAngle - Math.toRadians(90.0))
            }

            // 4+ unplaced children: fan evenly across the remaining 240° arc
            val spread = Math.toRadians(240.0)
            val start = inAngle - spread / 2.0
            val step = spread / (count - 1).coerceAtLeast(1)
            return List(count) { idx -> start + idx * step }
        }

        // Case 2: 2 placed neighbors (ring vertex or mid-chain atom) -> exterior angle bisector!
        if (placedPositionsList.size == 2) {
            val outward = computeOutwardAngle(parentPos, placedPositionsList)
            return when (count) {
                1 -> listOf(outward)
                2 -> listOf(outward - Math.toRadians(35.0), outward + Math.toRadians(35.0))
                else -> {
                    val spread = Math.toRadians(110.0)
                    val start = outward - spread / 2.0
                    val step = spread / (count - 1).coerceAtLeast(1)
                    List(count) { idx -> start + idx * step }
                }
            }
        }

        // Case 3: 3+ placed neighbors -> bisect the widest angular gap
        val sortedAngles = placedPositionsList
            .map { atan2((it.y - parentPos.y).toDouble(), (it.x - parentPos.x).toDouble()) }
            .sorted()

        var bestGapStart = 0.0
        var bestGapSize = -1.0
        for (k in sortedAngles.indices) {
            val a1 = sortedAngles[k]
            val a2 = if (k + 1 < sortedAngles.size) sortedAngles[k + 1] else sortedAngles[0] + 2.0 * PI
            val gap = a2 - a1
            if (gap > bestGapSize) {
                bestGapSize = gap
                bestGapStart = a1
            }
        }
        return List(count) { idx ->
            bestGapStart + bestGapSize * ((idx + 1).toDouble() / (count + 1).toDouble())
        }
    }

    private fun chooseCollisionFreePosition(
        origin: Offset,
        preferredAngle: Double,
        bondLength: Float,
        placedPositions: Map<Int, Offset>,
        ignoreAtomId: Int
    ): Offset {
        val candidateOffsetsDeg = doubleArrayOf(
            0.0, 20.0, -20.0, 40.0, -40.0, 60.0, -60.0, 90.0, -90.0, 120.0, -120.0, 150.0, -150.0
        )
        val safeThreshold = bondLength * 0.56f

        var bestPos = origin + unitOffset(preferredAngle) * bondLength
        var bestClearance = -1f

        for (deltaDeg in candidateOffsetsDeg) {
            val angle = preferredAngle + Math.toRadians(deltaDeg)
            val candidate = origin + unitOffset(angle) * bondLength
            val clearance = minClearanceToPlaced(candidate, placedPositions, ignoreAtomId)
            if (clearance >= safeThreshold) {
                return candidate
            }
            if (clearance > bestClearance) {
                bestClearance = clearance
                bestPos = candidate
            }
        }
        return bestPos
    }

    private fun minClearanceToPlaced(
        point: Offset,
        placedPositions: Map<Int, Offset>,
        ignoreAtomId: Int
    ): Float {
        var minDist = Float.MAX_VALUE
        for ((id, pos) in placedPositions) {
            if (id == ignoreAtomId) continue
            val d = (pos - point).getDistance()
            if (d < minDist) minDist = d
        }
        return minDist
    }

    /**
     * Finds an endpoint of the longest path (tree diameter) in an acyclic component so linear
     * chains lay out cleanly along the horizontal axis.
     */
    private fun findTreeDiameterStart(
        compAtoms: List<RawAtom>,
        adj: Map<Int, List<Pair<Int, BondType>>>
    ): Int {
        fun farthestFrom(start: Int): Int {
            val visited = mutableSetOf(start)
            val q = ArrayDeque<Int>()
            q.add(start)
            var last = start
            while (q.isNotEmpty()) {
                val u = q.removeFirst()
                last = u
                for ((v, _) in adj[u].orEmpty()) {
                    if (v !in visited) {
                        visited.add(v)
                        q.add(v)
                    }
                }
            }
            return last
        }
        val first = compAtoms.first().id
        val endA = farthestFrom(first)
        return endA
    }

    private fun unitOffset(angleRad: Double): Offset =
        Offset(cos(angleRad).toFloat(), sin(angleRad).toFloat())

    private fun normalizeAngle(angleRad: Double): Double {
        var a = angleRad
        while (a > PI) a -= 2.0 * PI
        while (a <= -PI) a += 2.0 * PI
        return a
    }
}
