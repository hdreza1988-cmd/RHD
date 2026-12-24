package com.example.game

import java.security.MessageDigest

/**
 * Compact structural fingerprint of a generated battlefield map.
 * Used for deterministic deduplication across stages and automated diversity testing.
 */
data class MapFingerprint(
    val archetypeId: String,
    val signature: String,
    val obstacleMask: ByteArray,
    val floorMask: ByteArray,
    val laneMask: ByteArray,
    val spawnQuadrant: Int,
    val bossQuadrant: Int,
    val roomCount: Int,
    val propCount: Int,
    val obstacleCount: Int
) {
    fun similarity(other: MapFingerprint): Float {
        val obsJ = jaccard(obstacleMask, other.obstacleMask)
        val floorJ = jaccard(floorMask, other.floorMask)
        val laneJ = jaccard(laneMask, other.laneMask)
        val metaBonus = (if (archetypeId == other.archetypeId) 0.55f else 0f) +
            (if (spawnQuadrant == other.spawnQuadrant) 0.25f else 0f) +
            (if (bossQuadrant == other.bossQuadrant) 0.20f else 0f)
        return (obsJ * 0.45f + floorJ * 0.25f + laneJ * 0.20f + metaBonus * 0.10f).coerceIn(0f, 1f)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MapFingerprint) return false
        return signature == other.signature && archetypeId == other.archetypeId
    }

    override fun hashCode(): Int {
        return 31 * signature.hashCode() + archetypeId.hashCode()
    }

    companion object {
        const val GRID_COLS = 14
        const val GRID_ROWS = 10
        private const val CELL_COUNT = GRID_COLS * GRID_ROWS

        fun compute(
            archetypeId: String,
            worldW: Float,
            worldH: Float,
            spawnX: Float,
            spawnY: Float,
            bossX: Float,
            bossY: Float,
            lanes: List<MapLane>,
            floors: List<FloorZone>,
            obstacles: List<Obstacle>,
            props: List<EnvProp>
        ): MapFingerprint {
            val obsMask = ByteArray(CELL_COUNT)
            val floorMask = ByteArray(CELL_COUNT)
            val laneMask = ByteArray(CELL_COUNT)
            val cw = worldW / GRID_COLS
            val ch = worldH / GRID_ROWS

            fun markRect(target: ByteArray, x: Float, y: Float, w: Float, h: Float) {
                val c0 = (x / cw).toInt().coerceIn(0, GRID_COLS - 1)
                val c1 = ((x + w) / cw).toInt().coerceIn(0, GRID_COLS - 1)
                val r0 = (y / ch).toInt().coerceIn(0, GRID_ROWS - 1)
                val r1 = ((y + h) / ch).toInt().coerceIn(0, GRID_ROWS - 1)
                for (r in r0..r1) {
                    for (c in c0..c1) {
                        target[r * GRID_COLS + c] = 1
                    }
                }
            }

            for (o in obstacles) {
                if (!o.destructible) {
                    markRect(obsMask, o.x, o.y, o.w, o.h)
                }
            }
            for (f in floors) {
                markRect(floorMask, f.x, f.y, f.w, f.h)
            }
            for (l in lanes) {
                markRect(laneMask, l.x, l.y, l.w, l.h)
            }

            val spawnQ = quadrant(spawnX, spawnY, worldW, worldH)
            val bossQ = quadrant(bossX, bossY, worldW, worldH)

            val md = MessageDigest.getInstance("SHA-256")
            md.update(archetypeId.toByteArray())
            md.update(obsMask)
            md.update(floorMask)
            md.update(laneMask)
            md.update(byteArrayOf(spawnQ.toByte(), bossQ.toByte(), floors.size.toByte(), props.size.toByte()))
            val digest = md.digest().take(8).joinToString("") { "%02x".format(it) }

            return MapFingerprint(
                archetypeId = archetypeId,
                signature = digest,
                obstacleMask = obsMask,
                floorMask = floorMask,
                laneMask = laneMask,
                spawnQuadrant = spawnQ,
                bossQuadrant = bossQ,
                roomCount = floors.size,
                propCount = props.size,
                obstacleCount = obstacles.size
            )
        }

        private fun quadrant(x: Float, y: Float, w: Float, h: Float): Int {
            val qx = if (x < w * 0.5f) 0 else 1
            val qy = if (y < h * 0.5f) 0 else 1
            return qy * 2 + qx
        }

        private fun jaccard(a: ByteArray, b: ByteArray): Float {
            var inter = 0
            var union = 0
            for (i in 0 until minOf(a.size, b.size)) {
                val av = a[i].toInt() != 0
                val bv = b[i].toInt() != 0
                if (av && bv) inter++
                if (av || bv) union++
            }
            return if (union == 0) 0f else inter.toFloat() / union.toFloat()
        }
    }
}
