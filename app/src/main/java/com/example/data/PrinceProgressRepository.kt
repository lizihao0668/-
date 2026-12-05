package com.example.data

import android.content.Context
import com.example.R
import com.example.model.DailyCheckInRecord
import com.example.model.PrinceMedalsCatalog
import com.example.model.UserLearningProfile
import com.example.model.WordProgressRecord
import com.example.model.WordStatus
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class PrinceProgressRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("请先使用 Google 账号登录后再同步学习数据。")
        check(uid == expectedUserId) { "账号状态已切换，已阻止跨账号写入。" }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<UserLearningProfile?> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserLearningProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeWordProgress(userId: String): Flow<List<WordProgressRecord>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/wordProgress"
        emitAll(
            db.collection("users").document(userId).collection("wordProgress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WordProgressRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCheckIns(userId: String): Flow<List<DailyCheckInRecord>> = flow {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/checkIns"
        emitAll(
            db.collection("users").document(userId).collection("checkIns")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailyCheckInRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, rawDisplayName: String?): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeName = rawDisplayName?.trim().orEmpty().ifBlank { "小王子" }.take(60)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "dailyGoal" to 15,
                    "speechRatePercent" to 100,
                    "currentStreak" to 0,
                    "longestStreak" to 0,
                    "lastCheckInDate" to "",
                    "totalMasteredCount" to 0,
                    "unlockedMedalIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordWordAttempt(
        userId: String,
        wordId: String,
        isCorrect: Boolean,
        todayDateKey: String,
        graduateOnCorrect: Boolean = false
    ): Result<Unit> {
        val path = "users/$userId/wordProgress/$wordId"
        return try {
            val uid = requireUserId(userId)
            require(wordId.isNotBlank() && wordId.length <= 20) { "无效的单词编号" }
            val safeDate = if (DATE_REGEX.matches(todayDateKey)) todayDateKey else todayDateKey()
            val docRef = db.collection("users").document(uid)
                .collection("wordProgress").document(wordId)

            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val initialStatus = if (isCorrect) WordStatus.MASTERED.name else WordStatus.MISTAKE.name
                val payload = mapOf(
                    "userId" to uid,
                    "wordId" to wordId,
                    "status" to initialStatus,
                    "wrongCount" to if (isCorrect) 0 else 1,
                    "correctStreak" to if (isCorrect) 1 else 0,
                    "lastWrongDate" to if (isCorrect) "" else safeDate,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val prevStatus = WordStatus.fromRaw(snapshot.getString("status") ?: "")
                val prevWrongCount = (snapshot.getLong("wrongCount") ?: 0L).toInt().coerceIn(0, 9999)
                val prevStreak = (snapshot.getLong("correctStreak") ?: 0L).toInt().coerceIn(0, 9999)
                val prevWrongDate = snapshot.getString("lastWrongDate") ?: ""

                val newWrongCount = if (isCorrect) prevWrongCount else (prevWrongCount + 1).coerceAtMost(10000)
                val newStreak = if (isCorrect) (prevStreak + 1).coerceAtMost(10000) else 0
                val newStatus = when {
                    !isCorrect -> WordStatus.MISTAKE.name
                    prevStatus == WordStatus.MISTAKE && !graduateOnCorrect && newStreak < 2 -> WordStatus.MISTAKE.name
                    else -> WordStatus.MASTERED.name
                }
                val newWrongDate = if (isCorrect) prevWrongDate else safeDate

                docRef.update(
                    mapOf(
                        "status" to newStatus,
                        "wrongCount" to newWrongCount,
                        "correctStreak" to newStreak,
                        "lastWrongDate" to newWrongDate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markWordMastered(userId: String, wordId: String): Result<Unit> {
        val path = "users/$userId/wordProgress/$wordId"
        return try {
            val uid = requireUserId(userId)
            require(wordId.isNotBlank() && wordId.length <= 20) { "无效的单词编号" }
            val docRef = db.collection("users").document(uid)
                .collection("wordProgress").document(wordId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "wordId" to wordId,
                        "status" to WordStatus.MASTERED.name,
                        "wrongCount" to 0,
                        "correctStreak" to 1,
                        "lastWrongDate" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val prevStreak = (snapshot.getLong("correctStreak") ?: 0L).toInt().coerceIn(0, 9999)
                docRef.update(
                    mapOf(
                        "status" to WordStatus.MASTERED.name,
                        "correctStreak" to (prevStreak + 1).coerceAtMost(10000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markWordAsMistake(userId: String, wordId: String, dateKey: String): Result<Unit> {
        return recordWordAttempt(
            userId = userId,
            wordId = wordId,
            isCorrect = false,
            todayDateKey = dateKey
        )
    }

    suspend fun syncCheckInAndMedals(
        userId: String,
        dateKey: String,
        wordsReviewedDelta: Int,
        quizCorrectDelta: Int,
        forceGoalMet: Boolean = false
    ): Result<List<String>> {
        val checkInPath = "users/$userId/checkIns/$dateKey"
        return try {
            val uid = requireUserId(userId)
            val safeDate = if (DATE_REGEX.matches(dateKey)) dateKey else todayDateKey()

            val userRef = db.collection("users").document(uid)
            val checkInRef = userRef.collection("checkIns").document(safeDate)

            val userSnap = userRef.get().await()
            val dailyGoal = ((userSnap.getLong("dailyGoal") ?: 15L).toInt()).coerceIn(5, 50)

            val checkInSnap = checkInRef.get().await()
            val prevReviewed = if (checkInSnap.exists()) (checkInSnap.getLong("wordsReviewed") ?: 0L).toInt() else 0
            val prevCorrect = if (checkInSnap.exists()) (checkInSnap.getLong("quizCorrectCount") ?: 0L).toInt() else 0
            val prevGoalMet = checkInSnap.exists() && (checkInSnap.getBoolean("goalMet") == true)

            val newReviewed = (prevReviewed + wordsReviewedDelta).coerceIn(0, 850)
            val newCorrect = (prevCorrect + quizCorrectDelta).coerceIn(0, 2000)
            val newGoalMet = prevGoalMet || forceGoalMet || newReviewed >= dailyGoal

            if (!checkInSnap.exists()) {
                checkInRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to safeDate,
                        "wordsReviewed" to newReviewed,
                        "quizCorrectCount" to newCorrect,
                        "goalMet" to newGoalMet,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                checkInRef.update(
                    mapOf(
                        "wordsReviewed" to newReviewed,
                        "quizCorrectCount" to newCorrect,
                        "goalMet" to newGoalMet,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Recompute mastered count and check-in streak accurately
            val progressSnap = userRef.collection("wordProgress").get().await()
            val masteredCount = progressSnap.documents.count {
                it.getString("status") == WordStatus.MASTERED.name
            }.coerceIn(0, 850)

            val allCheckInsSnap = userRef.collection("checkIns").get().await()
            val completedDates = allCheckInsSnap.documents
                .filter { it.getBoolean("goalMet") == true }
                .mapNotNull { it.getString("dateKey") }
                .toSet()

            val computedStreak = computeCurrentStreak(completedDates, safeDate)
            val prevLongest = ((userSnap.getLong("longestStreak") ?: 0L).toInt()).coerceIn(0, 10000)
            val newLongest = maxOf(prevLongest, computedStreak).coerceIn(0, 10000)
            val prevLastCheckIn = userSnap.getString("lastCheckInDate") ?: ""
            val newLastCheckIn = if (newGoalMet) safeDate else prevLastCheckIn

            val existingMedals = (userSnap.get("unlockedMedalIds") as? List<*>)
                ?.filterIsInstance<String>()
                ?: emptyList()

            val updatedMedals = PrinceMedalsCatalog.computeUnlockedMedals(
                currentStreak = computedStreak,
                longestStreak = newLongest,
                totalMasteredCount = masteredCount,
                totalCheckIns = completedDates.size,
                existingMedals = existingMedals
            )

            val newlyUnlocked = updatedMedals.filterNot { existingMedals.contains(it) }

            if (userSnap.exists()) {
                userRef.update(
                    mapOf(
                        "currentStreak" to computedStreak,
                        "longestStreak" to newLongest,
                        "lastCheckInDate" to newLastCheckIn,
                        "totalMasteredCount" to masteredCount,
                        "unlockedMedalIds" to updatedMedals,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(newlyUnlocked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, checkInPath)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        userId: String,
        dailyGoal: Int,
        speechRatePercent: Int
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeGoal = dailyGoal.coerceIn(5, 50)
            val safeRate = speechRatePercent.coerceIn(50, 150)
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "dailyGoal" to safeGoal,
                        "speechRatePercent" to safeRate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        private val DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

        fun todayDateKey(): String {
            val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return formatter.format(Calendar.getInstance().time)
        }

        fun previousDateKey(dateKey: String): String {
            val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = Calendar.getInstance()
            val parsed = runCatching { formatter.parse(dateKey) }.getOrNull()
            if (parsed != null) {
                cal.time = parsed
            }
            cal.add(Calendar.DAY_OF_MONTH, -1)
            return formatter.format(cal.time)
        }

        fun computeCurrentStreak(completedDates: Set<String>, todayKey: String): Int {
            if (completedDates.isEmpty()) return 0
            var cursor = if (completedDates.contains(todayKey)) {
                todayKey
            } else {
                val yesterday = previousDateKey(todayKey)
                if (completedDates.contains(yesterday)) yesterday else return 0
            }
            var streak = 0
            while (completedDates.contains(cursor)) {
                streak++
                cursor = previousDateKey(cursor)
                if (streak >= 10000) break
            }
            return streak
        }
    }
}
