package com.example

import android.content.ComponentCallbacks2
import com.example.game.AdaptiveHybridCache
import com.example.game.AdaptivePerformanceManager
import com.example.game.AtomicSaveStorage
import com.example.game.CachePriority
import com.example.game.CampaignData
import com.example.game.ClientUiSettings
import com.example.game.DevelopmentAccessConfig
import com.example.game.Difficulty
import com.example.game.DisplayRefreshRatePolicy
import com.example.game.GameResourceManager
import com.example.game.GearCatalog
import com.example.game.GearItemInstance
import com.example.game.GearRarity
import com.example.game.GearSetId
import com.example.game.GearSlot
import com.example.game.GraphicsPreset
import com.example.game.InventoryCategory
import com.example.game.InventoryItemInstance
import com.example.game.LocalSaveJsonCodec
import com.example.game.LocalSaveLoadResult
import com.example.game.LocalSaveMigration
import com.example.game.LocalSaveRepository
import com.example.game.MapBuilder
import com.example.game.MemoryPressureLevel
import com.example.game.MovementControlMode
import com.example.game.PreserveExistingSavePolicy
import com.example.game.SaveScheduleDecision
import com.example.game.SaveScope
import com.example.game.SaveTrigger
import com.example.game.ShootingControlMode
import com.example.game.TargetFpsTier
import com.example.game.UserPlayerProfile
import com.example.game.WeaponType
import com.example.game.toLocalSavePayload
import com.example.game.toUserPlayerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RhdV16ArchitectureTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `hybrid cache respects bounds, priority, reuse, pinning, and memory pressure`() {
        val evicted = mutableListOf<String>()
        val cache = AdaptiveHybridCache<String, String>(
            maxEntries = 3,
            maxWeightBytes = 300L,
            onEvict = { k, _ -> evicted += k }
        )

        cache.put("low_far", "v1", 100L, priority = CachePriority.LOW, relevance = 0.05f)
        cache.put("high_hot", "v2", 100L, priority = CachePriority.HIGH, relevance = 0.90f)
        cache.put("pinned_active", "v3", 100L, priority = CachePriority.CRITICAL, relevance = 1.0f, pinned = true)

        // Increase reuse likelihood of high_hot
        repeat(4) { assertEquals("v2", cache.get("high_hot")) }

        // Adding a 4th item must evict low_far instead of high_hot or pinned_active
        cache.put("normal_new", "v4", 100L, priority = CachePriority.NORMAL, relevance = 0.6f)
        assertFalse(cache.contains("low_far"))
        assertTrue(cache.contains("high_hot"))
        assertTrue(cache.contains("pinned_active"))
        assertTrue(cache.contains("normal_new"))
        assertTrue(evicted.contains("low_far"))

        // Critical memory pressure clears all unpinned entries while preserving pinned active resource
        cache.trimForMemoryPressure(MemoryPressureLevel.CRITICAL)
        assertTrue(cache.contains("pinned_active"))
        assertFalse(cache.contains("normal_new"))
        assertFalse(cache.contains("high_hot"))

        val stats = cache.stats()
        assertEquals(1, stats.entryCount)
        assertEquals(100L, stats.totalWeightBytes)
        assertTrue(stats.hits >= 4L)
        assertTrue(stats.evictions >= 3L)
    }

    @Test
    fun `hybrid cache supports concurrent access safely`() = runBlocking {
        val cache = AdaptiveHybridCache<Int, Int>(maxEntries = 16, maxWeightBytes = 1600L)
        val jobs = (0 until 8).map { worker ->
            async(Dispatchers.Default) {
                repeat(100) { i ->
                    val k = (worker * 13 + i) % 32
                    cache.put(k, k * 2, 100L, priority = if (k % 5 == 0) CachePriority.HIGH else CachePriority.NORMAL, relevance = (k % 10) / 10f)
                    cache.get(k)
                    if (i % 20 == 0) cache.updateRelevance(k, 0.9f)
                }
            }
        }
        jobs.awaitAll()
        val stats = cache.stats()
        assertTrue(stats.entryCount <= 16)
        assertTrue(stats.totalWeightBytes <= 1600L)
        assertTrue(stats.hits > 0L)
    }

    @Test
    fun `display refresh rate policy selects 120, 90, 60, and constrained 30 fps tiers accurately`() {
        assertEquals(
            TargetFpsTier.FPS_120,
            DisplayRefreshRatePolicy.chooseTargetFpsTier(listOf(60f, 90f, 120f), MemoryPressureLevel.NORMAL, false)
        )
        assertEquals(
            TargetFpsTier.FPS_90,
            DisplayRefreshRatePolicy.chooseTargetFpsTier(listOf(60f, 90f), MemoryPressureLevel.NORMAL, false)
        )
        assertEquals(
            TargetFpsTier.FPS_60,
            DisplayRefreshRatePolicy.chooseTargetFpsTier(listOf(60f), MemoryPressureLevel.NORMAL, false)
        )
        assertEquals(
            TargetFpsTier.FPS_30,
            DisplayRefreshRatePolicy.chooseTargetFpsTier(listOf(60f, 120f), MemoryPressureLevel.NORMAL, isLowRamDevice = true)
        )
        assertEquals(
            TargetFpsTier.FPS_30,
            DisplayRefreshRatePolicy.chooseTargetFpsTier(listOf(60f, 120f), MemoryPressureLevel.CRITICAL, isLowRamDevice = false)
        )
        assertEquals(
            TargetFpsTier.FPS_60,
            DisplayRefreshRatePolicy.chooseTargetFpsTier(listOf(60f, 90f, 120f), MemoryPressureLevel.HIGH, isLowRamDevice = false)
        )
    }

    @Test
    fun `adaptive performance trims within selected preset without ever downgrading user preset`() {
        var usedBytes = 200L * 1024L * 1024L
        val maxBytes = 1024L * 1024L * 1024L
        val manager = AdaptivePerformanceManager(
            initialPreset = GraphicsPreset.ULTRA,
            initialAdaptiveEnabled = true,
            supportedRefreshRatesProvider = { listOf(60f, 120f) },
            heapInfoProvider = { usedBytes to maxBytes }
        )
        manager.refreshCapabilitiesFromProviders()
        assertEquals(TargetFpsTier.FPS_120, manager.latestSnapshot.targetFpsTier)
        assertEquals(0, manager.currentProfile.trimTier)
        assertEquals(GraphicsPreset.ULTRA, manager.currentProfile.preset)

        // Feed slow frames (24ms > 120fps 8.33ms budget) across multiple eval windows
        repeat(AdaptivePerformanceManager.EVAL_INTERVAL_FRAMES * 6) {
            manager.recordFrame(0.024f, visibleObjects = 85, activeVfx = 420)
        }
        assertEquals(GraphicsPreset.ULTRA, manager.latestSnapshot.selectedPreset)
        assertEquals(GraphicsPreset.ULTRA, manager.currentProfile.preset)
        assertTrue(manager.currentProfile.trimTier >= 1)
        assertTrue(manager.currentProfile.effectiveMaxParticles < GraphicsPreset.ULTRA.maxParticles)

        // Disabling adaptive optimization restores full Ultra preset immediately
        manager.setAdaptiveEnabled(false)
        assertEquals(0, manager.currentProfile.trimTier)
        assertEquals(GraphicsPreset.ULTRA.maxParticles, manager.currentProfile.effectiveMaxParticles)
        assertEquals("PRESET LOCKED", manager.currentProfile.statusLabel)

        // Re-enable and verify critical heap pressure forces protective trim while keeping preset ULTRA
        manager.setAdaptiveEnabled(true)
        usedBytes = (maxBytes * 0.94f).toLong()
        val snap = manager.forceEvaluateNow()
        assertEquals(MemoryPressureLevel.CRITICAL, snap.memoryPressure)
        assertEquals(TargetFpsTier.FPS_30, snap.targetFpsTier)
        assertEquals(3, snap.trimTier)
        assertEquals(GraphicsPreset.ULTRA, snap.selectedPreset)
    }

    @Test
    fun `resource manager deduplicates concurrent loads, caps map cache, and preloads only next stage in chapter`() = runBlocking {
        val buildCount = AtomicInteger(0)
        val manager = GameResourceManager(
            context = null,
            mapBuilder = { stage ->
                buildCount.incrementAndGet()
                Thread.sleep(20L)
                MapBuilder.buildMap(stage)
            },
            maxCachedMaps = 3,
            maxMapCacheBytes = 4L * 1024L * 1024L
        )
        try {
            val stage0 = CampaignData.getStage(0)
            // Temporarily register a second stage in chapter 1 and additional stages to exercise bounded caching.
            val stage1 = CampaignData.appendStage(chapterIndex = 0) { chIdx, stageNum, _ ->
                CampaignData.createSequentialStage(
                    chapterIndex = chIdx,
                    stageNumber = stageNum,
                    isEmptySandboxMap = true,
                    autoSpawnEnemies = false,
                    autoCompleteWhenCleared = false
                )
            }
            val extraStages = (1..4).map { idx ->
                val ch = CampaignData.registerChapter(title = "Temp Chapter ${idx + 1}")
                CampaignData.appendStage(chapterIndex = ch.index) { chIdx, stageNum, _ ->
                    CampaignData.createSequentialStage(
                        chapterIndex = chIdx,
                        stageNumber = stageNum,
                        isEmptySandboxMap = true,
                        autoSpawnEnemies = false,
                        autoCompleteWhenCleared = false
                    )
                }
            }

            // Single-flight deduplication: 4 concurrent requests build stage 0 only once
            val results = (0 until 4).map { async(Dispatchers.Default) { manager.acquireStage(stage0) } }.awaitAll()
            assertEquals(1, buildCount.get())
            assertTrue(results.all { it.obstacles.isEmpty() })

            // Controlled next-stage preload loads at most stage 1 in same chapter
            manager.preloadNextStageIfInSameChapter(stage0)
            delay(180L)
            assertTrue(manager.snapshot().cachedMapCount <= 2)
            assertTrue(buildCount.get() <= 2)
            assertEquals(1, stage1.globalIndex)

            // Acquiring multiple chapters respects bounded capacity
            extraStages.forEach { st ->
                manager.acquireStage(st)
            }
            assertTrue(manager.snapshot().cachedMapCount <= 3)

            // Trim memory & shutdown release cleanly
            manager.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
            assertTrue(manager.snapshot().cachedMapCount <= 1)
            manager.releaseStage(extraStages.last().globalIndex)
            manager.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
            assertEquals(0, manager.snapshot().cachedMapCount)
        } finally {
            manager.shutdown()
            CampaignData.resetToDefaultSandbox()
        }
    }

    @Test
    fun `modular local save roundtrips all sections atomically and keeps backups clean`() = runBlocking {
        val repo = LocalSaveRepository(tempFolder.newFolder("saves_rt"))
        val gearItem = GearItemInstance(
            id = "g-101",
            slot = GearSlot.CHEST,
            rarity = GearRarity.LEGENDARY,
            level = 12,
            setId = GearSetId.VANGUARD,
            isLocked = true,
            createdAtMs = 123456L
        )
        val vaultItem = InventoryItemInstance(
            id = "v-201",
            category = InventoryCategory.UPGRADE_MATERIALS,
            itemKey = "mat_alloy",
            displayName = "Titanium Alloy",
            rarity = GearRarity.RARE,
            level = 1,
            isLocked = false,
            createdAtMs = 123457L
        )
        val profile = UserPlayerProfile(
            userId = "uid_prod_abc",
            playerId = "RHD-ABCD1234",
            credits = 4250,
            gems = 180,
            totalLifetimeXp = 19500L,
            totalLevelsGained = 7,
            claimedChapterMilestones = setOf(0, 1),
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.AK47.name),
            equippedWeapon = WeaponType.AK47,
            weaponLevels = mapOf(WeaponType.PISTOL.name to 2, WeaponType.AK47.name to 5),
            armorLevels = mapOf("VEST" to 3),
            permanentBoostLevels = mapOf("DAMAGE" to 2),
            reserveMedPacks = 2,
            nanoArmorBoosts = 1,
            overchargeCells = 1,
            gearInventory = mapOf(GearCatalog.itemKey(GearSlot.CHEST, GearRarity.LEGENDARY) to 1),
            equippedGear = mapOf(GearSlot.CHEST to GearRarity.LEGENDARY),
            gearItems = listOf(gearItem),
            equippedGearIds = mapOf(GearSlot.CHEST to gearItem.id),
            vaultItems = listOf(vaultItem),
            vaultInventoryMigrated = true,
            lockedItemIds = setOf(gearItem.id),
            unlockedGlobalStage = 32,
            stageStars = mapOf(0 to 3, 1 to 2, 31 to 3),
            bestScore = 88400,
            bestWave = 32,
            totalPlaytimeSeconds = 7200L,
            totalWins = 40,
            totalLosses = 5,
            settings = ClientUiSettings(
                soundEnabled = true,
                difficulty = Difficulty.ELITE,
                lastSelectedChapter = 2,
                movementMode = MovementControlMode.FLOATING_JOYSTICK,
                shootingMode = ShootingControlMode.MANUAL
            ),
            lastRewardTxnId = "rew-99",
            lastPurchaseTxnId = "buy-42",
            lastCraftTxnId = "crf-07"
        )

        val payload1 = profile.toLocalSavePayload(graphicsPreset = GraphicsPreset.ULTRA, adaptivePerformanceEnabled = false)
        assertTrue(repo.saveProfile(SaveScope.PRODUCTION_ACCOUNT, "uid_prod_abc", payload1).isSuccess)

        val primaryFile = repo.saveFileFor(SaveScope.PRODUCTION_ACCOUNT, "uid_prod_abc")
        assertTrue(primaryFile.exists())
        assertFalse(AtomicSaveStorage.tempFileFor(primaryFile).exists())

        // Second save creates backup .bak of first valid save
        val payload2 = payload1.copy(progression = payload1.progression.copy(credits = 5000))
        assertTrue(repo.saveProfile(SaveScope.PRODUCTION_ACCOUNT, "uid_prod_abc", payload2).isSuccess)
        assertTrue(AtomicSaveStorage.backupFileFor(primaryFile).exists())

        val loaded = repo.loadProfile(SaveScope.PRODUCTION_ACCOUNT, "uid_prod_abc")
        assertTrue(loaded is LocalSaveLoadResult.LoadedPrimary)
        val env = (loaded as LocalSaveLoadResult.LoadedPrimary).envelope
        assertEquals(LocalSaveMigration.CURRENT_SCHEMA_VERSION, env.schemaVersion)
        assertEquals(5000, env.payload.progression.credits)
        assertEquals(GraphicsPreset.ULTRA.name, env.payload.settings.graphicsPreset)
        assertFalse(env.payload.settings.adaptivePerformanceEnabled)

        val restored = env.payload.toUserPlayerProfile()
        assertEquals(profile.playerId, restored.playerId)
        assertEquals(profile.unlockedGlobalStage, restored.unlockedGlobalStage)
        assertEquals(profile.stageStars, restored.stageStars)
        assertEquals(profile.gearItems.single().id, restored.gearItems.single().id)
        assertEquals(profile.vaultItems.single().id, restored.vaultItems.single().id)
        assertEquals(Difficulty.ELITE, restored.settings?.difficulty)
    }

    @Test
    fun `corrupted primary save recovers automatically from valid backup`() = runBlocking {
        val repo = LocalSaveRepository(tempFolder.newFolder("saves_corrupt"))
        val p1 = UserPlayerProfile(userId = "uid_recovery", credits = 1111).toLocalSavePayload()
        val p2 = UserPlayerProfile(userId = "uid_recovery", credits = 2222).toLocalSavePayload()
        assertTrue(repo.saveProfile(SaveScope.PRODUCTION_ACCOUNT, "uid_recovery", p1).isSuccess)
        assertTrue(repo.saveProfile(SaveScope.PRODUCTION_ACCOUNT, "uid_recovery", p2).isSuccess)

        // Tamper with primary save content to break SHA-256 checksum
        val primary = repo.saveFileFor(SaveScope.PRODUCTION_ACCOUNT, "uid_recovery")
        val tampered = primary.readText(Charsets.UTF_8).replace("2222", "999999")
        primary.writeText(tampered, Charsets.UTF_8)

        val outcome = repo.loadProfile(SaveScope.PRODUCTION_ACCOUNT, "uid_recovery")
        assertTrue(outcome is LocalSaveLoadResult.RecoveredFromBackup)
        val recovered = (outcome as LocalSaveLoadResult.RecoveredFromBackup).envelope
        assertEquals(1111, recovered.payload.progression.credits)
    }

    @Test
    fun `legacy v1 flat save migrates cleanly to schema v2 including legacy slot names`() {
        val v1Json = JSONObject().apply {
            put("userId", "legacy_uid_1")
            put("playerId", "RHD-LEGACY01")
            put("credits", 777)
            put("gems", 55)
            put("unlockedGlobalStage", 4)
            put("unlockedWeapons", JSONArray().put("PISTOL"))
            put("gearInventory", JSONObject().apply {
                put("SHIRT_RARE", 2)
                put("TROUSERS_EPIC", 1)
                put("SHOES_COMMON", 3)
            })
            put("equippedGear", JSONObject().apply {
                put("SHIRT", "RARE")
                put("TROUSERS", "EPIC")
                put("SHOES", "COMMON")
            })
            put("settings", JSONObject().apply {
                put("difficulty", "HARD")
                put("lastSelectedChapter", 1)
            })
        }.toString()

        val parsed = LocalSaveJsonCodec.decodeAndVerifyEnvelope(v1Json, SaveScope.PRODUCTION_ACCOUNT)
        assertTrue(parsed.isSuccess)
        val env = parsed.getOrThrow()
        assertEquals(2, env.schemaVersion)
        assertEquals(777, env.payload.progression.credits)
        assertEquals(55, env.payload.progression.gems)
        assertEquals(4, env.payload.campaign.unlockedGlobalStage)
        assertEquals("RARE", env.payload.equipment.equippedGear[GearSlot.CHEST.name])
        assertEquals("EPIC", env.payload.equipment.equippedGear[GearSlot.PANTS.name])
        assertEquals("COMMON", env.payload.equipment.equippedGear[GearSlot.BOOTS.name])
        assertEquals(2, env.payload.equipment.gearInventory[GearCatalog.itemKey(GearSlot.CHEST, GearRarity.RARE)])
        assertTrue(env.payload.settings.adaptivePerformanceEnabled)

        // Future schema version must be rejected safely
        val futureJson = JSONObject().put("schemaVersion", 99).toString()
        assertTrue(LocalSaveJsonCodec.decodeAndVerifyEnvelope(futureJson, SaveScope.PRODUCTION_ACCOUNT).isFailure)
    }

    @Test
    fun `production and sandbox save scopes are strictly isolated`() = runBlocking {
        val repo = LocalSaveRepository(tempFolder.newFolder("saves_iso"))
        val prodPayload = UserPlayerProfile(userId = "real_user_1", credits = 1000).toLocalSavePayload()
        val sandboxPayload = UserPlayerProfile(userId = DevelopmentAccessConfig.SANDBOX_USER_ID, credits = 99999).toLocalSavePayload()

        // Cross-scope writes throw SecurityException
        assertTrue(repo.saveProfile(SaveScope.PRODUCTION_ACCOUNT, DevelopmentAccessConfig.SANDBOX_USER_ID, sandboxPayload).exceptionOrNull() is SecurityException)
        assertTrue(repo.saveProfile(SaveScope.SANDBOX_ISOLATED, "real_user_1", prodPayload).exceptionOrNull() is SecurityException)

        // Valid isolated writes store under separate directories
        assertTrue(repo.saveProfile(SaveScope.PRODUCTION_ACCOUNT, "real_user_1", prodPayload).isSuccess)
        assertTrue(repo.saveProfile(SaveScope.SANDBOX_ISOLATED, DevelopmentAccessConfig.SANDBOX_USER_ID, sandboxPayload).isSuccess)

        val prodFile = repo.saveFileFor(SaveScope.PRODUCTION_ACCOUNT, "real_user_1")
        val sbFile = repo.saveFileFor(SaveScope.SANDBOX_ISOLATED, DevelopmentAccessConfig.SANDBOX_USER_ID)
        assertTrue(prodFile.absolutePath.contains("/prod/"))
        assertTrue(sbFile.absolutePath.contains("/sandbox/"))
        assertFalse(prodFile.absolutePath == sbFile.absolutePath)

        // Save schedule policy defers unfinalized automatic hooks
        assertEquals(SaveScheduleDecision.Defer, PreserveExistingSavePolicy.evaluate(SaveTrigger.STAGE_CHECKPOINT_HOOK, true))
        assertEquals(SaveScheduleDecision.Defer, PreserveExistingSavePolicy.evaluate(SaveTrigger.SESSION_PAUSE_HOOK, true))
        assertEquals(SaveScheduleDecision.Defer, PreserveExistingSavePolicy.evaluate(SaveTrigger.PROCESS_EXIT_HOOK, true))
        assertTrue(PreserveExistingSavePolicy.evaluate(SaveTrigger.MANUAL_EXPLICIT, true) is SaveScheduleDecision.Proceed)
    }

    @Test
    fun `campaign integrity and monotonic version metadata are preserved`() {
        assertEquals(1, CampaignData.CHAPTER_COUNT)
        assertEquals(1, CampaignData.TOTAL_STAGES)
        assertTrue(Regex("""^\d+\.\d+\.\d+$""").matches(BuildConfig.VERSION_NAME))
        assertTrue(BuildConfig.VERSION_CODE >= 24)
        assertEquals(0, CampaignData.getStage(149).globalIndex)
        assertTrue(CampaignData.getStage(0).isEmptySandboxMap)
    }
}
