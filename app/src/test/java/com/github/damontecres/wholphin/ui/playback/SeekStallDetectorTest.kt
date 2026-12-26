package com.github.damontecres.wholphin.ui.playback

import com.github.damontecres.wholphin.ui.playback.SeekStallDetector.Result
import com.github.damontecres.wholphin.ui.playback.SeekStallDetector.Sample
import org.junit.Assert.assertEquals
import org.junit.Test

class SeekStallDetectorTest {
    private val detector = SeekStallDetector(10_000)

    /** Feeds a sample every 500 ms, returns the first result other than waiting and when it came */
    private fun run(
        untilMs: Long = 60_000,
        sample: (Long) -> Sample,
    ): Pair<Result, Long> {
        for (now in 0L..untilMs step 500) {
            val result = detector.update(sample(now), now)
            if (result != Result.WAITING) return result to now
        }
        return Result.WAITING to untilMs
    }

    @Test
    fun playingIsHealthy() {
        assertEquals(Result.HEALTHY to 1_500L, run { Sample(true, true, it, 50_000, (it / 40).toInt()) })
    }

    @Test
    fun audioOnlyIsHealthy() {
        assertEquals(Result.HEALTHY to 1_500L, run { Sample(true, true, it, 50_000, null) })
    }

    @Test
    fun endlessBufferingIsAStall() {
        assertEquals(Result.STALLED to 10_000L, run { Sample(false, true, 5_000, 5_000, 1) })
    }

    @Test
    fun frozenPictureWithRunningPositionIsAStall() {
        assertEquals(Result.STALLED to 10_000L, run { Sample(true, true, it, it + 50_000, 1) })
    }

    @Test
    fun slowLoadingIsNotAStall() {
        assertEquals(Result.WAITING, run(30_000) { Sample(false, true, 5_000, 5_000 + it, 1) }.first)
    }

    @Test
    fun pausedIsNotAStall() {
        assertEquals(Result.WAITING, run { Sample(true, false, 5_000, 50_000, 1) }.first)
    }
}
