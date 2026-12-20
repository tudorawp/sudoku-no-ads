package com.sudokunoads.app.engine

import kotlin.random.Random

/** Live randomized, 100% valid 9x9 Sudoku practice challenge for any of the 17 strategies. */
data class PracticeChallenge(
    val strategyId: String,
    val isPlacement: Boolean,
    val board: List<Int>,       // 81 entries (0 = empty)
    val solution: List<Int>,    // 81 entries (unique valid solution)
    val candidates: List<Int>,  // 81 bitmasks computed by exact Sudoku rules
    val targetCell: Int? = null,
    val targetValue: Int? = null,
    val pivotCell: Int? = null,
    val patternCells: Set<Int> = emptySet(),
    val focusDigit: Int? = null,
    val patternDigits: Set<Int> = emptySet(),
    val requiredEliminations: Map<Int, Set<Int>> = emptyMap(),
    val patternRows: Set<Int> = emptySet(),
    val patternCols: Set<Int> = emptySet(),
    val patternBoxes: Set<Int> = emptySet(),
    val fishIsColumnBased: Boolean = false,
    val unitHintType: String = "",
    val unitHintIndex: Int = -1
) {
    val totalEliminationsCount: Int
        get() = requiredEliminations.values.sumOf { it.size }
}

data class PracticeFeedback(
    val isCorrect: Boolean,
    val isCompleted: Boolean,
    val titleEn: String,
    val titleRo: String,
    val messageEn: String,
    val messageRo: String,
    val conflictCells: Set<Int> = emptySet()
)

object PracticeEngine {

    /**
     * Generates a freshly randomized, mathematically valid 9x9 Sudoku situation requiring
     * the specified strategy. Applies the full Sudoku symmetry group (digit relabeling,
     * band/row shuffles, stack/col shuffles, and optional transpose) so every round looks
     * brand-new while preserving 100% rule compliance, uniqueness, and exact technique validity.
     */
    fun generateChallenge(strategyId: String, seed: Long? = null): PracticeChallenge {
        val tmpl = PracticeTemplates.byId[strategyId]
            ?: error("Unknown strategy id: $strategyId")
        val rng = if (seed != null) Random(seed) else Random(System.nanoTime())

        // 1. Random digit bijection 1..9
        val permList = (1..9).shuffled(rng)
        val digitMap = IntArray(10) { if (it == 0) 0 else permList[it - 1] }

        // 2. Random row/band and col/stack permutations
        val bandOrder = (0..2).shuffled(rng)
        val stackOrder = (0..2).shuffled(rng)
        val rowMap = IntArray(9)
        val colMap = IntArray(9)
        for (b in 0..2) {
            val rs = (0..2).shuffled(rng)
            val cs = (0..2).shuffled(rng)
            for (k in 0..2) {
                rowMap[b * 3 + k] = bandOrder[b] * 3 + rs[k]
                colMap[b * 3 + k] = stackOrder[b] * 3 + cs[k]
            }
        }
        val transpose = rng.nextBoolean()

        fun mapCell(idx: Int): Int {
            val r = idx / 9
            val c = idx % 9
            val nr = rowMap[r]
            val nc = colMap[c]
            return if (transpose) nc * 9 + nr else nr * 9 + nc
        }

        val newBoard = MutableList(81) { 0 }
        val newSol = MutableList(81) { 0 }
        for (i in 0 until 81) {
            val ni = mapCell(i)
            newBoard[ni] = digitMap[tmpl.boardStr[i] - '0']
            newSol[ni] = digitMap[tmpl.solutionStr[i] - '0']
        }

        val candidates = SudokuEngine.computeAllCandidates(newBoard, 9, 3)

        val newTargetCell = tmpl.targetCell?.let(::mapCell)
        val newTargetValue = tmpl.targetValue?.let { digitMap[it] }
        val newPivot = tmpl.pivotCell?.let(::mapCell)
        val newPatternCells = tmpl.patternCells.map(::mapCell).toSet()
        val newFocusDigit = tmpl.focusDigit?.let { digitMap[it] }
        val newPatternDigits = tmpl.patternDigits.map { digitMap[it] }.toSet()
        val newElims = tmpl.eliminations.entries.associate { (cell, ds) ->
            mapCell(cell) to ds.map { digitMap[it] }.toSet()
        }

        // Compute dynamic unit hint type & index after symmetry + transpose
        val (newUnitType, newUnitIdx) = when (tmpl.unitHintType) {
            "row" -> {
                val nr = rowMap[tmpl.unitHintIndex]
                if (transpose) "col" to nr else "row" to nr
            }
            "col" -> {
                val nc = colMap[tmpl.unitHintIndex]
                if (transpose) "row" to nc else "col" to nc
            }
            "box" -> {
                val br = tmpl.unitHintIndex / 3
                val bc = tmpl.unitHintIndex % 3
                val nbr = bandOrder[br]
                val nbc = stackOrder[bc]
                if (transpose) "box" to (nbc * 3 + nbr) else "box" to (nbr * 3 + nbc)
            }
            else -> "" to -1
        }

        val patternRows = newPatternCells.map { it / 9 }.toSet()
        val patternCols = newPatternCells.map { it % 9 }.toSet()
        val patternBoxes = newPatternCells.map { ((it / 9) / 3) * 3 + ((it % 9) / 3) }.toSet()

        return PracticeChallenge(
            strategyId = strategyId,
            isPlacement = tmpl.isPlacement,
            board = newBoard,
            solution = newSol,
            candidates = candidates,
            targetCell = newTargetCell,
            targetValue = newTargetValue,
            pivotCell = newPivot,
            patternCells = newPatternCells,
            focusDigit = newFocusDigit,
            patternDigits = newPatternDigits,
            requiredEliminations = newElims,
            patternRows = patternRows,
            patternCols = patternCols,
            patternBoxes = patternBoxes,
            fishIsColumnBased = transpose,
            unitHintType = newUnitType,
            unitHintIndex = newUnitIdx
        )
    }

    /** Exact goal prompt shown at the top of the Practice screen (never spoils the answer!). */
    fun goalPrompt(c: PracticeChallenge, isRo: Boolean): String = when (c.strategyId) {
        "last_free_cell" -> {
            val u = unitLabel(c.unitHintType, c.unitHintIndex, isRo)
            if (isRo) "Găsește singura celulă liberă din $u și completează cifra lipsă."
            else "Find the only empty cell in $u and fill in the missing digit."
        }
        "last_possible_number" -> if (isRo)
            "Găsește celula care vede deja 8 cifre distincte (rând + coloană + bloc) și pune a 9-a cifră."
        else
            "Find the cell that already sees 8 distinct digits (row + col + box) and place the 9th digit."
        "cross_hatching" -> {
            val b = unitLabel("box", c.unitHintIndex, isRo)
            if (isRo) "Folosește încrucișarea liniilor pentru a plasa cifra ${c.targetValue} în $b."
            else "Use cross-hatching lines to place digit ${c.targetValue} in $b."
        }
        "naked_single" -> if (isRo)
            "Găsește o celulă cu un singur candidat rămas și completează valoarea corectă."
        else
            "Find a cell with only one remaining candidate and place its value."
        "hidden_single" -> {
            val b = unitLabel(c.unitHintType, c.unitHintIndex, isRo)
            if (isRo) "În $b, găsește cifra care apare într-o singură celulă și plaseaz-o acolo."
            else "In $b, find the digit that fits in only one cell and place it there."
        }
        "locked_candidates" -> if (isRo)
            "Găsește candidații blocați pentru o cifră într-un bloc și elimină-o din restul liniei (${c.totalEliminationsCount} eliminări)."
        else
            "Find the locked candidates inside a box and eliminate that digit along the line (${c.totalEliminationsCount} to remove)."
        "naked_pair" -> if (isRo)
            "Găsește perechea liberă {${c.patternDigits.sorted().joinToString(",")}} și elimină aceste cifre din restul grupului (${c.totalEliminationsCount} eliminări)."
        else
            "Spot the Naked Pair {${c.patternDigits.sorted().joinToString(",")}} and remove those digits elsewhere in the unit (${c.totalEliminationsCount} to remove)."
        "hidden_pair" -> if (isRo)
            "Găsește cele 2 celule cu perechea ascunsă și șterge ceilalți candidați din ele (${c.totalEliminationsCount} eliminări)."
        else
            "Find the 2 cells forming a Hidden Pair and remove all other candidates from them (${c.totalEliminationsCount} to remove)."
        "naked_triple" -> if (isRo)
            "Găsește tripletul liber de 3 cifre și elimină-le din celelalte celule ale grupului (${c.totalEliminationsCount} eliminări)."
        else
            "Find the Naked Triple (3 cells, 3 digits) and remove them from the other cells in the unit (${c.totalEliminationsCount} to remove)."
        "hidden_triple" -> if (isRo)
            "Găsește cele 3 celule care ascund un triplet și elimină candidații în plus din ele (${c.totalEliminationsCount} eliminări)."
        else
            "Find the 3 cells containing a Hidden Triple and remove extra candidates from them (${c.totalEliminationsCount} to remove)."
        "naked_quadruple" -> if (isRo)
            "Găsește cele 4 celule ale cvadrupletului liber și elimină cifrele lui din restul grupului (${c.totalEliminationsCount} eliminări)."
        else
            "Find the 4 cells of the Naked Quadruple and remove its digits from peers (${c.totalEliminationsCount} to remove)."
        "hidden_quadruple" -> if (isRo)
            "Găsește cele 4 celule ale cvadrupletului ascuns și elimină candidații în plus din ele (${c.totalEliminationsCount} eliminări)."
        else
            "Find the 4 cells of the Hidden Quadruple and remove extra candidates from them (${c.totalEliminationsCount} to remove)."
        "xy_wing" -> if (isRo)
            "Găsește Pivotul și cele 2 Aripi XY-Wing, apoi elimină cifra comună (${c.focusDigit}) din celulele care văd ambele aripi (${c.totalEliminationsCount} eliminări)."
        else
            "Find the XY-Wing Pivot and 2 Wings, then remove ${c.focusDigit} from cells seeing both wings (${c.totalEliminationsCount} to remove)."
        "xyz_wing" -> if (isRo)
            "Găsește Pivotul cu 3 note și cele 2 Aripi XYZ-Wing, apoi elimină ${c.focusDigit} din celulele care le văd pe toate trei (${c.totalEliminationsCount} eliminări)."
        else
            "Find the 3-note XYZ-Wing Pivot and 2 Wings, then remove ${c.focusDigit} from cells seeing all three (${c.totalEliminationsCount} to remove)."
        "x_wing" -> if (isRo)
            "Găsește tiparul X-Wing (2×2) pentru cifra ${c.focusDigit} și elimină ${c.focusDigit} din celulele afectate (${c.totalEliminationsCount} eliminări)."
        else
            "Find the X-Wing (2×2) for digit ${c.focusDigit} and remove ${c.focusDigit} from affected cells (${c.totalEliminationsCount} to remove)."
        "swordfish" -> if (isRo)
            "Găsește tiparul Swordfish (3×3) pentru cifra ${c.focusDigit} și elimină ${c.focusDigit} din liniile blocate (${c.totalEliminationsCount} eliminări)."
        else
            "Find the Swordfish (3×3) for digit ${c.focusDigit} and remove ${c.focusDigit} from locked lines (${c.totalEliminationsCount} to remove)."
        "jellyfish" -> if (isRo)
            "Găsește tiparul Jellyfish (4×4) pentru cifra ${c.focusDigit} și elimină ${c.focusDigit} din celulele rămase pe liniile blocate (${c.totalEliminationsCount} eliminări)."
        else
            "Find the Jellyfish (4×4) for digit ${c.focusDigit} and remove ${c.focusDigit} from remaining cells on the locked lines (${c.totalEliminationsCount} to remove)."
        else -> ""
    }

    /** Evaluates a user's placement attempt with rich, rule-accurate, educational feedback! */
    fun evaluatePlacement(c: PracticeChallenge, cell: Int, digit: Int): PracticeFeedback {
        val targetCell = c.targetCell ?: -1
        val targetVal = c.targetValue ?: -1
        val coord = SmartHintEngine.coordLabel(cell, 9)
        val tCoord = SmartHintEngine.coordLabel(targetCell, 9)

        if (c.board[cell] != 0) {
            return PracticeFeedback(
                isCorrect = false, isCompleted = false,
                titleEn = "Already filled",
                titleRo = "Celulă deja completată",
                messageEn = "$coord is already a given clue. Select an empty cell.",
                messageRo = "$coord este deja completată. Alege o celulă liberă.",
                conflictCells = setOf(cell)
            )
        }

        // Exact match!
        if (cell == targetCell && digit == targetVal) {
            return PracticeFeedback(
                isCorrect = true, isCompleted = true,
                titleEn = "Spot on!",
                titleRo = "Excelent!",
                messageEn = "$tCoord = $targetVal is exact! You executed this technique accurately.",
                messageRo = "$tCoord = $targetVal este exact! Ai aplicat corect această tehnică."
            )
        }

        // Check direct Sudoku rule conflict (same row, col, or box!)
        val conflict = SudokuEngine.peersOf(cell, 9, 3).firstOrNull { c.board[it] == digit }
        if (conflict != null) {
            val relEn = conflictRelation(cell, conflict, false)
            val relRo = conflictRelation(cell, conflict, true)
            val cCoord = SmartHintEngine.coordLabel(conflict, 9)
            return PracticeFeedback(
                isCorrect = false, isCompleted = false,
                titleEn = "Rule violation!",
                titleRo = "Încălcare a regulilor!",
                messageEn = "Digit $digit already exists in $cCoord ($relEn). You cannot repeat $digit in the same row, column, or 3×3 box.",
                messageRo = "Cifra $digit există deja în $cCoord ($relRo). Nu poți repeta cifra $digit pe același rând, coloană sau bloc 3×3.",
                conflictCells = setOf(cell, conflict)
            )
        }

        // Right cell, wrong digit (no direct duplicate, but violates uniqueness/solution)
        if (cell == targetCell) {
            return PracticeFeedback(
                isCorrect = false, isCompleted = false,
                titleEn = "Wrong digit",
                titleRo = "Cifră greșită",
                messageEn = "Good spot ($tCoord), but $digit isn't forced there. Check the other digits seen by $tCoord or missing in the unit.",
                messageRo = "Ai ales celula bună ($tCoord), dar $digit nu este cifra corectă. Verifică ce cifre sunt deja blocate în grup.",
                conflictCells = setOf(cell)
            )
        }

        // Wrong cell selected — explain specifically why it doesn't match the target technique!
        val candsHere = maskToList(c.candidates[cell])
        val reasonEn = when (c.strategyId) {
            "last_free_cell" -> "$coord is not inside the nearly-full unit (${unitLabel(c.unitHintType, c.unitHintIndex, false)}). Look for the unit with 8 filled cells."
            "last_possible_number" -> "$coord still allows ${candsHere.size} digits ({${candsHere.joinToString(",")}}), so it isn't down to one last possible number."
            "cross_hatching" -> "Focus on placing $targetVal inside ${unitLabel("box", c.unitHintIndex, false)} — $coord doesn't finish that box's scan."
            "naked_single" -> "$coord has ${candsHere.size} possible candidates ({${candsHere.joinToString(",")}}). A Naked Single must have strictly 1 candidate."
            "hidden_single" -> "For this exercise, look inside ${unitLabel(c.unitHintType, c.unitHintIndex, false)} for a digit with only 1 possible cell."
            else -> "$coord is not the target cell for this exercise."
        }
        val reasonRo = when (c.strategyId) {
            "last_free_cell" -> "$coord nu este în grupul aproape plin (${unitLabel(c.unitHintType, c.unitHintIndex, true)}). Caută grupul cu 8 cifre deja puse."
            "last_possible_number" -> "Celula $coord mai permite ${candsHere.size} cifre ({${candsHere.joinToString(",")}}), deci nu are o singură variantă posibilă."
            "cross_hatching" -> "Concentrează-te pe plasarea cifrei $targetVal în ${unitLabel("box", c.unitHintIndex, true)} — $coord nu este celula rămasă acolo."
            "naked_single" -> "$coord are ${candsHere.size} candidați ({${candsHere.joinToString(",")}}). Un Candidat Unic are strict 1 candidat rămas."
            "hidden_single" -> "Pentru acest exercițiu, caută în ${unitLabel(c.unitHintType, c.unitHintIndex, true)} o cifră care încape într-o singură celulă."
            else -> "$coord nu este celula țintă pentru acest exercițiu."
        }
        return PracticeFeedback(
            isCorrect = false, isCompleted = false,
            titleEn = "Not this cell",
            titleRo = "Nu este această celulă",
            messageEn = reasonEn,
            messageRo = reasonRo,
            conflictCells = setOf(cell)
        )
    }

    /** Evaluates a candidate elimination attempt with technique-specific coaching! */
    fun evaluateElimination(
        c: PracticeChallenge,
        cell: Int,
        digit: Int,
        alreadyRemoved: Map<Int, Set<Int>>
    ): PracticeFeedback {
        val coord = SmartHintEngine.coordLabel(cell, 9)
        val targetsForCell = c.requiredEliminations[cell].orEmpty()

        // Already removed
        if (digit in alreadyRemoved[cell].orEmpty()) {
            return PracticeFeedback(
                isCorrect = true, isCompleted = false,
                titleEn = "Already removed",
                titleRo = "Deja eliminat",
                messageEn = "You already removed $digit from $coord.",
                messageRo = "Ai eliminat deja cifra $digit din $coord."
            )
        }

        // Valid elimination!
        if (digit in targetsForCell) {
            val totalAfter = alreadyRemoved.values.sumOf { it.size } + 1
            val done = totalAfter >= c.totalEliminationsCount
            return PracticeFeedback(
                isCorrect = true, isCompleted = done,
                titleEn = if (done) "Technique mastered!" else "Good elimination!",
                titleRo = if (done) "Tehnică executată perfect!" else "Eliminare corectă!",
                messageEn = if (done)
                    "Removed $digit from $coord — all ${c.totalEliminationsCount} eliminations found!"
                else
                    "Correct! Removed $digit from $coord ($totalAfter/${c.totalEliminationsCount}).",
                messageRo = if (done)
                    "Ai eliminat $digit din $coord — toate cele ${c.totalEliminationsCount} eliminări găsite!"
                else
                    "Corect! Ai eliminat $digit din $coord ($totalAfter/${c.totalEliminationsCount})."
            )
        }

        // Wrong elimination — diagnose the exact reason!
        val isHiddenSubset = c.strategyId in setOf("hidden_pair", "hidden_triple", "hidden_quadruple")
        if (cell in c.patternCells && isHiddenSubset && digit in c.patternDigits) {
            return PracticeFeedback(
                isCorrect = false, isCompleted = false,
                titleEn = "Keep this digit!",
                titleRo = "Păstrează această cifră!",
                messageEn = "$digit belongs to the hidden subset {${c.patternDigits.sorted().joinToString(",")}} inside $coord. Only remove the OTHER extra candidates from these cells!",
                messageRo = "Cifra $digit face parte chiar din grupul ascuns {${c.patternDigits.sorted().joinToString(",")}} din $coord. Elimină doar CEILALȚI candidați în plus!",
                conflictCells = setOf(cell)
            )
        }

        if (cell in c.patternCells && !isHiddenSubset) {
            return PracticeFeedback(
                isCorrect = false, isCompleted = false,
                titleEn = "Part of the pattern!",
                titleRo = "Face parte din tipar!",
                messageEn = "$coord is one of the defining cells of the pattern itself — eliminations happen outside the pattern cells, never inside them.",
                messageRo = "Celula $coord face parte chiar din tipar — eliminările se fac doar din afara celulelor tiparului, nu din ele.",
                conflictCells = setOf(cell)
            )
        }

        // Would break the unique valid solution!
        if (c.solution[cell] == digit) {
            return PracticeFeedback(
                isCorrect = false, isCompleted = false,
                titleEn = "Breaks Sudoku rules!",
                titleRo = "Ar strica soluția Sudoku!",
                messageEn = "You can't eliminate $digit from $coord — it's actually the required solution digit for that cell! Double-check the pattern.",
                messageRo = "Nu poți elimina $digit din $coord — este chiar cifra corectă din soluția acestui Sudoku! Verifică din nou tiparul.",
                conflictCells = setOf(cell)
            )
        }

        // Technique-specific geometric reason
        val msgEn: String
        val msgRo: String
        when (c.strategyId) {
            "x_wing", "swordfish", "jellyfish" -> {
                val fd = c.focusDigit ?: digit
                if (digit != fd) {
                    msgEn = "This fish pattern locks digit $fd, not $digit. Only eliminate $fd."
                    msgRo = "Acest tipar blochează cifra $fd, nu cifra $digit. Elimină doar $fd."
                } else {
                    val baseLabel = if (c.fishIsColumnBased) "column" else "row"
                    val baseLabelRo = if (c.fishIsColumnBased) "coloanele" else "rândurile"
                    msgEn = "$coord is not on an affected line outside the pattern's $baseLabel set for $fd."
                    msgRo = "$coord nu se află pe o linie afectată din afara tiparului ($baseLabelRo) pentru cifra $fd."
                }
            }
            "xy_wing" -> {
                val fd = c.focusDigit ?: digit
                if (digit != fd) {
                    msgEn = "An XY-Wing only eliminates the shared wing digit ($fd), not $digit."
                    msgRo = "XY-Wing elimină doar cifra comună a aripilor ($fd), nu $digit."
                } else {
                    msgEn = "$coord does not see BOTH wing cells simultaneously, so $fd can't be eliminated here."
                    msgRo = "$coord nu vede AMBELE aripi simultan, deci $fd nu poate fi eliminat aici."
                }
            }
            "xyz_wing" -> {
                val fd = c.focusDigit ?: digit
                if (digit != fd) {
                    msgEn = "An XYZ-Wing only eliminates the digit present in all 3 cells ($fd), not $digit."
                    msgRo = "XYZ-Wing elimină doar cifra comună celor 3 celule ($fd), nu $digit."
                } else {
                    msgEn = "$coord must see the Pivot AND both Wings simultaneously to eliminate $fd."
                    msgRo = "$coord trebuie să vadă Pivotul ȘI ambele aripi simultan ca să elimini $fd."
                }
            }
            "locked_candidates" -> {
                val fd = c.focusDigit ?: digit
                msgEn = if (digit != fd)
                    "Only digit $fd is locked inside the box — you cannot remove $digit with this move."
                else
                    "$coord isn't on the same line outside the locked box, so $fd stays valid here."
                msgRo = if (digit != fd)
                    "Doar cifra $fd este blocată în bloc — nu poți elimina $digit prin această mișcare."
                else
                    "$coord nu este pe aceeași linie din afara blocului blocat, deci $fd rămâne posibil aici."
            }
            "naked_pair", "naked_triple", "naked_quadruple" -> {
                msgEn = if (digit !in c.patternDigits)
                    "$digit is not one of the locked subset digits {${c.patternDigits.sorted().joinToString(",")}}."
                else
                    "$coord is not in the same unit as the locked subset."
                msgRo = if (digit !in c.patternDigits)
                    "$digit nu face parte din cifrele blocate {${c.patternDigits.sorted().joinToString(",")}}."
                else
                    "$coord nu face parte din același rând/coloană/bloc cu grupul blocat."
            }
            else -> {
                msgEn = "This technique doesn't force eliminating $digit from $coord."
                msgRo = "Această tehnică nu permite eliminarea cifrei $digit din $coord."
            }
        }

        return PracticeFeedback(
            isCorrect = false, isCompleted = false,
            titleEn = "Wrong elimination",
            titleRo = "Eliminare greșită",
            messageEn = msgEn,
            messageRo = msgRo,
            conflictCells = setOf(cell)
        )
    }

    /** Progressive hint level 1..3 text (never spoils on level 1!). */
    fun progressiveHintText(c: PracticeChallenge, level: Int, isRo: Boolean): String = when (level) {
        1 -> when {
            c.isPlacement && c.unitHintType.isNotEmpty() -> {
                val u = unitLabel(c.unitHintType, c.unitHintIndex, isRo)
                if (isRo) "Indiciu 1: Privește cu atenție $u (evidențiat pe tablă)."
                else "Hint 1: Look closely at $u (highlighted on the board)."
            }
            c.focusDigit != null -> if (isRo)
                "Indiciu 1: Concentrează-te pe aparițiile cifrei ${c.focusDigit} (evidențiate)."
            else
                "Hint 1: Focus on candidates for digit ${c.focusDigit} (highlighted)."
            else -> if (isRo)
                "Indiciu 1: Privește grupul evidențiat pe tablă."
            else
                "Hint 1: Look at the highlighted unit on the board."
        }
        2 -> if (c.isPlacement) {
            val tv = c.targetValue
            if (isRo) "Indiciu 2: Cifra căutată este $tv — verifică unde mai încape."
            else "Hint 2: The target digit is $tv — check where it can still fit."
        } else {
            val pcs = c.patternCells.sorted().joinToString(", ") { SmartHintEngine.coordLabel(it, 9) }
            if (isRo) "Indiciu 2: Celulele tiparului sunt: $pcs (conectate pe tablă)."
            else "Hint 2: The pattern cells are: $pcs (connected on the board)."
        }
        else -> if (c.isPlacement) {
            val tc = c.targetCell?.let { SmartHintEngine.coordLabel(it, 9) } ?: ""
            if (isRo) "Indiciu 3: Pune ${c.targetValue} în celula $tc."
            else "Hint 3: Place ${c.targetValue} in cell $tc."
        } else {
            val list = c.requiredEliminations.entries.joinToString("; ") { (cell, ds) ->
                "${SmartHintEngine.coordLabel(cell, 9)}: ${ds.sorted().joinToString(",")}"
            }
            if (isRo) "Indiciu 3: Elimină din → $list"
            else "Hint 3: Eliminate from → $list"
        }
    }

    private fun unitLabel(type: String, index: Int, isRo: Boolean): String = when (type) {
        "row" -> if (isRo) "rândul R${index + 1}" else "row R${index + 1}"
        "col" -> if (isRo) "coloana C${index + 1}" else "column C${index + 1}"
        "box" -> if (isRo) "blocul ${index + 1}" else "Box ${index + 1}"
        else -> if (isRo) "tablă" else "the grid"
    }

    private fun conflictRelation(a: Int, b: Int, isRo: Boolean): String {
        val ra = a / 9; val ca = a % 9
        val rb = b / 9; val cb = b % 9
        return when {
            ra == rb -> if (isRo) "același rând R${ra + 1}" else "same row R${ra + 1}"
            ca == cb -> if (isRo) "aceeași coloană C${ca + 1}" else "same column C${ca + 1}"
            else -> if (isRo) "același bloc 3×3" else "same 3×3 box"
        }
    }

    fun maskToList(mask: Int): List<Int> = (1..9).filter { (mask and (1 shl (it - 1))) != 0 }
}
