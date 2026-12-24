package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.ArmorUpgradeKind
import com.example.game.GearRarity
import com.example.game.GearSlot
import com.example.game.HealthBoostKind
import com.example.game.WeaponType
import kotlin.math.cos
import kotlin.math.sin

fun gearRarityAccent(rarity: GearRarity): Color = when (rarity) {
    GearRarity.COMMON -> Color(0xFF94A3B8)
    GearRarity.UNCOMMON -> Color(0xFF22C55E)
    GearRarity.RARE -> Color(0xFF38BDF8)
    GearRarity.EPIC -> Color(0xFFC084FC)
    GearRarity.LEGENDARY -> Color(0xFFF59E0B)
    GearRarity.MYTHIC -> Color(0xFFFFD166)
}

@Composable
fun WeaponBlueprintIcon(
    weapon: WeaponType,
    accent: Color,
    locked: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0F1418))
    ) {
        // High-end realistic firearm background
        Image(
            painter = painterResource(id = R.drawable.img_realistic_firearm_1797715159640),
            contentDescription = weapon.displayName,
            contentScale = ContentScale.Crop,
            alpha = if (locked) 0.30f else 0.75f,
            modifier = Modifier.fillMaxSize()
        )
        // Tactical darkening gradient to give depth and contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x33000000),
                            Color(0x77080B0E)
                        )
                    )
                )
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            drawTacticalGrid(accent.copy(alpha = if (locked) 0.04f else 0.09f))
            val steelLight = if (locked) Color(0xFF64748B) else Color(0xFFF1F5F9)
            val steelDark = if (locked) Color(0xFF1E293B) else Color(0xFF1E293B)
            val polymerColor = if (locked) Color(0xFF0F172A) else Color(0xFF182026)
            val brassColor = if (locked) Color(0xFF78716C) else Color(0xFFF59E0B)

            when (weapon) {
                WeaponType.PISTOL -> drawRealisticPistol(accent, steelLight, steelDark, polymerColor)
                WeaponType.REVOLVER -> drawRealisticRevolver(accent, steelLight, steelDark, polymerColor)
                WeaponType.MP5 -> drawRealisticMp5(accent, steelLight, steelDark, polymerColor)
                WeaponType.UZI -> drawRealisticUzi(accent, steelLight, steelDark, polymerColor)
                WeaponType.REMINGTON_870 -> drawRealisticShotgun(accent, steelLight, steelDark, polymerColor)
                WeaponType.SPAS_12 -> drawRealisticSpas(accent, steelLight, steelDark, polymerColor)
                WeaponType.AK47 -> drawRealisticAk47(accent, steelLight, steelDark, polymerColor, brassColor)
                WeaponType.M4A1 -> drawRealisticM4(accent, steelLight, steelDark, polymerColor)
                WeaponType.FAMAS -> drawRealisticFamas(accent, steelLight, steelDark, polymerColor)
                WeaponType.M14 -> drawRealisticM14(accent, steelLight, steelDark, polymerColor)
                WeaponType.P90 -> drawRealisticP90(accent, steelLight, steelDark, polymerColor)
                WeaponType.M249 -> drawRealisticLmg(accent, steelLight, steelDark, polymerColor, brassColor)
                WeaponType.BARRETT_M82 -> drawRealisticBarrett(accent, steelLight, steelDark, polymerColor)
                WeaponType.RPG7 -> drawRealisticRpg(accent, steelLight, steelDark, polymerColor)
                WeaponType.MINIGUN -> drawRealisticMinigun(accent, steelLight, steelDark, polymerColor, brassColor)
            }

            // High-precision tactical corner brackets
            val bracketLen = minOf(size.width, size.height) * 0.14f
            val strokeW = 1.6f
            val bracketColor = accent.copy(alpha = if (locked) 0.35f else 0.85f)
            drawLine(bracketColor, Offset(0f, 0f), Offset(bracketLen, 0f), strokeWidth = strokeW)
            drawLine(bracketColor, Offset(0f, 0f), Offset(0f, bracketLen), strokeWidth = strokeW)
            drawLine(bracketColor, Offset(size.width, 0f), Offset(size.width - bracketLen, 0f), strokeWidth = strokeW)
            drawLine(bracketColor, Offset(size.width, 0f), Offset(size.width, bracketLen), strokeWidth = strokeW)
            drawLine(bracketColor, Offset(0f, size.height), Offset(bracketLen, size.height), strokeWidth = strokeW)
            drawLine(bracketColor, Offset(0f, size.height), Offset(0f, size.height - bracketLen), strokeWidth = strokeW)
            drawLine(bracketColor, Offset(size.width, size.height), Offset(size.width - bracketLen, size.height), strokeWidth = strokeW)
            drawLine(bracketColor, Offset(size.width, size.height), Offset(size.width, size.height - bracketLen), strokeWidth = strokeW)
        }
        if (locked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.50f))
            )
        }
    }
}

@Composable
fun GearBlueprintIcon(
    slot: GearSlot,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val imageRes = when (slot) {
        GearSlot.GLOVES -> R.drawable.img_tactical_gloves_1797716150531
        GearSlot.CHEST -> R.drawable.img_tactical_shirt_1797716165298
        GearSlot.PANTS -> R.drawable.img_tactical_trousers_1797716177776
        GearSlot.BOOTS -> R.drawable.img_tactical_boots_1797716190486
        GearSlot.RING -> R.drawable.img_tactical_ring_1797716202292
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0F1418))
    ) {
        // High-end realistic dedicated equipment photograph
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = slot.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Subtle tactical vignette & illuminated border overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x22000000),
                            Color(0x660B0E12)
                        )
                    )
                )
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            // Subtle corner tactical brackets
            val bracketLen = minOf(size.width, size.height) * 0.16f
            val strokeW = 1.8f
            val c = accent.copy(alpha = 0.85f)
            // Top-left
            drawLine(c, Offset(0f, 0f), Offset(bracketLen, 0f), strokeWidth = strokeW)
            drawLine(c, Offset(0f, 0f), Offset(0f, bracketLen), strokeWidth = strokeW)
            // Top-right
            drawLine(c, Offset(size.width, 0f), Offset(size.width - bracketLen, 0f), strokeWidth = strokeW)
            drawLine(c, Offset(size.width, 0f), Offset(size.width, bracketLen), strokeWidth = strokeW)
            // Bottom-left
            drawLine(c, Offset(0f, size.height), Offset(bracketLen, size.height), strokeWidth = strokeW)
            drawLine(c, Offset(0f, size.height), Offset(0f, size.height - bracketLen), strokeWidth = strokeW)
            // Bottom-right
            drawLine(c, Offset(size.width, size.height), Offset(size.width - bracketLen, size.height), strokeWidth = strokeW)
            drawLine(c, Offset(size.width, size.height), Offset(size.width, size.height - bracketLen), strokeWidth = strokeW)
        }
    }
}

@Composable
fun ArmorBlueprintIcon(
    kind: ArmorUpgradeKind,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0F1418))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_realistic_body_armor_1797715183437),
            contentDescription = kind.title,
            contentScale = ContentScale.Crop,
            alpha = 0.75f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x22000000),
                            Color(0x660B0E12)
                        )
                    )
                )
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            drawTacticalGrid(accent.copy(alpha = 0.08f))
            drawRealisticArmor(kind, accent)
        }
    }
}

@Composable
fun HealthBoostBlueprintIcon(
    kind: HealthBoostKind,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0F1418))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_realistic_body_armor_1797715183437),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.22f,
            modifier = Modifier.fillMaxSize()
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            drawTacticalGrid(accent.copy(alpha = 0.12f))
            drawRealisticHealthBoost(kind, accent)
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Tactical Grid
// -------------------------------------------------------------------------------------------------

private fun DrawScope.drawTacticalGrid(color: Color) {
    val step = minOf(size.width, size.height) * 0.25f
    var x = step
    while (x < size.width) {
        drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}

// -------------------------------------------------------------------------------------------------
// Realistic Equipment Models (Gloves, Shirt, Trousers, Shoes, Ring)
// -------------------------------------------------------------------------------------------------

private fun DrawScope.drawRealisticGloves(accent: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f

    // Glove silhouette with ballistic leather & nylon
    val glovePath = Path().apply {
        moveTo(cx - w * 0.16f, cy + h * 0.35f)
        lineTo(cx - w * 0.18f, cy + h * 0.05f)
        lineTo(cx - w * 0.30f, cy - h * 0.04f) // Thumb
        lineTo(cx - w * 0.23f, cy - h * 0.14f)
        lineTo(cx - w * 0.13f, cy - h * 0.08f)
        lineTo(cx - w * 0.13f, cy - h * 0.32f) // Index finger
        lineTo(cx - w * 0.04f, cy - h * 0.35f)
        lineTo(cx - w * 0.03f, cy - h * 0.16f)
        lineTo(cx + w * 0.01f, cy - h * 0.37f) // Middle finger
        lineTo(cx + w * 0.09f, cy - h * 0.35f)
        lineTo(cx + w * 0.08f, cy - h * 0.15f)
        lineTo(cx + w * 0.14f, cy - h * 0.31f) // Ring finger
        lineTo(cx + w * 0.21f, cy - h * 0.27f)
        lineTo(cx + w * 0.18f, cy + h * 0.08f)
        lineTo(cx + w * 0.14f, cy + h * 0.35f) // Wrist
        close()
    }

    // Shadow
    drawPath(glovePath, Color.Black.copy(alpha = 0.5f), style = Stroke(width = 6f))
    // Base fabric
    drawPath(
        path = glovePath,
        brush = Brush.verticalGradient(
            listOf(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A))
        )
    )
    drawPath(glovePath, accent.copy(alpha = 0.75f), style = Stroke(width = 2.4f))

    // Carbon-fiber molded knuckle guard
    val knuckleOffset = Offset(cx - w * 0.14f, cy - h * 0.04f)
    val knuckleSize = Size(w * 0.28f, h * 0.10f)
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0F172A))
        ),
        topLeft = knuckleOffset,
        size = knuckleSize,
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = accent,
        topLeft = knuckleOffset,
        size = knuckleSize,
        cornerRadius = CornerRadius(6f, 6f),
        style = Stroke(width = 1.8f)
    )
    // Rubberized finger articulation pads
    for (i in 0..2) {
        val fx = cx + w * (-0.08f + i * 0.08f)
        drawCircle(accent.copy(alpha = 0.85f), radius = 2.5f, center = Offset(fx, cy - h * 0.18f))
    }
    // Wrist cinch strap
    drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(cx - w * 0.17f, cy + h * 0.22f),
        size = Size(w * 0.34f, h * 0.08f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawLine(accent, Offset(cx - w * 0.16f, cy + h * 0.26f), Offset(cx + w * 0.16f, cy + h * 0.26f), strokeWidth = 2f)
}

private fun DrawScope.drawRealisticCombatShirt(accent: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f

    val shirtPath = Path().apply {
        moveTo(cx - w * 0.12f, cy - h * 0.32f) // Collar L
        lineTo(cx - w * 0.35f, cy - h * 0.17f) // Sleeve L
        lineTo(cx - w * 0.28f, cy + h * 0.03f)
        lineTo(cx - w * 0.18f, cy - h * 0.02f)
        lineTo(cx - w * 0.20f, cy + h * 0.35f) // Torso L
        lineTo(cx + w * 0.20f, cy + h * 0.35f) // Torso R
        lineTo(cx + w * 0.18f, cy - h * 0.02f)
        lineTo(cx + w * 0.28f, cy + h * 0.03f)
        lineTo(cx + w * 0.35f, cy - h * 0.17f) // Sleeve R
        lineTo(cx + w * 0.12f, cy - h * 0.32f) // Collar R
        lineTo(cx + w * 0.06f, cy - h * 0.22f)
        lineTo(cx - w * 0.06f, cy - h * 0.22f)
        close()
    }

    drawPath(shirtPath, Color.Black.copy(alpha = 0.5f), style = Stroke(width = 6f))
    drawPath(
        path = shirtPath,
        brush = Brush.verticalGradient(
            listOf(Color(0xFF3F4E4F), Color(0xFF2C3639), Color(0xFF1A1C20))
        )
    )
    drawPath(shirtPath, accent.copy(alpha = 0.75f), style = Stroke(width = 2.4f))

    // Breathable center torso panel
    val torsoPanel = Path().apply {
        moveTo(cx - w * 0.12f, cy - h * 0.22f)
        lineTo(cx + w * 0.12f, cy - h * 0.22f)
        lineTo(cx + w * 0.15f, cy + h * 0.35f)
        lineTo(cx - w * 0.15f, cy + h * 0.35f)
        close()
    }
    drawPath(
        path = torsoPanel,
        brush = Brush.verticalGradient(
            listOf(Color(0xFF2F3E46), Color(0xFF1E282D))
        )
    )
    // Front tactical quarter zipper
    drawLine(accent, Offset(cx, cy - h * 0.22f), Offset(cx, cy + h * 0.10f), strokeWidth = 2.6f)
    // Bicep velcro patch panels on both sleeves
    drawRoundRect(
        color = accent.copy(alpha = 0.45f),
        topLeft = Offset(cx - w * 0.30f, cy - h * 0.12f),
        size = Size(w * 0.08f, h * 0.11f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.45f),
        topLeft = Offset(cx + w * 0.22f, cy - h * 0.12f),
        size = Size(w * 0.08f, h * 0.11f),
        cornerRadius = CornerRadius(2f, 2f)
    )
}

private fun DrawScope.drawRealisticTrousers(accent: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f

    val pantsPath = Path().apply {
        moveTo(cx - w * 0.21f, cy - h * 0.34f)
        lineTo(cx + w * 0.21f, cy - h * 0.34f)
        lineTo(cx + w * 0.25f, cy + h * 0.35f)
        lineTo(cx + w * 0.07f, cy + h * 0.35f)
        lineTo(cx, cy - h * 0.03f)
        lineTo(cx - w * 0.07f, cy + h * 0.35f)
        lineTo(cx - w * 0.25f, cy + h * 0.35f)
        close()
    }

    drawPath(pantsPath, Color.Black.copy(alpha = 0.5f), style = Stroke(width = 6f))
    drawPath(
        path = pantsPath,
        brush = Brush.verticalGradient(
            listOf(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A))
        )
    )
    drawPath(pantsPath, accent.copy(alpha = 0.75f), style = Stroke(width = 2.4f))

    // Tactical combat belt
    drawRoundRect(
        color = Color(0xFF111827),
        topLeft = Offset(cx - w * 0.21f, cy - h * 0.34f),
        size = Size(w * 0.42f, h * 0.07f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    drawRect(accent, Offset(cx - w * 0.05f, cy - h * 0.34f), Size(w * 0.10f, h * 0.07f))

    // Molded tactical knee pad inserts
    val padW = w * 0.12f
    val padH = h * 0.12f
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF475569), Color(0xFF1E293B))),
        topLeft = Offset(cx - w * 0.21f, cy + h * 0.05f),
        size = Size(padW, padH),
        cornerRadius = CornerRadius(5f, 5f)
    )
    drawRoundRect(accent, Offset(cx - w * 0.21f, cy + h * 0.05f), Size(padW, padH), CornerRadius(5f, 5f), style = Stroke(1.8f))

    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF475569), Color(0xFF1E293B))),
        topLeft = Offset(cx + w * 0.09f, cy + h * 0.05f),
        size = Size(padW, padH),
        cornerRadius = CornerRadius(5f, 5f)
    )
    drawRoundRect(accent, Offset(cx + w * 0.09f, cy + h * 0.05f), Size(padW, padH), CornerRadius(5f, 5f), style = Stroke(1.8f))

    // Cargo pocket flaps
    drawLine(accent.copy(alpha = 0.6f), Offset(cx - w * 0.23f, cy - h * 0.10f), Offset(cx - w * 0.12f, cy - h * 0.10f), strokeWidth = 2f)
    drawLine(accent.copy(alpha = 0.6f), Offset(cx + w * 0.12f, cy - h * 0.10f), Offset(cx + w * 0.23f, cy - h * 0.10f), strokeWidth = 2f)
}

private fun DrawScope.drawRealisticBoots(accent: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f

    val bootPath = Path().apply {
        moveTo(cx - w * 0.22f, cy - h * 0.32f)
        lineTo(cx - w * 0.01f, cy - h * 0.32f)
        lineTo(cx + w * 0.02f, cy + h * 0.05f)
        lineTo(cx + w * 0.29f, cy + h * 0.14f) // Toe
        lineTo(cx + w * 0.29f, cy + h * 0.30f)
        lineTo(cx - w * 0.24f, cy + h * 0.30f) // Heel
        close()
    }

    drawPath(bootPath, Color.Black.copy(alpha = 0.5f), style = Stroke(width = 6f))
    drawPath(
        path = bootPath,
        brush = Brush.verticalGradient(
            listOf(Color(0xFF423E37), Color(0xFF282520), Color(0xFF141310))
        )
    )
    drawPath(bootPath, accent.copy(alpha = 0.75f), style = Stroke(width = 2.4f))

    // Deep-lug rubber outsole tread
    val soleY = cy + h * 0.22f
    drawRect(Color(0xFF0F0E0C), Offset(cx - w * 0.25f, soleY), Size(w * 0.55f, h * 0.08f))
    drawLine(accent, Offset(cx - w * 0.25f, soleY), Offset(cx + w * 0.30f, soleY), strokeWidth = 2.4f)
    for (i in 0..4) {
        val tx = cx - w * 0.20f + i * w * 0.10f
        drawRect(accent.copy(alpha = 0.7f), Offset(tx, soleY + h * 0.04f), Size(w * 0.05f, h * 0.04f))
    }

    // Speed laces and eyelets
    for (i in 0..3) {
        val ly = cy - h * 0.24f + i * h * 0.08f
        drawLine(accent, Offset(cx - w * 0.08f, ly), Offset(cx + w * 0.03f, ly + h * 0.04f), strokeWidth = 2.2f)
        drawCircle(accent, radius = 2f, center = Offset(cx - w * 0.08f, ly))
        drawCircle(accent, radius = 2f, center = Offset(cx + w * 0.03f, ly + h * 0.04f))
    }
}

private fun DrawScope.drawRealisticSignetRing(accent: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.52f
    val r = minOf(w, h) * 0.28f

    // Outer shadow
    drawCircle(Color.Black.copy(alpha = 0.55f), radius = r * 1.15f, center = Offset(cx, cy + 3f))

    // Titanium / Tungsten metallic ring band
    drawCircle(
        brush = Brush.sweepGradient(
            listOf(
                Color(0xFFE2E8F0),
                Color(0xFF475569),
                Color(0xFF0F172A),
                Color(0xFF94A3B8),
                Color(0xFFE2E8F0)
            ),
            center = Offset(cx, cy)
        ),
        radius = r,
        center = Offset(cx, cy),
        style = Stroke(width = r * 0.40f)
    )

    // Inner hollow
    drawCircle(Color(0xFF090D10), radius = r * 0.60f, center = Offset(cx, cy))
    drawCircle(accent, radius = r, center = Offset(cx, cy), style = Stroke(width = 2.2f))
    drawCircle(accent.copy(alpha = 0.6f), radius = r * 0.60f, center = Offset(cx, cy), style = Stroke(width = 1.8f))

    // Top raised combat signet crest
    val signetY = cy - r
    drawRoundRect(
        brush = Brush.linearGradient(listOf(accent, Color(0xFFF59E0B))),
        topLeft = Offset(cx - w * 0.14f, signetY - h * 0.08f),
        size = Size(w * 0.28f, h * 0.16f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(cx - w * 0.14f, signetY - h * 0.08f),
        size = Size(w * 0.28f, h * 0.16f),
        cornerRadius = CornerRadius(4f, 4f),
        style = Stroke(width = 1.6f)
    )
    // Engraved tactical crosshair emblem
    drawLine(Color.Black, Offset(cx - w * 0.07f, signetY), Offset(cx + w * 0.07f, signetY), strokeWidth = 2f)
    drawLine(Color.Black, Offset(cx, signetY - h * 0.05f), Offset(cx, signetY + h * 0.05f), strokeWidth = 2f)
}

// -------------------------------------------------------------------------------------------------
// Realistic Weapons (Rifles, Shotguns, Handguns, Heavy Ordnance)
// -------------------------------------------------------------------------------------------------

private fun DrawScope.drawRealisticPistol(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.38f

    // Slide
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.24f, y),
        size = Size(w * 0.52f, h * 0.18f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(accent, Offset(w * 0.24f, y), Size(w * 0.52f, h * 0.18f), CornerRadius(3f, 3f), style = Stroke(2f))

    // Slide serrations
    for (i in 0..4) {
        val sx = w * (0.28f + i * 0.035f)
        drawLine(Color.Black.copy(alpha = 0.6f), Offset(sx, y + 2f), Offset(sx, y + h * 0.14f), strokeWidth = 2f)
    }

    // Textured Polymer Frame & Grip
    val grip = Path().apply {
        moveTo(w * 0.28f, y + h * 0.18f)
        lineTo(w * 0.44f, y + h * 0.18f)
        lineTo(w * 0.38f, y + h * 0.52f)
        lineTo(w * 0.22f, y + h * 0.52f)
        close()
    }
    drawPath(grip, poly)
    drawPath(grip, accent, style = Stroke(2f))

    // Trigger Guard & Trigger
    drawRoundRect(accent, Offset(w * 0.44f, y + h * 0.18f), Size(w * 0.13f, h * 0.14f), CornerRadius(5f, 5f), style = Stroke(1.8f))
    drawLine(light, Offset(w * 0.48f, y + h * 0.21f), Offset(w * 0.46f, y + h * 0.27f), strokeWidth = 2.4f)
    // Barrel crown
    drawRect(light, Offset(w * 0.76f, y + h * 0.06f), Size(w * 0.06f, h * 0.06f))
}

private fun DrawScope.drawRealisticRevolver(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.42f

    // Grip
    val grip = Path().apply {
        moveTo(w * 0.18f, y + h * 0.38f)
        lineTo(w * 0.29f, y + h * 0.07f)
        lineTo(w * 0.38f, y + h * 0.09f)
        lineTo(w * 0.30f, y + h * 0.40f)
        close()
    }
    drawPath(grip, Brush.verticalGradient(listOf(Color(0xFF8B4513), Color(0xFF3E2723))))
    drawPath(grip, accent, style = Stroke(2f))

    // Fluted Cylinder
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.34f, y - h * 0.12f),
        size = Size(w * 0.20f, h * 0.23f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(accent, Offset(w * 0.34f, y - h * 0.12f), Size(w * 0.20f, h * 0.23f), CornerRadius(4f, 4f), style = Stroke(2f))
    for (i in 0..2) {
        val cyFlute = y - h * 0.06f + i * h * 0.06f
        drawLine(Color.Black.copy(alpha = 0.5f), Offset(w * 0.36f, cyFlute), Offset(w * 0.52f, cyFlute), strokeWidth = 2.2f)
    }

    // Heavy Underlug Magnum Barrel
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.54f, y - h * 0.10f),
        size = Size(w * 0.35f, h * 0.16f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(accent, Offset(w * 0.54f, y - h * 0.10f), Size(w * 0.35f, h * 0.16f), CornerRadius(3f, 3f), style = Stroke(2f))
    // Ventilated top rib
    for (i in 0..2) {
        val vx = w * (0.60f + i * 0.08f)
        drawRect(Color.Black.copy(alpha = 0.7f), Offset(vx, y - h * 0.10f), Size(w * 0.04f, h * 0.04f))
    }
}

private fun DrawScope.drawRealisticM4(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.46f

    // Stock
    val stock = Path().apply {
        moveTo(w * 0.08f, y - h * 0.08f)
        lineTo(w * 0.24f, y - h * 0.06f)
        lineTo(w * 0.24f, y + h * 0.10f)
        lineTo(w * 0.08f, y + h * 0.18f)
        close()
    }
    drawPath(stock, poly)
    drawPath(stock, accent, style = Stroke(2f))

    // Receiver & Handguard
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.24f, y - h * 0.11f),
        size = Size(w * 0.44f, h * 0.21f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(accent, Offset(w * 0.24f, y - h * 0.11f), Size(w * 0.44f, h * 0.21f), CornerRadius(3f, 3f), style = Stroke(2f))

    // Red dot optic
    drawRoundRect(poly, Offset(w * 0.32f, y - h * 0.24f), Size(w * 0.16f, h * 0.12f), CornerRadius(3f, 3f))
    drawRoundRect(accent, Offset(w * 0.32f, y - h * 0.24f), Size(w * 0.16f, h * 0.12f), CornerRadius(3f, 3f), style = Stroke(1.8f))
    drawCircle(Color(0xFF38BDF8), radius = 3f, center = Offset(w * 0.40f, y - h * 0.18f))

    // Curved PMAG magazine
    val mag = Path().apply {
        moveTo(w * 0.44f, y + h * 0.10f)
        lineTo(w * 0.52f, y + h * 0.10f)
        lineTo(w * 0.55f, y + h * 0.35f)
        lineTo(w * 0.46f, y + h * 0.35f)
        close()
    }
    drawPath(mag, poly)
    drawPath(mag, accent, style = Stroke(2f))

    // Barrel & Flash Hider
    drawLine(light, Offset(w * 0.68f, y - h * 0.02f), Offset(w * 0.91f, y - h * 0.02f), strokeWidth = 5f, cap = StrokeCap.Round)
    drawRect(dark, Offset(w * 0.88f, y - h * 0.08f), Size(w * 0.06f, h * 0.12f))
    drawRect(accent, Offset(w * 0.88f, y - h * 0.08f), Size(w * 0.06f, h * 0.12f), style = Stroke(1.5f))
    // A2 Grip
    drawLine(poly, Offset(w * 0.34f, y + h * 0.10f), Offset(w * 0.29f, y + h * 0.32f), strokeWidth = 6f, cap = StrokeCap.Round)
}

private fun DrawScope.drawRealisticAk47(accent: Color, light: Color, dark: Color, poly: Color, brass: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.45f

    // Wood buttstock
    val stock = Path().apply {
        moveTo(w * 0.07f, y + h * 0.19f)
        lineTo(w * 0.26f, y - h * 0.05f)
        lineTo(w * 0.26f, y + h * 0.09f)
        lineTo(w * 0.09f, y + h * 0.27f)
        close()
    }
    drawPath(stock, Brush.verticalGradient(listOf(Color(0xFF8B4513), Color(0xFF5D2E0C))))
    drawPath(stock, accent, style = Stroke(2f))

    // Receiver
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.26f, y - h * 0.10f),
        size = Size(w * 0.38f, h * 0.20f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    drawRoundRect(accent, Offset(w * 0.26f, y - h * 0.10f), Size(w * 0.38f, h * 0.20f), CornerRadius(2f, 2f), style = Stroke(2f))

    // Steel banana magazine
    val mag = Path().apply {
        moveTo(w * 0.44f, y + h * 0.10f)
        lineTo(w * 0.52f, y + h * 0.10f)
        lineTo(w * 0.61f, y + h * 0.37f)
        lineTo(w * 0.50f, y + h * 0.39f)
        close()
    }
    drawPath(mag, Brush.linearGradient(listOf(Color(0xFF475569), Color(0xFF1E293B))))
    drawPath(mag, accent, style = Stroke(2f))

    // Barrel + Gas piston tube
    drawLine(light, Offset(w * 0.64f, y - h * 0.01f), Offset(w * 0.92f, y - h * 0.01f), strokeWidth = 4.5f, cap = StrokeCap.Round)
    drawLine(Color(0xFF8B4513), Offset(w * 0.64f, y - h * 0.08f), Offset(w * 0.78f, y - h * 0.08f), strokeWidth = 5f, cap = StrokeCap.Round)
    // Front sight post triangle
    drawLine(accent, Offset(w * 0.86f, y - h * 0.01f), Offset(w * 0.86f, y - h * 0.16f), strokeWidth = 2.8f)
}

private fun DrawScope.drawRealisticShotgun(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.48f

    // Stock
    val stock = Path().apply {
        moveTo(w * 0.06f, y + h * 0.19f)
        lineTo(w * 0.28f, y - h * 0.04f)
        lineTo(w * 0.32f, y + h * 0.10f)
        lineTo(w * 0.09f, y + h * 0.31f)
        close()
    }
    drawPath(stock, poly)
    drawPath(stock, accent, style = Stroke(2f))

    // Receiver
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.28f, y - h * 0.12f),
        size = Size(w * 0.25f, h * 0.23f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(accent, Offset(w * 0.28f, y - h * 0.12f), Size(w * 0.25f, h * 0.23f), CornerRadius(3f, 3f), style = Stroke(2f))

    // Heavy dual barrel & mag tube
    drawLine(light, Offset(w * 0.53f, y - h * 0.05f), Offset(w * 0.93f, y - h * 0.05f), strokeWidth = 5.5f, cap = StrokeCap.Round)
    drawLine(dark, Offset(w * 0.53f, y + h * 0.05f), Offset(w * 0.86f, y + h * 0.05f), strokeWidth = 4.2f)

    // Ribbed pump forend
    drawRoundRect(poly, Offset(w * 0.60f, y + h * 0.01f), Size(w * 0.17f, h * 0.14f), CornerRadius(3f, 3f))
    drawRoundRect(accent, Offset(w * 0.60f, y + h * 0.01f), Size(w * 0.17f, h * 0.14f), CornerRadius(3f, 3f), style = Stroke(1.8f))
}

private fun DrawScope.drawRealisticSpas(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.44f

    // Folding stamped top stock
    drawLine(light, Offset(w * 0.08f, y - h * 0.11f), Offset(w * 0.29f, y - h * 0.05f), strokeWidth = 3.6f)
    drawLine(light, Offset(w * 0.08f, y + h * 0.18f), Offset(w * 0.08f, y - h * 0.11f), strokeWidth = 3.6f)

    // Heatshield receiver
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.29f, y - h * 0.12f),
        size = Size(w * 0.58f, h * 0.21f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(accent, Offset(w * 0.29f, y - h * 0.12f), Size(w * 0.58f, h * 0.21f), CornerRadius(3f, 3f), style = Stroke(2f))
    for (i in 0..3) {
        val sx = w * (0.58f + i * 0.065f)
        drawRect(Color.Black.copy(alpha = 0.6f), Offset(sx, y - h * 0.06f), Size(w * 0.035f, h * 0.04f))
    }
    drawLine(poly, Offset(w * 0.35f, y + h * 0.09f), Offset(w * 0.29f, y + h * 0.32f), strokeWidth = 6f, cap = StrokeCap.Round)
}

private fun DrawScope.drawRealisticMp5(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.44f

    drawLine(light, Offset(w * 0.12f, y), Offset(w * 0.28f, y), strokeWidth = 3.2f)
    drawLine(light, Offset(w * 0.12f, y - h * 0.11f), Offset(w * 0.12f, y + h * 0.15f), strokeWidth = 3.8f)

    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.28f, y - h * 0.13f),
        size = Size(w * 0.42f, h * 0.24f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(accent, Offset(w * 0.28f, y - h * 0.13f), Size(w * 0.42f, h * 0.24f), CornerRadius(4f, 4f), style = Stroke(2f))

    // Curved MP5 mag
    val mag = Path().apply {
        moveTo(w * 0.48f, y + h * 0.11f)
        lineTo(w * 0.56f, y + h * 0.11f)
        lineTo(w * 0.59f, y + h * 0.36f)
        lineTo(w * 0.52f, y + h * 0.37f)
        close()
    }
    drawPath(mag, poly)
    drawPath(mag, accent, style = Stroke(1.8f))
    drawLine(poly, Offset(w * 0.36f, y + h * 0.11f), Offset(w * 0.32f, y + h * 0.34f), strokeWidth = 5.5f, cap = StrokeCap.Round)
}

private fun DrawScope.drawRealisticUzi(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.38f

    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.24f, y - h * 0.09f),
        size = Size(w * 0.46f, h * 0.25f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(accent, Offset(w * 0.24f, y - h * 0.09f), Size(w * 0.46f, h * 0.25f), CornerRadius(3f, 3f), style = Stroke(2f))
    drawRect(poly, Offset(w * 0.41f, y + h * 0.16f), Size(w * 0.12f, h * 0.40f))
    drawRect(accent, Offset(w * 0.41f, y + h * 0.16f), Size(w * 0.12f, h * 0.40f), style = Stroke(1.8f))
    drawLine(light, Offset(w * 0.70f, y + h * 0.02f), Offset(w * 0.86f, y + h * 0.02f), strokeWidth = 4.6f, cap = StrokeCap.Round)
}

private fun DrawScope.drawRealisticFamas(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.48f

    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.12f, y - h * 0.11f),
        size = Size(w * 0.62f, h * 0.23f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(accent, Offset(w * 0.12f, y - h * 0.11f), Size(w * 0.62f, h * 0.23f), CornerRadius(3f, 3f), style = Stroke(2f))

    // Bullpup handle
    val bridge = Path().apply {
        moveTo(w * 0.22f, y - h * 0.11f)
        lineTo(w * 0.26f, y - h * 0.30f)
        lineTo(w * 0.63f, y - h * 0.30f)
        lineTo(w * 0.67f, y - h * 0.11f)
    }
    drawPath(bridge, accent, style = Stroke(3.5f))
    drawRect(poly, Offset(w * 0.23f, y + h * 0.12f), Size(w * 0.09f, h * 0.26f))
    drawRect(accent, Offset(w * 0.23f, y + h * 0.12f), Size(w * 0.09f, h * 0.26f), style = Stroke(1.8f))
    drawLine(poly, Offset(w * 0.51f, y + h * 0.12f), Offset(w * 0.48f, y + h * 0.34f), strokeWidth = 5.5f, cap = StrokeCap.Round)
}

private fun DrawScope.drawRealisticM14(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.48f

    drawRoundRect(Color(0xFF5D2E0C), Offset(w * 0.07f, y - h * 0.04f), Size(w * 0.19f, h * 0.19f), CornerRadius(3f, 3f))
    drawRoundRect(accent, Offset(w * 0.07f, y - h * 0.04f), Size(w * 0.19f, h * 0.19f), CornerRadius(3f, 3f), style = Stroke(2f))

    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.26f, y - h * 0.09f),
        size = Size(w * 0.42f, h * 0.19f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(accent, Offset(w * 0.26f, y - h * 0.09f), Size(w * 0.42f, h * 0.19f), CornerRadius(3f, 3f), style = Stroke(2f))

    // Scope
    drawRoundRect(poly, Offset(w * 0.31f, y - h * 0.26f), Size(w * 0.28f, h * 0.11f), CornerRadius(4f, 4f))
    drawRoundRect(accent, Offset(w * 0.31f, y - h * 0.26f), Size(w * 0.28f, h * 0.11f), CornerRadius(4f, 4f), style = Stroke(2.2f))
    drawLine(light, Offset(w * 0.68f, y - h * 0.01f), Offset(w * 0.95f, y - h * 0.01f), strokeWidth = 4.2f, cap = StrokeCap.Round)
}

private fun DrawScope.drawRealisticP90(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.48f

    val body = Path().apply {
        moveTo(w * 0.14f, y - h * 0.10f)
        lineTo(w * 0.79f, y - h * 0.14f)
        lineTo(w * 0.81f, y + h * 0.10f)
        lineTo(w * 0.57f, y + h * 0.28f)
        lineTo(w * 0.14f, y + h * 0.24f)
        close()
    }
    drawPath(body, poly)
    drawPath(body, accent, style = Stroke(2.4f))

    // Translucent top mag with visible rounds
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(Color(0xFF38BDF8).copy(alpha = 0.5f), Color(0xFFF59E0B).copy(alpha = 0.7f))),
        topLeft = Offset(w * 0.28f, y - h * 0.23f),
        size = Size(w * 0.44f, h * 0.10f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(accent, Offset(w * 0.28f, y - h * 0.23f), Size(w * 0.44f, h * 0.10f), CornerRadius(3f, 3f), style = Stroke(1.8f))
}

private fun DrawScope.drawRealisticLmg(accent: Color, light: Color, dark: Color, poly: Color, brass: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.44f

    drawRoundRect(poly, Offset(w * 0.06f, y - h * 0.08f), Size(w * 0.19f, h * 0.23f), CornerRadius(3f, 3f))
    drawRoundRect(accent, Offset(w * 0.06f, y - h * 0.08f), Size(w * 0.19f, h * 0.23f), CornerRadius(3f, 3f), style = Stroke(2f))

    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.25f, y - h * 0.14f),
        size = Size(w * 0.46f, h * 0.25f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(accent, Offset(w * 0.25f, y - h * 0.14f), Size(w * 0.46f, h * 0.25f), CornerRadius(3f, 3f), style = Stroke(2.2f))

    // 100-round Ammo box
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF3F4E4F), Color(0xFF2C3639))),
        topLeft = Offset(w * 0.40f, y + h * 0.11f),
        size = Size(w * 0.19f, h * 0.27f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(accent, Offset(w * 0.40f, y + h * 0.11f), Size(w * 0.19f, h * 0.27f), CornerRadius(4f, 4f), style = Stroke(2f))

    // Heavy fluted barrel + bipod
    drawLine(light, Offset(w * 0.71f, y - h * 0.02f), Offset(w * 0.95f, y - h * 0.02f), strokeWidth = 5.5f, cap = StrokeCap.Round)
    drawLine(accent, Offset(w * 0.75f, y + h * 0.06f), Offset(w * 0.83f, y + h * 0.36f), strokeWidth = 3f, cap = StrokeCap.Round)
    drawLine(accent, Offset(w * 0.75f, y + h * 0.06f), Offset(w * 0.69f, y + h * 0.36f), strokeWidth = 3f, cap = StrokeCap.Round)
}

private fun DrawScope.drawRealisticBarrett(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.48f

    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.08f, y - h * 0.11f),
        size = Size(w * 0.46f, h * 0.23f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(accent, Offset(w * 0.08f, y - h * 0.11f), Size(w * 0.46f, h * 0.23f), CornerRadius(3f, 3f), style = Stroke(2.2f))

    // Sniper Optic
    drawRoundRect(poly, Offset(w * 0.26f, y - h * 0.28f), Size(w * 0.27f, h * 0.12f), CornerRadius(4f, 4f))
    drawRoundRect(accent, Offset(w * 0.26f, y - h * 0.28f), Size(w * 0.27f, h * 0.12f), CornerRadius(4f, 4f), style = Stroke(2.4f))

    // .50 BMG Heavy Box Mag
    drawRect(poly, Offset(w * 0.36f, y + h * 0.12f), Size(w * 0.13f, h * 0.23f))
    drawRect(accent, Offset(w * 0.36f, y + h * 0.12f), Size(w * 0.13f, h * 0.23f), style = Stroke(2f))

    // Arrowhead muzzle brake
    drawLine(light, Offset(w * 0.54f, y - h * 0.01f), Offset(w * 0.88f, y - h * 0.01f), strokeWidth = 5.2f)
    drawRect(dark, Offset(w * 0.88f, y - h * 0.11f), Size(w * 0.09f, h * 0.20f))
    drawRect(accent, Offset(w * 0.88f, y - h * 0.11f), Size(w * 0.09f, h * 0.20f), style = Stroke(2f))
}

private fun DrawScope.drawRealisticRpg(accent: Color, light: Color, dark: Color, poly: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.48f

    // Launch Tube
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.06f, y - h * 0.08f),
        size = Size(w * 0.69f, h * 0.15f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(accent, Offset(w * 0.06f, y - h * 0.08f), Size(w * 0.69f, h * 0.15f), CornerRadius(4f, 4f), style = Stroke(2.2f))

    // PG-7V Warhead
    val warhead = Path().apply {
        moveTo(w * 0.75f, y - h * 0.09f)
        lineTo(w * 0.83f, y - h * 0.21f)
        lineTo(w * 0.97f, y)
        lineTo(w * 0.83f, y + h * 0.21f)
        lineTo(w * 0.75f, y + h * 0.09f)
        close()
    }
    drawPath(warhead, Brush.linearGradient(listOf(Color(0xFF3F4E4F), Color(0xFF1E293B))))
    drawPath(warhead, accent, style = Stroke(2.2f))
    drawLine(accent, Offset(w * 0.39f, y + h * 0.07f), Offset(w * 0.36f, y + h * 0.32f), strokeWidth = 5f, cap = StrokeCap.Round)
}

private fun DrawScope.drawRealisticMinigun(accent: Color, light: Color, dark: Color, poly: Color, brass: Color) {
    val w = size.width
    val h = size.height
    val y = h * 0.48f

    // Motor body
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(light, dark)),
        topLeft = Offset(w * 0.16f, y - h * 0.19f),
        size = Size(w * 0.33f, h * 0.38f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(accent, Offset(w * 0.16f, y - h * 0.19f), Size(w * 0.33f, h * 0.38f), CornerRadius(6f, 6f), style = Stroke(2.4f))

    // 6-barrel Gatling cluster
    for (dy in listOf(-0.13f, -0.05f, 0.05f, 0.13f)) {
        drawLine(light, Offset(w * 0.49f, y + h * dy), Offset(w * 0.95f, y + h * dy), strokeWidth = 3.2f, cap = StrokeCap.Round)
    }
    drawLine(accent, Offset(w * 0.73f, y - h * 0.17f), Offset(w * 0.73f, y + h * 0.17f), strokeWidth = 3.2f)
    drawLine(accent, Offset(w * 0.91f, y - h * 0.17f), Offset(w * 0.91f, y + h * 0.17f), strokeWidth = 3.2f)
}

// -------------------------------------------------------------------------------------------------
// Realistic Armor & Boosts
// -------------------------------------------------------------------------------------------------

private fun DrawScope.drawRealisticArmor(kind: ArmorUpgradeKind, accent: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val stroke = Stroke(width = h * 0.045f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (kind) {
        ArmorUpgradeKind.KEVLAR_CARRIER -> {
            val vest = Path().apply {
                moveTo(cx - w * 0.24f, cy - h * 0.30f)
                lineTo(cx - w * 0.11f, cy - h * 0.30f)
                lineTo(cx - w * 0.08f, cy - h * 0.17f)
                lineTo(cx + w * 0.08f, cy - h * 0.17f)
                lineTo(cx + w * 0.11f, cy - h * 0.30f)
                lineTo(cx + w * 0.24f, cy - h * 0.30f)
                lineTo(cx + w * 0.30f, cy + h * 0.30f)
                lineTo(cx - w * 0.30f, cy + h * 0.30f)
                close()
            }
            drawPath(vest, Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B))))
            drawPath(vest, accent, style = stroke)
            // Ceramic trauma plate pocket with MOLLE loops
            drawRoundRect(
                color = accent.copy(alpha = 0.35f),
                topLeft = Offset(cx - w * 0.18f, cy - h * 0.05f),
                size = Size(w * 0.36f, h * 0.25f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawLine(accent, Offset(cx - w * 0.16f, cy + h * 0.07f), Offset(cx + w * 0.16f, cy + h * 0.07f), strokeWidth = 2.5f)
        }
        ArmorUpgradeKind.REACTIVE_PLATING -> {
            val shield = Path().apply {
                moveTo(cx, cy - h * 0.33f)
                lineTo(cx + w * 0.28f, cy - h * 0.20f)
                lineTo(cx + w * 0.23f, cy + h * 0.12f)
                lineTo(cx, cy + h * 0.34f)
                lineTo(cx - w * 0.23f, cy + h * 0.12f)
                lineTo(cx - w * 0.28f, cy - h * 0.20f)
                close()
            }
            drawPath(shield, Brush.radialGradient(listOf(accent.copy(alpha = 0.35f), Color(0xFF0F172A))))
            drawPath(shield, accent, style = stroke)
            // Chevrons
            val chev = Path().apply {
                moveTo(cx - w * 0.14f, cy - h * 0.06f)
                lineTo(cx, cy + h * 0.06f)
                lineTo(cx + w * 0.14f, cy - h * 0.06f)
            }
            drawPath(chev, accent, style = stroke)
        }
        ArmorUpgradeKind.SHIELD_CAPACITOR -> {
            val r = minOf(w, h) * 0.32f
            drawCircle(accent, r, Offset(cx, cy), style = stroke)
            drawCircle(accent.copy(alpha = 0.5f), r * 0.68f, Offset(cx, cy), style = Stroke(width = 2.4f))
            // Bolt
            val bolt = Path().apply {
                moveTo(cx + w * 0.04f, cy - h * 0.22f)
                lineTo(cx - w * 0.09f, cy + h * 0.02f)
                lineTo(cx + w * 0.01f, cy + h * 0.02f)
                lineTo(cx - w * 0.04f, cy + h * 0.22f)
                lineTo(cx + w * 0.09f, cy - h * 0.02f)
                lineTo(cx - w * 0.01f, cy - h * 0.02f)
                close()
            }
            drawPath(bolt, accent)
        }
    }
}

private fun DrawScope.drawRealisticHealthBoost(kind: HealthBoostKind, accent: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val stroke = Stroke(width = h * 0.044f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (kind) {
        HealthBoostKind.COMBAT_VITALITY -> {
            val r = minOf(w, h) * 0.30f
            drawCircle(accent.copy(alpha = 0.25f), r, Offset(cx, cy))
            drawCircle(accent, r, Offset(cx, cy), style = stroke)
            val arm = r * 0.55f
            val t = r * 0.26f
            drawRect(accent, Offset(cx - t * 0.5f, cy - arm), Size(t, arm * 2f))
            drawRect(accent, Offset(cx - arm, cy - t * 0.5f), Size(arm * 2f, t))
        }
        HealthBoostKind.MED_STIM_REGEN -> {
            val box = Offset(cx - w * 0.34f, cy - h * 0.26f)
            drawRoundRect(accent.copy(alpha = 0.2f), box, Size(w * 0.68f, h * 0.52f), CornerRadius(8f, 8f))
            drawRoundRect(accent, box, Size(w * 0.68f, h * 0.52f), CornerRadius(8f, 8f), style = stroke)
            val ecg = Path().apply {
                moveTo(cx - w * 0.28f, cy + h * 0.02f)
                lineTo(cx - w * 0.12f, cy + h * 0.02f)
                lineTo(cx - w * 0.05f, cy - h * 0.18f)
                lineTo(cx + w * 0.04f, cy + h * 0.18f)
                lineTo(cx + w * 0.11f, cy - h * 0.05f)
                lineTo(cx + w * 0.17f, cy + h * 0.02f)
                lineTo(cx + w * 0.28f, cy + h * 0.02f)
            }
            drawPath(ecg, accent, style = stroke)
        }
        HealthBoostKind.AUTO_MEDKIT -> {
            val mw = w * 0.58f
            val mh = h * 0.48f
            drawRoundRect(accent.copy(alpha = 0.25f), Offset(cx - mw * 0.5f, cy - mh * 0.46f), Size(mw, mh), CornerRadius(8f, 8f))
            drawRoundRect(accent, Offset(cx - mw * 0.5f, cy - mh * 0.46f), Size(mw, mh), CornerRadius(8f, 8f), style = stroke)
            val arm = mh * 0.28f
            val t = mh * 0.17f
            drawRect(accent, Offset(cx - t * 0.5f, cy - arm), Size(t, arm * 2f))
            drawRect(accent, Offset(cx - arm, cy - t * 0.5f), Size(arm * 2f, t))
        }
        HealthBoostKind.NANO_SHIELD_PACK -> {
            val hex = Path().apply {
                for (i in 0 until 6) {
                    val a = Math.toRadians((60 * i - 30).toDouble())
                    val px = cx + (cos(a) * w * 0.26f).toFloat()
                    val py = cy + (sin(a) * h * 0.34f).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(hex, accent.copy(alpha = 0.25f))
            drawPath(hex, accent, style = stroke)
            drawCircle(accent, minOf(w, h) * 0.12f, Offset(cx, cy))
        }
        HealthBoostKind.OVERCHARGE_CELL -> {
            val cw = w * 0.34f
            val ch = h * 0.56f
            drawRoundRect(accent.copy(alpha = 0.22f), Offset(cx - cw * 0.5f, cy - ch * 0.46f), Size(cw, ch), CornerRadius(6f, 6f))
            drawRoundRect(accent, Offset(cx - cw * 0.5f, cy - ch * 0.46f), Size(cw, ch), CornerRadius(6f, 6f), style = stroke)
            for (i in 0..2) {
                val by = cy + ch * (0.28f - i * 0.24f)
                drawRect(accent.copy(alpha = 0.85f), Offset(cx - cw * 0.30f, by - ch * 0.08f), Size(cw * 0.60f, ch * 0.14f))
            }
        }
    }
}
