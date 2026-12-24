package com.example.game

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

/**
 * Strict isolation boundary between live production accounts and Local Development Sandbox saves.
 */
enum class SaveScope(val folderName: String) {
    PRODUCTION_ACCOUNT("prod"),
    SANDBOX_ISOLATED("sandbox")
}

@Immutable
data class CampaignSaveSection(
    val unlockedGlobalStage: Int = 0,
    val stageStars: Map<Int, Int> = emptyMap(),
    val claimedChapterMilestones: Set<Int> = emptySet(),
    val lastSelectedChapter: Int = 0
)

@Immutable
data class ProgressionSaveSection(
    val credits: Int = ProgressionSystem.STARTING_CREDITS,
    val gems: Int = ProgressionSystem.STARTING_GEMS,
    val totalLifetimeXp: Long = 0L,
    val totalLevelsGained: Int = 0,
    val bestScore: Int = 0,
    val bestWave: Int = 1,
    val totalPlaytimeSeconds: Long = 0L,
    val totalWins: Int = 0,
    val totalLosses: Int = 0,
    val lastRewardTxnId: String = "NONE",
    val lastPurchaseTxnId: String = "NONE",
    val lastCraftTxnId: String = "NONE"
)

@Immutable
data class EquipmentSaveSection(
    val unlockedWeapons: Set<String> = setOf(WeaponType.PISTOL.name),
    val equippedWeapon: String = WeaponType.PISTOL.name,
    val weaponLevels: Map<String, Int> = mapOf(WeaponType.PISTOL.name to 1),
    val armorLevels: Map<String, Int> = emptyMap(),
    val permanentBoostLevels: Map<String, Int> = emptyMap(),
    val gearInventory: Map<String, Int> = emptyMap(),
    val equippedGear: Map<String, String> = emptyMap(),
    val gearItems: List<GearItemInstance> = emptyList(),
    val equippedGearIds: Map<String, String> = emptyMap()
)

@Immutable
data class InventorySaveSection(
    val reserveMedPacks: Int = 0,
    val nanoArmorBoosts: Int = 0,
    val overchargeCells: Int = 0,
    val vaultItems: List<InventoryItemInstance> = emptyList(),
    val vaultInventoryMigrated: Boolean = false,
    val lockedItemIds: Set<String> = emptySet()
)

@Immutable
data class SettingsSaveSection(
    val difficulty: String = Difficulty.VETERAN.name,
    val movementMode: String = MovementControlMode.FIXED_JOYSTICK.name,
    val shootingMode: String = ShootingControlMode.AUTO.name,
    val soundEnabled: Boolean = true,
    val graphicsPreset: String = GraphicsPreset.HIGH.name,
    val adaptivePerformanceEnabled: Boolean = true
)

@Immutable
data class LocalSavePayload(
    val userId: String,
    val playerId: String = "",
    val campaign: CampaignSaveSection = CampaignSaveSection(),
    val progression: ProgressionSaveSection = ProgressionSaveSection(),
    val equipment: EquipmentSaveSection = EquipmentSaveSection(),
    val inventory: InventorySaveSection = InventorySaveSection(),
    val settings: SettingsSaveSection = SettingsSaveSection()
)

@Immutable
data class LocalSaveEnvelope(
    val schemaVersion: Int = LocalSaveMigration.CURRENT_SCHEMA_VERSION,
    val scope: SaveScope,
    val accountKey: String,
    val savedAtEpochMs: Long,
    val checksumSha256: String,
    val payload: LocalSavePayload
)

sealed interface LocalSaveLoadResult {
    data class LoadedPrimary(val envelope: LocalSaveEnvelope) : LocalSaveLoadResult
    data class RecoveredFromBackup(val envelope: LocalSaveEnvelope, val primaryError: String) : LocalSaveLoadResult
    data object NotFound : LocalSaveLoadResult
    data class CorruptedUnrecoverable(val reason: String) : LocalSaveLoadResult
}

fun UserPlayerProfile.toLocalSavePayload(
    graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    adaptivePerformanceEnabled: Boolean = true
): LocalSavePayload {
    val ui = settings ?: ClientUiSettings()
    return LocalSavePayload(
        userId = userId,
        playerId = playerId,
        campaign = CampaignSaveSection(
            unlockedGlobalStage = unlockedGlobalStage,
            stageStars = stageStars,
            claimedChapterMilestones = claimedChapterMilestones,
            lastSelectedChapter = ui.lastSelectedChapter
        ),
        progression = ProgressionSaveSection(
            credits = credits,
            gems = gems,
            totalLifetimeXp = totalLifetimeXp,
            totalLevelsGained = totalLevelsGained,
            bestScore = bestScore,
            bestWave = bestWave,
            totalPlaytimeSeconds = totalPlaytimeSeconds,
            totalWins = totalWins,
            totalLosses = totalLosses,
            lastRewardTxnId = lastRewardTxnId,
            lastPurchaseTxnId = lastPurchaseTxnId,
            lastCraftTxnId = lastCraftTxnId
        ),
        equipment = EquipmentSaveSection(
            unlockedWeapons = unlockedWeapons,
            equippedWeapon = equippedWeapon.name,
            weaponLevels = weaponLevels,
            armorLevels = armorLevels,
            permanentBoostLevels = permanentBoostLevels,
            gearInventory = GearCatalog.normalizeInventoryMap(gearInventory),
            equippedGear = equippedGear.map { (slot, rarity) -> slot.name to rarity.name }.toMap(),
            gearItems = gearItems,
            equippedGearIds = equippedGearIds.mapKeys { it.key.name }
        ),
        inventory = InventorySaveSection(
            reserveMedPacks = reserveMedPacks,
            nanoArmorBoosts = nanoArmorBoosts,
            overchargeCells = overchargeCells,
            vaultItems = vaultItems,
            vaultInventoryMigrated = vaultInventoryMigrated,
            lockedItemIds = lockedItemIds
        ),
        settings = SettingsSaveSection(
            difficulty = ui.difficulty.name,
            movementMode = ui.movementMode.name,
            shootingMode = ui.shootingMode.name,
            soundEnabled = ui.soundEnabled,
            graphicsPreset = graphicsPreset.name,
            adaptivePerformanceEnabled = adaptivePerformanceEnabled
        )
    )
}

fun LocalSavePayload.toUserPlayerProfile(): UserPlayerProfile {
    val eqWeapon = runCatching { WeaponType.valueOf(equipment.equippedWeapon) }
        .getOrDefault(WeaponType.PISTOL)
    val eqGear = buildMap<GearSlot, GearRarity> {
        for ((k, v) in equipment.equippedGear) {
            val slot = GearSlot.fromStorageName(k) ?: continue
            val rarity = GearRarity.fromStorageName(v) ?: continue
            put(slot, rarity)
        }
    }
    val eqGearIds = buildMap<GearSlot, String> {
        for ((k, v) in equipment.equippedGearIds) {
            val slot = GearSlot.fromStorageName(k) ?: continue
            if (v.isNotBlank()) put(slot, v)
        }
    }
    val diff = runCatching { Difficulty.valueOf(settings.difficulty) }.getOrDefault(Difficulty.VETERAN)
    val moveMode = runCatching { MovementControlMode.valueOf(settings.movementMode) }
        .getOrDefault(MovementControlMode.FIXED_JOYSTICK)
    val shootMode = runCatching { ShootingControlMode.valueOf(settings.shootingMode) }
        .getOrDefault(ShootingControlMode.AUTO)
    return UserPlayerProfile(
        userId = userId,
        playerId = playerId,
        credits = progression.credits,
        gems = progression.gems,
        totalLifetimeXp = progression.totalLifetimeXp,
        totalLevelsGained = progression.totalLevelsGained,
        claimedChapterMilestones = campaign.claimedChapterMilestones,
        unlockedWeapons = equipment.unlockedWeapons + WeaponType.PISTOL.name,
        equippedWeapon = eqWeapon,
        weaponLevels = equipment.weaponLevels.ifEmpty { mapOf(WeaponType.PISTOL.name to 1) },
        armorLevels = equipment.armorLevels,
        permanentBoostLevels = equipment.permanentBoostLevels,
        reserveMedPacks = inventory.reserveMedPacks,
        nanoArmorBoosts = inventory.nanoArmorBoosts,
        overchargeCells = inventory.overchargeCells,
        gearInventory = GearCatalog.normalizeInventoryMap(equipment.gearInventory),
        equippedGear = eqGear,
        gearItems = equipment.gearItems,
        equippedGearIds = eqGearIds,
        vaultItems = inventory.vaultItems,
        vaultInventoryMigrated = inventory.vaultInventoryMigrated,
        lockedItemIds = inventory.lockedItemIds,
        unlockedGlobalStage = campaign.unlockedGlobalStage,
        stageStars = campaign.stageStars,
        bestScore = progression.bestScore,
        bestWave = progression.bestWave,
        totalPlaytimeSeconds = progression.totalPlaytimeSeconds,
        totalWins = progression.totalWins,
        totalLosses = progression.totalLosses,
        settings = ClientUiSettings(
            soundEnabled = settings.soundEnabled,
            difficulty = diff,
            lastSelectedChapter = campaign.lastSelectedChapter.coerceIn(0, CampaignData.CHAPTER_COUNT - 1),
            movementMode = moveMode,
            shootingMode = shootMode
        ),
        lastRewardTxnId = progression.lastRewardTxnId,
        lastPurchaseTxnId = progression.lastPurchaseTxnId,
        lastCraftTxnId = progression.lastCraftTxnId
    )
}

internal object LocalSaveJsonCodec {
    fun encodePayload(payload: LocalSavePayload): JSONObject = JSONObject().apply {
        put("userId", payload.userId)
        put("playerId", payload.playerId)
        put("campaign", JSONObject().apply {
            put("unlockedGlobalStage", payload.campaign.unlockedGlobalStage)
            put("stageStars", JSONObject().apply {
                payload.campaign.stageStars.toSortedMap().forEach { (k, v) -> put(k.toString(), v) }
            })
            put("claimedChapterMilestones", JSONArray().apply {
                payload.campaign.claimedChapterMilestones.sorted().forEach { put(it) }
            })
            put("lastSelectedChapter", payload.campaign.lastSelectedChapter)
        })
        put("progression", JSONObject().apply {
            put("credits", payload.progression.credits)
            put("gems", payload.progression.gems)
            put("totalLifetimeXp", payload.progression.totalLifetimeXp)
            put("totalLevelsGained", payload.progression.totalLevelsGained)
            put("bestScore", payload.progression.bestScore)
            put("bestWave", payload.progression.bestWave)
            put("totalPlaytimeSeconds", payload.progression.totalPlaytimeSeconds)
            put("totalWins", payload.progression.totalWins)
            put("totalLosses", payload.progression.totalLosses)
            put("lastRewardTxnId", payload.progression.lastRewardTxnId)
            put("lastPurchaseTxnId", payload.progression.lastPurchaseTxnId)
            put("lastCraftTxnId", payload.progression.lastCraftTxnId)
        })
        put("equipment", JSONObject().apply {
            put("unlockedWeapons", JSONArray().apply {
                payload.equipment.unlockedWeapons.sorted().forEach { put(it) }
            })
            put("equippedWeapon", payload.equipment.equippedWeapon)
            put("weaponLevels", encodeIntMap(payload.equipment.weaponLevels))
            put("armorLevels", encodeIntMap(payload.equipment.armorLevels))
            put("permanentBoostLevels", encodeIntMap(payload.equipment.permanentBoostLevels))
            put("gearInventory", encodeIntMap(payload.equipment.gearInventory))
            put("equippedGear", encodeStringMap(payload.equipment.equippedGear))
            put("equippedGearIds", encodeStringMap(payload.equipment.equippedGearIds))
            put("gearItems", JSONArray().apply {
                payload.equipment.gearItems.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("slot", item.slot.name)
                        put("rarity", item.rarity.name)
                        put("level", item.level)
                        put("setId", item.setId.name)
                        put("isLocked", item.isLocked)
                        put("createdAtMs", item.createdAtMs)
                    })
                }
            })
        })
        put("inventory", JSONObject().apply {
            put("reserveMedPacks", payload.inventory.reserveMedPacks)
            put("nanoArmorBoosts", payload.inventory.nanoArmorBoosts)
            put("overchargeCells", payload.inventory.overchargeCells)
            put("vaultInventoryMigrated", payload.inventory.vaultInventoryMigrated)
            put("lockedItemIds", JSONArray().apply {
                payload.inventory.lockedItemIds.sorted().forEach { put(it) }
            })
            put("vaultItems", JSONArray().apply {
                payload.inventory.vaultItems.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("category", item.category.name)
                        put("itemKey", item.itemKey)
                        put("displayName", item.displayName)
                        put("subtitle", item.subtitle)
                        put("rarity", item.rarity.name)
                        put("level", item.level)
                        if (item.slot != null) put("slot", item.slot.name)
                        if (item.setId != null) put("setId", item.setId.name)
                        if (item.weaponType != null) put("weaponType", item.weaponType.name)
                        if (item.armorKind != null) put("armorKind", item.armorKind.name)
                        if (item.boostKind != null) put("boostKind", item.boostKind.name)
                        put("isLocked", item.isLocked)
                        put("createdAtMs", item.createdAtMs)
                    })
                }
            })
        })
        put("settings", JSONObject().apply {
            put("difficulty", payload.settings.difficulty)
            put("movementMode", payload.settings.movementMode)
            put("shootingMode", payload.settings.shootingMode)
            put("soundEnabled", payload.settings.soundEnabled)
            put("graphicsPreset", payload.settings.graphicsPreset)
            put("adaptivePerformanceEnabled", payload.settings.adaptivePerformanceEnabled)
        })
    }

    fun decodePayload(obj: JSONObject): LocalSavePayload {
        val campaignObj = obj.optJSONObject("campaign") ?: JSONObject()
        val starsObj = campaignObj.optJSONObject("stageStars") ?: JSONObject()
        val stageStars = buildMap<Int, Int> {
            val keys = starsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val idx = k.toIntOrNull() ?: continue
                put(idx, starsObj.optInt(k, 0))
            }
        }
        val milestones = buildSet<Int> {
            val arr = campaignObj.optJSONArray("claimedChapterMilestones")
            if (arr != null) {
                for (i in 0 until arr.length()) add(arr.optInt(i))
            }
        }

        val progObj = obj.optJSONObject("progression") ?: JSONObject()
        val eqObj = obj.optJSONObject("equipment") ?: JSONObject()
        val unlockedWeapons = decodeStringSet(eqObj.optJSONArray("unlockedWeapons"))
            .ifEmpty { setOf(WeaponType.PISTOL.name) }

        val gearItems = buildList {
            val arr = eqObj.optJSONArray("gearItems") ?: return@buildList
            for (i in 0 until arr.length()) {
                val g = arr.optJSONObject(i) ?: continue
                val id = g.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                val slot = GearSlot.fromStorageName(g.optString("slot")) ?: continue
                val rarity = GearRarity.fromStorageName(g.optString("rarity")) ?: continue
                val setId = runCatching { GearSetId.valueOf(g.optString("setId", GearSetId.SENTINEL.name)) }
                    .getOrDefault(GearSetId.SENTINEL)
                add(
                    GearItemInstance(
                        id = id,
                        slot = slot,
                        rarity = rarity,
                        level = g.optInt("level", 1),
                        setId = setId,
                        isLocked = g.optBoolean("isLocked", false),
                        createdAtMs = g.optLong("createdAtMs", 0L)
                    )
                )
            }
        }

        val invObj = obj.optJSONObject("inventory") ?: JSONObject()
        val vaultItems = buildList {
            val arr = invObj.optJSONArray("vaultItems") ?: return@buildList
            for (i in 0 until arr.length()) {
                val v = arr.optJSONObject(i) ?: continue
                val id = v.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                val category = InventoryCategory.fromStorageName(v.optString("category"))
                    ?: InventoryCategory.RESOURCES
                val rarity = GearRarity.fromStorageName(v.optString("rarity")) ?: GearRarity.COMMON
                val slot = if (v.has("slot")) GearSlot.fromStorageName(v.optString("slot")) else null
                val setId = if (v.has("setId")) {
                    runCatching { GearSetId.valueOf(v.optString("setId")) }.getOrNull()
                } else null
                val weaponType = if (v.has("weaponType")) {
                    runCatching { WeaponType.valueOf(v.optString("weaponType")) }.getOrNull()
                } else null
                val armorKind = if (v.has("armorKind")) {
                    runCatching { ArmorUpgradeKind.valueOf(v.optString("armorKind")) }.getOrNull()
                } else null
                val boostKind = if (v.has("boostKind")) {
                    runCatching { HealthBoostKind.valueOf(v.optString("boostKind")) }.getOrNull()
                } else null
                add(
                    InventoryItemInstance(
                        id = id,
                        category = category,
                        itemKey = v.optString("itemKey", id),
                        displayName = v.optString("displayName", id),
                        subtitle = v.optString("subtitle", ""),
                        rarity = rarity,
                        level = v.optInt("level", 1),
                        slot = slot,
                        setId = setId,
                        weaponType = weaponType,
                        armorKind = armorKind,
                        boostKind = boostKind,
                        isLocked = v.optBoolean("isLocked", false),
                        createdAtMs = v.optLong("createdAtMs", 0L)
                    )
                )
            }
        }

        val setObj = obj.optJSONObject("settings") ?: JSONObject()
        return LocalSavePayload(
            userId = obj.optString("userId", ""),
            playerId = obj.optString("playerId", ""),
            campaign = CampaignSaveSection(
                unlockedGlobalStage = campaignObj.optInt("unlockedGlobalStage", 0),
                stageStars = stageStars,
                claimedChapterMilestones = milestones,
                lastSelectedChapter = campaignObj.optInt("lastSelectedChapter", 0)
            ),
            progression = ProgressionSaveSection(
                credits = progObj.optInt("credits", ProgressionSystem.STARTING_CREDITS),
                gems = progObj.optInt("gems", ProgressionSystem.STARTING_GEMS),
                totalLifetimeXp = progObj.optLong("totalLifetimeXp", 0L),
                totalLevelsGained = progObj.optInt("totalLevelsGained", 0),
                bestScore = progObj.optInt("bestScore", 0),
                bestWave = progObj.optInt("bestWave", 1),
                totalPlaytimeSeconds = progObj.optLong("totalPlaytimeSeconds", 0L),
                totalWins = progObj.optInt("totalWins", 0),
                totalLosses = progObj.optInt("totalLosses", 0),
                lastRewardTxnId = progObj.optString("lastRewardTxnId", "NONE"),
                lastPurchaseTxnId = progObj.optString("lastPurchaseTxnId", "NONE"),
                lastCraftTxnId = progObj.optString("lastCraftTxnId", "NONE")
            ),
            equipment = EquipmentSaveSection(
                unlockedWeapons = unlockedWeapons,
                equippedWeapon = eqObj.optString("equippedWeapon", WeaponType.PISTOL.name),
                weaponLevels = decodeIntMap(eqObj.optJSONObject("weaponLevels"))
                    .ifEmpty { mapOf(WeaponType.PISTOL.name to 1) },
                armorLevels = decodeIntMap(eqObj.optJSONObject("armorLevels")),
                permanentBoostLevels = decodeIntMap(eqObj.optJSONObject("permanentBoostLevels")),
                gearInventory = decodeIntMap(eqObj.optJSONObject("gearInventory")),
                equippedGear = decodeStringMap(eqObj.optJSONObject("equippedGear")),
                gearItems = gearItems,
                equippedGearIds = decodeStringMap(eqObj.optJSONObject("equippedGearIds"))
            ),
            inventory = InventorySaveSection(
                reserveMedPacks = invObj.optInt("reserveMedPacks", 0),
                nanoArmorBoosts = invObj.optInt("nanoArmorBoosts", 0),
                overchargeCells = invObj.optInt("overchargeCells", 0),
                vaultItems = vaultItems,
                vaultInventoryMigrated = invObj.optBoolean("vaultInventoryMigrated", false),
                lockedItemIds = decodeStringSet(invObj.optJSONArray("lockedItemIds"))
            ),
            settings = SettingsSaveSection(
                difficulty = setObj.optString("difficulty", Difficulty.VETERAN.name),
                movementMode = setObj.optString("movementMode", MovementControlMode.FIXED_JOYSTICK.name),
                shootingMode = setObj.optString("shootingMode", ShootingControlMode.AUTO.name),
                soundEnabled = setObj.optBoolean("soundEnabled", true),
                graphicsPreset = setObj.optString("graphicsPreset", GraphicsPreset.HIGH.name),
                adaptivePerformanceEnabled = setObj.optBoolean("adaptivePerformanceEnabled", true)
            )
        )
    }

    fun encodeEnvelope(envelope: LocalSaveEnvelope): String {
        val payloadObj = encodePayload(envelope.payload)
        val payloadString = payloadObj.toString()
        val digest = LocalSaveMigration.computeChecksum(payloadString)
        return JSONObject().apply {
            put("schemaVersion", envelope.schemaVersion)
            put("scope", envelope.scope.name)
            put("accountKey", envelope.accountKey)
            put("savedAtEpochMs", envelope.savedAtEpochMs)
            put("checksumSha256", digest)
            put("payload", payloadObj)
        }.toString()
    }

    fun decodeAndVerifyEnvelope(rawJson: String, expectedScope: SaveScope): Result<LocalSaveEnvelope> = runCatching {
        val root = JSONObject(rawJson)
        val schemaVersion = root.optInt("schemaVersion", 1)
        if (schemaVersion > LocalSaveMigration.CURRENT_SCHEMA_VERSION) {
            error("Unsupported future save schemaVersion=$schemaVersion")
        }

        // Verify checksum when present on schema v2+ envelopes
        if (schemaVersion >= 2) {
            val expectedScopeName = root.optString("scope", "")
            if (expectedScopeName != expectedScope.name) {
                throw SecurityException("Save scope mismatch: expected=${expectedScope.name}, actual=$expectedScopeName")
            }
            val payloadObj = root.optJSONObject("payload") ?: error("Missing payload in v2 envelope")
            val storedChecksum = root.optString("checksumSha256", "")
            val actualChecksum = LocalSaveMigration.computeChecksum(payloadObj.toString())
            if (storedChecksum.isBlank() || !storedChecksum.equals(actualChecksum, ignoreCase = true)) {
                error("Checksum mismatch: save data may be corrupted or tampered")
            }
        }

        val migratedRoot = LocalSaveMigration.migrateToLatest(root, expectedScope).getOrThrow()
        val payloadObj = migratedRoot.getJSONObject("payload")
        val payload = decodePayload(payloadObj)
        LocalSaveMigration.validatePayload(payload).getOrThrow()

        LocalSaveEnvelope(
            schemaVersion = migratedRoot.getInt("schemaVersion"),
            scope = expectedScope,
            accountKey = migratedRoot.optString("accountKey", ""),
            savedAtEpochMs = migratedRoot.optLong("savedAtEpochMs", 0L),
            checksumSha256 = migratedRoot.optString("checksumSha256", ""),
            payload = payload
        )
    }

    private fun encodeIntMap(map: Map<String, Int>): JSONObject = JSONObject().apply {
        map.toSortedMap().forEach { (k, v) -> put(k, v) }
    }

    private fun decodeIntMap(obj: JSONObject?): Map<String, Int> {
        if (obj == null) return emptyMap()
        return buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                put(k, obj.optInt(k, 0))
            }
        }
    }

    private fun encodeStringMap(map: Map<String, String>): JSONObject = JSONObject().apply {
        map.toSortedMap().forEach { (k, v) -> put(k, v) }
    }

    private fun decodeStringMap(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        return buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                put(k, obj.optString(k, ""))
            }
        }
    }

    private fun decodeStringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        return buildSet {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i, "")
                if (s.isNotBlank()) add(s)
            }
        }
    }
}
