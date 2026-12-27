package com.example.game

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.tasks.await
import java.util.UUID

class PlayerProfileRepository(
    private val firestore: FirebaseFirestore
) {
    private fun requireUserId(): String =
        runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
            ?: throw IllegalStateException("Authenticated user session required.")

    private fun userDocRef(userId: String) =
        firestore.collection("users").document(userId)

    private fun playerIdDocRef(playerId: String) =
        firestore.collection("player_ids").document(playerId)

    private fun rewardLedgerRef(userId: String, txnId: String) =
        userDocRef(userId).collection("reward_ledger").document(txnId)

    private fun armoryLedgerRef(userId: String, txnId: String) =
        userDocRef(userId).collection("armory_ledger").document(txnId)

    private fun craftLedgerRef(userId: String, txnId: String) =
        userDocRef(userId).collection("craft_ledger").document(txnId)

    private fun salvageLedgerRef(userId: String, txnId: String) =
        userDocRef(userId).collection("salvage_ledger").document(txnId)

    private fun inventoryItemsColRef(userId: String) =
        userDocRef(userId).collection("inventory_items")

    private fun inventoryItemDocRef(userId: String, itemId: String) =
        inventoryItemsColRef(userId).document(itemId)

    data class InventoryPageResult(
        val items: List<InventoryItemInstance>,
        val nextCursor: DocumentSnapshot?,
        val hasMore: Boolean,
        val usedCreatedAtOrder: Boolean = true
    )

    /**
     * Checks whether the authenticated user already has an account profile in Firestore:
     * - If an account profile exists, loads and returns it (preserving its immutable unique playerId, settings, and cloud data).
     * - If no account exists yet, atomically creates a fresh starter profile AND claims a globally unique Player ID
     *   in `/player_ids/{playerId}`. Concurrent registrations for the same UID safely reload the winning document.
     */
    suspend fun ensureAccountProfile(
        initialSettings: ClientUiSettings = ClientUiSettings()
    ): Result<UserPlayerProfile> {
        val userId = requireUserId()
        val docPath = "users/$userId"
        return try {
            val docRef = userDocRef(userId)
            val existingSnapshot = docRef.get().await()
            if (existingSnapshot.exists()) {
                val parsedCloud = parseSnapshot(existingSnapshot, userId)
                    ?: return Result.failure(IllegalStateException("Corrupted cloud profile document."))
                return Result.success(parsedCloud)
            }

            var candidatePlayerId = PlayerIdGenerator.generate()
            var lastError: Exception? = null

            for (attempt in 0 until 5) {
                try {
                    val reservationSnap = runCatching { playerIdDocRef(candidatePlayerId).get().await() }.getOrNull()
                    if (reservationSnap != null && reservationSnap.exists()) {
                        candidatePlayerId = PlayerIdGenerator.generate()
                        continue
                    }

                    val profileMap = hashMapOf<String, Any>(
                        "userId" to userId,
                        "playerId" to candidatePlayerId,
                        "credits" to ProgressionSystem.STARTING_CREDITS,
                        "gems" to ProgressionSystem.STARTING_GEMS,
                        "totalLifetimeXp" to 0L,
                        "totalLevelsGained" to 0,
                        "claimedChapterMilestones" to emptyList<Int>(),
                        "equippedWeapon" to WeaponType.PISTOL.name,
                        "unlockedWeapons" to listOf(WeaponType.PISTOL.name),
                        "weaponLevels" to mapOf(WeaponType.PISTOL.name to 1),
                        "armorLevels" to emptyMap<String, Int>(),
                        "permanentBoostLevels" to emptyMap<String, Int>(),
                        "reserveMedPacks" to 0,
                        "nanoArmorBoosts" to 0,
                        "overchargeCells" to 0,
                        "gearInventory" to emptyMap<String, Int>(),
                        "equippedGear" to emptyMap<String, String>(),
                        "gearItems" to emptyList<Map<String, Any>>(),
                        "equippedGearIds" to emptyMap<String, String>(),
                        "unlockedGlobalStage" to 0,
                        "stageStars" to emptyMap<String, Int>(),
                        "bestScore" to 0,
                        "bestWave" to 1,
                        "totalPlaytimeSeconds" to 0L,
                        "totalWins" to 0,
                        "totalLosses" to 0,
                        "settings" to encodeSettingsMap(initialSettings),
                        "lastRewardTxnId" to "NONE",
                        "lastPurchaseTxnId" to "NONE",
                        "lastCraftTxnId" to "NONE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    val reservationMap = hashMapOf<String, Any>(
                        "playerId" to candidatePlayerId,
                        "ownerUid" to userId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )

                    val batch = firestore.batch()
                    batch.set(docRef, profileMap)
                    batch.set(playerIdDocRef(candidatePlayerId), reservationMap)
                    batch.commit().await()

                    val created = docRef.get().await()
                    val parsed = parseSnapshot(created, userId)
                        ?: UserPlayerProfile(userId = userId, playerId = candidatePlayerId, settings = initialSettings)
                    return Result.success(parsed)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: FirebaseFirestoreException) {
                    lastError = e
                    // If a concurrent sign-in for the same UID already created users/{userId}, load that profile.
                    val raceSnap = runCatching { docRef.get().await() }.getOrNull()
                    if (raceSnap != null && raceSnap.exists()) {
                        val parsedRace = parseSnapshot(raceSnap, userId)
                        if (parsedRace != null) {
                            return Result.success(parsedRace)
                        }
                    }
                    if (e.code == FirebaseFirestoreException.Code.ALREADY_EXISTS ||
                        e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    ) {
                        candidatePlayerId = PlayerIdGenerator.generate()
                    } else {
                        throw e
                    }
                }
            }

            val finalErr = lastError ?: IllegalStateException("Unable to reserve a unique Player ID.")
            val msg = handleFirestoreError(finalErr, OperationType.CREATE, docPath)
            Result.failure(IllegalStateException(msg, finalErr))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    fun observeProfile(userId: String): Flow<UserPlayerProfile> {
        val docPath = "users/$userId"
        return userDocRef(userId)
            .snapshots()
            .mapNotNull { snapshot ->
                if (!snapshot.exists()) null else parseSnapshot(snapshot, userId)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.GET, docPath)
                throw error
            }
    }

    /**
     * Cursor-based Firestore pagination over `/users/{userId}/inventory_items/{itemId}`.
     * Uses `limit` + `startAfter` so inventories of arbitrary size scale without loading all docs at once.
     * Automatically falls back from `(category, createdAtMs DESC)` to single-field index `whereEqualTo("category", ...)`
     * if no composite index is deployed (`FAILED_PRECONDITION`).
     * When [predicate] is provided, performs bounded cursor-backed batch scanning so filtered results
     * are never missed behind earlier unmatching pages.
     */
    suspend fun loadInventoryPage(
        userId: String,
        category: InventoryCategory? = null,
        pageSize: Int = InventoryCatalog.DEFAULT_PAGE_SIZE,
        cursor: DocumentSnapshot? = null,
        sortMode: InventorySortMode = InventorySortMode.NEWEST,
        preferCreatedAtOrder: Boolean = true,
        predicate: ((InventoryItemInstance) -> Boolean)? = null,
        maxBatchesPerScan: Int? = null
    ): Result<InventoryPageResult> {
        val currentUid = requireUserId()
        if (currentUid != userId) {
            return Result.failure(SecurityException("Session mismatch during inventory page load."))
        }
        val safePageSize = pageSize.coerceIn(1, 200)
        val colPath = "users/$userId/inventory_items"
        return try {
            var useServerOrder = preferCreatedAtOrder

            suspend fun fetchBatch(batchCursor: DocumentSnapshot?, batchLimit: Int): List<DocumentSnapshot> {
                fun buildQuery(withOrder: Boolean): Query {
                    var q: Query = if (category != null) {
                        inventoryItemsColRef(userId).whereEqualTo("category", category.name)
                    } else {
                        inventoryItemsColRef(userId)
                    }
                    if (withOrder) {
                        when (sortMode) {
                            InventorySortMode.NEWEST -> {
                                q = q.orderBy("createdAtMs", Query.Direction.DESCENDING)
                            }
                            InventorySortMode.LEVEL -> {
                                q = q.orderBy("level", Query.Direction.DESCENDING)
                                    .orderBy("createdAtMs", Query.Direction.DESCENDING)
                            }
                            InventorySortMode.NAME -> {
                                q = q.orderBy("displayName", Query.Direction.ASCENDING)
                                    .orderBy("createdAtMs", Query.Direction.DESCENDING)
                            }
                            InventorySortMode.RARITY,
                            InventorySortMode.SET -> {
                                q = q.orderBy("createdAtMs", Query.Direction.DESCENDING)
                            }
                        }
                    }
                    if (batchCursor != null) {
                        q = q.startAfter(batchCursor)
                    }
                    return q.limit(batchLimit.toLong())
                }
                return try {
                    buildQuery(useServerOrder).get().await().documents
                } catch (e: FirebaseFirestoreException) {
                    if (useServerOrder &&
                        batchCursor == null &&
                        e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION
                    ) {
                        useServerOrder = false
                        buildQuery(false).get().await().documents
                    } else {
                        throw e
                    }
                }
            }

            if (predicate == null) {
                val docs = fetchBatch(cursor, safePageSize + 1)
                val hasMore = docs.size > safePageSize
                val pageDocs = if (hasMore) docs.take(safePageSize) else docs
                val parsed = pageDocs.mapNotNull { parseInventoryItemSnapshot(it) }
                return Result.success(
                    InventoryPageResult(
                        items = parsed,
                        nextCursor = if (hasMore) pageDocs.lastOrNull() else null,
                        hasMore = hasMore,
                        usedCreatedAtOrder = useServerOrder
                    )
                )
            }

            val batchLimit = maxOf(safePageSize * 2, 100).coerceAtMost(200)
            val matchedPairs = mutableListOf<Pair<InventoryItemInstance, DocumentSnapshot>>()
            var scanCursor = cursor
            var queryExhausted = false
            var batchCount = 0

            while (true) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                if (maxBatchesPerScan != null && batchCount >= maxBatchesPerScan) {
                    break
                }
                batchCount++
                val docs = fetchBatch(scanCursor, batchLimit)
                if (docs.isEmpty()) {
                    queryExhausted = true
                    break
                }
                for (doc in docs) {
                    val item = parseInventoryItemSnapshot(doc) ?: continue
                    if (predicate(item)) {
                        matchedPairs += (item to doc)
                        if (matchedPairs.size > safePageSize) {
                            break
                        }
                    }
                }
                if (matchedPairs.size > safePageSize) {
                    break
                }
                if (docs.size < batchLimit) {
                    queryExhausted = true
                    break
                }
                scanCursor = docs.last()
            }

            if (matchedPairs.size > safePageSize) {
                val pagePairs = matchedPairs.take(safePageSize)
                Result.success(
                    InventoryPageResult(
                        items = pagePairs.map { it.first },
                        nextCursor = pagePairs.last().second,
                        hasMore = true,
                        usedCreatedAtOrder = useServerOrder
                    )
                )
            } else {
                val hasMore = !queryExhausted
                val nextCursor = if (hasMore) {
                    scanCursor ?: cursor
                } else {
                    null
                }
                Result.success(
                    InventoryPageResult(
                        items = matchedPairs.map { it.first },
                        nextCursor = nextCursor,
                        hasMore = hasMore,
                        usedCreatedAtOrder = useServerOrder
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.LIST, colPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    /**
     * Loads up to [maxLimit] inventory items for [category] in a single bounded multi-batch retrieval.
     * Used for client-side global sorting for complex sorts (RARITY, SET) and FAILED_PRECONDITION fallbacks.
     */
    suspend fun loadAllCategoryItems(
        userId: String,
        category: InventoryCategory,
        maxLimit: Int = 400
    ): Result<List<InventoryItemInstance>> {
        val currentUid = requireUserId()
        if (currentUid != userId) {
            return Result.failure(SecurityException("Session mismatch during inventory category load."))
        }
        val colPath = "users/$userId/inventory_items"
        return try {
            val items = mutableListOf<InventoryItemInstance>()
            var cursor: DocumentSnapshot? = null
            val batchLimit = 150
            do {
                var q = inventoryItemsColRef(userId)
                    .whereEqualTo("category", category.name)
                    .limit(batchLimit.toLong())
                if (cursor != null) {
                    q = q.startAfter(cursor)
                }
                val snap = q.get().await()
                val docs = snap.documents
                for (d in docs) {
                    parseInventoryItemSnapshot(d)?.let { items += it }
                }
                cursor = docs.lastOrNull()
                if (items.size >= maxLimit) break
            } while (docs.size >= batchLimit)
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.LIST, colPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    /**
     * Fetches accurate per-category counts from Firestore aggregate count queries without
     * downloading every inventory document in `/users/{userId}/inventory_items`.
     */
    suspend fun loadInventoryCategoryCounts(
        userId: String,
        armory: ArmoryState
    ): Result<InventoryCategoryCounts> {
        val currentUid = requireUserId()
        if (currentUid != userId) {
            return Result.failure(SecurityException("Session mismatch during inventory count load."))
        }
        val colPath = "users/$userId/inventory_items"
        return try {
            suspend fun serverCount(category: InventoryCategory): Int {
                val snap = inventoryItemsColRef(userId)
                    .whereEqualTo("category", category.name)
                    .count()
                    .get(AggregateSource.SERVER)
                    .await()
                return snap.count.toInt().coerceAtLeast(0)
            }

            val eqCount = serverCount(InventoryCategory.EQUIPMENT)
            val matServerCount = serverCount(InventoryCategory.UPGRADE_MATERIALS)
            val resCount = serverCount(InventoryCategory.RESOURCES)
            val colCount = serverCount(InventoryCategory.COLLECTIBLES)
            val conServerCount = serverCount(InventoryCategory.CONSUMABLES)

            val moduleExtras = armory.purchasedArmorList().size + armory.purchasedPermanentBoostsList().size
            val reserveConsumables = armory.boostCount(HealthBoostKind.AUTO_MEDKIT) +
                armory.boostCount(HealthBoostKind.NANO_SHIELD_PACK) +
                armory.boostCount(HealthBoostKind.OVERCHARGE_CELL)

            Result.success(
                InventoryCategoryCounts(
                    equipment = eqCount,
                    weapons = armory.ownedWeaponsList().size,
                    upgradeMaterials = matServerCount + moduleExtras,
                    resources = resCount,
                    consumables = maxOf(conServerCount, reserveConsumables),
                    collectibles = colCount
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.LIST, colPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    /**
     * Loads all inventory items via cursor-based pagination and losslessly migrates any legacy
     * parent-document gear/supply items into `/users/{userId}/inventory_items/{itemId}`.
     * Never truncates items regardless of total count.
     */
    suspend fun loadFullInventoryAndMigrate(
        profile: UserPlayerProfile,
        batchPageSize: Int = 200
    ): Result<UserPlayerProfile> {
        val userId = requireUserId()
        if (profile.userId != userId) {
            return Result.failure(SecurityException("Session mismatch during inventory migration."))
        }
        val colPath = "users/$userId/inventory_items"
        return try {
            val cloudDocs = mutableListOf<InventoryItemInstance>()
            var cursor: DocumentSnapshot? = null
            do {
                var query = inventoryItemsColRef(userId)
                    .orderBy(com.google.firebase.firestore.FieldPath.documentId())
                    .limit(batchPageSize.toLong())
                if (cursor != null) {
                    query = query.startAfter(cursor)
                }
                val snap = query.get().await()
                val docs = snap.documents
                for (doc in docs) {
                    parseInventoryItemSnapshot(doc)?.let { cloudDocs += it }
                }
                cursor = docs.lastOrNull()
            } while (docs.size >= batchPageSize)

            val cloudById = cloudDocs.associateBy { it.id }
            val legacyGear = GearCatalog.migrateLegacyToInstances(
                legacyInventory = profile.gearInventory,
                legacyEquipped = profile.equippedGear,
                existingItems = profile.gearItems,
                existingEquippedIds = profile.equippedGearIds
            ).first

            val missingToCreate = mutableListOf<InventoryItemInstance>()
            for (g in legacyGear) {
                if (g.id !in cloudById) {
                    missingToCreate += InventoryCatalog.fromGearItem(g)
                }
            }
            for (v in profile.vaultItems) {
                if (v.id !in cloudById) {
                    missingToCreate += v
                }
            }

            if (missingToCreate.isNotEmpty()) {
                for (chunk in missingToCreate.chunked(350)) {
                    val batch = firestore.batch()
                    for (entry in chunk) {
                        batch.set(
                            inventoryItemDocRef(userId, entry.id),
                            encodeInventoryItemMap(userId, entry)
                        )
                    }
                    batch.commit().await()
                }
            }

            val mergedById = LinkedHashMap<String, InventoryItemInstance>()
            for (item in cloudDocs) mergedById[item.id] = item
            for (item in missingToCreate) mergedById.putIfAbsent(item.id, item)

            val allMerged = mergedById.values.toList()
            val mergedGear = allMerged.mapNotNull { it.toGearItemInstanceOrNull() }
            val mergedVault = allMerged.filter { it.category != InventoryCategory.EQUIPMENT }
            val mergedLocked = allMerged.filter { it.isLocked }.map { it.id }.toSet()

            if (!profile.vaultInventoryMigrated) {
                runCatching {
                    userDocRef(userId).update(
                        mapOf(
                            "vaultInventoryMigrated" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val syncedCounts = GearCatalog.countsFromInstances(mergedGear)
            val finalCounts = profile.gearInventory.toMutableMap().apply {
                for ((k, cnt) in syncedCounts) put(k, maxOf(this[k] ?: 0, cnt))
            }

            Result.success(
                profile.copy(
                    gearItems = mergedGear.ifEmpty { profile.gearItems },
                    gearInventory = finalCounts,
                    vaultItems = mergedVault,
                    vaultInventoryMigrated = true,
                    lockedItemIds = profile.lockedItemIds + mergedLocked
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.LIST, colPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun commitMissionReward(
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
        val userId = requireUserId()
        if (current.userId != userId) {
            return Result.failure(SecurityException("Session mismatch during reward commit."))
        }
        val safeCreditDelta = creditDelta.coerceIn(0, MAX_REWARD_CREDIT_DELTA)
        val safeXpDelta = xpDelta.coerceIn(0, ProgressionSystem.MAX_REWARD_XP_DELTA)
        val safeGemDelta = gemDelta.coerceIn(0, ProgressionSystem.MAX_REWARD_GEMS_DELTA)
        val safeStars = starsEarned.coerceIn(0, 3)
        val safeStageIdx = stageGlobalIndex.coerceIn(0, current.unlockedGlobalStage.coerceIn(0, CampaignData.TOTAL_STAGES - 1))
        val safeBestWave = bestWaveCandidate.coerceIn(1, CampaignData.TOTAL_STAGES)
        val nextCredits = (current.credits + safeCreditDelta).coerceAtMost(ProgressionSystem.MAX_CREDITS)
        val actualDelta = (nextCredits - current.credits).coerceAtLeast(0)
        val nextGems = (current.gems + safeGemDelta).coerceAtMost(ProgressionSystem.MAX_GEMS)
        val actualGemDelta = (nextGems - current.gems).coerceAtLeast(0)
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
        val encodedStars = nextStars.entries.associate { it.key.toString() to it.value }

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
        val createdGearDrops = mutableListOf<GearItemInstance>()
        val safeItemDrops = gearItemDrops.filter { it.rarity == GearRarity.COMMON }.take(20)
        if (safeItemDrops.isNotEmpty()) {
            createdGearDrops += safeItemDrops
            existingItems += safeItemDrops
        } else if (cleanDrops.isNotEmpty()) {
            val favored = ProgressionSystem.favoredSetForChapter(CampaignData.getStage(safeStageIdx).chapterIndex)
            val nowMs = System.currentTimeMillis()
            for ((k, cnt) in cleanDrops) {
                val parsed = GearCatalog.parseItemKey(k) ?: continue
                repeat(cnt) {
                    val dropped = GearItemInstance(
                        id = GearCatalog.newInstanceId("drp"),
                        slot = parsed.first,
                        rarity = parsed.second,
                        level = 1,
                        setId = favored,
                        createdAtMs = nowMs
                    )
                    createdGearDrops += dropped
                    existingItems += dropped
                }
            }
        }
        val safeSupplyDrops = supplyItemDrops
            .filter {
                it.category == InventoryCategory.UPGRADE_MATERIALS ||
                    it.category == InventoryCategory.RESOURCES ||
                    it.category == InventoryCategory.COLLECTIBLES
            }
            .take(15)
        val nextVaultItems = current.vaultItems + safeSupplyDrops
        val nextGearInv = GearCatalog.normalizeInventoryMap(current.gearInventory).toMutableMap()
        for ((k, cnt) in cleanDrops) {
            nextGearInv[k] = (nextGearInv[k] ?: 0) + cnt
        }
        for ((k, cnt) in GearCatalog.countsFromInstances(existingItems)) {
            nextGearInv[k] = maxOf(nextGearInv[k] ?: 0, cnt)
        }

        val nextBestScore = maxOf(current.bestScore, score.coerceIn(0, 50_000_000))
        val nextBestWave = maxOf(current.bestWave, safeBestWave)
        val safePlaytimeDelta = playtimeDeltaSeconds.coerceIn(0L, 7200L)
        val nextPlaytime = (current.totalPlaytimeSeconds + safePlaytimeDelta).coerceIn(0L, 36_000_000L)
        val safeWinDelta = winDelta.coerceIn(0, 1)
        val safeLossDelta = lossDelta.coerceIn(0, 1)
        val nextWins = (current.totalWins + safeWinDelta).coerceIn(0, 1_000_000)
        val nextLosses = (current.totalLosses + safeLossDelta).coerceIn(0, 1_000_000)
        val txnId = generateTxnId("rwd")
        val docPath = "users/$userId"

        return try {
            val batch = firestore.batch()
            val profileUpdates = hashMapOf<String, Any>(
                "credits" to nextCredits,
                "gems" to nextGems,
                "totalLifetimeXp" to nextTotalXp,
                "totalLevelsGained" to nextLevelsGained,
                "unlockedGlobalStage" to nextUnlocked,
                "stageStars" to encodedStars,
                "bestScore" to nextBestScore,
                "bestWave" to nextBestWave,
                "totalPlaytimeSeconds" to nextPlaytime,
                "totalWins" to nextWins,
                "totalLosses" to nextLosses,
                "reserveMedPacks" to nextMed,
                "nanoArmorBoosts" to nextNano,
                "overchargeCells" to nextOvercharge,
                "lastRewardTxnId" to txnId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanDrops.isNotEmpty() || safeItemDrops.isNotEmpty()) {
                profileUpdates["gearInventory"] = nextGearInv
                profileUpdates["gearItems"] = encodeGearItems(
                    items = existingItems,
                    equippedIds = current.equippedGearIds
                )
            }
            val ledgerPayload = hashMapOf<String, Any>(
                "userId" to userId,
                "stageGlobalIndex" to safeStageIdx,
                "creditDelta" to actualDelta,
                "xpDelta" to xpOutcome.xpAwarded,
                "gemDelta" to actualGemDelta,
                "starsEarned" to safeStars,
                "score" to score.coerceIn(0, 50_000_000),
                "reason" to reason.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (cleanDrops.isNotEmpty()) {
                ledgerPayload["gearDrops"] = cleanDrops
            }
            batch.update(userDocRef(userId), profileUpdates)
            batch.set(rewardLedgerRef(userId, txnId), ledgerPayload)
            for (dropped in createdGearDrops) {
                batch.set(
                    inventoryItemDocRef(userId, dropped.id),
                    encodeInventoryItemMap(userId, InventoryCatalog.fromGearItem(dropped))
                )
            }
            for (supply in safeSupplyDrops) {
                batch.set(
                    inventoryItemDocRef(userId, supply.id),
                    encodeInventoryItemMap(userId, supply)
                )
            }
            batch.commit().await()

            Result.success(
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun commitStorePurchase(
        current: UserPlayerProfile,
        actionType: ArmoryActionType,
        itemKey: String,
        cost: Int,
        updatedArmory: ArmoryState,
        newLevelOrCount: Int
    ): Result<UserPlayerProfile> {
        val userId = requireUserId()
        if (current.userId != userId) {
            return Result.failure(SecurityException("Session mismatch during store purchase."))
        }
        val safeCost = cost.coerceIn(45, 1500)
        if (current.credits < safeCost) {
            return Result.failure(IllegalStateException("Insufficient credits."))
        }
        val txnId = generateTxnId("arm")
        val docPath = "users/$userId"
        val nextCredits = current.credits - safeCost

        val finalArmory = updatedArmory.copy(credits = nextCredits)

        return try {
            val batch = firestore.batch()
            val profileUpdates = hashMapOf<String, Any>(
                "credits" to nextCredits,
                "unlockedWeapons" to finalArmory.unlockedWeapons.toList().sorted(),
                "equippedWeapon" to finalArmory.equippedWeapon.name,
                "weaponLevels" to finalArmory.weaponLevels,
                "armorLevels" to finalArmory.armorLevels,
                "permanentBoostLevels" to finalArmory.permanentBoostLevels,
                "reserveMedPacks" to finalArmory.reserveMedPacks,
                "nanoArmorBoosts" to finalArmory.nanoArmorBoosts,
                "overchargeCells" to finalArmory.overchargeCells,
                "lastPurchaseTxnId" to txnId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (actionType == ArmoryActionType.BUY_GEAR) {
                profileUpdates["gearInventory"] = finalArmory.normalizedGearInventory()
                profileUpdates["gearItems"] = encodeGearItems(
                    items = finalArmory.gearItems,
                    equippedIds = finalArmory.equippedGearIds
                )
                val prevIds = current.gearItems.map { it.id }.toSet()
                val added = finalArmory.gearItems.filter { it.id !in prevIds }
                for (newPiece in added) {
                    batch.set(
                        inventoryItemDocRef(userId, newPiece.id),
                        encodeInventoryItemMap(userId, InventoryCatalog.fromGearItem(newPiece))
                    )
                }
            }
            val ledgerPayload = hashMapOf<String, Any>(
                "userId" to userId,
                "actionType" to actionType.name,
                "itemKey" to itemKey,
                "cost" to safeCost,
                "newLevelOrCount" to newLevelOrCount.coerceIn(1, 40),
                "createdAt" to FieldValue.serverTimestamp()
            )
            batch.update(userDocRef(userId), profileUpdates)
            batch.set(armoryLedgerRef(userId, txnId), ledgerPayload)
            batch.commit().await()

            Result.success(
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
                    gearInventory = finalArmory.normalizedGearInventory(),
                    gearItems = finalArmory.gearItems,
                    lastPurchaseTxnId = txnId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun commitGearUpgrade(
        current: UserPlayerProfile,
        itemId: String
    ): Result<UserPlayerProfile> {
        val userId = requireUserId()
        if (current.userId != userId) {
            return Result.failure(SecurityException("Session mismatch during gear upgrade."))
        }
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
        val nextCredits = current.credits - quote.creditCost
        val nextGems = current.gems - quote.gemCost
        val txnId = generateTxnId("ug")
        val docPath = "users/$userId"

        return try {
            val batch = firestore.batch()
            val profileUpdates = hashMapOf<String, Any>(
                "credits" to nextCredits,
                "gems" to nextGems,
                "gearItems" to encodeGearItems(
                    items = nextItems,
                    equippedIds = current.equippedGearIds,
                    priorityIds = setOf(upgradedItem.id)
                ),
                "lastPurchaseTxnId" to txnId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ledgerPayload = hashMapOf<String, Any>(
                "userId" to userId,
                "actionType" to ArmoryActionType.UPGRADE_GEAR.name,
                "itemKey" to GearCatalog.itemKey(target.slot, target.rarity),
                "cost" to quote.creditCost,
                "gemCost" to quote.gemCost,
                "newLevelOrCount" to quote.nextLevel,
                "createdAt" to FieldValue.serverTimestamp()
            )
            batch.update(userDocRef(userId), profileUpdates)
            batch.set(armoryLedgerRef(userId, txnId), ledgerPayload)
            batch.set(
                inventoryItemDocRef(userId, upgradedItem.id),
                encodeInventoryItemMap(userId, InventoryCatalog.fromGearItem(upgradedItem))
            )
            batch.commit().await()

            Result.success(
                current.copy(
                    credits = nextCredits,
                    gems = nextGems,
                    gearItems = nextItems,
                    lastPurchaseTxnId = txnId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun commitSetSupplyCrate(
        current: UserPlayerProfile,
        setId: GearSetId,
        slot: GearSlot,
        rarity: GearRarity,
        gemCost: Int
    ): Result<UserPlayerProfile> {
        val userId = requireUserId()
        if (current.userId != userId) {
            return Result.failure(SecurityException("Session mismatch during crate purchase."))
        }
        val safeGemCost = gemCost.coerceIn(1, 500)
        if (current.gems < safeGemCost) {
            return Result.failure(IllegalStateException("Insufficient Gems."))
        }
        val armory = current.toArmoryState()
        val newItem = GearItemInstance(
            id = GearCatalog.newInstanceId("crt"),
            slot = slot,
            rarity = rarity,
            level = 1,
            setId = setId,
            createdAtMs = System.currentTimeMillis()
        )
        val nextItems = armory.resolvedGearItems() + newItem
        val nextInv = armory.normalizedGearInventory().toMutableMap()
        val key = GearCatalog.itemKey(slot, rarity)
        nextInv[key] = (nextInv[key] ?: 0) + 1
        val nextGems = current.gems - safeGemCost
        val txnId = generateTxnId("crt")
        val docPath = "users/$userId"

        return try {
            val batch = firestore.batch()
            val profileUpdates = hashMapOf<String, Any>(
                "gems" to nextGems,
                "gearInventory" to nextInv,
                "gearItems" to encodeGearItems(
                    items = nextItems,
                    equippedIds = current.equippedGearIds,
                    priorityIds = setOf(newItem.id)
                ),
                "lastPurchaseTxnId" to txnId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ledgerPayload = hashMapOf<String, Any>(
                "userId" to userId,
                "actionType" to ArmoryActionType.BUY_SET_CRATE.name,
                "itemKey" to "${setId.name}_${key}",
                "cost" to 0,
                "gemCost" to safeGemCost,
                "newLevelOrCount" to 1,
                "createdAt" to FieldValue.serverTimestamp()
            )
            batch.update(userDocRef(userId), profileUpdates)
            batch.set(armoryLedgerRef(userId, txnId), ledgerPayload)
            batch.set(
                inventoryItemDocRef(userId, newItem.id),
                encodeInventoryItemMap(userId, InventoryCatalog.fromGearItem(newItem))
            )
            batch.commit().await()

            Result.success(
                current.copy(
                    gems = nextGems,
                    gearInventory = nextInv,
                    gearItems = nextItems,
                    lastPurchaseTxnId = txnId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun commitChapterMilestone(
        current: UserPlayerProfile,
        chapterIndex: Int
    ): Result<UserPlayerProfile> {
        val userId = requireUserId()
        if (current.userId != userId) {
            return Result.failure(SecurityException("Session mismatch during milestone claim."))
        }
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
        val txnId = generateTxnId("mst")
        val docPath = "users/$userId"

        return try {
            val batch = firestore.batch()
            val profileUpdates = hashMapOf<String, Any>(
                "credits" to nextCredits,
                "gems" to nextGems,
                "totalLifetimeXp" to xpOutcome.state.totalLifetimeXp,
                "totalLevelsGained" to xpOutcome.state.totalLevelsGained,
                "claimedChapterMilestones" to nextMilestones.sorted(),
                "lastRewardTxnId" to txnId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ledgerPayload = hashMapOf<String, Any>(
                "userId" to userId,
                "stageGlobalIndex" to (CampaignData.getChapter(chapterIndex).stages.firstOrNull()?.globalIndex ?: 0),
                "creditDelta" to (nextCredits - current.credits).coerceAtLeast(0),
                "xpDelta" to xpOutcome.xpAwarded,
                "gemDelta" to (nextGems - current.gems).coerceAtLeast(0),
                "starsEarned" to 3,
                "score" to 0,
                "reason" to RewardReason.CHAPTER_MILESTONE.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            batch.update(userDocRef(userId), profileUpdates)
            batch.set(rewardLedgerRef(userId, txnId), ledgerPayload)
            batch.commit().await()

            Result.success(
                current.copy(
                    credits = nextCredits,
                    gems = nextGems,
                    totalLifetimeXp = xpOutcome.state.totalLifetimeXp,
                    totalLevelsGained = xpOutcome.state.totalLevelsGained,
                    claimedChapterMilestones = nextMilestones,
                    lastRewardTxnId = txnId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun commitEquipOrConsume(
        current: UserPlayerProfile,
        equippedWeapon: WeaponType,
        equippedGear: Map<GearSlot, GearRarity> = current.equippedGear,
        equippedGearIds: Map<GearSlot, String> = current.equippedGearIds,
        reserveMedPacks: Int,
        nanoArmorBoosts: Int,
        overchargeCells: Int
    ): Result<UserPlayerProfile> {
        val userId = requireUserId()
        if (current.userId != userId) {
            return Result.failure(SecurityException("Session mismatch during equipment update."))
        }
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
        val docPath = "users/$userId"

        return try {
            val updates = hashMapOf<String, Any>(
                "equippedWeapon" to safeWeapon.name,
                "reserveMedPacks" to nextMed,
                "nanoArmorBoosts" to nextNano,
                "overchargeCells" to nextOvercharge,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanEquippedGear != current.equippedGear) {
                updates["equippedGear"] = encodeEquippedGearMap(cleanEquippedGear)
            }
            if (cleanEqIds != current.equippedGearIds) {
                updates["equippedGearIds"] = encodeEquippedGearIds(cleanEqIds)
            }
            userDocRef(userId).update(updates).await()

            Result.success(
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun commitGearCombine(
        current: UserPlayerProfile,
        slot: GearSlot,
        sourceRarity: GearRarity,
        itemIdsToConsume: List<String>? = null
    ): Result<UserPlayerProfile> {
        val userId = requireUserId()
        if (current.userId != userId) {
            return Result.failure(SecurityException("Session mismatch during gear combination."))
        }
        val targetRarity = sourceRarity.nextTier()
            ?: return Result.failure(IllegalArgumentException("Equipment is already at maximum rarity."))
        val armory = current.toArmoryState()
        val items = armory.resolvedGearItems()
        val eqIds = armory.resolvedEquippedGearIds()
        val instanceResult = if (!itemIdsToConsume.isNullOrEmpty()) {
            GearCatalog.combineInstances(items, eqIds, itemIdsToConsume)
        } else {
            GearCatalog.combineBySlotRarity(items, eqIds, slot, sourceRarity)
        } ?: return Result.failure(IllegalStateException("Requires 3 identical ${sourceRarity.label} ${slot.displayName} items to combine."))

        val nextItems = instanceResult.updatedItems
        val nextEqIds = instanceResult.updatedEquippedIds
        val nextGearInv = GearCatalog.countsFromInstances(nextItems)
        val nextEquippedGear = buildMap {
            for ((s, id) in nextEqIds) {
                nextItems.firstOrNull { it.id == id && it.slot == s }?.let { put(s, it.rarity) }
            }
        }
        val txnId = generateTxnId("crf")
        val docPath = "users/$userId"

        return try {
            val batch = firestore.batch()
            val profileUpdates = hashMapOf<String, Any>(
                "gearInventory" to nextGearInv,
                "gearItems" to encodeGearItems(
                    items = nextItems,
                    equippedIds = nextEqIds,
                    priorityIds = setOf(instanceResult.craftedItem.id)
                ),
                "equippedGear" to encodeEquippedGearMap(nextEquippedGear),
                "equippedGearIds" to encodeEquippedGearIds(nextEqIds),
                "lastCraftTxnId" to txnId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ledgerPayload = hashMapOf<String, Any>(
                "userId" to userId,
                "slot" to slot.name,
                "sourceRarity" to sourceRarity.name,
                "targetRarity" to targetRarity.name,
                "preservedLevel" to instanceResult.preservedLevel,
                "craftedSetId" to instanceResult.craftedItem.setId.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            batch.update(userDocRef(userId), profileUpdates)
            batch.set(craftLedgerRef(userId, txnId), ledgerPayload)
            for (consumedId in instanceResult.consumedIds) {
                batch.delete(inventoryItemDocRef(userId, consumedId))
            }
            batch.set(
                inventoryItemDocRef(userId, instanceResult.craftedItem.id),
                encodeInventoryItemMap(userId, InventoryCatalog.fromGearItem(instanceResult.craftedItem))
            )
            batch.commit().await()

            Result.success(
                current.copy(
                    gearInventory = nextGearInv,
                    gearItems = nextItems,
                    equippedGear = nextEquippedGear,
                    equippedGearIds = nextEqIds,
                    lastCraftTxnId = txnId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun commitSetItemsLockState(
        current: UserPlayerProfile,
        itemIds: Collection<String>,
        locked: Boolean
    ): Result<UserPlayerProfile> {
        val userId = requireUserId()
        if (current.userId != userId) {
            return Result.failure(SecurityException("Session mismatch during lock toggle."))
        }
        val targetSet = itemIds.toSet()
        if (targetSet.isEmpty()) return Result.success(current)

        val armory = current.toArmoryState()
        val resolvedGear = armory.resolvedGearItems()
        val updatedGear = resolvedGear.map { item ->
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

        val touchedItems = buildList {
            updatedGear.filter { it.id in targetSet }.forEach { add(InventoryCatalog.fromGearItem(it)) }
            updatedVault.filter { it.id in targetSet }.forEach { add(it) }
        }
        val docPath = "users/$userId/inventory_items"

        return try {
            for (chunk in touchedItems.chunked(350)) {
                val batch = firestore.batch()
                for (entry in chunk) {
                    batch.set(
                        inventoryItemDocRef(userId, entry.id),
                        encodeInventoryItemMap(userId, entry)
                    )
                }
                batch.commit().await()
            }
            Result.success(
                current.copy(
                    gearItems = updatedGear,
                    vaultItems = updatedVault,
                    lockedItemIds = nextLockedIds
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun commitDismantleItems(
        current: UserPlayerProfile,
        itemIds: Collection<String>
    ): Result<Pair<UserPlayerProfile, DismantleBatchPreview>> {
        val userId = requireUserId()
        if (current.userId != userId) {
            return Result.failure(SecurityException("Session mismatch during dismantle."))
        }
        val armory = current.toArmoryState()
        val resolvedGear = armory.resolvedGearItems()
        val equippedIds = armory.resolvedEquippedGearIds()
        val gearPreview = InventoryCatalog.previewGearDismantle(
            allGear = resolvedGear,
            equippedIds = equippedIds,
            selectedIds = itemIds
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
        val actualCreditDelta = (nextCredits - current.credits).coerceAtLeast(0)
        val txnId = generateTxnId("slv")
        val docPath = "users/$userId"

        return try {
            val batch = firestore.batch()
            val profileUpdates = hashMapOf<String, Any>(
                "credits" to nextCredits,
                "gearInventory" to nextGearInv,
                "gearItems" to encodeGearItems(
                    items = nextGear,
                    equippedIds = current.equippedGearIds
                ),
                "lastSalvageTxnId" to txnId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ledgerPayload = hashMapOf<String, Any>(
                "userId" to userId,
                "creditDelta" to actualCreditDelta,
                "salvagedCount" to allEligibleIds.size.coerceIn(1, 200),
                "createdAt" to FieldValue.serverTimestamp()
            )
            batch.update(userDocRef(userId), profileUpdates)
            batch.set(salvageLedgerRef(userId, txnId), ledgerPayload)
            for (delId in allEligibleIds.take(150)) {
                batch.delete(inventoryItemDocRef(userId, delId))
            }
            for (yielded in combinedPreview.yieldedItems.take(150)) {
                batch.set(
                    inventoryItemDocRef(userId, yielded.id),
                    encodeInventoryItemMap(userId, yielded)
                )
            }
            batch.commit().await()

            Result.success(
                current.copy(
                    credits = nextCredits,
                    gearInventory = nextGearInv,
                    gearItems = nextGear,
                    vaultItems = nextVault
                ) to combinedPreview
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun commitSettings(
        current: UserPlayerProfile,
        settings: ClientUiSettings
    ): Result<UserPlayerProfile> {
        val userId = requireUserId()
        if (current.userId != userId) {
            return Result.failure(SecurityException("Session mismatch during settings sync."))
        }
        val safeChapter = settings.lastSelectedChapter.coerceIn(0, CampaignData.CHAPTER_COUNT - 1)
        val safeSettings = settings.copy(lastSelectedChapter = safeChapter)
        val docPath = "users/$userId"
        return try {
            userDocRef(userId).update(
                mapOf(
                    "settings" to encodeSettingsMap(safeSettings),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(current.copy(settings = safeSettings))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    private fun encodeSettingsMap(settings: ClientUiSettings): Map<String, Any> = mapOf(
        "soundEnabled" to settings.soundEnabled,
        "difficulty" to settings.difficulty.name,
        "movementMode" to settings.movementMode.name,
        "shootingMode" to settings.shootingMode.name,
        "lastSelectedChapter" to settings.lastSelectedChapter.coerceIn(0, CampaignData.CHAPTER_COUNT - 1)
    )

    private fun parseSnapshot(snapshot: DocumentSnapshot, expectedUserId: String): UserPlayerProfile? {
        val data = snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val uid = (data["userId"] as? String)?.takeIf { it.isNotBlank() } ?: expectedUserId
        val playerId = (data["playerId"] as? String)?.takeIf { PlayerIdGenerator.isValidFormat(it) } ?: ""

        val credits = ((data["credits"] as? Number)?.toInt() ?: ProgressionSystem.STARTING_CREDITS).coerceIn(0, ProgressionSystem.MAX_CREDITS)
        val gems = ((data["gems"] as? Number)?.toInt() ?: ProgressionSystem.STARTING_GEMS).coerceIn(0, ProgressionSystem.MAX_GEMS)
        val totalLifetimeXp = ((data["totalLifetimeXp"] as? Number)?.toLong() ?: 0L).coerceIn(0L, ProgressionSystem.MAX_LIFETIME_XP)
        val totalLevelsGained = ((data["totalLevelsGained"] as? Number)?.toInt() ?: 0).coerceAtLeast(0)
        val claimedMilestones = (data["claimedChapterMilestones"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?.filter { it in 0 until CampaignData.CHAPTER_COUNT }
            ?.toSet()
            .orEmpty()
        val validWeaponNames = WeaponType.entries.map { it.name }.toSet()

        val unlockedRaw = (data["unlockedWeapons"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it in validWeaponNames }
            ?.toSet()
            .orEmpty() + WeaponType.PISTOL.name

        val equippedName = data["equippedWeapon"] as? String
        val equipped = WeaponType.entries.firstOrNull {
            it.name == equippedName && unlockedRaw.contains(it.name)
        } ?: WeaponType.PISTOL

        val weaponLevels = parseIntMap(data["weaponLevels"], min = 1, max = ArmoryState.MAX_WEAPON_LEVEL)
            .filterKeys { it in validWeaponNames }
            .toMutableMap()
        if (!weaponLevels.containsKey(WeaponType.PISTOL.name)) {
            weaponLevels[WeaponType.PISTOL.name] = 1
        }

        val validArmorKeys = ArmorUpgradeKind.entries.map { it.name }.toSet()
        val armorLevels = parseIntMap(data["armorLevels"], min = 0, max = 5)
            .filterKeys { it in validArmorKeys }

        val validBoostKeys = HealthBoostKind.entries.filter { it.isPermanent }.map { it.name }.toSet()
        val boostLevels = parseIntMap(data["permanentBoostLevels"], min = 0, max = 5)
            .filterKeys { it in validBoostKeys }

        val rawStars = (data["stageStars"] as? Map<*, *>).orEmpty()
        val stageStars = buildMap {
            for ((k, v) in rawStars) {
                val stageIdx = (k as? String)?.toIntOrNull()
                val stars = (v as? Number)?.toInt()
                if (stageIdx != null && stageIdx in 0 until CampaignData.TOTAL_STAGES && stars != null && stars in 1..3) {
                    put(stageIdx, stars)
                }
            }
        }

        val rawGearInv = parseIntMap(data["gearInventory"], min = 0, max = Int.MAX_VALUE)
        val gearInventory = GearCatalog.normalizeInventoryMap(rawGearInv)
        val equippedGear = parseEquippedGearMap(data["equippedGear"], gearInventory)
        val rawGearItems = parseGearItems(data["gearItems"])
        val rawEquippedIds = parseEquippedGearIds(data["equippedGearIds"])
        val (gearItems, equippedGearIds) = if (rawGearItems.isNotEmpty() || gearInventory.isNotEmpty()) {
            GearCatalog.migrateLegacyToInstances(
                legacyInventory = gearInventory,
                legacyEquipped = equippedGear,
                existingItems = rawGearItems,
                existingEquippedIds = rawEquippedIds
            )
        } else {
            emptyList<GearItemInstance>() to emptyMap()
        }

        val parsedSettings = parseSettingsMap(data["settings"])

        return UserPlayerProfile(
            userId = uid,
            playerId = playerId,
            credits = credits,
            gems = gems,
            totalLifetimeXp = totalLifetimeXp,
            totalLevelsGained = totalLevelsGained,
            claimedChapterMilestones = claimedMilestones,
            unlockedWeapons = unlockedRaw,
            equippedWeapon = equipped,
            weaponLevels = weaponLevels,
            armorLevels = armorLevels,
            permanentBoostLevels = boostLevels,
            reserveMedPacks = ((data["reserveMedPacks"] as? Number)?.toInt() ?: 0).coerceIn(0, 5),
            nanoArmorBoosts = ((data["nanoArmorBoosts"] as? Number)?.toInt() ?: 0).coerceIn(0, 5),
            overchargeCells = ((data["overchargeCells"] as? Number)?.toInt() ?: 0).coerceIn(0, 5),
            gearInventory = gearInventory,
            equippedGear = equippedGear,
            gearItems = gearItems,
            equippedGearIds = equippedGearIds,
            vaultInventoryMigrated = (data["vaultInventoryMigrated"] as? Boolean) ?: false,
            unlockedGlobalStage = ((data["unlockedGlobalStage"] as? Number)?.toInt() ?: 0)
                .coerceIn(0, CampaignData.TOTAL_STAGES - 1),
            stageStars = stageStars,
            bestScore = ((data["bestScore"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            bestWave = ((data["bestWave"] as? Number)?.toInt() ?: 1).coerceIn(1, CampaignData.TOTAL_STAGES),
            totalPlaytimeSeconds = ((data["totalPlaytimeSeconds"] as? Number)?.toLong() ?: 0L).coerceIn(0L, 36_000_000L),
            totalWins = ((data["totalWins"] as? Number)?.toInt() ?: 0).coerceIn(0, 1_000_000),
            totalLosses = ((data["totalLosses"] as? Number)?.toInt() ?: 0).coerceIn(0, 1_000_000),
            settings = parsedSettings,
            lastRewardTxnId = (data["lastRewardTxnId"] as? String)?.takeIf { it.isNotBlank() } ?: "NONE",
            lastPurchaseTxnId = (data["lastPurchaseTxnId"] as? String)?.takeIf { it.isNotBlank() } ?: "NONE",
            lastCraftTxnId = (data["lastCraftTxnId"] as? String)?.takeIf { it.isNotBlank() } ?: "NONE"
        )
    }

    private fun encodeEquippedGearMap(map: Map<GearSlot, GearRarity>): Map<String, String> =
        map.entries.associate { it.key.name to it.value.name }

    private fun encodeEquippedGearIds(map: Map<GearSlot, String>): Map<String, String> =
        map.entries.associate { it.key.name to it.value }

    /**
     * Keeps the parent document `gearItems` field within safe document size bounds (<= 250)
     * by prioritizing equipped and recently modified items, while 100% of items are persisted
     * losslessly in `/users/{userId}/inventory_items/{itemId}`.
     */
    private fun encodeGearItems(
        items: List<GearItemInstance>,
        equippedIds: Map<GearSlot, String> = emptyMap(),
        priorityIds: Set<String> = emptySet()
    ): List<Map<String, Any>> {
        val equippedSet = equippedIds.values.toSet()
        val ordered = if (items.size <= 250) {
            items
        } else {
            val top = items.filter { it.id in equippedSet || it.id in priorityIds }
            val rest = items.filterNot { it.id in equippedSet || it.id in priorityIds }
            (top + rest).take(250)
        }
        return ordered.map { item ->
            mapOf(
                "id" to item.id,
                "slot" to item.slot.name,
                "rarity" to item.rarity.name,
                "level" to item.safeLevel,
                "setId" to item.setId.name,
                "isLocked" to item.isLocked,
                "createdAtMs" to item.createdAtMs
            )
        }
    }

    private fun encodeInventoryItemMap(userId: String, item: InventoryItemInstance): Map<String, Any> = buildMap {
        put("userId", userId)
        put("id", item.id)
        put("category", item.category.name)
        put("itemKey", item.itemKey.take(64))
        put("displayName", item.displayName.take(80))
        put("subtitle", item.subtitle.take(160))
        put("rarity", item.rarity.name)
        put("level", item.level.coerceIn(1, 40))
        if (item.slot != null) put("slot", item.slot.name)
        if (item.setId != null) put("setId", item.setId.name)
        put("isLocked", item.isLocked)
        put("createdAtMs", item.createdAtMs.coerceAtLeast(0L))
        put("updatedAt", FieldValue.serverTimestamp())
    }

    private fun parseInventoryItemSnapshot(doc: DocumentSnapshot): InventoryItemInstance? {
        val data = doc.data ?: return null
        val id = (data["id"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: doc.id
        val cat = InventoryCategory.fromStorageName(data["category"] as? String) ?: return null
        val key = (data["itemKey"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val rarity = GearRarity.fromStorageName(data["rarity"] as? String) ?: GearRarity.COMMON
        val level = ((data["level"] as? Number)?.toInt() ?: 1).coerceIn(1, 40)
        val slot = GearSlot.fromStorageName(data["slot"] as? String)
        val setId = (data["setId"] as? String)?.let { GearSetId.fromStorageName(it) }
        val isLocked = (data["isLocked"] as? Boolean) ?: false
        val createdAtMs = ((data["createdAtMs"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
        val def = InventorySupplyDef.fromKey(key)
        val name = (data["displayName"] as? String)?.takeIf { it.isNotBlank() }
            ?: def?.displayName
            ?: key
        val sub = (data["subtitle"] as? String)?.takeIf { it.isNotBlank() }
            ?: def?.subtitle.orEmpty()
        return InventoryItemInstance(
            id = id,
            category = cat,
            itemKey = key,
            displayName = name,
            subtitle = sub,
            rarity = rarity,
            level = level,
            slot = slot,
            setId = setId,
            weaponType = if (cat == InventoryCategory.WEAPONS) {
                WeaponType.entries.firstOrNull { it.name == key }
            } else null,
            boostKind = if (cat == InventoryCategory.CONSUMABLES) {
                HealthBoostKind.entries.firstOrNull { it.name == key }
            } else null,
            isLocked = isLocked,
            createdAtMs = createdAtMs
        )
    }

    private fun parseGearItems(raw: Any?): List<GearItemInstance> {
        val list = raw as? List<*> ?: return emptyList()
        val seen = mutableSetOf<String>()
        return buildList {
            for (entry in list) {
                val m = entry as? Map<*, *> ?: continue
                val id = (m["id"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                if (!seen.add(id)) continue
                val slot = GearSlot.fromStorageName(m["slot"] as? String) ?: continue
                val rarity = GearRarity.fromStorageName(m["rarity"] as? String) ?: continue
                val level = ((m["level"] as? Number)?.toInt() ?: 1).coerceIn(1, rarity.maxItemLevel)
                val setId = GearSetId.fromStorageName(m["setId"] as? String)
                val isLocked = (m["isLocked"] as? Boolean) ?: false
                val createdAtMs = ((m["createdAtMs"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                add(
                    GearItemInstance(
                        id = id,
                        slot = slot,
                        rarity = rarity,
                        level = level,
                        setId = setId,
                        isLocked = isLocked,
                        createdAtMs = createdAtMs
                    )
                )
            }
        }
    }

    private fun parseEquippedGearIds(raw: Any?): Map<GearSlot, String> {
        val map = raw as? Map<*, *> ?: return emptyMap()
        return buildMap {
            for ((k, v) in map) {
                val slot = GearSlot.fromStorageName(k as? String) ?: continue
                val id = (v as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                put(slot, id)
            }
        }
    }

    private fun parseEquippedGearMap(
        raw: Any?,
        inventory: Map<String, Int>
    ): Map<GearSlot, GearRarity> {
        val map = raw as? Map<*, *> ?: return emptyMap()
        return buildMap {
            for ((k, v) in map) {
                val slot = GearSlot.fromStorageName(k as? String)
                val rarity = GearRarity.fromStorageName(v as? String)
                if (slot != null && rarity != null && (inventory[GearCatalog.itemKey(slot, rarity)] ?: 0) >= 1) {
                    put(slot, rarity)
                }
            }
        }
    }

    private fun parseSettingsMap(raw: Any?): ClientUiSettings? {
        val map = raw as? Map<*, *> ?: return null
        val sound = (map["soundEnabled"] as? Boolean) ?: true
        val diff = runCatching { Difficulty.valueOf(map["difficulty"] as? String ?: "") }
            .getOrDefault(Difficulty.VETERAN)
        val move = runCatching { MovementControlMode.valueOf(map["movementMode"] as? String ?: "") }
            .getOrDefault(MovementControlMode.FIXED_JOYSTICK)
        val shoot = runCatching { ShootingControlMode.valueOf(map["shootingMode"] as? String ?: "") }
            .getOrDefault(ShootingControlMode.AUTO)
        val chapter = ((map["lastSelectedChapter"] as? Number)?.toInt() ?: 0)
            .coerceIn(0, CampaignData.CHAPTER_COUNT - 1)
        return ClientUiSettings(
            soundEnabled = sound,
            difficulty = diff,
            lastSelectedChapter = chapter,
            movementMode = move,
            shootingMode = shoot
        )
    }

    private fun parseIntMap(raw: Any?, min: Int, max: Int): Map<String, Int> {
        val map = raw as? Map<*, *> ?: return emptyMap()
        return buildMap {
            for ((k, v) in map) {
                val key = k as? String
                val value = (v as? Number)?.toInt()
                if (!key.isNullOrBlank() && value != null) {
                    put(key, value.coerceIn(min, max))
                }
            }
        }
    }

    private fun generateTxnId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(18)}"

    companion object {
        const val MAX_REWARD_CREDIT_DELTA = 12_000
    }
}
