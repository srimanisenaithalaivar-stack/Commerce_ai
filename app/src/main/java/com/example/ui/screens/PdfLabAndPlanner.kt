package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.CommerceClass
import com.example.domain.CommerceCurriculum
import com.example.domain.DifficultyLevel
import com.example.domain.EducationBoard
import com.example.domain.NotesLength
import com.example.domain.StudyLanguage
import com.example.domain.UiState
import com.example.ui.CommerceViewModel
import com.example.ui.TutorMode
import com.example.ui.components.AccentPillBadge
import com.example.ui.components.AiStreamingIndicator
import com.example.ui.components.CommerceCard
import com.example.ui.components.EmptyStudyIllustrationCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SubjectChipRow
import com.example.ui.theme.LocalCommerceColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfLabTabContent(viewModel: CommerceViewModel) {
    val context = LocalContext.current
    val ext = LocalCommerceColors.current

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val documentsState by viewModel.documentsState.collectAsStateWithLifecycle()
    val loadedPdf by viewModel.loadedPdf.collectAsStateWithLifecycle()
    val docAnalysisState by viewModel.docAnalysisState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val board = EducationBoard.fromCode(profile?.board ?: EducationBoard.HSC.code)
    val classLevel = CommerceClass.fromCode(profile?.classLevel ?: CommerceClass.CLASS_12.code)
    val language = StudyLanguage.fromCode(profile?.preferredLanguage ?: StudyLanguage.ENGLISH.code)
    val savedDocs = (documentsState as? UiState.Success)?.data.orEmpty()

    var docCategory by remember { mutableStateOf("NOTES") }
    var docSubject by remember { mutableStateOf(CommerceCurriculum.subjects.first().name) }
    var startPageIndex by remember { mutableIntStateOf(0) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            startPageIndex = 0
            viewModel.importPdfForLab(context, uri, 0)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CommerceCard {
                Text(
                    text = "PDF & Document Intelligence",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Upload textbooks, notes, assignments, or question papers. Commerce AI analyzes pages cleanly and distinguishes document facts from added explanations.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "TEXTBOOK" to "Textbook",
                        "NOTES" to "Notes",
                        "ASSIGNMENT" to "Assignment",
                        "QUESTION_PAPER" to "Question Paper",
                        "REFERENCE" to "Reference"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = docCategory == code,
                            onClick = { docCategory = code },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                SubjectChipRow(
                    subjects = CommerceCurriculum.subjects.map { it.name },
                    selectedSubject = docSubject,
                    onSelect = { docSubject = it }
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("upload_pdf_lab_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Upload PDF Document")
                }
            }
        }

        loadedPdf?.let { pdf ->
            item {
                CommerceCard(elevated = true) {
                    Text(
                        text = pdf.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Total Pages: ${pdf.pageCount} • Loaded ${pdf.renderedPages.size} page(s) from page ${startPageIndex + 1}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pdf.renderedPages.forEachIndexed { idx, bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "PDF Page ${startPageIndex + idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 96.dp, height = 130.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val endPage = (startPageIndex + pdf.renderedPages.size).coerceAtMost(pdf.pageCount)
                                viewModel.analyzeLoadedPdf(
                                    docCategory = docCategory,
                                    subject = docSubject,
                                    pageRangeLabel = "Pages ${startPageIndex + 1}–$endPage of ${pdf.pageCount}",
                                    language = language
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("analyze_pdf_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Summarize & Extract")
                        }
                        OutlinedButton(onClick = { viewModel.clearLoadedPdf() }) {
                            Text("Close")
                        }
                    }
                }
            }
        }

        when (val state = docAnalysisState) {
            is UiState.Loading -> {
                item { AiStreamingIndicator("Reading PDF pages & extracting concepts...") }
            }
            is UiState.Error -> {
                item { ErrorBanner(message = state.message) }
            }
            is UiState.Success -> {
                val analysis = state.data
                item {
                    CommerceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AccentPillBadge(text = "From Uploaded Document")
                            IconButton(
                                onClick = {
                                    val body = buildString {
                                        appendLine("## Document Summary")
                                        appendLine(analysis.summary)
                                        appendLine("\n## Key Concepts")
                                        analysis.keyConcepts.forEach { appendLine("- $it") }
                                        appendLine("\n## Important Definitions")
                                        analysis.importantDefinitions.forEach { appendLine("- $it") }
                                        appendLine("\n## Practice Questions")
                                        analysis.practiceQuestions.forEach { appendLine("- $it") }
                                    }
                                    viewModel.saveStudyNote(
                                        title = loadedPdf?.displayName ?: "PDF Summary Notes",
                                        subject = docSubject,
                                        chapter = "Document Summary",
                                        board = board,
                                        classLevel = classLevel,
                                        language = language,
                                        length = NotesLength.DETAILED,
                                        difficulty = DifficultyLevel.EXAM_READY,
                                        contentMarkdown = body,
                                        sourceType = "DOCUMENT_SUMMARY"
                                    )
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.BookmarkAdd,
                                    contentDescription = "Save summary to Notes",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(analysis.summary, style = MaterialTheme.typography.bodyMedium)
                        if (analysis.keyConcepts.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text("Key Concepts", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                analysis.keyConcepts.forEach { c -> AccentPillBadge(text = c) }
                            }
                        }
                        if (analysis.practiceQuestions.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text("Practice Questions from Document", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            analysis.practiceQuestions.forEachIndexed { idx, q ->
                                Text("${idx + 1}. $q", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                            }
                        }
                    }
                }
            }
            null -> Unit
        }

        item {
            Text(
                text = "Saved Documents (${savedDocs.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (savedDocs.isEmpty()) {
            item {
                EmptyStudyIllustrationCard(
                    title = "No Uploaded PDFs Yet",
                    subtitle = "Import a textbook chapter, handwritten note PDF, or board question paper above."
                )
            }
        } else {
            items(savedDocs, key = { it.id }) { doc ->
                CommerceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            AccentPillBadge(text = "${doc.docCategory} • ${doc.pageCount}p")
                            Spacer(Modifier.height(6.dp))
                            Text(doc.fileName, style = MaterialTheme.typography.titleMedium)
                            Text(doc.subject, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    viewModel.openTutorShortcut(
                                        mode = TutorMode.DOC_QA,
                                        subject = doc.subject,
                                        document = doc
                                    )
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.QuestionAnswer,
                                    contentDescription = "Ask AI about document",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { viewModel.deleteDocument(context, doc) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete document",
                                    tint = ext.mutedText
                                )
                            }
                        }
                    }
                    if (doc.summary.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = doc.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { viewModel.loadCachedPdfPages(context, doc, 0) }
                    ) {
                        Text("Open Offline Preview")
                    }
                }
            }
        }
    }
}

@Composable
fun StudyPlannerTabContent(viewModel: CommerceViewModel) {
    val ext = LocalCommerceColors.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val tasksState by viewModel.studyTasksState.collectAsStateWithLifecycle()
    val plannerLoading by viewModel.plannerLoading.collectAsStateWithLifecycle()
    val plannerTip by viewModel.plannerTip.collectAsStateWithLifecycle()
    val plannerError by viewModel.plannerError.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val board = EducationBoard.fromCode(profile?.board ?: EducationBoard.HSC.code)
    val classLevel = CommerceClass.fromCode(profile?.classLevel ?: CommerceClass.CLASS_12.code)
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()

    var examDateText by remember { mutableStateOf("Feb 2027 Board Exams") }
    var dailyHours by remember { mutableFloatStateOf(3.0f) }
    var completedChapters by remember { mutableStateOf("") }
    var pendingChapters by remember { mutableStateOf("Partnership Final Accounts, Cash Flow, National Income") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CommerceCard {
                Text(
                    text = "Smart Study Planner",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = examDateText,
                    onValueChange = { examDateText = it },
                    label = { Text("Exam Date / Timeline") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Daily Available Hours: ${String.format("%.1f", dailyHours)} hrs/day",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Slider(
                    value = dailyHours,
                    onValueChange = { dailyHours = it },
                    valueRange = 1f..10f,
                    steps = 17
                )
                OutlinedTextField(
                    value = completedChapters,
                    onValueChange = { completedChapters = it },
                    label = { Text("Completed Chapters (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pendingChapters,
                    onValueChange = { pendingChapters = it },
                    label = { Text("Pending / Priority Chapters") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        viewModel.generateStudyPlan(
                            board = board,
                            classLevel = classLevel,
                            examDateText = examDateText,
                            dailyHours = dailyHours,
                            subjects = profile?.selectedSubjects.orEmpty(),
                            completedChapters = completedChapters,
                            pendingChapters = pendingChapters,
                            weakTopics = profile?.weakTopics.orEmpty()
                        )
                    },
                    enabled = !plannerLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("generate_study_plan_button")
                ) {
                    Text("Generate AI Study Schedule")
                }
            }
        }

        if (plannerLoading) {
            item { AiStreamingIndicator("Building your personalized Commerce schedule...") }
        }
        plannerError?.let { err ->
            item { ErrorBanner(message = err) }
        }
        plannerTip?.let { tip ->
            item {
                CommerceCard(elevated = true) {
                    AccentPillBadge(text = "AI Strategy Tip")
                    Spacer(Modifier.height(6.dp))
                    Text(tip, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            val doneCount = tasks.count { it.completed }
            Text(
                text = "Scheduled Tasks ($doneCount/${tasks.size} completed)",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (tasks.isEmpty()) {
            item {
                EmptyStudyIllustrationCard(
                    title = "No Study Plan Tasks Yet",
                    subtitle = "Enter your exam timeline and pending chapters above to build a realistic schedule."
                )
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                Surface(
                    onClick = { viewModel.toggleTaskCompleted(task) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "Toggle completion",
                            tint = if (task.completed) MaterialTheme.colorScheme.primary else ext.mutedText
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (task.completed) ext.mutedText else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${task.subject} • ${task.scheduledDate} • ${task.estimatedMinutes}m • ${task.priority}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText
                            )
                        }
                        IconButton(onClick = { viewModel.deleteStudyTask(task.id) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete task",
                                tint = ext.mutedText
                            )
                        }
                    }
                }
            }
        }
    }
}
