package com.example.game

import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Surface material category for organic non-rectangular terrain patches in Stage 1.
 */
enum class Stage1SurfaceKind {
    COMPACTED_DIRT,
    GRAVEL_BASIN,
    WEATHERED_STONE,
    WIND_SAND_DRIFT
}

/**
 * Pre-computed multi-ring organic spline patch so ground blends seamlessly across sand,
 * compacted dirt, gravel, and sandstone without rectangular seams or per-frame Path allocations.
 */
data class Stage1OrganicTerrainPatch(
    val x: Float,
    val y: Float,
    val radius: Float,
    val kind: Stage1SurfaceKind,
    val ringOuterPath: Path,
    val ringMidPath: Path,
    val ringInnerPath: Path,
    val minPreset: GraphicsPreset = GraphicsPreset.LOW
)

data class Stage1SandDriftTongue(
    val path: Path,
    val x: Float,
    val y: Float,
    val maxExtent: Float,
    val isLightHighlight: Boolean,
    val minPreset: GraphicsPreset
)

data class Stage1GroundCrack(
    val path: Path,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
    val strokeWidth: Float,
    val alpha: Int,
    val minPreset: GraphicsPreset
)

data class Stage1TireTrackSegment(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val perpX: Float,
    val perpY: Float,
    val gauge: Float,
    val alpha: Int,
    val minPreset: GraphicsPreset
)

enum class Stage1PropVariant {
    BOULDER_CLUSTER,
    PEBBLE_SCATTER,
    DESERT_SCRUB,
    DRY_AGAVE,
    OUTPOST_DEBRIS,
    DRIFTWOOD_TWIGS
}

data class Stage1DesertDecorItem(
    val x: Float,
    val y: Float,
    val radius: Float,
    val rotationDeg: Float,
    val variant: Stage1PropVariant,
    val seed: Int,
    val colorDark: Int,
    val colorMid: Int,
    val colorLight: Int,
    val minPreset: GraphicsPreset
)

enum class Stage1BushVariant {
    LOW_DRY_BUSH,
    SMALL_GREEN_SHRUB,
    DRY_GRASS_CLUSTER,
    DESERT_SAGE_SHRUB,
    OASIS_FLORA_SHRUB
}

data class Stage1DesertBush(
    val x: Float,
    val y: Float,
    val radius: Float,
    val rotationDeg: Float,
    val variant: Stage1BushVariant,
    val seed: Int,
    val colorDark: Int,
    val colorMid: Int,
    val colorLight: Int,
    val shadowOffsetX: Float,
    val shadowOffsetY: Float,
    val minPreset: GraphicsPreset
)

data class Stage1WarmLightPool(
    val x: Float,
    val y: Float,
    val radius: Float,
    val coreArgb: Int,
    val edgeArgb: Int,
    val minPreset: GraphicsPreset
)

data class Stage1DustWisp(
    val baseX: Float,
    val baseY: Float,
    val length: Float,
    val thickness: Float,
    val speed: Float,
    val phase: Float,
    val alpha: Int
)

data class Stage1WindDustParticle(
    val baseNx: Float,
    val baseNy: Float,
    val radiusPx: Float,
    val streakLengthPx: Float,
    val speedX: Float,
    val speedY: Float,
    val wobbleFreq: Float,
    val wobbleAmp: Float,
    val phase: Float,
    val alpha: Int,
    val isSunlitGlint: Boolean,
    val minPreset: GraphicsPreset
)

data class Stage1WindWaveBand(
    val path: Path,
    val x: Float,
    val y: Float,
    val halfSpan: Float,
    val strokeWidth: Float,
    val isHighlight: Boolean,
    val minPreset: GraphicsPreset
)

data class Stage1RoadEdgeWear(
    val path: Path,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
    val isSandEncroach: Boolean,
    val minPreset: GraphicsPreset
)

enum class Stage1StoryKind {
    OASIS_REED_CLUMP,
    OASIS_PALM_CLUSTER,
    ROLLED_TARP,
    PALLET_SKID,
    FUEL_DRUM_CLUSTER,
    CONDUIT_HATCH,
    WATCHTOWER_ANCHOR
}

data class Stage1StoryProp(
    val x: Float,
    val y: Float,
    val radius: Float,
    val rotationDeg: Float,
    val kind: Stage1StoryKind,
    val seed: Int,
    val minPreset: GraphicsPreset
)

data class Stage1SectorWash(
    val x: Float,
    val y: Float,
    val radius: Float,
    val primaryArgb: Int,
    val secondaryArgb: Int,
    val minPreset: GraphicsPreset
)

data class Stage1RoadMarking(
    val x: Float,
    val y: Float,
    val angleDeg: Float,
    val label: String,
    val argb: Int,
    val minPreset: GraphicsPreset
)

data class Stage1HeatShimmerZone(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val phase: Float,
    val minPreset: GraphicsPreset
)

data class Stage1CloudShadow(
    val baseNx: Float,
    val baseNy: Float,
    val radiusX: Float,
    val radiusY: Float,
    val speedX: Float,
    val speedY: Float,
    val alpha: Int
)

/**
 * Deterministic, collision-safe, zero-per-frame-allocation scene geometry layout
 * built exclusively for Chapter 1 Stage 1 (4200 x 3000 desert outpost).
 */
class Stage1DesertSceneLayout private constructor(
    val organicPatches: List<Stage1OrganicTerrainPatch>,
    val sectorWashes: List<Stage1SectorWash>,
    val sandDrifts: List<Stage1SandDriftTongue>,
    val windWaveBands: List<Stage1WindWaveBand>,
    val roadEdgeWear: List<Stage1RoadEdgeWear>,
    val groundCracks: List<Stage1GroundCrack>,
    val tireTracks: List<Stage1TireTrackSegment>,
    val roadMarkings: List<Stage1RoadMarking>,
    val decorItems: List<Stage1DesertDecorItem>,
    val desertBushes: List<Stage1DesertBush>,
    val storyProps: List<Stage1StoryProp>,
    val heatShimmerZones: List<Stage1HeatShimmerZone>,
    val cloudShadows: List<Stage1CloudShadow>,
    val lightPools: List<Stage1WarmLightPool>,
    val dustWisps: List<Stage1DustWisp>,
    val windDustParticles: List<Stage1WindDustParticle>
) {
    companion object {
        @Volatile
        private var cachedInstance: Stage1DesertSceneLayout? = null

        fun getOrBuild(engine: GameEngine): Stage1DesertSceneLayout {
            cachedInstance?.let { return it }
            synchronized(this) {
                cachedInstance?.let { return it }
                val built = build(engine)
                cachedInstance = built
                return built
            }
        }

        fun buildFreshForVerification(engine: GameEngine): Stage1DesertSceneLayout = build(engine)

        private fun build(engine: GameEngine): Stage1DesertSceneLayout {
            val w = engine.worldWidth
            val h = engine.worldHeight
            val rng = Random(101_001L)

            val patches = mutableListOf<Stage1OrganicTerrainPatch>()
            val sectorWashes = mutableListOf<Stage1SectorWash>()
            val sandDrifts = mutableListOf<Stage1SandDriftTongue>()
            val windWaves = mutableListOf<Stage1WindWaveBand>()
            val roadWear = mutableListOf<Stage1RoadEdgeWear>()
            val cracks = mutableListOf<Stage1GroundCrack>()
            val tireTracks = mutableListOf<Stage1TireTrackSegment>()
            val roadMarkings = mutableListOf<Stage1RoadMarking>()
            val decor = mutableListOf<Stage1DesertDecorItem>()
            val storyProps = mutableListOf<Stage1StoryProp>()
            val heatZones = mutableListOf<Stage1HeatShimmerZone>()
            val cloudShadows = mutableListOf<Stage1CloudShadow>()
            val lightPools = mutableListOf<Stage1WarmLightPool>()
            val wisps = mutableListOf<Stage1DustWisp>()
            val windDustParticles = mutableListOf<Stage1WindDustParticle>()

            // 1. Large natural non-rectangular desert basins & compacted dirt washes
            // Anchor natural washes around roadways, flanks, and open sand basins without sharp seams
            val mainPatchAnchors = listOf(
                Triple(460f, 1140f, Stage1SurfaceKind.COMPACTED_DIRT),
                Triple(1260f, 960f, Stage1SurfaceKind.GRAVEL_BASIN),
                Triple(1540f, 1780f, Stage1SurfaceKind.COMPACTED_DIRT),
                Triple(2640f, 980f, Stage1SurfaceKind.GRAVEL_BASIN),
                Triple(2820f, 1980f, Stage1SurfaceKind.COMPACTED_DIRT),
                Triple(3480f, 1120f, Stage1SurfaceKind.COMPACTED_DIRT),
                Triple(1500f, 440f, Stage1SurfaceKind.WIND_SAND_DRIFT),
                Triple(2740f, 520f, Stage1SurfaceKind.WIND_SAND_DRIFT),
                Triple(1520f, 2520f, Stage1SurfaceKind.GRAVEL_BASIN),
                Triple(2760f, 2540f, Stage1SurfaceKind.WIND_SAND_DRIFT),
                Triple(760f, 1940f, Stage1SurfaceKind.GRAVEL_BASIN),
                Triple(3560f, 1940f, Stage1SurfaceKind.WIND_SAND_DRIFT)
            )
            for ((idx, anchor) in mainPatchAnchors.withIndex()) {
                val (ax, ay, kind) = anchor
                val rad = 240f + (idx % 3) * 75f
                patches += createOrganicPatch(
                    x = ax,
                    y = ay,
                    radius = rad,
                    kind = kind,
                    rng = rng,
                    minPreset = if (idx < 6) GraphicsPreset.LOW else GraphicsPreset.MEDIUM
                )
            }

            // Additional weathered sandstone flagstones underneath/around key tactical intersections & pads
            for (pad in engine.concretePads) {
                val cx = pad.x + pad.w * 0.5f
                val cy = pad.y + pad.h * 0.5f
                patches += createOrganicPatch(
                    x = cx,
                    y = cy,
                    radius = maxOf(pad.w, pad.h) * 0.58f,
                    kind = Stage1SurfaceKind.WEATHERED_STONE,
                    rng = rng,
                    minPreset = GraphicsPreset.MEDIUM
                )
            }

            // Natural sector ground transitions & distinct sector coloration washes
            engine.stage1Exploration?.sectors?.forEach { sector ->
                val kind = when (sector.spec.id) {
                    "s1_west_convoy" -> Stage1SurfaceKind.COMPACTED_DIRT
                    "s1_nw_oasis" -> Stage1SurfaceKind.GRAVEL_BASIN
                    else -> Stage1SurfaceKind.WEATHERED_STONE
                }
                patches += createOrganicPatch(
                    x = sector.x,
                    y = sector.y,
                    radius = sector.spec.triggerRadius * 1.55f,
                    kind = kind,
                    rng = rng,
                    minPreset = GraphicsPreset.LOW
                )
                val (primaryWash, secondaryWash) = when (sector.spec.id) {
                    "s1_nw_oasis" -> 0x2B256B60 to 0x2277B86C
                    "s1_north_watchtower" -> 0x2A9E4D27 to 0x1ED28D49
                    "s1_west_convoy" -> 0x285B321C to 0x1C3B281B
                    "s1_east_depot" -> 0x24C6BFB0 to 0x1E8F8577
                    else -> 0x2AF0DFBE to 0x1CBCE4F0
                }
                sectorWashes += Stage1SectorWash(
                    x = sector.x,
                    y = sector.y,
                    radius = sector.spec.triggerRadius * 2.35f,
                    primaryArgb = primaryWash,
                    secondaryArgb = secondaryWash,
                    minPreset = GraphicsPreset.LOW
                )
            }

            // 2. Soft wind-carved sand drift ribbons & eroded road-edge shoulders
            for (lane in engine.mapLanes) {
                val wearSteps = if (lane.isHorizontal) 26 else 18
                for (i in 0 until wearSteps) {
                    val frac = (i + 0.35f) / wearSteps
                    val topOrLeft = (i % 2 == 0)
                    val wx = if (lane.isHorizontal) {
                        lane.x + lane.w * frac + (rng.nextFloat() - 0.5f) * 70f
                    } else {
                        if (topOrLeft) lane.x + 2f else lane.x + lane.w - 2f
                    }
                    val wy = if (lane.isHorizontal) {
                        if (topOrLeft) lane.y + 2f else lane.y + lane.h - 2f
                    } else {
                        lane.y + lane.h * frac + (rng.nextFloat() - 0.5f) * 65f
                    }
                    // Skip central helipad hub so road nexus stays crisp
                    if (hypot(wx - engine.activeMap.playerSpawnX, wy - engine.activeMap.playerSpawnY) < 235f) continue
                    val span = 44f + rng.nextFloat() * 72f
                    val depth = 5f + rng.nextFloat() * 7f
                    roadWear += buildRoadEdgeWear(
                        cx = wx,
                        cy = wy,
                        horizontalLane = lane.isHorizontal,
                        onMinEdge = topOrLeft,
                        span = span,
                        depth = depth,
                        rng = rng,
                        isSandEncroach = (i % 3 != 0),
                        minPreset = if (i % 2 == 0) GraphicsPreset.LOW else GraphicsPreset.MEDIUM
                    )
                }

                val steps = if (lane.isHorizontal) 9 else 7
                for (i in 0 until steps) {
                    val frac = (i + 0.5f) / steps
                    val topOrLeft = (i % 2 == 0)
                    val sx = if (lane.isHorizontal) {
                        lane.x + lane.w * frac + (rng.nextFloat() - 0.5f) * 90f
                    } else {
                        if (topOrLeft) lane.x + 2f else lane.x + lane.w - 2f
                    }
                    val sy = if (lane.isHorizontal) {
                        if (topOrLeft) lane.y + 2f else lane.y + lane.h - 2f
                    } else {
                        lane.y + lane.h * frac + (rng.nextFloat() - 0.5f) * 80f
                    }
                    if (hypot(sx - engine.activeMap.playerSpawnX, sy - engine.activeMap.playerSpawnY) < 265f) continue
                    val len = 84f + rng.nextFloat() * 76f
                    val thick = 14f + rng.nextFloat() * 12f
                    val ang = if (lane.isHorizontal) {
                        if (topOrLeft) 10f + rng.nextFloat() * 16f else -170f + rng.nextFloat() * 16f
                    } else {
                        if (topOrLeft) 8f + rng.nextFloat() * 16f else 188f + rng.nextFloat() * 16f
                    }
                    sandDrifts += buildSandTongue(
                        x = sx,
                        y = sy,
                        length = len,
                        thickness = thick,
                        angleDeg = ang,
                        isLightHighlight = (i % 3 != 0),
                        minPreset = if (i % 2 == 0) GraphicsPreset.MEDIUM else GraphicsPreset.HIGH
                    )
                }
            }

            // Open desert sand ripple waves & broad wind-swept crests
            repeat(34) { i ->
                val sx = 170f + rng.nextFloat() * (w - 340f)
                val sy = 170f + rng.nextFloat() * (h - 340f)
                if (!isInsideFloorZone(sx, sy, engine.mapFloorZones, margin = 20f) &&
                    !isInsideAnyLane(sx, sy, engine.mapLanes, margin = 12f)
                ) {
                    val waveSpan = 110f + rng.nextFloat() * 130f
                    val ang = -24f + rng.nextFloat() * 16f
                    windWaves += buildWindWaveBand(
                        cx = sx,
                        cy = sy,
                        span = waveSpan,
                        angleDeg = ang,
                        strokeWidth = 6f + rng.nextFloat() * 7f,
                        isHighlight = (i % 2 == 0),
                        minPreset = if (i < 16) GraphicsPreset.MEDIUM else GraphicsPreset.HIGH
                    )
                    if (i < 24) {
                        sandDrifts += buildSandTongue(
                            x = sx,
                            y = sy,
                            length = 110f + rng.nextFloat() * 120f,
                            thickness = 22f + rng.nextFloat() * 20f,
                            angleDeg = ang,
                            isLightHighlight = (i % 2 == 0),
                            minPreset = if (i < 12) GraphicsPreset.MEDIUM else GraphicsPreset.ULTRA
                        )
                    }
                }
            }

            // 3. Branching hairline surface fractures across concrete pads, floor zones & crossroads
            for (pad in engine.concretePads) {
                repeat(4) { cIdx ->
                    val cx = pad.x + 50f + rng.nextFloat() * (pad.w - 100f).coerceAtLeast(40f)
                    val cy = pad.y + 50f + rng.nextFloat() * (pad.h - 100f).coerceAtLeast(40f)
                    cracks += buildGroundCrack(
                        startX = cx,
                        startY = cy,
                        segments = 4 + (cIdx % 2),
                        segLen = 36f + rng.nextFloat() * 28f,
                        rng = rng,
                        strokeWidth = 2.0f,
                        alpha = 115,
                        minPreset = if (cIdx < 2) GraphicsPreset.MEDIUM else GraphicsPreset.HIGH
                    )
                }
            }
            repeat(18) { i ->
                val cx = 240f + rng.nextFloat() * (w - 480f)
                val cy = 220f + rng.nextFloat() * (h - 440f)
                cracks += buildGroundCrack(
                    startX = cx,
                    startY = cy,
                    segments = 3 + (i % 3),
                    segLen = 32f + rng.nextFloat() * 26f,
                    rng = rng,
                    strokeWidth = 1.8f,
                    alpha = 88,
                    minPreset = if (i < 8) GraphicsPreset.MEDIUM else GraphicsPreset.HIGH
                )
            }

            // 4. Natural desert convoy & patrol vehicle tire tracks curving smoothly off main roads
            val trackPaths = listOf(
                // West Convoy off-road turnout
                listOf(110f to 1500f, 340f to 1508f, 620f to 1500f, 890f to 1485f, 1180f to 1470f),
                // West shoulder detour curving toward NW Oasis
                listOf(620f to 1465f, 665f to 1220f, 705f to 930f, 735f to 645f),
                // East Cargo Depot unloading arc
                listOf(3120f to 1510f, 3360f to 1525f, 3580f to 1500f, 3790f to 1555f, 3960f to 1620f),
                // Central crossroads turn onto North Watchtower road
                listOf(1880f to 1490f, 2030f to 1440f, 2090f to 1210f, 2095f to 820f, 2100f to 520f),
                // South Comms Relay service track
                listOf(2115f to 1680f, 2120f to 2040f, 2105f to 2340f, 2100f to 2530f)
            )
            for ((pathIdx, pts) in trackPaths.withIndex()) {
                for (i in 0 until pts.lastIndex) {
                    val (x1, y1) = pts[i]
                    val (x2, y2) = pts[i + 1]
                    val dx = x2 - x1
                    val dy = y2 - y1
                    val dist = hypot(dx, dy).coerceAtLeast(1f)
                    val px = -dy / dist
                    val py = dx / dist
                    tireTracks += Stage1TireTrackSegment(
                        x1 = x1,
                        y1 = y1,
                        x2 = x2,
                        y2 = y2,
                        perpX = px,
                        perpY = py,
                        gauge = 16f,
                        alpha = 68,
                        minPreset = if (pathIdx < 3) GraphicsPreset.MEDIUM else GraphicsPreset.HIGH
                    )
                }
            }

            // 5. Rocks, cobble clusters, sparse desert flora, and scattered debris
            // Strictly placed outside obstacles, FloorZones, road interiors, spawn center, and Recon Beacons.
            var placed = 0
            var attempts = 0
            while (placed < 148 && attempts < 900) {
                attempts++
                val px = 110f + rng.nextFloat() * (w - 220f)
                val py = 110f + rng.nextFloat() * (h - 220f)
                val clearanceRadius = 46f
                if (hypot(px - engine.activeMap.playerSpawnX, py - engine.activeMap.playerSpawnY) < 210f) continue
                if (isInsideAnyLane(px, py, engine.mapLanes, margin = 24f)) continue
                if (isInsideFloorZone(px, py, engine.mapFloorZones, margin = 44f)) continue
                if (isInsideConcretePad(px, py, engine.concretePads, margin = 16f) && rng.nextFloat() < 0.72f) continue
                if (isNearObstacle(px, py, engine.obstacles, margin = clearanceRadius)) continue
                if (isNearBarbedWire(px, py, engine.barbedWireStrips, margin = 46f)) continue
                if (isNearSectorBeacon(px, py, engine.stage1Exploration, margin = 90f)) continue

                val variant = when (placed % 10) {
                    0, 1 -> Stage1PropVariant.BOULDER_CLUSTER
                    2, 3, 4 -> Stage1PropVariant.PEBBLE_SCATTER
                    5, 6 -> Stage1PropVariant.DESERT_SCRUB
                    7 -> Stage1PropVariant.DRY_AGAVE
                    8 -> Stage1PropVariant.DRIFTWOOD_TWIGS
                    else -> Stage1PropVariant.OUTPOST_DEBRIS
                }
                val radius = when (variant) {
                    Stage1PropVariant.BOULDER_CLUSTER -> 24f + rng.nextFloat() * 18f
                    Stage1PropVariant.PEBBLE_SCATTER -> 18f + rng.nextFloat() * 14f
                    Stage1PropVariant.DESERT_SCRUB -> 20f + rng.nextFloat() * 16f
                    Stage1PropVariant.DRY_AGAVE -> 17f + rng.nextFloat() * 11f
                    Stage1PropVariant.DRIFTWOOD_TWIGS -> 22f + rng.nextFloat() * 14f
                    Stage1PropVariant.OUTPOST_DEBRIS -> 20f + rng.nextFloat() * 13f
                }
                val (cDark, cMid, cLight) = when (variant) {
                    Stage1PropVariant.BOULDER_CLUSTER, Stage1PropVariant.PEBBLE_SCATTER ->
                        Triple(0xFF4F3E2E.toInt(), 0xFF7B634A.toInt(), 0xFFA68B6B.toInt())
                    Stage1PropVariant.DESERT_SCRUB ->
                        Triple(0xFF3E4524.toInt(), 0xFF5D6633.toInt(), 0xFF818B4A.toInt())
                    Stage1PropVariant.DRY_AGAVE ->
                        Triple(0xFF2D462B.toInt(), 0xFF486C42.toInt(), 0xFF739A63.toInt())
                    Stage1PropVariant.DRIFTWOOD_TWIGS ->
                        Triple(0xFF443321.toInt(), 0xFF695036.toInt(), 0xFF8C6D4B.toInt())
                    Stage1PropVariant.OUTPOST_DEBRIS ->
                        Triple(0xFF2C2D30.toInt(), 0xFF4D4A45.toInt(), 0xFF867E71.toInt())
                }
                val tier = when {
                    placed < 44 -> GraphicsPreset.LOW
                    placed < 88 -> GraphicsPreset.MEDIUM
                    placed < 122 -> GraphicsPreset.HIGH
                    else -> GraphicsPreset.ULTRA
                }
                decor += Stage1DesertDecorItem(
                    x = px,
                    y = py,
                    radius = radius,
                    rotationDeg = rng.nextFloat() * 360f,
                    variant = variant,
                    seed = placed * 37 + attempts,
                    colorDark = cDark,
                    colorMid = cMid,
                    colorLight = cLight,
                    minPreset = tier
                )
                placed++
            }

            // 5b. Small desert shrubs, low-growing dry bushes, and sparse grass clusters
            // Clustered naturally with generous open space, increased near Oasis, clear of industrial core,
            // strictly avoided on roads, rooftops, barriers, Recon Beacons, spawn point, and pathways.
            val desertBushes = mutableListOf<Stage1DesertBush>()
            val bushRng = Random(101_009L)

            fun isBushClear(bx: Float, by: Float): Boolean {
                if (bx < 120f || bx > w - 120f || by < 120f || by > h - 120f) return false
                if (hypot(bx - engine.activeMap.playerSpawnX, by - engine.activeMap.playerSpawnY) < 195f) return false
                if (isInsideAnyLane(bx, by, engine.mapLanes, margin = 32f)) return false
                if (isInsideFloorZone(bx, by, engine.mapFloorZones, margin = 42f)) return false
                if (isInsideConcretePad(bx, by, engine.concretePads, margin = 28f)) return false
                if (isNearObstacle(bx, by, engine.obstacles, margin = 38f)) return false
                if (isNearBarbedWire(bx, by, engine.barbedWireStrips, margin = 44f)) return false
                if (isNearSectorBeacon(bx, by, engine.stage1Exploration, margin = 85f)) return false
                for (lm in engine.mapLandmarks) {
                    if (hypot(bx - lm.x, by - lm.y) < lm.radius + 65f) return false
                }
                val inCentralBase = (bx in 1700f..2500f && by in 1100f..1900f)
                val inEastDepot = (bx in 3350f..3850f && by in 1250f..1750f)
                if ((inCentralBase || inEastDepot) && bushRng.nextFloat() < 0.90f) return false
                return true
            }

            // A. Clustered desert vegetation near Northwest Oasis
            val oasisX = 740f
            val oasisY = 540f
            var oasisBushesPlaced = 0
            var oasisAttempts = 0
            while (oasisBushesPlaced < 26 && oasisAttempts < 350) {
                oasisAttempts++
                val angle = bushRng.nextFloat() * 2f * PI.toFloat()
                val dist = 140f + bushRng.nextFloat() * 260f
                val bx = oasisX + cos(angle) * dist
                val by = oasisY + sin(angle) * dist
                if (!isBushClear(bx, by)) continue

                val variant = when (oasisBushesPlaced % 4) {
                    0, 1 -> Stage1BushVariant.OASIS_FLORA_SHRUB
                    2 -> Stage1BushVariant.SMALL_GREEN_SHRUB
                    else -> Stage1BushVariant.DRY_GRASS_CLUSTER
                }
                val radius = when (variant) {
                    Stage1BushVariant.OASIS_FLORA_SHRUB -> 12f + bushRng.nextFloat() * 5.0f
                    Stage1BushVariant.SMALL_GREEN_SHRUB -> 10.5f + bushRng.nextFloat() * 4.5f
                    else -> 11f + bushRng.nextFloat() * 5.0f
                }
                val (cDark, cMid, cLight) = when (variant) {
                    Stage1BushVariant.OASIS_FLORA_SHRUB -> Triple(0xFF1E462E.toInt(), 0xFF2F6B47.toInt(), 0xFF4E9F6B.toInt())
                    Stage1BushVariant.SMALL_GREEN_SHRUB -> Triple(0xFF2E401B.toInt(), 0xFF49632D.toInt(), 0xFF729748.toInt())
                    else -> Triple(0xFF766032.toInt(), 0xFFA48847.toInt(), 0xFFD8BD78.toInt())
                }
                val currentCount = desertBushes.size
                val tier = when {
                    currentCount < 35 -> GraphicsPreset.LOW
                    currentCount < 70 -> GraphicsPreset.MEDIUM
                    currentCount < 100 -> GraphicsPreset.HIGH
                    else -> GraphicsPreset.ULTRA
                }
                desertBushes += Stage1DesertBush(
                    x = bx,
                    y = by,
                    radius = radius,
                    rotationDeg = bushRng.nextFloat() * 360f,
                    variant = variant,
                    seed = 1000 + currentCount * 17 + oasisAttempts,
                    colorDark = cDark,
                    colorMid = cMid,
                    colorLight = cLight,
                    shadowOffsetX = 2.4f,
                    shadowOffsetY = 3.2f,
                    minPreset = tier
                )
                oasisBushesPlaced++
            }

            // B. Irregular clusters across open desert sectors
            val clusterCenters = listOf(
                Pair(1150f, 750f),
                Pair(1650f, 650f),
                Pair(2800f, 620f),
                Pair(3350f, 750f),
                Pair(950f, 2100f),
                Pair(1450f, 2300f),
                Pair(2850f, 2300f),
                Pair(3300f, 2200f),
                Pair(480f, 2550f),
                Pair(3700f, 2500f),
                Pair(520f, 1050f),
                Pair(3680f, 1050f)
            )

            var generalBushesPlaced = 0
            for ((cIdx, center) in clusterCenters.withIndex()) {
                val (cx, cy) = center
                val clusterTarget = 6 + (cIdx % 3)
                var inCluster = 0
                var clusterAttempts = 0
                while (inCluster < clusterTarget && clusterAttempts < 120) {
                    clusterAttempts++
                    val ang = bushRng.nextFloat() * 2f * PI.toFloat()
                    val dist = 30f + bushRng.nextFloat() * 125f
                    val bx = cx + cos(ang) * dist
                    val by = cy + sin(ang) * dist
                    if (!isBushClear(bx, by)) continue

                    val variant = when ((generalBushesPlaced + cIdx) % 4) {
                        0 -> Stage1BushVariant.LOW_DRY_BUSH
                        1 -> Stage1BushVariant.SMALL_GREEN_SHRUB
                        2 -> Stage1BushVariant.DRY_GRASS_CLUSTER
                        else -> Stage1BushVariant.DESERT_SAGE_SHRUB
                    }
                    val radius = when (variant) {
                        Stage1BushVariant.LOW_DRY_BUSH -> 10.5f + bushRng.nextFloat() * 5.0f
                        Stage1BushVariant.SMALL_GREEN_SHRUB -> 10.0f + bushRng.nextFloat() * 4.5f
                        Stage1BushVariant.DRY_GRASS_CLUSTER -> 11.0f + bushRng.nextFloat() * 5.5f
                        Stage1BushVariant.DESERT_SAGE_SHRUB -> 10.0f + bushRng.nextFloat() * 5.0f
                        else -> 10.5f
                    }
                    val (cDark, cMid, cLight) = when (variant) {
                        Stage1BushVariant.LOW_DRY_BUSH -> Triple(0xFF453523.toInt(), 0xFF725838.toInt(), 0xFFA48558.toInt())
                        Stage1BushVariant.SMALL_GREEN_SHRUB -> Triple(0xFF2E401B.toInt(), 0xFF49632D.toInt(), 0xFF729748.toInt())
                        Stage1BushVariant.DRY_GRASS_CLUSTER -> Triple(0xFF766032.toInt(), 0xFFA48847.toInt(), 0xFFD8BD78.toInt())
                        Stage1BushVariant.DESERT_SAGE_SHRUB -> Triple(0xFF35463E.toInt(), 0xFF516A5F.toInt(), 0xFF7C9D8E.toInt())
                        else -> Triple(0xFF453523.toInt(), 0xFF725838.toInt(), 0xFFA48558.toInt())
                    }
                    val currentCount = desertBushes.size
                    val tier = when {
                        currentCount < 35 -> GraphicsPreset.LOW
                        currentCount < 70 -> GraphicsPreset.MEDIUM
                        currentCount < 100 -> GraphicsPreset.HIGH
                        else -> GraphicsPreset.ULTRA
                    }
                    desertBushes += Stage1DesertBush(
                        x = bx,
                        y = by,
                        radius = radius,
                        rotationDeg = bushRng.nextFloat() * 360f,
                        variant = variant,
                        seed = 2000 + currentCount * 23 + clusterAttempts,
                        colorDark = cDark,
                        colorMid = cMid,
                        colorLight = cLight,
                        shadowOffsetX = 2.2f + (currentCount % 3) * 0.4f,
                        shadowOffsetY = 3.0f + (currentCount % 4) * 0.3f,
                        minPreset = tier
                    )
                    inCluster++
                    generalBushesPlaced++
                }
            }

            // C. Scattered solitary open-desert shrubs & dry bunchgrass tufts
            var solitaryPlaced = 0
            var solitaryAttempts = 0
            while (solitaryPlaced < 38 && solitaryAttempts < 500) {
                solitaryAttempts++
                val bx = 140f + bushRng.nextFloat() * (w - 280f)
                val by = 140f + bushRng.nextFloat() * (h - 280f)
                if (!isBushClear(bx, by)) continue

                val variant = when (solitaryPlaced % 4) {
                    0, 1 -> Stage1BushVariant.LOW_DRY_BUSH
                    2 -> Stage1BushVariant.DRY_GRASS_CLUSTER
                    else -> Stage1BushVariant.DESERT_SAGE_SHRUB
                }
                val radius = when (variant) {
                    Stage1BushVariant.LOW_DRY_BUSH -> 10.0f + bushRng.nextFloat() * 4.5f
                    Stage1BushVariant.DRY_GRASS_CLUSTER -> 10.5f + bushRng.nextFloat() * 5.0f
                    else -> 9.5f + bushRng.nextFloat() * 4.5f
                }
                val (cDark, cMid, cLight) = when (variant) {
                    Stage1BushVariant.LOW_DRY_BUSH -> Triple(0xFF453523.toInt(), 0xFF725838.toInt(), 0xFFA48558.toInt())
                    Stage1BushVariant.DRY_GRASS_CLUSTER -> Triple(0xFF766032.toInt(), 0xFFA48847.toInt(), 0xFFD8BD78.toInt())
                    else -> Triple(0xFF35463E.toInt(), 0xFF516A5F.toInt(), 0xFF7C9D8E.toInt())
                }
                val currentCount = desertBushes.size
                val tier = when {
                    currentCount < 35 -> GraphicsPreset.LOW
                    currentCount < 70 -> GraphicsPreset.MEDIUM
                    currentCount < 100 -> GraphicsPreset.HIGH
                    else -> GraphicsPreset.ULTRA
                }
                desertBushes += Stage1DesertBush(
                    x = bx,
                    y = by,
                    radius = radius,
                    rotationDeg = bushRng.nextFloat() * 360f,
                    variant = variant,
                    seed = 3000 + currentCount * 29 + solitaryAttempts,
                    colorDark = cDark,
                    colorMid = cMid,
                    colorLight = cLight,
                    shadowOffsetX = 2.2f + (currentCount % 3) * 0.4f,
                    shadowOffsetY = 3.0f + (currentCount % 4) * 0.3f,
                    minPreset = tier
                )
                solitaryPlaced++
            }

            // 6. Sector storytelling props (abandoned outpost history & lush oasis palms/reeds, strictly collision-clear)
            val sectorAnchorCandidates = buildList {
                engine.stage1Exploration?.sectors?.forEach { sector ->
                    when (sector.spec.id) {
                        "s1_nw_oasis" -> {
                            add(Triple(sector.x - 148f, sector.y - 14f, Stage1StoryKind.OASIS_PALM_CLUSTER))
                            add(Triple(sector.x + 128f, sector.y - 95f, Stage1StoryKind.OASIS_REED_CLUMP))
                            add(Triple(sector.x - 146f, sector.y - 102f, Stage1StoryKind.OASIS_REED_CLUMP))
                            add(Triple(sector.x + 116f, sector.y + 118f, Stage1StoryKind.OASIS_PALM_CLUSTER))
                        }
                        "s1_north_watchtower" -> {
                            add(Triple(sector.x - 118f, sector.y - 88f, Stage1StoryKind.WATCHTOWER_ANCHOR))
                            add(Triple(sector.x + 118f, sector.y - 88f, Stage1StoryKind.WATCHTOWER_ANCHOR))
                            add(Triple(sector.x - 134f, sector.y + 92f, Stage1StoryKind.FUEL_DRUM_CLUSTER))
                            add(Triple(sector.x + 126f, sector.y + 96f, Stage1StoryKind.PALLET_SKID))
                        }
                        "s1_west_convoy" -> {
                            add(Triple(sector.x - 112f, sector.y - 96f, Stage1StoryKind.ROLLED_TARP))
                            add(Triple(sector.x + 104f, sector.y - 108f, Stage1StoryKind.FUEL_DRUM_CLUSTER))
                            add(Triple(sector.x - 122f, sector.y + 104f, Stage1StoryKind.PALLET_SKID))
                            add(Triple(sector.x + 118f, sector.y + 104f, Stage1StoryKind.ROLLED_TARP))
                        }
                        "s1_east_depot" -> {
                            add(Triple(sector.x - 126f, sector.y - 104f, Stage1StoryKind.PALLET_SKID))
                            add(Triple(sector.x + 124f, sector.y - 106f, Stage1StoryKind.FUEL_DRUM_CLUSTER))
                            add(Triple(sector.x - 124f, sector.y + 108f, Stage1StoryKind.ROLLED_TARP))
                            add(Triple(sector.x + 126f, sector.y + 102f, Stage1StoryKind.PALLET_SKID))
                        }
                        else -> {
                            add(Triple(sector.x - 114f, sector.y - 98f, Stage1StoryKind.CONDUIT_HATCH))
                            add(Triple(sector.x + 114f, sector.y + 98f, Stage1StoryKind.CONDUIT_HATCH))
                            add(Triple(sector.x - 126f, sector.y + 92f, Stage1StoryKind.FUEL_DRUM_CLUSTER))
                            add(Triple(sector.x + 120f, sector.y - 96f, Stage1StoryKind.PALLET_SKID))
                        }
                    }
                }
                // Central outpost approach storytelling props outside main landing lanes
                add(Triple(engine.activeMap.playerSpawnX - 285f, engine.activeMap.playerSpawnY - 210f, Stage1StoryKind.PALLET_SKID))
                add(Triple(engine.activeMap.playerSpawnX + 290f, engine.activeMap.playerSpawnY + 215f, Stage1StoryKind.FUEL_DRUM_CLUSTER))
                add(Triple(engine.activeMap.playerSpawnX - 310f, engine.activeMap.playerSpawnY + 215f, Stage1StoryKind.ROLLED_TARP))
                add(Triple(engine.activeMap.playerSpawnX + 295f, engine.activeMap.playerSpawnY - 215f, Stage1StoryKind.CONDUIT_HATCH))
            }

            sectorAnchorCandidates.forEachIndexed { idx, (candX, candY, kind) ->
                val resolved = findClearStorySpot(
                    targetX = candX,
                    targetY = candY,
                    engine = engine,
                    decorItems = decor,
                    storyProps = storyProps,
                    margin = 48f
                )
                if (resolved != null) {
                    val (rx, ry) = resolved
                    val isOasisFlora = kind == Stage1StoryKind.OASIS_PALM_CLUSTER || kind == Stage1StoryKind.OASIS_REED_CLUMP
                    storyProps += Stage1StoryProp(
                        x = rx,
                        y = ry,
                        radius = if (kind == Stage1StoryKind.OASIS_PALM_CLUSTER) 34f else 22f + (idx % 3) * 4f,
                        rotationDeg = ((idx * 53) % 360).toFloat(),
                        kind = kind,
                        seed = 700 + idx * 19,
                        minPreset = if (isOasisFlora || idx % 2 == 0) GraphicsPreset.LOW else GraphicsPreset.MEDIUM
                    )
                }
            }

            // 7. Faded painted road chevrons & outpost sector directional markings (guiding curiosity organically)
            val spawnX = engine.activeMap.playerSpawnX
            val spawnY = engine.activeMap.playerSpawnY
            roadMarkings += Stage1RoadMarking(spawnX - 340f, spawnY, 180f, "CONVOY", 0x52E6C574, GraphicsPreset.LOW)
            roadMarkings += Stage1RoadMarking(spawnX + 340f, spawnY, 0f, "DEPOT", 0x52E6C574, GraphicsPreset.LOW)
            roadMarkings += Stage1RoadMarking(spawnX, spawnY - 310f, -90f, "OP-01", 0x52E6C574, GraphicsPreset.LOW)
            roadMarkings += Stage1RoadMarking(spawnX, spawnY + 310f, 90f, "RELAY", 0x52E6C574, GraphicsPreset.LOW)
            roadMarkings += Stage1RoadMarking(spawnX - 880f, spawnY, 180f, "W-04", 0x44DCC38C, GraphicsPreset.MEDIUM)
            roadMarkings += Stage1RoadMarking(spawnX + 880f, spawnY, 0f, "BAY-2", 0x44DCC38C, GraphicsPreset.MEDIUM)

            // 8. Warm afternoon sunlit desert & sector-tinted ambient lighting pools
            lightPools += Stage1WarmLightPool(
                x = spawnX,
                y = spawnY,
                radius = 450f,
                coreArgb = 0x28FFE0A6,
                edgeArgb = 0x00FFE0A6,
                minPreset = GraphicsPreset.LOW
            )
            lightPools += Stage1WarmLightPool(
                x = engine.activeMap.bossArenaCenterX,
                y = engine.activeMap.bossArenaCenterY,
                radius = 460f,
                coreArgb = 0x24FFD28A,
                edgeArgb = 0x00FFD28A,
                minPreset = GraphicsPreset.MEDIUM
            )
            engine.stage1Exploration?.sectors?.forEach { sector ->
                val isOasis = sector.spec.id == "s1_nw_oasis"
                lightPools += Stage1WarmLightPool(
                    x = sector.x,
                    y = sector.y,
                    radius = 320f,
                    coreArgb = if (isOasis) 0x2699F6E4 else 0x22FDE68A,
                    edgeArgb = 0x00000000,
                    minPreset = GraphicsPreset.MEDIUM
                )
            }

            // 9. Desert heat shimmer zones over sun-baked asphalt stretches & southern flats (HIGH/ULTRA)
            heatZones += Stage1HeatShimmerZone(spawnX - 760f, spawnY - 24f, 220f, 74f, 0.2f, GraphicsPreset.HIGH)
            heatZones += Stage1HeatShimmerZone(spawnX + 760f, spawnY + 18f, 220f, 74f, 1.8f, GraphicsPreset.HIGH)
            heatZones += Stage1HeatShimmerZone(spawnX - 18f, spawnY - 640f, 130f, 120f, 3.1f, GraphicsPreset.HIGH)
            heatZones += Stage1HeatShimmerZone(spawnX + 24f, spawnY + 680f, 150f, 130f, 4.4f, GraphicsPreset.HIGH)
            heatZones += Stage1HeatShimmerZone(1460f, 2380f, 260f, 120f, 2.5f, GraphicsPreset.ULTRA)
            heatZones += Stage1HeatShimmerZone(2780f, 2380f, 260f, 120f, 5.2f, GraphicsPreset.ULTRA)

            // 10. Soft drifting desert cloud shadows (rendered cleanly with feathered gradient in world space)
            cloudShadows += Stage1CloudShadow(0.18f, 0.28f, 480f, 280f, 18f, 7f, 34)
            cloudShadows += Stage1CloudShadow(0.62f, 0.18f, 540f, 310f, 15f, 6f, 30)
            cloudShadows += Stage1CloudShadow(0.84f, 0.56f, 440f, 250f, 22f, 8f, 32)
            cloudShadows += Stage1CloudShadow(0.36f, 0.72f, 580f, 330f, 16f, 6f, 36)
            cloudShadows += Stage1CloudShadow(0.10f, 0.88f, 410f, 240f, 20f, 7f, 28)

            // 11. Subtle animated drifting desert dust wisps & wind-driven sand/silt particles
            repeat(12) { idx ->
                wisps += Stage1DustWisp(
                    baseX = ((idx * 0.157f) % 1.0f),
                    baseY = ((idx * 0.271f + 0.06f) % 1.0f),
                    length = 120f + (idx % 4) * 58f,
                    thickness = 16f + (idx % 3) * 11f,
                    speed = 0.024f + (idx % 3) * 0.011f,
                    phase = idx * 1.15f,
                    alpha = 18 + (idx % 3) * 6
                )
            }

            repeat(44) { idx ->
                val tier = when {
                    idx < 14 -> GraphicsPreset.MEDIUM
                    idx < 28 -> GraphicsPreset.HIGH
                    else -> GraphicsPreset.ULTRA
                }
                val speedX = 0.042f + (idx % 5) * 0.015f + (if (tier == GraphicsPreset.ULTRA) 0.010f else 0f)
                val speedY = -speedX * 0.194f // Matches ~ -11 degree desert wind vector
                val hasStreak = tier != GraphicsPreset.MEDIUM && (idx % 3 == 1)
                val isGlint = tier != GraphicsPreset.MEDIUM && (idx % 4 == 0)
                windDustParticles += Stage1WindDustParticle(
                    baseNx = 0.05f + rng.nextFloat() * 0.96f,
                    baseNy = 0.05f + rng.nextFloat() * 0.96f,
                    radiusPx = if (isGlint) 1.5f + (idx % 3) * 0.3f else 1.15f + (idx % 4) * 0.28f,
                    streakLengthPx = if (hasStreak) 18f + (idx % 4) * 5.5f else 0f,
                    speedX = speedX,
                    speedY = speedY,
                    wobbleFreq = 0.75f + (idx % 4) * 0.22f,
                    wobbleAmp = 0.008f + (idx % 3) * 0.004f,
                    phase = idx * 0.83f,
                    alpha = when (tier) {
                        GraphicsPreset.LOW -> 0
                        GraphicsPreset.MEDIUM -> 26 + (idx % 3) * 6
                        GraphicsPreset.HIGH -> 32 + (idx % 4) * 7
                        GraphicsPreset.ULTRA -> 36 + (idx % 4) * 7
                    },
                    isSunlitGlint = isGlint,
                    minPreset = tier
                )
            }

            return Stage1DesertSceneLayout(
                organicPatches = patches,
                sectorWashes = sectorWashes,
                sandDrifts = sandDrifts,
                windWaveBands = windWaves,
                roadEdgeWear = roadWear,
                groundCracks = cracks,
                tireTracks = tireTracks,
                roadMarkings = roadMarkings,
                decorItems = decor,
                desertBushes = desertBushes,
                storyProps = storyProps,
                heatShimmerZones = heatZones,
                cloudShadows = cloudShadows,
                lightPools = lightPools,
                dustWisps = wisps,
                windDustParticles = windDustParticles
            )
        }

        private fun findClearStorySpot(
            targetX: Float,
            targetY: Float,
            engine: GameEngine,
            decorItems: List<Stage1DesertDecorItem>,
            storyProps: List<Stage1StoryProp>,
            margin: Float
        ): Pair<Float, Float>? {
            fun isClear(x: Float, y: Float): Boolean {
                if (x < 90f || x > engine.worldWidth - 90f || y < 90f || y > engine.worldHeight - 90f) return false
                if (hypot(x - engine.activeMap.playerSpawnX, y - engine.activeMap.playerSpawnY) < 190f) return false
                if (isInsideAnyLane(x, y, engine.mapLanes, margin = 20f)) return false
                if (isNearObstacle(x, y, engine.obstacles, margin = margin)) return false
                if (isNearBarbedWire(x, y, engine.barbedWireStrips, margin = 42f)) return false
                if (isNearSectorBeacon(x, y, engine.stage1Exploration, margin = 76f)) return false
                for (i in decorItems.indices) {
                    val item = decorItems[i]
                    if (hypot(x - item.x, y - item.y) < item.radius + 34f) return false
                }
                for (i in storyProps.indices) {
                    val existing = storyProps[i]
                    if (hypot(x - existing.x, y - existing.y) < existing.radius + 42f) return false
                }
                // Keep compound doorway thresholds clear while allowing deep courtyard interior or outer yard
                for (z in engine.mapFloorZones) {
                    val onWallBandX = x in (z.x - 48f)..(z.x + z.w + 48f) && y in (z.y - 48f)..(z.y + z.h + 48f)
                    if (onWallBandX) {
                        val safelyInsideCourtyard = x in (z.x + 76f)..(z.x + z.w - 76f) &&
                            y in (z.y + 76f)..(z.y + z.h - 76f)
                        if (!safelyInsideCourtyard) return false
                    }
                }
                return true
            }
            if (isClear(targetX, targetY)) return targetX to targetY
            for (r in 1..4) {
                val dist = r * 42f
                for (step in 0 until 8) {
                    val ang = (step.toFloat() / 8f) * (2f * PI.toFloat())
                    val cx = targetX + cos(ang) * dist
                    val cy = targetY + sin(ang) * dist
                    if (isClear(cx, cy)) return cx to cy
                }
            }
            return null
        }

        private fun createOrganicPatch(
            x: Float,
            y: Float,
            radius: Float,
            kind: Stage1SurfaceKind,
            rng: Random,
            minPreset: GraphicsPreset
        ): Stage1OrganicTerrainPatch {
            val pts = 16
            val radialOffsets = FloatArray(pts) {
                0.76f + rng.nextFloat() * 0.42f
            }
            val outer = buildOrganicLoopPath(x, y, radius * 1.24f, radialOffsets)
            val mid = buildOrganicLoopPath(x, y, radius * 0.98f, radialOffsets)
            val inner = buildOrganicLoopPath(x, y, radius * 0.72f, radialOffsets)
            return Stage1OrganicTerrainPatch(
                x = x,
                y = y,
                radius = radius * 1.32f,
                kind = kind,
                ringOuterPath = outer,
                ringMidPath = mid,
                ringInnerPath = inner,
                minPreset = minPreset
            )
        }

        private fun buildOrganicLoopPath(
            cx: Float,
            cy: Float,
            baseRadius: Float,
            offsets: FloatArray
        ): Path {
            val count = offsets.size
            val xs = FloatArray(count)
            val ys = FloatArray(count)
            for (i in 0 until count) {
                val angle = (i.toDouble() / count) * (2.0 * PI)
                val r = baseRadius * offsets[i]
                xs[i] = cx + (cos(angle) * r).toFloat()
                ys[i] = cy + (sin(angle) * r).toFloat()
            }
            val path = Path()
            val startMidX = (xs[count - 1] + xs[0]) * 0.5f
            val startMidY = (ys[count - 1] + ys[0]) * 0.5f
            path.moveTo(startMidX, startMidY)
            for (i in 0 until count) {
                val next = (i + 1) % count
                val midX = (xs[i] + xs[next]) * 0.5f
                val midY = (ys[i] + ys[next]) * 0.5f
                path.quadTo(xs[i], ys[i], midX, midY)
            }
            path.close()
            return path
        }

        private fun buildSandTongue(
            x: Float,
            y: Float,
            length: Float,
            thickness: Float,
            angleDeg: Float,
            isLightHighlight: Boolean,
            minPreset: GraphicsPreset
        ): Stage1SandDriftTongue {
            val rad = angleDeg * (PI.toFloat() / 180f)
            val ca = cos(rad)
            val sa = sin(rad)
            val nx = -sa
            val ny = ca
            val hl = length * 0.5f
            val ht = thickness * 0.5f

            // Gentle undulating S-curve sand ripple ribbon (avoids sharp diamond shards)
            val path = Path()
            path.moveTo(x - ca * hl, y - sa * hl + ny * ht * 0.15f)
            path.cubicTo(
                x - ca * hl * 0.35f + nx * ht * 0.95f,
                y - sa * hl * 0.35f + ny * ht * 0.95f,
                x + ca * hl * 0.25f + nx * ht * 0.65f,
                y + sa * hl * 0.25f + ny * ht * 0.65f,
                x + ca * hl,
                y + sa * hl - ny * ht * 0.10f
            )
            path.cubicTo(
                x + ca * hl * 0.35f - nx * ht * 0.72f,
                y + sa * hl * 0.35f - ny * ht * 0.72f,
                x - ca * hl * 0.30f - nx * ht * 0.50f,
                y - sa * hl * 0.30f - ny * ht * 0.50f,
                x - ca * hl,
                y - sa * hl + ny * ht * 0.15f
            )
            path.close()
            return Stage1SandDriftTongue(
                path = path,
                x = x,
                y = y,
                maxExtent = maxOf(length, thickness) * 0.7f,
                isLightHighlight = isLightHighlight,
                minPreset = minPreset
            )
        }

        private fun buildWindWaveBand(
            cx: Float,
            cy: Float,
            span: Float,
            angleDeg: Float,
            strokeWidth: Float,
            isHighlight: Boolean,
            minPreset: GraphicsPreset
        ): Stage1WindWaveBand {
            val rad = angleDeg * (PI.toFloat() / 180f)
            val ca = cos(rad)
            val sa = sin(rad)
            val nx = -sa
            val ny = ca
            val hs = span * 0.5f
            val amp = span * 0.085f
            val path = Path().apply {
                moveTo(cx - ca * hs, cy - sa * hs)
                cubicTo(
                    cx - ca * hs * 0.35f + nx * amp,
                    cy - sa * hs * 0.35f + ny * amp,
                    cx + ca * hs * 0.35f - nx * amp,
                    cy + sa * hs * 0.35f - ny * amp,
                    cx + ca * hs,
                    cy + sa * hs
                )
            }
            return Stage1WindWaveBand(
                path = path,
                x = cx,
                y = cy,
                halfSpan = hs + 14f,
                strokeWidth = strokeWidth,
                isHighlight = isHighlight,
                minPreset = minPreset
            )
        }

        private fun buildRoadEdgeWear(
            cx: Float,
            cy: Float,
            horizontalLane: Boolean,
            onMinEdge: Boolean,
            span: Float,
            depth: Float,
            rng: Random,
            isSandEncroach: Boolean,
            minPreset: GraphicsPreset
        ): Stage1RoadEdgeWear {
            val path = Path()
            val dir = if (onMinEdge) 1f else -1f
            val hs = span * 0.5f
            val d1 = depth * (0.75f + rng.nextFloat() * 0.45f) * dir
            val d2 = depth * (0.45f + rng.nextFloat() * 0.50f) * dir
            if (horizontalLane) {
                path.moveTo(cx - hs, cy - dir * 7f)
                path.lineTo(cx + hs, cy - dir * 7f)
                path.cubicTo(
                    cx + hs * 0.65f, cy + d2 * 0.8f,
                    cx + hs * 0.15f, cy + d1,
                    cx - hs * 0.25f, cy + d1 * 0.85f
                )
                path.quadTo(cx - hs * 0.72f, cy + d2 * 0.5f, cx - hs, cy - dir * 7f)
                path.close()
                return Stage1RoadEdgeWear(
                    path = path,
                    minX = cx - hs - 4f,
                    minY = cy - depth - 9f,
                    maxX = cx + hs + 4f,
                    maxY = cy + depth + 9f,
                    isSandEncroach = isSandEncroach,
                    minPreset = minPreset
                )
            } else {
                path.moveTo(cx - dir * 7f, cy - hs)
                path.lineTo(cx - dir * 7f, cy + hs)
                path.cubicTo(
                    cx + d2 * 0.8f, cy + hs * 0.65f,
                    cx + d1, cy + hs * 0.15f,
                    cx + d1 * 0.85f, cy - hs * 0.25f
                )
                path.quadTo(cx + d2 * 0.5f, cy - hs * 0.72f, cx - dir * 7f, cy - hs)
                path.close()
                return Stage1RoadEdgeWear(
                    path = path,
                    minX = cx - depth - 9f,
                    minY = cy - hs - 4f,
                    maxX = cx + depth + 9f,
                    maxY = cy + hs + 4f,
                    isSandEncroach = isSandEncroach,
                    minPreset = minPreset
                )
            }
        }

        private fun buildGroundCrack(
            startX: Float,
            startY: Float,
            segments: Int,
            segLen: Float,
            rng: Random,
            strokeWidth: Float,
            alpha: Int,
            minPreset: GraphicsPreset
        ): Stage1GroundCrack {
            val path = Path()
            var x = startX
            var y = startY
            var ang = rng.nextFloat() * 2f * PI.toFloat()
            var minX = x
            var maxX = x
            var minY = y
            var maxY = y
            path.moveTo(x, y)
            for (s in 0 until segments) {
                ang += (rng.nextFloat() - 0.5f) * 1.15f
                x += cos(ang) * segLen
                y += sin(ang) * segLen
                path.lineTo(x, y)
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                if (s == 1 && segments >= 4) {
                    val branchAng = ang + if (rng.nextBoolean()) 0.75f else -0.75f
                    val bx = x + cos(branchAng) * segLen * 0.65f
                    val by = y + sin(branchAng) * segLen * 0.65f
                    path.lineTo(bx, by)
                    path.moveTo(x, y)
                    if (bx < minX) minX = bx
                    if (bx > maxX) maxX = bx
                    if (by < minY) minY = by
                    if (by > maxY) maxY = by
                }
            }
            return Stage1GroundCrack(
                path = path,
                minX = minX - 6f,
                minY = minY - 6f,
                maxX = maxX + 6f,
                maxY = maxY + 6f,
                strokeWidth = strokeWidth,
                alpha = alpha,
                minPreset = minPreset
            )
        }

        private fun isInsideAnyLane(x: Float, y: Float, lanes: List<MapLane>, margin: Float): Boolean {
            for (i in lanes.indices) {
                val l = lanes[i]
                if (x in (l.x - margin)..(l.x + l.w + margin) && y in (l.y - margin)..(l.y + l.h + margin)) {
                    return true
                }
            }
            return false
        }

        private fun isInsideFloorZone(x: Float, y: Float, zones: List<FloorZone>, margin: Float): Boolean {
            for (i in zones.indices) {
                val f = zones[i]
                if (x in (f.x - margin)..(f.x + f.w + margin) && y in (f.y - margin)..(f.y + f.h + margin)) {
                    return true
                }
            }
            return false
        }

        private fun isInsideConcretePad(x: Float, y: Float, pads: List<ConcretePad>, margin: Float): Boolean {
            for (i in pads.indices) {
                val p = pads[i]
                if (x in (p.x - margin)..(p.x + p.w + margin) && y in (p.y - margin)..(p.y + p.h + margin)) {
                    return true
                }
            }
            return false
        }

        private fun isNearObstacle(x: Float, y: Float, obstacles: List<Obstacle>, margin: Float): Boolean {
            for (i in obstacles.indices) {
                val o = obstacles[i]
                val cx = x.coerceIn(o.x, o.x + o.w)
                val cy = y.coerceIn(o.y, o.y + o.h)
                if (hypot(x - cx, y - cy) < margin) return true
            }
            return false
        }

        private fun isNearBarbedWire(x: Float, y: Float, strips: List<BarbedWireStrip>, margin: Float): Boolean {
            for (i in strips.indices) {
                val s = strips[i]
                val cx = x.coerceIn(s.x, s.x + s.w)
                if (hypot(x - cx, y - s.y) < margin) return true
            }
            return false
        }

        private fun isNearSectorBeacon(x: Float, y: Float, exploration: Stage1ExplorationState?, margin: Float): Boolean {
            val sectors = exploration?.sectors ?: return false
            for (i in sectors.indices) {
                val s = sectors[i]
                if (hypot(x - s.x, y - s.y) < margin) return true
            }
            return false
        }
    }
}
