package com.vfxcreator.studio.vfx

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect

enum class MaskShape { RECTANGLE, ELLIPSE, LINEAR }

data class MaskEffectSettings(
    val shape: MaskShape = MaskShape.RECTANGLE,
    val feather: Float = 0.08f,
    val inverted: Boolean = false,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val width: Float = 0.42f,
    val height: Float = 0.42f,
    val rotationDegrees: Float = 0f
) {
    fun normalized() = copy(
        feather = feather.coerceIn(0f, 0.5f),
        centerX = centerX.coerceIn(0f, 1f),
        centerY = centerY.coerceIn(0f, 1f),
        width = width.coerceIn(0.05f, 1f),
        height = height.coerceIn(0.05f, 1f),
        rotationDegrees = ((rotationDegrees % 360f) + 360f) % 360f
    )

    fun encode(): String {
        val safe = normalized()
        return "${safe.shape.name}|${safe.feather}|${if (safe.inverted) 1 else 0}|${safe.centerX}|${safe.centerY}|${safe.width}|${safe.height}|${safe.rotationDegrees}"
    }

    companion object {
        fun parse(value: String): MaskEffectSettings? {
            val p = value.split("|")
            val shape = runCatching { MaskShape.valueOf(p.getOrNull(0) ?: "") }.getOrNull() ?: return null
            val feather = p.getOrNull(1)?.toFloatOrNull() ?: return null
            val inverted = p.getOrNull(2)?.toIntOrNull()?.let { it != 0 } ?: return null
            val centerX = p.getOrNull(3)?.toFloatOrNull() ?: return null
            val centerY = p.getOrNull(4)?.toFloatOrNull() ?: return null
            val width = p.getOrNull(5)?.toFloatOrNull() ?: return null
            val height = p.getOrNull(6)?.toFloatOrNull() ?: return null
            val rotation = p.getOrNull(7)?.toFloatOrNull() ?: 0f
            return MaskEffectSettings(shape, feather, inverted, centerX, centerY, width, height, rotation).normalized()
        }
    }
}

@UnstableApi
class MaskEffect(private val settings: MaskEffectSettings) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): BaseGlShaderProgram =
        MaskShaderProgram(context, useHdr, settings.normalized())

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}

@UnstableApi
private class MaskShaderProgram(
    context: Context,
    useHdr: Boolean,
    settings: MaskEffectSettings
) : BaseGlShaderProgram(useHdr, 1) {
    private val program: GlProgram

    init {
        try {
            program = GlProgram(context, "shaders/vfx_transform_vertex.glsl", "shaders/vfx_mask_fragment.glsl")
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            val identity = GlUtil.create4x4IdentityMatrix()
            program.setFloatsUniform("uTransformationMatrix", identity)
            program.setFloatsUniform("uTexTransformationMatrix", identity)
            program.setFloatsUniform("uMaskCenter", floatArrayOf(settings.centerX, settings.centerY))
            program.setFloatsUniform("uMaskScale", floatArrayOf(settings.width, settings.height))
            program.setFloatUniform("uMaskRotation", Math.toRadians(settings.rotationDegrees.toDouble()).toFloat())
            program.setFloatUniform("uFeather", settings.feather)
            program.setFloatUniform("uInvert", if (settings.inverted) 1f else 0f)
            program.setIntUniform("uMaskShape", settings.shape.ordinal)
        } catch (error: Exception) {
            throw VideoFrameProcessingException(error)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size = Size(inputWidth, inputHeight)

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (error: Exception) {
            throw VideoFrameProcessingException(error, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            program.delete()
        } catch (error: Exception) {
            throw VideoFrameProcessingException(error)
        }
    }
}
