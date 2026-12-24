package com.example.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.LoadingState
import com.example.ui.theme.*

@Composable
fun LoadingOverlay(
    state: LoadingState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "loading_fx")
    val radarSweep by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_sweep"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Dramatic darkened hero background
        Image(
            painter = painterResource(id = R.drawable.img_rhd_hero_1797702205540),
            contentDescription = stringResource(R.string.hero_art_desc),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xC212171B),
                            Color(0xEE0C1013)
                        )
                    )
                )
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 32.dp, vertical = 20.dp)
        ) {
            when (state) {
                is LoadingState.ConnectionFailed -> {
                    ConnectionFailedCard(
                        message = stringResource(
                            if (state.isReconnect) R.string.error_connection_lost_message
                            else R.string.error_connection_message
                        ),
                        isRetrying = false,
                        onRetry = onRetry
                    )
                }

                else -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.widthIn(min = 320.dp, max = 460.dp)
                    ) {
                        // Animated tactical radar emblem
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(92.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                if (size.width <= 1f || size.height <= 1f) return@Canvas
                                val c = Offset(size.width / 2f, size.height / 2f)
                                val r = size.minDimension / 2f - 4f
                                drawCircle(TacticalAmber.copy(alpha = 0.22f), r, c, style = Stroke(2f))
                                drawCircle(TacticalAmber.copy(alpha = 0.16f), r * 0.62f, c, style = Stroke(1.2f))
                                drawLine(TacticalAmber.copy(alpha = 0.16f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1f)
                                drawLine(TacticalAmber.copy(alpha = 0.16f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1f)
                                rotate(degrees = radarSweep, pivot = c) {
                                    drawArc(
                                        brush = Brush.sweepGradient(
                                            0.0f to Color.Transparent,
                                            0.78f to Color.Transparent,
                                            1.0f to TacticalAmberBright.copy(alpha = 0.65f)
                                        ),
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = true
                                    )
                                }
                                drawCircle(TacticalAmberBright.copy(alpha = pulse), 4.5f, c)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayLarge.copy(
                                color = TacticalBone,
                                fontSize = 58.sp,
                                lineHeight = 58.sp,
                                letterSpacing = 8.sp
                            )
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        val statusText = when (state) {
                            is LoadingState.CheckingConnection -> stringResource(R.string.loading_checking_connection)
                            is LoadingState.LoadingAssets -> stringResource(state.statusRes)
                            is LoadingState.Ready -> stringResource(R.string.loading_ready)
                            is LoadingState.ConnectionFailed -> stringResource(R.string.error_connection_failed)
                        }
                        val targetProgress = when (state) {
                            is LoadingState.CheckingConnection -> 0.08f
                            is LoadingState.LoadingAssets -> state.progress.coerceIn(0f, 1f)
                            is LoadingState.Ready -> 1f
                            is LoadingState.ConnectionFailed -> 0f
                        }
                        val smoothProgress by animateFloatAsState(
                            targetValue = targetProgress,
                            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                            label = "loading_progress"
                        )

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp, bottom = 6.dp)
                        ) {
                            Text(
                                text = statusText.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalAmberBright.copy(alpha = 0.9f),
                                    letterSpacing = 1.4.sp
                                )
                            )
                            Text(
                                text = "${(smoothProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalBone,
                                    letterSpacing = 1.2.sp
                                )
                            )
                        }

                        // Sleek tactical progress bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(TacticalBg.copy(alpha = 0.9f))
                                .border(1.dp, TacticalBorder, RoundedCornerShape(4.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(smoothProgress.coerceIn(0.02f, 1f))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(TacticalAmberDark, TacticalAmber, TacticalAmberBright)
                                        )
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConnectionLostOverlay(
    isRetrying: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xDD0C0F12))
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(24.dp)
    ) {
        ConnectionFailedCard(
            message = stringResource(R.string.error_connection_lost_message),
            isRetrying = isRetrying,
            onRetry = onRetry
        )
    }
}

@Composable
private fun ConnectionFailedCard(
    message: String,
    isRetrying: Boolean,
    onRetry: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .widthIn(min = 340.dp, max = 440.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(TacticalSurface.copy(alpha = 0.96f))
            .border(1.5.dp, TacticalCrimson.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
            .padding(horizontal = 28.dp, vertical = 24.dp)
            .testTag("connection_failed_card")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(TacticalCrimson.copy(alpha = 0.16f))
                .border(1.dp, TacticalCrimson.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
        ) {
            Icon(
                imageVector = Icons.Filled.WifiOff,
                contentDescription = stringResource(R.string.error_connection_failed),
                tint = TacticalCrimson,
                modifier = Modifier.size(30.dp)
            )
        }

        Text(
            text = stringResource(R.string.error_connection_failed),
            style = MaterialTheme.typography.headlineSmall.copy(
                color = TacticalCrimson,
                letterSpacing = 2.4.sp
            )
        )

        Text(
            text = message,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = TacticalMuted,
                lineHeight = 19.sp
            )
        )

        Spacer(modifier = Modifier.height(2.dp))

        Button(
            onClick = onRetry,
            enabled = !isRetrying,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TacticalAmber,
                contentColor = TacticalBg
            ),
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("retry_connection_button")
        ) {
            if (isRetrying) {
                CircularProgressIndicator(
                    color = TacticalBg,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_retry),
                style = MaterialTheme.typography.labelLarge.copy(
                    color = TacticalBg,
                    letterSpacing = 2.sp
                )
            )
        }
    }
}
