package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.GameMode
import com.example.model.LocalPlayerStats
import com.example.model.LocalRunRecord
import com.example.model.WordCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.wordRushDataStore by preferencesDataStore(name = "word_rush_store")

class LocalGameStore(context: Context) {
    private val dataStore = context.applicationContext.wordRushDataStore

    val hasSeenWelcome: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_HAS_SEEN_WELCOME] ?: false
    }

    val soundEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_SOUND_ENABLED] ?: true
    }

    val musicEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_MUSIC_ENABLED] ?: true
    }

    val offlineStats: Flow<LocalPlayerStats> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_LOCAL_STATS_JSON]
        if (raw.isNullOrBlank()) LocalPlayerStats() else decodeStats(raw)
    }

    suspend fun markWelcomeSeen() {
        dataStore.edit { prefs ->
            prefs[KEY_HAS_SEEN_WELCOME] = true
        }
    }

    suspend fun resetWelcomeForTutorial() {
        dataStore.edit { prefs ->
            prefs[KEY_HAS_SEEN_WELCOME] = false
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SOUND_ENABLED] = enabled
        }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_MUSIC_ENABLED] = enabled
        }
    }

    suspend fun incrementCategoryClear(category: WordCategory) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_LOCAL_STATS_JSON]?.let(::decodeStats) ?: LocalPlayerStats()
            val updatedMap = current.categoryClears.toMutableMap()
            val prev = updatedMap[category.id] ?: 0
            updatedMap[category.id] = prev + 1
            prefs[KEY_LOCAL_STATS_JSON] = encodeStats(current.copy(categoryClears = updatedMap))
        }
    }

    suspend fun recordRunLocally(run: LocalRunRecord, queueForCloudSync: Boolean) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_LOCAL_STATS_JSON]?.let(::decodeStats) ?: LocalPlayerStats()

            val newBest45s = if (run.mode == GameMode.TIME_KILLER_45S) {
                maxOf(current.bestScore45s, run.score)
            } else current.bestScore45s

            val newBest2m = if (run.mode == GameMode.TIME_KILLER_2M) {
                maxOf(current.bestScore2m, run.score)
            } else current.bestScore2m

            val newBest5m = if (run.mode == GameMode.TIME_KILLER_5M) {
                maxOf(current.bestScore5m, run.score)
            } else current.bestScore5m

            val newBestSolo = if (run.mode == GameMode.SOLO_CATEGORY) {
                maxOf(current.bestScoreSolo, run.score)
            } else current.bestScoreSolo

            var newStreak = current.dailyStreak
            var newLastDaily = current.lastDailyDate
            if (run.mode == GameMode.DAILY_CHALLENGE && !run.challengeDate.isNullOrBlank()) {
                if (current.lastDailyDate != run.challengeDate) {
                    newStreak = current.dailyStreak + 1
                    newLastDaily = run.challengeDate
                }
            }

            val updatedRecent = (listOf(run) + current.recentRuns).take(30)
            val updatedPending = if (queueForCloudSync) {
                (current.pendingSyncRuns + run).distinctBy { it.runId }.takeLast(30)
            } else {
                current.pendingSyncRuns
            }

            val updated = current.copy(
                bestScore45s = newBest45s,
                bestScore2m = newBest2m,
                bestScore5m = newBest5m,
                bestScoreSolo = newBestSolo,
                totalScore = current.totalScore + run.score,
                totalWordsFound = current.totalWordsFound + run.wordsFoundCount,
                gamesPlayed = current.gamesPlayed + 1,
                dailyStreak = newStreak,
                lastDailyDate = newLastDaily,
                recentRuns = updatedRecent,
                pendingSyncRuns = updatedPending
            )
            prefs[KEY_LOCAL_STATS_JSON] = encodeStats(updated)
        }
    }

    suspend fun clearSyncedRuns(syncedRunIds: Set<String>) {
        if (syncedRunIds.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_LOCAL_STATS_JSON]?.let(::decodeStats) ?: return@edit
            val remaining = current.pendingSyncRuns.filterNot { it.runId in syncedRunIds }
            prefs[KEY_LOCAL_STATS_JSON] = encodeStats(current.copy(pendingSyncRuns = remaining))
        }
    }

    private fun encodeStats(stats: LocalPlayerStats): String {
        val clearsObj = JSONObject().apply {
            stats.categoryClears.forEach { (k, v) -> put(k, v) }
        }
        val root = JSONObject().apply {
            put("bestScore45s", stats.bestScore45s)
            put("bestScore2m", stats.bestScore2m)
            put("bestScore5m", stats.bestScore5m)
            put("bestScoreSolo", stats.bestScoreSolo)
            put("totalScore", stats.totalScore)
            put("totalWordsFound", stats.totalWordsFound)
            put("gamesPlayed", stats.gamesPlayed)
            put("dailyStreak", stats.dailyStreak)
            put("lastDailyDate", stats.lastDailyDate ?: JSONObject.NULL)
            put("categoryClears", clearsObj)
            put("recentRuns", encodeRunsArray(stats.recentRuns))
            put("pendingSyncRuns", encodeRunsArray(stats.pendingSyncRuns))
        }
        return root.toString()
    }

    private fun encodeRunsArray(runs: List<LocalRunRecord>): JSONArray {
        return JSONArray().apply {
            runs.forEach { run ->
                put(JSONObject().apply {
                    put("runId", run.runId)
                    put("mode", run.mode.id)
                    put("score", run.score)
                    put("wordsFoundCount", run.wordsFoundCount)
                    put("totalPossibleWords", run.totalPossibleWords)
                    put("letters", run.letters)
                    put("durationSeconds", run.durationSeconds)
                    put("categoryId", run.categoryId)
                    put("challengeDate", run.challengeDate ?: JSONObject.NULL)
                    put("timestampMillis", run.timestampMillis)
                })
            }
        }
    }

    private fun decodeStats(raw: String): LocalPlayerStats {
        return try {
            val root = JSONObject(raw)
            val lastDailyRaw = root.optString("lastDailyDate", "")
            val clearsObj = root.optJSONObject("categoryClears")
            val clearsMap = buildMap<String, Int> {
                if (clearsObj != null) {
                    val keys = clearsObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        put(key, clearsObj.optInt(key, 0))
                    }
                }
            }
            LocalPlayerStats(
                bestScore45s = root.optInt("bestScore45s", 0),
                bestScore2m = root.optInt("bestScore2m", 0),
                bestScore5m = root.optInt("bestScore5m", 0),
                bestScoreSolo = root.optInt("bestScoreSolo", 0),
                totalScore = root.optInt("totalScore", 0),
                totalWordsFound = root.optInt("totalWordsFound", 0),
                gamesPlayed = root.optInt("gamesPlayed", 0),
                dailyStreak = root.optInt("dailyStreak", 0),
                lastDailyDate = lastDailyRaw.takeIf { it.isNotBlank() && it != "null" },
                categoryClears = clearsMap,
                recentRuns = decodeRunsArray(root.optJSONArray("recentRuns")),
                pendingSyncRuns = decodeRunsArray(root.optJSONArray("pendingSyncRuns"))
            )
        } catch (_: Exception) {
            LocalPlayerStats()
        }
    }

    private fun decodeRunsArray(arr: JSONArray?): List<LocalRunRecord> {
        if (arr == null) return emptyList()
        val list = mutableListOf<LocalRunRecord>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val challengeRaw = obj.optString("challengeDate", "")
            list.add(
                LocalRunRecord(
                    runId = obj.optString("runId", "local_$i"),
                    mode = GameMode.fromId(obj.optString("mode", GameMode.TIME_KILLER_45S.id)),
                    score = obj.optInt("score", 0),
                    wordsFoundCount = obj.optInt("wordsFoundCount", 0),
                    totalPossibleWords = obj.optInt("totalPossibleWords", 1).coerceAtLeast(1),
                    letters = obj.optString("letters", ""),
                    durationSeconds = obj.optInt("durationSeconds", 45).coerceAtLeast(1),
                    categoryId = obj.optString("categoryId", WordCategory.ALL.id),
                    challengeDate = challengeRaw.takeIf { it.isNotBlank() && it != "null" },
                    timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis())
                )
            )
        }
        return list
    }

    private companion object {
        val KEY_HAS_SEEN_WELCOME = booleanPreferencesKey("has_seen_welcome")
        val KEY_SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val KEY_MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val KEY_LOCAL_STATS_JSON = stringPreferencesKey("local_stats_json")
    }
}
