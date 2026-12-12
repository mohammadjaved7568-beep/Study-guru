package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.StudentProfile
import com.example.data.UiState
import com.example.firebase.configureAppCheck
import com.example.ui.StudyViewModel
import com.example.ui.navigation.AuthScreen
import com.example.ui.navigation.StudyBottomBar
import com.example.ui.navigation.StudyDrawerContent
import com.example.ui.navigation.StudyRoutes
import com.example.ui.navigation.StudySection
import com.example.ui.navigation.StudyTopBar
import com.example.ui.screens.AiTeacherScreen
import com.example.ui.screens.ExamPrepScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.PracticeTestsScreen
import com.example.ui.screens.ProgressReportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyPlannerScreen
import com.example.ui.screens.SubjectsScreen
import com.example.ui.screens.UploadMaterialScreen
import com.example.ui.theme.StudyGuruTheme
import com.example.util.StudyTtsController
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            AppNavigation()
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        StudyGuruTheme {
            AuthScreen(onAuthSuccess = {})
        }
    } else {
        key(user.uid) {
            val viewModel: StudyViewModel = viewModel(
                key = user.uid,
                factory = StudyViewModel.provideFactory(
                    userId = user.uid,
                    displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Student"
                )
            )
            StudyGuruShell(viewModel = viewModel)
        }
    }
}

@Composable
private fun StudyGuruShell(viewModel: StudyViewModel) {
    val context = LocalContext.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val subjectsState by viewModel.subjectsState.collectAsStateWithLifecycle()
    val materialsState by viewModel.materialsState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val attemptsState by viewModel.attemptsState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: StudentProfile(userId = viewModel.currentUserId)

    val ttsController = remember(context) { StudyTtsController(context) }
    DisposableEffect(Unit) {
        onDispose { ttsController.shutdown() }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentSection = StudySection.fromRoute(currentRoute)

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val navigateTo: (StudySection) -> Unit = { section ->
        scope.launch { drawerState.close() }
        if (currentRoute != section.route) {
            navController.navigate(section.route) {
                popUpTo(StudyRoutes.ROUTE_HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    StudyGuruTheme(darkTheme = profile.darkMode) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    StudyDrawerContent(
                        currentRoute = currentRoute,
                        studentName = profile.displayName,
                        studentClass = profile.studentClass,
                        board = profile.board,
                        onNavigate = navigateTo
                    )
                }
            }
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    StudyTopBar(
                        currentSection = currentSection,
                        studentClass = profile.studentClass,
                        onOpenDrawer = { scope.launch { drawerState.open() } }
                    )
                },
                bottomBar = {
                    Box(modifier = Modifier.navigationBarsPadding()) {
                        StudyBottomBar(
                            currentRoute = currentRoute,
                            onNavigate = navigateTo
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = StudyRoutes.ROUTE_HOME,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(StudyRoutes.ROUTE_HOME) {
                            HomeScreen(
                                profile = profile,
                                subjectsState = subjectsState,
                                materialsState = materialsState,
                                notesState = notesState,
                                attemptsState = attemptsState,
                                tasksState = tasksState,
                                viewModel = viewModel,
                                onNavigate = navigateTo
                            )
                        }
                        composable(StudyRoutes.ROUTE_UPLOAD) {
                            UploadMaterialScreen(
                                profile = profile,
                                subjectsState = subjectsState,
                                viewModel = viewModel,
                                ttsController = ttsController,
                                onNavigate = navigateTo
                            )
                        }
                        composable(StudyRoutes.ROUTE_TEACHER) {
                            AiTeacherScreen(
                                profile = profile,
                                subjectsState = subjectsState,
                                materialsState = materialsState,
                                viewModel = viewModel,
                                ttsController = ttsController
                            )
                        }
                        composable(StudyRoutes.ROUTE_SUBJECTS) {
                            SubjectsScreen(
                                subjectsState = subjectsState,
                                materialsState = materialsState,
                                viewModel = viewModel,
                                onNavigate = navigateTo
                            )
                        }
                        composable(StudyRoutes.ROUTE_TESTS) {
                            PracticeTestsScreen(
                                profile = profile,
                                subjectsState = subjectsState,
                                materialsState = materialsState,
                                viewModel = viewModel
                            )
                        }
                        composable(StudyRoutes.ROUTE_EXAM_PREP) {
                            ExamPrepScreen(
                                profile = profile,
                                subjectsState = subjectsState,
                                materialsState = materialsState,
                                viewModel = viewModel,
                                ttsController = ttsController
                            )
                        }
                        composable(StudyRoutes.ROUTE_NOTES) {
                            NotesScreen(
                                profile = profile,
                                subjectsState = subjectsState,
                                materialsState = materialsState,
                                notesState = notesState,
                                viewModel = viewModel,
                                ttsController = ttsController
                            )
                        }
                        composable(StudyRoutes.ROUTE_PLANNER) {
                            StudyPlannerScreen(
                                tasksState = tasksState,
                                subjectsState = subjectsState,
                                attemptsState = attemptsState,
                                viewModel = viewModel
                            )
                        }
                        composable(StudyRoutes.ROUTE_PROGRESS) {
                            ProgressReportScreen(
                                subjectsState = subjectsState,
                                attemptsState = attemptsState,
                                onNavigate = navigateTo
                            )
                        }
                        composable(StudyRoutes.ROUTE_SETTINGS) {
                            SettingsScreen(
                                profile = profile,
                                viewModel = viewModel,
                                onSignedOut = {}
                            )
                        }
                    }
                }
            }
        }
    }
}
