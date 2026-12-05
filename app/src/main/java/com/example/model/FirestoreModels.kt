package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserLearningProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "小王子",
    val dailyGoal: Int = 15,
    val speechRatePercent: Int = 100,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastCheckInDate: String = "",
    val totalMasteredCount: Int = 0,
    val unlockedMedalIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WordProgressRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val wordId: String = "",
    val status: String = WordStatus.LEARNING.name,
    val wrongCount: Int = 0,
    val correctStreak: Int = 0,
    val lastWrongDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyCheckInRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val wordsReviewed: Int = 0,
    val quizCorrectCount: Int = 0,
    val goalMet: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
