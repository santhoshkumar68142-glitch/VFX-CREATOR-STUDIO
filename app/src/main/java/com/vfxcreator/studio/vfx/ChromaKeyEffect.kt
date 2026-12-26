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
import com.vfxcreator.studio.R

@UnstableApi
data class ChromaKeyEffect(
    val keyRed: Float = 0f,
    val keyGreen: Float = 1f,
    val keyBlue: Float = 0f,
    val threshold: Float = 0.25f,
    val softness: Float = 0.1f,
    val spillSuppression: Float = 0.5f
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): BaseGlShaderProgram =
        ChromaKeyShaderProgram(context, useHdr, this)

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false

    fun normalized() = copy(
        keyRed = keyRed.coerceIn(0f, 1f),
        keyGreen = keyGreen.coerceIn(0f, 1f),
        keyBlue = keyBlue.coerceIn(0f, 1f),
        threshold = threshold.coerceIn(0f, 0.999f),
        softness = softness.coerceIn(0f, 1f),
        spillSuppression = spillSuppression.coerceIn(0f, 1f)
    )

    fun encodeSettings(): String {
        val safe = normalized()
        return "${safe.threshold}|${safe.softness}|${safe.spillSuppression}"
    }

    companion object {
        fun parseSettings(value: String): ChromaKeyEffect? {
            val parts = value.split("|")
            val threshold = parts.getOrNull(0)?.toFloatOrNull() ?: return null
            val softness = parts.getOrNull(1)?.toFloatOrNull() ?: return null
            val spill = parts.getOrNull(2)?.toFloatOrNull() ?: return null
            return ChromaKeyEffect(
                threshold = threshold,
                softness = softness,
                spillSuppression = spill
            ).normalized()
        }
    }
}

@UnstableApi
private class ChromaKeyShaderProgram(
    context: Context,
    useHdr: Boolean,
    effect: ChromaKeyEffect
) : BaseGlShaderProgram(useHdr, 1) {
    private val program: GlProgram

    init {
        val settings = effect.normalized()
        try {
            program = GlProgram(context, "shaders/vfx_transform_vertex.glsl", "shaders/vfx_chroma_key_fragment.glsl")
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            val identity = GlUtil.create4x4IdentityMatrix()
            program.setFloatsUniform("uTransformationMatrix", identity)
            program.setFloatsUniform("uTexTransformationMatrix", identity)
            program.setFloatsUniform("uKeyColor", floatArrayOf(settings.keyRed, settings.keyGreen, settings.keyBlue))
            program.setFloatUniform("uThreshold", settings.threshold)
            program.setFloatUniform("uSoftness", settings.softness)
            program.setFloatUniform("uSpill", settings.spillSuppression)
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
