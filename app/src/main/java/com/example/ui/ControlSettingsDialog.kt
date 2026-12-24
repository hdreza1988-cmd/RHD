package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.MovementControlMode
import com.example.game.ShootingControlMode
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSurface

/**
 * Reusable selector rows for choosing Movement (Fixed / Floating / Drag)
 * and Shooting (Auto / Manual) controls.
 */
@Composable
fun ControlSettingsSelector(
    movementMode: MovementControlMode,
    shootingMode: ShootingControlMode,
    onSelectMovementMode: (MovementControlMode) -> Unit,
    onSelectShootingMode: (ShootingControlMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.label_movement),
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalMuted,
                letterSpacing = 1.2.sp,
                fontSize = 9.sp
            )
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            MovementControlMode.entries.forEach { mode ->
                val selected = mode == movementMode
                ControlOptionPill(
                    label = mode.label,
                    selected = selected,
                    accentColor = TacticalAmber,
                    onClick = { onSelectMovementMode(mode) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("move_mode_${mode.name.lowercase()}")
                )
            }
        }

        Text(
            text = stringResource(R.string.label_shooting),
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalMuted,
                letterSpacing = 1.2.sp,
                fontSize = 9.sp
            )
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ShootingControlMode.entries.forEach { mode ->
                val selected = mode == shootingMode
                ControlOptionPill(
                    label = mode.label,
                    selected = selected,
                    accentColor = TacticalCyan,
                    onClick = { onSelectShootingMode(mode) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shoot_mode_${mode.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun ControlOptionPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) accentColor.copy(alpha = 0.22f)
                else TacticalBg.copy(alpha = 0.72f)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accentColor else TacticalBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (selected) accentColor else TacticalBone.copy(alpha = 0.76f),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp
            )
        )
    }
}

/**
 * Full-screen dimmed tactical dialog for editing controls from the Title Menu.
 */
@Composable
fun ControlSettingsModal(
    movementMode: MovementControlMode,
    shootingMode: ShootingControlMode,
    onSelectMovementMode: (MovementControlMode) -> Unit,
    onSelectShootingMode: (ShootingControlMode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xC20B0F13))
            .clickable(onClick = onDismiss)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .widthIn(min = 310.dp, max = 390.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xF6161C22))
                .border(1.dp, TacticalAmber.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                .clickable(enabled = false, onClick = {})
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("controls_settings_modal")
        ) {
            Text(
                text = stringResource(R.string.title_controls),
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TacticalAmberBright,
                    fontSize = 19.sp,
                    letterSpacing = 1.8.sp
                )
            )

            ControlSettingsSelector(
                movementMode = movementMode,
                shootingMode = shootingMode,
                onSelectMovementMode = onSelectMovementMode,
                onSelectShootingMode = onSelectShootingMode
            )

            val moveHint = when (movementMode) {
                MovementControlMode.FIXED_JOYSTICK -> "Stationary pad at bottom-left."
                MovementControlMode.FLOATING_JOYSTICK -> "Joystick appears where you touch."
                MovementControlMode.NO_JOYSTICK -> "Touch and drag anywhere to move."
            }
            val shootHint = when (shootingMode) {
                ShootingControlMode.AUTO -> "Fires automatically at locked targets in range."
                ShootingControlMode.MANUAL -> "Hold the FIRE button to shoot."
            }
            Text(
                text = "$moveHint $shootHint",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = TacticalMuted,
                    fontSize = 11.5.sp
                )
            )

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TacticalAmber,
                    contentColor = TacticalBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("controls_done_button")
            ) {
                Text(
                    text = stringResource(R.string.action_done),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp)
                )
            }
        }
    }
}
