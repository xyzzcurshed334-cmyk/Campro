package com.example.camerapro.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camerapro.camera.CameraController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class CameraMode { PHOTO, VIDEO, CINEMA }

class CameraViewModel(app: Application) : AndroidViewModel(app) {
    fun takePhoto() {
    viewModelScope.launch {
        val context = getApplication<Application>()
        val file = File(context.cacheDir, "photo_${System.currentTimeMillis()}.jpg")
        val success = controller.takePhotoToFile(file)
        
        if (success) {
            // Simpan ke Galeri via MediaStore
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CameraPro")
            }
            val uri = context.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            context.contentResolver.openOutputStream(uri!!)?.use { out ->
                file.inputStream().use { it.copyTo(out) }
            }
            file.delete()
            android.widget.Toast.makeText(context, "Foto tersimpan di Galeri!", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            android.widget.Toast.makeText(context, "Gagal mengambil foto", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    }
    val controller = CameraController(app)
    private val _mode = MutableStateFlow(CameraMode.PHOTO)
    val mode = _mode.asStateFlow()
    
    private val _zoom = MutableStateFlow(1.0f)
    val zoom = _zoom.asStateFlow()

    fun setMode(m: CameraMode) { _mode.value = m }
    
    fun setZoom(z: Float) {
        _zoom.value = z
        controller.setZoom(z)
    }
    
    fun updateZoomFromPinch(factor: Float) {
        val newZoom = (_zoom.value * factor).coerceIn(controller.getMinZoom(), 10f)
        setZoom(newZoom)
    }
}
