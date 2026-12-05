@file:OptIn(androidx.camera.core.ExperimentalGetImage::class)

package com.example.camerapro.camera

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

class CameraController(private val context: Context) {
    private var provider: ProcessCameraProvider? = null
    var imageCapture: ImageCapture? = null; private set
    var videoCapture: VideoCapture<Recorder>? = null; private set
    var camera: Camera? = null; private set
    private var activeRecording: Recording? = null
    var isStabilizationSupported = false; private set

    suspend fun bind(owner: LifecycleOwner, previewView: PreviewView) {
        val fut = ProcessCameraProvider.getInstance(context)
        provider = suspendCancellableCoroutine { c ->
            fut.addListener({ c.resume(fut.get()) }, ContextCompat.getMainExecutor(context))
        }
        
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }
            
        imageCapture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setFlashMode(ImageCapture.FLASH_MODE_AUTO)
            .build()
            
        val videoCap = VideoCapture.withOutput(
            Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.FHD)).build()
        )
        videoCapture = videoCap
        
        provider?.unbindAll()
        camera = provider!!.bindToLifecycle(
            owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture, videoCap
        )
        
        try {
            val cameraInfo = camera?.cameraInfo
            @Suppress("OPT_IN_USAGE")
if (cameraInfo != null && cameraInfo.isPreviewStabilizationSupported) { = true
            }
        } catch (e: Exception) { }
    }

    fun setStabilization(enabled: Boolean) {
        if (isStabilizationSupported) videoCapture?.setVideoStabilizationEnabled(enabled)
    }

    fun setFlashMode(mode: Int) {
        imageCapture?.flashMode = when (mode) {
            0 -> ImageCapture.FLASH_MODE_AUTO
            1 -> ImageCapture.FLASH_MODE_ON
            else -> ImageCapture.FLASH_MODE_OFF
        }
    }

    fun setZoom(zoomRatio: Float) {
        camera?.cameraControl?.setZoomRatio(zoomRatio)
    }
    fun getMaxZoom(): Float = camera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 1f
    fun getMinZoom(): Float = camera?.cameraInfo?.zoomState?.value?.minZoomRatio ?: 1f

    suspend fun takePhotoToGallery(): Uri? = suspendCancellableCoroutine { c ->
        val cap = imageCapture ?: return@suspendCancellableCoroutine c.resume(null)
        val name = "IMG_${System.currentTimeMillis()}.jpg"
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/CameraPro")
        }
        val outputOptions = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues
        ).build()

        cap.takePicture(outputOptions, ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    c.resume(outputFileResults.savedUri)
                }
                override fun onError(exception: ImageCaptureException) {
                    c.resume(null)
                }
            })
    }

    fun startRecordingToGallery(onStatus: (Long) -> Unit, onFinish: (Boolean, Uri?) -> Unit) {
        if (activeRecording != null) return
        val vc = videoCapture ?: run { onFinish(false, null); return }
        
        val name = "VID_${System.currentTimeMillis()}.mp4"
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/CameraPro")
        }
        val mediaStoreOutput = MediaStoreOutputOptions.Builder(
            context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(contentValues).build()

        val startTime = System.currentTimeMillis()
        activeRecording = vc.output.prepareRecording(context, mediaStoreOutput).withAudioEnabled()
            .start(ContextCompat.getMainExecutor(context)) { ev ->
                when (ev) {
                    is VideoRecordEvent.Status -> onStatus(System.currentTimeMillis() - startTime)
                    is VideoRecordEvent.Finalize -> { 
                        activeRecording = null
                        onFinish(!ev.hasError(), ev.outputResults.outputUri)
                    }
                    else -> {}
                }
            }
    }

    fun stopRecording() { 
        try { activeRecording?.stop() } catch (_: Exception) {} 
    }
}
