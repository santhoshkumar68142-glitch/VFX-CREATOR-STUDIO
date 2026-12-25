package com.vfxcreator.studio.vfx

object TrackingInterpolator {
    fun sample(data: TrackingData, timestampMs: Long): TrackingSample? {
        if (data.samples.isEmpty()) return null
        val ordered = data.samples.sortedBy { it.timestampMs }
        val before = ordered.lastOrNull { it.timestampMs <= timestampMs }
        val after = ordered.firstOrNull { it.timestampMs >= timestampMs }
        if (before == null) return after
        if (after == null || before.timestampMs == after.timestampMs) return before
        val fraction = ((timestampMs - before.timestampMs).toFloat() /
            (after.timestampMs - before.timestampMs)).coerceIn(0f, 1f)
        return TrackingSample(
            timestampMs = timestampMs,
            centerX = before.centerX + (after.centerX - before.centerX) * fraction,
            centerY = before.centerY + (after.centerY - before.centerY) * fraction,
            confidence = before.confidence + (after.confidence - before.confidence) * fraction
        )
    }
}
