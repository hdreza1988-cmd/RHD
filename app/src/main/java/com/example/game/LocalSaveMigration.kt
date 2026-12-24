package com.example.game

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Handles schema versioning, backward-compatible migrations (v1 -> v2),
 * SHA-256 integrity checks, and validation before applying save data.
 */
object LocalSaveMigration {
    const val CURRENT_SCHEMA_VERSION = 2

    fun computeChecksum(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(content.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            val hex = (b.toInt() and 0xFF).toString(16)
            if (hex.length == 1) sb.append('0')
            sb.append(hex)
        }
        return sb.toString()
    }

    fun migrateToLatest(rawRoot: JSONObject, expectedScope: SaveScope): Result<JSONObject> = runCatching {
        val version = rawRoot.optInt("schemaVersion", 1)
        when {
            version > CURRENT_SCHEMA_VERSION ->
                error("Unsupported future save schema version $version (max $CURRENT_SCHEMA_VERSION)")
            version <= 1 -> migrateV1ToV2(rawRoot, expectedScope)
            else -> normalizeV2Envelope(rawRoot, expectedScope)
        }
    }

    private fun migrateV1ToV2(v1: JSONObject, scope: SaveScope): JSONObject {
        // v1 may be either a flat legacy profile JSON or an envelope wrapping a flat "payload".
        val src = v1.optJSONObject("payload") ?: v1

        val gearInvOut = JSONObject()
        src.optJSONObject("gearInventory")?.let { legacyInv ->
            val keys = legacyInv.keys()
            while (keys.hasNext()) {
                val rawKey = keys.next()
                val normalized = GearCatalog.parseItemKey(rawKey)?.let { (slot, rarity) ->
                    GearCatalog.itemKey(slot, rarity)
                } ?: continue
                val existing = gearInvOut.optInt(normalized, 0)
                val incoming = legacyInv.optInt(rawKey, 0).coerceAtLeast(0)
                gearInvOut.put(normalized, maxOf(existing, incoming))
            }
        }

        val equippedGearOut = JSONObject()
        src.optJSONObject("equippedGear")?.let { legacyEq ->
            val keys = legacyEq.keys()
            while (keys.hasNext()) {
                val rawSlot = keys.next()
                val slot = GearSlot.fromStorageName(rawSlot) ?: continue
                val rarity = GearRarity.fromStorageName(legacyEq.optString(rawSlot)) ?: continue
                equippedGearOut.put(slot.name, rarity.name)
            }
        }

        val equippedGearIdsOut = JSONObject()
        src.optJSONObject("equippedGearIds")?.let { legacyIds ->
            val keys = legacyIds.keys()
            while (keys.hasNext()) {
                val rawSlot = keys.next()
                val slot = GearSlot.fromStorageName(rawSlot) ?: continue
                val id = legacyIds.optString(rawSlot, "")
                if (id.isNotBlank()) equippedGearIdsOut.put(slot.name, id)
            }
        }

        val migratedGearItems = JSONArray()
        src.optJSONArray("gearItems")?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val slot = GearSlot.fromStorageName(item.optString("slot")) ?: continue
                val rarity = GearRarity.fromStorageName(item.optString("rarity")) ?: continue
                migratedGearItems.put(JSONObject().apply {
                    put("id", item.optString("id"))
                    put("slot", slot.name)
                    put("rarity", rarity.name)
                    put("level", item.optInt("level", 1))
                    put("setId", item.optString("setId", GearSetId.SENTINEL.name))
                    put("isLocked", item.optBoolean("isLocked", false))
                    put("createdAtMs", item.optLong("createdAtMs", 0L))
                })
            }
        }

        val legacySettings = src.optJSONObject("settings") ?: JSONObject()
        val payload = JSONObject().apply {
            put("userId", src.optString("userId", ""))
            put("playerId", src.optString("playerId", ""))
            put("campaign", JSONObject().apply {
                put("unlockedGlobalStage", src.optInt("unlockedGlobalStage", 0))
                put("stageStars", src.optJSONObject("stageStars") ?: JSONObject())
                put("claimedChapterMilestones", src.optJSONArray("claimedChapterMilestones") ?: JSONArray())
                put("lastSelectedChapter", legacySettings.optInt("lastSelectedChapter", 0))
            })
            put("progression", JSONObject().apply {
                put("credits", src.optInt("credits", ProgressionSystem.STARTING_CREDITS))
                put("gems", src.optInt("gems", ProgressionSystem.STARTING_GEMS))
                put("totalLifetimeXp", src.optLong("totalLifetimeXp", 0L))
                put("totalLevelsGained", src.optInt("totalLevelsGained", 0))
                put("bestScore", src.optInt("bestScore", 0))
                put("bestWave", src.optInt("bestWave", 1))
                put("totalPlaytimeSeconds", src.optLong("totalPlaytimeSeconds", 0L))
                put("totalWins", src.optInt("totalWins", 0))
                put("totalLosses", src.optInt("totalLosses", 0))
                put("lastRewardTxnId", src.optString("lastRewardTxnId", "NONE"))
                put("lastPurchaseTxnId", src.optString("lastPurchaseTxnId", "NONE"))
                put("lastCraftTxnId", src.optString("lastCraftTxnId", "NONE"))
            })
            put("equipment", JSONObject().apply {
                put("unlockedWeapons", src.optJSONArray("unlockedWeapons") ?: JSONArray().put(WeaponType.PISTOL.name))
                put("equippedWeapon", src.optString("equippedWeapon", WeaponType.PISTOL.name))
                put("weaponLevels", src.optJSONObject("weaponLevels") ?: JSONObject().put(WeaponType.PISTOL.name, 1))
                put("armorLevels", src.optJSONObject("armorLevels") ?: JSONObject())
                put("permanentBoostLevels", src.optJSONObject("permanentBoostLevels") ?: JSONObject())
                put("gearInventory", gearInvOut)
                put("equippedGear", equippedGearOut)
                put("gearItems", migratedGearItems)
                put("equippedGearIds", equippedGearIdsOut)
            })
            put("inventory", JSONObject().apply {
                put("reserveMedPacks", src.optInt("reserveMedPacks", 0))
                put("nanoArmorBoosts", src.optInt("nanoArmorBoosts", 0))
                put("overchargeCells", src.optInt("overchargeCells", 0))
                put("vaultItems", src.optJSONArray("vaultItems") ?: JSONArray())
                put("vaultInventoryMigrated", src.optBoolean("vaultInventoryMigrated", false))
                put("lockedItemIds", src.optJSONArray("lockedItemIds") ?: JSONArray())
            })
            put("settings", JSONObject().apply {
                put("difficulty", legacySettings.optString("difficulty", Difficulty.VETERAN.name))
                put("movementMode", legacySettings.optString("movementMode", MovementControlMode.FIXED_JOYSTICK.name))
                put("shootingMode", legacySettings.optString("shootingMode", ShootingControlMode.AUTO.name))
                put("soundEnabled", legacySettings.optBoolean("soundEnabled", true))
                put("graphicsPreset", legacySettings.optString("graphicsPreset", GraphicsPreset.HIGH.name))
                put("adaptivePerformanceEnabled", legacySettings.optBoolean("adaptivePerformanceEnabled", true))
            })
        }

        val payloadStr = payload.toString()
        return JSONObject().apply {
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("scope", scope.name)
            put("accountKey", v1.optString("accountKey", ""))
            put("savedAtEpochMs", v1.optLong("savedAtEpochMs", 0L))
            put("checksumSha256", computeChecksum(payloadStr))
            put("payload", payload)
        }
    }

    private fun normalizeV2Envelope(v2: JSONObject, scope: SaveScope): JSONObject {
        val payload = v2.getJSONObject("payload")
        val settings = payload.optJSONObject("settings") ?: JSONObject().also { payload.put("settings", it) }
        if (!settings.has("adaptivePerformanceEnabled")) {
            settings.put("adaptivePerformanceEnabled", true)
        }
        return v2.apply {
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("scope", scope.name)
            if (!has("checksumSha256")) {
                put("checksumSha256", computeChecksum(payload.toString()))
            }
        }
    }

    fun validatePayload(payload: LocalSavePayload): Result<Unit> = runCatching {
        require(payload.userId.isNotBlank()) { "userId must not be blank" }
        require(payload.campaign.unlockedGlobalStage in 0 until CampaignData.TOTAL_STAGES) {
            "unlockedGlobalStage out of range: ${payload.campaign.unlockedGlobalStage}"
        }
        require(payload.campaign.lastSelectedChapter in 0 until CampaignData.CHAPTER_COUNT) {
            "lastSelectedChapter out of range: ${payload.campaign.lastSelectedChapter}"
        }
        for ((stageIdx, stars) in payload.campaign.stageStars) {
            require(stageIdx in 0 until CampaignData.TOTAL_STAGES) { "Invalid stage index: $stageIdx" }
            require(stars in 0..3) { "Invalid star rating for stage $stageIdx: $stars" }
        }
        require(payload.progression.credits in 0..ProgressionSystem.MAX_CREDITS) {
            "credits out of range: ${payload.progression.credits}"
        }
        require(payload.progression.gems in 0..ProgressionSystem.MAX_GEMS) {
            "gems out of range: ${payload.progression.gems}"
        }
        require(payload.progression.totalLifetimeXp in 0L..ProgressionSystem.MAX_LIFETIME_XP) {
            "totalLifetimeXp out of range: ${payload.progression.totalLifetimeXp}"
        }
        require(payload.progression.totalLevelsGained >= 0) { "totalLevelsGained cannot be negative" }
        require(payload.progression.bestScore >= 0) { "bestScore cannot be negative" }
        require(payload.progression.bestWave >= 1) { "bestWave must be >= 1" }
        require(payload.progression.totalPlaytimeSeconds >= 0L) { "totalPlaytimeSeconds cannot be negative" }
        require(payload.progression.totalWins >= 0 && payload.progression.totalLosses >= 0) {
            "Match counts cannot be negative"
        }
        require(payload.inventory.reserveMedPacks in 0..HealthBoostKind.AUTO_MEDKIT.maxCount) {
            "reserveMedPacks out of range"
        }
        require(payload.inventory.nanoArmorBoosts in 0..HealthBoostKind.NANO_SHIELD_PACK.maxCount) {
            "nanoArmorBoosts out of range"
        }
        require(payload.inventory.overchargeCells in 0..HealthBoostKind.OVERCHARGE_CELL.maxCount) {
            "overchargeCells out of range"
        }
        require(payload.equipment.weaponLevels.values.all { it >= 1 }) {
            "Weapon levels must be >= 1"
        }
        require(payload.equipment.gearInventory.values.all { it >= 0 }) {
            "Gear inventory counts cannot be negative"
        }
    }
}
