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
import com.example.game.ConcretePad
import com.example.game.EnvProp
import com.example.game.EnvPropKind
import com.example.game.FloorZone
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.Obstacle
import com.example.game.ObstacleKind
import com.example.game.ObstacleRole
import com.example.game.Stage1EnvironmentTextures
import com.example.game.StageMapTheme
import kotlin.math.hypot
import kotlin.math.min

/**
 * Pure 2D top-down obstacle, fence, prop, rooftop, and perimeter wall renderer
 * scoped exclusively to Chapter 1 — Stage 1.
 *
 * Preserves exact collision footprints `(o.x, o.y, o.w, o.h)`, uses deterministic
 * per-obstacle variation, anchors every obstacle with tight contact ambient occlusion
 * + directional SE cast shadows, and performs zero per-frame object allocations.
 */
internal object Stage1DesertObstacleRenderer {
    private val rect = RectF()
    private val tmpPath = Path()
    private val shaderMatrix = Matrix()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shaderLayerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val roofAlphaPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val oilFadeGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x64140D08, 0x361B120B, 0x001B120B),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
    )

    private val sandbagGlazes = intArrayOf(
        0x3C9A8258,
        0x3C866F48,
        0x3CA89167,
        0x3C75603E
    )

    fun drawObstacles(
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
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context)
        val obstacles = engine.obstacles
        val showShadows = preset.showShadows
        val detailTier = presetRank(preset)
        val worldTime = engine.worldTime

        for (i in obstacles.indices) {
            val o = obstacles[i]
            if (o.x + o.w < viewL - 56f || o.x > viewR + 56f ||
                o.y + o.h < viewT - 56f || o.y > viewB + 56f
            ) {
                continue
            }
            if (o.role == ObstacleRole.VEHICLE_WRECK) continue

            val seed = obstacleSeed(o)
            val flash = o.hitFlash > 0.1f

            // Grounded anti-floating shadow rig (contact AO + SE cast shadow + windward sand skirt)
            drawGroundedObstacleShadow(c, o, s1Tex, showShadows, detailTier)

            if (flash) {
                fillPaint.color = 0xFFFFFFFF.toInt()
                rect.set(o.x, o.y, o.x + o.w, o.y + o.h)
                c.drawRoundRect(rect, 4f, 4f, fillPaint)
                continue
            }

            when {
                o.role == ObstacleRole.COMPOUND_WALL ->
                    drawDesertCompoundWall(c, o, seed, tex, s1Tex, detailTier)
                o.role == ObstacleRole.SECURITY_AIRLOCK ->
                    drawDesertConcreteBarrier(c, o, seed, tex, s1Tex, isAirlockCheckpoint = true, detailTier = detailTier)
                o.role == ObstacleRole.PILLAR || o.role == ObstacleRole.CRYSTAL_PYLON ->
                    drawDesertStonePillar(c, o, seed, tex, s1Tex, detailTier)
                o.role == ObstacleRole.MACHINERY ->
                    drawDesertMachinery(c, o, seed, tex, s1Tex, worldTime, detailTier)
                o.kind == ObstacleKind.BUILDING || o.role == ObstacleRole.BUNKER_STRUCTURE ->
                    drawDesertBuilding(c, o, seed, tex, s1Tex, worldTime, detailTier)
                o.kind == ObstacleKind.CONTAINER_OLIVE ||
                    o.kind == ObstacleKind.CONTAINER_RUST ||
                    o.kind == ObstacleKind.CONTAINER_STEEL ->
                    drawDesertContainer(c, o, seed, tex, s1Tex, detailTier)
                o.kind == ObstacleKind.SANDBAG ->
                    drawDesertSandbagStack(c, o, seed, tex, s1Tex, detailTier)
                o.kind == ObstacleKind.CONCRETE ->
                    drawDesertConcreteBarrier(c, o, seed, tex, s1Tex, isAirlockCheckpoint = false, detailTier = detailTier)
                o.kind == ObstacleKind.CRATE ->
                    drawDesertCrate(c, o, seed, tex, s1Tex, detailTier)
                else ->
                    drawDesertConcreteBarrier(c, o, seed, tex, s1Tex, isAirlockCheckpoint = false, detailTier = detailTier)
            }
        }
    }

    private fun drawGroundedObstacleShadow(
        c: Canvas,
        o: Obstacle,
        s1Tex: Stage1EnvironmentTextures,
        showShadows: Boolean,
        detailTier: Int
    ) {
        val corner = when (o.kind) {
            ObstacleKind.SANDBAG -> 8f
            ObstacleKind.BUILDING -> 6f
            ObstacleKind.CONCRETE -> 4f
            else -> 4f
        }
        val heightFactor = when {
            o.kind == ObstacleKind.BUILDING || o.role == ObstacleRole.BUNKER_STRUCTURE -> 1.50f
            o.kind == ObstacleKind.CONTAINER_OLIVE ||
                o.kind == ObstacleKind.CONTAINER_RUST ||
                o.kind == ObstacleKind.CONTAINER_STEEL ||
                o.role == ObstacleRole.COMPOUND_WALL -> 1.18f
            o.kind == ObstacleKind.CRATE -> 0.78f
            else -> 0.56f
        }

        if (showShadows) {
            val sx = 9.5f * heightFactor
            val sy = 11.5f * heightFactor
            // Soft outer penumbra
            fillPaint.color = 0x2A100A06
            rect.set(o.x + sx * 0.45f, o.y + sy * 0.45f, o.x + o.w + sx * 1.32f, o.y + o.h + sy * 1.32f)
            c.drawRoundRect(rect, corner + 3f, corner + 3f, fillPaint)
            // Sharper inner directional cast shadow
            fillPaint.color = 0x62110B07
            rect.set(o.x + 2f, o.y + 2f, o.x + o.w + sx, o.y + o.h + sy)
            c.drawRoundRect(rect, corner + 1f, corner + 1f, fillPaint)
        }

        // Tight ground contact AO collar right around the base so obstacles never appear floating
        fillPaint.color = 0x7A100A06
        rect.set(o.x - 2.2f, o.y - 1.8f, o.x + o.w + 2.8f, o.y + o.h + 3.2f)
        c.drawRoundRect(rect, corner + 1f, corner + 1f, fillPaint)

        // Subtle windblown desert sand skirt along the leeward N/W edge
        if (detailTier >= 1) {
            shaderLayerPaint.shader = s1Tex.sandLightWindPaint.shader
            shaderLayerPaint.colorFilter = s1Tex.sandLightWindPaint.colorFilter
            shaderLayerPaint.alpha = 88
            rect.set(o.x - 3f, o.y - 3f, o.x + o.w * 0.78f, o.y + 3.5f)
            c.drawRoundRect(rect, 3f, 3f, shaderLayerPaint)
            if (o.kind != ObstacleKind.SANDBAG) {
                rect.set(o.x - 3f, o.y - 2f, o.x + 3.5f, o.y + o.h * 0.65f)
                c.drawRoundRect(rect, 3f, 3f, shaderLayerPaint)
            }
        }
    }

    private fun drawDesertSandbagStack(
        c: Canvas,
        o: Obstacle,
        seed: Int,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        detailTier: Int
    ) {
        val horizontal = o.w >= o.h
        // Subtle sand-spillage apron inside outer 1px perimeter so bags settle into earth
        fillPaint.color = 0x4898784E
        rect.set(o.x, o.y, o.x + o.w, o.y + o.h)
        c.drawRoundRect(rect, 7f, 7f, fillPaint)

        if (horizontal) {
            val rows = if (o.h >= 28f) 2 else 1
            val rowH = if (rows == 2) o.h * 0.62f else o.h
            val bagStep = 25f
            for (row in 0 until rows) {
                val ry = if (rows == 2) {
                    if (row == 0) o.y + o.h - rowH else o.y
                } else {
                    o.y
                }
                val startOffset = if (row == 1) 11f else 0f
                var bx = o.x
                var colIdx = 0
                while (bx < o.x + o.w - 4f) {
                    val targetW = if (colIdx == 0 && startOffset > 0f) bagStep * 0.68f else bagStep
                    val bw = min(targetW, o.x + o.w - bx)
                    drawSingleSandbag(c, bx, ry, bw, rowH, seed + row * 17 + colIdx * 31, horizontal = true, tex = tex, detailTier = detailTier)
                    bx += bw - 1.5f
                    colIdx++
                }
            }
        } else {
            val cols = if (o.w >= 28f) 2 else 1
            val colW = if (cols == 2) o.w * 0.62f else o.w
            val bagStep = 25f
            for (col in 0 until cols) {
                val rx = if (cols == 2) {
                    if (col == 0) o.x + o.w - colW else o.x
                } else {
                    o.x
                }
                val startOffset = if (col == 1) 11f else 0f
                var by = o.y
                var rowIdx = 0
                while (by < o.y + o.h - 4f) {
                    val targetH = if (rowIdx == 0 && startOffset > 0f) bagStep * 0.68f else bagStep
                    val bh = min(targetH, o.y + o.h - by)
                    drawSingleSandbag(c, rx, by, colW, bh, seed + col * 19 + rowIdx * 29, horizontal = false, tex = tex, detailTier = detailTier)
                    by += bh - 1.5f
                    rowIdx++
                }
            }
        }

        // Dust crown along top sunlit edge
        if (detailTier >= 1) {
            shaderLayerPaint.shader = s1Tex.sandLightWindPaint.shader
            shaderLayerPaint.colorFilter = s1Tex.sandLightWindPaint.colorFilter
            shaderLayerPaint.alpha = 52
            rect.set(o.x + 2f, o.y + 1.5f, o.x + o.w - 2f, o.y + min(7f, o.h * 0.4f))
            c.drawRoundRect(rect, 4f, 4f, shaderLayerPaint)
        }
    }

    private fun drawSingleSandbag(
        c: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        bagSeed: Int,
        horizontal: Boolean,
        tex: BattlefieldTextures,
        detailTier: Int
    ) {
        if (w < 6f || h < 6f) return
        val rad = min(w, h) * 0.42f
        // Dark burlap fold crevice
        rect.set(x, y, x + w, y + h)
        fillPaint.color = 0xFF281F15.toInt()
        c.drawRoundRect(rect, rad, rad, fillPaint)

        // Burlap cloth core with deterministic desert hue variation
        rect.set(x + 1.5f, y + 1.5f, x + w - 1.8f, y + h - 2.0f)
        c.drawRoundRect(rect, (rad - 1.2f).coerceAtLeast(2f), (rad - 1.2f).coerceAtLeast(2f), tex.sandbagPaint)

        val glaze = sandbagGlazes[(bagSeed and 0x7FFF) % sandbagGlazes.size]
        fillPaint.color = glaze
        c.drawRoundRect(rect, (rad - 1.2f).coerceAtLeast(2f), (rad - 1.2f).coerceAtLeast(2f), fillPaint)

        // Sunlit top-left fold cushion
        fillPaint.color = 0x36F6DFB6
        if (horizontal) {
            rect.set(x + 3.5f, y + 2.2f, x + w - 4f, y + h * 0.44f)
        } else {
            rect.set(x + 2.2f, y + 3.5f, x + w * 0.44f, y + h - 4f)
        }
        c.drawRoundRect(rect, rad * 0.5f, rad * 0.5f, fillPaint)

        // Stitched twine tie & seam line
        if (detailTier >= 1) {
            strokePaint.color = 0x6235281A
            strokePaint.strokeWidth = 1.4f
            if (horizontal) {
                val midX = x + w * 0.5f
                c.drawLine(x + 4.5f, y + h * 0.5f, x + w - 4.5f, y + h * 0.5f, strokePaint)
                strokePaint.color = 0x82C7AF82.toInt()
                c.drawLine(midX, y + 2.5f, midX, y + h - 2.5f, strokePaint)
            } else {
                val midY = y + h * 0.5f
                c.drawLine(x + w * 0.5f, y + 4.5f, x + w * 0.5f, y + h - 4.5f, strokePaint)
                strokePaint.color = 0x82C7AF82.toInt()
                c.drawLine(x + 2.5f, midY, x + w - 2.5f, midY, strokePaint)
            }
        }
    }

    private fun drawDesertConcreteBarrier(
        c: Canvas,
        o: Obstacle,
        seed: Int,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        isAirlockCheckpoint: Boolean,
        detailTier: Int
    ) {
        val horizontal = o.w >= o.h
        // Outer chamfered Jersey-barrier footing exactly matching (o.x, o.y, o.w, o.h)
        rect.set(o.x, o.y, o.x + o.w, o.y + o.h)
        c.drawRoundRect(rect, 3.5f, 3.5f, s1Tex.stoneWarmConcretePaint)

        // Sun-bleached desert concrete tint
        fillPaint.color = if (isAirlockCheckpoint) 0x3A6E6250 else 0x2AE2CFA8
        c.drawRoundRect(rect, 3.5f, 3.5f, fillPaint)

        // Outer structural casing border
        strokePaint.color = 0xFF332B22.toInt()
        strokePaint.strokeWidth = 2.6f
        c.drawRoundRect(rect, 3.5f, 3.5f, strokePaint)

        // Top-down Jersey barrier sloped shoulders & raised spine ridge
        val inset = min(o.w, o.h) * 0.24f
        if (horizontal) {
            // NW sloped bright concrete shoulder
            fillPaint.color = 0x3DF8E7C8
            c.drawRect(o.x + 2f, o.y + 2f, o.x + o.w - 2f, o.y + inset, fillPaint)
            // SE sloped shaded concrete shoulder
            fillPaint.color = 0x4E1B150F
            c.drawRect(o.x + 2f, o.y + o.h - inset, o.x + o.w - 2f, o.y + o.h - 2f, fillPaint)
            // Flat top spine
            rect.set(o.x + 4f, o.y + inset, o.x + o.w - 4f, o.y + o.h - inset)
            c.drawRect(rect, tex.concretePaint)
            fillPaint.color = 0x2EE3CEAA
            c.drawRect(rect, fillPaint)
            strokePaint.color = 0x722A221A
            strokePaint.strokeWidth = 1.6f
            c.drawLine(o.x + 3f, o.y + inset, o.x + o.w - 3f, o.y + inset, strokePaint)
            c.drawLine(o.x + 3f, o.y + o.h - inset, o.x + o.w - 3f, o.y + o.h - inset, strokePaint)
        } else {
            fillPaint.color = 0x3DF8E7C8
            c.drawRect(o.x + 2f, o.y + 2f, o.x + inset, o.y + o.h - 2f, fillPaint)
            fillPaint.color = 0x4E1B150F
            c.drawRect(o.x + o.w - inset, o.y + 2f, o.x + o.w - 2f, o.y + o.h - 2f, fillPaint)
            rect.set(o.x + inset, o.y + 4f, o.x + o.w - inset, o.y + o.h - 4f)
            c.drawRect(rect, tex.concretePaint)
            fillPaint.color = 0x2EE3CEAA
            c.drawRect(rect, fillPaint)
            strokePaint.color = 0x722A221A
            strokePaint.strokeWidth = 1.6f
            c.drawLine(o.x + inset, o.y + 3f, o.x + inset, o.y + o.h - 3f, strokePaint)
            c.drawLine(o.x + o.w - inset, o.y + 3f, o.x + o.w - inset, o.y + o.h - 3f, strokePaint)
        }

        // Weathered yellow/charcoal hazard tip markings
        val band = 14f
        fillPaint.color = if (isAirlockCheckpoint || (seed and 1) == 0) 0xDDD6972C.toInt() else 0xC85E6747.toInt()
        if (horizontal) {
            c.drawRect(o.x + 5f, o.y + 5f, o.x + 5f + band, o.y + o.h - 5f, fillPaint)
            if (isAirlockCheckpoint || o.w >= 110f) {
                fillPaint.color = 0xB8211C17.toInt()
                c.drawRect(o.x + o.w - 5f - band * 0.65f, o.y + 5f, o.x + o.w - 5f, o.y + o.h - 5f, fillPaint)
            }
        } else {
            c.drawRect(o.x + 5f, o.y + 5f, o.x + o.w - 5f, o.y + 5f + band, fillPaint)
            if (isAirlockCheckpoint || o.h >= 110f) {
                fillPaint.color = 0xB8211C17.toInt()
                c.drawRect(o.x + 5f, o.y + o.h - 5f - band * 0.65f, o.x + o.w - 5f, o.y + o.h - 5f, fillPaint)
            }
        }

        if (detailTier >= 1) {
            // Segmented Jersey-barrier lift notches & hairline stress cracks
            fillPaint.color = 0xFF1F1A15.toInt()
            if (horizontal && o.w >= 84f) {
                c.drawRect(o.x + o.w * 0.30f - 4f, o.y + o.h * 0.5f - 2f, o.x + o.w * 0.30f + 4f, o.y + o.h * 0.5f + 2f, fillPaint)
                c.drawRect(o.x + o.w * 0.70f - 4f, o.y + o.h * 0.5f - 2f, o.x + o.w * 0.70f + 4f, o.y + o.h * 0.5f + 2f, fillPaint)
                val crackX = o.x + o.w * (0.42f + ((seed and 7) * 0.03f))
                strokePaint.color = 0x7A241C14
                strokePaint.strokeWidth = 1.4f
                c.drawLine(crackX, o.y + 3f, crackX + 6f, o.y + o.h * 0.55f, strokePaint)
                c.drawLine(crackX + 6f, o.y + o.h * 0.55f, crackX + 2f, o.y + o.h - 3f, strokePaint)
            } else if (!horizontal && o.h >= 84f) {
                c.drawRect(o.x + o.w * 0.5f - 2f, o.y + o.h * 0.30f - 4f, o.x + o.w * 0.5f + 2f, o.y + o.h * 0.30f + 4f, fillPaint)
                c.drawRect(o.x + o.w * 0.5f - 2f, o.y + o.h * 0.70f - 4f, o.x + o.w * 0.5f + 2f, o.y + o.h * 0.70f + 4f, fillPaint)
                val crackY = o.y + o.h * (0.42f + ((seed and 7) * 0.03f))
                strokePaint.color = 0x7A241C14
                strokePaint.strokeWidth = 1.4f
                c.drawLine(o.x + 3f, crackY, o.x + o.w * 0.55f, crackY + 6f, strokePaint)
                c.drawLine(o.x + o.w * 0.55f, crackY + 6f, o.x + o.w - 3f, crackY + 2f, strokePaint)
            }
        }

        // Top-left desert sun bevel
        strokePaint.color = 0x5CFDE8C4
        strokePaint.strokeWidth = 1.8f
        c.drawLine(o.x + 2f, o.y + 2f, o.x + o.w - 2f, o.y + 2f, strokePaint)
        c.drawLine(o.x + 2f, o.y + 2f, o.x + 2f, o.y + o.h - 2f, strokePaint)
    }

    private fun drawDesertCompoundWall(
        c: Canvas,
        o: Obstacle,
        seed: Int,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        detailTier: Int
    ) {
        // Sandstone concrete structural outer shell
        fillPaint.color = 0xFF42372A.toInt()
        c.drawRect(o.x, o.y, o.x + o.w, o.y + o.h, fillPaint)

        c.drawRect(o.x + 3.5f, o.y + 3.5f, o.x + o.w - 3.5f, o.y + o.h - 3.5f, s1Tex.stoneWarmConcretePaint)
        fillPaint.color = 0x24C8A36D
        c.drawRect(o.x + 3.5f, o.y + 3.5f, o.x + o.w - 3.5f, o.y + o.h - 3.5f, fillPaint)

        // Recessed cap coping strip along center ridge
        val horizontal = o.w >= o.h
        if (horizontal) {
            c.drawRect(o.x + 4f, o.y + 9f, o.x + o.w - 4f, o.y + o.h - 9f, tex.concretePaint)
            fillPaint.color = 0x20D6B688
            c.drawRect(o.x + 4f, o.y + 9f, o.x + o.w - 4f, o.y + o.h - 9f, fillPaint)
            strokePaint.color = 0x7A271E16
            strokePaint.strokeWidth = 2.0f
            var jx = o.x + 58f
            var idx = 0
            while (jx < o.x + o.w - 22f) {
                c.drawLine(jx, o.y + 3f, jx, o.y + o.h - 3f, strokePaint)
                if (detailTier >= 1 && (idx + seed) % 2 == 0) {
                    fillPaint.color = 0xFF2B241D.toInt()
                    c.drawCircle(jx - 8f, o.y + o.h * 0.5f, 2.2f, fillPaint)
                    c.drawCircle(jx + 8f, o.y + o.h * 0.5f, 2.2f, fillPaint)
                }
                jx += 58f
                idx++
            }
        } else {
            c.drawRect(o.x + 9f, o.y + 4f, o.x + o.w - 9f, o.y + o.h - 4f, tex.concretePaint)
            fillPaint.color = 0x20D6B688
            c.drawRect(o.x + 9f, o.y + 4f, o.x + o.w - 9f, o.y + o.h - 4f, fillPaint)
            strokePaint.color = 0x7A271E16
            strokePaint.strokeWidth = 2.0f
            var jy = o.y + 58f
            var idx = 0
            while (jy < o.y + o.h - 22f) {
                c.drawLine(o.x + 3f, jy, o.x + o.w - 3f, jy, strokePaint)
                if (detailTier >= 1 && (idx + seed) % 2 == 0) {
                    fillPaint.color = 0xFF2B241D.toInt()
                    c.drawCircle(o.x + o.w * 0.5f, jy - 8f, 2.2f, fillPaint)
                    c.drawCircle(o.x + o.w * 0.5f, jy + 8f, 2.2f, fillPaint)
                }
                jy += 58f
                idx++
            }
        }

        // Sand buildup tucked lightly on upper-left masonry seam
        if (detailTier >= 1) {
            shaderLayerPaint.shader = s1Tex.sandLightWindPaint.shader
            shaderLayerPaint.colorFilter = s1Tex.sandLightWindPaint.colorFilter
            shaderLayerPaint.alpha = 74
            c.drawRect(o.x + 4f, o.y + 2f, o.x + o.w * 0.52f, o.y + min(9f, o.h * 0.35f), shaderLayerPaint)
        }

        // Sunlit NW bevel & deep SE edge
        strokePaint.color = 0x5EEFD6AC
        strokePaint.strokeWidth = 2.2f
        c.drawLine(o.x + 1.5f, o.y + 1.5f, o.x + o.w - 1.5f, o.y + 1.5f, strokePaint)
        c.drawLine(o.x + 1.5f, o.y + 1.5f, o.x + 1.5f, o.y + o.h - 1.5f, strokePaint)
        strokePaint.color = 0xAA17120D.toInt()
        c.drawLine(o.x + 1.5f, o.y + o.h - 1.5f, o.x + o.w - 1.5f, o.y + o.h - 1.5f, strokePaint)
        c.drawLine(o.x + o.w - 1.5f, o.y + 1.5f, o.x + o.w - 1.5f, o.y + o.h - 1.5f, strokePaint)
    }

    private fun drawDesertContainer(
        c: Canvas,
        o: Obstacle,
        seed: Int,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        detailTier: Int
    ) {
        val basePaint = when (o.kind) {
            ObstacleKind.CONTAINER_OLIVE -> tex.corrugatedOlivePaint
            ObstacleKind.CONTAINER_RUST -> tex.corrugatedRustPaint
            else -> tex.corrugatedSteelPaint
        }
        c.drawRect(o.x, o.y, o.x + o.w, o.y + o.h, basePaint)

        // Deterministic desert sun-fade & dust wash so containers vary subtly across yards
        val tintWash = when {
            o.kind == ObstacleKind.CONTAINER_RUST -> if ((seed and 1) == 0) 0x26A85E2F else 0x1E874422
            o.kind == ObstacleKind.CONTAINER_OLIVE -> if ((seed and 1) == 0) 0x208C7E4B else 0x1A6B6F46
            else -> if ((seed and 1) == 0) 0x229C8E74 else 0x1C737E86
        }
        fillPaint.color = tintWash
        c.drawRect(o.x, o.y, o.x + o.w, o.y + o.h, fillPaint)

        // Sand dust settling along container roof edges
        if (detailTier >= 1) {
            shaderLayerPaint.shader = s1Tex.sandLightWindPaint.shader
            shaderLayerPaint.colorFilter = s1Tex.sandLightWindPaint.colorFilter
            shaderLayerPaint.alpha = 54
            c.drawRect(o.x + 5f, o.y + 4f, o.x + o.w - 5f, o.y + min(14f, o.h * 0.28f), shaderLayerPaint)
        }

        // Crisp steel perimeter frame
        strokePaint.color = 0xFF1A1815.toInt()
        strokePaint.strokeWidth = 4f
        c.drawRect(o.x + 1.5f, o.y + 1.5f, o.x + o.w - 1.5f, o.y + o.h - 1.5f, strokePaint)

        // Corrugated steel roof ribs & locking door seam on far end
        val horiz = o.w >= o.h
        if (detailTier >= 1) {
            strokePaint.color = 0x3A0F0D0B
            strokePaint.strokeWidth = 2f
            if (horiz) {
                var rx = o.x + 18f
                while (rx < o.x + o.w - 18f) {
                    c.drawLine(rx, o.y + 6f, rx, o.y + o.h - 6f, strokePaint)
                    rx += 16f
                }
                // Cargo door header frame on right end
                fillPaint.color = 0xFF282B2E.toInt()
                c.drawRect(o.x + o.w - 11f, o.y + 4f, o.x + o.w - 4f, o.y + o.h - 4f, fillPaint)
            } else {
                var ry = o.y + 18f
                while (ry < o.y + o.h - 18f) {
                    c.drawLine(o.x + 6f, ry, o.x + o.w - 6f, ry, strokePaint)
                    ry += 16f
                }
                fillPaint.color = 0xFF282B2E.toInt()
                c.drawRect(o.x + 4f, o.y + o.h - 11f, o.x + o.w - 4f, o.y + o.h - 4f, fillPaint)
            }

            // Deterministic weathered rust patch on older containers
            if (o.kind == ObstacleKind.CONTAINER_RUST || (seed and 3) == 0) {
                val px = o.x + o.w * (0.28f + ((seed and 3) * 0.14f))
                val py = o.y + o.h * (0.30f + (((seed shr 2) and 3) * 0.12f))
                fillPaint.color = 0x4E7C3B1E
                c.drawOval(px - 14f, py - 10f, px + 14f, py + 10f, fillPaint)
            }
        }

        // 4 corner ISO twist-lock castings
        fillPaint.color = 0xFF2C3036.toInt()
        c.drawRect(o.x, o.y, o.x + 9f, o.y + 9f, fillPaint)
        c.drawRect(o.x + o.w - 9f, o.y, o.x + o.w, o.y + 9f, fillPaint)
        c.drawRect(o.x, o.y + o.h - 9f, o.x + 9f, o.y + o.h, fillPaint)
        c.drawRect(o.x + o.w - 9f, o.y + o.h - 9f, o.x + o.w, o.y + o.h, fillPaint)

        // Stencil cargo ID bar & secondary stripe
        fillPaint.color = if ((seed and 1) == 0) 0xA8DF9D38.toInt() else 0x98DCD4C2.toInt()
        if (horiz) {
            c.drawRect(o.x + 14f, o.y + 9f, o.x + min(o.w - 16f, 44f), o.y + 14f, fillPaint)
        } else {
            c.drawRect(o.x + 9f, o.y + 14f, o.x + 14f, o.y + min(o.h - 16f, 44f), fillPaint)
        }

        // NW sunlit edge bevel
        strokePaint.color = 0x52F5DFC0
        strokePaint.strokeWidth = 2f
        c.drawLine(o.x + 2f, o.y + 2f, o.x + o.w - 2f, o.y + 2f, strokePaint)
        c.drawLine(o.x + 2f, o.y + 2f, o.x + 2f, o.y + o.h - 2f, strokePaint)
    }

    private fun drawDesertCrate(
        c: Canvas,
        o: Obstacle,
        seed: Int,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        detailTier: Int
    ) {
        rect.set(o.x, o.y, o.x + o.w, o.y + o.h)
        // Warm sun-bleached timber fill over wood plank shader so crates read cleanly against desert sand
        c.drawRoundRect(rect, 3.5f, 3.5f, tex.woodCratePaint)
        fillPaint.color = if ((seed and 1) == 0) 0x4EC48E48 else 0x48AA773B
        c.drawRoundRect(rect, 3.5f, 3.5f, fillPaint)

        // Outer timber border frame
        strokePaint.color = 0xFF3E2D1A.toInt()
        strokePaint.strokeWidth = 4.5f
        c.drawRoundRect(rect, 3.5f, 3.5f, strokePaint)

        // Plank slats & diagonal cross-batten inside crate
        val horizPlanks = (seed and 1) == 0
        if (detailTier >= 1) {
            strokePaint.color = 0x622B1E10
            strokePaint.strokeWidth = 1.6f
            if (horizPlanks) {
                c.drawLine(o.x + 6f, o.y + o.h * 0.35f, o.x + o.w - 6f, o.y + o.h * 0.35f, strokePaint)
                c.drawLine(o.x + 6f, o.y + o.h * 0.65f, o.x + o.w - 6f, o.y + o.h * 0.65f, strokePaint)
            } else {
                c.drawLine(o.x + o.w * 0.35f, o.y + 6f, o.x + o.w * 0.35f, o.y + o.h - 6f, strokePaint)
                c.drawLine(o.x + o.w * 0.65f, o.y + 6f, o.x + o.w * 0.65f, o.y + o.h - 6f, strokePaint)
            }
        }

        // Cross-batten brace
        strokePaint.color = 0xFF5D4629.toInt()
        strokePaint.strokeWidth = 3.8f
        if ((seed and 2) == 0) {
            c.drawLine(o.x + 6f, o.y + 6f, o.x + o.w - 6f, o.y + o.h - 6f, strokePaint)
            c.drawLine(o.x + o.w - 6f, o.y + 6f, o.x + 6f, o.y + o.h - 6f, strokePaint)
        } else {
            c.drawLine(o.x + 6f, o.y + 6f, o.x + o.w - 6f, o.y + o.h - 6f, strokePaint)
        }

        // Sand dust nestled on upper edge
        if (detailTier >= 1) {
            shaderLayerPaint.shader = s1Tex.sandLightWindPaint.shader
            shaderLayerPaint.colorFilter = s1Tex.sandLightWindPaint.colorFilter
            shaderLayerPaint.alpha = 52
            c.drawRect(o.x + 4f, o.y + 2f, o.x + o.w - 4f, o.y + 8f, shaderLayerPaint)
        }

        // Dark wrought-iron corner brackets with bolt pips
        fillPaint.color = 0xFF23262A.toInt()
        c.drawRect(o.x, o.y, o.x + 7.5f, o.y + 7.5f, fillPaint)
        c.drawRect(o.x + o.w - 7.5f, o.y, o.x + o.w, o.y + 7.5f, fillPaint)
        c.drawRect(o.x, o.y + o.h - 7.5f, o.x + 7.5f, o.y + o.h, fillPaint)
        c.drawRect(o.x + o.w - 7.5f, o.y + o.h - 7.5f, o.x + o.w, o.y + o.h, fillPaint)

        // Amber military supply stencil badge in center
        val cx = o.x + o.w * 0.5f
        val cy = o.y + o.h * 0.5f
        fillPaint.color = 0xEEDF9E34.toInt()
        c.drawRect(cx - 5.5f, cy - 5.5f, cx + 5.5f, cy + 5.5f, fillPaint)
        strokePaint.color = 0x99352412.toInt()
        strokePaint.strokeWidth = 1.4f
        c.drawRect(cx - 5.5f, cy - 5.5f, cx + 5.5f, cy + 5.5f, strokePaint)

        // Sunlit top-left edge highlight
        strokePaint.color = 0x62FAE5BC
        strokePaint.strokeWidth = 1.8f
        c.drawLine(o.x + 2f, o.y + 2f, o.x + o.w - 2f, o.y + 2f, strokePaint)
        c.drawLine(o.x + 2f, o.y + 2f, o.x + 2f, o.y + o.h - 2f, strokePaint)
    }

    private fun drawDesertBuilding(
        c: Canvas,
        o: Obstacle,
        seed: Int,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        worldTime: Float,
        detailTier: Int
    ) {
        rect.set(o.x, o.y, o.x + o.w, o.y + o.h)
        fillPaint.color = 0xFF3E3327.toInt()
        c.drawRoundRect(rect, 4f, 4f, fillPaint)

        // Sandstone-concrete roof slab
        c.drawRect(o.x + 7f, o.y + 7f, o.x + o.w - 7f, o.y + o.h - 7f, tex.bunkerRoofPaint)
        fillPaint.color = 0x2AB88F59
        c.drawRect(o.x + 7f, o.y + 7f, o.x + o.w - 7f, o.y + o.h - 7f, fillPaint)

        if (detailTier >= 1) {
            shaderLayerPaint.shader = s1Tex.sandLightWindPaint.shader
            shaderLayerPaint.colorFilter = s1Tex.sandLightWindPaint.colorFilter
            shaderLayerPaint.alpha = 72
            c.drawRect(o.x + 7f, o.y + 7f, o.x + o.w - 7f, o.y + min(22f, o.h * 0.25f), shaderLayerPaint)
        }

        // Inner parapet frame
        strokePaint.color = 0x8A271F17.toInt()
        strokePaint.strokeWidth = 2.4f
        c.drawRect(o.x + 8f, o.y + 8f, o.x + o.w - 8f, o.y + o.h - 8f, strokePaint)
        strokePaint.color = 0x62FDE6C4
        strokePaint.strokeWidth = 2.2f
        c.drawLine(o.x + 2f, o.y + 2f, o.x + o.w - 2f, o.y + 2f, strokePaint)
        c.drawLine(o.x + 2f, o.y + 2f, o.x + 2f, o.y + o.h - 2f, strokePaint)

        if (o.w >= 84f && o.h >= 72f) {
            when ((seed and 0x7FFF) % 3) {
                0 -> {
                    // Rotating HVAC exhaust fan + louver box
                    val fanCx = o.x + o.w * 0.32f
                    val fanCy = o.y + o.h * 0.5f
                    fillPaint.color = 0xFF2B241C.toInt()
                    c.drawRect(fanCx - 18f, fanCy - 18f, fanCx + 18f, fanCy + 18f, fillPaint)
                    fillPaint.color = 0xFF131518.toInt()
                    c.drawCircle(fanCx, fanCy, 13f, fillPaint)
                    c.save()
                    c.rotate(worldTime * 145f, fanCx, fanCy)
                    strokePaint.color = 0xFFD99A3B.toInt()
                    strokePaint.strokeWidth = 2.6f
                    c.drawLine(fanCx - 10f, fanCy, fanCx + 10f, fanCy, strokePaint)
                    c.drawLine(fanCx, fanCy - 10f, fanCx, fanCy + 10f, strokePaint)
                    c.restore()
                }
                1 -> {
                    // Khaki tactical canvas sun-tarp + tie grommets
                    val tx = o.x + o.w * 0.18f
                    val ty = o.y + o.h * 0.22f
                    val tw = o.w * 0.64f
                    val th = o.h * 0.56f
                    fillPaint.color = 0x9C7D6740.toInt()
                    c.drawRect(tx, ty, tx + tw, ty + th, fillPaint)
                    strokePaint.color = 0xAA3B2F1D.toInt()
                    strokePaint.strokeWidth = 2f
                    c.drawRect(tx, ty, tx + tw, ty + th, strokePaint)
                }
                else -> {
                    // Rooftop solar panel + conduit pipe
                    val sx = o.x + o.w * 0.20f
                    val sy = o.y + o.h * 0.24f
                    val sw = min(72f, o.w * 0.60f)
                    val sh = min(44f, o.h * 0.50f)
                    fillPaint.color = 0xFF182A42.toInt()
                    c.drawRect(sx, sy, sx + sw, sy + sh, fillPaint)
                    strokePaint.color = 0xFF5C7FA5.toInt()
                    strokePaint.strokeWidth = 1.6f
                    c.drawRect(sx, sy, sx + sw, sy + sh, strokePaint)
                    c.drawLine(sx + sw * 0.5f, sy, sx + sw * 0.5f, sy + sh, strokePaint)
                }
            }
        }
    }

    private fun drawDesertStonePillar(
        c: Canvas,
        o: Obstacle,
        seed: Int,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        detailTier: Int
    ) {
        rect.set(o.x, o.y, o.x + o.w, o.y + o.h)
        c.drawRoundRect(rect, 7f, 7f, tex.rockWallPaint)
        fillPaint.color = 0x2AD2AE79
        c.drawRoundRect(rect, 7f, 7f, fillPaint)

        strokePaint.color = 0xFF33281D.toInt()
        strokePaint.strokeWidth = 3f
        c.drawRoundRect(rect, 7f, 7f, strokePaint)

        rect.set(o.x + 8f, o.y + 8f, o.x + o.w - 8f, o.y + o.h - 8f)
        c.drawRoundRect(rect, 4f, 4f, s1Tex.sandstoneFlagstonePaint)
        if (detailTier >= 1) {
            strokePaint.color = 0x62E6AA44
            strokePaint.strokeWidth = 2f
            c.drawRoundRect(rect, 4f, 4f, strokePaint)
        }
    }

    private fun drawDesertMachinery(
        c: Canvas,
        o: Obstacle,
        seed: Int,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        worldTime: Float,
        detailTier: Int
    ) {
        fillPaint.color = 0xFF2C261F.toInt()
        c.drawRect(o.x, o.y, o.x + o.w, o.y + o.h, fillPaint)
        c.drawRect(o.x + 4f, o.y + 4f, o.x + o.w - 4f, o.y + o.h - 4f, tex.bunkerRoofPaint)
        fillPaint.color = 0x36BA8D52
        c.drawRect(o.x + 4f, o.y + 4f, o.x + o.w - 4f, o.y + o.h - 4f, fillPaint)

        val fanR = (min(o.w, o.h) * 0.30f).coerceIn(9f, 22f)
        val fanCx = o.x + min(o.w * 0.34f, 42f)
        val fanCy = o.y + o.h * 0.5f
        fillPaint.color = 0xFF101214.toInt()
        c.drawCircle(fanCx, fanCy, fanR, fillPaint)
        c.save()
        c.rotate(worldTime * 140f + (seed % 90), fanCx, fanCy)
        strokePaint.color = 0xCCD99A3B.toInt()
        strokePaint.strokeWidth = 2.8f
        c.drawLine(fanCx - fanR * 0.75f, fanCy, fanCx + fanR * 0.75f, fanCy, strokePaint)
        c.drawLine(fanCx, fanCy - fanR * 0.75f, fanCx, fanCy + fanR * 0.75f, strokePaint)
        c.restore()

        if (detailTier >= 1) {
            shaderLayerPaint.shader = s1Tex.sandLightWindPaint.shader
            shaderLayerPaint.colorFilter = s1Tex.sandLightWindPaint.colorFilter
            shaderLayerPaint.alpha = 52
            c.drawRect(o.x + 4f, o.y + 2f, o.x + o.w - 4f, o.y + 8f, shaderLayerPaint)
        }
    }

    fun drawDesertBarbedWireFence(
        c: Canvas,
        x: Float,
        y: Float,
        length: Float,
        s1Tex: Stage1EnvironmentTextures,
        showShadows: Boolean
    ) {
        // Ground shadow strip + wind-blown sand berm beneath fence line
        if (showShadows) {
            fillPaint.color = 0x38120C06
            c.drawRect(x - 2f, y + 1.5f, x + length + 4f, y + 7.5f, fillPaint)
        }
        shaderLayerPaint.shader = s1Tex.sandLightWindPaint.shader
        shaderLayerPaint.colorFilter = s1Tex.sandLightWindPaint.colorFilter
        shaderLayerPaint.alpha = 72
        c.drawRect(x - 4f, y - 4f, x + length + 4f, y + 5f, shaderLayerPaint)

        // Taut rusted guide wires
        strokePaint.color = 0xB8463C31.toInt()
        strokePaint.strokeWidth = 1.6f
        c.drawLine(x, y - 2.6f, x + length, y - 2.6f, strokePaint)
        c.drawLine(x, y + 2.6f, x + length, y + 2.6f, strokePaint)

        // Crossed diagonal razor-wire coils & barb glint ticks
        var wx = x + 3f
        var flip = false
        while (wx < x + length - 10f) {
            val nx = min(wx + 12f, x + length - 2f)
            val yTop = if (flip) y - 4.5f else y + 4.5f
            val yBot = if (flip) y + 4.5f else y - 4.5f
            strokePaint.color = 0xAA312A22.toInt()
            strokePaint.strokeWidth = 1.5f
            c.drawLine(wx, yTop, nx, yBot, strokePaint)
            strokePaint.color = 0x5EE5DAC6
            strokePaint.strokeWidth = 0.9f
            c.drawLine(wx, yBot * 0.5f + y * 0.5f, (wx + nx) * 0.5f, yTop, strokePaint)
            wx += 11f
            flip = !flip
        }

        // Steel T-posts anchored into small sandstone post collars
        var px = x
        while (px <= x + length + 2f) {
            val clampedX = min(px, x + length)
            if (showShadows) {
                fillPaint.color = 0x5C110B06
                c.drawCircle(clampedX + 2.5f, y + 3.5f, 4.2f, fillPaint)
            }
            fillPaint.color = 0xFF5D4D3B.toInt()
            c.drawCircle(clampedX, y, 4.2f, fillPaint)
            fillPaint.color = 0xFF26221D.toInt()
            c.drawCircle(clampedX, y, 2.9f, fillPaint)
            fillPaint.color = 0xFF9C8970.toInt()
            c.drawCircle(clampedX - 0.6f, y - 0.6f, 1.3f, fillPaint)
            px += 46f
        }
    }

    fun drawDesertWorldBorder(
        c: Canvas,
        engine: GameEngine,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        preset: GraphicsPreset
    ) {
        val w = engine.worldWidth
        val h = engine.worldHeight
        val wallThick = 28f

        // Warm sand drift margin along inner base of perimeter berm
        if (preset != GraphicsPreset.LOW) {
            strokePaint.color = 0x4CE2BE84
            strokePaint.strokeWidth = 38f
            c.drawRect(0f, 0f, w, h, strokePaint)
        }

        // Weathered sandstone-concrete retaining wall perimeter
        strokePaint.color = 0xFF2F251C.toInt()
        strokePaint.strokeWidth = wallThick
        c.drawRect(0f, 0f, w, h, strokePaint)

        // Sandstone concrete coping face
        strokePaint.color = 0xFF6B5944.toInt()
        strokePaint.strokeWidth = 14f
        c.drawRect(6f, 6f, w - 6f, h - 6f, strokePaint)

        // Segmented Hesco/concrete wall expansion joints & amber warning bezel
        strokePaint.color = 0x7AD99A3B
        strokePaint.strokeWidth = 2.6f
        c.drawRect(14f, 14f, w - 14f, h - 14f, strokePaint)

        if (preset != GraphicsPreset.LOW) {
            strokePaint.color = 0x8A1E1711.toInt()
            strokePaint.strokeWidth = 2.5f
            var x = 160f
            while (x < w - 120f) {
                c.drawLine(x, 0f, x, wallThick * 0.7f, strokePaint)
                c.drawLine(x, h - wallThick * 0.7f, x, h, strokePaint)
                x += 160f
            }
            var y = 160f
            while (y < h - 120f) {
                c.drawLine(0f, y, wallThick * 0.7f, y, strokePaint)
                c.drawLine(w - wallThick * 0.7f, y, w, y, strokePaint)
                y += 160f
            }
        }
    }

    fun drawStage1EnvProps(
        c: Canvas,
        engine: GameEngine,
        tex: BattlefieldTextures,
        s1Tex: Stage1EnvironmentTextures,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        val props = engine.mapEnvProps
        val zones = engine.mapFloorZones
        val pads = engine.concretePads
        val accentArgb = BattlefieldArchitectureNative.accentArgbForTheme(StageMapTheme.DESERT_MILITARY)

        val spawnX = engine.activeMap.playerSpawnX
        val spawnY = engine.activeMap.playerSpawnY

        for (i in props.indices) {
            val p = props[i]
            if (p.x + p.w < viewL - 60f || p.x > viewR + 60f || p.y + p.h < viewT - 60f || p.y > viewB + 60f) {
                continue
            }
            val cx = p.x + p.w * 0.5f
            val cy = p.y + p.h * 0.5f
            when (p.kind) {
                EnvPropKind.OIL_STAIN -> {
                    // Smoothly feathered radial oil & soot stain (no crisp oval cutout border)
                    val rx = (p.w * 0.52f).coerceAtLeast(18f)
                    val ry = (p.h * 0.52f).coerceAtLeast(14f)
                    shaderMatrix.reset()
                    shaderMatrix.setScale(rx, ry)
                    shaderMatrix.postTranslate(cx, cy)
                    oilFadeGradient.setLocalMatrix(shaderMatrix)
                    gradPaint.shader = oilFadeGradient
                    c.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, gradPaint)
                    shaderMatrix.reset()
                    shaderMatrix.setScale(rx * 0.65f, ry * 0.72f)
                    shaderMatrix.postTranslate(cx - rx * 0.14f, cy + ry * 0.10f)
                    oilFadeGradient.setLocalMatrix(shaderMatrix)
                    gradPaint.shader = oilFadeGradient
                    c.drawOval(cx - rx * 0.8f, cy - ry * 0.6f, cx + rx * 0.5f, cy + ry * 0.8f, gradPaint)
                    gradPaint.shader = null
                }
                EnvPropKind.FLOOR_GRATE -> {
                    // Keep the central Helipad landing deck & main crossroads clean
                    if (hypot(cx - spawnX, cy - spawnY) < 200f) continue

                    val strictlyInsideDeck = isStrictlyInsideFloorZoneOrPad(p.x, p.y, p.w, p.h, zones, pads)
                    if (strictlyInsideDeck) {
                        // Crisp interior ventilation/drainage grate recessed inside concrete/stone bay
                        fillPaint.color = 0xFF0A0C0E.toInt()
                        c.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, fillPaint)
                        strokePaint.color = 0xFF47494A.toInt()
                        strokePaint.strokeWidth = 3.0f
                        var gx = p.x + 10f
                        while (gx < p.x + p.w - 4f) {
                            c.drawLine(gx, p.y, gx, p.y + p.h, strokePaint)
                            gx += 12f
                        }
                        strokePaint.color = 0xFF2B2823.toInt()
                        strokePaint.strokeWidth = 2.0f
                        var gy = p.y + 10f
                        while (gy < p.y + p.h - 4f) {
                            c.drawLine(p.x, gy, p.x + p.w, gy, strokePaint)
                            gy += 14f
                        }
                        strokePaint.color = 0xFF6B5D4A.toInt()
                        strokePaint.strokeWidth = 3.5f
                        c.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, strokePaint)
                    } else if (!isNearPerimeterWallOrLane(p.x, p.y, p.w, p.h, engine)) {
                        // Open desert surface: half-buried weathered sandstone utility slab instead of floating black grate
                        shaderLayerPaint.shader = s1Tex.compactedDirtPaint.shader
                        shaderLayerPaint.colorFilter = s1Tex.compactedDirtPaint.colorFilter
                        shaderLayerPaint.alpha = 145
                        rect.set(p.x - 10f, p.y - 10f, p.x + p.w + 10f, p.y + p.h + 10f)
                        c.drawRoundRect(rect, 10f, 10f, shaderLayerPaint)

                        rect.set(p.x, p.y, p.x + p.w, p.y + p.h)
                        shaderLayerPaint.shader = s1Tex.sandstoneFlagstonePaint.shader
                        shaderLayerPaint.colorFilter = s1Tex.sandstoneFlagstonePaint.colorFilter
                        shaderLayerPaint.alpha = 195
                        c.drawRoundRect(rect, 5f, 5f, shaderLayerPaint)

                        strokePaint.color = 0x623A2E22
                        strokePaint.strokeWidth = 2.0f
                        c.drawRoundRect(rect, 5f, 5f, strokePaint)

                        // Sand drifted lightly over the slab edge
                        shaderLayerPaint.shader = s1Tex.sandLightWindPaint.shader
                        shaderLayerPaint.colorFilter = s1Tex.sandLightWindPaint.colorFilter
                        shaderLayerPaint.alpha = 105
                        c.drawRoundRect(rect, 5f, 5f, shaderLayerPaint)
                    }
                }
                else -> {
                    // Delegate remaining prop types to baseline helper using a 1-element slice via index check or shared helper
                    singlePropList[0] = p
                    BattlefieldArchitectureNative.drawEnvProps(
                        c, singlePropList, tex, accentArgb, engine.worldTime, preset, viewL, viewT, viewR, viewB
                    )
                }
            }
        }
    }

    // Reusable 1-item scratch list for non-overridden EnvProp kinds (zero per-frame heap allocation)
    private val singlePropList = ArrayList<EnvProp>(1).apply {
        add(EnvProp(0f, 0f, 0f, 0f, EnvPropKind.CAUTION_STRIP))
    }

    fun drawContextualRoofsLayer(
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
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context)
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
            // Keep corner awnings compact so central compound doorways remain completely open
            val cw = min(fz.w * 0.28f, 188f)
            val ch = min(fz.h * 0.22f, 108f)

            val saveCount = c.saveLayerAlpha(fz.x - 18f, fz.y - 18f, fz.x + fz.w + 28f, fz.y + fz.h + 28f, alphaInt)
            try {
                if (preset.showShadows) {
                    fillPaint.color = 0x52120D08
                    c.drawRect(fz.x + 10f, fz.y + 12f, fz.x + fz.w + 10f, fz.y + ch + 12f, fillPaint)
                    c.drawRect(fz.x + 10f, fz.y + fz.h - ch + 12f, fz.x + cw + 10f, fz.y + fz.h + 12f, fillPaint)
                    c.drawRect(fz.x + fz.w - cw + 10f, fz.y + fz.h - ch + 12f, fz.x + fz.w + 10f, fz.y + fz.h + 12f, fillPaint)
                }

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

        // Desert dust accumulation & warm sandstone glaze
        fillPaint.color = 0x32A68152
        c.drawRect(x, y, x + w, y + h, fillPaint)

        // Beveled desert parapet frame
        strokePaint.color = 0xFF3E3427.toInt()
        strokePaint.strokeWidth = 6f
        c.drawRect(x + 2f, y + 2f, x + w - 2f, y + h - 2f, strokePaint)
        strokePaint.color = 0x62FDE6C4
        strokePaint.strokeWidth = 2f
        c.drawLine(x + 2f, y + 2f, x + w - 2f, y + 2f, strokePaint)
        c.drawLine(x + 2f, y + 2f, x + 2f, y + h - 2f, strokePaint)

        // Sand-drift strip along windward parapet
        shaderLayerPaint.shader = s1Tex.sandLightWindPaint.shader
        shaderLayerPaint.colorFilter = s1Tex.sandLightWindPaint.colorFilter
        shaderLayerPaint.alpha = 96
        c.drawRect(x + 6f, y + 4f, x + w - 6f, y + 14f, shaderLayerPaint)

        // Rooftop AC louvers, fan turbine & desert tactical tarp panel
        if (w >= 90f && h >= 44f) {
            val vx = x + 18f
            val vy = y + h * 0.26f
            val vw = min(56f, w * 0.20f)
            val vh = maxOf(18f, h * 0.46f)
            fillPaint.color = 0xFF211C17.toInt()
            c.drawRect(vx, vy, vx + vw, vy + vh, fillPaint)
            strokePaint.color = 0xFF7B6952.toInt()
            strokePaint.strokeWidth = 1.8f
            c.drawRect(vx, vy, vx + vw, vy + vh, strokePaint)
            var ly = vy + 6f
            while (ly < vy + vh - 4f) {
                c.drawLine(vx + 5f, ly, vx + vw - 5f, ly, strokePaint)
                ly += 6f
            }

            if (hasSolar && w >= 240f) {
                // Desert khaki canvas awning + ribbed solar cell array
                val spx = x + w * 0.34f
                val spy = y + h * 0.24f
                fillPaint.color = 0xFF7D663E.toInt()
                c.drawRect(spx, spy, spx + 86f, spy + h * 0.52f, fillPaint)
                strokePaint.color = 0xFF3A2E1E.toInt()
                strokePaint.strokeWidth = 2f
                c.drawRect(spx, spy, spx + 86f, spy + h * 0.52f, strokePaint)
                // Canvas grommets
                fillPaint.color = 0xFFD9B87A.toInt()
                c.drawCircle(spx + 5f, spy + 5f, 2f, fillPaint)
                c.drawCircle(spx + 81f, spy + 5f, 2f, fillPaint)
                c.drawCircle(spx + 5f, spy + h * 0.52f - 5f, 2f, fillPaint)
                c.drawCircle(spx + 81f, spy + h * 0.52f - 5f, 2f, fillPaint)

                val sx2 = spx + 104f
                if (sx2 + 78f < x + w - 70f) {
                    fillPaint.color = 0xFF17273E.toInt()
                    c.drawRect(sx2, spy, sx2 + 76f, spy + h * 0.48f, fillPaint)
                    strokePaint.color = 0xFF5A7DA4.toInt()
                    strokePaint.strokeWidth = 1.6f
                    c.drawRect(sx2, spy, sx2 + 76f, spy + h * 0.48f, strokePaint)
                    c.drawLine(sx2 + 38f, spy, sx2 + 38f, spy + h * 0.48f, strokePaint)
                }
            }

            if (w >= 148f) {
                val fanR = min(14f, h * 0.29f)
                val fcx = x + w - 38f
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

    private fun isStrictlyInsideFloorZoneOrPad(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        zones: List<FloorZone>,
        pads: List<ConcretePad>
    ): Boolean {
        for (i in zones.indices) {
            val z = zones[i]
            val touchesCompoundBand = x + w >= z.x - 16f && x <= z.x + z.w + 16f &&
                y + h >= z.y - 16f && y <= z.y + z.h + 16f
            if (touchesCompoundBand) {
                val strictlyInterior = x >= z.x + 42f && x + w <= z.x + z.w - 42f &&
                    y >= z.y + 42f && y + h <= z.y + z.h - 42f
                return strictlyInterior
            }
        }
        for (i in pads.indices) {
            val p = pads[i]
            if (x >= p.x + 12f && x + w <= p.x + p.w - 12f &&
                y >= p.y + 12f && y + h <= p.y + p.h - 12f
            ) {
                return true
            }
        }
        return false
    }

    private fun isNearPerimeterWallOrLane(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        engine: GameEngine
    ): Boolean {
        val zones = engine.mapFloorZones
        for (i in zones.indices) {
            val z = zones[i]
            if (x + w >= z.x - 16f && x <= z.x + z.w + 16f &&
                y + h >= z.y - 16f && y <= z.y + z.h + 16f
            ) {
                return true
            }
        }
        val lanes = engine.mapLanes
        for (i in lanes.indices) {
            val l = lanes[i]
            if (x + w >= l.x - 10f && x <= l.x + l.w + 10f &&
                y + h >= l.y - 10f && y <= l.y + l.h + 10f
            ) {
                return true
            }
        }
        return false
    }

    private fun obstacleSeed(o: Obstacle): Int =
        (o.x.toInt() * 73856093) xor (o.y.toInt() * 19349663) xor (o.w.toInt() * 83492791) xor o.id

    private fun presetRank(preset: GraphicsPreset): Int = when (preset) {
        GraphicsPreset.LOW -> 0
        GraphicsPreset.MEDIUM -> 1
        GraphicsPreset.HIGH -> 2
        GraphicsPreset.ULTRA -> 3
    }
}
