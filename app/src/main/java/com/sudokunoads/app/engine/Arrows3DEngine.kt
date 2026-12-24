package com.sudokunoads.app.engine

import com.sudokunoads.app.model.Arrow3DAlgorithm
import com.sudokunoads.app.model.ArrowDir3D
import com.sudokunoads.app.model.ArrowLevel3D
import com.sudokunoads.app.model.ArrowLevelMetrics
import com.sudokunoads.app.model.ArrowPath3D
import com.sudokunoads.app.model.ArrowShape3D
import com.sudokunoads.app.model.GridPoint3D
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/** Continuous 3D point in voxel-grid space (voxel (x,y,z) center is (x+0.5, y+0.5, z+0.5)). */
data class Point3F(val x: Float, val y: Float, val z: Float)

/** Sliced sub-polyline representing a 3D arrow slithering along its 3D bends. */
data class SnakeSlice3D(
    val points: List<Point3F>,
    val headDir: Point3F
)

/** Lightweight 3D campaign metadata for the Arrows 3D Hub. */
data class Arrow3DLevelSummary(
    val levelNumber: Int,
    val sizeX: Int,
    val sizeY: Int,
    val sizeZ: Int,
    val shape: ArrowShape3D,
    val algorithm: Arrow3DAlgorithm,
    val isHandcrafted: Boolean,
    val titleEn: String? = null,
    val titleRo: String? = null
)

/**
 * True 3D Voxel Arrow Maze Engine:
 * - Operates in Z^3 voxel matrices (sizeX x sizeY x sizeZ) with 6 orthogonal escape directions (+-X, +-Y, +-Z).
 * - Arrows are non-overlapping 3D polylines that can bend across X, Y, and Z layers simultaneously!
 * - Uses constructive 3D Reverse-Peel DAG invariants + Shell-Lock + 3D Ray-Heat Bottlenecks so
 *   even dense 5x5x5 and 6x6x6 3D sculptures generate in milliseconds with 100% guaranteed solvability.
 */
object Arrows3DEngine {

    /** Builds the extended 3D snake trajectory `[tail, ..., head, exitPoint]`. */
    fun buildExtendedTrack3D(arrow: ArrowPath3D, exitDistance: Float): List<Point3F> {
        val pts = ArrayList<Point3F>(arrow.cells.size + 1)
        for (c in arrow.cells) {
            pts.add(Point3F(c.x + 0.5f, c.y + 0.5f, c.z + 0.5f))
        }
        val h = arrow.head
        pts.add(
            Point3F(
                x = h.x + 0.5f + arrow.dir.dx * exitDistance,
                y = h.y + 0.5f + arrow.dir.dy * exitDistance,
                z = h.z + 0.5f + arrow.dir.dz * exitDistance
            )
        )
        return pts
    }

    /** Extracts exact 3D sub-polyline between arc-length distances `[sTail, sHead]` along `track`. */
    fun sliceSnakePolyline3D(
        track: List<Point3F>,
        sTail: Float,
        sHead: Float
    ): SnakeSlice3D {
        if (track.size < 2) {
            return SnakeSlice3D(track, Point3F(1f, 0f, 0f))
        }
        val cum = FloatArray(track.size)
        for (i in 1 until track.size) {
            cum[i] = cum[i - 1] + dist3(track[i - 1], track[i])
        }
        val total = cum.last()
        val a = sTail.coerceIn(0f, total)
        val b = sHead.coerceIn(a, total)

        fun pointAt(dist: Float): Pair<Point3F, Int> {
            if (dist <= 0f) return track.first() to 0
            if (dist >= total) return track.last() to (track.size - 2)
            for (i in 1 until track.size) {
                if (dist <= cum[i]) {
                    val segLen = (cum[i] - cum[i - 1]).coerceAtLeast(1e-6f)
                    val frac = (dist - cum[i - 1]) / segLen
                    return Point3F(
                        x = track[i - 1].x + (track[i].x - track[i - 1].x) * frac,
                        y = track[i - 1].y + (track[i].y - track[i - 1].y) * frac,
                        z = track[i - 1].z + (track[i].z - track[i - 1].z) * frac
                    ) to (i - 1)
                }
            }
            return track.last() to (track.size - 2)
        }

        val (tailPt, tailSeg) = pointAt(a)
        val (headPt, headSeg) = pointAt(b)

        val out = ArrayList<Point3F>(track.size + 2)
        out.add(tailPt)
        for (i in (tailSeg + 1)..headSeg) {
            val v = track[i]
            if (dist3(v, out.last()) > 1e-4f) out.add(v)
        }
        if (dist3(headPt, out.last()) > 1e-4f || out.size == 1) {
            out.add(headPt)
        }

        val segStart = track[headSeg]
        val segEnd = track[headSeg + 1]
        val dx = segEnd.x - segStart.x
        val dy = segEnd.y - segStart.y
        val dz = segEnd.z - segStart.z
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6f)
        return SnakeSlice3D(
            points = out,
            headDir = Point3F(dx / len, dy / len, dz / len)
        )
    }

    /** Generates a sculptural 3D active-voxel mask inside `(sizeX, sizeY, sizeZ)`. */
    fun generateShapeMask3D(
        shape: ArrowShape3D,
        sizeX: Int,
        sizeY: Int,
        sizeZ: Int
    ): Set<GridPoint3D> {
        val raw = HashSet<GridPoint3D>()
        val cx = (sizeX - 1) / 2.0
        val cy = (sizeY - 1) / 2.0
        val cz = (sizeZ - 1) / 2.0
        val rx = max(1.0, cx)
        val ry = max(1.0, cy)
        val rz = max(1.0, cz)

        for (z in 0 until sizeZ) {
            for (y in 0 until sizeY) {
                for (x in 0 until sizeX) {
                    val nx = (x - cx) / rx
                    val ny = (y - cy) / ry
                    val nz = (z - cz) / rz
                    val include = when (shape) {
                        ArrowShape3D.CUBE -> true

                        ArrowShape3D.TOWER -> {
                            // Full base + narrower upper spire
                            val zFrac = if (sizeZ <= 1) 0.0 else z.toDouble() / (sizeZ - 1)
                            if (zFrac < 0.60) true else (abs(nx) <= 0.62 && abs(ny) <= 0.62)
                        }

                        ArrowShape3D.PYRAMID -> {
                            // Stepped ziggurat narrowing smoothly from z=0 to top
                            val zFrac = if (sizeZ <= 1) 0.0 else z.toDouble() / (sizeZ - 1)
                            val radius = 1.05 - 0.72 * zFrac
                            abs(nx) <= radius && abs(ny) <= radius
                        }

                        ArrowShape3D.HOLLOW_CUBE -> {
                            val onFaceX = x == 0 || x == sizeX - 1
                            val onFaceY = y == 0 || y == sizeY - 1
                            val onFaceZ = z == 0 || z == sizeZ - 1
                            onFaceX || onFaceY || onFaceZ
                        }

                        ArrowShape3D.CROSS_3D -> {
                            val band = 0.42
                            (abs(nx) <= band && abs(ny) <= band) ||
                                (abs(nx) <= band && abs(nz) <= band) ||
                                (abs(ny) <= band && abs(nz) <= band)
                        }

                        ArrowShape3D.OCTAHEDRON -> {
                            abs(nx) + abs(ny) + abs(nz) <= 1.38
                        }

                        ArrowShape3D.ARCH -> {
                            // Two vertical pillars on left/right connected by an upper bridge!
                            val inPillar = abs(nx) >= 0.34
                            val inBridge = z >= sizeZ - max(1, sizeZ / 3)
                            inPillar || inBridge
                        }
                    }
                    if (include) raw.add(GridPoint3D(x, y, z))
                }
            }
        }

        // Prune isolated single-voxel orphans
        val cleaned = raw.filterTo(HashSet()) { pt ->
            ArrowDir3D.entries.any { d -> GridPoint3D(pt.x + d.dx, pt.y + d.dy, pt.z + d.dz) in raw }
        }
        return if (cleaned.size >= 6) cleaned else {
            buildSet {
                for (z in 0 until sizeZ) for (y in 0 until sizeY) for (x in 0 until sizeX) {
                    add(GridPoint3D(x, y, z))
                }
            }
        }
    }

    /** Returns the arrow ID blocking `arrowId` along its 3D ray, or null if clear! */
    fun findBlocker3D(
        level: ArrowLevel3D,
        arrowId: Int,
        remainingIds: Set<Int>
    ): Int? {
        val target = level.arrows.firstOrNull { it.id == arrowId } ?: return null
        val grid = buildGrid3D(level.sizeX, level.sizeY, level.sizeZ, level.arrows, remainingIds)
        val hit = findBlockerFast3D(target, level.sizeX, level.sizeY, level.sizeZ, grid)
        return if (hit > 0) hit else null
    }

    /** Returns all currently free (escapable) 3D arrow IDs. */
    fun freeArrows3D(level: ArrowLevel3D, remainingIds: Set<Int>): List<Int> {
        val grid = buildGrid3D(level.sizeX, level.sizeY, level.sizeZ, level.arrows, remainingIds)
        val out = ArrayList<Int>()
        for (a in level.arrows) {
            if (a.id !in remainingIds) continue
            if (findBlockerFast3D(a, level.sizeX, level.sizeY, level.sizeZ, grid) == 0) {
                out.add(a.id)
            }
        }
        return out
    }

    /** Returns a valid 3D elimination order if 100% solvable, or null if deadlocked. */
    fun solveOrder3D(level: ArrowLevel3D): List<Int>? {
        val sx = level.sizeX
        val sy = level.sizeY
        val sz = level.sizeZ
        val grid = IntArray(sx * sy * sz)
        for (a in level.arrows) {
            for (pt in a.cells) grid[idx3(pt.x, pt.y, pt.z, sx, sy)] = a.id
        }
        val remaining = level.arrows.toMutableList()
        val order = ArrayList<Int>(remaining.size)
        while (remaining.isNotEmpty()) {
            var removedAny = false
            val iter = remaining.iterator()
            while (iter.hasNext()) {
                val a = iter.next()
                if (findBlockerFast3D(a, sx, sy, sz, grid) == 0) {
                    order.add(a.id)
                    for (pt in a.cells) grid[idx3(pt.x, pt.y, pt.z, sx, sy)] = 0
                    iter.remove()
                    removedAny = true
                }
            }
            if (!removedAny) return null
        }
        return order
    }

    /** Computes exact 3D topological dependency depth, free-key count, fill ratio, and star rating. */
    fun computeMetrics3D(level: ArrowLevel3D): ArrowLevelMetrics {
        val sx = level.sizeX
        val sy = level.sizeY
        val sz = level.sizeZ
        val grid = IntArray(sx * sy * sz)
        for (a in level.arrows) {
            for (pt in a.cells) grid[idx3(pt.x, pt.y, pt.z, sx, sy)] = a.id
        }

        val remaining = level.arrows.toMutableList()
        var waves = 0
        var initialFree = 0
        while (remaining.isNotEmpty()) {
            val waveFree = remaining.filter { findBlockerFast3D(it, sx, sy, sz, grid) == 0 }
            if (waveFree.isEmpty()) break
            if (waves == 0) initialFree = waveFree.size
            waves++
            for (a in waveFree) {
                for (pt in a.cells) grid[idx3(pt.x, pt.y, pt.z, sx, sy)] = 0
            }
            remaining.removeAll(waveFree.toSet())
        }

        val count = level.arrows.size.coerceAtLeast(1)
        val totalVoxels = level.arrows.sumOf { it.cells.size }
        val activeTotal = (level.activeCells?.size ?: (sx * sy * sz)).coerceAtLeast(1)
        val totalBends = level.arrows.sumOf { countBends3D(it.cells) }
        val avgLen = totalVoxels.toFloat() / count
        val avgBends = totalBends.toFloat() / count
        val fillRatio = (totalVoxels.toFloat() / activeTotal).coerceIn(0f, 1f)

        val freeRatio = initialFree.toFloat() / count
        val score = (count * 0.55f) +
            (waves * 2.4f) +
            ((1f - freeRatio) * 6.5f) +
            (avgBends * 1.8f)

        val stars = when {
            score < 12f -> 1
            score < 20f -> 2
            score < 30f -> 3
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

    /** Strictly validates 3D bounds, mask membership, orthogonal adjacency, zero overlap, head dir, and solvability. */
    fun validateLevel3D(level: ArrowLevel3D): Boolean {
        val seen = HashSet<GridPoint3D>()
        val mask = level.activeCells
        for (a in level.arrows) {
            if (a.cells.size < 2) return false
            for (pt in a.cells) {
                if (pt.x !in 0 until level.sizeX || pt.y !in 0 until level.sizeY || pt.z !in 0 until level.sizeZ) {
                    return false
                }
                if (mask != null && pt !in mask) return false
                if (!seen.add(pt)) return false
            }
            for (i in 1 until a.cells.size) {
                val p0 = a.cells[i - 1]
                val p1 = a.cells[i]
                val dist = abs(p1.x - p0.x) + abs(p1.y - p0.y) + abs(p1.z - p0.z)
                if (dist != 1) return false
            }
            val prev = a.cells[a.cells.size - 2]
            val head = a.head
            if (head.x - prev.x != a.dir.dx || head.y - prev.y != a.dir.dy || head.z - prev.z != a.dir.dz) {
                return false
            }
        }
        return solveOrder3D(level) != null
    }

    /** Lightweight hub summary for 3D campaign levels. */
    fun getLevel3DSummary(levelNumber: Int): Arrow3DLevelSummary {
        val safeNum = levelNumber.coerceAtLeast(1)
        return when (safeNum) {
            1 -> Arrow3DLevelSummary(1, 3, 3, 2, ArrowShape3D.CUBE, Arrow3DAlgorithm.HANDCRAFTED_3D, true, "Two-Story Intro", "Introducere 2 etaje")
            2 -> Arrow3DLevelSummary(2, 3, 3, 3, ArrowShape3D.CUBE, Arrow3DAlgorithm.HANDCRAFTED_3D, true, "Rubik Core", "Cubul 3×3×3")
            3 -> Arrow3DLevelSummary(3, 4, 4, 4, ArrowShape3D.PYRAMID, Arrow3DAlgorithm.HANDCRAFTED_3D, true, "Ziggurat 3D", "Piramida 3D")
            4 -> Arrow3DLevelSummary(4, 4, 4, 4, ArrowShape3D.CROSS_3D, Arrow3DAlgorithm.HANDCRAFTED_3D, true, "Space Cross", "Cruce spațială")
            5 -> Arrow3DLevelSummary(5, 4, 4, 4, ArrowShape3D.HOLLOW_CUBE, Arrow3DAlgorithm.HANDCRAFTED_3D, true, "Hollow Vault", "Seiful gol")
            else -> {
                val spec = procedural3DSpec(safeNum)
                Arrow3DLevelSummary(
                    levelNumber = safeNum,
                    sizeX = spec.sizeX,
                    sizeY = spec.sizeY,
                    sizeZ = spec.sizeZ,
                    shape = spec.shape,
                    algorithm = spec.algorithm,
                    isHandcrafted = false
                )
            }
        }
    }

    fun getLevel3D(levelNumber: Int): ArrowLevel3D {
        val safeNum = levelNumber.coerceAtLeast(1)
        val raw = when (safeNum) {
            1 -> level3DIntro()
            2 -> level3DRubikCore()
            3 -> curated3DLevel(3, 4, 4, 4, ArrowShape3D.PYRAMID, Arrow3DAlgorithm.BOTTLENECK_3D, 3030L, "Ziggurat 3D", "Piramida 3D")
            4 -> curated3DLevel(4, 4, 4, 4, ArrowShape3D.CROSS_3D, Arrow3DAlgorithm.HELIX_SNAKES_3D, 4040L, "Space Cross", "Cruce spațială")
            5 -> curated3DLevel(5, 4, 4, 4, ArrowShape3D.HOLLOW_CUBE, Arrow3DAlgorithm.SHELL_LOCK_3D, 5050L, "Hollow Vault", "Seiful gol")
            else -> generateProceduralLevel3D(safeNum)
        }
        return if (raw.metrics != null) raw else raw.copy(metrics = computeMetrics3D(raw))
    }

    fun generateProceduralLevel3D(levelNumber: Int): ArrowLevel3D {
        val spec = procedural3DSpec(levelNumber)
        val seed = levelNumber * 6364136223846793005L + 1442695040888963407L
        return generateCustomLevel3D(
            sizeX = spec.sizeX,
            sizeY = spec.sizeY,
            sizeZ = spec.sizeZ,
            shape = spec.shape,
            algorithm = spec.algorithm,
            seed = seed,
            levelNumber = levelNumber
        )
    }

    /**
     * Public 3D algorithmic generator for campaign & Matrix Lab 3D!
     * Supports 3D matrices up to 6x6x6 (216 voxels!) across all 7 3D sculptural shapes and 4 3D algorithms.
     */
    fun generateCustomLevel3D(
        sizeX: Int,
        sizeY: Int,
        sizeZ: Int,
        shape: ArrowShape3D,
        algorithm: Arrow3DAlgorithm,
        seed: Long,
        levelNumber: Int = 0
    ): ArrowLevel3D {
        val sx = sizeX.coerceIn(2, 6)
        val sy = sizeY.coerceIn(2, 6)
        val sz = sizeZ.coerceIn(2, 6)
        val mask = if (shape == ArrowShape3D.CUBE) null else generateShapeMask3D(shape, sx, sy, sz)
        val activeCount = mask?.size ?: (sx * sy * sz)
        val rng = Random(seed)

        val algo = if (algorithm == Arrow3DAlgorithm.HANDCRAFTED_3D) Arrow3DAlgorithm.BOTTLENECK_3D else algorithm
        val grid = IntArray(sx * sy * sz) // 0 = empty, >0 = arrowId, -1 = masked out
        if (mask != null) {
            for (z in 0 until sz) {
                for (y in 0 until sy) {
                    for (x in 0 until sx) {
                        if (GridPoint3D(x, y, z) !in mask) grid[idx3(x, y, z, sx, sy)] = -1
                    }
                }
            }
        }

        val arrows = mutableListOf<ArrowPath3D>()
        var nextId = 1
        var filled = 0
        val rayHeat = IntArray(sx * sy * sz)

        val cx = (sx - 1) / 2f
        val cy = (sy - 1) / 2f
        val cz = (sz - 1) / 2f

        fun distFromCenter(pt: GridPoint3D): Float =
            abs(pt.x - cx) + abs(pt.y - cy) + abs(pt.z - cz)

        fun recomputeRayHeat3D() {
            rayHeat.fill(0)
            for (a in arrows) {
                if (findBlockerFast3D(a, sx, sy, sz, grid) == 0) {
                    var x = a.head.x + a.dir.dx
                    var y = a.head.y + a.dir.dy
                    var z = a.head.z + a.dir.dz
                    while (x in 0 until sx && y in 0 until sy && z in 0 until sz) {
                        val idx = idx3(x, y, z, sx, sy)
                        if (grid[idx] == 0) rayHeat[idx]++
                        x += a.dir.dx
                        y += a.dir.dy
                        z += a.dir.dz
                    }
                }
            }
        }

        fun placeArrow3D(cells: List<GridPoint3D>, dir: ArrowDir3D) {
            val a = ArrowPath3D(
                id = nextId++,
                cells = cells,
                dir = dir,
                colorIndex = dir.axisIndex
            )
            arrows.add(a)
            for (pt in cells) grid[idx3(pt.x, pt.y, pt.z, sx, sy)] = a.id
            filled += cells.size
        }

        val (minLen, maxLen) = when (algo) {
            Arrow3DAlgorithm.HELIX_SNAKES_3D -> 3 to min(8, max(sx, max(sy, sz)) + 3)
            Arrow3DAlgorithm.SHELL_LOCK_3D -> 2 to min(6, max(sx, max(sy, sz)) + 1)
            Arrow3DAlgorithm.BOTTLENECK_3D -> 2 to min(6, max(sx, max(sy, sz)) + 1)
            Arrow3DAlgorithm.REVERSE_PEEL_3D, Arrow3DAlgorithm.HANDCRAFTED_3D -> 2 to min(5, max(sx, max(sy, sz)))
        }

        // Keep 3D sculptures breathable enough to see into (~76%..86% fill depending on size)
        val targetRatio = when {
            activeCount <= 36 -> 0.84
            activeCount <= 80 -> 0.78
            else -> 0.72
        }
        val targetFill = (activeCount * targetRatio).toInt()
        val maxAttempts = (activeCount * 10).coerceIn(140, 2000)
        var attempts = 0
        var emptyCache = collectEmpties3D(grid, sx, sy, sz)
        var heatStep = 0

        while (filled < targetFill && attempts < maxAttempts && emptyCache.size >= 2) {
            attempts++
            if ((algo == Arrow3DAlgorithm.BOTTLENECK_3D || algo == Arrow3DAlgorithm.SHELL_LOCK_3D) && heatStep == 0) {
                recomputeRayHeat3D()
            }

            val candidatesCount = when (algo) {
                Arrow3DAlgorithm.BOTTLENECK_3D -> 6
                Arrow3DAlgorithm.SHELL_LOCK_3D -> 5
                Arrow3DAlgorithm.HELIX_SNAKES_3D -> 4
                else -> 2
            }

            var bestPath: List<GridPoint3D>? = null
            var bestDir: ArrowDir3D? = null
            var bestScore = Int.MIN_VALUE

            // For SHELL_LOCK_3D, build inner core voxels first, then outer shell voxels!
            val shellSorted = if (algo == Arrow3DAlgorithm.SHELL_LOCK_3D) {
                val progress = filled.toFloat() / targetFill.coerceAtLeast(1)
                if (progress < 0.45f) {
                    emptyCache.sortedBy { distFromCenter(it) }
                } else {
                    emptyCache.sortedByDescending { distFromCenter(it) }
                }
            } else {
                null
            }

            for (c in 0 until candidatesCount) {
                val start = when {
                    shellSorted != null && c < 4 -> {
                        val window = (shellSorted.size / 3).coerceAtLeast(1)
                        shellSorted[rng.nextInt(window)]
                    }
                    algo == Arrow3DAlgorithm.BOTTLENECK_3D && c < 4 -> {
                        val hot = emptyCache.filter { rayHeat[idx3(it.x, it.y, it.z, sx, sy)] > 0 }
                        if (hot.isNotEmpty() && rng.nextFloat() < 0.80f) {
                            hot[rng.nextInt(hot.size)]
                        } else {
                            emptyCache[rng.nextInt(emptyCache.size)]
                        }
                    }
                    else -> emptyCache[rng.nextInt(emptyCache.size)]
                }

                val desiredLen = rng.nextInt(minLen, maxLen + 1)
                val path = buildGuidedSnake3D(start, grid, sx, sy, sz, desiredLen, algo, rayHeat, rng)
                if (path.size < 2) continue

                val fwdDir = dirBetween3D(path[path.size - 2], path.last())
                val revPath = path.asReversed()
                val revDir = dirBetween3D(revPath[revPath.size - 2], revPath.last())

                val fwdClear = isRayClear3D(path.last(), fwdDir, sx, sy, sz, grid, path)
                val revClear = isRayClear3D(revPath.last(), revDir, sx, sy, sz, grid, revPath)

                val chosen = when {
                    fwdClear && revClear -> if (rng.nextBoolean()) path to fwdDir else revPath to revDir
                    fwdClear -> path to fwdDir
                    revClear -> revPath to revDir
                    else -> null
                }

                if (chosen != null) {
                    val (cPath, cDir) = chosen
                    val score = scoreCandidate3D(cPath, sx, sy, algo, rayHeat)
                    if (score > bestScore) {
                        bestScore = score
                        bestPath = cPath
                        bestDir = cDir
                    }
                }
            }

            if (bestPath != null && bestDir != null) {
                placeArrow3D(bestPath, bestDir)
                emptyCache = collectEmpties3D(grid, sx, sy, sz)
                heatStep = (heatStep + 1) % 2
            }
        }

        // Crisp 2-voxel filler pass for remaining clear pockets
        val remainingEmpties = collectEmpties3D(grid, sx, sy, sz).shuffled(rng)
        for (pt in remainingEmpties) {
            if (filled >= targetFill) break
            if (grid[idx3(pt.x, pt.y, pt.z, sx, sy)] != 0) continue
            for (d in ArrowDir3D.entries.shuffled(rng)) {
                val nx = pt.x + d.dx
                val ny = pt.y + d.dy
                val nz = pt.z + d.dz
                if (nx !in 0 until sx || ny !in 0 until sy || nz !in 0 until sz) continue
                if (grid[idx3(nx, ny, nz, sx, sy)] != 0) continue
                val p = listOf(pt, GridPoint3D(nx, ny, nz))
                val pRev = listOf(GridPoint3D(nx, ny, nz), pt)
                if (isRayClear3D(p.last(), d, sx, sy, sz, grid, p)) {
                    placeArrow3D(p, d)
                    break
                } else if (isRayClear3D(pRev.last(), d.opposite(), sx, sy, sz, grid, pRev)) {
                    placeArrow3D(pRev, d.opposite())
                    break
                }
            }
        }

        if (arrows.isEmpty()) {
            val fb = level3DIntro().copy(levelNumber = levelNumber)
            return fb.copy(metrics = computeMetrics3D(fb))
        }

        val built = ArrowLevel3D(
            levelNumber = levelNumber,
            sizeX = sx,
            sizeY = sy,
            sizeZ = sz,
            arrows = arrows,
            shape = shape,
            algorithm = algo,
            activeCells = mask,
            isHandcrafted = false
        )
        return built.copy(metrics = computeMetrics3D(built))
    }

    // --- Handcrafted 3D Signature Levels ---

    private fun arrow3D(id: Int, vararg coords: Triple<Int, Int, Int>): ArrowPath3D {
        val pts = coords.map { GridPoint3D(it.first, it.second, it.third) }
        val dir = dirBetween3D(pts[pts.size - 2], pts.last())
        return ArrowPath3D(id = id, cells = pts, dir = dir, colorIndex = dir.axisIndex)
    }

    // 3D Level 1: 100%-packed 3x3x2 two-story cube (18/18 voxels) with a true X/Y/Z causal chain!
    // #8 (+Z) unlocks #1 (+X) and #6 (+X); #1 unlocks #3 (-Y); #4 (+Z) unlocks #5 (-X)!
    private fun level3DIntro(): ArrowLevel3D = ArrowLevel3D(
        levelNumber = 1,
        sizeX = 3,
        sizeY = 3,
        sizeZ = 2,
        shape = ArrowShape3D.CUBE,
        algorithm = Arrow3DAlgorithm.HANDCRAFTED_3D,
        isHandcrafted = true,
        titleEn = "Two-Story Intro",
        titleRo = "Introducere 2 etaje",
        arrows = listOf(
            arrow3D(1, Triple(0, 0, 1), Triple(1, 0, 1)),                       // Top-back (+X, blocked by #8)
            arrow3D(2, Triple(2, 1, 1), Triple(2, 2, 1)),                       // Top-right (+Y, FREE)
            arrow3D(3, Triple(0, 2, 1), Triple(1, 2, 1), Triple(1, 1, 1)),      // Top-front L (-Y, blocked by #1)
            arrow3D(4, Triple(0, 1, 0), Triple(0, 1, 1)),                       // Left riser (+Z, FREE)
            arrow3D(5, Triple(2, 1, 0), Triple(1, 1, 0)),                       // Bottom-mid (-X, blocked by #4)
            arrow3D(6, Triple(0, 0, 0), Triple(1, 0, 0)),                       // Bottom-back (+X, blocked by #8)
            arrow3D(7, Triple(0, 2, 0), Triple(1, 2, 0), Triple(2, 2, 0)),      // Bottom-front (+X, FREE)
            arrow3D(8, Triple(2, 0, 0), Triple(2, 0, 1))                        // Back-right riser (+Z, FREE key!)
        )
    )

    // 3D Level 2: Curated 3x3x3 interlocking Rubik cube with true 3-axis locking!
    private fun level3DRubikCore(): ArrowLevel3D =
        curated3DLevel(2, 3, 3, 3, ArrowShape3D.CUBE, Arrow3DAlgorithm.SHELL_LOCK_3D, 2026L, "Rubik Core", "Cubul 3×3×3")

    private fun curated3DLevel(
        levelNumber: Int,
        sx: Int,
        sy: Int,
        sz: Int,
        shape: ArrowShape3D,
        algo: Arrow3DAlgorithm,
        seed: Long,
        titleEn: String,
        titleRo: String
    ): ArrowLevel3D {
        var best: ArrowLevel3D? = null
        var bestScore = -1f
        for (i in 0 until 6) {
            val cand = generateCustomLevel3D(sx, sy, sz, shape, algo, seed + i * 104729L, levelNumber)
            val m = cand.metrics ?: computeMetrics3D(cand)
            val sc = m.dependencyDepth * 3.2f + m.fillRatio * 8f - m.initialFreeCount * 0.6f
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

    // --- 3D Campaign Progression ---

    private data class Procedural3DSpec(
        val sizeX: Int,
        val sizeY: Int,
        val sizeZ: Int,
        val shape: ArrowShape3D,
        val algorithm: Arrow3DAlgorithm
    )

    private fun procedural3DSpec(levelNumber: Int): Procedural3DSpec {
        val shapes = listOf(
            ArrowShape3D.CUBE,
            ArrowShape3D.TOWER,
            ArrowShape3D.PYRAMID,
            ArrowShape3D.OCTAHEDRON,
            ArrowShape3D.HOLLOW_CUBE,
            ArrowShape3D.CROSS_3D,
            ArrowShape3D.ARCH
        )
        val algos = listOf(
            Arrow3DAlgorithm.REVERSE_PEEL_3D,
            Arrow3DAlgorithm.BOTTLENECK_3D,
            Arrow3DAlgorithm.HELIX_SNAKES_3D,
            Arrow3DAlgorithm.SHELL_LOCK_3D
        )
        val idx = (levelNumber - 6).coerceAtLeast(0)
        val shape = shapes[idx % shapes.size]
        val algo = algos[(idx / 2 + idx) % algos.size]

        val (sx, sy, sz) = when {
            levelNumber <= 8 -> Triple(3, 3, 3)
            levelNumber <= 12 -> Triple(4, 4, 3)
            levelNumber <= 18 -> Triple(4, 4, 4)
            levelNumber <= 24 -> Triple(5, 5, 4)
            levelNumber <= 32 -> Triple(5, 5, 5)
            else -> Triple(6, 6, 5)
        }
        return if (shape == ArrowShape3D.TOWER) {
            Procedural3DSpec(min(sx, 4), min(sy, 4), (sz + 1).coerceAtMost(6), shape, algo)
        } else {
            Procedural3DSpec(sx, sy, sz, shape, algo)
        }
    }

    // --- Internal 3D Grid Helpers ---

    private fun idx3(x: Int, y: Int, z: Int, sx: Int, sy: Int): Int = (z * sy + y) * sx + x

    private fun dist3(a: Point3F, b: Point3F): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val dz = b.z - a.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    private fun buildGrid3D(
        sx: Int,
        sy: Int,
        sz: Int,
        arrows: List<ArrowPath3D>,
        remainingIds: Set<Int>
    ): IntArray {
        val grid = IntArray(sx * sy * sz)
        for (a in arrows) {
            if (a.id !in remainingIds) continue
            for (pt in a.cells) grid[idx3(pt.x, pt.y, pt.z, sx, sy)] = a.id
        }
        return grid
    }

    private fun findBlockerFast3D(a: ArrowPath3D, sx: Int, sy: Int, sz: Int, grid: IntArray): Int {
        var x = a.head.x + a.dir.dx
        var y = a.head.y + a.dir.dy
        var z = a.head.z + a.dir.dz
        while (x in 0 until sx && y in 0 until sy && z in 0 until sz) {
            val hit = grid[idx3(x, y, z, sx, sy)]
            if (hit > 0 && hit != a.id) return hit
            x += a.dir.dx
            y += a.dir.dy
            z += a.dir.dz
        }
        return 0
    }

    private fun isRayClear3D(
        head: GridPoint3D,
        dir: ArrowDir3D,
        sx: Int,
        sy: Int,
        sz: Int,
        grid: IntArray,
        selfPath: List<GridPoint3D>
    ): Boolean {
        val selfSet = if (selfPath.size > 2) selfPath.toHashSet() else null
        var x = head.x + dir.dx
        var y = head.y + dir.dy
        var z = head.z + dir.dz
        while (x in 0 until sx && y in 0 until sy && z in 0 until sz) {
            if (grid[idx3(x, y, z, sx, sy)] > 0) return false
            if (selfSet != null && GridPoint3D(x, y, z) in selfSet) return false
            x += dir.dx
            y += dir.dy
            z += dir.dz
        }
        return true
    }

    private fun collectEmpties3D(grid: IntArray, sx: Int, sy: Int, sz: Int): List<GridPoint3D> {
        val out = ArrayList<GridPoint3D>(sx * sy * sz / 2)
        for (z in 0 until sz) {
            for (y in 0 until sy) {
                for (x in 0 until sx) {
                    if (grid[idx3(x, y, z, sx, sy)] == 0) out.add(GridPoint3D(x, y, z))
                }
            }
        }
        return out
    }

    private fun buildGuidedSnake3D(
        start: GridPoint3D,
        grid: IntArray,
        sx: Int,
        sy: Int,
        sz: Int,
        maxLen: Int,
        algo: Arrow3DAlgorithm,
        rayHeat: IntArray,
        rng: Random
    ): List<GridPoint3D> {
        val path = ArrayList<GridPoint3D>(maxLen)
        path.add(start)
        val inPath = HashSet<GridPoint3D>(maxLen * 2)
        inPath.add(start)
        var current = start
        var lastDir: ArrowDir3D? = null

        while (path.size < maxLen) {
            val options = ArrowDir3D.entries.filter { d ->
                val nx = current.x + d.dx
                val ny = current.y + d.dy
                val nz = current.z + d.dz
                nx in 0 until sx && ny in 0 until sy && nz in 0 until sz &&
                    grid[idx3(nx, ny, nz, sx, sy)] == 0 && GridPoint3D(nx, ny, nz) !in inPath
            }
            if (options.isEmpty()) break

            val chosen = when (algo) {
                Arrow3DAlgorithm.HELIX_SNAKES_3D -> {
                    // Strongly encourage 3D axis switches (X -> Y -> Z!) so snakes twist across 3D space!
                    val axisSwitches = if (lastDir != null) options.filter { it.axisIndex != lastDir!!.axisIndex } else options
                    if (axisSwitches.isNotEmpty() && rng.nextFloat() < 0.72f) {
                        axisSwitches[rng.nextInt(axisSwitches.size)]
                    } else {
                        options[rng.nextInt(options.size)]
                    }
                }

                Arrow3DAlgorithm.BOTTLENECK_3D, Arrow3DAlgorithm.SHELL_LOCK_3D -> {
                    options.maxByOrNull { d ->
                        val nx = current.x + d.dx
                        val ny = current.y + d.dy
                        val nz = current.z + d.dz
                        rayHeat[idx3(nx, ny, nz, sx, sy)] * 10 +
                            (if (lastDir != null && d.axisIndex != lastDir!!.axisIndex) 3 else 1) +
                            rng.nextInt(4)
                    } ?: options.first()
                }

                else -> {
                    if (lastDir != null && lastDir in options && rng.nextFloat() < 0.45f) {
                        lastDir
                    } else {
                        options[rng.nextInt(options.size)]
                    }
                }
            }

            val nextPt = GridPoint3D(current.x + chosen.dx, current.y + chosen.dy, current.z + chosen.dz)
            path.add(nextPt)
            inPath.add(nextPt)
            current = nextPt
            lastDir = chosen
        }
        return path
    }

    private fun scoreCandidate3D(
        path: List<GridPoint3D>,
        sx: Int,
        sy: Int,
        algo: Arrow3DAlgorithm,
        rayHeat: IntArray
    ): Int {
        var heat = 0
        for (pt in path) heat += rayHeat[idx3(pt.x, pt.y, pt.z, sx, sy)]
        val bends = countBends3D(path)
        return when (algo) {
            Arrow3DAlgorithm.BOTTLENECK_3D -> heat * 20 + bends * 4 + path.size * 2
            Arrow3DAlgorithm.HELIX_SNAKES_3D -> bends * 9 + path.size * 5 + heat * 6
            Arrow3DAlgorithm.SHELL_LOCK_3D -> heat * 16 + path.size * 3 + bends * 3
            else -> heat * 8 + path.size * 2 + bends * 2
        }
    }

    private fun dirBetween3D(prev: GridPoint3D, next: GridPoint3D): ArrowDir3D = when {
        next.x > prev.x -> ArrowDir3D.POS_X
        next.x < prev.x -> ArrowDir3D.NEG_X
        next.y > prev.y -> ArrowDir3D.POS_Y
        next.y < prev.y -> ArrowDir3D.NEG_Y
        next.z > prev.z -> ArrowDir3D.POS_Z
        else -> ArrowDir3D.NEG_Z
    }

    private fun countBends3D(cells: List<GridPoint3D>): Int {
        if (cells.size < 3) return 0
        var bends = 0
        var prevDir = dirBetween3D(cells[0], cells[1])
        for (i in 2 until cells.size) {
            val d = dirBetween3D(cells[i - 1], cells[i])
            if (d != prevDir) bends++
            prevDir = d
        }
        return bends
    }
}
