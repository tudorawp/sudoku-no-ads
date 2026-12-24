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

// --- Arrows GO! models (2D Shapes, Matrix Scaling & 3D Space) ---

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

enum class ArrowBoardShape {
    MATRIX,
    DIAMOND,
    CROSS,
    HEART,
    DONUT,
    HOURGLASS,
    ISLANDS,
    ARROW,
    CASTLE,
    OCTAGON,
    STAR,
    BUTTERFLY,
    CRESCENT,
    SPIRAL_GALAXY,
    SKULL,
    CROWN,
    INFINITY,
    LIGHTNING,
    TREE,
    LABYRINTH_RINGS
}

enum class ArrowGenAlgorithm {
    REVERSE_PEEL,
    BOTTLENECK_LOCK,
    SERPENT_COIL,
    MULTI_RAY_WEAVE,
    SYMMETRIC_MOSAIC,
    HANDCRAFTED
}

data class ArrowLevelMetrics(
    val arrowCount: Int,
    val dependencyDepth: Int,
    val initialFreeCount: Int,
    val avgLength: Float,
    val avgBends: Float,
    val fillRatio: Float,
    /** 1 (Chill) .. 5 (Master) */
    val difficultyStars: Int
)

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
    val isHandcrafted: Boolean = false,
    val shape: ArrowBoardShape = ArrowBoardShape.MATRIX,
    val algorithm: ArrowGenAlgorithm = ArrowGenAlgorithm.REVERSE_PEEL,
    /** Active playable cells in the bounding matrix; null means full cols*rows rectangle. */
    val activeCells: Set<GridPoint>? = null,
    val titleEn: String? = null,
    val titleRo: String? = null,
    val metrics: ArrowLevelMetrics? = null
)

// --- Arrows 3D models ---

enum class ArrowDir3D(val dx: Int, val dy: Int, val dz: Int) {
    POS_X(1, 0, 0),
    NEG_X(-1, 0, 0),
    POS_Y(0, 1, 0),
    NEG_Y(0, -1, 0),
    POS_Z(0, 0, 1),
    NEG_Z(0, 0, -1);

    fun opposite(): ArrowDir3D = when (this) {
        POS_X -> NEG_X
        NEG_X -> POS_X
        POS_Y -> NEG_Y
        NEG_Y -> POS_Y
        POS_Z -> NEG_Z
        NEG_Z -> POS_Z
    }

    /** 0 = X axis, 1 = Y axis, 2 = Z axis */
    val axisIndex: Int
        get() = when (this) {
            POS_X, NEG_X -> 0
            POS_Y, NEG_Y -> 1
            POS_Z, NEG_Z -> 2
        }
}

data class GridPoint3D(val x: Int, val y: Int, val z: Int)

data class ArrowPath3D(
    val id: Int,
    /** Ordered sequence of orthogonally adjacent 3D voxels from tail (index 0) to head (last). */
    val cells: List<GridPoint3D>,
    val dir: ArrowDir3D,
    val colorIndex: Int = 0
) {
    val head: GridPoint3D get() = cells.last()
}

enum class ArrowShape3D {
    CUBE,
    TOWER,
    PYRAMID,
    HOLLOW_CUBE,
    CROSS_3D,
    OCTAHEDRON,
    ARCH,
    SPHERE_3D,
    TORUS_3D,
    DNA_HELIX,
    HOURGLASS_3D,
    STAR_3D,
    SPIRAL_STAIR,
    CASTLE_3D,
    TWIN_TOWERS,
    HEART_3D
}

enum class Arrow3DAlgorithm {
    REVERSE_PEEL_3D,
    BOTTLENECK_3D,
    HELIX_SNAKES_3D,
    SHELL_LOCK_3D,
    HANDCRAFTED_3D
}

data class ArrowLevel3D(
    val levelNumber: Int,
    val sizeX: Int,
    val sizeY: Int,
    val sizeZ: Int,
    val arrows: List<ArrowPath3D>,
    val shape: ArrowShape3D = ArrowShape3D.CUBE,
    val algorithm: Arrow3DAlgorithm = Arrow3DAlgorithm.REVERSE_PEEL_3D,
    /** Active playable voxels in sizeX * sizeY * sizeZ; null means full 3D matrix. */
    val activeCells: Set<GridPoint3D>? = null,
    val isHandcrafted: Boolean = false,
    val titleEn: String? = null,
    val titleRo: String? = null,
    val metrics: ArrowLevelMetrics? = null
)

data class ArrowsStats(
    val levelsCompleted: Int = 0,
    val maxLevelUnlocked: Int = 1,
    val completedLevelNumbers: Set<Int> = emptySet(),
    val perfectLevels: Int = 0,
    val totalPlayTimeSeconds: Long = 0L,
    val completed3DLevels: Set<Int> = emptySet(),
    val max3DLevelUnlocked: Int = 1,
    val customLevelsSolved: Int = 0
)

/** Controls whether the Arrows generator tightly fills the shape or carves deliberate hollow chambers/pockets. */
enum class ArrowFillMode {
    SOLID,
    BALANCED,
    HOLLOW
}

/**
 * Difficulty tier calibrating the geometric median between arrow count and cells-per-arrow span,
 * paired with ray-locking bottleneck intensity and bend complexity.
 */
enum class ArrowDifficulty {
    EASY,
    MEDIUM,
    HARD,
    EXPERT,
    EXTREME
}

data class Arrow2DCustomConfig(
    val cols: Int,
    val rows: Int,
    val shape: ArrowBoardShape,
    val algorithm: ArrowGenAlgorithm,
    val seed: Long,
    val difficulty: ArrowDifficulty = ArrowDifficulty.MEDIUM,
    val fillMode: ArrowFillMode = ArrowFillMode.SOLID
)

data class Arrow3DCustomConfig(
    val sizeX: Int,
    val sizeY: Int,
    val sizeZ: Int,
    val shape: ArrowShape3D,
    val algorithm: Arrow3DAlgorithm,
    val seed: Long,
    val difficulty: ArrowDifficulty = ArrowDifficulty.MEDIUM,
    val fillMode: ArrowFillMode = ArrowFillMode.SOLID
)

/** Saved in-progress 2D Arrows session (supports both campaign levels and custom Matrix Lab runs). */
data class SavedArrows2DSession(
    val levelNumber: Int,
    val isCustom: Boolean,
    val cols: Int,
    val rows: Int,
    val shape: ArrowBoardShape,
    val algorithm: ArrowGenAlgorithm,
    val seed: Long,
    val clearedIds: Set<Int>,
    val totalArrows: Int,
    val lives: Int,
    val mistakes: Int,
    val elapsedSeconds: Int,
    val savedAtMs: Long = System.currentTimeMillis(),
    val difficulty: ArrowDifficulty = ArrowDifficulty.MEDIUM,
    val fillMode: ArrowFillMode = ArrowFillMode.SOLID
) {
    fun matches(
        levelNumber: Int,
        customConfig: Arrow2DCustomConfig?
    ): Boolean {
        return if (customConfig != null) {
            isCustom &&
                cols == customConfig.cols &&
                rows == customConfig.rows &&
                shape == customConfig.shape &&
                algorithm == customConfig.algorithm &&
                seed == customConfig.seed &&
                difficulty == customConfig.difficulty &&
                fillMode == customConfig.fillMode
        } else {
            !isCustom && this.levelNumber == levelNumber
        }
    }
}

/** Saved in-progress 3D Arrows session (supports both 3D campaign levels and custom 3D Matrix Lab runs). */
data class SavedArrows3DSession(
    val levelNumber: Int,
    val isCustom: Boolean,
    val sizeX: Int,
    val sizeY: Int,
    val sizeZ: Int,
    val shape: ArrowShape3D,
    val algorithm: Arrow3DAlgorithm,
    val seed: Long,
    val clearedIds: Set<Int>,
    val totalArrows: Int,
    val lives: Int,
    val mistakes: Int,
    val elapsedSeconds: Int,
    val savedAtMs: Long = System.currentTimeMillis(),
    val difficulty: ArrowDifficulty = ArrowDifficulty.MEDIUM,
    val fillMode: ArrowFillMode = ArrowFillMode.SOLID
) {
    fun matches(
        levelNumber: Int,
        customConfig: Arrow3DCustomConfig?
    ): Boolean {
        return if (customConfig != null) {
            isCustom &&
                sizeX == customConfig.sizeX &&
                sizeY == customConfig.sizeY &&
                sizeZ == customConfig.sizeZ &&
                shape == customConfig.shape &&
                algorithm == customConfig.algorithm &&
                seed == customConfig.seed &&
                difficulty == customConfig.difficulty &&
                fillMode == customConfig.fillMode
        } else {
            !isCustom && this.levelNumber == levelNumber
        }
    }
}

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
    data class ArrowsCustomGame(
        val cols: Int,
        val rows: Int,
        val shape: ArrowBoardShape,
        val algorithm: ArrowGenAlgorithm,
        val seed: Long,
        val difficulty: ArrowDifficulty = ArrowDifficulty.MEDIUM,
        val fillMode: ArrowFillMode = ArrowFillMode.SOLID
    ) : AppRoute()
    data class Arrows3DGame(val levelNumber: Int) : AppRoute()
    data class Arrows3DCustomGame(
        val sizeX: Int,
        val sizeY: Int,
        val sizeZ: Int,
        val shape: ArrowShape3D,
        val algorithm: Arrow3DAlgorithm,
        val seed: Long,
        val difficulty: ArrowDifficulty = ArrowDifficulty.MEDIUM,
        val fillMode: ArrowFillMode = ArrowFillMode.SOLID
    ) : AppRoute()
    data object Settings : AppRoute()
    data object BasicRules : AppRoute()
    data object Strategies : AppRoute()
    data class StrategyPractice(val strategyId: String) : AppRoute()
    data object Favorites : AppRoute()
    data object HelpCenter : AppRoute()
    data object About : AppRoute()
}
