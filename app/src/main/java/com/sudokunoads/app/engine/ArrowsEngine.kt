package com.sudokunoads.app.engine

import com.sudokunoads.app.model.ArrowBoardShape
import com.sudokunoads.app.model.ArrowDir
import com.sudokunoads.app.model.ArrowGenAlgorithm
import com.sudokunoads.app.model.ArrowLevel
import com.sudokunoads.app.model.ArrowLevelMetrics
import com.sudokunoads.app.model.ArrowPath
import com.sudokunoads.app.model.GridPoint
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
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
 * Algorithmic Arrow Maze ("Arrows GO!") 2D Engine:
 * - Supports standard N x M matrices AND 10 geometric shape silhouettes (masked matrices).
 * - Rays cast across the full bounding matrix (including voids/channels between islands or holes!).
 * - 5 distinct procedural generation algorithms powered by constructive Reverse-Peel DAG invariants
 *   so even large 12x12..14x14 matrices generate in milliseconds with deep causal chains and
 *   100% verified zero-overlap solvability.
 */
object ArrowsEngine {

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
     * Preserves every intermediate 90-degree bend so complex winding arrows slither along
     * their own trajectory like a snake through a pipe.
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

    /** Generates a clean, symmetric active-cell mask for any shape on a `cols x rows` matrix. */
    fun generateShapeMask(shape: ArrowBoardShape, cols: Int, rows: Int): Set<GridPoint> {
        val raw = HashSet<GridPoint>()
        val cx = (cols - 1) / 2.0
        val cy = (rows - 1) / 2.0
        val rx = max(1.0, (cols - 1) / 2.0)
        val ry = max(1.0, (rows - 1) / 2.0)

        for (y in 0 until rows) {
            for (x in 0 until cols) {
                val nx = (x - cx) / rx // -1..1
                val ny = (y - cy) / ry // -1..1
                val include = when (shape) {
                    ArrowBoardShape.MATRIX -> true

                    ArrowBoardShape.DIAMOND -> {
                        abs(nx) + abs(ny) <= 1.08
                    }

                    ArrowBoardShape.CROSS -> {
                        abs(nx) <= 0.36 || abs(ny) <= 0.36
                    }

                    ArrowBoardShape.OCTAGON -> {
                        abs(nx) + abs(ny) <= 1.48
                    }

                    ArrowBoardShape.DONUT -> {
                        val r = max(abs(nx), abs(ny))
                        val inner = if (min(cols, rows) >= 9) 0.42 else 0.36
                        r >= inner || (abs(nx) + abs(ny) > 0.72)
                    }

                    ArrowBoardShape.HOURGLASS -> {
                        val allowedX = 0.24 + 0.80 * abs(ny)
                        abs(nx) <= allowedX
                    }

                    ArrowBoardShape.ISLANDS -> {
                        // Crisp 2 or 4 islands separated by 1-cell empty ray-bridge channels!
                        val midX = cols / 2
                        val midY = rows / 2
                        val splitX = x != midX
                        val splitY = if (rows >= 7) y != midY else true
                        splitX && splitY
                    }

                    ArrowBoardShape.HEART -> {
                        // Classic crisp heart implicit curve scaled to [-1.18, 1.18]
                        val hx = nx * 1.22
                        val hy = -(ny - 0.08) * 1.22
                        val v = (hx * hx + hy * hy - 1.0).pow(3) - hx * hx * hy * hy * hy
                        v <= 0.14
                    }

                    ArrowBoardShape.ARROW -> {
                        // Giant upward-pointing arrow silhouette!
                        if (ny <= 0.05) {
                            // Triangular head tapering to top center
                            val progress = (ny + 1.0) / 1.05 // 0 at top, 1 at base of head
                            abs(nx) <= progress * 1.04 + 0.12
                        } else {
                            // Sturdy vertical shaft
                            abs(nx) <= 0.38
                        }
                    }

                    ArrowBoardShape.CASTLE -> {
                        // Crenellated fortress with battlements at top & open courtyard
                        val inTopTurrets = ny < -0.55 && (abs(nx) > 0.55 || abs(nx) < 0.22)
                        val inMainWall = ny >= -0.55
                        val inCourtyard = abs(nx) < 0.34 && ny > -0.15 && ny < 0.50
                        (inTopTurrets || inMainWall) && !inCourtyard
                    }
                }
                if (include) raw.add(GridPoint(x, y))
            }
        }

        // Remove isolated 1-cell orphans (cannot host an arrow of length >= 2)
        val cleaned = raw.filterTo(HashSet()) { pt ->
            ArrowDir.entries.any { d -> GridPoint(pt.x + d.dx, pt.y + d.dy) in raw }
        }
        return if (cleaned.size >= 4) cleaned else {
            // Fallback to full matrix if shape collapses on a tiny grid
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
        val occupied = HashMap<GridPoint, Int>(remainingIds.size * 6)
        for (a in level.arrows) {
            if (a.id == arrowId || a.id !in remainingIds) continue
            for (pt in a.cells) occupied[pt] = a.id
        }
        var cx = target.head.x + target.dir.dx
        var cy = target.head.y + target.dir.dy
        while (cx in 0 until level.cols && cy in 0 until level.rows) {
            val hit = occupied[GridPoint(cx, cy)]
            if (hit != null) return hit
            cx += target.dir.dx
            cy += target.dir.dy
        }
        return null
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

    /** Returns a valid elimination order if 100% solvable, or null if deadlocked. */
    fun solveOrder(level: ArrowLevel): List<Int>? {
        val cols = level.cols
        val rows = level.rows
        val grid = IntArray(cols * rows)
        for (a in level.arrows) {
            for (pt in a.cells) {
                grid[pt.y * cols + pt.x] = a.id
            }
        }
        val remaining = level.arrows.toMutableList()
        val order = ArrayList<Int>(remaining.size)
        while (remaining.isNotEmpty()) {
            var removedAny = false
            val iter = remaining.iterator()
            while (iter.hasNext()) {
                val a = iter.next()
                if (findBlockerFast(a, cols, rows, grid) == 0) {
                    order.add(a.id)
                    for (pt in a.cells) grid[pt.y * cols + pt.x] = 0
                    iter.remove()
                    removedAny = true
                }
            }
            if (!removedAny) return null
        }
        return order
    }

    /** Computes rich graph & geometric difficulty metrics for any 2D arrow level. */
    fun computeMetrics(level: ArrowLevel): ArrowLevelMetrics {
        val cols = level.cols
        val rows = level.rows
        val grid = IntArray(cols * rows)
        for (a in level.arrows) {
            for (pt in a.cells) grid[pt.y * cols + pt.x] = a.id
        }

        // Exact topological wave peeling -> dependencyDepth
        val remaining = level.arrows.toMutableList()
        var waves = 0
        var initialFree = 0
        while (remaining.isNotEmpty()) {
            val waveFree = remaining.filter { findBlockerFast(it, cols, rows, grid) == 0 }
            if (waveFree.isEmpty()) break
            if (waves == 0) initialFree = waveFree.size
            waves++
            for (a in waveFree) {
                for (pt in a.cells) grid[pt.y * cols + pt.x] = 0
            }
            remaining.removeAll(waveFree.toSet())
        }

        val count = level.arrows.size.coerceAtLeast(1)
        val totalCellsUsed = level.arrows.sumOf { it.cells.size }
        val activeTotal = (level.activeCells?.size ?: (cols * rows)).coerceAtLeast(1)
        val totalBends = level.arrows.sumOf { countBends(it.cells) }
        val avgLen = totalCellsUsed.toFloat() / count
        val avgBends = totalBends.toFloat() / count
        val fillRatio = (totalCellsUsed.toFloat() / activeTotal).coerceIn(0f, 1f)

        // Composite difficulty rating (1..5 stars) driven by matrix scale, arrow count, chain depth & bottleneck tightness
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

    /** Validates geometry: bounds, mask compliance, adjacency, self-intersection, overlaps, head dir, solvability. */
    fun validateLevel(level: ArrowLevel): Boolean {
        val seen = HashSet<GridPoint>()
        val mask = level.activeCells
        for (a in level.arrows) {
            if (a.cells.size < 2) return false
            for (pt in a.cells) {
                if (pt.x !in 0 until level.cols || pt.y !in 0 until level.rows) return false
                if (mask != null && pt !in mask) return false
                if (!seen.add(pt)) return false
            }
            for (i in 1 until a.cells.size) {
                val p0 = a.cells[i - 1]
                val p1 = a.cells[i]
                val dist = abs(p1.x - p0.x) + abs(p1.y - p0.y)
                if (dist != 1) return false
            }
            val prev = a.cells[a.cells.size - 2]
            val head = a.head
            if (head.x - prev.x != a.dir.dx || head.y - prev.y != a.dir.dy) return false
        }
        return solveOrder(level) != null
    }

    /** Fast summary for the hub level grid (does not run the generator). */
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
            else -> generateProceduralLevel(safeNum)
        }
        return if (raw.metrics != null) raw else raw.copy(metrics = computeMetrics(raw))
    }

    /**
     * Generates a campaign procedural level whose matrix size, shape variety, and algorithm
     * scale systematically with `levelNumber`.
     */
    fun generateProceduralLevel(levelNumber: Int): ArrowLevel {
        val spec = proceduralSpecForLevel(levelNumber)
        val seed = levelNumber * 2654435761L + 987654321L
        return generateCustomLevel(
            cols = spec.cols,
            rows = spec.rows,
            shape = spec.shape,
            algorithm = spec.algorithm,
            seed = seed,
            levelNumber = levelNumber
        )
    }

    /**
     * Public algorithmic generator for both campaign levels and the Matrix Lab!
     * Produces a 100% verified, zero-overlap, acyclic puzzle for ANY matrix size (4..16),
     * shape silhouette, generation algorithm, and deterministic seed.
     */
    fun generateCustomLevel(
        cols: Int,
        rows: Int,
        shape: ArrowBoardShape,
        algorithm: ArrowGenAlgorithm,
        seed: Long,
        levelNumber: Int = 0
    ): ArrowLevel {
        val safeCols = cols.coerceIn(4, 16)
        val safeRows = rows.coerceIn(4, 16)
        val mask = if (shape == ArrowBoardShape.MATRIX) null else generateShapeMask(shape, safeCols, safeRows)
        val activeCount = mask?.size ?: (safeCols * safeRows)
        val rng = Random(seed)

        // Effective algorithm (HANDCRAFTED defaults to BOTTLENECK_LOCK in custom generator)
        val algo = if (algorithm == ArrowGenAlgorithm.HANDCRAFTED) ArrowGenAlgorithm.BOTTLENECK_LOCK else algorithm

        val grid = IntArray(safeCols * safeRows) // 0 = empty, >0 = arrowId, -1 = masked out
        if (mask != null) {
            for (y in 0 until safeRows) {
                for (x in 0 until safeCols) {
                    if (GridPoint(x, y) !in mask) grid[y * safeCols + x] = -1
                }
            }
        }

        val arrows = mutableListOf<ArrowPath>()
        var nextId = 1
        var filled = 0

        // Live tracking of how many currently-free arrows shoot a ray through each cell!
        // Placing a new reverse-peel arrow on high-ray cells actively locks free arrows -> deep chains!
        val rayHeat = IntArray(safeCols * safeRows)

        fun recomputeRayHeat() {
            rayHeat.fill(0)
            for (a in arrows) {
                if (findBlockerFast(a, safeCols, safeRows, grid) == 0) {
                    var cx = a.head.x + a.dir.dx
                    var cy = a.head.y + a.dir.dy
                    while (cx in 0 until safeCols && cy in 0 until safeRows) {
                        val idx = cy * safeCols + cx
                        if (grid[idx] == 0) rayHeat[idx]++
                        cx += a.dir.dx
                        cy += a.dir.dy
                    }
                }
            }
        }

        fun placeArrow(cells: List<GridPoint>, dir: ArrowDir, colorIdx: Int = 0): ArrowPath {
            val a = ArrowPath(id = nextId++, cells = cells, dir = dir, colorIndex = colorIdx)
            arrows.add(a)
            for (pt in cells) {
                grid[pt.y * safeCols + pt.x] = a.id
            }
            filled += cells.size
            return a
        }

        val (minLen, maxLen) = when (algo) {
            ArrowGenAlgorithm.MULTI_RAY_WEAVE -> 2 to min(4, max(3, min(safeCols, safeRows) / 2))
            ArrowGenAlgorithm.SERPENT_COIL -> 4 to min(16, max(safeCols, safeRows) + 4)
            ArrowGenAlgorithm.BOTTLENECK_LOCK -> 2 to min(11, max(safeCols, safeRows) + 1)
            ArrowGenAlgorithm.SYMMETRIC_MOSAIC -> 2 to min(8, max(safeCols, safeRows) - 1)
            ArrowGenAlgorithm.REVERSE_PEEL, ArrowGenAlgorithm.HANDCRAFTED -> 2 to min(10, max(safeCols, safeRows))
        }

        // Phase 0 (Symmetric Mosaic): place 180-degree rotationally symmetric pairs when mutually acyclic
        if (algo == ArrowGenAlgorithm.SYMMETRIC_MOSAIC) {
            val symTarget = (activeCount * 0.72).toInt()
            val symAttempts = activeCount * 4
            var att = 0
            while (filled < symTarget && att < symAttempts) {
                att++
                val empties = collectEmpties(grid, safeCols, safeRows)
                if (empties.size < 4) break
                val start = empties[rng.nextInt(empties.size)]
                val desiredLen = rng.nextInt(minLen, maxLen + 1)
                val pathA = buildGuidedSnake(start, grid, safeCols, safeRows, desiredLen, algo, rayHeat, rng)
                if (pathA.size < 2) continue
                val pathB = pathA.map { GridPoint(safeCols - 1 - it.x, safeRows - 1 - it.y) }
                // Check disjointness & mask availability for mirror partner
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

        // Phase 1: Fast Constructive Reverse-Peel Packing
        // Mathematical invariant: adding arrow A whose ray hits NO existing arrow in `grid`
        // guarantees A can escape first, and once A exits, the remaining board is already solvable!
        val targetFill = (activeCount * when (algo) {
            ArrowGenAlgorithm.MULTI_RAY_WEAVE -> 0.90
            ArrowGenAlgorithm.SERPENT_COIL -> 0.93
            else -> 0.91
        }).toInt()
        val maxAttempts = (activeCount * 9).coerceIn(120, 2200)
        var attempts = 0
        var emptyCache = collectEmpties(grid, safeCols, safeRows)
        var sinceHeatRefresh = 0

        while (filled < targetFill && attempts < maxAttempts && emptyCache.size >= 2) {
            attempts++
            if (algo == ArrowGenAlgorithm.BOTTLENECK_LOCK && sinceHeatRefresh == 0) {
                recomputeRayHeat()
            }

            val candidatesCount = when (algo) {
                ArrowGenAlgorithm.BOTTLENECK_LOCK -> 6
                ArrowGenAlgorithm.SERPENT_COIL -> 3
                else -> 1
            }

            var bestPath: List<GridPoint>? = null
            var bestDir: ArrowDir? = null
            var bestScore = Int.MIN_VALUE

            for (c in 0 until candidatesCount) {
                // For BOTTLENECK_LOCK, bias starting cells toward hot rays of currently-free arrows!
                val start = if (algo == ArrowGenAlgorithm.BOTTLENECK_LOCK && c < 4) {
                    pickHotOrRandomEmpty(emptyCache, rayHeat, safeCols, rng)
                } else {
                    emptyCache[rng.nextInt(emptyCache.size)]
                }

                val desiredLen = if (algo == ArrowGenAlgorithm.MULTI_RAY_WEAVE) {
                    if (rng.nextFloat() < 0.65f) 2 else rng.nextInt(3, maxLen + 1)
                } else {
                    rng.nextInt(minLen, maxLen + 1)
                }

                val path = buildGuidedSnake(start, grid, safeCols, safeRows, desiredLen, algo, rayHeat, rng)
                if (path.size < 2) continue

                val forwardDir = dirBetween(path[path.size - 2], path.last())
                val revPath = path.asReversed()
                val revDir = dirBetween(revPath[revPath.size - 2], revPath.last())

                // Check forward & reverse against O(max(cols,rows)) clear-ray invariant!
                val forwardClear = isRayClear(path.last(), forwardDir, safeCols, safeRows, grid, path)
                val revClear = isRayClear(revPath.last(), revDir, safeCols, safeRows, grid, revPath)

                val chosen: Pair<List<GridPoint>, ArrowDir>? = when {
                    forwardClear && revClear -> {
                        // Pick orientation whose head sits closer to edge or locks more
                        if (rng.nextBoolean()) path to forwardDir else revPath to revDir
                    }
                    forwardClear -> path to forwardDir
                    revClear -> revPath to revDir
                    else -> null
                }

                if (chosen != null) {
                    val (cPath, cDir) = chosen
                    val score = scoreCandidate(cPath, cDir, safeCols, safeRows, algo, rayHeat)
                    if (score > bestScore) {
                        bestScore = score
                        bestPath = cPath
                        bestDir = cDir
                    }
                }
            }

            if (bestPath != null && bestDir != null) {
                placeArrow(bestPath, bestDir, arrows.size % 6)
                emptyCache = collectEmpties(grid, safeCols, safeRows)
                sinceHeatRefresh = (sinceHeatRefresh + 1) % 2
            }
        }

        // Phase 2: Clean pocket filler (fast reverse-peel 2..3 cell darts, then bounded DAG check for stubborn pockets)
        val remainingEmpties = collectEmpties(grid, safeCols, safeRows).shuffled(rng)
        var dagFallbackBudget = (activeCount / 2).coerceIn(12, 48)
        for (pt in remainingEmpties) {
            if (grid[pt.y * safeCols + pt.x] != 0) continue
            val dirs = ArrowDir.entries.shuffled(rng)
            var placed = false
            for (d in dirs) {
                val nx = pt.x + d.dx
                val ny = pt.y + d.dy
                if (nx !in 0 until safeCols || ny !in 0 until safeRows) continue
                if (grid[ny * safeCols + nx] != 0) continue
                val pair = listOf(pt, GridPoint(nx, ny))
                val pairRev = listOf(GridPoint(nx, ny), pt)

                if (isRayClear(pair.last(), d, safeCols, safeRows, grid, pair)) {
                    placeArrow(pair, d, arrows.size % 6)
                    placed = true
                    break
                } else if (isRayClear(pairRev.last(), d.opposite(), safeCols, safeRows, grid, pairRev)) {
                    placeArrow(pairRev, d.opposite(), arrows.size % 6)
                    placed = true
                    break
                } else if (dagFallbackBudget > 0) {
                    dagFallbackBudget--
                    val trial = ArrowLevel(levelNumber, safeCols, safeRows, arrows + ArrowPath(nextId, pair, d))
                    if (solveOrder(trial) != null) {
                        placeArrow(pair, d, arrows.size % 6)
                        placed = true
                        break
                    } else {
                        val trialRev = ArrowLevel(levelNumber, safeCols, safeRows, arrows + ArrowPath(nextId, pairRev, d.opposite()))
                        if (solveOrder(trialRev) != null) {
                            placeArrow(pairRev, d.opposite(), arrows.size % 6)
                            placed = true
                            break
                        }
                    }
                }
            }
            if (placed) continue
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

    // --- Handcrafted Signature Levels (1..12) ---

    private fun arrow(id: Int, vararg coords: Pair<Int, Int>, colorIndex: Int = 0): ArrowPath {
        val pts = coords.map { GridPoint(it.first, it.second) }
        val dir = dirBetween(pts[pts.size - 2], pts.last())
        return ArrowPath(id = id, cells = pts, dir = dir, colorIndex = colorIndex)
    }

    // Level 1: Friendly 4x4 intro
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

    // Level 2: Clean 5x5 interlocking puzzle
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

    // Level 3: Tight 5x6 coils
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

    // Level 4: Handcrafted 6x8 maze (100% tiled 48/48 cells!)
    // 4-layer causal dependency chain: {1, 4} -> {2, 8} -> 3 -> {5, 6, 7}.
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

    // Curated signature shaped levels (5..11): deterministic high-craft algorithmic seeds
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
        // Pick the deepest, highest-fill board among 6 curated candidate seeds for signature quality
        var best: ArrowLevel? = null
        var bestScore = -1f
        for (offset in 0 until 6) {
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

    // Level 12: Handcrafted 8x8 Concentric Spiral Matrix (64/64 cells, 100% packed!)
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
            // Outer top edge -> exits RIGHT
            arrow(1, 0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0, 5 to 0, 6 to 0, 7 to 0, colorIndex = 0),
            // Outer right edge -> exits DOWN
            arrow(2, 7 to 1, 7 to 2, 7 to 3, 7 to 4, 7 to 5, 7 to 6, 7 to 7, colorIndex = 1),
            // Outer bottom edge -> exits LEFT
            arrow(3, 6 to 7, 5 to 7, 4 to 7, 3 to 7, 2 to 7, 1 to 7, 0 to 7, colorIndex = 2),
            // Outer left edge -> blocked by 1 at (0,0)!
            arrow(4, 0 to 6, 0 to 5, 0 to 4, 0 to 3, 0 to 2, 0 to 1, colorIndex = 3),
            // Ring 2 top -> blocked by 2 at (7,1)!
            arrow(5, 1 to 1, 2 to 1, 3 to 1, 4 to 1, 5 to 1, 6 to 1, colorIndex = 4),
            // Ring 2 right -> blocked by 3 at (6,7)!
            arrow(6, 6 to 2, 6 to 3, 6 to 4, 6 to 5, 6 to 6, colorIndex = 5),
            // Ring 2 bottom -> blocked by 4 at (0,6)!
            arrow(7, 5 to 6, 4 to 6, 3 to 6, 2 to 6, 1 to 6, colorIndex = 0),
            // Ring 2 left -> blocked by 5 at (1,1)!
            arrow(8, 1 to 5, 1 to 4, 1 to 3, 1 to 2, colorIndex = 1),
            // Ring 3 top -> blocked by 6 at (6,2)!
            arrow(9, 2 to 2, 3 to 2, 4 to 2, 5 to 2, colorIndex = 2),
            // Ring 3 right -> blocked by 7 at (5,6)!
            arrow(10, 5 to 3, 5 to 4, 5 to 5, colorIndex = 3),
            // Ring 3 bottom -> blocked by 8 at (1,5)!
            arrow(11, 4 to 5, 3 to 5, 2 to 5, colorIndex = 4),
            // Ring 3 left -> blocked by 9 at (2,2)!
            arrow(12, 2 to 4, 2 to 3, colorIndex = 5),
            // Inner core 2x2 locked deeply at center!
            arrow(13, 3 to 3, 4 to 3, colorIndex = 0), // points RIGHT -> blocked by 10, 6, 2
            arrow(14, 4 to 4, 3 to 4, colorIndex = 1)  // points LEFT -> blocked by 12, 8, 4
        )
    )

    // --- Procedural Campaign Progression ---

    private data class ProceduralSpec(
        val cols: Int,
        val rows: Int,
        val shape: ArrowBoardShape,
        val algorithm: ArrowGenAlgorithm
    )

    private fun proceduralSpecForLevel(levelNumber: Int): ProceduralSpec {
        // Matrix dimension scales cleanly as levels advance (6x6 -> 14x14!)
        val (baseCols, baseRows) = when {
            levelNumber <= 15 -> 7 to 7
            levelNumber <= 20 -> 8 to 8
            levelNumber <= 26 -> 8 to 10
            levelNumber <= 33 -> 9 to 10
            levelNumber <= 40 -> 10 to 10
            levelNumber <= 50 -> 10 to 12
            levelNumber <= 62 -> 12 to 12
            else -> 13 to 14
        }

        // Rich cadence: every 3rd level is a pure Standard Matrix (to spotlight matrix-size scaling),
        // alternating with all 9 silhouette shapes!
        val nonMatrixShapes = listOf(
            ArrowBoardShape.DIAMOND,
            ArrowBoardShape.CROSS,
            ArrowBoardShape.DONUT,
            ArrowBoardShape.HEART,
            ArrowBoardShape.HOURGLASS,
            ArrowBoardShape.ISLANDS,
            ArrowBoardShape.ARROW,
            ArrowBoardShape.CASTLE,
            ArrowBoardShape.OCTAGON
        )
        val idx = (levelNumber - 13).coerceAtLeast(0)
        val shape = if (idx % 3 == 0) {
            ArrowBoardShape.MATRIX
        } else {
            nonMatrixShapes[(idx - idx / 3) % nonMatrixShapes.size]
        }

        val algos = listOf(
            ArrowGenAlgorithm.REVERSE_PEEL,
            ArrowGenAlgorithm.BOTTLENECK_LOCK,
            ArrowGenAlgorithm.SERPENT_COIL,
            ArrowGenAlgorithm.MULTI_RAY_WEAVE,
            ArrowGenAlgorithm.SYMMETRIC_MOSAIC
        )
        val algo = when {
            levelNumber >= 30 && idx % 2 == 1 -> ArrowGenAlgorithm.BOTTLENECK_LOCK
            else -> algos[idx % algos.size]
        }

        // Keep symmetric shapes nicely square where helpful
        val squarePreferred = shape in setOf(
            ArrowBoardShape.DIAMOND,
            ArrowBoardShape.CROSS,
            ArrowBoardShape.DONUT,
            ArrowBoardShape.OCTAGON,
            ArrowBoardShape.ARROW
        )
        val cols = if (squarePreferred) max(baseCols, baseRows).coerceAtMost(13) else baseCols
        val rows = if (squarePreferred) cols else baseRows
        return ProceduralSpec(cols, rows, shape, algo)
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
                // Ensure A and B don't mutually block each other!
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

    private fun collectEmpties(grid: IntArray, cols: Int, rows: Int): List<GridPoint> {
        val out = ArrayList<GridPoint>(cols * rows / 2)
        for (y in 0 until rows) {
            val rowOff = y * cols
            for (x in 0 until cols) {
                if (grid[rowOff + x] == 0) out.add(GridPoint(x, y))
            }
        }
        return out
    }

    private fun pickHotOrRandomEmpty(
        empties: List<GridPoint>,
        rayHeat: IntArray,
        cols: Int,
        rng: Random
    ): GridPoint {
        val hot = empties.filter { rayHeat[it.y * cols + it.x] > 0 }
        return if (hot.isNotEmpty() && rng.nextFloat() < 0.78f) {
            hot[rng.nextInt(hot.size)]
        } else {
            empties[rng.nextInt(empties.size)]
        }
    }

    private fun buildGuidedSnake(
        start: GridPoint,
        grid: IntArray,
        cols: Int,
        rows: Int,
        maxLen: Int,
        algo: ArrowGenAlgorithm,
        rayHeat: IntArray,
        rng: Random
    ): List<GridPoint> {
        val path = ArrayList<GridPoint>(maxLen)
        path.add(start)
        val inPath = HashSet<GridPoint>(maxLen * 2)
        inPath.add(start)
        var current = start
        var lastDir: ArrowDir? = null

        while (path.size < maxLen) {
            val options = ArrowDir.entries.filter { d ->
                val nx = current.x + d.dx
                val ny = current.y + d.dy
                nx in 0 until cols && ny in 0 until rows &&
                    grid[ny * cols + nx] == 0 && GridPoint(nx, ny) !in inPath
            }
            if (options.isEmpty()) break

            val chosen = when (algo) {
                ArrowGenAlgorithm.SERPENT_COIL -> {
                    // Warnsdorff boundary-hugging heuristic: prefer tight wall-hugging bends!
                    if (rng.nextFloat() < 0.70f) {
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

                ArrowGenAlgorithm.BOTTLENECK_LOCK -> {
                    // Prefer stepping onto cells that intercept free rays!
                    options.maxByOrNull { d ->
                        val nx = current.x + d.dx
                        val ny = current.y + d.dy
                        rayHeat[ny * cols + nx] * 8 +
                            (if (d == lastDir) 2 else 1) +
                            rng.nextInt(4)
                    } ?: options.first()
                }

                ArrowGenAlgorithm.MULTI_RAY_WEAVE -> {
                    // Crisp straight micro-darts (75% straight preference)
                    if (lastDir != null && lastDir in options && rng.nextFloat() < 0.75f) {
                        lastDir
                    } else {
                        options[rng.nextInt(options.size)]
                    }
                }

                else -> {
                    if (lastDir != null && lastDir in options && rng.nextFloat() < 0.55f) {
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
        dir: ArrowDir,
        cols: Int,
        rows: Int,
        algo: ArrowGenAlgorithm,
        rayHeat: IntArray
    ): Int {
        var blockedHeat = 0
        for (pt in path) blockedHeat += rayHeat[pt.y * cols + pt.x]
        val bends = countBends(path)
        return when (algo) {
            ArrowGenAlgorithm.BOTTLENECK_LOCK -> blockedHeat * 22 + bends * 3 + path.size * 2
            ArrowGenAlgorithm.SERPENT_COIL -> path.size * 5 + bends * 6 + blockedHeat * 6
            ArrowGenAlgorithm.MULTI_RAY_WEAVE -> blockedHeat * 10 - path.size * 2
            else -> blockedHeat * 8 + path.size * 2 + bends * 2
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
