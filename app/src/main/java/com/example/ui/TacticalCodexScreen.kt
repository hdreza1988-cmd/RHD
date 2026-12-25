package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.EnemyKind

data class CodexEntry(
    val kind: EnemyKind,
    val title: String,
    val threatTier: String,
    val armorType: String,
    val patternName: String,
    val lore: String
)

val TacticalCodexEntries = listOf(
    CodexEntry(
        kind = EnemyKind.PULSE,
        title = "PULSE CASTER",
        threatTier = "Alpha",
        armorType = "Titanium Resonator",
        patternName = "Expanding Energy Ring",
        lore = "Utilizes hypersonic acoustic resonance arrays to shatter kinetic armor shields in close combat. Streamlined silhouette with circular acoustic resonator accents."
    ),
    CodexEntry(
        kind = EnemyKind.ORB,
        title = "ORB WEAVER",
        threatTier = "Alpha",
        armorType = "Porcelain Ceramic",
        patternName = "Slow Glowing Energy Orb",
        lore = "Cradles captive high-yield plasma orbs in stabilizing porcelain claws for deliberate perimeter denial. Rounded protective body panels shield its core."
    ),
    CodexEntry(
        kind = EnemyKind.SPARK,
        title = "SPARK COIL",
        threatTier = "Beta",
        armorType = "Carbon Slate Hull",
        patternName = "Zigzag Energy Effect",
        lore = "Deploys twin oversized burnished copper Tesla induction barrels discharging crackling zigzag lightning arcs across narrow corridors. Angular silhouette with bright electric accents."
    ),
    CodexEntry(
        kind = EnemyKind.GLYPH,
        title = "GLYPH SCRIBE",
        threatTier = "Beta",
        armorType = "Velvet Indigolite",
        patternName = "Delayed Ground Sigil Field",
        lore = "Etches royal indigo energy sigils onto terrain surfaces, detonating localized spatial energy matrices after a timed delay. Features intricate engraved geometric patterns."
    ),
    CodexEntry(
        kind = EnemyKind.MIST,
        title = "MIST ALCHEMIST",
        threatTier = "Beta",
        armorType = "Hazmat Rubber Shell",
        patternName = "Temporary Energy Cloud",
        lore = "Carries pressurized bio-vapor domes that vent caustic green energy mist to obscure hostile movement and corrode armor. Wrapped in layered weathered fabric and rubber."
    ),
    CodexEntry(
        kind = EnemyKind.BOUNCE,
        title = "BOUNCE STRIKER",
        threatTier = "Gamma",
        armorType = "Gunmetal Gyro-Core",
        patternName = "Bouncing Energy Sphere",
        lore = "Houses a round gunmetal gyro-core encircled by kinetic shock pads that reflect high-velocity energy spheres off tactical walls. Compact rounded proportions."
    ),
    CodexEntry(
        kind = EnemyKind.ARC,
        title = "ARC BLADE",
        threatTier = "Gamma",
        armorType = "Lacquered Cobalt",
        patternName = "Crescent Energy Sweep",
        lore = "Elite duelist equipped with wide swept chrome crescent scythe-wings delivering sweeping energy blade arcs in fast lunges. Curved armor panels maximize aerodynamic glide."
    ),
    CodexEntry(
        kind = EnemyKind.SPLIT,
        title = "SPLIT PRISM",
        threatTier = "Delta",
        armorType = "Dark Bronze Frame",
        patternName = "Branching Energy Effect",
        lore = "Houses a 3-pointed faceted amber quartz tri-star prism that splits incoming or outgoing energy projectiles into multi-vector tracking beams. Segmented clothing and armor plates."
    ),
    CodexEntry(
        kind = EnemyKind.WISP,
        title = "WISP KEEPER",
        threatTier = "Delta",
        armorType = "Silk Pearl Cage",
        patternName = "Homing Light Mote",
        lore = "Delicate lantern sprite carrying warm ivory gold filigree cages that emit gentle homing light motes tracking targets over distance. Light silhouette with flowing visual details."
    ),
    CodexEntry(
        kind = EnemyKind.NOVA,
        title = "NOVA WARDEN",
        threatTier = "Omega",
        armorType = "Obsidian Star-Fortress",
        patternName = "Large Temporary Energy Pulse",
        lore = "Imposing 6-petal star-fortress dreadnought channeling massive core reactor pressure into cataclysmic supernova shockwaves. Distinctive heavy armor and radiating heat-sinks."
    )
)

@Composable
fun TacticalCodexScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgDark = Color(0xFF0F1218)
    val cardBg = Color(0xE61B222C)
    val cardBorder = Color(0x5CE2E8F0)
    val amber = Color(0xFFF59E0B)
    val cyan = Color(0xFF38BDF8)
    val bone = Color(0xFFE2E8F0)

    Surface(
        modifier = modifier.fillMaxSize(),
        color = bgDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x33FFFFFF))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = bone
                        )
                    }
                    Column {
                        Text(
                            text = "TACTICAL ENEMY CODEX",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = amber,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.sp
                            )
                        )
                        Text(
                            text = "Archival Intelligence & Threat Profiles — Chapter 1 Deployed Archive",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Scrollable List of Codex Entries
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(TacticalCodexEntries) { entry ->
                    CodexCard(entry = entry, cardBg = cardBg, cardBorder = cardBorder, amber = amber, cyan = cyan, bone = bone)
                }
            }
        }
    }
}

@Composable
private fun CodexCard(
    entry: CodexEntry,
    cardBg: Color,
    cardBorder: Color,
    amber: Color,
    cyan: Color,
    bone: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = bone,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CodexBadge(label = "Tier: ${entry.threatTier}", color = amber)
                CodexBadge(label = entry.armorType, color = cyan)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Attack Pattern: ${entry.patternName}",
            style = MaterialTheme.typography.bodySmall.copy(
                color = Color(0xFFCBD5E1),
                fontWeight = FontWeight.SemiBold
            )
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = entry.lore,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = Color(0xFF94A3B8),
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        )
    }
}

@Composable
private fun CodexBadge(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .border(0.8.dp, color.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = color,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}
