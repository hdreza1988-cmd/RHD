package com.example.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.ui.Stage1EnemySpriteCache.SpriteLayer

/**
 * Pre-baked high-resolution (4x supersampled) pure 2D top-down desert-camouflage
 * heavy vehicle sprite cache scoped exclusively to Chapter 1 — Stage 1 tank bosses
 * (`BOSS_L1`, `BOSS_L2`, `BOSS_L3`).
 *
 * Local coordinate convention: vehicle faces +X, left side is -Y, right side is +Y.
 * World hull dimensions match Stage 1 collision bounds cleanly (~92x56 unscaled).
 */
internal object Stage1DesertTankSpriteCache {

    private const val BAKE_SCALE = 4f
    private const val OUTLINE = 0xFF0E1013.toInt()

    class TankModelSprites(
        val hull: SpriteLayer,
        val turret: SpriteLayer,
        val accentColor: Int
    )

    class Bundle(
        val shadowSoft: SpriteLayer,
        val shadowCrisp: SpriteLayer,
        val models: Map<Int, TankModelSprites>
    )

    @Volatile
    private var cached: Bundle? = null

    fun getOrBuild(): Bundle {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val built = buildBundle()
            cached = built
            return built
        }
    }

    fun clearCache() {
        cached = null
    }

    private fun buildBundle(): Bundle {
        val models = HashMap<Int, TankModelSprites>(3)
        models[1] = TankModelSprites(
            hull = bakeTankHull(level = 1),
            turret = bakeTankTurret(level = 1),
            accentColor = 0xFFF59E0B.toInt()
        )
        models[2] = TankModelSprites(
            hull = bakeTankHull(level = 2),
            turret = bakeTankTurret(level = 2),
            accentColor = 0xFFF97316.toInt()
        )
        models[3] = TankModelSprites(
            hull = bakeTankHull(level = 3),
            turret = bakeTankTurret(level = 3),
            accentColor = 0xFFEF4444.toInt()
        )
        return Bundle(
            shadowSoft = bakeRectShadow(halfW = 58f, halfH = 44f, alpha = 0x7A),
            shadowCrisp = bakeRectShadow(halfW = 52f, halfH = 38f, alpha = 0x9C),
            models = models
        )
    }

    private fun bakeLayer(
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        draw: (Canvas) -> Unit
    ): SpriteLayer {
        val pw = (width * BAKE_SCALE).toInt().coerceAtLeast(1)
        val ph = (height * BAKE_SCALE).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(BAKE_SCALE, BAKE_SCALE)
        c.translate(-left, -top)
        draw(c)
        return SpriteLayer(bmp, left, top, width, height)
    }

    private fun newFill() = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun newStroke() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun bakeRectShadow(halfW: Float, halfH: Float, alpha: Int): SpriteLayer {
        val pad = 16f
        return bakeLayer(-halfW - pad, -halfH - pad, (halfW + pad) * 2f, (halfH + pad) * 2f) { c ->
            val f = newFill()
            val steps = 12
            val perStepAlpha = (alpha.toFloat() / steps * 0.72f).toInt().coerceIn(4, 24)
            f.color = (perStepAlpha shl 24) or 0x00130C06
            for (s in steps downTo 1) {
                val expand = s * 1.15f
                c.drawRoundRect(
                    RectF(-halfW - expand, -halfH - expand, halfW + expand, halfH + expand),
                    10f + expand * 0.55f, 10f + expand * 0.55f, f
                )
            }
        }
    }

    private fun paletteForLevel(level: Int): TankPalette = when (level) {
        1 -> TankPalette(
            base = 0xFF8B7857.toInt(),       // desert khaki-sand armor
            camoA = 0xFF5D5642.toInt(),      // weathered olive drab
            camoB = 0xFF6B4C32.toInt(),      // burnt desert umber
            darkPlate = 0xFF3E382D.toInt(),
            highlight = 0xFFB8A37E.toInt(),
            stripe = 0xFFF59E0B.toInt(),
            crate = 0xFF7B6342.toInt()
        )
        2 -> TankPalette(
            base = 0xFF7C5A4C.toInt(),       // dusty terracotta armored plate
            camoA = 0xFF4B4244.toInt(),      // charcoal-slate splinter camo
            camoB = 0xFF9F7A53.toInt(),      // bleached ochre stripe
            darkPlate = 0xFF302628.toInt(),
            highlight = 0xFFA88371.toInt(),
            stripe = 0xFFF97316.toInt(),
            crate = 0xFF5E4A36.toInt()
        )
        else -> TankPalette(
            base = 0xFF3E3840.toInt(),       // weathered dreadnought obsidian-plum
            camoA = 0xFF6E433B.toInt(),      // oxide crimson assault camo
            camoB = 0xFF8E7C64.toInt(),      // desert-bone jagged splinter
            darkPlate = 0xFF1F1C23.toInt(),
            highlight = 0xFF6A606D.toInt(),
            stripe = 0xFFEF4444.toInt(),
            crate = 0xFF4D3E33.toInt()
        )
    }

    private data class TankPalette(
        val base: Int,
        val camoA: Int,
        val camoB: Int,
        val darkPlate: Int,
        val highlight: Int,
        val stripe: Int,
        val crate: Int
    )

    private fun bakeTankHull(level: Int): SpriteLayer = bakeLayer(-54f, -40f, 108f, 80f) { c ->
        val p = paletteForLevel(level)
        val f = newFill()
        val s = newStroke()

        val hullPath = Path().apply {
            moveTo(-46f, -26f)
            lineTo(36f, -26f)
            lineTo(48f, -18f) // angled sloped armored bow
            lineTo(48f, 18f)
            lineTo(36f, 26f)
            lineTo(-46f, 26f)
            lineTo(-49f, 20f)
            lineTo(-49f, -20f)
            close()
        }

        // Base armor fill + subtle vertical NW-to-SE bevel shading
        f.color = p.base
        c.drawPath(hullPath, f)

        c.save()
        c.clipPath(hullPath)
        drawDesertCamoPatches(c, p, seed = level * 17)

        // Subtle NW->SE volumetric shading over camo
        f.shader = LinearGradient(
            -30f, -28f, 30f, 28f,
            intArrayOf(0x34FFE8C2, 0x00000000, 0x480A0806),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(-52f, -30f, 52f, 30f, f)
        f.shader = null

        // Sloped front glacis armor plate
        val glacis = RectF(22f, -23f, 47f, 23f)
        f.color = p.darkPlate
        c.drawRoundRect(glacis, 3f, 3f, f)
        f.color = p.base
        c.drawRoundRect(RectF(24f, -20f, 42f, 20f), 2f, 2f, f)
        // Armored driver's viewport slit on front bow
        f.color = 0xFF15181B.toInt()
        c.drawRect(36f, -10f, 40f, -2f, f)
        f.color = 0xFF567486.toInt()
        c.drawRect(37.5f, -9.2f, 39.2f, -2.8f, f)

        // Dual armored front tow shackles & headlamps
        f.color = 0xFF282B2E.toInt()
        c.drawRect(42f, -19f, 49f, -14f, f)
        c.drawRect(42f, 14f, 49f, 19f, f)
        f.color = 0xFFFDE68A.toInt()
        c.drawCircle(44.5f, -16.5f, 1.8f, f)
        c.drawCircle(44.5f, 16.5f, 1.8f, f)

        // Recessed rear engine deck grates & soot weathering
        val deck = RectF(-46f, -18f, -18f, 18f)
        f.color = p.darkPlate
        c.drawRoundRect(deck, 2.5f, 2.5f, f)
        f.color = 0xFF1A1C1E.toInt()
        for (lx in -43..-22 step 4) {
            c.drawRect(lx.toFloat(), -15.5f, lx + 2.2f, -3.5f, f)
            c.drawRect(lx.toFloat(), 3.5f, lx + 2.2f, 15.5f, f)
        }
        // Dark soot streaks fanning backwards off exhaust deck
        f.shader = LinearGradient(
            -46f, 0f, -26f, 0f,
            intArrayOf(0x660B0908, 0x000B0908),
            null, Shader.TileMode.CLAMP
        )
        c.drawRect(-49f, -20f, -24f, 20f, f)
        f.shader = null

        // High-visibility tactical recognition stripe(s)
        f.color = p.stripe
        c.drawRect(-14f, -26f, -7.5f, 26f, f)
        if (level >= 3) {
            f.color = 0xFFFBBF24.toInt()
            c.drawRect(14f, -26f, 19.5f, 26f, f)
        }

        // Weathered paint-chip edge scuffs & desert sand dust pooling
        drawWeatheringAndRivets(c, p, level)
        c.restore()

        // Armored side-skirt mudguards overlapping the tracks slightly
        for (side in floatArrayOf(-1f, 1f)) {
            val sy = if (side < 0f) -29.5f else 22.0f
            val skirt = RectF(-46f, sy, 42f, sy + 7.5f)
            f.color = p.darkPlate
            c.drawRoundRect(skirt, 2.0f, 2.0f, f)
            f.color = p.highlight
            c.drawRect(-42f, sy + 1.0f, 38f, sy + 2.6f, f)
            // Panel seam gaps along mudguard
            s.color = OUTLINE
            s.strokeWidth = 1.1f
            for (sx in -26..24 step 16) {
                c.drawLine(sx.toFloat(), sy, sx.toFloat(), sy + 7.5f, s)
            }
            // Extra reactive armor bricks on L2/L3 dreadnought skirts
            if (level >= 2) {
                f.color = if (level == 3) 0xFF6E2528.toInt() else 0xFF5D483F.toInt()
                for (bx in -22..18 step 14) {
                    c.drawRoundRect(RectF(bx.toFloat(), sy + 1.2f, bx + 10.5f, sy + 6.3f), 1.0f, 1.0f, f)
                }
            }
            s.strokeWidth = 1.5f
            c.drawRoundRect(skirt, 2.0f, 2.0f, s)
        }

        // Rear strapped spare fuel drum + canvas desert stowage crate
        f.color = 0xFF4A4236.toInt()
        c.drawRoundRect(RectF(-47f, -22f, -39f, -9f), 2.5f, 2.5f, f)
        s.color = OUTLINE
        s.strokeWidth = 1.1f
        c.drawRoundRect(RectF(-47f, -22f, -39f, -9f), 2.5f, 2.5f, s)

        f.color = p.crate
        c.drawRoundRect(RectF(-47f, 9f, -38f, 21f), 1.8f, 1.8f, f)
        s.color = 0xFF2B2219.toInt()
        s.strokeWidth = 0.9f
        c.drawLine(-47f, 13f, -38f, 13f, s)
        c.drawLine(-47f, 17f, -38f, 17f, s)
        s.color = OUTLINE
        s.strokeWidth = 1.1f
        c.drawRoundRect(RectF(-47f, 9f, -38f, 21f), 1.8f, 1.8f, s)

        // Glowing armored exhaust louvers on rear edge
        f.color = 0xFFF97316.toInt()
        c.drawRect(-49f, -15f, -45.5f, -8f, f)
        c.drawRect(-49f, 8f, -45.5f, 15f, f)

        // Outer armored contour
        s.color = OUTLINE
        s.strokeWidth = 2.0f
        c.drawPath(hullPath, s)
    }

    private fun bakeTankTurret(level: Int): SpriteLayer = bakeLayer(-36f, -32f, 72f, 64f) { c ->
        val p = paletteForLevel(level)
        val f = newFill()
        val s = newStroke()

        // Multi-faceted sloped composite armor turret silhouette (wider rear bustle, angled front cheeks)
        val tPath = Path().apply {
            moveTo(-26f, -18f)
            lineTo(6f, -22f)
            lineTo(22f, -14f)
            lineTo(24f, 0f)
            lineTo(22f, 14f)
            lineTo(6f, 22f)
            lineTo(-26f, 18f)
            lineTo(-29f, 0f)
            close()
        }

        f.color = p.base
        c.drawPath(tPath, f)

        c.save()
        c.clipPath(tPath)
        drawDesertCamoPatches(c, p, seed = level * 41 + 9)

        // Top composite armor roof plate bevel
        val roof = Path().apply {
            moveTo(-19f, -12.5f)
            lineTo(5f, -15.5f)
            lineTo(15.5f, -9.5f)
            lineTo(15.5f, 9.5f)
            lineTo(5f, 15.5f)
            lineTo(-19f, 12.5f)
            close()
        }
        f.shader = RadialGradient(
            -4f, -7f, 28f,
            intArrayOf(0x38FFEAD0, 0x00000000, 0x3E0B0907),
            floatArrayOf(0f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(roof, f)
        f.shader = null

        s.color = 0x900E1013.toInt()
        s.strokeWidth = 1.2f
        c.drawPath(roof, s)

        // Painted turret tactical recognition stripe
        f.color = p.stripe
        c.drawRect(-14f, -19f, -9.5f, 19f, f)

        // Chipped steel scratches along leading armored turret cheeks
        s.color = 0x56D6CEC0
        s.strokeWidth = 1.0f
        c.drawLine(14f, -12f, 19f, -7f, s)
        c.drawLine(13f, 11f, 18f, 6f, s)
        c.drawLine(0f, -14f, 6f, -13f, s)
        c.restore()

        // Armored gun mantlet housing on front (+X)
        val mantlet = RectF(14f, -11.5f - (level - 1) * 3.5f, 25.5f, 11.5f + (level - 1) * 3.5f)
        f.color = p.darkPlate
        c.drawRoundRect(mantlet, 3f, 3f, f)
        s.color = OUTLINE
        s.strokeWidth = 1.4f
        c.drawRoundRect(mantlet, 3f, 3f, s)

        // Rear radio bustle rack with stowage bar
        val rack = RectF(-32f, -13f, -25f, 13f)
        f.color = p.darkPlate
        c.drawRoundRect(rack, 2f, 2f, f)
        s.color = 0xFF6B655B.toInt()
        s.strokeWidth = 1.0f
        c.drawLine(-29.5f, -11f, -29.5f, 11f, s)
        s.color = OUTLINE
        s.strokeWidth = 1.2f
        c.drawRoundRect(rack, 2f, 2f, s)

        // Bolted gunner optic periscope
        f.color = 0xFF202428.toInt()
        c.drawRoundRect(RectF(8f, -13.5f, 14f, -7.5f), 1.4f, 1.4f, f)
        f.color = if (level == 3) 0xFFEF4444.toInt() else 0xFF7DD3FC.toInt()
        c.drawRect(12f, -12.2f, 13.5f, -8.8f, f)

        // Outer turret outline
        s.color = OUTLINE
        s.strokeWidth = 1.9f
        c.drawPath(tPath, s)
    }

    private fun drawDesertCamoPatches(c: Canvas, p: TankPalette, seed: Int) {
        val f = newFill()
        f.color = p.camoA
        val p1 = Path().apply {
            val ox = (seed % 9) - 4f
            moveTo(-36f + ox, -28f)
            lineTo(-10f + ox, -24f)
            lineTo(-22f + ox, -2f)
            lineTo(-44f + ox, 4f)
            close()
        }
        c.drawPath(p1, f)
        val p2 = Path().apply {
            moveTo(6f, 2f)
            lineTo(32f, -6f)
            lineTo(42f, 18f)
            lineTo(14f, 28f)
            close()
        }
        c.drawPath(p2, f)

        f.color = p.camoB
        val p3 = Path().apply {
            moveTo(-8f, 6f)
            lineTo(16f, 0f)
            lineTo(4f, 26f)
            lineTo(-20f, 24f)
            close()
        }
        c.drawPath(p3, f)
        val p4 = Path().apply {
            moveTo(8f, -26f)
            lineTo(34f, -26f)
            lineTo(24f, -8f)
            lineTo(0f, -12f)
            close()
        }
        c.drawPath(p4, f)
    }

    private fun drawWeatheringAndRivets(c: Canvas, p: TankPalette, level: Int) {
        val f = newFill()
        val s = newStroke()
        // Fine edge scratches / chipped desert paint revealing dull steel underneath
        s.color = 0x5AD0C6B2
        s.strokeWidth = 1.0f
        c.drawLine(28f, -20f, 38f, -14f, s)
        c.drawLine(26f, 18f, 36f, 12f, s)
        c.drawLine(-4f, -22f, 8f, -21f, s)
        c.drawLine(-18f, 19f, -6f, 21f, s)

        // Desert sand-dust pooling in corners near skirts
        f.color = 0x2ADBC293
        c.drawOval(RectF(-40f, -27f, -4f, -18f), f)
        c.drawOval(RectF(2f, 18f, 38f, 27f), f)

        // Crisp bolted armor rivets
        f.color = p.highlight
        for (rx in floatArrayOf(-38f, -20f, -2f, 16f, 34f)) {
            c.drawCircle(rx, -22.5f, 1.05f, f)
            c.drawCircle(rx, 22.5f, 1.05f, f)
        }
        if (level >= 2) {
            f.color = 0x88FFFFFF.toInt()
            c.drawCircle(24.5f, -14f, 0.9f, f)
            c.drawCircle(24.5f, 14f, 0.9f, f)
        }
    }
}
