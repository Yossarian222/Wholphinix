package com.github.damontecres.wholphin.ui.playback

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

/**
 * Decides when a requested seek is really sent to the player (#79).
 *
 * The first one goes out immediately. Further ones made shortly after it, or while the player is still loading the
 * previous one, only move the target, which is sent once the presses stop and the player caught up.
 */
class SeekCoalescer(
    private val isBuffering: () -> Boolean,
    private val send: (Long) -> Unit,
) {
    /** The position waiting to be sent */
    var pendingMs: Long? = null
        private set

    private var pendingSinceMs = 0L
    private var lastRequestAtMs = 0L
    private var lastSentAtMs: Long? = null

    fun request(
        positionMs: Long,
        nowMs: Long,
    ) {
        val recentlySent = lastSentAtMs?.let { nowMs - it < SETTLE_MS } ?: false
        lastRequestAtMs = nowMs
        if (pendingMs == null && !recentlySent && !isBuffering()) {
            sendNow(positionMs, nowMs)
        } else {
            if (pendingMs == null) pendingSinceMs = nowMs
            pendingMs = positionMs
        }
    }

    /** Sends the waiting seek if it is time to. Returns whether one is still waiting. */
    fun tick(nowMs: Long): Boolean {
        val position = pendingMs ?: return false
        val settled = nowMs - lastRequestAtMs >= SETTLE_MS
        val waitedForPlayer = nowMs - maxOf(pendingSinceMs, lastSentAtMs ?: 0L) >= MAX_BUFFERING_WAIT_MS
        if (settled && (!isBuffering() || waitedForPlayer)) {
            sendNow(position, nowMs)
        }
        return pendingMs != null
    }

    fun cancel() {
        pendingMs = null
    }

    private fun sendNow(
        positionMs: Long,
        nowMs: Long,
    ) {
        pendingMs = null
        lastSentAtMs = nowMs
        send(positionMs)
    }

    companion object {
        const val SETTLE_MS = 300L
        const val MAX_BUFFERING_WAIT_MS = 2_000L
    }
}

/**
 * The player as the playback controls see it: many quick skips become a few real seeks, see [SeekCoalescer].
 * [getCurrentPosition] is already the waiting target, so repeated skips add up. Use from the main thread only.
 */
@OptIn(UnstableApi::class)
class CoalescingSeekPlayer(
    private val player: Player,
) : ForwardingPlayer(player) {
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private var pendingMediaId: String? = null
    private val coalescer =
        SeekCoalescer(
            isBuffering = { player.playbackState == Player.STATE_BUFFERING },
            send = { player.seekTo(it) },
        )
    private val tick = Runnable { onTick() }

    override fun seekTo(positionMs: Long) {
        coalescer.request(positionMs, SystemClock.elapsedRealtime())
        if (coalescer.pendingMs != null) {
            pendingMediaId = player.currentMediaItem?.mediaId
            schedule()
        }
    }

    override fun getCurrentPosition(): Long = coalescer.pendingMs ?: super.getCurrentPosition()

    override fun seekToPrevious() {
        cancelPendingSeek()
        super.seekToPrevious()
    }

    override fun seekToNext() {
        cancelPendingSeek()
        super.seekToNext()
    }

    override fun stop() {
        cancelPendingSeek()
        super.stop()
    }

    fun cancelPendingSeek() {
        if (coalescer.pendingMs == null) return
        coalescer.cancel()
        handler.removeCallbacks(tick)
    }

    private fun schedule() {
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, TICK_MS)
    }

    private fun onTick() {
        if (player.currentMediaItem?.mediaId != pendingMediaId) {
            // Another item started meanwhile
            coalescer.cancel()
        } else if (coalescer.tick(SystemClock.elapsedRealtime())) {
            schedule()
        }
    }

    private companion object {
        const val TICK_MS = 100L
    }
}
