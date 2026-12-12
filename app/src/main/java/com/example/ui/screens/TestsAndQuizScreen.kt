package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiTaskState
import com.example.data.DifficultyLevel
import com.example.data.GeneratedTest
import com.example.data.QuestionEvaluation
import com.example.data.QuestionType
import com.example.data.StudentProfile
import com.example.data.StudyLanguage
import com.example.data.StudyMaterial
import com.example.data.Subject
import com.example.data.TestMode
import com.example.data.UiState
import com.example.ui.StudyViewModel
import com.example.ui.navigation.ErrorBanner
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeTestsScreen(
    profile: StudentProfile,
    subjectsState: UiState<List<Subject>>,
    materialsState: UiState<List<StudyMaterial>>,
    viewModel: StudyViewModel
) {
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val materials = (materialsState as? UiState.Success)?.data.orEmpty()
    val activeTestState by viewModel.activeTestState.collectAsStateWithLifecycle()
    val evaluationState by viewModel.evaluationState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Smart Test System, 1 = Quiz Competition
    var subjectName by remember(subjects) { mutableStateOf(subjects.firstOrNull()?.name ?: "Science") }
    var chapterTitle by remember { mutableStateOf("Chapter 1") }
    var syllabusScope by remember { mutableStateOf("Chapter-wise") }
    var selectedMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var difficulty by remember { mutableStateOf(DifficultyLevel.Medium) }
    var questionCount by remember { mutableIntStateOf(6) }
    var selectedTypes by remember {
        mutableStateOf(
            setOf(
                QuestionType.MCQ,
                QuestionType.ONE_WORD,
                QuestionType.FILL_BLANK,
                QuestionType.TRUE_FALSE,
                QuestionType.TWO_MARK
            )
        )
    }
    var timerSecondsPerQuestion by remember { mutableIntStateOf(25) }
    val language = StudyLanguage.fromRaw(profile.preferredLanguage)

    val userAnswers = remember { mutableStateMapOf<String, String>() }
    var testStartMs by remember { mutableStateOf(System.currentTimeMillis()) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = {
                        selectedTab = 0
                        viewModel.resetTestFlow()
                        userAnswers.clear()
                    },
                    text = { Text("Smart Test System") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        viewModel.resetTestFlow()
                        userAnswers.clear()
                    },
                    text = { Text("Quiz Competition") }
                )
            }

            when (val tState = activeTestState) {
                is AiTaskState.Idle, is AiTaskState.Error -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (tState is AiTaskState.Error) {
                            item { ErrorBanner(message = tState.message, onDismiss = { viewModel.resetTestFlow() }) }
                        }

                        item {
                            Text(
                                text = if (selectedTab == 0) "Custom School Test Generator" else "Timed AI Quiz Competition",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                text = if (selectedTab == 0)
                                    "Generate chapter-wise or full-syllabus tests with MCQs, One-Word, Fill-in-the-Blanks, True/False, Match the Following, and 2/3/5-Mark questions."
                                else
                                    "One question at a time, 4 clickable options, optional timer, instant answer feedback, and score tracking!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Subject", style = MaterialTheme.typography.labelLarge)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val names = if (subjects.isEmpty()) listOf("Mathematics", "Science", "English", "Social Studies")
                                        else subjects.map { it.name }
                                        names.forEach { name ->
                                            FilterChip(
                                                selected = subjectName == name,
                                                onClick = { subjectName = name },
                                                label = { Text(name) }
                                            )
                                        }
                                    }

                                    if (materials.isNotEmpty()) {
                                        Text("Ground Test in Uploaded Material (Optional)", style = MaterialTheme.typography.labelLarge)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilterChip(
                                                selected = selectedMaterial == null,
                                                onClick = { selectedMaterial = null },
                                                label = { Text("Any Topic") }
                                            )
                                            materials.take(4).forEach { mat ->
                                                FilterChip(
                                                    selected = selectedMaterial?.id == mat.id,
                                                    onClick = {
                                                        selectedMaterial = mat
                                                        subjectName = mat.subjectName
                                                        chapterTitle = mat.chapterTitle
                                                    },
                                                    label = { Text(mat.title.take(22)) }
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = chapterTitle,
                                        onValueChange = { chapterTitle = it },
                                        label = { Text("Chapter or Syllabus Topic") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    if (selectedTab == 0) {
                                        Text("Test Scope", style = MaterialTheme.typography.labelLarge)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf("Chapter-wise", "Full Syllabus").forEach { scope ->
                                                FilterChip(
                                                    selected = syllabusScope == scope,
                                                    onClick = { syllabusScope = scope },
                                                    label = { Text(scope) }
                                                )
                                            }
                                        }

                                        Text("Question Types", style = MaterialTheme.typography.labelLarge)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            QuestionType.entries.forEach { qt ->
                                                val chosen = qt in selectedTypes
                                                FilterChip(
                                                    selected = chosen,
                                                    onClick = {
                                                        selectedTypes = if (chosen && selectedTypes.size > 1) selectedTypes - qt else selectedTypes + qt
                                                    },
                                                    label = { Text(qt.label) }
                                                )
                                            }
                                        }
                                    } else {
                                        Text("Timer Per Question", style = MaterialTheme.typography.labelLarge)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(0 to "No Timer", 20 to "20s", 30 to "30s", 45 to "45s").forEach { (sec, label) ->
                                                FilterChip(
                                                    selected = timerSecondsPerQuestion == sec,
                                                    onClick = { timerSecondsPerQuestion = sec },
                                                    label = { Text(label) }
                                                )
                                            }
                                        }
                                    }

                                    Text("Difficulty Level", style = MaterialTheme.typography.labelLarge)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        DifficultyLevel.entries.forEach { lvl ->
                                            FilterChip(
                                                selected = difficulty == lvl,
                                                onClick = { difficulty = lvl },
                                                label = { Text(lvl.label) }
                                            )
                                        }
                                    }

                                    Text("Number of Questions: $questionCount", style = MaterialTheme.typography.labelLarge)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(5, 8, 10, 12).forEach { count ->
                                            FilterChip(
                                                selected = questionCount == count,
                                                onClick = { questionCount = count },
                                                label = { Text("$count Qs") }
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            userAnswers.clear()
                                            testStartMs = System.currentTimeMillis()
                                            val typesToUse = if (selectedTab == 1) listOf(QuestionType.MCQ) else selectedTypes.toList()
                                            viewModel.generateSmartTest(
                                                subjectName = subjectName,
                                                chapterTitle = chapterTitle,
                                                syllabusScope = if (selectedTab == 1) "Quiz Competition" else syllabusScope,
                                                selectedTypes = typesToUse,
                                                questionCount = questionCount,
                                                difficulty = difficulty,
                                                language = language,
                                                sourceMaterial = selectedMaterial
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("generate_test_button")
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (selectedTab == 0) "Generate & Start Test" else "Start Quiz Competition")
                                    }
                                }
                            }
                        }
                    }
                }

                is AiTaskState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator()
                            Text("Preparing your questions...", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                is AiTaskState.Success -> {
                    val test = tState.data
                    if (selectedTab == 1) {
                        QuizCompetitionPlayer(
                            test = test,
                            timerSecondsPerQuestion = timerSecondsPerQuestion,
                            difficulty = difficulty,
                            language = language,
                            evaluationState = evaluationState,
                            viewModel = viewModel,
                            onReset = {
                                userAnswers.clear()
                                viewModel.resetTestFlow()
                            }
                        )
                    } else {
                        SmartTestPlayer(
                            test = test,
                            userAnswers = userAnswers,
                            evaluationState = evaluationState,
                            onSubmit = {
                                val duration = ((System.currentTimeMillis() - testStartMs) / 1000L).toInt().coerceAtLeast(1)
                                viewModel.submitAndGradeTest(
                                    test = test,
                                    userAnswers = userAnswers.toMap(),
                                    mode = TestMode.PRACTICE_TEST,
                                    difficulty = difficulty,
                                    durationSeconds = duration,
                                    language = language
                                )
                            },
                            onReset = {
                                userAnswers.clear()
                                viewModel.resetTestFlow()
                            }
                        )
                    }
                }

                else -> {}
            }
        }
    }
}

@Composable
private fun SmartTestPlayer(
    test: GeneratedTest,
    userAnswers: MutableMap<String, String>,
    evaluationState: AiTaskState<List<QuestionEvaluation>>,
    onSubmit: () -> Unit,
    onReset: () -> Unit
) {
    val evalList = (evaluationState as? AiTaskState.Success)?.data
    val evalById = remember(evalList) { evalList?.associateBy { it.questionId }.orEmpty() }
    val isSubmitted = evalList != null

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(test.title, style = MaterialTheme.typography.titleLarge)
                    Text("${test.syllabusScope} • ${test.questions.size} Questions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = onReset) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Test")
                }
            }
        }

        if (isSubmitted && evalList != null) {
            val earned = evalList.sumOf { it.awardedMarks }
            val total = evalList.sumOf { it.maxMarks }.coerceAtLeast(1)
            val pct = (earned * 100) / total
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp))
                        Column {
                            Text("Test Result: $earned / $total Marks ($pct%)", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Review every question below with detailed teacher explanations.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        itemsIndexed(test.questions, key = { _, q -> q.id }) { index, q ->
            val currentAns = userAnswers[q.id].orEmpty()
            val eval = evalById[q.id]

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Q${index + 1} • ${q.type.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                "${q.marks} Marks",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(q.question, style = MaterialTheme.typography.titleMedium)

                    if (q.type == QuestionType.MCQ || q.type == QuestionType.TRUE_FALSE) {
                        q.options.forEach { option ->
                            val selected = currentAns == option
                            val borderColor = when {
                                isSubmitted && option.equals(q.correctAnswer, true) -> SuccessGreen
                                isSubmitted && selected && !option.equals(q.correctAnswer, true) -> DangerRed
                                selected -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outline
                            }
                            Surface(
                                onClick = { if (!isSubmitted) userAnswers[q.id] = option },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.background,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    } else {
                        if (q.type == QuestionType.MATCH_FOLLOWING && q.matchPairs.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Column A  <->  Column B (shuffled choices)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    val shuffledRight = remember(q.id) { q.matchPairs.map { it.right }.shuffled() }
                                    q.matchPairs.forEachIndexed { idx, pair ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${idx + 1}. ${pair.left}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                            Text("${('A' + idx)}. ${shuffledRight.getOrNull(idx).orEmpty()}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = currentAns,
                            onValueChange = { if (!isSubmitted) userAnswers[q.id] = it },
                            enabled = !isSubmitted,
                            label = {
                                Text(
                                    when (q.type) {
                                        QuestionType.ONE_WORD -> "Enter one-word answer"
                                        QuestionType.FILL_BLANK -> "Fill in the blank"
                                        QuestionType.MATCH_FOLLOWING -> "Enter pairs (e.g. 1-B, 2-A, ...)"
                                        else -> "Write your answer (${q.marks} marks)"
                                    }
                                )
                            },
                            minLines = if (q.marks >= 2) 3 else 1,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Show evaluation ONLY after submission!
                    if (eval != null) {
                        Surface(
                            color = if (eval.isCorrect) SuccessGreen.copy(alpha = 0.10f) else DangerRed.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        imageVector = if (eval.isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = if (eval.isCorrect) SuccessGreen else DangerRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        "Score: ${eval.awardedMarks}/${eval.maxMarks}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (eval.isCorrect) SuccessGreen else DangerRed
                                    )
                                }
                                Text("Model Answer: ${q.correctAnswer}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(eval.feedback, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        if (!isSubmitted) {
            item {
                Button(
                    onClick = onSubmit,
                    enabled = evaluationState !is AiTaskState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_test_button")
                ) {
                    if (evaluationState is AiTaskState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Checking Answers...")
                    } else {
                        Text("Submit & Check Answers")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizCompetitionPlayer(
    test: GeneratedTest,
    timerSecondsPerQuestion: Int,
    difficulty: DifficultyLevel,
    language: StudyLanguage,
    evaluationState: AiTaskState<List<QuestionEvaluation>>,
    viewModel: StudyViewModel,
    onReset: () -> Unit
) {
    var currentIndex by remember(test) { mutableIntStateOf(0) }
    val answers = remember(test) { mutableStateMapOf<String, String>() }
    var lockedCurrent by remember(test, currentIndex) { mutableStateOf(false) }
    var remainingTime by remember(test, currentIndex) { mutableIntStateOf(timerSecondsPerQuestion) }
    var startTimeMs by remember(test) { mutableStateOf(System.currentTimeMillis()) }
    var quizCompleted by remember(test) { mutableStateOf(false) }

    val question = test.questions.getOrNull(currentIndex)

    LaunchedEffect(currentIndex, lockedCurrent, quizCompleted, timerSecondsPerQuestion) {
        if (!quizCompleted && !lockedCurrent && timerSecondsPerQuestion > 0) {
            remainingTime = timerSecondsPerQuestion
            while (remainingTime > 0 && !lockedCurrent) {
                delay(1000L)
                remainingTime -= 1
            }
            if (remainingTime == 0 && !lockedCurrent && question != null) {
                answers[question.id] = answers[question.id].orEmpty()
                lockedCurrent = true
            }
        }
    }

    if (quizCompleted) {
        val correctTotal = test.questions.count { q -> answers[q.id].orEmpty().equals(q.correctAnswer, true) }
        val pct = if (test.questions.isNotEmpty()) (correctTotal * 100) / test.questions.size else 0
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("Quiz Complete!", style = MaterialTheme.typography.headlineSmall)
                        Text("Score: $correctTotal / ${test.questions.size} ($pct%)", style = MaterialTheme.typography.titleLarge)
                        Text("Difficulty: ${difficulty.label} • Saved to Progress Report", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = onReset) { Text("Play Another Quiz") }
                    }
                }
            }

            itemsIndexed(test.questions) { idx, q ->
                val userChoice = answers[q.id].orEmpty()
                val right = userChoice.equals(q.correctAnswer, true)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Q${idx + 1}: ${q.question}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Your answer: ${userChoice.ifBlank { "(Timed out)" }}",
                            color = if (right) SuccessGreen else DangerRed,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text("Correct: ${q.correctAnswer}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Text(q.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        return
    }

    if (question == null) return

    val selectedOption = answers[question.id]
    val liveScore = test.questions.count { q -> answers[q.id].orEmpty().equals(q.correctAnswer, true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Question ${currentIndex + 1} / ${test.questions.size}", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                    Text("Score: $liveScore", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
                if (timerSecondsPerQuestion > 0) {
                    Surface(
                        color = if (remainingTime <= 5) DangerRed.copy(alpha = 0.18f) else MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${remainingTime}s", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        LinearProgressIndicator(
            progress = { (currentIndex + 1).toFloat() / test.questions.size.coerceAtLeast(1).toFloat() },
            modifier = Modifier.fillMaxWidth().height(8.dp)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(question.question, style = MaterialTheme.typography.titleLarge)

                question.options.forEach { option ->
                    val isPicked = selectedOption == option
                    val isCorrectOption = option.equals(question.correctAnswer, true)
                    val borderColor = when {
                        lockedCurrent && isCorrectOption -> SuccessGreen
                        lockedCurrent && isPicked && !isCorrectOption -> DangerRed
                        isPicked -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outline
                    }
                    Surface(
                        onClick = {
                            if (!lockedCurrent) {
                                answers[question.id] = option
                                lockedCurrent = true
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(if (isPicked || (lockedCurrent && isCorrectOption)) 2.dp else 1.dp, borderColor),
                        color = when {
                            lockedCurrent && isCorrectOption -> SuccessGreen.copy(alpha = 0.12f)
                            lockedCurrent && isPicked && !isCorrectOption -> DangerRed.copy(alpha = 0.12f)
                            else -> MaterialTheme.colorScheme.background
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(option, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(14.dp))
                    }
                }

                if (lockedCurrent) {
                    val isRight = selectedOption.orEmpty().equals(question.correctAnswer, true)
                    Surface(
                        color = if (isRight) SuccessGreen.copy(alpha = 0.12f) else DangerRed.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                if (isRight) "Correct!" else "Incorrect — Answer: ${question.correctAnswer}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isRight) SuccessGreen else DangerRed
                            )
                            Text(question.explanation, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Button(
                        onClick = {
                            if (currentIndex + 1 < test.questions.size) {
                                currentIndex += 1
                                lockedCurrent = false
                            } else {
                                quizCompleted = true
                                val duration = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(1)
                                viewModel.submitAndGradeTest(
                                    test = test,
                                    userAnswers = answers.toMap(),
                                    mode = TestMode.QUIZ_COMPETITION,
                                    difficulty = difficulty,
                                    durationSeconds = duration,
                                    language = language
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (currentIndex + 1 < test.questions.size) "Next Question" else "Finish & Save Score")
                    }
                }
            }
        }
    }
}
