package com.d4viddf.hyperbridge.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandTransitionCoordinatorTest {

    @Test
    fun onPostStartedProducesMonotonicGenerationTokens() {
        val coordinator = IslandTransitionCoordinator()

        val first = coordinator.onPostStarted(1)
        val second = coordinator.onPostStarted(1)
        val otherId = coordinator.onPostStarted(2)

        assertTrue(second > first)
        assertTrue(otherId > second)
        assertEquals(second, coordinator.currentGeneration(1))
        assertEquals(otherId, coordinator.currentGeneration(2))
    }

    @Test
    fun staleCancelIsRejectedWithoutClearingNewerGeneration() {
        val coordinator = IslandTransitionCoordinator()

        val oldToken = coordinator.onPostStarted(9999)
        val newToken = coordinator.onPostStarted(9999)

        assertFalse(coordinator.onCancelRequested(9999, expectedGen = oldToken))
        assertEquals(newToken, coordinator.currentGeneration(9999))

        assertTrue(coordinator.onCancelRequested(9999, expectedGen = newToken))
        assertNull(coordinator.currentGeneration(9999))
    }

    @Test
    fun unconditionalCancelClearsCurrentGenerationAndPendingDispatch() {
        val coordinator = IslandTransitionCoordinator()

        val token = coordinator.onPostStarted(9999)
        coordinator.markPendingDispatch(9999, token)
        assertTrue(coordinator.shouldExecutePendingDispatch(9999, token))

        assertTrue(coordinator.onCancelRequested(9999))
        assertNull(coordinator.currentGeneration(9999))
        assertFalse(coordinator.shouldExecutePendingDispatch(9999, token))
    }

    @Test
    fun supersedingPostClearsPendingDispatch() {
        val coordinator = IslandTransitionCoordinator()

        val staleToken = coordinator.onPostStarted(9999)
        coordinator.markPendingDispatch(9999, staleToken)
        assertTrue(coordinator.shouldExecutePendingDispatch(9999, staleToken))

        val newerToken = coordinator.onPostStarted(9999)

        assertFalse(coordinator.shouldExecutePendingDispatch(9999, staleToken))
        assertFalse(coordinator.shouldExecutePendingDispatch(9999, newerToken))
        assertEquals(newerToken, coordinator.currentGeneration(9999))
    }

    @Test
    fun computeHandoffDelayReturnsZeroWithoutPriorRemoval() {
        val coordinator = IslandTransitionCoordinator()

        assertEquals(0L, coordinator.computeHandoffDelayMs(9999, nowMs = 1_000L))
    }

    @Test
    fun computeHandoffDelayReturnsRemainingGapAfterRecentRemoval() {
        val coordinator = IslandTransitionCoordinator()

        coordinator.markRecentRemoval(9999, nowMs = 1_000L)

        assertEquals(220L, coordinator.computeHandoffDelayMs(9999, nowMs = 1_000L))
        assertEquals(120L, coordinator.computeHandoffDelayMs(9999, nowMs = 1_100L))
        assertEquals(1L, coordinator.computeHandoffDelayMs(9999, nowMs = 1_219L))
    }

    @Test
    fun computeHandoffDelayReturnsZeroOnceRemovalGapExpires() {
        val coordinator = IslandTransitionCoordinator()

        coordinator.markRecentRemoval(9999, nowMs = 1_000L)

        assertEquals(0L, coordinator.computeHandoffDelayMs(9999, nowMs = 1_220L))
        assertEquals(0L, coordinator.computeHandoffDelayMs(9999, nowMs = 2_000L))
    }

    @Test
    fun clearAllResetsGenerationsPendingDispatchesAndRemovals() {
        val coordinator = IslandTransitionCoordinator()

        val token = coordinator.onPostStarted(9999)
        coordinator.markPendingDispatch(9999, token)
        coordinator.markRecentRemoval(9999, nowMs = 1_000L)

        coordinator.clearAll()

        assertNull(coordinator.currentGeneration(9999))
        assertFalse(coordinator.shouldExecutePendingDispatch(9999, token))
        assertEquals(0L, coordinator.computeHandoffDelayMs(9999, nowMs = 1_050L))
    }
}
