package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiTaskState
import com.example.data.FlashcardItem
import com.example.data.NoteType
import com.example.data.SmartNote
import com.example.data.StudentProfile
import com.example.data.StudyLanguage
import com.example.data.StudyMaterial
import com.example.data.Subject
import com.example.data.UiState
import com.example.ui.StudyViewModel
import com.example.ui.navigation.EmptyStudyStateCard
import com.example.ui.navigation.ErrorBanner
import com.example.util.FlashcardJsonCodec
import com.example.util.StudyTtsController

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamPrepScreen(
    profile: StudentProfile,
    subjectsState: UiState<List<Subject>>,
    materialsState: UiState<List<StudyMaterial>>,
    viewModel: StudyViewModel,
    ttsController: StudyTtsController
) {
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val materials = (materialsState as? UiState.Success)?.data.orEmpty()
    val examPrepState by viewModel.examPrepState.collectAsStateWithLifecycle()

    var subjectName by remember(subjects) { mutableStateOf(subjects.firstOrNull()?.name ?: "Science") }
    var chapterTitle by remember { mutableStateOf("Full Chapter Revision") }
    var selectedMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var extraSyllabus by remember { mutableStateOf("") }
    val language = StudyLanguage.fromRaw(profile.preferredLanguage)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Exam Preparation Mode", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Get important topics, board-style model answers with marking schemes, model question papers, and last-minute revision plans.",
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
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                            Text("Use Uploaded Material / Syllabus", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = selectedMaterial == null,
                                    onClick = { selectedMaterial = null },
                                    label = { Text("Custom Syllabus") }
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
                            label = { Text("Chapter or Exam Scope") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = extraSyllabus,
                            onValueChange = { extraSyllabus = it },
                            label = { Text("Paste syllabus topics or focus areas (optional)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                viewModel.generateExamPrep(
                                    subjectName = subjectName,
                                    chapterTitle = chapterTitle,
                                    language = language,
                                    sourceMaterial = selectedMaterial,
                                    extraSyllabusNotes = extraSyllabus
                                )
                            },
                            enabled = examPrepState !is AiTaskState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("generate_exam_prep_button")
                        ) {
                            if (examPrepState is AiTaskState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Building Exam Pack...")
                            } else {
                                Icon(Icons.Rounded.School, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Generate Exam Prep Pack")
                            }
                        }
                    }
                }
            }

            when (val state = examPrepState) {
                is AiTaskState.Error -> {
                    item { ErrorBanner(message = state.message) }
                }
                is AiTaskState.Success -> {
                    val pack = state.data
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${pack.subjectName}: ${pack.chapterTitle}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            FilledTonalButton(onClick = { viewModel.saveExamRevisionToNotes(pack) }) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Notes")
                            }
                        }
                    }

                    // Important Topics
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("High-Weightage Exam Topics", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    pack.importantTopics.forEach { topic ->
                                        AssistChip(onClick = {}, label = { Text(topic) })
                                    }
                                }
                            }
                        }
                    }

                    // Revision Notes & Last Minute Plan
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Chapter Revision Notes", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                                    if (profile.ttsEnabled) {
                                        IconButton(onClick = { ttsController.speak(pack.revisionNotes, language) }) {
                                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Read revision notes")
                                        }
                                    }
                                }
                                Text(pack.revisionNotes, style = MaterialTheme.typography.bodyMedium)

                                Text("Last-Minute Revision Plan", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary)
                                pack.lastMinutePlan.forEachIndexed { i, step ->
                                    Text("${i + 1}. $step", style = MaterialTheme.typography.bodyMedium)
                                }

                                if (pack.modelPaperOutline.isNotBlank()) {
                                    Text("Model Question Paper Blueprint", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(pack.modelPaperOutline, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Important Exam Questions with Marks & Board Writing Answers
                    item {
                        Text("Important Exam Questions (Board Format Answers)", style = MaterialTheme.typography.titleLarge)
                    }
                    items(pack.importantQuestions) { q ->
                        var expanded by remember { mutableStateOf(false) }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded = !expanded }
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            "${q.marks} Marks • ${q.questionCategory}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = "Toggle answer"
                                    )
                                }
                                Text(q.question, style = MaterialTheme.typography.titleSmall)
                                AnimatedVisibility(visible = expanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text("School Exam Writing Format:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                                Text(q.boardModelAnswer, style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                        if (q.markingPoints.isNotEmpty()) {
                                            Text("Marking Key Points:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                            q.markingPoints.forEach { mp ->
                                                Text("✓ $mp", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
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
fun NotesScreen(
    profile: StudentProfile,
    subjectsState: UiState<List<Subject>>,
    materialsState: UiState<List<StudyMaterial>>,
    notesState: UiState<List<SmartNote>>,
    viewModel: StudyViewModel,
    ttsController: StudyTtsController
) {
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val materials = (materialsState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val noteGenState by viewModel.noteGenState.collectAsStateWithLifecycle()

    var subjectName by remember(subjects) { mutableStateOf(subjects.firstOrNull()?.name ?: "Science") }
    var chapterTitle by remember { mutableStateOf("Chapter Summary") }
    var noteType by remember { mutableStateOf(NoteType.SHORT_NOTES) }
    var handwritingFriendly by remember { mutableStateOf(true) }
    var selectedMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var customTopicText by remember { mutableStateOf("") }
    var searchNoteQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf<NoteType?>(null) }
    var activeFlashcardNote by remember { mutableStateOf<SmartNote?>(null) }
    var activeReadNote by remember { mutableStateOf<SmartNote?>(null) }

    val language = StudyLanguage.fromRaw(profile.preferredLanguage)

    val filteredNotes = remember(notes, searchNoteQuery, filterType) {
        notes.filter { n ->
            val matchType = filterType == null || n.noteType == filterType?.name
            val matchQ = searchNoteQuery.isBlank() ||
                n.title.contains(searchNoteQuery, true) ||
                n.subjectName.contains(searchNoteQuery, true) ||
                n.content.contains(searchNoteQuery, true)
            matchType && matchQ
        }.sortedByDescending { it.pinned }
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
                Text("Smart Notes Maker", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Convert any lesson or topic into crisp short notes, definitions, formulas, flashcards, or handwriting-friendly revision sheets.",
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
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (materials.isNotEmpty()) {
                            Text("Source Material (Optional)", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = selectedMaterial == null,
                                    onClick = { selectedMaterial = null },
                                    label = { Text("Custom Topic") }
                                )
                                materials.take(4).forEach { mat ->
                                    FilterChip(
                                        selected = selectedMaterial?.id == mat.id,
                                        onClick = {
                                            selectedMaterial = mat
                                            subjectName = mat.subjectName
                                            chapterTitle = mat.chapterTitle
                                        },
                                        label = { Text(mat.title.take(20)) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = chapterTitle,
                            onValueChange = { chapterTitle = it },
                            label = { Text("Chapter / Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = customTopicText,
                            onValueChange = { customTopicText = it },
                            label = { Text("Paste text or describe topic (optional if material selected)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Output Format", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NoteType.entries.forEach { nt ->
                                FilterChip(
                                    selected = noteType == nt,
                                    onClick = { noteType = nt },
                                    label = { Text(nt.label) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Handwriting-Friendly Layout", style = MaterialTheme.typography.titleSmall)
                                Text("Short, neat notebook lines easy to copy by hand", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = handwritingFriendly,
                                onCheckedChange = { handwritingFriendly = it }
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.generateAndSaveSmartNote(
                                    subjectName = subjectName,
                                    chapterTitle = chapterTitle,
                                    noteType = noteType,
                                    language = language,
                                    handwritingFriendly = handwritingFriendly,
                                    sourceMaterial = selectedMaterial,
                                    customText = customTopicText
                                )
                            },
                            enabled = noteGenState !is AiTaskState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("generate_smart_notes_button")
                        ) {
                            if (noteGenState is AiTaskState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Creating Notes...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Generate & Save ${noteType.label}")
                            }
                        }
                    }
                }
            }

            if (noteGenState is AiTaskState.Error) {
                item { ErrorBanner(message = (noteGenState as AiTaskState.Error).message) }
            }

            item {
                Text("My Saved Notes (${filteredNotes.size})", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchNoteQuery,
                    onValueChange = { searchNoteQuery = it },
                    placeholder = { Text("Search saved notes...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = filterType == null,
                        onClick = { filterType = null },
                        label = { Text("All") }
                    )
                    NoteType.entries.forEach { nt ->
                        FilterChip(
                            selected = filterType == nt,
                            onClick = { filterType = nt },
                            label = { Text(nt.label) }
                        )
                    }
                }
            }

            if (filteredNotes.isEmpty()) {
                item {
                    EmptyStudyStateCard(
                        icon = Icons.Rounded.Description,
                        title = "No saved notes yet",
                        subtitle = "Generate short notes, formula sheets, or flashcards above to build your revision library."
                    )
                }
            } else {
                items(filteredNotes, key = { it.id }) { note ->
                    val cards = remember(note.flashcardsJson) { FlashcardJsonCodec.decode(note.flashcardsJson) }
                    Card(
                        onClick = { activeReadNote = note },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        "${note.subjectName} • ${NoteType.fromRaw(note.noteType).label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Row {
                                    if (profile.ttsEnabled) {
                                        IconButton(onClick = { ttsController.speak(note.content, language) }) {
                                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Read note aloud")
                                        }
                                    }
                                    IconButton(onClick = { viewModel.toggleNotePinned(note) }) {
                                        Icon(
                                            Icons.Rounded.PushPin,
                                            contentDescription = "Pin note",
                                            tint = if (note.pinned) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteNote(note.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete note")
                                    }
                                }
                            }
                            Text(note.title, style = MaterialTheme.typography.titleMedium)
                            Text(note.content, maxLines = 4, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (cards.isNotEmpty()) {
                                OutlinedButton(onClick = { activeFlashcardNote = note }) {
                                    Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Study ${cards.size} Flashcards")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeReadNote?.let { note ->
        AlertDialog(
            onDismissRequest = { activeReadNote = null },
            title = { Text(note.title) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Text(
                            "${note.subjectName} • ${NoteType.fromRaw(note.noteType).label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    item { Text(note.content, style = MaterialTheme.typography.bodyMedium) }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeReadNote = null }) { Text("Close") }
            }
        )
    }

    activeFlashcardNote?.let { note ->
        val cards = remember(note) { FlashcardJsonCodec.decode(note.flashcardsJson) }
        FlashcardsDialog(
            title = note.title,
            cards = cards,
            onDismiss = { activeFlashcardNote = null }
        )
    }
}

@Composable
private fun FlashcardsDialog(
    title: String,
    cards: List<FlashcardItem>,
    onDismiss: () -> Unit
) {
    var index by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    val card = cards.getOrNull(index)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$title (${index + 1}/${cards.size})") },
        text = {
            if (card != null) {
                Card(
                    onClick = { flipped = !flipped },
                    colors = CardDefaults.cardColors(
                        containerColor = if (flipped) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                if (flipped) "ANSWER (Tap to flip)" else "QUESTION (Tap to flip)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (flipped) card.back else card.front,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        if (!flipped && card.hint.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text("Hint: ${card.hint}", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        if (index > 0) {
                            index -= 1
                            flipped = false
                        }
                    },
                    enabled = index > 0
                ) { Text("Previous") }
                Button(
                    onClick = {
                        if (index + 1 < cards.size) {
                            index += 1
                            flipped = false
                        } else {
                            onDismiss()
                        }
                    }
                ) { Text(if (index + 1 < cards.size) "Next" else "Done") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
