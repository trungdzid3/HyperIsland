package com.d4viddf.hyperbridge.service.widget

import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe frame deduplication tracker for widget overlay dispatches.
 * Prevents redundant notification re-posts when rendered widget content has not changed.
 */
class WidgetFrameDiffTracker {

    private val lastFingerprints = ConcurrentHashMap<Int, Long>()

    /**
     * Returns true if the widget frame should be dispatched (first frame, changed fingerprint,
     * or [forceUpdate] is true), and records [fingerprint] as the latest dispatched state.
     */
    fun shouldDispatch(widgetId: Int, fingerprint: Long, forceUpdate: Boolean = false): Boolean {
        if (forceUpdate) {
            lastFingerprints[widgetId] = fingerprint
            return true
        }
        val previous = lastFingerprints.put(widgetId, fingerprint)
        return previous == null || previous != fingerprint
    }

    fun remove(widgetId: Int) {
        lastFingerprints.remove(widgetId)
    }

    fun clear() {
        lastFingerprints.clear()
    }

    /**
     * Computes a deterministic 64-bit FNV-1a fingerprint combining [jsonParam] and [resourceSummary]
     * without allocating intermediate strings or byte arrays.
     */
    fun computeFingerprint(jsonParam: String, resourceSummary: String): Long {
        var hash = FNV_OFFSET_BASIS
        hash = updateFnv1a(hash, jsonParam)
        // Mix separator and first segment length to prevent boundary collisions ("ab"+"c" vs "a"+"bc")
        hash = mixByte(hash, 0x1F)
        hash = mixInt(hash, jsonParam.length)
        hash = updateFnv1a(hash, resourceSummary)
        return hash
    }

    private fun updateFnv1a(initialHash: Long, value: String): Long {
        var hash = initialHash
        for (i in 0 until value.length) {
            val code = value[i].code
            hash = mixByte(hash, code and 0xFF)
            hash = mixByte(hash, (code ushr 8) and 0xFF)
        }
        return hash
    }

    private fun mixInt(initialHash: Long, value: Int): Long {
        var hash = initialHash
        hash = mixByte(hash, value and 0xFF)
        hash = mixByte(hash, (value ushr 8) and 0xFF)
        hash = mixByte(hash, (value ushr 16) and 0xFF)
        hash = mixByte(hash, (value ushr 24) and 0xFF)
        return hash
    }

    private fun mixByte(hash: Long, byteValue: Int): Long {
        return (hash xor (byteValue.toLong() and 0xFFL)) * FNV_PRIME
    }

    private companion object {
        // 64-bit FNV-1a constants (0xcbf29ce484222325 and 0x100000001b3)
        private const val FNV_OFFSET_BASIS = -3750763034362895579L
        private const val FNV_PRIME = 1099511628211L
    }
}
