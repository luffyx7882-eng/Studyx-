package com.example

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil.compose.AsyncImage
import com.example.core.NotificationHelper
import com.example.core.OfflineNotesStorage
import com.example.core.PreferencesManager
import com.example.core.configureAppCheck
import com.example.data.model.ChapterStatus
import com.example.data.model.SessionStatus
import com.example.data.repository.AiStudyRepository
import com.example.data.repository.StudyRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.ActivitiesScreen
import com.example.ui.screens.ChatbotScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.NotesAndPdfTab
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PlannerHubScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QuestionsHubScreen
import com.example.ui.screens.TestsScreen
import com.example.ui.state.StudyDomainLogic
import com.example.ui.state.StudyViewModel
import com.example.ui.state.UiState
import com.example.ui.theme.StudyXTheme
import com.example.ui.theme.ThemePreference
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.launch

private object StudyRoutes {
    const val HOME = "home"
    const val ACTIVITIES = "activities"
    const val NOTIFICATIONS = "notifications"
    const val QUESTIONS = "questions/{subTab}"
    const val TESTS = "tests/{subTab}"
    const val PLANNER = "planner/{subTab}"
    const val NOTES_FILES = "notes_files"
    const val CHATBOT = "chatbot"
    const val PROFILE = "profile"

    fun questions(subTab: Int = 0) = "questions/$subTab"
    fun tests(subTab: Int = 0) = "tests/$subTab"
    fun planner(subTab: Int = 0) = "planner/$subTab"
}

private data class NavDestinationItem(
    val baseRoute: String,
    val defaultDestination: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private data class DrawerMenuEntry(
    val label: String,
    val route: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val testTag: String,
    val onSelect: () -> Unit
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure App Check before any FirebaseFirestore / Firebase.ai calls
        configureAppCheck(this, intent)
        NotificationHelper.ensureChannel(this)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val prefsManager = remember(context) { PreferencesManager(context.applicationContext) }
            val themePref by prefsManager.themePreference.collectAsStateWithLifecycle(
                initialValue = ThemePreference.SYSTEM
            )

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            StudyXTheme(themePreference = themePref) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(onAuthSuccess = {
                        currentUser = Firebase.auth.currentUser
                    })
                } else {
                    key(user.uid) {
                        StudyXAuthenticatedApp(currentUserId = user.uid)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        configureAppCheck(this, intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyXAuthenticatedApp(currentUserId: String) {
    val viewModel: StudyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val firestore = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                runCatching {
                    firestore.firestoreSettings = firestoreSettings {
                        setLocalCacheSettings(persistentCacheSettings {})
                    }
                }
                StudyViewModel(
                    repository = StudyRepository(firestore),
                    aiRepository = AiStudyRepository(),
                    preferencesManager = PreferencesManager(app),
                    offlineNotesStorage = OfflineNotesStorage(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: StudyRoutes.HOME
    val currentSubTabArg = backStackEntry?.arguments?.getInt("subTab") ?: 0
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val sessions by viewModel.studySessions.collectAsStateWithLifecycle()
    val chapters by viewModel.mergedChapters.collectAsStateWithLifecycle()
    val mistakes by viewModel.mistakes.collectAsStateWithLifecycle()
    val notifPrefs by viewModel.notificationPreferences.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val todayIso = StudyDomainLogic.todayIso()
    val pendingAlertCount = remember(metrics, sessions, chapters, mistakes, notifPrefs) {
        var count = 0
        if (notifPrefs.examCountdownEnabled) count++
        if (notifPrefs.studyRemindersEnabled && sessions.any { it.dateIso == todayIso && it.status != SessionStatus.COMPLETED.name }) count++
        if (notifPrefs.habitRemindersEnabled && (metrics.todayHabitsTotal - metrics.todayHabitsCompleted) > 0) count++
        if (notifPrefs.revisionRemindersEnabled && chapters.any { it.status == ChapterStatus.NEEDS_REVISION }) count++
        if (notifPrefs.revisionRemindersEnabled && mistakes.any { !it.revised }) count++
        count
    }

    // Incrementing nonces ensure sub-tab selections apply cleanly even when revisiting the same base route
    var questionsSubTabNonce by remember { mutableIntStateOf(0) }
    var testsSubTabNonce by remember { mutableIntStateOf(0) }
    var plannerSubTabNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val navItems = remember {
        listOf(
            NavDestinationItem(StudyRoutes.HOME, StudyRoutes.HOME, "Home", Icons.Filled.Home, "nav_home"),
            NavDestinationItem("questions", StudyRoutes.questions(0), "Questions", Icons.AutoMirrored.Filled.LibraryBooks, "nav_questions"),
            NavDestinationItem("tests", StudyRoutes.tests(0), "Tests", Icons.Filled.Quiz, "nav_tests"),
            NavDestinationItem(StudyRoutes.NOTES_FILES, StudyRoutes.NOTES_FILES, "Notes", Icons.AutoMirrored.Filled.NoteAdd, "nav_notes"),
            NavDestinationItem(StudyRoutes.CHATBOT, StudyRoutes.CHATBOT, "Chatbot", Icons.Filled.SmartToy, "nav_chatbot")
        )
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = false
        }
    }

    fun openQuestionsTab(subTab: Int) {
        questionsSubTabNonce++
        navigateTopLevel(StudyRoutes.questions(subTab))
    }

    fun openTestsTab(subTab: Int) {
        testsSubTabNonce++
        navigateTopLevel(StudyRoutes.tests(subTab))
    }

    fun openPlannerTab(subTab: Int) {
        plannerSubTabNonce++
        navigateTopLevel(StudyRoutes.planner(subTab))
    }

    fun selectFromDrawer(action: () -> Unit) {
        scope.launch { drawerState.close() }
        action()
    }

    val screenTitle = when {
        currentRoute == StudyRoutes.HOME -> "StudyX"
        currentRoute == StudyRoutes.ACTIVITIES -> "My Activities"
        currentRoute == StudyRoutes.NOTIFICATIONS -> "Notifications"
        currentRoute.startsWith("questions") -> when (currentSubTabArg) {
            1 -> "Syllabus & Chapters"
            2 -> "Formula Sheets"
            else -> "Question Bank"
        }
        currentRoute.startsWith("tests") -> when (currentSubTabArg) {
            1 -> "Mistake Notebook"
            2 -> "Analytics"
            else -> "Mock Tests"
        }
        currentRoute.startsWith("planner") -> when (currentSubTabArg) {
            1 -> "Habit Tracker"
            2 -> "Focus Timer"
            3 -> "Notes & Files"
            else -> "Study Timetable"
        }
        currentRoute == StudyRoutes.NOTES_FILES -> "Notes & Offline Files"
        currentRoute == StudyRoutes.CHATBOT -> "StudyX Chatbot"
        currentRoute == StudyRoutes.PROFILE -> "Profile & Settings"
        else -> "StudyX"
    }

    val drawerSections = listOf(
        "Overview" to listOf(
            DrawerMenuEntry("Home Dashboard", StudyRoutes.HOME, Icons.Filled.Home, testTag = "menu_home") {
                selectFromDrawer { navigateTopLevel(StudyRoutes.HOME) }
            },
            DrawerMenuEntry("My Activities", StudyRoutes.ACTIVITIES, Icons.Filled.History, testTag = "menu_activities") {
                selectFromDrawer { navigateTopLevel(StudyRoutes.ACTIVITIES) }
            },
            DrawerMenuEntry(
                "Notifications & Alerts",
                StudyRoutes.NOTIFICATIONS,
                Icons.Filled.Notifications,
                badgeCount = pendingAlertCount,
                testTag = "menu_notifications"
            ) {
                selectFromDrawer { navigateTopLevel(StudyRoutes.NOTIFICATIONS) }
            }
        ),
        "Practice & Exams" to listOf(
            DrawerMenuEntry("Question Bank", StudyRoutes.questions(0), Icons.AutoMirrored.Filled.LibraryBooks, testTag = "menu_questions") {
                selectFromDrawer { openQuestionsTab(0) }
            },
            DrawerMenuEntry("Chapters & Syllabus", StudyRoutes.questions(1), Icons.Filled.MenuBook, testTag = "menu_chapters") {
                selectFromDrawer { openQuestionsTab(1) }
            },
            DrawerMenuEntry("Formula Sheets", StudyRoutes.questions(2), Icons.Filled.Bolt, testTag = "menu_formulas") {
                selectFromDrawer { openQuestionsTab(2) }
            },
            DrawerMenuEntry("Mock Tests", StudyRoutes.tests(0), Icons.Filled.Quiz, testTag = "menu_mock_tests") {
                selectFromDrawer { openTestsTab(0) }
            },
            DrawerMenuEntry("Mistake Notebook", StudyRoutes.tests(1), Icons.Filled.Flag, testTag = "menu_mistakes") {
                selectFromDrawer { openTestsTab(1) }
            },
            DrawerMenuEntry("Performance Analytics", StudyRoutes.tests(2), Icons.Filled.Analytics, testTag = "menu_analytics") {
                selectFromDrawer { openTestsTab(2) }
            }
        ),
        "Notes & Planner" to listOf(
            DrawerMenuEntry("Notes & Offline Files", StudyRoutes.NOTES_FILES, Icons.AutoMirrored.Filled.NoteAdd, testTag = "menu_notes_files") {
                selectFromDrawer { navigateTopLevel(StudyRoutes.NOTES_FILES) }
            },
            DrawerMenuEntry("Study Timetable", StudyRoutes.planner(0), Icons.Filled.CalendarMonth, testTag = "menu_timetable") {
                selectFromDrawer { openPlannerTab(0) }
            },
            DrawerMenuEntry("Daily Habit Tracker", StudyRoutes.planner(1), Icons.Filled.SelfImprovement, testTag = "menu_habits") {
                selectFromDrawer { openPlannerTab(1) }
            },
            DrawerMenuEntry("Pomodoro Focus Timer", StudyRoutes.planner(2), Icons.Filled.Timer, testTag = "menu_pomodoro") {
                selectFromDrawer { openPlannerTab(2) }
            }
        ),
        "Assistant & Account" to listOf(
            DrawerMenuEntry("StudyX Chatbot", StudyRoutes.CHATBOT, Icons.Filled.SmartToy, testTag = "menu_chatbot") {
                selectFromDrawer { navigateTopLevel(StudyRoutes.CHATBOT) }
            },
            DrawerMenuEntry("Profile & Settings", StudyRoutes.PROFILE, Icons.Filled.Person, testTag = "menu_profile") {
                selectFromDrawer { navigateTopLevel(StudyRoutes.PROFILE) }
            }
        )
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                ) {
                    // Drawer Student Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!profile?.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.photoUrl,
                                contentDescription = "Student photo",
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.School,
                                    contentDescription = "StudyX profile",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.fullName?.ifBlank { "StudyX Scholar" } ?: "StudyX Scholar",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${profile?.board ?: "CBSE"} Class ${profile?.academicClass ?: "12"} • ${profile?.stream ?: "PCM"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    drawerSections.forEach { (sectionName, entries) ->
                        Text(
                            text = sectionName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                        )
                        entries.forEach { entry ->
                            val isSelected = when {
                                entry.route == StudyRoutes.HOME -> currentRoute == StudyRoutes.HOME
                                entry.route == StudyRoutes.ACTIVITIES -> currentRoute == StudyRoutes.ACTIVITIES
                                entry.route == StudyRoutes.NOTIFICATIONS -> currentRoute == StudyRoutes.NOTIFICATIONS
                                entry.route == StudyRoutes.NOTES_FILES -> currentRoute == StudyRoutes.NOTES_FILES
                                entry.route == StudyRoutes.CHATBOT -> currentRoute == StudyRoutes.CHATBOT
                                entry.route == StudyRoutes.PROFILE -> currentRoute == StudyRoutes.PROFILE
                                entry.route.startsWith("questions/") ->
                                    currentRoute.startsWith("questions") && entry.route.endsWith("/$currentSubTabArg")
                                entry.route.startsWith("tests/") ->
                                    currentRoute.startsWith("tests") && entry.route.endsWith("/$currentSubTabArg")
                                entry.route.startsWith("planner/") ->
                                    currentRoute.startsWith("planner") && entry.route.endsWith("/$currentSubTabArg")
                                else -> false
                            }
                            NavigationDrawerItem(
                                label = { Text(entry.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = isSelected,
                                onClick = entry.onSelect,
                                icon = { Icon(entry.icon, contentDescription = null) },
                                badge = if (entry.badgeCount > 0) {
                                    { Badge { Text("${entry.badgeCount}") } }
                                } else null,
                                modifier = Modifier
                                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                                    .testTag(entry.testTag)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Menu,
                                    contentDescription = "Open study menu"
                                )
                            }
                        },
                        title = {
                            Text(
                                text = screenTitle,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = { navigateTopLevel(StudyRoutes.NOTIFICATIONS) },
                                modifier = Modifier.testTag("top_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (pendingAlertCount > 0) {
                                            Badge { Text("$pendingAlertCount") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Notifications,
                                        contentDescription = "Open Notifications"
                                    )
                                }
                            }
                            FilledTonalIconButton(
                                onClick = { navigateTopLevel(StudyRoutes.CHATBOT) },
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .testTag("open_chatbot_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SmartToy,
                                    contentDescription = "Open StudyX Chatbot"
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.baseRoute ||
                                    currentRoute.startsWith("${item.baseRoute}/")
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.defaultDestination) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.baseRoute ||
                                    currentRoute.startsWith("${item.baseRoute}/")
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.defaultDestination) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = StudyRoutes.HOME
                        ) {
                            composable(StudyRoutes.HOME) {
                                DashboardScreen(
                                    viewModel = viewModel,
                                    pendingAlertCount = pendingAlertCount,
                                    onOpenMenu = { scope.launch { drawerState.open() } },
                                    onNavigateToActivities = { navigateTopLevel(StudyRoutes.ACTIVITIES) },
                                    onNavigateToNotifications = { navigateTopLevel(StudyRoutes.NOTIFICATIONS) },
                                    onNavigateToQuestions = { openQuestionsTab(0) },
                                    onNavigateToChapters = { openQuestionsTab(1) },
                                    onNavigateToMockTest = { openTestsTab(0) },
                                    onNavigateToMistakes = { openTestsTab(1) },
                                    onNavigateToPlanner = { subTab -> openPlannerTab(subTab) },
                                    onNavigateToAnalytics = { openTestsTab(2) },
                                    onNavigateToChatbot = { navigateTopLevel(StudyRoutes.CHATBOT) },
                                    onNavigateToFormulas = { openQuestionsTab(2) },
                                    onNavigateToNotesFiles = { navigateTopLevel(StudyRoutes.NOTES_FILES) }
                                )
                            }

                            composable(StudyRoutes.ACTIVITIES) {
                                ActivitiesScreen(
                                    viewModel = viewModel,
                                    onOpenFocus = { openPlannerTab(2) },
                                    onOpenTests = { openTestsTab(0) },
                                    onOpenPlanner = { openPlannerTab(0) },
                                    onOpenHabits = { openPlannerTab(1) },
                                    onOpenNotesFiles = { navigateTopLevel(StudyRoutes.NOTES_FILES) }
                                )
                            }

                            composable(StudyRoutes.NOTIFICATIONS) {
                                NotificationsScreen(
                                    viewModel = viewModel,
                                    onOpenPlanner = { openPlannerTab(0) },
                                    onOpenHabits = { openPlannerTab(1) },
                                    onOpenChapters = { openQuestionsTab(1) },
                                    onOpenMistakes = { openTestsTab(1) }
                                )
                            }

                            composable(
                                route = StudyRoutes.QUESTIONS,
                                arguments = listOf(navArgument("subTab") { type = NavType.IntType })
                            ) { entry ->
                                val subTab = entry.arguments?.getInt("subTab") ?: 0
                                key(subTab, questionsSubTabNonce) {
                                    QuestionsHubScreen(
                                        viewModel = viewModel,
                                        initialSubTab = subTab,
                                        onOpenNotesFiles = { navigateTopLevel(StudyRoutes.NOTES_FILES) },
                                        onOpenMockTests = { openTestsTab(0) }
                                    )
                                }
                            }

                            composable(
                                route = StudyRoutes.TESTS,
                                arguments = listOf(navArgument("subTab") { type = NavType.IntType })
                            ) { entry ->
                                val subTab = entry.arguments?.getInt("subTab") ?: 0
                                key(subTab, testsSubTabNonce) {
                                    TestsScreen(
                                        viewModel = viewModel,
                                        initialSubTab = subTab,
                                        onScheduleWeakChapter = { subj, chap ->
                                            viewModel.quickScheduleWeakChapter(subj, chap)
                                            openPlannerTab(0)
                                        }
                                    )
                                }
                            }

                            composable(
                                route = StudyRoutes.PLANNER,
                                arguments = listOf(navArgument("subTab") { type = NavType.IntType })
                            ) { entry ->
                                val subTab = entry.arguments?.getInt("subTab") ?: 0
                                key(subTab, plannerSubTabNonce) {
                                    PlannerHubScreen(
                                        viewModel = viewModel,
                                        initialSubTab = subTab
                                    )
                                }
                            }

                            composable(StudyRoutes.NOTES_FILES) {
                                NotesAndPdfTab(
                                    viewModel = viewModel,
                                    onOpenMockTests = { openTestsTab(0) }
                                )
                            }

                            composable(StudyRoutes.CHATBOT) {
                                ChatbotScreen(viewModel = viewModel)
                            }

                            composable(StudyRoutes.PROFILE) {
                                ProfileScreen(
                                    viewModel = viewModel,
                                    onOpenNotifications = { navigateTopLevel(StudyRoutes.NOTIFICATIONS) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
