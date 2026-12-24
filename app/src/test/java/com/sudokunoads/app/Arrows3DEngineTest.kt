package com.sudokunoads.app

import com.sudokunoads.app.engine.Arrows3DEngine
import com.sudokunoads.app.model.Arrow3DAlgorithm
import com.sudokunoads.app.model.ArrowDir3D
import com.sudokunoads.app.model.ArrowPath3D
import com.sudokunoads.app.model.ArrowShape3D
import com.sudokunoads.app.model.GridPoint3D
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sqrt

class Arrows3DEngineTest {

    @Test
    fun allHandcraftedAndProcedural3DLevelsAreValidAndSolvable() {
        for (lvl in 1..35) {
            val level = Arrows3DEngine.getLevel3D(lvl)
            assertTrue("3D Level $lvl must have arrows", level.arrows.isNotEmpty())
            assertTrue("3D Level $lvl failed 3D geometry/solvability validation!", Arrows3DEngine.validateLevel3D(level))
            val order = Arrows3DEngine.solveOrder3D(level)
            assertNotNull("3D Level $lvl has a 3D cycle/deadlock!", order)
            assertEquals("3D Level $lvl solve order length mismatch", level.arrows.size, order!!.size)
            val m = level.metrics ?: Arrows3DEngine.computeMetrics3D(level)
            assertTrue("3D Level $lvl dependencyDepth >= 1", m.dependencyDepth >= 1)
            assertTrue("3D Level $lvl difficultyStars in 1..5", m.difficultyStars in 1..5)
        }
    }

    @Test
    fun level13DIntroIsFullyPackedWithThreeAxisLocking() {
        val l1 = Arrows3DEngine.getLevel3D(1)
        assertEquals(3, l1.sizeX)
        assertEquals(3, l1.sizeY)
        assertEquals(2, l1.sizeZ)
        assertEquals("3D Intro should pack all 18/18 voxels", 18, l1.arrows.sumOf { it.cells.size })
        assertTrue(Arrows3DEngine.validateLevel3D(l1))
        val m = Arrows3DEngine.computeMetrics3D(l1)
        assertTrue("3D Intro should have multi-wave 3-axis chain (depth >= 3)", m.dependencyDepth >= 3)
    }

    @Test
    fun all3DShapesAndAlgorithmsGenerateValidSolvableSculptures() {
        val algos = listOf(
            Arrow3DAlgorithm.REVERSE_PEEL_3D,
            Arrow3DAlgorithm.BOTTLENECK_3D,
            Arrow3DAlgorithm.HELIX_SNAKES_3D,
            Arrow3DAlgorithm.SHELL_LOCK_3D
        )
        var seed = 5555L
        for (shape in ArrowShape3D.entries) {
            for (algo in algos) {
                val lvl = Arrows3DEngine.generateCustomLevel3D(
                    sizeX = 4,
                    sizeY = 4,
                    sizeZ = 4,
                    shape = shape,
                    algorithm = algo,
                    seed = seed++
                )
                assertTrue("3D Shape=$shape Algo=$algo must have arrows", lvl.arrows.isNotEmpty())
                assertTrue("3D Shape=$shape Algo=$algo failed validation!", Arrows3DEngine.validateLevel3D(lvl))
            }
        }
    }

    @Test
    fun larger3DCubesScaleArrowCountAndComplexity() {
        val cube3 = Arrows3DEngine.generateCustomLevel3D(3, 3, 3, ArrowShape3D.CUBE, Arrow3DAlgorithm.SHELL_LOCK_3D, 999L)
        val cube5 = Arrows3DEngine.generateCustomLevel3D(5, 5, 5, ArrowShape3D.CUBE, Arrow3DAlgorithm.SHELL_LOCK_3D, 999L)
        val cube6 = Arrows3DEngine.generateCustomLevel3D(6, 6, 6, ArrowShape3D.CUBE, Arrow3DAlgorithm.BOTTLENECK_3D, 999L)

        assertTrue(Arrows3DEngine.validateLevel3D(cube3))
        assertTrue(Arrows3DEngine.validateLevel3D(cube5))
        assertTrue(Arrows3DEngine.validateLevel3D(cube6))
        assertTrue("5x5x5 (${cube5.arrows.size}) > 3x3x3 (${cube3.arrows.size})", cube5.arrows.size > cube3.arrows.size)
        assertTrue("6x6x6 (${cube6.arrows.size}) > 5x5x5 (${cube5.arrows.size})", cube6.arrows.size > cube5.arrows.size)
    }

    @Test
    fun mega3D36x36x36GeneratesFastAndIsValidAndSolvable() {
        val sculptures = listOf(
            ArrowShape3D.CUBE,
            ArrowShape3D.TORUS_3D,
            ArrowShape3D.DNA_HELIX,
            ArrowShape3D.HEART_3D,
            ArrowShape3D.SPIRAL_STAIR,
            ArrowShape3D.STAR_3D
        )
        for ((idx, shape) in sculptures.withIndex()) {
            val lvl = Arrows3DEngine.generateCustomLevel3D(
                sizeX = 36,
                sizeY = 36,
                sizeZ = 36,
                shape = shape,
                algorithm = Arrow3DAlgorithm.SHELL_LOCK_3D,
                seed = 36000L + idx
            )
            assertEquals(36, lvl.sizeX)
            assertEquals(36, lvl.sizeY)
            assertEquals(36, lvl.sizeZ)
            assertTrue("36x36x36 $shape must have plenty of arrows (${lvl.arrows.size})", lvl.arrows.size >= 80)
            assertTrue("36x36x36 $shape failed 3D validation!", Arrows3DEngine.validateLevel3D(lvl))
            assertTrue("36x36x36 $shape dependencyDepth >= 3", lvl.metrics!!.dependencyDepth >= 3)
        }
    }

    @Test
    fun snakeSlice3DPreservesArcLengthAcrossThreeAxes() {
        // 3D helix arrow bending +X -> +Y -> +Z -> +X (length 4)
        val arrow = ArrowPath3D(
            id = 1,
            cells = listOf(
                GridPoint3D(0, 0, 0),
                GridPoint3D(1, 0, 0),
                GridPoint3D(1, 1, 0),
                GridPoint3D(1, 1, 1),
                GridPoint3D(2, 1, 1)
            ),
            dir = ArrowDir3D.POS_X
        )
        val bodyLen = (arrow.cells.size - 1).toFloat()
        val track = Arrows3DEngine.buildExtendedTrack3D(arrow, exitDistance = 8f)
        val mid = Arrows3DEngine.sliceSnakePolyline3D(track, 1.75f, bodyLen + 1.75f)

        var measured = 0f
        for (i in 1 until mid.points.size) {
            val dx = mid.points[i].x - mid.points[i - 1].x
            val dy = mid.points[i].y - mid.points[i - 1].y
            val dz = mid.points[i].z - mid.points[i - 1].z
            measured += sqrt(dx * dx + dy * dy + dz * dz)
        }
        assertEquals(bodyLen, measured, 0.01f)
        assertEquals(1f, mid.headDir.x, 0.001f)
        assertEquals(0f, mid.headDir.y, 0.001f)
        assertEquals(0f, mid.headDir.z, 0.001f)
        assertTrue("3D snake should preserve bends mid-slither", mid.points.size >= 4)
    }

    @Test
    fun saved3DSessionMatchesAndDeterministicResumePreservesSolvability() {
        val lvlA = Arrows3DEngine.getLevel3D(7)
        val lvlB = Arrows3DEngine.getLevel3D(7)
        assertEquals(lvlA.arrows.map { it.id }, lvlB.arrows.map { it.id })

        val solveOrder = Arrows3DEngine.solveOrder3D(lvlA)!!
        val halfCleared = solveOrder.take(solveOrder.size / 2).toSet()
        val campaignSession = com.sudokunoads.app.model.SavedArrows3DSession(
            levelNumber = 7,
            isCustom = false,
            sizeX = lvlA.sizeX,
            sizeY = lvlA.sizeY,
            sizeZ = lvlA.sizeZ,
            shape = lvlA.shape,
            algorithm = lvlA.algorithm,
            seed = 0L,
            clearedIds = halfCleared,
            totalArrows = lvlA.arrows.size,
            lives = 2,
            mistakes = 1,
            elapsedSeconds = 65
        )
        assertTrue(campaignSession.matches(7, null))
        assertFalse(campaignSession.matches(8, null))
        assertFalse(
            campaignSession.matches(
                0,
                com.sudokunoads.app.model.Arrow3DCustomConfig(lvlA.sizeX, lvlA.sizeY, lvlA.sizeZ, lvlA.shape, lvlA.algorithm, 0L)
            )
        )

        val remainingIds = lvlB.arrows.map { it.id }.toSet() - campaignSession.clearedIds
        assertTrue("Resumed 3D board must have at least one free arrow", Arrows3DEngine.freeArrows3D(lvlB, remainingIds).isNotEmpty())
        val resumedLevel = lvlB.copy(arrows = lvlB.arrows.filter { it.id in remainingIds })
        assertNotNull("Resumed 3D board must remain completely solvable", Arrows3DEngine.solveOrder3D(resumedLevel))

        val customConfig = com.sudokunoads.app.model.Arrow3DCustomConfig(
            sizeX = 6,
            sizeY = 6,
            sizeZ = 6,
            shape = ArrowShape3D.DNA_HELIX,
            algorithm = Arrow3DAlgorithm.HELIX_SNAKES_3D,
            seed = 9001L,
            difficulty = com.sudokunoads.app.model.ArrowDifficulty.EXPERT,
            fillMode = com.sudokunoads.app.model.ArrowFillMode.HOLLOW
        )
        val customA = Arrows3DEngine.generateCustomLevel3D(6, 6, 6, ArrowShape3D.DNA_HELIX, Arrow3DAlgorithm.HELIX_SNAKES_3D, 9001L, 0, customConfig.difficulty, customConfig.fillMode)
        val customB = Arrows3DEngine.generateCustomLevel3D(6, 6, 6, ArrowShape3D.DNA_HELIX, Arrow3DAlgorithm.HELIX_SNAKES_3D, 9001L, 0, customConfig.difficulty, customConfig.fillMode)
        assertEquals(customA.arrows.map { it.id }, customB.arrows.map { it.id })

        val customSession = com.sudokunoads.app.model.SavedArrows3DSession(
            levelNumber = 0,
            isCustom = true,
            sizeX = 6,
            sizeY = 6,
            sizeZ = 6,
            shape = ArrowShape3D.DNA_HELIX,
            algorithm = Arrow3DAlgorithm.HELIX_SNAKES_3D,
            seed = 9001L,
            clearedIds = Arrows3DEngine.solveOrder3D(customA)!!.take(3).toSet(),
            totalArrows = customA.arrows.size,
            lives = 3,
            mistakes = 0,
            elapsedSeconds = 27,
            difficulty = customConfig.difficulty,
            fillMode = customConfig.fillMode
        )
        assertTrue(customSession.matches(0, customConfig))
        assertFalse(customSession.matches(0, customConfig.copy(seed = 9002L)))
        assertFalse(customSession.matches(0, customConfig.copy(difficulty = com.sudokunoads.app.model.ArrowDifficulty.EASY)))
        assertFalse(customSession.matches(1, null))
    }

    @Test
    fun fillModesAndDifficultyTiersProduceValidScaled3DPuzzles() {
        val solid = Arrows3DEngine.generateCustomLevel3D(
            6, 6, 6, ArrowShape3D.CUBE, Arrow3DAlgorithm.SHELL_LOCK_3D, 5150L,
            difficulty = com.sudokunoads.app.model.ArrowDifficulty.HARD,
            fillMode = com.sudokunoads.app.model.ArrowFillMode.SOLID
        )
        val hollow = Arrows3DEngine.generateCustomLevel3D(
            6, 6, 6, ArrowShape3D.CUBE, Arrow3DAlgorithm.SHELL_LOCK_3D, 5150L,
            difficulty = com.sudokunoads.app.model.ArrowDifficulty.HARD,
            fillMode = com.sudokunoads.app.model.ArrowFillMode.HOLLOW
        )
        assertTrue(Arrows3DEngine.validateLevel3D(solid))
        assertTrue(Arrows3DEngine.validateLevel3D(hollow))
        assertNotNull("Hollow 3D mode on 6x6x6 cube must carve hollow activeCells mask", hollow.activeCells)
        assertTrue("Hollow 3D cube (${hollow.activeCells!!.size}) must carve interior core (< 200)", hollow.activeCells!!.size < 200)

        for (d in com.sudokunoads.app.model.ArrowDifficulty.entries) {
            for (fm in com.sudokunoads.app.model.ArrowFillMode.entries) {
                val lvl = Arrows3DEngine.generateCustomLevel3D(5, 5, 5, ArrowShape3D.SPHERE_3D, Arrow3DAlgorithm.BOTTLENECK_3D, 3333L, 0, d, fm)
                assertTrue("3D D=$d FM=$fm must be valid & solvable", Arrows3DEngine.validateLevel3D(lvl))
            }
        }
    }

    @Test
    fun extremeDifficultyFills100PercentOfAll3DSculptures() {
        var seed = 88800L
        for (shape in ArrowShape3D.entries) {
            val lvl = Arrows3DEngine.generateCustomLevel3D(
                sizeX = 6,
                sizeY = 6,
                sizeZ = 6,
                shape = shape,
                algorithm = Arrow3DAlgorithm.SHELL_LOCK_3D,
                seed = seed++,
                difficulty = com.sudokunoads.app.model.ArrowDifficulty.EXTREME,
                fillMode = com.sudokunoads.app.model.ArrowFillMode.SOLID
            )
            assertTrue("EXTREME 3D $shape must be strictly valid & solvable", Arrows3DEngine.validateLevel3D(lvl))
            val activeTotal = lvl.activeCells?.size ?: (lvl.sizeX * lvl.sizeY * lvl.sizeZ)
            val used = lvl.arrows.sumOf { it.cells.size }
            assertEquals("EXTREME 3D $shape must fill 100% of active voxels ($used/$activeTotal)", activeTotal, used)
            assertEquals(1.0f, lvl.metrics!!.fillRatio, 0.0001f)
        }
    }
}
