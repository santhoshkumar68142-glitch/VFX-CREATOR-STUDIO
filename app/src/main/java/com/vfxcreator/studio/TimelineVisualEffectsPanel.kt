package com.vfxcreator.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.vfxcreator.studio.data.ProjectClip
import com.vfxcreator.studio.data.ProjectDatabase
import com.vfxcreator.studio.data.StudioEffect
import com.vfxcreator.studio.engine.TimelineTransition
import com.vfxcreator.studio.engine.TimelineTransitionType
import com.vfxcreator.studio.engine.TimelineVisualEffects
import com.vfxcreator.studio.engine.VideoFilterPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val VisualPanel = Color(0xFF111827)
private val VisualText = Color(0xFFF4F2FF)
private val VisualMuted = Color(0xFFA7A4B8)
private val VisualAccent = Color(0xFF8B5CF6)

@Composable
fun TimelineVisualEffectsPanel(
    database: ProjectDatabase,
    projectId: Long,
    onFilterApplied: (VideoFilterPreset, Float) -> Unit,
    onGradeApplied: (Float, Float, Float) -> Unit,
    onEffectsChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val clips = remember(projectId) { mutableStateListOf<ProjectClip>() }
    val effects = remember(projectId) { mutableStateListOf<StudioEffect>() }
    var preset by remember(projectId) { mutableStateOf(VideoFilterPreset.NONE) }
    var strength by remember(projectId) { mutableStateOf(1f) }
    var gradeExposure by remember(projectId) { mutableStateOf(0f) }
    var gradeContrast by remember(projectId) { mutableStateOf(1f) }
    var gradeSaturation by remember(projectId) { mutableStateOf(1f) }
    var transitionType by remember(projectId) { mutableStateOf(TimelineTransitionType.FADE_BLACK) }
    var transitionDuration by remember(projectId) { mutableStateOf(600f) }
    var selectedPairIndex by remember(projectId) { mutableStateOf(0) }
    var status by remember(projectId) { mutableStateOf("Filters apply to preview and full-timeline MP4 export.") }

    fun refresh() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { database.getEffects(projectId) }
            effects.clear()
            effects.addAll(loaded)
            val savedFilter = loaded.firstOrNull { it.type == TimelineVisualEffects.GLOBAL_FILTER_KEY && it.enabled }
            val parsed = savedFilter?.let { TimelineVisualEffects.parseFilter(it.parametersJson) }
            preset = parsed?.first ?: VideoFilterPreset.NONE
            strength = parsed?.second ?: 1f
            val savedGrade = loaded.firstOrNull { it.type == TimelineVisualEffects.GLOBAL_GRADE_KEY && it.enabled }
                ?.let { TimelineVisualEffects.parseGradeFull(it.parametersJson) }
            gradeExposure = savedGrade?.first ?: 0f
            gradeContrast = savedGrade?.second ?: 1f
            gradeSaturation = savedGrade?.third ?: 1f
            clips.clear()
            clips.addAll(withContext(Dispatchers.IO) { database.getClips(projectId).sortedBy { it.timelineStartMs } })
        }
    }

    LaunchedEffect(projectId) { refresh() }
    val pairs = clips.zipWithNext()
    val selectedPair = pairs.getOrNull(selectedPairIndex)

    Surface(color = VisualPanel, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("VIDEO FILTERS", color = VisualText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text("Media3 GPU preview and export presets", color = VisualMuted, fontSize = 10.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(VideoFilterPreset.NONE, VideoFilterPreset.GRAYSCALE, VideoFilterPreset.INVERT).forEach { item ->
                    OutlinedButton(
                        onClick = { preset = item },
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 7.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (preset == item) Color(0xFF33265A) else Color.Transparent
                        )
                    ) { Text(item.name.replace("_", " "), fontSize = 8.sp) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(VideoFilterPreset.CINEMATIC, VideoFilterPreset.BRIGHT, VideoFilterPreset.DARK).forEach { item ->
                    OutlinedButton(
                        onClick = { preset = item },
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 3.dp, vertical = 7.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (preset == item) Color(0xFF33265A) else Color.Transparent
                        )
                    ) { Text(item.name, fontSize = 8.sp) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("FILTER STRENGTH", color = VisualMuted, fontSize = 10.sp)
                Text("${(strength * 100).toInt()}%", color = VisualText, fontSize = 10.sp)
            }
            Slider(value = strength, onValueChange = { strength = it }, valueRange = 0f..1f)
            Button(
                onClick = {
                    scope.launch {
                        try {
                            if (preset == VideoFilterPreset.NONE) {
                                val old = withContext(Dispatchers.IO) {
                                    database.getEffects(projectId).firstOrNull { it.type == TimelineVisualEffects.GLOBAL_FILTER_KEY }
                                }
                                if (old != null) withContext(Dispatchers.IO) { database.deleteProjectEffect(projectId, old.id) }
                            } else {
                                withContext(Dispatchers.IO) {
                                    database.upsertProjectEffect(
                                        projectId,
                                        TimelineVisualEffects.GLOBAL_FILTER_KEY,
                                        TimelineVisualEffects.encodeFilter(preset, strength)
                                    )
                                }
                            }
                            onFilterApplied(preset, strength)
                            refresh()
                            onEffectsChanged()
                            status = "Filter saved and applied to preview. Full timeline export uses the same filter."
                        } catch (error: Exception) {
                            status = "Could not save filter: ${error.localizedMessage ?: "unknown error"}"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = VisualAccent)
            ) { Text("APPLY FILTER") }

            Text("COLOR GRADING • GPU PREVIEW / EXPORT", color = VisualText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Exposure", color = VisualMuted, fontSize = 10.sp)
                Text(String.format(java.util.Locale.US, "%.2f EV", gradeExposure), color = VisualText, fontSize = 10.sp)
            }
            Slider(value = gradeExposure, onValueChange = { gradeExposure = it }, valueRange = -4f..4f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Contrast", color = VisualMuted, fontSize = 10.sp)
                Text("${(gradeContrast * 100).toInt()}%", color = VisualText, fontSize = 10.sp)
            }
            Slider(value = gradeContrast, onValueChange = { gradeContrast = it }, valueRange = 0f..3f)
            Text("Saturation ${(gradeSaturation * 100).toInt()}%", color = VisualMuted, fontSize = 10.sp)
            Slider(value = gradeSaturation, onValueChange = { gradeSaturation = it }, valueRange = 0f..2f)
            Button(
                onClick = {
                    scope.launch {
                        try {
                            if (gradeExposure == 0f && gradeContrast == 1f && gradeSaturation == 1f) {
                                val old = withContext(Dispatchers.IO) {
                                    database.getEffects(projectId).firstOrNull { it.type == TimelineVisualEffects.GLOBAL_GRADE_KEY }
                                }
                                if (old != null) withContext(Dispatchers.IO) { database.deleteProjectEffect(projectId, old.id) }
                            } else {
                                withContext(Dispatchers.IO) {
                                    database.upsertProjectEffect(
                                        projectId,
                                        TimelineVisualEffects.GLOBAL_GRADE_KEY,
                                        TimelineVisualEffects.encodeGrade(gradeExposure, gradeContrast, gradeSaturation)
                                    )
                                }
                            }
                            onGradeApplied(gradeExposure, gradeContrast, gradeSaturation)
                            refresh()
                            onEffectsChanged()
                            status = "Exposure, contrast and saturation saved for preview and full MP4 export."
                        } catch (error: Exception) {
                            status = "Could not save color grade: ${error.localizedMessage ?: "unknown error"}"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = VisualAccent)
            ) { Text("APPLY COLOR GRADE") }

            Text("CLIP TRANSITIONS", color = VisualText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            if (pairs.isEmpty()) {
                Text("Add at least two clips to create a transition between them.", color = VisualMuted, fontSize = 10.sp)
            } else {
                pairs.forEachIndexed { index, pair ->
                    val existing = effects.firstOrNull { it.type == TimelineVisualEffects.transitionKey(pair.first.id, pair.second.id) }
                    OutlinedButton(
                        onClick = { selectedPairIndex = index },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selectedPairIndex == index) Color(0xFF33265A) else Color.Transparent
                        )
                    ) {
                        val label = existing?.let { TimelineVisualEffects.parseTransition(it)?.type?.name } ?: "CUT"
                        Text("CLIP ${index + 1} → ${index + 2}   •   $label", fontSize = 10.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TimelineTransitionType.CUT, TimelineTransitionType.FADE_BLACK).forEach { item ->
                        OutlinedButton(
                            onClick = { transitionType = item },
                            modifier = Modifier.weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 7.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (transitionType == item) Color(0xFF33265A) else Color.Transparent
                            )
                        ) { Text(item.name.replace("_", " "), fontSize = 8.sp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TimelineTransitionType.CROSS_DISSOLVE, TimelineTransitionType.WIPE_LEFT).forEach { item ->
                        OutlinedButton(
                            onClick = { transitionType = item },
                            modifier = Modifier.weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 7.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (transitionType == item) Color(0xFF33265A) else Color.Transparent
                            )
                        ) { Text(item.name.replace("_", " "), fontSize = 8.sp) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("DURATION", color = VisualMuted, fontSize = 10.sp)
                    Text("${transitionDuration.toInt()} ms", color = VisualText, fontSize = 10.sp)
                }
                Slider(value = transitionDuration, onValueChange = { transitionDuration = it }, valueRange = 200f..2000f)
                Button(
                    onClick = {
                        val pair = selectedPair
                        if (pair == null) {
                            status = "Select a clip pair first."
                        } else {
                            scope.launch {
                                val transition = TimelineTransition(pair.first.id, pair.second.id, transitionType, transitionDuration.toLong())
                                withContext(Dispatchers.IO) {
                                    database.upsertProjectEffect(
                                        projectId,
                                        TimelineVisualEffects.transitionKey(pair.first.id, pair.second.id),
                                        TimelineVisualEffects.encodeTransition(transition),
                                        order = selectedPairIndex + 1
                                    )
                                }
                                refresh()
                                onEffectsChanged()
                                status = "Transition saved to the selected timeline cut."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = VisualAccent)
                ) { Text("SAVE TRANSITION") }
            }
            Text(status, color = VisualMuted, fontSize = 10.sp)
            Text("Fade-to-black renders in preview and export. Cross-dissolve and wipe render in MP4 export when the selected clips overlap on the timeline; otherwise they remain saved transition settings.", color = VisualMuted, fontSize = 9.sp)
        }
    }
}

@Composable
fun TransitionPreviewOverlay(
    effects: List<StudioEffect>,
    clips: List<ProjectClip>,
    playheadMs: Long,
    enabled: Boolean
) {
    val maxAlpha = effects.asSequence()
        .filter { it.enabled }
        .mapNotNull { TimelineVisualEffects.parseTransition(it) }
        .filter { it.type == TimelineTransitionType.FADE_BLACK }
        .mapNotNull { transition ->
            val from = clips.firstOrNull { it.id == transition.fromClipId } ?: return@mapNotNull null
            val boundary = from.timelineStartMs + (from.sourceOutMs - from.sourceInMs).coerceAtLeast(0L)
            TimelineVisualEffects.blackOverlayAlpha(playheadMs, boundary, transition.durationMs)
        }
        .maxOrNull() ?: 0f
    if (enabled && maxAlpha > 0f) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = maxAlpha)))
    }
}
