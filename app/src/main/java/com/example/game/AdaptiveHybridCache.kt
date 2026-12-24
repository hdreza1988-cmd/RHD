package com.example.game

import kotlin.math.ln

enum class CachePriority(val weight: Float) {
    CRITICAL(4.0f),
    HIGH(2.5f),
    NORMAL(1.2f),
    LOW(0.6f)
}

data class HybridCacheStats(
    val entryCount: Int,
    val totalWeightBytes: Long,
    val maxEntries: Int,
    val maxWeightBytes: Long,
    val hits: Long,
    val misses: Long,
    val evictions: Long
) {
    val hitRate: Float
        get() {
            val total = hits + misses
            return if (total == 0L) 0f else hits.toFloat() / total.toFloat()
        }
}

/**
 * Thread-safe bounded hybrid cache combining:
 * 1. Resource priority / importance
 * 2. Last-used recency (LRU sequence)
 * 3. Distance / relevance to the active gameplay area (0f..1f)
 * 4. Reuse likelihood (access frequency)
 * 5. Current memory pressure
 *
 * Pinned entries representing active gameplay-critical resources are never evicted by
 * automatic capacity or memory-pressure sweeps.
 */
class AdaptiveHybridCache<K : Any, V : Any>(
    private val maxEntries: Int,
    private val maxWeightBytes: Long,
    private val onEvict: ((K, V) -> Unit)? = null
) {
    private class CacheEntry<V>(
        val value: V,
        val weightBytes: Long,
        var priority: CachePriority,
        var relevance: Float,
        var lastUsedSeq: Long,
        var accessCount: Long,
        var pinned: Boolean
    )

    private val lock = Any()
    private val entries = LinkedHashMap<K, CacheEntry<V>>(16, 0.75f, false)
    private var seq = 0L
    private var currentWeightBytes = 0L
    private var hits = 0L
    private var misses = 0L
    private var evictions = 0L
    private var memoryPressure: MemoryPressureLevel = MemoryPressureLevel.NORMAL

    fun get(key: K): V? = synchronized(lock) {
        val entry = entries[key]
        if (entry == null) {
            misses++
            return null
        }
        hits++
        entry.lastUsedSeq = ++seq
        entry.accessCount++
        entry.value
    }

    fun contains(key: K): Boolean = synchronized(lock) { entries.containsKey(key) }

    fun put(
        key: K,
        value: V,
        weightBytes: Long,
        priority: CachePriority = CachePriority.NORMAL,
        relevance: Float = 0.5f,
        pinned: Boolean = false
    ) {
        val safeWeight = weightBytes.coerceAtLeast(1L)
        val safeRelevance = relevance.coerceIn(0f, 1f)
        val evictedPairs = mutableListOf<Pair<K, V>>()
        synchronized(lock) {
            entries.remove(key)?.let { old ->
                currentWeightBytes -= old.weightBytes
                if (old.value !== value) {
                    evictedPairs += key to old.value
                }
            }
            entries[key] = CacheEntry(
                value = value,
                weightBytes = safeWeight,
                priority = priority,
                relevance = safeRelevance,
                lastUsedSeq = ++seq,
                accessCount = 1L,
                pinned = pinned
            )
            currentWeightBytes += safeWeight
            evictUntilWithinBoundsLocked(
                entryLimit = maxEntries,
                weightLimit = maxWeightBytes,
                protectedKey = key,
                evictedOut = evictedPairs
            )
        }
        notifyEvicted(evictedPairs)
    }

    fun updateRelevance(key: K, relevance: Float, priority: CachePriority? = null) {
        synchronized(lock) {
            val entry = entries[key] ?: return
            entry.relevance = relevance.coerceIn(0f, 1f)
            if (priority != null) entry.priority = priority
        }
    }

    fun pin(key: K) {
        synchronized(lock) { entries[key]?.pinned = true }
    }

    fun unpin(key: K) {
        synchronized(lock) { entries[key]?.pinned = false }
    }

    fun unpinAll() {
        synchronized(lock) { entries.values.forEach { it.pinned = false } }
    }

    fun remove(key: K): V? {
        val removed = synchronized(lock) {
            val entry = entries.remove(key) ?: return null
            currentWeightBytes -= entry.weightBytes
            evictions++
            entry.value
        }
        onEvict?.invoke(key, removed)
        return removed
    }

    fun trimForMemoryPressure(level: MemoryPressureLevel) {
        val evictedPairs = mutableListOf<Pair<K, V>>()
        synchronized(lock) {
            memoryPressure = level
            val factor = when (level) {
                MemoryPressureLevel.NORMAL -> 1.0f
                MemoryPressureLevel.MODERATE -> 0.75f
                MemoryPressureLevel.HIGH -> 0.45f
                MemoryPressureLevel.CRITICAL -> 0.0f
            }
            val targetEntries = if (level == MemoryPressureLevel.CRITICAL) {
                0
            } else {
                (maxEntries * factor).toInt().coerceAtLeast(1)
            }
            val targetWeight = (maxWeightBytes * factor).toLong()
            evictUntilWithinBoundsLocked(
                entryLimit = targetEntries,
                weightLimit = targetWeight,
                protectedKey = null,
                evictedOut = evictedPairs
            )
        }
        notifyEvicted(evictedPairs)
    }

    fun clear(includePinned: Boolean = false) {
        val evictedPairs = mutableListOf<Pair<K, V>>()
        synchronized(lock) {
            val it = entries.entries.iterator()
            while (it.hasNext()) {
                val e = it.next()
                if (includePinned || !e.value.pinned) {
                    currentWeightBytes -= e.value.weightBytes
                    evictions++
                    evictedPairs += e.key to e.value.value
                    it.remove()
                }
            }
        }
        notifyEvicted(evictedPairs)
    }

    fun stats(): HybridCacheStats = synchronized(lock) {
        HybridCacheStats(
            entryCount = entries.size,
            totalWeightBytes = currentWeightBytes.coerceAtLeast(0L),
            maxEntries = maxEntries,
            maxWeightBytes = maxWeightBytes,
            hits = hits,
            misses = misses,
            evictions = evictions
        )
    }

    private fun evictUntilWithinBoundsLocked(
        entryLimit: Int,
        weightLimit: Long,
        protectedKey: K?,
        evictedOut: MutableList<Pair<K, V>>
    ) {
        while (entries.size > entryLimit || currentWeightBytes > weightLimit) {
            var worstKey: K? = null
            var worstScore = Float.MAX_VALUE
            for ((k, e) in entries) {
                if (e.pinned || k == protectedKey) continue
                val score = retainScore(e)
                if (score < worstScore) {
                    worstScore = score
                    worstKey = k
                }
            }
            if (worstKey == null) break
            val removed = entries.remove(worstKey) ?: break
            currentWeightBytes -= removed.weightBytes
            evictions++
            evictedOut += worstKey to removed.value
        }
    }

    /**
     * Higher score = keep in cache; lower score = evict first.
     */
    private fun retainScore(entry: CacheEntry<V>): Float {
        val age = (seq - entry.lastUsedSeq).coerceAtLeast(0L).toFloat()
        val recencyFactor = 1f / (1f + age * 0.35f)
        val reuseFactor = ln(1.0 + entry.accessCount.toDouble()).toFloat().coerceAtMost(3.5f) / 3.5f
        val pressurePenalty = when (memoryPressure) {
            MemoryPressureLevel.NORMAL -> 0f
            MemoryPressureLevel.MODERATE -> if (entry.priority == CachePriority.LOW) 0.45f else 0.1f
            MemoryPressureLevel.HIGH -> if (entry.priority.weight < CachePriority.HIGH.weight) 0.9f else 0.25f
            MemoryPressureLevel.CRITICAL -> if (entry.priority != CachePriority.CRITICAL) 1.5f else 0.4f
        }
        return (entry.priority.weight * 0.40f) +
            (entry.relevance * 2.2f) +
            (recencyFactor * 1.6f) +
            (reuseFactor * 1.1f) -
            pressurePenalty
    }

    private fun notifyEvicted(pairs: List<Pair<K, V>>) {
        val cb = onEvict ?: return
        for ((k, v) in pairs) {
            cb(k, v)
        }
    }
}
