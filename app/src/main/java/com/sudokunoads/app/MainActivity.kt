package com.sudokunoads.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sudokunoads.app.data.AppRepository
import com.sudokunoads.app.engine.SmartHintEngine
import com.sudokunoads.app.engine.SudokuEngine
import com.sudokunoads.app.model.*
import com.sudokunoads.app.ui.components.EditorialBottomBar
import com.sudokunoads.app.ui.feedback.FeedbackManager
import com.sudokunoads.app.ui.i18n.LocalStrings
import com.sudokunoads.app.ui.i18n.resolveStrings
import com.sudokunoads.app.ui.screens.*
import com.sudokunoads.app.ui.theme.SudokuNoAdsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SudokuAppRoot()
        }
    }
}

@Composable
private fun SudokuAppRoot() {
    val context = LocalContext.current
    val repo = remember { AppRepository(context) }
    val feedback = remember { FeedbackManager(context) }
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf(repo.loadSettings()) }
    var profile by remember { mutableStateOf(repo.loadProfile()) }
    var stats by remember { mutableStateOf(repo.loadAllStats()) }
    var dailyCompletedDates by remember { mutableStateOf(repo.loadDailyCompletedDates()) }
    var dailyBestTime by remember { mutableStateOf(repo.loadDailyBestTime()) }
    var dailyPerfectWins by remember { mutableStateOf(repo.loadDailyPerfectWins()) }
    var arrowsStats by remember { mutableStateOf(repo.loadArrowsStats()) }
    var savedArrows2D by remember { mutableStateOf(repo.loadActiveArrows2D()) }
    var savedArrows3D by remember { mutableStateOf(repo.loadActiveArrows3D()) }
    var favorites by remember { mutableStateOf(repo.loadFavorites()) }
    var practiceCounts by remember { mutableStateOf(repo.loadPracticeCounts()) }
    var activeGame by remember { mutableStateOf(repo.loadActiveGame()) }

    val backStack = remember { mutableStateListOf<AppRoute>(AppRoute.Main(BottomTab.HOME)) }
    val currentRoute = backStack.last()

    var isGenerating by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var isAutoCompleting by remember { mutableStateOf(false) }
    var autoCompleteJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var activeHint by remember { mutableStateOf<SmartHintResult?>(null) }
    var completionFlashCells by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var scorePopEvent by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var scorePopCounter by remember { mutableIntStateOf(0) }
    var confettiTrigger by remember { mutableIntStateOf(0) }
    var bannerMessage by remember { mutableStateOf<String?>(null) }

    val strings = remember(settings.language) { resolveStrings(settings.language) }
    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    fun navigateTo(route: AppRoute) {
        if (backStack.lastOrNull() != route) backStack.add(route)
    }

    fun popBack() {
        if (backStack.size > 1) {
            val popped = backStack.removeAt(backStack.lastIndex)
            if (popped is AppRoute.SudokuGame) {
                autoCompleteJob?.cancel()
                isAutoCompleting = false
                isPaused = false
                activeHint = null
                repo.saveActiveGame(activeGame)
            }
        }
    }

    fun updateSettings(updated: AppSettings) {
        settings = updated
        repo.saveSettings(updated)
    }

    fun updateProfile(updated: PlayerProfile) {
        profile = updated
        repo.saveProfile(updated)
    }

    fun showBanner(msg: String) {
        bannerMessage = msg
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(2100L)
            bannerMessage = null
        }
    }

    // Active game 1-second timer (only ticks while SudokuGame screen is visible, unpaused, playing!)
    LaunchedEffect(currentRoute, isPaused, isAutoCompleting, activeGame?.isCompleted, activeGame?.isFailed) {
        val g = activeGame
        if (currentRoute is AppRoute.SudokuGame && !isPaused && !isAutoCompleting && g != null && !g.isCompleted && !g.isFailed) {
            while (true) {
                delay(1000L)
                val curr = activeGame ?: break
                if (curr.isCompleted || curr.isFailed) break
                val ticked = curr.copy(elapsedSeconds = curr.elapsedSeconds + 1)
                activeGame = ticked
                if (ticked.elapsedSeconds % 5 == 0) {
                    repo.saveActiveGame(ticked)
                }
            }
        }
    }

    fun recordWinStats(completed: SudokuGameState) {
        val diff = completed.difficulty
        val old = stats[diff] ?: DifficultyStats()
        val isPerfect = completed.mistakes == 0
        val newStreak = old.currentWinStreak + 1
        val updatedDiff = old.copy(
            gamesWon = old.gamesWon + 1,
            gamesPlayed = old.gamesPlayed + 1,
            perfectWins = old.perfectWins + (if (isPerfect) 1 else 0),
            currentWinStreak = newStreak,
            bestWinStreak = maxOf(old.bestWinStreak, newStreak),
            bestTimeSeconds = old.bestTimeSeconds?.let { minOf(it, completed.elapsedSeconds) } ?: completed.elapsedSeconds,
            totalTimeSeconds = old.totalTimeSeconds + completed.elapsedSeconds,
            stars = old.stars + diff.starReward
        )
        val newStats = stats.toMutableMap().apply { put(diff, updatedDiff) }
        stats = newStats
        repo.saveAllStats(newStats)

        var newStreakDaily = profile.dailyStreak
        var newLastDaily = profile.lastDailyCompletedDate
        if (completed.isDaily && completed.dailyDateKey != null) {
            val dk = completed.dailyDateKey
            if (dk !in dailyCompletedDates) {
                val updatedDates = dailyCompletedDates + dk
                dailyCompletedDates = updatedDates
                repo.saveDailyCompletedDates(updatedDates)

                val todayKey = AppRepository.todayKey()
                val yesterdayKey = LocalDate.now().minusDays(1).toString()
                if (dk == todayKey) {
                    newStreakDaily = if (profile.lastDailyCompletedDate == yesterdayKey) profile.dailyStreak + 1 else 1
                    newLastDaily = todayKey
                }
                if (isPerfect) {
                    dailyPerfectWins++
                    repo.saveDailyPerfectWins(dailyPerfectWins)
                }
            }
            val best = dailyBestTime?.let { minOf(it, completed.elapsedSeconds) } ?: completed.elapsedSeconds
            dailyBestTime = best
            repo.saveDailyBestTime(best)
        }

        updateProfile(
            profile.copy(
                coins = profile.coins + (if (isPerfect) 20 else 10),
                brainScore = profile.brainScore + diff.brainPoints,
                dailyStreak = newStreakDaily,
                lastDailyCompletedDate = newLastDaily,
                totalPlayTimeSeconds = profile.totalPlayTimeSeconds + completed.elapsedSeconds
            )
        )
    }

    fun recordLossStats(failed: SudokuGameState) {
        val diff = failed.difficulty
        val old = stats[diff] ?: DifficultyStats()
        val updatedDiff = old.copy(
            gamesPlayed = old.gamesPlayed + 1,
            currentWinStreak = 0,
            totalTimeSeconds = old.totalTimeSeconds + failed.elapsedSeconds
        )
        val newStats = stats.toMutableMap().apply { put(diff, updatedDiff) }
        stats = newStats
        repo.saveAllStats(newStats)
        updateProfile(profile.copy(totalPlayTimeSeconds = profile.totalPlayTimeSeconds + failed.elapsedSeconds))
    }

    fun startNewSudoku(difficulty: Difficulty, dailyDate: LocalDate? = null) {
        if (isGenerating) return
        isGenerating = true
        scope.launch {
            val generated = withContext(Dispatchers.Default) {
                if (dailyDate != null) {
                    SudokuEngine.generateDailyGame(dailyDate, lightningDefault = settings.lightningModeDefault)
                } else {
                    SudokuEngine.generateGame(difficulty, lightningDefault = settings.lightningModeDefault)
                }
            }
            activeGame = generated
            activeHint = null
            isPaused = false
            completionFlashCells = emptySet()
            scorePopEvent = null
            repo.saveActiveGame(generated)
            isGenerating = false
            navigateTo(AppRoute.SudokuGame)
        }
    }

    fun placeDigitOnCell(targetIdx: Int, number: Int) {
        val g = activeGame ?: return
        if (g.isCompleted || g.isFailed || isPaused) return
        if (g.puzzle[targetIdx] != 0) return

        activeHint = null
        val n = g.gridSize
        val b = g.boxSize
        val bit = 1 shl (number - 1)

        // Pencil / notes mode
        if (g.pencilMode) {
            if (g.values[targetIdx] != 0 && g.values[targetIdx] == g.solution[targetIdx]) return
            val prevMask = g.notes[targetIdx]
            val newMask = prevMask xor bit
            val undo = UndoAction(
                index = targetIdx,
                previousValue = g.values[targetIdx],
                previousNotesMask = prevMask,
                previousWasError = targetIdx in g.errorCells,
                previousScore = g.score
            )
            val newNotes = g.notes.toMutableList().apply { this[targetIdx] = newMask }
            val updated = g.copy(
                values = g.values.toMutableList().apply { this[targetIdx] = 0 },
                notes = newNotes,
                errorCells = g.errorCells - targetIdx,
                undoStack = (g.undoStack + undo).takeLast(60)
            )
            activeGame = updated
            repo.saveActiveGame(updated)
            feedback.tap(settings.audioEffect, settings.vibration)
            return
        }

        // Value placement mode
        val currentVal = g.values[targetIdx]
        if (currentVal == number && targetIdx !in g.errorCells) return // Already correctly placed

        val isCorrect = g.solution[targetIdx] == number
        val prevNotesMask = g.notes[targetIdx]
        val peerNoteRemovals = mutableMapOf<Int, Int>()
        val newNotes = g.notes.toMutableList().apply { this[targetIdx] = 0 }
        val newValues = g.values.toMutableList().apply { this[targetIdx] = number }
        val newErrors = g.errorCells.toMutableSet()
        var newMistakes = g.mistakes
        var newScore = g.score
        val newScored = g.scoredCells.toMutableSet()

        if (isCorrect) {
            newErrors.remove(targetIdx)
            if (settings.autoRemoveNotes) {
                for (peer in SudokuEngine.peersOf(targetIdx, n, b)) {
                    val pm = newNotes[peer]
                    if ((pm and bit) != 0) {
                        peerNoteRemovals[peer] = pm
                        newNotes[peer] = pm xor bit
                    }
                }
            }

            // Score reward only once per cell!
            val completedUnits = SudokuEngine.completedUnitsForCell(newValues, g.solution, targetIdx, n, b)
            if (targetIdx !in newScored) {
                newScored.add(targetIdx)
                val bonus = if (completedUnits.isNotEmpty()) 150 else 0
                val delta = (if (g.difficulty.is16x16) 40 else (50 + g.difficulty.ordinal * 20)) + bonus
                newScore += delta
                scorePopCounter++
                scorePopEvent = scorePopCounter to delta
            }

            if (completedUnits.isNotEmpty() && settings.completionAnimation) {
                completionFlashCells = completedUnits
                feedback.unitComplete(settings.audioEffect, settings.vibration)
            } else {
                feedback.correct(settings.audioEffect, settings.vibration)
            }
        } else {
            newErrors.add(targetIdx)
            newMistakes++
            feedback.error(settings.audioEffect, settings.vibration)
        }

        val undo = UndoAction(
            index = targetIdx,
            previousValue = currentVal,
            previousNotesMask = prevNotesMask,
            previousWasError = targetIdx in g.errorCells,
            previousPeerNoteRemovals = peerNoteRemovals,
            previousScore = g.score
        )

        var updated = g.copy(
            values = newValues,
            notes = newNotes,
            errorCells = newErrors,
            mistakes = newMistakes,
            score = newScore,
            scoredCells = newScored,
            undoStack = (g.undoStack + undo).takeLast(60)
        )

        // Auto-select next remaining digit in Number First / Lightning mode
        if (isCorrect && (settings.autoSelectNextNumber || g.lightningMode) && updated.lockedNumber == number) {
            val rem = updated.remainingByNumber
            if (rem[number] <= 0) {
                val nextAvail = (1..n).firstOrNull { rem[it] > 0 }
                updated = updated.copy(lockedNumber = nextAvail)
            }
        }

        // Mid-Game Boost at 50% progress
        if (isCorrect && settings.midGameBoostAnimation && !updated.midGameBoostShown &&
            updated.initialEmptyCount >= 10 && updated.filledByUserCount >= updated.initialEmptyCount / 2
        ) {
            updated = updated.copy(midGameBoostShown = true)
            confettiTrigger++
            showBanner(strings.halfWayBoost)
        }

        // Check Mistake Limit failure
        if (settings.mistakeLimit && newMistakes >= 3) {
            updated = updated.copy(isFailed = true)
            activeGame = updated
            repo.saveActiveGame(null)
            recordLossStats(updated)
            return
        }

        // Check Victory
        if (updated.values == updated.solution) {
            updated = updated.copy(isCompleted = true, score = updated.score + updated.difficulty.baseScore)
            confettiTrigger++
            feedback.win(settings.audioEffect, settings.vibration)
            activeGame = updated
            repo.saveActiveGame(null)
            recordWinStats(updated)
            return
        }

        activeGame = updated
        repo.saveActiveGame(updated)
    }

    fun triggerAutoComplete() {
        val g = activeGame ?: return
        if (isAutoCompleting || isPaused || g.isCompleted || g.isFailed) return
        val plan = SudokuEngine.autoCompletePlan(g) ?: return
        isAutoCompleting = true
        activeHint = null
        autoCompleteJob?.cancel()
        autoCompleteJob = scope.launch {
            try {
                var current = g.copy(lockedNumber = null)
                val n = current.gridSize
                val b = current.boxSize
                val stepDelayMs = (480L / plan.size.coerceAtLeast(1)).coerceIn(55L, 110L)

                for ((cellIdx, digit) in plan) {
                    val newValues = current.values.toMutableList().apply { this[cellIdx] = digit }
                    val newNotes = current.notes.toMutableList().apply {
                        this[cellIdx] = 0
                        if (settings.autoRemoveNotes) {
                            val bit = (1 shl (digit - 1)).inv()
                            for (p in SudokuEngine.peersOf(cellIdx, n, b)) {
                                this[p] = this[p] and bit
                            }
                        }
                    }
                    val alreadyScored = cellIdx in current.scoredCells
                    val newScored = if (alreadyScored) current.scoredCells else current.scoredCells + cellIdx
                    val delta = if (alreadyScored) 0 else 50
                    val completedUnits = SudokuEngine.completedUnitsForCell(newValues, current.solution, cellIdx, n, b)
                    if (completedUnits.isNotEmpty() && settings.completionAnimation) {
                        completionFlashCells = completedUnits
                    }
                    current = current.copy(
                        values = newValues,
                        notes = newNotes,
                        selectedIndex = cellIdx,
                        score = current.score + delta,
                        scoredCells = newScored
                    )
                    activeGame = current
                    feedback.correct(settings.audioEffect, settings.vibration)
                    delay(stepDelayMs)
                }

                if (current.values == current.solution) {
                    val finished = current.copy(
                        notes = List(n * n) { 0 },
                        isCompleted = true,
                        score = current.score + current.difficulty.baseScore
                    )
                    activeGame = finished
                    showBanner(strings.autoCompletedToast)
                    confettiTrigger++
                    feedback.win(settings.audioEffect, settings.vibration)
                    repo.saveActiveGame(null)
                    recordWinStats(finished)
                }
            } finally {
                isAutoCompleting = false
            }
        }
    }

    // System Back button handling
    BackHandler(enabled = backStack.size > 1) {
        popBack()
    }

    CompositionLocalProvider(LocalStrings provides strings) {
        SudokuNoAdsTheme(darkTheme = useDark) {
            val showBottomBar = currentRoute is AppRoute.Main
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                bottomBar = {
                    if (showBottomBar) {
                        val mainRoute = currentRoute as AppRoute.Main
                        EditorialBottomBar(
                            currentTab = mainRoute.tab,
                            onSelect = { tab ->
                                backStack[backStack.lastIndex] = AppRoute.Main(tab)
                            }
                        )
                    }
                }
            ) { innerPadding ->
                val padModifier = if (showBottomBar) Modifier.padding(bottom = innerPadding.calculateBottomPadding()) else Modifier
                Box(modifier = Modifier.fillMaxSize().then(padModifier)) {
                    when (val route = currentRoute) {
                        is AppRoute.Main -> when (route.tab) {
                            BottomTab.HOME -> {
                                val todayKey = remember { AppRepository.todayKey() }
                                HomeScreen(
                                    profile = profile,
                                    activeGame = activeGame,
                                    stats = stats,
                                    dailyCompletedToday = todayKey in dailyCompletedDates,
                                    isGenerating = isGenerating,
                                    onContinueGame = {
                                        if (activeGame != null) {
                                            isPaused = false
                                            navigateTo(AppRoute.SudokuGame)
                                        }
                                    },
                                    onStartNewGame = { diff -> startNewSudoku(diff) },
                                    onOpenDailyChallenge = { navigateTo(AppRoute.DailyChallenge) },
                                    onOpenArrows = {
                                        backStack[backStack.lastIndex] = AppRoute.Main(BottomTab.ARROWS)
                                    },
                                    onOpenHowToPlay = { navigateTo(AppRoute.BasicRules) },
                                    onClaimDailyGift = {
                                        if (profile.lastDailyGiftDate != todayKey) {
                                            updateProfile(
                                                profile.copy(
                                                    coins = profile.coins + 25,
                                                    lastDailyGiftDate = todayKey
                                                )
                                            )
                                            feedback.correct(settings.audioEffect, settings.vibration)
                                        }
                                    }
                                )
                            }

                            BottomTab.ARROWS -> {
                                ArrowsHubScreen(
                                    stats = arrowsStats,
                                    saved2D = savedArrows2D,
                                    saved3D = savedArrows3D,
                                    onResume2D = {
                                        val s = savedArrows2D
                                        if (s != null) {
                                            if (s.isCustom) {
                                                navigateTo(
                                                    AppRoute.ArrowsCustomGame(
                                                        cols = s.cols,
                                                        rows = s.rows,
                                                        shape = s.shape,
                                                        algorithm = s.algorithm,
                                                        seed = s.seed,
                                                        difficulty = s.difficulty,
                                                        fillMode = s.fillMode
                                                    )
                                                )
                                            } else {
                                                navigateTo(AppRoute.ArrowsGame(s.levelNumber))
                                            }
                                        }
                                    },
                                    onDiscard2D = {
                                        savedArrows2D = null
                                        repo.saveActiveArrows2D(null)
                                    },
                                    onResume3D = {
                                        val s = savedArrows3D
                                        if (s != null) {
                                            if (s.isCustom) {
                                                navigateTo(
                                                    AppRoute.Arrows3DCustomGame(
                                                        sizeX = s.sizeX,
                                                        sizeY = s.sizeY,
                                                        sizeZ = s.sizeZ,
                                                        shape = s.shape,
                                                        algorithm = s.algorithm,
                                                        seed = s.seed,
                                                        difficulty = s.difficulty,
                                                        fillMode = s.fillMode
                                                    )
                                                )
                                            } else {
                                                navigateTo(AppRoute.Arrows3DGame(s.levelNumber))
                                            }
                                        }
                                    },
                                    onDiscard3D = {
                                        savedArrows3D = null
                                        repo.saveActiveArrows3D(null)
                                    },
                                    onPlayLevel = { levelNum ->
                                        navigateTo(AppRoute.ArrowsGame(levelNum))
                                    },
                                    onPlay3DLevel = { levelNum ->
                                        navigateTo(AppRoute.Arrows3DGame(levelNum))
                                    },
                                    onPlayCustom2D = { cfg ->
                                        navigateTo(
                                            AppRoute.ArrowsCustomGame(
                                                cols = cfg.cols,
                                                rows = cfg.rows,
                                                shape = cfg.shape,
                                                algorithm = cfg.algorithm,
                                                seed = cfg.seed,
                                                difficulty = cfg.difficulty,
                                                fillMode = cfg.fillMode
                                            )
                                        )
                                    },
                                    onPlayCustom3D = { cfg ->
                                        navigateTo(
                                            AppRoute.Arrows3DCustomGame(
                                                sizeX = cfg.sizeX,
                                                sizeY = cfg.sizeY,
                                                sizeZ = cfg.sizeZ,
                                                shape = cfg.shape,
                                                algorithm = cfg.algorithm,
                                                seed = cfg.seed,
                                                difficulty = cfg.difficulty,
                                                fillMode = cfg.fillMode
                                            )
                                        )
                                    }
                                )
                            }

                            BottomTab.PERSONAL -> {
                                PersonalScreen(
                                    profile = profile,
                                    stats = stats,
                                    dailyCompletedCount = dailyCompletedDates.size,
                                    dailyPerfectWins = dailyPerfectWins,
                                    dailyBestTime = dailyBestTime,
                                    arrowsStats = arrowsStats,
                                    onUpdateProfileName = { newName ->
                                        updateProfile(profile.copy(name = newName))
                                    },
                                    onCycleAvatar = {
                                        updateProfile(profile.copy(avatarIndex = (profile.avatarIndex + 1) % 5))
                                    },
                                    onOpenFavorites = { navigateTo(AppRoute.Favorites) },
                                    onOpenSettings = { navigateTo(AppRoute.Settings) }
                                )
                            }
                        }

                        AppRoute.DailyChallenge -> {
                            DailyChallengeScreen(
                                completedDates = dailyCompletedDates,
                                dailyStreak = profile.dailyStreak,
                                onBack = { popBack() },
                                onPlayDate = { date ->
                                    startNewSudoku(SudokuEngine.difficultyForDailyDate(date), dailyDate = date)
                                }
                            )
                        }

                        AppRoute.SudokuGame -> {
                            val game = activeGame
                            if (game == null) {
                                LaunchedEffect(Unit) { popBack() }
                            } else {
                                val canAutoCompleteNow = remember(
                                    game.values,
                                    game.errorCells,
                                    game.isCompleted,
                                    game.isFailed
                                ) {
                                    SudokuEngine.canAutoComplete(game)
                                }
                                SudokuGameScreen(
                                    game = game,
                                    settings = settings,
                                    activeHint = activeHint,
                                    completionFlashCells = completionFlashCells,
                                    scorePopEvent = scorePopEvent,
                                    confettiTrigger = confettiTrigger,
                                    bannerMessage = bannerMessage,
                                    isPaused = isPaused,
                                    canAutoComplete = canAutoCompleteNow,
                                    isAutoCompleting = isAutoCompleting,
                                    onAutoComplete = { triggerAutoComplete() },
                                    onTogglePause = { isPaused = !isPaused },
                                    onBack = { popBack() },
                                    onToggleFavorite = {
                                        val nowFav = !game.isFavorite
                                        val updated = game.copy(isFavorite = nowFav)
                                        activeGame = updated
                                        repo.saveActiveGame(updated)
                                        val updatedFavs = if (nowFav) {
                                            favorites.filterNot { it.id == game.id } + FavoritePuzzle(
                                                id = game.id,
                                                difficulty = game.difficulty,
                                                gridSize = game.gridSize,
                                                boxSize = game.boxSize,
                                                puzzle = game.puzzle,
                                                solution = game.solution,
                                                savedAtMs = System.currentTimeMillis(),
                                                label = strings.difficultyName(game.difficulty)
                                            )
                                        } else {
                                            favorites.filterNot { it.id == game.id }
                                        }
                                        favorites = updatedFavs
                                        repo.saveFavorites(updatedFavs)
                                        showBanner(if (nowFav) strings.addedFavorite else strings.removedFavorite)
                                    },
                                    onOpenSettings = { navigateTo(AppRoute.Settings) },
                                    onSelectBoardTheme = { bt ->
                                        updateSettings(settings.copy(boardTheme = bt))
                                    },
                                    onSelectNumberSize = { scale ->
                                        updateSettings(settings.copy(numberSizeScale = scale.coerceIn(0.75f, 1.35f)))
                                    },
                                    onCellTap = { idx ->
                                        val g = activeGame ?: return@SudokuGameScreen
                                        if (isPaused || g.isCompleted || g.isFailed) return@SudokuGameScreen
                                        val updatedSel = g.copy(selectedIndex = idx)
                                        activeGame = updatedSel
                                        // If Lightning or Number First locked digit is active, tap places immediately!
                                        val locked = g.lockedNumber
                                        if (locked != null && (g.lightningMode || settings.numberFirst) && g.puzzle[idx] == 0) {
                                            placeDigitOnCell(idx, locked)
                                        } else {
                                            feedback.tap(settings.audioEffect, settings.vibration)
                                        }
                                    },
                                    onNumberTap = { num ->
                                        val g = activeGame ?: return@SudokuGameScreen
                                        if (g.lightningMode || settings.numberFirst) {
                                            val newLock = if (g.lockedNumber == num) null else num
                                            activeGame = g.copy(lockedNumber = newLock)
                                            if (newLock != null && g.selectedIndex != null && g.puzzle[g.selectedIndex] == 0) {
                                                placeDigitOnCell(g.selectedIndex, num)
                                            } else {
                                                feedback.tap(settings.audioEffect, settings.vibration)
                                            }
                                        } else {
                                            val sel = g.selectedIndex ?: return@SudokuGameScreen
                                            placeDigitOnCell(sel, num)
                                        }
                                    },
                                    onNumberLongPress = { num ->
                                        val g = activeGame ?: return@SudokuGameScreen
                                        val newLock = if (g.lockedNumber == num) null else num
                                        activeGame = g.copy(lockedNumber = newLock)
                                        feedback.tap(settings.audioEffect, settings.vibration)
                                    },
                                    onUndo = {
                                        val g = activeGame ?: return@SudokuGameScreen
                                        if (g.undoStack.isEmpty()) return@SudokuGameScreen
                                        val last = g.undoStack.last()
                                        val newVals = g.values.toMutableList().apply { this[last.index] = last.previousValue }
                                        val newNotes = g.notes.toMutableList().apply {
                                            this[last.index] = last.previousNotesMask
                                            for ((peer, mask) in last.previousPeerNoteRemovals) {
                                                this[peer] = mask
                                            }
                                        }
                                        val newErrs = g.errorCells.toMutableSet().apply {
                                            if (last.previousWasError) add(last.index) else remove(last.index)
                                        }
                                        val updated = g.copy(
                                            values = newVals,
                                            notes = newNotes,
                                            errorCells = newErrs,
                                            selectedIndex = last.index,
                                            score = last.previousScore,
                                            undoStack = g.undoStack.dropLast(1)
                                        )
                                        activeGame = updated
                                        activeHint = null
                                        repo.saveActiveGame(updated)
                                        feedback.tap(settings.audioEffect, settings.vibration)
                                    },
                                    onErase = {
                                        val g = activeGame ?: return@SudokuGameScreen
                                        val sel = g.selectedIndex ?: return@SudokuGameScreen
                                        if (g.puzzle[sel] != 0) return@SudokuGameScreen
                                        if (g.values[sel] == 0 && g.notes[sel] == 0) return@SudokuGameScreen
                                        val undo = UndoAction(
                                            index = sel,
                                            previousValue = g.values[sel],
                                            previousNotesMask = g.notes[sel],
                                            previousWasError = sel in g.errorCells,
                                            previousScore = g.score
                                        )
                                        val updated = g.copy(
                                            values = g.values.toMutableList().apply { this[sel] = 0 },
                                            notes = g.notes.toMutableList().apply { this[sel] = 0 },
                                            errorCells = g.errorCells - sel,
                                            undoStack = (g.undoStack + undo).takeLast(60)
                                        )
                                        activeGame = updated
                                        repo.saveActiveGame(updated)
                                        feedback.tap(settings.audioEffect, settings.vibration)
                                    },
                                    onFastPencil = {
                                        val g = activeGame ?: return@SudokuGameScreen
                                        val allCands = SudokuEngine.computeAllCandidates(g.values, g.gridSize, g.boxSize)
                                        val updated = g.copy(notes = allCands, pencilMode = true)
                                        activeGame = updated
                                        repo.saveActiveGame(updated)
                                        feedback.correct(settings.audioEffect, settings.vibration)
                                    },
                                    onTogglePencil = {
                                        val g = activeGame ?: return@SudokuGameScreen
                                        activeGame = g.copy(pencilMode = !g.pencilMode)
                                        feedback.tap(settings.audioEffect, settings.vibration)
                                    },
                                    onToggleLightning = {
                                        val g = activeGame ?: return@SudokuGameScreen
                                        val next = !g.lightningMode
                                        activeGame = g.copy(
                                            lightningMode = next,
                                            lockedNumber = if (!next) null else g.lockedNumber
                                        )
                                        showBanner(if (next) strings.lightningOn else strings.lightningOff)
                                        feedback.tap(settings.audioEffect, settings.vibration)
                                    },
                                    onRequestHint = {
                                        val g = activeGame ?: return@SudokuGameScreen
                                        val found = SmartHintEngine.findBestHint(g)
                                        if (found != null) {
                                            activeHint = found
                                            activeGame = g.copy(selectedIndex = found.targetCell)
                                            feedback.tap(settings.audioEffect, settings.vibration)
                                        }
                                    },
                                    onApplyHint = {
                                        val g = activeGame ?: return@SudokuGameScreen
                                        val hint = activeHint ?: return@SudokuGameScreen
                                        if (hint.isPlacement && hint.value != null) {
                                            val oldPencil = g.pencilMode
                                            activeGame = g.copy(pencilMode = false, selectedIndex = hint.targetCell)
                                            placeDigitOnCell(hint.targetCell, hint.value)
                                            activeGame = activeGame?.copy(pencilMode = oldPencil)
                                        } else if (hint.eliminations.isNotEmpty()) {
                                            val newNotes = g.notes.toMutableList()
                                            for ((cell, digits) in hint.eliminations) {
                                                var m = newNotes[cell]
                                                if (m == 0) {
                                                    m = SudokuEngine.computeAllCandidates(g.values, g.gridSize, g.boxSize)[cell]
                                                }
                                                for (d in digits) m = m and (1 shl (d - 1)).inv()
                                                newNotes[cell] = m
                                            }
                                            activeGame = g.copy(notes = newNotes)
                                            repo.saveActiveGame(activeGame)
                                            feedback.correct(settings.audioEffect, settings.vibration)
                                        }
                                        activeHint = null
                                    },
                                    onDismissHint = { activeHint = null },
                                    onRestartGame = {
                                        val g = activeGame ?: return@SudokuGameScreen
                                        val restarted = g.copy(
                                            values = g.puzzle.toList(),
                                            notes = List(g.gridSize * g.gridSize) { 0 },
                                            errorCells = emptySet(),
                                            mistakes = 0,
                                            score = 0,
                                            elapsedSeconds = 0,
                                            scoredCells = emptySet(),
                                            isCompleted = false,
                                            isFailed = false,
                                            midGameBoostShown = false,
                                            undoStack = emptyList(),
                                            lockedNumber = null
                                        )
                                        activeGame = restarted
                                        activeHint = null
                                        isPaused = false
                                        repo.saveActiveGame(restarted)
                                    },
                                    onNewSameDifficulty = {
                                        val g = activeGame ?: return@SudokuGameScreen
                                        startNewSudoku(g.difficulty)
                                    }
                                )
                            }
                        }

                        is AppRoute.ArrowsGame -> {
                            ArrowsGameScreen(
                                levelNumber = route.levelNumber,
                                savedSession = savedArrows2D,
                                onSaveSession = { s ->
                                    savedArrows2D = s
                                    repo.saveActiveArrows2D(s)
                                },
                                onBack = { popBack() },
                                onNextLevel = { nextNum ->
                                    backStack[backStack.lastIndex] = AppRoute.ArrowsGame(nextNum)
                                },
                                onLevelCompleted = { lvl, _, perfect, elapsed ->
                                    val newCompleted = arrowsStats.completedLevelNumbers + lvl
                                    val updated = arrowsStats.copy(
                                        levelsCompleted = newCompleted.size,
                                        maxLevelUnlocked = maxOf(arrowsStats.maxLevelUnlocked, lvl + 1),
                                        completedLevelNumbers = newCompleted,
                                        perfectLevels = arrowsStats.perfectLevels + (if (perfect && lvl !in arrowsStats.completedLevelNumbers) 1 else 0),
                                        totalPlayTimeSeconds = arrowsStats.totalPlayTimeSeconds + elapsed
                                    )
                                    arrowsStats = updated
                                    repo.saveArrowsStats(updated)
                                    updateProfile(
                                        profile.copy(
                                            coins = profile.coins + (if (perfect) 15 else 8),
                                            brainScore = profile.brainScore + 2
                                        )
                                    )
                                },
                                onEscapeFeedback = { feedback.arrowEscape(settings.audioEffect, settings.vibration) },
                                onBlockedFeedback = { feedback.error(settings.audioEffect, settings.vibration) },
                                onWinFeedback = { feedback.win(settings.audioEffect, settings.vibration) }
                            )
                        }

                        is AppRoute.ArrowsCustomGame -> {
                            ArrowsGameScreen(
                                levelNumber = 0,
                                customConfig = Arrow2DCustomConfig(
                                    cols = route.cols,
                                    rows = route.rows,
                                    shape = route.shape,
                                    algorithm = route.algorithm,
                                    seed = route.seed,
                                    difficulty = route.difficulty,
                                    fillMode = route.fillMode
                                ),
                                savedSession = savedArrows2D,
                                onSaveSession = { s ->
                                    savedArrows2D = s
                                    repo.saveActiveArrows2D(s)
                                },
                                onBack = { popBack() },
                                onNextLevel = {},
                                onNewCustomSeed = { nextSeed ->
                                    backStack[backStack.lastIndex] = route.copy(seed = nextSeed)
                                },
                                onLevelCompleted = { _, _, perfect, elapsed ->
                                    val updated = arrowsStats.copy(
                                        customLevelsSolved = arrowsStats.customLevelsSolved + 1,
                                        perfectLevels = arrowsStats.perfectLevels + (if (perfect) 1 else 0),
                                        totalPlayTimeSeconds = arrowsStats.totalPlayTimeSeconds + elapsed
                                    )
                                    arrowsStats = updated
                                    repo.saveArrowsStats(updated)
                                    updateProfile(
                                        profile.copy(
                                            coins = profile.coins + (if (perfect) 18 else 10),
                                            brainScore = profile.brainScore + 3
                                        )
                                    )
                                },
                                onEscapeFeedback = { feedback.arrowEscape(settings.audioEffect, settings.vibration) },
                                onBlockedFeedback = { feedback.error(settings.audioEffect, settings.vibration) },
                                onWinFeedback = { feedback.win(settings.audioEffect, settings.vibration) }
                            )
                        }

                        is AppRoute.Arrows3DGame -> {
                            Arrows3DGameScreen(
                                levelNumber = route.levelNumber,
                                savedSession = savedArrows3D,
                                onSaveSession = { s ->
                                    savedArrows3D = s
                                    repo.saveActiveArrows3D(s)
                                },
                                onBack = { popBack() },
                                onNextLevel = { nextNum ->
                                    backStack[backStack.lastIndex] = AppRoute.Arrows3DGame(nextNum)
                                },
                                onLevelCompleted = { lvl, _, perfect, elapsed ->
                                    val newCompleted3D = arrowsStats.completed3DLevels + lvl
                                    val updated = arrowsStats.copy(
                                        completed3DLevels = newCompleted3D,
                                        max3DLevelUnlocked = maxOf(arrowsStats.max3DLevelUnlocked, lvl + 1),
                                        perfectLevels = arrowsStats.perfectLevels + (if (perfect && lvl !in arrowsStats.completed3DLevels) 1 else 0),
                                        totalPlayTimeSeconds = arrowsStats.totalPlayTimeSeconds + elapsed
                                    )
                                    arrowsStats = updated
                                    repo.saveArrowsStats(updated)
                                    updateProfile(
                                        profile.copy(
                                            coins = profile.coins + (if (perfect) 25 else 14),
                                            brainScore = profile.brainScore + 4
                                        )
                                    )
                                },
                                onEscapeFeedback = { feedback.arrowEscape(settings.audioEffect, settings.vibration) },
                                onBlockedFeedback = { feedback.error(settings.audioEffect, settings.vibration) },
                                onWinFeedback = { feedback.win(settings.audioEffect, settings.vibration) }
                            )
                        }

                        is AppRoute.Arrows3DCustomGame -> {
                            Arrows3DGameScreen(
                                levelNumber = 0,
                                customConfig = Arrow3DCustomConfig(
                                    sizeX = route.sizeX,
                                    sizeY = route.sizeY,
                                    sizeZ = route.sizeZ,
                                    shape = route.shape,
                                    algorithm = route.algorithm,
                                    seed = route.seed,
                                    difficulty = route.difficulty,
                                    fillMode = route.fillMode
                                ),
                                savedSession = savedArrows3D,
                                onSaveSession = { s ->
                                    savedArrows3D = s
                                    repo.saveActiveArrows3D(s)
                                },
                                onBack = { popBack() },
                                onNextLevel = {},
                                onNewCustomSeed = { nextSeed ->
                                    backStack[backStack.lastIndex] = route.copy(seed = nextSeed)
                                },
                                onLevelCompleted = { _, _, perfect, elapsed ->
                                    val updated = arrowsStats.copy(
                                        customLevelsSolved = arrowsStats.customLevelsSolved + 1,
                                        perfectLevels = arrowsStats.perfectLevels + (if (perfect) 1 else 0),
                                        totalPlayTimeSeconds = arrowsStats.totalPlayTimeSeconds + elapsed
                                    )
                                    arrowsStats = updated
                                    repo.saveArrowsStats(updated)
                                    updateProfile(
                                        profile.copy(
                                            coins = profile.coins + (if (perfect) 25 else 15),
                                            brainScore = profile.brainScore + 5
                                        )
                                    )
                                },
                                onEscapeFeedback = { feedback.arrowEscape(settings.audioEffect, settings.vibration) },
                                onBlockedFeedback = { feedback.error(settings.audioEffect, settings.vibration) },
                                onWinFeedback = { feedback.win(settings.audioEffect, settings.vibration) }
                            )
                        }

                        AppRoute.Settings -> {
                            SettingsScreen(
                                settings = settings,
                                onUpdateSettings = { updateSettings(it) },
                                onBack = { popBack() },
                                onOpenStatistics = {
                                    backStack.clear()
                                    backStack.add(AppRoute.Main(BottomTab.PERSONAL))
                                },
                                onOpenBasicRules = { navigateTo(AppRoute.BasicRules) },
                                onOpenStrategies = { navigateTo(AppRoute.Strategies) },
                                onOpenHelpCenter = { navigateTo(AppRoute.HelpCenter) },
                                onOpenAbout = { navigateTo(AppRoute.About) }
                            )
                        }

                        AppRoute.BasicRules -> BasicRulesScreen(onBack = { popBack() })
                        AppRoute.Strategies -> StrategiesScreen(
                            practiceCounts = practiceCounts,
                            onBack = { popBack() },
                            onPracticeStrategy = { strategyId ->
                                navigateTo(AppRoute.StrategyPractice(strategyId))
                            }
                        )
                        is AppRoute.StrategyPractice -> StrategyPracticeScreen(
                            strategyId = route.strategyId,
                            settings = settings,
                            solvedCount = practiceCounts[route.strategyId] ?: 0,
                            onBack = { popBack() },
                            onSolved = { sid ->
                                val updated = practiceCounts.toMutableMap().apply {
                                    put(sid, (this[sid] ?: 0) + 1)
                                }
                                practiceCounts = updated
                                repo.savePracticeCounts(updated)
                            },
                            onCorrectFeedback = { feedback.correct(settings.audioEffect, settings.vibration) },
                            onErrorFeedback = { feedback.error(settings.audioEffect, settings.vibration) },
                            onWinFeedback = { feedback.win(settings.audioEffect, settings.vibration) }
                        )
                        AppRoute.Favorites -> FavoritesScreen(
                            favorites = favorites,
                            onBack = { popBack() },
                            onPlayFavorite = { fav ->
                                val fresh = SudokuGameState(
                                    id = UUID.randomUUID().toString(),
                                    difficulty = fav.difficulty,
                                    gridSize = fav.gridSize,
                                    boxSize = fav.boxSize,
                                    puzzle = fav.puzzle,
                                    solution = fav.solution,
                                    values = fav.puzzle.toList(),
                                    notes = List(fav.gridSize * fav.gridSize) { 0 },
                                    lightningMode = settings.lightningModeDefault,
                                    initialEmptyCount = fav.puzzle.count { it == 0 },
                                    isFavorite = true
                                )
                                activeGame = fresh
                                isPaused = false
                                activeHint = null
                                repo.saveActiveGame(fresh)
                                navigateTo(AppRoute.SudokuGame)
                            },
                            onRemoveFavorite = { id ->
                                val updated = favorites.filterNot { it.id == id }
                                favorites = updated
                                repo.saveFavorites(updated)
                            }
                        )
                        AppRoute.HelpCenter -> HelpCenterScreen(onBack = { popBack() })
                        AppRoute.About -> AboutScreen(onBack = { popBack() })
                    }
                }
            }
        }
    }
}
