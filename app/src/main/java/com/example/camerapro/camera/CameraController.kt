package com.example.camerapro.camera

import android.content.Context
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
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
    
    // Menyimpan status apakah HP mendukung stabilizer
    var isStabilizationSupported = false; private set
    val isRecording get() = activeRecording != null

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
        
        // Cek apakah HP mendukung stabilizer (TANPA BIKIN ERROR)
        try {
            val cameraInfo = camera?.cameraInfo
            if (cameraInfo != null && cameraInfo.isPreviewStabilizationSupported) {
                isStabilizationSupported = true
            }
        } catch (e: Exception) {
            isStabilizationSupported = false
        }
    }

    // Fungsi untuk menyalakan/mematikan stabilizer
    fun setStabilization(enabled: Boolean) {
        if (isStabilizationSupported) {
            videoCapture?.setVideoStabilizationEnabled(enabled)
        }
    }

    fun setZoom(zoomRatio: Float) {
        camera?.cameraControl?.setZoomRatio(zoomRatio)
    }
    
    fun getMaxZoom(): Float = camera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 1f
    fun getMinZoom(): Float = camera?.cameraInfo?.zoomState?.value?.minZoomRatio ?: 1f

    suspend fun takePhotoToFile(file: File): Boolean = suspendCancellableCoroutine { c ->
        val cap = imageCapture ?: return@suspendCancellableCoroutine c.resume(false)
        cap.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(), 
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(o: ImageCapture.OutputFileResults) { c.resume(true) }
                override fun onError(e: ImageCaptureException) { c.resume(false) }
            }
        )
    }

    fun startRecording(file: File, onStatus: (Long) -> Unit, onFinish: (Boolean) -> Unit) {
        if (activeRecording != null) return
        val vc = videoCapture ?: run { onFinish(false); return }
        val opts = FileOutputOptions.Builder(file).build()
        val startTime = System.currentTimeMillis()
        
        activeRecording = vc.output.prepareRecording(context, opts).withAudioEnabled()
            .start(ContextCompat.getMainExecutor(context)) { ev ->
                when (ev) {
                    is VideoRecordEvent.Status -> onStatus(System.currentTimeMillis() - startTime)
                    is VideoRecordEvent.Finalize -> { 
                        activeRecording = null
                        onFinish(!ev.hasError()) 
                    }
                    else -> {}
                }
            }
    }

    fun stopRecording() { 
        try { activeRecording?.stop() } catch (_: Exception) {} 
    }
}
