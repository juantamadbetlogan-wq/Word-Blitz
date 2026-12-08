package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ChallengeTaskTier
import com.example.model.GameMode
import com.example.model.LocalPlayerStats
import com.example.model.LocalRunRecord
import com.example.model.WordCategory
import com.example.util.AvatarCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.wordRushDataStore by preferencesDataStore(name = "word_rush_store")

data class ChallengeMilestoneOutcome(
    val newChallengesCount: Int,
    val unlockedCategories: List<WordCategory>,
    val bonusCoinsAwarded: Int,
    val completedTiers: List<ChallengeTaskTier>
)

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

    suspend fun setAvatarId(avatarId: String) {
        val safeAvatar = AvatarCatalog.sanitizeAvatarId(avatarId)
        dataStore.edit { prefs ->
            val current = prefs[KEY_LOCAL_STATS_JSON]?.let(::decodeStats) ?: LocalPlayerStats()
            prefs[KEY_LOCAL_STATS_JSON] = encodeStats(current.copy(avatarId = safeAvatar))
        }
    }

    suspend fun addCoins(amount: Int): LocalPlayerStats {
        var updatedStats = LocalPlayerStats()
        dataStore.edit { prefs ->
            val current = prefs[KEY_LOCAL_STATS_JSON]?.let(::decodeStats) ?: LocalPlayerStats()
            val nextCoins = (current.coins + amount).coerceIn(0, 10_000_000)
            updatedStats = current.copy(coins = nextCoins)
            prefs[KEY_LOCAL_STATS_JSON] = encodeStats(updatedStats)
        }
        return updatedStats
    }

    suspend fun unlockCategoryWithCoins(category: WordCategory): Pair<Boolean, LocalPlayerStats> {
        var unlocked = false
        var updatedStats = LocalPlayerStats()
        dataStore.edit { prefs ->
            val current = prefs[KEY_LOCAL_STATS_JSON]?.let(::decodeStats) ?: LocalPlayerStats()
            if (category.isUnlocked(current.challengesCount, current.unlockedCategories)) {
                updatedStats = current
                unlocked = true
            } else if (current.coins >= category.unlockCostCoins) {
                updatedStats = current.copy(
                    coins = (current.coins - category.unlockCostCoins).coerceAtLeast(0),
                    unlockedCategories = current.unlockedCategories + category.id
                )
                prefs[KEY_LOCAL_STATS_JSON] = encodeStats(updatedStats)
                unlocked = true
            } else {
                updatedStats = current
                unlocked = false
            }
        }
        return unlocked to updatedStats
    }

    suspend fun recordChallengeCompleted(): Pair<ChallengeMilestoneOutcome, LocalPlayerStats> {
        var outcome = ChallengeMilestoneOutcome(0, emptyList(), 0, emptyList())
        var updatedStats = LocalPlayerStats()
        dataStore.edit { prefs ->
            val current = prefs[KEY_LOCAL_STATS_JSON]?.let(::decodeStats) ?: LocalPlayerStats()
            val nextChallenges = current.challengesCount + 1
            val nextClaimed = current.claimedTaskTiers.toMutableSet()
            val nextUnlocked = current.unlockedCategories.toMutableSet()
            val newlyCompleted = mutableListOf<ChallengeTaskTier>()
            val newlyUnlockedCats = mutableListOf<WordCategory>()
            var bonusCoins = 0

            ChallengeTaskTier.entries.forEach { tier ->
                if (nextChallenges >= tier.targetChallenges && tier.targetChallenges !in nextClaimed) {
                    nextClaimed.add(tier.targetChallenges)
                    newlyCompleted.add(tier)
                    bonusCoins += tier.rewardCoins
                    tier.unlockedCategories.forEach { cat ->
                        if (nextUnlocked.add(cat.id)) {
                            newlyUnlockedCats.add(cat)
                        }
                    }
                }
            }

            updatedStats = current.copy(
                challengesCount = nextChallenges,
                coins = (current.coins + bonusCoins).coerceAtMost(10_000_000),
                unlockedCategories = nextUnlocked,
                claimedTaskTiers = nextClaimed
            )
            prefs[KEY_LOCAL_STATS_JSON] = encodeStats(updatedStats)
            outcome = ChallengeMilestoneOutcome(
                newChallengesCount = nextChallenges,
                unlockedCategories = newlyUnlockedCats,
                bonusCoinsAwarded = bonusCoins,
                completedTiers = newlyCompleted
            )
        }
        return outcome to updatedStats
    }

    suspend fun hydrateFromCloudIfFresh(
        cloudAvatarId: String?,
        cloudCoins: Int,
        cloudChallengesCount: Int,
        cloudUnlocked: Set<String>
    ) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_LOCAL_STATS_JSON]?.let(::decodeStats) ?: LocalPlayerStats()
            val isFreshLocal = current.gamesPlayed == 0 &&
                current.challengesCount == 0 &&
                current.unlockedCategories.isEmpty()

            val mergedUnlocked = current.unlockedCategories + cloudUnlocked
            val mergedChallenges = maxOf(current.challengesCount, cloudChallengesCount)
            val mergedClaimed = current.claimedTaskTiers.toMutableSet().apply {
                ChallengeTaskTier.entries.forEach { tier ->
                    if (mergedChallenges >= tier.targetChallenges) add(tier.targetChallenges)
                }
            }
            val mergedAvatar = if (isFreshLocal && !cloudAvatarId.isNullOrBlank()) {
                AvatarCatalog.sanitizeAvatarId(cloudAvatarId)
            } else {
                current.avatarId
            }
            val mergedCoins = if (isFreshLocal && cloudCoins > 0) cloudCoins else current.coins

            val updated = current.copy(
                avatarId = mergedAvatar,
                coins = mergedCoins,
                challengesCount = mergedChallenges,
                unlockedCategories = mergedUnlocked,
                claimedTaskTiers = mergedClaimed
            )
            if (updated != current) {
                prefs[KEY_LOCAL_STATS_JSON] = encodeStats(updated)
            }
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

            val newBestMega = if (run.mode == GameMode.MEGA_GRID) {
                maxOf(current.bestScoreMega, run.score)
            } else current.bestScoreMega

            val newBestWordsMega = if (run.mode == GameMode.MEGA_GRID) {
                maxOf(current.bestWordsMega, run.wordsFoundCount)
            } else current.bestWordsMega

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
                bestScoreMega = newBestMega,
                bestWordsMega = newBestWordsMega,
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
        val unlockedArr = JSONArray().apply {
            stats.unlockedCategories.forEach { put(it) }
        }
        val claimedArr = JSONArray().apply {
            stats.claimedTaskTiers.forEach { put(it) }
        }
        val root = JSONObject().apply {
            put("bestScore45s", stats.bestScore45s)
            put("bestScore2m", stats.bestScore2m)
            put("bestScore5m", stats.bestScore5m)
            put("bestScoreSolo", stats.bestScoreSolo)
            put("bestScoreMega", stats.bestScoreMega)
            put("bestWordsMega", stats.bestWordsMega)
            put("totalScore", stats.totalScore)
            put("totalWordsFound", stats.totalWordsFound)
            put("gamesPlayed", stats.gamesPlayed)
            put("dailyStreak", stats.dailyStreak)
            put("lastDailyDate", stats.lastDailyDate ?: JSONObject.NULL)
            put("coins", stats.coins)
            put("challengesCount", stats.challengesCount)
            put("unlockedCategories", unlockedArr)
            put("claimedTaskTiers", claimedArr)
            put("avatarId", stats.avatarId)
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
            val unlockedArr = root.optJSONArray("unlockedCategories")
            val unlockedSet = buildSet {
                if (unlockedArr != null) {
                    for (i in 0 until unlockedArr.length()) {
                        val v = unlockedArr.optString(i, "")
                        if (v.isNotBlank()) add(v)
                    }
                }
            }
            val claimedArr = root.optJSONArray("claimedTaskTiers")
            val claimedSet = buildSet {
                if (claimedArr != null) {
                    for (i in 0 until claimedArr.length()) {
                        add(claimedArr.optInt(i, -1))
                    }
                }
            }.filter { it > 0 }.toSet()

            LocalPlayerStats(
                bestScore45s = root.optInt("bestScore45s", 0),
                bestScore2m = root.optInt("bestScore2m", 0),
                bestScore5m = root.optInt("bestScore5m", 0),
                bestScoreSolo = root.optInt("bestScoreSolo", 0),
                bestScoreMega = root.optInt("bestScoreMega", 0),
                bestWordsMega = root.optInt("bestWordsMega", 0),
                totalScore = root.optInt("totalScore", 0),
                totalWordsFound = root.optInt("totalWordsFound", 0),
                gamesPlayed = root.optInt("gamesPlayed", 0),
                dailyStreak = root.optInt("dailyStreak", 0),
                lastDailyDate = lastDailyRaw.takeIf { it.isNotBlank() && it != "null" },
                coins = root.optInt("coins", 50).coerceAtLeast(0),
                challengesCount = root.optInt("challengesCount", 0).coerceAtLeast(0),
                unlockedCategories = unlockedSet,
                claimedTaskTiers = claimedSet,
                avatarId = AvatarCatalog.sanitizeAvatarId(root.optString("avatarId", AvatarCatalog.DEFAULT_AVATAR_ID)),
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
