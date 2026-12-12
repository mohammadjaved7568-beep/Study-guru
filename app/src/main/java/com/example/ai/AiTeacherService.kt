package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.DifficultyLevel
import com.example.data.ExamPrepPackage
import com.example.data.ExamQuestionItem
import com.example.data.ExplanationLength
import com.example.data.FlashcardItem
import com.example.data.GeneratedQuestion
import com.example.data.GeneratedTest
import com.example.data.MatchPair
import com.example.data.MaterialAnalysisResult
import com.example.data.MaterialSourceType
import com.example.data.NoteType
import com.example.data.QuestionEvaluation
import com.example.data.QuestionType
import com.example.data.SmartNoteGenerationResult
import com.example.data.StudyLanguage
import com.example.data.TeacherMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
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
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AiTeacherService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"

private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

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
    "deadline exceeded",
)

class AiTeacherService {

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun languageInstruction(language: StudyLanguage): String = when (language) {
        StudyLanguage.English -> "Respond in clear, simple English suitable for a school student."
        StudyLanguage.Hindi -> "Respond in simple, easy-to-understand Hindi (Devanagari script) with clear technical terms."
        StudyLanguage.Hinglish -> "Respond in natural, student-friendly Hinglish (conversational Hindi written in Roman script mixed with simple English school terms)."
        StudyLanguage.Urdu -> "Respond in clear, simple Urdu (Nastaliq/Urdu script) with familiar textbook terms."
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel, systemText: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemText) }
        )

    private val primaryImageGenModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    // --- 1. AI Photo Learning & Material Analysis ---

    private val materialSchema = Schema.obj(
        properties = mapOf(
            "imageClear" to Schema.boolean("True if image/text is readable enough to teach accurately, false if blurry or illegible."),
            "clarityMessage" to Schema.string("Friendly guidance asking for a clearer image if imageClear is false, or empty string if clear."),
            "suggestedTitle" to Schema.string("Concise descriptive title of this chapter/topic."),
            "extractedSummary" to Schema.string("Complete faithful summary of all content extracted from the uploaded material without skipping key details."),
            "stepByStepLesson" to Schema.string("Warm, step-by-step teacher explanation in very simple words tailored to the student's class, language, and requested explanation length."),
            "importantPoints" to Schema.array(Schema.string(), "Bullet list of all crucial exam points from the uploaded material."),
            "realLifeExamples" to Schema.array(Schema.string(), "Relatable real-life examples explaining difficult concepts."),
            "formulasAndTerms" to Schema.array(Schema.string(), "Key formulas, equations, definitions, or vocabulary terms found or needed."),
            "diagramGuide" to Schema.string("ASCII/text labelled diagram guide or visual breakdown if applicable, or key structural flow.")
        )
    )

    private fun materialModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = materialSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryMaterialModel by lazy { materialModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackMaterialModel by lazy { materialModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun analyzeStudyMaterial(
        bitmap: Bitmap?,
        pastedText: String,
        studentClass: String,
        board: String,
        subjectName: String,
        chapterTitle: String,
        sourceType: MaterialSourceType,
        language: StudyLanguage,
        length: ExplanationLength
    ): MaterialAnalysisResult {
        val promptText = buildString {
            appendLine("You are a patient, intelligent school teacher teaching a $studentClass ($board) student.")
            appendLine("Subject: $subjectName | Chapter/Topic: $chapterTitle | Source Type: ${sourceType.label}")
            appendLine("Language requirement: ${languageInstruction(language)}")
            appendLine("Explanation Length: ${length.label} — ${length.guidance}")
            appendLine()
            appendLine("STRICT TEACHING RULES:")
            appendLine("1. First read and understand every detail in the uploaded image/text using careful OCR and comprehension.")
            appendLine("2. NEVER skip important information, formulas, or sub-points from the uploaded material.")
            appendLine("3. Do NOT invent or guess illegible words. If an uploaded image is blurry, cropped, or unreadable, set imageClear = false and clearly ask the student in clarityMessage to upload a clearer photo.")
            appendLine("4. Explain step by step like a warm, encouraging human teacher, with real-life examples for difficult parts.")
            appendLine("5. Include a neat labelled visual/diagram explanation in diagramGuide when helpful.")
            if (pastedText.isNotBlank()) {
                appendLine("\nStudent's pasted study material / handwritten text:\n$pastedText")
            }
        }

        val inputContent = content {
            if (bitmap != null) {
                image(bitmap)
            }
            text(promptText)
        }

        val jsonStr = runWithFallback(primaryMaterialModel, fallbackMaterialModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val json = JSONObject(jsonStr)
        return MaterialAnalysisResult(
            imageClear = json.optBoolean("imageClear", true),
            clarityMessage = json.optString("clarityMessage", ""),
            suggestedTitle = json.optString("suggestedTitle", chapterTitle),
            extractedSummary = json.optString("extractedSummary", ""),
            stepByStepLesson = json.optString("stepByStepLesson", ""),
            importantPoints = json.optJSONArray("importantPoints").toStringList(),
            realLifeExamples = json.optJSONArray("realLifeExamples").toStringList(),
            formulasAndTerms = json.optJSONArray("formulasAndTerms").toStringList(),
            diagramGuide = json.optString("diagramGuide", "")
        )
    }

    // --- 2. Personal AI Teacher (Streaming Multi-turn Chat + Doubt Solving) ---

    suspend fun askTeacherStream(
        historyMessages: List<TeacherMessage>,
        userQuestion: String,
        attachmentBitmap: Bitmap?,
        studentClass: String,
        board: String,
        subjectName: String,
        language: StudyLanguage,
        length: ExplanationLength,
        materialContext: String?,
        onDelta: (String) -> Unit
    ): String {
        val systemText = buildString {
            appendLine("You are StudyGuru, a patient, encouraging, intelligent personal school teacher for a $studentClass ($board) student.")
            appendLine("Current Subject Focus: $subjectName")
            appendLine(languageInstruction(language))
            appendLine("Target explanation depth: ${length.label} (${length.guidance}).")
            appendLine("Rules:")
            appendLine("- Explain difficult concepts in very simple, clear steps.")
            appendLine("- Give relatable real-life examples and formula breakdowns when helpful.")
            appendLine("- If the student asks to explain again or says they didn't understand, re-teach with an even simpler analogy and step-by-step breakdown.")
            appendLine("- If an image is attached and is blurry/unreadable, never guess; politely ask the student for a clearer photo.")
            if (!materialContext.isNullOrBlank()) {
                appendLine("\nReference Study Material:\n${materialContext.take(4000)}")
            }
        }

        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemText)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemText)

        val chatHistory: List<Content> = historyMessages.takeLast(10).map { msg ->
            content(if (msg.role == "user") "user" else "model") {
                text(msg.text)
            }
        }

        val userTurn = content("user") {
            if (attachmentBitmap != null) {
                image(attachmentBitmap)
            }
            text(userQuestion)
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val sb = StringBuilder()
            chat.sendMessageStream(userTurn).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onDelta(sb.toString())
                }
            }
            sb.toString()
        }
    }

    // --- 3. Smart Test System & Quiz Competition ---

    private val testSchema = Schema.obj(
        properties = mapOf(
            "testTitle" to Schema.string("Title of the generated test."),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            QuestionType.entries.map { it.name },
                            "Question format type"
                        ),
                        "question" to Schema.string("Clear question prompt for the student."),
                        "marks" to Schema.integer("Marks for this question (1 for MCQ/One-word/Fill-blank/True-False, 2, 3, 4, or 5)."),
                        "options" to Schema.array(Schema.string(), "4 options for MCQ, or ['True', 'False'] for TRUE_FALSE, or empty for subjective/one-word."),
                        "matchPairs" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "left" to Schema.string("Left column item"),
                                    "right" to Schema.string("Matching right column item")
                                )
                            ),
                            description = "Pairs for MATCH_FOLLOWING questions, empty otherwise."
                        ),
                        "correctAnswer" to Schema.string("Exact correct option/answer or school-exam model answer."),
                        "explanation" to Schema.string("Step-by-step teacher explanation of why this is the right answer."),
                        "topic" to Schema.string("Specific subtopic/chapter name tested by this question.")
                    )
                ),
                description = "List of generated test questions."
            )
        )
    )

    private fun testModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = testSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryTestModel by lazy { testModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackTestModel by lazy { testModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun generateSmartTest(
        studentClass: String,
        board: String,
        subjectName: String,
        chapterTitle: String,
        syllabusScope: String,
        selectedTypes: List<QuestionType>,
        questionCount: Int,
        difficulty: DifficultyLevel,
        language: StudyLanguage,
        sourceMaterialText: String?
    ): GeneratedTest {
        val typesList = if (selectedTypes.isEmpty()) listOf(QuestionType.MCQ) else selectedTypes
        val prompt = buildString {
            appendLine("Create a school test for a $studentClass ($board) student.")
            appendLine("Subject: $subjectName | Chapter/Topic: $chapterTitle | Scope: $syllabusScope")
            appendLine("Difficulty: ${difficulty.label} | Total Questions: $questionCount")
            appendLine("Allowed question types (distribute nicely across these): ${typesList.joinToString { it.name }}")
            appendLine(languageInstruction(language))
            appendLine("Strict Rules:")
            appendLine("- For MCQ questions, ALWAYS provide exactly 4 clear options and set correctAnswer to match one option verbatim.")
            appendLine("- For TRUE_FALSE questions, provide options ['True', 'False'].")
            appendLine("- For MATCH_FOLLOWING questions, populate matchPairs with 3-4 clear left/right pairs and summarize the mapping in correctAnswer.")
            appendLine("- For TWO_MARK, THREE_MARK, and FIVE_MARK questions, set marks to 2, 3, or 5 and write a structured school-exam model answer in correctAnswer.")
            if (!sourceMaterialText.isNullOrBlank()) {
                appendLine("\nGenerate questions strictly grounded in this uploaded study material:\n${sourceMaterialText.take(6000)}")
            }
        }

        val jsonStr = runWithFallback(primaryTestModel, fallbackTestModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val json = JSONObject(jsonStr)
        val arr = json.optJSONArray("questions") ?: JSONArray()
        val questions = (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val qType = QuestionType.fromRaw(obj.optString("type", "MCQ"))
            val rawOptions = obj.optJSONArray("options").toStringList()
            val fixedOptions = when (qType) {
                QuestionType.MCQ -> if (rawOptions.size >= 4) rawOptions.take(4) else rawOptions
                QuestionType.TRUE_FALSE -> if (rawOptions.isEmpty()) listOf("True", "False") else rawOptions.take(2)
                else -> rawOptions
            }
            val pairsArr = obj.optJSONArray("matchPairs")
            val pairs = mutableListOf<MatchPair>()
            if (pairsArr != null) {
                for (p in 0 until pairsArr.length()) {
                    val pairObj = pairsArr.optJSONObject(p) ?: continue
                    val left = pairObj.optString("left", "")
                    val right = pairObj.optString("right", "")
                    if (left.isNotBlank() && right.isNotBlank()) {
                        pairs.add(MatchPair(left, right))
                    }
                }
            }
            GeneratedQuestion(
                id = "q_${idx + 1}",
                type = qType,
                question = obj.optString("question", ""),
                marks = obj.optInt("marks", qType.defaultMarks).coerceIn(1, 10),
                options = fixedOptions,
                matchPairs = pairs,
                correctAnswer = obj.optString("correctAnswer", ""),
                explanation = obj.optString("explanation", ""),
                topic = obj.optString("topic", chapterTitle)
            )
        }

        return GeneratedTest(
            title = json.optString("testTitle", "$subjectName: $chapterTitle"),
            subjectName = subjectName,
            chapterTitle = chapterTitle,
            syllabusScope = syllabusScope,
            questions = questions
        )
    }

    // --- Subjective Answer Grading ---

    private val gradingSchema = Schema.obj(
        properties = mapOf(
            "evaluations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "questionId" to Schema.string("Matching question ID"),
                        "isCorrect" to Schema.boolean("True if student answer earned >= 60% marks."),
                        "awardedMarks" to Schema.integer("Awarded marks between 0 and maxMarks."),
                        "feedback" to Schema.string("Constructive teacher feedback explaining mistakes and missing points.")
                    )
                )
            )
        )
    )

    private fun gradingModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = gradingSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryGradingModel by lazy { gradingModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackGradingModel by lazy { gradingModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun gradeSubjectiveAnswers(
        questionsAndAnswers: List<Pair<GeneratedQuestion, String>>,
        language: StudyLanguage
    ): List<QuestionEvaluation> {
        if (questionsAndAnswers.isEmpty()) return emptyList()
        val prompt = buildString {
            appendLine("Grade the following student answers fairly like a supportive school teacher.")
            appendLine(languageInstruction(language))
            questionsAndAnswers.forEach { (q, ans) ->
                appendLine("---")
                appendLine("ID: ${q.id} | Type: ${q.type.label} | Max Marks: ${q.marks}")
                appendLine("Question: ${q.question}")
                appendLine("Expected Answer: ${q.correctAnswer}")
                appendLine("Student Answer: ${ans.ifBlank { "(No answer given)" }}")
            }
        }
        val jsonStr = runWithFallback(primaryGradingModel, fallbackGradingModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString()
        }
        val arr = JSONObject(jsonStr).optJSONArray("evaluations") ?: JSONArray()
        val mapById = mutableMapOf<String, JSONObject>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            mapById[obj.optString("questionId")] = obj
        }
        return questionsAndAnswers.map { (q, ans) ->
            val obj = mapById[q.id]
            val awarded = (obj?.optInt("awardedMarks", 0) ?: 0).coerceIn(0, q.marks)
            QuestionEvaluation(
                questionId = q.id,
                userAnswer = ans,
                isCorrect = obj?.optBoolean("isCorrect", awarded >= (q.marks + 1) / 2) ?: false,
                awardedMarks = awarded,
                maxMarks = q.marks,
                feedback = obj?.optString("feedback", q.explanation).orEmpty()
            )
        }
    }

    // --- 4. Exam Preparation Mode ---

    private val examPrepSchema = Schema.obj(
        properties = mapOf(
            "importantTopics" to Schema.array(Schema.string(), "High-weightage important exam topics."),
            "revisionNotes" to Schema.string("Structured chapter-wise revision notes."),
            "lastMinutePlan" to Schema.array(Schema.string(), "Actionable last-minute revision steps."),
            "modelPaperOutline" to Schema.string("Model question paper blueprint & marking distribution."),
            "importantQuestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string("Exam question text"),
                        "marks" to Schema.integer("Marks (1, 2, 3, or 5)"),
                        "questionCategory" to Schema.string("e.g. Important Question, Model Paper, or Classic Exam Pattern"),
                        "boardModelAnswer" to Schema.string("Complete answer formatted in proper school examination writing style with headings/steps."),
                        "markingPoints" to Schema.array(Schema.string(), "Step-wise marking key points examiners award marks for.")
                    )
                )
            )
        )
    )

    private fun examPrepModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = examPrepSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryExamPrepModel by lazy { examPrepModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackExamPrepModel by lazy { examPrepModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun generateExamPrepPackage(
        studentClass: String,
        board: String,
        subjectName: String,
        chapterTitle: String,
        language: StudyLanguage,
        syllabusOrMaterial: String?
    ): ExamPrepPackage {
        val prompt = buildString {
            appendLine("Prepare a comprehensive Exam Preparation Pack for a $studentClass ($board) student.")
            appendLine("Subject: $subjectName | Chapter/Syllabus: $chapterTitle")
            appendLine(languageInstruction(language))
            appendLine("Requirements:")
            appendLine("- Identify the most important exam topics from this syllabus.")
            appendLine("- Provide crisp chapter-wise revision notes and a practical last-minute revision plan.")
            appendLine("- Generate 6-8 high-probability exam questions (covering 1-mark, 2-mark, 3-mark, and 5-mark weights) plus a model question paper outline.")
            appendLine("- Write EVERY boardModelAnswer in proper school examination presentation format (Introduction/Given, Formula/Steps, Highlighted Conclusion) and list exact markingPoints.")
            appendLine("- Note: If mentioning classic board-exam patterns, never invent fake year citations; focus on authentic exam-style questions.")
            if (!syllabusOrMaterial.isNullOrBlank()) {
                appendLine("\nUploaded Syllabus / Study Material:\n${syllabusOrMaterial.take(6000)}")
            }
        }

        val jsonStr = runWithFallback(primaryExamPrepModel, fallbackExamPrepModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString()
        }

        val json = JSONObject(jsonStr)
        val qArr = json.optJSONArray("importantQuestions") ?: JSONArray()
        val questions = (0 until qArr.length()).mapNotNull { i ->
            val o = qArr.optJSONObject(i) ?: return@mapNotNull null
            ExamQuestionItem(
                question = o.optString("question", ""),
                marks = o.optInt("marks", 3).coerceIn(1, 10),
                questionCategory = o.optString("questionCategory", "Important Exam Question"),
                boardModelAnswer = o.optString("boardModelAnswer", ""),
                markingPoints = o.optJSONArray("markingPoints").toStringList()
            )
        }

        return ExamPrepPackage(
            subjectName = subjectName,
            chapterTitle = chapterTitle,
            importantTopics = json.optJSONArray("importantTopics").toStringList(),
            revisionNotes = json.optString("revisionNotes", ""),
            lastMinutePlan = json.optJSONArray("lastMinutePlan").toStringList(),
            importantQuestions = questions,
            modelPaperOutline = json.optString("modelPaperOutline", "")
        )
    }

    // --- 5. Smart Notes Maker ---

    private val smartNoteSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Clear title for these study notes"),
            "content" to Schema.string("Well-structured notes formatted clearly for easy reading or handwriting practice."),
            "flashcards" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "front" to Schema.string("Question, term, or prompt on front of card"),
                        "back" to Schema.string("Clear answer, definition, or formula on back"),
                        "hint" to Schema.string("Short memory cue")
                    )
                ),
                description = "Populate 6-10 flashcards when noteType is FLASHCARDS (or 3-4 quick cards for other formats)."
            )
        )
    )

    private fun smartNoteModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = smartNoteSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primarySmartNoteModel by lazy { smartNoteModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackSmartNoteModel by lazy { smartNoteModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    suspend fun generateSmartNotes(
        studentClass: String,
        board: String,
        subjectName: String,
        chapterTitle: String,
        noteType: NoteType,
        language: StudyLanguage,
        handwritingFriendly: Boolean,
        sourceText: String
    ): SmartNoteGenerationResult {
        val prompt = buildString {
            appendLine("Convert the following study content into ${noteType.label} for a $studentClass ($board) student.")
            appendLine("Subject: $subjectName | Chapter: $chapterTitle")
            appendLine(languageInstruction(language))
            if (handwritingFriendly) {
                appendLine("Handwriting-friendly formatting requested: use short lines, clean numbered steps, clear headings, and concise copyable bullet points suitable for writing into a school notebook.")
            }
            appendLine("\nSource Material / Topic:\n${sourceText.take(7000)}")
        }

        val jsonStr = runWithFallback(primarySmartNoteModel, fallbackSmartNoteModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString()
        }

        val json = JSONObject(jsonStr)
        val cardsArr = json.optJSONArray("flashcards") ?: JSONArray()
        val cards = (0 until cardsArr.length()).mapNotNull { i ->
            val o = cardsArr.optJSONObject(i) ?: return@mapNotNull null
            val front = o.optString("front", "")
            val back = o.optString("back", "")
            if (front.isBlank() || back.isBlank()) null
            else FlashcardItem(front = front, back = back, hint = o.optString("hint", ""))
        }

        return SmartNoteGenerationResult(
            title = json.optString("title", "$chapterTitle — ${noteType.label}"),
            content = json.optString("content", ""),
            flashcards = cards
        )
    }

    // --- 6. Scientific Diagram & Labelled Illustration (Gemini Nano Banana 2.1) ---

    suspend fun generateDiagramIllustration(
        subjectName: String,
        topic: String,
        studentClass: String
    ): Bitmap? {
        val prompt = "Clean educational textbook scientific diagram / labelled illustration for $studentClass $subjectName on the topic: $topic. Clear white/cream background, neat dark ink labels, high-contrast colors, easy for school students to study and draw in exams."
        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = primaryImageGenModel.generateContent(prompt)
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
    }
}
