package com.example

import com.example.game.AudioSettings
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.GameEngine
import com.example.game.GameSoundEvent
import com.example.game.GraphicsPreset
import com.example.game.MusicCatalog
import com.example.game.MusicPlaybackMode
import com.example.game.MusicSettings
import com.example.game.MusicTrackId
import com.example.game.SoundCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SettingsModelsTest {

    @Test
    fun `sound catalog covers every GameSoundEvent cleanly`() {
        val catalogEvents = SoundCatalog.channels.map { it.event }
        assertEquals(GameSoundEvent.entries.size, catalogEvents.size)
        assertEquals(GameSoundEvent.entries.toSet(), catalogEvents.toSet())
    }

    @Test
    fun `slider-only audio settings silence master, music, and single channels at zero percent`() {
        val base = AudioSettings(
            masterVolume = 0.8f,
            musicVolume = 0.5f,
            channelVolumes = GameSoundEvent.entries.associateWith { event ->
                when (event) {
                    GameSoundEvent.ENEMY_SHOT -> 0f
                    GameSoundEvent.EXPLOSION -> 0.5f
                    else -> 1.0f
                }
            }
        )

        assertTrue(base.shouldPlayMusic())
        assertEquals(AudioSettings.BASE_MUSIC_GAIN * 0.8f * 0.5f, base.effectiveMusicVolume(), 0.001f)
        assertEquals(0f, base.effectiveSfxGain(GameSoundEvent.ENEMY_SHOT), 0.001f)
        assertFalse(base.isChannelAudible(GameSoundEvent.ENEMY_SHOT))

        val expectedExplosion = SoundCatalog.descriptorFor(GameSoundEvent.EXPLOSION).baseGain * 0.8f * 0.5f
        assertEquals(expectedExplosion, base.effectiveSfxGain(GameSoundEvent.EXPLOSION), 0.001f)
        assertTrue(base.isChannelAudible(GameSoundEvent.EXPLOSION))

        val expectedPickup = SoundCatalog.descriptorFor(GameSoundEvent.PICKUP).baseGain * 0.8f
        assertEquals(expectedPickup, base.effectiveSfxGain(GameSoundEvent.PICKUP), 0.001f)

        // 0% Master silences music and all 13 SFX channels
        val zeroMaster = base.copy(masterVolume = 0f)
        assertFalse(zeroMaster.shouldPlayMusic())
        assertFalse(zeroMaster.isAudioAudible())
        assertEquals(0f, zeroMaster.effectiveMusicVolume(), 0.001f)
        GameSoundEvent.entries.forEach { event ->
            assertEquals(0f, zeroMaster.effectiveSfxGain(event), 0.001f)
            assertFalse(zeroMaster.isChannelAudible(event))
        }

        // 0% Music silences only music while keeping SFX active
        val zeroMusic = base.copy(musicVolume = 0f)
        assertFalse(zeroMusic.shouldPlayMusic())
        assertEquals(0f, zeroMusic.effectiveMusicVolume(), 0.001f)
        assertTrue(zeroMusic.isAudioAudible())
        assertTrue(zeroMusic.effectiveSfxGain(GameSoundEvent.RIFLE_SHOT) > 0f)
    }

    @Test
    fun `legacy audio migration preserves active volumes and converts disabled flags to zero`() {
        val migrated = AudioSettings.migrateLegacy(
            legacyMasterEnabled = true,
            masterVolume = 0.76f,
            legacyMusicEnabled = false,
            musicVolume = 0.64f,
            legacyChannelEnabled = mapOf(
                GameSoundEvent.RELOAD to false,
                GameSoundEvent.RIFLE_SHOT to true
            ),
            channelVolumes = mapOf(
                GameSoundEvent.RELOAD to 0.85f,
                GameSoundEvent.RIFLE_SHOT to 0.42f
            )
        )

        assertEquals(0.76f, migrated.masterVolume, 0.001f)
        assertEquals(0f, migrated.musicVolume, 0.001f)
        assertEquals(0f, migrated.channelVolume(GameSoundEvent.RELOAD), 0.001f)
        assertEquals(0.42f, migrated.channelVolume(GameSoundEvent.RIFLE_SHOT), 0.001f)
        assertEquals(1.0f, migrated.channelVolume(GameSoundEvent.EXPLOSION), 0.001f)

        val migratedMasterMuted = AudioSettings.migrateLegacy(
            legacyMasterEnabled = false,
            masterVolume = 0.9f,
            legacyMusicEnabled = true,
            musicVolume = 0.5f,
            legacyChannelEnabled = emptyMap(),
            channelVolumes = emptyMap()
        )
        assertEquals(0f, migratedMasterMuted.masterVolume, 0.001f)
        assertEquals(0.5f, migratedMasterMuted.musicVolume, 0.001f)
    }

    @Test
    fun `music catalog includes exact seven tracks with verified license and credit metadata`() {
        val tracks = MusicCatalog.allTracks
        assertEquals(7, tracks.size)
        assertEquals(
            listOf(
                "Aphelion",
                "Titan",
                "Juggernaut",
                "Prepare for War",
                "Black Vortex",
                "Simulacra",
                "Epic Boss Battle"
            ),
            tracks.map { it.title }
        )

        // Verify exact license & attribution metadata
        val aphelion = MusicCatalog.findById(MusicTrackId.APHELION)
        assertEquals("Scott Buckley", aphelion.composer)
        assertEquals("CC BY 4.0", aphelion.licenseShortBadge)
        assertTrue(aphelion.attributionRequired)
        assertTrue(aphelion.requiredCreditText.contains("www.scottbuckley.com.au"))
        assertTrue(aphelion.isBundled)

        val prepareForWar = MusicCatalog.findById(MusicTrackId.PREPARE_FOR_WAR)
        assertEquals("Alexander Nakarada", prepareForWar.composer)
        assertEquals("CC BY 4.0", prepareForWar.licenseShortBadge)
        assertTrue(prepareForWar.requiredCreditText.contains("creatorchords.com"))
        assertTrue(prepareForWar.isBundled)

        val blackVortex = MusicCatalog.findById(MusicTrackId.BLACK_VORTEX)
        assertEquals("Kevin MacLeod", blackVortex.composer)
        assertEquals("CC BY 3.0", blackVortex.licenseShortBadge)
        assertTrue(blackVortex.requiredCreditText.contains("incompetech.com"))
        assertTrue(blackVortex.isBundled)
        assertEquals(R.raw.music_black_vortex, blackVortex.rawResId)
        assertEquals("2:50", blackVortex.durationLabel)
        assertEquals("music_black_vortex.ogg", blackVortex.expectedResourceName)

        val bossBattle = MusicCatalog.findById(MusicTrackId.EPIC_BOSS_BATTLE)
        assertEquals("Juhani Junkala (SubspaceAudio)", bossBattle.composer)
        assertEquals("CC0", bossBattle.licenseShortBadge)
        assertFalse(bossBattle.attributionRequired)
        assertTrue(bossBattle.requiredCreditText.contains("Juhani Junkala"))
        assertTrue(bossBattle.isBundled)

        // All 7 tracks are now bundled and playable; pending list must be empty
        assertEquals(7, MusicCatalog.bundledTracks.size)
        assertTrue(MusicCatalog.bundledTracks.any { it.id == MusicTrackId.BLACK_VORTEX })
        assertTrue(MusicCatalog.pendingTracks.isEmpty())

        tracks.forEach { track ->
            assertTrue("Track ${track.title} missing official URL", track.officialPageUrl.startsWith("https://"))
            assertTrue("Track ${track.title} missing license URL", track.licenseUrl.startsWith("https://creativecommons.org/"))
            assertTrue("Track ${track.title} missing credit text", track.requiredCreditText.isNotBlank())
            assertTrue("Track ${track.title} missing commercial summary", track.commercialUseSummary.isNotBlank())
        }
    }

    @Test
    fun `random on launch picks only bundled tracks and avoids repeating previous launch track`() {
        val rng = Random(20261220)
        var lastId: MusicTrackId? = MusicTrackId.APHELION
        val seen = mutableSetOf<MusicTrackId>()

        repeat(400) {
            val picked = MusicCatalog.pickRandomLaunchTrack(
                lastPlayedTrackId = lastId,
                availableTracks = MusicCatalog.bundledTracks,
                random = rng
            )
            assertNotNull(picked)
            assertTrue(picked!!.isBundled)
            assertNotEquals("Must not immediately repeat previous launch track", lastId, picked.id)
            seen.add(picked.id)
            lastId = picked.id
        }

        // Uniform draw over 400 launches must visit all 7 bundled tracks including Black Vortex
        assertEquals(MusicCatalog.bundledTracks.map { it.id }.toSet(), seen)
        assertTrue(seen.contains(MusicTrackId.BLACK_VORTEX))

        // NEXT RANDOM must also rotate across all 7 tracks without consecutive repeats
        val nextSeen = mutableSetOf<MusicTrackId>()
        var currentNext: MusicTrackId? = MusicTrackId.BLACK_VORTEX
        repeat(400) {
            val picked = MusicCatalog.pickNextRandomTrack(
                currentTrackId = currentNext,
                availableTracks = MusicCatalog.bundledTracks,
                random = rng
            )
            assertNotNull(picked)
            assertTrue(picked!!.isBundled)
            assertNotEquals("NEXT RANDOM must not repeat current track", currentNext, picked.id)
            nextSeen.add(picked.id)
            currentNext = picked.id
        }
        assertEquals(MusicCatalog.bundledTracks.map { it.id }.toSet(), nextSeen)
    }

    @Test
    fun `session track stays stable during gameplay navigation and pause when random mode is active`() {
        val settings = MusicSettings(
            mode = MusicPlaybackMode.RANDOM_ON_LAUNCH,
            selectedTrackId = MusicTrackId.APHELION,
            lastLaunchRandomTrackId = MusicTrackId.TITAN
        )

        // Fresh launch resolves a new track not equal to TITAN
        val launchResolution = MusicCatalog.resolveSessionTrack(
            settings = settings,
            currentSessionTrackId = null,
            random = Random(42)
        )
        val chosen = launchResolution.activeTrack
        assertNotNull(chosen)
        assertNotEquals(MusicTrackId.TITAN, chosen!!.id)
        assertEquals(chosen.id, launchResolution.updatedLastLaunchRandomTrackId)

        // Subsequent screen transitions / pause-resume / stage transitions preserve same track
        val afterResume = MusicCatalog.resolveSessionTrack(
            settings = settings.copy(lastLaunchRandomTrackId = chosen.id),
            currentSessionTrackId = chosen.id,
            random = Random(999)
        )
        assertEquals(chosen.id, afterResume.activeTrack?.id)

        // Single track mode strictly plays selected track and coerces unbundled tracks safely
        val singleResolution = MusicCatalog.resolveSessionTrack(
            settings = MusicSettings(
                mode = MusicPlaybackMode.SINGLE_TRACK,
                selectedTrackId = MusicTrackId.JUGGERNAUT
            ),
            currentSessionTrackId = chosen.id
        )
        assertEquals(MusicTrackId.JUGGERNAUT, singleResolution.activeTrack?.id)

        // Single track mode selects Black Vortex cleanly now that it is bundled
        val blackVortexSingle = MusicCatalog.resolveSessionTrack(
            settings = MusicSettings(
                mode = MusicPlaybackMode.SINGLE_TRACK,
                selectedTrackId = MusicTrackId.BLACK_VORTEX
            ),
            currentSessionTrackId = chosen.id
        )
        assertEquals(MusicTrackId.BLACK_VORTEX, blackVortexSingle.activeTrack?.id)
        assertEquals(R.raw.music_black_vortex, blackVortexSingle.activeTrack?.rawResId)

        // Coercing an unavailable track from a restricted list falls back cleanly
        val fallbackTrack = MusicCatalog.coerceBundledTrack(
            requestedId = MusicTrackId.BLACK_VORTEX,
            availableTracks = listOf(MusicCatalog.findById(MusicTrackId.APHELION))
        )
        assertNotNull(fallbackTrack)
        assertEquals(MusicTrackId.APHELION, fallbackTrack!!.id)

        // Single-track random fallback returns the sole available track
        val singleRandomFallback = MusicCatalog.pickNextRandomTrack(
            currentTrackId = MusicTrackId.APHELION,
            availableTracks = listOf(MusicCatalog.findById(MusicTrackId.APHELION))
        )
        assertEquals(MusicTrackId.APHELION, singleRandomFallback?.id)
    }

    @Test
    fun `graphics presets scale VFX budgets monotonically and engine clamps pools`() {
        val ordered = listOf(
            GraphicsPreset.LOW,
            GraphicsPreset.MEDIUM,
            GraphicsPreset.HIGH,
            GraphicsPreset.ULTRA
        )
        for (i in 0 until ordered.lastIndex) {
            val lower = ordered[i]
            val higher = ordered[i + 1]
            assertTrue(lower.particleScale < higher.particleScale)
            assertTrue(lower.maxParticles < higher.maxParticles)
            assertTrue(lower.maxSmokePlumes < higher.maxSmokePlumes)
            assertTrue(lower.maxShellCasings < higher.maxShellCasings)
            assertTrue(lower.maxScorchDecals < higher.maxScorchDecals)
            assertTrue(lower.ambientDustCount < higher.ambientDustCount)
        }

        val engine = GameEngine()
        engine.applyGraphicsPreset(GraphicsPreset.ULTRA)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        assertEquals(GraphicsPreset.ULTRA, engine.graphicsPreset)
        assertEquals(0, engine.ambientDust.size)

        val combatStage = CampaignData.createSequentialStage(
            chapterIndex = 0,
            stageNumber = 2,
            mapTheme = com.example.game.StageMapTheme.DESERT_MILITARY,
            isEmptySandboxMap = false
        )
        engine.startStage(combatStage, Difficulty.VETERAN)
        assertEquals(GraphicsPreset.ULTRA.ambientDustCount, engine.ambientDust.size)

        engine.applyGraphicsPreset(GraphicsPreset.LOW)
        assertEquals(GraphicsPreset.LOW, engine.graphicsPreset)
        assertTrue(engine.ambientDust.size <= GraphicsPreset.LOW.ambientDustCount)
        assertTrue(engine.shellCasings.size <= GraphicsPreset.LOW.maxShellCasings)
        assertTrue(engine.particles.size <= GraphicsPreset.LOW.maxParticles)
    }
}
