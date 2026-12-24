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

/**
 * Pre-baked high-resolution (4x supersampled) pure 2D top-down sprite layers for
 * all 10 non-boss enemy archetypes scoped exclusively to Chapter 1 — Stage 1.
 *
 * Hostile Raider palette stays unmistakably distinct from the Stage 1 player operator
 * (player: charcoal/olive/warm-brown/amber goggles; enemies: crimson/rust/gunmetal/
 * slate-teal/hazard-yellow/navy-cobalt/pressurized-orange with glowing hostile visors).
 *
 * Local sprite convention: enemy faces +X, left side is -Y, right side is +Y.
 */
internal object Stage1EnemySpriteCache {

    private const val BAKE_SCALE = 4f

    object Colors {
        const val OUTLINE = 0xFF0D0E12.toInt()
        const val DARK_STEEL = 0xFF1D2228.toInt()
        const val MID_STEEL = 0xFF39424D.toInt()
        const val HI_STEEL = 0xFF677482.toInt()

        // Rifleman (Crimson / Rust Raider)
        const val RIFLE_DEEP = 0xFF471519.toInt()
        const val RIFLE_BASE = 0xFF7D2429.toInt()
        const val RIFLE_HI = 0xFFB03D3E.toInt()

        // Flanker (Burnt Terracotta / Desert Amber Raider)
        const val FLANK_DEEP = 0xFF54230E.toInt()
        const val FLANK_BASE = 0xFF9A441A.toInt()
        const val FLANK_HI = 0xFFD96F2E.toInt()

        // Heavy (Armored Gunmetal / Crimson Pauldrons)
        const val HEAVY_DEEP = 0xFF1C2022.toInt()
        const val HEAVY_BASE = 0xFF363D3E.toInt()
        const val HEAVY_HI = 0xFF5D6868.toInt()

        // Mortar (Muted Plum-Slate / Olive Artillery)
        const val MORTAR_DEEP = 0xFF28202B.toInt()
        const val MORTAR_BASE = 0xFF463B4D.toInt()
        const val MORTAR_HI = 0xFF6C5D74.toInt()

        // Sniper (Deep Slate-Teal Cloak)
        const val SNIPER_DEEP = 0xFF152930.toInt()
        const val SNIPER_BASE = 0xFF284D5B.toInt()
        const val SNIPER_HI = 0xFF45788A.toInt()

        // Pyro (Charred Russet / Safety Orange Tanks)
        const val PYRO_DEEP = 0xFF46190B.toInt()
        const val PYRO_BASE = 0xFF8C3213.toInt()
        const val PYRO_HI = 0xFFD95823.toInt()
        const val TANK_ORANGE = 0xFFEA580C.toInt()
        const val TANK_ORANGE_HI = 0xFFFB923C.toInt()

        // Bomber (Hazard Yellow / Black Sapper)
        const val BOMB_DEEP = 0xFF423206.toInt()
        const val BOMB_YELLOW = 0xFFEAB308.toInt()
        const val BOMB_YELLOW_HI = 0xFFFDE047.toInt()

        // Shield Captain (Deep Command Navy / Sky-Plasma)
        const val CAP_DEEP = 0xFF0E1D40.toInt()
        const val CAP_BASE = 0xFF1D3E82.toInt()
        const val CAP_HI = 0xFF3B66B8.toInt()

        // Rocketeer (Oxide Iron-Red Flak)
        const val ROCKET_DEEP = 0xFF3B1113.toInt()
        const val ROCKET_BASE = 0xFF6E2022.toInt()
        const val ROCKET_HI = 0xFFA43835.toInt()

        // Emissive visors & accents
        const val VISOR_RED = 0xFFFF3048.toInt()
        const val VISOR_AMBER = 0xFFFBBF24.toInt()
        const val VISOR_MAGENTA = 0xFFFF2E63.toInt()
        const val VISOR_CYAN = 0xFF7DD3FC.toInt()
        const val BRASS = 0xFFDAA94E.toInt()
    }

    data class SpriteLayer(
        val bitmap: Bitmap,
        val worldLeft: Float,
        val worldTop: Float,
        val worldWidth: Float,
        val worldHeight: Float
    )

    class EnemyModelSprites(
        val torso: SpriteLayer,
        val head: SpriteLayer,
        val backGear: SpriteLayer? = null
    )

    class Bundle(
        val shadowSoft: SpriteLayer,
        val shadowCrisp: SpriteLayer,
        val shadowDrone: SpriteLayer,
        val boot: SpriteLayer,
        val glove: SpriteLayer,
        val droneChassis: SpriteLayer,
        val models: Map<EnemyKind, EnemyModelSprites>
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
        val models = HashMap<EnemyKind, EnemyModelSprites>(10)
        models[EnemyKind.RIFLEMAN] = EnemyModelSprites(
            torso = bakeRiflemanTorso(),
            head = bakeRiflemanHead(),
            backGear = bakeCompactPack(Colors.DARK_STEEL, Colors.RIFLE_DEEP, Colors.RIFLE_HI)
        )
        models[EnemyKind.FLANKER] = EnemyModelSprites(
            torso = bakeFlankerTorso(),
            head = bakeFlankerHead(),
            backGear = bakeFlankerScarf()
        )
        models[EnemyKind.HEAVY] = EnemyModelSprites(
            torso = bakeHeavyTorso(),
            head = bakeHeavyHead(),
            backGear = bakeHeavyAmmoPack()
        )
        models[EnemyKind.MORTAR] = EnemyModelSprites(
            torso = bakeMortarTorso(),
            head = bakeMortarHead(),
            backGear = bakeMortarTubePack()
        )
        models[EnemyKind.SNIPER] = EnemyModelSprites(
            torso = bakeSniperTorso(),
            head = bakeSniperHead(),
            backGear = bakeSniperCapeTail()
        )
        models[EnemyKind.PYRO] = EnemyModelSprites(
            torso = bakePyroTorso(),
            head = bakePyroHead(),
            backGear = bakePyroFuelTanks()
        )
        models[EnemyKind.BOMBER] = EnemyModelSprites(
            torso = bakeBomberTorso(),
            head = bakeBomberHead(),
            backGear = bakeBomberSatchelPack()
        )
        models[EnemyKind.SHIELD_CAPTAIN] = EnemyModelSprites(
            torso = bakeShieldCaptainTorso(),
            head = bakeShieldCaptainHead(),
            backGear = bakeCompactPack(Colors.CAP_DEEP, Colors.CAP_BASE, Colors.VISOR_CYAN)
        )
        models[EnemyKind.ROCKETEER] = EnemyModelSprites(
            torso = bakeRocketeerTorso(),
            head = bakeRocketeerHead(),
            backGear = bakeRocketeerWarheadPack()
        )

        return Bundle(
            shadowSoft = bakeRadialShadow(radius = 27f, centerAlpha = 0x7A, midAlpha = 0x36),
            shadowCrisp = bakeRadialShadow(radius = 18.5f, centerAlpha = 0x9E, midAlpha = 0x4E),
            shadowDrone = bakeRadialShadow(radius = 19f, centerAlpha = 0x5C, midAlpha = 0x26),
            boot = bakeBoot(),
            glove = bakeGlove(),
            droneChassis = bakeDroneChassis(),
            models = models
        )
    }

    private fun makeWeaveShader(base: Int, seam: Int, speck: Int): BitmapShader {
        val sz = 16
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(base)
        val p = Paint()
        p.color = seam
        for (i in 0 until sz step 4) {
            c.drawRect(i.toFloat(), 0f, i + 1f, sz.toFloat(), p)
            c.drawRect(0f, i.toFloat(), sz.toFloat(), i + 1f, p)
        }
        p.color = speck
        c.drawRect(2f, 2f, 3f, 3f, p)
        c.drawRect(10f, 6f, 11f, 7f, p)
        c.drawRect(6f, 13f, 7f, 14f, p)
        c.drawRect(13f, 11f, 14f, 12f, p)
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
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

    private fun bakeRadialShadow(radius: Float, centerAlpha: Int, midAlpha: Int): SpriteLayer {
        val pad = radius + 2f
        return bakeLayer(-pad, -pad, pad * 2f, pad * 2f) { c ->
            val p = newFill()
            p.shader = RadialGradient(
                0f, 0f, radius,
                intArrayOf(
                    (centerAlpha shl 24) or 0x00130C06,
                    (midAlpha shl 24) or 0x001A1109,
                    0x00000000
                ),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(0f, 0f, radius, p)
        }
    }

    private fun bakeBoot(): SpriteLayer = bakeLayer(-8f, -5.5f, 16f, 11f) { c ->
        val f = newFill()
        val s = newStroke()
        f.color = 0xFF1A1715.toInt()
        c.drawRoundRect(RectF(-6.2f, -3.7f, 6.2f, 3.7f), 2.4f, 2.4f, f)
        f.color = 0xFF3E3028.toInt()
        c.drawRoundRect(RectF(-5.0f, -2.7f, 5.2f, 2.7f), 1.8f, 1.8f, f)
        f.color = 0xFF5A4538.toInt()
        c.drawRoundRect(RectF(0.6f, -2.1f, 4.4f, 1.2f), 1.1f, 1.1f, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.0f
        c.drawRoundRect(RectF(-6.2f, -3.7f, 6.2f, 3.7f), 2.4f, 2.4f, s)
    }

    private fun bakeGlove(): SpriteLayer = bakeLayer(-5.5f, -5.5f, 11f, 11f) { c ->
        val f = newFill()
        val s = newStroke()
        f.color = 0xFF28201B.toInt()
        c.drawRoundRect(RectF(-3.8f, -3.6f, 3.8f, 3.6f), 2.0f, 2.0f, f)
        f.color = 0xFF4F3E34.toInt()
        c.drawRect(-1.5f, -2.8f, 1.5f, 2.8f, f)
        f.color = 0xFF7B695E.toInt()
        for (ky in floatArrayOf(-2.0f, 0f, 2.0f)) c.drawCircle(0.6f, ky, 0.72f, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.0f
        c.drawRoundRect(RectF(-3.8f, -3.6f, 3.8f, 3.6f), 2.0f, 2.0f, s)
    }

    private fun drawShoulderTorsoBase(
        c: Canvas,
        weave: BitmapShader,
        shoulderW: Float,
        depth: Float,
        vestColor: Int,
        strapColor: Int,
        accentStripe: Int,
        heavyPauldrons: Boolean = false
    ) {
        val f = newFill()
        val s = newStroke()
        val bp = Path().apply {
            moveTo(depth * 0.85f, -shoulderW * 0.5f)
            cubicTo(depth * 1.05f, -shoulderW * 0.82f, depth * 0.6f, -shoulderW * 1.02f, -0.5f, -shoulderW)
            cubicTo(-depth * 0.65f, -shoulderW * 0.98f, -depth, -shoulderW * 0.78f, -depth * 0.95f, -shoulderW * 0.42f)
            lineTo(-depth, 0f)
            lineTo(-depth * 0.95f, shoulderW * 0.42f)
            cubicTo(-depth, shoulderW * 0.78f, -depth * 0.65f, shoulderW * 0.98f, -0.5f, shoulderW)
            cubicTo(depth * 0.6f, shoulderW * 1.02f, depth * 1.05f, shoulderW * 0.82f, depth * 0.85f, shoulderW * 0.5f)
            cubicTo(depth * 1.08f, shoulderW * 0.2f, depth * 1.08f, -shoulderW * 0.2f, depth * 0.85f, -shoulderW * 0.5f)
            close()
        }
        f.shader = weave
        c.drawPath(bp, f)
        f.shader = null

        // Subtle volumetric NW highlight / SE shade
        f.shader = RadialGradient(
            2f, -shoulderW * 0.25f, shoulderW * 1.25f,
            intArrayOf(0x36FFFFFF, 0x00000000, 0x6A08090C),
            floatArrayOf(0f, 0.54f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(bp, f)
        f.shader = null

        // Tactical vest / chest rig plate
        val vest = RectF(-depth * 0.68f, -shoulderW * 0.58f, depth * 0.78f, shoulderW * 0.58f)
        f.color = vestColor
        c.drawRoundRect(vest, 4.0f, 4.0f, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.0f
        c.drawRoundRect(vest, 4.0f, 4.0f, s)

        // Subtle shoulder harness straps
        for (sy in floatArrayOf(-shoulderW * 0.40f, shoulderW * 0.40f)) {
            f.color = strapColor
            c.drawRoundRect(RectF(-depth * 0.76f, sy - 1.6f, depth * 0.76f, sy + 1.6f), 0.8f, 0.8f, f)
            f.color = accentStripe
            c.drawRect(-2.5f, sy - 1.1f, 3.2f, sy + 1.1f, f)
        }

        if (heavyPauldrons) {
            for (sign in floatArrayOf(-1f, 1f)) {
                val py = if (sign < 0f) -shoulderW * 1.04f else shoulderW * 0.44f
                val pr = RectF(-8.6f, py, 8.6f, py + shoulderW * 0.60f)
                f.color = Colors.HEAVY_BASE
                c.drawRoundRect(pr, 3.2f, 3.2f, f)
                f.color = accentStripe
                c.drawRect(-6.8f, py + shoulderW * 0.22f, 6.8f, py + shoulderW * 0.36f, f)
                f.color = Colors.HI_STEEL
                c.drawCircle(-5.4f, py + 2.2f, 0.9f, f)
                c.drawCircle(5.4f, py + 2.2f, 0.9f, f)
                s.color = Colors.OUTLINE
                s.strokeWidth = 1.2f
                c.drawRoundRect(pr, 3.2f, 3.2f, s)
            }
        }

        // Clean dark silhouette contour
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.5f
        c.drawPath(bp, s)

        // Ambient occlusion directly under helmet
        f.shader = RadialGradient(
            0f, 0f, 9.8f,
            intArrayOf(0x8808090C.toInt(), 0x3008090C, 0x00000000),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(0f, 0f, 9.8f, f)
    }

    private fun drawHelmetDome(
        c: Canvas,
        shellDark: Int,
        shellBase: Int,
        shellHi: Int,
        visorColor: Int,
        radiusX: Float = 9.4f,
        radiusY: Float = 8.6f,
        visorSweep: Float = 88f,
        hasBrim: Boolean = false,
        stripeColor: Int = 0
    ) {
        val f = newFill()
        val s = newStroke()
        if (hasBrim) {
            val brim = Path().apply {
                moveTo(radiusX * 0.65f, -radiusY * 0.72f)
                cubicTo(radiusX * 1.28f, -radiusY * 0.56f, radiusX * 1.44f, -2.5f, radiusX * 1.46f, 0f)
                cubicTo(radiusX * 1.44f, 2.5f, radiusX * 1.28f, radiusY * 0.56f, radiusX * 0.65f, radiusY * 0.72f)
                close()
            }
            f.color = shellDark
            c.drawPath(brim, f)
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.1f
            c.drawPath(brim, s)
        }
        val dome = RectF(-radiusX, -radiusY, radiusX, radiusY)
        f.shader = RadialGradient(
            radiusX * 0.15f, -radiusY * 0.3f, radiusX * 1.4f,
            intArrayOf(shellHi, shellBase, shellDark),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawOval(dome, f)
        f.shader = null

        if (stripeColor != 0) {
            c.save()
            val clip = Path().apply { addOval(dome, Path.Direction.CW) }
            c.clipPath(clip)
            f.color = stripeColor
            c.drawRect(-radiusX, -2.2f, radiusX * 0.65f, 2.2f, f)
            c.restore()
        }

        // Bold emissive hostile visor slit facing +X (instant threat direction cue)
        val visorRect = RectF(-radiusX * 0.38f, -radiusY * 0.68f, radiusX * 0.96f, radiusY * 0.68f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 4.0f
        c.drawArc(visorRect, -visorSweep * 0.5f, visorSweep, false, s)
        s.color = visorColor
        s.strokeWidth = 2.4f
        c.drawArc(visorRect, -visorSweep * 0.46f, visorSweep * 0.92f, false, s)
        s.color = 0xAAFFFFFF.toInt()
        s.strokeWidth = 0.8f
        c.drawArc(visorRect, -visorSweep * 0.36f, visorSweep * 0.36f, false, s)

        // Helmet contour
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.3f
        c.drawOval(dome, s)
    }

    private fun bakeCompactPack(dark: Int, base: Int, tabColor: Int): SpriteLayer =
        bakeLayer(-18f, -12f, 18f, 24f) { c ->
            val f = newFill()
            val s = newStroke()
            val r = RectF(-15.5f, -8.5f, -5.5f, 8.5f)
            f.color = base
            c.drawRoundRect(r, 2.5f, 2.5f, f)
            f.color = dark
            c.drawRoundRect(RectF(-14.2f, -6.5f, -6.8f, 6.5f), 1.6f, 1.6f, f)
            f.color = tabColor
            c.drawRect(-12.8f, -2.5f, -8.5f, 2.5f, f)
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.2f
            c.drawRoundRect(r, 2.5f, 2.5f, s)
        }

    // 1. RIFLEMAN
    private fun bakeRiflemanTorso(): SpriteLayer = bakeLayer(-16f, -22f, 32f, 44f) { c ->
        val weave = makeWeaveShader(Colors.RIFLE_BASE, 0x3828090B, 0x24FF9E9E)
        drawShoulderTorsoBase(c, weave, shoulderW = 16.5f, depth = 9.5f, vestColor = Colors.DARK_STEEL, strapColor = 0xFF47362A.toInt(), accentStripe = Colors.BRASS)
        // Chest ammo pouches
        val f = newFill()
        f.color = 0xFF5A2524.toInt()
        for (py in floatArrayOf(-5.6f, -1.6f, 2.4f)) c.drawRoundRect(RectF(4.2f, py, 8.6f, py + 3.2f), 0.7f, 0.7f, f)
    }

    private fun bakeRiflemanHead(): SpriteLayer = bakeLayer(-14f, -13f, 28f, 26f) { c ->
        drawHelmetDome(c, 0xFF1A1415.toInt(), 0xFF332626.toInt(), 0xFF564444.toInt(), Colors.VISOR_RED, hasBrim = true, stripeColor = Colors.RIFLE_HI)
    }

    // 2. FLANKER (swept delta shoulders + fluttering scarf)
    private fun bakeFlankerTorso(): SpriteLayer = bakeLayer(-18f, -24f, 36f, 48f) { c ->
        val f = newFill()
        val s = newStroke()
        val weave = makeWeaveShader(Colors.FLANK_BASE, 0x38321407, 0x26FFC28B)
        val swept = Path().apply {
            moveTo(11.5f, 0f)
            lineTo(3.0f, -15.5f)
            lineTo(-8.8f, -17.8f)
            lineTo(-5.8f, 0f)
            lineTo(-8.8f, 17.8f)
            lineTo(3.0f, 15.5f)
            close()
        }
        f.shader = weave
        c.drawPath(swept, f)
        f.shader = null
        // Bright desert orange-amber shoulder stripes
        f.color = Colors.FLANK_HI
        c.drawLine(4.5f, -12f, -5.5f, -15.5f, s.apply { color = Colors.FLANK_HI; strokeWidth = 3.2f })
        c.drawLine(4.5f, 12f, -5.5f, 15.5f, s)
        // Crossed chest rig
        f.color = Colors.DARK_STEEL
        c.drawRoundRect(RectF(-4.5f, -7.5f, 6.2f, 7.5f), 2.5f, 2.5f, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.4f
        c.drawPath(swept, s)
    }

    private fun bakeFlankerScarf(): SpriteLayer = bakeLayer(-22f, -12f, 22f, 24f) { c ->
        val f = newFill()
        val s = newStroke()
        val p = Path().apply {
            moveTo(-3f, -5.5f)
            lineTo(-19.5f, -8.8f)
            lineTo(-15.5f, -1.2f)
            lineTo(-18.5f, 5.2f)
            lineTo(-3f, 5.5f)
            close()
        }
        f.color = Colors.FLANK_HI
        c.drawPath(p, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.1f
        c.drawPath(p, s)
    }

    private fun bakeFlankerHead(): SpriteLayer = bakeLayer(-13f, -12f, 26f, 24f) { c ->
        drawHelmetDome(c, 0xFF281810.toInt(), 0xFF472B1C.toInt(), 0xFF704832.toInt(), Colors.VISOR_AMBER, radiusX = 8.4f, radiusY = 7.8f, visorSweep = 104f)
    }

    // 3. HEAVY (imposing armored juggernaut)
    private fun bakeHeavyTorso(): SpriteLayer = bakeLayer(-18f, -26f, 36f, 52f) { c ->
        val weave = makeWeaveShader(Colors.HEAVY_BASE, 0x44101315, 0x249EB0B0)
        drawShoulderTorsoBase(c, weave, shoulderW = 19.5f, depth = 11.8f, vestColor = Colors.DARK_STEEL, strapColor = Colors.HEAVY_DEEP, accentStripe = Colors.RIFLE_HI, heavyPauldrons = true)
    }

    private fun bakeHeavyAmmoPack(): SpriteLayer = bakeLayer(-20f, -14f, 18f, 28f) { c ->
        val f = newFill()
        val s = newStroke()
        val r = RectF(-17.8f, -11.5f, -6.5f, 11.5f)
        f.color = Colors.HEAVY_DEEP
        c.drawRoundRect(r, 3.0f, 3.0f, f)
        f.color = Colors.BRASS
        for (y in -8..8 step 4) c.drawRect(-15.5f, y - 1.1f, -9.2f, y + 1.1f, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.3f
        c.drawRoundRect(r, 3.0f, 3.0f, s)
    }

    private fun bakeHeavyHead(): SpriteLayer = bakeLayer(-14f, -14f, 28f, 28f) { c ->
        drawHelmetDome(c, 0xFF171A1D.toInt(), 0xFF33393D.toInt(), 0xFF5D676E.toInt(), Colors.VISOR_RED, radiusX = 10.6f, radiusY = 10.0f, visorSweep = 78f, stripeColor = Colors.RIFLE_HI)
    }

    // 4. MORTAR (distinctive desert artillery specialist: quilted poncho + copper-clamped tube + folded bipod + twin brass shells)
    private fun bakeMortarTorso(): SpriteLayer = bakeLayer(-17f, -24f, 34f, 48f) { c ->
        val weave = makeWeaveShader(Colors.MORTAR_BASE, 0x381A141E, 0x28CBB28D)
        drawShoulderTorsoBase(
            c, weave,
            shoulderW = 17.6f, depth = 10.6f,
            vestColor = 0xFF4A4332.toInt(),      // weathered olive-khaki ballistic vest
            strapColor = 0xFF2B222D.toInt(),
            accentStripe = Colors.VISOR_AMBER
        )
        val f = newFill()
        val s = newStroke()
        // Stitched quilted desert-tan shoulder pads for broad artillery crew silhouette
        for (sy in floatArrayOf(-17.8f, 10.4f)) {
            val pad = RectF(-7.5f, sy, 7.2f, sy + 7.4f)
            f.color = 0xFF6B5A42.toInt()
            c.drawRoundRect(pad, 2.8f, 2.8f, f)
            s.color = 0xFF3A3022.toInt()
            s.strokeWidth = 0.9f
            c.drawLine(-2.8f, sy + 0.8f, -2.8f, sy + 6.6f, s)
            c.drawLine(2.2f, sy + 0.8f, 2.2f, sy + 6.6f, s)
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.2f
            c.drawRoundRect(pad, 2.8f, 2.8f, s)
        }
        // Subtle brass shell loops across front chest harness
        f.color = Colors.BRASS
        for (py in floatArrayOf(-6.2f, -3.0f, 0.2f, 3.4f)) {
            c.drawRoundRect(RectF(5.2f, py, 8.6f, py + 2.0f), 0.7f, 0.7f, f)
        }
    }

    private fun bakeMortarTubePack(): SpriteLayer = bakeLayer(-28f, -18f, 26f, 36f) { c ->
        val f = newFill()
        val s = newStroke()

        // Folded olive bipod legs splayed neatly at rear corners for unmistakable overhead silhouette
        s.color = Colors.OUTLINE
        s.strokeWidth = 4.6f
        c.drawLine(-9.5f, -5.5f, -23.5f, -13.5f, s)
        c.drawLine(-9.5f, 2.5f, -22.5f, -2.5f, s)
        s.color = 0xFF5D6550.toInt()
        s.strokeWidth = 2.4f
        c.drawLine(-9.5f, -5.5f, -23.5f, -13.5f, s)
        c.drawLine(-9.5f, 2.5f, -22.5f, -2.5f, s)

        // Canvas side ammo satchel holding twin visible brass-tipped HE mortar shells (+Y)
        val satchel = RectF(-18.2f, 4.2f, -6.4f, 15.2f)
        f.color = 0xFF6B583E.toInt()
        c.drawRoundRect(satchel, 2.4f, 2.4f, f)
        for (sy in floatArrayOf(7.2f, 11.8f)) {
            f.color = 0xFF424B3B.toInt()
            c.drawCircle(-12.2f, sy, 2.3f, f)
            f.color = Colors.BRASS
            c.drawCircle(-12.2f, sy, 1.3f, f)
        }
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.2f
        c.drawRoundRect(satchel, 2.4f, 2.4f, s)

        // Oversized steel artillery launch tube (-Y center) with copper clamp bands & deep bore
        val tube = RectF(-22.0f, -12.6f, -5.8f, 6.2f)
        f.shader = LinearGradient(
            tube.left, tube.top, tube.left, tube.bottom,
            intArrayOf(0xFF626A5B.toInt(), 0xFF41473D.toInt(), 0xFF282D26.toInt()),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(tube, 4.2f, 4.2f, f)
        f.shader = null
        // Copper clamp bands
        f.color = 0xFFC58547.toInt()
        c.drawRect(-21.0f, -9.2f, -6.8f, -7.2f, f)
        c.drawRect(-21.0f, 0.6f, -6.8f, 2.6f, f)
        // Recessed dark steel mortar bore with highlight rim
        f.color = 0xFF101311.toInt()
        c.drawCircle(-14.2f, -3.2f, 5.6f, f)
        s.color = 0xFF9EA693.toInt()
        s.strokeWidth = 1.5f
        c.drawCircle(-14.2f, -3.2f, 5.6f, s)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.4f
        c.drawRoundRect(tube, 4.2f, 4.2f, s)
    }

    private fun bakeMortarHead(): SpriteLayer = bakeLayer(-15f, -15f, 30f, 30f) { c ->
        val f = newFill()
        val s = newStroke()
        // Stitched desert artillery boonie / kevlar helmet brim ring
        val brim = RectF(-12.2f, -11.8f, 12.2f, 11.8f)
        f.color = 0xFF564937.toInt()
        c.drawOval(brim, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.2f
        c.drawOval(brim, s)

        drawHelmetDome(c, Colors.MORTAR_DEEP, 0xFF473D52.toInt(), 0xFF746584.toInt(), Colors.VISOR_AMBER, radiusX = 9.2f, radiusY = 8.8f, visorSweep = 76f)

        // Twin brass-rimmed rangefinder binocular lenses facing +X
        for (gy in floatArrayOf(-3.2f, 3.2f)) {
            f.color = 0xFF2B241E.toInt()
            c.drawCircle(7.4f, gy, 2.6f, f)
            f.color = Colors.VISOR_AMBER
            c.drawCircle(8.0f, gy, 1.4f, f)
        }
        // Ear-muff radio comms cup & whip stub
        f.color = Colors.DARK_STEEL
        c.drawRoundRect(RectF(-3.2f, -10.8f, 2.8f, -7.8f), 1.2f, 1.2f, f)
        f.color = Colors.VISOR_AMBER
        c.drawCircle(-1.2f, -9.3f, 0.9f, f)
    }

    // 5. SNIPER (draped slate-teal ghillie cloak + magenta optic eye)
    private fun bakeSniperTorso(): SpriteLayer = bakeLayer(-16f, -22f, 32f, 44f) { c ->
        val weave = makeWeaveShader(Colors.SNIPER_BASE, 0x3A0E1B20, 0x267AB8CC)
        drawShoulderTorsoBase(c, weave, shoulderW = 15.8f, depth = 9.6f, vestColor = Colors.SNIPER_DEEP, strapColor = 0xFF3C4D52.toInt(), accentStripe = Colors.VISOR_MAGENTA)
    }

    private fun bakeSniperCapeTail(): SpriteLayer = bakeLayer(-24f, -16f, 22f, 32f) { c ->
        val f = newFill()
        val s = newStroke()
        val cape = Path().apply {
            moveTo(-2f, -12.5f)
            lineTo(-19.5f, -11.5f)
            lineTo(-15.5f, -5.5f)
            lineTo(-22.5f, -1.5f)
            lineTo(-17.0f, 4.5f)
            lineTo(-21.0f, 10.5f)
            lineTo(-2f, 12.5f)
            close()
        }
        f.color = Colors.SNIPER_BASE
        c.drawPath(cape, f)
        f.color = Colors.SNIPER_HI
        c.drawRect(-14.5f, -7.2f, -5.5f, -4.5f, f)
        c.drawRect(-15.5f, 3.8f, -6.5f, 6.4f, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.2f
        c.drawPath(cape, s)
    }

    private fun bakeSniperHead(): SpriteLayer = bakeLayer(-13f, -13f, 26f, 26f) { c ->
        drawHelmetDome(c, Colors.SNIPER_DEEP, Colors.SNIPER_BASE, Colors.SNIPER_HI, Colors.VISOR_MAGENTA, radiusX = 9.4f, radiusY = 8.4f, visorSweep = 56f, hasBrim = true)
    }

    // 6. PYRO (charred russet suit + twin orange fuel tanks)
    private fun bakePyroTorso(): SpriteLayer = bakeLayer(-16f, -23f, 32f, 46f) { c ->
        val weave = makeWeaveShader(Colors.PYRO_BASE, 0x3A2E0F05, 0x26FFA977)
        drawShoulderTorsoBase(c, weave, shoulderW = 17.5f, depth = 10.2f, vestColor = Colors.PYRO_DEEP, strapColor = 0xFF332620.toInt(), accentStripe = Colors.TANK_ORANGE_HI)
    }

    private fun bakePyroFuelTanks(): SpriteLayer = bakeLayer(-22f, -15f, 19f, 30f) { c ->
        val f = newFill()
        val s = newStroke()
        for (ty in floatArrayOf(-11.2f, 2.2f)) {
            val tank = RectF(-19.2f, ty, -6.2f, ty + 9.0f)
            f.shader = LinearGradient(
                tank.left, tank.top, tank.left, tank.bottom,
                intArrayOf(Colors.TANK_ORANGE_HI, Colors.TANK_ORANGE, 0xFF9A3412.toInt()),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRoundRect(tank, 4.2f, 4.2f, f)
            f.shader = null
            f.color = 0xFFFFEDD5.toInt()
            c.drawRect(-14.6f, ty + 0.8f, -11.4f, ty + 8.2f, f)
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.25f
            c.drawRoundRect(tank, 4.2f, 4.2f, s)
        }
    }

    private fun bakePyroHead(): SpriteLayer = bakeLayer(-13f, -13f, 26f, 26f) { c ->
        drawHelmetDome(c, 0xFF281712.toInt(), 0xFF472C24.toInt(), 0xFF724B3E.toInt(), Colors.VISOR_AMBER, radiusX = 9.5f, radiusY = 9.0f, visorSweep = 104f)
    }

    // 7. BOMBER (hazard yellow-black chevron sapper)
    private fun bakeBomberTorso(): SpriteLayer = bakeLayer(-16f, -22f, 32f, 44f) { c ->
        val weave = makeWeaveShader(Colors.BOMB_YELLOW, 0x30291D00, 0x28FFF7AE)
        drawShoulderTorsoBase(c, weave, shoulderW = 16.0f, depth = 9.4f, vestColor = 0xFF1A1A1E.toInt(), strapColor = Colors.BOMB_DEEP, accentStripe = Colors.BOMB_YELLOW_HI)
    }

    private fun bakeBomberSatchelPack(): SpriteLayer = bakeLayer(-18f, -11f, 16f, 22f) { c ->
        val f = newFill()
        val s = newStroke()
        val pack = RectF(-15.2f, -8.2f, -5.5f, 8.2f)
        f.color = 0xFF242429.toInt()
        c.drawRoundRect(pack, 2.6f, 2.6f, f)
        f.color = Colors.BOMB_YELLOW
        c.drawRect(-13.8f, -6.2f, -7.2f, -3.4f, f)
        c.drawRect(-13.8f, 3.4f, -7.2f, 6.2f, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.2f
        c.drawRoundRect(pack, 2.6f, 2.6f, s)
    }

    private fun bakeBomberHead(): SpriteLayer = bakeLayer(-13f, -13f, 26f, 26f) { c ->
        drawHelmetDome(c, 0xFF18181B.toInt(), 0xFF2F2F35.toInt(), 0xFF52525B.toInt(), Colors.VISOR_RED, radiusX = 8.6f, radiusY = 8.2f, visorSweep = 72f, stripeColor = Colors.BOMB_YELLOW)
    }

    // 8. SHIELD CAPTAIN (deep navy heavy command armor)
    private fun bakeShieldCaptainTorso(): SpriteLayer = bakeLayer(-18f, -25f, 36f, 50f) { c ->
        val weave = makeWeaveShader(Colors.CAP_BASE, 0x3808142E, 0x2689B4FA)
        drawShoulderTorsoBase(c, weave, shoulderW = 18.8f, depth = 11.2f, vestColor = Colors.CAP_DEEP, strapColor = 0xFF334155.toInt(), accentStripe = Colors.BRASS, heavyPauldrons = true)
    }

    private fun bakeShieldCaptainHead(): SpriteLayer = bakeLayer(-14f, -14f, 28f, 28f) { c ->
        drawHelmetDome(c, Colors.CAP_DEEP, 0xFF1E293B.toInt(), 0xFF475569.toInt(), Colors.VISOR_CYAN, radiusX = 10.0f, radiusY = 9.4f, visorSweep = 92f, hasBrim = true, stripeColor = Colors.BRASS)
    }

    // 9. ROCKETEER (oxide red flak vest + rear spare warheads)
    private fun bakeRocketeerTorso(): SpriteLayer = bakeLayer(-16f, -23f, 32f, 46f) { c ->
        val weave = makeWeaveShader(Colors.ROCKET_BASE, 0x38200809, 0x26ED8E8A)
        drawShoulderTorsoBase(c, weave, shoulderW = 17.6f, depth = 10.4f, vestColor = Colors.ROCKET_DEEP, strapColor = 0xFF47362A.toInt(), accentStripe = Colors.VISOR_AMBER)
    }

    private fun bakeRocketeerWarheadPack(): SpriteLayer = bakeLayer(-22f, -14f, 19f, 28f) { c ->
        val f = newFill()
        val s = newStroke()
        val r = RectF(-17.8f, -10.8f, -6.2f, 10.8f)
        f.color = 0xFF2E2C29.toInt()
        c.drawRoundRect(r, 2.8f, 2.8f, f)
        for (wy in floatArrayOf(-5.2f, 5.2f)) {
            f.color = 0xFF536143.toInt()
            c.drawRoundRect(RectF(-16.2f, wy - 3.0f, -7.8f, wy + 3.0f), 1.5f, 1.5f, f)
            f.color = Colors.VISOR_AMBER
            c.drawRect(-12.5f, wy - 2.6f, -10.0f, wy + 2.6f, f)
        }
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.2f
        c.drawRoundRect(r, 2.8f, 2.8f, s)
    }

    private fun bakeRocketeerHead(): SpriteLayer = bakeLayer(-13f, -13f, 26f, 26f) { c ->
        drawHelmetDome(c, 0xFF261C1A.toInt(), 0xFF42312E.toInt(), 0xFF6A524D.toInt(), Colors.VISOR_AMBER, radiusX = 9.4f, radiusY = 9.0f, hasBrim = true, stripeColor = Colors.ROCKET_HI)
    }

    // 10. DRONE armored central quad-rotor fuselage
    private fun bakeDroneChassis(): SpriteLayer = bakeLayer(-24f, -24f, 48f, 48f) { c ->
        val f = newFill()
        val s = newStroke()
        // Diagonal armored quad-rotor arms
        s.color = Colors.OUTLINE
        s.strokeWidth = 7.4f
        c.drawLine(-14f, -14f, 14f, 14f, s)
        c.drawLine(-14f, 14f, 14f, -14f, s)
        s.color = 0xFF3A4654.toInt()
        s.strokeWidth = 4.6f
        c.drawLine(-14f, -14f, 14f, 14f, s)
        c.drawLine(-14f, 14f, 14f, -14f, s)

        // Octagonal armored central hull
        val hull = Path().apply {
            moveTo(11f, -5f)
            lineTo(5f, -11f)
            lineTo(-5f, -11f)
            lineTo(-11f, -5f)
            lineTo(-11f, 5f)
            lineTo(-5f, 11f)
            lineTo(5f, 11f)
            lineTo(11f, 5f)
            close()
        }
        f.shader = RadialGradient(
            2f, -3f, 15f,
            intArrayOf(0xFF7B8C9E.toInt(), 0xFF424F5E.toInt(), 0xFF1F2730.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(hull, f)
        f.shader = null
        // Red hostile chevron warning stripes
        f.color = Colors.VISOR_RED
        c.drawRect(-7.5f, -1.8f, -4.0f, 1.8f, f)
        c.drawRect(4.0f, -1.8f, 7.5f, 1.8f, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.4f
        c.drawPath(hull, s)
    }
}
