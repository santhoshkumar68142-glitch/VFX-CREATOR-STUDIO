package com.vfxcreator.studio.data

enum class OutputContainer { MP4 }

enum class VideoCodec { H264, HEVC }

data class ExportProfile(
    val width: Int = 1920,
    val height: Int = 1080,
    val frameRate: Int = 30,
    val videoBitrate: Int = 12_000_000,
    val videoCodec: VideoCodec = VideoCodec.H264,
    val audioBitrate: Int = 192_000,
    val includeAudio: Boolean = true
) {
    fun validate(): ExportProfile {
        val allowedSizes = setOf(854 to 480, 1280 to 720, 1920 to 1080, 2560 to 1440, 3840 to 2160)
        require(width to height in allowedSizes) { "Unsupported output dimensions." }
        require(frameRate in setOf(24, 25, 30, 50, 60, 120)) { "Unsupported frame rate." }
        require(videoBitrate in 500_000..100_000_000) { "Video bitrate is outside the supported range." }
        require(audioBitrate in 64_000..512_000) { "Audio bitrate is outside the supported range." }
        return this
    }
}

data class RenderProgress(
    val percent: Int,
    val stage: String,
    val isCancellable: Boolean = true
) {
    val normalizedPercent: Int get() = percent.coerceIn(0, 100)
}
