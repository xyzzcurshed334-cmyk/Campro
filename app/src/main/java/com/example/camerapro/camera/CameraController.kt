package com.example.camerapro.camera

import android.content.Context
import android.util.Range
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
    val isRecording get() = activeRecording != null

    suspend fun bind(owner: LifecycleOwner, previewView: PreviewView, targetFps: Int = 30) {
        val fut = ProcessCameraProvider.getInstance(context)
        provider = suspendCancellableCoroutine { c ->
            fut.addListener({ c.resume(fut.get()) }, ContextCompat.getMainExecutor(context))
        }
        
        val preview = Preview.Builder()
            .setTargetFrameRate(Range(targetFps, targetFps))
            .build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            
        imageCapture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
            
        val videoCap = VideoCapture.withOutput(
            Recorder.Builder()
                .setQualitySelector(QualitySelector.from(Quality.FHD))
                .build()
        )
        videoCapture = videoCap
        
        provider?.unbindAll()
        val boundCamera = provider!!.bindToLifecycle(
            owner, 
            CameraSelector.DEFAULT_BACK_CAMERA, 
            preview, 
            imageCapture, 
            videoCap
        )
        camera = boundCamera

        // --- JURUS REFLECTION (ANTI ERROR COMPILE) ---
        try {
            val cameraInfo = boundCamera.cameraInfo
            // Panggil fungsi isPreviewStabilizationSupported secara paksa
            val isSupportedMethod = cameraInfo.javaClass.getMethod("isPreviewStabilizationSupported")
            val isSupported = isSupportedMethod.invoke(cameraInfo) as Boolean
            
            if (isSupported) {
                // Panggil fungsi setVideoStabilizationEnabled secara paksa
                val setEnabledMethod = videoCap.javaClass.getMethod("setVideoStabilizationEnabled", Boolean::class.java)
                setEnabledMethod.invoke(videoCap, true)
            }
        } catch (e: Exception) {
            // Jika HP tidak mendukung atau fungsi tidak ada, diamkan saja (tidak crash)
        }
    }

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

    suspend fun recordClipToFile(file: File, durationMs: Long): Boolean = suspendCancellableCoroutine { c ->
        val vc = videoCapture ?: return@suspendCancellableCoroutine c.resume(false)
        val opts = FileOutputOptions.Builder(file).build()
        var resumed = false
        fun done(v: Boolean) { if (!resumed) { resumed = true; c.resume(v) } }
        val rec = vc.output.prepareRecording(context, opts).start(ContextCompat.getMainExecutor(context)) { ev ->
            if (ev is VideoRecordEvent.Finalize) done(!ev.hasError())
        }
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            try { rec.stop() } catch (_: Exception) { done(false) }
        }, durationMs)
    }

    fun startRecording(file: File, onStatus: (Long) -> Unit, onFinish: (Boolean) -> Unit) {
        if (activeRecording != null) return
        val vc = videoCapture ?: run { onFinish(false); return }
        val opts = FileOutputOptions.Builder(file).build()
        val startTime = System.currentTimeMillis()
        
        activeRecording = vc.output.prepareRecording(context, opts)
            .withAudioEnabled()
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
