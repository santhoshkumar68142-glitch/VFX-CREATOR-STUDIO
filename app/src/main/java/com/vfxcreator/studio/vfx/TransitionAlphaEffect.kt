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

/**
 * Time-based alpha effect used by timeline cross-dissolve and incoming wipe transitions.
 * The effect operates on one clip stream; Composition combines the resulting streams.
 */
@UnstableApi
class TransitionAlphaEffect(
    private val clipTimelineStartMs: Long,
    private val boundaryMs: Long,
    private val durationMs: Long,
    private val mode: Mode,
    private val incoming: Boolean
) : GlEffect {
    enum class Mode { CROSS_DISSOLVE, WIPE_LEFT }

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): BaseGlShaderProgram =
        TransitionAlphaShaderProgram(context, useHdr, this)

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = durationMs <= 0L

    internal fun progressAt(presentationTimeUs: Long): Float {
        if (durationMs <= 0L) return if (incoming) 1f else 0f
        val timelineMs = clipTimelineStartMs + presentationTimeUs / 1_000L
        val start = boundaryMs - durationMs / 2L
        return ((timelineMs - start).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    internal fun modeValue(): Float = if (mode == Mode.WIPE_LEFT) 1f else 0f
    internal fun directionValue(): Float = if (incoming) 1f else 0f
}

@UnstableApi
private class TransitionAlphaShaderProgram(
    context: Context,
    useHdr: Boolean,
    private val effect: TransitionAlphaEffect
) : BaseGlShaderProgram(useHdr, 1) {
    private val program: GlProgram

    init {
        try {
            program = GlProgram(context, "shaders/vfx_transform_vertex.glsl", "shaders/vfx_transition_alpha_fragment.glsl")
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            val identity = GlUtil.create4x4IdentityMatrix()
            program.setFloatsUniform("uTransformationMatrix", identity)
            program.setFloatsUniform("uTexTransformationMatrix", identity)
            program.setFloatUniform("uMode", effect.modeValue())
            program.setFloatUniform("uIncoming", effect.directionValue())
        } catch (error: Exception) {
            throw VideoFrameProcessingException(error)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size = Size(inputWidth, inputHeight)

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setFloatUniform("uProgress", effect.progressAt(presentationTimeUs))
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
