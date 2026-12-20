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

    @Test
    fun snakeSlicePreservesArcLengthAndFollowsBends() {
        val l4 = ArrowsEngine.getLevel(4)
        val winding = l4.arrows.first { it.id == 4 } // 11-cell sweeping snake
        val bodyLen = (winding.cells.size - 1).toFloat()
        val track = ArrowsEngine.buildExtendedTrack(winding, exitDistance = 12f)

        // At start (shift = 0): exact body length and head matches winding.head
        val s0 = ArrowsEngine.sliceSnakePolyline(track, 0f, bodyLen)
        assertEquals(winding.cells.size, s0.points.size)
        assertEquals(winding.dir.dx.toFloat(), s0.headDirX, 0.001f)
        assertEquals(winding.dir.dy.toFloat(), s0.headDirY, 0.001f)

        // Mid-slither (shift = 2.5 cells): total polyline length stays strictly equal to bodyLen
        // and intermediate bends remain on the original snake path!
        val mid = ArrowsEngine.sliceSnakePolyline(track, 2.5f, bodyLen + 2.5f)
        var measuredLen = 0f
        for (i in 1 until mid.points.size) {
            measuredLen += kotlin.math.hypot(
                mid.points[i].x - mid.points[i - 1].x,
                mid.points[i].y - mid.points[i - 1].y
            )
        }
        assertEquals(bodyLen, measuredLen, 0.01f)
        assertTrue("Mid-slither winding snake should retain multiple bends", mid.points.size >= 4)
        assertEquals(-1f, mid.headDirX, 0.001f) // exits straight LEFT
        assertEquals(0f, mid.headDirY, 0.001f)

        // Blocked nudge (shift = 0.36f): total length preserved
        val nudged = ArrowsEngine.sliceSnakePolyline(track, 0.36f, bodyLen + 0.36f)
        var nudgeLen = 0f
        for (i in 1 until nudged.points.size) {
            nudgeLen += kotlin.math.hypot(
                nudged.points[i].x - nudged.points[i - 1].x,
                nudged.points[i].y - nudged.points[i - 1].y
            )
        }
        assertEquals(bodyLen, nudgeLen, 0.01f)
    }
}
