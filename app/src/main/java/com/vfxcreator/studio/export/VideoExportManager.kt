package com.vfxcreator.studio.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.common.util.UnstableApi
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

@UnstableApi
class VideoExportManager(
    private val context: Context,
    private val onProgress: (Int) -> Unit,
    private val onCompleted: (Uri) -> Unit,
    private val onError: (String) -> Unit
) {
    private val progressHolder = ProgressHolder()
    private val worker = Executors.newSingleThreadExecutor()
    private var transformer: Transformer? = null
    private var outputFile: File? = null

    fun start(inputUri: Uri, startMs: Long, endMs: Long) {
        if (transformer != null) {
            onError("An export is already running.")
            return
        }
        try {
            val clipping = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(startMs.coerceAtLeast(0L))
                .apply { if (endMs > 0L) setEndPositionMs(endMs) }
                .build()
            val mediaItem = MediaItem.Builder()
                .setUri(inputUri)
                .setClippingConfiguration(clipping)
                .build()
            val editedItem = EditedMediaItem.Builder(mediaItem).build()
            val file = File(context.cacheDir, "vfx_export_${System.currentTimeMillis()}.mp4")
            outputFile = file
            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                    worker.execute {
                        try {
                            val name = "VFX_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4"
                            val values = ContentValues().apply {
                                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/VFX Creator Studio")
                                    put(MediaStore.Video.Media.IS_PENDING, 1)
                                }
                            }
                            val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                            val destination = context.contentResolver.insert(collection, values)
                                ?: throw IllegalStateException("Could not create a gallery video entry.")
                            try {
                                context.contentResolver.openOutputStream(destination)?.use { output ->
                                    FileInputStream(file).use { input -> input.copyTo(output) }
                                } ?: throw IllegalStateException("Could not open the gallery output.")
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val ready = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                                    context.contentResolver.update(destination, ready, null, null)
                                }
                                file.delete()
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    transformer = null
                                    outputFile = null
                                    onProgress(100)
                                    onCompleted(destination)
                                }
                            } catch (error: Exception) {
                                context.contentResolver.delete(destination, null, null)
                                throw error
                            }
                        } catch (error: Exception) {
                            file.delete()
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                transformer = null
                                outputFile = null
                                onError(error.localizedMessage ?: "Could not save exported video.")
                            }
                        }
                    }
                }

                override fun onError(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    outputFile?.delete()
                    outputFile = null
                    transformer = null
                    onError(exportException.localizedMessage ?: "Video export failed.")
                }
            }
            transformer = Transformer.Builder(context).addListener(listener).build()
            transformer?.start(editedItem, file.absolutePath)
        } catch (error: Exception) {
            outputFile?.delete()
            outputFile = null
            transformer = null
            onError(error.localizedMessage ?: "Could not start video export.")
        }
    }

    fun updateProgress() {
        val active = transformer ?: return
        val state = active.getProgress(progressHolder)
        if (state == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(progressHolder.progress)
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
