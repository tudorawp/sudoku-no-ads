package com.sudokunoads.app

import com.sudokunoads.app.engine.ArrowsEngine
import com.sudokunoads.app.model.ArrowBoardShape
import com.sudokunoads.app.model.ArrowGenAlgorithm
import org.junit.Assert.*
import org.junit.Test

class ArrowsEngineTest {

    @Test
    fun allHandcraftedAndProceduralLevelsAreStrictlyValidAndSolvable() {
        for (lvl in 1..60) {
            val level = ArrowsEngine.getLevel(lvl)
            assertTrue("Level $lvl must have arrows", level.arrows.isNotEmpty())
            assertTrue("Level $lvl failed geometry/solvability validation!", ArrowsEngine.validateLevel(level))
            val order = ArrowsEngine.solveOrder(level)
            assertNotNull("Level $lvl has a cycle/deadlock!", order)
            assertEquals("Level $lvl solve order length mismatch", level.arrows.size, order!!.size)
            val metrics = level.metrics ?: ArrowsEngine.computeMetrics(level)
            assertTrue("Level $lvl dependencyDepth must be >= 1", metrics.dependencyDepth >= 1)
            assertTrue("Level $lvl difficultyStars must be 1..5", metrics.difficultyStars in 1..5)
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
    fun level12SpiralMatrixIsFullyPackedAndDeeplyChained() {
        val l12 = ArrowsEngine.getLevel(12)
        assertEquals(8, l12.cols)
        assertEquals(8, l12.rows)
        val totalCells = l12.arrows.sumOf { it.cells.size }
        assertEquals("Level 12 should pack all 64/64 cells", 64, totalCells)
        assertTrue(ArrowsEngine.validateLevel(l12))
        val metrics = ArrowsEngine.computeMetrics(l12)
        assertTrue("Concentric spiral must have deep dependency waves (>= 5)", metrics.dependencyDepth >= 5)
    }

    @Test
    fun allShapesAndAlgorithmsGenerateValidSolvablePuzzles() {
        val algorithms = listOf(
            ArrowGenAlgorithm.REVERSE_PEEL,
            ArrowGenAlgorithm.BOTTLENECK_LOCK,
            ArrowGenAlgorithm.SERPENT_COIL,
            ArrowGenAlgorithm.MULTI_RAY_WEAVE,
            ArrowGenAlgorithm.SYMMETRIC_MOSAIC
        )
        var seed = 1001L
        for (shape in ArrowBoardShape.entries) {
            for (algo in algorithms) {
                val lvl = ArrowsEngine.generateCustomLevel(
                    cols = 9,
                    rows = 9,
                    shape = shape,
                    algorithm = algo,
                    seed = seed++
                )
                assertTrue("Shape=$shape Algo=$algo must have arrows", lvl.arrows.isNotEmpty())
                assertTrue("Shape=$shape Algo=$algo failed validation!", ArrowsEngine.validateLevel(lvl))
                val m = lvl.metrics!!
                assertTrue("Shape=$shape Algo=$algo fillRatio should be decent (${m.fillRatio})", m.fillRatio >= 0.45f)
            }
        }
    }

    @Test
    fun largerMatricesScaleArrowCountAndDifficulty() {
        val small = ArrowsEngine.generateCustomLevel(5, 5, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.BOTTLENECK_LOCK, 4242L)
        val medium = ArrowsEngine.generateCustomLevel(9, 9, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.BOTTLENECK_LOCK, 4242L)
        val large = ArrowsEngine.generateCustomLevel(14, 14, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.BOTTLENECK_LOCK, 4242L)

        assertTrue(ArrowsEngine.validateLevel(small))
        assertTrue(ArrowsEngine.validateLevel(medium))
        assertTrue(ArrowsEngine.validateLevel(large))

        assertTrue(
            "Medium 9x9 (${medium.arrows.size}) should have more arrows than 5x5 (${small.arrows.size})",
            medium.arrows.size > small.arrows.size
        )
        assertTrue(
            "Large 14x14 (${large.arrows.size}) should have more arrows than 9x9 (${medium.arrows.size})",
            large.arrows.size > medium.arrows.size
        )
        assertTrue(
            "Large 14x14 stars (${large.metrics!!.difficultyStars}) >= small 5x5 stars (${small.metrics!!.difficultyStars})",
            large.metrics!!.difficultyStars >= small.metrics!!.difficultyStars
        )
    }

    @Test
    fun megaMatrix100x100GeneratesFastAndIsValidAndSolvable() {
        val shapesToTest = listOf(
            ArrowBoardShape.MATRIX,
            ArrowBoardShape.STAR,
            ArrowBoardShape.SPIRAL_GALAXY,
            ArrowBoardShape.BUTTERFLY,
            ArrowBoardShape.INFINITY
        )
        for ((idx, shape) in shapesToTest.withIndex()) {
            val lvl = ArrowsEngine.generateCustomLevel(
                cols = 100,
                rows = 100,
                shape = shape,
                algorithm = ArrowGenAlgorithm.BOTTLENECK_LOCK,
                seed = 10000L + idx
            )
            assertEquals(100, lvl.cols)
            assertEquals(100, lvl.rows)
            assertTrue("100x100 $shape must generate hundreds of arrows (${lvl.arrows.size})", lvl.arrows.size >= 200)
            assertTrue("100x100 $shape must pass strict validation & solvability!", ArrowsEngine.validateLevel(lvl))
            assertTrue("100x100 $shape must have deep causal chain", lvl.metrics!!.dependencyDepth >= 6)
        }
    }

    @Test
    fun snakeSlicePreservesArcLengthAndFollowsBends() {
        val l4 = ArrowsEngine.getLevel(4)
        val winding = l4.arrows.first { it.id == 4 } // 11-cell sweeping snake
        val bodyLen = (winding.cells.size - 1).toFloat()
        val track = ArrowsEngine.buildExtendedTrack(winding, exitDistance = 12f)

        val s0 = ArrowsEngine.sliceSnakePolyline(track, 0f, bodyLen)
        assertEquals(winding.cells.size, s0.points.size)
        assertEquals(winding.dir.dx.toFloat(), s0.headDirX, 0.001f)
        assertEquals(winding.dir.dy.toFloat(), s0.headDirY, 0.001f)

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
        assertEquals(-1f, mid.headDirX, 0.001f)
        assertEquals(0f, mid.headDirY, 0.001f)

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

    @Test
    fun saved2DSessionMatchesAndDeterministicResumePreservesSolvability() {
        // Campaign level determinism + partial cleared restore
        val lvlA = ArrowsEngine.getLevel(18)
        val lvlB = ArrowsEngine.getLevel(18)
        assertEquals(lvlA.arrows.map { it.id }, lvlB.arrows.map { it.id })

        val solveOrder = ArrowsEngine.solveOrder(lvlA)!!
        val halfCleared = solveOrder.take(solveOrder.size / 2).toSet()
        val campaignSession = com.sudokunoads.app.model.SavedArrows2DSession(
            levelNumber = 18,
            isCustom = false,
            cols = lvlA.cols,
            rows = lvlA.rows,
            shape = lvlA.shape,
            algorithm = lvlA.algorithm,
            seed = 0L,
            clearedIds = halfCleared,
            totalArrows = lvlA.arrows.size,
            lives = 2,
            mistakes = 1,
            elapsedSeconds = 42
        )
        assertTrue(campaignSession.matches(18, null))
        assertFalse(campaignSession.matches(19, null))
        assertFalse(
            campaignSession.matches(
                0,
                Triple(lvlA.cols to lvlA.rows, lvlA.shape to lvlA.algorithm, 0L)
            )
        )

        val remainingIds = lvlB.arrows.map { it.id }.toSet() - campaignSession.clearedIds
        assertTrue("Resumed board must still have at least one free arrow", ArrowsEngine.freeArrows(lvlB, remainingIds).isNotEmpty())
        val resumedLevel = lvlB.copy(arrows = lvlB.arrows.filter { it.id in remainingIds })
        assertNotNull("Resumed 2D board must remain completely solvable", ArrowsEngine.solveOrder(resumedLevel))

        // Custom Matrix Lab session matching
        val customConfig = Triple(12 to 12, ArrowBoardShape.STAR to ArrowGenAlgorithm.BOTTLENECK_LOCK, 7777L)
        val customA = ArrowsEngine.generateCustomLevel(12, 12, ArrowBoardShape.STAR, ArrowGenAlgorithm.BOTTLENECK_LOCK, 7777L)
        val customB = ArrowsEngine.generateCustomLevel(12, 12, ArrowBoardShape.STAR, ArrowGenAlgorithm.BOTTLENECK_LOCK, 7777L)
        assertEquals(customA.arrows.map { it.id }, customB.arrows.map { it.id })

        val customSession = com.sudokunoads.app.model.SavedArrows2DSession(
            levelNumber = 0,
            isCustom = true,
            cols = 12,
            rows = 12,
            shape = ArrowBoardShape.STAR,
            algorithm = ArrowGenAlgorithm.BOTTLENECK_LOCK,
            seed = 7777L,
            clearedIds = ArrowsEngine.solveOrder(customA)!!.take(4).toSet(),
            totalArrows = customA.arrows.size,
            lives = 3,
            mistakes = 0,
            elapsedSeconds = 19
        )
        assertTrue(customSession.matches(0, customConfig))
        assertFalse(customSession.matches(0, customConfig.copy(third = 8888L)))
        assertFalse(customSession.matches(1, null))
    }
}
