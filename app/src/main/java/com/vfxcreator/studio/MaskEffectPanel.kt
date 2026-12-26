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
import com.vfxcreator.studio.vfx.MaskEffectSettings
import com.vfxcreator.studio.vfx.MaskShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MaskEffectPanel(
    database: ProjectDatabase,
    projectId: Long,
    onApply: (MaskEffectSettings?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var enabled by remember(projectId) { mutableStateOf(false) }
    var shape by remember(projectId) { mutableStateOf(MaskShape.RECTANGLE) }
    var feather by remember(projectId) { mutableStateOf(0.08f) }
    var inverted by remember(projectId) { mutableStateOf(false) }
    var centerX by remember(projectId) { mutableStateOf(0.5f) }
    var centerY by remember(projectId) { mutableStateOf(0.5f) }
    var width by remember(projectId) { mutableStateOf(0.42f) }
    var height by remember(projectId) { mutableStateOf(0.42f) }
    var rotationDegrees by remember(projectId) { mutableStateOf(0f) }
    var status by remember(projectId) { mutableStateOf("Mask is disabled.") }

    LaunchedEffect(projectId) {
        val saved = withContext(Dispatchers.IO) {
            database.getEffects(projectId).firstOrNull { it.type == "global_mask" && it.enabled }
        }
        val parsed = saved?.let { MaskEffectSettings.parse(it.parametersJson) }
        if (parsed != null) {
            enabled = true
            shape = parsed.shape
            feather = parsed.feather
            inverted = parsed.inverted
            centerX = parsed.centerX
            centerY = parsed.centerY
            width = parsed.width
            height = parsed.height
            rotationDegrees = parsed.rotationDegrees
            onApply(parsed)
            status = "Saved GPU mask loaded."
        } else {
            onApply(null)
        }
    }

    Surface(color = Color(0xFF111827), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("MASK • GPU PREVIEW / EXPORT", color = Color.White, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MaskShape.values().forEach { item ->
                    OutlinedButton(onClick = { shape = item }, modifier = Modifier.weight(1f)) {
                        Text(item.name, fontSize = 9.sp)
                    }
                }
            }
            Text("Rotation ${rotationDegrees.toInt()}°", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = rotationDegrees, onValueChange = { rotationDegrees = it }, valueRange = 0f..360f)
            Text("Feather ${(feather * 100).toInt()}%", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = feather, onValueChange = { feather = it }, valueRange = 0f..0.5f)
            Text("Width ${(width * 100).toInt()}% • Height ${(height * 100).toInt()}%", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = width, onValueChange = { width = it }, valueRange = 0.05f..1f)
            Slider(value = height, onValueChange = { height = it }, valueRange = 0.05f..1f)
            Text("Center X ${(centerX * 100).toInt()}% • Y ${(centerY * 100).toInt()}%", color = Color(0xFFA7A4B8), fontSize = 10.sp)
            Slider(value = centerX, onValueChange = { centerX = it }, valueRange = 0f..1f)
            Slider(value = centerY, onValueChange = { centerY = it }, valueRange = 0f..1f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { inverted = !inverted }, modifier = Modifier.weight(1f)) {
                    Text(if (inverted) "INVERTED" else "NORMAL")
                }
                OutlinedButton(onClick = { enabled = !enabled }, modifier = Modifier.weight(1f)) {
                    Text(if (enabled) "ENABLED" else "DISABLED")
                }
            }
            Button(
                onClick = {
                    scope.launch {
                        try {
                            val settings = MaskEffectSettings(
                                shape, feather, inverted, centerX, centerY, width, height, rotationDegrees
                            )
                            if (enabled) {
                                withContext(Dispatchers.IO) {
                                    database.upsertProjectEffect(projectId, "global_mask", settings.encode())
                                }
                                onApply(settings)
                                status = "Mask saved for preview and full MP4 export."
                            } else {
                                val old = withContext(Dispatchers.IO) {
                                    database.getEffects(projectId).firstOrNull { it.type == "global_mask" }
                                }
                                if (old != null) withContext(Dispatchers.IO) {
                                    database.deleteProjectEffect(projectId, old.id)
                                }
                                onApply(null)
                                status = "Mask disabled."
                            }
                        } catch (error: Exception) {
                            status = "Could not save mask: ${error.localizedMessage ?: "unknown error"}"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("APPLY MASK") }
            Text(status, color = Color(0xFFA7A4B8), fontSize = 9.sp)
        }
    }
}
