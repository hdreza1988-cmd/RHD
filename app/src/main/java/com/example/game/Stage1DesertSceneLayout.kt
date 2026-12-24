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

/**
 * Deterministic, collision-safe, zero-per-frame-allocation scene geometry layout
 * built exclusively for Chapter 1 Stage 1 (4200 x 3000 desert outpost).
 */
class Stage1DesertSceneLayout private constructor(
    val organicPatches: List<Stage1OrganicTerrainPatch>,
    val sandDrifts: List<Stage1SandDriftTongue>,
    val windWaveBands: List<Stage1WindWaveBand>,
    val roadEdgeWear: List<Stage1RoadEdgeWear>,
    val groundCracks: List<Stage1GroundCrack>,
    val tireTracks: List<Stage1TireTrackSegment>,
    val decorItems: List<Stage1DesertDecorItem>,
    val lightPools: List<Stage1WarmLightPool>,
    val dustWisps: List<Stage1DustWisp>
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
            val sandDrifts = mutableListOf<Stage1SandDriftTongue>()
            val windWaves = mutableListOf<Stage1WindWaveBand>()
            val roadWear = mutableListOf<Stage1RoadEdgeWear>()
            val cracks = mutableListOf<Stage1GroundCrack>()
            val tireTracks = mutableListOf<Stage1TireTrackSegment>()
            val decor = mutableListOf<Stage1DesertDecorItem>()
            val lightPools = mutableListOf<Stage1WarmLightPool>()
            val wisps = mutableListOf<Stage1DustWisp>()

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

            // Natural sector ground transitions (e.g. gravel around West Convoy, sandstone around North Watchtower/South Relay/Oasis)
            engine.stage1Exploration?.sectors?.forEachIndexed { idx, sector ->
                val kind = when (sector.spec.id) {
                    "s1_west_convoy" -> Stage1SurfaceKind.COMPACTED_DIRT
                    "s1_nw_oasis" -> Stage1SurfaceKind.GRAVEL_BASIN
                    else -> Stage1SurfaceKind.WEATHERED_STONE
                }
                patches += createOrganicPatch(
                    x = sector.x,
                    y = sector.y,
                    radius = sector.spec.triggerRadius * 1.45f,
                    kind = kind,
                    rng = rng,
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

            // 6. Warm afternoon sunlit desert lighting pools
            lightPools += Stage1WarmLightPool(
                x = engine.activeMap.playerSpawnX,
                y = engine.activeMap.playerSpawnY,
                radius = 440f,
                coreArgb = 0x26FFE0A6,
                edgeArgb = 0x00FFE0A6,
                minPreset = GraphicsPreset.LOW
            )
            lightPools += Stage1WarmLightPool(
                x = engine.activeMap.bossArenaCenterX,
                y = engine.activeMap.bossArenaCenterY,
                radius = 460f,
                coreArgb = 0x22FFD28A,
                edgeArgb = 0x00FFD28A,
                minPreset = GraphicsPreset.MEDIUM
            )
            engine.stage1Exploration?.sectors?.forEach { sector ->
                val isOasis = sector.spec.id == "s1_nw_oasis"
                lightPools += Stage1WarmLightPool(
                    x = sector.x,
                    y = sector.y,
                    radius = 290f,
                    coreArgb = if (isOasis) 0x2499F6E4 else 0x20FDE68A,
                    edgeArgb = 0x00000000,
                    minPreset = GraphicsPreset.MEDIUM
                )
            }

            // 7. Subtle animated drifting desert dust wisps (screen-space fractional anchors)
            repeat(10) { idx ->
                wisps += Stage1DustWisp(
                    baseX = ((idx * 0.173f) % 1.0f),
                    baseY = ((idx * 0.291f + 0.08f) % 1.0f),
                    length = 110f + (idx % 4) * 55f,
                    thickness = 16f + (idx % 3) * 10f,
                    speed = 0.028f + (idx % 3) * 0.012f,
                    phase = idx * 1.15f,
                    alpha = 18 + (idx % 3) * 6
                )
            }

            return Stage1DesertSceneLayout(
                organicPatches = patches,
                sandDrifts = sandDrifts,
                windWaveBands = windWaves,
                roadEdgeWear = roadWear,
                groundCracks = cracks,
                tireTracks = tireTracks,
                decorItems = decor,
                lightPools = lightPools,
                dustWisps = wisps
            )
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
