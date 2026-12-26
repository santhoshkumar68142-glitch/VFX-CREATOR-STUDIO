package com.vfxcreator.studio

import android.net.Uri
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.vfxcreator.studio.export.VideoExportManager
import com.vfxcreator.studio.export.TimelineExportManager
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.delay
import com.vfxcreator.studio.data.ProjectDatabase
import com.vfxcreator.studio.data.ProjectClip
import com.vfxcreator.studio.data.ProjectAudioClip
import com.vfxcreator.studio.data.TrackType
import com.vfxcreator.studio.data.StudioTrack
import com.vfxcreator.studio.data.LayerType
import com.vfxcreator.studio.data.StudioEffect
import com.vfxcreator.studio.engine.VideoFilterPreset
import com.vfxcreator.studio.engine.TimelineVisualEffects
import com.vfxcreator.studio.engine.LiveAudioPreviewMixer
import com.vfxcreator.studio.data.StudioProject
import com.vfxcreator.studio.data.ExportProfile
import com.vfxcreator.studio.data.VideoCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StudioBackground = Color(0xFF090B12)
private val StudioSurface = Color(0xFF151A27)
private val StudioAccent = Color(0xFF8B5CF6)
private val StudioText = Color(0xFFF4F2FF)
private val StudioMuted = Color(0xFFA7A4B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = ProjectDatabase(applicationContext)
        setContent { VfxStudioTheme { VfxCreatorHome(database) } }
    }
}

@Composable
private fun VfxStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = StudioAccent,
            secondary = Color(0xFF22D3EE),
            background = StudioBackground,
            surface = StudioSurface,
            onPrimary = Color.White,
            onBackground = StudioText,
            onSurface = StudioText
        ),
        content = content
    )
}

private data class Workspace(val name: String, val description: String, val status: String)

@Composable
private fun VfxCreatorHome(database: ProjectDatabase) {
    val context = LocalContext.current
    val projects = remember { mutableStateListOf<StudioProject>() }
    val scope = rememberCoroutineScope()
    var selectedWorkspace by remember { mutableStateOf("Home Studio") }
    var message by remember { mutableStateOf("Projects are saved on this device.") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var projectName by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<StudioProject?>(null) }
    var activeProject by remember { mutableStateOf<StudioProject?>(null) }

    val videoPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val project = activeProject
        if (uri != null && project != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Some picker providers grant a temporary read permission only.
            }
            scope.launch {
                try {
                    val duration = withContext(Dispatchers.IO) { readVideoDurationMs(context, uri) }
                    withContext(Dispatchers.IO) { database.updateProjectMedia(project.id, uri.toString(), duration) }
                    val refreshed = withContext(Dispatchers.IO) { database.getProjects() }
                    projects.clear()
                    projects.addAll(refreshed)
                    activeProject = refreshed.firstOrNull { it.id == project.id }
                    message = "Video added to project."
                } catch (error: Exception) {
                    message = "Could not save video: ${error.localizedMessage ?: "unknown error"}"
                }
            }
        }
    }

    val additionalVideoPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val project = activeProject
        if (uri != null && project != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Temporary URI grants remain usable for this session.
            }
            scope.launch {
                try {
                    val duration = withContext(Dispatchers.IO) { readVideoDurationMs(context, uri) }
                    withContext(Dispatchers.IO) { database.appendClip(project.id, uri.toString(), duration) }
                    message = "Additional video clip added to timeline."
                } catch (error: Exception) {
                    message = "Could not add clip: ${error.localizedMessage ?: "unknown error"}"
                }
            }
        }
    }

    val audioPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val project = activeProject
        if (uri != null && project != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Some document providers issue a temporary grant only.
            }
            scope.launch {
                try {
                    val duration = withContext(Dispatchers.IO) { readVideoDurationMs(context, uri) }
                    val displayName = withContext(Dispatchers.IO) {
                        var name = "Audio clip"
                        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (index >= 0) name = cursor.getString(index) ?: name
                            }
                        }
                        name
                    }
                    withContext(Dispatchers.IO) {
                        database.ensureDefaultTracks(project.id)
                        var audioTrack = database.getTracks(project.id).firstOrNull { it.type == TrackType.AUDIO }
                        if (audioTrack == null) {
                            database.createTrack(project.id, "Audio 1", TrackType.AUDIO)
                            audioTrack = database.getTracks(project.id).firstOrNull { it.type == TrackType.AUDIO }
                        }
                        val targetTrack = audioTrack ?: throw IllegalStateException("Could not create an audio track.")
                        database.appendAudioClip(project.id, targetTrack.id, uri.toString(), displayName, duration)
                    }
                    message = "Audio added to the project timeline."
                } catch (error: Exception) {
                    message = "Could not import audio: ${error.localizedMessage ?: "unknown error"}"
                }
            }
        }
    }

    val workspaces = listOf(
        Workspace("Home Studio", "Projects and recent work", "AVAILABLE"),
        Workspace("Video Editing Studio", "Import, preview and multi-clip timeline", "AVAILABLE"),
        Workspace("Advanced VFX Studio", "Masks, chroma key and compositing", "FOUNDATION"),
        Workspace("3D & CGI Studio", "Models, materials, lighting and animation", "FOUNDATION"),
        Workspace("Motion Graphics Studio", "Text, stickers and keyframes", "PREVIEW"),
        Workspace("Color Grading Studio", "Exposure, contrast and color controls", "FOUNDATION"),
        Workspace("Audio Studio", "Multitrack audio, mixer and fades", "AVAILABLE"),
        Workspace("AI Creative Studio", "Assisted editing entry points", "PLANNED"),
        Workspace("Simulation & Effects Lab", "Particles and physics foundations", "FOUNDATION"),
        Workspace("Assets & Templates Library", "Reusable media and templates", "PLANNED"),
        Workspace("Export & Render Center", "MP4 output and render profiles", "FOUNDATION"),
        Workspace("Settings & Project Management", "Project storage and preferences", "AVAILABLE")
    )

    LaunchedEffect(database) {
        val saved = withContext(Dispatchers.IO) { database.getProjects() }
        projects.clear()
        projects.addAll(saved)
    }

    BackHandler(enabled = activeProject != null) { activeProject = null }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = StudioSurface,
            title = { Text("Create project", color = StudioText) },
            text = {
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it.take(48) },
                    label = { Text("Project name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanName = projectName.trim()
                        showCreateDialog = false
                        projectName = ""
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { database.createProject(cleanName) }
                                val refreshed = withContext(Dispatchers.IO) { database.getProjects() }
                                projects.clear()
                                projects.addAll(refreshed)
                                message = "Project saved on this device."
                            } catch (error: Exception) {
                                message = "Could not save project: ${error.localizedMessage ?: "unknown error"}"
                            }
                        }
                    },
                    enabled = projectName.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioAccent)
                ) { Text("Create") }
            },
            dismissButton = { OutlinedButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    pendingDelete?.let { project ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = StudioSurface,
            title = { Text("Delete project?", color = StudioText) },
            text = { Text("\"${project.name}\" will be removed from this device.", color = StudioMuted) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDelete = null
                        scope.launch {
                            withContext(Dispatchers.IO) { database.deleteProject(project.id) }
                            projects.removeAll { it.id == project.id }
                            if (activeProject?.id == project.id) activeProject = null
                            message = "Project deleted."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C))
                ) { Text("Delete") }
            },
            dismissButton = { OutlinedButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }

    val openedProject = activeProject
    if (openedProject != null) {
        EditorScreen(
            project = openedProject,
            database = database,
            onBack = { activeProject = null },
            onImportVideo = {
                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            },
            onAddVideo = {
                additionalVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            },
            onImportAudio = {
                audioPicker.launch(arrayOf("audio/*"))
            },
            onSaveTrim = { startMs, endMs ->
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { database.updateProjectTrim(openedProject.id, startMs, endMs) }
                        val refreshed = withContext(Dispatchers.IO) { database.getProjects() }
                        projects.clear()
                        projects.addAll(refreshed)
                        activeProject = refreshed.firstOrNull { it.id == openedProject.id }
                        message = "Trim points saved."
                    } catch (error: Exception) {
                        message = "Could not save trim points: ${error.localizedMessage ?: "unknown error"}"
                    }
                }
            }
        )
    } else {
        Scaffold(containerColor = StudioBackground) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("VFX CREATOR STUDIO", color = StudioText, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                        Text("CREATE  •  EDIT  •  ANIMATE  •  TRANSFORM", color = StudioMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = StudioSurface), shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Your mobile creative studio", color = StudioText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Text("Create projects, import videos and start building your edits.", color = StudioMuted, fontSize = 14.sp, lineHeight = 21.sp)
                            Button(
                                onClick = { projectName = "Untitled Project ${projects.size + 1}"; showCreateDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("＋  Create New Project", fontWeight = FontWeight.Bold) }
                            Text(message, color = Color(0xFFB9A5FF), fontSize = 12.sp)
                        }
                    }
                }
                item { SectionHeading("PROJECTS", "${projects.size} saved") }
                if (projects.isEmpty()) item { EmptyProjectCard() }
                else items(projects, key = { it.id }) { project ->
                    ProjectCard(
                        project = project,
                        onOpen = { activeProject = project },
                        onDelete = { pendingDelete = project }
                    )
                }
                item { SectionHeading("CREATIVE WORKSPACES", "Choose a workspace") }
                items(workspaces) { workspace ->
                    WorkspaceCard(workspace, selectedWorkspace == workspace.name) {
                        selectedWorkspace = workspace.name
                        message = "${workspace.name}: open a project to start working."
                    }
                }
                item {
                    Surface(color = Color(0xFF101522), shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).background(Color(0xFF34D399), RoundedCornerShape(50)))
                            Text("  NATIVE ANDROID  •  v0.3.0", color = StudioMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun EditorScreen(
    project: StudioProject,
    database: ProjectDatabase,
    onBack: () -> Unit,
    onImportVideo: () -> Unit,
    onAddVideo: () -> Unit,
    onImportAudio: () -> Unit,
    onSaveTrim: (Long, Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeEditorTool by remember(project.id) { mutableStateOf("EDIT") }
    var selectedClipUri by remember(project.id, project.mediaUri) { mutableStateOf(project.mediaUri) }
    var selectedClipStartMs by remember(project.id) { mutableStateOf(0L) }
    var selectedAudioClipId by remember(project.id) { mutableStateOf<Long?>(null) }
    var timelinePlaybackStatus by remember(project.id) { mutableStateOf("Ready to play the full timeline.") }
    val videoUri = selectedClipUri?.let(Uri::parse)
    val player = remember(videoUri) {
        if (videoUri == null) null else ExoPlayer.Builder(context).build().apply {
            playWhenReady = false
            setVideoEffects(emptyList())
        }
    }
    LaunchedEffect(player, videoUri, selectedClipStartMs) {
        if (player != null && videoUri != null) {
            player.setMediaItem(MediaItem.fromUri(videoUri), selectedClipStartMs.coerceAtLeast(0L))
            player.prepare()
            player.playWhenReady = false
        }
    }
    DisposableEffect(player) {
        onDispose { player?.release() }
    }
    var playbackSpeed by remember(player) { mutableStateOf(1f) }
    var isMuted by remember(player) { mutableStateOf(false) }
    var previewVolume by remember(player) { mutableStateOf(1f) }
    var playheadMs by remember(player) { mutableStateOf(0L) }
    var durationMs by remember(player) { mutableStateOf(0L) }
    var isTimelineMode by remember(player) { mutableStateOf(false) }
    val timelineClips = remember(project.id) { mutableStateListOf<ProjectClip>() }
    val projectTracks = remember(project.id) { mutableStateListOf<StudioTrack>() }
    val hiddenTrackIds = projectTracks.filter { it.hidden }.map { it.id }.toSet()
    val visibleTimelineClips = timelineClips.filter { clip ->
        projectTracks.none { it.type == TrackType.VIDEO && it.index == clip.trackIndex && it.hidden }
    }
    val selectedVideoTrackIndex = timelineClips.firstOrNull { it.mediaUri == selectedClipUri }?.trackIndex ?: 0
    val selectedVideoHidden = projectTracks.any { it.type == TrackType.VIDEO && it.index == selectedVideoTrackIndex && it.hidden }
    val audioClips = remember(project.id) { mutableStateListOf<ProjectAudioClip>() }
    val audioTracks = remember(project.id) { mutableStateListOf<StudioTrack>() }
    val audioMixer = remember(context) { LiveAudioPreviewMixer(context) }
    var savedVisualEffects by remember(project.id) { mutableStateOf(emptyList<StudioEffect>()) }

    DisposableEffect(audioMixer) {
        onDispose { audioMixer.release() }
    }

    LaunchedEffect(player, playbackSpeed, previewVolume, isMuted) {
        player?.setPlaybackSpeed(playbackSpeed.coerceIn(0.25f, 4f))
        player?.volume = if (isMuted) 0f else previewVolume.coerceIn(0f, 1f)
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (isTimelineMode && player != null) {
                    val activeClip = visibleTimelineClips.sortedBy { it.timelineStartMs }
                        .getOrNull(player.currentMediaItemIndex)
                    if (activeClip != null) {
                        playbackSpeed = activeClip.speed.coerceIn(0.25f, 4f)
                        previewVolume = activeClip.volume.coerceIn(0f, 1f)
                        player.setPlaybackSpeed(playbackSpeed)
                        player.volume = if (isMuted) 0f else previewVolume
                    }
                }
            }
        }
        player?.addListener(listener)
        onDispose { player?.removeListener(listener) }
    }

    LaunchedEffect(project.id, player) {
        savedVisualEffects = withContext(Dispatchers.IO) { database.getEffects(project.id) }
        val savedFilter = savedVisualEffects.firstOrNull {
            it.enabled && it.type == TimelineVisualEffects.GLOBAL_FILTER_KEY
        }?.let { TimelineVisualEffects.parseFilter(it.parametersJson) }
        val savedGrade = savedVisualEffects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_GRADE_KEY }
            ?.let { TimelineVisualEffects.parseGradeFull(it.parametersJson) }
        val savedChroma = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_chroma_key" }
            ?.let { com.vfxcreator.studio.vfx.ChromaKeyEffect.parseSettings(it.parametersJson) }
        val savedMask = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_mask" }
            ?.let { com.vfxcreator.studio.vfx.MaskEffectSettings.parse(it.parametersJson) }
        val savedParticles = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_particles" }
            ?.let { com.vfxcreator.studio.vfx.ParticleOverlaySettings.parse(it.parametersJson) }
        player?.setVideoEffects(composeProjectPreviewEffects(savedFilter, savedGrade, savedChroma, savedMask, savedParticles))
        timelineClips.clear()
        timelineClips.addAll(withContext(Dispatchers.IO) { database.getClips(project.id).sortedBy { it.timelineStartMs } })
        projectTracks.clear()
        projectTracks.addAll(withContext(Dispatchers.IO) { database.getTracks(project.id) })
    }

    LaunchedEffect(project.id) {
        while (true) {
            val loadedTracks = withContext(Dispatchers.IO) { database.getTracks(project.id) }
            if (loadedTracks != projectTracks.toList()) {
                projectTracks.clear()
                projectTracks.addAll(loadedTracks)
            }
            delay(500)
        }
    }

    LaunchedEffect(project.id, audioMixer) {
        while (true) {
            val loadedAudioClips = withContext(Dispatchers.IO) { database.getAudioClips(project.id) }
            val loadedAudioTracks = withContext(Dispatchers.IO) {
                database.getTracks(project.id).filter { it.type == TrackType.AUDIO }
            }
            if (loadedAudioClips != audioClips.toList() || loadedAudioTracks != audioTracks.toList()) {
                audioClips.clear()
                audioClips.addAll(loadedAudioClips)
                audioTracks.clear()
                audioTracks.addAll(loadedAudioTracks)
                audioMixer.updateTimeline(loadedAudioClips, loadedAudioTracks)
            }
            delay(700)
        }
    }

    LaunchedEffect(player, isTimelineMode, visibleTimelineClips.size) {
        while (player != null) {
            val activePlayer = player ?: break
            if (isTimelineMode && visibleTimelineClips.isNotEmpty()) {
                val ordered = visibleTimelineClips.sortedBy { it.timelineStartMs }
                val itemIndex = activePlayer.currentMediaItemIndex.coerceIn(0, ordered.lastIndex)
                val activeClip = ordered.getOrNull(itemIndex)
                val offset = ordered.take(itemIndex).sumOf { it.timelineDurationMs }
                val total = ordered.sumOf { it.timelineDurationMs }
                val localTimelinePosition = activeClip?.let {
                    (activePlayer.currentPosition.coerceAtLeast(0L) / it.speed.coerceIn(0.25f, 4f)).toLong()
                } ?: 0L
                playheadMs = offset + localTimelinePosition
                durationMs = total
            } else {
                playheadMs = activePlayer.currentPosition.coerceAtLeast(0L)
                durationMs = activePlayer.duration.takeIf { it > 0L } ?: 0L
            }
            audioMixer.syncTo(playheadMs, activePlayer.isPlaying, playbackSpeed)
            delay(200)
        }
    }

    Scaffold(
        containerColor = StudioBackground,
        bottomBar = {
            Surface(color = StudioBackground, tonalElevation = 8.dp) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "EDIT", "AUDIO", "TEXT", "ANIMATION", "FILTERS",
                        "CHROMA", "MASK", "VFX", "TRACKS", "EXPORT"
                    ).forEach { tool ->
                        OutlinedButton(
                            onClick = { activeEditorTool = tool },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (activeEditorTool == tool) Color(0xFF38265F) else Color(0xFF151A27),
                                contentColor = if (activeEditorTool == tool) Color(0xFFD8C7FF) else StudioText
                            )
                        ) {
                            Text(
                                when (tool) {
                                    "ANIMATION" -> "Animate"
                                    "FILTERS" -> "Effects"
                                    "CHROMA" -> "Chroma"
                                    "TRACKS" -> "Layers"
                                    else -> tool.lowercase().replaceFirstChar { it.uppercase() }
                                },
                                fontSize = 11.sp,
                                fontWeight = if (activeEditorTool == tool) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp, vertical = 8.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("‹  PROJECTS", color = Color(0xFFB9A5FF), fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack).padding(8.dp))
                Text("EDITOR", color = StudioMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Text(project.name, color = StudioText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("MEDIA PREVIEW", color = StudioMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (player != null) {
                Box(Modifier.fillMaxWidth().height(190.dp)) {
                    if (selectedVideoHidden) {
                        Box(Modifier.fillMaxSize().background(Color(0xFF05070C), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                            Text("Selected video track is hidden", color = StudioMuted, fontSize = 12.sp)
                        }
                    } else {
                        AndroidView(
                            factory = { viewContext -> PlayerView(viewContext).apply { this.player = player; useController = true } },
                            modifier = Modifier.fillMaxSize()
                        )
                        TextOverlayPreview(database = database, projectId = project.id, playheadMs = playheadMs, hiddenTrackIds = hiddenTrackIds)
                        TransitionPreviewOverlay(effects = savedVisualEffects, clips = visibleTimelineClips, playheadMs = playheadMs, enabled = isTimelineMode)
                    }
                }
            } else {
                Box(
                    Modifier.fillMaxWidth().height(190.dp).background(Color(0xFF05070C), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No video imported", color = StudioText, fontWeight = FontWeight.SemiBold)
                        Text("Choose a video from your phone gallery.", color = StudioMuted, fontSize = 12.sp)
                    }
                }
            }
            if (videoUri != null) {
                ClipTimelinePanel(
                    database = database,
                    projectId = project.id,
                    player = player,
                    playheadMs = playheadMs,
                    durationMs = durationMs,
                    onSelectClip = { clip ->
                        isTimelineMode = false
                        selectedClipUri = clip.mediaUri
                        selectedClipStartMs = clip.sourceInMs
                        playbackSpeed = clip.speed.coerceIn(0.25f, 4f)
                        previewVolume = clip.volume.coerceIn(0f, 1f)
                        player?.setPlaybackSpeed(playbackSpeed)
                        player?.volume = if (isMuted) 0f else previewVolume
                    },
                    selectedAudioClipId = selectedAudioClipId,
                    onSelectAudioClip = { audioClip ->
                        selectedAudioClipId = audioClip.id
                        activeEditorTool = "AUDIO"
                    }
                )
            }
            if (player != null) {
                OutlinedButton(
                    onClick = {
                        timelinePlaybackStatus = "Preparing timeline..."
                        scope.launch {
                            try {
                                val clips = withContext(Dispatchers.IO) { database.getClips(project.id) }
                                val tracks = withContext(Dispatchers.IO) { database.getTracks(project.id) }
                                val hiddenVideoIndices = tracks.filter { it.type == TrackType.VIDEO && it.hidden }.map { it.index }.toSet()
                                val playablePairs = withContext(Dispatchers.IO) {
                                    clips.filter { it.trackIndex !in hiddenVideoIndices }.sortedBy { it.timelineStartMs }.mapNotNull { clip ->
                                        val sourceEnd = if (clip.sourceOutMs > clip.sourceInMs) {
                                            clip.sourceOutMs
                                        } else {
                                            readVideoDurationMs(context, Uri.parse(clip.mediaUri))
                                        }
                                        if (sourceEnd <= clip.sourceInMs) return@mapNotNull null
                                        val clipping = MediaItem.ClippingConfiguration.Builder()
                                            .setStartPositionMs(clip.sourceInMs)
                                            .setEndPositionMs(sourceEnd)
                                            .build()
                                        val item = MediaItem.Builder()
                                            .setUri(Uri.parse(clip.mediaUri))
                                            .setClippingConfiguration(clipping)
                                            .build()
                                        clip.copy(sourceOutMs = sourceEnd) to item
                                    }
                                }
                                if (playablePairs.isEmpty()) {
                                    timelinePlaybackStatus = "No playable clips found. Check imported video access."
                                } else {
                                    timelineClips.clear()
                                    timelineClips.addAll(playablePairs.map { it.first })
                                    isTimelineMode = true
                                    val firstClip = playablePairs.first().first
                                    playbackSpeed = firstClip.speed.coerceIn(0.25f, 4f)
                                    previewVolume = firstClip.volume.coerceIn(0f, 1f)
                                    player.setPlaybackSpeed(playbackSpeed)
                                    player.volume = if (isMuted) 0f else previewVolume
                                    player.setMediaItems(playablePairs.map { it.second }, true)
                                    player.prepare()
                                    player.play()
                                    timelinePlaybackStatus = "Playing ${playablePairs.size} timeline clips in sequence."
                                }
                            } catch (error: Exception) {
                                timelinePlaybackStatus = "Timeline playback failed: ${error.localizedMessage ?: "unknown error"}"
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("▶  PLAY FULL TIMELINE") }
                Text(timelinePlaybackStatus, color = StudioMuted, fontSize = 11.sp)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatTimecode(playheadMs), color = Color(0xFFB9A5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(formatTimecode(durationMs), color = StudioMuted, fontSize = 11.sp)
                    }
                    Slider(
                        value = if (durationMs > 0L) playheadMs.coerceIn(0L, durationMs).toFloat() else 0f,
                        onValueChange = { value ->
                            playheadMs = value.toLong()
                            if (isTimelineMode) {
                                TimelineVisualEffects.resolveSeek(visibleTimelineClips, playheadMs)?.let { (index, itemPositionMs) ->
                                    player.seekTo(index, itemPositionMs)
                                }
                            } else {
                                player.seekTo(playheadMs)
                            }
                        },
                        valueRange = 0f..(durationMs.coerceAtLeast(1L).toFloat()),
                        enabled = durationMs > 0L
                    )
                    OutlinedButton(
                        onClick = {
                            isMuted = !isMuted
                            player.volume = if (isMuted) 0f else previewVolume
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isMuted) Color(0xFF4A2028) else Color.Transparent,
                            contentColor = if (isMuted) Color(0xFFFCA5A5) else StudioText
                        )
                    ) { Text(if (isMuted) "UNMUTE VIDEO" else "MUTE VIDEO") }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("PREVIEW VOLUME", color = StudioMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("${(previewVolume * 100).toInt()}%", color = Color(0xFFB9A5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = previewVolume,
                        onValueChange = { value ->
                            previewVolume = value.coerceIn(0f, 1f)
                            if (!isMuted) player.volume = previewVolume
                        },
                        valueRange = 0f..1f
                    )
                    Text("FRAME STEP", color = StudioMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val target = (player.currentPosition - 33L).coerceAtLeast(0L)
                                player.pause()
                                player.seekTo(target)
                                playheadMs = target
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("‹  Previous Frame") }
                        OutlinedButton(
                            onClick = {
                                val maxPosition = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                                val target = (player.currentPosition + 33L).coerceAtMost(maxPosition)
                                player.pause()
                                player.seekTo(target)
                                playheadMs = target
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Next Frame  ›") }
                    }
                    Text("PLAYBACK SPEED", color = StudioMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5f, 0.75f, 1f, 1.5f, 2f).forEach { speed ->
                            val selected = playbackSpeed == speed
                            OutlinedButton(
                                onClick = {
                                    playbackSpeed = speed
                                    player.setPlaybackSpeed(speed)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) Color(0xFF292044) else Color.Transparent,
                                    contentColor = if (selected) Color(0xFFB9A5FF) else StudioText
                                )
                            ) {
                                Text(speed.toString() + "x", fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }
            Button(
                onClick = onImportVideo,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = StudioAccent),
                shape = RoundedCornerShape(12.dp)
            ) { Text(if (videoUri == null) "＋  Import Video" else "＋  Replace Video") }
            OutlinedButton(onClick = onAddVideo, modifier = Modifier.fillMaxWidth()) {
                Text("＋  ADD ANOTHER VIDEO CLIP")
            }
            if (activeEditorTool == "VFX") {
            AdvancedWorkspaceHub(
                database = database,
                projectId = project.id,
                onParticlesApplied = { settings ->
                    val filter = savedVisualEffects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_FILTER_KEY }
                        ?.let { TimelineVisualEffects.parseFilter(it.parametersJson) }
                    val grade = savedVisualEffects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_GRADE_KEY }
                        ?.let { TimelineVisualEffects.parseGradeFull(it.parametersJson) }
                    val chroma = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_chroma_key" }
                        ?.let { com.vfxcreator.studio.vfx.ChromaKeyEffect.parseSettings(it.parametersJson) }
                    val mask = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_mask" }
                        ?.let { com.vfxcreator.studio.vfx.MaskEffectSettings.parse(it.parametersJson) }
                    player?.setVideoEffects(composeProjectPreviewEffects(filter, grade, chroma, mask, settings))
                    scope.launch { savedVisualEffects = withContext(Dispatchers.IO) { database.getEffects(project.id) } }
                }
            )
            }

            Text("TIMELINE", color = StudioMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (activeEditorTool == "TRACKS") {
            TrackManagerPanel(database = database, projectId = project.id)
            }

            if (activeEditorTool == "AUDIO") {
            AudioTrackPanel(database = database, projectId = project.id, selectedClipId = selectedAudioClipId, onImportAudio = onImportAudio)
            }

            if (activeEditorTool == "TEXT") {
            TextOverlayStudioPanel(database = database, projectId = project.id, playheadMs = playheadMs, defaultDurationMs = durationMs.takeIf { it > 0L } ?: 3000L)
            }

            if (activeEditorTool == "ANIMATION") {
            KeyframeAnimationPanel(database = database, projectId = project.id, playheadMs = playheadMs)
            }

            if (activeEditorTool == "FILTERS") {
            TimelineVisualEffectsPanel(
                database = database,
                projectId = project.id,
                onFilterApplied = { preset, strength ->
                    val grade = savedVisualEffects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_GRADE_KEY }
                        ?.let { TimelineVisualEffects.parseGradeFull(it.parametersJson) }
                    val gradeEffects = grade?.let { TimelineVisualEffects.buildGradeVideoEffects(it.first, it.second, it.third) } ?: emptyList()
                    val chroma = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_chroma_key" }
                        ?.let { com.vfxcreator.studio.vfx.ChromaKeyEffect.parseSettings(it.parametersJson) }
                    val mask = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_mask" }
                        ?.let { com.vfxcreator.studio.vfx.MaskEffectSettings.parse(it.parametersJson) }
                    val particles = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_particles" }
                        ?.let { com.vfxcreator.studio.vfx.ParticleOverlaySettings.parse(it.parametersJson) }
                    player?.setVideoEffects(composeProjectPreviewEffects(preset to strength, grade, chroma, mask, particles))
                },
                onGradeApplied = { exposure, contrast, saturation ->
                    val filter = savedVisualEffects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_FILTER_KEY }
                        ?.let { TimelineVisualEffects.parseFilter(it.parametersJson) }
                    val filterEffects = filter?.let { TimelineVisualEffects.buildVideoEffects(it.first, it.second) } ?: emptyList()
                    val chroma = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_chroma_key" }
                        ?.let { com.vfxcreator.studio.vfx.ChromaKeyEffect.parseSettings(it.parametersJson) }
                    val mask = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_mask" }
                        ?.let { com.vfxcreator.studio.vfx.MaskEffectSettings.parse(it.parametersJson) }
                    val particles = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_particles" }
                        ?.let { com.vfxcreator.studio.vfx.ParticleOverlaySettings.parse(it.parametersJson) }
                    player?.setVideoEffects(composeProjectPreviewEffects(filter, Triple(exposure, contrast, saturation), chroma, mask, particles))
                },
                onEffectsChanged = {
                    scope.launch { savedVisualEffects = withContext(Dispatchers.IO) { database.getEffects(project.id) } }
                }
            )
            }

            if (activeEditorTool == "CHROMA") {
            ChromaKeyPanel(
                database = database,
                projectId = project.id,
                onApply = { chroma ->
                    val filter = savedVisualEffects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_FILTER_KEY }
                        ?.let { TimelineVisualEffects.parseFilter(it.parametersJson) }
                    val grade = savedVisualEffects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_GRADE_KEY }
                        ?.let { TimelineVisualEffects.parseGradeFull(it.parametersJson) }
                    val mask = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_mask" }
                        ?.let { com.vfxcreator.studio.vfx.MaskEffectSettings.parse(it.parametersJson) }
                    val particles = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_particles" }
                        ?.let { com.vfxcreator.studio.vfx.ParticleOverlaySettings.parse(it.parametersJson) }
                    player?.setVideoEffects(composeProjectPreviewEffects(filter, grade, chroma, mask, particles))
                    scope.launch { savedVisualEffects = withContext(Dispatchers.IO) { database.getEffects(project.id) } }
                }
            )
            }

            if (activeEditorTool == "MASK") {
            MaskEffectPanel(
                database = database,
                projectId = project.id,
                onApply = { mask ->
                    val filter = savedVisualEffects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_FILTER_KEY }
                        ?.let { TimelineVisualEffects.parseFilter(it.parametersJson) }
                    val grade = savedVisualEffects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_GRADE_KEY }
                        ?.let { TimelineVisualEffects.parseGradeFull(it.parametersJson) }
                    val chroma = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_chroma_key" }
                        ?.let { com.vfxcreator.studio.vfx.ChromaKeyEffect.parseSettings(it.parametersJson) }
                    val particles = savedVisualEffects.firstOrNull { it.enabled && it.type == "global_particles" }
                        ?.let { com.vfxcreator.studio.vfx.ParticleOverlaySettings.parse(it.parametersJson) }
                    player?.setVideoEffects(composeProjectPreviewEffects(filter, grade, chroma, mask, particles))
                    scope.launch { savedVisualEffects = withContext(Dispatchers.IO) { database.getEffects(project.id) } }
                }
            )
            }

            if (videoUri != null) {

                if (activeEditorTool == "EXPORT") {
                TimelineExportPanel(database = database, projectId = project.id)
                }

                if (activeEditorTool == "EDIT") {
                ClipTrimPanel(
                    videoUri = videoUri,
                    player = player,
                    initialStartMs = project.trimStartMs,
                    initialEndMs = project.trimEndMs,
                    onSave = onSaveTrim
                )
                }

            } else {
                Surface(color = StudioSurface, shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No clips yet", color = StudioText, fontWeight = FontWeight.Bold)
                        Text("Import a video to create your first timeline clip.", color = StudioMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackManagerPanel(database: ProjectDatabase, projectId: Long) {
    val scope = rememberCoroutineScope()
    val tracks = remember(projectId) { mutableStateListOf<StudioTrack>() }
    var status by remember(projectId) { mutableStateOf("Track changes are saved in this project.") }

    fun refreshTracks() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { database.getTracks(projectId) }
            tracks.clear()
            tracks.addAll(loaded)
        }
    }

    LaunchedEffect(projectId) {
        withContext(Dispatchers.IO) { database.ensureDefaultTracks(projectId) }
        refreshTracks()
    }

    Surface(color = Color(0xFF111827), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("TRACK MANAGER", color = StudioText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("${tracks.size} tracks", color = Color(0xFFB9A5FF), fontSize = 10.sp)
            }
            tracks.forEach { track ->
                Row(
                    Modifier.fillMaxWidth().background(Color(0xFF20283A), RoundedCornerShape(8.dp)).padding(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(track.name, color = StudioText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("TRACK ${track.index + 1} • ${track.type.name}", color = StudioMuted, fontSize = 9.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (track.muted) "MUTED" else "SOUND",
                            color = if (track.muted) Color(0xFFFCA5A5) else Color(0xFF86EFAC),
                            fontSize = 9.sp,
                            modifier = Modifier.clickable {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        database.updateTrackState(track.id, !track.muted, track.hidden, track.locked)
                                    }
                                    refreshTracks()
                                }
                            }.padding(6.dp)
                        )
                        Text(
                            if (track.hidden) "HIDDEN" else "VISIBLE",
                            color = if (track.hidden) Color(0xFFFCA5A5) else Color(0xFF86EFAC),
                            fontSize = 9.sp,
                            modifier = Modifier.clickable {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        database.updateTrackState(track.id, track.muted, !track.hidden, track.locked)
                                    }
                                    refreshTracks()
                                    status = if (track.hidden) "Track made visible in preview and export." else "Track hidden from live preview and timeline MP4 export."
                                }
                            }.padding(6.dp)
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(TrackType.VIDEO, TrackType.AUDIO, TrackType.TEXT).forEach { type ->
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    database.createTrack(projectId, "${type.name.lowercase()} ${tracks.count { it.type == type } + 1}", type)
                                }
                                refreshTracks()
                                status = "${type.name} track added."
                            }
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 3.dp, vertical = 7.dp)
                    ) { Text("+ ${type.name}", fontSize = 9.sp) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(TrackType.GRAPHICS, TrackType.EFFECTS, TrackType.THREE_D).forEach { type ->
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    database.createTrack(projectId, "${type.name.lowercase()} ${tracks.count { it.type == type } + 1}", type)
                                }
                                refreshTracks()
                                status = "${type.name} track added."
                            }
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 3.dp, vertical = 7.dp)
                    ) { Text("+ ${type.name}", fontSize = 8.sp) }
                }
            }
            Text(status, color = StudioMuted, fontSize = 9.sp)
            Text("Mute and visibility are saved. Hidden video tracks and hidden text/graphics layers are excluded from timeline MP4 export.", color = StudioMuted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun ClipTimelinePanel(
    database: ProjectDatabase,
    projectId: Long,
    player: ExoPlayer?,
    playheadMs: Long,
    durationMs: Long,
    onSelectClip: (ProjectClip) -> Unit,
    selectedAudioClipId: Long?,
    onSelectAudioClip: (ProjectAudioClip) -> Unit
) {
    val scope = rememberCoroutineScope()
    val clips = remember(projectId) { mutableStateListOf<ProjectClip>() }
    val videoTracks = remember(projectId) { mutableStateListOf<StudioTrack>() }
    val audioTracks = remember(projectId) { mutableStateListOf<StudioTrack>() }
    val audioClips = remember(projectId) { mutableStateListOf<ProjectAudioClip>() }
    var selectedClipId by remember(projectId) { mutableStateOf<Long?>(null) }
    var activeAudioClipId by remember(projectId) { mutableStateOf<Long?>(selectedAudioClipId) }
    var status by remember(projectId) { mutableStateOf("Select a clip, then split, reorder or delete it.") }

    fun refresh() {
        scope.launch {
            val updated = withContext(Dispatchers.IO) { database.getClips(projectId) }
            val loadedTracks = withContext(Dispatchers.IO) { database.getTracks(projectId) }
            val loadedAudio = withContext(Dispatchers.IO) { database.getAudioClips(projectId) }
            clips.clear()
            clips.addAll(updated)
            videoTracks.clear()
            videoTracks.addAll(loadedTracks.filter { it.type == TrackType.VIDEO })
            audioTracks.clear()
            audioTracks.addAll(loadedTracks.filter { it.type == TrackType.AUDIO })
            audioClips.clear()
            audioClips.addAll(loadedAudio)
            if (activeAudioClipId == null || loadedAudio.none { it.id == activeAudioClipId }) {
                activeAudioClipId = selectedAudioClipId?.takeIf { id -> loadedAudio.any { it.id == id } } ?: loadedAudio.firstOrNull()?.id
            }
            if (selectedClipId == null || updated.none { it.id == selectedClipId }) {
                val firstClip = updated.firstOrNull()
                selectedClipId = firstClip?.id
                firstClip?.let(onSelectClip)
            }
        }
    }

    LaunchedEffect(projectId) {
        while (true) {
            val updated = withContext(Dispatchers.IO) { database.getClips(projectId) }
            val loadedTracks = withContext(Dispatchers.IO) { database.getTracks(projectId) }
            val loadedAudio = withContext(Dispatchers.IO) { database.getAudioClips(projectId) }
            clips.clear()
            clips.addAll(updated)
            videoTracks.clear()
            videoTracks.addAll(loadedTracks.filter { it.type == TrackType.VIDEO })
            audioTracks.clear()
            audioTracks.addAll(loadedTracks.filter { it.type == TrackType.AUDIO })
            audioClips.clear()
            audioClips.addAll(loadedAudio)
            if (activeAudioClipId == null || loadedAudio.none { it.id == activeAudioClipId }) {
                activeAudioClipId = selectedAudioClipId?.takeIf { id -> loadedAudio.any { it.id == id } } ?: loadedAudio.firstOrNull()?.id
            }
            if (selectedClipId == null || updated.none { it.id == selectedClipId }) {
                selectedClipId = updated.firstOrNull()?.id
            }
            delay(1200)
        }
    }

    val selectedIndex = clips.indexOfFirst { it.id == selectedClipId }
    val selectedClip = clips.getOrNull(selectedIndex)

    Surface(color = Color(0xFF111827), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("CLIP TIMELINE", color = StudioText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("${clips.size} video • ${audioClips.size} audio • ${formatTimecode(playheadMs)}", color = Color(0xFFB9A5FF), fontSize = 10.sp)
            }
            if (clips.isEmpty() && audioClips.isEmpty()) {
                Text("Import video or audio media to build your timeline.", color = StudioMuted, fontSize = 11.sp)
            } else {
                val timelineScroll = rememberScrollState()
                val maxTimelineMs = maxOf(
                    durationMs,
                    clips.maxOfOrNull { it.timelineStartMs + it.timelineDurationMs } ?: 0L,
                    audioClips.maxOfOrNull { it.timelineEndMs } ?: 0L
                ).coerceAtLeast(5000L)
                val rulerTicks = ((maxTimelineMs / 5000L) + 1L).coerceIn(2L, 25L).toInt()
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("TIME", Modifier.width(64.dp), color = StudioMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.weight(1f).horizontalScroll(timelineScroll)) {
                        repeat(rulerTicks) { tick ->
                            Box(Modifier.width(110.dp).height(22.dp), contentAlignment = Alignment.CenterStart) {
                                Text(formatTimecode(tick * 5000L), color = StudioMuted, fontSize = 9.sp)
                            }
                        }
                    }
                }
                if (clips.isEmpty()) {
                    Text("No video clips yet. Audio tracks remain available below.", color = StudioMuted, fontSize = 10.sp)
                } else {
                    val trackIndices = (videoTracks.map { it.index } + clips.map { it.trackIndex }).distinct().sorted()
                    trackIndices.forEach { trackIndex ->
                    val track = videoTracks.firstOrNull { it.index == trackIndex }
                    val laneClips = clips.filter { it.trackIndex == trackIndex }.sortedBy { it.timelineStartMs }
                    Row(
                        Modifier.fillMaxWidth().height(58.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.width(64.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("VIDEO", color = StudioMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            Text(track?.name ?: "Track ${trackIndex + 1}", color = StudioText, fontSize = 9.sp, maxLines = 1)
                        }
                        Row(
                            Modifier.weight(1f).height(52.dp)
                                .background(Color(0xFF0B1220), RoundedCornerShape(8.dp))
                                .horizontalScroll(timelineScroll),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            laneClips.forEachIndexed { laneIndex, clip ->
                                val gapMs = if (laneIndex == 0) clip.timelineStartMs else
                                    (clip.timelineStartMs - (laneClips[laneIndex - 1].timelineStartMs + laneClips[laneIndex - 1].timelineDurationMs)).coerceAtLeast(0L)
                                if (gapMs > 0L) {
                                    Spacer(Modifier.width((gapMs / 1000f * 22f).coerceIn(0f, 1200f).dp))
                                }
                                val isSelected = clip.id == selectedClipId
                                Column(
                                    Modifier.width((clip.timelineDurationMs.coerceAtLeast(1800L) / 1000f * 22f).coerceIn(72f, 280f).dp)
                                        .height(42.dp)
                                        .background(if (isSelected) Color(0xFF6546A5) else Color(0xFF24516A), RoundedCornerShape(7.dp))
                                        .clickable {
                                            selectedClipId = clip.id
                                            onSelectClip(clip)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        (if (isSelected) "● " else "") + "CLIP ${clips.indexOf(clip) + 1}",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(formatTimecode(clip.timelineDurationMs), color = Color(0xFFE0D7FF), fontSize = 8.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                    Text(
                        "Tap a video or audio block to select it. Audio selection opens its controls in the AUDIO tool. Block length represents timeline duration; empty space represents a gap.",
                        color = StudioMuted,
                        fontSize = 9.sp,
                        lineHeight = 13.sp
                    )
                }
                if (audioTracks.isNotEmpty()) {
                    Divider(color = Color(0xFF30394D))
                    Text("AUDIO LANES", color = StudioText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    audioTracks.sortedBy { it.index }.forEach { track ->
                        val laneAudio = audioClips.filter { it.trackId == track.id }.sortedBy { it.timelineStartMs }
                        Row(
                            Modifier.fillMaxWidth().height(58.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.width(64.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("AUDIO", color = StudioMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                Text(track.name, color = StudioText, fontSize = 9.sp, maxLines = 1)
                            }
                            Row(
                                Modifier.weight(1f).height(52.dp)
                                    .background(Color(0xFF0B1220), RoundedCornerShape(8.dp))
                                    .horizontalScroll(timelineScroll),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                laneAudio.forEachIndexed { audioIndex, audio ->
                                    val previousEnd = if (audioIndex == 0) 0L else
                                        laneAudio[audioIndex - 1].timelineStartMs + laneAudio[audioIndex - 1].sourceDurationMs
                                    val gapMs = (audio.timelineStartMs - previousEnd).coerceAtLeast(0L)
                                    if (gapMs > 0L) {
                                        Spacer(Modifier.width((gapMs / 1000f * 22f).coerceIn(0f, 1200f).dp))
                                    }
                                    Column(
                                        Modifier.width((audio.sourceDurationMs.coerceAtLeast(1800L) / 1000f * 22f).coerceIn(72f, 280f).dp)
                                            .height(42.dp)
                                            .background(
                                                when {
                                                    audio.id == activeAudioClipId -> Color(0xFF8B5CF6)
                                                    audio.muted || track.muted -> Color(0xFF46505D)
                                                    else -> Color(0xFF176B59)
                                                },
                                                RoundedCornerShape(7.dp)
                                            )
                                            .clickable {
                                                activeAudioClipId = audio.id
                                                onSelectAudioClip(audio)
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text((if (audio.id == activeAudioClipId) "● " else "") + audio.displayName, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        Text(
                                            if (audio.muted || track.muted) "MUTED" else "${(audio.volume * 100).toInt()}% VOL",
                                            color = Color(0xFFC8F7E9),
                                            fontSize = 8.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val clip = selectedClip
                        if (clip == null || player == null || durationMs <= 0L) {
                            status = "Select a clip and wait for video duration to load."
                        } else {
                            scope.launch {
                                val split = withContext(Dispatchers.IO) {
                                    database.splitClip(projectId, clip.id, playheadMs, durationMs)
                                }
                                refresh()
                                status = if (split) "Selected clip split at ${formatTimecode(playheadMs)}." else "Move playhead inside the selected clip."
                            }
                        }
                    },
                    enabled = selectedClip != null && player != null && durationMs > 0L,
                    modifier = Modifier.weight(1f)
                ) { Text("SPLIT") }
                OutlinedButton(
                    onClick = {
                        val clip = selectedClip ?: return@OutlinedButton
                        scope.launch {
                            val deleted = withContext(Dispatchers.IO) { database.deleteClip(projectId, clip.id) }
                            refresh()
                            status = if (deleted) "Clip deleted from timeline." else "Could not delete clip."
                        }
                    },
                    enabled = selectedClip != null,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5))
                ) { Text("DELETE") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val clip = selectedClip ?: return@OutlinedButton
                        scope.launch {
                            val moved = withContext(Dispatchers.IO) {
                                database.reorderClip(projectId, clip.id, -1, durationMs)
                            }
                            refresh()
                            status = if (moved) "Clip moved earlier in timeline." else "This clip is already first."
                        }
                    },
                    enabled = selectedClip != null && selectedIndex > 0,
                    modifier = Modifier.weight(1f)
                ) { Text("↑ MOVE EARLIER") }
                OutlinedButton(
                    onClick = {
                        val clip = selectedClip ?: return@OutlinedButton
                        scope.launch {
                            val moved = withContext(Dispatchers.IO) {
                                database.reorderClip(projectId, clip.id, 1, durationMs)
                            }
                            refresh()
                            status = if (moved) "Clip moved later in timeline." else "This clip is already last."
                        }
                    },
                    enabled = selectedClip != null && selectedIndex >= 0 && selectedIndex < clips.lastIndex,
                    modifier = Modifier.weight(1f)
                ) { Text("↓ MOVE LATER") }
            }
            if (selectedClip != null) {
                val currentVideoTrack = videoTracks.firstOrNull { it.index == selectedClip.trackIndex }
                val availableVideoTracks = videoTracks.sortedBy { it.index }
                val currentTrackPosition = availableVideoTracks.indexOfFirst { it.index == selectedClip.trackIndex }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("VIDEO TRACK: ${currentVideoTrack?.name ?: "Track ${selectedClip.trackIndex + 1}"}", color = StudioMuted, fontSize = 10.sp)
                    OutlinedButton(
                        onClick = {
                            val nextTrack = availableVideoTracks.getOrNull((currentTrackPosition + 1) % availableVideoTracks.size)
                            if (nextTrack != null) {
                                scope.launch {
                                    val moved = withContext(Dispatchers.IO) {
                                        database.moveClipToTrack(projectId, selectedClip.id, nextTrack.index)
                                    }
                                    refresh()
                                    status = if (moved) "Clip moved to ${nextTrack.name}." else "Could not move clip to that track."
                                }
                            }
                        },
                        enabled = availableVideoTracks.size > 1 && currentTrackPosition >= 0
                    ) { Text("MOVE TO NEXT TRACK", fontSize = 9.sp) }
                }
                var clipSpeed by remember(selectedClip.id, selectedClip.speed) { mutableStateOf(selectedClip.speed) }
                var clipVolume by remember(selectedClip.id, selectedClip.volume) { mutableStateOf(selectedClip.volume) }
                Surface(color = Color(0xFF20283A), shape = RoundedCornerShape(10.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("SELECTED CLIP SETTINGS", color = StudioText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Clip speed", color = StudioMuted, fontSize = 10.sp)
                            Text(String.format(Locale.getDefault(), "%.2fx", clipSpeed), color = Color(0xFFB9A5FF), fontSize = 10.sp)
                        }
                        Slider(value = clipSpeed, onValueChange = { clipSpeed = it }, valueRange = 0.25f..4f)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Clip volume", color = StudioMuted, fontSize = 10.sp)
                            Text("${(clipVolume * 100).toInt()}%", color = Color(0xFFB9A5FF), fontSize = 10.sp)
                        }
                        Slider(value = clipVolume, onValueChange = { clipVolume = it }, valueRange = 0f..1f)
                        Button(
                            onClick = {
                                val clip = selectedClip
                                scope.launch {
                                    val saved = withContext(Dispatchers.IO) {
                                        database.updateClipSettings(projectId, clip.id, clipSpeed, clipVolume)
                                    }
                                    refresh()
                                    if (saved) onSelectClip(clip.copy(speed = clipSpeed, volume = clipVolume))
                                    status = if (saved) "Clip speed and volume settings saved and applied to preview." else "Could not save clip settings."
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = StudioAccent)
                        ) { Text("SAVE CLIP SETTINGS") }
                    }
                }
            }
            Text("Saved speed and volume apply to selected-clip preview, full-timeline playback and MP4 export.", color = StudioMuted, fontSize = 10.sp)
            Text(status, color = StudioMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun ProjectCard(project: StudioProject, onOpen: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(project.name, color = StudioText, fontWeight = FontWeight.Bold)
                Text(if (project.mediaUri == null) "No media • Updated ${formatDate(project.updatedAt)}" else "Video imported • Updated ${formatDate(project.updatedAt)}", color = StudioMuted, fontSize = 12.sp)
                Text("TAP TO OPEN", color = Color(0xFFB9A5FF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Text("DELETE", color = Color(0xFFFCA5A5), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onDelete).padding(8.dp))
        }
    }
}

private fun formatDate(timestamp: Long): String =
    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(timestamp))

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Text(title, color = StudioText, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, color = StudioMuted, fontSize = 11.sp)
    }
}

@Composable
private fun EmptyProjectCard() {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF101522)), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("No projects yet", color = StudioText, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text("Create your first project to get started.", color = StudioMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun WorkspaceCard(workspace: Workspace, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF292044) else StudioSurface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(workspace.name, color = StudioText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(workspace.description, color = StudioMuted, fontSize = 12.sp)
            }
            Text(workspace.status, color = Color(0xFFB9A5FF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TimelineExportPanel(database: ProjectDatabase, projectId: Long) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExporting by remember(projectId) { mutableStateOf(false) }
    var progress by remember(projectId) { mutableStateOf(0) }
    var status by remember(projectId) { mutableStateOf("Combine all timeline clips into one MP4 file.") }
    var exportWidth by remember(projectId) { mutableStateOf(1920) }
    var exportHeight by remember(projectId) { mutableStateOf(1080) }
    var exportFps by remember(projectId) { mutableStateOf(30) }
    var exportBitrate by remember(projectId) { mutableStateOf(12_000_000f) }
    var exportAudioBitrate by remember(projectId) { mutableStateOf(192_000f) }
    var exportCodec by remember(projectId) { mutableStateOf(VideoCodec.H264) }
    var includeExportAudio by remember(projectId) { mutableStateOf(true) }
    val exporter = remember(context, projectId) {
        TimelineExportManager(
            context = context,
            onProgress = { progress = it },
            onCompleted = {
                isExporting = false
                status = "Full timeline MP4 saved to Movies/VFX Creator Studio."
            },
            onError = {
                isExporting = false
                status = "Timeline export failed: $it"
            }
        )
    }
    DisposableEffect(exporter) { onDispose { exporter.close() } }
    LaunchedEffect(isExporting) {
        while (isExporting) {
            exporter.updateProgress()
            delay(500)
        }
    }

    Surface(color = StudioSurface, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("FULL TIMELINE EXPORT", color = StudioText, fontWeight = FontWeight.Bold)
            Text("Combines the clips in timeline order and respects each clip's saved IN/OUT range.", color = StudioMuted, fontSize = 11.sp, lineHeight = 16.sp)
            Text("OUTPUT PROFILE", color = StudioText, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(854 to 480, 1280 to 720, 1920 to 1080, 3840 to 2160).forEach { size ->
                    OutlinedButton(
                        onClick = { exportWidth = size.first; exportHeight = size.second },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 7.dp)
                    ) { Text("${size.second}p", fontSize = 9.sp) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(24, 30, 60).forEach { fps ->
                    OutlinedButton(
                        onClick = { exportFps = fps },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 7.dp)
                    ) { Text("$fps FPS", fontSize = 9.sp) }
                }
                OutlinedButton(
                    onClick = { exportCodec = if (exportCodec == VideoCodec.H264) VideoCodec.HEVC else VideoCodec.H264 },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 7.dp)
                ) { Text(exportCodec.name, fontSize = 9.sp) }
            }
            Text("Video bitrate: ${String.format(Locale.US, "%.1f", exportBitrate / 1_000_000f)} Mbps", color = StudioMuted, fontSize = 10.sp)
            Slider(value = exportBitrate, onValueChange = { exportBitrate = it }, valueRange = 2_000_000f..35_000_000f)
            OutlinedButton(
                onClick = { includeExportAudio = !includeExportAudio },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (includeExportAudio) "AUDIO INCLUDED" else "AUDIO EXCLUDED") }
            Text("Audio bitrate: ${(exportAudioBitrate / 1000f).toInt()} kbps", color = StudioMuted, fontSize = 10.sp)
            Slider(value = exportAudioBitrate, onValueChange = { exportAudioBitrate = it }, valueRange = 64_000f..512_000f)
            Button(
                onClick = {
                    isExporting = true
                    progress = 0
                    status = "Preparing timeline clips..."
                    scope.launch {
                        try {
                            val clips = withContext(Dispatchers.IO) { database.getClips(projectId) }
                            val effects = withContext(Dispatchers.IO) { database.getEffects(projectId) }
                            val audioClips = withContext(Dispatchers.IO) { database.getAudioClips(projectId) }
                            val allTracks = withContext(Dispatchers.IO) { database.getTracks(projectId) }
                            val audioTracks = allTracks.filter { it.type == TrackType.AUDIO }
                            val textLayers = withContext(Dispatchers.IO) {
                                database.getLayers(projectId).filter { it.type == LayerType.TEXT || it.type == LayerType.STICKER }
                            }
                            val keyframes = withContext(Dispatchers.IO) {
                                textLayers.flatMap { layer ->
                                    listOf("OPACITY", "SCALE", "ROTATION", "POSITION_X", "POSITION_Y")
                                        .flatMap { property -> database.getKeyframes(layer.id, property) }
                                }
                            }
                            if (clips.isEmpty()) {
                                isExporting = false
                                status = "Add at least one video clip before exporting."
                            } else {
                                exporter.start(
                                    clips, effects, audioClips, audioTracks, textLayers, keyframes,
                                    ExportProfile(
                                        width = exportWidth,
                                        height = exportHeight,
                                        frameRate = exportFps,
                                        videoBitrate = exportBitrate.toInt(),
                                        videoCodec = exportCodec,
                                        audioBitrate = exportAudioBitrate.toInt(),
                                        includeAudio = includeExportAudio
                                    ),
                                    tracks = allTracks
                                )
                                val activeAudioCount = audioClips.count { clip ->
                                    !clip.muted && clip.volume > 0f &&
                                        audioTracks.any { it.id == clip.trackId && !it.muted }
                                }
                                status = "Exporting ${clips.size} video clip(s), ${textLayers.size} text/sticker layer(s), and ${activeAudioCount} audio clip(s)..."
                            }
                        } catch (error: Exception) {
                            isExporting = false
                            status = "Could not load timeline: ${error.localizedMessage ?: "unknown error"}"
                        }
                    }
                },
                enabled = !isExporting,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E9F6E))
            ) { Text(if (isExporting) "EXPORTING... $progress%" else "EXPORT FULL TIMELINE MP4") }
            if (isExporting) {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        exporter.cancel()
                        isExporting = false
                        status = "Timeline export cancelled."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("CANCEL TIMELINE EXPORT") }
            }
            Text(status, color = StudioMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun ClipTrimPanel(
    videoUri: Uri,
    player: ExoPlayer?,
    initialStartMs: Long,
    initialEndMs: Long,
    onSave: (Long, Long) -> Unit
) {
    var startMs by remember(initialStartMs) { mutableStateOf(initialStartMs) }
    var endMs by remember(initialEndMs) { mutableStateOf(initialEndMs) }
    var status by remember { mutableStateOf("Move the playhead in the preview, then set the in/out points.") }
    var exportProgress by remember { mutableStateOf(0) }
    var isExporting by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val exporter = remember(context) {
        VideoExportManager(
            context = context,
            onProgress = { exportProgress = it },
            onCompleted = {
                isExporting = false
                status = "Export complete. MP4 saved to Movies/VFX Creator Studio."
            },
            onError = {
                isExporting = false
                status = "Export failed: $it"
            }
        )
    }
    DisposableEffect(exporter) { onDispose { exporter.close() } }
    LaunchedEffect(isExporting) {
        while (isExporting) {
            exporter.updateProgress()
            delay(500)
        }
    }
    Surface(color = StudioSurface, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("VIDEO CLIP  •  TRIM", color = StudioText, fontWeight = FontWeight.Bold)
            Text("IN  ${formatTimecode(startMs)}     OUT  ${if (endMs > 0L) formatTimecode(endMs) else "Not set"}", color = Color(0xFFB9A5FF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    startMs = (player?.currentPosition ?: 0L).coerceAtLeast(0L)
                    if (endMs > 0L && endMs <= startMs) endMs = 0L
                    status = "In point set to ${formatTimecode(startMs)}. Save to keep it."
                }, enabled = player != null, modifier = Modifier.weight(1f)) { Text("Set IN") }
                OutlinedButton(onClick = {
                    val position = player?.currentPosition ?: 0L
                    if (position > startMs) { endMs = position; status = "Out point set to ${formatTimecode(endMs)}. Save to keep it." }
                    else status = "OUT must be later than IN."
                }, enabled = player != null, modifier = Modifier.weight(1f)) { Text("Set OUT") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onSave(startMs, endMs); status = "Trim points saved to this project." }, enabled = player != null && (endMs == 0L || endMs > startMs), modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = StudioAccent)) { Text("Save Trim") }
                OutlinedButton(onClick = { startMs = 0L; endMs = 0L; onSave(0L, 0L); status = "Trim points reset." }, enabled = player != null, modifier = Modifier.weight(1f)) { Text("Reset") }
            }
            Button(
                onClick = {
                    isExporting = true
                    exportProgress = 0
                    status = "Preparing MP4 export..."
                    exporter.start(videoUri, startMs, endMs)
                },
                enabled = !isExporting && player != null && (endMs == 0L || endMs > startMs),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E9F6E))
            ) { Text(if (isExporting) "Exporting... $exportProgress%" else "Export Trimmed MP4") }
            if (isExporting) {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { exportProgress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(onClick = {
                    exporter.cancel()
                    isExporting = false
                    status = "Export cancelled."
                }, modifier = Modifier.fillMaxWidth()) { Text("Cancel Export") }
            }
            Text(status, color = StudioMuted, fontSize = 11.sp)
            Text("Exports the selected range as an MP4 into your Movies/VFX Creator Studio gallery folder.", color = StudioMuted, fontSize = 10.sp, lineHeight = 15.sp)
        }
    }
}

private fun readVideoDurationMs(context: android.content.Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } finally {
        retriever.release()
    }
}

private fun formatTimecode(milliseconds: Long): String {
    val safeMs = milliseconds.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val millis = (safeMs % 1000L) / 10L
    return String.format(Locale.getDefault(), "%02d:%02d.%02d", minutes, seconds, millis)
}

@androidx.media3.common.util.UnstableApi
private fun composeProjectPreviewEffects(
    filter: Pair<VideoFilterPreset, Float>?,
    grade: Triple<Float, Float, Float>?,
    chroma: com.vfxcreator.studio.vfx.ChromaKeyEffect?,
    mask: com.vfxcreator.studio.vfx.MaskEffectSettings?,
    particles: com.vfxcreator.studio.vfx.ParticleOverlaySettings?
): List<androidx.media3.common.Effect> {
    val effects = mutableListOf<androidx.media3.common.Effect>()
    filter?.let { effects += TimelineVisualEffects.buildVideoEffects(it.first, it.second) }
    grade?.let { effects += TimelineVisualEffects.buildGradeVideoEffects(it.first, it.second, it.third) }
    chroma?.let { effects += it }
    mask?.let { effects += com.vfxcreator.studio.vfx.MaskEffect(it) }
    particles?.let {
        effects += androidx.media3.effect.OverlayEffect(
            listOf(com.vfxcreator.studio.vfx.ParticleOverlay(it, 0L))
        )
    }
    return effects
}
