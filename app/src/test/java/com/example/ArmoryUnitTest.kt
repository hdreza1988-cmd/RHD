package com.example

import com.example.game.ArmoryState
import com.example.game.ArmorUpgradeKind
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.HealthBoostKind
import com.example.game.ShootingControlMode
import com.example.game.WeaponType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArmoryUnitTest {

    @Test
    fun `initial loadout has only pistol unlocked and there are 15 real world weapons`() {
        val base = ArmoryState()
        assertEquals(15, WeaponType.entries.size)
        assertEquals(WeaponType.PISTOL, base.equippedWeapon)
        assertEquals(setOf(WeaponType.PISTOL.name), base.unlockedWeapons)
        assertTrue(base.isWeaponUnlocked(WeaponType.PISTOL))
        for (w in WeaponType.entries) {
            if (w != WeaponType.PISTOL) {
                assertFalse("Expected ${w.name} to start locked", base.isWeaponUnlocked(w))
                assertTrue("Expected ${w.name} to have purchase cost", w.unlockCost > 0)
            }
            assertTrue("Expected ${w.name} to have special capability", w.specialTitle.isNotBlank() && w.specialDesc.isNotBlank())
        }
    }

    @Test
    fun `armory state encodes and decodes all fields accurately`() {
        val original = ArmoryState(
            credits = 845,
            unlockedWeapons = setOf(
                WeaponType.PISTOL.name,
                WeaponType.M249.name,
                WeaponType.BARRETT_M82.name
            ),
            equippedWeapon = WeaponType.BARRETT_M82,
            weaponLevels = mapOf(
                WeaponType.PISTOL.name to 4,
                WeaponType.BARRETT_M82.name to 3
            ),
            armorLevels = mapOf(
                ArmorUpgradeKind.KEVLAR_CARRIER.name to 2,
                ArmorUpgradeKind.REACTIVE_PLATING.name to 5
            ),
            permanentBoostLevels = mapOf(
                HealthBoostKind.COMBAT_VITALITY.name to 3,
                HealthBoostKind.MED_STIM_REGEN.name to 2
            ),
            reserveMedPacks = 4,
            nanoArmorBoosts = 2,
            overchargeCells = 1
        )
        val decoded = ArmoryState.decode(original.encode())
        assertEquals(845, decoded.credits)
        assertEquals(WeaponType.BARRETT_M82, decoded.equippedWeapon)
        assertTrue(decoded.isWeaponUnlocked(WeaponType.M249))
        assertTrue(decoded.isWeaponUnlocked(WeaponType.BARRETT_M82))
        assertEquals(4, decoded.weaponLevel(WeaponType.PISTOL))
        assertEquals(3, decoded.weaponLevel(WeaponType.BARRETT_M82))
        assertEquals(2, decoded.armorLevel(ArmorUpgradeKind.KEVLAR_CARRIER))
        assertEquals(5, decoded.armorLevel(ArmorUpgradeKind.REACTIVE_PLATING))
        assertEquals(3, decoded.boostLevel(HealthBoostKind.COMBAT_VITALITY))
        assertEquals(2, decoded.boostLevel(HealthBoostKind.MED_STIM_REGEN))
        assertEquals(4, decoded.reserveMedPacks)
        assertEquals(2, decoded.nanoArmorBoosts)
        assertEquals(1, decoded.overchargeCells)
    }

    @Test
    fun `single weapon rule prevents cycling during gameplay`() {
        val engine = GameEngine()
        engine.armoryState = ArmoryState(
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.AK47.name, WeaponType.RPG7.name),
            equippedWeapon = WeaponType.AK47
        )
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        assertEquals(WeaponType.AK47, engine.player.weapon)

        engine.switchWeapon()
        assertEquals(WeaponType.AK47, engine.player.weapon)
    }

    @Test
    fun `weapon lock and upgrade scaling work cleanly`() {
        val base = ArmoryState()
        assertFalse(base.isWeaponUnlocked(WeaponType.M249))
        assertFalse(base.isWeaponUnlocked(WeaponType.BARRETT_M82))

        val upgraded = base.copy(
            unlockedWeapons = base.unlockedWeapons + WeaponType.BARRETT_M82.name,
            weaponLevels = base.weaponLevels + (WeaponType.BARRETT_M82.name to 5)
        )
        assertTrue(upgraded.isWeaponUnlocked(WeaponType.BARRETT_M82))
        assertTrue(upgraded.effectiveDamage(WeaponType.BARRETT_M82) > WeaponType.BARRETT_M82.damage)
        assertTrue(upgraded.effectiveRange(WeaponType.BARRETT_M82) > WeaponType.BARRETT_M82.range)
        assertTrue(upgraded.effectiveMagSize(WeaponType.BARRETT_M82) > WeaponType.BARRETT_M82.magSize)
        assertEquals(null, upgraded.weaponUpgradeCost(WeaponType.BARRETT_M82))
    }

    @Test
    fun `killing enemy grants credits into economy delta`() {
        val engine = GameEngine()
        engine.armoryState = ArmoryState(credits = 150)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.shootingMode = ShootingControlMode.AUTO
        engine.drainEconomyDelta()

        engine.enemies.clear()
        engine.enemies += EnemyEntity(
            id = 5001,
            kind = EnemyKind.RIFLEMAN,
            x = engine.player.x + 120f,
            y = engine.player.y,
            hp = 8f,
            maxHp = 65f,
            fireTimer = 99f
        )

        repeat(35) { engine.step(0.016f) }
        assertTrue("Expected enemy to die", engine.kills >= 1)
        assertTrue("Expected earned credits > 0", engine.earnedCredits > 0)
        val delta = engine.drainEconomyDelta()
        assertTrue(delta != null && delta.creditsEarned >= ArmoryState.enemyCreditReward(EnemyKind.RIFLEMAN))
    }

    @Test
    fun `armor upgrades and reserve medpack protect player in combat`() {
        val engine = GameEngine()
        val armored = ArmoryState(
            armorLevels = mapOf(
                ArmorUpgradeKind.KEVLAR_CARRIER.name to 3,
                ArmorUpgradeKind.REACTIVE_PLATING.name to 5
            ),
            permanentBoostLevels = mapOf(HealthBoostKind.COMBAT_VITALITY.name to 2),
            reserveMedPacks = 2
        )
        engine.armoryState = armored
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        assertEquals(armored.maxHp(), engine.player.maxHp, 0.01f)
        assertEquals(armored.maxShield(), engine.player.maxShield, 0.01f)
        assertEquals(30, engine.buildHudSnapshot().armorMitigationPercent)
        assertEquals(2, engine.activeReserveMedPacks)
    }

    @Test
    fun `special weapon capabilities apply burn slow stun and explosion effects`() {
        val engine = GameEngine()
        engine.shootingMode = ShootingControlMode.AUTO

        // SPAS-12 Dragon's Breath applies burn DoT
        engine.armoryState = ArmoryState(unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.SPAS_12.name), equippedWeapon = WeaponType.SPAS_12)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.enemies.clear()
        val burnTarget = EnemyEntity(id = 6001, kind = EnemyKind.HEAVY, x = engine.player.x + 110f, y = engine.player.y, hp = 500f, maxHp = 500f, fireTimer = 99f)
        engine.enemies += burnTarget
        repeat(20) { engine.step(0.016f) }
        assertTrue("Expected SPAS-12 incendiary burn", burnTarget.burnTimer > 0f)

        // M249 SAW suppresses and slows enemies
        engine.armoryState = ArmoryState(unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.M249.name), equippedWeapon = WeaponType.M249)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.enemies.clear()
        val slowTarget = EnemyEntity(id = 6002, kind = EnemyKind.HEAVY, x = engine.player.x + 160f, y = engine.player.y, hp = 500f, maxHp = 500f, fireTimer = 99f)
        engine.enemies += slowTarget
        repeat(20) { engine.step(0.016f) }
        assertTrue("Expected M249 suppressive slow", slowTarget.slowTimer > 0f)

        // AK-47 staggers/stuns enemies
        engine.armoryState = ArmoryState(unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.AK47.name), equippedWeapon = WeaponType.AK47)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.enemies.clear()
        val stunTarget = EnemyEntity(id = 6003, kind = EnemyKind.HEAVY, x = engine.player.x + 160f, y = engine.player.y, hp = 500f, maxHp = 500f, fireTimer = 99f)
        engine.enemies += stunTarget
        repeat(20) { engine.step(0.016f) }
        assertTrue("Expected AK-47 stagger stun", stunTarget.stunTimer > 0f)

        // RPG-7 explodes on impact
        engine.armoryState = ArmoryState(unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.RPG7.name), equippedWeapon = WeaponType.RPG7)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.enemies.clear()
        val blastTarget = EnemyEntity(id = 6004, kind = EnemyKind.HEAVY, x = engine.player.x + 180f, y = engine.player.y, hp = 500f, maxHp = 500f, fireTimer = 99f)
        engine.enemies += blastTarget
        repeat(30) { engine.step(0.016f) }
        assertTrue("Expected RPG-7 HE explosion", engine.explosions.isNotEmpty() || blastTarget.hp < 500f)
    }

    @Test
    fun `applyArmoryUpdate mid-mission upgrades stats and applies instant boosts`() {
        val engine = GameEngine()
        engine.armoryState = ArmoryState()
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.player.hp = 60f
        engine.player.shield = 10f

        val updated = ArmoryState(
            unlockedWeapons = ArmoryState().unlockedWeapons + WeaponType.M249.name,
            equippedWeapon = WeaponType.M249,
            permanentBoostLevels = mapOf(HealthBoostKind.COMBAT_VITALITY.name to 2)
        )
        engine.applyArmoryUpdate(updated, instantBoost = HealthBoostKind.NANO_SHIELD_PACK)

        assertEquals(WeaponType.M249, engine.player.weapon)
        assertEquals(140f, engine.player.maxHp, 0.01f)
        assertEquals(100f, engine.player.hp, 0.01f)
        assertEquals(55f, engine.player.shield, 0.01f)
    }

    @Test
    fun `equipment inventory helpers return only purchased items`() {
        val starter = ArmoryState()
        assertEquals(listOf(WeaponType.PISTOL), starter.ownedWeaponsList())
        assertTrue(starter.purchasedArmorList().isEmpty())
        assertTrue(starter.purchasedPermanentBoostsList().isEmpty())
        assertTrue(starter.ownedConsumablesList().isEmpty())
        assertEquals(1, starter.totalOwnedItemsCount())

        val stocked = ArmoryState(
            unlockedWeapons = setOf(
                WeaponType.PISTOL.name,
                WeaponType.MP5.name,
                WeaponType.RPG7.name
            ),
            equippedWeapon = WeaponType.MP5,
            armorLevels = mapOf(
                ArmorUpgradeKind.KEVLAR_CARRIER.name to 2,
                ArmorUpgradeKind.SHIELD_CAPACITOR.name to 0
            ),
            permanentBoostLevels = mapOf(
                HealthBoostKind.COMBAT_VITALITY.name to 1
            ),
            reserveMedPacks = 2,
            nanoArmorBoosts = 0,
            overchargeCells = 1
        )
        assertEquals(listOf(WeaponType.PISTOL, WeaponType.MP5, WeaponType.RPG7), stocked.ownedWeaponsList())
        assertEquals(listOf(ArmorUpgradeKind.KEVLAR_CARRIER), stocked.purchasedArmorList())
        assertEquals(listOf(HealthBoostKind.COMBAT_VITALITY), stocked.purchasedPermanentBoostsList())
        assertEquals(listOf(HealthBoostKind.AUTO_MEDKIT, HealthBoostKind.OVERCHARGE_CELL), stocked.ownedConsumablesList())
        assertEquals(7, stocked.totalOwnedItemsCount())
    }

    @Test
    fun `all 15 weapons reflect real world damage reload range and magazine capacity`() {
        // Every weapon must define positive caliber, damage, reload speed, firing range (meters & world px), and magazine capacity
        for (w in WeaponType.entries) {
            assertTrue("${w.name} caliber", w.caliber.isNotBlank())
            assertTrue("${w.name} damage", w.damage > 0f)
            assertTrue("${w.name} reloadTime", w.reloadTime > 0f)
            assertTrue("${w.name} effectiveRangeMeters", w.effectiveRangeMeters > 0)
            assertTrue("${w.name} range", w.range > 0f)
            assertTrue("${w.name} magSize", w.magSize > 0)
        }

        // Authentic factory magazine / cylinder / tube capacities
        assertEquals(17, WeaponType.PISTOL.magSize)
        assertEquals(6, WeaponType.REVOLVER.magSize)
        assertEquals(30, WeaponType.MP5.magSize)
        assertEquals(32, WeaponType.UZI.magSize)
        assertEquals(6, WeaponType.REMINGTON_870.magSize)
        assertEquals(8, WeaponType.SPAS_12.magSize)
        assertEquals(30, WeaponType.AK47.magSize)
        assertEquals(30, WeaponType.M4A1.magSize)
        assertEquals(25, WeaponType.FAMAS.magSize)
        assertEquals(20, WeaponType.M14.magSize)
        assertEquals(50, WeaponType.P90.magSize)
        assertEquals(100, WeaponType.M249.magSize)
        assertEquals(10, WeaponType.BARRETT_M82.magSize)
        assertEquals(1, WeaponType.RPG7.magSize)
        assertEquals(200, WeaponType.MINIGUN.magSize)

        // Authentic effective range hierarchy (Barrett M82 > M134 > M14 > M4A1 > AK-47 > MP5 > Glock 17 > Shotgun)
        assertTrue(WeaponType.BARRETT_M82.effectiveRangeMeters > WeaponType.MINIGUN.effectiveRangeMeters)
        assertTrue(WeaponType.MINIGUN.effectiveRangeMeters > WeaponType.M14.effectiveRangeMeters)
        assertTrue(WeaponType.M14.effectiveRangeMeters > WeaponType.M4A1.effectiveRangeMeters)
        assertTrue(WeaponType.M4A1.effectiveRangeMeters > WeaponType.AK47.effectiveRangeMeters)
        assertTrue(WeaponType.AK47.effectiveRangeMeters > WeaponType.MP5.effectiveRangeMeters)
        assertTrue(WeaponType.MP5.effectiveRangeMeters > WeaponType.PISTOL.effectiveRangeMeters)
        assertTrue(WeaponType.PISTOL.effectiveRangeMeters > WeaponType.REMINGTON_870.effectiveRangeMeters)

        // In-game battlefield range scales monotonically with real-world range in meters
        assertTrue(WeaponType.BARRETT_M82.range > WeaponType.M14.range)
        assertTrue(WeaponType.M14.range > WeaponType.AK47.range)
        assertTrue(WeaponType.AK47.range > WeaponType.PISTOL.range)
        assertTrue(WeaponType.PISTOL.range > WeaponType.REMINGTON_870.range)

        // Physical chamber/cylinder capacities stay fixed when upgraded
        val maxedFixed = ArmoryState(
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.REVOLVER.name, WeaponType.RPG7.name),
            weaponLevels = mapOf(WeaponType.REVOLVER.name to 5, WeaponType.RPG7.name to 5)
        )
        assertEquals(6, maxedFixed.effectiveMagSize(WeaponType.REVOLVER))
        assertEquals(1, maxedFixed.effectiveMagSize(WeaponType.RPG7))
        assertTrue(maxedFixed.effectiveReloadTime(WeaponType.RPG7) < WeaponType.RPG7.reloadTime)
        assertTrue(maxedFixed.effectiveRangeMeters(WeaponType.REVOLVER) > WeaponType.REVOLVER.effectiveRangeMeters)
        assertTrue(maxedFixed.effectiveDamage(WeaponType.RPG7) > WeaponType.RPG7.damage)
    }

    @Test
    fun `damage reload speed firing range and magazine capacity directly govern combat`() {
        // 1. DAMAGE: single Barrett M82 shot removes far more HP than single Glock 17 shot
        val pistolEngine = GameEngine()
        pistolEngine.armoryState = ArmoryState(equippedWeapon = WeaponType.PISTOL)
        pistolEngine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        pistolEngine.shootingMode = ShootingControlMode.AUTO
        pistolEngine.enemies.clear()
        val pistolTarget = EnemyEntity(id = 7001, kind = EnemyKind.HEAVY, x = pistolEngine.player.x + 140f, y = pistolEngine.player.y, hp = 500f, maxHp = 500f, fireTimer = 99f)
        pistolEngine.enemies += pistolTarget
        repeat(14) { pistolEngine.step(0.016f) }
        val pistolDealt = 500f - pistolTarget.hp

        val sniperEngine = GameEngine()
        sniperEngine.armoryState = ArmoryState(
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.BARRETT_M82.name),
            equippedWeapon = WeaponType.BARRETT_M82
        )
        sniperEngine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        sniperEngine.shootingMode = ShootingControlMode.AUTO
        sniperEngine.enemies.clear()
        val sniperTarget = EnemyEntity(id = 7002, kind = EnemyKind.HEAVY, x = sniperEngine.player.x + 140f, y = sniperEngine.player.y, hp = 500f, maxHp = 500f, fireTimer = 99f)
        sniperEngine.enemies += sniperTarget
        repeat(14) { sniperEngine.step(0.016f) }
        val sniperDealt = 500f - sniperTarget.hp
        assertTrue("Expected Barrett M82 ($sniperDealt) > Glock 17 ($pistolDealt)", sniperDealt > pistolDealt * 4f)

        // 2. FIRING RANGE: manual shots past Remington 870 range (295px) expire before reaching 430px target, while M4A1 (575px) hits it
        val sgEngine = GameEngine()
        sgEngine.armoryState = ArmoryState(
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.REMINGTON_870.name),
            equippedWeapon = WeaponType.REMINGTON_870
        )
        sgEngine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        sgEngine.shootingMode = ShootingControlMode.MANUAL
        sgEngine.obstacles.clear()
        sgEngine.enemies.clear()
        val farTargetSg = EnemyEntity(id = 7003, kind = EnemyKind.HEAVY, x = sgEngine.player.x + 430f, y = sgEngine.player.y, hp = 500f, maxHp = 500f, fireTimer = 99f)
        sgEngine.enemies += farTargetSg
        sgEngine.player.aimAngle = 0f
        sgEngine.isFiringInput = true
        repeat(50) { sgEngine.step(0.016f) }
        assertEquals(500f, farTargetSg.hp, 0.01f)

        val m4Engine = GameEngine()
        m4Engine.armoryState = ArmoryState(
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.M4A1.name),
            equippedWeapon = WeaponType.M4A1
        )
        m4Engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        m4Engine.shootingMode = ShootingControlMode.MANUAL
        m4Engine.obstacles.clear()
        m4Engine.enemies.clear()
        val farTargetM4 = EnemyEntity(id = 7004, kind = EnemyKind.HEAVY, x = m4Engine.player.x + 430f, y = m4Engine.player.y, hp = 500f, maxHp = 500f, fireTimer = 99f)
        m4Engine.enemies += farTargetM4
        m4Engine.player.aimAngle = 0f
        m4Engine.isFiringInput = true
        repeat(50) { m4Engine.step(0.016f) }
        assertTrue("Expected M4A1 to hit target inside 575px range", farTargetM4.hp < 500f)

        // 3. MAGAZINE CAPACITY & RELOAD SPEED: RPG-7 empties after 1 round (2.85s reload), Glock 17 after 17 rounds (1.40s reload)
        val rpgEngine = GameEngine()
        rpgEngine.armoryState = ArmoryState(
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.RPG7.name),
            equippedWeapon = WeaponType.RPG7
        )
        rpgEngine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        rpgEngine.shootingMode = ShootingControlMode.MANUAL
        rpgEngine.enemies.clear()
        rpgEngine.isFiringInput = true
        rpgEngine.step(0.016f)
        rpgEngine.isFiringInput = false
        assertEquals(0, rpgEngine.player.currentAmmo())
        assertTrue(rpgEngine.buildHudSnapshot().isReloading)
        // After 1.6s RPG-7 (2.85s reload) must still be reloading, while Glock 17 (1.40s reload) finishes within 1.5s
        repeat(100) { rpgEngine.step(0.016f) }
        assertTrue(rpgEngine.player.reloadTimer > 0f)
        repeat(90) { rpgEngine.step(0.016f) }
        assertEquals(1, rpgEngine.player.currentAmmo())

        val g17Engine = GameEngine()
        g17Engine.armoryState = ArmoryState(equippedWeapon = WeaponType.PISTOL)
        g17Engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        g17Engine.player.setCurrentAmmo(0)
        g17Engine.reloadWeapon()
        assertTrue(g17Engine.buildHudSnapshot().isReloading)
        repeat(95) { g17Engine.step(0.016f) } // 1.52s > 1.40s
        assertFalse(g17Engine.buildHudSnapshot().isReloading)
        assertEquals(17, g17Engine.player.currentAmmo())
    }

    @Test
    fun `verify armory architecture contains exactly 15 weapons and no railgun and all five categories`() {
        // Exactly 15 weapons, no RAILGUN
        val weaponNames = WeaponType.entries.map { it.name }
        assertEquals(15, weaponNames.size)
        assertFalse("WeaponType must not contain RAILGUN", weaponNames.contains("RAILGUN"))

        // ArmoryCategory has all 5 categories
        val catNames = com.example.game.ArmoryCategory.entries.map { it.name }
        assertEquals(5, catNames.size)
        assertTrue(catNames.containsAll(listOf("ALL", "WEAPONS", "GEAR", "ARMOR", "HEALTH_BOOSTS")))
    }
}

