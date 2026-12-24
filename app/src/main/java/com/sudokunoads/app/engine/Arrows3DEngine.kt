package com.sudokunoads.app.engine

import com.sudokunoads.app.model.Arrow3DAlgorithm
import com.sudokunoads.app.model.ArrowDifficulty
import com.sudokunoads.app.model.ArrowDir3D
import com.sudokunoads.app.model.ArrowFillMode
import com.sudokunoads.app.model.ArrowLevel3D
import com.sudokunoads.app.model.ArrowLevelMetrics
import com.sudokunoads.app.model.ArrowPath3D
import com.sudokunoads.app.model.ArrowShape3D
import com.sudokunoads.app.model.GridPoint3D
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
 * High-Performance 3D Voxel Arrow Maze Engine:
 * - Scales cleanly from 2x2x2 all the way up to 36x36x36 (46,656 voxels!) with 6 orthogonal escape axes.
 * - Supports 16 sculptural 3D forms (including Torus, DNA Helix, Volumetric 3D Heart, Sphere,
 *   Spiral Staircase, 3D Starburst, 3D Fortress, Twin Towers, 3D Hourglass, Pyramid, etc.).
 * - Uses O(1) swap-and-pop empty tracking, incremental 3D ray-heat, constructive 3D Reverse-Peel
 *   invariants, and an O(A * L) 3D ray-cursor wakeup solver for 100% guaranteed solvability.
 */
object Arrows3DEngine {

    const val MAX_3D_SIZE = 36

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

    /** Generates a sculptural 3D active-voxel mask for any of the 16 3D shapes inside `(sizeX, sizeY, sizeZ)`. */
    fun generateShapeMask3D(
        shape: ArrowShape3D,
        sizeX: Int,
        sizeY: Int,
        sizeZ: Int
    ): Set<GridPoint3D> {
        val total = sizeX * sizeY * sizeZ
        val raw = BooleanArray(total)
        val cx = (sizeX - 1) / 2.0
        val cy = (sizeY - 1) / 2.0
        val cz = (sizeZ - 1) / 2.0
        val rx = max(1.0, cx)
        val ry = max(1.0, cy)
        val rz = max(1.0, cz)
        val minDim = min(sizeX, min(sizeY, sizeZ))

        for (z in 0 until sizeZ) {
            val nz = (z - cz) / rz
            val zFrac = if (sizeZ <= 1) 0.0 else z.toDouble() / (sizeZ - 1)
            val zOff = z * sizeY * sizeX
            for (y in 0 until sizeY) {
                val ny = (y - cy) / ry
                val yOff = zOff + y * sizeX
                for (x in 0 until sizeX) {
                    val nx = (x - cx) / rx
                    val r2 = sqrt(nx * nx + ny * ny)
                    val r3 = sqrt(nx * nx + ny * ny + nz * nz)

                    val include = when (shape) {
                        ArrowShape3D.CUBE -> true

                        ArrowShape3D.TOWER -> {
                            if (zFrac < 0.60) true else (abs(nx) <= 0.60 && abs(ny) <= 0.60)
                        }

                        ArrowShape3D.PYRAMID -> {
                            val radius = 1.05 - 0.74 * zFrac
                            abs(nx) <= radius && abs(ny) <= radius
                        }

                        ArrowShape3D.HOLLOW_CUBE -> {
                            val thick = if (minDim >= 12) 1 else 0
                            x <= thick || x >= sizeX - 1 - thick ||
                                y <= thick || y >= sizeY - 1 - thick ||
                                z <= thick || z >= sizeZ - 1 - thick
                        }

                        ArrowShape3D.CROSS_3D -> {
                            val band = if (minDim >= 10) 0.34 else 0.42
                            (abs(nx) <= band && abs(ny) <= band) ||
                                (abs(nx) <= band && abs(nz) <= band) ||
                                (abs(ny) <= band && abs(nz) <= band)
                        }

                        ArrowShape3D.OCTAHEDRON -> {
                            val manhattan = abs(nx) + abs(ny) + abs(nz)
                            if (minDim >= 12) manhattan in 0.88..1.34 else manhattan <= 1.38
                        }

                        ArrowShape3D.ARCH -> {
                            val inPillar = abs(nx) >= 0.38 && abs(ny) <= 0.68
                            val inBridge = z >= sizeZ - max(1, sizeZ / 3) && abs(ny) <= 0.68
                            inPillar || inBridge
                        }

                        ArrowShape3D.SPHERE_3D -> {
                            // Hollow orb shell on big matrices so arrows are crisp & visible; solid on small
                            if (minDim >= 10) r3 in 0.66..1.03 else r3 <= 1.04
                        }

                        ArrowShape3D.TORUS_3D -> {
                            // True hovering 3D torus/donut ring!
                            val majorR = 0.64
                            val minorR = if (minDim >= 10) 0.32 else 0.40
                            val dTube = hypot(r2 - majorR, nz)
                            dTube <= minorR
                        }

                        ArrowShape3D.DNA_HELIX -> {
                            // Twin vertical spiraling double-helix strands + periodic rungs!
                            val angle = zFrac * 2.0 * PI * (if (sizeZ >= 12) 1.5 else 1.0)
                            val rad = 0.62
                            val s1x = rad * cos(angle)
                            val s1y = rad * sin(angle)
                            val s2x = -s1x
                            val s2y = -s1y
                            val tubeR = if (minDim >= 12) 0.24 else 0.38
                            val onStrand1 = hypot(nx - s1x, ny - s1y) <= tubeR
                            val onStrand2 = hypot(nx - s2x, ny - s2y) <= tubeR
                            // Periodic rungs connecting strand 1 & strand 2
                            val rungStep = max(2, sizeZ / 5)
                            val onRung = (z % rungStep == 0) && run {
                                // Distance from point (nx, ny) to segment (s1 -> s2)
                                val dot = (nx * s1x + ny * s1y) / (rad * rad).coerceAtLeast(1e-4)
                                val perp = abs(nx * s1y - ny * s1x) / rad
                                abs(dot) <= 1.0 && perp <= tubeR * 0.65
                            }
                            onStrand1 || onStrand2 || onRung
                        }

                        ArrowShape3D.HOURGLASS_3D -> {
                            val allowed = 0.24 + 0.78 * abs(nz)
                            r2 <= allowed
                        }

                        ArrowShape3D.STAR_3D -> {
                            // 3D 6-spike starburst + crystalline core!
                            val core = r3 <= 0.48
                            val spikeX = hypot(ny, nz) <= (1.05 - abs(nx)) * 0.42
                            val spikeY = hypot(nx, nz) <= (1.05 - abs(ny)) * 0.42
                            val spikeZ = hypot(nx, ny) <= (1.05 - abs(nz)) * 0.42
                            core || spikeX || spikeY || spikeZ
                        }

                        ArrowShape3D.SPIRAL_STAIR -> {
                            // Helical 3D staircase spiraling around a central pillar!
                            val pillar = r2 <= 0.26
                            val theta = atan2(ny, nx) // -PI..PI
                            val turns = if (sizeZ >= 12) 2.0 else 1.25
                            val targetAngle = ((zFrac * turns * 2.0 * PI) % (2.0 * PI)) - PI
                            var diff = abs(theta - targetAngle)
                            if (diff > PI) diff = 2.0 * PI - diff
                            val onStep = r2 in 0.22..1.02 && diff <= 0.62
                            pillar || onStep
                        }

                        ArrowShape3D.CASTLE_3D -> {
                            // 4 corner turrets + perimeter walls + hollow inner courtyard!
                            val onCorner = abs(nx) >= 0.48 && abs(ny) >= 0.48
                            val onWall = (abs(nx) >= 0.68 || abs(ny) >= 0.68) && zFrac <= 0.66
                            val inFloor = z == 0
                            onCorner || onWall || inFloor
                        }

                        ArrowShape3D.TWIN_TOWERS -> {
                            // Twin 3D skyscrapers joined by a high-altitude skybridge!
                            val leftTower = nx <= -0.34 && abs(ny) <= 0.56
                            val rightTower = nx >= 0.34 && abs(ny) <= 0.56
                            val skybridge = abs(nx) <= 0.44 && abs(ny) <= 0.30 && zFrac in 0.52..0.74
                            val podium = zFrac <= 0.16 && abs(ny) <= 0.62
                            leftTower || rightTower || skybridge || podium
                        }

                        ArrowShape3D.HEART_3D -> {
                            // Classic Taubin volumetric 3D heart surface!
                            val hx = nx * 1.25
                            val hy = ny * 1.25
                            val hz = nz * 1.25
                            val term = hx * hx + (9.0 / 4.0) * hy * hy + hz * hz - 1.0
                            val v = term.pow(3) - hx * hx * hz.pow(3) - (9.0 / 80.0) * hy * hy * hz.pow(3)
                            v <= 0.08
                        }
                    }
                    raw[yOff + x] = include
                }
            }
        }

        // O(total) orphan pruning using flat BooleanArray
        val out = HashSet<GridPoint3D>(min(total, 8192))
        val sliceStride = sizeX * sizeY
        for (z in 0 until sizeZ) {
            val zOff = z * sliceStride
            for (y in 0 until sizeY) {
                val yOff = zOff + y * sizeX
                for (x in 0 until sizeX) {
                    val idx = yOff + x
                    if (!raw[idx]) continue
                    val hasNeighbor =
                        (x > 0 && raw[idx - 1]) ||
                            (x + 1 < sizeX && raw[idx + 1]) ||
                            (y > 0 && raw[idx - sizeX]) ||
                            (y + 1 < sizeY && raw[idx + sizeX]) ||
                            (z > 0 && raw[idx - sliceStride]) ||
                            (z + 1 < sizeZ && raw[idx + sliceStride])
                    if (hasNeighbor) out.add(GridPoint3D(x, y, z))
                }
            }
        }
        return if (out.size >= 6) out else {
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

    /**
     * Exact O(A * L) 3D ray-cursor wakeup topological solver!
     * Solves & verifies even 36x36x36 sculptures in milliseconds.
     */
    fun solveOrder3D(level: ArrowLevel3D): List<Int>? = solveWithWaveStats3D(level)?.order

    private data class WaveSolve3DResult(
        val order: List<Int>,
        val waves: Int,
        val initialFreeCount: Int
    )

    private fun solveWithWaveStats3D(level: ArrowLevel3D): WaveSolve3DResult? {
        val sx = level.sizeX
        val sy = level.sizeY
        val sz = level.sizeZ
        val arrows = level.arrows
        val n = arrows.size
        if (n == 0) return WaveSolve3DResult(emptyList(), 0, 0)

        val grid = IntArray(sx * sy * sz)
        for (i in 0 until n) {
            val idxVal = i + 1
            for (pt in arrows[i].cells) {
                grid[idx3(pt.x, pt.y, pt.z, sx, sy)] = idxVal
            }
        }

        val curX = IntArray(n)
        val curY = IntArray(n)
        val curZ = IntArray(n)
        val waitingOn = Array<ArrayList<Int>?>(n) { null }
        var currentWave = ArrayList<Int>(n / 4 + 8)

        fun advanceCursor(i: Int): Boolean {
            val a = arrows[i]
            val dx = a.dir.dx
            val dy = a.dir.dy
            val dz = a.dir.dz
            var x = curX[i]
            var y = curY[i]
            var z = curZ[i]
            val selfVal = i + 1
            while (x in 0 until sx && y in 0 until sy && z in 0 until sz) {
                val hit = grid[idx3(x, y, z, sx, sy)]
                if (hit > 0 && hit != selfVal) {
                    curX[i] = x
                    curY[i] = y
                    curZ[i] = z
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
                z += dz
            }
            curX[i] = x
            curY[i] = y
            curZ[i] = z
            return true
        }

        for (i in 0 until n) {
            val a = arrows[i]
            curX[i] = a.head.x + a.dir.dx
            curY[i] = a.head.y + a.dir.dy
            curZ[i] = a.head.z + a.dir.dz
            if (advanceCursor(i)) currentWave.add(i)
        }

        val initialFree = currentWave.size
        val order = ArrayList<Int>(n)
        var waves = 0
        val removed = BooleanArray(n)

        while (currentWave.isNotEmpty()) {
            waves++
            for (i in currentWave) {
                removed[i] = true
                order.add(arrows[i].id)
                for (pt in arrows[i].cells) {
                    grid[idx3(pt.x, pt.y, pt.z, sx, sy)] = 0
                }
            }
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

        return if (order.size == n) WaveSolve3DResult(order, waves, initialFree) else null
    }

    /** Computes exact 3D topological dependency depth, free-key count, fill ratio, and star rating in O(A * L). */
    fun computeMetrics3D(level: ArrowLevel3D): ArrowLevelMetrics {
        val solved = solveWithWaveStats3D(level)
        val waves = solved?.waves ?: 0
        val initialFree = solved?.initialFreeCount ?: 0

        val count = level.arrows.size.coerceAtLeast(1)
        val totalVoxels = level.arrows.sumOf { it.cells.size }
        val activeTotal = (level.activeCells?.size ?: (level.sizeX * level.sizeY * level.sizeZ)).coerceAtLeast(1)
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
        val sx = level.sizeX
        val sy = level.sizeY
        val sz = level.sizeZ
        val seen = BooleanArray(sx * sy * sz)
        val mask = level.activeCells
        for (a in level.arrows) {
            if (a.cells.size < 2) return false
            for (pt in a.cells) {
                if (pt.x !in 0 until sx || pt.y !in 0 until sy || pt.z !in 0 until sz) return false
                if (mask != null && pt !in mask) return false
                val idx = idx3(pt.x, pt.y, pt.z, sx, sy)
                if (seen[idx]) return false
                seen[idx] = true
            }
            for (i in 1 until a.cells.size) {
                val p0 = a.cells[i - 1]
                val p1 = a.cells[i]
                if (abs(p1.x - p0.x) + abs(p1.y - p0.y) + abs(p1.z - p0.z) != 1) return false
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
            6 -> Arrow3DLevelSummary(6, 7, 7, 5, ArrowShape3D.TORUS_3D, Arrow3DAlgorithm.HANDCRAFTED_3D, true, "Orbital Ring", "Tor 3D")
            7 -> Arrow3DLevelSummary(7, 7, 7, 8, ArrowShape3D.DNA_HELIX, Arrow3DAlgorithm.HANDCRAFTED_3D, true, "DNA Double Helix", "ADN Helix")
            8 -> Arrow3DLevelSummary(8, 8, 8, 8, ArrowShape3D.HEART_3D, Arrow3DAlgorithm.HANDCRAFTED_3D, true, "Crystal Heart", "Inimă 3D")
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
            6 -> curated3DLevel(6, 7, 7, 5, ArrowShape3D.TORUS_3D, Arrow3DAlgorithm.HELIX_SNAKES_3D, 6060L, "Orbital Ring", "Tor 3D")
            7 -> curated3DLevel(7, 7, 7, 8, ArrowShape3D.DNA_HELIX, Arrow3DAlgorithm.HELIX_SNAKES_3D, 7070L, "DNA Double Helix", "ADN Helix")
            8 -> curated3DLevel(8, 8, 8, 8, ArrowShape3D.HEART_3D, Arrow3DAlgorithm.SHELL_LOCK_3D, 8080L, "Crystal Heart", "Inimă 3D")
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
            levelNumber = levelNumber,
            difficulty = spec.difficulty,
            fillMode = spec.fillMode
        )
    }

    /**
     * Public high-speed 3D algorithmic generator supporting 3D matrices up to 36x36x36 (46,656 voxels!),
     * all 16 sculptural shapes, 4 3D algorithms, 5 difficulty tiers (calibrated via voxel-per-arrow
     * geometric median + 3D ray-locking), and Solid / Balanced / Hollow fill modes — 100% verified solvable.
     */
    fun generateCustomLevel3D(
        sizeX: Int,
        sizeY: Int,
        sizeZ: Int,
        shape: ArrowShape3D,
        algorithm: Arrow3DAlgorithm,
        seed: Long,
        levelNumber: Int = 0,
        difficulty: ArrowDifficulty = ArrowDifficulty.MEDIUM,
        fillMode: ArrowFillMode = ArrowFillMode.SOLID
    ): ArrowLevel3D {
        val sx = sizeX.coerceIn(2, MAX_3D_SIZE)
        val sy = sizeY.coerceIn(2, MAX_3D_SIZE)
        val sz = sizeZ.coerceIn(2, MAX_3D_SIZE)
        val totalVol = sx * sy * sz
        val sliceStride = sx * sy

        val baseMask = if (shape == ArrowShape3D.CUBE) null else generateShapeMask3D(shape, sx, sy, sz)
        val mask = if (fillMode == ArrowFillMode.HOLLOW) {
            carveHollowMask3D(baseMask, sx, sy, sz, seed)
        } else {
            baseMask
        }
        val rng = Random(seed)
        val algo = if (algorithm == Arrow3DAlgorithm.HANDCRAFTED_3D) Arrow3DAlgorithm.BOTTLENECK_3D else algorithm

        val grid = IntArray(totalVol) // 0 = empty, >0 = arrowId, -1 = masked out
        val emptyVoxels = IntArray(totalVol)
        val posInEmpty = IntArray(totalVol) { -1 }
        var emptyCount = 0

        for (z in 0 until sz) {
            val zOff = z * sliceStride
            for (y in 0 until sy) {
                val yOff = zOff + y * sx
                for (x in 0 until sx) {
                    val idx = yOff + x
                    if (mask != null && GridPoint3D(x, y, z) !in mask) {
                        grid[idx] = -1
                    } else {
                        posInEmpty[idx] = emptyCount
                        emptyVoxels[emptyCount++] = idx
                    }
                }
            }
        }
        val activeCount = emptyCount

        fun markOccupied3D(idx: Int, arrowId: Int) {
            grid[idx] = arrowId
            val p = posInEmpty[idx]
            if (p >= 0) {
                emptyCount--
                val lastIdx = emptyVoxels[emptyCount]
                emptyVoxels[p] = lastIdx
                posInEmpty[lastIdx] = p
                posInEmpty[idx] = -1
            }
        }

        val arrows = ArrayList<ArrowPath3D>(min(activeCount / 3 + 16, 1600))
        var nextId = 1
        var filled = 0
        val rayHeat = IntArray(totalVol)
        val isLarge3D = activeCount > 500
        val maxDim = max(sx, max(sy, sz))
        val useRayHeat = difficulty != ArrowDifficulty.EASY &&
            (algo == Arrow3DAlgorithm.BOTTLENECK_3D || algo == Arrow3DAlgorithm.SHELL_LOCK_3D || difficulty >= ArrowDifficulty.HARD)

        val cx = (sx - 1) / 2f
        val cy = (sy - 1) / 2f
        val cz = (sz - 1) / 2f

        fun distFromCenter(x: Int, y: Int, z: Int): Float =
            abs(x - cx) + abs(y - cy) + abs(z - cz)

        fun addArrowRayHeat3D(head: GridPoint3D, dir: ArrowDir3D) {
            var x = head.x + dir.dx
            var y = head.y + dir.dy
            var z = head.z + dir.dz
            while (x in 0 until sx && y in 0 until sy && z in 0 until sz) {
                val idx = idx3(x, y, z, sx, sy)
                if (grid[idx] == 0) rayHeat[idx]++
                x += dir.dx
                y += dir.dy
                z += dir.dz
            }
        }

        fun recomputeFullRayHeat3D() {
            rayHeat.fill(0)
            for (a in arrows) {
                if (findBlockerFast3D(a, sx, sy, sz, grid) == 0) {
                    addArrowRayHeat3D(a.head, a.dir)
                }
            }
        }

        fun placeArrow3D(cells: List<GridPoint3D>, dir: ArrowDir3D) {
            val id = nextId++
            val a = ArrowPath3D(id = id, cells = cells, dir = dir, colorIndex = dir.axisIndex)
            arrows.add(a)
            for (pt in cells) {
                val idx = idx3(pt.x, pt.y, pt.z, sx, sy)
                markOccupied3D(idx, id)
                rayHeat[idx] = 0
            }
            filled += cells.size
            if (isLarge3D && useRayHeat) {
                addArrowRayHeat3D(a.head, a.dir)
            }
        }

        // Difficulty-calibrated 3D cells-per-arrow geometric median
        val cubeSpan = activeCount.toDouble().pow(1.0 / 3.0).toInt().coerceAtLeast(3)
        val (baseMinLen, baseMaxLen) = when (algo) {
            Arrow3DAlgorithm.HELIX_SNAKES_3D -> {
                val lo = if (maxDim >= 14) 5 else 3
                val hi = min(22, maxDim + 3)
                lo to hi
            }
            Arrow3DAlgorithm.SHELL_LOCK_3D, Arrow3DAlgorithm.BOTTLENECK_3D -> {
                val lo = if (maxDim >= 16) 4 else 2
                val hi = min(18, maxDim + 1)
                lo to hi
            }
            Arrow3DAlgorithm.REVERSE_PEEL_3D, Arrow3DAlgorithm.HANDCRAFTED_3D -> {
                val lo = if (maxDim >= 16) 4 else 2
                val hi = min(16, maxDim)
                lo to hi
            }
        }
        val (minLen, maxLen) = when (difficulty) {
            ArrowDifficulty.EASY -> {
                val hi = min(baseMaxLen, max(3, (cubeSpan * 0.75f).toInt().coerceIn(3, 5)))
                2 to max(2, hi)
            }
            ArrowDifficulty.MEDIUM -> {
                val lo = max(2, min(baseMinLen, 3))
                val hi = min(baseMaxLen, max(lo + 2, (cubeSpan * 1.15f).toInt().coerceIn(5, 11)))
                lo to hi
            }
            ArrowDifficulty.HARD -> {
                val lo = max(2, baseMinLen)
                val hi = min(baseMaxLen, max(lo + 3, (cubeSpan * 1.55f).toInt().coerceIn(7, 16)))
                lo to hi
            }
            ArrowDifficulty.EXPERT -> {
                val lo = max(2, baseMinLen)
                val hi = min(max(baseMaxLen, 18), max(lo + 4, (cubeSpan * 1.95f).toInt().coerceIn(9, 20)))
                lo to hi
            }
            ArrowDifficulty.EXTREME -> {
                val lo = max(2, baseMinLen)
                val hi = if (activeCount > 2500) {
                    min(56, max(24, maxDim + 12))
                } else {
                    min(max(baseMaxLen, 22), max(lo + 5, (cubeSpan * 2.35f).toInt().coerceIn(11, 24)))
                }
                lo to hi
            }
        }

        // Adaptive breathable density + arrow cap scaled by fillMode & difficulty!
        val baseArrowsCap = when {
            maxDim <= 6 -> 120
            maxDim <= 10 -> 240
            maxDim <= 16 -> 420
            maxDim <= 24 -> 640
            else -> 920
        }
        val maxArrowsCap = if (difficulty == ArrowDifficulty.EXTREME) {
            max(activeCount / 2 + 16, baseArrowsCap)
        } else {
            (baseArrowsCap * when (fillMode) {
                ArrowFillMode.SOLID -> 1.0f
                ArrowFillMode.BALANCED -> 0.80f
                ArrowFillMode.HOLLOW -> 0.74f
            }).toInt().coerceAtLeast(18)
        }

        val baseTargetRatio = when {
            activeCount <= 40 -> 0.84
            activeCount <= 120 -> 0.78
            activeCount <= 500 -> 0.68
            activeCount <= 2500 -> 0.48
            else -> 0.24
        }
        val fillMult = when (fillMode) {
            ArrowFillMode.SOLID -> 1.00
            ArrowFillMode.BALANCED -> 0.74
            ArrowFillMode.HOLLOW -> 0.72
        }
        val diffMult = when (difficulty) {
            ArrowDifficulty.EASY -> 0.86
            ArrowDifficulty.MEDIUM -> 0.96
            ArrowDifficulty.HARD -> 1.00
            ArrowDifficulty.EXPERT -> 1.04
            ArrowDifficulty.EXTREME -> 1.08
        }
        val targetFill = if (difficulty == ArrowDifficulty.EXTREME) {
            activeCount
        } else {
            (activeCount * (baseTargetRatio * fillMult * diffMult).coerceIn(0.16, 0.92))
                .toInt()
                .coerceAtLeast(min(activeCount, 20))
        }

        val maxAttempts = when {
            difficulty == ArrowDifficulty.EXTREME && activeCount > 2000 -> min(activeCount * 2, 32000)
            activeCount <= 250 -> (activeCount * 10).coerceIn(140, 2500)
            activeCount <= 2000 -> activeCount * 3
            else -> 7500
        }
        val baseCandidates = when {
            isLarge3D && useRayHeat -> 3
            isLarge3D -> 1
            algo == Arrow3DAlgorithm.BOTTLENECK_3D -> 5
            algo == Arrow3DAlgorithm.SHELL_LOCK_3D -> 4
            algo == Arrow3DAlgorithm.HELIX_SNAKES_3D -> 3
            else -> 2
        }
        val candidatesPerStep = when (difficulty) {
            ArrowDifficulty.EASY -> 1
            ArrowDifficulty.MEDIUM -> baseCandidates.coerceAtMost(3)
            ArrowDifficulty.HARD -> if (isLarge3D) 2 else max(baseCandidates, 4)
            ArrowDifficulty.EXPERT -> if (isLarge3D) 3 else max(baseCandidates, 6)
            ArrowDifficulty.EXTREME -> if (isLarge3D) 3 else max(baseCandidates, 7)
        }

        var attempts = 0
        var heatStep = 0

        while (filled < targetFill && arrows.size < maxArrowsCap && attempts < maxAttempts && emptyCount >= 2) {
            attempts++
            if (!isLarge3D && useRayHeat && heatStep == 0) {
                recomputeFullRayHeat3D()
            }

            var bestPath: List<GridPoint3D>? = null
            var bestDir: ArrowDir3D? = null
            var bestScore = Int.MIN_VALUE
            val progress = filled.toFloat() / targetFill.coerceAtLeast(1)

            for (c in 0 until candidatesPerStep) {
                val startIdx = when {
                    algo == Arrow3DAlgorithm.SHELL_LOCK_3D && c < max(2, candidatesPerStep / 2) -> {
                        val wantInner = progress < 0.45f
                        var pick = emptyVoxels[rng.nextInt(emptyCount)]
                        var pickDist = distFromCenter(pick % sx, (pick / sx) % sy, pick / sliceStride)
                        val samples = min(12, emptyCount)
                        for (s in 1 until samples) {
                            val cand = emptyVoxels[rng.nextInt(emptyCount)]
                            val cd = distFromCenter(cand % sx, (cand / sx) % sy, cand / sliceStride)
                            if ((wantInner && cd < pickDist) || (!wantInner && cd > pickDist)) {
                                pick = cand
                                pickDist = cd
                            }
                        }
                        pick
                    }
                    useRayHeat && c < max(2, candidatesPerStep / 2) -> {
                        pickHotOrRandomEmpty3D(emptyVoxels, emptyCount, rayHeat, rng)
                    }
                    else -> emptyVoxels[rng.nextInt(emptyCount)]
                }

                val start = GridPoint3D(
                    x = startIdx % sx,
                    y = (startIdx / sx) % sy,
                    z = startIdx / sliceStride
                )
                val desiredLen = if (difficulty >= ArrowDifficulty.EXPERT && c == 0 && rng.nextFloat() < 0.28f) {
                    rng.nextInt(2, min(4, maxLen) + 1)
                } else {
                    rng.nextInt(minLen, maxLen + 1)
                }
                val path = buildGuidedSnake3D(start, grid, sx, sy, sz, desiredLen, algo, difficulty, rayHeat, rng)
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
                    val score = scoreCandidate3D(cPath, sx, sy, algo, difficulty, rayHeat)
                    if (score > bestScore) {
                        bestScore = score
                        bestPath = cPath
                        bestDir = cDir
                    }
                }
            }

            if (bestPath != null && bestDir != null) {
                placeArrow3D(bestPath, bestDir)
                heatStep = (heatStep + 1) % 3
            }
        }

        // Phase 2: 2-voxel filler pass in SOLID mode or EXTREME difficulty
        if ((fillMode == ArrowFillMode.SOLID || difficulty == ArrowDifficulty.EXTREME) &&
            (!isLarge3D || difficulty == ArrowDifficulty.EXTREME) &&
            filled < targetFill && arrows.size < maxArrowsCap
        ) {
            val snap = emptyVoxels.copyOf(emptyCount)
            for (idx in snap) {
                if (filled >= targetFill || arrows.size >= maxArrowsCap) break
                if (grid[idx] != 0) continue
                val x = idx % sx
                val y = (idx / sx) % sy
                val z = idx / sliceStride
                val pt = GridPoint3D(x, y, z)
                for (d in ArrowDir3D.entries) {
                    val nx = x + d.dx
                    val ny = y + d.dy
                    val nz = z + d.dz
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
        }

        // Phase 3: Exact 3D DAG-Safe 100% Voxel-Completion Engine on EXTREME (and fast polish on EXPERT+SOLID)
        if (arrows.isNotEmpty() && emptyCount > 0 &&
            (difficulty == ArrowDifficulty.EXTREME || (difficulty == ArrowDifficulty.EXPERT && fillMode == ArrowFillMode.SOLID && !isLarge3D))
        ) {
            nextId = fillAllRemainingSlots3D(
                arrows = arrows,
                grid = grid,
                sx = sx,
                sy = sy,
                sz = sz,
                startNextId = nextId,
                fullExactClosure = difficulty == ArrowDifficulty.EXTREME
            )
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

    /**
     * Exact 3D DAG-safe voxel-completion engine ensuring 100% of active 3D slots hold an arrow part
     * on EXTREME difficulty while strictly preserving 3D acyclic solvability!
     */
    private fun fillAllRemainingSlots3D(
        arrows: MutableList<ArrowPath3D>,
        grid: IntArray,
        sx: Int,
        sy: Int,
        sz: Int,
        startNextId: Int,
        fullExactClosure: Boolean
    ): Int {
        var nextId = startNextId
        val total = sx * sy * sz
        val sliceStride = sx * sy
        val idToPos = HashMap<Int, Int>(arrows.size * 2)
        for (i in arrows.indices) idToPos[arrows[i].id] = i

        fun isPointOnRay3D(p: GridPoint3D, head: GridPoint3D, dir: ArrowDir3D): Boolean = when (dir) {
            ArrowDir3D.POS_X -> p.y == head.y && p.z == head.z && p.x > head.x
            ArrowDir3D.NEG_X -> p.y == head.y && p.z == head.z && p.x < head.x
            ArrowDir3D.POS_Y -> p.x == head.x && p.z == head.z && p.y > head.y
            ArrowDir3D.NEG_Y -> p.x == head.x && p.z == head.z && p.y < head.y
            ArrowDir3D.POS_Z -> p.x == head.x && p.y == head.y && p.z > head.z
            ArrowDir3D.NEG_Z -> p.x == head.x && p.y == head.y && p.z < head.z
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

            val order = solveOrder3D(ArrowLevel3D(0, sx, sy, sz, arrows)) ?: return nextId
            val rankMap = HashMap<Int, Double>(order.size * 2)
            for (i in order.indices) rankMap[order[i]] = (i + 1) * 1000.0

            val minRayRank = DoubleArray(total) { Double.POSITIVE_INFINITY }
            val minRayOwner = IntArray(total) { 0 }
            val secondMinRayRank = DoubleArray(total) { Double.POSITIVE_INFINITY }

            fun stampRay(head: GridPoint3D, dir: ArrowDir3D, ownerId: Int, r: Double) {
                var x = head.x + dir.dx
                var y = head.y + dir.dy
                var z = head.z + dir.dz
                while (x in 0 until sx && y in 0 until sy && z in 0 until sz) {
                    val idx = idx3(x, y, z, sx, sy)
                    if (r < minRayRank[idx]) {
                        secondMinRayRank[idx] = minRayRank[idx]
                        minRayRank[idx] = r
                        minRayOwner[idx] = ownerId
                    } else if (r < secondMinRayRank[idx] && ownerId != minRayOwner[idx]) {
                        secondMinRayRank[idx] = r
                    }
                    x += dir.dx
                    y += dir.dy
                    z += dir.dz
                }
            }

            for (a in arrows) {
                val r = rankMap[a.id] ?: continue
                stampRay(a.head, a.dir, a.id, r)
            }

            var roundProgress = false

            // Pass 1: Zero-cycle 3D Head-Advance + Tail-Absorption flood-fill
            var floodProgress = true
            while (floodProgress) {
                floodProgress = false
                for (idx in empties) {
                    if (grid[idx] != 0) continue
                    val x = idx % sx
                    val y = (idx / sx) % sy
                    val z = idx / sliceStride
                    val pt = GridPoint3D(x, y, z)

                    var filledThis = false
                    for (d in ArrowDir3D.entries) {
                        val nx = x + d.dx
                        val ny = y + d.dy
                        val nz = z + d.dz
                        if (nx !in 0 until sx || ny !in 0 until sy || nz !in 0 until sz) continue
                        val nid = grid[idx3(nx, ny, nz, sx, sy)]
                        if (nid <= 0) continue
                        val aPos = idToPos[nid] ?: continue
                        val a = arrows[aPos]
                        if (a.head.x == nx && a.head.y == ny && a.head.z == nz &&
                            a.head.x + a.dir.dx == x && a.head.y + a.dir.dy == y && a.head.z + a.dir.dz == z
                        ) {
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

                    for (d in ArrowDir3D.entries) {
                        val nx = x + d.dx
                        val ny = y + d.dy
                        val nz = z + d.dz
                        if (nx !in 0 until sx || ny !in 0 until sy || nz !in 0 until sz) continue
                        val nid = grid[idx3(nx, ny, nz, sx, sy)]
                        if (nid <= 0) continue
                        val aPos = idToPos[nid] ?: continue
                        val a = arrows[aPos]
                        if (a.cells[0].x == nx && a.cells[0].y == ny && a.cells[0].z == nz) {
                            val r = rankMap[nid] ?: continue
                            if (r < minRayRank[idx] && !isPointOnRay3D(pt, a.head, a.dir)) {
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

            // Pass 2: Exact Rank-Interval 2-Voxel 3D Arrow Insertion
            fun maxRayRankFrom(head: GridPoint3D, dir: ArrowDir3D): Double {
                var lo = -1000.0
                var x = head.x + dir.dx
                var y = head.y + dir.dy
                var z = head.z + dir.dz
                while (x in 0 until sx && y in 0 until sy && z in 0 until sz) {
                    val hit = grid[idx3(x, y, z, sx, sy)]
                    if (hit > 0) {
                        val hr = rankMap[hit] ?: return Double.POSITIVE_INFINITY
                        if (hr > lo) lo = hr
                    }
                    x += dir.dx
                    y += dir.dy
                    z += dir.dz
                }
                return lo
            }

            for (idx in empties) {
                if (grid[idx] != 0) continue
                val x = idx % sx
                val y = (idx / sx) % sy
                val z = idx / sliceStride
                val pt = GridPoint3D(x, y, z)
                for (d in ArrowDir3D.entries) {
                    val nx = x + d.dx
                    val ny = y + d.dy
                    val nz = z + d.dz
                    if (nx !in 0 until sx || ny !in 0 until sy || nz !in 0 until sz) continue
                    val nIdx = idx3(nx, ny, nz, sx, sy)
                    if (grid[nIdx] != 0) continue
                    val nPt = GridPoint3D(nx, ny, nz)
                    val hiRank = min(minRayRank[idx], minRayRank[nIdx])

                    val loFwd = maxRayRankFrom(nPt, d)
                    if (loFwd < hiRank) {
                        val id = nextId++
                        val newRank = if (hiRank.isFinite()) (loFwd + hiRank) * 0.5 else loFwd + 1000.0
                        idToPos[id] = arrows.size
                        arrows.add(ArrowPath3D(id, listOf(pt, nPt), d, d.axisIndex))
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
                        arrows.add(ArrowPath3D(id, listOf(nPt, pt), d.opposite(), d.opposite().axisIndex))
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

        // Pass 3: Exact 3D DAG-verified closure for any final stubborn isolated 1-voxel pockets!
        var remaining = collectEmpties()
        var closurePasses = 0
        var solveBudget = if (total > 8000) 200 else 1200
        while (remaining.isNotEmpty() && closurePasses < 4 && solveBudget > 0) {
            closurePasses++
            var anyFixed = false
            for (idx in remaining) {
                if (solveBudget <= 0) break
                if (grid[idx] != 0) continue
                val x = idx % sx
                val y = (idx / sx) % sy
                val z = idx / sliceStride
                val pt = GridPoint3D(x, y, z)
                var fixed = false

                for (d in ArrowDir3D.entries) {
                    if (fixed || solveBudget <= 0) break
                    val nx = x + d.dx
                    val ny = y + d.dy
                    val nz = z + d.dz
                    if (nx !in 0 until sx || ny !in 0 until sy || nz !in 0 until sz) continue
                    val nIdx = idx3(nx, ny, nz, sx, sy)
                    val nid = grid[nIdx]
                    if (nid == 0) {
                        val nPt = GridPoint3D(nx, ny, nz)
                        val opts = listOf(
                            ArrowPath3D(nextId, listOf(pt, nPt), d, d.axisIndex),
                            ArrowPath3D(nextId, listOf(nPt, pt), d.opposite(), d.opposite().axisIndex)
                        )
                        for (cand in opts) {
                            solveBudget--
                            arrows.add(cand)
                            if (solveOrder3D(ArrowLevel3D(0, sx, sy, sz, arrows)) != null) {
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
                    val k = a.cells.indexOfFirst { it.x == nx && it.y == ny && it.z == nz }
                    if (k < 0) continue

                    // 3a. Direct Tail-Absorption
                    if (k == 0 && !isPointOnRay3D(pt, a.head, a.dir)) {
                        solveBudget--
                        arrows[aPos] = a.copy(cells = listOf(pt) + a.cells)
                        if (solveOrder3D(ArrowLevel3D(0, sx, sy, sz, arrows)) != null) {
                            grid[idx] = nid
                            fixed = true
                            anyFixed = true
                            break
                        }
                        arrows[aPos] = a
                    }

                    // 3b. Direct Head-Advance
                    if (k == a.cells.lastIndex &&
                        a.head.x + a.dir.dx == x && a.head.y + a.dir.dy == y && a.head.z + a.dir.dz == z
                    ) {
                        solveBudget--
                        arrows[aPos] = a.copy(cells = a.cells + pt)
                        if (solveOrder3D(ArrowLevel3D(0, sx, sy, sz, arrows)) != null) {
                            grid[idx] = nid
                            fixed = true
                            anyFixed = true
                            break
                        }
                        arrows[aPos] = a
                    }

                    // 3c. Mid-Arrow / Tail-Donor Split at k (0 <= k <= size - 3)
                    if (a.cells.size >= 3 && k <= a.cells.size - 3) {
                        val suffixCells = a.cells.subList(k + 1, a.cells.size)
                        val prefixFwd = a.cells.subList(0, k + 1) + pt
                        val prefixRev = prefixFwd.asReversed()
                        val suffixArrow = a.copy(cells = suffixCells)
                        val dFwd = dirBetween3D(prefixFwd[prefixFwd.size - 2], prefixFwd.last())
                        val dRev = dirBetween3D(prefixRev[prefixRev.size - 2], prefixRev.last())
                        val candPrefixes = listOf(
                            ArrowPath3D(nextId, prefixFwd, dFwd, dFwd.axisIndex),
                            ArrowPath3D(nextId, prefixRev, dRev, dRev.axisIndex)
                        )
                        for (pref in candPrefixes) {
                            if (pref.cells.any { it != pref.head && isPointOnRay3D(it, pref.head, pref.dir) }) continue
                            solveBudget--
                            arrows[aPos] = suffixArrow
                            arrows.add(pref)
                            if (solveOrder3D(ArrowLevel3D(0, sx, sy, sz, arrows)) != null) {
                                idToPos[pref.id] = arrows.lastIndex
                                for (cPt in pref.cells) grid[idx3(cPt.x, cPt.y, cPt.z, sx, sy)] = pref.id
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

                    // 3c-bis. Symmetric 3D Suffix-Split at k (k >= 2):
                    //     right = [pt] + a[k..last] (with exact head dir!)
                    //     left  = a[0..k-1] (forward or reversed!)
                    if (a.cells.size >= 3 && k >= 2) {
                        val rightCells = listOf(pt) + a.cells.subList(k, a.cells.size)
                        val rightDir = dirBetween3D(rightCells[rightCells.size - 2], rightCells.last())
                        val rightArrow = a.copy(cells = rightCells, dir = rightDir, colorIndex = rightDir.axisIndex)
                        if (rightArrow.cells.none { it != rightArrow.head && isPointOnRay3D(it, rightArrow.head, rightArrow.dir) }) {
                            val leftFwd = a.cells.subList(0, k)
                            val leftRev = leftFwd.asReversed()
                            val dFwd = dirBetween3D(leftFwd[leftFwd.size - 2], leftFwd.last())
                            val dRev = dirBetween3D(leftRev[leftRev.size - 2], leftRev.last())
                            val candLefts = listOf(
                                ArrowPath3D(nextId, leftFwd, dFwd, dFwd.axisIndex),
                                ArrowPath3D(nextId, leftRev, dRev, dRev.axisIndex)
                            )
                            for (leftA in candLefts) {
                                if (leftA.cells.any { it != leftA.head && isPointOnRay3D(it, leftA.head, leftA.dir) }) continue
                                solveBudget--
                                arrows[aPos] = rightArrow
                                arrows.add(leftA)
                                if (solveOrder3D(ArrowLevel3D(0, sx, sy, sz, arrows)) != null) {
                                    idToPos[leftA.id] = arrows.lastIndex
                                    for (cPt in leftA.cells) grid[idx3(cPt.x, cPt.y, cPt.z, sx, sy)] = leftA.id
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

                    // 3d. Head-End L-Bend Extension
                    if (k == a.cells.lastIndex) {
                        val bentFwd = a.cells + pt
                        val bentRev = bentFwd.asReversed()
                        val dFwd = dirBetween3D(bentFwd[bentFwd.size - 2], bentFwd.last())
                        val dRev = dirBetween3D(bentRev[bentRev.size - 2], bentRev.last())
                        val candidates = listOf(
                            a.copy(cells = bentFwd, dir = dFwd, colorIndex = dFwd.axisIndex),
                            a.copy(cells = bentRev, dir = dRev, colorIndex = dRev.axisIndex)
                        )
                        for (cand in candidates) {
                            if (cand.cells.any { it != cand.head && isPointOnRay3D(it, cand.head, cand.dir) }) continue
                            solveBudget--
                            arrows[aPos] = cand
                            if (solveOrder3D(ArrowLevel3D(0, sx, sy, sz, arrows)) != null) {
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

    // --- Handcrafted 3D Signature Levels ---

    private fun arrow3D(id: Int, vararg coords: Triple<Int, Int, Int>): ArrowPath3D {
        val pts = coords.map { GridPoint3D(it.first, it.second, it.third) }
        val dir = dirBetween3D(pts[pts.size - 2], pts.last())
        return ArrowPath3D(id = id, cells = pts, dir = dir, colorIndex = dir.axisIndex)
    }

    // 3D Level 1: 100%-packed 3x3x2 two-story cube (18/18 voxels) with a true X/Y/Z causal chain!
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
            arrow3D(1, Triple(0, 0, 1), Triple(1, 0, 1)),
            arrow3D(2, Triple(2, 1, 1), Triple(2, 2, 1)),
            arrow3D(3, Triple(0, 2, 1), Triple(1, 2, 1), Triple(1, 1, 1)),
            arrow3D(4, Triple(0, 1, 0), Triple(0, 1, 1)),
            arrow3D(5, Triple(2, 1, 0), Triple(1, 1, 0)),
            arrow3D(6, Triple(0, 0, 0), Triple(1, 0, 0)),
            arrow3D(7, Triple(0, 2, 0), Triple(1, 2, 0), Triple(2, 2, 0)),
            arrow3D(8, Triple(2, 0, 0), Triple(2, 0, 1))
        )
    )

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
        for (i in 0 until 5) {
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
        val algorithm: Arrow3DAlgorithm,
        val difficulty: ArrowDifficulty = ArrowDifficulty.MEDIUM,
        val fillMode: ArrowFillMode = ArrowFillMode.SOLID
    )

    private fun procedural3DSpec(levelNumber: Int): Procedural3DSpec {
        val shapes = listOf(
            ArrowShape3D.SPHERE_3D,
            ArrowShape3D.TORUS_3D,
            ArrowShape3D.DNA_HELIX,
            ArrowShape3D.STAR_3D,
            ArrowShape3D.SPIRAL_STAIR,
            ArrowShape3D.CASTLE_3D,
            ArrowShape3D.TWIN_TOWERS,
            ArrowShape3D.HEART_3D,
            ArrowShape3D.HOURGLASS_3D,
            ArrowShape3D.PYRAMID,
            ArrowShape3D.OCTAHEDRON,
            ArrowShape3D.HOLLOW_CUBE,
            ArrowShape3D.CROSS_3D,
            ArrowShape3D.ARCH,
            ArrowShape3D.TOWER,
            ArrowShape3D.CUBE
        )
        val algos = listOf(
            Arrow3DAlgorithm.SHELL_LOCK_3D,
            Arrow3DAlgorithm.BOTTLENECK_3D,
            Arrow3DAlgorithm.HELIX_SNAKES_3D,
            Arrow3DAlgorithm.REVERSE_PEEL_3D
        )
        val idx = (levelNumber - 9).coerceAtLeast(0)
        val shape = shapes[idx % shapes.size]
        val algo = algos[(idx / 2 + idx) % algos.size]

        val n = when {
            levelNumber <= 12 -> 5
            levelNumber <= 18 -> 6
            levelNumber <= 25 -> 8
            levelNumber <= 34 -> 10
            levelNumber <= 45 -> 14
            levelNumber <= 60 -> 20
            levelNumber <= 75 -> 28
            else -> MAX_3D_SIZE
        }
        val difficulty = when {
            levelNumber <= 11 -> ArrowDifficulty.EASY
            levelNumber <= 18 -> ArrowDifficulty.MEDIUM
            levelNumber <= 28 -> ArrowDifficulty.HARD
            levelNumber <= 42 -> ArrowDifficulty.EXPERT
            else -> ArrowDifficulty.EXTREME
        }
        val fillMode = when (idx % 5) {
            2 -> ArrowFillMode.BALANCED
            4 -> ArrowFillMode.HOLLOW
            else -> ArrowFillMode.SOLID
        }
        return if (shape == ArrowShape3D.TOWER || shape == ArrowShape3D.DNA_HELIX || shape == ArrowShape3D.SPIRAL_STAIR) {
            Procedural3DSpec(n, n, (n + 2).coerceAtMost(MAX_3D_SIZE), shape, algo, difficulty, fillMode)
        } else {
            Procedural3DSpec(n, n, n, shape, algo, difficulty, fillMode)
        }
    }

    /**
     * Carves clean, intentional 3D hollow interior voids / chambers out of any 3D shape mask
     * while preserving a connected shell and pruning orphan singletons.
     */
    private fun carveHollowMask3D(
        baseMask: Set<GridPoint3D>?,
        sx: Int,
        sy: Int,
        sz: Int,
        seed: Long
    ): Set<GridPoint3D>? {
        val total = sx * sy * sz
        val sliceStride = sx * sy
        val active = BooleanArray(total)
        var initialCount = 0
        if (baseMask == null) {
            active.fill(true)
            initialCount = total
        } else {
            for (pt in baseMask) {
                if (pt.x in 0 until sx && pt.y in 0 until sy && pt.z in 0 until sz) {
                    active[idx3(pt.x, pt.y, pt.z, sx, sy)] = true
                    initialCount++
                }
            }
        }
        if (initialCount < 24 || min(sx, min(sy, sz)) < 4) return baseMask

        // Compute fast 1-pass interior depth via multi-source BFS from exterior boundary
        val dist = IntArray(total) { -1 }
        val queue = IntArray(total)
        var head = 0
        var tail = 0
        for (z in 0 until sz) {
            val zOff = z * sliceStride
            for (y in 0 until sy) {
                val yOff = zOff + y * sx
                for (x in 0 until sx) {
                    val idx = yOff + x
                    if (!active[idx]) continue
                    val onBoundary = x == 0 || x == sx - 1 || y == 0 || y == sy - 1 || z == 0 || z == sz - 1 ||
                        !active[idx - 1] || !active[idx + 1] ||
                        !active[idx - sx] || !active[idx + sx] ||
                        !active[idx - sliceStride] || !active[idx + sliceStride]
                    if (onBoundary) {
                        dist[idx] = 0
                        queue[tail++] = idx
                    }
                }
            }
        }
        var maxDist = 0
        while (head < tail) {
            val idx = queue[head++]
            val d = dist[idx]
            if (d > maxDist) maxDist = d
            val x = idx % sx
            val y = (idx / sx) % sy
            val z = idx / sliceStride
            val nd = d + 1
            if (x > 0 && active[idx - 1] && dist[idx - 1] == -1) { dist[idx - 1] = nd; queue[tail++] = idx - 1 }
            if (x + 1 < sx && active[idx + 1] && dist[idx + 1] == -1) { dist[idx + 1] = nd; queue[tail++] = idx + 1 }
            if (y > 0 && active[idx - sx] && dist[idx - sx] == -1) { dist[idx - sx] = nd; queue[tail++] = idx - sx }
            if (y + 1 < sy && active[idx + sx] && dist[idx + sx] == -1) { dist[idx + sx] = nd; queue[tail++] = idx + sx }
            if (z > 0 && active[idx - sliceStride] && dist[idx - sliceStride] == -1) { dist[idx - sliceStride] = nd; queue[tail++] = idx - sliceStride }
            if (z + 1 < sz && active[idx + sliceStride] && dist[idx + sliceStride] == -1) { dist[idx + sliceStride] = nd; queue[tail++] = idx + sliceStride }
        }

        val carved = active.copyOf()
        var carvedCount = 0
        val maxRemovable = (initialCount * 0.48).toInt()
        val rng = Random(seed xor 0x3D11011L)

        if (maxDist >= 1) {
            // Carve deep interior core voxels first (leaving crisp shell thickness)
            val shellThick = if (maxDist >= 4) 2 else 1
            for (i in 0 until total) {
                if (carved[i] && dist[i] >= shellThick && carvedCount < maxRemovable) {
                    carved[i] = false
                    carvedCount++
                }
            }
        }

        // If shape was already thin/hollow, carve clean symmetric architectural windows/pockets
        if (carvedCount < initialCount * 0.14) {
            val cx = (sx - 1) / 2.0
            val cy = (sy - 1) / 2.0
            val cz = (sz - 1) / 2.0
            val phase = rng.nextInt(3)
            for (z in 0 until sz) {
                for (y in 0 until sy) {
                    for (x in 0 until sx) {
                        val idx = idx3(x, y, z, sx, sy)
                        if (!carved[idx] || carvedCount >= maxRemovable) continue
                        val wx = (x + phase) % 3 == 1
                        val wy = (y + phase) % 3 == 1
                        val wz = (z + phase) % 3 == 1
                        val nearAxis = (abs(x - cx) <= 0.7 && abs(y - cy) <= 0.7) ||
                            (abs(y - cy) <= 0.7 && abs(z - cz) <= 0.7) ||
                            (abs(x - cx) <= 0.7 && abs(z - cz) <= 0.7)
                        if ((wx && wy) || (wy && wz) || nearAxis) {
                            carved[idx] = false
                            carvedCount++
                        }
                    }
                }
            }
        }

        // Prune orphan singletons so every remaining voxel can form a >=2-voxel arrow
        val out = HashSet<GridPoint3D>(min(initialCount, 8192))
        for (z in 0 until sz) {
            val zOff = z * sliceStride
            for (y in 0 until sy) {
                val yOff = zOff + y * sx
                for (x in 0 until sx) {
                    val idx = yOff + x
                    if (!carved[idx]) continue
                    val hasNeighbor =
                        (x > 0 && carved[idx - 1]) ||
                            (x + 1 < sx && carved[idx + 1]) ||
                            (y > 0 && carved[idx - sx]) ||
                            (y + 1 < sy && carved[idx + sx]) ||
                            (z > 0 && carved[idx - sliceStride]) ||
                            (z + 1 < sz && carved[idx + sliceStride])
                    if (hasNeighbor) out.add(GridPoint3D(x, y, z))
                }
            }
        }
        return if (out.size >= max(12, (initialCount * 0.42).toInt())) out else baseMask
    }

    // --- Fast Internal 3D Grid Helpers ---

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

    private fun pickHotOrRandomEmpty3D(
        emptyVoxels: IntArray,
        emptyCount: Int,
        rayHeat: IntArray,
        rng: Random
    ): Int {
        var bestIdx = emptyVoxels[rng.nextInt(emptyCount)]
        var bestHeat = rayHeat[bestIdx]
        val samples = min(10, emptyCount)
        for (s in 1 until samples) {
            val cand = emptyVoxels[rng.nextInt(emptyCount)]
            val h = rayHeat[cand]
            if (h > bestHeat) {
                bestHeat = h
                bestIdx = cand
            }
        }
        return bestIdx
    }

    private fun buildGuidedSnake3D(
        start: GridPoint3D,
        grid: IntArray,
        sx: Int,
        sy: Int,
        sz: Int,
        maxLen: Int,
        algo: Arrow3DAlgorithm,
        difficulty: ArrowDifficulty,
        rayHeat: IntArray,
        rng: Random
    ): List<GridPoint3D> {
        val path = ArrayList<GridPoint3D>(maxLen)
        path.add(start)
        val inPath = HashSet<GridPoint3D>(maxLen * 2)
        inPath.add(start)
        var current = start
        var lastDir: ArrowDir3D? = null

        val straightBias = when (difficulty) {
            ArrowDifficulty.EASY -> 0.80f
            ArrowDifficulty.MEDIUM -> 0.55f
            ArrowDifficulty.HARD -> 0.38f
            ArrowDifficulty.EXPERT -> 0.28f
            ArrowDifficulty.EXTREME -> 0.20f
        }

        while (path.size < maxLen) {
            val options = ArrowDir3D.entries.filter { d ->
                val nx = current.x + d.dx
                val ny = current.y + d.dy
                val nz = current.z + d.dz
                nx in 0 until sx && ny in 0 until sy && nz in 0 until sz &&
                    grid[idx3(nx, ny, nz, sx, sy)] == 0 && GridPoint3D(nx, ny, nz) !in inPath
            }
            if (options.isEmpty()) break

            val chosen = when {
                difficulty == ArrowDifficulty.EASY -> {
                    if (lastDir != null && lastDir in options && rng.nextFloat() < straightBias) {
                        lastDir
                    } else {
                        options[rng.nextInt(options.size)]
                    }
                }
                algo == Arrow3DAlgorithm.HELIX_SNAKES_3D -> {
                    val axisSwitches = if (lastDir != null) options.filter { it.axisIndex != lastDir!!.axisIndex } else options
                    val switchProb = if (difficulty >= ArrowDifficulty.EXPERT) 0.82f else 0.72f
                    if (axisSwitches.isNotEmpty() && rng.nextFloat() < switchProb) {
                        axisSwitches[rng.nextInt(axisSwitches.size)]
                    } else {
                        options[rng.nextInt(options.size)]
                    }
                }
                algo == Arrow3DAlgorithm.BOTTLENECK_3D || algo == Arrow3DAlgorithm.SHELL_LOCK_3D || difficulty >= ArrowDifficulty.HARD -> {
                    val heatW = when (difficulty) {
                        ArrowDifficulty.EXTREME -> 16
                        ArrowDifficulty.EXPERT -> 13
                        ArrowDifficulty.HARD -> 10
                        else -> 8
                    }
                    val bendW = if (difficulty >= ArrowDifficulty.EXPERT) 4 else 3
                    options.maxByOrNull { d ->
                        val nx = current.x + d.dx
                        val ny = current.y + d.dy
                        val nz = current.z + d.dz
                        rayHeat[idx3(nx, ny, nz, sx, sy)] * heatW +
                            (if (lastDir != null && d.axisIndex != lastDir!!.axisIndex) bendW else 1) +
                            rng.nextInt(4)
                    } ?: options.first()
                }
                else -> {
                    if (lastDir != null && lastDir in options && rng.nextFloat() < straightBias) {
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
        difficulty: ArrowDifficulty,
        rayHeat: IntArray
    ): Int {
        var heat = 0
        for (pt in path) heat += rayHeat[idx3(pt.x, pt.y, pt.z, sx, sy)]
        val bends = countBends3D(path)
        val base = when (algo) {
            Arrow3DAlgorithm.BOTTLENECK_3D -> heat * 20 + bends * 4 + path.size * 2
            Arrow3DAlgorithm.HELIX_SNAKES_3D -> bends * 9 + path.size * 5 + heat * 6
            Arrow3DAlgorithm.SHELL_LOCK_3D -> heat * 16 + path.size * 3 + bends * 3
            else -> heat * 8 + path.size * 2 + bends * 2
        }
        return when (difficulty) {
            ArrowDifficulty.EASY -> -heat * 4 - bends * 3 - path.size
            ArrowDifficulty.MEDIUM -> base
            ArrowDifficulty.HARD -> base + heat * 6 + bends * 2
            ArrowDifficulty.EXPERT -> base + heat * 14 + bends * 5
            ArrowDifficulty.EXTREME -> base + heat * 24 + bends * 8 + path.size * 2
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
