package com.github.damontecres.wholphin.ui.playback

/**
 * Notices that playback did not start again after a seek (#79). Media3 itself only gives up after 10 minutes of buffering.
 *
 * Fed with a [Sample] regularly. Rendered frames are what counts: the position alone also moves with a frozen picture.
 */
class SeekStallDetector(
    private val timeoutMs: Long,
) {
    data class Sample(
        val ready: Boolean,
        /** False while paused, when no progress is expected */
        val shouldPlay: Boolean,
        val positionMs: Long,
        val bufferedMs: Long,
        /** Null if there is no video */
        val renderedFrames: Int?,
    ) {
        val picture: Long get() = renderedFrames?.toLong() ?: positionMs
    }

    enum class Result { WAITING, HEALTHY, STALLED }

    private var last: Sample? = null
    private var lastProgressAtMs = 0L
    private var pictureChanges = 0

    fun update(
        sample: Sample,
        nowMs: Long,
    ): Result {
        val previous = last
        last = sample
        if (previous == null || !sample.shouldPlay) {
            lastProgressAtMs = nowMs
            return Result.WAITING
        }
        val pictureMoved = sample.ready && sample.picture != previous.picture
        val loading = !sample.ready && sample.bufferedMs != previous.bufferedMs
        if (pictureMoved) pictureChanges++
        if (pictureMoved || loading) lastProgressAtMs = nowMs
        return when {
            pictureChanges >= HEALTHY_CHANGES -> Result.HEALTHY
            nowMs - lastProgressAtMs >= timeoutMs -> Result.STALLED
            else -> Result.WAITING
        }
    }

    companion object {
        /** One frame is shown right after a seek even when nothing follows, so a few changes are needed */
        const val HEALTHY_CHANGES = 3
        const val DIRECT_PLAY_TIMEOUT_MS = 10_000L

        /** The server restarts the transcode after a seek, which can take about 30 s */
        const val TRANSCODE_TIMEOUT_MS = 45_000L
    }
}
