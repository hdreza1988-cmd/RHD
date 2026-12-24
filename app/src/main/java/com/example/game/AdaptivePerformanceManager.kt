package com.example.game

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Window
import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.roundToInt

enum class MemoryPressureLevel(val severity: Int, val label: String) {
    NORMAL(0, "NORMAL"),
    MODERATE(1, "MODERATE"),
    HIGH(2, "HIGH"),
    CRITICAL(3, "CRITICAL")
}

enum class TargetFpsTier(val fps: Int, val label: String) {
    FPS_30(30, "30 FPS"),
    FPS_60(60, "60 FPS"),
    FPS_90(90, "90 FPS"),
    FPS_120(120, "120 FPS");

    val frameBudgetMs: Float get() = 1000f / fps.toFloat()
}

@Immutable
data class AdaptivePerformanceProfile(
    val preset: GraphicsPreset = GraphicsPreset.HIGH,
    val adaptiveEnabled: Boolean = true,
    val trimTier: Int = 0, // 0 = full preset quality, 1 = light, 2 = moderate, 3 = heavy
    val particleMultiplier: Float = 1f,
    val smokeMultiplier: Float = 1f,
    val scorchMultiplier: Float = 1f,
    val casingMultiplier: Float = 1f,
    val ambientDustMultiplier: Float = 1f,
    val allowSunShafts: Boolean = preset.showSunShafts,
    val allowCloudShadows: Boolean = preset.showCloudShadows,
    val allowAmbientDust: Boolean = preset.ambientDustCount > 0,
    val bloomScale: Float = 1f
) {
    val effectiveMaxParticles: Int
        get() = (preset.maxParticles * particleMultiplier).roundToInt().coerceAtLeast(if (preset.maxParticles > 0) 24 else 0)

    val effectiveMaxSmokePlumes: Int
        get() = (preset.maxSmokePlumes * smokeMultiplier).roundToInt().coerceAtLeast(if (preset.maxSmokePlumes > 0) 6 else 0)

    val effectiveMaxShellCasings: Int
        get() = (preset.maxShellCasings * casingMultiplier).roundToInt().coerceAtLeast(0)

    val effectiveMaxScorchDecals: Int
        get() = (preset.maxScorchDecals * scorchMultiplier).roundToInt().coerceAtLeast(if (preset.maxScorchDecals > 0) 6 else 0)

    val effectiveAmbientDustCount: Int
        get() = if (!allowAmbientDust) 0 else (preset.ambientDustCount * ambientDustMultiplier).roundToInt().coerceAtLeast(0)

    val statusLabel: String
        get() = when {
            !adaptiveEnabled -> "PRESET LOCKED"
            trimTier == 0 -> "FULL QUALITY"
            trimTier == 1 -> "ADAPTIVE • LIGHT"
            trimTier == 2 -> "ADAPTIVE • BALANCED"
            else -> "ADAPTIVE • PROTECT FPS"
        }

    companion object {
        fun forPresetAndTier(
            preset: GraphicsPreset,
            adaptiveEnabled: Boolean,
            trimTier: Int
        ): AdaptivePerformanceProfile {
            if (!adaptiveEnabled || trimTier <= 0) {
                return AdaptivePerformanceProfile(
                    preset = preset,
                    adaptiveEnabled = adaptiveEnabled,
                    trimTier = 0,
                    particleMultiplier = 1f,
                    smokeMultiplier = 1f,
                    scorchMultiplier = 1f,
                    casingMultiplier = 1f,
                    ambientDustMultiplier = 1f,
                    allowSunShafts = preset.showSunShafts,
                    allowCloudShadows = preset.showCloudShadows,
                    allowAmbientDust = preset.ambientDustCount > 0,
                    bloomScale = 1f
                )
            }
            val safeTier = trimTier.coerceIn(1, 3)
            return when (safeTier) {
                1 -> AdaptivePerformanceProfile(
                    preset = preset,
                    adaptiveEnabled = true,
                    trimTier = 1,
                    particleMultiplier = 0.85f,
                    smokeMultiplier = 0.82f,
                    scorchMultiplier = 0.88f,
                    casingMultiplier = 0.78f,
                    ambientDustMultiplier = 0.75f,
                    allowSunShafts = preset.showSunShafts,
                    allowCloudShadows = preset.showCloudShadows,
                    allowAmbientDust = preset.ambientDustCount > 0,
                    bloomScale = 0.94f
                )
                2 -> AdaptivePerformanceProfile(
                    preset = preset,
                    adaptiveEnabled = true,
                    trimTier = 2,
                    particleMultiplier = 0.65f,
                    smokeMultiplier = 0.60f,
                    scorchMultiplier = 0.68f,
                    casingMultiplier = 0.48f,
                    ambientDustMultiplier = 0.45f,
                    allowSunShafts = preset == GraphicsPreset.ULTRA,
                    allowCloudShadows = preset.showCloudShadows,
                    allowAmbientDust = preset.ambientDustCount > 0,
                    bloomScale = 0.82f
                )
                else -> AdaptivePerformanceProfile(
                    preset = preset,
                    adaptiveEnabled = true,
                    trimTier = 3,
                    particleMultiplier = 0.45f,
                    smokeMultiplier = 0.38f,
                    scorchMultiplier = 0.45f,
                    casingMultiplier = 0.20f,
                    ambientDustMultiplier = 0f,
                    allowSunShafts = false,
                    allowCloudShadows = false,
                    allowAmbientDust = false,
                    bloomScale = 0.65f
                )
            }
        }
    }
}

@Immutable
data class PerformanceSnapshot(
    val selectedPreset: GraphicsPreset = GraphicsPreset.HIGH,
    val adaptiveEnabled: Boolean = true,
    val displayMaxHz: Float = 60f,
    val targetFpsTier: TargetFpsTier = TargetFpsTier.FPS_60,
    val rollingFps: Float = 60f,
    val avgFrameMs: Float = 16.6f,
    val p95FrameMs: Float = 16.6f,
    val memoryPressure: MemoryPressureLevel = MemoryPressureLevel.NORMAL,
    val heapUsageRatio: Float = 0f,
    val visibleObjectCount: Int = 0,
    val activeVfxCount: Int = 0,
    val trimTier: Int = 0,
    val statusLabel: String = "FULL QUALITY"
)

object DisplayRefreshRatePolicy {
    fun detectSupportedRefreshRates(context: Context): List<Float> {
        return runCatching {
            val dm = context.getSystemService(DisplayManager::class.java) ?: return listOf(60f)
            val display = dm.getDisplay(Display.DEFAULT_DISPLAY) ?: return listOf(60f)
            val modes = display.supportedModes ?: return listOf(display.refreshRate.coerceAtLeast(30f))
            val active = display.mode
            val sameRes = modes.filter {
                active == null || (it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight)
            }.ifEmpty { modes.toList() }
            sameRes.map { it.refreshRate }.filter { it >= 24f }.distinct().sorted()
                .ifEmpty { listOf(display.refreshRate.coerceAtLeast(30f)) }
        }.getOrElse { listOf(60f) }
    }

    fun chooseTargetFpsTier(
        supportedRates: List<Float>,
        memoryPressure: MemoryPressureLevel = MemoryPressureLevel.NORMAL,
        isLowRamDevice: Boolean = false
    ): TargetFpsTier {
        val maxHz = supportedRates.maxOrNull() ?: 60f
        if (isLowRamDevice || memoryPressure == MemoryPressureLevel.CRITICAL) {
            return TargetFpsTier.FPS_30
        }
        val hardwareTier = when {
            maxHz >= 115f -> TargetFpsTier.FPS_120
            maxHz >= 85f -> TargetFpsTier.FPS_90
            maxHz >= 55f -> TargetFpsTier.FPS_60
            else -> TargetFpsTier.FPS_30
        }
        return when (memoryPressure) {
            MemoryPressureLevel.HIGH -> if (hardwareTier.fps >= 90) TargetFpsTier.FPS_60 else TargetFpsTier.FPS_30
            MemoryPressureLevel.MODERATE -> if (hardwareTier == TargetFpsTier.FPS_120) TargetFpsTier.FPS_90 else hardwareTier
            else -> hardwareTier
        }
    }

    fun selectPreferredDisplayModeId(
        modes: Array<Display.Mode>?,
        currentWidth: Int,
        currentHeight: Int,
        targetFps: Int
    ): Int? {
        if (modes.isNullOrEmpty()) return null
        val sameRes = modes.filter { it.physicalWidth == currentWidth && it.physicalHeight == currentHeight }
            .ifEmpty { modes.toList() }
        // Never select a mode exceeding targetFps by more than small tolerance when a closer supported mode exists.
        val atOrBelow = sameRes.filter { it.refreshRate <= targetFps + 1.5f }
        val chosen = (atOrBelow.maxByOrNull { it.refreshRate }
            ?: sameRes.minByOrNull { abs(it.refreshRate - targetFps.toFloat()) })
            ?: return null
        return chosen.modeId
    }

    fun applyPreferredDisplayMode(window: Window?, targetFps: Int) {
        if (window == null) return
        runCatching {
            val dm = window.context.getSystemService(DisplayManager::class.java) ?: return
            val display = dm.getDisplay(Display.DEFAULT_DISPLAY) ?: return
            val active = display.mode ?: return
            val preferredId = selectPreferredDisplayModeId(
                modes = display.supportedModes,
                currentWidth = active.physicalWidth,
                currentHeight = active.physicalHeight,
                targetFps = targetFps
            ) ?: return
            val attrs = window.attributes
            if (attrs.preferredDisplayModeId != preferredId) {
                attrs.preferredDisplayModeId = preferredId
                window.attributes = attrs
            }
        }
    }
}

/**
 * Lightweight adaptive performance monitor & controller.
 *
 * Operates strictly within the player's selected [GraphicsPreset] and never silently
 * downgrades the user's chosen preset. Uses a fixed-size ring buffer and lazy evaluation
 * intervals so runtime monitoring introduces negligible overhead.
 */
class AdaptivePerformanceManager(
    initialPreset: GraphicsPreset = GraphicsPreset.HIGH,
    initialAdaptiveEnabled: Boolean = true,
    private val supportedRefreshRatesProvider: () -> List<Float> = { listOf(60f) },
    private val heapInfoProvider: () -> Pair<Long, Long> = {
        val rt = Runtime.getRuntime()
        val used = (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)
        val max = rt.maxMemory().coerceAtLeast(1L)
        used to max
    },
    private val isLowRamDeviceProvider: () -> Boolean = { false }
) {
    private val frameBuffer = FloatArray(SAMPLE_WINDOW)
    private var sampleIndex = 0
    private var sampleCount = 0
    private var framesSinceEval = 0
    private var slowEvalStreak = 0
    private var headroomEvalStreak = 0

    @Volatile
    private var preset: GraphicsPreset = initialPreset
    @Volatile
    private var adaptiveEnabled: Boolean = initialAdaptiveEnabled
    @Volatile
    private var trimTier: Int = 0
    @Volatile
    private var systemMemoryPressure: MemoryPressureLevel = MemoryPressureLevel.NORMAL
    @Volatile
    private var supportedRates: List<Float> = listOf(60f)
    @Volatile
    private var isLowRamDevice: Boolean = false
    @Volatile
    private var lastVisibleObjects: Int = 0
    @Volatile
    private var lastActiveVfx: Int = 0

    @Volatile
    var currentProfile: AdaptivePerformanceProfile =
        AdaptivePerformanceProfile.forPresetAndTier(initialPreset, initialAdaptiveEnabled, 0)
        private set

    @Volatile
    var latestSnapshot: PerformanceSnapshot = PerformanceSnapshot(
        selectedPreset = initialPreset,
        adaptiveEnabled = initialAdaptiveEnabled,
        statusLabel = currentProfile.statusLabel
    )
        private set

    fun refreshDeviceCapabilities(context: Context) {
        val rates = DisplayRefreshRatePolicy.detectSupportedRefreshRates(context)
        val lowRam = runCatching {
            val am = context.getSystemService(ActivityManager::class.java)
            am?.isLowRamDevice == true
        }.getOrDefault(false)
        synchronized(this) {
            supportedRates = rates
            isLowRamDevice = lowRam
            recomputeSnapshotAndProfile()
        }
    }

    fun refreshCapabilitiesFromProviders() {
        synchronized(this) {
            supportedRates = supportedRefreshRatesProvider().ifEmpty { listOf(60f) }
            isLowRamDevice = isLowRamDeviceProvider()
            recomputeSnapshotAndProfile()
        }
    }

    fun setPreset(nextPreset: GraphicsPreset) {
        synchronized(this) {
            if (preset == nextPreset) return
            preset = nextPreset
            slowEvalStreak = 0
            headroomEvalStreak = 0
            trimTier = if (systemMemoryPressure == MemoryPressureLevel.CRITICAL && adaptiveEnabled) 2 else 0
            recomputeSnapshotAndProfile()
        }
    }

    fun setAdaptiveEnabled(enabled: Boolean) {
        synchronized(this) {
            if (adaptiveEnabled == enabled) return
            adaptiveEnabled = enabled
            if (!enabled) {
                trimTier = 0
                slowEvalStreak = 0
                headroomEvalStreak = 0
            }
            recomputeSnapshotAndProfile()
        }
    }

    fun onTrimMemory(level: Int) {
        val mapped = mapComponentTrimLevel(level)
        synchronized(this) {
            systemMemoryPressure = mapped
            if (adaptiveEnabled) {
                when (mapped) {
                    MemoryPressureLevel.CRITICAL -> trimTier = maxOf(trimTier, 3)
                    MemoryPressureLevel.HIGH -> trimTier = maxOf(trimTier, 2)
                    MemoryPressureLevel.MODERATE -> trimTier = maxOf(trimTier, 1)
                    MemoryPressureLevel.NORMAL -> Unit
                }
            }
            recomputeSnapshotAndProfile()
        }
    }

    /**
     * Records a real rendered frame sample. Evaluation executes lazily every [EVAL_INTERVAL_FRAMES]
     * frames to avoid unnecessary per-frame sorting or allocations.
     *
     * @return true when [currentProfile] or [latestSnapshot] updated on an evaluation tick.
     */
    fun recordFrame(
        frameDeltaSeconds: Float,
        visibleObjects: Int,
        activeVfx: Int
    ): Boolean {
        val clampedMs = (frameDeltaSeconds * 1000f).coerceIn(1f, 250f)
        synchronized(this) {
            frameBuffer[sampleIndex] = clampedMs
            sampleIndex = (sampleIndex + 1) % SAMPLE_WINDOW
            if (sampleCount < SAMPLE_WINDOW) sampleCount++
            lastVisibleObjects = visibleObjects.coerceAtLeast(0)
            lastActiveVfx = activeVfx.coerceAtLeast(0)
            framesSinceEval++
            if (framesSinceEval < EVAL_INTERVAL_FRAMES) return false
            framesSinceEval = 0
            evaluateInternal()
            return true
        }
    }

    fun forceEvaluateNow(): PerformanceSnapshot {
        synchronized(this) {
            evaluateInternal()
            return latestSnapshot
        }
    }

    private fun evaluateInternal() {
        val (usedBytes, maxBytes) = heapInfoProvider()
        val heapRatio = (usedBytes.toFloat() / maxBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        val heapPressure = when {
            heapRatio >= 0.90f -> MemoryPressureLevel.CRITICAL
            heapRatio >= 0.80f -> MemoryPressureLevel.HIGH
            heapRatio >= 0.68f -> MemoryPressureLevel.MODERATE
            else -> MemoryPressureLevel.NORMAL
        }
        val effectivePressure = if (heapPressure.severity >= systemMemoryPressure.severity) {
            heapPressure
        } else {
            systemMemoryPressure
        }

        val targetTier = DisplayRefreshRatePolicy.chooseTargetFpsTier(
            supportedRates = supportedRates,
            memoryPressure = effectivePressure,
            isLowRamDevice = isLowRamDevice
        )
        val budgetMs = targetTier.frameBudgetMs

        val avgMs: Float
        val p95Ms: Float
        if (sampleCount == 0) {
            avgMs = budgetMs
            p95Ms = budgetMs
        } else {
            var sum = 0f
            val copy = FloatArray(sampleCount)
            for (i in 0 until sampleCount) {
                val v = frameBuffer[i]
                sum += v
                copy[i] = v
            }
            copy.sort()
            avgMs = sum / sampleCount.toFloat()
            val p95Idx = ((sampleCount - 1) * 0.95f).roundToInt().coerceIn(0, sampleCount - 1)
            p95Ms = copy[p95Idx]
        }

        if (adaptiveEnabled) {
            val highWorkload = lastVisibleObjects >= 70 || lastActiveVfx >= (preset.maxParticles * 0.85f)
            val frameSlow = p95Ms > budgetMs * 1.28f || avgMs > budgetMs * 1.15f
            val severeMemory = effectivePressure == MemoryPressureLevel.CRITICAL
            val moderateMemory = effectivePressure == MemoryPressureLevel.HIGH

            when {
                severeMemory -> {
                    trimTier = 3
                    slowEvalStreak = 0
                    headroomEvalStreak = 0
                }
                frameSlow || (moderateMemory && highWorkload) -> {
                    slowEvalStreak++
                    headroomEvalStreak = 0
                    if (slowEvalStreak >= 2 && trimTier < 3) {
                        trimTier++
                        slowEvalStreak = 0
                    }
                }
                p95Ms < budgetMs * 1.02f && effectivePressure.severity <= MemoryPressureLevel.MODERATE.severity -> {
                    headroomEvalStreak++
                    slowEvalStreak = 0
                    if (headroomEvalStreak >= 4 && trimTier > 0) {
                        trimTier--
                        headroomEvalStreak = 0
                    }
                }
                else -> {
                    slowEvalStreak = 0
                    headroomEvalStreak = 0
                }
            }
        } else {
            trimTier = 0
            slowEvalStreak = 0
            headroomEvalStreak = 0
        }

        currentProfile = AdaptivePerformanceProfile.forPresetAndTier(preset, adaptiveEnabled, trimTier)
        val rollingFps = (1000f / avgMs.coerceAtLeast(1f)).coerceIn(1f, (supportedRates.maxOrNull() ?: 60f) * 1.05f)
        latestSnapshot = PerformanceSnapshot(
            selectedPreset = preset,
            adaptiveEnabled = adaptiveEnabled,
            displayMaxHz = supportedRates.maxOrNull() ?: 60f,
            targetFpsTier = targetTier,
            rollingFps = rollingFps,
            avgFrameMs = avgMs,
            p95FrameMs = p95Ms,
            memoryPressure = effectivePressure,
            heapUsageRatio = heapRatio,
            visibleObjectCount = lastVisibleObjects,
            activeVfxCount = lastActiveVfx,
            trimTier = trimTier,
            statusLabel = currentProfile.statusLabel
        )
    }

    private fun recomputeSnapshotAndProfile() {
        currentProfile = AdaptivePerformanceProfile.forPresetAndTier(preset, adaptiveEnabled, trimTier)
        val (used, max) = heapInfoProvider()
        val heapRatio = (used.toFloat() / max.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        val targetTier = DisplayRefreshRatePolicy.chooseTargetFpsTier(
            supportedRates = supportedRates,
            memoryPressure = systemMemoryPressure,
            isLowRamDevice = isLowRamDevice
        )
        latestSnapshot = latestSnapshot.copy(
            selectedPreset = preset,
            adaptiveEnabled = adaptiveEnabled,
            displayMaxHz = supportedRates.maxOrNull() ?: 60f,
            targetFpsTier = targetTier,
            memoryPressure = systemMemoryPressure,
            heapUsageRatio = heapRatio,
            trimTier = trimTier,
            statusLabel = currentProfile.statusLabel
        )
    }

    companion object {
        const val SAMPLE_WINDOW = 60
        const val EVAL_INTERVAL_FRAMES = 12

        @Suppress("DEPRECATION")
        fun mapComponentTrimLevel(level: Int): MemoryPressureLevel = when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> MemoryPressureLevel.CRITICAL
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE -> MemoryPressureLevel.HIGH
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE ||
                level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> MemoryPressureLevel.MODERATE
            else -> MemoryPressureLevel.NORMAL
        }
    }
}
