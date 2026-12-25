package com.vfxcreator.studio.vfx

data class MaskSettings(
    val shape: Shape = Shape.RECTANGLE,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val width: Float = 0.5f,
    val height: Float = 0.5f,
    val rotationDegrees: Float = 0f,
    val feather: Float = 0f,
    val invert: Boolean = false
) {
    enum class Shape { RECTANGLE, ELLIPSE, LINEAR, CUSTOM_PATH }
}

data class TrackingSample(
    val timestampMs: Long,
    val centerX: Float,
    val centerY: Float,
    val confidence: Float
)

data class TrackingData(val samples: List<TrackingSample>) {
    fun nearest(timestampMs: Long): TrackingSample? =
        samples.minByOrNull { kotlin.math.abs(it.timestampMs - timestampMs) }
}

data class ParticleSettings(
    val emissionRate: Float = 30f,
    val lifetimeSeconds: Float = 2f,
    val velocity: Float = 1f,
    val gravityY: Float = 0.2f,
    val particleLimit: Int = 500
) {
    fun normalized() = copy(
        emissionRate = emissionRate.coerceIn(0f, 500f),
        lifetimeSeconds = lifetimeSeconds.coerceIn(0.05f, 30f),
        velocity = velocity.coerceIn(0f, 20f),
        gravityY = gravityY.coerceIn(-20f, 20f),
        particleLimit = particleLimit.coerceIn(1, 5000)
    )
}

data class SimulationPreset(val id: String, val displayName: String, val settings: ParticleSettings)
