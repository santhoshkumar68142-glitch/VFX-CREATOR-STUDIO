package com.vfxcreator.studio.threeD

data class Vector3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f)

data class SceneTransform(
    val position: Vector3 = Vector3(),
    val rotation: Vector3 = Vector3(),
    val scale: Vector3 = Vector3(1f, 1f, 1f)
)

data class SceneObject(
    val id: String,
    val name: String,
    val modelUri: String?,
    val transform: SceneTransform = SceneTransform(),
    val visible: Boolean = true
)

data class SceneLight(
    val id: String,
    val type: Type,
    val colorArgb: Int,
    val intensity: Float,
    val position: Vector3 = Vector3()
) {
    enum class Type { DIRECTIONAL, POINT, SPOT, AMBIENT }
}

data class SceneCamera(
    val position: Vector3 = Vector3(0f, 0f, 5f),
    val rotation: Vector3 = Vector3(),
    val fieldOfViewDegrees: Float = 50f
)
