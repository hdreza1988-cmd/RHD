package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GraphicsPreset
import com.example.game.WeaponType
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSurface
import kotlin.math.PI
import kotlin.math.min

/**
 * Sandbox-only cosmetic preview & side-by-side comparison panel.
 * Allows switching freely between all equipment entries without spending credits
 * or unlocking progression items, while showing the shared 2D catalog asset
 * directly beside the character's live top-down held-item appearance.
 */
@Composable
fun SandboxCosmeticPreviewOverlay(
    equippedWeapon: WeaponType,
    previewWeapon: WeaponType?,
    graphicsPreset: GraphicsPreset,
    onSelectWeapon: (WeaponType?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeWeapon = previewWeapon ?: equippedWeapon
    val isPreviewOverride = previewWeapon != null && previewWeapon != equippedWeapon
    var directionStep by remember { mutableIntStateOf(0) }
    val directionLabels = remember { listOf("E", "SE", "S", "SW", "W", "NW", "N", "NE") }
    val previewAngleRad = remember(directionStep) { (directionStep * (PI / 4.0)).toFloat() }
    val entries = remember { WeaponType.entries.toList() }

    val closeDesc = stringResource(R.string.sandbox_cosmetic_close_desc)
    val resetDesc = stringResource(R.string.sandbox_cosmetic_reset_desc)
    val rotateDesc = stringResource(R.string.sandbox_cosmetic_rotate_desc)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xA6070A0E))
            .clickable(enabled = true, onClick = {})
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("sandbox_cosmetic_overlay")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 880.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(TacticalSurface.copy(alpha = 0.97f))
                .border(1.1.dp, TacticalBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Filled.Checkroom,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(18.dp)
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = stringResource(R.string.sandbox_cosmetic_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = TacticalBone,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.1.sp
                        )
                    )
                    Text(
                        text = stringResource(R.string.sandbox_cosmetic_subtitle, entries.size),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalCyan,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.5.sp
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(TacticalBg)
                        .border(0.8.dp, TacticalEmerald.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.sandbox_cosmetic_free_badge),
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalEmerald,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        )
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            enabled = isPreviewOverride,
                            role = Role.Button,
                            onClickLabel = resetDesc,
                            onClick = { onSelectWeapon(null) }
                        )
                        .semantics { contentDescription = resetDesc }
                        .testTag("cosmetic_reset_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isPreviewOverride) TacticalAmber.copy(alpha = 0.16f) else TacticalBg.copy(alpha = 0.55f))
                            .border(
                                0.9.dp,
                                if (isPreviewOverride) TacticalAmberBright else TacticalBorder.copy(alpha = 0.45f),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 9.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = if (isPreviewOverride) TacticalAmberBright else TacticalMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.sandbox_cosmetic_reset),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isPreviewOverride) TacticalAmberBright else TacticalMuted,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = closeDesc,
                            onClick = onClose
                        )
                        .semantics { contentDescription = closeDesc }
                        .testTag("cosmetic_close_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(TacticalBg)
                            .border(0.9.dp, TacticalBorder, RoundedCornerShape(8.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = TacticalBone,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Side-by-side comparison panel: Catalog Asset beside In-Game Character Appearance
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cosmetic_comparison_panel")
            ) {
                val sideBySide = maxWidth >= 460.dp
                if (sideBySide) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CatalogComparisonCard(
                            weapon = activeWeapon,
                            isPreviewOverride = isPreviewOverride,
                            isEquipped = activeWeapon == equippedWeapon,
                            modifier = Modifier.weight(1f)
                        )
                        InGameHeldComparisonCard(
                            weapon = activeWeapon,
                            previewAngleRad = previewAngleRad,
                            directionLabel = directionLabels[directionStep],
                            graphicsPreset = graphicsPreset,
                            rotateDesc = rotateDesc,
                            onRotate = { directionStep = (directionStep + 1) % directionLabels.size },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CatalogComparisonCard(
                            weapon = activeWeapon,
                            isPreviewOverride = isPreviewOverride,
                            isEquipped = activeWeapon == equippedWeapon,
                            modifier = Modifier.fillMaxWidth()
                        )
                        InGameHeldComparisonCard(
                            weapon = activeWeapon,
                            previewAngleRad = previewAngleRad,
                            directionLabel = directionLabels[directionStep],
                            graphicsPreset = graphicsPreset,
                            rotateDesc = rotateDesc,
                            onRotate = { directionStep = (directionStep + 1) % directionLabels.size },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Horizontal catalog strip of all 15 equipment entries unlocked for Sandbox preview
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cosmetic_catalog_list")
            ) {
                items(entries, key = { it.cosmeticAssetId }) { item ->
                    val isSelected = item == activeWeapon
                    val isEquipped = item == equippedWeapon
                    val cardAccent = when {
                        isSelected && isPreviewOverride -> TacticalAmberBright
                        isSelected -> TacticalCyan
                        isEquipped -> TacticalEmerald
                        else -> Color(0xFF64748B)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .width(96.dp)
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSelected) Color(0xFF17212B) else TacticalBg)
                            .border(
                                width = if (isSelected) 1.5.dp else 0.9.dp,
                                color = if (isSelected) cardAccent else TacticalBorder,
                                shape = RoundedCornerShape(9.dp)
                            )
                            .clickable(
                                role = Role.Button,
                                onClickLabel = item.displayName,
                                onClick = {
                                    onSelectWeapon(item)
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("cosmetic_item_${item.cosmeticAssetId}")
                    ) {
                        WeaponBlueprintIcon(
                            weapon = item,
                            accent = cardAccent,
                            locked = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        )
                        Text(
                            text = item.shortName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalBone,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                        Text(
                            text = when {
                                isSelected && isPreviewOverride -> stringResource(R.string.sandbox_cosmetic_status_previewing)
                                isEquipped -> stringResource(R.string.sandbox_cosmetic_status_equipped)
                                else -> item.roleLabel
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = cardAccent,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogComparisonCard(
    weapon: WeaponType,
    isPreviewOverride: Boolean,
    isEquipped: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = if (isPreviewOverride) TacticalAmberBright else TacticalCyan
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(TacticalBg)
            .border(0.9.dp, TacticalBorder, RoundedCornerShape(10.dp))
            .padding(10.dp)
            .testTag("cosmetic_catalog_comparison_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(
                text = stringResource(R.string.sandbox_cosmetic_catalog_label),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
            )
            Text(
                text = weapon.cosmeticAssetId,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalMuted,
                    fontSize = 8.sp
                ),
                modifier = Modifier.testTag("cosmetic_active_asset_id")
            )
        }

        WeaponBlueprintIcon(
            weapon = weapon,
            accent = accent,
            locked = false,
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = weapon.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    ),
                    modifier = Modifier.testTag("cosmetic_active_weapon_name")
                )
                Text(
                    text = "${weapon.roleLabel} • ${weapon.caliber}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalMuted,
                        fontSize = 9.sp
                    )
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(0.7.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = when {
                        isPreviewOverride -> stringResource(R.string.sandbox_cosmetic_status_previewing)
                        isEquipped -> stringResource(R.string.sandbox_cosmetic_status_equipped)
                        else -> stringResource(R.string.sandbox_cosmetic_status_sandbox_free)
                    },
                    maxLines = 1,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = accent,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

@Composable
private fun InGameHeldComparisonCard(
    weapon: WeaponType,
    previewAngleRad: Float,
    directionLabel: String,
    graphicsPreset: GraphicsPreset,
    rotateDesc: String,
    onRotate: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(TacticalBg)
            .border(0.9.dp, TacticalBorder, RoundedCornerShape(10.dp))
            .padding(10.dp)
            .testTag("cosmetic_ingame_comparison_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.sandbox_cosmetic_ingame_label),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalAmberBright,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = rotateDesc,
                        onClick = onRotate
                    )
                    .semantics { contentDescription = rotateDesc }
                    .testTag("cosmetic_rotate_preview_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(TacticalSurface)
                        .border(0.8.dp, TacticalBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.RotateRight,
                        contentDescription = null,
                        tint = TacticalAmberBright,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = directionLabel,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalBone,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        // Split desert sand / dark slate floor behind the top-down operator preview
        // so charcoal, olive, warm brown, and brushed steel contrast cleanly across grounds.
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(0.7.dp, TacticalBorder.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                .testTag("cosmetic_ingame_operator_canvas")
        ) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val halfW = size.width * 0.5f
            drawRect(color = Color(0xFFCDB48D), topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(halfW, size.height))
            drawRect(color = Color(0xFF1F2730), topLeft = Offset(halfW, 0f), size = androidx.compose.ui.geometry.Size(size.width - halfW, size.height))
            drawLine(
                color = Color(0x40FFFFFF),
                start = Offset(halfW, 0f),
                end = Offset(halfW, size.height),
                strokeWidth = 1f
            )

            val scale = (min(size.width, size.height) / 68f).coerceIn(1.15f, 2.4f)
            drawIntoCanvas { canvas ->
                Stage1OperatorRenderer.drawCosmeticOperatorPreview(
                    canvas = canvas.nativeCanvas,
                    weapon = weapon,
                    centerX = size.width * 0.5f,
                    centerY = size.height * 0.5f,
                    visualScale = scale,
                    aimAngleRad = previewAngleRad,
                    bodyAngleRad = previewAngleRad,
                    graphicsPreset = graphicsPreset
                )
            }
        }

        Text(
            text = "${weapon.specialTitle} • ${weapon.magSize} RND",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalMuted,
                fontSize = 9.sp
            )
        )
    }
}
