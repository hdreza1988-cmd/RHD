package com.example.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.LightingColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Shader
import androidx.annotation.DrawableRes
import com.example.R

/**
 * Metadata describing the bundled photorealistic orthographic top-down texture asset
 * assigned to each campaign biome and shared architectural material surface.
 */
data class BattlefieldTextureSpec(
    val key: String,
    @DrawableRes val resId: Int,
    val worldTileSize: Float,
    val fallbackArgb: Int,
    val tintMultiplyArgb: Int? = null
)

/**
 * Reusable material & bitmap-shader atlas for the true 90-degree top-down renderer.
 *
 * Every chapter uses its own dedicated photorealistic seamless ground texture decoded
 * into a bounded [AdaptiveHybridCache] (never loading unused chapters needlessly under
 * memory pressure). Shared architectural surfaces (asphalt roads, concrete pads, bunker
 * roofs, corrugated containers, timber crates, burlap sandbags) are cached once and
 * reused across all 150 stages with zero per-frame bitmap allocations.
 */
class BattlefieldTextures(
    private val context: Context?,
    private val tileSampleSize: Int = 2,
    val sandPaint: Paint,
    val roadVerticalPaint: Paint,
    val roadHorizontalPaint: Paint,
    val concretePaint: Paint,
    val bunkerRoofPaint: Paint,
    val corrugatedOlivePaint: Paint,
    val corrugatedRustPaint: Paint,
    val corrugatedSteelPaint: Paint,
    val woodCratePaint: Paint,
    val sandbagPaint: Paint,
    val rockWallPaint: Paint,
    private val preloadedGrounds: Map<StageMapTheme, Bitmap> = emptyMap()
) {
    internal val appContext: Context? = context?.applicationContext ?: context
    private val chapterGroundCache = AdaptiveHybridCache<StageMapTheme, Paint>(
        maxEntries = 4,
        maxWeightBytes = 4L * ESTIMATED_GROUND_BYTES + 128L * 1024L
    )

    private val floorZoneCache = AdaptiveHybridCache<RoomFloorKind, Paint>(
        maxEntries = 5,
        maxWeightBytes = 5L * ESTIMATED_FLOOR_BYTES + 128L * 1024L
    )

    private val wallMaterialCache = AdaptiveHybridCache<ObstacleStyle, Paint>(
        maxEntries = 5,
        maxWeightBytes = 5L * ESTIMATED_FLOOR_BYTES + 128L * 1024L
    )

    private val roofMaterialCache = AdaptiveHybridCache<ObstacleStyle, Paint>(
        maxEntries = 5,
        maxWeightBytes = 5L * ESTIMATED_FLOOR_BYTES + 128L * 1024L
    )

    @Volatile
    private var activeTheme: StageMapTheme = StageMapTheme.DESERT_MILITARY
    @Volatile
    private var activeFloorKind: RoomFloorKind = RoomFloorKind.CONCRETE_BUNKER

    fun setActiveBiome(theme: StageMapTheme, floorKind: RoomFloorKind) {
        val prevTheme = activeTheme
        val prevFloor = activeFloorKind
        activeTheme = theme
        activeFloorKind = floorKind
        if (prevTheme != theme) {
            chapterGroundCache.unpin(prevTheme)
            chapterGroundCache.updateRelevance(prevTheme, relevance = 0.25f, priority = CachePriority.LOW)
        }
        chapterGroundCache.pin(theme)
        chapterGroundCache.updateRelevance(theme, relevance = 1.0f, priority = CachePriority.CRITICAL)

        if (prevFloor != floorKind) {
            floorZoneCache.unpin(prevFloor)
            floorZoneCache.updateRelevance(prevFloor, relevance = 0.30f, priority = CachePriority.LOW)
        }
        floorZoneCache.pin(floorKind)
        floorZoneCache.updateRelevance(floorKind, relevance = 1.0f, priority = CachePriority.HIGH)
    }

    fun trimForMemoryPressure(level: MemoryPressureLevel) {
        chapterGroundCache.trimForMemoryPressure(level)
        floorZoneCache.trimForMemoryPressure(level)
        wallMaterialCache.trimForMemoryPressure(level)
        roofMaterialCache.trimForMemoryPressure(level)
        if (level == MemoryPressureLevel.CRITICAL && activeTheme != StageMapTheme.DESERT_MILITARY) {
            Stage1EnvironmentTextures.clearCache()
        }
    }

    fun unpinAll() {
        chapterGroundCache.unpinAll()
        floorZoneCache.unpinAll()
        wallMaterialCache.unpinAll()
        roofMaterialCache.unpinAll()
    }

    fun groundCacheStats(): HybridCacheStats = chapterGroundCache.stats()
    fun floorCacheStats(): HybridCacheStats = floorZoneCache.stats()

    fun groundPaintFor(theme: StageMapTheme): Paint {
        if (theme == StageMapTheme.DESERT_MILITARY) return sandPaint
        chapterGroundCache.get(theme)?.let { return it }
        synchronized(this) {
            chapterGroundCache.get(theme)?.let { return it }
            val spec = BattlefieldTextureCache.groundSpecFor(theme)
            val bmp = preloadedGrounds[theme] ?: decodeResourceTile(context, spec.resId, spec.fallbackArgb, tileSampleSize)
            val created = buildTiledPaint(
                bmp = bmp,
                worldTileSize = spec.worldTileSize,
                multiplyColor = spec.tintMultiplyArgb
            )
            val isActive = theme == activeTheme
            chapterGroundCache.put(
                key = theme,
                value = created,
                weightBytes = (bmp.byteCount.toLong()).coerceAtLeast(64L * 1024L),
                priority = if (isActive) CachePriority.CRITICAL else CachePriority.NORMAL,
                relevance = if (isActive) 1.0f else 0.55f,
                pinned = isActive
            )
            return created
        }
    }

    fun floorPaintFor(kind: RoomFloorKind): Paint {
        floorZoneCache.get(kind)?.let { return it }
        synchronized(this) {
            floorZoneCache.get(kind)?.let { return it }
            val spec = BattlefieldTextureCache.floorSpecFor(kind)
            val bmp = decodeResourceTile(context, spec.resId, spec.fallbackArgb, tileSampleSize)
            val created = buildTiledPaint(
                bmp = bmp,
                worldTileSize = spec.worldTileSize,
                multiplyColor = spec.tintMultiplyArgb
            )
            val isActive = kind == activeFloorKind
            floorZoneCache.put(
                key = kind,
                value = created,
                weightBytes = (bmp.byteCount.toLong()).coerceAtLeast(32L * 1024L),
                priority = if (isActive) CachePriority.HIGH else CachePriority.NORMAL,
                relevance = if (isActive) 1.0f else 0.5f,
                pinned = isActive
            )
            return created
        }
    }

    fun wallPaintFor(style: ObstacleStyle): Paint {
        wallMaterialCache.get(style)?.let { return it }
        synchronized(this) {
            wallMaterialCache.get(style)?.let { return it }
            val spec = BattlefieldTextureCache.wallSpecFor(style)
            val bmp = decodeResourceTile(context, spec.resId, spec.fallbackArgb, tileSampleSize)
            val created = buildTiledPaint(
                bmp = bmp,
                worldTileSize = spec.worldTileSize,
                multiplyColor = spec.tintMultiplyArgb
            )
            wallMaterialCache.put(
                key = style,
                value = created,
                weightBytes = (bmp.byteCount.toLong()).coerceAtLeast(32L * 1024L),
                priority = CachePriority.NORMAL,
                relevance = 0.7f,
                pinned = false
            )
            return created
        }
    }

    fun roofPaintFor(style: ObstacleStyle): Paint {
        roofMaterialCache.get(style)?.let { return it }
        synchronized(this) {
            roofMaterialCache.get(style)?.let { return it }
            val spec = BattlefieldTextureCache.roofSpecFor(style)
            val bmp = decodeResourceTile(context, spec.resId, spec.fallbackArgb, tileSampleSize)
            val created = buildTiledPaint(
                bmp = bmp,
                worldTileSize = spec.worldTileSize,
                multiplyColor = spec.tintMultiplyArgb
            )
            roofMaterialCache.put(
                key = style,
                value = created,
                weightBytes = (bmp.byteCount.toLong()).coerceAtLeast(32L * 1024L),
                priority = CachePriority.NORMAL,
                relevance = 0.75f,
                pinned = false
            )
            return created
        }
    }

    companion object {
        const val ESTIMATED_GROUND_BYTES = 512L * 512L * 4L
        const val ESTIMATED_FLOOR_BYTES = 512L * 512L * 4L

        fun buildTiledPaint(
            bmp: Bitmap,
            worldTileSize: Float,
            rotateDeg: Float = 0f,
            translateX: Float = 0f,
            translateY: Float = 0f,
            multiplyColor: Int? = null
        ): Paint {
            val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
                val m = Matrix()
                val scale = worldTileSize / bmp.width.coerceAtLeast(1).toFloat()
                if (rotateDeg != 0f) m.setRotate(rotateDeg)
                m.postScale(scale, scale)
                if (translateX != 0f || translateY != 0f) m.postTranslate(translateX, translateY)
                setLocalMatrix(m)
            }
            return Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
                this.shader = shader
                if (multiplyColor != null) {
                    this.colorFilter = PorterDuffColorFilter(multiplyColor, PorterDuff.Mode.MULTIPLY)
                }
            }
        }

        fun buildTintedContainerPaint(bmp: Bitmap, worldTileSize: Float, rgbMul: Int, add: Int = 0): Paint {
            val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
                val m = Matrix()
                val s = worldTileSize / bmp.width.coerceAtLeast(1).toFloat()
                m.setScale(s, s)
                setLocalMatrix(m)
            }
            return Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
                this.shader = shader
                this.colorFilter = LightingColorFilter(rgbMul, add)
            }
        }

        internal fun decodeResourceTile(
            context: Context?,
            @DrawableRes resId: Int,
            fallbackColor: Int,
            sampleSize: Int
        ): Bitmap {
            if (context != null) {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize.coerceAtLeast(1)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = runCatching {
                    BitmapFactory.decodeResource(context.resources, resId, opts)
                }.getOrNull()
                if (decoded != null) return decoded
            }
            return Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
                eraseColor(fallbackColor)
            }
        }
    }
}

object BattlefieldTextureCache {
    @Volatile
    private var cached: BattlefieldTextures? = null

    fun groundSpecFor(theme: StageMapTheme): BattlefieldTextureSpec = when (theme) {
        StageMapTheme.SANDBOX_NEUTRAL -> BattlefieldTextureSpec(
            key = "ground_sandbox_neutral",
            resId = R.drawable.img_desert_ground_1797702981874,
            worldTileSize = 512f,
            fallbackArgb = 0xFF343B44.toInt(),
            tintMultiplyArgb = 0xFF8C97A4.toInt()
        )
        StageMapTheme.DESERT_MILITARY -> BattlefieldTextureSpec(
            key = "ground_desert_military",
            resId = R.drawable.img_desert_ground_1797702981874,
            worldTileSize = 512f,
            fallbackArgb = 0xFF6B5944.toInt(),
            tintMultiplyArgb = 0xFFD9C9B2.toInt()
        )
        StageMapTheme.ALIEN_JUNGLE -> BattlefieldTextureSpec(
            key = "ground_alien_jungle",
            resId = R.drawable.img_tex_alien_jungle_1798024714931,
            worldTileSize = 460f,
            fallbackArgb = 0xFF16261D.toInt()
        )
        StageMapTheme.INDUSTRIAL_COMPLEX -> BattlefieldTextureSpec(
            key = "ground_industrial_metal",
            resId = R.drawable.img_tex_industrial_metal_1798024716388,
            worldTileSize = 420f,
            fallbackArgb = 0xFF262321.toInt()
        )
        StageMapTheme.ARCTIC_RESEARCH -> BattlefieldTextureSpec(
            key = "ground_arctic_ice",
            resId = R.drawable.img_tex_arctic_ice_1798024715472,
            worldTileSize = 480f,
            fallbackArgb = 0xFF687E8F.toInt()
        )
        StageMapTheme.RUINED_CITY -> BattlefieldTextureSpec(
            key = "ground_ruined_city",
            resId = R.drawable.img_tex_ruined_city_1798024728389,
            worldTileSize = 440f,
            fallbackArgb = 0xFF33312E.toInt()
        )
        StageMapTheme.SECRET_LABORATORY -> BattlefieldTextureSpec(
            key = "ground_scifi_lab",
            resId = R.drawable.img_tex_scifi_lab_1798024716470,
            worldTileSize = 420f,
            fallbackArgb = 0xFF19242D.toInt()
        )
        StageMapTheme.DESERT_FRONTIER -> BattlefieldTextureSpec(
            key = "ground_canyon_rock",
            resId = R.drawable.img_tex_canyon_rock_1798024729715,
            worldTileSize = 480f,
            fallbackArgb = 0xFF5E3B28.toInt()
        )
        StageMapTheme.MOUNTAIN_FORTRESS -> BattlefieldTextureSpec(
            key = "ground_mountain_stone",
            resId = R.drawable.img_tex_mountain_stone_1798024729807,
            worldTileSize = 420f,
            fallbackArgb = 0xFF2A313B.toInt()
        )
        StageMapTheme.ALIEN_DOMINION -> BattlefieldTextureSpec(
            key = "ground_alien_dominion",
            resId = R.drawable.img_tex_alien_dominion_1798024730019,
            worldTileSize = 480f,
            fallbackArgb = 0xFF161326.toInt()
        )
        StageMapTheme.ALIEN_MOTHERSHIP -> BattlefieldTextureSpec(
            key = "ground_alien_bio",
            resId = R.drawable.img_tex_alien_bio_1798024717426,
            worldTileSize = 440f,
            fallbackArgb = 0xFF140F1A.toInt()
        )
    }

    fun floorSpecFor(kind: RoomFloorKind): BattlefieldTextureSpec = when (kind) {
        RoomFloorKind.CONCRETE_BUNKER -> BattlefieldTextureSpec(
            key = "floor_concrete_bunker",
            resId = R.drawable.img_concrete_pad_1797702998311,
            worldTileSize = 260f,
            fallbackArgb = 0xFF3E3B36.toInt(),
            tintMultiplyArgb = 0xFFB8B2A8.toInt()
        )
        RoomFloorKind.STEEL_GRATING -> BattlefieldTextureSpec(
            key = "floor_steel_grating",
            resId = R.drawable.img_tex_industrial_metal_1798024716388,
            worldTileSize = 280f,
            fallbackArgb = 0xFF23272C.toInt(),
            tintMultiplyArgb = 0xFFD0D5DC.toInt()
        )
        RoomFloorKind.TILED_LAB -> BattlefieldTextureSpec(
            key = "floor_tiled_lab",
            resId = R.drawable.img_tex_scifi_lab_1798024716470,
            worldTileSize = 260f,
            fallbackArgb = 0xFF23333E.toInt()
        )
        RoomFloorKind.ASPHALT_DECK -> BattlefieldTextureSpec(
            key = "floor_asphalt_deck",
            resId = R.drawable.img_asphalt_road_1797702997862,
            worldTileSize = 280f,
            fallbackArgb = 0xFF2A2B2E.toInt()
        )
        RoomFloorKind.FROZEN_ICE -> BattlefieldTextureSpec(
            key = "floor_frozen_ice",
            resId = R.drawable.img_tex_arctic_ice_1798024715472,
            worldTileSize = 300f,
            fallbackArgb = 0xFF394F61.toInt(),
            tintMultiplyArgb = 0xFFBFD4E6.toInt()
        )
        RoomFloorKind.OBSIDIAN_COURT -> BattlefieldTextureSpec(
            key = "floor_obsidian_court",
            resId = R.drawable.img_tex_alien_dominion_1798024730019,
            worldTileSize = 300f,
            fallbackArgb = 0xFF1A162D.toInt()
        )
        RoomFloorKind.BIO_STEEL -> BattlefieldTextureSpec(
            key = "floor_bio_steel",
            resId = R.drawable.img_tex_alien_bio_1798024717426,
            worldTileSize = 280f,
            fallbackArgb = 0xFF211624.toInt()
        )
        RoomFloorKind.MOSS_CANOPY -> BattlefieldTextureSpec(
            key = "floor_moss_canopy",
            resId = R.drawable.img_tex_alien_jungle_1798024714931,
            worldTileSize = 280f,
            fallbackArgb = 0xFF1A2B21.toInt(),
            tintMultiplyArgb = 0xFFC5DACB.toInt()
        )
        RoomFloorKind.RED_ROCK_MESA -> BattlefieldTextureSpec(
            key = "floor_red_rock_mesa",
            resId = R.drawable.img_tex_canyon_rock_1798024729715,
            worldTileSize = 300f,
            fallbackArgb = 0xFF422A1E.toInt()
        )
        RoomFloorKind.GRANITE_BASTION -> BattlefieldTextureSpec(
            key = "floor_granite_bastion",
            resId = R.drawable.img_tex_mountain_stone_1798024729807,
            worldTileSize = 280f,
            fallbackArgb = 0xFF2F3742.toInt()
        )
    }

    fun wallSpecFor(style: ObstacleStyle): BattlefieldTextureSpec = when (style) {
        ObstacleStyle.MILITARY -> BattlefieldTextureSpec("wall_mil", R.drawable.img_concrete_pad_1797702998311, 200f, 0xFF5A5247.toInt(), 0xFFB8A995.toInt())
        ObstacleStyle.JUNGLE_ORGANIC -> BattlefieldTextureSpec("wall_jungle", R.drawable.img_tex_alien_jungle_1798024714931, 210f, 0xFF214A31.toInt(), 0xFF8ABFA0.toInt())
        ObstacleStyle.INDUSTRIAL -> BattlefieldTextureSpec("wall_ind", R.drawable.img_tex_industrial_metal_1798024716388, 220f, 0xFF473F39.toInt(), 0xFFCEB099.toInt())
        ObstacleStyle.ARCTIC_CRYO -> BattlefieldTextureSpec("wall_arctic", R.drawable.img_tex_arctic_ice_1798024715472, 220f, 0xFF7FA6C2.toInt(), 0xFFD9ECF7.toInt())
        ObstacleStyle.RUINED_CITY -> BattlefieldTextureSpec("wall_ruin", R.drawable.img_tex_ruined_city_1798024728389, 200f, 0xFF524D48.toInt(), 0xFFC7C2BC.toInt())
        ObstacleStyle.SECRET_LAB -> BattlefieldTextureSpec("wall_lab", R.drawable.img_tex_scifi_lab_1798024716470, 220f, 0xFF2F4A59.toInt(), 0xFFB5DBE8.toInt())
        ObstacleStyle.FRONTIER_ROCK -> BattlefieldTextureSpec("wall_canyon", R.drawable.img_tex_canyon_rock_1798024729715, 220f, 0xFF8C5332.toInt(), 0xFFE3B89A.toInt())
        ObstacleStyle.MOUNTAIN_STONE -> BattlefieldTextureSpec("wall_mtn", R.drawable.img_tex_mountain_stone_1798024729807, 220f, 0xFF4A5563.toInt(), 0xFFC6D2E0.toInt())
        ObstacleStyle.ALIEN_MONOLITH -> BattlefieldTextureSpec("wall_dom", R.drawable.img_tex_alien_dominion_1798024730019, 220f, 0xFF2B2152.toInt(), 0xFFC5B3F2.toInt())
        ObstacleStyle.MOTHERSHIP_BIO -> BattlefieldTextureSpec("wall_bio", R.drawable.img_tex_alien_bio_1798024717426, 220f, 0xFF3B1933.toInt(), 0xFFE8A5BD.toInt())
    }

    fun roofSpecFor(style: ObstacleStyle): BattlefieldTextureSpec = when (style) {
        ObstacleStyle.MILITARY -> BattlefieldTextureSpec("roof_mil", R.drawable.img_tex_bunker_roof_1798024730493, 280f, 0xFF46473F.toInt(), 0xFFD9D5C7.toInt())
        ObstacleStyle.INDUSTRIAL -> BattlefieldTextureSpec("roof_ind", R.drawable.img_tex_bunker_roof_1798024730493, 260f, 0xFF423934.toInt(), 0xFFD9B296.toInt())
        ObstacleStyle.ARCTIC_CRYO -> BattlefieldTextureSpec("roof_arc", R.drawable.img_tex_bunker_roof_1798024730493, 280f, 0xFF5A7385.toInt(), 0xFFC7E2F5.toInt())
        ObstacleStyle.RUINED_CITY -> BattlefieldTextureSpec("roof_ruin", R.drawable.img_tex_ruined_city_1798024728389, 260f, 0xFF45423E.toInt(), 0xFFB8B3AD.toInt())
        ObstacleStyle.SECRET_LAB -> BattlefieldTextureSpec("roof_lab", R.drawable.img_tex_scifi_lab_1798024716470, 260f, 0xFF293F4D.toInt(), 0xFFBBE7F5.toInt())
        ObstacleStyle.JUNGLE_ORGANIC -> BattlefieldTextureSpec("roof_jng", R.drawable.img_tex_bunker_roof_1798024730493, 280f, 0xFF243B2C.toInt(), 0xFF8CC29E.toInt())
        ObstacleStyle.FRONTIER_ROCK -> BattlefieldTextureSpec("roof_cnt", R.drawable.img_tex_bunker_roof_1798024730493, 280f, 0xFF5E4130.toInt(), 0xFFE3B391.toInt())
        ObstacleStyle.MOUNTAIN_STONE -> BattlefieldTextureSpec("roof_mtn", R.drawable.img_tex_mountain_stone_1798024729807, 260f, 0xFF3E4854.toInt(), 0xFFCCD7E6.toInt())
        ObstacleStyle.ALIEN_MONOLITH -> BattlefieldTextureSpec("roof_dom", R.drawable.img_tex_alien_dominion_1798024730019, 260f, 0xFF241B42.toInt(), 0xFFBFA8F7.toInt())
        ObstacleStyle.MOTHERSHIP_BIO -> BattlefieldTextureSpec("roof_bio", R.drawable.img_tex_alien_bio_1798024717426, 260f, 0xFF311428.toInt(), 0xFFED9BB8.toInt())
    }

    fun allRequiredDrawableResIds(): List<Int> = buildSet {
        StageMapTheme.entries.forEach { add(groundSpecFor(it).resId) }
        RoomFloorKind.entries.forEach { add(floorSpecFor(it).resId) }
        ObstacleStyle.entries.forEach {
            add(wallSpecFor(it).resId)
            add(roofSpecFor(it).resId)
        }
        add(R.drawable.img_asphalt_road_1797702997862)
        add(R.drawable.img_concrete_pad_1797702998311)
        add(R.drawable.img_tex_bunker_roof_1798024730493)
        add(R.drawable.img_tex_corrugated_metal_1798024745260)
        add(R.drawable.img_tex_wood_crate_1798024744615)
        add(R.drawable.img_tex_sandbag_burlap_1798024746107)
    }.toList()

    fun getOrLoad(context: Context): BattlefieldTextures {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val loaded = decodeAll(context, sampleSize = 2)
            cached = loaded
            return loaded
        }
    }

    /**
     * Loads a fresh atlas directly from provided context (used by visual verification tests
     * without mutating the global runtime cache).
     */
    fun loadForVerification(context: Context, sampleSize: Int = 2): BattlefieldTextures =
        decodeAll(context, sampleSize = sampleSize)

    fun isLoaded(): Boolean = cached != null
    fun cachedOrNull(): BattlefieldTextures? = cached

    fun setActiveBiome(theme: StageMapTheme, floorKind: RoomFloorKind) {
        cached?.setActiveBiome(theme, floorKind)
    }

    fun trimForMemoryPressure(level: MemoryPressureLevel) {
        cached?.trimForMemoryPressure(level)
    }

    fun unpinAll() {
        cached?.unpinAll()
    }

    private fun decodeAll(context: Context, sampleSize: Int): BattlefieldTextures {
        val sandSpec = groundSpecFor(StageMapTheme.DESERT_MILITARY)
        val sandBmp = BattlefieldTextures.decodeResourceTile(context, sandSpec.resId, sandSpec.fallbackArgb, sampleSize)
        val roadBmp = BattlefieldTextures.decodeResourceTile(context, R.drawable.img_asphalt_road_1797702997862, 0xFF2A2C30.toInt(), sampleSize)
        val concreteBmp = BattlefieldTextures.decodeResourceTile(context, R.drawable.img_concrete_pad_1797702998311, 0xFF47443E.toInt(), sampleSize)
        val roofBmp = BattlefieldTextures.decodeResourceTile(context, R.drawable.img_tex_bunker_roof_1798024730493, 0xFF3E423C.toInt(), sampleSize)
        val corrBmp = BattlefieldTextures.decodeResourceTile(context, R.drawable.img_tex_corrugated_metal_1798024745260, 0xFF444A52.toInt(), sampleSize)
        val woodBmp = BattlefieldTextures.decodeResourceTile(context, R.drawable.img_tex_wood_crate_1798024744615, 0xFF544835.toInt(), sampleSize)
        val bagBmp = BattlefieldTextures.decodeResourceTile(context, R.drawable.img_tex_sandbag_burlap_1798024746107, 0xFF7D7054.toInt(), sampleSize)
        val rockBmp = BattlefieldTextures.decodeResourceTile(context, R.drawable.img_tex_mountain_stone_1798024729807, 0xFF3C444F.toInt(), sampleSize)

        return BattlefieldTextures(
            context = context.applicationContext ?: context,
            tileSampleSize = sampleSize,
            sandPaint = BattlefieldTextures.buildTiledPaint(
                bmp = sandBmp,
                worldTileSize = sandSpec.worldTileSize,
                multiplyColor = sandSpec.tintMultiplyArgb
            ),
            roadVerticalPaint = BattlefieldTextures.buildTiledPaint(
                bmp = roadBmp,
                worldTileSize = MapBuilder.V_ROAD_W + 24f,
                translateX = MapBuilder.V_ROAD_X - 12f
            ),
            roadHorizontalPaint = BattlefieldTextures.buildTiledPaint(
                bmp = roadBmp,
                worldTileSize = MapBuilder.H_ROAD_H + 24f,
                rotateDeg = 90f,
                translateY = MapBuilder.H_ROAD_Y - 12f
            ),
            concretePaint = BattlefieldTextures.buildTiledPaint(
                bmp = concreteBmp,
                worldTileSize = 260f,
                multiplyColor = 0xFFC2BBB0.toInt()
            ),
            bunkerRoofPaint = BattlefieldTextures.buildTiledPaint(
                bmp = roofBmp,
                worldTileSize = 280f
            ),
            corrugatedOlivePaint = BattlefieldTextures.buildTintedContainerPaint(
                bmp = corrBmp,
                worldTileSize = 180f,
                rgbMul = 0xFFB2CC99.toInt()
            ),
            corrugatedRustPaint = BattlefieldTextures.buildTintedContainerPaint(
                bmp = corrBmp,
                worldTileSize = 180f,
                rgbMul = 0xFFDF9872.toInt()
            ),
            corrugatedSteelPaint = BattlefieldTextures.buildTintedContainerPaint(
                bmp = corrBmp,
                worldTileSize = 180f,
                rgbMul = 0xFFBFCEE0.toInt()
            ),
            woodCratePaint = BattlefieldTextures.buildTiledPaint(
                bmp = woodBmp,
                worldTileSize = 140f,
                multiplyColor = 0xFFD9C7A8.toInt()
            ),
            sandbagPaint = BattlefieldTextures.buildTiledPaint(
                bmp = bagBmp,
                worldTileSize = 96f,
                multiplyColor = 0xFFC9B996.toInt()
            ),
            rockWallPaint = BattlefieldTextures.buildTiledPaint(
                bmp = rockBmp,
                worldTileSize = 220f
            )
        )
    }
}
