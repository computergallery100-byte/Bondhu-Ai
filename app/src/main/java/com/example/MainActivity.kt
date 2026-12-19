package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.PreferencesManager
import com.example.core.VoiceManager
import com.example.core.configureAppCheck
import com.example.data.BondhuAiRepository
import com.example.data.FirestoreRepository
import com.example.data.GuestLocalDatabase
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageAskScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PdfAssistantScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.screens.WritingStudioScreen
import com.example.ui.state.BondhuAppViewModel
import com.example.ui.theme.BondhuAITheme

object BondhuRoutes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val AUTH = "auth"
    const val HOME = "home"
    const val HISTORY = "history"
    const val TOOLS = "tools"
    const val PROFILE = "profile"
    const val CHAT = "chat"
    const val VOICE = "voice"
    const val IMAGE = "image"
    const val PDF = "pdf"
    const val WRITING = "writing"
}

private data class BottomTab(
    val route: String,
    val labelBn: String,
    val labelEn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    BottomTab(BondhuRoutes.HOME, "হোম", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    BottomTab(BondhuRoutes.HISTORY, "হিস্ট্রি", "History", Icons.Filled.History, Icons.Outlined.History),
    BottomTab(BondhuRoutes.TOOLS, "টুলস", "Tools", Icons.Filled.GridView, Icons.Outlined.GridView),
    BottomTab(BondhuRoutes.PROFILE, "প্রোফাইল", "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure Firebase App Check with launch intent BEFORE setContent, ViewModels, or any Firebase call.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val context = applicationContext
            val appViewModel: BondhuAppViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        BondhuAppViewModel(
                            appContext = context,
                            preferencesManager = PreferencesManager(context),
                            firestoreRepository = FirestoreRepository(context),
                            guestDb = GuestLocalDatabase.getInstance(context),
                            aiRepository = BondhuAiRepository()
                        )
                    }
                }
            )
            val preferences by appViewModel.preferences.collectAsStateWithLifecycle()

            BondhuAITheme(themeMode = preferences.themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    BondhuRootApp(viewModel = appViewModel)
                }
            }
        }
    }
}

@Composable
fun BondhuRootApp(viewModel: BondhuAppViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val prefsLoaded by viewModel.preferencesLoaded.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val authBusy by viewModel.authBusy.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val historyError by viewModel.historyError.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatGenerating by viewModel.chatGenerating.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val imageState by viewModel.imageState.collectAsStateWithLifecycle()
    val pdfLoadState by viewModel.pdfLoadState.collectAsStateWithLifecycle()
    val pdfLoadingFile by viewModel.pdfLoadingFile.collectAsStateWithLifecycle()
    val pdfAiState by viewModel.pdfAiState.collectAsStateWithLifecycle()
    val writingState by viewModel.writingState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val accountDeleteBusy by viewModel.accountDeleteBusy.collectAsStateWithLifecycle()
    val needsReauthForDelete by viewModel.needsReauthForDelete.collectAsStateWithLifecycle()

    val isBengali = preferences.language == "bn"
    val voiceManager = remember { VoiceManager(context.applicationContext) }
    val snackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(Unit) {
        onDispose { voiceManager.release() }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val showChrome = currentRoute in mainTabs.map { it.route }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showChrome && !useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelEn
                                    )
                                },
                                label = { Text(if (isBengali) tab.labelBn else tab.labelEn) },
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
                if (showChrome && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelEn
                                    )
                                },
                                label = { Text(if (isBengali) tab.labelBn else tab.labelEn) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = BondhuRoutes.SPLASH
                    ) {
                        composable(BondhuRoutes.SPLASH) {
                            SplashScreen(
                                isReady = prefsLoaded,
                                isBengali = isBengali,
                                onFinished = {
                                    val dest = when {
                                        !preferences.onboardingCompleted -> BondhuRoutes.ONBOARDING
                                        currentUser == null && !preferences.isGuestMode -> BondhuRoutes.AUTH
                                        else -> BondhuRoutes.HOME
                                    }
                                    navController.navigate(dest) {
                                        popUpTo(BondhuRoutes.SPLASH) { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(BondhuRoutes.ONBOARDING) {
                            OnboardingScreen(
                                isBengali = isBengali,
                                onLanguageChange = viewModel::setLanguage,
                                onComplete = {
                                    viewModel.completeOnboarding()
                                    val dest = if (currentUser != null) BondhuRoutes.HOME else BondhuRoutes.AUTH
                                    navController.navigate(dest) {
                                        popUpTo(BondhuRoutes.ONBOARDING) { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(BondhuRoutes.AUTH) {
                            AuthScreen(
                                isBengali = isBengali,
                                isBusy = authBusy,
                                errorMessage = authError,
                                onGoogleSignIn = {
                                    viewModel.signInWithGoogle(context) {
                                        navController.navigate(BondhuRoutes.HOME) {
                                            popUpTo(BondhuRoutes.AUTH) { inclusive = true }
                                        }
                                    }
                                },
                                onContinueAsGuest = {
                                    viewModel.continueAsGuest()
                                    navController.navigate(BondhuRoutes.HOME) {
                                        popUpTo(BondhuRoutes.AUTH) { inclusive = true }
                                    }
                                },
                                onClearError = viewModel::clearAuthError
                            )
                        }

                        composable(BondhuRoutes.HOME) {
                            HomeScreen(
                                currentUser = currentUser,
                                isBengali = isBengali,
                                conversations = conversations,
                                onSendPrompt = { prompt ->
                                    viewModel.startNewConversation("chat")
                                    viewModel.queueChatPrompt(prompt)
                                    navController.navigate(BondhuRoutes.CHAT)
                                },
                                onOpenChat = {
                                    viewModel.startNewConversation("chat")
                                    navController.navigate(BondhuRoutes.CHAT)
                                },
                                onOpenVoice = { navController.navigate(BondhuRoutes.VOICE) },
                                onOpenImage = { navController.navigate(BondhuRoutes.IMAGE) },
                                onOpenPdf = { navController.navigate(BondhuRoutes.PDF) },
                                onOpenWriting = { navController.navigate(BondhuRoutes.WRITING) },
                                onOpenLearn = {
                                    viewModel.startNewConversation("chat")
                                    viewModel.queueChatPrompt(
                                        if (isBengali) "আমাকে একটি মজার ও দরকারী বিষয় সহজ বাংলায় শেখাও।"
                                        else "Teach me one fascinating and useful concept step by step."
                                    )
                                    navController.navigate(BondhuRoutes.CHAT)
                                },
                                onOpenConversation = { conv ->
                                    viewModel.openConversation(conv.id, conv.toolType)
                                    navController.navigate(BondhuRoutes.CHAT)
                                },
                                onDeleteConversation = viewModel::deleteConversation,
                                onOpenSettings = { navigateToTab(BondhuRoutes.PROFILE) },
                                onOpenHistory = { navigateToTab(BondhuRoutes.HISTORY) },
                                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            )
                        }

                        composable(BondhuRoutes.HISTORY) {
                            HistoryScreen(
                                conversations = conversations,
                                isSignedIn = currentUser != null,
                                historyError = historyError,
                                isBengali = isBengali,
                                onOpenConversation = { conv ->
                                    viewModel.openConversation(conv.id, conv.toolType)
                                    navController.navigate(BondhuRoutes.CHAT)
                                },
                                onRenameConversation = viewModel::renameConversation,
                                onDeleteConversation = viewModel::deleteConversation,
                                onDeleteAll = viewModel::deleteAllHistory,
                                onNewChat = {
                                    viewModel.startNewConversation("chat")
                                    navController.navigate(BondhuRoutes.CHAT)
                                },
                                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            )
                        }

                        composable(BondhuRoutes.TOOLS) {
                            ToolsHubScreen(
                                isBengali = isBengali,
                                onOpenChat = {
                                    viewModel.startNewConversation("chat")
                                    navController.navigate(BondhuRoutes.CHAT)
                                },
                                onOpenVoice = { navController.navigate(BondhuRoutes.VOICE) },
                                onOpenImage = { navController.navigate(BondhuRoutes.IMAGE) },
                                onOpenPdf = { navController.navigate(BondhuRoutes.PDF) },
                                onOpenWriting = { navController.navigate(BondhuRoutes.WRITING) },
                                onOpenLearn = {
                                    viewModel.startNewConversation("chat")
                                    viewModel.queueChatPrompt(
                                        if (isBengali) "আমাকে আজ একটি নতুন দক্ষতা বা বিজ্ঞানের ধারণা সহজভাবে শেখাও।"
                                        else "Teach me a practical new concept step by step."
                                    )
                                    navController.navigate(BondhuRoutes.CHAT)
                                },
                                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            )
                        }

                        composable(BondhuRoutes.PROFILE) {
                            ProfileSettingsScreen(
                                currentUser = currentUser,
                                preferences = preferences,
                                accountDeleteBusy = accountDeleteBusy,
                                needsReauthForDelete = needsReauthForDelete,
                                onLanguageChange = viewModel::setLanguage,
                                onThemeChange = viewModel::setThemeMode,
                                onVoiceLanguageChange = viewModel::setVoiceLanguage,
                                onSpeechRateChange = viewModel::setSpeechRate,
                                onClearHistory = viewModel::deleteAllHistory,
                                onReportIssue = { reason ->
                                    viewModel.reportAiResponse("User-submitted general AI feedback", reason)
                                },
                                onGoogleSignIn = {
                                    viewModel.signInWithGoogle(context) {
                                        viewModel.showToast(if (isBengali) "সাইন ইন সফল হয়েছে!" else "Signed in with Google!")
                                    }
                                },
                                onSignOut = {
                                    viewModel.signOut(context) {
                                        navController.navigate(BondhuRoutes.AUTH) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                },
                                onDeleteAccount = {
                                    viewModel.deleteAccount(context) {
                                        navController.navigate(BondhuRoutes.AUTH) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                },
                                onReauthAndDelete = {
                                    viewModel.reauthenticateAndDeleteAccount(context) {
                                        navController.navigate(BondhuRoutes.AUTH) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                },
                                onInfoToast = viewModel::showToast,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            )
                        }

                        composable(BondhuRoutes.CHAT) {
                            LaunchedEffect(Unit) {
                                val pending = viewModel.consumePendingChatPrompt()
                                if (!pending.isNullOrBlank()) {
                                    viewModel.sendMessage(pending)
                                }
                            }
                            ChatScreen(
                                messages = chatMessages,
                                isGenerating = chatGenerating,
                                errorMessage = chatError,
                                isBengali = isBengali,
                                onBack = { navController.popBackStack() },
                                onSendMessage = { viewModel.sendMessage(it) },
                                onStopGeneration = viewModel::stopGeneration,
                                onRegenerate = viewModel::regenerateLastResponse,
                                onRetryFailed = viewModel::retryLastFailed,
                                onNewChat = { viewModel.startNewConversation("chat") },
                                onClearChat = viewModel::clearActiveConversation,
                                onSpeakText = { text ->
                                    voiceManager.speak(text, preferences.voiceLanguage, preferences.speechRate)
                                },
                                onOpenVoice = { navController.navigate(BondhuRoutes.VOICE) },
                                onReportResponse = viewModel::reportAiResponse,
                                onCopiedNotice = {
                                    viewModel.showToast(if (isBengali) "কপি করা হয়েছে" else "Copied to clipboard")
                                }
                            )
                        }

                        composable(BondhuRoutes.VOICE) {
                            VoiceAssistantScreen(
                                voiceManager = voiceManager,
                                aiRepository = viewModel.aiRepository,
                                voiceLocale = preferences.voiceLanguage,
                                speechRate = preferences.speechRate,
                                isBengali = isBengali,
                                onVoiceLocaleChange = viewModel::setVoiceLanguage,
                                onBack = { navController.popBackStack() },
                                onCopiedNotice = {
                                    viewModel.showToast(if (isBengali) "কপি করা হয়েছে" else "Copied to clipboard")
                                }
                            )
                        }

                        composable(BondhuRoutes.IMAGE) {
                            ImageAskScreen(
                                state = imageState,
                                consentAccepted = preferences.mediaUploadConsentAccepted,
                                isBengali = isBengali,
                                onAcceptConsent = viewModel::acceptMediaConsent,
                                onAnalyzeImage = viewModel::analyzeImage,
                                onReset = viewModel::resetImageState,
                                onBack = { navController.popBackStack() },
                                onCopiedNotice = {
                                    viewModel.showToast(if (isBengali) "কপি করা হয়েছে" else "Copied to clipboard")
                                }
                            )
                        }

                        composable(BondhuRoutes.PDF) {
                            PdfAssistantScreen(
                                pdfLoadState = pdfLoadState,
                                isLoadingFile = pdfLoadingFile,
                                aiState = pdfAiState,
                                consentAccepted = preferences.mediaUploadConsentAccepted,
                                isBengali = isBengali,
                                onAcceptConsent = viewModel::acceptMediaConsent,
                                onPickPdf = viewModel::loadPdf,
                                onClearPdf = viewModel::clearPdf,
                                onRunTask = viewModel::runPdfTask,
                                onBack = { navController.popBackStack() },
                                onCopiedNotice = {
                                    viewModel.showToast(if (isBengali) "কপি করা হয়েছে" else "Copied to clipboard")
                                }
                            )
                        }

                        composable(BondhuRoutes.WRITING) {
                            WritingStudioScreen(
                                state = writingState,
                                defaultLanguage = preferences.language,
                                isBengali = isBengali,
                                onGenerate = viewModel::generateWriting,
                                onReset = viewModel::resetWritingState,
                                onBack = { navController.popBackStack() },
                                onCopiedNotice = {
                                    viewModel.showToast(if (isBengali) "কপি করা হয়েছে" else "Copied to clipboard")
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
