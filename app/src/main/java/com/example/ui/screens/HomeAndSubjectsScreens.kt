package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SmartNote
import com.example.data.StudentProfile
import com.example.data.StudyMaterial
import com.example.data.StudyTask
import com.example.data.Subject
import com.example.data.TestAttempt
import com.example.data.UiState
import com.example.ui.StudyViewModel
import com.example.ui.navigation.EmptyStudyStateCard
import com.example.ui.navigation.StudySection

@Composable
fun HomeScreen(
    profile: StudentProfile,
    subjectsState: UiState<List<Subject>>,
    materialsState: UiState<List<StudyMaterial>>,
    notesState: UiState<List<SmartNote>>,
    attemptsState: UiState<List<TestAttempt>>,
    tasksState: UiState<List<StudyTask>>,
    viewModel: StudyViewModel,
    onNavigate: (StudySection) -> Unit
) {
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val materials = (materialsState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()

    var searchQuery by remember { mutableStateOf("") }

    val matchingMaterials = remember(searchQuery, materials) {
        if (searchQuery.isBlank()) emptyList()
        else materials.filter {
            it.title.contains(searchQuery, true) ||
                it.subjectName.contains(searchQuery, true) ||
                it.chapterTitle.contains(searchQuery, true) ||
                it.extractedSummary.contains(searchQuery, true)
        }
    }

    val matchingNotes = remember(searchQuery, notes) {
        if (searchQuery.isBlank()) emptyList()
        else notes.filter {
            it.title.contains(searchQuery, true) ||
                it.subjectName.contains(searchQuery, true) ||
                it.content.contains(searchQuery, true)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Banner
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.height(195.dp).fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_study_banner),
                            contentDescription = "Study desk illustration",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xE60F1F38),
                                            Color(0x990F1F38),
                                            Color(0x330F1F38)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = Color(0x33FFFFFF),
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    text = "${profile.studentClass} • ${profile.board} • ${profile.preferredLanguage}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Welcome back, ${profile.displayName.substringBefore(" ")}!",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "${materials.size} lessons saved • ${attempts.size} tests completed",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                            Button(
                                onClick = { onNavigate(StudySection.UPLOAD) },
                                modifier = Modifier.testTag("hero_upload_button")
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Scan Page or Notes")
                            }
                        }
                    }
                }
            }

            // Search Previous Lessons & Notes
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search previous lessons, chapters, or notes...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                )
            }

            if (searchQuery.isNotBlank()) {
                item {
                    Text(
                        text = "Search Results (${matchingMaterials.size + matchingNotes.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (matchingMaterials.isEmpty() && matchingNotes.isEmpty()) {
                    item {
                        EmptyStudyStateCard(
                            icon = Icons.Rounded.Search,
                            title = "No matching lessons or notes",
                            subtitle = "Try another keyword or upload a new textbook page."
                        )
                    }
                } else {
                    items(matchingMaterials.take(5), key = { "search_mat_${it.id}" }) { mat ->
                        Card(
                            onClick = { onNavigate(StudySection.SUBJECTS) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text("${mat.subjectName} • ${mat.chapterTitle}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(mat.title, style = MaterialTheme.typography.titleSmall)
                                Text(mat.extractedSummary, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    items(matchingNotes.take(5), key = { "search_note_${it.id}" }) { note ->
                        Card(
                            onClick = { onNavigate(StudySection.NOTES) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text("Note • ${note.subjectName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                Text(note.title, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }

            // Quick Study Action Grid
            item {
                Text(
                    text = "Study Tools",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionCard(
                            title = "AI Photo Learning",
                            subtitle = "OCR & step-by-step teaching",
                            icon = Icons.Rounded.CameraAlt,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            onClick = { onNavigate(StudySection.UPLOAD) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionCard(
                            title = "Personal AI Teacher",
                            subtitle = "Ask doubts by text or voice",
                            icon = Icons.Rounded.Psychology,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = { onNavigate(StudySection.TEACHER) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        QuickActionCard(
                            title = "Tests & Quiz Battle",
                            subtitle = "MCQs, 2/3/5-mark & timer",
                            icon = Icons.Rounded.Quiz,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            onClick = { onNavigate(StudySection.TESTS) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionCard(
                            title = "Exam Prep Mode",
                            subtitle = "Board answers & revision plan",
                            icon = Icons.Rounded.School,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            onClick = { onNavigate(StudySection.EXAM_PREP) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Strip to Planner, Notes, Progress
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = { onNavigate(StudySection.NOTES) },
                        label = { Text("Smart Notes (${notes.size})") },
                        leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    AssistChip(
                        onClick = { onNavigate(StudySection.PLANNER) },
                        label = { Text("Planner") },
                        leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    AssistChip(
                        onClick = { onNavigate(StudySection.PROGRESS) },
                        label = { Text("Progress") },
                        leadingIcon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }
            }

            // Today's Study Planner Preview
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Upcoming Study Plan", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { onNavigate(StudySection.PLANNER) }) {
                        Text("See all")
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (tasks.isEmpty()) {
                item {
                    EmptyStudyStateCard(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Plan your study day",
                        subtitle = "Create daily timetable slots, exam countdowns, and revision goals.",
                        actionLabel = "Open Study Planner",
                        onAction = { onNavigate(StudySection.PLANNER) }
                    )
                }
            } else {
                items(tasks.take(3), key = { it.id }) { task ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = task.completed,
                                onCheckedChange = { viewModel.toggleStudyTask(task) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${task.subjectName} • ${task.scheduledDate} ${task.scheduledTime} (${task.durationMinutes}m)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Subjects Summary
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("My Subjects", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { onNavigate(StudySection.SUBJECTS) }) {
                        Text("Manage")
                    }
                }
            }

            items(subjects.take(4), key = { "home_subj_${it.id}" }) { subj ->
                val progress = if (subj.totalChapters > 0) subj.completedChapters.toFloat() / subj.totalChapters.toFloat() else 0f
                Card(
                    onClick = { onNavigate(StudySection.SUBJECTS) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(subj.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${subj.completedChapters}/${subj.totalChapters} chapters",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectsScreen(
    subjectsState: UiState<List<Subject>>,
    materialsState: UiState<List<StudyMaterial>>,
    viewModel: StudyViewModel,
    onNavigate: (StudySection) -> Unit
) {
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val materials = (materialsState as? UiState.Success)?.data.orEmpty()
    var selectedSubjectFilter by remember { mutableStateOf<String?>(null) }
    var searchLesson by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var expandedMaterial by remember { mutableStateOf<StudyMaterial?>(null) }

    val filteredMaterials = remember(materials, selectedSubjectFilter, searchLesson) {
        materials.filter { m ->
            val matchesSubj = selectedSubjectFilter == null || m.subjectName.equals(selectedSubjectFilter, true)
            val matchesQuery = searchLesson.isBlank() ||
                m.title.contains(searchLesson, true) ||
                m.chapterTitle.contains(searchLesson, true) ||
                m.extractedSummary.contains(searchLesson, true)
            matchesSubj && matchesQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_subject_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add subject")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text("Your Subjects", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Track chapter completion and browse all saved AI lessons by subject.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items(subjects, key = { it.id }) { subject ->
                    val countMaterials = materials.count { it.subjectName.equals(subject.name, true) }
                    val progress = if (subject.totalChapters > 0) subject.completedChapters.toFloat() / subject.totalChapters.toFloat() else 0f
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedSubjectFilter = if (selectedSubjectFilter == subject.name) null else subject.name
                            }
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Column {
                                        Text(subject.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "$countMaterials saved lessons • Target: ${subject.targetGrade ?: "A+"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { viewModel.deleteSubject(subject.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete subject", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Completed: ${subject.completedChapters} / ${subject.totalChapters} chapters",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = {
                                        viewModel.updateSubjectProgress(subject, (subject.completedChapters - 1).toInt())
                                    }) { Text("-1") }
                                    TextButton(onClick = {
                                        viewModel.updateSubjectProgress(subject, (subject.completedChapters + 1).toInt())
                                    }) { Text("+1 Chapter") }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Saved Study Materials & Lessons", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = searchLesson,
                        onValueChange = { searchLesson = it },
                        placeholder = { Text("Search saved lessons...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedSubjectFilter == null,
                            onClick = { selectedSubjectFilter = null },
                            label = { Text("All") }
                        )
                        subjects.forEach { subj ->
                            FilterChip(
                                selected = selectedSubjectFilter == subj.name,
                                onClick = { selectedSubjectFilter = subj.name },
                                label = { Text(subj.name) }
                            )
                        }
                    }
                }

                if (filteredMaterials.isEmpty()) {
                    item {
                        EmptyStudyStateCard(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "No saved lessons here yet",
                            subtitle = "Upload a photo of a textbook page or notes to build your personal chapter library.",
                            actionLabel = "Upload Material",
                            onAction = { onNavigate(StudySection.UPLOAD) }
                        )
                    }
                } else {
                    items(filteredMaterials, key = { it.id }) { mat ->
                        Card(
                            onClick = { expandedMaterial = mat },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${mat.subjectName} • ${mat.language}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row {
                                        IconButton(onClick = { viewModel.toggleMaterialCompleted(mat) }) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "Mark completed",
                                                tint = if (mat.completed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteMaterial(mat.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete material")
                                        }
                                    }
                                }
                                Text(mat.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    mat.extractedSummary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var chapters by remember { mutableIntStateOf(12) }
        var targetGrade by remember { mutableStateOf("A+") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add New Subject") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Subject Name (e.g. Physics)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = chapters.toString(),
                        onValueChange = { chapters = it.toIntOrNull()?.coerceIn(1, 100) ?: 10 },
                        label = { Text("Total Chapters") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = targetGrade,
                        onValueChange = { targetGrade = it },
                        label = { Text("Target Grade") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            viewModel.addSubject(name, "#1D3557", "book", chapters, targetGrade)
                            showAddDialog = false
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    expandedMaterial?.let { mat ->
        AlertDialog(
            onDismissRequest = { expandedMaterial = null },
            title = { Text(mat.title) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${mat.subjectName} • ${mat.chapterTitle}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text("Summary", style = MaterialTheme.typography.titleSmall)
                    Text(mat.extractedSummary, style = MaterialTheme.typography.bodyMedium)
                    Text("Step-by-Step Teacher Lesson", style = MaterialTheme.typography.titleSmall)
                    Text(mat.stepByStepLesson, style = MaterialTheme.typography.bodyMedium)
                    if (mat.importantPoints.isNotEmpty()) {
                        Text("Important Points", style = MaterialTheme.typography.titleSmall)
                        mat.importantPoints.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (mat.formulasAndTerms.isNotEmpty()) {
                        Text("Formulas & Key Terms", style = MaterialTheme.typography.titleSmall)
                        mat.formulasAndTerms.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { expandedMaterial = null }) { Text("Close") }
            }
        )
    }
}
