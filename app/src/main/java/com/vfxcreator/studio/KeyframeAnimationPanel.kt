package com.vfxcreator.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vfxcreator.studio.data.InterpolationType
import com.vfxcreator.studio.data.ProjectDatabase
import com.vfxcreator.studio.data.StudioKeyframe
import com.vfxcreator.studio.data.StudioLayer
import com.vfxcreator.studio.engine.TimelineEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val KeyframeBackground = Color(0xFF111827)
private val KeyframeText = Color(0xFFF4F2FF)
private val KeyframeMuted = Color(0xFFA7A4B8)
private val KeyframeAccent = Color(0xFF8B5CF6)

private data class AnimatedProperty(
    val key: String,
    val label: String,
    val range: ClosedFloatingPointRange<Float>,
    val initial: Float
)

private val animatedProperties = listOf(
    AnimatedProperty("OPACITY", "Opacity", 0f..1f, 1f),
    AnimatedProperty("SCALE", "Scale", 0.1f..4f, 1f),
    AnimatedProperty("ROTATION", "Rotation", -360f..360f, 0f),
    AnimatedProperty("POSITION_X", "Position X", -1000f..1000f, 0f),
    AnimatedProperty("POSITION_Y", "Position Y", -1000f..1000f, 0f)
)

@Composable
fun KeyframeAnimationPanel(
    database: ProjectDatabase,
    projectId: Long,
    playheadMs: Long
) {
    val scope = rememberCoroutineScope()
    val layers = remember(projectId) { mutableStateListOf<StudioLayer>() }
    val keyframes = remember(projectId) { mutableStateListOf<StudioKeyframe>() }
    var selectedLayerId by remember(projectId) { mutableStateOf<Long?>(null) }
    var selectedProperty by remember(projectId) { mutableStateOf(animatedProperties.first().key) }
    var selectedInterpolation by remember(projectId) { mutableStateOf(InterpolationType.LINEAR) }
    var value by remember(projectId) { mutableStateOf(1f) }
    var status by remember(projectId) { mutableStateOf("Choose a layer, move the playhead, then add animation keyframes.") }

    val property = animatedProperties.first { it.key == selectedProperty }

    LaunchedEffect(projectId) {
        val saved = withContext(Dispatchers.IO) { database.getLayers(projectId) }
            .filter { it.type.name != "AUDIO" }
        layers.clear()
        layers.addAll(saved)
        selectedLayerId = saved.firstOrNull()?.id
    }

    LaunchedEffect(selectedLayerId, selectedProperty) {
        val layerId = selectedLayerId
        if (layerId != null) {
            val saved = withContext(Dispatchers.IO) {
                database.getKeyframes(layerId, selectedProperty)
            }
            keyframes.clear()
            keyframes.addAll(saved)
            value = TimelineEngine.evaluateKeyframes(saved, playheadMs, property.initial)
                .coerceIn(property.range.start, property.range.endInclusive)
        } else {
            keyframes.clear()
            value = property.initial
        }
    }

    val evaluatedValue = TimelineEngine.evaluateKeyframes(
        keyframes, playheadMs, property.initial
    )

    Surface(color = KeyframeBackground, shape = RoundedCornerShape(14.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("KEYFRAME ANIMATION", color = KeyframeText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Keyframes are saved per layer and evaluated at the current playhead.", color = KeyframeMuted, fontSize = 10.sp)

            if (layers.isEmpty()) {
                Text("Add a text, sticker or graphics layer before creating keyframes.", color = KeyframeMuted, fontSize = 11.sp)
            } else {
                Text("TARGET LAYER", color = KeyframeMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                layers.forEach { layer ->
                    OutlinedButton(
                        onClick = { selectedLayerId = layer.id },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selectedLayerId == layer.id) Color(0xFF3B2C66) else Color.Transparent,
                            contentColor = KeyframeText
                        )
                    ) {
                        Text(layer.name, fontSize = 10.sp, maxLines = 1)
                    }
                }

                Text("ANIMATED PROPERTY", color = KeyframeMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    animatedProperties.take(3).forEach { item ->
                        OutlinedButton(
                            onClick = { selectedProperty = item.key },
                            modifier = Modifier.weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selectedProperty == item.key) Color(0xFF3B2C66) else Color.Transparent
                            )
                        ) { Text(item.label, fontSize = 8.sp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    animatedProperties.drop(3).forEach { item ->
                        OutlinedButton(
                            onClick = { selectedProperty = item.key },
                            modifier = Modifier.weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selectedProperty == item.key) Color(0xFF3B2C66) else Color.Transparent
                            )
                        ) { Text(item.label, fontSize = 8.sp) }
                    }
                }

                Text("${property.label}: ${"%.2f".format(value)}", color = KeyframeText, fontSize = 11.sp)
                Slider(
                    value = value.coerceIn(property.range.start, property.range.endInclusive),
                    onValueChange = { value = it },
                    valueRange = property.range
                )
                Text("Playhead: ${playheadMs.coerceAtLeast(0L)} ms • Evaluated: ${"%.2f".format(evaluatedValue)}", color = KeyframeMuted, fontSize = 10.sp)

                Text("INTERPOLATION", color = KeyframeMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(InterpolationType.HOLD, InterpolationType.LINEAR, InterpolationType.EASE_IN_OUT).forEach { item ->
                        OutlinedButton(
                            onClick = { selectedInterpolation = item },
                            modifier = Modifier.weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selectedInterpolation == item) Color(0xFF3B2C66) else Color.Transparent
                            )
                        ) { Text(item.name.replace("_", " "), fontSize = 8.sp) }
                    }
                }

                Button(
                    onClick = {
                        val layerId = selectedLayerId ?: return@Button
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    database.saveKeyframe(
                                        projectId, layerId, selectedProperty,
                                        playheadMs.coerceAtLeast(0L), value, selectedInterpolation
                                    )
                                }
                                val saved = withContext(Dispatchers.IO) {
                                    database.getKeyframes(layerId, selectedProperty)
                                }
                                keyframes.clear()
                                keyframes.addAll(saved)
                                status = "Keyframe saved at ${playheadMs.coerceAtLeast(0L)} ms."
                            } catch (error: Exception) {
                                status = "Could not save keyframe: ${error.localizedMessage ?: "unknown error"}"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = KeyframeAccent)
                ) { Text("＋ ADD / UPDATE KEYFRAME") }

                Text("SAVED KEYFRAMES (${keyframes.size})", color = KeyframeMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                keyframes.forEach { frame ->
                    Row(
                        Modifier.fillMaxWidth().background(Color(0xFF20283A), RoundedCornerShape(8.dp))
                            .clickable { value = frame.value.coerceIn(property.range.start, property.range.endInclusive) }
                            .padding(9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${frame.timeMs} ms", color = KeyframeText, fontSize = 10.sp)
                            Text("${"%.2f".format(frame.value)} • ${frame.interpolation.name}", color = KeyframeMuted, fontSize = 9.sp)
                        }
                        Text("DELETE", color = Color(0xFFFCA5A5), fontSize = 9.sp,
                            modifier = Modifier.clickable {
                                val layerId = selectedLayerId
                                if (layerId != null) {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            database.deleteKeyframe(projectId, layerId, frame.id)
                                        }
                                        val updated = withContext(Dispatchers.IO) {
                                            database.getKeyframes(layerId, selectedProperty)
                                        }
                                        keyframes.clear()
                                        keyframes.addAll(updated)
                                        status = "Keyframe at ${frame.timeMs} ms deleted."
                                    }
                                }
                            }.padding(6.dp))
                    }
                }
            }
            Text(status, color = KeyframeMuted, fontSize = 10.sp)
        }
    }
}
