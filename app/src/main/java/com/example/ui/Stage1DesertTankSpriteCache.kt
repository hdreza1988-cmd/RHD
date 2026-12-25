package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.ui.Stage1EnemySpriteCache.SpriteLayer

/**
 * Pre-baked high-resolution (4x supersampled) pure 2D top-down armored vehicle
 * sprite cache shared across all 150 campaign stages and future stages for tank bosses
 * (`BOSS_L1`, `BOSS_L2`, `BOSS_L3`).
 *
 * Includes brushed armor micro-texture, layered camouflage splinter patches, sloped
 * glacis plates, spare track links, braided tow cables, recessed radiator fan grates,
 * reactive armor bricks (L2/L3), smoke-grenade dischargers, bolted rivets, edge paint
 * chipping, and exhaust soot weathering.
 *
 * Local coordinate convention: vehicle faces +X, left side is -Y, right side is +Y.
 */
internal object Stage1DesertTankSpriteCache {

    private const val BAKE_SCALE = 4f
    private const val OUTLINE = 0xFF0C0E12.toInt()

    class TankModelSprites(
        val hull: SpriteLayer,
        val turret: SpriteLayer,
        val accentColor: Int
    ) {
        fun recycle() {
            hull.bitmap.recycle()
            turret.bitmap.recycle()
        }
    }

    class Bundle(
        val shadowSoft: SpriteLayer,
        val shadowCrisp: SpriteLayer,
        val models: Map<Int, TankModelSprites>
    ) {
        fun recycle() {
            shadowSoft.bitmap.recycle()
            shadowCrisp.bitmap.recycle()
            models.values.forEach { it.recycle() }
        }
    }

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
        synchronized(this) {
            cached?.recycle()
            cached = null
        }
    }

    private fun buildBundle(): Bundle {
        val armorGrain = createArmorGrainShader(0xFF7A7266.toInt(), 0xFF9C9385.toInt(), 0xFF4F4940.toInt())
        val models = HashMap<Int, TankModelSprites>(3)
        models[1] = TankModelSprites(
            hull = bakeTankHull(level = 1, armorGrain = armorGrain),
            turret = bakeTankTurret(level = 1, armorGrain = armorGrain),
            accentColor = 0xFFF59E0B.toInt()
        )
        models[2] = TankModelSprites(
            hull = bakeTankHull(level = 2, armorGrain = armorGrain),
            turret = bakeTankTurret(level = 2, armorGrain = armorGrain),
            accentColor = 0xFFF97316.toInt()
        )
        models[3] = TankModelSprites(
            hull = bakeTankHull(level = 3, armorGrain = armorGrain),
            turret = bakeTankTurret(level = 3, armorGrain = armorGrain),
            accentColor = 0xFFEF4444.toInt()
        )
        return Bundle(
            shadowSoft = bakeRectShadow(halfW = 58f, halfH = 44f, alpha = 0x76),
            shadowCrisp = bakeRectShadow(halfW = 52f, halfH = 38f, alpha = 0x98),
            models = models
        )
    }

    private fun createArmorGrainShader(baseColor: Int, lightColor: Int, darkColor: Int): BitmapShader {
        val sz = 24
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        for (y in 0 until sz) {
            val streak = ((y * 19 + 3) % 13)
            for (x in 0 until sz) {
                val h = ((x * 11 + y * 7) % 17)
                val alpha = 0x26
                val rgb = when {
                    streak == 0 && h < 11 -> blendRgb(baseColor, lightColor, 0.36f)
                    streak == 5 && h > 8 -> blendRgb(baseColor, darkColor, 0.36f)
                    (x + y) % 5 == 0 -> blendRgb(baseColor, lightColor, 0.16f)
                    (x * 3 + y) % 7 == 0 -> blendRgb(baseColor, darkColor, 0.18f)
                    else -> baseColor
                }
                bmp.setPixel(x, y, (alpha shl 24) or (rgb and 0x00FFFFFF))
            }
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun bakeLayer(
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        draw: (Canvas) -> Unit
    ): SpriteLayer {
        val pw = (width * BAKE_SCALE).toInt().coerceAtLeast(8)
        val ph = (height * BAKE_SCALE).toInt().coerceAtLeast(8)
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
            base = 0xFF8B7857.toInt(),       // weathered khaki-sand armor
            camoA = 0xFF5A543E.toInt(),      // olive drab splinter
            camoB = 0xFF6B4B30.toInt(),      // burnt umber
            darkPlate = 0xFF393429.toInt(),
            highlight = 0xFFBDA984.toInt(),
            stripe = 0xFFF59E0B.toInt(),
            crate = 0xFF7D6442.toInt(),
            eraColor = 0xFF625947.toInt()
        )
        2 -> TankPalette(
            base = 0xFF7B5749.toInt(),       // oxidized terracotta armor
            camoA = 0xFF443D40.toInt(),      // charcoal-slate splinter
            camoB = 0xFFA27B52.toInt(),      // bleached ochre stripe
            darkPlate = 0xFF2B2224.toInt(),
            highlight = 0xFFAD8775.toInt(),
            stripe = 0xFFF97316.toInt(),
            crate = 0xFF5E4A36.toInt(),
            eraColor = 0xFF5D463D.toInt()
        )
        else -> TankPalette(
            base = 0xFF3C353E.toInt(),       // dreadnought obsidian-plum
            camoA = 0xFF723E38.toInt(),      // oxide crimson assault camo
            camoB = 0xFF8F7D65.toInt(),      // bone splinter
            darkPlate = 0xFF1D1A21.toInt(),
            highlight = 0xFF746978.toInt(),
            stripe = 0xFFEF4444.toInt(),
            crate = 0xFF4D3E33.toInt(),
            eraColor = 0xFF722429.toInt()
        )
    }

    private data class TankPalette(
        val base: Int,
        val camoA: Int,
        val camoB: Int,
        val darkPlate: Int,
        val highlight: Int,
        val stripe: Int,
        val crate: Int,
        val eraColor: Int
    )

    private fun bakeTankHull(level: Int, armorGrain: BitmapShader): SpriteLayer =
        bakeLayer(-54f, -40f, 108f, 80f) { c ->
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

            // Base armor fill
            f.color = p.base
            c.drawPath(hullPath, f)

            c.save()
            c.clipPath(hullPath)
            drawCamoPatches(c, p, seed = level * 17)

            // Brushed armor micro-texture overlay
            f.shader = armorGrain
            c.drawRect(-52f, -30f, 52f, 30f, f)
            f.shader = null

            // Subtle NW->SE volumetric shading over camo
            f.shader = LinearGradient(
                -30f, -28f, 30f, 28f,
                intArrayOf(0x3CFFEBCC, 0x00000000, 0x52090806),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(-52f, -30f, 52f, 30f, f)
            f.shader = null

            // Sloped multi-tier front glacis armor plate
            val glacis = RectF(21f, -23.5f, 47f, 23.5f)
            f.color = p.darkPlate
            c.drawRoundRect(glacis, 3f, 3f, f)
            val upperGlacis = RectF(23.5f, -20.5f, 42.5f, 20.5f)
            f.color = p.base
            c.drawRoundRect(upperGlacis, 2f, 2f, f)
            s.color = 0x44FFFFFF
            s.strokeWidth = 0.9f
            c.drawLine(25f, -19f, 41f, -19f, s)
            s.color = OUTLINE
            s.strokeWidth = 1.0f
            c.drawRoundRect(upperGlacis, 2f, 2f, s)

            // Mounted spare steel track links on front right bow (+Y)
            for (lx in floatArrayOf(27f, 32f, 37f)) {
                f.color = 0xFF282A2C.toInt()
                c.drawRoundRect(RectF(lx, 6.5f, lx + 3.6f, 17.5f), 0.7f, 0.7f, f)
                f.color = 0xFF565B60.toInt()
                c.drawRect(lx + 0.6f, 8.0f, lx + 3.0f, 16.0f, f)
            }

            // Armored driver's viewport hood + periscope glint on front left bow (-Y)
            f.color = 0xFF15181B.toInt()
            c.drawRoundRect(RectF(35.0f, -12.5f, 41.0f, -2.0f), 1.0f, 1.0f, f)
            f.color = 0xFF5B86A0.toInt()
            c.drawRect(37.4f, -11.2f, 39.4f, -3.2f, f)
            f.color = 0xCCE0F2FE.toInt()
            c.drawRect(38.0f, -10.5f, 38.8f, -6.5f, f)

            // Armored tow shackles & headlamps
            f.color = 0xFF24272B.toInt()
            c.drawRect(42f, -19.5f, 49f, -14f, f)
            c.drawRect(42f, 14f, 49f, 19.5f, f)
            f.color = 0xFFFDE68A.toInt()
            c.drawCircle(44.6f, -16.8f, 1.9f, f)
            c.drawCircle(44.6f, 16.8f, 1.9f, f)

            // Recessed rear engine deck grates with twin radiator fan silhouettes
            val deck = RectF(-46f, -18.5f, -18f, 18.5f)
            f.color = p.darkPlate
            c.drawRoundRect(deck, 2.5f, 2.5f, f)
            for (fy in floatArrayOf(-9.6f, 9.6f)) {
                f.color = 0xFF121416.toInt()
                c.drawCircle(-32f, fy, 6.2f, f)
                s.color = 0xFF3E4246.toInt()
                s.strokeWidth = 1.6f
                c.drawLine(-36.5f, fy - 2.5f, -27.5f, fy + 2.5f, s)
                c.drawLine(-36.5f, fy + 2.5f, -27.5f, fy - 2.5f, s)
            }
            // Protective louver bars over fans
            f.color = 0xFF1A1C1F.toInt()
            for (lx in -43..-22 step 4) {
                c.drawRect(lx.toFloat(), -16.0f, lx + 1.8f, -3.2f, f)
                c.drawRect(lx.toFloat(), 3.2f, lx + 1.8f, 16.0f, f)
            }
            // Exhaust soot streaks fanning across engine deck
            f.shader = LinearGradient(
                -46f, 0f, -25f, 0f,
                intArrayOf(0x780B0908, 0x000B0908),
                null, Shader.TileMode.CLAMP
            )
            c.drawRect(-49f, -20f, -24f, 20f, f)
            f.shader = null

            // High-visibility tactical recognition stripe(s)
            f.color = p.stripe
            c.drawRect(-14f, -26f, -7.2f, 26f, f)
            s.color = 0x55000000
            s.strokeWidth = 0.8f
            c.drawLine(-14f, -26f, -14f, 26f, s)
            c.drawLine(-7.2f, -26f, -7.2f, 26f, s)
            if (level >= 3) {
                f.color = 0xFFFBBF24.toInt()
                c.drawRect(13.5f, -26f, 19.2f, 26f, f)
            }

            // Braided steel tow cable clipped cleanly along left hull edge (-Y)
            s.color = OUTLINE
            s.strokeWidth = 2.6f
            c.drawLine(-22f, -21.5f, 20f, -22.8f, s)
            s.color = 0xFF7D858E.toInt()
            s.strokeWidth = 1.15f
            c.drawLine(-22f, -21.5f, 20f, -22.8f, s)

            // Weathered paint-chip edge scuffs & rivets
            drawWeatheringAndRivets(c, p, level)
            c.restore()

            // Armored side-skirt mudguards overlapping caterpillar tracks
            for (side in floatArrayOf(-1f, 1f)) {
                val sy = if (side < 0f) -29.8f else 22.0f
                val skirt = RectF(-46f, sy, 42f, sy + 7.8f)
                f.color = p.darkPlate
                c.drawRoundRect(skirt, 2.0f, 2.0f, f)
                f.color = p.highlight
                c.drawRect(-42f, sy + 0.9f, 38f, sy + 2.5f, f)
                s.color = OUTLINE
                s.strokeWidth = 1.1f
                for (sx in -26..24 step 16) {
                    c.drawLine(sx.toFloat(), sy, sx.toFloat(), sy + 7.8f, s)
                }
                // Beveled reactive armor bricks on L2/L3 dreadnought skirts
                if (level >= 2) {
                    for (bx in -22..18 step 14) {
                        val brick = RectF(bx.toFloat(), sy + 1.2f, bx + 10.6f, sy + 6.6f)
                        f.color = p.eraColor
                        c.drawRoundRect(brick, 1.0f, 1.0f, f)
                        s.color = 0x48FFFFFF
                        s.strokeWidth = 0.7f
                        c.drawLine(bx + 1.2f, sy + 2.0f, bx + 9.4f, sy + 2.0f, s)
                        s.color = OUTLINE
                        s.strokeWidth = 0.85f
                        c.drawRoundRect(brick, 1.0f, 1.0f, s)
                    }
                }
                s.color = OUTLINE
                s.strokeWidth = 1.55f
                c.drawRoundRect(skirt, 2.0f, 2.0f, s)
            }

            // Rear strapped spare fuel drum + canvas stowage crate + tied bedroll
            val drum = RectF(-47.5f, -22.5f, -39f, -9f)
            f.shader = LinearGradient(drum.left, drum.top, drum.right, drum.top, intArrayOf(0xFF332D25.toInt(), 0xFF665A48.toInt(), 0xFF2B2620.toInt()), null, Shader.TileMode.CLAMP)
            c.drawRoundRect(drum, 2.6f, 2.6f, f)
            f.shader = null
            f.color = 0xFF24201C.toInt()
            c.drawRect(-47.5f, -18.5f, -39f, -17.0f, f)
            c.drawRect(-47.5f, -13.8f, -39f, -12.3f, f)
            s.color = OUTLINE
            s.strokeWidth = 1.15f
            c.drawRoundRect(drum, 2.6f, 2.6f, s)

            val crate = RectF(-47.5f, 9f, -38f, 21.5f)
            f.color = p.crate
            c.drawRoundRect(crate, 1.8f, 1.8f, f)
            s.color = 0xFF282018.toInt()
            s.strokeWidth = 0.9f
            c.drawLine(-47.5f, 13f, -38f, 13f, s)
            c.drawLine(-47.5f, 17f, -38f, 17f, s)
            s.color = OUTLINE
            s.strokeWidth = 1.15f
            c.drawRoundRect(crate, 1.8f, 1.8f, s)

            // Armored exhaust louvers on rear edge
            f.color = 0xFFF97316.toInt()
            c.drawRect(-49f, -15f, -45.5f, -8f, f)
            c.drawRect(-49f, 8f, -45.5f, 15f, f)

            // Crisp outer armored contour + NW rim sheen
            s.color = OUTLINE
            s.strokeWidth = 2.0f
            c.drawPath(hullPath, s)
            s.color = 0x42FFF2DC
            s.strokeWidth = 1.0f
            c.drawLine(-44f, -25.2f, 34f, -25.2f, s)
        }

    private fun bakeTankTurret(level: Int, armorGrain: BitmapShader): SpriteLayer =
        bakeLayer(-36f, -34f, 72f, 68f) { c ->
            val p = paletteForLevel(level)
            val f = newFill()
            val s = newStroke()

            // Multi-faceted sloped composite armor turret silhouette
            val tPath = Path().apply {
                moveTo(-26f, -18.5f)
                lineTo(6f, -22.5f)
                lineTo(22.5f, -14.2f)
                lineTo(24.5f, 0f)
                lineTo(22.5f, 14.2f)
                lineTo(6f, 22.5f)
                lineTo(-26f, 18.5f)
                lineTo(-29.5f, 0f)
                close()
            }

            f.color = p.base
            c.drawPath(tPath, f)

            c.save()
            c.clipPath(tPath)
            drawCamoPatches(c, p, seed = level * 41 + 9)

            // Brushed armor micro-texture
            f.shader = armorGrain
            c.drawRect(-32f, -26f, 28f, 26f, f)
            f.shader = null

            // Top composite armor roof bevel plate
            val roof = Path().apply {
                moveTo(-19.5f, -12.8f)
                lineTo(5.5f, -15.8f)
                lineTo(15.8f, -9.6f)
                lineTo(15.8f, 9.6f)
                lineTo(5.5f, 15.8f)
                lineTo(-19.5f, 12.8f)
                close()
            }
            f.shader = RadialGradient(
                -4f, -7f, 28f,
                intArrayOf(0x42FFEBD0, 0x00000000, 0x460B0907),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(roof, f)
            f.shader = null
            s.color = 0xA00E1013.toInt()
            s.strokeWidth = 1.25f
            c.drawPath(roof, s)

            // Painted turret recognition stripe
            f.color = p.stripe
            c.drawRect(-14.2f, -19.5f, -9.2f, 19.5f, f)

            // Chipped steel scratches along leading turret cheeks
            s.color = 0x62D8D0C2
            s.strokeWidth = 1.0f
            c.drawLine(14f, -12.2f, 19.5f, -7f, s)
            c.drawLine(13f, 11.2f, 18.5f, 6f, s)
            c.drawLine(-1f, -14.5f, 6.5f, -13.5f, s)

            // Turret cheek rivets
            f.color = p.highlight
            for (ry in floatArrayOf(-11.5f, 11.5f)) {
                c.drawCircle(11f, ry, 0.85f, f)
                c.drawCircle(16f, ry * 0.72f, 0.85f, f)
            }
            c.restore()

            // Side smoke-grenade discharger clusters on turret cheeks
            for (side in floatArrayOf(-1f, 1f)) {
                val gy = side * 19.5f
                f.color = 0xFF23272C.toInt()
                c.drawRoundRect(RectF(6f, gy - 2.6f, 14f, gy + 2.6f), 1.0f, 1.0f, f)
                f.color = 0xFF565F68.toInt()
                for (gx in floatArrayOf(7.8f, 10.6f, 12.8f)) {
                    c.drawCircle(gx, gy + side * 0.8f, 0.9f, f)
                }
                s.color = OUTLINE
                s.strokeWidth = 0.95f
                c.drawRoundRect(RectF(6f, gy - 2.6f, 14f, gy + 2.6f), 1.0f, 1.0f, s)
            }

            // Armored gun mantlet housing on front (+X)
            val mantlet = RectF(14f, -11.5f - (level - 1) * 3.5f, 25.8f, 11.5f + (level - 1) * 3.5f)
            f.color = p.darkPlate
            c.drawRoundRect(mantlet, 3f, 3f, f)
            f.color = 0x2EFFFFFF
            c.drawRect(15.5f, mantlet.top + 1.4f, 24f, mantlet.top + 3.2f, f)
            s.color = OUTLINE
            s.strokeWidth = 1.4f
            c.drawRoundRect(mantlet, 3f, 3f, s)

            // Rear radio bustle rack with stowage bar & strapped tarp roll
            val rack = RectF(-32.5f, -13.2f, -25f, 13.2f)
            f.color = p.darkPlate
            c.drawRoundRect(rack, 2f, 2f, f)
            f.color = 0xFF6B5A42.toInt()
            c.drawRoundRect(RectF(-31.2f, -9.2f, -26.4f, 9.2f), 2.0f, 2.0f, f)
            f.color = 0xFF3E3428.toInt()
            c.drawRect(-31.2f, -4.4f, -26.4f, -3.2f, f)
            c.drawRect(-31.2f, 3.2f, -26.4f, 4.4f, f)
            s.color = OUTLINE
            s.strokeWidth = 1.2f
            c.drawRoundRect(rack, 2f, 2f, s)

            // Bolted gunner optic periscope housing
            f.color = 0xFF1D2126.toInt()
            c.drawRoundRect(RectF(8f, -13.8f, 14.4f, -7.4f), 1.4f, 1.4f, f)
            f.color = if (level == 3) 0xFFEF4444.toInt() else 0xFF7DD3FC.toInt()
            c.drawRect(12f, -12.4f, 13.8f, -8.8f, f)
            f.color = 0xDDFFFFFF.toInt()
            c.drawRect(12.6f, -11.9f, 13.3f, -10.5f, f)

            // Outer turret contour + crisp NW catch rim
            s.color = OUTLINE
            s.strokeWidth = 1.9f
            c.drawPath(tPath, s)
            s.color = 0x48FFF2DC
            s.strokeWidth = 0.95f
            c.drawLine(-24f, -18.0f, 5.5f, -21.8f, s)
        }

    private fun drawCamoPatches(c: Canvas, p: TankPalette, seed: Int) {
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
        // Fine edge scratches / chipped paint revealing dull steel
        s.color = 0x62D8CFC0
        s.strokeWidth = 1.0f
        c.drawLine(28f, -20f, 38f, -14f, s)
        c.drawLine(26f, 18f, 36f, 12f, s)
        c.drawLine(-4f, -22f, 8f, -21f, s)
        c.drawLine(-18f, 19f, -6f, 21f, s)

        // Subtle dust/grime pooling in corners near skirts
        f.color = 0x26D0BEA0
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

    private fun blendRgb(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        val ar = Color.red(a); val ag = Color.green(a); val ab = Color.blue(a)
        val br = Color.red(b); val bg = Color.green(b); val bb = Color.blue(b)
        return Color.rgb(
            (ar + (br - ar) * k).toInt().coerceIn(0, 255),
            (ag + (bg - ag) * k).toInt().coerceIn(0, 255),
            (ab + (bb - ab) * k).toInt().coerceIn(0, 255)
        )
    }
}
