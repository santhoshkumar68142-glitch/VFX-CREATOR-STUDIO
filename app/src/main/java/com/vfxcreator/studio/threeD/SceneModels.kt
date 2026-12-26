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


data class ThreeDSceneSettings(
    val rotationX: Float = 25f,
    val rotationY: Float = -30f,
    val rotationZ: Float = 0f,
    val scale: Float = 1f,
    val rotationSpeed: Float = 1f,
    val autoRotate: Boolean = true,
    val modelUri: String? = null
)

object ThreeDSceneSettingsCodec {
    fun encode(settings: ThreeDSceneSettings): String {
        return org.json.JSONObject().apply {
            put("rotationX", settings.rotationX.toDouble())
            put("rotationY", settings.rotationY.toDouble())
            put("rotationZ", settings.rotationZ.toDouble())
            put("scale", settings.scale.toDouble())
            put("rotationSpeed", settings.rotationSpeed.toDouble())
            put("autoRotate", settings.autoRotate)
            put("modelUri", settings.modelUri)
        }.toString()
    }

    fun decode(json: String?): ThreeDSceneSettings {
        if (json.isNullOrBlank()) return ThreeDSceneSettings()
        return try {
            val value = org.json.JSONObject(json)
            ThreeDSceneSettings(
                rotationX = value.optDouble("rotationX", 25.0).toFloat().coerceIn(-180f, 180f),
                rotationY = value.optDouble("rotationY", -30.0).toFloat().coerceIn(-180f, 180f),
                rotationZ = value.optDouble("rotationZ", 0.0).toFloat().coerceIn(-180f, 180f),
                scale = value.optDouble("scale", 1.0).toFloat().coerceIn(0.4f, 1.6f),
                rotationSpeed = value.optDouble("rotationSpeed", 1.0).toFloat().coerceIn(0f, 3f),
                autoRotate = value.optBoolean("autoRotate", true),
                modelUri = value.optString("modelUri").takeIf { it.isNotBlank() && it != "null" }
            )
        } catch (_: Exception) {
            ThreeDSceneSettings()
        }
    }
}
