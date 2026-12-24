package com.sudokunoads.app.data

import android.content.Context
import com.sudokunoads.app.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * 100% local, offline persistence using SharedPreferences + built-in org.json.
 * Zero network calls, zero external database bloat.
 */
class AppRepository(context: Context) {

    private val prefs = context.getSharedPreferences("sudoku_no_ads_store", Context.MODE_PRIVATE)

    // --- Settings ---

    fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching {
            val o = JSONObject(raw)
            AppSettings(
                language = runCatching { AppLanguage.valueOf(o.optString("language", "AUTO")) }.getOrDefault(AppLanguage.AUTO),
                themeMode = runCatching { ThemeMode.valueOf(o.optString("themeMode", "LIGHT")) }.getOrDefault(ThemeMode.LIGHT),
                boardTheme = runCatching { BoardTheme.valueOf(o.optString("boardTheme", "CLASSIC")) }.getOrDefault(BoardTheme.CLASSIC),
                audioEffect = o.optBoolean("audioEffect", true),
                vibration = o.optBoolean("vibration", true),
                timerEnabled = o.optBoolean("timerEnabled", true),
                mistakeLimit = o.optBoolean("mistakeLimit", true),
                numberFirst = o.optBoolean("numberFirst", false),
                highlightPeer = o.optBoolean("highlightPeer", true),
                highlightSameNumbers = o.optBoolean("highlightSameNumbers", true),
                autoRemoveNotes = o.optBoolean("autoRemoveNotes", true),
                autoSelectNextNumber = o.optBoolean("autoSelectNextNumber", true),
                autoComplete = o.optBoolean("autoComplete", true),
                puzzleCompletionRate = o.optBoolean("puzzleCompletionRate", true),
                showScore = o.optBoolean("showScore", true),
                animatedScoring = o.optBoolean("animatedScoring", true),
                completionAnimation = o.optBoolean("completionAnimation", true),
                midGameBoostAnimation = o.optBoolean("midGameBoostAnimation", true),
                lightningModeDefault = o.optBoolean("lightningModeDefault", false),
                remainingNumbers = o.optBoolean("remainingNumbers", true),
                smartHint = o.optBoolean("smartHint", true),
                numberSizeScale = o.optDouble("numberSizeScale", 1.0).toFloat().coerceIn(0.75f, 1.35f)
            )
        }.getOrDefault(AppSettings())
    }

    fun saveSettings(s: AppSettings) {
        val o = JSONObject().apply {
            put("language", s.language.name)
            put("themeMode", s.themeMode.name)
            put("boardTheme", s.boardTheme.name)
            put("audioEffect", s.audioEffect)
            put("vibration", s.vibration)
            put("timerEnabled", s.timerEnabled)
            put("mistakeLimit", s.mistakeLimit)
            put("numberFirst", s.numberFirst)
            put("highlightPeer", s.highlightPeer)
            put("highlightSameNumbers", s.highlightSameNumbers)
            put("autoRemoveNotes", s.autoRemoveNotes)
            put("autoSelectNextNumber", s.autoSelectNextNumber)
            put("autoComplete", s.autoComplete)
            put("puzzleCompletionRate", s.puzzleCompletionRate)
            put("showScore", s.showScore)
            put("animatedScoring", s.animatedScoring)
            put("completionAnimation", s.completionAnimation)
            put("midGameBoostAnimation", s.midGameBoostAnimation)
            put("lightningModeDefault", s.lightningModeDefault)
            put("remainingNumbers", s.remainingNumbers)
            put("smartHint", s.smartHint)
            put("numberSizeScale", s.numberSizeScale.toDouble())
        }
        prefs.edit().putString(KEY_SETTINGS, o.toString()).apply()
    }

    // --- Profile ---

    fun loadProfile(): PlayerProfile {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return PlayerProfile()
        return runCatching {
            val o = JSONObject(raw)
            PlayerProfile(
                name = o.optString("name", "Player"),
                avatarIndex = o.optInt("avatarIndex", 0),
                coins = o.optInt("coins", 100),
                brainScore = o.optInt("brainScore", 0),
                dailyStreak = o.optInt("dailyStreak", 0),
                lastDailyCompletedDate = o.optString("lastDailyCompletedDate", "").ifBlank { null },
                lastDailyGiftDate = o.optString("lastDailyGiftDate", "").ifBlank { null },
                totalPlayTimeSeconds = o.optLong("totalPlayTimeSeconds", 0L)
            )
        }.getOrDefault(PlayerProfile())
    }

    fun saveProfile(p: PlayerProfile) {
        val o = JSONObject().apply {
            put("name", p.name)
            put("avatarIndex", p.avatarIndex)
            put("coins", p.coins)
            put("brainScore", p.brainScore)
            put("dailyStreak", p.dailyStreak)
            put("lastDailyCompletedDate", p.lastDailyCompletedDate ?: "")
            put("lastDailyGiftDate", p.lastDailyGiftDate ?: "")
            put("totalPlayTimeSeconds", p.totalPlayTimeSeconds)
        }
        prefs.edit().putString(KEY_PROFILE, o.toString()).apply()
    }

    // --- Difficulty Stats ---

    fun loadAllStats(): Map<Difficulty, DifficultyStats> {
        val raw = prefs.getString(KEY_STATS, null) ?: return Difficulty.entries.associateWith { DifficultyStats() }
        return runCatching {
            val o = JSONObject(raw)
            Difficulty.entries.associateWith { d ->
                val item = o.optJSONObject(d.name)
                if (item == null) {
                    DifficultyStats()
                } else {
                    DifficultyStats(
                        gamesWon = item.optInt("gamesWon", 0),
                        gamesPlayed = item.optInt("gamesPlayed", 0),
                        perfectWins = item.optInt("perfectWins", 0),
                        currentWinStreak = item.optInt("currentWinStreak", 0),
                        bestWinStreak = item.optInt("bestWinStreak", 0),
                        bestTimeSeconds = if (item.has("bestTimeSeconds") && !item.isNull("bestTimeSeconds")) item.getInt("bestTimeSeconds") else null,
                        totalTimeSeconds = item.optLong("totalTimeSeconds", 0L),
                        stars = item.optInt("stars", 0)
                    )
                }
            }
        }.getOrDefault(Difficulty.entries.associateWith { DifficultyStats() })
    }

    fun saveAllStats(stats: Map<Difficulty, DifficultyStats>) {
        val o = JSONObject()
        for ((d, s) in stats) {
            o.put(d.name, JSONObject().apply {
                put("gamesWon", s.gamesWon)
                put("gamesPlayed", s.gamesPlayed)
                put("perfectWins", s.perfectWins)
                put("currentWinStreak", s.currentWinStreak)
                put("bestWinStreak", s.bestWinStreak)
                if (s.bestTimeSeconds != null) put("bestTimeSeconds", s.bestTimeSeconds) else put("bestTimeSeconds", JSONObject.NULL)
                put("totalTimeSeconds", s.totalTimeSeconds)
                put("stars", s.stars)
            })
        }
        prefs.edit().putString(KEY_STATS, o.toString()).apply()
    }

    // --- Daily Challenge Completions ---

    fun loadDailyCompletedDates(): Set<String> {
        val arr = prefs.getStringSet(KEY_DAILY_DATES, emptySet()) ?: emptySet()
        return arr.toSet()
    }

    fun saveDailyCompletedDates(dates: Set<String>) {
        prefs.edit().putStringSet(KEY_DAILY_DATES, dates).apply()
    }

    fun loadDailyBestTime(): Int? {
        val v = prefs.getInt(KEY_DAILY_BEST_TIME, -1)
        return if (v >= 0) v else null
    }

    fun saveDailyBestTime(seconds: Int) {
        prefs.edit().putInt(KEY_DAILY_BEST_TIME, seconds).apply()
    }

    fun loadDailyPerfectWins(): Int = prefs.getInt(KEY_DAILY_PERFECT, 0)
    fun saveDailyPerfectWins(count: Int) {
        prefs.edit().putInt(KEY_DAILY_PERFECT, count).apply()
    }

    // --- Arrows Stats ---

    fun loadArrowsStats(): ArrowsStats {
        val raw = prefs.getString(KEY_ARROWS_STATS, null) ?: return ArrowsStats()
        return runCatching {
            val o = JSONObject(raw)
            val setArr = o.optJSONArray("completedLevelNumbers") ?: JSONArray()
            val completed = buildSet {
                for (i in 0 until setArr.length()) add(setArr.getInt(i))
            }
            val set3DArr = o.optJSONArray("completed3DLevels") ?: JSONArray()
            val completed3D = buildSet {
                for (i in 0 until set3DArr.length()) add(set3DArr.getInt(i))
            }
            ArrowsStats(
                levelsCompleted = o.optInt("levelsCompleted", completed.size),
                maxLevelUnlocked = o.optInt("maxLevelUnlocked", 1),
                completedLevelNumbers = completed,
                perfectLevels = o.optInt("perfectLevels", 0),
                totalPlayTimeSeconds = o.optLong("totalPlayTimeSeconds", 0L),
                completed3DLevels = completed3D,
                max3DLevelUnlocked = o.optInt("max3DLevelUnlocked", 1),
                customLevelsSolved = o.optInt("customLevelsSolved", 0)
            )
        }.getOrDefault(ArrowsStats())
    }

    fun saveArrowsStats(s: ArrowsStats) {
        val o = JSONObject().apply {
            put("levelsCompleted", s.levelsCompleted)
            put("maxLevelUnlocked", s.maxLevelUnlocked)
            put("completedLevelNumbers", JSONArray(s.completedLevelNumbers.sorted()))
            put("perfectLevels", s.perfectLevels)
            put("totalPlayTimeSeconds", s.totalPlayTimeSeconds)
            put("completed3DLevels", JSONArray(s.completed3DLevels.sorted()))
            put("max3DLevelUnlocked", s.max3DLevelUnlocked)
            put("customLevelsSolved", s.customLevelsSolved)
        }
        prefs.edit().putString(KEY_ARROWS_STATS, o.toString()).apply()
    }

    // --- Active Arrows 2D / 3D Paused Sessions ---

    fun loadActiveArrows2D(): SavedArrows2DSession? {
        val raw = prefs.getString(KEY_ACTIVE_ARROWS_2D, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val clearedArr = o.optJSONArray("clearedIds") ?: JSONArray()
            val cleared = buildSet {
                for (i in 0 until clearedArr.length()) add(clearedArr.getInt(i))
            }
            SavedArrows2DSession(
                levelNumber = o.optInt("levelNumber", 0),
                isCustom = o.optBoolean("isCustom", false),
                cols = o.getInt("cols"),
                rows = o.getInt("rows"),
                shape = runCatching { ArrowBoardShape.valueOf(o.getString("shape")) }.getOrDefault(ArrowBoardShape.MATRIX),
                algorithm = runCatching { ArrowGenAlgorithm.valueOf(o.getString("algorithm")) }.getOrDefault(ArrowGenAlgorithm.REVERSE_PEEL),
                seed = o.optLong("seed", 0L),
                clearedIds = cleared,
                totalArrows = o.optInt("totalArrows", 1),
                lives = o.optInt("lives", 3).coerceIn(1, 3),
                mistakes = o.optInt("mistakes", 0).coerceAtLeast(0),
                elapsedSeconds = o.optInt("elapsedSeconds", 0).coerceAtLeast(0),
                savedAtMs = o.optLong("savedAtMs", System.currentTimeMillis()),
                difficulty = runCatching { ArrowDifficulty.valueOf(o.optString("difficulty", ArrowDifficulty.MEDIUM.name)) }
                    .getOrDefault(ArrowDifficulty.MEDIUM),
                fillMode = runCatching { ArrowFillMode.valueOf(o.optString("fillMode", ArrowFillMode.SOLID.name)) }
                    .getOrDefault(ArrowFillMode.SOLID)
            )
        }.getOrNull()
    }

    fun saveActiveArrows2D(session: SavedArrows2DSession?) {
        if (session == null) {
            prefs.edit().remove(KEY_ACTIVE_ARROWS_2D).apply()
            return
        }
        val o = JSONObject().apply {
            put("levelNumber", session.levelNumber)
            put("isCustom", session.isCustom)
            put("cols", session.cols)
            put("rows", session.rows)
            put("shape", session.shape.name)
            put("algorithm", session.algorithm.name)
            put("seed", session.seed)
            put("clearedIds", JSONArray(session.clearedIds.sorted()))
            put("totalArrows", session.totalArrows)
            put("lives", session.lives)
            put("mistakes", session.mistakes)
            put("elapsedSeconds", session.elapsedSeconds)
            put("savedAtMs", session.savedAtMs)
            put("difficulty", session.difficulty.name)
            put("fillMode", session.fillMode.name)
        }
        prefs.edit().putString(KEY_ACTIVE_ARROWS_2D, o.toString()).apply()
    }

    fun loadActiveArrows3D(): SavedArrows3DSession? {
        val raw = prefs.getString(KEY_ACTIVE_ARROWS_3D, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val clearedArr = o.optJSONArray("clearedIds") ?: JSONArray()
            val cleared = buildSet {
                for (i in 0 until clearedArr.length()) add(clearedArr.getInt(i))
            }
            SavedArrows3DSession(
                levelNumber = o.optInt("levelNumber", 0),
                isCustom = o.optBoolean("isCustom", false),
                sizeX = o.getInt("sizeX"),
                sizeY = o.getInt("sizeY"),
                sizeZ = o.getInt("sizeZ"),
                shape = runCatching { ArrowShape3D.valueOf(o.getString("shape")) }.getOrDefault(ArrowShape3D.CUBE),
                algorithm = runCatching { Arrow3DAlgorithm.valueOf(o.getString("algorithm")) }.getOrDefault(Arrow3DAlgorithm.REVERSE_PEEL_3D),
                seed = o.optLong("seed", 0L),
                clearedIds = cleared,
                totalArrows = o.optInt("totalArrows", 1),
                lives = o.optInt("lives", 3).coerceIn(1, 3),
                mistakes = o.optInt("mistakes", 0).coerceAtLeast(0),
                elapsedSeconds = o.optInt("elapsedSeconds", 0).coerceAtLeast(0),
                savedAtMs = o.optLong("savedAtMs", System.currentTimeMillis()),
                difficulty = runCatching { ArrowDifficulty.valueOf(o.optString("difficulty", ArrowDifficulty.MEDIUM.name)) }
                    .getOrDefault(ArrowDifficulty.MEDIUM),
                fillMode = runCatching { ArrowFillMode.valueOf(o.optString("fillMode", ArrowFillMode.SOLID.name)) }
                    .getOrDefault(ArrowFillMode.SOLID)
            )
        }.getOrNull()
    }

    fun saveActiveArrows3D(session: SavedArrows3DSession?) {
        if (session == null) {
            prefs.edit().remove(KEY_ACTIVE_ARROWS_3D).apply()
            return
        }
        val o = JSONObject().apply {
            put("levelNumber", session.levelNumber)
            put("isCustom", session.isCustom)
            put("sizeX", session.sizeX)
            put("sizeY", session.sizeY)
            put("sizeZ", session.sizeZ)
            put("shape", session.shape.name)
            put("algorithm", session.algorithm.name)
            put("seed", session.seed)
            put("clearedIds", JSONArray(session.clearedIds.sorted()))
            put("totalArrows", session.totalArrows)
            put("lives", session.lives)
            put("mistakes", session.mistakes)
            put("elapsedSeconds", session.elapsedSeconds)
            put("savedAtMs", session.savedAtMs)
            put("difficulty", session.difficulty.name)
            put("fillMode", session.fillMode.name)
        }
        prefs.edit().putString(KEY_ACTIVE_ARROWS_3D, o.toString()).apply()
    }

    // --- Active Sudoku Game ---

    fun loadActiveGame(): SudokuGameState? {
        val raw = prefs.getString(KEY_ACTIVE_GAME, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val difficulty = Difficulty.valueOf(o.getString("difficulty"))
            val puzzle = o.getJSONArray("puzzle").toIntList()
            val solution = o.getJSONArray("solution").toIntList()
            val values = o.getJSONArray("values").toIntList()
            val notes = o.getJSONArray("notes").toIntList()
            val errorCells = o.optJSONArray("errorCells")?.toIntList()?.toSet() ?: emptySet()
            val scoredCells = o.optJSONArray("scoredCells")?.toIntList()?.toSet() ?: emptySet()
            SudokuGameState(
                id = o.getString("id"),
                difficulty = difficulty,
                gridSize = o.getInt("gridSize"),
                boxSize = o.getInt("boxSize"),
                puzzle = puzzle,
                solution = solution,
                values = values,
                notes = notes,
                errorCells = errorCells,
                selectedIndex = if (o.has("selectedIndex") && !o.isNull("selectedIndex")) o.getInt("selectedIndex") else null,
                pencilMode = o.optBoolean("pencilMode", false),
                lightningMode = o.optBoolean("lightningMode", false),
                score = o.optInt("score", 0),
                mistakes = o.optInt("mistakes", 0),
                elapsedSeconds = o.optInt("elapsedSeconds", 0),
                initialEmptyCount = o.optInt("initialEmptyCount", puzzle.count { it == 0 }),
                scoredCells = scoredCells,
                isDaily = o.optBoolean("isDaily", false),
                dailyDateKey = o.optString("dailyDateKey", "").ifBlank { null },
                isFavorite = o.optBoolean("isFavorite", false),
                isCompleted = o.optBoolean("isCompleted", false),
                isFailed = o.optBoolean("isFailed", false),
                midGameBoostShown = o.optBoolean("midGameBoostShown", false),
                createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
            )
        }.getOrNull()
    }

    fun saveActiveGame(state: SudokuGameState?) {
        if (state == null) {
            prefs.edit().remove(KEY_ACTIVE_GAME).apply()
            return
        }
        val o = JSONObject().apply {
            put("id", state.id)
            put("difficulty", state.difficulty.name)
            put("gridSize", state.gridSize)
            put("boxSize", state.boxSize)
            put("puzzle", JSONArray(state.puzzle))
            put("solution", JSONArray(state.solution))
            put("values", JSONArray(state.values))
            put("notes", JSONArray(state.notes))
            put("errorCells", JSONArray(state.errorCells.toList()))
            if (state.selectedIndex != null) put("selectedIndex", state.selectedIndex) else put("selectedIndex", JSONObject.NULL)
            put("pencilMode", state.pencilMode)
            put("lightningMode", state.lightningMode)
            put("score", state.score)
            put("mistakes", state.mistakes)
            put("elapsedSeconds", state.elapsedSeconds)
            put("initialEmptyCount", state.initialEmptyCount)
            put("scoredCells", JSONArray(state.scoredCells.toList()))
            put("isDaily", state.isDaily)
            put("dailyDateKey", state.dailyDateKey ?: "")
            put("isFavorite", state.isFavorite)
            put("isCompleted", state.isCompleted)
            put("isFailed", state.isFailed)
            put("midGameBoostShown", state.midGameBoostShown)
            put("createdAtMs", state.createdAtMs)
        }
        prefs.edit().putString(KEY_ACTIVE_GAME, o.toString()).apply()
    }

    // --- Favorites ---

    fun loadFavorites(): List<FavoritePuzzle> {
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        FavoritePuzzle(
                            id = o.getString("id"),
                            difficulty = Difficulty.valueOf(o.getString("difficulty")),
                            gridSize = o.getInt("gridSize"),
                            boxSize = o.getInt("boxSize"),
                            puzzle = o.getJSONArray("puzzle").toIntList(),
                            solution = o.getJSONArray("solution").toIntList(),
                            savedAtMs = o.optLong("savedAtMs", 0L),
                            label = o.optString("label", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveFavorites(favs: List<FavoritePuzzle>) {
        val arr = JSONArray()
        for (f in favs) {
            arr.put(JSONObject().apply {
                put("id", f.id)
                put("difficulty", f.difficulty.name)
                put("gridSize", f.gridSize)
                put("boxSize", f.boxSize)
                put("puzzle", JSONArray(f.puzzle))
                put("solution", JSONArray(f.solution))
                put("savedAtMs", f.savedAtMs)
                put("label", f.label)
            })
        }
        prefs.edit().putString(KEY_FAVORITES, arr.toString()).apply()
    }

    // --- Strategy Practice Counts ---

    fun loadPracticeCounts(): Map<String, Int> {
        val raw = prefs.getString(KEY_PRACTICE_COUNTS, null) ?: return emptyMap()
        return runCatching {
            val o = JSONObject(raw)
            buildMap {
                val keys = o.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, o.optInt(k, 0))
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun savePracticeCounts(counts: Map<String, Int>) {
        val o = JSONObject()
        for ((k, v) in counts) o.put(k, v)
        prefs.edit().putString(KEY_PRACTICE_COUNTS, o.toString()).apply()
    }

    private fun JSONArray.toIntList(): List<Int> = List(length()) { getInt(it) }

    companion object {
        private const val KEY_SETTINGS = "settings_v1"
        private const val KEY_PROFILE = "profile_v1"
        private const val KEY_STATS = "stats_v1"
        private const val KEY_DAILY_DATES = "daily_dates_v1"
        private const val KEY_DAILY_BEST_TIME = "daily_best_time_v1"
        private const val KEY_DAILY_PERFECT = "daily_perfect_v1"
        private const val KEY_ARROWS_STATS = "arrows_stats_v1"
        private const val KEY_ACTIVE_ARROWS_2D = "active_arrows_2d_v1"
        private const val KEY_ACTIVE_ARROWS_3D = "active_arrows_3d_v1"
        private const val KEY_ACTIVE_GAME = "active_game_v1"
        private const val KEY_FAVORITES = "favorites_v1"
        private const val KEY_PRACTICE_COUNTS = "practice_counts_v1"

        fun todayKey(): String {
            val d = LocalDate.now()
            return "%04d-%02d-%02d".format(d.year, d.monthValue, d.dayOfMonth)
        }
    }
}
