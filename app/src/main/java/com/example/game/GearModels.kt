package com.example.game

import androidx.compose.runtime.Immutable
import java.util.UUID
import kotlin.math.roundToInt

/**
 * The five standardized RHD equipment slots.
 * Legacy storage names (SHIRT -> CHEST, TROUSERS -> PANTS, SHOES -> BOOTS) are
 * migrated automatically via [fromStorageName] and [GearCatalog.parseItemKey].
 */
enum class GearSlot(
    val displayName: String,
    val shortCode: String,
    val itemTitle: String,
    val primaryFocus: String,
    val storeCost: Int
) {
    GLOVES(
        displayName = "GLOVES",
        shortCode = "GLV",
        itemTitle = "Tactical Gloves",
        primaryFocus = "Reload Speed • Fire Rate • Accuracy",
        storeCost = 50
    ),
    CHEST(
        displayName = "CHEST",
        shortCode = "CHT",
        itemTitle = "Combat Chest Rig",
        primaryFocus = "Armor • Mitigation • Mag Capacity",
        storeCost = 55
    ),
    PANTS(
        displayName = "PANTS",
        shortCode = "PNT",
        itemTitle = "Braced Combat Pants",
        primaryFocus = "Max HP • Firing Range • Frag Rig",
        storeCost = 55
    ),
    BOOTS(
        displayName = "BOOTS",
        shortCode = "BTS",
        itemTitle = "Assault Boots",
        primaryFocus = "Move Speed • Dash Recovery • Velocity",
        storeCost = 50
    ),
    RING(
        displayName = "RING",
        shortCode = "RNG",
        itemTitle = "Signet Ring",
        primaryFocus = "Damage • Crit Strike • Crit DMG • Regen",
        storeCost = 60
    );

    companion object {
        fun fromStorageName(raw: String?): GearSlot? = when (raw?.uppercase()) {
            "GLOVES" -> GLOVES
            "CHEST", "SHIRT" -> CHEST
            "PANTS", "TROUSERS" -> PANTS
            "BOOTS", "SHOES" -> BOOTS
            "RING" -> RING
            else -> null
        }

        fun legacyStorageName(slot: GearSlot): String = when (slot) {
            GLOVES -> "GLOVES"
            CHEST -> "SHIRT"
            PANTS -> "TROUSERS"
            BOOTS -> "SHOES"
            RING -> "RING"
        }
    }
}

/**
 * Six equipment rarity tiers culminating in MYTHIC.
 * Each rarity has its own independent maximum Equipment Level.
 */
enum class GearRarity(
    val label: String,
    val shortCode: String,
    val tier: Int,
    val maxItemLevel: Int
) {
    COMMON("COMMON", "COM", 1, 10),
    UNCOMMON("UNCOMMON", "UNC", 2, 15),
    RARE("RARE", "RAR", 3, 20),
    EPIC("EPIC", "EPC", 4, 25),
    LEGENDARY("LEGENDARY", "LGD", 5, 30),
    MYTHIC("MYTHIC", "MYT", 6, 40);

    fun nextTier(): GearRarity? = when (this) {
        COMMON -> UNCOMMON
        UNCOMMON -> RARE
        RARE -> EPIC
        EPIC -> LEGENDARY
        LEGENDARY -> MYTHIC
        MYTHIC -> null
    }

    companion object {
        fun fromStorageName(raw: String?): GearRarity? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

/**
 * Unique equipment piece with independent Equipment Level and Equipment Set identity.
 */
@Immutable
data class GearItemInstance(
    val id: String,
    val slot: GearSlot,
    val rarity: GearRarity,
    val level: Int = 1,
    val setId: GearSetId = GearSetId.SENTINEL,
    val isLocked: Boolean = false,
    val createdAtMs: Long = 0L
) {
    val safeLevel: Int get() = level.coerceIn(1, rarity.maxItemLevel)
    val displayName: String
        get() = "${rarity.label} ${EquipmentSetCatalog.setPieceTitle(setId, slot)}"
    val storageKey: String
        get() = GearCatalog.itemKey(slot, rarity)
}

@Immutable
data class GearStatLine(
    val label: String,
    val valueText: String,
    val affectsWeapon: Boolean
)

@Immutable
data class GearAttributes(
    // Gloves attributes (Weapon handling + Fire rate + Accuracy)
    val reloadSpeedBonusPct: Int = 0,
    val fireRateBonusPct: Int = 0,
    val spreadReductionPct: Int = 0,
    // Chest attributes (Armor + Damage Reduction + Magazine Capacity)
    val maxArmorBonus: Int = 0,
    val damageMitigationBonusPct: Int = 0,
    val magCapacityBonusPct: Int = 0,
    // Pants attributes (Health + Weapon Range + Grenade Capacity)
    val maxHpBonus: Int = 0,
    val weaponRangeBonusPct: Int = 0,
    val bonusGrenades: Int = 0,
    // Boots attributes (Mobility + Dash Recovery + Bullet Velocity)
    val moveSpeedBonusPct: Int = 0,
    val dashCooldownReductionPct: Int = 0,
    val bulletVelocityBonusPct: Int = 0,
    // Ring attributes (Weapon Firepower + Critical Strike + Crit Damage + HP Regen)
    val weaponDamageBonusPct: Int = 0,
    val critChanceBonusPct: Int = 0,
    val critDamageBonusPct: Int = 0,
    val hpRegenBonusPerSec: Float = 0f
) {
    operator fun plus(other: GearAttributes): GearAttributes = GearAttributes(
        reloadSpeedBonusPct = reloadSpeedBonusPct + other.reloadSpeedBonusPct,
        fireRateBonusPct = fireRateBonusPct + other.fireRateBonusPct,
        spreadReductionPct = spreadReductionPct + other.spreadReductionPct,
        maxArmorBonus = maxArmorBonus + other.maxArmorBonus,
        damageMitigationBonusPct = damageMitigationBonusPct + other.damageMitigationBonusPct,
        magCapacityBonusPct = magCapacityBonusPct + other.magCapacityBonusPct,
        maxHpBonus = maxHpBonus + other.maxHpBonus,
        weaponRangeBonusPct = weaponRangeBonusPct + other.weaponRangeBonusPct,
        bonusGrenades = bonusGrenades + other.bonusGrenades,
        moveSpeedBonusPct = moveSpeedBonusPct + other.moveSpeedBonusPct,
        dashCooldownReductionPct = dashCooldownReductionPct + other.dashCooldownReductionPct,
        bulletVelocityBonusPct = bulletVelocityBonusPct + other.bulletVelocityBonusPct,
        weaponDamageBonusPct = weaponDamageBonusPct + other.weaponDamageBonusPct,
        critChanceBonusPct = critChanceBonusPct + other.critChanceBonusPct,
        critDamageBonusPct = critDamageBonusPct + other.critDamageBonusPct,
        hpRegenBonusPerSec = hpRegenBonusPerSec + other.hpRegenBonusPerSec
    )
}

/**
 * Preview / execution result for combining 3 matching-slot, matching-rarity items into the next rarity.
 */
data class GearCombineResult(
    val consumedIds: List<String>,
    val craftedItem: GearItemInstance,
    val updatedItems: List<GearItemInstance>,
    val updatedEquippedIds: Map<GearSlot, String>,
    val preservedLevel: Int
)

object GearCatalog {
    const val COMBINE_REQUIRED_COUNT = 3
    private const val LEVEL_SCALE_PER_LEVEL = 0.065f

    fun newInstanceId(prefix: String = "g"): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    fun itemKey(slot: GearSlot, rarity: GearRarity): String = "${slot.name}_${rarity.name}"

    /**
     * Parses canonical keys (`CHEST_RARE`) as well as legacy keys (`SHIRT_RARE`, `TROUSERS_EPIC`, `SHOES_COMMON`).
     */
    fun parseItemKey(key: String): Pair<GearSlot, GearRarity>? {
        val idx = key.lastIndexOf('_')
        if (idx <= 0 || idx >= key.length - 1) return null
        val slotStr = key.substring(0, idx)
        val rarityStr = key.substring(idx + 1)
        val slot = GearSlot.fromStorageName(slotStr) ?: return null
        val rarity = GearRarity.fromStorageName(rarityStr) ?: return null
        return slot to rarity
    }

    /**
     * Normalizes any legacy slot key (e.g., `SHIRT_COMMON` -> `CHEST_COMMON`).
     */
    fun normalizeItemKey(key: String): String? {
        val parsed = parseItemKey(key) ?: return null
        return itemKey(parsed.first, parsed.second)
    }

    val ALL_VALID_KEYS: Set<String> = buildSet {
        for (slot in GearSlot.entries) {
            for (rarity in GearRarity.entries) {
                add(itemKey(slot, rarity))
            }
        }
    }

    val COMMON_KEYS: Set<String> = GearSlot.entries
        .map { itemKey(it, GearRarity.COMMON) }
        .toSet()

    fun itemDisplayName(slot: GearSlot, rarity: GearRarity): String =
        "${rarity.label} ${slot.itemTitle}"

    /** Equipment level scaling factor (+6.5% per level above Lv.1). */
    fun levelStatMultiplier(level: Int): Float =
        1f + (level.coerceAtLeast(1) - 1) * LEVEL_SCALE_PER_LEVEL

    /** Credit cost for upgrading an item from [currentLevel] to [currentLevel]+1. */
    fun upgradeCreditCost(rarity: GearRarity, currentLevel: Int): Int {
        val lvl = currentLevel.coerceAtLeast(1)
        val tierBase = 35 + rarity.tier * 25
        val perLevel = 16 + rarity.tier * 11
        return tierBase + (lvl - 1) * perLevel
    }

    /** Optional Gem cost for high-tier equipment upgrades (0 for early/standard upgrades). */
    fun upgradeGemCost(rarity: GearRarity, currentLevel: Int): Int {
        val lvl = currentLevel.coerceAtLeast(1)
        return when (rarity) {
            GearRarity.COMMON, GearRarity.UNCOMMON, GearRarity.RARE -> 0
            GearRarity.EPIC -> if (lvl >= 10) 2 + (lvl - 10) / 5 else 0
            GearRarity.LEGENDARY -> if (lvl >= 6) 3 + (lvl - 6) / 4 else 0
            GearRarity.MYTHIC -> 4 + (lvl - 1) / 3
        }
    }

    fun attributesFor(slot: GearSlot, rarity: GearRarity, level: Int = 1): GearAttributes {
        val i = (rarity.tier - 1).coerceIn(0, GearRarity.entries.lastIndex)
        val safeLevel = level.coerceIn(1, rarity.maxItemLevel)
        val mult = levelStatMultiplier(safeLevel)
        fun s(base: Int): Int = (base * mult).roundToInt()
        fun sf(base: Float): Float = ((base * mult) * 10f).roundToInt() / 10f

        return when (slot) {
            GearSlot.GLOVES -> GearAttributes(
                reloadSpeedBonusPct = s(intArrayOf(10, 17, 25, 34, 45, 58)[i]),
                fireRateBonusPct = s(intArrayOf(6, 11, 16, 22, 30, 38)[i]),
                spreadReductionPct = s(intArrayOf(10, 17, 25, 34, 45, 56)[i])
            )
            GearSlot.CHEST -> GearAttributes(
                maxArmorBonus = s(intArrayOf(15, 28, 45, 68, 95, 130)[i]),
                damageMitigationBonusPct = s(intArrayOf(3, 6, 9, 13, 18, 23)[i]),
                magCapacityBonusPct = s(intArrayOf(10, 18, 28, 40, 55, 72)[i])
            )
            GearSlot.PANTS -> GearAttributes(
                maxHpBonus = s(intArrayOf(20, 40, 65, 95, 135, 185)[i]),
                weaponRangeBonusPct = s(intArrayOf(8, 15, 23, 33, 45, 58)[i]),
                bonusGrenades = intArrayOf(1, 2, 3, 4, 5, 6)[i] + ((safeLevel - 1) / 15)
            )
            GearSlot.BOOTS -> GearAttributes(
                moveSpeedBonusPct = s(intArrayOf(8, 14, 21, 29, 38, 46)[i]),
                dashCooldownReductionPct = s(intArrayOf(10, 18, 26, 35, 45, 54)[i]),
                bulletVelocityBonusPct = s(intArrayOf(8, 15, 23, 32, 42, 54)[i])
            )
            GearSlot.RING -> GearAttributes(
                weaponDamageBonusPct = s(intArrayOf(10, 18, 28, 40, 56, 74)[i]),
                critChanceBonusPct = s(intArrayOf(5, 10, 16, 23, 32, 42)[i]),
                critDamageBonusPct = s(intArrayOf(5, 10, 16, 24, 34, 48)[i]),
                hpRegenBonusPerSec = sf(floatArrayOf(0.6f, 1.2f, 2.0f, 3.0f, 4.5f, 6.5f)[i])
            )
        }
    }

    fun attributesFor(item: GearItemInstance): GearAttributes =
        attributesFor(item.slot, item.rarity, item.safeLevel)

    fun describeAttributes(slot: GearSlot, rarity: GearRarity, level: Int = 1): List<GearStatLine> {
        val a = attributesFor(slot, rarity, level)
        return when (slot) {
            GearSlot.GLOVES -> listOf(
                GearStatLine("WEAPON RELOAD", "+${a.reloadSpeedBonusPct}% SPD", affectsWeapon = true),
                GearStatLine("WEAPON FIRE RATE", "+${a.fireRateBonusPct}% ROF", affectsWeapon = true),
                GearStatLine("WEAPON ACCURACY", "-${a.spreadReductionPct}% SPREAD", affectsWeapon = true)
            )
            GearSlot.CHEST -> listOf(
                GearStatLine("MAX ARMOR", "+${a.maxArmorBonus}", affectsWeapon = false),
                GearStatLine("DMG MITIGATION", "+${a.damageMitigationBonusPct}%", affectsWeapon = false),
                GearStatLine("WEAPON MAG SIZE", "+${a.magCapacityBonusPct}%", affectsWeapon = true)
            )
            GearSlot.PANTS -> listOf(
                GearStatLine("MAX HEALTH", "+${a.maxHpBonus} HP", affectsWeapon = false),
                GearStatLine("WEAPON RANGE", "+${a.weaponRangeBonusPct}%", affectsWeapon = true),
                GearStatLine("FRAG GRENADES", "+${a.bonusGrenades} MAX", affectsWeapon = false)
            )
            GearSlot.BOOTS -> listOf(
                GearStatLine("MOVE SPEED", "+${a.moveSpeedBonusPct}%", affectsWeapon = false),
                GearStatLine("DASH COOLDOWN", "-${a.dashCooldownReductionPct}%", affectsWeapon = false),
                GearStatLine("BULLET VELOCITY", "+${a.bulletVelocityBonusPct}%", affectsWeapon = true)
            )
            GearSlot.RING -> listOf(
                GearStatLine("WEAPON DAMAGE", "+${a.weaponDamageBonusPct}%", affectsWeapon = true),
                GearStatLine("WEAPON CRIT", "+${a.critChanceBonusPct}%", affectsWeapon = true),
                GearStatLine("CRIT DAMAGE", "+${a.critDamageBonusPct}%", affectsWeapon = true),
                GearStatLine("COMBAT REGEN", "+${"%.1f".format(a.hpRegenBonusPerSec)}/s", affectsWeapon = false)
            )
        }
    }

    fun describeAttributes(item: GearItemInstance): List<GearStatLine> =
        describeAttributes(item.slot, item.rarity, item.safeLevel)

    fun aggregateEquipped(equippedGear: Map<GearSlot, GearRarity>): GearAttributes {
        var total = GearAttributes()
        for ((slot, rarity) in equippedGear) {
            total += attributesFor(slot, rarity, level = 1)
        }
        return total
    }

    fun aggregateEquippedInstances(equippedItems: Collection<GearItemInstance>): GearAttributes {
        var total = GearAttributes()
        for (item in equippedItems) {
            total += attributesFor(item)
        }
        return total
    }

    /**
     * Validates a manual 3-to-1 combine selection and returns a user-friendly error message or null if valid.
     */
    fun combineValidationError(
        allItems: List<GearItemInstance>,
        itemIdsToConsume: List<String>
    ): String? {
        if (itemIdsToConsume.size != itemIdsToConsume.distinct().size) {
            return "Duplicate items cannot be selected for forging."
        }
        if (itemIdsToConsume.size != COMBINE_REQUIRED_COUNT) {
            return "Select exactly 3 matching items to forge."
        }
        val selected = itemIdsToConsume.mapNotNull { id -> allItems.firstOrNull { it.id == id } }
        if (selected.size != COMBINE_REQUIRED_COUNT) {
            return "One or more selected items are no longer in your inventory."
        }
        if (selected.any { it.isLocked }) {
            return "Unlock locked items before forging."
        }
        val targetSlot = selected.first().slot
        val sourceRarity = selected.first().rarity
        if (sourceRarity.nextTier() == null) {
            return "Mythic gear is already at maximum rarity."
        }
        if (selected.any { it.slot != targetSlot || it.rarity != sourceRarity }) {
            return "All 3 items must share the same slot and rarity."
        }
        return null
    }

    /**
     * Combines 3 matching-slot, matching-rarity unlocked items into 1 item of the next rarity.
     * Uses fair deterministic level transfer and majority set inheritance.
     */
    fun combineInstances(
        allItems: List<GearItemInstance>,
        equippedIds: Map<GearSlot, String>,
        itemIdsToConsume: List<String>,
        newItemId: String = newInstanceId("c")
    ): GearCombineResult? {
        val uniqueIds = itemIdsToConsume.distinct()
        if (uniqueIds.size != COMBINE_REQUIRED_COUNT) return null
        val selected = uniqueIds.mapNotNull { id -> allItems.firstOrNull { it.id == id } }
        if (selected.size != COMBINE_REQUIRED_COUNT) return null
        if (selected.any { it.isLocked }) return null

        val targetSlot = selected.first().slot
        val sourceRarity = selected.first().rarity
        val targetRarity = sourceRarity.nextTier() ?: return null
        if (selected.any { it.slot != targetSlot || it.rarity != sourceRarity }) return null

        val preservedLevel = ProgressionSystem.computeCombinedLevel(
            inputLevels = selected.map { it.safeLevel },
            targetRarity = targetRarity
        )

        val setCounts = selected.groupingBy { it.setId }.eachCount()
        val chosenSet = setCounts.entries.firstOrNull { it.value >= 2 }?.key
            ?: selected.maxByOrNull { it.safeLevel }!!.setId

        val crafted = GearItemInstance(
            id = newItemId,
            slot = targetSlot,
            rarity = targetRarity,
            level = preservedLevel,
            setId = chosenSet,
            isLocked = false,
            createdAtMs = System.currentTimeMillis()
        )
        val consumeSet = uniqueIds.toSet()
        val nextItems = allItems.filterNot { it.id in consumeSet } + crafted
        val nextEquipped = equippedIds.toMutableMap()
        val equippedForSlot = nextEquipped[targetSlot]
        if (equippedForSlot != null && equippedForSlot in consumeSet) {
            // Auto-equip the newly forged upgrade so equipped players never lose power.
            nextEquipped[targetSlot] = crafted.id
        }
        return GearCombineResult(
            consumedIds = uniqueIds,
            craftedItem = crafted,
            updatedItems = nextItems,
            updatedEquippedIds = nextEquipped,
            preservedLevel = preservedLevel
        )
    }

    /**
     * Convenience wrapper picking the best 3 unlocked candidates for a (slot, rarity) combine.
     * Prefers keeping the currently equipped item's set/level preserved as the primary material.
     */
    fun combineBySlotRarity(
        allItems: List<GearItemInstance>,
        equippedIds: Map<GearSlot, String>,
        slot: GearSlot,
        sourceRarity: GearRarity,
        newItemId: String = newInstanceId("c")
    ): GearCombineResult? {
        if (sourceRarity.nextTier() == null) return null
        val candidates = allItems
            .filter { it.slot == slot && it.rarity == sourceRarity && !it.isLocked }
            .sortedWith(
                compareByDescending<GearItemInstance> { it.id == equippedIds[slot] }
                    .thenByDescending { it.safeLevel }
                    .thenBy { it.id }
            )
        if (candidates.size < COMBINE_REQUIRED_COUNT) return null
        return combineInstances(
            allItems = allItems,
            equippedIds = equippedIds,
            itemIdsToConsume = candidates.take(COMBINE_REQUIRED_COUNT).map { it.id },
            newItemId = newItemId
        )
    }

    /**
     * Legacy stack-count combine preserved for backward compatibility with older tests/helpers.
     * Also migrates legacy slot keys (SHIRT/TROUSERS/SHOES) transparently.
     */
    fun combineThree(
        inventory: Map<String, Int>,
        equippedGear: Map<GearSlot, GearRarity>,
        slot: GearSlot,
        sourceRarity: GearRarity
    ): Pair<Map<String, Int>, Map<GearSlot, GearRarity>>? {
        val nextRarity = sourceRarity.nextTier() ?: return null
        val srcKey = itemKey(slot, sourceRarity)
        val dstKey = itemKey(slot, nextRarity)
        val normalized = normalizeInventoryMap(inventory)
        val currentSrc = normalized[srcKey] ?: 0
        if (currentSrc < COMBINE_REQUIRED_COUNT) return null

        val nextInv = normalized.toMutableMap()
        val remainingSrc = currentSrc - COMBINE_REQUIRED_COUNT
        if (remainingSrc > 0) {
            nextInv[srcKey] = remainingSrc
        } else {
            nextInv.remove(srcKey)
        }
        nextInv[dstKey] = (nextInv[dstKey] ?: 0) + 1

        val nextEquipped = equippedGear.toMutableMap()
        if (nextEquipped[slot] == sourceRarity && remainingSrc == 0) {
            nextEquipped[slot] = nextRarity
        }
        return nextInv to nextEquipped
    }

    /** Converts legacy keys (SHIRT/TROUSERS/SHOES) into canonical keys and sums duplicates safely. */
    fun normalizeInventoryMap(raw: Map<String, Int>): Map<String, Int> {
        if (raw.isEmpty()) return emptyMap()
        val out = mutableMapOf<String, Int>()
        for ((key, count) in raw) {
            if (count <= 0) continue
            val norm = normalizeItemKey(key) ?: continue
            out[norm] = (out[norm] ?: 0) + count
        }
        return out
    }

    /** Derives stack-count summary map from individual item instances. */
    fun countsFromInstances(items: Collection<GearItemInstance>): Map<String, Int> {
        if (items.isEmpty()) return emptyMap()
        val out = mutableMapOf<String, Int>()
        for (item in items) {
            val k = itemKey(item.slot, item.rarity)
            out[k] = (out[k] ?: 0) + 1
        }
        return out
    }

    /**
     * Idempotently migrates legacy stack counts into individual [GearItemInstance] records.
     * Existing instances are always preserved; all missing counts are materialized losslessly
     * with zero artificial item cap.
     */
    fun migrateLegacyToInstances(
        legacyInventory: Map<String, Int>,
        legacyEquipped: Map<GearSlot, GearRarity>,
        existingItems: List<GearItemInstance> = emptyList(),
        existingEquippedIds: Map<GearSlot, String> = emptyMap()
    ): Pair<List<GearItemInstance>, Map<GearSlot, String>> {
        val normInv = normalizeInventoryMap(legacyInventory)
        val result = existingItems.toMutableList()
        val countsAlreadyPresent = countsFromInstances(result).toMutableMap()

        for ((key, targetCount) in normInv.entries.sortedBy { it.key }) {
            val parsed = parseItemKey(key) ?: continue
            val (slot, rarity) = parsed
            val current = countsAlreadyPresent[key] ?: 0
            val missing = (targetCount - current).coerceAtLeast(0)
            repeat(missing) { idx ->
                val detId = "mig_${slot.shortCode}_${rarity.shortCode}_${current + idx}"
                result += GearItemInstance(
                    id = detId,
                    slot = slot,
                    rarity = rarity,
                    level = 1,
                    setId = GearSetId.SENTINEL
                )
            }
            if (missing > 0) {
                countsAlreadyPresent[key] = current + missing
            }
        }

        val safeEquipped = existingEquippedIds
            .filter { (slot, id) -> result.any { it.id == id && it.slot == slot } }
            .toMutableMap()

        for ((slot, rarity) in legacyEquipped) {
            if (slot in safeEquipped) continue
            val match = result
                .filter { it.slot == slot && it.rarity == rarity }
                .maxByOrNull { it.safeLevel }
            if (match != null) {
                safeEquipped[slot] = match.id
            }
        }
        return result to safeEquipped
    }

    /** Compact deterministic encoding for GearItemInstance lists. */
    fun encodeInstances(items: Collection<GearItemInstance>): String =
        items.sortedBy { it.id }.joinToString(",") { item ->
            val base = "${item.id}|${item.slot.name}|${item.rarity.name}|${item.safeLevel}|${item.setId.name}"
            if (item.isLocked || item.createdAtMs > 0L) {
                "$base|${if (item.isLocked) "1" else "0"}|${item.createdAtMs}"
            } else {
                base
            }
        }

    fun decodeInstances(raw: String?): List<GearItemInstance> {
        if (raw.isNullOrBlank()) return emptyList()
        val seenIds = mutableSetOf<String>()
        val out = mutableListOf<GearItemInstance>()
        for (token in raw.split(',')) {
            if (token.isBlank()) continue
            val parts = token.split('|')
            if (parts.size < 4) continue
            val id = parts[0].trim()
            if (id.isEmpty() || !seenIds.add(id)) continue
            val slot = GearSlot.fromStorageName(parts[1]) ?: continue
            val rarity = GearRarity.fromStorageName(parts[2]) ?: continue
            val level = (parts[3].toIntOrNull() ?: 1).coerceIn(1, rarity.maxItemLevel)
            val setId = if (parts.size >= 5) GearSetId.fromStorageName(parts[4]) else GearSetId.SENTINEL
            val isLocked = parts.getOrNull(5) == "1"
            val createdAtMs = parts.getOrNull(6)?.toLongOrNull() ?: 0L
            out += GearItemInstance(
                id = id,
                slot = slot,
                rarity = rarity,
                level = level,
                setId = setId,
                isLocked = isLocked,
                createdAtMs = createdAtMs
            )
        }
        return out
    }

    fun encodeEquippedIds(equippedIds: Map<GearSlot, String>): String =
        equippedIds.entries
            .sortedBy { it.key.ordinal }
            .joinToString(",") { "${it.key.name}:${it.value}" }

    fun decodeEquippedIds(raw: String?): Map<GearSlot, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = mutableMapOf<GearSlot, String>()
        for (pair in raw.split(',')) {
            val parts = pair.split(':')
            if (parts.size != 2) continue
            val slot = GearSlot.fromStorageName(parts[0]) ?: continue
            val id = parts[1].trim()
            if (id.isNotEmpty()) {
                out[slot] = id
            }
        }
        return out
    }
}
