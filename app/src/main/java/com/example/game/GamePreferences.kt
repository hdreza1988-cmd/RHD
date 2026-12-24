package com.example.game

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.rhdDataStore by preferencesDataStore(name = "rhd_client_ui_prefs")

/**
 * Stores strictly non-authoritative client UI/control preferences (HUD control mode,
 * last chapter tab, difficulty selection) plus device-local graphics presets, music selection,
 * and slider-only audio mixer levels. All critical economy, rewards, weapons, armor, boosts,
 * and stage progression are stored exclusively in authenticated Cloud Firestore.
 */
data class ClientUiSettings(
    val soundEnabled: Boolean = true,
    val difficulty: Difficulty = Difficulty.VETERAN,
    val lastSelectedChapter: Int = 0,
    val movementMode: MovementControlMode = MovementControlMode.FIXED_JOYSTICK,
    val shootingMode: ShootingControlMode = ShootingControlMode.AUTO
)

class GamePreferences(private val context: Context) {
    private val keySoundEnabled = booleanPreferencesKey("sound_enabled")
    private val keyDifficulty = stringPreferencesKey("difficulty")
    private val keyLastChapter = intPreferencesKey("last_selected_chapter")
    private val keyMovementMode = stringPreferencesKey("movement_control_mode")
    private val keyShootingMode = stringPreferencesKey("shooting_control_mode")

    // Device-local graphics preset & slider-only audio mixer preferences
    private val keyGraphicsPreset = stringPreferencesKey("graphics_preset")
    private val keyAdaptivePerformanceEnabled = booleanPreferencesKey("adaptive_performance_enabled")
    private val keyMasterVolume = floatPreferencesKey("audio_master_volume")
    private val keyMusicEnabled = booleanPreferencesKey("audio_music_enabled")
    private val keyMusicVolume = floatPreferencesKey("audio_music_volume")
    private val keyAudioSliderOnlyMigrated = booleanPreferencesKey("audio_slider_only_migrated_v1")

    // Music selection preferences
    private val keyMusicPlaybackMode = stringPreferencesKey("music_playback_mode")
    private val keySelectedMusicTrackId = stringPreferencesKey("music_selected_track_id")
    private val keyLastLaunchRandomTrackId = stringPreferencesKey("music_last_launch_random_track_id")

    // Account-scoped Inventory Vault filter & sort preferences
    private val keyInvCategory = stringPreferencesKey("inv_filter_category")
    private val keyInvSlot = stringPreferencesKey("inv_filter_slot")
    private val keyInvRarity = stringPreferencesKey("inv_filter_rarity")
    private val keyInvSet = stringPreferencesKey("inv_filter_set")
    private val keyInvProperty = stringPreferencesKey("inv_filter_property")
    private val keyInvSort = stringPreferencesKey("inv_filter_sort")
    private val keyStage1DiscoveredSectors = stringSetPreferencesKey("stage1_discovered_sectors")

    private fun keySfxEnabled(event: GameSoundEvent) =
        booleanPreferencesKey("audio_sfx_enabled_${event.name.lowercase()}")

    private fun keySfxVolume(event: GameSoundEvent) =
        floatPreferencesKey("audio_sfx_volume_${event.name.lowercase()}")

    val settings: Flow<ClientUiSettings> = context.rhdDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val diffName = prefs[keyDifficulty] ?: Difficulty.VETERAN.name
            val diff = runCatching { Difficulty.valueOf(diffName) }.getOrDefault(Difficulty.VETERAN)
            val moveName = prefs[keyMovementMode] ?: MovementControlMode.FIXED_JOYSTICK.name
            val moveMode = runCatching { MovementControlMode.valueOf(moveName) }
                .getOrDefault(MovementControlMode.FIXED_JOYSTICK)
            val shootName = prefs[keyShootingMode] ?: ShootingControlMode.AUTO.name
            val shootMode = runCatching { ShootingControlMode.valueOf(shootName) }
                .getOrDefault(ShootingControlMode.AUTO)
            val audio = readAudioSettings(prefs)
            ClientUiSettings(
                soundEnabled = audio.masterVolume > AudioSettings.SILENCE_EPSILON,
                difficulty = diff,
                lastSelectedChapter = (prefs[keyLastChapter] ?: 0).coerceIn(0, CampaignData.CHAPTER_COUNT - 1),
                movementMode = moveMode,
                shootingMode = shootMode
            )
        }

    val deviceSettings: Flow<DeviceSettings> = context.rhdDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val presetName = prefs[keyGraphicsPreset] ?: GraphicsPreset.HIGH.name
            val preset = runCatching { GraphicsPreset.valueOf(presetName) }
                .getOrDefault(GraphicsPreset.HIGH)
            val audio = readAudioSettings(prefs)
            val music = readMusicSettings(prefs)
            DeviceSettings(
                graphicsPreset = preset,
                audio = audio,
                music = music,
                adaptivePerformanceEnabled = prefs[keyAdaptivePerformanceEnabled] ?: true
            )
        }

    val inventoryFilterPrefs: Flow<InventoryFilterPreferences> = context.rhdDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            InventoryFilterPreferences(
                selectedCategory = InventoryCategory.fromStorageName(prefs[keyInvCategory])
                    ?: InventoryCategory.EQUIPMENT,
                slotFilter = GearSlot.fromStorageName(prefs[keyInvSlot]),
                rarityFilter = GearRarity.fromStorageName(prefs[keyInvRarity]),
                setFilter = prefs[keyInvSet]?.let { raw ->
                    GearSetId.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                },
                propertyFilter = prefs[keyInvProperty]?.let { raw ->
                    InventoryPropertyFilter.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                } ?: InventoryPropertyFilter.ALL,
                sortMode = prefs[keyInvSort]?.let { raw ->
                    InventorySortMode.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                } ?: InventorySortMode.RARITY
            )
        }

    val stage1DiscoveredSectors: Flow<Set<String>> = context.rhdDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs[keyStage1DiscoveredSectors] ?: emptySet() }

    private fun readAudioSettings(prefs: Preferences): AudioSettings {
        val rawMaster = (prefs[keyMasterVolume] ?: 1.0f).coerceIn(0f, 1f)
        val rawMusic = (prefs[keyMusicVolume] ?: 0.88f).coerceIn(0f, 1f)
        val rawChannels = GameSoundEvent.entries.associateWith { event ->
            (prefs[keySfxVolume(event)] ?: 1.0f).coerceIn(0f, 1f)
        }
        val alreadyMigrated = prefs[keyAudioSliderOnlyMigrated] == true
        if (alreadyMigrated) {
            return AudioSettings(
                masterVolume = rawMaster,
                musicVolume = rawMusic,
                channelVolumes = rawChannels
            )
        }
        val legacyMasterEnabled = prefs[keySoundEnabled] ?: true
        val legacyMusicEnabled = prefs[keyMusicEnabled] ?: true
        val legacyChannelEnabled = GameSoundEvent.entries.associateWith { event ->
            prefs[keySfxEnabled(event)] ?: true
        }
        return AudioSettings.migrateLegacy(
            legacyMasterEnabled = legacyMasterEnabled,
            masterVolume = rawMaster,
            legacyMusicEnabled = legacyMusicEnabled,
            musicVolume = rawMusic,
            legacyChannelEnabled = legacyChannelEnabled,
            channelVolumes = rawChannels
        )
    }

    private fun readMusicSettings(prefs: Preferences): MusicSettings {
        val modeName = prefs[keyMusicPlaybackMode] ?: MusicPlaybackMode.RANDOM_ON_LAUNCH.name
        val mode = runCatching { MusicPlaybackMode.valueOf(modeName) }
            .getOrDefault(MusicPlaybackMode.RANDOM_ON_LAUNCH)
        val requestedSelected = MusicTrackId.fromStorageKey(prefs[keySelectedMusicTrackId])
        val coercedSelected = MusicCatalog.coerceBundledTrack(requestedSelected)?.id
            ?: MusicCatalog.defaultTrackId
        val lastRandom = MusicTrackId.fromStorageKey(prefs[keyLastLaunchRandomTrackId])
            ?.takeIf { id -> MusicCatalog.bundledTracks.any { it.id == id } }
        return MusicSettings(
            mode = mode,
            selectedTrackId = coercedSelected,
            lastLaunchRandomTrackId = lastRandom
        )
    }

    suspend fun migrateLegacyAudioIfNeeded() {
        context.rhdDataStore.edit { prefs ->
            if (prefs[keyAudioSliderOnlyMigrated] == true) return@edit
            val migrated = readAudioSettings(prefs)
            prefs[keyMasterVolume] = migrated.masterVolume
            prefs[keyMusicVolume] = migrated.musicVolume
            GameSoundEvent.entries.forEach { event ->
                prefs[keySfxVolume(event)] = migrated.channelVolume(event)
            }
            prefs[keySoundEnabled] = migrated.masterVolume > AudioSettings.SILENCE_EPSILON
            prefs[keyAudioSliderOnlyMigrated] = true
        }
    }

    suspend fun saveDifficulty(difficulty: Difficulty) {
        context.rhdDataStore.edit { prefs ->
            prefs[keyDifficulty] = difficulty.name
        }
    }

    suspend fun saveSelectedChapter(chapterIndex: Int) {
        context.rhdDataStore.edit { prefs ->
            prefs[keyLastChapter] = chapterIndex.coerceIn(0, CampaignData.CHAPTER_COUNT - 1)
        }
    }

    suspend fun saveMovementMode(mode: MovementControlMode) {
        context.rhdDataStore.edit { prefs ->
            prefs[keyMovementMode] = mode.name
        }
    }

    suspend fun saveShootingMode(mode: ShootingControlMode) {
        context.rhdDataStore.edit { prefs ->
            prefs[keyShootingMode] = mode.name
        }
    }

    suspend fun saveAllSettings(settings: ClientUiSettings) {
        context.rhdDataStore.edit { prefs ->
            prefs[keySoundEnabled] = settings.soundEnabled
            prefs[keyDifficulty] = settings.difficulty.name
            prefs[keyLastChapter] = settings.lastSelectedChapter.coerceIn(0, CampaignData.CHAPTER_COUNT - 1)
            prefs[keyMovementMode] = settings.movementMode.name
            prefs[keyShootingMode] = settings.shootingMode.name
        }
    }

    suspend fun saveGraphicsPreset(preset: GraphicsPreset) {
        context.rhdDataStore.edit { prefs ->
            prefs[keyGraphicsPreset] = preset.name
        }
    }

    suspend fun saveAdaptivePerformanceEnabled(enabled: Boolean) {
        context.rhdDataStore.edit { prefs ->
            prefs[keyAdaptivePerformanceEnabled] = enabled
        }
    }

    suspend fun saveAudioSettings(audio: AudioSettings) {
        context.rhdDataStore.edit { prefs ->
            val master = audio.masterVolume.coerceIn(0f, 1f)
            val music = audio.musicVolume.coerceIn(0f, 1f)
            prefs[keySoundEnabled] = master > AudioSettings.SILENCE_EPSILON
            prefs[keyMasterVolume] = master
            prefs[keyMusicVolume] = music
            GameSoundEvent.entries.forEach { event ->
                prefs[keySfxVolume(event)] = audio.channelVolume(event)
            }
            prefs[keyAudioSliderOnlyMigrated] = true
        }
    }

    suspend fun saveMusicSettings(music: MusicSettings) {
        context.rhdDataStore.edit { prefs ->
            prefs[keyMusicPlaybackMode] = music.mode.name
            prefs[keySelectedMusicTrackId] = music.selectedTrackId.storageKey
            if (music.lastLaunchRandomTrackId != null) {
                prefs[keyLastLaunchRandomTrackId] = music.lastLaunchRandomTrackId.storageKey
            } else {
                prefs.remove(keyLastLaunchRandomTrackId)
            }
        }
    }

    suspend fun clearMusicPreferencesForTesting() {
        context.rhdDataStore.edit { prefs ->
            prefs.remove(keyMusicPlaybackMode)
            prefs.remove(keySelectedMusicTrackId)
            prefs.remove(keyLastLaunchRandomTrackId)
        }
    }

    suspend fun saveInventoryFilterPrefs(filterPrefs: InventoryFilterPreferences) {
        context.rhdDataStore.edit { prefs ->
            prefs[keyInvCategory] = filterPrefs.selectedCategory.name
            if (filterPrefs.slotFilter != null) {
                prefs[keyInvSlot] = filterPrefs.slotFilter.name
            } else {
                prefs.remove(keyInvSlot)
            }
            if (filterPrefs.rarityFilter != null) {
                prefs[keyInvRarity] = filterPrefs.rarityFilter.name
            } else {
                prefs.remove(keyInvRarity)
            }
            if (filterPrefs.setFilter != null) {
                prefs[keyInvSet] = filterPrefs.setFilter.name
            } else {
                prefs.remove(keyInvSet)
            }
            prefs[keyInvProperty] = filterPrefs.propertyFilter.name
            prefs[keyInvSort] = filterPrefs.sortMode.name
        }
    }

    suspend fun saveStage1DiscoveredSectors(sectorIds: Set<String>) {
        context.rhdDataStore.edit { prefs ->
            prefs[keyStage1DiscoveredSectors] = sectorIds.toSet()
        }
    }

    /**
     * Clears account-specific UI preferences (difficulty, chapter selection, control modes,
     * and inventory filters) during sign-out / account switching while leaving device-local
     * graphics, audio, and music intact.
     */
    suspend fun clearAccountUiSettings() {
        context.rhdDataStore.edit { prefs ->
            prefs.remove(keyDifficulty)
            prefs.remove(keyLastChapter)
            prefs.remove(keyMovementMode)
            prefs.remove(keyShootingMode)
            prefs.remove(keyInvCategory)
            prefs.remove(keyInvSlot)
            prefs.remove(keyInvRarity)
            prefs.remove(keyInvSet)
            prefs.remove(keyInvProperty)
            prefs.remove(keyInvSort)
        }
    }

    companion object {
        const val LEGACY_GUEST_PREFS_NAME = "rhd_guest_session_prefs"

        /**
         * Permanently discards any lingering legacy Guest Mode SharedPreferences file
         * without reading, migrating, or transferring any of its contents.
         */
        fun purgeLegacyGuestData(context: Context) {
            runCatching {
                val prefs = context.getSharedPreferences(LEGACY_GUEST_PREFS_NAME, Context.MODE_PRIVATE)
                if (prefs.all.isNotEmpty()) {
                    prefs.edit().clear().commit()
                }
                context.deleteSharedPreferences(LEGACY_GUEST_PREFS_NAME)
            }
        }
    }
}
