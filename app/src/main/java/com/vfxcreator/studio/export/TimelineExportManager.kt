package com.vfxcreator.studio.export

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import com.vfxcreator.studio.data.StudioEffect
import com.vfxcreator.studio.engine.TimelineVisualEffects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.transformer.AudioEncoderSettings
import com.vfxcreator.studio.data.ExportProfile
import com.vfxcreator.studio.data.VideoCodec
import com.vfxcreator.studio.data.ProjectClip
import com.vfxcreator.studio.data.StudioLayer
import com.vfxcreator.studio.data.StudioKeyframe
import com.vfxcreator.studio.data.LayerType
import com.vfxcreator.studio.data.AudioMixSettings
import com.vfxcreator.studio.data.ProjectAudioClip
import com.vfxcreator.studio.engine.AudioEnvelope
import com.vfxcreator.studio.data.StudioTrack
import com.vfxcreator.studio.engine.AudioTrackEngine
import com.vfxcreator.studio.vfx.ChromaKeyEffect
import com.vfxcreator.studio.vfx.ParticleOverlay
import com.vfxcreator.studio.vfx.ParticleOverlaySettings
import com.vfxcreator.studio.vfx.MaskEffect
import com.vfxcreator.studio.vfx.MaskEffectSettings
import com.vfxcreator.studio.vfx.TransitionAlphaEffect
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.roundToInt
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

@UnstableApi
class TimelineExportManager(
    private val context: Context,
    private val onProgress: (Int) -> Unit,
    private val onCompleted: (Uri) -> Unit,
    private val onError: (String) -> Unit
) {
    private val progressHolder = ProgressHolder()
    private val worker = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var transformer: Transformer? = null
    private var outputFile: File? = null

    fun start(
        clips: List<ProjectClip>,
        effects: List<StudioEffect> = emptyList(),
        audioClips: List<ProjectAudioClip> = emptyList(),
        audioTracks: List<StudioTrack> = emptyList(),
        textLayers: List<StudioLayer> = emptyList(),
        keyframes: List<StudioKeyframe> = emptyList(),
        profile: ExportProfile = ExportProfile(),
        tracks: List<StudioTrack> = emptyList()
    ) {
        if (transformer != null) {
            onError("A timeline export is already running.")
            return
        }
        if (clips.isEmpty()) {
            onError("The timeline has no clips to export.")
            return
        }

        try {
            val renderProfile = profile.validate()
            val filter = effects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_FILTER_KEY }
            val filterEffects = filter?.let { TimelineVisualEffects.parseFilter(it.parametersJson) }
                ?.let { TimelineVisualEffects.buildVideoEffects(it.first, it.second) }
                ?: emptyList()
            val grade = effects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_GRADE_KEY }
                ?.let { TimelineVisualEffects.parseGradeFull(it.parametersJson) }
            val gradeEffects = grade?.let { TimelineVisualEffects.buildGradeVideoEffects(it.first, it.second, it.third) }
                ?: emptyList()
            val chromaKey = effects.firstOrNull { it.enabled && it.type == "global_chroma_key" }
                ?.let { ChromaKeyEffect.parseSettings(it.parametersJson) }
            val mask = effects.firstOrNull { it.enabled && it.type == "global_mask" }
                ?.let { MaskEffectSettings.parse(it.parametersJson) }
                ?.let { MaskEffect(it) }
            val videoEffects = filterEffects + gradeEffects + listOfNotNull(chromaKey, mask)
            val hiddenVideoTrackIndices = tracks
                .filter { it.type == com.vfxcreator.studio.data.TrackType.VIDEO && it.hidden }
                .map { it.index }
                .toSet()
            val renderClips = clips.filter { it.trackIndex !in hiddenVideoTrackIndices }
            require(renderClips.isNotEmpty()) { "All video tracks are hidden. Enable at least one video track before exporting." }
            val hiddenTrackIds = tracks.filter { it.hidden }.map { it.id }.toSet()
            val renderTextLayers = textLayers.filter { it.trackId !in hiddenTrackIds }
            val clipItems = renderClips.sortedWith(compareBy<ProjectClip> { it.trackIndex }.thenBy { it.timelineStartMs }).map { clip ->
                val sourceEnd = if (clip.sourceOutMs > clip.sourceInMs) {
                    clip.sourceOutMs
                } else {
                    readDuration(Uri.parse(clip.mediaUri))
                }
                require(sourceEnd > clip.sourceInMs) {
                    "A clip has an invalid duration or its media is unavailable."
                }
                val clipping = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.sourceInMs)
                    .setEndPositionMs(sourceEnd)
                    .build()
                val mediaItem = MediaItem.Builder()
                    .setUri(Uri.parse(clip.mediaUri))
                    .setClippingConfiguration(clipping)
                    .build()
                val speed = clip.speed.coerceIn(0.25f, 4f)
                val audioProcessors = mutableListOf<AudioProcessor>()
                val clipVideoEffects = mutableListOf<androidx.media3.common.Effect>()
                if (kotlin.math.abs(speed - 1f) > 0.0001f) {
                    val speedProvider = object : SpeedProvider {
                        override fun getSpeed(timeUs: Long): Float = speed
                        override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
                    }
                    val speedEffects = Effects.createExperimentalSpeedChangingEffect(speedProvider)
                    audioProcessors += speedEffects.first
                    clipVideoEffects += speedEffects.second
                }
                val volume = clip.volume.coerceIn(0f, 1f)
                if (volume < 0.9999f) {
                    audioProcessors += ConstantGainAudioProcessor(volume)
                }
                clipVideoEffects += videoEffects
                clipVideoEffects += Presentation.createForWidthAndHeight(
                    renderProfile.width,
                    renderProfile.height,
                    Presentation.LAYOUT_SCALE_TO_FIT
                )
                val overlays = mutableListOf<androidx.media3.effect.TextureOverlay>()
                renderTextLayers.filter { layer ->
                    (layer.type == LayerType.TEXT || layer.type == LayerType.STICKER) && layer.durationMs >= 0L
                }.forEach { layer ->
                    overlays += TimelineTextOverlay(
                        layer = layer,
                        keyframes = keyframes.filter { it.layerId == layer.id },
                        clipTimelineStartMs = clip.timelineStartMs
                    )
                }
                effects.asSequence()
                    .filter { it.enabled }
                    .mapNotNull { TimelineVisualEffects.parseTransition(it) }
                    .filter { transition ->
                        transition.type in setOf(
                            com.vfxcreator.studio.engine.TimelineTransitionType.FADE_BLACK,
                            com.vfxcreator.studio.engine.TimelineTransitionType.CROSS_DISSOLVE,
                            com.vfxcreator.studio.engine.TimelineTransitionType.WIPE_LEFT
                        ) && (transition.fromClipId == clip.id || transition.toClipId == clip.id)
                    }
                    .forEach { transition ->
                        val fromClip = clips.firstOrNull { it.id == transition.fromClipId }
                        val toClip = clips.firstOrNull { it.id == transition.toClipId }
                        if (fromClip != null && toClip != null) {
                            val boundaryMs = fromClip.timelineStartMs + fromClip.timelineDurationMs
                            if (transition.type == com.vfxcreator.studio.engine.TimelineTransitionType.FADE_BLACK) {
                                overlays += TimelineFadeOverlay(
                                    boundaryMs = boundaryMs,
                                    durationMs = transition.durationMs,
                                    clipTimelineStartMs = clip.timelineStartMs
                                )
                            } else if (
                                transition.type == com.vfxcreator.studio.engine.TimelineTransitionType.CROSS_DISSOLVE ||
                                transition.type == com.vfxcreator.studio.engine.TimelineTransitionType.WIPE_LEFT
                            ) {
                                val overlapStart = maxOf(fromClip.timelineStartMs, toClip.timelineStartMs)
                                val overlapEnd = minOf(
                                    fromClip.timelineStartMs + fromClip.timelineDurationMs,
                                    toClip.timelineStartMs + toClip.timelineDurationMs
                                )
                                val overlapDuration = (overlapEnd - overlapStart).coerceAtLeast(0L)
                                val duration = minOf(transition.durationMs, overlapDuration)
                                if (duration > 0L && (clip.id == fromClip.id || clip.id == toClip.id)) {
                                    val mode = if (transition.type == com.vfxcreator.studio.engine.TimelineTransitionType.WIPE_LEFT) {
                                        TransitionAlphaEffect.Mode.WIPE_LEFT
                                    } else {
                                        TransitionAlphaEffect.Mode.CROSS_DISSOLVE
                                    }
                                    clipVideoEffects += TransitionAlphaEffect(
                                        clipTimelineStartMs = clip.timelineStartMs,
                                        transitionStartMs = overlapEnd - duration,
                                        durationMs = duration,
                                        mode = mode,
                                        incoming = clip.id == toClip.id
                                    )
                                }
                            }
                        }
                    }
                val particleSettings = effects.firstOrNull { it.enabled && it.type == "global_particles" }
                    ?.let { ParticleOverlaySettings.parse(it.parametersJson) }
                if (particleSettings != null) {
                    overlays += ParticleOverlay(particleSettings, clip.timelineStartMs)
                }
                if (overlays.isNotEmpty()) clipVideoEffects += OverlayEffect(overlays)
                val editedItem = EditedMediaItem.Builder(mediaItem)
                    .setFrameRate(renderProfile.frameRate)
                    .setRemoveAudio(!renderProfile.includeAudio)
                    .setEffects(Effects(audioProcessors, clipVideoEffects))
                    .build()
                clip to editedItem
            }

            // Each video clip is a parallel composition sequence. This preserves its
            // timelineStartMs and allows overlapping clips on separate tracks to composite.
            val sequences = clipItems.map { (clip, editedItem) ->
                val sequenceBuilder = EditedMediaItemSequence.Builder()
                val startUs = Math.multiplyExact(clip.timelineStartMs.coerceAtLeast(0L), 1_000L)
                if (startUs > 0L) sequenceBuilder.addGap(startUs)
                sequenceBuilder.addItem(editedItem)
                sequenceBuilder.build()
            }.toMutableList()
            (if (renderProfile.includeAudio) AudioTrackEngine.exportableClips(audioClips, audioTracks) else emptyList())
                .forEach { clip ->
                    val sourceEnd = if (clip.sourceOutMs > clip.sourceInMs) {
                        clip.sourceOutMs
                    } else {
                        readDuration(Uri.parse(clip.mediaUri))
                    }
                    require(sourceEnd > clip.sourceInMs) {
                        "Audio clip ${clip.displayName} has an invalid duration or its media is unavailable."
                    }
                    val audioClipping = MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.sourceInMs)
                        .setEndPositionMs(sourceEnd)
                        .build()
                    val audioItem = MediaItem.Builder()
                        .setUri(Uri.parse(clip.mediaUri))
                        .setClippingConfiguration(audioClipping)
                        .build()
                    val audioProcessors = listOf<AudioProcessor>(
                        FadeEnvelopeAudioProcessor(
                            durationMs = clip.sourceDurationMs,
                            settings = AudioMixSettings(
                                gain = clip.volume,
                                fadeInMs = clip.fadeInMs,
                                fadeOutMs = clip.fadeOutMs,
                                muted = clip.muted
                            )
                        )
                    )
                    val editedAudioItem = EditedMediaItem.Builder(audioItem)
                        .setEffects(Effects(audioProcessors, emptyList()))
                        .build()
                    val audioSequenceBuilder = EditedMediaItemSequence.Builder()
                    if (clip.timelineStartMs > 0L) {
                        audioSequenceBuilder.addGap(Math.multiplyExact(clip.timelineStartMs, 1_000L))
                    }
                    audioSequenceBuilder.addItem(editedAudioItem)
                    sequences += audioSequenceBuilder.build()
                }

            val composition = Composition.Builder(sequences).build()
            val file = File(context.cacheDir, "vfx_timeline_${System.currentTimeMillis()}.mp4")
            outputFile = file

            val listener = object : Transformer.Listener {
                override fun onCompleted(
                    composition: Composition,
                    exportResult: ExportResult
                ) {
                    worker.execute {
                        try {
                            val name = "VFX_Timeline_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4"
                            val savedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                saveToMediaStore(file, name)
                            } else {
                                saveToAppMoviesFolder(file, name)
                            }
                            file.delete()
                            mainHandler.post {
                                transformer = null
                                outputFile = null
                                onProgress(100)
                                onCompleted(savedUri)
                            }
                        } catch (error: Exception) {
                            file.delete()
                            mainHandler.post {
                                transformer = null
                                outputFile = null
                                onError(error.localizedMessage ?: "Could not save the combined timeline.")
                            }
                        }
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    outputFile?.delete()
                    outputFile = null
                    transformer = null
                    this@TimelineExportManager.onError(
                        exportException.localizedMessage ?: "Timeline export failed."
                    )
                }
            }

            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder().setBitrate(renderProfile.videoBitrate).build()
                )
                .setRequestedAudioEncoderSettings(
                    AudioEncoderSettings.Builder().setBitrate(renderProfile.audioBitrate).build()
                )
                .setEnableFallback(true)
                .build()
            val videoMimeType = if (renderProfile.videoCodec == VideoCodec.HEVC) {
                MimeTypes.VIDEO_H265
            } else {
                MimeTypes.VIDEO_H264
            }
            transformer = Transformer.Builder(context)
                .setEncoderFactory(encoderFactory)
                .setVideoMimeType(videoMimeType)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(listener)
                .build()
            transformer?.start(composition, file.absolutePath)
        } catch (error: Exception) {
            outputFile?.delete()
            outputFile = null
            transformer = null
                onError(error.localizedMessage ?: "Could not start timeline export.")
        }
    }

    private fun readDuration(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            retriever.release()
        }
    }

    private fun saveToMediaStore(file: File, name: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/VFX Creator Studio")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val destination = context.contentResolver.insert(collection, values)
            ?: throw IllegalStateException("Could not create a gallery video entry.")
        try {
            context.contentResolver.openOutputStream(destination)?.use { output ->
                FileInputStream(file).use { input -> input.copyTo(output) }
            } ?: throw IllegalStateException("Could not open the gallery output.")
            val ready = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            context.contentResolver.update(destination, ready, null, null)
            return destination
        } catch (error: Exception) {
            context.contentResolver.delete(destination, null, null)
            throw error
        }
    }

    private fun saveToAppMoviesFolder(file: File, name: String): Uri {
        val folder = File(
            context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir,
            "VFX Creator Studio"
        )
        if (!folder.exists() && !folder.mkdirs()) {
            throw IllegalStateException("Could not create the app video folder.")
        }
        val destination = File(folder, name)
        FileInputStream(file).use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        }
        return Uri.fromFile(destination)
    }

    fun updateProgress() {
        val active = transformer ?: return
        if (active.getProgress(progressHolder) == Transformer.PROGRESS_STATE_AVAILABLE) {
            onProgress(progressHolder.progress.coerceIn(0, 100))
        }
    }

    fun cancel() {
        transformer?.cancel()
        transformer = null
        outputFile?.delete()
        outputFile = null
    }

    fun close() {
        cancel()
        worker.shutdown()
    }
}


/** Applies a constant per-clip gain to decoded PCM audio during Transformer export. */
private class ConstantGainAudioProcessor(private val gain: Float) : BaseAudioProcessor() {
    private val safeGain = gain.coerceIn(0f, 1f)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val output = replaceOutputBuffer(inputBuffer.remaining())
        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> {
                while (inputBuffer.remaining() >= 2) {
                    val sample = inputBuffer.short.toInt()
                    output.putShort((sample * safeGain).roundToInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                while (inputBuffer.remaining() >= 4) {
                    val sample = inputBuffer.float
                    output.putFloat((sample * safeGain).coerceIn(-1f, 1f))
                }
            }
        }
        output.flip()
    }
}


/** Applies clip gain and fade envelopes to decoded PCM samples during MP4 export. */
private class FadeEnvelopeAudioProcessor(
    private val durationMs: Long,
    private val settings: AudioMixSettings
) : BaseAudioProcessor() {
    private var processedFrames = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if ((inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
                inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) ||
            inputAudioFormat.sampleRate <= 0 || inputAudioFormat.channelCount <= 0
        ) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        processedFrames = 0L
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val channels = inputAudioFormat.channelCount
        val frameBytes = (if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) 2 else 4) * channels
        val completeBytes = inputBuffer.remaining() / frameBytes * frameBytes
        val output = replaceOutputBuffer(completeBytes)
        while (inputBuffer.remaining() >= frameBytes) {
            val timeMs = processedFrames * 1000L / inputAudioFormat.sampleRate
            val gain = AudioEnvelope.gainAt(timeMs, durationMs, settings)
            repeat(channels) {
                when (inputAudioFormat.encoding) {
                    C.ENCODING_PCM_16BIT -> {
                        val sample = inputBuffer.short.toInt()
                        output.putShort((sample * gain).roundToInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                    }
                    C.ENCODING_PCM_FLOAT -> {
                        val sample = inputBuffer.float
                        output.putFloat((sample * gain).coerceIn(-1f, 1f))
                    }
                }
            }
            processedFrames++
        }
        output.flip()
    }
}
