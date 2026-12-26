package com.vfxcreator.studio

import androidx.compose.foundation.background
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vfxcreator.studio.data.ProjectAudioClip
import com.vfxcreator.studio.data.ProjectDatabase
import com.vfxcreator.studio.data.StudioTrack
import com.vfxcreator.studio.data.TrackType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val AudioPanelBackground = Color(0xFF111827)
private val AudioPanelCard = Color(0xFF20283A)
private val AudioPanelText = Color(0xFFF4F2FF)
private val AudioPanelMuted = Color(0xFFA7A4B8)
private val AudioPanelAccent = Color(0xFF8B5CF6)

@Composable
fun AudioTrackPanel(
    database: ProjectDatabase,
    projectId: Long,
    selectedClipId: Long? = null,
    onImportAudio: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val tracks = remember(projectId) { mutableStateListOf<StudioTrack>() }
    val clips = remember(projectId) { mutableStateListOf<ProjectAudioClip>() }
    var selectedTrackId by remember(projectId) { mutableStateOf<Long?>(null) }
    var status by remember(projectId) { mutableStateOf("Audio clips are saved independently and included in full timeline export.") }

    fun refresh() {
        scope.launch {
            val loadedTracks = withContext(Dispatchers.IO) { database.getTracks(projectId).filter { it.type == TrackType.AUDIO } }
            val loadedClips = withContext(Dispatchers.IO) { database.getAudioClips(projectId) }
            tracks.clear()
            tracks.addAll(loadedTracks)
            clips.clear()
            clips.addAll(loadedClips)
            if (selectedTrackId == null || loadedTracks.none { it.id == selectedTrackId }) {
                selectedTrackId = loadedTracks.firstOrNull()?.id
            }
        }
    }

    LaunchedEffect(projectId) {
        withContext(Dispatchers.IO) { database.ensureDefaultTracks(projectId) }
        refresh()
    }

    LaunchedEffect(selectedClipId, clips.size) {
        val selectedClip = clips.firstOrNull { it.id == selectedClipId }
        if (selectedClip != null) selectedTrackId = selectedClip.trackId
    }

    Surface(color = AudioPanelBackground, shape = RoundedCornerShape(14.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("AUDIO TIMELINE", color = AudioPanelText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("${tracks.size} tracks • ${clips.size} clips", color = AudioPanelMuted, fontSize = 10.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onImportAudio,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AudioPanelAccent)
                ) { Text("＋ Import Audio", fontSize = 11.sp) }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                val number = database.getTracks(projectId).count { it.type == TrackType.AUDIO } + 1
                                database.createTrack(projectId, "Audio $number", TrackType.AUDIO)
                            }
                            refresh()
                            status = "New independent audio track created."
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("＋ Add Track", fontSize = 11.sp) }
            }
            if (tracks.isEmpty()) {
                Text("Create an audio track to begin.", color = AudioPanelMuted, fontSize = 11.sp)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tracks.forEach { track ->
                        val selected = selectedTrackId == track.id
                        OutlinedButton(
                            onClick = { selectedTrackId = track.id },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) Color(0xFF3B2C66) else AudioPanelCard,
                                contentColor = AudioPanelText
                            )
                        ) {
                            Text(track.name, fontSize = 9.sp, maxLines = 1)
                        }
                    }
                }
                val selectedTrack = tracks.firstOrNull { it.id == selectedTrackId }
                val visibleClips = clips.filter { it.trackId == selectedTrackId }
                if (visibleClips.isEmpty()) {
                    Text("No clips on ${selectedTrack?.name ?: "this track"}. Import an audio file to add one.", color = AudioPanelMuted, fontSize = 11.sp)
                }
                visibleClips.forEach { clip ->
                    Column(
                        Modifier.fillMaxWidth()
                            .background(if (clip.id == selectedClipId) Color(0xFF3B2C66) else AudioPanelCard, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text((if (clip.id == selectedClipId) "SELECTED • " else "") + clip.displayName, color = AudioPanelText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("Source ${audioTime(clip.sourceInMs)}–${audioTime(clip.sourceOutMs)} • Duration ${audioTime(clip.sourceDurationMs)}", color = AudioPanelMuted, fontSize = 9.sp)
                        var position by remember(clip.id, clip.timelineStartMs) { mutableStateOf(clip.timelineStartMs.toFloat()) }
                        var volume by remember(clip.id, clip.volume) { mutableStateOf(clip.volume) }
                        var fadeIn by remember(clip.id, clip.fadeInMs) { mutableStateOf(clip.fadeInMs.toFloat()) }
                        var fadeOut by remember(clip.id, clip.fadeOutMs) { mutableStateOf(clip.fadeOutMs.toFloat()) }
                        var sourceIn by remember(clip.id, clip.sourceInMs) { mutableStateOf(clip.sourceInMs.toFloat()) }
                        var sourceOut by remember(clip.id, clip.sourceOutMs) { mutableStateOf(clip.sourceOutMs.toFloat()) }
                        val sourceMaximum = clip.sourceOutMs.coerceAtLeast(1L).toFloat()
                        Text("Timeline position: ${audioTime(position.toLong())}", color = AudioPanelMuted, fontSize = 10.sp)
                        Text("Trim IN: ${audioTime(sourceIn.toLong())}", color = AudioPanelMuted, fontSize = 10.sp)
                        Slider(
                            value = sourceIn.coerceIn(0f, (sourceOut - 1f).coerceAtLeast(0f)),
                            onValueChange = { sourceIn = it.coerceAtMost((sourceOut - 1f).coerceAtLeast(0f)) },
                            valueRange = 0f..(sourceMaximum - 1f).coerceAtLeast(0f)
                        )
                        Text("Trim OUT: ${audioTime(sourceOut.toLong())}", color = AudioPanelMuted, fontSize = 10.sp)
                        Slider(
                            value = sourceOut.coerceIn((sourceIn + 1f).coerceAtMost(sourceMaximum), sourceMaximum),
                            onValueChange = { sourceOut = it.coerceAtLeast(sourceIn + 1f).coerceAtMost(sourceMaximum) },
                            valueRange = (sourceIn + 1f).coerceAtMost(sourceMaximum)..sourceMaximum
                        )
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        database.updateAudioClip(
                                            projectId, clip.id, position.toLong(),
                                            sourceIn.toLong(), sourceOut.toLong(), volume, clip.muted
                                        )
                                    }
                                    refresh()
                                    status = "Audio source trim saved."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Trim IN / OUT", fontSize = 10.sp) }
                        Slider(
                            value = position.coerceIn(0f, 600000f),
                            onValueChange = { position = it },
                            valueRange = 0f..600000f,
                            onValueChangeFinished = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        database.updateAudioClip(projectId, clip.id, position.toLong(), clip.sourceInMs, clip.sourceOutMs, volume, clip.muted)
                                    }
                                    refresh()
                                }
                            }
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Volume ${(volume * 100).toInt()}%", color = AudioPanelMuted, fontSize = 10.sp)
                            Slider(
                                value = volume,
                                onValueChange = { volume = it },
                                modifier = Modifier.weight(1f),
                                onValueChangeFinished = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            database.updateAudioClip(projectId, clip.id, position.toLong(), clip.sourceInMs, clip.sourceOutMs, volume, clip.muted)
                                        }
                                        refresh()
                                    }
                                }
                            )
                        }
                        Text("Fade IN: ${(fadeIn / 1000f).formatAudioSeconds()} sec", color = AudioPanelMuted, fontSize = 10.sp)
                        Slider(value = fadeIn.coerceIn(0f, clip.sourceDurationMs.toFloat()),
                            onValueChange = { fadeIn = it },
                            valueRange = 0f..clip.sourceDurationMs.coerceAtLeast(1L).toFloat())
                        Text("Fade OUT: ${(fadeOut / 1000f).formatAudioSeconds()} sec", color = AudioPanelMuted, fontSize = 10.sp)
                        Slider(value = fadeOut.coerceIn(0f, clip.sourceDurationMs.toFloat()),
                            onValueChange = { fadeOut = it },
                            valueRange = 0f..clip.sourceDurationMs.coerceAtLeast(1L).toFloat())
                        OutlinedButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    database.updateAudioClip(projectId, clip.id, position.toLong(),
                                        clip.sourceInMs, clip.sourceOutMs, volume, clip.muted,
                                        fadeIn.toLong(), fadeOut.toLong())
                                }
                                refresh()
                                status = "Audio fade-in / fade-out saved."
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Save Fade Settings", fontSize = 10.sp) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            database.updateAudioClip(projectId, clip.id, position.toLong(), clip.sourceInMs, clip.sourceOutMs, volume, !clip.muted)
                                        }
                                        refresh()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(if (clip.muted) "Unmute" else "Mute", fontSize = 10.sp) }
                            tracks.filter { it.id != clip.trackId }.forEach { target ->
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            withContext(Dispatchers.IO) { database.moveAudioClipToTrack(projectId, clip.id, target.id) }
                                            refresh()
                                            status = "Audio clip moved to ${target.name}."
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Move → ${target.index + 1}", fontSize = 9.sp) }
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { database.deleteAudioClip(projectId, clip.id) }
                                        refresh()
                                        status = "Audio clip removed."
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Delete", fontSize = 10.sp, color = Color(0xFFFCA5A5)) }
                        }
                    }
                }
            }
            Text(status, color = AudioPanelMuted, fontSize = 9.sp)
            Text(
                "Track placement, clip gain and mute are saved. Overlapping audio clips now play together and follow the video preview playhead; the same saved clips are included in full timeline MP4 export.",
                color = AudioPanelMuted,
                fontSize = 9.sp
            )
        }
    }
}

private fun Float.formatAudioSeconds(): String = String.format(java.util.Locale.getDefault(), "%.1f", this)

private fun audioTime(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0L) / 1000L
    return String.format(java.util.Locale.getDefault(), "%02d:%02d", seconds / 60L, seconds % 60L)
}
