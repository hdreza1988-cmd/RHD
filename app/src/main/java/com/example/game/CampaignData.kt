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
    val index: Int, // 0..9
    val number: Int, // 1..10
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
    val globalIndex: Int, // 0..149
    val chapterIndex: Int, // 0..9
    val chapterNumber: Int, // 1..10
    val stageNumber: Int, // 1..15
    val totalEnemies: Int,
    val bossCount: Int,
    val bossLevel: Int = 0, // 0 none, 1 at stage 5, 2 at stage 10, 3 at stage 15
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
    val bossEncounterBrief: String = ""
) {
    val isBossStage: Boolean get() = bossLevel > 0
    val isChapterFinale: Boolean get() = stageNumber == CampaignData.STAGES_PER_CHAPTER
    fun waveEnemyCounts(): IntArray =
        DifficultyProgression.waveEnemyCountsForStage(globalIndex, chapterIndex, bossLevel)
}

object CampaignData {
    const val CHAPTER_COUNT = 10
    const val STAGES_PER_CHAPTER = 15
    const val TOTAL_STAGES = CHAPTER_COUNT * STAGES_PER_CHAPTER // 150
    const val WAVES_PER_STAGE = DifficultyProgression.WAVES_PER_STAGE
    const val MAX_ACTIVE_ENEMIES_CAP = DifficultyProgression.MAX_ACTIVE_ENEMIES_HARD_CAP

    private data class ChapterPalette(
        val accent: Color,
        val topTint: Color,
        val bottomTint: Color,
        val sunColor: Color,
        val theme: StageMapTheme
    )

    private val palettes = listOf(
        ChapterPalette(Color(0xFFF59E0B), Color(0x1FF59E0B), Color(0x1814202B), Color(0x1EFFE0A3), StageMapTheme.DESERT_MILITARY),
        ChapterPalette(Color(0xFF34D399), Color(0x28065F46), Color(0x2C052E16), Color(0x206EE7B7), StageMapTheme.ALIEN_JUNGLE),
        ChapterPalette(Color(0xFFEA580C), Color(0x267C2D12), Color(0x281E1A18), Color(0x1FFDBA74), StageMapTheme.INDUSTRIAL_COMPLEX),
        ChapterPalette(Color(0xFF38BDF8), Color(0x280C4A6E), Color(0x240F172A), Color(0x20E0F2FE), StageMapTheme.ARCTIC_RESEARCH),
        ChapterPalette(Color(0xFFD6D3D1), Color(0x2844403C), Color(0x2C1C1917), Color(0x1AF5F5F4), StageMapTheme.RUINED_CITY),
        ChapterPalette(Color(0xFF22D3EE), Color(0x2C083344), Color(0x2E0B141D), Color(0x1E67E8F9), StageMapTheme.SECRET_LABORATORY),
        ChapterPalette(Color(0xFFFB923C), Color(0x2A9A3412), Color(0x282E180D), Color(0x22FED7AA), StageMapTheme.DESERT_FRONTIER),
        ChapterPalette(Color(0xFF93C5FD), Color(0x301E293B), Color(0x320F172A), Color(0x1ACBD5E1), StageMapTheme.MOUNTAIN_FORTRESS),
        ChapterPalette(Color(0xFFA78BFA), Color(0x324C1D95), Color(0x340E0B1D), Color(0x1EC4B5FD), StageMapTheme.ALIEN_DOMINION),
        ChapterPalette(Color(0xFFFB7185), Color(0x34881337), Color(0x3809060E), Color(0x20FDA4AF), StageMapTheme.ALIEN_MOTHERSHIP)
    )

    val chapters: List<ChapterSpec> = List(CHAPTER_COUNT) { chIdx ->
        val p = palettes[chIdx]
        val story = CampaignStoryCatalog.chapters[chIdx]
        val chNum = chIdx + 1
        val theme = p.theme
        val stages = List(STAGES_PER_CHAPTER) { stIdx ->
            val stNum = stIdx + 1
            val globalIdx = chIdx * STAGES_PER_CHAPTER + stIdx
            val bossLevel = when (stNum) {
                5 -> 1
                10 -> 2
                15 -> 3
                else -> 0
            }
            val bossCount = if (bossLevel > 0) 1 else 0
            val bossName = if (bossLevel > 0) story.bossNames[bossLevel - 1] else ""
            val bossBrief = if (bossLevel > 0) story.bossEncounterBriefs[bossLevel - 1] else ""
            val totalEnemies = DifficultyProgression.totalEnemiesForStage(globalIdx, chIdx, bossLevel)
            val hpScale = DifficultyProgression.stageHpScale(globalIdx)
            val dmgScale = DifficultyProgression.stageDmgScale(globalIdx)
            val spawnInterval = DifficultyProgression.stageSpawnInterval(globalIdx)
            val maxActive = DifficultyProgression.stageMaxActiveEnemies(globalIdx)

            StageSpec(
                globalIndex = globalIdx,
                chapterIndex = chIdx,
                chapterNumber = chNum,
                stageNumber = stNum,
                totalEnemies = totalEnemies,
                bossCount = bossCount,
                bossLevel = bossLevel,
                enemyHpScale = hpScale,
                enemyDmgScale = dmgScale,
                spawnInterval = spawnInterval,
                maxActiveEnemies = maxActive,
                allowHeavy = DifficultyProgression.allowHeavyForStage(chNum, stNum),
                allowMortar = DifficultyProgression.allowMortarForStage(chNum, stNum),
                flankerWeight = (0.14f + chIdx * 0.02f).coerceAtMost(0.32f),
                rewardScore = 500 + chIdx * 250 + stNum * 60 + bossLevel * 450,
                mapTheme = theme,
                mapBackgroundRes = theme.backgroundRes,
                mapSeed = 10007L + globalIdx * 7919L,
                mapCode = "M-${chNum.toString().padStart(2, '0')}${stNum.toString().padStart(2, '0')}",
                missionType = DifficultyProgression.resolveMissionType(stNum),
                hvtTargetCount = DifficultyProgression.resolveHvtTargetCount(stNum),
                stageName = story.stageNames[stIdx],
                location = story.locations[stIdx],
                storyBriefing = story.stageBriefings[stIdx],
                missionObjective = story.stageObjectives[stIdx],
                bossName = bossName,
                bossEncounterBrief = bossBrief
            )
        }
        ChapterSpec(
            index = chIdx,
            number = chNum,
            code = "CH-${chNum.toString().padStart(2, '0')}",
            title = story.title,
            theaterBrief = story.theaterBrief,
            environmentSummary = story.environmentSummary,
            storyArc = story.storyArc,
            endingTransmission = story.endingTransmission,
            nextChapterHint = story.nextChapterHint,
            bossNames = story.bossNames,
            accentColor = p.accent,
            atmosphereTop = p.topTint,
            atmosphereBottom = p.bottomTint,
            sunShaftColor = p.sunColor,
            primaryMapTheme = theme,
            mapBackgroundRes = theme.backgroundRes,
            stages = stages
        )
    }

    val allStages: List<StageSpec> = chapters.flatMap { it.stages }

    fun getStage(globalIndex: Int): StageSpec =
        allStages[globalIndex.coerceIn(0, TOTAL_STAGES - 1)]

    fun getChapter(chapterIndex: Int): ChapterSpec =
        chapters[chapterIndex.coerceIn(0, CHAPTER_COUNT - 1)]

    fun nextStage(current: StageSpec): StageSpec? {
        val next = current.globalIndex + 1
        return if (next < TOTAL_STAGES) allStages[next] else null
    }
}
