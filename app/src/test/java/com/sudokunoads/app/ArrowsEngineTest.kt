package com.sudokunoads.app

import com.sudokunoads.app.engine.ArrowsEngine
import org.junit.Assert.*
import org.junit.Test

class ArrowsEngineTest {

    @Test
    fun allHandcraftedAndProceduralLevelsAreStrictlyValidAndSolvable() {
        for (lvl in 1..40) {
            val level = ArrowsEngine.getLevel(lvl)
            assertTrue("Level $lvl must have arrows", level.arrows.isNotEmpty())
            assertTrue("Level $lvl failed geometry/solvability validation!", ArrowsEngine.validateLevel(level))
            val order = ArrowsEngine.solveOrder(level)
            assertNotNull("Level $lvl has a cycle/deadlock!", order)
            assertEquals("Level $lvl solve order length mismatch", level.arrows.size, order!!.size)
        }
    }

    @Test
    fun level4HasDeepMultiStepDependencyChain() {
        val l4 = ArrowsEngine.getLevel(4)
        assertEquals(6, l4.cols)
        assertEquals(8, l4.rows)
        val initialFree = ArrowsEngine.freeArrows(l4, l4.arrows.map { it.id }.toSet())
        assertTrue("Level 4 should start with a non-trivial small set of free arrows", initialFree.size in 1..2)
        val order = ArrowsEngine.solveOrder(l4)
        assertNotNull(order)
        assertEquals(l4.arrows.size, order!!.size)
    }
}
