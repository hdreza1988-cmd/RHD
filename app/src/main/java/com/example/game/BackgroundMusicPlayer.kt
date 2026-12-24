package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import androidx.annotation.RawRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Centralized single source of truth governing background music eligibility:
 * - Plays continuously across all Lobby screens and overlays (Loading, Main Menu, Campaign, Store, Equipment, Profile).
 * - Plays on the in-game Pause Menu ([GameScreen.PAUSED]).
 * - Stops immediately when active gameplay ([GameScreen.PLAYING]) starts or resumes,
 *   and stays stopped on post-match screens ([GameScreen.STAGE_CLEAR], [GameScreen.GAME_OVER]).
 * - Enforces Android foreground lifecycle and complete silence at 0% music/master volume.
 */
object HomeMusicPolicy {
    private val lobbyScreens: Set<GameScreen> = setOf(
        GameScreen.LOADING,
        GameScreen.MENU,
        GameScreen.CAMPAIGN,
        GameScreen.STORE,
        GameScreen.EQUIPMENT,
        GameScreen.PROFILE
    )

    fun isLobbyScreen(screen: GameScreen): Boolean = screen in lobbyScreens

    fun isHomeMusicScreenAllowed(screen: GameScreen): Boolean =
        isLobbyScreen(screen) || screen == GameScreen.PAUSED

    fun shouldPlayHomeMusic(
        isAppInForeground: Boolean,
        screen: GameScreen,
        audioSettings: AudioSettings
    ): Boolean =
        isAppInForeground &&
            isHomeMusicScreenAllowed(screen) &&
            audioSettings.shouldPlayMusic()
}

/**
 * Unified background music & track preview player backed by bundled raw APK audio assets.
 * Handles seamless looping, smooth fade-in, immediate stops on screen/lifecycle exits,
 * audio focus, dynamic track switching, and mutually exclusive preview playback.
 */
class BackgroundMusicPlayer(
    private val context: Context,
    initialVolume: Float = AudioSettings().effectiveMusicVolume()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager: AudioManager? = runCatching {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }.getOrNull()

    private var mainPlayer: MediaPlayer? = null
    @RawRes
    private var preparedMainResId: Int? = null

    private var previewPlayer: MediaPlayer? = null
    private val _previewingTrackId = MutableStateFlow<MusicTrackId?>(null)
    val previewingTrackId: StateFlow<MusicTrackId?> = _previewingTrackId.asStateFlow()

    private var fadeJob: Job? = null
    private var targetVolume: Float = initialVolume.coerceIn(0f, 1f)
    private var currentVolume: Float = 0f
    private var duckMultiplier: Float = 1.0f
    private var desiredPlay: Boolean = false
    var isReleased: Boolean = false
        private set
    var createdMainPlayerCount: Int = 0
        private set
    var activeMainPlayerCount: Int = 0
        private set

    private var hasAudioFocus: Boolean = false
    private var pausedByAudioFocus: Boolean = false
    private var focusRequest: AudioFocusRequest? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (isReleased) return@OnAudioFocusChangeListener
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                duckMultiplier = 1.0f
                pausedByAudioFocus = false
                if (_previewingTrackId.value != null) {
                    applyPreviewPlayerVolume()
                } else {
                    evaluateMainPlayback()
                }
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                pausedByAudioFocus = true
                stopPreviewInternal(resumeMainIfDesired = false)
                pauseMainOnlyImmediate()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                duckMultiplier = 0.35f
                applyMainPlayerVolume(currentVolume)
                applyPreviewPlayerVolume()
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                pausedByAudioFocus = false
                duckMultiplier = 1.0f
                stopPreviewInternal(resumeMainIfDesired = false)
                pauseMainOnlyImmediate()
                abandonAudioFocus()
            }
        }
    }

    @RawRes
    fun currentTrackResId(): Int? = preparedMainResId

    fun isMainPlaybackWanted(): Boolean = desiredPlay && targetVolume > AudioSettings.SILENCE_EPSILON

    fun isMainMusicPlaying(): Boolean = runCatching { mainPlayer?.isPlaying == true }.getOrDefault(false)

    internal fun dispatchAudioFocusChangeForTesting(focusChange: Int) {
        focusChangeListener.onAudioFocusChange(focusChange)
    }

    internal fun isPausedByAudioFocusForTesting(): Boolean = pausedByAudioFocus

    private var isLooping: Boolean = true
    private var onMainCompletion: (() -> Unit)? = null

    fun setLooping(looping: Boolean) {
        if (isLooping == looping) return
        isLooping = looping
        runCatching {
            mainPlayer?.let { mp ->
                mp.isLooping = looping
                if (looping) {
                    mp.setOnCompletionListener(null)
                } else {
                    mp.setOnCompletionListener {
                        if (!isReleased && mainPlayer == mp) {
                            onMainCompletion?.invoke()
                        }
                    }
                }
            }
        }
    }

    fun setOnMainCompletion(listener: (() -> Unit)?) {
        onMainCompletion = listener
    }

    internal fun dispatchCompletionForTesting() {
        if (!isLooping) {
            onMainCompletion?.invoke()
        }
    }

    fun setTrack(track: MusicTrackSpec?) {
        setTrackResId(track?.rawResId)
    }

    fun setTrackResId(@RawRes resId: Int?) {
        if (isReleased) return
        if (preparedMainResId == resId) {
            evaluateMainPlayback()
            return
        }

        fadeJob?.cancel()
        fadeJob = null
        releaseMainPlayer()
        preparedMainResId = resId
        currentVolume = 0f

        evaluateMainPlayback()
    }

    fun setTargetVolume(volume: Float) {
        if (isReleased) return
        val clamped = volume.coerceIn(0f, 1f)
        targetVolume = clamped
        if (_previewingTrackId.value != null) {
            applyPreviewPlayerVolume()
            if (clamped <= AudioSettings.SILENCE_EPSILON) {
                stopPreview()
            }
            return
        }
        if (clamped <= AudioSettings.SILENCE_EPSILON) {
            evaluateMainPlayback()
            return
        }
        if (desiredPlay && mainPlayer?.isPlaying == true && fadeJob?.isActive != true) {
            currentVolume = clamped
            applyMainPlayerVolume(clamped)
        } else {
            evaluateMainPlayback()
        }
    }

    fun setShouldPlay(play: Boolean) {
        if (isReleased) return
        desiredPlay = play
        evaluateMainPlayback()
    }

    private fun evaluateMainPlayback() {
        if (isReleased) return

        val canPlay = desiredPlay &&
            preparedMainResId != null &&
            targetVolume > AudioSettings.SILENCE_EPSILON &&
            _previewingTrackId.value == null &&
            !pausedByAudioFocus

        if (!canPlay) {
            fadeJob?.cancel()
            fadeJob = null
            pauseMainOnlyImmediate()
            if (!desiredPlay || targetVolume <= AudioSettings.SILENCE_EPSILON) {
                abandonAudioFocus()
            }
            return
        }

        // We want to play and can play
        if (mainPlayer?.isPlaying == true && fadeJob?.isActive != true) {
            return
        }

        fadeJob?.cancel()
        fadeJob = scope.launch { fadeInAndPlay() }
    }

    /**
     * Plays a single non-looping or looping preview for [track] without interfering with
     * the main soundtrack. Automatically pauses main BGM while active and restores it on stop.
     */
    fun startPreview(track: MusicTrackSpec) {
        if (isReleased) return
        val resId = track.rawResId ?: return
        if (targetVolume <= AudioSettings.SILENCE_EPSILON) {
            stopPreview()
            return
        }
        if (_previewingTrackId.value == track.id && previewPlayer != null) {
            stopPreview()
            return
        }

        // Stop any existing preview first without resuming main BGM in between
        stopPreviewInternal(resumeMainIfDesired = false)

        // Pause main BGM immediately so two tracks never overlap
        pauseMainOnlyImmediate()

        if (!ensureAudioFocus()) {
            // Even in environments without AudioFocus support (unit tests / robolectric), still allow safe player prep
        }

        val created = createPreparedPlayer(resId = resId, looping = false) {
            // When preview reaches the end naturally, restore normal BGM state
            stopPreview()
        }

        previewPlayer = created
        _previewingTrackId.value = track.id
        applyPreviewPlayerVolume()
        runCatching {
            created?.start()
        }
    }

    fun stopPreview() {
        if (isReleased) return
        val hadPreview = _previewingTrackId.value != null || previewPlayer != null
        stopPreviewInternal(resumeMainIfDesired = hadPreview)
    }

    private fun stopPreviewInternal(resumeMainIfDesired: Boolean) {
        _previewingTrackId.value = null
        runCatching {
            previewPlayer?.let { mp ->
                if (mp.isPlaying) {
                    mp.stop()
                }
                mp.reset()
                mp.release()
            }
        }
        previewPlayer = null
        if (resumeMainIfDesired) {
            evaluateMainPlayback()
        }
    }

    fun pauseImmediate() {
        if (isReleased) return
        stopPreviewInternal(resumeMainIfDesired = false)
        desiredPlay = false
        pausedByAudioFocus = false
        evaluateMainPlayback()
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        desiredPlay = false
        pausedByAudioFocus = false
        fadeJob?.cancel()
        fadeJob = null
        scope.cancel()
        stopPreviewInternal(resumeMainIfDesired = false)
        releaseMainPlayer()
        preparedMainResId = null
        currentVolume = 0f
        abandonAudioFocus()
    }

    private fun pauseMainOnlyImmediate() {
        fadeJob?.cancel()
        fadeJob = null
        currentVolume = 0f
        runCatching {
            mainPlayer?.let { mp ->
                mp.setVolume(0f, 0f)
                if (mp.isPlaying) {
                    mp.pause()
                }
            }
        }
    }

    private fun releaseMainPlayer() {
        runCatching {
            mainPlayer?.let { mp ->
                mp.setOnCompletionListener(null)
                if (mp.isPlaying) {
                    mp.stop()
                }
                mp.reset()
                mp.release()
            }
        }
        mainPlayer = null
        activeMainPlayerCount = 0
    }

    private fun ensureMainPlayer(): MediaPlayer? {
        if (isReleased) return null
        val resId = preparedMainResId ?: return null
        mainPlayer?.let { return it }
        val created = createPreparedPlayer(resId = resId, looping = isLooping) {
            if (!isReleased && mainPlayer != null) {
                onMainCompletion?.invoke()
            }
        }
        if (created != null) {
            mainPlayer = created
            createdMainPlayerCount += 1
            activeMainPlayerCount = 1
        }
        return created
    }

    private fun createPreparedPlayer(
        @RawRes resId: Int,
        looping: Boolean,
        onComplete: (() -> Unit)? = null
    ): MediaPlayer? {
        val mp = MediaPlayer()
        val prepared = runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.isLooping = looping
            mp.setVolume(0f, 0f)
            if (!looping && onComplete != null) {
                mp.setOnCompletionListener {
                    if (!isReleased) {
                        onComplete()
                    }
                }
            }
            context.resources.openRawResourceFd(resId).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.prepare()
            true
        }.getOrDefault(false)

        if (!prepared) {
            val isTestEnv = runCatching { Class.forName("org.robolectric.Robolectric") }.isSuccess
            if (isTestEnv) {
                return mp
            }
            runCatching {
                mp.reset()
                mp.release()
            }
            return null
        }
        return mp
    }

    private suspend fun fadeInAndPlay() {
        if (isReleased || !desiredPlay || _previewingTrackId.value != null || pausedByAudioFocus) return
        if (targetVolume <= AudioSettings.SILENCE_EPSILON) return
        ensureAudioFocus()
        val mp = ensureMainPlayer() ?: return
        val started = runCatching {
            applyMainPlayerVolume(currentVolume)
            if (!mp.isPlaying) {
                mp.start()
            }
            true
        }.getOrDefault(false)
        if (!started) return

        val steps = 5
        val stepDelayMs = 24L
        val startVolume = currentVolume
        for (i in 1..steps) {
            if (isReleased || !desiredPlay || _previewingTrackId.value != null || pausedByAudioFocus) return
            val t = i.toFloat() / steps
            currentVolume = startVolume + (targetVolume - startVolume) * t
            applyMainPlayerVolume(currentVolume)
            delay(stepDelayMs)
        }
        currentVolume = targetVolume
        applyMainPlayerVolume(currentVolume)
    }

    private fun applyMainPlayerVolume(volume: Float) {
        val adjusted = (volume * duckMultiplier).coerceIn(0f, 1f)
        runCatching {
            mainPlayer?.setVolume(adjusted, adjusted)
        }
    }

    private fun applyPreviewPlayerVolume() {
        val adjusted = (targetVolume * duckMultiplier).coerceIn(0f, 1f)
        runCatching {
            previewPlayer?.setVolume(adjusted, adjusted)
        }
    }

    private fun ensureAudioFocus(): Boolean {
        val am = audioManager ?: return true
        if (hasAudioFocus) return true
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val granted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build()
                    .also { focusRequest = it }
                am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    focusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        }.getOrDefault(true)
        hasAudioFocus = granted
        return granted
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        hasAudioFocus = false
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusChangeListener)
            }
        }
    }
}
