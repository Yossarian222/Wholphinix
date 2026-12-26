package com.github.damontecres.wholphin.ui.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeekCoalescerTest {
    private var buffering = false
    private val sent = mutableListOf<Long>()
    private val coalescer = SeekCoalescer({ buffering }, { sent += it })

    @Test
    fun singleSeekIsSentImmediately() {
        coalescer.request(50_000, nowMs = 1_000)
        assertEquals(listOf(50_000L), sent)
        assertNull(coalescer.pendingMs)
    }

    @Test
    fun quickSeeksEndInOneAtTheLastTarget() {
        coalescer.request(90_000, nowMs = 1_000)
        buffering = true
        coalescer.request(80_000, nowMs = 1_100)
        coalescer.request(70_000, nowMs = 1_200)
        coalescer.request(60_000, nowMs = 1_300)
        assertEquals(60_000L, coalescer.pendingMs)
        assertTrue(coalescer.tick(1_700))
        buffering = false
        assertFalse(coalescer.tick(1_800))
        assertEquals(listOf(90_000L, 60_000L), sent)
    }

    @Test
    fun waitsUntilThePressesStop() {
        coalescer.request(90_000, nowMs = 1_000)
        coalescer.request(80_000, nowMs = 1_250)
        assertTrue(coalescer.tick(1_500))
        assertFalse(coalescer.tick(1_550))
        assertEquals(listOf(90_000L, 80_000L), sent)
    }

    @Test
    fun doesNotWaitForeverForABufferingPlayer() {
        buffering = true
        coalescer.request(80_000, nowMs = 10_000)
        assertTrue(coalescer.tick(11_900))
        assertFalse(coalescer.tick(12_000))
        assertEquals(listOf(80_000L), sent)
    }

    @Test
    fun cancelledSeekIsNotSent() {
        buffering = true
        coalescer.request(80_000, nowMs = 10_000)
        coalescer.cancel()
        assertFalse(coalescer.tick(20_000))
        assertTrue(sent.isEmpty())
    }
}
