package com.sudokunoads.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sudokunoads.app.engine.Arrows3DEngine
import com.sudokunoads.app.engine.Point3F
import com.sudokunoads.app.engine.SudokuEngine
import com.sudokunoads.app.model.Arrow3DAlgorithm
import com.sudokunoads.app.model.Arrow3DCustomConfig
import com.sudokunoads.app.model.ArrowDifficulty
import com.sudokunoads.app.model.ArrowFillMode
import com.sudokunoads.app.model.ArrowLevel3D
import com.sudokunoads.app.model.ArrowPath3D
import com.sudokunoads.app.model.ArrowShape3D
import com.sudokunoads.app.model.SavedArrows3DSession
import com.sudokunoads.app.ui.components.ConfettiOverlay
import com.sudokunoads.app.ui.components.TopBackBar
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
        val drawSpecular: Boolean,
        depth: Float
    ) : RenderPrim3D(depth)

    /** Smooth curved 3D cone rendered with circular base + smoothly shaded curved lateral surface. */
    class SmoothConePrim(
        val tip: Offset,
        val ring: Array<Offset>,
        val sliceColors: Array<Color>,
        val baseColor: Color,
        val showBaseCap: Boolean,
        val rimHighlight: Color,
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
 * Interactive 3D Arrows Space screen (supports up to 36x36x36 voxel sculptures!):
 * - Slim, refined tubular shafts that leave generous visibility into deep 3D matrices.
 * - Smooth, curvy circular 3D cone pointers with continuous directional shading & rounded base caps.
 * - Adaptive LOD + screen-space frustum culling + 8x pinch zoom + 2-finger pan + Z-layer stepper.
 */
@Composable
fun Arrows3DGameScreen(
    levelNumber: Int,
    customConfig: Arrow3DCustomConfig? = null,
    savedSession: SavedArrows3DSession? = null,
    onSaveSession: (SavedArrows3DSession?) -> Unit = {},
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
    val lifecycleOwner = LocalLifecycleOwner.current

    val levelKey = remember(levelNumber, customConfig) {
        if (customConfig != null) "custom3d_$customConfig"
        else "lvl3d_$levelNumber"
    }

    var levelState by remember(levelKey) { mutableStateOf<ArrowLevel3D?>(null) }

    LaunchedEffect(levelKey) {
        levelState = withContext(Dispatchers.Default) {
            if (customConfig != null) {
                Arrows3DEngine.generateCustomLevel3D(
                    sizeX = customConfig.sizeX,
                    sizeY = customConfig.sizeY,
                    sizeZ = customConfig.sizeZ,
                    shape = customConfig.shape,
                    algorithm = customConfig.algorithm,
                    seed = customConfig.seed,
                    levelNumber = 0,
                    difficulty = customConfig.difficulty,
                    fillMode = customConfig.fillMode
                )
            } else {
                Arrows3DEngine.getLevel3D(levelNumber)
            }
        }
    }

    val level = levelState
    if (level == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Text(strings.generatingPuzzle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val allArrowIds = remember(levelKey) { level.arrows.map { it.id }.toSet() }
    val matchingSaved = remember(levelKey) {
        savedSession?.takeIf {
            it.matches(levelNumber, customConfig) &&
                it.lives > 0 &&
                it.clearedIds.size < allArrowIds.size
        }
    }

    var remainingIds by remember(levelKey) {
        mutableStateOf(
            if (matchingSaved != null) allArrowIds - matchingSaved.clearedIds else allArrowIds
        )
    }
    val exitingAnims = remember(levelKey) { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    val blockedAnims = remember(levelKey) { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    var flashBlockerId by remember(levelKey) { mutableStateOf<Int?>(null) }

    var hintedArrowId by remember(levelKey) { mutableStateOf<Int?>(null) }
    var lives by remember(levelKey) { mutableIntStateOf(matchingSaved?.lives ?: 3) }
    var mistakes by remember(levelKey) { mutableIntStateOf(matchingSaved?.mistakes ?: 0) }
    var elapsedSeconds by remember(levelKey) { mutableIntStateOf(matchingSaved?.elapsedSeconds ?: 0) }
    var isPaused by remember(levelKey) { mutableStateOf(false) }
    var isWon by remember(levelKey) { mutableStateOf(false) }
    var isLost by remember(levelKey) { mutableStateOf(false) }
    var statusToast by remember(levelKey) { mutableStateOf<String?>(null) }
    var confettiTrigger by remember(levelKey) { mutableIntStateOf(0) }

    // 3D Orbit Camera + Zoom (up to 8x!) + 2-finger screen Pan
    val yawAnim = remember(levelKey) { Animatable(0.68f) }
    val pitchAnim = remember(levelKey) { Animatable(0.52f) }
    var zoom by remember(levelKey) { mutableFloatStateOf(1f) }
    var panOffset by remember(levelKey) { mutableStateOf(Offset.Zero) }
    var focusedLayer by remember(levelKey) { mutableStateOf<Int?>(null) }
    var colorMode by remember(levelKey) { mutableStateOf(ColorMode3D.AXIS) }

    // Precompute extended tracks once per level to avoid per-frame allocations!
    val maxDimFloat = remember(levelKey) { max(level.sizeX, max(level.sizeY, level.sizeZ)).toFloat() }
    val exitDistConst = remember(levelKey) { maxDimFloat + 3.2f }
    val cachedTracks = remember(levelKey) {
        level.arrows.associate { it.id to Arrows3DEngine.buildExtendedTrack3D(it, exitDistConst) }
    }

    val inkColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
    val wireColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f)
    val escapeGreen = AccentGreen
    val blockRed = AccentRed
    val hintBlue = MaterialTheme.colorScheme.primary
    val slitherEasing = remember { CubicBezierEasing(0.32f, 0.0f, 0.62f, 1.0f) }

    fun persistProgress(
        rem: Set<Int> = remainingIds,
        curLives: Int = lives,
        curMistakes: Int = mistakes,
        curElapsed: Int = elapsedSeconds,
        force: Boolean = false
    ) {
        if (isWon || isLost || rem.isEmpty() || curLives <= 0) {
            onSaveSession(null)
            return
        }
        val cleared = allArrowIds - rem
        if (!force && cleared.isEmpty() && curMistakes == 0 && curElapsed < 3) return
        onSaveSession(
            SavedArrows3DSession(
                levelNumber = levelNumber,
                isCustom = customConfig != null,
                sizeX = level.sizeX,
                sizeY = level.sizeY,
                sizeZ = level.sizeZ,
                shape = level.shape,
                algorithm = level.algorithm,
                seed = customConfig?.seed ?: 0L,
                clearedIds = cleared,
                totalArrows = allArrowIds.size,
                lives = curLives,
                mistakes = curMistakes,
                elapsedSeconds = curElapsed,
                difficulty = customConfig?.difficulty ?: ArrowDifficulty.MEDIUM,
                fillMode = customConfig?.fillMode ?: ArrowFillMode.SOLID
            )
        )
    }

    // Auto-pause & save when app goes to background, and save on leaving the screen!
    DisposableEffect(lifecycleOwner, levelKey) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && !isWon && !isLost) {
                isPaused = true
                persistProgress(force = remainingIds.size < allArrowIds.size || mistakes > 0 || elapsedSeconds >= 3)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!isWon && !isLost && remainingIds.isNotEmpty() && lives > 0) {
                persistProgress()
            }
        }
    }

    LaunchedEffect(levelKey, isPaused, isWon, isLost) {
        while (!isPaused && !isWon && !isLost) {
            delay(1000L)
            elapsedSeconds++
            if (elapsedSeconds % 5 == 0) {
                persistProgress(curElapsed = elapsedSeconds)
            }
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
        remainingIds = allArrowIds
        exitingAnims.clear()
        blockedAnims.clear()
        flashBlockerId = null
        hintedArrowId = null
        lives = 3
        mistakes = 0
        elapsedSeconds = 0
        isPaused = false
        isWon = false
        isLost = false
        statusToast = null
        focusedLayer = null
        zoom = 1f
        panOffset = Offset.Zero
        onSaveSession(null)
        scope.launch {
            launch { yawAnim.animateTo(0.68f, tween(320, easing = FastOutSlowInEasing)) }
            launch { pitchAnim.animateTo(0.52f, tween(320, easing = FastOutSlowInEasing)) }
        }
    }

    fun snapCamera(targetYaw: Float, targetPitch: Float) {
        panOffset = Offset.Zero
        scope.launch {
            launch { yawAnim.animateTo(targetYaw, tween(340, easing = FastOutSlowInEasing)) }
            launch { pitchAnim.animateTo(targetPitch, tween(340, easing = FastOutSlowInEasing)) }
        }
    }

    fun handleArrowTap3D(arrow: ArrowPath3D) {
        if (isPaused || isWon || isLost || arrow.id !in remainingIds) return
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
            val durationMs = ((bodyLen + exitDistConst) * 46f).toInt().coerceIn(480, 1100)

            val allCleared = updated.isEmpty()
            if (allCleared) {
                onSaveSession(null)
                onWinFeedback()
            } else {
                persistProgress(rem = updated, force = true)
            }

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
            val newMistakes = mistakes + 1
            val newLives = (lives - 1).coerceAtLeast(0)
            mistakes = newMistakes
            lives = newLives
            flashBlockerId = blocker
            statusToast = strings.arrowsBlocked
            onBlockedFeedback()
            if (newLives <= 0) {
                onSaveSession(null)
            } else {
                persistProgress(curLives = newLives, curMistakes = newMistakes, force = true)
            }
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
                onBack = {
                    persistProgress()
                    onBack()
                },
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        Text(
                            text = SudokuEngine.formatTime(elapsedSeconds),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = SerifFont,
                                fontSize = 13.5.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), CircleShape)
                                .clickable {
                                    if (!isWon && !isLost) {
                                        val next = !isPaused
                                        isPaused = next
                                        if (next) persistProgress(force = true)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = strings.paused,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            repeat(3) { i ->
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = if (i < lives) AccentRed else MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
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
                        .pointerInput(levelKey, remainingIds, isWon, isLost, focusedLayer, zoom, panOffset) {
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
                                        val panDelta = event.calculatePan()
                                        val centroidSize = event.calculateCentroidSize(useCurrent = true)
                                        if (centroidSize > 1f && abs(zoomChange - 1f) > 0.002f) {
                                            zoom = (zoom * zoomChange).coerceIn(0.6f, 8.0f)
                                        }
                                        if (zoom > 1.08f) {
                                            panOffset += panDelta
                                        } else {
                                            panOffset = Offset.Zero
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
                                        zoom = zoom,
                                        panOffset = panOffset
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

                    val camDist = maxDimFloat * 2.85f + 1.4f
                    val focal = min(size.width, size.height) * 0.92f * zoom * (camDist / (maxDimFloat + 1.75f))
                    val cxScreen = size.width / 2f + panOffset.x
                    val cyScreen = size.height / 2f + panOffset.y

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

                    val visibleCount = remainingIds.size + exitingAnims.size
                    val highDetail = visibleCount <= 90
                    val medDetail = visibleCount <= 300
                    // Smooth circular cone slices (curvy cone silhouette!)
                    val coneSides = when {
                        highDetail -> 10
                        medDetail -> 7
                        else -> 5
                    }

                    val prims = ArrayList<RenderPrim3D>(min(visibleCount * 10 + 24, 14000))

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
                                width = if (isFront) 1.3f else 1.8f,
                                depth = avgZ - 2.5f
                            )
                        )
                    }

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
                                    width = 2.8f,
                                    depth = (pA.camZ + pB.camZ) * 0.5f - 1.5f
                                )
                            )
                        }
                    }

                    // 2. Slimmer tubular 3D arrows + smooth curvy circular cone pointers!
                    val unitPx = (focal / camDist).coerceIn(5.5f, 120f)
                    val lightX = -0.45f
                    val lightY = -0.65f
                    val lightZ = 0.61f
                    val cullPad = 56f

                    // Precompute unit circle cosines/sines for curvy cone ring
                    val ringCos = FloatArray(coneSides) { i -> cos((2.0 * PI * i) / coneSides).toFloat() }
                    val ringSin = FloatArray(coneSides) { i -> sin((2.0 * PI * i) / coneSides).toFloat() }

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

                        // On giant 3D boards with an active Z-slice, hide distant ghosted arrows completely for crispness & speed
                        if (fl != null && !inFocusedLayer && !isExiting && !isHinted && !isFlashedBlocker && visibleCount > 240) {
                            continue
                        }

                        val bodyLen = (arrow.cells.size - 1).toFloat()
                        val track = cachedTracks[arrow.id] ?: continue

                        val sTail: Float
                        val sHead: Float
                        var alpha = if (inFocusedLayer || isExiting || isHinted || isFlashedBlocker) 1f else 0.13f
                        if (isExiting) {
                            val p = exitAnim.value
                            val travel = p * (bodyLen + exitDistConst)
                            sTail = travel
                            sHead = travel + bodyLen
                            if (p > 0.78f) alpha *= ((1f - p) / 0.22f).coerceIn(0f, 1f)
                        } else if (isBlocked) {
                            val nudge = blockedAnim.value * 0.32f
                            sTail = nudge
                            sHead = bodyLen + nudge
                        } else {
                            sTail = 0f
                            sHead = bodyLen
                        }

                        val slice = if (!isExiting && !isBlocked) {
                            // Zero-allocation fast path for resting arrows!
                            null
                        } else {
                            Arrows3DEngine.sliceSnakePolyline3D(track, sTail, sHead)
                        }

                        val pts: List<Point3F> = slice?.points ?: track.subList(0, arrow.cells.size)
                        if (pts.size < 2) continue
                        val hDir: Point3F = slice?.headDir ?: Point3F(arrow.dir.dx.toFloat(), arrow.dir.dy.toFloat(), arrow.dir.dz.toFloat())

                        val baseCol = when {
                            isExiting -> escapeGreen
                            isBlocked -> blockRed
                            isFlashedBlocker -> AccentAmber
                            isHinted -> hintBlue
                            else -> arrowColor3D(arrow, colorMode, inkColor)
                        }

                        // Slimmer, sleeker arrow volume & curvy cone dimensions!
                        val headPt = pts.last()
                        val coneLen = 0.34f
                        val coneRadius = 0.128f
                        val tip3 = Point3F(
                            headPt.x + hDir.x * 0.14f,
                            headPt.y + hDir.y * 0.14f,
                            headPt.z + hDir.z * 0.14f
                        )
                        val shaftEnd3 = Point3F(
                            tip3.x - hDir.x * coneLen,
                            tip3.y - hDir.y * coneLen,
                            tip3.z - hDir.z * coneLen
                        )

                        // Shaft segments (slim 0.095f radius -> airy, refined 3D volume!)
                        val segCount = pts.size - 1
                        val subSteps = if (highDetail) 2 else 1
                        for (i in 0 until segCount) {
                            val pStart = pts[i]
                            val pEnd = if (i == segCount - 1) shaftEnd3 else pts[i + 1]
                            for (s in 0 until subSteps) {
                                val sub0 = if (subSteps == 1) pStart else lerp3(pStart, pEnd, s.toFloat() / subSteps)
                                val sub1 = if (subSteps == 1) pEnd else lerp3(pStart, pEnd, (s + 1).toFloat() / subSteps)
                                val pr0 = proj.project(sub0)
                                val pr1 = proj.project(sub1)

                                // Frustum cull off-screen segments when zoomed into giant 36x36x36 boards
                                if ((pr0.x < -cullPad && pr1.x < -cullPad) ||
                                    (pr0.x > size.width + cullPad && pr1.x > size.width + cullPad) ||
                                    (pr0.y < -cullPad && pr1.y < -cullPad) ||
                                    (pr0.y > size.height + cullPad && pr1.y > size.height + cullPad)
                                ) continue

                                val avgCamZ = (pr0.camZ + pr1.camZ) * 0.5f
                                val avgScale = (pr0.scale + pr1.scale) * 0.5f
                                val depthShade = ((avgCamZ / (maxDimFloat * 0.85f)) * 0.22f + 0.94f).coerceIn(0.68f, 1.12f)
                                val shaded = shadeColor(baseCol, depthShade).copy(alpha = alpha)
                                val outline = shadeColor(baseCol, depthShade * 0.58f).copy(alpha = alpha * 0.85f)
                                val highlight = Color.White.copy(alpha = alpha * 0.34f)
                                // Slimmer volume: 0.095f of unit voxel instead of chunky 0.18f!
                                val w = (unitPx * 0.095f * avgScale).coerceIn(2.0f, 10.5f)

                                prims.add(
                                    RenderPrim3D.TubeSegmentPrim(
                                        a = Offset(pr0.x, pr0.y),
                                        b = Offset(pr1.x, pr1.y),
                                        baseColor = shaded,
                                        outlineColor = outline,
                                        highlightColor = highlight,
                                        width = w,
                                        drawSpecular = medDetail,
                                        depth = avgCamZ
                                    )
                                )
                            }
                        }

                        // Smooth Curvy Circular 3D Cone Pointer!
                        val tipProj = proj.project(tip3)
                        if (tipProj.x >= -cullPad && tipProj.x <= size.width + cullPad &&
                            tipProj.y >= -cullPad && tipProj.y <= size.height + cullPad
                        ) {
                            val (uAxis, vAxis) = orthoBasis(hDir)
                            val ringOffsets = Array(coneSides) { k ->
                                val rc = ringCos[k] * coneRadius
                                val rs = ringSin[k] * coneRadius
                                val bp = Point3F(
                                    shaftEnd3.x + uAxis.x * rc + vAxis.x * rs,
                                    shaftEnd3.y + uAxis.y * rc + vAxis.y * rs,
                                    shaftEnd3.z + uAxis.z * rc + vAxis.z * rs
                                )
                                val p = proj.project(bp)
                                Offset(p.x, p.y)
                            }
                            val baseCenterProj = proj.project(shaftEnd3)
                            val camDir = proj.rotateVec(hDir)
                            // Show rounded elliptical base cap if cone is pointing away from camera
                            val showBase = camDir.z < 0.08f
                            val sliceCols = Array(coneSides) { k ->
                                val midAngle = (2.0 * PI * (k + 0.5)) / coneSides
                                val ca = cos(midAngle).toFloat()
                                val sa = sin(midAngle).toFloat()
                                // Smooth circular normal pointing outward + slightly toward tip
                                val wn = Point3F(
                                    uAxis.x * ca + vAxis.x * sa + hDir.x * 0.36f,
                                    uAxis.y * ca + vAxis.y * sa + hDir.y * 0.36f,
                                    uAxis.z * ca + vAxis.z * sa + hDir.z * 0.36f
                                )
                                val cn = proj.rotateVec(wn)
                                val nLen = sqrt(cn.x * cn.x + cn.y * cn.y + cn.z * cn.z).coerceAtLeast(1e-5f)
                                val dot = ((cn.x / nLen) * lightX + (cn.y / nLen) * lightY + (cn.z / nLen) * lightZ)
                                val lit = (0.82f + 0.32f * dot).coerceIn(0.58f, 1.18f)
                                shadeColor(baseCol, lit).copy(alpha = alpha)
                            }
                            val depthCone = (tipProj.camZ + baseCenterProj.camZ) * 0.5f + 0.05f
                            prims.add(
                                RenderPrim3D.SmoothConePrim(
                                    tip = Offset(tipProj.x, tipProj.y),
                                    ring = ringOffsets,
                                    sliceColors = sliceCols,
                                    baseColor = shadeColor(baseCol, 0.62f).copy(alpha = alpha),
                                    showBaseCap = showBase,
                                    rimHighlight = shadeColor(baseCol, 0.52f).copy(alpha = alpha * 0.55f),
                                    depth = depthCone
                                )
                            )
                        }

                        if (isHinted) {
                            val rayEnd = Point3F(
                                tip3.x + hDir.x * (maxDimFloat + 2.2f),
                                tip3.y + hDir.y * (maxDimFloat + 2.2f),
                                tip3.z + hDir.z * (maxDimFloat + 2.2f)
                            )
                            val rProj = proj.project(rayEnd)
                            prims.add(
                                RenderPrim3D.RayPrim(
                                    a = Offset(tipProj.x, tipProj.y),
                                    b = Offset(rProj.x, rProj.y),
                                    color = hintBlue.copy(alpha = 0.55f),
                                    width = 4.0f,
                                    depth = (tipProj.camZ + rProj.camZ) * 0.5f + 0.2f
                                )
                            )
                        }
                    }

                    // 3. Painter's Algorithm sort back-to-front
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
                                drawLine(
                                    color = prim.outlineColor,
                                    start = prim.a,
                                    end = prim.b,
                                    strokeWidth = prim.width + 1.5f,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = prim.baseColor,
                                    start = prim.a,
                                    end = prim.b,
                                    strokeWidth = prim.width,
                                    cap = StrokeCap.Round
                                )
                                if (prim.drawSpecular && prim.width >= 3.5f) {
                                    drawLine(
                                        color = prim.highlightColor,
                                        start = Offset(prim.a.x - prim.width * 0.14f, prim.a.y - prim.width * 0.14f),
                                        end = Offset(prim.b.x - prim.width * 0.14f, prim.b.y - prim.width * 0.14f),
                                        strokeWidth = prim.width * 0.26f,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                            is RenderPrim3D.SmoothConePrim -> {
                                val ring = prim.ring
                                val nSides = ring.size
                                // Draw smooth curved lateral cone slices with seamless fill (no harsh facet borders!)
                                for (k in 0 until nSides) {
                                    val p1 = ring[k]
                                    val p2 = ring[(k + 1) % nSides]
                                    val tri = Path().apply {
                                        moveTo(prim.tip.x, prim.tip.y)
                                        lineTo(p1.x, p1.y)
                                        lineTo(p2.x, p2.y)
                                        close()
                                    }
                                    drawPath(tri, color = prim.sliceColors[k])
                                }
                                // Draw smooth rounded circular base ellipse when cone points away
                                if (prim.showBaseCap) {
                                    val basePath = Path().apply {
                                        moveTo(ring[0].x, ring[0].y)
                                        for (k in 1 until nSides) lineTo(ring[k].x, ring[k].y)
                                        close()
                                    }
                                    drawPath(basePath, color = prim.baseColor)
                                    drawPath(basePath, color = prim.rimHighlight, style = Stroke(width = 0.9f, join = StrokeJoin.Round))
                                }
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

                    // 4. Live 3D RGB Axis Gizmo in top-right corner
                    val gizmoCenter = Offset(size.width - 42.dp.toPx(), 42.dp.toPx())
                    val gizmoR = 22.dp.toPx()
                    drawCircle(
                        color = wireColor.copy(alpha = 0.08f),
                        radius = gizmoR + 8.dp.toPx(),
                        center = gizmoCenter
                    )
                    val axes = listOf(
                        Pair(Point3F(1f, 0f, 0f), Color(0xFFE85D4A)),
                        Pair(Point3F(0f, 1f, 0f), Color(0xFF2B6CE6)),
                        Pair(Point3F(0f, 0f, 1f), Color(0xFF1EA87A))
                    ).map { (vec, col) ->
                        val c = proj.rotateVec(vec)
                        Triple(c, col, c.z)
                    }.sortedBy { it.third }

                    for ((c, col, _) in axes) {
                        val end = Offset(gizmoCenter.x + c.x * gizmoR, gizmoCenter.y + c.y * gizmoR)
                        drawLine(
                            color = col,
                            start = gizmoCenter,
                            end = end,
                            strokeWidth = 3.0f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(color = col, radius = 3.8f, center = end)
                    }
                }

                // Reset Zoom pill when zoomed in
                if (zoom > 1.15f) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 12.dp, bottom = 36.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                zoom = 1f
                                panOffset = Offset.Zero
                            },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomOutMap, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Text("${"%.1f".format(zoom)}×", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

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

                if (isPaused && !isWon && !isLost) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .clickable { isPaused = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.PauseCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                                modifier = Modifier.size(62.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = strings.paused,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }

            // Camera Angle Presets + Z-Layer Slicer (direct chips up to 10 layers, stepper up to 36 layers!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniChip3D(strings.arrows3DViewIso, false) { if (!isPaused) snapCamera(0.68f, 0.52f) }
                MiniChip3D(strings.arrows3DViewTop, false) { if (!isPaused) snapCamera(0.0f, 1.28f) }
                MiniChip3D(strings.arrows3DViewFront, false) { if (!isPaused) snapCamera(0.0f, 0.08f) }
                MiniChip3D(strings.arrows3DViewFlip, false) { if (!isPaused) snapCamera(yawAnim.value + PI.toFloat(), pitchAnim.value) }

                Spacer(Modifier.width(4.dp))

                MiniChip3D(strings.arrows3DLayerAll, focusedLayer == null) { if (!isPaused) focusedLayer = null }
                if (level.sizeZ <= 10) {
                    for (z in 0 until level.sizeZ) {
                        MiniChip3D("Z${z + 1}", focusedLayer == z) {
                            if (!isPaused) focusedLayer = if (focusedLayer == z) null else z
                        }
                    }
                } else {
                    MiniChip3D("−", false) {
                        if (!isPaused) {
                            focusedLayer = when (val cur = focusedLayer) {
                                null -> level.sizeZ / 2
                                else -> (cur - 1).coerceAtLeast(0)
                            }
                        }
                    }
                    MiniChip3D(
                        label = if (focusedLayer == null) "Z 1..${level.sizeZ}" else "Z${focusedLayer!! + 1}/${level.sizeZ}",
                        selected = focusedLayer != null
                    ) {
                        if (!isPaused) focusedLayer = if (focusedLayer == null) level.sizeZ / 2 else null
                    }
                    MiniChip3D("+", false) {
                        if (!isPaused) {
                            focusedLayer = when (val cur = focusedLayer) {
                                null -> level.sizeZ / 2
                                else -> (cur + 1).coerceAtMost(level.sizeZ - 1)
                            }
                        }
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
                    FilledTonalIconButton(
                        onClick = { resetLevel() },
                        enabled = !isPaused
                    ) {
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
                        enabled = !isPaused,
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

        // Pause dialog (matches Sudoku!)
        if (isPaused && !isWon && !isLost) {
            AlertDialog(
                onDismissRequest = { isPaused = false },
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text(strings.paused, style = MaterialTheme.typography.headlineMedium) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${level.sizeX}×${level.sizeY}×${level.sizeZ} ${strings.shape3DName(level.shape)} • ${SudokuEngine.formatTime(elapsedSeconds)}")
                        Text("${strings.arrowsClearedLabel}: ${level.arrows.size - remainingIds.size}/${level.arrows.size} • ${strings.mistakes}: $mistakes")
                    }
                },
                confirmButton = {
                    Button(onClick = { isPaused = false }, shape = RoundedCornerShape(12.dp)) {
                        Text(strings.resume, color = Color.White)
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { resetLevel() }) { Text(strings.restart) }
                        TextButton(onClick = {
                            persistProgress(force = true)
                            onBack()
                        }) { Text(strings.exit) }
                    }
                }
            )
        }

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
                            onClick = { onNewCustomSeed(customConfig.seed + 104729L) },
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
            scale = (persp / refPersp).coerceIn(0.45f, 2.4f)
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
    zoom: Float,
    panOffset: Offset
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
        cx = width / 2f + panOffset.x,
        cy = height / 2f + panOffset.y
    )
    val unitPx = (focal / camDist).coerceIn(6f, 120f)
    val hitRadius = max(20f, unitPx * 0.30f)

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
    val ux = dir.y * ref.z - dir.z * ref.y
    val uy = dir.z * ref.x - dir.x * ref.z
    val uz = dir.x * ref.y - dir.y * ref.x
    val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(1e-5f)
    val u = Point3F(ux / uLen, uy / uLen, uz / uLen)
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
