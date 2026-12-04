package com.example.camerapro.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Preview
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

@SuppressLint("MissingPermission")
@Composable
fun CameraScreen() {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(false) }
    
    // State UI
    var isRecording by remember { mutableStateOf(false) }
    var flashMode by remember { mutableStateOf(CaptureRequest.FLASH_MODE_OFF) }
    var isStabilizerOn by remember { mutableStateOf(true) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
        hasPermission = perms.values.all { it }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        } else {
            hasPermission = true
        }
    }

    if (!hasPermission) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text("Izin Kamera Dibutuhkan", color = Color.White)
        }
        return
    }

    // --- INIT CAMERA2 ---
    var cameraDevice: CameraDevice? by remember { mutableStateOf(null) }
    var captureSession: CameraCaptureSession? by remember { mutableStateOf(null) }
    var mediaRecorder: MediaRecorder? by remember { mutableStateOf(null) }
    var backgroundThread: HandlerThread? by remember { mutableStateOf(null) }
    var backgroundHandler: Handler? by remember { mutableStateOf(null) }
    val cameraId = "0"

    DisposableEffect(Unit) {
        backgroundThread = HandlerThread("CameraBackground").also { it.start() }
        backgroundHandler = Handler(backgroundThread!!.looper)
        onDispose {
            captureSession?.close()
            cameraDevice?.close()
            backgroundThread?.quitSafely()
        }
    }

    // Fungsi Ambil Foto
    fun takePhoto() {
        val device = cameraDevice ?: return
        val session = captureSession ?: return
        try {
            val characteristics = (context.getSystemService(Context.CAMERA_SERVICE) as CameraManager).getCameraCharacteristics(cameraId)
            val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val largest = map?.getOutputSizes(ImageFormat.JPEG)?.maxByOrNull { it.height * it.width } ?: return

            val imageReader = ImageReader.newInstance(largest.width, largest.height, ImageFormat.JPEG, 1)
            imageReader.setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage()
                val buffer = image.planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                
                // Simpan ke Galeri
                val name = "IMG_${System.currentTimeMillis()}.jpg"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CameraPro")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                context.contentResolver.openOutputStream(uri!!)?.use { it.write(bytes) }
                image.close()
                imageReader.close()
                Toast.makeText(context, "Foto tersimpan!", Toast.LENGTH_SHORT).show()
            }, backgroundHandler)

            val captureBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
            captureBuilder.addTarget(imageReader.surface)
            captureBuilder.set(CaptureRequest.FLASH_MODE, flashMode)
            session.capture(captureBuilder.build(), null, backgroundHandler)
            
        } catch (e: Exception) {
            Log.e("Camera2", "Gagal foto", e)
        }
    }

    // Fungsi Rekam Video
    fun startRecording() {
        val device = cameraDevice ?: return
        try {
            val file = File(context.getExternalFilesDir(null), "VID_${System.currentTimeMillis()}.mp4")
            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
            
            mediaRecorder?.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setOutputFile(file.absolutePath)
                setVideoEncodingBitRate(10000000) // 10Mbps untuk HD
                setVideoFrameRate(60)
                setVideoSize(1920, 1080)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                prepare()
            }

            val surface = mediaRecorder!!.surface
            val captureBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_RECORD)
            captureBuilder.addTarget(surface)
            captureBuilder.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, if(isStabilizerOn) CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON else CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF)

            device.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    captureSession = session
                    session.setRepeatingRequest(captureBuilder.build(), null, backgroundHandler)
                    mediaRecorder?.start()
                    isRecording = true
                }
                override fun onConfigureFailed(session: CameraCaptureSession) {}
            }, backgroundHandler)

        } catch (e: Exception) {
            Log.e("Camera2", "Gagal rekam", e)
            isRecording = false
        }
    }

    fun stopRecording() {
        mediaRecorder?.stop()
        mediaRecorder?.reset()
        mediaRecorder?.release()
        mediaRecorder = null
        isRecording = false
    }

    // --- UI LAYOUT ---
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                            val manager = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                            try {
                                manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                                    override fun onOpened(camera: CameraDevice) {
                                        cameraDevice = camera
                                        val surface = Surface(surfaceTexture)
                                        val captureBuilder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                                        captureBuilder.addTarget(surface)
                                        
                                        // STABILIZER DI PREVIEW
                                        if (isStabilizerOn) {
                                            captureBuilder.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON)
                                        }

                                        camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                                            override fun onConfigured(session: CameraCaptureSession) {
                                                captureSession = session
                                                session.setRepeatingRequest(captureBuilder.build(), null, backgroundHandler)
                                            }
                                            override fun onConfigureFailed(session: CameraCaptureSession) {}
                                        }, backgroundHandler)
                                    }
                                    override fun onDisconnected(camera: CameraDevice) { camera.close() }
                                    override fun onError(camera: CameraDevice, error: Int) { camera.close() }
                                }, backgroundHandler)
                            } catch (e: Exception) { Log.e("Camera2", "Gagal buka kamera", e) }
                        }
                        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = false
                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                    }
                })
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top Bar
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Flash: ${if(flashMode == CaptureRequest.FLASH_MODE_ON) "On" else "Off"}", color = Color.Yellow, modifier = Modifier.clickable {
                flashMode = if (flashMode == CaptureRequest.FLASH_MODE_ON) CaptureRequest.FLASH_MODE_OFF else CaptureRequest.FLASH_MODE_ON
            })
            Text("1080p 60fps", color = Color.White)
            Text("Stab: ${if(isStabilizerOn) "On" else "Off"}", color = if(isStabilizerOn) Color.Green else Color.Red, modifier = Modifier.clickable { isStabilizerOn = !isStabilizerOn })
        }

        // Bottom Controls
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(bottom = 20.dp)) {
                Text("FOTO", color = Color.White)
                Text("VIDEO", color = Color.White)
                Text("CINEMA", color = Color.White)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(80.dp).border(4.dp, Color.White, CircleShape).padding(6.dp)
                    .background(if (isRecording) Color.Red else Color.White, CircleShape)
                    .clickable {
                        if (isRecording) stopRecording() else {
                            // Logika sederhana: klik lama untuk video, klik pendek untuk foto
                            // Di sini kita buat tombol ini untuk foto dulu agar aman
                            takePhoto() 
                        }
                    }
            ) {
                if(isRecording) Box(Modifier.size(24.dp).background(Color.White))
            }
            Spacer(Modifier.height(10.dp))
            Text(if(isRecording) "Merekam..." else "Ketuk untuk Foto", color = Color.White)
        }
    }
}
