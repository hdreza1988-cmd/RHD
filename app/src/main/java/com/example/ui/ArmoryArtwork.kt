package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.ArmorUpgradeKind
import com.example.game.GearRarity
import com.example.game.GearSlot
import com.example.game.HealthBoostKind
import com.example.game.WeaponType
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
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
    val sharedBitmap = remember(weapon) { Stage1WeaponSpriteCache.sharedImageBitmap(weapon) }
    val sharedLayer = remember(weapon) { Stage1WeaponSpriteCache.sharedLayer(weapon) }
    val lengthFillFraction = remember(weapon) {
        when (weapon) {
            WeaponType.PISTOL, WeaponType.REVOLVER -> 0.68f
            WeaponType.UZI -> 0.72f
            WeaponType.MP5, WeaponType.P90 -> 0.80f
            WeaponType.BARRETT_M82, WeaponType.RPG7 -> 0.90f
            else -> 0.84f
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0F1418))
            .semantics { contentDescription = weapon.displayName }
            .testTag("weapon_asset_${weapon.cosmeticAssetId}")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas

            // Soft grounded ambient vignette so charcoal/olive/steel reads cleanly in every tile
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (locked) 0.08f else 0.17f),
                        Color(0xFF141A20),
                        Color(0xFF0B0F13)
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = maxOf(size.width, size.height) * 0.72f
                )
            )
            drawTacticalGrid(accent.copy(alpha = if (locked) 0.04f else 0.09f))

            // Render the exact shared 2D top-down artwork centered horizontally with preserved aspect ratio
            val aspect = (sharedLayer.worldWidth / sharedLayer.worldHeight.coerceAtLeast(1f))
                .coerceAtLeast(0.5f)
            val maxW = size.width * lengthFillFraction
            val maxH = size.height * 0.60f
            val scale = min(maxW / aspect, maxH)
            val drawW = (aspect * scale).roundToInt().coerceAtLeast(1)
            val drawH = scale.roundToInt().coerceAtLeast(1)
            val dstLeft = ((size.width - drawW) * 0.5f).roundToInt()
            val dstTop = ((size.height - drawH) * 0.5f).roundToInt()

            drawImage(
                image = sharedBitmap,
                dstOffset = IntOffset(dstLeft, dstTop),
                dstSize = IntSize(drawW, drawH),
                alpha = if (locked) 0.44f else 1f,
                filterQuality = FilterQuality.High
            )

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
                    .background(Color.Black.copy(alpha = 0.46f))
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
