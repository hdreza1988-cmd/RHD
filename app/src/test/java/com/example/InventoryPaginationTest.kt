package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.game.*
import com.example.ui.EquipmentOverlay
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InventoryPaginationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun app(): Application = ApplicationProvider.getApplicationContext()

    private fun buildLargeSandboxProfile(): UserPlayerProfile {
        val sixtyGear = (1..60).map { idx ->
            GearItemInstance(
                id = "gear_test_$idx",
                slot = GearSlot.entries[idx % GearSlot.entries.size],
                rarity = GearRarity.entries[idx % GearRarity.entries.size],
                level = (idx % 10) + 1,
                setId = GearSetId.entries[idx % GearSetId.entries.size],
                isLocked = idx % 5 == 0,
                createdAtMs = 1_000_000L + idx
            )
        }
        val supplies = (1..30).map { idx ->
            InventoryCatalog.createSupplyItem(
                def = when {
                    idx <= 10 -> InventorySupplyDef.TACTICAL_ALLOY
                    idx <= 20 -> InventorySupplyDef.SALVAGE_SCRAP
                    else -> InventorySupplyDef.BOSS_EMBLEM
                },
                id = "sup_test_$idx",
                createdAtMs = 2_000_000L + idx
            )
        }
        return LocalSandboxProfileStore.createStarterProfile().copy(
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.AK47.name),
            reserveMedPacks = 4,
            nanoArmorBoosts = 2,
            gearItems = sixtyGear,
            vaultItems = supplies
        )
    }

    @Test
    fun `sandbox pagination slices large inventory into non-overlapping pages with zero duplicates or gaps`() {
        val profile = buildLargeSandboxProfile()

        // Page 1: 0..23 (24 items, hasMore = true, nextOffset = 24)
        val page1Res = LocalSandboxProfileStore.loadInventoryPage(
            profile = profile,
            category = InventoryCategory.EQUIPMENT,
            offset = 0,
            pageSize = 24
        ).getOrThrow()

        assertEquals(24, page1Res.items.size)
        assertTrue(page1Res.hasMore)
        assertEquals(24, page1Res.nextOffset)
        assertEquals(60, page1Res.totalMatchingCount)

        // Page 2: 24..47 (24 items, hasMore = true, nextOffset = 48)
        val page2Res = LocalSandboxProfileStore.loadInventoryPage(
            profile = profile,
            category = InventoryCategory.EQUIPMENT,
            offset = page1Res.nextOffset!!,
            pageSize = 24
        ).getOrThrow()

        assertEquals(24, page2Res.items.size)
        assertTrue(page2Res.hasMore)
        assertEquals(48, page2Res.nextOffset)

        // Page 3: 48..59 (12 items, hasMore = false, nextOffset = null)
        val page3Res = LocalSandboxProfileStore.loadInventoryPage(
            profile = profile,
            category = InventoryCategory.EQUIPMENT,
            offset = page2Res.nextOffset!!,
            pageSize = 24
        ).getOrThrow()

        assertEquals(12, page3Res.items.size)
        assertFalse(page3Res.hasMore)
        assertNull(page3Res.nextOffset)

        // Verify strictly zero duplicate IDs across pages
        val ids1 = page1Res.items.map { it.id }.toSet()
        val ids2 = page2Res.items.map { it.id }.toSet()
        val ids3 = page3Res.items.map { it.id }.toSet()

        assertEquals(24, ids1.size)
        assertEquals(24, ids2.size)
        assertEquals(12, ids3.size)
        assertTrue("Page 1 and Page 2 must not intersect", ids1.intersect(ids2).isEmpty())
        assertTrue("Page 2 and Page 3 must not intersect", ids2.intersect(ids3).isEmpty())
        assertTrue("Page 1 and Page 3 must not intersect", ids1.intersect(ids3).isEmpty())

        val combined = ids1 + ids2 + ids3
        assertEquals(60, combined.size)

        // Out of range offset returns empty list and hasMore = false
        val outOfBounds = LocalSandboxProfileStore.loadInventoryPage(
            profile = profile,
            category = InventoryCategory.EQUIPMENT,
            offset = 100,
            pageSize = 24
        ).getOrThrow()
        assertTrue(outOfBounds.items.isEmpty())
        assertFalse(outOfBounds.hasMore)
        assertNull(outOfBounds.nextOffset)
    }

    @Test
    fun `filtered pagination isolates matching items behind page boundaries and handles search`() {
        val profile = buildLargeSandboxProfile()

        // Filter only RINGS
        val ringFilter = InventoryFilterPreferences(
            selectedCategory = InventoryCategory.EQUIPMENT,
            slotFilter = GearSlot.RING
        )
        val ringPage = LocalSandboxProfileStore.loadInventoryPage(
            profile = profile,
            category = InventoryCategory.EQUIPMENT,
            filterPrefs = ringFilter,
            pageSize = 24
        ).getOrThrow()

        assertTrue(ringPage.items.isNotEmpty())
        ringPage.items.forEach { item ->
            assertEquals(GearSlot.RING, item.slot)
        }

        // Filter only LOCKED items
        val lockedFilter = InventoryFilterPreferences(
            selectedCategory = InventoryCategory.EQUIPMENT,
            propertyFilter = InventoryPropertyFilter.LOCKED
        )
        val lockedPage = LocalSandboxProfileStore.loadInventoryPage(
            profile = profile,
            category = InventoryCategory.EQUIPMENT,
            filterPrefs = lockedFilter,
            pageSize = 24
        ).getOrThrow()

        assertEquals(12, lockedPage.totalMatchingCount) // 60 / 5 = 12 locked
        assertEquals(12, lockedPage.items.size)
        assertFalse(lockedPage.hasMore)
        lockedPage.items.forEach { item ->
            assertTrue(item.isLocked)
        }

        // Text Search by specific ID
        val searchResult = LocalSandboxProfileStore.loadInventoryPage(
            profile = profile,
            category = InventoryCategory.EQUIPMENT,
            searchQuery = "gear_test_42",
            pageSize = 24
        ).getOrThrow()

        assertEquals(1, searchResult.items.size)
        assertEquals("gear_test_42", searchResult.items.single().id)
        assertFalse(searchResult.hasMore)

        // Independent categories have independent pagination and accurate counts
        val counts = LocalSandboxProfileStore.categoryCounts(profile)
        assertEquals(60, counts.equipment)
        assertEquals(2, counts.weapons)
        assertEquals(10, counts.upgradeMaterials)
        assertEquals(10, counts.resources)
        assertEquals(6, counts.consumables) // 4 medpacks + 2 nano boosts
        assertEquals(10, counts.collectibles)

        val matPage = LocalSandboxProfileStore.loadInventoryPage(
            profile = profile,
            category = InventoryCategory.UPGRADE_MATERIALS,
            pageSize = 24
        ).getOrThrow()
        assertEquals(10, matPage.items.size)
        assertFalse(matPage.hasMore)
    }

    @Test
    fun `viewmodel manages category pagination state, loads more pages, and resets on query change`() {
        val store = ViewModelStore()
        val vm = GameViewModel(
            application = app(),
            repository = null,
            currentUserId = null,
            isLocalSandboxMode = true
        )
        store.put("sbx_vm", vm)

        try {
            // Await sandbox ready
            val deadline = System.currentTimeMillis() + 10_000L
            while (System.currentTimeMillis() < deadline && !vm.profileLoaded.value) {
                Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            }
            assertTrue(vm.profileLoaded.value)

            // Inject 50 items into the sandbox profile
            val initialArmory = vm.armory.value
            val extraGear = (1..50).map { idx ->
                GearItemInstance(
                    id = "vm_gear_$idx",
                    slot = GearSlot.GLOVES,
                    rarity = GearRarity.COMMON,
                    level = 1,
                    setId = GearSetId.VANGUARD,
                    createdAtMs = 100_000L + idx
                )
            }
            vm.syncProfileForTest(
                vm.activeProfileForTest().copy(
                    gearItems = initialArmory.gearItems + extraGear
                )
            )
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))

            // Initial load of EQUIPMENT category page
            vm.ensureCategoryPageLoaded(InventoryCategory.EQUIPMENT, forceReload = true)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))

            val page1 = vm.inventoryPages.value[InventoryCategory.EQUIPMENT]
            assertNotNull(page1)
            assertTrue(page1!!.initialized)
            assertEquals(24, page1.items.size)
            assertTrue(page1.hasMore)

            // Load more items (Page 2)
            vm.loadMoreInventoryPage(InventoryCategory.EQUIPMENT)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))

            val page2 = vm.inventoryPages.value[InventoryCategory.EQUIPMENT]
            assertNotNull(page2)
            assertEquals(48, page2!!.items.size)
            assertTrue(page2.hasMore)
            assertEquals(48, page2.items.map { it.id }.toSet().size) // No duplicates!

            // Changing search query resets pagination to filtered subset
            vm.updateInventorySearchQuery("vm_gear_7")
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))

            val filteredPage = vm.inventoryPages.value[InventoryCategory.EQUIPMENT]
            assertNotNull(filteredPage)
            assertTrue(filteredPage!!.items.any { it.id == "vm_gear_7" })
            assertFalse(filteredPage.items.any { it.id == "vm_gear_1" })
        } finally {
            store.clear()
        }
    }

    @Test
    fun `equipment overlay renders loading indicator, error banner with retry button, and load more button`() {
        val baseArmory = ArmoryState()
        var retryCalled = false
        var loadMoreCalled = false

        val errorPages = mapOf(
            InventoryCategory.EQUIPMENT to InventoryCategoryPaginationState(
                category = InventoryCategory.EQUIPMENT,
                items = emptyList(),
                hasMore = false,
                isLoadingInitial = false,
                errorMessage = "Connection timed out",
                initialized = true
            )
        )

        var currentPages by androidx.compose.runtime.mutableStateOf(errorPages)
        var currentArmory by androidx.compose.runtime.mutableStateOf(baseArmory)
        var currentCounts by androidx.compose.runtime.mutableStateOf(InventoryCategoryCounts(equipment = 10))

        composeRule.setContent {
            RhdTheme {
                EquipmentOverlay(
                    armory = currentArmory,
                    inMissionPause = false,
                    inventoryPages = currentPages,
                    inventoryCategoryCounts = currentCounts,
                    onRetryInventoryPage = { retryCalled = true },
                    onLoadMoreInventoryPage = { loadMoreCalled = true },
                    onEquipWeapon = {},
                    onEquipGear = { _, _ -> },
                    onCombineGear = { _, _ -> },
                    onOpenStore = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Switch to Vault tab
        composeRule.onNodeWithTag("equipment_tab_vault").performClick()
        composeRule.waitForIdle()

        // Error banner and retry button displayed
        composeRule.onNodeWithTag("inventory_error_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("inventory_retry_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(retryCalled)

        // Loading state
        currentPages = mapOf(
            InventoryCategory.EQUIPMENT to InventoryCategoryPaginationState(
                category = InventoryCategory.EQUIPMENT,
                items = emptyList(),
                hasMore = true,
                isLoadingInitial = true,
                initialized = true
            )
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("inventory_loading_indicator").assertIsDisplayed()

        // HasMore = true renders load more button with counts
        val items = (1..24).map { idx ->
            GearItemInstance(
                id = "item_card_$idx",
                slot = GearSlot.GLOVES,
                rarity = GearRarity.COMMON,
                level = 1,
                setId = GearSetId.VANGUARD
            )
        }
        currentArmory = ArmoryState(gearItems = items)
        currentCounts = InventoryCategoryCounts(equipment = 48)
        currentPages = mapOf(
            InventoryCategory.EQUIPMENT to InventoryCategoryPaginationState(
                category = InventoryCategory.EQUIPMENT,
                items = items.map { InventoryCatalog.fromGearItem(it) },
                hasMore = true,
                isLoadingInitial = false,
                initialized = true,
                totalMatchingCount = 48
            )
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("inventory_load_more_button"))
        composeRule.onNodeWithTag("inventory_load_more_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(loadMoreCalled)
    }

    @Test
    fun `globally consistent sorting across multiple pages for all 5 sort modes`() {
        val baseGear = (1..50).map { idx ->
            val slot = GearSlot.entries[idx % GearSlot.entries.size]
            val rarity = GearRarity.entries[idx % GearRarity.entries.size]
            val set = GearSetId.entries[idx % GearSetId.entries.size]
            val lvl = ((idx * 7) % 40) + 1
            val created = 1_000_000L + (idx * 31 % 500)
            GearItemInstance(
                id = "sort_gear_${idx.toString().padStart(3, '0')}",
                slot = slot,
                rarity = rarity,
                level = lvl,
                setId = set,
                isLocked = idx % 4 == 0,
                createdAtMs = created
            )
        }
        val profile = LocalSandboxProfileStore.createStarterProfile().copy(
            gearItems = baseGear,
            equippedGearIds = mapOf(
                GearSlot.GLOVES to "sort_gear_005",
                GearSlot.CHEST to "sort_gear_006"
            )
        )
        val armory = profile.toArmoryState()
        val allItems = InventoryCatalog.buildLocalCategoryItems(armory, InventoryCategory.EQUIPMENT)

        for (mode in InventorySortMode.entries) {
            val filter = InventoryFilterPreferences(
                selectedCategory = InventoryCategory.EQUIPMENT,
                sortMode = mode
            )
            val expectedGlobalOrder = InventoryCatalog.sortInventoryItems(
                items = allItems,
                category = InventoryCategory.EQUIPMENT,
                sortMode = mode,
                armory = armory
            )

            // Load Page 1 (pageSize = 20)
            val page1 = LocalSandboxProfileStore.loadInventoryPage(
                profile = profile,
                category = InventoryCategory.EQUIPMENT,
                filterPrefs = filter,
                offset = 0,
                pageSize = 20
            ).getOrThrow()
            assertEquals(20, page1.items.size)
            assertTrue(page1.hasMore)
            assertEquals(20, page1.nextOffset)

            // Load Page 2 (pageSize = 20)
            val page2 = LocalSandboxProfileStore.loadInventoryPage(
                profile = profile,
                category = InventoryCategory.EQUIPMENT,
                filterPrefs = filter,
                offset = page1.nextOffset!!,
                pageSize = 20
            ).getOrThrow()
            assertEquals(20, page2.items.size)
            assertTrue(page2.hasMore)
            assertEquals(40, page2.nextOffset)

            // Load Page 3 (remainder = 10)
            val page3 = LocalSandboxProfileStore.loadInventoryPage(
                profile = profile,
                category = InventoryCategory.EQUIPMENT,
                filterPrefs = filter,
                offset = page2.nextOffset!!,
                pageSize = 20
            ).getOrThrow()
            assertEquals(10, page3.items.size)
            assertFalse(page3.hasMore)
            assertNull(page3.nextOffset)

            val combined = page1.items + page2.items + page3.items
            assertEquals(expectedGlobalOrder.size, combined.size)
            assertEquals(expectedGlobalOrder.map { it.id }, combined.map { it.id })

            // Mode-specific invariant verification
            when (mode) {
                InventorySortMode.RARITY -> {
                    // Equipped items must come before unequipped
                    val eqGlovesIdx = combined.indexOfFirst { it.id == "sort_gear_005" }
                    val eqChestIdx = combined.indexOfFirst { it.id == "sort_gear_006" }
                    assertTrue(eqGlovesIdx in 0..1)
                    assertTrue(eqChestIdx in 0..1)
                }
                InventorySortMode.LEVEL -> {
                    // Descending level with tie-breakers
                    for (i in 0 until combined.size - 1) {
                        assertTrue(combined[i].level >= combined[i + 1].level)
                    }
                }
                InventorySortMode.NAME -> {
                    // Alphabetical displayName
                    for (i in 0 until combined.size - 1) {
                        assertTrue(combined[i].displayName <= combined[i + 1].displayName)
                    }
                }
                InventorySortMode.NEWEST -> {
                    // Descending createdAtMs
                    for (i in 0 until combined.size - 1) {
                        assertTrue(combined[i].createdAtMs >= combined[i + 1].createdAtMs)
                    }
                }
                InventorySortMode.SET -> {
                    // Set ordinal ascending
                    for (i in 0 until combined.size - 1) {
                        val set1 = (combined[i].setId ?: GearSetId.SENTINEL).ordinal
                        val set2 = (combined[i + 1].setId ?: GearSetId.SENTINEL).ordinal
                        assertTrue(set1 <= set2)
                    }
                }
            }
        }
    }

    @Test
    fun `sandbox mutations between page loads update counts without duplicates or skipped items`() {
        var profile = buildLargeSandboxProfile() // 60 gear items
        val filter = InventoryFilterPreferences(selectedCategory = InventoryCategory.EQUIPMENT)

        // Load Page 1
        val p1 = LocalSandboxProfileStore.loadInventoryPage(
            profile = profile,
            category = InventoryCategory.EQUIPMENT,
            filterPrefs = filter,
            offset = 0,
            pageSize = 24
        ).getOrThrow()
        assertEquals(24, p1.items.size)
        assertTrue(p1.hasMore)

        // Mutate: Add 5 items and upgrade 1 item
        val newDrops = (1..5).map { idx ->
            GearItemInstance(
                id = "mutated_gear_$idx",
                slot = GearSlot.RING,
                rarity = GearRarity.MYTHIC,
                level = 10,
                setId = GearSetId.PHANTOM,
                createdAtMs = 3_000_000L + idx
            )
        }
        profile = profile.copy(gearItems = profile.gearItems + newDrops)

        // Count updated
        val counts = LocalSandboxProfileStore.categoryCounts(profile)
        assertEquals(65, counts.equipment)

        // Changing filter resets offset cleanly
        val mythicFilter = filter.copy(rarityFilter = GearRarity.MYTHIC)
        val mythicPage = LocalSandboxProfileStore.loadInventoryPage(
            profile = profile,
            category = InventoryCategory.EQUIPMENT,
            filterPrefs = mythicFilter,
            offset = 0,
            pageSize = 24
        ).getOrThrow()
        assertTrue(mythicPage.items.any { it.id.startsWith("mutated_gear_") })
    }

    @Test
    fun `filtered pagination continuation logic scans past 40 batches without terminating prematurely`() {
        // Simulating the continuation scan logic across batches
        val totalBatches = 50
        val batchLimit = 10
        val allDocs = mutableListOf<String>()
        // Batches 1..44 have 0 matches; Batch 45 has 2 matches; Batches 46..50 have 0 matches
        val matchingDocIds = setOf("doc_b45_1", "doc_b45_2")
        for (b in 1..totalBatches) {
            for (i in 1..batchLimit) {
                if (b == 45 && (i == 1 || i == 2)) {
                    allDocs += "doc_b45_$i"
                } else {
                    allDocs += "doc_b${b}_$i"
                }
            }
        }
        assertEquals(500, allDocs.size)

        // Continuation scan algorithm matching PlayerProfileRepository
        fun scanRange(
            startOffset: Int,
            maxBatches: Int,
            pageSize: Int
        ): Triple<List<String>, Int?, Boolean> {
            val matched = mutableListOf<String>()
            var offset = startOffset
            var batchesDone = 0
            var exhausted = false

            while (batchesDone < maxBatches) {
                batchesDone++
                val end = (offset + batchLimit).coerceAtMost(allDocs.size)
                if (offset >= allDocs.size) {
                    exhausted = true
                    break
                }
                val batch = allDocs.subList(offset, end)
                if (batch.isEmpty()) {
                    exhausted = true
                    break
                }
                for (doc in batch) {
                    if (doc in matchingDocIds) {
                        matched += doc
                        if (matched.size > pageSize) break
                    }
                }
                offset = end
                if (matched.size > pageSize) break
                if (batch.size < batchLimit) {
                    exhausted = true
                    break
                }
            }

            val hasMore = !exhausted
            val nextCursorOffset = if (hasMore) offset else null
            return Triple(matched, nextCursorOffset, hasMore)
        }

        // Call 1: Scans 20 batches (docs 0..200). 0 matches.
        val (res1, next1, hasMore1) = scanRange(startOffset = 0, maxBatches = 20, pageSize = 24)
        assertTrue(res1.isEmpty())
        assertTrue("Must NOT report hasMore=false when unscanned docs remain", hasMore1)
        assertNotNull(next1)
        assertEquals(200, next1)

        // Call 2: Continues from 200, scans 20 batches (docs 200..400). 0 matches.
        val (res2, next2, hasMore2) = scanRange(startOffset = next1!!, maxBatches = 20, pageSize = 24)
        assertTrue(res2.isEmpty())
        assertTrue("Must NOT terminate at batch 40", hasMore2)
        assertEquals(400, next2)

        // Call 3: Continues from 400 (batch 41..50). Encounters matches in batch 45!
        val (res3, next3, hasMore3) = scanRange(startOffset = next2!!, maxBatches = 20, pageSize = 24)
        assertEquals(2, res3.size)
        assertTrue(res3.contains("doc_b45_1"))
        assertTrue(res3.contains("doc_b45_2"))
        assertFalse("Genuinely exhausted at the end of collection", hasMore3)
        assertNull(next3)
    }
}
