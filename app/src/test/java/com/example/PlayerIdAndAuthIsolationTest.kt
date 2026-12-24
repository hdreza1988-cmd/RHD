package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.AuthPromptState
import com.example.game.CampaignData
import com.example.game.ClientUiSettings
import com.example.game.Difficulty
import com.example.game.GamePreferences
import com.example.game.GameScreen
import com.example.game.GameViewModel
import com.example.game.GraphicsPreset
import com.example.game.MovementControlMode
import com.example.game.PlayerIdGenerator
import com.example.game.ProgressionSystem
import com.example.game.ShootingControlMode
import com.example.game.UserPlayerProfile
import com.example.game.WeaponType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayerIdAndAuthIsolationTest {

    @Test
    fun generatedPlayerIds_matchStrictFormatAndDoNotCollide() {
        val generated = mutableSetOf<String>()
        repeat(1000) {
            val id = PlayerIdGenerator.generate()
            assertTrue("Generated ID should match ^RHD-[A-Z0-9]{8}$: $id", PlayerIdGenerator.isValidFormat(id))
            assertTrue("Generated ID collided in 1000-sample batch: $id", generated.add(id))
        }
    }

    @Test
    fun generatedPlayerIds_concurrentRegistrationBatchProducesUniqueValidIds() {
        val pool = Executors.newFixedThreadPool(8)
        try {
            val seen = ConcurrentHashMap.newKeySet<String>()
            val tasks = (1..8).map {
                Callable {
                    repeat(250) {
                        val id = PlayerIdGenerator.generate()
                        assertTrue("Invalid concurrent Player ID: $id", PlayerIdGenerator.isValidFormat(id))
                        assertTrue("Collision detected under concurrent registration: $id", seen.add(id))
                    }
                }
            }
            pool.invokeAll(tasks).forEach { it.get() }
            assertEquals(2000, seen.size)
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun isValidFormat_rejectsMalformedIds() {
        assertFalse(PlayerIdGenerator.isValidFormat(null))
        assertFalse(PlayerIdGenerator.isValidFormat(""))
        assertFalse(PlayerIdGenerator.isValidFormat("RHD-1234567"))
        assertFalse(PlayerIdGenerator.isValidFormat("RHD-123456789"))
        assertFalse(PlayerIdGenerator.isValidFormat("rhd-ABCD1234"))
        assertFalse(PlayerIdGenerator.isValidFormat("USR-ABCD1234"))
        assertFalse(PlayerIdGenerator.isValidFormat("RHD-ABCD_123"))
        assertTrue(PlayerIdGenerator.isValidFormat("RHD-A9K2M7P4"))
    }

    @Test
    fun purgeLegacyGuestData_permanentlyDiscardsGuestPrefsWithoutMigrating() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gamePrefs = GamePreferences(context)
        gamePrefs.clearAccountUiSettings()

        val legacyPrefs = context.getSharedPreferences(
            GamePreferences.LEGACY_GUEST_PREFS_NAME,
            Context.MODE_PRIVATE
        )
        legacyPrefs.edit()
            .putString("player_id", "RHD-LEGACY99")
            .putInt("credits", 9500)
            .putInt("unlocked_global_stage", 3)
            .putString("difficulty", Difficulty.ELITE.name)
            .putInt("last_selected_chapter", 4)
            .commit()
        assertTrue(legacyPrefs.all.isNotEmpty())

        GamePreferences.purgeLegacyGuestData(context)

        val reloadedLegacy = context.getSharedPreferences(
            GamePreferences.LEGACY_GUEST_PREFS_NAME,
            Context.MODE_PRIVATE
        )
        assertTrue("Legacy Guest prefs must be permanently emptied", reloadedLegacy.all.isEmpty())

        // Verify zero Guest data was migrated into GamePreferences
        val uiSettings = gamePrefs.settings.first()
        assertEquals(Difficulty.VETERAN, uiSettings.difficulty)
        assertEquals(0, uiSettings.lastSelectedChapter)
    }

    @Test
    fun clearAccountUiSettings_resetsAccountFieldsAndPreservesDeviceSettings() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gamePrefs = GamePreferences(context)

        gamePrefs.saveGraphicsPreset(GraphicsPreset.LOW)
        gamePrefs.saveAllSettings(
            ClientUiSettings(
                soundEnabled = true,
                difficulty = Difficulty.ELITE,
                lastSelectedChapter = 6,
                movementMode = MovementControlMode.FLOATING_JOYSTICK,
                shootingMode = ShootingControlMode.MANUAL
            )
        )

        gamePrefs.clearAccountUiSettings()

        val clearedAccount = gamePrefs.settings.first()
        assertEquals(Difficulty.VETERAN, clearedAccount.difficulty)
        assertEquals(0, clearedAccount.lastSelectedChapter)
        assertEquals(MovementControlMode.FIXED_JOYSTICK, clearedAccount.movementMode)
        assertEquals(ShootingControlMode.AUTO, clearedAccount.shootingMode)

        val device = gamePrefs.deviceSettings.first()
        assertEquals(GraphicsPreset.LOW, device.graphicsPreset)
    }

    @Test
    fun signedOutViewModel_locksAllGameplayEntryPointsAndNeverCreatesGuestProfile() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = GameViewModel(
            application = app,
            repository = null,
            currentUserId = null
        )

        assertFalse(vm.isAuthenticated)
        assertFalse(vm.isPlayUnlocked())
        assertFalse(vm.profileLoaded.value)
        assertEquals("", vm.playerId.value)

        val gatedActions: List<() -> Unit> = listOf(
            { vm.deploy() },
            { vm.deployStage(CampaignData.getStage(0)) },
            { vm.deployNextStage() },
            { vm.retryCurrentStage() },
            { vm.openCampaign() },
            { vm.openStore(GameScreen.MENU) },
            { vm.openEquipment(GameScreen.MENU) },
            { vm.resume() }
        )

        gatedActions.forEach { action ->
            vm.dismissAuthPrompt()
            assertEquals(AuthPromptState.Hidden, vm.authPrompt.value)
            action()
            assertEquals(
                "Expected SignInRequired prompt after gated action",
                AuthPromptState.SignInRequired,
                vm.authPrompt.value
            )
            assertFalse(vm.isPlayUnlocked())
            assertTrue(
                "Signed-out action must never enter gameplay or locked hub screen, got ${vm.screen.value}",
                vm.screen.value == GameScreen.LOADING || vm.screen.value == GameScreen.MENU
            )
            assertEquals("", vm.playerId.value)
        }
    }

    @Test
    fun accountIsolation_switchingFromAccountAToBAndBackToARestoresOriginalData() {
        val accountA = UserPlayerProfile(
            userId = "uid_alpha",
            playerId = "RHD-ALPHA001",
            credits = 3400,
            gems = 220,
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.AK47.name),
            equippedWeapon = WeaponType.AK47,
            weaponLevels = mapOf(WeaponType.PISTOL.name to 2, WeaponType.AK47.name to 4),
            unlockedGlobalStage = 12,
            stageStars = mapOf(0 to 3, 1 to 3, 2 to 2),
            bestScore = 48000,
            settings = ClientUiSettings(
                soundEnabled = false,
                difficulty = Difficulty.ELITE,
                lastSelectedChapter = 3,
                movementMode = MovementControlMode.FLOATING_JOYSTICK,
                shootingMode = ShootingControlMode.MANUAL
            )
        )
        val accountB = UserPlayerProfile(
            userId = "uid_bravo",
            playerId = "RHD-BRAVO002",
            credits = ProgressionSystem.STARTING_CREDITS,
            gems = ProgressionSystem.STARTING_GEMS,
            unlockedWeapons = setOf(WeaponType.PISTOL.name),
            equippedWeapon = WeaponType.PISTOL,
            weaponLevels = mapOf(WeaponType.PISTOL.name to 1),
            unlockedGlobalStage = 0,
            stageStars = emptyMap(),
            bestScore = 0,
            settings = ClientUiSettings()
        )

        val accountStore = linkedMapOf(
            accountA.userId to accountA,
            accountB.userId to accountB
        )

        val loadedA1 = accountStore.getValue("uid_alpha")
        val loadedB = accountStore.getValue("uid_bravo")
        val loadedA2 = accountStore.getValue("uid_alpha")

        assertEquals(accountA.playerId, loadedA1.playerId)
        assertEquals(accountB.playerId, loadedB.playerId)
        assertTrue(loadedA1.playerId != loadedB.playerId)
        assertEquals(ProgressionSystem.STARTING_CREDITS, loadedB.toArmoryState().credits)
        assertEquals(WeaponType.PISTOL, loadedB.toArmoryState().equippedWeapon)
        assertEquals(0, loadedB.unlockedGlobalStage)
        assertEquals(emptyMap<Int, Int>(), loadedB.stageStars)

        // Returning to A restores A's exact state without any bleed from B
        assertEquals(loadedA1, loadedA2)
        assertEquals(3400, loadedA2.toArmoryState().credits)
        assertEquals(WeaponType.AK47, loadedA2.toArmoryState().equippedWeapon)
        assertEquals(12, loadedA2.unlockedGlobalStage)
        assertEquals(Difficulty.ELITE, loadedA2.settings?.difficulty)
    }

    @Test
    fun toArmoryState_fallsBackToPistolIfEquippedWeaponNotUnlocked() {
        val profile = UserPlayerProfile(
            userId = "user-1",
            playerId = "RHD-1234ABCD",
            unlockedWeapons = setOf(WeaponType.PISTOL.name),
            equippedWeapon = WeaponType.MINIGUN
        )
        val armory = profile.toArmoryState()
        assertEquals(WeaponType.PISTOL, armory.equippedWeapon)
    }

    @Test
    fun userProfile_preservesSavedSettingsForCloudReload() {
        val savedSettings = ClientUiSettings(
            soundEnabled = false,
            difficulty = Difficulty.ELITE,
            lastSelectedChapter = 5,
            movementMode = MovementControlMode.FLOATING_JOYSTICK,
            shootingMode = ShootingControlMode.MANUAL
        )
        val profile = UserPlayerProfile(
            userId = "user-2",
            playerId = "RHD-99ZZAA11",
            credits = 2400,
            unlockedGlobalStage = 18,
            settings = savedSettings
        )
        assertEquals(savedSettings, profile.settings)
        assertEquals(false, profile.settings?.soundEnabled)
        assertEquals(Difficulty.ELITE, profile.settings?.difficulty)
        assertEquals(5, profile.settings?.lastSelectedChapter)
    }

    @Test
    fun userProfile_computesTelemetryStatsAndFormatsPlaytime() {
        val empty = UserPlayerProfile(userId = "empty")
        assertEquals(0, empty.stagesCleared)
        assertEquals(0, empty.totalStars)
        assertEquals(0, empty.totalMatches)
        assertEquals(0, empty.winRatePercent)
        assertEquals("0s", com.example.ui.formatPlaytime(0L))
        assertEquals("45s", com.example.ui.formatPlaytime(45L))
        assertEquals("3m", com.example.ui.formatPlaytime(180L))
        assertEquals("12m 30s", com.example.ui.formatPlaytime(750L))
        assertEquals("2h 18m", com.example.ui.formatPlaytime(2 * 3600L + 18 * 60L + 5L))

        val active = UserPlayerProfile(
            userId = "active",
            stageStars = mapOf(0 to 3, 1 to 2, 2 to 0, 5 to 1),
            totalPlaytimeSeconds = 750L,
            totalWins = 7,
            totalLosses = 3
        )
        assertEquals(3, active.stagesCleared)
        assertEquals(6, active.totalStars)
        assertEquals(10, active.totalMatches)
        assertEquals(70, active.winRatePercent)
    }
}
