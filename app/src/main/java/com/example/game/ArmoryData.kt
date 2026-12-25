package com.example.game

import androidx.compose.runtime.Immutable

enum class ArmoryCategory(val label: String) {
    ALL("ALL"),
    WEAPONS("WEAPONS"),
    GEAR("GEAR"),
    ARMOR("ARMOR"),
    HEALTH_BOOSTS("BOOSTS")
}

enum class ArmorUpgradeKind(
    val title: String,
    val subtitle: String,
    val maxLevel: Int,
    val costs: IntArray
) {
    KEVLAR_CARRIER(
        title = "KEVLAR PLATES",
        subtitle = "+18 Max Armor capacity per tier",
        maxLevel = 5,
        costs = intArrayOf(90, 160, 260, 400, 580)
    ),
    REACTIVE_PLATING(
        title = "REACTIVE ARMOR",
        subtitle = "-6% incoming damage per tier",
        maxLevel = 5,
        costs = intArrayOf(110, 190, 300, 460, 680)
    ),
    SHIELD_CAPACITOR(
        title = "SHIELD CAPACITOR",
        subtitle = "Auto-recharges armor out of combat",
        maxLevel = 5,
        costs = intArrayOf(120, 210, 340, 500, 720)
    );

    fun costForNext(currentLevel: Int): Int? =
        if (currentLevel in 0 until maxLevel) costs[currentLevel] else null
}

enum class HealthBoostKind(
    val title: String,
    val subtitle: String,
    val isPermanent: Boolean,
    val maxCount: Int,
    val baseCost: Int,
    val upgradeCosts: IntArray = intArrayOf()
) {
    COMBAT_VITALITY(
        title = "COMBAT VITALITY",
        subtitle = "+20 Max HP permanently per tier",
        isPermanent = true,
        maxCount = 5,
        baseCost = 90,
        upgradeCosts = intArrayOf(90, 160, 260, 400, 580)
    ),
    MED_STIM_REGEN(
        title = "MED-STIM INJECTOR",
        subtitle = "Passive HP regen + boosted medkits",
        isPermanent = true,
        maxCount = 5,
        baseCost = 115,
        upgradeCosts = intArrayOf(115, 200, 320, 480, 690)
    ),
    AUTO_MEDKIT(
        title = "RESERVE MED-PACK",
        subtitle = "Auto-heals +50 HP when under 30% HP",
        isPermanent = false,
        maxCount = 5,
        baseCost = 65
    ),
    NANO_SHIELD_PACK(
        title = "NANO ARMOR BOOST",
        subtitle = "+45 instant armor boost on deploy / now",
        isPermanent = false,
        maxCount = 5,
        baseCost = 75
    ),
    OVERCHARGE_CELL(
        title = "OVERCHARGE CELL",
        subtitle = "10s +35% DMG & +22% speed surge",
        isPermanent = false,
        maxCount = 5,
        baseCost = 95
    );

    fun costForNext(currentLevelOrCount: Int): Int? {
        if (currentLevelOrCount >= maxCount) return null
        return if (isPermanent) upgradeCosts[currentLevelOrCount.coerceAtLeast(0)] else baseCost
    }
}

@Immutable
data class ArmoryState(
    val credits: Int = ProgressionSystem.STARTING_CREDITS,
    val gems: Int = ProgressionSystem.STARTING_GEMS,
    val totalLifetimeXp: Long = 0L,
    val totalLevelsGained: Int = 0,
    val claimedChapterMilestones: Set<Int> = emptySet(),
    val unlockedWeapons: Set<String> = setOf(WeaponType.PISTOL.name),
    val equippedWeapon: WeaponType = WeaponType.PISTOL,
    val weaponLevels: Map<String, Int> = mapOf(WeaponType.PISTOL.name to 1),
    val armorLevels: Map<String, Int> = emptyMap(),
    val permanentBoostLevels: Map<String, Int> = emptyMap(),
    val reserveMedPacks: Int = 0,
    val nanoArmorBoosts: Int = 0,
    val overchargeCells: Int = 0,
    // Legacy stack summary kept synchronized for backward compatibility and very large counts
    val gearInventory: Map<String, Int> = emptyMap(),
    val equippedGear: Map<GearSlot, GearRarity> = emptyMap(),
    // v1.2.0 per-piece equipment records carrying independent level and Equipment Set ID
    val gearItems: List<GearItemInstance> = emptyList(),
    val equippedGearIds: Map<GearSlot, String> = emptyMap(),
    // v1.4.0 unlimited Vault entries across Materials, Resources, Collectibles, and item lock flags
    val vaultItems: List<InventoryItemInstance> = emptyList(),
    val vaultInventoryMigrated: Boolean = false,
    val lockedItemIds: Set<String> = emptySet()
) {
    val progressionState: ProgressionState
        get() = ProgressionSystem.stateFromLifetimeXp(totalLifetimeXp, totalLevelsGained)

    val playerLevel: Int
        get() = progressionState.level
    fun isWeaponUnlocked(weapon: WeaponType): Boolean =
        weapon.unlockCost == 0 || unlockedWeapons.contains(weapon.name)

    fun weaponLevel(weapon: WeaponType): Int =
        (weaponLevels[weapon.name] ?: 1).coerceIn(1, MAX_WEAPON_LEVEL)

    fun armorLevel(kind: ArmorUpgradeKind): Int =
        (armorLevels[kind.name] ?: 0).coerceIn(0, kind.maxLevel)

    fun boostLevel(kind: HealthBoostKind): Int =
        if (kind.isPermanent) {
            (permanentBoostLevels[kind.name] ?: 0).coerceIn(0, kind.maxCount)
        } else {
            boostCount(kind)
        }

    fun boostCount(kind: HealthBoostKind): Int = when (kind) {
        HealthBoostKind.AUTO_MEDKIT -> reserveMedPacks.coerceIn(0, kind.maxCount)
        HealthBoostKind.NANO_SHIELD_PACK -> nanoArmorBoosts.coerceIn(0, kind.maxCount)
        HealthBoostKind.OVERCHARGE_CELL -> overchargeCells.coerceIn(0, kind.maxCount)
        else -> 0
    }

    fun normalizedGearInventory(): Map<String, Int> {
        val normLegacy = GearCatalog.normalizeInventoryMap(gearInventory)
        if (gearItems.isEmpty()) return normLegacy
        val fromInstances = GearCatalog.countsFromInstances(gearItems)
        val merged = normLegacy.toMutableMap()
        for ((k, count) in fromInstances) {
            merged[k] = maxOf(merged[k] ?: 0, count)
        }
        return merged
    }

    fun gearCount(slot: GearSlot, rarity: GearRarity): Int =
        (normalizedGearInventory()[GearCatalog.itemKey(slot, rarity)] ?: 0).coerceAtLeast(0)

    fun totalGearCountForSlot(slot: GearSlot): Int =
        GearRarity.entries.sumOf { gearCount(slot, it) }

    fun totalGearPieceCount(): Int =
        normalizedGearInventory().values.sumOf { it.coerceAtLeast(0) }

    fun resolvedGearItems(): List<GearItemInstance> {
        val raw = if (gearItems.isNotEmpty()) {
            gearItems
        } else {
            GearCatalog.migrateLegacyToInstances(gearInventory, equippedGear).first
        }
        if (lockedItemIds.isEmpty()) return raw
        return raw.map { item ->
            if (item.id in lockedItemIds && !item.isLocked) item.copy(isLocked = true) else item
        }
    }

    fun isItemLocked(itemId: String): Boolean =
        itemId in lockedItemIds ||
            gearItems.any { it.id == itemId && it.isLocked } ||
            vaultItems.any { it.id == itemId && it.isLocked }

    fun allInventoryItems(): List<InventoryItemInstance> =
        InventoryCatalog.resolveAllInventoryItems(this)

    fun inventoryCategoryCounts(): InventoryCategoryCounts =
        InventoryCatalog.categoryCounts(allInventoryItems())

    fun totalUniqueInventoryEntriesCount(): Int =
        allInventoryItems().size

    fun resolvedEquippedGearIds(): Map<GearSlot, String> {
        val items = resolvedGearItems()
        if (items.isEmpty()) return emptyMap()
        val valid = equippedGearIds.filter { (slot, id) ->
            items.any { it.id == id && it.slot == slot }
        }.toMutableMap()
        for ((slot, rarity) in equippedGear) {
            if (slot in valid) continue
            items.filter { it.slot == slot && it.rarity == rarity }
                .maxByOrNull { it.safeLevel }
                ?.let { valid[slot] = it.id }
        }
        return valid
    }

    fun equippedGearItems(): List<GearItemInstance> {
        val items = resolvedGearItems()
        val ids = resolvedEquippedGearIds()
        return GearSlot.entries.mapNotNull { slot ->
            val id = ids[slot] ?: return@mapNotNull null
            items.firstOrNull { it.id == id && it.slot == slot }
        }
    }

    fun equippedItemForSlot(slot: GearSlot): GearItemInstance? {
        val id = resolvedEquippedGearIds()[slot] ?: return null
        return resolvedGearItems().firstOrNull { it.id == id && it.slot == slot }
    }

    fun readyToCombineList(): List<Pair<GearSlot, GearRarity>> = buildList {
        for (slot in GearSlot.entries) {
            for (rarity in GearRarity.entries) {
                if (rarity.nextTier() != null && gearCount(slot, rarity) >= GearCatalog.COMBINE_REQUIRED_COUNT) {
                    add(slot to rarity)
                }
            }
        }
    }

    fun equippedGearRarity(slot: GearSlot): GearRarity? {
        equippedItemForSlot(slot)?.let { return it.rarity }
        val r = equippedGear[slot] ?: return null
        return if (gearCount(slot, r) >= 1) r else null
    }

    fun validEquippedGearMap(): Map<GearSlot, GearRarity> = buildMap {
        for (slot in GearSlot.entries) {
            val r = equippedGearRarity(slot)
            if (r != null) put(slot, r)
        }
    }

    fun equippedGearStats(): GearAttributes {
        val eqItems = equippedGearItems()
        return if (eqItems.isNotEmpty()) {
            GearCatalog.aggregateEquippedInstances(eqItems)
        } else {
            GearCatalog.aggregateEquipped(validEquippedGearMap())
        }
    }

    fun activeSetBonuses(): GearAttributes =
        EquipmentSetCatalog.aggregateActiveSetBonuses(equippedGearItems())

    fun effectiveGearAttributes(): GearAttributes =
        equippedGearStats() + activeSetBonuses()

    fun equipmentSetStatuses(): List<EquipmentSetStatus> =
        EquipmentSetCatalog.evaluateAllSets(resolvedGearItems(), equippedGearItems())

    fun combatStatsSnapshot(): CombatStatsSnapshot =
        CombatPowerCalculator.calculate(this)

    fun combatPower(): Int = combatStatsSnapshot().combatPower

    fun ownedWeaponsList(): List<WeaponType> =
        WeaponType.entries.filter { isWeaponUnlocked(it) }

    fun purchasedArmorList(): List<ArmorUpgradeKind> =
        ArmorUpgradeKind.entries.filter { armorLevel(it) > 0 }

    fun purchasedPermanentBoostsList(): List<HealthBoostKind> =
        HealthBoostKind.entries.filter { it.isPermanent && boostLevel(it) > 0 }

    fun ownedConsumablesList(): List<HealthBoostKind> =
        HealthBoostKind.entries.filter { !it.isPermanent && boostCount(it) > 0 }

    fun totalOwnedItemsCount(): Int =
        ownedWeaponsList().size +
            purchasedArmorList().size +
            purchasedPermanentBoostsList().size +
            ownedConsumablesList().size +
            totalGearPieceCount() +
            vaultItems.size

    // Derived live combat stats delegated exclusively to CombatPowerCalculator
    fun maxHp(): Float = combatStatsSnapshot().maxHp

    fun maxShield(): Float = combatStatsSnapshot().maxShield

    fun startingShield(): Float = combatStatsSnapshot().startingShield

    fun damageMitigation(): Float = combatStatsSnapshot().damageMitigation

    fun shieldRegenPerSec(): Float = combatStatsSnapshot().shieldRegenPerSec

    fun hpRegenPerSec(): Float = combatStatsSnapshot().hpRegenPerSec

    fun medkitMultiplier(): Float = combatStatsSnapshot().medkitMultiplier

    fun moveSpeedMultiplier(): Float = combatStatsSnapshot().moveSpeedMultiplier

    fun dashCooldownSeconds(): Float = combatStatsSnapshot().dashCooldownSeconds

    fun startingGrenades(): Int = combatStatsSnapshot().startingGrenades

    fun maxGrenadeCapacity(): Int = combatStatsSnapshot().maxGrenadeCapacity

    // Weapon attributes influenced by Player Level, Weapon Level, Gear Pieces, and Set Bonuses
    fun effectiveDamage(weapon: WeaponType): Float =
        CombatPowerCalculator.effectiveDamage(this, weapon)

    fun effectiveFireInterval(weapon: WeaponType): Float =
        CombatPowerCalculator.effectiveFireInterval(this, weapon)

    fun effectiveRange(weapon: WeaponType): Float =
        CombatPowerCalculator.effectiveRange(this, weapon)

    fun effectiveRangeMeters(weapon: WeaponType): Int =
        CombatPowerCalculator.effectiveRangeMeters(this, weapon)

    fun effectiveReloadTime(weapon: WeaponType): Float =
        CombatPowerCalculator.effectiveReloadTime(this, weapon)

    fun effectiveMagSize(weapon: WeaponType): Int =
        CombatPowerCalculator.effectiveMagSize(this, weapon)

    fun effectiveBulletSpeed(weapon: WeaponType): Float =
        CombatPowerCalculator.effectiveBulletSpeed(weapon, effectiveGearAttributes())

    fun effectiveSpreadRad(weapon: WeaponType): Float =
        CombatPowerCalculator.effectiveSpreadRad(weapon, effectiveGearAttributes())

    fun effectiveCritChance(weapon: WeaponType): Float =
        CombatPowerCalculator.effectiveCritChance(weapon, ProgressionSystem.levelBonuses(playerLevel), effectiveGearAttributes())

    fun effectiveCritMultiplier(weapon: WeaponType): Float =
        CombatPowerCalculator.effectiveCritMultiplier(weapon, ProgressionSystem.levelBonuses(playerLevel), effectiveGearAttributes())

    fun weaponUpgradeCost(weapon: WeaponType): Int? {
        val lvl = weaponLevel(weapon)
        if (lvl >= MAX_WEAPON_LEVEL) return null
        val base = when (weapon) {
            WeaponType.PISTOL -> 75
            WeaponType.REVOLVER, WeaponType.MP5 -> 90
            WeaponType.UZI, WeaponType.REMINGTON_870 -> 105
            WeaponType.SPAS_12, WeaponType.AK47 -> 120
            WeaponType.M4A1, WeaponType.FAMAS -> 135
            WeaponType.M14, WeaponType.P90 -> 150
            WeaponType.M249, WeaponType.BARRETT_M82 -> 170
            WeaponType.RPG7, WeaponType.MINIGUN -> 195
        }
        return base + (lvl - 1) * 90
    }

    fun encode(): String {
        val unlocked = unlockedWeapons.sorted().joinToString(",")
        val wLevels = weaponLevels.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }
        val aLevels = armorLevels.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }
        val bLevels = permanentBoostLevels.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }
        val gInv = normalizedGearInventory().entries
            .filter { it.value > 0 && GearCatalog.parseItemKey(it.key) != null }
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        val gEq = validEquippedGearMap().entries
            .sortedBy { it.key.ordinal }
            .joinToString(",") { "${it.key.name}:${it.value.name}" }
        val milestones = claimedChapterMilestones.sorted().joinToString(",")
        val gItemsEnc = GearCatalog.encodeInstances(gearItems)
        val gEqIdsEnc = GearCatalog.encodeEquippedIds(equippedGearIds)
        val vItemsEnc = InventoryCatalog.encodeVaultItems(vaultItems)
        val lockedEnc = lockedItemIds.sorted().joinToString(",")
        return listOf(
            "c=$credits",
            "gm=$gems",
            "xp=$totalLifetimeXp",
            "lg=$totalLevelsGained",
            "cm=$milestones",
            "eq=${equippedWeapon.name}",
            "uw=$unlocked",
            "wl=$wLevels",
            "al=$aLevels",
            "bl=$bLevels",
            "rm=$reserveMedPacks",
            "ns=$nanoArmorBoosts",
            "oc=$overchargeCells",
            "gi=$gInv",
            "eg=$gEq",
            "gi2=$gItemsEnc",
            "ei2=$gEqIdsEnc",
            "vi=$vItemsEnc",
            "lk=$lockedEnc",
            "vm=${if (vaultInventoryMigrated) "1" else "0"}"
        ).joinToString(";")
    }

    companion object {
        const val MAX_WEAPON_LEVEL = 5

        fun enemyCreditReward(kind: EnemyKind): Int = when (kind) {
            EnemyKind.RIFLEMAN -> 12
            EnemyKind.FLANKER -> 16
            EnemyKind.BOMBER -> 20
            EnemyKind.PYRO -> 24
            EnemyKind.MORTAR -> 26
            EnemyKind.DRONE -> 28
            EnemyKind.SNIPER -> 30
            EnemyKind.HEAVY -> 32
            EnemyKind.ROCKETEER -> 36
            EnemyKind.SHIELD_CAPTAIN -> 42
            EnemyKind.ORB -> 24
            EnemyKind.PULSE -> 26
            EnemyKind.SPARK -> 28
            EnemyKind.BOUNCE -> 30
            EnemyKind.GLYPH -> 32
            EnemyKind.ARC -> 34
            EnemyKind.MIST -> 34
            EnemyKind.SPLIT -> 36
            EnemyKind.WISP -> 38
            EnemyKind.NOVA -> 48
            EnemyKind.BOSS_L1 -> 240
            EnemyKind.BOSS_L2 -> 420
            EnemyKind.BOSS_L3 -> 750
        }

        fun stageClearCreditReward(stage: StageSpec, difficulty: Difficulty): Int {
            val base = 180 + stage.chapterIndex * 90 + stage.stageNumber * 22 + stage.bossLevel * 200
            return (base * difficulty.scoreMultiplier).toInt()
        }

        fun decode(raw: String?): ArmoryState {
            if (raw.isNullOrBlank()) return ArmoryState()
            var credits = ProgressionSystem.STARTING_CREDITS
            var gems = ProgressionSystem.STARTING_GEMS
            var totalXp = 0L
            var totalLevelsGained = 0
            val milestones = mutableSetOf<Int>()
            var equipped = WeaponType.PISTOL
            val unlocked = mutableSetOf(WeaponType.PISTOL.name)
            val wLevels = mutableMapOf(WeaponType.PISTOL.name to 1)
            val aLevels = mutableMapOf<String, Int>()
            val bLevels = mutableMapOf<String, Int>()
            val gInv = mutableMapOf<String, Int>()
            val gEq = mutableMapOf<GearSlot, GearRarity>()
            var gItems: List<GearItemInstance> = emptyList()
            var gEqIds: Map<GearSlot, String> = emptyMap()
            var vItems: List<InventoryItemInstance> = emptyList()
            val lockedIds = mutableSetOf<String>()
            var vaultMigrated = false
            var rm = 0
            var ns = 0
            var oc = 0

            for (part in raw.split(';')) {
                val eqIdx = part.indexOf('=')
                if (eqIdx <= 0) continue
                val key = part.substring(0, eqIdx)
                val value = part.substring(eqIdx + 1)
                when (key) {
                    "c" -> credits = (value.toIntOrNull() ?: ProgressionSystem.STARTING_CREDITS).coerceAtLeast(0)
                    "gm" -> gems = (value.toIntOrNull() ?: ProgressionSystem.STARTING_GEMS).coerceIn(0, ProgressionSystem.MAX_GEMS)
                    "xp" -> totalXp = (value.toLongOrNull() ?: 0L).coerceIn(0L, ProgressionSystem.MAX_LIFETIME_XP)
                    "lg" -> totalLevelsGained = (value.toIntOrNull() ?: 0).coerceAtLeast(0)
                    "cm" -> value.split(',').forEach { token ->
                        val ch = token.toIntOrNull()
                        if (ch != null && ch in 0 until CampaignData.CHAPTER_COUNT) milestones += ch
                    }
                    "eq" -> equipped = runCatching { WeaponType.valueOf(value) }.getOrDefault(WeaponType.PISTOL)
                    "uw" -> value.split(',').filter { it.isNotBlank() }.forEach { name ->
                        if (WeaponType.entries.any { it.name == name }) unlocked += name
                    }
                    "wl" -> decodeIntMap(value, wLevels, 1, MAX_WEAPON_LEVEL)
                    "al" -> decodeIntMap(value, aLevels, 0, 5)
                    "bl" -> decodeIntMap(value, bLevels, 0, 5)
                    "rm" -> rm = (value.toIntOrNull() ?: 0).coerceIn(0, HealthBoostKind.AUTO_MEDKIT.maxCount)
                    "ns" -> ns = (value.toIntOrNull() ?: 0).coerceIn(0, HealthBoostKind.NANO_SHIELD_PACK.maxCount)
                    "oc" -> oc = (value.toIntOrNull() ?: 0).coerceIn(0, HealthBoostKind.OVERCHARGE_CELL.maxCount)
                    "gi" -> decodeGearInvMap(value, gInv)
                    "eg" -> decodeEquippedGearMap(value, gEq)
                    "gi2" -> gItems = GearCatalog.decodeInstances(value)
                    "ei2" -> gEqIds = GearCatalog.decodeEquippedIds(value)
                    "vi" -> vItems = InventoryCatalog.decodeVaultItems(value)
                    "lk" -> value.split(',').filter { it.isNotBlank() }.forEach { lockedIds += it }
                    "vm" -> vaultMigrated = (value == "1")
                }
            }
            if (!unlocked.contains(equipped.name)) {
                equipped = WeaponType.PISTOL
            }
            val normInv = GearCatalog.normalizeInventoryMap(gInv)
            val safeEq = gEq.filter { (slot, rarity) ->
                (normInv[GearCatalog.itemKey(slot, rarity)] ?: 0) >= 1
            }
            val (migratedItems, migratedEqIds) = if (gItems.isNotEmpty() || normInv.isNotEmpty()) {
                GearCatalog.migrateLegacyToInstances(
                    legacyInventory = normInv,
                    legacyEquipped = safeEq,
                    existingItems = gItems,
                    existingEquippedIds = gEqIds
                )
            } else {
                emptyList<GearItemInstance>() to emptyMap()
            }
            val mergedLockedIds = buildSet {
                addAll(lockedIds)
                migratedItems.filter { it.isLocked }.forEach { add(it.id) }
                vItems.filter { it.isLocked }.forEach { add(it.id) }
            }
            val syncedGearItems = if (mergedLockedIds.isEmpty()) {
                migratedItems
            } else {
                migratedItems.map { item -> if (item.id in mergedLockedIds) item.copy(isLocked = true) else item }
            }
            val syncedVaultItems = if (mergedLockedIds.isEmpty()) {
                vItems
            } else {
                vItems.map { item -> if (item.id in mergedLockedIds) item.copy(isLocked = true) else item }
            }
            val mergedInv = normInv.toMutableMap()
            for ((k, cnt) in GearCatalog.countsFromInstances(syncedGearItems)) {
                mergedInv[k] = maxOf(mergedInv[k] ?: 0, cnt)
            }
            val syncedEq = safeEq.toMutableMap()
            for ((slot, id) in migratedEqIds) {
                syncedGearItems.firstOrNull { it.id == id && it.slot == slot }?.let { syncedEq[slot] = it.rarity }
            }
            return ArmoryState(
                credits = credits,
                gems = gems,
                totalLifetimeXp = totalXp,
                totalLevelsGained = totalLevelsGained,
                claimedChapterMilestones = milestones,
                unlockedWeapons = unlocked,
                equippedWeapon = equipped,
                weaponLevels = wLevels,
                armorLevels = aLevels,
                permanentBoostLevels = bLevels,
                reserveMedPacks = rm,
                nanoArmorBoosts = ns,
                overchargeCells = oc,
                gearInventory = mergedInv,
                equippedGear = syncedEq,
                gearItems = syncedGearItems,
                equippedGearIds = migratedEqIds,
                vaultItems = syncedVaultItems,
                vaultInventoryMigrated = vaultMigrated,
                lockedItemIds = mergedLockedIds
            )
        }

        private fun decodeGearInvMap(raw: String, out: MutableMap<String, Int>) {
            if (raw.isBlank()) return
            for (pair in raw.split(',')) {
                val parts = pair.split(':')
                if (parts.size == 2) {
                    val v = parts[1].toIntOrNull()
                    val normKey = GearCatalog.normalizeItemKey(parts[0])
                    if (v != null && v > 0 && normKey != null) {
                        out[normKey] = (out[normKey] ?: 0) + v
                    }
                }
            }
        }

        private fun decodeEquippedGearMap(raw: String, out: MutableMap<GearSlot, GearRarity>) {
            if (raw.isBlank()) return
            for (pair in raw.split(',')) {
                val parts = pair.split(':')
                if (parts.size == 2) {
                    val slot = GearSlot.fromStorageName(parts[0])
                    val rarity = GearRarity.fromStorageName(parts[1])
                    if (slot != null && rarity != null) {
                        out[slot] = rarity
                    }
                }
            }
        }

        private fun decodeIntMap(raw: String, out: MutableMap<String, Int>, minVal: Int, maxVal: Int) {
            if (raw.isBlank()) return
            for (pair in raw.split(',')) {
                val parts = pair.split(':')
                if (parts.size == 2) {
                    val v = parts[1].toIntOrNull()
                    if (v != null && parts[0].isNotBlank()) {
                        out[parts[0]] = v.coerceIn(minVal, maxVal)
                    }
                }
            }
        }
    }
}
