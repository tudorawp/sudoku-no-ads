package com.sudokunoads.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudokunoads.app.engine.PracticeChallenge
import com.sudokunoads.app.engine.PracticeEngine
import com.sudokunoads.app.engine.PracticeFeedback
import com.sudokunoads.app.engine.SmartHintEngine
import com.sudokunoads.app.engine.StrategiesCatalog
import com.sudokunoads.app.model.AppSettings
import com.sudokunoads.app.ui.components.ConfettiOverlay
import com.sudokunoads.app.ui.components.SoftCard
import com.sudokunoads.app.ui.components.TopBackBar
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.*

@Composable
fun StrategyPracticeScreen(
    strategyId: String,
    settings: AppSettings,
    solvedCount: Int,
    onBack: () -> Unit,
    onSolved: (String) -> Unit,
    onCorrectFeedback: () -> Unit,
    onErrorFeedback: () -> Unit,
    onWinFeedback: () -> Unit
) {
    val strings = LocalStrings.current
    val lesson = remember(strategyId) { StrategiesCatalog.lessons.firstOrNull { it.id == strategyId } }
    val boardTheme = settings.boardTheme

    var roundSeed by remember(strategyId) { mutableLongStateOf(System.nanoTime()) }
    val challenge: PracticeChallenge = remember(strategyId, roundSeed) {
        PracticeEngine.generateChallenge(strategyId, seed = roundSeed)
    }

    var selectedCell by remember(challenge) { mutableStateOf<Int?>(null) }
    var removedCands by remember(challenge) { mutableStateOf<Map<Int, Set<Int>>>(emptyMap()) }
    var placedCorrectCell by remember(challenge) { mutableStateOf<Int?>(null) }
    var mistakeCount by remember(challenge) { mutableIntStateOf(0) }
    var hintLevel by remember(challenge) { mutableIntStateOf(0) }
    var feedback by remember(challenge) { mutableStateOf<PracticeFeedback?>(null) }
    var isCompleted by remember(challenge) { mutableStateOf(false) }
    var confettiTrigger by remember(challenge) { mutableIntStateOf(0) }
    var showAllNotes by remember(challenge) { mutableStateOf(!challenge.isPlacement || strategyId in setOf("naked_single", "hidden_single")) }

    val bgColor = Color(boardTheme.bgHex)
    val boardBg = Color(boardTheme.boardHex)
    val givenColor = Color(boardTheme.givenTextHex)
    val userColor = Color(boardTheme.userTextHex)
    val noteColor = Color(boardTheme.noteTextHex)
    val lineColor = Color(boardTheme.gridLineHex)
    val boxLine = Color(boardTheme.boxLineHex)
    val sizeScale = settings.numberSizeScale.coerceIn(0.75f, 1.35f)
    val digitSp = (21f * sizeScale).sp
    val noteSp = (8.2f * (0.85f + 0.15f * sizeScale)).sp

    val title = lesson?.let { if (strings.isRo) it.titleRo else it.titleEn } ?: strategyId
    val eliminatedTotal = removedCands.values.sumOf { it.size }

    fun nextRound() {
        roundSeed = System.nanoTime() xor (solvedCount * 9973L + 31L)
    }

    fun handlePlacementDigit(digit: Int) {
        val cell = selectedCell ?: return
        if (isCompleted) return
        val res = PracticeEngine.evaluatePlacement(challenge, cell, digit)
        feedback = res
        if (res.isCorrect) {
            placedCorrectCell = cell
            isCompleted = true
            confettiTrigger++
            onWinFeedback()
            onSolved(strategyId)
        } else {
            mistakeCount++
            onErrorFeedback()
        }
    }

    fun handleEliminateDigit(digit: Int) {
        val cell = selectedCell ?: return
        if (isCompleted || challenge.board[cell] != 0) return
        val res = PracticeEngine.evaluateElimination(challenge, cell, digit, removedCands)
        feedback = res
        if (res.isCorrect) {
            val prevSet = removedCands[cell].orEmpty()
            if (digit !in prevSet) {
                val updated = removedCands.toMutableMap().apply { put(cell, prevSet + digit) }
                removedCands = updated
            }
            if (res.isCompleted) {
                isCompleted = true
                confettiTrigger++
                onWinFeedback()
                onSolved(strategyId)
            } else {
                onCorrectFeedback()
            }
        } else {
            mistakeCount++
            onErrorFeedback()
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
                .verticalScroll(rememberScrollState())
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TopBackBar(
                title = title,
                onBack = onBack,
                actions = {
                    if (solvedCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = AccentGreen.copy(alpha = 0.16f),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(14.dp))
                                Text(
                                    text = solvedCount.toString(),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = AccentGreen
                                )
                            }
                        }
                    }
                }
            )

            // Goal banner (clear objective without spoiling!)
            SoftCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                cornerRadius = 16.dp,
                elevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.practiceBtn} • 9×9",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!challenge.isPlacement) {
                                Text(
                                    text = "${strings.practiceFoundLabel}: $eliminatedTotal/${challenge.totalEliminationsCount}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = AccentGreen
                                )
                            }
                            Text(
                                text = "${strings.mistakes}: $mistakeCount",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (mistakeCount > 0) AccentRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = PracticeEngine.goalPrompt(challenge, strings.isRo),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Interactive 9x9 Practice Board with R1..R9 / C1..C9 axes!
            PracticeGridWithAxes(
                challenge = challenge,
                selectedCell = selectedCell,
                removedCands = removedCands,
                placedCorrectCell = placedCorrectCell,
                conflictCells = feedback?.takeIf { !it.isCorrect }?.conflictCells.orEmpty(),
                hintLevel = if (isCompleted) 3 else hintLevel,
                showAllNotes = showAllNotes,
                boardBg = boardBg,
                peerBg = Color(boardTheme.peerHex),
                givenColor = givenColor,
                userColor = userColor,
                noteColor = noteColor,
                lineColor = lineColor,
                boxLine = boxLine,
                digitSp = digitSp,
                noteSp = noteSp,
                onCellTap = { idx ->
                    if (!isCompleted) {
                        selectedCell = idx
                        if (feedback?.isCorrect == false) feedback = null
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
            )

            Spacer(Modifier.height(10.dp))

            // Feedback card (specific explanation for wrong moves OR celebration!)
            if (feedback != null) {
                val fb = feedback!!
                val cardBg = if (fb.isCorrect) Color(0xFFECFDF3) else Color(0xFFFEF2F2)
                val accent = if (fb.isCorrect) Color(0xFF15803D) else Color(0xFFDC2626)
                val bodyCol = if (fb.isCorrect) Color(0xFF14532D) else Color(0xFF7F1D1D)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .border(1.2.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (fb.isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (strings.isRo) fb.titleRo else fb.titleEn,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                                color = accent
                            )
                            Text(
                                text = if (strings.isRo) fb.messageRo else fb.messageEn,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                                color = bodyCol
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            } else if (hintLevel > 0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = PracticeEngine.progressiveHintText(challenge, hintLevel, strings.isRo),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // Action panel: Placement 1..9 keypad OR Elimination large candidate buttons!
            if (!isCompleted) {
                if (challenge.isPlacement) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (num in 1..9) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .shadow(3.dp, RoundedCornerShape(10.dp))
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (boardTheme.isDark) Color(0xFF212B3B) else Color.White)
                                    .clickable(enabled = selectedCell != null) { handlePlacementDigit(num) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = num.toString(),
                                    fontFamily = SerifFont,
                                    fontSize = 24.sp,
                                    color = if (selectedCell != null) userColor else userColor.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                } else {
                    // Thumb-friendly Elimination panel for the selected cell's real candidates!
                    SoftCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        cornerRadius = 16.dp,
                        elevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val sc = selectedCell
                            if (sc == null || challenge.board[sc] != 0) {
                                Text(
                                    text = strings.practiceSelectCell,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                val coord = SmartHintEngine.coordLabel(sc, 9)
                                val cands = PracticeEngine.maskToList(challenge.candidates[sc])
                                val removedHere = removedCands[sc].orEmpty()
                                Text(
                                    text = "${strings.practiceTapEliminate} $coord:",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
                                ) {
                                    cands.forEach { d ->
                                        val isRemoved = d in removedHere
                                        Surface(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(enabled = !isRemoved) { handleEliminateDigit(d) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isRemoved) Color(0xFFFEE2E2) else MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = d.toString(),
                                                    fontFamily = SerifFont,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 19.sp,
                                                    textDecoration = if (isRemoved) TextDecoration.LineThrough else TextDecoration.None,
                                                    color = if (isRemoved) AccentRed else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Button(
                    onClick = { nextRound() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.practiceNewBoard, style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
            }

            Spacer(Modifier.height(12.dp))

            // Secondary toolbar: Notes toggle | Hint (1..3) | New Board
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (challenge.isPlacement) {
                    FilledTonalButton(
                        onClick = { showAllNotes = !showAllNotes },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.practiceShowNotes, fontSize = 12.sp, maxLines = 1)
                    }
                }
                FilledTonalButton(
                    onClick = { if (hintLevel < 3) hintLevel++ },
                    enabled = !isCompleted && hintLevel < 3,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${strings.practiceHintBtn} (${hintLevel}/3)", fontSize = 12.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { nextRound() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.practiceNewBoard, fontSize = 12.sp, maxLines = 1)
                }
            }
        }

        ConfettiOverlay(triggerKey = confettiTrigger)
    }
}

@Composable
private fun PracticeGridWithAxes(
    challenge: PracticeChallenge,
    selectedCell: Int?,
    removedCands: Map<Int, Set<Int>>,
    placedCorrectCell: Int?,
    conflictCells: Set<Int>,
    hintLevel: Int,
    showAllNotes: Boolean,
    boardBg: Color,
    peerBg: Color,
    givenColor: Color,
    userColor: Color,
    noteColor: Color,
    lineColor: Color,
    boxLine: Color,
    digitSp: androidx.compose.ui.unit.TextUnit,
    noteSp: androidx.compose.ui.unit.TextUnit,
    onCellTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pivotPurple = Color(0xFF7C3AED)
    val patternBlue = Color(0xFF1D5EE0)
    val elimRed = Color(0xFFDC2626)
    val successGreen = Color(0xFF15803D)

    val showUnitHint = hintLevel >= 1
    val showPatternHint = hintLevel >= 2
    val showAnswerHint = hintLevel >= 3

    Column(modifier = modifier) {
        // C1..C9 header
        Row(modifier = Modifier.fillMaxWidth().padding(start = 18.dp, bottom = 2.dp)) {
            for (c in 0 until 9) {
                val active = showUnitHint && (
                    (challenge.unitHintType == "col" && challenge.unitHintIndex == c) ||
                        (!challenge.isPlacement && challenge.strategyId in setOf("x_wing", "swordfish", "jellyfish") && c in challenge.patternCols)
                    )
                Text(
                    text = "C${c + 1}",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 9.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) patternBlue else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // R1..R9 axis
            Column(modifier = Modifier.width(18.dp).aspectRatio(1f / 9f)) {
                for (r in 0 until 9) {
                    val active = showUnitHint && (
                        (challenge.unitHintType == "row" && challenge.unitHintIndex == r) ||
                            (!challenge.isPlacement && challenge.strategyId in setOf("x_wing", "swordfish", "jellyfish") && r in challenge.patternRows)
                        )
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "R${r + 1}",
                            fontSize = 8.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) patternBlue else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            // 9x9 Interactive Board
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(boardBg)
                    .border(2.dp, boxLine, RoundedCornerShape(6.dp))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    for (r in 0 until 9) {
                        val br = r / 3
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            for (c in 0 until 9) {
                                val idx = r * 9 + c
                                val bx = br * 3 + (c / 3)
                                val givenVal = challenge.board[idx]
                                val isPlaced = placedCorrectCell == idx
                                val isSelected = selectedCell == idx
                                val isConflict = idx in conflictCells
                                val isPivot = showPatternHint && challenge.pivotCell == idx
                                val isPattern = showPatternHint && idx in challenge.patternCells
                                val isHintTarget = showAnswerHint && (
                                    (challenge.isPlacement && challenge.targetCell == idx) ||
                                        (!challenge.isPlacement && idx in challenge.requiredEliminations.keys)
                                    )
                                val inHintUnit = showUnitHint && (
                                    (challenge.unitHintType == "row" && challenge.unitHintIndex == r) ||
                                        (challenge.unitHintType == "col" && challenge.unitHintIndex == c) ||
                                        (challenge.unitHintType == "box" && challenge.unitHintIndex == bx)
                                    )
                                val isPeerOfSel = selectedCell != null &&
                                    (selectedCell / 9 == r || selectedCell % 9 == c ||
                                        ((selectedCell / 9) / 3 == br && (selectedCell % 9) / 3 == c / 3))

                                val bg = when {
                                    isPlaced -> Color(0xFFDCFCE7)
                                    isConflict -> Color(0xFFFEE2E2)
                                    isSelected -> Color(0xFF93B8FA)
                                    isPivot -> Color(0xFFEDE9FE)
                                    isHintTarget -> Color(0xFFFEF3C7)
                                    isPattern -> Color(0xFFDBEAFE)
                                    inHintUnit -> Color(0xFFEAF1FF)
                                    isPeerOfSel -> peerBg
                                    else -> boardBg
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(bg)
                                        .then(
                                            when {
                                                isConflict -> Modifier.border(1.8.dp, elimRed)
                                                isPivot -> Modifier.border(1.8.dp, pivotPurple)
                                                isPattern -> Modifier.border(1.4.dp, patternBlue)
                                                isHintTarget -> Modifier.border(1.8.dp, Color(0xFFD97706))
                                                else -> Modifier
                                            }
                                        )
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { onCellTap(idx) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isPlaced && challenge.targetValue != null) {
                                        Text(
                                            text = challenge.targetValue.toString(),
                                            fontFamily = SerifFont,
                                            fontSize = digitSp,
                                            fontWeight = FontWeight.Bold,
                                            color = successGreen
                                        )
                                    } else if (givenVal != 0) {
                                        val highlightGiven = showUnitHint && challenge.strategyId == "cross_hatching" && givenVal == challenge.targetValue
                                        Text(
                                            text = givenVal.toString(),
                                            fontFamily = SerifFont,
                                            fontSize = digitSp,
                                            fontWeight = if (highlightGiven) FontWeight.Bold else FontWeight.Normal,
                                            color = if (highlightGiven) patternBlue else givenColor
                                        )
                                    } else if (showAllNotes) {
                                        val mask = challenge.candidates[idx]
                                        val remSet = removedCands[idx].orEmpty()
                                        Column(modifier = Modifier.fillMaxSize().padding(0.5.dp)) {
                                            for (nr in 0 until 3) {
                                                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                                    for (nc in 0 until 3) {
                                                        val d = nr * 3 + nc + 1
                                                        val present = (mask and (1 shl (d - 1))) != 0
                                                        val isRemoved = d in remSet
                                                        val emphasize = showUnitHint && challenge.focusDigit == d
                                                        val isAnswerElim = showAnswerHint && d in challenge.requiredEliminations[idx].orEmpty() && !isRemoved
                                                        Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                                            if (present) {
                                                                Text(
                                                                    text = d.toString(),
                                                                    fontSize = noteSp,
                                                                    lineHeight = noteSp,
                                                                    fontWeight = if (emphasize || isRemoved || isAnswerElim) FontWeight.ExtraBold else FontWeight.Normal,
                                                                    textDecoration = if (isRemoved) TextDecoration.LineThrough else TextDecoration.None,
                                                                    color = when {
                                                                        isRemoved -> elimRed
                                                                        isAnswerElim -> Color(0xFFB45309)
                                                                        emphasize -> patternBlue
                                                                        else -> noteColor
                                                                    }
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

                // Crisp grid lines + optional Pivot->Wing connectors on hint level >= 2
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cw = size.width / 9f
                    val ch = size.height / 9f
                    for (i in 1 until 9) {
                        val isBox = i % 3 == 0
                        val col = if (isBox) boxLine else lineColor
                        val sw = if (isBox) 3.8f else 1.2f
                        drawLine(col, Offset(cw * i, 0f), Offset(cw * i, size.height), strokeWidth = sw)
                        drawLine(col, Offset(0f, ch * i), Offset(size.width, ch * i), strokeWidth = sw)
                    }
                    if (showPatternHint && challenge.pivotCell != null) {
                        val p = challenge.pivotCell
                        val px = (p % 9 + 0.5f) * cw
                        val py = (p / 9 + 0.5f) * ch
                        for (w in challenge.patternCells - p) {
                            drawLine(
                                color = pivotPurple.copy(alpha = 0.55f),
                                start = Offset(px, py),
                                end = Offset((w % 9 + 0.5f) * cw, (w / 9 + 0.5f) * ch),
                                strokeWidth = 4f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }
    }
}
