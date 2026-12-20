package com.sudokunoads.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudokunoads.app.data.AppRepository
import com.sudokunoads.app.engine.SudokuEngine
import com.sudokunoads.app.model.*
import com.sudokunoads.app.ui.components.*
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    profile: PlayerProfile,
    activeGame: SudokuGameState?,
    stats: Map<Difficulty, DifficultyStats>,
    dailyCompletedToday: Boolean,
    isGenerating: Boolean,
    onContinueGame: () -> Unit,
    onStartNewGame: (Difficulty) -> Unit,
    onOpenDailyChallenge: () -> Unit,
    onOpenArrows: () -> Unit,
    onOpenHowToPlay: () -> Unit,
    onClaimDailyGift: () -> Unit
) {
    val strings = LocalStrings.current
    var showNewGameSheet by remember { mutableStateOf(false) }
    var showGiftDialog by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val todayKey = remember { AppRepository.todayKey() }
    val giftClaimedToday = profile.lastDailyGiftDate == todayKey
    val dateLabel = remember(strings.isRo) {
        val loc = if (strings.isRo) Locale.forLanguageTag("ro") else Locale.ENGLISH
        today.format(DateTimeFormatter.ofPattern("MMM d", loc)).replaceFirstChar { it.uppercase() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top status strip: Calendar, Brain Score, Coins, Daily Streak (matches screenshot 01)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillBadge(
                icon = Icons.Rounded.CalendarToday,
                iconTint = MaterialTheme.colorScheme.primary,
                text = today.dayOfMonth.toString(),
                showDot = !dailyCompletedToday,
                onClick = onOpenDailyChallenge
            )
            Spacer(Modifier.width(8.dp))
            PillBadge(
                icon = Icons.Rounded.Psychology,
                iconTint = AccentMint,
                text = profile.brainScore.toString()
            )
            Spacer(Modifier.weight(1f))
            PillBadge(
                icon = Icons.Rounded.MonetizationOn,
                iconTint = AccentAmber,
                text = profile.coins.toString()
            )
            Spacer(Modifier.width(8.dp))
            PillBadge(
                icon = Icons.Rounded.LocalFireDepartment,
                iconTint = if (profile.dailyStreak > 0) Color(0xFFFF7043) else Color(0xFF9EA7B3),
                text = profile.dailyStreak.toString(),
                onClick = onOpenDailyChallenge
            )
        }

        Spacer(Modifier.height(6.dp))

        // Clean 2-card hero row: Daily Challenge + Arrows GO! (ZERO events/tournaments!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Daily Challenge card
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(216.dp)
                    .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x160E274A))
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.verticalGradient(listOf(DailyCardTop, DailyCardBottom)))
                    .clickable(onClick = onOpenDailyChallenge)
                    .padding(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = strings.dailyChallenge,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = SerifFont,
                            fontSize = 12.sp
                        ),
                        color = Color(0xFF6B7785)
                    )
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp),
                        color = Color(0xFF1F2733)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        TrophyIllustration(
                            modifier = Modifier
                                .size(92.dp)
                                .align(Alignment.Center)
                        )
                        if (dailyCompletedToday) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = AccentGreen,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(22.dp)
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        shadowElevation = 2.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (dailyCompletedToday) strings.dailySolvedToday else strings.play,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                                color = if (dailyCompletedToday) AccentGreen else BrandBlue
                            )
                        }
                    }
                }
            }

            // Arrows GO! permanent algorithmic game card (NOT labeled as an Event!)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(216.dp)
                    .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x1E7B4300))
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.verticalGradient(listOf(ArrowsCardTop, ArrowsCardBottom)))
                    .clickable(onClick = onOpenArrows)
                    .padding(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = strings.arrowsSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = SerifFont,
                            fontSize = 12.sp
                        ),
                        color = Color(0xFFFEF5E7)
                    )
                    Text(
                        text = strings.arrowsGo,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ArrowsCardIllustration(modifier = Modifier.size(96.dp))
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0x8A4E3B25)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = strings.start,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Daily Gift box row (matching screenshot 01's left floating gift box)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (!giftClaimedToday) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onClaimDailyGift()
                            showGiftDialog = true
                        }
                        .padding(4.dp)
                ) {
                    GiftBoxIcon(modifier = Modifier.size(46.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFF6D55C),
                        modifier = Modifier.offset(y = (-6).dp)
                    ) {
                        Text(
                            text = strings.claim,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = SerifFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = Color(0xFF3E3114),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            // Subtle offline ad-free trust badge
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = strings.offlineBadge,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Main Hero Title
        Text(
            text = strings.classicSudoku,
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(14.dp))

        // "? How to Play" pill chip
        Surface(
            modifier = Modifier
                .shadow(4.dp, RoundedCornerShape(50), ambientColor = Color(0x12000000))
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onOpenHowToPlay),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(50)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = strings.howToPlay,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(Modifier.height(34.dp))

        // Primary CTAs: Continue + New Game (matches screenshot 01!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (activeGame != null && !activeGame.isCompleted && !activeGame.isFailed) {
                Button(
                    onClick = onContinueGame,
                    enabled = !isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .shadow(10.dp, RoundedCornerShape(18.dp), ambientColor = Color(0x381D5EE0)),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = strings.continueBtn,
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                            color = Color.White
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${SudokuEngine.formatTime(activeGame.elapsedSeconds)} - ${strings.difficultyName(activeGame.difficulty)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .shadow(6.dp, RoundedCornerShape(18.dp), ambientColor = Color(0x16000000))
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = !isGenerating) { showNewGameSheet = true },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isGenerating) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = strings.generatingPuzzle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Text(
                            text = strings.newGame,
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    // New Game Modal Bottom Sheet (matches screenshot 02 faithfully!)
    if (showNewGameSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showNewGameSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = strings.newGame,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                val mainTiers = listOf(
                    Difficulty.BEGINNER,
                    Difficulty.EASY,
                    Difficulty.MEDIUM,
                    Difficulty.HARD,
                    Difficulty.EXPERT,
                    Difficulty.EXTREME
                )
                mainTiers.forEach { diff ->
                    val ds = stats[diff] ?: DifficultyStats()
                    val isCurrent = activeGame?.difficulty == diff && !activeGame.isCompleted && !activeGame.isFailed
                    DifficultySheetRow(
                        difficulty = diff,
                        label = strings.difficultyName(diff),
                        diffStats = ds,
                        highlighted = isCurrent,
                        onClick = {
                            showNewGameSheet = false
                            onStartNewGame(diff)
                        }
                    )
                }

                // Bottom 2-column row: Fast | 16x16 (matches screenshot 02!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CompactModeTile(
                        emoji = Difficulty.FAST.emoji,
                        title = strings.difficultyName(Difficulty.FAST),
                        subtitle = strings.fastModeNote,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showNewGameSheet = false
                            onStartNewGame(Difficulty.FAST)
                        }
                    )
                    CompactModeTile(
                        emoji = Difficulty.HEX_16.emoji,
                        title = strings.difficultyName(Difficulty.HEX_16),
                        subtitle = strings.hexModeNote,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showNewGameSheet = false
                            onStartNewGame(Difficulty.HEX_16)
                        }
                    )
                }
            }
        }
    }

    if (showGiftDialog) {
        AlertDialog(
            onDismissRequest = { showGiftDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(strings.dailyGiftTitle, style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Text(strings.dailyGiftMsg, style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = {
                Button(onClick = { showGiftDialog = false }) {
                    Text(strings.gotIt)
                }
            }
        )
    }
}

@Composable
private fun DifficultySheetRow(
    difficulty: Difficulty,
    label: String,
    diffStats: DifficultyStats,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        elevation = 3.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = difficulty.emoji, fontSize = 23.sp)
            Spacer(Modifier.width(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (highlighted) Color(0xFF4C5563) else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "Lv${diffStats.level}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    ),
                    color = if (highlighted) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            when {
                diffStats.trophyEarned -> {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = AccentAmber,
                        modifier = Modifier.size(22.dp)
                    )
                }
                diffStats.starsProgress > 0 -> {
                    Column(horizontalAlignment = Alignment.End) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = AccentAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${diffStats.starsProgress}/60",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        LinearProgressIndicator(
                            progress = { (diffStats.starsProgress / 60f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .width(64.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactModeTile(
    emoji: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SoftCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        elevation = 3.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = emoji, fontSize = 23.sp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
