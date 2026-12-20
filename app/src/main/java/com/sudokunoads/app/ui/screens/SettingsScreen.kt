package com.sudokunoads.app.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudokunoads.app.model.AppLanguage
import com.sudokunoads.app.model.AppSettings
import com.sudokunoads.app.model.ThemeMode
import com.sudokunoads.app.ui.components.EditorialSwitch
import com.sudokunoads.app.ui.components.NumberSizeEditor
import com.sudokunoads.app.ui.components.SoftCard
import com.sudokunoads.app.ui.components.TopBackBar
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.theme.SerifFont

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onBack: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenBasicRules: () -> Unit,
    onOpenStrategies: () -> Unit,
    onOpenHelpCenter: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current

    var showLangDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showSizeDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        TopBackBar(title = strings.settings, onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Card 1: Statistics, Basic Rules, Strategies (NO "Get Premium"!)
            SoftCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, elevation = 3.dp) {
                SettingsNavRow(Icons.Rounded.Leaderboard, strings.statistics, onClick = onOpenStatistics)
                SettingsDivider()
                SettingsNavRow(Icons.AutoMirrored.Outlined.MenuBook, strings.basicRules, onClick = onOpenBasicRules)
                SettingsDivider()
                SettingsNavRow(Icons.Outlined.AutoStories, strings.strategies, onClick = onOpenStrategies)
            }

            // Card 2: Language, Dark Mode, Audio, Vibration (NO Push Notifications!)
            SoftCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, elevation = 3.dp) {
                val langValue = when (settings.language) {
                    AppLanguage.AUTO -> strings.langAuto
                    AppLanguage.EN -> strings.langEn
                    AppLanguage.RO -> strings.langRo
                }
                SettingsNavRow(Icons.Rounded.Language, strings.language, trailingText = langValue) {
                    showLangDialog = true
                }
                SettingsDivider()
                val themeValue = when (settings.themeMode) {
                    ThemeMode.LIGHT -> strings.modeLight
                    ThemeMode.DARK -> strings.modeDark
                    ThemeMode.SYSTEM -> strings.modeSystem
                }
                SettingsNavRow(Icons.Rounded.Contrast, strings.darkMode, trailingText = themeValue) {
                    showThemeDialog = true
                }
                SettingsDivider()
                SettingsNavRow(
                    Icons.Rounded.FormatSize,
                    strings.numberSize,
                    trailingText = "${(settings.numberSizeScale * 100f).toInt()}%"
                ) {
                    showSizeDialog = true
                }
                SettingsDivider()
                SettingsToggleRow(Icons.AutoMirrored.Rounded.VolumeUp, strings.audioEffect, null, settings.audioEffect) {
                    onUpdateSettings(settings.copy(audioEffect = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.Vibration, strings.vibration, null, settings.vibration) {
                    onUpdateSettings(settings.copy(vibration = it))
                }
            }

            // Card 3: All Sudoku gameplay toggles from screenshots 04–07 (NO Tournament!)
            SoftCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, elevation = 3.dp) {
                SettingsToggleRow(Icons.Rounded.Timer, strings.timer, strings.timerDesc, settings.timerEnabled) {
                    onUpdateSettings(settings.copy(timerEnabled = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Outlined.Cancel, strings.mistakeLimit, strings.mistakeLimitDesc, settings.mistakeLimit) {
                    onUpdateSettings(settings.copy(mistakeLimit = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.TouchApp, strings.numberFirst, strings.numberFirstDesc, settings.numberFirst) {
                    onUpdateSettings(settings.copy(numberFirst = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.GridView, strings.highlightPeer, strings.highlightPeerDesc, settings.highlightPeer) {
                    onUpdateSettings(settings.copy(highlightPeer = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.FilterFrames, strings.highlightSame, strings.highlightSameDesc, settings.highlightSameNumbers) {
                    onUpdateSettings(settings.copy(highlightSameNumbers = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.AutoFixOff, strings.autoRemoveNotes, strings.autoRemoveNotesDesc, settings.autoRemoveNotes) {
                    onUpdateSettings(settings.copy(autoRemoveNotes = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.FastForward, strings.autoSelectNext, strings.autoSelectNextDesc, settings.autoSelectNextNumber) {
                    onUpdateSettings(settings.copy(autoSelectNextNumber = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.Bolt, strings.autoComplete, strings.autoCompleteDesc, settings.autoComplete) {
                    onUpdateSettings(settings.copy(autoComplete = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.PieChart, strings.completionRate, strings.completionRateDesc, settings.puzzleCompletionRate) {
                    onUpdateSettings(settings.copy(puzzleCompletionRate = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.Scoreboard, strings.showScore, strings.showScoreDesc, settings.showScore) {
                    onUpdateSettings(settings.copy(showScore = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.AddCircleOutline, strings.animatedScoring, strings.animatedScoringDesc, settings.animatedScoring) {
                    onUpdateSettings(settings.copy(animatedScoring = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.ViewModule, strings.completionAnim, strings.completionAnimDesc, settings.completionAnimation) {
                    onUpdateSettings(settings.copy(completionAnimation = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.Celebration, strings.midGameBoost, strings.midGameBoostDesc, settings.midGameBoostAnimation) {
                    onUpdateSettings(settings.copy(midGameBoostAnimation = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Outlined.OfflineBolt, strings.lightningMode, strings.lightningModeDesc, settings.lightningModeDefault) {
                    onUpdateSettings(settings.copy(lightningModeDefault = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Rounded.FormatListNumbered, strings.remainingNumbers, strings.remainingNumbersDesc, settings.remainingNumbers) {
                    onUpdateSettings(settings.copy(remainingNumbers = it))
                }
                SettingsDivider()
                SettingsToggleRow(Icons.Outlined.Lightbulb, strings.smartHint, strings.smartHintDesc, settings.smartHint) {
                    onUpdateSettings(settings.copy(smartHint = it))
                }
            }

            // Card 4: Help, About, Share, Quit (NO Facebook, NO Log out, NO Privacy ad-consent!)
            SoftCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, elevation = 3.dp) {
                SettingsNavRow(Icons.AutoMirrored.Outlined.HelpOutline, strings.helpCenter, onClick = onOpenHelpCenter)
                SettingsDivider()
                SettingsNavRow(Icons.Outlined.Info, strings.about, onClick = onOpenAbout)
                SettingsDivider()
                SettingsNavRow(Icons.Rounded.IosShare, strings.shareWithFriends) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Sudoku + Arrows GO! — 100% Offline, Zero Ads!")
                    }
                    runCatching { context.startActivity(Intent.createChooser(intent, strings.share)) }
                }
                SettingsDivider()
                SettingsNavRow(Icons.Rounded.PowerSettingsNew, strings.quit) {
                    (context as? Activity)?.finish()
                }
            }
        }
    }

    if (showLangDialog) {
        AlertDialog(
            onDismissRequest = { showLangDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(strings.language, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    listOf(
                        AppLanguage.AUTO to strings.langAuto,
                        AppLanguage.EN to strings.langEn,
                        AppLanguage.RO to strings.langRo
                    ).forEach { (lang, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings(settings.copy(language = lang))
                                    showLangDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.language == lang, onClick = null)
                            Spacer(Modifier.width(10.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLangDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showSizeDialog) {
        AlertDialog(
            onDismissRequest = { showSizeDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(strings.numberSize, style = MaterialTheme.typography.titleLarge) },
            text = {
                NumberSizeEditor(
                    scale = settings.numberSizeScale,
                    boardTheme = settings.boardTheme,
                    onScaleChange = { newScale ->
                        onUpdateSettings(settings.copy(numberSizeScale = newScale))
                    }
                )
            },
            confirmButton = {
                Button(onClick = { showSizeDialog = false }) { Text(strings.gotIt, color = androidx.compose.ui.graphics.Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { onUpdateSettings(settings.copy(numberSizeScale = 1.0f)) }) {
                    Text(strings.resetDefault)
                }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(strings.darkMode, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    listOf(
                        ThemeMode.LIGHT to strings.modeLight,
                        ThemeMode.DARK to strings.modeDark,
                        ThemeMode.SYSTEM to strings.modeSystem
                    ).forEach { (mode, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings(settings.copy(themeMode = mode))
                                    showThemeDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.themeMode == mode, onClick = null)
                            Spacer(Modifier.width(10.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 0.8.dp,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(23.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.5.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SerifFont),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 4.dp)
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    description: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(23.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.5.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!description.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = SerifFont,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        EditorialSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
