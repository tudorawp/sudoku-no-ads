package com.sudokunoads.app

import com.sudokunoads.app.engine.SmartHintEngine
import com.sudokunoads.app.engine.SudokuEngine
import com.sudokunoads.app.model.Difficulty
import com.sudokunoads.app.model.HintTechnique
import org.junit.Assert.*
import org.junit.Test

class SmartHintEngineTest {

    @Test
    fun smartHintSolvesEasyPuzzleCompletely() {
        var game = SudokuEngine.generateGame(Difficulty.EASY, seed = 999L)
        var steps = 0
        while (game.values != game.solution && steps < 100) {
            val hint = SmartHintEngine.findBestHint(game)
            assertNotNull("Expected a hint at step $steps", hint)
            if (hint!!.value != null) {
                assertEquals(game.solution[hint.targetCell], hint.value)
                game = game.copy(
                    values = game.values.toMutableList().apply { this[hint.targetCell] = hint.value }
                )
            } else {
                // Apply candidate elimination safely
                val newNotes = game.notes.toMutableList()
                val cands = SudokuEngine.computeAllCandidates(game.values, 9, 3)
                for ((cell, digits) in hint.eliminations) {
                    var m = if (newNotes[cell] == 0) cands[cell] else newNotes[cell]
                    for (d in digits) m = m and (1 shl (d - 1)).inv()
                    newNotes[cell] = m
                }
                game = game.copy(notes = newNotes)
            }
            steps++
        }
        assertEquals(game.solution, game.values)
    }

    @Test
    fun smartHintDetectsWrongCellFirst() {
        val g = SudokuEngine.generateGame(Difficulty.BEGINNER, seed = 77L)
        val emptyIdx = g.puzzle.indexOfFirst { it == 0 }
        val wrongDigit = (1..9).first { it != g.solution[emptyIdx] }
        val withMistake = g.copy(
            values = g.values.toMutableList().apply { this[emptyIdx] = wrongDigit }
        )
        val hint = SmartHintEngine.findBestHint(withMistake)
        assertNotNull(hint)
        assertEquals(emptyIdx, hint!!.targetCell)
        assertEquals(g.solution[emptyIdx], hint.value)
        assertEquals(HintTechnique.REVEAL_CELL, hint.technique)
    }

    @Test
    fun strategiesCatalogContainsAll17Strategies() {
        val lessons = com.sudokunoads.app.engine.StrategiesCatalog.lessons
        assertEquals(17, lessons.size)
        assertEquals(5, lessons.count { it.tier == com.sudokunoads.app.model.StrategyTier.BEGINNER })
        assertEquals(7, lessons.count { it.tier == com.sudokunoads.app.model.StrategyTier.INTERMEDIATE })
        assertEquals(5, lessons.count { it.tier == com.sudokunoads.app.model.StrategyTier.ADVANCED })
    }
}
