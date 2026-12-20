package com.sudokunoads.app

import com.sudokunoads.app.engine.PracticeEngine
import com.sudokunoads.app.engine.StrategiesCatalog
import com.sudokunoads.app.engine.SudokuEngine
import org.junit.Assert.*
import org.junit.Test

class PracticeEngineTest {

    @Test
    fun all17StrategiesGenerateValidUniqueRandomizedBoards() {
        for (lesson in StrategiesCatalog.lessons) {
            val id = lesson.id
            val seenBoards = mutableSetOf<List<Int>>()
            for (seed in 1L..8L) {
                val c = PracticeEngine.generateChallenge(id, seed = seed * 31337L + id.hashCode())
                seenBoards.add(c.board)

                // Valid complete solution & strict uniqueness
                assertTrue("$id solution invalid", SudokuEngine.isValidBoard(c.solution, 9, 3))
                assertEquals(
                    "$id puzzle must have unique solution (seed=$seed)",
                    1,
                    SudokuEngine.countSolutions9x9(c.board.toIntArray(), limit = 2)
                )
                // Every clue matches unique solution
                for (i in 0 until 81) {
                    if (c.board[i] != 0) assertEquals(c.solution[i], c.board[i])
                }

                // Real computed candidates agree with exact Sudoku rules
                val exactCands = SudokuEngine.computeAllCandidates(c.board, 9, 3)
                assertEquals(exactCands, c.candidates)

                if (c.isPlacement) {
                    val tc = c.targetCell!!
                    val tv = c.targetValue!!
                    assertEquals(0, c.board[tc])
                    assertEquals(c.solution[tc], tv)

                    // Correct move passes
                    val ok = PracticeEngine.evaluatePlacement(c, tc, tv)
                    assertTrue(ok.isCorrect && ok.isCompleted)

                    // Wrong digit on target cell fails with explanation
                    val wrongDigit = (1..9).first { it != tv }
                    val bad = PracticeEngine.evaluatePlacement(c, tc, wrongDigit)
                    assertFalse(bad.isCorrect)
                    assertTrue(bad.messageEn.isNotBlank() && bad.messageRo.isNotBlank())

                    // Wrong empty cell fails with explanation
                    val otherEmpty = (0 until 81).firstOrNull { c.board[it] == 0 && it != tc }
                    if (otherEmpty != null) {
                        val badCell = PracticeEngine.evaluatePlacement(c, otherEmpty, tv)
                        assertFalse(badCell.isCorrect)
                        assertTrue(badCell.messageRo.isNotBlank())
                    }
                } else {
                    assertTrue("$id must have required eliminations", c.requiredEliminations.isNotEmpty())
                    val isHiddenSubset = id in setOf("hidden_pair", "hidden_triple", "hidden_quadruple")

                    // Every elimination target MUST be present in real candidates and MUST NOT be the solution digit!
                    for ((ec, ds) in c.requiredEliminations) {
                        assertEquals("$id elim cell $ec must be empty", 0, c.board[ec])
                        for (d in ds) {
                            assertTrue(
                                "$id elim ($ec,$d) must exist in real candidates",
                                (exactCands[ec] and (1 shl (d - 1))) != 0
                            )
                            assertNotEquals(
                                "$id elim ($ec,$d) must NOT remove solution digit",
                                c.solution[ec],
                                d
                            )
                        }
                    }

                    // Executing all required eliminations completes the exercise!
                    var removed = mapOf<Int, Set<Int>>()
                    var lastCompleted = false
                    for ((ec, ds) in c.requiredEliminations) {
                        for (d in ds) {
                            val res = PracticeEngine.evaluateElimination(c, ec, d, removed)
                            assertTrue("$id valid elim failed", res.isCorrect)
                            removed = removed.toMutableMap().apply { put(ec, (this[ec].orEmpty()) + d) }
                            lastCompleted = res.isCompleted
                        }
                    }
                    assertTrue("$id must complete after all eliminations", lastCompleted)

                    // Pattern-cell mistake explained properly!
                    val samplePattern = c.patternCells.first()
                    val samplePatternDigit = if (isHiddenSubset) {
                        c.patternDigits.first { (exactCands[samplePattern] and (1 shl (it - 1))) != 0 }
                    } else {
                        PracticeEngine.maskToList(exactCands[samplePattern]).first()
                    }
                    val badPat = PracticeEngine.evaluateElimination(c, samplePattern, samplePatternDigit, emptyMap())
                    assertFalse("$id removing from pattern cell should fail", badPat.isCorrect)
                    assertTrue(badPat.messageRo.isNotBlank())
                }

                // All 3 hint levels return crisp text in EN and RO
                for (lvl in 1..3) {
                    assertTrue(PracticeEngine.progressiveHintText(c, lvl, false).isNotBlank())
                    assertTrue(PracticeEngine.progressiveHintText(c, lvl, true).isNotBlank())
                }
            }
            assertTrue("$id symmetry randomizer should produce varied boards", seenBoards.size >= 6)
        }
    }

    @Test
    fun fishPracticeEliminationsAreStrictlyOutsidePatternRowsAndCols() {
        for (id in listOf("x_wing", "swordfish", "jellyfish")) {
            val c = PracticeEngine.generateChallenge(id, seed = 42L)
            val fd = c.focusDigit!!
            for ((ec, ds) in c.requiredEliminations) {
                assertEquals(setOf(fd), ds)
                if (!c.fishIsColumnBased) {
                    assertTrue(ec % 9 in c.patternCols)
                    assertFalse(ec / 9 in c.patternRows)
                } else {
                    assertTrue(ec / 9 in c.patternRows)
                    assertFalse(ec % 9 in c.patternCols)
                }
            }
        }
    }
}
