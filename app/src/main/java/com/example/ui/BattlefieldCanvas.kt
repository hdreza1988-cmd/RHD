package com.example.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.game.BattlefieldTextureCache
import com.example.game.BattlefieldTextures
import com.example.game.EnemyEntity
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.PickupKind
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun BattlefieldCanvas(
    engine: GameEngine,
    renderTick: Long,
    graphicsPreset: GraphicsPreset = engine.graphicsPreset,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val textures = remember(context) {
        BattlefieldTextureCache.getOrLoad(context)
    }

    val textPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 24f
        }
    }

    Canvas(modifier = modifier.fillMaxSize().testTag("battlefield_2d_canvas")) {
        // Consume tick so Compose invalidates draw phase every frame
        if (renderTick < 0L) return@Canvas

        drawTopDownBattlefield(
            engine = engine,
            textures = textures,
            graphicsPreset = graphicsPreset,
            textPaint = textPaint
        )
    }
}

private fun DrawScope.drawTopDownBattlefield(
    engine: GameEngine,
    textures: BattlefieldTextures,
    graphicsPreset: GraphicsPreset,
    textPaint: Paint
) {
    val cw = size.width
    val ch = size.height
    if (cw <= 1f || ch <= 1f) return
    val scale = engine.worldScale.coerceAtLeast(0.1f)
    val camX = engine.cameraX + engine.shakeOffsetX
    val camY = engine.cameraY + engine.shakeOffsetY

    val halfW = cw * 0.5f / scale
    val halfH = ch * 0.5f / scale
    val viewL = camX - halfW
    val viewT = camY - halfH
    val viewR = camX + halfW
    val viewB = camY + halfH
    val theme = engine.currentStage.mapTheme

    // Dark industrial abyss outside map edges
    drawRect(color = Color(0xFF0E1115))

    withTransform({
        translate(left = cw * 0.5f, top = ch * 0.5f)
        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        translate(left = -camX, top = -camY)
    }) {
        val native = drawContext.canvas.nativeCanvas
        BattlefieldNativeRenderer.drawWorldTerrain(
            native, engine, textures, graphicsPreset, textPaint, viewL, viewT, viewR, viewB
        )
        if (graphicsPreset.showGroundDecals) {
            BattlefieldNativeRenderer.drawScorchAndCasings(
                native, engine, graphicsPreset, viewL, viewT, viewR, viewB
            )
        }
        drawMortarTelegraphs(engine)
        SciFiEffectRenderer.drawFieldsAndEffects(native, engine, graphicsPreset)
        drawSpawnFlares(engine)
        drawPickups(engine, graphicsPreset)
        drawPlayerRangeRing(engine)
        val customRenderer = StageVisualPipelineRegistry.rendererFor(engine.currentStage)
        val renderedCustomObstacles = customRenderer?.drawObstaclesLayer(
            native, textures.appContext, engine, textures, graphicsPreset, viewL, viewT, viewR, viewB
        ) == true
        if (!renderedCustomObstacles) {
            BattlefieldArchitectureNative.drawObstacles(
                native, engine.obstacles, textures, engine.worldTime, graphicsPreset, viewL, viewT, viewR, viewB
            )
        }
        customRenderer?.drawObstacleDetailsLayer(
            native, textures.appContext, engine, textures, graphicsPreset, viewL, viewT, viewR, viewB
        )
        drawAutoLockReticle(engine)
        drawEnemies(engine, graphicsPreset)
        val visualCfg = engine.currentStageVisualConfig
        if (visualCfg.useUpgradedPlayerRenderer) {
            Stage1OperatorRenderer.drawOperatorPlayer(
                canvas = native,
                engine = engine,
                deathAnimProgress = engine.deathAnimProgress,
                graphicsPreset = graphicsPreset
            )
        } else {
            drawJokerPlayer(engine, engine.deathAnimProgress)
        }
        if (visualCfg.useStylizedProjectiles) {
            Stage1ProjectileRenderer.drawStage1Projectiles(
                canvas = native,
                engine = engine,
                preset = graphicsPreset
            )
        } else {
            drawBullets(engine, graphicsPreset)
        }
        drawGrenades(engine)
        drawExplosions(engine, graphicsPreset)
        drawParticles(engine)
        drawSmokePlumes(engine)
        if (customRenderer != null) {
            customRenderer.drawContextualRoofsLayer(
                native, textures.appContext, engine, textures, graphicsPreset, viewL, viewT, viewR, viewB
            )
        } else {
            BattlefieldArchitectureNative.drawContextualRoofs(
                native, engine.mapFloorZones, theme, textures, engine, graphicsPreset, viewL, viewT, viewR, viewB
            )
        }
        val adaptive = engine.adaptiveProfile
        if (graphicsPreset.showCloudShadows && adaptive.allowCloudShadows) {
            val renderedCustomClouds = customRenderer?.drawCloudShadowsLayer(
                native, engine, graphicsPreset, viewL, viewT, viewR, viewB
            ) == true
            if (!renderedCustomClouds) {
                drawCloudShadows(engine)
            }
        }
        BattlefieldNativeRenderer.drawStage1ExplorationOverlay(
            native, engine, textPaint, viewL, viewT, viewR, viewB
        )
        drawFloatingTexts(engine, textPaint)
        val renderedCustomBorder = customRenderer?.drawWorldBorderLayer(
            native, textures.appContext, engine, textures, graphicsPreset
        ) == true
        if (!renderedCustomBorder) {
            BattlefieldNativeRenderer.drawWorldBorder(
                native,
                engine.worldWidth,
                engine.worldHeight,
                android.graphics.Color.argb(
                    0x7A,
                    (theme.accentHint.red * 255f).toInt(),
                    (theme.accentHint.green * 255f).toInt(),
                    (theme.accentHint.blue * 255f).toInt()
                )
            )
        }
    }

    // Screen-space atmospheric cinema VFX tinted per chapter
    val adaptive = engine.adaptiveProfile
    if (graphicsPreset.ambientDustCount > 0 && adaptive.allowAmbientDust) {
        drawAmbientDustAndEmbers(engine, cw, ch)
    }
    drawOffscreenEnemyChevrons(engine, cw, ch, camX, camY, scale)

    BattlefieldNativeRenderer.drawScreenAtmosphere(
        drawContext.canvas.nativeCanvas, cw, ch, engine, graphicsPreset
    )

    // Brief warm atmospheric flash on heavy explosions / tank kills
    val effectiveBloom = graphicsPreset.bloomMultiplier * adaptive.bloomScale
    val restrainedFeedback = engine.currentStageVisualConfig.useRestrainedActionFeedback
    if (graphicsPreset.showDynamicLighting && engine.explosionLightFlash > 0.01f) {
        val flashAlpha = if (restrainedFeedback) {
            (engine.explosionLightFlash * 0.11f * effectiveBloom).coerceIn(0f, 0.10f)
        } else {
            (engine.explosionLightFlash * 0.24f * effectiveBloom).coerceIn(0f, 0.34f)
        }
        drawRect(
            color = TacticalAmberBright.copy(alpha = flashAlpha)
        )
    }

    // Hit damage crimson vignette
    if (engine.damageVignette > 0.01f) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    TacticalCrimson.copy(alpha = (engine.damageVignette * 0.58f).coerceIn(0f, 0.62f))
                ),
                center = Offset(cw * 0.5f, ch * 0.5f),
                radius = maxOf(cw, ch) * 0.60f
            )
        )
    }

    // Smooth dramatic dimming near the end of the player's death sequence before Game Over
    if (engine.isPlayerDying || engine.isGameOver) {
        val fadeT = if (engine.isGameOver) 1f else (engine.deathAnimProgress * 1.15f).coerceIn(0f, 1f)
        drawRect(
            color = Color(0xFF0E080A).copy(alpha = fadeT * 0.44f)
        )
    }

    // Warm golden-emerald sunlit celebration bloom before Victory Screen enters
    if (engine.isPlayerCelebrating) {
        val vT = engine.victoryAnimProgress.coerceIn(0f, 1f)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    TacticalAmberBright.copy(alpha = 0.22f * vT),
                    TacticalEmerald.copy(alpha = 0.14f * vT),
                    Color(0xFF0B140E).copy(alpha = 0.34f * vT)
                ),
                center = Offset(cw * 0.5f, ch * 0.5f),
                radius = maxOf(cw, ch) * 0.78f
            )
        )
    }
}

// Terrain, lanes, landmarks, decals, obstacles, and contextual roofs are now rendered via BattlefieldNativeRenderer & BattlefieldArchitectureNative.

private fun DrawScope.drawAutoLockReticle(engine: GameEngine) {
    val id = engine.lockedEnemyId ?: return
    val target = engine.enemies.firstOrNull { it.id == id } ?: return
    val tx = target.x
    val ty = target.y
    val r = target.kind.radius + 14f + sin(engine.worldTime * 9f) * 2.5f

    // Soft amber lock halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(TacticalAmber.copy(alpha = 0.2f), Color.Transparent),
            center = Offset(tx, ty),
            radius = r * 1.45f
        ),
        radius = r * 1.45f,
        center = Offset(tx, ty)
    )

    // Rotating tactical corner brackets
    rotate(degrees = engine.worldTime * 42f, pivot = Offset(tx, ty)) {
        val len = 10f
        val stroke = 3f
        val col = TacticalAmberBright
        // Top-left
        drawLine(col, Offset(tx - r, ty - r + len), Offset(tx - r, ty - r), stroke)
        drawLine(col, Offset(tx - r, ty - r), Offset(tx - r + len, ty - r), stroke)
        // Top-right
        drawLine(col, Offset(tx + r - len, ty - r), Offset(tx + r, ty - r), stroke)
        drawLine(col, Offset(tx + r, ty - r), Offset(tx + r, ty - r + len), stroke)
        // Bottom-right
        drawLine(col, Offset(tx + r, ty + r - len), Offset(tx + r, ty + r), stroke)
        drawLine(col, Offset(tx + r, ty + r), Offset(tx + r - len, ty + r), stroke)
        // Bottom-left
        drawLine(col, Offset(tx - r + len, ty + r), Offset(tx - r, ty + r), stroke)
        drawLine(col, Offset(tx - r, ty + r), Offset(tx - r, ty + r - len), stroke)
    }
}

private fun DrawScope.drawMortarTelegraphs(engine: GameEngine) {
    for (m in engine.mortars) {
        val progress = (1f - m.timer / m.duration).coerceIn(0f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    TacticalCrimson.copy(alpha = 0.26f + progress * 0.22f),
                    TacticalCrimson.copy(alpha = 0.06f)
                ),
                center = Offset(m.x, m.y),
                radius = m.radius
            ),
            radius = m.radius,
            center = Offset(m.x, m.y)
        )
        drawCircle(
            color = TacticalCrimson.copy(alpha = 0.9f),
            radius = m.radius,
            center = Offset(m.x, m.y),
            style = Stroke(width = 3.5f)
        )
        drawCircle(
            color = TacticalAmberBright.copy(alpha = 0.95f),
            radius = m.radius * (1f - progress * 0.9f),
            center = Offset(m.x, m.y),
            style = Stroke(width = 3.5f)
        )
        drawLine(TacticalCrimson, Offset(m.x - 16f, m.y), Offset(m.x + 16f, m.y), 3f)
        drawLine(TacticalCrimson, Offset(m.x, m.y - 16f), Offset(m.x, m.y + 16f), 3f)
    }
}

private fun DrawScope.drawPickups(engine: GameEngine, preset: GraphicsPreset) {
    for (p in engine.pickups) {
        val pulse = 1f + sin(p.bobPhase) * 0.12f
        val baseColor = when (p.kind) {
            PickupKind.MEDKIT -> TacticalEmerald
            PickupKind.SHIELD -> TacticalCyan
            PickupKind.GRENADE -> TacticalAmber
            PickupKind.OVERCHARGE -> TacticalAmberBright
        }
        // Dynamic ground light pool under pickup
        if (preset.showDynamicLighting) {
            val bloomRad = 44f * pulse * preset.bloomMultiplier.coerceAtLeast(0.8f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(baseColor.copy(alpha = (0.42f * preset.bloomMultiplier).coerceIn(0f, 0.6f)), Color.Transparent),
                    center = Offset(p.x, p.y),
                    radius = bloomRad
                ),
                radius = bloomRad,
                center = Offset(p.x, p.y)
            )
        }
        drawCircle(
            color = baseColor.copy(alpha = 0.85f),
            radius = 18f * pulse,
            center = Offset(p.x, p.y),
            style = Stroke(width = 2.5f)
        )
        drawRoundRect(
            color = TacticalBg,
            topLeft = Offset(p.x - 13f, p.y - 13f),
            size = Size(26f, 26f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        when (p.kind) {
            PickupKind.MEDKIT -> {
                drawRect(TacticalEmerald, Offset(p.x - 3f, p.y - 9f), Size(6f, 18f))
                drawRect(TacticalEmerald, Offset(p.x - 9f, p.y - 3f), Size(18f, 6f))
            }
            PickupKind.SHIELD -> {
                val path = Path().apply {
                    moveTo(p.x, p.y - 9f)
                    lineTo(p.x + 8f, p.y - 5f)
                    lineTo(p.x + 6f, p.y + 4f)
                    lineTo(p.x, p.y + 9f)
                    lineTo(p.x - 6f, p.y + 4f)
                    lineTo(p.x - 8f, p.y - 5f)
                    close()
                }
                drawPath(path, TacticalCyan)
            }
            PickupKind.GRENADE -> {
                drawCircle(TacticalAmber, 6.5f, Offset(p.x, p.y + 1.5f))
                drawRect(TacticalBone, Offset(p.x - 3f, p.y - 8f), Size(6f, 4f))
            }
            PickupKind.OVERCHARGE -> {
                val bolt = Path().apply {
                    moveTo(p.x + 2f, p.y - 9f)
                    lineTo(p.x - 6f, p.y + 1f)
                    lineTo(p.x, p.y + 1f)
                    lineTo(p.x - 2f, p.y + 9f)
                    lineTo(p.x + 6f, p.y - 1f)
                    lineTo(p.x, p.y - 1f)
                    close()
                }
                drawPath(bolt, TacticalAmberBright)
            }
        }
    }
}

private fun DrawScope.drawEnemies(engine: GameEngine, preset: GraphicsPreset) {
    val useUpgradedEnemies = engine.currentStageVisualConfig.useUpgradedEnemyRenderer
    val stageTheme = engine.currentStage.mapTheme
    for (e in engine.enemies) {
        if (useUpgradedEnemies) {
            Stage1EnemyRenderer.drawStage1Enemy(
                canvas = drawContext.canvas.nativeCanvas,
                e = e,
                worldTime = engine.worldTime,
                graphicsPreset = preset,
                allowCloudShadows = engine.adaptiveProfile.allowCloudShadows,
                theme = stageTheme
            )
        } else if (e.kind.isBoss) {
            drawTankBoss(e, engine.worldTime, preset)
        } else {
            drawDistinctEnemy(e, engine.worldTime)
        }

        if (e.isPriorityTarget) {
            val pulse = 0.82f + 0.18f * kotlin.math.sin(engine.worldTime * 6f)
            drawCircle(
                color = TacticalAmber.copy(alpha = 0.30f * pulse),
                radius = e.kind.radius + 9f,
                center = Offset(e.x, e.y),
                style = Stroke(2.2f)
            )
        }

        if (e.hp < e.maxHp || e.kind.isBoss || e.isPriorityTarget) {
            val barW = if (e.kind.isBoss) 92f + e.kind.bossLevel * 14f else if (e.isPriorityTarget) 50f else 44f
            val barH = if (e.kind.isBoss) 9f else 5.5f
            val bx = e.x - barW * 0.5f
            val by = e.y - e.kind.radius - 18f
            val ratio = (e.hp / e.maxHp).coerceIn(0f, 1f)
            val barColor = when {
                e.kind.bossLevel == 1 -> TacticalAmber
                e.kind.bossLevel == 2 -> Color(0xFFF97316)
                e.kind.bossLevel == 3 -> TacticalCrimson
                e.isPriorityTarget -> TacticalAmberBright
                else -> TacticalCrimson
            }
            drawRoundRect(
                color = TacticalBg.copy(alpha = 0.88f),
                topLeft = Offset(bx - 1f, by - 1f),
                size = Size(barW + 2f, barH + 2f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = barColor,
                topLeft = Offset(bx, by),
                size = Size(barW * ratio, barH),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }
}

// Standard & special infantry/drone models now live in EnemyRenderer.kt

private fun DrawScope.drawTankBoss(e: EnemyEntity, worldTime: Float, preset: GraphicsPreset) {
    val bodyDeg = (e.bodyAngle * 180f / PI).toFloat()
    val turretDeg = (e.aimAngle * 180f / PI).toFloat()
    val lvl = e.kind.bossLevel
    val scale = (0.96f + (lvl - 1) * 0.14f) * 1.22f
    val hullW = 80f * scale
    val hullH = 52f * scale
    val treadH = 16f * scale

    val hullColor = when (lvl) {
        1 -> EnemyTankBody
        2 -> Color(0xFF3E3538)
        else -> Color(0xFF1F1D24)
    }
    val turretColor = when (lvl) {
        1 -> EnemyTankTurret
        2 -> Color(0xFF5D3A3E)
        else -> Color(0xFF342C3B)
    }
    val accentStripe = when (lvl) {
        1 -> TacticalAmber
        2 -> Color(0xFFF97316)
        else -> TacticalAmberBright
    }

    // Ground danger aura for L2/L3 bosses
    if (preset.showDynamicLighting && lvl >= 2) {
        val pulse = 0.85f + 0.15f * sin(worldTime * 5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    (if (lvl == 3) TacticalCrimson else Color(0xFFF97316)).copy(alpha = 0.25f * pulse),
                    Color.Transparent
                ),
                center = Offset(e.x, e.y),
                radius = e.kind.radius * 1.45f
            ),
            radius = e.kind.radius * 1.45f,
            center = Offset(e.x, e.y)
        )
    }

    if (preset.showShadows) {
        rotate(degrees = bodyDeg, pivot = Offset(e.x + 12f, e.y + 14f)) {
            drawRoundRect(
                color = Color(0x7015100B),
                topLeft = Offset(e.x - hullW * 0.52f + 12f, e.y - hullH * 0.65f + 14f),
                size = Size(hullW * 1.04f, hullH * 1.3f),
                cornerRadius = CornerRadius(8f, 8f)
            )
        }
    }

    rotate(degrees = bodyDeg, pivot = Offset(e.x, e.y)) {
        drawRoundRect(Color(0xFF1F221F), Offset(e.x - hullW * 0.56f, e.y - hullH * 0.5f - treadH * 0.65f), Size(hullW * 1.12f, treadH), CornerRadius(4f, 4f))
        drawRoundRect(Color(0xFF1F221F), Offset(e.x - hullW * 0.56f, e.y + hullH * 0.5f - treadH * 0.35f), Size(hullW * 1.12f, treadH), CornerRadius(4f, 4f))
        drawRoundRect(
            color = if (e.hitFlash > 0.1f) Color.White else hullColor,
            topLeft = Offset(e.x - hullW * 0.5f, e.y - hullH * 0.5f),
            size = Size(hullW, hullH),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRect(accentStripe.copy(alpha = 0.88f), Offset(e.x - hullW * 0.3f, e.y - hullH * 0.42f), Size(8f * scale, hullH * 0.84f))
        if (lvl >= 3) {
            drawRect(TacticalCrimson.copy(alpha = 0.85f), Offset(e.x + hullW * 0.22f, e.y - hullH * 0.42f), Size(6f * scale, hullH * 0.84f))
        }
        // Glowing rear exhaust vents
        drawRect(Color(0xBBF97316), Offset(e.x - hullW * 0.5f, e.y - 16f * scale), Size(5f, 8f * scale))
        drawRect(Color(0xBBF97316), Offset(e.x - hullW * 0.5f, e.y + 8f * scale), Size(5f, 8f * scale))
    }

    rotate(degrees = turretDeg, pivot = Offset(e.x, e.y)) {
        val barrelLen = (52f + (lvl - 1) * 8f) * 1.22f
        if (e.muzzleFlashTimer > 0f) {
            val mc = Offset(e.x + barrelLen + 12f, e.y)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(TacticalAmberBright.copy(alpha = 0.78f), Color.Transparent),
                    center = mc,
                    radius = 96f + lvl * 12f
                ),
                radius = 96f + lvl * 12f,
                center = mc
            )
        }

        // Single cannon (L1), Twin barrels (L2), Triple dreadnought battery (L3)
        when (lvl) {
            1 -> drawRoundRect(Color(0xFF232724), Offset(e.x + 8f, e.y - 6f), Size(barrelLen, 12f), CornerRadius(3f, 3f))
            2 -> {
                drawRoundRect(Color(0xFF1F2224), Offset(e.x + 10f, e.y - 14f), Size(barrelLen, 10f), CornerRadius(3f, 3f))
                drawRoundRect(Color(0xFF1F2224), Offset(e.x + 10f, e.y + 4f), Size(barrelLen, 10f), CornerRadius(3f, 3f))
            }
            else -> {
                drawRoundRect(Color(0xFF181A1F), Offset(e.x + 12f, e.y - 19f), Size(barrelLen - 6f, 9f), CornerRadius(3f, 3f))
                drawRoundRect(Color(0xFF181A1F), Offset(e.x + 12f, e.y - 6f), Size(barrelLen + 4f, 12f), CornerRadius(3f, 3f))
                drawRoundRect(Color(0xFF181A1F), Offset(e.x + 12f, e.y + 10f), Size(barrelLen - 6f, 9f), CornerRadius(3f, 3f))
            }
        }

        val tW = 44f * scale
        val tH = 40f * scale
        drawRoundRect(
            color = if (e.hitFlash > 0.1f) Color.White else turretColor,
            topLeft = Offset(e.x - tW * 0.5f, e.y - tH * 0.5f),
            size = Size(tW, tH),
            cornerRadius = CornerRadius(8f, 8f)
        )
        // Pulsing reactor core hatch on L2 / L3 bosses
        drawCircle(
            color = if (lvl >= 2) accentStripe.copy(alpha = 0.75f + 0.25f * sin(worldTime * 8f)) else Color(0xFF2B3028),
            radius = 9f * scale,
            center = Offset(e.x - 2f, e.y)
        )
        if (e.muzzleFlashTimer > 0f) {
            drawCircle(TacticalAmberBright, radius = 20f + lvl * 3f, center = Offset(e.x + barrelLen + 10f, e.y))
            drawCircle(Color.White, radius = 10f, center = Offset(e.x + barrelLen + 8f, e.y))
        }
    }
}

private fun DrawScope.drawBullets(engine: GameEngine, preset: GraphicsPreset) {
    for (b in engine.bullets) {
        when (b.colorType) {
            5 -> {
                // Pyro flame cone puff
                drawCircle(Color(0x66EA580C), radius = b.radius * 1.9f, center = Offset(b.x, b.y))
                drawCircle(Color(0xFFF97316), radius = b.radius * 1.15f, center = Offset(b.x, b.y))
                drawCircle(Color(0xFFFEF08A), radius = b.radius * 0.55f, center = Offset(b.x, b.y))
            }
            6 -> {
                // Drone plasma orb
                if (preset.showDynamicLighting) {
                    drawCircle(Color(0x6638BDF8), radius = b.radius * 2.1f, center = Offset(b.x, b.y))
                }
                drawCircle(Color(0xFF38BDF8), radius = b.radius, center = Offset(b.x, b.y))
                drawCircle(Color.White, radius = b.radius * 0.5f, center = Offset(b.x, b.y))
            }
            8 -> {
                // Shield Captain shockwave pulse ring
                if (preset.showDynamicLighting) {
                    drawCircle(Color(0x5560A5FA), radius = b.radius * 1.8f, center = Offset(b.x, b.y))
                }
                drawCircle(Color(0xFFE0F2FE), radius = b.radius * 1.15f, center = Offset(b.x, b.y), style = Stroke(2.8f))
                drawCircle(Color(0xFF38BDF8), radius = b.radius * 0.5f, center = Offset(b.x, b.y))
            }
            7 -> {
                // Homing micro-missile with bright orange thruster
                val tx = b.x - (b.x - b.prevX) * 3.8f
                val ty = b.y - (b.y - b.prevY) * 3.8f
                if (preset.showBulletTrails) {
                    drawLine(Color(0xAAFB923C), Offset(tx, ty), Offset(b.x, b.y), strokeWidth = 8f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFFEF08A), Offset((tx + b.x) * 0.5f, (ty + b.y) * 0.5f), Offset(b.x, b.y), strokeWidth = 4f, cap = StrokeCap.Round)
                }
                drawCircle(Color(0xFF27272A), radius = b.radius, center = Offset(b.x, b.y))
                drawCircle(TacticalCrimson, radius = b.radius * 0.5f, center = Offset(b.x, b.y))
            }
            9 -> {
                // SPAS-12 Dragon's Breath incendiary pellet
                if (preset.showDynamicLighting) {
                    drawCircle(Color(0x66EA580C), radius = b.radius * 1.9f, center = Offset(b.x, b.y))
                }
                drawCircle(Color(0xFFF97316), radius = b.radius * 1.15f, center = Offset(b.x, b.y))
                drawCircle(Color(0xFFFEF08A), radius = b.radius * 0.52f, center = Offset(b.x, b.y))
            }
            10 -> {
                // Player RPG-7 HE warhead rocket
                val tx = b.x - (b.x - b.prevX) * 4.4f
                val ty = b.y - (b.y - b.prevY) * 4.4f
                if (preset.showBulletTrails) {
                    drawLine(Color(0xBBFB923C), Offset(tx, ty), Offset(b.x, b.y), strokeWidth = 10f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFFEF08A), Offset((tx + b.x) * 0.5f, (ty + b.y) * 0.5f), Offset(b.x, b.y), strokeWidth = 5f, cap = StrokeCap.Round)
                }
                drawCircle(Color(0xFF3F4639), radius = b.radius, center = Offset(b.x, b.y))
                drawCircle(TacticalAmberBright, radius = b.radius * 0.48f, center = Offset(b.x, b.y))
            }
            else -> {
                val color = when (b.colorType) {
                    0 -> TacticalAmberBright
                    3 -> Color(0xFF7DD3FC)
                    2 -> TacticalAmber
                    4 -> Color(0xFFFF2E63)
                    else -> TacticalCrimson
                }
                val tailLen = when (b.colorType) {
                    4 -> 5.2f
                    2 -> 3.2f
                    else -> 2.5f
                }
                val tx = b.x - (b.x - b.prevX) * tailLen
                val ty = b.y - (b.y - b.prevY) * tailLen
                if (preset.showBulletTrails) {
                    drawLine(
                        color = color.copy(alpha = 0.36f),
                        start = Offset(tx, ty),
                        end = Offset(b.x, b.y),
                        strokeWidth = b.radius * 3.1f,
                        cap = StrokeCap.Round
                    )
                }
                drawLine(
                    color = color.copy(alpha = 0.92f),
                    start = Offset(tx, ty),
                    end = Offset(b.x, b.y),
                    strokeWidth = b.radius * 1.35f,
                    cap = StrokeCap.Round
                )
                drawCircle(Color.White, radius = b.radius * 0.72f, center = Offset(b.x, b.y))
            }
        }
    }
}

private fun DrawScope.drawGrenades(engine: GameEngine) {
    for (g in engine.grenades) {
        drawOval(ShadowTint, Offset(g.x - 8f, g.y - 5f), Size(16f, 10f))
        val fuseRatio = (1f - g.fuse / g.maxFuse).coerceIn(0f, 1f)
        drawCircle(
            color = TacticalAmber.copy(alpha = 0.14f + fuseRatio * 0.32f),
            radius = 165f,
            center = Offset(g.x, g.y),
            style = Stroke(width = 2.5f)
        )
        val gy = g.y - g.z * 0.55f
        rotate(degrees = (g.spin * 180f / PI).toFloat(), pivot = Offset(g.x, gy)) {
            drawCircle(Color(0xFF2E3A2D), radius = 9f, center = Offset(g.x, gy))
            drawCircle(
                color = if ((g.fuse * 10f).toInt() % 2 == 0) TacticalCrimson else TacticalAmberBright,
                radius = 4f,
                center = Offset(g.x, gy)
            )
        }
    }
}

private fun DrawScope.drawExplosions(engine: GameEngine, preset: GraphicsPreset) {
    for (ex in engine.explosions) {
        val t = (ex.age / ex.duration.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
        val r = (ex.maxRadius * (0.28f + t * 0.92f)).coerceAtLeast(1f)

        // Warm dynamic ground light bloom
        if (preset.showDynamicLighting) {
            val bloomRad = r * 1.9f * preset.bloomMultiplier.coerceAtLeast(0.8f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        TacticalAmberBright.copy(alpha = ((1f - t) * 0.58f * preset.bloomMultiplier).coerceIn(0f, 0.85f)),
                        Color(0xFFEA580C).copy(alpha = (1f - t) * 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(ex.x, ex.y),
                    radius = bloomRad
                ),
                radius = bloomRad,
                center = Offset(ex.x, ex.y)
            )
        }

        // Primary & secondary shockwave distortion rings
        drawCircle(
            color = TacticalAmberBright.copy(alpha = (1f - t) * 0.85f),
            radius = r,
            center = Offset(ex.x, ex.y),
            style = Stroke(width = (12f * (1f - t)).coerceAtLeast(1f))
        )
        if (preset != GraphicsPreset.LOW && t > 0.14f) {
            drawCircle(
                color = Color.White.copy(alpha = ((1f - t) * 0.5f).coerceAtLeast(0f)),
                radius = r * 1.18f,
                center = Offset(ex.x, ex.y),
                style = Stroke(width = (4f * (1f - t)).coerceAtLeast(0.8f))
            )
        }

        // Expanding dark-to-fiery billowing blast core
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = (1f - t * 1.5f).coerceAtLeast(0f)),
                    TacticalAmberBright.copy(alpha = (1f - t * 1.05f).coerceAtLeast(0f)),
                    Color(0xFFDC2626).copy(alpha = (1f - t * 0.95f).coerceAtLeast(0f)),
                    Color(0xFF261E19).copy(alpha = (1f - t) * 0.65f)
                ),
                center = Offset(ex.x, ex.y),
                radius = r * 0.72f
            ),
            radius = r * 0.72f,
            center = Offset(ex.x, ex.y)
        )
    }
}

private fun DrawScope.drawParticles(engine: GameEngine) {
    for (p in engine.particles) {
        val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
        when (p.kind) {
            0 -> {
                // Elongated flying spark streak
                drawLine(
                    color = TacticalAmberBright.copy(alpha = alpha),
                    start = Offset(p.x - p.vx * 0.03f, p.y - p.vy * 0.03f),
                    end = Offset(p.x, p.y),
                    strokeWidth = (p.size * 0.45f).coerceAtLeast(1.8f),
                    cap = StrokeCap.Round
                )
            }
            6 -> {
                // Luminous floating ember
                drawCircle(
                    color = TacticalAmberBright.copy(alpha = alpha * 0.45f),
                    radius = p.size * 2f,
                    center = Offset(p.x, p.y)
                )
                drawCircle(
                    color = Color(0xFFFFF3C4).copy(alpha = alpha),
                    radius = p.size * 0.65f,
                    center = Offset(p.x, p.y)
                )
            }
            7 -> {
                // Celebratory tumbling confetti ribbon
                val ribbonColor = when (p.colorVariant) {
                    0 -> TacticalAmberBright
                    1 -> TacticalEmerald
                    2 -> TacticalCyan
                    else -> Color(0xFFFFF0C2)
                }
                val flutterScale = (0.55f + 0.45f * abs(cos(p.rotation * (PI.toFloat() / 180f)))).coerceIn(0.45f, 1f)
                val rw = (p.size * 1.35f).coerceAtLeast(3.5f)
                val rh = (p.size * 0.58f * flutterScale).coerceAtLeast(2.0f)
                rotate(degrees = p.rotation, pivot = Offset(p.x, p.y)) {
                    drawRoundRect(
                        color = ribbonColor.copy(alpha = (alpha * 0.94f).coerceIn(0f, 1f)),
                        topLeft = Offset(p.x - rw * 0.5f, p.y - rh * 0.5f),
                        size = Size(rw, rh),
                        cornerRadius = CornerRadius(1.5f, 1.5f)
                    )
                }
            }
            8 -> {
                // Celebratory 4-point starlight sparkle
                val sparkleColor = when (p.colorVariant) {
                    0 -> Color(0xFFFFF3C4)
                    1 -> TacticalAmberBright
                    2 -> TacticalCyan
                    else -> TacticalEmerald
                }
                val rOuter = p.size * (0.75f + alpha * 0.45f)
                val rInner = rOuter * 0.28f
                val star = Path().apply {
                    moveTo(p.x, p.y - rOuter)
                    lineTo(p.x + rInner, p.y - rInner)
                    lineTo(p.x + rOuter, p.y)
                    lineTo(p.x + rInner, p.y + rInner)
                    lineTo(p.x, p.y + rOuter)
                    lineTo(p.x - rInner, p.y + rInner)
                    lineTo(p.x - rOuter, p.y)
                    lineTo(p.x - rInner, p.y - rInner)
                    close()
                }
                rotate(degrees = p.rotation, pivot = Offset(p.x, p.y)) {
                    drawCircle(
                        color = sparkleColor.copy(alpha = alpha * 0.28f),
                        radius = rOuter * 1.2f,
                        center = Offset(p.x, p.y)
                    )
                    drawPath(star, sparkleColor.copy(alpha = alpha))
                }
            }
            else -> {
                val color = when (p.kind) {
                    1 -> SandHighlight
                    2 -> Color(0xFF3E3833)
                    3 -> CrateWood
                    4 -> TacticalCrimson
                    else -> TacticalEmerald
                }
                drawCircle(
                    color = color.copy(alpha = alpha * 0.85f),
                    radius = p.size * (0.4f + alpha * 0.6f),
                    center = Offset(p.x, p.y)
                )
            }
        }
    }
}

private fun DrawScope.drawSmokePlumes(engine: GameEngine) {
    for (s in engine.smokePlumes) {
        if (s.radius <= 0.5f || s.maxLife <= 0f) continue
        val alpha = (s.life / s.maxLife).coerceIn(0f, 1f)
        val col = if (s.isDark) Color(0xFF2B241E) else Color(0xFF5E5146)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    col.copy(alpha = alpha * 0.56f),
                    col.copy(alpha = alpha * 0.22f),
                    Color.Transparent
                ),
                center = Offset(s.x, s.y),
                radius = s.radius
            ),
            radius = s.radius,
            center = Offset(s.x, s.y)
        )
    }
}

private fun DrawScope.drawCloudShadows(engine: GameEngine) {
    val t = engine.worldTime
    val w = engine.worldWidth
    val h = engine.worldHeight
    // Slow-drifting huge atmospheric cloud shadows for rich outdoor depth
    val clouds = listOf(
        Triple(0.2f, 0.3f, 380f),
        Triple(0.7f, 0.65f, 440f),
        Triple(0.45f, 0.9f, 340f)
    )
    for ((idx, c) in clouds.withIndex()) {
        val (bx, by, rad) = c
        val cx = ((bx * w + t * (24f + idx * 7f)) % (w + rad * 2f)) - rad
        val cy = ((by * h + t * (10f + idx * 3f)) % (h + rad * 2f)) - rad
        drawOval(
            color = Color(0x1614100C),
            topLeft = Offset(cx - rad, cy - rad * 0.58f),
            size = Size(rad * 2f, rad * 1.16f)
        )
    }
}


private fun DrawScope.drawAmbientDustAndEmbers(engine: GameEngine, cw: Float, ch: Float) {
    for (a in engine.ambientDust) {
        val x = a.nx * cw
        val y = a.ny * ch
        if (a.isEmber) {
            drawCircle(
                color = TacticalAmberBright.copy(alpha = a.alpha * 0.45f),
                radius = a.size * 2.1f,
                center = Offset(x, y)
            )
            drawCircle(
                color = Color(0xFFFFF0C2).copy(alpha = a.alpha),
                radius = a.size * 0.6f,
                center = Offset(x, y)
            )
        } else {
            drawCircle(
                color = Color(0xFFE9CFA3).copy(alpha = a.alpha),
                radius = a.size,
                center = Offset(x, y)
            )
        }
    }
}

private fun DrawScope.drawFloatingTexts(engine: GameEngine, paint: Paint) {
    val nativeCanvas = drawContext.canvas.nativeCanvas
    for (f in engine.floatingTexts) {
        val alpha = ((f.life / f.maxLife) * 255).toInt().coerceIn(0, 255)
        paint.textSize = when (f.colorType) {
            4 -> 28f
            1 -> 24f
            else -> 21f
        }
        paint.color = android.graphics.Color.argb(alpha, 15, 18, 22)
        nativeCanvas.drawText(f.text, f.x + 2f, f.y + 2f, paint)
        paint.color = when (f.colorType) {
            1 -> android.graphics.Color.argb(alpha, 251, 191, 36)
            2 -> android.graphics.Color.argb(alpha, 74, 222, 128)
            3 -> android.graphics.Color.argb(alpha, 56, 189, 248)
            4 -> android.graphics.Color.argb(alpha, 245, 158, 11)
            else -> android.graphics.Color.argb(alpha, 243, 239, 230)
        }
        nativeCanvas.drawText(f.text, f.x, f.y, paint)
    }
}

// drawWorldBorder & drawGoldenSunShafts are now handled by BattlefieldNativeRenderer

private fun DrawScope.drawOffscreenEnemyChevrons(
    engine: GameEngine,
    cw: Float,
    ch: Float,
    camX: Float,
    camY: Float,
    scale: Float
) {
    val margin = 46f
    for (e in engine.enemies) {
        val sx = (e.x - camX) * scale + cw * 0.5f
        val sy = (e.y - camY) * scale + ch * 0.5f
        if (sx in 0f..cw && sy in 0f..ch) continue

        val dx = sx - cw * 0.5f
        val dy = sy - ch * 0.5f
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        val px = dx / dist
        val py = dy / dist
        val maxX = cw * 0.5f - margin
        val maxY = ch * 0.5f - margin
        val t = minOf(
            if (abs(px) > 0.001f) maxX / abs(px) else Float.MAX_VALUE,
            if (abs(py) > 0.001f) maxY / abs(py) else Float.MAX_VALUE
        )
        val drawX = (cw * 0.5f + px * t).coerceIn(margin, cw - margin)
        val drawY = (ch * 0.5f + py * t).coerceIn(margin, ch - margin)
        if (!drawX.isFinite() || !drawY.isFinite()) continue

        val ang = atan2(dy, dx)
        val isBoss = e.kind.isBoss
        val col = if (isBoss) TacticalAmberBright else TacticalCrimson
        val sz = if (isBoss) 14f else 9.5f
        rotate(degrees = (ang * 180f / PI).toFloat(), pivot = Offset(drawX, drawY)) {
            val tri = Path().apply {
                moveTo(drawX + sz, drawY)
                lineTo(drawX - sz * 0.7f, drawY - sz * 0.7f)
                lineTo(drawX - sz * 0.35f, drawY)
                lineTo(drawX - sz * 0.7f, drawY + sz * 0.7f)
                close()
            }
            drawPath(tri, col.copy(alpha = 0.9f))
        }
    }
}
