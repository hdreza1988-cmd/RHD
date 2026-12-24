package com.example.game

import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

@Immutable
data class Stage1SectorSpec(
    val id: String,
    val name: String,
    val targetX: Float,
    val targetY: Float,
    val triggerRadius: Float,
    val rewardCredits: Int,
    val rewardXp: Int,
    val pickupKind: PickupKind
)

data class ResolvedStage1Sector(
    val spec: Stage1SectorSpec,
    val x: Float,
    val y: Float
)

data class Stage1DiscoveryEvent(
    val sector: ResolvedStage1Sector,
    val isFirstEver: Boolean,
    val allSectorsFoundBonus: Boolean
)

/**
 * Coarse 21×15 fog-of-war exploration grid covering the 4200×3000 Stage 1 desert map
 * (200px per tile). Stays strictly scoped to Chapter 1 — Stage 1.
 */
class Stage1FogGrid(
    val cols: Int = COLS,
    val rows: Int = ROWS,
    val worldWidth: Float = MapBuilder.WORLD_WIDTH,
    val worldHeight: Float = MapBuilder.WORLD_HEIGHT,
    val revealRadius: Float = REVEAL_RADIUS_PX
) {
    private val revealed = BooleanArray(cols * rows)

    var revealedCount: Int = 0
        private set

    fun isRevealed(col: Int, row: Int): Boolean {
        if (col !in 0 until cols || row !in 0 until rows) return false
        return revealed[row * cols + col]
    }

    fun isWorldPointRevealed(wx: Float, wy: Float): Boolean {
        val c = ((wx / worldWidth) * cols).toInt().coerceIn(0, cols - 1)
        val r = ((wy / worldHeight) * rows).toInt().coerceIn(0, rows - 1)
        return isRevealed(c, r)
    }

    fun cellCenterWorld(col: Int, row: Int): Pair<Float, Float> {
        val cw = worldWidth / cols
        val ch = worldHeight / rows
        return (col + 0.5f) * cw to (row + 0.5f) * ch
    }

    fun revealAround(wx: Float, wy: Float) {
        val cw = worldWidth / cols
        val ch = worldHeight / rows
        val minC = (((wx - revealRadius) / cw).toInt() - 1).coerceIn(0, cols - 1)
        val maxC = (((wx + revealRadius) / cw).toInt() + 1).coerceIn(0, cols - 1)
        val minR = (((wy - revealRadius) / ch).toInt() - 1).coerceIn(0, rows - 1)
        val maxR = (((wy + revealRadius) / ch).toInt() + 1).coerceIn(0, rows - 1)
        for (r in minR..maxR) {
            for (c in minC..maxC) {
                val idx = r * cols + c
                if (!revealed[idx]) {
                    val (cx, cy) = cellCenterWorld(c, r)
                    if (hypot(cx - wx, cy - wy) <= revealRadius) {
                        revealed[idx] = true
                        revealedCount++
                    }
                }
            }
        }
    }

    fun exploredFraction(): Float =
        (revealedCount.toFloat() / revealed.size.coerceAtLeast(1)).coerceIn(0f, 1f)

    fun snapshotList(): List<Boolean> = revealed.toList()

    companion object {
        const val COLS = 21
        const val ROWS = 15
        const val REVEAL_RADIUS_PX = 580f
    }
}

enum class Stage1BootSurface(
    val primaryDustRgb: Int,
    val secondaryDustRgb: Int,
    val gritRgb: Int,
    val dustAlphaScale: Float,
    val puffCount: Int,
    val gritCount: Int,
    val footprintAlpha: Float
) {
    SAND(
        primaryDustRgb = 0x00DEC08E,
        secondaryDustRgb = 0x00C89E62,
        gritRgb = 0x0093683B,
        dustAlphaScale = 1.00f,
        puffCount = 3,
        gritCount = 2,
        footprintAlpha = 0.88f
    ),
    DIRT(
        primaryDustRgb = 0x00BC885E,
        secondaryDustRgb = 0x009F6E47,
        gritRgb = 0x006F472B,
        dustAlphaScale = 0.85f,
        puffCount = 3,
        gritCount = 1,
        footprintAlpha = 0.72f
    ),
    STONE(
        primaryDustRgb = 0x00CFC1A8,
        secondaryDustRgb = 0x00B8A78B,
        gritRgb = 0x007E705B,
        dustAlphaScale = 0.56f,
        puffCount = 2,
        gritCount = 1,
        footprintAlpha = 0.28f
    ),
    CONCRETE(
        primaryDustRgb = 0x00BDB4A4,
        secondaryDustRgb = 0x00A49B8C,
        gritRgb = 0x006E675C,
        dustAlphaScale = 0.42f,
        puffCount = 2,
        gritCount = 0,
        footprintAlpha = 0.16f
    )
}

class Stage1Footprint(
    var x: Float = 0f,
    var y: Float = 0f,
    var angle: Float = 0f,
    var isLeft: Boolean = false,
    var alpha: Float = 0f,
    var scale: Float = GameEngine.DEFAULT_STAGE1_PLAYER_VISUAL_SCALE,
    var surface: Stage1BootSurface = Stage1BootSurface.SAND
) {
    fun reset(
        x: Float,
        y: Float,
        angle: Float,
        isLeft: Boolean,
        alpha: Float,
        scale: Float,
        surface: Stage1BootSurface
    ) {
        this.x = x
        this.y = y
        this.angle = angle
        this.isLeft = isLeft
        this.alpha = alpha
        this.scale = scale
        this.surface = surface
    }
}

class Stage1DustPuff(
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var startRadius: Float = 3f,
    var maxRadius: Float = 10f,
    var radius: Float = 3f,
    var life: Float = 0f,
    var maxLife: Float = 0.65f,
    var alpha: Float = 0f,
    var peakAlpha: Float = 0.65f,
    var colorRgb: Int = 0x00DEC08E,
    var isGrit: Boolean = false,
    var rotationDeg: Float = 0f
) {
    fun reset(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        startRadius: Float,
        maxRadius: Float,
        maxLife: Float,
        peakAlpha: Float,
        colorRgb: Int,
        isGrit: Boolean,
        rotationDeg: Float
    ) {
        this.x = x
        this.y = y
        this.vx = vx
        this.vy = vy
        this.startRadius = startRadius
        this.maxRadius = maxRadius
        this.radius = startRadius
        this.life = 0f
        this.maxLife = maxLife.coerceAtLeast(0.12f)
        this.peakAlpha = peakAlpha
        this.alpha = peakAlpha * 0.65f
        this.colorRgb = colorRgb
        this.isGrit = isGrit
        this.rotationDeg = rotationDeg
    }
}

/**
 * Self-contained Stage 1 reconnaissance & fog-of-war state.
 * Never instantiated for Stages 2..150.
 */
class Stage1ExplorationState private constructor(
    val sectors: List<ResolvedStage1Sector>,
    val fogGrid: Stage1FogGrid,
    initialPersistedIds: Set<String>
) {
    val runDiscoveredIds: MutableSet<String> = linkedSetOf()
    val persistedDiscoveredIds: MutableSet<String> = initialPersistedIds.toMutableSet()

    // Zero-allocation reusable pools for footprints and dynamic boot dust particles
    val footprints: ArrayList<Stage1Footprint> = ArrayList(MAX_FOOTPRINTS)
    val dustPuffs: ArrayList<Stage1DustPuff> = ArrayList(MAX_DUST_PARTICLES)
    private val footprintFree = ArrayList<Stage1Footprint>(MAX_FOOTPRINTS).apply {
        repeat(MAX_FOOTPRINTS) { add(Stage1Footprint()) }
    }
    private val dustFree = ArrayList<Stage1DustPuff>(MAX_DUST_PARTICLES).apply {
        repeat(MAX_DUST_PARTICLES) { add(Stage1DustPuff()) }
    }

    private var hasLastFootPos = false
    private var lastFootX = 0f
    private var lastFootY = 0f
    private var nextFootIsLeft = false
    private var lastWalkCycleSign = 0
    private var rngState = 0x51A9E1D3
    private var dashDustCooldown = 0f

    var discoveryBannerText: String? = null
        private set
    var discoveryBannerTimer: Float = 0f
        private set
    var fullReconBonusClaimed: Boolean = false
        private set

    fun seedPersistedIds(ids: Set<String>) {
        val valid = Stage1ExplorationCatalog.SECTORS.mapTo(mutableSetOf()) { it.id }
        ids.filterTo(persistedDiscoveredIds) { it in valid }
    }

    val sectorProximities = FloatArray(sectors.size) { 0f }

    fun sectorRevealFactor(sectorId: String): Float {
        val idx = sectors.indexOfFirst { it.spec.id == sectorId }
        if (idx < 0) return 1f
        return sectorProximities[idx]
    }

    private fun nextRand01(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        return ((x and 0x7FFFFFFF).toFloat() / 2147483647f)
    }

    private fun recycleFootprintAt(index: Int) {
        val removed = footprints.removeAt(index)
        if (footprintFree.size < MAX_FOOTPRINTS) footprintFree.add(removed)
    }

    private fun recycleDustAt(index: Int) {
        val removed = dustPuffs.removeAt(index)
        if (dustFree.size < MAX_DUST_PARTICLES) dustFree.add(removed)
    }

    private fun acquireFootprint(): Stage1Footprint {
        if (footprints.size >= MAX_FOOTPRINTS) recycleFootprintAt(0)
        return if (footprintFree.isNotEmpty()) footprintFree.removeAt(footprintFree.lastIndex) else Stage1Footprint()
    }

    private fun acquireDust(): Stage1DustPuff {
        if (dustPuffs.size >= MAX_DUST_PARTICLES) recycleDustAt(0)
        return if (dustFree.isNotEmpty()) dustFree.removeAt(dustFree.lastIndex) else Stage1DustPuff()
    }

    /** Clears transient footprints & boot dust (useful for deterministic screenshot tests). */
    fun clearBootEffects() {
        while (footprints.isNotEmpty()) recycleFootprintAt(footprints.lastIndex)
        while (dustPuffs.isNotEmpty()) recycleDustAt(dustPuffs.lastIndex)
        hasLastFootPos = false
        dashDustCooldown = 0f
        lastWalkCycleSign = 0
    }

    /** Spawns a terrain-aware boot dust burst directly beneath a specific foot world position. */
    fun emitBootDustBurst(
        bootX: Float,
        bootY: Float,
        moveHeading: Float,
        visualScale: Float,
        surface: Stage1BootSurface,
        intensity: Float = 1f
    ) {
        val backX = -cos(moveHeading)
        val backY = -sin(moveHeading)
        val sideX = -backY
        val sideY = backX
        val clampInt = intensity.coerceIn(0.45f, 1.85f)

        val puffTotal = (surface.puffCount * (if (clampInt > 1.25f) 1.5f else 1f)).toInt().coerceIn(1, 5)
        for (i in 0 until puffTotal) {
            val spread = (nextRand01() - 0.5f) * 2f
            val fwdJitter = (nextRand01() - 0.35f) * 5.0f * visualScale
            val latJitter = spread * 4.5f * visualScale
            val sx = bootX + backX * (2.5f * visualScale + fwdJitter) + sideX * latJitter
            val sy = bootY + backY * (2.5f * visualScale + fwdJitter) + sideY * latJitter

            val baseSpeed = (16f + nextRand01() * 22f) * clampInt
            val vx = backX * baseSpeed + sideX * spread * 14f + WIND_DIR_X * (16f + nextRand01() * 14f)
            val vy = backY * baseSpeed + sideY * spread * 14f + WIND_DIR_Y * (16f + nextRand01() * 14f)

            val startR = (3.4f + nextRand01() * 2.4f) * visualScale
            val maxR = (10.0f + nextRand01() * 7.5f) * visualScale * (0.85f + clampInt * 0.25f)
            val maxLife = 0.52f + nextRand01() * 0.42f
            val peakAlpha = (0.34f + nextRand01() * 0.22f) * surface.dustAlphaScale * clampInt.coerceAtMost(1.35f)
            val rgb = if (i % 2 == 0) surface.primaryDustRgb else surface.secondaryDustRgb

            val dp = acquireDust()
            dp.reset(
                x = sx,
                y = sy,
                vx = vx,
                vy = vy,
                startRadius = startR,
                maxRadius = maxR,
                maxLife = maxLife,
                peakAlpha = peakAlpha.coerceAtMost(0.72f),
                colorRgb = rgb,
                isGrit = false,
                rotationDeg = nextRand01() * 360f
            )
            dustPuffs.add(dp)
        }

        val gritTotal = if (clampInt > 1.25f) surface.gritCount + 1 else surface.gritCount
        for (i in 0 until gritTotal) {
            val spread = (nextRand01() - 0.5f) * 2.2f
            val sx = bootX + backX * (1.8f * visualScale) + sideX * spread * 3.8f * visualScale
            val sy = bootY + backY * (1.8f * visualScale) + sideY * spread * 3.8f * visualScale
            val gSpeed = (34f + nextRand01() * 34f) * clampInt
            val vx = backX * gSpeed + sideX * spread * 24f + WIND_DIR_X * 14f
            val vy = backY * gSpeed + sideY * spread * 24f + WIND_DIR_Y * 14f
            val r = (1.15f + nextRand01() * 0.95f) * visualScale

            val grit = acquireDust()
            grit.reset(
                x = sx,
                y = sy,
                vx = vx,
                vy = vy,
                startRadius = r,
                maxRadius = r * 0.65f,
                maxLife = 0.28f + nextRand01() * 0.22f,
                peakAlpha = (0.72f * surface.dustAlphaScale).coerceIn(0.20f, 0.80f),
                colorRgb = surface.gritRgb,
                isGrit = true,
                rotationDeg = nextRand01() * 360f
            )
            dustPuffs.add(grit)
        }
    }

    fun update(
        playerX: Float,
        playerY: Float,
        dt: Float,
        moveSpeed: Float = 0f,
        bodyAngle: Float = 0f,
        walkPhase: Float = 0f,
        visualScaleMultiplier: Float = GameEngine.DEFAULT_STAGE1_PLAYER_VISUAL_SCALE,
        surface: Stage1BootSurface = Stage1BootSurface.SAND,
        isDashing: Boolean = false
    ): List<Stage1DiscoveryEvent> {
        if (discoveryBannerTimer > 0f) {
            discoveryBannerTimer = max(0f, discoveryBannerTimer - dt)
            if (discoveryBannerTimer == 0f) discoveryBannerText = null
        }
        fogGrid.revealAround(playerX, playerY)

        // Age & recycle footprints backwards in-place (zero iterator allocation)
        for (i in footprints.lastIndex downTo 0) {
            val fp = footprints[i]
            fp.alpha -= dt / 14.0f
            if (fp.alpha <= 0f) recycleFootprintAt(i)
        }

        // Age, drag, expand & drift boot dust particles backwards in-place
        val drag = kotlin.math.exp(-2.8f * dt)
        for (i in dustPuffs.lastIndex downTo 0) {
            val dp = dustPuffs[i]
            dp.life += dt
            if (dp.life >= dp.maxLife) {
                recycleDustAt(i)
                continue
            }
            val t = (dp.life / dp.maxLife).coerceIn(0f, 1f)
            dp.x += dp.vx * dt
            dp.y += dp.vy * dt
            dp.vx = dp.vx * drag + WIND_DIR_X * 12f * dt
            dp.vy = dp.vy * drag + WIND_DIR_Y * 12f * dt
            val easeOut = 1f - (1f - t) * (1f - t)
            dp.radius = dp.startRadius + (dp.maxRadius - dp.startRadius) * easeOut
            // Quick bloom in first 18% of lifetime, smooth fade out across remaining 82%
            val env = if (t < 0.18f) (t / 0.18f) else (1f - (t - 0.18f) / 0.82f)
            dp.alpha = (dp.peakAlpha * env * (if (dp.isGrit) 1f else (1f - t * 0.25f))).coerceIn(0f, 1f)
        }

        if (!hasLastFootPos) {
            lastFootX = playerX
            lastFootY = playerY
            hasLastFootPos = true
        }

        val scale = visualScaleMultiplier.coerceIn(0.8f, 1.8f)
        val distMoved = hypot(playerX - lastFootX, playerY - lastFootY)
        val stepThreshold = 25f * (scale * 0.90f).coerceIn(0.95f, 1.35f)
        val walkCycleSin = sin(walkPhase)
        val curSign = when {
            walkCycleSin > 0.25f -> 1
            walkCycleSin < -0.25f -> -1
            else -> 0
        }
        val strideCrossed = moveSpeed > 32f && curSign != 0 && curSign != lastWalkCycleSign && distMoved > 14f

        if (distMoved >= stepThreshold || strideCrossed) {
            val heading = if (distMoved > 2f) {
                kotlin.math.atan2(playerY - lastFootY, playerX - lastFootX)
            } else {
                bodyAngle
            }
            val perpAngle = heading + PI.toFloat() * 0.5f * (if (nextFootIsLeft) -1f else 1f)
            // Align footprint & dust directly beneath scaled operator boots (±8.8f local offset)
            val bootLateral = 8.8f * scale
            val bootRearOffset = -2.2f * scale
            val fx = playerX + cos(perpAngle) * bootLateral + cos(heading) * bootRearOffset
            val fy = playerY + sin(perpAngle) * bootLateral + sin(heading) * bootRearOffset

            if (surface.footprintAlpha > 0.05f) {
                val fp = acquireFootprint()
                fp.reset(
                    x = fx,
                    y = fy,
                    angle = heading,
                    isLeft = nextFootIsLeft,
                    alpha = surface.footprintAlpha,
                    scale = scale,
                    surface = surface
                )
                footprints.add(fp)
            }

            val speedFactor = if (moveSpeed > 1f) (moveSpeed / 195f).coerceIn(0.65f, 1.35f) else 1.0f
            val intensity = if (isDashing) speedFactor * 1.45f else speedFactor
            emitBootDustBurst(
                bootX = fx,
                bootY = fy,
                moveHeading = heading,
                visualScale = scale,
                surface = surface,
                intensity = intensity
            )

            nextFootIsLeft = !nextFootIsLeft
            if (curSign != 0) lastWalkCycleSign = curSign
            lastFootX = playerX
            lastFootY = playerY
        }

        // Extra dynamic sand wake beneath both boots during dash bursts
        if (dashDustCooldown > 0f) dashDustCooldown = max(0f, dashDustCooldown - dt)
        if (isDashing && dashDustCooldown <= 0f) {
            dashDustCooldown = 0.07f
            val perp = bodyAngle + PI.toFloat() * 0.5f
            val lat = 8.2f * scale
            emitBootDustBurst(
                bootX = playerX - cos(perp) * lat,
                bootY = playerY - sin(perp) * lat,
                moveHeading = bodyAngle,
                visualScale = scale,
                surface = surface,
                intensity = 1.25f
            )
            emitBootDustBurst(
                bootX = playerX + cos(perp) * lat,
                bootY = playerY + sin(perp) * lat,
                moveHeading = bodyAngle,
                visualScale = scale,
                surface = surface,
                intensity = 1.25f
            )
        }

        for (i in sectors.indices) {
            val s = sectors[i]
            val isDiscovered = s.spec.id in runDiscoveredIds
            if (isDiscovered) {
                sectorProximities[i] = 1f
            } else {
                val dist = hypot(playerX - s.x, playerY - s.y)
                val approachRange = s.spec.triggerRadius * 2.8f
                val prox = (1f - (dist - s.spec.triggerRadius) / (approachRange - s.spec.triggerRadius)).coerceIn(0f, 1f)
                sectorProximities[i] = prox
            }
        }

        val events = mutableListOf<Stage1DiscoveryEvent>()
        for (sector in sectors) {
            if (sector.spec.id in runDiscoveredIds) continue
            if (hypot(playerX - sector.x, playerY - sector.y) <= sector.spec.triggerRadius) {
                runDiscoveredIds.add(sector.spec.id)
                val firstEver = persistedDiscoveredIds.add(sector.spec.id)
                val allFoundNow = !fullReconBonusClaimed && runDiscoveredIds.size == sectors.size
                if (allFoundNow) fullReconBonusClaimed = true
                discoveryBannerText = if (allFoundNow) {
                    "ALL SECTORS MAPPED • BONUS GEAR DROPPED"
                } else {
                    "LOCATION DISCOVERED • ${sector.spec.name}"
                }
                discoveryBannerTimer = 3.2f
                events += Stage1DiscoveryEvent(
                    sector = sector,
                    isFirstEver = firstEver,
                    allSectorsFoundBonus = allFoundNow
                )
            }
        }
        return events
    }

    fun toHudSnapshot(worldWidth: Float, worldHeight: Float): Stage1ExplorationHud =
        Stage1ExplorationHud(
            sectors = sectors.map { s ->
                Stage1SectorBlip(
                    id = s.spec.id,
                    name = s.spec.name,
                    nx = (s.x / worldWidth).coerceIn(0f, 1f),
                    ny = (s.y / worldHeight).coerceIn(0f, 1f),
                    discovered = s.spec.id in runDiscoveredIds,
                    persisted = s.spec.id in persistedDiscoveredIds
                )
            },
            fogCols = fogGrid.cols,
            fogRows = fogGrid.rows,
            fogRevealed = fogGrid.snapshotList(),
            discoveredCount = runDiscoveredIds.size,
            totalSectors = sectors.size,
            exploredPercent = (fogGrid.exploredFraction() * 100f).toInt().coerceIn(0, 100),
            discoveryToastText = discoveryBannerText,
            discoveryToastAlpha = (discoveryBannerTimer / 0.7f).coerceIn(0f, 1f)
        )

    companion object {
        const val MAX_FOOTPRINTS = 60
        const val MAX_DUST_PARTICLES = 96
        const val WIND_DIR_X = 0.9816f // cos(-11 deg) matching Stage1DesertEnvironmentRenderer wind
        const val WIND_DIR_Y = -0.1908f // sin(-11 deg)

        fun create(
            spawnX: Float,
            spawnY: Float,
            obstacles: List<Obstacle>,
            persistedIds: Set<String>
        ): Stage1ExplorationState {
            val resolved = Stage1ExplorationCatalog.SECTORS.map { spec ->
                val (cx, cy) = findClearBeaconSpot(spec.targetX, spec.targetY, obstacles, clearance = 48f)
                ResolvedStage1Sector(spec = spec, x = cx, y = cy)
            }
            val validIds = Stage1ExplorationCatalog.SECTORS.mapTo(mutableSetOf()) { it.id }
            val filteredPersisted = persistedIds.filterTo(linkedSetOf()) { it in validIds }
            val fog = Stage1FogGrid().apply { revealAround(spawnX, spawnY) }
            return Stage1ExplorationState(resolved, fog, filteredPersisted)
        }

        private fun findClearBeaconSpot(
            targetX: Float,
            targetY: Float,
            obstacles: List<Obstacle>,
            clearance: Float
        ): Pair<Float, Float> {
            fun isClear(x: Float, y: Float): Boolean {
                if (x < 180f || x > MapBuilder.WORLD_WIDTH - 180f ||
                    y < 180f || y > MapBuilder.WORLD_HEIGHT - 180f
                ) return false
                for (o in obstacles) {
                    val closestX = x.coerceIn(o.x, o.x + o.w)
                    val closestY = y.coerceIn(o.y, o.y + o.h)
                    if (hypot(x - closestX, y - closestY) < clearance) return false
                }
                return true
            }

            if (isClear(targetX, targetY)) return targetX to targetY
            for (ring in 1..6) {
                val radius = ring * 64f
                for (step in 0 until 12) {
                    val a = (step.toFloat() / 12f) * (2f * PI.toFloat())
                    val cx = targetX + cos(a) * radius
                    val cy = targetY + sin(a) * radius
                    if (isClear(cx, cy)) return cx to cy
                }
            }
            return targetX.coerceIn(220f, MapBuilder.WORLD_WIDTH - 220f) to
                targetY.coerceIn(220f, MapBuilder.WORLD_HEIGHT - 220f)
        }
    }
}

object Stage1ExplorationCatalog {
    val SECTORS: List<Stage1SectorSpec> = listOf(
        Stage1SectorSpec(
            id = "s1_north_watchtower",
            name = "NORTH WATCHTOWER",
            targetX = 2100f,
            targetY = 480f,
            triggerRadius = 175f,
            rewardCredits = 18,
            rewardXp = 22,
            pickupKind = PickupKind.SHIELD
        ),
        Stage1SectorSpec(
            id = "s1_west_convoy",
            name = "WEST SUPPLY CONVOY",
            targetX = 620f,
            targetY = 1500f,
            triggerRadius = 175f,
            rewardCredits = 18,
            rewardXp = 22,
            pickupKind = PickupKind.GRENADE
        ),
        Stage1SectorSpec(
            id = "s1_east_depot",
            name = "EAST CARGO DEPOT",
            targetX = 3580f,
            targetY = 1500f,
            triggerRadius = 175f,
            rewardCredits = 18,
            rewardXp = 22,
            pickupKind = PickupKind.MEDKIT
        ),
        Stage1SectorSpec(
            id = "s1_south_relay",
            name = "SOUTH COMMS RELAY",
            targetX = 2100f,
            targetY = 2520f,
            triggerRadius = 175f,
            rewardCredits = 18,
            rewardXp = 22,
            pickupKind = PickupKind.OVERCHARGE
        ),
        Stage1SectorSpec(
            id = "s1_nw_oasis",
            name = "NORTHWEST OASIS RUIN",
            targetX = 740f,
            targetY = 540f,
            triggerRadius = 185f,
            rewardCredits = 24,
            rewardXp = 30,
            pickupKind = PickupKind.OVERCHARGE
        )
    )
}
