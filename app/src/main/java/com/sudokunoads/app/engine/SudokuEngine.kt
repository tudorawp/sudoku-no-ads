package com.sudokunoads.app.engine

import com.sudokunoads.app.model.Difficulty
import com.sudokunoads.app.model.SudokuGameState
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import kotlin.random.Random

object SudokuEngine {

    /**
     * Generates a fresh Sudoku game for the given difficulty.
     * For 9x9 puzzles, checks uniqueness via bitmask solver.
     * For 16x16 puzzles, uses canonical base + full symmetry/symbol permutations + clue carving.
     */
    fun generateGame(
        difficulty: Difficulty,
        seed: Long? = null,
        isDaily: Boolean = false,
        dailyDateKey: String? = null,
        lightningDefault: Boolean = false
    ): SudokuGameState {
        val random = if (seed != null) Random(seed) else Random(System.nanoTime() xor UUID.randomUUID().mostSignificantBits)
        val (puzzle, solution) = if (difficulty.is16x16) {
            generate16x16(random)
        } else {
            generate9x9(difficulty, random)
        }
        val emptyCount = puzzle.count { it == 0 }
        return SudokuGameState(
            id = if (isDaily && dailyDateKey != null) "daily_$dailyDateKey" else UUID.randomUUID().toString(),
            difficulty = difficulty,
            gridSize = difficulty.gridSize,
            boxSize = difficulty.boxSize,
            puzzle = puzzle,
            solution = solution,
            values = puzzle.toList(),
            notes = List(difficulty.totalCells) { 0 },
            lightningMode = lightningDefault,
            initialEmptyCount = emptyCount,
            isDaily = isDaily,
            dailyDateKey = dailyDateKey
        )
    }

    fun difficultyForDailyDate(date: LocalDate): Difficulty {
        return when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> Difficulty.EASY
            DayOfWeek.TUESDAY -> Difficulty.MEDIUM
            DayOfWeek.WEDNESDAY -> Difficulty.EASY
            DayOfWeek.THURSDAY -> Difficulty.MEDIUM
            DayOfWeek.FRIDAY -> Difficulty.HARD
            DayOfWeek.SATURDAY -> Difficulty.HARD
            DayOfWeek.SUNDAY -> Difficulty.EXPERT
        }
    }

    fun generateDailyGame(date: LocalDate, lightningDefault: Boolean = false): SudokuGameState {
        val dateKey = "%04d-%02d-%02d".format(date.year, date.monthValue, date.dayOfMonth)
        val seed = (date.year * 10000L + date.monthValue * 100L + date.dayOfMonth) * 7919L + 104729L
        val difficulty = difficultyForDailyDate(date)
        return generateGame(
            difficulty = difficulty,
            seed = seed,
            isDaily = true,
            dailyDateKey = dateKey,
            lightningDefault = lightningDefault
        )
    }

    // --- 9x9 Generator & Unique Solver ---

    private fun generate9x9(difficulty: Difficulty, random: Random): Pair<List<Int>, List<Int>> {
        val solution = IntArray(81)
        val rowMask = IntArray(9)
        val colMask = IntArray(9)
        val boxMask = IntArray(9)
        fillBoard9x9(solution, rowMask, colMask, boxMask, random)

        val targetGivens = when (difficulty) {
            Difficulty.FAST -> random.nextInt(48, 53)
            Difficulty.BEGINNER -> random.nextInt(42, 46)
            Difficulty.EASY -> random.nextInt(36, 40)
            Difficulty.MEDIUM -> random.nextInt(31, 35)
            Difficulty.HARD -> random.nextInt(25, 29)
            Difficulty.EXPERT -> random.nextInt(23, 27)
            Difficulty.EXTREME -> random.nextInt(22, 26)
            Difficulty.HEX_16 -> 130
        }

        val puzzle = solution.copyOf()
        val deadlineNanos = System.nanoTime() + 180_000_000L // 180 ms cap for snappy UX

        // Try symmetric pair removal first for pleasing classic layouts
        val firstHalfIndices = (0 until 40).shuffled(random)
        var givens = 81
        for (idx in firstHalfIndices) {
            if (givens <= targetGivens) break
            if (System.nanoTime() > deadlineNanos) break
            val sym = 80 - idx
            val savedA = puzzle[idx]
            val savedB = puzzle[sym]
            if (savedA == 0) continue

            puzzle[idx] = 0
            puzzle[sym] = 0
            if (countSolutions9x9(puzzle, limit = 2) == 1) {
                givens -= 2
            } else {
                puzzle[idx] = savedA
                puzzle[sym] = savedB
            }
        }

        // Single-cell refinement pass if we need more blanks for Hard/Expert/Extreme
        if (givens > targetGivens) {
            val remaining = (0 until 81).filter { puzzle[it] != 0 }.shuffled(random)
            for (idx in remaining) {
                if (givens <= targetGivens) break
                if (System.nanoTime() > deadlineNanos + 120_000_000L) break
                val saved = puzzle[idx]
                puzzle[idx] = 0
                if (countSolutions9x9(puzzle, limit = 2) == 1) {
                    givens--
                } else {
                    puzzle[idx] = saved
                }
            }
        }

        return puzzle.toList() to solution.toList()
    }

    private fun fillBoard9x9(
        board: IntArray,
        rowMask: IntArray,
        colMask: IntArray,
        boxMask: IntArray,
        random: Random
    ): Boolean {
        // Pick empty cell with Minimum Remaining Values (MRV)
        var bestCell = -1
        var bestMask = 0
        var bestCount = 10
        for (i in 0 until 81) {
            if (board[i] != 0) continue
            val r = i / 9
            val c = i % 9
            val b = (r / 3) * 3 + (c / 3)
            val avail = 0x1FF and (rowMask[r] or colMask[c] or boxMask[b]).inv()
            val cnt = avail.countOneBits()
            if (cnt == 0) return false
            if (cnt < bestCount) {
                bestCount = cnt
                bestCell = i
                bestMask = avail
                if (cnt == 1) break
            }
        }
        if (bestCell == -1) return true

        val r = bestCell / 9
        val c = bestCell % 9
        val b = (r / 3) * 3 + (c / 3)
        val candidates = ArrayList<Int>(9)
        for (d in 1..9) {
            if ((bestMask and (1 shl (d - 1))) != 0) candidates.add(d)
        }
        candidates.shuffle(random)

        for (d in candidates) {
            val bit = 1 shl (d - 1)
            board[bestCell] = d
            rowMask[r] = rowMask[r] or bit
            colMask[c] = colMask[c] or bit
            boxMask[b] = boxMask[b] or bit
            if (fillBoard9x9(board, rowMask, colMask, boxMask, random)) return true
            board[bestCell] = 0
            rowMask[r] = rowMask[r] xor bit
            colMask[c] = colMask[c] xor bit
            boxMask[b] = boxMask[b] xor bit
        }
        return false
    }

    fun countSolutions9x9(puzzle: IntArray, limit: Int = 2): Int {
        val board = puzzle.copyOf()
        val rowMask = IntArray(9)
        val colMask = IntArray(9)
        val boxMask = IntArray(9)
        for (i in 0 until 81) {
            val v = board[i]
            if (v != 0) {
                val r = i / 9
                val c = i % 9
                val b = (r / 3) * 3 + (c / 3)
                val bit = 1 shl (v - 1)
                if (((rowMask[r] or colMask[c] or boxMask[b]) and bit) != 0) return 0
                rowMask[r] = rowMask[r] or bit
                colMask[c] = colMask[c] or bit
                boxMask[b] = boxMask[b] or bit
            }
        }
        val counter = intArrayOf(0)
        solveCount9x9(board, rowMask, colMask, boxMask, limit, counter)
        return counter[0]
    }

    private fun solveCount9x9(
        board: IntArray,
        rowMask: IntArray,
        colMask: IntArray,
        boxMask: IntArray,
        limit: Int,
        counter: IntArray
    ) {
        if (counter[0] >= limit) return
        var bestCell = -1
        var bestMask = 0
        var bestCount = 10
        for (i in 0 until 81) {
            if (board[i] != 0) continue
            val r = i / 9
            val c = i % 9
            val b = (r / 3) * 3 + (c / 3)
            val avail = 0x1FF and (rowMask[r] or colMask[c] or boxMask[b]).inv()
            val cnt = avail.countOneBits()
            if (cnt == 0) return
            if (cnt < bestCount) {
                bestCount = cnt
                bestCell = i
                bestMask = avail
                if (cnt == 1) break
            }
        }
        if (bestCell == -1) {
            counter[0]++
            return
        }
        val r = bestCell / 9
        val c = bestCell % 9
        val b = (r / 3) * 3 + (c / 3)
        var mask = bestMask
        while (mask != 0) {
            val bit = mask and -mask
            mask = mask xor bit
            val d = Integer.numberOfTrailingZeros(bit) + 1
            board[bestCell] = d
            rowMask[r] = rowMask[r] or bit
            colMask[c] = colMask[c] or bit
            boxMask[b] = boxMask[b] or bit
            solveCount9x9(board, rowMask, colMask, boxMask, limit, counter)
            board[bestCell] = 0
            rowMask[r] = rowMask[r] xor bit
            colMask[c] = colMask[c] xor bit
            boxMask[b] = boxMask[b] xor bit
            if (counter[0] >= limit) return
        }
    }

    // --- 16x16 Generator (canonical + full group shuffles + propagation-solvable carving) ---

    private fun generate16x16(random: Random): Pair<List<Int>, List<Int>> {
        val n = 16
        val b = 4
        // Valid 16x16 canonical Sudoku base: ((r * b) + (r / b) + c) % n + 1
        val symPerm = (1..n).shuffled(random)
        val bandOrder = (0 until b).shuffled(random)
        val stackOrder = (0 until b).shuffled(random)
        val rowMap = IntArray(n)
        val colMap = IntArray(n)
        for (band in 0 until b) {
            val rowsInBand = (0 until b).shuffled(random)
            for (i in 0 until b) {
                rowMap[band * b + i] = bandOrder[band] * b + rowsInBand[i]
            }
        }
        for (stack in 0 until b) {
            val colsInStack = (0 until b).shuffled(random)
            for (i in 0 until b) {
                colMap[stack * b + i] = stackOrder[stack] * b + colsInStack[i]
            }
        }
        val transpose = random.nextBoolean()

        val solution = IntArray(n * n)
        for (r in 0 until n) {
            for (c in 0 until n) {
                val sr = if (transpose) colMap[c] else rowMap[r]
                val sc = if (transpose) rowMap[r] else colMap[c]
                val baseVal = (sr * b + (sr / b) + sc) % n
                solution[r * n + c] = symPerm[baseVal]
            }
        }

        val targetEmpty = 126 // Matches classic 16x16 0/126 empty cells (130 givens)
        val puzzle = solution.copyOf()
        val halfIndices = (0 until 128).shuffled(random)
        var empty = 0
        for (idx in halfIndices) {
            if (empty >= targetEmpty) break
            val sym = 255 - idx
            val savedA = puzzle[idx]
            val savedB = puzzle[sym]
            puzzle[idx] = 0
            puzzle[sym] = 0
            if (canSolveByBasicPropagation(puzzle, n, b)) {
                empty += 2
            } else {
                puzzle[idx] = savedA
                puzzle[sym] = savedB
            }
        }
        // If basic singles alone stopped short of 126 blanks, gently open a few more singles/pairs
        if (empty < 110) {
            val others = (0 until 256).filter { puzzle[it] != 0 }.shuffled(random)
            for (idx in others) {
                if (empty >= 116) break
                val saved = puzzle[idx]
                puzzle[idx] = 0
                if (canSolveByBasicPropagation(puzzle, n, b)) {
                    empty++
                } else {
                    puzzle[idx] = saved
                }
            }
        }
        return puzzle.toList() to solution.toList()
    }

    /**
     * Checks whether a puzzle can be solved cleanly via Naked Singles + Hidden Singles
     * (guarantees 16x16 puzzles are uniquely determined and enjoyable without guessing).
     */
    fun canSolveByBasicPropagation(puzzle: IntArray, n: Int, b: Int): Boolean {
        val board = puzzle.copyOf()
        val fullMask = (1 shl n) - 1
        val rowMask = IntArray(n)
        val colMask = IntArray(n)
        val boxMask = IntArray(n)
        var remaining = 0
        for (i in 0 until n * n) {
            val v = board[i]
            if (v == 0) {
                remaining++
            } else {
                val r = i / n
                val c = i % n
                val bx = (r / b) * b + (c / b)
                val bit = 1 shl (v - 1)
                rowMask[r] = rowMask[r] or bit
                colMask[c] = colMask[c] or bit
                boxMask[bx] = boxMask[bx] or bit
            }
        }

        while (remaining > 0) {
            var progressed = false
            // 1. Naked singles
            for (i in 0 until n * n) {
                if (board[i] != 0) continue
                val r = i / n
                val c = i % n
                val bx = (r / b) * b + (c / b)
                val avail = fullMask and (rowMask[r] or colMask[c] or boxMask[bx]).inv()
                if (avail == 0) return false
                if (avail.countOneBits() == 1) {
                    val d = Integer.numberOfTrailingZeros(avail) + 1
                    board[i] = d
                    rowMask[r] = rowMask[r] or avail
                    colMask[c] = colMask[c] or avail
                    boxMask[bx] = boxMask[bx] or avail
                    remaining--
                    progressed = true
                }
            }
            if (progressed) continue

            // 2. Hidden singles in rows, cols, boxes
            for (d in 1..n) {
                val bit = 1 shl (d - 1)
                // Rows
                for (r in 0 until n) {
                    if ((rowMask[r] and bit) != 0) continue
                    var found = -1
                    var count = 0
                    for (c in 0 until n) {
                        val idx = r * n + c
                        if (board[idx] != 0) continue
                        val bx = (r / b) * b + (c / b)
                        if (((colMask[c] or boxMask[bx]) and bit) == 0) {
                            found = idx
                            count++
                            if (count > 1) break
                        }
                    }
                    if (count == 0) return false
                    if (count == 1) {
                        val c = found % n
                        val bx = (r / b) * b + (c / b)
                        board[found] = d
                        rowMask[r] = rowMask[r] or bit
                        colMask[c] = colMask[c] or bit
                        boxMask[bx] = boxMask[bx] or bit
                        remaining--
                        progressed = true
                    }
                }
                // Cols
                for (c in 0 until n) {
                    if ((colMask[c] and bit) != 0) continue
                    var found = -1
                    var count = 0
                    for (r in 0 until n) {
                        val idx = r * n + c
                        if (board[idx] != 0) continue
                        val bx = (r / b) * b + (c / b)
                        if (((rowMask[r] or boxMask[bx]) and bit) == 0) {
                            found = idx
                            count++
                            if (count > 1) break
                        }
                    }
                    if (count == 0) return false
                    if (count == 1) {
                        val r = found / n
                        val bx = (r / b) * b + (c / b)
                        board[found] = d
                        rowMask[r] = rowMask[r] or bit
                        colMask[c] = colMask[c] or bit
                        boxMask[bx] = boxMask[bx] or bit
                        remaining--
                        progressed = true
                    }
                }
                // Boxes
                for (bx in 0 until n) {
                    if ((boxMask[bx] and bit) != 0) continue
                    val br = (bx / b) * b
                    val bc = (bx % b) * b
                    var found = -1
                    var count = 0
                    for (dr in 0 until b) {
                        for (dc in 0 until b) {
                            val r = br + dr
                            val c = bc + dc
                            val idx = r * n + c
                            if (board[idx] != 0) continue
                            if (((rowMask[r] or colMask[c]) and bit) == 0) {
                                found = idx
                                count++
                                if (count > 1) break
                            }
                        }
                        if (count > 1) break
                    }
                    if (count == 0) return false
                    if (count == 1) {
                        val r = found / n
                        val c = found % n
                        board[found] = d
                        rowMask[r] = rowMask[r] or bit
                        colMask[c] = colMask[c] or bit
                        boxMask[bx] = boxMask[bx] or bit
                        remaining--
                        progressed = true
                    }
                }
            }
            if (!progressed) return false
        }
        return true
    }

    // --- Board / Peer Utilities ---

    fun peersOf(index: Int, n: Int, b: Int): List<Int> {
        val r = index / n
        val c = index % n
        val br = (r / b) * b
        val bc = (c / b) * b
        val out = LinkedHashSet<Int>(n * 3)
        for (i in 0 until n) {
            out.add(r * n + i)
            out.add(i * n + c)
        }
        for (dr in 0 until b) {
            for (dc in 0 until b) {
                out.add((br + dr) * n + (bc + dc))
            }
        }
        out.remove(index)
        return out.toList()
    }

    fun isSameUnit(a: Int, bIdx: Int, n: Int, boxSize: Int): Boolean {
        val ra = a / n
        val ca = a % n
        val rb = bIdx / n
        val cb = bIdx % n
        return ra == rb || ca == cb || (ra / boxSize == rb / boxSize && ca / boxSize == cb / boxSize)
    }

    fun computeAllCandidates(values: List<Int>, n: Int, b: Int): List<Int> {
        val fullMask = (1 shl n) - 1
        val rowMask = IntArray(n)
        val colMask = IntArray(n)
        val boxMask = IntArray(n)
        for (i in values.indices) {
            val v = values[i]
            if (v in 1..n) {
                val r = i / n
                val c = i % n
                val bx = (r / b) * b + (c / b)
                val bit = 1 shl (v - 1)
                rowMask[r] = rowMask[r] or bit
                colMask[c] = colMask[c] or bit
                boxMask[bx] = boxMask[bx] or bit
            }
        }
        return List(n * n) { i ->
            if (values[i] != 0) {
                0
            } else {
                val r = i / n
                val c = i % n
                val bx = (r / b) * b + (c / b)
                fullMask and (rowMask[r] or colMask[c] or boxMask[bx]).inv()
            }
        }
    }

    fun isValidBoard(board: List<Int>, n: Int, b: Int): Boolean {
        if (board.size != n * n) return false
        val expected = (1 shl n) - 1
        for (r in 0 until n) {
            var mask = 0
            for (c in 0 until n) {
                val v = board[r * n + c]
                if (v !in 1..n) return false
                mask = mask or (1 shl (v - 1))
            }
            if (mask != expected) return false
        }
        for (c in 0 until n) {
            var mask = 0
            for (r in 0 until n) {
                val v = board[r * n + c]
                mask = mask or (1 shl (v - 1))
            }
            if (mask != expected) return false
        }
        for (bx in 0 until n) {
            val br = (bx / b) * b
            val bc = (bx % b) * b
            var mask = 0
            for (dr in 0 until b) {
                for (dc in 0 until b) {
                    val v = board[(br + dr) * n + (bc + dc)]
                    mask = mask or (1 shl (v - 1))
                }
            }
            if (mask != expected) return false
        }
        return true
    }

    fun completedUnitsForCell(values: List<Int>, solution: List<Int>, index: Int, n: Int, b: Int): Set<Int> {
        val highlighted = mutableSetOf<Int>()
        val r = index / n
        val c = index % n
        val br = (r / b) * b
        val bc = (c / b) * b

        if ((0 until n).all { col -> values[r * n + col] == solution[r * n + col] }) {
            for (col in 0 until n) highlighted.add(r * n + col)
        }
        if ((0 until n).all { row -> values[row * n + c] == solution[row * n + c] }) {
            for (row in 0 until n) highlighted.add(row * n + c)
        }
        var boxOk = true
        for (dr in 0 until b) {
            for (dc in 0 until b) {
                val idx = (br + dr) * n + (bc + dc)
                if (values[idx] != solution[idx]) {
                    boxOk = false
                    break
                }
            }
            if (!boxOk) break
        }
        if (boxOk) {
            for (dr in 0 until b) {
                for (dc in 0 until b) {
                    highlighted.add((br + dr) * n + (bc + dc))
                }
            }
        }
        return highlighted
    }

    /**
     * Computes a deterministic logical fill order for the remaining empty cells when the board
     * is in its trivial endgame (1..8 empty cells on 9x9, or 1..14 on 16x16), has zero errors,
     * and every remaining cell can be resolved cleanly via Naked or Hidden Singles.
     *
     * Returns null if Auto Complete is not yet eligible.
     */
    fun autoCompletePlan(state: SudokuGameState): List<Pair<Int, Int>>? {
        if (state.isCompleted || state.isFailed || state.errorCells.isNotEmpty()) return null
        val n = state.gridSize
        val b = state.boxSize
        val total = n * n
        if (state.values.size != total || state.solution.size != total) return null

        var emptyCount = 0
        for (i in 0 until total) {
            val v = state.values[i]
            if (v == 0) {
                emptyCount++
            } else if (v != state.solution[i]) {
                return null
            }
        }

        val maxEmpty = if (n >= 16) 14 else 8
        if (emptyCount == 0 || emptyCount > maxEmpty) return null

        val board = state.values.toIntArray()
        val rowMask = IntArray(n)
        val colMask = IntArray(n)
        val boxMask = IntArray(n)
        val fullMask = (1 shl n) - 1

        for (i in 0 until total) {
            val v = board[i]
            if (v in 1..n) {
                val r = i / n
                val c = i % n
                val bx = (r / b) * b + (c / b)
                val bit = 1 shl (v - 1)
                rowMask[r] = rowMask[r] or bit
                colMask[c] = colMask[c] or bit
                boxMask[bx] = boxMask[bx] or bit
            }
        }

        val steps = ArrayList<Pair<Int, Int>>(emptyCount)

        fun place(idx: Int, digit: Int): Boolean {
            if (digit != state.solution[idx]) return false
            board[idx] = digit
            val r = idx / n
            val c = idx % n
            val bx = (r / b) * b + (c / b)
            val bit = 1 shl (digit - 1)
            rowMask[r] = rowMask[r] or bit
            colMask[c] = colMask[c] or bit
            boxMask[bx] = boxMask[bx] or bit
            steps.add(idx to digit)
            return true
        }

        while (steps.size < emptyCount) {
            var progressed = false

            // 1. Naked Singles / Last Free Cell
            for (i in 0 until total) {
                if (board[i] != 0) continue
                val r = i / n
                val c = i % n
                val bx = (r / b) * b + (c / b)
                val cands = fullMask and (rowMask[r] or colMask[c] or boxMask[bx]).inv()
                if (cands == 0) return null
                if (Integer.bitCount(cands) == 1) {
                    val digit = Integer.numberOfTrailingZeros(cands) + 1
                    if (!place(i, digit)) return null
                    progressed = true
                }
            }
            if (progressed) continue

            // 2. Hidden Singles in Rows, Columns, and Boxes
            outer@ for (d in 1..n) {
                val bit = 1 shl (d - 1)
                // Rows
                for (r in 0 until n) {
                    if ((rowMask[r] and bit) != 0) continue
                    var foundIdx = -1
                    var count = 0
                    for (c in 0 until n) {
                        val idx = r * n + c
                        if (board[idx] != 0) continue
                        val bx = (r / b) * b + (c / b)
                        if (((colMask[c] or boxMask[bx]) and bit) == 0) {
                            foundIdx = idx
                            count++
                            if (count > 1) break
                        }
                    }
                    if (count == 1 && foundIdx >= 0) {
                        if (!place(foundIdx, d)) return null
                        progressed = true
                        break@outer
                    }
                }
                // Columns
                for (c in 0 until n) {
                    if ((colMask[c] and bit) != 0) continue
                    var foundIdx = -1
                    var count = 0
                    for (r in 0 until n) {
                        val idx = r * n + c
                        if (board[idx] != 0) continue
                        val bx = (r / b) * b + (c / b)
                        if (((rowMask[r] or boxMask[bx]) and bit) == 0) {
                            foundIdx = idx
                            count++
                            if (count > 1) break
                        }
                    }
                    if (count == 1 && foundIdx >= 0) {
                        if (!place(foundIdx, d)) return null
                        progressed = true
                        break@outer
                    }
                }
                // Boxes
                for (bx in 0 until n) {
                    if ((boxMask[bx] and bit) != 0) continue
                    val br = (bx / b) * b
                    val bc = (bx % b) * b
                    var foundIdx = -1
                    var count = 0
                    for (dr in 0 until b) {
                        for (dc in 0 until b) {
                            val r = br + dr
                            val c = bc + dc
                            val idx = r * n + c
                            if (board[idx] != 0) continue
                            if (((rowMask[r] or colMask[c]) and bit) == 0) {
                                foundIdx = idx
                                count++
                                if (count > 1) break
                            }
                        }
                        if (count > 1) break
                    }
                    if (count == 1 && foundIdx >= 0) {
                        if (!place(foundIdx, d)) return null
                        progressed = true
                        break@outer
                    }
                }
            }

            if (!progressed) return null
        }

        return steps
    }

    fun canAutoComplete(state: SudokuGameState): Boolean = autoCompletePlan(state) != null

    fun formatTime(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    fun formatTotalHours(seconds: Long): String {
        val hours = seconds / 3600L
        val mins = (seconds % 3600L) / 60L
        return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
    }
}
