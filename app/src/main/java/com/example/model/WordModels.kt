package com.example.model

enum class LearningStage(
    val id: String,
    val titleZh: String,
    val subtitleZh: String,
    val gradeRangeZh: String
) {
    STAGE_1_STARTER(
        id = "STAGE_1_STARTER",
        titleZh = "小学启蒙",
        subtitleZh = "日常动物、水果、数字与问候",
        gradeRangeZh = "1-2年级 · 200词"
    ),
    STAGE_2_PRIMARY(
        id = "STAGE_2_PRIMARY",
        titleZh = "小学进阶",
        subtitleZh = "校园生活、家居、天气与动作",
        gradeRangeZh = "3-4年级 · 220词"
    ),
    STAGE_3_UPPER(
        id = "STAGE_3_UPPER",
        titleZh = "小学高阶",
        subtitleZh = "四季时间、自然探索、科技与爱好",
        gradeRangeZh = "5-6年级 · 220词"
    ),
    STAGE_4_JUNIOR(
        id = "STAGE_4_JUNIOR",
        titleZh = "初中核心",
        subtitleZh = "抽象思维、社会科学与高频动词",
        gradeRangeZh = "初中进阶 · 210词"
    );

    companion object {
        fun fromId(raw: String): LearningStage =
            entries.firstOrNull { it.id == raw } ?: STAGE_1_STARTER
    }
}

data class WordItem(
    val id: String,
    val word: String,
    val phonetic: String,
    val partOfSpeech: String,
    val meaningZh: String,
    val exampleEn: String,
    val exampleZh: String,
    val stage: LearningStage,
    val topic: String
)

enum class WordStatus {
    LEARNING,
    MISTAKE,
    MASTERED;

    companion object {
        fun fromRaw(raw: String): WordStatus =
            entries.firstOrNull { it.name == raw } ?: LEARNING
    }
}

data class StreakRewardTier(
    val daysRequired: Int,
    val titleZh: String,
    val rewardDescZh: String,
    val bonusStars: Int
)

data class PrinceMedal(
    val id: String,
    val titleZh: String,
    val descriptionZh: String,
    val requirementZh: String,
    val targetValue: Int,
    val isStreakTarget: Boolean
)

object PrinceMedalsCatalog {
    val streakRewards = listOf(
        StreakRewardTier(1, "初见星光", "点亮首日冒险火炬", 10),
        StreakRewardTier(3, "启程骑士", "解锁铜质星盾与连胜徽章", 30),
        StreakRewardTier(7, "星辉学徒", "获得七日银质羽翼加冕", 70),
        StreakRewardTier(14, "皇家侍卫", "赢得两周蓝宝石荣耀徽记", 150),
        StreakRewardTier(30, "黄金王子", "登顶三十天金色王冠殿堂", 300)
    )

    val allMedals = listOf(
        PrinceMedal(
            id = "medal_first_step",
            titleZh = "启程小剑士",
            descriptionZh = "迈出王子英语城堡的第一步，开启 850 词大冒险！",
            requirementZh = "完成第 1 次学习或打卡",
            targetValue = 1,
            isStreakTarget = true
        ),
        PrinceMedal(
            id = "medal_streak_3",
            titleZh = "三日勤勉骑士",
            descriptionZh = "连续三天坚持打开绘本诵读，养成好习惯的开始！",
            requirementZh = "连续打卡达到 3 天",
            targetValue = 3,
            isStreakTarget = true
        ),
        PrinceMedal(
            id = "medal_streak_7",
            titleZh = "七日星辉学徒",
            descriptionZh = "一周不间断的自律闪耀如星，为你骄傲！",
            requirementZh = "连续打卡达到 7 天",
            targetValue = 7,
            isStreakTarget = true
        ),
        PrinceMedal(
            id = "medal_streak_30",
            titleZh = "月度黄金王子",
            descriptionZh = "三十天持之以恒，已成皇家学院典范！",
            requirementZh = "连续打卡达到 30 天",
            targetValue = 30,
            isStreakTarget = true
        ),
        PrinceMedal(
            id = "medal_words_50",
            titleZh = "五十词小书童",
            descriptionZh = "轻松点亮最初的五十颗词汇星辰！",
            requirementZh = "累计掌握 50 个单词",
            targetValue = 50,
            isStreakTarget = false
        ),
        PrinceMedal(
            id = "medal_words_200",
            titleZh = "启蒙百夫长",
            descriptionZh = "小学启蒙 200 基础词已稳稳收入囊中！",
            requirementZh = "累计掌握 200 个单词",
            targetValue = 200,
            isStreakTarget = false
        ),
        PrinceMedal(
            id = "medal_words_500",
            titleZh = "皇家博物学者",
            descriptionZh = "掌握超半数经典核心词汇，阅读越来越自信！",
            requirementZh = "累计掌握 500 个单词",
            targetValue = 500,
            isStreakTarget = false
        ),
        PrinceMedal(
            id = "medal_words_850",
            titleZh = "英语大王子",
            descriptionZh = "终极荣耀！征服全部 850 个经典基础英语单词！",
            requirementZh = "累计掌握全部 850 词",
            targetValue = 850,
            isStreakTarget = false
        )
    )

    fun princeRankTitle(masteredCount: Int): String = when {
        masteredCount >= 850 -> "Lv.5 英语大王子"
        masteredCount >= 500 -> "Lv.4 皇家博物学者"
        masteredCount >= 200 -> "Lv.3 启蒙小骑士"
        masteredCount >= 50 -> "Lv.2 绘本小书童"
        else -> "Lv.1 见习小王子"
    }

    fun computeUnlockedMedals(
        currentStreak: Int,
        longestStreak: Int,
        totalMasteredCount: Int,
        totalCheckIns: Int,
        existingMedals: List<String>
    ): List<String> {
        val unlocked = existingMedals.toMutableSet()
        val bestStreak = maxOf(currentStreak, longestStreak)
        if (totalCheckIns >= 1 || totalMasteredCount >= 1) unlocked += "medal_first_step"
        if (bestStreak >= 3) unlocked += "medal_streak_3"
        if (bestStreak >= 7) unlocked += "medal_streak_7"
        if (bestStreak >= 30) unlocked += "medal_streak_30"
        if (totalMasteredCount >= 50) unlocked += "medal_words_50"
        if (totalMasteredCount >= 200) unlocked += "medal_words_200"
        if (totalMasteredCount >= 500) unlocked += "medal_words_500"
        if (totalMasteredCount >= 850) unlocked += "medal_words_850"
        return unlocked.toList().take(20)
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
