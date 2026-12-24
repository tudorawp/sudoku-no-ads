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
                com.sudokunoads.app.model.Arrow2DCustomConfig(lvlA.cols, lvlA.rows, lvlA.shape, lvlA.algorithm, 0L)
            )
        )

        val remainingIds = lvlB.arrows.map { it.id }.toSet() - campaignSession.clearedIds
        assertTrue("Resumed board must still have at least one free arrow", ArrowsEngine.freeArrows(lvlB, remainingIds).isNotEmpty())
        val resumedLevel = lvlB.copy(arrows = lvlB.arrows.filter { it.id in remainingIds })
        assertNotNull("Resumed 2D board must remain completely solvable", ArrowsEngine.solveOrder(resumedLevel))

        // Custom Matrix Lab session matching (including difficulty & fillMode!)
        val customConfig = com.sudokunoads.app.model.Arrow2DCustomConfig(
            cols = 12,
            rows = 12,
            shape = ArrowBoardShape.STAR,
            algorithm = ArrowGenAlgorithm.BOTTLENECK_LOCK,
            seed = 7777L,
            difficulty = com.sudokunoads.app.model.ArrowDifficulty.EXPERT,
            fillMode = com.sudokunoads.app.model.ArrowFillMode.HOLLOW
        )
        val customA = ArrowsEngine.generateCustomLevel(12, 12, ArrowBoardShape.STAR, ArrowGenAlgorithm.BOTTLENECK_LOCK, 7777L, 0, customConfig.difficulty, customConfig.fillMode)
        val customB = ArrowsEngine.generateCustomLevel(12, 12, ArrowBoardShape.STAR, ArrowGenAlgorithm.BOTTLENECK_LOCK, 7777L, 0, customConfig.difficulty, customConfig.fillMode)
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
            elapsedSeconds = 19,
            difficulty = customConfig.difficulty,
            fillMode = customConfig.fillMode
        )
        assertTrue(customSession.matches(0, customConfig))
        assertFalse(customSession.matches(0, customConfig.copy(seed = 8888L)))
        assertFalse(customSession.matches(0, customConfig.copy(fillMode = com.sudokunoads.app.model.ArrowFillMode.SOLID)))
        assertFalse(customSession.matches(1, null))
    }

    @Test
    fun fillModesAndDifficultyTiersProduceValidScaled2DPuzzles() {
        val solid = ArrowsEngine.generateCustomLevel(
            14, 14, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.BOTTLENECK_LOCK, 4201L,
            difficulty = com.sudokunoads.app.model.ArrowDifficulty.HARD,
            fillMode = com.sudokunoads.app.model.ArrowFillMode.SOLID
        )
        val balanced = ArrowsEngine.generateCustomLevel(
            14, 14, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.BOTTLENECK_LOCK, 4201L,
            difficulty = com.sudokunoads.app.model.ArrowDifficulty.HARD,
            fillMode = com.sudokunoads.app.model.ArrowFillMode.BALANCED
        )
        val hollow = ArrowsEngine.generateCustomLevel(
            14, 14, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.BOTTLENECK_LOCK, 4201L,
            difficulty = com.sudokunoads.app.model.ArrowDifficulty.HARD,
            fillMode = com.sudokunoads.app.model.ArrowFillMode.HOLLOW
        )
        assertTrue(ArrowsEngine.validateLevel(solid))
        assertTrue(ArrowsEngine.validateLevel(balanced))
        assertTrue(ArrowsEngine.validateLevel(hollow))
        assertNotNull("Hollow mode on 14x14 matrix must carve hollow activeCells mask", hollow.activeCells)
        assertTrue("Hollow mask (${hollow.activeCells!!.size}) must carve out voids from 196 cells", hollow.activeCells!!.size < 180)
        val solidCellsUsed = solid.arrows.sumOf { it.cells.size }
        val balancedCellsUsed = balanced.arrows.sumOf { it.cells.size }
        assertTrue("Solid ($solidCellsUsed) should fill more cells than Balanced ($balancedCellsUsed)", solidCellsUsed > balancedCellsUsed)

        // All 5 difficulty tiers valid & solvable, and EXTREME achieves deeper waves or longer arrows than EASY
        val easy = ArrowsEngine.generateCustomLevel(
            12, 12, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.REVERSE_PEEL, 9099L,
            difficulty = com.sudokunoads.app.model.ArrowDifficulty.EASY,
            fillMode = com.sudokunoads.app.model.ArrowFillMode.SOLID
        )
        val extreme = ArrowsEngine.generateCustomLevel(
            12, 12, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.REVERSE_PEEL, 9099L,
            difficulty = com.sudokunoads.app.model.ArrowDifficulty.EXTREME,
            fillMode = com.sudokunoads.app.model.ArrowFillMode.SOLID
        )
        for (d in com.sudokunoads.app.model.ArrowDifficulty.entries) {
            for (fm in com.sudokunoads.app.model.ArrowFillMode.entries) {
                val lvl = ArrowsEngine.generateCustomLevel(10, 10, ArrowBoardShape.STAR, ArrowGenAlgorithm.BOTTLENECK_LOCK, 1234L, 0, d, fm)
                assertTrue("2D D=$d FM=$fm must be valid & solvable", ArrowsEngine.validateLevel(lvl))
            }
        }
        assertTrue(
            "Extreme avgLength (${extreme.metrics!!.avgLength}) should exceed Easy avgLength (${easy.metrics!!.avgLength})",
            extreme.metrics!!.avgLength > easy.metrics!!.avgLength
        )
    }

    @Test
    fun extremeDifficultyFills100PercentOfAll2DShapes() {
        var seed = 77700L
        for (shape in ArrowBoardShape.entries) {
            val lvl = ArrowsEngine.generateCustomLevel(
                cols = 12,
                rows = 12,
                shape = shape,
                algorithm = ArrowGenAlgorithm.BOTTLENECK_LOCK,
                seed = seed++,
                difficulty = com.sudokunoads.app.model.ArrowDifficulty.EXTREME,
                fillMode = com.sudokunoads.app.model.ArrowFillMode.SOLID
            )
            assertTrue("EXTREME 2D $shape must be strictly valid & solvable", ArrowsEngine.validateLevel(lvl))
            val activeTotal = lvl.activeCells?.size ?: (lvl.cols * lvl.rows)
            val used = lvl.arrows.sumOf { it.cells.size }
            assertEquals("EXTREME 2D $shape must fill 100% of active slots ($used/$activeTotal)", activeTotal, used)
            assertEquals(1.0f, lvl.metrics!!.fillRatio, 0.0001f)
        }
    }
}
