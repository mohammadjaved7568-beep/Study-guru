package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiTaskState
import com.example.data.ExplanationLength
import com.example.data.MaterialSourceType
import com.example.data.StudentProfile
import com.example.data.StudyLanguage
import com.example.data.StudyMaterial
import com.example.data.Subject
import com.example.data.TeacherMessage
import com.example.data.UiState
import com.example.ui.StudyViewModel
import com.example.ui.navigation.EmptyStudyStateCard
import com.example.ui.navigation.ErrorBanner
import com.example.ui.navigation.StudySection
import com.example.util.BitmapUtils
import com.example.util.StudyTtsController
import com.example.util.VoiceDoubtListener

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadMaterialScreen(
    profile: StudentProfile,
    subjectsState: UiState<List<Subject>>,
    viewModel: StudyViewModel,
    ttsController: StudyTtsController,
    onNavigate: (StudySection) -> Unit
) {
    val context = LocalContext.current
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val analysisState by viewModel.materialAnalysisState.collectAsStateWithLifecycle()
    val diagramState by viewModel.diagramState.collectAsStateWithLifecycle()

    var selectedSubjectName by remember(subjects) {
        mutableStateOf(subjects.firstOrNull()?.name ?: "Science")
    }
    var chapterTitle by remember { mutableStateOf("") }
    var pastedText by remember { mutableStateOf("") }
    var sourceType by remember { mutableStateOf(MaterialSourceType.PHOTO) }
    var language by remember(profile.preferredLanguage) {
        mutableStateOf(StudyLanguage.fromRaw(profile.preferredLanguage))
    }
    var length by remember(profile.explanationLength) {
        mutableStateOf(ExplanationLength.fromRaw(profile.explanationLength))
    }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedBitmap = BitmapUtils.decodeAndScaleFromUri(context, uri, 1440)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            selectedBitmap = BitmapUtils.decodeAndScaleFromUri(context, uri, 1440)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("AI Photo Learning & OCR", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Upload textbook pages, handwritten notes, or question papers. StudyGuru reads every detail and teaches you step by step.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Image Upload Card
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
                        if (selectedBitmap != null) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Image(
                                    bitmap = selectedBitmap!!.asImageBitmap(),
                                    contentDescription = "Selected study material photo",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                IconButton(
                                    onClick = { selectedBitmap = null },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove photo")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pick_photo_button")
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery")
                            }
                            OutlinedButton(
                                onClick = {
                                    val uri = BitmapUtils.createTempCameraUri(context)
                                    pendingCameraUri = uri
                                    cameraLauncher.launch(uri)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("take_photo_button")
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Camera")
                            }
                        }

                        Text("Material Type", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MaterialSourceType.entries.forEach { type ->
                                FilterChip(
                                    selected = sourceType == type,
                                    onClick = { sourceType = type },
                                    label = { Text(type.label) }
                                )
                            }
                        }

                        Text("Subject", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val names = if (subjects.isEmpty()) listOf("Mathematics", "Science", "English", "Social Studies")
                            else subjects.map { it.name }
                            names.forEach { name ->
                                FilterChip(
                                    selected = selectedSubjectName == name,
                                    onClick = { selectedSubjectName = name },
                                    label = { Text(name) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = chapterTitle,
                            onValueChange = { chapterTitle = it },
                            label = { Text("Chapter / Topic Name (e.g. Quadratic Equations)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = pastedText,
                            onValueChange = { pastedText = it },
                            label = { Text("Or type / paste notes & questions here") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upload_pasted_text_input")
                        )

                        Text("Teaching Language", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudyLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = language == lang,
                                    onClick = { language = lang },
                                    label = { Text(lang.label) }
                                )
                            }
                        }

                        Text("Explanation Depth", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExplanationLength.entries.forEach { len ->
                                FilterChip(
                                    selected = length == len,
                                    onClick = { length = len },
                                    label = { Text(len.label) }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val matchedSubject = subjects.firstOrNull { it.name == selectedSubjectName }
                                viewModel.analyzeAndSaveMaterial(
                                    bitmap = selectedBitmap,
                                    pastedText = pastedText,
                                    subject = matchedSubject,
                                    subjectName = selectedSubjectName,
                                    chapterTitle = chapterTitle.ifBlank { "Uploaded Lesson" },
                                    sourceType = sourceType,
                                    language = language,
                                    length = length
                                )
                            },
                            enabled = analysisState !is AiTaskState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("analyze_material_button")
                        ) {
                            if (analysisState is AiTaskState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Reading & Teaching...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Understand & Teach Me")
                            }
                        }
                    }
                }
            }

            // Analysis Output
            when (val state = analysisState) {
                is AiTaskState.Error -> {
                    item { ErrorBanner(message = state.message, onDismiss = { viewModel.resetMaterialAnalysis() }) }
                }
                is AiTaskState.Success -> {
                    val result = state.data
                    if (!result.imageClear) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                    Column {
                                        Text("Clearer Photo Needed", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            result.clarityMessage.ifBlank {
                                                "This image looks slightly blurry or hard to read. Please upload a brighter, sharper photo so I never miss or guess any details."
                                            },
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            result.suggestedTitle,
                                            style = MaterialTheme.typography.headlineSmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (profile.ttsEnabled) {
                                            IconButton(onClick = {
                                                ttsController.speak(result.stepByStepLesson, language)
                                            }) {
                                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Read lesson aloud")
                                            }
                                            IconButton(onClick = { ttsController.stop() }) {
                                                Icon(Icons.Rounded.Stop, contentDescription = "Stop reading")
                                            }
                                        }
                                    }

                                    Text("Extracted Complete Summary", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(result.extractedSummary, style = MaterialTheme.typography.bodyMedium)

                                    Text("Step-by-Step Teacher Explanation", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(result.stepByStepLesson, style = MaterialTheme.typography.bodyLarge)

                                    if (result.importantPoints.isNotEmpty()) {
                                        Text("Important Exam Points", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                                        result.importantPoints.forEach { pt ->
                                            Text("• $pt", style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }

                                    if (result.realLifeExamples.isNotEmpty()) {
                                        Text("Real-Life Examples", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                                        result.realLifeExamples.forEach { ex ->
                                            Text("• $ex", style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }

                                    if (result.formulasAndTerms.isNotEmpty()) {
                                        Text("Formulas & Key Terms", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                        result.formulasAndTerms.forEach { f ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = f,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (result.diagramGuide.isNotBlank()) {
                                        Text("Labelled Diagram Breakdown", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = result.diagramGuide,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }

                                    // Scientific Diagram Image Generator + Next Steps
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilledTonalButton(
                                            onClick = {
                                                viewModel.generateDiagram(selectedSubjectName, result.suggestedTitle)
                                            },
                                            enabled = diagramState !is AiTaskState.Loading,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("AI Diagram")
                                        }
                                        OutlinedButton(
                                            onClick = { onNavigate(StudySection.NOTES) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Smart Notes")
                                        }
                                        OutlinedButton(
                                            onClick = { onNavigate(StudySection.TESTS) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Test Me")
                                        }
                                    }

                                    when (val dState = diagramState) {
                                        is AiTaskState.Loading -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.padding(top = 6.dp)
                                            ) {
                                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                                Text("Generating labelled scientific illustration (30-60s)...", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        is AiTaskState.Success -> {
                                            Image(
                                                bitmap = dState.data.asImageBitmap(),
                                                contentDescription = "AI generated scientific diagram",
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(240.dp)
                                                    .clip(RoundedCornerShape(14.dp)),
                                                contentScale = ContentScale.Fit
                                            )
                                        }
                                        is AiTaskState.Error -> {
                                            ErrorBanner(message = dState.message)
                                        }
                                        else -> {}
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {}
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiTeacherScreen(
    profile: StudentProfile,
    subjectsState: UiState<List<Subject>>,
    materialsState: UiState<List<StudyMaterial>>,
    viewModel: StudyViewModel,
    ttsController: StudyTtsController
) {
    val context = LocalContext.current
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val materials = (materialsState as? UiState.Success)?.data.orEmpty()
    val chatState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val streamingText by viewModel.teacherStreamingText.collectAsStateWithLifecycle()
    val isThinking by viewModel.isTeacherThinking.collectAsStateWithLifecycle()
    val teacherError by viewModel.teacherError.collectAsStateWithLifecycle()

    val messages = (chatState as? UiState.Success)?.data.orEmpty()

    var questionInput by remember { mutableStateOf("") }
    var selectedSubject by remember(subjects) { mutableStateOf(subjects.firstOrNull()?.name ?: "General") }
    var language by remember(profile.preferredLanguage) { mutableStateOf(StudyLanguage.fromRaw(profile.preferredLanguage)) }
    var length by remember(profile.explanationLength) { mutableStateOf(ExplanationLength.fromRaw(profile.explanationLength)) }
    var selectedMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var attachmentBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isListeningVoice by remember { mutableStateOf(false) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachmentBitmap = BitmapUtils.decodeAndScaleFromUri(context, uri, 1280)
        }
    }

    val voiceListener = remember(context) {
        VoiceDoubtListener(
            context = context,
            onResult = { spoken ->
                questionInput = if (questionInput.isBlank()) spoken else "$questionInput $spoken"
            },
            onError = { msg -> voiceError = msg },
            onListeningChanged = { active -> isListeningVoice = active }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceListener.startListening(language)
        } else {
            voiceError = "Microphone permission is needed for voice doubts. You can still type your question."
        }
    }

    DisposableEffect(Unit) {
        onDispose { voiceListener.stop() }
    }

    LaunchedEffect(messages.size, streamingText) {
        val total = messages.size + (if (streamingText != null) 1 else 0)
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Teacher Controls Bar
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Personal AI Teacher (${profile.studentClass})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { viewModel.clearTeacherChat() }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudyLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = { Text(lang.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                    ExplanationLength.entries.forEach { len ->
                        FilterChip(
                            selected = length == len,
                            onClick = { length = len },
                            label = { Text(len.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                if (materials.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedMaterial == null,
                            onClick = { selectedMaterial = null },
                            label = { Text("All Topics") }
                        )
                        materials.take(3).forEach { mat ->
                            FilterChip(
                                selected = selectedMaterial?.id == mat.id,
                                onClick = {
                                    selectedMaterial = mat
                                    selectedSubject = mat.subjectName
                                },
                                label = { Text(mat.chapterTitle.take(18)) }
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (teacherError != null) {
            ErrorBanner(message = teacherError.orEmpty(), onDismiss = { viewModel.clearTeacherError() })
            Spacer(Modifier.height(6.dp))
        }
        if (voiceError != null) {
            ErrorBanner(message = voiceError.orEmpty(), onDismiss = { voiceError = null })
            Spacer(Modifier.height(6.dp))
        }

        // Chat Feed
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            if (messages.isEmpty() && streamingText == null) {
                item {
                    EmptyStudyStateCard(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Ask Any Doubt, Anytime",
                        subtitle = "Your AI teacher explains hard concepts in easy words, gives real-life examples, solves question photos, and re-explains until you master it."
                    )
                }
            }

            items(messages, key = { it.id }) { msg ->
                TeacherBubble(
                    message = msg,
                    ttsEnabled = profile.ttsEnabled,
                    onSpeak = { ttsController.speak(msg.text, StudyLanguage.fromRaw(msg.language)) },
                    onStopSpeak = { ttsController.stop() }
                )
            }

            if (streamingText != null) {
                item(key = "streaming_teacher") {
                    TeacherBubble(
                        message = TeacherMessage(
                            role = "teacher",
                            text = streamingText.orEmpty().ifBlank { "Thinking step by step..." },
                            language = language.name
                        ),
                        ttsEnabled = false,
                        onSpeak = {},
                        onStopSpeak = {}
                    )
                }
            }
        }

        // Quick Student Prompts
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            listOf(
                "Explain again in simpler words",
                "Give a real-life example",
                "Explain formula step by step"
            ).forEach { quickPrompt ->
                AssistChip(
                    onClick = {
                        viewModel.askTeacher(
                            question = quickPrompt,
                            attachment = null,
                            subjectName = selectedSubject,
                            language = language,
                            length = length,
                            materialContext = selectedMaterial?.stepByStepLesson
                        )
                    },
                    enabled = !isThinking,
                    label = { Text(quickPrompt, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        // Attachment Preview
        if (attachmentBitmap != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Image(
                    bitmap = attachmentBitmap!!.asImageBitmap(),
                    contentDescription = "Question photo attached",
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(8.dp))
                Text("Question image attached", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { attachmentBitmap = null }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove attachment")
                }
            }
        }

        // Input Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.testTag("teacher_attach_photo")
            ) {
                Icon(Icons.Rounded.Image, contentDescription = "Attach question image")
            }

            IconButton(
                onClick = {
                    if (isListeningVoice) {
                        voiceListener.stop()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) voiceListener.startListening(language)
                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier.testTag("teacher_voice_button")
            ) {
                Icon(
                    imageVector = if (isListeningVoice) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = "Ask by voice",
                    tint = if (isListeningVoice) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            OutlinedTextField(
                value = questionInput,
                onValueChange = { questionInput = it },
                placeholder = { Text(if (isListeningVoice) "Listening..." else "Ask your doubt...") },
                maxLines = 3,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("teacher_question_input")
            )

            IconButton(
                onClick = {
                    val q = questionInput
                    val img = attachmentBitmap
                    questionInput = ""
                    attachmentBitmap = null
                    viewModel.askTeacher(
                        question = q,
                        attachment = img,
                        subjectName = selectedSubject,
                        language = language,
                        length = length,
                        materialContext = selectedMaterial?.let { "${it.title}\n${it.extractedSummary}\n${it.stepByStepLesson}" }
                    )
                },
                enabled = !isThinking && (questionInput.isNotBlank() || attachmentBitmap != null),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .testTag("teacher_send_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send doubt",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun TeacherBubble(
    message: TeacherMessage,
    ttsEnabled: Boolean,
    onSpeak: () -> Unit,
    onStopSpeak: () -> Unit
) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            contentColor = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            tonalElevation = if (isUser) 0.dp else 2.dp,
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "StudyGuru Teacher",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (ttsEnabled) {
                            Row {
                                IconButton(onClick = onSpeak, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Read aloud", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = onStopSpeak, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Stop, contentDescription = "Stop reading", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                if (message.hasAttachment) {
                    Text(
                        "[Photo Attached]",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.secondary
                    )
                }
                Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
