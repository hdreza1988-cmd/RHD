package com.example.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.game.BattlefieldTextures
import com.example.game.ConcretePad
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.MapLandmark
import com.example.game.MapLane
import com.example.game.ResolvedStage1Sector
import com.example.game.Stage1DesertDecorItem
import com.example.game.Stage1DesertSceneLayout
import com.example.game.Stage1EnvironmentTextures
import com.example.game.Stage1PropVariant
import com.example.game.Stage1SurfaceKind
import com.example.game.StageSpec
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure 2D top-down upgraded desert environment renderer scoped exclusively to
 * Chapter 1 — Stage 1 (`globalIndex == 0 && chapterNumber == 1 && stageNumber == 1`).
 *
 * Uses cached BitmapShader paints, pre-built organic Path splines, reusable shader
 * transforms, frustum culling, and zero per-frame allocations inside Canvas draw loops.
 */
object Stage1DesertEnvironmentRenderer : StageEnvironmentRenderer {
    override val stageIdKey: String = "CH1_STAGE_1_DESERT_OUTPOST"

    private val rect = RectF()
    private val tmpPath = Path()
    private val shaderMatrix = Matrix()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shaderLayerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Pre-cached radial gradients centered at (0,0) positioned with shaderMatrix (zero per-frame allocations)
    private val warmSunPoolGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x36FFE3AA, 0x18FDBA74, 0x00000000),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    private val oasisPoolGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x4838BDF8, 0x262DD4BF, 0x00000000),
        floatArrayOf(0f, 0.58f, 1f),
        Shader.TileMode.CLAMP
    )
    private val beaconCyanGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x6222D3EE, 0x260891B2, 0x00000000),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
    )
    private val beaconMappedGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x4C34D399, 0x1E059669, 0x00000000),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
    )
    private val dustWispGradient = LinearGradient(
        -0.5f, 0f, 0.5f, 0f,
        intArrayOf(0x00FDE6C4, 0xFFFFFFFF.toInt(), 0x00FDE6C4),
        floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP
    )
    private val vignetteGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x00000000, 0x3C140E08),
        floatArrayOf(0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    private val warmWashGradient = LinearGradient(
        0f, 0f, 1f, 1f,
        intArrayOf(0x28FBBF68, 0x06000000, 0x2E1A1109),
        floatArrayOf(0f, 0.48f, 1f),
        Shader.TileMode.CLAMP
    )
    private val fogVeilGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xBC100C08.toInt(), 0x7E120E0A, 0x00120E0A),
        floatArrayOf(0f, 0.56f, 1f),
        Shader.TileMode.CLAMP
    )

    @Volatile
    private var appContext: Context? = null

    override fun matches(stage: StageSpec): Boolean =
        stage.globalIndex == 0 && stage.chapterNumber == 1 && stage.stageNumber == 1

    override fun prepare(context: Context?) {
        if (context != null) {
            appContext = context.applicationContext ?: context
        }
        Stage1EnvironmentTextures.getOrLoad(appContext)
    }

    private fun presetRank(preset: GraphicsPreset): Int = when (preset) {
        GraphicsPreset.LOW -> 0
        GraphicsPreset.MEDIUM -> 1
        GraphicsPreset.HIGH -> 2
        GraphicsPreset.ULTRA -> 3
    }

    private fun effectiveMaxRank(preset: GraphicsPreset, engine: GameEngine): Int {
        val base = presetRank(preset)
        val adaptive = engine.adaptiveProfile
        return if (!adaptive.allowCloudShadows && base > 1) base - 1 else base
    }

    override fun drawWorldTerrainLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        labelPaint: Paint,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        if (context != null && appContext == null) {
            appContext = context.applicationContext ?: context
        }
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(appContext)
        val layout = Stage1DesertSceneLayout.getOrBuild(engine)
        val maxRank = effectiveMaxRank(preset, engine)

        val w = engine.worldWidth
        val h = engine.worldHeight
        val gl = max(0f, viewL)
        val gt = max(0f, viewT)
        val gr = min(w, viewR)
        val gb = min(h, viewB)

        // 1. High-resolution wind-rippled desert sand foundation + coprime-rotated anti-repetition pass
        if (gr > gl && gb > gt) {
            c.drawRect(gl, gt, gr, gb, s1Tex.sandRipplePaint)
            if (maxRank >= 1) {
                shaderLayerPaint.shader = s1Tex.sandAntiTilePaint.shader
                shaderLayerPaint.colorFilter = s1Tex.sandAntiTilePaint.colorFilter
                shaderLayerPaint.alpha = 88
                c.drawRect(gl, gt, gr, gb, shaderLayerPaint)
            }
            fillPaint.color = 0x1AC89A5B
            c.drawRect(gl, gt, gr, gb, fillPaint)
        }

        // 2. Smooth multi-ring feathered organic terrain washes (sand <-> dirt <-> gravel <-> sandstone)
        val patches = layout.organicPatches
        for (i in patches.indices) {
            val p = patches[i]
            if (presetRank(p.minPreset) > maxRank) continue
            if (p.x + p.radius < viewL - 24f || p.x - p.radius > viewR + 24f ||
                p.y + p.radius < viewT - 24f || p.y - p.radius > viewB + 24f
            ) {
                continue
            }
            val srcPaint = when (p.kind) {
                Stage1SurfaceKind.COMPACTED_DIRT -> s1Tex.compactedDirtPaint
                Stage1SurfaceKind.GRAVEL_BASIN -> tex.sandPaint
                Stage1SurfaceKind.WEATHERED_STONE -> s1Tex.sandstoneFlagstonePaint
                Stage1SurfaceKind.WIND_SAND_DRIFT -> s1Tex.sandLightWindPaint
            }
            val tintOverlay = when (p.kind) {
                Stage1SurfaceKind.COMPACTED_DIRT -> 0x185E351A
                Stage1SurfaceKind.GRAVEL_BASIN -> 0x1E4D3C2B
                Stage1SurfaceKind.WEATHERED_STONE -> 0x146E5C45
                Stage1SurfaceKind.WIND_SAND_DRIFT -> 0x16EFD49E
            }
            shaderLayerPaint.shader = srcPaint.shader
            shaderLayerPaint.colorFilter = srcPaint.colorFilter

            shaderLayerPaint.alpha = 44
            c.drawPath(p.ringOuterPath, shaderLayerPaint)
            if (maxRank >= 1) {
                shaderLayerPaint.alpha = 98
                c.drawPath(p.ringMidPath, shaderLayerPaint)
            }
            shaderLayerPaint.alpha = 176
            c.drawPath(p.ringInnerPath, shaderLayerPaint)

            if (p.kind == Stage1SurfaceKind.COMPACTED_DIRT && maxRank >= 1) {
                shaderLayerPaint.shader = s1Tex.dirtAntiTilePaint.shader
                shaderLayerPaint.colorFilter = s1Tex.dirtAntiTilePaint.colorFilter
                shaderLayerPaint.alpha = 68
                c.drawPath(p.ringInnerPath, shaderLayerPaint)
            }

            fillPaint.color = tintOverlay
            c.drawPath(p.ringMidPath, fillPaint)
        }

        // 3. Weathered sandstone-and-concrete pads with feathered skirts (no harsh boxy edges)
        val pads = engine.concretePads
        for (i in pads.indices) {
            val pad = pads[i]
            if (pad.x + pad.w < viewL - 60f || pad.x > viewR + 60f ||
                pad.y + pad.h < viewT - 60f || pad.y > viewB + 60f
            ) {
                continue
            }
            drawWeatheredDesertPad(c, pad, tex, s1Tex, preset, maxRank)
        }

        // 4. Upgraded compound interior floor zones (sandstone flagstone trim + concrete apron)
        drawStage1FloorZones(c, engine, tex, s1Tex, preset, labelPaint, viewL, viewT, viewR, viewB)

        // 5. Natural weathered asphalt crossroads with gravel shoulders & eroded borders
        val lanes = engine.mapLanes
        for (i in lanes.indices) {
            val lane = lanes[i]
            if (lane.x + lane.w < viewL - 55f || lane.x > viewR + 55f ||
                lane.y + lane.h < viewT - 55f || lane.y > viewB + 55f
            ) {
                continue
            }
            drawNaturalDesertRoad(c, lane, tex, s1Tex, maxRank)
        }

        // Eroded asphalt shoulders & sand encroachments softening road edges
        val roadWear = layout.roadEdgeWear
        for (i in roadWear.indices) {
            val rw = roadWear[i]
            if (presetRank(rw.minPreset) > maxRank) continue
            if (rw.maxX < viewL || rw.minX > viewR || rw.maxY < viewT || rw.minY > viewB) continue
            val wearPaint = if (rw.isSandEncroach) s1Tex.sandLightWindPaint else s1Tex.compactedDirtPaint
            shaderLayerPaint.shader = wearPaint.shader
            shaderLayerPaint.colorFilter = wearPaint.colorFilter
            shaderLayerPaint.alpha = if (rw.isSandEncroach) 118 else 102
            c.drawPath(rw.path, shaderLayerPaint)
        }

        // 6. Vehicle convoy tire tracks, wind ripple waves & subtle drifted sand ribbons
        if (maxRank >= 1) {
            val tracks = layout.tireTracks
            strokePaint.strokeWidth = 5.5f
            for (i in tracks.indices) {
                val tr = tracks[i]
                if (presetRank(tr.minPreset) > maxRank) continue
                val minX = min(tr.x1, tr.x2) - tr.gauge
                val maxX = max(tr.x1, tr.x2) + tr.gauge
                val minY = min(tr.y1, tr.y2) - tr.gauge
                val maxY = max(tr.y1, tr.y2) + tr.gauge
                if (maxX < viewL || minX > viewR || maxY < viewT || minY > viewB) continue
                strokePaint.color = (tr.alpha shl 24) or 0x00453120
                val ox = tr.perpX * tr.gauge
                val oy = tr.perpY * tr.gauge
                c.drawLine(tr.x1 + ox, tr.y1 + oy, tr.x2 + ox, tr.y2 + oy, strokePaint)
                c.drawLine(tr.x1 - ox, tr.y1 - oy, tr.x2 - ox, tr.y2 - oy, strokePaint)
            }

            val waves = layout.windWaveBands
            strokePaint.strokeCap = Paint.Cap.ROUND
            for (i in waves.indices) {
                val wv = waves[i]
                if (presetRank(wv.minPreset) > maxRank) continue
                if (wv.x + wv.halfSpan < viewL || wv.x - wv.halfSpan > viewR ||
                    wv.y + wv.halfSpan < viewT || wv.y - wv.halfSpan > viewB
                ) {
                    continue
                }
                strokePaint.strokeWidth = wv.strokeWidth
                strokePaint.color = if (wv.isHighlight) 0x1DFCE8C2 else 0x186C4E2E
                c.drawPath(wv.path, strokePaint)
            }

            val drifts = layout.sandDrifts
            for (i in drifts.indices) {
                val d = drifts[i]
                if (presetRank(d.minPreset) > maxRank) continue
                if (d.x + d.maxExtent < viewL || d.x - d.maxExtent > viewR ||
                    d.y + d.maxExtent < viewT || d.y - d.maxExtent > viewB
                ) {
                    continue
                }
                shaderLayerPaint.shader = s1Tex.sandLightWindPaint.shader
                shaderLayerPaint.colorFilter = s1Tex.sandLightWindPaint.colorFilter
                shaderLayerPaint.alpha = if (d.isLightHighlight) 84 else 68
                c.drawPath(d.path, shaderLayerPaint)
                fillPaint.color = if (d.isLightHighlight) 0x10FCE7BE else 0x106B4F30
                c.drawPath(d.path, fillPaint)
            }
        }

        // 7. Surface weathering fractures & concrete cracks
        if (maxRank >= 1) {
            val cracks = layout.groundCracks
            strokePaint.strokeCap = Paint.Cap.ROUND
            for (i in cracks.indices) {
                val cr = cracks[i]
                if (presetRank(cr.minPreset) > maxRank) continue
                if (cr.maxX < viewL || cr.minX > viewR || cr.maxY < viewT || cr.minY > viewB) continue
                strokePaint.strokeWidth = cr.strokeWidth
                strokePaint.color = (cr.alpha shl 24) or 0x002B2016
                c.drawPath(cr.path, strokePaint)
            }
        }

        // 8. Sector Ground Landmarks matching Stage 1's 5 Recon Beacons + Central Helipad
        val sectors = engine.stage1Exploration?.sectors
        if (sectors != null) {
            for (i in sectors.indices) {
                val s = sectors[i]
                if (s.x + 260f < viewL || s.x - 260f > viewR || s.y + 260f < viewT || s.y - 260f > viewB) continue
                drawSectorLandmarkGround(c, s, tex, s1Tex, preset, maxRank)
            }
        }

        val landmarks = engine.mapLandmarks
        for (i in landmarks.indices) {
            val lm = landmarks[i]
            if (lm.x + lm.radius + 70f < viewL || lm.x - lm.radius - 70f > viewR ||
                lm.y + lm.radius + 70f < viewT || lm.y - lm.radius - 70f > viewB
            ) {
                continue
            }
            drawUpgradedDesertHelipad(c, lm, tex, s1Tex, engine.worldTime, preset)
        }

        // 9. Desert-styled environmental props & grounded barbed wire fence perimeters
        Stage1DesertObstacleRenderer.drawStage1EnvProps(c, engine, tex, s1Tex, preset, viewL, viewT, viewR, viewB)
        val strips = engine.barbedWireStrips
        for (i in strips.indices) {
            val s = strips[i]
            if (s.x + s.w < viewL - 20f || s.x > viewR + 20f || s.y + 18f < viewT || s.y - 18f > viewB) continue
            Stage1DesertObstacleRenderer.drawDesertBarbedWireFence(c, s.x, s.y, s.w, s1Tex, preset.showShadows)
        }

        // 10. Decorative rocks, small stones, sparse desert plants & scattered debris (frustum culled + LOD scaled)
        val decor = layout.decorItems
        for (i in decor.indices) {
            val item = decor[i]
            if (presetRank(item.minPreset) > maxRank) continue
            val m = item.radius * 1.6f
            if (item.x + m < viewL || item.x - m > viewR || item.y + m < viewT || item.y - m > viewB) continue
            drawDesertDecorItem(c, item, tex, engine.worldTime, preset)
        }

        // 11. Warm afternoon sunlit desert pools (pre-cached scaled shader, zero per-frame allocations)
        if (preset.showDynamicLighting || maxRank >= 1) {
            val pools = layout.lightPools
            for (i in pools.indices) {
                val lp = pools[i]
                if (presetRank(lp.minPreset) > maxRank) continue
                if (lp.x + lp.radius < viewL || lp.x - lp.radius > viewR ||
                    lp.y + lp.radius < viewT || lp.y - lp.radius > viewB
                ) {
                    continue
                }
                val isOasis = lp.coreArgb == 0x2499F6E4
                val grad = if (isOasis) oasisPoolGradient else warmSunPoolGradient
                shaderMatrix.reset()
                shaderMatrix.setScale(lp.radius, lp.radius)
                shaderMatrix.postTranslate(lp.x, lp.y)
                grad.setLocalMatrix(shaderMatrix)
                gradPaint.shader = grad
                c.drawCircle(lp.x, lp.y, lp.radius, gradPaint)
            }
            gradPaint.shader = null
        }
    }

    private fun drawWeatheredDesertPad(
        c: Canvas,
        pad: ConcretePad,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        preset: GraphicsPreset,
        maxRank: Int
    ) {
        // Feathered sandstone apron around concrete pad so it merges naturally into desert ground
        if (maxRank >= 1) {
            shaderLayerPaint.shader = s1Tex.sandstoneFlagstonePaint.shader
            shaderLayerPaint.colorFilter = s1Tex.sandstoneFlagstonePaint.colorFilter
            shaderLayerPaint.alpha = 115
            rect.set(pad.x - 26f, pad.y - 26f, pad.x + pad.w + 26f, pad.y + pad.h + 26f)
            c.drawRoundRect(rect, 34f, 34f, shaderLayerPaint)

            shaderLayerPaint.alpha = 205
            rect.set(pad.x - 10f, pad.y - 10f, pad.x + pad.w + 10f, pad.y + pad.h + 10f)
            c.drawRoundRect(rect, 20f, 20f, shaderLayerPaint)
        }

        if (preset.showShadows) {
            fillPaint.color = 0x461A120A
            rect.set(pad.x + 4f, pad.y + 5f, pad.x + pad.w + 10f, pad.y + pad.h + 10f)
            c.drawRoundRect(rect, 14f, 14f, fillPaint)
        }

        // Core worn concrete slab
        rect.set(pad.x, pad.y, pad.x + pad.w, pad.y + pad.h)
        shaderLayerPaint.shader = tex.concretePaint.shader
        shaderLayerPaint.colorFilter = tex.concretePaint.colorFilter
        shaderLayerPaint.alpha = 235
        c.drawRoundRect(rect, 12f, 12f, shaderLayerPaint)

        // Subtle warm desert dust glaze + edge bevels
        fillPaint.color = 0x26C28F52
        c.drawRoundRect(rect, 12f, 12f, fillPaint)

        strokePaint.strokeWidth = 2.4f
        strokePaint.color = 0x4DFEF3C7
        c.drawLine(pad.x + 12f, pad.y + 2f, pad.x + pad.w - 12f, pad.y + 2f, strokePaint)
        c.drawLine(pad.x + 2f, pad.y + 12f, pad.x + 2f, pad.y + pad.h - 12f, strokePaint)

        strokePaint.strokeWidth = 3.2f
        strokePaint.color = 0x7A443525
        c.drawRoundRect(rect, 12f, 12f, strokePaint)

        // Slab expansion joint lines for authentic top-down military apron detail
        if (maxRank >= 1 && pad.w > 300f && pad.h > 240f) {
            strokePaint.strokeWidth = 1.8f
            strokePaint.color = 0x42261D15
            var gx = pad.x + 140f
            while (gx < pad.x + pad.w - 90f) {
                c.drawLine(gx, pad.y + 8f, gx, pad.y + pad.h - 8f, strokePaint)
                gx += 160f
            }
            var gy = pad.y + 140f
            while (gy < pad.y + pad.h - 90f) {
                c.drawLine(pad.x + 8f, gy, pad.x + pad.w - 8f, gy, strokePaint)
                gy += 160f
            }
        }
    }

    private fun drawStage1FloorZones(
        c: Canvas,
        engine: GameEngine,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        preset: GraphicsPreset,
        labelPaint: Paint,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        val zones = engine.mapFloorZones
        for (i in zones.indices) {
            val fz = zones[i]
            if (fz.x + fz.w < viewL - 50f || fz.x > viewR + 50f || fz.y + fz.h < viewT - 50f || fz.y > viewB + 50f) {
                continue
            }
            // Feathered compacted stone/dirt foundation outside compound perimeter
            shaderLayerPaint.shader = s1Tex.compactedDirtPaint.shader
            shaderLayerPaint.colorFilter = s1Tex.compactedDirtPaint.colorFilter
            shaderLayerPaint.alpha = 140
            rect.set(fz.x - 18f, fz.y - 18f, fz.x + fz.w + 18f, fz.y + fz.h + 18f)
            c.drawRoundRect(rect, 18f, 18f, shaderLayerPaint)

            if (preset.showShadows) {
                fillPaint.color = 0x5C120D08
                c.drawRect(fz.x - 6f, fz.y - 6f, fz.x + fz.w + 12f, fz.y + fz.h + 12f, fillPaint)
            }

            // Sandstone flagstone / bunker slab floor
            c.drawRect(fz.x, fz.y, fz.x + fz.w, fz.y + fz.h, s1Tex.sandstoneFlagstonePaint)
            fillPaint.color = 0x26261E16
            c.drawRect(fz.x, fz.y, fz.x + fz.w, fz.y + fz.h, fillPaint)

            // Subtle floor tile grid + dusty corner shading
            fillPaint.color = 0x4A0E0B08
            c.drawRect(fz.x, fz.y, fz.x + fz.w, fz.y + 16f, fillPaint)
            c.drawRect(fz.x, fz.y, fz.x + 16f, fz.y + fz.h, fillPaint)
            fillPaint.color = 0x2CEFE2CC
            c.drawRect(fz.x, fz.y + fz.h - 4f, fz.x + fz.w, fz.y + fz.h, fillPaint)
            c.drawRect(fz.x + fz.w - 4f, fz.y, fz.x + fz.w, fz.y + fz.h, fillPaint)

            // Reinforced perimeter framing
            strokePaint.color = 0xCC1E1914.toInt()
            strokePaint.strokeWidth = 7f
            c.drawRect(fz.x, fz.y, fz.x + fz.w, fz.y + fz.h, strokePaint)
            strokePaint.color = 0x5EE6AA44
            strokePaint.strokeWidth = 2.4f
            c.drawRect(fz.x + 10f, fz.y + 10f, fz.x + fz.w - 10f, fz.y + fz.h - 10f, strokePaint)

            if (preset != GraphicsPreset.LOW && fz.label.isNotEmpty() && fz.w >= 300f && fz.h >= 210f) {
                labelPaint.color = 0x5CF3E2C6
                labelPaint.textSize = 23f
                c.drawText(fz.label, fz.x + fz.w * 0.5f, fz.y + 42f, labelPaint)
            }
        }
    }

    private fun drawNaturalDesertRoad(
        c: Canvas,
        lane: MapLane,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        maxRank: Int
    ) {
        // Softly graded gravel & compacted-dirt shoulders so tarmac feathers naturally into desert sand
        val outerPad = 36f
        shaderLayerPaint.shader = s1Tex.dirtAntiTilePaint.shader
        shaderLayerPaint.colorFilter = s1Tex.dirtAntiTilePaint.colorFilter
        shaderLayerPaint.alpha = 95
        rect.set(lane.x - outerPad, lane.y - outerPad, lane.x + lane.w + outerPad, lane.y + lane.h + outerPad)
        c.drawRoundRect(rect, 34f, 34f, shaderLayerPaint)

        val shoulderPad = 14f
        shaderLayerPaint.shader = s1Tex.compactedDirtPaint.shader
        shaderLayerPaint.colorFilter = s1Tex.compactedDirtPaint.colorFilter
        shaderLayerPaint.alpha = 185
        rect.set(lane.x - shoulderPad, lane.y - shoulderPad, lane.x + lane.w + shoulderPad, lane.y + lane.h + shoulderPad)
        c.drawRoundRect(rect, 18f, 18f, shaderLayerPaint)

        // Core weathered asphalt surface
        val roadPaint = if (lane.isHorizontal) tex.roadHorizontalPaint else tex.roadVerticalPaint
        c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, roadPaint)

        // Sun-bleached desert dust glaze + subtle darker dual-wheel wear bands
        fillPaint.color = 0x24B88A54
        c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, fillPaint)
        if (maxRank >= 1) {
            fillPaint.color = 0x1A181410
            if (lane.isHorizontal) {
                c.drawRect(lane.x, lane.y + lane.h * 0.28f, lane.x + lane.w, lane.y + lane.h * 0.42f, fillPaint)
                c.drawRect(lane.x, lane.y + lane.h * 0.58f, lane.x + lane.w, lane.y + lane.h * 0.72f, fillPaint)
            } else {
                c.drawRect(lane.x + lane.w * 0.28f, lane.y, lane.x + lane.w * 0.42f, lane.y + lane.h, fillPaint)
                c.drawRect(lane.x + lane.w * 0.58f, lane.y, lane.x + lane.w * 0.72f, lane.y + lane.h, fillPaint)
            }
        }

        // Soft worn shoulder shadow (replaces crisp ruler lines)
        strokePaint.color = 0x3D281F16
        strokePaint.strokeWidth = 6f
        if (lane.isHorizontal) {
            c.drawLine(lane.x, lane.y + 1f, lane.x + lane.w, lane.y + 1f, strokePaint)
            c.drawLine(lane.x, lane.y + lane.h - 1f, lane.x + lane.w, lane.y + lane.h - 1f, strokePaint)
        } else {
            c.drawLine(lane.x + 1f, lane.y, lane.x + 1f, lane.y + lane.h, strokePaint)
            c.drawLine(lane.x + lane.w - 1f, lane.y, lane.x + lane.w - 1f, lane.y + lane.h, strokePaint)
        }

        // Faded ochre convoy center dashes
        fillPaint.color = 0x86DDB656.toInt()
        if (lane.isHorizontal) {
            var rx = lane.x + 40f
            while (rx < lane.x + lane.w - 44f) {
                c.drawRect(rx, lane.y + lane.h * 0.5f - 3f, rx + 44f, lane.y + lane.h * 0.5f + 3f, fillPaint)
                rx += 112f
            }
        } else {
            var ry = lane.y + 40f
            while (ry < lane.y + lane.h - 44f) {
                c.drawRect(lane.x + lane.w * 0.5f - 3f, ry, lane.x + lane.w * 0.5f + 3f, ry + 44f, fillPaint)
                ry += 112f
            }
        }
    }

    private fun drawSectorLandmarkGround(
        c: Canvas,
        sector: ResolvedStage1Sector,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        preset: GraphicsPreset,
        maxRank: Int
    ) {
        val sx = sector.x
        val sy = sector.y
        when (sector.spec.id) {
            "s1_nw_oasis" -> {
                // Desert Oasis Ruin: ancient sandstone plaza ring + mineral seepage basin + scrub reed stones
                shaderLayerPaint.shader = s1Tex.sandstoneFlagstonePaint.shader
                shaderLayerPaint.colorFilter = s1Tex.sandstoneFlagstonePaint.colorFilter
                shaderLayerPaint.alpha = 215
                c.drawCircle(sx, sy, 118f, shaderLayerPaint)
                strokePaint.color = 0x99574836.toInt()
                strokePaint.strokeWidth = 6f
                c.drawCircle(sx, sy, 108f, strokePaint)

                // Shallow turquoise-mineral seepage pool offset slightly from beacon center
                val px = sx - 58f
                val py = sy + 44f
                fillPaint.color = 0x88245B63.toInt()
                rect.set(px - 52f, py - 34f, px + 52f, py + 34f)
                c.drawOval(rect, fillPaint)
                fillPaint.color = 0xAA389EA3.toInt()
                rect.set(px - 36f, py - 22f, px + 36f, py + 22f)
                c.drawOval(rect, fillPaint)
                strokePaint.color = 0x88A7F3D0.toInt()
                strokePaint.strokeWidth = 2.2f
                c.drawOval(rect, strokePaint)
                if (maxRank >= 1) {
                    fillPaint.color = 0xFF3E5E36.toInt()
                    c.drawCircle(px + 48f, py - 20f, 11f, fillPaint)
                    c.drawCircle(px - 46f, py + 18f, 9f, fillPaint)
                }
            }
            "s1_north_watchtower" -> {
                // Forward Watchtower foundation: octagonal concrete & sandstone footing + amber beacon corners
                rect.set(sx - 96f, sy - 96f, sx + 96f, sy + 96f)
                shaderLayerPaint.shader = s1Tex.sandstoneFlagstonePaint.shader
                shaderLayerPaint.colorFilter = s1Tex.sandstoneFlagstonePaint.colorFilter
                shaderLayerPaint.alpha = 235
                c.drawRoundRect(rect, 24f, 24f, shaderLayerPaint)
                strokePaint.color = 0xAA463B2E.toInt()
                strokePaint.strokeWidth = 5f
                c.drawRoundRect(rect, 24f, 24f, strokePaint)
                strokePaint.color = 0x88D99A3B.toInt()
                strokePaint.strokeWidth = 2.5f
                c.drawCircle(sx, sy, 68f, strokePaint)
                // Steel lattice footing anchor marks
                fillPaint.color = 0xFF282C32.toInt()
                val off = 66f
                c.drawCircle(sx - off, sy - off, 8f, fillPaint)
                c.drawCircle(sx + off, sy - off, 8f, fillPaint)
                c.drawCircle(sx - off, sy + off, 8f, fillPaint)
                c.drawCircle(sx + off, sy + off, 8f, fillPaint)
            }
            "s1_west_convoy" -> {
                // Ambush Convoy Marker: diesel oil stain, skid tracks & scattered tarp ground mat
                fillPaint.color = 0x6A161310
                rect.set(sx - 88f, sy - 50f, sx + 88f, sy + 50f)
                c.drawOval(rect, fillPaint)
                shaderLayerPaint.shader = s1Tex.compactedDirtPaint.shader
                shaderLayerPaint.colorFilter = s1Tex.compactedDirtPaint.colorFilter
                shaderLayerPaint.alpha = 215
                c.drawCircle(sx, sy, 76f, shaderLayerPaint)
                fillPaint.color = 0x884A5D3E.toInt()
                rect.set(sx - 68f, sy - 42f, sx - 26f, sy + 8f)
                c.drawRoundRect(rect, 6f, 6f, fillPaint)
                strokePaint.color = 0x7AD99A3B
                strokePaint.strokeWidth = 3f
                c.drawCircle(sx, sy, 58f, strokePaint)
            }
            "s1_east_depot" -> {
                // East Cargo Depot: paved loading bay stencils & fork skid strips
                rect.set(sx - 102f, sy - 86f, sx + 102f, sy + 86f)
                shaderLayerPaint.shader = tex.concretePaint.shader
                shaderLayerPaint.colorFilter = tex.concretePaint.colorFilter
                shaderLayerPaint.alpha = 230
                c.drawRoundRect(rect, 14f, 14f, shaderLayerPaint)
                strokePaint.color = 0x99DFAA40.toInt()
                strokePaint.strokeWidth = 4f
                c.drawRect(sx - 84f, sy - 68f, sx + 84f, sy + 68f, strokePaint)
                fillPaint.color = 0x70E5A93B
                c.drawRect(sx - 74f, sy - 58f, sx - 44f, sy - 50f, fillPaint)
                c.drawRect(sx + 44f, sy + 50f, sx + 74f, sy + 58f, fillPaint)
            }
            else -> {
                // South Comms Relay: conduit cable lines & solar pad mounts
                rect.set(sx - 92f, sy - 92f, sx + 92f, sy + 92f)
                shaderLayerPaint.shader = s1Tex.sandstoneFlagstonePaint.shader
                shaderLayerPaint.colorFilter = s1Tex.sandstoneFlagstonePaint.colorFilter
                shaderLayerPaint.alpha = 225
                c.drawRoundRect(rect, 18f, 18f, shaderLayerPaint)
                strokePaint.color = 0xAA38BDF8.toInt()
                strokePaint.strokeWidth = 3f
                c.drawLine(sx - 74f, sy - 20f, sx + 74f, sy - 20f, strokePaint)
                strokePaint.color = 0xAAECA838.toInt()
                c.drawLine(sx - 20f, sy - 74f, sx - 20f, sy + 74f, strokePaint)
                // Ground-mounted solar wing silhouettes clear of center beacon
                if (preset != GraphicsPreset.LOW) {
                    fillPaint.color = 0xCC172842.toInt()
                    c.drawRect(sx + 38f, sy - 66f, sx + 78f, sy - 30f, fillPaint)
                    c.drawRect(sx - 78f, sy + 30f, sx - 38f, sy + 66f, fillPaint)
                }
            }
        }
    }

    private fun drawUpgradedDesertHelipad(
        c: Canvas,
        lm: MapLandmark,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        worldTime: Float,
        preset: GraphicsPreset
    ) {
        val r = lm.radius
        val pulse = if (preset == GraphicsPreset.LOW) 0.7f else (0.45f + 0.55f * sin(worldTime * 3.8f)).coerceIn(0f, 1f)

        // Outer weathered stone apron
        shaderLayerPaint.shader = s1Tex.sandstoneFlagstonePaint.shader
        shaderLayerPaint.colorFilter = s1Tex.sandstoneFlagstonePaint.colorFilter
        shaderLayerPaint.alpha = 215
        c.drawCircle(lm.x, lm.y, r * 0.96f, shaderLayerPaint)

        // Concrete landing deck
        c.save()
        tmpPath.reset()
        tmpPath.addCircle(lm.x, lm.y, r * 0.72f, Path.Direction.CW)
        c.clipPath(tmpPath)
        c.drawCircle(lm.x, lm.y, r * 0.72f, tex.concretePaint)
        c.restore()

        fillPaint.color = 0x2A382818
        c.drawCircle(lm.x, lm.y, r * 0.72f, fillPaint)

        // Tactical markings & faded 'H'
        strokePaint.color = 0xB8E5AF3E.toInt()
        strokePaint.strokeWidth = 6f
        c.drawCircle(lm.x, lm.y, r * 0.62f, strokePaint)
        strokePaint.color = 0x7AE5AF3E
        strokePaint.strokeWidth = 2.5f
        c.drawCircle(lm.x, lm.y, r * 0.50f, strokePaint)

        fillPaint.color = 0xAEE9D9AE.toInt()
        c.drawRect(lm.x - 24f, lm.y - 28f, lm.x - 14f, lm.y + 28f, fillPaint)
        c.drawRect(lm.x + 14f, lm.y - 28f, lm.x + 24f, lm.y + 28f, fillPaint)
        c.drawRect(lm.x - 22f, lm.y - 5f, lm.x + 22f, lm.y + 5f, fillPaint)

        // 4 cardinal perimeter lights
        val bOff = r * 0.50f
        val ba = ((0.62f + 0.35f * pulse) * 255).toInt()
        fillPaint.color = 0x00FBBF24 or (ba shl 24)
        c.drawCircle(lm.x - bOff, lm.y - bOff, 5f, fillPaint)
        c.drawCircle(lm.x + bOff, lm.y - bOff, 5f, fillPaint)
        c.drawCircle(lm.x - bOff, lm.y + bOff, 5f, fillPaint)
        c.drawCircle(lm.x + bOff, lm.y + bOff, 5f, fillPaint)
    }

    private fun drawDesertDecorItem(
        c: Canvas,
        item: Stage1DesertDecorItem,
        tex: BattlefieldTextures,
        worldTime: Float,
        preset: GraphicsPreset
    ) {
        val r = item.radius
        val sway = if (preset == GraphicsPreset.LOW || (item.variant != Stage1PropVariant.DESERT_SCRUB && item.variant != Stage1PropVariant.DRY_AGAVE)) {
            0f
        } else {
            sin(worldTime * 1.9f + item.seed * 0.4f) * 1.5f
        }

        c.save()
        c.translate(item.x + sway, item.y)
        c.rotate(item.rotationDeg)
        when (item.variant) {
            Stage1PropVariant.BOULDER_CLUSTER -> {
                // Soft drifted sand base collar so rocks settle into desert earth naturally
                fillPaint.color = 0x42886B43
                c.drawOval(-r * 0.96f, -r * 0.78f, r * 0.96f, r * 0.78f, fillPaint)
                if (preset.showShadows) {
                    fillPaint.color = 0x48140E08
                    c.drawOval(-r * 0.55f + 4f, -r * 0.44f + 5f, r * 0.84f + 4f, r * 0.72f + 5f, fillPaint)
                }
                drawTexturedFacetedRock(
                    c, -r * 0.14f, -r * 0.08f, r * 0.80f, r * 0.60f,
                    item.colorDark, item.colorMid, item.colorLight, tex.rockWallPaint
                )
                drawTexturedFacetedRock(
                    c, r * 0.42f, r * 0.24f, r * 0.40f, r * 0.32f,
                    item.colorDark, item.colorMid, item.colorLight, tex.rockWallPaint
                )
            }
            Stage1PropVariant.PEBBLE_SCATTER -> {
                // Irregular angular stone chips with tight micro-shadows (no flat circles)
                drawFacetedChip(c, -r * 0.38f, -r * 0.20f, r * 0.28f, item.colorDark, item.colorMid)
                drawFacetedChip(c, r * 0.28f, r * 0.26f, r * 0.23f, item.colorDark, item.colorLight)
                drawFacetedChip(c, r * 0.14f, -r * 0.32f, r * 0.18f, item.colorMid, item.colorLight)
                drawFacetedChip(c, -r * 0.16f, r * 0.40f, r * 0.15f, item.colorDark, item.colorMid)
            }
            Stage1PropVariant.DESERT_SCRUB -> {
                if (preset.showShadows) {
                    fillPaint.color = 0x5616110B
                    c.drawCircle(4f, 5f, r * 0.84f, fillPaint)
                }
                val lobes = 6 + (item.seed % 3)
                for (k in 0 until lobes) {
                    val a = (k.toFloat() / lobes) * 2f * PI.toFloat()
                    val lx = cos(a) * r * 0.36f
                    val ly = sin(a) * r * 0.36f
                    fillPaint.color = if (k % 2 == 0) item.colorDark else item.colorMid
                    c.drawCircle(lx, ly, r * 0.40f, fillPaint)
                }
                fillPaint.color = item.colorLight
                c.drawCircle(-r * 0.16f, -r * 0.16f, r * 0.32f, fillPaint)
            }
            Stage1PropVariant.DRY_AGAVE -> {
                if (preset.showShadows) {
                    fillPaint.color = 0x5216110B
                    c.drawCircle(3.5f, 4.5f, r * 0.78f, fillPaint)
                }
                val blades = 7
                for (k in 0 until blades) {
                    val ang = (k.toFloat() / blades) * 360f
                    c.save()
                    c.rotate(ang)
                    tmpPath.reset()
                    tmpPath.moveTo(0f, -r * 0.16f)
                    tmpPath.lineTo(r * 1.05f, 0f)
                    tmpPath.lineTo(0f, r * 0.16f)
                    tmpPath.close()
                    fillPaint.color = if (k % 2 == 0) item.colorMid else item.colorLight
                    c.drawPath(tmpPath, fillPaint)
                    c.restore()
                }
                fillPaint.color = item.colorDark
                c.drawCircle(0f, 0f, r * 0.20f, fillPaint)
            }
            Stage1PropVariant.DRIFTWOOD_TWIGS -> {
                strokePaint.strokeCap = Paint.Cap.ROUND
                strokePaint.color = item.colorDark
                strokePaint.strokeWidth = 3.2f
                c.drawLine(-r * 0.7f, r * 0.28f, r * 0.6f, -r * 0.25f, strokePaint)
                strokePaint.color = item.colorMid
                strokePaint.strokeWidth = 2.2f
                c.drawLine(-r * 0.2f, -r * 0.45f, r * 0.45f, r * 0.42f, strokePaint)
            }
            Stage1PropVariant.OUTPOST_DEBRIS -> {
                if (preset.showShadows) {
                    fillPaint.color = 0x5816100A
                    c.drawRect(-r * 0.55f + 3f, -r * 0.35f + 4f, r * 0.55f + 3f, r * 0.35f + 4f, fillPaint)
                }
                fillPaint.color = item.colorMid
                c.drawRect(-r * 0.55f, -r * 0.35f, r * 0.25f, r * 0.22f, fillPaint)
                strokePaint.color = item.colorDark
                strokePaint.strokeWidth = 1.6f
                c.drawRect(-r * 0.55f, -r * 0.35f, r * 0.25f, r * 0.22f, strokePaint)
                fillPaint.color = item.colorLight
                c.drawRect(r * 0.12f, -r * 0.15f, r * 0.58f, r * 0.36f, fillPaint)
            }
        }
        c.restore()
    }

    private fun drawTexturedFacetedRock(
        c: Canvas,
        ox: Float,
        oy: Float,
        rx: Float,
        ry: Float,
        darkCol: Int,
        midCol: Int,
        lightCol: Int,
        rockPaint: Paint
    ) {
        tmpPath.reset()
        tmpPath.moveTo(ox - rx * 0.82f, oy - ry * 0.12f)
        tmpPath.quadTo(ox - rx * 0.65f, oy - ry * 0.78f, ox - rx * 0.12f, oy - ry * 0.88f)
        tmpPath.quadTo(ox + rx * 0.48f, oy - ry * 0.82f, ox + rx * 0.82f, oy - ry * 0.22f)
        tmpPath.quadTo(ox + rx * 0.86f, oy + ry * 0.46f, ox + rx * 0.56f, oy + ry * 0.74f)
        tmpPath.quadTo(ox + rx * 0.04f, oy + ry * 0.90f, ox - rx * 0.46f, oy + ry * 0.76f)
        tmpPath.quadTo(ox - rx * 0.88f, oy + ry * 0.40f, ox - rx * 0.82f, oy - ry * 0.12f)
        tmpPath.close()

        shaderLayerPaint.shader = rockPaint.shader
        shaderLayerPaint.colorFilter = rockPaint.colorFilter
        shaderLayerPaint.alpha = 230
        c.drawPath(tmpPath, shaderLayerPaint)

        // Desert sandstone warmth across base rock
        fillPaint.color = (darkCol and 0x00FFFFFF) or 0x5A000000
        c.drawPath(tmpPath, fillPaint)

        // Sunlit NW sandstone crest highlight
        fillPaint.color = (midCol and 0x00FFFFFF) or 0x62000000
        c.drawOval(ox - rx * 0.58f, oy - ry * 0.64f, ox + rx * 0.34f, oy + ry * 0.18f, fillPaint)

        strokePaint.color = (lightCol and 0x00FFFFFF) or 0x7A000000
        strokePaint.strokeWidth = 1.6f
        c.drawArc(ox - rx * 0.76f, oy - ry * 0.82f, ox + rx * 0.76f, oy + ry * 0.74f, -155f, 105f, false, strokePaint)
    }

    private fun drawFacetedChip(
        c: Canvas,
        ox: Float,
        oy: Float,
        r: Float,
        darkCol: Int,
        lightCol: Int
    ) {
        fillPaint.color = 0x56140E09
        c.drawRect(ox - r * 0.7f + 1.8f, oy - r * 0.5f + 2.2f, ox + r * 0.7f + 1.8f, oy + r * 0.5f + 2.2f, fillPaint)
        tmpPath.reset()
        tmpPath.moveTo(ox - r * 0.88f, oy - r * 0.15f)
        tmpPath.lineTo(ox - r * 0.12f, oy - r * 0.82f)
        tmpPath.lineTo(ox + r * 0.86f, oy - r * 0.10f)
        tmpPath.lineTo(ox + r * 0.38f, oy + r * 0.78f)
        tmpPath.lineTo(ox - r * 0.55f, oy + r * 0.65f)
        tmpPath.close()
        fillPaint.color = darkCol
        c.drawPath(tmpPath, fillPaint)
        fillPaint.color = lightCol
        c.drawRect(ox - r * 0.45f, oy - r * 0.45f, ox + r * 0.15f, oy, fillPaint)
    }

    override fun drawObstaclesLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ): Boolean {
        if (context != null && appContext == null) {
            appContext = context.applicationContext ?: context
        }
        Stage1DesertObstacleRenderer.drawObstacles(c, appContext, engine, tex, preset, viewL, viewT, viewR, viewB)
        return true
    }

    override fun drawObstacleDetailsLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        // Upgraded Stage 1 obstacles render with full desert detail inside drawObstaclesLayer.
    }

    override fun drawWorldBorderLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset
    ): Boolean {
        if (context != null && appContext == null) {
            appContext = context.applicationContext ?: context
        }
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(appContext)
        Stage1DesertObstacleRenderer.drawDesertWorldBorder(c, engine, tex, s1Tex, preset)
        return true
    }

    override fun drawContextualRoofsLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        if (context != null && appContext == null) {
            appContext = context.applicationContext ?: context
        }
        Stage1DesertObstacleRenderer.drawContextualRoofsLayer(c, appContext, engine, tex, preset, viewL, viewT, viewR, viewB)
    }

    override fun drawExplorationOverlayLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        labelPaint: Paint,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        val exploration = engine.stage1Exploration ?: return
        val fog = exploration.fogGrid
        val cellW = fog.worldWidth / fog.cols.coerceAtLeast(1)
        val cellH = fog.worldHeight / fog.rows.coerceAtLeast(1)

        val minCol = ((viewL / cellW).toInt() - 1).coerceIn(0, fog.cols - 1)
        val maxCol = ((viewR / cellW).toInt() + 1).coerceIn(0, fog.cols - 1)
        val minRow = ((viewT / cellH).toInt() - 1).coerceIn(0, fog.rows - 1)
        val maxRow = ((viewB / cellH).toInt() + 1).coerceIn(0, fog.rows - 1)

        // 1. Soft radial desert-dust fog-of-war veil (smooth organic transitions without hard grid lines)
        for (r in minRow..maxRow) {
            val cy = (r + 0.5f) * cellH
            for (col in minCol..maxCol) {
                if (fog.isRevealed(col, r)) continue
                val nRevealed = fog.isRevealed(col, r - 1)
                val sRevealed = fog.isRevealed(col, r + 1)
                val wRevealed = fog.isRevealed(col - 1, r)
                val eRevealed = fog.isRevealed(col + 1, r)
                val cardinalCount = (if (nRevealed) 1 else 0) + (if (sRevealed) 1 else 0) +
                    (if (wRevealed) 1 else 0) + (if (eRevealed) 1 else 0)

                val cx = (col + 0.5f) * cellW
                if (cardinalCount == 0) {
                    val x0 = col * cellW
                    val y0 = r * cellH
                    fillPaint.color = 0xA8110D09.toInt()
                    c.drawRect(x0, y0, x0 + cellW + 1f, y0 + cellH + 1f, fillPaint)
                } else {
                    val veilR = max(cellW, cellH) * (if (cardinalCount >= 2) 0.78f else 0.94f)
                    shaderMatrix.reset()
                    shaderMatrix.setScale(veilR, veilR)
                    shaderMatrix.postTranslate(cx, cy)
                    fogVeilGradient.setLocalMatrix(shaderMatrix)
                    gradPaint.shader = fogVeilGradient
                    gradPaint.alpha = if (cardinalCount >= 2) 155 else 210
                    c.drawCircle(cx, cy, veilR, gradPaint)
                }
            }
        }
        gradPaint.alpha = 255
        gradPaint.shader = null

        // 2. Detailed 2D Recon Beacons with tactical dish ticks, scan sweep & desert glow
        val pulse = 0.5f + 0.5f * sin(engine.worldTime * 3.6f)
        val sectors = exploration.sectors
        val savedSize = labelPaint.textSize
        val savedColor = labelPaint.color
        labelPaint.textSize = 18f

        for (i in sectors.indices) {
            val sector = sectors[i]
            val sx = sector.x
            val sy = sector.y
            val trigR = sector.spec.triggerRadius
            val cullMargin = trigR + 100f
            if (sx + cullMargin < viewL || sx - cullMargin > viewR ||
                sy + cullMargin < viewT || sy - cullMargin > viewB
            ) {
                continue
            }

            val discovered = sector.spec.id in exploration.runDiscoveredIds
            val rgb = if (discovered) 0x0034D399 else 0x0022D3EE
            val glowRadius = trigR * (0.58f + 0.08f * pulse)
            val grad = if (discovered) beaconMappedGradient else beaconCyanGradient

            shaderMatrix.reset()
            shaderMatrix.setScale(glowRadius, glowRadius)
            shaderMatrix.postTranslate(sx, sy)
            grad.setLocalMatrix(shaderMatrix)
            gradPaint.shader = grad
            c.drawCircle(sx, sy, glowRadius, gradPaint)
            gradPaint.shader = null

            // Outer scanner perimeter ring + cardinal ticks
            val ringAlpha = ((if (discovered) 0.28f else 0.30f + 0.16f * pulse) * 255).toInt()
            strokePaint.color = rgb or (ringAlpha shl 24)
            strokePaint.strokeWidth = 3f
            c.drawCircle(sx, sy, trigR, strokePaint)

            strokePaint.color = rgb or 0x7A000000
            strokePaint.strokeWidth = 2.2f
            for (tick in 0 until 4) {
                val ang = tick * 90.0 * PI / 180.0
                val ca = cos(ang).toFloat()
                val sa = sin(ang).toFloat()
                c.drawLine(sx + ca * (trigR - 10f), sy + sa * (trigR - 10f), sx + ca * (trigR + 8f), sy + sa * (trigR + 8f), strokePaint)
            }

            // Undiscovered expanding ping pulse + radar sweep hand
            if (!discovered) {
                val pingT = (engine.worldTime * 0.75f + i * 0.2f) % 1f
                val pingR = 28f + pingT * 82f
                val pingAlpha = ((1f - pingT) * 0.72f * 255).toInt()
                strokePaint.color = rgb or (pingAlpha shl 24)
                strokePaint.strokeWidth = 3.2f
                c.drawCircle(sx, sy, pingR, strokePaint)

                val sweepRad = (engine.worldTime * 2.2f + i * 1.1f)
                strokePaint.color = 0x8822D3EE.toInt()
                strokePaint.strokeWidth = 2.6f
                c.drawLine(sx, sy, sx + cos(sweepRad) * 52f, sy + sin(sweepRad) * 52f, strokePaint)
            }

            // Pylon ground shadow + steel armored base disc
            fillPaint.color = 0x620E0B08
            c.drawCircle(sx + 5f, sy + 6f, 32f, fillPaint)
            fillPaint.color = 0xE6141A21.toInt()
            c.drawCircle(sx, sy, 31f, fillPaint)
            strokePaint.color = rgb or 0xE4000000.toInt()
            strokePaint.strokeWidth = 3.5f
            c.drawCircle(sx, sy, 31f, strokePaint)

            // Rotating diamond beacon pylon core
            val diamondR = if (discovered) 15f else 14f + 3f * pulse
            c.save()
            c.rotate(if (discovered) 45f else 45f + engine.worldTime * 28f, sx, sy)
            fillPaint.color = rgb or 0xE6000000.toInt()
            rect.set(sx - diamondR * 0.7f, sy - diamondR * 0.7f, sx + diamondR * 0.7f, sy + diamondR * 0.7f)
            c.drawRoundRect(rect, 3f, 3f, fillPaint)
            c.restore()

            fillPaint.color = 0xFFFFFFFF.toInt()
            c.drawCircle(sx, sy, if (discovered) 5f else 6f, fillPaint)

            val labelText = if (discovered) "${sector.spec.name} • MAPPED" else sector.spec.name
            labelPaint.color = 0xCC090D12.toInt()
            c.drawText(labelText, sx + 2f, sy + 56f, labelPaint)
            labelPaint.color = rgb or 0xF5000000.toInt()
            c.drawText(labelText, sx, sy + 54f, labelPaint)
        }

        labelPaint.textSize = savedSize
        labelPaint.color = savedColor
    }

    override fun drawScreenAtmosphereLayer(
        c: Canvas,
        cw: Float,
        ch: Float,
        engine: GameEngine,
        preset: GraphicsPreset
    ) {
        val adaptive = engine.adaptiveProfile
        val maxRank = effectiveMaxRank(preset, engine)

        // Subtle animated drifting desert dust wisps across upper atmosphere (zero heap allocations)
        if (maxRank >= 2 && adaptive.allowAmbientDust) {
            val layout = Stage1DesertSceneLayout.getOrBuild(engine)
            val wisps = layout.dustWisps
            val t = engine.worldTime
            for (i in wisps.indices) {
                val wisp = wisps[i]
                val nx = ((wisp.baseX + t * wisp.speed) % 1.24f) - 0.12f
                val ny = wisp.baseY + sin(t * 0.6f + wisp.phase) * 0.02f
                val wx = nx * cw
                val wy = ny * ch
                shaderMatrix.reset()
                shaderMatrix.setScale(wisp.length, wisp.thickness)
                dustWispGradient.setLocalMatrix(shaderMatrix)
                gradPaint.shader = dustWispGradient
                gradPaint.alpha = wisp.alpha
                c.save()
                c.translate(wx, wy)
                c.rotate(-11f)
                c.drawOval(-wisp.length * 0.5f, -wisp.thickness * 0.5f, wisp.length * 0.5f, wisp.thickness * 0.5f, gradPaint)
                c.restore()
            }
            gradPaint.alpha = 255
            gradPaint.shader = null
        }

        if (preset != GraphicsPreset.LOW) {
            shaderMatrix.reset()
            shaderMatrix.setScale(cw, ch)
            warmWashGradient.setLocalMatrix(shaderMatrix)
            gradPaint.shader = warmWashGradient
            c.drawRect(0f, 0f, cw, ch, gradPaint)

            val rad = max(cw, ch) * 0.74f
            shaderMatrix.reset()
            shaderMatrix.setScale(rad, rad)
            shaderMatrix.postTranslate(cw * 0.5f, ch * 0.5f)
            vignetteGradient.setLocalMatrix(shaderMatrix)
            gradPaint.shader = vignetteGradient
            c.drawRect(0f, 0f, cw, ch, gradPaint)
            gradPaint.shader = null
        }
    }
}
