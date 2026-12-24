package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.NowPlayingNotification
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalMuted

/**
 * Sleek, single-line compact dark sci-fi top-center notification (~30-36dp height)
 * shown briefly (~3s) whenever a new game soundtrack starts playing.
 * Strictly non-blocking: consumes zero touch/pointer events.
 */
@Composable
fun NowPlayingBanner(
    notification: NowPlayingNotification?,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    var lastRendered by remember { mutableStateOf<NowPlayingNotification?>(null) }
    if (notification != null) {
        lastRendered = notification
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(top = 6.dp, start = 12.dp, end = 12.dp)
    ) {
        AnimatedVisibility(
            visible = visible && notification != null,
            enter = fadeIn(animationSpec = tween(220)) +
                slideInVertically(animationSpec = tween(220)) { -it / 2 },
            exit = fadeOut(animationSpec = tween(280)) +
                slideOutVertically(animationSpec = tween(280)) { -it / 2 }
        ) {
            val active = notification ?: lastRendered
            if (active != null) {
                AnimatedContent(
                    targetState = active,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(120))
                    },
                    label = "now_playing_track_swap"
                ) { current ->
                    val track = current.track
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .heightIn(min = 30.dp, max = 36.dp)
                            .widthIn(min = 180.dp, max = 420.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x99050A10))
                            .border(
                                width = 0.5.dp,
                                color = TacticalCyan.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("now_playing_banner")
                    ) {
                        Text(
                            text = track.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = TacticalBone,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.testTag("now_playing_title")
                        )

                        Text(
                            text = "•",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalCyan.copy(alpha = 0.6f),
                                fontSize = 10.sp
                            )
                        )

                        Text(
                            text = track.composer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            modifier = Modifier.testTag("now_playing_composer")
                        )
                    }
                }
            }
        }
    }
}
