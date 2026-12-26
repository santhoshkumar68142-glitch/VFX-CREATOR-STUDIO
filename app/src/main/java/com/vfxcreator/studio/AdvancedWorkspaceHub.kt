package com.vfxcreator.studio

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vfxcreator.studio.engine.RenderProfile
import com.vfxcreator.studio.engine.StudioBlendMode
import com.vfxcreator.studio.engine.StudioTransitionMath

private data class WorkspaceEntry(val title: String, val summary: String, val maturity: String)

@Composable
fun AdvancedWorkspaceHub(database: com.vfxcreator.studio.data.ProjectDatabase, projectId: Long, onParticlesApplied: (com.vfxcreator.studio.vfx.ParticleOverlaySettings?) -> Unit) {
    val workspaces = remember {
        listOf(
            WorkspaceEntry("Home Studio", "Projects, recent work and asset access", "AVAILABLE"),
            WorkspaceEntry("Video Editing", "Import, trim, split, timeline and playback", "AVAILABLE"),
            WorkspaceEntry("Advanced VFX", "Chroma key, masks, compositing and effects", "FOUNDATION"),
            WorkspaceEntry("3D & CGI", "Scene, object, camera, material and lighting controls", "FOUNDATION"),
            WorkspaceEntry("Motion Graphics", "Text, stickers, keyframes and animated layers", "PREVIEW"),
            WorkspaceEntry("Color Grading", "Exposure, contrast, saturation and temperature", "FOUNDATION"),
            WorkspaceEntry("Audio Studio", "Multitrack audio, mixer, fades and clip gain", "AVAILABLE"),
            WorkspaceEntry("AI Creative Studio", "Assisted captions and creative workflow entry points", "PLANNED"),
            WorkspaceEntry("Simulation Lab", "Particles, gravity, lifetime and simulation presets", "FOUNDATION"),
            WorkspaceEntry("Assets Library", "Reusable project assets and templates", "PLANNED"),
            WorkspaceEntry("Export Center", "Output profile and render quality controls", "FOUNDATION"),
            WorkspaceEntry("Settings & Projects", "Project preferences, recovery and performance", "AVAILABLE")
        )
    }
    var selected by remember { mutableStateOf(1) }
    var exposure by remember { mutableStateOf(0f) }
    var contrast by remember { mutableStateOf(1f) }
    var saturation by remember { mutableStateOf(1f) }
    var chromaSoftness by remember { mutableStateOf(0.1f) }
    var particleRate by remember { mutableStateOf(30f) }
    var transitionMs by remember { mutableStateOf(500f) }
    var renderChoice by remember { mutableStateOf("FULL HD • 30 FPS") }
    var blend by remember { mutableStateOf(StudioBlendMode.NORMAL) }
    var status by remember { mutableStateOf("Select a workspace to open its controls.") }

    Surface(color = Color(0xFF101522), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("12 CREATIVE WORKSPACES", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                workspaces.forEachIndexed { index, workspace ->
                    if (selected == index) {
                        Button(onClick = { selected = index }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D4BC3))) {
                            Text(workspace.title, fontSize = 10.sp)
                        }
                    } else {
                        OutlinedButton(onClick = { selected = index }) { Text(workspace.title, fontSize = 10.sp) }
                    }
                }
            }
            val active = workspaces[selected]
            Text(active.title.uppercase(), color = Color(0xFFC4B5FD), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(active.summary, color = Color(0xFFA7A4B8), fontSize = 11.sp)
            Text("MODULE STATUS: ${active.maturity}", color = Color(0xFF86EFAC), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            when (selected) {
                0 -> Text("Create and reopen local projects from the Home screen.", color = Color.White, fontSize = 11.sp)
                1 -> Text("Video import, playback, trim, split, multi-clip timeline and MP4 export are available.", color = Color.White, fontSize = 11.sp)
                2 -> {
                    Text("Chroma softness ${(chromaSoftness * 100).toInt()}% • blend mode ${blend.name}", color = Color.White, fontSize = 11.sp)
                    Slider(value = chromaSoftness, onValueChange = { chromaSoftness = it }, valueRange = 0f..1f)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        StudioBlendMode.values().forEach { mode ->
                            OutlinedButton(onClick = { blend = mode }) { Text(mode.name, fontSize = 9.sp) }
                        }
                    }
                    Text("GPU chroma key and mask effects are connected to preview and MP4 export. Layered video tracks are composed during export; per-layer blend-mode controls remain pending.", color = Color(0xFFFBBF24), fontSize = 9.sp)
                }
                3 -> {
                    Text("Live OpenGL ES viewport supports touch rotation, X/Y/Z transforms, scale, Wavefront OBJ import and saved scene settings. Mesh editing, materials, lighting and final-video 3D rendering remain pending.", color = Color(0xFFFBBF24), fontSize = 10.sp)
                    ThreeDViewportPanel(database = database, projectId = projectId)
                }
                4 -> Text("Text and sticker preview plus keyframe editor are available. Saved overlays and keyframes are rendered into full timeline MP4 export.", color = Color(0xFFFBBF24), fontSize = 10.sp)
                5 -> {
                    Text("Exposure ${exposure.format2()} • Contrast ${contrast.format2()} • Saturation ${saturation.format2()}", color = Color.White, fontSize = 10.sp)
                    Slider(value = exposure, onValueChange = { exposure = it }, valueRange = -4f..4f)
                    Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0f..3f)
                    Slider(value = saturation, onValueChange = { saturation = it }, valueRange = 0f..3f)
                    Text("Exposure, contrast and HSL saturation apply to preview and MP4 export. Temperature, tint and curves remain to be added.", color = Color(0xFFFBBF24), fontSize = 9.sp)
                }
                6 -> Text("Audio tracks, live mixer, per-clip gain and fade envelopes are implemented in preview/export.", color = Color.White, fontSize = 10.sp)
                7 -> {
                    Text("On-device image text recognition is available. Other AI editing models are not connected yet.", color = Color(0xFFFBBF24), fontSize = 10.sp)
                    AiCreativeStudioPanel()
                }
                8 -> {
                    ParticleSimulationPanel(database = database, projectId = projectId, onApply = onParticlesApplied)
                }
                9 -> Text("Asset catalogue and reusable template storage are planned; current project media remains local.", color = Color(0xFFFBBF24), fontSize = 10.sp)
                10 -> {
                    Text("Selected profile: $renderChoice", color = Color.White, fontSize = 11.sp)
                    listOf("HD • 30 FPS", "FULL HD • 30 FPS", "FULL HD • 60 FPS", "4K • 30 FPS").forEach { profile ->
                        OutlinedButton(onClick = { renderChoice = profile }, modifier = Modifier.fillMaxWidth()) { Text(profile, fontSize = 10.sp) }
                    }
                    Text("Output dimensions, frame rate, H.264/HEVC selection and video/audio bitrate are connected to the Transformer export profile. Device-specific encoder validation and long-render stress tests remain.", color = Color(0xFFFBBF24), fontSize = 9.sp)
                }
                11 -> Text("Project database, local project management and device storage are available. Backup/recovery controls remain planned.", color = Color.White, fontSize = 10.sp)
            }
            if (selected == 4) {
                Text("Transition preview easing: ${(StudioTransitionMath.progress(transitionMs.toLong(), 1000L) * 100).toInt()}%", color = Color.White, fontSize = 10.sp)
                Slider(value = transitionMs, onValueChange = { transitionMs = it }, valueRange = 0f..1000f)
            }
            Text(status, color = Color(0xFFA7A4B8), fontSize = 9.sp)
        }
    }
}

private fun Float.format2(): String = String.format(java.util.Locale.US, "%.2f", this)
