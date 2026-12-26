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
import com.vfxcreator.studio.vfx.ChromaKeyEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ChromaKeyPanel(
    database: ProjectDatabase,
    projectId: Long,
    onApply: (ChromaKeyEffect?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var enabled by remember(projectId) { mutableStateOf(false) }
    var threshold by remember(projectId) { mutableStateOf(0.25f) }
    var softness by remember(projectId) { mutableStateOf(0.1f) }
    var spill by remember(projectId) { mutableStateOf(0.5f) }
    var status by remember(projectId) { mutableStateOf("Green-screen keying is disabled.") }

    LaunchedEffect(projectId) {
        val saved = withContext(Dispatchers.IO) {
            database.getEffects(projectId).firstOrNull { it.type == "global_chroma_key" && it.enabled }
        }
        val parsed = saved?.let { ChromaKeyEffect.parseSettings(it.parametersJson) }
        if (parsed != null) {
            enabled = true
            threshold = parsed.threshold
            softness = parsed.softness
            spill = parsed.spillSuppression
            onApply(parsed)
            status = "Saved GPU chroma key loaded."
        } else {
            onApply(null)
        }
    }

    Surface(color = Color(0xFF111827), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("CHROMA KEY • GPU PREVIEW / EXPORT", color = Color.White, fontSize = 11.sp)
            Text("Key color: Green • Alpha edge and spill suppression are processed by a Media3 GPU shader.", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedButton(onClick = { enabled = !enabled }, modifier = Modifier.weight(1f)) {
                    Text(if (enabled) "ENABLED" else "DISABLED")
                }
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                val current = ChromaKeyEffect(threshold = threshold, softness = softness, spillSuppression = spill)
                                if (enabled) {
                                    withContext(Dispatchers.IO) {
                                        database.upsertProjectEffect(projectId, "global_chroma_key", current.encodeSettings())
                                    }
                                    onApply(current)
                                    status = "Green-screen key saved for preview and full MP4 export."
                                } else {
                                    val old = withContext(Dispatchers.IO) {
                                        database.getEffects(projectId).firstOrNull { it.type == "global_chroma_key" }
                                    }
                                    if (old != null) withContext(Dispatchers.IO) {
                                        database.deleteProjectEffect(projectId, old.id)
                                    }
                                    onApply(null)
                                    status = "Chroma key disabled."
                                }
                            } catch (error: Exception) {
                                status = "Could not save chroma key: ${error.localizedMessage ?: "unknown error"}"
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("APPLY") }
            }
            Text("Threshold ${(threshold * 100).toInt()}%", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = threshold, onValueChange = { threshold = it }, valueRange = 0f..0.9f)
            Text("Edge softness ${(softness * 100).toInt()}%", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = softness, onValueChange = { softness = it }, valueRange = 0.01f..0.5f)
            Text("Spill suppression ${(spill * 100).toInt()}%", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = spill, onValueChange = { spill = it }, valueRange = 0f..1f)
            Text(status, color = Color(0xFFA7A4B8), fontSize = 9.sp)
        }
    }
}
