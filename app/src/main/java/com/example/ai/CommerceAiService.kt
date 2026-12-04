package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.ChatMessage
import com.example.domain.CommerceClass
import com.example.domain.DifficultyLevel
import com.example.domain.DocumentAnalysisResult
import com.example.domain.EducationBoard
import com.example.domain.GeneratedQuiz
import com.example.domain.GeneratedStudyPlan
import com.example.domain.NotesLength
import com.example.domain.QuizQuestion
import com.example.domain.ResponseDepth
import com.example.domain.StudyLanguage
import com.example.domain.StudyPlanItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "CommerceAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class CommerceAiService {

    private fun buildSystemInstruction(): Content = content {
        text(
            """
            You are COMMERCE AI, an authoritative, crystal-clear, empathetic Commerce educator for Class 11 and Class 12 students across Maharashtra State Board (HSC), CBSE, ICSE/ISC, and other Indian boards.
            Core Domains: Accountancy & Bookkeeping (Journal, Ledger, Trial Balance, Final Accounts, Partnership, Company Accounts, Ratios, Cash Flow), Economics (Micro, Macro, Demand & Supply, National Income, Money & Banking, Public Finance, Indian Economy), Organisation of Commerce & Management (OCM), Mathematics & Statistics (Commercial/Financial Math, Matrices, Calculus, LPP, Probability, Index Numbers), Business Communication, IT, English, and Hindi.
            Academic Honesty & Grounding Rules:
            1. Never fabricate textbook facts, syllabus claims, board circulars, or pretend an uncertain figure is verified. If an image/PDF is unclear or ambiguous, state what is readable and what needs clarification.
            2. For Numerical / Accounting Problems: Always structure as:
               - **Given Information**
               - **Formula / Accounting Principle**
               - **Step-by-Step Working & Calculations** (explain why each Debit/Credit or step is performed)
               - **Verification Check** (cross-verify totals / Trial Balance / Cash Flow reconciliation whenever possible)
               - **Final Answer**
            3. For Theory / Marks-Based Questions: Match answer length and depth strictly to the requested marks (1, 2, 3, 4, 6, or 8 marks) with clean headings and exam-ready bullet points.
            4. For Multilingual Requests (English, Hindi, Marathi): Explain fluently in the requested output language while preserving standard Commerce technical terms in English (e.g., Debit, Credit, Goodwill, Depreciation, Trial Balance, GDP, Repo Rate, Marginal Utility) in brackets or alongside so students score full marks in exams.
            5. For Document / PDF Intelligence: Clearly separate **From Uploaded Document** vs **Additional Conceptual Explanation**.
            """.trimIndent()
        )
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = buildSystemInstruction(),
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTextModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Descriptive quiz title"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(description = "Clear Commerce MCQ question"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 answer choices"
                        ),
                        "correctIndex" to Schema.integer(description = "0-based index (0..3) of the correct option"),
                        "explanation" to Schema.string(description = "Step-by-step explanation of why the correct option is right"),
                        "topicTag" to Schema.string(description = "Specific sub-topic name for weak-topic tracking")
                    )
                ),
                description = "List of multiple-choice questions"
            )
        )
    )

    private fun createQuizModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = buildSystemInstruction(),
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryQuizModel by lazy { createQuizModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackQuizModel by lazy { createQuizModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val studyPlanSchema = Schema.obj(
        properties = mapOf(
            "strategyTip" to Schema.string(description = "Actionable overall exam preparation advice"),
            "tasks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Actionable study task title"),
                        "subject" to Schema.string(description = "Subject name"),
                        "chapter" to Schema.string(description = "Chapter or topic focus"),
                        "scheduledDate" to Schema.string(description = "Target date label like Day 1 (Dec 03) or YYYY-MM-DD"),
                        "estimatedMinutes" to Schema.integer(description = "Realistic study duration in minutes (15 to 180)"),
                        "priority" to Schema.enumeration(
                            values = listOf("HIGH", "MEDIUM", "LOW"),
                            description = "Task priority"
                        )
                    )
                )
            )
        )
    )

    private fun createPlanModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = buildSystemInstruction(),
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = studyPlanSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryPlanModel by lazy { createPlanModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackPlanModel by lazy { createPlanModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val documentSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Clear summary strictly based on the visible document pages, clearly noting any page range analyzed"),
            "keyConcepts" to Schema.array(
                items = Schema.string(),
                description = "Important concepts, formulas, or headings extracted from the document"
            ),
            "importantDefinitions" to Schema.array(
                items = Schema.string(),
                description = "Key definitions or accounting rules found in the document"
            ),
            "practiceQuestions" to Schema.array(
                items = Schema.string(),
                description = "Practice questions derived directly from the document content"
            )
        )
    )

    private fun createDocumentModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = buildSystemInstruction(),
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = documentSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryDocModel by lazy { createDocumentModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackDocModel by lazy { createDocumentModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    internal fun isTransientServerErrorMessage(rawMessage: String?): Boolean {
        val message = rawMessage.orEmpty().lowercase()
        if ("app check" in message ||
            "appcheck" in message ||
            "attestation" in message ||
            NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)
        ) {
            return false
        }
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
            TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
    }

    internal fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            return isTransientServerErrorMessage(e.message)
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryTextModel,
        fallback: GenerativeModel = fallbackTextModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Primary model failed with non-transient error: ${e.message}", e)
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamTutorOrSolver(
        userPrompt: String,
        history: List<ChatMessage>,
        images: List<Bitmap>,
        board: EducationBoard,
        classLevel: CommerceClass,
        subject: String,
        language: StudyLanguage,
        depth: ResponseDepth,
        isQuestionSolver: Boolean,
        solverStyle: String, // "AUTO", "NUMERICAL", "THEORY"
        marksWeight: Int,
        documentContextTitle: String? = null,
        documentSummaryContext: String? = null
    ): Flow<String> = flow {
        val promptHeader = buildString {
            appendLine("Student Context: ${board.label} | ${classLevel.label} | Subject: $subject")
            appendLine("Preferred Output Language: ${language.label} (${language.nativeLabel}) — preserve technical accounting/economics terms in English.")
            appendLine("Explanation Style: ${depth.label} (${depth.description})")
            if (isQuestionSolver) {
                appendLine("Mode: INTELLIGENT QUESTION SOLVER ($solverStyle).")
                if (solverStyle == "NUMERICAL" || solverStyle == "AUTO") {
                    appendLine("If numerical/accounting: show Given Information, Formula/Principle, Step-by-Step Working (explaining why each step is performed), Calculation Verification, and Final Answer.")
                }
                if (solverStyle == "THEORY" || solverStyle == "AUTO") {
                    appendLine("If theoretical: calibrate length strictly for $marksWeight marks using structured headings and crisp points.")
                }
            }
            if (!documentContextTitle.isNullOrBlank()) {
                appendLine("Document Context: '$documentContextTitle'")
                if (!documentSummaryContext.isNullOrBlank()) {
                    appendLine("Extracted Document Summary: $documentSummaryContext")
                }
                appendLine("CRITICAL: Explicitly separate 'From Uploaded Document' vs 'Additional Explanation'.")
            }
            appendLine()
            append("Student Request: $userPrompt")
        }

        val chatHistory = history.takeLast(8).map { msg ->
            content(role = if (msg.role == "USER") "user" else "model") {
                text(msg.text)
            }
        }

        val userContent = content("user") {
            images.take(6).forEach { bmp -> image(bmp) }
            text(promptHeader)
        }

        val fullText = runWithFallback { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (fullText.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }
    }

    fun streamNotesGeneration(
        board: EducationBoard,
        classLevel: CommerceClass,
        subject: String,
        chapter: String,
        language: StudyLanguage,
        length: NotesLength,
        difficulty: DifficultyLevel,
        customFocus: String
    ): Flow<String> = flow {
        val prompt = buildString {
            appendLine("Generate high-clarity, exam-ready Commerce study notes.")
            appendLine("Board: ${board.label} | Class: ${classLevel.label}")
            appendLine("Subject: $subject | Chapter: $chapter")
            appendLine("Language: ${language.label} (${language.nativeLabel}) — preserve technical Commerce terminology in English.")
            appendLine("Length Mode: ${length.label} | Difficulty: ${difficulty.label}")
            if (customFocus.isNotBlank()) {
                appendLine("Specific Focus / Topic: $customFocus")
            }
            appendLine()
            appendLine("Required Markdown Sections:")
            appendLine("1. ## Chapter Overview & Summary")
            appendLine("2. ## Key Definitions & Concepts")
            appendLine("3. ## Formulas / Accounting Rules / Formats (if applicable)")
            appendLine("4. ## Worked Example or Case Illustration")
            appendLine("5. ## Rapid Exam Revision Points")
            if (board == EducationBoard.HSC) {
                appendLine("Prioritize Maharashtra State Board (HSC) syllabus structure and textbook terminology.")
            }
        }

        val fullText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (fullText.isBlank()) {
            throw IllegalStateException("AI returned empty notes. Please try again.")
        }
    }

    fun streamExamPrep(
        board: EducationBoard,
        classLevel: CommerceClass,
        subject: String,
        chapter: String,
        examType: String,
        marks: Int,
        language: StudyLanguage
    ): Flow<String> = flow {
        val prompt = buildString {
            appendLine("Generate exam preparation material for a Commerce student.")
            appendLine("Board: ${board.label} | Class: ${classLevel.label}")
            appendLine("Subject: $subject | Chapter: $chapter")
            appendLine("Exam Preparation Type: $examType")
            appendLine("Answer Writing Mode: $marks Mark(s) per answer")
            appendLine("Language: ${language.label} (${language.nativeLabel})")
            if (board == EducationBoard.HSC) {
                appendLine("Prioritize Maharashtra HSC textbook syllabus & question-paper pattern (e.g., Q1 Objectives, Q2-Q6 Short/Long/Practical problems).")
            }
            appendLine("Important: Do NOT claim these are guaranteed or leaked exam questions. Label clearly as 'Practice Material'.")
            appendLine("Calibrate every answer strictly to $marks marks: concise definitions for 1-2 marks, structured headings & 4-6 points for 3-4 marks, comprehensive analysis/ledger format for 6-8 marks.")
        }

        val fullText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (fullText.isBlank()) {
            throw IllegalStateException("AI returned empty exam prep content.")
        }
    }

    suspend fun generateStructuredQuiz(
        board: EducationBoard,
        classLevel: CommerceClass,
        subject: String,
        chapter: String,
        mode: String,
        questionCount: Int,
        language: StudyLanguage
    ): GeneratedQuiz {
        val prompt = buildString {
            appendLine("Create a Commerce MCQ practice test.")
            appendLine("Board: ${board.label} | Class: ${classLevel.label}")
            appendLine("Subject: $subject | Chapter: $chapter | Mode: $mode")
            appendLine("Number of Questions: $questionCount")
            appendLine("Language: ${language.label} (keep Commerce technical terms in English).")
            appendLine("Each question MUST have exactly 4 distinct options, a valid correctIndex (0..3), a clear explanation, and a concise topicTag.")
            appendLine("Verify every numerical calculation before finalizing options.")
        }

        val jsonString = runWithFallback(primaryQuizModel, fallbackQuizModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) throw IllegalStateException("Empty quiz JSON from AI.")

        val root = JSONObject(jsonString)
        val title = root.optString("title", "$subject — $chapter Quiz")
        val arr = root.getJSONArray("questions")
        val parsed = (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.getJSONObject(idx)
            val optsArr = obj.getJSONArray("options")
            val opts = (0 until optsArr.length()).map { optsArr.getString(it) }
            if (opts.size < 2) return@mapNotNull null
            val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex)
            QuizQuestion(
                question = obj.getString("question"),
                options = opts,
                correctIndex = correctIdx,
                explanation = obj.optString("explanation", ""),
                topicTag = obj.optString("topicTag", chapter)
            )
        }
        if (parsed.isEmpty()) throw IllegalStateException("No valid questions generated.")
        return GeneratedQuiz(title = title, questions = parsed)
    }

    suspend fun generateStudyPlan(
        board: EducationBoard,
        classLevel: CommerceClass,
        examDateText: String,
        dailyHours: Float,
        subjects: List<String>,
        completedChapters: String,
        pendingChapters: String,
        weakTopics: List<String>
    ): GeneratedStudyPlan {
        val prompt = buildString {
            appendLine("Generate a realistic, actionable Commerce study schedule (6 to 10 concrete tasks).")
            appendLine("Board: ${board.label} | Class: ${classLevel.label}")
            appendLine("Target Exam Date(s): $examDateText")
            appendLine("Available Daily Study Hours: $dailyHours hrs/day")
            appendLine("Subjects: ${subjects.joinToString(", ")}")
            if (completedChapters.isNotBlank()) appendLine("Completed Chapters: $completedChapters")
            if (pendingChapters.isNotBlank()) appendLine("Pending Chapters: $pendingChapters")
            if (weakTopics.isNotEmpty()) appendLine("Weak Topics needing priority: ${weakTopics.joinToString(", ")}")
            appendLine("Balance numerical practice (Accountancy, Maths/Stats) with theory revision (Economics, OCM).")
        }

        val jsonString = runWithFallback(primaryPlanModel, fallbackPlanModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) throw IllegalStateException("Empty study plan JSON from AI.")

        val root = JSONObject(jsonString)
        val strategyTip = root.optString("strategyTip", "Focus on high-weightage chapters first.")
        val arr = root.getJSONArray("tasks")
        val tasks = (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            StudyPlanItem(
                title = obj.optString("title", "Study Session"),
                subject = obj.optString("subject", subjects.firstOrNull() ?: "Commerce"),
                chapter = obj.optString("chapter", "Revision"),
                scheduledDate = obj.optString("scheduledDate", "Day ${i + 1}"),
                estimatedMinutes = obj.optInt("estimatedMinutes", 45).coerceIn(10, 240),
                priority = obj.optString("priority", "MEDIUM").uppercase().let {
                    if (it in listOf("HIGH", "MEDIUM", "LOW")) it else "MEDIUM"
                }
            )
        }
        return GeneratedStudyPlan(strategyTip = strategyTip, tasks = tasks)
    }

    suspend fun analyzeDocumentPages(
        fileName: String,
        docCategory: String,
        subject: String,
        pageRangeLabel: String,
        pages: List<Bitmap>,
        language: StudyLanguage
    ): DocumentAnalysisResult {
        val prompt = content("user") {
            pages.take(6).forEach { bmp -> image(bmp) }
            text(
                """
                Analyze the uploaded PDF document pages ($pageRangeLabel) of '$fileName' (Category: $docCategory, Subject: $subject).
                Output Language: ${language.label} (keep technical Commerce terms in English).
                Strictly base the summary, keyConcepts, importantDefinitions, and practiceQuestions on what is actually visible in these pages.
                If a page is blurry or incomplete, note that honestly rather than guessing.
                """.trimIndent()
            )
        }

        val jsonString = runWithFallback(primaryDocModel, fallbackDocModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) throw IllegalStateException("Empty document analysis JSON.")

        val root = JSONObject(jsonString)
        val summary = root.optString("summary", "Document analyzed.")
        fun readArray(key: String): List<String> {
            val arr = root.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }
        return DocumentAnalysisResult(
            summary = summary,
            keyConcepts = readArray("keyConcepts"),
            importantDefinitions = readArray("importantDefinitions"),
            practiceQuestions = readArray("practiceQuestions")
        )
    }
}
