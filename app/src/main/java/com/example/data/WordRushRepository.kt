package com.example.data

import android.content.Context
import com.example.R
import com.example.model.DuelChallenge
import com.example.model.DuelStatus
import com.example.model.GameMode
import com.example.model.GameRun
import com.example.model.LeaderboardEntry
import com.example.model.LocalRunRecord
import com.example.model.MegaCategoryRecord
import com.example.model.UserProfile
import com.example.model.WordCategory
import com.example.util.AvatarCatalog
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class WordRushRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun sanitizeDisplayName(rawName: String?): String {
        val trimmed = (rawName ?: "").trim().ifBlank { "Word Player" }
        return trimmed.take(50)
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.take(120).ifBlank { "entry_${System.currentTimeMillis()}" }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRecentRuns(userId: String): Flow<List<GameRun>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/game_runs"
        emitAll(
            db.collection("users").document(uid).collection("game_runs")
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GameRun::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(mode: GameMode, todayDate: String): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("mode", mode.id)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .let { entries ->
                            if (mode == GameMode.DAILY_CHALLENGE) {
                                entries.filter { it.challengeDate == todayDate }
                            } else {
                                entries
                            }
                        }
                        .let { entries ->
                            if (mode == GameMode.MEGA_GRID) {
                                entries.sortedWith(
                                    compareByDescending<LeaderboardEntry> { it.wordsFoundCount }
                                        .thenByDescending { it.score }
                                )
                            } else {
                                entries.sortedWith(
                                    compareByDescending<LeaderboardEntry> { it.score }
                                        .thenByDescending { it.wordsFoundCount }
                                )
                            }
                        }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = sanitizeDisplayName(displayName)
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val snapshot = userRef.get().await()
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "avatarId" to AvatarCatalog.DEFAULT_AVATAR_ID,
                    "bestScore45s" to 0L,
                    "bestScore2m" to 0L,
                    "bestScore5m" to 0L,
                    "bestScoreSolo" to 0L,
                    "bestScoreMega" to 0L,
                    "bestWordsMega" to 0L,
                    "totalScore" to 0L,
                    "totalWordsFound" to 0L,
                    "gamesPlayed" to 0L,
                    "dailyStreak" to 0L,
                    "coins" to 50L,
                    "challengesCount" to 0L,
                    "unlockedCategories" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()
            } else if (snapshot.getString("displayName") != safeName) {
                userRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitCompletedRun(
        userId: String,
        displayName: String,
        run: LocalRunRecord,
        avatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID
    ): Result<Unit> {
        var currentPath = "users/$userId/game_runs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = sanitizeDisplayName(displayName)
            val safeAvatar = AvatarCatalog.sanitizeAvatarId(avatarId)
            val boundedScore = run.score.coerceIn(0, 1_000_000).toLong()
            val boundedWords = run.wordsFoundCount.coerceIn(0, 1000).toLong()
            val boundedPossible = run.totalPossibleWords.coerceIn(1, 1000).toLong()
            val boundedLetters = run.letters.take(16).padEnd(4, 'A')
            val boundedDuration = run.durationSeconds.coerceIn(1, 86400).toLong()
            val safeRunId = sanitizeDocId(run.runId)

            // 1. Write immutable game_run log
            val runRef = db.collection("users").document(uid)
                .collection("game_runs").document(safeRunId)
            currentPath = runRef.path
            val runPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "mode" to run.mode.id,
                "score" to boundedScore,
                "wordsFoundCount" to boundedWords,
                "totalPossibleWords" to boundedPossible,
                "letters" to boundedLetters,
                "durationSeconds" to boundedDuration,
                "challengeDate" to run.challengeDate?.take(20),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            runRef.set(runPayload).await()

            // 2. Ensure/Update UserProfile stats preserving createdAt
            val userRef = db.collection("users").document(uid)
            currentPath = userRef.path
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                val newBest45s = if (run.mode == GameMode.TIME_KILLER_45S) boundedScore else 0L
                val newBest2m = if (run.mode == GameMode.TIME_KILLER_2M) boundedScore else 0L
                val newBest5m = if (run.mode == GameMode.TIME_KILLER_5M) boundedScore else 0L
                val newBestSolo = if (run.mode == GameMode.SOLO_CATEGORY) boundedScore else 0L
                val newBestMega = if (run.mode == GameMode.MEGA_GRID) boundedScore else 0L
                val newBestWordsMega = if (run.mode == GameMode.MEGA_GRID) boundedWords else 0L
                val initStreak = if (run.mode == GameMode.DAILY_CHALLENGE && !run.challengeDate.isNullOrBlank()) 1L else 0L
                val createProfilePayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "avatarId" to safeAvatar,
                    "bestScore45s" to newBest45s,
                    "bestScore2m" to newBest2m,
                    "bestScore5m" to newBest5m,
                    "bestScoreSolo" to newBestSolo,
                    "bestScoreMega" to newBestMega,
                    "bestWordsMega" to newBestWordsMega,
                    "totalScore" to boundedScore,
                    "totalWordsFound" to boundedWords,
                    "gamesPlayed" to 1L,
                    "dailyStreak" to initStreak,
                    "coins" to 50L,
                    "challengesCount" to 0L,
                    "unlockedCategories" to emptyList<String>(),
                    "lastDailyDate" to run.challengeDate?.take(20),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                userRef.set(createProfilePayload).await()
            } else {
                val curBest45s = userSnap.getLong("bestScore45s") ?: 0L
                val curBest2m = userSnap.getLong("bestScore2m") ?: 0L
                val curBest5m = userSnap.getLong("bestScore5m") ?: 0L
                val curBestSolo = userSnap.getLong("bestScoreSolo") ?: 0L
                val curBestMega = userSnap.getLong("bestScoreMega") ?: 0L
                val curBestWordsMega = userSnap.getLong("bestWordsMega") ?: 0L
                val curTotalScore = userSnap.getLong("totalScore") ?: 0L
                val curTotalWords = userSnap.getLong("totalWordsFound") ?: 0L
                val curGamesPlayed = userSnap.getLong("gamesPlayed") ?: 0L
                val curStreak = userSnap.getLong("dailyStreak") ?: 0L
                val curLastDaily = userSnap.getString("lastDailyDate")

                val nextBest45s = if (run.mode == GameMode.TIME_KILLER_45S) maxOf(curBest45s, boundedScore) else curBest45s
                val nextBest2m = if (run.mode == GameMode.TIME_KILLER_2M) maxOf(curBest2m, boundedScore) else curBest2m
                val nextBest5m = if (run.mode == GameMode.TIME_KILLER_5M) maxOf(curBest5m, boundedScore) else curBest5m
                val nextBestSolo = if (run.mode == GameMode.SOLO_CATEGORY) maxOf(curBestSolo, boundedScore) else curBestSolo
                val nextBestMega = if (run.mode == GameMode.MEGA_GRID) maxOf(curBestMega, boundedScore) else curBestMega
                val nextBestWordsMega = if (run.mode == GameMode.MEGA_GRID) maxOf(curBestWordsMega, boundedWords) else curBestWordsMega

                var nextStreak = curStreak
                var nextLastDaily = curLastDaily
                if (run.mode == GameMode.DAILY_CHALLENGE && !run.challengeDate.isNullOrBlank()) {
                    if (curLastDaily != run.challengeDate) {
                        nextStreak = (curStreak + 1L).coerceAtMost(10_000L)
                        nextLastDaily = run.challengeDate.take(20)
                    }
                }

                val updatePayload = mutableMapOf<String, Any?>(
                    "displayName" to safeName,
                    "bestScore45s" to nextBest45s.coerceAtMost(1_000_000L),
                    "bestScore2m" to nextBest2m.coerceAtMost(1_000_000L),
                    "bestScore5m" to nextBest5m.coerceAtMost(1_000_000L),
                    "bestScoreSolo" to nextBestSolo.coerceAtMost(1_000_000L),
                    "bestScoreMega" to nextBestMega.coerceAtMost(1_000_000L),
                    "bestWordsMega" to nextBestWordsMega.coerceAtMost(1_000L),
                    "totalScore" to (curTotalScore + boundedScore).coerceAtMost(100_000_000L),
                    "totalWordsFound" to (curTotalWords + boundedWords).coerceAtMost(10_000_000L),
                    "gamesPlayed" to (curGamesPlayed + 1L).coerceAtMost(1_000_000L),
                    "dailyStreak" to nextStreak,
                    "lastDailyDate" to nextLastDaily,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                userRef.update(updatePayload).await()
            }

            // 3. Upsert Global Leaderboard entry (only overwrite if score >= existing)
            val entryId = if (run.mode == GameMode.DAILY_CHALLENGE && !run.challengeDate.isNullOrBlank()) {
                sanitizeDocId("${uid}_DAILY_${run.challengeDate}")
            } else {
                sanitizeDocId("${uid}_${run.mode.id}")
            }
            val lbRef = db.collection("leaderboard").document(entryId)
            currentPath = lbRef.path
            val lbSnap = lbRef.get().await()
            if (!lbSnap.exists()) {
                val lbPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "avatarId" to safeAvatar,
                    "mode" to run.mode.id,
                    "score" to boundedScore,
                    "wordsFoundCount" to boundedWords,
                    "challengeDate" to run.challengeDate?.take(20),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                lbRef.set(lbPayload).await()
            } else {
                val existingScore = lbSnap.getLong("score") ?: 0L
                if (boundedScore >= existingScore) {
                    val lbUpdate = mutableMapOf<String, Any?>(
                        "displayName" to safeName,
                        "avatarId" to safeAvatar,
                        "score" to boundedScore,
                        "wordsFoundCount" to boundedWords,
                        "challengeDate" to run.challengeDate?.take(20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    lbRef.update(lbUpdate).await()
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun syncProgressionToCloud(
        userId: String,
        avatarId: String,
        coins: Int,
        challengesCount: Int,
        unlockedCategories: Set<String>
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeAvatar = AvatarCatalog.sanitizeAvatarId(avatarId)
            val safeUnlocked = unlockedCategories.filter { it.isNotBlank() }.take(20)
            db.collection("users").document(uid).update(
                mapOf(
                    "avatarId" to safeAvatar,
                    "coins" to coins.coerceIn(0, 10_000_000).toLong(),
                    "challengesCount" to challengesCount.coerceIn(0, 1_000_000).toLong(),
                    "unlockedCategories" to safeUnlocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserAvatarAcrossLeaderboard(
        userId: String,
        avatarId: String,
        todayDate: String
    ): Result<Unit> {
        var currentPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeAvatar = AvatarCatalog.sanitizeAvatarId(avatarId)

            db.collection("users").document(uid).update(
                mapOf(
                    "avatarId" to safeAvatar,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val candidateEntryIds = listOf(
                sanitizeDocId("${uid}_${GameMode.TIME_KILLER_45S.id}"),
                sanitizeDocId("${uid}_${GameMode.TIME_KILLER_2M.id}"),
                sanitizeDocId("${uid}_${GameMode.TIME_KILLER_5M.id}"),
                sanitizeDocId("${uid}_${GameMode.SOLO_CATEGORY.id}"),
                sanitizeDocId("${uid}_${GameMode.MEGA_GRID.id}"),
                sanitizeDocId("${uid}_DAILY_${todayDate}")
            )
            for (entryId in candidateEntryIds) {
                val lbRef = db.collection("leaderboard").document(entryId)
                currentPath = lbRef.path
                val snap = lbRef.get().await()
                if (snap.exists() && snap.getString("userId") == uid) {
                    lbRef.update(
                        mapOf(
                            "avatarId" to safeAvatar,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(e)
        }
    }

    fun observeDuelChallenges(userId: String): Flow<List<DuelChallenge>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "duel_challenges"
        emitAll(
            db.collection("duel_challenges")
                .whereArrayContains("participantUids", uid)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DuelChallenge::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Async Challenge Mode Write #1: Challenger finishes round locally and posts 1 Firestore doc
     * containing their completed target score & deterministic boardSeed.
     */
    suspend fun submitCompletedChallenge(
        challengerId: String,
        challengerName: String,
        opponentId: String,
        opponentName: String,
        mode: GameMode,
        category: WordCategory,
        boardSeed: Long,
        score: Int,
        wordsFound: Int,
        boardsCleared: Int
    ): Result<String> {
        var docPath = "duel_challenges"
        return try {
            val uid = requireUserId()
            check(uid == challengerId) { "Signed-in user mismatch" }
            require(opponentId.isNotBlank() && opponentId != uid) { "Invalid opponent" }
            val challengeMode = if (mode == GameMode.TIME_KILLER_2M) GameMode.TIME_KILLER_2M else GameMode.TIME_KILLER_45S
            val challengeId = sanitizeDocId("chal_${System.currentTimeMillis()}_${uid.take(8)}")
            val ref = db.collection("duel_challenges").document(challengeId)
            docPath = ref.path
            val payload = mapOf(
                "challengerId" to uid,
                "challengerName" to sanitizeDisplayName(challengerName),
                "opponentId" to opponentId.take(128),
                "opponentName" to sanitizeDisplayName(opponentName),
                "participantUids" to listOf(uid, opponentId.take(128)),
                "status" to DuelStatus.PENDING.name,
                "modeId" to challengeMode.id,
                "categoryId" to category.id.take(40),
                "durationSeconds" to challengeMode.durationSeconds.toLong(),
                "boardSeed" to boardSeed,
                "challengerScore" to score.coerceIn(0, 1_000_000).toLong(),
                "challengerWords" to wordsFound.coerceIn(0, 1000).toLong(),
                "challengerBoards" to boardsCleared.coerceIn(0, 200).toLong(),
                "challengerLastWord" to "",
                "challengerDone" to true,
                "opponentScore" to 0L,
                "opponentWords" to 0L,
                "opponentBoards" to 0L,
                "opponentLastWord" to "",
                "opponentDone" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(challengeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Async Challenge Mode Write #2: Opponent plays locally on the same boardSeed and updates
     * the challenge once when done (PENDING -> COMPLETED).
     */
    suspend fun completeReceivedChallenge(
        challengeId: String,
        score: Int,
        wordsFound: Int,
        boardsCleared: Int
    ): Result<Unit> {
        val safeId = sanitizeDocId(challengeId)
        val ref = db.collection("duel_challenges").document(safeId)
        return try {
            requireUserId()
            val updates = mapOf(
                "status" to DuelStatus.COMPLETED.name,
                "opponentScore" to score.coerceIn(0, 1_000_000).toLong(),
                "opponentWords" to wordsFound.coerceIn(0, 1000).toLong(),
                "opponentBoards" to boardsCleared.coerceIn(0, 200).toLong(),
                "opponentLastWord" to "",
                "opponentDone" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun declineDuelChallenge(challengeId: String): Result<Unit> {
        val safeId = sanitizeDocId(challengeId)
        val duelRef = db.collection("duel_challenges").document(safeId)
        return try {
            requireUserId()
            duelRef.update(
                mapOf(
                    "status" to DuelStatus.DECLINED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, duelRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelDuelChallenge(challengeId: String): Result<Unit> {
        val safeId = sanitizeDocId(challengeId)
        val duelRef = db.collection("duel_challenges").document(safeId)
        return try {
            requireUserId()
            duelRef.update(
                mapOf(
                    "status" to DuelStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, duelRef.path)
            Result.failure(e)
        }
    }

    fun observeCategoryRecords(): Flow<Map<WordCategory, com.example.model.CategoryRecord>> = flow {
        val uid = requireUserId()
        val path = "category_records"
        emitAll(
            db.collection("category_records")
                .limit(24)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        com.example.model.CategoryRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associateBy { it.parsedCategory }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun claimCategoryHighScore(
        category: WordCategory,
        userId: String,
        displayName: String,
        score: Int,
        wordsFound: Int
    ): Result<Boolean> {
        if (score <= 0) return Result.success(false)
        val ref = db.collection("category_records").document(category.id)
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = sanitizeDisplayName(displayName)
            val boundedScore = score.coerceIn(1, 1_000_000).toLong()
            val boundedWords = wordsFound.coerceIn(0, 10_000).toLong()

            val claimed = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val payload = mapOf(
                    "categoryId" to category.id,
                    "holderUid" to uid,
                    "holderName" to safeName,
                    "highScore" to boundedScore,
                    "wordsFound" to boundedWords,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!snap.exists()) {
                    tx.set(ref, payload)
                    true
                } else {
                    val currentHigh = snap.getLong("highScore") ?: 0L
                    val currentHolder = snap.getString("holderUid")
                    if (boundedScore > currentHigh || (currentHolder == uid && boundedScore >= currentHigh)) {
                        tx.update(
                            ref,
                            mapOf(
                                "holderUid" to uid,
                                "holderName" to safeName,
                                "highScore" to boundedScore,
                                "wordsFound" to boundedWords,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        true
                    } else {
                        false
                    }
                }
            }.await()
            Result.success(claimed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    fun observeMegaRecords(): Flow<Map<WordCategory, MegaCategoryRecord>> = flow {
        val uid = requireUserId()
        val path = "mega_records"
        emitAll(
            db.collection("mega_records")
                .limit(24)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MegaCategoryRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associateBy { it.parsedCategory }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun claimMegaCategoryRecord(
        category: WordCategory,
        userId: String,
        displayName: String,
        wordsFound: Int,
        score: Int,
        durationSeconds: Int
    ): Result<Boolean> {
        if (wordsFound <= 0) return Result.success(false)
        val ref = db.collection("mega_records").document(category.id)
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = sanitizeDisplayName(displayName)
            val boundedWords = wordsFound.coerceIn(1, 1000).toLong()
            val boundedScore = score.coerceIn(0, 1_000_000).toLong()
            val boundedDuration = durationSeconds.coerceIn(40, 240).toLong()

            val claimed = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val payload = mapOf(
                    "categoryId" to category.id,
                    "holderUid" to uid,
                    "holderName" to safeName,
                    "wordsFound" to boundedWords,
                    "score" to boundedScore,
                    "durationSeconds" to boundedDuration,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!snap.exists()) {
                    tx.set(ref, payload)
                    true
                } else {
                    val currentWords = snap.getLong("wordsFound") ?: 0L
                    val currentScore = snap.getLong("score") ?: 0L
                    val currentHolder = snap.getString("holderUid")
                    val beatsRecord = boundedWords > currentWords ||
                        (boundedWords == currentWords && boundedScore > currentScore) ||
                        (currentHolder == uid && boundedWords >= currentWords && boundedScore >= currentScore)
                    if (beatsRecord) {
                        tx.update(
                            ref,
                            mapOf(
                                "holderUid" to uid,
                                "holderName" to safeName,
                                "wordsFound" to boundedWords,
                                "score" to boundedScore,
                                "durationSeconds" to boundedDuration,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        true
                    } else {
                        false
                    }
                }
            }.await()
            Result.success(claimed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }
}
