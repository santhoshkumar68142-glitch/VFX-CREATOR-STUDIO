package com.vfxcreator.studio.data

enum class TrackType { VIDEO, IMAGE, AUDIO, TEXT, GRAPHICS, EFFECTS, THREE_D }

enum class LayerType { VIDEO, IMAGE, AUDIO, TEXT, STICKER, SHAPE, THREE_D_OBJECT, ADJUSTMENT }

enum class InterpolationType { HOLD, LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT, BEZIER }

data class StudioTrack(
    val id: Long,
    val projectId: Long,
    val name: String,
    val type: TrackType,
    val index: Int,
    val muted: Boolean = false,
    val hidden: Boolean = false,
    val locked: Boolean = false
)

data class StudioLayer(
    val id: Long,
    val projectId: Long,
    val trackId: Long,
    val type: LayerType,
    val name: String,
    val payloadJson: String = "{}",
    val startMs: Long = 0L,
    val durationMs: Long = 0L
)

data class StudioKeyframe(
    val id: Long,
    val projectId: Long,
    val layerId: Long,
    val property: String,
    val timeMs: Long,
    val value: Float,
    val interpolation: InterpolationType = InterpolationType.LINEAR
)

data class StudioEffect(
    val id: Long,
    val projectId: Long,
    val layerId: Long?,
    val type: String,
    val parametersJson: String = "{}",
    val enabled: Boolean = true,
    val order: Int = 0
)

data class TransformState(
    val positionX: Float = 0f,
    val positionY: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f
) {
    fun normalized() = copy(
        scaleX = scaleX.coerceIn(0.01f, 20f),
        scaleY = scaleY.coerceIn(0.01f, 20f),
        rotationDegrees = rotationDegrees.coerceIn(-3600f, 3600f),
        opacity = opacity.coerceIn(0f, 1f)
    )
}

data class ColorGradeState(
    val exposure: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val temperature: Float = 0f,
    val tint: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f
) {
    fun normalized() = copy(
        exposure = exposure.coerceIn(-4f, 4f),
        contrast = contrast.coerceIn(0f, 3f),
        saturation = saturation.coerceIn(0f, 3f),
        temperature = temperature.coerceIn(-1f, 1f),
        tint = tint.coerceIn(-1f, 1f),
        highlights = highlights.coerceIn(-1f, 1f),
        shadows = shadows.coerceIn(-1f, 1f)
    )
}

data class ChromaKeySettings(
    val enabled: Boolean = false,
    val keyColorArgb: Int = 0xFF00FF00.toInt(),
    val threshold: Float = 0.25f,
    val softness: Float = 0.1f,
    val spillSuppression: Float = 0.5f
) {
    fun normalized() = copy(
        threshold = threshold.coerceIn(0f, 1f),
        softness = softness.coerceIn(0f, 1f),
        spillSuppression = spillSuppression.coerceIn(0f, 1f)
    )
}

data class AudioMixSettings(
    val gain: Float = 1f,
    val pan: Float = 0f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val muted: Boolean = false
) {
    fun normalized() = copy(
        gain = gain.coerceIn(0f, 4f),
        pan = pan.coerceIn(-1f, 1f),
        fadeInMs = fadeInMs.coerceAtLeast(0L),
        fadeOutMs = fadeOutMs.coerceAtLeast(0L)
    )
}
