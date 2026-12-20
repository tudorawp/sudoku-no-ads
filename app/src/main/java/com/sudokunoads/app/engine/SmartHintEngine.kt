package com.sudokunoads.app.engine

import com.sudokunoads.app.model.Difficulty
import com.sudokunoads.app.model.HintTechnique
import com.sudokunoads.app.model.SmartHintResult
import com.sudokunoads.app.model.SudokuGameState

object SmartHintEngine {

    fun findBestHint(state: SudokuGameState): SmartHintResult? {
        val n = state.gridSize
        val b = state.boxSize
        val values = state.values
        val candidates = SudokuEngine.computeAllCandidates(values, n, b)

        // Ensure there's at least one empty or wrong cell
        val targetWrong = values.indices.firstOrNull { values[it] != 0 && values[it] != state.solution[it] }
        if (targetWrong != null) {
            val sym = Difficulty.symbolFor(state.solution[targetWrong], n)
            return SmartHintResult(
                technique = HintTechnique.REVEAL_CELL,
                targetCell = targetWrong,
                value = state.solution[targetWrong],
                primaryCells = setOf(targetWrong),
                titleEn = "Fix Mistake",
                titleRo = "Corectează greșeala",
                explanationEn = "Cell ${coordLabel(targetWrong, n)} has an incorrect value. Replace it with $sym.",
                explanationRo = "Celula ${coordLabel(targetWrong, n)} are o valoare greșită. Înlocuiește-o cu $sym."
            )
        }

        val hasEmpty = values.any { it == 0 }
        if (!hasEmpty) return null

        // 1. Last Free Cell (only 1 empty cell left in a row/col/box)
        findLastFreeCell(values, n, b)?.let { return it }

        // 2. Last Possible Number / Naked Single
        findNakedSingle(values, candidates, n, b)?.let { return it }

        // 3. Hidden Single (row / col / box)
        findHiddenSingle(values, candidates, n, b)?.let { return it }

        // 4. For 9x9: deeper logical hints using user's notes if populated, else full computed candidates
        if (n == 9) {
            findLockedCandidates(candidates, state.notes)?.let { return it }
            findNakedPair(candidates, state.notes)?.let { return it }
            findHiddenPair(candidates, state.notes)?.let { return it }
            findXWing(candidates, state.notes)?.let { return it }
        }

        // Fallback: reveal an empty cell (preferring selected cell if empty, else cell with fewest candidates)
        val fallbackCell = state.selectedIndex?.takeIf { values[it] == 0 }
            ?: values.indices.filter { values[it] == 0 }
                .minByOrNull { candidates[it].countOneBits().let { c -> if (c == 0) 99 else c } }
            ?: return null
        val ans = state.solution[fallbackCell]
        val sym = Difficulty.symbolFor(ans, n)
        return SmartHintResult(
            technique = HintTechnique.REVEAL_CELL,
            targetCell = fallbackCell,
            value = ans,
            primaryCells = setOf(fallbackCell),
            titleEn = "Direct Hint",
            titleRo = "Indiciu direct",
            explanationEn = "The correct symbol for ${coordLabel(fallbackCell, n)} is $sym.",
            explanationRo = "Simbolul corect pentru ${coordLabel(fallbackCell, n)} este $sym."
        )
    }

    private fun findLastFreeCell(values: List<Int>, n: Int, b: Int): SmartHintResult? {
        val fullMask = (1 shl n) - 1
        // Rows
        for (r in 0 until n) {
            var empty = -1
            var empties = 0
            var mask = 0
            for (c in 0 until n) {
                val idx = r * n + c
                val v = values[idx]
                if (v == 0) { empty = idx; empties++ } else mask = mask or (1 shl (v - 1))
            }
            if (empties == 1) {
                val missing = Integer.numberOfTrailingZeros(fullMask and mask.inv()) + 1
                val sym = Difficulty.symbolFor(missing, n)
                val unit = (0 until n).map { r * n + it }.toSet()
                return SmartHintResult(
                    technique = HintTechnique.LAST_FREE_CELL,
                    targetCell = empty,
                    value = missing,
                    highlightedCells = unit,
                    primaryCells = setOf(empty),
                    titleEn = "Last Free Cell",
                    titleRo = "Ultima celulă liberă",
                    explanationEn = "Row ${r + 1} has only one empty cell left (${coordLabel(empty, n)}). Only $sym is missing.",
                    explanationRo = "Rândul ${r + 1} are o singură celulă liberă (${coordLabel(empty, n)}). Lipsește doar $sym."
                )
            }
        }
        // Columns
        for (c in 0 until n) {
            var empty = -1
            var empties = 0
            var mask = 0
            for (r in 0 until n) {
                val idx = r * n + c
                val v = values[idx]
                if (v == 0) { empty = idx; empties++ } else mask = mask or (1 shl (v - 1))
            }
            if (empties == 1) {
                val missing = Integer.numberOfTrailingZeros(fullMask and mask.inv()) + 1
                val sym = Difficulty.symbolFor(missing, n)
                val unit = (0 until n).map { it * n + c }.toSet()
                return SmartHintResult(
                    technique = HintTechnique.LAST_FREE_CELL,
                    targetCell = empty,
                    value = missing,
                    highlightedCells = unit,
                    primaryCells = setOf(empty),
                    titleEn = "Last Free Cell",
                    titleRo = "Ultima celulă liberă",
                    explanationEn = "Column ${c + 1} has only one empty cell left (${coordLabel(empty, n)}). Only $sym is missing.",
                    explanationRo = "Coloana ${c + 1} are o singură celulă liberă (${coordLabel(empty, n)}). Lipsește doar $sym."
                )
            }
        }
        // Boxes
        for (bx in 0 until n) {
            val br = (bx / b) * b
            val bc = (bx % b) * b
            var empty = -1
            var empties = 0
            var mask = 0
            val unit = mutableSetOf<Int>()
            for (dr in 0 until b) {
                for (dc in 0 until b) {
                    val idx = (br + dr) * n + (bc + dc)
                    unit.add(idx)
                    val v = values[idx]
                    if (v == 0) { empty = idx; empties++ } else mask = mask or (1 shl (v - 1))
                }
            }
            if (empties == 1) {
                val missing = Integer.numberOfTrailingZeros(fullMask and mask.inv()) + 1
                val sym = Difficulty.symbolFor(missing, n)
                return SmartHintResult(
                    technique = HintTechnique.LAST_FREE_CELL,
                    targetCell = empty,
                    value = missing,
                    highlightedCells = unit,
                    primaryCells = setOf(empty),
                    titleEn = "Last Free Cell",
                    titleRo = "Ultima celulă liberă",
                    explanationEn = "Box ${bx + 1} has only one empty cell left (${coordLabel(empty, n)}). Only $sym is missing.",
                    explanationRo = "Blocul ${bx + 1} are o singură celulă liberă (${coordLabel(empty, n)}). Lipsește doar $sym."
                )
            }
        }
        return null
    }

    private fun findNakedSingle(values: List<Int>, candidates: List<Int>, n: Int, b: Int): SmartHintResult? {
        for (i in values.indices) {
            if (values[i] != 0) continue
            val mask = candidates[i]
            if (mask.countOneBits() == 1) {
                val d = Integer.numberOfTrailingZeros(mask) + 1
                val sym = Difficulty.symbolFor(d, n)
                val peers = SudokuEngine.peersOf(i, n, b).filter { values[it] != 0 }.toSet()
                return SmartHintResult(
                    technique = HintTechnique.NAKED_SINGLE,
                    targetCell = i,
                    value = d,
                    highlightedCells = peers,
                    primaryCells = setOf(i),
                    titleEn = "Naked Single",
                    titleRo = "Candidat unic",
                    explanationEn = "All other symbols already appear in the row, column, or box of ${coordLabel(i, n)}, so only $sym can fit here.",
                    explanationRo = "Toate celelalte simboluri apar deja pe rândul, coloana sau blocul celulei ${coordLabel(i, n)}, deci doar $sym încape aici."
                )
            }
        }
        return null
    }

    private fun findHiddenSingle(values: List<Int>, candidates: List<Int>, n: Int, b: Int): SmartHintResult? {
        for (d in 1..n) {
            val bit = 1 shl (d - 1)
            val sym = Difficulty.symbolFor(d, n)
            // Boxes first (most intuitive visually!)
            for (bx in 0 until n) {
                val br = (bx / b) * b
                val bc = (bx % b) * b
                var found = -1
                var count = 0
                val unit = mutableSetOf<Int>()
                for (dr in 0 until b) {
                    for (dc in 0 until b) {
                        val idx = (br + dr) * n + (bc + dc)
                        unit.add(idx)
                        if (values[idx] == 0 && (candidates[idx] and bit) != 0) {
                            found = idx
                            count++
                        }
                    }
                }
                if (count == 1) {
                    val blockers = SudokuEngine.peersOf(found, n, b).filter { values[it] == d }.toSet()
                    return SmartHintResult(
                        technique = HintTechnique.HIDDEN_SINGLE,
                        targetCell = found,
                        value = d,
                        highlightedCells = unit + blockers,
                        primaryCells = setOf(found),
                        titleEn = "Hidden Single",
                        titleRo = "Ascuns unic",
                        explanationEn = "In Box ${bx + 1}, cell ${coordLabel(found, n)} is the only cell where $sym can go.",
                        explanationRo = "În blocul ${bx + 1}, celula ${coordLabel(found, n)} este singurul loc unde poate merge $sym."
                    )
                }
            }
            // Rows
            for (r in 0 until n) {
                var found = -1
                var count = 0
                for (c in 0 until n) {
                    val idx = r * n + c
                    if (values[idx] == 0 && (candidates[idx] and bit) != 0) {
                        found = idx
                        count++
                    }
                }
                if (count == 1) {
                    val unit = (0 until n).map { r * n + it }.toSet()
                    return SmartHintResult(
                        technique = HintTechnique.HIDDEN_SINGLE,
                        targetCell = found,
                        value = d,
                        highlightedCells = unit,
                        primaryCells = setOf(found),
                        titleEn = "Hidden Single",
                        titleRo = "Ascuns unic",
                        explanationEn = "In Row ${r + 1}, cell ${coordLabel(found, n)} is the only place left for $sym.",
                        explanationRo = "Pe rândul ${r + 1}, celula ${coordLabel(found, n)} este singurul loc rămas pentru $sym."
                    )
                }
            }
            // Columns
            for (c in 0 until n) {
                var found = -1
                var count = 0
                for (r in 0 until n) {
                    val idx = r * n + c
                    if (values[idx] == 0 && (candidates[idx] and bit) != 0) {
                        found = idx
                        count++
                    }
                }
                if (count == 1) {
                    val unit = (0 until n).map { it * n + c }.toSet()
                    return SmartHintResult(
                        technique = HintTechnique.HIDDEN_SINGLE,
                        targetCell = found,
                        value = d,
                        highlightedCells = unit,
                        primaryCells = setOf(found),
                        titleEn = "Hidden Single",
                        titleRo = "Ascuns unic",
                        explanationEn = "In Column ${c + 1}, cell ${coordLabel(found, n)} is the only place left for $sym.",
                        explanationRo = "Pe coloana ${c + 1}, celula ${coordLabel(found, n)} este singurul loc rămas pentru $sym."
                    )
                }
            }
        }
        return null
    }

    private fun findLockedCandidates(candidates: List<Int>, userNotes: List<Int>): SmartHintResult? {
        for (bx in 0 until 9) {
            val br = (bx / 3) * 3
            val bc = (bx % 3) * 3
            for (d in 1..9) {
                val bit = 1 shl (d - 1)
                val cells = mutableListOf<Int>()
                for (dr in 0 until 3) {
                    for (dc in 0 until 3) {
                        val idx = (br + dr) * 9 + (bc + dc)
                        if ((candidates[idx] and bit) != 0) cells.add(idx)
                    }
                }
                if (cells.size in 2..3) {
                    val rows = cells.map { it / 9 }.toSet()
                    if (rows.size == 1) {
                        val r = rows.first()
                        val elims = (0 until 9)
                            .map { r * 9 + it }
                            .filter { it !in cells && (candidates[it] and bit) != 0 && (userNotes[it] == 0 || (userNotes[it] and bit) != 0) }
                        if (elims.isNotEmpty()) {
                            return SmartHintResult(
                                technique = HintTechnique.LOCKED_CANDIDATES,
                                targetCell = cells.first(),
                                eliminations = elims.associateWith { listOf(d) },
                                highlightedCells = elims.toSet(),
                                primaryCells = cells.toSet(),
                                titleEn = "Locked Candidates",
                                titleRo = "Candidați blocați",
                                explanationEn = "In Box ${bx + 1}, $d is confined to Row ${r + 1}. Eliminate $d from the rest of Row ${r + 1}.",
                                explanationRo = "În blocul ${bx + 1}, cifra $d este limitată la rândul ${r + 1}. Elimină $d din restul rândului."
                            )
                        }
                    }
                    val cols = cells.map { it % 9 }.toSet()
                    if (cols.size == 1) {
                        val c = cols.first()
                        val elims = (0 until 9)
                            .map { it * 9 + c }
                            .filter { it !in cells && (candidates[it] and bit) != 0 && (userNotes[it] == 0 || (userNotes[it] and bit) != 0) }
                        if (elims.isNotEmpty()) {
                            return SmartHintResult(
                                technique = HintTechnique.LOCKED_CANDIDATES,
                                targetCell = cells.first(),
                                eliminations = elims.associateWith { listOf(d) },
                                highlightedCells = elims.toSet(),
                                primaryCells = cells.toSet(),
                                titleEn = "Locked Candidates",
                                titleRo = "Candidați blocați",
                                explanationEn = "In Box ${bx + 1}, $d is confined to Column ${c + 1}. Eliminate $d from the rest of Column ${c + 1}.",
                                explanationRo = "În blocul ${bx + 1}, cifra $d este limitată la coloana ${c + 1}. Elimină $d din restul coloanei."
                            )
                        }
                    }
                }
            }
        }
        return null
    }

    private fun findNakedPair(candidates: List<Int>, userNotes: List<Int>): SmartHintResult? {
        for (unit in allUnits9x9()) {
            val pairCells = unit.filter { candidates[it].countOneBits() == 2 }
            for (i in 0 until pairCells.size) {
                for (j in i + 1 until pairCells.size) {
                    val a = pairCells[i]
                    val b = pairCells[j]
                    val mask = candidates[a]
                    if (mask == candidates[b]) {
                        val digits = maskToDigits(mask, 9)
                        val elims = mutableMapOf<Int, List<Int>>()
                        for (cell in unit) {
                            if (cell == a || cell == b) continue
                            val overlap = candidates[cell] and mask
                            if (overlap != 0) {
                                val relevant = if (userNotes[cell] == 0) overlap else (overlap and userNotes[cell])
                                if (relevant != 0) elims[cell] = maskToDigits(relevant, 9)
                            }
                        }
                        if (elims.isNotEmpty()) {
                            return SmartHintResult(
                                technique = HintTechnique.NAKED_PAIR,
                                targetCell = a,
                                eliminations = elims,
                                highlightedCells = elims.keys,
                                primaryCells = setOf(a, b),
                                titleEn = "Naked Pair",
                                titleRo = "Pereche liberă",
                                explanationEn = "Cells ${coordLabel(a, 9)} and ${coordLabel(b, 9)} can only be ${digits.joinToString("/")}. Remove these from their shared peers.",
                                explanationRo = "Celulele ${coordLabel(a, 9)} și ${coordLabel(b, 9)} pot conține doar ${digits.joinToString("/")}. Elimină-le din celelalte celule ale grupului."
                            )
                        }
                    }
                }
            }
        }
        return null
    }

    private fun findHiddenPair(candidates: List<Int>, userNotes: List<Int>): SmartHintResult? {
        for (unit in allUnits9x9()) {
            val digitPositions = Array(10) { mutableListOf<Int>() }
            for (cell in unit) {
                val m = candidates[cell]
                for (d in 1..9) {
                    if ((m and (1 shl (d - 1))) != 0) digitPositions[d].add(cell)
                }
            }
            for (d1 in 1..9) {
                if (digitPositions[d1].size != 2) continue
                for (d2 in d1 + 1..9) {
                    if (digitPositions[d2] == digitPositions[d1]) {
                        val a = digitPositions[d1][0]
                        val b = digitPositions[d1][1]
                        val keepMask = (1 shl (d1 - 1)) or (1 shl (d2 - 1))
                        val elims = mutableMapOf<Int, List<Int>>()
                        for (cell in listOf(a, b)) {
                            val extra = candidates[cell] and keepMask.inv()
                            val relevant = if (userNotes[cell] == 0) extra else (extra and userNotes[cell])
                            if (relevant != 0) elims[cell] = maskToDigits(relevant, 9)
                        }
                        if (elims.isNotEmpty()) {
                            return SmartHintResult(
                                technique = HintTechnique.HIDDEN_PAIR,
                                targetCell = a,
                                eliminations = elims,
                                highlightedCells = elims.keys,
                                primaryCells = setOf(a, b),
                                titleEn = "Hidden Pair",
                                titleRo = "Pereche ascunsă",
                                explanationEn = "$d1 and $d2 only fit in ${coordLabel(a, 9)} and ${coordLabel(b, 9)}, so other candidates can be removed from those two cells.",
                                explanationRo = "$d1 și $d2 încap doar în ${coordLabel(a, 9)} și ${coordLabel(b, 9)}, deci poți elimina ceilalți candidați din ele."
                            )
                        }
                    }
                }
            }
        }
        return null
    }

    private fun findXWing(candidates: List<Int>, userNotes: List<Int>): SmartHintResult? {
        for (d in 1..9) {
            val bit = 1 shl (d - 1)
            val rowPairs = mutableListOf<Pair<Int, List<Int>>>()
            for (r in 0 until 9) {
                val cols = (0 until 9).filter { (candidates[r * 9 + it] and bit) != 0 }
                if (cols.size == 2) rowPairs.add(r to cols)
            }
            for (i in 0 until rowPairs.size) {
                for (j in i + 1 until rowPairs.size) {
                    if (rowPairs[i].second == rowPairs[j].second) {
                        val r1 = rowPairs[i].first
                        val r2 = rowPairs[j].first
                        val c1 = rowPairs[i].second[0]
                        val c2 = rowPairs[i].second[1]
                        val corners = setOf(r1 * 9 + c1, r1 * 9 + c2, r2 * 9 + c1, r2 * 9 + c2)
                        val elims = mutableMapOf<Int, List<Int>>()
                        for (c in listOf(c1, c2)) {
                            for (r in 0 until 9) {
                                if (r == r1 || r == r2) continue
                                val idx = r * 9 + c
                                if ((candidates[idx] and bit) != 0 && (userNotes[idx] == 0 || (userNotes[idx] and bit) != 0)) {
                                    elims[idx] = listOf(d)
                                }
                            }
                        }
                        if (elims.isNotEmpty()) {
                            return SmartHintResult(
                                technique = HintTechnique.X_WING,
                                targetCell = corners.first(),
                                eliminations = elims,
                                highlightedCells = elims.keys,
                                primaryCells = corners,
                                titleEn = "X-Wing",
                                titleRo = "X-Wing",
                                explanationEn = "Digit $d forms an X-Wing on rows ${r1 + 1}/${r2 + 1} and columns ${c1 + 1}/${c2 + 1}. Eliminate $d from other cells in those columns.",
                                explanationRo = "Cifra $d formează un X-Wing pe rândurile ${r1 + 1}/${r2 + 1} și coloanele ${c1 + 1}/${c2 + 1}. Elimină $d din restul acestor coloane."
                            )
                        }
                    }
                }
            }
        }
        return null
    }

    private fun allUnits9x9(): List<List<Int>> {
        val units = ArrayList<List<Int>>(27)
        for (r in 0 until 9) units.add((0 until 9).map { r * 9 + it })
        for (c in 0 until 9) units.add((0 until 9).map { it * 9 + c })
        for (bx in 0 until 9) {
            val br = (bx / 3) * 3
            val bc = (bx % 3) * 3
            val cells = mutableListOf<Int>()
            for (dr in 0 until 3) for (dc in 0 until 3) cells.add((br + dr) * 9 + (bc + dc))
            units.add(cells)
        }
        return units
    }

    private fun maskToDigits(mask: Int, n: Int): List<Int> {
        val out = mutableListOf<Int>()
        for (d in 1..n) if ((mask and (1 shl (d - 1))) != 0) out.add(d)
        return out
    }

    fun coordLabel(index: Int, n: Int): String {
        val r = index / n + 1
        val c = index % n + 1
        return "R${r}C${c}"
    }
}
