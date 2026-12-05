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
