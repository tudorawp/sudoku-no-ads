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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sudokunoads.app.engine.Arrows3DEngine
import com.sudokunoads.app.engine.ArrowsEngine
import com.sudokunoads.app.engine.Point3F
import com.sudokunoads.app.engine.SudokuEngine
import com.sudokunoads.app.model.Arrow2DCustomConfig
import com.sudokunoads.app.model.Arrow3DAlgorithm
import com.sudokunoads.app.model.Arrow3DCustomConfig
import com.sudokunoads.app.model.ArrowBoardShape
import com.sudokunoads.app.model.ArrowDifficulty
import com.sudokunoads.app.model.ArrowDir
import com.sudokunoads.app.model.ArrowFillMode
import com.sudokunoads.app.model.ArrowGenAlgorithm
import com.sudokunoads.app.model.ArrowLevel
import com.sudokunoads.app.model.ArrowLevel3D
import com.sudokunoads.app.model.ArrowPath
import com.sudokunoads.app.model.ArrowShape3D
import com.sudokunoads.app.model.ArrowsStats
import com.sudokunoads.app.model.SavedArrows2DSession
import com.sudokunoads.app.model.SavedArrows3DSession
import com.sudokunoads.app.ui.components.ArrowsCardIllustration
import com.sudokunoads.app.ui.components.ConfettiOverlay
import com.sudokunoads.app.ui.components.SoftCard
import com.sudokunoads.app.ui.components.TopBackBar
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ArrowsHubTab { LEVELS_2D, SPACE_3D, MATRIX_LAB }

/** Standalone hub tab for 2D Shaped Arrows, 3D Voxel Arrows Space, and the Algorithmic Matrix Lab. */
@Composable
fun ArrowsHubScreen(
    stats: ArrowsStats,
    saved2D: SavedArrows2DSession? = null,
    saved3D: SavedArrows3DSession? = null,
    onResume2D: () -> Unit = {},
    onDiscard2D: () -> Unit = {},
    onResume3D: () -> Unit = {},
    onDiscard3D: () -> Unit = {},
    onPlayLevel: (Int) -> Unit,
    onPlay3DLevel: (Int) -> Unit,
    onPlayCustom2D: (Arrow2DCustomConfig) -> Unit,
    onPlayCustom3D: (Arrow3DCustomConfig) -> Unit
) {
    val strings = LocalStrings.current
    var activeTab by remember { mutableStateOf(ArrowsHubTab.LEVELS_2D) }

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
            text = when (activeTab) {
                ArrowsHubTab.LEVELS_2D -> strings.arrowsGuide
                ArrowsHubTab.SPACE_3D -> strings.arrows3DGuide
                ArrowsHubTab.MATRIX_LAB -> strings.arrowsLabSubtitle
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        // Sleek 3-way segmented mode bar: 2D Levels | 3D Space | Matrix Lab
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HubSegmentTab(
                    label = strings.arrowsTab2D,
                    selected = activeTab == ArrowsHubTab.LEVELS_2D,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTab = ArrowsHubTab.LEVELS_2D }
                )
                HubSegmentTab(
                    label = strings.arrowsTab3D,
                    selected = activeTab == ArrowsHubTab.SPACE_3D,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTab = ArrowsHubTab.SPACE_3D }
                )
                HubSegmentTab(
                    label = strings.arrowsTabLab,
                    selected = activeTab == ArrowsHubTab.MATRIX_LAB,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTab = ArrowsHubTab.MATRIX_LAB }
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        when (activeTab) {
            ArrowsHubTab.LEVELS_2D -> {
                Arrows2DLevelsTab(
                    stats = stats,
                    saved2D = saved2D,
                    onResume2D = onResume2D,
                    onDiscard2D = onDiscard2D,
                    onPlayLevel = onPlayLevel,
                    modifier = Modifier.weight(1f)
                )
            }
            ArrowsHubTab.SPACE_3D -> {
                Arrows3DLevelsTab(
                    stats = stats,
                    saved3D = saved3D,
                    onResume3D = onResume3D,
                    onDiscard3D = onDiscard3D,
                    onPlay3DLevel = onPlay3DLevel,
                    modifier = Modifier.weight(1f)
                )
            }
            ArrowsHubTab.MATRIX_LAB -> {
                ArrowsMatrixLabTab(
                    saved2D = saved2D?.takeIf { it.isCustom },
                    saved3D = saved3D?.takeIf { it.isCustom },
                    onResume2D = onResume2D,
                    onDiscard2D = onDiscard2D,
                    onResume3D = onResume3D,
                    onDiscard3D = onDiscard3D,
                    onPlayCustom2D = onPlayCustom2D,
                    onPlayCustom3D = onPlayCustom3D,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HubSegmentTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp
            ),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp)
        )
    }
}

@Composable
private fun ResumeSessionBanner(
    title: String,
    subtitle: String,
    accentColor: Color,
    onResume: () -> Unit,
    onDiscard: () -> Unit
) {
    val strings = LocalStrings.current
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        elevation = 4.dp,
        containerColor = accentColor.copy(alpha = 0.12f),
        onClick = onResume
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accentColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = strings.resume,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accentColor
            ) {
                Text(
                    text = strings.resume,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            IconButton(
                onClick = onDiscard,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.dismiss,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun Arrows2DLevelsTab(
    stats: ArrowsStats,
    saved2D: SavedArrows2DSession?,
    onResume2D: () -> Unit,
    onDiscard2D: () -> Unit,
    onPlayLevel: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val nextLevel = remember(stats) { stats.maxLevelUnlocked.coerceAtLeast(1) }
    val nextSummary = remember(nextLevel) { ArrowsEngine.getLevelSummary(nextLevel) }
    val displayCount = remember(stats) { maxOf(48, nextLevel + 16) }
    val levelList = remember(displayCount) { (1..displayCount).toList() }

    Column(modifier = modifier.fillMaxWidth()) {
        if (saved2D != null) {
            val label = if (saved2D.isCustom) {
                "${saved2D.cols}×${saved2D.rows} ${strings.shapeName(saved2D.shape)}"
            } else {
                "${strings.levelPrefix} ${saved2D.levelNumber} • ${strings.shapeName(saved2D.shape)}"
            }
            ResumeSessionBanner(
                title = "${strings.arrowsResumeTitle} ($label)",
                subtitle = "${saved2D.clearedIds.size}/${saved2D.totalArrows} ${strings.arrowsClearedLabel.lowercase()} • ${SudokuEngine.formatTime(saved2D.elapsedSeconds)}",
                accentColor = MaterialTheme.colorScheme.primary,
                onResume = onResume2D,
                onDiscard = onDiscard2D
            )
            Spacer(Modifier.height(10.dp))
        }

        // Hero Continue Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x1E7B4300))
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.horizontalGradient(listOf(ArrowsCardTop, ArrowsCardBottom)))
                .clickable { onPlayLevel(nextLevel) }
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.levelPrefix} $nextLevel",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${nextSummary.cols}×${nextSummary.rows} • ${strings.shapeName(nextSummary.shape)} • ${strings.levelsDone}: ${stats.levelsCompleted}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFF5E6)
                    )
                    Spacer(Modifier.height(10.dp))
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
                ArrowsCardIllustration(modifier = Modifier.size(88.dp))
            }
        }

        Spacer(Modifier.height(14.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(levelList) { num ->
                val done = num in stats.completedLevelNumbers
                val isCurrent = num == nextLevel && !done
                val summary = remember(num) { ArrowsEngine.getLevelSummary(num) }
                SoftCard(
                    cornerRadius = 15.dp,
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
                            .aspectRatio(0.95f)
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = num.toString(),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                ),
                                color = when {
                                    isCurrent -> Color.White
                                    done -> AccentGreen
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = "${shapeGlyph(summary.shape)} ${summary.cols}×${summary.rows}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.5.sp),
                                color = when {
                                    isCurrent -> Color.White.copy(alpha = 0.88f)
                                    done -> AccentGreen.copy(alpha = 0.9f)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1
                            )
                            if (done) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = AccentGreen,
                                    modifier = Modifier.size(13.dp)
                                )
                            } else if (summary.isHandcrafted) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (isCurrent) Color(0xFFFFE082) else AccentAmber,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Arrows3DLevelsTab(
    stats: ArrowsStats,
    saved3D: SavedArrows3DSession?,
    onResume3D: () -> Unit,
    onDiscard3D: () -> Unit,
    onPlay3DLevel: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val next3D = remember(stats) { stats.max3DLevelUnlocked.coerceAtLeast(1) }
    val nextSummary = remember(next3D) { Arrows3DEngine.getLevel3DSummary(next3D) }
    val displayCount = remember(stats) { maxOf(30, next3D + 12) }
    val levels3D = remember(displayCount) { (1..displayCount).toList() }

    Column(modifier = modifier.fillMaxWidth()) {
        if (saved3D != null) {
            val label = if (saved3D.isCustom) {
                "${saved3D.sizeX}×${saved3D.sizeY}×${saved3D.sizeZ} ${strings.shape3DName(saved3D.shape)}"
            } else {
                "3D #${saved3D.levelNumber} • ${strings.shape3DName(saved3D.shape)}"
            }
            ResumeSessionBanner(
                title = "${strings.arrowsResumeTitle} ($label)",
                subtitle = "${saved3D.clearedIds.size}/${saved3D.totalArrows} ${strings.arrowsClearedLabel.lowercase()} • ${SudokuEngine.formatTime(saved3D.elapsedSeconds)}",
                accentColor = Color(0xFF1A7C8C),
                onResume = onResume3D,
                onDiscard = onDiscard3D
            )
            Spacer(Modifier.height(10.dp))
        }

        // 3D Hero Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(10.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x281B357A))
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF223D8F), Color(0xFF1A7C8C))
                    )
                )
                .clickable { onPlay3DLevel(next3D) }
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.arrows3DTitle} #$next3D",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${nextSummary.sizeX}×${nextSummary.sizeY}×${nextSummary.sizeZ} • ${strings.shape3DName(nextSummary.shape)} • ${strings.arrows3DDone}: ${stats.completed3DLevels.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD9F3FF)
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x40FFFFFF)
                    ) {
                        Text(
                            text = strings.play,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 7.dp)
                        )
                    }
                }
                Arrows3DCubeIllustration(modifier = Modifier.size(88.dp))
            }
        }

        Spacer(Modifier.height(14.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(levels3D) { num ->
                val done = num in stats.completed3DLevels
                val isCurrent = num == next3D && !done
                val summary = remember(num) { Arrows3DEngine.getLevel3DSummary(num) }
                SoftCard(
                    cornerRadius = 16.dp,
                    elevation = 3.dp,
                    containerColor = when {
                        isCurrent -> Color(0xFF2246A6)
                        done -> AccentMint.copy(alpha = 0.16f)
                        else -> MaterialTheme.colorScheme.surface
                    },
                    onClick = { onPlay3DLevel(num) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "3D #$num",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                color = when {
                                    isCurrent -> Color.White
                                    done -> Color(0xFF0E7A65)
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
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "${summary.sizeX}×${summary.sizeY}×${summary.sizeZ}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                            color = when {
                                isCurrent -> Color(0xFFD6E6FF)
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )
                        Text(
                            text = strings.shape3DName(summary.shape),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                            color = if (isCurrent) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArrowsMatrixLabTab(
    saved2D: SavedArrows2DSession?,
    saved3D: SavedArrows3DSession?,
    onResume2D: () -> Unit,
    onDiscard2D: () -> Unit,
    onResume3D: () -> Unit,
    onDiscard3D: () -> Unit,
    onPlayCustom2D: (Arrow2DCustomConfig) -> Unit,
    onPlayCustom3D: (Arrow3DCustomConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current

    var is3D by remember { mutableStateOf(false) }
    var matrixSize2D by remember { mutableIntStateOf(12) }
    var shape2D by remember { mutableStateOf(ArrowBoardShape.STAR) }
    var algo2D by remember { mutableStateOf(ArrowGenAlgorithm.BOTTLENECK_LOCK) }

    var matrixSize3D by remember { mutableIntStateOf(6) }
    var shape3D by remember { mutableStateOf(ArrowShape3D.TORUS_3D) }
    var algo3D by remember { mutableStateOf(Arrow3DAlgorithm.SHELL_LOCK_3D) }

    var difficulty by remember { mutableStateOf(ArrowDifficulty.HARD) }
    var fillMode by remember { mutableStateOf(ArrowFillMode.SOLID) }
    var seed by remember { mutableLongStateOf(202604L) }

    val presets2D = listOf(4, 8, 14, 24, 40, 64, 80, 100)
    val presets3D = listOf(3, 4, 6, 10, 16, 24, 30, 36)
    val algos2D = listOf(
        ArrowGenAlgorithm.REVERSE_PEEL,
        ArrowGenAlgorithm.BOTTLENECK_LOCK,
        ArrowGenAlgorithm.SERPENT_COIL,
        ArrowGenAlgorithm.MULTI_RAY_WEAVE,
        ArrowGenAlgorithm.SYMMETRIC_MOSAIC
    )
    val algos3D = listOf(
        Arrow3DAlgorithm.REVERSE_PEEL_3D,
        Arrow3DAlgorithm.BOTTLENECK_3D,
        Arrow3DAlgorithm.HELIX_SNAKES_3D,
        Arrow3DAlgorithm.SHELL_LOCK_3D
    )

    var preview2D by remember { mutableStateOf<ArrowLevel?>(null) }
    var preview3D by remember { mutableStateOf<ArrowLevel3D?>(null) }
    var isPreviewBusy by remember { mutableStateOf(false) }

    LaunchedEffect(is3D, matrixSize2D, shape2D, algo2D, matrixSize3D, shape3D, algo3D, difficulty, fillMode, seed) {
        isPreviewBusy = true
        delay(90L)
        if (!is3D) {
            val built = withContext(Dispatchers.Default) {
                ArrowsEngine.generateCustomLevel(
                    cols = matrixSize2D,
                    rows = matrixSize2D,
                    shape = shape2D,
                    algorithm = algo2D,
                    seed = seed,
                    difficulty = difficulty,
                    fillMode = fillMode
                )
            }
            preview2D = built
            preview3D = null
        } else {
            val built = withContext(Dispatchers.Default) {
                Arrows3DEngine.generateCustomLevel3D(
                    sizeX = matrixSize3D,
                    sizeY = matrixSize3D,
                    sizeZ = matrixSize3D,
                    shape = shape3D,
                    algorithm = algo3D,
                    seed = seed,
                    difficulty = difficulty,
                    fillMode = fillMode
                )
            }
            preview3D = built
            preview2D = null
        }
        isPreviewBusy = false
    }

    val metrics = if (is3D) preview3D?.metrics else preview2D?.metrics

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        if (!is3D && saved2D != null) {
            ResumeSessionBanner(
                title = "${saved2D.cols}×${saved2D.rows} ${strings.shapeName(saved2D.shape)}",
                subtitle = "${saved2D.clearedIds.size}/${saved2D.totalArrows} ${strings.arrowsClearedLabel.lowercase()} • ${SudokuEngine.formatTime(saved2D.elapsedSeconds)}",
                accentColor = MaterialTheme.colorScheme.primary,
                onResume = onResume2D,
                onDiscard = onDiscard2D
            )
        } else if (is3D && saved3D != null) {
            ResumeSessionBanner(
                title = "${saved3D.sizeX}×${saved3D.sizeY}×${saved3D.sizeZ} ${strings.shape3DName(saved3D.shape)}",
                subtitle = "${saved3D.clearedIds.size}/${saved3D.totalArrows} ${strings.arrowsClearedLabel.lowercase()} • ${SudokuEngine.formatTime(saved3D.elapsedSeconds)}",
                accentColor = Color(0xFF1A7C8C),
                onResume = onResume3D,
                onDiscard = onDiscard3D
            )
        }

        // Live Algorithmic Preview Card + Real-time Complexity Metrics
        SoftCard(cornerRadius = 20.dp, elevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPreviewBusy && preview2D == null && preview3D == null) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    } else if (!is3D && preview2D != null) {
                        Mini2DLevelPreview(level = preview2D!!, modifier = Modifier.fillMaxSize())
                    } else if (is3D && preview3D != null) {
                        Mini3DLevelPreview(level = preview3D!!, modifier = Modifier.fillMaxSize())
                    }
                    if (isPreviewBusy && (preview2D != null || preview3D != null)) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(16.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (is3D) "${matrixSize3D}×${matrixSize3D}×${matrixSize3D}" else "${matrixSize2D}×${matrixSize2D}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (metrics != null) {
                            Text(
                                text = "★".repeat(metrics.difficultyStars) + "☆".repeat((5 - metrics.difficultyStars).coerceAtLeast(0)),
                                fontSize = 13.sp,
                                color = AccentAmber
                            )
                        }
                    }

                    if (metrics != null) {
                        MetricRow(strings.arrowsStatArrows, "${metrics.arrowCount}")
                        MetricRow(strings.arrowsStatAvgLen, "%.1f".format(metrics.avgLength))
                        MetricRow(strings.arrowsStatDepth, "${metrics.dependencyDepth} waves")
                        MetricRow(strings.arrowsStatKeys, "${metrics.initialFreeCount}")
                        MetricRow(strings.arrowsStatDensity, "${(metrics.fillRatio * 100).toInt()}%")
                    }
                }
            }
        }

        // 2D vs 3D Space selector
        LabSectionLabel(strings.arrowsLabDimension)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabOptionChip("2D Matrix (up to 100×)", !is3D, Modifier.weight(1f)) { is3D = false }
            LabOptionChip("3D Space (up to 36³)", is3D, Modifier.weight(1f)) { is3D = true }
        }

        // Matrix Size Slider + Quick Jump Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LabSectionLabel(strings.arrowsLabMatrixSize)
            Text(
                text = if (is3D) {
                    "${matrixSize3D}×${matrixSize3D}×${matrixSize3D} (${matrixSize3D * matrixSize3D * matrixSize3D})"
                } else {
                    "${matrixSize2D}×${matrixSize2D} (${matrixSize2D * matrixSize2D})"
                },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (!is3D) {
            Slider(
                value = matrixSize2D.toFloat(),
                onValueChange = { matrixSize2D = it.roundToInt().coerceIn(4, ArrowsEngine.MAX_2D_SIZE) },
                valueRange = 4f..ArrowsEngine.MAX_2D_SIZE.toFloat(),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Slider(
                value = matrixSize3D.toFloat(),
                onValueChange = { matrixSize3D = it.roundToInt().coerceIn(3, Arrows3DEngine.MAX_3D_SIZE) },
                valueRange = 3f..Arrows3DEngine.MAX_3D_SIZE.toFloat(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (!is3D) {
                presets2D.forEach { n ->
                    LabOptionChip("${n}×${n}", matrixSize2D == n) { matrixSize2D = n }
                }
            } else {
                presets3D.forEach { n ->
                    LabOptionChip("${n}×${n}×${n}", matrixSize3D == n) { matrixSize3D = n }
                }
            }
        }

        // Difficulty (Arrow-per-Square Median & Lock Depth) selector
        LabSectionLabel(strings.arrowsLabDifficulty)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            ArrowDifficulty.entries.forEach { d ->
                LabOptionChip(strings.arrowDifficultyName(d), difficulty == d) { difficulty = d }
            }
        }

        // Fill / Hollow Mode selector (Solid Fill vs Balanced vs Hollow Carved)
        LabSectionLabel(strings.arrowsLabFillMode)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ArrowFillMode.entries.forEach { mode ->
                LabOptionChip(
                    label = strings.arrowFillModeName(mode),
                    selected = fillMode == mode,
                    modifier = Modifier.weight(1f)
                ) { fillMode = mode }
            }
        }

        // Board Shape selector (20 2D shapes / 16 3D sculptures!)
        LabSectionLabel(strings.arrowsLabShape)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!is3D) {
                ArrowBoardShape.entries.forEach { sh ->
                    LabOptionChip("${shapeGlyph(sh)} ${strings.shapeName(sh)}", shape2D == sh) { shape2D = sh }
                }
            } else {
                ArrowShape3D.entries.forEach { sh ->
                    LabOptionChip(strings.shape3DName(sh), shape3D == sh) { shape3D = sh }
                }
            }
        }

        // Generator Algorithm selector
        LabSectionLabel(strings.arrowsLabAlgorithm)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!is3D) {
                algos2D.forEach { al ->
                    LabOptionChip(strings.algorithmName(al), algo2D == al) { algo2D = al }
                }
            } else {
                algos3D.forEach { al ->
                    LabOptionChip(strings.algorithm3DName(al), algo3D == al) { algo3D = al }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Action Buttons: Shuffle Seed + Generate & Play
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { seed += 7919L },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(50.dp)
            ) {
                Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.arrowsLabShuffle)
            }
            Button(
                onClick = {
                    if (!is3D) {
                        onPlayCustom2D(
                            Arrow2DCustomConfig(
                                cols = matrixSize2D,
                                rows = matrixSize2D,
                                shape = shape2D,
                                algorithm = algo2D,
                                seed = seed,
                                difficulty = difficulty,
                                fillMode = fillMode
                            )
                        )
                    } else {
                        onPlayCustom3D(
                            Arrow3DCustomConfig(
                                sizeX = matrixSize3D,
                                sizeY = matrixSize3D,
                                sizeZ = matrixSize3D,
                                shape = shape3D,
                                algorithm = algo3D,
                                seed = seed,
                                difficulty = difficulty,
                                fillMode = fillMode
                            )
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.arrowsLabGeneratePlay, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun LabSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun LabOptionChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        shadowElevation = if (selected) 2.dp else 1.dp
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.5.sp
            ),
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Mini2DLevelPreview(level: ArrowLevel, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.primary
    val cellBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    Canvas(modifier = modifier) {
        val cell = min(size.width / level.cols, size.height / level.rows)
        val ox = (size.width - level.cols * cell) / 2f
        val oy = (size.height - level.rows * cell) / 2f
        val active = level.activeCells
        if (active != null && active.size <= 1600) {
            for (pt in active) {
                drawRoundRect(
                    color = cellBg,
                    topLeft = Offset(ox + pt.x * cell + 0.3f, oy + pt.y * cell + 0.3f),
                    size = Size((cell - 0.6f).coerceAtLeast(1f), (cell - 0.6f).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
        val sw = (cell * 0.28f).coerceIn(0.9f, 4.0f)
        val drawHeads = level.arrows.size <= 350
        for (a in level.arrows) {
            val col = directionalArrowColor(a.dir, ink)
            val p = Path().apply {
                moveTo(ox + (a.cells[0].x + 0.5f) * cell, oy + (a.cells[0].y + 0.5f) * cell)
                for (i in 1 until a.cells.size) {
                    lineTo(ox + (a.cells[i].x + 0.5f) * cell, oy + (a.cells[i].y + 0.5f) * cell)
                }
            }
            drawPath(p, color = col, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (drawHeads) {
                drawCircle(
                    color = col,
                    radius = sw * 0.72f,
                    center = Offset(ox + (a.head.x + 0.5f) * cell, oy + (a.head.y + 0.5f) * cell)
                )
            }
        }
    }
}

@Composable
private fun Mini3DLevelPreview(level: ArrowLevel3D, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val maxDim = max(level.sizeX, max(level.sizeY, level.sizeZ)).toFloat()
        val unit = min(size.width, size.height) / (maxDim * 1.95f)
        val cx = size.width / 2f
        val cy = size.height / 2f
        val cosY = cos(0.72f)
        val sinY = sin(0.72f)
        val cosP = cos(0.52f)
        val sinP = sin(0.52f)

        fun proj(p: Point3F): Pair<Offset, Float> {
            val wx = p.x - level.sizeX * 0.5f
            val wy = p.y - level.sizeY * 0.5f
            val wz = p.z - level.sizeZ * 0.5f
            val rx = wx * cosY - wy * sinY
            val ry = wx * sinY + wy * cosY
            val sx = cx + rx * unit
            val sy = cy - (wz * cosP - ry * sinP) * unit
            val depth = ry * cosP + wz * sinP
            return Offset(sx, sy) to depth
        }

        val segs = ArrayList<Triple<Offset, Offset, Pair<Color, Float>>>(min(level.arrows.size * 5, 3000))
        val stride = if (level.arrows.size > 450) 2 else 1
        for (idx in level.arrows.indices step stride) {
            val a = level.arrows[idx]
            val col = when (a.dir.axisIndex) {
                0 -> Color(0xFFE85D4A)
                1 -> Color(0xFF2B6CE6)
                else -> Color(0xFF1EA87A)
            }
            for (i in 0 until a.cells.size - 1) {
                val (p0, d0) = proj(Point3F(a.cells[i].x + 0.5f, a.cells[i].y + 0.5f, a.cells[i].z + 0.5f))
                val (p1, d1) = proj(Point3F(a.cells[i + 1].x + 0.5f, a.cells[i + 1].y + 0.5f, a.cells[i + 1].z + 0.5f))
                segs.add(Triple(p0, p1, col to (d0 + d1) * 0.5f))
            }
        }
        segs.sortBy { it.third.second }
        val sw = (unit * 0.16f).coerceIn(1.1f, 3.8f)
        for ((p0, p1, cd) in segs) {
            drawLine(color = cd.first, start = p0, end = p1, strokeWidth = sw, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun Arrows3DCubeIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.52f
        val r = min(w, h) * 0.36f
        val dx = r * 0.866f
        val dy = r * 0.48f

        val top = Offset(cx, cy - r)
        val rightTop = Offset(cx + dx, cy - dy)
        val leftTop = Offset(cx - dx, cy - dy)
        val center = Offset(cx, cy)
        val rightBot = Offset(cx + dx, cy + dy)
        val leftBot = Offset(cx - dx, cy + dy)
        val bottom = Offset(cx, cy + r)

        // Three shaded isometric cube faces
        drawPath(Path().apply { moveTo(top.x, top.y); lineTo(rightTop.x, rightTop.y); lineTo(center.x, center.y); lineTo(leftTop.x, leftTop.y); close() }, Color(0x45FFFFFF))
        drawPath(Path().apply { moveTo(leftTop.x, leftTop.y); lineTo(center.x, center.y); lineTo(bottom.x, bottom.y); lineTo(leftBot.x, leftBot.y); close() }, Color(0x26FFFFFF))
        drawPath(Path().apply { moveTo(rightTop.x, rightTop.y); lineTo(rightBot.x, rightBot.y); lineTo(bottom.x, bottom.y); lineTo(center.x, center.y); close() }, Color(0x18FFFFFF))

        // Crisp wireframe edges
        val edgeStroke = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val outline = Path().apply {
            moveTo(top.x, top.y); lineTo(rightTop.x, rightTop.y); lineTo(rightBot.x, rightBot.y)
            lineTo(bottom.x, bottom.y); lineTo(leftBot.x, leftBot.y); lineTo(leftTop.x, leftTop.y); close()
        }
        drawPath(outline, Color.White.copy(alpha = 0.85f), style = edgeStroke)
        drawLine(Color.White.copy(alpha = 0.7f), center, top, strokeWidth = 2f)
        drawLine(Color.White.copy(alpha = 0.7f), center, leftBot, strokeWidth = 2f)
        drawLine(Color.White.copy(alpha = 0.7f), center, rightBot, strokeWidth = 2f)

        // Three glowing 3D arrows shooting out along X, Y, Z!
        drawLine(Color(0xFF4ADE80), Offset(cx, cy - r * 0.35f), Offset(cx, cy - r * 1.15f), strokeWidth = 5f, cap = StrokeCap.Round)
        drawLine(Color(0xFFFF8A65), Offset(cx + dx * 0.25f, cy + dy * 0.15f), Offset(cx + dx * 1.02f, cy + dy * 0.65f), strokeWidth = 5f, cap = StrokeCap.Round)
        drawLine(Color(0xFF60A5FA), Offset(cx - dx * 0.25f, cy + dy * 0.15f), Offset(cx - dx * 1.02f, cy + dy * 0.65f), strokeWidth = 5f, cap = StrokeCap.Round)
    }
}

/** Minimalist 2D Arrows GO! gameplay screen with Shaped Silhouettes, Matrix Scaling, Blocker Pulse & Color Toggle. */
@Composable
fun ArrowsGameScreen(
    levelNumber: Int,
    customConfig: Arrow2DCustomConfig? = null,
    savedSession: SavedArrows2DSession? = null,
    onSaveSession: (SavedArrows2DSession?) -> Unit = {},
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
        if (customConfig != null) "custom2d_$customConfig"
        else "lvl2d_$levelNumber"
    }

    var levelState by remember(levelKey) { mutableStateOf<ArrowLevel?>(null) }

    LaunchedEffect(levelKey) {
        levelState = withContext(Dispatchers.Default) {
            if (customConfig != null) {
                ArrowsEngine.generateCustomLevel(
                    cols = customConfig.cols,
                    rows = customConfig.rows,
                    shape = customConfig.shape,
                    algorithm = customConfig.algorithm,
                    seed = customConfig.seed,
                    levelNumber = 0,
                    difficulty = customConfig.difficulty,
                    fillMode = customConfig.fillMode
                )
            } else {
                ArrowsEngine.getLevel(levelNumber)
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
    var directionalColors by remember(levelKey) { mutableStateOf(level.cols >= 9) }

    // Zoom & pan for medium/large matrices
    var scale by remember(levelKey) { mutableFloatStateOf(1f) }
    var pan by remember(levelKey) { mutableStateOf(Offset.Zero) }

    val strokeColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.74f)
    val maskFillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.065f)
    val maskBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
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
            SavedArrows2DSession(
                levelNumber = levelNumber,
                isCustom = customConfig != null,
                cols = level.cols,
                rows = level.rows,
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

    // Auto-pause & save when app goes to background, and save when leaving the screen!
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
            delay(1800L)
            statusToast = null
        }
    }

    LaunchedEffect(flashBlockerId) {
        if (flashBlockerId != null) {
            delay(600L)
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
        scale = 1f
        pan = Offset.Zero
        onSaveSession(null)
    }

    fun handleArrowTap(arrow: ArrowPath) {
        if (isPaused || isWon || isLost || arrow.id !in remainingIds) return
        val blocker = ArrowsEngine.findBlocker(level, arrow.id, remainingIds)
        if (blocker == null) {
            hintedArrowId = null
            flashBlockerId = null
            val updated = remainingIds - arrow.id
            remainingIds = updated
            val anim = Animatable(0f)
            exitingAnims[arrow.id] = anim
            onEscapeFeedback()

            val bodyLen = (arrow.cells.size - 1).toFloat()
            val exitDist = maxOf(level.cols, level.rows).toFloat() + 3f
            val totalTravel = bodyLen + exitDist
            val durationMs = (totalTravel * 52f).toInt().coerceIn(500, 1250)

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

    val headerAccent = if (customConfig != null) "${level.cols}×${level.rows}" else levelNumber.toString()
    val levelTitle = if (strings.isRo) level.titleRo else level.titleEn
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
                title = if (customConfig != null) strings.arrowsLabTitle.substringBefore(" ") else strings.levelPrefix,
                accentTitlePart = headerAccent,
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

            // Compact Shape / Matrix / Algorithm / Difficulty Pill + Color toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                ) {
                    val info = buildString {
                        if (!levelTitle.isNullOrBlank()) {
                            append(levelTitle)
                            append(" • ")
                        }
                        append("${level.cols}×${level.rows}")
                        append(" • ")
                        append(strings.shapeName(level.shape))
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
                        .clickable { directionalColors = !directionalColors },
                    shape = RoundedCornerShape(50),
                    color = if (directionalColors) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = if (directionalColors) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = strings.arrowsColorToggle,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                            color = if (directionalColors) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Center Arrow Maze Canvas (supports up to 100x100 with 14x pinch zoom & frustum culling!)
            val maxZoom = max(3.5f, (maxOf(level.cols, level.rows) / 5.5f).coerceAtMost(14.0f))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .pointerInput(levelKey, remainingIds, isWon, isLost) {
                        detectTransformGestures { _, gesturePan, gestureZoom, _ ->
                            if (maxOf(level.cols, level.rows) >= 6 || scale > 1.02f) {
                                val newScale = (scale * gestureZoom).coerceIn(1f, maxZoom)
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
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .pointerInput(levelKey, remainingIds, isWon, isLost, scale, pan) {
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
                    val strokeW = (cell * 0.155f).coerceIn(1.3f, 13f)
                    val headLen = (cell * 0.36f).coerceIn(3.4f, 28f)
                    val headHalfW = (cell * 0.23f).coerceIn(2.2f, 19f)

                    // Visible cell bounds for O(visible) viewport culling on giant 100x100 matrices
                    val visMinX = (((-cell - originX) / cell).toInt() - 1).coerceIn(0, level.cols - 1)
                    val visMaxX = (((w + cell - originX) / cell).toInt() + 1).coerceIn(0, level.cols - 1)
                    val visMinY = (((-cell - originY) / cell).toInt() - 1).coerceIn(0, level.rows - 1)
                    val visMaxY = (((h + cell - originY) / cell).toInt() + 1).coerceIn(0, level.rows - 1)

                    // 1. Render crisp silhouette tiles for non-rectangular shapes, or subtle grid dots
                    val activeMask = level.activeCells
                    if (activeMask != null && cell >= 5.5f) {
                        val cr = CornerRadius(cell * 0.18f, cell * 0.18f)
                        val drawBorder = cell >= 12f
                        for (pt in activeMask) {
                            if (pt.x < visMinX || pt.x > visMaxX || pt.y < visMinY || pt.y > visMaxY) continue
                            val left = originX + pt.x * cell + 0.8f
                            val top = originY + pt.y * cell + 0.8f
                            val tileSz = (cell - 1.6f).coerceAtLeast(1.5f)
                            drawRoundRect(
                                color = maskFillColor,
                                topLeft = Offset(left, top),
                                size = Size(tileSz, tileSz),
                                cornerRadius = cr
                            )
                            if (drawBorder) {
                                drawRoundRect(
                                    color = maskBorderColor,
                                    topLeft = Offset(left, top),
                                    size = Size(tileSz, tileSz),
                                    cornerRadius = cr,
                                    style = Stroke(width = 1f)
                                )
                            }
                        }
                    } else if (activeMask == null && maxOf(level.cols, level.rows) >= 7 && cell >= 16f) {
                        for (ry in visMinY..visMaxY) {
                            for (rx in visMinX..visMaxX) {
                                drawCircle(
                                    color = strokeColor.copy(alpha = 0.08f),
                                    radius = strokeW * 0.22f,
                                    center = Offset(originX + (rx + 0.5f) * cell, originY + (ry + 0.5f) * cell)
                                )
                            }
                        }
                    }

                    val exitDistCells = maxOf(level.cols, level.rows).toFloat() + 3f

                    for (arrow in level.arrows) {
                        val exitAnim = exitingAnims[arrow.id]
                        val blockedAnim = blockedAnims[arrow.id]
                        val isVisible = arrow.id in remainingIds || exitAnim != null
                        if (!isVisible) continue

                        val isExiting = exitAnim != null
                        val isBlocked = blockedAnim != null
                        val isFlashedBlocker = flashBlockerId == arrow.id && !isExiting
                        val isHinted = hintedArrowId == arrow.id && !isExiting

                        // Fast frustum cull for resting arrows on giant matrices
                        if (!isExiting && !isHinted) {
                            var anyInView = false
                            for (c in arrow.cells) {
                                if (c.x in visMinX..visMaxX && c.y in visMinY..visMaxY) {
                                    anyInView = true
                                    break
                                }
                            }
                            if (!anyInView) continue
                        }

                        val bodyLen = (arrow.cells.size - 1).toFloat()
                        val alpha: Float
                        val screenPts: List<Offset>
                        val dx: Float
                        val dy: Float

                        if (!isExiting && !isBlocked) {
                            // Zero-allocation fast path for resting arrows!
                            alpha = 1f
                            screenPts = arrow.cells.map { c ->
                                Offset(originX + (c.x + 0.5f) * cell, originY + (c.y + 0.5f) * cell)
                            }
                            dx = arrow.dir.dx.toFloat()
                            dy = arrow.dir.dy.toFloat()
                        } else {
                            val track = ArrowsEngine.buildExtendedTrack(arrow, exitDistCells)
                            val sTail: Float
                            val sHead: Float
                            if (isExiting) {
                                val p = exitAnim.value
                                val travel = p * (bodyLen + exitDistCells)
                                sTail = travel
                                sHead = travel + bodyLen
                                alpha = if (p > 0.80f) ((1f - p) / 0.20f).coerceIn(0f, 1f) else 1f
                            } else {
                                val nudge = blockedAnim!!.value * 0.36f
                                sTail = nudge
                                sHead = bodyLen + nudge
                                alpha = 1f
                            }
                            val slice = ArrowsEngine.sliceSnakePolyline(track, sTail, sHead)
                            if (slice.points.size < 2) continue
                            screenPts = slice.points.map { p -> Offset(originX + p.x * cell, originY + p.y * cell) }
                            dx = slice.headDirX
                            dy = slice.headDirY
                        }

                        val baseColor = if (directionalColors) directionalArrowColor(arrow.dir, strokeColor) else strokeColor
                        val color = when {
                            isExiting -> escapeGreen.copy(alpha = alpha)
                            isBlocked -> blockRed
                            isFlashedBlocker -> AccentAmber
                            isHinted -> hintBlue
                            else -> baseColor
                        }

                        val lastPt = screenPts.last()
                        val tip = Offset(lastPt.x + dx * headLen * 0.25f, lastPt.y + dy * headLen * 0.25f)
                        val shaftStop = Offset(tip.x - dx * headLen * 0.65f, tip.y - dy * headLen * 0.65f)

                        val path = Path().apply {
                            moveTo(screenPts.first().x, screenPts.first().y)
                            for (i in 1 until screenPts.size - 1) {
                                lineTo(screenPts[i].x, screenPts[i].y)
                            }
                            lineTo(shaftStop.x, shaftStop.y)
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

                        if (isHinted) {
                            drawLine(
                                color = hintBlue.copy(alpha = 0.30f),
                                start = tip,
                                end = Offset(
                                    tip.x + dx * maxOf(w, h),
                                    tip.y + dy * maxOf(w, h)
                                ),
                                strokeWidth = strokeW * 0.42f
                            )
                        }
                    }
                }

                // Reset-zoom pill when zoomed in
                if (scale > 1.08f) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                scale = 1f
                                pan = Offset.Zero
                            },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomOutMap, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                            Text("${"%.1f".format(scale)}×", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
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

            // Bottom control bar: Progress counter, Reset, Hint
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
                    FilledTonalIconButton(
                        onClick = { resetLevel() },
                        enabled = !isPaused
                    ) {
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
                        Text("${level.cols}×${level.rows} ${strings.shapeName(level.shape)} • ${SudokuEngine.formatTime(elapsedSeconds)}")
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
                            onClick = { onNewCustomSeed(customConfig.seed + 7919L) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.arrowsLabNewPuzzle, color = Color.White)
                        }
                    } else {
                        Button(onClick = { onNextLevel(levelNumber + 1) }, shape = RoundedCornerShape(12.dp)) {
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

private fun shapeGlyph(shape: ArrowBoardShape): String = when (shape) {
    ArrowBoardShape.MATRIX -> "⊞"
    ArrowBoardShape.DIAMOND -> "◆"
    ArrowBoardShape.CROSS -> "✚"
    ArrowBoardShape.HEART -> "♥"
    ArrowBoardShape.DONUT -> "◎"
    ArrowBoardShape.HOURGLASS -> "⌛"
    ArrowBoardShape.ISLANDS -> "◫"
    ArrowBoardShape.ARROW -> "▲"
    ArrowBoardShape.CASTLE -> "♜"
    ArrowBoardShape.OCTAGON -> "⬡"
    ArrowBoardShape.STAR -> "★"
    ArrowBoardShape.BUTTERFLY -> "❖"
    ArrowBoardShape.CRESCENT -> "☾"
    ArrowBoardShape.SPIRAL_GALAXY -> "🌀"
    ArrowBoardShape.SKULL -> "☠"
    ArrowBoardShape.CROWN -> "♛"
    ArrowBoardShape.INFINITY -> "∞"
    ArrowBoardShape.LIGHTNING -> "⚡"
    ArrowBoardShape.TREE -> "🌲"
    ArrowBoardShape.LABYRINTH_RINGS -> "▣"
}

private fun directionalArrowColor(dir: ArrowDir, fallback: Color): Color = when (dir) {
    ArrowDir.UP -> Color(0xFF1EA87A)
    ArrowDir.DOWN -> Color(0xFF8B5CF6)
    ArrowDir.LEFT -> Color(0xFFE85D4A)
    ArrowDir.RIGHT -> Color(0xFF2B6CE6)
}

private fun findTappedArrow(
    tap: Offset,
    level: ArrowLevel,
    remainingIds: Set<Int>,
    cell: Float,
    originX: Float,
    originY: Float
): ArrowPath? {
    val maxDist = maxOf(cell * 0.48f, 22f)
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
