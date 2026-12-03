package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.domain.ChatMessage
import com.example.domain.ChatSession
import com.example.domain.CommerceClass
import com.example.domain.CommerceCurriculum
import com.example.domain.EducationBoard
import com.example.domain.ResponseDepth
import com.example.domain.StudentProfile
import com.example.domain.StudyDocument
import com.example.domain.StudyLanguage
import com.example.domain.StudyNote
import com.example.domain.StudyTask
import com.example.domain.TestResult
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CommerceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.wrapSnapshotErrors(op: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- STUDENT PROFILE ---

    fun observeProfile(userId: String): Flow<StudentProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(StudentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .wrapSnapshotErrors(OperationType.GET, docRef.path, uid)
        )
    }

    suspend fun ensureProfileExists(userId: String, googleDisplayName: String?): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile init" }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = googleDisplayName?.trim()?.takeIf { it.isNotBlank() }?.take(80)
                    ?: "Commerce Student"
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "board" to EducationBoard.HSC.code,
                    "classLevel" to CommerceClass.CLASS_12.code,
                    "preferredLanguage" to StudyLanguage.ENGLISH.code,
                    "themeMode" to "DARK",
                    "responseDepth" to ResponseDepth.STEP_BY_STEP.code,
                    "selectedSubjects" to CommerceCurriculum.defaultSelectedSubjectNames,
                    "weakTopics" to emptyList<String>(),
                    "dailyGoalMinutes" to 90L,
                    "todayStudiedMinutes" to 0L,
                    "streakDays" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(
        userId: String,
        displayName: String? = null,
        board: String? = null,
        classLevel: String? = null,
        preferredLanguage: String? = null,
        themeMode: String? = null,
        responseDepth: String? = null,
        selectedSubjects: List<String>? = null,
        weakTopics: List<String>? = null,
        dailyGoalMinutes: Long? = null,
        todayStudiedMinutes: Long? = null,
        streakDays: Long? = null
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile update" }
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.let { updates["displayName"] = it.trim().take(80).ifEmpty { "Commerce Student" } }
            board?.let { updates["board"] = it }
            classLevel?.let { updates["classLevel"] = it }
            preferredLanguage?.let { updates["preferredLanguage"] = it }
            themeMode?.let { updates["themeMode"] = it }
            responseDepth?.let { updates["responseDepth"] = it }
            selectedSubjects?.let { list ->
                updates["selectedSubjects"] = list.take(12).map { it.take(80) }
            }
            weakTopics?.let { list ->
                updates["weakTopics"] = list.distinct().take(30).map { it.take(120) }
            }
            dailyGoalMinutes?.let { updates["dailyGoalMinutes"] = it.coerceIn(10L, 480L) }
            todayStudiedMinutes?.let { updates["todayStudiedMinutes"] = it.coerceIn(0L, 1440L) }
            streakDays?.let { updates["streakDays"] = it.coerceIn(0L, 3650L) }

            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- STUDY NOTES ---

    fun observeNotes(userId: String): Flow<List<StudyNote>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(uid).collection("notes")
        emitAll(
            colRef.orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(StudyNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapSnapshotErrors(OperationType.LIST, colRef.path, uid)
        )
    }

    suspend fun saveNote(userId: String, note: StudyNote): Result<String> {
        var path = "users/$userId/notes"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val colRef = db.collection("users").document(uid).collection("notes")
            val docRef = if (note.id.isNotBlank()) colRef.document(note.id) else colRef.document()
            path = docRef.path
            val safeTitle = note.title.trim().ifEmpty { "Commerce Study Note" }.take(160)
            val safeSubject = note.subject.trim().ifEmpty { "Accountancy & Bookkeeping" }.take(80)
            val safeChapter = note.chapter.trim().ifEmpty { "General" }.take(120)
            val safeContent = note.contentMarkdown.trim().ifEmpty { "-" }.take(30000)

            if (note.id.isBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "subject" to safeSubject,
                    "chapter" to safeChapter,
                    "board" to note.board.ifBlank { EducationBoard.HSC.code }.take(40),
                    "classLevel" to note.classLevel.ifBlank { CommerceClass.CLASS_12.code }.take(30),
                    "language" to note.language.ifBlank { StudyLanguage.ENGLISH.code }.take(30),
                    "lengthMode" to note.lengthMode,
                    "difficulty" to note.difficulty,
                    "contentMarkdown" to safeContent,
                    "sourceType" to note.sourceType,
                    "pinned" to note.pinned,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "subject" to safeSubject,
                        "chapter" to safeChapter,
                        "board" to note.board.ifBlank { EducationBoard.HSC.code }.take(40),
                        "classLevel" to note.classLevel.ifBlank { CommerceClass.CLASS_12.code }.take(30),
                        "language" to note.language.ifBlank { StudyLanguage.ENGLISH.code }.take(30),
                        "lengthMode" to note.lengthMode,
                        "difficulty" to note.difficulty,
                        "contentMarkdown" to safeContent,
                        "sourceType" to note.sourceType,
                        "pinned" to note.pinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleNotePin(userId: String, noteId: String, pinned: Boolean): Result<Unit> {
        val path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("notes").document(noteId)
                .update(mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(userId: String, noteId: String): Result<Unit> {
        val path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("notes").document(noteId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TEST RESULTS ---

    fun observeTestResults(userId: String): Flow<List<TestResult>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(uid).collection("testResults")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(TestResult::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapSnapshotErrors(OperationType.LIST, colRef.path, uid)
        )
    }

    suspend fun saveTestResult(userId: String, result: TestResult): Result<Unit> {
        var path = "users/$userId/testResults"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("testResults").document()
            path = docRef.path
            val totalQ = result.totalQuestions.coerceIn(1L, 100L)
            val correctQ = result.correctAnswers.coerceIn(0L, totalQ)
            val pct = ((correctQ * 100L) / totalQ).coerceIn(0L, 100L)
            val payload = mapOf(
                "userId" to uid,
                "title" to result.title.trim().ifEmpty { "Practice Quiz" }.take(160),
                "subject" to result.subject.trim().ifEmpty { "Commerce" }.take(80),
                "chapter" to result.chapter.trim().ifEmpty { "Mixed" }.take(120),
                "board" to result.board.ifBlank { EducationBoard.HSC.code }.take(40),
                "classLevel" to result.classLevel.ifBlank { CommerceClass.CLASS_12.code }.take(30),
                "mode" to result.mode,
                "totalQuestions" to totalQ,
                "correctAnswers" to correctQ,
                "scorePercent" to pct,
                "durationSeconds" to result.durationSeconds.coerceIn(0L, 14400L),
                "weakTopicsDetected" to result.weakTopicsDetected.distinct().take(20).map { it.take(120) },
                "summaryFeedback" to result.summaryFeedback.take(2000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTestResult(userId: String, resultId: String): Result<Unit> {
        val path = "users/$userId/testResults/$resultId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("testResults").document(resultId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- STUDY PLANNER TASKS ---

    fun observeStudyTasks(userId: String): Flow<List<StudyTask>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(uid).collection("studyTasks")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(StudyTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapSnapshotErrors(OperationType.LIST, colRef.path, uid)
        )
    }

    suspend fun addStudyTasks(userId: String, tasks: List<StudyTask>): Result<Unit> {
        val path = "users/$userId/studyTasks"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val batch = db.batch()
            val colRef = db.collection("users").document(uid).collection("studyTasks")
            tasks.forEach { task ->
                val docRef = colRef.document()
                val payload = mapOf(
                    "userId" to uid,
                    "title" to task.title.trim().ifEmpty { "Study Session" }.take(160),
                    "subject" to task.subject.trim().ifEmpty { "Commerce" }.take(80),
                    "chapter" to task.chapter.trim().ifEmpty { "General" }.take(120),
                    "scheduledDate" to task.scheduledDate.trim().ifEmpty { "Today" }.take(30),
                    "estimatedMinutes" to task.estimatedMinutes.coerceIn(5L, 480L),
                    "priority" to task.priority,
                    "completed" to task.completed,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStudyTask(userId: String, taskId: String, completed: Boolean): Result<Unit> {
        val path = "users/$userId/studyTasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("studyTasks").document(taskId)
                .update(mapOf("completed" to completed, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudyTask(userId: String, taskId: String): Result<Unit> {
        val path = "users/$userId/studyTasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("studyTasks").document(taskId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- PDF DOCUMENTS ---

    fun observeDocuments(userId: String): Flow<List<StudyDocument>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(uid).collection("documents")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(StudyDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapSnapshotErrors(OperationType.LIST, colRef.path, uid)
        )
    }

    fun newDocumentId(userId: String): String =
        db.collection("users").document(userId).collection("documents").document().id

    suspend fun saveDocument(userId: String, doc: StudyDocument): Result<Unit> {
        val docId = doc.id.ifBlank { newDocumentId(userId) }
        val path = "users/$userId/documents/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val payload = mapOf(
                "userId" to uid,
                "fileName" to doc.fileName.trim().ifEmpty { "Study Document.pdf" }.take(160),
                "docCategory" to doc.docCategory,
                "subject" to doc.subject.trim().ifEmpty { "Accountancy & Bookkeeping" }.take(80),
                "pageCount" to doc.pageCount.coerceIn(0L, 5000L),
                "summary" to doc.summary.take(15000),
                "keyConcepts" to doc.keyConcepts.take(25).map { it.take(160) },
                "localFileName" to doc.localFileName.take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("documents").document(docId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(userId: String, docId: String): Result<Unit> {
        val path = "users/$userId/documents/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("documents").document(docId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CHAT SESSIONS & MESSAGES ---

    fun observeChatSessions(userId: String): Flow<List<ChatSession>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(uid).collection("chatSessions")
        emitAll(
            colRef.orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap -> snap.toObjects(ChatSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapSnapshotErrors(OperationType.LIST, colRef.path, uid)
        )
    }

    fun observeChatMessages(userId: String, sessionId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val colRef = db.collection("users").document(uid)
            .collection("chatSessions").document(sessionId)
            .collection("messages")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapSnapshotErrors(OperationType.LIST, colRef.path, uid)
        )
    }

    suspend fun createChatSession(
        userId: String,
        title: String,
        subject: String,
        mode: String,
        preview: String
    ): Result<String> {
        var path = "users/$userId/chatSessions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("chatSessions").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifEmpty { "Commerce AI Session" }.take(160),
                "subject" to subject.trim().ifEmpty { "Accountancy & Bookkeeping" }.take(80),
                "mode" to mode,
                "lastMessagePreview" to preview.take(400),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendChatMessage(
        userId: String,
        sessionId: String,
        role: String,
        text: String,
        hasAttachment: Boolean = false,
        attachmentLabel: String = ""
    ): Result<Unit> {
        val path = "users/$userId/chatSessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val sessionRef = db.collection("users").document(uid).collection("chatSessions").document(sessionId)
            val msgRef = sessionRef.collection("messages").document()
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "userId" to uid,
                    "role" to role,
                    "text" to text.trim().ifEmpty { "-" }.take(30000),
                    "hasAttachment" to hasAttachment,
                    "attachmentLabel" to attachmentLabel.take(160),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                sessionRef,
                mapOf(
                    "lastMessagePreview" to text.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllChatHistory(userId: String): Result<Unit> {
        val path = "users/$userId/chatSessions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val sessions = db.collection("users").document(uid).collection("chatSessions").get().await()
            for (sessionDoc in sessions.documents) {
                val msgs = sessionDoc.reference.collection("messages").get().await()
                val batch = db.batch()
                msgs.documents.forEach { batch.delete(it.reference) }
                batch.delete(sessionDoc.reference)
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun buildExportMarkdown(
        profile: StudentProfile?,
        notes: List<StudyNote>,
        results: List<TestResult>,
        tasks: List<StudyTask>
    ): String = buildString {
        appendLine("# Commerce AI — Student Study Export")
        appendLine()
        if (profile != null) {
            appendLine("## Student Profile")
            appendLine("- Name: ${profile.displayName}")
            appendLine("- Board: ${profile.board} | Class: ${profile.classLevel}")
            appendLine("- Preferred Language: ${profile.preferredLanguage}")
            appendLine("- Subjects: ${profile.selectedSubjects.joinToString(", ")}")
            appendLine("- Weak Topics: ${profile.weakTopics.joinToString(", ").ifEmpty { "None recorded" }}")
            appendLine("- Daily Study Goal: ${profile.dailyGoalMinutes} mins (Today: ${profile.todayStudiedMinutes} mins, Streak: ${profile.streakDays} days)")
            appendLine()
        }
        appendLine("## Saved Notes (${notes.size})")
        notes.forEach { note ->
            appendLine("### ${note.title} [${note.subject} — ${note.chapter}]")
            appendLine("Language: ${note.language} | Difficulty: ${note.difficulty}")
            appendLine(note.contentMarkdown)
            appendLine()
        }
        appendLine("## Practice & Mock Test History (${results.size})")
        results.forEach { res ->
            appendLine("- ${res.title} (${res.subject}): ${res.correctAnswers}/${res.totalQuestions} (${res.scorePercent}%)")
            if (res.weakTopicsDetected.isNotEmpty()) {
                appendLine("  Weak topics: ${res.weakTopicsDetected.joinToString(", ")}")
            }
        }
        appendLine()
        appendLine("## Study Planner Tasks (${tasks.size})")
        tasks.forEach { t ->
            val mark = if (t.completed) "[x]" else "[ ]"
            appendLine("- $mark ${t.title} (${t.subject} • ${t.scheduledDate} • ${t.estimatedMinutes}m)")
        }
    }

    fun sortNotesLocally(notes: List<StudyNote>): List<StudyNote> =
        notes.sortedWith(
            compareByDescending<StudyNote> { it.pinned }
                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        )
}
