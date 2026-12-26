package com.github.damontecres.wholphin.ui.util

import androidx.compose.foundation.gestures.BringIntoViewSpec

/**
 * Scrolls only as far as needed to show the item with some room around it, and not at all if it is already visible.
 *
 * The TV default puts the top of whatever asks to be shown at 30 % of the screen. On detail pages the focused element
 * and the whole header or row around it ask at the same time, so they pulled the page to two different places and it
 * jumped, depending on the length of the description and trivia (#71). Here a scroll that suits one suits the other.
 *
 * Applies to all scrollables in its scope, so rows inside need the default spec again.
 */
class KeepInViewBringIntoViewSpec(
    private val spaceAbovePx: Float,
    private val spaceBelowPx: Float,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float {
        val top = offset - spaceAbovePx
        val bottom = offset + size + spaceBelowPx - containerSize
        val fits = bottom <= top
        return when {
            fits && top < 0f -> top

            fits && bottom > 0f -> bottom

            // Larger than the screen: only make sure it fills it, the focused element inside decides the rest
            !fits && top > 0f -> top

            !fits && bottom < 0f -> bottom

            else -> 0f
        }
    }
}
