package com.example.game

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class ResourceSnapshot(
    val activeChapterIndex: Int,
    val activeStageIndex: Int,
    val cachedMapCount: Int,
    val mapCacheStats: HybridCacheStats,
    val groundTextureStats: HybridCacheStats?,
    val floorTextureStats: HybridCacheStats?,
    val audioReady: Boolean
)

/**
 * Centralized resource-management coordinator for RHD.
 *
 * Responsibilities:
 * - On-demand single-flight loading of battlefield maps (never preloads all 150 stages).
 * - Controlled background preloading of the likely next stage within the same chapter.
 * - Delegates terrain/floor textures to the existing [BattlefieldTextureCache] (zero duplication).
 * - Safe ownership via acquire/release pinning and memory-pressure cleanup.
 */
class GameResourceManager(
    private val context: Context?,
    private val mapBuilder: (StageSpec) -> GeneratedBattlefieldMap = { MapBuilder.buildMap(it) },
    private val maxCachedMaps: Int = 4,
    private val maxMapCacheBytes: Long = 2L * 1024L * 1024L
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val loadMutex = Mutex()
    private val inFlightLoads = mutableMapOf<Int, Deferred<GeneratedBattlefieldMap>>()

    private val mapCache = AdaptiveHybridCache<Int, GeneratedBattlefieldMap>(
        maxEntries = maxCachedMaps,
        maxWeightBytes = maxMapCacheBytes
    )

    @Volatile
    private var activeChapterIndex: Int = 0
    @Volatile
    private var activeStageIndex: Int = -1
    @Volatile
    private var soundReady: Boolean = false
    @Volatile
    private var shutdownCalled: Boolean = false

    fun markAudioReady(ready: Boolean) {
        soundReady = ready
    }

    suspend fun ensureCoreTexturesLoaded() {
        val ctx = context ?: return
        withContext(Dispatchers.IO) {
            BattlefieldTextureCache.getOrLoad(ctx)
        }
    }

    /**
     * Acquires a stage's generated battlefield map on-demand with single-flight deduplication.
     * Reuses cached maps when available and pins the active stage against eviction.
     */
    suspend fun acquireStage(stage: StageSpec): GeneratedBattlefieldMap {
        val stageIdx = stage.globalIndex
        updateChapterRelevance(stage)

        // Release previous active pin before acquiring new stage
        val prev = activeStageIndex
        if (prev >= 0 && prev != stageIdx) {
            mapCache.unpin(prev)
            mapCache.updateRelevance(prev, relevance = 0.45f, priority = CachePriority.NORMAL)
        }
        activeStageIndex = stageIdx
        activeChapterIndex = stage.chapterIndex

        mapCache.get(stageIdx)?.let { hit ->
            mapCache.pin(stageIdx)
            mapCache.updateRelevance(stageIdx, relevance = 1.0f, priority = CachePriority.CRITICAL)
            return hit
        }

        val deferred = loadMutex.withLock {
            // Re-check inside lock to avoid duplicate concurrent loading
            mapCache.get(stageIdx)?.let { return it }
            inFlightLoads[stageIdx]?.let { existing -> return@withLock existing }
            val created = scope.async {
                val built = mapBuilder(stage)
                val approxBytes = estimateMapBytes(built)
                mapCache.put(
                    key = stageIdx,
                    value = built,
                    weightBytes = approxBytes,
                    priority = if (activeStageIndex == stageIdx) CachePriority.CRITICAL else CachePriority.NORMAL,
                    relevance = if (activeStageIndex == stageIdx) 1.0f else 0.7f,
                    pinned = (activeStageIndex == stageIdx)
                )
                built
            }
            inFlightLoads[stageIdx] = created
            created
        }

        return try {
            val loaded = deferred.await()
            if (activeStageIndex == stageIdx) {
                mapCache.pin(stageIdx)
                mapCache.updateRelevance(stageIdx, relevance = 1.0f, priority = CachePriority.CRITICAL)
            }
            loaded
        } finally {
            loadMutex.withLock {
                if (inFlightLoads[stageIdx] === deferred) {
                    inFlightLoads.remove(stageIdx)
                }
            }
        }
    }

    /**
     * Controlled background preload of only the next stage in the same chapter.
     * Never preloads all 150 stages.
     */
    fun preloadNextStageIfInSameChapter(currentStage: StageSpec) {
        if (shutdownCalled) return
        val next = CampaignData.nextStage(currentStage) ?: return
        if (next.chapterIndex != currentStage.chapterIndex) return
        if (mapCache.contains(next.globalIndex)) {
            mapCache.updateRelevance(next.globalIndex, relevance = 0.8f, priority = CachePriority.HIGH)
            return
        }
        scope.async {
            if (shutdownCalled) return@async
            val alreadyInFlight = loadMutex.withLock {
                inFlightLoads.containsKey(next.globalIndex) || mapCache.contains(next.globalIndex)
            }
            if (alreadyInFlight) return@async
            val deferred = loadMutex.withLock {
                if (inFlightLoads.containsKey(next.globalIndex) || mapCache.contains(next.globalIndex)) {
                    return@withLock null
                }
                val job = async {
                    val built = mapBuilder(next)
                    mapCache.put(
                        key = next.globalIndex,
                        value = built,
                        weightBytes = estimateMapBytes(built),
                        priority = CachePriority.HIGH,
                        relevance = 0.8f,
                        pinned = false
                    )
                    built
                }
                inFlightLoads[next.globalIndex] = job
                job
            }
            try {
                deferred?.await()
            } finally {
                if (deferred != null) {
                    loadMutex.withLock {
                        if (inFlightLoads[next.globalIndex] === deferred) {
                            inFlightLoads.remove(next.globalIndex)
                        }
                    }
                }
            }
        }
    }

    fun releaseStage(stageGlobalIndex: Int) {
        mapCache.unpin(stageGlobalIndex)
        if (activeStageIndex == stageGlobalIndex) {
            activeStageIndex = -1
        }
        mapCache.updateRelevance(stageGlobalIndex, relevance = 0.15f, priority = CachePriority.LOW)
    }

    fun onTrimMemory(componentTrimLevel: Int) {
        val pressure = AdaptivePerformanceManager.mapComponentTrimLevel(componentTrimLevel)
        mapCache.trimForMemoryPressure(pressure)
        BattlefieldTextureCache.trimForMemoryPressure(pressure)
    }

    fun releaseNonEssential() {
        mapCache.clear(includePinned = false)
        BattlefieldTextureCache.trimForMemoryPressure(MemoryPressureLevel.HIGH)
    }

    fun snapshot(): ResourceSnapshot {
        val textures = BattlefieldTextureCache.cachedOrNull()
        return ResourceSnapshot(
            activeChapterIndex = activeChapterIndex,
            activeStageIndex = activeStageIndex,
            cachedMapCount = mapCache.stats().entryCount,
            mapCacheStats = mapCache.stats(),
            groundTextureStats = textures?.groundCacheStats(),
            floorTextureStats = textures?.floorCacheStats(),
            audioReady = soundReady
        )
    }

    fun shutdown() {
        shutdownCalled = true
        mapCache.clear(includePinned = true)
        BattlefieldTextureCache.unpinAll()
        scope.cancel()
    }

    private fun updateChapterRelevance(stage: StageSpec) {
        val theme = stage.mapTheme
        val floorKind = ChapterArchetypes.floorKindFor(theme)
        BattlefieldTextureCache.setActiveBiome(theme, floorKind)

        // Downgrade maps from chapters other than the active one
        for (i in 0 until CampaignData.TOTAL_STAGES) {
            if (!mapCache.contains(i) || i == stage.globalIndex) continue
            val ch = i / CampaignData.STAGES_PER_CHAPTER
            val dist = kotlin.math.abs(ch - stage.chapterIndex)
            val rel = when (dist) {
                0 -> 0.65f
                1 -> 0.25f
                else -> 0.05f
            }
            val prio = if (dist == 0) CachePriority.NORMAL else CachePriority.LOW
            mapCache.updateRelevance(i, rel, prio)
        }
    }

    private fun estimateMapBytes(map: GeneratedBattlefieldMap): Long {
        return (map.obstacles.size * 128L +
            map.floorZones.size * 96L +
            map.envProps.size * 64L +
            map.groundPatches.size * 48L +
            map.lanes.size * 64L +
            map.pads.size * 48L +
            4096L).coerceAtLeast(4096L)
    }
}
