package com.sudokunoads.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudokunoads.app.engine.Arrows3DEngine
import com.sudokunoads.app.engine.Point3F
import com.sudokunoads.app.model.Arrow3DAlgorithm
import com.sudokunoads.app.model.ArrowLevel3D
import com.sudokunoads.app.model.ArrowPath3D
import com.sudokunoads.app.model.ArrowShape3D
import com.sudokunoads.app.ui.components.ConfettiOverlay
import com.sudokunoads.app.ui.components.TopBackBar
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private enum class ColorMode3D { AXIS, LAYER, INK }

private data class Projected3D(
    val x: Float,
    val y: Float,
    val camZ: Float,
    val scale: Float
)

private sealed class RenderPrim3D(val depth: Float) {
    class EdgePrim(
        val a: Offset,
        val b: Offset,
        val color: Color,
        val width: Float,
        depth: Float
    ) : RenderPrim3D(depth)

    class TubeSegmentPrim(
        val a: Offset,
        val b: Offset,
        val baseColor: Color,
        val outlineColor: Color,
        val highlightColor: Color,
        val width: Float,
        depth: Float
    ) : RenderPrim3D(depth)

    class ConeFacePrim(
        val p0: Offset,
        val p1: Offset,
        val p2: Offset,
        val fillColor: Color,
        val strokeColor: Color,
        depth: Float
    ) : RenderPrim3D(depth)

    class RayPrim(
        val a: Offset,
        val b: Offset,
        val color: Color,
        val width: Float,
        depth: Float
    ) : RenderPrim3D(depth)
}

/**
 * Interactive 3D Arrows Space screen with real-time perspective orbit camera,
 * segment-level Painter's depth sorting, shaded 3D tubular snakes & pyramid arrowheads,
 * live RGB axis gizmo, Z-layer slicer, and 3D snake-slither exit animations!
 */
@Composable
fun Arrows3DGameScreen(
    levelNumber: Int,
    customConfig: Triple<Triple<Int, Int, Int>, Pair<ArrowShape3D, Arrow3DAlgorithm>, Long>? = null,
    onBack: () -> Unit,
    onNextLevel: (Int) -> Unit,
    onNewCustomSeed: ((Long) -> Unit)? = null,
    onLevelCompleted: (levelNum: Int, isCustom: Boolean, perfect: Boolean, elapsedSeconds: Int) -> Unit,
    onEscapeFeedback: () -> Unit,
    onBlockedFeedback: () -> Unit,
    onWinFeedback: () -> Unit
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()

    val levelKey = remember(levelNumber, customConfig) {
        if (customConfig != null) "custom_${customConfig.first}_${customConfig.second}_${customConfig.third}"
        else "lvl3d_$levelNumber"
    }

    val level: ArrowLevel3D = remember(levelKey) {
        if (customConfig != null) {
            val (dims, shapeAlgo, seed) = customConfig
            Arrows3DEngine.generateCustomLevel3D(
                sizeX = dims.first,
                sizeY = dims.second,
                sizeZ = dims.third,
                shape = shapeAlgo.first,
                algorithm = shapeAlgo.second,
                seed = seed,
                levelNumber = 0
            )
        } else {
            Arrows3DEngine.getLevel3D(levelNumber)
        }
    }

    var remainingIds by remember(levelKey) { mutableStateOf(level.arrows.map { it.id }.toSet()) }
    val exitingAnims = remember(levelKey) { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    val blockedAnims = remember(levelKey) { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    var flashBlockerId by remember(levelKey) { mutableStateOf<Int?>(null) }

    var hintedArrowId by remember(levelKey) { mutableStateOf<Int?>(null) }
    var lives by remember(levelKey) { mutableIntStateOf(3) }
    var mistakes by remember(levelKey) { mutableIntStateOf(0) }
    var elapsedSeconds by remember(levelKey) { mutableIntStateOf(0) }
    var isWon by remember(levelKey) { mutableStateOf(false) }
    var isLost by remember(levelKey) { mutableStateOf(false) }
    var statusToast by remember(levelKey) { mutableStateOf<String?>(null) }
    var confettiTrigger by remember(levelKey) { mutableIntStateOf(0) }

    // 3D Orbit Camera state (Animatable for smooth preset snaps, direct snap during finger drag!)
    val yawAnim = remember(levelKey) { Animatable(0.68f) }
    val pitchAnim = remember(levelKey) { Animatable(0.52f) }
    var zoom by remember(levelKey) { mutableFloatStateOf(1f) }
    var focusedLayer by remember(levelKey) { mutableStateOf<Int?>(null) } // null = All Z layers
    var colorMode by remember(levelKey) { mutableStateOf(ColorMode3D.AXIS) }

    val inkColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
    val wireColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f)
    val escapeGreen = AccentGreen
    val blockRed = AccentRed
    val hintBlue = MaterialTheme.colorScheme.primary
    val slitherEasing = remember { CubicBezierEasing(0.32f, 0.0f, 0.62f, 1.0f) }

    LaunchedEffect(levelKey, isWon, isLost) {
        while (!isWon && !isLost) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    LaunchedEffect(statusToast) {
        if (statusToast != null) {
            delay(1900L)
            statusToast = null
        }
    }

    LaunchedEffect(flashBlockerId) {
        if (flashBlockerId != null) {
            delay(650L)
            flashBlockerId = null
        }
    }

    fun resetLevel() {
        remainingIds = level.arrows.map { it.id }.toSet()
        exitingAnims.clear()
        blockedAnims.clear()
        flashBlockerId = null
        hintedArrowId = null
        lives = 3
        mistakes = 0
        elapsedSeconds = 0
        isWon = false
        isLost = false
        statusToast = null
        focusedLayer = null
        zoom = 1f
        scope.launch {
            launch { yawAnim.animateTo(0.68f, tween(320, easing = FastOutSlowInEasing)) }
            launch { pitchAnim.animateTo(0.52f, tween(320, easing = FastOutSlowInEasing)) }
        }
    }

    fun snapCamera(targetYaw: Float, targetPitch: Float) {
        scope.launch {
            launch { yawAnim.animateTo(targetYaw, tween(340, easing = FastOutSlowInEasing)) }
            launch { pitchAnim.animateTo(targetPitch, tween(340, easing = FastOutSlowInEasing)) }
        }
    }

    fun handleArrowTap3D(arrow: ArrowPath3D) {
        if (isWon || isLost || arrow.id !in remainingIds) return
        val blocker = Arrows3DEngine.findBlocker3D(level, arrow.id, remainingIds)
        if (blocker == null) {
            hintedArrowId = null
            flashBlockerId = null
            val updated = remainingIds - arrow.id
            remainingIds = updated
            val anim = Animatable(0f)
            exitingAnims[arrow.id] = anim
            onEscapeFeedback()

            val bodyLen = (arrow.cells.size - 1).toFloat()
            val exitDist = max(level.sizeX, max(level.sizeY, level.sizeZ)).toFloat() + 3.2f
            val durationMs = ((bodyLen + exitDist) * 62f).toInt().coerceIn(500, 1150)

            val allCleared = updated.isEmpty()
            if (allCleared) onWinFeedback()

            scope.launch {
                anim.animateTo(1f, tween(durationMs, easing = slitherEasing))
                exitingAnims.remove(arrow.id)
                if (allCleared && !isWon) {
                    isWon = true
                    confettiTrigger++
                    onLevelCompleted(levelNumber, customConfig != null, mistakes == 0, elapsedSeconds)
                }
            }
        } else {
            if (arrow.id in blockedAnims) return
            mistakes++
            lives = (lives - 1).coerceAtLeast(0)
            flashBlockerId = blocker
            statusToast = strings.arrowsBlocked
            onBlockedFeedback()
            val anim = Animatable(0f)
            blockedAnims[arrow.id] = anim
            scope.launch {
                anim.animateTo(1f, tween(135, easing = FastOutSlowInEasing))
                anim.animateTo(0f, tween(210, easing = FastOutSlowInEasing))
                blockedAnims.remove(arrow.id)
                if (lives <= 0) isLost = true
            }
        }
    }

    val titleAccent = if (customConfig != null) {
        "${level.sizeX}×${level.sizeY}×${level.sizeZ}"
    } else {
        "3D #$levelNumber"
    }
    val subtitleTitle = if (strings.isRo) level.titleRo else level.titleEn
    val metrics = level.metrics

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopBackBar(
                title = strings.arrows3DTitle,
                accentTitlePart = titleAccent,
                onBack = onBack,
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        repeat(3) { i ->
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = if (i < lives) AccentRed else MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            )

            // Compact 3D metadata + color-mode strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    val info = buildString {
                        if (!subtitleTitle.isNullOrBlank()) {
                            append(subtitleTitle)
                            append(" • ")
                        }
                        append("${level.sizeX}×${level.sizeY}×${level.sizeZ}")
                        append(" • ")
                        append(strings.shape3DName(level.shape))
                        if (metrics != null) {
                            append(" • ★${metrics.difficultyStars}")
                        }
                    }
                    Text(
                        text = info,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                // Cycle Color Mode: Axis -> Layer -> Ink
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            colorMode = when (colorMode) {
                                ColorMode3D.AXIS -> ColorMode3D.LAYER
                                ColorMode3D.LAYER -> ColorMode3D.INK
                                ColorMode3D.INK -> ColorMode3D.AXIS
                            }
                        },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when (colorMode) {
                                ColorMode3D.AXIS -> strings.arrows3DColorAxis
                                ColorMode3D.LAYER -> strings.arrows3DColorLayer
                                ColorMode3D.INK -> strings.arrows3DColorInk
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Main Interactive 3D Viewport Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
            ) {
                var viewportWidth by remember { mutableFloatStateOf(1f) }
                var viewportHeight by remember { mutableFloatStateOf(1f) }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(levelKey, remainingIds, isWon, isLost, focusedLayer, zoom) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startPos = down.position
                                var totalDrag = 0f
                                var multiTouchUsed = false

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val activePointers = event.changes.filter { it.pressed }
                                    if (activePointers.isEmpty()) break

                                    if (activePointers.size >= 2) {
                                        multiTouchUsed = true
                                        val zoomChange = event.calculateZoom()
                                        val centroidSize = event.calculateCentroidSize(useCurrent = true)
                                        if (centroidSize > 1f && abs(zoomChange - 1f) > 0.002f) {
                                            zoom = (zoom * zoomChange).coerceIn(0.65f, 2.2f)
                                        }
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    } else {
                                        val pan = event.calculatePan()
                                        val stepDist = hypot(pan.x, pan.y)
                                        totalDrag += stepDist
                                        if (totalDrag > 8f) {
                                            scope.launch {
                                                yawAnim.snapTo(yawAnim.value + pan.x * 0.0115f)
                                                pitchAnim.snapTo((pitchAnim.value + pan.y * 0.0105f).coerceIn(-1.32f, 1.32f))
                                            }
                                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                                        }
                                    }
                                }

                                // Clean tap -> 3D depth-sorted hit test (picks closest arrow to camera!)
                                if (!multiTouchUsed && totalDrag < 14f) {
                                    val hit = hitTestArrow3D(
                                        tap = startPos,
                                        level = level,
                                        remainingIds = remainingIds,
                                        focusedLayer = focusedLayer,
                                        width = viewportWidth,
                                        height = viewportHeight,
                                        yaw = yawAnim.value,
                                        pitch = pitchAnim.value,
                                        zoom = zoom
                                    )
                                    if (hit != null) {
                                        handleArrowTap3D(hit)
                                    }
                                }
                            }
                        }
                ) {
                    viewportWidth = size.width
                    viewportHeight = size.height
                    val yaw = yawAnim.value
                    val pitch = pitchAnim.value

                    val maxDim = max(level.sizeX, max(level.sizeY, level.sizeZ)).toFloat()
                    val camDist = maxDim * 2.85f + 1.4f
                    val focal = min(size.width, size.height) * 0.92f * zoom * (camDist / (maxDim + 1.75f))
                    val cxScreen = size.width / 2f
                    val cyScreen = size.height / 2f

                    val proj = Camera3D(
                        halfX = level.sizeX * 0.5f,
                        halfY = level.sizeY * 0.5f,
                        halfZ = level.sizeZ * 0.5f,
                        yaw = yaw,
                        pitch = pitch,
                        camDist = camDist,
                        focal = focal,
                        cx = cxScreen,
                        cy = cyScreen
                    )

                    val prims = ArrayList<RenderPrim3D>(level.arrows.size * 14 + 24)

                    // 1. Subtle 3D bounding cage wireframe
                    val sx = level.sizeX.toFloat()
                    val sy = level.sizeY.toFloat()
                    val sz = level.sizeZ.toFloat()
                    val corners = arrayOf(
                        Point3F(0f, 0f, 0f), Point3F(sx, 0f, 0f),
                        Point3F(sx, sy, 0f), Point3F(0f, sy, 0f),
                        Point3F(0f, 0f, sz), Point3F(sx, 0f, sz),
                        Point3F(sx, sy, sz), Point3F(0f, sy, sz)
                    )
                    val boxEdges = arrayOf(
                        0 to 1, 1 to 2, 2 to 3, 3 to 0,
                        4 to 5, 5 to 6, 6 to 7, 7 to 4,
                        0 to 4, 1 to 5, 2 to 6, 3 to 7
                    )
                    for ((i0, i1) in boxEdges) {
                        val a = proj.project(corners[i0])
                        val b = proj.project(corners[i1])
                        val avgZ = (a.camZ + b.camZ) * 0.5f
                        val isFront = avgZ > 0f
                        prims.add(
                            RenderPrim3D.EdgePrim(
                                a = Offset(a.x, a.y),
                                b = Offset(b.x, b.y),
                                color = wireColor.copy(alpha = if (isFront) 0.10f else 0.18f),
                                width = if (isFront) 1.5f else 2.0f,
                                depth = avgZ - 2.5f
                            )
                        )
                    }

                    // Highlight focused Z-layer plane frame if layer slicer is active!
                    val fl = focusedLayer
                    if (fl != null && fl in 0 until level.sizeZ) {
                        val zMid = fl + 0.5f
                        val planePts = arrayOf(
                            proj.project(Point3F(0f, 0f, zMid)),
                            proj.project(Point3F(sx, 0f, zMid)),
                            proj.project(Point3F(sx, sy, zMid)),
                            proj.project(Point3F(0f, sy, zMid))
                        )
                        for (k in 0 until 4) {
                            val pA = planePts[k]
                            val pB = planePts[(k + 1) % 4]
                            prims.add(
                                RenderPrim3D.EdgePrim(
                                    a = Offset(pA.x, pA.y),
                                    b = Offset(pB.x, pB.y),
                                    color = hintBlue.copy(alpha = 0.42f),
                                    width = 3.2f,
                                    depth = (pA.camZ + pB.camZ) * 0.5f - 1.5f
                                )
                            )
                        }
                    }

                    // 2. Decompose every visible 3D arrow into depth-sorted 3D tubes & faceted 3D cones!
                    val exitDist = maxDim + 3.2f
                    val baseUnitPx = (proj.project(Point3F(level.sizeX * 0.5f + 1f, level.sizeY * 0.5f, level.sizeZ * 0.5f)).x - cxScreen)
                        .let { abs(it).coerceAtLeast(24f) }
                    val unitPx = (focal / camDist).coerceIn(22f, 130f)

                    // Fixed studio directional light in camera space
                    val lightX = -0.45f
                    val lightY = -0.65f
                    val lightZ = 0.61f

                    for (arrow in level.arrows) {
                        val exitAnim = exitingAnims[arrow.id]
                        val blockedAnim = blockedAnims[arrow.id]
                        val isVisible = arrow.id in remainingIds || exitAnim != null
                        if (!isVisible) continue

                        val isExiting = exitAnim != null
                        val isBlocked = blockedAnim != null
                        val isFlashedBlocker = flashBlockerId == arrow.id && !isExiting
                        val isHinted = hintedArrowId == arrow.id && !isExiting
                        val inFocusedLayer = fl == null || arrow.cells.any { it.z == fl }

                        val bodyLen = (arrow.cells.size - 1).toFloat()
                        val track = Arrows3DEngine.buildExtendedTrack3D(arrow, exitDist)

                        val sTail: Float
                        val sHead: Float
                        var alpha = if (inFocusedLayer || isExiting || isHinted || isFlashedBlocker) 1f else 0.14f
                        if (isExiting) {
                            val p = exitAnim.value
                            val travel = p * (bodyLen + exitDist)
                            sTail = travel
                            sHead = travel + bodyLen
                            if (p > 0.78f) alpha *= ((1f - p) / 0.22f).coerceIn(0f, 1f)
                        } else if (isBlocked) {
                            val nudge = blockedAnim.value * 0.34f
                            sTail = nudge
                            sHead = bodyLen + nudge
                        } else {
                            sTail = 0f
                            sHead = bodyLen
                        }

                        val slice = Arrows3DEngine.sliceSnakePolyline3D(track, sTail, sHead)
                        if (slice.points.size < 2) continue

                        val baseCol = when {
                            isExiting -> escapeGreen
                            isBlocked -> blockRed
                            isFlashedBlocker -> AccentAmber
                            isHinted -> hintBlue
                            else -> arrowColor3D(arrow, colorMode, inkColor)
                        }

                        // Subdivide segments into half-voxel chunks for crisp interlocking 3D occlusion!
                        val pts = slice.points
                        val headPt = pts.last()
                        val hDir = slice.headDir
                        val coneLen = 0.42f
                        val coneRadius = 0.20f
                        val tip3 = Point3F(
                            headPt.x + hDir.x * 0.18f,
                            headPt.y + hDir.y * 0.18f,
                            headPt.z + hDir.z * 0.18f
                        )
                        val shaftEnd3 = Point3F(
                            tip3.x - hDir.x * coneLen,
                            tip3.y - hDir.y * coneLen,
                            tip3.z - hDir.z * coneLen
                        )

                        // Build shaft polyline ending at cone base
                        val shaftPts = ArrayList<Point3F>(pts.size)
                        for (i in 0 until pts.size - 1) shaftPts.add(pts[i])
                        shaftPts.add(shaftEnd3)

                        for (i in 0 until shaftPts.size - 1) {
                            val pStart = shaftPts[i]
                            val pEnd = shaftPts[i + 1]
                            val segLen = sqrt(
                                (pEnd.x - pStart.x) * (pEnd.x - pStart.x) +
                                    (pEnd.y - pStart.y) * (pEnd.y - pStart.y) +
                                    (pEnd.z - pStart.z) * (pEnd.z - pStart.z)
                            )
                            val steps = max(1, (segLen * 2f).toInt().coerceAtMost(6))
                            for (s in 0 until steps) {
                                val t0 = s.toFloat() / steps
                                val t1 = (s + 1).toFloat() / steps
                                val sub0 = lerp3(pStart, pEnd, t0)
                                val sub1 = lerp3(pStart, pEnd, t1)
                                val pr0 = proj.project(sub0)
                                val pr1 = proj.project(sub1)
                                val avgCamZ = (pr0.camZ + pr1.camZ) * 0.5f
                                val avgScale = (pr0.scale + pr1.scale) * 0.5f
                                val depthShade = ((avgCamZ / (maxDim * 0.85f)) * 0.22f + 0.92f).coerceIn(0.68f, 1.12f)
                                val shaded = shadeColor(baseCol, depthShade).copy(alpha = alpha)
                                val outline = shadeColor(baseCol, depthShade * 0.55f).copy(alpha = alpha * 0.92f)
                                val highlight = Color.White.copy(alpha = alpha * 0.30f)
                                val w = (unitPx * 0.18f * avgScale).coerceIn(4.5f, 18f)

                                prims.add(
                                    RenderPrim3D.TubeSegmentPrim(
                                        a = Offset(pr0.x, pr0.y),
                                        b = Offset(pr1.x, pr1.y),
                                        baseColor = shaded,
                                        outlineColor = outline,
                                        highlightColor = highlight,
                                        width = w,
                                        depth = avgCamZ
                                    )
                                )
                            }
                        }

                        // True 3D 4-sided pyramid cone arrowhead with per-face shading!
                        val (uAxis, vAxis) = orthoBasis(hDir)
                        val baseRing = arrayOf(
                            Point3F(
                                shaftEnd3.x + (uAxis.x + vAxis.x) * coneRadius,
                                shaftEnd3.y + (uAxis.y + vAxis.y) * coneRadius,
                                shaftEnd3.z + (uAxis.z + vAxis.z) * coneRadius
                            ),
                            Point3F(
                                shaftEnd3.x + (-uAxis.x + vAxis.x) * coneRadius,
                                shaftEnd3.y + (-uAxis.y + vAxis.y) * coneRadius,
                                shaftEnd3.z + (-uAxis.z + vAxis.z) * coneRadius
                            ),
                            Point3F(
                                shaftEnd3.x + (-uAxis.x - vAxis.x) * coneRadius,
                                shaftEnd3.y + (-uAxis.y - vAxis.y) * coneRadius,
                                shaftEnd3.z + (-uAxis.z - vAxis.z) * coneRadius
                            ),
                            Point3F(
                                shaftEnd3.x + (uAxis.x - vAxis.x) * coneRadius,
                                shaftEnd3.y + (uAxis.y - vAxis.y) * coneRadius,
                                shaftEnd3.z + (uAxis.z - vAxis.z) * coneRadius
                            )
                        )
                        val tipProj = proj.project(tip3)
                        val ringProj = Array(4) { proj.project(baseRing[it]) }

                        for (f in 0 until 4) {
                            val b0 = baseRing[f]
                            val b1 = baseRing[(f + 1) % 4]
                            val pB0 = ringProj[f]
                            val pB1 = ringProj[(f + 1) % 4]
                            // Compute face normal in camera space for crisp 3D lighting
                            val cTip = proj.toCamera(tip3)
                            val c0 = proj.toCamera(b0)
                            val c1 = proj.toCamera(b1)
                            val e1 = Point3F(c0.x - cTip.x, c0.y - cTip.y, c0.z - cTip.z)
                            val e2 = Point3F(c1.x - cTip.x, c1.y - cTip.y, c1.z - cTip.z)
                            val nx = e1.y * e2.z - e1.z * e2.y
                            val ny = e1.z * e2.x - e1.x * e2.z
                            val nz = e1.x * e2.y - e1.y * e2.x
                            val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                            val dot = abs((nx / nLen) * lightX + (ny / nLen) * lightY + (nz / nLen) * lightZ)
                            val faceShade = (0.68f + 0.44f * dot).coerceIn(0.65f, 1.15f)
                            val faceDepth = (tipProj.camZ + pB0.camZ + pB1.camZ) / 3f + 0.04f

                            prims.add(
                                RenderPrim3D.ConeFacePrim(
                                    p0 = Offset(tipProj.x, tipProj.y),
                                    p1 = Offset(pB0.x, pB0.y),
                                    p2 = Offset(pB1.x, pB1.y),
                                    fillColor = shadeColor(baseCol, faceShade).copy(alpha = alpha),
                                    strokeColor = shadeColor(baseCol, 0.50f).copy(alpha = alpha * 0.7f),
                                    depth = faceDepth
                                )
                            )
                        }

                        // Hinted 3D laser escape ray!
                        if (isHinted) {
                            val rayEnd = Point3F(
                                tip3.x + hDir.x * (maxDim + 2.2f),
                                tip3.y + hDir.y * (maxDim + 2.2f),
                                tip3.z + hDir.z * (maxDim + 2.2f)
                            )
                            val rProj = proj.project(rayEnd)
                            prims.add(
                                RenderPrim3D.RayPrim(
                                    a = Offset(tipProj.x, tipProj.y),
                                    b = Offset(rProj.x, rProj.y),
                                    color = hintBlue.copy(alpha = 0.55f),
                                    width = 4.5f,
                                    depth = (tipProj.camZ + rProj.camZ) * 0.5f + 0.2f
                                )
                            )
                        }
                    }

                    // 3. Painter's Algorithm sort: back-to-front (ascending camZ)
                    prims.sortBy { it.depth }

                    for (prim in prims) {
                        when (prim) {
                            is RenderPrim3D.EdgePrim -> {
                                drawLine(
                                    color = prim.color,
                                    start = prim.a,
                                    end = prim.b,
                                    strokeWidth = prim.width,
                                    cap = StrokeCap.Round
                                )
                            }
                            is RenderPrim3D.TubeSegmentPrim -> {
                                // Outer darker rim for crisp 3D depth separation
                                drawLine(
                                    color = prim.outlineColor,
                                    start = prim.a,
                                    end = prim.b,
                                    strokeWidth = prim.width + 2.8f,
                                    cap = StrokeCap.Round
                                )
                                // Core shaded cylinder body
                                drawLine(
                                    color = prim.baseColor,
                                    start = prim.a,
                                    end = prim.b,
                                    strokeWidth = prim.width,
                                    cap = StrokeCap.Round
                                )
                                // Specular sheen highlight
                                drawLine(
                                    color = prim.highlightColor,
                                    start = Offset(prim.a.x - prim.width * 0.14f, prim.a.y - prim.width * 0.14f),
                                    end = Offset(prim.b.x - prim.width * 0.14f, prim.b.y - prim.width * 0.14f),
                                    strokeWidth = prim.width * 0.28f,
                                    cap = StrokeCap.Round
                                )
                            }
                            is RenderPrim3D.ConeFacePrim -> {
                                val path = Path().apply {
                                    moveTo(prim.p0.x, prim.p0.y)
                                    lineTo(prim.p1.x, prim.p1.y)
                                    lineTo(prim.p2.x, prim.p2.y)
                                    close()
                                }
                                drawPath(path, color = prim.fillColor)
                                drawPath(
                                    path,
                                    color = prim.strokeColor,
                                    style = Stroke(width = 1.2f, join = StrokeJoin.Round)
                                )
                            }
                            is RenderPrim3D.RayPrim -> {
                                drawLine(
                                    color = prim.color,
                                    start = prim.a,
                                    end = prim.b,
                                    strokeWidth = prim.width,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    // 4. Live 3D RGB Axis Gizmo in top-right corner!
                    val gizmoCenter = Offset(size.width - 42.dp.toPx(), 42.dp.toPx())
                    val gizmoR = 22.dp.toPx()
                    drawCircle(
                        color = wireColor.copy(alpha = 0.08f),
                        radius = gizmoR + 8.dp.toPx(),
                        center = gizmoCenter
                    )
                    val axes = listOf(
                        Triple(Point3F(1f, 0f, 0f), Color(0xFFE85D4A), "X"),
                        Triple(Point3F(0f, 1f, 0f), Color(0xFF2B6CE6), "Y"),
                        Triple(Point3F(0f, 0f, 1f), Color(0xFF1EA87A), "Z")
                    ).map { (vec, col, _) ->
                        val c = proj.rotateVec(vec)
                        Triple(c, col, c.z)
                    }.sortedBy { it.third }

                    for ((c, col, _) in axes) {
                        val end = Offset(gizmoCenter.x + c.x * gizmoR, gizmoCenter.y + c.y * gizmoR)
                        drawLine(
                            color = col,
                            start = gizmoCenter,
                            end = end,
                            strokeWidth = 3.2f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(color = col, radius = 4.2f, center = end)
                    }
                    // unused suppression for baseUnitPx if needed
                    if (baseUnitPx < 0f) Unit
                }

                // Orbit & tap guide pill at bottom of viewport
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                ) {
                    Text(
                        text = strings.arrows3DRotateHint,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                if (statusToast != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                    ) {
                        Text(
                            text = statusToast.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Camera Angle Presets + Z-Layer Slicer Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Camera snaps
                MiniChip3D(strings.arrows3DViewIso, false) { snapCamera(0.68f, 0.52f) }
                MiniChip3D(strings.arrows3DViewTop, false) { snapCamera(0.0f, 1.28f) }
                MiniChip3D(strings.arrows3DViewFront, false) { snapCamera(0.0f, 0.08f) }
                MiniChip3D(strings.arrows3DViewFlip, false) { snapCamera(yawAnim.value + PI.toFloat(), pitchAnim.value) }

                Spacer(Modifier.width(4.dp))

                // Z-layer slicer chips (All, Z1..Zn)
                MiniChip3D(strings.arrows3DLayerAll, focusedLayer == null) { focusedLayer = null }
                for (z in 0 until level.sizeZ) {
                    MiniChip3D("Z${z + 1}", focusedLayer == z) {
                        focusedLayer = if (focusedLayer == z) null else z
                    }
                }
            }

            // Bottom control bar: Progress counter, Reset, Hint
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "${level.arrows.size - remainingIds.size}/${level.arrows.size}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalIconButton(onClick = { resetLevel() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = strings.arrowsReset)
                    }
                    FilledTonalButton(
                        onClick = {
                            val free = Arrows3DEngine.freeArrows3D(level, remainingIds).firstOrNull()
                            if (free != null) {
                                hintedArrowId = free
                                focusedLayer = null
                                statusToast = strings.arrowsHintFree
                            }
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.hint, fontFamily = SerifFont)
                    }
                }
            }
        }

        ConfettiOverlay(triggerKey = confettiTrigger)

        if (isWon) {
            AlertDialog(
                onDismissRequest = {},
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(strings.arrowsWon, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                        if (mistakes == 0) {
                            Text(strings.noMistakesPerfect, style = MaterialTheme.typography.labelMedium, color = AccentGreen)
                        }
                    }
                },
                confirmButton = {
                    if (customConfig != null && onNewCustomSeed != null) {
                        Button(
                            onClick = { onNewCustomSeed(customConfig.third + 104729L) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.arrowsLabNewPuzzle, color = Color.White)
                        }
                    } else {
                        Button(
                            onClick = { onNextLevel(levelNumber + 1) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.nextLevel, color = Color.White)
                        }
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { resetLevel() }) { Text(strings.arrowsReset) }
                        TextButton(onClick = onBack) { Text(strings.levelsLabel) }
                    }
                }
            )
        }

        if (isLost) {
            AlertDialog(
                onDismissRequest = {},
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text(strings.arrowsLost, style = MaterialTheme.typography.headlineMedium) },
                confirmButton = {
                    Button(onClick = { resetLevel() }, shape = RoundedCornerShape(12.dp)) {
                        Text(strings.arrowsReset, color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onBack) { Text(strings.levelsLabel) }
                }
            )
        }
    }
}

@Composable
private fun MiniChip3D(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.5.sp
            ),
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

// --- 3D Projection, Shading & Depth-Aware Hit Testing ---

private class Camera3D(
    private val halfX: Float,
    private val halfY: Float,
    private val halfZ: Float,
    yaw: Float,
    pitch: Float,
    private val camDist: Float,
    private val focal: Float,
    private val cx: Float,
    private val cy: Float
) {
    private val cosY = cos(yaw)
    private val sinY = sin(yaw)
    private val cosP = cos(pitch)
    private val sinP = sin(pitch)

    fun rotateVec(v: Point3F): Point3F {
        val rx = v.x * cosY - v.y * sinY
        val ry = v.x * sinY + v.y * cosY
        val rz = v.z
        val camX = rx
        val camY = -(rz * cosP - ry * sinP)
        val camZ = ry * cosP + rz * sinP
        return Point3F(camX, camY, camZ)
    }

    fun toCamera(p: Point3F): Point3F =
        rotateVec(Point3F(p.x - halfX, p.y - halfY, p.z - halfZ))

    fun project(p: Point3F): Projected3D {
        val c = toCamera(p)
        val dist = (camDist - c.z).coerceAtLeast(0.45f)
        val persp = focal / dist
        val refPersp = focal / camDist
        return Projected3D(
            x = cx + c.x * persp,
            y = cy + c.y * persp,
            camZ = c.z,
            scale = (persp / refPersp).coerceIn(0.45f, 2.2f)
        )
    }
}

private fun hitTestArrow3D(
    tap: Offset,
    level: ArrowLevel3D,
    remainingIds: Set<Int>,
    focusedLayer: Int?,
    width: Float,
    height: Float,
    yaw: Float,
    pitch: Float,
    zoom: Float
): ArrowPath3D? {
    val maxDim = max(level.sizeX, max(level.sizeY, level.sizeZ)).toFloat()
    val camDist = maxDim * 2.85f + 1.4f
    val focal = min(width, height) * 0.92f * zoom * (camDist / (maxDim + 1.75f))
    val proj = Camera3D(
        halfX = level.sizeX * 0.5f,
        halfY = level.sizeY * 0.5f,
        halfZ = level.sizeZ * 0.5f,
        yaw = yaw,
        pitch = pitch,
        camDist = camDist,
        focal = focal,
        cx = width / 2f,
        cy = height / 2f
    )
    val unitPx = (focal / camDist).coerceIn(22f, 130f)
    val hitRadius = max(24f, unitPx * 0.36f)

    var bestArrow: ArrowPath3D? = null
    var bestCamZ = Float.NEGATIVE_INFINITY
    var bestDist = Float.MAX_VALUE

    for (arrow in level.arrows) {
        if (arrow.id !in remainingIds) continue
        if (focusedLayer != null && arrow.cells.none { it.z == focusedLayer }) continue

        val pts = arrow.cells.map { proj.project(Point3F(it.x + 0.5f, it.y + 0.5f, it.z + 0.5f)) }
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val (d, t) = pointToSegmentDistWithT(tap, Offset(a.x, a.y), Offset(b.x, b.y))
            if (d <= hitRadius) {
                val segCamZ = a.camZ + (b.camZ - a.camZ) * t
                // Prefer front-most arrow in 3D space (breaks ties within 0.25 voxels by closest screen distance)
                val isCloserIn3D = segCamZ > bestCamZ + 0.25f
                val isSimilarDepthCloserScreen = abs(segCamZ - bestCamZ) <= 0.25f && d < bestDist
                if (bestArrow == null || isCloserIn3D || isSimilarDepthCloserScreen) {
                    bestArrow = arrow
                    bestCamZ = segCamZ
                    bestDist = d
                }
            }
        }
    }
    return bestArrow
}

private fun pointToSegmentDistWithT(p: Offset, a: Offset, b: Offset): Pair<Float, Float> {
    val vx = b.x - a.x
    val vy = b.y - a.y
    val wx = p.x - a.x
    val wy = p.y - a.y
    val lenSq = vx * vx + vy * vy
    if (lenSq < 0.0001f) return hypot(p.x - a.x, p.y - a.y) to 0f
    val t = ((wx * vx + wy * vy) / lenSq).coerceIn(0f, 1f)
    val projX = a.x + t * vx
    val projY = a.y + t * vy
    return hypot(p.x - projX, p.y - projY) to t
}

private fun lerp3(a: Point3F, b: Point3F, t: Float): Point3F = Point3F(
    x = a.x + (b.x - a.x) * t,
    y = a.y + (b.y - a.y) * t,
    z = a.z + (b.z - a.z) * t
)

private fun orthoBasis(dir: Point3F): Pair<Point3F, Point3F> {
    val ref = if (abs(dir.z) < 0.85f) Point3F(0f, 0f, 1f) else Point3F(1f, 0f, 0f)
    // u = normalize(dir x ref)
    val ux = dir.y * ref.z - dir.z * ref.y
    val uy = dir.z * ref.x - dir.x * ref.z
    val uz = dir.x * ref.y - dir.y * ref.x
    val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(1e-5f)
    val u = Point3F(ux / uLen, uy / uLen, uz / uLen)
    // v = dir x u
    val v = Point3F(
        dir.y * u.z - dir.z * u.y,
        dir.z * u.x - dir.x * u.z,
        dir.x * u.y - dir.y * u.x
    )
    return u to v
}

private fun arrowColor3D(arrow: ArrowPath3D, mode: ColorMode3D, ink: Color): Color {
    return when (mode) {
        ColorMode3D.AXIS -> when (arrow.dir.axisIndex) {
            0 -> Color(0xFFE85D4A) // X axis: Warm Coral
            1 -> Color(0xFF2B6CE6) // Y axis: Cobalt Blue
            else -> Color(0xFF1EA87A) // Z axis: Emerald Teal
        }
        ColorMode3D.LAYER -> {
            val zPalette = listOf(
                Color(0xFF6366F1),
                Color(0xFF2B6CE6),
                Color(0xFF1EA87A),
                Color(0xFFF09D2B),
                Color(0xFFE85D4A),
                Color(0xFFEC4899)
            )
            zPalette[arrow.head.z.mod(zPalette.size)]
        }
        ColorMode3D.INK -> ink
    }
}

private fun shadeColor(c: Color, factor: Float): Color = Color(
    red = (c.red * factor).coerceIn(0f, 1f),
    green = (c.green * factor).coerceIn(0f, 1f),
    blue = (c.blue * factor).coerceIn(0f, 1f),
    alpha = c.alpha
)
