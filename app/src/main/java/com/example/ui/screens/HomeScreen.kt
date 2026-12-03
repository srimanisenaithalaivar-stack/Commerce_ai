package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.ChatSession
import com.example.domain.CommerceClass
import com.example.domain.CommerceCurriculum
import com.example.domain.EducationBoard
import com.example.domain.StudentProfile
import com.example.domain.StudyNote
import com.example.domain.StudyTask
import com.example.domain.TestResult
import com.example.domain.UiState
import com.example.ui.BottomTab
import com.example.ui.CommerceViewModel
import com.example.ui.TutorMode
import com.example.ui.components.AccentPillBadge
import com.example.ui.components.CommerceCard
import com.example.ui.components.ErrorBanner
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalCommerceColors
import java.util.Calendar

@Composable
fun HomeScreen(
    viewModel: CommerceViewModel,
    modifier: Modifier = Modifier
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val testResultsState by viewModel.testResultsState.collectAsStateWithLifecycle()
    val tasksState by viewModel.studyTasksState.collectAsStateWithLifecycle()
    val chatSessionsState by viewModel.chatSessionsState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val results = (testResultsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val sessions = (chatSessionsState as? UiState.Success)?.data.orEmpty()

    val ext = LocalCommerceColors.current
    val firstName = profile?.displayName?.substringBefore(" ")?.takeIf { it.isNotBlank() } ?: "Scholar"
    val board = EducationBoard.fromCode(profile?.board ?: EducationBoard.HSC.code)
    val classLevel = CommerceClass.fromCode(profile?.classLevel ?: CommerceClass.CLASS_12.code)

    val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 4..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    val goalMins = (profile?.dailyGoalMinutes ?: 90L).coerceAtLeast(10L)
    val studiedMins = profile?.todayStudiedMinutes ?: 0L
    val goalProgress = (studiedMins.toFloat() / goalMins.toFloat()).coerceIn(0f, 1f)
    val avgAccuracy = if (results.isEmpty()) null else results.map { it.scorePercent }.average().toInt()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$greeting, $firstName",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccentPillBadge(text = "${board.shortLabel} • ${classLevel.shortLabel}")
                            AccentPillBadge(
                                text = "${profile?.streakDays ?: 1}d streak",
                                containerColor = ext.deepTint,
                                contentColor = ext.emeraldGlow
                            )
                        }
                    }
                    Surface(
                        onClick = { viewModel.navigateToTab(BottomTab.PROFILE) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.testTag("home_profile_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = ext.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${avgAccuracy ?: "--"}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (profileState is UiState.Error) {
                item {
                    ErrorBanner(message = (profileState as UiState.Error).message)
                }
            }

            // Hero Progress Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_commerce_hero),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.25f,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "TODAY'S STUDY PROGRESS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "$studiedMins / $goalMins mins",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${(goalProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { goalProgress },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricMiniPill("Saved Notes", "${notes.size}")
                            MetricMiniPill("Tests Taken", "${results.size}")
                            MetricMiniPill("Tasks Left", "${tasks.count { !it.completed }}")
                        }
                    }
                }
            }

            // 5 Quick Action Shortcuts
            item {
                Text(
                    text = "Quick Workspace",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            title = "AI Tutor",
                            subtitle = "Concept clarity",
                            icon = Icons.Rounded.AutoAwesome,
                            highlighted = true,
                            testTag = "shortcut_ai_tutor",
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.openTutorShortcut(TutorMode.TUTOR) }
                        )
                        QuickActionTile(
                            title = "Ask a Doubt",
                            subtitle = "Instant Q&A",
                            icon = Icons.Rounded.Psychology,
                            testTag = "shortcut_ask_doubt",
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.openTutorShortcut(TutorMode.TUTOR) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            title = "Solve Question",
                            subtitle = "Photo, PDF or text",
                            icon = Icons.Rounded.Calculate,
                            testTag = "shortcut_solve_question",
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.openTutorShortcut(TutorMode.SOLVER) }
                        )
                        QuickActionTile(
                            title = "Generate Notes",
                            subtitle = "Exam-ready notes",
                            icon = Icons.Rounded.EditNote,
                            testTag = "shortcut_generate_notes",
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.openNotesGeneratorShortcut() }
                        )
                    }
                    QuickActionWideTile(
                        title = "Practice Questions & Mock Exams",
                        subtitle = "Timed MCQs, 1–8 mark answers & HSC/CBSE patterns",
                        icon = Icons.Rounded.Quiz,
                        testTag = "shortcut_practice_quiz",
                        onClick = { viewModel.navigateToTab(BottomTab.PRACTICE) }
                    )
                }
            }

            // Today's Study Goals (Interactive from Planner)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today's Study Goals",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = {
                            viewModel.setLibrarySubTab(2)
                            viewModel.navigateToTab(BottomTab.LIBRARY)
                        },
                        modifier = Modifier.testTag("home_open_planner")
                    ) {
                        Text("Study Planner")
                    }
                }
                if (tasks.isEmpty()) {
                    CommerceCard(
                        onClick = {
                            viewModel.setLibrarySubTab(2)
                            viewModel.navigateToTab(BottomTab.LIBRARY)
                        },
                        modifier = Modifier.testTag("home_empty_goals_card")
                    ) {
                        Text(
                            text = "No study tasks scheduled yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap to generate an AI-personalized schedule based on your exam dates and weak topics.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.mutedText
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        tasks.take(4).forEach { task ->
                            GoalTaskRow(
                                task = task,
                                onToggle = { viewModel.toggleTaskCompleted(task) }
                            )
                        }
                    }
                }
            }

            // Recently Studied Subjects
            item {
                Text(
                    text = "Your Commerce Subjects",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                val subjectsToShow = (profile?.selectedSubjects?.takeIf { it.isNotEmpty() }
                    ?: CommerceCurriculum.subjects.map { it.name })
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    subjectsToShow.forEach { subjName ->
                        val subjObj = CommerceCurriculum.findSubject(subjName)
                        Surface(
                            onClick = { viewModel.openTutorShortcut(TutorMode.TUTOR, subjObj.name) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .width(155.dp)
                                .testTag("home_subject_${subjObj.id}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = subjObj.shortName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${subjObj.chaptersFor(classLevel).size} chapters",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                            }
                        }
                    }
                }
            }

            // Recent Activity
            item {
                Text(
                    text = "Recent Activity",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                RecentActivitySection(
                    notes = notes,
                    results = results,
                    sessions = sessions,
                    onOpenNotes = {
                        viewModel.setLibrarySubTab(0)
                        viewModel.navigateToTab(BottomTab.LIBRARY)
                    },
                    onOpenPractice = { viewModel.navigateToTab(BottomTab.PRACTICE) },
                    onOpenSession = { session ->
                        viewModel.selectChatSession(session)
                        viewModel.navigateToTab(BottomTab.TUTOR)
                    }
                )
            }
        }
    }
}

@Composable
private fun MetricMiniPill(label: String, value: String) {
    val ext = LocalCommerceColors.current
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText
        )
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val ext = LocalCommerceColors.current
    CommerceCard(
        onClick = onClick,
        elevated = highlighted,
        modifier = modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (highlighted) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActionWideTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = LocalCommerceColors.current
    CommerceCard(onClick = onClick, modifier = Modifier.testTag(testTag)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun GoalTaskRow(
    task: StudyTask,
    onToggle: () -> Unit
) {
    val ext = LocalCommerceColors.current
    Surface(
        onClick = onToggle,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_goal_${task.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (task.completed) "Completed" else "Pending",
                tint = if (task.completed) MaterialTheme.colorScheme.primary else ext.mutedText
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (task.completed) ext.mutedText else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${task.subject} • ${task.estimatedMinutes} min • ${task.priority}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            }
        }
    }
}

@Composable
private fun RecentActivitySection(
    notes: List<StudyNote>,
    results: List<TestResult>,
    sessions: List<ChatSession>,
    onOpenNotes: () -> Unit,
    onOpenPractice: () -> Unit,
    onOpenSession: (ChatSession) -> Unit
) {
    val ext = LocalCommerceColors.current
    if (notes.isEmpty() && results.isEmpty() && sessions.isEmpty()) {
        CommerceCard {
            Text(
                text = "Your study timeline will appear here",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Ask AI Tutor a question, generate revision notes, or complete a timed quiz to track progress.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText
            )
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sessions.take(2).forEach { sess ->
            CommerceCard(onClick = { onOpenSession(sess) }) {
                Text(
                    text = "AI Session • ${sess.subject}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = sess.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = sess.lastMessagePreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        results.take(2).forEach { res ->
            CommerceCard(onClick = onOpenPractice) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Quiz Score • ${res.subject}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = res.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${res.scorePercent}%",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        notes.take(2).forEach { note ->
            CommerceCard(onClick = onOpenNotes) {
                Text(
                    text = "Saved Note • ${note.subject}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
