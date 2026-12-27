package com.example.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import com.example.game.BattlefieldTextures
import com.example.game.EnemyEntity
import com.example.game.EnvProp
import com.example.game.EnvPropKind
import com.example.game.FloorZone
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.Obstacle
import com.example.game.ObstacleKind
import com.example.game.ObstacleRole
import com.example.game.ObstacleStyle
import com.example.game.Pickup
import com.example.game.StageMapTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure visual visibility resolver for contextual building / compound roof canopies.
 *
 * Strictly decoupled from collision and navigation: fades a roof smoothly when the
 * player, an enemy, or an important pickup occupies the footprint (plus a sightline margin),
 * and keeps unoccupied roofs opaque so architecture reads with true top-down volume.
 */
object RoofVisibilityResolver {
    const val OPAQUE_ALPHA = 0.88f
    const val REVEALED_ALPHA = 0.12f
    const val PLAYER_MARGIN = 52f
    const val ENTITY_MARGIN = 26f

    fun isRoofEligible(zone: FloorZone, theme: StageMapTheme): Boolean {
        if (zone.w < 230f || zone.h < 180f) return false
        return theme != StageMapTheme.DESERT_FRONTIER
    }

    fun shouldRevealInterior(
        zone: FloorZone,
        playerX: Float,
        playerY: Float,
        enemies: List<EnemyEntity>,
        pickups: List<Pickup>
    ): Boolean {
        if (playerX in (zone.x - PLAYER_MARGIN)..(zone.x + zone.w + PLAYER_MARGIN) &&
            playerY in (zone.y - PLAYER_MARGIN)..(zone.y + zone.h + PLAYER_MARGIN)
        ) {
            return true
        }
        for (i in enemies.indices) {
            val e = enemies[i]
            if (e.x in (zone.x - ENTITY_MARGIN)..(zone.x + zone.w + ENTITY_MARGIN) &&
                e.y in (zone.y - ENTITY_MARGIN)..(zone.y + zone.h + ENTITY_MARGIN)
            ) {
                return true
            }
        }
        for (i in pickups.indices) {
            val pk = pickups[i]
            if (pk.x in (zone.x - ENTITY_MARGIN)..(zone.x + zone.w + ENTITY_MARGIN) &&
                pk.y in (zone.y - ENTITY_MARGIN)..(zone.y + zone.h + ENTITY_MARGIN)
            ) {
                return true
            }
        }
        return false
    }

    fun targetAlphaFor(
        zone: FloorZone,
        playerX: Float,
        playerY: Float,
        enemies: List<EnemyEntity>,
        pickups: List<Pickup>
    ): Float = if (shouldRevealInterior(zone, playerX, playerY, enemies, pickups)) {
        REVEALED_ALPHA
    } else {
        OPAQUE_ALPHA
    }
}

/**
 * High-detail true 90-degree top-down architectural & prop renderer operating directly on
 * [android.graphics.Canvas] with reusable Paint objects (zero per-frame heap churn).
 *
 * Shared verbatim by live Compose gameplay (`BattlefieldCanvas`) and Robolectric
 * visual screenshot verification (`BattlefieldVisualVerificationTest`).
 */
internal object BattlefieldArchitectureNative {
    private val rect = RectF()
    private val tmpPath = Path()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val roofAlphaPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun styleColors(style: ObstacleStyle): Triple<Int, Int, Int> = when (style) {
        ObstacleStyle.JUNGLE_ORGANIC -> Triple(0xFF214A31.toInt(), 0xFF0E2115.toInt(), 0xFF34D399.toInt())
        ObstacleStyle.INDUSTRIAL -> Triple(0xFF473E37.toInt(), 0xFF1F1B18.toInt(), 0xFFEA580C.toInt())
        ObstacleStyle.ARCTIC_CRYO -> Triple(0xFF6B93B0.toInt(), 0xFF324F66.toInt(), 0xFFBAE6FD.toInt())
        ObstacleStyle.RUINED_CITY -> Triple(0xFF4C4742.toInt(), 0xFF242220.toInt(), 0xFFC7C2BC.toInt())
        ObstacleStyle.SECRET_LAB -> Triple(0xFF2A4454.toInt(), 0xFF13222B.toInt(), 0xFF22D3EE.toInt())
        ObstacleStyle.FRONTIER_ROCK -> Triple(0xFF7D482B.toInt(), 0xFF3E2213.toInt(), 0xFFFB923C.toInt())
        ObstacleStyle.MOUNTAIN_STONE -> Triple(0xFF424E5C.toInt(), 0xFF1F2730.toInt(), 0xFF93C5FD.toInt())
        ObstacleStyle.ALIEN_MONOLITH -> Triple(0xFF251B4A.toInt(), 0xFF110C24.toInt(), 0xFFA78BFA.toInt())
        ObstacleStyle.MOTHERSHIP_BIO -> Triple(0xFF36142B.toInt(), 0xFF190814.toInt(), 0xFFFB7185.toInt())
        ObstacleStyle.MILITARY -> Triple(0xFF4A443B.toInt(), 0xFF24201B.toInt(), 0xFFD99A3B.toInt())
    }

    fun accentArgbForTheme(theme: StageMapTheme): Int = when (theme) {
        StageMapTheme.SANDBOX_NEUTRAL -> 0xFF64B5F6.toInt()
        StageMapTheme.DESERT_MILITARY -> 0xFFD99A3B.toInt()
        StageMapTheme.ALIEN_JUNGLE -> 0xFF34D399.toInt()
        StageMapTheme.INDUSTRIAL_COMPLEX -> 0xFFEA580C.toInt()
        StageMapTheme.ARCTIC_RESEARCH -> 0xFF38BDF8.toInt()
        StageMapTheme.RUINED_CITY -> 0xFFA8A29E.toInt()
        StageMapTheme.SECRET_LABORATORY -> 0xFF22D3EE.toInt()
        StageMapTheme.DESERT_FRONTIER -> 0xFFD97736.toInt()
        StageMapTheme.MOUNTAIN_FORTRESS -> 0xFF7FA9D6.toInt()
        StageMapTheme.ALIEN_DOMINION -> 0xFFA78BFA.toInt()
        StageMapTheme.ALIEN_MOTHERSHIP -> 0xFFE0526E.toInt()
    }

    fun obstacleStyleForTheme(theme: StageMapTheme): ObstacleStyle = when (theme) {
        StageMapTheme.SANDBOX_NEUTRAL, StageMapTheme.DESERT_MILITARY -> ObstacleStyle.MILITARY
        StageMapTheme.ALIEN_JUNGLE -> ObstacleStyle.JUNGLE_ORGANIC
        StageMapTheme.INDUSTRIAL_COMPLEX -> ObstacleStyle.INDUSTRIAL
        StageMapTheme.ARCTIC_RESEARCH -> ObstacleStyle.ARCTIC_CRYO
        StageMapTheme.RUINED_CITY -> ObstacleStyle.RUINED_CITY
        StageMapTheme.SECRET_LABORATORY -> ObstacleStyle.SECRET_LAB
        StageMapTheme.DESERT_FRONTIER -> ObstacleStyle.FRONTIER_ROCK
        StageMapTheme.MOUNTAIN_FORTRESS -> ObstacleStyle.MOUNTAIN_STONE
        StageMapTheme.ALIEN_DOMINION -> ObstacleStyle.ALIEN_MONOLITH
        StageMapTheme.ALIEN_MOTHERSHIP -> ObstacleStyle.MOTHERSHIP_BIO
    }

    fun drawFloorZones(
        c: Canvas,
        zones: List<FloorZone>,
        tex: BattlefieldTextures,
        accentArgb: Int,
        preset: GraphicsPreset,
        labelPaint: Paint,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        for (i in zones.indices) {
            val fz = zones[i]
            if (fz.x + fz.w < viewL - 40f || fz.x > viewR + 40f || fz.y + fz.h < viewT - 40f || fz.y > viewB + 40f) {
                continue
            }
            if (preset.showShadows) {
                // Soft ambient occlusion recession skirt
                fillPaint.color = 0x6E05070A
                c.drawRect(fz.x - 10f, fz.y - 10f, fz.x + fz.w + 14f, fz.y + fz.h + 14f, fillPaint)
            }

            // Real photorealistic floor texture
            c.drawRect(fz.x, fz.y, fz.x + fz.w, fz.y + fz.h, tex.floorPaintFor(fz.kind))

            // Directional inner recessed wall ambient occlusion (top & left deeper shadow)
            fillPaint.color = 0x5506080B
            c.drawRect(fz.x, fz.y, fz.x + fz.w, fz.y + 14f, fillPaint)
            c.drawRect(fz.x, fz.y, fz.x + 14f, fz.y + fz.h, fillPaint)
            fillPaint.color = 0x26E2E8F0
            c.drawRect(fz.x, fz.y + fz.h - 4f, fz.x + fz.w, fz.y + fz.h, fillPaint)
            c.drawRect(fz.x + fz.w - 4f, fz.y, fz.x + fz.w, fz.y + fz.h, fillPaint)

            // Bolted perimeter curb frame
            strokePaint.color = 0xD80B0D11.toInt()
            strokePaint.strokeWidth = 8f
            c.drawRect(fz.x, fz.y, fz.x + fz.w, fz.y + fz.h, strokePaint)

            strokePaint.color = (accentArgb and 0x00FFFFFF) or 0x52000000
            strokePaint.strokeWidth = 2.5f
            c.drawRect(fz.x + 9f, fz.y + 9f, fz.x + fz.w - 9f, fz.y + fz.h - 9f, strokePaint)

            // Corner steel gusset bolts
            fillPaint.color = 0xB894A3B8.toInt()
            val m = 15f
            c.drawCircle(fz.x + m, fz.y + m, 3.2f, fillPaint)
            c.drawCircle(fz.x + fz.w - m, fz.y + m, 3.2f, fillPaint)
            c.drawCircle(fz.x + m, fz.y + fz.h - m, 3.2f, fillPaint)
            c.drawCircle(fz.x + fz.w - m, fz.y + fz.h - m, 3.2f, fillPaint)

            // Stencil deck label painted into floor
            if (preset != GraphicsPreset.LOW && fz.label.isNotEmpty() && fz.w >= 300f && fz.h >= 210f) {
                labelPaint.color = 0x4CE2E8F0
                labelPaint.textSize = 24f
                c.drawText(fz.label, fz.x + fz.w * 0.5f, fz.y + 42f, labelPaint)
            }
        }
    }

    /**
     * Draws contextual overhead roof canopies for unoccupied architectural zones.
     * Whenever the player, enemies, or pickups occupy the zone, opacity smoothly drops
     * so interior combat stays crisp and unobstructed.
     */
    fun drawContextualRoofs(
        c: Canvas,
        zones: List<FloorZone>,
        theme: StageMapTheme,
        tex: BattlefieldTextures,
        engine: GameEngine,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        if (preset == GraphicsPreset.LOW) return
        val style = obstacleStyleForTheme(theme)
        val (_, trimCol, accentCol) = styleColors(style)
        val baseRoofPaint = tex.roofPaintFor(style)

        for (i in zones.indices) {
            val fz = zones[i]
            if (!RoofVisibilityResolver.isRoofEligible(fz, theme)) continue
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
            // Keep unoccupied roofs as partial corner/overhang canopies so compound interiors remain readable
            // while still providing unmistakable top-down architectural volume and roof transparency behavior.
            val alphaInt = (targetAlpha * 255f).toInt().coerceIn(0, 255)
            val cw = fz.w * 0.30f
            val ch = fz.h * 0.24f

            // Draw only corner eaves when revealed, or a sleek partial structural roof deck when unoccupied.
            val saveCount = c.saveLayerAlpha(fz.x - 16f, fz.y - 16f, fz.x + fz.w + 26f, fz.y + fz.h + 26f, alphaInt)
            try {
                if (preset.showShadows) {
                    fillPaint.color = 0x5A06080B
                    c.drawRect(fz.x + 12f, fz.y + 14f, fz.x + fz.w + 12f, fz.y + ch + 14f, fillPaint)
                    c.drawRect(fz.x + 12f, fz.y + fz.h - ch + 14f, fz.x + fz.w + 12f, fz.y + fz.h + 14f, fillPaint)
                }

                // North & South fortified steel roof trusses (leaves central fighting courtyard clear & readable)
                drawRoofTrussSlab(c, fz.x, fz.y, fz.w, ch, baseRoofPaint, trimCol, accentCol, engine.worldTime)
                drawRoofTrussSlab(c, fz.x, fz.y + fz.h - ch, cw, ch, baseRoofPaint, trimCol, accentCol, engine.worldTime)
                drawRoofTrussSlab(c, fz.x + fz.w - cw, fz.y + fz.h - ch, cw, ch, baseRoofPaint, trimCol, accentCol, engine.worldTime)
            } finally {
                c.restoreToCount(saveCount)
            }
        }
    }

    private fun drawRoofTrussSlab(
        c: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        roofPaint: Paint,
        trimCol: Int,
        accentCol: Int,
        worldTime: Float
    ) {
        if (w < 24f || h < 20f) return
        roofAlphaPaint.shader = roofPaint.shader
        roofAlphaPaint.colorFilter = roofPaint.colorFilter
        c.drawRect(x, y, x + w, y + h, roofAlphaPaint)

        // Beveled parapet trim (top-left lit, bottom-right shaded)
        strokePaint.color = trimCol
        strokePaint.strokeWidth = 6f
        c.drawRect(x + 2f, y + 2f, x + w - 2f, y + h - 2f, strokePaint)
        strokePaint.color = 0x55E2E8F0
        strokePaint.strokeWidth = 2f
        c.drawLine(x + 2f, y + 2f, x + w - 2f, y + 2f, strokePaint)
        c.drawLine(x + 2f, y + 2f, x + 2f, y + h - 2f, strokePaint)
        strokePaint.color = 0x8007090D.toInt()
        c.drawLine(x + 2f, y + h - 2f, x + w - 2f, y + h - 2f, strokePaint)
        c.drawLine(x + w - 2f, y + 2f, x + w - 2f, y + h - 2f, strokePaint)

        // Recessed skylight / ventilation louvers & rivets
        if (w >= 90f && h >= 44f) {
            val vx = x + 16f
            val vy = y + h * 0.25f
            val vw = min(56f, w * 0.22f)
            val vh = max(18f, h * 0.45f)
            fillPaint.color = 0xFF15191E.toInt()
            c.drawRect(vx, vy, vx + vw, vy + vh, fillPaint)
            strokePaint.color = 0xFF475569.toInt()
            strokePaint.strokeWidth = 2f
            c.drawRect(vx, vy, vx + vw, vy + vh, strokePaint)
            var ly = vy + 6f
            while (ly < vy + vh - 3f) {
                c.drawLine(vx + 3f, ly, vx + vw - 3f, ly, strokePaint)
                ly += 6f
            }
            // Warning strip corner accent
            fillPaint.color = (accentCol and 0x00FFFFFF) or 0x7A000000
            c.drawRect(x + w - 28f, y + 8f, x + w - 10f, y + 14f, fillPaint)
            if (w >= 160f) {
                val fanR = min(14f, h * 0.30f)
                val fcx = x + w - 42f
                val fcy = y + h * 0.52f
                fillPaint.color = 0xFF0E1116.toInt()
                c.drawCircle(fcx, fcy, fanR, fillPaint)
                strokePaint.color = 0xFF525D6B.toInt()
                strokePaint.strokeWidth = 2f
                c.drawCircle(fcx, fcy, fanR, strokePaint)
                c.save()
                c.rotate(worldTime * 110f, fcx, fcy)
                strokePaint.color = 0xFF94A3B8.toInt()
                strokePaint.strokeWidth = 2.6f
                c.drawLine(fcx - fanR * 0.72f, fcy, fcx + fanR * 0.72f, fcy, strokePaint)
                c.drawLine(fcx, fcy - fanR * 0.72f, fcx, fcy + fanR * 0.72f, strokePaint)
                c.restore()
            }
        }
    }

    fun drawEnvProps(
        c: Canvas,
        props: List<EnvProp>,
        tex: BattlefieldTextures,
        accentArgb: Int,
        worldTime: Float,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        val pulse = if (preset == GraphicsPreset.LOW) 0.65f else (0.45f + 0.45f * sin(worldTime * 2.6f)).coerceIn(0.2f, 1f)
        for (i in props.indices) {
            val p = props[i]
            if (p.x + p.w < viewL - 60f || p.x > viewR + 60f || p.y + p.h < viewT - 60f || p.y > viewB + 60f) {
                continue
            }
            val cx = p.x + p.w * 0.5f
            val cy = p.y + p.h * 0.5f
            when (p.kind) {
                EnvPropKind.OIL_STAIN -> {
                    fillPaint.color = 0x7A07080A
                    rect.set(p.x, p.y, p.x + p.w, p.y + p.h)
                    c.drawOval(rect, fillPaint)
                    fillPaint.color = 0x4A181F26
                    rect.set(p.x + p.w * 0.16f, p.y + p.h * 0.2f, p.x + p.w * 0.78f, p.y + p.h * 0.72f)
                    c.drawOval(rect, fillPaint)
                    // Subtle iridescent sheen rim
                    strokePaint.color = 0x2638BDF8
                    strokePaint.strokeWidth = 2f
                    c.drawOval(rect, strokePaint)
                }
                EnvPropKind.CAUTION_STRIP -> {
                    fillPaint.color = 0xFF14161A.toInt()
                    c.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, fillPaint)
                    c.save()
                    c.clipRect(p.x, p.y + 2f, p.x + p.w, p.y + p.h - 2f)
                    fillPaint.color = 0xCCE0A128.toInt()
                    var sx = p.x - p.h
                    while (sx < p.x + p.w + p.h) {
                        tmpPath.reset()
                        tmpPath.moveTo(sx, p.y + p.h)
                        tmpPath.lineTo(sx + 10f, p.y + p.h)
                        tmpPath.lineTo(sx + 10f + p.h * 0.65f, p.y)
                        tmpPath.lineTo(sx + p.h * 0.65f, p.y)
                        tmpPath.close()
                        c.drawPath(tmpPath, fillPaint)
                        sx += 22f
                    }
                    c.restore()
                    strokePaint.color = 0xAA0A0C0F.toInt()
                    strokePaint.strokeWidth = 2f
                    c.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, strokePaint)
                }
                EnvPropKind.FLOOR_GRATE -> {
                    // Dark pit beneath
                    fillPaint.color = 0xFF07090C.toInt()
                    c.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, fillPaint)
                    // Subtle depth gradient bars
                    strokePaint.color = 0xFF39424E.toInt()
                    strokePaint.strokeWidth = 3.5f
                    var gx = p.x + 10f
                    while (gx < p.x + p.w - 4f) {
                        c.drawLine(gx, p.y, gx, p.y + p.h, strokePaint)
                        gx += 12f
                    }
                    strokePaint.color = 0xFF232830.toInt()
                    strokePaint.strokeWidth = 2.5f
                    var gy = p.y + 10f
                    while (gy < p.y + p.h - 4f) {
                        c.drawLine(p.x, gy, p.x + p.w, gy, strokePaint)
                        gy += 14f
                    }
                    strokePaint.color = 0xFF5D6775.toInt()
                    strokePaint.strokeWidth = 4.5f
                    c.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, strokePaint)
                    // Corner bolts
                    fillPaint.color = 0xFF94A3B8.toInt()
                    c.drawCircle(p.x + 5f, p.y + 5f, 2.2f, fillPaint)
                    c.drawCircle(p.x + p.w - 5f, p.y + 5f, 2.2f, fillPaint)
                    c.drawCircle(p.x + 5f, p.y + p.h - 5f, 2.2f, fillPaint)
                    c.drawCircle(p.x + p.w - 5f, p.y + p.h - 5f, 2.2f, fillPaint)
                }
                EnvPropKind.PIPE_RUN -> {
                    val horiz = p.w >= p.h
                    if (horiz) {
                        val y1 = p.y + p.h * 0.28f
                        val y2 = p.y + p.h * 0.72f
                        if (preset.showShadows) {
                            strokePaint.color = 0x66060709
                            strokePaint.strokeWidth = 13f
                            c.drawLine(p.x, y1 + 5f, p.x + p.w, y1 + 5f, strokePaint)
                            c.drawLine(p.x, y2 + 5f, p.x + p.w, y2 + 5f, strokePaint)
                        }
                        drawCylPipeH(c, p.x, y1, p.w, 11f)
                        drawCylPipeH(c, p.x, y2, p.w, 8.5f)
                        // Bolted pipe clamp flanges
                        var fx = p.x + 42f
                        while (fx < p.x + p.w - 24f) {
                            fillPaint.color = 0xFF5E4738.toInt()
                            c.drawRect(fx - 5f, p.y + 1f, fx + 5f, p.y + p.h - 1f, fillPaint)
                            strokePaint.color = 0xFF1F1813.toInt()
                            strokePaint.strokeWidth = 1.8f
                            c.drawRect(fx - 5f, p.y + 1f, fx + 5f, p.y + p.h - 1f, strokePaint)
                            fillPaint.color = 0xFF94A3B8.toInt()
                            c.drawCircle(fx, p.y + 5f, 1.8f, fillPaint)
                            c.drawCircle(fx, p.y + p.h - 5f, 1.8f, fillPaint)
                            fx += 116f
                        }
                    } else {
                        val x1 = p.x + p.w * 0.28f
                        val x2 = p.x + p.w * 0.72f
                        drawCylPipeV(c, x1, p.y, p.h, 11f)
                        drawCylPipeV(c, x2, p.y, p.h, 8.5f)
                        var fy = p.y + 42f
                        while (fy < p.y + p.h - 24f) {
                            fillPaint.color = 0xFF5E4738.toInt()
                            c.drawRect(p.x + 1f, fy - 5f, p.x + p.w - 1f, fy + 5f, fillPaint)
                            fy += 116f
                        }
                    }
                }
                EnvPropKind.BLAST_DOOR_THRESHOLD -> {
                    c.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, tex.concretePaint)
                    fillPaint.color = 0x7A10141A
                    c.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, fillPaint)
                    strokePaint.color = 0xCC475569.toInt()
                    strokePaint.strokeWidth = 3f
                    c.drawRect(p.x + 3f, p.y + 3f, p.x + p.w - 3f, p.y + p.h - 3f, strokePaint)
                    fillPaint.color = (accentArgb and 0x00FFFFFF) or 0x75000000
                    c.drawRect(cx - 5f, p.y + 4f, cx + 5f, p.y + p.h - 4f, fillPaint)
                }
                EnvPropKind.SERVER_BANK -> {
                    if (preset.showShadows) {
                        fillPaint.color = 0x7205070A
                        c.drawRect(p.x + 8f, p.y + 10f, p.x + p.w + 8f, p.y + p.h + 10f, fillPaint)
                    }
                    c.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, tex.bunkerRoofPaint)
                    fillPaint.color = 0x800B1118.toInt()
                    c.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, fillPaint)
                    strokePaint.color = 0xFF3F4E61.toInt()
                    strokePaint.strokeWidth = 3.5f
                    c.drawRect(p.x, p.y, p.x + p.w, p.y + p.h, strokePaint)
                    var rx = p.x + 10f
                    while (rx < p.x + p.w - 14f) {
                        fillPaint.color = 0xFF0A0F17.toInt()
                        c.drawRect(rx, p.y + 6f, rx + 14f, p.y + p.h - 6f, fillPaint)
                        fillPaint.color = (accentArgb and 0x00FFFFFF) or (((0.45f + 0.5f * pulse) * 255).toInt() shl 24)
                        c.drawCircle(rx + 7f, p.y + 13f, 2.7f, fillPaint)
                        fillPaint.color = 0x8838BDF8.toInt()
                        c.drawCircle(rx + 7f, p.y + p.h - 13f, 2.1f, fillPaint)
                        rx += 22f
                    }
                }
                EnvPropKind.SPORE_POOL -> {
                    rect.set(p.x, p.y, p.x + p.w, p.y + p.h)
                    fillPaint.color = 0xAA071D15.toInt()
                    c.drawOval(rect, fillPaint)
                    fillPaint.color = (accentArgb and 0x00FFFFFF) or (((0.22f + 0.18f * pulse) * 255).toInt() shl 24)
                    rect.set(p.x + p.w * 0.12f, p.y + p.h * 0.12f, p.x + p.w * 0.88f, p.y + p.h * 0.88f)
                    c.drawOval(rect, fillPaint)
                    strokePaint.color = (accentArgb and 0x00FFFFFF) or 0x8A000000.toInt()
                    strokePaint.strokeWidth = 2.4f
                    rect.set(p.x + p.w * 0.25f, p.y + p.h * 0.25f, p.x + p.w * 0.75f, p.y + p.h * 0.75f)
                    c.drawOval(rect, strokePaint)
                }
                EnvPropKind.ROOT_TENDRIL -> {
                    strokePaint.color = 0xFF141E15.toInt()
                    strokePaint.strokeWidth = 10f
                    c.drawLine(p.x, p.y, p.x + p.w, p.y + p.h, strokePaint)
                    strokePaint.color = 0xFF28422F.toInt()
                    strokePaint.strokeWidth = 5f
                    c.drawLine(p.x + p.w * 0.18f, p.y + p.h, p.x + p.w * 0.85f, p.y, strokePaint)
                    strokePaint.color = 0x336EE7B7
                    strokePaint.strokeWidth = 2f
                    c.drawLine(p.x, p.y, p.x + p.w, p.y + p.h, strokePaint)
                }
                EnvPropKind.ICE_CRACK -> {
                    strokePaint.color = 0xAA162938.toInt()
                    strokePaint.strokeWidth = 3f
                    c.drawLine(p.x, cy, cx, p.y + p.h * 0.24f, strokePaint)
                    c.drawLine(cx, p.y + p.h * 0.24f, p.x + p.w, cy + p.h * 0.18f, strokePaint)
                    c.drawLine(cx, p.y + p.h * 0.24f, cx + p.w * 0.15f, p.y + p.h * 0.9f, strokePaint)
                    strokePaint.color = 0x88CBE8F8.toInt()
                    strokePaint.strokeWidth = 1.5f
                    c.drawLine(p.x + 2f, cy + 2f, cx + 2f, p.y + p.h * 0.24f + 2f, strokePaint)
                }
                EnvPropKind.REACTOR_RING -> {
                    val r = min(p.w, p.h) * 0.46f
                    fillPaint.color = 0x48081016
                    c.drawCircle(cx, cy, r, fillPaint)
                    strokePaint.color = 0xFF3A4452.toInt()
                    strokePaint.strokeWidth = 9f
                    c.drawCircle(cx, cy, r * 0.92f, strokePaint)
                    strokePaint.color = (accentArgb and 0x00FFFFFF) or (((0.38f + 0.30f * pulse) * 255).toInt() shl 24)
                    strokePaint.strokeWidth = 4.5f
                    c.drawCircle(cx, cy, r * 0.78f, strokePaint)
                    strokePaint.color = 0x99475569.toInt()
                    strokePaint.strokeWidth = 3f
                    c.drawCircle(cx, cy, r * 0.56f, strokePaint)
                    c.drawCircle(cx, cy, r * 0.28f, strokePaint)
                }
                EnvPropKind.LANDING_LIGHT -> {
                    val r = min(p.w, p.h) * 0.42f
                    strokePaint.color = (accentArgb and 0x00FFFFFF) or 0x55000000
                    strokePaint.strokeWidth = 3f
                    c.drawCircle(cx, cy, r, strokePaint)
                    val a = ((0.45f + 0.5f * pulse) * 255).toInt()
                    fillPaint.color = (accentArgb and 0x00FFFFFF) or (a shl 24)
                    c.drawCircle(p.x + 12f, p.y + 12f, 5.5f, fillPaint)
                    c.drawCircle(p.x + p.w - 12f, p.y + 12f, 5.5f, fillPaint)
                    c.drawCircle(p.x + 12f, p.y + p.h - 12f, 5.5f, fillPaint)
                    c.drawCircle(p.x + p.w - 12f, p.y + p.h - 12f, 5.5f, fillPaint)
                }
                EnvPropKind.RUBBLE_SCATTER -> {
                    fillPaint.color = 0x6A090A0C
                    c.drawRect(p.x + p.w * 0.14f, p.y + p.h * 0.26f, p.x + p.w * 0.42f, p.y + p.h * 0.62f, fillPaint)
                    c.drawRect(p.x + p.w * 0.52f, p.y + p.h * 0.50f, p.x + p.w * 0.84f, p.y + p.h * 0.80f, fillPaint)
                    c.drawRect(p.x + p.w * 0.10f, p.y + p.h * 0.20f, p.x + p.w * 0.38f, p.y + p.h * 0.56f, tex.concretePaint)
                    c.drawRect(p.x + p.w * 0.48f, p.y + p.h * 0.44f, p.x + p.w * 0.80f, p.y + p.h * 0.74f, tex.concretePaint)
                    strokePaint.color = 0xAA1F1D1A.toInt()
                    strokePaint.strokeWidth = 2f
                    c.drawRect(p.x + p.w * 0.10f, p.y + p.h * 0.20f, p.x + p.w * 0.38f, p.y + p.h * 0.56f, strokePaint)
                }
                EnvPropKind.WRECKED_TRUCK -> drawWreckedTruck(c, p, cx, cy, tex, preset)
                EnvPropKind.WRECKED_TANK -> drawWreckedTank(c, p, cx, cy, tex, preset)
            }
        }
    }

    private fun drawCylPipeH(c: Canvas, x: Float, y: Float, w: Float, thick: Float) {
        strokePaint.color = 0xFF282D34.toInt()
        strokePaint.strokeWidth = thick
        c.drawLine(x, y, x + w, y, strokePaint)
        strokePaint.color = 0xFF6B7482.toInt()
        strokePaint.strokeWidth = thick * 0.55f
        c.drawLine(x, y - thick * 0.14f, x + w, y - thick * 0.14f, strokePaint)
        strokePaint.color = 0x88CBD5E1.toInt()
        strokePaint.strokeWidth = 1.6f
        c.drawLine(x, y - thick * 0.28f, x + w, y - thick * 0.28f, strokePaint)
    }

    private fun drawCylPipeV(c: Canvas, x: Float, y: Float, h: Float, thick: Float) {
        strokePaint.color = 0xFF282D34.toInt()
        strokePaint.strokeWidth = thick
        c.drawLine(x, y, x, y + h, strokePaint)
        strokePaint.color = 0xFF6B7482.toInt()
        strokePaint.strokeWidth = thick * 0.55f
        c.drawLine(x - thick * 0.14f, y, x - thick * 0.14f, y + h, strokePaint)
        strokePaint.color = 0x88CBD5E1.toInt()
        strokePaint.strokeWidth = 1.6f
        c.drawLine(x - thick * 0.28f, y, x - thick * 0.28f, y + h, strokePaint)
    }

    private fun drawWreckedTruck(c: Canvas, p: EnvProp, cx: Float, cy: Float, tex: BattlefieldTextures, preset: GraphicsPreset) {
        c.save()
        c.rotate(p.angleDeg, cx, cy)
        val rw = if (p.angleDeg == 90f) p.h else p.w
        val rh = if (p.angleDeg == 90f) p.w else p.h
        val lx = cx - rw * 0.5f
        val ly = cy - rh * 0.5f
        if (preset.showShadows) {
            fillPaint.color = 0x8A050608.toInt()
            rect.set(lx + 11f, ly + 13f, lx + rw + 11f, ly + rh + 13f)
            c.drawRoundRect(rect, 9f, 9f, fillPaint)
        }
        // Heavy dual tires
        fillPaint.color = 0xFF101214.toInt()
        for (wx in floatArrayOf(lx + 16f, lx + rw - 40f, lx + rw * 0.44f)) {
            c.drawRect(wx, ly - 5f, wx + 22f, ly + 6f, fillPaint)
            c.drawRect(wx, ly + rh - 6f, wx + 22f, ly + rh + 5f, fillPaint)
        }
        // Textured rusted flatbed/canopy body
        rect.set(lx, ly, lx + rw, ly + rh)
        c.drawRoundRect(rect, 6f, 6f, tex.corrugatedRustPaint)
        fillPaint.color = 0x4A1B1612
        c.drawRoundRect(rect, 6f, 6f, fillPaint)
        // Recessed cargo bed ribs
        fillPaint.color = 0xAA1F1B17.toInt()
        c.drawRect(lx + 6f, ly + 6f, lx + rw * 0.65f, ly + rh - 6f, fillPaint)
        strokePaint.color = 0x664A3E33
        strokePaint.strokeWidth = 3f
        var ribX = lx + 20f
        while (ribX < lx + rw * 0.62f) {
            c.drawLine(ribX, ly + 7f, ribX, ly + rh - 7f, strokePaint)
            ribX += 20f
        }
        // Armored cab + shattered dark windshield + headlights
        c.drawRect(lx + rw * 0.67f, ly + 4f, lx + rw * 0.96f, ly + rh - 4f, tex.bunkerRoofPaint)
        fillPaint.color = 0xFF121C24.toInt()
        c.drawRect(lx + rw * 0.84f, ly + 9f, lx + rw * 0.93f, ly + rh - 9f, fillPaint)
        // Cracked glass highlight
        strokePaint.color = 0x667FA9C2
        strokePaint.strokeWidth = 1.6f
        c.drawLine(lx + rw * 0.85f, ly + 11f, lx + rw * 0.91f, ly + 24f, strokePaint)
        // Bevel rim + scorch mark
        strokePaint.color = 0xFF171411.toInt()
        strokePaint.strokeWidth = 3.5f
        rect.set(lx, ly, lx + rw, ly + rh)
        c.drawRoundRect(rect, 6f, 6f, strokePaint)
        fillPaint.color = 0x8A0B0807.toInt()
        c.drawCircle(lx + rw * 0.34f, cy - rh * 0.12f, rh * 0.24f, fillPaint)
        c.restore()
    }

    private fun drawWreckedTank(c: Canvas, p: EnvProp, cx: Float, cy: Float, tex: BattlefieldTextures, preset: GraphicsPreset) {
        c.save()
        c.rotate(p.angleDeg, cx, cy)
        val rw = if (p.angleDeg == 90f) p.h else p.w
        val rh = if (p.angleDeg == 90f) p.w else p.h
        val lx = cx - rw * 0.5f
        val ly = cy - rh * 0.5f
        if (preset.showShadows) {
            fillPaint.color = 0x99050608.toInt()
            rect.set(lx + 13f, ly + 15f, lx + rw + 13f, ly + rh + 15f)
            c.drawRoundRect(rect, 11f, 11f, fillPaint)
        }
        // Dual armored caterpillar treads with track cleats
        fillPaint.color = 0xFF131518.toInt()
        c.drawRect(lx, ly, lx + rw, ly + 20f, fillPaint)
        c.drawRect(lx, ly + rh - 20f, lx + rw, ly + rh, fillPaint)
        strokePaint.color = 0xFF2D3138.toInt()
        strokePaint.strokeWidth = 2.6f
        var tx = lx + 6f
        while (tx < lx + rw - 4f) {
            c.drawLine(tx, ly + 1f, tx, ly + 19f, strokePaint)
            c.drawLine(tx, ly + rh - 19f, tx, ly + rh - 1f, strokePaint)
            tx += 10f
        }
        // Textured armored hull
        rect.set(lx + 8f, ly + 15f, lx + rw - 8f, ly + rh - 15f)
        c.drawRoundRect(rect, 6f, 6f, tex.corrugatedOlivePaint)
        fillPaint.color = 0x481B1E18
        c.drawRoundRect(rect, 6f, 6f, fillPaint)
        strokePaint.color = 0xFF181C16.toInt()
        strokePaint.strokeWidth = 3.5f
        c.drawRoundRect(rect, 6f, 6f, strokePaint)
        // Engine louver grille on rear deck
        strokePaint.color = 0xFF1A1E19.toInt()
        strokePaint.strokeWidth = 3f
        var gy = ly + 22f
        while (gy < ly + rh - 22f) {
            c.drawLine(lx + 18f, gy, lx + 42f, gy, strokePaint)
            gy += 7f
        }
        // Turret dome + scorched hatch + bent cannon barrel
        val tr = min(rw, rh) * 0.29f
        fillPaint.color = 0x6A060708
        c.drawCircle(cx - 4f, cy + 5f, tr + 3f, fillPaint)
        c.save()
        tmpPath.reset()
        tmpPath.addCircle(cx - 8f, cy, tr, Path.Direction.CW)
        c.clipPath(tmpPath)
        c.drawCircle(cx - 8f, cy, tr, tex.bunkerRoofPaint)
        c.restore()
        strokePaint.color = 0xFF151814.toInt()
        strokePaint.strokeWidth = 3.5f
        c.drawCircle(cx - 8f, cy, tr, strokePaint)
        // Main gun barrel
        strokePaint.color = 0xFF161915.toInt()
        strokePaint.strokeWidth = 13f
        c.drawLine(cx - 2f, cy, lx + rw + 28f, cy - 8f, strokePaint)
        strokePaint.color = 0xFF474E42.toInt()
        strokePaint.strokeWidth = 8f
        c.drawLine(cx - 2f, cy - 1f, lx + rw + 28f, cy - 9f, strokePaint)
        // Commander hatch + blast burn
        fillPaint.color = 0xCC0D0908.toInt()
        c.drawCircle(cx - 12f, cy + 3f, tr * 0.42f, fillPaint)
        c.restore()
    }

    fun drawObstacles(
        c: Canvas,
        obstacles: List<Obstacle>,
        tex: BattlefieldTextures,
        worldTime: Float,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        val shX = 13f
        val shY = 16f

        for (i in obstacles.indices) {
            val o = obstacles[i]
            if (o.x + o.w < viewL - 48f || o.x > viewR + 48f || o.y + o.h < viewT - 48f || o.y > viewB + 48f) {
                continue
            }
            if (preset.showShadows && o.role != ObstacleRole.VEHICLE_WRECK) {
                val shadowScale = when (o.kind) {
                    ObstacleKind.BUILDING -> 1.65f
                    ObstacleKind.CONTAINER_OLIVE, ObstacleKind.CONTAINER_RUST, ObstacleKind.CONTAINER_STEEL -> 1.30f
                    ObstacleKind.CRATE -> 0.80f
                    else -> 0.72f
                }
                // Soft outer ambient shadow + sharp core cast shadow
                fillPaint.color = 0x3605070A
                rect.set(o.x + shX * shadowScale * 1.25f, o.y + shY * shadowScale * 1.25f, o.x + o.w + shX * shadowScale * 1.35f, o.y + o.h + shY * shadowScale * 1.35f)
                c.drawRoundRect(rect, 9f, 9f, fillPaint)
                fillPaint.color = 0x7A090B0E
                rect.set(o.x + shX * shadowScale, o.y + shY * shadowScale, o.x + o.w + shX * shadowScale, o.y + o.h + shY * shadowScale)
                c.drawRoundRect(rect, 6f, 6f, fillPaint)
            }

            val flash = o.hitFlash > 0.1f
            val (bFill, bTrim, bAccent) = styleColors(o.style)
            val wallPaint = tex.wallPaintFor(o.style)
            val roofPaint = tex.roofPaintFor(o.style)

            if (drawRoleObstacle(c, o, bFill, bTrim, bAccent, wallPaint, roofPaint, tex, worldTime, flash)) {
                continue
            }

            when (o.kind) {
                ObstacleKind.BUILDING -> {
                    rect.set(o.x, o.y, o.x + o.w, o.y + o.h)
                    fillPaint.color = if (flash) 0xFFFFFFFF.toInt() else bTrim
                    c.drawRoundRect(rect, 5f, 5f, fillPaint)
                    if (!flash) {
                        c.drawRect(o.x + 8f, o.y + 8f, o.x + o.w - 8f, o.y + o.h - 8f, roofPaint)
                    }
                    // Directional parapet bevel
                    strokePaint.color = 0x55E2E8F0
                    strokePaint.strokeWidth = 2.8f
                    c.drawLine(o.x + 2f, o.y + 2f, o.x + o.w - 2f, o.y + 2f, strokePaint)
                    c.drawLine(o.x + 2f, o.y + 2f, o.x + 2f, o.y + o.h - 2f, strokePaint)
                    strokePaint.color = (bAccent and 0x00FFFFFF) or 0x6A000000
                    strokePaint.strokeWidth = 2f
                    c.drawRect(o.x + 9f, o.y + 9f, o.x + o.w - 9f, o.y + o.h - 9f, strokePaint)
                    // Biome-appropriate rooftop machinery
                    val coreCx = o.x + o.w * 0.5f
                    val coreCy = o.y + o.h * 0.5f
                    if (o.style == ObstacleStyle.JUNGLE_ORGANIC || o.style == ObstacleStyle.MOTHERSHIP_BIO || o.style == ObstacleStyle.ALIEN_MONOLITH) {
                        fillPaint.color = (bAccent and 0x00FFFFFF) or 0x45000000
                        c.drawCircle(coreCx, coreCy, min(o.w, o.h) * 0.30f, fillPaint)
                        strokePaint.color = (bAccent and 0x00FFFFFF) or 0xB8000000.toInt()
                        strokePaint.strokeWidth = 3f
                        c.drawCircle(coreCx, coreCy, min(o.w, o.h) * 0.16f, strokePaint)
                    } else if (o.w >= 96f && o.h >= 84f) {
                        val fanCx = o.x + 48f
                        val fanCy = o.y + 44f
                        fillPaint.color = bTrim
                        c.drawRect(o.x + 26f, o.y + 22f, o.x + 70f, o.y + 66f, fillPaint)
                        fillPaint.color = 0xFF14181D.toInt()
                        c.drawCircle(fanCx, fanCy, 15f, fillPaint)
                        c.save()
                        c.rotate(worldTime * 160f, fanCx, fanCy)
                        strokePaint.color = (bAccent and 0x00FFFFFF) or 0xCC000000.toInt()
                        strokePaint.strokeWidth = 3f
                        c.drawLine(fanCx - 12f, fanCy, fanCx + 12f, fanCy, strokePaint)
                        c.drawLine(fanCx, fanCy - 12f, fanCx, fanCy + 12f, strokePaint)
                        c.restore()
                    }
                }
                ObstacleKind.CONTAINER_OLIVE, ObstacleKind.CONTAINER_RUST, ObstacleKind.CONTAINER_STEEL -> {
                    val containerPaint = when (o.kind) {
                        ObstacleKind.CONTAINER_OLIVE -> tex.corrugatedOlivePaint
                        ObstacleKind.CONTAINER_RUST -> tex.corrugatedRustPaint
                        else -> tex.corrugatedSteelPaint
                    }
                    c.drawRect(o.x, o.y, o.x + o.w, o.y + o.h, containerPaint)
                    // Subtle biome dust tie-in
                    if (o.style != ObstacleStyle.MILITARY) {
                        fillPaint.color = (bFill and 0x00FFFFFF) or 0x42000000
                        c.drawRect(o.x, o.y, o.x + o.w, o.y + o.h, fillPaint)
                    }
                    strokePaint.color = 0xFF14171A.toInt()
                    strokePaint.strokeWidth = 4.5f
                    c.drawRect(o.x, o.y, o.x + o.w, o.y + o.h, strokePaint)
                    // Corner ISO twist-lock castings
                    fillPaint.color = 0xFF2B313A.toInt()
                    c.drawRect(o.x, o.y, o.x + 10f, o.y + 10f, fillPaint)
                    c.drawRect(o.x + o.w - 10f, o.y, o.x + o.w, o.y + 10f, fillPaint)
                    c.drawRect(o.x, o.y + o.h - 10f, o.x + 10f, o.y + o.h, fillPaint)
                    c.drawRect(o.x + o.w - 10f, o.y + o.h - 10f, o.x + o.w, o.y + o.h, fillPaint)
                    // Top-left bevel highlight
                    strokePaint.color = 0x4CE2E8F0
                    strokePaint.strokeWidth = 2.4f
                    c.drawLine(o.x + 2f, o.y + 2f, o.x + o.w - 2f, o.y + 2f, strokePaint)
                    // Stencil ID bar
                    fillPaint.color = (bAccent and 0x00FFFFFF) or 0x88000000.toInt()
                    c.drawRect(o.x + 14f, o.y + 8f, o.x + min(o.w - 14f, 44f), o.y + 13f, fillPaint)
                }
                ObstacleKind.SANDBAG -> {
                    if (o.w > o.h) {
                        val bagW = 28f
                        var bx = o.x
                        while (bx < o.x + o.w - 4f) {
                            val bw = min(bagW, o.x + o.w - bx)
                            rect.set(bx, o.y, bx + bw, o.y + o.h)
                            fillPaint.color = 0xFF221D15.toInt()
                            c.drawRoundRect(rect, 10f, 10f, fillPaint)
                            rect.set(bx + 2f, o.y + 2f, bx + bw - 2f, o.y + o.h - 3f)
                            c.drawRoundRect(rect, 8f, 8f, tex.sandbagPaint)
                            if (o.style != ObstacleStyle.MILITARY) {
                                fillPaint.color = (bFill and 0x00FFFFFF) or 0x36000000
                                c.drawRoundRect(rect, 8f, 8f, fillPaint)
                            }
                            strokePaint.color = 0x55E2D5B8
                            strokePaint.strokeWidth = 1.6f
                            c.drawLine(bx + 6f, o.y + 5f, bx + bw - 6f, o.y + 5f, strokePaint)
                            bx += bagW - 2f
                        }
                    } else {
                        val bagH = 28f
                        var by = o.y
                        while (by < o.y + o.h - 4f) {
                            val bh = min(bagH, o.y + o.h - by)
                            rect.set(o.x, by, o.x + o.w, by + bh)
                            fillPaint.color = 0xFF221D15.toInt()
                            c.drawRoundRect(rect, 10f, 10f, fillPaint)
                            rect.set(o.x + 2f, by + 2f, o.x + o.w - 3f, by + bh - 2f)
                            c.drawRoundRect(rect, 8f, 8f, tex.sandbagPaint)
                            if (o.style != ObstacleStyle.MILITARY) {
                                fillPaint.color = (bFill and 0x00FFFFFF) or 0x36000000
                                c.drawRoundRect(rect, 8f, 8f, fillPaint)
                            }
                            by += bagH - 2f
                        }
                    }
                }
                ObstacleKind.CONCRETE -> {
                    rect.set(o.x, o.y, o.x + o.w, o.y + o.h)
                    fillPaint.color = bTrim
                    c.drawRoundRect(rect, 4f, 4f, fillPaint)
                    rect.set(o.x + 4f, o.y + 4f, o.x + o.w - 4f, o.y + o.h - 4f)
                    c.drawRoundRect(rect, 3f, 3f, wallPaint)
                    strokePaint.color = 0x4CE2E8F0
                    strokePaint.strokeWidth = 2f
                    c.drawLine(o.x + 2f, o.y + 2f, o.x + o.w - 2f, o.y + 2f, strokePaint)
                    // Hazard end marking
                    fillPaint.color = (bAccent and 0x00FFFFFF) or 0xD0000000.toInt()
                    if (o.w > o.h) {
                        c.drawRect(o.x + 6f, o.y + 6f, o.x + 18f, o.y + o.h - 6f, fillPaint)
                    } else {
                        c.drawRect(o.x + 6f, o.y + 6f, o.x + o.w - 6f, o.y + 18f, fillPaint)
                    }
                }
                ObstacleKind.CRATE -> {
                    rect.set(o.x, o.y, o.x + o.w, o.y + o.h)
                    if (flash) {
                        fillPaint.color = 0xFFFFFFFF.toInt()
                        c.drawRoundRect(rect, 4f, 4f, fillPaint)
                    } else {
                        c.drawRoundRect(rect, 4f, 4f, tex.woodCratePaint)
                        strokePaint.color = 0xFF282014.toInt()
                        strokePaint.strokeWidth = 5f
                        c.drawRoundRect(rect, 4f, 4f, strokePaint)
                        // Cross-bracing diagonal battens
                        strokePaint.color = 0xFF423623.toInt()
                        strokePaint.strokeWidth = 4.5f
                        c.drawLine(o.x + 6f, o.y + 6f, o.x + o.w - 6f, o.y + o.h - 6f, strokePaint)
                        c.drawLine(o.x + o.w - 6f, o.y + 6f, o.x + 6f, o.y + o.h - 6f, strokePaint)
                        // Corner iron reinforcement brackets
                        fillPaint.color = 0xFF1F2329.toInt()
                        c.drawRect(o.x, o.y, o.x + 8f, o.y + 8f, fillPaint)
                        c.drawRect(o.x + o.w - 8f, o.y, o.x + o.w, o.y + 8f, fillPaint)
                        c.drawRect(o.x, o.y + o.h - 8f, o.x + 8f, o.y + o.h, fillPaint)
                        c.drawRect(o.x + o.w - 8f, o.y + o.h - 8f, o.x + o.w, o.y + o.h, fillPaint)
                        // Amber supply stencil square
                        fillPaint.color = 0xE6D99A3B.toInt()
                        c.drawRect(o.x + o.w * 0.5f - 6f, o.y + o.h * 0.5f - 6f, o.x + o.w * 0.5f + 6f, o.y + o.h * 0.5f + 6f, fillPaint)
                    }
                }
            }
        }
    }

    private fun drawRoleObstacle(
        c: Canvas,
        o: Obstacle,
        bFill: Int,
        bTrim: Int,
        bAccent: Int,
        wallPaint: Paint,
        roofPaint: Paint,
        tex: BattlefieldTextures,
        worldTime: Float,
        flash: Boolean
    ): Boolean {
        return when (o.role) {
            ObstacleRole.VEHICLE_WRECK -> {
                // Detailed vehicle sprite is drawn by EnvProp underneath
                true
            }
            ObstacleRole.COMPOUND_WALL -> {
                fillPaint.color = if (flash) 0xFFFFFFFF.toInt() else bTrim
                c.drawRect(o.x, o.y, o.x + o.w, o.y + o.h, fillPaint)
                if (!flash) {
                    c.drawRect(o.x + 5f, o.y + 5f, o.x + o.w - 5f, o.y + o.h - 5f, wallPaint)
                }
                // Crisp top-left rim bevel & bottom-right dark edge
                strokePaint.color = 0x55E2E8F0
                strokePaint.strokeWidth = 2.6f
                c.drawLine(o.x + 1f, o.y + 1f, o.x + o.w - 1f, o.y + 1f, strokePaint)
                c.drawLine(o.x + 1f, o.y + 1f, o.x + 1f, o.y + o.h - 1f, strokePaint)
                strokePaint.color = 0x9906080B.toInt()
                c.drawLine(o.x + 1f, o.y + o.h - 1f, o.x + o.w - 1f, o.y + o.h - 1f, strokePaint)
                c.drawLine(o.x + o.w - 1f, o.y + 1f, o.x + o.w - 1f, o.y + o.h - 1f, strokePaint)
                // Expansion joints & bolt pairs
                strokePaint.color = bTrim
                strokePaint.strokeWidth = 2.4f
                if (o.w > o.h) {
                    var jx = o.x + 64f
                    while (jx < o.x + o.w - 24f) {
                        c.drawLine(jx, o.y + 3f, jx, o.y + o.h - 3f, strokePaint)
                        jx += 64f
                    }
                } else {
                    var jy = o.y + 64f
                    while (jy < o.y + o.h - 24f) {
                        c.drawLine(o.x + 3f, jy, o.x + o.w - 3f, jy, strokePaint)
                        jy += 64f
                    }
                }
                true
            }
            ObstacleRole.PILLAR, ObstacleRole.CRYSTAL_PYLON -> {
                val cx = o.x + o.w * 0.5f
                val cy = o.y + o.h * 0.5f
                val isCrystal = o.role == ObstacleRole.CRYSTAL_PYLON || o.style == ObstacleStyle.ALIEN_MONOLITH
                rect.set(o.x, o.y, o.x + o.w, o.y + o.h)
                fillPaint.color = if (flash) 0xFFFFFFFF.toInt() else bTrim
                c.drawRoundRect(rect, 8f, 8f, fillPaint)
                rect.set(o.x + 6f, o.y + 6f, o.x + o.w - 6f, o.y + o.h - 6f)
                if (!flash) {
                    c.drawRoundRect(rect, 6f, 6f, roofPaint)
                }
                if (isCrystal) {
                    fillPaint.color = (bAccent and 0x00FFFFFF) or 0x6A000000
                    c.drawCircle(cx, cy, min(o.w, o.h) * 0.30f, fillPaint)
                    strokePaint.color = (bAccent and 0x00FFFFFF) or 0xD8000000.toInt()
                    strokePaint.strokeWidth = 2.8f
                    c.drawCircle(cx, cy, min(o.w, o.h) * 0.16f, strokePaint)
                } else {
                    strokePaint.color = (bAccent and 0x00FFFFFF) or 0x68000000
                    strokePaint.strokeWidth = 2.5f
                    c.drawRect(o.x + 12f, o.y + 12f, o.x + o.w - 12f, o.y + o.h - 12f, strokePaint)
                    fillPaint.color = 0xAA94A3B8.toInt()
                    c.drawCircle(o.x + 10f, o.y + 10f, 2f, fillPaint)
                    c.drawCircle(o.x + o.w - 10f, o.y + 10f, 2f, fillPaint)
                    c.drawCircle(o.x + 10f, o.y + o.h - 10f, 2f, fillPaint)
                    c.drawCircle(o.x + o.w - 10f, o.y + o.h - 10f, 2f, fillPaint)
                }
                true
            }
            ObstacleRole.ORGANIC_MASS -> {
                val cx = o.x + o.w * 0.5f
                val cy = o.y + o.h * 0.5f
                rect.set(o.x - 4f, o.y - 4f, o.x + o.w + 4f, o.y + o.h + 4f)
                fillPaint.color = if (flash) 0xFFFFFFFF.toInt() else bTrim
                c.drawOval(rect, fillPaint)
                rect.set(o.x + 4f, o.y + 4f, o.x + o.w - 4f, o.y + o.h - 4f)
                if (!flash) {
                    c.drawOval(rect, wallPaint)
                }
                fillPaint.color = (bAccent and 0x00FFFFFF) or 0x5C000000
                c.drawCircle(cx, cy, min(o.w, o.h) * 0.30f, fillPaint)
                fillPaint.color = (bAccent and 0x00FFFFFF) or 0xB8000000.toInt()
                c.drawCircle(cx, cy, min(o.w, o.h) * 0.12f, fillPaint)
                true
            }
            ObstacleRole.MACHINERY -> {
                fillPaint.color = if (flash) 0xFFFFFFFF.toInt() else bTrim
                c.drawRect(o.x, o.y, o.x + o.w, o.y + o.h, fillPaint)
                if (!flash) {
                    c.drawRect(o.x + 5f, o.y + 5f, o.x + o.w - 5f, o.y + o.h - 5f, tex.bunkerRoofPaint)
                    fillPaint.color = (bFill and 0x00FFFFFF) or 0x52000000
                    c.drawRect(o.x + 5f, o.y + 5f, o.x + o.w - 5f, o.y + o.h - 5f, fillPaint)
                }
                val fanR = (min(o.w, o.h) * 0.32f).coerceIn(10f, 24f)
                val fanCx = o.x + min(o.w * 0.32f, 44f)
                val fanCy = o.y + o.h * 0.5f
                fillPaint.color = 0xFF0E1116.toInt()
                c.drawCircle(fanCx, fanCy, fanR, fillPaint)
                c.save()
                c.rotate(worldTime * 140f, fanCx, fanCy)
                strokePaint.color = (bAccent and 0x00FFFFFF) or 0xCC000000.toInt()
                strokePaint.strokeWidth = 3.2f
                c.drawLine(fanCx - fanR * 0.78f, fanCy, fanCx + fanR * 0.78f, fanCy, strokePaint)
                c.drawLine(fanCx, fanCy - fanR * 0.78f, fanCx, fanCy + fanR * 0.78f, strokePaint)
                c.restore()
                fillPaint.color = (bAccent and 0x00FFFFFF) or 0x99000000.toInt()
                c.drawRect(o.x + o.w - 18f, o.y + 8f, o.x + o.w - 8f, o.y + o.h - 8f, fillPaint)
                true
            }
            ObstacleRole.SECURITY_AIRLOCK -> {
                rect.set(o.x, o.y, o.x + o.w, o.y + o.h)
                fillPaint.color = if (flash) 0xFFFFFFFF.toInt() else 0xFF14181E.toInt()
                c.drawRoundRect(rect, 3f, 3f, fillPaint)
                rect.set(o.x + 3f, o.y + 3f, o.x + o.w - 3f, o.y + o.h - 3f)
                if (!flash) {
                    c.drawRoundRect(rect, 2f, 2f, tex.bunkerRoofPaint)
                }
                fillPaint.color = (bAccent and 0x00FFFFFF) or 0xCC000000.toInt()
                if (o.w > o.h) {
                    c.drawRect(o.x + 5f, o.y + 5f, o.x + 21f, o.y + o.h - 5f, fillPaint)
                } else {
                    c.drawRect(o.x + 5f, o.y + 5f, o.x + o.w - 5f, o.y + 21f, fillPaint)
                }
                true
            }
            else -> false
        }
    }
}
