package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CommerceAiService
import com.example.core.LoadedPdfInfo
import com.example.core.MediaHelper
import com.example.data.CommerceRepository
import com.example.domain.AiStreamState
import com.example.domain.ChatMessage
import com.example.domain.ChatSession
import com.example.domain.CommerceClass
import com.example.domain.CommerceCurriculum
import com.example.domain.DifficultyLevel
import com.example.domain.DocumentAnalysisResult
import com.example.domain.EducationBoard
import com.example.domain.GeneratedQuiz
import com.example.domain.NotesLength
import com.example.domain.ResponseDepth
import com.example.domain.StudentProfile
import com.example.domain.StudyDocument
import com.example.domain.StudyLanguage
import com.example.domain.StudyNote
import com.example.domain.StudyTask
import com.example.domain.TestResult
import com.example.domain.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "CommerceViewModel"
private const val STOP_TIMEOUT_MS = 5000L

enum class BottomTab(val route: String, val label: String) {
    HOME("home", "Home"),
    TUTOR("tutor", "AI Tutor"),
    PRACTICE("practice", "Practice"),
    LIBRARY("library", "Library"),
    PROFILE("profile", "Profile")
}

enum class TutorMode(val code: String, val label: String) {
    TUTOR("TUTOR", "Concept Tutor"),
    SOLVER("SOLVER", "Question Solver"),
    DOC_QA("DOC_QA", "Doc Q&A")
}

class CommerceViewModel(
    private val repository: CommerceRepository,
    private val aiService: CommerceAiService,
    private val currentUserId: String,
    private val googleDisplayName: String?
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(tagLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $tagLabel", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load $tagLabel"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<StudentProfile?>> =
        repository.observeProfile(currentUserId).toUiState("profile")

    val notesState: StateFlow<UiState<List<StudyNote>>> =
        repository.observeNotes(currentUserId)
            .map { repository.sortNotesLocally(it) }
            .toUiState("notes")

    val testResultsState: StateFlow<UiState<List<TestResult>>> =
        repository.observeTestResults(currentUserId).toUiState("testResults")

    val studyTasksState: StateFlow<UiState<List<StudyTask>>> =
        repository.observeStudyTasks(currentUserId).toUiState("studyTasks")

    val documentsState: StateFlow<UiState<List<StudyDocument>>> =
        repository.observeDocuments(currentUserId).toUiState("documents")

    val chatSessionsState: StateFlow<UiState<List<ChatSession>>> =
        repository.observeChatSessions(currentUserId).toUiState("chatSessions")

    // Active navigation & cross-screen triggers
    private val _selectedTab = MutableStateFlow(BottomTab.HOME)
    val selectedTab: StateFlow<BottomTab> = _selectedTab.asStateFlow()

    private val _librarySubTab = MutableStateFlow(0) // 0=Notes, 1=PDF Lab, 2=Planner
    val librarySubTab: StateFlow<Int> = _librarySubTab.asStateFlow()

    private val _openNotesGeneratorSignal = MutableStateFlow(false)
    val openNotesGeneratorSignal: StateFlow<Boolean> = _openNotesGeneratorSignal.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    // --- TUTOR / QUESTION SOLVER STATE ---
    private val _tutorMode = MutableStateFlow(TutorMode.TUTOR)
    val tutorMode: StateFlow<TutorMode> = _tutorMode.asStateFlow()

    private val _tutorSubject = MutableStateFlow(CommerceCurriculum.subjects.first().name)
    val tutorSubject: StateFlow<String> = _tutorSubject.asStateFlow()

    private val _tutorLanguage = MutableStateFlow(StudyLanguage.ENGLISH)
    val tutorLanguage: StateFlow<StudyLanguage> = _tutorLanguage.asStateFlow()

    private val _solverStyle = MutableStateFlow("AUTO") // AUTO, NUMERICAL, THEORY
    val solverStyle: StateFlow<String> = _solverStyle.asStateFlow()

    private val _solverMarks = MutableStateFlow(4)
    val solverMarks: StateFlow<Int> = _solverMarks.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeMessagesState: StateFlow<List<ChatMessage>> = _activeSessionId
        .flatMapLatest { sid ->
            if (sid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeChatMessages(currentUserId, sid)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Error observing chat messages", error)
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _tutorStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val tutorStreamState: StateFlow<AiStreamState> = _tutorStreamState.asStateFlow()

    private val _pendingBitmaps = MutableStateFlow<List<Bitmap>>(emptyList())
    val pendingBitmaps: StateFlow<List<Bitmap>> = _pendingBitmaps.asStateFlow()

    private val _pendingAttachmentLabel = MutableStateFlow<String?>(null)
    val pendingAttachmentLabel: StateFlow<String?> = _pendingAttachmentLabel.asStateFlow()

    private val _attachedDocument = MutableStateFlow<StudyDocument?>(null)
    val attachedDocument: StateFlow<StudyDocument?> = _attachedDocument.asStateFlow()

    // --- PRACTICE QUIZ & EXAM PREP STATE ---
    private val _quizGenerationState = MutableStateFlow<UiState<GeneratedQuiz>?>(null)
    val quizGenerationState: StateFlow<UiState<GeneratedQuiz>?> = _quizGenerationState.asStateFlow()

    private val _quizAnswers = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val quizAnswers: StateFlow<Map<Int, Int>> = _quizAnswers.asStateFlow()

    private val _quizSubmitted = MutableStateFlow(false)
    val quizSubmitted: StateFlow<Boolean> = _quizSubmitted.asStateFlow()

    private val _quizElapsedSeconds = MutableStateFlow(0)
    val quizElapsedSeconds: StateFlow<Int> = _quizElapsedSeconds.asStateFlow()

    private var quizTimerJob: Job? = null

    private val _examPrepState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val examPrepState: StateFlow<AiStreamState> = _examPrepState.asStateFlow()

    // --- NOTES GENERATOR STATE ---
    private val _notesGenState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val notesGenState: StateFlow<AiStreamState> = _notesGenState.asStateFlow()

    // --- PDF LAB STATE ---
    private val _loadedPdf = MutableStateFlow<LoadedPdfInfo?>(null)
    val loadedPdf: StateFlow<LoadedPdfInfo?> = _loadedPdf.asStateFlow()

    private val _docAnalysisState = MutableStateFlow<UiState<DocumentAnalysisResult>?>(null)
    val docAnalysisState: StateFlow<UiState<DocumentAnalysisResult>?> = _docAnalysisState.asStateFlow()

    // --- STUDY PLANNER STATE ---
    private val _plannerLoading = MutableStateFlow(false)
    val plannerLoading: StateFlow<Boolean> = _plannerLoading.asStateFlow()

    private val _plannerTip = MutableStateFlow<String?>(null)
    val plannerTip: StateFlow<String?> = _plannerTip.asStateFlow()

    private val _plannerError = MutableStateFlow<String?>(null)
    val plannerError: StateFlow<String?> = _plannerError.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(currentUserId, googleDisplayName)
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun navigateToTab(tab: BottomTab) {
        _selectedTab.value = tab
    }

    fun openTutorShortcut(
        mode: TutorMode = TutorMode.TUTOR,
        subject: String? = null,
        document: StudyDocument? = null
    ) {
        _tutorMode.value = mode
        if (!subject.isNullOrBlank()) _tutorSubject.value = subject
        _attachedDocument.value = document
        if (document != null) {
            _activeSessionId.value = null
        }
        _selectedTab.value = BottomTab.TUTOR
    }

    fun openNotesGeneratorShortcut(subject: String? = null) {
        if (!subject.isNullOrBlank()) _tutorSubject.value = subject
        _librarySubTab.value = 0
        _openNotesGeneratorSignal.value = true
        _selectedTab.value = BottomTab.LIBRARY
    }

    fun consumeNotesGeneratorSignal() {
        _openNotesGeneratorSignal.value = false
    }

    fun setLibrarySubTab(index: Int) {
        _librarySubTab.value = index
    }

    fun setTutorMode(mode: TutorMode) {
        _tutorMode.value = mode
    }

    fun setTutorSubject(subject: String) {
        _tutorSubject.value = subject
    }

    fun setTutorLanguage(language: StudyLanguage) {
        _tutorLanguage.value = language
    }

    fun setSolverStyle(style: String) {
        _solverStyle.value = style
    }

    fun setSolverMarks(marks: Int) {
        _solverMarks.value = marks
    }

    fun selectChatSession(session: ChatSession) {
        _activeSessionId.value = session.id
        _tutorSubject.value = session.subject
        _tutorMode.value = TutorMode.entries.firstOrNull { it.code == session.mode } ?: TutorMode.TUTOR
        _tutorStreamState.value = AiStreamState.Idle
    }

    fun startNewChatSession() {
        _activeSessionId.value = null
        _tutorStreamState.value = AiStreamState.Idle
        _pendingBitmaps.value = emptyList()
        _pendingAttachmentLabel.value = null
    }

    fun attachImageFromUri(context: Context, uri: Uri, label: String = "Question Photo") {
        viewModelScope.launch {
            val bitmap = MediaHelper.decodeScaledBitmap(context, uri)
            if (bitmap != null) {
                _pendingBitmaps.value = listOf(bitmap)
                _pendingAttachmentLabel.value = label
                _tutorMode.value = TutorMode.SOLVER
            } else {
                showMessage("Could not read image. Please try another photo.")
            }
        }
    }

    fun attachPdfForSolver(context: Context, uri: Uri) {
        viewModelScope.launch {
            val tempId = "solver_${System.currentTimeMillis()}"
            val pdfInfo = MediaHelper.importAndRenderPdf(context, uri, tempId, 0, 4)
            if (pdfInfo != null && pdfInfo.renderedPages.isNotEmpty()) {
                _pendingBitmaps.value = pdfInfo.renderedPages
                _pendingAttachmentLabel.value = "PDF: ${pdfInfo.displayName} (${pdfInfo.renderedPages.size}/${pdfInfo.pageCount} pages)"
                _tutorMode.value = TutorMode.SOLVER
            } else {
                showMessage("Could not read PDF pages. Ensure it is a valid PDF.")
            }
        }
    }

    fun clearPendingAttachment() {
        _pendingBitmaps.value = emptyList()
        _pendingAttachmentLabel.value = null
    }

    fun detachDocumentContext() {
        _attachedDocument.value = null
    }

    fun sendTutorPrompt(promptText: String) {
        val cleanPrompt = promptText.trim()
        if (cleanPrompt.isEmpty() && _pendingBitmaps.value.isEmpty()) return

        val effectivePrompt = cleanPrompt.ifEmpty {
            "Solve the question shown in the attached image/PDF step by step."
        }
        val profile = (profileState.value as? UiState.Success)?.data
        val board = EducationBoard.fromCode(profile?.board ?: EducationBoard.HSC.code)
        val classLevel = CommerceClass.fromCode(profile?.classLevel ?: CommerceClass.CLASS_12.code)
        val depth = ResponseDepth.fromCode(profile?.responseDepth ?: ResponseDepth.STEP_BY_STEP.code)
        val subject = _tutorSubject.value
        val language = _tutorLanguage.value
        val mode = _tutorMode.value
        val imagesToSend = _pendingBitmaps.value
        val attachLabel = _pendingAttachmentLabel.value.orEmpty()
        val docCtx = _attachedDocument.value
        val history = activeMessagesState.value

        _pendingBitmaps.value = emptyList()
        _pendingAttachmentLabel.value = null
        _tutorStreamState.value = AiStreamState.Loading

        viewModelScope.launch {
            try {
                var sid = _activeSessionId.value
                if (sid.isNullOrBlank()) {
                    val created = repository.createChatSession(
                        userId = currentUserId,
                        title = effectivePrompt.take(70),
                        subject = subject,
                        mode = mode.code,
                        preview = effectivePrompt
                    )
                    sid = created.getOrNull()
                    if (sid != null) {
                        _activeSessionId.value = sid
                    }
                }
                if (!sid.isNullOrBlank()) {
                    repository.appendChatMessage(
                        userId = currentUserId,
                        sessionId = sid,
                        role = "USER",
                        text = effectivePrompt,
                        hasAttachment = imagesToSend.isNotEmpty(),
                        attachmentLabel = attachLabel
                    )
                }

                var finalReply = ""
                aiService.streamTutorOrSolver(
                    userPrompt = effectivePrompt,
                    history = history,
                    images = imagesToSend,
                    board = board,
                    classLevel = classLevel,
                    subject = subject,
                    language = language,
                    depth = depth,
                    isQuestionSolver = (mode == TutorMode.SOLVER),
                    solverStyle = _solverStyle.value,
                    marksWeight = _solverMarks.value,
                    documentContextTitle = docCtx?.fileName,
                    documentSummaryContext = docCtx?.summary
                ).collect { accumulated ->
                    finalReply = accumulated
                    _tutorStreamState.value = AiStreamState.Streaming(accumulated)
                }

                if (finalReply.isNotBlank()) {
                    _tutorStreamState.value = AiStreamState.Success(finalReply)
                    if (!sid.isNullOrBlank()) {
                        repository.appendChatMessage(
                            userId = currentUserId,
                            sessionId = sid,
                            role = "ASSISTANT",
                            text = finalReply
                        )
                    }
                    // Update studied minutes slightly for engagement
                    if (profile != null) {
                        repository.updateProfileFields(
                            userId = currentUserId,
                            todayStudiedMinutes = profile.todayStudiedMinutes + 5L
                        )
                    }
                } else {
                    _tutorStreamState.value = AiStreamState.Error("No response received from AI.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor AI timed out", e)
                _tutorStreamState.value = AiStreamState.Error("Request timed out. Please check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor AI failed", e)
                _tutorStreamState.value = AiStreamState.Error(e.localizedMessage ?: "AI Tutor request failed.")
            }
        }
    }

    // --- QUIZ & EXAM PREP ---

    fun startPracticeQuiz(
        board: EducationBoard,
        classLevel: CommerceClass,
        subject: String,
        chapter: String,
        mode: String,
        questionCount: Int,
        language: StudyLanguage
    ) {
        quizTimerJob?.cancel()
        _quizAnswers.value = emptyMap()
        _quizSubmitted.value = false
        _quizElapsedSeconds.value = 0
        _quizGenerationState.value = UiState.Loading

        viewModelScope.launch {
            try {
                val quiz = aiService.generateStructuredQuiz(
                    board = board,
                    classLevel = classLevel,
                    subject = subject,
                    chapter = chapter,
                    mode = mode,
                    questionCount = questionCount,
                    language = language
                )
                _quizGenerationState.value = UiState.Success(quiz)
                quizTimerJob = viewModelScope.launch {
                    while (!_quizSubmitted.value) {
                        delay(1000L)
                        _quizElapsedSeconds.value += 1
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Quiz generation timed out", e)
                _quizGenerationState.value = UiState.Error("Quiz generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz generation failed", e)
                _quizGenerationState.value = UiState.Error(e.localizedMessage ?: "Failed to generate quiz.")
            }
        }
    }

    fun selectQuizAnswer(questionIndex: Int, optionIndex: Int) {
        if (_quizSubmitted.value) return
        _quizAnswers.value = _quizAnswers.value.toMutableMap().apply {
            put(questionIndex, optionIndex)
        }
    }

    fun submitQuiz(
        board: EducationBoard,
        classLevel: CommerceClass,
        subject: String,
        chapter: String,
        mode: String
    ) {
        val quiz = (_quizGenerationState.value as? UiState.Success)?.data ?: return
        if (_quizSubmitted.value) return
        _quizSubmitted.value = true
        quizTimerJob?.cancel()

        val answers = _quizAnswers.value
        var correct = 0
        val weakTags = mutableSetOf<String>()
        quiz.questions.forEachIndexed { idx, q ->
            if (answers[idx] == q.correctIndex) {
                correct++
            } else if (q.topicTag.isNotBlank()) {
                weakTags.add(q.topicTag)
            }
        }
        val total = quiz.questions.size.coerceAtLeast(1)
        val pct = (correct * 100) / total
        val feedback = when {
            pct >= 80 -> "Excellent command of $chapter! Keep sharpening timed speed."
            pct >= 50 -> "Good effort. Review the missed concepts in ${weakTags.joinToString(", ").ifEmpty { chapter }}."
            else -> "Needs focused revision in ${weakTags.joinToString(", ").ifEmpty { chapter }}."
        }

        viewModelScope.launch {
            val saveRes = repository.saveTestResult(
                userId = currentUserId,
                result = TestResult(
                    userId = currentUserId,
                    title = quiz.title,
                    subject = subject,
                    chapter = chapter,
                    board = board.code,
                    classLevel = classLevel.code,
                    mode = mode,
                    totalQuestions = total.toLong(),
                    correctAnswers = correct.toLong(),
                    scorePercent = pct.toLong(),
                    durationSeconds = _quizElapsedSeconds.value.toLong(),
                    weakTopicsDetected = weakTags.toList(),
                    summaryFeedback = feedback
                )
            )
            if (saveRes.isSuccess) {
                val profile = (profileState.value as? UiState.Success)?.data
                if (profile != null) {
                    val mergedWeak = (profile.weakTopics + weakTags).distinct().take(30)
                    val minsSpent = (_quizElapsedSeconds.value / 60L).coerceAtLeast(5L)
                    repository.updateProfileFields(
                        userId = currentUserId,
                        weakTopics = mergedWeak,
                        todayStudiedMinutes = profile.todayStudiedMinutes + minsSpent
                    )
                }
                showMessage("Score saved: $correct/$total ($pct%)")
            } else {
                showMessage("Could not save quiz score.")
            }
        }
    }

    fun resetQuiz() {
        quizTimerJob?.cancel()
        _quizGenerationState.value = null
        _quizAnswers.value = emptyMap()
        _quizSubmitted.value = false
        _quizElapsedSeconds.value = 0
    }

    fun deleteTestResult(resultId: String) {
        viewModelScope.launch {
            repository.deleteTestResult(currentUserId, resultId)
                .onSuccess { showMessage("Test record deleted.") }
                .onFailure { showMessage("Failed to delete test record.") }
        }
    }

    fun generateExamPrep(
        board: EducationBoard,
        classLevel: CommerceClass,
        subject: String,
        chapter: String,
        examType: String,
        marks: Int,
        language: StudyLanguage
    ) {
        _examPrepState.value = AiStreamState.Loading
        viewModelScope.launch {
            try {
                var full = ""
                aiService.streamExamPrep(board, classLevel, subject, chapter, examType, marks, language)
                    .collect { text ->
                        full = text
                        _examPrepState.value = AiStreamState.Streaming(text)
                    }
                if (full.isNotBlank()) {
                    _examPrepState.value = AiStreamState.Success(full)
                } else {
                    _examPrepState.value = AiStreamState.Error("Empty exam prep output.")
                }
            } catch (e: TimeoutCancellationException) {
                _examPrepState.value = AiStreamState.Error("Exam prep timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Exam prep failed", e)
                _examPrepState.value = AiStreamState.Error(e.localizedMessage ?: "Failed to generate exam prep.")
            }
        }
    }

    // --- NOTES GENERATOR & NOTES CRUD ---

    fun generateNotes(
        board: EducationBoard,
        classLevel: CommerceClass,
        subject: String,
        chapter: String,
        language: StudyLanguage,
        length: NotesLength,
        difficulty: DifficultyLevel,
        customFocus: String
    ) {
        _notesGenState.value = AiStreamState.Loading
        viewModelScope.launch {
            try {
                var full = ""
                aiService.streamNotesGeneration(board, classLevel, subject, chapter, language, length, difficulty, customFocus)
                    .collect { text ->
                        full = text
                        _notesGenState.value = AiStreamState.Streaming(text)
                    }
                if (full.isNotBlank()) {
                    _notesGenState.value = AiStreamState.Success(full)
                } else {
                    _notesGenState.value = AiStreamState.Error("AI returned empty notes.")
                }
            } catch (e: TimeoutCancellationException) {
                _notesGenState.value = AiStreamState.Error("Notes generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Notes generation failed", e)
                _notesGenState.value = AiStreamState.Error(e.localizedMessage ?: "Notes generation failed.")
            }
        }
    }

    fun clearGeneratedNotesState() {
        _notesGenState.value = AiStreamState.Idle
    }

    fun saveStudyNote(
        existingId: String = "",
        title: String,
        subject: String,
        chapter: String,
        board: EducationBoard,
        classLevel: CommerceClass,
        language: StudyLanguage,
        length: NotesLength,
        difficulty: DifficultyLevel,
        contentMarkdown: String,
        sourceType: String = "AI_GENERATED",
        pinned: Boolean = false
    ) {
        viewModelScope.launch {
            repository.saveNote(
                userId = currentUserId,
                note = StudyNote(
                    id = existingId,
                    userId = currentUserId,
                    title = title,
                    subject = subject,
                    chapter = chapter,
                    board = board.code,
                    classLevel = classLevel.code,
                    language = language.code,
                    lengthMode = length.code,
                    difficulty = difficulty.code,
                    contentMarkdown = contentMarkdown,
                    sourceType = sourceType,
                    pinned = pinned
                )
            ).onSuccess {
                showMessage("Note saved to Library (available offline).")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Failed to save note.")
            }
        }
    }

    fun toggleNotePin(note: StudyNote) {
        viewModelScope.launch {
            repository.toggleNotePin(currentUserId, note.id, !note.pinned)
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(currentUserId, noteId)
                .onSuccess { showMessage("Note deleted.") }
                .onFailure { showMessage("Could not delete note.") }
        }
    }

    // --- PDF LAB ---

    fun importPdfForLab(context: Context, uri: Uri, startPageZeroIndexed: Int = 0) {
        viewModelScope.launch {
            val docId = repository.newDocumentId(currentUserId)
            val info = MediaHelper.importAndRenderPdf(context, uri, docId, startPageZeroIndexed, 6)
            if (info != null) {
                _loadedPdf.value = info
                _docAnalysisState.value = null
            } else {
                showMessage("Could not open PDF file. Check if it is password-protected or corrupted.")
            }
        }
    }

    fun loadCachedPdfPages(context: Context, doc: StudyDocument, startPageZeroIndexed: Int) {
        viewModelScope.launch {
            val info = MediaHelper.renderCachedPdfPages(
                context = context,
                localFileName = doc.localFileName,
                displayName = doc.fileName,
                startPageZeroIndexed = startPageZeroIndexed,
                maxPagesToRender = 6
            )
            if (info != null) {
                _loadedPdf.value = info
            } else {
                showMessage("Offline PDF cache not found on this device.")
            }
        }
    }

    fun analyzeLoadedPdf(
        docCategory: String,
        subject: String,
        pageRangeLabel: String,
        language: StudyLanguage
    ) {
        val pdf = _loadedPdf.value ?: return
        _docAnalysisState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val result = aiService.analyzeDocumentPages(
                    fileName = pdf.displayName,
                    docCategory = docCategory,
                    subject = subject,
                    pageRangeLabel = pageRangeLabel,
                    pages = pdf.renderedPages,
                    language = language
                )
                _docAnalysisState.value = UiState.Success(result)

                val docId = pdf.localFileName.removeSuffix(".pdf")
                repository.saveDocument(
                    userId = currentUserId,
                    doc = StudyDocument(
                        id = docId,
                        userId = currentUserId,
                        fileName = pdf.displayName,
                        docCategory = docCategory,
                        subject = subject,
                        pageCount = pdf.pageCount.toLong(),
                        summary = result.summary,
                        keyConcepts = result.keyConcepts,
                        localFileName = pdf.localFileName
                    )
                ).onSuccess {
                    showMessage("Document analyzed and saved to PDF Lab.")
                }
            } catch (e: TimeoutCancellationException) {
                _docAnalysisState.value = UiState.Error("Document analysis timed out. Try fewer pages.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Document analysis failed", e)
                _docAnalysisState.value = UiState.Error(e.localizedMessage ?: "Document analysis failed.")
            }
        }
    }

    fun clearLoadedPdf() {
        _loadedPdf.value = null
        _docAnalysisState.value = null
    }

    fun deleteDocument(context: Context, doc: StudyDocument) {
        viewModelScope.launch {
            MediaHelper.deleteCachedPdf(context, doc.localFileName)
            repository.deleteDocument(currentUserId, doc.id)
                .onSuccess { showMessage("Document removed.") }
                .onFailure { showMessage("Failed to remove document.") }
        }
    }

    // --- STUDY PLANNER ---

    fun generateStudyPlan(
        board: EducationBoard,
        classLevel: CommerceClass,
        examDateText: String,
        dailyHours: Float,
        subjects: List<String>,
        completedChapters: String,
        pendingChapters: String,
        weakTopics: List<String>
    ) {
        _plannerLoading.value = true
        _plannerError.value = null
        viewModelScope.launch {
            try {
                val plan = aiService.generateStudyPlan(
                    board = board,
                    classLevel = classLevel,
                    examDateText = examDateText,
                    dailyHours = dailyHours,
                    subjects = subjects.ifEmpty { CommerceCurriculum.defaultSelectedSubjectNames },
                    completedChapters = completedChapters,
                    pendingChapters = pendingChapters,
                    weakTopics = weakTopics
                )
                _plannerTip.value = plan.strategyTip
                val tasksToSave = plan.tasks.map { item ->
                    StudyTask(
                        userId = currentUserId,
                        title = item.title,
                        subject = item.subject,
                        chapter = item.chapter,
                        scheduledDate = item.scheduledDate,
                        estimatedMinutes = item.estimatedMinutes.toLong(),
                        priority = item.priority,
                        completed = false
                    )
                }
                repository.addStudyTasks(currentUserId, tasksToSave)
                    .onSuccess { showMessage("Added ${tasksToSave.size} tasks to your Study Planner.") }
                    .onFailure { _plannerError.value = "Generated plan but failed to save tasks." }
            } catch (e: TimeoutCancellationException) {
                _plannerError.value = "Study plan generation timed out. Please retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study plan failed", e)
                _plannerError.value = e.localizedMessage ?: "Failed to generate study plan."
            } finally {
                _plannerLoading.value = false
            }
        }
    }

    fun addManualStudyTask(
        title: String,
        subject: String,
        chapter: String,
        scheduledDate: String,
        estimatedMinutes: Long,
        priority: String
    ) {
        viewModelScope.launch {
            repository.addStudyTasks(
                currentUserId,
                listOf(
                    StudyTask(
                        userId = currentUserId,
                        title = title,
                        subject = subject,
                        chapter = chapter,
                        scheduledDate = scheduledDate,
                        estimatedMinutes = estimatedMinutes,
                        priority = priority,
                        completed = false
                    )
                )
            ).onSuccess { showMessage("Task added to Study Planner.") }
        }
    }

    fun toggleTaskCompleted(task: StudyTask) {
        val nextCompleted = !task.completed
        viewModelScope.launch {
            repository.toggleStudyTask(currentUserId, task.id, nextCompleted)
                .onSuccess {
                    val profile = (profileState.value as? UiState.Success)?.data
                    if (profile != null && nextCompleted) {
                        repository.updateProfileFields(
                            userId = currentUserId,
                            todayStudiedMinutes = profile.todayStudiedMinutes + task.estimatedMinutes
                        )
                    }
                }
        }
    }

    fun deleteStudyTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteStudyTask(currentUserId, taskId)
        }
    }

    // --- PROFILE & DATA MANAGEMENT ---

    fun updateAcademicProfile(
        displayName: String? = null,
        board: String? = null,
        classLevel: String? = null,
        preferredLanguage: String? = null,
        themeMode: String? = null,
        responseDepth: String? = null,
        selectedSubjects: List<String>? = null,
        weakTopics: List<String>? = null,
        dailyGoalMinutes: Long? = null
    ) {
        viewModelScope.launch {
            repository.updateProfileFields(
                userId = currentUserId,
                displayName = displayName,
                board = board,
                classLevel = classLevel,
                preferredLanguage = preferredLanguage,
                themeMode = themeMode,
                responseDepth = responseDepth,
                selectedSubjects = selectedSubjects,
                weakTopics = weakTopics,
                dailyGoalMinutes = dailyGoalMinutes
            ).onSuccess {
                preferredLanguage?.let { code ->
                    _tutorLanguage.value = StudyLanguage.fromCode(code)
                }
                showMessage("Preferences updated.")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Failed to update preferences.")
            }
        }
    }

    fun clearConversationHistory() {
        viewModelScope.launch {
            repository.clearAllChatHistory(currentUserId)
                .onSuccess {
                    _activeSessionId.value = null
                    _tutorStreamState.value = AiStreamState.Idle
                    showMessage("Conversation history cleared.")
                }
                .onFailure {
                    showMessage("Failed to clear conversation history.")
                }
        }
    }

    fun exportAllStudyData(context: Context) {
        val profile = (profileState.value as? UiState.Success)?.data
        val notes = (notesState.value as? UiState.Success)?.data.orEmpty()
        val results = (testResultsState.value as? UiState.Success)?.data.orEmpty()
        val tasks = (studyTasksState.value as? UiState.Success)?.data.orEmpty()
        val markdown = repository.buildExportMarkdown(profile, notes, results, tasks)
        MediaHelper.shareText(context, "Commerce AI Study Data", markdown)
    }

    override fun onCleared() {
        super.onCleared()
        quizTimerJob?.cancel()
    }
}
