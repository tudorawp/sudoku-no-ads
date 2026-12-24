package com.sudokunoads.app.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.sudokunoads.app.engine.SudokuEngine
import com.sudokunoads.app.model.*
import com.sudokunoads.app.ui.components.ConfettiOverlay
import com.sudokunoads.app.ui.components.EditorialSwitch
import com.sudokunoads.app.ui.components.NumberSizeEditor
import com.sudokunoads.app.ui.components.SoftCard
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.*
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SudokuGameScreen(
    game: SudokuGameState,
    settings: AppSettings,
    activeHint: SmartHintResult?,
    completionFlashCells: Set<Int>,
    scorePopEvent: Pair<Int, Int>?, // (eventId, deltaPoints)
    confettiTrigger: Int,
    bannerMessage: String?,
    isPaused: Boolean,
    canAutoComplete: Boolean = false,
    isAutoCompleting: Boolean = false,
    onAutoComplete: () -> Unit = {},
    onTogglePause: () -> Unit,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectBoardTheme: (BoardTheme) -> Unit,
    onSelectNumberSize: (Float) -> Unit,
    onCellTap: (Int) -> Unit,
    onNumberTap: (Int) -> Unit,
    onNumberLongPress: (Int) -> Unit,
    onUndo: () -> Unit,
    onErase: () -> Unit,
    onFastPencil: () -> Unit,
    onTogglePencil: () -> Unit,
    onToggleLightning: () -> Unit,
    onRequestHint: () -> Unit,
    onApplyHint: () -> Unit,
    onDismissHint: () -> Unit,
    onRestartGame: () -> Unit,
    onNewSameDifficulty: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val boardTheme = settings.boardTheme

    var showThemeSheet by remember { mutableStateOf(false) }

    val bgColor = Color(boardTheme.bgHex)
    val boardBg = Color(boardTheme.boardHex)
    val peerBg = Color(boardTheme.peerHex)
    val sameBg = Color(boardTheme.sameHex)
    val selectedBg = Color(boardTheme.selectedHex)
    val gridLine = Color(boardTheme.gridLineHex)
    val boxLine = Color(boardTheme.boxLineHex)
    val givenColor = Color(boardTheme.givenTextHex)
    val userColor = Color(boardTheme.userTextHex)
    val noteColor = Color(boardTheme.noteTextHex)
    val errorBg = Color(boardTheme.errorBgHex)
    val errorText = Color(boardTheme.errorTextHex)
    val topIconTint = if (boardTheme.isDark) Color(0xFFD5E0F0) else Color(0xFF454E5A)
    val mutedColor = if (boardTheme.isDark) Color(0xFF93A0B4) else Color(0xFF6B7584)

    val remaining = remember(game.values, game.solution) { game.remainingByNumber }
    val selectedVal = game.selectedIndex?.let { game.values[it] } ?: 0
    val highlightNumber = if (game.lockedNumber != null) game.lockedNumber else selectedVal

    // Floating score animation
    val popOffset = remember { Animatable(0f) }
    val popAlpha = remember { Animatable(0f) }
    LaunchedEffect(scorePopEvent?.first) {
        if (scorePopEvent != null && settings.animatedScoring) {
            popOffset.snapTo(0f)
            popAlpha.snapTo(1f)
            popOffset.animateTo(-34f, animationSpec = tween(750))
            popAlpha.animateTo(0f, animationSpec = tween(250))
        }
    }

    // Flash decay for completed unit animation
    val flashAlpha = remember { Animatable(0f) }
    LaunchedEffect(completionFlashCells) {
        if (completionFlashCells.isNotEmpty() && settings.completionAnimation) {
            flashAlpha.snapTo(0.55f)
            flashAlpha.animateTo(0f, animationSpec = tween(650))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar matching screenshots 12 & 13
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = topIconTint,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (game.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = strings.favorites,
                        tint = if (game.isFavorite) AccentAmber else topIconTint,
                        modifier = Modifier.size(25.dp)
                    )
                }
                IconButton(onClick = {
                    val shareText = strings.shareMsgSudoku.format(strings.difficultyName(game.difficulty))
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    runCatching { context.startActivity(Intent.createChooser(intent, strings.share)) }
                }) {
                    Icon(
                        imageVector = Icons.Rounded.IosShare,
                        contentDescription = strings.share,
                        tint = topIconTint,
                        modifier = Modifier.size(23.dp)
                    )
                }
                IconButton(onClick = { showThemeSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = strings.boardTheme,
                        tint = topIconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = strings.settings,
                        tint = topIconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Status strip: Progress + Mistakes | Score + Difficulty | Timer + Pause
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Left column
                Column(modifier = Modifier.weight(1f)) {
                    if (settings.puzzleCompletionRate) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = AccentGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${game.filledByUserCount}/${game.initialEmptyCount}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = SerifFont,
                                    fontSize = 13.sp
                                ),
                                color = mutedColor
                            )
                        }
                    }
                    val mistakeStr = if (settings.mistakeLimit) "${game.mistakes}/3" else "${game.mistakes}"
                    Text(
                        text = "${strings.mistakes}: $mistakeStr",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = SerifFont,
                            fontSize = 13.sp
                        ),
                        color = if (game.mistakes >= 2 && settings.mistakeLimit) AccentRed else mutedColor
                    )
                }

                // Center column: Score + Difficulty
                Column(
                    modifier = Modifier.weight(1.1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (settings.showScore && !game.difficulty.is16x16) {
                            Text(
                                text = "${strings.score}: %,d".format(game.score),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                ),
                                color = userColor
                            )
                        }
                        if (scorePopEvent != null && settings.animatedScoring && popAlpha.value > 0.02f) {
                            Text(
                                text = "+${scorePopEvent.second}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                ),
                                color = AccentGreen.copy(alpha = popAlpha.value),
                                modifier = Modifier.offset(y = (popOffset.value - 18f).dp)
                            )
                        }
                    }
                    Text(
                        text = if (game.isDaily) {
                            "${strings.dailyChallenge.split(" ").first()} • ${strings.difficultyName(game.difficulty)}"
                        } else {
                            strings.difficultyName(game.difficulty)
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = SerifFont,
                            fontSize = 13.sp
                        ),
                        color = mutedColor
                    )
                }

                // Right column: Timer + Pause button
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.timerEnabled) {
                        Text(
                            text = SudokuEngine.formatTime(game.elapsedSeconds),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = SerifFont,
                                fontSize = 14.sp
                            ),
                            color = mutedColor
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, mutedColor.copy(alpha = 0.7f), CircleShape)
                            .clickable(enabled = !isAutoCompleting, onClick = onTogglePause),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = strings.paused,
                            tint = mutedColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // THE SUDOKU GRID (9x9 or 16x16!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (game.gridSize == 16) 6.dp else 8.dp)
                    .aspectRatio(1f)
                    .shadow(3.dp, RoundedCornerShape(4.dp))
                    .background(boardBg)
                    .border(2.dp, boxLine)
            ) {
                if (!isPaused) {
                    SudokuGridContent(
                        game = game,
                        settings = settings,
                        activeHint = activeHint,
                        highlightNumber = highlightNumber,
                        completionFlashCells = completionFlashCells,
                        flashAlpha = flashAlpha.value,
                        boardBg = boardBg,
                        peerBg = peerBg,
                        sameBg = sameBg,
                        selectedBg = selectedBg,
                        gridLine = gridLine,
                        boxLine = boxLine,
                        givenColor = givenColor,
                        userColor = userColor,
                        noteColor = noteColor,
                        errorBg = errorBg,
                        errorText = errorText,
                        onCellTap = { idx -> if (!isAutoCompleting) onCellTap(idx) }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(boardBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.PauseCircle,
                                contentDescription = null,
                                tint = userColor.copy(alpha = 0.65f),
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = strings.paused,
                                style = MaterialTheme.typography.titleLarge,
                                color = givenColor
                            )
                        }
                    }
                }
            }

            // Right-aligned Lightning Mode toggle directly under board (matches screenshots 12 & 13!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AnimatedVisibility(visible = bannerMessage != null, enter = fadeIn(), exit = fadeOut()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AccentGreen.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = bannerMessage.orEmpty(),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                            color = AccentGreen,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
                if (bannerMessage == null) Spacer(Modifier.width(1.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (game.lightningMode) {
                        Text(
                            text = strings.lightningOn,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                            color = userColor
                        )
                    }
                    EditorialSwitch(
                        checked = game.lightningMode,
                        onCheckedChange = { onToggleLightning() },
                        compact = true,
                        thumbIcon = Icons.Rounded.Bolt
                    )
                }
            }

            // Smart Hint explanation banner (when active) OR 5-button toolbar
            if (activeHint != null) {
                SoftCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    cornerRadius = 18.dp,
                    containerColor = if (boardTheme.isDark) Color(0xFF1F2B3E) else Color.White
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = userColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (strings.isRo) activeHint.titleRo else activeHint.titleEn,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = userColor,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onDismissHint, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text(strings.dismiss, fontSize = 12.sp, color = mutedColor)
                            }
                            Button(
                                onClick = onApplyHint,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(strings.applyHint, fontSize = 13.sp, color = Color.White)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (strings.isRo) activeHint.explanationRo else activeHint.explanationEn,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = givenColor
                        )
                    }
                }
            } else {
                // 5-icon Toolbar matching screenshots 12 & 13: Undo | Erase | Fast Pencil | Pencil | Smart Hint
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GameToolButton(
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        label = strings.undo,
                        tint = topIconTint,
                        enabled = game.undoStack.isNotEmpty() && !isPaused && !isAutoCompleting,
                        onClick = onUndo
                    )
                    GameToolButton(
                        icon = Icons.AutoMirrored.Rounded.Backspace,
                        label = strings.erase,
                        tint = topIconTint,
                        enabled = !isPaused && !isAutoCompleting,
                        onClick = onErase
                    )
                    GameToolButton(
                        icon = Icons.Rounded.AutoFixHigh,
                        label = strings.fastPencil,
                        tint = topIconTint,
                        badgeText = "∞",
                        badgeColor = userColor,
                        enabled = !isPaused && !isAutoCompleting,
                        onClick = onFastPencil
                    )
                    GameToolButton(
                        icon = Icons.Rounded.Edit,
                        label = strings.pencil,
                        tint = if (game.pencilMode) userColor else topIconTint,
                        active = game.pencilMode,
                        activeBg = userColor.copy(alpha = 0.14f),
                        enabled = !isPaused && !isAutoCompleting,
                        onClick = onTogglePencil
                    )
                    GameToolButton(
                        icon = Icons.Rounded.Lightbulb,
                        label = if (game.gridSize == 16) strings.hint else strings.smartHint,
                        tint = topIconTint,
                        badgeText = "∞",
                        badgeColor = userColor,
                        enabled = !isPaused && !isAutoCompleting,
                        onClick = onRequestHint
                    )
                }
            }

            // Flex zone between Toolbar and Number Pad: hosts the finger-shaped Auto Complete slider tab flush to the right edge
            val showAutoCompleteTab = canAutoComplete &&
                settings.autoComplete &&
                !isPaused &&
                !isAutoCompleting &&
                !game.isCompleted &&
                !game.isFailed &&
                activeHint == null
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.CenterEnd
            ) {
                val tabWidth = (maxWidth * 0.25f).coerceIn(104.dp, 144.dp)
                val tabHeight = if (maxHeight > 0.dp && maxHeight < 50.dp) maxHeight.coerceAtLeast(40.dp) else 46.dp
                AutoCompleteFingerSlider(
                    visible = showAutoCompleteTab,
                    label = strings.autoCompleteButton,
                    accentColor = userColor,
                    isDarkTheme = boardTheme.isDark,
                    width = tabWidth,
                    height = tabHeight,
                    onTrigger = onAutoComplete
                )
            }

            // Number Pad: 9x9 fixed-slot row OR 16x16 2-page HorizontalPager (matching screenshots 12 & 13!)
            if (game.gridSize == 9) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (num in 1..9) {
                        val rem = remaining[num]
                        val completed = rem <= 0
                        Box(modifier = Modifier.weight(1f)) {
                            if (!completed) {
                                NumberPadKey(
                                    label = num.toString(),
                                    remainingCount = if (settings.remainingNumbers) rem else null,
                                    isLocked = game.lockedNumber == num,
                                    boardTheme = boardTheme,
                                    onClick = { if (!isPaused && !isAutoCompleting) onNumberTap(num) },
                                    onLongClick = { if (!isPaused && !isAutoCompleting) onNumberLongPress(num) }
                                )
                            } else {
                                // Preserve blank slot so remaining digits never shift under the thumb!
                                Spacer(modifier = Modifier.fillMaxWidth().height(64.dp))
                            }
                        }
                    }
                }
            } else {
                val pagerState = rememberPagerState(pageCount = { 2 })
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        pageSpacing = 12.dp
                    ) { page ->
                        val nums = if (page == 0) (1..9).toList() else (10..16).toList()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            for (num in nums) {
                                val rem = remaining[num]
                                val completed = rem <= 0
                                Box(modifier = Modifier.weight(1f)) {
                                    if (!completed) {
                                        NumberPadKey(
                                            label = Difficulty.symbolFor(num, 16),
                                            remainingCount = if (settings.remainingNumbers) rem else null,
                                            isLocked = game.lockedNumber == num,
                                            boardTheme = boardTheme,
                                            onClick = { if (!isPaused && !isAutoCompleting) onNumberTap(num) },
                                            onLongClick = { if (!isPaused && !isAutoCompleting) onNumberLongPress(num) }
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.fillMaxWidth().height(62.dp))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    // 2-dot page indicator matching screenshot 13!
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(2) { i ->
                            val active = pagerState.currentPage == i
                            Box(
                                modifier = Modifier
                                    .size(width = if (active) 16.dp else 7.dp, height = 5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) userColor else mutedColor.copy(alpha = 0.35f))
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        // Confetti burst for Mid-Game Boost & Victory!
        ConfettiOverlay(triggerKey = confettiTrigger)

        // Pause dialog
        if (isPaused && !game.isCompleted && !game.isFailed) {
            AlertDialog(
                onDismissRequest = onTogglePause,
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text(strings.paused, style = MaterialTheme.typography.headlineMedium) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${strings.difficultyName(game.difficulty)} • ${SudokuEngine.formatTime(game.elapsedSeconds)}")
                        Text("${strings.mistakes}: ${game.mistakes}")
                    }
                },
                confirmButton = {
                    Button(onClick = onTogglePause, shape = RoundedCornerShape(12.dp)) {
                        Text(strings.resume, color = Color.White)
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = onRestartGame) { Text(strings.restart) }
                        TextButton(onClick = onBack) { Text(strings.exit) }
                    }
                }
            )
        }

        // Victory dialog
        if (game.isCompleted) {
            AlertDialog(
                onDismissRequest = {},
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = AccentAmber,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(strings.victoryTitle, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                        if (game.mistakes == 0) {
                            Text(
                                text = strings.noMistakesPerfect,
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentGreen
                            )
                        }
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SummaryStatRow(strings.timeLabel, SudokuEngine.formatTime(game.elapsedSeconds))
                        SummaryStatRow(strings.mistakes, game.mistakes.toString())
                        if (!game.difficulty.is16x16) {
                            SummaryStatRow(strings.score, "%,d".format(game.score))
                        }
                        SummaryStatRow("★", "+${game.difficulty.starReward}")
                    }
                },
                confirmButton = {
                    Button(onClick = onNewSameDifficulty, shape = RoundedCornerShape(12.dp)) {
                        Text(strings.playAgain, color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onBack) { Text(strings.backHome) }
                }
            )
        }

        // Game Over dialog (3 mistakes)
        if (game.isFailed) {
            AlertDialog(
                onDismissRequest = {},
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(strings.gameOverTitle, style = MaterialTheme.typography.headlineMedium)
                },
                text = {
                    Text("${strings.timeLabel}: ${SudokuEngine.formatTime(game.elapsedSeconds)}")
                },
                confirmButton = {
                    Button(onClick = onRestartGame, shape = RoundedCornerShape(12.dp)) {
                        Text(strings.restart, color = Color.White)
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = onNewSameDifficulty) { Text(strings.newGame) }
                        TextButton(onClick = onBack) { Text(strings.backHome) }
                    }
                }
            )
        }

        // Board Theme Quick Picker bottom sheet
        if (showThemeSheet) {
            ModalBottomSheet(
                onDismissRequest = { showThemeSheet = false },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(strings.boardTheme, style = MaterialTheme.typography.titleLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val items = listOf(
                            BoardTheme.CLASSIC to strings.themeClassic,
                            BoardTheme.SEPIA to strings.themeSepia,
                            BoardTheme.MINT to strings.themeMint,
                            BoardTheme.MIDNIGHT to strings.themeMidnight
                        )
                        items.forEach { (theme, label) ->
                            val selected = settings.boardTheme == theme
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .background(Color(theme.boardHex))
                                    .clickable {
                                        onSelectBoardTheme(theme)
                                    }
                                    .padding(vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "9",
                                    fontFamily = SerifFont,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(theme.userTextHex)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    color = Color(theme.givenTextHex),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    NumberSizeEditor(
                        scale = settings.numberSizeScale,
                        boardTheme = settings.boardTheme,
                        onScaleChange = onSelectNumberSize
                    )
                }
            }
        }
    }
}

@Composable
private fun SudokuGridContent(
    game: SudokuGameState,
    settings: AppSettings,
    activeHint: SmartHintResult?,
    highlightNumber: Int,
    completionFlashCells: Set<Int>,
    flashAlpha: Float,
    boardBg: Color,
    peerBg: Color,
    sameBg: Color,
    selectedBg: Color,
    gridLine: Color,
    boxLine: Color,
    givenColor: Color,
    userColor: Color,
    noteColor: Color,
    errorBg: Color,
    errorText: Color,
    onCellTap: (Int) -> Unit
) {
    val n = game.gridSize
    val b = game.boxSize
    val is16 = n == 16
    val sel = game.selectedIndex
    val sizeScale = settings.numberSizeScale.coerceIn(0.75f, 1.35f)
    val digitSp = (if (is16) 12.5f else 24f).let { (it * sizeScale).sp }
    val noteSp = (if (is16) 4.2f else 9f).let { (it * (0.85f + 0.15f * sizeScale)).sp }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            for (r in 0 until n) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    for (c in 0 until n) {
                        val idx = r * n + c
                        val value = game.values[idx]
                        val isGiven = game.puzzle[idx] != 0
                        val isError = idx in game.errorCells
                        val isSelected = sel == idx
                        val isSame = settings.highlightSameNumbers && highlightNumber > 0 && value == highlightNumber
                        val isPeer = settings.highlightPeer && sel != null && SudokuEngine.isSameUnit(sel, idx, n, b)
                        val isHintPrimary = activeHint != null && idx in activeHint.primaryCells
                        val isHintPeer = activeHint != null && idx in activeHint.highlightedCells
                        val isFlash = idx in completionFlashCells && flashAlpha > 0.02f

                        val cellBg = when {
                            isError -> errorBg
                            isHintPrimary -> AccentAmber.copy(alpha = 0.38f)
                            isSelected -> selectedBg
                            isSame -> sameBg
                            isHintPeer -> AccentMint.copy(alpha = 0.22f)
                            isPeer -> peerBg
                            else -> boardBg
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(cellBg)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onCellTap(idx) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isFlash) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(AccentGreen.copy(alpha = flashAlpha * 0.65f))
                                )
                            }
                            if (value != 0) {
                                Text(
                                    text = Difficulty.symbolFor(value, n),
                                    fontFamily = SerifFont,
                                    fontSize = digitSp,
                                    fontWeight = if (isSelected || isSame) FontWeight.SemiBold else FontWeight.Normal,
                                    color = when {
                                        isError -> errorText
                                        isGiven -> givenColor
                                        else -> userColor
                                    },
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                val mask = game.notes[idx]
                                if (mask != 0) {
                                    val elimSet = activeHint?.eliminations?.get(idx)?.toSet().orEmpty()
                                    val noteGridSize = b // 3x3 for 9x9, 4x4 for 16x16
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(if (is16) 0.5.dp else 1.5.dp)
                                    ) {
                                        for (nr in 0 until noteGridSize) {
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxWidth()
                                            ) {
                                                for (nc in 0 until noteGridSize) {
                                                    val d = nr * noteGridSize + nc + 1
                                                    val hasNote = (mask and (1 shl (d - 1))) != 0
                                                    val isElim = d in elimSet
                                                    val isMatchingNote = settings.highlightSameNumbers && highlightNumber == d
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .fillMaxHeight(),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (hasNote) {
                                                            Text(
                                                                text = Difficulty.symbolFor(d, n),
                                                                fontSize = noteSp,
                                                                fontFamily = SansFont,
                                                                fontWeight = if (isMatchingNote || isElim) FontWeight.Bold else FontWeight.Normal,
                                                                textDecoration = if (isElim) TextDecoration.LineThrough else TextDecoration.None,
                                                                color = when {
                                                                    isElim -> AccentRed
                                                                    isMatchingNote -> userColor
                                                                    else -> noteColor
                                                                },
                                                                lineHeight = noteSp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Crisp drawn grid & box divider lines (pixel-sharp on every screen density!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stepX = size.width / n
            val stepY = size.height / n
            val thinStroke = if (is16) 1f else 1.5f
            val thickStroke = if (is16) 2.8f else 3.8f
            for (i in 1 until n) {
                val isBox = (i % b == 0)
                val color = if (isBox) boxLine else gridLine
                val sw = if (isBox) thickStroke else thinStroke
                drawLine(color, Offset(stepX * i, 0f), Offset(stepX * i, size.height), strokeWidth = sw)
                drawLine(color, Offset(0f, stepY * i), Offset(size.width, stepY * i), strokeWidth = sw)
            }
        }
    }
}

@Composable
private fun GameToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean = true,
    active: Boolean = false,
    activeBg: Color = Color.Transparent,
    badgeText: String? = null,
    badgeColor: Color = BrandBlue,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) activeBg else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .size(27.dp)
            )
            if (badgeText != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-3).dp)
                        .background(badgeColor, RoundedCornerShape(50))
                        .padding(horizontal = 4.dp, vertical = 0.5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = SerifFont,
                fontSize = 11.sp
            ),
            color = tint,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NumberPadKey(
    label: String,
    remainingCount: Int?,
    isLocked: Boolean,
    boardTheme: BoardTheme,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val bg = when {
        isLocked -> Color(boardTheme.userTextHex)
        boardTheme.isDark -> Color(0xFF212B3B)
        else -> Color.White
    }
    val fg = if (isLocked) Color.White else Color(boardTheme.userTextHex)
    val countColor = if (isLocked) Color.White.copy(alpha = 0.85f) else if (boardTheme.isDark) Color(0xFFB5C0D0) else Color(0xFF333B46)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .shadow(4.dp, RoundedCornerShape(10.dp), ambientColor = Color(0x14000000))
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                fontFamily = SerifFont,
                fontSize = 27.sp,
                lineHeight = 28.sp,
                color = fg
            )
            if (remainingCount != null) {
                Text(
                    text = remainingCount.toString(),
                    fontFamily = SansFont,
                    fontSize = 10.sp,
                    color = countColor
                )
            }
        }
    }
}

@Composable
private fun SummaryStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
    }
}

/**
 * Finger-shaped endgame Auto Complete slider tab docked to the right screen edge.
 * Glides out smoothly over 500ms at ~1/4th of the screen width and triggers Auto Complete
 * on press/tap or a short pull to the left.
 */
@Composable
private fun AutoCompleteFingerSlider(
    visible: Boolean,
    label: String,
    accentColor: Color,
    isDarkTheme: Boolean,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    onTrigger: () -> Unit
) {
    val fingerShape = remember {
        RoundedCornerShape(
            topStartPercent = 50,
            bottomStartPercent = 50,
            topEndPercent = 0,
            bottomEndPercent = 0
        )
    }
    val gradientStart = if (isDarkTheme) Color(0xFF3B82F6) else accentColor
    val gradientEnd = if (isDarkTheme) Color(0xFF1D4ED8) else Color(0xFF1A4AC2)
    val rimColor = Color.White.copy(alpha = if (isDarkTheme) 0.28f else 0.42f)

    var dragOffsetPx by remember(visible) { mutableFloatStateOf(0f) }

    val pulseTransition = rememberInfiniteTransition(label = "autoCompletePulse")
    val iconPulse by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iconPulse"
    )

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(
            initialOffsetX = { fullWidth -> fullWidth + 32 },
            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(durationMillis = 360)),
        exit = slideOutHorizontally(
            targetOffsetX = { fullWidth -> fullWidth + 32 },
            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(durationMillis = 250))
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(dragOffsetPx.roundToInt(), 0) }
                .width(width)
                .height(height)
                .shadow(
                    elevation = 7.dp,
                    shape = fingerShape,
                    ambientColor = gradientStart.copy(alpha = 0.35f),
                    spotColor = gradientStart.copy(alpha = 0.45f)
                )
                .clip(fingerShape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(gradientStart, gradientEnd)
                    )
                )
                .border(width = 1.dp, color = rimColor, shape = fingerShape)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragOffsetPx < -24f) {
                                onTrigger()
                            }
                            dragOffsetPx = 0f
                        },
                        onDragCancel = { dragOffsetPx = 0f }
                    ) { _, dragAmount ->
                        dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(-44f, 0f)
                    }
                }
                .clickable(onClick = onTrigger)
                .padding(start = 7.dp, end = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Rounded fingertip cap highlight with sparkle icon
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = label.replace('\n', ' '),
                        tint = Color.White,
                        modifier = Modifier
                            .size(17.dp)
                            .scale(iconPulse)
                    )
                }

                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        lineHeight = 12.sp
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
