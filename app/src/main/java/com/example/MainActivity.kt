package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccessGateStore
import com.example.data.AiQuestionGenerator
import com.example.data.AppLanguage
import com.example.data.AppScreen
import com.example.data.QuestionBank
import com.example.data.QuizRepository
import com.example.data.configureAppCheck
import com.example.data.signOutUser
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FriendsGateScreen
import com.example.ui.screens.GameScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.PodiumScreen
import com.example.ui.theme.TeamQuizTheme
import com.example.viewmodel.QuizViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            TeamQuizTheme {
                TeamQuizApp()
            }
        }
    }
}

@Composable
fun TeamQuizApp() {
    val context = LocalContext.current
    val accessGateStore = remember(context) { AccessGateStore(context.applicationContext) }
    var isUnlocked by remember { mutableStateOf(accessGateStore.isUnlocked()) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var preAuthLanguage by remember { mutableStateOf(AppLanguage.EN) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (!isUnlocked) {
        FriendsGateScreen(
            language = preAuthLanguage,
            onToggleLanguage = {
                preAuthLanguage = if (preAuthLanguage == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN
            },
            onVerifyCredentials = { username, password ->
                accessGateStore.verifyAndUnlock(username, password)
            },
            onUnlocked = { isUnlocked = true }
        )
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            language = preAuthLanguage,
            onToggleLanguage = {
                preAuthLanguage = if (preAuthLanguage == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN
            },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedTeamQuiz(
                currentUserId = user.uid,
                initialDisplayName = user.displayName?.substringBefore(" ") ?: "",
                accessGateStore = accessGateStore,
                onLockApp = {
                    accessGateStore.lock()
                    isUnlocked = false
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedTeamQuiz(
    currentUserId: String,
    initialDisplayName: String,
    accessGateStore: AccessGateStore,
    onLockApp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: QuizViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = QuizRepository(db)
                val questionBank = QuestionBank(app.applicationContext)
                val aiGenerator = AiQuestionGenerator()
                QuizViewModel(
                    repository = repo,
                    questionBank = questionBank,
                    aiGenerator = aiGenerator,
                    accessGateStore = accessGateStore,
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName
                )
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val onSignOut: () -> Unit = {
        viewModel.detachRoomListeners()
        signOutUser(credentialManager = credentialManager, scope = scope)
    }

    val onLockWithCleanup: () -> Unit = {
        viewModel.detachRoomListeners()
        onLockApp()
    }

    AnimatedContent(
        targetState = state.screen,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "screen_router"
    ) { screen ->
        when (screen) {
            AppScreen.HOME -> HomeScreen(
                state = state,
                onToggleLanguage = viewModel::toggleLanguage,
                onLockApp = onLockWithCleanup,
                onSignOut = onSignOut,
                onNameChange = viewModel::updateDisplayName,
                onAvatarSelect = viewModel::selectAvatar,
                onCategorySelect = viewModel::selectCategory,
                onQuestionModeSelect = viewModel::selectQuestionMode,
                onResetSeen = viewModel::resetSeenQuestions,
                onJoinCodeChange = viewModel::updateJoinCode,
                onCreateRoom = viewModel::createRoom,
                onJoinRoom = viewModel::joinRoom,
                onDeleteRoom = viewModel::deleteRoom,
                onDismissBanner = viewModel::clearBanner
            )
            AppScreen.LOBBY -> LobbyScreen(
                state = state,
                onToggleLanguage = viewModel::toggleLanguage,
                onLeave = viewModel::leaveToHome,
                onDeleteRoom = viewModel::deleteActiveRoom,
                onCategoryChange = viewModel::selectCategory,
                onQuestionModeSelect = viewModel::selectQuestionMode,
                onStartGame = viewModel::startGame,
                onPlayClassicInstead = viewModel::switchToClassicAndStart,
                onDismissBanner = viewModel::clearBanner,
                onToggleChat = viewModel::toggleChat,
                onSendMessage = viewModel::sendChatMessage,
                onSendReaction = viewModel::sendReaction
            )
            AppScreen.GAME -> GameScreen(
                state = state,
                onToggleLanguage = viewModel::toggleLanguage,
                onSelectOption = viewModel::submitAnswer,
                onNextQuestion = viewModel::advanceNextQuestion,
                onLeave = viewModel::leaveToHome,
                onDeleteRoom = viewModel::deleteActiveRoom,
                onToggleChat = viewModel::toggleChat,
                onSendMessage = viewModel::sendChatMessage,
                onSendReaction = viewModel::sendReaction
            )
            AppScreen.PODIUM -> PodiumScreen(
                state = state,
                onToggleLanguage = viewModel::toggleLanguage,
                onPlayAgain = viewModel::playAgain,
                onGoHome = viewModel::leaveToHome,
                onDeleteRoom = viewModel::deleteActiveRoom
            )
        }
    }
}
