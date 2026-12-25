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
import com.example.game.EnemyKind
import com.example.ui.Stage1EnemySpriteCache.EnemyModelSprites
import com.example.ui.Stage1EnemySpriteCache.SpriteLayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pre-baked 4x supersampled pure 2D overhead sprite layers for all 10 fictional
 * sci-fi enemy archetypes (`PULSE`, `ORB`, `SPARK`, `GLYPH`, `MIST`, `BOUNCE`,
 * `ARC`, `SPLIT`, `WISP`, `NOVA`).
 *
 * Matches the artistic craft of the upgraded main player operator and
 * [Stage1EnemySpriteCache]: seamless 24x24 ripstop fabric weave & brushed metal
 * shaders, layered collars for crisp head-to-shoulder separation, distinct armor
 * silhouettes, back-mounted sci-fi gear, beveled plates, seams, hardware rivets,
 * NW-to-SE directional shading, and unmistakable high-contrast color palettes.
 *
 * Local sprite convention: unit faces +X, left side is -Y, right side is +Y.
 */
internal object SciFiEnemySpriteCache {

    private const val BAKE_SCALE = 4f

    object Colors {
        const val OUTLINE = 0xFF0C0E12.toInt()
        const val DARK_STEEL = 0xFF1A2029.toInt()
        const val MID_STEEL = 0xFF394454.toInt()
        const val HI_STEEL = 0xFF728296.toInt()
        const val RIM_STEEL = 0xFFA6B6C9.toInt()

        // 1. PULSE (Astral Teal / Slate Resonator)
        const val PULSE_DEEP = 0xFF093433.toInt()
        const val PULSE_BASE = 0xFF0F766E.toInt()
        const val PULSE_MID = 0xFF14B8A6.toInt()
        const val PULSE_HI = 0xFF5EEAD4.toInt()

        // 2. ORB (Plasma Violet / Deep Plum Weaver)
        const val ORB_DEEP = 0xFF281045.toInt()
        const val ORB_BASE = 0xFF6B21A8.toInt()
        const val ORB_MID = 0xFFA855F7.toInt()
        const val ORB_HI = 0xFFE9D5FF.toInt()

        // 3. SPARK (Electric Cyan / Graphite Coil)
        const val SPARK_DEEP = 0xFF0B2F3D.toInt()
        const val SPARK_BASE = 0xFF0E7490.toInt()
        const val SPARK_MID = 0xFF06B6D4.toInt()
        const val SPARK_HI = 0xFFCFFAFE.toInt()

        // 4. GLYPH (Royal Indigo / Burnished Gold Scribe)
        const val GLYPH_DEEP = 0xFF1C1C4B.toInt()
        const val GLYPH_BASE = 0xFF4338CA.toInt()
        const val GLYPH_MID = 0xFF6366F1.toInt()
        const val GLYPH_GOLD = 0xFFFDE047.toInt()

        // 5. MIST (Emerald Jade / Forest Alchemist)
        const val MIST_DEEP = 0xFF063226.toInt()
        const val MIST_BASE = 0xFF047857.toInt()
        const val MIST_MID = 0xFF10B981.toInt()
        const val MIST_HI = 0xFFA7F3D0.toInt()

        // 6. BOUNCE (Kinetic Lime / Gunmetal Striker)
        const val BOUNCE_DEEP = 0xFF1F3609.toInt()
        const val BOUNCE_BASE = 0xFF4D7C0F.toInt()
        const val BOUNCE_MID = 0xFF84CC16.toInt()
        const val BOUNCE_HI = 0xFFECFCCB.toInt()

        // 7. ARC (Cobalt Blue / Ice-Silver Blade)
        const val ARC_DEEP = 0xFF0D204B.toInt()
        const val ARC_BASE = 0xFF1D4ED8.toInt()
        const val ARC_MID = 0xFF3B82F6.toInt()
        const val ARC_HI = 0xFFBFDBFE.toInt()

        // 8. SPLIT (Amber Prism / Bronze Faceted)
        const val SPLIT_DEEP = 0xFF452306.toInt()
        const val SPLIT_BASE = 0xFFB45309.toInt()
        const val SPLIT_MID = 0xFFF59E0B.toInt()
        const val SPLIT_HI = 0xFFFEF08A.toInt()

        // 9. WISP (Pearl Rose / Ivory Keeper)
        const val WISP_DEEP = 0xFF4A1935.toInt()
        const val WISP_BASE = 0xFFBE185D.toInt()
        const val WISP_MID = 0xFFF472B6.toInt()
        const val WISP_HI = 0xFFFFF1F2.toInt()

        // 10. NOVA (Supernova Magenta / Dark Titanium Warden)
        const val NOVA_DEEP = 0xFF3B0925.toInt()
        const val NOVA_BASE = 0xFF9D174D.toInt()
        const val NOVA_MID = 0xFFEC4899.toInt()
        const val NOVA_HI = 0xFFFDF2F8.toInt()
    }

    @Volatile
    private var cached: Map<EnemyKind, EnemyModelSprites>? = null

    fun getModels(): Map<EnemyKind, EnemyModelSprites> {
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

    fun sleeveColorFor(kind: EnemyKind): Int = when (kind) {
        EnemyKind.PULSE -> Colors.PULSE_BASE
        EnemyKind.ORB -> Colors.ORB_BASE
        EnemyKind.SPARK -> Colors.SPARK_BASE
        EnemyKind.GLYPH -> Colors.GLYPH_BASE
        EnemyKind.MIST -> Colors.MIST_BASE
        EnemyKind.BOUNCE -> Colors.BOUNCE_BASE
        EnemyKind.ARC -> Colors.ARC_BASE
        EnemyKind.SPLIT -> Colors.SPLIT_BASE
        EnemyKind.WISP -> Colors.WISP_BASE
        EnemyKind.NOVA -> Colors.NOVA_BASE
        else -> Colors.MID_STEEL
    }

    fun accentColorFor(kind: EnemyKind): Int = when (kind) {
        EnemyKind.PULSE -> Colors.PULSE_HI
        EnemyKind.ORB -> Colors.ORB_HI
        EnemyKind.SPARK -> Colors.SPARK_HI
        EnemyKind.GLYPH -> Colors.GLYPH_GOLD
        EnemyKind.MIST -> Colors.MIST_HI
        EnemyKind.BOUNCE -> Colors.BOUNCE_HI
        EnemyKind.ARC -> Colors.ARC_HI
        EnemyKind.SPLIT -> Colors.SPLIT_HI
        EnemyKind.WISP -> Colors.WISP_HI
        EnemyKind.NOVA -> Colors.NOVA_HI
        else -> Color.WHITE
    }

    private fun buildAll(): Map<EnemyKind, EnemyModelSprites> {
        val ripstopShader = makeRipstopShader()
        val brushedShader = makeBrushedMetalShader()
        return mapOf(
            EnemyKind.PULSE to buildPulse(ripstopShader, brushedShader),
            EnemyKind.ORB to buildOrb(ripstopShader, brushedShader),
            EnemyKind.SPARK to buildSpark(ripstopShader, brushedShader),
            EnemyKind.GLYPH to buildGlyph(ripstopShader, brushedShader),
            EnemyKind.MIST to buildMist(ripstopShader, brushedShader),
            EnemyKind.BOUNCE to buildBounce(ripstopShader, brushedShader),
            EnemyKind.ARC to buildArc(ripstopShader, brushedShader),
            EnemyKind.SPLIT to buildSplit(ripstopShader, brushedShader),
            EnemyKind.WISP to buildWisp(ripstopShader, brushedShader),
            EnemyKind.NOVA to buildNova(ripstopShader, brushedShader)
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

    private fun makeRipstopShader(): BitmapShader {
        val bmp = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.color = 0x16000000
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
            p.color = if ((y / 3) % 2 == 0) 0x14FFFFFF else 0x14000000
            c.drawRect(0f, y.toFloat(), 24f, y + 1.2f, p)
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun drawBaseTorso(
        c: Canvas,
        rx: Float,
        ry: Float,
        deep: Int,
        base: Int,
        mid: Int,
        hi: Int,
        trim: Int,
        ripstop: Shader,
        metal: Shader,
        angular: Boolean = false
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val path = Path()
        if (angular) {
            path.moveTo(rx * 0.72f, -ry * 0.72f)
            path.lineTo(rx * 1.02f, -ry * 0.25f)
            path.lineTo(rx * 1.02f, ry * 0.25f)
            path.lineTo(rx * 0.72f, ry * 0.72f)
            path.lineTo(-rx * 0.58f, ry * 0.96f)
            path.lineTo(-rx * 0.95f, ry * 0.56f)
            path.lineTo(-rx * 0.95f, -ry * 0.56f)
            path.lineTo(-rx * 0.58f, -ry * 0.96f)
            path.close()
        } else {
            val r = RectF(-rx, -ry, rx, ry)
            path.addRoundRect(r, rx * 0.66f, rx * 0.66f, Path.Direction.CW)
        }

        // NW -> SE directional shading across shoulders
        fill.shader = LinearGradient(-rx, -ry, rx, ry, intArrayOf(hi, mid, base, deep), floatArrayOf(0f, 0.34f, 0.70f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(path, fill)
        fill.shader = ripstop
        c.drawPath(path, fill)
        fill.shader = null

        // Outer metallic chest armor plate
        val plate = RectF(-rx * 0.62f, -ry * 0.68f, rx * 0.70f, ry * 0.68f)
        fill.shader = LinearGradient(-rx * 0.6f, -ry * 0.6f, rx * 0.7f, ry * 0.6f, intArrayOf(Colors.HI_STEEL, Colors.MID_STEEL, Colors.DARK_STEEL), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawRoundRect(plate, 3.6f, 3.6f, fill)
        fill.shader = metal
        c.drawRoundRect(plate, 3.6f, 3.6f, fill)
        fill.shader = null
        stroke.color = Colors.OUTLINE
        stroke.strokeWidth = 1.0f
        c.drawRoundRect(plate, 3.6f, 3.6f, stroke)

        // Glowing tech harness seam & shoulder trim rivets
        stroke.color = trim
        stroke.strokeWidth = 1.3f
        c.drawLine(-rx * 0.35f, -ry * 0.52f, rx * 0.42f, -ry * 0.34f, stroke)
        c.drawLine(-rx * 0.35f, ry * 0.52f, rx * 0.42f, ry * 0.34f, stroke)

        // Layered collar ring for clean head-to-shoulder separation
        fill.color = deep
        c.drawCircle(0.2f, 0f, 9.2f, fill)
        stroke.color = Colors.OUTLINE
        stroke.strokeWidth = 1.1f
        c.drawCircle(0.2f, 0f, 9.2f, stroke)

        // Outer silhouette stroke + NW rim highlight
        stroke.color = Colors.OUTLINE
        stroke.strokeWidth = 1.45f
        c.drawPath(path, stroke)
        stroke.color = 0x58FFFFFF
        stroke.strokeWidth = 0.9f
        c.drawLine(-rx * 0.55f, -ry * 0.80f, rx * 0.50f, -ry * 0.68f, stroke)
    }

    private fun drawHelmetDome(
        c: Canvas,
        r: Float,
        deep: Int,
        base: Int,
        hi: Int,
        visorColor: Int,
        crestColor: Int,
        metal: Shader,
        helmetStyle: Int
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val path = Path()
        when (helmetStyle) {
            1 -> { // Angular faceted crystal helmet (SPLIT / SPARK)
                path.moveTo(r * 1.08f, 0f)
                path.lineTo(r * 0.40f, -r * 0.95f)
                path.lineTo(-r * 0.82f, -r * 0.72f)
                path.lineTo(-r * 1.02f, 0f)
                path.lineTo(-r * 0.82f, r * 0.72f)
                path.lineTo(r * 0.40f, r * 0.95f)
                path.close()
            }
            2 -> { // Pointed swept hood (ORB / GLYPH / WISP)
                path.moveTo(r * 0.96f, 0f)
                path.quadTo(r * 0.58f, -r * 1.05f, -r * 0.55f, -r * 0.85f)
                path.lineTo(-r * 1.18f, 0f)
                path.lineTo(-r * 0.55f, r * 0.85f)
                path.quadTo(r * 0.58f, r * 1.05f, r * 0.96f, 0f)
                path.close()
            }
            else -> { // Rounded armored sci-fi dome (PULSE / MIST / BOUNCE / ARC / NOVA)
                path.addCircle(0f, 0f, r, Path.Direction.CW)
            }
        }
        fill.shader = RadialGradient(-r * 0.28f, -r * 0.28f, r * 1.5f, intArrayOf(hi, base, deep), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(path, fill)
        fill.shader = metal
        c.drawPath(path, fill)
        fill.shader = null

        // Unbroken forward glowing visor slit/arc facing +X
        val visor = RectF(r * 0.08f, -r * 0.62f, r * 0.92f, r * 0.62f)
        fill.color = Colors.OUTLINE
        c.drawArc(visor, -72f, 144f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Colors.OUTLINE; style = Paint.Style.STROKE; strokeWidth = 3.9f; strokeCap = Paint.Cap.ROUND
        })
        c.drawArc(visor, -68f, 136f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = visorColor; style = Paint.Style.STROKE; strokeWidth = 2.2f; strokeCap = Paint.Cap.ROUND
        })
        c.drawArc(visor, -42f, 44f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xEEFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 0.9f; strokeCap = Paint.Cap.ROUND
        })

        // Continuous central crest ridge
        fill.color = crestColor
        val crest = RectF(-r * 0.68f, -1.6f, r * 0.34f, 1.6f)
        c.drawRoundRect(crest, 1.2f, 1.2f, fill)

        // Crisp dark outline
        stroke.color = Colors.OUTLINE
        stroke.strokeWidth = 1.45f
        c.drawPath(path, stroke)
    }

    private fun buildPulse(ripstop: Shader, metal: Shader): EnemyModelSprites {
        val backGear = bake(-22f, -18f, 34f, 36f) { c ->
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
            st.color = Colors.OUTLINE; st.strokeWidth = 5.4f
            c.drawCircle(-9.5f, 0f, 8.2f, st)
            st.color = Colors.PULSE_MID; st.strokeWidth = 3.0f
            c.drawCircle(-9.5f, 0f, 8.2f, st)
            st.color = Colors.PULSE_HI; st.strokeWidth = 1.2f
            c.drawCircle(-9.5f, 0f, 8.2f, st)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            fill.color = Colors.DARK_STEEL
            c.drawCircle(-9.5f, 0f, 3.8f, fill)
            fill.color = Colors.PULSE_HI
            c.drawCircle(-9.5f, 0f, 2.0f, fill)
        }
        val torso = bake(-18f, -20f, 36f, 40f) { c ->
            drawBaseTorso(c, 10.6f, 15.2f, Colors.PULSE_DEEP, Colors.PULSE_BASE, Colors.PULSE_MID, Colors.PULSE_HI, Colors.PULSE_HI, ripstop, metal)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            fill.color = Colors.PULSE_HI
            c.drawCircle(-2.2f, -12.8f, 2.6f, fill)
            c.drawCircle(-2.2f, 12.8f, 2.6f, fill)
        }
        val head = bake(-14f, -14f, 28f, 28f) { c ->
            drawHelmetDome(c, 9.6f, Colors.PULSE_DEEP, Colors.PULSE_BASE, Colors.PULSE_HI, Colors.PULSE_HI, Colors.HI_STEEL, metal, 0)
        }
        return EnemyModelSprites(torso, head, backGear)
    }

    private fun buildOrb(ripstop: Shader, metal: Shader): EnemyModelSprites {
        val backGear = bake(-22f, -18f, 34f, 36f) { c ->
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
            st.color = Colors.OUTLINE; st.strokeWidth = 4.6f
            c.drawArc(RectF(-19f, -12f, -3f, 12f), 90f, 180f, false, st)
            st.color = Colors.ORB_MID; st.strokeWidth = 2.6f
            c.drawArc(RectF(-19f, -12f, -3f, 12f), 90f, 180f, false, st)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            fill.color = Colors.ORB_HI
            c.drawCircle(-13.5f, 0f, 3.0f, fill)
        }
        val torso = bake(-18f, -20f, 36f, 40f) { c ->
            drawBaseTorso(c, 10.2f, 14.8f, Colors.ORB_DEEP, Colors.ORB_BASE, Colors.ORB_MID, Colors.ORB_HI, Colors.ORB_HI, ripstop, metal)
        }
        val head = bake(-15f, -14f, 30f, 28f) { c ->
            drawHelmetDome(c, 9.8f, Colors.ORB_DEEP, Colors.ORB_BASE, Colors.ORB_HI, Colors.ORB_HI, Colors.ORB_MID, metal, 2)
        }
        return EnemyModelSprites(torso, head, backGear)
    }

    private fun buildSpark(ripstop: Shader, metal: Shader): EnemyModelSprites {
        val backGear = bake(-24f, -18f, 34f, 36f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f; color = Colors.OUTLINE }
            for (sy in floatArrayOf(-8.5f, 8.5f)) {
                val r = RectF(-16.5f, sy - 3.6f, -5.0f, sy + 3.6f)
                fill.color = Colors.DARK_STEEL; c.drawRoundRect(r, 2f, 2f, fill); c.drawRoundRect(r, 2f, 2f, st)
                fill.color = Colors.SPARK_MID; c.drawRect(-14.5f, sy - 2.6f, -12.5f, sy + 2.6f, fill)
                fill.color = Colors.SPARK_HI; c.drawRect(-10.5f, sy - 2.6f, -8.5f, sy + 2.6f, fill)
            }
        }
        val torso = bake(-18f, -20f, 36f, 40f) { c ->
            drawBaseTorso(c, 10.2f, 15.0f, Colors.SPARK_DEEP, Colors.SPARK_BASE, Colors.SPARK_MID, Colors.SPARK_HI, Colors.SPARK_HI, ripstop, metal, angular = true)
        }
        val head = bake(-15f, -14f, 30f, 28f) { c ->
            drawHelmetDome(c, 9.6f, Colors.SPARK_DEEP, Colors.SPARK_BASE, Colors.SPARK_HI, Colors.SPARK_HI, Colors.RIM_STEEL, metal, 1)
        }
        return EnemyModelSprites(torso, head, backGear)
    }

    private fun buildGlyph(ripstop: Shader, metal: Shader): EnemyModelSprites {
        val backGear = bake(-23f, -19f, 34f, 38f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f; color = Colors.OUTLINE }
            for (a in floatArrayOf(-0.9f, 0f, 0.9f)) {
                c.save()
                c.translate(-12.5f + absCos(a) * 3.5f, sin(a) * 9.5f)
                c.rotate(45f)
                val d = RectF(-3.4f, -3.4f, 3.4f, 3.4f)
                fill.color = Colors.GLYPH_BASE; c.drawRect(d, fill)
                fill.color = Colors.GLYPH_GOLD; c.drawRect(-1.4f, -1.4f, 1.4f, 1.4f, fill)
                c.drawRect(d, st)
                c.restore()
            }
        }
        val torso = bake(-18f, -20f, 36f, 40f) { c ->
            drawBaseTorso(c, 10.8f, 15.4f, Colors.GLYPH_DEEP, Colors.GLYPH_BASE, Colors.GLYPH_MID, Colors.GLYPH_GOLD, Colors.GLYPH_GOLD, ripstop, metal)
        }
        val head = bake(-15f, -14f, 30f, 28f) { c ->
            drawHelmetDome(c, 9.8f, Colors.GLYPH_DEEP, Colors.GLYPH_BASE, Colors.GLYPH_MID, Colors.GLYPH_GOLD, Colors.GLYPH_GOLD, metal, 2)
        }
        return EnemyModelSprites(torso, head, backGear)
    }

    private fun buildMist(ripstop: Shader, metal: Shader): EnemyModelSprites {
        val backGear = bake(-22f, -18f, 34f, 36f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f; color = Colors.OUTLINE }
            for (sy in floatArrayOf(-7.2f, 7.2f)) {
                val tank = RectF(-16.5f, sy - 4.8f, -5.0f, sy + 4.8f)
                fill.color = Colors.DARK_STEEL; c.drawRoundRect(tank, 3.8f, 3.8f, fill)
                val glass = RectF(-14.6f, sy - 3.2f, -7.2f, sy + 3.2f)
                fill.color = Colors.MIST_MID; c.drawRoundRect(glass, 2.4f, 2.4f, fill)
                fill.color = Colors.MIST_HI; c.drawRect(-13.6f, sy - 2.2f, -9.0f, sy - 0.8f, fill)
                c.drawRoundRect(tank, 3.8f, 3.8f, st)
            }
        }
        val torso = bake(-18f, -21f, 36f, 42f) { c ->
            drawBaseTorso(c, 11.0f, 15.8f, Colors.MIST_DEEP, Colors.MIST_BASE, Colors.MIST_MID, Colors.MIST_HI, Colors.MIST_HI, ripstop, metal)
        }
        val head = bake(-14f, -14f, 28f, 28f) { c ->
            drawHelmetDome(c, 10.0f, Colors.MIST_DEEP, Colors.MIST_BASE, Colors.MIST_HI, Colors.MIST_HI, Colors.HI_STEEL, metal, 0)
        }
        return EnemyModelSprites(torso, head, backGear)
    }

    private fun buildBounce(ripstop: Shader, metal: Shader): EnemyModelSprites {
        val backGear = bake(-22f, -18f, 34f, 36f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f; color = Colors.OUTLINE }
            fill.color = Colors.DARK_STEEL; c.drawCircle(-10.5f, 0f, 7.6f, fill); c.drawCircle(-10.5f, 0f, 7.6f, st)
            st.color = Colors.BOUNCE_MID; st.strokeWidth = 2.4f
            c.drawCircle(-10.5f, 0f, 4.6f, st)
            fill.color = Colors.BOUNCE_HI; c.drawCircle(-10.5f, 0f, 2.0f, fill)
        }
        val torso = bake(-18f, -20f, 36f, 40f) { c ->
            drawBaseTorso(c, 10.6f, 15.2f, Colors.BOUNCE_DEEP, Colors.BOUNCE_BASE, Colors.BOUNCE_MID, Colors.BOUNCE_HI, Colors.BOUNCE_HI, ripstop, metal, angular = true)
        }
        val head = bake(-14f, -14f, 28f, 28f) { c ->
            drawHelmetDome(c, 9.5f, Colors.BOUNCE_DEEP, Colors.BOUNCE_BASE, Colors.BOUNCE_HI, Colors.BOUNCE_HI, Colors.HI_STEEL, metal, 0)
        }
        return EnemyModelSprites(torso, head, backGear)
    }

    private fun buildArc(ripstop: Shader, metal: Shader): EnemyModelSprites {
        val backGear = bake(-22f, -20f, 34f, 40f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f; color = Colors.OUTLINE }
            val blade = Path().apply {
                moveTo(-6f, -14f)
                quadTo(-18f, -6f, -13f, 0f)
                quadTo(-18f, 6f, -6f, 14f)
                quadTo(-11f, 4f, -7f, 0f)
                quadTo(-11f, -4f, -6f, -14f)
                close()
            }
            fill.color = Colors.ARC_MID; c.drawPath(blade, fill)
            c.drawPath(blade, st)
            fill.color = Colors.ARC_HI; c.drawCircle(-10.5f, 0f, 2.2f, fill)
        }
        val torso = bake(-18f, -20f, 36f, 40f) { c ->
            drawBaseTorso(c, 10.4f, 15.2f, Colors.ARC_DEEP, Colors.ARC_BASE, Colors.ARC_MID, Colors.ARC_HI, Colors.ARC_HI, ripstop, metal, angular = true)
        }
        val head = bake(-14f, -14f, 28f, 28f) { c ->
            drawHelmetDome(c, 9.4f, Colors.ARC_DEEP, Colors.ARC_BASE, Colors.ARC_HI, Colors.ARC_HI, Colors.RIM_STEEL, metal, 0)
        }
        return EnemyModelSprites(torso, head, backGear)
    }

    private fun buildSplit(ripstop: Shader, metal: Shader): EnemyModelSprites {
        val backGear = bake(-23f, -19f, 34f, 38f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f; color = Colors.OUTLINE }
            val tri = Path().apply {
                moveTo(-17f, -10f)
                lineTo(-5f, 0f)
                lineTo(-17f, 10f)
                close()
            }
            fill.shader = LinearGradient(-17f, -10f, -5f, 10f, Colors.SPLIT_HI, Colors.SPLIT_BASE, Shader.TileMode.CLAMP)
            c.drawPath(tri, fill)
            fill.shader = null
            c.drawPath(tri, st)
            fill.color = Colors.SPLIT_HI
            c.drawCircle(-12.5f, 0f, 2.6f, fill)
        }
        val torso = bake(-18f, -20f, 36f, 40f) { c ->
            drawBaseTorso(c, 10.6f, 15.2f, Colors.SPLIT_DEEP, Colors.SPLIT_BASE, Colors.SPLIT_MID, Colors.SPLIT_HI, Colors.SPLIT_HI, ripstop, metal, angular = true)
        }
        val head = bake(-15f, -14f, 30f, 28f) { c ->
            drawHelmetDome(c, 9.6f, Colors.SPLIT_DEEP, Colors.SPLIT_BASE, Colors.SPLIT_HI, Colors.SPLIT_HI, Colors.SPLIT_HI, metal, 1)
        }
        return EnemyModelSprites(torso, head, backGear)
    }

    private fun buildWisp(ripstop: Shader, metal: Shader): EnemyModelSprites {
        val backGear = bake(-22f, -19f, 34f, 38f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.1f; color = Colors.OUTLINE }
            for (sy in floatArrayOf(-10.5f, 10.5f)) {
                fill.color = Colors.WISP_DEEP; c.drawCircle(-11.5f, sy, 4.4f, fill); c.drawCircle(-11.5f, sy, 4.4f, st)
                fill.color = Colors.WISP_MID; c.drawCircle(-11.5f, sy, 2.8f, fill)
                fill.color = Colors.WISP_HI; c.drawCircle(-11.5f, sy, 1.4f, fill)
            }
        }
        val torso = bake(-18f, -19f, 36f, 38f) { c ->
            drawBaseTorso(c, 9.8f, 14.4f, Colors.WISP_DEEP, Colors.WISP_BASE, Colors.WISP_MID, Colors.WISP_HI, Colors.WISP_HI, ripstop, metal)
        }
        val head = bake(-15f, -14f, 30f, 28f) { c ->
            drawHelmetDome(c, 9.2f, Colors.WISP_DEEP, Colors.WISP_BASE, Colors.WISP_HI, Colors.WISP_HI, Colors.WISP_HI, metal, 2)
        }
        return EnemyModelSprites(torso, head, backGear)
    }

    private fun buildNova(ripstop: Shader, metal: Shader): EnemyModelSprites {
        val backGear = bake(-26f, -22f, 40f, 44f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f; color = Colors.OUTLINE }
            fill.color = Colors.DARK_STEEL; c.drawCircle(-11.5f, 0f, 10.6f, fill); c.drawCircle(-11.5f, 0f, 10.6f, st)
            for (k in 0 until 6) {
                val a = k * (PI.toFloat() / 3f)
                val px = -11.5f + cos(a) * 8.2f
                val py = sin(a) * 8.2f
                fill.color = Colors.NOVA_MID; c.drawCircle(px, py, 2.1f, fill)
            }
            fill.shader = RadialGradient(-11.5f, 0f, 6.2f, intArrayOf(Colors.NOVA_HI, Colors.NOVA_MID, Colors.NOVA_DEEP), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(-11.5f, 0f, 6.2f, fill)
            fill.shader = null
        }
        val torso = bake(-21f, -23f, 42f, 46f) { c ->
            drawBaseTorso(c, 12.6f, 17.6f, Colors.NOVA_DEEP, Colors.NOVA_BASE, Colors.NOVA_MID, Colors.NOVA_HI, Colors.NOVA_HI, ripstop, metal, angular = true)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            fill.color = Colors.NOVA_HI
            c.drawCircle(-1.5f, -15.2f, 3.0f, fill)
            c.drawCircle(-1.5f, 15.2f, 3.0f, fill)
        }
        val head = bake(-15f, -15f, 30f, 30f) { c ->
            drawHelmetDome(c, 10.8f, Colors.NOVA_DEEP, Colors.NOVA_BASE, Colors.NOVA_HI, Colors.NOVA_HI, Colors.RIM_STEEL, metal, 0)
        }
        return EnemyModelSprites(torso, head, backGear)
    }

    private fun absCos(a: Float): Float = kotlin.math.abs(cos(a))
}
