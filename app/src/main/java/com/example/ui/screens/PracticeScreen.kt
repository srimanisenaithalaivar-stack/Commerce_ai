package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AiStreamState
import com.example.domain.CommerceClass
import com.example.domain.CommerceCurriculum
import com.example.domain.DifficultyLevel
import com.example.domain.EducationBoard
import com.example.domain.GeneratedQuiz
import com.example.domain.NotesLength
import com.example.domain.StudyLanguage
import com.example.domain.UiState
import com.example.ui.CommerceViewModel
import com.example.ui.components.AccentPillBadge
import com.example.ui.components.AiStreamingIndicator
import com.example.ui.components.CommerceCard
import com.example.ui.components.EmptyStudyIllustrationCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LanguageChipRow
import com.example.ui.components.MarkdownText
import com.example.ui.components.SubjectChipRow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCommerceColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeScreen(
    viewModel: CommerceViewModel,
    modifier: Modifier = Modifier
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val quizState by viewModel.quizGenerationState.collectAsStateWithLifecycle()
    val quizAnswers by viewModel.quizAnswers.collectAsStateWithLifecycle()
    val quizSubmitted by viewModel.quizSubmitted.collectAsStateWithLifecycle()
    val elapsedSeconds by viewModel.quizElapsedSeconds.collectAsStateWithLifecycle()
    val examPrepState by viewModel.examPrepState.collectAsStateWithLifecycle()
    val resultsState by viewModel.testResultsState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val results = (resultsState as? UiState.Success)?.data.orEmpty()
    val ext = LocalCommerceColors.current

    var subTab by remember { mutableIntStateOf(0) } // 0=Practice Quiz, 1=Exam Prep, 2=History
    var selectedBoard by remember(profile?.board) {
        mutableStateOf(EducationBoard.fromCode(profile?.board ?: EducationBoard.HSC.code))
    }
    var selectedClass by remember(profile?.classLevel) {
        mutableStateOf(CommerceClass.fromCode(profile?.classLevel ?: CommerceClass.CLASS_12.code))
    }
    var selectedSubject by remember { mutableStateOf(CommerceCurriculum.subjects.first().name) }
    val chapters = CommerceCurriculum.findSubject(selectedSubject).chaptersFor(selectedClass)
    var selectedChapter by remember(selectedSubject, selectedClass) {
        mutableStateOf(chapters.firstOrNull() ?: "Full Syllabus")
    }
    var selectedLanguage by remember(profile?.preferredLanguage) {
        mutableStateOf(StudyLanguage.fromCode(profile?.preferredLanguage ?: StudyLanguage.ENGLISH.code))
    }
    var quizMode by remember { mutableStateOf("MCQ") }
    var questionCount by remember { mutableIntStateOf(5) }
    var examType by remember { mutableStateOf(CommerceCurriculum.examTypes.first()) }
    var marksWeight by remember { mutableIntStateOf(4) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Practice & Exam Prep",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Practice Tests", "Exam Prep", "History").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = subTab == idx,
                            onClick = { subTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, 3),
                            modifier = Modifier.testTag("practice_subtab_$idx")
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (subTab != 2) {
                item {
                    CommerceCard {
                        Text(
                            text = "Curriculum Context",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EducationBoard.entries.forEach { b ->
                                FilterChip(
                                    selected = selectedBoard == b,
                                    onClick = { selectedBoard = b },
                                    label = { Text(b.shortLabel) },
                                    modifier = Modifier.testTag("board_chip_${b.code}")
                                )
                            }
                            CommerceClass.entries.forEach { c ->
                                FilterChip(
                                    selected = selectedClass == c,
                                    onClick = { selectedClass = c },
                                    label = { Text(c.shortLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("class_chip_${c.code}")
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        SubjectChipRow(
                            subjects = CommerceCurriculum.subjects.map { it.name },
                            selectedSubject = selectedSubject,
                            onSelect = { selectedSubject = it }
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Chapter",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.mutedText
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (listOf("Full Syllabus") + chapters).forEach { chap ->
                                FilterChip(
                                    selected = selectedChapter == chap,
                                    onClick = { selectedChapter = chap },
                                    label = { Text(chap, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        LanguageChipRow(
                            selectedLanguage = selectedLanguage,
                            onSelect = { selectedLanguage = it }
                        )
                    }
                }
            }

            when (subTab) {
                0 -> {
                    // PRACTICE QUIZ & TIMED MOCK
                    if (quizState == null) {
                        item {
                            CommerceCard {
                                Text(
                                    text = "Configure Interactive Test",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "MCQ" to "MCQs",
                                        "CHAPTER_TEST" to "Chapter Test",
                                        "SUBJECT_TEST" to "Subject Test",
                                        "TIMED_MOCK" to "Timed Mock"
                                    ).forEach { (code, label) ->
                                        FilterChip(
                                            selected = quizMode == code,
                                            onClick = { quizMode = code },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(5, 10, 15).forEach { count ->
                                        FilterChip(
                                            selected = questionCount == count,
                                            onClick = { questionCount = count },
                                            label = { Text("$count Questions") }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = {
                                        viewModel.startPracticeQuiz(
                                            board = selectedBoard,
                                            classLevel = selectedClass,
                                            subject = selectedSubject,
                                            chapter = selectedChapter,
                                            mode = quizMode,
                                            questionCount = questionCount,
                                            language = selectedLanguage
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("start_quiz_button")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Start AI Practice Test")
                                }
                            }
                        }
                    } else {
                        when (val qState = quizState) {
                            is UiState.Loading -> {
                                item { AiStreamingIndicator("Generating verified Commerce questions...") }
                            }
                            is UiState.Error -> {
                                item {
                                    ErrorBanner(
                                        message = qState.message,
                                        onRetry = { viewModel.resetQuiz() }
                                    )
                                }
                            }
                            is UiState.Success -> {
                                val quiz: GeneratedQuiz = qState.data
                                item {
                                    CommerceCard(elevated = true) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = quiz.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${quizAnswers.size}/${quiz.questions.size} answered",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ext.mutedText
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Timer,
                                                    contentDescription = "Elapsed time",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "%02d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60),
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontFamily = JetBrainsMonoFontFamily
                                                    ),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }

                                items(quiz.questions.indices.toList()) { qIdx ->
                                    val q = quiz.questions[qIdx]
                                    val chosen = quizAnswers[qIdx]
                                    CommerceCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Q${qIdx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            AccentPillBadge(text = q.topicTag)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = q.question,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            q.options.forEachIndexed { oIdx, option ->
                                                val isChosen = chosen == oIdx
                                                val isCorrect = oIdx == q.correctIndex
                                                val borderColor = when {
                                                    quizSubmitted && isCorrect -> MaterialTheme.colorScheme.primary
                                                    quizSubmitted && isChosen && !isCorrect -> MaterialTheme.colorScheme.error
                                                    isChosen -> MaterialTheme.colorScheme.primary
                                                    else -> ext.cardBorder
                                                }
                                                val bgColor = when {
                                                    quizSubmitted && isCorrect -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                    quizSubmitted && isChosen && !isCorrect -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                                    isChosen -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> MaterialTheme.colorScheme.surface
                                                }
                                                Surface(
                                                    onClick = { viewModel.selectQuizAnswer(qIdx, oIdx) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = bgColor,
                                                    border = BorderStroke(1.dp, borderColor),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("quiz_q${qIdx}_opt$oIdx")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Text(
                                                            text = "${'A' + oIdx}.",
                                                            style = MaterialTheme.typography.labelLarge.copy(
                                                                fontFamily = JetBrainsMonoFontFamily
                                                            ),
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                        Text(
                                                            text = option,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        if (quizSubmitted && isCorrect) {
                                                            Icon(
                                                                Icons.Rounded.CheckCircle,
                                                                contentDescription = "Correct",
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (quizSubmitted && q.explanation.isNotBlank()) {
                                            Spacer(Modifier.height(10.dp))
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surface
                                            ) {
                                                Text(
                                                    text = "Explanation: ${q.explanation}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ext.mutedText,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (!quizSubmitted) {
                                            Button(
                                                onClick = {
                                                    viewModel.submitQuiz(
                                                        board = selectedBoard,
                                                        classLevel = selectedClass,
                                                        subject = selectedSubject,
                                                        chapter = selectedChapter,
                                                        mode = quizMode
                                                    )
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(50.dp)
                                                    .testTag("submit_quiz_button")
                                            ) {
                                                Text("Submit & Evaluate")
                                            }
                                        } else {
                                            Button(
                                                onClick = { viewModel.resetQuiz() },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(50.dp)
                                                    .testTag("new_quiz_button")
                                            ) {
                                                Text("Start Another Test")
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.resetQuiz() },
                                            modifier = Modifier.height(50.dp)
                                        ) {
                                            Text("Exit")
                                        }
                                    }
                                }
                            }
                            null -> Unit
                        }
                    }
                }

                1 -> {
                    // EXAM PREP MODULE (1-8 MARKS & MODEL PAPERS)
                    item {
                        CommerceCard {
                            Text(
                                text = "Exam Preparation Mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CommerceCurriculum.examTypes.forEach { type ->
                                    FilterChip(
                                        selected = examType == type,
                                        onClick = { examType = type },
                                        label = { Text(type) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Answer Writing Marks",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.mutedText
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CommerceCurriculum.markSchemes.forEach { m ->
                                    FilterChip(
                                        selected = marksWeight == m,
                                        onClick = { marksWeight = m },
                                        label = { Text("${m}M") },
                                        modifier = Modifier.testTag("exam_marks_$m")
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Note: Generated questions and model papers are AI practice aids aligned with ${selectedBoard.shortLabel} patterns, not guaranteed exam paper questions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    viewModel.generateExamPrep(
                                        board = selectedBoard,
                                        classLevel = selectedClass,
                                        subject = selectedSubject,
                                        chapter = selectedChapter,
                                        examType = examType,
                                        marks = marksWeight,
                                        language = selectedLanguage
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("generate_exam_prep_button")
                            ) {
                                Text("Generate $marksWeight-Mark $examType")
                            }
                        }
                    }

                    when (val ep = examPrepState) {
                        is AiStreamState.Loading -> {
                            item { AiStreamingIndicator("Preparing $marksWeight-mark exam material...") }
                        }
                        is AiStreamState.Streaming -> {
                            item {
                                CommerceCard {
                                    AccentPillBadge(text = "Streaming • ${marksWeight}M Mode")
                                    Spacer(Modifier.height(8.dp))
                                    MarkdownText(markdown = ep.text)
                                }
                            }
                        }
                        is AiStreamState.Success -> {
                            item {
                                CommerceCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AccentPillBadge(text = "${selectedBoard.shortLabel} • $examType (${marksWeight}M)")
                                        IconButton(
                                            onClick = {
                                                viewModel.saveStudyNote(
                                                    title = "$selectedSubject — $examType (${marksWeight}M)",
                                                    subject = selectedSubject,
                                                    chapter = selectedChapter,
                                                    board = selectedBoard,
                                                    classLevel = selectedClass,
                                                    language = selectedLanguage,
                                                    length = NotesLength.DETAILED,
                                                    difficulty = DifficultyLevel.EXAM_READY,
                                                    contentMarkdown = ep.text,
                                                    sourceType = "AI_GENERATED"
                                                )
                                            }
                                        ) {
                                            Icon(
                                                Icons.Rounded.BookmarkAdd,
                                                contentDescription = "Save to notes",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    MarkdownText(markdown = ep.text)
                                }
                            }
                        }
                        is AiStreamState.Error -> {
                            item { ErrorBanner(message = ep.message) }
                        }
                        else -> Unit
                    }
                }

                else -> {
                    // ANALYTICS & HISTORY
                    item {
                        val weakTopics = profile?.weakTopics.orEmpty()
                        val avgScore = if (results.isEmpty()) 0 else results.map { it.scorePercent }.average().toInt()
                        CommerceCard(elevated = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "PERFORMANCE SUMMARY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "$avgScore% Avg Accuracy",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                AccentPillBadge(text = "${results.size} Tests")
                            }
                            if (weakTopics.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Weak Topics Identified",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.warning
                                )
                                Spacer(Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    weakTopics.forEach { topic ->
                                        AccentPillBadge(
                                            text = topic,
                                            containerColor = ext.warning.copy(alpha = 0.16f),
                                            contentColor = ext.warning
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (results.isEmpty()) {
                        item {
                            EmptyStudyIllustrationCard(
                                title = "No Test History Yet",
                                subtitle = "Take your first chapter-wise MCQ or timed mock exam to track accuracy and weak topics.",
                                actionLabel = "Take a Practice Test",
                                onAction = { subTab = 0 }
                            )
                        }
                    } else {
                        items(results, key = { it.id }) { res ->
                            CommerceCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${res.subject} • ${res.mode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = res.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${res.correctAnswers}/${res.totalQuestions} correct • ${res.durationSeconds}s",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.mutedText
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "${res.scorePercent}%",
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (res.scorePercent >= 60) MaterialTheme.colorScheme.primary else ext.warning
                                        )
                                        IconButton(onClick = { viewModel.deleteTestResult(res.id) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete test record",
                                                tint = ext.mutedText
                                            )
                                        }
                                    }
                                }
                                if (res.summaryFeedback.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = res.summaryFeedback,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
