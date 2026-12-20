package com.sudokunoads.app

import com.sudokunoads.app.engine.StrategiesCatalog
import com.sudokunoads.app.engine.SudokuEngine
import org.junit.Assert.*
import org.junit.Test

class StrategiesCatalogTest {

    @Test
    fun all17LessonsHave3StepsAndWhyExplanations() {
        assertEquals(17, StrategiesCatalog.lessons.size)
        for (lesson in StrategiesCatalog.lessons) {
            assertEquals("Lesson ${lesson.id} must have 3 interactive steps", 3, lesson.steps.size)
            assertTrue("Lesson ${lesson.id} missing whyItWorksEn", lesson.whyItWorksEn.isNotBlank())
            assertTrue("Lesson ${lesson.id} missing whyItWorksRo", lesson.whyItWorksRo.isNotBlank())
        }
    }

    @Test
    fun fishStrategiesHaveExactRowColIntersectionsAndValidEliminations() {
        val fishExpectations = listOf(
            Triple("x_wing", 2, 4),
            Triple("swordfish", 3, 5),
            Triple("jellyfish", 4, 6)
        )
        for ((id, size, digit) in fishExpectations) {
            val lesson = StrategiesCatalog.lessons.first { it.id == id }
            val patternRows = lesson.focusCells.map { it / 9 }.toSet()
            val patternCols = lesson.focusCells.map { it % 9 }.toSet()
            assertEquals("$id row count", size, patternRows.size)
            assertEquals("$id col count", size, patternCols.size)
            for (cell in lesson.focusCells) {
                assertTrue("$id cell $cell must contain $digit", digit in lesson.notes[cell].orEmpty())
            }
            assertTrue("$id must have eliminations", lesson.eliminateNotes.isNotEmpty())
            for ((elimCell, digits) in lesson.eliminateNotes) {
                val r = elimCell / 9
                val c = elimCell % 9
                assertTrue("$id elim $elimCell must be in pattern cols", c in patternCols)
                assertFalse("$id elim $elimCell must be outside pattern rows", r in patternRows)
                assertTrue("$id elim $elimCell must remove $digit", digit in digits)
                assertTrue("$id elim $elimCell must list $digit", digit in lesson.notes[elimCell].orEmpty())
            }
        }
    }

    @Test
    fun xyWingAndXyzWingSatisfyExactVisibilityProofs() {
        // XY-Wing: Pivot sees both wings; eliminated cell sees BOTH wings
        val xy = StrategiesCatalog.lessons.first { it.id == "xy_wing" }
        val xyPivot = xy.pivotCells.single()
        val xyWings = xy.focusCells - xyPivot
        assertEquals(2, xyWings.size)
        for (w in xyWings) {
            assertTrue("XY-Wing pivot must see wing $w", SudokuEngine.isSameUnit(xyPivot, w, 9, 3))
        }
        for (elimCell in xy.eliminateNotes.keys) {
            for (w in xyWings) {
                assertTrue("XY-Wing elim $elimCell must see wing $w", SudokuEngine.isSameUnit(elimCell, w, 9, 3))
            }
        }

        // XYZ-Wing: Pivot sees both wings; eliminated cell sees ALL THREE (pivot + both wings)
        val xyz = StrategiesCatalog.lessons.first { it.id == "xyz_wing" }
        val xyzPivot = xyz.pivotCells.single()
        val xyzWings = xyz.focusCells - xyzPivot
        assertEquals(2, xyzWings.size)
        assertEquals(3, xyz.notes[xyzPivot]!!.size)
        for (w in xyzWings) {
            assertEquals(2, xyz.notes[w]!!.size)
            assertTrue("XYZ-Wing pivot must see wing $w", SudokuEngine.isSameUnit(xyzPivot, w, 9, 3))
        }
        for (elimCell in xyz.eliminateNotes.keys) {
            for (node in xyz.focusCells) {
                assertTrue("XYZ-Wing elim $elimCell must see $node", SudokuEngine.isSameUnit(elimCell, node, 9, 3))
            }
        }
    }

    @Test
    fun crossHatchingLeavesExactlyOneEmptyUnblockedCellInCenterBox() {
        val ch = StrategiesCatalog.lessons.first { it.id == "cross_hatching" }
        val sevenCells = ch.board.indices.filter { ch.board[it] == 7 }
        val blockedRows = sevenCells.map { it / 9 }.toSet()
        val blockedCols = sevenCells.map { it % 9 }.toSet()
        val survivors = mutableListOf<Int>()
        for (dr in 3..5) {
            for (dc in 3..5) {
                val idx = dr * 9 + dc
                if (ch.board[idx] == 0 && dr !in blockedRows && dc !in blockedCols) {
                    survivors.add(idx)
                }
            }
        }
        assertEquals(listOf(ch.targetCell!!), survivors)
    }
}
