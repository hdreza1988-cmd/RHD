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

data class Stage1Footprint(
    val x: Float,
    val y: Float,
    val angle: Float,
    val isLeft: Boolean,
    var alpha: Float = 0.85f
)

data class Stage1DustPuff(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var alpha: Float = 0.75f
)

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
    val footprints = mutableListOf<Stage1Footprint>()
    val dustPuffs = mutableListOf<Stage1DustPuff>()
    private var lastFootX = 0f
    private var lastFootY = 0f
    private var nextFootIsLeft = false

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

    fun update(playerX: Float, playerY: Float, dt: Float): List<Stage1DiscoveryEvent> {
        if (discoveryBannerTimer > 0f) {
            discoveryBannerTimer = max(0f, discoveryBannerTimer - dt)
            if (discoveryBannerTimer == 0f) discoveryBannerText = null
        }
        fogGrid.revealAround(playerX, playerY)

        val fpIt = footprints.iterator()
        while (fpIt.hasNext()) {
            val fp = fpIt.next()
            fp.alpha -= dt / 14.0f
            if (fp.alpha <= 0f) fpIt.remove()
        }
        if (footprints.size > 50) footprints.removeAt(0)

        val dpIt = dustPuffs.iterator()
        while (dpIt.hasNext()) {
            val dp = dpIt.next()
            dp.x += dp.vx * dt
            dp.y += dp.vy * dt
            dp.alpha -= dt / 0.55f
            if (dp.alpha <= 0f) dpIt.remove()
        }
        if (dustPuffs.size > 40) dustPuffs.removeAt(0)

        val distMoved = hypot(playerX - lastFootX, playerY - lastFootY)
        if (distMoved > 28f) {
            val heading = kotlin.math.atan2(playerY - lastFootY, playerX - lastFootX)
            val perp = heading + PI.toFloat() * 0.5f * (if (nextFootIsLeft) -1f else 1f)
            val offsetDist = 8f
            val fx = playerX + cos(perp) * offsetDist
            val fy = playerY + sin(perp) * offsetDist
            footprints.add(Stage1Footprint(fx, fy, heading, nextFootIsLeft, alpha = 0.85f))
            nextFootIsLeft = !nextFootIsLeft
            lastFootX = playerX
            lastFootY = playerY

            if (dustPuffs.size < 35) {
                dustPuffs.add(Stage1DustPuff(
                    x = playerX + (Math.random().toFloat() - 0.5f) * 12f,
                    y = playerY + (Math.random().toFloat() - 0.5f) * 12f,
                    vx = (Math.random().toFloat() - 0.5f) * 14f,
                    vy = (Math.random().toFloat() - 0.5f) * 14f,
                    radius = 4f + Math.random().toFloat() * 6f,
                    alpha = 0.65f
                ))
            }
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
