package com.example.game

import androidx.compose.runtime.Immutable

/**
 * Selectable visual fidelity presets affecting combat particles, lighting blooms,
 * shadows, weather/dust atmosphere, ground decals, and screen shake intensity.
 */
enum class GraphicsPreset(
    val shortLabel: String,
    val displayName: String,
    val tagline: String,
    val particleScale: Float,
    val maxParticles: Int,
    val maxSmokePlumes: Int,
    val maxShellCasings: Int,
    val maxScorchDecals: Int,
    val ambientDustCount: Int,
    val shakeScale: Float,
    val showShadows: Boolean,
    val showGroundDecals: Boolean,
    val showCloudShadows: Boolean,
    val showSunShafts: Boolean,
    val showDynamicLighting: Boolean,
    val showBulletTrails: Boolean,
    val bloomMultiplier: Float
) {
    LOW(
        shortLabel = "LOW",
        displayName = "LOW • BATTERY SAVER",
        tagline = "Crisp silhouettes, no shadows or weather FX for maximum frame rate.",
        particleScale = 0.30f,
        maxParticles = 70,
        maxSmokePlumes = 12,
        maxShellCasings = 0,
        maxScorchDecals = 10,
        ambientDustCount = 0,
        shakeScale = 0.45f,
        showShadows = false,
        showGroundDecals = false,
        showCloudShadows = false,
        showSunShafts = false,
        showDynamicLighting = false,
        showBulletTrails = false,
        bloomMultiplier = 0.0f
    ),
    MEDIUM(
        shortLabel = "MED",
        displayName = "MEDIUM • BALANCED",
        tagline = "Ground shadows, shell casings & combat blasts with light atmosphere.",
        particleScale = 0.65f,
        maxParticles = 160,
        maxSmokePlumes = 32,
        maxShellCasings = 28,
        maxScorchDecals = 28,
        ambientDustCount = 16,
        shakeScale = 0.80f,
        showShadows = true,
        showGroundDecals = true,
        showCloudShadows = false,
        showSunShafts = false,
        showDynamicLighting = true,
        showBulletTrails = true,
        bloomMultiplier = 0.82f
    ),
    HIGH(
        shortLabel = "HIGH",
        displayName = "HIGH • TACTICAL HD",
        tagline = "Full sun shafts, drifting cloud shadows, glowing embers & rich lighting.",
        particleScale = 1.0f,
        maxParticles = 280,
        maxSmokePlumes = 64,
        maxShellCasings = 60,
        maxScorchDecals = 48,
        ambientDustCount = 36,
        shakeScale = 1.0f,
        showShadows = true,
        showGroundDecals = true,
        showCloudShadows = true,
        showSunShafts = true,
        showDynamicLighting = true,
        showBulletTrails = true,
        bloomMultiplier = 1.0f
    ),
    ULTRA(
        shortLabel = "ULTRA",
        displayName = "ULTRA • CINEMA MAX",
        tagline = "Dense explosion embers, extended debris, boosted light blooms & full atmosphere.",
        particleScale = 1.45f,
        maxParticles = 440,
        maxSmokePlumes = 96,
        maxShellCasings = 100,
        maxScorchDecals = 84,
        ambientDustCount = 58,
        shakeScale = 1.18f,
        showShadows = true,
        showGroundDecals = true,
        showCloudShadows = true,
        showSunShafts = true,
        showDynamicLighting = true,
        showBulletTrails = true,
        bloomMultiplier = 1.28f
    );

    fun scaledCount(baseCount: Int): Int {
        if (baseCount <= 0) return 0
        val raw = (baseCount * particleScale).toInt()
        return raw.coerceAtLeast(1)
    }
}

enum class SoundCategory(val label: String) {
    WEAPONS("WEAPONS"),
    COMBAT("COMBAT FX"),
    TACTICAL("TACTICAL & UI")
}

@Immutable
data class SoundChannelDescriptor(
    val event: GameSoundEvent,
    val title: String,
    val description: String,
    val category: SoundCategory,
    val baseGain: Float
)

object SoundCatalog {
    val channels: List<SoundChannelDescriptor> = listOf(
        SoundChannelDescriptor(
            event = GameSoundEvent.RIFLE_SHOT,
            title = "Rifle & Sidearm Fire",
            description = "Glock 17, AK-47, M4A1, FAMAS, M14",
            category = SoundCategory.WEAPONS,
            baseGain = 0.54f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.SMG_SHOT,
            title = "SMG & Rotary Fire",
            description = "MP5, Micro Uzi, P90, M249, Minigun",
            category = SoundCategory.WEAPONS,
            baseGain = 0.44f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.SHOTGUN_SHOT,
            title = "Heavy & Shotgun Blast",
            description = "Shotguns, Python, Barrett .50, RPG-7",
            category = SoundCategory.WEAPONS,
            baseGain = 0.78f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.ENEMY_SHOT,
            title = "Enemy Gunfire",
            description = "Incoming hostile shots & turrets",
            category = SoundCategory.WEAPONS,
            baseGain = 0.30f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.EXPLOSION,
            title = "Explosions & Mortars",
            description = "Grenades, rockets, barrel & tank blasts",
            category = SoundCategory.COMBAT,
            baseGain = 0.88f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.GRENADE_THROW,
            title = "Grenade Throw",
            description = "Fragmentation throw launch whoosh",
            category = SoundCategory.COMBAT,
            baseGain = 0.58f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.HIT_MARKER,
            title = "Hit Markers",
            description = "Crisp target impact confirmation tick",
            category = SoundCategory.COMBAT,
            baseGain = 0.38f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.ENEMY_DOWN,
            title = "Enemy Eliminations",
            description = "Kill confirmation drop cue",
            category = SoundCategory.COMBAT,
            baseGain = 0.58f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.PLAYER_HIT,
            title = "Damage Taken",
            description = "Shield & armor impact thud",
            category = SoundCategory.COMBAT,
            baseGain = 0.80f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.PICKUP,
            title = "Rewards & Pickups",
            description = "Medkits, shields, gear & shop purchases",
            category = SoundCategory.TACTICAL,
            baseGain = 0.60f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.RELOAD,
            title = "Weapon Reload",
            description = "Magazine eject & chamber lock cue",
            category = SoundCategory.TACTICAL,
            baseGain = 0.40f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.DASH,
            title = "Tactical Dash",
            description = "Evade boost air-rush sound",
            category = SoundCategory.TACTICAL,
            baseGain = 0.58f
        ),
        SoundChannelDescriptor(
            event = GameSoundEvent.WAVE_START,
            title = "Wave Alert Horn",
            description = "Incoming enemy wave warning horn",
            category = SoundCategory.TACTICAL,
            baseGain = 0.62f
        ),
        SoundChannelDescriptor(event = GameSoundEvent.SCIFI_PULSE, title = "Pulse Caster", description = "Hypersonic acoustic resonator pulse cue", category = SoundCategory.COMBAT, baseGain = 0.70f),
        SoundChannelDescriptor(event = GameSoundEvent.SCIFI_ORB, title = "Orb Weaver", description = "Porcelain plasma orb launch cue", category = SoundCategory.COMBAT, baseGain = 0.60f),
        SoundChannelDescriptor(event = GameSoundEvent.SCIFI_SPARK, title = "Spark Coil", description = "Tesla induction zigzag arc zap", category = SoundCategory.COMBAT, baseGain = 0.65f),
        SoundChannelDescriptor(event = GameSoundEvent.SCIFI_GLYPH, title = "Glyph Scribe", description = "Terrain energy sigil planting cue", category = SoundCategory.COMBAT, baseGain = 0.62f),
        SoundChannelDescriptor(event = GameSoundEvent.SCIFI_MIST, title = "Mist Alchemist", description = "Caustic vapor hazmat cloud hiss", category = SoundCategory.COMBAT, baseGain = 0.58f),
        SoundChannelDescriptor(event = GameSoundEvent.SCIFI_BOUNCE, title = "Bounce Striker", description = "Kinetic shock pad rebound thud", category = SoundCategory.COMBAT, baseGain = 0.64f),
        SoundChannelDescriptor(event = GameSoundEvent.SCIFI_ARC, title = "Arc Blade", description = "Chromium crescent scythe blade swish", category = SoundCategory.COMBAT, baseGain = 0.68f),
        SoundChannelDescriptor(event = GameSoundEvent.SCIFI_SPLIT, title = "Split Prism", description = "Amber quartz tri-star prism split", category = SoundCategory.COMBAT, baseGain = 0.66f),
        SoundChannelDescriptor(event = GameSoundEvent.SCIFI_WISP, title = "Wisp Keeper", description = "Soothing ivory gold homing wisp chime", category = SoundCategory.COMBAT, baseGain = 0.55f),
        SoundChannelDescriptor(event = GameSoundEvent.SCIFI_NOVA, title = "Nova Warden", description = "Supernova reactor star-fortress shockwave", category = SoundCategory.COMBAT, baseGain = 0.85f)
    )

    private val byEvent: Map<GameSoundEvent, SoundChannelDescriptor> =
        channels.associateBy { it.event }

    fun descriptorFor(event: GameSoundEvent): SoundChannelDescriptor =
        byEvent[event] ?: SoundChannelDescriptor(
            event = event,
            title = event.name,
            description = "",
            category = SoundCategory.TACTICAL,
            baseGain = 0.55f
        )
}

@Immutable
data class AudioSettings(
    val masterVolume: Float = 1.0f,
    val musicVolume: Float = 0.88f,
    val channelVolumes: Map<GameSoundEvent, Float> = defaultChannelVolumes()
) {
    fun channelVolume(event: GameSoundEvent): Float =
        (channelVolumes[event] ?: 1.0f).coerceIn(0f, 1f)

    fun effectiveMusicVolume(): Float =
        (BASE_MUSIC_GAIN * masterVolume.coerceIn(0f, 1f) * musicVolume.coerceIn(0f, 1f))
            .coerceIn(0f, 1f)

    fun shouldPlayMusic(): Boolean = effectiveMusicVolume() > SILENCE_EPSILON

    fun effectiveSfxGain(event: GameSoundEvent): Float {
        val base = SoundCatalog.descriptorFor(event).baseGain
        return (base * masterVolume.coerceIn(0f, 1f) * channelVolume(event))
            .coerceIn(0f, 1f)
    }

    fun isChannelAudible(event: GameSoundEvent): Boolean =
        effectiveSfxGain(event) > SILENCE_EPSILON

    fun isAudioAudible(): Boolean =
        masterVolume.coerceIn(0f, 1f) > SILENCE_EPSILON &&
            (musicVolume.coerceIn(0f, 1f) > SILENCE_EPSILON ||
                GameSoundEvent.entries.any { channelVolume(it) > SILENCE_EPSILON })

    companion object {
        const val BASE_MUSIC_GAIN = 0.62f
        const val SILENCE_EPSILON = 0.005f

        fun defaultChannelVolumes(): Map<GameSoundEvent, Float> =
            GameSoundEvent.entries.associateWith { 1.0f }

        fun migrateLegacy(
            legacyMasterEnabled: Boolean,
            masterVolume: Float,
            legacyMusicEnabled: Boolean,
            musicVolume: Float,
            legacyChannelEnabled: Map<GameSoundEvent, Boolean>,
            channelVolumes: Map<GameSoundEvent, Float>
        ): AudioSettings {
            val safeMaster = if (legacyMasterEnabled) masterVolume.coerceIn(0f, 1f) else 0f
            val safeMusic = if (legacyMusicEnabled) musicVolume.coerceIn(0f, 1f) else 0f
            val safeChannels = GameSoundEvent.entries.associateWith { event ->
                val wasEnabled = legacyChannelEnabled[event] ?: true
                if (wasEnabled) (channelVolumes[event] ?: 1.0f).coerceIn(0f, 1f) else 0f
            }
            return AudioSettings(
                masterVolume = safeMaster,
                musicVolume = safeMusic,
                channelVolumes = safeChannels
            )
        }
    }
}

@Immutable
data class DeviceSettings(
    val graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    val audio: AudioSettings = AudioSettings(),
    val music: MusicSettings = MusicSettings(),
    val adaptivePerformanceEnabled: Boolean = true
)
