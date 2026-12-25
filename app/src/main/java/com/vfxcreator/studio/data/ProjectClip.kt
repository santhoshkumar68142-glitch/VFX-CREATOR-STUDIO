package com.vfxcreator.studio.data

data class ProjectClip(
    val id: Long,
    val projectId: Long,
    val mediaUri: String,
    val sourceInMs: Long,
    val sourceOutMs: Long,
    val timelineStartMs: Long,
    val speed: Float,
    val volume: Float,
    val trackIndex: Int,
    val createdAt: Long
) {
    val sourceDurationMs: Long
        get() = (sourceOutMs - sourceInMs).coerceAtLeast(0L)

    val timelineDurationMs: Long
        get() = if (speed > 0f) (sourceDurationMs / speed).toLong() else 0L
}
