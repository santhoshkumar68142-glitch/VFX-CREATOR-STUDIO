package com.vfxcreator.studio

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import com.vfxcreator.studio.threeD.ObjMeshData
import com.vfxcreator.studio.threeD.ObjMeshLoader
import com.vfxcreator.studio.threeD.ThreeDSceneSettings
import com.vfxcreator.studio.threeD.ThreeDSceneSettingsCodec
import com.vfxcreator.studio.data.ProjectDatabase
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

@Composable
fun ThreeDViewportPanel(database: ProjectDatabase, projectId: Long) {
    var rotationSpeed by remember { mutableStateOf(1f) }
    var rotationX by remember { mutableStateOf(25f) }
    var rotationY by remember { mutableStateOf(-30f) }
    var rotationZ by remember { mutableStateOf(0f) }
    var objectScale by remember { mutableStateOf(1f) }
    var autoRotate by remember { mutableStateOf(true) }
    var renderer by remember { mutableStateOf<CubeRenderer?>(null) }
    var modelStatus by remember { mutableStateOf("Built-in cube loaded. Import a Wavefront .obj mesh to preview your own model.") }
    var modelUri by remember { mutableStateOf<String?>(null) }
    var sceneLoaded by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(projectId) {
        val settings = withContext(Dispatchers.IO) {
            ThreeDSceneSettingsCodec.decode(database.getThreeDScene(projectId))
        }
        rotationX = settings.rotationX
        rotationY = settings.rotationY
        rotationZ = settings.rotationZ
        objectScale = settings.scale
        rotationSpeed = settings.rotationSpeed
        autoRotate = settings.autoRotate
        modelUri = settings.modelUri
        sceneLoaded = true
    }
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    try { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: SecurityException) { }
                    val mesh = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { ObjMeshLoader.parse(it.readText()) }
                            ?: throw IllegalStateException("Could not read the selected OBJ file.")
                    }
                    renderer?.setMesh(mesh) ?: throw IllegalStateException("3D viewport is not ready yet.")
                    modelUri = uri.toString()
                    modelStatus = "OBJ model loaded: " + mesh.vertexCount + " vertices • " + mesh.triangleCount + " triangles."
                } catch (error: Exception) {
                    modelStatus = "OBJ import failed: " + (error.localizedMessage ?: "invalid model")
                }
            }
        }
    }

    LaunchedEffect(renderer, modelUri, sceneLoaded) {
        val savedUri = modelUri
        val activeRenderer = renderer
        if (sceneLoaded && savedUri != null && activeRenderer != null) {
            try {
                val mesh = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(android.net.Uri.parse(savedUri))?.bufferedReader()?.use { ObjMeshLoader.parse(it.readText()) }
                        ?: throw IllegalStateException("Saved model file is no longer available.")
                }
                activeRenderer.setMesh(mesh)
                modelStatus = "Restored saved OBJ model: " + mesh.vertexCount + " vertices."
            } catch (error: Exception) {
                modelStatus = "Saved model unavailable: " + (error.localizedMessage ?: "permission or file missing")
            }
        }
    }

    Surface(color = Color(0xFF111827), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("LIVE 3D VIEWPORT • OBJECT TRANSFORM", color = Color.White, fontSize = 11.sp)
            OutlinedButton(onClick = { modelPicker.launch(arrayOf("model/obj", "text/plain", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) {
                Text("IMPORT 3D MODEL (.OBJ)", fontSize = 10.sp)
            }
            Button(onClick = {
                scope.launch {
                    val settings = ThreeDSceneSettings(rotationX, rotationY, rotationZ, objectScale, rotationSpeed, autoRotate, modelUri)
                    val saved = withContext(Dispatchers.IO) { database.saveThreeDScene(projectId, ThreeDSceneSettingsCodec.encode(settings)) }
                    modelStatus = if (saved) "3D scene settings saved to this project." else "Could not save 3D scene settings."
                }
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF256D58))) {
                Text("SAVE 3D SCENE", fontSize = 10.sp)
            }
            Text(modelStatus, color = Color(0xFFA7A4B8), fontSize = 9.sp)
            AndroidView(
                factory = { context ->
                    GLSurfaceView(context).apply {
                        setEGLContextClientVersion(2)
                        val created = CubeRenderer()
                        renderer = created
                        setRenderer(created)
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    }
                },
                modifier = Modifier.fillMaxWidth().height(220.dp).pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        rotationY = (rotationY + dragAmount.x * 0.5f).coerceIn(-180f, 180f)
                        rotationX = (rotationX + dragAmount.y * 0.5f).coerceIn(-180f, 180f)
                    }
                },
                update = {
                    renderer?.apply {
                        this.rotationX = rotationX
                        this.rotationY = rotationY
                        this.rotationZ = rotationZ
                        this.objectScale = objectScale
                        this.speed = rotationSpeed
                        this.autoRotate = autoRotate
                    }
                }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Button(onClick = { autoRotate = !autoRotate }, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D4BC3))) {
                    Text(if (autoRotate) "AUTO ROTATE: ON" else "AUTO ROTATE: OFF", fontSize = 9.sp)
                }
                OutlinedButton(onClick = {
                    rotationX = 25f; rotationY = -30f; rotationZ = 0f
                    objectScale = 1f; rotationSpeed = 1f; autoRotate = true
                }, modifier = Modifier.weight(1f)) { Text("RESET OBJECT", fontSize = 9.sp) }
            }
            Text("X rotation: " + rotationX.toInt() + "°", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = rotationX, onValueChange = { rotationX = it }, valueRange = -180f..180f)
            Text("Y rotation: " + rotationY.toInt() + "°", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = rotationY, onValueChange = { rotationY = it }, valueRange = -180f..180f)
            Text("Z rotation: " + rotationZ.toInt() + "°", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = rotationZ, onValueChange = { rotationZ = it }, valueRange = -180f..180f)
            Text("Object scale: " + String.format(java.util.Locale.US, "%.2f", objectScale) + "x", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = objectScale, onValueChange = { objectScale = it }, valueRange = 0.4f..1.6f)
            Text("Auto rotation speed: " + String.format(java.util.Locale.US, "%.1f", rotationSpeed) + "x", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = rotationSpeed, onValueChange = { rotationSpeed = it }, valueRange = 0f..3f)
            Text("OpenGL ES 2.0 • live transforms, OBJ mesh import and project-scoped scene settings. Mesh editing and 3D-to-video rendering remain pending.", color = Color(0xFFFBBF24), fontSize = 9.sp)
        }
    }
}

private class CubeRenderer : GLSurfaceView.Renderer {
    @Volatile var speed = 1f
    @Volatile var rotationX = 25f
    @Volatile var rotationY = -30f
    @Volatile var rotationZ = 0f
    @Volatile var objectScale = 1f
    @Volatile var autoRotate = true
    private val pendingMesh = AtomicReference<ObjMeshData?>(null)
    private var indexCount = 36
    private var program = 0
    private var vertexBuffer: FloatBuffer? = null
    private var indexBuffer: ShortBuffer? = null
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val viewModel = FloatArray(16)
    private val mvp = FloatArray(16)
    private var startTime = 0L

    fun setMesh(mesh: ObjMeshData) { pendingMesh.set(mesh) }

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
            -1f,-1f,-1f, 1f,0.25f,0.25f, 1f,-1f,-1f, 1f,0.45f,0.2f,
            1f,1f,-1f, 1f,0.7f,0.2f, -1f,1f,-1f, 0.9f,0.8f,0.2f,
            -1f,-1f,1f, 0.2f,0.65f,1f, 1f,-1f,1f, 0.2f,0.8f,0.95f,
            1f,1f,1f, 0.3f,0.95f,0.75f, -1f,1f,1f, 0.3f,0.85f,0.55f
        )
        val indices = shortArrayOf(0,1,2,0,2,3,4,6,5,4,7,6,0,4,5,0,5,1,3,2,6,3,6,7,1,5,6,1,6,2,0,3,7,0,7,4)
        vertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply { put(vertices); position(0) }
        indexBuffer = ByteBuffer.allocateDirect(indices.size * 2).order(ByteOrder.nativeOrder())
            .asShortBuffer().apply { put(indices); position(0) }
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
        pendingMesh.getAndSet(null)?.let { mesh ->
            vertexBuffer = ByteBuffer.allocateDirect(mesh.vertices.size * 4).order(ByteOrder.nativeOrder())
                .asFloatBuffer().apply { put(mesh.vertices); position(0) }
            indexBuffer = ByteBuffer.allocateDirect(mesh.indices.size * 2).order(ByteOrder.nativeOrder())
                .asShortBuffer().apply { put(mesh.indices); position(0) }
            indexCount = mesh.indices.size
        }
        val seconds = (System.nanoTime() - startTime) / 1_000_000_000f
        val offset = if (autoRotate) seconds * 35f * speed else 0f
        Matrix.setIdentityM(model, 0)
        Matrix.rotateM(model, 0, rotationX + offset * 0.4f, 1f, 0f, 0f)
        Matrix.rotateM(model, 0, rotationY + offset, 0f, 1f, 0f)
        Matrix.rotateM(model, 0, rotationZ + offset * 0.2f, 0f, 0f, 1f)
        Matrix.scaleM(model, 0, objectScale, objectScale, objectScale)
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
        val indices = indexBuffer ?: return
        indices.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, indices)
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
