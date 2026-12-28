package com.github.damontecres.wholphin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Icon
import com.github.damontecres.wholphin.ui.playOnClickSound
import com.github.damontecres.wholphin.ui.playSoundOnFocus
import kotlin.math.roundToInt

internal val EmptyCsfdStarColor = Color(0xFF6B6B6B)

/** Where the cursor starts when there is no rating yet: 3 stars, so every rating is at most 6 presses away */
internal const val DEFAULT_CSFD_STARS = 3f

/** How much of the star [index] (1-5) is filled for a rating of [stars]: 0, .5 or 1 */
internal fun starFill(
    stars: Float?,
    index: Int,
): Float = ((stars ?: 0f) - (index - 1)).coerceIn(0f, 1f)

/** A rating as its number of half stars, 0 ("odpad") to 10 */
internal fun halfSteps(stars: Float): Int = (stars * 2).roundToInt().coerceIn(0, 10)

/**
 * Five ČSFD stars rated by half stars: left/right moves by a half, the star under the cursor is highlighted. To be put
 * into a focusable group, which decides where the focus enters.
 *
 * @param shown the rating to draw, 0 or null = all grey
 * @param focusedStars the choice under the cursor, highlighted
 * @param focusRequesters one for each half, the first is for .5 star
 * @param onFocused called with the choice and whether it got (or lost) the focus
 */
@Composable
internal fun CsfdStars(
    shown: Float?,
    focusedStars: Float?,
    focusRequesters: List<FocusRequester>,
    onFocused: (Float, Boolean) -> Unit,
    onClick: (Float) -> Unit,
    cellSize: Dp,
    starSize: Dp,
) {
    for (i in 1..5) {
        val focused = focusedStars != null && focusedStars > i - 1 && focusedStars <= i
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(cellSize)
                    .clip(CircleShape)
                    .background(if (focused) Color.White.copy(alpha = .3f) else Color.Transparent),
        ) {
            CsfdStar(fill = starFill(shown, i), modifier = Modifier.size(starSize))
            Row(Modifier.fillMaxSize()) {
                for (half in (i * 2 - 1)..(i * 2)) {
                    val stars = half / 2f
                    val context = LocalContext.current
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("csfd_stars_$half")
                                .focusRequester(focusRequesters[half - 1])
                                .onFocusChanged { onFocused.invoke(stars, it.isFocused) }
                                .playSoundOnFocus(true)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    playOnClickSound(context)
                                    onClick.invoke(stars)
                                },
                    )
                }
            }
        }
    }
}

/** A grey star with its left [fill] (0-1) in the ČSFD red */
@Composable
private fun CsfdStar(
    fill: Float,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            tint = EmptyCsfdStarColor,
            modifier = Modifier.fillMaxSize(),
        )
        if (fill > 0f) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = CsfdRed,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            clipRect(right = size.width * fill) { this@drawWithContent.drawContent() }
                        },
            )
        }
    }
}
