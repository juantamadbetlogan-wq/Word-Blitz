package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.auth.attemptAutoSignIn
import com.example.data.LocalGameStore
import com.example.data.WordRushRepository
import com.example.engine.PuzzleEngine
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.GamePlayScreen
import com.example.ui.screens.HomeHubScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.screens.WordSearchLoadingScreen
import com.example.ui.theme.WordRushTheme
import com.example.util.AdManager
import com.example.util.BackgroundMusicPlayer
import com.example.util.NetworkMonitor
import com.example.util.SoundEffects
import com.example.util.VoiceCoach
import com.example.viewmodel.WordRushViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WordRushTheme {
                WordRushApp()
            }
        }
    }
}

@Composable
fun WordRushApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val localGameStore = remember(context) { LocalGameStore(context.applicationContext) }
    val networkMonitor = remember(context) { NetworkMonitor(context.applicationContext) }
    val adManager = remember(context) { AdManager(context.applicationContext) }

    LaunchedEffect(adManager) {
        adManager.initialize()
    }

    DisposableEffect(networkMonitor) {
        onDispose { networkMonitor.release() }
    }

    val hasSeenWelcome by localGameStore.hasSeenWelcome.collectAsStateWithLifecycle(initialValue = null)
    val isOnline by networkMonitor.isOnline.collectAsStateWithLifecycle()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var showAuthGate by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                showAuthGate = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Attempt silent Google auto sign-in while showing the Word Search loading screen
    LaunchedEffect(Unit) {
        val credentialManager = CredentialManager.create(context)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                showAuthGate = false
            },
            onUnauthenticated = { /* Enter ready-to-play main hub directly */ },
            scope = scope
        )
        delay(1050L)
        showSplash = false
    }

    // Keep first launch straightforward: dismiss initial tutorial flag during splash
    LaunchedEffect(showSplash, hasSeenWelcome) {
        if (showSplash && hasSeenWelcome == false) {
            localGameStore.markWelcomeSeen()
        }
    }

    if (showSplash || hasSeenWelcome == null) {
        WordSearchLoadingScreen()
        return
    }

    if (hasSeenWelcome == false) {
        BackHandler {
            scope.launch { localGameStore.markWelcomeSeen() }
        }
        WelcomeScreen(
            onContinue = {
                scope.launch {
                    localGameStore.markWelcomeSeen()
                }
            }
        )
        return
    }

    val user = currentUser
    if (user == null && showAuthGate) {
        BackHandler {
            showAuthGate = false
        }
        AuthGateScreen(
            isOnline = isOnline,
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                showAuthGate = false
            },
            onContinueOffline = {
                showAuthGate = false
            },
            onShowTutorial = {
                showAuthGate = false
                scope.launch {
                    localGameStore.resetWelcomeForTutorial()
                }
            }
        )
    } else if (user != null) {
        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Word Player"
        key(uid) {
            val vm: WordRushViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        WordRushViewModel(
                            puzzleEngine = PuzzleEngine(app),
                            localGameStore = localGameStore,
                            repository = WordRushRepository(db),
                            currentUserId = uid,
                            playerDisplayName = displayName,
                            isOnline = networkMonitor.isOnline,
                            soundEffects = SoundEffects(),
                            voiceCoach = VoiceCoach(app),
                            backgroundMusicPlayer = BackgroundMusicPlayer()
                        )
                    }
                }
            )
            WordRushAuthenticatedOrOfflineHost(
                viewModel = vm,
                adManager = adManager,
                isSignedIn = true,
                onRequestSignInFromGuest = {},
                onSignedOut = {
                    showAuthGate = false
                    currentUser = null
                }
            )
        }
    } else {
        // Offline Guest mode — zero Firestore access, straightforward immediate play
        key("offline_guest") {
            val vm: WordRushViewModel = viewModel(
                key = "offline_guest",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        WordRushViewModel(
                            puzzleEngine = PuzzleEngine(app),
                            localGameStore = localGameStore,
                            repository = null,
                            currentUserId = null,
                            playerDisplayName = "Offline Player",
                            isOnline = networkMonitor.isOnline,
                            soundEffects = SoundEffects(),
                            voiceCoach = VoiceCoach(app),
                            backgroundMusicPlayer = BackgroundMusicPlayer()
                        )
                    }
                }
            )
            WordRushAuthenticatedOrOfflineHost(
                viewModel = vm,
                adManager = adManager,
                isSignedIn = false,
                onRequestSignInFromGuest = { showAuthGate = true },
                onSignedOut = {}
            )
        }
    }
}

@Composable
private fun WordRushAuthenticatedOrOfflineHost(
    viewModel: WordRushViewModel,
    adManager: AdManager,
    isSignedIn: Boolean,
    onRequestSignInFromGuest: () -> Unit,
    onSignedOut: () -> Unit
) {
    val activity = LocalContext.current as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.setAppInForeground(true)
                Lifecycle.Event.ON_PAUSE -> viewModel.setAppInForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.setAppInForeground(false)
        }
    }

    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val categoryRecords by viewModel.categoryRecords.collectAsStateWithLifecycle()
    val megaRecords by viewModel.megaRecords.collectAsStateWithLifecycle()
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val musicEnabled by viewModel.musicEnabled.collectAsStateWithLifecycle()
    val levelClearedAdSignal by viewModel.levelClearedAdSignal.collectAsStateWithLifecycle()
    val isRewardedAdReady by adManager.isRewardedAdReady.collectAsStateWithLifecycle()

    val session = activeSession
    if (session != null) {
        GamePlayScreen(
            session = session,
            currentUserId = viewModel.currentUserId,
            playerDisplayName = viewModel.playerDisplayName,
            categoryRecord = categoryRecords[session.category],
            megaRecord = megaRecords[session.category],
            soundEnabled = soundEnabled,
            musicEnabled = musicEnabled,
            levelClearedAdSignal = levelClearedAdSignal,
            isRewardedAdReady = isRewardedAdReady,
            onToggleSound = viewModel::toggleSound,
            onToggleMusic = viewModel::toggleMusic,
            onSwipeCellChanged = viewModel::onSwipeCellChanged,
            readDraggedWord = viewModel::readDraggedWord,
            onSubmitSelection = viewModel::submitSelection,
            onUseHint = viewModel::useHint,
            onRemixBoard = viewModel::remixCurrentBoard,
            onWatchHintAd = {
                viewModel.pauseForAd()
                adManager.showRewardedHintAd(
                    activity = activity,
                    onRewardEarned = { viewModel.grantAdHintAndResume() },
                    onUnavailable = { msg -> viewModel.onRewardedAdUnavailable(msg) }
                )
            },
            onShowLevelClearedAd = { onComplete ->
                adManager.showLevelClearedAd(activity, onComplete)
            },
            onLevelAdClosed = viewModel::onLevelClearedAdClosed,
            onFinishEarly = viewModel::finishRoundEarly,
            onPlayAgain = { mode -> viewModel.startNewGame(mode) },
            onExitToHub = viewModel::dismissSession
        )
    } else {
        HomeHubScreen(
            viewModel = viewModel,
            isSignedIn = isSignedIn,
            isRewardedAdReady = isRewardedAdReady,
            onWatchCoinsAd = {
                adManager.showRewardedHintAd(
                    activity = activity,
                    onRewardEarned = { viewModel.grantRewardedAdCoins(50) },
                    onUnavailable = { msg -> viewModel.onRewardedAdUnavailable(msg) }
                )
            },
            onRequestSignInFromGuest = onRequestSignInFromGuest,
            onSignedOut = onSignedOut
        )
    }
}
