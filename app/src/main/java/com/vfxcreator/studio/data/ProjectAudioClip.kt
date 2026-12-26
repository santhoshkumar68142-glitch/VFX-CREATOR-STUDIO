package com.vfxcreator.studio.data

data class ProjectAudioClip(
    val id: Long,
    val projectId: Long,
    val trackId: Long,
    val mediaUri: String,
    val displayName: String,
    val sourceInMs: Long,
    val sourceOutMs: Long,
    val timelineStartMs: Long,
    val volume: Float,
    val muted: Boolean,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val createdAt: Long
) {
    val sourceDurationMs: Long
        get() = (sourceOutMs - sourceInMs).coerceAtLeast(0L)

    val timelineEndMs: Long
        get() = timelineStartMs + sourceDurationMs
}
