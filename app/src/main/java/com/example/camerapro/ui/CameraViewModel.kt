package com.example.camerapro.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camerapro.camera.CameraController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class CameraMode { PHOTO, VIDEO, CINEMA }
enum class LutFilter { NORMAL, CINEMA, NOIR, VINTAGE, WARM }

class CameraViewModel(app: Application) : AndroidViewModel(app) {
    val controller = CameraController(app)
    
    private val _mode = MutableStateFlow(CameraMode.PHOTO)
    val mode = _mode.asStateFlow()
    
    private val _zoom = MutableStateFlow(1.0f)
    val zoom = _zoom.asStateFlow()

    private val _flashMode = MutableStateFlow(0)
    val flashMode = _flashMode.asStateFlow()

    private val _lutFilter = MutableStateFlow(LutFilter.NORMAL)
    val lutFilter = _lutFilter.asStateFlow()

    // State Tombol Live Photo
    private val _isLivePhotoEnabled = MutableStateFlow(false)
    val isLivePhotoEnabled = _isLivePhotoEnabled.asStateFlow()

    private val _lastMediaUri = MutableStateFlow<Uri?>(null)
    val lastMediaUri = _lastMediaUri.asStateFlow()

    private val _recording = MutableStateFlow(false)
    val recording = _recording.asStateFlow()
    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs = _elapsedMs.asStateFlow()

    fun setMode(m: CameraMode) { _mode.value = m }
    
    fun setZoom(z: Float) { 
        _zoom.value = z
        controller.setZoom(z) 
    }
    
    fun updateZoomFromPinch(factor: Float) {
        val newZoom = (_zoom.value * factor).coerceIn(controller.getMinZoom(), 10f)
        setZoom(newZoom)
    }

    fun toggleFlash() {
        _flashMode.value = (_flashMode.value + 1) % 3
        controller.setFlashMode(_flashMode.value)
    }

    fun setLut(lut: LutFilter) {
        _lutFilter.value = lut
    }

    // Fungsi Tombol Live Photo
    fun toggleLivePhoto() {
        _isLivePhotoEnabled.value = !_isLivePhotoEnabled.value
    }

    fun shutter() {
        if (_mode.value == CameraMode.PHOTO) {
            takePhoto()
        } else {
            toggleVideo()
        }
    }

    private fun takePhoto() {
        viewModelScope.launch {
            val uri = controller.takePhotoToGallery()
            if (uri != null) _lastMediaUri.value = uri
        }
    }

    private fun toggleVideo() {
        if (_recording.value) {
            controller.stopRecording()
        } else {
            controller.startRecordingToGallery(
                onStatus = { elapsed -> _elapsedMs.value = elapsed },
                onFinish = { success, uri ->
                    _recording.value = false
                    _elapsedMs.value = 0
                    if (success && uri != null) _lastMediaUri.value = uri
                }
            )
            _recording.value = true
        }
    }
}
