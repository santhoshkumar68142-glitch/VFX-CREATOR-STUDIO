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
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.vfxcreator.studio.data.StudioEffect
import com.vfxcreator.studio.engine.TimelineVisualEffects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.vfxcreator.studio.data.ProjectClip
import com.vfxcreator.studio.data.ProjectAudioClip
import com.vfxcreator.studio.data.StudioTrack
import com.vfxcreator.studio.data.TrackType
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.roundToInt
import java.io.FileInputStream
import java.io.RandomAccessFile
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
    private val auxiliaryFiles = mutableListOf<File>()

    fun start(
        clips: List<ProjectClip>,
        effects: List<StudioEffect> = emptyList(),
        audioClips: List<ProjectAudioClip> = emptyList(),
        audioTracks: List<StudioTrack> = emptyList()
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
            val filter = effects.firstOrNull { it.enabled && it.type == TimelineVisualEffects.GLOBAL_FILTER_KEY }
            val videoEffects = filter?.let { TimelineVisualEffects.parseFilter(it.parametersJson) }
                ?.let { TimelineVisualEffects.buildVideoEffects(it.first, it.second) }
                ?: emptyList()
            val editedItems = clips.sortedBy { it.timelineStartMs }.map { clip ->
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
                EditedMediaItem.Builder(mediaItem)
                    .setEffects(Effects(audioProcessors, clipVideoEffects))
                    .build()
            }

            val sequences = mutableListOf(EditedMediaItemSequence(editedItems))
            val activeAudioTrackIds = audioTracks
                .filter { it.type == TrackType.AUDIO && !it.muted }
                .map { it.id }
                .toSet()
            val silenceFiles = mutableMapOf<Long, File>()
            audioClips
                .filter { !it.muted && it.trackId in activeAudioTrackIds && it.volume > 0f }
                .sortedBy { it.timelineStartMs }
                .forEach { clip ->
                    val sourceEnd = if (clip.sourceOutMs > clip.sourceInMs) {
                        clip.sourceOutMs
                    } else {
                        readDuration(Uri.parse(clip.mediaUri))
                    }
                    require(sourceEnd > clip.sourceInMs) {
                        "Audio clip ${clip.displayName} has an invalid duration or its media is unavailable."
                    }
                    val sequenceItems = mutableListOf<EditedMediaItem>()
                    if (clip.timelineStartMs > 0L) {
                        val silence = silenceFiles.getOrPut(clip.timelineStartMs) {
                            createSilenceFile(clip.timelineStartMs)
                        }
                        sequenceItems += EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(silence))).build()
                    }
                    val audioClipping = MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.sourceInMs)
                        .setEndPositionMs(sourceEnd)
                        .build()
                    val audioItem = MediaItem.Builder()
                        .setUri(Uri.parse(clip.mediaUri))
                        .setClippingConfiguration(audioClipping)
                        .build()
                    val audioProcessors = if (clip.volume < 0.9999f) {
                        listOf<AudioProcessor>(ConstantGainAudioProcessor(clip.volume))
                    } else {
                        emptyList()
                    }
                    sequenceItems += EditedMediaItem.Builder(audioItem)
                        .setEffects(Effects(audioProcessors, emptyList()))
                        .build()
                    sequences += EditedMediaItemSequence.withAudioFrom(sequenceItems)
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
                                deleteAuxiliaryFiles()
                                onProgress(100)
                                onCompleted(savedUri)
                            }
                        } catch (error: Exception) {
                            file.delete()
                            mainHandler.post {
                                transformer = null
                                outputFile = null
                                deleteAuxiliaryFiles()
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
                    deleteAuxiliaryFiles()
                    this@TimelineExportManager.onError(
                        exportException.localizedMessage ?: "Timeline export failed."
                    )
                }
            }

            transformer = Transformer.Builder(context).addListener(listener).build()
            transformer?.start(composition, file.absolutePath)
        } catch (error: Exception) {
            outputFile?.delete()
            outputFile = null
            transformer = null
            deleteAuxiliaryFiles()
            onError(error.localizedMessage ?: "Could not start timeline export.")
        }
    }

    private fun createSilenceFile(durationMs: Long): File {
        val sampleRate = 44_100L
        val channels = 1
        val bitsPerSample = 16
        val frameCount = (durationMs.coerceAtLeast(0L) * sampleRate) / 1000L
        val dataSize = frameCount * channels * (bitsPerSample / 8)
        require(dataSize <= 0x7FFF_FFFFL) { "Audio timeline offset is too large to render." }

        val file = File(context.cacheDir, "vfx_silence_${durationMs}_${System.nanoTime()}.wav")
        RandomAccessFile(file, "rw").use { output ->
            fun writeAscii(value: String) = output.write(value.toByteArray(Charsets.US_ASCII))
            fun writeIntLe(value: Long) {
                output.write(value.toInt() and 0xFF)
                output.write((value shr 8).toInt() and 0xFF)
                output.write((value shr 16).toInt() and 0xFF)
                output.write((value shr 24).toInt() and 0xFF)
            }
            fun writeShortLe(value: Int) {
                output.write(value and 0xFF)
                output.write((value shr 8) and 0xFF)
            }

            writeAscii("RIFF")
            writeIntLe(36L + dataSize)
            writeAscii("WAVE")
            writeAscii("fmt ")
            writeIntLe(16L)
            writeShortLe(1)
            writeShortLe(channels)
            writeIntLe(sampleRate)
            writeIntLe(sampleRate * channels * bitsPerSample / 8)
            writeShortLe(channels * bitsPerSample / 8)
            writeShortLe(bitsPerSample)
            writeAscii("data")
            writeIntLe(dataSize)
            output.setLength(44L + dataSize)
        }
        auxiliaryFiles += file
        return file
    }

    private fun deleteAuxiliaryFiles() {
        auxiliaryFiles.forEach { it.delete() }
        auxiliaryFiles.clear()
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
        deleteAuxiliaryFiles()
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
