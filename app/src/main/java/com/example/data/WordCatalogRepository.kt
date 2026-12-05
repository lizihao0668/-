package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.LearningStage
import com.example.model.WordItem
import java.io.BufferedReader
import java.io.InputStreamReader

class WordCatalogRepository(private val context: Context) {
    private val appContext = context.applicationContext

    @Volatile
    private var cachedWords: List<WordItem>? = null

    fun getAllWords(): List<WordItem> {
        cachedWords?.let { return it }
        val loaded = loadFromAssets()
        cachedWords = loaded
        return loaded
    }

    fun getWordsByStage(stage: LearningStage): List<WordItem> =
        getAllWords().filter { it.stage == stage }

    fun getWordById(wordId: String): WordItem? =
        getAllWords().firstOrNull { it.id == wordId }

    fun searchWords(query: String, stageFilter: LearningStage? = null): List<WordItem> {
        val q = query.trim().lowercase()
        return getAllWords().filter { item ->
            val stageMatch = stageFilter == null || item.stage == stageFilter
            val queryMatch = q.isEmpty() ||
                item.word.lowercase().contains(q) ||
                item.meaningZh.contains(q) ||
                item.topic.contains(q)
            stageMatch && queryMatch
        }
    }

    private fun loadFromAssets(): List<WordItem> {
        return try {
            appContext.assets.open(ASSET_PATH).use { inputStream ->
                BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
                    parseTsvLines(reader.readLines())
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load 850 words curriculum", e)
            emptyList()
        }
    }

    companion object {
        private const val TAG = "WordCatalogRepo"
        private const val ASSET_PATH = "words_850.tsv"

        internal fun parseTsvLines(lines: List<String>): List<WordItem> {
            return lines.mapNotNull { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty()) return@mapNotNull null
                val parts = trimmed.split('\t')
                if (parts.size < 9) return@mapNotNull null
                WordItem(
                    id = parts[0].trim(),
                    word = parts[1].trim(),
                    phonetic = parts[2].trim(),
                    partOfSpeech = parts[3].trim(),
                    meaningZh = parts[4].trim(),
                    exampleEn = parts[5].trim(),
                    exampleZh = parts[6].trim(),
                    stage = LearningStage.fromId(parts[7].trim()),
                    topic = parts[8].trim()
                )
            }
        }
    }
}
