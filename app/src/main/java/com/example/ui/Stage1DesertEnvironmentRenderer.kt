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
import com.example.game.MapLandmarkKind
import com.example.game.MapLane
import com.example.game.Obstacle
import com.example.game.ObstacleKind
import com.example.game.ObstacleRole
import com.example.game.ResolvedStage1Sector
import com.example.game.Stage1DesertDecorItem
import com.example.game.Stage1DesertSceneLayout
import com.example.game.Stage1EnvironmentTextures
import com.example.game.Stage1PropVariant
import com.example.game.Stage1SurfaceKind
import com.example.game.StageMapTheme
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
    private val roofAlphaPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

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

        // 1. High-resolution wind-rippled desert sand foundation with warm golden desert wash
        if (gr > gl && gb > gt) {
            c.drawRect(gl, gt, gr, gb, s1Tex.sandRipplePaint)
            fillPaint.color = 0x1CC99A5B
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
                Stage1SurfaceKind.WIND_SAND_DRIFT -> s1Tex.sandRipplePaint
            }
            val tintOverlay = when (p.kind) {
                Stage1SurfaceKind.COMPACTED_DIRT -> 0x1E5E351A
                Stage1SurfaceKind.GRAVEL_BASIN -> 0x264D3C2B
                Stage1SurfaceKind.WEATHERED_STONE -> 0x186E5C45
                Stage1SurfaceKind.WIND_SAND_DRIFT -> 0x1AEFD49E
            }
            shaderLayerPaint.shader = srcPaint.shader
            shaderLayerPaint.colorFilter = srcPaint.colorFilter

            shaderLayerPaint.alpha = 68
            c.drawPath(p.ringOuterPath, shaderLayerPaint)
            if (maxRank >= 1) {
                shaderLayerPaint.alpha = 142
                c.drawPath(p.ringMidPath, shaderLayerPaint)
            }
            shaderLayerPaint.alpha = 218
            c.drawPath(p.ringInnerPath, shaderLayerPaint)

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

        // 5. Natural weathered asphalt crossroads with gravel shoulders & encroaching sand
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

        // 6. Vehicle convoy tire tracks & wind-drifted sand tongues overlapping road/pad boundaries
        if (maxRank >= 1) {
            val tracks = layout.tireTracks
            strokePaint.strokeWidth = 6f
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

            val drifts = layout.sandDrifts
            for (i in drifts.indices) {
                val d = drifts[i]
                if (presetRank(d.minPreset) > maxRank) continue
                if (d.x + d.maxExtent < viewL || d.x - d.maxExtent > viewR ||
                    d.y + d.maxExtent < viewT || d.y - d.maxExtent > viewB
                ) {
                    continue
                }
                shaderLayerPaint.shader = s1Tex.sandRipplePaint.shader
                shaderLayerPaint.colorFilter = s1Tex.sandRipplePaint.colorFilter
                shaderLayerPaint.alpha = if (d.isLightHighlight) 115 else 92
                c.drawPath(d.path, shaderLayerPaint)
                fillPaint.color = if (d.isLightHighlight) 0x16FCE7BE else 0x146B4F30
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

        // 9. Environmental storytelling props & barbed wire perimeters
        val accentArgb = BattlefieldArchitectureNative.accentArgbForTheme(StageMapTheme.DESERT_MILITARY)
        BattlefieldArchitectureNative.drawEnvProps(
            c, engine.mapEnvProps, tex, accentArgb, engine.worldTime, preset, viewL, viewT, viewR, viewB
        )
        val strips = engine.barbedWireStrips
        for (i in strips.indices) {
            val s = strips[i]
            if (s.x + s.w < viewL - 20f || s.x > viewR + 20f || s.y + 16f < viewT || s.y - 16f > viewB) continue
            drawDesertBarbedWire(c, s.x, s.y, s.w)
        }

        // 10. Decorative rocks, small stones, sparse desert plants & scattered debris (frustum culled + LOD scaled)
        val decor = layout.decorItems
        for (i in decor.indices) {
            val item = decor[i]
            if (presetRank(item.minPreset) > maxRank) continue
            val m = item.radius * 1.6f
            if (item.x + m < viewL || item.x - m > viewR || item.y + m < viewT || item.y - m > viewB) continue
            drawDesertDecorItem(c, item, engine.worldTime, preset)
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
        // Graded compacted-dirt road shoulders so tarmac transitions organically into desert sand
        val pad = 34f
        shaderLayerPaint.shader = s1Tex.compactedDirtPaint.shader
        shaderLayerPaint.colorFilter = s1Tex.compactedDirtPaint.colorFilter
        shaderLayerPaint.alpha = 135
        rect.set(lane.x - pad, lane.y - pad, lane.x + lane.w + pad, lane.y + lane.h + pad)
        c.drawRoundRect(rect, 32f, 32f, shaderLayerPaint)

        val shoulderPad = 14f
        shaderLayerPaint.alpha = 205
        rect.set(lane.x - shoulderPad, lane.y - shoulderPad, lane.x + lane.w + shoulderPad, lane.y + lane.h + shoulderPad)
        c.drawRoundRect(rect, 18f, 18f, shaderLayerPaint)

        // Core weathered asphalt surface
        val roadPaint = if (lane.isHorizontal) tex.roadHorizontalPaint else tex.roadVerticalPaint
        c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, roadPaint)

        // Dusty desert sun-bleach glaze
        fillPaint.color = 0x22B48752
        c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, fillPaint)

        // Worn curb edge lines (softer broken desert shoulder rather than heavy pure-black box)
        strokePaint.color = 0x6A261E16
        strokePaint.strokeWidth = 4f
        if (lane.isHorizontal) {
            c.drawLine(lane.x, lane.y + 2f, lane.x + lane.w, lane.y + 2f, strokePaint)
            c.drawLine(lane.x, lane.y + lane.h - 2f, lane.x + lane.w, lane.y + lane.h - 2f, strokePaint)
        } else {
            c.drawLine(lane.x + 2f, lane.y, lane.x + 2f, lane.y + lane.h, strokePaint)
            c.drawLine(lane.x + lane.w - 2f, lane.y, lane.x + lane.w - 2f, lane.y + lane.h, strokePaint)
        }

        // Faded ochre convoy center dashes
        fillPaint.color = 0x82DCB454.toInt()
        if (lane.isHorizontal) {
            var rx = lane.x + 40f
            while (rx < lane.x + lane.w - 44f) {
                c.drawRect(rx, lane.y + lane.h * 0.5f - 3f, rx + 44f, lane.y + lane.h * 0.5f + 3f, fillPaint)
                if (maxRank >= 2) {
                    fillPaint.color = 0x24C69D5E
                    c.drawRect(rx - 14f, lane.y + 18f, rx + 58f, lane.y + 22f, fillPaint)
                    c.drawRect(rx - 14f, lane.y + lane.h - 22f, rx + 58f, lane.y + lane.h - 18f, fillPaint)
                    fillPaint.color = 0x82DCB454.toInt()
                }
                rx += 112f
            }
        } else {
            var ry = lane.y + 40f
            while (ry < lane.y + lane.h - 44f) {
                c.drawRect(lane.x + lane.w * 0.5f - 3f, ry, lane.x + lane.w * 0.5f + 3f, ry + 44f, fillPaint)
                if (maxRank >= 2) {
                    fillPaint.color = 0x24C69D5E
                    c.drawRect(lane.x + 18f, ry - 14f, lane.x + 22f, ry + 58f, fillPaint)
                    c.drawRect(lane.x + lane.w - 22f, ry - 14f, lane.x + lane.w - 18f, ry + 58f, fillPaint)
                    fillPaint.color = 0x82DCB454.toInt()
                }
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

    private fun drawDesertBarbedWire(c: Canvas, x: Float, y: Float, length: Float) {
        fillPaint.color = 0x421E160E
        c.drawRect(x - 4f, y - 5f, x + length + 4f, y + 7f, fillPaint)
        strokePaint.color = 0x994A4035.toInt()
        strokePaint.strokeWidth = 2.2f
        c.drawLine(x, y, x + length, y, strokePaint)
        strokePaint.strokeWidth = 1.6f
        var wx = x
        while (wx < x + length - 12f) {
            c.drawCircle(wx + 6f, y, 6.2f, strokePaint)
            wx += 13f
        }
    }

    private fun drawDesertDecorItem(
        c: Canvas,
        item: Stage1DesertDecorItem,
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
                if (preset.showShadows) {
                    fillPaint.color = 0x56161009
                    c.drawOval(-r * 0.7f + 7f, -r * 0.55f + 8f, r * 0.95f + 7f, r * 0.85f + 8f, fillPaint)
                }
                // Windblown sand drift crescent tucked at base of rock
                fillPaint.color = 0x62E7C58B
                c.drawOval(-r * 1.05f, -r * 0.72f, r * 0.75f, r * 0.85f, fillPaint)

                drawFacetedRock(c, -r * 0.14f, -r * 0.08f, r * 0.82f, r * 0.62f, item.colorDark, item.colorMid, item.colorLight)
                drawFacetedRock(c, r * 0.46f, r * 0.28f, r * 0.42f, r * 0.34f, item.colorDark, item.colorMid, item.colorLight)
            }
            Stage1PropVariant.PEBBLE_SCATTER -> {
                fillPaint.color = item.colorDark
                c.drawCircle(-r * 0.4f, -r * 0.2f, r * 0.26f, fillPaint)
                c.drawCircle(r * 0.3f, r * 0.3f, r * 0.22f, fillPaint)
                fillPaint.color = item.colorMid
                c.drawCircle(r * 0.12f, -r * 0.35f, r * 0.18f, fillPaint)
                fillPaint.color = item.colorLight
                c.drawCircle(-r * 0.15f, r * 0.42f, r * 0.14f, fillPaint)
            }
            Stage1PropVariant.DESERT_SCRUB -> {
                if (preset.showShadows) {
                    fillPaint.color = 0x4E16110B
                    c.drawCircle(5f, 6f, r * 0.88f, fillPaint)
                }
                val lobes = 6 + (item.seed % 3)
                for (k in 0 until lobes) {
                    val a = (k.toFloat() / lobes) * 2f * PI.toFloat()
                    val lx = cos(a) * r * 0.36f
                    val ly = sin(a) * r * 0.36f
                    fillPaint.color = if (k % 2 == 0) item.colorDark else item.colorMid
                    c.drawCircle(lx, ly, r * 0.42f, fillPaint)
                }
                fillPaint.color = item.colorLight
                c.drawCircle(-r * 0.16f, -r * 0.16f, r * 0.34f, fillPaint)
            }
            Stage1PropVariant.DRY_AGAVE -> {
                if (preset.showShadows) {
                    fillPaint.color = 0x4C16110B
                    c.drawCircle(4f, 5f, r * 0.82f, fillPaint)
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
                    fillPaint.color = 0x4E16100A
                    c.drawRect(-r * 0.55f + 4f, -r * 0.35f + 5f, r * 0.55f + 4f, r * 0.35f + 5f, fillPaint)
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

    private fun drawFacetedRock(
        c: Canvas,
        ox: Float,
        oy: Float,
        rx: Float,
        ry: Float,
        darkCol: Int,
        midCol: Int,
        lightCol: Int
    ) {
        tmpPath.reset()
        tmpPath.moveTo(ox - rx * 0.85f, oy - ry * 0.18f)
        tmpPath.lineTo(ox - rx * 0.18f, oy - ry * 0.92f)
        tmpPath.lineTo(ox + rx * 0.86f, oy - ry * 0.32f)
        tmpPath.lineTo(ox + rx * 0.72f, oy + ry * 0.78f)
        tmpPath.lineTo(ox - rx * 0.36f, oy + ry * 0.90f)
        tmpPath.close()
        fillPaint.color = darkCol
        c.drawPath(tmpPath, fillPaint)

        tmpPath.reset()
        tmpPath.moveTo(ox - rx * 0.85f, oy - ry * 0.18f)
        tmpPath.lineTo(ox - rx * 0.18f, oy - ry * 0.92f)
        tmpPath.lineTo(ox + rx * 0.86f, oy - ry * 0.32f)
        tmpPath.lineTo(ox + rx * 0.05f, oy + ry * 0.10f)
        tmpPath.close()
        fillPaint.color = midCol
        c.drawPath(tmpPath, fillPaint)

        strokePaint.color = lightCol
        strokePaint.strokeWidth = 2.0f
        c.drawLine(ox - rx * 0.80f, oy - ry * 0.18f, ox - rx * 0.18f, oy - ry * 0.90f, strokePaint)
        c.drawLine(ox - rx * 0.18f, oy - ry * 0.90f, ox + rx * 0.80f, oy - ry * 0.32f, strokePaint)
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
        if (preset == GraphicsPreset.LOW) return
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context ?: appContext)
        val obstacles = engine.obstacles
        for (i in obstacles.indices) {
            val o = obstacles[i]
            if (o.hitFlash > 0.1f) continue
            if (o.x + o.w < viewL - 40f || o.x > viewR + 40f || o.y + o.h < viewT - 40f || o.y > viewB + 40f) {
                continue
            }

            when {
                o.role == ObstacleRole.COMPOUND_WALL || o.role == ObstacleRole.COVER_WALL -> {
                    // Warm sandstone dust settling along parapet top & base corners
                    fillPaint.color = 0x2AE5B87A
                    c.drawRect(o.x + 2f, o.y + 2f, o.x + o.w - 2f, min(o.y + o.h - 2f, o.y + 10f), fillPaint)
                    shaderLayerPaint.shader = s1Tex.sandRipplePaint.shader
                    shaderLayerPaint.colorFilter = s1Tex.sandRipplePaint.colorFilter
                    shaderLayerPaint.alpha = 85
                    c.drawRect(o.x - 4f, o.y + o.h - 4f, o.x + o.w * 0.45f, o.y + o.h + 5f, shaderLayerPaint)
                }
                o.kind == ObstacleKind.BUILDING || o.role == ObstacleRole.BUNKER_STRUCTURE -> {
                    // Desert bunker roof trim, khaki sun-tarp awning & weathered edge glaze
                    fillPaint.color = 0x24C99A5B
                    c.drawRect(o.x + 4f, o.y + 4f, o.x + o.w - 4f, o.y + o.h - 4f, fillPaint)
                    if (o.w >= 88f && o.h >= 72f) {
                        val tx = o.x + o.w * 0.52f
                        val ty = o.y + 14f
                        val tw = (o.w * 0.34f).coerceAtMost(58f)
                        val th = (o.h * 0.32f).coerceAtMost(40f)
                        fillPaint.color = 0x8A78633C.toInt()
                        c.drawRect(tx, ty, tx + tw, ty + th, fillPaint)
                        strokePaint.color = 0x993E301C.toInt()
                        strokePaint.strokeWidth = 2f
                        c.drawRect(tx, ty, tx + tw, ty + th, strokePaint)
                    }
                    strokePaint.color = 0x4DFDE6C4
                    strokePaint.strokeWidth = 2f
                    c.drawLine(o.x + 3f, o.y + 3f, o.x + o.w - 3f, o.y + 3f, strokePaint)
                    c.drawLine(o.x + 3f, o.y + 3f, o.x + 3f, o.y + o.h - 3f, strokePaint)
                }
                o.kind == ObstacleKind.SANDBAG || o.kind == ObstacleKind.CONCRETE -> {
                    // Fine sand drift dusted on top-left leeward shoulder
                    fillPaint.color = 0x36EAC484
                    c.drawRect(o.x + 2f, o.y + 2f, o.x + o.w * 0.65f, o.y + 7f, fillPaint)
                }
            }
        }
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
        if (preset == GraphicsPreset.LOW) return
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context ?: appContext)
        val zones = engine.mapFloorZones
        val baseRoofPaint = tex.roofPaintFor(BattlefieldArchitectureNative.obstacleStyleForTheme(StageMapTheme.DESERT_MILITARY))

        for (i in zones.indices) {
            val fz = zones[i]
            if (!RoofVisibilityResolver.isRoofEligible(fz, StageMapTheme.DESERT_MILITARY)) continue
            if (fz.x + fz.w < viewL - 50f || fz.x > viewR + 50f || fz.y + fz.h < viewT - 50f || fz.y > viewB + 50f) {
                continue
            }
            val targetAlpha = RoofVisibilityResolver.targetAlphaFor(
                zone = fz,
                playerX = engine.player.x,
                playerY = engine.player.y,
                enemies = engine.enemies,
                pickups = engine.pickups
            )
            val alphaInt = (targetAlpha * 255f).toInt().coerceIn(0, 255)
            val cw = fz.w * 0.32f
            val ch = fz.h * 0.25f

            val saveCount = c.saveLayerAlpha(fz.x - 18f, fz.y - 18f, fz.x + fz.w + 28f, fz.y + fz.h + 28f, alphaInt)
            try {
                if (preset.showShadows) {
                    fillPaint.color = 0x5A120D08
                    c.drawRect(fz.x + 12f, fz.y + 14f, fz.x + fz.w + 12f, fz.y + ch + 14f, fillPaint)
                    c.drawRect(fz.x + 12f, fz.y + fz.h - ch + 14f, fz.x + fz.w + 12f, fz.y + fz.h + 14f, fillPaint)
                }

                // North sunshade roof overhang + corner guard awnings
                drawDesertRoofDeck(c, fz.x, fz.y, fz.w, ch, baseRoofPaint, s1Tex, engine.worldTime, hasSolar = true)
                drawDesertRoofDeck(c, fz.x, fz.y + fz.h - ch, cw, ch, baseRoofPaint, s1Tex, engine.worldTime, hasSolar = false)
                drawDesertRoofDeck(c, fz.x + fz.w - cw, fz.y + fz.h - ch, cw, ch, baseRoofPaint, s1Tex, engine.worldTime, hasSolar = false)
            } finally {
                c.restoreToCount(saveCount)
            }
        }
    }

    private fun drawDesertRoofDeck(
        c: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        roofPaint: Paint,
        s1Tex: Stage1EnvironmentTextures,
        worldTime: Float,
        hasSolar: Boolean
    ) {
        if (w < 24f || h < 20f) return
        roofAlphaPaint.shader = roofPaint.shader
        roofAlphaPaint.colorFilter = roofPaint.colorFilter
        c.drawRect(x, y, x + w, y + h, roofAlphaPaint)

        // Desert dust accumulation & warm sandstone tone glaze along roof edges
        fillPaint.color = 0x2EA68152
        c.drawRect(x, y, x + w, y + h, fillPaint)

        // Beveled desert parapet frame
        strokePaint.color = 0xFF3E3427.toInt()
        strokePaint.strokeWidth = 6f
        c.drawRect(x + 2f, y + 2f, x + w - 2f, y + h - 2f, strokePaint)
        strokePaint.color = 0x62FDE6C4
        strokePaint.strokeWidth = 2f
        c.drawLine(x + 2f, y + 2f, x + w - 2f, y + 2f, strokePaint)
        c.drawLine(x + 2f, y + 2f, x + 2f, y + h - 2f, strokePaint)

        // Sand-drift strip along top parapet
        shaderLayerPaint.shader = s1Tex.sandRipplePaint.shader
        shaderLayerPaint.colorFilter = s1Tex.sandRipplePaint.colorFilter
        shaderLayerPaint.alpha = 95
        c.drawRect(x + 6f, y + 4f, x + w - 6f, y + 14f, shaderLayerPaint)

        // Rooftop AC louvers, fan turbine & desert tactical tarp panel
        if (w >= 90f && h >= 44f) {
            val vx = x + 18f
            val vy = y + h * 0.28f
            val vw = min(56f, w * 0.20f)
            val vh = max(18f, h * 0.44f)
            fillPaint.color = 0xFF211C17.toInt()
            c.drawRect(vx, vy, vx + vw, vy + vh, fillPaint)
            strokePaint.color = 0xFF7B6952.toInt()
            strokePaint.strokeWidth = 1.8f
            c.drawRect(vx, vy, vx + vw, vy + vh, strokePaint)

            if (hasSolar && w >= 240f) {
                // Desert solar array + khaki canvas shade panel
                val spx = x + w * 0.36f
                val spy = y + h * 0.24f
                fillPaint.color = 0xFF7B643D.toInt()
                c.drawRect(spx, spy, spx + 86f, spy + h * 0.52f, fillPaint)
                strokePaint.color = 0xFF3A2E1E.toInt()
                strokePaint.strokeWidth = 2f
                c.drawRect(spx, spy, spx + 86f, spy + h * 0.52f, strokePaint)

                val sx2 = spx + 104f
                if (sx2 + 72f < x + w - 70f) {
                    fillPaint.color = 0xFF17273E.toInt()
                    c.drawRect(sx2, spy, sx2 + 72f, spy + h * 0.48f, fillPaint)
                    strokePaint.color = 0xFF547294.toInt()
                    c.drawRect(sx2, spy, sx2 + 72f, spy + h * 0.48f, strokePaint)
                }
            }

            if (w >= 160f) {
                val fanR = min(14f, h * 0.30f)
                val fcx = x + w - 42f
                val fcy = y + h * 0.52f
                fillPaint.color = 0xFF171410.toInt()
                c.drawCircle(fcx, fcy, fanR, fillPaint)
                strokePaint.color = 0xFF7A6854.toInt()
                strokePaint.strokeWidth = 2f
                c.drawCircle(fcx, fcy, fanR, strokePaint)
                c.save()
                c.rotate(worldTime * 110f, fcx, fcy)
                strokePaint.color = 0xFFC5B49A.toInt()
                strokePaint.strokeWidth = 2.6f
                c.drawLine(fcx - fanR * 0.72f, fcy, fcx + fanR * 0.72f, fcy, strokePaint)
                c.drawLine(fcx, fcy - fanR * 0.72f, fcx, fcy + fanR * 0.72f, strokePaint)
                c.restore()
            }
        }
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
