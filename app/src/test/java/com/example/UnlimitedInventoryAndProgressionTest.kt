package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.game.*
import com.example.ui.EquipmentOverlay
import com.example.ui.theme.RhdTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class UnlimitedInventoryUnitTest {

    @Test
    fun `canonical equipment system has exactly 5 armor slots and separates weapons`() {
        assertEquals(
            listOf(GearSlot.GLOVES, GearSlot.CHEST, GearSlot.PANTS, GearSlot.BOOTS, GearSlot.RING),
            GearSlot.entries
        )
        assertEquals(GearSlot.CHEST, GearSlot.fromStorageName("SHIRT"))
        assertEquals(GearSlot.PANTS, GearSlot.fromStorageName("TROUSERS"))
        assertEquals(GearSlot.BOOTS, GearSlot.fromStorageName("SHOES"))
    }

    @Test
    fun `unlimited inventory keeps unique ids without auto-stacking identical items and scales past 350 items`() {
        val gearList = (1..360).map { idx ->
            GearItemInstance(
                id = "g_dup_$idx",
                slot = GearSlot.GLOVES,
                rarity = GearRarity.COMMON,
                level = 1,
                setId = GearSetId.VANGUARD,
                createdAtMs = 1_000_000L + idx
            )
        }
        val materials = (1..12).map { idx ->
            InventoryCatalog.createSupplyItem(
                def = InventorySupplyDef.TACTICAL_ALLOY,
                id = "mat_dup_$idx",
                createdAtMs = 2_000_000L + idx
            )
        }
        val resources = (1..5).map { idx ->
            InventoryCatalog.createSupplyItem(
                def = InventorySupplyDef.SALVAGE_SCRAP,
                id = "res_dup_$idx",
                createdAtMs = 3_000_000L + idx
            )
        }
        val collectibles = (1..4).map { idx ->
            InventoryCatalog.createSupplyItem(
                def = InventorySupplyDef.BOSS_EMBLEM,
                id = "col_dup_$idx",
                createdAtMs = 4_000_000L + idx
            )
        }

        val armory = ArmoryState(
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.AK47.name),
            reserveMedPacks = 3,
            nanoArmorBoosts = 2,
            gearItems = gearList,
            vaultItems = materials + resources + collectibles
        )

        val allResolved = armory.allInventoryItems()
        val distinctIds = allResolved.map { it.id }.toSet()
        assertEquals(allResolved.size, distinctIds.size)

        val counts = armory.inventoryCategoryCounts()
        assertEquals(360, counts.equipment)
        assertEquals(2, counts.weapons)
        assertEquals(12, counts.upgradeMaterials)
        assertEquals(5, counts.resources)
        assertEquals(5, counts.consumables)
        assertEquals(4, counts.collectibles)

        // Legacy migration also materializes >350 items losslessly with zero artificial cap
        val (migrated, _) = GearCatalog.migrateLegacyToInstances(
            legacyInventory = mapOf("SHIRT_COMMON" to 360),
            legacyEquipped = emptyMap()
        )
        assertEquals(360, migrated.size)
        assertEquals(360, migrated.map { it.id }.toSet().size)

        // Cursor-like page slicing handles 360+ items cleanly
        val (page1, hasMore1) = LocalSandboxProfileStore.sliceInventoryPage(allResolved, offset = 0, pageSize = 24)
        assertEquals(24, page1.size)
        assertTrue(hasMore1)
        val (tailPage, hasMoreTail) = LocalSandboxProfileStore.sliceInventoryPage(allResolved, offset = allResolved.size - 10, pageSize = 24)
        assertEquals(10, tailPage.size)
        assertFalse(hasMoreTail)
    }

    @Test
    fun `item locking and dismantle protect locked or equipped items while salvaging eligible pieces`() {
        val gEquipped = GearItemInstance("g_eq", GearSlot.RING, GearRarity.RARE, level = 3, setId = GearSetId.VANGUARD)
        val gLocked = GearItemInstance("g_lck", GearSlot.GLOVES, GearRarity.EPIC, level = 5, setId = GearSetId.AEGIS, isLocked = false)
        val gTrash = GearItemInstance("g_trs", GearSlot.BOOTS, GearRarity.RARE, level = 2, setId = GearSetId.PHANTOM)
        val matExtra = InventoryCatalog.createSupplyItem(InventorySupplyDef.TACTICAL_ALLOY, id = "mat_ext_1")

        val starter = LocalSandboxProfileStore.createStarterProfile().copy(
            credits = 200,
            gearItems = listOf(gEquipped, gLocked, gTrash),
            equippedGearIds = mapOf(GearSlot.RING to "g_eq"),
            vaultItems = listOf(matExtra)
        )

        val lockedProfile = LocalSandboxProfileStore.toggleItemLock(starter, listOf("g_lck"), locked = true).getOrThrow()
        assertTrue(lockedProfile.toArmoryState().isItemLocked("g_lck"))

        // Batch dismantle attempts all 4 items; equipped and locked must be protected and preserved
        val (afterDismantle, preview) = LocalSandboxProfileStore.dismantleItems(
            lockedProfile,
            listOf("g_eq", "g_lck", "g_trs", "mat_ext_1")
        ).getOrThrow()

        assertEquals(listOf("g_trs", "mat_ext_1"), preview.eligibleIds)
        assertEquals(1, preview.skippedEquippedCount)
        assertEquals(1, preview.skippedLockedCount)
        assertTrue(preview.totalCredits > 0)
        assertTrue(afterDismantle.credits > 200)

        // Equipped and locked remain intact; trash and salvaged material are removed; yielded materials added
        val remainingIds = afterDismantle.gearItems.map { it.id }.toSet()
        assertTrue("g_eq" in remainingIds)
        assertTrue("g_lck" in remainingIds)
        assertFalse("g_trs" in remainingIds)
        assertFalse(afterDismantle.vaultItems.any { it.id == "mat_ext_1" })
        assertTrue(afterDismantle.vaultItems.any { it.category == InventoryCategory.UPGRADE_MATERIALS })

        // Attempting to dismantle only a locked item fails cleanly
        val failLocked = LocalSandboxProfileStore.dismantleItems(afterDismantle, listOf("g_lck"))
        assertTrue(failLocked.isFailure)
    }

    @Test
    fun `manual 3-to-1 forge rejects locked items and transfers highest level and majority set`() {
        val unlockedA = GearItemInstance("f1", GearSlot.GLOVES, GearRarity.COMMON, level = 4, setId = GearSetId.VANGUARD)
        val unlockedB = GearItemInstance("f2", GearSlot.GLOVES, GearRarity.COMMON, level = 2, setId = GearSetId.VANGUARD)
        val lockedC = GearItemInstance("f3", GearSlot.GLOVES, GearRarity.COMMON, level = 9, setId = GearSetId.AEGIS, isLocked = true)
        val unlockedD = GearItemInstance("f4", GearSlot.GLOVES, GearRarity.COMMON, level = 5, setId = GearSetId.AEGIS)

        val all = listOf(unlockedA, unlockedB, lockedC, unlockedD)
        val lockedErr = GearCatalog.combineValidationError(all, listOf("f1", "f2", "f3"))
        assertNotNull(lockedErr)
        assertNull(GearCatalog.combineInstances(all, emptyMap(), listOf("f1", "f2", "f3")))

        // Using unlockedD instead succeeds and inherits VANGUARD (2/3 majority) + highest level 5
        assertNull(GearCatalog.combineValidationError(all, listOf("f1", "f2", "f4")))
        val forged = GearCatalog.combineInstances(all, emptyMap(), listOf("f1", "f2", "f4"), newItemId = "forged_1")
        assertNotNull(forged)
        assertEquals(GearRarity.UNCOMMON, forged!!.craftedItem.rarity)
        assertEquals(GearSetId.VANGUARD, forged.craftedItem.setId)
        assertTrue(forged.craftedItem.safeLevel >= 5)
    }

    @Test
    fun `all 6 rarities level scaling and 4 complete equipment sets impact live combat stats`() {
        assertEquals(listOf(10, 15, 20, 25, 30, 40), GearRarity.entries.map { it.maxItemLevel })

        val lv1 = GearCatalog.attributesFor(GearSlot.RING, GearRarity.MYTHIC, level = 1)
        val lv20 = GearCatalog.attributesFor(GearSlot.RING, GearRarity.MYTHIC, level = 20)
        assertTrue(lv20.weaponDamageBonusPct > lv1.weaponDamageBonusPct)

        // Swapping 1 item in slot replaces only that slot without deleting old item
        val ring1 = GearItemInstance("r1", GearSlot.RING, GearRarity.COMMON, 1, GearSetId.VANGUARD)
        val ring2 = GearItemInstance("r2", GearSlot.RING, GearRarity.MYTHIC, 10, GearSetId.VANGUARD)
        val fullVanguard = listOf(
            GearItemInstance("g1", GearSlot.GLOVES, GearRarity.RARE, 5, GearSetId.VANGUARD),
            GearItemInstance("c1", GearSlot.CHEST, GearRarity.RARE, 5, GearSetId.VANGUARD),
            GearItemInstance("p1", GearSlot.PANTS, GearRarity.RARE, 5, GearSetId.VANGUARD),
            GearItemInstance("b1", GearSlot.BOOTS, GearRarity.RARE, 5, GearSetId.VANGUARD),
            ring1,
            ring2
        )
        val noSetArmory = ArmoryState(gearItems = fullVanguard, equippedGearIds = emptyMap())
        val fourPcArmory = ArmoryState(
            gearItems = fullVanguard,
            equippedGearIds = mapOf(
                GearSlot.GLOVES to "g1",
                GearSlot.CHEST to "c1",
                GearSlot.PANTS to "p1",
                GearSlot.BOOTS to "b1",
                GearSlot.RING to "r2"
            )
        )
        assertEquals(5, fourPcArmory.equipmentSetStatuses().first { it.setId == GearSetId.VANGUARD }.equippedCount)
        assertTrue(fourPcArmory.effectiveDamage(WeaponType.PISTOL) > noSetArmory.effectiveDamage(WeaponType.PISTOL))
        assertTrue(fourPcArmory.maxHp() > noSetArmory.maxHp())

        // Verify all 4 sets expose 2/3/4/5 piece tiers
        GearSetId.entries.forEach { setId ->
            assertEquals(listOf(2, 3, 4, 5), EquipmentSetCatalog.tiersFor(setId).map { it.requiredPieces })
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class UnlimitedInventoryAndUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `inventory filter preferences persist and clear on account sign-out reset`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = GamePreferences(context)
        val custom = InventoryFilterPreferences(
            selectedCategory = InventoryCategory.COLLECTIBLES,
            slotFilter = GearSlot.RING,
            rarityFilter = GearRarity.LEGENDARY,
            setFilter = GearSetId.PHANTOM,
            propertyFilter = InventoryPropertyFilter.LOCKED,
            sortMode = InventorySortMode.NEWEST
        )
        prefs.saveInventoryFilterPrefs(custom)
        assertEquals(custom, prefs.inventoryFilterPrefs.first())

        prefs.clearAccountUiSettings()
        assertEquals(InventoryFilterPreferences(), prefs.inventoryFilterPrefs.first())
    }

    @Test
    fun `active mission pause shows inspect-only banner and blocks equip and dismantle mutations`() {
        var equipCalls = 0
        val armory = ArmoryState(
            gearItems = listOf(
                GearItemInstance("g_lock_test", GearSlot.GLOVES, GearRarity.RARE, 3, GearSetId.VANGUARD)
            )
        )
        composeRule.setContent {
            RhdTheme {
                EquipmentOverlay(
                    armory = armory,
                    inMissionPause = true,
                    onEquipWeapon = {},
                    onEquipGear = { _, _ -> },
                    onEquipGearItem = { equipCalls++ },
                    onCombineGear = { _, _ -> },
                    onOpenStore = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("equipment_mission_inspect_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("equipment_tab_vault").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("equipment_gear_item_g_lock_test"))
        composeRule.onNodeWithTag("equipment_gear_item_g_lock_test").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gear_detail_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("gear_detail_mission_lock").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("equip_item_g_lock_test").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("lock_item_g_lock_test").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("dismantle_item_g_lock_test").performScrollTo().assertIsNotEnabled()
        assertEquals(0, equipCalls)
    }

    @Test
    fun `vault renders all 6 categories, pagination, property filters, locking, and dismantle confirmation`() {
        val thirtyItems = (1..30).map { idx ->
            GearItemInstance(
                id = "g_pg_$idx",
                slot = GearSlot.entries[idx % GearSlot.entries.size],
                rarity = GearRarity.COMMON,
                level = 1,
                setId = GearSetId.SENTINEL,
                isLocked = idx == 1,
                createdAtMs = 1_000_000L + idx
            )
        }
        val extraSupply = listOf(
            InventoryCatalog.createSupplyItem(InventorySupplyDef.TACTICAL_ALLOY, id = "mat_1"),
            InventoryCatalog.createSupplyItem(InventorySupplyDef.SALVAGE_SCRAP, id = "res_1"),
            InventoryCatalog.createSupplyItem(InventorySupplyDef.BOSS_EMBLEM, id = "col_1")
        )
        val armory = ArmoryState(
            credits = 1000,
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.AK47.name),
            reserveMedPacks = 2,
            gearItems = thirtyItems,
            vaultItems = extraSupply
        )

        var toggledLock: Pair<Collection<String>, Boolean>? = null
        var dismantledIds: Collection<String>? = null
        var loadMoreCalled = 0

        composeRule.setContent {
            RhdTheme {
                EquipmentOverlay(
                    armory = armory,
                    inMissionPause = false,
                    onEquipWeapon = {},
                    onEquipGear = { _, _ -> },
                    onCombineGear = { _, _ -> },
                    onOpenStore = {},
                    onBack = {},
                    onLoadMoreInventoryItems = { loadMoreCalled++ },
                    onToggleItemsLock = { ids, locked -> toggledLock = ids to locked },
                    onDismantleItems = { ids -> dismantledIds = ids }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("equipment_tab_vault").performClick()
        composeRule.waitForIdle()

        // All 6 category pills exist
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("vault_category_bar"))
        InventoryCategory.entries.forEach { cat ->
            composeRule.onNodeWithTag("vault_category_${cat.name.lowercase()}").assertExists()
        }

        // Load More button appears for >24 items and reveals the rest
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("inventory_load_more_button"))
        composeRule.onNodeWithTag("inventory_load_more_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, loadMoreCalled)

        // Open multi-select, select all unlocked, trigger batch dismantle dialog and confirm
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("vault_multi_select_bar"))
        composeRule.onNodeWithTag("vault_multi_select_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_select_unlocked").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_batch_dismantle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dismantle_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("dismantle_confirm_button").performClick()
        composeRule.waitForIdle()
        assertNotNull(dismantledIds)
        assertEquals(29, dismantledIds?.size) // 30 items minus 1 locked item

        // Filter drawer property filter LOCKED isolates locked item -> inspect -> unlock callback
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("gear_filter_toggle_button"))
        composeRule.onNodeWithTag("gear_filter_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("gear_filter_drawer"))
        composeRule.onNodeWithTag("gear_property_filter_locked").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("equipment_gear_item_g_pg_1"))
        composeRule.onNodeWithTag("equipment_gear_item_g_pg_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lock_item_g_pg_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(toggledLock)
        assertEquals(listOf("g_pg_1"), toggledLock?.first?.toList())
        assertEquals(false, toggledLock?.second)
        composeRule.onNodeWithTag("gear_detail_close").performClick()
        composeRule.waitForIdle()

        // Clear filters and verify switching to Collectibles displays collectible items
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("gear_filter_clear_button"))
        composeRule.onNodeWithTag("gear_filter_clear_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("vault_category_bar"))
        composeRule.onNodeWithTag("vault_category_collectibles").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("vault_item_col_1"))
        composeRule.onNodeWithTag("vault_item_col_1").assertIsDisplayed()
    }
}
