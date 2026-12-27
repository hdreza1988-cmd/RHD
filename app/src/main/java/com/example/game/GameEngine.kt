package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class GameEngine {
    companion object {
        const val DEFAULT_STAGE1_CAMERA_ZOOM = 1.38f
        const val DEFAULT_STAGE1_PLAYER_VISUAL_SCALE = 1.30f
        const val DEFAULT_STAGE1_OFFSCREEN_SAFETY_MARGIN = 80f
        const val DEFAULT_LOCAL_MINIMAP_SPAN_MULTIPLIER = MinimapViewportMath.DEFAULT_LOCAL_SPAN_MULTIPLIER
        const val MAX_SCIFI_EFFECTS = 24
        const val MAX_PROJECTILES_FOR_SPLIT = 220
    }

    var worldWidth: Float = MapBuilder.WORLD_WIDTH
        private set
    var worldHeight: Float = MapBuilder.WORLD_HEIGHT
        private set

    var difficulty: Difficulty = Difficulty.VETERAN
        private set
    var shootingMode: ShootingControlMode = ShootingControlMode.AUTO
    var graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH
        private set
    var adaptiveProfile: AdaptivePerformanceProfile =
        AdaptivePerformanceProfile.forPresetAndTier(graphicsPreset, adaptiveEnabled = true, trimTier = 0)
        private set
    var armoryState: ArmoryState = ArmoryState()
    var activeReserveMedPacks: Int = 0
        private set
    private var pendingCreditDelta = 0
    private var pendingXpDelta = 0
    private var pendingGemDelta = 0
    private var pendingMedPackConsumed = 0
    private var pendingNanoBoostConsumed = 0
    private var pendingOverchargeConsumed = 0
    private val pendingGearDrops = mutableMapOf<String, Int>()
    private val pendingGearInstances = mutableListOf<GearItemInstance>()
    private val pendingSupplyDrops = mutableListOf<InventoryItemInstance>()
    private val earnedGearDrops = mutableMapOf<String, Int>()
    private var isFirstClearRun = true
    var earnedCredits: Int = 0
        private set
    var earnedXp: Int = 0
        private set
    var earnedGems: Int = 0
        private set
    var runLevelsGained: Int = 0
        private set
    private var startRunLevel: Int = 1

    var currentStage: StageSpec = CampaignData.getStage(0)
        private set
    var currentChapter: ChapterSpec = CampaignData.getChapter(0)
        private set

    var activeMap: GeneratedBattlefieldMap = MapBuilder.buildMap(CampaignData.getStage(0))
        private set
    var groundPatches: List<GroundPatch> = activeMap.groundPatches
        private set
    var concretePads: List<ConcretePad> = activeMap.pads
        private set
    var barbedWireStrips: List<BarbedWireStrip> = activeMap.barbedWireStrips
        private set
    var mapLanes: List<MapLane> = activeMap.lanes
        private set
    var mapFloorZones: List<FloorZone> = activeMap.floorZones
        private set
    var mapEnvProps: List<EnvProp> = activeMap.envProps
        private set
    var mapLandmarks: List<MapLandmark> = activeMap.landmarks
        private set
    val obstacles: MutableList<Obstacle> = mutableListOf()
    val scorchDecals: MutableList<ScorchDecal> = mutableListOf()
    val smokePlumes: MutableList<SmokePlume> = mutableListOf()
    val ambientDust: MutableList<AmbientDust> = mutableListOf()
    val shellCasings: MutableList<ShellCasing> = mutableListOf()
    val enemies: MutableList<EnemyEntity> = mutableListOf()
    val bullets: MutableList<Bullet> = mutableListOf()
    val grenades: MutableList<GrenadeEntity> = mutableListOf()
    val mortars: MutableList<MortarStrike> = mutableListOf()
    val sciFiEffects: MutableList<SciFiFieldEffect> = mutableListOf()
    val explosions: MutableList<ExplosionEffect> = mutableListOf()
    val spawnFlares: MutableList<SpawnFlare> = mutableListOf()
    val particles: MutableList<Particle> = mutableListOf()
    val floatingTexts: MutableList<FloatingText> = mutableListOf()
    val pickups: MutableList<Pickup> = mutableListOf()

    var player: PlayerState = PlayerState(activeMap.playerSpawnX, activeMap.playerSpawnY)
        private set

    // Auto-aim nearest enemy target tracking
    var lockedEnemyId: Int? = null
        private set
    var lockedEnemyX: Float = 0f
        private set
    var lockedEnemyY: Float = 0f
        private set
    var lockedEnemyDistance: Float = 9999f
        private set

    private var nextSciFiEffectId = 1
    private var mistSlowTimer = 0f

    // Continuous world clock for animated environment & cinema VFX
    var worldTime: Float = 0f
        private set
    var explosionLightFlash: Float = 0f
        private set

    // Chapter 1 — Stage 1 reconnaissance & fog-of-war state (strictly null on Stages 2..150)
    var stage1Exploration: Stage1ExplorationState? = null
        private set

    // Session-only Sandbox Lab exploration world & optional POI discovery state
    var sandboxWorldConfig: SandboxWorldConfig = SandboxWorldConfig()
        private set
    var sandboxExploration: SandboxExplorationState? = null
        private set

    // Visual-only Sandbox cosmetic preview override (never mutates player.weapon, armory, or stats)
    var sandboxCosmeticWeapon: WeaponType? = null
        private set

    fun canUseSandboxCosmeticPreview(): Boolean =
        currentStage.missionType == MissionType.SANDBOX

    fun setSandboxCosmeticWeapon(weapon: WeaponType?) {
        sandboxCosmeticWeapon = if (canUseSandboxCosmeticPreview()) weapon else null
    }

    fun resolvedHeldWeaponVisual(): WeaponType =
        if (canUseSandboxCosmeticPreview()) (sandboxCosmeticWeapon ?: player.weapon) else player.weapon

    fun configureSandboxWorldSize(
        width: Float,
        height: Float,
        seed: Long = sandboxWorldConfig.seed
    ) {
        sandboxWorldConfig = sandboxWorldConfig.copy(
            worldWidth = width.coerceAtLeast(1200f),
            worldHeight = height.coerceAtLeast(900f),
            seed = seed
        )
    }
    private var seededStage1DiscoveredSectors: Set<String> = emptySet()

    fun seedStage1DiscoveredSectors(sectorIds: Set<String>) {
        seededStage1DiscoveredSectors = sectorIds.toSet()
        stage1Exploration?.seedPersistedIds(sectorIds)
    }

    fun currentStage1PersistedDiscoveredSectors(): Set<String> =
        stage1Exploration?.persistedDiscoveredIds?.toSet() ?: seededStage1DiscoveredSectors

    // Camera follows player with smooth spring damping & subtle aim look-ahead
    var cameraX: Float = activeMap.playerSpawnX
        private set
    var cameraY: Float = activeMap.playerSpawnY
        private set
    var viewportWidth: Float = 1280f
    var viewportHeight: Float = 720f
    var viewportDensity: Float = 2.0f
        private set

    /**
     * Unzoomed viewport-derived baseline scale shared across all stages.
     */
    var baseWorldScale: Float = 1.0f
        private set

    /**
     * Effective [StageVisualConfig] resolved for [currentStage].
     * All 150 existing stages and any future stage inherit [StageVisualDefaults.DEFAULT] automatically.
     */
    var currentStageVisualConfig: StageVisualConfig = StageVisualDefaults.DEFAULT
        private set

    /**
     * Global camera zoom multiplier baseline (default 1.38f, 20% closer than 1.15f),
     * applied once via [applyEffectiveWorldScale] across all stages and overridable per stage.
     */
    var stage1CameraZoomMultiplier: Float = DEFAULT_STAGE1_CAMERA_ZOOM
        set(value) {
            field = value.coerceIn(0.75f, 2.0f)
            applyEffectiveWorldScale()
            clampCameraToWorldBounds()
        }

    /**
     * Global player character visual scale multiplier (default 1.30f).
     * Never alters collision radius ([PlayerEntity.radius]) or movement speed.
     */
    var stage1PlayerVisualScaleMultiplier: Float = DEFAULT_STAGE1_PLAYER_VISUAL_SCALE
        set(value) {
            field = value.coerceIn(0.85f, 1.80f)
        }

    /**
     * Global extra off-screen spawn safety margin (in world units) added around every enemy's
     * full rendered visual footprint outside the visible camera viewport.
     */
    var stage1OffscreenSafetyMargin: Float = DEFAULT_STAGE1_OFFSCREEN_SAFETY_MARGIN
        set(value) {
            field = value.coerceIn(0f, 400f)
        }

    /**
     * Configurable local minimap visible span multiplier relative to the active gameplay viewport.
     * Default 2.0f shows approximately 2× the gameplay viewport width and height around the player.
     */
    var localMinimapSpanMultiplier: Float = DEFAULT_LOCAL_MINIMAP_SPAN_MULTIPLIER
        set(value) {
            field = value.coerceIn(
                MinimapViewportMath.MIN_LOCAL_SPAN_MULTIPLIER,
                MinimapViewportMath.MAX_LOCAL_SPAN_MULTIPLIER
            )
        }

    private fun resolveStage1BootSurface(x: Float, y: Float): Stage1BootSurface {
        // Check weathered concrete / asphalt road lanes & pads first (hard surface)
        for (i in concretePads.indices) {
            val pad = concretePads[i]
            if (x >= pad.x && x <= pad.x + pad.w && y >= pad.y && y <= pad.y + pad.h) {
                return Stage1BootSurface.CONCRETE
            }
        }
        for (i in mapFloorZones.indices) {
            val fz = mapFloorZones[i]
            if (x >= fz.x && x <= fz.x + fz.w && y >= fz.y && y <= fz.y + fz.h) {
                return Stage1BootSurface.STONE
            }
        }
        for (i in mapLanes.indices) {
            val lane = mapLanes[i]
            if (x >= lane.x && x <= lane.x + lane.w && y >= lane.y && y <= lane.y + lane.h) {
                return when (lane.kind) {
                    MapLaneKind.ASPHALT_ROAD, MapLaneKind.RAIL_TRACK, MapLaneKind.LAB_CORRIDOR -> Stage1BootSurface.CONCRETE
                    MapLaneKind.STONE_CAUSEWAY, MapLaneKind.RUINED_AVENUE -> Stage1BootSurface.STONE
                    else -> Stage1BootSurface.DIRT
                }
            }
        }
        // Central spawn courtyard sandstone helipad circle (matches Stage1DesertEnvironmentRenderer)
        val cx = worldWidth * 0.5f
        val cy = worldHeight * 0.5f
        if (hypot(x - cx, y - cy) < 120f) return Stage1BootSurface.STONE
        // Southern/western cracked dirt patches heuristically tint warm terracotta
        if (y > worldHeight * 0.52f && x < worldWidth * 0.45f) return Stage1BootSurface.DIRT
        return Stage1BootSurface.SAND
    }

    private var appliedStageZoomMultiplier: Float = 1.0f
    private var _worldScale: Float = stageCameraZoomMultiplier(currentStage)

    /**
     * Authoritative world-to-screen Canvas rendering scale.
     * External direct writes replace [baseWorldScale] cleanly so the Stage 1
     * multiplier is never double-applied.
     */
    var worldScale: Float
        get() = _worldScale
        set(value) {
            val clamped = value.coerceAtLeast(0.1f)
            _worldScale = clamped
            baseWorldScale = clamped
            appliedStageZoomMultiplier = 1.0f
        }

    var shakeIntensity: Float = 0f
        private set
    var shakeOffsetX: Float = 0f
        private set
    var shakeOffsetY: Float = 0f
        private set
    var damageVignette: Float = 0f
        private set

    // Touch inputs normalized [-1..1]
    var moveInputX: Float = 0f
    var moveInputY: Float = 0f
    var aimInputX: Float = 0f
    var aimInputY: Float = 0f
    var isFiringInput: Boolean = false

    // Match stats
    var score: Int = 0
        private set
    var bestScore: Int = 0
    var wave: Int = 1
        private set
    var kills: Int = 0
        private set
    var combo: Int = 0
        private set
    var maxCombo: Int = 0
        private set
    var comboTimer: Float = 0f
        private set
    private val maxComboTime = 3.6f

    var shotsFired: Int = 0
        private set
    var shotsHit: Int = 0
        private set
    var isPlayerDying: Boolean = false
        private set
    var deathSequenceTimer: Float = 0f
        private set
    private val deathSequenceDuration: Float = 1.65f
    val deathAnimProgress: Float
        get() = when {
            isGameOver -> 1f
            isPlayerDying -> (deathSequenceTimer / 1.15f).coerceIn(0f, 1f)
            else -> 0f
        }
    var isGameOver: Boolean = false
        private set
    var isPlayerCelebrating: Boolean = false
        private set
    var victorySequenceTimer: Float = 0f
        private set
    private val victorySequenceDuration: Float = 1.75f
    private var victoryBurstIndex: Int = 0
    val victoryAnimProgress: Float
        get() = when {
            isStageClear -> 1f
            isPlayerCelebrating -> (victorySequenceTimer / victorySequenceDuration).coerceIn(0f, 1f)
            else -> 0f
        }
    var isStageClear: Boolean = false
        private set
    var earnedStars: Int = 0
        private set
    var isNewBest: Boolean = false
        private set

    // Stage timing & 4-wave schedule (8 min total; waves at 0:00, 2:00, 4:00, 6:00)
    private val stageDurationSeconds = 480f
    private val waveTriggerTimes = floatArrayOf(0f, 120f, 240f, 360f)
    private var stageElapsedSeconds = 0f
    private var currentWaveNumber = 1 // 1..4
    private var waveEnemyCounts = DifficultyProgression.waveEnemyCountsForStage(0)
    private var waveSpawnedCounts = IntArray(4)
    private var enemiesToSpawnInWave: Int = 0
    private var pendingBossesInStage: Int = 0
    private var bossPendingInCurrentWave: Boolean = false
    private var stage1VanguardTankPending: Boolean = false
    private var stage1VanguardMortarPending: Boolean = false
    private val stage1SciFiEvaluationQueue = ArrayDeque<EnemyKind>()
    private data class PendingStage1Spawn(
        val kind: EnemyKind,
        val waveTier: Int,
        val hpMultiplier: Float = 1f,
        val initialFireTimerOverride: Float? = null,
        val marksVanguardTank: Boolean = false,
        val marksVanguardMortar: Boolean = false
    )
    private val stage1PendingSpawns = mutableListOf<PendingStage1Spawn>()
    private var stage1PendingDeadlockTimer: Float = 0f
    private var spawnTimer: Float = 0f
    private var waveBreakTimer: Float = 0f

    val pendingOffscreenSpawnsCount: Int
        get() = stage1PendingSpawns.size

    fun waveSpawnedCount(waveNumber: Int): Int =
        waveSpawnedCounts.getOrElse(waveNumber - 1) { 0 }

    // Mission archetype telemetry & tracking
    var hvtKills: Int = 0
        private set
    var hvtTargetCount: Int = 0
        private set
    private var pendingHvtsInWave: Int = 0
    private var waveHvtQuotas = intArrayOf(0, 0, 0, 0)
    var failureReason: String? = null
        private set
    var waveBannerText: String? = null
        private set
    var waveBannerTimer: Float = 0f
        private set
    private val waveBannerDuration = 2.4f

    private var nextEnemyId = 1
    private var nextPickupId = 1
    private var hitStopTimer = 0f
    private var frameTick = 0L

    private var spawnPoints: List<Pair<Float, Float>> = activeMap.enemySpawnPoints
    private val soundQueue = ArrayDeque<GameSoundEvent>()
    private data class PendingExplosion(
        val x: Float,
        val y: Float,
        val radius: Float,
        val damage: Float,
        val fromPlayer: Boolean
    )
    private val pendingExplosions = ArrayDeque<PendingExplosion>()
    private var isProcessingExplosions = false
    private val rng = Random(System.currentTimeMillis())

    init {
        reset(difficulty)
    }

    fun drainSounds(): List<GameSoundEvent> {
        if (soundQueue.isEmpty()) return emptyList()
        val list = soundQueue.toList()
        soundQueue.clear()
        return list
    }

    data class RunEconomyDelta(
        val creditsEarned: Int,
        val xpEarned: Int = 0,
        val gemsEarned: Int = 0,
        val medPacksUsed: Int,
        val nanoBoostsUsed: Int,
        val overchargeCellsUsed: Int,
        val gearDrops: Map<String, Int> = emptyMap(),
        val gearItemDrops: List<GearItemInstance> = emptyList(),
        val supplyItemDrops: List<InventoryItemInstance> = emptyList()
    )

    fun drainEconomyDelta(): RunEconomyDelta? {
        if (pendingCreditDelta == 0 &&
            pendingXpDelta == 0 &&
            pendingGemDelta == 0 &&
            pendingMedPackConsumed == 0 &&
            pendingNanoBoostConsumed == 0 &&
            pendingOverchargeConsumed == 0 &&
            pendingGearDrops.isEmpty() &&
            pendingGearInstances.isEmpty() &&
            pendingSupplyDrops.isEmpty()
        ) return null
        val d = RunEconomyDelta(
            creditsEarned = pendingCreditDelta,
            xpEarned = pendingXpDelta,
            gemsEarned = pendingGemDelta,
            medPacksUsed = pendingMedPackConsumed,
            nanoBoostsUsed = pendingNanoBoostConsumed,
            overchargeCellsUsed = pendingOverchargeConsumed,
            gearDrops = pendingGearDrops.toMap(),
            gearItemDrops = pendingGearInstances.toList(),
            supplyItemDrops = pendingSupplyDrops.toList()
        )
        pendingCreditDelta = 0
        pendingXpDelta = 0
        pendingGemDelta = 0
        pendingMedPackConsumed = 0
        pendingNanoBoostConsumed = 0
        pendingOverchargeConsumed = 0
        pendingGearDrops.clear()
        pendingGearInstances.clear()
        pendingSupplyDrops.clear()
        return d
    }

    fun applyArmoryUpdate(updated: ArmoryState, instantBoost: HealthBoostKind? = null) {
        val prevMaxHp = player.maxHp
        val prevMaxShield = player.maxShield
        val prevMaxGrenades = player.maxGrenades
        val prevWeapon = armoryState.equippedWeapon
        val prevMagSizes = IntArray(WeaponType.entries.size) { idx ->
            armoryState.effectiveMagSize(WeaponType.entries[idx])
        }
        armoryState = updated

        val newMaxHp = updated.maxHp()
        val newMaxShield = updated.maxShield()
        val newMaxGrenades = updated.maxGrenadeCapacity()
        player.maxHp = newMaxHp
        player.maxShield = newMaxShield
        player.maxGrenades = newMaxGrenades
        if (newMaxHp > prevMaxHp) {
            player.hp = min(newMaxHp, player.hp + (newMaxHp - prevMaxHp))
        } else if (player.hp > newMaxHp) {
            player.hp = newMaxHp
        }
        if (newMaxShield > prevMaxShield) {
            player.shield = min(newMaxShield, player.shield + (newMaxShield - prevMaxShield))
        } else if (player.shield > newMaxShield) {
            player.shield = newMaxShield
        }
        if (newMaxGrenades > prevMaxGrenades) {
            player.grenades = (player.grenades + (newMaxGrenades - prevMaxGrenades)).coerceAtMost(newMaxGrenades)
        } else if (player.grenades > newMaxGrenades) {
            player.grenades = newMaxGrenades
        }

        if (updated.equippedWeapon != prevWeapon && updated.isWeaponUnlocked(updated.equippedWeapon)) {
            player.weapon = updated.equippedWeapon
            player.reloadTimer = 0f
            player.burstRemaining = 0
            player.burstTimer = 0f
            player.rapidHitStacks = 0
            player.rapidHitTimer = 0f
        }
        WeaponType.entries.forEach { w ->
            val maxMag = updated.effectiveMagSize(w)
            val oldMax = prevMagSizes[w.ordinal]
            if (maxMag > oldMax) {
                player.ammoInMag[w.ordinal] = (player.ammoInMag[w.ordinal] + (maxMag - oldMax)).coerceAtMost(maxMag)
            } else if (player.ammoInMag[w.ordinal] > maxMag) {
                player.ammoInMag[w.ordinal] = maxMag
            }
        }
        activeReserveMedPacks = updated.reserveMedPacks

        when (instantBoost) {
            HealthBoostKind.NANO_SHIELD_PACK -> {
                player.shield = min(player.maxShield, player.shield + 45f)
                player.collectAnimTimer = 0.62f
                player.collectAnimKind = 2
                addFloatingText(player.x, player.y - 36f, "+45 ARMOR BOOST", 3)
            }
            HealthBoostKind.OVERCHARGE_CELL -> {
                player.overchargeTimer = max(player.overchargeTimer, 10f)
                player.setCurrentAmmo(updated.effectiveMagSize(player.weapon))
                player.collectAnimTimer = 0.62f
                player.collectAnimKind = 3
                addFloatingText(player.x, player.y - 36f, "OVERCHARGE 10s!", 1)
            }
            HealthBoostKind.AUTO_MEDKIT -> {
                if (player.hp < player.maxHp * 0.85f) {
                    player.hp = min(player.maxHp, player.hp + 50f)
                    player.collectAnimTimer = 0.62f
                    player.collectAnimKind = 1
                    addFloatingText(player.x, player.y - 36f, "+50 MED-BOOST", 2)
                }
            }
            else -> Unit
        }
    }

    private fun emitSound(event: GameSoundEvent) {
        if (soundQueue.size < 16) soundQueue.addLast(event)
    }

    fun reset(selectedDifficulty: Difficulty) {
        startStage(currentStage, selectedDifficulty)
    }

    fun stageCameraZoomMultiplier(stage: StageSpec = currentStage): Float {
        val cfg = StageVisualDefaults.resolve(stage)
        return if (cfg.cameraZoomMultiplier != StageVisualConfig.DEFAULT_CAMERA_ZOOM) {
            cfg.cameraZoomMultiplier
        } else {
            stage1CameraZoomMultiplier
        }
    }

    fun updateViewport(widthPx: Float, heightPx: Float, density: Float) {
        viewportWidth = widthPx.coerceAtLeast(1f)
        viewportHeight = heightPx.coerceAtLeast(1f)
        viewportDensity = density.coerceAtLeast(0.5f)
        val refScale = (viewportHeight / 720f).coerceIn(0.75f, 1.85f)
        baseWorldScale = refScale * (if (viewportDensity > 3.2f) 1.0f else 1.04f)
        applyEffectiveWorldScale()
        clampCameraToWorldBounds()
    }

    private fun applyEffectiveWorldScale() {
        val targetZoom = stageCameraZoomMultiplier(currentStage)
        appliedStageZoomMultiplier = targetZoom
        _worldScale = (baseWorldScale.coerceAtLeast(0.1f) * targetZoom).coerceAtLeast(0.1f)
    }

    fun worldToScreenX(worldX: Float, camX: Float = cameraX): Float =
        (worldX - camX) * worldScale + viewportWidth * 0.5f

    fun worldToScreenY(worldY: Float, camY: Float = cameraY): Float =
        (worldY - camY) * worldScale + viewportHeight * 0.5f

    fun screenToWorldX(screenX: Float, camX: Float = cameraX): Float =
        camX + (screenX - viewportWidth * 0.5f) / worldScale.coerceAtLeast(0.1f)

    fun screenToWorldY(screenY: Float, camY: Float = cameraY): Float =
        camY + (screenY - viewportHeight * 0.5f) / worldScale.coerceAtLeast(0.1f)

    fun startStage(stage: StageSpec, selectedDifficulty: Difficulty, isFirstClear: Boolean = true) {
        difficulty = selectedDifficulty
        currentStage = stage
        sandboxCosmeticWeapon = null
        currentChapter = CampaignData.getChapter(stage.chapterIndex)
        isFirstClearRun = isFirstClear
        worldWidth = MapBuilder.WORLD_WIDTH
        worldHeight = MapBuilder.WORLD_HEIGHT
        applyEffectiveWorldScale()

        val pendingMapVisualCfg = StageVisualDefaults.resolve(stage)
        activeMap = if (pendingMapVisualCfg.isEmptySandboxMap || stage.isEmptySandboxMap) {
            MapBuilder.buildEmptySandboxMap(
                stage = stage,
                worldW = sandboxWorldConfig.worldWidth,
                worldH = sandboxWorldConfig.worldHeight
            )
        } else {
            MapBuilder.buildMap(stage)
        }
        worldWidth = activeMap.worldWidth
        worldHeight = activeMap.worldHeight
        groundPatches = activeMap.groundPatches
        concretePads = activeMap.pads
        barbedWireStrips = activeMap.barbedWireStrips
        mapLanes = activeMap.lanes
        mapFloorZones = activeMap.floorZones
        mapEnvProps = activeMap.envProps
        mapLandmarks = activeMap.landmarks
        spawnPoints = activeMap.enemySpawnPoints
        obstacles.clear()
        obstacles.addAll(activeMap.obstacles)
        scorchDecals.clear()
        smokePlumes.clear()
        val pendingVisualCfg = StageVisualDefaults.resolve(stage)
        if (pendingVisualCfg.isEmptySandboxMap) {
            ambientDust.clear()
        } else {
            initAmbientDust()
        }
        shellCasings.clear()
        enemies.clear()
        bullets.clear()
        grenades.clear()
        mortars.clear()
        sciFiEffects.clear()
        mistSlowTimer = 0f
        explosions.clear()
        spawnFlares.clear()
        particles.clear()
        floatingTexts.clear()
        pickups.clear()
        soundQueue.clear()
        pendingExplosions.clear()
        isProcessingExplosions = false
        pendingCreditDelta = 0
        pendingXpDelta = 0
        pendingGemDelta = 0
        pendingMedPackConsumed = 0
        pendingNanoBoostConsumed = 0
        pendingOverchargeConsumed = 0
        pendingGearDrops.clear()
        pendingGearInstances.clear()
        pendingSupplyDrops.clear()
        earnedGearDrops.clear()
        earnedCredits = 0
        earnedXp = 0
        earnedGems = 0
        startRunLevel = armoryState.playerLevel
        runLevelsGained = 0

        val startWeapon = if (armoryState.isWeaponUnlocked(armoryState.equippedWeapon)) {
            armoryState.equippedWeapon
        } else {
            WeaponType.PISTOL
        }
        val mags = IntArray(WeaponType.entries.size) { idx ->
            armoryState.effectiveMagSize(WeaponType.entries[idx])
        }
        val startMaxHp = armoryState.maxHp()
        val startMaxShield = armoryState.maxShield()
        val startGrenades = armoryState.startingGrenades()
        val startMaxGrenades = armoryState.maxGrenadeCapacity()
        var startShield = armoryState.startingShield()
        var startOvercharge = 0f

        if (armoryState.nanoArmorBoosts > 0 && startShield < startMaxShield) {
            startShield = min(startMaxShield, startShield + 45f)
            pendingNanoBoostConsumed = 1
        }
        if (armoryState.overchargeCells > 0) {
            startOvercharge = 10f
            pendingOverchargeConsumed = 1
        }
        activeReserveMedPacks = armoryState.reserveMedPacks

        player = PlayerState(
            x = activeMap.playerSpawnX,
            y = activeMap.playerSpawnY,
            hp = startMaxHp,
            maxHp = startMaxHp,
            shield = startShield,
            maxShield = startMaxShield,
            grenades = startGrenades,
            maxGrenades = startMaxGrenades,
            weapon = startWeapon,
            ammoInMag = mags,
            overchargeTimer = startOvercharge
        )
        player.bodyAngle = player.aimAngle
        currentStageVisualConfig = StageVisualDefaults.resolve(stage)
        stage1Exploration = if (currentStageVisualConfig.hasExplorationSectors) {
            Stage1ExplorationState.create(
                spawnX = activeMap.playerSpawnX,
                spawnY = activeMap.playerSpawnY,
                obstacles = obstacles,
                persistedIds = seededStage1DiscoveredSectors
            )
        } else {
            null
        }
        sandboxExploration = if (currentStageVisualConfig.isEmptySandboxMap || stage.isEmptySandboxMap) {
            SandboxExplorationState(
                SandboxWorldData.getOrBuild(
                    worldWidth = worldWidth,
                    worldHeight = worldHeight,
                    seed = sandboxWorldConfig.seed
                )
            )
        } else {
            null
        }
        lockedEnemyId = null
        lockedEnemyDistance = 9999f
        explosionLightFlash = 0f
        worldTime = 0f
        cameraX = player.x
        cameraY = player.y
        clampCameraToWorldBounds()
        shakeIntensity = 0f
        shakeOffsetX = 0f
        shakeOffsetY = 0f
        damageVignette = 0f

        moveInputX = 0f
        moveInputY = 0f
        aimInputX = 0f
        aimInputY = 0f
        isFiringInput = false

        score = 0
        wave = stage.stageNumber
        kills = 0
        combo = 0
        maxCombo = 0
        comboTimer = 0f
        shotsFired = 0
        shotsHit = 0
        isPlayerDying = false
        deathSequenceTimer = 0f
        isPlayerCelebrating = false
        victorySequenceTimer = 0f
        victoryBurstIndex = 0
        isGameOver = false
        isStageClear = false
        earnedStars = 0
        isNewBest = false
        failureReason = null
        hitStopTimer = 0f
        frameTick = 0L

        val isSandboxNoSpawn = !currentStageVisualConfig.autoSpawnEnemies ||
            stage.isEmptySandboxMap ||
            stage.missionType == MissionType.SANDBOX
        waveEnemyCounts = if (isSandboxNoSpawn) {
            IntArray(DifficultyProgression.WAVES_PER_STAGE) { 0 }
        } else {
            DifficultyProgression.waveEnemyCountsForStage(stage)
        }
        waveSpawnedCounts = IntArray(DifficultyProgression.WAVES_PER_STAGE)

        stageElapsedSeconds = 0f
        currentWaveNumber = 0
        pendingBossesInStage = if (isSandboxNoSpawn) 0 else stage.bossCount
        bossPendingInCurrentWave = false
        val isOpeningVanguard = !isSandboxNoSpawn && currentStageVisualConfig.hasOpeningVanguardComposition
        stage1VanguardTankPending = isOpeningVanguard
        stage1VanguardMortarPending = isOpeningVanguard
        stage1SciFiEvaluationQueue.clear()
        if (isOpeningVanguard) {
            // Wave 1 visual evaluation lineup (12 total = Tank + Mortar + all 10 distinct sci-fi models)
            stage1SciFiEvaluationQueue.addAll(
                listOf(
                    EnemyKind.PULSE, EnemyKind.ORB,
                    EnemyKind.SPARK, EnemyKind.BOUNCE,
                    EnemyKind.GLYPH, EnemyKind.ARC,
                    EnemyKind.MIST, EnemyKind.SPLIT,
                    EnemyKind.WISP, EnemyKind.NOVA
                )
            )
        }
        stage1PendingSpawns.clear()
        stage1PendingDeadlockTimer = 0f
        enemiesToSpawnInWave = 0
        waveBreakTimer = 0f
        waveBannerText = null
        waveBannerTimer = 0f

        // Mission archetype tracking reset
        hvtKills = 0
        hvtTargetCount = if (isSandboxNoSpawn) 0 else stage.hvtTargetCount
        waveHvtQuotas = DifficultyProgression.waveHvtQuotas(hvtTargetCount)
        pendingHvtsInWave = 0

        if (!isSandboxNoSpawn) {
            // Wave 1 begins at the 0:00 mark with first enemy attack entry strictly at 1.0s
            launchWave(1, initialSpawnDelay = 1.0f)
        }
    }

    private fun waveHpScale(waveNum: Int): Float =
        DifficultyProgression.waveHpScale(waveNum)

    private fun waveDamageScale(waveNum: Int): Float =
        DifficultyProgression.waveDamageScale(waveNum)

    private fun waveSpeedScale(waveNum: Int): Float =
        DifficultyProgression.waveSpeedScale(waveNum)

    private fun waveCooldownScale(waveNum: Int): Float =
        DifficultyProgression.waveCooldownScale(waveNum)

    private fun maxActiveForWave(waveNum: Int): Int {
        val baseMaxActive = DifficultyProgression.maxActiveForWave(
            stage = currentStage,
            waveNum = waveNum,
            bossActiveNow = enemies.any { it.kind.isBoss }
        )
        return if (currentStage.missionType == MissionType.HOLDOUT) {
            min(baseMaxActive + 2, DifficultyProgression.MAX_ACTIVE_ENEMIES_HARD_CAP)
        } else {
            baseMaxActive
        }
    }

    private fun spawnIntervalForWave(waveNum: Int): Float {
        // Controlled randomized entry interval (±18%)
        val jitter = 0.82f + rng.nextFloat() * 0.36f
        val baseInterval = DifficultyProgression.spawnIntervalForWave(currentStage, waveNum, difficulty, jitter)
        return if (currentStage.missionType == MissionType.HOLDOUT) {
            baseInterval * 0.80f // 20% faster spawn pacing for holdout
        } else {
            baseInterval
        }
    }

    private fun launchWave(waveNum: Int, initialSpawnDelay: Float = 0.55f) {
        currentWaveNumber = waveNum
        wave = waveNum
        enemiesToSpawnInWave = waveEnemyCounts[(waveNum - 1).coerceIn(0, 3)]
        bossPendingInCurrentWave = (waveNum == 4 && pendingBossesInStage > 0)
        pendingHvtsInWave += waveHvtQuotas.getOrElse(waveNum - 1) { 0 }
        spawnTimer = initialSpawnDelay

        if (waveNum > 1) {
            // Tactical resupply between escalating waves (Holdout has rationed supply)
            val isHoldout = currentStage.missionType == MissionType.HOLDOUT
            val hpGain = if (isHoldout) 10f else 22f
            val shieldGain = if (isHoldout) 12f else 22f
            player.hp = min(player.maxHp, player.hp + hpGain)
            player.shield = min(player.maxShield, player.shield + shieldGain)
            if (!isHoldout || waveNum % 2 == 0) {
                player.grenades = min(player.maxGrenades, player.grenades + 1)
            }
            val resupplyText = if (isHoldout) "+RATIONED SUPPLY" else "+SUPPLY DROP"
            addFloatingText(player.x, player.y - 36f, resupplyText, 2)
        }

        val tierLabel = when (waveNum) {
            1 -> "TIER I"
            2 -> "TIER II"
            3 -> "TIER III"
            else -> "TIER IV"
        }
        waveBannerText = when {
            waveNum == 4 && currentStage.isBossStage -> {
                val bTitle = currentStage.bossName.ifBlank { "LV.${currentStage.bossLevel} BOSS" }.uppercase()
                "WAVE 4/4 • $tierLabel • $bTitle"
            }
            currentStage.missionType == MissionType.HOLDOUT ->
                "WAVE $waveNum/4 • $tierLabel • PERIMETER ASSAULT"
            currentStage.missionType == MissionType.PRIORITY_TARGET && pendingHvtsInWave > 0 ->
                "WAVE $waveNum/4 • $tierLabel • HVT INBOUND"
            currentStage.missionType == MissionType.SURVIVAL ->
                "WAVE $waveNum/4 • $tierLabel • EXTRACTION HOLD"
            waveNum == 1 ->
                "WAVE 1/4 • $tierLabel • CONTACT IN 1s"
            else ->
                "WAVE $waveNum/4 • $tierLabel • STRONGER FORCES"
        }
        waveBannerTimer = waveBannerDuration
        emitSound(GameSoundEvent.WAVE_START)
    }

    fun applyGraphicsPreset(preset: GraphicsPreset) {
        if (graphicsPreset == preset) return
        graphicsPreset = preset
        adaptiveProfile = AdaptivePerformanceProfile.forPresetAndTier(
            preset = preset,
            adaptiveEnabled = adaptiveProfile.adaptiveEnabled,
            trimTier = if (adaptiveProfile.adaptiveEnabled) adaptiveProfile.trimTier else 0
        )
        enforceAdaptiveCaps()
    }

    fun applyAdaptiveProfile(profile: AdaptivePerformanceProfile) {
        val synced = if (profile.preset == graphicsPreset) {
            profile
        } else {
            AdaptivePerformanceProfile.forPresetAndTier(
                preset = graphicsPreset,
                adaptiveEnabled = profile.adaptiveEnabled,
                trimTier = profile.trimTier
            )
        }
        if (adaptiveProfile == synced) return
        adaptiveProfile = synced
        enforceAdaptiveCaps()
    }

    private fun enforceAdaptiveCaps() {
        initAmbientDust()
        while (particles.size > adaptiveProfile.effectiveMaxParticles) particles.removeAt(0)
        while (smokePlumes.size > adaptiveProfile.effectiveMaxSmokePlumes) smokePlumes.removeAt(0)
        while (shellCasings.size > adaptiveProfile.effectiveMaxShellCasings) shellCasings.removeAt(0)
        while (scorchDecals.size > adaptiveProfile.effectiveMaxScorchDecals) scorchDecals.removeAt(0)
    }

    private fun initAmbientDust() {
        ambientDust.clear()
        val count = adaptiveProfile.effectiveAmbientDustCount
        if (count <= 0) return
        val emberCut = (count * 0.28f).toInt().coerceAtLeast(1)
        repeat(count) { idx ->
            val isEmber = idx < emberCut
            ambientDust += AmbientDust(
                nx = rng.nextFloat(),
                ny = rng.nextFloat(),
                speedX = (if (isEmber) -0.09f else -0.045f) - rng.nextFloat() * 0.05f,
                speedY = (if (isEmber) -0.035f else 0.018f) + rng.nextFloat() * 0.025f,
                size = if (isEmber) 2.6f + rng.nextFloat() * 2.5f else 2.2f + rng.nextFloat() * 4.5f,
                alpha = if (isEmber) 0.55f + rng.nextFloat() * 0.35f else 0.16f + rng.nextFloat() * 0.2f,
                isEmber = isEmber
            )
        }
    }

    // Single-weapon loadout during gameplay: players equip their chosen weapon in the Armory.
    // This triggers a tactical reload of the equipped weapon if ammo isn't full.
    fun switchWeapon() {
        reloadWeapon()
    }

    fun reloadWeapon() {
        if (isGameOver || isPlayerDying || isPlayerCelebrating || player.reloadTimer > 0f) return
        val maxMag = armoryState.effectiveMagSize(player.weapon)
        if (player.currentAmmo() >= maxMag) return
        player.burstRemaining = 0
        player.burstTimer = 0f
        player.reloadTimer = armoryState.effectiveReloadTime(player.weapon)
        emitSound(GameSoundEvent.RELOAD)
    }

    fun triggerDash() {
        if (isGameOver || isPlayerDying || isPlayerCelebrating || player.dashCooldown > 0f || player.dashTimer > 0f) return
        val mag = hypot(moveInputX, moveInputY)
        if (mag > 0.15f) {
            player.dashDirX = moveInputX / mag
            player.dashDirY = moveInputY / mag
        } else {
            player.dashDirX = cos(player.aimAngle)
            player.dashDirY = sin(player.aimAngle)
        }
        player.dashTimer = 0.19f
        player.dashCooldown = armoryState.dashCooldownSeconds()
        player.invulnTimer = max(player.invulnTimer, 0.28f)
        emitSound(GameSoundEvent.DASH)

        repeat(10) {
            val a = atan2(-player.dashDirY, -player.dashDirX) + (rng.nextFloat() - 0.5f) * 1.1f
            val spd = 80f + rng.nextFloat() * 140f
            particles += Particle(
                x = player.x,
                y = player.y,
                vx = cos(a) * spd,
                vy = sin(a) * spd,
                life = 0.35f + rng.nextFloat() * 0.2f,
                maxLife = 0.55f,
                size = 7f + rng.nextFloat() * 6f,
                kind = 1
            )
        }
    }

    fun throwGrenade() {
        if (isGameOver || isPlayerDying || isPlayerCelebrating || player.grenades <= 0) return
        player.grenades--
        val speed = 490f
        val dirX = cos(player.aimAngle)
        val dirY = sin(player.aimAngle)
        grenades += GrenadeEntity(
            x = player.x + dirX * 22f,
            y = player.y + dirY * 22f,
            vx = dirX * speed + player.vx * 0.25f,
            vy = dirY * speed + player.vy * 0.25f,
            z = 16f,
            vz = 260f,
            fuse = 1.15f,
            maxFuse = 1.15f
        )
        emitSound(GameSoundEvent.GRENADE_THROW)
    }

    fun step(rawDt: Float) {
        if (isGameOver || isStageClear) return
        val dt = rawDt.coerceIn(0f, 0.05f)
        frameTick++
        worldTime += dt

        if (isPlayerDying) {
            deathSequenceTimer += dt
            val worldDt = dt * 0.35f
            updateParticlesAndDecals(worldDt)
            updateExplosions(worldDt)
            updateShake(dt)
            // Ease camera smoothly onto the fallen player so the death animation stays centered
            val camSmooth = 1f - kotlin.math.exp(-6.5f * dt)
            cameraX += (player.x - cameraX) * camSmooth
            cameraY += (player.y - cameraY) * camSmooth
            clampCameraToWorldBounds()
            damageVignette = max(0.58f, damageVignette - dt * 0.45f)
            if (deathSequenceTimer >= deathSequenceDuration) {
                isPlayerDying = false
                isGameOver = true
            }
            return
        }

        if (isPlayerCelebrating) {
            victorySequenceTimer += dt
            player.idlePhase += dt * 3.0f
            player.collectAnimTimer = max(player.collectAnimTimer, 0.5f)
            updateParticlesAndDecals(dt * 0.78f)
            updateExplosions(dt * 0.7f)
            updateShake(dt)
            // Ease camera smoothly onto the victorious player
            val camSmooth = 1f - kotlin.math.exp(-5.8f * dt)
            cameraX += (player.x - cameraX) * camSmooth
            cameraY += (player.y - cameraY) * camSmooth
            clampCameraToWorldBounds()
            damageVignette = max(0f, damageVignette - dt * 2.5f)
            explosionLightFlash = max(0f, explosionLightFlash - dt * 2.2f)

            // Staggered golden celebratory firework & confetti bursts around the player
            val burstTimes = floatArrayOf(0.03f, 0.24f, 0.50f, 0.80f, 1.12f, 1.44f)
            while (victoryBurstIndex < burstTimes.size && victorySequenceTimer >= burstTimes[victoryBurstIndex]) {
                val angle = victoryBurstIndex * 1.25f + 0.4f
                val dist = if (victoryBurstIndex == 0) 0f else 68f + (victoryBurstIndex % 2) * 36f
                spawnVictoryBurst(
                    player.x + cos(angle) * dist,
                    player.y + sin(angle) * dist,
                    isCenter = victoryBurstIndex == 0
                )
                victoryBurstIndex++
            }

            if (victorySequenceTimer >= victorySequenceDuration) {
                isPlayerCelebrating = false
                finalizeStageClear()
            }
            return
        }

        stageElapsedSeconds += dt

        val autoCompleteEnabled = currentStageVisualConfig.autoCompleteWhenCleared &&
            currentStage.missionType != MissionType.SANDBOX
        if (autoCompleteEnabled && stageElapsedSeconds >= stageDurationSeconds) {
            stageElapsedSeconds = stageDurationSeconds
            if (currentStage.missionType == MissionType.PRIORITY_TARGET && hvtKills < hvtTargetCount) {
                failureReason = "HVTs ESCAPED"
                isGameOver = true
                addShake(8f)
                return
            }
            completeCurrentStage()
            return
        }

        if (hitStopTimer > 0f) {
            hitStopTimer -= dt
            updateCamera(dt)
            updateShake(dt)
            return
        }

        updateWaveDirector(dt)
        updatePlayer(dt)
        updateEnemies(dt)
        updateBullets(dt)
        updateGrenades(dt)
        updateMortars(dt)
        updateSciFiEffects(dt)
        updateExplosions(dt)
        updatePickups(dt)
        updateParticlesAndDecals(dt)
        updateTimers(dt)
        updateCamera(dt)
        updateShake(dt)
    }

    private fun updateTimers(dt: Float) {
        if (comboTimer > 0f) {
            comboTimer -= dt
            if (comboTimer <= 0f) {
                combo = 0
                comboTimer = 0f
            }
        }
        if (waveBannerTimer > 0f) {
            waveBannerTimer = max(0f, waveBannerTimer - dt)
            if (waveBannerTimer == 0f) waveBannerText = null
        }
        if (damageVignette > 0f) {
            damageVignette = max(0f, damageVignette - dt * 1.9f)
        }
        if (explosionLightFlash > 0f) {
            explosionLightFlash = max(0f, explosionLightFlash - dt * 2.8f)
        }
        for (i in obstacles.indices) {
            val o = obstacles[i]
            if (o.hitFlash > 0f) o.hitFlash = max(0f, o.hitFlash - dt * 6f)
        }
    }

    private fun updateWaveDirector(dt: Float) {
        if (!currentStageVisualConfig.autoSpawnEnemies ||
            currentStage.isEmptySandboxMap ||
            currentStage.missionType == MissionType.SANDBOX
        ) {
            return
        }
        // Escalate waves strictly at 2:00, 4:00, and 6:00 marks
        if (currentWaveNumber < 4) {
            val nextWaveTrigger = waveTriggerTimes[currentWaveNumber]
            if (stageElapsedSeconds >= nextWaveTrigger) {
                launchWave(currentWaveNumber + 1, initialSpawnDelay = 0.5f)
            }
        }

        val enforceOffscreen = currentStageVisualConfig.enforceOffscreenEnemySpawns
        // Retry any temporarily deferred off-screen spawns before pulling new wave drops
        if (enforceOffscreen && stage1PendingSpawns.isNotEmpty()) {
            flushPendingStage1Spawns(maxActive = maxActiveForWave(currentWaveNumber))
        }

        // Boss deploys promptly at the 6:00 mark on boss stages (5, 10, 15) within Wave 4's enemy budget
        if (bossPendingInCurrentWave && currentWaveNumber == 4 && enemiesToSpawnInWave > 0) {
            val bossKind = when (currentStage.bossLevel) {
                1 -> EnemyKind.BOSS_L1
                2 -> EnemyKind.BOSS_L2
                else -> EnemyKind.BOSS_L3
            }
            if (enforceOffscreen) {
                val validPos = tryFindValidStage1OffscreenSpawn(bossKind)
                if (validPos != null && spawnEnemyAt(bossKind, currentWaveNumber, validPos.first, validPos.second)) {
                    waveSpawnedCounts[currentWaveNumber - 1]++
                } else {
                    stage1PendingSpawns += PendingStage1Spawn(kind = bossKind, waveTier = currentWaveNumber)
                }
            } else {
                val arenaDist = hypot(activeMap.bossArenaCenterX - player.x, activeMap.bossArenaCenterY - player.y)
                val (bx, by) = if (arenaDist > 420f) {
                    activeMap.bossArenaCenterX to activeMap.bossArenaCenterY
                } else {
                    pickRandomEntryPoint()
                }
                spawnEnemyAt(bossKind, currentWaveNumber, bx, by)
                spawnFlares += SpawnFlare(bx, by, life = 1.9f, maxLife = 1.9f, radius = 92f)
                waveSpawnedCounts[currentWaveNumber - 1]++
            }
            enemiesToSpawnInWave = (enemiesToSpawnInWave - 1).coerceAtLeast(0)
            bossPendingInCurrentWave = false
            pendingBossesInStage = (pendingBossesInStage - 1).coerceAtLeast(0)
        }

        // Controlled single & squad drops strictly bounded by stage active cap and remaining wave budget
        spawnTimer -= dt
        val maxActive = maxActiveForWave(currentWaveNumber)
        val reservedPending = if (enforceOffscreen) stage1PendingSpawns.size else 0
        val allowedNow = min(enemiesToSpawnInWave, (maxActive - enemies.size - reservedPending).coerceAtLeast(0))

        if (spawnTimer <= 0f && allowedNow > 0) {
            if (currentStageVisualConfig.hasOpeningVanguardComposition &&
                currentWaveNumber == 1 &&
                (stage1VanguardTankPending || stage1VanguardMortarPending)
            ) {
                var budgetLeft = allowedNow
                if (stage1VanguardTankPending && budgetLeft > 0) {
                    enqueueOrSpawnStage1Unit(
                        kind = EnemyKind.BOSS_L1,
                        waveTier = currentWaveNumber,
                        hpMultiplier = 0.48f,
                        initialFireTimerOverride = 2.6f,
                        marksVanguardTank = true
                    )
                    enemiesToSpawnInWave = (enemiesToSpawnInWave - 1).coerceAtLeast(0)
                    stage1VanguardTankPending = false
                    budgetLeft--
                }
                if (stage1VanguardMortarPending && budgetLeft > 0) {
                    enqueueOrSpawnStage1Unit(
                        kind = EnemyKind.MORTAR,
                        waveTier = currentWaveNumber,
                        hpMultiplier = 0.85f,
                        initialFireTimerOverride = 2.2f,
                        marksVanguardMortar = true
                    )
                    enemiesToSpawnInWave = (enemiesToSpawnInWave - 1).coerceAtLeast(0)
                    stage1VanguardMortarPending = false
                }
                spawnTimer = spawnIntervalForWave(currentWaveNumber)
            } else if (currentStageVisualConfig.hasOpeningVanguardComposition &&
                currentWaveNumber == 1 &&
                stage1SciFiEvaluationQueue.isNotEmpty()
            ) {
                var spawnedInGroup = 0
                val groupTarget = min(2, allowedNow)
                val opening = currentStageVisualConfig.usesOpeningBalanceTuning
                while (spawnedInGroup < groupTarget && stage1SciFiEvaluationQueue.isNotEmpty()) {
                    val nextKind = stage1SciFiEvaluationQueue.removeFirst()
                    enqueueOrSpawnStage1Unit(
                        kind = nextKind,
                        waveTier = currentWaveNumber,
                        hpMultiplier = if (opening) 0.35f else 1f,
                        initialFireTimerOverride = if (opening) (3.2f + rng.nextFloat() * 1.6f) else null
                    )
                    enemiesToSpawnInWave = (enemiesToSpawnInWave - 1).coerceAtLeast(0)
                    spawnedInGroup++
                }
                spawnTimer = spawnIntervalForWave(currentWaveNumber)
            } else {
                val squadRule = DifficultyProgression.squadDropRule(currentStage, currentWaveNumber)
                val isSquadDrop = squadRule.maxGroupSize >= 2 && allowedNow >= 2 && rng.nextFloat() < squadRule.chance
                val groupSize = if (isSquadDrop) {
                    (2 + rng.nextInt(squadRule.maxGroupSize - 1)).coerceAtMost(allowedNow)
                } else {
                    1
                }

                if (enforceOffscreen) {
                    val anchorKind = pickEnemyKindForStage(currentWaveNumber)
                    val firstPos = tryFindValidStage1OffscreenSpawn(anchorKind)
                    if (firstPos != null && spawnEnemyAt(anchorKind, currentWaveNumber, firstPos.first, firstPos.second)) {
                        waveSpawnedCounts[currentWaveNumber - 1]++
                    } else {
                        stage1PendingSpawns += PendingStage1Spawn(kind = anchorKind, waveTier = currentWaveNumber)
                    }
                    enemiesToSpawnInWave = (enemiesToSpawnInWave - 1).coerceAtLeast(0)

                    for (idx in 1 until groupSize) {
                        val memberKind = pickEnemyKindForStage(currentWaveNumber)
                        val memberPos = tryFindValidStage1OffscreenSpawnNear(
                            kind = memberKind,
                            anchorX = firstPos?.first,
                            anchorY = firstPos?.second,
                            spreadIdx = idx,
                            groupSize = groupSize
                        )
                        if (memberPos != null && spawnEnemyAt(memberKind, currentWaveNumber, memberPos.first, memberPos.second)) {
                            waveSpawnedCounts[currentWaveNumber - 1]++
                        } else {
                            stage1PendingSpawns += PendingStage1Spawn(kind = memberKind, waveTier = currentWaveNumber)
                        }
                        enemiesToSpawnInWave = (enemiesToSpawnInWave - 1).coerceAtLeast(0)
                    }
                } else {
                    val (anchorX, anchorY) = pickRandomEntryPoint()
                    if (groupSize >= 2) {
                        spawnFlares += SpawnFlare(anchorX, anchorY, life = 1.55f, maxLife = 1.55f, radius = 64f)
                        repeat(groupSize) { idx ->
                            val angle = (idx.toFloat() / groupSize) * (2f * PI.toFloat()) + rng.nextFloat() * 0.6f
                            val spread = 34f + rng.nextFloat() * 28f
                            val ex = (anchorX + cos(angle) * spread).coerceIn(70f, worldWidth - 70f)
                            val ey = (anchorY + sin(angle) * spread).coerceIn(70f, worldHeight - 70f)
                            spawnEnemyAt(pickEnemyKindForStage(currentWaveNumber), currentWaveNumber, ex, ey)
                            waveSpawnedCounts[currentWaveNumber - 1]++
                            enemiesToSpawnInWave = (enemiesToSpawnInWave - 1).coerceAtLeast(0)
                        }
                    } else {
                        spawnEnemyAt(pickEnemyKindForStage(currentWaveNumber), currentWaveNumber, anchorX, anchorY)
                        waveSpawnedCounts[currentWaveNumber - 1]++
                        enemiesToSpawnInWave = (enemiesToSpawnInWave - 1).coerceAtLeast(0)
                    }
                }
                spawnTimer = spawnIntervalForWave(currentWaveNumber)
            }
        }

        // Prevent permanent stage deadlock ONLY if geometry makes off-screen placement impossible anywhere on the map
        if (enforceOffscreen && stage1PendingSpawns.isNotEmpty() && enemies.isEmpty()) {
            val anyPlaceableLater = stage1PendingSpawns.any { isStage1OffscreenGeometricallyPossible(it.kind) }
            if (!anyPlaceableLater) {
                stage1PendingDeadlockTimer += dt
                if (stage1PendingDeadlockTimer >= 0.75f) {
                    val resolveIter = stage1PendingSpawns.iterator()
                    while (resolveIter.hasNext()) {
                        val pending = resolveIter.next()
                        if (!isStage1OffscreenGeometricallyPossible(pending.kind)) {
                            // Never spawn visibly inside the viewport; retire geometrically impossible queue entry
                            // while preserving clean wave/stage progression.
                            waveSpawnedCounts[(pending.waveTier - 1).coerceIn(0, 3)]++
                            resolveIter.remove()
                        }
                    }
                    stage1PendingDeadlockTimer = 0f
                }
            } else {
                stage1PendingDeadlockTimer = 0f
            }
        } else {
            stage1PendingDeadlockTimer = 0f
        }

        // Clear stage immediately once all 4 waves (and boss if present) have entered and been defeated
        if (currentStageVisualConfig.autoCompleteWhenCleared &&
            currentWaveNumber == 4 &&
            !bossPendingInCurrentWave &&
            enemiesToSpawnInWave <= 0 &&
            stage1PendingSpawns.isEmpty() &&
            enemies.isEmpty()
        ) {
            when (currentStage.missionType) {
                MissionType.PRIORITY_TARGET -> {
                    if (hvtKills >= hvtTargetCount) {
                        completeCurrentStage()
                    }
                }
                MissionType.SANDBOX -> Unit
                else -> {
                    completeCurrentStage()
                }
            }
        }
    }

    private fun enqueueOrSpawnStage1Unit(
        kind: EnemyKind,
        waveTier: Int,
        hpMultiplier: Float = 1f,
        initialFireTimerOverride: Float? = null,
        marksVanguardTank: Boolean = false,
        marksVanguardMortar: Boolean = false
    ) {
        val pos = tryFindValidStage1OffscreenSpawn(kind)
        if (pos != null && spawnEnemyAt(kind, waveTier, pos.first, pos.second, hpMultiplier, initialFireTimerOverride)) {
            waveSpawnedCounts[(waveTier - 1).coerceIn(0, 3)]++
        } else {
            stage1PendingSpawns += PendingStage1Spawn(
                kind = kind,
                waveTier = waveTier,
                hpMultiplier = hpMultiplier,
                initialFireTimerOverride = initialFireTimerOverride,
                marksVanguardTank = marksVanguardTank,
                marksVanguardMortar = marksVanguardMortar
            )
        }
    }

    private fun flushPendingStage1Spawns(maxActive: Int) {
        if (stage1PendingSpawns.isEmpty() || enemies.size >= maxActive) return
        val iter = stage1PendingSpawns.iterator()
        while (iter.hasNext() && enemies.size < maxActive) {
            val pending = iter.next()
            val pos = tryFindValidStage1OffscreenSpawn(pending.kind) ?: continue
            if (spawnEnemyAt(
                    kind = pending.kind,
                    waveTier = pending.waveTier,
                    x = pos.first,
                    y = pos.second,
                    hpMultiplier = pending.hpMultiplier,
                    initialFireTimerOverride = pending.initialFireTimerOverride
                )
            ) {
                waveSpawnedCounts[(pending.waveTier - 1).coerceIn(0, 3)]++
                iter.remove()
                stage1PendingDeadlockTimer = 0f
            }
        }
    }

    /**
     * Full rendered visual radius in world units for each [EnemyKind] in Stage 1
     * (including hull/treads, weapon barrel/halo, ground shadow, and overhead HP bar).
     */
    fun stage1VisualFootprintRadius(kind: EnemyKind): Float = when (kind) {
        EnemyKind.BOSS_L1 -> 92f
        EnemyKind.BOSS_L2 -> 108f
        EnemyKind.BOSS_L3 -> 128f
        EnemyKind.HEAVY, EnemyKind.ROCKETEER, EnemyKind.SNIPER, EnemyKind.SHIELD_CAPTAIN, EnemyKind.NOVA -> 72f
        EnemyKind.MORTAR, EnemyKind.PYRO, EnemyKind.RIFLEMAN,
        EnemyKind.PULSE, EnemyKind.GLYPH, EnemyKind.MIST, EnemyKind.SPLIT -> 58f
        EnemyKind.FLANKER, EnemyKind.BOMBER, EnemyKind.DRONE,
        EnemyKind.ORB, EnemyKind.SPARK, EnemyKind.BOUNCE, EnemyKind.ARC, EnemyKind.WISP -> 52f
    }

    private fun stage1EdgePadding(kind: EnemyKind): Float = max(70f, kind.radius + 16f)

    private fun computeStage1ExclusionBounds(extraMargin: Float): FloatArray {
        val effScale = worldScale.coerceAtLeast(0.1f)
        val halfW = (viewportWidth * 0.5f) / effScale
        val halfH = (viewportHeight * 0.5f) / effScale

        val effCamX = cameraX + shakeOffsetX
        val effCamY = cameraY + shakeOffsetY

        // Account for camera follow look-ahead target clamped to world bounds
        val lookDist = if (lockedEnemyId != null) 88f else 34f
        val targetCamX = clampCamAxis(player.x + cos(player.aimAngle) * lookDist, halfW, worldWidth)
        val targetCamY = clampCamAxis(player.y + sin(player.aimAngle) * lookDist, halfH, worldHeight)

        // Include brief player velocity camera follow lead
        val leadCamX = clampCamAxis(cameraX + (player.vx * 0.14f).coerceIn(-44f, 44f), halfW, worldWidth)
        val leadCamY = clampCamAxis(cameraY + (player.vy * 0.14f).coerceIn(-44f, 44f), halfH, worldHeight)

        val minCamX = minOf(cameraX, effCamX, targetCamX, leadCamX)
        val maxCamX = maxOf(cameraX, effCamX, targetCamX, leadCamX)
        val minCamY = minOf(cameraY, effCamY, targetCamY, leadCamY)
        val maxCamY = maxOf(cameraY, effCamY, targetCamY, leadCamY)

        return floatArrayOf(
            minCamX - halfW - extraMargin,
            minCamY - halfH - extraMargin,
            maxCamX + halfW + extraMargin,
            maxCamY + halfH + extraMargin
        )
    }

    private fun clampCamAxis(camCoord: Float, halfExtent: Float, worldExtent: Float): Float =
        if (halfExtent * 2f >= worldExtent) worldExtent * 0.5f else camCoord.coerceIn(halfExtent, worldExtent - halfExtent)

    /**
     * Authoritative visibility check matching [BattlefieldCanvas] camera transform, zoom,
     * viewport dimensions, camera follow offset, active shake + shake intensity, full enemy visual
     * footprint radius, and [safetyMargin]. Returns true ONLY if the entire enemy visual footprint
     * plus safety margin lies strictly outside the visible viewport.
     */
    fun isPointOffscreenForStage1(
        wx: Float,
        wy: Float,
        kind: EnemyKind,
        safetyMargin: Float = stage1OffscreenSafetyMargin
    ): Boolean {
        val clearance = stage1VisualFootprintRadius(kind) + safetyMargin.coerceAtLeast(0f) + shakeIntensity.coerceAtLeast(0f)
        val excl = computeStage1ExclusionBounds(clearance)
        val exclL = excl[0]
        val exclT = excl[1]
        val exclR = excl[2]
        val exclB = excl[3]
        return wx < exclL || wx > exclR || wy < exclT || wy > exclB
    }

    /**
     * Returns true if at least one point inside the Stage 1 map bounds exists that is
     * strictly off-screen for at least one clamped camera position on this map + zoom.
     */
    fun isStage1OffscreenGeometricallyPossible(
        kind: EnemyKind,
        safetyMargin: Float = stage1OffscreenSafetyMargin
    ): Boolean {
        val effScale = worldScale.coerceAtLeast(0.1f)
        val halfW = (viewportWidth * 0.5f) / effScale
        val halfH = (viewportHeight * 0.5f) / effScale
        val pad = stage1EdgePadding(kind)
        if (pad * 2f >= worldWidth || pad * 2f >= worldHeight) return false
        val clearance = stage1VisualFootprintRadius(kind) + safetyMargin.coerceAtLeast(0f)
        val minCamX = if (halfW * 2f >= worldWidth) worldWidth * 0.5f else halfW
        val maxCamX = if (halfW * 2f >= worldWidth) worldWidth * 0.5f else worldWidth - halfW
        val minCamY = if (halfH * 2f >= worldHeight) worldHeight * 0.5f else halfH
        val maxCamY = if (halfH * 2f >= worldHeight) worldHeight * 0.5f else worldHeight - halfH

        val maxLeftBand = (maxCamX - halfW - clearance) - pad
        val maxRightBand = (worldWidth - pad) - (minCamX + halfW + clearance)
        val maxTopBand = (maxCamY - halfH - clearance) - pad
        val maxBottomBand = (worldHeight - pad) - (minCamY + halfH + clearance)
        return maxLeftBand > 0f || maxRightBand > 0f || maxTopBand > 0f || maxBottomBand > 0f
    }

    private fun isPointInsideVisibleViewport(wx: Float, wy: Float, inset: Float = 0f): Boolean {
        val effScale = worldScale.coerceAtLeast(0.1f)
        val halfW = (viewportWidth * 0.5f) / effScale
        val halfH = (viewportHeight * 0.5f) / effScale
        val camX = cameraX + shakeOffsetX
        val camY = cameraY + shakeOffsetY
        val viewL = camX - halfW + inset
        val viewR = camX + halfW - inset
        val viewT = camY - halfH + inset
        val viewB = camY + halfH - inset
        return wx in viewL..viewR && wy in viewT..viewB
    }

    private fun isEnemyInsideVisibleViewport(e: EnemyEntity, inset: Float = 0f): Boolean =
        isPointInsideVisibleViewport(e.x, e.y, inset)

    private fun isClearOfObstacles(cx: Float, cy: Float, radius: Float, buffer: Float = 4f): Boolean {
        for (i in obstacles.indices) {
            val o = obstacles[i]
            if (o.destructible && o.hp <= 0f) continue
            val nx = cx.coerceIn(o.x, o.x + o.w)
            val ny = cy.coerceIn(o.y, o.y + o.h)
            if (hypot(cx - nx, cy - ny) < radius - buffer) {
                return false
            }
        }
        return true
    }

    private fun validateStage1Candidate(
        rawX: Float,
        rawY: Float,
        kind: EnemyKind,
        requireEnemySpacing: Boolean
    ): Pair<Float, Float>? {
        val pad = stage1EdgePadding(kind)
        if (pad * 2f >= worldWidth || pad * 2f >= worldHeight) return null
        val candidateMargin = stage1OffscreenSafetyMargin + 28f
        var cx = rawX.coerceIn(pad, worldWidth - pad)
        var cy = rawY.coerceIn(pad, worldHeight - pad)
        if (!isPointOffscreenForStage1(cx, cy, kind, candidateMargin)) return null

        if (!kind.flies) {
            resolveCircleObstacles(cx, cy, kind.radius) { nx, ny ->
                cx = nx.coerceIn(pad, worldWidth - pad)
                cy = ny.coerceIn(pad, worldHeight - pad)
            }
            if (!isClearOfObstacles(cx, cy, kind.radius, buffer = 3f)) return null
        }

        // Re-verify offscreen status AFTER obstacle resolution & clamping (critical!)
        if (!isPointOffscreenForStage1(cx, cy, kind, candidateMargin)) return null

        if (requireEnemySpacing) {
            for (i in enemies.indices) {
                val other = enemies[i]
                val minSep = kind.radius + other.kind.radius + 16f
                if (hypot(cx - other.x, cy - other.y) < minSep) return null
            }
        }
        return cx to cy
    }

    private fun tryFindValidStage1OffscreenSpawnNear(
        kind: EnemyKind,
        anchorX: Float?,
        anchorY: Float?,
        spreadIdx: Int,
        groupSize: Int
    ): Pair<Float, Float>? {
        if (anchorX != null && anchorY != null) {
            for (attempt in 0..3) {
                val angle = (spreadIdx.toFloat() / groupSize.coerceAtLeast(1)) * (2f * PI.toFloat()) +
                    rng.nextFloat() * 0.65f + attempt * 0.85f
                val spread = 52f + rng.nextFloat() * 44f
                validateStage1Candidate(
                    anchorX + cos(angle) * spread,
                    anchorY + sin(angle) * spread,
                    kind,
                    requireEnemySpacing = true
                )?.let { return it }
            }
        }
        return tryFindValidStage1OffscreenSpawn(kind)
    }

    /**
     * Searches all 4 viewport edges, offscreen map spawn points, and offscreen map bands
     * for a valid obstacle-free, boundary-safe, strictly off-screen spawn position.
     * Returns `null` if no valid off-screen position currently exists (NEVER falls back to spawning inside view).
     */
    fun tryFindValidStage1OffscreenSpawn(kind: EnemyKind): Pair<Float, Float>? {
        val pad = stage1EdgePadding(kind)
        if (pad * 2f >= worldWidth || pad * 2f >= worldHeight) return null

        val clearance = stage1VisualFootprintRadius(kind) + stage1OffscreenSafetyMargin + shakeIntensity
        val excl = computeStage1ExclusionBounds(clearance)
        val exclL = excl[0]
        val exclT = excl[1]
        val exclR = excl[2]
        val exclB = excl[3]

        val hasLeftBand = exclL > pad
        val hasRightBand = exclR < worldWidth - pad
        val hasTopBand = exclT > pad
        val hasBottomBand = exclB < worldHeight - pad
        if (!hasLeftBand && !hasRightBand && !hasTopBand && !hasBottomBand) {
            return null
        }

        val candidates = ArrayList<Pair<Float, Float>>(64)
        val depths = floatArrayOf(72f, 128f, 190f, 270f)
        val edgeSpanX = (exclR - exclL).coerceAtLeast(240f)
        val edgeSpanY = (exclB - exclT).coerceAtLeast(240f)
        val edgeCenterX = ((exclL + exclR) * 0.5f).coerceIn(pad, worldWidth - pad)
        val edgeCenterY = ((exclT + exclB) * 0.5f).coerceIn(pad, worldHeight - pad)
        val fractions = floatArrayOf(0f, -0.32f, 0.32f, -0.64f, 0.64f)

        // Randomize starting edge (0=L, 1=R, 2=T, 3=B) so all 4 screen edges are used naturally
        val edgeOffset = rng.nextInt(4)
        for (k in 0 until 4) {
            when ((k + edgeOffset) and 3) {
                0 -> if (hasLeftBand) {
                    for (d in depths) {
                        val sx = exclL - d
                        if (sx < pad) continue
                        for (f in fractions) {
                            val jit = (rng.nextFloat() - 0.5f) * 70f
                            candidates += sx to (edgeCenterY + f * edgeSpanY * 0.5f + jit)
                        }
                    }
                    // Safe fallback deeper inside available left band
                    candidates += ((pad + exclL) * 0.5f) to edgeCenterY
                }
                1 -> if (hasRightBand) {
                    for (d in depths) {
                        val sx = exclR + d
                        if (sx > worldWidth - pad) continue
                        for (f in fractions) {
                            val jit = (rng.nextFloat() - 0.5f) * 70f
                            candidates += sx to (edgeCenterY + f * edgeSpanY * 0.5f + jit)
                        }
                    }
                    candidates += ((exclR + worldWidth - pad) * 0.5f) to edgeCenterY
                }
                2 -> if (hasTopBand) {
                    for (d in depths) {
                        val sy = exclT - d
                        if (sy < pad) continue
                        for (f in fractions) {
                            val jit = (rng.nextFloat() - 0.5f) * 70f
                            candidates += (edgeCenterX + f * edgeSpanX * 0.5f + jit) to sy
                        }
                    }
                    candidates += edgeCenterX to ((pad + exclT) * 0.5f)
                }
                else -> if (hasBottomBand) {
                    for (d in depths) {
                        val sy = exclB + d
                        if (sy > worldHeight - pad) continue
                        for (f in fractions) {
                            val jit = (rng.nextFloat() - 0.5f) * 70f
                            candidates += (edgeCenterX + f * edgeSpanX * 0.5f + jit) to sy
                        }
                    }
                    candidates += edgeCenterX to ((exclB + worldHeight - pad) * 0.5f)
                }
            }
        }

        // Also append offscreen map spawn points & perimeter ring points (shuffled) for variety
        val extraPool = ArrayList<Pair<Float, Float>>(spawnPoints.size + 24)
        for ((sx, sy) in spawnPoints) {
            if (isPointOffscreenForStage1(sx, sy, kind)) {
                extraPool += sx to sy
            }
        }
        val ringPad = max(pad + 18f, 95f)
        if (ringPad * 2f < worldWidth && ringPad * 2f < worldHeight) {
            for (i in 0..5) {
                val fx = ringPad + (worldWidth - ringPad * 2f) * (i / 5f)
                if (hasTopBand) extraPool += fx to ringPad
                if (hasBottomBand) extraPool += fx to (worldHeight - ringPad)
            }
            for (i in 1..4) {
                val fy = ringPad + (worldHeight - ringPad * 2f) * (i / 5f)
                if (hasLeftBand) extraPool += ringPad to fy
                if (hasRightBand) extraPool += (worldWidth - ringPad) to fy
            }
        }
        extraPool.shuffle(rng)
        candidates.addAll(extraPool)

        // First pass: strict separation from active enemies + obstacles + full offscreen check
        for (i in candidates.indices) {
            val (cx, cy) = candidates[i]
            validateStage1Candidate(cx, cy, kind, requireEnemySpacing = true)?.let { return it }
        }
        // Second pass: relax inter-enemy separation if many enemies are queued on a narrow band
        for (i in candidates.indices) {
            val (cx, cy) = candidates[i]
            validateStage1Candidate(cx, cy, kind, requireEnemySpacing = false)?.let { return it }
        }

        // Deterministic grid sweep across only the valid offscreen bands as a final thorough check
        val step = 110f
        if (hasLeftBand) {
            var x = exclL - 8f
            while (x >= pad) {
                var y = pad
                while (y <= worldHeight - pad) {
                    validateStage1Candidate(x, y, kind, requireEnemySpacing = false)?.let { return it }
                    y += step
                }
                x -= step
            }
        }
        if (hasRightBand) {
            var x = exclR + 8f
            while (x <= worldWidth - pad) {
                var y = pad
                while (y <= worldHeight - pad) {
                    validateStage1Candidate(x, y, kind, requireEnemySpacing = false)?.let { return it }
                    y += step
                }
                x += step
            }
        }
        if (hasTopBand) {
            var y = exclT - 8f
            while (y >= pad) {
                var x = pad
                while (x <= worldWidth - pad) {
                    validateStage1Candidate(x, y, kind, requireEnemySpacing = false)?.let { return it }
                    x += step
                }
                y -= step
            }
        }
        if (hasBottomBand) {
            var y = exclB + 8f
            while (y <= worldHeight - pad) {
                var x = pad
                while (x <= worldWidth - pad) {
                    validateStage1Candidate(x, y, kind, requireEnemySpacing = false)?.let { return it }
                    x += step
                }
                y += step
            }
        }

        return null
    }

    private fun pickRandomEntryPoint(): Pair<Float, Float> {
        // Filter out spawn locations too close to the player, then pick randomly
        val farPoints = spawnPoints.filter { (sx, sy) ->
            hypot(sx - player.x, sy - player.y) > 460f
        }
        val pool = if (farPoints.isNotEmpty()) farPoints else spawnPoints
        val (sx, sy) = pool[rng.nextInt(pool.size)]
        val jitterX = (rng.nextFloat() - 0.5f) * 140f
        val jitterY = (rng.nextFloat() - 0.5f) * 140f
        return (sx + jitterX).coerceIn(75f, worldWidth - 75f) to
            (sy + jitterY).coerceIn(75f, worldHeight - 75f)
    }

    internal fun overrideWorldBoundsForTesting(width: Float, height: Float) {
        worldWidth = width.coerceAtLeast(320f)
        worldHeight = height.coerceAtLeast(320f)
        obstacles.removeAll { o -> o.x + o.w > worldWidth - 40f || o.y + o.h > worldHeight - 40f }
        spawnPoints = spawnPoints.map { (sx, sy) ->
            sx.coerceIn(70f, worldWidth - 70f) to sy.coerceIn(70f, worldHeight - 70f)
        }
        player.x = player.x.coerceIn(player.radius + 14f, worldWidth - player.radius - 14f)
        player.y = player.y.coerceIn(player.radius + 14f, worldHeight - player.radius - 14f)
        cameraX = player.x
        cameraY = player.y
        clampCameraToWorldBounds()
    }

    private fun completeCurrentStage() {
        if (isStageClear || isPlayerCelebrating || isPlayerDying || isGameOver) return
        // Begin battlefield victory celebration animation before presenting the victory screen
        isPlayerCelebrating = true
        victorySequenceTimer = 0f
        victoryBurstIndex = 0
        moveInputX = 0f
        moveInputY = 0f
        aimInputX = 0f
        aimInputY = 0f
        isFiringInput = false
        player.vx = 0f
        player.vy = 0f
        player.burstRemaining = 0
        player.muzzleFlashTimer = 0f
        player.reloadTimer = 0f
        player.collectAnimTimer = 0.64f
        player.collectAnimKind = 4
        lockedEnemyId = null
        // Clear hazards so victory stays completely safe
        bullets.removeAll { !it.fromPlayer }
        mortars.clear()
        sciFiEffects.clear()
        mistSlowTimer = 0f
        spawnFlares.clear()
        for (e in enemies) {
            spawnVictoryBurst(e.x, e.y, isCenter = false)
        }
        enemies.clear()
        explosionLightFlash = 0.65f
        addShake(7.0f)

        // Precompute rewards immediately so HudSnapshot reflects accurate totals
        score += (currentStage.rewardScore * difficulty.scoreMultiplier).toInt()
        val replayCreditMult = if (isFirstClearRun) 1f else ProgressionSystem.REPLAY_CREDIT_MULTIPLIER
        val payout = (ArmoryState.stageClearCreditReward(currentStage, difficulty) * replayCreditMult).toInt()
        val xpPayout = ProgressionSystem.stageClearXpReward(currentStage, difficulty, isFirstClearRun)
        val gemPayout = ProgressionSystem.stageClearGemReward(currentStage, difficulty, isFirstClearRun)
        earnedCredits += payout
        pendingCreditDelta += payout
        earnedXp += xpPayout
        pendingXpDelta += xpPayout
        earnedGems += gemPayout
        pendingGemDelta += gemPayout
        runLevelsGained = (ProgressionSystem.stateFromLifetimeXp(
            armoryState.totalLifetimeXp + earnedXp.toLong()
        ).level - startRunLevel).coerceAtLeast(0)
        grantRandomCommonGear(
            count = if (currentStage.isBossStage || rng.nextFloat() < 0.35f) 2 else 1,
            floatX = player.x,
            floatY = player.y - 48f
        )
        if (score > bestScore) {
            bestScore = score
            isNewBest = true
        }
        val hpRatio = player.hp / player.maxHp
        val acc = if (shotsFired > 0) shotsHit.toFloat() / shotsFired else 1f
        earnedStars = when {
            hpRatio >= 0.72f || (hpRatio >= 0.50f && acc >= 0.62f) -> 3
            hpRatio >= 0.40f -> 2
            else -> 1
        }
        emitSound(GameSoundEvent.WAVE_START)
    }

    private fun finalizeStageClear() {
        isStageClear = true
    }

    private fun spawnVictoryBurst(x: Float, y: Float, isCenter: Boolean) {
        val maxCap = adaptiveProfile.effectiveMaxParticles.coerceAtLeast(36)
        val available = (maxCap - particles.size).coerceAtLeast(0)
        val targetCount = graphicsPreset.scaledCount(if (isCenter) 34 else 18).coerceAtMost(available.coerceAtLeast(if (isCenter) 14 else 8))
        repeat(targetCount) { i ->
            if (particles.size >= maxCap + 24) return@repeat
            val a = rng.nextFloat() * (2f * PI.toFloat())
            val isConfetti = i % 3 == 0
            val isSparkle = i % 3 == 1
            val spd = when {
                isConfetti -> (if (isCenter) 80f else 55f) + rng.nextFloat() * 175f
                isSparkle -> (if (isCenter) 115f else 85f) + rng.nextFloat() * 215f
                else -> (if (isCenter) 95f else 70f) + rng.nextFloat() * 195f
            }
            val kind = when {
                isConfetti -> 7 // celebratory confetti streamer
                isSparkle -> 8 // celebratory diamond sparkle
                i % 6 == 2 -> 6 // glowing golden ember
                else -> 5 // emerald celebratory burst
            }
            particles += Particle(
                x = x + (rng.nextFloat() - 0.5f) * 14f,
                y = y + (rng.nextFloat() - 0.5f) * 14f,
                vx = cos(a) * spd,
                vy = sin(a) * spd,
                life = if (isConfetti) 1.05f + rng.nextFloat() * 0.65f else 0.72f + rng.nextFloat() * 0.55f,
                maxLife = 1.70f,
                size = when {
                    isConfetti -> (if (isCenter) 7.5f else 6.0f) + rng.nextFloat() * 4.5f
                    isSparkle -> (if (isCenter) 6.5f else 5.0f) + rng.nextFloat() * 4.0f
                    else -> (if (isCenter) 6.0f else 4.8f) + rng.nextFloat() * 4.2f
                },
                kind = kind,
                rotation = rng.nextFloat() * 360f,
                spin = (rng.nextFloat() - 0.5f) * 520f,
                colorVariant = i % 4
            )
        }
        explosions += ExplosionEffect(
            x = x,
            y = y,
            maxRadius = if (isCenter) 142f else 90f,
            duration = 0.62f,
            isHeavy = false
        )
        explosionLightFlash = max(explosionLightFlash, if (isCenter) 0.42f else 0.22f)
        emitSound(GameSoundEvent.PICKUP)
    }

    private fun grantRandomCommonGear(count: Int, floatX: Float, floatY: Float) {
        val slots = GearSlot.entries
        val favoredSet = ProgressionSystem.favoredSetForChapter(currentStage.chapterIndex)
        val allSets = GearSetId.entries
        repeat(count.coerceAtLeast(0)) { idx ->
            val slot = slots[rng.nextInt(slots.size)]
            val setId = if (rng.nextFloat() < 0.70f) favoredSet else allSets[rng.nextInt(allSets.size)]
            val key = GearCatalog.itemKey(slot, GearRarity.COMMON)
            val instance = GearItemInstance(
                id = GearCatalog.newInstanceId("drp"),
                slot = slot,
                rarity = GearRarity.COMMON,
                level = 1,
                setId = setId
            )
            pendingGearDrops[key] = (pendingGearDrops[key] ?: 0) + 1
            earnedGearDrops[key] = (earnedGearDrops[key] ?: 0) + 1
            pendingGearInstances += instance
            addFloatingText(
                x = floatX,
                y = floatY - idx * 18f,
                text = "+1 ${setId.shortTag} ${slot.displayName}",
                colorType = 3
            )
        }
        if (count > 0) {
            player.collectAnimTimer = 0.64f
            player.collectAnimKind = 4
            grantRandomSupplyDrop(floatX = floatX, floatY = floatY - 12f)
        }
    }

    private fun grantRandomSupplyDrop(floatX: Float, floatY: Float, bossTier: Int = 0) {
        val pool = if (bossTier > 0) {
            listOf(
                InventorySupplyDef.BOSS_EMBLEM,
                InventorySupplyDef.COMMANDER_SIGIL,
                InventorySupplyDef.REACTIVE_FIBER,
                InventorySupplyDef.PLASMA_CORE,
                InventorySupplyDef.TACTICAL_CHIP
            )
        } else {
            listOf(
                InventorySupplyDef.TACTICAL_ALLOY,
                InventorySupplyDef.REACTIVE_FIBER,
                InventorySupplyDef.SALVAGE_SCRAP,
                InventorySupplyDef.PRECISION_CELL,
                InventorySupplyDef.SECTOR_DOG_TAG,
                InventorySupplyDef.VANGUARD_MEDALLION
            )
        }
        val def = pool[rng.nextInt(pool.size)]
        val entry = InventoryCatalog.createSupplyItem(def = def)
        pendingSupplyDrops += entry
        addFloatingText(
            x = floatX,
            y = floatY - 18f,
            text = "+1 ${def.displayName}",
            colorType = 3
        )
    }

    private fun pickEnemyKindForStage(waveNum: Int): EnemyKind =
        DifficultyProgression.pickEnemyKind(currentStage, waveNum, rng)

    private fun spawnEnemyAt(
        kind: EnemyKind,
        waveTier: Int,
        x: Float,
        y: Float,
        hpMultiplier: Float = 1f,
        initialFireTimerOverride: Float? = null
    ): Boolean {
        val tier = waveTier.coerceIn(1, 4)
        val bossHpMult = if (kind.isBoss) DifficultyProgression.bossHpMultiplier(currentStage) else 1f
        val bossCdMult = if (kind.isBoss) DifficultyProgression.bossCooldownMultiplier(currentStage) else 1f
        val isHvt = !kind.isBoss && pendingHvtsInWave > 0 &&
            (enemiesToSpawnInWave <= pendingHvtsInWave || rng.nextFloat() < 0.45f)
        val enforceOffscreen = currentStageVisualConfig.enforceOffscreenEnemySpawns
        val pad = if (enforceOffscreen) stage1EdgePadding(kind) else 70f
        var sx = x.coerceIn(pad, worldWidth - pad)
        var sy = y.coerceIn(pad, worldHeight - pad)
        if (!kind.flies) {
            resolveCircleObstacles(sx, sy, kind.radius) { nx, ny ->
                sx = nx.coerceIn(pad, worldWidth - pad)
                sy = ny.coerceIn(pad, worldHeight - pad)
            }
        }
        // Final off-screen + obstacle + boundary verification immediately before inserting into active world
        if (enforceOffscreen) {
            if ((!kind.flies && !isClearOfObstacles(sx, sy, kind.radius, buffer = 3f)) ||
                !isPointOffscreenForStage1(sx, sy, kind)
            ) {
                return false
            }
        }
        if (isHvt) {
            pendingHvtsInWave--
        }
        val hvtHpMult = if (isHvt) 1.25f else 1f
        val maxHp = (kind.baseHp * currentStage.enemyHpScale * difficulty.enemyHpScale * waveHpScale(tier) * bossHpMult * hvtHpMult * hpMultiplier).coerceAtLeast(1f)
        val initToPlayer = atan2(player.y - sy, player.x - sx)
        enemies += EnemyEntity(
            id = nextEnemyId++,
            kind = kind,
            x = sx,
            y = sy,
            bodyAngle = initToPlayer,
            aimAngle = initToPlayer,
            hp = maxHp,
            maxHp = maxHp,
            fireTimer = initialFireTimerOverride
                ?: ((0.65f + rng.nextFloat() * kind.fireCooldown * 0.65f) * waveCooldownScale(tier) * bossCdMult),
            strafeSign = if (rng.nextBoolean()) 1f else -1f,
            strafeTimer = 1.2f + rng.nextFloat() * 1.8f,
            waveTier = tier,
            specialTimer = rng.nextFloat() * 6.28f,
            isPriorityTarget = isHvt
        )
        return true
    }

    private fun updatePlayer(dt: Float) {
        player.fireTimer = max(0f, player.fireTimer - dt)
        player.muzzleFlashTimer = max(0f, player.muzzleFlashTimer - dt)
        player.dashCooldown = max(0f, player.dashCooldown - dt)
        player.recoilOffset = max(0f, player.recoilOffset - dt * 28f)
        player.hitFlash = max(0f, player.hitFlash - dt * 5f)
        player.invulnTimer = max(0f, player.invulnTimer - dt)
        player.timeSinceLastHit += dt
        player.idlePhase += dt
        player.shootAnimTimer = max(0f, player.shootAnimTimer - dt)
        player.collectAnimTimer = max(0f, player.collectAnimTimer - dt)
        player.hurtAnimTimer = max(0f, player.hurtAnimTimer - dt)
        if (player.overchargeTimer > 0f) {
            player.overchargeTimer = max(0f, player.overchargeTimer - dt)
        }
        if (player.rapidHitTimer > 0f) {
            player.rapidHitTimer -= dt
            if (player.rapidHitTimer <= 0f) {
                player.rapidHitTimer = 0f
                player.rapidHitStacks = 0
            }
        }
        // Passive health regen from Med-Stim Injector upgrade
        val hpRegen = armoryState.hpRegenPerSec()
        if (hpRegen > 0f && player.hp < player.maxHp) {
            player.hp = min(player.maxHp, player.hp + hpRegen * dt)
        }
        // Passive armor regen from Shield Capacitor upgrade after 4s out of combat
        val shRegen = armoryState.shieldRegenPerSec()
        if (shRegen > 0f && player.timeSinceLastHit >= 4f && player.shield < player.maxShield) {
            player.shield = min(player.maxShield, player.shield + shRegen * dt)
        }

        // Movement & dash
        if (player.dashTimer > 0f) {
            player.dashTimer -= dt
            val dashSpeed = 760f
            player.vx = player.dashDirX * dashSpeed
            player.vy = player.dashDirY * dashSpeed
            if (rng.nextFloat() < 0.6f) {
                particles += Particle(
                    x = player.x,
                    y = player.y,
                    vx = (rng.nextFloat() - 0.5f) * 35f,
                    vy = (rng.nextFloat() - 0.5f) * 35f,
                    life = 0.22f,
                    maxLife = 0.22f,
                    size = 9f,
                    kind = 1
                )
            }
        } else {
            val speedBoost = if (player.overchargeTimer > 0f) 1.22f else 1f
            val weaponMobility = when (player.weapon) {
                WeaponType.MP5, WeaponType.UZI, WeaponType.P90 -> 318f
                WeaponType.PISTOL -> 312f
                WeaponType.MINIGUN -> 266f
                else -> 290f
            }
            if (mistSlowTimer > 0f) mistSlowTimer = max(0f, mistSlowTimer - dt)
            val mistSlowMult = if (mistSlowTimer > 0f) 0.78f else 1f
            val maxSpeed = weaponMobility * speedBoost * armoryState.moveSpeedMultiplier() * mistSlowMult
            val mag = hypot(moveInputX, moveInputY)
            val normX = if (mag > 1f) moveInputX / mag else moveInputX
            val normY = if (mag > 1f) moveInputY / mag else moveInputY
            val targetVx = normX * maxSpeed
            val targetVy = normY * maxSpeed
            val accel = 1f - kotlin.math.exp(-16f * dt)
            player.vx += (targetVx - player.vx) * accel
            player.vy += (targetVy - player.vy) * accel
        }

        player.x += player.vx * dt
        player.y += player.vy * dt
        resolveCircleObstacles(player.x, player.y, player.radius) { nx, ny ->
            player.x = nx
            player.y = ny
        }
        player.x = player.x.coerceIn(player.radius + 16f, worldWidth - player.radius - 16f)
        player.y = player.y.coerceIn(player.radius + 16f, worldHeight - player.radius - 16f)

        val moveSpeed = hypot(player.vx, player.vy)
        val targetBlend = if (moveSpeed > 22f) (moveSpeed / 215f).coerceIn(0f, 1f) else 0f
        val blendStep = 1f - kotlin.math.exp(-10.5f * dt)
        player.moveBlend += (targetBlend - player.moveBlend) * blendStep
        if (moveSpeed > 25f) {
            player.walkPhase += dt * (moveSpeed / 30f)
        }
        if (moveSpeed > 35f) {
            val moveAngle = atan2(player.vy, player.vx)
            player.bodyAngle = lerpAngle(player.bodyAngle, moveAngle, (dt * 14f).coerceAtMost(1f))
        } else {
            player.bodyAngle = lerpAngle(player.bodyAngle, player.aimAngle, (dt * 6f).coerceAtMost(1f))
        }

        // Auto-aim strictly limited to enemies inside the current weapon's upgraded firing range
        val maxRange = armoryState.effectiveRange(player.weapon)
        var nearest: EnemyEntity? = null
        var bestDist = Float.MAX_VALUE
        for (e in enemies) {
            val d = hypot(e.x - player.x, e.y - player.y)
            if (d <= maxRange && d < bestDist) {
                bestDist = d
                nearest = e
            }
        }

        if (nearest != null) {
            lockedEnemyId = nearest.id
            lockedEnemyX = nearest.x
            lockedEnemyY = nearest.y
            lockedEnemyDistance = bestDist
            val targetAngle = atan2(nearest.y - player.y, nearest.x - player.x)
            player.aimAngle = lerpAngle(player.aimAngle, targetAngle, (dt * 18f).coerceAtMost(1f))
        } else {
            lockedEnemyId = null
            lockedEnemyDistance = 9999f
            if (moveSpeed > 50f) {
                val targetAngle = atan2(player.vy, player.vx)
                player.aimAngle = lerpAngle(player.aimAngle, targetAngle, (dt * 10f).coerceAtMost(1f))
            }
        }

        // Session-only Sandbox Lab discovery check (any order, zero save mutations)
        sandboxExploration?.let { exp ->
            val found = exp.update(player.x, player.y, dt)
            if (found.isNotEmpty()) {
                emitSound(GameSoundEvent.PICKUP)
            }
        }

        // Stage 1 only: fog-of-war reveal, boot dust/footprints & Recon Beacon discovery rewards
        stage1Exploration?.let { exploration ->
            val bootSurface = resolveStage1BootSurface(player.x, player.y)
            val events = exploration.update(
                playerX = player.x,
                playerY = player.y,
                dt = dt,
                moveSpeed = moveSpeed,
                bodyAngle = player.bodyAngle,
                walkPhase = player.walkPhase,
                visualScaleMultiplier = stage1PlayerVisualScaleMultiplier,
                surface = bootSurface,
                isDashing = player.dashTimer > 0f
            )
            for (ev in events) {
                seededStage1DiscoveredSectors = exploration.persistedDiscoveredIds.toSet()
                val scoreBonus = if (ev.isFirstEver) 250 else 100
                score += scoreBonus
                pickups += Pickup(
                    id = nextPickupId++,
                    x = (ev.sector.x + 58f).coerceIn(80f, worldWidth - 80f),
                    y = (ev.sector.y + 34f).coerceIn(80f, worldHeight - 80f),
                    kind = ev.sector.spec.pickupKind
                )
                if (ev.isFirstEver) {
                    earnedCredits += ev.sector.spec.rewardCredits
                    pendingCreditDelta += ev.sector.spec.rewardCredits
                    earnedXp += ev.sector.spec.rewardXp
                    pendingXpDelta += ev.sector.spec.rewardXp
                }
                if (ev.allSectorsFoundBonus) {
                    val bonusCr = 50
                    val bonusXp = 60
                    earnedCredits += bonusCr
                    pendingCreditDelta += bonusCr
                    earnedXp += bonusXp
                    pendingXpDelta += bonusXp
                    grantRandomCommonGear(count = 1, floatX = player.x, floatY = player.y - 54f)
                }
                runLevelsGained = (ProgressionSystem.stateFromLifetimeXp(
                    armoryState.totalLifetimeXp + earnedXp.toLong()
                ).level - startRunLevel).coerceAtLeast(0)
                addFloatingText(
                    x = player.x,
                    y = player.y - 42f,
                    text = if (ev.isFirstEver) "RECON +${ev.sector.spec.rewardCredits}CR +${ev.sector.spec.rewardXp}XP" else "${ev.sector.spec.name} +$scoreBonus",
                    colorType = 3
                )
                emitSound(GameSoundEvent.PICKUP)
            }
        }

        // Automatic reloading
        if (player.reloadTimer > 0f) {
            player.reloadTimer -= dt
            if (player.reloadTimer <= 0f) {
                player.reloadTimer = 0f
                player.setCurrentAmmo(armoryState.effectiveMagSize(player.weapon))
            }
            return
        }

        // Continue active FAMAS 3-round hyperburst rounds cleanly
        if (player.burstRemaining > 0 && player.dashTimer <= 0f) {
            player.burstTimer -= dt
            if (player.burstTimer <= 0f) {
                if (player.currentAmmo() > 0) {
                    player.burstRemaining--
                    player.burstTimer = 0.055f
                    fireSingleRound(startNewBurst = false)
                } else {
                    player.burstRemaining = 0
                }
            }
        }

        // Firing control: AUTO fires when locked inside weapon range; MANUAL fires whenever Fire button is held
        val hasTargetInRange = nearest != null && bestDist <= maxRange
        val shouldFire = when (shootingMode) {
            ShootingControlMode.AUTO -> hasTargetInRange
            ShootingControlMode.MANUAL -> isFiringInput
        }
        if (shouldFire && player.fireTimer <= 0f && player.dashTimer <= 0f && player.burstRemaining == 0) {
            if (player.currentAmmo() > 0) {
                fireSingleRound(startNewBurst = true)
            } else {
                player.reloadTimer = armoryState.effectiveReloadTime(player.weapon)
                emitSound(GameSoundEvent.RELOAD)
            }
        }
    }

    private fun fireSingleRound(startNewBurst: Boolean) {
        val w = player.weapon
        val overcharged = player.overchargeTimer > 0f
        val effDmg = armoryState.effectiveDamage(w) * (if (overcharged) 1.35f else 1f)
        val baseInterval = armoryState.effectiveFireInterval(w)
        // Uzi Bullet Storm ramps fire rate up to +25% on sustained hits
        val stormFactor = if (w == WeaponType.UZI) 1f - player.rapidHitStacks * 0.05f else 1f
        val effInterval = (baseInterval * stormFactor).coerceAtLeast(0.032f)
        val effRange = armoryState.effectiveRange(w)

        player.setCurrentAmmo(player.currentAmmo() - 1)
        player.shotCounter++
        if (startNewBurst && w == WeaponType.FAMAS && player.currentAmmo() > 0) {
            player.burstRemaining = min(2, player.currentAmmo())
            player.burstTimer = 0.055f
        }
        player.fireTimer = if (overcharged) effInterval * 0.68f else effInterval
        player.muzzleFlashTimer = if (w == WeaponType.RPG7) 0.14f else 0.065f
        player.recoilOffset = min(9f, w.recoilShake * 1.1f)
        player.shootAnimTimer = min(0.28f, 0.16f + w.recoilShake * 0.015f)
        addShake(if (currentStageVisualConfig.useRestrainedActionFeedback) w.recoilShake * 0.14f else w.recoilShake * 0.72f)

        val dirX = cos(player.aimAngle)
        val dirY = sin(player.aimAngle)
        val muzzleX = player.x + dirX * 32f - dirY * 6f
        val muzzleY = player.y + dirY * 32f + dirX * 6f

        val bulletColorType = when {
            w == WeaponType.RPG7 -> 10
            w == WeaponType.SPAS_12 -> 9
            w == WeaponType.BARRETT_M82 -> 4
            w == WeaponType.M14 || w == WeaponType.P90 || overcharged -> 3
            else -> 0
        }
        val bulletRadius = when (w) {
            WeaponType.RPG7 -> 6.8f
            WeaponType.BARRETT_M82 -> 5.6f
            WeaponType.REVOLVER, WeaponType.M14 -> 4.6f
            WeaponType.REMINGTON_870, WeaponType.SPAS_12 -> 4.2f
            WeaponType.M249, WeaponType.MINIGUN -> 4.0f
            else -> 3.8f
        }

        // MP5 Burst Stabilizer: every 3rd shot is pinpoint with +10% velocity
        val isMp5Pinpoint = w == WeaponType.MP5 && (player.shotCounter % 3 == 0)
        val spreadRad = if (isMp5Pinpoint) 0f else armoryState.effectiveSpreadRad(w)
        val speedBonus = if (isMp5Pinpoint) 1.10f else 1f
        val effBulletSpeed = armoryState.effectiveBulletSpeed(w)

        val pierce = when (w) {
            WeaponType.BARRETT_M82 -> 4
            WeaponType.REVOLVER, WeaponType.MINIGUN -> 1
            else -> 0
        }
        val explosiveRadius = if (w == WeaponType.RPG7) 120f else 0f
        val armorBonus = when (w) {
            WeaponType.P90 -> 1.40f
            WeaponType.REVOLVER -> 1.30f
            else -> 1f
        }
        val critChance = armoryState.effectiveCritChance(w)
        val critMult = armoryState.effectiveCritMultiplier(w)

        repeat(w.pellets) {
            val spread = (rng.nextFloat() - 0.5f) * spreadRad
            val shotAngle = player.aimAngle + spread
            val speed = effBulletSpeed * speedBonus * (0.94f + rng.nextFloat() * 0.12f)
            bullets += Bullet(
                x = muzzleX,
                y = muzzleY,
                prevX = muzzleX,
                prevY = muzzleY,
                vx = cos(shotAngle) * speed,
                vy = sin(shotAngle) * speed,
                damage = effDmg,
                fromPlayer = true,
                life = (effRange / speed) + 0.15f,
                colorType = bulletColorType,
                radius = bulletRadius,
                pierceRemaining = pierce,
                explosiveRadius = explosiveRadius,
                armorBonusMult = armorBonus,
                shieldBypass = (w == WeaponType.P90 || w == WeaponType.BARRETT_M82),
                burnDps = if (w == WeaponType.SPAS_12) 10f else 0f,
                slowDuration = if (w == WeaponType.M249) 1.8f else 0f,
                stunDuration = if (w == WeaponType.AK47) 0.28f else 0f,
                knockbackMult = when (w) {
                    WeaponType.REMINGTON_870 -> 4.5f
                    WeaponType.MINIGUN -> 1.5f
                    else -> 1f
                },
                critChance = critChance,
                critMultiplier = critMult,
                triggerMicroShockwave = (w == WeaponType.BARRETT_M82),
                grantsStormStack = (w == WeaponType.UZI),
                originX = player.x,
                originY = player.y,
                maxRange = effRange
            )
            shotsFired++
        }

        // Shell casing ejection (skip RPG-7 & disabled when effectiveMaxShellCasings == 0)
        if (w != WeaponType.RPG7 && adaptiveProfile.effectiveMaxShellCasings > 0) {
            val rightX = -dirY
            val rightY = dirX
            val ejectSpeed = 85f + rng.nextFloat() * 65f
            shellCasings += ShellCasing(
                x = player.x + rightX * 10f + dirX * 10f,
                y = player.y + rightY * 10f + dirY * 10f,
                vx = rightX * ejectSpeed + (rng.nextFloat() - 0.5f) * 35f,
                vy = rightY * ejectSpeed + (rng.nextFloat() - 0.5f) * 35f,
                angle = rng.nextFloat() * 6.28f,
                spin = (rng.nextFloat() - 0.5f) * 18f,
                life = 4.5f,
                isShotgun = w.isShotgun
            )
            while (shellCasings.size > adaptiveProfile.effectiveMaxShellCasings) shellCasings.removeAt(0)
        }

        emitSound(
            when (w) {
                WeaponType.REMINGTON_870, WeaponType.SPAS_12, WeaponType.BARRETT_M82, WeaponType.RPG7, WeaponType.REVOLVER ->
                    GameSoundEvent.SHOTGUN_SHOT
                WeaponType.MP5, WeaponType.UZI, WeaponType.P90, WeaponType.MINIGUN ->
                    GameSoundEvent.SMG_SHOT
                else -> GameSoundEvent.RIFLE_SHOT
            }
        )

        if (player.currentAmmo() <= 0) {
            player.burstRemaining = 0
            player.reloadTimer = armoryState.effectiveReloadTime(w)
            emitSound(GameSoundEvent.RELOAD)
        }
    }

    private fun updateEnemies(dt: Float) {
        // First apply Dragon's Breath burn DoT and decrement slow/stun status timers safely in reverse
        for (i in enemies.size - 1 downTo 0) {
            if (i !in enemies.indices) continue
            val e = enemies[i]
            if (e.slowTimer > 0f) e.slowTimer = max(0f, e.slowTimer - dt)
            if (e.stunTimer > 0f) e.stunTimer = max(0f, e.stunTimer - dt)
            if (e.burnTimer > 0f) {
                e.burnTimer = max(0f, e.burnTimer - dt)
                if (particles.size < 280 && rng.nextFloat() < 0.35f) {
                    particles += Particle(
                        x = e.x + (rng.nextFloat() - 0.5f) * e.kind.radius,
                        y = e.y + (rng.nextFloat() - 0.5f) * e.kind.radius,
                        vx = (rng.nextFloat() - 0.5f) * 20f,
                        vy = -40f - rng.nextFloat() * 30f,
                        life = 0.25f,
                        maxLife = 0.25f,
                        size = 4.5f,
                        kind = 6
                    )
                }
                damageEnemy(i, e.burnDps * dt, 0f, 0f, showFloatingText = false)
            }
        }

        val count = enemies.size
        for (i in 0 until count) {
            if (i !in enemies.indices) break
            val e = enemies[i]
            if (e.hp <= 0f) continue
            if (e.hitFlash > 0f) e.hitFlash = max(0f, e.hitFlash - dt * 6f)
            if (e.muzzleFlashTimer > 0f) e.muzzleFlashTimer = max(0f, e.muzzleFlashTimer - dt)
            // AK-47 Stagger Impact briefly freezes movement & attack windup
            if (e.stunTimer > 0f) {
                e.vx *= 0.80f
                e.vy *= 0.80f
                continue
            }

            val dx = player.x - e.x
            val dy = player.y - e.y
            val dist = max(1f, hypot(dx, dy))
            val dirX = dx / dist
            val dirY = dy / dist
            val targetAngle = atan2(dy, dx)

            e.aimAngle = lerpAngle(
                e.aimAngle,
                targetAngle,
                dt * (if (e.kind.isBoss) 2.2f + e.kind.bossLevel * 0.35f else 6.5f)
            )

            e.strafeTimer -= dt
            if (e.strafeTimer <= 0f) {
                e.strafeSign = -e.strafeSign
                e.strafeTimer = 1.4f + rng.nextFloat() * 2.0f
            }

            // Desired steering vector
            var steerX = 0f
            var steerY = 0f
            val pref = e.kind.preferredRange
            val enteringStage1View = !isEnemyInsideVisibleViewport(e, inset = 28f)
            if (enteringStage1View) {
                // Guarantee off-screen spawned Stage 1 units (including Mortar/Sniper) move naturally into view
                steerX += dirX * 1.25f
                steerY += dirY * 1.25f
            } else if (e.kind == EnemyKind.BOMBER) {
                // Kamikaze bomber charges directly at player
                steerX += dirX * 1.4f
                steerY += dirY * 1.4f
            } else if (dist > pref + 45f) {
                steerX += dirX
                steerY += dirY
            } else if (dist < pref - 80f && e.kind != EnemyKind.FLANKER && e.kind != EnemyKind.PYRO) {
                steerX -= dirX * 0.65f
                steerY -= dirY * 0.65f
            }

            // Tactical flanking strafe (reduced while entering viewport so units don't skirt edges outside screen)
            val strafeFactor = when (e.kind) {
                EnemyKind.FLANKER -> 0.92f
                EnemyKind.DRONE -> 0.85f
                EnemyKind.PYRO -> 0.55f
                EnemyKind.RIFLEMAN -> 0.45f
                EnemyKind.SHIELD_CAPTAIN -> 0.30f
                EnemyKind.HEAVY -> 0.25f
                EnemyKind.ROCKETEER -> 0.22f
                EnemyKind.SNIPER -> 0.18f
                EnemyKind.MORTAR -> 0.2f
                EnemyKind.BOMBER -> 0.12f
                EnemyKind.ORB -> 0.42f
                EnemyKind.PULSE -> 0.36f
                EnemyKind.SPARK -> 0.68f
                EnemyKind.BOUNCE -> 0.56f
                EnemyKind.GLYPH -> 0.28f
                EnemyKind.ARC -> 0.80f
                EnemyKind.MIST -> 0.38f
                EnemyKind.SPLIT -> 0.48f
                EnemyKind.WISP -> 0.72f
                EnemyKind.NOVA -> 0.22f
                EnemyKind.BOSS_L1, EnemyKind.BOSS_L2, EnemyKind.BOSS_L3 -> 0.32f
            } * (if (enteringStage1View) 0.25f else 1.0f)
            steerX += -dirY * e.strafeSign * strafeFactor
            steerY += dirX * e.strafeSign * strafeFactor

            // Separation from other enemies so squads fan out naturally
            for (j in 0 until count) {
                if (i == j) continue
                val other = enemies[j]
                val sdx = e.x - other.x
                val sdy = e.y - other.y
                val minDist = e.kind.radius + other.kind.radius + 18f
                val dSq = sdx * sdx + sdy * sdy
                if (dSq > 0.01f && dSq < minDist * minDist) {
                    val d = sqrt(dSq)
                    val push = (minDist - d) / minDist
                    steerX += (sdx / d) * push * 2.2f
                    steerY += (sdy / d) * push * 2.2f
                }
            }

            // Shield Captain rallies nearby allies (+18% movement speed)
            var rallied = false
            if (!e.kind.isBoss && e.kind != EnemyKind.SHIELD_CAPTAIN) {
                for (j in 0 until count) {
                    val ally = enemies[j]
                    if (ally.kind == EnemyKind.SHIELD_CAPTAIN && hypot(ally.x - e.x, ally.y - e.y) < 190f) {
                        rallied = true
                        break
                    }
                }
            }

            val steerMag = hypot(steerX, steerY)
            if (steerMag > 0.01f) {
                val rallyBoost = if (rallied) 1.18f else 1f
                val dashBoost = if (e.kind == EnemyKind.FLANKER && e.chargeTimer > 0f) 1.85f else 1f
                val holdStill = if ((e.kind == EnemyKind.SNIPER || e.kind == EnemyKind.NOVA) && e.chargeTimer > 0f) 0.15f else if (e.kind == EnemyKind.PULSE && e.chargeTimer > 0f) 0.35f else 1f
                val slowMult = if (e.slowTimer > 0f) 0.65f else 1f
                val tierSpeed = e.kind.speed * waveSpeedScale(e.waveTier) * rallyBoost * dashBoost * holdStill * slowMult
                val targetVx = (steerX / steerMag) * tierSpeed
                val targetVy = (steerY / steerMag) * tierSpeed
                val blend = 1f - kotlin.math.exp(-8f * dt)
                e.vx += (targetVx - e.vx) * blend
                e.vy += (targetVy - e.vy) * blend
            }

            e.x += e.vx * dt
            e.y += e.vy * dt
            // Flying Drones hover cleanly over ground cover obstacles
            if (!e.kind.flies) {
                val preX = e.x
                val preY = e.y
                resolveCircleObstacles(e.x, e.y, e.kind.radius) { nx, ny ->
                    e.x = nx
                    e.y = ny
                }
                run {
                    val pushDx = e.x - preX
                    val pushDy = e.y - preY
                    val pushMag = hypot(pushDx, pushDy)
                    if (pushMag > 0.35f) {
                        val nX = pushDx / pushMag
                        val nY = pushDy / pushMag
                        val t1X = -nY
                        val t1Y = nX
                        val align = t1X * e.vx + t1Y * e.vy
                        val tangentSign = if (align >= 0f) 1f else -1f
                        val slideSpeed = max(e.kind.speed * 0.85f, hypot(e.vx, e.vy))
                        e.vx = t1X * tangentSign * slideSpeed
                        e.vy = t1Y * tangentSign * slideSpeed
                        e.strafeSign = if ((t1X * -dirY + t1Y * dirX) * tangentSign >= 0f) 1f else -1f
                        e.strafeTimer = max(e.strafeTimer, 0.90f)
                    }
                }
            }
            e.x = e.x.coerceIn(e.kind.radius + 12f, worldWidth - e.kind.radius - 12f)
            e.y = e.y.coerceIn(e.kind.radius + 12f, worldHeight - e.kind.radius - 12f)

            val spd = hypot(e.vx, e.vy)
            if (spd > 18f) {
                e.walkPhase += dt * (spd / 28f)
                val bodyTurnRate = if (e.kind.isBoss) 2.0f else 6f
                e.bodyAngle = lerpAngle(e.bodyAngle, atan2(e.vy, e.vx), dt * bodyTurnRate)
            }
            if (e.kind == EnemyKind.DRONE) {
                e.specialTimer += dt * 16f
            } else if (e.kind == EnemyKind.SHIELD_CAPTAIN) {
                e.specialTimer += dt * 3f
            } else if (e.kind == EnemyKind.FLANKER && e.chargeTimer > 0f) {
                e.chargeTimer = max(0f, e.chargeTimer - dt)
            } else if (e.kind.isSciFi) {
                e.specialTimer += dt * when (e.kind) {
                    EnemyKind.SPARK -> 9.0f
                    EnemyKind.WISP, EnemyKind.ORB -> 4.2f
                    EnemyKind.ARC -> 6.5f
                    EnemyKind.NOVA -> 3.0f
                    else -> 3.6f
                }
            }

            // Bomber suicide detonation check when close to player
            if (e.kind == EnemyKind.BOMBER && e.hp > 0f) {
                e.chargeTimer += dt * (if (dist < 140f) 12f else 5f)
                if (dist < 56f) {
                    val blastDmg = 26f * currentStage.enemyDmgScale * difficulty.enemyDmgScale * waveDamageScale(e.waveTier)
                    e.hp = -999f
                    triggerExplosion(e.x, e.y, 116f, blastDmg, false)
                }
            }

            // Close-range melee push damage properly scaled by stage, difficulty, and boss progression
            val minPlayerDist = e.kind.radius + player.radius
            if (dist < minPlayerDist && e.hp > 0f) {
                val overlap = minPlayerDist - dist
                val pushX = dirX * overlap * 0.5f
                val pushY = dirY * overlap * 0.5f
                e.x -= pushX
                e.y -= pushY
                player.x += pushX
                player.y += pushY
                val contactBase = if (e.kind.isBoss) {
                    (14f + e.kind.bossLevel * 3.5f) * DifficultyProgression.bossDamageMultiplier(currentStage)
                } else {
                    8f
                }
                damagePlayer(contactBase * currentStage.enemyDmgScale * difficulty.enemyDmgScale * waveDamageScale(e.waveTier))
            }

            // Damaged boss billows continuous thick dark smoke plumes
            if (e.kind.isBoss && e.hp < e.maxHp * 0.6f && rng.nextFloat() < dt * 9f) {
                smokePlumes += SmokePlume(
                    x = e.x + (rng.nextFloat() - 0.5f) * 32f,
                    y = e.y + (rng.nextFloat() - 0.5f) * 32f,
                    vx = -22f + (rng.nextFloat() - 0.5f) * 14f,
                    vy = -34f + (rng.nextFloat() - 0.5f) * 14f,
                    radius = 12f + rng.nextFloat() * 9f,
                    growRate = 24f,
                    life = 1.15f,
                    maxLife = 1.15f,
                    isDark = true
                )
            }

            if (e.hp <= 0f) continue

            // Sniper laser-lock charge telegraph before firing piercing slug
            if (e.kind == EnemyKind.SNIPER && e.chargeTimer > 0f) {
                e.chargeTimer -= dt
                if (e.chargeTimer <= 0f) {
                    fireEnemyShot(
                        e,
                        angleOffset = 0f,
                        speed = 860f,
                        dmg = 20f,
                        colorType = 4,
                        radius = 5.5f,
                        life = 1.5f
                    )
                    addShake(2.6f)
                    e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.6f) * waveCooldownScale(e.waveTier)
                }
                continue
            }

            // Telegraphed cast completion for Pulse & Nova energy wave emitters
            if ((e.kind == EnemyKind.PULSE || e.kind == EnemyKind.NOVA) && e.chargeTimer > 0f) {
                e.chargeTimer -= dt
                if (e.chargeTimer <= 0f) {
                    val openingBalance = currentStageVisualConfig.usesOpeningBalanceTuning
                    val sciFiScale = if (openingBalance) 0.35f else 1f
                    val sciFiCdScale = if (openingBalance) 1.55f else 1f
                    val dmgScale = currentStage.enemyDmgScale * difficulty.enemyDmgScale * waveDamageScale(e.waveTier) * sciFiScale
                    if (e.kind == EnemyKind.PULSE) {
                        spawnSciFiEffect(
                            SciFiFieldEffect(
                                id = nextSciFiEffectId++,
                                kind = SciFiFieldKind.PULSE_RING,
                                x = e.x,
                                y = e.y,
                                maxRadius = 225f,
                                currentRadius = 26f,
                                ringThickness = 22f,
                                telegraphTimer = 0f,
                                telegraphDuration = 0.72f,
                                activeTimer = 1.05f,
                                activeDuration = 1.05f,
                                damage = 14f * dmgScale,
                                phaseOffset = rng.nextFloat() * 6.28f
                            )
                        )
                        e.muzzleFlashTimer = 0.12f
                        addShake(if (currentStageVisualConfig.useRestrainedActionFeedback) 0.8f else 2.0f)
                        emitSound(GameSoundEvent.SCIFI_PULSE)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.55f) * waveCooldownScale(e.waveTier) * sciFiCdScale
                    } else {
                        spawnSciFiEffect(
                            SciFiFieldEffect(
                                id = nextSciFiEffectId++,
                                kind = SciFiFieldKind.NOVA_PULSE,
                                x = e.x,
                                y = e.y,
                                maxRadius = 320f,
                                currentRadius = 30f,
                                ringThickness = 32f,
                                telegraphTimer = 0f,
                                telegraphDuration = 1.55f,
                                activeTimer = 1.35f,
                                activeDuration = 1.35f,
                                damage = 22f * dmgScale,
                                phaseOffset = rng.nextFloat() * 6.28f
                            )
                        )
                        e.muzzleFlashTimer = 0.16f
                        addShake(if (currentStageVisualConfig.useRestrainedActionFeedback) 1.8f else 4.2f)
                        emitSound(GameSoundEvent.SCIFI_NOVA)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.65f) * waveCooldownScale(e.waveTier) * sciFiCdScale
                    }
                }
                continue
            }

            // Unique weapon & special attack logic per enemy model
            e.fireTimer -= dt
            if (currentStageVisualConfig.enforceOffscreenEnemySpawns && !isEnemyInsideVisibleViewport(e, inset = -e.kind.radius)) {
                e.fireTimer = max(e.fireTimer, 0.2f)
                continue
            }
            if (e.burstRemaining > 0) {
                e.burstTimer -= dt
                if (e.burstTimer <= 0f) {
                    fireEnemyShot(e)
                    e.burstRemaining--
                    e.burstTimer = 0.13f
                }
            } else if (e.fireTimer <= 0f && dist < 860f) {
                val cdScale = waveCooldownScale(e.waveTier)
                val bossCdMult = if (e.kind.isBoss) DifficultyProgression.bossCooldownMultiplier(currentStage) else 1f
                val bossDmgMult = if (e.kind.isBoss) DifficultyProgression.bossDamageMultiplier(currentStage) else 1f
                val mortarDmg = 28f * currentStage.enemyDmgScale * difficulty.enemyDmgScale * waveDamageScale(e.waveTier) * bossDmgMult
                when (e.kind) {
                    EnemyKind.RIFLEMAN -> {
                        // Special: 3-round aimed rifle burst
                        e.burstRemaining = 3
                        e.burstTimer = 0f
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.55f) * cdScale
                    }
                    EnemyKind.FLANKER -> {
                        // Special: Lateral dash + twin-shot tracer burst
                        e.chargeTimer = 0.28f
                        fireEnemyShot(e, angleOffset = -0.07f, speed = 510f, dmg = 8.5f)
                        fireEnemyShot(e, angleOffset = 0.07f, speed = 510f, dmg = 8.5f)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.35f) * cdScale
                    }
                    EnemyKind.HEAVY -> {
                        // Special: 5-round sweeping suppressor volley
                        repeat(5) { k ->
                            fireEnemyShot(e, angleOffset = (k - 2) * 0.14f, speed = 435f, dmg = 10f)
                        }
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.45f) * cdScale
                    }
                    EnemyKind.MORTAR -> {
                        // Special: Predictive artillery strike with clear telegraph duration
                        val openingBalance = currentStageVisualConfig.usesOpeningBalanceTuning
                        val stage1MortarScale = if (openingBalance) 0.55f else 1f
                        val stage1MortarCd = if (openingBalance) 1.35f else 1f
                        val leadX = (player.x + player.vx * 0.40f + (rng.nextFloat() - 0.5f) * 70f)
                            .coerceIn(80f, worldWidth - 80f)
                        val leadY = (player.y + player.vy * 0.40f + (rng.nextFloat() - 0.5f) * 70f)
                            .coerceIn(80f, worldHeight - 80f)
                        mortars += MortarStrike(
                            x = leadX,
                            y = leadY,
                            timer = 1.65f,
                            duration = 1.65f,
                            radius = 104f,
                            damage = mortarDmg * stage1MortarScale
                        )
                        e.muzzleFlashTimer = 0.10f
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.7f) * cdScale * stage1MortarCd
                    }
                    EnemyKind.SNIPER -> {
                        // Special: 0.95s laser-lock telegraph before high-speed piercing rail slug
                        e.chargeTimer = 0.95f
                    }
                    EnemyKind.PYRO -> {
                        // Special: Short-range incendiary flame cone (5 fiery jets)
                        if (dist < 290f) {
                            repeat(5) { k ->
                                val offset = (k - 2) * 0.14f + (rng.nextFloat() - 0.5f) * 0.08f
                                fireEnemyShot(
                                    e,
                                    angleOffset = offset,
                                    speed = 300f + rng.nextFloat() * 70f,
                                    dmg = 6f,
                                    colorType = 5,
                                    radius = 8.5f,
                                    life = 0.60f
                                )
                            }
                        }
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.35f) * cdScale
                    }
                    EnemyKind.BOMBER -> Unit // Handled by volatile proximity charge
                    EnemyKind.DRONE -> {
                        // Special: 4-way spinning plasma cross volley
                        val phase = e.specialTimer * 0.35f
                        repeat(4) { k ->
                            val offset = phase + k * (PI.toFloat() / 2f)
                            fireEnemyShot(
                                e,
                                angleOffset = offset,
                                speed = 370f,
                                dmg = 9.5f,
                                colorType = 6,
                                radius = 6f,
                                life = 1.4f
                            )
                        }
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.4f) * cdScale
                    }
                    EnemyKind.SHIELD_CAPTAIN -> {
                        // Special: Shockwave pulse orb + nearby ally speed rally aura
                        fireEnemyShot(
                            e,
                            angleOffset = 0f,
                            speed = 335f,
                            dmg = 15f,
                            colorType = 8,
                            radius = 10f,
                            life = 1.6f
                        )
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.45f) * cdScale
                    }
                    EnemyKind.ROCKETEER -> {
                        // Special: Homing micro-missile with splash detonation
                        fireEnemyShot(
                            e,
                            angleOffset = 0f,
                            speed = 280f,
                            dmg = 18f,
                            colorType = 7,
                            radius = 7f,
                            life = 2.5f,
                            homing = true
                        )
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.5f) * cdScale
                    }
                    EnemyKind.BOSS_L1 -> {
                        val openingBalance = currentStageVisualConfig.usesOpeningBalanceTuning
                        val stage1Scale = if (openingBalance) 0.42f else 1f
                        val stage1CdScale = if (openingBalance) 1.95f else 1f
                        fireEnemyShot(e, angleOffset = 0f, speed = 490f, dmg = 20f * bossDmgMult * stage1Scale, heavyShell = true)
                        fireEnemyShot(e, angleOffset = -0.22f, speed = 420f, dmg = 9f * bossDmgMult * stage1Scale)
                        fireEnemyShot(e, angleOffset = 0.22f, speed = 420f, dmg = 9f * bossDmgMult * stage1Scale)
                        addShake(if (currentStageVisualConfig.useRestrainedActionFeedback) 0.85f else 3.2f)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.35f) * cdScale * bossCdMult * stage1CdScale
                    }
                    EnemyKind.BOSS_L2 -> {
                        fireEnemyShot(e, angleOffset = -0.10f, speed = 515f, dmg = 19f * bossDmgMult, heavyShell = true)
                        fireEnemyShot(e, angleOffset = 0.10f, speed = 515f, dmg = 19f * bossDmgMult, heavyShell = true)
                        fireEnemyShot(e, angleOffset = -0.32f, speed = 435f, dmg = 10f * bossDmgMult)
                        fireEnemyShot(e, angleOffset = 0.32f, speed = 435f, dmg = 10f * bossDmgMult)
                        if (rng.nextFloat() < DifficultyProgression.bossMortarChance(currentStage, 2)) {
                            val mx = (player.x + player.vx * 0.35f).coerceIn(80f, worldWidth - 80f)
                            val my = (player.y + player.vy * 0.35f).coerceIn(80f, worldHeight - 80f)
                            mortars += MortarStrike(mx, my, 1.50f, 1.50f, 104f, damage = mortarDmg)
                        }
                        addShake(4.8f)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.3f) * cdScale * bossCdMult
                    }
                    EnemyKind.BOSS_L3 -> {
                        fireEnemyShot(e, angleOffset = 0f, speed = 545f, dmg = 22f * bossDmgMult, heavyShell = true)
                        fireEnemyShot(e, angleOffset = -0.20f, speed = 505f, dmg = 17f * bossDmgMult, heavyShell = true)
                        fireEnemyShot(e, angleOffset = 0.20f, speed = 505f, dmg = 17f * bossDmgMult, heavyShell = true)
                        fireEnemyShot(e, angleOffset = -0.40f, speed = 450f, dmg = 11f * bossDmgMult)
                        fireEnemyShot(e, angleOffset = 0.40f, speed = 450f, dmg = 11f * bossDmgMult)
                        if (rng.nextFloat() < DifficultyProgression.bossMortarChance(currentStage, 3)) {
                            repeat(2) {
                                val mx = (player.x + (rng.nextFloat() - 0.5f) * 180f).coerceIn(90f, worldWidth - 90f)
                                val my = (player.y + (rng.nextFloat() - 0.5f) * 180f).coerceIn(90f, worldHeight - 90f)
                                mortars += MortarStrike(mx, my, 1.40f, 1.40f, 108f, damage = mortarDmg)
                            }
                        }
                        addShake(6.5f)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.25f) * cdScale * bossCdMult
                    }
                    EnemyKind.PULSE -> {
                        // Brief 0.72s charge telegraph followed by expanding energy ring
                        e.chargeTimer = 0.72f
                    }
                    EnemyKind.ORB -> {
                        // Slow, large, highly readable glowing energy orb
                        val openingBalance = currentStageVisualConfig.usesOpeningBalanceTuning
                        val sciFiScale = if (openingBalance) 0.35f else 1f
                        val sciFiCdScale = if (openingBalance) 1.55f else 1f
                        fireEnemyShot(
                            e,
                            angleOffset = 0f,
                            speed = 215f,
                            dmg = 15f * sciFiScale,
                            colorType = 11,
                            radius = 12.5f,
                            life = 3.4f
                        )
                        emitSound(GameSoundEvent.SCIFI_ORB)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.45f) * cdScale * sciFiCdScale
                    }
                    EnemyKind.SPARK -> {
                        // Crackling zigzag electric bolt
                        val openingBalance = currentStageVisualConfig.usesOpeningBalanceTuning
                        val sciFiScale = if (openingBalance) 0.35f else 1f
                        val sciFiCdScale = if (openingBalance) 1.55f else 1f
                        fireEnemyShot(
                            e,
                            angleOffset = (rng.nextFloat() - 0.5f) * 0.08f,
                            speed = 335f,
                            dmg = 12.5f * sciFiScale,
                            colorType = 12,
                            radius = 6.5f,
                            life = 2.4f,
                            zigzagAmp = 185f,
                            zigzagFreq = 13.5f
                        )
                        emitSound(GameSoundEvent.SCIFI_SPARK)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.40f) * cdScale * sciFiCdScale
                    }
                    EnemyKind.GLYPH -> {
                        // Delayed ground energy sigil field (1.35s radial charge telegraph)
                        val openingBalance = currentStageVisualConfig.usesOpeningBalanceTuning
                        val sciFiScale = if (openingBalance) 0.35f else 1f
                        val sciFiCdScale = if (openingBalance) 1.55f else 1f
                        val dmgScale = currentStage.enemyDmgScale * difficulty.enemyDmgScale * waveDamageScale(e.waveTier) * sciFiScale
                        val gx = (player.x + player.vx * 0.35f + (rng.nextFloat() - 0.5f) * 40f).coerceIn(96f, worldWidth - 96f)
                        val gy = (player.y + player.vy * 0.35f + (rng.nextFloat() - 0.5f) * 40f).coerceIn(96f, worldHeight - 96f)
                        spawnSciFiEffect(
                            SciFiFieldEffect(
                                id = nextSciFiEffectId++,
                                kind = SciFiFieldKind.GLYPH_FIELD,
                                x = gx,
                                y = gy,
                                maxRadius = 92f,
                                currentRadius = 92f,
                                ringThickness = 92f,
                                telegraphTimer = 1.35f,
                                telegraphDuration = 1.35f,
                                activeTimer = 0.48f,
                                activeDuration = 0.48f,
                                damage = 19f * dmgScale,
                                phaseOffset = rng.nextFloat() * 6.28f
                            )
                        )
                        e.muzzleFlashTimer = 0.10f
                        emitSound(GameSoundEvent.SCIFI_GLYPH)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.6f) * cdScale * sciFiCdScale
                    }
                    EnemyKind.MIST -> {
                        // Temporary drifting translucent energy cloud (gentle DoT + mild slow)
                        val openingBalance = currentStageVisualConfig.usesOpeningBalanceTuning
                        val sciFiScale = if (openingBalance) 0.35f else 1f
                        val sciFiCdScale = if (openingBalance) 1.55f else 1f
                        val dmgScale = currentStage.enemyDmgScale * difficulty.enemyDmgScale * waveDamageScale(e.waveTier) * sciFiScale
                        val mx = (player.x + player.vx * 0.25f).coerceIn(96f, worldWidth - 96f)
                        val my = (player.y + player.vy * 0.25f).coerceIn(96f, worldHeight - 96f)
                        val driftA = atan2(my - e.y, mx - e.x)
                        spawnSciFiEffect(
                            SciFiFieldEffect(
                                id = nextSciFiEffectId++,
                                kind = SciFiFieldKind.MIST_CLOUD,
                                x = mx,
                                y = my,
                                vx = cos(driftA) * 20f,
                                vy = sin(driftA) * 20f,
                                maxRadius = 86f,
                                currentRadius = 86f,
                                ringThickness = 86f,
                                telegraphTimer = 0.55f,
                                telegraphDuration = 0.55f,
                                activeTimer = 4.2f,
                                activeDuration = 4.2f,
                                damage = 5.5f * dmgScale,
                                tickTimer = 0.20f,
                                phaseOffset = rng.nextFloat() * 6.28f
                            )
                        )
                        e.muzzleFlashTimer = 0.10f
                        emitSound(GameSoundEvent.SCIFI_MIST)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.55f) * cdScale * sciFiCdScale
                    }
                    EnemyKind.BOUNCE -> {
                        // Kinetic bouncing orb reflecting off world walls & bullet-blocking cover
                        val openingBalance = currentStageVisualConfig.usesOpeningBalanceTuning
                        val sciFiScale = if (openingBalance) 0.35f else 1f
                        val sciFiCdScale = if (openingBalance) 1.55f else 1f
                        fireEnemyShot(
                            e,
                            angleOffset = (rng.nextFloat() - 0.5f) * 0.16f,
                            speed = 305f,
                            dmg = 12f * sciFiScale,
                            colorType = 13,
                            radius = 8.5f,
                            life = 3.8f,
                            bouncesRemaining = 2
                        )
                        emitSound(GameSoundEvent.SCIFI_BOUNCE)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.45f) * cdScale * sciFiCdScale
                    }
                    EnemyKind.ARC -> {
                        // Crescent-shaped wide sweeping energy wave
                        val openingBalance = currentStageVisualConfig.usesOpeningBalanceTuning
                        val sciFiScale = if (openingBalance) 0.35f else 1f
                        val sciFiCdScale = if (openingBalance) 1.55f else 1f
                        fireEnemyShot(
                            e,
                            angleOffset = 0f,
                            speed = 315f,
                            dmg = 14f * sciFiScale,
                            colorType = 14,
                            radius = 28f,
                            life = 1.85f,
                            arcHalfAngle = 0.72f
                        )
                        emitSound(GameSoundEvent.SCIFI_ARC)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.40f) * cdScale * sciFiCdScale
                    }
                    EnemyKind.SPLIT -> {
                        // Branching prism bolt that splits mid-flight or on obstacle into 3 bolts
                        val openingBalance = currentStageVisualConfig.usesOpeningBalanceTuning
                        val sciFiScale = if (openingBalance) 0.35f else 1f
                        val sciFiCdScale = if (openingBalance) 1.55f else 1f
                        fireEnemyShot(
                            e,
                            angleOffset = 0f,
                            speed = 300f,
                            dmg = 13f * sciFiScale,
                            colorType = 15,
                            radius = 9f,
                            life = 2.4f,
                            splitRemaining = 1,
                            splitDelay = 0.65f
                        )
                        emitSound(GameSoundEvent.SCIFI_SPLIT)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.50f) * cdScale * sciFiCdScale
                    }
                    EnemyKind.WISP -> {
                        // Fictional luminous homing mote (low turn rate so strafing outruns it)
                        val openingBalance = currentStageVisualConfig.usesOpeningBalanceTuning
                        val sciFiScale = if (openingBalance) 0.35f else 1f
                        val sciFiCdScale = if (openingBalance) 1.55f else 1f
                        fireEnemyShot(
                            e,
                            angleOffset = (rng.nextFloat() - 0.5f) * 0.55f,
                            speed = 235f,
                            dmg = 12.5f * sciFiScale,
                            colorType = 16,
                            radius = 8.5f,
                            life = 3.6f,
                            homing = true,
                            turnRate = 1.32f
                        )
                        emitSound(GameSoundEvent.SCIFI_WISP)
                        e.fireTimer = (e.kind.fireCooldown + rng.nextFloat() * 0.50f) * cdScale * sciFiCdScale
                    }
                    EnemyKind.NOVA -> {
                        // Long unmistakable 1.55s charge telegraph before huge expanding Nova pulse
                        e.chargeTimer = 1.55f
                    }
                }
            }
        }
        // Clean up any bombers that self-detonated this frame
        enemies.removeAll { it.hp <= -900f }
    }

    private fun spawnSciFiEffect(effect: SciFiFieldEffect) {
        if (sciFiEffects.size >= MAX_SCIFI_EFFECTS) {
            // Drop oldest finished/active non-nova effect so pool remains strictly bounded
            val dropIdx = sciFiEffects.indexOfFirst { it.kind != SciFiFieldKind.NOVA_PULSE }.takeIf { it >= 0 } ?: 0
            sciFiEffects.removeAt(dropIdx)
        }
        sciFiEffects += effect
    }

    private fun fireEnemyShot(
        e: EnemyEntity,
        angleOffset: Float = (rng.nextFloat() - 0.5f) * 0.12f,
        speed: Float = 470f,
        dmg: Float = 10f,
        heavyShell: Boolean = false,
        colorType: Int = if (heavyShell) 2 else 1,
        radius: Float = if (heavyShell) 7.5f else 4.5f,
        life: Float = 2.0f,
        homing: Boolean = false,
        zigzagAmp: Float = 0f,
        zigzagFreq: Float = 0f,
        bouncesRemaining: Int = 0,
        splitRemaining: Int = 0,
        splitDelay: Float = 0f,
        turnRate: Float = 1.55f,
        arcHalfAngle: Float = 0f
    ) {
        val shotAngle = e.aimAngle + angleOffset
        val muzzleDist = if (e.kind.isBoss) 52f + e.kind.bossLevel * 4f else 28f
        val dirX = cos(shotAngle)
        val dirY = sin(shotAngle)
        val mx = e.x + dirX * muzzleDist
        val my = e.y + dirY * muzzleDist
        bullets += Bullet(
            x = mx,
            y = my,
            prevX = mx,
            prevY = my,
            vx = dirX * speed,
            vy = dirY * speed,
            damage = dmg * currentStage.enemyDmgScale * difficulty.enemyDmgScale * waveDamageScale(e.waveTier),
            fromPlayer = false,
            life = life,
            colorType = colorType,
            radius = radius,
            homing = homing,
            zigzagAmp = zigzagAmp,
            zigzagFreq = zigzagFreq,
            baseDirX = dirX,
            baseDirY = dirY,
            bouncesRemaining = bouncesRemaining,
            splitRemaining = splitRemaining,
            splitDelay = splitDelay,
            turnRate = turnRate,
            arcHalfAngle = arcHalfAngle
        )
        e.muzzleFlashTimer = 0.08f
        emitSound(GameSoundEvent.ENEMY_SHOT)
    }

    private fun updateBullets(dt: Float) {
        val spawnedSplits = mutableListOf<Bullet>()
        val iter = bullets.iterator()
        while (iter.hasNext()) {
            val b = iter.next()
            b.prevX = b.x
            b.prevY = b.y
            b.age += dt
            // Homing micro-missile & gentle luminous Wisp steering
            if (b.homing && !b.fromPlayer) {
                val spd = max(120f, hypot(b.vx, b.vy))
                val curAngle = atan2(b.vy, b.vx)
                val targetAngle = atan2(player.y - b.y, player.x - b.x)
                val nextAngle = lerpAngle(curAngle, targetAngle, dt * b.turnRate)
                b.vx = cos(nextAngle) * spd
                b.vy = sin(nextAngle) * spd
                if (b.colorType == 7 && particles.size < adaptiveProfile.effectiveMaxParticles && rng.nextFloat() < 0.65f) {
                    particles += Particle(
                        x = b.x,
                        y = b.y,
                        vx = (rng.nextFloat() - 0.5f) * 20f,
                        vy = (rng.nextFloat() - 0.5f) * 20f,
                        life = 0.25f,
                        maxLife = 0.25f,
                        size = 5f,
                        kind = 2
                    )
                }
            } else if (b.colorType == 10 && particles.size < adaptiveProfile.effectiveMaxParticles && rng.nextFloat() < 0.8f) {
                // Player RPG-7 rocket exhaust plume
                particles += Particle(
                    x = b.x,
                    y = b.y,
                    vx = (rng.nextFloat() - 0.5f) * 26f,
                    vy = (rng.nextFloat() - 0.5f) * 26f,
                    life = 0.28f,
                    maxLife = 0.28f,
                    size = 6.5f,
                    kind = 2
                )
            }

            // Zigzag lateral oscillation for SPARK bolts (smooth perpendicular weave around base heading)
            if (b.zigzagAmp > 0f && b.zigzagFreq > 0f) {
                b.zigzagPhase += dt * b.zigzagFreq
                val perpX = -b.baseDirY
                val perpY = b.baseDirX
                val lateralVel = cos(b.zigzagPhase) * b.zigzagAmp
                b.x += (b.vx + perpX * lateralVel) * dt
                b.y += (b.vy + perpY * lateralVel) * dt
            } else {
                b.x += b.vx * dt
                b.y += b.vy * dt
            }
            b.life -= dt

            // Mid-flight branching SPLIT prism bolt
            if (!b.fromPlayer && b.splitRemaining > 0 && b.splitDelay > 0f) {
                b.splitDelay -= dt
                if (b.splitDelay <= 0f) {
                    spawnSplitChildren(b, spawnedSplits)
                    iter.remove()
                    continue
                }
            }

            val distFromOrigin = if (b.fromPlayer && b.maxRange > 0f) {
                hypot(b.x - b.originX, b.y - b.originY)
            } else 0f
            val exceededRange = b.fromPlayer && b.maxRange > 0f && distFromOrigin >= b.maxRange

            // World-boundary reflection for BOUNCE energy orbs
            if (!b.fromPlayer && b.bouncesRemaining > 0 && b.life > 0f) {
                var bouncedEdge = false
                if (b.x < b.radius + 8f) {
                    b.x = b.radius + 8f
                    b.vx = abs(b.vx)
                    bouncedEdge = true
                } else if (b.x > worldWidth - b.radius - 8f) {
                    b.x = worldWidth - b.radius - 8f
                    b.vx = -abs(b.vx)
                    bouncedEdge = true
                }
                if (b.y < b.radius + 8f) {
                    b.y = b.radius + 8f
                    b.vy = abs(b.vy)
                    bouncedEdge = true
                } else if (b.y > worldHeight - b.radius - 8f) {
                    b.y = worldHeight - b.radius - 8f
                    b.vy = -abs(b.vy)
                    bouncedEdge = true
                }
                if (bouncedEdge) {
                    b.bouncesRemaining--
                    spawnImpactSparks(b.x, b.y, ObstacleKind.CONCRETE)
                }
            }

            if (b.life <= 0f || exceededRange || b.x < 0f || b.x > worldWidth || b.y < 0f || b.y > worldHeight) {
                if (exceededRange && distFromOrigin > 0.01f) {
                    val scale = b.maxRange / distFromOrigin
                    b.x = b.originX + (b.x - b.originX) * scale
                    b.y = b.originY + (b.y - b.originY) * scale
                }
                if (b.colorType == 7) triggerExplosion(b.x, b.y, 76f, b.damage * 0.7f, false)
                if (b.explosiveRadius > 0f && b.fromPlayer) triggerExplosion(b.x, b.y, b.explosiveRadius, b.damage, true)
                iter.remove()
                continue
            }

            // Obstacle hit check (with clean reflection for BOUNCE orbs and branching for SPLIT bolts)
            var hitWall = false
            var hitObs: Obstacle? = null
            val obsIter = obstacles.iterator()
            while (obsIter.hasNext()) {
                val o = obsIter.next()
                if (o.blocksBullets &&
                    b.x >= o.x && b.x <= o.x + o.w &&
                    b.y >= o.y && b.y <= o.y + o.h
                ) {
                    hitWall = true
                    hitObs = o
                    spawnImpactSparks(b.x, b.y, o.kind)
                    if (o.destructible && b.fromPlayer) {
                        o.hp -= b.damage
                        o.hitFlash = 1f
                        if (o.hp <= 0f) {
                            spawnCrateBreak(o)
                            obsIter.remove()
                        }
                    }
                    break
                }
            }
            if (hitWall) {
                if (!b.fromPlayer && b.bouncesRemaining > 0 && hitObs != null) {
                    val left = abs(b.x - hitObs.x)
                    val right = abs(hitObs.x + hitObs.w - b.x)
                    val top = abs(b.y - hitObs.y)
                    val bottom = abs(hitObs.y + hitObs.h - b.y)
                    val minSide = min(min(left, right), min(top, bottom))
                    when (minSide) {
                        left -> { b.x = hitObs.x - 2f; b.vx = -abs(b.vx) }
                        right -> { b.x = hitObs.x + hitObs.w + 2f; b.vx = abs(b.vx) }
                        top -> { b.y = hitObs.y - 2f; b.vy = -abs(b.vy) }
                        else -> { b.y = hitObs.y + hitObs.h + 2f; b.vy = abs(b.vy) }
                    }
                    b.bouncesRemaining--
                    continue
                }
                if (!b.fromPlayer && b.splitRemaining > 0) {
                    spawnSplitChildren(b, spawnedSplits)
                    iter.remove()
                    continue
                }
                if (b.colorType == 2 || b.colorType == 7) triggerExplosion(b.x, b.y, 82f, b.damage * 0.85f, false)
                if (b.explosiveRadius > 0f && b.fromPlayer) triggerExplosion(b.x, b.y, b.explosiveRadius, b.damage, true)
                iter.remove()
                continue
            }

            if (b.fromPlayer) {
                var removeBullet = false
                for (i in enemies.size - 1 downTo 0) {
                    if (i !in enemies.indices) continue
                    val e = enemies[i]
                    if (e.hp <= 0f || b.hitEnemyIds.contains(e.id)) continue
                    val dist = hypot(b.x - e.x, b.y - e.y)
                    if (dist <= e.kind.radius + b.radius + 4f) {
                        b.hitEnemyIds += e.id
                        shotsHit++
                        if (b.grantsStormStack) {
                            player.rapidHitStacks = (player.rapidHitStacks + 1).coerceAtMost(5)
                            player.rapidHitTimer = 1.25f
                        }
                        if (b.explosiveRadius > 0f) {
                            triggerExplosion(b.x, b.y, b.explosiveRadius, b.damage, true)
                            removeBullet = true
                            break
                        }
                        val rolledCrit = b.critChance > 0f && rng.nextFloat() < b.critChance
                        val dmgWithCrit = if (rolledCrit) b.damage * b.critMultiplier else b.damage
                        val targetId = e.id
                        val ex = e.x
                        val ey = e.y
                        damageEnemy(
                            index = i,
                            rawDmg = dmgWithCrit,
                            pushVx = b.vx,
                            pushVy = b.vy,
                            armorBonusMult = b.armorBonusMult,
                            shieldBypass = b.shieldBypass,
                            burnDps = b.burnDps,
                            slowDuration = b.slowDuration,
                            stunDuration = b.stunDuration,
                            knockbackMult = b.knockbackMult,
                            forceCrit = rolledCrit
                        )
                        if (b.triggerMicroShockwave) {
                            // Barrett M82 .50 BMG micro shockwave splashes nearby foes
                            val splashIds = enemies.filter { it.id != targetId && hypot(it.x - ex, it.y - ey) <= 68f }.map { it.id }
                            for (sid in splashIds) {
                                val sIdx = enemies.indexOfFirst { it.id == sid }
                                if (sIdx >= 0) damageEnemy(sIdx, b.damage * 0.35f, b.vx * 0.3f, b.vy * 0.3f)
                            }
                        }
                        if (b.pierceRemaining > 0) {
                            b.pierceRemaining--
                        } else {
                            removeBullet = true
                            break
                        }
                    }
                }
                if (removeBullet) iter.remove()
            } else {
                val dist = hypot(b.x - player.x, b.y - player.y)
                val hitPlayer = if (b.arcHalfAngle > 0f) {
                    // Crescent arc wave checks distance to the curved leading blade band (fair dodge gap behind/sides)
                    val moveAng = atan2(b.vy, b.vx)
                    val toPlayerAng = atan2(player.y - b.y, player.x - b.x)
                    val angDiff = abs(lerpAngle(0f, toPlayerAng - moveAng, 1f))
                    angDiff <= b.arcHalfAngle && dist <= b.radius + player.radius && dist >= (b.radius - 20f).coerceAtLeast(0f)
                } else {
                    dist <= player.radius + b.radius
                }
                if (hitPlayer) {
                    if (b.colorType == 2 || b.colorType == 7) {
                        triggerExplosion(b.x, b.y, 92f, b.damage, false)
                    } else {
                        damagePlayer(b.damage)
                    }
                    iter.remove()
                }
            }
        }
        if (spawnedSplits.isNotEmpty()) {
            val headroom = (MAX_PROJECTILES_FOR_SPLIT - bullets.size).coerceAtLeast(0)
            if (headroom > 0) {
                bullets.addAll(spawnedSplits.take(headroom))
            }
        }
    }

    private fun spawnSplitChildren(parent: Bullet, out: MutableList<Bullet>) {
        if (bullets.size + out.size >= MAX_PROJECTILES_FOR_SPLIT) return
        val baseAngle = atan2(parent.vy, parent.vx)
        val childSpeed = hypot(parent.vx, parent.vy) * 1.08f
        val angles = floatArrayOf(-0.46f, 0f, 0.46f)
        for (offset in angles) {
            val a = baseAngle + offset
            val dx = cos(a)
            val dy = sin(a)
            out += Bullet(
                x = parent.x + dx * 6f,
                y = parent.y + dy * 6f,
                prevX = parent.x,
                prevY = parent.y,
                vx = dx * childSpeed,
                vy = dy * childSpeed,
                damage = parent.damage * 0.72f,
                fromPlayer = false,
                life = 1.45f,
                colorType = 15,
                radius = 6.0f,
                baseDirX = dx,
                baseDirY = dy,
                splitRemaining = 0
            )
        }
    }

    private fun damageEnemy(
        index: Int,
        rawDmg: Float,
        pushVx: Float,
        pushVy: Float,
        armorBonusMult: Float = 1f,
        shieldBypass: Boolean = false,
        burnDps: Float = 0f,
        slowDuration: Float = 0f,
        stunDuration: Float = 0f,
        knockbackMult: Float = 1f,
        forceCrit: Boolean = false,
        showFloatingText: Boolean = true
    ) {
        if (index !in enemies.indices) return
        val e = enemies[index]
        if (e.hp <= 0f) return
        var dmg = rawDmg
        val isArmoredTarget = e.kind == EnemyKind.HEAVY || e.kind == EnemyKind.SHIELD_CAPTAIN || e.kind.isBoss
        if (isArmoredTarget && armorBonusMult > 1f) {
            dmg *= armorBonusMult
        }
        // Shield Captain energy barrier reduces frontal bullet damage by 65% unless bypassed (P90 / M82)
        if (e.kind == EnemyKind.SHIELD_CAPTAIN && !shieldBypass) {
            val hitAngle = atan2(pushVy, pushVx)
            val diff = abs(lerpAngle(0f, hitAngle - (e.aimAngle + PI.toFloat()), 1f))
            if (diff < 1.15f) {
                dmg *= 0.35f
            }
        }
        if (burnDps > 0f) {
            e.burnDps = max(e.burnDps, burnDps)
            e.burnTimer = 3.0f
        }
        if (slowDuration > 0f) {
            e.slowTimer = max(e.slowTimer, slowDuration)
        }
        if (stunDuration > 0f) {
            val effStun = if (e.kind.isBoss) stunDuration * 0.28f else stunDuration
            e.stunTimer = max(e.stunTimer, effStun)
        }
        e.hp -= dmg
        e.hitFlash = 1f
        val pMag = max(1f, hypot(pushVx, pushVy))
        if (pMag > 1.5f) {
            val baseKb = if (e.kind.isBoss || e.kind == EnemyKind.SHIELD_CAPTAIN) 1f else 4.5f
            val kb = baseKb * knockbackMult
            e.x += (pushVx / pMag) * kb
            e.y += (pushVy / pMag) * kb
        }

        if (showFloatingText) {
            emitSound(GameSoundEvent.HIT_MARKER)
            val isCrit = forceCrit || player.overchargeTimer > 0f || dmg >= 36f
            addFloatingText(
                x = e.x + (rng.nextFloat() - 0.5f) * 18f,
                y = e.y - e.kind.radius - 6f,
                text = if (forceCrit) "${dmg.toInt()}!" else dmg.toInt().toString(),
                colorType = if (isCrit) 1 else 0
            )
        }

        if (particles.size < adaptiveProfile.effectiveMaxParticles) {
            repeat((graphicsPreset.scaledCount(4) * adaptiveProfile.particleMultiplier).toInt().coerceAtLeast(1)) {
                val a = atan2(pushVy, pushVx) + (rng.nextFloat() - 0.5f) * 1.4f
                val s = 90f + rng.nextFloat() * 140f
                particles += Particle(
                    x = e.x,
                    y = e.y,
                    vx = cos(a) * s,
                    vy = sin(a) * s,
                    life = 0.25f,
                    maxLife = 0.25f,
                    size = 4.5f + rng.nextFloat() * 3f,
                    kind = if (e.kind.isBoss) 0 else 4
                )
            }
        }

        if (e.hp <= 0f) {
            // Remove enemy BEFORE triggering death explosions or drops to prevent recursion & index shifts
            val ex = e.x
            val ey = e.y
            val kind = e.kind
            enemies.removeAt(index)

            kills++
            combo++
            comboTimer = maxComboTime
            if (combo > maxCombo) maxCombo = combo
            val comboBonus = 1f + (combo - 1).coerceAtMost(8) * 0.15f
            val gained = (kind.scoreValue * comboBonus * difficulty.scoreMultiplier).toInt()
            score += gained
            val replayCreditMult = if (isFirstClearRun) 1f else ProgressionSystem.REPLAY_CREDIT_MULTIPLIER
            val creditGain = (ArmoryState.enemyCreditReward(kind) * difficulty.scoreMultiplier * replayCreditMult).toInt().coerceAtLeast(1)
            val xpGain = ProgressionSystem.enemyXpReward(kind, currentStage, difficulty, isFirstClearRun)
            val gemGain = ProgressionSystem.bossGemReward(kind)
            earnedCredits += creditGain
            pendingCreditDelta += creditGain
            earnedXp += xpGain
            pendingXpDelta += xpGain
            if (gemGain > 0) {
                earnedGems += gemGain
                pendingGemDelta += gemGain
            }
            val projectedLevel = ProgressionSystem.stateFromLifetimeXp(armoryState.totalLifetimeXp + earnedXp.toLong()).level
            if (projectedLevel - startRunLevel > runLevelsGained) {
                runLevelsGained = (projectedLevel - startRunLevel).coerceAtLeast(0)
                addFloatingText(player.x, player.y - 60f, "LEVEL UP! LV.$projectedLevel", 4)
            }
            if (score > bestScore) {
                bestScore = score
                isNewBest = true
            }

            if (e.isPriorityTarget) {
                hvtKills++
                val hvtBonus = (300 * difficulty.scoreMultiplier).toInt()
                score += hvtBonus
                triggerExplosion(ex, ey, 92f, 44f, true)
                addFloatingText(ex, ey - 36f, "HVT NEUTRALIZED ($hvtKills/$hvtTargetCount)!", 1)
                dropPickup(ex, ey, if (rng.nextBoolean()) PickupKind.GRENADE else PickupKind.MEDKIT)
            }

            if (kind.isBoss) {
                val blastRadius = 170f + kind.bossLevel * 22f
                triggerExplosion(ex, ey, blastRadius, 95f, true)
                hitStopTimer = 0.065f
                addFloatingText(ex, ey - 40f, "+$gained LV.${kind.bossLevel} BOSS!", 4)
                dropPickup(ex - 28f, ey, PickupKind.MEDKIT)
                dropPickup(ex + 28f, ey, PickupKind.OVERCHARGE)
                if (kind.bossLevel >= 2) {
                    dropPickup(ex, ey + 28f, PickupKind.SHIELD)
                }
                grantRandomCommonGear(
                    count = if (kind.bossLevel >= 2) 2 else 1,
                    floatX = ex,
                    floatY = ey - 56f
                )
                grantRandomSupplyDrop(floatX = ex, floatY = ey - 74f, bossTier = kind.bossLevel)
            } else if (kind == EnemyKind.BOMBER) {
                // Volatile Bomber explodes when shot down (chain-damages nearby hostiles!)
                triggerExplosion(ex, ey, 118f, 68f, true)
                addFloatingText(ex, ey - 26f, "+$gained BOOM!", 4)
            } else {
                emitSound(GameSoundEvent.ENEMY_DOWN)
                if (adaptiveProfile.effectiveMaxScorchDecals > 0) {
                    scorchDecals += ScorchDecal(
                        x = ex,
                        y = ey,
                        radius = kind.radius * 1.15f,
                        alpha = 0.45f,
                        rotation = rng.nextFloat() * 6.28f
                    )
                    while (scorchDecals.size > adaptiveProfile.effectiveMaxScorchDecals) scorchDecals.removeAt(0)
                }
                if (combo >= 3) {
                    addFloatingText(ex, ey - 26f, "+$gained x$combo", 4)
                }
                val dropChance = when {
                    player.hp < player.maxHp * 0.45f -> 0.30f
                    currentStage.globalIndex < 5 -> 0.26f
                    else -> 0.22f
                }
                if (rng.nextFloat() < dropChance) {
                    val roll = rng.nextFloat()
                    val pickupKind = when {
                        player.hp < player.maxHp * 0.60f && roll < 0.58f -> PickupKind.MEDKIT
                        player.shield < player.maxShield * 0.45f && roll < 0.78f -> PickupKind.SHIELD
                        roll < 0.34f -> PickupKind.MEDKIT
                        roll < 0.64f -> PickupKind.SHIELD
                        roll < 0.86f -> PickupKind.GRENADE
                        else -> PickupKind.OVERCHARGE
                    }
                    dropPickup(ex, ey, pickupKind)
                }
                if (rng.nextFloat() < 0.14f) {
                    grantRandomCommonGear(count = 1, floatX = ex, floatY = ey - 42f)
                }
            }
        }
    }

    private fun damagePlayer(rawDmg: Float) {
        if (player.invulnTimer > 0f || isGameOver || isPlayerDying || isPlayerCelebrating) return
        val mitigation = armoryState.damageMitigation()
        var dmg = rawDmg * (1f - mitigation)
        player.timeSinceLastHit = 0f
        if (player.shield > 0f) {
            val absorbed = min(player.shield, dmg)
            player.shield -= absorbed
            dmg -= absorbed
        }
        player.hp = max(0f, player.hp - dmg)
        player.hitFlash = 1f
        player.hurtAnimTimer = 0.44f
        player.hurtDirX = -cos(player.aimAngle)
        player.hurtDirY = -sin(player.aimAngle)
        player.invulnTimer = 0.34f
        damageVignette = min(1f, damageVignette + 0.58f)
        addShake(if (currentStageVisualConfig.useRestrainedActionFeedback) 3.4f else 7.5f)
        emitSound(GameSoundEvent.PLAYER_HIT)

        // Reserve Med-Pack auto-activates when HP drops below 30%
        if (player.hp > 0f && player.hp <= player.maxHp * 0.30f && activeReserveMedPacks > 0) {
            activeReserveMedPacks--
            pendingMedPackConsumed++
            val heal = 50f * armoryState.medkitMultiplier()
            player.hp = min(player.maxHp, player.hp + heal)
            emitSound(GameSoundEvent.PICKUP)
            addFloatingText(player.x, player.y - 34f, "AUTO-MED +${heal.toInt()}!", 2)
        }

        if (player.hp <= 0f) {
            failureReason = "KIA"
            isPlayerDying = true
            deathSequenceTimer = 0f
            moveInputX = 0f
            moveInputY = 0f
            aimInputX = 0f
            aimInputY = 0f
            isFiringInput = false
            player.vx = 0f
            player.vy = 0f
            player.burstRemaining = 0
            player.muzzleFlashTimer = 0f
            player.reloadTimer = 0f
            damageVignette = 1.0f
            addShake(11f)
            lockedEnemyId = null
            // Crisp crimson hit burst + drifting dark smoke that keeps the collapse animation clearly visible
            repeat(18) {
                val a = rng.nextFloat() * (2f * PI.toFloat())
                val spd = 65f + rng.nextFloat() * 195f
                particles += Particle(
                    x = player.x,
                    y = player.y,
                    vx = cos(a) * spd,
                    vy = sin(a) * spd,
                    life = 0.55f + rng.nextFloat() * 0.45f,
                    maxLife = 1.0f,
                    size = 4.5f + rng.nextFloat() * 5.5f,
                    kind = if (it % 4 == 0) 0 else 4
                )
            }
            repeat(5) {
                val a = rng.nextFloat() * (2f * PI.toFloat())
                val spd = 25f + rng.nextFloat() * 55f
                smokePlumes += SmokePlume(
                    x = player.x + cos(a) * 8f,
                    y = player.y + sin(a) * 8f,
                    vx = cos(a) * spd,
                    vy = sin(a) * spd,
                    radius = 12f + rng.nextFloat() * 8f,
                    growRate = 18f,
                    life = 1.3f,
                    maxLife = 1.3f,
                    isDark = true
                )
            }
        }
    }

    private fun updateGrenades(dt: Float) {
        val iter = grenades.iterator()
        while (iter.hasNext()) {
            val g = iter.next()
            g.x += g.vx * dt
            g.y += g.vy * dt
            g.vz -= 760f * dt
            g.z += g.vz * dt
            g.spin += dt * 11f
            g.fuse -= dt

            if (g.z <= 0f) {
                g.z = 0f
                g.vz = -g.vz * 0.42f
                g.vx *= 0.66f
                g.vy *= 0.66f
            }

            // Bounce against walls
            for (o in obstacles) {
                if (g.x >= o.x && g.x <= o.x + o.w && g.y >= o.y && g.y <= o.y + o.h) {
                    val left = abs(g.x - o.x)
                    val right = abs(o.x + o.w - g.x)
                    val top = abs(g.y - o.y)
                    val bottom = abs(o.y + o.h - g.y)
                    val minSide = min(min(left, right), min(top, bottom))
                    when (minSide) {
                        left -> { g.x = o.x - 1f; g.vx = -abs(g.vx) * 0.5f }
                        right -> { g.x = o.x + o.w + 1f; g.vx = abs(g.vx) * 0.5f }
                        top -> { g.y = o.y - 1f; g.vy = -abs(g.vy) * 0.5f }
                        else -> { g.y = o.y + o.h + 1f; g.vy = abs(g.vy) * 0.5f }
                    }
                    break
                }
            }

            if (g.fuse <= 0f) {
                triggerExplosion(g.x, g.y, 165f, 165f, true)
                iter.remove()
            }
        }
    }

    private fun updateMortars(dt: Float) {
        val iter = mortars.iterator()
        while (iter.hasNext()) {
            val m = iter.next()
            m.timer -= dt
            if (m.timer <= 0f) {
                triggerExplosion(m.x, m.y, m.radius, m.damage, false)
                iter.remove()
            }
        }
    }

    private fun updateSciFiEffects(dt: Float) {
        val iter = sciFiEffects.iterator()
        while (iter.hasNext()) {
            val fx = iter.next()
            if (fx.telegraphTimer > 0f) {
                fx.telegraphTimer = max(0f, fx.telegraphTimer - dt)
                continue
            }
            fx.activeTimer -= dt
            if (fx.activeTimer <= 0f) {
                iter.remove()
                continue
            }
            val progress = (1f - fx.activeTimer / fx.activeDuration.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            when (fx.kind) {
                SciFiFieldKind.PULSE_RING, SciFiFieldKind.NOVA_PULSE -> {
                    val startR = if (fx.kind == SciFiFieldKind.NOVA_PULSE) 30f else 26f
                    val eased = 1f - (1f - progress) * (1f - progress) * 0.35f - (1f - progress) * 0.65f
                    fx.currentRadius = startR + (fx.maxRadius - startR) * eased
                    if (!fx.hitPlayer) {
                        val dist = hypot(player.x - fx.x, player.y - fx.y)
                        val halfBand = fx.ringThickness * 0.5f + player.radius * 0.45f
                        if (abs(dist - fx.currentRadius) <= halfBand) {
                            fx.hitPlayer = true
                            damagePlayer(fx.damage)
                        }
                    }
                }
                SciFiFieldKind.GLYPH_FIELD -> {
                    if (!fx.hitPlayer) {
                        fx.hitPlayer = true
                        val dist = hypot(player.x - fx.x, player.y - fx.y)
                        if (dist <= fx.maxRadius + player.radius * 0.35f) {
                            damagePlayer(fx.damage)
                        }
                    }
                }
                SciFiFieldKind.MIST_CLOUD -> {
                    fx.x = (fx.x + fx.vx * dt).coerceIn(fx.maxRadius * 0.5f, worldWidth - fx.maxRadius * 0.5f)
                    fx.y = (fx.y + fx.vy * dt).coerceIn(fx.maxRadius * 0.5f, worldHeight - fx.maxRadius * 0.5f)
                    fx.tickTimer -= dt
                    val dist = hypot(player.x - fx.x, player.y - fx.y)
                    if (dist <= fx.maxRadius + player.radius * 0.25f) {
                        mistSlowTimer = 0.28f
                        if (fx.tickTimer <= 0f) {
                            fx.tickTimer = 0.55f
                            damagePlayer(fx.damage)
                        }
                    }
                }
            }
        }
    }

    private fun triggerExplosion(
        x: Float,
        y: Float,
        radius: Float,
        damage: Float,
        fromPlayer: Boolean
    ) {
        if (pendingExplosions.size < 24) {
            pendingExplosions.addLast(PendingExplosion(x, y, radius, damage, fromPlayer))
        }
        if (isProcessingExplosions) return
        isProcessingExplosions = true
        try {
            var processed = 0
            while (pendingExplosions.isNotEmpty() && processed < 24) {
                val blast = pendingExplosions.removeFirst()
                processed++
                executeExplosion(blast.x, blast.y, blast.radius, blast.damage, blast.fromPlayer)
            }
            pendingExplosions.clear()
        } finally {
            isProcessingExplosions = false
        }
    }

    private fun executeExplosion(
        x: Float,
        y: Float,
        radius: Float,
        damage: Float,
        fromPlayer: Boolean
    ) {
        explosions += ExplosionEffect(x, y, radius, isHeavy = radius > 130f)
        if (adaptiveProfile.effectiveMaxScorchDecals > 0) {
            scorchDecals += ScorchDecal(
                x = x,
                y = y,
                radius = radius * 0.64f,
                alpha = 0.9f,
                rotation = rng.nextFloat() * 6.28f,
                emberLife = if (radius > 130f) 5.5f else 3.2f,
                maxEmberLife = if (radius > 130f) 5.5f else 3.2f
            )
            while (scorchDecals.size > adaptiveProfile.effectiveMaxScorchDecals) scorchDecals.removeAt(0)
        }
        val restrained = currentStageVisualConfig.useRestrainedActionFeedback
        explosionLightFlash = min(1f, explosionLightFlash + if (restrained) (if (radius > 130f) 0.22f else 0.10f) else (if (radius > 130f) 0.55f else 0.25f))
        addShake(if (restrained) (if (radius > 140f) 5.8f else 3.2f) else (if (radius > 140f) 16f else 9f))
        emitSound(GameSoundEvent.EXPLOSION)

        // Billowing smoke plume column rising in wind direction
        if (smokePlumes.size < adaptiveProfile.effectiveMaxSmokePlumes) {
            val smokeCount = (graphicsPreset.scaledCount(if (radius > 130f) 9 else 5) * adaptiveProfile.smokeMultiplier)
                .toInt().coerceAtLeast(1)
            repeat(smokeCount) {
                smokePlumes += SmokePlume(
                    x = x + (rng.nextFloat() - 0.5f) * radius * 0.45f,
                    y = y + (rng.nextFloat() - 0.5f) * radius * 0.45f,
                    vx = -28f + (rng.nextFloat() - 0.5f) * 32f,
                    vy = -38f + (rng.nextFloat() - 0.5f) * 28f,
                    radius = 18f + rng.nextFloat() * 16f,
                    growRate = 28f + rng.nextFloat() * 18f,
                    life = 1.2f + rng.nextFloat() * 0.7f,
                    maxLife = 1.9f,
                    isDark = it % 2 == 0
                )
            }
        }

        // Fiery sparks & glowing floating embers
        if (particles.size < adaptiveProfile.effectiveMaxParticles) {
            val burstCount = (graphicsPreset.scaledCount(28) * adaptiveProfile.particleMultiplier)
                .toInt().coerceAtLeast(4)
            repeat(burstCount) {
                val a = rng.nextFloat() * 6.28f
                val s = 90f + rng.nextFloat() * 340f
                val kind = when {
                    it % 3 == 0 -> 6 // glowing ember
                    it % 3 == 1 -> 0 // crisp spark
                    else -> 2 // warm smoke fleck
                }
                particles += Particle(
                    x = x,
                    y = y,
                    vx = cos(a) * s,
                    vy = sin(a) * s,
                    life = if (kind == 6) 0.65f + rng.nextFloat() * 0.6f else 0.35f + rng.nextFloat() * 0.35f,
                    maxLife = 1.25f,
                    size = if (kind == 6) 3.8f + rng.nextFloat() * 3.5f else 6f + rng.nextFloat() * 10f,
                    kind = kind
                )
            }
        }

        if (damage > 0f) {
            if (fromPlayer) {
                // Snapshot living target IDs so removals never shift indices during splash damage
                val hitIds = ArrayList<Int>(8)
                for (e in enemies) {
                    if (e.hp <= 0f) continue
                    val dist = hypot(e.x - x, e.y - y)
                    if (dist <= radius + e.kind.radius) {
                        hitIds += e.id
                    }
                }
                for (targetId in hitIds) {
                    val idx = enemies.indexOfFirst { it.id == targetId }
                    if (idx < 0) continue
                    val e = enemies[idx]
                    val dist = hypot(e.x - x, e.y - y)
                    val falloff = if (dist <= e.kind.radius + 10f) {
                        1f
                    } else {
                        (1f - (dist / (radius + e.kind.radius)) * 0.45f).coerceAtLeast(0.35f)
                    }
                    damageEnemy(idx, damage * falloff, (e.x - x) * 6f, (e.y - y) * 6f)
                }
                val obsIter = obstacles.iterator()
                while (obsIter.hasNext()) {
                    val o = obsIter.next()
                    if (o.destructible) {
                        val cx = o.x + o.w * 0.5f
                        val cy = o.y + o.h * 0.5f
                        if (hypot(cx - x, cy - y) <= radius + 24f) {
                            spawnCrateBreak(o)
                            obsIter.remove()
                        }
                    }
                }
            } else {
                val pDist = hypot(player.x - x, player.y - y)
                if (pDist <= radius + player.radius * 0.6f) {
                    val falloff = (1f - pDist / (radius + player.radius)).coerceAtLeast(0.4f)
                    damagePlayer(damage * falloff)
                }
            }
        }
    }

    private fun updateExplosions(dt: Float) {
        val iter = explosions.iterator()
        while (iter.hasNext()) {
            val ex = iter.next()
            ex.age += dt
            if (ex.age >= ex.duration) iter.remove()
        }
    }

    private fun updatePickups(dt: Float) {
        val iter = pickups.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life -= dt
            p.bobPhase += dt * 4.2f
            if (p.life <= 0f) {
                iter.remove()
                continue
            }
            if (hypot(player.x - p.x, player.y - p.y) <= player.radius + 26f) {
                emitSound(GameSoundEvent.PICKUP)
                when (p.kind) {
                    PickupKind.MEDKIT -> {
                        val heal = 35f * armoryState.medkitMultiplier()
                        player.hp = min(player.maxHp, player.hp + heal)
                        player.collectAnimTimer = 0.62f
                        player.collectAnimKind = 1
                        addFloatingText(p.x, p.y - 16f, "+${heal.toInt()} HP", 2)
                    }
                    PickupKind.SHIELD -> {
                        player.shield = min(player.maxShield, player.shield + 30f)
                        player.collectAnimTimer = 0.62f
                        player.collectAnimKind = 2
                        addFloatingText(p.x, p.y - 16f, "+30 ARMOR", 3)
                    }
                    PickupKind.GRENADE -> {
                        player.grenades = min(player.maxGrenades, player.grenades + 2)
                        player.collectAnimTimer = 0.62f
                        player.collectAnimKind = 3
                        addFloatingText(p.x, p.y - 16f, "+2 FRAG", 1)
                    }
                    PickupKind.OVERCHARGE -> {
                        player.overchargeTimer = 8.0f
                        player.setCurrentAmmo(armoryState.effectiveMagSize(player.weapon))
                        player.collectAnimTimer = 0.62f
                        player.collectAnimKind = 3
                        addFloatingText(p.x, p.y - 16f, "OVERCHARGE!", 1)
                    }
                }
                repeat(8) {
                    val a = rng.nextFloat() * 6.28f
                    particles += Particle(
                        x = p.x,
                        y = p.y,
                        vx = cos(a) * 90f,
                        vy = sin(a) * 90f,
                        life = 0.35f,
                        maxLife = 0.35f,
                        size = 5f,
                        kind = 5
                    )
                }
                iter.remove()
            }
        }
    }

    private fun spawnCrateBreak(o: Obstacle) {
        val cx = o.x + o.w * 0.5f
        val cy = o.y + o.h * 0.5f
        repeat(10) {
            val a = rng.nextFloat() * 6.28f
            val s = 60f + rng.nextFloat() * 140f
            particles += Particle(
                x = cx,
                y = cy,
                vx = cos(a) * s,
                vy = sin(a) * s,
                life = 0.45f,
                maxLife = 0.45f,
                size = 6f + rng.nextFloat() * 6f,
                kind = 3
            )
        }
        val roll = rng.nextFloat()
        val kind = when {
            roll < 0.34f -> PickupKind.MEDKIT
            roll < 0.62f -> PickupKind.GRENADE
            roll < 0.84f -> PickupKind.SHIELD
            else -> PickupKind.OVERCHARGE
        }
        dropPickup(cx, cy, kind)
    }

    private fun dropPickup(x: Float, y: Float, kind: PickupKind) {
        pickups += Pickup(nextPickupId++, x, y, kind)
    }

    private fun spawnImpactSparks(x: Float, y: Float, kind: ObstacleKind) {
        val sparkKind = when (kind) {
            ObstacleKind.CRATE -> 3
            ObstacleKind.SANDBAG -> 1
            else -> 0
        }
        repeat(4) {
            val a = rng.nextFloat() * 6.28f
            val s = 60f + rng.nextFloat() * 110f
            particles += Particle(
                x = x,
                y = y,
                vx = cos(a) * s,
                vy = sin(a) * s,
                life = 0.18f + rng.nextFloat() * 0.12f,
                maxLife = 0.3f,
                size = 3.5f + rng.nextFloat() * 2.5f,
                kind = sparkKind
            )
        }
    }

    private fun updateParticlesAndDecals(dt: Float) {
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            val isCelebrationFx = p.kind == 7 || p.kind == 8
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (isCelebrationFx) {
                val flutter = sin(p.life * 11f + p.rotation * 0.05f) * 18f * dt
                p.x += flutter
                p.vx *= (1f - 2.1f * dt).coerceAtLeast(0f)
                p.vy *= (1f - 2.1f * dt).coerceAtLeast(0f)
                p.rotation += p.spin * dt
            } else {
                p.vx *= (1f - 3.6f * dt).coerceAtLeast(0f)
                p.vy *= (1f - 3.6f * dt).coerceAtLeast(0f)
            }
            p.life -= dt
            if (p.life <= 0f) pIter.remove()
        }

        val flareIter = spawnFlares.iterator()
        while (flareIter.hasNext()) {
            val fl = flareIter.next()
            fl.life -= dt
            if (fl.life <= 0f) flareIter.remove()
        }

        val cIter = shellCasings.iterator()
        while (cIter.hasNext()) {
            val c = cIter.next()
            c.x += c.vx * dt
            c.y += c.vy * dt
            c.vx *= (1f - 5.5f * dt).coerceAtLeast(0f)
            c.vy *= (1f - 5.5f * dt).coerceAtLeast(0f)
            c.angle += c.spin * dt
            c.spin *= (1f - 5f * dt).coerceAtLeast(0f)
            c.life -= dt
            if (c.life <= 0f) cIter.remove()
        }

        val fIter = floatingTexts.iterator()
        while (fIter.hasNext()) {
            val f = fIter.next()
            f.y -= 44f * dt
            f.life -= dt
            if (f.life <= 0f) fIter.remove()
        }

        val sIter = smokePlumes.iterator()
        while (sIter.hasNext()) {
            val s = sIter.next()
            s.x += s.vx * dt
            s.y += s.vy * dt
            s.radius += s.growRate * dt
            s.life -= dt
            if (s.life <= 0f) sIter.remove()
        }
        while (smokePlumes.size > adaptiveProfile.effectiveMaxSmokePlumes) smokePlumes.removeAt(0)

        for (d in scorchDecals) {
            if (d.emberLife > 0f) d.emberLife = max(0f, d.emberLife - dt)
        }

        // Drifting desert wind dust motes & ambient golden embers
        for (a in ambientDust) {
            a.nx += a.speedX * dt
            a.ny += a.speedY * dt
            if (a.nx < -0.05f) a.nx += 1.1f
            if (a.nx > 1.05f) a.nx -= 1.1f
            if (a.ny < -0.05f) a.ny += 1.1f
            if (a.ny > 1.05f) a.ny -= 1.1f
        }
    }

    private fun addFloatingText(x: Float, y: Float, text: String, colorType: Int) {
        floatingTexts += FloatingText(x, y, text, 0.85f, 0.85f, colorType)
        if (floatingTexts.size > 32) floatingTexts.removeAt(0)
    }

    private fun updateCamera(dt: Float) {
        // Subtle look-ahead toward auto-locked target or movement flow
        val lookDist = if (lockedEnemyId != null) 88f else 34f
        val targetX = player.x + cos(player.aimAngle) * lookDist
        val targetY = player.y + sin(player.aimAngle) * lookDist

        val smooth = 1f - kotlin.math.exp(-7.5f * dt)
        cameraX += (targetX - cameraX) * smooth
        cameraY += (targetY - cameraY) * smooth
        clampCameraToWorldBounds()
    }

    private fun clampCameraToWorldBounds() {
        val effScale = worldScale.coerceAtLeast(0.1f)
        val halfW = (viewportWidth * 0.5f) / effScale
        val halfH = (viewportHeight * 0.5f) / effScale
        cameraX = if (halfW * 2f >= worldWidth) {
            worldWidth * 0.5f
        } else {
            cameraX.coerceIn(halfW, worldWidth - halfW)
        }
        cameraY = if (halfH * 2f >= worldHeight) {
            worldHeight * 0.5f
        } else {
            cameraY.coerceIn(halfH, worldHeight - halfH)
        }
    }

    private fun addShake(amount: Float) {
        val scaled = amount * graphicsPreset.shakeScale
        shakeIntensity = min(24f, max(shakeIntensity, scaled))
    }

    private fun updateShake(dt: Float) {
        if (shakeIntensity > 0.1f) {
            shakeOffsetX = (rng.nextFloat() * 2f - 1f) * shakeIntensity
            shakeOffsetY = (rng.nextFloat() * 2f - 1f) * shakeIntensity
            shakeIntensity *= (1f - 9f * dt).coerceAtLeast(0f)
        } else {
            shakeIntensity = 0f
            shakeOffsetX = 0f
            shakeOffsetY = 0f
        }
    }

    private fun resolveCircleObstacles(
        cx: Float,
        cy: Float,
        radius: Float,
        apply: (Float, Float) -> Unit
    ) {
        var rx = cx
        var ry = cy
        for (o in obstacles) {
            val nearestX = rx.coerceIn(o.x, o.x + o.w)
            val nearestY = ry.coerceIn(o.y, o.y + o.h)
            val dx = rx - nearestX
            val dy = ry - nearestY
            val distSq = dx * dx + dy * dy
            if (distSq < radius * radius) {
                val dist = sqrt(distSq)
                if (dist > 0.001f) {
                    val push = radius - dist
                    rx += (dx / dist) * push
                    ry += (dy / dist) * push
                } else {
                    val left = abs(rx - o.x)
                    val right = abs(o.x + o.w - rx)
                    val top = abs(ry - o.y)
                    val bottom = abs(o.y + o.h - ry)
                    when (min(min(left, right), min(top, bottom))) {
                        left -> rx = o.x - radius
                        right -> rx = o.x + o.w + radius
                        top -> ry = o.y - radius
                        else -> ry = o.y + o.h + radius
                    }
                }
            }
        }
        apply(rx, ry)
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        if (!a.isFinite() || !b.isFinite() || !t.isFinite()) return 0f
        var diff = ((b - a + PI) % (2.0 * PI)).toFloat() - PI.toFloat()
        if (diff < -PI.toFloat()) diff += (2.0 * PI).toFloat()
        return a + diff * t
    }

    fun buildHudSnapshot(): HudSnapshot {
        val acc = if (shotsFired > 0) ((shotsHit.toFloat() / shotsFired) * 100f).toInt().coerceIn(0, 100) else 100
        val effScale = worldScale.coerceAtLeast(0.1f)
        val halfW = (viewportWidth * 0.5f) / effScale
        val halfH = (viewportHeight * 0.5f) / effScale
        val effCamX = cameraX + shakeOffsetX
        val effCamY = cameraY + shakeOffsetY
        val viewNormL = ((effCamX - halfW) / worldWidth).coerceIn(0f, 1f)
        val viewNormT = ((effCamY - halfH) / worldHeight).coerceIn(0f, 1f)
        val viewNormR = ((effCamX + halfW) / worldWidth).coerceIn(0f, 1f)
        val viewNormB = ((effCamY + halfH) / worldHeight).coerceIn(0f, 1f)

        val blips = ArrayList<MinimapBlip>(enemies.size + pickups.size)
        var activeBoss: EnemyEntity? = null
        for (e in enemies) {
            if (e.kind.isBoss) activeBoss = e
            val isOffscreen = !isEnemyInsideVisibleViewport(e)
            blips += MinimapBlip(
                nx = e.x / worldWidth,
                ny = e.y / worldHeight,
                isBoss = e.kind.isBoss,
                isPriorityTarget = e.isPriorityTarget,
                isOffscreen = isOffscreen,
                isHeavyTank = e.kind == EnemyKind.HEAVY || e.kind.isBoss,
                isArtillery = e.kind == EnemyKind.MORTAR || e.kind == EnemyKind.ROCKETEER
            )
        }
        for (p in pickups) {
            blips += MinimapBlip(
                nx = p.x / worldWidth,
                ny = p.y / worldHeight,
                isPickup = true
            )
        }
        val isSandboxMode = currentStage.missionType == MissionType.SANDBOX ||
            !currentStageVisualConfig.autoSpawnEnemies ||
            currentStage.isEmptySandboxMap
        val activeEnemyCount = enemies.size
        val pendingQueueCount = stage1PendingSpawns.size
        val timeRemaining = if (isSandboxMode) 0f else (stageDurationSeconds - stageElapsedSeconds).coerceAtLeast(0f)
        val waitingForNext = !isSandboxMode && currentWaveNumber < 4 && enemiesToSpawnInWave <= 0 && pendingQueueCount == 0 && enemies.isEmpty()
        val nextWaveIn = if (!isSandboxMode && currentWaveNumber < 4) {
            (waveTriggerTimes[currentWaveNumber] - stageElapsedSeconds).coerceAtLeast(0f)
        } else 0f
        var futureWavesRemaining = 0
        if (!isSandboxMode) {
            for (wIdx in currentWaveNumber.coerceAtLeast(0) until 4) {
                futureWavesRemaining += waveEnemyCounts[wIdx]
            }
        }
        val waveEnemiesLeft = if (isSandboxMode) activeEnemyCount else (activeEnemyCount + enemiesToSpawnInWave + pendingQueueCount).coerceAtLeast(0)
        val stageEnemiesLeft = if (isSandboxMode) activeEnemyCount else (waveEnemiesLeft + futureWavesRemaining).coerceAtLeast(0)
        val totalStageQuota = if (isSandboxMode) 0 else waveEnemyCounts.sum()
        val currentWaveCap = if (isSandboxMode) 0 else waveEnemyCounts[(currentWaveNumber - 1).coerceIn(0, 3)]

        val mType = currentStage.missionType
        val mTitle = mType.title
        val (mPrompt, mProgText, mProgRatio) = when (mType) {
            MissionType.SANDBOX -> {
                val sb = sandboxExploration
                if (sb != null) {
                    Triple(
                        "Explore five distinct regions across the open frontier",
                        "${sb.activeAreaName} • ${sb.discoveredCount}/${sb.totalCount} DISCOVERED",
                        (sb.discoveredCount.toFloat() / sb.totalCount.coerceAtLeast(1)).coerceIn(0f, 1f)
                    )
                } else {
                    Triple(
                        "Open test arena — free movement & playtesting",
                        "SANDBOX • NO AUTO-ENEMIES",
                        0f
                    )
                }
            }
            MissionType.ELIMINATION -> {
                val def = kills.coerceAtMost(totalStageQuota)
                Triple(
                    "Eliminate all hostile forces across all 4 waves",
                    "$def / $totalStageQuota ELIMINATED",
                    (def.toFloat() / totalStageQuota.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                )
            }
            MissionType.HOLDOUT -> {
                Triple(
                    "Hold perimeter against rapid assaults with rationed supply",
                    "W$currentWaveNumber/4 DEFENDED • $waveEnemiesLeft LEFT",
                    (currentWaveNumber.toFloat() / 4f).coerceIn(0f, 1f)
                )
            }
            MissionType.PRIORITY_TARGET -> {
                val hvtLeft = (hvtTargetCount - hvtKills).coerceAtLeast(0)
                Triple(
                    "Eliminate $hvtTargetCount designated field commanders",
                    "$hvtKills / $hvtTargetCount HVTs NEUTRALIZED ($hvtLeft REMAINING)",
                    (hvtKills.toFloat() / hvtTargetCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                )
            }
            MissionType.SURVIVAL -> {
                val timeRatio = (stageElapsedSeconds / stageDurationSeconds.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val secsLeft = timeRemaining.toInt().coerceAtLeast(0)
                val mm = (secsLeft / 60).toString().padStart(2, '0')
                val ss = (secsLeft % 60).toString().padStart(2, '0')
                Triple(
                    "Withstand onslaught until extraction timer reaches 00:00",
                    "$mm:$ss UNTIL EXTRACTION",
                    timeRatio
                )
            }
            MissionType.BOSS_HUNT -> {
                if (activeBoss != null) {
                    val bossHpPercent = ((activeBoss.hp / activeBoss.maxHp) * 100f).toInt().coerceIn(0, 100)
                    Triple(
                        "Defeat Level ${currentStage.bossLevel} Command Titan",
                        "${activeBoss.kind.displayName} HP: $bossHpPercent%",
                        (1f - activeBoss.hp / activeBoss.maxHp).coerceIn(0f, 1f)
                    )
                } else if (currentWaveNumber < 4) {
                    Triple(
                        "Defeat Level ${currentStage.bossLevel} Command Titan (Wave 4)",
                        "TITAN DEPLOYMENT IN WAVE 4",
                        (currentWaveNumber.toFloat() / 4f).coerceIn(0f, 1f)
                    )
                } else {
                    Triple(
                        "Eliminate remaining hostile battlegroup",
                        "$stageEnemiesLeft HOSTILES REMAINING",
                        ((totalStageQuota - stageEnemiesLeft).toFloat() / totalStageQuota.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    )
                }
            }
        }

        return HudSnapshot(
            hp = player.hp,
            maxHp = player.maxHp,
            shield = player.shield,
            maxShield = player.maxShield,
            score = score,
            bestScore = bestScore,
            wave = currentWaveNumber,
            enemiesRemaining = activeEnemyCount,
            kills = kills,
            combo = combo,
            maxCombo = maxCombo,
            comboProgress = (comboTimer / maxComboTime).coerceIn(0f, 1f),
            weapon = player.weapon,
            ammo = player.currentAmmo(),
            maxAmmo = armoryState.effectiveMagSize(player.weapon),
            isReloading = player.reloadTimer > 0f,
            reloadProgress = if (player.reloadTimer > 0f) {
                (1f - player.reloadTimer / armoryState.effectiveReloadTime(player.weapon)).coerceIn(0f, 1f)
            } else 0f,
            reloadRemainingSeconds = player.reloadTimer.coerceAtLeast(0f),
            grenades = player.grenades,
            dashReadyRatio = (1f - player.dashCooldown / armoryState.dashCooldownSeconds()).coerceIn(0f, 1f),
            overchargeRatio = (player.overchargeTimer / 8.0f).coerceIn(0f, 1f),
            accuracyPercent = acc,
            hasTargetLock = lockedEnemyId != null,
            chapterNumber = currentStage.chapterNumber,
            chapterTitle = currentChapter.title,
            stageNumber = currentStage.stageNumber,
            stageName = currentStage.stageName,
            stageLocation = currentStage.location,
            stageBriefing = currentStage.storyBriefing,
            chapterEndingTransmission = currentChapter.endingTransmission,
            nextChapterHint = currentChapter.nextChapterHint,
            mapThemeDisplayName = currentStage.mapTheme.displayName,
            isBossStage = currentStage.isBossStage,
            bossLevel = currentStage.bossLevel,
            activeBossName = activeBoss?.let { currentStage.bossName.ifBlank { it.kind.displayName } },
            activeBossLevel = activeBoss?.kind?.bossLevel ?: 0,
            activeBossHpRatio = activeBoss?.let { (it.hp / it.maxHp).coerceIn(0f, 1f) } ?: 0f,
            stageTotalEnemies = totalStageQuota,
            stageDefeatedEnemies = if (isSandboxMode) kills else kills.coerceAtMost(totalStageQuota),
            currentWaveNumber = if (isSandboxMode) 0 else currentWaveNumber,
            totalWaves = if (isSandboxMode) 0 else 4,
            waveEnemiesEntered = if (isSandboxMode) 0 else waveSpawnedCount(currentWaveNumber),
            waveEnemyCap = currentWaveCap,
            waveEnemiesRemaining = waveEnemiesLeft,
            stageEnemiesRemaining = stageEnemiesLeft,
            stageElapsedSeconds = if (isSandboxMode) stageElapsedSeconds.coerceAtLeast(0f) else stageElapsedSeconds.coerceIn(0f, stageDurationSeconds),
            stageTimeRemainingSeconds = timeRemaining,
            stageDurationSeconds = if (isSandboxMode) 0f else stageDurationSeconds,
            waitingForNextWave = waitingForNext,
            nextWaveInSeconds = nextWaveIn,
            failureReason = failureReason,
            earnedStars = earnedStars,
            hpPercentLeft = ((player.hp / player.maxHp) * 100f).toInt().coerceIn(0, 100),
            isChapterFinale = currentStage.isChapterFinale,
            hasNextStage = CampaignData.nextStage(currentStage) != null,
            waveBannerText = waveBannerText,
            waveBannerAlpha = (waveBannerTimer / 0.8f).coerceIn(0f, 1f),
            isNewBest = isNewBest,
            playerNormX = player.x / worldWidth,
            playerNormY = player.y / worldHeight,
            playerAimAngle = player.aimAngle,
            playerBodyAngle = player.bodyAngle,
            cameraViewNormLeft = viewNormL,
            cameraViewNormTop = viewNormT,
            cameraViewNormRight = viewNormR,
            cameraViewNormBottom = viewNormB,
            worldWidth = worldWidth,
            worldHeight = worldHeight,
            viewportWorldWidth = (halfW * 2f).coerceAtLeast(1f),
            viewportWorldHeight = (halfH * 2f).coerceAtLeast(1f),
            localMinimapSpanMultiplier = localMinimapSpanMultiplier,
            minimapBlips = blips,
            minimapFloors = mapFloorZones.map {
                MinimapRect(
                    nx = (it.x / worldWidth).coerceIn(0f, 1f),
                    ny = (it.y / worldHeight).coerceIn(0f, 1f),
                    nw = (it.w / worldWidth).coerceIn(0f, 1f),
                    nh = (it.h / worldHeight).coerceIn(0f, 1f)
                )
            },
            minimapLanes = mapLanes.map {
                MinimapRect(
                    nx = (it.x / worldWidth).coerceIn(0f, 1f),
                    ny = (it.y / worldHeight).coerceIn(0f, 1f),
                    nw = (it.w / worldWidth).coerceIn(0f, 1f),
                    nh = (it.h / worldHeight).coerceIn(0f, 1f)
                )
            },
            minimapObstacles = obstacles.asSequence()
                .filter { !it.destructible && it.kind != ObstacleKind.SANDBAG }
                .take(40)
                .map {
                    MinimapRect(
                        nx = (it.x / worldWidth).coerceIn(0f, 1f),
                        ny = (it.y / worldHeight).coerceIn(0f, 1f),
                        nw = (it.w / worldWidth).coerceIn(0f, 1f),
                        nh = (it.h / worldHeight).coerceIn(0f, 1f)
                    )
                }.toList(),
            credits = armoryState.credits,
            gems = armoryState.gems,
            earnedCredits = earnedCredits,
            earnedXp = earnedXp,
            earnedGems = earnedGems,
            playerLevel = armoryState.playerLevel,
            levelsGained = runLevelsGained,
            combatPower = armoryState.combatPower(),
            earnedGearCount = earnedGearDrops.values.sum(),
            reserveMedPacks = activeReserveMedPacks,
            armorMitigationPercent = kotlin.math.round(armoryState.damageMitigation() * 100f).toInt(),
            isPlayerDying = isPlayerDying,
            isPlayerCelebrating = isPlayerCelebrating,
            missionType = mType,
            missionTitle = mTitle,
            missionObjectivePrompt = mPrompt,
            missionProgressText = mProgText,
            missionProgressRatio = mProgRatio,
            hvtKilledCount = hvtKills,
            hvtTargetCount = hvtTargetCount,
            hvtRemainingCount = (hvtTargetCount - hvtKills).coerceAtLeast(0),
            stage1Exploration = stage1Exploration?.toHudSnapshot(worldWidth, worldHeight),
            sandboxExploration = sandboxExploration?.toHudSnapshot(),
            cosmeticPreviewWeapon = if (isSandboxMode) sandboxCosmeticWeapon else null,
            frameTick = frameTick
        )
    }
}
