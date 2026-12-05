package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PrinceMedalsCatalog
import com.example.viewmodel.QuizQuestion
import com.example.viewmodel.QuizQuestionType
import com.example.viewmodel.SessionPhase
import com.example.viewmodel.StudySessionState

@Composable
fun StudySessionScreen(
    session: StudySessionState,
    onClose: () -> Unit,
    onSpeak: (String, Boolean) -> Unit,
    onPrevFlashcard: () -> Unit,
    onNextFlashcard: (Boolean) -> Unit,
    onSelectOption: (Int) -> Unit,
    onTapSpellingTile: (Int) -> Unit,
    onPopSpellingTile: () -> Unit,
    onHintSpelling: () -> Unit,
    onSubmitSpelling: () -> Unit,
    onNextQuestion: () -> Unit
) {
    BackHandler { onClose() }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("session_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "退出本次学习"
                        )
                    }
                    Text(
                        text = session.stageTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val progressText = when (session.phase) {
                        SessionPhase.FLASHCARDS -> "${session.flashcardIndex + 1}/${session.words.size}"
                        SessionPhase.QUIZ -> "${session.questionIndex + 1}/${session.questions.size}"
                        SessionPhase.SUMMARY -> "完成"
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = progressText,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val progressFraction = when (session.phase) {
                    SessionPhase.FLASHCARDS ->
                        ((session.flashcardIndex + 1).toFloat() / session.words.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                    SessionPhase.QUIZ ->
                        ((session.questionIndex + 1).toFloat() / session.questions.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                    SessionPhase.SUMMARY -> 1f
                }

                LinearProgressIndicator(
                    progress = { progressFraction },
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                )

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedContent(
                    targetState = session.phase,
                    transitionSpec = {
                        fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                            fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                    },
                    label = "session_phase",
                    modifier = Modifier.weight(1f)
                ) { phase ->
                    when (phase) {
                        SessionPhase.FLASHCARDS -> FlashcardPhaseContent(
                            session = session,
                            onSpeak = onSpeak,
                            onPrevFlashcard = onPrevFlashcard,
                            onNextFlashcard = onNextFlashcard
                        )
                        SessionPhase.QUIZ -> QuizPhaseContent(
                            session = session,
                            onSpeak = onSpeak,
                            onSelectOption = onSelectOption,
                            onTapSpellingTile = onTapSpellingTile,
                            onPopSpellingTile = onPopSpellingTile,
                            onHintSpelling = onHintSpelling,
                            onSubmitSpelling = onSubmitSpelling,
                            onNextQuestion = onNextQuestion
                        )
                        SessionPhase.SUMMARY -> SummaryPhaseContent(
                            session = session,
                            onFinish = onClose
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardPhaseContent(
    session: StudySessionState,
    onSpeak: (String, Boolean) -> Unit,
    onPrevFlashcard: () -> Unit,
    onNextFlashcard: (Boolean) -> Unit
) {
    val word = session.currentFlashcard ?: return
    val isLastCard = session.flashcardIndex >= session.words.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${word.stage.titleZh} · ${word.topic}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = word.partOfSpeech,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = word.word,
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = word.phonetic,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilledTonalButton(
                        onClick = { onSpeak(word.word, false) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tts_normal_button")
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("标准读音")
                    }
                    OutlinedButton(
                        onClick = { onSpeak(word.word, true) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tts_slow_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.SlowMotionVideo, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("慢速跟读")
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = word.meaningZh,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    onClick = { onSpeak(word.exampleEn, false) },
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = word.exampleEn,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = word.exampleZh,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "朗读例句",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onPrevFlashcard,
                    enabled = session.flashcardIndex > 0,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("上一个")
                }
                OutlinedButton(
                    onClick = { onNextFlashcard(true) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("flashcard_mistake_button")
                ) {
                    Icon(imageVector = Icons.Rounded.BookmarkAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("记入错题")
                }
            }

            Button(
                onClick = { onNextFlashcard(false) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("flashcard_next_button")
            ) {
                Text(
                    text = if (isLastCard) "认读完成，进入综合闯关！" else "跟读完成 · 下一个",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuizPhaseContent(
    session: StudySessionState,
    onSpeak: (String, Boolean) -> Unit,
    onSelectOption: (Int) -> Unit,
    onTapSpellingTile: (Int) -> Unit,
    onPopSpellingTile: () -> Unit,
    onHintSpelling: () -> Unit,
    onSubmitSpelling: () -> Unit,
    onNextQuestion: () -> Unit
) {
    val question: QuizQuestion = session.currentQuestion ?: return
    val answered = session.lastAnswerCorrect != null
    val isLastQuestion = session.questionIndex >= session.questions.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val modeLabel = when (question.type) {
                QuizQuestionType.LISTEN_PICK -> "听音选义 · 仔细听读音选出中文释义"
                QuizQuestionType.WORD_TO_MEANING -> "看词选义 · 选出正确的中文意思"
                QuizQuestionType.SPELLING_TILES -> "拼写闯关 · 点击字母块拼出正确单词"
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = modeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            // Prompt Card
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (question.type) {
                        QuizQuestionType.LISTEN_PICK -> {
                            Text(
                                text = "点击喇叭听单词发音",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(
                                    onClick = { onSpeak(question.wordItem.word, false) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Icon(imageVector = Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("播放发音")
                                }
                                OutlinedButton(
                                    onClick = { onSpeak(question.wordItem.word, true) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Icon(imageVector = Icons.Rounded.SlowMotionVideo, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("慢速")
                                }
                            }
                        }
                        QuizQuestionType.WORD_TO_MEANING -> {
                            Text(
                                text = question.wordItem.word,
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${question.wordItem.phonetic}  ${question.wordItem.partOfSpeech}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                IconButton(
                                    onClick = { onSpeak(question.wordItem.word, false) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "朗读单词",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        QuizQuestionType.SPELLING_TILES -> {
                            Text(
                                text = question.wordItem.meaningZh,
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${question.wordItem.partOfSpeech} · ${question.wordItem.phonetic}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                IconButton(
                                    onClick = { onSpeak(question.wordItem.word, false) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "听发音提示",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Answer Section
            if (question.type == QuizQuestionType.SPELLING_TILES) {
                val targetLen = question.wordItem.word.length
                val typedLetters = session.spellingInputIndices.mapNotNull { question.scrambledLetters.getOrNull(it) }

                // Letter Slots Display
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(
                        width = 1.5.dp,
                        color = when (session.lastAnswerCorrect) {
                            true -> MaterialTheme.colorScheme.tertiary
                            false -> MaterialTheme.colorScheme.error
                            null -> MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (pos in 0 until targetLen) {
                            val ch = typedLetters.getOrNull(pos)
                            Surface(
                                color = if (ch != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = ch?.toString() ?: "",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Scrambled Letter Tiles
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    question.scrambledLetters.forEachIndexed { idx, letter ->
                        val isUsed = session.spellingInputIndices.contains(idx)
                        FilledTonalButton(
                            onClick = { onTapSpellingTile(idx) },
                            enabled = !answered && !isUsed,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Text(
                                text = letter.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Spelling controls
                if (!answered) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onPopSpellingTile,
                            enabled = session.spellingInputIndices.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Rounded.Backspace, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("退格")
                        }
                        OutlinedButton(
                            onClick = onHintSpelling,
                            enabled = session.spellingInputIndices.size < targetLen,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("spelling_hint_button")
                        ) {
                            Icon(imageVector = Icons.Rounded.Lightbulb, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("提示")
                        }
                    }
                    Button(
                        onClick = onSubmitSpelling,
                        enabled = session.spellingInputIndices.isNotEmpty(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("spelling_submit_button")
                    ) {
                        Text("确认拼写", style = MaterialTheme.typography.titleMedium)
                    }
                }
            } else {
                // 4 Multiple Choice Cards
                question.options.forEachIndexed { idx, optionWord ->
                    val isSelected = session.selectedOptionIndex == idx
                    val isRightOption = optionWord.id == question.wordItem.id
                    val containerColor = when {
                        !answered -> MaterialTheme.colorScheme.surfaceContainerLowest
                        isRightOption -> MaterialTheme.colorScheme.tertiaryContainer
                        isSelected && !isRightOption -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    }
                    val borderColor = when {
                        !answered -> MaterialTheme.colorScheme.outlineVariant
                        isRightOption -> MaterialTheme.colorScheme.tertiary
                        isSelected && !isRightOption -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }

                    Card(
                        onClick = { onSelectOption(idx) },
                        enabled = !answered,
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = containerColor),
                        border = BorderStroke(1.5.dp, borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quiz_option_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${'A' + idx}.  ${optionWord.meaningZh}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (answered && isRightOption) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "正确答案",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }
            }

            // Feedback Banner
            if (answered) {
                val isCorrect = session.lastAnswerCorrect == true
                Surface(
                    color = if (isCorrect) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = if (isCorrect) "太棒了！回答正确" else "已自动记入错题本 · 正确答案：${question.wordItem.word}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isCorrect) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${question.wordItem.word} ${question.wordItem.phonetic} — ${question.wordItem.meaningZh}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (answered) {
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onNextQuestion,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("quiz_next_button")
            ) {
                Text(
                    text = if (isLastQuestion) "查看本轮战绩" else "下一题",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun SummaryPhaseContent(
    session: StudySessionState,
    onFinish: () -> Unit
) {
    val total = session.questions.size.coerceAtLeast(1)
    val accuracy = ((session.correctCount * 100f) / total).toInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_prince_celebration),
            contentDescription = "小王子举起金色星星奖杯庆祝学习完成",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(MaterialTheme.shapes.extraLarge)
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (session.isMistakeDrill) "错题特训完成！" else "今日闯关成功！",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "本轮练习 ${session.words.size} 个词 · 答对 ${session.correctCount}/$total ($accuracy%)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (session.wrongWordIds.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "其中 ${session.wrongWordIds.size} 个词已收录进错题本，记得常来复习哦",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }

        if (session.isSavingResult) {
            Spacer(modifier = Modifier.height(16.dp))
            CircularProgressIndicator(modifier = Modifier.size(28.dp))
        } else if (session.newlyUnlockedMedals.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "解锁全新王子勋章！",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    session.newlyUnlockedMedals.forEach { medalId ->
                        val medal = PrinceMedalsCatalog.allMedals.firstOrNull { it.id == medalId }
                        if (medal != null) {
                            Text(
                                text = "★ ${medal.titleZh} — ${medal.descriptionZh}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onFinish,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("summary_finish_button")
        ) {
            Text("完成并返回首页", style = MaterialTheme.typography.titleMedium)
        }
    }
}
