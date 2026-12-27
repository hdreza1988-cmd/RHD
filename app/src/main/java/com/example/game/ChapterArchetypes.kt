package com.example.game

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal enum class MapTopologyKind {
    CENTRAL_CROSSROADS,
    TWIN_COMPOUNDS,
    CORRIDOR_SPINE,
    BUNKER_RING,
    LOADING_DOCK,
    TRENCH_LINE,
    COURTYARD_MAZE,
    PILLARED_HALL,
    PERIMETER_CITADEL,
    BROKEN_CONVOY,
    REACTOR_CHAMBER,
    CHECKPOINT_BRIDGE,
    CANYON_CHOKEPOINTS,
    SPLIT_FACILITY,
    APEX_ARENA
}

internal data class StageArchetypeSpec(
    val id: String,
    val displayName: String,
    val topology: MapTopologyKind,
    val spawnNormX: Float,
    val spawnNormY: Float,
    val bossNormX: Float,
    val bossNormY: Float,
    val roomCountHint: Int
)

internal data class PlannedObstacle(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val kind: ObstacleKind,
    val role: ObstacleRole,
    val allowRingCover: Boolean = false,
    val margin: Float = 26f
)

internal data class ChapterArchetypePlan(
    val archetype: StageArchetypeSpec,
    val floorKind: RoomFloorKind,
    val floors: List<FloorZone>,
    val props: List<EnvProp>,
    val plannedObstacles: List<PlannedObstacle>
)

internal object ChapterArchetypes {
    private const val W = MapBuilder.WORLD_WIDTH
    private const val H = MapBuilder.WORLD_HEIGHT

    private val archetypeNamesByChapter: List<List<String>> = listOf(
        // Ch 1: Desert Military Outpost
        listOf(
            "FORWARD HELIPAD", "MOTOR POOL DEPOT", "COMMS COMPOUND", "BARRACKS QUADRANGLE", "ARMORY CHECKPOINT",
            "FUEL FARM YARD", "NORTH GATE BASTION", "CONVOY AMBUSH ROAD", "ARTILLERY BATTERY", "COMMAND BUNKER",
            "RADAR PERIMETER", "AIRSTRIP HANGARS", "SUPPLY TRANSIT BAY", "DEFENSIVE REDOUBT", "CITADEL COURTYARD"
        ),
        // Ch 2: Alien Jungle
        listOf(
            "CANOPY LANDING", "SPORE CLEARING", "ROOT CORRIDOR", "OVERGROWN RELAY", "BIOMASS CAVERN",
            "FLOODED RESEARCH PIT", "TENDRIL CROSSING", "HIVE PERIMETER", "BOTANICAL RUINS", "NESTING SANCTUM",
            "VINE CHOKEPOINT", "MYCELIUM LAB", "FUNGAL TRENCH", "APEX GROVE", "BROOD NEXUS"
        ),
        // Ch 3: Industrial Complex
        listOf(
            "RAIL YARD ENTRY", "SMELTER FLOOR", "LOADING DOCK ALPHA", "CRANE BAY NORTH", "ORE CONVEYOR",
            "FOUNDRY TURBINE", "PRESSURE MANIFOLD", "FREIGHT TERMINAL", "SLAG PIT BRIDGE", "BLAST FURNACE",
            "ROLLING MILL HALL", "STORAGE SILOS", "IRON DEPOT SPINE", "ASSEMBLY LINE", "FORGE REACTOR"
        ),
        // Ch 4: Arctic Research Facility
        listOf(
            "GLACIER AIRLOCK", "SNOWCAT BAY", "CRYO CORRIDOR", "CORE DRILL RIG", "WEATHER STATION",
            "PERMAFROST LAB", "ICE FISSURE SPAN", "THERMAL SUBSTATION", "OUTPOST OMEGA", "FROZEN HANGAR",
            "BOREHOLE SHAFT", "ARCHIVE VAULT", "TURBINE ANNEX", "WHITEOUT PERIMETER", "ZERO-POINT DOME"
        ),
        // Ch 5: Ruined City
        listOf(
            "BOULEVARD BREACH", "SUBWAY CONCOURSE", "COLLAPSED OVERPASS", "CIVIC PLAZA", "HOSPITAL ANNEX",
            "FINANCIAL BLOCK", "TRAM INTERSECTION", "RAIL STATION", "PARKING GARAGE", "EMBASSY COMPOUND",
            "HIGHWAY PILEUP", "MARKET ARCADE", "POLICE PRECINCT", "CITY HALL COURTYARD", "MEMORIAL ARENA"
        ),
        // Ch 6: Secret Laboratory
        listOf(
            "DECONTAM AIRLOCK", "CONTAINMENT WING A", "SERVER CORRIDOR", "SPECIMEN BAY", "CENTRIFUGE HALL",
            "OPTICS BENCH", "BIO-LOCK JUNCTION", "PARTICLE RING", "ARCHIVE MAINFRAME", "CRYO STORAGE",
            "NEMESIS CONTROL", "POWER CONDUIT", "CLEANROOM ANNEX", "WARHEAD SILO", "CORE LABORATORY"
        ),
        // Ch 7: Desert Frontier
        listOf(
            "REDROCK PASS", "MESA CHECKPOINT", "MINING OUTPOST", "CANYON NARROWS", "DUST BOWL YARD",
            "SOLAR ARRAY FIELD", "DERAILED FREIGHT", "PIPELINE STATION", "GORGE BRIDGE", "QUARRY BASIN",
            "SCORCHED CONVOY", "RIDGE BUNKER", "DRILL PLATFORM", "BADLANDS FORT", "CRATER OVERLOOK"
        ),
        // Ch 8: Mountain Fortress
        listOf(
            "ALPINE SWITCHBACK", "BASTION GATE", "CASEMATE HALL", "RADAR SUMMIT", "CABLE CAR DEPOT",
            "GRANITE GALLERY", "MORTAR TERRACE", "MUNITIONS VAULT", "OBSERVATION DECK", "RAMPART SPINE",
            "SNOWY COURTYARD", "POWER TUNNEL", "IRON BARRACKS", "CITADEL KEEP", "SUMMIT REDOUBT"
        ),
        // Ch 9: Alien Dominion
        listOf(
            "MONOLITH APPROACH", "OBSIDIAN GATE", "NEURAL CAUSEWAY", "PYLON GALLERY", "ECHO CHAMBER",
            "ASCENSION STAIRS", "SHARD COURTYARD", "RESONANCE HALL", "VOID CONDUIT", "SPIRE TERRACE",
            "SYNAPSE BRIDGE", "SANCTUM ANNEX", "PRISM ARENA", "DOMINION CITADEL", "OVERLORD DAIS"
        ),
        // Ch 10: Alien Mothership
        listOf(
            "HULL BREACH BAY", "BIO-RIB CORRIDOR", "CHITIN AIRLOCK", "PLASMA ARTERY", "NERVE JUNCTION",
            "INCUBATION DECK", "CONDUIT SPINE", "ENGINE ATRIUM", "SPORE FOUNDRY", "ARMORY MEMBRANE",
            "COMMAND VESICLE", "THRUSTER GALLERY", "THRONE APPROACH", "HEART CHAMBER", "SOVEREIGN CORE"
        )
    )

    private val topologyOrder = listOf(
        MapTopologyKind.CENTRAL_CROSSROADS,
        MapTopologyKind.TWIN_COMPOUNDS,
        MapTopologyKind.CORRIDOR_SPINE,
        MapTopologyKind.LOADING_DOCK,
        MapTopologyKind.APEX_ARENA,
        MapTopologyKind.BUNKER_RING,
        MapTopologyKind.TRENCH_LINE,
        MapTopologyKind.COURTYARD_MAZE,
        MapTopologyKind.BROKEN_CONVOY,
        MapTopologyKind.REACTOR_CHAMBER,
        MapTopologyKind.PILLARED_HALL,
        MapTopologyKind.PERIMETER_CITADEL,
        MapTopologyKind.CHECKPOINT_BRIDGE,
        MapTopologyKind.CANYON_CHOKEPOINTS,
        MapTopologyKind.SPLIT_FACILITY
    )

    fun floorKindFor(theme: StageMapTheme): RoomFloorKind = when (theme) {
        StageMapTheme.SANDBOX_NEUTRAL, StageMapTheme.DESERT_MILITARY -> RoomFloorKind.CONCRETE_BUNKER
        StageMapTheme.ALIEN_JUNGLE -> RoomFloorKind.MOSS_CANOPY
        StageMapTheme.INDUSTRIAL_COMPLEX -> RoomFloorKind.STEEL_GRATING
        StageMapTheme.ARCTIC_RESEARCH -> RoomFloorKind.FROZEN_ICE
        StageMapTheme.RUINED_CITY -> RoomFloorKind.ASPHALT_DECK
        StageMapTheme.SECRET_LABORATORY -> RoomFloorKind.TILED_LAB
        StageMapTheme.DESERT_FRONTIER -> RoomFloorKind.RED_ROCK_MESA
        StageMapTheme.MOUNTAIN_FORTRESS -> RoomFloorKind.GRANITE_BASTION
        StageMapTheme.ALIEN_DOMINION -> RoomFloorKind.OBSIDIAN_COURT
        StageMapTheme.ALIEN_MOTHERSHIP -> RoomFloorKind.BIO_STEEL
    }

    fun archetypeFor(stage: StageSpec): StageArchetypeSpec {
        val ch = stage.chapterIndex.coerceIn(0, archetypeNamesByChapter.lastIndex)
        val st = (stage.stageNumber - 1).coerceIn(0, 14)
        // Rotate topology ordering per chapter so same stage index never repeats across chapters
        val topo = topologyOrder[(st + ch * 4) % topologyOrder.size]
        val effectiveTopo = if (stage.mapTheme == StageMapTheme.DESERT_MILITARY && stage.stageNumber == 1) {
            MapTopologyKind.CENTRAL_CROSSROADS
        } else if (stage.isBossStage) {
            MapTopologyKind.APEX_ARENA
        } else {
            topo
        }
        val rawName = archetypeNamesByChapter[ch][st].uppercase()
        val id = "CH${stage.chapterIndex + 1}_S${"%02d".format(stage.stageNumber)}_${effectiveTopo.name}"

        // Vary spawn & boss quadrants deterministically across stages (except CH1-S1 centered for onboarding)
        val isCh1S1 = stage.mapTheme == StageMapTheme.DESERT_MILITARY && stage.stageNumber == 1
        val (sx, sy) = if (isCh1S1) {
            0.50f to 0.50f
        } else {
            when ((st * 3 + ch) % 6) {
                0 -> 0.50f to 0.52f
                1 -> 0.24f to 0.50f
                2 -> 0.76f to 0.50f
                3 -> 0.50f to 0.76f
                4 -> 0.50f to 0.26f
                else -> 0.28f to 0.72f
            }
        }
        val (bx, by) = when {
            isCh1S1 -> 0.74f to 0.50f
            sx < 0.36f -> 0.74f to (if (sy > 0.6f) 0.30f else 0.50f)
            sx > 0.64f -> 0.26f to (if (sy < 0.4f) 0.70f else 0.50f)
            sy > 0.64f -> 0.50f to 0.24f
            sy < 0.36f -> 0.50f to 0.76f
            else -> if ((st + ch) % 2 == 0) 0.74f to 0.30f else 0.26f to 0.70f
        }

        return StageArchetypeSpec(
            id = id,
            displayName = rawName,
            topology = effectiveTopo,
            spawnNormX = sx,
            spawnNormY = sy,
            bossNormX = bx,
            bossNormY = by,
            roomCountHint = 2 + (st + ch) % 4
        )
    }

    fun buildPlan(
        stage: StageSpec,
        bp: ChapterLayoutBlueprint,
        rng: Random,
        variantIndex: Int = 0
    ): ChapterArchetypePlan {
        val arch = archetypeFor(stage)
        val floorKind = floorKindFor(stage.mapTheme)
        val theme = stage.mapTheme
        val floors = mutableListOf<FloorZone>()
        val props = mutableListOf<EnvProp>()
        val planned = mutableListOf<PlannedObstacle>()

        val primaryRole = when (theme) {
            StageMapTheme.ALIEN_JUNGLE -> ObstacleRole.ORGANIC_MASS
            StageMapTheme.ALIEN_DOMINION -> ObstacleRole.CRYSTAL_PYLON
            StageMapTheme.ALIEN_MOTHERSHIP -> ObstacleRole.ORGANIC_MASS
            StageMapTheme.INDUSTRIAL_COMPLEX, StageMapTheme.SECRET_LABORATORY -> ObstacleRole.MACHINERY
            else -> ObstacleRole.BUNKER_STRUCTURE
        }
        val wallKind = when (theme) {
            StageMapTheme.DESERT_MILITARY, StageMapTheme.RUINED_CITY, StageMapTheme.DESERT_FRONTIER -> ObstacleKind.CONCRETE
            StageMapTheme.INDUSTRIAL_COMPLEX -> ObstacleKind.CONTAINER_STEEL
            else -> ObstacleKind.CONCRETE
        }

        fun addWalledCompound(
            rx: Float,
            ry: Float,
            rw: Float,
            rh: Float,
            doorGap: Float = 178f,
            doorNorth: Boolean = true,
            doorSouth: Boolean = true,
            doorWest: Boolean = true,
            doorEast: Boolean = true,
            label: String = ""
        ) {
            val x = rx.coerceIn(180f, W - rw - 180f)
            val y = ry.coerceIn(180f, H - rh - 180f)
            floors += FloorZone(x, y, rw, rh, floorKind, label)
            val wallT = 36f
            val hSeg = ((rw - doorGap) * 0.5f).coerceAtLeast(80f)
            val vSeg = ((rh - doorGap) * 0.5f).coerceAtLeast(80f)

            // North wall
            if (doorNorth && rw > doorGap + 160f) {
                planned += PlannedObstacle(x, y, hSeg, wallT, wallKind, ObstacleRole.COMPOUND_WALL, margin = 8f)
                planned += PlannedObstacle(x + rw - hSeg, y, hSeg, wallT, wallKind, ObstacleRole.COMPOUND_WALL, margin = 8f)
                props += EnvProp(x + hSeg, y - 6f, doorGap, wallT + 12f, EnvPropKind.BLAST_DOOR_THRESHOLD)
            } else if (!doorNorth) {
                planned += PlannedObstacle(x, y, rw, wallT, wallKind, ObstacleRole.COMPOUND_WALL, margin = 8f)
            }
            // South wall
            if (doorSouth && rw > doorGap + 160f) {
                planned += PlannedObstacle(x, y + rh - wallT, hSeg, wallT, wallKind, ObstacleRole.COMPOUND_WALL, margin = 8f)
                planned += PlannedObstacle(x + rw - hSeg, y + rh - wallT, hSeg, wallT, wallKind, ObstacleRole.COMPOUND_WALL, margin = 8f)
                props += EnvProp(x + hSeg, y + rh - wallT - 6f, doorGap, wallT + 12f, EnvPropKind.BLAST_DOOR_THRESHOLD)
            } else if (!doorSouth) {
                planned += PlannedObstacle(x, y + rh - wallT, rw, wallT, wallKind, ObstacleRole.COMPOUND_WALL, margin = 8f)
            }
            // West wall
            if (doorWest && rh > doorGap + 140f) {
                planned += PlannedObstacle(x, y + wallT, wallT, vSeg - wallT, wallKind, ObstacleRole.COMPOUND_WALL, margin = 8f)
                planned += PlannedObstacle(x, y + rh - vSeg, wallT, vSeg - wallT, wallKind, ObstacleRole.COMPOUND_WALL, margin = 8f)
                props += EnvProp(x - 6f, y + vSeg, wallT + 12f, doorGap, EnvPropKind.BLAST_DOOR_THRESHOLD, angleDeg = 90f)
            }
            // East wall
            if (doorEast && rh > doorGap + 140f) {
                planned += PlannedObstacle(x + rw - wallT, y + wallT, wallT, vSeg - wallT, wallKind, ObstacleRole.COMPOUND_WALL, margin = 8f)
                planned += PlannedObstacle(x + rw - wallT, y + rh - vSeg, wallT, vSeg - wallT, wallKind, ObstacleRole.COMPOUND_WALL, margin = 8f)
                props += EnvProp(x + rw - wallT - 6f, y + vSeg, wallT + 12f, doorGap, EnvPropKind.BLAST_DOOR_THRESHOLD, angleDeg = 90f)
            }

            // Interior storytelling prop & tactical cover
            val interiorProp = when (theme) {
                StageMapTheme.SECRET_LABORATORY, StageMapTheme.ARCTIC_RESEARCH -> EnvPropKind.SERVER_BANK
                StageMapTheme.INDUSTRIAL_COMPLEX -> EnvPropKind.FLOOR_GRATE
                StageMapTheme.ALIEN_JUNGLE -> EnvPropKind.SPORE_POOL
                StageMapTheme.ALIEN_MOTHERSHIP, StageMapTheme.ALIEN_DOMINION -> EnvPropKind.REACTOR_RING
                else -> EnvPropKind.FLOOR_GRATE
            }
            props += EnvProp(x + rw * 0.5f - 60f, y + rh * 0.5f - 40f, 120f, 80f, interiorProp)
            props += EnvProp(x + 68f, y + 62f, 86f, 22f, EnvPropKind.CAUTION_STRIP)
            props += EnvProp(x + rw - 154f, y + rh - 84f, 86f, 22f, EnvPropKind.CAUTION_STRIP)
        }

        fun addWreckedVehicle(vx: Float, vy: Float, isTank: Boolean, horiz: Boolean) {
            val vw = if (horiz) (if (isTank) 170f else 156f) else (if (isTank) 104f else 74f)
            val vh = if (horiz) (if (isTank) 104f else 74f) else (if (isTank) 170f else 156f)
            val kind = if (isTank) EnvPropKind.WRECKED_TANK else EnvPropKind.WRECKED_TRUCK
            props += EnvProp(vx - 18f, vy - 18f, vw + 36f, vh + 36f, EnvPropKind.OIL_STAIN)
            props += EnvProp(vx, vy, vw, vh, kind, angleDeg = if (horiz) 0f else 90f)
            planned += PlannedObstacle(vx, vy, vw, vh, ObstacleKind.CONTAINER_RUST, ObstacleRole.VEHICLE_WRECK, margin = 30f)
        }

        fun addPillaredHall(cx: Float, cy: Float, hw: Float, hh: Float, cols: Int, rows: Int) {
            val x0 = (cx - hw * 0.5f).coerceIn(180f, W - hw - 180f)
            val y0 = (cy - hh * 0.5f).coerceIn(180f, H - hh - 180f)
            floors += FloorZone(x0, y0, hw, hh, floorKind, arch.displayName)
            val pRole = when (theme) {
                StageMapTheme.ALIEN_DOMINION -> ObstacleRole.CRYSTAL_PYLON
                StageMapTheme.ALIEN_JUNGLE, StageMapTheme.ALIEN_MOTHERSHIP -> ObstacleRole.ORGANIC_MASS
                else -> ObstacleRole.PILLAR
            }
            val dx = hw / (cols + 1)
            val dy = hh / (rows + 1)
            for (r in 1..rows) {
                for (c in 1..cols) {
                    val px = x0 + c * dx - 30f
                    val py = y0 + r * dy - 30f
                    planned += PlannedObstacle(px, py, 60f, 60f, ObstacleKind.CONCRETE, pRole, margin = 32f)
                }
            }
            props += EnvProp(x0 + 24f, y0 + hh * 0.5f - 18f, hw - 48f, 36f, EnvPropKind.PIPE_RUN)
        }

        fun addFramedBossArena(cx: Float, cy: Float, radius: Float) {
            val size = radius * 2.15f
            floors += FloorZone(
                (cx - size * 0.5f).coerceIn(140f, W - size - 140f),
                (cy - size * 0.5f).coerceIn(140f, H - size - 140f),
                size, size, floorKind, "APEX ARENA"
            )
            props += EnvProp(cx - radius * 0.85f, cy - radius * 0.85f, radius * 1.7f, radius * 1.7f, EnvPropKind.REACTOR_RING)
            val pillarRole = when (theme) {
                StageMapTheme.ALIEN_DOMINION -> ObstacleRole.CRYSTAL_PYLON
                StageMapTheme.ALIEN_JUNGLE, StageMapTheme.ALIEN_MOTHERSHIP -> ObstacleRole.ORGANIC_MASS
                else -> ObstacleRole.PILLAR
            }
            val ringR = radius + 82f
            val count = 6
            for (i in 0 until count) {
                val a = (i.toFloat() / count) * (Math.PI * 2.0) + (variantIndex * 0.25)
                val px = cx + cos(a).toFloat() * ringR - 36f
                val py = cy + sin(a).toFloat() * ringR - 36f
                planned += PlannedObstacle(px, py, 72f, 72f, ObstacleKind.CONCRETE, pillarRole, margin = 36f)
            }
        }

        // Apply topology-specific architectural composition (15 distinct blueprints rotated across chapters)
        val jitterX = (rng.nextFloat() - 0.5f) * 260f + variantIndex * 95f
        val jitterY = (rng.nextFloat() - 0.5f) * 180f - variantIndex * 70f
        when (arch.topology) {
            MapTopologyKind.CENTRAL_CROSSROADS -> {
                addWalledCompound(340f + jitterX * 0.4f, 260f, 740f, 520f, label = "SECTOR A")
                addWalledCompound(W - 1080f - jitterX * 0.3f, 260f, 740f, 520f, label = "SECTOR B")
                addWalledCompound(340f, H - 780f, 760f, 520f, label = "DEPOT C")
                addWalledCompound(W - 1100f, H - 780f, 760f, 520f, label = "DEPOT D")
                props += EnvProp(bp.playerSpawnX - 180f, bp.playerSpawnY - 180f, 360f, 360f, EnvPropKind.LANDING_LIGHT)
            }
            MapTopologyKind.TWIN_COMPOUNDS -> {
                addWalledCompound(420f, 440f + jitterY * 0.5f, 1180f, 1020f, doorGap = 210f, label = "WEST WING")
                addWalledCompound(W - 1600f, H - 1460f - jitterY * 0.5f, 1180f, 1020f, doorGap = 210f, label = "EAST WING")
                addWreckedVehicle(W * 0.5f - 78f, H * 0.5f - 240f, isTank = true, horiz = true)
            }
            MapTopologyKind.CORRIDOR_SPINE -> {
                floors += FloorZone(320f, H * 0.5f - 210f, W - 640f, 420f, floorKind, "MAIN SPINE")
                addWalledCompound(560f, 220f, 820f, 640f, doorNorth = false, label = "BAY N1")
                addWalledCompound(W - 1380f, 220f, 820f, 640f, doorNorth = false, label = "BAY N2")
                addWalledCompound(1080f + jitterX * 0.5f, H - 860f, 860f, 640f, doorSouth = false, label = "BAY S1")
                addWalledCompound(W - 1840f, H - 860f, 820f, 640f, doorSouth = false, label = "BAY S2")
                props += EnvProp(420f, H * 0.5f - 18f, W - 840f, 36f, EnvPropKind.PIPE_RUN)
            }
            MapTopologyKind.LOADING_DOCK -> {
                floors += FloorZone(280f, 360f, W - 560f, 700f, floorKind, "FREIGHT APRON")
                floors += FloorZone(280f, H - 1060f, W - 560f, 700f, floorKind, "DOCK BAY")
                for (i in 0..3) {
                    val cx = 500f + i * 820f + (if (variantIndex % 2 == 0) 0f else 120f)
                    planned += PlannedObstacle(cx, 540f, 220f, 88f, ObstacleKind.CONTAINER_STEEL, ObstacleRole.MACHINERY)
                    planned += PlannedObstacle(cx + 80f, H - 820f, 220f, 88f, ObstacleKind.CONTAINER_RUST, ObstacleRole.MACHINERY)
                    props += EnvProp(cx - 30f, 510f, 280f, 22f, EnvPropKind.CAUTION_STRIP)
                }
                addWreckedVehicle(1460f + jitterX * 0.5f, 1460f, isTank = false, horiz = true)
            }
            MapTopologyKind.BUNKER_RING -> {
                addWalledCompound(W * 0.5f - 520f, H * 0.5f - 390f, 1040f, 780f, doorGap = 230f, label = "COMMAND RING")
                addPillaredHall(740f, 740f, 680f, 560f, 2, 1)
                addPillaredHall(W - 740f, H - 740f, 680f, 560f, 2, 1)
            }
            MapTopologyKind.TRENCH_LINE -> {
                val bandY1 = 760f + jitterY * 0.4f
                val bandY2 = H - 760f - jitterY * 0.4f
                floors += FloorZone(260f, bandY1 - 120f, W - 520f, 240f, floorKind, "NORTH LINE")
                floors += FloorZone(260f, bandY2 - 120f, W - 520f, 240f, floorKind, "SOUTH LINE")
                for (i in 0..4) {
                    val bx = 420f + i * 740f
                    planned += PlannedObstacle(bx, bandY1 - 24f, 280f, 44f, wallKind, ObstacleRole.COVER_WALL)
                    planned += PlannedObstacle(bx + 180f, bandY2 - 20f, 280f, 44f, wallKind, ObstacleRole.COVER_WALL)
                    props += EnvProp(bx + 40f, bandY1 - 100f, 120f, 60f, EnvPropKind.RUBBLE_SCATTER)
                }
                addWreckedVehicle(W * 0.5f - 260f, H * 0.5f - 60f, isTank = true, horiz = true)
                addWreckedVehicle(W * 0.5f + 160f, H * 0.5f + 140f, isTank = false, horiz = false)
            }
            MapTopologyKind.COURTYARD_MAZE -> {
                addWalledCompound(320f, 300f, 1020f, 840f, doorGap = 200f, label = "BLOCK NW")
                addWalledCompound(W - 1340f, 300f, 1020f, 840f, doorGap = 200f, label = "BLOCK NE")
                addWalledCompound(320f, H - 1140f, 1020f, 840f, doorGap = 200f, label = "BLOCK SW")
                addWalledCompound(W - 1340f, H - 1140f, 1020f, 840f, doorGap = 200f, label = "BLOCK SE")
                addPillaredHall(W * 0.5f, H * 0.5f, 760f, 620f, 2, 2)
            }
            MapTopologyKind.PILLARED_HALL -> {
                addPillaredHall(W * 0.5f, H * 0.5f, 2500f, 1680f, cols = 4, rows = 3)
                addWalledCompound(240f, 940f, 520f, 1120f, doorWest = false, doorGap = 220f, label = "VESTIBULE")
                addWalledCompound(W - 760f, 940f, 520f, 1120f, doorEast = false, doorGap = 220f, label = "SANCTUM")
            }
            MapTopologyKind.PERIMETER_CITADEL -> {
                addWalledCompound(580f, 380f, W - 1160f, H - 760f, doorGap = 280f, label = "CITADEL")
                addPillaredHall(W * 0.5f, H * 0.5f, 1480f, 980f, 3, 2)
                props += EnvProp(W * 0.5f - 220f, H * 0.5f - 220f, 440f, 440f, EnvPropKind.REACTOR_RING)
            }
            MapTopologyKind.BROKEN_CONVOY -> {
                floors += FloorZone(240f, H * 0.5f - 320f, W - 480f, 640f, floorKind, "KILL ZONE")
                addWreckedVehicle(680f, H * 0.5f - 140f, isTank = true, horiz = true)
                addWreckedVehicle(1320f, H * 0.5f + 40f, isTank = false, horiz = true)
                addWreckedVehicle(2160f + jitterX * 0.4f, H * 0.5f - 190f, isTank = false, horiz = false)
                addWreckedVehicle(2820f, H * 0.5f + 30f, isTank = true, horiz = true)
                addWreckedVehicle(3380f, H * 0.5f - 120f, isTank = false, horiz = true)
                addWalledCompound(940f, 220f, 760f, 520f, label = "FLANK N")
                addWalledCompound(2480f, H - 740f, 760f, 520f, label = "FLANK S")
            }
            MapTopologyKind.REACTOR_CHAMBER -> {
                addPillaredHall(W * 0.5f, H * 0.5f, 1820f, 1340f, 2, 2)
                props += EnvProp(W * 0.5f - 280f, H * 0.5f - 280f, 560f, 560f, EnvPropKind.REACTOR_RING)
                addWalledCompound(260f, 260f, 680f, 620f, label = "COOLANT NW")
                addWalledCompound(W - 940f, 260f, 680f, 620f, label = "COOLANT NE")
                addWalledCompound(260f, H - 880f, 680f, 620f, label = "TURBINE SW")
                addWalledCompound(W - 940f, H - 880f, 680f, 620f, label = "TURBINE SE")
            }
            MapTopologyKind.CHECKPOINT_BRIDGE -> {
                floors += FloorZone(W * 0.5f - 360f, 220f, 720f, H - 440f, floorKind, "BRIDGE SPAN")
                addWalledCompound(340f, 460f, 1080f, 920f, doorGap = 200f, label = "WEST GATE")
                addWalledCompound(W - 1420f, H - 1380f, 1080f, 920f, doorGap = 200f, label = "EAST GATE")
                addWreckedVehicle(W * 0.5f - 100f, 760f + jitterY * 0.4f, isTank = true, horiz = false)
                addWreckedVehicle(W * 0.5f - 80f, H - 960f, isTank = false, horiz = true)
            }
            MapTopologyKind.CANYON_CHOKEPOINTS -> {
                val offset = (rng.nextFloat() - 0.5f) * 200f
                planned += PlannedObstacle(980f, 180f, 220f, 900f + offset, wallKind, primaryRole)
                planned += PlannedObstacle(980f, H - 980f + offset, 220f, 800f - offset, wallKind, primaryRole)
                planned += PlannedObstacle(W - 1200f, 180f, 220f, 860f - offset, wallKind, primaryRole)
                planned += PlannedObstacle(W - 1200f, H - 1040f - offset, 220f, 860f + offset, wallKind, primaryRole)
                floors += FloorZone(1460f, 760f, W - 2920f, H - 1520f, floorKind, "BASIN")
                addWreckedVehicle(1860f, 1140f, isTank = true, horiz = true)
            }
            MapTopologyKind.SPLIT_FACILITY -> {
                addWalledCompound(300f, 340f, 1480f, 2240f, doorGap = 260f, label = "SECTOR WEST")
                addWalledCompound(W - 1780f, 340f, 1480f, 2240f, doorGap = 260f, label = "SECTOR EAST")
                props += EnvProp(1800f, H * 0.5f - 18f, 600f, 36f, EnvPropKind.PIPE_RUN)
            }
            MapTopologyKind.APEX_ARENA -> {
                addFramedBossArena(bp.bossArenaX, bp.bossArenaY, bp.bossArenaRadius)
                addWalledCompound(
                    if (bp.bossArenaX > W * 0.5f) 320f else W - 1060f,
                    360f,
                    740f,
                    580f,
                    doorGap = 200f,
                    label = "STAGING BAY"
                )
                addWalledCompound(
                    if (bp.bossArenaX > W * 0.5f) 320f else W - 1060f,
                    H - 940f,
                    740f,
                    580f,
                    doorGap = 200f,
                    label = "SUPPORT BAY"
                )
            }
        }

        // Mission-aware architectural additions (real gameplay shaping!)
        when (stage.missionType) {
            MissionType.SANDBOX -> Unit
            MissionType.HOLDOUT -> {
                // Reinforced defensive perimeter flanks near player staging for holdout defense
                val sx = bp.playerSpawnX
                val sy = bp.playerSpawnY
                planned += PlannedObstacle(sx - 380f, sy - 260f, 180f, 36f, wallKind, ObstacleRole.SECURITY_AIRLOCK, allowRingCover = true)
                planned += PlannedObstacle(sx + 200f, sy - 260f, 180f, 36f, wallKind, ObstacleRole.SECURITY_AIRLOCK, allowRingCover = true)
                planned += PlannedObstacle(sx - 380f, sy + 224f, 180f, 36f, wallKind, ObstacleRole.SECURITY_AIRLOCK, allowRingCover = true)
                planned += PlannedObstacle(sx + 200f, sy + 224f, 180f, 36f, wallKind, ObstacleRole.SECURITY_AIRLOCK, allowRingCover = true)
            }
            MissionType.PRIORITY_TARGET -> {
                // Dedicated HVT command beacon & caution framing opposite spawn
                val hx = (W - bp.playerSpawnX).coerceIn(580f, W - 580f)
                val hy = (H - bp.playerSpawnY).coerceIn(540f, H - 540f)
                props += EnvProp(hx - 130f, hy - 130f, 260f, 260f, EnvPropKind.LANDING_LIGHT)
            }
            MissionType.SURVIVAL -> {
                // Broad oil/grate visual loop rings guiding kiting flow
                props += EnvProp(W * 0.5f - 360f, H * 0.5f - 360f, 720f, 720f, EnvPropKind.REACTOR_RING)
            }
            MissionType.BOSS_HUNT -> {
                if (arch.topology != MapTopologyKind.APEX_ARENA) {
                    addFramedBossArena(bp.bossArenaX, bp.bossArenaY, bp.bossArenaRadius)
                }
            }
            MissionType.ELIMINATION -> {
                // Extra tactical oil/rubble storytelling along lanes
                for (lane in bp.lanes.take(2)) {
                    props += EnvProp(lane.x + lane.w * 0.35f, lane.y + lane.h * 0.2f, 92f, 64f, EnvPropKind.OIL_STAIN)
                }
            }
        }

        // Biome-authentic ambient storytelling floor props
        val ambientPropCount = 26
        val biomePropKind = when (theme) {
            StageMapTheme.ARCTIC_RESEARCH -> EnvPropKind.ICE_CRACK
            StageMapTheme.ALIEN_JUNGLE -> EnvPropKind.ROOT_TENDRIL
            StageMapTheme.SECRET_LABORATORY -> EnvPropKind.SERVER_BANK
            StageMapTheme.INDUSTRIAL_COMPLEX -> EnvPropKind.PIPE_RUN
            StageMapTheme.RUINED_CITY, StageMapTheme.DESERT_FRONTIER -> EnvPropKind.RUBBLE_SCATTER
            StageMapTheme.ALIEN_MOTHERSHIP, StageMapTheme.ALIEN_DOMINION -> EnvPropKind.SPORE_POOL
            else -> EnvPropKind.FLOOR_GRATE
        }
        repeat(ambientPropCount) {
            val px = 220f + rng.nextFloat() * (W - 560f)
            val py = 220f + rng.nextFloat() * (H - 520f)
            val pw = 64f + rng.nextFloat() * 140f
            val ph = 28f + rng.nextFloat() * 68f
            val kind = when {
                it % 5 == 0 -> EnvPropKind.OIL_STAIN
                it % 7 == 0 -> EnvPropKind.CAUTION_STRIP
                else -> biomePropKind
            }
            props += EnvProp(px, py, pw, ph, kind, angleDeg = (rng.nextInt(4) * 90).toFloat())
        }

        return ChapterArchetypePlan(arch, floorKind, floors, props, planned)
    }
}
