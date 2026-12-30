package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "qaamuus_prefs")

enum class ThemeMode {
    DARK,
    SYSTEM,
    LIGHT
}

data class WordSuggestion(
    val id: Long,
    val word: String,
    val type: String,
    val details: String,
    val createdAt: Long
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dailyNotificationEnabled: Boolean = true,
    val readingFontScale: Float = 1.0f,
    val wordOfDayId: Long = -1L,
    val wordOfDayEpochDay: Long = -1L,
    val seedVersionLoaded: Int = 0,
    val savedSuggestions: List<WordSuggestion> = emptyList(),
    val gameCurrentStreak: Int = 0,
    val gameBestScore: Int = 0,
    val gameDailyCompletedEpochDay: Long = -1L,
    val gameDailyWon: Boolean = false,
    val gameTotalPlayed: Int = 0,
    val gameTotalCorrect: Int = 0,
    val ereyleCurrentStreak: Int = 0,
    val ereyleBestStreak: Int = 0,
    val ereyleTotalPlayed: Int = 0,
    val ereyleTotalWon: Int = 0,
    val ereyleDailyEpochDay: Long = -1L,
    val ereyleDailyGuesses: List<String> = emptyList(),
    val ereyleDailyFinished: Boolean = false,
    val ereyleDailyWon: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DAILY_NOTIFICATION = booleanPreferencesKey("daily_notification")
        val READING_FONT_SCALE = floatPreferencesKey("reading_font_scale")
        val WOTD_ID = longPreferencesKey("wotd_id")
        val WOTD_DAY = longPreferencesKey("wotd_day")
        val SEED_VERSION = intPreferencesKey("seed_version")
        val SUGGESTIONS_JSON = stringPreferencesKey("suggestions_json")
        val GAME_STREAK = intPreferencesKey("game_streak")
        val GAME_BEST_SCORE = intPreferencesKey("game_best_score")
        val GAME_DAILY_DAY = longPreferencesKey("game_daily_day")
        val GAME_DAILY_WON = booleanPreferencesKey("game_daily_won")
        val GAME_TOTAL_PLAYED = intPreferencesKey("game_total_played")
        val GAME_TOTAL_CORRECT = intPreferencesKey("game_total_correct")
        val EREYLE_STREAK = intPreferencesKey("ereyle_streak")
        val EREYLE_BEST_STREAK = intPreferencesKey("ereyle_best_streak")
        val EREYLE_TOTAL_PLAYED = intPreferencesKey("ereyle_total_played")
        val EREYLE_TOTAL_WON = intPreferencesKey("ereyle_total_won")
        val EREYLE_DAILY_DAY = longPreferencesKey("ereyle_daily_day")
        val EREYLE_DAILY_GUESSES = stringPreferencesKey("ereyle_daily_guesses")
        val EREYLE_DAILY_FINISHED = booleanPreferencesKey("ereyle_daily_finished")
        val EREYLE_DAILY_WON = booleanPreferencesKey("ereyle_daily_won")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val themeMode = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.DARK)
        val scale = (prefs[Keys.READING_FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.35f)
        val dailyGuessesRaw = prefs[Keys.EREYLE_DAILY_GUESSES].orEmpty()
        val dailyGuesses = dailyGuessesRaw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        UserPreferences(
            themeMode = themeMode,
            dailyNotificationEnabled = prefs[Keys.DAILY_NOTIFICATION] ?: true,
            readingFontScale = scale,
            wordOfDayId = prefs[Keys.WOTD_ID] ?: -1L,
            wordOfDayEpochDay = prefs[Keys.WOTD_DAY] ?: -1L,
            seedVersionLoaded = prefs[Keys.SEED_VERSION] ?: 0,
            savedSuggestions = parseSuggestions(prefs[Keys.SUGGESTIONS_JSON]),
            gameCurrentStreak = prefs[Keys.GAME_STREAK] ?: 0,
            gameBestScore = prefs[Keys.GAME_BEST_SCORE] ?: 0,
            gameDailyCompletedEpochDay = prefs[Keys.GAME_DAILY_DAY] ?: -1L,
            gameDailyWon = prefs[Keys.GAME_DAILY_WON] ?: false,
            gameTotalPlayed = prefs[Keys.GAME_TOTAL_PLAYED] ?: 0,
            gameTotalCorrect = prefs[Keys.GAME_TOTAL_CORRECT] ?: 0,
            ereyleCurrentStreak = prefs[Keys.EREYLE_STREAK] ?: 0,
            ereyleBestStreak = prefs[Keys.EREYLE_BEST_STREAK] ?: 0,
            ereyleTotalPlayed = prefs[Keys.EREYLE_TOTAL_PLAYED] ?: 0,
            ereyleTotalWon = prefs[Keys.EREYLE_TOTAL_WON] ?: 0,
            ereyleDailyEpochDay = prefs[Keys.EREYLE_DAILY_DAY] ?: -1L,
            ereyleDailyGuesses = dailyGuesses,
            ereyleDailyFinished = prefs[Keys.EREYLE_DAILY_FINISHED] ?: false,
            ereyleDailyWon = prefs[Keys.EREYLE_DAILY_WON] ?: false
        )
    }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDailyNotificationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DAILY_NOTIFICATION] = enabled }
    }

    suspend fun setReadingFontScale(scale: Float) {
        context.dataStore.edit { it[Keys.READING_FONT_SCALE] = scale.coerceIn(0.85f, 1.35f) }
    }

    suspend fun setWordOfDay(wordId: Long, epochDay: Long) {
        context.dataStore.edit {
            it[Keys.WOTD_ID] = wordId
            it[Keys.WOTD_DAY] = epochDay
        }
    }

    suspend fun setSeedVersionLoaded(version: Int) {
        context.dataStore.edit { it[Keys.SEED_VERSION] = version }
    }

    suspend fun recordGameAnswer(
        isCorrect: Boolean,
        isDailyChallenge: Boolean,
        epochDay: Long
    ) {
        context.dataStore.edit { prefs ->
            val currentStreak = prefs[Keys.GAME_STREAK] ?: 0
            val currentBest = prefs[Keys.GAME_BEST_SCORE] ?: 0
            val newStreak = if (isCorrect) currentStreak + 1 else 0
            prefs[Keys.GAME_STREAK] = newStreak
            prefs[Keys.GAME_BEST_SCORE] = maxOf(currentBest, newStreak)
            prefs[Keys.GAME_TOTAL_PLAYED] = (prefs[Keys.GAME_TOTAL_PLAYED] ?: 0) + 1
            if (isCorrect) {
                prefs[Keys.GAME_TOTAL_CORRECT] = (prefs[Keys.GAME_TOTAL_CORRECT] ?: 0) + 1
            }
            if (isDailyChallenge) {
                prefs[Keys.GAME_DAILY_DAY] = epochDay
                prefs[Keys.GAME_DAILY_WON] = isCorrect
            }
        }
    }

    suspend fun saveEreyLeDailyProgress(
        epochDay: Long,
        guesses: List<String>,
        finished: Boolean,
        won: Boolean
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EREYLE_DAILY_DAY] = epochDay
            prefs[Keys.EREYLE_DAILY_GUESSES] = guesses.joinToString(",")
            prefs[Keys.EREYLE_DAILY_FINISHED] = finished
            prefs[Keys.EREYLE_DAILY_WON] = won
        }
    }

    suspend fun recordEreyLeResult(
        won: Boolean,
        isDaily: Boolean,
        epochDay: Long,
        guesses: List<String>
    ) {
        context.dataStore.edit { prefs ->
            val streak = prefs[Keys.EREYLE_STREAK] ?: 0
            val best = prefs[Keys.EREYLE_BEST_STREAK] ?: 0
            val nextStreak = if (won) streak + 1 else 0
            prefs[Keys.EREYLE_STREAK] = nextStreak
            prefs[Keys.EREYLE_BEST_STREAK] = maxOf(best, nextStreak)
            prefs[Keys.EREYLE_TOTAL_PLAYED] = (prefs[Keys.EREYLE_TOTAL_PLAYED] ?: 0) + 1
            if (won) {
                prefs[Keys.EREYLE_TOTAL_WON] = (prefs[Keys.EREYLE_TOTAL_WON] ?: 0) + 1
            }
            if (isDaily) {
                prefs[Keys.EREYLE_DAILY_DAY] = epochDay
                prefs[Keys.EREYLE_DAILY_GUESSES] = guesses.joinToString(",")
                prefs[Keys.EREYLE_DAILY_FINISHED] = true
                prefs[Keys.EREYLE_DAILY_WON] = won
            }
        }
    }

    suspend fun addSuggestion(word: String, type: String, details: String): WordSuggestion {
        val item = WordSuggestion(
            id = System.currentTimeMillis(),
            word = word.trim(),
            type = type.trim(),
            details = details.trim(),
            createdAt = System.currentTimeMillis()
        )
        context.dataStore.edit { prefs ->
            val current = parseSuggestions(prefs[Keys.SUGGESTIONS_JSON]).toMutableList()
            current.add(0, item)
            prefs[Keys.SUGGESTIONS_JSON] = serializeSuggestions(current.take(50))
        }
        return item
    }

    suspend fun deleteSuggestion(id: Long) {
        context.dataStore.edit { prefs ->
            val current = parseSuggestions(prefs[Keys.SUGGESTIONS_JSON]).filterNot { it.id == id }
            prefs[Keys.SUGGESTIONS_JSON] = serializeSuggestions(current)
        }
    }

    suspend fun clearSuggestions() {
        context.dataStore.edit { it.remove(Keys.SUGGESTIONS_JSON) }
    }

    private fun parseSuggestions(raw: String?): List<WordSuggestion> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        WordSuggestion(
                            id = obj.optLong("id", i.toLong()),
                            word = obj.optString("word"),
                            type = obj.optString("type"),
                            details = obj.optString("details"),
                            createdAt = obj.optLong("createdAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeSuggestions(items: List<WordSuggestion>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("word", item.word)
                    put("type", item.type)
                    put("details", item.details)
                    put("createdAt", item.createdAt)
                }
            )
        }
        return arr.toString()
    }
}
