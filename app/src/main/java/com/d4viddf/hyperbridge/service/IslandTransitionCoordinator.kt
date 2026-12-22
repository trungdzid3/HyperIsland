package com.d4viddf.hyperbridge.service

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Thread-safe generation-token lifecycle coordinator for island posts and removals.
 *
 * Prevents stale delayed coroutines or callbacks from cancelling or overwriting
 * newer island states, and computes adaptive handoff delays after recent removals
 * so HyperOS can finish teardown without forcing a blind fixed delay on fresh adds.
 */
class IslandTransitionCoordinator {
    private val nextToken = AtomicLong(0L)
    private val activeGenerations = ConcurrentHashMap<Int, Long>()
    private val pendingDispatches = ConcurrentHashMap<Int, Long>()
    private val recentRemovalsMs = ConcurrentHashMap<Int, Long>()

    fun onPostStarted(id: Int): Long {
        val token = nextToken.incrementAndGet()
        activeGenerations[id] = token
        pendingDispatches.remove(id)
        return token
    }

    fun currentGeneration(id: Int): Long? = activeGenerations[id]

    fun onCancelRequested(id: Int, expectedGen: Long? = null): Boolean {
        if (expectedGen == null) {
            activeGenerations.remove(id)
            pendingDispatches.remove(id)
            return true
        }
        val removed = activeGenerations.remove(id, expectedGen)
        if (removed) {
            pendingDispatches.remove(id, expectedGen)
        }
        return removed
    }

    fun markPendingDispatch(id: Int, token: Long) {
        pendingDispatches[id] = token
    }

    fun shouldExecutePendingDispatch(id: Int, token: Long): Boolean {
        return pendingDispatches[id] == token && activeGenerations[id] == token
    }

    fun markRecentRemoval(id: Int, nowMs: Long) {
        recentRemovalsMs[id] = nowMs
    }

    fun computeHandoffDelayMs(
        id: Int,
        nowMs: Long,
        minHandoffGapMs: Long = DEFAULT_MIN_HANDOFF_GAP_MS
    ): Long {
        if (minHandoffGapMs <= 0L) return 0L
        val removedAt = recentRemovalsMs[id] ?: return 0L
        val elapsed = (nowMs - removedAt).coerceAtLeast(0L)
        val remaining = minHandoffGapMs - elapsed
        if (remaining <= 0L) {
            recentRemovalsMs.remove(id, removedAt)
            return 0L
        }
        return remaining
    }

    fun clearAll() {
        activeGenerations.clear()
        pendingDispatches.clear()
        recentRemovalsMs.clear()
    }

    companion object {
        const val DEFAULT_MIN_HANDOFF_GAP_MS = 220L
    }
}
