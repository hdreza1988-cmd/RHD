package com.example.game

import java.util.UUID

/**
 * Pure in-memory state engine for the temporary debug-only Local Development Sandbox.
 *
 * Mirrors the exact validation rules, costs, bounds, caps, and progression formulas
 * used by [PlayerProfileRepository], [ProgressionSystem], and [GearCatalog], while
 * guaranteeing zero Firebase, Firestore, SharedPreferences, DataStore, or production
 * Player ID usage. Every method rejects non-sandbox profiles.
 */
object LocalSandboxProfileStore {

    fun createStarterProfile(
        initialSettings: ClientUiSettings = ClientUiSettings()
    ): UserPlayerProfile = UserPlayerProfile(
        userId = DevelopmentAccessConfig.SANDBOX_USER_ID,
        playerId = "", // Never generate a production Player ID for sandbox sessions.
        credits = ProgressionSystem.STARTING_CREDITS,
        gems = ProgressionSystem.STARTING_GEMS,
        totalLifetimeXp = 0L,
        totalLevelsGained = 0,
        claimedChapterMilestones = emptySet(),
        unlockedWeapons = setOf(WeaponType.PISTOL.name),
        equippedWeapon = WeaponType.PISTOL,
        weaponLevels = mapOf(WeaponType.PISTOL.name to 1),
        armorLevels = emptyMap(),
        permanentBoostLevels = emptyMap(),
        reserveMedPacks = 0,
        nanoArmorBoosts = 0,
        overchargeCells = 0,
        gearInventory = emptyMap(),
        equippedGear = emptyMap(),
        gearItems = emptyList(),
        equippedGearIds = emptyMap(),
        unlockedGlobalStage = 0,
        stageStars = emptyMap(),
        bestScore = 0,
        bestWave = 1,
        totalPlaytimeSeconds = 0L,
        totalWins = 0,
        totalLosses = 0,
        settings = initialSettings,
        lastRewardTxnId = "NONE",
        lastPurchaseTxnId = "NONE",
        lastCraftTxnId = "NONE"
    )

    private fun requireSandboxProfile(current: UserPlayerProfile): Result<Unit> =
        if (current.userId == DevelopmentAccessConfig.SANDBOX_USER_ID) {
            Result.success(Unit)
        } else {
            Result.failure(SecurityException("Sandbox store cannot modify non-sandbox profiles."))
        }

    fun applyMissionReward(
        current: UserPlayerProfile,
        creditDelta: Int,
        xpDelta: Int = 0,
        gemDelta: Int = 0,
        stageGlobalIndex: Int,
        starsEarned: Int,
        score: Int,
        bestWaveCandidate: Int,
        medPacksUsed: Int,
        nanoBoostsUsed: Int,
        overchargeUsed: Int,
        reason: RewardReason,
        gearDrops: Map<String, Int> = emptyMap(),
        gearItemDrops: List<GearItemInstance> = emptyList(),
        supplyItemDrops: List<InventoryItemInstance> = emptyList(),
        playtimeDeltaSeconds: Long = 0L,
        winDelta: Int = 0,
        lossDelta: Int = 0
    ): Result<UserPlayerProfile> {
        requireSandboxProfile(current).onFailure { return Result.failure(it) }

        val safeCreditDelta = creditDelta.coerceIn(0, PlayerProfileRepository.MAX_REWARD_CREDIT_DELTA)
        val safeXpDelta = xpDelta.coerceIn(0, ProgressionSystem.MAX_REWARD_XP_DELTA)
        val safeGemDelta = gemDelta.coerceIn(0, ProgressionSystem.MAX_REWARD_GEMS_DELTA)
        val safeStars = starsEarned.coerceIn(0, 3)
        val safeStageIdx = stageGlobalIndex.coerceIn(0, current.unlockedGlobalStage.coerceIn(0, CampaignData.TOTAL_STAGES - 1))
        val safeBestWave = bestWaveCandidate.coerceIn(1, CampaignData.TOTAL_STAGES)
        val nextCredits = (current.credits + safeCreditDelta).coerceAtMost(ProgressionSystem.MAX_CREDITS)
        val nextGems = (current.gems + safeGemDelta).coerceAtMost(ProgressionSystem.MAX_GEMS)
        val xpOutcome = ProgressionSystem.applyXpGain(current.totalLifetimeXp, safeXpDelta, current.totalLevelsGained)
        val nextTotalXp = xpOutcome.state.totalLifetimeXp
        val nextLevelsGained = xpOutcome.state.totalLevelsGained

        val nextUnlocked = if (safeStars > 0) {
            maxOf(
                current.unlockedGlobalStage,
                (safeStageIdx + 1).coerceAtMost(CampaignData.TOTAL_STAGES - 1)
            ).coerceAtMost(current.unlockedGlobalStage + 1)
        } else {
            current.unlockedGlobalStage
        }

        val nextStars = current.stageStars.toMutableMap()
        if (safeStars > 0) {
            val prevStars = nextStars[safeStageIdx] ?: 0
            if (safeStars > prevStars) {
                nextStars[safeStageIdx] = safeStars
            }
        }

        val nextMed = (current.reserveMedPacks - medPacksUsed.coerceAtLeast(0))
            .coerceIn(0, current.reserveMedPacks)
        val nextNano = (current.nanoArmorBoosts - nanoBoostsUsed.coerceAtLeast(0))
            .coerceIn(0, current.nanoArmorBoosts)
        val nextOvercharge = (current.overchargeCells - overchargeUsed.coerceAtLeast(0))
            .coerceIn(0, current.overchargeCells)

        val cleanDrops = gearDrops
            .mapNotNull { (key, count) ->
                val norm = GearCatalog.normalizeItemKey(key) ?: return@mapNotNull null
                if (norm in GearCatalog.COMMON_KEYS && count > 0) norm to count.coerceIn(1, 20) else null
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.sum().coerceIn(1, 20) }

        val baseArmory = current.toArmoryState()
        val existingItems = baseArmory.resolvedGearItems().toMutableList()
        val safeItemDrops = gearItemDrops.filter { it.rarity == GearRarity.COMMON }.take(20)
        if (safeItemDrops.isNotEmpty()) {
            existingItems += safeItemDrops
        } else if (cleanDrops.isNotEmpty()) {
            val favored = ProgressionSystem.favoredSetForChapter(CampaignData.getStage(safeStageIdx).chapterIndex)
            for ((k, cnt) in cleanDrops) {
                val parsed = GearCatalog.parseItemKey(k) ?: continue
                repeat(cnt) {
                    existingItems += GearItemInstance(
                        id = GearCatalog.newInstanceId("sbx_drp"),
                        slot = parsed.first,
                        rarity = parsed.second,
                        level = 1,
                        setId = favored
                    )
                }
            }
        }
        val nextGearInv = GearCatalog.normalizeInventoryMap(current.gearInventory).toMutableMap()
        for ((k, cnt) in cleanDrops) {
            nextGearInv[k] = (nextGearInv[k] ?: 0) + cnt
        }
        for ((k, cnt) in GearCatalog.countsFromInstances(existingItems)) {
            nextGearInv[k] = maxOf(nextGearInv[k] ?: 0, cnt)
        }

        val safeSupplyDrops = supplyItemDrops
            .filter {
                it.category == InventoryCategory.UPGRADE_MATERIALS ||
                    it.category == InventoryCategory.RESOURCES ||
                    it.category == InventoryCategory.COLLECTIBLES
            }
            .take(15)
        val nextVaultItems = current.vaultItems + safeSupplyDrops
        val nextBestScore = maxOf(current.bestScore, score.coerceIn(0, 50_000_000))
        val nextBestWave = maxOf(current.bestWave, safeBestWave)
        val safePlaytimeDelta = playtimeDeltaSeconds.coerceIn(0L, 7200L)
        val nextPlaytime = (current.totalPlaytimeSeconds + safePlaytimeDelta).coerceIn(0L, 36_000_000L)
        val nextWins = (current.totalWins + winDelta.coerceIn(0, 1)).coerceIn(0, 1_000_000)
        val nextLosses = (current.totalLosses + lossDelta.coerceIn(0, 1)).coerceIn(0, 1_000_000)
        val txnId = generateSandboxTxnId("rwd")

        return Result.success(
            current.copy(
                credits = nextCredits,
                gems = nextGems,
                totalLifetimeXp = nextTotalXp,
                totalLevelsGained = nextLevelsGained,
                unlockedGlobalStage = nextUnlocked,
                stageStars = nextStars,
                bestScore = nextBestScore,
                bestWave = nextBestWave,
                totalPlaytimeSeconds = nextPlaytime,
                totalWins = nextWins,
                totalLosses = nextLosses,
                reserveMedPacks = nextMed,
                nanoArmorBoosts = nextNano,
                overchargeCells = nextOvercharge,
                gearInventory = nextGearInv,
                gearItems = existingItems,
                vaultItems = nextVaultItems,
                lastRewardTxnId = txnId
            )
        )
    }

    fun applyStorePurchase(
        current: UserPlayerProfile,
        actionType: ArmoryActionType,
        cost: Int,
        updatedArmory: ArmoryState
    ): Result<UserPlayerProfile> {
        requireSandboxProfile(current).onFailure { return Result.failure(it) }

        val safeCost = cost.coerceIn(45, 1500)
        if (current.credits < safeCost) {
            return Result.failure(IllegalStateException("Insufficient credits."))
        }
        val nextCredits = current.credits - safeCost
        val finalArmory = updatedArmory.copy(credits = nextCredits)
        val nextGearInv = if (actionType == ArmoryActionType.BUY_GEAR) {
            finalArmory.normalizedGearInventory()
        } else {
            current.gearInventory
        }
        val nextGearItems = if (actionType == ArmoryActionType.BUY_GEAR) {
            finalArmory.gearItems
        } else {
            current.gearItems
        }

        return Result.success(
            current.copy(
                credits = nextCredits,
                unlockedWeapons = finalArmory.unlockedWeapons,
                equippedWeapon = finalArmory.equippedWeapon,
                weaponLevels = finalArmory.weaponLevels,
                armorLevels = finalArmory.armorLevels,
                permanentBoostLevels = finalArmory.permanentBoostLevels,
                reserveMedPacks = finalArmory.reserveMedPacks,
                nanoArmorBoosts = finalArmory.nanoArmorBoosts,
                overchargeCells = finalArmory.overchargeCells,
                gearInventory = nextGearInv,
                gearItems = nextGearItems,
                lastPurchaseTxnId = generateSandboxTxnId("arm")
            )
        )
    }

    fun applyGearUpgrade(
        current: UserPlayerProfile,
        itemId: String
    ): Result<UserPlayerProfile> {
        requireSandboxProfile(current).onFailure { return Result.failure(it) }

        val armory = current.toArmoryState()
        val items = armory.resolvedGearItems()
        val target = items.firstOrNull { it.id == itemId }
            ?: return Result.failure(IllegalStateException("Equipment piece not found."))
        val quote = ProgressionSystem.quoteGearUpgrade(target, armory.playerLevel, current.credits, current.gems)
        if (!quote.eligible) {
            return Result.failure(IllegalStateException(quote.blockReason ?: "Upgrade unavailable."))
        }
        val upgradedItem = target.copy(level = quote.nextLevel)
        val nextItems = items.map { if (it.id == target.id) upgradedItem else it }

        return Result.success(
            current.copy(
                credits = current.credits - quote.creditCost,
                gems = current.gems - quote.gemCost,
                gearItems = nextItems,
                lastPurchaseTxnId = generateSandboxTxnId("ug")
            )
        )
    }

    fun applySetSupplyCrate(
        current: UserPlayerProfile,
        setId: GearSetId,
        slot: GearSlot,
        rarity: GearRarity,
        gemCost: Int
    ): Result<UserPlayerProfile> {
        requireSandboxProfile(current).onFailure { return Result.failure(it) }

        val safeGemCost = gemCost.coerceIn(1, 500)
        if (current.gems < safeGemCost) {
            return Result.failure(IllegalStateException("Insufficient Gems."))
        }
        val armory = current.toArmoryState()
        val newItem = GearItemInstance(
            id = GearCatalog.newInstanceId("sbx_crt"),
            slot = slot,
            rarity = rarity,
            level = 1,
            setId = setId
        )
        val nextItems = armory.resolvedGearItems() + newItem
        val nextInv = armory.normalizedGearInventory().toMutableMap()
        val key = GearCatalog.itemKey(slot, rarity)
        nextInv[key] = (nextInv[key] ?: 0) + 1

        return Result.success(
            current.copy(
                gems = current.gems - safeGemCost,
                gearInventory = nextInv,
                gearItems = nextItems,
                lastPurchaseTxnId = generateSandboxTxnId("crt")
            )
        )
    }

    fun applyChapterMilestone(
        current: UserPlayerProfile,
        chapterIndex: Int
    ): Result<UserPlayerProfile> {
        requireSandboxProfile(current).onFailure { return Result.failure(it) }

        if (chapterIndex in current.claimedChapterMilestones) {
            return Result.failure(IllegalStateException("Chapter milestone already claimed."))
        }
        if (!ProgressionSystem.isChapterCompleted(chapterIndex, current.stageStars)) {
            return Result.failure(IllegalStateException("Clear all 15 stages in this chapter first."))
        }
        val reward = ProgressionSystem.chapterMilestoneReward(chapterIndex)
        val nextCredits = (current.credits + reward.credits).coerceAtMost(ProgressionSystem.MAX_CREDITS)
        val nextGems = (current.gems + reward.gems).coerceAtMost(ProgressionSystem.MAX_GEMS)
        val xpOutcome = ProgressionSystem.applyXpGain(current.totalLifetimeXp, reward.xp, current.totalLevelsGained)
        val nextMilestones = current.claimedChapterMilestones + chapterIndex

        return Result.success(
            current.copy(
                credits = nextCredits,
                gems = nextGems,
                totalLifetimeXp = xpOutcome.state.totalLifetimeXp,
                totalLevelsGained = xpOutcome.state.totalLevelsGained,
                claimedChapterMilestones = nextMilestones,
                lastRewardTxnId = generateSandboxTxnId("mst")
            )
        )
    }

    fun applyEquipOrConsume(
        current: UserPlayerProfile,
        equippedWeapon: WeaponType,
        equippedGear: Map<GearSlot, GearRarity> = current.equippedGear,
        equippedGearIds: Map<GearSlot, String> = current.equippedGearIds,
        reserveMedPacks: Int,
        nanoArmorBoosts: Int,
        overchargeCells: Int
    ): Result<UserPlayerProfile> {
        requireSandboxProfile(current).onFailure { return Result.failure(it) }

        val safeWeapon = if (current.unlockedWeapons.contains(equippedWeapon.name)) {
            equippedWeapon
        } else {
            WeaponType.PISTOL
        }
        val armory = current.toArmoryState()
        val items = armory.resolvedGearItems()
        val cleanEqIds = equippedGearIds.filter { (slot, id) ->
            items.any { it.id == id && it.slot == slot }
        }
        val syncedEq = equippedGear.toMutableMap()
        for ((slot, id) in cleanEqIds) {
            items.firstOrNull { it.id == id && it.slot == slot }?.let { syncedEq[slot] = it.rarity }
        }
        val normInv = armory.normalizedGearInventory()
        val cleanEquippedGear = syncedEq.filter { (slot, rarity) ->
            (normInv[GearCatalog.itemKey(slot, rarity)] ?: 0) >= 1
        }
        val nextMed = reserveMedPacks.coerceIn(0, current.reserveMedPacks)
        val nextNano = nanoArmorBoosts.coerceIn(0, current.nanoArmorBoosts)
        val nextOvercharge = overchargeCells.coerceIn(0, current.overchargeCells)

        return Result.success(
            current.copy(
                equippedWeapon = safeWeapon,
                equippedGear = cleanEquippedGear,
                equippedGearIds = cleanEqIds,
                gearItems = items,
                reserveMedPacks = nextMed,
                nanoArmorBoosts = nextNano,
                overchargeCells = nextOvercharge
            )
        )
    }

    fun applyGearCombine(
        current: UserPlayerProfile,
        slot: GearSlot,
        sourceRarity: GearRarity,
        itemIdsToConsume: List<String>? = null
    ): Result<UserPlayerProfile> {
        requireSandboxProfile(current).onFailure { return Result.failure(it) }

        if (sourceRarity.nextTier() == null) {
            return Result.failure(IllegalArgumentException("Equipment is already at maximum rarity."))
        }
        val armory = current.toArmoryState()
        val items = armory.resolvedGearItems()
        val eqIds = armory.resolvedEquippedGearIds()
        val instanceResult = if (!itemIdsToConsume.isNullOrEmpty()) {
            GearCatalog.combineInstances(items, eqIds, itemIdsToConsume)
        } else {
            GearCatalog.combineBySlotRarity(items, eqIds, slot, sourceRarity)
        } ?: return Result.failure(
            IllegalStateException("Requires 3 identical ${sourceRarity.label} ${slot.displayName} items to combine.")
        )

        val nextItems = instanceResult.updatedItems
        val nextEqIds = instanceResult.updatedEquippedIds
        val nextGearInv = GearCatalog.countsFromInstances(nextItems)
        val nextEquippedGear = buildMap {
            for ((s, id) in nextEqIds) {
                nextItems.firstOrNull { it.id == id && it.slot == s }?.let { put(s, it.rarity) }
            }
        }

        return Result.success(
            current.copy(
                gearInventory = nextGearInv,
                gearItems = nextItems,
                equippedGear = nextEquippedGear,
                equippedGearIds = nextEqIds,
                lastCraftTxnId = generateSandboxTxnId("crf")
            )
        )
    }

    fun toggleItemLock(
        current: UserPlayerProfile,
        itemIds: Collection<String>,
        locked: Boolean
    ): Result<UserPlayerProfile> {
        requireSandboxProfile(current).onFailure { return Result.failure(it) }
        val targetSet = itemIds.toSet()
        if (targetSet.isEmpty()) return Result.success(current)

        val armory = current.toArmoryState()
        val updatedGear = armory.resolvedGearItems().map { item ->
            if (item.id in targetSet) item.copy(isLocked = locked) else item
        }
        val updatedVault = current.vaultItems.map { item ->
            if (item.id in targetSet) item.copy(isLocked = locked) else item
        }
        val nextLockedIds = if (locked) {
            current.lockedItemIds + targetSet
        } else {
            current.lockedItemIds - targetSet
        }
        return Result.success(
            current.copy(
                gearItems = updatedGear,
                vaultItems = updatedVault,
                lockedItemIds = nextLockedIds
            )
        )
    }

    fun dismantleItems(
        current: UserPlayerProfile,
        itemIds: Collection<String>
    ): Result<Pair<UserPlayerProfile, DismantleBatchPreview>> {
        requireSandboxProfile(current).onFailure { return Result.failure(it) }
        val armory = current.toArmoryState()
        val resolvedGear = armory.resolvedGearItems()
        val equippedIds = armory.resolvedEquippedGearIds()
        val gearPreview = InventoryCatalog.previewGearDismantle(
            allGear = resolvedGear,
            equippedIds = equippedIds,
            selectedIds = itemIds,
            idPrefix = "sbx_mat"
        )
        val eligibleGearSet = gearPreview.eligibleIds.toSet()
        val supplyCandidates = current.vaultItems.filter { item ->
            item.id in itemIds &&
                item.canSalvage(equippedIds, armory.equippedWeapon) &&
                item.id !in armory.lockedItemIds
        }
        val supplyCredits = supplyCandidates.sumOf { InventoryCatalog.salvageCreditsForSupply(it) }
        val supplyIds = supplyCandidates.map { it.id }.toSet()
        val allEligibleIds = (gearPreview.eligibleIds + supplyIds).distinct()
        if (allEligibleIds.isEmpty()) {
            val blockReason = when {
                gearPreview.skippedEquippedCount > 0 && gearPreview.skippedLockedCount > 0 ->
                    "Equipped and locked items cannot be dismantled."
                gearPreview.skippedEquippedCount > 0 ->
                    "Unequip equipped items before dismantling."
                gearPreview.skippedLockedCount > 0 ->
                    "Unlock locked items before dismantling."
                else -> "No eligible unlocked, unequipped items selected."
            }
            return Result.failure(IllegalStateException(blockReason))
        }
        val combinedPreview = gearPreview.copy(
            eligibleIds = allEligibleIds,
            totalCredits = (gearPreview.totalCredits + supplyCredits).coerceIn(0, 10_000)
        )
        val nextGear = resolvedGear.filterNot { it.id in eligibleGearSet }
        val nextGearInv = GearCatalog.countsFromInstances(nextGear)
        val nextVault = current.vaultItems.filterNot { it.id in supplyIds } + combinedPreview.yieldedItems
        val nextCredits = (current.credits + combinedPreview.totalCredits).coerceAtMost(ProgressionSystem.MAX_CREDITS)

        return Result.success(
            current.copy(
                credits = nextCredits,
                gearInventory = nextGearInv,
                gearItems = nextGear,
                vaultItems = nextVault,
                lastPurchaseTxnId = generateSandboxTxnId("slv")
            ) to combinedPreview
        )
    }

    data class SandboxInventoryPageResult(
        val items: List<InventoryItemInstance>,
        val nextOffset: Int?,
        val hasMore: Boolean,
        val totalMatchingCount: Int
    )

    fun loadInventoryPage(
        profile: UserPlayerProfile,
        category: InventoryCategory,
        filterPrefs: InventoryFilterPreferences = InventoryFilterPreferences(selectedCategory = category),
        searchQuery: String = "",
        offset: Int = 0,
        pageSize: Int = InventoryCatalog.DEFAULT_PAGE_SIZE
    ): Result<SandboxInventoryPageResult> {
        requireSandboxProfile(profile).onFailure { return Result.failure(it) }
        val safeOffset = offset.coerceAtLeast(0)
        val safePageSize = pageSize.coerceIn(1, 200)
        val armory = profile.toArmoryState()
        val equippedIds = armory.resolvedEquippedGearIds()
        val rawCategoryItems = InventoryCatalog.buildLocalCategoryItems(armory, category)
        val unlockedForgeCounts = if (category == InventoryCategory.EQUIPMENT) {
            rawCategoryItems
                .filterNot { it.isLocked }
                .groupingBy { (it.slot ?: GearSlot.GLOVES) to it.rarity }
                .eachCount()
        } else {
            emptyMap()
        }
        val filtered = rawCategoryItems.filter { item ->
            InventoryCatalog.matchesFilter(
                item = item,
                category = category,
                filterPrefs = filterPrefs,
                searchQuery = searchQuery,
                armory = armory,
                equippedIds = equippedIds,
                forgeReadyUnlockedCounts = unlockedForgeCounts
            )
        }
        val sorted = InventoryCatalog.sortInventoryItems(
            items = filtered,
            category = category,
            sortMode = filterPrefs.sortMode,
            armory = armory,
            equippedIds = equippedIds
        )
        if (safeOffset >= sorted.size) {
            return Result.success(
                SandboxInventoryPageResult(
                    items = emptyList(),
                    nextOffset = null,
                    hasMore = false,
                    totalMatchingCount = sorted.size
                )
            )
        }
        val end = (safeOffset + safePageSize).coerceAtMost(sorted.size)
        val pageItems = sorted.subList(safeOffset, end)
        val hasMore = end < sorted.size
        return Result.success(
            SandboxInventoryPageResult(
                items = pageItems,
                nextOffset = if (hasMore) end else null,
                hasMore = hasMore,
                totalMatchingCount = sorted.size
            )
        )
    }

    fun categoryCounts(profile: UserPlayerProfile): InventoryCategoryCounts =
        profile.toArmoryState().inventoryCategoryCounts()

    fun sliceInventoryPage(
        items: List<InventoryItemInstance>,
        offset: Int,
        pageSize: Int = InventoryCatalog.DEFAULT_PAGE_SIZE
    ): Pair<List<InventoryItemInstance>, Boolean> {
        if (offset < 0 || offset >= items.size) return emptyList<InventoryItemInstance>() to false
        val end = (offset + pageSize.coerceAtLeast(1)).coerceAtMost(items.size)
        return items.subList(offset, end) to (end < items.size)
    }

    fun applySettings(
        current: UserPlayerProfile,
        settings: ClientUiSettings
    ): Result<UserPlayerProfile> {
        requireSandboxProfile(current).onFailure { return Result.failure(it) }

        val safeSettings = settings.copy(
            lastSelectedChapter = settings.lastSelectedChapter.coerceIn(0, CampaignData.CHAPTER_COUNT - 1)
        )
        return Result.success(current.copy(settings = safeSettings))
    }

    private fun generateSandboxTxnId(prefix: String): String =
        "sbx_${prefix}_${UUID.randomUUID().toString().replace("-", "").take(14)}"
}
