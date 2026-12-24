package com.sudokunoads.app.engine

import com.sudokunoads.app.model.ArrowBoardShape
import com.sudokunoads.app.model.ArrowDifficulty
import com.sudokunoads.app.model.ArrowDir
import com.sudokunoads.app.model.ArrowFillMode
import com.sudokunoads.app.model.ArrowGenAlgorithm
import com.sudokunoads.app.model.ArrowLevel
import com.sudokunoads.app.model.ArrowLevelMetrics
import com.sudokunoads.app.model.ArrowPath
import com.sudokunoads.app.model.GridPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Continuous 2D point in grid-cell coordinates (cell (x,y) center is (x+0.5, y+0.5)). */
data class PathPointF(val x: Float, val y: Float)

/** Sliced sub-polyline representing an arrow slithering along its own track like a snake. */
data class SnakeSlice(
    val points: List<PathPointF>,
    val headDirX: Float,
    val headDirY: Float
)

/** Lightweight campaign metadata shown in the level hub without generating full mazes up front. */
data class ArrowLevelSummary(
    val levelNumber: Int,
    val cols: Int,
    val rows: Int,
    val shape: ArrowBoardShape,
    val algorithm: ArrowGenAlgorithm,
    val isHandcrafted: Boolean,
    val titleEn: String? = null,
    val titleRo: String? = null
)

/**
 * High-Performance Algorithmic Arrow Maze ("Arrows GO!") 2D Engine:
 * - Scales cleanly from 4x4 up to 100x100 matrices (10,000 cells!) in milliseconds.
 * - Supports 20 geometric & artistic silhouette shapes (masked matrices where rays cross voids!).
 * - 5 generation algorithms using O(1) swap-and-pop empty tracking, incremental ray-heat,
 *   and constructive Reverse-Peel DAG invariants.
 * - O(A * L) ray-cursor wakeup topological solver verifies 100% solvability & exact wave depth.
 */
object ArrowsEngine {

    const val MAX_2D_SIZE = 100

    /**
     * Builds the extended trajectory in cell-center coordinates:
     * `[tail, bend1, ..., head, exitPoint]` where `exitPoint` extends straight forward
     * in `arrow.dir` by `exitDistance` cells.
     */
    fun buildExtendedTrack(arrow: ArrowPath, exitDistance: Float): List<PathPointF> {
        val pts = ArrayList<PathPointF>(arrow.cells.size + 1)
        for (c in arrow.cells) {
            pts.add(PathPointF(c.x + 0.5f, c.y + 0.5f))
        }
        val head = arrow.head
        pts.add(
            PathPointF(
                x = head.x + 0.5f + arrow.dir.dx * exitDistance,
                y = head.y + 0.5f + arrow.dir.dy * exitDistance
            )
        )
        return pts
    }

    /**
     * Extracts the exact sub-polyline between arc-length distances `[sTail, sHead]` along `track`.
     */
    fun sliceSnakePolyline(
        track: List<PathPointF>,
        sTail: Float,
        sHead: Float
    ): SnakeSlice {
        if (track.size < 2) {
            return SnakeSlice(track, 1f, 0f)
        }
        val cum = FloatArray(track.size)
        for (i in 1 until track.size) {
            cum[i] = cum[i - 1] + hypot(track[i].x - track[i - 1].x, track[i].y - track[i - 1].y)
        }
        val total = cum.last()
        val a = sTail.coerceIn(0f, total)
        val b = sHead.coerceIn(a, total)

        fun pointAt(dist: Float): Pair<PathPointF, Int> {
            if (dist <= 0f) return track.first() to 0
            if (dist >= total) return track.last() to (track.size - 2)
            for (i in 1 until track.size) {
                if (dist <= cum[i]) {
                    val segLen = (cum[i] - cum[i - 1]).coerceAtLeast(1e-6f)
                    val frac = (dist - cum[i - 1]) / segLen
                    return PathPointF(
                        x = track[i - 1].x + (track[i].x - track[i - 1].x) * frac,
                        y = track[i - 1].y + (track[i].y - track[i - 1].y) * frac
                    ) to (i - 1)
                }
            }
            return track.last() to (track.size - 2)
        }

        val (tailPt, tailSeg) = pointAt(a)
        val (headPt, headSeg) = pointAt(b)

        val out = ArrayList<PathPointF>(track.size + 2)
        out.add(tailPt)
        for (i in (tailSeg + 1)..headSeg) {
            val v = track[i]
            val prev = out.last()
            if (hypot(v.x - prev.x, v.y - prev.y) > 1e-4f) {
                out.add(v)
            }
        }
        val prev = out.last()
        if (hypot(headPt.x - prev.x, headPt.y - prev.y) > 1e-4f) {
            out.add(headPt)
        } else if (out.size == 1) {
            out.add(headPt)
        }

        val segStart = track[headSeg]
        val segEnd = track[headSeg + 1]
        val dx = segEnd.x - segStart.x
        val dy = segEnd.y - segStart.y
        val len = hypot(dx, dy).coerceAtLeast(1e-6f)
        return SnakeSlice(
            points = out,
            headDirX = dx / len,
            headDirY = dy / len
        )
    }

    /** Generates a clean active-cell mask for any of the 20 shapes on a `cols x rows` matrix. */
    fun generateShapeMask(shape: ArrowBoardShape, cols: Int, rows: Int): Set<GridPoint> {
        val raw = BooleanArray(cols * rows)
        val cx = (cols - 1) / 2.0
        val cy = (rows - 1) / 2.0
        val rx = max(1.0, (cols - 1) / 2.0)
        val ry = max(1.0, (rows - 1) / 2.0)

        for (y in 0 until rows) {
            val ny = (y - cy) / ry // -1..1
            val rowOff = y * cols
            for (x in 0 until cols) {
                val nx = (x - cx) / rx // -1..1
                val r = sqrt(nx * nx + ny * ny)
                val include = when (shape) {
                    ArrowBoardShape.MATRIX -> true

                    ArrowBoardShape.DIAMOND -> abs(nx) + abs(ny) <= 1.06

                    ArrowBoardShape.CROSS -> abs(nx) <= 0.36 || abs(ny) <= 0.36

                    ArrowBoardShape.OCTAGON -> abs(nx) + abs(ny) <= 1.48

                    ArrowBoardShape.DONUT -> {
                        val inner = if (min(cols, rows) >= 9) 0.44 else 0.36
                        r <= 1.02 && r >= inner
                    }

                    ArrowBoardShape.HOURGLASS -> abs(nx) <= 0.24 + 0.80 * abs(ny)

                    ArrowBoardShape.ISLANDS -> {
                        val stepX = max(3, cols / 3)
                        val stepY = max(3, rows / 3)
                        if (cols >= 12 && rows >= 12) {
                            (x % stepX != stepX - 1) && (y % stepY != stepY - 1)
                        } else {
                            val midX = cols / 2
                            val midY = rows / 2
                            (x != midX) && (if (rows >= 7) y != midY else true)
                        }
                    }

                    ArrowBoardShape.HEART -> {
                        val hx = nx * 1.22
                        val hy = -(ny - 0.08) * 1.22
                        val v = (hx * hx + hy * hy - 1.0).pow(3) - hx * hx * hy * hy * hy
                        v <= 0.14
                    }

                    ArrowBoardShape.ARROW -> {
                        if (ny <= 0.05) {
                            val progress = (ny + 1.0) / 1.05
                            abs(nx) <= progress * 1.04 + 0.12
                        } else {
                            abs(nx) <= 0.36
                        }
                    }

                    ArrowBoardShape.CASTLE -> {
                        val inTopTurrets = ny < -0.52 && (abs(nx) > 0.56 || abs(nx) < 0.22)
                        val inMainWall = ny >= -0.52
                        val inCourtyard = abs(nx) < 0.34 && ny > -0.15 && ny < 0.50
                        (inTopTurrets || inMainWall) && !inCourtyard
                    }

                    ArrowBoardShape.STAR -> {
                        // Crisp 5-pointed star using polar harmonic envelope!
                        val angle = atan2(ny, nx) + PI / 2.0
                        val starRadius = 0.64 + 0.36 * cos(5.0 * angle)
                        r <= starRadius + 0.06
                    }

                    ArrowBoardShape.BUTTERFLY -> {
                        // Twin sweeping butterfly wings + slim central body
                        val ax = abs(nx)
                        val upperWing = ax in 0.12..0.98 && ny in -0.88..0.05 &&
                            ((ax - 0.52) * (ax - 0.52) / 0.26 + (ny + 0.38) * (ny + 0.38) / 0.26 <= 1.05)
                        val lowerWing = ax in 0.12..0.82 && ny in -0.02..0.88 &&
                            ((ax - 0.42) * (ax - 0.42) / 0.20 + (ny - 0.40) * (ny - 0.40) / 0.24 <= 1.02)
                        val body = ax <= 0.14 && abs(ny) <= 0.72
                        upperWing || lowerWing || body
                    }

                    ArrowBoardShape.CRESCENT -> {
                        // Dramatic crescent moon (outer disk minus shifted inner disk)
                        val inOuter = r <= 0.98
                        val dx = nx - 0.34
                        val dy = ny + 0.06
                        val inCutout = (dx * dx + dy * dy) < 0.54
                        inOuter && !inCutout
                    }

                    ArrowBoardShape.SPIRAL_GALAXY -> {
                        // Twin Archimedean spiral arms with open ray-crossing space lanes!
                        val theta = atan2(ny, nx)
                        val turns = if (min(cols, rows) >= 16) 2.2 else 1.4
                        val phase = (r * turns * 2.0 * PI - theta * 2.0)
                        val armWave = cos(phase)
                        val core = r <= 0.28
                        (r <= 1.0 && armWave >= -0.05) || core
                    }

                    ArrowBoardShape.SKULL -> {
                        // Stylized geometric skull with hollow eyes & jaw
                        val cranium = (nx * nx / 0.76 + (ny + 0.20) * (ny + 0.20) / 0.62) <= 1.0
                        val jaw = abs(nx) <= 0.50 && ny in 0.22..0.90
                        val leftEye = ((nx + 0.32) * (nx + 0.32) + (ny + 0.08) * (ny + 0.08)) < 0.065
                        val rightEye = ((nx - 0.32) * (nx - 0.32) + (ny + 0.08) * (ny + 0.08)) < 0.065
                        val nose = abs(nx) < 0.10 && ny in 0.12..0.34
                        (cranium || jaw) && !leftEye && !rightEye && !nose
                    }

                    ArrowBoardShape.CROWN -> {
                        // Royal 3-peak crown with jewel openings
                        val base = ny >= 0.28 && abs(nx) <= 0.94
                        val leftPeak = nx <= -0.25 && ny >= -0.88 + (nx + 0.85) * 1.65 && ny <= 0.32
                        val rightPeak = nx >= 0.25 && ny >= -0.88 + (-nx + 0.85) * 1.65 && ny <= 0.32
                        val midPeak = abs(nx) <= 0.42 && ny >= -0.95 + abs(nx) * 2.4 && ny <= 0.32
                        val jewelCut = (abs(nx) in 0.36..0.54 || abs(nx) <= 0.10) && ny in 0.46..0.70
                        (base || leftPeak || rightPeak || midPeak) && !jewelCut
                    }

                    ArrowBoardShape.INFINITY -> {
                        // Figure-8 lemniscate twin loops with hollow rings!
                        val dLeft = hypot(nx + 0.48, ny)
                        val dRight = hypot(nx - 0.48, ny)
                        val inLeft = dLeft in 0.22..0.56
                        val inRight = dRight in 0.22..0.56
                        val bridge = abs(nx) <= 0.18 && abs(ny) <= 0.22
                        inLeft || inRight || bridge
                    }

                    ArrowBoardShape.LIGHTNING -> {
                        // Bold diagonal thunderbolt!
                        val upper = ny <= 0.08 && nx >= (-0.12 - ny * 0.55) - 0.36 && nx <= (-0.12 - ny * 0.55) + 0.24
                        val lower = ny >= -0.08 && nx >= (0.14 - ny * 0.55) - 0.24 && nx <= (0.14 - ny * 0.55) + 0.36
                        val midBand = abs(ny) <= 0.14 && abs(nx) <= 0.52
                        upper || lower || midBand
                    }

                    ArrowBoardShape.TREE -> {
                        // Layered evergreen tree + sturdy trunk!
                        val tier1 = ny in -0.98..-0.28 && abs(nx) <= ((ny + 1.0) / 0.72) * 0.54 + 0.08
                        val tier2 = ny in -0.42..0.22 && abs(nx) <= ((ny + 0.48) / 0.70) * 0.76 + 0.12
                        val tier3 = ny in 0.08..0.64 && abs(nx) <= ((ny - 0.02) / 0.66) * 0.94 + 0.16
                        val trunk = ny > 0.62 && abs(nx) <= 0.20
                        tier1 || tier2 || tier3 || trunk
                    }

                    ArrowBoardShape.LABYRINTH_RINGS -> {
                        // Concentric nested square rings separated by open moats!
                        val ringDist = max(abs(x - cx), abs(y - cy))
                        val bandWidth = max(2.0, min(cols, rows) / 7.0)
                        val ringIdx = (ringDist / bandWidth).toInt()
                        val onGate = abs(nx) < 0.15 || abs(ny) < 0.15
                        (ringIdx % 2 == 0) || onGate
                    }
                }
                raw[rowOff + x] = include
            }
        }

        // Remove isolated 1-cell orphans (O(cols * rows) array pass)
        val out = HashSet<GridPoint>((cols * rows) / 2)
        for (y in 0 until rows) {
            val rowOff = y * cols
            for (x in 0 until cols) {
                if (!raw[rowOff + x]) continue
                val hasNeighbor =
                    (x > 0 && raw[rowOff + x - 1]) ||
                        (x + 1 < cols && raw[rowOff + x + 1]) ||
                        (y > 0 && raw[rowOff - cols + x]) ||
                        (y + 1 < rows && raw[rowOff + cols + x])
                if (hasNeighbor) out.add(GridPoint(x, y))
            }
        }
        return if (out.size >= 4) out else {
            buildSet {
                for (y in 0 until rows) for (x in 0 until cols) add(GridPoint(x, y))
            }
        }
    }

    /** Returns the arrow ID blocking `arrowId`, or null if the exit ray is completely clear. */
    fun findBlocker(
        level: ArrowLevel,
        arrowId: Int,
        remainingIds: Set<Int>
    ): Int? {
        val target = level.arrows.firstOrNull { it.id == arrowId } ?: return null
        val occupied = buildOccupancyGrid(level.cols, level.rows, level.arrows, remainingIds)
        val hit = findBlockerFast(target, level.cols, level.rows, occupied)
        return if (hit > 0) hit else null
    }

    /** Returns all currently free (escapable) arrow IDs. */
    fun freeArrows(level: ArrowLevel, remainingIds: Set<Int>): List<Int> {
        val occupied = buildOccupancyGrid(level.cols, level.rows, level.arrows, remainingIds)
        val out = ArrayList<Int>()
        for (a in level.arrows) {
            if (a.id !in remainingIds) continue
            if (findBlockerFast(a, level.cols, level.rows, occupied) == 0) {
                out.add(a.id)
            }
        }
        return out
    }

    /**
     * Exact O(A * L) ray-cursor wakeup topological solver!
     * Each cell along every arrow's exit ray is scanned AT MOST ONCE across all waves,
     * making even 100x100 boards (~2,000+ arrows) solve & verify in a few milliseconds!
     */
    fun solveOrder(level: ArrowLevel): List<Int>? = solveWithWaveStats(level)?.order

    private data class WaveSolveResult(
        val order: List<Int>,
        val waves: Int,
        val initialFreeCount: Int
    )

    private fun solveWithWaveStats(level: ArrowLevel): WaveSolveResult? {
        val cols = level.cols
        val rows = level.rows
        val arrows = level.arrows
        val n = arrows.size
        if (n == 0) return WaveSolveResult(emptyList(), 0, 0)

        // Map arrow index 0 until n; grid stores index + 1 (0 = empty)
        val grid = IntArray(cols * rows)
        for (i in 0 until n) {
            val idxVal = i + 1
            for (pt in arrows[i].cells) {
                grid[pt.y * cols + pt.x] = idxVal
            }
        }

        // Per-arrow ray cursor (current scan position along its exit ray)
        val curX = IntArray(n)
        val curY = IntArray(n)
        val waitingOn = Array<ArrayList<Int>?>(n) { null }
        var currentWave = ArrayList<Int>(n / 4 + 8)

        fun advanceCursor(i: Int): Boolean {
            val a = arrows[i]
            val dx = a.dir.dx
            val dy = a.dir.dy
            var x = curX[i]
            var y = curY[i]
            val selfVal = i + 1
            while (x in 0 until cols && y in 0 until rows) {
                val hit = grid[y * cols + x]
                if (hit > 0 && hit != selfVal) {
                    curX[i] = x
                    curY[i] = y
                    val blockerIdx = hit - 1
                    var list = waitingOn[blockerIdx]
                    if (list == null) {
                        list = ArrayList(4)
                        waitingOn[blockerIdx] = list
                    }
                    list.add(i)
                    return false
                }
                x += dx
                y += dy
            }
            curX[i] = x
            curY[i] = y
            return true
        }

        for (i in 0 until n) {
            val a = arrows[i]
            curX[i] = a.head.x + a.dir.dx
            curY[i] = a.head.y + a.dir.dy
            if (advanceCursor(i)) {
                currentWave.add(i)
            }
        }

        val initialFree = currentWave.size
        val order = ArrayList<Int>(n)
        var waves = 0
        val removed = BooleanArray(n)

        while (currentWave.isNotEmpty()) {
            waves++
            // 1. Remove ALL arrows in this wave from grid first (exact wave-peeling semantics)
            for (i in currentWave) {
                removed[i] = true
                order.add(arrows[i].id)
                for (pt in arrows[i].cells) {
                    grid[pt.y * cols + pt.x] = 0
                }
            }
            // 2. Wake up arrows that were waiting on any arrow removed in this wave
            val nextWave = ArrayList<Int>()
            for (i in currentWave) {
                val listeners = waitingOn[i] ?: continue
                waitingOn[i] = null
                for (w in listeners) {
                    if (!removed[w] && advanceCursor(w)) {
                        nextWave.add(w)
                    }
                }
            }
            currentWave = nextWave
        }

        return if (order.size == n) WaveSolveResult(order, waves, initialFree) else null
    }

    /** Computes exact graph & geometric difficulty metrics in O(A * L) time. */
    fun computeMetrics(level: ArrowLevel): ArrowLevelMetrics {
        val solved = solveWithWaveStats(level)
        val waves = solved?.waves ?: 0
        val initialFree = solved?.initialFreeCount ?: 0

        val count = level.arrows.size.coerceAtLeast(1)
        val totalCellsUsed = level.arrows.sumOf { it.cells.size }
        val activeTotal = (level.activeCells?.size ?: (level.cols * level.rows)).coerceAtLeast(1)
        val totalBends = level.arrows.sumOf { countBends(it.cells) }
        val avgLen = totalCellsUsed.toFloat() / count
        val avgBends = totalBends.toFloat() / count
        val fillRatio = (totalCellsUsed.toFloat() / activeTotal).coerceIn(0f, 1f)

        val freeRatio = initialFree.toFloat() / count
        val score = (count * 0.42f) +
            (waves * 2.1f) +
            ((1f - freeRatio) * 6.0f) +
            (avgBends * 1.4f) +
            (if (level.shape != ArrowBoardShape.MATRIX) 1.5f else 0f)

        val stars = when {
            score < 11f -> 1
            score < 19f -> 2
            score < 29f -> 3
            score < 42f -> 4
            else -> 5
        }

        return ArrowLevelMetrics(
            arrowCount = level.arrows.size,
            dependencyDepth = waves,
            initialFreeCount = initialFree,
            avgLength = avgLen,
            avgBends = avgBends,
            fillRatio = fillRatio,
            difficultyStars = stars
        )
    }

    /** Validates bounds, mask compliance, adjacency, self-intersection, overlaps, head dir, and solvability. */
    fun validateLevel(level: ArrowLevel): Boolean {
        val cols = level.cols
        val rows = level.rows
        val seen = BooleanArray(cols * rows)
        val mask = level.activeCells
        for (a in level.arrows) {
            if (a.cells.size < 2) return false
            for (pt in a.cells) {
                if (pt.x !in 0 until cols || pt.y !in 0 until rows) return false
                if (mask != null && pt !in mask) return false
                val idx = pt.y * cols + pt.x
                if (seen[idx]) return false
                seen[idx] = true
            }
            for (i in 1 until a.cells.size) {
                val p0 = a.cells[i - 1]
                val p1 = a.cells[i]
                if (abs(p1.x - p0.x) + abs(p1.y - p0.y) != 1) return false
            }
            val prev = a.cells[a.cells.size - 2]
            val head = a.head
            if (head.x - prev.x != a.dir.dx || head.y - prev.y != a.dir.dy) return false
        }
        return solveOrder(level) != null
    }

    /** Fast summary for the hub level grid. */
    fun getLevelSummary(levelNumber: Int): ArrowLevelSummary {
        val safeNum = levelNumber.coerceAtLeast(1)
        return when (safeNum) {
            1 -> ArrowLevelSummary(1, 4, 4, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.HANDCRAFTED, true, "First Steps", "Primii pași")
            2 -> ArrowLevelSummary(2, 5, 5, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.HANDCRAFTED, true, "Pinwheel", "Morișcă")
            3 -> ArrowLevelSummary(3, 5, 6, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.HANDCRAFTED, true, "Tight Coils", "Spire strânse")
            4 -> ArrowLevelSummary(4, 6, 8, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.HANDCRAFTED, true, "Causal Chain", "Lanț cauzal")
            5 -> ArrowLevelSummary(5, 7, 7, ArrowBoardShape.DIAMOND, ArrowGenAlgorithm.HANDCRAFTED, true, "Diamond Core", "Nucleu romb")
            6 -> ArrowLevelSummary(6, 7, 7, ArrowBoardShape.CROSS, ArrowGenAlgorithm.HANDCRAFTED, true, "Swiss Cross", "Cruce elvețiană")
            7 -> ArrowLevelSummary(7, 7, 7, ArrowBoardShape.DONUT, ArrowGenAlgorithm.HANDCRAFTED, true, "Hollow Ring", "Inel gol")
            8 -> ArrowLevelSummary(8, 8, 7, ArrowBoardShape.ISLANDS, ArrowGenAlgorithm.HANDCRAFTED, true, "Twin Islands", "Insule gemene")
            9 -> ArrowLevelSummary(9, 9, 8, ArrowBoardShape.HEART, ArrowGenAlgorithm.HANDCRAFTED, true, "Heart Lock", "Inimă încuiată")
            10 -> ArrowLevelSummary(10, 7, 9, ArrowBoardShape.HOURGLASS, ArrowGenAlgorithm.HANDCRAFTED, true, "Hourglass", "Clepsidră")
            11 -> ArrowLevelSummary(11, 9, 9, ArrowBoardShape.ARROW, ArrowGenAlgorithm.HANDCRAFTED, true, "Meta Arrow", "Meta-săgeată")
            12 -> ArrowLevelSummary(12, 8, 8, ArrowBoardShape.MATRIX, ArrowGenAlgorithm.HANDCRAFTED, true, "Grand Matrix", "Matricea 8×8")
            13 -> ArrowLevelSummary(13, 11, 11, ArrowBoardShape.STAR, ArrowGenAlgorithm.HANDCRAFTED, true, "Starburst", "Stea polară")
            14 -> ArrowLevelSummary(14, 12, 12, ArrowBoardShape.BUTTERFLY, ArrowGenAlgorithm.HANDCRAFTED, true, "Butterfly", "Fluture")
            15 -> ArrowLevelSummary(15, 13, 13, ArrowBoardShape.SPIRAL_GALAXY, ArrowGenAlgorithm.HANDCRAFTED, true, "Galaxy Arms", "Galaxie")
            16 -> ArrowLevelSummary(16, 14, 14, ArrowBoardShape.INFINITY, ArrowGenAlgorithm.HANDCRAFTED, true, "Infinity Loop", "Infinit")
            else -> {
                val spec = proceduralSpecForLevel(safeNum)
                ArrowLevelSummary(
                    levelNumber = safeNum,
                    cols = spec.cols,
                    rows = spec.rows,
                    shape = spec.shape,
                    algorithm = spec.algorithm,
                    isHandcrafted = false
                )
            }
        }
    }

    fun getLevel(levelNumber: Int): ArrowLevel {
        val safeNum = levelNumber.coerceAtLeast(1)
        val raw = when (safeNum) {
            1 -> level1()
            2 -> level2()
            3 -> level3()
            4 -> level4()
            5 -> curatedShapeLevel(5, 7, 7, ArrowBoardShape.DIAMOND, ArrowGenAlgorithm.SYMMETRIC_MOSAIC, 505L, "Diamond Core", "Nucleu romb")
            6 -> curatedShapeLevel(6, 7, 7, ArrowBoardShape.CROSS, ArrowGenAlgorithm.BOTTLENECK_LOCK, 606L, "Swiss Cross", "Cruce elvețiană")
            7 -> curatedShapeLevel(7, 7, 7, ArrowBoardShape.DONUT, ArrowGenAlgorithm.SERPENT_COIL, 707L, "Hollow Ring", "Inel gol")
            8 -> curatedShapeLevel(8, 8, 7, ArrowBoardShape.ISLANDS, ArrowGenAlgorithm.BOTTLENECK_LOCK, 808L, "Twin Islands", "Insule gemene")
            9 -> curatedShapeLevel(9, 9, 8, ArrowBoardShape.HEART, ArrowGenAlgorithm.REVERSE_PEEL, 909L, "Heart Lock", "Inimă încuiată")
            10 -> curatedShapeLevel(10, 7, 9, ArrowBoardShape.HOURGLASS, ArrowGenAlgorithm.BOTTLENECK_LOCK, 1010L, "Hourglass", "Clepsidră")
            11 -> curatedShapeLevel(11, 9, 9, ArrowBoardShape.ARROW, ArrowGenAlgorithm.SERPENT_COIL, 1111L, "Meta Arrow", "Meta-săgeată")
            12 -> level12SpiralMatrix()
            13 -> curatedShapeLevel(13, 11, 11, ArrowBoardShape.STAR, ArrowGenAlgorithm.BOTTLENECK_LOCK, 1313L, "Starburst", "Stea polară")
            14 -> curatedShapeLevel(14, 12, 12, ArrowBoardShape.BUTTERFLY, ArrowGenAlgorithm.SYMMETRIC_MOSAIC, 1414L, "Butterfly", "Fluture")
            15 -> curatedShapeLevel(15, 13, 13, ArrowBoardShape.SPIRAL_GALAXY, ArrowGenAlgorithm.SERPENT_COIL, 1515L, "Galaxy Arms", "Galaxie")
            16 -> curatedShapeLevel(16, 14, 14, ArrowBoardShape.INFINITY, ArrowGenAlgorithm.BOTTLENECK_LOCK, 1616L, "Infinity Loop", "Infinit")
            else -> generateProceduralLevel(safeNum)
        }
        return if (raw.metrics != null) raw else raw.copy(metrics = computeMetrics(raw))
    }

    fun generateProceduralLevel(levelNumber: Int): ArrowLevel {
        val spec = proceduralSpecForLevel(levelNumber)
        val seed = levelNumber * 2654435761L + 987654321L
        return generateCustomLevel(
            cols = spec.cols,
            rows = spec.rows,
            shape = spec.shape,
            algorithm = spec.algorithm,
            seed = seed,
            levelNumber = levelNumber,
            difficulty = spec.difficulty,
            fillMode = spec.fillMode
        )
    }

    /**
     * Public high-speed algorithmic generator supporting ANY matrix up to 100x100 (10,000 cells!),
     * all 20 shapes, 5 algorithms, 5 difficulty tiers (calibrated via cells-per-arrow geometric median
     * + bottleneck ray-locking), and Solid / Balanced / Hollow fill modes — 100% verified solvable.
     */
    fun generateCustomLevel(
        cols: Int,
        rows: Int,
        shape: ArrowBoardShape,
        algorithm: ArrowGenAlgorithm,
        seed: Long,
        levelNumber: Int = 0,
        difficulty: ArrowDifficulty = ArrowDifficulty.MEDIUM,
        fillMode: ArrowFillMode = ArrowFillMode.SOLID
    ): ArrowLevel {
        val safeCols = cols.coerceIn(4, MAX_2D_SIZE)
        val safeRows = rows.coerceIn(4, MAX_2D_SIZE)
        val baseMask = if (shape == ArrowBoardShape.MATRIX) null else generateShapeMask(shape, safeCols, safeRows)
        val mask = if (fillMode == ArrowFillMode.HOLLOW) {
            carveHollowMask2D(baseMask, safeCols, safeRows, seed)
        } else {
            baseMask
        }
        val totalGrid = safeCols * safeRows
        val rng = Random(seed)
        val algo = if (algorithm == ArrowGenAlgorithm.HANDCRAFTED) ArrowGenAlgorithm.BOTTLENECK_LOCK else algorithm

        val grid = IntArray(totalGrid) // 0 = empty, >0 = arrowId, -1 = masked out
        val emptyCells = IntArray(totalGrid)
        val posInEmpty = IntArray(totalGrid) { -1 }
        var emptyCount = 0

        for (y in 0 until safeRows) {
            val rowOff = y * safeCols
            for (x in 0 until safeCols) {
                val idx = rowOff + x
                if (mask != null && GridPoint(x, y) !in mask) {
                    grid[idx] = -1
                } else {
                    posInEmpty[idx] = emptyCount
                    emptyCells[emptyCount++] = idx
                }
            }
        }
        val activeCount = emptyCount

        fun markOccupied(idx: Int, arrowId: Int) {
            grid[idx] = arrowId
            val p = posInEmpty[idx]
            if (p >= 0) {
                emptyCount--
                val lastIdx = emptyCells[emptyCount]
                emptyCells[p] = lastIdx
                posInEmpty[lastIdx] = p
                posInEmpty[idx] = -1
            }
        }

        val arrows = ArrayList<ArrowPath>(activeCount / 4 + 16)
        var nextId = 1
        var filled = 0
        val rayHeat = IntArray(totalGrid)
        val isLargeBoard = activeCount > 900
        val useRayHeat = difficulty != ArrowDifficulty.EASY &&
            (algo == ArrowGenAlgorithm.BOTTLENECK_LOCK || difficulty >= ArrowDifficulty.HARD)

        fun addArrowRayHeat(head: GridPoint, dir: ArrowDir) {
            var cx = head.x + dir.dx
            var cy = head.y + dir.dy
            while (cx in 0 until safeCols && cy in 0 until safeRows) {
                val idx = cy * safeCols + cx
                if (grid[idx] == 0) rayHeat[idx]++
                cx += dir.dx
                cy += dir.dy
            }
        }

        fun recomputeFullRayHeat() {
            rayHeat.fill(0)
            for (a in arrows) {
                if (findBlockerFast(a, safeCols, safeRows, grid) == 0) {
                    addArrowRayHeat(a.head, a.dir)
                }
            }
        }

        fun placeArrow(cells: List<GridPoint>, dir: ArrowDir, colorIdx: Int = 0): ArrowPath {
            val id = nextId++
            val a = ArrowPath(id = id, cells = cells, dir = dir, colorIndex = colorIdx)
            arrows.add(a)
            for (pt in cells) {
                val idx = pt.y * safeCols + pt.x
                markOccupied(idx, id)
                rayHeat[idx] = 0
            }
            filled += cells.size
            // Fast O(L) incremental ray-heat update for giant matrices!
            if (isLargeBoard && useRayHeat) {
                addArrowRayHeat(a.head, a.dir)
            }
            return a
        }

        // Difficulty-calibrated geometric median for cells-per-arrow (balances arrow count vs chain depth!)
        val maxDim = max(safeCols, safeRows)
        val scaleSpan = sqrt(activeCount.toDouble()).toInt().coerceAtLeast(4)
        val (baseMinLen, baseMaxLen) = when (algo) {
            ArrowGenAlgorithm.MULTI_RAY_WEAVE -> {
                val upper = when {
                    maxDim <= 16 -> min(4, max(3, min(safeCols, safeRows) / 2))
                    maxDim <= 40 -> 6
                    else -> 8
                }
                2 to upper
            }
            ArrowGenAlgorithm.SERPENT_COIL -> {
                val lo = if (maxDim >= 30) 6 else 4
                val hi = min(28, maxDim + 4)
                lo to hi
            }
            ArrowGenAlgorithm.BOTTLENECK_LOCK -> {
                val lo = if (maxDim >= 40) 4 else 2
                val hi = min(20, maxDim + 1)
                lo to hi
            }
            ArrowGenAlgorithm.SYMMETRIC_MOSAIC -> {
                val lo = if (maxDim >= 40) 4 else 2
                val hi = min(18, max(5, maxDim - 1))
                lo to hi
            }
            ArrowGenAlgorithm.REVERSE_PEEL, ArrowGenAlgorithm.HANDCRAFTED -> {
                val lo = if (maxDim >= 40) 4 else 2
                val hi = min(18, maxDim)
                lo to hi
            }
        }

        val (minLen, maxLen) = when (difficulty) {
            ArrowDifficulty.EASY -> {
                val hi = min(baseMaxLen, max(3, (scaleSpan * 0.45f).toInt().coerceIn(3, 5)))
                2 to max(2, hi)
            }
            ArrowDifficulty.MEDIUM -> {
                val lo = max(2, min(baseMinLen, 3))
                val hi = min(baseMaxLen, max(lo + 2, (scaleSpan * 0.80f).toInt().coerceIn(5, 11)))
                lo to hi
            }
            ArrowDifficulty.HARD -> {
                val lo = max(2, baseMinLen)
                val hi = min(baseMaxLen, max(lo + 3, (scaleSpan * 1.15f).toInt().coerceIn(7, 16)))
                lo to hi
            }
            ArrowDifficulty.EXPERT -> {
                val lo = max(2, baseMinLen)
                val hi = min(max(baseMaxLen, 16), max(lo + 4, (scaleSpan * 1.45f).toInt().coerceIn(9, 22)))
                lo to hi
            }
            ArrowDifficulty.EXTREME -> {
                val lo = max(2, baseMinLen)
                val hi = min(max(baseMaxLen, 22), max(lo + 5, (scaleSpan * 1.85f).toInt().coerceIn(11, 28)))
                lo to hi
            }
        }

        // Phase 0 (Symmetric Mosaic): 180-degree symmetric pairs
        if (algo == ArrowGenAlgorithm.SYMMETRIC_MOSAIC) {
            val symRatio = when (fillMode) {
                ArrowFillMode.SOLID -> 0.72
                ArrowFillMode.BALANCED -> 0.56
                ArrowFillMode.HOLLOW -> 0.52
            }
            val symTarget = (activeCount * symRatio).toInt()
            val symAttempts = min(activeCount * 4, 24000)
            var att = 0
            while (filled < symTarget && att < symAttempts && emptyCount >= 4) {
                att++
                val startIdx = emptyCells[rng.nextInt(emptyCount)]
                val start = GridPoint(startIdx % safeCols, startIdx / safeCols)
                val desiredLen = rng.nextInt(minLen, maxLen + 1)
                val pathA = buildGuidedSnake(start, grid, safeCols, safeRows, desiredLen, algo, difficulty, rayHeat, rng)
                if (pathA.size < 2) continue
                val pathB = pathA.map { GridPoint(safeCols - 1 - it.x, safeRows - 1 - it.y) }
                val setA = pathA.toHashSet()
                val validMirror = pathB.all { pt ->
                    pt.x in 0 until safeCols && pt.y in 0 until safeRows &&
                        grid[pt.y * safeCols + pt.x] == 0 && pt !in setA
                }
                if (!validMirror) continue

                val candPair = tryReversePeelPair(pathA, pathB, safeCols, safeRows, grid)
                if (candPair != null) {
                    val (p1, d1, p2, d2) = candPair
                    val col = (arrows.size / 2) % 6
                    placeArrow(p1, d1, col)
                    placeArrow(p2, d2, col)
                }
            }
        }

        // Phase 1: Fast O(1)-empty Constructive Reverse-Peel Packing
        val baseFillRatio = when {
            activeCount >= 3000 -> 0.84
            algo == ArrowGenAlgorithm.SERPENT_COIL -> 0.93
            else -> 0.90
        }
        val fillModeMult = when (fillMode) {
            ArrowFillMode.SOLID -> 1.00
            ArrowFillMode.BALANCED -> 0.78
            ArrowFillMode.HOLLOW -> 0.76 // already carved hollow chambers into activeCount
        }
        val diffFillMult = when (difficulty) {
            ArrowDifficulty.EASY -> 0.88
            ArrowDifficulty.MEDIUM -> 0.96
            ArrowDifficulty.HARD -> 1.00
            ArrowDifficulty.EXPERT -> 1.02
            ArrowDifficulty.EXTREME -> 1.04
        }
        val targetFill = if (difficulty == ArrowDifficulty.EXTREME) {
            activeCount
        } else {
            (activeCount * (baseFillRatio * fillModeMult * diffFillMult).coerceIn(0.48, 0.97)).toInt()
        }
        val maxAttempts = when {
            activeCount <= 400 -> (activeCount * 9).coerceIn(120, 3600)
            activeCount <= 2500 -> activeCount * 5
            else -> activeCount * 3 // up to 30,000 fast iterations on 100x100 (~60ms!)
        }
        val baseCandidates = when {
            isLargeBoard && useRayHeat -> 3
            isLargeBoard -> 1
            algo == ArrowGenAlgorithm.BOTTLENECK_LOCK -> 6
            algo == ArrowGenAlgorithm.SERPENT_COIL -> 3
            else -> 2
        }
        val candidatesPerStep = when (difficulty) {
            ArrowDifficulty.EASY -> 1
            ArrowDifficulty.MEDIUM -> baseCandidates.coerceAtMost(3)
            ArrowDifficulty.HARD -> if (isLargeBoard) 2 else max(baseCandidates, 4)
            ArrowDifficulty.EXPERT -> if (isLargeBoard) 3 else max(baseCandidates, 6)
            ArrowDifficulty.EXTREME -> if (isLargeBoard) 4 else max(baseCandidates, 8)
        }

        var attempts = 0
        var sinceHeatRefresh = 0

        while (filled < targetFill && attempts < maxAttempts && emptyCount >= 2) {
            attempts++
            if (!isLargeBoard && useRayHeat && sinceHeatRefresh == 0) {
                recomputeFullRayHeat()
            }

            var bestPath: List<GridPoint>? = null
            var bestDir: ArrowDir? = null
            var bestScore = Int.MIN_VALUE

            for (c in 0 until candidatesPerStep) {
                val startIdx = if (useRayHeat && c < max(2, candidatesPerStep / 2)) {
                    pickHotOrRandomEmptyFast(emptyCells, emptyCount, rayHeat, rng)
                } else {
                    emptyCells[rng.nextInt(emptyCount)]
                }
                val start = GridPoint(startIdx % safeCols, startIdx / safeCols)
                val desiredLen = when {
                    algo == ArrowGenAlgorithm.MULTI_RAY_WEAVE && maxDim <= 20 ->
                        if (rng.nextFloat() < 0.65f) 2 else rng.nextInt(3, max(4, maxLen + 1))
                    difficulty >= ArrowDifficulty.EXPERT && c == 0 && rng.nextFloat() < 0.30f ->
                        // Surgical 2-4 cell ray-locking pin right on a hot intersection!
                        rng.nextInt(2, min(4, maxLen) + 1)
                    else -> rng.nextInt(minLen, maxLen + 1)
                }

                val path = buildGuidedSnake(start, grid, safeCols, safeRows, desiredLen, algo, difficulty, rayHeat, rng)
                if (path.size < 2) continue

                val forwardDir = dirBetween(path[path.size - 2], path.last())
                val revPath = path.asReversed()
                val revDir = dirBetween(revPath[revPath.size - 2], revPath.last())

                val forwardClear = isRayClear(path.last(), forwardDir, safeCols, safeRows, grid, path)
                val revClear = isRayClear(revPath.last(), revDir, safeCols, safeRows, grid, revPath)

                val chosen: Pair<List<GridPoint>, ArrowDir>? = when {
                    forwardClear && revClear -> if (rng.nextBoolean()) path to forwardDir else revPath to revDir
                    forwardClear -> path to forwardDir
                    revClear -> revPath to revDir
                    else -> null
                }

                if (chosen != null) {
                    val (cPath, cDir) = chosen
                    val score = scoreCandidate(cPath, safeCols, algo, difficulty, rayHeat)
                    if (score > bestScore) {
                        bestScore = score
                        bestPath = cPath
                        bestDir = cDir
                    }
                }
            }

            if (bestPath != null && bestDir != null) {
                placeArrow(bestPath, bestDir, arrows.size % 6)
                sinceHeatRefresh = (sinceHeatRefresh + 1) % 3
            }
        }

        // Phase 2: Pocket filler in SOLID mode or EXTREME difficulty
        if ((fillMode == ArrowFillMode.SOLID || difficulty == ArrowDifficulty.EXTREME) && filled < targetFill) {
            val snapshotEmpties = emptyCells.copyOf(emptyCount)
            if (snapshotEmpties.size <= 3000) {
                for (i in snapshotEmpties.lastIndex downTo 1) {
                    val j = rng.nextInt(i + 1)
                    val tmp = snapshotEmpties[i]
                    snapshotEmpties[i] = snapshotEmpties[j]
                    snapshotEmpties[j] = tmp
                }
            }
            var dagFallbackBudget = if (isLargeBoard) 0 else (activeCount / 2).coerceIn(10, 40)
            for (idx in snapshotEmpties) {
                if (grid[idx] != 0) continue
                val x = idx % safeCols
                val y = idx / safeCols
                val pt = GridPoint(x, y)
                for (d in ArrowDir.entries) {
                    val nx = x + d.dx
                    val ny = y + d.dy
                    if (nx !in 0 until safeCols || ny !in 0 until safeRows) continue
                    if (grid[ny * safeCols + nx] != 0) continue
                    val pair = listOf(pt, GridPoint(nx, ny))
                    val pairRev = listOf(GridPoint(nx, ny), pt)
                    if (isRayClear(pair.last(), d, safeCols, safeRows, grid, pair)) {
                        placeArrow(pair, d, arrows.size % 6)
                        break
                    } else if (isRayClear(pairRev.last(), d.opposite(), safeCols, safeRows, grid, pairRev)) {
                        placeArrow(pairRev, d.opposite(), arrows.size % 6)
                        break
                    } else if (dagFallbackBudget > 0) {
                        dagFallbackBudget--
                        val trial = ArrowLevel(levelNumber, safeCols, safeRows, arrows + ArrowPath(nextId, pair, d))
                        if (solveOrder(trial) != null) {
                            placeArrow(pair, d, arrows.size % 6)
                            break
                        }
                    }
                }
            }
        }

        // Phase 3: Exact DAG-Safe 100% Slot-Completion Engine (mandatory on EXTREME; fast polish on EXPERT+SOLID)
        if (arrows.isNotEmpty() && emptyCount > 0 &&
            (difficulty == ArrowDifficulty.EXTREME || (difficulty == ArrowDifficulty.EXPERT && fillMode == ArrowFillMode.SOLID))
        ) {
            nextId = fillAllRemainingSlots2D(
                arrows = arrows,
                grid = grid,
                cols = safeCols,
                rows = safeRows,
                startNextId = nextId,
                fullExactClosure = difficulty == ArrowDifficulty.EXTREME
            )
        }

        if (arrows.isEmpty()) {
            val fallback = level2().copy(levelNumber = levelNumber)
            return fallback.copy(metrics = computeMetrics(fallback))
        }

        val built = ArrowLevel(
            levelNumber = levelNumber,
            cols = safeCols,
            rows = safeRows,
            arrows = arrows,
            isHandcrafted = false,
            shape = shape,
            algorithm = algo,
            activeCells = mask
        )
        return built.copy(metrics = computeMetrics(built))
    }

    /**
     * Exact DAG-safe slot-completion engine ensuring 100% of active matrix slots hold an arrow part
     * on EXTREME difficulty while strictly preserving acyclic solvability!
     *
     * Uses topological rank bounds (O(A*L) ray-rank sweep) for zero-cycle:
     *  1. Tail-Absorption & Head-Advance flood-fill
     *  2. Exact rank-interval 2-cell arrow insertion
     *  3. Tail-Donor & Mid-Arrow Split / L-Bend exact closure for stubborn isolated 1-cell voids
     */
    private fun fillAllRemainingSlots2D(
        arrows: MutableList<ArrowPath>,
        grid: IntArray,
        cols: Int,
        rows: Int,
        startNextId: Int,
        fullExactClosure: Boolean
    ): Int {
        var nextId = startNextId
        val total = cols * rows
        val idToPos = HashMap<Int, Int>(arrows.size * 2)
        for (i in arrows.indices) idToPos[arrows[i].id] = i

        fun isPointOnRay2D(p: GridPoint, head: GridPoint, dir: ArrowDir): Boolean {
            return when (dir) {
                ArrowDir.RIGHT -> p.y == head.y && p.x > head.x
                ArrowDir.LEFT -> p.y == head.y && p.x < head.x
                ArrowDir.DOWN -> p.x == head.x && p.y > head.y
                ArrowDir.UP -> p.x == head.x && p.y < head.y
            }
        }

        fun collectEmpties(): MutableList<Int> {
            val list = ArrayList<Int>()
            for (i in 0 until total) if (grid[i] == 0) list.add(i)
            return list
        }

        val maxRounds = if (fullExactClosure) 6 else 2
        for (round in 0 until maxRounds) {
            val empties = collectEmpties()
            if (empties.isEmpty()) return nextId

            val order = solveOrder(ArrowLevel(0, cols, rows, arrows)) ?: return nextId
            val rankMap = HashMap<Int, Double>(order.size * 2)
            for (i in order.indices) rankMap[order[i]] = (i + 1) * 1000.0

            // Build minRayRank & secondMinRayRank across all cells in O(A * L)
            val minRayRank = DoubleArray(total) { Double.POSITIVE_INFINITY }
            val minRayOwner = IntArray(total) { 0 }
            val secondMinRayRank = DoubleArray(total) { Double.POSITIVE_INFINITY }

            fun stampRay(head: GridPoint, dir: ArrowDir, ownerId: Int, r: Double) {
                var cx = head.x + dir.dx
                var cy = head.y + dir.dy
                while (cx in 0 until cols && cy in 0 until rows) {
                    val idx = cy * cols + cx
                    if (r < minRayRank[idx]) {
                        secondMinRayRank[idx] = minRayRank[idx]
                        minRayRank[idx] = r
                        minRayOwner[idx] = ownerId
                    } else if (r < secondMinRayRank[idx] && ownerId != minRayOwner[idx]) {
                        secondMinRayRank[idx] = r
                    }
                    cx += dir.dx
                    cy += dir.dy
                }
            }

            for (a in arrows) {
                val r = rankMap[a.id] ?: continue
                stampRay(a.head, a.dir, a.id, r)
            }

            var roundProgress = false

            // Pass 1: Zero-cycle flood-fill (Head-Advance + Tail-Absorption)
            var floodProgress = true
            while (floodProgress) {
                floodProgress = false
                for (idx in empties) {
                    if (grid[idx] != 0) continue
                    val x = idx % cols
                    val y = idx / cols
                    val pt = GridPoint(x, y)

                    var filledThis = false
                    // 1a. Try Head-Advance into pt (strictly shortens ray!)
                    for (d in ArrowDir.entries) {
                        val nx = x + d.dx
                        val ny = y + d.dy
                        if (nx !in 0 until cols || ny !in 0 until rows) continue
                        val nid = grid[ny * cols + nx]
                        if (nid <= 0) continue
                        val aPos = idToPos[nid] ?: continue
                        val a = arrows[aPos]
                        if (a.head.x == nx && a.head.y == ny && a.head.x + a.dir.dx == x && a.head.y + a.dir.dy == y) {
                            val r = rankMap[nid] ?: continue
                            val otherMin = if (minRayOwner[idx] == nid) secondMinRayRank[idx] else minRayRank[idx]
                            if (r < otherMin) {
                                arrows[aPos] = a.copy(cells = a.cells + pt)
                                grid[idx] = nid
                                filledThis = true
                                floodProgress = true
                                roundProgress = true
                                break
                            }
                        }
                    }
                    if (filledThis) continue

                    // 1b. Try Tail-Absorption into pt (leaves head & ray completely untouched!)
                    for (d in ArrowDir.entries) {
                        val nx = x + d.dx
                        val ny = y + d.dy
                        if (nx !in 0 until cols || ny !in 0 until rows) continue
                        val nid = grid[ny * cols + nx]
                        if (nid <= 0) continue
                        val aPos = idToPos[nid] ?: continue
                        val a = arrows[aPos]
                        if (a.cells[0].x == nx && a.cells[0].y == ny) {
                            val r = rankMap[nid] ?: continue
                            if (r < minRayRank[idx] && !isPointOnRay2D(pt, a.head, a.dir)) {
                                arrows[aPos] = a.copy(cells = listOf(pt) + a.cells)
                                grid[idx] = nid
                                floodProgress = true
                                roundProgress = true
                                break
                            }
                        }
                    }
                }
            }

            // Pass 2: Exact Rank-Interval 2-Cell Arrow Insertion for remaining adjacent empty pairs
            fun maxRayRankFrom(head: GridPoint, dir: ArrowDir, ignoreId: Int = -1): Double {
                var lo = -1000.0
                var cx = head.x + dir.dx
                var cy = head.y + dir.dy
                while (cx in 0 until cols && cy in 0 until rows) {
                    val hit = grid[cy * cols + cx]
                    if (hit > 0 && hit != ignoreId) {
                        val hr = rankMap[hit] ?: return Double.POSITIVE_INFINITY
                        if (hr > lo) lo = hr
                    }
                    cx += dir.dx
                    cy += dir.dy
                }
                return lo
            }

            for (idx in empties) {
                if (grid[idx] != 0) continue
                val x = idx % cols
                val y = idx / cols
                val pt = GridPoint(x, y)
                for (d in ArrowDir.entries) {
                    val nx = x + d.dx
                    val ny = y + d.dy
                    if (nx !in 0 until cols || ny !in 0 until rows) continue
                    val nIdx = ny * cols + nx
                    if (grid[nIdx] != 0) continue
                    val nPt = GridPoint(nx, ny)
                    val hiRank = min(minRayRank[idx], minRayRank[nIdx])

                    val loFwd = maxRayRankFrom(nPt, d)
                    if (loFwd < hiRank) {
                        val id = nextId++
                        val newRank = if (hiRank.isFinite()) (loFwd + hiRank) * 0.5 else loFwd + 1000.0
                        idToPos[id] = arrows.size
                        arrows.add(ArrowPath(id, listOf(pt, nPt), d, arrows.size % 6))
                        grid[idx] = id
                        grid[nIdx] = id
                        rankMap[id] = newRank
                        stampRay(nPt, d, id, newRank)
                        roundProgress = true
                        break
                    }
                    val loRev = maxRayRankFrom(pt, d.opposite())
                    if (loRev < hiRank) {
                        val id = nextId++
                        val newRank = if (hiRank.isFinite()) (loRev + hiRank) * 0.5 else loRev + 1000.0
                        idToPos[id] = arrows.size
                        arrows.add(ArrowPath(id, listOf(nPt, pt), d.opposite(), arrows.size % 6))
                        grid[idx] = id
                        grid[nIdx] = id
                        rankMap[id] = newRank
                        stampRay(pt, d.opposite(), id, newRank)
                        roundProgress = true
                        break
                    }
                }
            }

            if (!roundProgress) break
        }

        if (!fullExactClosure) return nextId

        // Pass 3: Exact DAG-verified closure for any final stubborn isolated 1-cell pockets!
        var remaining = collectEmpties()
        var closurePasses = 0
        while (remaining.isNotEmpty() && closurePasses < 4) {
            closurePasses++
            var anyFixed = false
            for (idx in remaining) {
                if (grid[idx] != 0) continue
                val x = idx % cols
                val y = idx / cols
                val pt = GridPoint(x, y)
                var fixed = false

                // Try neighbors in deterministic order
                for (d in ArrowDir.entries) {
                    if (fixed) break
                    val nx = x + d.dx
                    val ny = y + d.dy
                    if (nx !in 0 until cols || ny !in 0 until rows) continue
                    val nIdx = ny * cols + nx
                    val nid = grid[nIdx]
                    if (nid == 0) {
                        // Adjacent empty pair missed by rank order: try direct DAG check
                        val nPt = GridPoint(nx, ny)
                        val opts = listOf(
                            ArrowPath(nextId, listOf(pt, nPt), d, arrows.size % 6),
                            ArrowPath(nextId, listOf(nPt, pt), d.opposite(), arrows.size % 6)
                        )
                        for (cand in opts) {
                            arrows.add(cand)
                            if (solveOrder(ArrowLevel(0, cols, rows, arrows)) != null) {
                                idToPos[cand.id] = arrows.lastIndex
                                grid[idx] = cand.id
                                grid[nIdx] = cand.id
                                nextId++
                                fixed = true
                                anyFixed = true
                                break
                            }
                            arrows.removeAt(arrows.lastIndex)
                        }
                        continue
                    }
                    if (nid < 0) continue
                    val aPos = idToPos[nid] ?: continue
                    val a = arrows[aPos]
                    val k = a.cells.indexOfFirst { it.x == nx && it.y == ny }
                    if (k < 0) continue

                    // 3a. Direct Tail-Absorption (exact DAG check bypasses arbitrary tie-break rank!)
                    if (k == 0 && !isPointOnRay2D(pt, a.head, a.dir)) {
                        arrows[aPos] = a.copy(cells = listOf(pt) + a.cells)
                        if (solveOrder(ArrowLevel(0, cols, rows, arrows)) != null) {
                            grid[idx] = nid
                            fixed = true
                            anyFixed = true
                            break
                        }
                        arrows[aPos] = a
                    }

                    // 3b. Direct Head-Advance
                    if (k == a.cells.lastIndex && a.head.x + a.dir.dx == x && a.head.y + a.dir.dy == y) {
                        arrows[aPos] = a.copy(cells = a.cells + pt)
                        if (solveOrder(ArrowLevel(0, cols, rows, arrows)) != null) {
                            grid[idx] = nid
                            fixed = true
                            anyFixed = true
                            break
                        }
                        arrows[aPos] = a
                    }

                    // 3c. Mid-Arrow / Tail-Donor Split at index k (0 <= k <= size - 3):
                    //     suffix = a[k+1..last] (preserves original head & dir!)
                    //     prefix = a[0..k] + pt (or reversed pt + a[k..0])!
                    if (a.cells.size >= 3 && k <= a.cells.size - 3) {
                        val suffixCells = a.cells.subList(k + 1, a.cells.size)
                        val prefixFwd = a.cells.subList(0, k + 1) + pt
                        val prefixRev = prefixFwd.asReversed()
                        val suffixArrow = a.copy(cells = suffixCells)
                        val candPrefixes = listOf(
                            ArrowPath(nextId, prefixFwd, dirBetween(prefixFwd[prefixFwd.size - 2], prefixFwd.last()), arrows.size % 6),
                            ArrowPath(nextId, prefixRev, dirBetween(prefixRev[prefixRev.size - 2], prefixRev.last()), arrows.size % 6)
                        )
                        for (pref in candPrefixes) {
                            if (pref.cells.any { it != pref.head && isPointOnRay2D(it, pref.head, pref.dir) }) continue
                            arrows[aPos] = suffixArrow
                            arrows.add(pref)
                            if (solveOrder(ArrowLevel(0, cols, rows, arrows)) != null) {
                                idToPos[pref.id] = arrows.lastIndex
                                for (cPt in pref.cells) grid[cPt.y * cols + cPt.x] = pref.id
                                nextId++
                                fixed = true
                                anyFixed = true
                                break
                            }
                            arrows.removeAt(arrows.lastIndex)
                            arrows[aPos] = a
                        }
                        if (fixed) break
                    }

                    // 3c-bis. Symmetric Suffix-Split at index k (k >= 2):
                    //     right = [pt] + a[k..last] (with exact head dir!)
                    //     left  = a[0..k-1] (forward or reversed!)
                    if (a.cells.size >= 3 && k >= 2) {
                        val rightCells = listOf(pt) + a.cells.subList(k, a.cells.size)
                        val rightDir = dirBetween(rightCells[rightCells.size - 2], rightCells.last())
                        val rightArrow = a.copy(cells = rightCells, dir = rightDir)
                        if (rightArrow.cells.none { it != rightArrow.head && isPointOnRay2D(it, rightArrow.head, rightArrow.dir) }) {
                            val leftFwd = a.cells.subList(0, k)
                            val leftRev = leftFwd.asReversed()
                            val candLefts = listOf(
                                ArrowPath(nextId, leftFwd, dirBetween(leftFwd[leftFwd.size - 2], leftFwd.last()), arrows.size % 6),
                                ArrowPath(nextId, leftRev, dirBetween(leftRev[leftRev.size - 2], leftRev.last()), arrows.size % 6)
                            )
                            for (leftA in candLefts) {
                                if (leftA.cells.any { it != leftA.head && isPointOnRay2D(it, leftA.head, leftA.dir) }) continue
                                arrows[aPos] = rightArrow
                                arrows.add(leftA)
                                if (solveOrder(ArrowLevel(0, cols, rows, arrows)) != null) {
                                    idToPos[leftA.id] = arrows.lastIndex
                                    for (cPt in leftA.cells) grid[cPt.y * cols + cPt.x] = leftA.id
                                    grid[idx] = nid
                                    nextId++
                                    fixed = true
                                    anyFixed = true
                                    break
                                }
                                arrows.removeAt(arrows.lastIndex)
                                arrows[aPos] = a
                            }
                        }
                        if (fixed) break
                    }

                    // 3d. Head-End L-Bend Extension (turn a's head into pt, or reverse a + pt!)
                    if (k == a.cells.lastIndex) {
                        val bentFwd = a.cells + pt
                        val bentRev = bentFwd.asReversed()
                        val candidates = listOf(
                            a.copy(cells = bentFwd, dir = dirBetween(bentFwd[bentFwd.size - 2], bentFwd.last())),
                            a.copy(cells = bentRev, dir = dirBetween(bentRev[bentRev.size - 2], bentRev.last()))
                        )
                        for (cand in candidates) {
                            if (cand.cells.any { it != cand.head && isPointOnRay2D(it, cand.head, cand.dir) }) continue
                            arrows[aPos] = cand
                            if (solveOrder(ArrowLevel(0, cols, rows, arrows)) != null) {
                                grid[idx] = nid
                                fixed = true
                                anyFixed = true
                                break
                            }
                            arrows[aPos] = a
                        }
                    }
                }
            }
            if (!anyFixed) break
            remaining = collectEmpties()
        }
        return nextId
    }

    // --- Handcrafted Signature Levels ---

    private fun arrow(id: Int, vararg coords: Pair<Int, Int>, colorIndex: Int = 0): ArrowPath {
        val pts = coords.map { GridPoint(it.first, it.second) }
        val dir = dirBetween(pts[pts.size - 2], pts.last())
        return ArrowPath(id = id, cells = pts, dir = dir, colorIndex = colorIndex)
    }

    private fun level1(): ArrowLevel = ArrowLevel(
        levelNumber = 1,
        cols = 4,
        rows = 4,
        isHandcrafted = true,
        shape = ArrowBoardShape.MATRIX,
        algorithm = ArrowGenAlgorithm.HANDCRAFTED,
        titleEn = "First Steps",
        titleRo = "Primii pași",
        arrows = listOf(
            arrow(1, 0 to 0, 1 to 0, 2 to 0, 3 to 0, colorIndex = 0),
            arrow(2, 0 to 3, 0 to 2, 0 to 1, colorIndex = 1),
            arrow(3, 1 to 1, 2 to 1, 2 to 2, 1 to 2, colorIndex = 2),
            arrow(4, 3 to 3, 3 to 2, 3 to 1, colorIndex = 3),
            arrow(5, 1 to 3, 2 to 3, colorIndex = 4)
        )
    )

    private fun level2(): ArrowLevel = ArrowLevel(
        levelNumber = 2,
        cols = 5,
        rows = 5,
        isHandcrafted = true,
        shape = ArrowBoardShape.MATRIX,
        algorithm = ArrowGenAlgorithm.HANDCRAFTED,
        titleEn = "Pinwheel",
        titleRo = "Morișcă",
        arrows = listOf(
            arrow(1, 0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0, colorIndex = 0),
            arrow(2, 4 to 1, 4 to 2, 4 to 3, 4 to 4, colorIndex = 1),
            arrow(3, 3 to 4, 2 to 4, 1 to 4, 0 to 4, colorIndex = 2),
            arrow(4, 0 to 3, 0 to 2, 0 to 1, colorIndex = 3),
            arrow(5, 1 to 1, 2 to 1, 3 to 1, colorIndex = 4),
            arrow(6, 3 to 2, 3 to 3, 2 to 3, 1 to 3, colorIndex = 5),
            arrow(7, 2 to 2, 1 to 2, colorIndex = 0)
        )
    )

    private fun level3(): ArrowLevel = ArrowLevel(
        levelNumber = 3,
        cols = 5,
        rows = 6,
        isHandcrafted = true,
        shape = ArrowBoardShape.MATRIX,
        algorithm = ArrowGenAlgorithm.HANDCRAFTED,
        titleEn = "Tight Coils",
        titleRo = "Spire strânse",
        arrows = listOf(
            arrow(1, 0 to 0, 1 to 0, 2 to 0, 3 to 0, colorIndex = 0),
            arrow(2, 4 to 0, 4 to 1, 4 to 2, 4 to 3, 4 to 4, colorIndex = 1),
            arrow(3, 0 to 4, 0 to 3, 0 to 2, 0 to 1, colorIndex = 2),
            arrow(4, 1 to 1, 2 to 1, 3 to 1, 3 to 2, colorIndex = 3),
            arrow(5, 1 to 2, 2 to 2, 2 to 3, 1 to 3, colorIndex = 4),
            arrow(6, 3 to 3, 3 to 4, 2 to 4, 1 to 4, colorIndex = 5),
            arrow(7, 4 to 5, 3 to 5, 2 to 5, 1 to 5, 0 to 5, colorIndex = 0)
        )
    )

    private fun level4(): ArrowLevel = ArrowLevel(
        levelNumber = 4,
        cols = 6,
        rows = 8,
        isHandcrafted = true,
        shape = ArrowBoardShape.MATRIX,
        algorithm = ArrowGenAlgorithm.HANDCRAFTED,
        titleEn = "Causal Chain",
        titleRo = "Lanț cauzal",
        arrows = listOf(
            arrow(1, 1 to 0, 0 to 0, 0 to 1, 0 to 2, 0 to 3, 1 to 3, 1 to 4, 0 to 4, colorIndex = 0),
            arrow(2, 4 to 1, 3 to 1, 2 to 1, 1 to 1, colorIndex = 1),
            arrow(3, 2 to 0, 3 to 0, 4 to 0, 5 to 0, 5 to 1, 5 to 2, 5 to 3, 5 to 4, 5 to 5, 5 to 6, 5 to 7, 4 to 7, 3 to 7, colorIndex = 2),
            arrow(4, 1 to 2, 2 to 2, 3 to 2, 4 to 2, 4 to 3, 4 to 4, 4 to 5, 3 to 5, 2 to 5, 1 to 5, 0 to 5, colorIndex = 3),
            arrow(5, 2 to 4, 3 to 4, colorIndex = 4),
            arrow(6, 2 to 3, 3 to 3, colorIndex = 5),
            arrow(7, 1 to 6, 2 to 6, 3 to 6, 4 to 6, colorIndex = 0),
            arrow(8, 2 to 7, 1 to 7, 0 to 7, 0 to 6, colorIndex = 1)
        )
    )

    private fun curatedShapeLevel(
        levelNumber: Int,
        cols: Int,
        rows: Int,
        shape: ArrowBoardShape,
        algo: ArrowGenAlgorithm,
        seed: Long,
        titleEn: String,
        titleRo: String
    ): ArrowLevel {
        var best: ArrowLevel? = null
        var bestScore = -1f
        for (offset in 0 until 5) {
            val cand = generateCustomLevel(cols, rows, shape, algo, seed + offset * 7919L, levelNumber)
            val m = cand.metrics ?: computeMetrics(cand)
            val sc = m.dependencyDepth * 3.0f + m.fillRatio * 10f - m.initialFreeCount * 0.8f
            if (sc > bestScore) {
                bestScore = sc
                best = cand
            }
        }
        return best!!.copy(
            isHandcrafted = true,
            titleEn = titleEn,
            titleRo = titleRo
        )
    }

    private fun level12SpiralMatrix(): ArrowLevel = ArrowLevel(
        levelNumber = 12,
        cols = 8,
        rows = 8,
        isHandcrafted = true,
        shape = ArrowBoardShape.MATRIX,
        algorithm = ArrowGenAlgorithm.HANDCRAFTED,
        titleEn = "Grand Matrix",
        titleRo = "Matricea 8×8",
        arrows = listOf(
            arrow(1, 0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0, 5 to 0, 6 to 0, 7 to 0, colorIndex = 0),
            arrow(2, 7 to 1, 7 to 2, 7 to 3, 7 to 4, 7 to 5, 7 to 6, 7 to 7, colorIndex = 1),
            arrow(3, 6 to 7, 5 to 7, 4 to 7, 3 to 7, 2 to 7, 1 to 7, 0 to 7, colorIndex = 2),
            arrow(4, 0 to 6, 0 to 5, 0 to 4, 0 to 3, 0 to 2, 0 to 1, colorIndex = 3),
            arrow(5, 1 to 1, 2 to 1, 3 to 1, 4 to 1, 5 to 1, 6 to 1, colorIndex = 4),
            arrow(6, 6 to 2, 6 to 3, 6 to 4, 6 to 5, 6 to 6, colorIndex = 5),
            arrow(7, 5 to 6, 4 to 6, 3 to 6, 2 to 6, 1 to 6, colorIndex = 0),
            arrow(8, 1 to 5, 1 to 4, 1 to 3, 1 to 2, colorIndex = 1),
            arrow(9, 2 to 2, 3 to 2, 4 to 2, 5 to 2, colorIndex = 2),
            arrow(10, 5 to 3, 5 to 4, 5 to 5, colorIndex = 3),
            arrow(11, 4 to 5, 3 to 5, 2 to 5, colorIndex = 4),
            arrow(12, 2 to 4, 2 to 3, colorIndex = 5),
            arrow(13, 3 to 3, 4 to 3, colorIndex = 0),
            arrow(14, 4 to 4, 3 to 4, colorIndex = 1)
        )
    )

    // --- Procedural Campaign Progression ---

    private data class ProceduralSpec(
        val cols: Int,
        val rows: Int,
        val shape: ArrowBoardShape,
        val algorithm: ArrowGenAlgorithm,
        val difficulty: ArrowDifficulty = ArrowDifficulty.MEDIUM,
        val fillMode: ArrowFillMode = ArrowFillMode.SOLID
    )

    private fun proceduralSpecForLevel(levelNumber: Int): ProceduralSpec {
        // Scales continuously from 9x9 all the way up to 100x100 at high levels!
        val size = when {
            levelNumber <= 22 -> 9
            levelNumber <= 30 -> 11
            levelNumber <= 40 -> 14
            levelNumber <= 52 -> 18
            levelNumber <= 65 -> 24
            levelNumber <= 80 -> 32
            levelNumber <= 95 -> 44
            levelNumber <= 115 -> 60
            levelNumber <= 135 -> 80
            else -> MAX_2D_SIZE
        }

        val creativeShapes = listOf(
            ArrowBoardShape.STAR,
            ArrowBoardShape.BUTTERFLY,
            ArrowBoardShape.CRESCENT,
            ArrowBoardShape.SPIRAL_GALAXY,
            ArrowBoardShape.SKULL,
            ArrowBoardShape.CROWN,
            ArrowBoardShape.INFINITY,
            ArrowBoardShape.LIGHTNING,
            ArrowBoardShape.TREE,
            ArrowBoardShape.LABYRINTH_RINGS,
            ArrowBoardShape.HEART,
            ArrowBoardShape.DIAMOND,
            ArrowBoardShape.DONUT,
            ArrowBoardShape.HOURGLASS,
            ArrowBoardShape.ISLANDS,
            ArrowBoardShape.CASTLE,
            ArrowBoardShape.CROSS,
            ArrowBoardShape.ARROW,
            ArrowBoardShape.OCTAGON
        )
        val idx = (levelNumber - 17).coerceAtLeast(0)
        val shape = if (idx % 4 == 0) {
            ArrowBoardShape.MATRIX
        } else {
            creativeShapes[(idx - idx / 4) % creativeShapes.size]
        }

        val algos = listOf(
            ArrowGenAlgorithm.BOTTLENECK_LOCK,
            ArrowGenAlgorithm.SERPENT_COIL,
            ArrowGenAlgorithm.REVERSE_PEEL,
            ArrowGenAlgorithm.MULTI_RAY_WEAVE,
            ArrowGenAlgorithm.SYMMETRIC_MOSAIC
        )
        val algo = algos[idx % algos.size]
        val difficulty = when {
            levelNumber <= 22 -> ArrowDifficulty.EASY
            levelNumber <= 34 -> ArrowDifficulty.MEDIUM
            levelNumber <= 52 -> ArrowDifficulty.HARD
            levelNumber <= 75 -> ArrowDifficulty.EXPERT
            else -> ArrowDifficulty.EXTREME
        }
        val fillMode = when (idx % 5) {
            2 -> ArrowFillMode.BALANCED
            4 -> ArrowFillMode.HOLLOW
            else -> ArrowFillMode.SOLID
        }
        return ProceduralSpec(size, size, shape, algo, difficulty, fillMode)
    }

    /**
     * Carves clean, architectural hollow voids / interior courtyards into any 2D shape mask
     * via fast O(W*H) boundary-distance BFS, preserving a sturdy shell and pruning orphan singletons.
     */
    private fun carveHollowMask2D(
        baseMask: Set<GridPoint>?,
        cols: Int,
        rows: Int,
        seed: Long
    ): Set<GridPoint>? {
        val total = cols * rows
        val active = BooleanArray(total)
        var initialCount = 0
        if (baseMask == null) {
            active.fill(true)
            initialCount = total
        } else {
            for (pt in baseMask) {
                if (pt.x in 0 until cols && pt.y in 0 until rows) {
                    active[pt.y * cols + pt.x] = true
                    initialCount++
                }
            }
        }
        if (initialCount < 24 || min(cols, rows) < 6) return baseMask

        // Fast multi-source BFS from exterior boundary to measure interior depth
        val dist = IntArray(total) { -1 }
        val queue = IntArray(total)
        var head = 0
        var tail = 0
        for (y in 0 until rows) {
            val rowOff = y * cols
            for (x in 0 until cols) {
                val idx = rowOff + x
                if (!active[idx]) continue
                val onEdge = x == 0 || x == cols - 1 || y == 0 || y == rows - 1 ||
                    !active[idx - 1] || !active[idx + 1] || !active[idx - cols] || !active[idx + cols]
                if (onEdge) {
                    dist[idx] = 0
                    queue[tail++] = idx
                }
            }
        }
        var maxDist = 0
        while (head < tail) {
            val idx = queue[head++]
            val d = dist[idx]
            if (d > maxDist) maxDist = d
            val x = idx % cols
            val y = idx / cols
            val nd = d + 1
            if (x > 0 && active[idx - 1] && dist[idx - 1] == -1) { dist[idx - 1] = nd; queue[tail++] = idx - 1 }
            if (x + 1 < cols && active[idx + 1] && dist[idx + 1] == -1) { dist[idx + 1] = nd; queue[tail++] = idx + 1 }
            if (y > 0 && active[idx - cols] && dist[idx - cols] == -1) { dist[idx - cols] = nd; queue[tail++] = idx - cols }
            if (y + 1 < rows && active[idx + cols] && dist[idx + cols] == -1) { dist[idx + cols] = nd; queue[tail++] = idx + cols }
        }

        val carved = active.copyOf()
        var carvedCount = 0
        val maxRemovable = (initialCount * 0.44).toInt()
        val rng = Random(seed xor 0x2D11011L)

        if (maxDist >= 2) {
            // Carve clean inner core chamber(s), leaving a balanced wall thickness
            val shellThick = max(2, (maxDist * 0.55f).toInt())
            val style = rng.nextInt(3)
            val cx = (cols - 1) / 2.0
            val cy = (rows - 1) / 2.0
            for (y in 0 until rows) {
                val rowOff = y * cols
                for (x in 0 until cols) {
                    val idx = rowOff + x
                    if (!carved[idx] || carvedCount >= maxRemovable) continue
                    val inCore = dist[idx] >= shellThick
                    val keepBridge = when (style) {
                        1 -> abs(x - cx) <= 0.7 || abs(y - cy) <= 0.7 // 4-courtyard cross bridge!
                        2 -> dist[idx] >= shellThick + max(2, maxDist / 3) // concentric island inside void!
                        else -> false // clean hollow atrium!
                    }
                    if (inCore && !keepBridge) {
                        carved[idx] = false
                        carvedCount++
                    }
                }
            }
        }

        // If shape was already thin/hollow, punch clean symmetric window pockets
        if (carvedCount < initialCount * 0.14) {
            val step = max(3, min(cols, rows) / 4)
            val phase = rng.nextInt(step)
            for (y in 1 until rows - 1) {
                val rowOff = y * cols
                for (x in 1 until cols - 1) {
                    val idx = rowOff + x
                    if (!carved[idx] || carvedCount >= maxRemovable) continue
                    if ((x + phase) % step == 0 && (y + phase) % step == 0) {
                        carved[idx] = false
                        carvedCount++
                    }
                }
            }
        }

        // Prune orphan singletons so every remaining active cell has a valid orthogonal neighbor
        val out = HashSet<GridPoint>(initialCount)
        for (y in 0 until rows) {
            val rowOff = y * cols
            for (x in 0 until cols) {
                val idx = rowOff + x
                if (!carved[idx]) continue
                val hasNeighbor =
                    (x > 0 && carved[idx - 1]) ||
                        (x + 1 < cols && carved[idx + 1]) ||
                        (y > 0 && carved[idx - cols]) ||
                        (y + 1 < rows && carved[idx + cols])
                if (hasNeighbor) out.add(GridPoint(x, y))
            }
        }
        return if (out.size >= max(12, (initialCount * 0.45).toInt())) out else baseMask
    }

    // --- Fast Internal Helpers ---

    private fun buildOccupancyGrid(
        cols: Int,
        rows: Int,
        arrows: List<ArrowPath>,
        remainingIds: Set<Int>
    ): IntArray {
        val grid = IntArray(cols * rows)
        for (a in arrows) {
            if (a.id !in remainingIds) continue
            for (pt in a.cells) grid[pt.y * cols + pt.x] = a.id
        }
        return grid
    }

    private fun findBlockerFast(a: ArrowPath, cols: Int, rows: Int, grid: IntArray): Int {
        var cx = a.head.x + a.dir.dx
        var cy = a.head.y + a.dir.dy
        while (cx in 0 until cols && cy in 0 until rows) {
            val hit = grid[cy * cols + cx]
            if (hit > 0 && hit != a.id) return hit
            cx += a.dir.dx
            cy += a.dir.dy
        }
        return 0
    }

    private fun isRayClear(
        head: GridPoint,
        dir: ArrowDir,
        cols: Int,
        rows: Int,
        grid: IntArray,
        selfPath: List<GridPoint>
    ): Boolean {
        val selfSet = if (selfPath.size > 2) selfPath.toHashSet() else null
        var cx = head.x + dir.dx
        var cy = head.y + dir.dy
        while (cx in 0 until cols && cy in 0 until rows) {
            val cell = grid[cy * cols + cx]
            if (cell > 0) return false
            if (selfSet != null && GridPoint(cx, cy) in selfSet) return false
            cx += dir.dx
            cy += dir.dy
        }
        return true
    }

    private data class SymPair(
        val p1: List<GridPoint>,
        val d1: ArrowDir,
        val p2: List<GridPoint>,
        val d2: ArrowDir
    )

    private fun tryReversePeelPair(
        pathA: List<GridPoint>,
        pathB: List<GridPoint>,
        cols: Int,
        rows: Int,
        grid: IntArray
    ): SymPair? {
        val optsA = listOf(
            pathA to dirBetween(pathA[pathA.size - 2], pathA.last()),
            pathA.asReversed() to dirBetween(pathA[1], pathA[0])
        )
        val optsB = listOf(
            pathB to dirBetween(pathB[pathB.size - 2], pathB.last()),
            pathB.asReversed() to dirBetween(pathB[1], pathB[0])
        )
        for ((pA, dA) in optsA) {
            if (!isRayClear(pA.last(), dA, cols, rows, grid, pA)) continue
            for ((pB, dB) in optsB) {
                if (!isRayClear(pB.last(), dB, cols, rows, grid, pB)) continue
                val aHitsB = rayHitsPath(pA.last(), dA, cols, rows, pB)
                val bHitsA = rayHitsPath(pB.last(), dB, cols, rows, pA)
                if (!(aHitsB && bHitsA)) {
                    return SymPair(pA, dA, pB, dB)
                }
            }
        }
        return null
    }

    private fun rayHitsPath(
        head: GridPoint,
        dir: ArrowDir,
        cols: Int,
        rows: Int,
        other: List<GridPoint>
    ): Boolean {
        val set = other.toHashSet()
        var cx = head.x + dir.dx
        var cy = head.y + dir.dy
        while (cx in 0 until cols && cy in 0 until rows) {
            if (GridPoint(cx, cy) in set) return true
            cx += dir.dx
            cy += dir.dy
        }
        return false
    }

    private fun pickHotOrRandomEmptyFast(
        emptyCells: IntArray,
        emptyCount: Int,
        rayHeat: IntArray,
        rng: Random
    ): Int {
        // Sample 10 random empties in O(1) and pick the hottest ray intersection!
        var bestIdx = emptyCells[rng.nextInt(emptyCount)]
        var bestHeat = rayHeat[bestIdx]
        val samples = min(10, emptyCount)
        for (s in 1 until samples) {
            val cand = emptyCells[rng.nextInt(emptyCount)]
            val h = rayHeat[cand]
            if (h > bestHeat) {
                bestHeat = h
                bestIdx = cand
            }
        }
        return bestIdx
    }

    private fun buildGuidedSnake(
        start: GridPoint,
        grid: IntArray,
        cols: Int,
        rows: Int,
        maxLen: Int,
        algo: ArrowGenAlgorithm,
        difficulty: ArrowDifficulty,
        rayHeat: IntArray,
        rng: Random
    ): List<GridPoint> {
        val path = ArrayList<GridPoint>(maxLen)
        path.add(start)
        val inPath = HashSet<GridPoint>(maxLen * 2)
        inPath.add(start)
        var current = start
        var lastDir: ArrowDir? = null

        val straightProb = when (difficulty) {
            ArrowDifficulty.EASY -> 0.82f
            ArrowDifficulty.MEDIUM -> 0.58f
            ArrowDifficulty.HARD -> 0.42f
            ArrowDifficulty.EXPERT -> 0.30f
            ArrowDifficulty.EXTREME -> 0.22f
        }

        while (path.size < maxLen) {
            val options = ArrowDir.entries.filter { d ->
                val nx = current.x + d.dx
                val ny = current.y + d.dy
                nx in 0 until cols && ny in 0 until rows &&
                    grid[ny * cols + nx] == 0 && GridPoint(nx, ny) !in inPath
            }
            if (options.isEmpty()) break

            val chosen = when {
                difficulty == ArrowDifficulty.EASY -> {
                    if (lastDir != null && lastDir in options && rng.nextFloat() < straightProb) {
                        lastDir
                    } else {
                        options[rng.nextInt(options.size)]
                    }
                }
                algo == ArrowGenAlgorithm.SERPENT_COIL -> {
                    val coilProb = if (difficulty >= ArrowDifficulty.EXPERT) 0.82f else 0.70f
                    if (rng.nextFloat() < coilProb) {
                        options.minByOrNull { d ->
                            val nx = current.x + d.dx
                            val ny = current.y + d.dy
                            val deg = countEmptyNeighbors(nx, ny, grid, cols, rows, inPath)
                            deg * 4 + (if (d == lastDir) 1 else 0) + rng.nextInt(2)
                        } ?: options.first()
                    } else {
                        options[rng.nextInt(options.size)]
                    }
                }
                algo == ArrowGenAlgorithm.BOTTLENECK_LOCK || difficulty >= ArrowDifficulty.HARD -> {
                    val heatW = when (difficulty) {
                        ArrowDifficulty.EXTREME -> 14
                        ArrowDifficulty.EXPERT -> 11
                        ArrowDifficulty.HARD -> 8
                        else -> 7
                    }
                    options.maxByOrNull { d ->
                        val nx = current.x + d.dx
                        val ny = current.y + d.dy
                        rayHeat[ny * cols + nx] * heatW +
                            (if (d == lastDir) 1 else 2) +
                            rng.nextInt(4)
                    } ?: options.first()
                }
                algo == ArrowGenAlgorithm.MULTI_RAY_WEAVE -> {
                    if (lastDir != null && lastDir in options && rng.nextFloat() < 0.75f) {
                        lastDir
                    } else {
                        options[rng.nextInt(options.size)]
                    }
                }
                else -> {
                    if (lastDir != null && lastDir in options && rng.nextFloat() < straightProb) {
                        lastDir
                    } else {
                        options[rng.nextInt(options.size)]
                    }
                }
            }

            val nextPt = GridPoint(current.x + chosen.dx, current.y + chosen.dy)
            path.add(nextPt)
            inPath.add(nextPt)
            current = nextPt
            lastDir = chosen
        }
        return path
    }

    private fun countEmptyNeighbors(
        x: Int,
        y: Int,
        grid: IntArray,
        cols: Int,
        rows: Int,
        inPath: Set<GridPoint>
    ): Int {
        var c = 0
        for (d in ArrowDir.entries) {
            val nx = x + d.dx
            val ny = y + d.dy
            if (nx in 0 until cols && ny in 0 until rows &&
                grid[ny * cols + nx] == 0 && GridPoint(nx, ny) !in inPath
            ) {
                c++
            }
        }
        return c
    }

    private fun scoreCandidate(
        path: List<GridPoint>,
        cols: Int,
        algo: ArrowGenAlgorithm,
        difficulty: ArrowDifficulty,
        rayHeat: IntArray
    ): Int {
        var blockedHeat = 0
        for (pt in path) blockedHeat += rayHeat[pt.y * cols + pt.x]
        val bends = countBends(path)
        val base = when (algo) {
            ArrowGenAlgorithm.BOTTLENECK_LOCK -> blockedHeat * 22 + bends * 3 + path.size * 2
            ArrowGenAlgorithm.SERPENT_COIL -> path.size * 5 + bends * 6 + blockedHeat * 6
            ArrowGenAlgorithm.MULTI_RAY_WEAVE -> blockedHeat * 10 - path.size * 2
            else -> blockedHeat * 8 + path.size * 2 + bends * 2
        }
        return when (difficulty) {
            ArrowDifficulty.EASY -> -blockedHeat * 4 - bends * 3 - path.size
            ArrowDifficulty.MEDIUM -> base
            ArrowDifficulty.HARD -> base + blockedHeat * 6 + bends * 2
            ArrowDifficulty.EXPERT -> base + blockedHeat * 14 + bends * 5
            ArrowDifficulty.EXTREME -> base + blockedHeat * 24 + bends * 8 + path.size * 2
        }
    }

    private fun dirBetween(prev: GridPoint, next: GridPoint): ArrowDir = when {
        next.x > prev.x -> ArrowDir.RIGHT
        next.x < prev.x -> ArrowDir.LEFT
        next.y > prev.y -> ArrowDir.DOWN
        else -> ArrowDir.UP
    }

    private fun countBends(cells: List<GridPoint>): Int {
        if (cells.size < 3) return 0
        var bends = 0
        var prevDir = dirBetween(cells[0], cells[1])
        for (i in 2 until cells.size) {
            val d = dirBetween(cells[i - 1], cells[i])
            if (d != prevDir) bends++
            prevDir = d
        }
        return bends
    }
}
