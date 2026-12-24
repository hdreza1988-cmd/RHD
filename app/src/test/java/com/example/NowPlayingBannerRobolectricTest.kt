package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.game.*
import com.example.ui.NowPlayingBanner
import com.example.ui.theme.RhdTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NowPlayingBannerRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun app(): Application = ApplicationProvider.getApplicationContext()

    @Test
    fun `default music playback mode is RANDOM_ON_LAUNCH and preserves existing SINGLE_TRACK preference`() = runBlocking {
        val defaultSettings = MusicSettings()
        assertEquals(MusicPlaybackMode.RANDOM_ON_LAUNCH, defaultSettings.mode)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = GamePreferences(context)
        prefs.clearMusicPreferencesForTesting()

        // Reading without explicit write returns RANDOM_ON_LAUNCH
        val fresh = prefs.deviceSettings.first()
        assertEquals(MusicPlaybackMode.RANDOM_ON_LAUNCH, fresh.music.mode)

        // Saving SINGLE_TRACK persists and is not overwritten by random default
        val savedSingle = MusicSettings(
            mode = MusicPlaybackMode.SINGLE_TRACK,
            selectedTrackId = MusicTrackId.TITAN
        )
        prefs.saveMusicSettings(savedSingle)

        val reloaded = prefs.deviceSettings.first()
        assertEquals(MusicPlaybackMode.SINGLE_TRACK, reloaded.music.mode)
        assertEquals(MusicTrackId.TITAN, reloaded.music.selectedTrackId)
    }

    @Test
    fun `viewmodel emits now playing notification on launch, track switch, and next random, and supports dismissal`() {
        SessionMusicHolder.reset()
        val store = ViewModelStore()
        val vm = GameViewModel(
            application = app(),
            repository = null,
            currentUserId = null,
            isLocalSandboxMode = true
        )
        store.put("now_playing_vm", vm)

        try {
            val deadline = System.currentTimeMillis() + 10_000L
            while (System.currentTimeMillis() < deadline && !vm.profileLoaded.value) {
                Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            }
            assertTrue(vm.profileLoaded.value)

            // Initial launch emitted notification
            val initialNotif = vm.nowPlayingNotification.value
            assertNotNull(initialNotif)
            val firstTrack = initialNotif!!.track
            assertTrue(firstTrack.isBundled)

            // Selecting the identical track must NOT re-emit notification
            val eventId1 = initialNotif.eventId
            vm.selectMusicTrack(firstTrack.id)
            assertEquals(eventId1, vm.nowPlayingNotification.value?.eventId)

            // Skip to next random music track emits new notification with incremented eventId
            vm.skipToNextRandomMusicTrack()
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            val nextRandomNotif = vm.nowPlayingNotification.value
            assertNotNull(nextRandomNotif)
            assertTrue(nextRandomNotif!!.eventId > eventId1)
            assertNotEquals(firstTrack.id, nextRandomNotif.track.id)

            // Dismissing with matching eventId clears notification
            vm.dismissNowPlayingNotification(nextRandomNotif.eventId)
            assertNull(vm.nowPlayingNotification.value)

            // Switching to another track emits again
            val otherTrack = MusicCatalog.bundledTracks.first { it.id != nextRandomNotif.track.id }
            vm.selectMusicTrack(otherTrack.id)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            val trackSwitchNotif = vm.nowPlayingNotification.value
            assertNotNull(trackSwitchNotif)
            assertEquals(otherTrack.id, trackSwitchNotif!!.track.id)

            // Dismissing with stale eventId does NOT dismiss current notification
            vm.dismissNowPlayingNotification(99999L)
            assertNotNull(vm.nowPlayingNotification.value)
        } finally {
            store.clear()
            SessionMusicHolder.reset()
        }
    }

    @Test
    fun `now playing banner renders track metadata and does not block clicks on underlying controls`() {
        val titan = MusicCatalog.findById(MusicTrackId.TITAN)
        val notification = NowPlayingNotification(track = titan, eventId = 1L)
        var backgroundButtonClicked = false

        composeRule.setContent {
            RhdTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Underlying clickable element positioned directly at TopCenter beneath the banner
                    Button(
                        onClick = { backgroundButtonClicked = true },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .testTag("underlying_top_button")
                    ) {
                        Text("Underlying Action")
                    }

                    // Top-center non-blocking notification banner
                    NowPlayingBanner(
                        notification = notification,
                        visible = true,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Banner and labels displayed properly
        composeRule.onNodeWithTag("now_playing_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("now_playing_title").assertIsDisplayed()
        composeRule.onNodeWithTag("now_playing_composer").assertIsDisplayed()
        composeRule.onNodeWithText("Titan").assertIsDisplayed()
        composeRule.onNodeWithText("Scott Buckley").assertIsDisplayed()

        // Click underlying button right beneath banner region; banner must NOT intercept or block touch events
        composeRule.onNodeWithTag("underlying_top_button").performClick()
        composeRule.waitForIdle()
        assertTrue("NowPlayingBanner must be strictly non-blocking for pointer events", backgroundButtonClicked)
    }

    @Test
    @Config(qualifiers = "w800dp-h400dp-land")
    fun `now playing banner adapts cleanly in wide landscape`() {
        val aphelion = MusicCatalog.findById(MusicTrackId.APHELION)
        val notification = NowPlayingNotification(track = aphelion, eventId = 2L)

        composeRule.setContent {
            RhdTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    NowPlayingBanner(
                        notification = notification,
                        visible = true,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("now_playing_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Aphelion").assertIsDisplayed()
    }

    @Test
    fun `music player scenario 1 and 2 - setting play intent before track preparation queues intent and starts automatically once track is set`() {
        val player = BackgroundMusicPlayer(app(), initialVolume = 0.75f)
        try {
            // 1. Calling setShouldPlay(true) before track set queues intent
            player.setShouldPlay(true)
            assertTrue(player.isMainPlaybackWanted())
            assertFalse(player.isMainMusicPlaying())
            assertNull(player.currentTrackResId())

            // 2. Setting track starts playback immediately because play intent is already queued
            val track = MusicCatalog.findById(MusicTrackId.TITAN)
            player.setTrack(track)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
            assertNotNull(player.currentTrackResId())
            assertTrue(player.isMainPlaybackWanted())
            assertTrue(player.isMainMusicPlaying())
        } finally {
            player.release()
        }
    }

    @Test
    fun `music player scenario 3 and 4 - volume silence stops playback without losing intent and restoring volume resumes`() {
        val player = BackgroundMusicPlayer(app(), initialVolume = 0.8f)
        try {
            val track = MusicCatalog.findById(MusicTrackId.APHELION)
            player.setTrack(track)
            player.setShouldPlay(true)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
            assertTrue(player.isMainMusicPlaying())

            // 3. setTargetVolume(0f) silences immediately, retains track assignment & intent
            player.setTargetVolume(0f)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            assertFalse(player.isMainMusicPlaying())
            assertEquals(track.rawResId, player.currentTrackResId())

            // 4. Restoring volume immediately resumes playback
            player.setTargetVolume(0.8f)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
            assertTrue(player.isMainMusicPlaying())
        } finally {
            player.release()
        }
    }

    @Test
    fun `music player scenario 5 and 6 - preview mutually excludes main BGM and stopping preview restores main BGM`() {
        val player = BackgroundMusicPlayer(app(), initialVolume = 0.8f)
        try {
            val mainTrack = MusicCatalog.findById(MusicTrackId.TITAN)
            val previewTrack = MusicCatalog.findById(MusicTrackId.SIMULACRA)
            player.setTrack(mainTrack)
            player.setShouldPlay(true)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
            assertTrue(player.isMainMusicPlaying())

            // 5. Starting preview pauses main BGM with zero overlap
            player.startPreview(previewTrack)
            assertEquals(MusicTrackId.SIMULACRA, player.previewingTrackId.value)
            assertFalse(player.isMainMusicPlaying())

            // 6. Stopping preview automatically resumes main BGM
            player.stopPreview()
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
            assertNull(player.previewingTrackId.value)
            assertTrue(player.isMainMusicPlaying())
        } finally {
            player.release()
        }
    }

    @Test
    fun `music player scenario 7 and 8 - audio focus loss transient and permanent handling`() {
        val player = BackgroundMusicPlayer(app(), initialVolume = 0.8f)
        try {
            val mainTrack = MusicCatalog.findById(MusicTrackId.TITAN)
            player.setTrack(mainTrack)
            player.setShouldPlay(true)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
            assertTrue(player.isMainMusicPlaying())

            // 7. Transient focus loss pauses main BGM
            player.dispatchAudioFocusChangeForTesting(android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            assertTrue(player.isPausedByAudioFocusForTesting())
            assertFalse(player.isMainMusicPlaying())

            // Focus gain resumes main BGM
            player.dispatchAudioFocusChangeForTesting(android.media.AudioManager.AUDIOFOCUS_GAIN)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
            assertFalse(player.isPausedByAudioFocusForTesting())
            assertTrue(player.isMainMusicPlaying())

            // 8. Permanent focus loss stops playback cleanly
            player.dispatchAudioFocusChangeForTesting(android.media.AudioManager.AUDIOFOCUS_LOSS)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            assertFalse(player.isMainMusicPlaying())
        } finally {
            player.release()
        }
    }
}
