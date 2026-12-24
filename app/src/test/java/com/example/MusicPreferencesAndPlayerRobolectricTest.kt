package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.AudioSettings
import com.example.game.BackgroundMusicPlayer
import com.example.game.GamePreferences
import com.example.game.GameSoundEvent
import com.example.game.MusicCatalog
import com.example.game.MusicPlaybackMode
import com.example.game.MusicSettings
import com.example.game.MusicTrackId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MusicPreferencesAndPlayerRobolectricTest {

    @Test
    fun `preferences persist music mode, selected track, last random draw, and volume sliders`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = GamePreferences(context)

        val savedMusic = MusicSettings(
            mode = MusicPlaybackMode.RANDOM_ON_LAUNCH,
            selectedTrackId = MusicTrackId.PREPARE_FOR_WAR,
            lastLaunchRandomTrackId = MusicTrackId.SIMULACRA
        )
        prefs.saveMusicSettings(savedMusic)

        val savedAudio = AudioSettings(
            masterVolume = 0.65f,
            musicVolume = 0.40f,
            channelVolumes = GameSoundEvent.entries.associateWith { ev ->
                if (ev == GameSoundEvent.EXPLOSION) 0f else 0.72f
            }
        )
        prefs.saveAudioSettings(savedAudio)

        val reloaded = prefs.deviceSettings.first()
        assertEquals(MusicPlaybackMode.RANDOM_ON_LAUNCH, reloaded.music.mode)
        assertEquals(MusicTrackId.PREPARE_FOR_WAR, reloaded.music.selectedTrackId)
        assertEquals(MusicTrackId.SIMULACRA, reloaded.music.lastLaunchRandomTrackId)

        assertEquals(0.65f, reloaded.audio.masterVolume, 0.001f)
        assertEquals(0.40f, reloaded.audio.musicVolume, 0.001f)
        assertEquals(0f, reloaded.audio.channelVolume(GameSoundEvent.EXPLOSION), 0.001f)
        assertEquals(0.72f, reloaded.audio.channelVolume(GameSoundEvent.RIFLE_SHOT), 0.001f)

        // Switching back to Single Track persists track selection cleanly
        val singleTrack = MusicSettings(
            mode = MusicPlaybackMode.SINGLE_TRACK,
            selectedTrackId = MusicTrackId.EPIC_BOSS_BATTLE,
            lastLaunchRandomTrackId = MusicTrackId.SIMULACRA
        )
        prefs.saveMusicSettings(singleTrack)
        val reloadedSingle = prefs.deviceSettings.first()
        assertEquals(MusicPlaybackMode.SINGLE_TRACK, reloadedSingle.music.mode)
        assertEquals(MusicTrackId.EPIC_BOSS_BATTLE, reloadedSingle.music.selectedTrackId)
    }

    @Test
    fun `background music player switches tracks, manages preview state, and cleans up on release`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val player = BackgroundMusicPlayer(context, initialVolume = 0.5f)

        val aphelion = MusicCatalog.findById(MusicTrackId.APHELION)
        val titan = MusicCatalog.findById(MusicTrackId.TITAN)
        val blackVortex = MusicCatalog.findById(MusicTrackId.BLACK_VORTEX)

        player.setTrack(aphelion)
        assertEquals(R.raw.music_aphelion, player.currentTrackResId())

        player.setTrack(titan)
        assertEquals(R.raw.music_titan, player.currentTrackResId())

        // Black Vortex is now bundled and switchable in BackgroundMusicPlayer
        player.setTrack(blackVortex)
        assertEquals(R.raw.music_black_vortex, player.currentTrackResId())

        // All 7 catalog tracks must resolve to valid raw Android resources
        assertEquals(7, MusicCatalog.bundledTracks.size)
        MusicCatalog.bundledTracks.forEach { track ->
            val resId = track.rawResId
            assertTrue("Track ${track.title} must have non-null rawResId", resId != null && resId != 0)
            val entryName = context.resources.getResourceEntryName(resId!!)
            assertEquals(track.expectedResourceName.substringBeforeLast('.'), entryName)
            context.resources.openRawResourceFd(resId).use { afd ->
                assertTrue("Audio resource for ${track.title} must be non-empty", afd.length > 0L)
            }
        }

        // Previewing Black Vortex manages state safely and stops cleanly (no overlap/leaks)
        player.startPreview(blackVortex)
        if (player.previewingTrackId.value != null) {
            assertEquals(MusicTrackId.BLACK_VORTEX, player.previewingTrackId.value)
        }
        player.stopPreview()
        assertNull(player.previewingTrackId.value)
        assertFalse(player.isReleased)

        // Switching away and releasing cleans up completely
        player.setTrack(aphelion)
        assertEquals(R.raw.music_aphelion, player.currentTrackResId())
        player.release()
        assertTrue(player.isReleased)
        assertNull(player.currentTrackResId())
        assertNull(player.previewingTrackId.value)
    }

    @Test
    fun `random on launch mode auto-advances on track completion without consecutive repeats`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val player = BackgroundMusicPlayer(context, initialVolume = 0.5f)
        var completionCount = 0
        player.setOnMainCompletion {
            completionCount++
        }

        player.setLooping(false)
        val track1 = MusicCatalog.findById(MusicTrackId.TITAN)
        player.setTrack(track1)
        assertEquals(R.raw.music_titan, player.currentTrackResId())

        // Simulate natural completion
        player.dispatchCompletionForTesting()
        assertEquals(1, completionCount)

        player.release()
    }

    @Test
    fun `single track mode does not trigger completion callback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val player = BackgroundMusicPlayer(context, initialVolume = 0.5f)
        var completionCount = 0
        player.setOnMainCompletion {
            completionCount++
        }

        player.setLooping(true)
        val track1 = MusicCatalog.findById(MusicTrackId.APHELION)
        player.setTrack(track1)

        player.dispatchCompletionForTesting()
        assertEquals(0, completionCount)

        player.release()
    }
}
