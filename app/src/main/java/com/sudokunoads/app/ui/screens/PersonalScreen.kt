package com.sudokunoads.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudokunoads.app.engine.SudokuEngine
import com.sudokunoads.app.model.*
import com.sudokunoads.app.ui.components.PillBadge
import com.sudokunoads.app.ui.components.PlayerAvatar
import com.sudokunoads.app.ui.components.SoftCard
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.*

private enum class StatsModeTab { CLASSIC, DAILY, ARROWS }

@Composable
fun PersonalScreen(
    profile: PlayerProfile,
    stats: Map<Difficulty, DifficultyStats>,
    dailyCompletedCount: Int,
    dailyPerfectWins: Int,
    dailyBestTime: Int?,
    arrowsStats: ArrowsStats,
    onUpdateProfileName: (String) -> Unit,
    onCycleAvatar: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current

    var activeTab by remember { mutableStateOf(StatsModeTab.CLASSIC) }
    var selectedDifficulty by remember { mutableStateOf(Difficulty.HARD) }
    var showEditName by remember { mutableStateOf(false) }
    var draftName by remember(profile.name) { mutableStateOf(profile.name) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        // Top bar matching screenshot 03 (NO Crown/Premium!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillBadge(
                icon = Icons.Rounded.Psychology,
                iconTint = AccentMint,
                text = profile.brainScore.toString()
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenFavorites) {
                Icon(
                    imageVector = Icons.Rounded.StarOutline,
                    contentDescription = strings.favorites,
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                    modifier = Modifier.size(27.dp)
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = strings.settings,
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                    modifier = Modifier.size(27.dp)
                )
            }
        }

        // Avatar + Profile Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerAvatar(
                index = profile.avatarIndex,
                name = profile.name,
                size = 68.dp,
                onClick = onCycleAvatar
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            draftName = profile.name
                            showEditName = true
                        }
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = strings.editName,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${strings.sudokuTime} : ${SudokuEngine.formatTotalHours(profile.totalPlayTimeSeconds)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = SerifFont, fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = strings.offlineBadge,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Clean mode tabs (NO Event, NO Tournament!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            ModeUnderlineTab(
                text = strings.personalClassic,
                selected = activeTab == StatsModeTab.CLASSIC,
                onClick = { activeTab = StatsModeTab.CLASSIC }
            )
            ModeUnderlineTab(
                text = strings.personalDaily,
                selected = activeTab == StatsModeTab.DAILY,
                onClick = { activeTab = StatsModeTab.DAILY }
            )
            ModeUnderlineTab(
                text = strings.personalArrows,
                selected = activeTab == StatsModeTab.ARROWS,
                onClick = { activeTab = StatsModeTab.ARROWS }
            )
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            thickness = 1.dp,
            modifier = Modifier.padding(horizontal = 18.dp)
        )

        Spacer(Modifier.height(14.dp))

        when (activeTab) {
            StatsModeTab.CLASSIC -> {
                // Scrollable difficulty filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Difficulty.entries.forEach { d ->
                        val selected = selectedDifficulty == d
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedDifficulty = d },
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        ) {
                            Text(
                                text = strings.difficultyName(d),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = SerifFont,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 14.sp
                                ),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                val ds = stats[selectedDifficulty] ?: DifficultyStats()
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatRowCard(Icons.Rounded.GridOn, strings.gamesWon, ds.gamesWon.toString())
                    StatRowCard(Icons.Outlined.ThumbUp, strings.perfectWins, ds.perfectWins.toString())
                    StatRowCard(Icons.Outlined.Flag, strings.bestWinStreak, ds.bestWinStreak.toString())
                    StatRowCard(
                        Icons.Rounded.Schedule,
                        strings.bestTime,
                        ds.bestTimeSeconds?.let { SudokuEngine.formatTime(it) } ?: "--:--"
                    )
                }

                Spacer(Modifier.height(22.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    SharePillButton {
                        val msg = strings.shareMsgStats.format(
                            ds.gamesWon,
                            ds.perfectWins,
                            ds.bestWinStreak,
                            ds.bestTimeSeconds?.let { SudokuEngine.formatTime(it) } ?: "--:--"
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, msg)
                        }
                        runCatching { context.startActivity(Intent.createChooser(intent, strings.share)) }
                    }
                }
            }

            StatsModeTab.DAILY -> {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatRowCard(Icons.Rounded.CalendarMonth, strings.gamesWon, dailyCompletedCount.toString())
                    StatRowCard(Icons.Outlined.ThumbUp, strings.perfectWins, dailyPerfectWins.toString())
                    StatRowCard(Icons.Rounded.LocalFireDepartment, strings.bestWinStreak, profile.dailyStreak.toString())
                    StatRowCard(
                        Icons.Rounded.Schedule,
                        strings.bestTime,
                        dailyBestTime?.let { SudokuEngine.formatTime(it) } ?: "--:--"
                    )
                }
            }

            StatsModeTab.ARROWS -> {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatRowCard(Icons.AutoMirrored.Rounded.AltRoute, strings.levelsDone, arrowsStats.levelsCompleted.toString())
                    StatRowCard(Icons.Rounded.ViewInAr, strings.arrows3DDone, arrowsStats.completed3DLevels.size.toString())
                    StatRowCard(Icons.Outlined.ThumbUp, strings.perfectWins, arrowsStats.perfectLevels.toString())
                    StatRowCard(Icons.Rounded.LockOpen, strings.unlockedUpTo, arrowsStats.maxLevelUnlocked.toString())
                    StatRowCard(Icons.Rounded.Schedule, strings.totalTime, SudokuEngine.formatTotalHours(arrowsStats.totalPlayTimeSeconds))
                }
            }
        }
    }

    if (showEditName) {
        AlertDialog(
            onDismissRequest = { showEditName = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(strings.editName, style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { if (it.length <= 20) draftName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val trimmed = draftName.trim().ifBlank { "Player" }
                    onUpdateProfileName(trimmed)
                    showEditName = false
                }) {
                    Text(strings.save, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditName = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun ModeUnderlineTab(text: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                fontSize = 17.sp
            ),
            color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 74.dp else 0.dp)
                .height(2.5.dp)
                .background(if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent)
        )
    }
}

@Composable
private fun StatRowCard(icon: ImageVector, label: String, value: String) {
    SoftCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, elevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SharePillButton(onClick: () -> Unit) {
    val strings = LocalStrings.current
    Surface(
        modifier = Modifier
            .shadow(4.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.IosShare,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = strings.share,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
