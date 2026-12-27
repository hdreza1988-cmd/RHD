package com.example.game

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

internal data class ChapterLayoutBlueprint(
    val style: ObstacleStyle,
    val laneKind: MapLaneKind,
    val landmarkKind: MapLandmarkKind,
    val playerSpawnX: Float,
    val playerSpawnY: Float,
    val bossArenaX: Float,
    val bossArenaY: Float,
    val bossArenaRadius: Float,
    val lanes: List<MapLane>,
    val pads: List<ConcretePad>,
    val landmarks: List<MapLandmark>,
    val enemyCandidates: List<Pair<Float, Float>>
)

internal object ChapterMapGenerators {
    private const val W = MapBuilder.WORLD_WIDTH
    private const val H = MapBuilder.WORLD_HEIGHT

    fun styleFor(theme: StageMapTheme): ObstacleStyle = when (theme) {
        StageMapTheme.SANDBOX_NEUTRAL, StageMapTheme.DESERT_MILITARY -> ObstacleStyle.MILITARY
        StageMapTheme.ALIEN_JUNGLE -> ObstacleStyle.JUNGLE_ORGANIC
        StageMapTheme.INDUSTRIAL_COMPLEX -> ObstacleStyle.INDUSTRIAL
        StageMapTheme.ARCTIC_RESEARCH -> ObstacleStyle.ARCTIC_CRYO
        StageMapTheme.RUINED_CITY -> ObstacleStyle.RUINED_CITY
        StageMapTheme.SECRET_LABORATORY -> ObstacleStyle.SECRET_LAB
        StageMapTheme.DESERT_FRONTIER -> ObstacleStyle.FRONTIER_ROCK
        StageMapTheme.MOUNTAIN_FORTRESS -> ObstacleStyle.MOUNTAIN_STONE
        StageMapTheme.ALIEN_DOMINION -> ObstacleStyle.ALIEN_MONOLITH
        StageMapTheme.ALIEN_MOTHERSHIP -> ObstacleStyle.MOTHERSHIP_BIO
    }

    fun laneKindFor(theme: StageMapTheme): MapLaneKind = when (theme) {
        StageMapTheme.SANDBOX_NEUTRAL, StageMapTheme.DESERT_MILITARY -> MapLaneKind.ASPHALT_ROAD
        StageMapTheme.ALIEN_JUNGLE -> MapLaneKind.ROOT_PATH
        StageMapTheme.INDUSTRIAL_COMPLEX -> MapLaneKind.RAIL_TRACK
        StageMapTheme.ARCTIC_RESEARCH -> MapLaneKind.ICE_FISSURE
        StageMapTheme.RUINED_CITY -> MapLaneKind.RUINED_AVENUE
        StageMapTheme.SECRET_LABORATORY -> MapLaneKind.LAB_CORRIDOR
        StageMapTheme.DESERT_FRONTIER -> MapLaneKind.CANYON_TRACK
        StageMapTheme.MOUNTAIN_FORTRESS -> MapLaneKind.STONE_CAUSEWAY
        StageMapTheme.ALIEN_DOMINION -> MapLaneKind.NEURAL_BRIDGE
        StageMapTheme.ALIEN_MOTHERSHIP -> MapLaneKind.PLASMA_ARTERY
    }

    fun landmarkKindFor(theme: StageMapTheme): MapLandmarkKind = when (theme) {
        StageMapTheme.SANDBOX_NEUTRAL, StageMapTheme.DESERT_MILITARY -> MapLandmarkKind.HELIPAD
        StageMapTheme.ALIEN_JUNGLE -> MapLandmarkKind.BIO_NEXUS
        StageMapTheme.INDUSTRIAL_COMPLEX -> MapLandmarkKind.FOUNDRY_FURNACE
        StageMapTheme.ARCTIC_RESEARCH -> MapLandmarkKind.CRYO_RING
        StageMapTheme.RUINED_CITY -> MapLandmarkKind.SUBWAY_PLAZA
        StageMapTheme.SECRET_LABORATORY -> MapLandmarkKind.REACTOR_CORE
        StageMapTheme.DESERT_FRONTIER -> MapLandmarkKind.CANYON_CRATER
        StageMapTheme.MOUNTAIN_FORTRESS -> MapLandmarkKind.RADAR_ARRAY
        StageMapTheme.ALIEN_DOMINION -> MapLandmarkKind.MONOLITH_DAIS
        StageMapTheme.ALIEN_MOTHERSHIP -> MapLandmarkKind.MOTHERSHIP_CORE
    }

    fun createBlueprint(stage: StageSpec, rng: Random): ChapterLayoutBlueprint {
        val theme = stage.mapTheme
        val style = styleFor(theme)
        val laneKind = laneKindFor(theme)
        val landmarkKind = landmarkKindFor(theme)
        val stIdx = stage.stageNumber - 1
        val sub = stIdx % 5
        val tier = stIdx / 5 // 0, 1, 2
        val jx = { rng.nextFloat() * 140f - 70f }
        val jy = { rng.nextFloat() * 110f - 55f }

        // Each chapter builds genuinely different lane topology, spawn position, pad placement, and boss arena
        return when (theme) {
            StageMapTheme.SANDBOX_NEUTRAL -> ChapterLayoutBlueprint(
                style = style,
                laneKind = laneKind,
                landmarkKind = landmarkKind,
                playerSpawnX = CampaignData.DEFAULT_SANDBOX_WORLD_WIDTH * 0.5f,
                playerSpawnY = CampaignData.DEFAULT_SANDBOX_WORLD_HEIGHT * 0.5f,
                bossArenaX = CampaignData.DEFAULT_SANDBOX_WORLD_WIDTH * 0.5f,
                bossArenaY = CampaignData.DEFAULT_SANDBOX_WORLD_HEIGHT * 0.5f,
                bossArenaRadius = 0f,
                lanes = emptyList(),
                pads = emptyList(),
                landmarks = emptyList(),
                enemyCandidates = emptyList()
            )
            StageMapTheme.DESERT_MILITARY -> {
                // Classic outpost compound: Stage 1 opens cleanly at central helipad staging hub; other stages shift crossroads
                val hY = if (stage.stageNumber == 1) 1420f else (1380f + (sub - 2) * 110f + jy()).coerceIn(960f, 1920f)
                val vX = if (stage.stageNumber == 1) 2020f else (2000f + (tier - 1) * 240f + jx()).coerceIn(1420f, 2680f)
                val spawnX = vX + 80f
                val spawnY = hY + 80f
                val bossX = if (spawnX < W * 0.5f) W - 1120f else 1120f
                val bossY = hY + 80f
                ChapterLayoutBlueprint(
                    style, laneKind, landmarkKind,
                    spawnX, spawnY, bossX, bossY, 340f,
                    lanes = listOf(
                        MapLane(0f, hY, W, 160f, laneKind, true),
                        MapLane(vX, 0f, 160f, H, laneKind, false)
                    ),
                    pads = when (sub) {
                        0 -> listOf(
                            ConcretePad(340f + jx(), 280f + jy(), 760f, 540f),
                            ConcretePad(3040f + jx(), 310f + jy(), 780f, 540f),
                            ConcretePad(360f + jx(), 2080f + jy(), 880f, 520f),
                            ConcretePad(2860f + jx(), 2040f + jy(), 860f, 520f)
                        )
                        1 -> listOf(
                            ConcretePad(320f, 960f + jy(), 660f, 880f),
                            ConcretePad(3200f, 960f + jy(), 660f, 880f),
                            ConcretePad(1580f + jx(), 260f, 980f, 520f)
                        )
                        2 -> listOf(
                            ConcretePad(420f + jx(), 320f, 900f, 600f),
                            ConcretePad(2840f + jx(), 2040f, 900f, 600f),
                            ConcretePad(1120f, 1860f + jy(), 680f, 440f),
                            ConcretePad(2420f, 660f + jy(), 680f, 440f)
                        )
                        3 -> listOf(
                            ConcretePad(2580f + jx(), 340f, 1020f, 600f),
                            ConcretePad(520f + jx(), 2000f, 1020f, 600f),
                            ConcretePad(520f, 520f + jy(), 640f, 480f)
                        )
                        else -> listOf(
                            ConcretePad(vX - 480f, hY - 380f, 1120f, 920f),
                            ConcretePad(340f + jx(), 320f, 680f, 480f),
                            ConcretePad(3160f + jx(), 320f, 680f, 480f),
                            ConcretePad(340f + jx(), 2140f, 680f, 480f),
                            ConcretePad(3160f + jx(), 2140f, 680f, 480f)
                        )
                    },
                    landmarks = listOf(MapLandmark(vX + 80f, hY + 80f, 130f, landmarkKind)),
                    enemyCandidates = defaultPerimeterSpawns(spawnX, spawnY)
                )
            }

            StageMapTheme.ALIEN_JUNGLE -> {
                // Organic curved/offset clearing network — NO straight military crossroads!
                val hubX = (1950f + (sub - 2) * 280f + jx()).coerceIn(1350f, 2850f)
                val hubY = (1450f + (tier - 1) * 220f + jy()).coerceIn(1050f, 1950f)
                val spawnX = (780f + sub * 110f).coerceIn(540f, 1350f)
                val spawnY = (2100f - tier * 360f + jy()).coerceIn(720f, 2320f)
                ChapterLayoutBlueprint(
                    style, laneKind, landmarkKind,
                    spawnX, spawnY, hubX, hubY, 360f,
                    lanes = listOf(
                        MapLane(320f, hubY - 70f, hubX - 180f, 140f, laneKind, true),
                        MapLane(hubX - 70f, 240f, 140f, hubY - 120f, laneKind, false),
                        MapLane(hubX + 40f, hubY - 60f, W - hubX - 300f, 120f, laneKind, true),
                        MapLane(spawnX - 70f, spawnY - 520f, 140f, 680f, laneKind, false)
                    ),
                    pads = listOf(
                        ConcretePad(hubX - 420f, hubY - 340f, 840f, 680f),
                        ConcretePad(580f + jx(), 480f + jy(), 620f, 520f),
                        ConcretePad(3000f + jx(), 480f + jy(), 620f, 520f),
                        ConcretePad(2900f + jx(), 1960f + jy(), 660f, 520f),
                        ConcretePad(480f + jx(), 1920f + jy(), 680f, 520f)
                    ),
                    landmarks = listOf(
                        MapLandmark(hubX, hubY, 175f, landmarkKind),
                        MapLandmark(860f + jx(), 740f + jy(), 90f, landmarkKind),
                        MapLandmark(3260f + jx(), 2200f + jy(), 95f, landmarkKind)
                    ),
                    enemyCandidates = radialSpawns(hubX, hubY, 1550f, 1220f, 14) + defaultPerimeterSpawns(spawnX, spawnY).take(4)
                )
            }

            StageMapTheme.INDUSTRIAL_COMPLEX -> {
                // Parallel rail tracks + heavy rectangular foundry yards + gantry cross-connectors
                val railY1 = 760f + sub * 45f
                val railY2 = 2080f - sub * 40f
                val crossX = 1150f + sub * 420f
                val spawnX = 680f
                val spawnY = (railY1 + railY2) * 0.5f
                val bossX = 3100f
                val bossY = if (tier % 2 == 0) 1480f else 1180f
                ChapterLayoutBlueprint(
                    style, laneKind, landmarkKind,
                    spawnX, spawnY, bossX, bossY, 350f,
                    lanes = listOf(
                        MapLane(0f, railY1, W, 130f, laneKind, true),
                        MapLane(0f, railY2, W, 130f, laneKind, true),
                        MapLane(crossX, railY1, 150f, railY2 - railY1 + 130f, laneKind, false),
                        MapLane(W - 1250f, 200f, 140f, H - 400f, laneKind, false)
                    ),
                    pads = listOf(
                        ConcretePad(280f, 1080f, 920f, 820f),
                        ConcretePad(1520f + jx(), 1060f, 980f, 840f),
                        ConcretePad(2760f, 1020f, 1120f, 920f),
                        ConcretePad(1640f + jx(), 260f, 880f, 410f),
                        ConcretePad(1640f + jx(), 2310f, 880f, 410f)
                    ),
                    landmarks = listOf(
                        MapLandmark(bossX, bossY, 150f, landmarkKind),
                        MapLandmark(1950f, 1480f, 100f, landmarkKind)
                    ),
                    enemyCandidates = defaultPerimeterSpawns(spawnX, spawnY).filter { it.first > 900f || it.second < 600f || it.second > 2400f }
                )
            }

            StageMapTheme.ARCTIC_RESEARCH -> {
                // Wide snowfields divided by diagonal-stepped ice fissures & compact polar research stations
                val fissureX = 1480f + sub * 290f
                val spawnX = (860f + tier * 180f)
                val spawnY = 640f + sub * 110f
                val bossX = 3080f
                val bossY = 2160f - sub * 90f
                ChapterLayoutBlueprint(
                    style, laneKind, landmarkKind,
                    spawnX, spawnY, bossX, bossY, 360f,
                    lanes = listOf(
                        MapLane(340f, spawnY - 55f, fissureX - 180f, 110f, laneKind, true),
                        MapLane(fissureX - 60f, 320f, 120f, H - 640f, laneKind, false),
                        MapLane(fissureX - 60f, bossY - 55f, W - fissureX - 240f, 110f, laneKind, true)
                    ),
                    pads = listOf(
                        ConcretePad(380f, 320f, 880f, 680f),
                        ConcretePad(2560f, 1780f, 1060f, 820f),
                        ConcretePad(2580f + jx(), 320f, 940f, 620f),
                        ConcretePad(420f + jx(), 1960f, 880f, 660f)
                    ),
                    landmarks = listOf(
                        MapLandmark(bossX, bossY, 165f, landmarkKind),
                        MapLandmark(fissureX, 1480f, 110f, landmarkKind)
                    ),
                    enemyCandidates = radialSpawns(2100f, 1500f, 1820f, 1280f, 16)
                )
            }

            StageMapTheme.RUINED_CITY -> {
                // Urban city grid: 2 avenues x 2 cross streets forming bombed city blocks & central plaza
                val aveY1 = 840f + (sub % 3) * 60f
                val aveY2 = 2020f - (sub % 2) * 70f
                val stX1 = 1140f + (tier * 90f)
                val stX2 = 2820f - (sub % 3) * 80f
                val spawnX = (stX1 + stX2) * 0.5f
                val spawnY = aveY2 + 80f
                val bossX = (stX1 + stX2) * 0.5f
                val bossY = aveY1 + 80f
                ChapterLayoutBlueprint(
                    style, laneKind, landmarkKind,
                    spawnX, spawnY, bossX, bossY, 350f,
                    lanes = listOf(
                        MapLane(0f, aveY1, W, 165f, laneKind, true),
                        MapLane(0f, aveY2, W, 165f, laneKind, true),
                        MapLane(stX1, 0f, 160f, H, laneKind, false),
                        MapLane(stX2, 0f, 160f, H, laneKind, false)
                    ),
                    pads = listOf(
                        ConcretePad(stX1 + 210f, aveY1 + 220f, (stX2 - stX1 - 260f).coerceAtLeast(620f), (aveY2 - aveY1 - 280f).coerceAtLeast(520f)),
                        ConcretePad(260f, 220f, 760f, 520f),
                        ConcretePad(3120f, 220f, 800f, 520f),
                        ConcretePad(260f, 2280f, 760f, 520f),
                        ConcretePad(3120f, 2280f, 800f, 520f)
                    ),
                    landmarks = listOf(MapLandmark((stX1 + stX2) * 0.5f, (aveY1 + aveY2) * 0.5f + 80f, 155f, landmarkKind)),
                    enemyCandidates = listOf(
                        120f to aveY1 + 80f, W - 120f to aveY1 + 80f,
                        120f to aveY2 + 80f, W - 120f to aveY2 + 80f,
                        stX1 + 80f to 120f, stX1 + 80f to H - 120f,
                        stX2 + 80f to 120f, stX2 + 80f to H - 120f,
                        2000f to 120f, 2000f to H - 120f,
                        120f to 1480f, W - 120f to 1480f
                    )
                )
            }

            StageMapTheme.SECRET_LABORATORY -> {
                // Symmetrical sterile containment wings connected by crisp pressurized corridors
                val midX = W * 0.5f
                val midY = H * 0.5f
                val wingOff = 760f + sub * 85f
                val spawnX = midX
                val spawnY = H - 560f
                val bossX = midX
                val bossY = 740f
                ChapterLayoutBlueprint(
                    style, laneKind, landmarkKind,
                    spawnX, spawnY, bossX, bossY, 355f,
                    lanes = listOf(
                        MapLane(midX - 90f, 240f, 180f, H - 480f, laneKind, false),
                        MapLane(480f, midY - 85f, W - 960f, 170f, laneKind, true),
                        MapLane(midX - wingOff - 70f, 560f, 140f, H - 1120f, laneKind, false),
                        MapLane(midX + wingOff - 70f, 560f, 140f, H - 1120f, laneKind, false)
                    ),
                    pads = listOf(
                        ConcretePad(midX - 540f, midY - 400f, 1080f, 800f),
                        ConcretePad(midX - wingOff - 320f, 440f, 620f, 540f),
                        ConcretePad(midX + wingOff - 300f, 440f, 620f, 540f),
                        ConcretePad(midX - wingOff - 320f, 1980f, 620f, 540f),
                        ConcretePad(midX + wingOff - 300f, 1980f, 620f, 540f)
                    ),
                    landmarks = listOf(
                        MapLandmark(midX, midY, 170f, landmarkKind),
                        MapLandmark(midX, bossY, 110f, landmarkKind)
                    ),
                    enemyCandidates = listOf(
                        midX to 130f, midX - wingOff to 180f, midX + wingOff to 180f,
                        180f to midY, W - 180f to midY,
                        180f to 620f, W - 180f to 620f,
                        180f to H - 620f, W - 180f to H - 620f,
                        midX - wingOff to H - 180f, midX + wingOff to H - 180f
                    )
                )
            }

            StageMapTheme.DESERT_FRONTIER -> {
                // Winding canyon gauntlet corridor stretching west → east with rocky side basins
                val zigY1 = 760f + sub * 110f
                val zigY2 = 2120f - sub * 95f
                val midX = 1850f + (tier - 1) * 240f
                val spawnX = 560f
                val spawnY = zigY1 + 70f
                val bossX = W - 880f
                val bossY = zigY2 + 60f
                ChapterLayoutBlueprint(
                    style, laneKind, landmarkKind,
                    spawnX, spawnY, bossX, bossY, 370f,
                    lanes = listOf(
                        MapLane(180f, zigY1, midX - 80f, 180f, laneKind, true),
                        MapLane(midX - 180f, minOf(zigY1, zigY2), 180f, kotlin.math.abs(zigY2 - zigY1) + 180f, laneKind, false),
                        MapLane(midX - 180f, zigY2, W - midX + 20f, 180f, laneKind, true)
                    ),
                    pads = listOf(
                        ConcretePad(280f, 1660f, 920f, 760f),
                        ConcretePad(2760f, 360f, 980f, 720f),
                        ConcretePad(midX - 380f, 1180f, 760f, 640f)
                    ),
                    landmarks = listOf(
                        MapLandmark(bossX, bossY, 155f, landmarkKind),
                        MapLandmark(midX - 90f, 1500f, 120f, landmarkKind)
                    ),
                    enemyCandidates = radialSpawns(2100f, 1500f, 1850f, 1260f, 14)
                )
            }

            StageMapTheme.MOUNTAIN_FORTRESS -> {
                // Fortified stone citadel with outer curtain ring, sky-bridges, and high radar summit
                val centerX = W * 0.5f + (sub - 2) * 140f
                val centerY = H * 0.5f
                val spawnX = centerX
                val spawnY = centerY + 760f
                val bossX = centerX
                val bossY = centerY - 120f
                ChapterLayoutBlueprint(
                    style, laneKind, landmarkKind,
                    spawnX, spawnY, bossX, bossY, 365f,
                    lanes = listOf(
                        MapLane(360f, 440f, W - 720f, 145f, laneKind, true),
                        MapLane(360f, H - 585f, W - 720f, 145f, laneKind, true),
                        MapLane(360f, 440f, 145f, H - 880f, laneKind, false),
                        MapLane(W - 505f, 440f, 145f, H - 880f, laneKind, false),
                        MapLane(centerX - 85f, 440f, 170f, H - 880f, laneKind, false),
                        MapLane(360f, centerY - 85f, W - 720f, 170f, laneKind, true)
                    ),
                    pads = listOf(
                        ConcretePad(centerX - 580f, centerY - 460f, 1160f, 920f),
                        ConcretePad(480f, 580f, 640f, 500f),
                        ConcretePad(W - 1120f, 580f, 640f, 500f),
                        ConcretePad(480f, H - 1080f, 640f, 500f),
                        ConcretePad(W - 1120f, H - 1080f, 640f, 500f)
                    ),
                    landmarks = listOf(MapLandmark(centerX, centerY, 180f, landmarkKind)),
                    enemyCandidates = defaultPerimeterSpawns(spawnX, spawnY)
                )
            }

            StageMapTheme.ALIEN_DOMINION -> {
                // Radial obsidian sanctuary: glowing neural bridges radiating from central monolith dais
                val cx = W * 0.5f + jx() * 0.8f
                val cy = H * 0.5f + jy() * 0.8f
                val spawnX = 640f + sub * 80f
                val spawnY = H * 0.5f
                val bossX = W - 920f
                val bossY = H * 0.5f
                ChapterLayoutBlueprint(
                    style, laneKind, landmarkKind,
                    spawnX, spawnY, bossX, bossY, 375f,
                    lanes = listOf(
                        MapLane(220f, cy - 90f, W - 440f, 180f, laneKind, true),
                        MapLane(cx - 90f, 180f, 180f, H - 360f, laneKind, false),
                        MapLane(780f, 520f, W - 1560f, 120f, laneKind, true),
                        MapLane(780f, H - 640f, W - 1560f, 120f, laneKind, true)
                    ),
                    pads = listOf(
                        ConcretePad(cx - 520f, cy - 520f, 1040f, 1040f),
                        ConcretePad(560f, cy - 320f, 620f, 640f),
                        ConcretePad(W - 1180f, cy - 320f, 620f, 640f),
                        ConcretePad(cx - 320f, 220f, 640f, 440f),
                        ConcretePad(cx - 320f, H - 660f, 640f, 440f)
                    ),
                    landmarks = listOf(
                        MapLandmark(cx, cy, 195f, landmarkKind),
                        MapLandmark(bossX, bossY, 125f, landmarkKind)
                    ),
                    enemyCandidates = radialSpawns(cx, cy, 1780f, 1260f, 16)
                )
            }

            StageMapTheme.ALIEN_MOTHERSHIP -> {
                // Grand central biomechanical vessel spine with ribbed plasma arteries and massive Nexus Core
                val cx = W * 0.5f
                val cy = H * 0.5f
                val ribOffset = 680f + sub * 110f
                val spawnX = 580f
                val spawnY = cy
                val bossX = W - 1020f
                val bossY = cy
                ChapterLayoutBlueprint(
                    style, laneKind, landmarkKind,
                    spawnX, spawnY, bossX, bossY, 395f,
                    lanes = listOf(
                        MapLane(160f, cy - 120f, W - 320f, 240f, laneKind, true),
                        MapLane(cx - ribOffset, 220f, 150f, H - 440f, laneKind, false),
                        MapLane(cx - 75f, 220f, 150f, H - 440f, laneKind, false),
                        MapLane(cx + ribOffset - 150f, 220f, 150f, H - 440f, laneKind, false)
                    ),
                    pads = listOf(
                        ConcretePad(cx - 600f, cy - 480f, 1200f, 960f),
                        ConcretePad(W - 1480f, cy - 460f, 960f, 920f),
                        ConcretePad(320f, cy - 380f, 700f, 760f)
                    ),
                    landmarks = listOf(
                        MapLandmark(cx, cy, 215f, landmarkKind),
                        MapLandmark(bossX, bossY, 180f, landmarkKind)
                    ),
                    enemyCandidates = radialSpawns(cx, cy, 1840f, 1260f, 16)
                )
            }
        }
    }

    private fun defaultPerimeterSpawns(spawnX: Float, spawnY: Float): List<Pair<Float, Float>> {
        val margin = 120f
        return listOf(
            margin to spawnY.coerceIn(200f, H - 200f),
            W - margin to spawnY.coerceIn(200f, H - 200f),
            spawnX.coerceIn(200f, W - 200f) to margin,
            spawnX.coerceIn(200f, W - 200f) to H - margin,
            margin to 420f,
            W - margin to 420f,
            margin to H - 420f,
            W - margin to H - 420f,
            980f to margin,
            W - 980f to margin,
            980f to H - margin,
            W - 980f to H - margin,
            margin to 960f,
            W - margin to 960f,
            margin to H - 960f,
            W - margin to H - 960f
        )
    }

    private fun radialSpawns(cx: Float, cy: Float, rx: Float, ry: Float, count: Int): List<Pair<Float, Float>> =
        List(count) { i ->
            val a = (i.toDouble() / count) * Math.PI * 2.0
            val x = (cx + cos(a).toFloat() * rx).coerceIn(130f, W - 130f)
            val y = (cy + sin(a).toFloat() * ry).coerceIn(130f, H - 130f)
            x to y
        }

    fun dist(x1: Float, y1: Float, x2: Float, y2: Float): Float = hypot(x2 - x1, y2 - y1)
}
