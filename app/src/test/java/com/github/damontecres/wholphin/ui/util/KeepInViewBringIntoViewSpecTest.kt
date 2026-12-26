package com.github.damontecres.wholphin.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test

class KeepInViewBringIntoViewSpecTest {
    private val spec = KeepInViewBringIntoViewSpec(spaceAbovePx = 100f, spaceBelowPx = 120f)

    private fun scroll(
        offset: Float,
        size: Float,
    ) = spec.calculateScrollDistance(offset, size, 1080f)

    @Test
    fun visibleItemDoesNotScroll() = assertEquals(0f, scroll(300f, 200f), 0f)

    @Test
    fun itemBelowScrollsJustIntoView() = assertEquals(240f, scroll(1000f, 200f), 0f)

    @Test
    fun itemAboveScrollsJustIntoView() = assertEquals(-150f, scroll(-50f, 200f), 0f)

    @Test
    fun itemFillingTheScreenDoesNotScroll() = assertEquals(0f, scroll(-200f, 1300f), 0f)

    /** Coming up from the cast to the play buttons at the bottom of the header: both requests must agree */
    @Test
    fun headerAndItsButtonsSettleAtOnePlace() {
        for (headerHeight in listOf(700f, 860f, 1000f, 1080f, 1300f)) {
            var headerTop = 200f - headerHeight
            repeat(4) {
                headerTop -= scroll(headerTop, headerHeight).coerceAtLeast(headerTop)
                headerTop -= scroll(headerTop + headerHeight - 80f, 70f).coerceAtLeast(headerTop)
            }
            val header = scroll(headerTop, headerHeight).coerceAtLeast(headerTop)
            val buttons = scroll(headerTop + headerHeight - 80f, 70f).coerceAtLeast(headerTop)
            assertEquals("header $headerHeight", 0f, header, 0.01f)
            assertEquals("buttons in header $headerHeight", 0f, buttons, 0.01f)
        }
    }
}
