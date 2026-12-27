package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.game.AuthPromptState
import com.example.game.CampaignData
import com.example.game.DevelopmentAccessConfig
import com.example.game.Difficulty
import com.example.game.GamePreferences
import com.example.game.GameScreen
import com.example.game.GameViewModel
import com.example.game.GearRarity
import com.example.game.GearSetId
import com.example.game.GearSlot
import com.example.game.HealthBoostKind
import com.example.game.LocalSandboxProfileStore
import com.example.game.MovementControlMode
import com.example.game.ProgressionSystem
import com.example.game.RewardReason
import com.example.game.ShootingControlMode
import com.example.game.UserPlayerProfile
import com.example.game.WeaponType
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalSandboxDevelopmentTest {

    private fun app(): Application = ApplicationProvider.getApplicationContext()

    private inline fun withSandboxVm(block: (GameViewModel) -> Unit) {
        val store = ViewModelStore()
        val vm = GameViewModel(
            application = app(),
            repository = null,
            currentUserId = null,
            isLocalSandboxMode = true
        )
        store.put("sandbox_vm", vm)
        try {
            awaitSandboxReady(vm)
            block(vm)
        } finally {
            store.clear()
        }
    }

    private fun awaitSandboxReady(vm: GameViewModel, timeoutMs: Long = 15_000L) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250))
            if (vm.profileLoaded.value && vm.screen.value == GameScreen.MENU && vm.isPlayUnlocked()) {
                return
            }
            Thread.sleep(25L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        assertTrue(
            "Timed out waiting for sandbox bootstrap. profileLoaded=${vm.profileLoaded.value}, screen=${vm.screen.value}, unlocked=${vm.isPlayUnlocked()}, loadingState=${vm.loadingState.value}",
            vm.profileLoaded.value && vm.screen.value == GameScreen.MENU && vm.isPlayUnlocked()
        )
    }

    @Test
    fun `01 and 02 and 03 - debug sandbox opens offline without Google auth or Firebase initialization`() {
        assertTrue(BuildConfig.DEBUG)
        assertTrue(DevelopmentAccessConfig.ENABLED)
        assertTrue(DevelopmentAccessConfig.isSandboxActive(isDebugBuild = true, enabled = true))

        val firebaseAppsBefore = FirebaseApp.getApps(app()).size
        withSandboxVm { vm ->
            val firebaseAppsAfter = FirebaseApp.getApps(app()).size

            assertTrue(vm.isLocalSandbox)
            assertFalse(vm.isAuthenticated)
            assertTrue(vm.isPlayUnlocked())
            assertEquals(AuthPromptState.Hidden, vm.authPrompt.value)
            assertEquals(GameScreen.MENU, vm.screen.value)
            assertFalse(vm.connectionLost.value)
            assertNull(vm.syncMessage.value)
            assertEquals("", vm.playerId.value)
            assertEquals(firebaseAppsBefore, firebaseAppsAfter)

            vm.openAuthPrompt()
            assertEquals(AuthPromptState.Hidden, vm.authPrompt.value)
        }
    }

    @Test
    fun `04 - campaign, store, equipment, profile, deploy, pause, resume, and retry are accessible`() {
        withSandboxVm { vm ->
            vm.openCampaign()
            assertEquals(GameScreen.CAMPAIGN, vm.screen.value)

            vm.openStore(GameScreen.CAMPAIGN)
            assertEquals(GameScreen.STORE, vm.screen.value)

            vm.openEquipment(GameScreen.STORE)
            assertEquals(GameScreen.EQUIPMENT, vm.screen.value)

            vm.openProfile(GameScreen.EQUIPMENT)
            assertEquals(GameScreen.PROFILE, vm.screen.value)

            val firstStage = CampaignData.getStage(0)
            vm.deployStage(firstStage)
            assertEquals(GameScreen.PLAYING, vm.screen.value)
            assertFalse(vm.connectionLost.value)

            vm.tickFrame(0.05f)
            vm.pause()
            assertEquals(GameScreen.PAUSED, vm.screen.value)

            vm.resume()
            assertEquals(GameScreen.PLAYING, vm.screen.value)

            vm.retryCurrentStage()
            assertEquals(GameScreen.PLAYING, vm.screen.value)
        }
    }

    @Test
    fun `05 - store purchases follow real costs, reject insufficient funds, and update in-memory state`() {
        withSandboxVm { vm ->
            val startCredits = vm.armory.value.credits
            val startGems = vm.armory.value.gems
            assertEquals(ProgressionSystem.STARTING_CREDITS, startCredits)
            assertEquals(ProgressionSystem.STARTING_GEMS, startGems)

            val expensiveWeapon = WeaponType.entries.last()
            vm.unlockOrUpgradeWeapon(expensiveWeapon)
            assertFalse(vm.armory.value.unlockedWeapons.contains(expensiveWeapon.name))
            assertEquals(startCredits, vm.armory.value.credits)

            val gearCost = GearSlot.GLOVES.storeCost
            vm.buyGear(GearSlot.GLOVES, GearSetId.VANGUARD)
            assertEquals(startCredits - gearCost, vm.armory.value.credits)
            assertEquals(1, vm.armory.value.resolvedGearItems().size)
            assertEquals(1, vm.engine.armoryState.resolvedGearItems().size)

            val beforeHealthBoost = vm.armory.value.credits
            val boostCost = HealthBoostKind.AUTO_MEDKIT.baseCost
            if (beforeHealthBoost >= boostCost) {
                vm.buyHealthBoost(HealthBoostKind.AUTO_MEDKIT)
                assertEquals(beforeHealthBoost - boostCost, vm.armory.value.credits)
                assertEquals(1, vm.armory.value.reserveMedPacks)
            }

            val crateCost = ProgressionSystem.SET_SUPPLY_CRATE_GEM_COST
            if (startGems >= crateCost) {
                vm.buySetSupplyCrate(GearSetId.AEGIS, GearSlot.CHEST, GearRarity.COMMON)
                assertEquals(startGems - crateCost, vm.armory.value.gems)
                assertTrue(vm.armory.value.resolvedGearItems().any { it.setId == GearSetId.AEGIS && it.slot == GearSlot.CHEST })
            }
        }
    }

    @Test
    fun `06 - equipment changes, upgrades, 3-to-1 combining, and chapter milestones update sandbox profile accurately`() {
        val combatStage = CampaignData.appendStage(chapterIndex = 0) { chIdx, stNum, _ ->
            CampaignData.createSequentialStage(
                chapterIndex = chIdx,
                stageNumber = stNum,
                mapTheme = com.example.game.StageMapTheme.DESERT_MILITARY,
                isEmptySandboxMap = false
            )
        }
        try {
            var profile = LocalSandboxProfileStore.createStarterProfile().copy(
                credits = 2000,
                gems = 200,
                totalLifetimeXp = 5000L,
                stageStars = mapOf(combatStage.globalIndex to 3),
                unlockedGlobalStage = combatStage.globalIndex
            )

            repeat(3) {
                profile = LocalSandboxProfileStore.applySetSupplyCrate(
                    current = profile,
                    setId = GearSetId.VANGUARD,
                    slot = GearSlot.GLOVES,
                    rarity = GearRarity.COMMON,
                    gemCost = ProgressionSystem.SET_SUPPLY_CRATE_GEM_COST
                ).getOrThrow()
            }
            assertEquals(3, profile.gearItems.size)
            val firstGloveId = profile.gearItems.first().id

            val creditsBeforeUpgrade = profile.credits
            val gemsBeforeUpgrade = profile.gems
            profile = LocalSandboxProfileStore.applyGearUpgrade(profile, firstGloveId).getOrThrow()
            assertEquals(2, profile.gearItems.first { it.id == firstGloveId }.level)
            assertTrue(profile.credits < creditsBeforeUpgrade || profile.gems < gemsBeforeUpgrade)

            profile = LocalSandboxProfileStore.applyEquipOrConsume(
                current = profile,
                equippedWeapon = WeaponType.PISTOL,
                equippedGear = mapOf(GearSlot.GLOVES to GearRarity.COMMON),
                equippedGearIds = mapOf(GearSlot.GLOVES to firstGloveId),
                reserveMedPacks = 0,
                nanoArmorBoosts = 0,
                overchargeCells = 0
            ).getOrThrow()
            assertEquals(firstGloveId, profile.equippedGearIds[GearSlot.GLOVES])

            profile = LocalSandboxProfileStore.applyGearCombine(
                current = profile,
                slot = GearSlot.GLOVES,
                sourceRarity = GearRarity.COMMON
            ).getOrThrow()
            assertEquals(1, profile.gearItems.size)
            assertEquals(GearRarity.UNCOMMON, profile.gearItems.single().rarity)
            assertEquals(GearSetId.VANGUARD, profile.gearItems.single().setId)

            val creditsBeforeMilestone = profile.credits
            val gemsBeforeMilestone = profile.gems
            val xpBeforeMilestone = profile.totalLifetimeXp
            profile = LocalSandboxProfileStore.applyChapterMilestone(profile, 0).getOrThrow()
            assertTrue(0 in profile.claimedChapterMilestones)
            assertTrue(profile.credits > creditsBeforeMilestone)
            assertTrue(profile.gems > gemsBeforeMilestone)
            assertTrue(profile.totalLifetimeXp > xpBeforeMilestone)

            assertTrue(LocalSandboxProfileStore.applyChapterMilestone(profile, 0).isFailure)

            val realAccountProfile = UserPlayerProfile(userId = "real_firebase_uid", playerId = "RHD-123456")
            assertTrue(LocalSandboxProfileStore.applyChapterMilestone(realAccountProfile, 0).isFailure)
            assertTrue(LocalSandboxProfileStore.applyGearCombine(realAccountProfile, GearSlot.GLOVES, GearRarity.COMMON).isFailure)
        } finally {
            CampaignData.resetToDefaultSandbox()
        }
    }

    @Test
    fun `07 - mission rewards and XP update sandbox credits, gems, progression, stars, and stats`() {
        val starter = LocalSandboxProfileStore.createStarterProfile()
        val updated = LocalSandboxProfileStore.applyMissionReward(
            current = starter,
            creditDelta = 240,
            xpDelta = 300,
            gemDelta = 12,
            stageGlobalIndex = 0,
            starsEarned = 3,
            score = 4500,
            bestWaveCandidate = 4,
            medPacksUsed = 0,
            nanoBoostsUsed = 0,
            overchargeUsed = 0,
            reason = RewardReason.STAGE_CLEAR,
            playtimeDeltaSeconds = 120L,
            winDelta = 1,
            lossDelta = 0
        ).getOrThrow()

        assertEquals(starter.credits + 240, updated.credits)
        assertEquals(starter.gems + 12, updated.gems)
        assertEquals(300L, updated.totalLifetimeXp)
        assertTrue(updated.toArmoryState().playerLevel >= 2)
        assertEquals(0, updated.unlockedGlobalStage)
        assertEquals(3, updated.stageStars[0])
        assertEquals(4500, updated.bestScore)
        assertEquals(CampaignData.TOTAL_STAGES, updated.bestWave)
        assertEquals(120L, updated.totalPlaytimeSeconds)
        assertEquals(1, updated.totalWins)
        assertEquals(0, updated.totalLosses)
        assertTrue(updated.lastRewardTxnId.startsWith("sbx_rwd_"))
        assertEquals("", updated.playerId)
    }

    @Test
    fun `08 and 09 - sandbox never writes account settings to persistence and resets on new session`() {
        val prefs = GamePreferences(app())
        val initialPersisted = runBlocking { prefs.settings.first() }

        withSandboxVm { session1 ->
            session1.selectDifficulty(Difficulty.ELITE)
            session1.selectChapter(3)
            session1.selectMovementMode(MovementControlMode.FLOATING_JOYSTICK)
            session1.selectShootingMode(ShootingControlMode.MANUAL)
            session1.buyGear(GearSlot.GLOVES, GearSetId.PHANTOM)
            assertNotEquals(ProgressionSystem.STARTING_CREDITS, session1.armory.value.credits)
            assertEquals(1, session1.armory.value.resolvedGearItems().size)
            runBlocking { session1.flushAllOnExitAndAwait(pauseGame = false) }
        }

        val afterSession1Persisted = runBlocking { prefs.settings.first() }
        assertEquals(initialPersisted, afterSession1Persisted)

        withSandboxVm { session2 ->
            assertEquals(ProgressionSystem.STARTING_CREDITS, session2.armory.value.credits)
            assertEquals(ProgressionSystem.STARTING_GEMS, session2.armory.value.gems)
            assertEquals(0, session2.armory.value.resolvedGearItems().size)
            assertEquals(0, session2.unlockedGlobalStage.value)
            assertEquals("", session2.playerId.value)
        }
    }

    @Test
    fun `10 - legacy Guest data is purged and never migrated or restored into sandbox`() {
        val legacyPrefs = app().getSharedPreferences("rhd_guest_session_prefs", Context.MODE_PRIVATE)
        legacyPrefs.edit()
            .putString("guest_player_id", "RHD-GST-999999")
            .putInt("guest_credits", 99999)
            .putInt("guest_gems", 5000)
            .putInt("guest_unlocked_stage", 45)
            .commit()

        withSandboxVm { vm ->
            assertEquals("", vm.playerId.value)
            assertEquals(ProgressionSystem.STARTING_CREDITS, vm.armory.value.credits)
            assertEquals(ProgressionSystem.STARTING_GEMS, vm.armory.value.gems)
            assertEquals(0, vm.unlockedGlobalStage.value)
            assertFalse(legacyPrefs.contains("guest_player_id"))
            assertFalse(legacyPrefs.contains("guest_credits"))
        }
    }

    @Test
    fun `11 and 12 - disabling ENABLED restores mandatory auth and release builds never bypass auth`() {
        assertFalse(DevelopmentAccessConfig.isSandboxActive(isDebugBuild = true, enabled = false))
        assertFalse(DevelopmentAccessConfig.isSandboxActive(isDebugBuild = false, enabled = true))
        assertFalse(DevelopmentAccessConfig.isSandboxActive(isDebugBuild = false, enabled = false))

        val store = ViewModelStore()
        val unauthenticatedVm = GameViewModel(
            application = app(),
            repository = null,
            currentUserId = null,
            isLocalSandboxMode = false
        )
        store.put("unauth_vm", unauthenticatedVm)
        try {
            assertFalse(unauthenticatedVm.isLocalSandbox)
            assertFalse(unauthenticatedVm.isAuthenticated)
            assertFalse(unauthenticatedVm.isPlayUnlocked())

            unauthenticatedVm.openAuthPrompt()
            assertEquals(AuthPromptState.SignInRequired, unauthenticatedVm.authPrompt.value)
        } finally {
            store.clear()
        }
    }
}
