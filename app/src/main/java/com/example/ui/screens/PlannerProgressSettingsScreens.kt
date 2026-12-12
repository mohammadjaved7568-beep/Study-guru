package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.auth.signOutUser
import com.example.data.ExplanationLength
import com.example.data.StudentProfile
import com.example.data.StudyLanguage
import com.example.data.StudyTask
import com.example.data.Subject
import com.example.data.TaskType
import com.example.data.TestAttempt
import com.example.data.UiState
import com.example.ui.StudyViewModel
import com.example.ui.navigation.EmptyStudyStateCard
import com.example.ui.navigation.StudySection
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.util.ApkExportHelper
import com.example.util.StudyReminderNotifier
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyPlannerScreen(
    tasksState: UiState<List<StudyTask>>,
    subjectsState: UiState<List<Subject>>,
    attemptsState: UiState<List<TestAttempt>>,
    viewModel: StudyViewModel
) {
    val context = LocalContext.current
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()

    var showAddDialog by remember { mutableStateOf(false) }

    val completedCount = tasks.count { it.completed }
    val completionRatio = if (tasks.isNotEmpty()) completedCount.toFloat() / tasks.size.toFloat() else 0f

    val weakSuggestions = remember(attempts) {
        attempts
            .filter { it.accuracyPercent < 70L }
            .flatMap { att -> att.weakTopics.map { att.subjectName to it } }
            .distinct()
            .take(3)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_study_task_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add study plan item")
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
                    Text("Personal Study Planner", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Organize your daily timetable, subject goals, exam dates, reminders, and weak-topic revision.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Daily & Weekly Progress
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Planner Completion", style = MaterialTheme.typography.titleMedium)
                                Text("$completedCount / ${tasks.size} tasks", style = MaterialTheme.typography.labelLarge)
                            }
                            LinearProgressIndicator(
                                progress = { completionRatio.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                            )
                        }
                    }
                }

                // Weak Topic Revision Recommendations
                if (weakSuggestions.isNotEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                    Text("Recommended Weak-Topic Revisions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                weakSuggestions.forEach { (subj, topic) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("$subj: $topic", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        TextButton(onClick = {
                                            viewModel.addStudyTask(
                                                subjectName = subj,
                                                title = "Revise: $topic",
                                                taskType = TaskType.REVISION,
                                                scheduledDate = "Today",
                                                scheduledTime = "18:00",
                                                durationMinutes = 30,
                                                reminderEnabled = true,
                                                notes = "Recommended from Performance Report"
                                            )
                                        }) { Text("Schedule") }
                                    }
                                }
                            }
                        }
                    }
                }

                if (tasks.isEmpty()) {
                    item {
                        EmptyStudyStateCard(
                            icon = Icons.Rounded.CalendarMonth,
                            title = "Your timetable is empty",
                            subtitle = "Tap + to add daily study slots, upcoming exam dates, or chapter revision goals."
                        )
                    }
                } else {
                    items(tasks, key = { it.id }) { task ->
                        val tType = TaskType.fromRaw(task.taskType)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = task.completed,
                                    onCheckedChange = { viewModel.toggleStudyTask(task) }
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                tType.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (task.reminderEnabled) {
                                            Icon(Icons.Rounded.NotificationsActive, contentDescription = "Reminder enabled", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Text(task.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${task.subjectName} • ${task.scheduledDate} ${task.scheduledTime} (${task.durationMinutes} min)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteStudyTask(task.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete task")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var subjectName by remember { mutableStateOf(subjects.firstOrNull()?.name ?: "Mathematics") }
        var taskType by remember { mutableStateOf(TaskType.DAILY_SLOT) }
        var scheduledDate by remember { mutableStateOf("Today") }
        var scheduledTime by remember { mutableStateOf("17:00") }
        var duration by remember { mutableIntStateOf(45) }
        var reminderEnabled by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Study Plan Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskType.entries.forEach { tt ->
                            FilterChip(
                                selected = taskType == tt,
                                onClick = { taskType = tt },
                                label = { Text(tt.label, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title (e.g. Algebra Ch. 4 or Math Board Exam)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = subjectName,
                        onValueChange = { subjectName = it },
                        label = { Text("Subject") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = scheduledDate,
                            onValueChange = { scheduledDate = it },
                            label = { Text("Date") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = scheduledTime,
                            onValueChange = { scheduledTime = it },
                            label = { Text("Time") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = duration.toString(),
                        onValueChange = { duration = it.toIntOrNull()?.coerceIn(5, 600) ?: 45 },
                        label = { Text("Duration (minutes)") },
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable Reminder", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { enabled ->
                                reminderEnabled = enabled
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            viewModel.addStudyTask(
                                subjectName = subjectName,
                                title = title,
                                taskType = taskType,
                                scheduledDate = scheduledDate,
                                scheduledTime = scheduledTime,
                                durationMinutes = duration,
                                reminderEnabled = reminderEnabled,
                                notes = null
                            )
                            if (reminderEnabled) {
                                StudyReminderNotifier.showReminderConfirmation(
                                    context,
                                    title,
                                    subjectName,
                                    "$scheduledDate $scheduledTime"
                                )
                            }
                            showAddDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ProgressReportScreen(
    subjectsState: UiState<List<Subject>>,
    attemptsState: UiState<List<TestAttempt>>,
    onNavigate: (StudySection) -> Unit
) {
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()

    val totalTests = attempts.size
    val avgMarksPct = if (attempts.isNotEmpty()) {
        attempts.map { it.accuracyPercent }.average().toInt()
    } else 0
    val totalCorrect = attempts.sumOf { it.correctCount }
    val totalQs = attempts.sumOf { it.totalQuestions }.coerceAtLeast(1)
    val overallAccuracy = if (attempts.isNotEmpty()) ((totalCorrect * 100) / totalQs).toInt() else 0
    val chaptersDone = subjects.sumOf { it.completedChapters }

    val subjectBreakdown = remember(attempts) {
        attempts.groupBy { it.subjectName }.mapValues { (_, list) ->
            list.map { it.accuracyPercent }.average().toInt()
        }
    }

    val strongTopics = remember(attempts) {
        attempts.filter { it.accuracyPercent >= 75 }.map { "${it.subjectName}: ${it.chapterTitle}" }.distinct()
    }
    val weakTopics = remember(attempts) {
        attempts.flatMap { it.weakTopics }.distinct()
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
                Text("Performance Analysis", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Track test accuracy, subject mastery, strong & weak chapters, and score improvement over time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // KPI Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricCard("Tests Attempted", "$totalTests", Modifier.weight(1f))
                        MetricCard("Average Marks", "$avgMarksPct%", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricCard("Accuracy", "$overallAccuracy%", Modifier.weight(1f))
                        MetricCard("Chapters Done", "$chaptersDone", Modifier.weight(1f))
                    }
                }
            }

            if (attempts.isEmpty()) {
                item {
                    EmptyStudyStateCard(
                        icon = Icons.Rounded.Analytics,
                        title = "No tests taken yet",
                        subtitle = "Complete a Practice Test or Quiz Competition to unlock charts, weak-chapter insights, and score trends.",
                        actionLabel = "Take a Practice Test",
                        onAction = { onNavigate(StudySection.TESTS) }
                    )
                }
            } else {
                // Score Trend Chart
                item {
                    val chronological = remember(attempts) { attempts.reversed().takeLast(8) }
                    val barColor = MaterialTheme.colorScheme.primary
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Score Improvement Over Time", style = MaterialTheme.typography.titleMedium)
                            }
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                            ) {
                                val count = chronological.size.coerceAtLeast(1)
                                val slotWidth = size.width / count
                                val barW = (slotWidth * 0.52f).coerceAtMost(44.dp.toPx())
                                chronological.forEachIndexed { idx, attempt ->
                                    val x = idx * slotWidth + (slotWidth - barW) / 2f
                                    drawRoundRect(
                                        color = trackColor,
                                        topLeft = Offset(x, 0f),
                                        size = Size(barW, size.height),
                                        cornerRadius = CornerRadius(12f, 12f)
                                    )
                                    val ratio = (attempt.accuracyPercent.toFloat() / 100f).coerceIn(0.05f, 1f)
                                    val barH = size.height * ratio
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(x, size.height - barH),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(12f, 12f)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                chronological.forEachIndexed { idx, att ->
                                    Text("T${idx + 1}: ${att.accuracyPercent}%", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                // Subject-wise Performance
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Subject-Wise Performance", style = MaterialTheme.typography.titleMedium)
                            subjectBreakdown.forEach { (subj, avg) ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(subj, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text("$avg%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                    LinearProgressIndicator(
                                        progress = { (avg / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                }

                // Strong & Weak Chapters
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Strong Chapters", style = MaterialTheme.typography.titleSmall, color = SuccessGreen)
                            if (strongTopics.isEmpty()) {
                                Text("Score 75%+ on chapters to build your strengths list.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                strongTopics.forEach { Text("✓ $it", style = MaterialTheme.typography.bodyMedium) }
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                                Text("Weak Topics Needing Revision", style = MaterialTheme.typography.titleSmall, color = DangerRed)
                            }
                            if (weakTopics.isEmpty()) {
                                Text("No weak topics flagged right now — great job!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                weakTopics.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                            }
                        }
                    }
                }

                // Recent Attempt History
                item { Text("Recent Test History", style = MaterialTheme.typography.titleLarge) }
                items(attempts.take(10), key = { it.id }) { att ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${att.subjectName} • ${att.chapterTitle}", style = MaterialTheme.typography.titleSmall)
                                Text("${att.mode.replace("_", " ")} • ${att.difficulty} • ${att.earnedMarks}/${att.totalMarks} marks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                color = if (att.accuracyPercent >= 70) SuccessGreen.copy(alpha = 0.14f) else DangerRed.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    "${att.accuracyPercent}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (att.accuracyPercent >= 70) SuccessGreen else DangerRed,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: StudentProfile,
    viewModel: StudyViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var studentClass by remember(profile.studentClass) { mutableStateOf(profile.studentClass) }
    var board by remember(profile.board) { mutableStateOf(profile.board) }
    var language by remember(profile.preferredLanguage) { mutableStateOf(StudyLanguage.fromRaw(profile.preferredLanguage)) }
    var length by remember(profile.explanationLength) { mutableStateOf(ExplanationLength.fromRaw(profile.explanationLength)) }
    var darkMode by remember(profile.darkMode) { mutableStateOf(profile.darkMode) }
    var ttsEnabled by remember(profile.ttsEnabled) { mutableStateOf(profile.ttsEnabled) }
    var dailyGoal by remember(profile.dailyGoalMinutes) { mutableIntStateOf(profile.dailyGoalMinutes.toInt()) }

    val apkInfo = remember(context) { ApkExportHelper.getInstalledApkInfo(context) }
    var isExportingApk by remember { mutableStateOf(false) }
    var isSharingApk by remember { mutableStateOf(false) }
    var apkExportStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showInstallGuideDialog by remember { mutableStateOf(false) }

    val saveApkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { destinationUri ->
        if (destinationUri == null) return@rememberLauncherForActivityResult
        isExportingApk = true
        apkExportStatus = null
        scope.launch {
            val result = ApkExportHelper.exportInstalledApkToUri(context, destinationUri)
            isExportingApk = false
            result.fold(
                onSuccess = { bytes ->
                    val mb = String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
                    apkExportStatus = false to "Exported ${apkInfo.defaultFileName} ($mb). Tap the saved file in Downloads/Files to install."
                },
                onFailure = { err ->
                    apkExportStatus = true to (err.message ?: "Failed to export APK.")
                }
            )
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
                Text("Student Profile & Settings", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "StudyGuru adapts every lesson, explanation, and test to your class, board, and preferred language.",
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
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Student Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = studentClass,
                            onValueChange = { studentClass = it },
                            label = { Text("Class / Grade (e.g. Class 10, Class 12)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = board,
                            onValueChange = { board = it },
                            label = { Text("Board / Syllabus (e.g. CBSE, ICSE, State Board)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Default Teaching Language", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudyLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = language == lang,
                                    onClick = { language = lang },
                                    label = { Text(lang.label) }
                                )
                            }
                        }

                        Text("Default Explanation Length", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExplanationLength.entries.forEach { len ->
                                FilterChip(
                                    selected = length == len,
                                    onClick = { length = len },
                                    label = { Text(len.label) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = dailyGoal.toString(),
                            onValueChange = { dailyGoal = it.toIntOrNull()?.coerceIn(10, 600) ?: 60 },
                            label = { Text("Daily Study Goal (minutes)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Dark Mode", style = MaterialTheme.typography.titleSmall)
                                Text("Switch between Scholarly Light and Midnight Study Dark", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = darkMode,
                                onCheckedChange = { enabled ->
                                    darkMode = enabled
                                    viewModel.toggleDarkModeQuick(enabled)
                                },
                                modifier = Modifier.testTag("dark_mode_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Text-to-Speech Read Aloud", style = MaterialTheme.typography.titleSmall)
                                Text("Show voice playback buttons on lessons and teacher replies", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = ttsEnabled,
                                onCheckedChange = { ttsEnabled = it }
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.updateSettings(
                                    displayName = displayName,
                                    studentClass = studentClass,
                                    board = board,
                                    language = language,
                                    length = length,
                                    darkMode = darkMode,
                                    ttsEnabled = ttsEnabled,
                                    dailyGoalMinutes = dailyGoal
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_settings_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Save Preferences")
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Android,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "App Build & APK Export",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (apkInfo.isDebugBuild) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    SuccessGreen.copy(alpha = 0.16f)
                                }
                            ) {
                                Text(
                                    text = if (apkInfo.isDebugBuild) "Debug Build" else "Release Build",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (apkInfo.isDebugBuild) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        SuccessGreen
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "Version ${apkInfo.versionName} (Build ${apkInfo.versionCode}) • ${apkInfo.sizeMbText}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "Package: ${apkInfo.packageName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Export File: ${apkInfo.defaultFileName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            "Export or share the currently installed APK directly to your device storage. Because Android apps cannot compile or sign a new Release APK on-device, open the Release & Install Guide below for instructions to generate a signed Release APK via AI Studio or Android Studio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        apkExportStatus?.let { (isError, message) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isError) {
                                    DangerRed.copy(alpha = 0.12f)
                                } else {
                                    SuccessGreen.copy(alpha = 0.14f)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isError) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (isError) DangerRed else SuccessGreen
                                    )
                                    Text(
                                        text = message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                apkExportStatus = null
                                saveApkLauncher.launch(apkInfo.defaultFileName)
                            },
                            enabled = !isExportingApk,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("export_apk_button")
                        ) {
                            if (isExportingApk) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Exporting APK...")
                            } else {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Export Installed APK (.apk)")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    isSharingApk = true
                                    apkExportStatus = null
                                    scope.launch {
                                        val result = ApkExportHelper.prepareApkShareUri(context)
                                        isSharingApk = false
                                        result.fold(
                                            onSuccess = { shareUri ->
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/vnd.android.package-archive"
                                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                                    putExtra(Intent.EXTRA_SUBJECT, apkInfo.defaultFileName)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                runCatching {
                                                    context.startActivity(
                                                        Intent.createChooser(sendIntent, "Share StudyGuru APK")
                                                    )
                                                }.onFailure { err ->
                                                    apkExportStatus = true to (err.message ?: "No app available to share APK.")
                                                }
                                            },
                                            onFailure = { err ->
                                                apkExportStatus = true to (err.message ?: "Could not prepare APK for sharing.")
                                            }
                                        )
                                    }
                                },
                                enabled = !isSharingApk,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_apk_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSharingApk) "Preparing..." else "Share APK")
                            }

                            FilledTonalButton(
                                onClick = { showInstallGuideDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("apk_install_guide_button")
                            ) {
                                Icon(Icons.Rounded.HelpOutline, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Build & Install Guide")
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = onSignedOut
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }

    if (showInstallGuideDialog) {
        AlertDialog(
            onDismissRequest = { showInstallGuideDialog = false },
            modifier = Modifier.testTag("apk_install_guide_dialog"),
            title = {
                Text("Release APK Build & Install Guide")
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "1. Build & Download a Signed Release APK",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "• In AI Studio: Open the top-right Settings menu and select Generate APK / AAB (or Export ZIP / Push to GitHub). Download the signed release .apk when the build finishes.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• In Android Studio / Terminal: Set your release keystore environment variables (KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD) and run:\n./gradlew :app:assembleRelease\nOutput: app/build/outputs/apk/release/app-release.apk",
                        style = MaterialTheme.typography.bodySmall
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Text(
                        "2. Install the Exported APK on Android",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "1) Tap 'Export Installed APK (.apk)' to save a copy to your Downloads folder (or use Share APK to send it to another phone).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "2) Open your phone's Files or Downloads app and tap the .apk file.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "3) If Android asks for permission to install unknown apps, tap Settings, turn on 'Allow from this source', and press Back.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "4) Tap Install (or Update), wait for completion, and tap Open.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showInstallGuideDialog = false
                        apkExportStatus = null
                        saveApkLauncher.launch(apkInfo.defaultFileName)
                    },
                    modifier = Modifier.testTag("dialog_export_apk_button")
                ) {
                    Text("Export Installed APK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInstallGuideDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
