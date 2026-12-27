package com.example.game

import java.util.ArrayDeque
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class ConcretePad(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
)

data class BarbedWireStrip(
    val x: Float,
    val y: Float,
    val w: Float
)

data class GeneratedBattlefieldMap(
    val mapTheme: StageMapTheme,
    val mapSeed: Long,
    val stageGlobalIndex: Int,
    val chapterIndex: Int,
    val style: ObstacleStyle,
    val archetypeId: String,
    val archetypeName: String,
    val layoutFingerprint: MapFingerprint,
    val playerSpawnX: Float,
    val playerSpawnY: Float,
    val bossArenaCenterX: Float,
    val bossArenaCenterY: Float,
    val bossArenaRadius: Float,
    val lanes: List<MapLane>,
    val pads: List<ConcretePad>,
    val floorZones: List<FloorZone>,
    val envProps: List<EnvProp>,
    val barbedWireStrips: List<BarbedWireStrip>,
    val obstacles: MutableList<Obstacle>,
    val groundPatches: List<GroundPatch>,
    val landmarks: List<MapLandmark>,
    val enemySpawnPoints: List<Pair<Float, Float>>,
    val worldWidth: Float = MapBuilder.WORLD_WIDTH,
    val worldHeight: Float = MapBuilder.WORLD_HEIGHT
)

object MapBuilder {
    const val WORLD_WIDTH = 4200f
    const val WORLD_HEIGHT = 3000f
    const val SPAWN_X = 2100f
    const val SPAWN_Y = 1500f

    const val H_ROAD_Y = 1420f
    const val H_ROAD_H = 160f
    const val V_ROAD_X = 2020f
    const val V_ROAD_W = 160f

    private const val WORLD_MARGIN = 110f
    private const val SPAWN_CLEAR_RADIUS = 235f
    private const val OBSTACLE_GAP_MARGIN = 32f
    private const val GRID_CELL = 100f
    private const val GRID_COLS = 42
    private const val GRID_ROWS = 30
    private const val NAV_INFLATE = 30f
    private const val SIMILARITY_THRESHOLD = 0.72f

    fun buildMap(
        stage: StageSpec,
        avoidFingerprints: Collection<MapFingerprint> = emptyList()
    ): GeneratedBattlefieldMap {
        if (StageVisualDefaults.usesSandboxEmptyEnvironment(stage)) {
            return buildEmptySandboxMap(stage)
        }
        val base = buildMapVariant(stage, variantIndex = 0)
        if (avoidFingerprints.isEmpty()) return base
        var best = base
        var bestMaxSim = avoidFingerprints.maxOfOrNull { base.layoutFingerprint.similarity(it) } ?: 0f
        if (bestMaxSim < SIMILARITY_THRESHOLD) return best

        for (variant in 1..3) {
            val candidate = buildMapVariant(stage, variantIndex = variant)
            val maxSim = avoidFingerprints.maxOfOrNull { candidate.layoutFingerprint.similarity(it) } ?: 0f
            if (maxSim < bestMaxSim) {
                best = candidate
                bestMaxSim = maxSim
            }
            if (maxSim < SIMILARITY_THRESHOLD) break
        }
        return best
    }

    /**
     * Builds a completely empty, neutral top-down 2D test arena for sandbox playtesting.
     * Contains clear dimensions, a centered player spawn point, zero obstacles, zero props,
     * zero landmarks, zero exploration sectors, and zero automatic enemy spawn points.
     */
    fun buildEmptySandboxMap(
        stage: StageSpec,
        worldW: Float = CampaignData.DEFAULT_SANDBOX_WORLD_WIDTH,
        worldH: Float = CampaignData.DEFAULT_SANDBOX_WORLD_HEIGHT
    ): GeneratedBattlefieldMap {
        val safeW = worldW.coerceAtLeast(1200f)
        val safeH = worldH.coerceAtLeast(900f)
        val spawnX = safeW * 0.5f
        val spawnY = safeH * 0.5f
        val emptyFingerprint = MapFingerprint.compute(
            archetypeId = "sandbox_empty",
            worldW = safeW,
            worldH = safeH,
            spawnX = spawnX,
            spawnY = spawnY,
            bossX = spawnX,
            bossY = spawnY,
            lanes = emptyList(),
            floors = emptyList(),
            obstacles = emptyList(),
            props = emptyList()
        )
        return GeneratedBattlefieldMap(
            mapTheme = stage.mapTheme,
            mapSeed = stage.mapSeed,
            stageGlobalIndex = stage.globalIndex,
            chapterIndex = stage.chapterIndex,
            style = ObstacleStyle.MILITARY,
            archetypeId = "sandbox_empty",
            archetypeName = "Exploration Sandbox World",
            layoutFingerprint = emptyFingerprint,
            playerSpawnX = spawnX,
            playerSpawnY = spawnY,
            bossArenaCenterX = spawnX,
            bossArenaCenterY = spawnY,
            bossArenaRadius = 0f,
            lanes = emptyList(),
            pads = emptyList(),
            floorZones = emptyList(),
            envProps = emptyList(),
            barbedWireStrips = emptyList(),
            obstacles = mutableListOf(),
            groundPatches = emptyList(),
            landmarks = emptyList(),
            enemySpawnPoints = emptyList(),
            worldWidth = safeW,
            worldHeight = safeH
        )
    }

    private fun buildMapVariant(stage: StageSpec, variantIndex: Int): GeneratedBattlefieldMap {
        val seedOffset = variantIndex * 7919L
        val rng = Random(stage.mapSeed + seedOffset)
        val bp = ChapterMapGenerators.createBlueprint(stage, rng)
        val plan = ChapterArchetypes.buildPlan(stage, bp, rng, variantIndex)
        val style = bp.style
        val bossClearRadius = if (stage.isBossStage) bp.bossArenaRadius else 0f

        val obstacles = mutableListOf<Obstacle>()
        var nextId = 1

        fun onLane(x: Float, y: Float, w: Float, h: Float, pad: Float = 20f): Boolean {
            for (lane in bp.lanes) {
                val sepX = x + w + pad <= lane.x || lane.x + lane.w + pad <= x
                val sepY = y + h + pad <= lane.y || lane.y + lane.h + pad <= y
                if (!sepX && !sepY) return true
            }
            return false
        }

        fun blocksCriticalZone(x: Float, y: Float, w: Float, h: Float, allowRingCover: Boolean = false): Boolean {
            if (x < WORLD_MARGIN || y < WORLD_MARGIN || x + w > WORLD_WIDTH - WORLD_MARGIN || y + h > WORLD_HEIGHT - WORLD_MARGIN) {
                return true
            }
            val cx = x + w * 0.5f
            val cy = y + h * 0.5f
            val diagPad = hypot(w * 0.5f, h * 0.5f)
            val spawnClear = if (allowRingCover) 185f else SPAWN_CLEAR_RADIUS
            if (hypot(cx - bp.playerSpawnX, cy - bp.playerSpawnY) < spawnClear + diagPad * 0.65f) {
                return true
            }
            if (bossClearRadius > 0f && hypot(cx - bp.bossArenaX, cy - bp.bossArenaY) < bossClearRadius + diagPad * 0.5f) {
                return true
            }
            return false
        }

        fun overlapsExisting(x: Float, y: Float, w: Float, h: Float, margin: Float = OBSTACLE_GAP_MARGIN): Boolean {
            for (o in obstacles) {
                val sepX = x + w + margin <= o.x || o.x + o.w + margin <= x
                val sepY = y + h + margin <= o.y || o.y + o.h + margin <= y
                if (!sepX && !sepY) return true
            }
            return false
        }

        fun addObstacle(
            x: Float,
            y: Float,
            w: Float,
            h: Float,
            kind: ObstacleKind,
            hp: Float = 9999f,
            destructible: Boolean = false,
            allowRingCover: Boolean = false,
            margin: Float = OBSTACLE_GAP_MARGIN,
            role: ObstacleRole = ObstacleRole.COVER_WALL
        ): Boolean {
            val sx = x.coerceIn(WORLD_MARGIN, WORLD_WIDTH - w - WORLD_MARGIN)
            val sy = y.coerceIn(WORLD_MARGIN, WORLD_HEIGHT - h - WORLD_MARGIN)
            if (blocksCriticalZone(sx, sy, w, h, allowRingCover)) return false
            if (overlapsExisting(sx, sy, w, h, margin)) return false
            obstacles += Obstacle(
                id = nextId++,
                x = sx,
                y = sy,
                w = w,
                h = h,
                kind = kind,
                hp = hp,
                maxHp = hp,
                destructible = destructible,
                blocksBullets = true,
                style = style,
                role = role
            )
            return true
        }

        val cKinds = arrayOf(
            ObstacleKind.CONTAINER_OLIVE,
            ObstacleKind.CONTAINER_RUST,
            ObstacleKind.CONTAINER_STEEL
        )
        fun containerKind(slot: Int) = cKinds[(stage.globalIndex + stage.chapterIndex + slot) % cKinds.size]

        // 1. Symmetric defensive cover ring around player staging zone (never sealing exits!)
        val ringDist = 270f + (stage.stageNumber % 4) * 24f
        val ringKind = when (stage.mapTheme) {
            StageMapTheme.DESERT_MILITARY, StageMapTheme.RUINED_CITY, StageMapTheme.DESERT_FRONTIER -> ObstacleKind.SANDBAG
            else -> ObstacleKind.CONCRETE
        }
        addObstacle(bp.playerSpawnX - ringDist - 90f, bp.playerSpawnY - 210f, 150f, 34f, ringKind, allowRingCover = true, role = ObstacleRole.COVER_WALL)
        addObstacle(bp.playerSpawnX + ringDist - 60f, bp.playerSpawnY - 210f, 150f, 34f, ringKind, allowRingCover = true, role = ObstacleRole.COVER_WALL)
        addObstacle(bp.playerSpawnX - ringDist - 90f, bp.playerSpawnY + 176f, 150f, 34f, ringKind, allowRingCover = true, role = ObstacleRole.COVER_WALL)
        addObstacle(bp.playerSpawnX + ringDist - 60f, bp.playerSpawnY + 176f, 150f, 34f, ringKind, allowRingCover = true, role = ObstacleRole.COVER_WALL)

        if (stage.mapTheme == StageMapTheme.DESERT_MILITARY) {
            val barrierDist = 470f + (stage.globalIndex % 3) * 90f
            val chKind = if (stage.globalIndex % 3 == 0) ObstacleKind.CONCRETE else ObstacleKind.SANDBAG
            addObstacle(bp.playerSpawnX - barrierDist, bp.playerSpawnY - 60f, 28f, 120f, chKind, role = ObstacleRole.SECURITY_AIRLOCK)
            addObstacle(bp.playerSpawnX + barrierDist - 28f, bp.playerSpawnY - 60f, 28f, 120f, chKind, role = ObstacleRole.SECURITY_AIRLOCK)
            addObstacle(bp.playerSpawnX - 60f, bp.playerSpawnY - barrierDist * 0.72f, 120f, 28f, chKind, role = ObstacleRole.SECURITY_AIRLOCK)
            addObstacle(bp.playerSpawnX - 60f, bp.playerSpawnY + barrierDist * 0.72f - 28f, 120f, 28f, chKind, role = ObstacleRole.SECURITY_AIRLOCK)
        }

        // 2. Place archetype architectural structures first (compounds, walls, pillars, wrecks, machinery)
        for (po in plan.plannedObstacles) {
            addObstacle(
                x = po.x,
                y = po.y,
                w = po.w,
                h = po.h,
                kind = po.kind,
                allowRingCover = po.allowRingCover,
                margin = po.margin,
                role = po.role
            )
        }

        // 3. Lightly populate secondary chapter pads without breaking archetype sightlines
        val padRole = when (stage.mapTheme) {
            StageMapTheme.ALIEN_JUNGLE, StageMapTheme.ALIEN_MOTHERSHIP -> ObstacleRole.ORGANIC_MASS
            StageMapTheme.ALIEN_DOMINION -> ObstacleRole.CRYSTAL_PYLON
            StageMapTheme.INDUSTRIAL_COMPLEX, StageMapTheme.SECRET_LABORATORY -> ObstacleRole.MACHINERY
            else -> ObstacleRole.BUNKER_STRUCTURE
        }
        bp.pads.forEachIndexed { idx, pad ->
            val padContainsSpawn = bp.playerSpawnX in pad.x..(pad.x + pad.w) && bp.playerSpawnY in pad.y..(pad.y + pad.h)
            val padContainsBoss = stage.isBossStage && bp.bossArenaX in pad.x..(pad.x + pad.w) && bp.bossArenaY in pad.y..(pad.y + pad.h)
            if (padContainsSpawn || padContainsBoss) return@forEachIndexed

            val horiz = rng.nextBoolean()
            val cW = if (horiz) 176f else 70f
            val cH = if (horiz) 70f else 176f
            repeat(6) {
                val tx = pad.x + 48f + rng.nextFloat() * (pad.w - cW - 96f).coerceAtLeast(10f)
                val ty = pad.y + 48f + rng.nextFloat() * (pad.h - cH - 96f).coerceAtLeast(10f)
                if (addObstacle(tx, ty, cW, cH, containerKind(idx), role = padRole)) return@repeat
            }
        }

        // 4. Chapter-varied outer field cover for long-range firefight pacing
        val extraCoverCount = when (stage.mapTheme) {
            StageMapTheme.ALIEN_JUNGLE, StageMapTheme.RUINED_CITY -> 14
            StageMapTheme.ARCTIC_RESEARCH, StageMapTheme.DESERT_FRONTIER -> 10
            else -> 12
        } + (stage.chapterIndex / 4)

        var placed = 0
        var attempts = 0
        while (placed < extraCoverCount && attempts < 140) {
            attempts++
            val roll = rng.nextFloat()
            val horiz = rng.nextBoolean()
            val (fw, fh, kind, role) = when {
                roll < 0.30f -> Quad(if (horiz) 170f else 70f, if (horiz) 70f else 170f, containerKind(placed), padRole)
                roll < 0.65f -> Quad(if (horiz) 136f else 34f, if (horiz) 34f else 136f, ObstacleKind.SANDBAG, ObstacleRole.COVER_WALL)
                else -> Quad(if (horiz) 128f else 34f, if (horiz) 34f else 128f, ObstacleKind.CONCRETE, ObstacleRole.COVER_WALL)
            }
            val tx = 200f + rng.nextFloat() * (WORLD_WIDTH - fw - 400f)
            val ty = 200f + rng.nextFloat() * (WORLD_HEIGHT - fh - 400f)
            if (!onLane(tx, ty, fw, fh, pad = 26f) && addObstacle(tx, ty, fw, fh, kind, role = role)) {
                placed++
            }
        }

        // 5. Destructible supply crates (preserve combat pickups!)
        var cratesPlaced = 0
        val starterOffsets = listOf(-260f to -140f, 210f to -140f, -260f to 96f, 210f to 96f)
        for ((ox, oy) in starterOffsets) {
            if (addObstacle(
                    bp.playerSpawnX + ox,
                    bp.playerSpawnY + oy,
                    48f,
                    48f,
                    ObstacleKind.CRATE,
                    hp = 45f,
                    destructible = true,
                    allowRingCover = true,
                    role = ObstacleRole.SUPPLY_CRATE
                )
            ) {
                cratesPlaced++
            }
        }
        var crateAttempts = 0
        while (cratesPlaced < 22 && crateAttempts < 150) {
            crateAttempts++
            val cx = 240f + rng.nextFloat() * (WORLD_WIDTH - 520f)
            val cy = 240f + rng.nextFloat() * (WORLD_HEIGHT - 520f)
            if (addObstacle(cx, cy, 48f, 48f, ObstacleKind.CRATE, hp = 45f, destructible = true, role = ObstacleRole.SUPPLY_CRATE)) {
                cratesPlaced++
            }
        }

        // 6. Safety validation: resolve safe player spawn & enemy spawns
        val (safeSpawnX, safeSpawnY) = ensureClearPoint(bp.playerSpawnX, bp.playerSpawnY, obstacles, clearRadius = 60f)
        val validEnemySpawns = bp.enemyCandidates.mapNotNull { (ex, ey) ->
            val sx = ex.coerceIn(WORLD_MARGIN, WORLD_WIDTH - WORLD_MARGIN)
            val sy = ey.coerceIn(WORLD_MARGIN, WORLD_HEIGHT - WORLD_MARGIN)
            if (hypot(sx - safeSpawnX, sy - safeSpawnY) < 420f) return@mapNotNull null
            ensureClearPoint(sx, sy, obstacles, clearRadius = 68f)
        }.ifEmpty {
            listOf(ensureClearPoint(WORLD_WIDTH - 160f, WORLD_HEIGHT - 160f, obstacles, clearRadius = 68f))
        }.distinctBy { (x, y) -> (x / 60f).toInt() to (y / 60f).toInt() }

        // 7. BFS connectivity validator: guarantee every enemy spawn & boss arena can reach player spawn!
        ensureConnectedCorridors(
            spawnX = safeSpawnX,
            spawnY = safeSpawnY,
            targets = validEnemySpawns + listOf(bp.bossArenaX to bp.bossArenaY),
            obstacles = obstacles
        )

        // 8. Biome ground patches & perimeter tactical strips
        val patches = buildGroundPatchesForBlueprint(stage, bp, rng)
        val strips = buildPerimeterStripsForBlueprint(bp, rng)
        val fingerprint = MapFingerprint.compute(
            archetypeId = plan.archetype.id,
            worldW = WORLD_WIDTH,
            worldH = WORLD_HEIGHT,
            spawnX = safeSpawnX,
            spawnY = safeSpawnY,
            bossX = bp.bossArenaX,
            bossY = bp.bossArenaY,
            lanes = bp.lanes,
            floors = plan.floors,
            obstacles = obstacles,
            props = plan.props
        )

        return GeneratedBattlefieldMap(
            mapTheme = stage.mapTheme,
            mapSeed = stage.mapSeed,
            stageGlobalIndex = stage.globalIndex,
            chapterIndex = stage.chapterIndex,
            style = style,
            archetypeId = plan.archetype.id,
            archetypeName = plan.archetype.displayName,
            layoutFingerprint = fingerprint,
            playerSpawnX = safeSpawnX,
            playerSpawnY = safeSpawnY,
            bossArenaCenterX = bp.bossArenaX,
            bossArenaCenterY = bp.bossArenaY,
            bossArenaRadius = bp.bossArenaRadius,
            lanes = bp.lanes,
            pads = bp.pads,
            floorZones = plan.floors,
            envProps = plan.props,
            barbedWireStrips = strips,
            obstacles = obstacles,
            groundPatches = patches,
            landmarks = bp.landmarks,
            enemySpawnPoints = validEnemySpawns
        )
    }

    private data class Quad(val w: Float, val h: Float, val kind: ObstacleKind, val role: ObstacleRole)

    private fun ensureClearPoint(
        x: Float,
        y: Float,
        obstacles: List<Obstacle>,
        clearRadius: Float
    ): Pair<Float, Float> {
        fun isClear(px: Float, py: Float): Boolean {
            if (px < WORLD_MARGIN || py < WORLD_MARGIN || px > WORLD_WIDTH - WORLD_MARGIN || py > WORLD_HEIGHT - WORLD_MARGIN) return false
            for (o in obstacles) {
                val cx = px.coerceIn(o.x, o.x + o.w)
                val cy = py.coerceIn(o.y, o.y + o.h)
                if (hypot(px - cx, py - cy) < clearRadius) return false
            }
            return true
        }
        val clampedX = x.coerceIn(WORLD_MARGIN, WORLD_WIDTH - WORLD_MARGIN)
        val clampedY = y.coerceIn(WORLD_MARGIN, WORLD_HEIGHT - WORLD_MARGIN)
        if (isClear(clampedX, clampedY)) return clampedX to clampedY

        for (step in 1..14) {
            val r = step * 55f
            for (dir in 0 until 12) {
                val a = (dir / 12.0) * Math.PI * 2.0
                val tx = clampedX + cos(a).toFloat() * r
                val ty = clampedY + sin(a).toFloat() * r
                if (isClear(tx, ty)) return tx to ty
            }
        }
        return clampedX to clampedY
    }

    private fun ensureConnectedCorridors(
        spawnX: Float,
        spawnY: Float,
        targets: List<Pair<Float, Float>>,
        obstacles: MutableList<Obstacle>
    ) {
        repeat(3) {
            val reachable = computeReachableGrid(spawnX, spawnY, obstacles)
            var clearedAny = false
            for ((tx, ty) in targets) {
                val col = (tx / GRID_CELL).toInt().coerceIn(0, GRID_COLS - 1)
                val row = (ty / GRID_CELL).toInt().coerceIn(0, GRID_ROWS - 1)
                if (reachable[row * GRID_COLS + col]) continue
                // Clear solid obstacles directly around target cell or crossing the line corridor
                val removed = obstacles.removeAll { o ->
                    !o.destructible && (
                        hypot(tx - tx.coerceIn(o.x, o.x + o.w), ty - ty.coerceIn(o.y, o.y + o.h)) < 135f ||
                            segmentIntersectsRect(spawnX, spawnY, tx, ty, o.x - 80f, o.y - 80f, o.x + o.w + 80f, o.y + o.h + 80f)
                        )
                }
                if (removed) clearedAny = true
            }
            if (!clearedAny) return
        }
    }

    fun isReachable(map: GeneratedBattlefieldMap, targetX: Float, targetY: Float): Boolean {
        val reachable = computeReachableGrid(map.playerSpawnX, map.playerSpawnY, map.obstacles)
        val col = (targetX / GRID_CELL).toInt().coerceIn(0, GRID_COLS - 1)
        val row = (targetY / GRID_CELL).toInt().coerceIn(0, GRID_ROWS - 1)
        return reachable[row * GRID_COLS + col]
    }

    private fun computeReachableGrid(
        startX: Float,
        startY: Float,
        obstacles: List<Obstacle>
    ): BooleanArray {
        val blocked = BooleanArray(GRID_COLS * GRID_ROWS)
        for (o in obstacles) {
            if (o.destructible) continue // destructible crates can be cleared by player fire
            val c0 = ((o.x - NAV_INFLATE) / GRID_CELL).toInt().coerceIn(0, GRID_COLS - 1)
            val c1 = ((o.x + o.w + NAV_INFLATE) / GRID_CELL).toInt().coerceIn(0, GRID_COLS - 1)
            val r0 = ((o.y - NAV_INFLATE) / GRID_CELL).toInt().coerceIn(0, GRID_ROWS - 1)
            val r1 = ((o.y + o.h + NAV_INFLATE) / GRID_CELL).toInt().coerceIn(0, GRID_ROWS - 1)
            for (r in r0..r1) {
                for (c in c0..c1) blocked[r * GRID_COLS + c] = true
            }
        }
        val sc = (startX / GRID_CELL).toInt().coerceIn(0, GRID_COLS - 1)
        val sr = (startY / GRID_CELL).toInt().coerceIn(0, GRID_ROWS - 1)
        blocked[sr * GRID_COLS + sc] = false

        val visited = BooleanArray(GRID_COLS * GRID_ROWS)
        val q = ArrayDeque<Int>()
        val startIdx = sr * GRID_COLS + sc
        visited[startIdx] = true
        q.add(startIdx)
        val dirs = intArrayOf(1, -1, GRID_COLS, -GRID_COLS)
        while (q.isNotEmpty()) {
            val cur = q.poll()!!
            val cr = cur / GRID_COLS
            val cc = cur % GRID_COLS
            for (d in dirs) {
                val nxt = cur + d
                if (nxt !in 0 until blocked.size) continue
                val nr = nxt / GRID_COLS
                val nc = nxt % GRID_COLS
                if (kotlin.math.abs(nr - cr) + kotlin.math.abs(nc - cc) != 1) continue
                if (!visited[nxt] && !blocked[nxt]) {
                    visited[nxt] = true
                    q.add(nxt)
                }
            }
        }
        return visited
    }

    private fun segmentIntersectsRect(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): Boolean {
        val steps = 120
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val px = x1 + (x2 - x1) * t
            val py = y1 + (y2 - y1) * t
            if (px in left..right && py in top..bottom) return true
        }
        return false
    }

    private fun buildPerimeterStripsForBlueprint(bp: ChapterLayoutBlueprint, rng: Random): List<BarbedWireStrip> {
        val strips = mutableListOf<BarbedWireStrip>()
        for (pad in bp.pads) {
            val topOrBottom = rng.nextBoolean()
            val wy = if (topOrBottom) (pad.y - 26f).coerceAtLeast(80f) else (pad.y + pad.h + 10f).coerceAtMost(WORLD_HEIGHT - 80f)
            val ww = (145f + rng.nextFloat() * 105f).coerceAtMost(pad.w * 0.6f)
            val wx = (pad.x + 28f + rng.nextFloat() * (pad.w - ww - 56f).coerceAtLeast(1f))
                .coerceIn(80f, WORLD_WIDTH - ww - 80f)
            strips += BarbedWireStrip(wx, wy, ww)
        }
        return strips
    }

    private fun buildGroundPatchesForBlueprint(
        stage: StageSpec,
        bp: ChapterLayoutBlueprint,
        rng: Random
    ): List<GroundPatch> {
        val patches = mutableListOf<GroundPatch>()
        val duneCount = when (stage.mapTheme) {
            StageMapTheme.ARCTIC_RESEARCH, StageMapTheme.DESERT_MILITARY, StageMapTheme.DESERT_FRONTIER -> 86
            StageMapTheme.SECRET_LABORATORY, StageMapTheme.ALIEN_MOTHERSHIP -> 42
            else -> 68
        }
        repeat(duneCount) {
            patches += GroundPatch(
                x = rng.nextFloat() * WORLD_WIDTH,
                y = rng.nextFloat() * WORLD_HEIGHT,
                rx = 110f + rng.nextFloat() * 230f,
                ry = 65f + rng.nextFloat() * 140f,
                rotation = rng.nextFloat() * 3.14f,
                isDark = rng.nextBoolean(),
                isScrub = false
            )
        }
        val scrubCount = when (stage.mapTheme) {
            StageMapTheme.ALIEN_JUNGLE -> 185
            StageMapTheme.SECRET_LABORATORY, StageMapTheme.ALIEN_MOTHERSHIP -> 26
            StageMapTheme.ARCTIC_RESEARCH -> 64
            else -> 112
        }
        repeat(scrubCount) {
            val px = 90f + rng.nextFloat() * (WORLD_WIDTH - 180f)
            val py = 90f + rng.nextFloat() * (WORLD_HEIGHT - 180f)
            val onAnyLane = bp.lanes.any { lane ->
                px in (lane.x - 28f)..(lane.x + lane.w + 28f) &&
                    py in (lane.y - 28f)..(lane.y + lane.h + 28f)
            }
            if (!onAnyLane) {
                patches += GroundPatch(
                    x = px,
                    y = py,
                    rx = 16f + rng.nextFloat() * 22f,
                    ry = 14f + rng.nextFloat() * 18f,
                    rotation = rng.nextFloat() * 6.28f,
                    isDark = rng.nextBoolean(),
                    isScrub = true
                )
            }
        }
        return patches
    }

    // Backwards-compatible helpers delegating to buildMap
    fun buildConcretePads(stageGlobalIndex: Int = 0): List<ConcretePad> =
        buildMap(CampaignData.getStage(stageGlobalIndex)).pads

    fun buildBarbedWireStrips(stageGlobalIndex: Int = 0): List<BarbedWireStrip> =
        buildMap(CampaignData.getStage(stageGlobalIndex)).barbedWireStrips

    fun buildObstacles(
        chapterIndex: Int = 0,
        stageGlobalIndex: Int = chapterIndex * CampaignData.STAGES_PER_CHAPTER
    ): MutableList<Obstacle> =
        buildMap(CampaignData.getStage(stageGlobalIndex)).obstacles

    fun buildGroundPatches(
        chapterIndex: Int = 0,
        stageGlobalIndex: Int = chapterIndex * CampaignData.STAGES_PER_CHAPTER
    ): List<GroundPatch> =
        buildMap(CampaignData.getStage(stageGlobalIndex)).groundPatches

    fun buildEnemySpawnPoints(): List<Pair<Float, Float>> =
        buildMap(CampaignData.getStage(0)).enemySpawnPoints

    fun angleVectorX(angle: Float): Float = cos(angle)
    fun angleVectorY(angle: Float): Float = sin(angle)
}
