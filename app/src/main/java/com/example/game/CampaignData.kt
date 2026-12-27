package com.example.game

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.R

enum class StageMapTheme(
    val displayName: String,
    @DrawableRes val backgroundRes: Int,
    val groundTint: Color,
    val accentHint: Color,
    val baseGroundArgb: Int,
    val borderArgb: Int,
    val lanePrimaryArgb: Int,
    val laneEdgeArgb: Int,
    val padSurfaceArgb: Int
) {
    SANDBOX_NEUTRAL(
        displayName = "SANDBOX LAB",
        backgroundRes = R.drawable.img_map_industrial_depot_1797720043175,
        groundTint = Color(0x0E0E1318),
        accentHint = Color(0xFF64B5F6),
        baseGroundArgb = 0xFF3A414A.toInt(),
        borderArgb = 0xFF1A2128.toInt(),
        lanePrimaryArgb = 0xFF323942.toInt(),
        laneEdgeArgb = 0xFF4B5663.toInt(),
        padSurfaceArgb = 0xFF424B56.toInt()
    ),
    DESERT_MILITARY(
        displayName = "DESERT OUTPOST",
        backgroundRes = R.drawable.img_map_desert_canyon_1797720029375,
        groundTint = Color(0x1818120B),
        accentHint = Color(0xFFD99A3B),
        baseGroundArgb = 0xFF6B5944.toInt(),
        borderArgb = 0xFF2B241B.toInt(),
        lanePrimaryArgb = 0xFF2A2C30.toInt(),
        laneEdgeArgb = 0xFF4D4942.toInt(),
        padSurfaceArgb = 0xFF47443E.toInt()
    ),
    ALIEN_JUNGLE(
        displayName = "ALIEN JUNGLE",
        backgroundRes = R.drawable.img_map_desert_canyon_1797720029375,
        groundTint = Color(0x1A061810),
        accentHint = Color(0xFF34D399),
        baseGroundArgb = 0xFF16261D.toInt(),
        borderArgb = 0xFF0A140E.toInt(),
        lanePrimaryArgb = 0xFF1F1C15.toInt(),
        laneEdgeArgb = 0xFF234733.toInt(),
        padSurfaceArgb = 0xFF1E2E24.toInt()
    ),
    INDUSTRIAL_COMPLEX(
        displayName = "IRON FOUNDRY",
        backgroundRes = R.drawable.img_map_industrial_depot_1797720043175,
        groundTint = Color(0x1818120E),
        accentHint = Color(0xFFEA580C),
        baseGroundArgb = 0xFF262321.toInt(),
        borderArgb = 0xFF12100F.toInt(),
        lanePrimaryArgb = 0xFF1A1B1E.toInt(),
        laneEdgeArgb = 0xFF633519.toInt(),
        padSurfaceArgb = 0xFF32302E.toInt()
    ),
    ARCTIC_RESEARCH(
        displayName = "ARCTIC FACILITY",
        backgroundRes = R.drawable.img_map_radar_summit_1797720063485,
        groundTint = Color(0x1A0D1A26),
        accentHint = Color(0xFF38BDF8),
        baseGroundArgb = 0xFF687E8F.toInt(),
        borderArgb = 0xFF283947.toInt(),
        lanePrimaryArgb = 0xFF2B3B48.toInt(),
        laneEdgeArgb = 0xFF53758F.toInt(),
        padSurfaceArgb = 0xFF435563.toInt()
    ),
    RUINED_CITY(
        displayName = "RUINED CAPITAL",
        backgroundRes = R.drawable.img_map_industrial_depot_1797720043175,
        groundTint = Color(0x1A151412),
        accentHint = Color(0xFFA8A29E),
        baseGroundArgb = 0xFF33312E.toInt(),
        borderArgb = 0xFF171615.toInt(),
        lanePrimaryArgb = 0xFF202225.toInt(),
        laneEdgeArgb = 0xFF4A4742.toInt(),
        padSurfaceArgb = 0xFF3D3B37.toInt()
    ),
    SECRET_LABORATORY(
        displayName = "BLACK-SITE LAB",
        backgroundRes = R.drawable.img_map_radar_summit_1797720063485,
        groundTint = Color(0x18071620),
        accentHint = Color(0xFF22D3EE),
        baseGroundArgb = 0xFF19242D.toInt(),
        borderArgb = 0xFF0C1217.toInt(),
        lanePrimaryArgb = 0xFF21313D.toInt(),
        laneEdgeArgb = 0xFF0D7496.toInt(),
        padSurfaceArgb = 0xFF253540.toInt()
    ),
    DESERT_FRONTIER(
        displayName = "CANYON FRONTIER",
        backgroundRes = R.drawable.img_rhd_hero_1797702205540,
        groundTint = Color(0x1A201008),
        accentHint = Color(0xFFD97736),
        baseGroundArgb = 0xFF5E3B28.toInt(),
        borderArgb = 0xFF2B180E.toInt(),
        lanePrimaryArgb = 0xFF3A2519.toInt(),
        laneEdgeArgb = 0xFF5E3D28.toInt(),
        padSurfaceArgb = 0xFF4A3123.toInt()
    ),
    MOUNTAIN_FORTRESS(
        displayName = "SUMMIT CITADEL",
        backgroundRes = R.drawable.img_map_radar_summit_1797720063485,
        groundTint = Color(0x180E141D),
        accentHint = Color(0xFF7FA9D6),
        baseGroundArgb = 0xFF2A313B.toInt(),
        borderArgb = 0xFF12171E.toInt(),
        lanePrimaryArgb = 0xFF1E242D.toInt(),
        laneEdgeArgb = 0xFF465263.toInt(),
        padSurfaceArgb = 0xFF343C47.toInt()
    ),
    ALIEN_DOMINION(
        displayName = "ALIEN DOMINION",
        backgroundRes = R.drawable.img_map_apex_citadel_1797720076173,
        groundTint = Color(0x1C0E081F),
        accentHint = Color(0xFFA78BFA),
        baseGroundArgb = 0xFF161326.toInt(),
        borderArgb = 0xFF0A0814.toInt(),
        lanePrimaryArgb = 0xFF1F1A36.toInt(),
        laneEdgeArgb = 0xFF2B6EA6.toInt(),
        padSurfaceArgb = 0xFF221D38.toInt()
    ),
    ALIEN_MOTHERSHIP(
        displayName = "MOTHERSHIP CORE",
        backgroundRes = R.drawable.img_map_apex_citadel_1797720076173,
        groundTint = Color(0x1C18070D),
        accentHint = Color(0xFFE0526E),
        baseGroundArgb = 0xFF140F1A.toInt(),
        borderArgb = 0xFF08060C.toInt(),
        lanePrimaryArgb = 0xFF241626.toInt(),
        laneEdgeArgb = 0xFFA62946.toInt(),
        padSurfaceArgb = 0xFF261829.toInt()
    )
}

@Immutable
data class ChapterSpec(
    val index: Int,
    val number: Int,
    val code: String,
    val title: String,
    val theaterBrief: String,
    val environmentSummary: String,
    val storyArc: String,
    val endingTransmission: String,
    val nextChapterHint: String,
    val bossNames: List<String>,
    val accentColor: Color,
    val atmosphereTop: Color,
    val atmosphereBottom: Color,
    val sunShaftColor: Color,
    val primaryMapTheme: StageMapTheme,
    @DrawableRes val mapBackgroundRes: Int,
    val stages: List<StageSpec>
)

enum class MissionType(
    val title: String,
    val shortLabel: String,
    val objectiveDescription: String,
    val tacticalTag: String
) {
    SANDBOX(
        title = "SANDBOX LAB",
        shortLabel = "SANDBOX",
        objectiveDescription = "Open playtest arena for movement, camera, controls, and combat tuning.",
        tacticalTag = "LAB"
    ),
    ELIMINATION(
        title = "SECTOR SWEEP",
        shortLabel = "SWEEP",
        objectiveDescription = "Eliminate all hostile forces across all combat waves.",
        tacticalTag = "ELIM"
    ),
    HOLDOUT(
        title = "PERIMETER HOLDOUT",
        shortLabel = "HOLDOUT",
        objectiveDescription = "Hold the defensive line against rapid assaults with rationed supply.",
        tacticalTag = "HOLD"
    ),
    PRIORITY_TARGET(
        title = "HIGH-VALUE TARGET",
        shortLabel = "HVT",
        objectiveDescription = "Neutralize designated field commanders before operational extraction.",
        tacticalTag = "HVT"
    ),
    SURVIVAL(
        title = "EXTRACTION SURVIVAL",
        shortLabel = "SURVIVE",
        objectiveDescription = "Withstand continuous onslaught until extraction clock reaches zero.",
        tacticalTag = "SURV"
    ),
    BOSS_HUNT(
        title = "APEX BOSS HUNT",
        shortLabel = "BOSS",
        objectiveDescription = "Terminate the armored command titan and eliminate escort battlegroups.",
        tacticalTag = "BOSS"
    )
}

@Immutable
data class StageSpec(
    val globalIndex: Int,
    val chapterIndex: Int,
    val chapterNumber: Int,
    val stageNumber: Int,
    val totalEnemies: Int,
    val bossCount: Int,
    val bossLevel: Int = 0,
    val enemyHpScale: Float,
    val enemyDmgScale: Float,
    val spawnInterval: Float,
    val maxActiveEnemies: Int,
    val allowHeavy: Boolean,
    val allowMortar: Boolean,
    val flankerWeight: Float,
    val rewardScore: Int,
    val mapTheme: StageMapTheme,
    @DrawableRes val mapBackgroundRes: Int,
    val mapSeed: Long,
    val mapCode: String,
    val missionType: MissionType = MissionType.ELIMINATION,
    val hvtTargetCount: Int = 0,
    val stageName: String = "",
    val location: String = "",
    val storyBriefing: String = "",
    val missionObjective: String = "",
    val bossName: String = "",
    val bossEncounterBrief: String = "",
    val isEmptySandboxMap: Boolean = false,
    val autoSpawnEnemies: Boolean = true,
    val autoCompleteWhenCleared: Boolean = true,
    val hasExplorationSectors: Boolean = false,
    val waveCount: Int = DifficultyProgression.WAVES_PER_STAGE
) {
    val isBossStage: Boolean get() = bossLevel > 0
    val isChapterFinale: Boolean
        get() = !isEmptySandboxMap &&
            CampaignData.getChapter(chapterIndex).stages.lastOrNull()?.globalIndex == globalIndex

    fun waveEnemyCounts(): IntArray {
        if (!autoSpawnEnemies || totalEnemies <= 0 || waveCount <= 0) {
            return IntArray(DifficultyProgression.WAVES_PER_STAGE) { 0 }
        }
        return DifficultyProgression.waveEnemyCountsForStage(globalIndex, chapterIndex, bossLevel)
    }
}

/**
 * Expandable campaign registry initialized as a clean single-stage development foundation:
 * Chapter 1 — Stage 1 ("Sandbox Lab").
 *
 * Future chapters and stages can be appended sequentially via [appendStage] or [registerChapter]
 * with zero hardcoded 10-chapter or 150-stage limits. New stages inherit
 * [StageVisualDefaults.DEFAULT] automatically unless overridden explicitly.
 */
object CampaignData {
    const val WAVES_PER_STAGE = DifficultyProgression.WAVES_PER_STAGE
    const val MAX_ACTIVE_ENEMIES_CAP = DifficultyProgression.MAX_ACTIVE_ENEMIES_HARD_CAP
    const val DEFAULT_SANDBOX_WORLD_WIDTH = SandboxWorldConfig.DEFAULT_WIDTH
    const val DEFAULT_SANDBOX_WORLD_HEIGHT = SandboxWorldConfig.DEFAULT_HEIGHT

    private val mutableChapters: MutableList<ChapterSpec> = mutableListOf(buildDefaultChapter1())

    @Volatile
    private var cachedChapters: List<ChapterSpec> = mutableChapters.toList()

    @Volatile
    private var cachedAllStages: List<StageSpec> = cachedChapters.flatMap { it.stages }

    val chapters: List<ChapterSpec> get() = cachedChapters
    val allStages: List<StageSpec> get() = cachedAllStages

    val CHAPTER_COUNT: Int get() = cachedChapters.size
    val TOTAL_STAGES: Int get() = cachedAllStages.size
    val STAGES_PER_CHAPTER: Int get() = cachedChapters.firstOrNull()?.stages?.size ?: 1

    private fun refreshCaches() {
        cachedChapters = mutableChapters.toList()
        cachedAllStages = cachedChapters.flatMap { it.stages }
    }

    private fun buildDefaultChapter1(): ChapterSpec {
        val stage1 = StageSpec(
            globalIndex = 0,
            chapterIndex = 0,
            chapterNumber = 1,
            stageNumber = 1,
            totalEnemies = 0,
            bossCount = 0,
            bossLevel = 0,
            enemyHpScale = 1f,
            enemyDmgScale = 1f,
            spawnInterval = 1f,
            maxActiveEnemies = 0,
            allowHeavy = false,
            allowMortar = false,
            flankerWeight = 0f,
            rewardScore = 0,
            mapTheme = StageMapTheme.SANDBOX_NEUTRAL,
            mapBackgroundRes = StageMapTheme.SANDBOX_NEUTRAL.backgroundRes,
            mapSeed = SandboxWorldConfig.DEFAULT_SEED,
            mapCode = "LAB-01",
            missionType = MissionType.SANDBOX,
            hvtTargetCount = 0,
            stageName = "Sandbox Lab",
            location = "Frontier Exploration Basin",
            storyBriefing = "Large open 2D sandbox spanning five distinct regions and optional points of interest.",
            missionObjective = "Explore freely at your own pace — no enemies auto-spawn and no forced completion.",
            bossName = "",
            bossEncounterBrief = "",
            isEmptySandboxMap = true,
            autoSpawnEnemies = false,
            autoCompleteWhenCleared = false,
            hasExplorationSectors = false,
            waveCount = 0
        )
        return ChapterSpec(
            index = 0,
            number = 1,
            code = "CH-01",
            title = "Chapter 1",
            theaterBrief = "Single-stage exploration sandbox foundation.",
            environmentSummary = "Open 8400x5400 frontier with five distinct regions and optional discoveries.",
            storyArc = "Iterative gameplay design, movement, and exploration playtesting sandbox.",
            endingTransmission = "",
            nextChapterHint = "",
            bossNames = emptyList(),
            accentColor = Color(0xFF64B5F6),
            atmosphereTop = Color(0x1438BDF8),
            atmosphereBottom = Color(0x10111827),
            sunShaftColor = Color(0x0EE2E8F0),
            primaryMapTheme = StageMapTheme.SANDBOX_NEUTRAL,
            mapBackgroundRes = StageMapTheme.SANDBOX_NEUTRAL.backgroundRes,
            stages = listOf(stage1)
        )
    }

    /**
     * Safely resolves any stage index (including obsolete indices from older multi-chapter saves)
     * into the currently active campaign bounds.
     */
    fun sanitizeSavedStageIndex(rawIndex: Int): Int =
        rawIndex.coerceIn(0, (cachedAllStages.size - 1).coerceAtLeast(0))

    /**
     * Safely resolves any chapter index (including obsolete indices from older multi-chapter saves)
     * into the currently active campaign bounds.
     */
    fun sanitizeSavedChapterIndex(rawIndex: Int): Int =
        rawIndex.coerceIn(0, (cachedChapters.size - 1).coerceAtLeast(0))

    fun getStage(globalIndex: Int): StageSpec =
        cachedAllStages[sanitizeSavedStageIndex(globalIndex)]

    fun getChapter(chapterIndex: Int): ChapterSpec =
        cachedChapters[sanitizeSavedChapterIndex(chapterIndex)]

    fun nextStage(current: StageSpec): StageSpec? {
        val next = current.globalIndex + 1
        return cachedAllStages.getOrNull(next)
    }

    /**
     * Creates a sequential [StageSpec] inheriting standard progression defaults.
     * Optional parameters allow configuring sandbox arenas, custom themes, or combat stages.
     */
    fun createSequentialStage(
        chapterIndex: Int,
        stageNumber: Int,
        stageName: String = "Stage $stageNumber",
        location: String = "Sector $stageNumber",
        mapTheme: StageMapTheme = getChapter(chapterIndex).primaryMapTheme,
        missionType: MissionType = MissionType.ELIMINATION,
        isEmptySandboxMap: Boolean = false,
        autoSpawnEnemies: Boolean = !isEmptySandboxMap,
        autoCompleteWhenCleared: Boolean = !isEmptySandboxMap,
        hasExplorationSectors: Boolean = false,
        bossLevel: Int = 0,
        storyBriefing: String = "",
        missionObjective: String = missionType.objectiveDescription
    ): StageSpec {
        val globalIdx = cachedAllStages.size
        val chNum = chapterIndex + 1
        val totalEnemies = if (autoSpawnEnemies) {
            DifficultyProgression.totalEnemiesForStage(globalIdx, chapterIndex, bossLevel)
        } else {
            0
        }
        return StageSpec(
            globalIndex = globalIdx,
            chapterIndex = chapterIndex,
            chapterNumber = chNum,
            stageNumber = stageNumber,
            totalEnemies = totalEnemies,
            bossCount = if (bossLevel > 0 && autoSpawnEnemies) 1 else 0,
            bossLevel = if (autoSpawnEnemies) bossLevel else 0,
            enemyHpScale = DifficultyProgression.stageHpScale(globalIdx),
            enemyDmgScale = DifficultyProgression.stageDmgScale(globalIdx),
            spawnInterval = DifficultyProgression.stageSpawnInterval(globalIdx),
            maxActiveEnemies = if (autoSpawnEnemies) DifficultyProgression.stageMaxActiveEnemies(globalIdx) else 0,
            allowHeavy = autoSpawnEnemies && DifficultyProgression.allowHeavyForStage(chNum, stageNumber),
            allowMortar = autoSpawnEnemies && DifficultyProgression.allowMortarForStage(chNum, stageNumber),
            flankerWeight = if (autoSpawnEnemies) (0.14f + chapterIndex * 0.02f).coerceAtMost(0.32f) else 0f,
            rewardScore = if (autoSpawnEnemies) 500 + chapterIndex * 250 + stageNumber * 60 + bossLevel * 450 else 0,
            mapTheme = mapTheme,
            mapBackgroundRes = mapTheme.backgroundRes,
            mapSeed = 10007L + globalIdx * 7919L,
            mapCode = "M-${chNum.toString().padStart(2, '0')}${stageNumber.toString().padStart(2, '0')}",
            missionType = missionType,
            hvtTargetCount = if (autoSpawnEnemies) DifficultyProgression.resolveHvtTargetCount(stageNumber) else 0,
            stageName = stageName,
            location = location,
            storyBriefing = storyBriefing,
            missionObjective = missionObjective,
            isEmptySandboxMap = isEmptySandboxMap,
            autoSpawnEnemies = autoSpawnEnemies,
            autoCompleteWhenCleared = autoCompleteWhenCleared,
            hasExplorationSectors = hasExplorationSectors,
            waveCount = if (autoSpawnEnemies) WAVES_PER_STAGE else 0
        )
    }

    /**
     * Appends a new stage sequentially to an existing chapter.
     * Existing stages (including Chapter 1 — Stage 1) remain completely independent and untouched.
     */
    @Synchronized
    fun appendStage(
        chapterIndex: Int = mutableChapters.lastIndex,
        configure: (chapterIndex: Int, stageNumber: Int, globalIndex: Int) -> StageSpec
    ): StageSpec {
        val targetIdx = chapterIndex.coerceIn(0, mutableChapters.lastIndex)
        val chapter = mutableChapters[targetIdx]
        val nextStageNumber = (chapter.stages.maxOfOrNull { it.stageNumber } ?: 0) + 1
        val nextGlobalIdx = cachedAllStages.size
        val built = configure(targetIdx, nextStageNumber, nextGlobalIdx).copy(
            globalIndex = nextGlobalIdx,
            chapterIndex = targetIdx,
            chapterNumber = chapter.number,
            stageNumber = nextStageNumber
        )
        mutableChapters[targetIdx] = chapter.copy(stages = chapter.stages + built)
        refreshCaches()
        return built
    }

    /**
     * Registers a new chapter appended after all existing chapters.
     */
    @Synchronized
    fun registerChapter(
        title: String,
        theaterBrief: String = "",
        primaryMapTheme: StageMapTheme = StageMapTheme.SANDBOX_NEUTRAL,
        accentColor: Color = Color(0xFF64B5F6)
    ): ChapterSpec {
        val nextIdx = mutableChapters.size
        val chNum = nextIdx + 1
        val chapter = ChapterSpec(
            index = nextIdx,
            number = chNum,
            code = "CH-${chNum.toString().padStart(2, '0')}",
            title = title,
            theaterBrief = theaterBrief,
            environmentSummary = primaryMapTheme.displayName,
            storyArc = theaterBrief,
            endingTransmission = "",
            nextChapterHint = "",
            bossNames = emptyList(),
            accentColor = accentColor,
            atmosphereTop = accentColor.copy(alpha = 0.12f),
            atmosphereBottom = Color(0x10111827),
            sunShaftColor = Color(0x10E2E8F0),
            primaryMapTheme = primaryMapTheme,
            mapBackgroundRes = primaryMapTheme.backgroundRes,
            stages = emptyList()
        )
        mutableChapters.add(chapter)
        refreshCaches()
        return chapter
    }

    /** Restores the default single-stage foundation (primarily for deterministic unit tests). */
    @Synchronized
    fun resetToDefaultSandbox() {
        mutableChapters.clear()
        mutableChapters.add(buildDefaultChapter1())
        refreshCaches()
    }
}
