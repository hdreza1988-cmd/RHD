package com.example.game

/**
 * Shared visual & behavioral presentation configuration for every campaign stage.
 *
 * All validated improvements are promoted to [DEFAULT] so Chapter 1 — Stage 1 and every
 * future stage inherit them automatically without requiring hardcoded stage-index checks.
 *
 * Stage-specific behavior (such as Stage 1's empty sandbox lab mode, optional exploration
 * sectors, or biome overrides) is opted into explicitly via [StageVisualDefaults.registerOverride].
 */
data class StageVisualConfig(
    val cameraZoomMultiplier: Float = DEFAULT_CAMERA_ZOOM,
    val playerVisualScaleMultiplier: Float = DEFAULT_PLAYER_VISUAL_SCALE,
    val offscreenSafetyMargin: Float = DEFAULT_OFFSCREEN_SAFETY_MARGIN,
    val useUpgradedPlayerRenderer: Boolean = true,
    val useUpgradedEnemyRenderer: Boolean = true,
    val useStylizedProjectiles: Boolean = true,
    val useRestrainedActionFeedback: Boolean = true,
    val enforceOffscreenEnemySpawns: Boolean = true,
    val useMinimalHud: Boolean = true,
    val useMinimalPauseMenu: Boolean = true,
    val useMinimalControls: Boolean = true,
    val useModernVictoryOverlay: Boolean = true,
    val hasExplorationSectors: Boolean = false,
    val hasOpeningVanguardComposition: Boolean = false,
    val usesOpeningBalanceTuning: Boolean = false,
    val isEmptySandboxMap: Boolean = false,
    val autoSpawnEnemies: Boolean = true,
    val autoCompleteWhenCleared: Boolean = true,
    val environmentOverrideKey: String? = null
) {
    companion object {
        const val DEFAULT_CAMERA_ZOOM = 1.15f
        const val DEFAULT_PLAYER_VISUAL_SCALE = 1.30f
        const val DEFAULT_OFFSCREEN_SAFETY_MARGIN = 80f
        const val SANDBOX_EMPTY_KEY = "SANDBOX_EMPTY_LAB"
        const val STAGE1_DESERT_ENVIRONMENT_KEY = "CH1_STAGE_1_DESERT_OUTPOST"
    }
}

/**
 * Single source of truth resolving [StageVisualConfig] for any [StageSpec].
 *
 * Newly added stages automatically receive [DEFAULT] with no registration needed.
 * Individual stages can supply optional overrides keyed by `"chapter:stage"`.
 */
object StageVisualDefaults {
    val DEFAULT: StageVisualConfig = StageVisualConfig()

    private val stageOverrides: MutableMap<String, StageVisualConfig> = mutableMapOf(
        stageKey(chapterNumber = 1, stageNumber = 1) to DEFAULT.copy(
            hasExplorationSectors = false,
            hasOpeningVanguardComposition = false,
            usesOpeningBalanceTuning = false,
            isEmptySandboxMap = true,
            autoSpawnEnemies = false,
            autoCompleteWhenCleared = false,
            environmentOverrideKey = StageVisualConfig.SANDBOX_EMPTY_KEY
        )
    )

    fun stageKey(chapterNumber: Int, stageNumber: Int): String = "$chapterNumber:$stageNumber"

    /**
     * Resolves the effective [StageVisualConfig] for [chapterNumber] and [stageNumber].
     * Always returns [DEFAULT] when no explicit override is registered.
     */
    fun resolve(chapterNumber: Int, stageNumber: Int): StageVisualConfig =
        stageOverrides[stageKey(chapterNumber, stageNumber)] ?: DEFAULT

    /**
     * Resolves the effective [StageVisualConfig] for [stage].
     * Respects explicit [StageSpec] sandbox flags even when no manual override is registered.
     */
    fun resolve(stage: StageSpec): StageVisualConfig {
        val registered = stageOverrides[stageKey(stage.chapterNumber, stage.stageNumber)]
        if (registered != null) return registered
        if (stage.isEmptySandboxMap || !stage.autoSpawnEnemies || !stage.autoCompleteWhenCleared) {
            return DEFAULT.copy(
                isEmptySandboxMap = stage.isEmptySandboxMap,
                autoSpawnEnemies = stage.autoSpawnEnemies,
                autoCompleteWhenCleared = stage.autoCompleteWhenCleared,
                hasExplorationSectors = stage.hasExplorationSectors,
                environmentOverrideKey = if (stage.isEmptySandboxMap) {
                    StageVisualConfig.SANDBOX_EMPTY_KEY
                } else {
                    null
                }
            )
        }
        return DEFAULT
    }

    /** Registers or updates an optional override for a specific chapter/stage pair. */
    fun registerOverride(chapterNumber: Int, stageNumber: Int, config: StageVisualConfig) {
        stageOverrides[stageKey(chapterNumber, stageNumber)] = config
    }

    /** Removes a previously registered override (restoring [DEFAULT] inheritance). */
    fun clearOverride(chapterNumber: Int, stageNumber: Int) {
        stageOverrides.remove(stageKey(chapterNumber, stageNumber))
    }

    /** Read-only snapshot of registered override keys (useful for audits and tests). */
    fun overrideKeys(): Set<String> = stageOverrides.keys.toSet()

    /**
     * True when [stage] uses the clean empty top-down sandbox arena renderer.
     */
    fun usesSandboxEmptyEnvironment(stage: StageSpec): Boolean =
        stage.isEmptySandboxMap ||
            resolve(stage).let { it.isEmptySandboxMap || it.environmentOverrideKey == StageVisualConfig.SANDBOX_EMPTY_KEY }

    /**
     * True when a stage explicitly opts into the legacy desert outpost environment override.
     */
    fun usesStage1DesertEnvironment(stage: StageSpec): Boolean =
        !usesSandboxEmptyEnvironment(stage) &&
            resolve(stage).environmentOverrideKey == StageVisualConfig.STAGE1_DESERT_ENVIRONMENT_KEY
}
