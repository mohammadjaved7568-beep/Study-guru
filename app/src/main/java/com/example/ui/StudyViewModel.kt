package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.AiTeacherService
import com.example.data.AiTaskState
import com.example.data.DifficultyLevel
import com.example.data.ExamPrepPackage
import com.example.data.ExplanationLength
import com.example.data.GeneratedTest
import com.example.data.MaterialAnalysisResult
import com.example.data.MaterialSourceType
import com.example.data.NoteType
import com.example.data.QuestionEvaluation
import com.example.data.QuestionType
import com.example.data.SmartNote
import com.example.data.SmartNoteGenerationResult
import com.example.data.StudentProfile
import com.example.data.StudyLanguage
import com.example.data.StudyMaterial
import com.example.data.StudyRepository
import com.example.data.StudyTask
import com.example.data.Subject
import com.example.data.TaskType
import com.example.data.TeacherMessage
import com.example.data.TestAttempt
import com.example.data.TestMode
import com.example.data.UiState
import com.example.util.BitmapUtils
import com.example.util.FlashcardJsonCodec
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "StudyViewModel"
private const val STOP_TIMEOUT_MS = 5000L

class StudyViewModel(
    private val repository: StudyRepository,
    private val aiService: AiTeacherService,
    val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error in $label", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<StudentProfile>> =
        repository.observeProfile(currentUserId)
            .map { it ?: StudentProfile(userId = currentUserId, displayName = initialDisplayName) }
            .toUiState("profile")

    val subjectsState: StateFlow<UiState<List<Subject>>> =
        repository.observeSubjects(currentUserId).toUiState("subjects")

    val materialsState: StateFlow<UiState<List<StudyMaterial>>> =
        repository.observeMaterials(currentUserId).toUiState("materials")

    val notesState: StateFlow<UiState<List<SmartNote>>> =
        repository.observeNotes(currentUserId).toUiState("notes")

    val attemptsState: StateFlow<UiState<List<TestAttempt>>> =
        repository.observeTestAttempts(currentUserId).toUiState("testAttempts")

    val tasksState: StateFlow<UiState<List<StudyTask>>> =
        repository.observeStudyTasks(currentUserId).toUiState("studyTasks")

    val chatMessagesState: StateFlow<UiState<List<TeacherMessage>>> =
        repository.observeChatMessages(currentUserId).toUiState("chatMessages")

    // AI Action States
    private val _materialAnalysisState = MutableStateFlow<AiTaskState<MaterialAnalysisResult>>(AiTaskState.Idle)
    val materialAnalysisState: StateFlow<AiTaskState<MaterialAnalysisResult>> = _materialAnalysisState.asStateFlow()

    private val _diagramState = MutableStateFlow<AiTaskState<Bitmap>>(AiTaskState.Idle)
    val diagramState: StateFlow<AiTaskState<Bitmap>> = _diagramState.asStateFlow()

    private val _teacherStreamingText = MutableStateFlow<String?>(null)
    val teacherStreamingText: StateFlow<String?> = _teacherStreamingText.asStateFlow()

    private val _isTeacherThinking = MutableStateFlow(false)
    val isTeacherThinking: StateFlow<Boolean> = _isTeacherThinking.asStateFlow()

    private val _teacherError = MutableStateFlow<String?>(null)
    val teacherError: StateFlow<String?> = _teacherError.asStateFlow()

    private val _activeTestState = MutableStateFlow<AiTaskState<GeneratedTest>>(AiTaskState.Idle)
    val activeTestState: StateFlow<AiTaskState<GeneratedTest>> = _activeTestState.asStateFlow()

    private val _evaluationState = MutableStateFlow<AiTaskState<List<QuestionEvaluation>>>(AiTaskState.Idle)
    val evaluationState: StateFlow<AiTaskState<List<QuestionEvaluation>>> = _evaluationState.asStateFlow()

    private val _examPrepState = MutableStateFlow<AiTaskState<ExamPrepPackage>>(AiTaskState.Idle)
    val examPrepState: StateFlow<AiTaskState<ExamPrepPackage>> = _examPrepState.asStateFlow()

    private val _noteGenState = MutableStateFlow<AiTaskState<SmartNoteGenerationResult>>(AiTaskState.Idle)
    val noteGenState: StateFlow<AiTaskState<SmartNoteGenerationResult>> = _noteGenState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultProfile(initialDisplayName)
            repository.seedStarterSubjectsIfEmpty()
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun resetMaterialAnalysis() {
        _materialAnalysisState.value = AiTaskState.Idle
        _diagramState.value = AiTaskState.Idle
    }

    fun resetTestFlow() {
        _activeTestState.value = AiTaskState.Idle
        _evaluationState.value = AiTaskState.Idle
    }

    fun clearTeacherError() {
        _teacherError.value = null
    }

    private fun currentProfile(): StudentProfile =
        (profileState.value as? UiState.Success)?.data
            ?: StudentProfile(userId = currentUserId, displayName = initialDisplayName)

    // --- 1. Upload Material & AI Photo Learning ---

    fun analyzeAndSaveMaterial(
        bitmap: Bitmap?,
        pastedText: String,
        subject: Subject?,
        subjectName: String,
        chapterTitle: String,
        sourceType: MaterialSourceType,
        language: StudyLanguage,
        length: ExplanationLength
    ) {
        if (bitmap == null && pastedText.isBlank()) {
            _materialAnalysisState.value = AiTaskState.Error("Please select a photo or paste study text first.")
            return
        }
        viewModelScope.launch {
            _materialAnalysisState.value = AiTaskState.Loading
            _diagramState.value = AiTaskState.Idle
            try {
                val profile = currentProfile()
                val scaled = bitmap?.let { BitmapUtils.scaleBitmap(it, 1440) }
                val result = aiService.analyzeStudyMaterial(
                    bitmap = scaled,
                    pastedText = pastedText,
                    studentClass = profile.studentClass,
                    board = profile.board,
                    subjectName = subjectName.ifBlank { "General" },
                    chapterTitle = chapterTitle.ifBlank { "Study Topic" },
                    sourceType = sourceType,
                    language = language,
                    length = length
                )
                _materialAnalysisState.value = AiTaskState.Success(result)

                if (result.imageClear) {
                    val thumb = scaled?.let { BitmapUtils.toThumbnailBase64(it) }
                    val saveRes = repository.saveMaterial(
                        StudyMaterial(
                            userId = currentUserId,
                            subjectId = subject?.id,
                            subjectName = subjectName.ifBlank { "General" },
                            chapterTitle = chapterTitle.ifBlank { result.suggestedTitle },
                            title = result.suggestedTitle.ifBlank { chapterTitle },
                            sourceType = sourceType.name,
                            language = language.name,
                            explanationLength = length.name,
                            extractedSummary = result.extractedSummary,
                            stepByStepLesson = result.stepByStepLesson,
                            importantPoints = result.importantPoints,
                            realLifeExamples = result.realLifeExamples,
                            formulasAndTerms = result.formulasAndTerms,
                            diagramGuide = result.diagramGuide,
                            imagePreviewBase64 = thumb,
                            completed = false
                        )
                    )
                    if (saveRes.isSuccess) {
                        _snackbarMessage.value = "Lesson analyzed and saved to library!"
                    } else {
                        _snackbarMessage.value = "Analyzed lesson, but cloud save failed."
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Material analysis timed out", e)
                _materialAnalysisState.value = AiTaskState.Error("Analysis timed out. Try a smaller or clearer image.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Material analysis failed", e)
                _materialAnalysisState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to analyze study material.")
            }
        }
    }

    fun generateDiagram(subjectName: String, topic: String) {
        viewModelScope.launch {
            _diagramState.value = AiTaskState.Loading
            try {
                val profile = currentProfile()
                val bmp = aiService.generateDiagramIllustration(
                    subjectName = subjectName.ifBlank { "Science" },
                    topic = topic.ifBlank { "Concept Diagram" },
                    studentClass = profile.studentClass
                )
                if (bmp != null) {
                    _diagramState.value = AiTaskState.Success(bmp)
                } else {
                    _diagramState.value = AiTaskState.Error("No diagram image was returned.")
                }
            } catch (e: TimeoutCancellationException) {
                _diagramState.value = AiTaskState.Error("Diagram generation timed out after 60s. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Diagram generation failed", e)
                _diagramState.value = AiTaskState.Error(e.localizedMessage ?: "Diagram generation failed.")
            }
        }
    }

    // --- 2. Personal AI Teacher Chat ---

    fun askTeacher(
        question: String,
        attachment: Bitmap?,
        subjectName: String,
        language: StudyLanguage,
        length: ExplanationLength,
        materialContext: String? = null
    ) {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isEmpty() && attachment == null) return
        val effectiveQuestion = cleanQuestion.ifEmpty { "Please read this photo and explain it step by step." }

        viewModelScope.launch {
            _teacherError.value = null
            _isTeacherThinking.value = true
            _teacherStreamingText.value = ""
            try {
                val history = (chatMessagesState.value as? UiState.Success)?.data.orEmpty()
                repository.appendChatMessage(
                    role = "user",
                    subjectName = subjectName,
                    language = language,
                    explanationLength = length,
                    text = effectiveQuestion,
                    hasAttachment = attachment != null
                )

                val profile = currentProfile()
                val scaled = attachment?.let { BitmapUtils.scaleBitmap(it, 1280) }
                val reply = aiService.askTeacherStream(
                    historyMessages = history,
                    userQuestion = effectiveQuestion,
                    attachmentBitmap = scaled,
                    studentClass = profile.studentClass,
                    board = profile.board,
                    subjectName = subjectName,
                    language = language,
                    length = length,
                    materialContext = materialContext,
                    onDelta = { partial ->
                        _teacherStreamingText.value = partial
                    }
                )
                if (reply.isNotBlank()) {
                    repository.appendChatMessage(
                        role = "teacher",
                        subjectName = subjectName,
                        language = language,
                        explanationLength = length,
                        text = reply,
                        hasAttachment = false
                    )
                } else {
                    _teacherError.value = "Teacher returned an empty response."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Teacher response timed out", e)
                _teacherError.value = "Response timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Teacher chat failed", e)
                _teacherError.value = e.localizedMessage ?: "Failed to get response from AI Teacher."
            } finally {
                _isTeacherThinking.value = false
                _teacherStreamingText.value = null
            }
        }
    }

    fun clearTeacherChat() {
        viewModelScope.launch {
            val res = repository.clearChatHistory()
            _snackbarMessage.value = if (res.isSuccess) "Conversation cleared" else "Failed to clear chat"
        }
    }

    // --- 3. Smart Practice Tests & AI Quiz Competition ---

    fun generateSmartTest(
        subjectName: String,
        chapterTitle: String,
        syllabusScope: String,
        selectedTypes: List<QuestionType>,
        questionCount: Int,
        difficulty: DifficultyLevel,
        language: StudyLanguage,
        sourceMaterial: StudyMaterial?
    ) {
        viewModelScope.launch {
            _activeTestState.value = AiTaskState.Loading
            _evaluationState.value = AiTaskState.Idle
            try {
                val profile = currentProfile()
                val materialContext = sourceMaterial?.let {
                    "${it.title}\n${it.extractedSummary}\n${it.stepByStepLesson}\nKey Points:\n${it.importantPoints.joinToString("\n")}"
                }
                val test = aiService.generateSmartTest(
                    studentClass = profile.studentClass,
                    board = profile.board,
                    subjectName = subjectName.ifBlank { "General" },
                    chapterTitle = chapterTitle.ifBlank { "Chapter Test" },
                    syllabusScope = syllabusScope,
                    selectedTypes = selectedTypes,
                    questionCount = questionCount.coerceIn(3, 15),
                    difficulty = difficulty,
                    language = language,
                    sourceMaterialText = materialContext
                )
                if (test.questions.isEmpty()) {
                    _activeTestState.value = AiTaskState.Error("No questions could be generated. Please try again.")
                } else {
                    _activeTestState.value = AiTaskState.Success(test)
                }
            } catch (e: TimeoutCancellationException) {
                _activeTestState.value = AiTaskState.Error("Test generation timed out. Try fewer questions or retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart test generation failed", e)
                _activeTestState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to generate test.")
            }
        }
    }

    fun submitAndGradeTest(
        test: GeneratedTest,
        userAnswers: Map<String, String>,
        mode: TestMode,
        difficulty: DifficultyLevel,
        durationSeconds: Int,
        language: StudyLanguage
    ) {
        viewModelScope.launch {
            _evaluationState.value = AiTaskState.Loading
            try {
                val objectiveEvals = mutableListOf<QuestionEvaluation>()
                val subjectiveQueue = mutableListOf<Pair<com.example.data.GeneratedQuestion, String>>()

                test.questions.forEach { q ->
                    val ans = userAnswers[q.id].orEmpty().trim()
                    when (q.type) {
                        QuestionType.MCQ, QuestionType.TRUE_FALSE -> {
                            val correct = ans.equals(q.correctAnswer.trim(), ignoreCase = true)
                            objectiveEvals.add(
                                QuestionEvaluation(
                                    questionId = q.id,
                                    userAnswer = ans,
                                    isCorrect = correct,
                                    awardedMarks = if (correct) q.marks else 0,
                                    maxMarks = q.marks,
                                    feedback = if (correct) "Spot on! ${q.explanation}" else "Correct answer: ${q.correctAnswer}. ${q.explanation}"
                                )
                            )
                        }
                        else -> subjectiveQueue.add(q to ans)
                    }
                }

                val subjectiveEvals = if (subjectiveQueue.isNotEmpty()) {
                    aiService.gradeSubjectiveAnswers(subjectiveQueue, language)
                } else emptyList()

                val allById = (objectiveEvals + subjectiveEvals).associateBy { it.questionId }
                val orderedEvals = test.questions.mapNotNull { allById[it.id] }

                val totalMarks = orderedEvals.sumOf { it.maxMarks }.coerceAtLeast(1)
                val earnedMarks = orderedEvals.sumOf { it.awardedMarks }
                val correctCount = orderedEvals.count { it.isCorrect }
                val accuracy = ((earnedMarks.toDouble() / totalMarks.toDouble()) * 100).toInt().coerceIn(0, 100)
                val weakTopics = test.questions
                    .filter { q -> allById[q.id]?.isCorrect == false }
                    .map { it.topic.ifBlank { test.chapterTitle } }
                    .distinct()
                    .take(10)

                val reviewText = orderedEvals.joinToString("\n\n") { ev ->
                    val q = test.questions.firstOrNull { it.id == ev.questionId }
                    "Q: ${q?.question.orEmpty()}\nYour Answer: ${ev.userAnswer.ifBlank { "(Skipped)" }}\nMarks: ${ev.awardedMarks}/${ev.maxMarks}\nExplanation: ${ev.feedback}"
                }

                repository.recordTestAttempt(
                    TestAttempt(
                        userId = currentUserId,
                        mode = mode.name,
                        subjectName = test.subjectName,
                        chapterTitle = test.chapterTitle,
                        difficulty = difficulty.name,
                        totalQuestions = test.questions.size.toLong(),
                        correctCount = correctCount.toLong(),
                        earnedMarks = earnedMarks.toLong(),
                        totalMarks = totalMarks.toLong(),
                        accuracyPercent = accuracy.toLong(),
                        durationSeconds = durationSeconds.toLong(),
                        weakTopics = weakTopics,
                        reviewSummary = reviewText
                    )
                )

                // Auto-recommend revision task in planner if accuracy < 65%
                if (accuracy < 65 && weakTopics.isNotEmpty()) {
                    repository.addStudyTask(
                        StudyTask(
                            userId = currentUserId,
                            subjectName = test.subjectName,
                            title = "Revise weak topic: ${weakTopics.first()}",
                            taskType = TaskType.REVISION.name,
                            scheduledDate = "Tomorrow",
                            scheduledTime = "17:00",
                            durationMinutes = 30L,
                            reminderEnabled = true,
                            completed = false,
                            notes = "Auto-suggested after $accuracy% score in ${test.chapterTitle}"
                        )
                    )
                }

                _evaluationState.value = AiTaskState.Success(orderedEvals)
                _snackbarMessage.value = "Score saved: $earnedMarks/$totalMarks ($accuracy%)"
            } catch (e: TimeoutCancellationException) {
                _evaluationState.value = AiTaskState.Error("Grading timed out. Please retry submitting.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Test grading failed", e)
                _evaluationState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to grade test.")
            }
        }
    }

    // --- 4. Exam Preparation Mode ---

    fun generateExamPrep(
        subjectName: String,
        chapterTitle: String,
        language: StudyLanguage,
        sourceMaterial: StudyMaterial?,
        extraSyllabusNotes: String
    ) {
        viewModelScope.launch {
            _examPrepState.value = AiTaskState.Loading
            try {
                val profile = currentProfile()
                val combined = buildString {
                    if (sourceMaterial != null) {
                        appendLine(sourceMaterial.extractedSummary)
                        appendLine(sourceMaterial.stepByStepLesson)
                        appendLine(sourceMaterial.importantPoints.joinToString("\n"))
                    }
                    if (extraSyllabusNotes.isNotBlank()) {
                        appendLine(extraSyllabusNotes)
                    }
                }
                val pack = aiService.generateExamPrepPackage(
                    studentClass = profile.studentClass,
                    board = profile.board,
                    subjectName = subjectName.ifBlank { "General" },
                    chapterTitle = chapterTitle.ifBlank { "Full Syllabus" },
                    language = language,
                    syllabusOrMaterial = combined.takeIf { it.isNotBlank() }
                )
                _examPrepState.value = AiTaskState.Success(pack)
            } catch (e: TimeoutCancellationException) {
                _examPrepState.value = AiTaskState.Error("Exam pack generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Exam prep generation failed", e)
                _examPrepState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to generate exam prep pack.")
            }
        }
    }

    fun saveExamRevisionToNotes(pack: ExamPrepPackage) {
        viewModelScope.launch {
            val content = buildString {
                appendLine("IMPORTANT TOPICS:\n${pack.importantTopics.joinToString("\n") { "• $it" }}")
                appendLine("\nREVISION NOTES:\n${pack.revisionNotes}")
                appendLine("\nLAST-MINUTE PLAN:\n${pack.lastMinutePlan.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")}")
                appendLine("\nMODEL PAPER OUTLINE:\n${pack.modelPaperOutline}")
            }
            val res = repository.saveNote(
                SmartNote(
                    userId = currentUserId,
                    subjectName = pack.subjectName,
                    chapterTitle = pack.chapterTitle,
                    noteType = NoteType.REVISION_SHEET.name,
                    title = "${pack.chapterTitle} — Exam Revision Sheet",
                    content = content,
                    handwritingFriendly = false,
                    pinned = true
                )
            )
            _snackbarMessage.value = if (res.isSuccess) "Saved revision sheet to My Notes!" else "Failed to save note."
        }
    }

    // --- 5. Smart Notes Maker ---

    fun generateAndSaveSmartNote(
        subjectName: String,
        chapterTitle: String,
        noteType: NoteType,
        language: StudyLanguage,
        handwritingFriendly: Boolean,
        sourceMaterial: StudyMaterial?,
        customText: String
    ) {
        val textToUse = buildString {
            if (sourceMaterial != null) {
                appendLine("Title: ${sourceMaterial.title}")
                appendLine(sourceMaterial.extractedSummary)
                appendLine(sourceMaterial.stepByStepLesson)
                appendLine(sourceMaterial.formulasAndTerms.joinToString("\n"))
            }
            if (customText.isNotBlank()) appendLine(customText)
        }.ifBlank { "$subjectName — $chapterTitle" }

        viewModelScope.launch {
            _noteGenState.value = AiTaskState.Loading
            try {
                val profile = currentProfile()
                val generated = aiService.generateSmartNotes(
                    studentClass = profile.studentClass,
                    board = profile.board,
                    subjectName = subjectName.ifBlank { "General" },
                    chapterTitle = chapterTitle.ifBlank { "Study Notes" },
                    noteType = noteType,
                    language = language,
                    handwritingFriendly = handwritingFriendly,
                    sourceText = textToUse
                )
                val cardsJson = if (generated.flashcards.isNotEmpty()) {
                    FlashcardJsonCodec.encode(generated.flashcards)
                } else null

                val saveRes = repository.saveNote(
                    SmartNote(
                        userId = currentUserId,
                        materialId = sourceMaterial?.id,
                        subjectName = subjectName.ifBlank { "General" },
                        chapterTitle = chapterTitle.ifBlank { "Chapter" },
                        noteType = noteType.name,
                        title = generated.title,
                        content = generated.content,
                        flashcardsJson = cardsJson,
                        handwritingFriendly = handwritingFriendly,
                        pinned = false
                    )
                )
                _noteGenState.value = AiTaskState.Success(generated)
                _snackbarMessage.value = if (saveRes.isSuccess) "Smart notes saved!" else "Generated notes, save failed."
            } catch (e: TimeoutCancellationException) {
                _noteGenState.value = AiTaskState.Error("Note generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart notes generation failed", e)
                _noteGenState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to generate smart notes.")
            }
        }
    }

    // --- CRUD Helpers ---

    fun addSubject(name: String, colorHex: String, iconKey: String, totalChapters: Int, targetGrade: String?) {
        viewModelScope.launch {
            val res = repository.addSubject(name, colorHex, iconKey, totalChapters, targetGrade)
            _snackbarMessage.value = if (res.isSuccess) "Subject added" else "Could not add subject"
        }
    }

    fun updateSubjectProgress(subject: Subject, completedChapters: Int) {
        viewModelScope.launch {
            repository.updateSubjectProgress(subject, completedChapters)
        }
    }

    fun deleteSubject(subjectId: String) {
        viewModelScope.launch {
            val res = repository.deleteSubject(subjectId)
            _snackbarMessage.value = if (res.isSuccess) "Subject removed" else "Could not remove subject"
        }
    }

    fun toggleMaterialCompleted(material: StudyMaterial) {
        viewModelScope.launch {
            repository.toggleMaterialCompleted(material.id, !material.completed)
        }
    }

    fun deleteMaterial(materialId: String) {
        viewModelScope.launch {
            val res = repository.deleteMaterial(materialId)
            _snackbarMessage.value = if (res.isSuccess) "Material deleted" else "Could not delete material"
        }
    }

    fun toggleNotePinned(note: SmartNote) {
        viewModelScope.launch {
            repository.toggleNotePinned(note.id, !note.pinned)
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val res = repository.deleteNote(noteId)
            _snackbarMessage.value = if (res.isSuccess) "Note deleted" else "Could not delete note"
        }
    }

    fun addStudyTask(
        subjectName: String,
        title: String,
        taskType: TaskType,
        scheduledDate: String,
        scheduledTime: String,
        durationMinutes: Int,
        reminderEnabled: Boolean,
        notes: String?
    ) {
        viewModelScope.launch {
            val res = repository.addStudyTask(
                StudyTask(
                    userId = currentUserId,
                    subjectName = subjectName,
                    title = title,
                    taskType = taskType.name,
                    scheduledDate = scheduledDate,
                    scheduledTime = scheduledTime,
                    durationMinutes = durationMinutes.toLong(),
                    reminderEnabled = reminderEnabled,
                    completed = false,
                    notes = notes
                )
            )
            _snackbarMessage.value = if (res.isSuccess) "Added to Study Planner" else "Could not add task"
        }
    }

    fun toggleStudyTask(task: StudyTask) {
        viewModelScope.launch {
            repository.toggleStudyTaskCompleted(task.id, !task.completed)
        }
    }

    fun deleteStudyTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteStudyTask(taskId)
        }
    }

    fun updateSettings(
        displayName: String,
        studentClass: String,
        board: String,
        language: StudyLanguage,
        length: ExplanationLength,
        darkMode: Boolean,
        ttsEnabled: Boolean,
        dailyGoalMinutes: Int
    ) {
        viewModelScope.launch {
            val res = repository.updateProfile(
                displayName = displayName,
                studentClass = studentClass,
                board = board,
                preferredLanguage = language,
                explanationLength = length,
                darkMode = darkMode,
                ttsEnabled = ttsEnabled,
                dailyGoalMinutes = dailyGoalMinutes
            )
            _snackbarMessage.value = if (res.isSuccess) "Settings updated" else "Failed to update settings"
        }
    }

    fun toggleDarkModeQuick(enabled: Boolean) {
        val p = currentProfile()
        updateSettings(
            displayName = p.displayName,
            studentClass = p.studentClass,
            board = p.board,
            language = StudyLanguage.fromRaw(p.preferredLanguage),
            length = ExplanationLength.fromRaw(p.explanationLength),
            darkMode = enabled,
            ttsEnabled = p.ttsEnabled,
            dailyGoalMinutes = p.dailyGoalMinutes.toInt()
        )
    }

    companion object {
        fun provideFactory(
            userId: String,
            displayName: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                StudyViewModel(
                    repository = StudyRepository(db),
                    aiService = AiTeacherService(),
                    currentUserId = userId,
                    initialDisplayName = displayName
                )
            }
        }
    }
}
