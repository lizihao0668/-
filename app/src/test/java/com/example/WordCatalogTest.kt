package com.example

import com.example.data.PrinceProgressRepository
import com.example.data.WordCatalogRepository
import com.example.model.LearningStage
import com.example.model.PrinceMedalsCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WordCatalogTest {
    @Test
    fun curriculumContains850UniqueWordsAcrossFourStages() {
        val assetFile = listOf(
            File("src/main/assets/words_850.tsv"),
            File("app/src/main/assets/words_850.tsv")
        ).first { it.exists() }

        val words = WordCatalogRepository.parseTsvLines(assetFile.readLines())

        assertEquals("Expected 850 classic basic words", 850, words.size)
        val duplicates = words.groupBy { it.word.lowercase() }.filter { it.value.size > 1 }.keys
        assertTrue("Duplicate words found: $duplicates", duplicates.isEmpty())
        assertEquals(200, words.count { it.stage == LearningStage.STAGE_1_STARTER })
        assertEquals(220, words.count { it.stage == LearningStage.STAGE_2_PRIMARY })
        assertEquals(220, words.count { it.stage == LearningStage.STAGE_3_UPPER })
        assertEquals(210, words.count { it.stage == LearningStage.STAGE_4_JUNIOR })
    }

    @Test
    fun streakAndMedalCalculationWorksCorrectly() {
        val dates = setOf("2026-12-03", "2026-12-04", "2026-12-05")
        val streak = PrinceProgressRepository.computeCurrentStreak(dates, "2026-12-05")
        assertEquals(3, streak)

        val medals = PrinceMedalsCatalog.computeUnlockedMedals(
            currentStreak = streak,
            longestStreak = streak,
            totalMasteredCount = 850,
            totalCheckIns = 3,
            existingMedals = emptyList()
        )
        assertTrue(medals.contains("medal_first_step"))
        assertTrue(medals.contains("medal_streak_3"))
        assertTrue(medals.contains("medal_words_50"))
        assertTrue(medals.contains("medal_words_850"))
    }
}
