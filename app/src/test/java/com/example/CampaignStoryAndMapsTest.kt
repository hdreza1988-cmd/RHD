package com.example

import com.example.game.CampaignData
import com.example.game.MapBuilder
import com.example.game.StageMapTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class CampaignStoryAndMapsTest {

    @Test
    fun `campaign has exact 10 chapters, 150 stages, 30 bosses, and exact story titles`() {
        val expectedTitles = listOf(
            "THE FALLEN OUTPOST",
            "THE LIVING JUNGLE",
            "THE IRON GRAVEYARD",
            "FROZEN SILENCE",
            "CITY OF ASHES",
            "PROJECT NEMESIS",
            "THE LOST FRONTIER",
            "THE LAST SIGNAL",
            "THE ALIEN DOMINION",
            "THE FINAL RECKONING"
        )
        val expectedThemes = listOf(
            StageMapTheme.DESERT_MILITARY,
            StageMapTheme.ALIEN_JUNGLE,
            StageMapTheme.INDUSTRIAL_COMPLEX,
            StageMapTheme.ARCTIC_RESEARCH,
            StageMapTheme.RUINED_CITY,
            StageMapTheme.SECRET_LABORATORY,
            StageMapTheme.DESERT_FRONTIER,
            StageMapTheme.MOUNTAIN_FORTRESS,
            StageMapTheme.ALIEN_DOMINION,
            StageMapTheme.ALIEN_MOTHERSHIP
        )
        val expectedBosses = listOf(
            listOf("Outpost Commander", "Siege Brute", "Signal Keeper"),
            listOf("Thorn Guardian", "Brood Matriarch", "Hive Mother"),
            listOf("Steel Ravager", "Furnace Beast", "Iron Colossus"),
            listOf("Frost Stalker", "Cryo Titan", "The Frostborn"),
            listOf("The Butcher", "Security Overlord", "The Executioner"),
            listOf("The Abomination", "Nemesis Prototype", "The Nemesis Prime"),
            listOf("Burrower", "The Warlord", "The Gatekeeper"),
            listOf("Storm Bringer", "The Signal Keeper", "The Ascendant"),
            listOf("Ancient Guardian", "The Overlord's General", "The Overlord"),
            listOf("The Eternal Guardian", "The Devourer", "The Primordial")
        )

        assertEquals(10, CampaignData.chapters.size)
        assertEquals(150, CampaignData.allStages.size)
        assertEquals(expectedTitles, CampaignData.chapters.map { it.title })
        assertEquals(expectedThemes, CampaignData.chapters.map { it.primaryMapTheme })
        assertEquals(expectedBosses, CampaignData.chapters.map { it.bossNames })

        val bossStages = CampaignData.allStages.filter { it.isBossStage }
        assertEquals(30, bossStages.size)
        assertTrue(bossStages.all { it.stageNumber in listOf(5, 10, 15) })

        val uniqueStageNames = mutableSetOf<String>()
        CampaignData.chapters.forEachIndexed { chIdx, chapter ->
            assertEquals(15, chapter.stages.size)
            assertTrue(chapter.endingTransmission.isNotBlank())
            assertTrue(chapter.nextChapterHint.isNotBlank())
            chapter.stages.forEach { st ->
                assertEquals(
                    "Stage ${st.chapterNumber}-${st.stageNumber} must use chapter map theme",
                    chapter.primaryMapTheme,
                    st.mapTheme
                )
                assertTrue(st.stageName.isNotBlank())
                assertTrue("Duplicate stage name: ${st.stageName}", uniqueStageNames.add(st.stageName))
                assertTrue(st.location.isNotBlank())
                assertTrue(st.storyBriefing.isNotBlank())
                assertTrue(st.missionObjective.isNotBlank())
                if (st.isBossStage) {
                    val expectedBoss = expectedBosses[chIdx][st.bossLevel - 1]
                    assertEquals(expectedBoss, st.bossName)
                    assertTrue(st.bossEncounterBrief.isNotBlank())
                }
            }
        }
        assertEquals(150, uniqueStageNames.size)
    }

    @Test
    fun `different chapters produce genuinely distinct map layouts and same chapter stages vary deterministically`() {
        val chapterSignatures = CampaignData.chapters.map { ch ->
            val m = MapBuilder.buildMap(ch.stages.first())
            listOf(
                m.style.name,
                m.lanes.map { "${it.kind}:${it.x.toInt()},${it.y.toInt()},${it.w.toInt()},${it.h.toInt()}" },
                m.landmarks.map { it.kind.name },
                m.obstacles.size
            ).toString()
        }
        assertEquals(
            "All 10 chapters must generate distinct map architectures",
            10,
            chapterSignatures.toSet().size
        )

        // Same stage seed must be strictly deterministic
        val s1 = CampaignData.getStage(0)
        val m1a = MapBuilder.buildMap(s1)
        val m1b = MapBuilder.buildMap(s1)
        assertEquals(m1a.playerSpawnX, m1b.playerSpawnX, 0.001f)
        assertEquals(m1a.playerSpawnY, m1b.playerSpawnY, 0.001f)
        assertEquals(m1a.obstacles.size, m1b.obstacles.size)
        assertEquals(
            m1a.obstacles.map { Triple(it.x, it.y, it.kind) },
            m1b.obstacles.map { Triple(it.x, it.y, it.kind) }
        )

        // Within every chapter, all 15 stages must produce distinct obstacle layouts
        CampaignData.chapters.forEach { ch ->
            val stageLayouts = ch.stages.map { st ->
                val m = MapBuilder.buildMap(st)
                m.obstacles.map { "${it.x.toInt()}:${it.y.toInt()}:${it.w.toInt()}x${it.h.toInt()}" }.joinToString("|")
            }.toSet()
            assertEquals("Chapter ${ch.number} stages must have 15 distinct layouts", 15, stageLayouts.size)
        }
    }

    @Test
    fun `all 150 generated maps satisfy bounds, non-overlap, safe spawns, boss arena clearance, and BFS reachability`() {
        val margin = 99f
        CampaignData.allStages.forEach { stage ->
            val map = MapBuilder.buildMap(stage)
            val label = "CH${stage.chapterNumber}-S${stage.stageNumber}"

            // Player spawn inside world bounds and outside obstacles
            assertTrue("$label player spawn X out of bounds", map.playerSpawnX in margin..(MapBuilder.WORLD_WIDTH - margin))
            assertTrue("$label player spawn Y out of bounds", map.playerSpawnY in margin..(MapBuilder.WORLD_HEIGHT - margin))
            map.obstacles.forEach { o ->
                val cx = map.playerSpawnX.coerceIn(o.x, o.x + o.w)
                val cy = map.playerSpawnY.coerceIn(o.y, o.y + o.h)
                assertTrue(
                    "$label player spawn overlaps obstacle ${o.id}",
                    hypot(map.playerSpawnX - cx, map.playerSpawnY - cy) >= 26f
                )
                assertTrue("$label obstacle left out of bounds", o.x >= margin)
                assertTrue("$label obstacle top out of bounds", o.y >= margin)
                assertTrue("$label obstacle right out of bounds", o.x + o.w <= MapBuilder.WORLD_WIDTH - margin)
                assertTrue("$label obstacle bottom out of bounds", o.y + o.h <= MapBuilder.WORLD_HEIGHT - margin)
            }

            // No solid obstacle overlaps
            for (i in map.obstacles.indices) {
                val a = map.obstacles[i]
                for (j in i + 1 until map.obstacles.size) {
                    val b = map.obstacles[j]
                    val sepX = a.x + a.w <= b.x || b.x + b.w <= a.x
                    val sepY = a.y + a.h <= b.y || b.y + b.h <= a.y
                    assertTrue("$label obstacles ${a.id} and ${b.id} overlap", sepX || sepY)
                }
            }

            // Valid enemy spawns exist and stay reachable from player spawn
            assertTrue("$label must have enemy spawn points", map.enemySpawnPoints.isNotEmpty())
            map.enemySpawnPoints.forEach { (ex, ey) ->
                assertTrue("$label enemy spawn X out of bounds", ex in margin..(MapBuilder.WORLD_WIDTH - margin))
                assertTrue("$label enemy spawn Y out of bounds", ey in margin..(MapBuilder.WORLD_HEIGHT - margin))
                assertTrue(
                    "$label enemy spawn ($ex,$ey) unreachable from player spawn",
                    MapBuilder.isReachable(map, ex, ey)
                )
            }

            // Boss stages keep spacious arena clear & reachable
            if (stage.isBossStage) {
                assertTrue(
                    "$label boss arena unreachable",
                    MapBuilder.isReachable(map, map.bossArenaCenterX, map.bossArenaCenterY)
                )
                map.obstacles.filter { !it.destructible }.forEach { o ->
                    val cx = o.x + o.w * 0.5f
                    val cy = o.y + o.h * 0.5f
                    val dist = hypot(cx - map.bossArenaCenterX, cy - map.bossArenaCenterY)
                    assertTrue(
                        "$label boss arena obstructed by obstacle ${o.id} (dist=$dist)",
                        dist >= 200f
                    )
                }
            }
        }
    }
}
