package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Success(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Commerce Student",
    val board: String = EducationBoard.HSC.code,
    val classLevel: String = CommerceClass.CLASS_12.code,
    val preferredLanguage: String = StudyLanguage.ENGLISH.code,
    val themeMode: String = "DARK",
    val responseDepth: String = ResponseDepth.STEP_BY_STEP.code,
    val selectedSubjects: List<String> = CommerceCurriculum.defaultSelectedSubjectNames,
    val weakTopics: List<String> = emptyList(),
    val dailyGoalMinutes: Long = 90L,
    val todayStudiedMinutes: Long = 0L,
    val streakDays: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "Accountancy & Bookkeeping",
    val chapter: String = "",
    val board: String = EducationBoard.HSC.code,
    val classLevel: String = CommerceClass.CLASS_12.code,
    val language: String = StudyLanguage.ENGLISH.code,
    val lengthMode: String = NotesLength.DETAILED.code,
    val difficulty: String = DifficultyLevel.EXAM_READY.code,
    val contentMarkdown: String = "",
    val sourceType: String = "AI_GENERATED",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestResult(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val chapter: String = "",
    val board: String = EducationBoard.HSC.code,
    val classLevel: String = CommerceClass.CLASS_12.code,
    val mode: String = "MCQ",
    val totalQuestions: Long = 0L,
    val correctAnswers: Long = 0L,
    val scorePercent: Long = 0L,
    val durationSeconds: Long = 0L,
    val weakTopicsDetected: List<String> = emptyList(),
    val summaryFeedback: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val chapter: String = "",
    val scheduledDate: String = "",
    val estimatedMinutes: Long = 30L,
    val priority: String = "MEDIUM",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fileName: String = "",
    val docCategory: String = "NOTES",
    val subject: String = "Accountancy & Bookkeeping",
    val pageCount: Long = 0L,
    val summary: String = "",
    val keyConcepts: List<String> = emptyList(),
    val localFileName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "Accountancy & Bookkeeping",
    val mode: String = "TUTOR",
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val text: String = "",
    val hasAttachment: Boolean = false,
    val attachmentLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// Structured AI output models
data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val topicTag: String
)

data class GeneratedQuiz(
    val title: String,
    val questions: List<QuizQuestion>
)

data class StudyPlanItem(
    val title: String,
    val subject: String,
    val chapter: String,
    val scheduledDate: String,
    val estimatedMinutes: Int,
    val priority: String
)

data class GeneratedStudyPlan(
    val strategyTip: String,
    val tasks: List<StudyPlanItem>
)

data class DocumentAnalysisResult(
    val summary: String,
    val keyConcepts: List<String>,
    val importantDefinitions: List<String>,
    val practiceQuestions: List<String>
)
