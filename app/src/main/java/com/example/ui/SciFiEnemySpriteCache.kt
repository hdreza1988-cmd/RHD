package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.game.EnemyKind
import com.example.ui.Stage1EnemySpriteCache.SpriteLayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bespoke 4x supersampled pure 2D top-down artwork for the 10 fictional sci-fi
 * enemy archetypes. Every archetype has a completely unique body plan, silhouette,
 * structural geometry, surface materials, and animated sub-layer (NO shared soldier
 * torso or humanoid template):
 *
 * 1. PULSE  — Hexagonal acoustic resonator chassis + 3 terraced baffle vanes
 * 2. ORB    — Ceramic teardrop talon cradle holding a captive glowing violet orb
 * 3. SPARK  — Triangular carbon chassis flanked by twin oversized copper Tesla coils
 * 4. GLYPH  — Stepped diamond velvet mantle + 4 orbiting brass/indigo rune tablets
 * 5. MIST   — Bulbous hazmat shell carrying 3 glossy glass emerald vapor domes
 * 6. BOUNCE — Round gunmetal gyro-core encircled by 4 acid-lime spring bumper pads
 * 7. ARC    — Slender cobalt duelist with wide swept chrome crescent scythe-wings
 * 8. SPLIT  — 3-pointed faceted amber quartz tri-star prism with bronze frame struts
 * 9. WISP   — Luminous pearl lantern body with layered translucent moth petal wings
 * 10. NOVA  — Wide obsidian 6-petal star-fortress dreadnought with furnace core
 *
 * Local convention: unit faces +X, left side is -Y, right side is +Y.
 */
internal object SciFiEnemySpriteCache {

    private const val BAKE_SCALE = 4f

    object Colors {
        const val OUTLINE = 0xFF0A0D12.toInt()
        const val DARK_METAL = 0xFF171D26.toInt()
        const val MID_METAL = 0xFF394554.toInt()
        const val HI_METAL = 0xFF7B8C9F.toInt()
        const val RIM_METAL = 0xFFB8C7D9.toInt()

        // PULSE — Brushed Titanium / Astral Teal
        const val PULSE_DEEP = 0xFF072F2E.toInt()
        const val PULSE_BASE = 0xFF0F766E.toInt()
        const val PULSE_MID = 0xFF14B8A6.toInt()
        const val PULSE_HI = 0xFF5EEAD4.toInt()

        // ORB — Porcelain Pearl / Plasma Violet
        const val PEARL_DEEP = 0xFF9AA3B2.toInt()
        const val PEARL_BASE = 0xFFDCE2EC.toInt()
        const val PEARL_HI = 0xFFF8FAFC.toInt()
        const val ORB_DEEP = 0xFF3B0764.toInt()
        const val ORB_MID = 0xFFA855F7.toInt()
        const val ORB_HI = 0xFFF3E8FF.toInt()

        // SPARK — Carbon Slate / Burnished Copper / Electric Cyan
        const val COPPER_DEEP = 0xFF4F220E.toInt()
        const val COPPER_BASE = 0xFF9A4A21.toInt()
        const val COPPER_HI = 0xFFE58C4E.toInt()
        const val SPARK_MID = 0xFF06B6D4.toInt()
        const val SPARK_HI = 0xFFCFFAFE.toInt()

        // GLYPH — Royal Indigo Velvet / Burnished Gold
        const val GLYPH_DEEP = 0xFF181542.toInt()
        const val GLYPH_BASE = 0xFF3730A3.toInt()
        const val GLYPH_MID = 0xFF6366F1.toInt()
        const val GOLD_DARK = 0xFF8C6214.toInt()
        const val GOLD_MID = 0xFFEAB308.toInt()
        const val GOLD_HI = 0xFFFEF08A.toInt()

        // MIST — Olive Rubber / Glossy Emerald Glass
        const val RUBBER_DEEP = 0xFF1C231D.toInt()
        const val RUBBER_BASE = 0xFF334034.toInt()
        const val RUBBER_HI = 0xFF556856.toInt()
        const val MIST_DEEP = 0xFF04402E.toInt()
        const val MIST_MID = 0xFF10B981.toInt()
        const val MIST_HI = 0xFFA7F3D0.toInt()

        // BOUNCE — Gunmetal Titanium / Acid Lime Bumpers
        const val BOUNCE_DEEP = 0xFF284808.toInt()
        const val BOUNCE_BASE = 0xFF65A30D.toInt()
        const val BOUNCE_MID = 0xFFA3E635.toInt()
        const val BOUNCE_HI = 0xFFECFCCB.toInt()

        // ARC — Lacquered Cobalt / Ice-Silver Chrome
        const val ARC_DEEP = 0xFF0B1C45.toInt()
        const val ARC_BASE = 0xFF1D4ED8.toInt()
        const val ARC_MID = 0xFF3B82F6.toInt()
        const val ARC_ICE = 0xFFE0F2FE.toInt()

        // SPLIT — Dark Bronze / Faceted Amber Quartz
        const val BRONZE_DEEP = 0xFF38220A.toInt()
        const val BRONZE_MID = 0xFF7C4A19.toInt()
        const val SPLIT_DEEP = 0xFF92400E.toInt()
        const val SPLIT_MID = 0xFFF59E0B.toInt()
        const val SPLIT_HI = 0xFFFEF9C3.toInt()

        // WISP — Rose-Pearl Silk / Warm Ivory Gold
        const val WISP_DEEP = 0xFF701A46.toInt()
        const val WISP_MID = 0xFFF472B6.toInt()
        const val WISP_SILK = 0xFFFBCFE8.toInt()
        const val WISP_HI = 0xFFFFF1F2.toInt()

        // NOVA — Obsidian Titanium / Supernova Magenta
        const val OBSIDIAN_DEEP = 0xFF100F17.toInt()
        const val OBSIDIAN_BASE = 0xFF282436.toInt()
        const val OBSIDIAN_HI = 0xFF564D70.toInt()
        const val NOVA_DEEP = 0xFF580A2E.toInt()
        const val NOVA_MID = 0xFFEC4899.toInt()
        const val NOVA_HI = 0xFFFDF2F8.toInt()
    }

    class ArchetypeSprites(
        val shadow: SpriteLayer,
        val baseBody: SpriteLayer,
        val dynamicPart: SpriteLayer? = null,
        val crownOrCap: SpriteLayer? = null
    ) {
        fun recycle() {
            shadow.bitmap.recycle()
            baseBody.bitmap.recycle()
            dynamicPart?.bitmap?.recycle()
            crownOrCap?.bitmap?.recycle()
        }
    }

    @Volatile
    private var cached: Map<EnemyKind, ArchetypeSprites>? = null

    fun getSprites(): Map<EnemyKind, ArchetypeSprites> {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val built = buildAll()
            cached = built
            return built
        }
    }

    fun clearCache() {
        synchronized(this) {
            cached?.values?.forEach { it.recycle() }
            cached = null
        }
    }

    fun accentColorFor(kind: EnemyKind): Int = when (kind) {
        EnemyKind.PULSE -> Colors.PULSE_HI
        EnemyKind.ORB -> Colors.ORB_HI
        EnemyKind.SPARK -> Colors.SPARK_HI
        EnemyKind.GLYPH -> Colors.GOLD_HI
        EnemyKind.MIST -> Colors.MIST_HI
        EnemyKind.BOUNCE -> Colors.BOUNCE_HI
        EnemyKind.ARC -> Colors.ARC_ICE
        EnemyKind.SPLIT -> Colors.SPLIT_HI
        EnemyKind.WISP -> Colors.WISP_HI
        EnemyKind.NOVA -> Colors.NOVA_HI
        else -> 0xFFFFFFFF.toInt()
    }

    private fun buildAll(): Map<EnemyKind, ArchetypeSprites> {
        val ripstop = makeRipstopShader()
        val brushed = makeBrushedMetalShader()
        val diamondWeave = makeDiamondWeaveShader()
        return mapOf(
            EnemyKind.PULSE to buildPulse(brushed),
            EnemyKind.ORB to buildOrb(brushed),
            EnemyKind.SPARK to buildSpark(brushed),
            EnemyKind.GLYPH to buildGlyph(diamondWeave, brushed),
            EnemyKind.MIST to buildMist(ripstop, brushed),
            EnemyKind.BOUNCE to buildBounce(brushed),
            EnemyKind.ARC to buildArc(brushed),
            EnemyKind.SPLIT to buildSplit(brushed),
            EnemyKind.WISP to buildWisp(diamondWeave),
            EnemyKind.NOVA to buildNova(brushed)
        )
    }

    private fun bake(left: Float, top: Float, width: Float, height: Float, draw: (Canvas) -> Unit): SpriteLayer {
        val pxW = (width * BAKE_SCALE).toInt().coerceAtLeast(1)
        val pxH = (height * BAKE_SCALE).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(pxW, pxH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(BAKE_SCALE, BAKE_SCALE)
        canvas.translate(-left, -top)
        draw(canvas)
        return SpriteLayer(bmp, left, top, width, height)
    }

    private fun bakeSoftShadow(rx: Float, ry: Float, maxAlpha: Int = 0x7A): SpriteLayer {
        val pad = 8f
        return bake(-rx - pad, -ry - pad, (rx + pad) * 2f, (ry + pad) * 2f) { c ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            c.save()
            c.scale(1f, ry / rx.coerceAtLeast(1f))
            p.shader = RadialGradient(
                0f, 0f, rx + pad * 0.6f,
                intArrayOf(maxAlpha shl 24, (maxAlpha / 2) shl 24, 0x00000000),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(0f, 0f, rx + pad * 0.6f, p)
            c.restore()
        }
    }

    private fun makeRipstopShader(): BitmapShader {
        val bmp = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = 0x18000000
        for (i in 0 until 24 step 6) {
            c.drawRect(i.toFloat(), 0f, i + 1f, 24f, p)
            c.drawRect(0f, i.toFloat(), 24f, i + 1f, p)
        }
        p.color = 0x14FFFFFF
        for (y in 0 until 24 step 12) {
            for (x in 0 until 24 step 12) {
                c.drawRect(x + 2f, y + 2f, x + 5f, y + 5f, p)
            }
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun makeBrushedMetalShader(): BitmapShader {
        val bmp = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        for (y in 0 until 24 step 3) {
            p.color = if ((y / 3) % 2 == 0) 0x16FFFFFF else 0x16000000
            c.drawRect(0f, y.toFloat(), 24f, y + 1.2f, p)
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun makeDiamondWeaveShader(): BitmapShader {
        val bmp = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x1CFFFFFF
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        c.drawLine(10f, 0f, 20f, 10f, p)
        c.drawLine(20f, 10f, 10f, 20f, p)
        c.drawLine(10f, 20f, 0f, 10f, p)
        c.drawLine(0f, 10f, 10f, 0f, p)
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun fillPaint() = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun strokePaint(w: Float, col: Int = Colors.OUTLINE) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = w
        color = col
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    // -------------------------------------------------------------------------
    // 1. PULSE — Hexagonal Acoustic Resonator with 3 Terraced Baffle Vanes
    // -------------------------------------------------------------------------
    private fun buildPulse(metal: Shader): ArchetypeSprites {
        val shadow = bakeSoftShadow(21f, 20f)
        val baseBody = bake(-24f, -24f, 48f, 48f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.5f)
            val hex = regularPolygon(6, 17.5f, 0f)
            fp.shader = LinearGradient(-18f, -18f, 18f, 18f, intArrayOf(Colors.HI_METAL, Colors.MID_METAL, Colors.DARK_METAL), floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(hex, fp)
            fp.shader = metal
            c.drawPath(hex, fp)
            fp.shader = null
            c.drawPath(hex, sp)

            // Dark inner acoustic cavity well
            fp.color = Colors.PULSE_DEEP
            c.drawCircle(0f, 0f, 11.2f, fp)
            sp.color = Colors.PULSE_MID; sp.strokeWidth = 2.4f
            c.drawCircle(0f, 0f, 11.2f, sp)
            sp.color = Colors.OUTLINE; sp.strokeWidth = 1.2f
            c.drawCircle(0f, 0f, 11.2f, sp)

            // 6 perimeter bolts on hex corners
            for (k in 0 until 6) {
                val a = k * (PI.toFloat() / 3f)
                fp.color = Colors.RIM_METAL
                c.drawCircle(cos(a) * 14.5f, sin(a) * 14.5f, 1.4f, fp)
            }
        }
        // 3 broad curved acoustic baffle vanes that breathe radially during animation
        val vanes = bake(-24f, -24f, 48f, 48f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.4f)
            for (k in 0 until 3) {
                c.save()
                c.rotate(k * 120f + 60f)
                val vane = Path().apply {
                    moveTo(10.5f, -5.8f)
                    quadTo(20.5f, -7.8f, 21.8f, 0f)
                    quadTo(20.5f, 7.8f, 10.5f, 5.8f)
                    quadTo(13.8f, 0f, 10.5f, -5.8f)
                    close()
                }
                fp.shader = LinearGradient(10f, -7f, 22f, 7f, Colors.PULSE_HI, Colors.PULSE_BASE, Shader.TileMode.CLAMP)
                c.drawPath(vane, fp)
                fp.shader = null
                c.drawPath(vane, sp)
                fp.color = Colors.PULSE_HI
                c.drawCircle(16.8f, 0f, 1.8f, fp)
                c.restore()
            }
        }
        val cap = bake(-12f, -12f, 24f, 24f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.4f)
            fp.shader = RadialGradient(-2.5f, -2.5f, 8.5f, intArrayOf(Colors.PULSE_HI, Colors.PULSE_MID, Colors.PULSE_DEEP), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(0f, 0f, 6.8f, fp)
            fp.shader = null
            c.drawCircle(0f, 0f, 6.8f, sp)
            fp.color = 0xFFFFFFFF.toInt()
            c.drawCircle(2.0f, -1.6f, 1.6f, fp)
        }
        return ArchetypeSprites(shadow, baseBody, vanes, cap)
    }

    // -------------------------------------------------------------------------
    // 2. ORB — Hovering Porcelain Teardrop Talon Cradle Holding Captive Sphere
    // -------------------------------------------------------------------------
    private fun buildOrb(metal: Shader): ArchetypeSprites {
        val shadow = bakeSoftShadow(20f, 15f, 0x62)
        val baseBody = bake(-26f, -22f, 54f, 44f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.4f)
            // Sleek swept porcelain teardrop carapace pointing forward (+X)
            val tail = Path().apply {
                moveTo(-22.5f, 0f)
                quadTo(-11f, -16.5f, 4.5f, -12.5f)
                quadTo(12f, -8f, 8f, 0f)
                quadTo(12f, 8f, 4.5f, 12.5f)
                quadTo(-11f, 16.5f, -22.5f, 0f)
                close()
            }
            fp.shader = LinearGradient(-20f, -14f, 10f, 14f, intArrayOf(Colors.PEARL_HI, Colors.PEARL_BASE, Colors.PEARL_DEEP), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(tail, fp)
            fp.shader = metal
            c.drawPath(tail, fp)
            fp.shader = null
            c.drawPath(tail, sp)

            // Gold filigree spine & twin swept side talons cradling the front plasma orb
            sp.color = Colors.GOLD_MID; sp.strokeWidth = 2.0f
            c.drawLine(-18f, 0f, -2f, 0f, sp)
            sp.color = Colors.OUTLINE; sp.strokeWidth = 1.35f
            for (sy in floatArrayOf(-1f, 1f)) {
                val claw = Path().apply {
                    moveTo(2f, sy * 11.2f)
                    quadTo(16f, sy * 15.5f, 22.5f, sy * 5.2f)
                    quadTo(16.5f, sy * 8.2f, 4.5f, sy * 5.8f)
                    close()
                }
                fp.shader = LinearGradient(2f, sy * 12f, 22f, sy * 6f, Colors.PEARL_HI, Colors.PEARL_DEEP, Shader.TileMode.CLAMP)
                c.drawPath(claw, fp)
                fp.shader = null
                c.drawPath(claw, sp)
            }

            // Captive deep violet recessed socket + floating inner energy orb highlight
            fp.color = Colors.ORB_DEEP
            c.drawCircle(11.5f, 0f, 7.6f, fp)
            fp.shader = RadialGradient(9.2f, -2.2f, 7.2f, intArrayOf(Colors.ORB_HI, Colors.ORB_MID, Colors.ORB_DEEP), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(11.5f, 0f, 6.8f, fp)
            fp.shader = null
            sp.color = Colors.GOLD_MID; sp.strokeWidth = 1.2f
            c.drawCircle(11.5f, 0f, 7.2f, sp)

            // Dark sensor cowl behind orb
            fp.color = Colors.DARK_METAL
            c.drawCircle(-4.5f, 0f, 5.8f, fp)
            fp.color = Colors.ORB_MID
            c.drawCircle(-3.0f, 0f, 2.5f, fp)
        }
        // Rotating orbital ring with 2 tiny violet moonlets
        val ring = bake(-18f, -18f, 36f, 36f) { c ->
            val sp = strokePaint(1.5f, Colors.GOLD_MID)
            c.drawCircle(0f, 0f, 13.8f, sp)
            val fp = fillPaint()
            fp.color = Colors.ORB_MID; c.drawCircle(13.8f, 0f, 2.6f, fp)
            fp.color = Colors.ORB_HI; c.drawCircle(13.8f, 0f, 1.3f, fp)
            fp.color = Colors.ORB_MID; c.drawCircle(-13.8f, 0f, 2.2f, fp)
        }
        return ArchetypeSprites(shadow, baseBody, ring, null)
    }

    // -------------------------------------------------------------------------
    // 3. SPARK — Triangular Carbon Strider + Oversized Twin Copper Tesla Coils
    // -------------------------------------------------------------------------
    private fun buildSpark(metal: Shader): ArchetypeSprites {
        val shadow = bakeSoftShadow(22f, 19f)
        val baseBody = bake(-22f, -24f, 48f, 48f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.4f)
            // Rear stabilizer fins & heavy carbon delta hull
            val hull = Path().apply {
                moveTo(15f, 0f)
                lineTo(-10f, -14.5f)
                lineTo(-16.5f, -7.5f)
                lineTo(-11.5f, 0f)
                lineTo(-16.5f, 7.5f)
                lineTo(-10f, 14.5f)
                close()
            }
            fp.shader = LinearGradient(-16f, -14f, 14f, 14f, intArrayOf(Colors.HI_METAL, Colors.DARK_METAL, 0xFF0E1218.toInt()), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(hull, fp)
            fp.shader = metal
            c.drawPath(hull, fp)
            fp.shader = null
            c.drawPath(hull, sp)

            // Twin oversized protruding copper Tesla coil barrels extending forward (+X)
            for (sy in floatArrayOf(-1f, 1f)) {
                val py = sy * 14.2f
                val barrel = RectF(-9.5f, py - 5.2f, 18.5f, py + 5.2f)
                fp.shader = LinearGradient(-9f, py - 5f, 18f, py + 5f, intArrayOf(Colors.COPPER_HI, Colors.COPPER_BASE, Colors.COPPER_DEEP), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                c.drawRoundRect(barrel, 3.8f, 3.8f, fp)
                fp.shader = null
                c.drawRoundRect(barrel, 3.8f, 3.8f, sp)
                // Wrapped copper coil ribs
                for (rx in floatArrayOf(-5f, -0.5f, 4f, 8.5f, 13f)) {
                    fp.color = if ((rx.toInt() % 2) == 0) Colors.SPARK_MID else Colors.DARK_METAL
                    c.drawRect(rx, py - 5.1f, rx + 2.0f, py + 5.1f, fp)
                }
                // Glowing cyan emitter sphere on barrel tip
                fp.color = Colors.SPARK_MID
                c.drawCircle(20.5f, py, 3.6f, fp)
                fp.color = Colors.SPARK_HI
                c.drawCircle(20.5f, py, 1.8f, fp)
            }

            // Sharp cyan dorsal visor eye
            fp.color = Colors.DARK_METAL
            c.drawCircle(-2.5f, 0f, 6.2f, fp)
            fp.color = Colors.SPARK_MID
            c.drawRect(-1.5f, -4.4f, 3.2f, 4.4f, fp)
            fp.color = Colors.SPARK_HI
            c.drawRect(-0.4f, -2.8f, 2.2f, 2.8f, fp)
        }
        return ArchetypeSprites(shadow, baseBody, null, null)
    }

    // -------------------------------------------------------------------------
    // 4. GLYPH — Diamond Velvet Mantle + 4 Orbiting Brass/Indigo Rune Tablets
    // -------------------------------------------------------------------------
    private fun buildGlyph(weave: Shader, metal: Shader): ArchetypeSprites {
        val shadow = bakeSoftShadow(20f, 20f, 0x62)
        val baseBody = bake(-22f, -22f, 44f, 44f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.5f)
            // Long stepped 4-point royal diamond mantle
            val diamond = Path().apply {
                moveTo(19f, 0f)
                lineTo(0f, -18.5f)
                lineTo(-19f, 0f)
                lineTo(0f, 18.5f)
                close()
            }
            fp.shader = LinearGradient(-18f, -18f, 18f, 18f, intArrayOf(Colors.GLYPH_MID, Colors.GLYPH_BASE, Colors.GLYPH_DEEP), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(diamond, fp)
            fp.shader = weave
            c.drawPath(diamond, fp)
            fp.shader = null
            c.drawPath(diamond, sp)

            // Engraved gold border diamond
            val inner = Path().apply {
                moveTo(14f, 0f); lineTo(0f, -13.5f); lineTo(-14f, 0f); lineTo(0f, 13.5f); close()
            }
            sp.color = Colors.GOLD_MID; sp.strokeWidth = 1.6f
            c.drawPath(inner, sp)

            // Central scribe hooded crest
            val hood = Path().apply {
                moveTo(10.5f, 0f)
                quadTo(3.5f, -9.2f, -9.2f, -6.4f)
                lineTo(-12.5f, 0f)
                lineTo(-9.2f, 6.4f)
                quadTo(3.5f, 9.2f, 10.5f, 0f)
                close()
            }
            fp.shader = RadialGradient(0f, -2f, 11f, intArrayOf(Colors.GLYPH_MID, Colors.GLYPH_DEEP), null, Shader.TileMode.CLAMP)
            c.drawPath(hood, fp)
            fp.shader = metal
            c.drawPath(hood, fp)
            fp.shader = null
            sp.color = Colors.OUTLINE; sp.strokeWidth = 1.3f
            c.drawPath(hood, sp)
            fp.color = Colors.GOLD_HI
            c.drawRect(3.2f, -2.0f, 6.8f, 2.0f, fp)
        }
        // 4 detached floating rectangular brass-and-indigo rune tablets orbiting slowly
        val tablets = bake(-26f, -26f, 52f, 52f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.2f)
            for (k in 0 until 4) {
                c.save()
                c.rotate(k * 90f + 45f)
                val tab = RectF(17.5f, -4.6f, 23.2f, 4.6f)
                fp.color = Colors.GLYPH_DEEP; c.drawRoundRect(tab, 1.4f, 1.4f, fp)
                sp.color = Colors.GOLD_MID; sp.strokeWidth = 1.5f; c.drawRoundRect(tab, 1.4f, 1.4f, sp)
                fp.color = Colors.GOLD_HI; c.drawRect(19.6f, -2.2f, 21.1f, 2.2f, fp)
                c.restore()
            }
        }
        return ArchetypeSprites(shadow, baseBody, tablets, null)
    }

    // -------------------------------------------------------------------------
    // 5. MIST — Bulbous Hazmat Turtle Shell with 3 Glossy Emerald Glass Domes
    // -------------------------------------------------------------------------
    private fun buildMist(ripstop: Shader, metal: Shader): ArchetypeSprites {
        val shadow = bakeSoftShadow(22f, 21f)
        val baseBody = bake(-24f, -24f, 50f, 48f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.5f)
            // Wide oval matte-olive rubberized hazmat turtle hull
            val hull = RectF(-20.5f, -19.5f, 15.5f, 19.5f)
            fp.shader = LinearGradient(-20f, -19f, 15f, 19f, intArrayOf(Colors.RUBBER_HI, Colors.RUBBER_BASE, Colors.RUBBER_DEEP), floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP)
            c.drawRoundRect(hull, 15f, 15f, fp)
            fp.shader = ripstop
            c.drawRoundRect(hull, 15f, 15f, fp)
            fp.shader = null
            c.drawRoundRect(hull, 15f, 15f, sp)

            // Wide flared front brass diffuser bell nozzle pointing +X
            val bell = Path().apply {
                moveTo(10f, -7.2f); lineTo(22.5f, -10.8f); lineTo(24.0f, 0f); lineTo(22.5f, 10.8f); lineTo(10f, 7.2f); close()
            }
            fp.shader = LinearGradient(10f, -10f, 23f, 10f, Colors.HI_METAL, Colors.DARK_METAL, Shader.TileMode.CLAMP)
            c.drawPath(bell, fp)
            fp.shader = metal
            c.drawPath(bell, fp)
            fp.shader = null
            c.drawPath(bell, sp)
            fp.color = Colors.MIST_MID
            c.drawRect(19.5f, -8.5f, 22.2f, 8.5f, fp)

            // Twin ribbed hoses curving from back tanks toward front nozzle
            sp.color = Colors.OUTLINE; sp.strokeWidth = 4.2f
            for (sy in floatArrayOf(-1f, 1f)) {
                c.drawLine(-3f, sy * 12f, 12f, sy * 6.5f, sp)
            }
            sp.color = Colors.MIST_DEEP; sp.strokeWidth = 2.1f
            for (sy in floatArrayOf(-1f, 1f)) {
                c.drawLine(-3f, sy * 12f, 12f, sy * 6.5f, sp)
            }

            // 3 plump glossy glass emerald bio-domes arranged in a triangle on back
            val domes = arrayOf(-10.5f to -8.5f, -10.5f to 8.5f, -1.5f to 0f)
            for ((dx, dy) in domes) {
                fp.color = Colors.DARK_METAL; c.drawCircle(dx, dy, 8.0f, fp)
                fp.shader = RadialGradient(dx - 2.2f, dy - 2.2f, 7.2f, intArrayOf(Colors.MIST_HI, Colors.MIST_MID, Colors.MIST_DEEP), floatArrayOf(0f, 0.56f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(dx, dy, 6.4f, fp)
                fp.shader = null
                fp.color = 0xCCFFFFFF.toInt()
                c.drawCircle(dx - 2.0f, dy - 2.2f, 1.8f, fp)
                sp.color = Colors.OUTLINE; sp.strokeWidth = 1.25f
                c.drawCircle(dx, dy, 7.8f, sp)
            }
        }
        return ArchetypeSprites(shadow, baseBody, null, null)
    }

    // -------------------------------------------------------------------------
    // 6. BOUNCE — Round Gunmetal Gyro-Core + Spinning 4-Pad Acid Lime Bumper
    // -------------------------------------------------------------------------
    private fun buildBounce(metal: Shader): ArchetypeSprites {
        val shadow = bakeSoftShadow(20f, 20f)
        // Spinning outer ring with 4 chunky acid-lime rubberized kinetic shock pads
        val bumper = bake(-24f, -24f, 48f, 48f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.5f)
            val oct = regularPolygon(8, 19.2f, 22.5f)
            fp.shader = LinearGradient(-19f, -19f, 19f, 19f, intArrayOf(Colors.HI_METAL, Colors.MID_METAL, Colors.DARK_METAL), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(oct, fp)
            fp.shader = metal
            c.drawPath(oct, fp)
            fp.shader = null
            c.drawPath(oct, sp)

            for (k in 0 until 4) {
                c.save()
                c.rotate(k * 90f)
                val pad = RectF(13.8f, -6.4f, 21.8f, 6.4f)
                fp.shader = LinearGradient(14f, -6f, 22f, 6f, Colors.BOUNCE_HI, Colors.BOUNCE_BASE, Shader.TileMode.CLAMP)
                c.drawRoundRect(pad, 3.0f, 3.0f, fp)
                fp.shader = null
                c.drawRoundRect(pad, 3.0f, 3.0f, sp)
                c.restore()
            }
        }
        // Stationary gleaming inner gyro-sphere turret
        val core = bake(-14f, -14f, 28f, 28f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.4f)
            fp.shader = RadialGradient(-3f, -3f, 12f, intArrayOf(Colors.RIM_METAL, Colors.DARK_METAL), null, Shader.TileMode.CLAMP)
            c.drawCircle(0f, 0f, 11.4f, fp)
            fp.shader = null
            c.drawCircle(0f, 0f, 11.4f, sp)
            fp.color = Colors.BOUNCE_MID
            c.drawCircle(0f, 0f, 5.8f, fp)
            fp.color = Colors.BOUNCE_HI
            c.drawCircle(2.0f, -1.6f, 2.2f, fp)
            // Forward directional notch arrow
            fp.color = Colors.BOUNCE_HI
            c.drawRect(6.5f, -2.0f, 10.6f, 2.0f, fp)
        }
        return ArchetypeSprites(shadow, core, bumper, null)
    }

    // -------------------------------------------------------------------------
    // 7. ARC — Wide Twin Swept Chrome Crescent Scythe-Wings + Sleek Duelist
    // -------------------------------------------------------------------------
    private fun buildArc(metal: Shader): ArchetypeSprites {
        val shadow = bakeSoftShadow(19f, 24f)
        // Dynamic wide curved twin blade wings spanning tall vertically (-Y to +Y)
        val wings = bake(-20f, -30f, 44f, 60f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.4f)
            for (sy in floatArrayOf(-1f, 1f)) {
                val blade = Path().apply {
                    moveTo(-4f, sy * 7f)
                    quadTo(10f, sy * 15f, 18.5f, sy * 25.5f)
                    quadTo(4f, sy * 27.5f, -7.5f, sy * 18f)
                    quadTo(-11f, sy * 12f, -4f, sy * 7f)
                    close()
                }
                fp.shader = LinearGradient(-8f, sy * 10f, 18f, sy * 26f, intArrayOf(Colors.ARC_ICE, Colors.ARC_MID, Colors.ARC_DEEP), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
                c.drawPath(blade, fp)
                fp.shader = metal
                c.drawPath(blade, fp)
                fp.shader = null
                c.drawPath(blade, sp)
                // Razor leading edge glint
                sp.color = Colors.ARC_ICE; sp.strokeWidth = 1.6f
                c.drawLine(0f, sy * 11f, 16.5f, sy * 24.5f, sp)
                sp.color = Colors.OUTLINE; sp.strokeWidth = 1.4f
            }
        }
        val body = bake(-18f, -16f, 38f, 32f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.4f)
            // Sleek elongated arrow torso + angular cobalt helm
            val arrow = Path().apply {
                moveTo(15.5f, 0f)
                lineTo(-4f, -10.5f)
                lineTo(-14.5f, -4.5f)
                lineTo(-10f, 0f)
                lineTo(-14.5f, 4.5f)
                lineTo(-4f, 10.5f)
                close()
            }
            fp.shader = LinearGradient(-14f, -10f, 15f, 10f, intArrayOf(Colors.ARC_MID, Colors.ARC_BASE, Colors.ARC_DEEP), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawPath(arrow, fp)
            fp.shader = metal
            c.drawPath(arrow, fp)
            fp.shader = null
            c.drawPath(arrow, sp)

            // Crisp razor visor helm
            fp.color = Colors.DARK_METAL; c.drawCircle(1.0f, 0f, 6.8f, fp)
            fp.color = Colors.ARC_ICE
            c.drawArc(RectF(-1f, -5.0f, 7.2f, 5.0f), -70f, 140f, false, strokePaint(2.4f, Colors.ARC_ICE))
        }
        return ArchetypeSprites(shadow, body, wings, null)
    }

    // -------------------------------------------------------------------------
    // 8. SPLIT — 3-Pointed Faceted Amber Quartz Tri-Star Prism Construct
    // -------------------------------------------------------------------------
    private fun buildSplit(metal: Shader): ArchetypeSprites {
        val shadow = bakeSoftShadow(21f, 21f, 0x68)
        val star = bake(-26f, -26f, 52f, 52f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.5f)
            // 3 bold razor-faceted amber crystal spikes mounted on bronze hinge hubs
            for (k in 0 until 3) {
                c.save()
                c.rotate(k * 120f)
                val shard = Path().apply {
                    moveTo(23.5f, 0f)
                    lineTo(4.0f, -8.8f)
                    lineTo(-5.0f, 0f)
                    lineTo(4.0f, 8.8f)
                    close()
                }
                fp.shader = LinearGradient(23f, -4f, -4f, 8f, intArrayOf(Colors.SPLIT_HI, Colors.SPLIT_MID, Colors.SPLIT_DEEP), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
                c.drawPath(shard, fp)
                fp.shader = null
                c.drawPath(shard, sp)
                // Inner bright bevel facet line
                sp.color = Colors.SPLIT_HI; sp.strokeWidth = 1.2f
                c.drawLine(21.0f, 0f, 3.5f, -4.5f, sp)
                c.drawLine(21.0f, 0f, 3.5f, 0f, sp)
                sp.color = Colors.OUTLINE; sp.strokeWidth = 1.4f
                c.restore()
            }
            // Central bronze hub + incandescent white-gold prism core
            val hex = regularPolygon(6, 9.2f, 30f)
            fp.shader = LinearGradient(-9f, -9f, 9f, 9f, Colors.BRONZE_MID, Colors.BRONZE_DEEP, Shader.TileMode.CLAMP)
            c.drawPath(hex, fp)
            fp.shader = metal
            c.drawPath(hex, fp)
            fp.shader = null
            c.drawPath(hex, sp)
            fp.color = Colors.SPLIT_HI
            c.drawCircle(0f, 0f, 4.4f, fp)
            fp.color = 0xFFFFFFFF.toInt()
            c.drawCircle(0f, 0f, 2.2f, fp)
        }
        return ArchetypeSprites(shadow, star, null, null)
    }

    // -------------------------------------------------------------------------
    // 9. WISP — Delicate Moth-Winged Rose-Pearl Lantern Sprite
    // -------------------------------------------------------------------------
    private fun buildWisp(weave: Shader): ArchetypeSprites {
        val shadow = bakeSoftShadow(16f, 18f, 0x4E)
        // Translucent scalloped silk butterfly/moth wings that flutter rapidly
        val wings = bake(-24f, -26f, 44f, 52f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.1f, Colors.WISP_DEEP)
            for (sy in floatArrayOf(-1f, 1f)) {
                val upper = Path().apply {
                    moveTo(3f, sy * 3f)
                    quadTo(4f, sy * 23f, -13f, sy * 22f)
                    quadTo(-19f, sy * 15f, -5f, sy * 4f)
                    close()
                }
                fp.shader = LinearGradient(2f, sy * 4f, -16f, sy * 22f, intArrayOf(Colors.WISP_HI, Colors.WISP_SILK, Colors.WISP_MID), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                fp.alpha = 215
                c.drawPath(upper, fp)
                fp.shader = weave; fp.alpha = 90
                c.drawPath(upper, fp)
                fp.shader = null; fp.alpha = 255
                c.drawPath(upper, sp)
                // Decorative luminous eye-spot on each wing
                fp.color = Colors.WISP_HI
                c.drawCircle(-7.5f, sy * 14.5f, 2.4f, fp)
            }
        }
        val lantern = bake(-14f, -14f, 28f, 28f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.3f, Colors.GOLD_MID)
            fp.shader = RadialGradient(1.5f, -1.5f, 10f, intArrayOf(Colors.WISP_HI, Colors.WISP_MID, Colors.WISP_DEEP), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(0f, 0f, 8.6f, fp)
            fp.shader = null
            // Delicate golden filigree lantern cage ribs
            c.drawCircle(0f, 0f, 8.6f, sp)
            c.drawOval(RectF(-8.6f, -4.0f, 8.6f, 4.0f), sp)
            fp.color = 0xFFFFFFFF.toInt()
            c.drawCircle(2.4f, -1.2f, 2.8f, fp)
        }
        return ArchetypeSprites(shadow, lantern, wings, null)
    }

    // -------------------------------------------------------------------------
    // 10. NOVA — Colossal 6-Petal Star-Fortress Dreadnought Warden
    // -------------------------------------------------------------------------
    private fun buildNova(metal: Shader): ArchetypeSprites {
        val shadow = bakeSoftShadow(27f, 26f, 0x8A)
        // Rotating 6-petal flared obsidian heat-sink reactor crown
        val petals = bake(-30f, -30f, 60f, 60f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.6f)
            for (k in 0 until 6) {
                c.save()
                c.rotate(k * 60f)
                val petal = Path().apply {
                    moveTo(10f, -6.5f)
                    lineTo(24.5f, -8.5f)
                    lineTo(27.5f, 0f)
                    lineTo(24.5f, 8.5f)
                    lineTo(10f, 6.5f)
                    close()
                }
                fp.shader = LinearGradient(10f, -8f, 27f, 8f, intArrayOf(Colors.OBSIDIAN_HI, Colors.OBSIDIAN_BASE, Colors.OBSIDIAN_DEEP), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
                c.drawPath(petal, fp)
                fp.shader = metal
                c.drawPath(petal, fp)
                fp.shader = null
                c.drawPath(petal, sp)
                // Glowing magenta radiator vent strip on every petal
                fp.color = Colors.NOVA_MID
                c.drawRect(14.5f, -3.2f, 22.8f, 3.2f, fp)
                fp.color = Colors.NOVA_HI
                c.drawRect(16.2f, -1.3f, 21.0f, 1.3f, fp)
                c.restore()
            }
        }
        val core = bake(-18f, -18f, 36f, 36f) { c ->
            val fp = fillPaint()
            val sp = strokePaint(1.6f)
            val oct = regularPolygon(8, 15.2f, 22.5f)
            fp.shader = LinearGradient(-15f, -15f, 15f, 15f, intArrayOf(Colors.OBSIDIAN_HI, Colors.OBSIDIAN_DEEP), null, Shader.TileMode.CLAMP)
            c.drawPath(oct, fp)
            fp.shader = metal
            c.drawPath(oct, fp)
            fp.shader = null
            c.drawPath(oct, sp)
            // Blazing recessed supernova furnace heart
            fp.shader = RadialGradient(0f, 0f, 11.2f, intArrayOf(0xFFFFFFFF.toInt(), Colors.NOVA_HI, Colors.NOVA_MID, Colors.NOVA_DEEP), floatArrayOf(0f, 0.30f, 0.65f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(0f, 0f, 10.6f, fp)
            fp.shader = null
            sp.color = Colors.NOVA_HI; sp.strokeWidth = 1.4f
            c.drawCircle(0f, 0f, 10.8f, sp)
        }
        return ArchetypeSprites(shadow, core, petals, null)
    }

    private fun regularPolygon(sides: Int, radius: Float, startDeg: Float): Path {
        val path = Path()
        for (i in 0 until sides) {
            val a = ((startDeg + i * (360f / sides)) * PI / 180.0).toFloat()
            val x = cos(a) * radius
            val y = sin(a) * radius
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }
}
