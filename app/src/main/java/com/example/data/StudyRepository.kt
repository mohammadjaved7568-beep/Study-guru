package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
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

class StudyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun unwrapFirestoreError(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- Profile ---

    fun observeProfile(userId: String): Flow<StudentProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Mismatched userId" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        StudentProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapFirestoreError(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun ensureDefaultProfile(displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Student" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "studentClass" to "Class 10",
                    "board" to "CBSE",
                    "preferredLanguage" to StudyLanguage.English.name,
                    "explanationLength" to ExplanationLength.Medium.name,
                    "darkMode" to false,
                    "ttsEnabled" to true,
                    "dailyGoalMinutes" to 90L,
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

    suspend fun updateProfile(
        displayName: String,
        studentClass: String,
        board: String,
        preferredLanguage: StudyLanguage,
        explanationLength: ExplanationLength,
        darkMode: Boolean,
        ttsEnabled: Boolean,
        dailyGoalMinutes: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().ifBlank { "Student" }.take(80)
            val cleanClass = studentClass.trim().ifBlank { "Class 10" }.take(40)
            val cleanBoard = board.trim().ifBlank { "CBSE" }.take(40)
            val clampedGoal = dailyGoalMinutes.coerceIn(10, 600).toLong()
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "studentClass" to cleanClass,
                    "board" to cleanBoard,
                    "preferredLanguage" to preferredLanguage.name,
                    "explanationLength" to explanationLength.name,
                    "darkMode" to darkMode,
                    "ttsEnabled" to ttsEnabled,
                    "dailyGoalMinutes" to clampedGoal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Subjects ---

    fun observeSubjects(userId: String): Flow<List<Subject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Mismatched userId" }
        val path = "users/$uid/subjects"
        emitAll(
            db.collection("users").document(uid).collection("subjects")
                .orderBy("name", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Subject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapFirestoreError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun seedStarterSubjectsIfEmpty(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/subjects"
        return try {
            val col = db.collection("users").document(uid).collection("subjects")
            val existing = col.limit(1).get().await()
            if (existing.isEmpty) {
                val starters = listOf(
                    Triple("Mathematics", "#1D3557", "math") to 14L,
                    Triple("Science", "#1E7E74", "science") to 16L,
                    Triple("English", "#B45309", "language") to 12L,
                    Triple("Social Studies", "#6D28D9", "history") to 12L
                )
                val batch = db.batch()
                starters.forEach { (meta, chapters) ->
                    val doc = col.document()
                    batch.set(
                        doc,
                        mapOf(
                            "userId" to uid,
                            "name" to meta.first,
                            "colorHex" to meta.second,
                            "iconKey" to meta.third,
                            "totalChapters" to chapters,
                            "completedChapters" to 0L,
                            "targetGrade" to "A+",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addSubject(
        name: String,
        colorHex: String,
        iconKey: String,
        totalChapters: Int,
        targetGrade: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/subjects"
        return try {
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Subject name cannot be empty" }
            val docRef = db.collection("users").document(uid).collection("subjects").document()
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "name" to cleanName,
                "colorHex" to colorHex.ifBlank { "#1D3557" }.take(16),
                "iconKey" to iconKey.ifBlank { "book" }.take(30),
                "totalChapters" to totalChapters.coerceIn(1, 100).toLong(),
                "completedChapters" to 0L,
                "targetGrade" to targetGrade?.trim()?.takeIf { it.isNotEmpty() }?.take(20),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubjectProgress(subject: Subject, completedChapters: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/subjects/${subject.id}"
        return try {
            require(subject.id.isNotBlank()) { "Subject ID cannot be blank" }
            val clamped = completedChapters.coerceIn(0, subject.totalChapters.toInt().coerceIn(1, 100)).toLong()
            db.collection("users").document(uid).collection("subjects").document(subject.id)
                .update(
                    mapOf(
                        "completedChapters" to clamped,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubject(subjectId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/subjects/$subjectId"
        return try {
            require(subjectId.isNotBlank())
            db.collection("users").document(uid).collection("subjects").document(subjectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Study Materials ---

    fun observeMaterials(userId: String): Flow<List<StudyMaterial>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Mismatched userId" }
        val path = "users/$uid/materials"
        emitAll(
            db.collection("users").document(uid).collection("materials")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyMaterial::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapFirestoreError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveMaterial(material: StudyMaterial): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/materials"
        return try {
            val docRef = db.collection("users").document(uid).collection("materials").document()
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "subjectId" to material.subjectId?.takeIf { it.isNotBlank() }?.take(128),
                "subjectName" to material.subjectName.trim().ifBlank { "General" }.take(60),
                "chapterTitle" to material.chapterTitle.trim().ifBlank { "Chapter 1" }.take(120),
                "title" to material.title.trim().ifBlank { "Study Lesson" }.take(140),
                "sourceType" to material.sourceType,
                "language" to material.language,
                "explanationLength" to material.explanationLength,
                "extractedSummary" to material.extractedSummary.take(12000),
                "stepByStepLesson" to material.stepByStepLesson.take(24000),
                "importantPoints" to material.importantPoints.take(30).map { it.take(350) },
                "realLifeExamples" to material.realLifeExamples.take(15).map { it.take(400) },
                "formulasAndTerms" to material.formulasAndTerms.take(30).map { it.take(350) },
                "diagramGuide" to material.diagramGuide?.takeIf { it.isNotBlank() }?.take(4000),
                "imagePreviewBase64" to material.imagePreviewBase64?.takeIf { it.isNotBlank() && it.length <= 350000 },
                "completed" to material.completed,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMaterialCompleted(materialId: String, completed: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/materials/$materialId"
        return try {
            require(materialId.isNotBlank())
            db.collection("users").document(uid).collection("materials").document(materialId)
                .update(
                    mapOf(
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMaterial(materialId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/materials/$materialId"
        return try {
            require(materialId.isNotBlank())
            db.collection("users").document(uid).collection("materials").document(materialId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Smart Notes ---

    fun observeNotes(userId: String): Flow<List<SmartNote>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Mismatched userId" }
        val path = "users/$uid/notes"
        emitAll(
            db.collection("users").document(uid).collection("notes")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SmartNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapFirestoreError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveNote(note: SmartNote): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notes"
        return try {
            val docRef = db.collection("users").document(uid).collection("notes").document()
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "materialId" to note.materialId?.takeIf { it.isNotBlank() }?.take(128),
                "subjectName" to note.subjectName.trim().ifBlank { "General" }.take(60),
                "chapterTitle" to note.chapterTitle.trim().ifBlank { "Chapter Notes" }.take(120),
                "noteType" to note.noteType,
                "title" to note.title.trim().ifBlank { "Study Note" }.take(140),
                "content" to note.content.trim().ifBlank { "Notes" }.take(24000),
                "flashcardsJson" to note.flashcardsJson?.takeIf { it.isNotBlank() }?.take(24000),
                "handwritingFriendly" to note.handwritingFriendly,
                "pinned" to note.pinned,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleNotePinned(noteId: String, pinned: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notes/$noteId"
        return try {
            require(noteId.isNotBlank())
            db.collection("users").document(uid).collection("notes").document(noteId)
                .update(
                    mapOf(
                        "pinned" to pinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notes/$noteId"
        return try {
            require(noteId.isNotBlank())
            db.collection("users").document(uid).collection("notes").document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Test Attempts ---

    fun observeTestAttempts(userId: String): Flow<List<TestAttempt>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Mismatched userId" }
        val path = "users/$uid/testAttempts"
        emitAll(
            db.collection("users").document(uid).collection("testAttempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TestAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapFirestoreError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun recordTestAttempt(attempt: TestAttempt): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/testAttempts"
        return try {
            val docRef = db.collection("users").document(uid).collection("testAttempts").document()
            val payload = mapOf(
                "userId" to uid,
                "mode" to attempt.mode,
                "subjectName" to attempt.subjectName.trim().ifBlank { "General" }.take(60),
                "chapterTitle" to attempt.chapterTitle.trim().ifBlank { "Full Syllabus" }.take(120),
                "difficulty" to attempt.difficulty,
                "totalQuestions" to attempt.totalQuestions.coerceIn(1, 100),
                "correctCount" to attempt.correctCount.coerceIn(0, 100),
                "earnedMarks" to attempt.earnedMarks.coerceIn(0, 500),
                "totalMarks" to attempt.totalMarks.coerceIn(1, 500),
                "accuracyPercent" to attempt.accuracyPercent.coerceIn(0, 100),
                "durationSeconds" to attempt.durationSeconds.coerceIn(0, 36000),
                "weakTopics" to attempt.weakTopics.take(20).map { it.take(120) },
                "reviewSummary" to attempt.reviewSummary.take(12000),
                "createdAt" to FieldValue.serverTimestamp()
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

    // --- Study Planner Tasks ---

    fun observeStudyTasks(userId: String): Flow<List<StudyTask>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Mismatched userId" }
        val path = "users/$uid/studyTasks"
        emitAll(
            db.collection("users").document(uid).collection("studyTasks")
                .orderBy("scheduledDate", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapFirestoreError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun addStudyTask(task: StudyTask): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/studyTasks"
        return try {
            val cleanTitle = task.title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Task title cannot be empty" }
            val docRef = db.collection("users").document(uid).collection("studyTasks").document()
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "subjectName" to task.subjectName.trim().ifBlank { "General" }.take(60),
                "title" to cleanTitle,
                "taskType" to task.taskType,
                "scheduledDate" to task.scheduledDate.trim().ifBlank { "Today" }.take(30),
                "scheduledTime" to task.scheduledTime.trim().take(20),
                "durationMinutes" to task.durationMinutes.coerceIn(5, 600),
                "reminderEnabled" to task.reminderEnabled,
                "completed" to task.completed,
                "notes" to task.notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStudyTaskCompleted(taskId: String, completed: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/studyTasks/$taskId"
        return try {
            require(taskId.isNotBlank())
            db.collection("users").document(uid).collection("studyTasks").document(taskId)
                .update(
                    mapOf(
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudyTask(taskId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/studyTasks/$taskId"
        return try {
            require(taskId.isNotBlank())
            db.collection("users").document(uid).collection("studyTasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI Teacher Chat History ---

    fun observeChatMessages(userId: String): Flow<List<TeacherMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Mismatched userId" }
        val path = "users/$uid/chatMessages"
        emitAll(
            db.collection("users").document(uid).collection("chatMessages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TeacherMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapFirestoreError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun appendChatMessage(
        role: String,
        subjectName: String,
        language: StudyLanguage,
        explanationLength: ExplanationLength,
        text: String,
        hasAttachment: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/chatMessages"
        return try {
            val cleanText = text.trim().take(24000)
            require(cleanText.isNotEmpty())
            val docRef = db.collection("users").document(uid).collection("chatMessages").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "role" to role,
                    "subjectName" to subjectName.trim().ifBlank { "General" }.take(60),
                    "language" to language.name,
                    "explanationLength" to explanationLength.name,
                    "text" to cleanText,
                    "hasAttachment" to hasAttachment,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistory(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/chatMessages"
        return try {
            val docs = db.collection("users").document(uid).collection("chatMessages").get().await()
            val batch = db.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
