package com.example.camerapro.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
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
import com.example.camerapro.ui.LutFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume

class CameraController(private val context: Context) {
    private var provider: ProcessCameraProvider? = null
    var imageCapture: ImageCapture? = null; private set
    var videoCapture: VideoCapture<Recorder>? = null; private set
    var camera: Camera? = null; private set
    private var activeRecording: Recording? = null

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

    suspend fun takePhotoToGallery(lut: LutFilter): Uri? = suspendCancellableCoroutine { c ->
        val cap = imageCapture ?: return@suspendCancellableCoroutine c.resume(null)
        val name = "IMG_${System.currentTimeMillis()}.jpg"
        val tempFile = File(context.cacheDir, name)
        
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
        cap.takePicture(outputOptions, ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    // Jalankan di CoroutineScope(Dispatchers.IO) agar bisa memanggil suspend function
                    kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                        val finalUri = applyLutAndSave(tempFile, lut, name)
                        withContext(Dispatchers.Main) { c.resume(finalUri) }
                    }
                }
                override fun onError(exception: ImageCaptureException) {
                    c.resume(null)
                }
            })
    }

    private suspend fun applyLutAndSave(tempFile: File, lut: LutFilter, name: String): Uri? = withContext(Dispatchers.IO) {
        try {
            if (lut == LutFilter.NORMAL) {
                val bytes = tempFile.readBytes()
                tempFile.delete()
                return@withContext saveToGallery(bytes, name)
            }

            val original = BitmapFactory.decodeFile(tempFile.absolutePath)
            val width = original.width
            val height = original.height
            val filteredBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

            val canvas = Canvas(filteredBitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            val colorMatrix = when (lut) {
                LutFilter.CINEMA -> ColorMatrix(floatArrayOf(
                    1.1f, 0f, 0f, 0f, 5f,
                    0f, 1.0f, 0f, 0f, 0f,
                    0f, 0f, 1.2f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f))
                LutFilter.NOIR -> ColorMatrix().apply { setSaturation(0f) }
                LutFilter.VINTAGE -> ColorMatrix(floatArrayOf(
                    1.2f, 0f, 0f, 0f, 10f,
                    0f, 1.0f, 0f, 0f, 5f,
                    0f, 0f, 0.8f, 0f, -5f,
                    0f, 0f, 0f, 1f, 0f))
                LutFilter.WARM -> ColorMatrix(floatArrayOf(
                    1.3f, 0f, 0f, 0f, 10f,
                    0f, 1.1f, 0f, 0f, 5f,
                    0f, 0f, 0.9f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f))
                else -> ColorMatrix()
            }

            paint.colorFilter = ColorMatrixColorFilter(colorMatrix)
            canvas.drawBitmap(original, 0f, 0f, paint)

            val outputStream = ByteArrayOutputStream()
            filteredBitmap.compress(Bitmap.CompressFormat.JPEG, 95, outputStream)
            val finalBytes = outputStream.toByteArray()
            
            tempFile.delete()
            return@withContext saveToGallery(finalBytes, name)
        } catch (e: Exception) {
            e.printStackTrace()
            tempFile.delete()
            return@withContext null
        }
    }

    // Fungsi saveToGallery dipisah agar tidak memicu error suspend function
    private fun saveToGallery(bytes: ByteArray, name: String): Uri? {
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/CameraPro")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
        uri?.let {
            context.contentResolver.openOutputStream(it)?.use { stream ->
                stream.write(bytes)
            }
        }
        return uri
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
