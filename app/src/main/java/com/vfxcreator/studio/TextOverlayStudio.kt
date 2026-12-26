package com.vfxcreator.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vfxcreator.studio.data.LayerType
import com.vfxcreator.studio.data.ProjectDatabase
import com.vfxcreator.studio.data.StudioLayer
import com.vfxcreator.studio.data.StudioKeyframe
import com.vfxcreator.studio.engine.TimelineEngine
import com.vfxcreator.studio.data.TrackType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val OverlayPanel = Color(0xFF111827)
private val OverlayText = Color(0xFFF4F2FF)
private val OverlayMuted = Color(0xFFA7A4B8)
private val OverlayAccent = Color(0xFF8B5CF6)

@Composable
fun TextOverlayPreview(
    database: ProjectDatabase,
    projectId: Long,
    playheadMs: Long,
    hiddenTrackIds: Set<Long> = emptySet()
) {
    val layers = remember(projectId) { mutableStateListOf<StudioLayer>() }
    LaunchedEffect(projectId, hiddenTrackIds) {
        while (true) {
            val saved = withContext(Dispatchers.IO) { database.getLayers(projectId) }
            layers.clear()
            layers.addAll(saved.filter {
                (it.type == LayerType.TEXT || it.type == LayerType.STICKER) && it.trackId !in hiddenTrackIds
            })
            delay(500)
        }
    }
    val visibleLayers = layers.filter {
        TextOverlayTiming.isVisible(it.startMs, it.durationMs, playheadMs)
    }
    visibleLayers.forEach { layer ->
        AnimatedTextLayerPreview(database = database, layer = layer, playheadMs = playheadMs)
    }
}


@Composable
private fun AnimatedTextLayerPreview(
    database: ProjectDatabase,
    layer: StudioLayer,
    playheadMs: Long
) {
    val animatedValues = remember(layer.id) { mutableStateListOf<StudioKeyframe>() }
    LaunchedEffect(layer.id) {
        animatedValues.clear()
        val properties = listOf("OPACITY", "SCALE", "ROTATION", "POSITION_X", "POSITION_Y")
        val loaded = withContext(Dispatchers.IO) {
            properties.flatMap { database.getKeyframes(layer.id, it) }
        }
        animatedValues.addAll(loaded)
    }
    val style = layer.payloadJson.split("|")
    val color = runCatching {
        Color(android.graphics.Color.parseColor(style.getOrNull(0) ?: "#FFFFFFFF"))
    }.getOrDefault(Color.White)
    val size = style.getOrNull(1)?.toFloatOrNull()?.coerceIn(12f, 80f) ?: 32f
    val opacity = TimelineEngine.evaluateKeyframes(animatedValues.filter { it.property == "OPACITY" }, playheadMs, 1f).coerceIn(0f, 1f)
    val scale = TimelineEngine.evaluateKeyframes(animatedValues.filter { it.property == "SCALE" }, playheadMs, 1f).coerceIn(0.1f, 4f)
    val rotation = TimelineEngine.evaluateKeyframes(animatedValues.filter { it.property == "ROTATION" }, playheadMs, 0f).coerceIn(-360f, 360f)
    val positionX = TimelineEngine.evaluateKeyframes(animatedValues.filter { it.property == "POSITION_X" }, playheadMs, 0f).coerceIn(-1000f, 1000f)
    val positionY = TimelineEngine.evaluateKeyframes(animatedValues.filter { it.property == "POSITION_Y" }, playheadMs, 0f).coerceIn(-1000f, 1000f)
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val frameWidthPx = with(density) { maxWidth.toPx() }
        val frameHeightPx = with(density) { maxHeight.toPx() }
        val normalizedX = (positionX / 1000f).coerceIn(-1f, 1f)
        val normalizedY = (-0.72f + positionY / 1000f).coerceIn(-1f, 1f)
        Text(
            text = layer.name,
            color = color,
            fontSize = size.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationZ = rotation
                    translationX = normalizedX * frameWidthPx / 2f
                    translationY = -normalizedY * frameHeightPx / 2f
                    alpha = opacity
                }
                .background(Color(0x99000000), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
fun TextOverlayStudioPanel(database: ProjectDatabase, projectId: Long, playheadMs: Long, defaultDurationMs: Long) {
    val scope = rememberCoroutineScope()
    val layers = remember(projectId) { mutableStateListOf<StudioLayer>() }
    var text by remember(projectId) { mutableStateOf("") }
    var startInput by remember(projectId) { mutableStateOf("0") }
    var durationInput by remember(projectId) { mutableStateOf(defaultDurationMs.coerceAtLeast(1000L).toString()) }
    var fontSize by remember(projectId) { mutableStateOf(32f) }
    var colorHex by remember(projectId) { mutableStateOf("#FFFFFFFF") }
    var layerType by remember(projectId) { mutableStateOf(LayerType.TEXT) }
    var selectedLayerId by remember(projectId) { mutableStateOf<Long?>(null) }
    var status by remember(projectId) { mutableStateOf("Add editable text or emoji sticker overlays.") }

    fun refresh() {
        scope.launch {
            val saved = withContext(Dispatchers.IO) { database.getLayers(projectId) }
            layers.clear()
            layers.addAll(saved.filter { it.type == LayerType.TEXT || it.type == LayerType.STICKER })
        }
    }
    LaunchedEffect(projectId) { refresh() }

    Surface(color = OverlayPanel, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("TEXT & STICKER OVERLAYS", color = OverlayText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedButton(onClick = { layerType = LayerType.TEXT; selectedLayerId = null; text = "" }, modifier = Modifier.weight(1f)) { Text("TEXT") }
                OutlinedButton(onClick = { layerType = LayerType.STICKER; selectedLayerId = null; text = "" }, modifier = Modifier.weight(1f)) { Text("STICKER") }
            }
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(120) }, modifier = Modifier.fillMaxWidth(),
                label = { Text(if (layerType == LayerType.TEXT) "Overlay text" else "Emoji sticker") },
                placeholder = { Text(if (layerType == LayerType.TEXT) "Your title here" else "✨ 🔥 ❤️") }, maxLines = 3
            )
            if (layerType == LayerType.STICKER) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("✨", "🔥", "❤️", "⭐", "⚡", "🎬").forEach { emoji ->
                        Text(emoji, modifier = Modifier.clickable { text = emoji }.padding(5.dp), fontSize = 22.sp)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = startInput, onValueChange = { startInput = it.filter(Char::isDigit).take(9) }, modifier = Modifier.weight(1f), label = { Text("Start (ms)") }, singleLine = true)
                OutlinedTextField(value = durationInput, onValueChange = { durationInput = it.filter(Char::isDigit).take(9) }, modifier = Modifier.weight(1f), label = { Text("Duration (ms)") }, singleLine = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("#FFFFFFFF", "#FFFFD54F", "#FF80DEEA", "#FFFF8A80").forEach { hex ->
                    Box(Modifier.width(34.dp).height(28.dp).background(Color(android.graphics.Color.parseColor(hex)), RoundedCornerShape(6.dp)).clickable { colorHex = hex })
                }
                Text(colorHex, color = OverlayMuted, fontSize = 10.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Font size", color = OverlayMuted, fontSize = 10.sp)
                Text("${fontSize.toInt()} sp", color = OverlayText, fontSize = 10.sp)
            }
            Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 12f..80f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { startInput = playheadMs.coerceAtLeast(0L).toString() }, modifier = Modifier.weight(1f)) { Text("USE PLAYHEAD") }
                Button(
                    onClick = {
                        val clean = text.trim()
                        val start = startInput.toLongOrNull()
                        val duration = durationInput.toLongOrNull()
                        if (clean.isEmpty() || start == null || duration == null || duration <= 0L) {
                            status = "Enter overlay content and a valid positive duration."
                        } else {
                            scope.launch {
                                try {
                                    val type = if (layerType == LayerType.TEXT) TrackType.TEXT else TrackType.GRAPHICS
                                    var track = withContext(Dispatchers.IO) { database.getTracks(projectId).firstOrNull { it.type == type } }
                                    if (track == null) {
                                        val trackId = withContext(Dispatchers.IO) {
                                            database.createTrack(projectId, if (layerType == LayerType.TEXT) "Text 1" else "Stickers 1", type)
                                        }
                                        track = withContext(Dispatchers.IO) { database.getTracks(projectId).firstOrNull { it.id == trackId } }
                                    }
                                    val targetTrack = track ?: error("Could not create overlay track.")
                                    val payload = "$colorHex|$fontSize"
                                    val editingId = selectedLayerId
                                    if (editingId == null) {
                                        withContext(Dispatchers.IO) { database.createLayer(projectId, targetTrack.id, layerType, clean, payload, start, duration) }
                                        status = "Overlay added to project."
                                    } else {
                                        withContext(Dispatchers.IO) { database.updateLayer(editingId, clean, payload, start, duration) }
                                        status = "Overlay updated."
                                    }
                                    selectedLayerId = null
                                    text = ""
                                    refresh()
                                } catch (error: Exception) {
                                    val reason = error.localizedMessage ?: "unknown error"
                                    status = "Could not save overlay: $reason"
                                }
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = OverlayAccent)
                ) { Text(if (selectedLayerId == null) "ADD OVERLAY" else "SAVE CHANGES") }
            }
            if (layers.isNotEmpty()) {
                Text("SAVED OVERLAYS", color = OverlayMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                layers.forEach { layer ->
                    Row(
                        Modifier.fillMaxWidth()
                            .background(if (selectedLayerId == layer.id) Color(0xFF44336F) else Color(0xFF20283A), RoundedCornerShape(8.dp))
                            .clickable {
                                selectedLayerId = layer.id
                                text = layer.name
                                layerType = layer.type
                                startInput = layer.startMs.toString()
                                durationInput = layer.durationMs.toString()
                                val style = layer.payloadJson.split("|")
                                colorHex = style.getOrNull(0) ?: "#FFFFFFFF"
                                fontSize = style.getOrNull(1)?.toFloatOrNull()?.coerceIn(12f, 80f) ?: 32f
                            }.padding(9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(layer.name, color = OverlayText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${layer.type.name} • ${layer.startMs}ms → ${layer.startMs + layer.durationMs}ms", color = OverlayMuted, fontSize = 9.sp)
                        }
                        Text("×", color = Color(0xFFFCA5A5), fontSize = 18.sp, modifier = Modifier.clickable {
                            scope.launch {
                                withContext(Dispatchers.IO) { database.deleteLayer(projectId, layer.id) }
                                if (selectedLayerId == layer.id) { selectedLayerId = null; text = "" }
                                refresh()
                                status = "Overlay deleted."
                            }
                        }.padding(4.dp))
                    }
                }
            }
            Text(status, color = OverlayMuted, fontSize = 10.sp)
            Text("Saved text/sticker overlays and keyframe animation are composited into full timeline MP4 export.", color = OverlayMuted, fontSize = 9.sp)
        }
    }
}

object TextOverlayTiming {
    fun isVisible(startMs: Long, durationMs: Long, playheadMs: Long): Boolean {
        if (startMs < 0L || durationMs < 0L || playheadMs < 0L) return false
        return playheadMs >= startMs && (durationMs == 0L || playheadMs < startMs + durationMs)
    }
}
