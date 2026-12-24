package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.AppVersionInfo
import com.example.game.AudioSettings
import com.example.game.BackgroundMusicPlayer
import com.example.game.GameScreen
import com.example.game.HomeMusicPolicy
import com.example.game.MusicCatalog
import com.example.game.MusicTrackId
import com.example.game.VersionHistoryCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Properties

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeMusicPolicyAndVersioningTest {

    @Test
    fun `music plays continuously across all lobby screens and in pause menu, stops during gameplay and post-match`() {
        val audible = AudioSettings(masterVolume = 1.0f, musicVolume = 0.8f)

        val expectedAllowed = setOf(
            GameScreen.LOADING,
            GameScreen.MENU,
            GameScreen.CAMPAIGN,
            GameScreen.STORE,
            GameScreen.EQUIPMENT,
            GameScreen.PROFILE,
            GameScreen.PAUSED
        )
        val expectedStopped = setOf(
            GameScreen.PLAYING,
            GameScreen.STAGE_CLEAR,
            GameScreen.GAME_OVER
        )

        GameScreen.entries.forEach { screen ->
            val shouldAllow = screen in expectedAllowed
            assertEquals("Unexpected screen allowance for $screen", shouldAllow, HomeMusicPolicy.isHomeMusicScreenAllowed(screen))
            assertEquals(
                "Unexpected lobby classification for $screen",
                screen in expectedAllowed && screen != GameScreen.PAUSED,
                HomeMusicPolicy.isLobbyScreen(screen)
            )
            assertEquals(
                "Unexpected foreground policy for $screen",
                shouldAllow,
                HomeMusicPolicy.shouldPlayHomeMusic(
                    isAppInForeground = true,
                    screen = screen,
                    audioSettings = audible
                )
            )
        }
        assertEquals(GameScreen.entries.toSet(), expectedAllowed + expectedStopped)
    }

    @Test
    fun `backgrounding or zero music or master volume produces complete silence`() {
        val audible = AudioSettings(masterVolume = 0.8f, musicVolume = 0.7f)

        listOf(GameScreen.LOADING, GameScreen.MENU, GameScreen.CAMPAIGN, GameScreen.PAUSED).forEach { screen ->
            assertFalse(
                HomeMusicPolicy.shouldPlayHomeMusic(
                    isAppInForeground = false,
                    screen = screen,
                    audioSettings = audible
                )
            )
            assertFalse(
                HomeMusicPolicy.shouldPlayHomeMusic(
                    isAppInForeground = true,
                    screen = screen,
                    audioSettings = audible.copy(musicVolume = 0f)
                )
            )
            assertFalse(
                HomeMusicPolicy.shouldPlayHomeMusic(
                    isAppInForeground = true,
                    screen = screen,
                    audioSettings = audible.copy(masterVolume = 0f)
                )
            )
        }
        assertEquals(0f, audible.copy(musicVolume = 0f).effectiveMusicVolume(), 0.0001f)
        assertEquals(0f, audible.copy(masterVolume = 0f).effectiveMusicVolume(), 0.0001f)
    }

    @Test
    fun `lobby navigation preserves session while gameplay stops immediately and pause or lobby exit resumes without duplicates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val player = BackgroundMusicPlayer(context, initialVolume = 0.6f)
        val audio = AudioSettings(masterVolume = 1.0f, musicVolume = 0.75f)
        try {
            val aphelion = MusicCatalog.findById(MusicTrackId.APHELION)
            player.setTrack(aphelion)

            // 1. Navigating through all Lobby screens keeps playback active seamlessly without restarting
            val lobbyTour = listOf(
                GameScreen.LOADING,
                GameScreen.MENU,
                GameScreen.CAMPAIGN,
                GameScreen.STORE,
                GameScreen.EQUIPMENT,
                GameScreen.PROFILE,
                GameScreen.MENU
            )
            lobbyTour.forEach { screen ->
                val allow = HomeMusicPolicy.shouldPlayHomeMusic(true, screen, audio)
                assertTrue("Lobby screen $screen must allow music", allow)
                player.setShouldPlay(allow)
                assertTrue(player.isMainPlaybackWanted())
            }
            val initialCreatedCount = player.createdMainPlayerCount

            // 2. Entering active gameplay stops playback immediately (zero fade-out tail)
            val allowPlaying = HomeMusicPolicy.shouldPlayHomeMusic(true, GameScreen.PLAYING, audio)
            assertFalse(allowPlaying)
            player.setShouldPlay(allowPlaying)
            assertFalse(player.isMainPlaybackWanted())
            assertFalse(player.isMainMusicPlaying())
            assertEquals(R.raw.music_aphelion, player.currentTrackResId())

            // 3. Opening Pause Menu during gameplay resumes playback without creating duplicate MediaPlayer
            val allowPaused = HomeMusicPolicy.shouldPlayHomeMusic(true, GameScreen.PAUSED, audio)
            assertTrue(allowPaused)
            player.setShouldPlay(allowPaused)
            assertTrue(player.isMainPlaybackWanted())
            assertTrue(player.createdMainPlayerCount <= initialCreatedCount + 1)

            // 4. Resuming gameplay immediately stops music again
            player.setShouldPlay(HomeMusicPolicy.shouldPlayHomeMusic(true, GameScreen.PLAYING, audio))
            assertFalse(player.isMainPlaybackWanted())
            assertFalse(player.isMainMusicPlaying())

            // 5. Exiting gameplay back to Lobby resumes automatically
            player.setShouldPlay(HomeMusicPolicy.shouldPlayHomeMusic(true, GameScreen.MENU, audio))
            assertTrue(player.isMainPlaybackWanted())
            assertTrue(player.activeMainPlayerCount <= 1)

            // 6. Setting zero volume stops playback immediately even if active
            player.setShouldPlay(HomeMusicPolicy.shouldPlayHomeMusic(true, GameScreen.MENU, audio))
            player.setTargetVolume(0f)
            assertFalse(player.isMainPlaybackWanted())
            assertFalse(player.isMainMusicPlaying())

            // 7. Background pauseImmediate halts playback cleanly
            player.setTargetVolume(0.7f)
            player.setShouldPlay(HomeMusicPolicy.shouldPlayHomeMusic(true, GameScreen.MENU, audio))
            player.pauseImmediate()
            assertFalse(player.isMainPlaybackWanted())
            assertFalse(player.isMainMusicPlaying())
        } finally {
            player.release()
        }
    }

    @Test
    fun `build version metadata matches semantic version properties and latest version history record`() {
        assertTrue(BuildConfig.VERSION_CODE >= 24)
        assertEquals(BuildConfig.VERSION_NAME, AppVersionInfo.versionName)
        assertEquals(BuildConfig.VERSION_CODE, AppVersionInfo.versionCode)
        assertEquals("v${BuildConfig.VERSION_NAME}", AppVersionInfo.displayTag)
        assertTrue(Regex("""^\d+\.\d+\.\d+$""").matches(BuildConfig.VERSION_NAME))

        val latestHistory = VersionHistoryCatalog.latestRecord()
        assertEquals(BuildConfig.VERSION_CODE, latestHistory.versionCode)
        assertEquals(BuildConfig.VERSION_NAME, latestHistory.versionName)
        assertEquals(latestHistory.versionCode, VersionHistoryCatalog.recordsNewestFirst().first().versionCode)

        val candidates = listOf(
            File("version.properties"),
            File("../version.properties")
        )
        val propsFile = candidates.firstOrNull { it.exists() }
        if (propsFile != null) {
            val props = Properties().apply { propsFile.inputStream().use { load(it) } }
            val major = props.getProperty("VERSION_MAJOR").trim().toInt()
            val minor = props.getProperty("VERSION_MINOR").trim().toInt()
            val patch = props.getProperty("VERSION_PATCH").trim().toInt()
            val code = props.getProperty("VERSION_CODE").trim().toInt()
            assertEquals("$major.$minor.$patch", BuildConfig.VERSION_NAME)
            assertEquals(code, BuildConfig.VERSION_CODE)
        }
    }
}
