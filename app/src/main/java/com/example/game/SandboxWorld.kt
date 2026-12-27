package com.example.game

import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Distinct geographic regions inside the expanded Sandbox Lab exploration world.
 */
enum class SandboxZoneId(
    val displayName: String,
    val subtitle: String,
    val accentArgb: Int,
    val minimapTintArgb: Int
) {
    CENTRAL_PLAZA(
        displayName = "SURVEY PLAZA",
        subtitle = "Central Starting Area",
        accentArgb = 0xFF64B5F6.toInt(),
        minimapTintArgb = 0x3A64B5F6
    ),
    NORTHERN_LANDMARK(
        displayName = "HELIOS ARRAY",
        subtitle = "Northern Landmark",
        accentArgb = 0xFF5EEAD4.toInt(),
        minimapTintArgb = 0x385EEAD4
    ),
    EASTERN_RUINS(
        displayName = "SUNSTONE RUINS",
        subtitle = "Eastern Ruins",
        accentArgb = 0xFFF59E0B.toInt(),
        minimapTintArgb = 0x3AF59E0B
    ),
    WESTERN_PASSAGE(
        displayName = "MOSSGLEN PASSAGE",
        subtitle = "Western Natural Passage",
        accentArgb = 0xFF4ADE80.toInt(),
        minimapTintArgb = 0x3A4ADE80
    ),
    SOUTHERN_HIDDEN(
        displayName = "SUNKEN SANCTUM",
        subtitle = "Southern Hidden Location",
        accentArgb = 0xFFA78BFA.toInt(),
        minimapTintArgb = 0x3AA78BFA
    )
}

/**
 * Configurable world dimensions & layout settings for the Sandbox Lab.
 * All zone, trail, and landmark coordinates derive from normalized ratios (0..1)
 * so resizing the world keeps every area proportionally spaced and reachable.
 */
data class SandboxWorldConfig(
    val worldWidth: Float = DEFAULT_WIDTH,
    val worldHeight: Float = DEFAULT_HEIGHT,
    val seed: Long = DEFAULT_SEED,
    val chunkWidth: Float = DEFAULT_CHUNK_WIDTH,
    val chunkHeight: Float = DEFAULT_CHUNK_HEIGHT
) {
    companion object {
        const val DEFAULT_WIDTH = 8400f
        const val DEFAULT_HEIGHT = 5400f
        const val DEFAULT_SEED = 10007L
        const val DEFAULT_CHUNK_WIDTH = 1200f
        const val DEFAULT_CHUNK_HEIGHT = 900f
    }
}

/**
 * Optional discoverable point of interest placed deliberately inside each distinct area.
 */
data class SandboxPoiSpec(
    val id: String,
    val zone: SandboxZoneId,
    val name: String,
    val subtitle: String,
    val nx: Float,
    val ny: Float,
    val discoverRadius: Float,
    val accentArgb: Int,
    val hintArgb: Int
)

/**
 * Runtime world-space state for one discoverable point of interest.
 */
class SandboxPoiRuntime(
    val spec: SandboxPoiSpec,
    val x: Float,
    val y: Float,
    var discovered: Boolean = false,
    var discoverAnim: Float = 0f,
    var discoveredOrder: Int = 0
)

/**
 * Deterministic decorative scenery kinds rendered strictly in pure 2D overhead style.
 * Zero collision — all paths and landmarks stay open and effortless to traverse.
 */
enum class SandboxDecorKind {
    GROUND_OVAL,
    GRAVEL_CLUSTER,
    FLAGSTONE,
    RUIN_WALL_LOW,
    FALL_PILLAR,
    SHRUB_DRY,
    SHRUB_GREEN,
    GRASS_TUFT,
    ROCK_SLATE,
    ROCK_SANDSTONE,
    CRYSTAL_SHARD,
    SOLAR_PANEL_PROP,
    WAYSTONE_MARKER,
    SALT_CRACK_HEX,
    REED_CLUSTER
}

data class SandboxDecorItem(
    val kind: SandboxDecorKind,
    val x: Float,
    val y: Float,
    val rx: Float,
    val ry: Float,
    val rotationDeg: Float,
    val colorArgb: Int,
    val secondaryArgb: Int,
    val minPresetOrdinal: Int, // 0=LOW, 1=MEDIUM, 2=HIGH, 3=ULTRA
    val swayPhase: Float
)

data class SandboxPathSegment(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val width: Float,
    val fillArgb: Int,
    val edgeArgb: Int,
    val isHiddenTrail: Boolean = false
)

data class SandboxZoneRegion(
    val zone: SandboxZoneId,
    val cx: Float,
    val cy: Float,
    val rx: Float,
    val ry: Float,
    val outerColorArgb: Int,
    val innerColorArgb: Int,
    val accentColorArgb: Int
)

data class SandboxMicroLandmark(
    val id: String,
    val x: Float,
    val y: Float,
    val radius: Float,
    val style: Int, // 0=NE solar pylons, 1=NW quartz shelf, 2=SE salt basin, 3=SW mossy tarn
    val accentArgb: Int
)

/**
 * Precomputed, chunk-indexed world layout for fast frustum-culled pure 2D rendering.
 * Allocates zero bitmaps and supports arbitrary configured world sizes.
 */
class SandboxWorldData(
    val config: SandboxWorldConfig,
    val chunkCols: Int,
    val chunkRows: Int,
    val zoneRegions: List<SandboxZoneRegion>,
    val microLandmarks: List<SandboxMicroLandmark>,
    val paths: List<SandboxPathSegment>,
    val streamPoints: FloatArray,
    val pois: List<SandboxPoiSpec>,
    val chunks: Array<List<SandboxDecorItem>>,
    val totalDecorCount: Int,
    val trailClues: List<Triple<Float, Float, Float>> // x, y, angleDeg pointing along major routes
) {
    val worldWidth: Float get() = config.worldWidth
    val worldHeight: Float get() = config.worldHeight
    val chunkWidth: Float get() = config.chunkWidth
    val chunkHeight: Float get() = config.chunkHeight

    /** Pre-cached normalized minimap geometry (allocated once per world config, reused every frame). */
    val cachedMinimapZones: List<SandboxMinimapZone> by lazy {
        val w = worldWidth.coerceAtLeast(1f)
        val h = worldHeight.coerceAtLeast(1f)
        zoneRegions.map { zr ->
            SandboxMinimapZone(
                nx = (zr.cx / w).coerceIn(0f, 1f),
                ny = (zr.cy / h).coerceIn(0f, 1f),
                nrx = (zr.rx / w).coerceIn(0f, 1f),
                nry = (zr.ry / h).coerceIn(0f, 1f),
                tintArgb = zr.zone.minimapTintArgb
            )
        }
    }

    val cachedMinimapPaths: List<SandboxMinimapPath> by lazy {
        val w = worldWidth.coerceAtLeast(1f)
        val h = worldHeight.coerceAtLeast(1f)
        paths.map { seg ->
            SandboxMinimapPath(
                nx1 = (seg.x1 / w).coerceIn(0f, 1f),
                ny1 = (seg.y1 / h).coerceIn(0f, 1f),
                nx2 = (seg.x2 / w).coerceIn(0f, 1f),
                ny2 = (seg.y2 / h).coerceIn(0f, 1f),
                isHiddenTrail = seg.isHiddenTrail
            )
        }
    }

    val cachedMinimapMicroLandmarks: List<SandboxMinimapMicroLandmark> by lazy {
        val w = worldWidth.coerceAtLeast(1f)
        val h = worldHeight.coerceAtLeast(1f)
        microLandmarks.map { ml ->
            SandboxMinimapMicroLandmark(
                nx = (ml.x / w).coerceIn(0f, 1f),
                ny = (ml.y / h).coerceIn(0f, 1f),
                accentArgb = ml.accentArgb
            )
        }
    }

    fun chunkIndex(col: Int, row: Int): Int = row * chunkCols + col

    companion object {
        @Volatile
        private var cached: SandboxWorldData? = null

        val DEFAULT_POIS: List<SandboxPoiSpec> = listOf(
            SandboxPoiSpec(
                id = "central_plaza",
                zone = SandboxZoneId.CENTRAL_PLAZA,
                name = "SURVEY PLAZA",
                subtitle = "Central Starting Area",
                nx = 0.50f,
                ny = 0.395f,
                discoverRadius = 155f,
                accentArgb = SandboxZoneId.CENTRAL_PLAZA.accentArgb,
                hintArgb = 0xFF93C5FD.toInt()
            ),
            SandboxPoiSpec(
                id = "northern_landmark",
                zone = SandboxZoneId.NORTHERN_LANDMARK,
                name = "HELIOS ARRAY",
                subtitle = "Northern Landmark",
                nx = 0.50f,
                ny = 0.145f,
                discoverRadius = 230f,
                accentArgb = SandboxZoneId.NORTHERN_LANDMARK.accentArgb,
                hintArgb = 0xFF99F6E4.toInt()
            ),
            SandboxPoiSpec(
                id = "eastern_ruins",
                zone = SandboxZoneId.EASTERN_RUINS,
                name = "SUNSTONE RUINS",
                subtitle = "Eastern Ruins",
                nx = 0.84f,
                ny = 0.485f,
                discoverRadius = 240f,
                accentArgb = SandboxZoneId.EASTERN_RUINS.accentArgb,
                hintArgb = 0xFFFCD34D.toInt()
            ),
            SandboxPoiSpec(
                id = "western_passage",
                zone = SandboxZoneId.WESTERN_PASSAGE,
                name = "MOSSGLEN PASSAGE",
                subtitle = "Western Natural Passage",
                nx = 0.155f,
                ny = 0.495f,
                discoverRadius = 230f,
                accentArgb = SandboxZoneId.WESTERN_PASSAGE.accentArgb,
                hintArgb = 0xFF86EFAC.toInt()
            ),
            SandboxPoiSpec(
                id = "southern_hidden",
                zone = SandboxZoneId.SOUTHERN_HIDDEN,
                name = "SUNKEN SANCTUM",
                subtitle = "Southern Hidden Location",
                nx = 0.515f,
                ny = 0.855f,
                discoverRadius = 215f,
                accentArgb = SandboxZoneId.SOUTHERN_HIDDEN.accentArgb,
                hintArgb = 0xFFC4B5FD.toInt()
            )
        )

        fun getOrBuild(worldWidth: Float, worldHeight: Float, seed: Long = SandboxWorldConfig.DEFAULT_SEED): SandboxWorldData {
            val cur = cached
            if (cur != null && cur.worldWidth == worldWidth && cur.worldHeight == worldHeight && cur.config.seed == seed) {
                return cur
            }
            val built = build(SandboxWorldConfig(worldWidth = worldWidth, worldHeight = worldHeight, seed = seed))
            cached = built
            return built
        }

        fun build(config: SandboxWorldConfig = SandboxWorldConfig()): SandboxWorldData {
            val w = config.worldWidth.coerceAtLeast(1200f)
            val h = config.worldHeight.coerceAtLeast(900f)
            val cw = config.chunkWidth.coerceAtLeast(400f)
            val ch = config.chunkHeight.coerceAtLeast(400f)
            val cols = ((w + cw - 1f) / cw).toInt().coerceAtLeast(1)
            val rows = ((h + ch - 1f) / ch).toInt().coerceAtLeast(1)
            val rng = Random(config.seed)

            val cx = w * 0.50f
            val cy = h * 0.50f
            val scaleX = w / SandboxWorldConfig.DEFAULT_WIDTH
            val scaleY = h / SandboxWorldConfig.DEFAULT_HEIGHT
            val s = min(scaleX, scaleY).coerceAtLeast(0.45f)

            val zoneRegions = listOf(
                SandboxZoneRegion(
                    zone = SandboxZoneId.CENTRAL_PLAZA,
                    cx = cx,
                    cy = cy,
                    rx = 1150f * scaleX,
                    ry = 860f * scaleY,
                    outerColorArgb = 0x2C3F4A56,
                    innerColorArgb = 0x4C465463,
                    accentColorArgb = SandboxZoneId.CENTRAL_PLAZA.accentArgb
                ),
                SandboxZoneRegion(
                    zone = SandboxZoneId.NORTHERN_LANDMARK,
                    cx = w * 0.50f,
                    cy = h * 0.145f,
                    rx = 1950f * scaleX,
                    ry = 1120f * scaleY,
                    outerColorArgb = 0x38283A44,
                    innerColorArgb = 0x5C2C434F,
                    accentColorArgb = SandboxZoneId.NORTHERN_LANDMARK.accentArgb
                ),
                SandboxZoneRegion(
                    zone = SandboxZoneId.EASTERN_RUINS,
                    cx = w * 0.84f,
                    cy = h * 0.485f,
                    rx = 2050f * scaleX,
                    ry = 1620f * scaleY,
                    outerColorArgb = 0x3D5B462D,
                    innerColorArgb = 0x62735634,
                    accentColorArgb = SandboxZoneId.EASTERN_RUINS.accentArgb
                ),
                SandboxZoneRegion(
                    zone = SandboxZoneId.WESTERN_PASSAGE,
                    cx = w * 0.155f,
                    cy = h * 0.495f,
                    rx = 2000f * scaleX,
                    ry = 1750f * scaleY,
                    outerColorArgb = 0x3C2A4535,
                    innerColorArgb = 0x622E503B,
                    accentColorArgb = SandboxZoneId.WESTERN_PASSAGE.accentArgb
                ),
                SandboxZoneRegion(
                    zone = SandboxZoneId.SOUTHERN_HIDDEN,
                    cx = w * 0.515f,
                    cy = h * 0.855f,
                    rx = 1800f * scaleX,
                    ry = 1140f * scaleY,
                    outerColorArgb = 0x4223203A,
                    innerColorArgb = 0x6C2A2449,
                    accentColorArgb = SandboxZoneId.SOUTHERN_HIDDEN.accentArgb
                )
            )

            // Four subtle diagonal secondary landmarks so no quadrant ever feels barren
            val microLandmarks = listOf(
                SandboxMicroLandmark("ne_solar_pylons", w * 0.78f, h * 0.18f, 240f * s, style = 0, accentArgb = 0xFF38BDF8.toInt()),
                SandboxMicroLandmark("nw_quartz_shelf", w * 0.21f, h * 0.19f, 260f * s, style = 1, accentArgb = 0xFFCBD5E1.toInt()),
                SandboxMicroLandmark("se_salt_basin", w * 0.79f, h * 0.82f, 310f * s, style = 2, accentArgb = 0xFFE2D5B5.toInt()),
                SandboxMicroLandmark("sw_mossy_tarn", w * 0.21f, h * 0.81f, 245f * s, style = 3, accentArgb = 0xFF4ADE80.toInt())
            )

            // Intentional leading routes radiating from the Central Plaza toward every major region
            val paths = mutableListOf(
                // North promenade: Spawn -> Origin Spire -> Helios Array
                SandboxPathSegment(cx, cy - 110f * s, w * 0.50f, h * 0.395f, 128f * s, 0xFF495460.toInt(), 0x8064B5F6.toInt()),
                SandboxPathSegment(w * 0.50f, h * 0.395f, w * 0.50f, h * 0.27f, 96f * s, 0xFF444F5B.toInt(), 0x665EEAD4.toInt()),
                SandboxPathSegment(w * 0.50f, h * 0.27f, w * 0.50f, h * 0.145f, 108f * s, 0xFF3E4E5A.toInt(), 0x7A5EEAD4.toInt()),

                // East sandstone causeway (gentle sweeping curve)
                SandboxPathSegment(cx + 120f * s, cy, w * 0.64f, h * 0.46f, 92f * s, 0xFF5A5244.toInt(), 0x68D97706.toInt()),
                SandboxPathSegment(w * 0.64f, h * 0.46f, w * 0.75f, h * 0.50f, 86f * s, 0xFF66533C.toInt(), 0x72F59E0B.toInt()),
                SandboxPathSegment(w * 0.75f, h * 0.50f, w * 0.84f, h * 0.485f, 98f * s, 0xFF70583B.toInt(), 0x80F59E0B.toInt()),

                // West canyon trail
                SandboxPathSegment(cx - 120f * s, cy, w * 0.35f, h * 0.525f, 92f * s, 0xFF434E47.toInt(), 0x664ADE80.toInt()),
                SandboxPathSegment(w * 0.35f, h * 0.525f, w * 0.24f, h * 0.48f, 84f * s, 0xFF3E4F42.toInt(), 0x6C4ADE80.toInt()),
                SandboxPathSegment(w * 0.24f, h * 0.48f, w * 0.155f, h * 0.495f, 94f * s, 0xFF38503E.toInt(), 0x784ADE80.toInt()),

                // South discreet hidden path (broken stepping-stone visual style)
                SandboxPathSegment(cx, cy + 120f * s, w * 0.485f, h * 0.63f, 64f * s, 0xFF3D3D4E.toInt(), 0x4EA78BFA.toInt(), isHiddenTrail = true),
                SandboxPathSegment(w * 0.485f, h * 0.63f, w * 0.535f, h * 0.74f, 58f * s, 0xFF37354A.toInt(), 0x5AA78BFA.toInt(), isHiddenTrail = true),
                SandboxPathSegment(w * 0.535f, h * 0.74f, w * 0.515f, h * 0.855f, 66f * s, 0xFF322E48.toInt(), 0x6EA78BFA.toInt(), isHiddenTrail = true),

                // Subtle outer connector tracks linking quadrants so exploration loops naturally
                SandboxPathSegment(w * 0.50f, h * 0.145f, w * 0.78f, h * 0.18f, 44f * s, 0xFF424B54.toInt(), 0x3638BDF8.toInt(), isHiddenTrail = true),
                SandboxPathSegment(w * 0.78f, h * 0.18f, w * 0.84f, h * 0.485f, 44f * s, 0xFF4F483E.toInt(), 0x36F59E0B.toInt(), isHiddenTrail = true),
                SandboxPathSegment(w * 0.50f, h * 0.145f, w * 0.21f, h * 0.19f, 44f * s, 0xFF3E4A4B.toInt(), 0x36CBD5E1.toInt(), isHiddenTrail = true),
                SandboxPathSegment(w * 0.21f, h * 0.19f, w * 0.155f, h * 0.495f, 44f * s, 0xFF3B4840.toInt(), 0x364ADE80.toInt(), isHiddenTrail = true),
                SandboxPathSegment(w * 0.84f, h * 0.485f, w * 0.79f, h * 0.82f, 44f * s, 0xFF534C44.toInt(), 0x32E2D5B5.toInt(), isHiddenTrail = true),
                SandboxPathSegment(w * 0.79f, h * 0.82f, w * 0.515f, h * 0.855f, 42f * s, 0xFF3E3B4A.toInt(), 0x32A78BFA.toInt(), isHiddenTrail = true),
                SandboxPathSegment(w * 0.155f, h * 0.495f, w * 0.21f, h * 0.81f, 44f * s, 0xFF39463E.toInt(), 0x344ADE80.toInt(), isHiddenTrail = true),
                SandboxPathSegment(w * 0.21f, h * 0.81f, w * 0.515f, h * 0.855f, 42f * s, 0xFF373A49.toInt(), 0x36A78BFA.toInt(), isHiddenTrail = true)
            )

            // Meandering shallow brook across the Western Natural Passage
            val streamPoints = floatArrayOf(
                w * 0.11f, h * 0.04f,
                w * 0.135f, h * 0.19f,
                w * 0.18f, h * 0.34f,
                w * 0.148f, h * 0.495f,
                w * 0.175f, h * 0.65f,
                w * 0.21f, h * 0.81f,
                w * 0.17f, h * 0.96f
            )

            // Directional chevron clues placed subtly near spawn & mid-routes
            val trailClues = listOf(
                Triple(cx, cy - 235f * s, -90f),
                Triple(w * 0.50f, h * 0.30f, -90f),
                Triple(cx + 250f * s, cy - 8f * s, -4f),
                Triple(w * 0.68f, h * 0.476f, 10f),
                Triple(cx - 250f * s, cy + 12f * s, 174f),
                Triple(w * 0.31f, h * 0.508f, 189f),
                Triple(cx - 12f * s, cy + 250f * s, 96f),
                Triple(w * 0.508f, h * 0.685f, 75f)
            )

            // Bucketed deterministic scenery generation
            val buckets = Array(cols * rows) { mutableListOf<SandboxDecorItem>() }
            var totalDecor = 0

            fun insertDecor(item: SandboxDecorItem) {
                val cIdx = (item.x / cw).toInt().coerceIn(0, cols - 1)
                val rIdx = (item.y / ch).toInt().coerceIn(0, rows - 1)
                buckets[rIdx * cols + cIdx].add(item)
                totalDecor++
            }

            fun distToAnyPoi(x: Float, y: Float): Float {
                var best = Float.MAX_VALUE
                for (p in DEFAULT_POIS) {
                    val d = hypot(x - p.nx * w, y - p.ny * h)
                    if (d < best) best = d
                }
                return best
            }

            fun distToPointSegment(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
                val dx = x2 - x1
                val dy = y2 - y1
                val lenSq = dx * dx + dy * dy
                if (lenSq <= 0.001f) return hypot(px - x1, py - y1)
                val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
                return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
            }

            fun nearMainPath(x: Float, y: Float, clearance: Float): Boolean {
                for (p in paths) {
                    if (p.isHiddenTrail) continue
                    if (distToPointSegment(x, y, p.x1, p.y1, p.x2, p.y2) < p.width * 0.5f + clearance) {
                        return true
                    }
                }
                return false
            }

            // 1. Broad natural ground tone ovals across the entire world so nothing looks flat
            val ovalCount = (180 * (w * h) / (SandboxWorldConfig.DEFAULT_WIDTH * SandboxWorldConfig.DEFAULT_HEIGHT))
                .toInt().coerceIn(60, 260)
            repeat(ovalCount) {
                val ox = 140f + rng.nextFloat() * (w - 280f)
                val oy = 140f + rng.nextFloat() * (h - 280f)
                val nx = ox / w
                val ny = oy / h
                val (colA, colB) = when {
                    ny < 0.30f -> 0x242A3E4A to 0x1A67E8F9
                    nx > 0.66f -> 0x28634B2D to 0x1AD99D4E
                    nx < 0.34f -> 0x26294832 to 0x1A529B67
                    ny > 0.70f -> 0x2A231E3A to 0x1A8B5CF6
                    else -> 0x1E262E37 to 0x1A5C6B7C
                }
                insertDecor(
                    SandboxDecorItem(
                        kind = SandboxDecorKind.GROUND_OVAL,
                        x = ox,
                        y = oy,
                        rx = (130f + rng.nextFloat() * 240f) * s,
                        ry = (75f + rng.nextFloat() * 145f) * s,
                        rotationDeg = rng.nextFloat() * 180f,
                        colorArgb = if (rng.nextBoolean()) colA else colB,
                        secondaryArgb = 0,
                        minPresetOrdinal = if (it % 2 == 0) 0 else 1,
                        swayPhase = 0f
                    )
                )
            }

            // 2. Deliberate Northern Landmark props: solar panel flank arrays + pale ridge stones
            val northX = w * 0.50f
            val northY = h * 0.145f
            for (side in listOf(-1f, 1f)) {
                for (row in 0..1) {
                    val px = northX + side * (360f + row * 120f) * s
                    val py = northY + (-70f + row * 150f) * s
                    insertDecor(
                        SandboxDecorItem(
                            kind = SandboxDecorKind.SOLAR_PANEL_PROP,
                            x = px,
                            y = py,
                            rx = 66f * s,
                            ry = 34f * s,
                            rotationDeg = side * 12f,
                            colorArgb = 0xFF1E3A5F.toInt(),
                            secondaryArgb = 0xFF5EEAD4.toInt(),
                            minPresetOrdinal = 0,
                            swayPhase = 0f
                        )
                    )
                }
            }
            repeat(34) {
                val ang = rng.nextFloat() * (PI * 2.0).toFloat()
                val rad = (290f + rng.nextFloat() * 760f) * s
                val rx = (northX + cos(ang) * rad).coerceIn(160f, w - 160f)
                val ry = (northY + sin(ang) * rad * 0.68f).coerceIn(140f, h * 0.34f)
                if (!nearMainPath(rx, ry, 28f)) {
                    insertDecor(
                        SandboxDecorItem(
                            kind = SandboxDecorKind.ROCK_SLATE,
                            x = rx,
                            y = ry,
                            rx = (20f + rng.nextFloat() * 34f) * s,
                            ry = (15f + rng.nextFloat() * 24f) * s,
                            rotationDeg = rng.nextFloat() * 360f,
                            colorArgb = 0xFF475569.toInt(),
                            secondaryArgb = 0xFF94A3B8.toInt(),
                            minPresetOrdinal = if (it < 14) 0 else 1,
                            swayPhase = 0f
                        )
                    )
                }
            }

            // 3. Deliberate Eastern Ruins masonry: broken courtyard walls, flagstones, fallen pillars
            val eastX = w * 0.84f
            val eastY = h * 0.485f
            val ruinWallAngles = floatArrayOf(-145f, -55f, -15f, 38f, 118f, 165f)
            ruinWallAngles.forEachIndexed { idx, deg ->
                val rad = deg * (PI / 180.0)
                val dist = (265f + (idx % 2) * 140f) * s
                insertDecor(
                    SandboxDecorItem(
                        kind = SandboxDecorKind.RUIN_WALL_LOW,
                        x = eastX + cos(rad).toFloat() * dist,
                        y = eastY + sin(rad).toFloat() * dist,
                        rx = (64f + (idx % 3) * 24f) * s,
                        ry = 14f * s,
                        rotationDeg = deg + 90f,
                        colorArgb = 0xFF8C6D46.toInt(),
                        secondaryArgb = 0xFFD6B98C.toInt(),
                        minPresetOrdinal = 0,
                        swayPhase = 0f
                    )
                )
            }
            repeat(18) { idx ->
                val ang = (idx / 18f) * (PI * 2.0).toFloat() + rng.nextFloat() * 0.25f
                val dist = (180f + rng.nextFloat() * 680f) * s
                val px = (eastX + cos(ang) * dist).coerceIn(w * 0.65f, w - 180f)
                val py = (eastY + sin(ang) * dist).coerceIn(220f, h - 220f)
                insertDecor(
                    SandboxDecorItem(
                        kind = if (idx % 3 == 0) SandboxDecorKind.FALL_PILLAR else SandboxDecorKind.FLAGSTONE,
                        x = px,
                        y = py,
                        rx = (if (idx % 3 == 0) 42f else 28f + rng.nextFloat() * 24f) * s,
                        ry = (if (idx % 3 == 0) 13f else 18f + rng.nextFloat() * 14f) * s,
                        rotationDeg = rng.nextFloat() * 360f,
                        colorArgb = if (idx % 2 == 0) 0xFF7D6242.toInt() else 0xFF9A7B56.toInt(),
                        secondaryArgb = 0xFFE2CFA9.toInt(),
                        minPresetOrdinal = if (idx < 8) 0 else 1,
                        swayPhase = 0f
                    )
                )
            }
            repeat(42) {
                val px = w * 0.66f + rng.nextFloat() * (w * 0.31f)
                val py = h * 0.16f + rng.nextFloat() * (h * 0.68f)
                if (!nearMainPath(px, py, 24f) && distToAnyPoi(px, py) > 170f * s) {
                    insertDecor(
                        SandboxDecorItem(
                            kind = if (rng.nextFloat() < 0.62f) SandboxDecorKind.SHRUB_DRY else SandboxDecorKind.ROCK_SANDSTONE,
                            x = px,
                            y = py,
                            rx = (16f + rng.nextFloat() * 22f) * s,
                            ry = (13f + rng.nextFloat() * 18f) * s,
                            rotationDeg = rng.nextFloat() * 360f,
                            colorArgb = 0xFF7A633C.toInt(),
                            secondaryArgb = 0xFFB8965F.toInt(),
                            minPresetOrdinal = if (it < 16) 1 else 2,
                            swayPhase = rng.nextFloat() * 6.28f
                        )
                    )
                }
            }

            // 4. Deliberate Western Natural Passage flora, boulders & waterside reeds
            val westX = w * 0.155f
            val westY = h * 0.495f
            repeat(92) {
                val px = 140f + rng.nextFloat() * (w * 0.33f)
                val py = 160f + rng.nextFloat() * (h - 320f)
                if (nearMainPath(px, py, 44f) || distToAnyPoi(px, py) < 165f * s) return@repeat
                val roll = rng.nextFloat()
                val kind = when {
                    roll < 0.48f -> SandboxDecorKind.SHRUB_GREEN
                    roll < 0.72f -> SandboxDecorKind.GRASS_TUFT
                    roll < 0.88f -> SandboxDecorKind.ROCK_SLATE
                    else -> SandboxDecorKind.REED_CLUSTER
                }
                insertDecor(
                    SandboxDecorItem(
                        kind = kind,
                        x = px,
                        y = py,
                        rx = (18f + rng.nextFloat() * 26f) * s,
                        ry = (15f + rng.nextFloat() * 22f) * s,
                        rotationDeg = rng.nextFloat() * 360f,
                        colorArgb = when (kind) {
                            SandboxDecorKind.SHRUB_GREEN -> if (rng.nextBoolean()) 0xFF2D5E40.toInt() else 0xFF39704A.toInt()
                            SandboxDecorKind.GRASS_TUFT -> 0xFF4D7C4D.toInt()
                            SandboxDecorKind.REED_CLUSTER -> 0xFF3A7D5C.toInt()
                            else -> 0xFF4B5563.toInt()
                        },
                        secondaryArgb = 0xFF86EFAC.toInt(),
                        minPresetOrdinal = if (it < 28) 0 else if (it < 64) 1 else 2,
                        swayPhase = rng.nextFloat() * 6.28f
                    )
                )
            }
            // Deliberate framing boulders beside Western Crossing (generous open corridor!)
            val boulderOffsets = listOf(
                -210f to -180f, 195f to -170f, -245f to 160f, 210f to 175f,
                -330f to -40f, 340f to 55f
            )
            for ((bx, by) in boulderOffsets) {
                insertDecor(
                    SandboxDecorItem(
                        kind = SandboxDecorKind.ROCK_SLATE,
                        x = westX + bx * s,
                        y = westY + by * s,
                        rx = 34f * s,
                        ry = 24f * s,
                        rotationDeg = rng.nextFloat() * 360f,
                        colorArgb = 0xFF3E4C52.toInt(),
                        secondaryArgb = 0xFF64748B.toInt(),
                        minPresetOrdinal = 0,
                        swayPhase = 0f
                    )
                )
            }

            // 5. Southern Hidden Location crystals, basalt stones & discreet waystones
            val southX = w * 0.515f
            val southY = h * 0.855f
            for (i in 0 until 8) {
                val ang = (i / 8f) * (PI * 2.0).toFloat() + 0.2f
                val dist = (225f + (i % 2) * 85f) * s
                insertDecor(
                    SandboxDecorItem(
                        kind = SandboxDecorKind.CRYSTAL_SHARD,
                        x = southX + cos(ang) * dist,
                        y = southY + sin(ang) * dist * 0.82f,
                        rx = (16f + (i % 3) * 6f) * s,
                        ry = (10f + (i % 2) * 5f) * s,
                        rotationDeg = (ang * 180f / PI.toFloat()) + 22f,
                        colorArgb = if (i % 2 == 0) 0xFF7C3AED.toInt() else 0xFF0EA5E9.toInt(),
                        secondaryArgb = 0xFFC4B5FD.toInt(),
                        minPresetOrdinal = 0,
                        swayPhase = i * 0.7f
                    )
                )
            }
            repeat(28) {
                val ang = rng.nextFloat() * (PI * 2.0).toFloat()
                val rad = (240f + rng.nextFloat() * 680f) * s
                val px = (southX + cos(ang) * rad).coerceIn(w * 0.25f, w * 0.78f)
                val py = (southY + sin(ang) * rad * 0.65f).coerceIn(h * 0.68f, h - 140f)
                if (!nearMainPath(px, py, 24f)) {
                    insertDecor(
                        SandboxDecorItem(
                            kind = SandboxDecorKind.ROCK_SLATE,
                            x = px,
                            y = py,
                            rx = (18f + rng.nextFloat() * 24f) * s,
                            ry = (14f + rng.nextFloat() * 20f) * s,
                            rotationDeg = rng.nextFloat() * 360f,
                            colorArgb = 0xFF2D2A3F.toInt(),
                            secondaryArgb = 0xFF6366F1.toInt(),
                            minPresetOrdinal = if (it < 10) 1 else 2,
                            swayPhase = 0f
                        )
                    )
                }
            }

            // 6. Sparse waystone markers & salt-basin cracks across connecting open areas
            for (p in paths) {
                val steps = if (p.isHiddenTrail) 4 else 3
                for (i in 1 until steps) {
                    val t = i.toFloat() / steps
                    val wx = p.x1 + (p.x2 - p.x1) * t
                    val wy = p.y1 + (p.y2 - p.y1) * t
                    val angle = kotlin.math.atan2(p.y2 - p.y1, p.x2 - p.x1)
                    val nx = -sin(angle)
                    val ny = cos(angle)
                    val offset = (if (i % 2 == 0) 1f else -1f) * (p.width * 0.5f + 34f * s)
                    insertDecor(
                        SandboxDecorItem(
                            kind = SandboxDecorKind.WAYSTONE_MARKER,
                            x = wx + nx * offset,
                            y = wy + ny * offset,
                            rx = 11f * s,
                            ry = 11f * s,
                            rotationDeg = (angle * 180f / PI.toFloat()),
                            colorArgb = 0xFF475569.toInt(),
                            secondaryArgb = p.edgeArgb,
                            minPresetOrdinal = 0,
                            swayPhase = i * 1.1f
                        )
                    )
                }
            }
            // Dry Salt Basin hex cracks in SE
            val saltX = w * 0.79f
            val saltY = h * 0.82f
            repeat(18) {
                val ang = rng.nextFloat() * (PI * 2.0).toFloat()
                val dist = rng.nextFloat() * 290f * s
                insertDecor(
                    SandboxDecorItem(
                        kind = SandboxDecorKind.SALT_CRACK_HEX,
                        x = saltX + cos(ang) * dist,
                        y = saltY + sin(ang) * dist * 0.8f,
                        rx = (38f + rng.nextFloat() * 34f) * s,
                        ry = (34f + rng.nextFloat() * 30f) * s,
                        rotationDeg = rng.nextFloat() * 60f,
                        colorArgb = 0x38E2D5B5,
                        secondaryArgb = 0x268C7B60,
                        minPresetOrdinal = 1,
                        swayPhase = 0f
                    )
                )
            }

            // 7. Fine gravel clusters & sparse grass tufts filling visual texture gently across all chunks
            val gravelCount = (210 * (w * h) / (SandboxWorldConfig.DEFAULT_WIDTH * SandboxWorldConfig.DEFAULT_HEIGHT))
                .toInt().coerceIn(60, 280)
            repeat(gravelCount) {
                val gx = 160f + rng.nextFloat() * (w - 320f)
                val gy = 160f + rng.nextFloat() * (h - 320f)
                if (distToAnyPoi(gx, gy) < 120f * s) return@repeat
                val isWest = gx < w * 0.35f
                val isEast = gx > w * 0.65f
                insertDecor(
                    SandboxDecorItem(
                        kind = if (isWest && rng.nextFloat() < 0.55f) SandboxDecorKind.GRASS_TUFT else SandboxDecorKind.GRAVEL_CLUSTER,
                        x = gx,
                        y = gy,
                        rx = (16f + rng.nextFloat() * 18f) * s,
                        ry = (14f + rng.nextFloat() * 16f) * s,
                        rotationDeg = rng.nextFloat() * 360f,
                        colorArgb = when {
                            isWest -> 0x5A3F6E4A
                            isEast -> 0x58A6895E
                            else -> 0x487A8B9C
                        },
                        secondaryArgb = 0x36FFFFFF,
                        minPresetOrdinal = if (it % 2 == 0) 1 else 2,
                        swayPhase = rng.nextFloat() * 6.28f
                    )
                )
            }

            return SandboxWorldData(
                config = config,
                chunkCols = cols,
                chunkRows = rows,
                zoneRegions = zoneRegions,
                microLandmarks = microLandmarks,
                paths = paths,
                streamPoints = streamPoints,
                pois = DEFAULT_POIS,
                chunks = Array(buckets.size) { buckets[it] },
                totalDecorCount = totalDecor,
                trailClues = trailClues
            )
        }
    }
}

/**
 * Lightweight session-only exploration tracker for the Sandbox Lab.
 * Never mutates cloud or local save files and allows discovery in any order.
 */
class SandboxExplorationState(
    val worldData: SandboxWorldData
) {
    val pois: List<SandboxPoiRuntime> = worldData.pois.map { spec ->
        SandboxPoiRuntime(
            spec = spec,
            x = spec.nx * worldData.worldWidth,
            y = spec.ny * worldData.worldHeight
        )
    }

    private val discoveredIds = LinkedHashSet<String>()
    private var toastTitle: String? = null
    private var toastSubtitle: String? = null
    private var toastAccentArgb: Int = SandboxZoneId.CENTRAL_PLAZA.accentArgb
    private var toastTimer: Float = 0f
    private var lastToastDuration: Float = 3.2f
    private var currentAreaName: String = "OPEN FRONTIER"

    val discoveredCount: Int get() = discoveredIds.size
    val totalCount: Int get() = pois.size
    val allDiscovered: Boolean get() = discoveredIds.size >= pois.size
    val activeToastTitle: String? get() = toastTitle
    val activeToastTimer: Float get() = toastTimer
    val activeAreaName: String get() = currentAreaName

    fun isDiscovered(id: String): Boolean = discoveredIds.contains(id)

    /**
     * Checks proximity to any undiscovered POI (any order), updates fade timers,
     * and resolves the player's current named area for lightweight HUD orientation.
     * Returns newly discovered POIs during this step.
     */
    fun update(playerX: Float, playerY: Float, dt: Float): List<SandboxPoiRuntime> {
        if (toastTimer > 0f) {
            toastTimer = max(0f, toastTimer - dt)
            if (toastTimer <= 0f) {
                toastTitle = null
                toastSubtitle = null
            }
        }

        // Resolve nearest named zone for subtle HUD context
        var nearestZone = worldData.zoneRegions.first().zone
        var nearestNormDist = Float.MAX_VALUE
        for (zr in worldData.zoneRegions) {
            val dx = (playerX - zr.cx) / zr.rx.coerceAtLeast(1f)
            val dy = (playerY - zr.cy) / zr.ry.coerceAtLeast(1f)
            val nd = dx * dx + dy * dy
            if (nd < nearestNormDist) {
                nearestNormDist = nd
                nearestZone = zr.zone
            }
        }
        currentAreaName = if (nearestNormDist <= 1.25f) nearestZone.displayName else "OPEN FRONTIER"

        var newlyDiscovered: MutableList<SandboxPoiRuntime>? = null
        for (poi in pois) {
            if (poi.discovered) {
                if (poi.discoverAnim < 1f) {
                    poi.discoverAnim = min(1f, poi.discoverAnim + dt * 2.2f)
                }
                continue
            }
            val dist = hypot(playerX - poi.x, playerY - poi.y)
            if (dist <= poi.spec.discoverRadius) {
                poi.discovered = true
                poi.discoverAnim = 0.01f
                discoveredIds.add(poi.spec.id)
                poi.discoveredOrder = discoveredIds.size
                toastTitle = poi.spec.name
                toastSubtitle = "${poi.spec.subtitle.uppercase()} • ${discoveredIds.size}/${pois.size} DISCOVERED"
                toastAccentArgb = poi.spec.accentArgb
                toastTimer = lastToastDuration
                if (newlyDiscovered == null) newlyDiscovered = mutableListOf()
                newlyDiscovered.add(poi)
            }
        }
        return newlyDiscovered ?: emptyList()
    }

    fun toHudSnapshot(): SandboxExplorationHud {
        val w = worldData.worldWidth.coerceAtLeast(1f)
        val h = worldData.worldHeight.coerceAtLeast(1f)
        val alpha = when {
            toastTimer <= 0f -> 0f
            toastTimer < 0.7f -> (toastTimer / 0.7f).coerceIn(0f, 1f)
            toastTimer > lastToastDuration - 0.35f -> ((lastToastDuration - toastTimer) / 0.35f).coerceIn(0f, 1f)
            else -> 1f
        }
        return SandboxExplorationHud(
            pois = pois.map { p ->
                SandboxPoiBlip(
                    id = p.spec.id,
                    name = p.spec.name,
                    nx = (p.x / w).coerceIn(0f, 1f),
                    ny = (p.y / h).coerceIn(0f, 1f),
                    discovered = p.discovered,
                    accentArgb = p.spec.accentArgb,
                    subtitle = p.spec.subtitle
                )
            },
            zones = worldData.cachedMinimapZones,
            paths = worldData.cachedMinimapPaths,
            microLandmarks = worldData.cachedMinimapMicroLandmarks,
            discoveredCount = discoveredIds.size,
            totalCount = pois.size,
            currentAreaName = currentAreaName,
            toastTitle = toastTitle,
            toastSubtitle = toastSubtitle,
            toastAccentArgb = toastAccentArgb,
            toastAlpha = alpha
        )
    }
}

@Immutable
data class SandboxPoiBlip(
    val id: String,
    val name: String,
    val nx: Float,
    val ny: Float,
    val discovered: Boolean,
    val accentArgb: Int,
    val subtitle: String = ""
)

@Immutable
data class SandboxMinimapZone(
    val nx: Float,
    val ny: Float,
    val nrx: Float,
    val nry: Float,
    val tintArgb: Int
)

@Immutable
data class SandboxMinimapPath(
    val nx1: Float,
    val ny1: Float,
    val nx2: Float,
    val ny2: Float,
    val isHiddenTrail: Boolean = false
)

@Immutable
data class SandboxMinimapMicroLandmark(
    val nx: Float,
    val ny: Float,
    val accentArgb: Int
)

@Immutable
data class SandboxExplorationHud(
    val pois: List<SandboxPoiBlip>,
    val zones: List<SandboxMinimapZone>,
    val paths: List<SandboxMinimapPath>,
    val discoveredCount: Int,
    val totalCount: Int,
    val currentAreaName: String,
    val toastTitle: String? = null,
    val toastSubtitle: String? = null,
    val toastAccentArgb: Int = 0xFF64B5F6.toInt(),
    val toastAlpha: Float = 0f,
    val microLandmarks: List<SandboxMinimapMicroLandmark> = emptyList()
)
