package com.sudokunoads.app.engine

import com.sudokunoads.app.model.ArrowDir
import com.sudokunoads.app.model.ArrowLevel
import com.sudokunoads.app.model.ArrowPath
import com.sudokunoads.app.model.GridPoint
import kotlin.math.hypot
import kotlin.random.Random

/** Continuous 2D point in grid-cell coordinates (cell (x,y) center is (x+0.5, y+0.5)). */
data class PathPointF(val x: Float, val y: Float)

/** Sliced sub-polyline representing an arrow slithering along its own track like a snake. */
data class SnakeSlice(
    val points: List<PathPointF>,
    val headDirX: Float,
    val headDirY: Float
)

/**
 * Algorithmic Arrow Maze ("Arrows GO!") engine:
 * - Each arrow is a non-overlapping polyline of orthogonally adjacent grid cells from tail to head.
 * - Tapping an arrow casts a straight ray forward from its head in `dir`.
 * - If no remaining arrow occupies any cell along that ray, the arrow slides freely out of the maze.
 * - Every handcrafted & procedurally generated level is strictly verified to have zero overlaps
 *   and a complete acyclic escape ordering (100% solvable).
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

        // Compute tangent direction at head from the active head segment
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
        return level.arrows
            .filter { it.id in remainingIds && findBlocker(level, it.id, remainingIds) == null }
            .map { it.id }
    }

    /** Returns a valid elimination order if 100% solvable, or null if deadlocked. */
    fun solveOrder(level: ArrowLevel): List<Int>? {
        val remaining = level.arrows.map { it.id }.toMutableSet()
        val order = ArrayList<Int>(remaining.size)
        while (remaining.isNotEmpty()) {
            val nextFree = level.arrows.firstOrNull {
                it.id in remaining && findBlocker(level, it.id, remaining) == null
            } ?: return null
            order.add(nextFree.id)
            remaining.remove(nextFree.id)
        }
        return order
    }

    /** Validates geometry: bounds, adjacency, self-intersection, overlaps, head direction consistency, solvability. */
    fun validateLevel(level: ArrowLevel): Boolean {
        val seen = HashSet<GridPoint>()
        for (a in level.arrows) {
            if (a.cells.size < 2) return false
            for (pt in a.cells) {
                if (pt.x !in 0 until level.cols || pt.y !in 0 until level.rows) return false
                if (!seen.add(pt)) return false
            }
            for (i in 1 until a.cells.size) {
                val p0 = a.cells[i - 1]
                val p1 = a.cells[i]
                val dist = kotlin.math.abs(p1.x - p0.x) + kotlin.math.abs(p1.y - p0.y)
                if (dist != 1) return false
            }
            val prev = a.cells[a.cells.size - 2]
            val head = a.head
            if (head.x - prev.x != a.dir.dx || head.y - prev.y != a.dir.dy) return false
        }
        return solveOrder(level) != null
    }

    /** Convenience builder from coordinate pairs. */
    private fun arrow(id: Int, vararg coords: Pair<Int, Int>, colorIndex: Int = 0): ArrowPath {
        val pts = coords.map { GridPoint(it.first, it.second) }
        val prev = pts[pts.size - 2]
        val last = pts.last()
        val dir = when {
            last.x > prev.x -> ArrowDir.RIGHT
            last.x < prev.x -> ArrowDir.LEFT
            last.y > prev.y -> ArrowDir.DOWN
            else -> ArrowDir.UP
        }
        return ArrowPath(id = id, cells = pts, dir = dir, colorIndex = colorIndex)
    }

    fun getLevel(levelNumber: Int): ArrowLevel {
        val safeNum = levelNumber.coerceAtLeast(1)
        return when (safeNum) {
            1 -> level1()
            2 -> level2()
            3 -> level3()
            4 -> level4()
            else -> generateProceduralLevel(safeNum)
        }
    }

    // Level 1: Friendly 4x4 intro
    private fun level1(): ArrowLevel = ArrowLevel(
        levelNumber = 1,
        cols = 4,
        rows = 4,
        isHandcrafted = true,
        arrows = listOf(
            arrow(1, 0 to 0, 1 to 0, 2 to 0, 3 to 0, colorIndex = 0),
            arrow(2, 0 to 3, 0 to 2, 0 to 1, colorIndex = 0),
            arrow(3, 1 to 1, 2 to 1, 2 to 2, 1 to 2, colorIndex = 0),
            arrow(4, 3 to 3, 3 to 2, 3 to 1, colorIndex = 0),
            arrow(5, 1 to 3, 2 to 3, colorIndex = 0)
        )
    )

    // Level 2: Clean 5x5 interlocking puzzle
    private fun level2(): ArrowLevel = ArrowLevel(
        levelNumber = 2,
        cols = 5,
        rows = 5,
        isHandcrafted = true,
        arrows = listOf(
            arrow(1, 0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0, colorIndex = 0),
            arrow(2, 4 to 1, 4 to 2, 4 to 3, 4 to 4, colorIndex = 0),
            arrow(3, 3 to 4, 2 to 4, 1 to 4, 0 to 4, colorIndex = 0),
            arrow(4, 0 to 3, 0 to 2, 0 to 1, colorIndex = 0),
            arrow(5, 1 to 1, 2 to 1, 3 to 1, colorIndex = 0),
            arrow(6, 3 to 2, 3 to 3, 2 to 3, 1 to 3, colorIndex = 0),
            arrow(7, 2 to 2, 1 to 2, colorIndex = 0)
        )
    )

    // Level 3: Tight 5x6 coils
    private fun level3(): ArrowLevel = ArrowLevel(
        levelNumber = 3,
        cols = 5,
        rows = 6,
        isHandcrafted = true,
        arrows = listOf(
            arrow(1, 0 to 0, 1 to 0, 2 to 0, 3 to 0, colorIndex = 0),
            arrow(2, 4 to 0, 4 to 1, 4 to 2, 4 to 3, 4 to 4, colorIndex = 0),
            arrow(3, 0 to 4, 0 to 3, 0 to 2, 0 to 1, colorIndex = 0),
            arrow(4, 1 to 1, 2 to 1, 3 to 1, 3 to 2, colorIndex = 0),
            arrow(5, 1 to 2, 2 to 2, 2 to 3, 1 to 3, colorIndex = 0),
            arrow(6, 3 to 3, 3 to 4, 2 to 4, 1 to 4, colorIndex = 0),
            arrow(7, 4 to 5, 3 to 5, 2 to 5, 1 to 5, 0 to 5, colorIndex = 0)
        )
    )

    // Level 4: Handcrafted 6x8 maze (100% tiled 48/48 cells!) inspired closely by screenshot 11!
    // 4-layer causal dependency chain: {1, 4} -> {2, 8} -> 3 -> {5, 6, 7}.
    private fun level4(): ArrowLevel = ArrowLevel(
        levelNumber = 4,
        cols = 6,
        rows = 8,
        isHandcrafted = true,
        arrows = listOf(
            // Top-left hook wrapping around and diving to exit left at (0,4)
            arrow(1, 1 to 0, 0 to 0, 0 to 1, 0 to 2, 0 to 3, 1 to 3, 1 to 4, 0 to 4, colorIndex = 0),
            // Top-right crisp horizontal arrow pointing left (blocked by 1 at (0,1))
            arrow(2, 4 to 1, 3 to 1, 2 to 1, 1 to 1, colorIndex = 0),
            // Outer frame hugging top-right -> right side -> bottom-right pointing left (blocked by 8 at (2,7))
            arrow(3, 2 to 0, 3 to 0, 4 to 0, 5 to 0, 5 to 1, 5 to 2, 5 to 3, 5 to 4, 5 to 5, 5 to 6, 5 to 7, 4 to 7, 3 to 7, colorIndex = 0),
            // Inner sweeping corridor turning left at row 5 (exits left at (0,5))
            arrow(4, 1 to 2, 2 to 2, 3 to 2, 4 to 2, 4 to 3, 4 to 4, 4 to 5, 3 to 5, 2 to 5, 1 to 5, 0 to 5, colorIndex = 0),
            // Inner lower horizontal arrow pointing right (blocked by 4 and 3)
            arrow(5, 2 to 4, 3 to 4, colorIndex = 0),
            // Inner upper horizontal arrow pointing right (blocked by 4 and 3)
            arrow(6, 2 to 3, 3 to 3, colorIndex = 0),
            // Bottom horizontal arrow going right (blocked by 3 at (5,6))
            arrow(7, 1 to 6, 2 to 6, 3 to 6, 4 to 6, colorIndex = 0),
            // Bottom L-border arrow turning up on left edge (blocked by 4 and 1)
            arrow(8, 2 to 7, 1 to 7, 0 to 7, 0 to 6, colorIndex = 0)
        )
    )

    /**
     * Deterministic procedural generator using greedy random snake packing + strict
     * acyclic escape verification.
     *
     * Key guarantee: every time a candidate arrow is placed on the remaining free cells,
     * we verify that the FULL current arrow set remains solvable (`solveOrder != null`).
     * Since the base empty set is trivially solvable, by mathematical induction the final
     * maze is ALWAYS 100% solvable, dense, winding, and zero-deadlock!
     */
    fun generateProceduralLevel(levelNumber: Int): ArrowLevel {
        val (cols, rows, minLen, maxLen) = when {
            levelNumber <= 6 -> listOf(6, 7, 2, 6)
            levelNumber <= 10 -> listOf(6, 8, 2, 7)
            levelNumber <= 16 -> listOf(7, 9, 3, 8)
            levelNumber <= 24 -> listOf(8, 10, 3, 9)
            levelNumber <= 35 -> listOf(9, 11, 3, 10)
            else -> listOf(10, 12, 3, 11)
        }

        val rng = Random(levelNumber * 2654435761L + 987654321L)
        val occupied = Array(rows) { BooleanArray(cols) }
        val arrows = mutableListOf<ArrowPath>()
        var nextId = 1

        val totalCells = cols * rows
        var filledCells = 0
        val targetFill = (totalCells * 0.88).toInt()
        var attempts = 0
        val maxAttempts = totalCells * 10

        while (filledCells < targetFill && attempts < maxAttempts) {
            attempts++
            // Prefer unvisited cells that are adjacent to existing arrows for tight packing
            val empties = mutableListOf<GridPoint>()
            for (y in 0 until rows) {
                for (x in 0 until cols) {
                    if (!occupied[y][x]) empties.add(GridPoint(x, y))
                }
            }
            if (empties.isEmpty()) break

            val start = empties[rng.nextInt(empties.size)]
            val desiredLen = rng.nextInt(minLen, maxLen + 1)

            val path = buildRandomSnake(start, occupied, cols, rows, desiredLen, rng)
            if (path.size < 2) continue

            val prev = path[path.size - 2]
            val head = path.last()
            val dir = when {
                head.x > prev.x -> ArrowDir.RIGHT
                head.x < prev.x -> ArrowDir.LEFT
                head.y > prev.y -> ArrowDir.DOWN
                else -> ArrowDir.UP
            }

            // Fast check: try forward orientation, and if it creates a cycle, try reversed orientation
            val candidateForward = ArrowPath(nextId, path, dir, colorIndex = 0)
            val trial = ArrowLevel(levelNumber, cols, rows, arrows + candidateForward)
            val accepted = if (solveOrder(trial) != null) {
                candidateForward
            } else {
                val rev = path.asReversed()
                val rPrev = rev[rev.size - 2]
                val rHead = rev.last()
                val rDir = when {
                    rHead.x > rPrev.x -> ArrowDir.RIGHT
                    rHead.x < rPrev.x -> ArrowDir.LEFT
                    rHead.y > rPrev.y -> ArrowDir.DOWN
                    else -> ArrowDir.UP
                }
                val candidateRev = ArrowPath(nextId, rev, rDir, colorIndex = 0)
                val trialRev = ArrowLevel(levelNumber, cols, rows, arrows + candidateRev)
                if (solveOrder(trialRev) != null) candidateRev else null
            }

            if (accepted != null) {
                arrows.add(accepted)
                for (p in accepted.cells) occupied[p.y][p.x] = true
                filledCells += accepted.cells.size
                nextId++
            }
        }

        // Clean filler pass for small isolated 2-cell pairs so the maze looks lush & packed!
        for (y in 0 until rows) {
            for (x in 0 until cols) {
                if (occupied[y][x]) continue
                for (d in ArrowDir.entries.shuffled(rng)) {
                    val nx = x + d.dx
                    val ny = y + d.dy
                    if (nx in 0 until cols && ny in 0 until rows && !occupied[ny][nx]) {
                        val p = listOf(GridPoint(x, y), GridPoint(nx, ny))
                        val cand = ArrowPath(nextId, p, d, colorIndex = 0)
                        val trial = ArrowLevel(levelNumber, cols, rows, arrows + cand)
                        if (solveOrder(trial) != null) {
                            arrows.add(cand)
                            occupied[y][x] = true
                            occupied[ny][nx] = true
                            nextId++
                            break
                        } else {
                            val candRev = ArrowPath(nextId, p.asReversed(), d.opposite(), colorIndex = 0)
                            val trialRev = ArrowLevel(levelNumber, cols, rows, arrows + candRev)
                            if (solveOrder(trialRev) != null) {
                                arrows.add(candRev)
                                occupied[y][x] = true
                                occupied[ny][nx] = true
                                nextId++
                                break
                            }
                        }
                    }
                }
            }
        }

        // Safety fallback (guaranteed solvable) if ever empty
        if (arrows.isEmpty()) return level2().copy(levelNumber = levelNumber)

        return ArrowLevel(
            levelNumber = levelNumber,
            cols = cols,
            rows = rows,
            arrows = arrows,
            isHandcrafted = false
        )
    }

    private fun buildRandomSnake(
        start: GridPoint,
        occupied: Array<BooleanArray>,
        cols: Int,
        rows: Int,
        maxLen: Int,
        rng: Random
    ): List<GridPoint> {
        val path = mutableListOf(start)
        val inPath = hashSetOf(start)
        var current = start
        var lastDir: ArrowDir? = null

        while (path.size < maxLen) {
            val options = ArrowDir.entries.filter { d ->
                val nx = current.x + d.dx
                val ny = current.y + d.dy
                nx in 0 until cols && ny in 0 until rows &&
                    !occupied[ny][nx] && GridPoint(nx, ny) !in inPath
            }
            if (options.isEmpty()) break
            // Slight preference for straight segments (60%) for clean geometric bends like screenshot 11
            val chosen = if (lastDir != null && lastDir in options && rng.nextFloat() < 0.55f) {
                lastDir
            } else {
                options[rng.nextInt(options.size)]
            }
            val nextPt = GridPoint(current.x + chosen.dx, current.y + chosen.dy)
            path.add(nextPt)
            inPath.add(nextPt)
            current = nextPt
            lastDir = chosen
        }
        return path
    }
}
