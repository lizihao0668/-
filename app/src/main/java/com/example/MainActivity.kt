package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.audio.PronunciationEngine
import com.example.auth.GoogleAuthHelper
import com.example.data.PrinceProgressRepository
import com.example.data.WordCatalogRepository
import com.example.model.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CheckInScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MistakesScreen
import com.example.ui.screens.StudySessionScreen
import com.example.ui.screens.WordbookScreen
import com.example.ui.theme.PrinceEnglishTheme
import com.example.viewmodel.PrinceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String
)

private val TopDestinations = listOf(
    NavDestinationItem("home", R.string.nav_home, Icons.Rounded.Home, "nav_home"),
    NavDestinationItem("mistakes", R.string.nav_mistakes, Icons.Rounded.Bookmark, "nav_mistakes"),
    NavDestinationItem("checkin", R.string.nav_checkin, Icons.Rounded.CalendarMonth, "nav_checkin"),
    NavDestinationItem("wordbook", R.string.nav_wordbook, Icons.AutoMirrored.Rounded.MenuBook, "nav_wordbook")
)

class MainActivity : ComponentActivity() {
    private lateinit var pronunciationEngine: PronunciationEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pronunciationEngine = PronunciationEngine(applicationContext)
        setContent {
            PrinceEnglishTheme {
                AppNavigation(pronunciationEngine = pronunciationEngine)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::pronunciationEngine.isInitialized) {
            pronunciationEngine.release()
        }
    }
}

@Composable
fun AppNavigation(pronunciationEngine: PronunciationEngine) {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        val uid = user.uid
        val displayName = user.displayName ?: "小王子"
        key(uid) {
            AuthenticatedAppContent(
                currentUserId = uid,
                displayName = displayName,
                pronunciationEngine = pronunciationEngine
            )
        }
    }
}

@Composable
private fun AuthenticatedAppContent(
    currentUserId: String,
    displayName: String,
    pronunciationEngine: PronunciationEngine
) {
    val viewModel: PrinceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                PrinceViewModel(
                    currentUserId = currentUserId,
                    displayName = displayName,
                    catalogRepo = WordCatalogRepository(app),
                    progressRepo = PrinceProgressRepository(db),
                    pronunciationEngine = pronunciationEngine
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val selectedStage by viewModel.selectedStage.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val ttsStatus by pronunciationEngine.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(feedback) {
        val msg = feedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    LaunchedEffect(ttsStatus) {
        val msg = ttsStatus ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
    }

    if (session.isActive) {
        StudySessionScreen(
            session = session,
            onClose = viewModel::closeSession,
            onSpeak = { text, slow -> viewModel.speakWord(text, slow) },
            onPrevFlashcard = viewModel::previousFlashcard,
            onNextFlashcard = { markMistake -> viewModel.advanceFlashcard(markMistake) },
            onSelectOption = viewModel::submitMultipleChoiceOption,
            onTapSpellingTile = viewModel::tapSpellingTile,
            onPopSpellingTile = viewModel::popSpellingTile,
            onHintSpelling = viewModel::hintSpellingLetter,
            onSubmitSpelling = viewModel::submitSpellingAnswer,
            onNextQuestion = viewModel::nextQuizQuestion
        )
        return
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        TopDestinations.forEach { dest ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateToTab(dest.route) },
                                icon = { Icon(imageVector = dest.icon, contentDescription = stringResource(dest.labelRes)) },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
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
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        TopDestinations.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateToTab(dest.route) },
                                icon = { Icon(imageVector = dest.icon, contentDescription = stringResource(dest.labelRes)) },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxSize()
                    ) {
                        when (val state = dashboardState) {
                            UiState.Loading -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator()
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "正在打开小王子的英语绘本...",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            is UiState.Error -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(onClick = { navigateToTab("home") }) {
                                        Text("重试加载")
                                    }
                                }
                            }
                            is UiState.Success -> {
                                val data = state.data
                                NavHost(
                                    navController = navController,
                                    startDestination = "home"
                                ) {
                                    composable("home") {
                                        HomeScreen(
                                            data = data,
                                            selectedStage = selectedStage,
                                            onSelectStage = viewModel::selectStage,
                                            onStartDailyStudy = viewModel::startDailyStudy,
                                            onOpenMistakes = { navigateToTab("mistakes") },
                                            onOpenCheckIn = { navigateToTab("checkin") },
                                            onSpeakWord = { text -> viewModel.speakWord(text) }
                                        )
                                    }
                                    composable("mistakes") {
                                        MistakesScreen(
                                            data = data,
                                            onStartMistakeDrill = viewModel::startMistakeDrill,
                                            onMarkMastered = viewModel::markMistakeMastered,
                                            onSpeakWord = { text -> viewModel.speakWord(text) }
                                        )
                                    }
                                    composable("checkin") {
                                        CheckInScreen(
                                            data = data,
                                            onManualCheckIn = viewModel::performManualCheckIn
                                        )
                                    }
                                    composable("wordbook") {
                                        WordbookScreen(
                                            data = data,
                                            onSpeakWord = { text -> viewModel.speakWord(text) },
                                            onToggleMistake = viewModel::toggleWordMistake,
                                            onUpdateSettings = viewModel::updatePreferences,
                                            onSignOut = {
                                                GoogleAuthHelper.signOut(credentialManager, scope)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
