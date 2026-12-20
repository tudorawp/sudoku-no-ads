package com.sudokunoads.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudokunoads.app.engine.ArrowsEngine
import com.sudokunoads.app.model.ArrowLevel
import com.sudokunoads.app.model.ArrowPath
import com.sudokunoads.app.model.ArrowsStats
import com.sudokunoads.app.ui.components.ArrowsCardIllustration
import com.sudokunoads.app.ui.components.ConfettiOverlay
import com.sudokunoads.app.ui.components.SoftCard
import com.sudokunoads.app.ui.components.TopBackBar
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** Standalone hub tab for the algorithmic Arrows GO! puzzle game (NO events!). */
@Composable
fun ArrowsHubScreen(
    stats: ArrowsStats,
    onPlayLevel: (Int) -> Unit
) {
    val strings = LocalStrings.current
    val nextLevel = remember(stats) { stats.maxLevelUnlocked.coerceAtLeast(1) }
    val displayCount = remember(stats) { maxOf(36, nextLevel + 12) }
    val levelList = remember(displayCount) { (1..displayCount).toList() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = strings.arrowsGo,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = strings.arrowsGuide,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
        )

        // Hero continue card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x1E7B4300))
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.horizontalGradient(listOf(ArrowsCardTop, ArrowsCardBottom)))
                .clickable { onPlayLevel(nextLevel) }
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.levelPrefix} $nextLevel",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${strings.levelsDone}: ${stats.levelsCompleted}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFFF5E6)
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x904E3B25)
                    ) {
                        Text(
                            text = strings.play,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 7.dp)
                        )
                    }
                }
                ArrowsCardIllustration(modifier = Modifier.size(96.dp))
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = strings.levelsLabel,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(levelList) { num ->
                val done = num in stats.completedLevelNumbers
                val isCurrent = num == nextLevel && !done
                SoftCard(
                    cornerRadius = 16.dp,
                    elevation = 3.dp,
                    containerColor = when {
                        isCurrent -> MaterialTheme.colorScheme.primary
                        done -> AccentGreen.copy(alpha = 0.14f)
                        else -> MaterialTheme.colorScheme.surface
                    },
                    onClick = { onPlayLevel(num) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.05f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = num.toString(),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 19.sp
                                ),
                                color = when {
                                    isCurrent -> Color.White
                                    done -> AccentGreen
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (done) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = AccentGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Minimalist Arrows GO! gameplay screen modeled directly after Screenshot 11! */
@Composable
fun ArrowsGameScreen(
    levelNumber: Int,
    onBack: () -> Unit,
    onNextLevel: (Int) -> Unit,
    onLevelCompleted: (levelNum: Int, perfect: Boolean, elapsedSeconds: Int) -> Unit,
    onEscapeFeedback: () -> Unit,
    onBlockedFeedback: () -> Unit,
    onWinFeedback: () -> Unit
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()

    val level: ArrowLevel = remember(levelNumber) { ArrowsEngine.getLevel(levelNumber) }
    var remainingIds by remember(levelNumber) { mutableStateOf(level.arrows.map { it.id }.toSet()) }
    var exitingArrow by remember(levelNumber) { mutableStateOf<Int?>(null) }
    val exitProgress = remember(levelNumber) { Animatable(0f) }

    var blockedArrow by remember(levelNumber) { mutableStateOf<Int?>(null) }
    val bounceProgress = remember(levelNumber) { Animatable(0f) }

    var hintedArrowId by remember(levelNumber) { mutableStateOf<Int?>(null) }
    var lives by remember(levelNumber) { mutableIntStateOf(3) }
    var mistakes by remember(levelNumber) { mutableIntStateOf(0) }
    var elapsedSeconds by remember(levelNumber) { mutableIntStateOf(0) }
    var isWon by remember(levelNumber) { mutableStateOf(false) }
    var isLost by remember(levelNumber) { mutableStateOf(false) }
    var statusToast by remember(levelNumber) { mutableStateOf<String?>(null) }
    var confettiTrigger by remember(levelNumber) { mutableIntStateOf(0) }

    // Zoom & pan for larger levels (levels 1..6 fit naturally at 1f)
    var scale by remember(levelNumber) { mutableFloatStateOf(1f) }
    var pan by remember(levelNumber) { mutableStateOf(Offset.Zero) }

    val strokeColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f)
    val escapeGreen = AccentGreen
    val blockRed = AccentRed
    val hintBlue = MaterialTheme.colorScheme.primary

    // Elapsed timer
    LaunchedEffect(levelNumber, isWon, isLost) {
        while (!isWon && !isLost) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    // Clear status toast gently
    LaunchedEffect(statusToast) {
        if (statusToast != null) {
            delay(1800L)
            statusToast = null
        }
    }

    fun resetLevel() {
        remainingIds = level.arrows.map { it.id }.toSet()
        exitingArrow = null
        blockedArrow = null
        hintedArrowId = null
        lives = 3
        mistakes = 0
        elapsedSeconds = 0
        isWon = false
        isLost = false
        statusToast = null
        scale = 1f
        pan = Offset.Zero
    }

    fun handleArrowTap(arrow: ArrowPath) {
        if (isWon || isLost || exitingArrow != null) return
        val blocker = ArrowsEngine.findBlocker(level, arrow.id, remainingIds)
        if (blocker == null) {
            hintedArrowId = null
            exitingArrow = arrow.id
            onEscapeFeedback()
            scope.launch {
                exitProgress.snapTo(0f)
                exitProgress.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
                val updated = remainingIds - arrow.id
                remainingIds = updated
                exitingArrow = null
                if (updated.isEmpty()) {
                    isWon = true
                    confettiTrigger++
                    onWinFeedback()
                    onLevelCompleted(levelNumber, mistakes == 0, elapsedSeconds)
                }
            }
        } else {
            blockedArrow = arrow.id
            mistakes++
            lives = (lives - 1).coerceAtLeast(0)
            statusToast = strings.arrowsBlocked
            onBlockedFeedback()
            scope.launch {
                bounceProgress.snapTo(0f)
                bounceProgress.animateTo(1f, tween(130))
                bounceProgress.animateTo(0f, tween(220))
                delay(180)
                blockedArrow = null
                if (lives <= 0) isLost = true
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimalist header matching screenshot 11: "<- Level 4" (4 in bold blue!)
            TopBackBar(
                title = strings.levelPrefix,
                accentTitlePart = levelNumber.toString(),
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

            // Center Arrow Maze Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(levelNumber, remainingIds, exitingArrow, isWon, isLost) {
                        detectTransformGestures { _, gesturePan, gestureZoom, _ ->
                            if (level.cols >= 7 || scale > 1.02f) {
                                val newScale = (scale * gestureZoom).coerceIn(1f, 2.5f)
                                scale = newScale
                                pan = if (newScale <= 1.01f) Offset.Zero else pan + gesturePan
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp, vertical = 20.dp)
                        .pointerInput(levelNumber, remainingIds, exitingArrow, isWon, isLost, scale, pan) {
                            detectTapGestures { tapOffset ->
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                val cell = min(w / (level.cols + 0.8f), h / (level.rows + 0.8f)) * scale
                                val originX = (w - level.cols * cell) / 2f + pan.x
                                val originY = (h - level.rows * cell) / 2f + pan.y

                                val hit = findTappedArrow(
                                    tap = tapOffset,
                                    level = level,
                                    remainingIds = remainingIds,
                                    cell = cell,
                                    originX = originX,
                                    originY = originY
                                )
                                if (hit != null) handleArrowTap(hit)
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val cell = min(w / (level.cols + 0.8f), h / (level.rows + 0.8f)) * scale
                    val originX = (w - level.cols * cell) / 2f + pan.x
                    val originY = (h - level.rows * cell) / 2f + pan.y
                    val strokeW = (cell * 0.14f).coerceIn(4.5f, 13f)
                    val headLen = (cell * 0.34f).coerceIn(11f, 28f)
                    val headHalfW = (cell * 0.22f).coerceIn(7f, 19f)

                    // Subtle grid dots so player can read alignments easily on large grids
                    if (level.cols >= 7) {
                        for (ry in 0 until level.rows) {
                            for (rx in 0 until level.cols) {
                                drawCircle(
                                    color = strokeColor.copy(alpha = 0.08f),
                                    radius = strokeW * 0.22f,
                                    center = Offset(originX + (rx + 0.5f) * cell, originY + (ry + 0.5f) * cell)
                                )
                            }
                        }
                    }

                    for (arrow in level.arrows) {
                        if (arrow.id !in remainingIds) continue
                        val isExiting = exitingArrow == arrow.id
                        val isBlocked = blockedArrow == arrow.id
                        val isHinted = hintedArrowId == arrow.id

                        val shiftDist = when {
                            isExiting -> exitProgress.value * (maxOf(w, h) * 0.85f)
                            isBlocked -> bounceProgress.value * cell * 0.36f
                            else -> 0f
                        }
                        val shiftX = arrow.dir.dx * shiftDist
                        val shiftY = arrow.dir.dy * shiftDist
                        val alpha = if (isExiting) (1f - exitProgress.value * 0.85f).coerceIn(0f, 1f) else 1f

                        val color = when {
                            isExiting -> escapeGreen.copy(alpha = alpha)
                            isBlocked -> blockRed
                            isHinted -> hintBlue
                            else -> strokeColor
                        }

                        // Build polyline coordinates with subtle margin so tip sits nicely inside cell
                        val pts = arrow.cells.map { p ->
                            Offset(
                                x = originX + (p.x + 0.5f) * cell + shiftX,
                                y = originY + (p.y + 0.5f) * cell + shiftY
                            )
                        }
                        val path = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            for (i in 1 until pts.size - 1) {
                                lineTo(pts[i].x, pts[i].y)
                            }
                            val tip = pts.last()
                            val shaftEnd = Offset(
                                tip.x - arrow.dir.dx * headLen * 0.45f,
                                tip.y - arrow.dir.dy * headLen * 0.45f
                            )
                            lineTo(shaftEnd.x, shaftEnd.y)
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = strokeW,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        // Sharp triangular arrowhead matching screenshot 11!
                        val tip = Offset(
                            pts.last().x + arrow.dir.dx * headLen * 0.25f,
                            pts.last().y + arrow.dir.dy * headLen * 0.25f
                        )
                        val dx = arrow.dir.dx.toFloat()
                        val dy = arrow.dir.dy.toFloat()
                        val headPath = Path().apply {
                            moveTo(tip.x, tip.y)
                            lineTo(
                                tip.x - dx * headLen - dy * headHalfW,
                                tip.y - dy * headLen + dx * headHalfW
                            )
                            lineTo(
                                tip.x - dx * headLen + dy * headHalfW,
                                tip.y - dy * headLen - dx * headHalfW
                            )
                            close()
                        }
                        drawPath(path = headPath, color = color)

                        // Gentle exit ray dashed guide when hinted!
                        if (isHinted) {
                            drawLine(
                                color = hintBlue.copy(alpha = 0.28f),
                                start = tip,
                                end = Offset(
                                    tip.x + dx * maxOf(w, h),
                                    tip.y + dy * maxOf(w, h)
                                ),
                                strokeWidth = strokeW * 0.4f
                            )
                        }
                    }
                }

                // Subtle feedback toast pill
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

            // Minimal bottom control bar: remaining count, Reset, Hint
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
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
                            val free = ArrowsEngine.freeArrows(level, remainingIds).firstOrNull()
                            if (free != null) {
                                hintedArrowId = free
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
                    Button(onClick = { onNextLevel(levelNumber + 1) }, shape = RoundedCornerShape(12.dp)) {
                        Text(strings.nextLevel, color = Color.White)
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

private fun findTappedArrow(
    tap: Offset,
    level: ArrowLevel,
    remainingIds: Set<Int>,
    cell: Float,
    originX: Float,
    originY: Float
): ArrowPath? {
    val maxDist = cell * 0.48f
    var bestArrow: ArrowPath? = null
    var bestDist = Float.MAX_VALUE
    for (arrow in level.arrows) {
        if (arrow.id !in remainingIds) continue
        val pts = arrow.cells.map { Offset(originX + (it.x + 0.5f) * cell, originY + (it.y + 0.5f) * cell) }
        for (i in 0 until pts.size - 1) {
            val d = pointToSegmentDistance(tap, pts[i], pts[i + 1])
            if (d < bestDist && d <= maxDist) {
                bestDist = d
                bestArrow = arrow
            }
        }
    }
    return bestArrow
}

private fun pointToSegmentDistance(p: Offset, a: Offset, b: Offset): Float {
    val vx = b.x - a.x
    val vy = b.y - a.y
    val wx = p.x - a.x
    val wy = p.y - a.y
    val lenSq = vx * vx + vy * vy
    if (lenSq < 0.0001f) return hypot(p.x - a.x, p.y - a.y)
    val t = ((wx * vx + wy * vy) / lenSq).coerceIn(0f, 1f)
    val projX = a.x + t * vx
    val projY = a.y + t * vy
    return hypot(p.x - projX, p.y - projY)
}
