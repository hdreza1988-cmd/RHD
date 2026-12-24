package com.example.game

import androidx.annotation.RawRes
import androidx.compose.runtime.Immutable
import com.example.R
import kotlin.random.Random

enum class MusicPlaybackMode(
    val displayName: String,
    val description: String
) {
    SINGLE_TRACK(
        displayName = "Single Track",
        description = "Plays your selected soundtrack continuously across every fresh launch until changed."
    ),
    RANDOM_ON_LAUNCH(
        displayName = "Random Track on Launch",
        description = "Draws a different bundled track at each fresh launch and never repeats the previous track consecutively."
    )
}

enum class MusicTrackId(val storageKey: String) {
    APHELION("aphelion"),
    TITAN("titan"),
    JUGGERNAUT("juggernaut"),
    PREPARE_FOR_WAR("prepare_for_war"),
    BLACK_VORTEX("black_vortex"),
    SIMULACRA("simulacra"),
    EPIC_BOSS_BATTLE("epic_boss_battle");

    companion object {
        fun fromStorageKey(key: String?): MusicTrackId? =
            entries.firstOrNull { it.storageKey == key || it.name == key }
    }
}

@Immutable
data class MusicTrackSpec(
    val id: MusicTrackId,
    val title: String,
    val composer: String,
    val moodTag: String,
    val durationLabel: String,
    val officialPageUrl: String,
    val licenseShortBadge: String,
    val licenseFullName: String,
    val licenseUrl: String,
    val attributionRequired: Boolean,
    val requiredCreditText: String,
    val commercialUseSummary: String,
    val restrictionsSummary: String,
    @RawRes val rawResId: Int?,
    val expectedResourceName: String
) {
    val isBundled: Boolean get() = rawResId != null
}

@Immutable
data class MusicSettings(
    val mode: MusicPlaybackMode = MusicPlaybackMode.RANDOM_ON_LAUNCH,
    val selectedTrackId: MusicTrackId = MusicCatalog.defaultTrackId,
    val lastLaunchRandomTrackId: MusicTrackId? = null
)

@Immutable
data class NowPlayingNotification(
    val track: MusicTrackSpec,
    val eventId: Long
)

data class SessionTrackResolution(
    val activeTrack: MusicTrackSpec?,
    val updatedLastLaunchRandomTrackId: MusicTrackId?
)

object MusicCatalog {
    val defaultTrackId: MusicTrackId = MusicTrackId.APHELION

    val allTracks: List<MusicTrackSpec> = listOf(
        MusicTrackSpec(
            id = MusicTrackId.APHELION,
            title = "Aphelion",
            composer = "Scott Buckley",
            moodTag = "Dark Sci-Fi Orchestral",
            durationLabel = "7:02",
            officialPageUrl = "https://www.scottbuckley.com.au/library/aphelion/",
            licenseShortBadge = "CC BY 4.0",
            licenseFullName = "Creative Commons Attribution 4.0 International (CC BY 4.0)",
            licenseUrl = "https://creativecommons.org/licenses/by/4.0/",
            attributionRequired = true,
            requiredCreditText = "\"Aphelion\" by Scott Buckley — released under CC-BY 4.0. www.scottbuckley.com.au",
            commercialUseSummary = "Commercial video game use, soundtrack synchronization, and Android APK distribution are permitted under CC BY 4.0 when attribution is displayed.",
            restrictionsSummary = "Attribution required. Cannot be resold standalone, uploaded as standalone music to streaming stores, or submitted to audio fingerprinting/Content ID.",
            rawResId = R.raw.music_aphelion,
            expectedResourceName = "music_aphelion.ogg"
        ),
        MusicTrackSpec(
            id = MusicTrackId.TITAN,
            title = "Titan",
            composer = "Scott Buckley",
            moodTag = "Epic Orchestral Brass",
            durationLabel = "2:56",
            officialPageUrl = "https://www.scottbuckley.com.au/library/titan/",
            licenseShortBadge = "CC BY 4.0",
            licenseFullName = "Creative Commons Attribution 4.0 International (CC BY 4.0)",
            licenseUrl = "https://creativecommons.org/licenses/by/4.0/",
            attributionRequired = true,
            requiredCreditText = "\"Titan\" by Scott Buckley — released under CC-BY 4.0. www.scottbuckley.com.au",
            commercialUseSummary = "Commercial video game use, soundtrack synchronization, and Android APK distribution are permitted under CC BY 4.0 when attribution is displayed.",
            restrictionsSummary = "Attribution required. Cannot be resold standalone, uploaded as standalone music to streaming stores, or submitted to audio fingerprinting/Content ID.",
            rawResId = R.raw.music_titan,
            expectedResourceName = "music_titan.ogg"
        ),
        MusicTrackSpec(
            id = MusicTrackId.JUGGERNAUT,
            title = "Juggernaut",
            composer = "Scott Buckley",
            moodTag = "Heavy War March",
            durationLabel = "3:42",
            officialPageUrl = "https://www.scottbuckley.com.au/library/juggernaut/",
            licenseShortBadge = "CC BY 4.0",
            licenseFullName = "Creative Commons Attribution 4.0 International (CC BY 4.0)",
            licenseUrl = "https://creativecommons.org/licenses/by/4.0/",
            attributionRequired = true,
            requiredCreditText = "\"Juggernaut\" by Scott Buckley — released under CC-BY 4.0. www.scottbuckley.com.au",
            commercialUseSummary = "Commercial video game use, soundtrack synchronization, and Android APK distribution are permitted under CC BY 4.0 when attribution is displayed.",
            restrictionsSummary = "Attribution required. Cannot be resold standalone, uploaded as standalone music to streaming stores, or submitted to audio fingerprinting/Content ID.",
            rawResId = R.raw.music_juggernaut,
            expectedResourceName = "music_juggernaut.ogg"
        ),
        MusicTrackSpec(
            id = MusicTrackId.PREPARE_FOR_WAR,
            title = "Prepare for War",
            composer = "Alexander Nakarada",
            moodTag = "War Drums & Battle Hymn",
            durationLabel = "4:36",
            officialPageUrl = "https://creatorchords.com/music/prepare-for-war/",
            licenseShortBadge = "CC BY 4.0",
            licenseFullName = "Creative Commons Attribution 4.0 International (CC BY 4.0)",
            licenseUrl = "https://creativecommons.org/licenses/by/4.0/",
            attributionRequired = true,
            requiredCreditText = "Music: Prepare for War by Alexander Nakarada (https://creatorchords.com) — Licensed under CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/)",
            commercialUseSummary = "Commercial video game use, monetization, and APK bundling are permitted free under CC BY 4.0 with required attribution (paid non-attribution licenses are also available).",
            restrictionsSummary = "Must display author attribution unless a paid non-attribution license is purchased. Cannot be redistributed or sold standalone.",
            rawResId = R.raw.music_prepare_for_war,
            expectedResourceName = "music_prepare_for_war.ogg"
        ),
        MusicTrackSpec(
            id = MusicTrackId.BLACK_VORTEX,
            title = "Black Vortex",
            composer = "Kevin MacLeod",
            moodTag = "High-Tension Combat",
            durationLabel = "2:50",
            officialPageUrl = "https://incompetech.com/music/royalty-free/index.html?isrc=USUAN1300037",
            licenseShortBadge = "CC BY 3.0",
            licenseFullName = "Creative Commons Attribution 3.0 Unported (CC BY 3.0)",
            licenseUrl = "https://creativecommons.org/licenses/by/3.0/",
            attributionRequired = true,
            requiredCreditText = "\"Black Vortex\" Kevin MacLeod (incompetech.com) — Licensed under Creative Commons: By Attribution 3.0 License (https://creativecommons.org/licenses/by/3.0/)",
            commercialUseSummary = "Commercial video game use, soundtrack synchronization, and Android APK distribution are permitted under CC BY 3.0 with attribution. Bundled from the verified Wikimedia Commons archive of the original Incompetech release (ISRC USUAN1300037).",
            restrictionsSummary = "Attribution required (credit Kevin MacLeod and incompetech.com). Cannot be resold standalone, uploaded as standalone music to streaming stores, or submitted to audio fingerprinting/Content ID.",
            rawResId = R.raw.music_black_vortex,
            expectedResourceName = "music_black_vortex.ogg"
        ),
        MusicTrackSpec(
            id = MusicTrackId.SIMULACRA,
            title = "Simulacra",
            composer = "Scott Buckley",
            moodTag = "Hybrid Synth Action",
            durationLabel = "3:54",
            officialPageUrl = "https://www.scottbuckley.com.au/library/simulacra/",
            licenseShortBadge = "CC BY 4.0",
            licenseFullName = "Creative Commons Attribution 4.0 International (CC BY 4.0)",
            licenseUrl = "https://creativecommons.org/licenses/by/4.0/",
            attributionRequired = true,
            requiredCreditText = "\"Simulacra\" by Scott Buckley — released under CC-BY 4.0. www.scottbuckley.com.au",
            commercialUseSummary = "Commercial video game use, soundtrack synchronization, and Android APK distribution are permitted under CC BY 4.0 when attribution is displayed.",
            restrictionsSummary = "Attribution required. Cannot be resold standalone, uploaded as standalone music to streaming stores, or submitted to audio fingerprinting/Content ID.",
            rawResId = R.raw.music_simulacra,
            expectedResourceName = "music_simulacra.ogg"
        ),
        MusicTrackSpec(
            id = MusicTrackId.EPIC_BOSS_BATTLE,
            title = "Epic Boss Battle",
            composer = "Juhani Junkala (SubspaceAudio)",
            moodTag = "Boss Siege Percussion",
            durationLabel = "2:03",
            officialPageUrl = "https://opengameart.org/content/boss-battle-music",
            licenseShortBadge = "CC0",
            licenseFullName = "CC0 1.0 Universal (Public Domain Dedication)",
            licenseUrl = "https://creativecommons.org/publicdomain/zero/1.0/",
            attributionRequired = false,
            requiredCreditText = "\"Epic Boss Battle\" by Juhani Junkala (SubspaceAudio).",
            commercialUseSummary = "Public Domain (CC0 1.0 Universal). Commercial video game use, APK bundling, modification, and worldwide distribution are permitted with zero restrictions.",
            restrictionsSummary = "No copyright restrictions or attribution mandate (optional credit shown out of courtesy; provided without warranty under CC0).",
            rawResId = R.raw.music_epic_boss_battle,
            expectedResourceName = "music_epic_boss_battle.ogg"
        )
    )

    val bundledTracks: List<MusicTrackSpec> = allTracks.filter { it.isBundled }

    val pendingTracks: List<MusicTrackSpec> = allTracks.filterNot { it.isBundled }

    private val byId: Map<MusicTrackId, MusicTrackSpec> = allTracks.associateBy { it.id }

    fun findById(id: MusicTrackId): MusicTrackSpec =
        byId[id] ?: allTracks.first()

    fun coerceBundledTrack(
        requestedId: MusicTrackId?,
        availableTracks: List<MusicTrackSpec> = bundledTracks
    ): MusicTrackSpec? {
        if (availableTracks.isEmpty()) return null
        return availableTracks.firstOrNull { it.id == requestedId } ?: availableTracks.first()
    }

    fun pickRandomLaunchTrack(
        lastPlayedTrackId: MusicTrackId?,
        availableTracks: List<MusicTrackSpec> = bundledTracks,
        random: Random = Random.Default
    ): MusicTrackSpec? {
        val playable = availableTracks.filter { it.isBundled }
        if (playable.isEmpty()) return null
        if (playable.size == 1) return playable.first()
        val candidates = playable.filter { it.id != lastPlayedTrackId }
            .ifEmpty { playable }
        return candidates[random.nextInt(candidates.size)]
    }

    /**
     * Advances to a new random bundled track while guaranteeing zero consecutive repeats
     * whenever at least 2 bundled tracks are available (and gracefully falling back to
     * the single available track if only 1 exists).
     */
    fun pickNextRandomTrack(
        currentTrackId: MusicTrackId?,
        lastPlayedTrackId: MusicTrackId? = null,
        availableTracks: List<MusicTrackSpec> = bundledTracks,
        random: Random = Random.Default
    ): MusicTrackSpec? {
        val playable = availableTracks.filter { it.isBundled }
        if (playable.isEmpty()) return null
        if (playable.size == 1) return playable.first()
        val excludeId = currentTrackId ?: lastPlayedTrackId
        val candidates = playable.filter { it.id != excludeId }
            .ifEmpty { playable }
        return candidates[random.nextInt(candidates.size)]
    }

    fun resolveSessionTrack(
        settings: MusicSettings,
        currentSessionTrackId: MusicTrackId?,
        availableTracks: List<MusicTrackSpec> = bundledTracks,
        random: Random = Random.Default
    ): SessionTrackResolution {
        if (availableTracks.isEmpty()) {
            return SessionTrackResolution(
                activeTrack = null,
                updatedLastLaunchRandomTrackId = settings.lastLaunchRandomTrackId
            )
        }
        return when (settings.mode) {
            MusicPlaybackMode.SINGLE_TRACK -> {
                val track = coerceBundledTrack(settings.selectedTrackId, availableTracks)
                SessionTrackResolution(
                    activeTrack = track,
                    updatedLastLaunchRandomTrackId = settings.lastLaunchRandomTrackId
                )
            }

            MusicPlaybackMode.RANDOM_ON_LAUNCH -> {
                val existing = availableTracks.firstOrNull { it.id == currentSessionTrackId }
                if (existing != null) {
                    SessionTrackResolution(
                        activeTrack = existing,
                        updatedLastLaunchRandomTrackId = settings.lastLaunchRandomTrackId
                    )
                } else {
                    val picked = pickRandomLaunchTrack(
                        lastPlayedTrackId = settings.lastLaunchRandomTrackId,
                        availableTracks = availableTracks,
                        random = random
                    )
                    SessionTrackResolution(
                        activeTrack = picked,
                        updatedLastLaunchRandomTrackId = picked?.id ?: settings.lastLaunchRandomTrackId
                    )
                }
            }
        }
    }
}
