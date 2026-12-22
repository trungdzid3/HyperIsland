package com.d4viddf.hyperbridge.service.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetFrameDiffTrackerTest {

    @Test
    fun firstDispatchAlwaysReturnsTrue() {
        val tracker = WidgetFrameDiffTracker()
        val fp = tracker.computeFingerprint("""{"title":"Now Playing"}""", "icon=res:1;")

        assertTrue(tracker.shouldDispatch(widgetId = 10, fingerprint = fp))
    }

    @Test
    fun identicalFingerprintIsSkipped() {
        val tracker = WidgetFrameDiffTracker()
        val fp = tracker.computeFingerprint("""{"progress":50}""", "bmp=100x100@3;")

        assertTrue(tracker.shouldDispatch(widgetId = 1, fingerprint = fp))
        assertFalse(tracker.shouldDispatch(widgetId = 1, fingerprint = fp))
        assertFalse(tracker.shouldDispatch(widgetId = 1, fingerprint = fp))
    }

    @Test
    fun changedJsonParamTriggersDispatch() {
        val tracker = WidgetFrameDiffTracker()
        val resourceSummary = "bmp=100x100@3;"
        val fp1 = tracker.computeFingerprint("""{"progress":50}""", resourceSummary)
        val fp2 = tracker.computeFingerprint("""{"progress":51}""", resourceSummary)

        assertTrue(tracker.shouldDispatch(widgetId = 2, fingerprint = fp1))
        assertFalse(tracker.shouldDispatch(widgetId = 2, fingerprint = fp1))
        assertTrue(tracker.shouldDispatch(widgetId = 2, fingerprint = fp2))
    }

    @Test
    fun changedResourceSummaryTriggersDispatch() {
        val tracker = WidgetFrameDiffTracker()
        val json = """{"title":"Clock"}"""
        val fp1 = tracker.computeFingerprint(json, "bmp=100x100@1;")
        val fp2 = tracker.computeFingerprint(json, "bmp=100x100@2;")

        assertTrue(tracker.shouldDispatch(widgetId = 3, fingerprint = fp1))
        assertFalse(tracker.shouldDispatch(widgetId = 3, fingerprint = fp1))
        assertTrue(tracker.shouldDispatch(widgetId = 3, fingerprint = fp2))
    }

    @Test
    fun forceUpdateBypassesDedupAndUpdatesStoredFingerprint() {
        val tracker = WidgetFrameDiffTracker()
        val fp1 = tracker.computeFingerprint("""{"state":"a"}""", "resA")
        val fp2 = tracker.computeFingerprint("""{"state":"b"}""", "resB")

        assertTrue(tracker.shouldDispatch(widgetId = 4, fingerprint = fp1))
        assertFalse(tracker.shouldDispatch(widgetId = 4, fingerprint = fp1))

        // Force update with same fingerprint still dispatches
        assertTrue(tracker.shouldDispatch(widgetId = 4, fingerprint = fp1, forceUpdate = true))

        // Force update with new fingerprint dispatches and updates stored hash
        assertTrue(tracker.shouldDispatch(widgetId = 4, fingerprint = fp2, forceUpdate = true))
        assertFalse(tracker.shouldDispatch(widgetId = 4, fingerprint = fp2))
        assertTrue(tracker.shouldDispatch(widgetId = 4, fingerprint = fp1))
    }

    @Test
    fun removeResetsTrackingForTargetWidgetOnly() {
        val tracker = WidgetFrameDiffTracker()
        val fp = tracker.computeFingerprint("""{"id":1}""", "res")

        assertTrue(tracker.shouldDispatch(widgetId = 10, fingerprint = fp))
        assertTrue(tracker.shouldDispatch(widgetId = 20, fingerprint = fp))

        tracker.remove(10)

        assertTrue(tracker.shouldDispatch(widgetId = 10, fingerprint = fp))
        assertFalse(tracker.shouldDispatch(widgetId = 20, fingerprint = fp))
    }

    @Test
    fun clearResetsTrackingForAllWidgets() {
        val tracker = WidgetFrameDiffTracker()
        val fp1 = tracker.computeFingerprint("""{"id":1}""", "res1")
        val fp2 = tracker.computeFingerprint("""{"id":2}""", "res2")

        assertTrue(tracker.shouldDispatch(widgetId = 10, fingerprint = fp1))
        assertTrue(tracker.shouldDispatch(widgetId = 20, fingerprint = fp2))

        tracker.clear()

        assertTrue(tracker.shouldDispatch(widgetId = 10, fingerprint = fp1))
        assertTrue(tracker.shouldDispatch(widgetId = 20, fingerprint = fp2))
    }

    @Test
    fun computeFingerprintIsDeterministicAndSensitiveToBoundaries() {
        val tracker = WidgetFrameDiffTracker()

        val fpA = tracker.computeFingerprint("hello", "world")
        val fpB = tracker.computeFingerprint("hello", "world")
        assertEquals(fpA, fpB)

        val splitLeft = tracker.computeFingerprint("ab", "c")
        val splitRight = tracker.computeFingerprint("a", "bc")
        assertNotEquals(splitLeft, splitRight)

        val emptyBoth = tracker.computeFingerprint("", "")
        val emptyJson = tracker.computeFingerprint("", "x")
        val emptyRes = tracker.computeFingerprint("x", "")
        assertNotEquals(emptyBoth, emptyJson)
        assertNotEquals(emptyBoth, emptyRes)
        assertNotEquals(emptyJson, emptyRes)
    }
}
