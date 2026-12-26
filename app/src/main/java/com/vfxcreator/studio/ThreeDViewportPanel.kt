package com.vfxcreator.studio

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

@Composable
fun ThreeDViewportPanel() {
    var rotationSpeed by remember { mutableStateOf(1f) }
    var surface by remember { mutableStateOf<GLSurfaceView?>(null) }

    Surface(color = Color(0xFF111827), shape = RoundedCornerShape(12.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("LIVE 3D VIEWPORT", color = Color.White, fontSize = 11.sp)
            AndroidView(
                factory = { context ->
                    GLSurfaceView(context).apply {
                        setEGLContextClientVersion(2)
                        val cubeRenderer = CubeRenderer()
                        setRenderer(cubeRenderer)
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                        surface = this
                        cubeRenderer.speed = rotationSpeed
                    }
                },
                modifier = Modifier.fillMaxWidth().height(220.dp),
                update = { view ->
                    (view.getRendererOrNull())?.speed = rotationSpeed
                }
            )
            Text("Rotation speed: ${String.format(java.util.Locale.US, "%.1f", rotationSpeed)}x", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = rotationSpeed, onValueChange = { rotationSpeed = it }, valueRange = 0f..3f)
            Text("OpenGL ES 2.0 • real-time 3D preview. Scene editing, mesh import and final-video rendering remain separate integration tasks.", color = Color(0xFFFBBF24), fontSize = 9.sp)
        }
    }
}

private fun GLSurfaceView.getRendererOrNull(): CubeRenderer? = rendererRef

private var GLSurfaceView.rendererRef: CubeRenderer?
    get() = rendererTag as? CubeRenderer
    set(value) { rendererTag = value }

private class CubeRenderer : GLSurfaceView.Renderer {
    @Volatile var speed: Float = 1f
    private var program = 0
    private var vertexBuffer: FloatBuffer? = null
    private var indexBuffer: ShortBuffer? = null
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val viewModel = FloatArray(16)
    private val mvp = FloatArray(16)
    private var startTime = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.035f, 0.045f, 0.075f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vertexShader)
            GLES20.glAttachShader(it, fragmentShader)
            GLES20.glLinkProgram(it)
        }
        val vertices = floatArrayOf(
            -1f,-1f,-1f, 1f,0.25f,0.25f,  1f,-1f,-1f, 1f,0.45f,0.2f,
             1f, 1f,-1f, 1f,0.7f,0.2f, -1f, 1f,-1f, 0.9f,0.8f,0.2f,
            -1f,-1f, 1f, 0.2f,0.65f,1f,  1f,-1f, 1f, 0.2f,0.8f,0.95f,
             1f, 1f, 1f, 0.3f,0.95f,0.75f, -1f, 1f, 1f, 0.3f,0.85f,0.55f
        )
        val indices = shortArrayOf(
            0,1,2, 0,2,3, 4,6,5, 4,7,6,
            0,4,5, 0,5,1, 3,2,6, 3,6,7,
            1,5,6, 1,6,2, 0,3,7, 0,7,4
        )
        vertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(vertices); position(0) }
        indexBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(indices); position(0) }
        startTime = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.coerceAtLeast(1)
        Matrix.frustumM(projection, 0, -ratio, ratio, -1f, 1f, 3f, 12f)
        Matrix.setLookAtM(view, 0, 0f, 0f, 6f, 0f, 0f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (program == 0) return
        val seconds = (System.nanoTime() - startTime) / 1_000_000_000f
        Matrix.setIdentityM(model, 0)
        Matrix.rotateM(model, 0, seconds * 35f * speed, 0.4f, 1f, 0.2f)
        Matrix.multiplyMM(viewModel, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, viewModel, 0)

        GLES20.glUseProgram(program)
        val position = GLES20.glGetAttribLocation(program, "aPosition")
        val color = GLES20.glGetAttribLocation(program, "aColor")
        val matrix = GLES20.glGetUniformLocation(program, "uMvpMatrix")
        val buffer = vertexBuffer ?: return
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glVertexAttribPointer(position, 3, GLES20.GL_FLOAT, false, 24, buffer)
        buffer.position(3)
        GLES20.glEnableVertexAttribArray(color)
        GLES20.glVertexAttribPointer(color, 3, GLES20.GL_FLOAT, false, 24, buffer)
        GLES20.glUniformMatrix4fv(matrix, 1, false, mvp, 0)
        indexBuffer?.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, 36, GLES20.GL_UNSIGNED_SHORT, indexBuffer)
        GLES20.glDisableVertexAttribArray(position)
        GLES20.glDisableVertexAttribArray(color)
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        check(status[0] == GLES20.GL_TRUE) { GLES20.glGetShaderInfoLog(shader) }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec4 aColor;
            uniform mat4 uMvpMatrix;
            varying vec4 vColor;
            void main() {
                gl_Position = uMvpMatrix * aPosition;
                vColor = aColor;
            }
        """
        private const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec4 vColor;
            void main() {
                gl_FragColor = vec4(vColor.rgb, 1.0);
            }
        """
    }
}
