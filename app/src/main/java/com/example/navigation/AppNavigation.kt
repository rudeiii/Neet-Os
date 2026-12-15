package com.example.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.signOutUser
import com.example.timer.FocusTimerService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.home.HomeDashboardScreen
import com.example.ui.insights.InsightsScreen
import com.example.ui.library.StudyLibraryScreen
import com.example.ui.practice.PracticeScreen
import com.example.ui.profile.ProfileSettingsScreen
import com.example.ui.schedule.ScheduleScreen
import com.example.ui.syllabus.SyllabusScreen
import com.example.ui.tests.MockTestScreen
import com.example.ui.theme.StudyTheme
import com.example.ui.theme.ThemePreference
import com.example.ui.timer.FocusTimerScreen
import com.example.model.NeetSubject
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.AppDependencies
import com.example.viewmodel.StudentViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private enum class StudentPrimaryTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    SCHEDULE("schedule", "Schedule", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    SYLLABUS("syllabus", "Syllabus", Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    PRACTICE("practice", "Practice", Icons.Filled.Quiz, Icons.Outlined.Quiz),
    PROFILE("profile", "Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

private enum class SecondaryDestination {
    NONE,
    MOCK_TESTS,
    STUDY_LIBRARY,
    FOCUS_TIMER,
    INSIGHTS,
    ADMIN_CONSOLE
}

@Composable
fun NeetOsAppRoot(deps: AppDependencies) {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val lastThemePref by deps.preferencesRepository
        .observeThemePreference(null)
        .collectAsStateWithLifecycle(initialValue = ThemePreference.LIGHT)

    if (user == null) {
        StudyTheme(themePreference = lastThemePref) {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
    } else {
        key(user.uid) {
            val studentViewModel: StudentViewModel = viewModel(
                key = "student_${user.uid}",
                factory = viewModelFactory {
                    initializer { StudentViewModel(user.uid, deps) }
                }
            )
            val themePreference by studentViewModel.themePreference.collectAsStateWithLifecycle()

            StudyTheme(themePreference = themePreference) {
                AuthenticatedNeetOsShell(
                    uid = user.uid,
                    deps = deps,
                    studentViewModel = studentViewModel,
                    onSignedOut = {
                        currentUser = null
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedNeetOsShell(
    uid: String,
    deps: AppDependencies,
    studentViewModel: StudentViewModel,
    onSignedOut: () -> Unit
) {
    var activeTab by remember { mutableStateOf(StudentPrimaryTab.HOME) }
    var secondaryDest by remember { mutableStateOf(SecondaryDestination.NONE) }
    val profile by studentViewModel.profile.collectAsStateWithLifecycle()
    val isAdmin by studentViewModel.isAdmin.collectAsStateWithLifecycle()
    val uiMessage by studentViewModel.uiMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    if (profile?.accountStatus == "SUSPENDED" && !isAdmin) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val credentialManager = remember(context) { CredentialManager.create(context) }
        Scaffold { pad ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Block,
                        contentDescription = "Account Suspended",
                        tint = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "Account Suspended",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "Your NEET OS student account has been suspended by an administrator. Contact your administrator for reactivation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            FocusTimerService.stopService(context)
                            signOutUser(credentialManager, scope, onSignedOut)
                        },
                        modifier = Modifier.testTag("suspended_sign_out_button")
                    ) {
                        Text("Sign Out")
                    }
                }
            }
        }
        return
    }

    LaunchedEffect(uiMessage) {
        val msg = uiMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg.message)
        studentViewModel.clearMessage()
    }

    // Handle system Back press cleanly from secondary screens or non-home tabs
    BackHandler(enabled = secondaryDest != SecondaryDestination.NONE || activeTab != StudentPrimaryTab.HOME) {
        if (secondaryDest != SecondaryDestination.NONE) {
            secondaryDest = SecondaryDestination.NONE
        } else {
            activeTab = StudentPrimaryTab.HOME
        }
    }

    // Separate Admin Console navigation (only accessible & instantiated when verified admin)
    if (secondaryDest == SecondaryDestination.ADMIN_CONSOLE && isAdmin) {
        val adminViewModel: AdminViewModel = viewModel(
            key = "admin_$uid",
            factory = viewModelFactory {
                initializer { AdminViewModel(deps) }
            }
        )
        AdminDashboardScreen(
            adminViewModel = adminViewModel,
            onExitAdmin = { secondaryDest = SecondaryDestination.NONE }
        )
        return
    }

    when (secondaryDest) {
        SecondaryDestination.MOCK_TESTS -> {
            MockTestScreen(
                viewModel = studentViewModel,
                onNavigateBack = { secondaryDest = SecondaryDestination.NONE }
            )
            return
        }
        SecondaryDestination.STUDY_LIBRARY -> {
            StudyLibraryScreen(
                viewModel = studentViewModel,
                pdfProcessor = deps.pdfProcessor,
                onNavigateBack = { secondaryDest = SecondaryDestination.NONE },
                onPracticeFromResource = { resource ->
                    studentViewModel.preselectPractice(
                        subject = NeetSubject.fromName(resource.subject),
                        chapter = resource.chapter,
                        topic = resource.topic,
                        resourceId = resource.id
                    )
                    secondaryDest = SecondaryDestination.NONE
                    activeTab = StudentPrimaryTab.PRACTICE
                }
            )
            return
        }
        SecondaryDestination.FOCUS_TIMER -> {
            FocusTimerScreen(
                viewModel = studentViewModel,
                onNavigateBack = { secondaryDest = SecondaryDestination.NONE }
            )
            return
        }
        SecondaryDestination.INSIGHTS -> {
            InsightsScreen(
                viewModel = studentViewModel,
                onNavigateBack = { secondaryDest = SecondaryDestination.NONE }
            )
            return
        }
        SecondaryDestination.NONE, SecondaryDestination.ADMIN_CONSOLE -> Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        StudentPrimaryTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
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
                if (useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        StudentPrimaryTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        StudentPrimaryTab.HOME -> HomeDashboardScreen(
                            viewModel = studentViewModel,
                            onOpenTimer = { secondaryDest = SecondaryDestination.FOCUS_TIMER },
                            onStartTimerForTask = { subj, chap ->
                                studentViewModel.prepareTimerForTask(subj, chap)
                                secondaryDest = SecondaryDestination.FOCUS_TIMER
                            },
                            onOpenSchedule = { activeTab = StudentPrimaryTab.SCHEDULE },
                            onOpenPractice = { activeTab = StudentPrimaryTab.PRACTICE },
                            onOpenTests = { secondaryDest = SecondaryDestination.MOCK_TESTS },
                            onOpenLibrary = { secondaryDest = SecondaryDestination.STUDY_LIBRARY },
                            onOpenSyllabus = { activeTab = StudentPrimaryTab.SYLLABUS },
                            onOpenInsights = { secondaryDest = SecondaryDestination.INSIGHTS }
                        )
                        StudentPrimaryTab.SCHEDULE -> ScheduleScreen(
                            viewModel = studentViewModel,
                            onStartFocusForTask = { subj, chap ->
                                studentViewModel.prepareTimerForTask(subj, chap)
                                secondaryDest = SecondaryDestination.FOCUS_TIMER
                            },
                            onPracticeForTask = { subj, chap ->
                                studentViewModel.preselectPractice(subject = subj, chapter = chap)
                                activeTab = StudentPrimaryTab.PRACTICE
                            }
                        )
                        StudentPrimaryTab.SYLLABUS -> SyllabusScreen(
                            viewModel = studentViewModel,
                            onPracticeChapter = { subj, chap ->
                                studentViewModel.preselectPractice(subject = subj, chapter = chap)
                                activeTab = StudentPrimaryTab.PRACTICE
                            },
                            onFocusChapter = { subj, chap ->
                                studentViewModel.prepareTimerForTask(subj, chap)
                                secondaryDest = SecondaryDestination.FOCUS_TIMER
                            }
                        )
                        StudentPrimaryTab.PRACTICE -> PracticeScreen(
                            viewModel = studentViewModel,
                            onOpenTests = { secondaryDest = SecondaryDestination.MOCK_TESTS },
                            onOpenLibrary = { secondaryDest = SecondaryDestination.STUDY_LIBRARY }
                        )
                        StudentPrimaryTab.PROFILE -> ProfileSettingsScreen(
                            viewModel = studentViewModel,
                            onOpenInsights = { secondaryDest = SecondaryDestination.INSIGHTS },
                            onOpenTimer = { secondaryDest = SecondaryDestination.FOCUS_TIMER },
                            onOpenAdminDashboard = {
                                if (isAdmin) {
                                    secondaryDest = SecondaryDestination.ADMIN_CONSOLE
                                }
                            },
                            onSignedOut = onSignedOut
                        )
                    }
                }
            }
        }
    }
}
