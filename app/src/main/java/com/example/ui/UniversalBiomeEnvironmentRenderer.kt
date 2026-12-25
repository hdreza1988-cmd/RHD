package com.example.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.game.BattlefieldTextures
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.StageMapTheme
import com.example.game.StageSpec
import com.example.game.StageVisualDefaults
import androidx.compose.ui.graphics.toArgb
import kotlin.math.max
import kotlin.math.min
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.cos

/**
 * Universal upgraded environment renderer covering all 10 campaign biomes across
 * Chapters 1 to 10 (Stages 2..150 and any future stages).
 *
 * Promotes Stage 1's advanced visual presentation (seamless photorealistic ground textures,
 * anti-repetition rotation passes, organic surface washes, tactical facility decks,
 * architectural floor zones, environment props, cloud shadows, and biome-tailored
 * atmospheric particle passes) to the entire RHD campaign while preserving every map's
 * original layout, topology, obstacles, collisions, and gameplay.
 */
object UniversalBiomeEnvironmentRenderer : StageEnvironmentRenderer {
    override val stageIdKey: String = "UNIVERSAL_BIOME_ENVIRONMENT_RENDERER"

    private val rect = RectF()
    private val tmpPath = Path()
    private val shaderMatrix = Matrix()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shaderLayerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val vignetteGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x00000000, 0x480C0A08),
        floatArrayOf(0.55f, 1f),
        Shader.TileMode.CLAMP
    )

    private val cloudShadowGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x9E0A0806.toInt(), 0x4E100C08, 0x00100C08),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )

    override fun matches(stage: StageSpec): Boolean =
        !StageVisualDefaults.usesStage1DesertEnvironment(stage)

    override fun prepare(context: Context?) {
        // Textures are managed via BattlefieldTextureCache
    }

    private fun presetRank(preset: GraphicsPreset): Int = when (preset) {
        GraphicsPreset.LOW -> 0
        GraphicsPreset.MEDIUM -> 1
        GraphicsPreset.HIGH -> 2
        GraphicsPreset.ULTRA -> 3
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
        val theme = engine.currentStage.mapTheme
        tex.setActiveBiome(theme, com.example.game.RoomFloorKind.CONCRETE_BUNKER)
        val accentArgb = BattlefieldArchitectureNative.accentArgbForTheme(theme)
        val style = BattlefieldArchitectureNative.obstacleStyleForTheme(theme)
        val maxRank = presetRank(preset)

        val w = engine.worldWidth
        val h = engine.worldHeight
        val gl = max(0f, viewL)
        val gt = max(0f, viewT)
        val gr = min(w, viewR)
        val gb = min(h, viewB)

        // 1. Photorealistic base ground texture + anti-repetition rotation pass
        if (gr > gl && gb > gt) {
            c.drawRect(gl, gt, gr, gb, tex.groundPaintFor(theme))
            fillPaint.color = theme.groundTint.toArgb()
            c.drawRect(gl, gt, gr, gb, fillPaint)
            if (maxRank >= 1) {
                shaderLayerPaint.shader = tex.groundPaintFor(theme).shader
                shaderLayerPaint.alpha = 56
                c.drawRect(gl, gt, gr, gb, shaderLayerPaint)
            }
        }

        // 2. Biome-specific organic terrain contours & grime variation
        val patches = engine.groundPatches
        if (preset.showGroundDecals) {
            val (darkPatch, lightPatch) = when (theme) {
                StageMapTheme.ALIEN_JUNGLE -> Pair(0x32091E12, 0x1E22A06B)
                StageMapTheme.ARCTIC_RESEARCH -> Pair(0x283E6887, 0x30EAF6FF)
                StageMapTheme.INDUSTRIAL_COMPLEX -> Pair(0x2A1C14, 0x1AEA580C)
                StageMapTheme.RUINED_CITY -> Pair(0x32201E1B, 0x1E524D48)
                StageMapTheme.SECRET_LABORATORY -> Pair(0x2A0A1D2B, 0x1A38BDF8)
                StageMapTheme.DESERT_FRONTIER -> Pair(0x32422A1E, 0x1AEB8B4C)
                StageMapTheme.MOUNTAIN_FORTRESS -> Pair(0x2E3742, 0x227FA9D6)
                StageMapTheme.ALIEN_DOMINION -> Pair(0x36100B26, 0x1EA78BFA)
                StageMapTheme.ALIEN_MOTHERSHIP -> Pair(0x3A1A0812, 0x1AFB7185)
                else -> Pair(0x2A382A1A, 0x1ADFC295)
            }
            for (i in patches.indices) {
                val p = patches[i]
                if (p.isScrub) continue
                if (p.x + p.rx < viewL - 25f || p.x - p.rx > viewR + 25f || p.y + p.ry < viewT - 25f || p.y - p.ry > viewB + 25f) {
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

        // 3. Textured tactical pads / facility decks
        val padBorder = (theme.laneEdgeArgb and 0x00FFFFFF) or 0xC4000000.toInt()
        val padPaint = when (theme) {
            StageMapTheme.DESERT_MILITARY, StageMapTheme.RUINED_CITY -> tex.concretePaint
            else -> tex.wallPaintFor(style)
        }
        val pads = engine.concretePads
        for (i in pads.indices) {
            val pad = pads[i]
            if (pad.x + pad.w < viewL - 25f || pad.x > viewR + 25f || pad.y + pad.h < viewT - 25f || pad.y > viewB + 25f) {
                continue
            }
            if (preset.showShadows) {
                fillPaint.color = 0x5607080A
                rect.set(pad.x - 6f, pad.y - 6f, pad.x + pad.w + 9f, pad.y + pad.h + 9f)
                c.drawRoundRect(rect, 8f, 8f, fillPaint)
            }
            c.drawRect(pad.x, pad.y, pad.x + pad.w, pad.y + pad.h, padPaint)
            fillPaint.color = 0x2210141A
            c.drawRect(pad.x, pad.y, pad.x + pad.w, pad.y + pad.h, fillPaint)
            strokePaint.strokeWidth = 2.4f
            strokePaint.color = 0x42E2E8F0
            c.drawLine(pad.x + 2f, pad.y + 2f, pad.x + pad.w - 2f, pad.y + 2f, strokePaint)
            c.drawLine(pad.x + 2f, pad.y + 2f, pad.x + 2f, pad.y + pad.h - 2f, strokePaint)
            strokePaint.color = padBorder
            strokePaint.strokeWidth = 4f
            c.drawRect(pad.x, pad.y, pad.x + pad.w, pad.y + pad.h, strokePaint)
        }

        // 4. Floor zones & compound rooms
        BattlefieldArchitectureNative.drawFloorZones(
            c, engine.mapFloorZones, tex, accentArgb, preset, labelPaint, viewL, viewT, viewR, viewB
        )

        // 5. Chapter lanes
        val lanes = engine.mapLanes
        for (i in lanes.indices) {
            val lane = lanes[i]
            if (lane.x + lane.w < viewL - 25f || lane.x > viewR + 25f || lane.y + lane.h < viewT - 25f || lane.y > viewB + 25f) {
                continue
            }
            BattlefieldNativeRenderer.drawChapterLane(c, lane, tex, engine.worldTime, preset)
        }

        // 6. Landmarks
        val landmarks = engine.mapLandmarks
        for (i in landmarks.indices) {
            val lm = landmarks[i]
            if (lm.x + lm.radius < viewL - 35f || lm.x - lm.radius > viewR + 35f || lm.y + lm.radius < viewT - 35f || lm.y - lm.radius > viewB + 35f) {
                continue
            }
            BattlefieldNativeRenderer.drawChapterLandmark(c, lm, tex, engine.worldTime, preset)
        }

        // 7. Environment props
        BattlefieldArchitectureNative.drawEnvProps(
            c, engine.mapEnvProps, tex, accentArgb, engine.worldTime, preset, viewL, viewT, viewR, viewB
        )

        // 8. Perimeter strips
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
            if (s.x + s.w < viewL - 25f || s.x > viewR + 25f || s.y + 18f < viewT || s.y - 18f > viewB) {
                continue
            }
            BattlefieldNativeRenderer.drawBarbedWireStrip(c, s.x, s.y, s.w, stripColor)
        }

        // 9. Biome-authentic layered foliage / rubble / ice shards / spore crystals with wind sway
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
        val floorZones = engine.mapFloorZones
        for (idx in patches.indices) {
            val p = patches[idx]
            if (!p.isScrub) continue
            if (p.x + p.rx < viewL - 24f || p.x - p.rx > viewR + 24f || p.y + p.ry < viewT - 24f || p.y - p.ry > viewB + 24f) {
                continue
            }
            var insideRoom = false
            for (z in floorZones.indices) {
                val fz = floorZones[z]
                if (p.x in (fz.x + 8f)..(fz.x + fz.w - 8f) && p.y in (fz.y + 8f)..(fz.y + fz.h - 8f)) {
                    insideRoom = true
                    break
                }
            }
            if (insideRoom && theme != StageMapTheme.RUINED_CITY) continue
            if (theme == StageMapTheme.SECRET_LABORATORY) continue

            val sway = if (preset == GraphicsPreset.LOW) 0f else sin(engine.worldTime * 2.0f + idx * 0.7f) * 1.6f
            val baseR = max(8f, min(p.rx, p.ry))
            BattlefieldNativeRenderer.drawBiomeClutterCluster(
                c, p.x, p.y, baseR, p.rotation, idx, theme, scrubDark, scrubLight, accentArgb, sway, preset.showShadows
            )
        }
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
    ): Boolean = false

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
        // Handled by standard pipeline
    }

    override fun drawWorldBorderLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset
    ): Boolean = false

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
        BattlefieldArchitectureNative.drawContextualRoofs(
            c, engine.mapFloorZones, engine.currentStage.mapTheme, tex, engine, preset, viewL, viewT, viewR, viewB
        )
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
        // Exploration is exclusive to Stage 1
    }

    override fun drawCloudShadowsLayer(
        c: Canvas,
        engine: GameEngine,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ): Boolean {
        if (!preset.showCloudShadows || !engine.adaptiveProfile.allowCloudShadows) return false
        val t = engine.worldTime
        val w = engine.worldWidth
        val h = engine.worldHeight
        for (i in 0..2) {
            val cx = ((i * 480f + t * (14f + i * 3f)) % (w + 400f)) - 200f
            val cy = ((i * 320f + t * (8f + i * 2f)) % (h + 400f)) - 200f
            val rx = 180f + i * 40f
            val ry = 120f + i * 30f
            shaderMatrix.reset()
            shaderMatrix.setScale(rx, ry)
            shaderMatrix.postTranslate(cx, cy)
            cloudShadowGradient.setLocalMatrix(shaderMatrix)
            gradPaint.shader = cloudShadowGradient
            gradPaint.alpha = 36
            c.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, gradPaint)
        }
        gradPaint.shader = null
        gradPaint.alpha = 255
        return true
    }

    private class BiomeAtmosphereSpec(
        val particleColor: Int,
        val speedX: Float,
        val speedY: Float,
        val sizeScale: Float,
        val washColor: Int
    )

    private val biomeSpecs: Map<StageMapTheme, BiomeAtmosphereSpec> = mapOf(
        StageMapTheme.ALIEN_JUNGLE to BiomeAtmosphereSpec(0x9934D399.toInt(), 12f, -22f, 2.2f, 0x1A22C55E.toInt()),
        StageMapTheme.ARCTIC_RESEARCH to BiomeAtmosphereSpec(0xCCDDF2FF.toInt(), 32f, 65f, 2.8f, 0x1A38BDF8.toInt()),
        StageMapTheme.INDUSTRIAL_COMPLEX to BiomeAtmosphereSpec(0x99EA580C.toInt(), 24f, -18f, 2.0f, 0x1AEA580C.toInt()),
        StageMapTheme.RUINED_CITY to BiomeAtmosphereSpec(0x99D6D3D1.toInt(), 20f, -14f, 2.0f, 0x1AA8A29E.toInt()),
        StageMapTheme.SECRET_LABORATORY to BiomeAtmosphereSpec(0x8822D3EE.toInt(), 0f, -15f, 1.8f, 0x1A22D3EE.toInt()),
        StageMapTheme.DESERT_FRONTIER to BiomeAtmosphereSpec(0x99F6DFB8.toInt(), 45f, -8f, 2.2f, 0x1AD97736.toInt()),
        StageMapTheme.MOUNTAIN_FORTRESS to BiomeAtmosphereSpec(0x8893C5FD.toInt(), 50f, 12f, 2.4f, 0x1A7FA9D6.toInt()),
        StageMapTheme.ALIEN_DOMINION to BiomeAtmosphereSpec(0x99A78BFA.toInt(), -16f, 20f, 2.5f, 0x1AA78BFA.toInt()),
        StageMapTheme.ALIEN_MOTHERSHIP to BiomeAtmosphereSpec(0x99FB7185.toInt(), 14f, 18f, 2.4f, 0x1AE0526E.toInt()),
        StageMapTheme.DESERT_MILITARY to BiomeAtmosphereSpec(0x99F6DFB8.toInt(), 42f, -6f, 2.2f, 0x1AD99A3B.toInt())
    )

    override fun drawScreenAtmosphereLayer(
        c: Canvas,
        cw: Float,
        ch: Float,
        engine: GameEngine,
        preset: GraphicsPreset
    ) {
        if (preset == GraphicsPreset.LOW) return
        val theme = engine.currentStage.mapTheme
        val spec = biomeSpecs[theme] ?: biomeSpecs.getValue(StageMapTheme.DESERT_MILITARY)
        val adaptive = engine.adaptiveProfile
        val t = engine.worldTime

        // Living biome particles (snowfall, rising jungle bio-spores, embers, sand silt, void motes)
        val particleCount = when (preset) {
            GraphicsPreset.LOW -> 0
            GraphicsPreset.MEDIUM -> 8
            GraphicsPreset.HIGH -> 16
            GraphicsPreset.ULTRA -> 24
        }
        if (particleCount > 0 && adaptive.allowAmbientDust) {
            fillPaint.color = spec.particleColor
            for (i in 0 until particleCount) {
                val baseNx = ((i * 137.5f) % 100f) / 100f
                val baseNy = ((i * 223.1f) % 100f) / 100f
                var px = ((baseNx * cw + t * spec.speedX + sin(t * 1.5f + i) * 18f) % (cw + 30f)) - 15f
                var py = ((baseNy * ch + t * spec.speedY + cos(t * 1.2f + i) * 14f) % (ch + 30f)) - 15f
                if (px < 0f) px += cw + 30f
                if (py < 0f) py += ch + 30f
                val pr = (1.5f + (i % 3) * 0.75f) * spec.sizeScale
                c.drawCircle(px, py, pr, fillPaint)
            }
        }

        fillPaint.color = spec.washColor
        c.drawRect(0f, 0f, cw, ch, fillPaint)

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
