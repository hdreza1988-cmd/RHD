package com.example.game

import androidx.compose.runtime.Immutable
import com.example.BuildConfig

/**
 * Single authoritative runtime accessor for the compiled build version,
 * backed directly by root `version.properties` via Gradle `BuildConfig`.
 */
object AppVersionInfo {
    val versionName: String
        get() = BuildConfig.VERSION_NAME

    val versionCode: Int
        get() = BuildConfig.VERSION_CODE

    val displayTag: String
        get() = "v$versionName"
}

/**
 * Internal change classification kept exclusively for developer reference and
 * historical tracking across updates. Never displayed in player-facing UI.
 */
enum class ChangeCategory(val label: String) {
    NEW_FEATURES("New Features"),
    IMPROVEMENTS("Improvements"),
    BUG_FIXES("Bug Fixes"),
    REMOVALS("Removals"),
    TECHNICAL_CHANGES("Technical Changes")
}

/**
 * Player-friendly change categories displayed inside the in-game Version History.
 * Contains zero technical or implementation terminology.
 */
enum class PlayerFacingCategory(val label: String) {
    NEW_FEATURES("New Features"),
    GAMEPLAY_IMPROVEMENTS("Improvements"),
    BUG_FIXES("Bug Fixes"),
    CONTENT_CHANGES("Changes & Updates")
}

@Immutable
data class PlayerFacingChangeItem(
    val category: PlayerFacingCategory,
    val title: String,
    val description: String
)

/**
 * Internal-only technical record retained for developer reference so past changes
 * can be reviewed accurately during future manual updates. Never rendered in UI.
 */
@Immutable
data class VersionChangeEntry(
    val category: ChangeCategory,
    val title: String,
    val description: String,
    val affectedFeatures: List<String>,
    val changedFiles: List<String>,
    val dependencies: List<String> = emptyList(),
    val technicalNotes: String = ""
)

@Immutable
data class VersionRecord(
    val versionName: String,
    val versionCode: Int,
    val releaseDate: String,
    // Player-facing changelog fields (safe to render in UI)
    val publicSummary: String,
    val publicChanges: List<PlayerFacingChangeItem>,
    val publicPreservedSummary: String,
    // Internal tracking fields (retained strictly for rollback & comparison; never shown in UI)
    val summary: String,
    val changes: List<VersionChangeEntry>,
    val preservedSystemsSummary: String
) {
    val displayVersion: String
        get() = "v$versionName"

    fun allChangedFiles(): List<String> =
        changes.flatMap { it.changedFiles }.distinct()

    fun allAffectedFeatures(): List<String> =
        changes.flatMap { it.affectedFeatures }.distinct()

    fun allDependencies(): List<String> =
        changes.flatMap { it.dependencies }.distinct()
}

/**
 * Permanent chronological changelog of all implemented RHD versions.
 * Entries must only be appended (never deleted or overwritten).
 * Internal records stay completely separated from player-facing descriptions.
 */
object VersionHistoryCatalog {

    val records: List<VersionRecord> = listOf(
        VersionRecord(
            versionName = "1.0.0",
            versionCode = 1,
            releaseDate = "2026-12-20",
            publicSummary = "Initial launch of RHD with tactical top-down combat, full campaign progression, gear upgrades, graphics options, and customizable audio.",
            publicPreservedSummary = "Top-down combat, campaign stages, weapons, shop, gear crafting, graphics presets, audio mixer, soundtrack selector, and player profile.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Campaign Missions & Tactical Combat",
                    description = "Battle through 10 chapters and 150 stages with responsive top-down controls, varied enemy squads, boss encounters, and victory celebrations."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Weapons, Shop & Gear Crafting",
                    description = "Unlock and upgrade 15 weapons, manage your tactical loadout across 5 gear slots, and combine matching gear to forge higher rarities."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Graphics Presets & Audio Controls",
                    description = "Choose between Low, Medium, High, and Ultra visual presets, adjust every individual sound effect independently, and pick from 7 soundtrack options."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Player Profile & Account Support",
                    description = "Track your stats, stage clears, wins, losses, and playtime, with optional account linking to safeguard your progress."
                )
            ),
            summary = "Initial RHD top-down tactical action baseline release.",
            preservedSystemsSummary = "Top-down combat engine, 150-stage campaign, armory, store, gear crafting, 4 graphics presets, 13-channel audio mixer, and 7-track music selector.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Top-Down Campaign, Armory & Tactical Combat",
                    description = "Launched core top-down combat across 10 chapters and 150 stages, 15 unlockable weapons, 5-slot rarity gear forging, Victory/Game Over flows, and Guest/Google profile sync.",
                    affectedFeatures = listOf("Combat Engine", "150-Stage Campaign", "Store & Armory", "Equipment & Gear", "Profile & Auth"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/CampaignData.kt",
                        "app/src/main/java/com/example/game/DifficultyProgression.kt",
                        "app/src/main/java/com/example/game/ArmoryData.kt",
                        "app/src/main/java/com/example/game/GearModels.kt",
                        "app/src/main/java/com/example/game/PlayerProfileRepository.kt",
                        "app/src/main/java/com/example/ui/TitleOverlay.kt",
                        "app/src/main/java/com/example/ui/VictoryOverlay.kt"
                    ),
                    technicalNotes = "Baseline gameplay and persistence schema."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Graphics Presets, 13-Channel SFX Mixer & Soundtrack",
                    description = "Added LOW/MEDIUM/HIGH/ULTRA graphics presets, 13 individual SFX channel sliders, and 7 selectable soundtrack entries with CC BY 4.0 / CC0 licensing credits.",
                    affectedFeatures = listOf("Graphics Presets", "Audio Mixer", "Music Selection", "System Settings"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/SettingsModels.kt",
                        "app/src/main/java/com/example/game/MusicCatalog.kt",
                        "app/src/main/java/com/example/game/SoundEffects.kt",
                        "app/src/main/java/com/example/game/BackgroundMusicPlayer.kt",
                        "app/src/main/java/com/example/ui/SystemSettingsModal.kt",
                        "app/src/main/java/com/example/ui/MusicSettingsSection.kt"
                    ),
                    dependencies = listOf("Top-Down Campaign, Armory & Tactical Combat"),
                    technicalNotes = "Bundled raw soundtrack resources and SoundPool mixer."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.TECHNICAL_CHANGES,
                    title = "Top-Down Rendering & Preferences Pipeline",
                    description = "Implemented Compose Canvas top-down battlefield renderer, DataStore preferences, and ViewModel state management.",
                    affectedFeatures = listOf("Top-Down Renderer", "Settings Persistence"),
                    changedFiles = listOf(
                        "app/build.gradle.kts",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/main/java/com/example/game/GamePreferences.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/PlayerRenderer.kt",
                        "app/src/main/java/com/example/ui/EnemyRenderer.kt"
                    ),
                    technicalNotes = "Initial Compose UI and MVVM state architecture."
                )
            )
        ),
        VersionRecord(
            versionName = "1.0.1",
            versionCode = 2,
            releaseDate = "2026-12-20",
            publicSummary = "Restored the classic top-down battlefield camera, tightened music stop timing, and kept all graphics presets and saved progress intact.",
            publicPreservedSummary = "Classic top-down gameplay, all four graphics presets, full sound and music controls, weapons, gear, and saved player progress.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.CONTENT_CHANGES,
                    title = "Classic Top-Down View Restored",
                    description = "Removed the experimental angled camera option so every battle always uses the crisp, familiar top-down view."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Cleaner Visual & Settings Consistency",
                    description = "Refined battlefield presentation and unified version numbering while preserving Low, Medium, High, and Ultra graphics presets."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.BUG_FIXES,
                    title = "Immediate Music Cut-Off on Transition",
                    description = "Fixed lingering audio fade-out so background music stops promptly instead of trailing into quiet moments."
                )
            ),
            summary = "Full Top-Down restoration, immediate music cut-off, and semantic versioning rules.",
            preservedSystemsSummary = "Top-down combat & controls, all 4 graphics presets (LOW/MEDIUM/HIGH/ULTRA), 13 SFX channels, 7-track music catalog, and player save data.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.REMOVALS,
                    title = "Removed Experimental 2.5D Camera Mode",
                    description = "Deleted the experimental 2.5D camera projection, 2.5D renderer, Display Mode settings options, DataStore key, badges, and 2.5D-specific tests.",
                    affectedFeatures = listOf("Display Mode Setting", "2.5D Camera Projection", "2.5D Renderer"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/Camera25DProjection.kt",
                        "app/src/main/java/com/example/ui/Experimental25DRenderer.kt",
                        "app/src/test/java/com/example/Experimental25DModeTest.kt",
                        "app/src/test/java/com/example/DisplayModePreferencesRobolectricTest.kt"
                    ),
                    dependencies = listOf("Top-Down Rendering & Preferences Pipeline"),
                    technicalNotes = "Reverted experimental projection completely back to original top-down world coordinates."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Restored Pure Top-Down Battlefield & Versioning",
                    description = "Restored direct top-down rendering in BattlefieldCanvas and introduced single-source versioning via version.properties and Settings header badge.",
                    affectedFeatures = listOf("Top-Down Camera", "Semantic Versioning", "Settings Version Badge"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/build.gradle.kts",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/SystemSettingsModal.kt",
                        "app/src/main/java/com/example/ui/PauseGameOverOverlays.kt",
                        "app/src/main/java/com/example/ui/TitleOverlay.kt"
                    ),
                    technicalNotes = "Introduced root version.properties read by Gradle."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.BUG_FIXES,
                    title = "Eliminated Background Music Fade-Out Tail",
                    description = "Removed delayed fadeOutAndPause so stopping music pauses immediately without audio leaking into gameplay.",
                    affectedFeatures = listOf("Background Music Player"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/BackgroundMusicPlayer.kt",
                        "app/src/main/java/com/example/MainActivity.kt"
                    ),
                    dependencies = listOf("Graphics Presets, 13-Channel SFX Mixer & Soundtrack"),
                    technicalNotes = "Replaced async fade-out coroutine with synchronous pause and focus release."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.TECHNICAL_CHANGES,
                    title = "Removed DisplayMode Persistence & Added Policy Tests",
                    description = "Cleaned DisplayMode properties from SettingsModels, GamePreferences, GameViewModel, and strings.xml; added HomeMusicPolicyAndVersioningTest.",
                    affectedFeatures = listOf("Preferences", "Unit & Robolectric Tests"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/SettingsModels.kt",
                        "app/src/main/java/com/example/game/GamePreferences.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/main/res/values/strings.xml",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt"
                    ),
                    dependencies = listOf("Removed Experimental 2.5D Camera Mode"),
                    technicalNotes = "DataStore key removal and Robolectric regression tests."
                )
            )
        ),
        VersionRecord(
            versionName = "1.1.0",
            versionCode = 3,
            releaseDate = "2026-12-20",
            publicSummary = "Added in-game Version History, a subtle version label beneath the RHD title, and seamless music playback across lobby screens and the Pause Menu.",
            publicPreservedSummary = "Top-down combat, all graphics presets, sound effects, music selection, campaign progress, weapons, gear, and player profile.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Version History in Settings",
                    description = "Check past releases and see what changed directly from the lobby Settings panel."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Current Version Display",
                    description = "The active game version now appears cleanly right below the RHD title on the main screen."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Continuous Lobby & Pause Menu Music",
                    description = "Background music now plays smoothly across all lobby menus, stops instantly when a mission starts or resumes, and stays available while paused."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.BUG_FIXES,
                    title = "Smoother Audio Handling on App Switch",
                    description = "Music now pauses reliably when leaving the app and picks back up properly when you return to an eligible screen."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Safe Version Restore Preview",
                    description = "View a confirmation preview of changes before requesting restoration to an earlier version, with safeguards against unsafe changes."
                )
            ),
            summary = "Version History & Safe Rollback system, main-menu version label under RHD, and continuous Lobby/Pause music lifecycle.",
            preservedSystemsSummary = "Top-down presentation, all 4 graphics presets, all SFX & music mixer controls, campaign progression, armory, and cloud/guest player profiles.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Version History & Detailed Changelog UI",
                    description = "Added a dedicated Version History section in System Settings and Lobby Settings displaying chronological releases.",
                    affectedFeatures = listOf("Version History Tab", "Lobby Settings Quick Entry", "Categorized Changelog"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/main/java/com/example/ui/VersionHistorySection.kt",
                        "app/src/main/java/com/example/ui/SystemSettingsModal.kt",
                        "app/src/main/java/com/example/ui/TitleOverlay.kt"
                    ),
                    dependencies = listOf("Restored Pure Top-Down Battlefield & Versioning"),
                    technicalNotes = "Wired into SystemSettingsModal and TitleOverlay SettingsSectionCard."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Current Version Label Beneath RHD Title",
                    description = "Added a subtle version label immediately below the top-left RHD title driven directly by BuildConfig.VERSION_NAME.",
                    affectedFeatures = listOf("Main Menu Header", "Version Display"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/TitleOverlay.kt",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Restored Pure Top-Down Battlefield & Versioning"),
                    technicalNotes = "Reads AppVersionInfo.displayTag derived from version.properties."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Safe Version Rollback Preview & Verification Gate",
                    description = "Added rollback diff planner computing post-target removals, requiring explicit confirmation, creating a new rollback record, and refusing destructive action when snapshots/VCS history are missing.",
                    affectedFeatures = listOf("Safe Version Rollback", "Rollback Diff Preview"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/main/java/com/example/ui/VersionHistorySection.kt"
                    ),
                    dependencies = listOf("Version History & Detailed Changelog UI"),
                    technicalNotes = "Uses full-viewport Compose Dialog to prevent clipping on landscape phones."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Continuous Lobby & Pause Menu Background Music",
                    description = "Updated centralized music policy so background music plays uninterrupted across Loading, Main Menu, Campaign, Profile, Store, Equipment, and lobby overlays; stops immediately on gameplay start and resume; and may play while paused.",
                    affectedFeatures = listOf("Lobby Music Continuity", "Pause Menu Music", "Immediate Gameplay Cutoff"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/BackgroundMusicPlayer.kt",
                        "app/src/main/java/com/example/MainActivity.kt"
                    ),
                    dependencies = listOf("Eliminated Background Music Fade-Out Tail"),
                    technicalNotes = "Tracks single MediaPlayer creation/active count in BackgroundMusicPlayer."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.BUG_FIXES,
                    title = "Lifecycle Coalescing & Preview Cleanup on Transition",
                    description = "Ensured rapid ON_PAUSE/ON_RESUME transitions immediately restore exact music policy and halted lingering preview audio when entering active gameplay.",
                    affectedFeatures = listOf("Lifecycle Audio Restore", "Preview Isolation"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/java/com/example/game/BackgroundMusicPlayer.kt"
                    ),
                    dependencies = listOf("Continuous Lobby & Pause Menu Background Music"),
                    technicalNotes = "rememberUpdatedState keeps lifecycle observer synced with latest screen and volume."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.TECHNICAL_CHANGES,
                    title = "Version Bump 1.1.0 & Regression Test Suite",
                    description = "Incremented version.properties to 1.1.0 (versionCode = 3), updated VERSIONING.md and strings.xml, and added regression tests for music continuity, UI version display, changelog integrity, and rollback safety.",
                    affectedFeatures = listOf("Gradle Version Sync", "Regression Tests"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/res/values/strings.xml",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt"
                    ),
                    technicalNotes = "Minor release bump."
                )
            )
        ),
        VersionRecord(
            versionName = "1.1.1",
            versionCode = 4,
            releaseDate = "2026-12-20",
            publicSummary = "Polished the Version History and rollback screens to show clear, player-friendly release notes without clutter.",
            publicPreservedSummary = "Top-down gameplay, lobby and Pause Menu music behavior, all graphics presets, sound mixer controls, campaign progress, weapons, and gear.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Clearer Player-Facing Release Notes",
                    description = "Streamlined the Version History view and restore preview so every update is explained in simple, easy-to-read game terms."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.CONTENT_CHANGES,
                    title = "Cleaner Restore Confirmation Window",
                    description = "Removed distracting internal details from the version restore confirmation while keeping clear safeguards around your progress and settings."
                )
            ),
            summary = "Separated internal technical version records from the player-facing Version History and rollback UI.",
            preservedSystemsSummary = "Top-down presentation, continuous Lobby/Pause music lifecycle, all 4 graphics presets, 13 SFX channels, 7-track music catalog, campaign progress, and player profiles.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Strict Separation of Player-Facing & Internal Changelog Data",
                    description = "Added PlayerFacingCategory and PlayerFacingChangeItem fields on VersionRecord, kept internal file lists/dependencies/technical notes exclusively in code, and hid all internal paths, build codes, and technical labels from UI.",
                    affectedFeatures = listOf("Version History Privacy", "Player-Facing Changelog", "Internal Change Tracking"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/main/java/com/example/ui/VersionHistorySection.kt",
                        "app/src/main/java/com/example/ui/SystemSettingsModal.kt",
                        "app/src/main/res/values/strings.xml"
                    ),
                    dependencies = listOf("Version History & Detailed Changelog UI", "Safe Version Rollback Preview & Verification Gate"),
                    technicalNotes = "Removed file-list accordion, CODE pills, technical category block, and raw paths from Compose UI."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.BUG_FIXES,
                    title = "Sanitized Rollback Limitation Messaging",
                    description = "Replaced technical VCS/APK wording in RuntimeUnsupportedSnapshotStore with a plain-language player-facing explanation while keeping full safety blocking intact.",
                    affectedFeatures = listOf("Safe Version Rollback"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/main/java/com/example/ui/VersionHistorySection.kt"
                    ),
                    dependencies = listOf("Safe Version Rollback Preview & Verification Gate"),
                    technicalNotes = "Guarantees no internal implementation details appear in rollback confirmation or feedback banners."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.TECHNICAL_CHANGES,
                    title = "Version Bump 1.1.1 & Privacy Regression Tests",
                    description = "Incremented version.properties to 1.1.1 (versionCode = 4), updated VERSIONING.md, and added automated assertions verifying zero technical/path leakage in player-facing UI.",
                    affectedFeatures = listOf("Semantic Versioning", "Privacy & Regression Tests"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt"
                    ),
                    dependencies = listOf("Strict Separation of Player-Facing & Internal Changelog Data"),
                    technicalNotes = "Patch release bump."
                )
            )
        ),
        VersionRecord(
            versionName = "1.1.2",
            versionCode = 5,
            releaseDate = "2026-12-20",
            publicSummary = "Version History is now a clean, read-only release log that opens directly when you tap the version number beneath the RHD title.",
            publicPreservedSummary = "Top-down gameplay, lobby and Pause Menu music behavior, all graphics presets, sound mixer controls, campaign progress, weapons, and gear.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Tap the Version Number to View Updates",
                    description = "Tap the version label right below RHD on the main screen to open the release notes at any time, newest updates first."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.CONTENT_CHANGES,
                    title = "Simpler Settings & Read-Only History",
                    description = "Removed Version History from Settings and made the release log strictly read-only so you can browse past updates without extra buttons."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.BUG_FIXES,
                    title = "Instant Silence at Zero Music Volume",
                    description = "Setting music or master volume to zero now stops background music immediately even during startup."
                )
            ),
            summary = "Converted Version History to a strictly read-only modal opened by tapping the version label beneath RHD, removed Version History from Settings, removed in-game rollback/restoration code, and hardened instant zero-volume silence.",
            preservedSystemsSummary = "Top-down presentation, continuous Lobby/Pause music lifecycle, all 4 graphics presets, 13 SFX channels, 7-track music catalog, campaign progress, and player profiles.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Direct Clickable Version Label & Read-Only Modal",
                    description = "Made the subtle version label beneath RHD clickable with a 48dp accessible touch target to open a dedicated read-only VersionHistoryModal displaying releases newest-first with zero editing or restore controls.",
                    affectedFeatures = listOf("Main Menu Header", "Read-Only Version History"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/TitleOverlay.kt",
                        "app/src/main/java/com/example/ui/VersionHistorySection.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/res/values/strings.xml"
                    ),
                    dependencies = listOf("Current Version Label Beneath RHD Title", "Strict Separation of Player-Facing & Internal Changelog Data"),
                    technicalNotes = "Modal renders directly over MENU so lobby music stays uninterrupted and BackHandler closes it cleanly."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.REMOVALS,
                    title = "Removed Version History from Settings & In-Game Rollback System",
                    description = "Removed the Version History button from TitleOverlay SettingsSectionCard, removed SettingsModalTab.VERSIONS and its UI from SystemSettingsModal, and deleted VersionSnapshotStore/VersionRollbackEngine classes and rollback strings.",
                    affectedFeatures = listOf("Settings Menu", "Version History Navigation", "Rollback Removal"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/main/java/com/example/ui/VersionHistorySection.kt",
                        "app/src/main/java/com/example/ui/TitleOverlay.kt",
                        "app/src/main/java/com/example/ui/SystemSettingsModal.kt",
                        "app/src/main/res/values/strings.xml"
                    ),
                    dependencies = listOf("Safe Version Rollback Preview & Verification Gate"),
                    technicalNotes = "All historical VersionRecord entries remain permanently retained internally in VersionHistoryCatalog."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.BUG_FIXES,
                    title = "Hardened Zero-Volume Silence Mid Fade-In",
                    description = "Updated BackgroundMusicPlayer.setTargetVolume so zero/silent volume immediately stops and pauses music even while fadeInAndPlay coroutine is active.",
                    affectedFeatures = listOf("Background Music Player"),
                    changedFiles = listOf("app/src/main/java/com/example/game/BackgroundMusicPlayer.kt"),
                    dependencies = listOf("Continuous Lobby & Pause Menu Background Music"),
                    technicalNotes = "Handles silence epsilon before checking fadeJob?.isActive."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.TECHNICAL_CHANGES,
                    title = "Version Bump 1.1.2 & Read-Only Regression Tests",
                    description = "Incremented version.properties to 1.1.2 (versionCode = 5), updated VERSIONING.md, and updated unit/Robolectric tests for clickable version access, read-only enforcement, Settings removal, newest-first ordering, and music silence.",
                    affectedFeatures = listOf("Semantic Versioning", "Regression Tests"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt"
                    ),
                    dependencies = listOf("Direct Clickable Version Label & Read-Only Modal"),
                    technicalNotes = "Patch release bump."
                )
            )
        ),
        VersionRecord(
            versionName = "1.2.0",
            versionCode = 6,
            releaseDate = "2026-12-20",
            publicSummary = "Major expansion introducing Player Levels, Gems, upgraded Equipment Sets, item leveling, Mythic rarity, smarter gear forging, and non-repeating random soundtrack selection.",
            publicPreservedSummary = "Classic top-down gameplay, all 15 weapons, 150 campaign stages, graphics presets, sound mixer, lobby and Pause Menu music behavior, read-only Version History, and all existing player progress.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Player Level, XP & Chapter Rewards",
                    description = "Earn XP from enemies, bosses, and stages to advance up to Level 60, boosting your health, armor, firepower, and critical strikes. Complete entire chapters to claim bonus mastery rewards."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Gems & Optional Set Supply Crates",
                    description = "Collect permanent Gems from stage clears, bosses, and chapter mastery alongside Credits. Spend Gems on high-tier gear upgrades or optional targeted Set Supply Crates in the Shop."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Equipment Levels, Mythic Tier & 4 Complete Sets",
                    description = "Every piece of gear now has its own level across Gloves, Chest, Pants, Boots, and Ring slots, topped by the new Mythic rarity. Equip matching pieces from the Vanguard, Aegis, Phantom, or Sentinel sets to unlock 2-, 3-, 4-, and 5-piece bonuses."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Fair Gear Combining & Combat Power",
                    description = "Combining three matching pieces now carries forward your invested gear level and inherits the majority set. A unified Combat Power rating now shows the true strength of your full loadout across menus."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Upgraded Equipment Screen & Random Music",
                    description = "Filter and sort gear by slot, rarity, level, or set, preview upgrades before confirming, and enjoy random soundtrack playback that avoids playing the same song twice in a row—complete with a Next Random button."
                )
            ),
            summary = "Complete Player Progression, Equipment & Economy expansion (Player Level 1-60, Gems, canonical 5 slots, 6 rarities incl. MYTHIC, item leveling, 3-to-1 combine level transfer, 4 complete sets, CombatPowerCalculator, targeted Set Supply Crates, and no-repeat random music).",
            preservedSystemsSummary = "15 weapons, armor upgrades, permanent boosts, consumables, 150-stage campaign, Top-Down renderer, 4 graphics presets, 13-channel SFX mixer, Lobby/Pause music policy, read-only Version History, and full backward migration of legacy player profiles.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Player Level, XP Curve, Gems Economy & Chapter Milestones",
                    description = "Added ProgressionSystem (Lv 1-60 quadratic XP curve, replay decay scaling, boss Gem drops, starting Gems 40, chapter mastery rewards), wired XP/Gems rewards into GameEngine, HudSnapshot, VictoryOverlay, ProfileOverlay, TitleOverlay, and HubHeaderBar.",
                    affectedFeatures = listOf("Player Level & XP", "Gems Economy", "Chapter Milestones", "Victory Rewards"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/ProgressionSystem.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/GameModels.kt",
                        "app/src/main/java/com/example/ui/VictoryOverlay.kt",
                        "app/src/main/java/com/example/ui/ProfileOverlay.kt",
                        "app/src/main/java/com/example/ui/TitleOverlay.kt"
                    ),
                    technicalNotes = "Backward-compatible profile defaults with anti-duplicate chapter milestone claims."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Canonical 5 Slots, MYTHIC Rarity, Equipment Levels & 4 Sets",
                    description = "Renamed SHIRT/TROUSERS/SHOES to CHEST/PANTS/BOOTS with lossless legacy migration, added MYTHIC rarity (max Lv 40), per-item GearItemInstance leveling (+6.5%/lvl), 3->1 combine level transfer & majority set inheritance, and 4 complete 5-piece sets (VANGUARD, AEGIS, PHANTOM, SENTINEL).",
                    affectedFeatures = listOf("Equipment Slots", "Rarity Tiers", "Equipment Upgrades", "Gear Combining", "Equipment Sets"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/GearModels.kt",
                        "app/src/main/java/com/example/game/EquipmentSets.kt",
                        "app/src/main/java/com/example/game/CombatPowerCalculator.kt",
                        "app/src/main/java/com/example/game/ArmoryData.kt",
                        "app/src/main/java/com/example/ui/ArmoryArtwork.kt",
                        "app/src/main/java/com/example/ui/ArmorySharedComponents.kt",
                        "app/src/main/java/com/example/ui/EquipmentOverlay.kt",
                        "app/src/main/java/com/example/ui/EquipmentSetsAndDialogs.kt",
                        "app/src/main/java/com/example/ui/StoreOverlay.kt"
                    ),
                    dependencies = listOf("Player Level, XP Curve, Gems Economy & Chapter Milestones"),
                    technicalNotes = "Unified CombatPowerCalculator replaces duplicated stat math across UI and GameEngine."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "No-Consecutive-Repeat Random Music & Skip Button",
                    description = "Updated MusicCatalog to exclude unbundled tracks and guarantee zero consecutive repeats across random selections when >=2 bundled tracks exist; added Next Random button and persisted lastLaunchRandomTrackId.",
                    affectedFeatures = listOf("Music Selection", "Random Playback"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/MusicCatalog.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/main/java/com/example/ui/MusicSettingsSection.kt",
                        "app/src/main/java/com/example/ui/SystemSettingsModal.kt"
                    ),
                    technicalNotes = "Preserves Lobby/Pause-only music policy and 13-channel SFX mixer."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.TECHNICAL_CHANGES,
                    title = "Persistence, Firestore Rules, Blueprint & Version 1.2.0 Bump",
                    description = "Extended PlayerProfileModels, PlayerProfileRepository, GuestSessionStore, firestore.rules, firebase-blueprint.json, firestore.test.js, strings.xml, MainActivity.kt, version.properties (1.2.0 / versionCode 6), and regression test suite.",
                    affectedFeatures = listOf("Cloud Sync", "Guest Persistence", "Security Rules", "Semantic Versioning", "Automated Tests"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/PlayerProfileModels.kt",
                        "app/src/main/java/com/example/game/PlayerProfileRepository.kt",
                        "app/src/main/java/com/example/game/GuestSessionStore.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/res/values/strings.xml",
                        "firestore.rules",
                        "firebase-blueprint.json",
                        "firestore.test.js",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/test/java/com/example/GearAndCombineUnitTest.kt",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt",
                        "app/src/test/java/com/example/ProgressionEconomyAndSetsTest.kt"
                    ),
                    dependencies = listOf("Canonical 5 Slots, MYTHIC Rarity, Equipment Levels & 4 Sets"),
                    technicalNotes = "Minor version bump for backward-compatible gameplay system expansion."
                )
            )
        ),
        VersionRecord(
            versionName = "1.2.1",
            versionCode = 7,
            releaseDate = "2026-12-20",
            publicSummary = "Added Black Vortex to the full soundtrack lineup so all seven epic tracks are ready to play, preview, and shuffle.",
            publicPreservedSummary = "Top-down combat, all 15 weapons, 150 campaign stages, Player Levels, Gems, Equipment Sets, graphics presets, sound mixer controls, lobby and Pause Menu music behavior, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.CONTENT_CHANGES,
                    title = "Black Vortex Soundtrack Added",
                    description = "\"Black Vortex\" by Kevin MacLeod is now playable in the Music library, previewable on demand, and included in soundtrack credits with full attribution."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Expanded Non-Repeating Random Playlist",
                    description = "Random soundtrack selection and the Next Random skip button now rotate across all seven bundled tracks without playing the same track twice in a row."
                )
            ),
            summary = "Bundled and integrated the missing Black Vortex track by Kevin MacLeod (ISRC USUAN1300037, CC BY 3.0) into the playable 7/7 music library and non-repeating random rotation.",
            preservedSystemsSummary = "All gameplay, progression, equipment, economy, graphics, UI, Lobby/Pause music policy, 13-channel SFX mixer, and existing 6 music tracks preserved unchanged.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Bundled Black Vortex Audio Asset",
                    description = "Added verified Black Vortex (Kevin MacLeod, ISRC USUAN1300037) sourced from Wikimedia Commons archive of original Incompetech release (SHA-256 a00af27dc5d6daa2d6f00c417c921f077c9092a986ad279323ce457689b5cad8), converted cleanly to 44.1 kHz stereo Vorbis (160 kbps, 2:50) as music_black_vortex.ogg.",
                    affectedFeatures = listOf("Music Library", "Audio Assets", "Music Credits"),
                    changedFiles = listOf(
                        "app/src/main/res/raw/music_black_vortex.ogg",
                        "app/src/main/java/com/example/game/MusicCatalog.kt"
                    ),
                    technicalNotes = "Verified CC BY 3.0 license metadata from original Wikimedia Commons archive page; full decode validated via ffmpeg."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Expanded 7/7 Random Pool & Regression Tests",
                    description = "Updated unit/Robolectric music tests to confirm all 7 tracks including Black Vortex are bundled, decodable, playable in BackgroundMusicPlayer, included in random launch/skip selection, and free of consecutive repeats.",
                    affectedFeatures = listOf("Random Music Selection", "Automated Tests", "Semantic Versioning"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/test/java/com/example/SettingsModelsTest.kt",
                        "app/src/test/java/com/example/MusicPreferencesAndPlayerRobolectricTest.kt",
                        "app/src/test/java/com/example/ProgressionEconomyAndSetsTest.kt",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt"
                    ),
                    dependencies = listOf("Bundled Black Vortex Audio Asset"),
                    technicalNotes = "Patch release bump to 1.2.1 (versionCode 7)."
                )
            )
        ),
        VersionRecord(
            versionName = "1.2.2",
            versionCode = 8,
            releaseDate = "2026-12-20",
            publicSummary = "Redesigned the Equipment screen with cleaner tabs, a compact gear grid, easier sorting and filtering, side-by-side item comparisons, and visual forging.",
            publicPreservedSummary = "Classic top-down combat, all 15 weapons, 150 campaign stages, Player Levels, Gems, Equipment Sets, upgrades, forging rules, graphics presets, audio mixer, all seven soundtrack tracks, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Cleaner Equipment Tabs & Less Scrolling",
                    description = "Reorganized Gear, Sets, Forge, Weapons, and Defense into clear icon tabs with a compact loadout bar so every slot stays visible without endless scrolling."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Compact Gear Grid & Quick Filters",
                    description = "Browse your inventory in a color-coded rarity grid showing levels, set badges, and power differences at a glance, with collapsible filters for slot, rarity, set, and sorting."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Tap-to-Compare Gear Details & Visual Forge",
                    description = "Tap any gear piece or equipped slot to compare stats side by side and equip, unequip, upgrade, or combine from one clean panel. The Forge now highlights ready and near-ready recipes with a visual three-into-one preview."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Compact Set Cards & Upgrade Previews",
                    description = "Equipment Set cards now show slot icons with expandable bonus details, and the Upgrade window highlights level progress, stat boosts, and costs clearly on both portrait and landscape screens."
                )
            ),
            summary = "Visual redesign and simplification of RHD Equipment, Inventory, Sets, Forge, Upgrade, and Combine UI without altering gameplay or economy logic.",
            preservedSystemsSummary = "All gameplay formulas, ProgressionSystem, EquipmentSets, GearModels, CombatPowerCalculator, StoreOverlay, GameEngine, GameViewModel, persistence/Firestore, music/audio, and read-only Version History preserved intact.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Modular Equipment UI Redesign & Adaptive Grid",
                    description = "Created EquipmentComponents.kt and redesigned EquipmentOverlay.kt with 5 icon tabs (GEAR, SETS, FORGE, WEAPONS, DEFENSE), compact PlayerOverviewStrip, always-visible 5-slot loadout bar, collapsible Filter & Sort drawer (slot, rarity, set, sort), adaptive 2-4 column gear grid, GearItemDetailDialog with live compare, and toggleable Live Loadout telemetry dialog on narrow portrait screens.",
                    affectedFeatures = listOf("Equipment Screen", "Gear Inventory", "Filters & Sorting", "Item Comparison", "Weapons & Defense Views"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/EquipmentComponents.kt",
                        "app/src/main/java/com/example/ui/EquipmentOverlay.kt",
                        "app/src/main/java/com/example/ui/ArmorySharedComponents.kt",
                        "app/src/main/res/values/strings.xml"
                    ),
                    dependencies = listOf("Canonical 5 Slots, MYTHIC Rarity, Equipment Levels & 4 Sets"),
                    technicalNotes = "Preserved exact EquipmentOverlay callback contract and StoreOverlay compatibility (optional compact flag on LoadoutTelemetryPanel)."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Compact Equipment Sets, Upgrade & Visual 3->1 Combine Dialogs",
                    description = "Refactored EquipmentSetsMatrixSection into an adaptive 2-column grid with icon slot status badges and collapsible tier rows; compacted ChapterMilestoneBanner with icon reward chips; refined GearUpgradeDialog with level progress bar and lock notice; and upgraded GearCombineDialog with a visual 3-slot fusion diagram.",
                    affectedFeatures = listOf("Equipment Sets Display", "Chapter Milestone Banner", "Upgrade Dialog", "Combine Dialog"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/EquipmentSetsAndDialogs.kt"
                    ),
                    dependencies = listOf("Modular Equipment UI Redesign & Adaptive Grid"),
                    technicalNotes = "48.dp minimum touch targets enforced on all interactive controls."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.TECHNICAL_CHANGES,
                    title = "Version Bump 1.2.2 & Equipment UI Robolectric Tests",
                    description = "Incremented version.properties to 1.2.2 (versionCode = 8), updated VERSIONING.md and version regression tests, and added EquipmentUiRedesignRobolectricTest covering landscape and portrait layouts.",
                    affectedFeatures = listOf("Semantic Versioning", "Automated UI Tests"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt",
                        "app/src/test/java/com/example/EquipmentUiRedesignRobolectricTest.kt"
                    ),
                    dependencies = listOf("Modular Equipment UI Redesign & Adaptive Grid"),
                    technicalNotes = "Patch release bump for visual & usability UI redesign."
                )
            )
        ),
        VersionRecord(
            versionName = "1.2.3",
            versionCode = 9,
            releaseDate = "2026-12-20",
            publicSummary = "Verified equipment stat calculations and set bonuses, and fixed several subtle bugs with Guest shop gear, upgrade requirements, and unequipping gear during missions.",
            publicPreservedSummary = "Classic top-down combat, all 15 weapons, 150 campaign stages, Player Levels, Gems, Equipment Sets, upgrades, forging rules, graphics presets, audio mixer, all seven soundtrack tracks, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.BUG_FIXES,
                    title = "Guest Shop Set Gear Preserved",
                    description = "Gear bought in the Shop while playing as a Guest now reliably keeps its matching equipment set when saved and loaded."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.BUG_FIXES,
                    title = "Accurate Equipped Gear & Set Bonuses",
                    description = "Fixed an issue where a fallback equipped slot could be skipped and ensured equipment set bonuses only count one item per slot."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.BUG_FIXES,
                    title = "Mid-Mission Unequip Health & Armor Fix",
                    description = "Removing gear that lowers your max health or max armor during a paused mission now properly updates your current health and armor totals."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.BUG_FIXES,
                    title = "Correct Upgrade Level Requirement Prompt",
                    description = "Gear upgrade lock messages now display the exact player level needed to unlock the next upgrade, and pants grenade bonuses strictly respect each rarity's max level."
                )
            ),
            summary = "Full audit of equipped item attribute formulas, set bonuses, and player-profile propagation with six targeted bug fixes and regression unit tests.",
            preservedSystemsSummary = "All weapon balance, rarity scaling, set bonus values, caps (68% mitigation, 0.40s reload, 0.55s dash CD, 90% crit chance, 3.50x crit mult), audio, UI redesign, cloud sync rules, and read-only Version History preserved intact.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.BUG_FIXES,
                    title = "Attribute Formula, Set Bonus & Profile Sync Fixes",
                    description = "Preserved gearItems and reused MAX_GUEST_CREDITS in GameViewModel.persistStorePurchase guest branch; deduplicated by slot in EquipmentSetCatalog.aggregateActiveSetBonuses; removed flawed valid.size < equippedGear.size guard in ArmoryState.resolvedEquippedGearIds; clamped player.hp and player.shield down in GameEngine.applyArmoryUpdate; clamped level before computing PANTS bonusGrenades in GearCatalog.attributesFor; and fixed off-by-one unlock level text in ProgressionSystem.quoteGearUpgrade.",
                    affectedFeatures = listOf("Equipment Attribute Formulas", "Equipment Set Bonuses", "Guest Store Purchases", "Mid-Mission Equipment Updates", "Upgrade Eligibility Messaging"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/EquipmentSets.kt",
                        "app/src/main/java/com/example/game/ArmoryData.kt",
                        "app/src/main/java/com/example/game/GearModels.kt",
                        "app/src/main/java/com/example/game/ProgressionSystem.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt"
                    ),
                    dependencies = listOf("Canonical 5 Slots, MYTHIC Rarity, Equipment Levels & 4 Sets"),
                    technicalNotes = "Zero balance changes; all 16 GearAttributes fields and all 4 sets verified end-to-end."
                ),
                VersionChangeEntry(
                    category = ChangeCategory.TECHNICAL_CHANGES,
                    title = "Version Bump 1.2.3 & Attribute Audit Test Suite",
                    description = "Incremented version.properties to 1.2.3 (versionCode = 9), updated VERSIONING.md and version regression tests, and added AttributeFormulaAuditTest covering every stat formula, set tier, cap, and bug fix.",
                    affectedFeatures = listOf("Semantic Versioning", "Automated Unit Tests"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt",
                        "app/src/test/java/com/example/AttributeFormulaAuditTest.kt"
                    ),
                    dependencies = listOf("Attribute Formula, Set Bonus & Profile Sync Fixes"),
                    technicalNotes = "Patch release bump for verified calculation and sync bug fixes."
                )
            )
        ),
        VersionRecord(
            versionName = "1.2.4",
            versionCode = 10,
            releaseDate = "2026-12-20",
            publicSummary = "Enhanced Guest-to-Account account linking so local progress is securely merged with existing cloud profiles rather than being overwritten or lost.",
            publicPreservedSummary = "Classic top-down combat, all 15 weapons, 150 campaign stages, Player Levels, Gems, Equipment Sets, upgrades, forging rules, graphics presets, audio mixer, all seven soundtrack tracks, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Safe Guest Progress Transfer & Merge",
                    description = "Linking your account when cloud data already exists now intelligently merges your local Guest progress (XP, stages, gear, currencies) with your cloud profile instead of discarding either."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.BUG_FIXES,
                    title = "Guaranteed Data Synchronization",
                    description = "Local guest session data is now cleared only after successful verification and commit of cloud synchronization."
                )
            ),
            summary = "Implemented robust deterministic merge workflow in PlayerProfileRepository.ensureAccountProfileFromGuest for existing cloud profiles and guaranteed safe transaction commit before guest reset.",
            preservedSystemsSummary = "All progression rules, equipment stats, set bonuses, combat calculations, audio, UI redesign, and read-only Version History preserved intact.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.BUG_FIXES,
                    title = "Guest-to-Account Profile Merge & Safety Fix",
                    description = "Added mergeProfiles and buildProfileMap in PlayerProfileRepository.ensureAccountProfileFromGuest to deterministically merge Guest Mode progress with existing cloud accounts, preventing data loss.",
                    affectedFeatures = listOf("Account Linking", "Guest Migration", "Profile Synchronization"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/PlayerProfileRepository.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt"
                    ),
                    dependencies = listOf("Firestore Batch Writes & Snapshot Parsing"),
                    technicalNotes = "Ensured zero data loss during account linking and verified idempotent profile commit."
                )
            )
        ),
        VersionRecord(
            versionName = "1.3.0",
            versionCode = 11,
            releaseDate = "2026-12-20",
            publicSummary = "Removed Guest Mode permanently, required Google sign-in before playing, and enforced full separation between player accounts.",
            publicPreservedSummary = "Top-down combat, all 15 weapons, 150 campaign stages, Player Levels, Gems, Equipment Sets, upgrades, forging rules, graphics presets, audio mixer, all seven soundtrack tracks, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.CONTENT_CHANGES,
                    title = "Sign In Required Before Play",
                    description = "Guest Mode has been completely removed. The home screen opens as before, and Play unlocks after signing in with your Google account so all progress and gear stay protected."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.CONTENT_CHANGES,
                    title = "Independent Account Profiles",
                    description = "Every signed-in account keeps its own unique Player ID, progress, settings, and inventory with zero sharing or merging across accounts. Former Guest progress is discarded."
                )
            ),
            summary = "Completely removed Guest Mode, local Guest session persistence (rhd_guest_session_prefs purged on launch), and all Guest-to-Account migration/merge paths across code and Firestore rules. Locked Play and account mutations behind Firebase Google Sign-In with strict UID isolation and concurrent registration recovery.",
            preservedSystemsSummary = "Top-down combat, 150-stage campaign, 15 weapons, 5-slot equipment/sets/forging, graphics presets, 13-channel SFX mixer, 7 soundtrack tracks, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.REMOVALS,
                    title = "Removed Guest Mode & Legacy Guest Persistence",
                    description = "Deleted GuestSessionStore, Guest constants/types/UI strings, Guest fallback branches, and Firestore Guest migration rule; added startup purge for rhd_guest_session_prefs; enforced mandatory Firebase Google Sign-In before unlocking Play; hardened duplicate-email and concurrent registration handling.",
                    affectedFeatures = listOf("Authentication", "Account Switching", "Profile Isolation", "Security Rules"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/GuestSessionStore.kt",
                        "app/src/main/java/com/example/game/PlayerProfileModels.kt",
                        "app/src/main/java/com/example/game/PlayerProfileRepository.kt",
                        "app/src/main/java/com/example/game/ProgressionSystem.kt",
                        "app/src/main/java/com/example/game/GoogleAuthHelper.kt",
                        "app/src/main/java/com/example/game/GamePreferences.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/java/com/example/ui/AuthOverlay.kt",
                        "app/src/main/java/com/example/ui/TitleOverlay.kt",
                        "app/src/main/java/com/example/ui/ProfileOverlay.kt",
                        "app/src/main/java/com/example/ui/CampaignSelectOverlay.kt",
                        "app/src/main/java/com/example/ui/EquipmentOverlay.kt",
                        "app/src/main/java/com/example/ui/EquipmentSetsAndDialogs.kt",
                        "app/src/main/java/com/example/ui/VictoryOverlay.kt",
                        "app/src/main/res/values/strings.xml",
                        "firestore.rules",
                        "firestore.test.js",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Firebase Auth (Google Sign-In via Credential Manager)", "Firestore Security Rules"),
                    technicalNotes = "Zero migration of legacy Guest data. Authenticated users always keep their immutable Player ID and cloud profile."
                )
            )
        ),
        VersionRecord(
            versionName = "1.3.1",
            versionCode = 12,
            releaseDate = "2026-12-20",
            publicSummary = "Added a temporary local test mode for offline gameplay checks while keeping player accounts separate and protected.",
            publicPreservedSummary = "Top-down combat, all 15 weapons, 150 campaign stages, Player Levels, Gems, Equipment Sets, upgrades, forging rules, graphics presets, audio mixer, all seven soundtrack tracks, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Local Test Mode Indicator",
                    description = "Shows a clear Local Test Mode label when running temporary offline sessions so test progress is never confused with a signed-in player account."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.CONTENT_CHANGES,
                    title = "Full Gameplay Rules & Separate Progress",
                    description = "Test sessions follow normal costs, progression, and equipment rules while keeping all session progress temporary and separate from player accounts."
                )
            ),
            summary = "Added temporary debug-only Local Development Sandbox behind DevelopmentAccessConfig.ENABLED (strictly gated by BuildConfig.DEBUG) with full in-memory gameplay rules via LocalSandboxProfileStore and zero Firebase/Firestore initialization or account persistence writes.",
            preservedSystemsSummary = "Complete Google Sign-In, Firebase Auth, Firestore repository, firestore.rules, account isolation, top-down combat, 150-stage campaign, 15 weapons, 5-slot equipment/sets/forging, graphics presets, 13-channel SFX mixer, 7 soundtrack tracks, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Temporary Debug-Only Local Development Sandbox",
                    description = "Introduced centralized DevelopmentAccessConfig.ENABLED switch gated by BuildConfig.DEBUG, LocalSandboxProfileStore mirroring progression/economy/gear/milestone rules strictly in memory, synchronous sandbox execution in GameViewModel, Firebase/Firestore bypass in MainActivity when active, and LOCAL TEST MODE UI indicators.",
                    affectedFeatures = listOf("Local Development Sandbox", "Offline Test Gameplay", "Home & Profile Indicators"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/DevelopmentAccessConfig.kt",
                        "app/src/main/java/com/example/game/LocalSandboxProfileStore.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/java/com/example/ui/TitleOverlay.kt",
                        "app/src/main/java/com/example/ui/ProfileOverlay.kt",
                        "app/src/main/java/com/example/ui/CampaignSelectOverlay.kt",
                        "app/src/main/java/com/example/ui/EquipmentOverlay.kt",
                        "app/src/main/java/com/example/ui/EquipmentSetsAndDialogs.kt",
                        "app/src/main/res/values/strings.xml",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/test/java/com/example/LocalSandboxDevelopmentTest.kt",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt"
                    ),
                    dependencies = listOf("Existing ProgressionSystem, GearCatalog, ArmoryState, and GameEngine rules"),
                    technicalNotes = "Release builds ignore DevelopmentAccessConfig.ENABLED and always require Google Sign-In. Sandbox never initializes Firebase or writes to account persistence."
                )
            )
        ),
        VersionRecord(
            versionName = "1.3.2",
            versionCode = 13,
            releaseDate = "2026-12-20",
            publicSummary = "Redesigned the Campaign chapter screen into a full-screen vertical card gallery with sleek holographic frames and cleaner separation before entering stage selection.",
            publicPreservedSummary = "All 10 chapters, 150 campaign stages, unlock rules, boss tiers, rewards, stage map controls, weapons, equipment, graphics presets, audio mixer, all seven soundtrack tracks, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Full-Screen Holographic Chapter Gallery",
                    description = "Swipe smoothly through tall vertical chapter cards featuring full-bleed dark artwork, framed highlights, neighboring previews, progress bars, star counts, and clear Locked, Available, or Completed status badges."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Dedicated Stage Screen & Smoother Back Flow",
                    description = "Swiping lets you browse chapters freely while tapping a chapter opens the separate Stage Selection screen. Returning with either the top Back arrow or your device Back button brings you right back to the chapter you chose."
                )
            ),
            summary = "Redesigned Campaign Chapter Selection into a dedicated full-screen holographic vertical-card carousel (Model 5 x Model 6) and separated it cleanly from the existing Stage Selection page via GameViewModel.CampaignPage.",
            preservedSystemsSummary = "All 10 chapters, 150 stages, unlock thresholds, progression/star formulas, Stage Selection components (CampaignHeaderBar, ChapterTheaterBanner, TacticalStageMap, MissionBriefingDock), Auth/Sandbox/Firebase logic, and all other screens preserved unchanged.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Full-Screen Holographic Chapter Carousel & Page Separation",
                    description = "Created ChapterCarouselScreen.kt with responsive chamfered full-height chapter cards inside HorizontalPager, balanced readability scrims, subtle animated light sweep, grayscale locked styling, and minimal pagination rail; introduced CampaignPage (CHAPTERS/STAGES) in GameViewModel with openChapterStages and backToChapterSelection; updated CampaignSelectOverlay and MainActivity BackHandler so Stage Selection displays no chapter carousel and returns cleanly to Chapter Selection preserving the focused chapter.",
                    affectedFeatures = listOf("Campaign Chapter Selection", "Campaign Stage Navigation", "Back Navigation"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/ChapterCarouselScreen.kt",
                        "app/src/main/java/com/example/ui/CampaignSelectOverlay.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/res/values/strings.xml",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/test/java/com/example/CampaignChapterCarouselRobolectricTest.kt",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt"
                    ),
                    dependencies = listOf("Existing CampaignData, ChapterSpec, TacticalStageMap, and WarRoomMapBackdrop"),
                    technicalNotes = "Hoisted PagerState keeps the selected chapter synchronized across Chapter <-> Stage round-trips without altering progression or persistence."
                )
            )
        ),
        VersionRecord(
            versionName = "1.3.3",
            versionCode = 14,
            releaseDate = "2026-12-20",
            publicSummary = "Redesigned the Stage Selection screen into a staggered hexagonal mission network with glowing tactical routes, clear boss badges, and refined mission briefing visuals.",
            publicPreservedSummary = "The Chapter Selection gallery, all 10 chapters, 150 stages, unlock rules, boss tiers, rewards, earned stars, Store, Equipment, weapons, graphics presets, audio mixer, all seven soundtrack tracks, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Hexagonal Mission Network",
                    description = "All 15 stages in each chapter now appear as a staggered three-row hexagonal network following a winding progression path, connected by clean glowing route lines that brighten as you clear stages."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Clearer Mission States & Boss Highlights",
                    description = "Easily spot your selected mission, the next unlocked stage beacon, completed emerald badges with earned stars, locked grayscale missions, and standout danger frames for Level 1, 2, and final Stage 15 bosses."
                )
            ),
            summary = "Redesigned standalone Stage Selection TacticalStageMap and StageMapNode into a staggered 3x5 holographic hexagonal mission network (Model 16 x Model 18) with snake progression routes and refined MissionBriefingDock styling.",
            preservedSystemsSummary = "Approved ChapterCarouselScreen, CampaignHeaderBar, ChapterTheaterBanner, CampaignData (10 chapters / 150 stages), unlock/star/boss rules, Auth/Sandbox/Firebase logic, and all other screens preserved unchanged.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Holographic Hexagonal Stage Network & Mission Dock Polish",
                    description = "Replaced rectangular StageMapNode tiles with full-bleed flat-top hexagonal nodes in CampaignMapComponents.kt, laid out 15 stages in a staggered 3x5 snake path (01-05 L->R, 06-10 R->L, 11-15 L->R) with edge-anchored glowing route conduits and directional chevrons, implemented Selected/Unlocked/Completed/Locked/Boss (L1/L2/B3)/Frontier states with shared pulse animation and accessibility semantics, and refined Stage Selection board and MissionBriefingDock framing in CampaignSelectOverlay.kt.",
                    affectedFeatures = listOf("Campaign Stage Selection", "Stage Progression Map", "Mission Briefing Dock"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/CampaignMapComponents.kt",
                        "app/src/main/java/com/example/ui/CampaignSelectOverlay.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt",
                        "app/src/test/java/com/example/StageHexNetworkRobolectricTest.kt",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt"
                    ),
                    dependencies = listOf("Existing CampaignData, StageSpec, ChapterSpec, and CampaignPage separation"),
                    technicalNotes = "Zero new dependencies; exact hexEdgeDistance geometry keeps route lines flush against hexagon borders without crossing text or artwork."
                )
            )
        ),
        VersionRecord(
            versionName = "1.4.0",
            versionCode = 15,
            releaseDate = "2026-12-20",
            publicSummary = "Expanded the Equipment and Inventory system with six-category unlimited item storage, item locking, batch dismantling into Credits and Upgrade Materials, saved filter preferences, and mission loadout protection.",
            publicPreservedSummary = "The Chapter Selection gallery, Hexagonal Stage Selection map, all 10 chapters, 150 stages, 15 weapons, 4 gear sets, 6 rarities, 3-to-1 forging, audio mixer, music tracks, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Six-Category Unlimited Vault & Unique Items",
                    description = "Browse Equipment, Weapons, Upgrade Materials, Resources, Consumables, and Collectibles with live item counts, unique item IDs, and incremental loading for huge collections without arbitrary item caps."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Item Locking & Batch Dismantling",
                    description = "Lock prized gear or supplies to protect them from dismantling or forging, or multi-select unlocked unequipped items to salvage them for Credits and Upgrade Materials."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Saved Filters, Sorting & Active-Mission Protection",
                    description = "Combine slot, rarity, set, and property filters with five sort orders, inspect same-slot stat comparisons clearly, and view gear safely during active missions while keeping your loadout locked until returning to Lobby."
                )
            ),
            summary = "Implemented complete Equipment, Unlimited Unique-ID Inventory (6 categories), Scalable Firestore subcollection pagination & lossless migration, Item Locking, Batch Dismantle salvage economy, Saved Filter/Sort preferences, and Active-Mission Inspect-Only Loadout Locks.",
            preservedSystemsSummary = "ChapterCarouselScreen, Stage Hexagonal Network (CampaignMapComponents & CampaignSelectOverlay), 5 canonical slots, 6 rarities, 4 complete sets, 3-to-1 crafting logic, 15 weapons, Auth/Sandbox architecture, and read-only Version History preserved.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Unlimited Unique-ID Vault, Subcollection Pagination & Batch Salvage",
                    description = "Added InventoryModels.kt (6 InventoryCategory tabs, InventoryPropertyFilter, InventorySortMode, InventorySupplyDef, InventoryItemInstance, DismantleBatchPreview, InventoryFilterPreferences), cursor-paginated /users/{userId}/inventory_items/{itemId} cloud subcollection + salvage_ledger in PlayerProfileRepository.kt and firestore.rules with locked-item deletion rejection, per-account DataStore filter persistence cleared on sign-out in GamePreferences.kt, multi-select lock/unlock and dismantle preview/confirmation UI in EquipmentOverlay.kt, EquipmentComponents.kt, and EquipmentSetsAndDialogs.kt, active-mission loadout locks in GameViewModel.kt, and supply drop rewards on boss defeats in GameEngine.kt.",
                    affectedFeatures = listOf("Equipment & Vault Inventory", "Gear Locking & Dismantling", "Cloud Subcollection Sync", "Mission Loadout Protection"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/InventoryModels.kt",
                        "app/src/main/java/com/example/game/GearModels.kt",
                        "app/src/main/java/com/example/game/ArmoryData.kt",
                        "app/src/main/java/com/example/game/PlayerProfileModels.kt",
                        "app/src/main/java/com/example/game/GamePreferences.kt",
                        "app/src/main/java/com/example/game/PlayerProfileRepository.kt",
                        "app/src/main/java/com/example/game/LocalSandboxProfileStore.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/main/java/com/example/ui/EquipmentOverlay.kt",
                        "app/src/main/java/com/example/ui/EquipmentComponents.kt",
                        "app/src/main/java/com/example/ui/EquipmentSetsAndDialogs.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/res/values/strings.xml",
                        "firestore.rules",
                        "firebase-blueprint.json",
                        "firestore.test.js",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Existing GearCatalog, ProgressionSystem, EquipmentSetCatalog, CombatPowerCalculator, LocalSandboxProfileStore, and Google Auth"),
                    technicalNotes = "Zero artificial 120-item or cap truncation in legacy migration; Firestore parent doc keeps <=250 prioritized items cache while /inventory_items subcollection holds 100% of items via cursor pagination."
                )
            )
        ),
        VersionRecord(
            versionName = "1.4.1",
            versionCode = 16,
            releaseDate = "2026-12-23",
            publicSummary = "Introduced the unified ten-chapter story campaign, RHD: The Last Resistance, with unique chapter environments, named bosses across every theater, distinct stage layouts, and chapter-ending transmissions.",
            publicPreservedSummary = "All five mission types, four-wave combat pacing, weapons, gear, inventory, forging, unlocks, audio mixer, music tracks, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Ten-Chapter Story Campaign & 30 Named Bosses",
                    description = "Follow a continuous invasion storyline from The Fallen Outpost through The Living Jungle, The Iron Graveyard, Frozen Silence, City of Ashes, Project Nemesis, The Lost Frontier, The Last Signal, The Alien Dominion, and The Final Reckoning, with unique mission names, locations, briefings, and boss encounters."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Unique Chapter Battlefields & 150 Stage Layouts",
                    description = "Each chapter now features its own distinct environment, lanes, landmarks, and cover styling, with unique procedural stage layouts and an accurate tactical minimap reflecting every battlefield."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Story Briefings & Chapter Finale Transmissions",
                    description = "Chapter cards, the mission briefing dock, boss banners, and finale victory screens now highlight theater locations, named bosses, and outgoing transmissions leading into the next chapter."
                )
            ),
            summary = "Implemented the unified 10-chapter story campaign (RHD — The Last Resistance), 150 uniquely named stages, 30 named bosses, 10 chapter-specific StageMapTheme values, data-driven ChapterMapGenerators, BFS-validated MapBuilder layouts, procedural tiled chapter ground caching in BattlefieldTextureCache, chapter-specific lanes/landmarks/obstacles in BattlefieldCanvas, accurate TacticalMinimap geometry, and story presentation across campaign/victory UI.",
            preservedSystemsSummary = "Preserved all 5 mission archetypes, 4-wave system, DifficultyProgression scaling, boss schedule (5/10/15), weapons/gear/inventory/rewards, unlocks, Local Development Sandbox, Sandbox Stage Override, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Unified 10-Chapter Campaign Story & Procedural Chapter Battlefields",
                    description = "Added CampaignStoryCatalog.kt and ChapterMapGenerators.kt; expanded StageMapTheme to 10 chapter-locked themes in CampaignData.kt; upgraded MapBuilder.kt to return GeneratedBattlefieldMap with non-overlap rules, safe player/enemy spawns, boss arena clearing, and BFS connectivity checks; integrated activeMap into GameEngine.kt; added capped procedural chapter terrain cache in BattlefieldTextureCache.kt; updated BattlefieldCanvas.kt, ControlsOverlay.kt minimap, CampaignSelectOverlay.kt, ChapterCarouselScreen.kt, VictoryOverlay.kt, and CampaignMapComponents.kt.",
                    affectedFeatures = listOf("Campaign Story", "Battlefield Generation", "Chapter Visuals", "Tactical Minimap", "Boss Naming"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/CampaignStoryCatalog.kt",
                        "app/src/main/java/com/example/game/CampaignData.kt",
                        "app/src/main/java/com/example/game/GameModels.kt",
                        "app/src/main/java/com/example/game/ChapterMapGenerators.kt",
                        "app/src/main/java/com/example/game/MapBuilder.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/BattlefieldTextureCache.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/ControlsOverlay.kt",
                        "app/src/main/java/com/example/ui/CampaignSelectOverlay.kt",
                        "app/src/main/java/com/example/ui/ChapterCarouselScreen.kt",
                        "app/src/main/java/com/example/ui/VictoryOverlay.kt",
                        "app/src/main/java/com/example/ui/CampaignMapComponents.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Existing DifficultyProgression, CampaignData, BattlefieldCanvas, and Compose Canvas APIs"),
                    technicalNotes = "Zero new dependencies; chapter ground shader cache capped at 2 active procedural 192x192 tiles; deterministic generation executes once per stage init."
                )
            )
        ),
        VersionRecord(
            versionName = "1.5.0",
            versionCode = 17,
            releaseDate = "2026-12-23",
            publicSummary = "Overhauled every battlefield across all ten chapters with grounded top-down military and sci-fi architecture, richer environmental storytelling, and 150 distinct stage layouts.",
            publicPreservedSummary = "All ten story chapters, thirty named bosses, five mission types, four-wave combat pacing, weapons, gear, inventory, forging, unlocks, audio mixer, music tracks, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "150 Distinct Battlefield Layouts & Architecture",
                    description = "Added walled compounds with doorways, corridor spines, freight loading docks, pillared halls, defensive trenches, broken vehicle convoys, reactor chambers, and framed boss arenas across all ten theaters."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Realistic Environmental Details & Atmosphere",
                    description = "Refreshed every chapter surface with darker, grittier lighting and layered floor details including wrecked tanks and trucks, industrial piping, floor grates, caution markings, oil stains, ice fractures, spore pools, server racks, and blast-door thresholds."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Mission-Aware Arenas & Improved Tactical Minimap",
                    description = "Battlefields now shape cover and staging zones to match the mission objective, and the tactical minimap highlights compound interiors alongside lanes and cover walls."
                )
            ),
            summary = "Major battlefield redesign and stage map diversity overhaul (v1.5.0, versionCode 17): moody Alien Swarm: Reactive Drop palettes, 150 named stage archetypes across 15 structural topologies, MapFingerprint deduplication, FloorZone interiors, EnvProp storytelling props, role-based top-down obstacle rendering, weathered 384x384 LRU-cached textures, and minimap floor zone display.",
            preservedSystemsSummary = "Preserved combat/AI, controls, 10-chapter story campaign, 30 named bosses, 5 mission types, 4-wave structure, weapons/gear/inventory/rewards, unlocks, Local Development Sandbox, Sandbox Stage Override, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Architectural Map Diversity, Fingerprinting & Top-Down Rendering",
                    description = "Added MapFingerprint.kt, ChapterArchetypes.kt, and BattlefieldArchitectureRenderer.kt; extended GameModels.kt with ObstacleRole, RoomFloorKind, FloorZone, EnvPropKind, EnvProp, and HudSnapshot.minimapFloors; darkened StageMapTheme palettes in CampaignData.kt; integrated archetype planning, mission-aware shaping, and fingerprint deduplication in MapBuilder.kt; upgraded BattlefieldTextureCache.kt to weathered 384x384 LRU-cached tiles and floor shaders; wired FloorZone, EnvProp, and role-based obstacle rendering into BattlefieldCanvas.kt and GameEngine.kt; rendered floor zones in ControlsOverlay.kt TacticalMinimap.",
                    affectedFeatures = listOf("Battlefield Architecture", "Stage Diversity", "Procedural Textures", "Top-Down Rendering", "Tactical Minimap"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/GameModels.kt",
                        "app/src/main/java/com/example/game/CampaignData.kt",
                        "app/src/main/java/com/example/game/MapFingerprint.kt",
                        "app/src/main/java/com/example/game/ChapterArchetypes.kt",
                        "app/src/main/java/com/example/game/MapBuilder.kt",
                        "app/src/main/java/com/example/game/BattlefieldTextureCache.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/ui/BattlefieldArchitectureRenderer.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/ControlsOverlay.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Existing MapBuilder, BattlefieldTextureCache, BattlefieldCanvas, and Compose Canvas APIs"),
                    technicalNotes = "Zero new dependencies; chapter ground cache capped at 2 active 384x384 tiles and floor-zone cache capped at 3 active 192x192 tiles; no per-frame bitmap allocations inside Canvas onDraw."
                )
            )
        ),
        VersionRecord(
            versionName = "1.6.0",
            versionCode = 18,
            releaseDate = "2026-12-23",
            publicSummary = "Introduced adaptive performance optimization, smarter memory and stage loading, display refresh-rate support up to 120 FPS, and stronger local save protection.",
            publicPreservedSummary = "All ten story chapters, 150 stages, thirty named bosses, five mission types, four-wave combat pacing, weapons, gear, inventory, forging, unlocks, audio mixer, music tracks, graphics presets, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Adaptive Optimization & High Refresh Support",
                    description = "Added an optional Adaptive Optimization toggle inside Graphics Settings that keeps action smooth across 60, 90, and 120 FPS displays while preserving your selected visual preset."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Smarter Loading & Memory Efficiency",
                    description = "Battlefield stages and surface art now load on demand, reuse active chapter assets, preload only the next upcoming mission when relevant, and release unused memory under pressure."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Stronger Save Safety & Reliability",
                    description = "Upgraded local save protection with safer write handling, automatic integrity checks, backup recovery, and backward compatibility with older save layouts."
                )
            ),
            summary = "Ultra graphics, adaptive performance (60-120 FPS target), hybrid cache & centralized resource management, and modular atomic save architecture (v1.6.0, versionCode 18).",
            preservedSystemsSummary = "Preserved 10-chapter / 150-stage campaign, 30 named bosses, 5 mission types, 4-wave structure, weapons/gear/inventory/rewards, combat/AI, controls, audio/music, Firebase/Firestore/Auth, Local Development Sandbox, existing save timing, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Adaptive Performance, Hybrid Cache, Resource Coordinator & Modular Save Architecture",
                    description = "Added AdaptivePerformanceManager.kt and DisplayRefreshRatePolicy (60/90/120 Hz with 30-60 FPS fallback, lazy 12-frame evaluation, hysteresis tuning strictly inside chosen GraphicsPreset, onTrimMemory forwarding, and Graphics Settings toggle persisted in GamePreferences); added AdaptiveHybridCache.kt and extended BattlefieldTextureCache.kt with byte-weighted 5-factor hybrid eviction and active-biome protection; added GameResourceManager.kt (single-flight stage loading, next-stage same-chapter preload, pinning, memory cleanup, shutdown); added SaveSchedulePolicy.kt, LocalSaveModels.kt, LocalSaveMigration.kt, AtomicSaveStorage.kt, and LocalSaveRepository.kt (schema v2, SHA-256 checksum, v1->v2 migration incl. legacy SHIRT/TROUSERS/SHOES, temp->fsync->backup->rename atomic writes, backup recovery, strict PRODUCTION_ACCOUNT vs SANDBOX_ISOLATED scope isolation).",
                    affectedFeatures = listOf("Adaptive Performance", "Display Refresh Policy", "Hybrid Cache", "Resource Management", "Modular Local Saves"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/AdaptivePerformanceManager.kt",
                        "app/src/main/java/com/example/game/AdaptiveHybridCache.kt",
                        "app/src/main/java/com/example/game/GameResourceManager.kt",
                        "app/src/main/java/com/example/game/BattlefieldTextureCache.kt",
                        "app/src/main/java/com/example/game/SaveSchedulePolicy.kt",
                        "app/src/main/java/com/example/game/LocalSaveModels.kt",
                        "app/src/main/java/com/example/game/LocalSaveMigration.kt",
                        "app/src/main/java/com/example/game/AtomicSaveStorage.kt",
                        "app/src/main/java/com/example/game/LocalSaveRepository.kt",
                        "app/src/main/java/com/example/game/SettingsModels.kt",
                        "app/src/main/java/com/example/game/GamePreferences.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/SystemSettingsModal.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Zero new third-party dependencies; uses Android DisplayManager, ComponentCallbacks2, org.json, java.security.MessageDigest, FileDescriptor.sync, and existing coroutines/DataStore."),
                    technicalNotes = "Save scheduling intentionally preserves PreserveExistingSavePolicy without inventing automatic save intervals or exit triggers."
                )
            )
        ),
        VersionRecord(
            versionName = "1.7.0",
            versionCode = 19,
            releaseDate = "2026-12-23",
            publicSummary = "Overhauled battlefield visuals across all ten chapters with high-detail top-down surface materials, layered environmental props, armored landmarks, directional lighting, and smart roof visibility.",
            publicPreservedSummary = "All ten story chapters, 150 stages, thirty named bosses, five mission types, four-wave combat pacing, weapons, gear, inventory, forging, unlocks, audio mixer, music tracks, graphics presets, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "High-Detail Battlefield Materials & Structures",
                    description = "Replaced flat painted ground and prop surfaces with crisp top-down sand, cracked concrete, asphalt, industrial metal grating, arctic ice, alien organic ground, ruined city rubble, and bunker roofing across every theater."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Smart Overhead Roof Visibility",
                    description = "Bunker and building roofs remain solid when empty and step back when fighters or pickups move underneath, keeping sightlines clear without changing cover or navigation."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Environmental Polish & Combat Readability",
                    description = "Added armored glowing pit landmarks, realistic flora and rock clusters, directional shadows, softer atmospheric sun shafts, and brighter cargo containers for sharper target contrast in every biome."
                )
            ),
            summary = "Battlefield visual overhaul with 16 seamless orthographic 90-degree top-down textures, native Canvas rendering pipeline, bolted industrial pit landmarks, biome-authentic clutter, and contextual building roof visibility (v1.7.0, versionCode 19).",
            preservedSystemsSummary = "Preserved strict 90-degree top-down camera, LOW/MEDIUM/HIGH/ULTRA presets, 10-chapter / 150-stage campaign, 30 named bosses, combat/AI, progression, save architecture, Firebase/Firestore/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Seamless Top-Down Raster Textures, Native Renderer & Contextual Roof Visibility",
                    description = "Added 13 seamless orthographic top-down drawables (img_tex_*) alongside 3 existing ground/road/concrete assets; rewrote BattlefieldTextureCache.kt to cache bounded BitmapShader materials via AdaptiveHybridCache; softened StageMapTheme groundTint alphas in CampaignData.kt; added BattlefieldNativeRenderer.kt with frustum culling, bolted armored pit landmarks, biome clutter clusters, and softened sun shafts; updated BattlefieldArchitectureRenderer.kt with RoofVisibilityResolver (0.88f opaque / 0.12f revealed) and native drawing; delegated world rendering from BattlefieldCanvas.kt; added BattlefieldVisualVerificationTest.kt rendering 10 1280x720 PNG verification frames via Robolectric Native Graphics.",
                    affectedFeatures = listOf("Battlefield Rendering", "Texture Streaming & Caching", "Contextual Roof Visibility", "Chapter Environments", "Visual Verification Tests"),
                    changedFiles = listOf(
                        "app/src/main/res/drawable/img_tex_alien_jungle_1798024714931.jpg",
                        "app/src/main/res/drawable/img_tex_industrial_metal_1798024716388.jpg",
                        "app/src/main/res/drawable/img_tex_arctic_ice_1798024715472.jpg",
                        "app/src/main/res/drawable/img_tex_scifi_lab_1798024716470.jpg",
                        "app/src/main/res/drawable/img_tex_alien_bio_1798024717426.jpg",
                        "app/src/main/res/drawable/img_tex_ruined_city_1798024728389.jpg",
                        "app/src/main/res/drawable/img_tex_canyon_rock_1798024729715.jpg",
                        "app/src/main/res/drawable/img_tex_mountain_stone_1798024729807.jpg",
                        "app/src/main/res/drawable/img_tex_alien_dominion_1798024730019.jpg",
                        "app/src/main/res/drawable/img_tex_bunker_roof_1798024730493.jpg",
                        "app/src/main/res/drawable/img_tex_corrugated_metal_1798024745260.jpg",
                        "app/src/main/res/drawable/img_tex_wood_crate_1798024744615.jpg",
                        "app/src/main/res/drawable/img_tex_sandbag_burlap_1798024746107.jpg",
                        "app/src/main/java/com/example/game/BattlefieldTextureCache.kt",
                        "app/src/main/java/com/example/game/CampaignData.kt",
                        "app/src/main/java/com/example/ui/BattlefieldArchitectureRenderer.kt",
                        "app/src/main/java/com/example/ui/BattlefieldNativeRenderer.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/test/java/com/example/BattlefieldVisualVerificationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Zero new third-party dependencies; uses Android BitmapShader, LightingColorFilter, android.graphics.Canvas, and existing AdaptiveHybridCache."),
                    technicalNotes = "Verification tests use @GraphicsMode(NATIVE) in Robolectric to render 1280x720 frames headless without device GPU profiling."
                )
            )
        ),
        VersionRecord(
            versionName = "1.8.0",
            versionCode = 20,
            releaseDate = "2026-12-23",
            publicSummary = "Rebuilt Chapter 1 — Stage 1 as a full 3D tactical action battlefield featuring a vibrant angled camera, stylized desert landmarks, independent movement and aim, and five discoverable Recon sectors.",
            publicPreservedSummary = "All 149 subsequent stages, ten story chapters, thirty bosses, weapons, gear, inventory, forging, unlocks, graphics presets, audio mixer, music tracks, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Full-3D Opening Mission (Chapter 1 — Stage 1)",
                    description = "Experience Chapter 1 Stage 1 from a clear angled 3D perspective overlooking sculpted sandstone mesas, oasis palms, guard watchtowers, destructible crates, and articulated heroes and alien foes."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Independent Movement & Natural Orientation",
                    description = "Move freely in any direction without enemy lock-on pulling your path, while lower-body running and backpedaling stay separate from your weapon aim and automatic firing."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Sector Reconnaissance & Fog of War",
                    description = "Explore the desert outpost to clear Battlefield fog, reveal minimap landmarks, and activate five Recon Beacons for tactical drops and bonus rewards."
                )
            ),
            summary = "Chapter 1 — Stage 1 full-3D vertical slice using Google Filament (58-degree angled camera, sculpted hero/enemy/environment GLBs, split lower/upper character heading, Stage 1 Recon Beacons & fog-of-war) while isolating Stages 2..150 on 2D BattlefieldCanvas (v1.8.0, versionCode 20).",
            preservedSystemsSummary = "Preserved all Stages 2..150 2D gameplay and BattlefieldCanvas rendering, combat stats, weapons, gear, progression, save schemas, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Stage 1 Full-3D Filament Environment, Camera & Character Rig",
                    description = "Upgraded operator_player.glb, enemy_alien.glb, desert_terrain.glb, and desert_rock.glb; added foliage_palm.glb, foliage_shrub.glb, terrain_mesa.glb, discovery_beacon.glb, outpost_watchtower.glb, and fog_shroud.glb; added Rhd25DCamera.forStage1Full3D() (58 deg pitch, 46 deg FOV); split PlayerState.bodyAngle from aimAngle in GameEngine and Rhd25DCharacterAnimator.computeCharacterHeading; built Stage1Exploration, minimap fog overlay, and HUD recon pill.",
                    affectedFeatures = listOf("Stage 1 3D Rendering", "Stage 1 Exploration & Fog of War", "Decoupled Character Heading", "Isometric 3D Camera"),
                    changedFiles = listOf(
                        "app/src/main/assets/rhd25d/operator_player.glb",
                        "app/src/main/assets/rhd25d/enemy_alien.glb",
                        "app/src/main/assets/rhd25d/desert_terrain.glb",
                        "app/src/main/assets/rhd25d/desert_rock.glb",
                        "app/src/main/assets/rhd25d/foliage_palm.glb",
                        "app/src/main/assets/rhd25d/foliage_shrub.glb",
                        "app/src/main/assets/rhd25d/terrain_mesa.glb",
                        "app/src/main/assets/rhd25d/discovery_beacon.glb",
                        "app/src/main/assets/rhd25d/outpost_watchtower.glb",
                        "app/src/main/assets/rhd25d/fog_shroud.glb",
                        "app/src/main/java/com/example/prototype25d/Rhd25DAssetLoader.kt",
                        "app/src/main/java/com/example/prototype25d/Rhd25DCamera.kt",
                        "app/src/main/java/com/example/prototype25d/Rhd25DCharacterAnimator.kt",
                        "app/src/main/java/com/example/prototype25d/Rhd25DStage1Renderer.kt",
                        "app/src/main/java/com/example/prototype25d/Rhd25DStage1Scene.kt",
                        "app/src/main/java/com/example/game/Stage1Exploration.kt",
                        "app/src/main/java/com/example/game/GameModels.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/GamePreferences.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/main/java/com/example/ui/ControlsOverlay.kt",
                        "app/src/main/java/com/example/ui/GameHud.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing Google Filament 1.56.0 gltfio/filament-android-utils and DataStore Preferences."),
                    technicalNotes = "Strictly gated by Stage1RenderModePolicy and Stage1Exploration so all 149 stages (2..150) remain completely unchanged."
                )
            )
        ),
        VersionRecord(
            versionName = "1.9.0",
            versionCode = 21,
            releaseDate = "2026-12-23",
            publicSummary = "Reimagined Chapter 1 — Stage 1 as a lush, sunlit overgrown sanctuary filled with ancient sandstone ruins, luminous oasis springs, dense layered foliage, and atmospheric golden-hour depth.",
            publicPreservedSummary = "All 149 subsequent stages, ten story chapters, thirty bosses, heroes, enemies, weapons, gear, Recon sectors, combat balance, graphics presets, audio mixer, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Lush Overgrown Sanctuary & Oasis Springs (Stage 1)",
                    description = "Replaced the bare desert floor in Chapter 1 Stage 1 with sculpted emerald meadows, carved sandstone causeways, beveled courtyard terraces, overgrown stone arches, rune pillars, and glowing turquoise anomaly pools."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Rich Vegetation, Golden Sunlight & Depth Haze",
                    description = "Added multi-tiered broadleaf trees, flowering shrubs, meadow wildflower clusters, mossy canyon mesas, warm golden-hour lighting with azure sky bounce, and smooth atmospheric depth fog tuned to your graphics preset."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Crystal-Clear Combat & Exploration Readability",
                    description = "Framed every road, bunker roof, destructible crate, enemy silhouette, and Recon Beacon cleanly so combat sightlines and obstacle boundaries remain crisp across all detail presets."
                )
            ),
            summary = "Chapter 1 — Stage 1 (globalIndex == 0) stylized-realistic 3D environment visual redesign inspired by premium mobile MOBA battlefields using custom original Filament GLB geometry, atmospheric distance/height fog, lush meadows, oasis pools, ancient arches, and preset-scaled culling (v1.9.0, versionCode 21).",
            preservedSystemsSummary = "Preserved Stages 2..150 on 2D BattlefieldCanvas, 1:1 obstacle collisions, Stage 1 Recon Beacons & fog-of-war, character/enemy rigs, weapons, gear, progression, save schemas, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Stage 1 Overgrown Sanctuary GLBs, Atmosphere & Quality Culling",
                    description = "Added 7 new GLB environment assets (causeway_slab.glb, courtyard_platform.glb, foliage_canopy_tree.glb, ruin_arch_bridge.glb, oasis_pool.glb, foliage_grass_cluster.glb, relic_pillar.glb) and upgraded 13 existing Stage 1 environment GLBs while preserving obstacle bounds and roof BLEND alphaMode; added TEX_RUINED_STONE to Rhd25DAssetLoader (33 GLBs, 11 textures); created Stage1EnvironmentLayout & Stage1EnvironmentQuality with lane/obstacle/beacon clearance and LOW/MEDIUM/HIGH/ULTRA density + distance culling; enabled Filament View.FogOptions and golden-hour SH IBL in Rhd25DStage1Renderer and Rhd25DStage1Scene.",
                    affectedFeatures = listOf("Stage 1 3D Environment", "Stage 1 Atmospheric Lighting & Fog", "Stage 1 Adaptive Foliage Culling", "Asset Loader Catalog"),
                    changedFiles = listOf(
                        "app/src/main/assets/rhd25d/causeway_slab.glb",
                        "app/src/main/assets/rhd25d/courtyard_platform.glb",
                        "app/src/main/assets/rhd25d/foliage_canopy_tree.glb",
                        "app/src/main/assets/rhd25d/ruin_arch_bridge.glb",
                        "app/src/main/assets/rhd25d/oasis_pool.glb",
                        "app/src/main/assets/rhd25d/foliage_grass_cluster.glb",
                        "app/src/main/assets/rhd25d/relic_pillar.glb",
                        "app/src/main/assets/rhd25d/desert_terrain.glb",
                        "app/src/main/assets/rhd25d/helipad_pad.glb",
                        "app/src/main/assets/rhd25d/bunker_wall_seg.glb",
                        "app/src/main/assets/rhd25d/concrete_barrier.glb",
                        "app/src/main/assets/rhd25d/airlock_pillar.glb",
                        "app/src/main/assets/rhd25d/bunker_roof_canopy.glb",
                        "app/src/main/assets/rhd25d/desert_rock.glb",
                        "app/src/main/assets/rhd25d/terrain_mesa.glb",
                        "app/src/main/assets/rhd25d/foliage_palm.glb",
                        "app/src/main/assets/rhd25d/foliage_shrub.glb",
                        "app/src/main/assets/rhd25d/outpost_watchtower.glb",
                        "app/src/main/assets/rhd25d/discovery_beacon.glb",
                        "app/src/main/assets/rhd25d/marking_strip.glb",
                        "app/src/main/java/com/example/prototype25d/Stage1EnvironmentLayout.kt",
                        "app/src/main/java/com/example/prototype25d/Rhd25DAssetLoader.kt",
                        "app/src/main/java/com/example/prototype25d/Rhd25DStage1Renderer.kt",
                        "app/src/main/java/com/example/prototype25d/Rhd25DStage1Scene.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing Google Filament 1.70.2 View.FogOptions and custom original glTF 2.0 assets."),
                    technicalNotes = "Strictly isolated to Chapter 1 Stage 1 (globalIndex == 0). Stages 2..150 remain untouched on 2D BattlefieldCanvas."
                )
            )
        ),
        VersionRecord(
            versionName = "1.9.1",
            versionCode = 22,
            releaseDate = "2026-12-23",
            publicSummary = "Implemented Phase 1 terrain and ground material redesign for Chapter 1 — Stage 1, replacing flat ground with continuous 3D sculpted relief and multi-material blended PBR textures.",
            publicPreservedSummary = "Preserved all subsequent stages, combat systems, weapons, gear, progression, saves, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Phase 1 Terrain & Ground Material Redesign (Stage 1)",
                    description = "Upgraded Chapter 1 Stage 1 ground rendering to continuous 3D sculpted relief with smooth signed distance field blending between grass, compacted dirt, weathered stone, and damp moss."
                )
            ),
            summary = "Implemented Phase 1 terrain and ground material redesign for Chapter 1 — Stage 1 using Stage1TerrainProfile, Stage1TerrainBuilder, and 15 custom PBR texture maps (v1.9.1, versionCode 22).",
            preservedSystemsSummary = "Preserved Stages 2..150 on 2D BattlefieldCanvas, combat mechanics, 1:1 obstacle collisions, Recon Beacons, progression, saves, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Phase 1 Terrain & Ground Material Redesign",
                    description = "Created Stage1TerrainProfile and Stage1TerrainBuilder to generate continuous sculpted 3D terrain with smooth SDF multi-material blending for grass, compacted dirt, weathered stone flagstones, concrete pads, and damp moss borders, eliminating flat dark leaf tiling and rectangular patches in Stage 1.",
                    affectedFeatures = listOf("Stage 1 3D Terrain", "Stage 1 Ground PBR Materials"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/prototype25d/Stage1TerrainProfile.kt",
                        "app/src/main/java/com/example/prototype25d/Stage1TerrainBuilder.kt",
                        "app/src/main/java/com/example/prototype25d/Rhd25DAssetLoader.kt",
                        "app/src/main/java/com/example/prototype25d/Rhd25DStage1Scene.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses Google Filament 1.70.2 and Android graphics APIs."),
                    technicalNotes = "Strictly isolated to Chapter 1 Stage 1. Stages 2..150 remain untouched on 2D BattlefieldCanvas."
                )
            )
        ),
        VersionRecord(
            versionName = "1.10.0",
            versionCode = 23,
            releaseDate = "2026-12-24",
            publicSummary = "Converted the entire RHD campaign into a unified, pure top-down 2D tactical shooter across all 150 stages with smooth overhead camera tracking and Stage 1 fog-of-war and Recon Beacons rendered directly on the battlefield.",
            publicPreservedSummary = "Preserved all 150 campaign stages, story chapters, bosses, weapons, gear, progression, controls, collisions, saves, settings, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Unified Pure 2D Top-Down Rendering",
                    description = "Every stage including Chapter 1 Stage 1 now renders through the fast, crisp 90-degree overhead 2D battlefield with smooth player-following camera movement."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Stage 1 Fog-of-War & Recon Beacons",
                    description = "Explore Chapter 1 Stage 1 with pulsing Recon Beacons and tactical fog-of-war drawn directly on the top-down battlefield alongside the minimap."
                ),
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.CONTENT_CHANGES,
                    title = "Leaner & Faster App Footprint",
                    description = "Removed all unused 3D/2.5D rendering systems, models, and textures, restored full campaign progression across all 150 stages, and improved overall performance and stability."
                )
            ),
            summary = "Converted the entire RHD game to a pure 2D top-down architecture using BattlefieldCanvas across all 150 stages, removed Filament/gltfio and all prototype25d/GLB systems, restored normal campaign progression, and added 2D Stage 1 fog-of-war and Recon Beacon rendering (v1.10.0, versionCode 23).",
            preservedSystemsSummary = "Preserved all 150 stages, 2D textures and assets, combat mechanics, controls, collisions, progression, equipment, saves, settings, music, SFX, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.REMOVALS,
                    title = "Pure 2D Top-Down Conversion & 3D Removal",
                    description = "Switched MainActivity directly to BattlefieldCanvas for all 150 stages, added BattlefieldNativeRenderer.drawStage1ExplorationOverlay for Stage 1 fog-of-war and Recon Beacons, removed temporary Stage 1-only lock checks from GameViewModel and CampaignSelectOverlay, removed onOpen25DPrototype/show25DPrototype UI from TitleOverlay and MainActivity, deleted the prototype25d package (24 files), deleted 33 .glb models and 6 exclusive 3D drawables, removed Filament and gltfio dependencies from Gradle and libs.versions.toml, replaced obsolete 3D tests with Pure2DConversionTest.",
                    affectedFeatures = listOf("Unified 2D Renderer", "Stage 1 Exploration 2D Overlay", "Campaign Progression", "Dependency Cleanup"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/java/com/example/ui/TitleOverlay.kt",
                        "app/src/main/java/com/example/ui/CampaignSelectOverlay.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/BattlefieldNativeRenderer.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/build.gradle.kts",
                        "gradle/libs.versions.toml",
                        "app/src/test/java/com/example/Pure2DConversionTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Removed com.google.android.filament:filament-android and com.google.android.filament:gltfio-android (1.70.2)."),
                    technicalNotes = "Zero 3D or 2.5D rendering systems remain in active code or assets. All 2D raster textures under img_tex_*, img_desert_ground_*, img_asphalt_road_*, and img_concrete_pad_* are retained."
                )
            )
        ),
        VersionRecord(
            versionName = "1.10.1",
            versionCode = 24,
            releaseDate = "2026-12-24",
            publicSummary = "Completed final verification and stabilization of the unified pure 2D top-down battlefield across all 150 campaign stages, camera tracking, and Stage 1 exploration rewards.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, visual effects, gameplay, controls, progression, inventory, saves, music, sound settings, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.BUG_FIXES,
                    title = "Unified 2D Polish & Verification",
                    description = "Cleaned up minor migration leftovers and verified smooth overhead camera scaling, map boundary clamping, and Stage 1 Recon Beacon rewards and fog-of-war discovery."
                )
            ),
            summary = "Final verification and stabilization pass for RHD's pure 2D top-down migration: removed duplicate BattlefieldCanvas import in MainActivity.kt and expanded Pure2DConversionTest coverage (v1.10.1, versionCode 24).",
            preservedSystemsSummary = "Preserved all 150 stages, 2D textures and VFX, combat, controls, progression, inventory, saves, music, sound settings, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.BUG_FIXES,
                    title = "Duplicate Import Cleanup & Expanded 2D Tests",
                    description = "Removed duplicate BattlefieldCanvas import from MainActivity.kt and added verification tests for Stage 1 Recon Beacon discovery rewards, all-5-beacon completion bonus, fog-of-war reveal growth, viewport scaling and 4-corner camera clamping, 2D texture cache loading, and MainActivity import hygiene.",
                    affectedFeatures = listOf("MainActivity Imports", "2D Camera & Viewport Scaling", "Stage 1 Recon Rewards", "Automated Verification"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/test/java/com/example/Pure2DConversionTest.kt",
                        "app/src/test/java/com/example/HomeMusicPolicyAndVersioningTest.kt",
                        "app/src/test/java/com/example/VersionHistoryAndUiRobolectricTest.kt",
                        "app/src/test/java/com/example/BattlefieldDiversityV15Test.kt",
                        "app/src/test/java/com/example/RhdV16ArchitectureTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("No dependency changes; Filament/gltfio remain removed."),
                    technicalNotes = "Verified zero active 3D/2.5D/Filament/glTF/GLB references across app/, gradle/, build.gradle.kts, and settings.gradle.kts."
                )
            )
        ),
        VersionRecord(
            versionName = "1.11.0",
            versionCode = 25,
            releaseDate = "2026-12-24",
            publicSummary = "Upgraded Chapter 1 Stage 1 with detailed top-down desert textures, natural organic ground transitions, weathered roads and buildings, sector landmarks, desert flora and rocks, enhanced Recon Beacons, smoother fog-of-war, and warm sunlit dust atmosphere.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Chapter 1 Stage 1 Desert Visual Overhaul",
                    description = "Explore a redesigned top-down opening desert outpost featuring natural wind-rippled sand, gravel trails, weathered sandstone courtyards, oasis and convoy landmarks, sparse desert scrub, detailed rooftops, warm lighting, and subtle drifting dust while leaving all later missions unchanged."
                )
            ),
            summary = "Upgraded Chapter 1 Stage 1 exclusively in pure 2D Canvas with bespoke orthographic desert textures, organic multi-ring terrain transitions, weathered roads and sandstone pads, sector landmarks, desert flora/rocks/debris, detailed rooftops, smoother Recon Beacons and fog-of-war, and reusable StageEnvironmentRenderer isolation alongside scripts/update_version.py automatic semantic versioning (v1.11.0, versionCode 25).",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Stage 1 Desert 2D Environment & Automatic Versioning",
                    description = "Upgraded Chapter 1 Stage 1 exclusively in pure 2D Canvas with bespoke orthographic desert textures, organic multi-ring terrain transitions, weathered roads and sandstone pads, sector landmarks, desert flora/rocks/debris, detailed rooftops, smoother Recon Beacons and fog-of-war, and reusable StageEnvironmentRenderer isolation alongside scripts/update_version.py automatic semantic versioning (v1.11.0, versionCode 25).",
                    affectedFeatures = listOf("Stage 1 Desert 2D Environment", "Modular Stage Visual Pipeline", "Automatic Semantic Versioning"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/Stage1EnvironmentTextures.kt",
                        "app/src/main/java/com/example/game/Stage1DesertSceneLayout.kt",
                        "app/src/main/java/com/example/ui/StageEnvironmentRenderer.kt",
                        "app/src/main/java/com/example/ui/Stage1DesertEnvironmentRenderer.kt",
                        "app/src/main/java/com/example/ui/BattlefieldNativeRenderer.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/test/java/com/example/Stage1VisualIsolationTest.kt",
                        "scripts/update_version.py",
                        "scripts/install_hooks.sh",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.12.0",
            versionCode = 26,
            releaseDate = "2026-12-24",
            publicSummary = "Enhanced the Chapter 1 Stage 1 desert ground transitions, weathered roads, and cover structures including sandbags, barriers, crates, containers, and compound walls while keeping all stages, combat, and progress unchanged.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Chapter 1 Stage 1 Desert & Cover Visual Upgrade",
                    description = "Refined sand and clay terrain blending with wind ripples, subtle erosion along road shoulders, and detailed 2D top-down cover surfaces with grounded contact shadows exclusively in Chapter 1 Stage 1."
                )
            ),
            summary = "Upgraded Chapter 1 Stage 1 ground blending and redesigned sandbags, concrete Jersey barriers, containers, wooden crates, compound walls, barbed wire fences, props, and world perimeter in pure 2D Canvas while keeping Stages 2..150 and all gameplay/collisions untouched.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Stage 1 Desert Terrain & Obstacle Redesign",
                    description = "Upgraded Chapter 1 Stage 1 ground blending and redesigned sandbags, concrete Jersey barriers, containers, wooden crates, compound walls, barbed wire fences, props, and world perimeter in pure 2D Canvas while keeping Stages 2..150 and all gameplay/collisions untouched.",
                    affectedFeatures = listOf("Chapter 1 Stage 1 Desert Visuals", "Pure 2D Top-Down Obstacle Redesign"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Zero per-frame allocations; coprime anti-tiling shader passes; obstacle footprint invariance verified against MapBuilder; verified across LOW/MEDIUM/HIGH/ULTRA presets via Stage1VisualIsolationTest."
                )
            )
        ),
        VersionRecord(
            versionName = "1.13.0",
            versionCode = 27,
            releaseDate = "2026-12-24",
            publicSummary = "Explore five visually distinct outpost sectors in Chapter 1 Stage 1 with drifting cloud shadows, gentle desert breeze motion, weathered outpost details, and animated Recon Beacons.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Chapter 1 Stage 1 Living Desert & Exploration Upgrade",
                    description = "Added distinct ground tones and landmark details across the oasis, watchtower, convoy road, cargo depot, and south relay alongside subtle animated breeze sway, soft cloud shadows, gentle heat shimmer, abandoned outpost markings, and animated Recon Beacon indicators while keeping all combat, controls, saves, and Stages 2 to 150 unchanged."
                )
            ),
            summary = "Upgraded Chapter 1 Stage 1 in pure 2D top-down Canvas with distinct sector identities, gentle living atmosphere (dust wisps, swaying desert flora, drifting cloud shadows, subtle heat shimmer), abandoned outpost environmental storytelling, and animated Recon Beacon sweeps while preserving Stages 2..150, collisions, progression, and performance.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Stage 1 Desert Exploration & Living Atmosphere",
                    description = "Upgraded Chapter 1 Stage 1 in pure 2D top-down Canvas with distinct sector identities, gentle living atmosphere (dust wisps, swaying desert flora, drifting cloud shadows, subtle heat shimmer), abandoned outpost environmental storytelling, and animated Recon Beacon sweeps while preserving Stages 2..150, collisions, progression, and performance.",
                    affectedFeatures = listOf("Chapter 1 Stage 1 Sector Identity", "Living 2D Desert Atmosphere", "Environmental Storytelling & Recon Beacons"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/Stage1DesertSceneLayout.kt",
                        "app/src/main/java/com/example/ui/Stage1DesertEnvironmentRenderer.kt",
                        "app/src/main/java/com/example/ui/StageEnvironmentRenderer.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/BattlefieldNativeRenderer.kt",
                        "app/src/test/java/com/example/Stage1VisualIsolationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Pure 2D Canvas exploration upgrade isolated strictly to globalIndex == 0 with cached shaders/gradients, GraphicsPreset & AdaptivePerformanceProfile gating, and collision-clear prop placement."
                )
            )
        ),
        VersionRecord(
            versionName = "1.13.1",
            versionCode = 28,
            releaseDate = "2026-12-24",
            publicSummary = "Adjusted the Chapter 1 Stage 1 overhead camera closer by 15% for clearer visibility of your soldier, desert terrain, and cover while keeping controls, minimap, and all other stages unchanged.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Chapter 1 Stage 1 Camera Zoom Refinement",
                    description = "Refined the Chapter 1 Stage 1 top-down camera scale (+15%) with smooth player following and clean map-edge framing while preserving HUD sizing, touch controls, minimap accuracy, and original camera scale across Stages 2 to 150."
                )
            ),
            summary = "Applied a configurable 1.15f Stage 1-only camera zoom multiplier in pure 2D top-down Canvas via unified viewport scaling and bounds clamping while keeping Stages 2..150 at 1.0x, HUD/minimap/touch controls screen-aligned, and zero double-scaling.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Stage 1 Camera Zoom Adjustment (1.15x)",
                    description = "Applied a configurable 1.15f Stage 1-only camera zoom multiplier in pure 2D top-down Canvas via unified viewport scaling and bounds clamping while keeping Stages 2..150 at 1.0x, HUD/minimap/touch controls screen-aligned, and zero double-scaling.",
                    affectedFeatures = listOf("Stage 1 Camera Zoom", "Smooth Follow & Edge Clamping"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/test/java/com/example/Pure2DConversionTest.kt",
                        "app/src/test/java/com/example/Stage1VisualIsolationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Added GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM = 1.15f, stage1CameraZoomMultiplier, updateViewport, clampCameraToWorldBounds, and world/screen coordinate helpers scoped strictly to globalIndex == 0."
                )
            )
        ),
        VersionRecord(
            versionName = "1.13.2",
            versionCode = 29,
            releaseDate = "2026-12-24",
            publicSummary = "Added subtle wind-driven desert dust particles and breeze wisps to Chapter 1 Stage 1, scaled smoothly across Low, Medium, High, and Ultra graphics presets.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Chapter 1 Stage 1 Wind-Driven Desert Dust",
                    description = "Added lightweight wind-driven sand motes and subtle breeze streaks across Chapter 1 Stage 1 that scale cleanly with your selected graphics preset and keep combat visibility sharp on all other stages unchanged."
                )
            ),
            summary = "Enhanced Stage1DesertEnvironmentRenderer and Stage1DesertSceneLayout with zero-allocation wind-driven desert dust motes, sunlit dust glints, and wind streaks scaled cleanly across LOW, MEDIUM, HIGH, and ULTRA graphics presets and AdaptivePerformanceProfile.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Stage 1 Wind-Driven Dust Particles",
                    description = "Enhanced Stage1DesertEnvironmentRenderer and Stage1DesertSceneLayout with zero-allocation wind-driven desert dust motes, sunlit dust glints, and wind streaks scaled cleanly across LOW, MEDIUM, HIGH, and ULTRA graphics presets and AdaptivePerformanceProfile.",
                    affectedFeatures = listOf("Wind-Driven Desert Dust Particles", "Graphics Preset & Adaptive Scaling"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/Stage1DesertSceneLayout.kt",
                        "app/src/main/java/com/example/ui/Stage1DesertEnvironmentRenderer.kt",
                        "app/src/test/java/com/example/Stage1VisualIsolationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Added Stage1WindDustParticle layout entries (44 particles) and windDustParticleCount/windDustWispCount/drawWindDrivenDustParticles with zero per-frame allocations."
                )
            )
        ),
        VersionRecord(
            versionName = "1.13.3",
            versionCode = 30,
            releaseDate = "2026-12-24",
            publicSummary = "Upgraded Chapter 1 Stage 1 with high-quality 2D player movement visuals, including idle breathing, smooth walking/running animation, foot placement, smooth turning, sandy footprints, dust puffs, and a soft contact shadow.",
            publicPreservedSummary = "Preserved Stages 2..150, campaign progression, combat, controls, collisions, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Chapter 1 Stage 1 Player Movement Visuals",
                    description = "Added idle breathing, smooth walking/running, foot placement, smooth turning, sandy footprints, dust puffs, and a soft contact shadow exclusively to Chapter 1 Stage 1."
                )
            ),
            summary = "Upgraded Stage1ExplorationState, Stage1DesertEnvironmentRenderer, and PlayerRenderer with smooth body turning, idle breathing, walking/running animation, sandy footprints with natural fading, dust puffs, and soft contact shadow for Chapter 1 Stage 1.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Stage 1 Player Movement Visuals & Footprints",
                    description = "Upgraded Stage1ExplorationState, Stage1DesertEnvironmentRenderer, and PlayerRenderer with smooth body turning, idle breathing, walking/running animation, sandy footprints with natural fading, dust puffs, and soft contact shadow for Chapter 1 Stage 1.",
                    affectedFeatures = listOf("Stage 1 Player Movement Visuals", "Footprints & Dust Puffs"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/Stage1Exploration.kt",
                        "app/src/main/java/com/example/ui/Stage1DesertEnvironmentRenderer.kt",
                        "app/src/main/java/com/example/ui/PlayerRenderer.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Added Stage1Footprint and Stage1DustPuff tracking in Stage1ExplorationState, rendered footprints and dust puffs in Stage1DesertEnvironmentRenderer, and split bodyAngle / aimAngle rotation in PlayerRenderer."
                )
            )
        ),
        VersionRecord(
            versionName = "1.14.0",
            versionCode = 31,
            releaseDate = "2026-12-24",
            publicSummary = "Introduced natural desert shrubs, enhanced sector discovery reveals, and refined visual landmarks across Chapter 1 Stage 1 while preserving all campaign progress.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Stage 1 Exploration & Flora Upgrade",
                    description = "Added natural low-growing desert bushes, cluster vegetation near the Northwest Oasis, gradual sector approach reveals, and entry notifications across Stage 1 without impacting combat balance or other campaign stages."
                )
            ),
            summary = "Chapter 1 Stage 1 Environmental Discovery & Desert Bushes (v1.14.0, versionCode 31).",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Chapter 1 Stage 1 Environmental Discovery & Desert Bushes",
                    description = "Chapter 1 Stage 1 Environmental Discovery & Desert Bushes (v1.14.0, versionCode 31).",
                    affectedFeatures = listOf("Chapter 1 Stage 1 Environmental Discovery & Desert Bushes"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.15.0",
            versionCode = 32,
            releaseDate = "2026-12-24",
            publicSummary = "Introduced a redesigned top-down tactical operator exclusively in Chapter 1 — Stage 1.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Stage 1 Player Character Upgrade",
                    description = "Upgraded the Stage 1 player character with layered charcoal, olive, and warm brown gear, a compact backpack, articulated movement, subtle fabric and pack motion, and desert-matched lighting and shadows while keeping Stages 2-150 and all gameplay unchanged."
                )
            ),
            summary = "Added a layered pure 2D top-down tactical operator renderer and 4x supersampled cached sprite layers exclusively for Chapter 1 — Stage 1, with zero per-frame allocations, articulated IK arms, subtle secondary backpack/hem motion, desert-matched lighting, and preset scaling across LOW/MEDIUM/HIGH/ULTRA.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Stage 1 Player Character Visual Upgrade",
                    description = "Added a layered pure 2D top-down tactical operator renderer and 4x supersampled cached sprite layers exclusively for Chapter 1 — Stage 1, with zero per-frame allocations, articulated IK arms, subtle secondary backpack/hem motion, desert-matched lighting, and preset scaling across LOW/MEDIUM/HIGH/ULTRA.",
                    affectedFeatures = listOf("stage1_visuals", "player_character"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/Stage1OperatorSpriteCache.kt",
                        "app/src/main/java/com/example/ui/Stage1OperatorRenderer.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/BattlefieldNativeRenderer.kt",
                        "app/src/test/java/com/example/Stage1PlayerVisualVerificationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.15.1",
            versionCode = 33,
            releaseDate = "2026-12-24",
            publicSummary = "Increased player visual size by 30% and added dynamic desert dust puffs and matching boot prints in Chapter 1 — Stage 1.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Stage 1 Character Readability & Desert Boot Dust",
                    description = "In Chapter 1 — Stage 1, the operator now renders at 1.30x visual scale with crisper layer contrast and tighter grounded shadows for clearer readability over sand, stone, and concrete. Moving and dashing kick up terrain-matched dust puffs and aligned footprints while keeping Stages 2-150, camera zoom, collisions, movement speed, and saves unchanged."
                )
            ),
            summary = "Added configurable Stage 1-only 1.30x player visual scale multiplier, tighter grounded contact & per-boot shadows, sharper clothing layer contrast, and zero-allocation terrain-aware billowing boot dust & scale-aligned recessed footprints matching Stage 1 desert wind direction.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Stage 1 Player Scale (1.30x) & Dynamic Boot Dust",
                    description = "Added configurable Stage 1-only 1.30x player visual scale multiplier, tighter grounded contact & per-boot shadows, sharper clothing layer contrast, and zero-allocation terrain-aware billowing boot dust & scale-aligned recessed footprints matching Stage 1 desert wind direction.",
                    affectedFeatures = listOf("stage1_visuals", "player_character"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/Stage1Exploration.kt",
                        "app/src/main/java/com/example/ui/Stage1DesertEnvironmentRenderer.kt",
                        "app/src/main/java/com/example/ui/Stage1OperatorRenderer.kt",
                        "app/src/main/java/com/example/ui/Stage1OperatorSpriteCache.kt",
                        "app/src/test/java/com/example/Stage1PlayerVisualVerificationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.16.0",
            versionCode = 34,
            releaseDate = "2026-12-24",
            publicSummary = "Refreshed enemy troops, drones, and armored tanks in the opening stage with clearer silhouettes, smoother movement, and desert wear.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Chapter 1 Stage 1 Enemy Redesign",
                    description = "Each enemy type in Chapter 1 Stage 1 now wears distinct gear, colors, and weapons that stand out clearly against sand and concrete while keeping the same combat timing and challenge."
                )
            ),
            summary = "Replaced baseline flat enemy visuals exclusively in Chapter 1 Stage 1 with cached pure 2D layered raiders, articulated arms, deterministic 4-variant wear, upgraded tank bosses, desert lighting, and ground dust wisps.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Stage 1 Enemy Visual Upgrade",
                    description = "Replaced baseline flat enemy visuals exclusively in Chapter 1 Stage 1 with cached pure 2D layered raiders, articulated arms, deterministic 4-variant wear, upgraded tank bosses, desert lighting, and ground dust wisps.",
                    affectedFeatures = listOf("Stage 1 Enemies"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/Stage1EnemySpriteCache.kt",
                        "app/src/main/java/com/example/ui/Stage1EnemyRenderer.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/test/java/com/example/Stage1EnemyVisualVerificationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.17.0",
            versionCode = 35,
            releaseDate = "2026-12-24",
            publicSummary = "Added gentle blowing desert wind and sand drift in the opening stage, along with desert-camouflaged armored tanks and detailed mortar troops.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Desert Wind, Camo Tanks & Mortar Crew",
                    description = "Chapter 1 Stage 1 now features subtle drifting desert wind and sand across the ground, weathered camouflaged tank bosses with moving treads, and mortar specialists with visible loading and launch smoke animations."
                )
            ),
            summary = "Added zero-allocation world-space blowing desert wind ribbons and drifting sand grains, pre-baked 4x supersampled desert-camouflage weathered tank boss sprites with animated treads, and upgraded mortar enemy silhouettes with state-driven bracing/loading/firing animations exclusively in Chapter 1 Stage 1.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Stage 1 Desert Wind, Camo Tanks & Mortar Upgrade",
                    description = "Added zero-allocation world-space blowing desert wind ribbons and drifting sand grains, pre-baked 4x supersampled desert-camouflage weathered tank boss sprites with animated treads, and upgraded mortar enemy silhouettes with state-driven bracing/loading/firing animations exclusively in Chapter 1 Stage 1.",
                    affectedFeatures = listOf("Stage 1 Desert Wind", "Stage 1 Heavy Tanks", "Stage 1 Mortar Enemy"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/Stage1DesertGroundWindLayer.kt",
                        "app/src/main/java/com/example/ui/Stage1DesertTankSpriteCache.kt",
                        "app/src/main/java/com/example/ui/Stage1DesertEnvironmentRenderer.kt",
                        "app/src/main/java/com/example/ui/Stage1EnemySpriteCache.kt",
                        "app/src/main/java/com/example/ui/Stage1EnemyRenderer.kt",
                        "app/src/test/java/com/example/Stage1WindTankMortarVerificationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.18.0",
            versionCode = 36,
            releaseDate = "2026-12-24",
            publicSummary = "Desert tank and mortar specialist units now appear right in Chapter 1 Stage 1.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Stage 1 Special Enemy Encounters",
                    description = "Both the armored desert tank and the mortar specialist now enter normal Stage 1 Wave 1 gameplay with balanced damage and pacing, preserving later stages and all progression rules."
                )
            ),
            summary = "Deployed existing desert-camo tank (BOSS_L1) and mortar specialist (MORTAR) directly into normal Chapter 1 Stage 1 Wave 1 gameplay within its 12-enemy budget, tuned for balanced starter survivability, while keeping Stages 2-150 unchanged.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Stage 1 Live Tank & Mortar Units",
                    description = "Deployed existing desert-camo tank (BOSS_L1) and mortar specialist (MORTAR) directly into normal Chapter 1 Stage 1 Wave 1 gameplay within its 12-enemy budget, tuned for balanced starter survivability, while keeping Stages 2-150 unchanged.",
                    affectedFeatures = listOf("gameplay", "stage1"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/test/java/com/example/Stage1SpecialUnitsGameplayTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Stage 1 vanguard flags deploy BOSS_L1 (hpMult=0.48, initialFireTimer=3.2s, volleyScale=0.42, cdScale=1.95, hullTurnRate=2.0) and MORTAR (hpMult=0.85, initialFireTimer=1.6s, dmgScale=0.55, cdScale=1.35) inside Wave 1 budget without altering CampaignData or DifficultyProgression gates for Stages 2-150."
                )
            )
        ),
        VersionRecord(
            versionName = "1.18.1",
            versionCode = 37,
            releaseDate = "2026-12-24",
            publicSummary = "Refined firing flashes, smooth weapon recoil, reload animations and HUD indicators, and team-colored projectile trails in Chapter 1 Stage 1 while preserving all gameplay mechanics and progression.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Chapter 1 Stage 1 Combat Animation & Visual Feedback Polish",
                    description = "Added smooth lowered-weapon reload poses with live HUD progress bars, synchronized muzzle flashes and subtle recoil recovery across characters, reduced excessive camera shake, and upgraded directional glowing projectile trails with clear team color contrast in Chapter 1 Stage 1."
                )
            ),
            summary = "Polished pure 2D character firing flashes, smooth recoil recovery, lowered-weapon reload pose with HUD progress indicators, restrained Stage 1 camera shake, and team-distinct glowing projectile trails exclusively in Chapter 1 Stage 1 while preserving Stages 2-150.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Stage 1 Action Animation, Reload Pose & Projectile Polish",
                    description = "Polished pure 2D character firing flashes, smooth recoil recovery, lowered-weapon reload pose with HUD progress indicators, restrained Stage 1 camera shake, and team-distinct glowing projectile trails exclusively in Chapter 1 Stage 1 while preserving Stages 2-150.",
                    affectedFeatures = listOf("Stage 1 Action Visuals & Recoil", "Player Reload Pose & HUD Indicator", "Stage 1 Team-Distinct Projectile Trails"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Zero-allocation Stage1OperatorRenderer reload/recoil blend + weapon-aligned Layer 8i flash, Stage1EnemyRenderer 64-slot bounded recoil tracker + mortar/drone/shield/pyro/tank flashes, GameHud/ControlsOverlay reload bars, and Stage1ProjectileRenderer with 48-slot spark pool and preset scaling strictly gated to Stage 1."
                )
            )
        ),
        VersionRecord(
            versionName = "1.18.2",
            versionCode = 38,
            releaseDate = "2026-12-24",
            publicSummary = "Refined enemy entrances and softened weapon flashes and screen shake in Chapter 1 Stage 1.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Chapter 1 Stage 1 Visual Polish",
                    description = "Enemies now arrive smoothly outside your active view or with a brief arrival cue and fade-in, while firing flashes, projectile glow, and impact reactions look cleaner and easier on the eyes."
                )
            ),
            summary = "Eliminated abrupt Stage 1 enemy pop-in with viewport-aware offscreen spawns, pre-spawn vanguard cues, and smooth fade-ins while restraining muzzle flashes, glow, screen shake, and recoil transitions.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Refine Stage 1 Spawn Cues and Action Animation Polish",
                    description = "Eliminated abrupt Stage 1 enemy pop-in with viewport-aware offscreen spawns, pre-spawn vanguard cues, and smooth fade-ins while restraining muzzle flashes, glow, screen shake, and recoil transitions.",
                    affectedFeatures = listOf("Stage 1 Spawn Lifecycle", "Stage 1 Visual Polish"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/GameModels.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/ui/EnemyRenderer.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/Stage1EnemyRenderer.kt",
                        "app/src/main/java/com/example/ui/Stage1OperatorRenderer.kt",
                        "app/src/main/java/com/example/ui/Stage1ProjectileRenderer.kt",
                        "app/src/test/java/com/example/Stage1SpawnAndAnimationRefineTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.18.3",
            versionCode = 39,
            releaseDate = "2026-12-24",
            publicSummary = "Updated Chapter 1 Stage 1 so every enemy unit arrives strictly from beyond the visible viewport with natural movement onto the desert battlefield.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Chapter 1 Stage 1 Off-Screen Enemy Spawning",
                    description = "Removed visible in-view spawning and fade-in transitions in Chapter 1 Stage 1. All enemy units, including armored tanks and mortar teams, now deploy strictly off-screen outside the visible camera view, safety margin, camera shake, and full unit footprint before advancing naturally into the arena while preserving all 150 campaign stages."
                )
            ),
            summary = "Enforced strict off-screen Stage 1 spawn validation against camera transform, zoom, follow offset, shake, safety margin, and full unit footprint with pending queue deferral and natural inward movement.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Stage 1 Strict Off-Screen Spawning",
                    description = "Enforced strict off-screen Stage 1 spawn validation against camera transform, zoom, follow offset, shake, safety margin, and full unit footprint with pending queue deferral and natural inward movement.",
                    affectedFeatures = listOf("stage1-offscreen-spawn-validation"),
                    changedFiles = listOf(
                        "GameEngine.kt",
                        "GameModels.kt",
                        "BattlefieldCanvas.kt",
                        "Stage1EnemyRenderer.kt",
                        "Stage1SpawnAndAnimationRefineTest.kt",
                        "Stage1SpecialUnitsGameplayTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.19.0",
            versionCode = 40,
            releaseDate = "2026-12-25",
            publicSummary = "Added a compact corner tactical radar minimap showing off-screen enemy positions and player orientation in Chapter 1 Stage 1, along with celebratory particles and a clean victory debrief screen upon stage clear.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Tactical Radar Minimap & Victory Celebration",
                    description = "Chapter 1 Stage 1 now features a compact radar minimap in the corner of the HUD displaying your facing direction, visible camera frame, and off-screen enemy positions, plus festive confetti/sparkle bursts and a streamlined victory overlay when clearing the stage."
                )
            ),
            summary = "Added compact corner Stage1TacticalMinimap showing player orientation cone, live camera viewport frame, and off-screen enemy radar pings for Chapter 1 Stage 1, added celebratory confetti/sparkle particles in GameEngine and BattlefieldCanvas, and built clean Stage1VictoryOverlay while preserving Stages 2..150 unchanged.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Chapter 1 Stage 1 Tactical Minimap & Victory Celebration",
                    description = "Added compact corner Stage1TacticalMinimap showing player orientation cone, live camera viewport frame, and off-screen enemy radar pings for Chapter 1 Stage 1, added celebratory confetti/sparkle particles in GameEngine and BattlefieldCanvas, and built clean Stage1VictoryOverlay while preserving Stages 2..150 unchanged.",
                    affectedFeatures = listOf("Tactical Minimap", "Victory Celebration", "Chapter 1 Stage 1 HUD"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/GameModels.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/ui/Stage1TacticalMinimap.kt",
                        "app/src/main/java/com/example/ui/GameHud.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/Stage1VictoryOverlay.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/res/values/strings.xml",
                        "app/src/test/java/com/example/Stage1MinimapAndVictoryTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Strictly scoped to Chapter 1 Stage 1; Stages 2..150 preserve TacticalMinimap, baseline celebration bursts, and StageClearOverlay."
                )
            )
        ),
        VersionRecord(
            versionName = "1.20.0",
            versionCode = 41,
            releaseDate = "2026-12-25",
            publicSummary = "Streamlined the Chapter 1 Stage 1 battle display with clean icons, simplified controls, and a clearer battlefield view.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Clean Stage 1 Combat HUD",
                    description = "Stage 1 now opens up more of the desert battlefield with compact health, shield, timer, wave, and objective icons, a cleaner corner radar and pause control, translucent touch buttons, and mission details tucked neatly into the pause screen."
                )
            ),
            summary = "Redesigned Chapter 1 Stage 1 HUD to a minimal icon-first layout with compact vitals/clock/wave/objective indicators, streamlined corner minimap, simplified translucent touch controls, and moved secondary stats to PauseOverlay.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Chapter 1 Stage 1 Icon-First Minimal HUD",
                    description = "Redesigned Chapter 1 Stage 1 HUD to a minimal icon-first layout with compact vitals/clock/wave/objective indicators, streamlined corner minimap, simplified translucent touch controls, and moved secondary stats to PauseOverlay.",
                    affectedFeatures = listOf("Stage 1 HUD", "Pause Screen"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/Stage1GameHud.kt",
                        "app/src/main/java/com/example/ui/GameHud.kt",
                        "app/src/main/java/com/example/ui/Stage1TacticalMinimap.kt",
                        "app/src/main/java/com/example/ui/ControlsOverlay.kt",
                        "app/src/main/java/com/example/ui/PauseGameOverOverlays.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.20.1",
            versionCode = 42,
            releaseDate = "2026-12-25",
            publicSummary = "Polished the in-game pause button in Chapter 1 Stage 1 for cleaner alignment, contrast, and smoother menu opening.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Refined Stage 1 Pause Button",
                    description = "Stage 1 now features a compact pause button aligned neatly beside the radar minimap with subtle press feedback and a smooth transition into the pause menu."
                )
            ),
            summary = "Polished Chapter 1 Stage 1 pause button to a compact 36dp translucent squircle inside a 48dp touch target top-aligned beside the minimap with custom vertical pause bars, press spring animation, and smooth pause overlay transition.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Stage 1 Minimal Pause Button Polish",
                    description = "Polished Chapter 1 Stage 1 pause button to a compact 36dp translucent squircle inside a 48dp touch target top-aligned beside the minimap with custom vertical pause bars, press spring animation, and smooth pause overlay transition.",
                    affectedFeatures = listOf("Stage 1 HUD", "Pause Screen"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/Stage1GameHud.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.20.2",
            versionCode = 43,
            releaseDate = "2026-12-25",
            publicSummary = "Simplified the opening stage pause screen with an icon-first layout, collapsible mission details, and a separate settings view.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Cleaner Stage 1 Pause Menu",
                    description = "Refined the Chapter 1 Stage 1 pause screen with a prominent Resume action, compact icon controls, collapsible mission statistics, and an organized settings screen with back navigation."
                )
            ),
            summary = "Redesigned Chapter 1 Stage 1 Pause Menu to be clean, minimal, and icon-first with prominent Resume, uniform Restart/Stages/Menu/Settings icon actions, collapsible Mission Details drawer, and separate Settings view with Back navigation while keeping Stages 2-150 unchanged.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Stage 1 Minimal Pause Menu",
                    description = "Redesigned Chapter 1 Stage 1 Pause Menu to be clean, minimal, and icon-first with prominent Resume, uniform Restart/Stages/Menu/Settings icon actions, collapsible Mission Details drawer, and separate Settings view with Back navigation while keeping Stages 2-150 unchanged.",
                    affectedFeatures = listOf("Stage 1 Pause Menu", "Icon-First Settings View"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/Stage1PauseOverlay.kt",
                        "app/src/main/java/com/example/ui/PauseGameOverOverlays.kt",
                        "app/src/main/java/com/example/ui/SystemSettingsModal.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/res/values/strings.xml",
                        "app/src/test/java/com/example/Stage1PauseMenuVerificationTest.kt",
                        "app/src/test/java/com/example/Stage1HudRedesignVerificationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.21.0",
            versionCode = 44,
            releaseDate = "2026-12-25",
            publicSummary = "Every campaign mission now shares the upgraded top-down camera, crisp characters, clean HUD, tactical minimap, streamlined pause menu, and off-screen enemy entries.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Unified Visuals, HUD & Combat Polish Across Every Stage",
                    description = "All 150 stages and future missions now inherit the upgraded visuals, restrained combat feedback, off-screen enemy arrival system, minimal icon-first HUD, and clean pause menu automatically while preserving each chapter's unique biome and keeping Stage 1's desert outpost landmarks and recon beacons special to Stage 1."
                )
            ),
            summary = "Promoted Stage 1 camera zoom (1.15x), upgraded player/enemy/projectile renderers, restrained action feedback, off-screen enemy spawning + pending queue, minimal icon-first HUD/minimap/controls, redesigned pause menu, victory bursts/overlay, and cached biome-tinted atmosphere to shared defaults for all 150 existing stages and all future stages via StageVisualDefaults.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Global Stage Visual & UX Defaults Across All 150 Stages",
                    description = "Promoted Stage 1 camera zoom (1.15x), upgraded player/enemy/projectile renderers, restrained action feedback, off-screen enemy spawning + pending queue, minimal icon-first HUD/minimap/controls, redesigned pause menu, victory bursts/overlay, and cached biome-tinted atmosphere to shared defaults for all 150 existing stages and all future stages via StageVisualDefaults.",
                    affectedFeatures = listOf("global-defaults", "camera", "hud", "pause-menu", "enemy-spawning"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/StageVisualConfig.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/BattlefieldNativeRenderer.kt",
                        "app/src/main/java/com/example/ui/Stage1EnemyRenderer.kt",
                        "app/src/main/java/com/example/ui/EnemyRenderer.kt",
                        "app/src/main/java/com/example/ui/GameHud.kt",
                        "app/src/main/java/com/example/ui/PauseGameOverOverlays.kt",
                        "app/src/main/java/com/example/ui/ControlsOverlay.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/java/com/example/ui/Stage1DesertEnvironmentRenderer.kt",
                        "app/src/test/java/com/example/GlobalSharedDefaultsVerificationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.22.0",
            versionCode = 45,
            releaseDate = "2026-12-25",
            publicSummary = "Every enemy type across all 10 chapters now matches the upgraded hero's visual detail.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Upgraded Enemy Artwork",
                    description = "Redesigned every enemy soldier, specialist, drone, and tank boss with richer overhead silhouettes, detailed gear and armor textures, smoother turning and arm posture, and subtle biome-matched weathering across all 150 stages."
                )
            ),
            summary = "Redesigned all 13 enemy types (9 infantry/specialists, quad-rotor drone, and 3 tank bosses) with 4x supersampled ripstop fabric weave and brushed ballistic metal textures, layered collars/pauldrons, outward IK elbow posture, smooth turning lag, biome-harmonized weathering tints across chapters 1-10, and safe bitmap recycling.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Upgrade all enemy character artwork across all stages",
                    description = "Redesigned all 13 enemy types (9 infantry/specialists, quad-rotor drone, and 3 tank bosses) with 4x supersampled ripstop fabric weave and brushed ballistic metal textures, layered collars/pauldrons, outward IK elbow posture, smooth turning lag, biome-harmonized weathering tints across chapters 1-10, and safe bitmap recycling.",
                    affectedFeatures = listOf("visuals", "enemies", "animation"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/Stage1EnemySpriteCache.kt",
                        "app/src/main/java/com/example/ui/Stage1DesertTankSpriteCache.kt",
                        "app/src/main/java/com/example/ui/Stage1EnemyRenderer.kt",
                        "app/src/test/java/com/example/AllEnemiesVisualUpgradeVerificationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "All 13 EnemyKind models updated; zero per-frame allocations; collision radii, stats, spawns, player artwork, HUD, and Pause menu preserved."
                )
            )
        ),
        VersionRecord(
            versionName = "1.23.0",
            versionCode = 46,
            releaseDate = "2026-12-25",
            publicSummary = "Encounter 10 new specialized energy enemies introduced gradually as you advance through the campaign.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "10 New Sci-Fi Enemies",
                    description = "Adds Pulse, Orb, Spark, Glyph, Mist, Bounce, Arc, Split, Wisp, and Nova enemies—each with unique overhead armor, glowing gear, and clearly telegraphed energy attacks. Stage 1 stays unchanged, with new varieties rolling out smoothly across Chapters 1 through 6."
                )
            ),
            summary = "Added 10 visually distinct fictional sci-fi enemy archetypes (Pulse, Orb, Spark, Glyph, Mist, Bounce, Arc, Split, Wisp, Nova) with telegraphed attack patterns, 4x supersampled overhead sprites, zero-allocation effect rendering, bounded pools, and gradual campaign unlocks starting after Stage 2.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "10 Distinct Sci-Fi Enemy Archetypes",
                    description = "Added 10 visually distinct fictional sci-fi enemy archetypes (Pulse, Orb, Spark, Glyph, Mist, Bounce, Arc, Split, Wisp, Nova) with telegraphed attack patterns, 4x supersampled overhead sprites, zero-allocation effect rendering, bounded pools, and gradual campaign unlocks starting after Stage 2.",
                    affectedFeatures = listOf("enemies", "gameplay", "visuals"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/GameModels.kt",
                        "app/src/main/java/com/example/game/DifficultyProgression.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/ProgressionSystem.kt",
                        "app/src/main/java/com/example/game/ArmoryData.kt",
                        "app/src/main/java/com/example/ui/SciFiEnemySpriteCache.kt",
                        "app/src/main/java/com/example/ui/SciFiEffectRenderer.kt",
                        "app/src/main/java/com/example/ui/Stage1EnemyRenderer.kt",
                        "app/src/main/java/com/example/ui/Stage1ProjectileRenderer.kt",
                        "app/src/main/java/com/example/ui/EnemyRenderer.kt",
                        "app/src/main/java/com/example/ui/BattlefieldCanvas.kt",
                        "app/src/main/java/com/example/ui/BattlefieldNativeRenderer.kt",
                        "app/src/test/java/com/example/SciFiArchetypesVerificationTest.kt",
                        "app/src/test/java/com/example/AllEnemiesVisualUpgradeVerificationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.23.1",
            versionCode = 47,
            releaseDate = "2026-12-25",
            publicSummary = "All 10 sci-fi enemies now have completely unique visual models and animations.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Redesigned Sci-Fi Enemies",
                    description = "Encounter all 10 redesigned sci-fi enemy types—Pulse, Orb, Spark, Glyph, Mist, Bounce, Arc, Split, Wisp, and Nova—during the first wave of Chapter 1 Stage 1."
                )
            ),
            summary = "Replaced shared humanoid templates for the 10 sci-fi enemy archetypes with bespoke 4x supersampled overhead silhouettes, dedicated SciFiEnemyRenderer animations, and added all 10 (1 each alongside Tank + Mortar = 12/12) to Stage 1 Wave 1 off-screen spawning while keeping Stages 2-150 unchanged.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Redesign 10 distinct sci-fi enemy models & Stage 1 Wave 1 lineup",
                    description = "Replaced shared humanoid templates for the 10 sci-fi enemy archetypes with bespoke 4x supersampled overhead silhouettes, dedicated SciFiEnemyRenderer animations, and added all 10 (1 each alongside Tank + Mortar = 12/12) to Stage 1 Wave 1 off-screen spawning while keeping Stages 2-150 unchanged.",
                    affectedFeatures = listOf("Enemy Visuals", "Stage 1 Wave 1"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/SciFiEnemySpriteCache.kt",
                        "app/src/main/java/com/example/ui/SciFiEnemyRenderer.kt",
                        "app/src/main/java/com/example/ui/Stage1EnemyRenderer.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/test/java/com/example/SciFiArchetypesVerificationTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.23.2",
            versionCode = 48,
            releaseDate = "2026-12-25",
            publicSummary = "Explore in-depth lore and stats for all 10 enemy archetypes in the new Tactical Codex, accompanied by unique combat sound effects.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Tactical Codex & Enemy Audio Cues",
                    description = "Access the Tactical Codex from the pause menu to review detailed background lore, threat levels, armor types, and attack patterns for Pulse, Orb, Spark, Glyph, Mist, Bounce, Arc, Split, Wisp, and Nova. Enjoy distinct combat audio cues for every attack."
                )
            ),
            summary = "Added in-game tactical enemy codex screen accessible from the pause menu with background lore and stats for Pulse, Orb, Spark, Glyph, Mist, Bounce, Arc, Split, Wisp, and Nova, along with synthesized tactical audio sound effects and impact cues for each archetype attack pattern.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Add Tactical Codex screen and distinct audio cues for all 10 sci-fi enemy archetypes",
                    description = "Added in-game tactical enemy codex screen accessible from the pause menu with background lore and stats for Pulse, Orb, Spark, Glyph, Mist, Bounce, Arc, Split, Wisp, and Nova, along with synthesized tactical audio sound effects and impact cues for each archetype attack pattern.",
                    affectedFeatures = listOf("Tactical Codex", "Enemy Audio Cues"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/TacticalCodexScreen.kt",
                        "app/src/main/java/com/example/ui/Stage1PauseOverlay.kt",
                        "app/src/main/java/com/example/game/SoundEffects.kt",
                        "app/src/main/java/com/example/game/GameModels.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "1.24.0",
            versionCode = 49,
            releaseDate = "2026-12-25",
            publicSummary = "Upgraded the environments of all 150 campaign stages across all 10 chapters to match Chapter 1 Stage 1 visual quality with photorealistic ground textures, organic terrain blending, living foliage and atmosphere, and contextual roof canopies.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "All 150 Campaign Environments Upgraded to Stage 1 Visual Quality",
                    description = "Brought Chapter 1 Stage 1 environment quality to the entire 150-stage campaign across all 10 environment themes: Desert Military, Alien Jungle, Industrial Complex, Arctic Research, Ruined City, Secret Laboratory, Desert Frontier, Mountain Fortress, Alien Dominion, and Alien Mothership. Features anti-repetition ground passes, weathered tactical pads and floor zones, wind-swaying foliage and terrain clutter, living atmospheric particles like snowfall, spores, dust, and embers, smooth contextual roof transparency, and feathered cloud shadows while preserving every map's original layout, topology, obstacles, collisions, and gameplay."
                )
            ),
            summary = "Campaign-wide environment upgrade across all 10 biomes and 150 stages (v1.24.0, versionCode 49).",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Campaign-wide environment upgrade across all 10 biomes and 150 stages",
                    description = "Campaign-wide environment upgrade across all 10 biomes and 150 stages (v1.24.0, versionCode 49).",
                    affectedFeatures = listOf("Environments", "Campaign"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/UniversalBiomeEnvironmentRenderer.kt",
                        "app/src/main/java/com/example/ui/StageEnvironmentRenderer.kt",
                        "app/src/main/java/com/example/ui/BattlefieldNativeRenderer.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Created UniversalBiomeEnvironmentRenderer implementing StageEnvironmentRenderer for all non-Stage-1 stages; updated StageVisualPipelineRegistry; exposed internal helper renderers in BattlefieldNativeRenderer; preserved all map layouts and collision boundaries."
                )
            )
        ),
        VersionRecord(
            versionName = "1.25.0",
            versionCode = 50,
            releaseDate = "2026-12-27",
            publicSummary = "The game is now titled RHD 2D with a refreshed wordmark and 2D edition badge.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Rebranded to RHD 2D",
                    description = "Updated the title and launcher label to RHD 2D with a polished 2D edition badge on the main menu, loading screen, sign-in screen, pause menu, and release notes. Your account, saves, progress, and items remain completely unchanged. RHD 3D is noted as a separate future project."
                )
            ),
            summary = "Rebranded the game from RHD to RHD 2D across launcher label, main menu, loading screen, sign-in screen, pause headers, version history modal, documentation, and store listing template while preserving applicationId, saves, accounts, and historical records.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Rename game to RHD 2D with tactical wordmark and edition roadmap",
                    description = "Rebranded the game from RHD to RHD 2D across launcher label, main menu, loading screen, sign-in screen, pause headers, version history modal, documentation, and store listing template while preserving applicationId, saves, accounts, and historical records.",
                    affectedFeatures = listOf("Branding & UI", "Edition Roadmap"),
                    changedFiles = listOf(
                        "metadata.json",
                        "settings.gradle.kts",
                        "app/src/main/res/values/strings.xml",
                        "app/src/main/java/com/example/ui/BrandLogo.kt",
                        "app/src/main/java/com/example/ui/TitleOverlay.kt",
                        "app/src/main/java/com/example/ui/LoadingOverlay.kt",
                        "app/src/main/java/com/example/ui/AuthOverlay.kt",
                        "app/src/main/java/com/example/ui/VersionHistorySection.kt",
                        "app/src/main/java/com/example/ui/Stage1PauseOverlay.kt",
                        "app/src/main/java/com/example/ui/PauseGameOverOverlays.kt",
                        "VERSIONING.md",
                        "README.md",
                        "docs/STORE_LISTING_TEMPLATE.md",
                        "scripts/update_version.py",
                        "app/src/test/java/com/example/Rhd2DBrandingTest.kt",
                        "version.properties",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD 2D pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Renamed player-facing app title to RHD 2D; kept applicationId com.aistudio.rhdwar.kqxmvp, PlayerIdGenerator format, Firestore rules, and all historical version entries unchanged."
                )
            )
        ),
        VersionRecord(
            versionName = "2.0.0",
            versionCode = 51,
            releaseDate = "2026-12-27",
            publicSummary = "Simplified the campaign into a clean Chapter 1, Stage 1 sandbox arena for focused playtesting and future updates.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.CONTENT_CHANGES,
                    title = "Single-Stage Sandbox Foundation",
                    description = "The active campaign now features one open, obstacle-free training sandbox with no auto-spawned enemies or auto-completion. Existing player gear, currencies, settings, and saves remain intact, and the campaign system is ready to grow one stage at a time."
                )
            ),
            summary = "Replaced the 10-chapter, 150-stage campaign with an expandable single-stage Chapter 1 Stage 1 neutral sandbox arena while preserving core 2D systems, equipment, audio, settings, RHD 2D branding, and backward-compatible legacy saves.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.TECHNICAL_CHANGES,
                    title = "Reset campaign to single-stage sandbox foundation",
                    description = "Replaced the 10-chapter, 150-stage campaign with an expandable single-stage Chapter 1 Stage 1 neutral sandbox arena while preserving core 2D systems, equipment, audio, settings, RHD 2D branding, and backward-compatible legacy saves.",
                    affectedFeatures = listOf("campaign", "sandbox"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD 2D pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Git repository was unavailable in workspace; historical version entries preserved. Removed CampaignStoryCatalog.kt and 20 obsolete campaign/desert tests; added SingleStageSandboxTest.kt."
                )
            )
        ),
        VersionRecord(
            versionName = "2.1.0",
            versionCode = 52,
            releaseDate = "2026-12-27",
            publicSummary = "Explore a 9x larger Sandbox Lab spanning five distinct regions and optional discoverable landmarks.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Expanded Exploration World",
                    description = "The Sandbox Lab now spans a spacious open world featuring Survey Plaza, Helios Array, Sunstone Ruins, Mossglen Passage, and the hidden Sunken Sanctum, complete with connecting trails, an updated minimap, and lightweight discovery notifications."
                )
            ),
            summary = "Expanded Chapter 1 Stage 1 Sandbox Lab 9x from 2800x1800 to 8400x5400 across 42 chunk-culled pure 2D regions with five visually distinct areas, four quadrant micro-landmarks, leading paths, session-only discovery POIs and fading HUD toast, adapted 140x90 dp minimap, and graphics preset scaling.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Expand Sandbox Lab into 8400x5400 exploration world",
                    description = "Expanded Chapter 1 Stage 1 Sandbox Lab 9x from 2800x1800 to 8400x5400 across 42 chunk-culled pure 2D regions with five visually distinct areas, four quadrant micro-landmarks, leading paths, session-only discovery POIs and fading HUD toast, adapted 140x90 dp minimap, and graphics preset scaling.",
                    affectedFeatures = listOf("sandbox", "exploration", "minimap"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD 2D pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Default 8400x5400 configurable via SandboxWorldConfig. 692 deterministic decor items across 42 owner chunks (0 empty chunks); 4/42 chunks visible at 1280x720. Zero full-world bitmaps. Session-only discovery leaves saves unchanged."
                )
            )
        ),
        VersionRecord(
            versionName = "2.1.1",
            versionCode = 53,
            releaseDate = "2026-12-27",
            publicSummary = "Moved the top-down camera 20% closer so your operator details read more clearly on phone screens.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Closer Camera Framing",
                    description = "Adjusted the default camera zoom from 1.15x to 1.38x while keeping movement speed, collision size, controls, minimap, and the full Sandbox Lab world unchanged."
                )
            ),
            summary = "Increased shared default 2D top-down camera zoom multiplier from 1.15x to 1.38x (exact 1.20x linear scale increase) while preserving player collision radius, movement speed, HUD/minimap/touch control sizes, and the 8400x5400 Sandbox Lab world.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Increase default camera zoom by 20% to 1.38x",
                    description = "Increased shared default 2D top-down camera zoom multiplier from 1.15x to 1.38x (exact 1.20x linear scale increase) while preserving player collision radius, movement speed, HUD/minimap/touch control sizes, and the 8400x5400 Sandbox Lab world.",
                    affectedFeatures = listOf("camera"),
                    changedFiles = listOf(
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD 2D pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Updated GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM and StageVisualConfig.DEFAULT_CAMERA_ZOOM from 1.15f to 1.38f; zoom remains applied once in applyEffectiveWorldScale and configurable per stage. Verified with native Robolectric before/after PNG renders and 9-point touch transform round-trips."
                )
            )
        ),
        VersionRecord(
            versionName = "2.2.0",
            versionCode = 54,
            releaseDate = "2026-12-27",
            publicSummary = "Track your surroundings closely and tap the minimap to explore the full 8400×5400 map.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Local Minimap & Full World Map",
                    description = "The corner minimap now follows your character closely and clamps smoothly near world edges. Tap it anytime to open the full world map showing all five landmarks, your camera view, and discovery progress—complete with zoom, pan, and recenter controls."
                )
            ),
            summary = "Upgraded the corner minimap to smoothly track the local area around the player (~2x gameplay viewport) with boundary clamping, and added an expandable full-world map overlay with pinch-zoom, pan, recenter, and gameplay pause/isolation.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Local Tracking Minimap & Expandable World Map",
                    description = "Upgraded the corner minimap to smoothly track the local area around the player (~2x gameplay viewport) with boundary clamping, and added an expandable full-world map overlay with pinch-zoom, pan, recenter, and gameplay pause/isolation.",
                    affectedFeatures = listOf("Local Minimap", "Full World Map", "Exploration UX"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/MinimapViewportMath.kt",
                        "app/src/main/java/com/example/ui/Stage1TacticalMinimap.kt",
                        "app/src/main/java/com/example/ui/FullWorldMapOverlay.kt",
                        "app/src/main/java/com/example/game/SandboxWorld.kt",
                        "app/src/main/java/com/example/game/GameModels.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/main/java/com/example/ui/GameHud.kt",
                        "app/src/main/java/com/example/ui/Stage1GameHud.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/res/values/strings.xml",
                        "app/src/test/java/com/example/LocalAndFullMapTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD 2D pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Added MinimapViewportMath for shared local window (~2.0x configurable viewport span, clamped to world edges) and aspect-locked full map fitting/recenter/pan clamping. Cached static normalized zone, path, and micro-landmark lists on SandboxWorldData to prevent per-frame allocations. Added isFullMapOpen gating to pause simulation and isolate gameplay controls without showing PauseOverlay. Preserved 1.38x camera zoom and 8400x5400 Sandbox Lab."
                )
            )
        ),
        VersionRecord(
            versionName = "2.3.0",
            versionCode = 55,
            releaseDate = "2026-12-27",
            publicSummary = "Redesigned the main operator with a cleaner, sharper top-down silhouette and improved readability on bright and dark terrain.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.NEW_FEATURES,
                    title = "Player Character Redesign",
                    description = "Separated head, shoulders, collar, vest, arms, compact backpack, and striding boots with natural proportions, soft contact shadows, and smooth movement animations."
                )
            ),
            summary = "Redesigned the RHD 2D main playable character with clearer top-down silhouette separation, peaked patrol cap headwear, charcoal/olive/warm-brown/amber palette, compact beveled rucksack, soft contact shadows, and clean striding leg animations.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.NEW_FEATURES,
                    title = "Main Player Character Visual Redesign",
                    description = "Redesigned the RHD 2D main playable character with clearer top-down silhouette separation, peaked patrol cap headwear, charcoal/olive/warm-brown/amber palette, compact beveled rucksack, soft contact shadows, and clean striding leg animations.",
                    affectedFeatures = listOf("Player Visuals", "Animation"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/Stage1OperatorSpriteCache.kt",
                        "app/src/main/java/com/example/ui/Stage1OperatorRenderer.kt",
                        "app/src/test/java/com/example/PlayerRedesignVisualTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD 2D pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Re-authored 4x supersampled Stage1OperatorSpriteCache layers and synchronized Stage1OperatorRenderer IK arm reach, 0.90x head scale, flared striding gait, and soft contours; verified across 8 directions, idle/walk/run poses, 1.38x gameplay zoom, and old-vs-new Robolectric PNG renders."
                )
            )
        ),
        VersionRecord(
            versionName = "2.3.1",
            versionCode = 56,
            releaseDate = "2026-12-27",
            publicSummary = "Refined the main character silhouette with natural shoulders, sculpted tactical gloves, and cleaner weapon artwork.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Character Artwork & Animation Polish",
                    description = "Improved upper body proportions, smoothed sleeve transitions across movement and reload animations, replaced round hand shapes with sculpted gloves, and refined held weapon silhouettes while keeping gameplay feel unchanged."
                )
            ),
            summary = "Replaced geometric circle hands, cut shoulder caps, and blocky weapon bars with sculpted top-down gloves, continuous rounded IK sleeves, integrated torso shoulders, asymmetrical boots, and cohesive multi-part weapon silhouettes.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Refine player operator anatomy and weapon silhouettes",
                    description = "Replaced geometric circle hands, cut shoulder caps, and blocky weapon bars with sculpted top-down gloves, continuous rounded IK sleeves, integrated torso shoulders, asymmetrical boots, and cohesive multi-part weapon silhouettes.",
                    affectedFeatures = listOf("player-character", "rendering"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/Stage1OperatorSpriteCache.kt",
                        "app/src/main/java/com/example/ui/Stage1OperatorRenderer.kt",
                        "app/src/test/java/com/example/PlayerRedesignVisualTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD 2D pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "2.3.2",
            versionCode = 57,
            releaseDate = "2026-12-27",
            publicSummary = "Upgraded the character's held weapons with cohesive 2D silhouettes, crisp shading, and natural hand alignment.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Polished Held-Item Artwork",
                    description = "Refined every weapon's top-down silhouette with olive and amber highlights that stand out cleanly from the character's clothing at mobile gameplay zoom while preserving all mechanics, animations, collisions, and camera settings."
                )
            ),
            summary = "Replaced flat held-item strokes with pre-baked 4x supersampled cohesive 2D weapon silhouettes across all 15 weapon types matching the operator charcoal, olive, warm-brown, and amber palette with drop shadows, brushed metal highlights, and natural hand-grip alignment.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Polish held-item 2D artwork and hand grip alignment",
                    description = "Replaced flat held-item strokes with pre-baked 4x supersampled cohesive 2D weapon silhouettes across all 15 weapon types matching the operator charcoal, olive, warm-brown, and amber palette with drop shadows, brushed metal highlights, and natural hand-grip alignment.",
                    affectedFeatures = listOf("held-items", "rendering"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/Stage1WeaponSpriteCache.kt",
                        "app/src/main/java/com/example/ui/Stage1OperatorSpriteCache.kt",
                        "app/src/main/java/com/example/ui/Stage1OperatorRenderer.kt",
                        "app/src/test/java/com/example/PlayerRedesignVisualTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD 2D pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "2.3.3",
            versionCode = 58,
            releaseDate = "2026-12-27",
            publicSummary = "Unified equipment catalog thumbnails and in-game held-item artwork with free cosmetic previewing inside Sandbox Lab.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Sandbox Cosmetic Preview & Visual Consistency",
                    description = "All 15 equipment entries now share matching top-down artwork between the catalog and the operator's hands, with a Sandbox preview panel for side-by-side comparison without changing combat stats or progression."
                )
            ),
            summary = "Unified all 15 equipment catalog thumbnails and top-down held-item sprites under shared persistent assets with stable cosmeticAssetId identifiers, added free Sandbox-only cosmetic switching without affecting credits, progression, combat stats, camera zoom, or collision size, and built a side-by-side comparison preview overlay.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Sandbox Cosmetic Asset Consistency & Preview Panel",
                    description = "Unified all 15 equipment catalog thumbnails and top-down held-item sprites under shared persistent assets with stable cosmeticAssetId identifiers, added free Sandbox-only cosmetic switching without affecting credits, progression, combat stats, camera zoom, or collision size, and built a side-by-side comparison preview overlay.",
                    affectedFeatures = listOf("Shared Cosmetic Visual Assets", "Free Sandbox Cosmetic Preview", "Side-by-Side Comparison Overlay"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/game/GameModels.kt",
                        "app/src/main/java/com/example/game/GameEngine.kt",
                        "app/src/main/java/com/example/game/GameViewModel.kt",
                        "app/src/main/java/com/example/ui/Stage1WeaponSpriteCache.kt",
                        "app/src/main/java/com/example/ui/Stage1OperatorSpriteCache.kt",
                        "app/src/main/java/com/example/ui/ArmoryArtwork.kt",
                        "app/src/main/java/com/example/ui/Stage1OperatorRenderer.kt",
                        "app/src/main/java/com/example/ui/SandboxCosmeticPreviewOverlay.kt",
                        "app/src/main/java/com/example/ui/Stage1GameHud.kt",
                        "app/src/main/java/com/example/ui/GameHud.kt",
                        "app/src/main/java/com/example/MainActivity.kt",
                        "app/src/main/res/values/strings.xml",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD 2D pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        ),
        VersionRecord(
            versionName = "2.3.4",
            versionCode = 59,
            releaseDate = "2026-12-27",
            publicSummary = "All 15 weapon preview cards in Sandbox Lab now immediately select and display upon tap.",
            publicPreservedSummary = "Preserved all 150 campaign stages, artwork, combat, controls, progression, inventory, saves, music, sound effects, and read-only Version History.",
            publicChanges = listOf(
                PlayerFacingChangeItem(
                    category = PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS,
                    title = "Sandbox Cosmetic Selection UI Fix",
                    description = "Fixed preview card interaction in the Sandbox cosmetic overlay so tapping any equipment entry immediately switches the operator's held appearance without unlocking locks."
                )
            ),
            summary = "Fixed Sandbox cosmetic preview selection UI click handler in SandboxCosmeticPreviewOverlay.kt so tapping any of the 15 equipment cards immediately selects and previews the item without toggling back to equipped weapon. Added comprehensive UI test tapping all 15 cards individually with screenshot capture.",
            preservedSystemsSummary = "Preserved Stages 2..150, campaign progression, combat, collisions, inventory, saves, music, SFX mixer, Firebase/Auth, Local Development Sandbox, and read-only Version History.",
            changes = listOf(
                VersionChangeEntry(
                    category = ChangeCategory.IMPROVEMENTS,
                    title = "Sandbox Cosmetic Preview UI Selection Fix",
                    description = "Fixed Sandbox cosmetic preview selection UI click handler in SandboxCosmeticPreviewOverlay.kt so tapping any of the 15 equipment cards immediately selects and previews the item without toggling back to equipped weapon. Added comprehensive UI test tapping all 15 cards individually with screenshot capture.",
                    affectedFeatures = listOf("Sandbox Cosmetic Preview Selection UI", "15-Card Interactive Tap Verification"),
                    changedFiles = listOf(
                        "app/src/main/java/com/example/ui/SandboxCosmeticPreviewOverlay.kt",
                        "app/src/test/java/com/example/CosmeticAssetConsistencyTest.kt",
                        "version.properties",
                        "VERSIONING.md",
                        "app/src/main/java/com/example/game/VersionHistoryModels.kt"
                    ),
                    dependencies = listOf("Uses existing RHD 2D pure 2D engine and single-source version.properties pipeline."),
                    technicalNotes = "Automated version update via scripts/update_version.py."
                )
            )
        )
    ).sortedBy { it.versionCode }

    fun recordsNewestFirst(history: List<VersionRecord> = records): List<VersionRecord> =
        history.sortedByDescending { it.versionCode }

    fun latestRecord(history: List<VersionRecord> = records): VersionRecord =
        history.maxBy { it.versionCode }
}
