package com.sudokunoads.app

import com.sudokunoads.app.engine.SudokuEngine
import com.sudokunoads.app.model.Difficulty
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SudokuEngineTest {

    @Test
    fun all9x9DifficultiesProduceValidUniquePuzzles() {
        val tiers = listOf(
            Difficulty.BEGINNER,
            Difficulty.EASY,
            Difficulty.MEDIUM,
            Difficulty.HARD,
            Difficulty.EXPERT,
            Difficulty.EXTREME,
            Difficulty.FAST
        )
        for (diff in tiers) {
            val g = SudokuEngine.generateGame(diff, seed = 42L + diff.ordinal)
            assertEquals(81, g.puzzle.size)
            assertEquals(81, g.solution.size)
            assertTrue("Solution invalid for $diff", SudokuEngine.isValidBoard(g.solution, 9, 3))
            // Every clue must match solution
            for (i in 0 until 81) {
                if (g.puzzle[i] != 0) {
                    assertEquals("Clue mismatch for $diff at $i", g.solution[i], g.puzzle[i])
                }
            }
            val emptyCount = g.puzzle.count { it == 0 }
            assertEquals(emptyCount, g.initialEmptyCount)
            assertTrue("Expected blanks for $diff, got $emptyCount", emptyCount >= 20)
            assertEquals("Expected unique solution for $diff", 1, SudokuEngine.countSolutions9x9(g.puzzle.toIntArray(), limit = 2))
        }
    }

    @Test
    fun hex16x16ProducesValidAndSolvablePuzzle() {
        val g = SudokuEngine.generateGame(Difficulty.HEX_16, seed = 12345L)
        assertEquals(256, g.puzzle.size)
        assertEquals(256, g.solution.size)
        assertTrue("16x16 solution must be valid", SudokuEngine.isValidBoard(g.solution, 16, 4))
        for (i in 0 until 256) {
            if (g.puzzle[i] != 0) {
                assertEquals(g.solution[i], g.puzzle[i])
            }
        }
        assertTrue("16x16 should have many blanks", g.initialEmptyCount >= 90)
        assertTrue(
            "16x16 puzzle should be logically solvable without guessing",
            SudokuEngine.canSolveByBasicPropagation(g.puzzle.toIntArray(), 16, 4)
        )
    }

    @Test
    fun dailyChallengeIsDeterministicPerDate() {
        val d1 = LocalDate.of(2026, 12, 19)
        val g1a = SudokuEngine.generateDailyGame(d1)
        val g1b = SudokuEngine.generateDailyGame(d1)
        val g2 = SudokuEngine.generateDailyGame(LocalDate.of(2026, 12, 20))

        assertEquals(g1a.puzzle, g1b.puzzle)
        assertEquals(g1a.solution, g1b.solution)
        assertNotEquals(g1a.puzzle, g2.puzzle)
    }

    @Test
    fun symbolMappingFor16x16MatchesScreenshot() {
        assertEquals("1", Difficulty.symbolFor(1, 16))
        assertEquals("9", Difficulty.symbolFor(9, 16))
        assertEquals("A", Difficulty.symbolFor(10, 16))
        assertEquals("G", Difficulty.symbolFor(16, 16))
    }

    @Test
    fun autoCompletePlanTriggersInEndgameAndProducesExactSolution() {
        val g9 = SudokuEngine.generateGame(Difficulty.MEDIUM, seed = 2026L)
        val blankIndices = g9.puzzle.indices.filter { g9.puzzle[it] == 0 }

        // 12 empty cells left -> NOT eligible yet
        val values12 = g9.solution.toMutableList()
        for (idx in blankIndices.take(12)) values12[idx] = 0
        val state12 = g9.copy(values = values12)
        assertFalse("12 empty cells on 9x9 should not trigger auto-complete", SudokuEngine.canAutoComplete(state12))

        // 7 empty cells left -> eligible, and plan resolves every cell to exact solution
        val values7 = g9.solution.toMutableList()
        val sevenBlanks = blankIndices.take(7)
        for (idx in sevenBlanks) values7[idx] = 0
        val state7 = g9.copy(values = values7)
        assertTrue("7 empty cells on 9x9 should trigger auto-complete", SudokuEngine.canAutoComplete(state7))
        val plan7 = SudokuEngine.autoCompletePlan(state7)
        assertNotNull(plan7)
        assertEquals(7, plan7!!.size)
        val applied = values7.toMutableList()
        for ((idx, digit) in plan7) {
            assertEquals("Cell $idx should be empty before step", 0, applied[idx])
            applied[idx] = digit
        }
        assertEquals("Applying auto-complete plan must match exact solution", g9.solution, applied)

        // 6 empty cells + 1 wrong entry -> NOT eligible
        val valuesErr = values7.toMutableList()
        val wrongCell = sevenBlanks.first()
        valuesErr[wrongCell] = if (g9.solution[wrongCell] == 1) 2 else 1
        val stateErr = g9.copy(values = valuesErr, errorCells = setOf(wrongCell))
        assertFalse("Board with errors must not allow auto-complete", SudokuEngine.canAutoComplete(stateErr))

        // Already solved -> NOT eligible
        val solvedState = g9.copy(values = g9.solution)
        assertFalse("Already solved board should not show auto-complete", SudokuEngine.canAutoComplete(solvedState))

        // 16x16 endgame with 10 empty cells -> eligible
        val g16 = SudokuEngine.generateGame(Difficulty.HEX_16, seed = 999L)
        val blanks16 = g16.puzzle.indices.filter { g16.puzzle[it] == 0 }.take(10)
        val vals16 = g16.solution.toMutableList()
        for (idx in blanks16) vals16[idx] = 0
        val state16 = g16.copy(values = vals16)
        val plan16 = SudokuEngine.autoCompletePlan(state16)
        assertNotNull("10 empty cells on 16x16 should have an auto-complete plan", plan16)
        assertEquals(10, plan16!!.size)
    }
}
