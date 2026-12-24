package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.game.*
import com.example.ui.EquipmentOverlay
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun buildSampleArmory(): ArmoryState {
    val items = listOf(
        GearItemInstance(id = "g_eq_glv", slot = GearSlot.GLOVES, rarity = GearRarity.EPIC, level = 8, setId = GearSetId.VANGUARD),
        GearItemInstance(id = "g_eq_cht", slot = GearSlot.CHEST, rarity = GearRarity.RARE, level = 6, setId = GearSetId.VANGUARD),
        GearItemInstance(id = "g_eq_pnt", slot = GearSlot.PANTS, rarity = GearRarity.UNCOMMON, level = 4, setId = GearSetId.AEGIS),
        GearItemInstance(id = "g_eq_bts", slot = GearSlot.BOOTS, rarity = GearRarity.COMMON, level = 3, setId = GearSetId.PHANTOM),
        GearItemInstance(id = "g_eq_rng", slot = GearSlot.RING, rarity = GearRarity.MYTHIC, level = 12, setId = GearSetId.SENTINEL),
        GearItemInstance(id = "g_alt_glv_1", slot = GearSlot.GLOVES, rarity = GearRarity.COMMON, level = 2, setId = GearSetId.VANGUARD),
        GearItemInstance(id = "g_alt_glv_2", slot = GearSlot.GLOVES, rarity = GearRarity.COMMON, level = 1, setId = GearSetId.VANGUARD),
        GearItemInstance(id = "g_alt_glv_3", slot = GearSlot.GLOVES, rarity = GearRarity.COMMON, level = 1, setId = GearSetId.AEGIS),
        GearItemInstance(id = "g_lgd_cht", slot = GearSlot.CHEST, rarity = GearRarity.LEGENDARY, level = 10, setId = GearSetId.AEGIS)
    )
    return ArmoryState(
        credits = 2500,
        gems = 150,
        totalLifetimeXp = ProgressionSystem.totalXpForLevel(20) + 450L,
        unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.AK47.name),
        equippedWeapon = WeaponType.PISTOL,
        weaponLevels = mapOf(WeaponType.PISTOL.name to 2, WeaponType.AK47.name to 1),
        armorLevels = mapOf(ArmorUpgradeKind.KEVLAR_CARRIER.name to 2),
        permanentBoostLevels = mapOf(HealthBoostKind.COMBAT_VITALITY.name to 1),
        reserveMedPacks = 2,
        gearItems = items,
        equippedGearIds = mapOf(
            GearSlot.GLOVES to "g_eq_glv",
            GearSlot.CHEST to "g_eq_cht",
            GearSlot.PANTS to "g_eq_pnt",
            GearSlot.BOOTS to "g_eq_bts",
            GearSlot.RING to "g_eq_rng"
        )
    )
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class EquipmentUiRedesignLandscapeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `landscape renders 5 primary tabs, Diablo IV character paper doll, defense systems under GEAR, weapons compare, vault search and filters, sets, and forge`() {
        var equippedItemId: String? = null
        var unequippedSlot: GearSlot? = null
        var upgradedItemId: String? = null
        var combinedPicked: Triple<GearSlot, GearRarity, List<String>>? = null
        var equippedWeapon: WeaponType? = null
        var upgradedWeapon: WeaponType? = null
        var upgradedArmor: ArmorUpgradeKind? = null
        var boughtBoost: HealthBoostKind? = null
        var backClicked = false
        var storeClicked = false

        val armory = buildSampleArmory()

        composeRule.setContent {
            RhdTheme {
                EquipmentOverlay(
                    armory = armory,
                    inMissionPause = false,
                    onEquipWeapon = { equippedWeapon = it },
                    onEquipGear = { slot, rarity -> if (rarity == null) unequippedSlot = slot },
                    onEquipGearItem = { equippedItemId = it },
                    onUpgradeGearItem = { upgradedItemId = it },
                    onCombineGear = { _, _ -> },
                    onCombineGearInstances = { s, r, ids -> combinedPicked = Triple(s, r, ids) },
                    onOpenStore = { storeClicked = true },
                    onBack = { backClicked = true },
                    onUpgradeWeapon = { upgradedWeapon = it },
                    onUpgradeArmor = { upgradedArmor = it },
                    onBuyHealthBoost = { boughtBoost = it }
                )
            }
        }
        composeRule.waitForIdle()

        // Exactly 5 primary tabs: GEAR, WEAPONS, VAULT, SETS, FORGE (DEFENSE removed as primary tab)
        listOf("gear", "weapons", "vault", "sets", "forge").forEach { tab ->
            composeRule.onNodeWithTag("equipment_tab_$tab").assertExists()
        }
        assertEquals(0, composeRule.onAllNodesWithTag("equipment_tab_defense").fetchSemanticsNodes().size)

        // Side telemetry rail visible on wide landscape
        composeRule.onNodeWithTag("loadout_telemetry_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("equipment_progression_strip").assertIsDisplayed()

        // Character-centered paper doll + 5 canonical equipment slots + docked weapon slot visible
        composeRule.onNodeWithTag("equipment_character_centerpiece").assertIsDisplayed()
        composeRule.onNodeWithTag("equipped_weapon_slot").assertIsDisplayed()
        GearSlot.entries.forEach { slot ->
            composeRule.onNodeWithTag("equipped_slot_${slot.name.lowercase()}").assertExists()
        }

        // Former DEFENSE systems live cleanly in secondary section inside GEAR
        composeRule.onNodeWithTag("equipment_gear_scroll")
            .performScrollToNode(hasTestTag("gear_defense_systems_section"))
        composeRule.onNodeWithTag("gear_defense_systems_section").assertIsDisplayed()
        composeRule.onNodeWithTag("equipment_gear_scroll")
            .performScrollToNode(hasTestTag("equipment_armor_kevlar_carrier"))
        composeRule.onNodeWithTag("equipment_armor_upgrade_kevlar_carrier").performClick()
        assertEquals(ArmorUpgradeKind.KEVLAR_CARRIER, upgradedArmor)

        composeRule.onNodeWithTag("equipment_gear_scroll")
            .performScrollToNode(hasTestTag("equipment_boost_combat_vitality"))
        composeRule.onNodeWithTag("equipment_boost_action_combat_vitality").performClick()
        assertEquals(HealthBoostKind.COMBAT_VITALITY, boughtBoost)

        // Tap equipped slot on paper doll -> inspect -> Unequip
        composeRule.onNodeWithTag("equipment_gear_scroll")
            .performScrollToNode(hasTestTag("equipped_gear_set_panel"))
        composeRule.onNodeWithTag("equipped_slot_gloves").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gear_detail_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("unequip_slot_gloves").performClick()
        assertEquals(GearSlot.GLOVES, unequippedSlot)

        // Tap equipped chest -> Swap slot picker -> equip legendary chest
        composeRule.onNodeWithTag("equipped_slot_chest").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("swap_slot_chest").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gear_slot_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("slot_picker_equip_g_lgd_cht").performClick()
        assertEquals("g_lgd_cht", equippedItemId)

        // Tap equipped chest -> Upgrade dialog -> confirm
        composeRule.onNodeWithTag("equipped_slot_chest").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("upgrade_gear_g_eq_cht").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gear_upgrade_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("gear_upgrade_confirm").performClick()
        assertEquals("g_eq_cht", upgradedItemId)

        // WEAPONS tab -> hero showcase, equip AK47, upgrade & inspect comparison modal
        composeRule.onNodeWithTag("equipment_tab_weapons").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weapons_hero_showcase").assertIsDisplayed()
        composeRule.onNodeWithTag("equipment_weapons_list")
            .performScrollToNode(hasTestTag("equipment_weapon_ak47"))
        composeRule.onNodeWithTag("equipment_equip_ak47").performClick()
        assertEquals(WeaponType.AK47, equippedWeapon)
        composeRule.onNodeWithTag("equipment_upgrade_weapon_ak47").performClick()
        assertEquals(WeaponType.AK47, upgradedWeapon)
        composeRule.onNodeWithTag("equipment_weapon_ak47").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weapon_inspect_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("weapon_inspect_close").performClick()
        composeRule.waitForIdle()

        // VAULT tab -> search + collapsible filters + rarity filtering
        composeRule.onNodeWithTag("equipment_tab_vault").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_search_input").performTextInput("Sentinel")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("equipment_gear_item_g_eq_rng"))
        composeRule.onNodeWithTag("equipment_gear_item_g_eq_rng").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_search_clear").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("gear_filter_toggle_button"))
        composeRule.onNodeWithTag("gear_filter_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("gear_filter_drawer"))
        composeRule.onNodeWithTag("gear_filter_drawer").assertIsDisplayed()
        GearRarity.entries.forEach { rarity ->
            composeRule.onNodeWithTag("gear_rarity_filter_${rarity.name.lowercase()}").assertExists()
        }
        composeRule.onNodeWithTag("gear_rarity_filter_mythic").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("equipment_gear_item_g_eq_rng"))
        assertEquals(0, composeRule.onAllNodesWithTag("equipment_gear_item_g_eq_glv").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("equipment_inventory_list")
            .performScrollToNode(hasTestTag("gear_filter_clear_button"))
        composeRule.onNodeWithTag("gear_filter_clear_button").performClick()
        composeRule.waitForIdle()

        // SETS tab -> all 4 equipment sets visible & expandable
        composeRule.onNodeWithTag("equipment_tab_sets").performClick()
        composeRule.waitForIdle()
        GearSetId.entries.forEach { setId ->
            composeRule.onNodeWithTag("set_card_${setId.name.lowercase()}").assertExists()
        }
        composeRule.onNodeWithTag("set_expand_vanguard").performClick()
        composeRule.waitForIdle()

        // FORGE tab -> Combine 3->1 visual dialog + gear upgrades section
        composeRule.onNodeWithTag("equipment_tab_forge").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forge_combine_gloves_common").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gear_combine_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("gear_combine_confirm").performClick()
        assertEquals(GearSlot.GLOVES, combinedPicked?.first)
        assertEquals(GearRarity.COMMON, combinedPicked?.second)
        assertEquals(3, combinedPicked?.third?.size)

        // Header Back & Shop actions
        composeRule.onNodeWithTag("equipment_to_store_button").performClick()
        assertTrue(storeClicked)
        composeRule.onNodeWithTag("equipment_back_button").performClick()
        assertTrue(backClicked)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-port")
class EquipmentUiRedesignPortraitTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `portrait hides side rail, renders paper doll with 5 slots and compact stats, and exposes full stats modal`() {
        val armory = buildSampleArmory()

        composeRule.setContent {
            RhdTheme {
                EquipmentOverlay(
                    armory = armory,
                    inMissionPause = false,
                    onEquipWeapon = {},
                    onEquipGear = { _, _ -> },
                    onCombineGear = { _, _ -> },
                    onOpenStore = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Side rail collapsed on compact portrait
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("loadout_telemetry_panel").fetchSemanticsNodes().size
        )

        // Central operator paper doll + 5 slots + weapon slot + compact stats strip visible cleanly
        composeRule.onNodeWithTag("equipment_character_centerpiece").assertIsDisplayed()
        composeRule.onNodeWithTag("equipped_weapon_slot").assertIsDisplayed()
        composeRule.onNodeWithTag("gear_compact_stats_strip").assertIsDisplayed()
        GearSlot.entries.forEach { slot ->
            composeRule.onNodeWithTag("equipped_slot_${slot.name.lowercase()}").assertIsDisplayed()
        }

        // Stats button opens Live Loadout dialog and closes cleanly
        composeRule.onNodeWithTag("equipment_stats_toggle_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("loadout_telemetry_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("equipment_stats_close_button").performClick()
        composeRule.waitForIdle()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("loadout_telemetry_panel").fetchSemanticsNodes().size
        )
    }
}
