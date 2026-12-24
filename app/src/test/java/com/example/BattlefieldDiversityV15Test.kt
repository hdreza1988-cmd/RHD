package com.example

import com.example.game.CampaignData
import com.example.game.EnvPropKind
import com.example.game.GeneratedBattlefieldMap
import com.example.game.MapBuilder
import com.example.game.MapFingerprint
import com.example.game.MissionType
import com.example.game.ObstacleRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class BattlefieldDiversityV15Test {

    @Test
    fun `all 150 stage maps are deterministic, uniquely fingerprinted, populated with rooms and props, and structurally valid`() {
        val chapters = CampaignData.chapters
        assertEquals(10, chapters.size)

        val allFingerprints = mutableSetOf<String>()
        val allArchetypeIds = mutableSetOf<String>()
        val allArchetypeNames = mutableSetOf<String>()
        val seenMissionTypes = mutableSetOf<MissionType>()

        for (chapter in chapters) {
            val chapterMaps = mutableListOf<GeneratedBattlefieldMap>()
            val chapterFingerprints = mutableListOf<MapFingerprint>()
            val chapterTopologies = mutableSetOf<String>()

            for (stage in chapter.stages) {
                val mapA = MapBuilder.buildMap(stage)
                val mapB = MapBuilder.buildMap(stage)

                // Determinism check
                assertEquals("Archetype ID must be deterministic for ${stage.globalIndex}", mapA.archetypeId, mapB.archetypeId)
                assertEquals("Fingerprint must be deterministic for ${stage.globalIndex}", mapA.layoutFingerprint.signature, mapB.layoutFingerprint.signature)
                assertEquals("Obstacle count must be deterministic for ${stage.globalIndex}", mapA.obstacles.size, mapB.obstacles.size)
                assertEquals("FloorZone count must be deterministic for ${stage.globalIndex}", mapA.floorZones.size, mapB.floorZones.size)
                assertEquals("EnvProp count must be deterministic for ${stage.globalIndex}", mapA.envProps.size, mapB.envProps.size)

                // Uniqueness checks
                assertTrue("Duplicate archetype ID: ${mapA.archetypeId}", allArchetypeIds.add(mapA.archetypeId))
                assertTrue("Duplicate archetype name: ${mapA.archetypeName}", allArchetypeNames.add(mapA.archetypeName))
                assertTrue("Duplicate fingerprint signature for stage ${stage.globalIndex}: ${mapA.layoutFingerprint.signature}", allFingerprints.add(mapA.layoutFingerprint.signature))

                val topoToken = mapA.archetypeId.substringAfter("_S").substringAfter("_")
                chapterTopologies.add(topoToken)
                seenMissionTypes.add(stage.missionType)

                // Architectural richness checks
                assertTrue("Stage ${stage.globalIndex} must have at least 1 FloorZone", mapA.floorZones.isNotEmpty())
                assertTrue("Stage ${stage.globalIndex} must have storytelling EnvProps", mapA.envProps.size >= 20)

                // World bounds & non-overlap checks
                for (i in mapA.obstacles.indices) {
                    val o = mapA.obstacles[i]
                    assertTrue("Obstacle out of X bounds on stage ${stage.globalIndex}", o.x >= 0f && o.x + o.w <= MapBuilder.WORLD_WIDTH)
                    assertTrue("Obstacle out of Y bounds on stage ${stage.globalIndex}", o.y >= 0f && o.y + o.h <= MapBuilder.WORLD_HEIGHT)
                    for (j in i + 1 until mapA.obstacles.size) {
                        val b = mapA.obstacles[j]
                        val overlaps = o.x < b.x + b.w && o.x + o.w > b.x && o.y < b.y + b.h && o.y + o.h > b.y
                        assertFalse("Overlapping obstacles on stage ${stage.globalIndex}: ${o.id} & ${b.id}", overlaps)
                    }
                }

                // Player spawn clearance
                for (o in mapA.obstacles) {
                    val cx = mapA.playerSpawnX.coerceIn(o.x, o.x + o.w)
                    val cy = mapA.playerSpawnY.coerceIn(o.y, o.y + o.h)
                    assertTrue(
                        "Obstacle too close to player spawn on stage ${stage.globalIndex}",
                        hypot(mapA.playerSpawnX - cx, mapA.playerSpawnY - cy) >= 55f
                    )
                }

                // Enemy spawn & boss arena BFS reachability
                assertTrue("Stage ${stage.globalIndex} must have enemy spawn points", mapA.enemySpawnPoints.isNotEmpty())
                for ((ex, ey) in mapA.enemySpawnPoints) {
                    assertTrue("Enemy spawn ($ex,$ey) unreachable on stage ${stage.globalIndex}", MapBuilder.isReachable(mapA, ex, ey))
                }
                assertTrue("Boss arena unreachable on stage ${stage.globalIndex}", MapBuilder.isReachable(mapA, mapA.bossArenaCenterX, mapA.bossArenaCenterY))

                // Boss arena framing
                if (stage.isBossStage) {
                    assertTrue(
                        "Boss stage ${stage.globalIndex} must include framed APEX ARENA FloorZone",
                        mapA.floorZones.any { it.label == "APEX ARENA" }
                    )
                    assertTrue(
                        "Boss stage ${stage.globalIndex} must include REACTOR_RING framing prop",
                        mapA.envProps.any { it.kind == EnvPropKind.REACTOR_RING }
                    )
                }

                // Deduplication pass check
                val deduped = MapBuilder.buildMap(stage, chapterFingerprints)
                chapterFingerprints += deduped.layoutFingerprint
                chapterMaps += deduped
            }

            assertTrue("Chapter ${chapter.number} must use >= 12 distinct topologies, got ${chapterTopologies.size}", chapterTopologies.size >= 12)
            assertEquals(15, chapterMaps.size)

            // Verify average intra-chapter pairwise similarity stays well below near-duplicate threshold
            var sumSim = 0f
            var pairs = 0
            for (i in chapterFingerprints.indices) {
                for (j in i + 1 until chapterFingerprints.size) {
                    sumSim += chapterFingerprints[i].similarity(chapterFingerprints[j])
                    pairs++
                }
            }
            val avgSim = sumSim / pairs.coerceAtLeast(1)
            assertTrue("Chapter ${chapter.number} average similarity too high: $avgSim", avgSim < 0.62f)
        }

        assertEquals(150, allArchetypeIds.size)
        assertEquals(150, allArchetypeNames.size)
        assertEquals(150, allFingerprints.size)
        assertEquals(MissionType.entries.toSet(), seenMissionTypes)
    }

    @Test
    fun `chapter roles and storytelling props match distinct chapter environments`() {
        val jungle = MapBuilder.buildMap(CampaignData.getStage(1 * 15 + 1))
        assertTrue(jungle.obstacles.any { it.role == ObstacleRole.ORGANIC_MASS } || jungle.envProps.any { it.kind == EnvPropKind.ROOT_TENDRIL || it.kind == EnvPropKind.SPORE_POOL })

        val dominion = MapBuilder.buildMap(CampaignData.getStage(8 * 15 + 4))
        assertTrue(dominion.obstacles.any { it.role == ObstacleRole.CRYSTAL_PYLON })

        val arctic = MapBuilder.buildMap(CampaignData.getStage(3 * 15 + 2))
        assertTrue(arctic.envProps.any { it.kind == EnvPropKind.ICE_CRACK || it.kind == EnvPropKind.SERVER_BANK })
    }

    @Test
    fun `build configuration reports valid monotonic version metadata`() {
        assertTrue(Regex("""^\d+\.\d+\.\d+$""").matches(BuildConfig.VERSION_NAME))
        assertTrue(BuildConfig.VERSION_CODE >= 24)
    }
}
