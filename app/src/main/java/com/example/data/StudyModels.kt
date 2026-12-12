package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StudyLanguage(val label: String, val localeTag: String) {
    English("English", "en-US"),
    Hindi("Hindi", "hi-IN"),
    Hinglish("Hinglish", "en-IN"),
    Urdu("Urdu", "ur-PK");

    companion object {
        fun fromRaw(raw: String): StudyLanguage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: English
    }
}

enum class ExplanationLength(val label: String, val guidance: String) {
    Short("Short", "Concise summary in 4-6 bullet points"),
    Medium("Medium", "Clear step-by-step teacher explanation with examples"),
    Detailed("Detailed", "Comprehensive deep-dive covering every nuance, examples, and exam tips");

    companion object {
        fun fromRaw(raw: String): ExplanationLength =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: Medium
    }
}

enum class MaterialSourceType(val label: String) {
    PHOTO("Textbook Photo"),
    HANDWRITTEN("Handwritten Notes"),
    QUESTION_PAPER("Question Paper"),
    TEXT("Typed / Pasted Text");

    companion object {
        fun fromRaw(raw: String): MaterialSourceType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PHOTO
    }
}

enum class NoteType(val label: String) {
    SHORT_NOTES("Short Notes"),
    DEFINITIONS("Important Definitions"),
    FORMULAS("Formulas & Rules"),
    KEY_POINTS("Key Points"),
    QA_FORMAT("Question & Answer"),
    REVISION_SHEET("Revision Sheet"),
    FLASHCARDS("Flashcards"),
    CHAPTER_SUMMARY("Chapter Summary");

    companion object {
        fun fromRaw(raw: String): NoteType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SHORT_NOTES
    }
}

enum class TaskType(val label: String) {
    DAILY_SLOT("Daily Timetable"),
    EXAM_DATE("Exam Date"),
    REVISION("Weak Topic Revision"),
    GOAL("Subject Goal");

    companion object {
        fun fromRaw(raw: String): TaskType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DAILY_SLOT
    }
}

enum class QuestionType(val label: String, val defaultMarks: Int) {
    MCQ("MCQ (4 Options)", 1),
    ONE_WORD("One-Word", 1),
    FILL_BLANK("Fill in the Blank", 1),
    TRUE_FALSE("True / False", 1),
    MATCH_FOLLOWING("Match the Following", 4),
    TWO_MARK("2-Mark Question", 2),
    THREE_MARK("3-Mark Question", 3),
    FIVE_MARK("5-Mark Question", 5);

    companion object {
        fun fromRaw(raw: String): QuestionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MCQ
    }
}

enum class DifficultyLevel(val label: String) {
    Easy("Easy"),
    Medium("Medium"),
    Hard("Hard");

    companion object {
        fun fromRaw(raw: String): DifficultyLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: Medium
    }
}

enum class TestMode(val label: String) {
    PRACTICE_TEST("PRACTICE_TEST"),
    QUIZ_COMPETITION("QUIZ_COMPETITION"),
    EXAM_PREP("EXAM_PREP")
}

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Student",
    val studentClass: String = "Class 10",
    val board: String = "CBSE",
    val preferredLanguage: String = StudyLanguage.English.name,
    val explanationLength: String = ExplanationLength.Medium.name,
    val darkMode: Boolean = false,
    val ttsEnabled: Boolean = true,
    val dailyGoalMinutes: Long = 90L,
    val streakDays: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Subject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorHex: String = "#1D3557",
    val iconKey: String = "book",
    val totalChapters: Long = 12L,
    val completedChapters: Long = 0L,
    val targetGrade: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyMaterial(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectId: String? = null,
    val subjectName: String = "",
    val chapterTitle: String = "",
    val title: String = "",
    val sourceType: String = MaterialSourceType.PHOTO.name,
    val language: String = StudyLanguage.English.name,
    val explanationLength: String = ExplanationLength.Medium.name,
    val extractedSummary: String = "",
    val stepByStepLesson: String = "",
    val importantPoints: List<String> = emptyList(),
    val realLifeExamples: List<String> = emptyList(),
    val formulasAndTerms: List<String> = emptyList(),
    val diagramGuide: String? = null,
    val imagePreviewBase64: String? = null,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SmartNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val materialId: String? = null,
    val subjectName: String = "",
    val chapterTitle: String = "",
    val noteType: String = NoteType.SHORT_NOTES.name,
    val title: String = "",
    val content: String = "",
    val flashcardsJson: String? = null,
    val handwritingFriendly: Boolean = false,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = TestMode.PRACTICE_TEST.name,
    val subjectName: String = "",
    val chapterTitle: String = "",
    val difficulty: String = DifficultyLevel.Medium.name,
    val totalQuestions: Long = 0L,
    val correctCount: Long = 0L,
    val earnedMarks: Long = 0L,
    val totalMarks: Long = 1L,
    val accuracyPercent: Long = 0L,
    val durationSeconds: Long = 0L,
    val weakTopics: List<String> = emptyList(),
    val reviewSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectName: String = "",
    val title: String = "",
    val taskType: String = TaskType.DAILY_SLOT.name,
    val scheduledDate: String = "",
    val scheduledTime: String = "",
    val durationMinutes: Long = 45L,
    val reminderEnabled: Boolean = true,
    val completed: Boolean = false,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeacherMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val subjectName: String = "General",
    val language: String = StudyLanguage.English.name,
    val explanationLength: String = ExplanationLength.Medium.name,
    val text: String = "",
    val hasAttachment: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

// Domain models for AI generation and interactive test/quiz/exam workflows
data class MatchPair(
    val left: String,
    val right: String
)

data class GeneratedQuestion(
    val id: String,
    val type: QuestionType,
    val question: String,
    val marks: Int,
    val options: List<String> = emptyList(),
    val matchPairs: List<MatchPair> = emptyList(),
    val correctAnswer: String,
    val explanation: String,
    val topic: String
)

data class GeneratedTest(
    val title: String,
    val subjectName: String,
    val chapterTitle: String,
    val syllabusScope: String,
    val questions: List<GeneratedQuestion>
)

data class QuestionEvaluation(
    val questionId: String,
    val userAnswer: String,
    val isCorrect: Boolean,
    val awardedMarks: Int,
    val maxMarks: Int,
    val feedback: String
)

data class ExamQuestionItem(
    val question: String,
    val marks: Int,
    val questionCategory: String,
    val boardModelAnswer: String,
    val markingPoints: List<String>
)

data class ExamPrepPackage(
    val subjectName: String,
    val chapterTitle: String,
    val importantTopics: List<String>,
    val revisionNotes: String,
    val lastMinutePlan: List<String>,
    val importantQuestions: List<ExamQuestionItem>,
    val modelPaperOutline: String
)

data class FlashcardItem(
    val front: String,
    val back: String,
    val hint: String = ""
)

data class MaterialAnalysisResult(
    val imageClear: Boolean,
    val clarityMessage: String,
    val suggestedTitle: String,
    val extractedSummary: String,
    val stepByStepLesson: String,
    val importantPoints: List<String>,
    val realLifeExamples: List<String>,
    val formulasAndTerms: List<String>,
    val diagramGuide: String
)

data class SmartNoteGenerationResult(
    val title: String,
    val content: String,
    val flashcards: List<FlashcardItem>
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Streaming(val partialText: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}
