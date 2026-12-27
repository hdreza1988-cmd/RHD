package com.example

import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.ShootingControlMode
import com.example.game.WeaponType
import org.junit.Assert.assertTrue
import org.junit.Test

class GameCrashRegressionTest {

    @Test
    fun `killing bomber with rifle does not stack overflow or crash`() {
        val engine = GameEngine()
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.shootingMode = ShootingControlMode.AUTO
        engine.player.weapon = WeaponType.M4A1

        engine.enemies.clear()
        engine.enemies += EnemyEntity(
            id = 1001,
            kind = EnemyKind.BOMBER,
            x = engine.player.x + 140f,
            y = engine.player.y,
            hp = 10f,
            maxHp = 52f,
            fireTimer = 99f
        )
        engine.enemies += EnemyEntity(
            id = 1002,
            kind = EnemyKind.RIFLEMAN,
            x = engine.player.x + 165f,
            y = engine.player.y + 10f,
            hp = 60f,
            maxHp = 60f,
            fireTimer = 99f
        )
        engine.enemies += EnemyEntity(
            id = 1003,
            kind = EnemyKind.BOMBER,
            x = engine.player.x + 120f,
            y = engine.player.y - 12f,
            hp = 12f,
            maxHp = 52f,
            fireTimer = 99f
        )

        repeat(40) {
            engine.step(0.016f)
        }
        assertTrue(engine.kills >= 2)
    }

    @Test
    fun `killing boss near bombers does not crash`() {
        val engine = GameEngine()
        engine.startStage(CampaignData.getStage(4), Difficulty.VETERAN)
        engine.shootingMode = ShootingControlMode.AUTO

        engine.enemies.clear()
        engine.enemies += EnemyEntity(
            id = 2001,
            kind = EnemyKind.BOSS_L1,
            x = engine.player.x + 180f,
            y = engine.player.y,
            hp = 15f,
            maxHp = 560f,
            fireTimer = 99f
        )
        engine.enemies += EnemyEntity(
            id = 2002,
            kind = EnemyKind.BOMBER,
            x = engine.player.x + 210f,
            y = engine.player.y + 12f,
            hp = 10f,
            maxHp = 52f,
            fireTimer = 99f
        )

        repeat(50) {
            engine.step(0.016f)
        }
        assertTrue(engine.kills >= 1)
    }

    @Test
    fun `grenade hitting chain bombers does not crash`() {
        val engine = GameEngine()
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.isFiringInput = false

        engine.enemies.clear()
        repeat(6) { idx ->
            engine.enemies += EnemyEntity(
                id = 3000 + idx,
                kind = EnemyKind.BOMBER,
                x = engine.player.x + 410f + idx * 14f,
                y = engine.player.y,
                hp = 20f,
                maxHp = 52f,
                fireTimer = 99f
            )
        }
        engine.throwGrenade()
        repeat(120) {
            engine.step(0.016f)
        }
        assertTrue("Expected grenade to detonate without crashing", engine.explosions.size >= 0 && engine.kills >= 1 || engine.enemies.size < 6)
    }

    @Test
    fun `full 8 minute timed wave simulation clears cleanly`() {
        val engine = GameEngine()
        val combatStage = CampaignData.createSequentialStage(
            chapterIndex = 0,
            stageNumber = 2,
            mapTheme = com.example.game.StageMapTheme.DESERT_MILITARY,
            isEmptySandboxMap = false
        )
        engine.startStage(combatStage, Difficulty.ELITE)
        engine.viewportWidth = 1280f
        engine.viewportHeight = 720f
        engine.shootingMode = ShootingControlMode.AUTO

        // 9700 ticks * 0.05s = 485s (> 8:00 stage timer)
        repeat(9700) {
            engine.player.invulnTimer = 1f
            engine.step(0.05f)
            engine.drainSounds()
            if (it % 30 == 0) engine.buildHudSnapshot()
        }
        assertTrue(engine.isStageClear)
    }
}
