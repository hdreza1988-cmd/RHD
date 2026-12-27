package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

sealed interface AuthPromptState {
    data object Hidden : AuthPromptState
    data object SignInRequired : AuthPromptState
}

enum class CampaignPage {
    CHAPTERS,
    STAGES
}

internal object SessionMusicHolder {
    @Volatile
    var resolvedRandomTrackId: MusicTrackId? = null

    @Volatile
    var lastNotifiedTrackId: MusicTrackId? = null

    fun reset() {
        resolvedRandomTrackId = null
        lastNotifiedTrackId = null
    }
}

class GameViewModel(
    application: Application,
    private val repository: PlayerProfileRepository?,
    val currentUserId: String?,
    private val isLocalSandboxMode: Boolean = false
) : AndroidViewModel(application) {
    val engine = GameEngine()
    private val soundEffects = SoundEffects(application)
    private val prefs = GamePreferences(application)
    private val networkMonitor = NetworkMonitor(application)
    val performanceManager = AdaptivePerformanceManager(
        initialPreset = GraphicsPreset.HIGH,
        initialAdaptiveEnabled = true
    )
    val resourceManager = GameResourceManager(application)
    val localSaveRepository = LocalSaveRepository(application)
    private val transactionMutex = Mutex()
    private val sandboxLock = Any()
    private val exitFlushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendingSettingsSyncs = AtomicInteger(0)

    val isLocalSandbox: Boolean =
        isLocalSandboxMode &&
            DevelopmentAccessConfig.isSandboxActive() &&
            repository == null &&
            currentUserId.isNullOrBlank()

    val isAuthenticated: Boolean =
        !isLocalSandboxMode && repository != null && !currentUserId.isNullOrBlank()

    private val sessionUserId: String =
        if (isLocalSandbox) DevelopmentAccessConfig.SANDBOX_USER_ID else currentUserId.orEmpty()

    private val _isStageOverrideTestRun = MutableStateFlow(false)
    val isStageOverrideTestRun: StateFlow<Boolean> = _isStageOverrideTestRun.asStateFlow()

    fun isSandboxStageOverrideEnabled(): Boolean =
        isLocalSandbox && DevelopmentAccessConfig.isSandboxActive()

    @androidx.annotation.VisibleForTesting
    internal fun isSandboxStageOverrideAllowed(
        isDebugBuild: Boolean = BuildConfig.DEBUG,
        enabled: Boolean = DevelopmentAccessConfig.ENABLED
    ): Boolean = isLocalSandbox && DevelopmentAccessConfig.isSandboxActive(
        isDebugBuild = isDebugBuild,
        enabled = enabled
    )

    private val _profileLoaded = MutableStateFlow(false)
    val profileLoaded: StateFlow<Boolean> = _profileLoaded.asStateFlow()

    @Volatile
    private var sessionDisposed = false

    private val _screen = MutableStateFlow(GameScreen.LOADING)
    val screen: StateFlow<GameScreen> = _screen.asStateFlow()

    private val _isFullMapOpen = MutableStateFlow(false)
    val isFullMapOpen: StateFlow<Boolean> = _isFullMapOpen.asStateFlow()
    private var wasPlayingBeforeFullMap = false

    private val _isCosmeticPreviewOpen = MutableStateFlow(false)
    val isCosmeticPreviewOpen: StateFlow<Boolean> = _isCosmeticPreviewOpen.asStateFlow()

    private val _loadingState = MutableStateFlow<LoadingState>(LoadingState.CheckingConnection)
    val loadingState: StateFlow<LoadingState> = _loadingState.asStateFlow()

    private val _connectionLost = MutableStateFlow(false)
    val connectionLost: StateFlow<Boolean> = _connectionLost.asStateFlow()

    private val _isRetryingConnection = MutableStateFlow(false)
    val isRetryingConnection: StateFlow<Boolean> = _isRetryingConnection.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _shopFeedback = MutableStateFlow<String?>(null)
    val shopFeedback: StateFlow<String?> = _shopFeedback.asStateFlow()
    private var shopFeedbackJob: Job? = null

    private val _authPrompt = MutableStateFlow<AuthPromptState>(AuthPromptState.Hidden)
    val authPrompt: StateFlow<AuthPromptState> = _authPrompt.asStateFlow()

    private val _playerId = MutableStateFlow("")
    val playerId: StateFlow<String> = _playerId.asStateFlow()

    private val _soundEnabled = MutableStateFlow(true)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()

    private val _graphicsPreset = MutableStateFlow(GraphicsPreset.HIGH)
    val graphicsPreset: StateFlow<GraphicsPreset> = _graphicsPreset.asStateFlow()

    private val _adaptivePerformanceEnabled = MutableStateFlow(true)
    val adaptivePerformanceEnabled: StateFlow<Boolean> = _adaptivePerformanceEnabled.asStateFlow()

    private val _performanceSnapshot = MutableStateFlow(performanceManager.latestSnapshot)
    val performanceSnapshot: StateFlow<PerformanceSnapshot> = _performanceSnapshot.asStateFlow()

    private val _audioSettings = MutableStateFlow(AudioSettings())
    val audioSettings: StateFlow<AudioSettings> = _audioSettings.asStateFlow()
    private var audioPersistJob: Job? = null

    private val _musicSettings = MutableStateFlow(MusicSettings())
    val musicSettings: StateFlow<MusicSettings> = _musicSettings.asStateFlow()

    private val _activeMusicTrack = MutableStateFlow<MusicTrackSpec?>(null)
    val activeMusicTrack: StateFlow<MusicTrackSpec?> = _activeMusicTrack.asStateFlow()

    private val _nowPlayingNotification = MutableStateFlow<NowPlayingNotification?>(null)
    val nowPlayingNotification: StateFlow<NowPlayingNotification?> = _nowPlayingNotification.asStateFlow()
    private var nowPlayingSeq = 0L

    private val _difficulty = MutableStateFlow(Difficulty.VETERAN)
    val difficulty: StateFlow<Difficulty> = _difficulty.asStateFlow()

    private val _movementMode = MutableStateFlow(MovementControlMode.FIXED_JOYSTICK)
    val movementMode: StateFlow<MovementControlMode> = _movementMode.asStateFlow()

    private val _shootingMode = MutableStateFlow(ShootingControlMode.AUTO)
    val shootingMode: StateFlow<ShootingControlMode> = _shootingMode.asStateFlow()

    private val _bestScore = MutableStateFlow(0)
    val bestScore: StateFlow<Int> = _bestScore.asStateFlow()

    private val _bestWave = MutableStateFlow(1)
    val bestWave: StateFlow<Int> = _bestWave.asStateFlow()

    private val _totalPlaytimeSeconds = MutableStateFlow(0L)
    val totalPlaytimeSeconds: StateFlow<Long> = _totalPlaytimeSeconds.asStateFlow()

    private val _totalWins = MutableStateFlow(0)
    val totalWins: StateFlow<Int> = _totalWins.asStateFlow()

    private val _totalLosses = MutableStateFlow(0)
    val totalLosses: StateFlow<Int> = _totalLosses.asStateFlow()

    // 10 chapters × 15 combat stages progression
    private val _unlockedGlobalStage = MutableStateFlow(0)
    val unlockedGlobalStage: StateFlow<Int> = _unlockedGlobalStage.asStateFlow()

    private val _stageStars = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val stageStars: StateFlow<Map<Int, Int>> = _stageStars.asStateFlow()

    private val _selectedChapterIndex = MutableStateFlow(0)
    val selectedChapterIndex: StateFlow<Int> = _selectedChapterIndex.asStateFlow()

    private val _campaignPage = MutableStateFlow(CampaignPage.CHAPTERS)
    val campaignPage: StateFlow<CampaignPage> = _campaignPage.asStateFlow()

    private val _selectedStage = MutableStateFlow(CampaignData.getStage(0))
    val selectedStage: StateFlow<StageSpec> = _selectedStage.asStateFlow()

    private val _armory = MutableStateFlow(ArmoryState())
    val armory: StateFlow<ArmoryState> = _armory.asStateFlow()

    private data class CategoryCursorRecord(
        var nextFirestoreCursor: com.google.firebase.firestore.DocumentSnapshot? = null,
        var nextSandboxOffset: Int? = null,
        var bufferedItems: List<InventoryItemInstance>? = null,
        var bufferedOffset: Int = 0,
        var usedCreatedAtOrder: Boolean = true
    )

    private fun emptyPaginationMap(): Map<InventoryCategory, InventoryCategoryPaginationState> =
        InventoryCategory.entries.associateWith { InventoryCategoryPaginationState(category = it) }

    private val _inventoryFilterPrefs = MutableStateFlow(InventoryFilterPreferences())
    val inventoryFilterPrefs: StateFlow<InventoryFilterPreferences> = _inventoryFilterPrefs.asStateFlow()

    private val _inventorySearchQuery = MutableStateFlow("")
    val inventorySearchQuery: StateFlow<String> = _inventorySearchQuery.asStateFlow()

    private val _inventoryCategoryCounts = MutableStateFlow(InventoryCategoryCounts())
    val inventoryCategoryCounts: StateFlow<InventoryCategoryCounts> = _inventoryCategoryCounts.asStateFlow()

    private val _inventoryPages = MutableStateFlow(emptyPaginationMap())
    val inventoryPages: StateFlow<Map<InventoryCategory, InventoryCategoryPaginationState>> = _inventoryPages.asStateFlow()

    private val categoryCursors = mutableMapOf<InventoryCategory, CategoryCursorRecord>()
    private val categoryLoadJobs = mutableMapOf<InventoryCategory, Job>()

    private val _visibleInventoryLimit = MutableStateFlow(InventoryCatalog.DEFAULT_PAGE_SIZE)
    val visibleInventoryLimit: StateFlow<Int> = _visibleInventoryLimit.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _renderTick = MutableStateFlow(0L)
    val renderTick: StateFlow<Long> = _renderTick.asStateFlow()

    private val _activeProfile = MutableStateFlow(UserPlayerProfile(userId = sessionUserId))

    @Volatile
    private var assetsFullyLoaded = false
    private var profileObserverJob: Job? = null
    private var hubReturnScreen: GameScreen = GameScreen.MENU

    private var pendingCreditBuffer = 0
    private var pendingXpBuffer = 0
    private var pendingGemBuffer = 0
    private var pendingMedUsedBuffer = 0
    private var pendingNanoUsedBuffer = 0
    private var pendingOverchargeUsedBuffer = 0
    private var pendingPlaytimeSecondsBuffer = 0f
    private val pendingGearDropsBuffer = mutableMapOf<String, Int>()
    private val pendingGearInstancesBuffer = mutableListOf<GearItemInstance>()
    private val pendingSupplyDropsBuffer = mutableListOf<InventoryItemInstance>()

    @Volatile
    private var deviceBootstrapApplied = false
    private var lastPersistedStage1Sectors: Set<String> = emptySet()

    init {
        GamePreferences.purgeLegacyGuestData(application)
        startOnlineBootstrap()
        observeNetworkChanges()
    }

    fun dismissSyncMessage() {
        _syncMessage.value = null
    }

    fun openAuthPrompt() {
        if (isLocalSandbox) return
        if (!isPlayUnlocked()) {
            flushAllOnExit(pauseGame = true)
            _authPrompt.value = AuthPromptState.SignInRequired
        }
    }

    fun dismissAuthPrompt() {
        _authPrompt.value = AuthPromptState.Hidden
    }

    fun isPlayUnlocked(): Boolean =
        !sessionDisposed &&
            (isLocalSandbox || isAuthenticated) &&
            _profileLoaded.value &&
            assetsFullyLoaded &&
            _activeProfile.value.userId.isNotBlank() &&
            _activeProfile.value.userId == sessionUserId

    private fun requireUnlockedForAction(): Boolean {
        if (isPlayUnlocked()) return true
        openAuthPrompt()
        return false
    }

    private fun observeNetworkChanges() {
        if (isLocalSandbox) return
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                if (!online && _screen.value != GameScreen.LOADING) {
                    _connectionLost.value = true
                    if (_screen.value == GameScreen.PLAYING) {
                        pause()
                    }
                }
            }
        }
    }

    fun retryStartupOrReconnect() {
        if (_screen.value == GameScreen.LOADING) {
            startOnlineBootstrap()
        } else if (_connectionLost.value) {
            viewModelScope.launch {
                _isRetryingConnection.value = true
                val ok = networkMonitor.verifyInternetReachable()
                _isRetryingConnection.value = false
                if (ok) {
                    _connectionLost.value = false
                }
            }
        }
    }

    private fun startOnlineBootstrap() {
        viewModelScope.launch {
            _screen.value = GameScreen.LOADING
            _connectionLost.value = false
            _syncMessage.value = null
            _loadingState.value = LoadingState.CheckingConnection

            if (!isLocalSandbox) {
                val connected = networkMonitor.verifyInternetReachable()
                if (!connected) {
                    _loadingState.value = LoadingState.ConnectionFailed(isReconnect = false)
                    return@launch
                }
            }

            _loadingState.value = LoadingState.LoadingAssets(0.20f, R.string.loading_profile)
            ensureDeviceSettingsLoaded()
            GamePreferences.purgeLegacyGuestData(getApplication())
            val defaultSettings = ClientUiSettings()
            applySettingsState(defaultSettings)

            if (isLocalSandbox) {
                val sandboxProfile = LocalSandboxProfileStore.createStarterProfile(initialSettings = defaultSettings)
                applyProfile(sandboxProfile, selectFrontierStage = true)
                _inventoryCategoryCounts.value = LocalSandboxProfileStore.categoryCounts(sandboxProfile)
                _profileLoaded.value = true
                _authPrompt.value = AuthPromptState.Hidden
                _syncMessage.value = null
                ensureCategoryPageLoaded(_inventoryFilterPrefs.value.selectedCategory, forceReload = true)
            } else if (isAuthenticated && repository != null && !currentUserId.isNullOrBlank()) {
                val accountResult = repository.ensureAccountProfile(initialSettings = defaultSettings)
                val baseProfile = accountResult.getOrElse { err ->
                    _profileLoaded.value = false
                    _syncMessage.value = err.message
                    _loadingState.value = LoadingState.ConnectionFailed(isReconnect = false)
                    return@launch
                }

                _inventoryFilterPrefs.value = runCatching { prefs.inventoryFilterPrefs.first() }
                    .getOrDefault(InventoryFilterPreferences())

                val loadedProfile = if (!baseProfile.vaultInventoryMigrated) {
                    repository.loadFullInventoryAndMigrate(baseProfile).getOrDefault(baseProfile)
                } else {
                    baseProfile
                }

                if (sessionDisposed) return@launch
                val cloudSettings = loadedProfile.settings
                if (cloudSettings != null) {
                    applySettingsState(cloudSettings)
                    runCatching { prefs.saveAllSettings(cloudSettings) }
                    applyProfile(loadedProfile, selectFrontierStage = true)
                } else {
                    val syncedProfile = repository.commitSettings(loadedProfile, defaultSettings).getOrDefault(loadedProfile)
                    applyProfile(syncedProfile, selectFrontierStage = true)
                }
                _profileLoaded.value = true
                _syncMessage.value = "Account loaded • ID ${loadedProfile.playerId}"
                startCloudProfileObserver(currentUserId, repository)

                val loadedArmory = loadedProfile.toArmoryState()
                val countsResult = repository.loadInventoryCategoryCounts(currentUserId, loadedArmory)
                if (countsResult.isSuccess) {
                    _inventoryCategoryCounts.value = countsResult.getOrThrow()
                } else {
                    _inventoryCategoryCounts.value = loadedArmory.inventoryCategoryCounts()
                }
                ensureCategoryPageLoaded(_inventoryFilterPrefs.value.selectedCategory, forceReload = true)
            } else {
                // Signed-out state: never create a Guest profile, Player ID, or local save.
                _profileLoaded.value = false
                resetInMemoryAccountState()
            }
            delay(140L)

            _loadingState.value = LoadingState.LoadingAssets(0.48f, R.string.loading_textures)
            resourceManager.ensureCoreTexturesLoaded()
            delay(120L)

            _loadingState.value = LoadingState.LoadingAssets(0.76f, R.string.loading_audio)
            withContext(Dispatchers.IO) {
                soundEffects.preload()
            }
            resourceManager.markAudioReady(soundEffects.isLoaded)
            delay(120L)

            _loadingState.value = LoadingState.LoadingAssets(0.94f, R.string.loading_world)
            val previewStage = if ((isLocalSandbox || isAuthenticated) && _profileLoaded.value) {
                _selectedStage.value
            } else {
                CampaignData.getStage(0)
            }
            performanceManager.refreshDeviceCapabilities(getApplication())
            _performanceSnapshot.value = performanceManager.latestSnapshot
            resourceManager.acquireStage(previewStage)
            withContext(Dispatchers.Default) {
                engine.startStage(previewStage, _difficulty.value)
            }
            delay(140L)

            if (!isLocalSandbox && !networkMonitor.checkCapabilitiesOnline()) {
                _loadingState.value = LoadingState.ConnectionFailed(isReconnect = false)
                return@launch
            }

            assetsFullyLoaded = true
            _loadingState.value = LoadingState.LoadingAssets(1.0f, R.string.loading_ready)
            delay(180L)
            _loadingState.value = LoadingState.Ready
            _screen.value = GameScreen.MENU
        }
    }

    private fun resetInMemoryAccountState() {
        categoryLoadJobs.values.forEach { it.cancel() }
        categoryLoadJobs.clear()
        categoryCursors.clear()
        val emptyProfile = UserPlayerProfile(userId = "")
        val emptyArmory = emptyProfile.toArmoryState()
        _activeProfile.value = emptyProfile
        _playerId.value = ""
        _bestScore.value = 0
        _bestWave.value = 1
        _totalPlaytimeSeconds.value = 0L
        _totalWins.value = 0
        _totalLosses.value = 0
        _unlockedGlobalStage.value = 0
        _stageStars.value = emptyMap()
        _selectedChapterIndex.value = 0
        _campaignPage.value = CampaignPage.CHAPTERS
        _selectedStage.value = CampaignData.getStage(0)
        _armory.value = emptyArmory
        _inventoryFilterPrefs.value = InventoryFilterPreferences()
        _inventorySearchQuery.value = ""
        _inventoryCategoryCounts.value = InventoryCategoryCounts()
        _inventoryPages.value = emptyPaginationMap()
        _visibleInventoryLimit.value = InventoryCatalog.DEFAULT_PAGE_SIZE
        engine.armoryState = emptyArmory
        engine.bestScore = 0
        pendingCreditBuffer = 0
        pendingXpBuffer = 0
        pendingGemBuffer = 0
        pendingMedUsedBuffer = 0
        pendingNanoUsedBuffer = 0
        pendingOverchargeUsedBuffer = 0
        pendingPlaytimeSecondsBuffer = 0f
        pendingGearDropsBuffer.clear()
        pendingGearInstancesBuffer.clear()
        pendingSupplyDropsBuffer.clear()
        _isStageOverrideTestRun.value = false
    }

    private fun startCloudProfileObserver(userId: String, repo: PlayerProfileRepository) {
        if (profileObserverJob != null) return
        profileObserverJob = viewModelScope.launch {
            runCatching {
                repo.observeProfile(userId).collect { profile ->
                    applyProfile(profile, selectFrontierStage = false)
                }
            }.onFailure { err ->
                _syncMessage.value = err.message ?: "Lost real-time cloud profile sync."
            }
        }
    }

    @androidx.annotation.VisibleForTesting
    internal fun syncProfileForTest(profile: UserPlayerProfile) {
        val prev = _armory.value
        applyProfile(profile, selectFrontierStage = false)
        syncPaginationAfterMutation(prev, profile.toArmoryState(), refreshServerCounts = false)
    }

    @androidx.annotation.VisibleForTesting
    internal fun activeProfileForTest(): UserPlayerProfile = _activeProfile.value

    private fun applyProfile(profile: UserPlayerProfile, selectFrontierStage: Boolean) {
        if (sessionDisposed || profile.userId != sessionUserId || profile.userId.isBlank()) return
        val previous = _activeProfile.value
        val mergedProfile = if (previous.userId == profile.userId && previous.vaultInventoryMigrated) {
            profile.copy(
                gearItems = if (profile.gearItems.size < previous.gearItems.size && previous.gearItems.size > 250) {
                    previous.gearItems
                } else {
                    profile.gearItems
                },
                vaultItems = if (profile.vaultItems.isEmpty() && previous.vaultItems.isNotEmpty()) {
                    previous.vaultItems
                } else {
                    profile.vaultItems
                },
                lockedItemIds = previous.lockedItemIds + profile.lockedItemIds,
                vaultInventoryMigrated = true
            )
        } else {
            profile
        }
        val previousArmory = _armory.value
        _activeProfile.value = mergedProfile
        _playerId.value = mergedProfile.playerId
        _bestScore.value = mergedProfile.bestScore
        _bestWave.value = mergedProfile.bestWave
        _totalPlaytimeSeconds.value = mergedProfile.totalPlaytimeSeconds + pendingPlaytimeSecondsBuffer.toLong().coerceAtLeast(0L)
        _totalWins.value = mergedProfile.totalWins
        _totalLosses.value = mergedProfile.totalLosses
        val clampedUnlocked = CampaignData.sanitizeSavedStageIndex(mergedProfile.unlockedGlobalStage)
        _unlockedGlobalStage.value = clampedUnlocked
        _stageStars.value = mergedProfile.stageStars
        val armoryState = mergedProfile.toArmoryState()
        _armory.value = armoryState
        engine.armoryState = armoryState
        engine.bestScore = mergedProfile.bestScore
        if (previous.userId == mergedProfile.userId && previous.userId.isNotBlank() && !selectFrontierStage) {
            syncPaginationAfterMutation(previousArmory, armoryState, refreshServerCounts = false)
        }

        if (profile.settings != null && pendingSettingsSyncs.get() == 0) {
            applySettingsState(profile.settings)
        }
        val displayUnlockedIndex = CampaignData.sanitizeSavedStageIndex(profile.unlockedGlobalStage)
        val keepOverrideSelection = !selectFrontierStage &&
            isSandboxStageOverrideEnabled() &&
            _selectedStage.value.globalIndex in 0 until CampaignData.TOTAL_STAGES &&
            _selectedStage.value.globalIndex > displayUnlockedIndex
        if (selectFrontierStage || (!keepOverrideSelection && _selectedStage.value.globalIndex > displayUnlockedIndex) || _selectedStage.value.globalIndex !in 0 until CampaignData.TOTAL_STAGES) {
            val frontier = CampaignData.getStage(displayUnlockedIndex)
            _selectedStage.value = frontier
            _selectedChapterIndex.value = CampaignData.sanitizeSavedChapterIndex(
                profile.settings?.lastSelectedChapter
                    ?.takeIf { selectFrontierStage }
                    ?: frontier.chapterIndex
            )
        }
        if (_screen.value == GameScreen.PAUSED || _screen.value == GameScreen.PLAYING) {
            _hud.value = buildCurrentHudSnapshot()
        }
    }

    private fun currentUiSettings(): ClientUiSettings = ClientUiSettings(
        soundEnabled = _soundEnabled.value,
        difficulty = _difficulty.value,
        lastSelectedChapter = _selectedChapterIndex.value.coerceIn(0, CampaignData.CHAPTER_COUNT - 1),
        movementMode = _movementMode.value,
        shootingMode = _shootingMode.value
    )

    private suspend fun ensureDeviceSettingsLoaded() {
        if (deviceBootstrapApplied) return
        runCatching { prefs.migrateLegacyAudioIfNeeded() }
        val devicePrefs = runCatching { prefs.deviceSettings.first() }.getOrDefault(DeviceSettings())
        val savedSectors = runCatching { prefs.stage1DiscoveredSectors.first() }.getOrDefault(emptySet())
        lastPersistedStage1Sectors = savedSectors
        engine.seedStage1DiscoveredSectors(savedSectors)
        if (!deviceBootstrapApplied) {
            deviceBootstrapApplied = true
            applyDeviceSettingsState(devicePrefs)
        }
    }

    private fun applyDeviceSettingsState(device: DeviceSettings) {
        _graphicsPreset.value = device.graphicsPreset
        _adaptivePerformanceEnabled.value = device.adaptivePerformanceEnabled
        performanceManager.refreshDeviceCapabilities(getApplication())
        performanceManager.setPreset(device.graphicsPreset)
        performanceManager.setAdaptiveEnabled(device.adaptivePerformanceEnabled)
        engine.applyGraphicsPreset(device.graphicsPreset)
        engine.applyAdaptiveProfile(performanceManager.currentProfile)
        _performanceSnapshot.value = performanceManager.latestSnapshot
        _audioSettings.value = device.audio
        _soundEnabled.value = device.audio.masterVolume > AudioSettings.SILENCE_EPSILON
        soundEffects.applyAudioSettings(device.audio)

        val resolution = MusicCatalog.resolveSessionTrack(
            settings = device.music,
            currentSessionTrackId = SessionMusicHolder.resolvedRandomTrackId
        )
        val updatedMusic = if (
            device.music.mode == MusicPlaybackMode.RANDOM_ON_LAUNCH &&
            resolution.activeTrack != null &&
            SessionMusicHolder.resolvedRandomTrackId == null
        ) {
            SessionMusicHolder.resolvedRandomTrackId = resolution.activeTrack.id
            val nextSettings = device.music.copy(lastLaunchRandomTrackId = resolution.activeTrack.id)
            exitFlushScope.launch {
                withContext(NonCancellable) {
                    runCatching { prefs.saveMusicSettings(nextSettings) }
                }
            }
            nextSettings
        } else {
            device.music
        }
        _musicSettings.value = updatedMusic
        val nextTrack = resolution.activeTrack
        _activeMusicTrack.value = nextTrack
        if (nextTrack != null &&
            device.audio.shouldPlayMusic() &&
            SessionMusicHolder.lastNotifiedTrackId != nextTrack.id
        ) {
            emitNowPlaying(nextTrack)
        }
    }

    private fun applySettingsState(settings: ClientUiSettings) {
        _soundEnabled.value = _audioSettings.value.masterVolume > AudioSettings.SILENCE_EPSILON
        _difficulty.value = settings.difficulty
        _movementMode.value = settings.movementMode
        _shootingMode.value = settings.shootingMode
        _selectedChapterIndex.value = settings.lastSelectedChapter.coerceIn(0, CampaignData.CHAPTER_COUNT - 1)
        engine.shootingMode = settings.shootingMode
    }

    private fun persistSettingsChange() {
        if (!isPlayUnlocked()) return
        val snapshot = currentUiSettings()
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                if (sessionDisposed) return
                LocalSandboxProfileStore.applySettings(_activeProfile.value, snapshot).onSuccess { updated ->
                    _activeProfile.value = updated
                }
            }
            return
        }
        if (repository == null) return
        pendingSettingsSyncs.incrementAndGet()
        exitFlushScope.launch {
            withContext(NonCancellable) {
                try {
                    if (sessionDisposed) return@withContext
                    runCatching { prefs.saveAllSettings(snapshot) }
                    transactionMutex.withLock {
                        val profile = _activeProfile.value
                        if (!sessionDisposed && profile.userId == currentUserId && profile.settings != snapshot) {
                            repository.commitSettings(profile, snapshot).onSuccess { updated ->
                                if (!sessionDisposed && updated.userId == currentUserId) {
                                    _activeProfile.value = updated
                                }
                            }
                        }
                    }
                } finally {
                    pendingSettingsSyncs.decrementAndGet()
                }
            }
        }
    }

    private fun updateAudioSettings(
        transform: (AudioSettings) -> AudioSettings
    ) {
        val prevAudio = _audioSettings.value
        val prevAudible = prevAudio.masterVolume > AudioSettings.SILENCE_EPSILON
        val wasMusicAudible = prevAudio.shouldPlayMusic()
        val next = transform(prevAudio)
        val nextAudible = next.masterVolume > AudioSettings.SILENCE_EPSILON
        _audioSettings.value = next
        _soundEnabled.value = nextAudible
        soundEffects.applyAudioSettings(next)
        if (!wasMusicAudible && next.shouldPlayMusic()) {
            _activeMusicTrack.value?.let { active ->
                if (SessionMusicHolder.lastNotifiedTrackId != active.id) {
                    emitNowPlaying(active)
                }
            }
        }
        audioPersistJob?.cancel()
        audioPersistJob = exitFlushScope.launch {
            delay(80L)
            withContext(NonCancellable) {
                runCatching { prefs.saveAudioSettings(next) }
            }
        }
        if (prevAudible != nextAudible) {
            persistSettingsChange()
        }
    }

    fun selectGraphicsPreset(preset: GraphicsPreset) {
        if (_graphicsPreset.value == preset) return
        _graphicsPreset.value = preset
        performanceManager.setPreset(preset)
        engine.applyGraphicsPreset(preset)
        engine.applyAdaptiveProfile(performanceManager.currentProfile)
        _performanceSnapshot.value = performanceManager.latestSnapshot
        _renderTick.value = _renderTick.value + 1L
        exitFlushScope.launch {
            withContext(NonCancellable) {
                runCatching { prefs.saveGraphicsPreset(preset) }
            }
        }
    }

    fun toggleAdaptivePerformance(enabled: Boolean) {
        if (_adaptivePerformanceEnabled.value == enabled) return
        _adaptivePerformanceEnabled.value = enabled
        performanceManager.setAdaptiveEnabled(enabled)
        engine.applyAdaptiveProfile(performanceManager.currentProfile)
        _performanceSnapshot.value = performanceManager.latestSnapshot
        _renderTick.value = _renderTick.value + 1L
        exitFlushScope.launch {
            withContext(NonCancellable) {
                runCatching { prefs.saveAdaptivePerformanceEnabled(enabled) }
            }
        }
    }

    fun onTrimMemory(level: Int) {
        performanceManager.onTrimMemory(level)
        engine.applyAdaptiveProfile(performanceManager.currentProfile)
        _performanceSnapshot.value = performanceManager.latestSnapshot
        resourceManager.onTrimMemory(level)
    }

    fun resourceSnapshot(): ResourceSnapshot = resourceManager.snapshot()

    fun selectDifficulty(diff: Difficulty) {
        _difficulty.value = diff
        persistSettingsChange()
    }

    fun selectMovementMode(mode: MovementControlMode) {
        _movementMode.value = mode
        engine.moveInputX = 0f
        engine.moveInputY = 0f
        persistSettingsChange()
    }

    fun selectShootingMode(mode: ShootingControlMode) {
        _shootingMode.value = mode
        engine.shootingMode = mode
        engine.isFiringInput = false
        persistSettingsChange()
    }

    fun setMasterVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        updateAudioSettings { it.copy(masterVolume = clamped) }
    }

    fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        updateAudioSettings { it.copy(musicVolume = clamped) }
    }

    fun setSoundChannelVolume(event: GameSoundEvent, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        updateAudioSettings { audio ->
            audio.copy(
                channelVolumes = audio.channelVolumes + (event to clamped)
            )
        }
    }

    fun resetAudioDefaults() {
        updateAudioSettings { AudioSettings() }
    }

    fun previewSound(event: GameSoundEvent) {
        soundEffects.playPreview(event)
    }

    private fun emitNowPlaying(track: MusicTrackSpec) {
        SessionMusicHolder.lastNotifiedTrackId = track.id
        nowPlayingSeq += 1L
        _nowPlayingNotification.value = NowPlayingNotification(
            track = track,
            eventId = nowPlayingSeq
        )
    }

    fun dismissNowPlayingNotification(eventId: Long) {
        if (_nowPlayingNotification.value?.eventId == eventId) {
            _nowPlayingNotification.value = null
        }
    }

    fun selectMusicPlaybackMode(mode: MusicPlaybackMode) {
        val previousTrackId = _activeMusicTrack.value?.id
        val current = _musicSettings.value
        val draft = current.copy(mode = mode)
        val resolution = MusicCatalog.resolveSessionTrack(
            settings = draft,
            currentSessionTrackId = SessionMusicHolder.resolvedRandomTrackId
        )
        val updatedSettings = if (
            mode == MusicPlaybackMode.RANDOM_ON_LAUNCH &&
            resolution.activeTrack != null
        ) {
            SessionMusicHolder.resolvedRandomTrackId = resolution.activeTrack.id
            draft.copy(lastLaunchRandomTrackId = resolution.activeTrack.id)
        } else {
            draft
        }
        val nextTrack = resolution.activeTrack
        _musicSettings.value = updatedSettings
        _activeMusicTrack.value = nextTrack
        if (nextTrack != null && nextTrack.id != previousTrackId && _audioSettings.value.shouldPlayMusic()) {
            emitNowPlaying(nextTrack)
        }
        exitFlushScope.launch {
            withContext(NonCancellable) {
                runCatching { prefs.saveMusicSettings(updatedSettings) }
            }
        }
    }

    /**
     * Draws a new random bundled soundtrack that is guaranteed not to match the current
     * or last played track whenever at least 2 bundled tracks are available.
     */
    fun skipToNextRandomMusicTrack() {
        val current = _musicSettings.value
        val currentId = _activeMusicTrack.value?.id ?: SessionMusicHolder.resolvedRandomTrackId
        val next = MusicCatalog.pickNextRandomTrack(
            currentTrackId = currentId,
            lastPlayedTrackId = current.lastLaunchRandomTrackId
        ) ?: return
        SessionMusicHolder.resolvedRandomTrackId = next.id
        val updatedSettings = current.copy(
            mode = MusicPlaybackMode.RANDOM_ON_LAUNCH,
            lastLaunchRandomTrackId = next.id
        )
        _musicSettings.value = updatedSettings
        _activeMusicTrack.value = next
        if (next.id != currentId && _audioSettings.value.shouldPlayMusic()) {
            emitNowPlaying(next)
        }
        exitFlushScope.launch {
            withContext(NonCancellable) {
                runCatching { prefs.saveMusicSettings(updatedSettings) }
            }
        }
    }

    fun selectMusicTrack(trackId: MusicTrackId) {
        val spec = MusicCatalog.findById(trackId)
        if (!spec.isBundled) return
        val previousTrackId = _activeMusicTrack.value?.id
        val updatedSettings = _musicSettings.value.copy(
            mode = MusicPlaybackMode.SINGLE_TRACK,
            selectedTrackId = trackId
        )
        _musicSettings.value = updatedSettings
        _activeMusicTrack.value = spec
        if (spec.id != previousTrackId && _audioSettings.value.shouldPlayMusic()) {
            emitNowPlaying(spec)
        }
        exitFlushScope.launch {
            withContext(NonCancellable) {
                runCatching { prefs.saveMusicSettings(updatedSettings) }
            }
        }
    }

    fun openCampaign() {
        if (!requireUnlockedForAction()) return
        if (_isStageOverrideTestRun.value) {
            discardTestRunBuffers()
            _isStageOverrideTestRun.value = false
        } else {
            flushEconomyDelta(forcePersist = true)
        }
        val unlockedStage = CampaignData.getStage(_unlockedGlobalStage.value)
        _selectedChapterIndex.value = unlockedStage.chapterIndex
        _selectedStage.value = unlockedStage
        _campaignPage.value = CampaignPage.CHAPTERS
        _screen.value = GameScreen.CAMPAIGN
    }

    fun openChapterStages(chapterIndex: Int) {
        if (!requireUnlockedForAction()) return
        selectChapter(chapterIndex)
        _campaignPage.value = CampaignPage.STAGES
    }

    fun backToChapterSelection() {
        _campaignPage.value = CampaignPage.CHAPTERS
    }

    fun openStore(from: GameScreen = _screen.value) {
        if (!requireUnlockedForAction()) return
        flushEconomyDelta(forcePersist = true)
        if (from != GameScreen.STORE && from != GameScreen.EQUIPMENT && from != GameScreen.PROFILE) {
            hubReturnScreen = from
        }
        _screen.value = GameScreen.STORE
    }

    fun openShopFromHud() {
        if (_screen.value != GameScreen.PLAYING || !requireUnlockedForAction()) return
        engine.moveInputX = 0f
        engine.moveInputY = 0f
        engine.aimInputX = 0f
        engine.aimInputY = 0f
        engine.isFiringInput = false
        flushEconomyDelta(forcePersist = true)
        _hud.value = buildCurrentHudSnapshot()
        hubReturnScreen = GameScreen.PLAYING
        _screen.value = GameScreen.STORE
    }

    fun openEquipment(from: GameScreen = _screen.value) {
        if (!requireUnlockedForAction()) return
        flushEconomyDelta(forcePersist = true)
        if (from != GameScreen.STORE && from != GameScreen.EQUIPMENT && from != GameScreen.PROFILE) {
            hubReturnScreen = from
        }
        _screen.value = GameScreen.EQUIPMENT
    }

    fun openProfile(from: GameScreen = _screen.value) {
        flushEconomyDelta(forcePersist = true)
        if (from != GameScreen.STORE && from != GameScreen.EQUIPMENT && from != GameScreen.PROFILE) {
            hubReturnScreen = from
        }
        _totalPlaytimeSeconds.value = _activeProfile.value.totalPlaytimeSeconds +
            pendingPlaytimeSecondsBuffer.toLong().coerceAtLeast(0L)
        _screen.value = GameScreen.PROFILE
    }

    fun closeHubSection() {
        _screen.value = hubReturnScreen
        if (hubReturnScreen == GameScreen.PAUSED || hubReturnScreen == GameScreen.PLAYING) {
            _hud.value = buildCurrentHudSnapshot()
        }
    }

    fun isHubInMissionPause(): Boolean =
        hubReturnScreen == GameScreen.PAUSED || hubReturnScreen == GameScreen.PLAYING

    fun isInActiveMission(): Boolean =
        _screen.value == GameScreen.PLAYING ||
            _screen.value == GameScreen.PAUSED ||
            isHubInMissionPause()

    private fun requireLobbyLoadoutMutation(): Boolean {
        if (!requireUnlockedForAction()) return false
        if (isInActiveMission()) {
            _syncMessage.value = "Loadout changes are locked during active missions."
            return false
        }
        return true
    }

    fun updateInventoryFilterPrefs(transform: (InventoryFilterPreferences) -> InventoryFilterPreferences) {
        val next = transform(_inventoryFilterPrefs.value)
        if (next == _inventoryFilterPrefs.value) return
        val sortOrFilterChanged = next != _inventoryFilterPrefs.value
        _inventoryFilterPrefs.value = next
        _visibleInventoryLimit.value = InventoryCatalog.DEFAULT_PAGE_SIZE
        if (sortOrFilterChanged) {
            categoryCursors.clear()
        }
        if (!isLocalSandbox && isAuthenticated) {
            exitFlushScope.launch {
                withContext(NonCancellable) {
                    runCatching { prefs.saveInventoryFilterPrefs(next) }
                }
            }
        }
        ensureCategoryPageLoaded(next.selectedCategory, forceReload = true)
    }

    fun updateInventorySearchQuery(query: String) {
        if (_inventorySearchQuery.value == query) return
        _inventorySearchQuery.value = query
        _visibleInventoryLimit.value = InventoryCatalog.DEFAULT_PAGE_SIZE
        categoryCursors.clear()
        ensureCategoryPageLoaded(_inventoryFilterPrefs.value.selectedCategory, forceReload = true)
    }

    fun resetInventoryVisiblePage() {
        _visibleInventoryLimit.value = InventoryCatalog.DEFAULT_PAGE_SIZE
        ensureCategoryPageLoaded(_inventoryFilterPrefs.value.selectedCategory, forceReload = true)
    }

    fun retryInventoryPageLoad(category: InventoryCategory = _inventoryFilterPrefs.value.selectedCategory) {
        val currentState = _inventoryPages.value[category]
        if (currentState != null && currentState.initialized && currentState.items.isNotEmpty() && currentState.hasMore) {
            loadMoreInventoryPage(category)
        } else {
            ensureCategoryPageLoaded(category, forceReload = true)
        }
    }

    fun ensureCategoryPageLoaded(
        category: InventoryCategory,
        forceReload: Boolean = false
    ) {
        if (sessionDisposed || (!isLocalSandbox && !isAuthenticated)) return
        val prefsSnapshot = _inventoryFilterPrefs.value
        val querySnapshot = _inventorySearchQuery.value
        val signature = InventoryCatalog.buildQuerySignature(
            userId = sessionUserId,
            category = category,
            filterPrefs = prefsSnapshot,
            searchQuery = querySnapshot
        )
        val existing = _inventoryPages.value[category]
        if (!forceReload &&
            existing != null &&
            existing.initialized &&
            existing.querySignature == signature &&
            existing.errorMessage == null &&
            !existing.isLoadingInitial
        ) {
            return
        }

        categoryLoadJobs[category]?.cancel()
        categoryCursors[category] = CategoryCursorRecord()
        updateCategoryPageState(category) {
            InventoryCategoryPaginationState(
                category = category,
                items = emptyList(),
                hasMore = false,
                isLoadingInitial = true,
                isLoadingMore = false,
                errorMessage = null,
                initialized = false,
                querySignature = signature,
                totalMatchingCount = null
            )
        }

        if (isLocalSandbox) {
            val profileSnapshot = _activeProfile.value
            val result = LocalSandboxProfileStore.loadInventoryPage(
                profile = profileSnapshot,
                category = category,
                filterPrefs = prefsSnapshot,
                searchQuery = querySnapshot,
                offset = 0,
                pageSize = InventoryCatalog.DEFAULT_PAGE_SIZE
            )
            result.onSuccess { page ->
                categoryCursors[category] = CategoryCursorRecord(nextSandboxOffset = page.nextOffset)
                updateCategoryPageState(category) {
                    InventoryCategoryPaginationState(
                        category = category,
                        items = page.items.distinctBy { it.id },
                        hasMore = page.hasMore,
                        isLoadingInitial = false,
                        isLoadingMore = false,
                        errorMessage = null,
                        initialized = true,
                        querySignature = signature,
                        totalMatchingCount = page.totalMatchingCount
                    )
                }
                if (category == _inventoryFilterPrefs.value.selectedCategory) {
                    _visibleInventoryLimit.value = page.items.size.coerceAtLeast(InventoryCatalog.DEFAULT_PAGE_SIZE)
                }
            }.onFailure { err ->
                updateCategoryPageState(category) { cur ->
                    cur.copy(
                        isLoadingInitial = false,
                        errorMessage = err.message ?: "Unable to load inventory page.",
                        initialized = true
                    )
                }
            }
            return
        }

        if (category == InventoryCategory.WEAPONS) {
            val page = loadLocalCategoryPageSlice(
                armory = _armory.value,
                category = category,
                filterPrefs = prefsSnapshot,
                searchQuery = querySnapshot,
                offset = 0,
                pageSize = InventoryCatalog.DEFAULT_PAGE_SIZE
            )
            categoryCursors[category] = CategoryCursorRecord(nextSandboxOffset = page.nextOffset)
            updateCategoryPageState(category) {
                InventoryCategoryPaginationState(
                    category = category,
                    items = page.items.distinctBy { it.id },
                    hasMore = page.hasMore,
                    isLoadingInitial = false,
                    isLoadingMore = false,
                    errorMessage = null,
                    initialized = true,
                    querySignature = signature,
                    totalMatchingCount = page.totalMatchingCount
                )
            }
            if (category == _inventoryFilterPrefs.value.selectedCategory) {
                _visibleInventoryLimit.value = page.items.size.coerceAtLeast(InventoryCatalog.DEFAULT_PAGE_SIZE)
            }
            return
        }

        val repo = repository ?: return
        val uid = currentUserId ?: return
        categoryLoadJobs[category] = viewModelScope.launch {
            val armorySnapshot = _armory.value
            val equippedIds = armorySnapshot.resolvedEquippedGearIds()
            val hasFilter = InventoryCatalog.hasActiveFilterOrSearch(category, prefsSnapshot, querySnapshot)
            val predicate = buildServerFilterPredicate(
                category = category,
                filterPrefs = prefsSnapshot,
                searchQuery = querySnapshot,
                armory = armorySnapshot,
                equippedIds = equippedIds,
                active = hasFilter
            )

            // For RARITY (tier order + equipped first) and SET (set ordinal), server index ordering
            // cannot match game tier semantics. Use bounded category fetch & global client sort.
            if (prefsSnapshot.sortMode == InventorySortMode.RARITY || prefsSnapshot.sortMode == InventorySortMode.SET) {
                val allItemsRes = repo.loadAllCategoryItems(uid, category)
                if (sessionDisposed) return@launch
                allItemsRes.onSuccess { allItems ->
                    val filtered = allItems.filter { predicate == null || predicate(it) }
                    val hybridExtras = buildHybridPageOneExtras(
                        category = category,
                        armory = armorySnapshot,
                        serverItems = filtered,
                        predicate = predicate
                    )
                    val combined = (filtered + hybridExtras).distinctBy { it.id }
                    val sorted = InventoryCatalog.sortInventoryItems(
                        items = combined,
                        category = category,
                        sortMode = prefsSnapshot.sortMode,
                        armory = armorySnapshot,
                        equippedIds = equippedIds
                    )
                    val page1 = sorted.take(InventoryCatalog.DEFAULT_PAGE_SIZE)
                    val hasMore = sorted.size > page1.size
                    categoryCursors[category] = CategoryCursorRecord(
                        bufferedItems = sorted,
                        bufferedOffset = page1.size
                    )
                    if (!hasFilter) {
                        _inventoryCategoryCounts.value = _inventoryCategoryCounts.value.withCountFor(category, sorted.size)
                    }
                    updateCategoryPageState(category) {
                        InventoryCategoryPaginationState(
                            category = category,
                            items = page1,
                            hasMore = hasMore,
                            isLoadingInitial = false,
                            isLoadingMore = false,
                            errorMessage = null,
                            initialized = true,
                            querySignature = signature,
                            totalMatchingCount = sorted.size
                        )
                    }
                    if (category == _inventoryFilterPrefs.value.selectedCategory) {
                        _visibleInventoryLimit.value = page1.size.coerceAtLeast(InventoryCatalog.DEFAULT_PAGE_SIZE)
                    }
                }.onFailure { err ->
                    updateCategoryPageState(category) { cur ->
                        cur.copy(
                            isLoadingInitial = false,
                            isLoadingMore = false,
                            errorMessage = err.message ?: "Unable to load inventory page.",
                            initialized = true
                        )
                    }
                }
                return@launch
            }

            val pageRes = repo.loadInventoryPage(
                userId = uid,
                category = category,
                pageSize = InventoryCatalog.DEFAULT_PAGE_SIZE,
                cursor = null,
                sortMode = prefsSnapshot.sortMode,
                preferCreatedAtOrder = true,
                predicate = predicate
            )
            if (sessionDisposed) return@launch
            val latestSig = InventoryCatalog.buildQuerySignature(
                userId = sessionUserId,
                category = category,
                filterPrefs = _inventoryFilterPrefs.value,
                searchQuery = _inventorySearchQuery.value
            )
            if (latestSig != signature) return@launch

            pageRes.onSuccess { page ->
                val hybridExtras = buildHybridPageOneExtras(
                    category = category,
                    armory = armorySnapshot,
                    serverItems = page.items,
                    predicate = predicate
                )
                val combined = (page.items + hybridExtras).distinctBy { it.id }
                val sorted = InventoryCatalog.sortInventoryItems(
                    items = combined,
                    category = category,
                    sortMode = prefsSnapshot.sortMode,
                    armory = armorySnapshot,
                    equippedIds = equippedIds
                )
                categoryCursors[category] = CategoryCursorRecord(
                    nextFirestoreCursor = page.nextCursor,
                    usedCreatedAtOrder = page.usedCreatedAtOrder
                )
                if (!page.hasMore && !hasFilter) {
                    _inventoryCategoryCounts.value = _inventoryCategoryCounts.value.withCountFor(category, sorted.size)
                }
                updateCategoryPageState(category) {
                    InventoryCategoryPaginationState(
                        category = category,
                        items = sorted,
                        hasMore = page.hasMore,
                        isLoadingInitial = false,
                        isLoadingMore = false,
                        errorMessage = null,
                        initialized = true,
                        querySignature = signature,
                        totalMatchingCount = if (!page.hasMore) sorted.size else null
                    )
                }
                if (category == _inventoryFilterPrefs.value.selectedCategory) {
                    _visibleInventoryLimit.value = sorted.size.coerceAtLeast(InventoryCatalog.DEFAULT_PAGE_SIZE)
                }
            }.onFailure { err ->
                // If composite index is missing or building (FAILED_PRECONDITION), fallback to bounded fetch & sort
                if (err.message?.contains("FAILED_PRECONDITION", ignoreCase = true) == true ||
                    err.message?.contains("index", ignoreCase = true) == true
                ) {
                    val fallbackRes = repo.loadAllCategoryItems(uid, category)
                    fallbackRes.onSuccess { allItems ->
                        val filtered = allItems.filter { predicate == null || predicate(it) }
                        val hybridExtras = buildHybridPageOneExtras(
                            category = category,
                            armory = armorySnapshot,
                            serverItems = filtered,
                            predicate = predicate
                        )
                        val combined = (filtered + hybridExtras).distinctBy { it.id }
                        val sorted = InventoryCatalog.sortInventoryItems(
                            items = combined,
                            category = category,
                            sortMode = prefsSnapshot.sortMode,
                            armory = armorySnapshot,
                            equippedIds = equippedIds
                        )
                        val page1 = sorted.take(InventoryCatalog.DEFAULT_PAGE_SIZE)
                        val hasMore = sorted.size > page1.size
                        categoryCursors[category] = CategoryCursorRecord(
                            bufferedItems = sorted,
                            bufferedOffset = page1.size
                        )
                        updateCategoryPageState(category) {
                            InventoryCategoryPaginationState(
                                category = category,
                                items = page1,
                                hasMore = hasMore,
                                isLoadingInitial = false,
                                isLoadingMore = false,
                                errorMessage = null,
                                initialized = true,
                                querySignature = signature,
                                totalMatchingCount = sorted.size
                            )
                        }
                        if (category == _inventoryFilterPrefs.value.selectedCategory) {
                            _visibleInventoryLimit.value = page1.size.coerceAtLeast(InventoryCatalog.DEFAULT_PAGE_SIZE)
                        }
                        return@launch
                    }
                }
                updateCategoryPageState(category) { cur ->
                    cur.copy(
                        isLoadingInitial = false,
                        isLoadingMore = false,
                        errorMessage = err.message ?: "Unable to load inventory page.",
                        initialized = true
                    )
                }
            }
        }
    }

    fun loadMoreInventoryPage(category: InventoryCategory = _inventoryFilterPrefs.value.selectedCategory) {
        if (sessionDisposed || (!isLocalSandbox && !isAuthenticated)) return
        val prefsSnapshot = _inventoryFilterPrefs.value
        val querySnapshot = _inventorySearchQuery.value
        val signature = InventoryCatalog.buildQuerySignature(
            userId = sessionUserId,
            category = category,
            filterPrefs = prefsSnapshot,
            searchQuery = querySnapshot
        )
        val currentState = _inventoryPages.value[category]
        if (currentState == null || !currentState.initialized || currentState.querySignature != signature) {
            ensureCategoryPageLoaded(category, forceReload = true)
            return
        }
        if (currentState.isLoading || !currentState.hasMore) return

        val cursorRecord = categoryCursors[category] ?: CategoryCursorRecord()

        // Slicing from buffered collection (RARITY, SET, or FAILED_PRECONDITION fallback)
        val buffered = cursorRecord.bufferedItems
        if (buffered != null) {
            val offset = cursorRecord.bufferedOffset
            if (offset >= buffered.size) {
                updateCategoryPageState(category) { it.copy(hasMore = false, isLoadingMore = false) }
                return
            }
            updateCategoryPageState(category) { it.copy(isLoadingMore = true, errorMessage = null) }
            val end = (offset + InventoryCatalog.DEFAULT_PAGE_SIZE).coerceAtMost(buffered.size)
            val nextSlice = buffered.subList(offset, end)
            val hasMore = end < buffered.size
            cursorRecord.bufferedOffset = end
            val merged = currentState.items + nextSlice
            updateCategoryPageState(category) {
                it.copy(
                    items = merged,
                    hasMore = hasMore,
                    isLoadingMore = false,
                    errorMessage = null,
                    totalMatchingCount = buffered.size
                )
            }
            if (category == _inventoryFilterPrefs.value.selectedCategory) {
                _visibleInventoryLimit.value = merged.size.coerceAtLeast(InventoryCatalog.DEFAULT_PAGE_SIZE)
            }
            return
        }

        if (isLocalSandbox) {
            val nextOffset = cursorRecord.nextSandboxOffset ?: currentState.items.size
            updateCategoryPageState(category) { it.copy(isLoadingMore = true, errorMessage = null) }
            LocalSandboxProfileStore.loadInventoryPage(
                profile = _activeProfile.value,
                category = category,
                filterPrefs = prefsSnapshot,
                searchQuery = querySnapshot,
                offset = nextOffset,
                pageSize = InventoryCatalog.DEFAULT_PAGE_SIZE
            ).onSuccess { page ->
                val seen = currentState.items.mapTo(HashSet()) { it.id }
                val merged = currentState.items + page.items.filter { seen.add(it.id) }
                categoryCursors[category] = CategoryCursorRecord(nextSandboxOffset = page.nextOffset)
                updateCategoryPageState(category) {
                    it.copy(
                        items = merged,
                        hasMore = page.hasMore,
                        isLoadingMore = false,
                        errorMessage = null,
                        totalMatchingCount = page.totalMatchingCount
                    )
                }
                if (category == _inventoryFilterPrefs.value.selectedCategory) {
                    _visibleInventoryLimit.value = merged.size.coerceAtLeast(InventoryCatalog.DEFAULT_PAGE_SIZE)
                }
            }.onFailure { err ->
                updateCategoryPageState(category) {
                    it.copy(isLoadingMore = false, errorMessage = err.message ?: "Unable to load more items.")
                }
            }
            return
        }

        if (category == InventoryCategory.WEAPONS) {
            val nextOffset = cursorRecord.nextSandboxOffset ?: currentState.items.size
            val page = loadLocalCategoryPageSlice(
                armory = _armory.value,
                category = category,
                filterPrefs = prefsSnapshot,
                searchQuery = querySnapshot,
                offset = nextOffset,
                pageSize = InventoryCatalog.DEFAULT_PAGE_SIZE
            )
            val seen = currentState.items.mapTo(HashSet()) { it.id }
            val merged = currentState.items + page.items.filter { seen.add(it.id) }
            categoryCursors[category] = CategoryCursorRecord(nextSandboxOffset = page.nextOffset)
            updateCategoryPageState(category) {
                it.copy(
                    items = merged,
                    hasMore = page.hasMore,
                    isLoadingMore = false,
                    errorMessage = null,
                    totalMatchingCount = page.totalMatchingCount
                )
            }
            return
        }

        val repo = repository ?: return
        val uid = currentUserId ?: return
        val cursor = cursorRecord.nextFirestoreCursor
        if (cursor == null) {
            updateCategoryPageState(category) {
                it.copy(hasMore = false, isLoadingMore = false, totalMatchingCount = it.items.size)
            }
            if (!InventoryCatalog.hasActiveFilterOrSearch(category, prefsSnapshot, querySnapshot)) {
                _inventoryCategoryCounts.value = _inventoryCategoryCounts.value.withCountFor(category, currentState.items.size)
            }
            return
        }

        updateCategoryPageState(category) { it.copy(isLoadingMore = true, errorMessage = null) }
        categoryLoadJobs[category]?.cancel()
        categoryLoadJobs[category] = viewModelScope.launch {
            val armorySnapshot = _armory.value
            val equippedIds = armorySnapshot.resolvedEquippedGearIds()
            val hasFilter = InventoryCatalog.hasActiveFilterOrSearch(category, prefsSnapshot, querySnapshot)
            val predicate = buildServerFilterPredicate(
                category = category,
                filterPrefs = prefsSnapshot,
                searchQuery = querySnapshot,
                armory = armorySnapshot,
                equippedIds = equippedIds,
                active = hasFilter
            )
            val pageRes = repo.loadInventoryPage(
                userId = uid,
                category = category,
                pageSize = InventoryCatalog.DEFAULT_PAGE_SIZE,
                cursor = cursor,
                sortMode = prefsSnapshot.sortMode,
                preferCreatedAtOrder = cursorRecord.usedCreatedAtOrder,
                predicate = predicate
            )
            if (sessionDisposed) return@launch
            val latestSig = InventoryCatalog.buildQuerySignature(
                userId = sessionUserId,
                category = category,
                filterPrefs = _inventoryFilterPrefs.value,
                searchQuery = _inventorySearchQuery.value
            )
            if (latestSig != signature) return@launch

            pageRes.onSuccess { page ->
                val liveItems = _inventoryPages.value[category]?.items ?: currentState.items
                val seen = liveItems.mapTo(HashSet()) { it.id }
                val merged = liveItems + page.items.filter { seen.add(it.id) }
                val sorted = InventoryCatalog.sortInventoryItems(
                    items = merged,
                    category = category,
                    sortMode = prefsSnapshot.sortMode,
                    armory = armorySnapshot,
                    equippedIds = equippedIds
                )
                categoryCursors[category] = CategoryCursorRecord(
                    nextFirestoreCursor = page.nextCursor,
                    usedCreatedAtOrder = page.usedCreatedAtOrder
                )
                if (!page.hasMore && !hasFilter) {
                    _inventoryCategoryCounts.value = _inventoryCategoryCounts.value.withCountFor(category, sorted.size)
                }
                updateCategoryPageState(category) {
                    it.copy(
                        items = sorted,
                        hasMore = page.hasMore,
                        isLoadingMore = false,
                        errorMessage = null,
                        totalMatchingCount = if (!page.hasMore) sorted.size else null
                    )
                }
                if (category == _inventoryFilterPrefs.value.selectedCategory) {
                    _visibleInventoryLimit.value = sorted.size.coerceAtLeast(InventoryCatalog.DEFAULT_PAGE_SIZE)
                }
            }.onFailure { err ->
                updateCategoryPageState(category) {
                    it.copy(
                        isLoadingMore = false,
                        errorMessage = err.message ?: "Unable to load more items."
                    )
                }
            }
        }
    }

    fun loadMoreInventoryItems(totalFilteredCount: Int) {
        val selectedCat = _inventoryFilterPrefs.value.selectedCategory
        val currentPage = _inventoryPages.value[selectedCat]
        if (currentPage != null && currentPage.initialized) {
            loadMoreInventoryPage(selectedCat)
            return
        }
        val current = _visibleInventoryLimit.value
        if (current < totalFilteredCount) {
            _visibleInventoryLimit.value = (current + InventoryCatalog.DEFAULT_PAGE_SIZE)
                .coerceAtMost(totalFilteredCount)
        }
    }

    private fun updateCategoryPageState(
        category: InventoryCategory,
        transform: (InventoryCategoryPaginationState) -> InventoryCategoryPaginationState
    ) {
        val currentMap = _inventoryPages.value.toMutableMap()
        val existing = currentMap[category] ?: InventoryCategoryPaginationState(category = category)
        currentMap[category] = transform(existing)
        _inventoryPages.value = currentMap
    }

    private fun buildServerFilterPredicate(
        category: InventoryCategory,
        filterPrefs: InventoryFilterPreferences,
        searchQuery: String,
        armory: ArmoryState,
        equippedIds: Map<GearSlot, String>,
        active: Boolean
    ): ((InventoryItemInstance) -> Boolean)? {
        if (!active) return null
        val unlockedForgeCounts = if (category == InventoryCategory.EQUIPMENT &&
            filterPrefs.propertyFilter == InventoryPropertyFilter.FORGE_READY
        ) {
            armory.resolvedGearItems()
                .filterNot { it.isLocked }
                .groupingBy { it.slot to it.rarity }
                .eachCount()
        } else null
        return { candidate ->
            InventoryCatalog.matchesFilter(
                item = candidate,
                category = category,
                filterPrefs = filterPrefs,
                searchQuery = searchQuery,
                armory = armory,
                equippedIds = equippedIds,
                forgeReadyUnlockedCounts = unlockedForgeCounts
            )
        }
    }

    private fun buildHybridPageOneExtras(
        category: InventoryCategory,
        armory: ArmoryState,
        serverItems: List<InventoryItemInstance>,
        predicate: ((InventoryItemInstance) -> Boolean)?
    ): List<InventoryItemInstance> = when (category) {
        InventoryCategory.UPGRADE_MATERIALS ->
            InventoryCatalog.buildPermanentModuleItems(armory).filter { predicate == null || predicate(it) }
        InventoryCategory.CONSUMABLES ->
            InventoryCatalog.buildReserveConsumableItems(armory, serverItems).filter { predicate == null || predicate(it) }
        else -> emptyList()
    }

    private fun loadLocalCategoryPageSlice(
        armory: ArmoryState,
        category: InventoryCategory,
        filterPrefs: InventoryFilterPreferences,
        searchQuery: String,
        offset: Int,
        pageSize: Int
    ): LocalSandboxProfileStore.SandboxInventoryPageResult {
        val equippedIds = armory.resolvedEquippedGearIds()
        val raw = InventoryCatalog.buildLocalCategoryItems(armory, category)
        val filtered = raw.filter { item ->
            InventoryCatalog.matchesFilter(
                item = item,
                category = category,
                filterPrefs = filterPrefs,
                searchQuery = searchQuery,
                armory = armory,
                equippedIds = equippedIds
            )
        }
        val sorted = InventoryCatalog.sortInventoryItems(
            items = filtered,
            category = category,
            sortMode = filterPrefs.sortMode,
            armory = armory,
            equippedIds = equippedIds
        )
        val safeOffset = offset.coerceAtLeast(0)
        if (safeOffset >= sorted.size) {
            return LocalSandboxProfileStore.SandboxInventoryPageResult(emptyList(), null, false, sorted.size)
        }
        val end = (safeOffset + pageSize.coerceAtLeast(1)).coerceAtMost(sorted.size)
        val hasMore = end < sorted.size
        return LocalSandboxProfileStore.SandboxInventoryPageResult(
            items = sorted.subList(safeOffset, end),
            nextOffset = if (hasMore) end else null,
            hasMore = hasMore,
            totalMatchingCount = sorted.size
        )
    }

    private fun syncPaginationAfterMutation(
        previousArmory: ArmoryState,
        updatedArmory: ArmoryState,
        refreshServerCounts: Boolean = true
    ) {
        if (sessionDisposed) return
        if (isLocalSandbox) {
            val sandboxProfile = _activeProfile.value
            _inventoryCategoryCounts.value = LocalSandboxProfileStore.categoryCounts(sandboxProfile)
            val prefsSnapshot = _inventoryFilterPrefs.value
            val querySnapshot = _inventorySearchQuery.value
            for (cat in InventoryCategory.entries) {
                val pageState = _inventoryPages.value[cat] ?: continue
                if (!pageState.initialized) continue
                val windowSize = maxOf(InventoryCatalog.DEFAULT_PAGE_SIZE, pageState.items.size)
                val reloaded = LocalSandboxProfileStore.loadInventoryPage(
                    profile = sandboxProfile,
                    category = cat,
                    filterPrefs = prefsSnapshot,
                    searchQuery = querySnapshot,
                    offset = 0,
                    pageSize = windowSize
                ).getOrNull() ?: continue
                val signature = InventoryCatalog.buildQuerySignature(sessionUserId, cat, prefsSnapshot, querySnapshot)
                categoryCursors[cat] = CategoryCursorRecord(nextSandboxOffset = reloaded.nextOffset)
                updateCategoryPageState(cat) {
                    InventoryCategoryPaginationState(
                        category = cat,
                        items = reloaded.items.distinctBy { it.id },
                        hasMore = reloaded.hasMore,
                        isLoadingInitial = false,
                        isLoadingMore = false,
                        errorMessage = null,
                        initialized = true,
                        querySignature = signature,
                        totalMatchingCount = reloaded.totalMatchingCount
                    )
                }
            }
            return
        }

        val prefsSnapshot = _inventoryFilterPrefs.value
        val querySnapshot = _inventorySearchQuery.value
        val equippedIds = updatedArmory.resolvedEquippedGearIds()
        val prevGearMap = previousArmory.resolvedGearItems().associateBy { it.id }
        val nextGearMap = updatedArmory.resolvedGearItems().associateBy { it.id }
        val removedGearIds = prevGearMap.keys - nextGearMap.keys
        val addedGear = nextGearMap.values.filter { it.id !in prevGearMap.keys }.map { InventoryCatalog.fromGearItem(it) }
        val prevVaultMap = previousArmory.vaultItems.associateBy { it.id }
        val nextVaultMap = updatedArmory.vaultItems.associateBy { it.id }
        val removedVaultIds = prevVaultMap.keys - nextVaultMap.keys
        val addedVault = nextVaultMap.values.filter { it.id !in prevVaultMap.keys }

        val gearCountDelta = updatedArmory.totalGearPieceCount() - previousArmory.totalGearPieceCount()
        var nextCounts = _inventoryCategoryCounts.value.copy(
            equipment = (_inventoryCategoryCounts.value.equipment + gearCountDelta).coerceAtLeast(0),
            weapons = updatedArmory.ownedWeaponsList().size
        )
        for (removed in removedVaultIds) {
            val cat = prevVaultMap[removed]?.category ?: continue
            nextCounts = nextCounts.withCountFor(cat, nextCounts.countFor(cat) - 1)
        }
        for (added in addedVault) {
            nextCounts = nextCounts.withCountFor(added.category, nextCounts.countFor(added.category) + 1)
        }
        val prevModuleCount = previousArmory.purchasedArmorList().size + previousArmory.purchasedPermanentBoostsList().size
        val nextModuleCount = updatedArmory.purchasedArmorList().size + updatedArmory.purchasedPermanentBoostsList().size
        if (prevModuleCount != nextModuleCount) {
            nextCounts = nextCounts.withCountFor(
                InventoryCategory.UPGRADE_MATERIALS,
                nextCounts.upgradeMaterials + (nextModuleCount - prevModuleCount)
            )
        }
        val reserveConsumables = updatedArmory.boostCount(HealthBoostKind.AUTO_MEDKIT) +
            updatedArmory.boostCount(HealthBoostKind.NANO_SHIELD_PACK) +
            updatedArmory.boostCount(HealthBoostKind.OVERCHARGE_CELL)
        nextCounts = nextCounts.withCountFor(
            InventoryCategory.CONSUMABLES,
            maxOf(nextCounts.consumables, reserveConsumables)
        )
        _inventoryCategoryCounts.value = nextCounts

        for (cat in InventoryCategory.entries) {
            val pageState = _inventoryPages.value[cat] ?: continue
            if (!pageState.initialized) continue
            if (cat == InventoryCategory.WEAPONS) {
                val windowSize = maxOf(InventoryCatalog.DEFAULT_PAGE_SIZE, pageState.items.size)
                val reloaded = loadLocalCategoryPageSlice(updatedArmory, cat, prefsSnapshot, querySnapshot, 0, windowSize)
                val signature = InventoryCatalog.buildQuerySignature(sessionUserId, cat, prefsSnapshot, querySnapshot)
                categoryCursors[cat] = CategoryCursorRecord(nextSandboxOffset = reloaded.nextOffset)
                updateCategoryPageState(cat) {
                    it.copy(
                        items = reloaded.items,
                        hasMore = reloaded.hasMore,
                        totalMatchingCount = reloaded.totalMatchingCount,
                        querySignature = signature
                    )
                }
                continue
            }

            val hasFilter = InventoryCatalog.hasActiveFilterOrSearch(cat, prefsSnapshot, querySnapshot)
            val predicate = buildServerFilterPredicate(cat, prefsSnapshot, querySnapshot, updatedArmory, equippedIds, hasFilter)
            val updatedItems = when (cat) {
                InventoryCategory.EQUIPMENT -> {
                    val existingFiltered = pageState.items.mapNotNull { existing ->
                        if (existing.id in removedGearIds) return@mapNotNull null
                        val updatedGear = nextGearMap[existing.id]
                        val mapped = if (updatedGear != null) {
                            InventoryCatalog.fromGearItem(updatedGear)
                        } else {
                            existing.copy(isLocked = existing.id in updatedArmory.lockedItemIds)
                        }
                        if (predicate == null || predicate(mapped)) mapped else null
                    }
                    val matchingAdded = addedGear.filter { predicate == null || predicate(it) }
                    (matchingAdded + existingFiltered).distinctBy { it.id }
                }
                else -> {
                    val existingFiltered = pageState.items.mapNotNull { existing ->
                        if (existing.id in removedVaultIds) return@mapNotNull null
                        val updatedEntry = nextVaultMap[existing.id] ?: existing
                        val withLock = updatedEntry.copy(
                            isLocked = updatedEntry.isLocked || updatedEntry.id in updatedArmory.lockedItemIds
                        )
                        if (predicate == null || predicate(withLock)) withLock else null
                    }
                    val matchingAdded = addedVault
                        .filter { it.category == cat && (predicate == null || predicate(it)) }
                    val extras = buildHybridPageOneExtras(cat, updatedArmory, existingFiltered + matchingAdded, predicate)
                    (matchingAdded + existingFiltered + extras).distinctBy { it.id }
                }
            }
            val sorted = InventoryCatalog.sortInventoryItems(updatedItems, cat, prefsSnapshot.sortMode, updatedArmory, equippedIds)
            updateCategoryPageState(cat) { cur ->
                cur.copy(
                    items = sorted,
                    totalMatchingCount = if (!cur.hasMore) sorted.size else cur.totalMatchingCount
                )
            }
        }

        val repo = repository
        val uid = currentUserId
        if (refreshServerCounts && repo != null && !uid.isNullOrBlank()) {
            viewModelScope.launch {
                repo.loadInventoryCategoryCounts(uid, updatedArmory).onSuccess { freshCounts ->
                    if (!sessionDisposed && uid == currentUserId) {
                        _inventoryCategoryCounts.value = freshCounts
                    }
                }
            }
        }
    }

    private fun showShopFeedback(message: String) {
        shopFeedbackJob?.cancel()
        _shopFeedback.value = message
        shopFeedbackJob = viewModelScope.launch {
            delay(2200L)
            if (_shopFeedback.value == message) {
                _shopFeedback.value = null
            }
        }
    }

    fun unlockOrUpgradeWeapon(weapon: WeaponType) {
        if (!requireUnlockedForAction()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                val profile = _activeProfile.value
                val current = profile.toArmoryState()
                val actionType: ArmoryActionType
                val cost: Int
                val newLevel: Int
                val updated: ArmoryState

                if (!current.isWeaponUnlocked(weapon)) {
                    cost = weapon.unlockCost
                    if (cost <= 0 || current.credits < cost) return
                    actionType = ArmoryActionType.UNLOCK_WEAPON
                    newLevel = 1
                    updated = current.copy(
                        credits = current.credits - cost,
                        unlockedWeapons = current.unlockedWeapons + weapon.name,
                        weaponLevels = current.weaponLevels + (weapon.name to 1),
                        equippedWeapon = weapon
                    )
                } else {
                    cost = current.weaponUpgradeCost(weapon) ?: return
                    if (current.credits < cost) return
                    actionType = ArmoryActionType.UPGRADE_WEAPON
                    newLevel = (current.weaponLevel(weapon) + 1).coerceAtMost(ArmoryState.MAX_WEAPON_LEVEL)
                    updated = current.copy(
                        credits = current.credits - cost,
                        weaponLevels = current.weaponLevels + (weapon.name to newLevel)
                    )
                }

                val feedback = if (actionType == ArmoryActionType.UNLOCK_WEAPON) {
                    "${weapon.displayName} UNLOCKED & EQUIPPED"
                } else {
                    "${weapon.displayName} UPGRADED TO LV $newLevel"
                }
                applySandboxStorePurchase(profile, actionType, cost, updated, instantBoost = null, feedbackMessage = feedback)
            }
            return
        }
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                val profile = _activeProfile.value
                val current = profile.toArmoryState()
                val actionType: ArmoryActionType
                val cost: Int
                val newLevel: Int
                val updated: ArmoryState

                if (!current.isWeaponUnlocked(weapon)) {
                    cost = weapon.unlockCost
                    if (cost <= 0 || current.credits < cost) return@withLock
                    actionType = ArmoryActionType.UNLOCK_WEAPON
                    newLevel = 1
                    updated = current.copy(
                        credits = current.credits - cost,
                        unlockedWeapons = current.unlockedWeapons + weapon.name,
                        weaponLevels = current.weaponLevels + (weapon.name to 1),
                        equippedWeapon = weapon
                    )
                } else {
                    cost = current.weaponUpgradeCost(weapon) ?: return@withLock
                    if (current.credits < cost) return@withLock
                    actionType = ArmoryActionType.UPGRADE_WEAPON
                    newLevel = (current.weaponLevel(weapon) + 1).coerceAtMost(ArmoryState.MAX_WEAPON_LEVEL)
                    updated = current.copy(
                        credits = current.credits - cost,
                        weaponLevels = current.weaponLevels + (weapon.name to newLevel)
                    )
                }

                val feedback = if (actionType == ArmoryActionType.UNLOCK_WEAPON) {
                    "${weapon.displayName} UNLOCKED & EQUIPPED"
                } else {
                    "${weapon.displayName} UPGRADED TO LV $newLevel"
                }
                persistStorePurchase(profile, actionType, weapon.name, cost, updated, newLevel, instantBoost = null, feedbackMessage = feedback)
                }
            }
        }
    }

    fun equipWeapon(weapon: WeaponType) {
        if (!requireLobbyLoadoutMutation()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                val profile = _activeProfile.value
                val current = profile.toArmoryState()
                if (!current.isWeaponUnlocked(weapon) || current.equippedWeapon == weapon) return
                LocalSandboxProfileStore.applyEquipOrConsume(
                    current = profile,
                    equippedWeapon = weapon,
                    reserveMedPacks = current.reserveMedPacks,
                    nanoArmorBoosts = current.nanoArmorBoosts,
                    overchargeCells = current.overchargeCells
                ).onSuccess { savedProfile ->
                    applyPurchasedState(savedProfile, instantBoost = null)
                }.onFailure { err ->
                    _syncMessage.value = err.message
                }
            }
            return
        }
        if (repository == null) return
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    val profile = _activeProfile.value
                    val current = profile.toArmoryState()
                    if (!current.isWeaponUnlocked(weapon) || current.equippedWeapon == weapon) return@withLock

                    repository.commitEquipOrConsume(
                        current = profile,
                        equippedWeapon = weapon,
                        reserveMedPacks = current.reserveMedPacks,
                        nanoArmorBoosts = current.nanoArmorBoosts,
                        overchargeCells = current.overchargeCells
                    ).onSuccess { savedProfile ->
                        applyPurchasedState(savedProfile, instantBoost = null)
                    }.onFailure { err ->
                        _syncMessage.value = err.message
                    }
                }
            }
        }
    }

    fun upgradeArmor(kind: ArmorUpgradeKind) {
        if (!requireUnlockedForAction()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                val profile = _activeProfile.value
                val current = profile.toArmoryState()
                val lvl = current.armorLevel(kind)
                val cost = kind.costForNext(lvl) ?: return
                if (current.credits < cost) return
                val nextLvl = (lvl + 1).coerceAtMost(kind.maxLevel)
                val updated = current.copy(
                    credits = current.credits - cost,
                    armorLevels = current.armorLevels + (kind.name to nextLvl)
                )
                applySandboxStorePurchase(
                    profile,
                    ArmoryActionType.UPGRADE_ARMOR,
                    cost,
                    updated,
                    instantBoost = null,
                    feedbackMessage = "${kind.title} UPGRADED TO LV $nextLvl"
                )
            }
            return
        }
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                val profile = _activeProfile.value
                val current = profile.toArmoryState()
                val lvl = current.armorLevel(kind)
                val cost = kind.costForNext(lvl) ?: return@withLock
                if (current.credits < cost) return@withLock
                val nextLvl = (lvl + 1).coerceAtMost(kind.maxLevel)
                val updated = current.copy(
                    credits = current.credits - cost,
                    armorLevels = current.armorLevels + (kind.name to nextLvl)
                )
                persistStorePurchase(
                    profile,
                    ArmoryActionType.UPGRADE_ARMOR,
                    kind.name,
                    cost,
                    updated,
                    nextLvl,
                    instantBoost = null,
                    feedbackMessage = "${kind.title} UPGRADED TO LV $nextLvl"
                )
                }
            }
        }
    }

    fun buyHealthBoost(kind: HealthBoostKind) {
        if (!requireUnlockedForAction()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                val profile = _activeProfile.value
                val current = profile.toArmoryState()
                val actionType: ArmoryActionType
                val cost: Int
                val newLevelOrCount: Int
                val updated: ArmoryState
                var instantBoost: HealthBoostKind? = null

                if (kind.isPermanent) {
                    val lvl = current.boostLevel(kind)
                    cost = kind.costForNext(lvl) ?: return
                    if (current.credits < cost) return
                    actionType = ArmoryActionType.BUY_PERMANENT_BOOST
                    newLevelOrCount = (lvl + 1).coerceAtMost(kind.maxCount)
                    updated = current.copy(
                        credits = current.credits - cost,
                        permanentBoostLevels = current.permanentBoostLevels + (kind.name to newLevelOrCount)
                    )
                } else if (
                    isHubInMissionPause() &&
                    (kind != HealthBoostKind.AUTO_MEDKIT || engine.player.hp < engine.player.maxHp * 0.85f)
                ) {
                    cost = kind.baseCost
                    if (current.credits < cost) return
                    actionType = ArmoryActionType.BUY_CONSUMABLE
                    newLevelOrCount = 1
                    updated = current.copy(credits = current.credits - cost)
                    instantBoost = kind
                } else {
                    val count = current.boostCount(kind)
                    cost = kind.costForNext(count) ?: return
                    if (current.credits < cost) return
                    actionType = ArmoryActionType.BUY_CONSUMABLE
                    newLevelOrCount = (count + 1).coerceAtMost(kind.maxCount)
                    updated = when (kind) {
                        HealthBoostKind.AUTO_MEDKIT -> current.copy(credits = current.credits - cost, reserveMedPacks = newLevelOrCount)
                        HealthBoostKind.NANO_SHIELD_PACK -> current.copy(credits = current.credits - cost, nanoArmorBoosts = newLevelOrCount)
                        HealthBoostKind.OVERCHARGE_CELL -> current.copy(credits = current.credits - cost, overchargeCells = newLevelOrCount)
                        else -> return
                    }
                }

                val feedback = when {
                    instantBoost == HealthBoostKind.OVERCHARGE_CELL -> "OVERCHARGE SURGE ACTIVE (10s)"
                    instantBoost == HealthBoostKind.NANO_SHIELD_PACK -> "+45 ARMOR BOOST APPLIED"
                    instantBoost == HealthBoostKind.AUTO_MEDKIT -> "+50 HP MED-BOOST APPLIED"
                    kind.isPermanent -> "${kind.title} UPGRADED TO LV $newLevelOrCount"
                    else -> "${kind.title} ADDED ($newLevelOrCount/${kind.maxCount})"
                }
                applySandboxStorePurchase(profile, actionType, cost, updated, instantBoost, feedbackMessage = feedback)
            }
            return
        }
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                val profile = _activeProfile.value
                val current = profile.toArmoryState()
                val actionType: ArmoryActionType
                val cost: Int
                val newLevelOrCount: Int
                val updated: ArmoryState
                var instantBoost: HealthBoostKind? = null

                if (kind.isPermanent) {
                    val lvl = current.boostLevel(kind)
                    cost = kind.costForNext(lvl) ?: return@withLock
                    if (current.credits < cost) return@withLock
                    actionType = ArmoryActionType.BUY_PERMANENT_BOOST
                    newLevelOrCount = (lvl + 1).coerceAtMost(kind.maxCount)
                    updated = current.copy(
                        credits = current.credits - cost,
                        permanentBoostLevels = current.permanentBoostLevels + (kind.name to newLevelOrCount)
                    )
                } else if (
                    isHubInMissionPause() &&
                    (kind != HealthBoostKind.AUTO_MEDKIT || engine.player.hp < engine.player.maxHp * 0.85f)
                ) {
                    cost = kind.baseCost
                    if (current.credits < cost) return@withLock
                    actionType = ArmoryActionType.BUY_CONSUMABLE
                    newLevelOrCount = 1
                    updated = current.copy(credits = current.credits - cost)
                    instantBoost = kind
                } else {
                    val count = current.boostCount(kind)
                    cost = kind.costForNext(count) ?: return@withLock
                    if (current.credits < cost) return@withLock
                    actionType = ArmoryActionType.BUY_CONSUMABLE
                    newLevelOrCount = (count + 1).coerceAtMost(kind.maxCount)
                    updated = when (kind) {
                        HealthBoostKind.AUTO_MEDKIT -> current.copy(credits = current.credits - cost, reserveMedPacks = newLevelOrCount)
                        HealthBoostKind.NANO_SHIELD_PACK -> current.copy(credits = current.credits - cost, nanoArmorBoosts = newLevelOrCount)
                        HealthBoostKind.OVERCHARGE_CELL -> current.copy(credits = current.credits - cost, overchargeCells = newLevelOrCount)
                        else -> return@withLock
                    }
                }

                val feedback = when {
                    instantBoost == HealthBoostKind.OVERCHARGE_CELL -> "OVERCHARGE SURGE ACTIVE (10s)"
                    instantBoost == HealthBoostKind.NANO_SHIELD_PACK -> "+45 ARMOR BOOST APPLIED"
                    instantBoost == HealthBoostKind.AUTO_MEDKIT -> "+50 HP MED-BOOST APPLIED"
                    kind.isPermanent -> "${kind.title} UPGRADED TO LV $newLevelOrCount"
                    else -> "${kind.title} ADDED ($newLevelOrCount/${kind.maxCount})"
                }
                persistStorePurchase(profile, actionType, kind.name, cost, updated, newLevelOrCount, instantBoost, feedbackMessage = feedback)
                }
            }
        }
    }

    fun buyGear(slot: GearSlot, setId: GearSetId = ProgressionSystem.favoredSetForChapter(_selectedChapterIndex.value)) {
        if (!requireUnlockedForAction()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                val profile = _activeProfile.value
                val current = profile.toArmoryState()
                val cost = slot.storeCost
                if (current.credits < cost) return
                val itemKey = GearCatalog.itemKey(slot, GearRarity.COMMON)
                val newItem = GearItemInstance(
                    id = GearCatalog.newInstanceId("sbx_buy"),
                    slot = slot,
                    rarity = GearRarity.COMMON,
                    level = 1,
                    setId = setId
                )
                val nextItems = current.resolvedGearItems() + newItem
                val nextInv = current.normalizedGearInventory().toMutableMap()
                nextInv[itemKey] = (nextInv[itemKey] ?: 0) + 1
                val updated = current.copy(
                    credits = current.credits - cost,
                    gearInventory = nextInv,
                    gearItems = nextItems
                )
                applySandboxStorePurchase(
                    profile = profile,
                    actionType = ArmoryActionType.BUY_GEAR,
                    cost = cost,
                    updatedArmory = updated,
                    instantBoost = null,
                    feedbackMessage = "${setId.displayName} ${slot.itemTitle} ACQUIRED"
                )
            }
            return
        }
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    val profile = _activeProfile.value
                    val current = profile.toArmoryState()
                    val cost = slot.storeCost
                    if (current.credits < cost) return@withLock
                    val itemKey = GearCatalog.itemKey(slot, GearRarity.COMMON)
                    val newItem = GearItemInstance(
                        id = GearCatalog.newInstanceId("buy"),
                        slot = slot,
                        rarity = GearRarity.COMMON,
                        level = 1,
                        setId = setId
                    )
                    val nextItems = current.resolvedGearItems() + newItem
                    val nextInv = current.normalizedGearInventory().toMutableMap()
                    nextInv[itemKey] = (nextInv[itemKey] ?: 0) + 1
                    val updated = current.copy(
                        credits = current.credits - cost,
                        gearInventory = nextInv,
                        gearItems = nextItems
                    )
                    persistStorePurchase(
                        profile = profile,
                        actionType = ArmoryActionType.BUY_GEAR,
                        itemKey = itemKey,
                        cost = cost,
                        updatedArmory = updated,
                        newLevelOrCount = 1,
                        instantBoost = null,
                        feedbackMessage = "${setId.displayName} ${slot.itemTitle} ACQUIRED"
                    )
                }
            }
        }
    }

    fun buySetSupplyCrate(
        setId: GearSetId,
        slot: GearSlot,
        rarity: GearRarity = GearRarity.COMMON
    ) {
        if (!requireUnlockedForAction()) return
        val gemCost = if (rarity == GearRarity.UNCOMMON) {
            ProgressionSystem.SET_UNCOMMON_CRATE_GEM_COST
        } else {
            ProgressionSystem.SET_SUPPLY_CRATE_GEM_COST
        }
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                val profile = _activeProfile.value
                if (profile.gems < gemCost) {
                    _syncMessage.value = "Need ${gemCost - profile.gems} more Gems."
                    return
                }
                LocalSandboxProfileStore.applySetSupplyCrate(profile, setId, slot, rarity, gemCost)
                    .onSuccess { savedProfile ->
                        applyPurchasedState(savedProfile, instantBoost = null)
                        _syncMessage.value = "${rarity.label} ${EquipmentSetCatalog.setPieceTitle(setId, slot)} ACQUIRED"
                    }
                    .onFailure { err -> _syncMessage.value = err.message }
            }
            return
        }
        if (repository == null) return
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    val profile = _activeProfile.value
                    if (profile.gems < gemCost) {
                        _syncMessage.value = "Need ${gemCost - profile.gems} more Gems."
                        return@withLock
                    }
                    repository.commitSetSupplyCrate(profile, setId, slot, rarity, gemCost)
                        .onSuccess { savedProfile ->
                            applyPurchasedState(savedProfile, instantBoost = null)
                            _syncMessage.value = "${rarity.label} ${EquipmentSetCatalog.setPieceTitle(setId, slot)} ACQUIRED"
                        }
                        .onFailure { err -> _syncMessage.value = err.message }
                }
            }
        }
    }

    fun upgradeGearItem(itemId: String) {
        if (!requireLobbyLoadoutMutation()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                val profile = _activeProfile.value
                val armory = profile.toArmoryState()
                val items = armory.resolvedGearItems()
                val target = items.firstOrNull { it.id == itemId } ?: return
                val quote = ProgressionSystem.quoteGearUpgrade(target, armory.playerLevel, profile.credits, profile.gems)
                if (!quote.eligible) {
                    _syncMessage.value = quote.blockReason ?: "Upgrade unavailable."
                    return
                }
                LocalSandboxProfileStore.applyGearUpgrade(profile, itemId)
                    .onSuccess { savedProfile ->
                        applyPurchasedState(savedProfile, instantBoost = null)
                        _syncMessage.value = "${target.displayName} → LV.${quote.nextLevel}"
                    }
                    .onFailure { err -> _syncMessage.value = err.message }
            }
            return
        }
        if (repository == null) return
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    val profile = _activeProfile.value
                    val armory = profile.toArmoryState()
                    val items = armory.resolvedGearItems()
                    val target = items.firstOrNull { it.id == itemId } ?: return@withLock
                    val quote = ProgressionSystem.quoteGearUpgrade(target, armory.playerLevel, profile.credits, profile.gems)
                    if (!quote.eligible) {
                        _syncMessage.value = quote.blockReason ?: "Upgrade unavailable."
                        return@withLock
                    }
                    repository.commitGearUpgrade(profile, itemId)
                        .onSuccess { savedProfile ->
                            applyPurchasedState(savedProfile, instantBoost = null)
                            _syncMessage.value = "${target.displayName} → LV.${quote.nextLevel}"
                        }
                        .onFailure { err -> _syncMessage.value = err.message }
                }
            }
        }
    }

    fun equipGearItem(itemId: String?) {
        if (!requireLobbyLoadoutMutation()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                val profile = _activeProfile.value
                val current = profile.toArmoryState()
                val items = current.resolvedGearItems()
                val nextEqIds = current.resolvedEquippedGearIds().toMutableMap()
                val nextEquipped = current.validEquippedGearMap().toMutableMap()
                if (itemId == null) return
                val target = items.firstOrNull { it.id == itemId } ?: return
                if (nextEqIds[target.slot] == target.id) {
                    nextEqIds.remove(target.slot)
                    nextEquipped.remove(target.slot)
                } else {
                    nextEqIds[target.slot] = target.id
                    nextEquipped[target.slot] = target.rarity
                }
                LocalSandboxProfileStore.applyEquipOrConsume(
                    current = profile,
                    equippedWeapon = current.equippedWeapon,
                    equippedGear = nextEquipped,
                    equippedGearIds = nextEqIds,
                    reserveMedPacks = current.reserveMedPacks,
                    nanoArmorBoosts = current.nanoArmorBoosts,
                    overchargeCells = current.overchargeCells
                ).onSuccess { savedProfile ->
                    applyPurchasedState(savedProfile, instantBoost = null)
                }.onFailure { err ->
                    _syncMessage.value = err.message
                }
            }
            return
        }
        if (repository == null) return
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    val profile = _activeProfile.value
                    val current = profile.toArmoryState()
                    val items = current.resolvedGearItems()
                    val nextEqIds = current.resolvedEquippedGearIds().toMutableMap()
                    val nextEquipped = current.validEquippedGearMap().toMutableMap()
                    if (itemId == null) return@withLock
                    val target = items.firstOrNull { it.id == itemId } ?: return@withLock
                    if (nextEqIds[target.slot] == target.id) {
                        nextEqIds.remove(target.slot)
                        nextEquipped.remove(target.slot)
                    } else {
                        nextEqIds[target.slot] = target.id
                        nextEquipped[target.slot] = target.rarity
                    }
                    repository.commitEquipOrConsume(
                        current = profile,
                        equippedWeapon = current.equippedWeapon,
                        equippedGear = nextEquipped,
                        equippedGearIds = nextEqIds,
                        reserveMedPacks = current.reserveMedPacks,
                        nanoArmorBoosts = current.nanoArmorBoosts,
                        overchargeCells = current.overchargeCells
                    ).onSuccess { savedProfile ->
                        applyPurchasedState(savedProfile, instantBoost = null)
                    }.onFailure { err ->
                        _syncMessage.value = err.message
                    }
                }
            }
        }
    }

    fun equipGear(slot: GearSlot, rarity: GearRarity?) {
        if (!requireLobbyLoadoutMutation()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                val profile = _activeProfile.value
                val current = profile.toArmoryState()
                val items = current.resolvedGearItems()
                val nextEquipped = current.validEquippedGearMap().toMutableMap()
                val nextEqIds = current.resolvedEquippedGearIds().toMutableMap()
                val currentlyEquipped = nextEquipped[slot]
                if (rarity == null || currentlyEquipped == rarity) {
                    nextEquipped.remove(slot)
                    nextEqIds.remove(slot)
                } else {
                    if (current.gearCount(slot, rarity) < 1) return
                    nextEquipped[slot] = rarity
                    items.filter { it.slot == slot && it.rarity == rarity }
                        .maxByOrNull { it.safeLevel }
                        ?.let { nextEqIds[slot] = it.id }
                }
                if (nextEquipped == current.validEquippedGearMap() && nextEqIds == current.resolvedEquippedGearIds()) {
                    return
                }
                LocalSandboxProfileStore.applyEquipOrConsume(
                    current = profile,
                    equippedWeapon = current.equippedWeapon,
                    equippedGear = nextEquipped,
                    equippedGearIds = nextEqIds,
                    reserveMedPacks = current.reserveMedPacks,
                    nanoArmorBoosts = current.nanoArmorBoosts,
                    overchargeCells = current.overchargeCells
                ).onSuccess { savedProfile ->
                    applyPurchasedState(savedProfile, instantBoost = null)
                }.onFailure { err ->
                    _syncMessage.value = err.message
                }
            }
            return
        }
        if (repository == null) return
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    val profile = _activeProfile.value
                    val current = profile.toArmoryState()
                    val items = current.resolvedGearItems()
                    val nextEquipped = current.validEquippedGearMap().toMutableMap()
                    val nextEqIds = current.resolvedEquippedGearIds().toMutableMap()
                    val currentlyEquipped = nextEquipped[slot]
                    if (rarity == null || currentlyEquipped == rarity) {
                        nextEquipped.remove(slot)
                        nextEqIds.remove(slot)
                    } else {
                        if (current.gearCount(slot, rarity) < 1) return@withLock
                        nextEquipped[slot] = rarity
                        items.filter { it.slot == slot && it.rarity == rarity }
                            .maxByOrNull { it.safeLevel }
                            ?.let { nextEqIds[slot] = it.id }
                    }
                    if (nextEquipped == current.validEquippedGearMap() && nextEqIds == current.resolvedEquippedGearIds()) {
                        return@withLock
                    }

                    repository.commitEquipOrConsume(
                        current = profile,
                        equippedWeapon = current.equippedWeapon,
                        equippedGear = nextEquipped,
                        equippedGearIds = nextEqIds,
                        reserveMedPacks = current.reserveMedPacks,
                        nanoArmorBoosts = current.nanoArmorBoosts,
                        overchargeCells = current.overchargeCells
                    ).onSuccess { savedProfile ->
                        applyPurchasedState(savedProfile, instantBoost = null)
                    }.onFailure { err ->
                        _syncMessage.value = err.message
                    }
                }
            }
        }
    }

    fun combineGear(
        slot: GearSlot,
        sourceRarity: GearRarity,
        itemIdsToConsume: List<String>? = null
    ) {
        if (!requireLobbyLoadoutMutation()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                val profile = _activeProfile.value
                val current = profile.toArmoryState()
                val items = current.resolvedGearItems()
                val eqIds = current.resolvedEquippedGearIds()
                if (!itemIdsToConsume.isNullOrEmpty()) {
                    GearCatalog.combineValidationError(items, itemIdsToConsume)?.let { err ->
                        _syncMessage.value = err
                        return
                    }
                }
                val result = if (!itemIdsToConsume.isNullOrEmpty()) {
                    GearCatalog.combineInstances(items, eqIds, itemIdsToConsume)
                } else {
                    GearCatalog.combineBySlotRarity(items, eqIds, slot, sourceRarity)
                } ?: return

                LocalSandboxProfileStore.applyGearCombine(
                    current = profile,
                    slot = slot,
                    sourceRarity = sourceRarity,
                    itemIdsToConsume = itemIdsToConsume
                ).onSuccess { savedProfile ->
                    applyPurchasedState(savedProfile, instantBoost = null)
                    _syncMessage.value = "FORGED ${result.craftedItem.displayName} (LV.${result.preservedLevel})"
                }.onFailure { err ->
                    _syncMessage.value = err.message
                }
            }
            return
        }
        if (repository == null) return
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    val profile = _activeProfile.value
                    val current = profile.toArmoryState()
                    val items = current.resolvedGearItems()
                    val eqIds = current.resolvedEquippedGearIds()
                    if (!itemIdsToConsume.isNullOrEmpty()) {
                        GearCatalog.combineValidationError(items, itemIdsToConsume)?.let { err ->
                            _syncMessage.value = err
                            return@withLock
                        }
                    }
                    val result = if (!itemIdsToConsume.isNullOrEmpty()) {
                        GearCatalog.combineInstances(items, eqIds, itemIdsToConsume)
                    } else {
                        GearCatalog.combineBySlotRarity(items, eqIds, slot, sourceRarity)
                    } ?: return@withLock

                    repository.commitGearCombine(
                        current = profile,
                        slot = slot,
                        sourceRarity = sourceRarity,
                        itemIdsToConsume = itemIdsToConsume
                    ).onSuccess { savedProfile ->
                        applyPurchasedState(savedProfile, instantBoost = null)
                        _syncMessage.value = "FORGED ${result.craftedItem.displayName} (LV.${result.preservedLevel})"
                    }.onFailure { err ->
                        _syncMessage.value = err.message
                    }
                }
            }
        }
    }

    fun setItemsLockState(itemIds: Collection<String>, locked: Boolean) {
        if (!requireLobbyLoadoutMutation()) return
        val ids = itemIds.distinct()
        if (ids.isEmpty()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                LocalSandboxProfileStore.toggleItemLock(_activeProfile.value, ids, locked)
                    .onSuccess { saved ->
                        applyPurchasedState(
                            saved,
                            instantBoost = null,
                            feedbackMessage = if (locked) "${ids.size} ITEM(S) LOCKED" else "${ids.size} ITEM(S) UNLOCKED"
                        )
                    }
                    .onFailure { _syncMessage.value = it.message }
            }
            return
        }
        if (repository == null) return
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    repository.commitSetItemsLockState(_activeProfile.value, ids, locked)
                        .onSuccess { saved ->
                            applyPurchasedState(
                                saved,
                                instantBoost = null,
                                feedbackMessage = if (locked) "${ids.size} ITEM(S) LOCKED" else "${ids.size} ITEM(S) UNLOCKED"
                            )
                        }
                        .onFailure { _syncMessage.value = it.message }
                }
            }
        }
    }

    fun dismantleItems(itemIds: Collection<String>) {
        if (!requireLobbyLoadoutMutation()) return
        val ids = itemIds.distinct()
        if (ids.isEmpty()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                LocalSandboxProfileStore.dismantleItems(_activeProfile.value, ids)
                    .onSuccess { (saved, preview) ->
                        applyPurchasedState(
                            saved,
                            instantBoost = null,
                            feedbackMessage = "SALVAGED ${preview.eligibleIds.size} • +${preview.totalCredits} CR • +${preview.yieldedItems.size} MATS"
                        )
                    }
                    .onFailure { _syncMessage.value = it.message }
            }
            return
        }
        if (repository == null) return
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    repository.commitDismantleItems(_activeProfile.value, ids)
                        .onSuccess { (saved, preview) ->
                            applyPurchasedState(
                                saved,
                                instantBoost = null,
                                feedbackMessage = "SALVAGED ${preview.eligibleIds.size} • +${preview.totalCredits} CR • +${preview.yieldedItems.size} MATS"
                            )
                        }
                        .onFailure { _syncMessage.value = it.message }
                }
            }
        }
    }

    fun claimChapterMilestone(chapterIndex: Int) {
        if (!requireUnlockedForAction()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                val profile = _activeProfile.value
                LocalSandboxProfileStore.applyChapterMilestone(profile, chapterIndex)
                    .onSuccess { savedProfile ->
                        applyProfile(savedProfile, selectFrontierStage = false)
                        val rw = ProgressionSystem.chapterMilestoneReward(chapterIndex)
                        _syncMessage.value = "CHAPTER ${chapterIndex + 1} MASTERY: +${rw.gems} GEMS • +${rw.credits} CR • +${rw.xp} XP"
                    }
                    .onFailure { err -> _syncMessage.value = err.message }
            }
            return
        }
        if (repository == null) return
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    val profile = _activeProfile.value
                    repository.commitChapterMilestone(profile, chapterIndex)
                        .onSuccess { savedProfile ->
                            applyProfile(savedProfile, selectFrontierStage = false)
                            val rw = ProgressionSystem.chapterMilestoneReward(chapterIndex)
                            _syncMessage.value = "CHAPTER ${chapterIndex + 1} MASTERY: +${rw.gems} GEMS • +${rw.credits} CR • +${rw.xp} XP"
                        }
                        .onFailure { err -> _syncMessage.value = err.message }
                }
            }
        }
    }

    private fun applySandboxStorePurchase(
        profile: UserPlayerProfile,
        actionType: ArmoryActionType,
        cost: Int,
        updatedArmory: ArmoryState,
        instantBoost: HealthBoostKind?,
        feedbackMessage: String? = null
    ) {
        if (sessionDisposed || !isLocalSandbox || profile.userId != DevelopmentAccessConfig.SANDBOX_USER_ID) {
            return
        }
        LocalSandboxProfileStore.applyStorePurchase(
            current = profile,
            actionType = actionType,
            cost = cost,
            updatedArmory = updatedArmory
        ).onSuccess { savedProfile ->
            applyPurchasedState(savedProfile, instantBoost = instantBoost, feedbackMessage = feedbackMessage)
        }.onFailure { err ->
            _syncMessage.value = err.message
        }
    }

    private suspend fun persistStorePurchase(
        profile: UserPlayerProfile,
        actionType: ArmoryActionType,
        itemKey: String,
        cost: Int,
        updatedArmory: ArmoryState,
        newLevelOrCount: Int,
        instantBoost: HealthBoostKind?,
        feedbackMessage: String? = null
    ) {
        if (sessionDisposed || !isAuthenticated || repository == null || profile.userId != currentUserId) {
            return
        }
        repository.commitStorePurchase(
            current = profile,
            actionType = actionType,
            itemKey = itemKey,
            cost = cost,
            updatedArmory = updatedArmory,
            newLevelOrCount = newLevelOrCount
        ).onSuccess { savedProfile ->
            applyPurchasedState(savedProfile, instantBoost = instantBoost, feedbackMessage = feedbackMessage)
        }.onFailure { err ->
            _syncMessage.value = err.message
        }
    }

    private fun applyPurchasedState(
        savedProfile: UserPlayerProfile,
        instantBoost: HealthBoostKind?,
        feedbackMessage: String? = null
    ) {
        val previousArmory = _armory.value
        _activeProfile.value = savedProfile
        val armoryState = savedProfile.toArmoryState()
        _armory.value = armoryState
        engine.applyArmoryUpdate(armoryState, instantBoost = instantBoost)
        _hud.value = buildCurrentHudSnapshot()
        syncPaginationAfterMutation(previousArmory, armoryState, refreshServerCounts = true)
        soundEffects.play(GameSoundEvent.PICKUP)
        if (!feedbackMessage.isNullOrBlank()) {
            showShopFeedback(feedbackMessage)
        }
    }

    fun selectChapter(chapterIndex: Int) {
        val clamped = chapterIndex.coerceIn(0, CampaignData.CHAPTER_COUNT - 1)
        _selectedChapterIndex.value = clamped
        val chapter = CampaignData.getChapter(clamped)
        val latestUnlocked = chapter.stages
            .filter { it.globalIndex <= _unlockedGlobalStage.value }
            .maxByOrNull { it.stageNumber }
            ?: chapter.stages.first()
        _selectedStage.value = latestUnlocked
        persistSettingsChange()
    }

    fun selectStage(stage: StageSpec) {
        val canonical = CampaignData.allStages.getOrNull(stage.globalIndex) ?: return
        if (canonical != stage) return
        if (canonical.globalIndex <= _unlockedGlobalStage.value || isSandboxStageOverrideEnabled()) {
            _selectedStage.value = canonical
            _selectedChapterIndex.value = canonical.chapterIndex
            persistSettingsChange()
        }
    }

    fun deploy() {
        if (!requireUnlockedForAction()) return
        val frontier = CampaignData.getStage(_unlockedGlobalStage.value)
        deployStageInternal(frontier, preserveTestRun = false)
    }

    fun retryCurrentStage() {
        if (!requireUnlockedForAction()) return
        val preserveTest = _isStageOverrideTestRun.value && isSandboxStageOverrideEnabled()
        deployStageInternal(engine.currentStage, preserveTestRun = preserveTest)
    }

    fun deployNextStage() {
        if (!requireUnlockedForAction()) return
        if (_isStageOverrideTestRun.value) {
            openCampaign()
            return
        }
        val next = CampaignData.nextStage(engine.currentStage) ?: engine.currentStage
        deployStageInternal(next, preserveTestRun = false)
    }

    fun deployStage(stage: StageSpec) {
        deployStageInternal(stage, preserveTestRun = false)
    }

    private fun deployStageInternal(stage: StageSpec, preserveTestRun: Boolean) {
        if (!isLocalSandbox && !isAuthenticated) {
            openAuthPrompt()
            return
        }
        if (!assetsFullyLoaded || !_profileLoaded.value) {
            startOnlineBootstrap()
            return
        }
        if (!isLocalSandbox && !networkMonitor.checkCapabilitiesOnline()) {
            _connectionLost.value = true
            return
        }
        val canonical = CampaignData.allStages.getOrNull(stage.globalIndex)
        if (canonical == null || canonical != stage) return

        val isLockedStage = canonical.globalIndex > _unlockedGlobalStage.value
        val overrideAllowed = isSandboxStageOverrideEnabled()
        if (isLockedStage && !overrideAllowed) {
            _syncMessage.value = "Stage locked until prior stages are cleared."
            return
        }

        if (_isStageOverrideTestRun.value) {
            discardTestRunBuffers()
        } else {
            flushEconomyDelta(forcePersist = true)
        }

        val isTestRun = overrideAllowed && (isLockedStage || preserveTestRun)
        _isStageOverrideTestRun.value = isTestRun

        _selectedStage.value = canonical
        _selectedChapterIndex.value = canonical.chapterIndex
        engine.bestScore = _bestScore.value
        engine.armoryState = _armory.value
        val isFirstClear = !isTestRun && (_stageStars.value[canonical.globalIndex] ?: 0) == 0
        engine.startStage(canonical, _difficulty.value, isFirstClear = isFirstClear)
        resourceManager.preloadNextStageIfInSameChapter(canonical)
        if (!isTestRun) {
            flushEconomyDelta(forcePersist = true)
        }
        _isFullMapOpen.value = false
        wasPlayingBeforeFullMap = false
        _isCosmeticPreviewOpen.value = false
        _screen.value = GameScreen.PLAYING
        _hud.value = buildCurrentHudSnapshot()
        _renderTick.value = _renderTick.value + 1L
    }

    private fun buildCurrentHudSnapshot(): HudSnapshot =
        engine.buildHudSnapshot().let { snap ->
            if (_isStageOverrideTestRun.value) {
                snap.copy(
                    isSandboxTestRun = true,
                    isNewBest = false
                )
            } else {
                snap
            }
        }

    private fun discardTestRunBuffers() {
        engine.drainEconomyDelta()
        pendingCreditBuffer = 0
        pendingXpBuffer = 0
        pendingGemBuffer = 0
        pendingMedUsedBuffer = 0
        pendingNanoUsedBuffer = 0
        pendingOverchargeUsedBuffer = 0
        pendingPlaytimeSecondsBuffer = 0f
        pendingGearDropsBuffer.clear()
        pendingGearInstancesBuffer.clear()
        pendingSupplyDropsBuffer.clear()
    }

    fun openFullMap() {
        if (_screen.value == GameScreen.PLAYING && !engine.isPlayerDying && !engine.isPlayerCelebrating) {
            _isCosmeticPreviewOpen.value = false
            wasPlayingBeforeFullMap = true
            clearGameplayInputs()
            _isFullMapOpen.value = true
        }
    }

    fun closeFullMap() {
        if (!_isFullMapOpen.value) return
        _isFullMapOpen.value = false
        clearGameplayInputs()
        if (wasPlayingBeforeFullMap && _screen.value == GameScreen.PLAYING) {
            _hud.value = buildCurrentHudSnapshot()
        }
        wasPlayingBeforeFullMap = false
    }

    fun openCosmeticPreview() {
        if (_screen.value == GameScreen.PLAYING &&
            engine.canUseSandboxCosmeticPreview() &&
            !engine.isPlayerDying &&
            !engine.isPlayerCelebrating
        ) {
            _isFullMapOpen.value = false
            wasPlayingBeforeFullMap = false
            clearGameplayInputs()
            _isCosmeticPreviewOpen.value = true
            _hud.value = buildCurrentHudSnapshot()
        }
    }

    fun closeCosmeticPreview() {
        if (!_isCosmeticPreviewOpen.value) return
        _isCosmeticPreviewOpen.value = false
        clearGameplayInputs()
        if (_screen.value == GameScreen.PLAYING) {
            _hud.value = buildCurrentHudSnapshot()
        }
    }

    fun selectSandboxCosmeticWeapon(weapon: WeaponType?) {
        if (!engine.canUseSandboxCosmeticPreview()) return
        engine.setSandboxCosmeticWeapon(weapon)
        _hud.value = buildCurrentHudSnapshot()
        _renderTick.value = _renderTick.value + 1L
    }

    private fun clearGameplayInputs() {
        engine.moveInputX = 0f
        engine.moveInputY = 0f
        engine.aimInputX = 0f
        engine.aimInputY = 0f
        engine.isFiringInput = false
    }

    fun pause() {
        if (_isFullMapOpen.value) {
            _isFullMapOpen.value = false
            wasPlayingBeforeFullMap = false
        }
        _isCosmeticPreviewOpen.value = false
        if (_screen.value == GameScreen.PLAYING && !engine.isPlayerDying && !engine.isPlayerCelebrating) {
            pauseEngineUiOnly()
            flushEconomyDelta(forcePersist = true)
        }
    }

    private fun pauseEngineUiOnly() {
        if (_screen.value == GameScreen.PLAYING) {
            clearGameplayInputs()
            _screen.value = GameScreen.PAUSED
        }
    }

    fun resume() {
        if (!requireUnlockedForAction()) return
        if (!isLocalSandbox && (_connectionLost.value || !networkMonitor.checkCapabilitiesOnline())) {
            _connectionLost.value = true
            return
        }
        if (_screen.value == GameScreen.PAUSED) {
            _screen.value = GameScreen.PLAYING
        }
    }

    fun returnToMenu() {
        _isFullMapOpen.value = false
        wasPlayingBeforeFullMap = false
        _isCosmeticPreviewOpen.value = false
        if (_isStageOverrideTestRun.value) {
            discardTestRunBuffers()
            _isStageOverrideTestRun.value = false
        } else {
            flushEconomyDelta(forcePersist = true)
        }
        clearGameplayInputs()
        _screen.value = GameScreen.MENU
    }

    fun onViewportChanged(widthPx: Float, heightPx: Float, density: Float) {
        engine.updateViewport(widthPx, heightPx, density)
    }

    fun updateMoveStick(x: Float, y: Float) {
        if (_isFullMapOpen.value || _isCosmeticPreviewOpen.value) return
        engine.moveInputX = x
        engine.moveInputY = y
    }

    fun setFiring(firing: Boolean) {
        if (_isFullMapOpen.value || _isCosmeticPreviewOpen.value) return
        engine.isFiringInput = firing
    }

    fun triggerDash() {
        if (_isFullMapOpen.value || _isCosmeticPreviewOpen.value) return
        engine.triggerDash()
    }

    fun throwGrenade() {
        if (_isFullMapOpen.value || _isCosmeticPreviewOpen.value) return
        engine.throwGrenade()
    }

    fun switchWeapon() {
        if (_isFullMapOpen.value || _isCosmeticPreviewOpen.value) return
        engine.switchWeapon()
    }

    fun tickFrame(dtSeconds: Float) {
        if (_screen.value != GameScreen.PLAYING || _isFullMapOpen.value || _isCosmeticPreviewOpen.value || _connectionLost.value || !isPlayUnlocked()) return
        if (!_isStageOverrideTestRun.value && !engine.isPlayerDying && !engine.isPlayerCelebrating) {
            pendingPlaytimeSecondsBuffer += dtSeconds.coerceIn(0f, 0.25f)
            _totalPlaytimeSeconds.value = _activeProfile.value.totalPlaytimeSeconds +
                pendingPlaytimeSecondsBuffer.toLong().coerceAtLeast(0L)
        }
        engine.step(dtSeconds)
        val visibleObjects = engine.enemies.size + engine.bullets.size + engine.pickups.size + engine.explosions.size
        val activeVfx = engine.particles.size + engine.smokePlumes.size + engine.shellCasings.size + engine.scorchDecals.size
        if (performanceManager.recordFrame(dtSeconds, visibleObjects, activeVfx)) {
            engine.applyAdaptiveProfile(performanceManager.currentProfile)
            _performanceSnapshot.value = performanceManager.latestSnapshot
        }
        for (sfx in engine.drainSounds()) {
            soundEffects.play(sfx)
        }
        if (!_isStageOverrideTestRun.value) {
            val currentDiscovered = engine.currentStage1PersistedDiscoveredSectors()
            if (currentDiscovered != lastPersistedStage1Sectors) {
                lastPersistedStage1Sectors = currentDiscovered
                exitFlushScope.launch {
                    withContext(NonCancellable) {
                        runCatching { prefs.saveStage1DiscoveredSectors(currentDiscovered) }
                    }
                }
            }
        }
        val tick = _renderTick.value + 1L
        _renderTick.value = tick
        _hud.value = buildCurrentHudSnapshot()

        if (engine.isStageClear) {
            val cleared = engine.currentStage
            val stars = engine.earnedStars.coerceIn(1, 3)
            val finalScore = engine.score
            _screen.value = GameScreen.STAGE_CLEAR
            if (_isStageOverrideTestRun.value) {
                discardTestRunBuffers()
            } else {
                commitFinalMissionOutcome(
                    stageGlobalIndex = cleared.globalIndex,
                    starsEarned = stars,
                    score = finalScore,
                    bestWaveCandidate = (cleared.globalIndex + 1).coerceAtMost(CampaignData.TOTAL_STAGES),
                    reason = RewardReason.STAGE_CLEAR
                )
            }
        } else if (engine.isGameOver) {
            _screen.value = GameScreen.GAME_OVER
            if (_isStageOverrideTestRun.value) {
                discardTestRunBuffers()
            } else {
                val finalScore = engine.score
                val finalWave = clearedWaveProxy()
                commitFinalMissionOutcome(
                    stageGlobalIndex = engine.currentStage.globalIndex,
                    starsEarned = 0,
                    score = finalScore,
                    bestWaveCandidate = finalWave,
                    reason = RewardReason.MISSION_END
                )
            }
        } else {
            flushEconomyDelta(forcePersist = false)
        }
    }

    private fun drainEngineIntoBuffer(): Boolean {
        if (_isStageOverrideTestRun.value) {
            discardTestRunBuffers()
            return false
        }
        val delta = engine.drainEconomyDelta() ?: return false
        pendingCreditBuffer += delta.creditsEarned.coerceAtLeast(0)
        pendingXpBuffer += delta.xpEarned.coerceAtLeast(0)
        pendingGemBuffer += delta.gemsEarned.coerceAtLeast(0)
        pendingMedUsedBuffer += delta.medPacksUsed.coerceAtLeast(0)
        pendingNanoUsedBuffer += delta.nanoBoostsUsed.coerceAtLeast(0)
        pendingOverchargeUsedBuffer += delta.overchargeCellsUsed.coerceAtLeast(0)
        for ((key, count) in delta.gearDrops) {
            val norm = GearCatalog.normalizeItemKey(key) ?: continue
            if (count > 0 && norm in GearCatalog.COMMON_KEYS) {
                pendingGearDropsBuffer[norm] = (pendingGearDropsBuffer[norm] ?: 0) + count
            }
        }
        if (delta.gearItemDrops.isNotEmpty()) {
            pendingGearInstancesBuffer += delta.gearItemDrops
        }
        if (delta.supplyItemDrops.isNotEmpty()) {
            pendingSupplyDropsBuffer += delta.supplyItemDrops
        }

        val current = _armory.value
        val nextGearInv = if (delta.gearDrops.isEmpty()) {
            current.gearInventory
        } else {
            current.normalizedGearInventory().toMutableMap().apply {
                for ((key, count) in delta.gearDrops) {
                    val norm = GearCatalog.normalizeItemKey(key) ?: continue
                    if (count > 0 && norm in GearCatalog.COMMON_KEYS) {
                        this[norm] = (this[norm] ?: 0) + count
                    }
                }
            }
        }
        val nextGearItems = if (delta.gearItemDrops.isEmpty()) {
            current.gearItems
        } else {
            current.resolvedGearItems() + delta.gearItemDrops
        }
        val nextVaultItems = if (delta.supplyItemDrops.isEmpty()) {
            current.vaultItems
        } else {
            current.vaultItems + delta.supplyItemDrops
        }
        val optimisticXp = (current.totalLifetimeXp + delta.xpEarned.coerceAtLeast(0).toLong())
            .coerceAtMost(ProgressionSystem.MAX_LIFETIME_XP)
        val optimisticLevels = ProgressionSystem.stateFromLifetimeXp(optimisticXp, current.totalLevelsGained).totalLevelsGained
        val optimistic = current.copy(
            credits = (current.credits + delta.creditsEarned).coerceAtLeast(0),
            gems = (current.gems + delta.gemsEarned.coerceAtLeast(0)).coerceAtMost(ProgressionSystem.MAX_GEMS),
            totalLifetimeXp = optimisticXp,
            totalLevelsGained = optimisticLevels,
            reserveMedPacks = (current.reserveMedPacks - delta.medPacksUsed).coerceAtLeast(0),
            nanoArmorBoosts = (current.nanoArmorBoosts - delta.nanoBoostsUsed).coerceAtLeast(0),
            overchargeCells = (current.overchargeCells - delta.overchargeCellsUsed).coerceAtLeast(0),
            gearInventory = nextGearInv,
            gearItems = nextGearItems,
            vaultItems = nextVaultItems
        )
        _armory.value = optimistic
        engine.armoryState = optimistic
        if (delta.gearDrops.isNotEmpty() ||
            delta.gearItemDrops.isNotEmpty() ||
            delta.supplyItemDrops.isNotEmpty() ||
            delta.medPacksUsed > 0 ||
            delta.nanoBoostsUsed > 0 ||
            delta.overchargeCellsUsed > 0
        ) {
            syncPaginationAfterMutation(current, optimistic, refreshServerCounts = false)
        }
        return true
    }

    private fun drainPendingPlaytimeSeconds(): Long {
        val wholeSeconds = pendingPlaytimeSecondsBuffer.toLong().coerceIn(0L, 7200L)
        if (wholeSeconds > 0L) {
            pendingPlaytimeSecondsBuffer = (pendingPlaytimeSecondsBuffer - wholeSeconds).coerceAtLeast(0f)
        }
        return wholeSeconds
    }

    private fun flushEconomyDelta(forcePersist: Boolean) {
        if (_isStageOverrideTestRun.value) {
            discardTestRunBuffers()
            return
        }
        drainEngineIntoBuffer()
        val hasConsumableDelta = pendingMedUsedBuffer > 0 || pendingNanoUsedBuffer > 0 || pendingOverchargeUsedBuffer > 0
        val hasGearDrops = pendingGearDropsBuffer.isNotEmpty() || pendingGearInstancesBuffer.isNotEmpty() || pendingSupplyDropsBuffer.isNotEmpty()
        val hasProgressionDelta = pendingXpBuffer > 0 || pendingGemBuffer > 0
        val hasPlaytimeDelta = pendingPlaytimeSecondsBuffer >= if (forcePersist) 1f else 60f
        val shouldPersist = if (forcePersist) {
            pendingCreditBuffer > 0 || hasProgressionDelta || hasConsumableDelta || hasGearDrops || hasPlaytimeDelta
        } else {
            pendingCreditBuffer >= 100 || pendingXpBuffer >= 120 || pendingGemBuffer > 0 ||
                pendingGearDropsBuffer.values.sum() >= 3 || hasPlaytimeDelta
        }
        if (!shouldPersist) return

        val creditsToCommit = pendingCreditBuffer.coerceIn(0, PlayerProfileRepository.MAX_REWARD_CREDIT_DELTA)
        pendingCreditBuffer = (pendingCreditBuffer - creditsToCommit).coerceAtLeast(0)
        val xpToCommit = pendingXpBuffer.coerceIn(0, ProgressionSystem.MAX_REWARD_XP_DELTA)
        pendingXpBuffer = (pendingXpBuffer - xpToCommit).coerceAtLeast(0)
        val gemsToCommit = pendingGemBuffer.coerceIn(0, ProgressionSystem.MAX_REWARD_GEMS_DELTA)
        pendingGemBuffer = (pendingGemBuffer - gemsToCommit).coerceAtLeast(0)
        val medToCommit = pendingMedUsedBuffer.also { pendingMedUsedBuffer = 0 }
        val nanoToCommit = pendingNanoUsedBuffer.also { pendingNanoUsedBuffer = 0 }
        val overchargeToCommit = pendingOverchargeUsedBuffer.also { pendingOverchargeUsedBuffer = 0 }
        val dropsToCommit = pendingGearDropsBuffer.toMap().also { pendingGearDropsBuffer.clear() }
        val itemDropsToCommit = pendingGearInstancesBuffer.toList().also { pendingGearInstancesBuffer.clear() }
        val supplyDropsToCommit = pendingSupplyDropsBuffer.toList().also { pendingSupplyDropsBuffer.clear() }
        val playtimeToCommit = drainPendingPlaytimeSeconds()
        val stageIdx = engine.currentStage.globalIndex
        val score = engine.score
        val waveCandidate = clearedWaveProxy()

        if (!isPlayUnlocked()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                if (sessionDisposed) return
                LocalSandboxProfileStore.applyMissionReward(
                    current = _activeProfile.value,
                    creditDelta = creditsToCommit,
                    xpDelta = xpToCommit,
                    gemDelta = gemsToCommit,
                    stageGlobalIndex = stageIdx,
                    starsEarned = 0,
                    score = score,
                    bestWaveCandidate = waveCandidate,
                    medPacksUsed = medToCommit,
                    nanoBoostsUsed = nanoToCommit,
                    overchargeUsed = overchargeToCommit,
                    reason = RewardReason.MISSION_CHECKPOINT,
                    gearDrops = dropsToCommit,
                    gearItemDrops = itemDropsToCommit,
                    supplyItemDrops = supplyDropsToCommit,
                    playtimeDeltaSeconds = playtimeToCommit,
                    winDelta = 0,
                    lossDelta = 0
                ).onSuccess { savedProfile ->
                    applyProfile(savedProfile, selectFrontierStage = false)
                }.onFailure { err ->
                    pendingPlaytimeSecondsBuffer += playtimeToCommit
                    _syncMessage.value = err.message
                }
            }
            return
        }
        if (repository == null) return
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    if (sessionDisposed) return@withLock
                    val profile = _activeProfile.value
                    if (profile.userId != currentUserId || profile.userId.isBlank()) return@withLock
                    repository.commitMissionReward(
                        current = profile,
                        creditDelta = creditsToCommit,
                        xpDelta = xpToCommit,
                        gemDelta = gemsToCommit,
                        stageGlobalIndex = stageIdx,
                        starsEarned = 0,
                        score = score,
                        bestWaveCandidate = waveCandidate,
                        medPacksUsed = medToCommit,
                        nanoBoostsUsed = nanoToCommit,
                        overchargeUsed = overchargeToCommit,
                        reason = RewardReason.MISSION_CHECKPOINT,
                        gearDrops = dropsToCommit,
                        gearItemDrops = itemDropsToCommit,
                        supplyItemDrops = supplyDropsToCommit,
                        playtimeDeltaSeconds = playtimeToCommit,
                        winDelta = 0,
                        lossDelta = 0
                    ).onSuccess { savedProfile ->
                        applyProfile(savedProfile, selectFrontierStage = false)
                    }.onFailure { err ->
                        pendingPlaytimeSecondsBuffer += playtimeToCommit
                        _syncMessage.value = err.message
                    }
                }
            }
        }
    }

    private fun commitFinalMissionOutcome(
        stageGlobalIndex: Int,
        starsEarned: Int,
        score: Int,
        bestWaveCandidate: Int,
        reason: RewardReason
    ) {
        if (_isStageOverrideTestRun.value) {
            discardTestRunBuffers()
            return
        }
        drainEngineIntoBuffer()
        val creditsToCommit = pendingCreditBuffer.coerceIn(0, PlayerProfileRepository.MAX_REWARD_CREDIT_DELTA)
        pendingCreditBuffer = (pendingCreditBuffer - creditsToCommit).coerceAtLeast(0)
        val xpToCommit = pendingXpBuffer.coerceIn(0, ProgressionSystem.MAX_REWARD_XP_DELTA)
        pendingXpBuffer = (pendingXpBuffer - xpToCommit).coerceAtLeast(0)
        val gemsToCommit = pendingGemBuffer.coerceIn(0, ProgressionSystem.MAX_REWARD_GEMS_DELTA)
        pendingGemBuffer = (pendingGemBuffer - gemsToCommit).coerceAtLeast(0)
        val medToCommit = pendingMedUsedBuffer.also { pendingMedUsedBuffer = 0 }
        val nanoToCommit = pendingNanoUsedBuffer.also { pendingNanoUsedBuffer = 0 }
        val overchargeToCommit = pendingOverchargeUsedBuffer.also { pendingOverchargeUsedBuffer = 0 }
        val dropsToCommit = pendingGearDropsBuffer.toMap().also { pendingGearDropsBuffer.clear() }
        val itemDropsToCommit = pendingGearInstancesBuffer.toList().also { pendingGearInstancesBuffer.clear() }
        val supplyDropsToCommit = pendingSupplyDropsBuffer.toList().also { pendingSupplyDropsBuffer.clear() }
        val playtimeToCommit = drainPendingPlaytimeSeconds()
        val winDelta = if (reason == RewardReason.STAGE_CLEAR && starsEarned > 0) 1 else 0
        val lossDelta = if (reason == RewardReason.MISSION_END) 1 else 0

        if (winDelta > 0) _totalWins.value = _totalWins.value + winDelta
        if (lossDelta > 0) _totalLosses.value = _totalLosses.value + lossDelta

        if (starsEarned > 0) {
            val nextUnlock = (stageGlobalIndex + 1).coerceAtMost(CampaignData.TOTAL_STAGES - 1)
            if (nextUnlock > _unlockedGlobalStage.value) {
                _unlockedGlobalStage.value = nextUnlock
            }
            val updatedStars = _stageStars.value.toMutableMap()
            if (starsEarned > (updatedStars[stageGlobalIndex] ?: 0)) {
                updatedStars[stageGlobalIndex] = starsEarned
                _stageStars.value = updatedStars
            }
        }
        if (score > _bestScore.value) _bestScore.value = score
        if (bestWaveCandidate > _bestWave.value) _bestWave.value = bestWaveCandidate

        if (!isPlayUnlocked()) return
        if (isLocalSandbox) {
            synchronized(sandboxLock) {
                if (sessionDisposed) return
                LocalSandboxProfileStore.applyMissionReward(
                    current = _activeProfile.value,
                    creditDelta = creditsToCommit,
                    xpDelta = xpToCommit,
                    gemDelta = gemsToCommit,
                    stageGlobalIndex = stageGlobalIndex,
                    starsEarned = starsEarned,
                    score = score,
                    bestWaveCandidate = bestWaveCandidate,
                    medPacksUsed = medToCommit,
                    nanoBoostsUsed = nanoToCommit,
                    overchargeUsed = overchargeToCommit,
                    reason = reason,
                    gearDrops = dropsToCommit,
                    gearItemDrops = itemDropsToCommit,
                    supplyItemDrops = supplyDropsToCommit,
                    playtimeDeltaSeconds = playtimeToCommit,
                    winDelta = winDelta,
                    lossDelta = lossDelta
                ).onSuccess { savedProfile ->
                    applyProfile(savedProfile, selectFrontierStage = false)
                }.onFailure { err ->
                    pendingPlaytimeSecondsBuffer += playtimeToCommit
                    _syncMessage.value = err.message
                }
            }
            return
        }
        if (repository == null) return
        exitFlushScope.launch {
            withContext(NonCancellable) {
                transactionMutex.withLock {
                    if (sessionDisposed) return@withLock
                    val profile = _activeProfile.value
                    if (profile.userId != currentUserId || profile.userId.isBlank()) return@withLock
                    repository.commitMissionReward(
                        current = profile,
                        creditDelta = creditsToCommit,
                        xpDelta = xpToCommit,
                        gemDelta = gemsToCommit,
                        stageGlobalIndex = stageGlobalIndex,
                        starsEarned = starsEarned,
                        score = score,
                        bestWaveCandidate = bestWaveCandidate,
                        medPacksUsed = medToCommit,
                        nanoBoostsUsed = nanoToCommit,
                        overchargeUsed = overchargeToCommit,
                        reason = reason,
                        gearDrops = dropsToCommit,
                        gearItemDrops = itemDropsToCommit,
                        supplyItemDrops = supplyDropsToCommit,
                        playtimeDeltaSeconds = playtimeToCommit,
                        winDelta = winDelta,
                        lossDelta = lossDelta
                    ).onSuccess { savedProfile ->
                        applyProfile(savedProfile, selectFrontierStage = false)
                    }.onFailure { err ->
                        pendingPlaytimeSecondsBuffer += playtimeToCommit
                        _syncMessage.value = err.message
                    }
                }
            }
        }
    }

    fun flushAllOnExit(pauseGame: Boolean = false) {
        if (pauseGame && _screen.value == GameScreen.PLAYING) {
            pauseEngineUiOnly()
        }
        drainEngineIntoBuffer()
        val settingsSnapshot = currentUiSettings()
        val creditsToCommit = pendingCreditBuffer.coerceIn(0, PlayerProfileRepository.MAX_REWARD_CREDIT_DELTA)
        pendingCreditBuffer = (pendingCreditBuffer - creditsToCommit).coerceAtLeast(0)
        val xpToCommit = pendingXpBuffer.coerceIn(0, ProgressionSystem.MAX_REWARD_XP_DELTA)
        pendingXpBuffer = (pendingXpBuffer - xpToCommit).coerceAtLeast(0)
        val gemsToCommit = pendingGemBuffer.coerceIn(0, ProgressionSystem.MAX_REWARD_GEMS_DELTA)
        pendingGemBuffer = (pendingGemBuffer - gemsToCommit).coerceAtLeast(0)
        val medToCommit = pendingMedUsedBuffer.also { pendingMedUsedBuffer = 0 }
        val nanoToCommit = pendingNanoUsedBuffer.also { pendingNanoUsedBuffer = 0 }
        val overchargeToCommit = pendingOverchargeUsedBuffer.also { pendingOverchargeUsedBuffer = 0 }
        val dropsToCommit = pendingGearDropsBuffer.toMap().also { pendingGearDropsBuffer.clear() }
        val itemDropsToCommit = pendingGearInstancesBuffer.toList().also { pendingGearInstancesBuffer.clear() }
        val supplyDropsToCommit = pendingSupplyDropsBuffer.toList().also { pendingSupplyDropsBuffer.clear() }
        val playtimeToCommit = drainPendingPlaytimeSeconds()
        val stageIdx = engine.currentStage.globalIndex
        val score = engine.score
        val waveCandidate = clearedWaveProxy()

        exitFlushScope.launch {
            flushAllOnExitInternal(
                settingsSnapshot = settingsSnapshot,
                creditsToCommit = creditsToCommit,
                xpToCommit = xpToCommit,
                gemsToCommit = gemsToCommit,
                medToCommit = medToCommit,
                nanoToCommit = nanoToCommit,
                overchargeToCommit = overchargeToCommit,
                dropsToCommit = dropsToCommit,
                itemDropsToCommit = itemDropsToCommit,
                supplyDropsToCommit = supplyDropsToCommit,
                playtimeToCommit = playtimeToCommit,
                stageIdx = stageIdx,
                score = score,
                waveCandidate = waveCandidate
            )
        }
    }

    suspend fun flushAllOnExitAndAwait(pauseGame: Boolean = true) {
        if (pauseGame && _screen.value == GameScreen.PLAYING) {
            pauseEngineUiOnly()
        }
        drainEngineIntoBuffer()
        val settingsSnapshot = currentUiSettings()
        val creditsToCommit = pendingCreditBuffer.coerceIn(0, PlayerProfileRepository.MAX_REWARD_CREDIT_DELTA)
        pendingCreditBuffer = (pendingCreditBuffer - creditsToCommit).coerceAtLeast(0)
        val xpToCommit = pendingXpBuffer.coerceIn(0, ProgressionSystem.MAX_REWARD_XP_DELTA)
        pendingXpBuffer = (pendingXpBuffer - xpToCommit).coerceAtLeast(0)
        val gemsToCommit = pendingGemBuffer.coerceIn(0, ProgressionSystem.MAX_REWARD_GEMS_DELTA)
        pendingGemBuffer = (pendingGemBuffer - gemsToCommit).coerceAtLeast(0)
        val medToCommit = pendingMedUsedBuffer.also { pendingMedUsedBuffer = 0 }
        val nanoToCommit = pendingNanoUsedBuffer.also { pendingNanoUsedBuffer = 0 }
        val overchargeToCommit = pendingOverchargeUsedBuffer.also { pendingOverchargeUsedBuffer = 0 }
        val dropsToCommit = pendingGearDropsBuffer.toMap().also { pendingGearDropsBuffer.clear() }
        val itemDropsToCommit = pendingGearInstancesBuffer.toList().also { pendingGearInstancesBuffer.clear() }
        val supplyDropsToCommit = pendingSupplyDropsBuffer.toList().also { pendingSupplyDropsBuffer.clear() }
        val playtimeToCommit = drainPendingPlaytimeSeconds()
        val stageIdx = engine.currentStage.globalIndex
        val score = engine.score
        val waveCandidate = clearedWaveProxy()

        withContext(Dispatchers.IO + NonCancellable) {
            flushAllOnExitInternal(
                settingsSnapshot = settingsSnapshot,
                creditsToCommit = creditsToCommit,
                xpToCommit = xpToCommit,
                gemsToCommit = gemsToCommit,
                medToCommit = medToCommit,
                nanoToCommit = nanoToCommit,
                overchargeToCommit = overchargeToCommit,
                dropsToCommit = dropsToCommit,
                itemDropsToCommit = itemDropsToCommit,
                supplyDropsToCommit = supplyDropsToCommit,
                playtimeToCommit = playtimeToCommit,
                stageIdx = stageIdx,
                score = score,
                waveCandidate = waveCandidate
            )
        }
    }

    suspend fun prepareForSignOutAndAwait() {
        flushAllOnExitAndAwait(pauseGame = true)
        sessionDisposed = true
        _profileLoaded.value = false
        profileObserverJob?.cancel()
        profileObserverJob = null
        shopFeedbackJob?.cancel()
        shopFeedbackJob = null
        withContext(Dispatchers.IO + NonCancellable) {
            runCatching { prefs.clearAccountUiSettings() }
            GamePreferences.purgeLegacyGuestData(getApplication())
        }
        resetInMemoryAccountState()
        _screen.value = GameScreen.MENU
    }

    private suspend fun flushAllOnExitInternal(
        settingsSnapshot: ClientUiSettings,
        creditsToCommit: Int,
        xpToCommit: Int,
        gemsToCommit: Int,
        medToCommit: Int,
        nanoToCommit: Int,
        overchargeToCommit: Int,
        dropsToCommit: Map<String, Int>,
        itemDropsToCommit: List<GearItemInstance>,
        supplyDropsToCommit: List<InventoryItemInstance>,
        playtimeToCommit: Long,
        stageIdx: Int,
        score: Int,
        waveCandidate: Int
    ) {
        val currentGraphics = _graphicsPreset.value
        val currentAudio = _audioSettings.value
        withContext(NonCancellable) {
            if (sessionDisposed || !assetsFullyLoaded) {
                return@withContext
            }
            if (!isLocalSandbox) {
                runCatching { prefs.saveGraphicsPreset(currentGraphics) }
                runCatching { prefs.saveAudioSettings(currentAudio) }
            }
            val hasRewardDelta = creditsToCommit > 0 || xpToCommit > 0 || gemsToCommit > 0 ||
                medToCommit > 0 || nanoToCommit > 0 || overchargeToCommit > 0 ||
                dropsToCommit.isNotEmpty() || itemDropsToCommit.isNotEmpty() ||
                supplyDropsToCommit.isNotEmpty() || playtimeToCommit > 0L
            if (isLocalSandbox) {
                // Sandbox progress and account UI settings stay strictly in memory (never written to prefs/Firestore).
                synchronized(sandboxLock) {
                    var profile = _activeProfile.value
                    if (profile.userId == DevelopmentAccessConfig.SANDBOX_USER_ID) {
                        if (hasRewardDelta) {
                            LocalSandboxProfileStore.applyMissionReward(
                                current = profile,
                                creditDelta = creditsToCommit,
                                xpDelta = xpToCommit,
                                gemDelta = gemsToCommit,
                                stageGlobalIndex = stageIdx,
                                starsEarned = 0,
                                score = score,
                                bestWaveCandidate = waveCandidate,
                                medPacksUsed = medToCommit,
                                nanoBoostsUsed = nanoToCommit,
                                overchargeUsed = overchargeToCommit,
                                reason = RewardReason.MISSION_CHECKPOINT,
                                gearDrops = dropsToCommit,
                                gearItemDrops = itemDropsToCommit,
                                supplyItemDrops = supplyDropsToCommit,
                                playtimeDeltaSeconds = playtimeToCommit,
                                winDelta = 0,
                                lossDelta = 0
                            ).onSuccess { savedProfile ->
                                profile = savedProfile
                                _activeProfile.value = savedProfile
                            }
                        }
                        if (profile.settings != settingsSnapshot) {
                            LocalSandboxProfileStore.applySettings(profile, settingsSnapshot).onSuccess { savedProfile ->
                                _activeProfile.value = savedProfile
                            }
                        }
                    }
                }
                return@withContext
            }
            if (!isAuthenticated || !_profileLoaded.value || repository == null) {
                return@withContext
            }
            runCatching { prefs.saveAllSettings(settingsSnapshot) }
            transactionMutex.withLock {
                var profile = _activeProfile.value
                if (profile.userId == currentUserId && profile.userId.isNotBlank()) {
                    if (hasRewardDelta) {
                        repository.commitMissionReward(
                            current = profile,
                            creditDelta = creditsToCommit,
                            xpDelta = xpToCommit,
                            gemDelta = gemsToCommit,
                            stageGlobalIndex = stageIdx,
                            starsEarned = 0,
                            score = score,
                            bestWaveCandidate = waveCandidate,
                            medPacksUsed = medToCommit,
                            nanoBoostsUsed = nanoToCommit,
                            overchargeUsed = overchargeToCommit,
                            reason = RewardReason.MISSION_CHECKPOINT,
                            gearDrops = dropsToCommit,
                            gearItemDrops = itemDropsToCommit,
                            supplyItemDrops = supplyDropsToCommit,
                            playtimeDeltaSeconds = playtimeToCommit,
                            winDelta = 0,
                            lossDelta = 0
                        ).onSuccess { savedProfile ->
                            profile = savedProfile
                            _activeProfile.value = savedProfile
                        }
                    }
                    if (profile.settings != settingsSnapshot) {
                        repository.commitSettings(profile, settingsSnapshot).onSuccess { savedProfile ->
                            _activeProfile.value = savedProfile
                        }
                    }
                }
            }
        }
    }

    private fun clearedWaveProxy(): Int = engine.currentStage.globalIndex + 1

    override fun onCleared() {
        flushAllOnExit(pauseGame = true)
        sessionDisposed = true
        profileObserverJob?.cancel()
        resourceManager.shutdown()
        networkMonitor.release()
        soundEffects.release()
        super.onCleared()
    }
}
