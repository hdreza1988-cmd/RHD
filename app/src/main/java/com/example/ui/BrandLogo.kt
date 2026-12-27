package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBone

/**
 * Display scale presets for the RHD 2D tactical wordmark.
 * Preserves the original RHD visual identity while giving the "2D" edition badge
 * clear legibility across mobile landscape screens.
 */
enum class Rhd2DBrandSize(
    val baseFontSize: TextUnit,
    val baseLineHeight: TextUnit,
    val baseLetterSpacing: TextUnit,
    val badgeFontSize: TextUnit,
    val badgeLetterSpacing: TextUnit,
    val badgeHorizontalPadding: Dp,
    val badgeVerticalPadding: Dp,
    val badgeCornerRadius: Dp,
    val badgeBorderWidth: Dp,
    val badgeBottomOffset: Dp,
    val itemSpacing: Dp,
    val tickLength: Dp
) {
    HERO(
        baseFontSize = 54.sp,
        baseLineHeight = 52.sp,
        baseLetterSpacing = 7.sp,
        badgeFontSize = 18.sp,
        badgeLetterSpacing = 1.6.sp,
        badgeHorizontalPadding = 10.dp,
        badgeVerticalPadding = 4.dp,
        badgeCornerRadius = 6.dp,
        badgeBorderWidth = 1.4.dp,
        badgeBottomOffset = 9.dp,
        itemSpacing = 10.dp,
        tickLength = 5.dp
    ),
    AUTH(
        baseFontSize = 48.sp,
        baseLineHeight = 46.sp,
        baseLetterSpacing = 6.sp,
        badgeFontSize = 16.sp,
        badgeLetterSpacing = 1.4.sp,
        badgeHorizontalPadding = 9.dp,
        badgeVerticalPadding = 3.5.dp,
        badgeCornerRadius = 6.dp,
        badgeBorderWidth = 1.3.dp,
        badgeBottomOffset = 8.dp,
        itemSpacing = 9.dp,
        tickLength = 4.5.dp
    ),
    MENU(
        baseFontSize = 38.sp,
        baseLineHeight = 36.sp,
        baseLetterSpacing = 6.sp,
        badgeFontSize = 13.5.sp,
        badgeLetterSpacing = 1.2.sp,
        badgeHorizontalPadding = 7.dp,
        badgeVerticalPadding = 2.5.dp,
        badgeCornerRadius = 5.dp,
        badgeBorderWidth = 1.2.dp,
        badgeBottomOffset = 6.dp,
        itemSpacing = 7.dp,
        tickLength = 3.5.dp
    ),
    COMPACT(
        baseFontSize = 14.sp,
        baseLineHeight = 14.sp,
        baseLetterSpacing = 2.sp,
        badgeFontSize = 8.5.sp,
        badgeLetterSpacing = 0.7.sp,
        badgeHorizontalPadding = 4.5.dp,
        badgeVerticalPadding = 1.5.dp,
        badgeCornerRadius = 4.dp,
        badgeBorderWidth = 0.9.dp,
        badgeBottomOffset = 1.dp,
        itemSpacing = 4.dp,
        tickLength = 0.dp
    )
}

/**
 * Reusable RHD 2D brand wordmark combining the bold bone "RHD" logotype
 * with a crisp tactical amber "2D" edition badge.
 *
 * When [wordmarkTestTag] is placed directly on the base Text node, automated
 * layout and font-size assertions targeting that tag continue to resolve cleanly.
 */
@Composable
fun Rhd2DBrandWordmark(
    size: Rhd2DBrandSize,
    modifier: Modifier = Modifier,
    wordmarkTestTag: String? = null,
    badgeTestTag: String? = null
) {
    val fullName = stringResource(R.string.app_name)
    val baseWord = stringResource(R.string.brand_wordmark_base)
    val editionLabel = stringResource(R.string.brand_edition_2d)
    val badgeShape = RoundedCornerShape(size.badgeCornerRadius)

    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(size.itemSpacing),
        modifier = modifier.semantics {
            contentDescription = fullName
        }
    ) {
        Text(
            text = baseWord,
            maxLines = 1,
            style = MaterialTheme.typography.displayLarge.copy(
                color = TacticalBone,
                fontSize = size.baseFontSize,
                lineHeight = size.baseLineHeight,
                letterSpacing = size.baseLetterSpacing,
                fontWeight = FontWeight.ExtraBold
            ),
            modifier = if (wordmarkTestTag != null) {
                Modifier.testTag(wordmarkTestTag)
            } else {
                Modifier
            }
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(bottom = size.badgeBottomOffset)
                .then(
                    if (size.tickLength > 0.dp) {
                        Modifier.drawBehind {
                            val t = size.tickLength.toPx()
                            val stroke = 1.3.dp.toPx()
                            val accent = TacticalAmberBright.copy(alpha = 0.85f)
                            // Top-left & bottom-right tactical corner ticks
                            drawLine(accent, Offset(-2f, 0f), Offset(-2f + t, 0f), strokeWidth = stroke)
                            drawLine(accent, Offset(this.size.width + 2f - t, this.size.height), Offset(this.size.width + 2f, this.size.height), strokeWidth = stroke)
                        }
                    } else {
                        Modifier
                    }
                )
                .clip(badgeShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            TacticalAmber.copy(alpha = 0.30f),
                            TacticalAmberBright.copy(alpha = 0.14f)
                        )
                    )
                )
                .border(
                    width = size.badgeBorderWidth,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            TacticalAmberBright.copy(alpha = 0.95f),
                            TacticalAmber.copy(alpha = 0.65f)
                        )
                    ),
                    shape = badgeShape
                )
                .padding(
                    horizontal = size.badgeHorizontalPadding,
                    vertical = size.badgeVerticalPadding
                )
                .then(
                    if (badgeTestTag != null) {
                        Modifier.testTag(badgeTestTag)
                    } else {
                        Modifier
                    }
                )
        ) {
            Text(
                text = editionLabel,
                maxLines = 1,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = TacticalAmberBright,
                    fontSize = size.badgeFontSize,
                    lineHeight = size.badgeFontSize,
                    letterSpacing = size.badgeLetterSpacing,
                    fontWeight = FontWeight.Black
                )
            )
        }
    }
}

/**
 * Compact subtle RHD 2D badge suitable for modal headers and pause overlays.
 */
@Composable
fun Rhd2DHeaderBadge(
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val fullName = stringResource(R.string.app_name)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xA60E1318))
            .border(0.8.dp, TacticalAmber.copy(alpha = 0.5f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .semantics { contentDescription = fullName }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Rhd2DBrandWordmark(size = Rhd2DBrandSize.COMPACT)
    }
}
