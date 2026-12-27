package com.example

import android.app.Application
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.delay
import com.example.game.AuthPromptState
import com.example.game.BackgroundMusicPlayer
import com.example.game.CampaignData
import com.example.game.CampaignPage
import com.example.game.DevelopmentAccessConfig
import com.example.game.DisplayRefreshRatePolicy
import com.example.game.GamePreferences
import com.example.game.GameScreen
import com.example.game.GameViewModel
import com.example.game.MusicPlaybackMode
import com.example.game.GoogleAuthHelper
import com.example.game.GoogleSignInCancelledException
import com.example.game.HomeMusicPolicy
import com.example.game.PlayerProfileRepository
import com.example.game.ProgressionSystem
import com.example.game.authStateFlow
import com.example.ui.AuthOverlay
import com.example.ui.BattlefieldCanvas
import com.example.ui.CampaignSelectOverlay
import com.example.ui.ConnectionLostOverlay
import com.example.ui.ControlsOverlay
import com.example.ui.EquipmentOverlay
import com.example.ui.GameHud
import com.example.ui.GameOverOverlay
import com.example.ui.LoadingOverlay
import com.example.ui.NowPlayingBanner
import com.example.ui.PauseOverlay
import com.example.ui.ProfileOverlay
import com.example.ui.SettingsModalTab
import com.example.ui.Stage1VictoryOverlay
import com.example.ui.StageClearOverlay
import com.example.ui.StoreOverlay
import com.example.ui.SystemSettingsModal
import com.example.ui.TitleOverlay
import com.example.ui.VersionHistoryModal
import com.example.ui.theme.RhdTheme
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalSurface
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GamePreferences.purgeLegacyGuestData(this)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        enableEdgeToEdge()
        hideSystemBars()

        setContent {
            RhdTheme {
                RhdSessionRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun hideSystemBars() {
        runCatching {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
private fun RhdSessionRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLocalSandbox = remember { DevelopmentAccessConfig.isSandboxActive() }
    val auth = remember(isLocalSandbox) {
        if (isLocalSandbox) null else GoogleAuthHelper.getFirebaseAuth(context)
    }
    val currentUser by remember(auth, isLocalSandbox) {
        if (isLocalSandbox) flowOf(null) else (auth?.authStateFlow() ?: flowOf(null))
    }.collectAsStateWithLifecycle(initialValue = if (isLocalSandbox) null else auth?.currentUser)

    val musicPlayer = remember(context) {
        BackgroundMusicPlayer(context.applicationContext)
    }
    DisposableEffect(musicPlayer) {
        onDispose { musicPlayer.release() }
    }

    val sessionKey = if (isLocalSandbox) {
        DevelopmentAccessConfig.SANDBOX_USER_ID
    } else {
        currentUser?.uid ?: "unauthenticated"
    }

    key(sessionKey) {
        val app = context.applicationContext as Application
        val uid = if (isLocalSandbox) null else currentUser?.uid
        val repository = remember(sessionKey, isLocalSandbox) {
            if (!isLocalSandbox && !uid.isNullOrBlank()) {
                runCatching {
                    val firestore = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    PlayerProfileRepository(firestore)
                }.getOrNull()
            } else {
                null
            }
        }
        val viewModel: GameViewModel = viewModel(
            key = sessionKey,
            factory = viewModelFactory {
                initializer {
                    GameViewModel(
                        application = app,
                        repository = repository,
                        currentUserId = uid,
                        isLocalSandboxMode = isLocalSandbox
                    )
                }
            }
        )

        RhdApp(
            viewModel = viewModel,
            musicPlayer = musicPlayer,
            onSignOut = {
                if (isLocalSandbox) return@RhdApp
                scope.launch {
                    viewModel.prepareForSignOutAndAwait()
                    GoogleAuthHelper.signOut(context)
                }
            }
        )
    }
}

@Composable
private fun RhdApp(
    viewModel: GameViewModel,
    musicPlayer: BackgroundMusicPlayer,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val isFullMapOpen by viewModel.isFullMapOpen.collectAsStateWithLifecycle()
    val isCosmeticPreviewOpen by viewModel.isCosmeticPreviewOpen.collectAsStateWithLifecycle()
    val loadingState by viewModel.loadingState.collectAsStateWithLifecycle()
    val connectionLost by viewModel.connectionLost.collectAsStateWithLifecycle()
    val isRetrying by viewModel.isRetryingConnection.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()
    val shopFeedback by viewModel.shopFeedback.collectAsStateWithLifecycle()
    val authPrompt by viewModel.authPrompt.collectAsStateWithLifecycle()
    val profileLoaded by viewModel.profileLoaded.collectAsStateWithLifecycle()
    val playerId by viewModel.playerId.collectAsStateWithLifecycle()
    val isPlayUnlocked = (viewModel.isAuthenticated || viewModel.isLocalSandbox) && profileLoaded
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val renderTick by viewModel.renderTick.collectAsStateWithLifecycle()
    val graphicsPreset by viewModel.graphicsPreset.collectAsStateWithLifecycle()
    val adaptivePerformanceEnabled by viewModel.adaptivePerformanceEnabled.collectAsStateWithLifecycle()
    val performanceSnapshot by viewModel.performanceSnapshot.collectAsStateWithLifecycle()
    val audioSettings by viewModel.audioSettings.collectAsStateWithLifecycle()
    val musicSettings by viewModel.musicSettings.collectAsStateWithLifecycle()
    val activeMusicTrack by viewModel.activeMusicTrack.collectAsStateWithLifecycle()
    val nowPlayingNotification by viewModel.nowPlayingNotification.collectAsStateWithLifecycle()
    val previewingTrackId by musicPlayer.previewingTrackId.collectAsStateWithLifecycle()
    val difficulty by viewModel.difficulty.collectAsStateWithLifecycle()
    val movementMode by viewModel.movementMode.collectAsStateWithLifecycle()
    val shootingMode by viewModel.shootingMode.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestScore.collectAsStateWithLifecycle()
    val bestWave by viewModel.bestWave.collectAsStateWithLifecycle()
    val totalPlaytimeSeconds by viewModel.totalPlaytimeSeconds.collectAsStateWithLifecycle()
    val totalWins by viewModel.totalWins.collectAsStateWithLifecycle()
    val totalLosses by viewModel.totalLosses.collectAsStateWithLifecycle()
    val unlockedGlobalStage by viewModel.unlockedGlobalStage.collectAsStateWithLifecycle()
    val stageStars by viewModel.stageStars.collectAsStateWithLifecycle()
    val selectedChapterIndex by viewModel.selectedChapterIndex.collectAsStateWithLifecycle()
    val campaignPage by viewModel.campaignPage.collectAsStateWithLifecycle()
    val selectedStage by viewModel.selectedStage.collectAsStateWithLifecycle()
    val armory by viewModel.armory.collectAsStateWithLifecycle()
    val inventoryFilterPrefs by viewModel.inventoryFilterPrefs.collectAsStateWithLifecycle()
    val inventorySearchQuery by viewModel.inventorySearchQuery.collectAsStateWithLifecycle()
    val inventoryCategoryCounts by viewModel.inventoryCategoryCounts.collectAsStateWithLifecycle()
    val inventoryPages by viewModel.inventoryPages.collectAsStateWithLifecycle()
    val visibleInventoryLimit by viewModel.visibleInventoryLimit.collectAsStateWithLifecycle()

    var activeSettingsTab by remember { mutableStateOf<SettingsModalTab?>(null) }
    var showVersionHistory by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(context, viewModel) {
        val callbacks = object : android.content.ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: android.content.res.Configuration) = Unit
            @Deprecated("Deprecated in Java")
            override fun onLowMemory() {
                viewModel.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
            }
            override fun onTrimMemory(level: Int) {
                viewModel.onTrimMemory(level)
            }
        }
        context.applicationContext.registerComponentCallbacks(callbacks)
        onDispose {
            context.applicationContext.unregisterComponentCallbacks(callbacks)
        }
    }

    LaunchedEffect(performanceSnapshot.targetFpsTier, context) {
        val activity = context as? android.app.Activity ?: return@LaunchedEffect
        DisplayRefreshRatePolicy.applyPreferredDisplayMode(
            window = activity.window,
            targetFps = performanceSnapshot.targetFpsTier.fps
        )
    }
    var isAppInForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    val currentScreenState by rememberUpdatedState(screen)
    val currentAudioSettingsState by rememberUpdatedState(audioSettings)

    val shouldPlayMusic = HomeMusicPolicy.shouldPlayHomeMusic(
        isAppInForeground = isAppInForeground,
        screen = screen,
        audioSettings = audioSettings
    )

    LaunchedEffect(activeMusicTrack, musicPlayer) {
        musicPlayer.setTrack(activeMusicTrack)
    }

    LaunchedEffect(audioSettings, musicPlayer) {
        musicPlayer.setTargetVolume(audioSettings.effectiveMusicVolume())
    }

    LaunchedEffect(shouldPlayMusic, musicPlayer) {
        musicPlayer.setShouldPlay(shouldPlayMusic)
    }

    LaunchedEffect(musicSettings.mode, musicPlayer) {
        musicPlayer.setLooping(musicSettings.mode == MusicPlaybackMode.SINGLE_TRACK)
    }

    val currentViewModelState by rememberUpdatedState(viewModel)
    LaunchedEffect(musicPlayer) {
        musicPlayer.setOnMainCompletion {
            if (currentViewModelState.musicSettings.value.mode == MusicPlaybackMode.RANDOM_ON_LAUNCH) {
                currentViewModelState.skipToNextRandomMusicTrack()
            }
        }
    }

    LaunchedEffect(activeSettingsTab, screen, connectionLost, authPrompt, isAppInForeground, musicPlayer) {
        if (activeSettingsTab != SettingsModalTab.MUSIC ||
            !isAppInForeground ||
            connectionLost ||
            authPrompt != AuthPromptState.Hidden ||
            (screen != GameScreen.MENU && screen != GameScreen.PAUSED)
        ) {
            musicPlayer.stopPreview()
        }
    }

    val showNowPlayingBanner = nowPlayingNotification != null &&
        shouldPlayMusic &&
        previewingTrackId == null &&
        !connectionLost &&
        authPrompt == AuthPromptState.Hidden

    LaunchedEffect(previewingTrackId) {
        if (previewingTrackId != null) {
            nowPlayingNotification?.let { viewModel.dismissNowPlayingNotification(it.eventId) }
        }
    }

    LaunchedEffect(nowPlayingNotification?.eventId, showNowPlayingBanner) {
        val note = nowPlayingNotification ?: return@LaunchedEffect
        if (!showNowPlayingBanner) return@LaunchedEffect
        delay(15000L)
        viewModel.dismissNowPlayingNotification(note.eventId)
    }

    DisposableEffect(lifecycleOwner, viewModel, musicPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppInForeground = true
                    musicPlayer.setShouldPlay(
                        HomeMusicPolicy.shouldPlayHomeMusic(
                            isAppInForeground = true,
                            screen = currentScreenState,
                            audioSettings = currentAudioSettingsState
                        )
                    )
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isAppInForeground = false
                    musicPlayer.pauseImmediate()
                    viewModel.flushAllOnExit(pauseGame = true)
                }
                Lifecycle.Event.ON_STOP -> {
                    isAppInForeground = false
                    musicPlayer.pauseImmediate()
                    viewModel.flushAllOnExit(pauseGame = false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val density = LocalDensity.current.density

    LaunchedEffect(screen, isFullMapOpen, isCosmeticPreviewOpen, connectionLost, authPrompt, isPlayUnlocked) {
        if (screen != GameScreen.PLAYING || isFullMapOpen || isCosmeticPreviewOpen || connectionLost || authPrompt != AuthPromptState.Hidden || !isPlayUnlocked) {
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dt = (nowNanos - lastNanos) / 1_000_000_000f
                    viewModel.tickFrame(dt)
                }
                lastNanos = nowNanos
            }
        }
    }

    LaunchedEffect(screen, isPlayUnlocked) {
        val requiresAccount = screen == GameScreen.CAMPAIGN ||
            screen == GameScreen.STORE ||
            screen == GameScreen.EQUIPMENT ||
            screen == GameScreen.PLAYING ||
            screen == GameScreen.PAUSED ||
            screen == GameScreen.STAGE_CLEAR ||
            screen == GameScreen.GAME_OVER
        if (requiresAccount && !isPlayUnlocked) {
            viewModel.returnToMenu()
            viewModel.openAuthPrompt()
        }
    }

    BackHandler(
        enabled = isFullMapOpen ||
            isCosmeticPreviewOpen ||
            showVersionHistory ||
            activeSettingsTab != null ||
            authPrompt != AuthPromptState.Hidden ||
            (screen != GameScreen.MENU && screen != GameScreen.LOADING)
    ) {
        if (authPrompt != AuthPromptState.Hidden) {
            if (!isSigningIn) {
                authError = null
                viewModel.dismissAuthPrompt()
            }
            return@BackHandler
        }
        if (isCosmeticPreviewOpen) {
            viewModel.closeCosmeticPreview()
            return@BackHandler
        }
        if (isFullMapOpen) {
            viewModel.closeFullMap()
            return@BackHandler
        }
        if (showVersionHistory) {
            showVersionHistory = false
            return@BackHandler
        }
        if (activeSettingsTab != null) {
            activeSettingsTab = null
            return@BackHandler
        }
        if (connectionLost) return@BackHandler
        when (screen) {
            GameScreen.CAMPAIGN -> {
                if (campaignPage == CampaignPage.STAGES) {
                    viewModel.backToChapterSelection()
                } else {
                    viewModel.returnToMenu()
                }
            }
            GameScreen.STORE, GameScreen.EQUIPMENT, GameScreen.PROFILE -> viewModel.closeHubSection()
            GameScreen.PLAYING -> if (!hud.isPlayerDying && !hud.isPlayerCelebrating) viewModel.pause()
            GameScreen.PAUSED -> viewModel.resume()
            GameScreen.STAGE_CLEAR, GameScreen.GAME_OVER -> viewModel.openCampaign()
            GameScreen.MENU, GameScreen.LOADING -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                viewModel.onViewportChanged(
                    widthPx = size.width.toFloat(),
                    heightPx = size.height.toFloat(),
                    density = density
                )
            }
    ) {
        val displayFrontier = CampaignData.getStage(unlockedGlobalStage)
        val renderHomeScreen: @Composable () -> Unit = {
            TitleOverlay(
                playerId = playerId,
                isAuthenticated = viewModel.isAuthenticated,
                isPlayUnlocked = isPlayUnlocked,
                isLocalTestMode = viewModel.isLocalSandbox,
                bestScore = bestScore,
                bestWave = bestWave,
                credits = armory.credits,
                gems = armory.gems,
                playerLevel = armory.playerLevel,
                ownedCount = armory.totalOwnedItemsCount(),
                unlockedStageLabel = "CH ${displayFrontier.chapterNumber} • STAGE ${displayFrontier.stageNumber}",
                difficulty = difficulty,
                graphicsPreset = graphicsPreset,
                audioSettings = audioSettings,
                activeMusicTitle = activeMusicTrack?.title ?: "Aphelion",
                onSelectDifficulty = viewModel::selectDifficulty,
                onSelectGraphicsPreset = viewModel::selectGraphicsPreset,
                onOpenGraphicsSettings = { activeSettingsTab = SettingsModalTab.GRAPHICS },
                onOpenMusicSettings = { activeSettingsTab = SettingsModalTab.MUSIC },
                onOpenAudioSettings = { activeSettingsTab = SettingsModalTab.AUDIO },
                onOpenControls = { activeSettingsTab = SettingsModalTab.CONTROLS },
                onOpenVersionHistory = { showVersionHistory = true },
                onOpenCampaign = viewModel::openCampaign,
                onOpenStore = { viewModel.openStore(GameScreen.MENU) },
                onOpenEquipment = { viewModel.openEquipment(GameScreen.MENU) },
                onDeploy = viewModel::deploy,
                onSignIn = viewModel::openAuthPrompt,
                onSignOut = onSignOut,
                totalPlaytimeSeconds = totalPlaytimeSeconds,
                stagesCleared = stageStars.count { it.value > 0 },
                totalWins = totalWins,
                totalLosses = totalLosses,
                onOpenProfile = { viewModel.openProfile(GameScreen.MENU) },
                stageMapResId = displayFrontier.mapBackgroundRes,
                stageMapTint = displayFrontier.mapTheme.groundTint,
                stageMapLabel = "${displayFrontier.mapTheme.displayName} • ${displayFrontier.mapCode}"
            )
        }

        when (screen) {
            GameScreen.LOADING -> {
                LoadingOverlay(
                    state = loadingState,
                    onRetry = viewModel::retryStartupOrReconnect
                )
            }

            GameScreen.MENU -> renderHomeScreen()

            GameScreen.CAMPAIGN -> {
                if (!isPlayUnlocked) {
                    renderHomeScreen()
                } else {
                    CampaignSelectOverlay(
                        selectedChapterIndex = selectedChapterIndex,
                        selectedStage = selectedStage,
                        unlockedGlobalStage = unlockedGlobalStage,
                        stageStars = stageStars,
                        difficulty = difficulty,
                        credits = armory.credits,
                        ownedCount = armory.totalOwnedItemsCount(),
                        onSelectChapter = viewModel::selectChapter,
                        onSelectStage = viewModel::selectStage,
                        onDeployStage = viewModel::deployStage,
                        onOpenStore = { viewModel.openStore(GameScreen.CAMPAIGN) },
                        onOpenEquipment = { viewModel.openEquipment(GameScreen.CAMPAIGN) },
                        onBack = viewModel::returnToMenu,
                        campaignPage = campaignPage,
                        onOpenChapterStages = viewModel::openChapterStages,
                        onBackToChapters = viewModel::backToChapterSelection,
                        isAuthenticated = viewModel.isAuthenticated,
                        isLocalTestMode = viewModel.isLocalSandbox,
                        playerId = playerId,
                        onSignIn = viewModel::openAuthPrompt
                    )
                }
            }

            GameScreen.STORE -> {
                if (!isPlayUnlocked) {
                    renderHomeScreen()
                } else {
                    StoreOverlay(
                        armory = armory,
                        inMissionPause = viewModel.isHubInMissionPause(),
                        onUnlockOrUpgradeWeapon = viewModel::unlockOrUpgradeWeapon,
                        onUpgradeArmor = viewModel::upgradeArmor,
                        onBuyHealthBoost = viewModel::buyHealthBoost,
                        onBuyGear = viewModel::buyGear,
                        onBuySetCrate = viewModel::buySetSupplyCrate,
                        favoredSetId = ProgressionSystem.favoredSetForChapter(selectedChapterIndex),
                        onOpenEquipment = { viewModel.openEquipment(GameScreen.STORE) },
                        onBack = viewModel::closeHubSection,
                        earnedInMissionCredits = hud.earnedCredits,
                        playerHpRatio = if (hud.maxHp > 0f) hud.hp / hud.maxHp else 1f,
                        playerShieldRatio = if (hud.maxShield > 0f) hud.shield / hud.maxShield else 1f,
                        purchaseFeedback = shopFeedback
                    )
                }
            }

            GameScreen.EQUIPMENT -> {
                if (!isPlayUnlocked) {
                    renderHomeScreen()
                } else {
                    EquipmentOverlay(
                        armory = armory,
                        inMissionPause = viewModel.isHubInMissionPause(),
                        stageStars = stageStars,
                        isAccount = viewModel.isAuthenticated,
                        isLocalTestMode = viewModel.isLocalSandbox,
                        onEquipWeapon = viewModel::equipWeapon,
                        onEquipGear = viewModel::equipGear,
                        onEquipGearItem = viewModel::equipGearItem,
                        onUpgradeGearItem = viewModel::upgradeGearItem,
                        onCombineGear = viewModel::combineGear,
                        onCombineGearInstances = { slot, rarity, ids -> viewModel.combineGear(slot, rarity, ids) },
                        onClaimChapterMilestone = viewModel::claimChapterMilestone,
                        onSignIn = viewModel::openAuthPrompt,
                        onOpenStore = { viewModel.openStore(GameScreen.EQUIPMENT) },
                        onBack = viewModel::closeHubSection,
                        inventoryFilterPrefs = inventoryFilterPrefs,
                        visibleInventoryLimit = visibleInventoryLimit,
                        onUpdateInventoryFilterPrefs = viewModel::updateInventoryFilterPrefs,
                        onLoadMoreInventoryItems = viewModel::loadMoreInventoryItems,
                        onToggleItemsLock = viewModel::setItemsLockState,
                        onDismantleItems = viewModel::dismantleItems,
                        onUpgradeWeapon = { weapon ->
                            if (!viewModel.isHubInMissionPause()) viewModel.unlockOrUpgradeWeapon(weapon)
                        },
                        onUpgradeArmor = { kind ->
                            if (!viewModel.isHubInMissionPause()) viewModel.upgradeArmor(kind)
                        },
                        onBuyHealthBoost = { kind ->
                            if (!viewModel.isHubInMissionPause()) viewModel.buyHealthBoost(kind)
                        },
                        inventoryPages = inventoryPages,
                        inventoryCategoryCounts = inventoryCategoryCounts,
                        inventorySearchQuery = inventorySearchQuery,
                        onInventorySearchQueryChange = viewModel::updateInventorySearchQuery,
                        onEnsureInventoryCategoryLoaded = { cat -> viewModel.ensureCategoryPageLoaded(cat) },
                        onLoadMoreInventoryPage = { cat -> viewModel.loadMoreInventoryPage(cat) },
                        onRetryInventoryPage = { cat -> viewModel.retryInventoryPageLoad(cat) }
                    )
                }
            }

            GameScreen.PROFILE -> {
                val prog = armory.progressionState
                val activeSetText = armory.equipmentSetStatuses()
                    .filter { it.activeTierCount > 0 }
                    .joinToString(" • ") { "${it.setId.displayName} ${it.equippedCount}/5" }
                    .ifBlank { "No active set bonus" }
                ProfileOverlay(
                    playerId = playerId,
                    totalPlaytimeSeconds = totalPlaytimeSeconds,
                    stagesCleared = stageStars.count { it.value > 0 },
                    totalStars = stageStars.values.sum(),
                    totalWins = totalWins,
                    totalLosses = totalLosses,
                    bestScore = bestScore,
                    bestWave = bestWave,
                    credits = armory.credits,
                    gems = armory.gems,
                    playerLevel = prog.level,
                    xpCurrent = prog.currentXp,
                    xpForNext = prog.xpForNextLevel,
                    xpProgress = prog.progressFraction,
                    isMaxLevel = prog.isMaxLevel,
                    combatPower = armory.combatPower(),
                    activeSetSummary = activeSetText,
                    ownedWeaponsCount = armory.unlockedWeapons.size,
                    stageMapResId = displayFrontier.mapBackgroundRes,
                    onSignOut = onSignOut,
                    onBack = viewModel::closeHubSection,
                    isAuthenticated = viewModel.isAuthenticated,
                    isLocalTestMode = viewModel.isLocalSandbox,
                    onSignIn = viewModel::openAuthPrompt
                )
            }

            GameScreen.PLAYING, GameScreen.PAUSED, GameScreen.STAGE_CLEAR, GameScreen.GAME_OVER -> {
                if (!isPlayUnlocked) {
                    renderHomeScreen()
                } else {
                    BattlefieldCanvas(
                        engine = viewModel.engine,
                        renderTick = renderTick,
                        graphicsPreset = graphicsPreset
                    )

                    if (screen == GameScreen.PLAYING && !isFullMapOpen && !isCosmeticPreviewOpen && !hud.isPlayerDying && !hud.isPlayerCelebrating) {
                        ControlsOverlay(
                            hud = hud,
                            movementMode = movementMode,
                            shootingMode = shootingMode,
                            onMoveChange = viewModel::updateMoveStick,
                            onFiringChange = viewModel::setFiring,
                            onDash = viewModel::triggerDash,
                            onGrenade = viewModel::throwGrenade,
                            onSwitchWeapon = viewModel::switchWeapon
                        )
                        GameHud(
                            hud = hud,
                            onPause = viewModel::pause,
                            graphicsPreset = graphicsPreset,
                            onExpandMap = viewModel::openFullMap,
                            onOpenCosmeticPreview = if (hud.missionType == com.example.game.MissionType.SANDBOX) {
                                viewModel::openCosmeticPreview
                            } else null
                        )
                    }

                    AnimatedVisibility(
                        visible = isFullMapOpen && screen == GameScreen.PLAYING && !connectionLost,
                        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.96f, animationSpec = tween(150)),
                        exit = fadeOut(tween(120))
                    ) {
                        com.example.ui.FullWorldMapOverlay(
                            hud = hud,
                            graphicsPreset = graphicsPreset,
                            onClose = viewModel::closeFullMap
                        )
                    }

                    AnimatedVisibility(
                        visible = isCosmeticPreviewOpen && screen == GameScreen.PLAYING && !connectionLost,
                        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.96f, animationSpec = tween(150)),
                        exit = fadeOut(tween(120))
                    ) {
                        com.example.ui.SandboxCosmeticPreviewOverlay(
                            equippedWeapon = hud.weapon,
                            previewWeapon = hud.cosmeticPreviewWeapon,
                            graphicsPreset = graphicsPreset,
                            onSelectWeapon = viewModel::selectSandboxCosmeticWeapon,
                            onClose = viewModel::closeCosmeticPreview
                        )
                    }

                    val hudVisualCfg = com.example.game.StageVisualDefaults.resolve(hud.chapterNumber, hud.stageNumber)
                    if (hudVisualCfg.useMinimalPauseMenu) {
                        AnimatedVisibility(
                            visible = screen == GameScreen.PAUSED && !connectionLost,
                            enter = fadeIn(tween(170)) + scaleIn(initialScale = 0.96f, animationSpec = tween(170)),
                            exit = fadeOut(tween(140))
                        ) {
                            PauseOverlay(
                                hud = hud,
                                graphicsPreset = graphicsPreset,
                                audioSettings = audioSettings,
                                activeMusicTitle = activeMusicTrack?.title ?: "Aphelion",
                                movementMode = movementMode,
                                shootingMode = shootingMode,
                                onSelectGraphicsPreset = viewModel::selectGraphicsPreset,
                                onSelectMovementMode = viewModel::selectMovementMode,
                                onSelectShootingMode = viewModel::selectShootingMode,
                                onOpenMusicSettings = { activeSettingsTab = SettingsModalTab.MUSIC },
                                onOpenAudioMixer = { activeSettingsTab = SettingsModalTab.AUDIO },
                                onResume = viewModel::resume,
                                onRestart = viewModel::retryCurrentStage,
                                onStages = viewModel::openCampaign,
                                onMenu = viewModel::returnToMenu,
                                adaptivePerformanceEnabled = adaptivePerformanceEnabled,
                                performanceSnapshot = performanceSnapshot,
                                musicSettings = musicSettings,
                                activeMusicTrack = activeMusicTrack,
                                previewingTrackId = previewingTrackId,
                                onToggleAdaptivePerformance = viewModel::toggleAdaptivePerformance,
                                onSelectMusicMode = viewModel::selectMusicPlaybackMode,
                                onSelectMusicTrack = viewModel::selectMusicTrack,
                                onSkipNextRandomMusic = viewModel::skipToNextRandomMusicTrack,
                                onToggleMusicPreview = { track -> musicPlayer.startPreview(track) },
                                onStopMusicPreview = { musicPlayer.stopPreview() },
                                onSetMasterVolume = viewModel::setMasterVolume,
                                onSetMusicVolume = viewModel::setMusicVolume,
                                onSetChannelVolume = viewModel::setSoundChannelVolume,
                                onResetAudioDefaults = viewModel::resetAudioDefaults,
                                onPreviewSound = viewModel::previewSound
                            )
                        }
                    } else if (screen == GameScreen.PAUSED && !connectionLost) {
                        PauseOverlay(
                            hud = hud,
                            graphicsPreset = graphicsPreset,
                            audioSettings = audioSettings,
                            activeMusicTitle = activeMusicTrack?.title ?: "Aphelion",
                            movementMode = movementMode,
                            shootingMode = shootingMode,
                            onSelectGraphicsPreset = viewModel::selectGraphicsPreset,
                            onSelectMovementMode = viewModel::selectMovementMode,
                            onSelectShootingMode = viewModel::selectShootingMode,
                            onOpenMusicSettings = { activeSettingsTab = SettingsModalTab.MUSIC },
                            onOpenAudioMixer = { activeSettingsTab = SettingsModalTab.AUDIO },
                            onResume = viewModel::resume,
                            onRestart = viewModel::retryCurrentStage,
                            onStages = viewModel::openCampaign,
                            onMenu = viewModel::returnToMenu
                        )
                    }

                    if (screen == GameScreen.STAGE_CLEAR && !connectionLost) {
                        if (hudVisualCfg.useModernVictoryOverlay) {
                            Stage1VictoryOverlay(
                                hud = hud,
                                onNextStage = viewModel::deployNextStage,
                                onOpenStore = { viewModel.openStore(GameScreen.STAGE_CLEAR) },
                                onOpenEquipment = { viewModel.openEquipment(GameScreen.STAGE_CLEAR) },
                                onStages = viewModel::openCampaign,
                                onRetry = viewModel::retryCurrentStage
                            )
                        } else {
                            StageClearOverlay(
                                hud = hud,
                                onNextStage = viewModel::deployNextStage,
                                onOpenStore = { viewModel.openStore(GameScreen.STAGE_CLEAR) },
                                onOpenEquipment = { viewModel.openEquipment(GameScreen.STAGE_CLEAR) },
                                onStages = viewModel::openCampaign,
                                onRetry = viewModel::retryCurrentStage
                            )
                        }
                    }

                    if (screen == GameScreen.GAME_OVER && !connectionLost) {
                        GameOverOverlay(
                            hud = hud,
                            onOpenStore = { viewModel.openStore(GameScreen.GAME_OVER) },
                            onOpenEquipment = { viewModel.openEquipment(GameScreen.GAME_OVER) },
                            onRedeploy = viewModel::retryCurrentStage,
                            onStages = viewModel::openCampaign,
                            onMenu = viewModel::returnToMenu
                        )
                    }
                }
            }
        }

        val openTab = activeSettingsTab
        if (openTab != null && (screen == GameScreen.MENU || screen == GameScreen.PAUSED) && !connectionLost) {
            SystemSettingsModal(
                initialTab = openTab,
                graphicsPreset = graphicsPreset,
                adaptivePerformanceEnabled = adaptivePerformanceEnabled,
                performanceSnapshot = performanceSnapshot,
                musicSettings = musicSettings,
                activeMusicTrack = activeMusicTrack,
                previewingTrackId = previewingTrackId,
                audioSettings = audioSettings,
                movementMode = movementMode,
                shootingMode = shootingMode,
                onSelectGraphicsPreset = viewModel::selectGraphicsPreset,
                onToggleAdaptivePerformance = viewModel::toggleAdaptivePerformance,
                onSelectMusicMode = viewModel::selectMusicPlaybackMode,
                onSelectMusicTrack = viewModel::selectMusicTrack,
                onSkipNextRandomMusic = viewModel::skipToNextRandomMusicTrack,
                onToggleMusicPreview = { track -> musicPlayer.startPreview(track) },
                onStopMusicPreview = { musicPlayer.stopPreview() },
                onSetMasterVolume = viewModel::setMasterVolume,
                onSetMusicVolume = viewModel::setMusicVolume,
                onSetChannelVolume = viewModel::setSoundChannelVolume,
                onResetAudioDefaults = viewModel::resetAudioDefaults,
                onPreviewSound = viewModel::previewSound,
                onSelectMovementMode = viewModel::selectMovementMode,
                onSelectShootingMode = viewModel::selectShootingMode,
                onDismiss = {
                    musicPlayer.stopPreview()
                    activeSettingsTab = null
                }
            )
        }

        if (showVersionHistory && screen == GameScreen.MENU && !connectionLost) {
            VersionHistoryModal(
                onDismiss = { showVersionHistory = false }
            )
        }

        if (!viewModel.isLocalSandbox && authPrompt != AuthPromptState.Hidden && !connectionLost) {
            AuthOverlay(
                isSigningIn = isSigningIn,
                errorMessage = authError,
                onGoogleSignInClick = {
                    if (isSigningIn) return@AuthOverlay
                    scope.launch {
                        isSigningIn = true
                        authError = null
                        GoogleAuthHelper.signInWithGoogleInteractive(context)
                            .onSuccess {
                                authError = null
                                viewModel.dismissAuthPrompt()
                            }
                            .onFailure { err ->
                                authError = if (err is GoogleSignInCancelledException) {
                                    "Sign-in was cancelled. Please select an account to continue."
                                } else {
                                    err.localizedMessage ?: "Sign-in failed. Please try again."
                                }
                            }
                        isSigningIn = false
                    }
                },
                onDismiss = {
                    authError = null
                    viewModel.dismissAuthPrompt()
                }
            )
        }

        if (connectionLost && screen != GameScreen.LOADING) {
            ConnectionLostOverlay(
                isRetrying = isRetrying,
                onRetry = viewModel::retryStartupOrReconnect
            )
        }

        if (!syncMessage.isNullOrBlank() && screen != GameScreen.LOADING && authPrompt == AuthPromptState.Hidden) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(bottom = 12.dp, start = 20.dp, end = 20.dp)
                    .widthIn(max = 560.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TacticalSurface.copy(alpha = 0.96f))
                    .border(1.2.dp, TacticalCyan.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = syncMessage.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalBone,
                        fontSize = 11.sp
                    ),
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = viewModel::dismissSyncMessage) {
                    Text(
                        text = stringResource(R.string.sync_error_dismiss),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalAmberBright,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }

        NowPlayingBanner(
            notification = nowPlayingNotification,
            visible = showNowPlayingBanner,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}
