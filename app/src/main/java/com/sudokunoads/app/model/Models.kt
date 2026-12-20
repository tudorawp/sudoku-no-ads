package com.sudokunoads.app.model

enum class Difficulty(
    val gridSize: Int,
    val boxSize: Int,
    val baseScore: Int,
    val starReward: Int,
    val emoji: String,
    val brainPoints: Int
) {
    BEGINNER(9, 3, 250, 2, "\uD83D\uDE0A", 2),
    EASY(9, 3, 350, 3, "\uD83D\uDE03", 3),
    MEDIUM(9, 3, 500, 4, "\uD83D\uDE33", 5),
    HARD(9, 3, 750, 6, "\uD83D\uDE32", 8),
    EXPERT(9, 3, 1000, 8, "\uD83D\uDE28", 12),
    EXTREME(9, 3, 1400, 10, "\uD83D\uDE31", 16),
    FAST(9, 3, 400, 3, "\uD83E\uDD73", 4),
    HEX_16(16, 4, 1800, 12, "\uD83E\uDD2F", 20);

    val is16x16: Boolean get() = gridSize == 16
    val totalCells: Int get() = gridSize * gridSize

    companion object {
        fun symbolFor(value: Int, gridSize: Int): String {
            if (value <= 0) return ""
            return if (gridSize == 16 && value >= 10) {
                ('A'.code + (value - 10)).toChar().toString()
            } else {
                value.toString()
            }
        }
    }
}

enum class AppLanguage { AUTO, EN, RO }

enum class ThemeMode { LIGHT, DARK, SYSTEM }

enum class BoardTheme(
    val bgHex: Long,
    val boardHex: Long,
    val peerHex: Long,
    val sameHex: Long,
    val selectedHex: Long,
    val gridLineHex: Long,
    val boxLineHex: Long,
    val givenTextHex: Long,
    val userTextHex: Long,
    val noteTextHex: Long,
    val errorBgHex: Long,
    val errorTextHex: Long,
    val isDark: Boolean
) {
    CLASSIC(
        bgHex = 0xFFF7F9FC,
        boardHex = 0xFFFFFFFF,
        peerHex = 0xFFEDF2FA,
        sameHex = 0xFFBCD3FC,
        selectedHex = 0xFF8EB5FA,
        gridLineHex = 0xFFD5DCE6,
        boxLineHex = 0xFF454E5A,
        givenTextHex = 0xFF222933,
        userTextHex = 0xFF1D5EE0,
        noteTextHex = 0xFF5D6775,
        errorBgHex = 0xFFFEE2E2,
        errorTextHex = 0xFFD92D20,
        isDark = false
    ),
    SEPIA(
        bgHex = 0xFFF5EFE3,
        boardHex = 0xFFFCF8F0,
        peerHex = 0xFFECE3D2,
        sameHex = 0xFFE0CCA8,
        selectedHex = 0xFFD2B484,
        gridLineHex = 0xFFD6CBB7,
        boxLineHex = 0xFF5A4E3E,
        givenTextHex = 0xFF2F261D,
        userTextHex = 0xFF2D5DA1,
        noteTextHex = 0xFF706454,
        errorBgHex = 0xFFF9D7D0,
        errorTextHex = 0xFFC0392B,
        isDark = false
    ),
    MINT(
        bgHex = 0xFFF0F7F4,
        boardHex = 0xFFFFFFFF,
        peerHex = 0xFFE2F1EC,
        sameHex = 0xFFB8DFD2,
        selectedHex = 0xFF86CBB4,
        gridLineHex = 0xFFC8DDD5,
        boxLineHex = 0xFF2E5448,
        givenTextHex = 0xFF1D2E29,
        userTextHex = 0xFF0E6F5C,
        noteTextHex = 0xFF527067,
        errorBgHex = 0xFFFEE2E2,
        errorTextHex = 0xFFD92D20,
        isDark = false
    ),
    MIDNIGHT(
        bgHex = 0xFF11161F,
        boardHex = 0xFF1A2230,
        peerHex = 0xFF232E40,
        sameHex = 0xFF2D4369,
        selectedHex = 0xFF39598C,
        gridLineHex = 0xFF324054,
        boxLineHex = 0xFF8EA1BD,
        givenTextHex = 0xFFE8EEF7,
        userTextHex = 0xFF73A8FF,
        noteTextHex = 0xFF9AA8BC,
        errorBgHex = 0xFF4A2026,
        errorTextHex = 0xFFFF6B6B,
        isDark = true
    );
}

data class UndoAction(
    val index: Int,
    val previousValue: Int,
    val previousNotesMask: Int,
    val previousWasError: Boolean,
    val previousPeerNoteRemovals: Map<Int, Int> = emptyMap(),
    val previousScore: Int = 0
)

data class SudokuGameState(
    val id: String,
    val difficulty: Difficulty,
    val gridSize: Int,
    val boxSize: Int,
    val puzzle: List<Int>,
    val solution: List<Int>,
    val values: List<Int>,
    val notes: List<Int>, // bitmask per cell: bit (v-1) set means candidate v (1..gridSize)
    val errorCells: Set<Int> = emptySet(),
    val selectedIndex: Int? = null,
    val lockedNumber: Int? = null,
    val pencilMode: Boolean = false,
    val lightningMode: Boolean = false,
    val score: Int = 0,
    val mistakes: Int = 0,
    val elapsedSeconds: Int = 0,
    val initialEmptyCount: Int = 0,
    val scoredCells: Set<Int> = emptySet(),
    val isDaily: Boolean = false,
    val dailyDateKey: String? = null,
    val isFavorite: Boolean = false,
    val isCompleted: Boolean = false,
    val isFailed: Boolean = false,
    val midGameBoostShown: Boolean = false,
    val undoStack: List<UndoAction> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val filledByUserCount: Int
        get() {
            var count = 0
            for (i in puzzle.indices) {
                if (puzzle[i] == 0 && values[i] != 0 && values[i] == solution[i]) count++
            }
            return count
        }

    val remainingByNumber: IntArray
        get() {
            val counts = IntArray(gridSize + 1) { gridSize }
            for (i in values.indices) {
                val v = values[i]
                if (v in 1..gridSize && v == solution[i]) {
                    counts[v] = (counts[v] - 1).coerceAtLeast(0)
                }
            }
            return counts
        }

    val isUnitCompleteCount: Int
        get() {
            var units = 0
            for (r in 0 until gridSize) {
                var ok = true
                for (c in 0 until gridSize) {
                    val idx = r * gridSize + c
                    if (values[idx] != solution[idx]) {
                        ok = false
                        break
                    }
                }
                if (ok) units++
            }
            return units
        }
}

enum class HintTechnique(val strategyId: String) {
    LAST_FREE_CELL("last_free_cell"),
    LAST_POSSIBLE_NUMBER("last_possible_number"),
    NAKED_SINGLE("naked_single"),
    HIDDEN_SINGLE("hidden_single"),
    LOCKED_CANDIDATES("locked_candidates"),
    NAKED_PAIR("naked_pair"),
    HIDDEN_PAIR("hidden_pair"),
    X_WING("x_wing"),
    REVEAL_CELL("reveal_cell")
}

data class SmartHintResult(
    val technique: HintTechnique,
    val targetCell: Int,
    val value: Int? = null,
    val eliminations: Map<Int, List<Int>> = emptyMap(), // cell -> digits to remove
    val highlightedCells: Set<Int> = emptySet(),
    val primaryCells: Set<Int> = emptySet(),
    val titleEn: String,
    val titleRo: String,
    val explanationEn: String,
    val explanationRo: String
) {
    val isPlacement: Boolean get() = value != null && eliminations.isEmpty()
}

data class DifficultyStats(
    val gamesWon: Int = 0,
    val gamesPlayed: Int = 0,
    val perfectWins: Int = 0,
    val currentWinStreak: Int = 0,
    val bestWinStreak: Int = 0,
    val bestTimeSeconds: Int? = null,
    val totalTimeSeconds: Long = 0L,
    val stars: Int = 0
) {
    val level: Int get() = (gamesWon / 5) + 1
    val starsProgress: Int get() = stars % 60
    val trophyEarned: Boolean get() = gamesWon >= 10
}

data class FavoritePuzzle(
    val id: String,
    val difficulty: Difficulty,
    val gridSize: Int,
    val boxSize: Int,
    val puzzle: List<Int>,
    val solution: List<Int>,
    val savedAtMs: Long,
    val label: String
)

data class AppSettings(
    val language: AppLanguage = AppLanguage.AUTO,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val boardTheme: BoardTheme = BoardTheme.CLASSIC,
    val audioEffect: Boolean = true,
    val vibration: Boolean = true,
    val timerEnabled: Boolean = true,
    val mistakeLimit: Boolean = true,
    val numberFirst: Boolean = false,
    val highlightPeer: Boolean = true,
    val highlightSameNumbers: Boolean = true,
    val autoRemoveNotes: Boolean = true,
    val autoSelectNextNumber: Boolean = true,
    val autoComplete: Boolean = true,
    val puzzleCompletionRate: Boolean = true,
    val showScore: Boolean = true,
    val animatedScoring: Boolean = true,
    val completionAnimation: Boolean = true,
    val midGameBoostAnimation: Boolean = true,
    val lightningModeDefault: Boolean = false,
    val remainingNumbers: Boolean = true,
    val smartHint: Boolean = true,
    /** Multiplier for Sudoku grid digit size (0.75f..1.35f). */
    val numberSizeScale: Float = 1.0f
)

data class PlayerProfile(
    val name: String = "Player",
    val avatarIndex: Int = 0,
    val coins: Int = 100,
    val brainScore: Int = 0,
    val dailyStreak: Int = 0,
    val lastDailyCompletedDate: String? = null,
    val lastDailyGiftDate: String? = null,
    val totalPlayTimeSeconds: Long = 0L
)

// --- Arrows GO! models ---

enum class ArrowDir(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    fun opposite(): ArrowDir = when (this) {
        UP -> DOWN
        DOWN -> UP
        LEFT -> RIGHT
        RIGHT -> LEFT
    }
}

data class GridPoint(val x: Int, val y: Int)

data class ArrowPath(
    val id: Int,
    /** Ordered sequence of orthogonally adjacent cells from tail (index 0) to head (last). */
    val cells: List<GridPoint>,
    val dir: ArrowDir,
    val colorIndex: Int = 0
) {
    val head: GridPoint get() = cells.last()
}

data class ArrowLevel(
    val levelNumber: Int,
    val cols: Int,
    val rows: Int,
    val arrows: List<ArrowPath>,
    val isHandcrafted: Boolean = false
)

data class ArrowsStats(
    val levelsCompleted: Int = 0,
    val maxLevelUnlocked: Int = 1,
    val completedLevelNumbers: Set<Int> = emptySet(),
    val perfectLevels: Int = 0,
    val totalPlayTimeSeconds: Long = 0L
)

// --- Strategies Learning models ---

enum class StrategyTier { BEGINNER, INTERMEDIATE, ADVANCED }

enum class StrategyLegendMode { PLACEMENT, SUBSET, WING, FISH }

data class StrategyStep(
    val titleEn: String,
    val titleRo: String,
    val bodyEn: String,
    val bodyRo: String,
    val highlightRows: Set<Int> = emptySet(),
    val highlightCols: Set<Int> = emptySet(),
    val highlightBoxes: Set<Int> = emptySet(),
    val primaryCells: Set<Int> = emptySet(),
    val secondaryCells: Set<Int> = emptySet(),
    val connectorPairs: List<Pair<Int, Int>> = emptyList(),
    val showEliminations: Boolean = false,
    val showTargetPlacement: Boolean = false,
    val emphasizeDigit: Int? = null
)

data class StrategyLesson(
    val id: String,
    val tier: StrategyTier,
    val titleEn: String,
    val titleRo: String,
    val summaryEn: String,
    val summaryRo: String,
    val whyItWorksEn: String = "",
    val whyItWorksRo: String = "",
    val tipEn: String,
    val tipRo: String,
    val legendMode: StrategyLegendMode = StrategyLegendMode.PLACEMENT,
    val focusDigit: Int? = null,
    val pivotCells: Set<Int> = emptySet(),
    val board: List<Int>, // 81 entries, 0 = empty
    val notes: Map<Int, List<Int>> = emptyMap(),
    val peerCells: Set<Int> = emptySet(),
    val focusCells: Set<Int> = emptySet(),
    val targetCell: Int? = null,
    val targetValue: Int? = null,
    val eliminateNotes: Map<Int, List<Int>> = emptyMap(),
    val steps: List<StrategyStep> = emptyList()
)

enum class BottomTab { HOME, ARROWS, PERSONAL }

sealed class AppRoute {
    data class Main(val tab: BottomTab = BottomTab.HOME) : AppRoute()
    data object SudokuGame : AppRoute()
    data object DailyChallenge : AppRoute()
    data class ArrowsGame(val levelNumber: Int) : AppRoute()
    data object Settings : AppRoute()
    data object BasicRules : AppRoute()
    data object Strategies : AppRoute()
    data class StrategyPractice(val strategyId: String) : AppRoute()
    data object Favorites : AppRoute()
    data object HelpCenter : AppRoute()
    data object About : AppRoute()
}
