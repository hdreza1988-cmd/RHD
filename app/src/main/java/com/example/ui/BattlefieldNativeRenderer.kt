package com.example.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import com.example.game.BattlefieldTextures
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.MapLandmark
import com.example.game.MapLandmarkKind
import com.example.game.MapLane
import com.example.game.MapLaneKind
import com.example.game.PickupKind
import com.example.game.StageMapTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * High-detail true 90-degree top-down world renderer operating directly on
 * [android.graphics.Canvas] with reusable Paint/Path/RectF instances and frustum culling.
 *
 * Shared directly between live Compose gameplay (`BattlefieldCanvas`) and headless
 * Robolectric screenshot verification (`BattlefieldVisualVerificationTest`).
 */
internal object BattlefieldNativeRenderer {
    private val rect = RectF()
    private val tmpPath = Path()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shaderMatrix = android.graphics.Matrix()
    private val cachedVignetteGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x00000000, 0x520C0A08),
        null,
        Shader.TileMode.CLAMP
    )
    private val cachedSunShaftGradients = HashMap<Int, LinearGradient>(12)
    private val cachedAtmosphereGradients = HashMap<Long, LinearGradient>(12)

    private fun sunShaftGradientFor(argb: Int): LinearGradient {
        cachedSunShaftGradients[argb]?.let { return it }
        val rgb = argb and 0x00FFFFFF
        val a1 = (argb ushr 24) and 0xFF
        val a2 = (a1 * 0.42f).toInt()
        val grad = LinearGradient(
            0f, 0f, 1f, 1f,
            intArrayOf(rgb or (a1 shl 24), rgb or (a2 shl 24), 0x00000000),
            null,
            Shader.TileMode.CLAMP
        )
        cachedSunShaftGradients[argb] = grad
        return grad
    }

    private fun atmosphereGradientFor(topArgb: Int, bottomArgb: Int): LinearGradient {
        val key = (topArgb.toLong() shl 32) or (bottomArgb.toLong() and 0xFFFFFFFFL)
        cachedAtmosphereGradients[key]?.let { return it }
        val grad = LinearGradient(
            0f, 0f, 1f, 1f,
            intArrayOf(topArgb, 0x00000000, bottomArgb),
            null,
            Shader.TileMode.CLAMP
        )
        cachedAtmosphereGradients[key] = grad
        return grad
    }

    private val defaultLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = 24f
    }

    fun drawWorldTerrain(
        c: Canvas,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        labelPaint: Paint = defaultLabelPaint,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        val customRenderer = StageVisualPipelineRegistry.rendererFor(engine.currentStage)
        if (customRenderer != null) {
            customRenderer.drawWorldTerrainLayer(
                c = c,
                context = tex.appContext,
                engine = engine,
                tex = tex,
                preset = preset,
                labelPaint = labelPaint,
                viewL = viewL,
                viewT = viewT,
                viewR = viewR,
                viewB = viewB
            )
            return
        }

        val w = engine.worldWidth
        val h = engine.worldHeight
        val theme = engine.currentStage.mapTheme
        val accentArgb = BattlefieldArchitectureNative.accentArgbForTheme(theme)
        val style = BattlefieldArchitectureNative.obstacleStyleForTheme(theme)

        // 1. Real photorealistic seamless ground texture (clipped to visible camera bounds for speed)
        val gl = max(0f, viewL)
        val gt = max(0f, viewT)
        val gr = min(w, viewR)
        val gb = min(h, viewB)
        if (gr > gl && gb > gt) {
            c.drawRect(gl, gt, gr, gb, tex.groundPaintFor(theme))
            fillPaint.color = theme.groundTint.toArgb()
            c.drawRect(gl, gt, gr, gb, fillPaint)
        }

        // 2. Subtle biome-specific organic terrain contours & grime variation (frustum culled)
        val patches = engine.groundPatches
        if (preset.showGroundDecals) {
            val darkPatch = when (theme) {
                StageMapTheme.ALIEN_JUNGLE -> 0x30091E12
                StageMapTheme.ARCTIC_RESEARCH -> 0x263E6887
                StageMapTheme.SECRET_LABORATORY -> 0x260A1D2B
                StageMapTheme.ALIEN_DOMINION -> 0x32100B26
                StageMapTheme.ALIEN_MOTHERSHIP -> 0x361A0812
                else -> 0x26382A1A
            }
            val lightPatch = when (theme) {
                StageMapTheme.ALIEN_JUNGLE -> 0x1A22A06B
                StageMapTheme.ARCTIC_RESEARCH -> 0x2EEAF6FF
                StageMapTheme.SECRET_LABORATORY -> 0x1638BDF8
                StageMapTheme.ALIEN_DOMINION -> 0x1AA78BFA
                StageMapTheme.ALIEN_MOTHERSHIP -> 0x1AFB7185
                StageMapTheme.INDUSTRIAL_COMPLEX -> 0x18EA580C
                else -> 0x1ADFC295
            }
            for (i in patches.indices) {
                val p = patches[i]
                if (p.isScrub) continue
                if (p.x + p.rx < viewL - 20f || p.x - p.rx > viewR + 20f || p.y + p.ry < viewT - 20f || p.y - p.ry > viewB + 20f) {
                    continue
                }
                c.save()
                c.rotate((p.rotation * 180f / PI).toFloat(), p.x, p.y)
                fillPaint.color = if (p.isDark) darkPatch else lightPatch
                rect.set(p.x - p.rx, p.y - p.ry, p.x + p.rx, p.y + p.ry)
                c.drawOval(rect, fillPaint)
                c.restore()
            }
        }

        // 3. Textured chapter-specific tactical pads / clearings / facility decks
        val padBorder = (theme.laneEdgeArgb and 0x00FFFFFF) or 0xC4000000.toInt()
        val padPaint = when (theme) {
            StageMapTheme.DESERT_MILITARY, StageMapTheme.RUINED_CITY -> tex.concretePaint
            else -> tex.wallPaintFor(style)
        }
        val pads = engine.concretePads
        for (i in pads.indices) {
            val pad = pads[i]
            if (pad.x + pad.w < viewL - 20f || pad.x > viewR + 20f || pad.y + pad.h < viewT - 20f || pad.y > viewB + 20f) {
                continue
            }
            if (preset.showShadows) {
                fillPaint.color = 0x5607080A
                rect.set(pad.x - 6f, pad.y - 6f, pad.x + pad.w + 9f, pad.y + pad.h + 9f)
                c.drawRoundRect(rect, 8f, 8f, fillPaint)
            }
            c.drawRect(pad.x, pad.y, pad.x + pad.w, pad.y + pad.h, padPaint)
            // Subtle biome wear glaze so concrete pad integrates organically with ground
            fillPaint.color = when (theme) {
                StageMapTheme.DESERT_MILITARY -> 0x1A2E251A
                StageMapTheme.RUINED_CITY -> 0x38201E1B
                StageMapTheme.ARCTIC_RESEARCH -> 0x26263A4A
                else -> 0x3210141A
            }
            c.drawRect(pad.x, pad.y, pad.x + pad.w, pad.y + pad.h, fillPaint)
            // Top-left bevel highlight & bottom-right edge shadow
            strokePaint.strokeWidth = 2.4f
            strokePaint.color = 0x42E2E8F0
            c.drawLine(pad.x + 2f, pad.y + 2f, pad.x + pad.w - 2f, pad.y + 2f, strokePaint)
            c.drawLine(pad.x + 2f, pad.y + 2f, pad.x + 2f, pad.y + pad.h - 2f, strokePaint)
            strokePaint.color = padBorder
            strokePaint.strokeWidth = 4f
            c.drawRect(pad.x, pad.y, pad.x + pad.w, pad.y + pad.h, strokePaint)
        }

        // 4. Recessed compound/room floor zones with real textures, bevel AO & stencil labels
        BattlefieldArchitectureNative.drawFloorZones(
            c, engine.mapFloorZones, tex, accentArgb, preset, labelPaint, viewL, viewT, viewR, viewB
        )

        // 5. Chapter-specific lane network (culled)
        val lanes = engine.mapLanes
        for (i in lanes.indices) {
            val lane = lanes[i]
            if (lane.x + lane.w < viewL - 20f || lane.x > viewR + 20f || lane.y + lane.h < viewT - 20f || lane.y > viewB + 20f) {
                continue
            }
            drawChapterLane(c, lane, tex, engine.worldTime, preset)
        }

        // 6. Chapter-specific landmarks (culled)
        val landmarks = engine.mapLandmarks
        for (i in landmarks.indices) {
            val lm = landmarks[i]
            if (lm.x + lm.radius < viewL - 30f || lm.x - lm.radius > viewR + 30f || lm.y + lm.radius < viewT - 30f || lm.y - lm.radius > viewB + 30f) {
                continue
            }
            drawChapterLandmark(c, lm, tex, engine.worldTime, preset)
        }

        // 7. Ground-level environmental storytelling props (culled)
        BattlefieldArchitectureNative.drawEnvProps(
            c, engine.mapEnvProps, tex, accentArgb, engine.worldTime, preset, viewL, viewT, viewR, viewB
        )

        // 8. Perimeter strips styled per biome (culled)
        val stripColor = when (theme) {
            StageMapTheme.ALIEN_JUNGLE -> 0xAA22C55E.toInt()
            StageMapTheme.ARCTIC_RESEARCH -> 0xAA7DD3FC.toInt()
            StageMapTheme.SECRET_LABORATORY -> 0xAA22D3EE.toInt()
            StageMapTheme.ALIEN_DOMINION -> 0xAAA78BFA.toInt()
            StageMapTheme.ALIEN_MOTHERSHIP -> 0xAAFB7185.toInt()
            else -> 0x99383633.toInt()
        }
        val strips = engine.barbedWireStrips
        for (i in strips.indices) {
            val s = strips[i]
            if (s.x + s.w < viewL - 20f || s.x > viewR + 20f || s.y + 16f < viewT || s.y - 16f > viewB) {
                continue
            }
            drawBarbedWireStrip(c, s.x, s.y, s.w, stripColor)
        }

        // 9. Biome-authentic layered foliage / rubble / ice shards / spore crystals (never on roads or clean room floors)
        val scrubDark = when (theme) {
            StageMapTheme.ALIEN_JUNGLE -> 0xFF0E3B24.toInt()
            StageMapTheme.ARCTIC_RESEARCH -> 0xFF476980.toInt()
            StageMapTheme.RUINED_CITY, StageMapTheme.INDUSTRIAL_COMPLEX -> 0xFF2B2825.toInt()
            StageMapTheme.SECRET_LABORATORY -> 0xFF163242.toInt()
            StageMapTheme.ALIEN_DOMINION -> 0xFF28154D.toInt()
            StageMapTheme.ALIEN_MOTHERSHIP -> 0xFF4A1024.toInt()
            StageMapTheme.DESERT_FRONTIER -> 0xFF5A341E.toInt()
            StageMapTheme.MOUNTAIN_FORTRESS -> 0xFF333D4A.toInt()
            else -> 0xFF4B4229.toInt()
        }
        val scrubLight = when (theme) {
            StageMapTheme.ALIEN_JUNGLE -> 0xFF1E754E.toInt()
            StageMapTheme.ARCTIC_RESEARCH -> 0xFF9AC0D8.toInt()
            StageMapTheme.RUINED_CITY, StageMapTheme.INDUSTRIAL_COMPLEX -> 0xFF575049.toInt()
            StageMapTheme.SECRET_LABORATORY -> 0xFF2A5B73.toInt()
            StageMapTheme.ALIEN_DOMINION -> 0xFF6B4BB5.toInt()
            StageMapTheme.ALIEN_MOTHERSHIP -> 0xFF9E2C4C.toInt()
            StageMapTheme.DESERT_FRONTIER -> 0xFF8C5332.toInt()
            StageMapTheme.MOUNTAIN_FORTRESS -> 0xFF5A6778.toInt()
            else -> 0xFF70643C.toInt()
        }
        val zones = engine.mapFloorZones
        for (idx in patches.indices) {
            val p = patches[idx]
            if (!p.isScrub) continue
            if (p.x + p.rx < viewL - 24f || p.x - p.rx > viewR + 24f || p.y + p.ry < viewT - 24f || p.y - p.ry > viewB + 24f) {
                continue
            }
            // Skip placing natural debris inside clean room/facility FloorZones or on roads
            var insideRoom = false
            for (z in zones.indices) {
                val fz = zones[z]
                if (p.x in (fz.x + 8f)..(fz.x + fz.w - 8f) && p.y in (fz.y + 8f)..(fz.y + fz.h - 8f)) {
                    insideRoom = true
                    break
                }
            }
            if (insideRoom && theme != StageMapTheme.RUINED_CITY) continue
            if (theme == StageMapTheme.SECRET_LABORATORY) continue

            val sway = if (preset == GraphicsPreset.LOW) 0f else sin(engine.worldTime * 2.0f + idx * 0.7f) * 1.6f
            val baseR = max(8f, min(p.rx, p.ry))
            drawBiomeClutterCluster(c, p.x, p.y, baseR, p.rotation, idx, theme, scrubDark, scrubLight, accentArgb, sway, preset.showShadows)
        }
    }

    internal fun drawBiomeClutterCluster(
        c: Canvas,
        x: Float,
        y: Float,
        r: Float,
        rot: Float,
        seed: Int,
        theme: StageMapTheme,
        darkCol: Int,
        lightCol: Int,
        accentArgb: Int,
        sway: Float,
        showShadows: Boolean
    ) {
        c.save()
        c.translate(x + sway, y)
        c.rotate((rot * 180f / PI).toFloat())
        when (theme) {
            StageMapTheme.ALIEN_JUNGLE -> {
                // Multi-frond tropical fern / alien flora cluster
                val fronds = 5 + (seed % 3)
                if (showShadows) {
                    fillPaint.color = 0x55060C08
                    c.drawCircle(5f, 6f, r * 0.92f, fillPaint)
                }
                for (k in 0 until fronds) {
                    val ang = (k.toFloat() / fronds) * 360f + (seed % 19)
                    c.save()
                    c.rotate(ang)
                    tmpPath.reset()
                    tmpPath.moveTo(0f, -r * 0.14f)
                    tmpPath.lineTo(r * 1.05f, 0f)
                    tmpPath.lineTo(0f, r * 0.14f)
                    tmpPath.close()
                    fillPaint.color = if (k % 2 == 0) darkCol else lightCol
                    c.drawPath(tmpPath, fillPaint)
                    strokePaint.color = (accentArgb and 0x00FFFFFF) or 0x42000000
                    strokePaint.strokeWidth = 1.2f
                    c.drawLine(0f, 0f, r * 0.85f, 0f, strokePaint)
                    c.restore()
                }
                fillPaint.color = (accentArgb and 0x00FFFFFF) or 0x6A000000
                c.drawCircle(0f, 0f, r * 0.16f, fillPaint)
            }
            StageMapTheme.ARCTIC_RESEARCH -> {
                // Sharp angular ice/frost rock shards
                drawAngularRock(c, 0f, 0f, r * 0.95f, r * 0.65f, darkCol, lightCol, 0x7ADDF2FF, showShadows)
                drawAngularRock(c, r * 0.45f, -r * 0.25f, r * 0.48f, r * 0.36f, darkCol, 0xFFB8D6EB.toInt(), 0x88FFFFFF.toInt(), showShadows)
            }
            StageMapTheme.ALIEN_DOMINION, StageMapTheme.ALIEN_MOTHERSHIP -> {
                // Irregular jagged obsidian/chitin crystal shard cluster with soft emissive aura
                gradPaint.shader = RadialGradient(
                    0f, 0f, r * 1.45f,
                    intArrayOf((accentArgb and 0x00FFFFFF) or 0x38000000, 0x00000000),
                    null, Shader.TileMode.CLAMP
                )
                c.drawCircle(0f, 0f, r * 1.45f, gradPaint)
                gradPaint.shader = null
                drawAngularRock(c, 0f, 0f, r * 0.85f, r * 0.55f, darkCol, lightCol, (accentArgb and 0x00FFFFFF) or 0x75000000, showShadows)
                drawAngularRock(c, -r * 0.38f, r * 0.30f, r * 0.48f, r * 0.34f, 0xFF14101E.toInt(), darkCol, (accentArgb and 0x00FFFFFF) or 0x5A000000, showShadows)
            }
            StageMapTheme.DESERT_MILITARY, StageMapTheme.DESERT_FRONTIER -> {
                // Dry rock cluster + sparse dark desert twigs (no smooth jellybeans!)
                drawAngularRock(c, -r * 0.15f, -r * 0.10f, r * 0.72f, r * 0.52f, darkCol, lightCol, 0x36F0D6A8, showShadows)
                drawAngularRock(c, r * 0.46f, r * 0.26f, r * 0.38f, r * 0.28f, darkCol, lightCol, 0x2AE8CFA2, showShadows)
                strokePaint.color = 0xFF423D22.toInt()
                strokePaint.strokeWidth = 2f
                c.drawLine(-r * 0.55f, r * 0.40f, r * 0.12f, -r * 0.25f, strokePaint)
                c.drawLine(-r * 0.22f, r * 0.52f, r * 0.25f, r * 0.12f, strokePaint)
            }
            else -> {
                // Industrial / Ruined City / Mountain: broken angular concrete rubble & rebar bits
                drawAngularRock(c, 0f, 0f, r * 0.82f, r * 0.58f, darkCol, lightCol, 0x38D6D3D1, showShadows)
                drawAngularRock(c, -r * 0.45f, r * 0.32f, r * 0.42f, r * 0.30f, darkCol, lightCol, 0x28CBD5E1, showShadows)
                if (theme == StageMapTheme.RUINED_CITY || theme == StageMapTheme.INDUSTRIAL_COMPLEX) {
                    strokePaint.color = 0xFF1F1C19.toInt()
                    strokePaint.strokeWidth = 1.8f
                    c.drawLine(-r * 0.6f, -r * 0.3f, r * 0.65f, r * 0.15f, strokePaint)
                }
            }
        }
        c.restore()
    }

    private fun drawAngularRock(
        c: Canvas,
        ox: Float,
        oy: Float,
        rx: Float,
        ry: Float,
        darkCol: Int,
        lightCol: Int,
        rimCol: Int,
        showShadows: Boolean
    ) {
        if (showShadows) {
            tmpPath.reset()
            tmpPath.moveTo(ox - rx * 0.85f + 5f, oy - ry * 0.2f + 6f)
            tmpPath.lineTo(ox - rx * 0.15f + 5f, oy - ry * 0.95f + 6f)
            tmpPath.lineTo(ox + rx * 0.88f + 5f, oy - ry * 0.35f + 6f)
            tmpPath.lineTo(ox + rx * 0.72f + 5f, oy + ry * 0.78f + 6f)
            tmpPath.lineTo(ox - rx * 0.32f + 5f, oy + ry * 0.92f + 6f)
            tmpPath.close()
            fillPaint.color = 0x6206080A
            c.drawPath(tmpPath, fillPaint)
        }
        tmpPath.reset()
        tmpPath.moveTo(ox - rx * 0.85f, oy - ry * 0.2f)
        tmpPath.lineTo(ox - rx * 0.15f, oy - ry * 0.95f)
        tmpPath.lineTo(ox + rx * 0.88f, oy - ry * 0.35f)
        tmpPath.lineTo(ox + rx * 0.72f, oy + ry * 0.78f)
        tmpPath.lineTo(ox - rx * 0.32f, oy + ry * 0.92f)
        tmpPath.close()
        fillPaint.color = darkCol
        c.drawPath(tmpPath, fillPaint)

        // Lit top-left facet
        tmpPath.reset()
        tmpPath.moveTo(ox - rx * 0.85f, oy - ry * 0.2f)
        tmpPath.lineTo(ox - rx * 0.15f, oy - ry * 0.95f)
        tmpPath.lineTo(ox + rx * 0.88f, oy - ry * 0.35f)
        tmpPath.lineTo(ox + rx * 0.05f, oy + ry * 0.08f)
        tmpPath.close()
        fillPaint.color = lightCol
        c.drawPath(tmpPath, fillPaint)

        strokePaint.color = rimCol
        strokePaint.strokeWidth = 1.6f
        c.drawLine(ox - rx * 0.82f, oy - ry * 0.2f, ox - rx * 0.15f, oy - ry * 0.92f, strokePaint)
        c.drawLine(ox - rx * 0.15f, oy - ry * 0.92f, ox + rx * 0.84f, oy - ry * 0.35f, strokePaint)
    }

    internal fun drawChapterLane(
        c: Canvas,
        lane: MapLane,
        tex: BattlefieldTextures,
        worldTime: Float,
        preset: GraphicsPreset
    ) {
        val pulse = if (preset == GraphicsPreset.LOW) 0.65f else (0.45f + 0.45f * sin(worldTime * 3.1f)).coerceIn(0.25f, 1f)
        when (lane.kind) {
            MapLaneKind.ASPHALT_ROAD, MapLaneKind.RUINED_AVENUE -> {
                c.drawRect(
                    lane.x, lane.y, lane.x + lane.w, lane.y + lane.h,
                    if (lane.isHorizontal) tex.roadHorizontalPaint else tex.roadVerticalPaint
                )
                // Dark road curb edge shadow
                strokePaint.color = 0x88101214.toInt()
                strokePaint.strokeWidth = 6f
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, strokePaint)
                fillPaint.color = if (lane.kind == MapLaneKind.RUINED_AVENUE) 0x6AD6D3D1 else 0x8CD9B24A.toInt()
                if (lane.isHorizontal) {
                    var rx = lane.x + 36f
                    while (rx < lane.x + lane.w - 40f) {
                        c.drawRect(rx, lane.y + lane.h * 0.5f - 3f, rx + 46f, lane.y + lane.h * 0.5f + 3f, fillPaint)
                        rx += 108f
                    }
                } else {
                    var ry = lane.y + 36f
                    while (ry < lane.y + lane.h - 40f) {
                        c.drawRect(lane.x + lane.w * 0.5f - 3f, ry, lane.x + lane.w * 0.5f + 3f, ry + 46f, fillPaint)
                        ry += 108f
                    }
                }
            }
            MapLaneKind.ROOT_PATH -> {
                rect.set(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h)
                fillPaint.color = 0xFF211A12.toInt()
                c.drawRoundRect(rect, 30f, 30f, fillPaint)
                c.save()
                tmpPath.reset()
                tmpPath.addRoundRect(rect, 30f, 30f, Path.Direction.CW)
                c.clipPath(tmpPath)
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, tex.sandbagPaint)
                fillPaint.color = 0xAA161D15.toInt()
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, fillPaint)
                c.restore()
                strokePaint.color = 0x6634D399
                strokePaint.strokeWidth = 3f
                rect.set(lane.x + 6f, lane.y + 6f, max(lane.x + 10f, lane.x + lane.w - 6f), max(lane.y + 10f, lane.y + lane.h - 6f))
                c.drawRoundRect(rect, 24f, 24f, strokePaint)
            }
            MapLaneKind.RAIL_TRACK -> {
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, tex.concretePaint)
                fillPaint.color = 0x8A1D1917.toInt()
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, fillPaint)
                val tieColor = 0xFF473222.toInt()
                val railDark = 0xFF333B45.toInt()
                val railHi = 0xFFAAB8C7.toInt()
                if (lane.isHorizontal) {
                    var tx = lane.x + 12f
                    fillPaint.color = tieColor
                    while (tx < lane.x + lane.w - 8f) {
                        c.drawRect(tx, lane.y + 14f, tx + 10f, lane.y + lane.h - 14f, fillPaint)
                        tx += 34f
                    }
                    strokePaint.color = railDark; strokePaint.strokeWidth = 9f
                    c.drawLine(lane.x, lane.y + 34f, lane.x + lane.w, lane.y + 34f, strokePaint)
                    c.drawLine(lane.x, lane.y + lane.h - 34f, lane.x + lane.w, lane.y + lane.h - 34f, strokePaint)
                    strokePaint.color = railHi; strokePaint.strokeWidth = 3.5f
                    c.drawLine(lane.x, lane.y + 33f, lane.x + lane.w, lane.y + 33f, strokePaint)
                    c.drawLine(lane.x, lane.y + lane.h - 35f, lane.x + lane.w, lane.y + lane.h - 35f, strokePaint)
                } else {
                    var ty = lane.y + 12f
                    fillPaint.color = tieColor
                    while (ty < lane.y + lane.h - 8f) {
                        c.drawRect(lane.x + 14f, ty, lane.x + lane.w - 14f, ty + 10f, fillPaint)
                        ty += 34f
                    }
                    strokePaint.color = railDark; strokePaint.strokeWidth = 9f
                    c.drawLine(lane.x + 34f, lane.y, lane.x + 34f, lane.y + lane.h, strokePaint)
                    c.drawLine(lane.x + lane.w - 34f, lane.y, lane.x + lane.w - 34f, lane.y + lane.h, strokePaint)
                    strokePaint.color = railHi; strokePaint.strokeWidth = 3.5f
                    c.drawLine(lane.x + 33f, lane.y, lane.x + 33f, lane.y + lane.h, strokePaint)
                    c.drawLine(lane.x + lane.w - 35f, lane.y, lane.x + lane.w - 35f, lane.y + lane.h, strokePaint)
                }
            }
            MapLaneKind.ICE_FISSURE -> {
                rect.set(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h)
                fillPaint.color = 0x9935566E.toInt()
                c.drawRoundRect(rect, 22f, 22f, fillPaint)
                strokePaint.color = 0x99CBE8F8.toInt()
                strokePaint.strokeWidth = 3f
                rect.set(lane.x + 8f, lane.y + 8f, max(lane.x + 12f, lane.x + lane.w - 8f), max(lane.y + 12f, lane.y + lane.h - 8f))
                c.drawRect(rect, strokePaint)
            }
            MapLaneKind.LAB_CORRIDOR -> {
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, tex.bunkerRoofPaint)
                fillPaint.color = 0x6A1B3140
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, fillPaint)
                val a = ((0.42f * pulse + 0.25f) * 255).toInt()
                strokePaint.color = (0x0022D3EE) or (a shl 24)
                strokePaint.strokeWidth = 3f
                c.drawRect(lane.x + 6f, lane.y + 6f, max(lane.x + 10f, lane.x + lane.w - 6f), max(lane.y + 10f, lane.y + lane.h - 6f), strokePaint)
            }
            MapLaneKind.CANYON_TRACK -> {
                rect.set(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h)
                fillPaint.color = 0x995E321B.toInt()
                c.drawRoundRect(rect, 26f, 26f, fillPaint)
                strokePaint.color = 0x55361B0D
                strokePaint.strokeWidth = 5f
                c.drawRect(lane.x + 12f, lane.y + 12f, max(lane.x + 16f, lane.x + lane.w - 12f), max(lane.y + 16f, lane.y + lane.h - 12f), strokePaint)
            }
            MapLaneKind.STONE_CAUSEWAY -> {
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, tex.rockWallPaint)
                fillPaint.color = 0x451D242E
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, fillPaint)
                strokePaint.color = 0xAA8899AD.toInt()
                strokePaint.strokeWidth = 4f
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, strokePaint)
            }
            MapLaneKind.NEURAL_BRIDGE -> {
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, tex.bunkerRoofPaint)
                fillPaint.color = 0xAA171230.toInt()
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, fillPaint)
                val edgeA = ((0.35f + 0.4f * pulse) * 255).toInt()
                strokePaint.color = 0x0038BDF8 or (edgeA shl 24)
                strokePaint.strokeWidth = 4f
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, strokePaint)
                val lineA = ((0.5f + 0.4f * pulse) * 255).toInt()
                strokePaint.color = 0x00A78BFA or (lineA shl 24)
                strokePaint.strokeWidth = 4.5f
                if (lane.isHorizontal) {
                    c.drawLine(lane.x, lane.y + lane.h * 0.5f, lane.x + lane.w, lane.y + lane.h * 0.5f, strokePaint)
                } else {
                    c.drawLine(lane.x + lane.w * 0.5f, lane.y, lane.x + lane.w * 0.5f, lane.y + lane.h, strokePaint)
                }
            }
            MapLaneKind.PLASMA_ARTERY -> {
                fillPaint.color = 0xC4200E20.toInt()
                c.drawRect(lane.x, lane.y, lane.x + lane.w, lane.y + lane.h, fillPaint)
                val edgeA = ((0.35f + 0.42f * pulse) * 255).toInt()
                strokePaint.color = 0x00FB7185 or (edgeA shl 24)
                strokePaint.strokeWidth = 4f
                c.drawRect(lane.x + 2f, lane.y + 2f, max(lane.x + 6f, lane.x + lane.w - 2f), max(lane.y + 6f, lane.y + lane.h - 2f), strokePaint)
                val lineA = ((0.45f + 0.42f * pulse) * 255).toInt()
                strokePaint.color = 0x00F43F5E or (lineA shl 24)
                strokePaint.strokeWidth = 6f
                if (lane.isHorizontal) {
                    c.drawLine(lane.x, lane.y + lane.h * 0.5f, lane.x + lane.w, lane.y + lane.h * 0.5f, strokePaint)
                } else {
                    c.drawLine(lane.x + lane.w * 0.5f, lane.y, lane.x + lane.w * 0.5f, lane.y + lane.h, strokePaint)
                }
            }
        }
    }

    internal fun drawChapterLandmark(
        c: Canvas,
        lm: MapLandmark,
        tex: BattlefieldTextures,
        worldTime: Float,
        preset: GraphicsPreset
    ) {
        val r = lm.radius
        val pulse = if (preset == GraphicsPreset.LOW) 0.7f else (0.45f + 0.55f * sin(worldTime * 3.8f)).coerceIn(0f, 1f)
        when (lm.kind) {
            MapLandmarkKind.HELIPAD -> {
                c.save()
                tmpPath.reset()
                tmpPath.addCircle(lm.x, lm.y, r * 0.62f, Path.Direction.CW)
                c.clipPath(tmpPath)
                c.drawCircle(lm.x, lm.y, r * 0.62f, tex.concretePaint)
                c.restore()
                fillPaint.color = 0x3815120F
                c.drawCircle(lm.x, lm.y, r * 0.62f, fillPaint)
                strokePaint.color = 0xA8D9A93B.toInt()
                strokePaint.strokeWidth = 5f
                c.drawCircle(lm.x, lm.y, r * 0.52f, strokePaint)
                strokePaint.color = 0x6AD99A3B
                strokePaint.strokeWidth = 2f
                c.drawCircle(lm.x, lm.y, r * 0.44f, strokePaint)
                fillPaint.color = 0x99DFCE9A.toInt()
                c.drawRect(lm.x - 22f, lm.y - 26f, lm.x - 14f, lm.y + 26f, fillPaint)
                c.drawRect(lm.x + 14f, lm.y - 26f, lm.x + 22f, lm.y + 26f, fillPaint)
                c.drawRect(lm.x - 20f, lm.y - 4f, lm.x + 20f, lm.y + 4f, fillPaint)
                val bOff = r * 0.44f
                val ba = ((0.62f + 0.35f * pulse) * 255).toInt()
                fillPaint.color = 0x00FBBF24 or (ba shl 24)
                c.drawCircle(lm.x - bOff, lm.y - bOff, 4.5f, fillPaint)
                c.drawCircle(lm.x + bOff, lm.y - bOff, 4.5f, fillPaint)
                c.drawCircle(lm.x - bOff, lm.y + bOff, 4.5f, fillPaint)
                c.drawCircle(lm.x + bOff, lm.y + bOff, 4.5f, fillPaint)
            }
            MapLandmarkKind.BIO_NEXUS -> {
                drawIndustrialGlowPit(c, lm.x, lm.y, r * 0.78f, 0xFF0A2418.toInt(), 0xFF34D399.toInt(), 0xFF6EE7B7.toInt(), pulse, spokes = 6, useTex = false, tex = tex)
            }
            MapLandmarkKind.FOUNDRY_FURNACE -> {
                drawIndustrialGlowPit(c, lm.x, lm.y, r * 0.78f, 0xFF211A16.toInt(), 0xFFEA580C.toInt(), 0xFFFDE047.toInt(), pulse, spokes = 4, useTex = true, tex = tex)
            }
            MapLandmarkKind.CRYO_RING -> {
                drawIndustrialGlowPit(c, lm.x, lm.y, r * 0.72f, 0xFF1F384A.toInt(), 0xFF38BDF8.toInt(), 0xFFE0F2FE.toInt(), pulse, spokes = 6, useTex = true, tex = tex)
            }
            MapLandmarkKind.SUBWAY_PLAZA -> {
                c.drawRect(lm.x - r * 0.55f, lm.y - r * 0.55f, lm.x + r * 0.55f, lm.y + r * 0.55f, tex.concretePaint)
                fillPaint.color = 0x7A1A1A1C
                c.drawRect(lm.x - r * 0.55f, lm.y - r * 0.55f, lm.x + r * 0.55f, lm.y + r * 0.55f, fillPaint)
                strokePaint.color = 0x88D6D3D1.toInt()
                strokePaint.strokeWidth = 4f
                c.drawRect(lm.x - r * 0.55f, lm.y - r * 0.55f, lm.x + r * 0.55f, lm.y + r * 0.55f, strokePaint)
                strokePaint.color = 0xFF141416.toInt()
                strokePaint.strokeWidth = 5f
                var gx = lm.x - r * 0.42f
                while (gx < lm.x + r * 0.42f) {
                    c.drawLine(gx, lm.y - r * 0.42f, gx, lm.y + r * 0.42f, strokePaint)
                    gx += 22f
                }
            }
            MapLandmarkKind.REACTOR_CORE -> {
                drawIndustrialGlowPit(c, lm.x, lm.y, r * 0.78f, 0xFF0E1D29.toInt(), 0xFF06B6D4.toInt(), 0xFF67E8F9.toInt(), pulse, spokes = 6, useTex = true, tex = tex)
            }
            MapLandmarkKind.CANYON_CRATER -> {
                gradPaint.shader = RadialGradient(
                    lm.x, lm.y, r * 0.9f,
                    intArrayOf(0xB82E1409.toInt(), 0x6A4A2312, 0x00000000),
                    null, Shader.TileMode.CLAMP
                )
                c.drawCircle(lm.x, lm.y, r * 0.9f, gradPaint)
                gradPaint.shader = null
                drawAngularRock(c, lm.x - r * 0.4f, lm.y - r * 0.25f, r * 0.22f, r * 0.14f, 0xFF422112.toInt(), 0xFF753B20.toInt(), 0x44FB923C, true)
                drawAngularRock(c, lm.x + r * 0.35f, lm.y + r * 0.22f, r * 0.18f, r * 0.12f, 0xFF422112.toInt(), 0xFF753B20.toInt(), 0x44FB923C, true)
            }
            MapLandmarkKind.RADAR_ARRAY -> {
                drawIndustrialGlowPit(c, lm.x, lm.y, r * 0.68f, 0xFF1E2630.toInt(), 0xFF3B82F6.toInt(), 0xFF93C5FD.toInt(), pulse, spokes = 4, useTex = true, tex = tex)
                c.save()
                c.rotate(worldTime * 48f, lm.x, lm.y)
                strokePaint.color = 0xCC38BDF8.toInt()
                strokePaint.strokeWidth = 3.5f
                c.drawLine(lm.x, lm.y, lm.x + r * 0.56f, lm.y, strokePaint)
                c.restore()
            }
            MapLandmarkKind.MONOLITH_DAIS -> {
                drawIndustrialGlowPit(c, lm.x, lm.y, r * 0.80f, 0xFF171129.toInt(), 0xFF7C3AED.toInt(), 0xFFA78BFA.toInt(), pulse, spokes = 8, useTex = true, tex = tex)
            }
            MapLandmarkKind.MOTHERSHIP_CORE -> {
                drawIndustrialGlowPit(c, lm.x, lm.y, r * 0.84f, 0xFF210915.toInt(), 0xFFE11D48.toInt(), 0xFFFDA4AF.toInt(), pulse, spokes = 6, useTex = false, tex = tex)
            }
        }
    }

    private fun drawIndustrialGlowPit(
        c: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        pitColor: Int,
        glowMidColor: Int,
        glowCoreColor: Int,
        pulse: Float,
        spokes: Int,
        useTex: Boolean,
        tex: BattlefieldTextures
    ) {
        // Outer recessed AO skirt
        gradPaint.shader = RadialGradient(
            cx, cy, r * 1.18f,
            intArrayOf(0xAA05070A.toInt(), 0x5505070A, 0x00000000),
            null, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r * 1.18f, gradPaint)

        // Heavy armored rim housing
        if (useTex) {
            c.save()
            tmpPath.reset()
            tmpPath.addCircle(cx, cy, r, Path.Direction.CW)
            c.clipPath(tmpPath)
            c.drawCircle(cx, cy, r, tex.bunkerRoofPaint)
            c.restore()
            fillPaint.color = 0x7A0F1318
            c.drawCircle(cx, cy, r, fillPaint)
        } else {
            fillPaint.color = pitColor
            c.drawCircle(cx, cy, r, fillPaint)
        }

        // Deep glowing core gradient inside pit
        val glowRgbMid = glowMidColor and 0x00FFFFFF
        val glowRgbCore = glowCoreColor and 0x00FFFFFF
        val aCore = ((0.52f + 0.36f * pulse) * 255).toInt()
        val aMid = ((0.30f + 0.22f * pulse) * 255).toInt()
        gradPaint.shader = RadialGradient(
            cx, cy, r * 0.72f,
            intArrayOf(
                glowRgbCore or (aCore shl 24),
                glowRgbMid or (aMid shl 24),
                pitColor,
                0xFF0A0D11.toInt()
            ),
            floatArrayOf(0f, 0.38f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r * 0.72f, gradPaint)
        gradPaint.shader = null

        // Bolted structural cross-braces / turbine ribs over the glow pit
        strokePaint.color = 0xFF1F262E.toInt()
        strokePaint.strokeWidth = 6.5f
        for (i in 0 until spokes) {
            val ang = (i.toDouble() / spokes) * 2.0 * PI
            c.drawLine(
                cx + (cos(ang) * r * 0.22f).toFloat(),
                cy + (sin(ang) * r * 0.22f).toFloat(),
                cx + (cos(ang) * r * 0.94f).toFloat(),
                cy + (sin(ang) * r * 0.94f).toFloat(),
                strokePaint
            )
        }
        // Central armored cap + beveled outer rim
        fillPaint.color = 0xFF1B2028.toInt()
        c.drawCircle(cx, cy, r * 0.22f, fillPaint)
        strokePaint.color = glowRgbCore or 0xA8000000.toInt()
        strokePaint.strokeWidth = 2.6f
        c.drawCircle(cx, cy, r * 0.14f, strokePaint)
        strokePaint.color = 0xCC0D1117.toInt()
        strokePaint.strokeWidth = 5f
        c.drawCircle(cx, cy, r, strokePaint)
        strokePaint.color = 0x5594A3B8
        strokePaint.strokeWidth = 2f
        c.drawCircle(cx, cy, r * 0.73f, strokePaint)
        // Perimeter rivets
        fillPaint.color = 0xAA94A3B8.toInt()
        for (i in 0 until 8) {
            val ang = (i.toDouble() / 8.0) * 2.0 * PI
            c.drawCircle(cx + (cos(ang) * r * 0.88f).toFloat(), cy + (sin(ang) * r * 0.88f).toFloat(), 2.6f, fillPaint)
        }
    }

    internal fun drawBarbedWireStrip(c: Canvas, x: Float, y: Float, length: Float, lineColor: Int) {
        strokePaint.color = lineColor
        strokePaint.strokeWidth = 2f
        c.drawLine(x, y, x + length, y, strokePaint)
        strokePaint.strokeWidth = 1.5f
        var wx = x
        while (wx < x + length - 12f) {
            c.drawCircle(wx + 6f, y, 6.2f, strokePaint)
            wx += 13f
        }
    }

    fun drawScorchAndCasings(
        c: Canvas,
        engine: GameEngine,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        val decals = engine.scorchDecals
        for (i in decals.indices) {
            val d = decals[i]
            if (d.x + d.radius * 1.3f < viewL || d.x - d.radius * 1.3f > viewR || d.y + d.radius * 1.3f < viewT || d.y - d.radius * 1.3f > viewB) {
                continue
            }
            fillPaint.color = 0x00463728 or (((d.alpha * 0.48f).coerceIn(0f, 1f) * 255).toInt() shl 24)
            c.drawCircle(d.x, d.y, d.radius * 1.2f, fillPaint)
            fillPaint.color = 0x0017120E or (((d.alpha * 0.72f).coerceIn(0f, 1f) * 255).toInt() shl 24)
            c.drawCircle(d.x, d.y, d.radius * 0.82f, fillPaint)
            if (preset.showDynamicLighting && d.emberLife > 0f) {
                val heat = (d.emberLife / d.maxEmberLife).coerceIn(0f, 1f)
                val flicker = 0.78f + 0.22f * sin(engine.worldTime * 11f + d.rotation)
                val glowA = (heat * flicker * preset.bloomMultiplier).coerceIn(0f, 0.85f)
                val rad = d.radius * 0.75f
                gradPaint.shader = RadialGradient(
                    d.x, d.y, rad.coerceAtLeast(1f),
                    intArrayOf(
                        0x00FBBF24 or (((glowA * 0.65f) * 255).toInt() shl 24),
                        0x00EA580C or (((glowA * 0.35f) * 255).toInt() shl 24),
                        0x00000000
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                c.drawCircle(d.x, d.y, rad, gradPaint)
                gradPaint.shader = null
            }
        }

        val casings = engine.shellCasings
        for (i in casings.indices) {
            val sc = casings[i]
            if (sc.x < viewL - 12f || sc.x > viewR + 12f || sc.y < viewT - 12f || sc.y > viewB + 12f) continue
            val a = ((sc.life / 1.5f).coerceIn(0f, 1f) * 255).toInt()
            c.save()
            c.rotate((sc.angle * 180f / PI).toFloat(), sc.x, sc.y)
            fillPaint.color = (if (sc.isShotgun) 0x00DC2626 else 0x00FBBF24) or (a shl 24)
            val halfW = if (sc.isShotgun) 4.5f else 3.5f
            c.drawRect(sc.x - halfW, sc.y - 1.8f, sc.x + halfW, sc.y + 1.8f, fillPaint)
            c.restore()
        }
    }

    fun drawWorldBorder(
        c: Canvas,
        w: Float,
        h: Float,
        accentArgb: Int = 0x7AD99A3B
    ) {
        strokePaint.color = 0xFF221B15.toInt()
        strokePaint.strokeWidth = 28f
        c.drawRect(0f, 0f, w, h, strokePaint)
        strokePaint.color = (accentArgb and 0x00FFFFFF) or 0x7A000000
        strokePaint.strokeWidth = 3f
        c.drawRect(14f, 14f, w - 14f, h - 14f, strokePaint)
    }

    fun drawScreenAtmosphere(
        c: Canvas,
        cw: Float,
        ch: Float,
        engine: GameEngine,
        graphicsPreset: GraphicsPreset
    ) {
        val customRenderer = StageVisualPipelineRegistry.rendererFor(engine.currentStage)
        if (customRenderer != null) {
            customRenderer.drawScreenAtmosphereLayer(c, cw, ch, engine, graphicsPreset)
            return
        }

        val adaptive = engine.adaptiveProfile
        val effectiveBloom = graphicsPreset.bloomMultiplier * adaptive.bloomScale
        if (graphicsPreset.showSunShafts && adaptive.allowSunShafts) {
            val drift = sin(engine.worldTime * 0.25f) * 35f
            val baseCol = engine.currentChapter.sunShaftColor.toArgb()
            val baseA = (((baseCol ushr 24) / 255f) * effectiveBloom).coerceIn(0f, 0.20f)
            val packed = (baseCol and 0x00FFFFFF) or ((baseA * 255).toInt() shl 24)
            val shaftGrad = sunShaftGradientFor(packed)
            shaderMatrix.reset()
            shaderMatrix.setScale((cw * 0.65f).coerceAtLeast(1f), (ch * 0.95f).coerceAtLeast(1f))
            shaftGrad.setLocalMatrix(shaderMatrix)
            gradPaint.shader = shaftGrad
            tmpPath.reset()
            tmpPath.moveTo(cw * 0.08f + drift, 0f)
            tmpPath.lineTo(cw * 0.26f + drift, 0f)
            tmpPath.lineTo(cw * 0.58f + drift, ch)
            tmpPath.lineTo(cw * 0.34f + drift, ch)
            tmpPath.close()
            c.drawPath(tmpPath, gradPaint)
            tmpPath.reset()
            tmpPath.moveTo(cw * 0.42f - drift * 0.6f, 0f)
            tmpPath.lineTo(cw * 0.56f - drift * 0.6f, 0f)
            tmpPath.lineTo(cw * 0.88f - drift * 0.6f, ch)
            tmpPath.lineTo(cw * 0.68f - drift * 0.6f, ch)
            tmpPath.close()
            c.drawPath(tmpPath, gradPaint)
            gradPaint.shader = null
        }

        if (graphicsPreset != GraphicsPreset.LOW) {
            val atmoGrad = atmosphereGradientFor(
                engine.currentChapter.atmosphereTop.toArgb(),
                engine.currentChapter.atmosphereBottom.toArgb()
            )
            shaderMatrix.reset()
            shaderMatrix.setScale(cw.coerceAtLeast(1f), ch.coerceAtLeast(1f))
            atmoGrad.setLocalMatrix(shaderMatrix)
            gradPaint.shader = atmoGrad
            c.drawRect(0f, 0f, cw, ch, gradPaint)

            val vigR = max(cw, ch) * 0.72f
            shaderMatrix.reset()
            shaderMatrix.setScale(vigR, vigR)
            shaderMatrix.postTranslate(cw * 0.5f, ch * 0.5f)
            cachedVignetteGradient.setLocalMatrix(shaderMatrix)
            gradPaint.shader = cachedVignetteGradient
            c.drawRect(0f, 0f, cw, ch, gradPaint)
            gradPaint.shader = null
        }
    }

    /**
     * Renders a complete `width x height` frame using the EXACT production terrain,
     * floor zone, lane, landmark, prop, obstacle, contextual roof, and atmosphere pipeline.
     * Used by Robolectric native visual verification tests.
     */
    fun renderVerificationFrame(
        c: Canvas,
        width: Int,
        height: Int,
        engine: GameEngine,
        textures: BattlefieldTextures,
        graphicsPreset: GraphicsPreset,
        overrideCamX: Float = engine.cameraX,
        overrideCamY: Float = engine.cameraY
    ) {
        val cw = width.toFloat()
        val ch = height.toFloat()
        val scale = engine.worldScale.coerceAtLeast(0.1f)
        val camX = overrideCamX
        val camY = overrideCamY
        val halfW = cw * 0.5f / scale
        val halfH = ch * 0.5f / scale
        val viewL = camX - halfW
        val viewT = camY - halfH
        val viewR = camX + halfW
        val viewB = camY + halfH
        val theme = engine.currentStage.mapTheme

        // Abyss backdrop
        fillPaint.color = 0xFF0E1115.toInt()
        c.drawRect(0f, 0f, cw, ch, fillPaint)

        c.save()
        c.translate(cw * 0.5f, ch * 0.5f)
        c.scale(scale, scale)
        c.translate(-camX, -camY)

        val customRenderer = StageVisualPipelineRegistry.rendererFor(engine.currentStage)
        drawWorldTerrain(c, engine, textures, graphicsPreset, defaultLabelPaint, viewL, viewT, viewR, viewB)
        if (graphicsPreset.showGroundDecals) {
            drawScorchAndCasings(c, engine, graphicsPreset, viewL, viewT, viewR, viewB)
        }
        val renderedCustomObstacles = customRenderer?.drawObstaclesLayer(
            c, textures.appContext, engine, textures, graphicsPreset, viewL, viewT, viewR, viewB
        ) == true
        if (!renderedCustomObstacles) {
            BattlefieldArchitectureNative.drawObstacles(c, engine.obstacles, textures, engine.worldTime, graphicsPreset, viewL, viewT, viewR, viewB)
        }
        customRenderer?.drawObstacleDetailsLayer(c, textures.appContext, engine, textures, graphicsPreset, viewL, viewT, viewR, viewB)
        drawVerificationEntities(c, engine, graphicsPreset)
        if (customRenderer != null) {
            customRenderer.drawContextualRoofsLayer(c, textures.appContext, engine, textures, graphicsPreset, viewL, viewT, viewR, viewB)
        } else {
            BattlefieldArchitectureNative.drawContextualRoofs(c, engine.mapFloorZones, theme, textures, engine, graphicsPreset, viewL, viewT, viewR, viewB)
        }
        if (graphicsPreset.showCloudShadows && engine.adaptiveProfile.allowCloudShadows) {
            customRenderer?.drawCloudShadowsLayer(c, engine, graphicsPreset, viewL, viewT, viewR, viewB)
        }
        drawStage1ExplorationOverlay(c, engine, defaultLabelPaint, viewL, viewT, viewR, viewB)
        val renderedCustomBorder = customRenderer?.drawWorldBorderLayer(
            c, textures.appContext, engine, textures, graphicsPreset
        ) == true
        if (!renderedCustomBorder) {
            drawWorldBorder(c, engine.worldWidth, engine.worldHeight, theme.accentHint.toArgb())
        }
        c.restore()

        drawScreenAtmosphere(c, cw, ch, engine, graphicsPreset)
    }

    /**
     * Renders Chapter 1 — Stage 1 fog-of-war grid and 5 Recon Beacons strictly in 2D world space.
     * Immediately returns on Stages 2..150 where [GameEngine.stage1Exploration] is null.
     */
    fun drawStage1ExplorationOverlay(
        c: Canvas,
        engine: GameEngine,
        labelPaint: Paint = defaultLabelPaint,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        val customRenderer = StageVisualPipelineRegistry.rendererFor(engine.currentStage)
        if (customRenderer != null) {
            customRenderer.drawExplorationOverlayLayer(
                c = c,
                context = null,
                engine = engine,
                labelPaint = labelPaint,
                viewL = viewL,
                viewT = viewT,
                viewR = viewR,
                viewB = viewB
            )
            return
        }

        val exploration = engine.stage1Exploration ?: return
        val fog = exploration.fogGrid
        val cellW = fog.worldWidth / fog.cols.coerceAtLeast(1)
        val cellH = fog.worldHeight / fog.rows.coerceAtLeast(1)

        val minCol = ((viewL / cellW).toInt() - 1).coerceIn(0, fog.cols - 1)
        val maxCol = ((viewR / cellW).toInt() + 1).coerceIn(0, fog.cols - 1)
        val minRow = ((viewT / cellH).toInt() - 1).coerceIn(0, fog.rows - 1)
        val maxRow = ((viewB / cellH).toInt() + 1).coerceIn(0, fog.rows - 1)

        // 1. Tactical fog-of-war veil with softer alpha along explored perimeter
        for (r in minRow..maxRow) {
            val y0 = r * cellH
            val y1 = y0 + cellH + 0.5f
            for (col in minCol..maxCol) {
                if (fog.isRevealed(col, r)) continue
                val adjacentRevealed =
                    fog.isRevealed(col - 1, r) ||
                        fog.isRevealed(col + 1, r) ||
                        fog.isRevealed(col, r - 1) ||
                        fog.isRevealed(col, r + 1)
                fillPaint.color = if (adjacentRevealed) 0x6E0B1017 else 0xAC090E14.toInt()
                val x0 = col * cellW
                c.drawRect(x0, y0, x0 + cellW + 0.5f, y1, fillPaint)
            }
        }

        // 2. Stage 1 Recon Beacons (5 discoverable sectors)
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
            val cullMargin = trigR + 90f
            if (sx + cullMargin < viewL || sx - cullMargin > viewR ||
                sy + cullMargin < viewT || sy - cullMargin > viewB
            ) {
                continue
            }

            val discovered = sector.spec.id in exploration.runDiscoveredIds
            val rgb = if (discovered) 0x0034D399 else 0x0022D3EE
            val glowRadius = trigR * (0.55f + 0.08f * pulse)

            // Soft ground beacon glow pool
            gradPaint.shader = RadialGradient(
                sx, sy, glowRadius,
                intArrayOf(
                    rgb or (((if (discovered) 0.24f else 0.34f + 0.14f * pulse) * 255).toInt() shl 24),
                    rgb or 0x16000000,
                    0x00000000
                ),
                null,
                Shader.TileMode.CLAMP
            )
            c.drawCircle(sx, sy, glowRadius, gradPaint)
            gradPaint.shader = null

            // Outer trigger radius ring
            val ringAlpha = ((if (discovered) 0.22f else 0.26f + 0.16f * pulse) * 255).toInt()
            strokePaint.color = rgb or (ringAlpha shl 24)
            strokePaint.strokeWidth = 3f
            c.drawCircle(sx, sy, trigR, strokePaint)

            // Animated expanding ping ring for undiscovered beacons
            if (!discovered) {
                val pingT = (engine.worldTime * 0.75f + i * 0.2f) % 1f
                val pingR = 26f + pingT * 78f
                val pingAlpha = ((1f - pingT) * 0.7f * 255).toInt()
                strokePaint.color = rgb or (pingAlpha shl 24)
                strokePaint.strokeWidth = 3.2f
                c.drawCircle(sx, sy, pingR, strokePaint)
            }

            // Armored pad disc
            fillPaint.color = 0xD410161E.toInt()
            c.drawCircle(sx, sy, 30f, fillPaint)
            strokePaint.color = rgb or 0xE0000000.toInt()
            strokePaint.strokeWidth = 3.5f
            c.drawCircle(sx, sy, 30f, strokePaint)

            // Rotating diamond beacon pylon core
            val diamondR = if (discovered) 15f else 14f + 3f * pulse
            c.save()
            c.rotate(if (discovered) 45f else 45f + engine.worldTime * 28f, sx, sy)
            fillPaint.color = rgb or 0xE6000000.toInt()
            rect.set(sx - diamondR * 0.7f, sy - diamondR * 0.7f, sx + diamondR * 0.7f, sy + diamondR * 0.7f)
            c.drawRoundRect(rect, 3f, 3f, fillPaint)
            c.restore()

            // Crisp bright core pip
            fillPaint.color = 0xFFFFFFFF.toInt()
            c.drawCircle(sx, sy, if (discovered) 5f else 6f, fillPaint)

            // Sector label directly beneath beacon
            val labelText = if (discovered) "${sector.spec.name} • MAPPED" else sector.spec.name
            labelPaint.color = 0xCC090D12.toInt()
            c.drawText(labelText, sx + 2f, sy + 56f, labelPaint)
            labelPaint.color = rgb or 0xF2000000.toInt()
            c.drawText(labelText, sx, sy + 54f, labelPaint)
        }

        labelPaint.textSize = savedSize
        labelPaint.color = savedColor
    }

    private fun drawVerificationEntities(c: Canvas, engine: GameEngine, preset: GraphicsPreset) {
        // Pickups
        for (pk in engine.pickups) {
            val col = when (pk.kind) {
                PickupKind.MEDKIT -> 0xFF22C55E.toInt()
                PickupKind.SHIELD -> 0xFF38BDF8.toInt()
                PickupKind.GRENADE -> 0xFFF59E0B.toInt()
                PickupKind.OVERCHARGE -> 0xFFFBBF24.toInt()
            }
            if (preset.showDynamicLighting) {
                gradPaint.shader = RadialGradient(
                    pk.x, pk.y, 40f,
                    intArrayOf((col and 0x00FFFFFF) or 0x6A000000, 0x00000000),
                    null, Shader.TileMode.CLAMP
                )
                c.drawCircle(pk.x, pk.y, 40f, gradPaint)
                gradPaint.shader = null
            }
            fillPaint.color = 0xFF14181E.toInt()
            rect.set(pk.x - 13f, pk.y - 13f, pk.x + 13f, pk.y + 13f)
            c.drawRoundRect(rect, 6f, 6f, fillPaint)
            strokePaint.color = col
            strokePaint.strokeWidth = 2.5f
            c.drawCircle(pk.x, pk.y, 18f, strokePaint)
            fillPaint.color = col
            c.drawRect(pk.x - 3f, pk.y - 8f, pk.x + 3f, pk.y + 8f, fillPaint)
            c.drawRect(pk.x - 8f, pk.y - 3f, pk.x + 8f, pk.y + 3f, fillPaint)
        }

        SciFiEffectRenderer.drawFieldsAndEffects(c, engine, preset)
        // Enemies: use upgraded shared renderer across all stages with biome-matched dust
        val visualCfg = engine.currentStageVisualConfig
        if (visualCfg.useUpgradedEnemyRenderer) {
            val stageTheme = engine.currentStage.mapTheme
            for (e in engine.enemies) {
                Stage1EnemyRenderer.drawStage1Enemy(
                    canvas = c,
                    e = e,
                    worldTime = engine.worldTime,
                    graphicsPreset = preset,
                    allowCloudShadows = engine.adaptiveProfile.allowCloudShadows,
                    theme = stageTheme
                )
            }
        } else {
            for (e in engine.enemies) {
                val r = e.kind.radius
                fillPaint.color = 0x700B0806
                c.drawCircle(e.x + 7f, e.y + 8f, r * 1.05f, fillPaint)
                val bodyCol = when {
                    e.kind.isBoss -> 0xFF991B1B.toInt()
                    e.kind == EnemyKind.HEAVY -> 0xFF7F1D1D.toInt()
                    e.kind == EnemyKind.DRONE -> 0xFF334155.toInt()
                    else -> 0xFFB91C1C.toInt()
                }
                c.save()
                c.rotate((e.aimAngle * 180f / PI).toFloat(), e.x, e.y)
                fillPaint.color = bodyCol
                rect.set(e.x - r * 0.55f, e.y - r * 0.85f, e.x + r * 0.55f, e.y + r * 0.85f)
                c.drawRoundRect(rect, 8f, 8f, fillPaint)
                fillPaint.color = 0xFF14181E.toInt()
                c.drawRect(e.x + 2f, e.y + 3f, e.x + r * 1.35f, e.y + 9f, fillPaint)
                fillPaint.color = 0xFF28221F.toInt()
                c.drawCircle(e.x, e.y, r * 0.52f, fillPaint)
                fillPaint.color = 0xFFF87171.toInt()
                c.drawCircle(e.x + r * 0.25f, e.y, 4.5f, fillPaint)
                c.restore()
            }
        }
        // Player & projectiles: use upgraded shared renderers across all stages
        if (visualCfg.useStylizedProjectiles) {
            Stage1ProjectileRenderer.drawStage1Projectiles(c, engine, preset)
        }
        if (visualCfg.useUpgradedPlayerRenderer) {
            Stage1OperatorRenderer.drawOperatorPlayer(c, engine, engine.deathAnimProgress, preset)
            return
        }
        val p = engine.player
        strokePaint.color = 0x8AFBBF24.toInt()
        strokePaint.strokeWidth = 2.4f
        c.drawLine(p.x, p.y, p.x + cos(p.aimAngle) * 180f, p.y + sin(p.aimAngle) * 180f, strokePaint)
        fillPaint.color = 0x72080606
        c.drawCircle(p.x + 6f, p.y + 8f, p.radius * 1.15f, fillPaint)
        c.save()
        c.rotate((p.aimAngle * 180f / PI).toFloat(), p.x, p.y)
        fillPaint.color = 0xFF4B1D5A.toInt()
        rect.set(p.x - 13f, p.y - 19f, p.x + 12f, p.y + 19f)
        c.drawRoundRect(rect, 11f, 11f, fillPaint)
        strokePaint.color = 0xFFA855F7.toInt()
        strokePaint.strokeWidth = 2f
        c.drawRoundRect(rect, 11f, 11f, strokePaint)
        fillPaint.color = 0xFF1F2937.toInt()
        c.drawRect(p.x + 5f, p.y + 5f, p.x + 36f, p.y + 11f, fillPaint)
        fillPaint.color = 0xFF267237.toInt()
        c.drawCircle(p.x - 1f, p.y, 11f, fillPaint)
        fillPaint.color = 0xFFF3EFE6.toInt()
        c.drawCircle(p.x + 5f, p.y, 6.5f, fillPaint)
        c.restore()
    }
}
