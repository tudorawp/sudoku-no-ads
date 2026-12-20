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
}
