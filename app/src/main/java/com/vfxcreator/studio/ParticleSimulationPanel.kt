package com.vfxcreator.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vfxcreator.studio.data.ProjectDatabase
import com.vfxcreator.studio.vfx.ParticleOverlaySettings
import com.vfxcreator.studio.vfx.ParticleStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ParticleSimulationPanel(
    database: ProjectDatabase,
    projectId: Long,
    onApply: (ParticleOverlaySettings?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var enabled by remember(projectId) { mutableStateOf(false) }
    var rate by remember(projectId) { mutableStateOf(35f) }
    var size by remember(projectId) { mutableStateOf(5f) }
    var lifetime by remember(projectId) { mutableStateOf(1600f) }
    var gravity by remember(projectId) { mutableStateOf(0.18f) }
    var style by remember(projectId) { mutableStateOf(ParticleStyle.SPARKS) }
    var status by remember(projectId) { mutableStateOf("Particle layer is disabled.") }

    LaunchedEffect(projectId) {
        val saved = withContext(Dispatchers.IO) {
            database.getEffects(projectId).firstOrNull { it.type == "global_particles" && it.enabled }
        }
        val parsed = saved?.let { ParticleOverlaySettings.parse(it.parametersJson) }
        if (parsed != null) {
            enabled = true
            rate = parsed.emissionRate.toFloat()
            size = parsed.particleSize
            lifetime = parsed.lifetimeMs.toFloat()
            gravity = parsed.gravity
            style = parsed.style
            onApply(parsed)
            status = "Saved particle layer loaded."
        } else {
            onApply(null)
        }
    }

    Surface(color = Color(0xFF111827), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("PARTICLE SIMULATION • GPU COMPOSITE", color = Color.White, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ParticleStyle.values().forEach { item ->
                    OutlinedButton(onClick = { style = item }, modifier = Modifier.weight(1f)) {
                        Text(item.name, fontSize = 8.sp)
                    }
                }
            }
            Text("Emission rate: ${rate.toInt()} / sec", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = rate, onValueChange = { rate = it }, valueRange = 1f..180f)
            Text("Particle size: ${size.toInt()} px", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = size, onValueChange = { size = it }, valueRange = 1f..24f)
            Text("Lifetime: ${lifetime.toInt()} ms", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = lifetime, onValueChange = { lifetime = it }, valueRange = 300f..5000f)
            Text("Gravity: ${String.format(java.util.Locale.US, "%.2f", gravity)}", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = gravity, onValueChange = { gravity = it }, valueRange = -0.5f..1f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedButton(onClick = { enabled = !enabled }, modifier = Modifier.weight(1f)) {
                    Text(if (enabled) "ENABLED" else "DISABLED")
                }
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                val settings = ParticleOverlaySettings(rate.toInt(), size, lifetime.toLong(), gravity, style)
                                if (enabled) {
                                    withContext(Dispatchers.IO) {
                                        database.upsertProjectEffect(projectId, "global_particles", settings.encode())
                                    }
                                    onApply(settings)
                                    status = "Particle layer saved for preview and MP4 export."
                                } else {
                                    val old = withContext(Dispatchers.IO) {
                                        database.getEffects(projectId).firstOrNull { it.type == "global_particles" }
                                    }
                                    if (old != null) withContext(Dispatchers.IO) {
                                        database.deleteProjectEffect(projectId, old.id)
                                    }
                                    onApply(null)
                                    status = "Particle layer disabled."
                                }
                            } catch (error: Exception) {
                                status = "Could not save particle layer: ${error.localizedMessage ?: "unknown error"}"
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("APPLY") }
            }
            Text(status, color = Color(0xFFA7A4B8), fontSize = 9.sp)
        }
    }
}
