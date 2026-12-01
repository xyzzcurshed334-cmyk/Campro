package com.example.camerapro.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camerapro.camera.CameraController
import com.example.camerapro.filter.CinematicFilter
import com.example.camerapro.filter.applyFilter
import com.example.camerapro.gallery.GallerySaver
import com.example.camerapro.live.MotionPhotoCapture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class CameraMode { PHOTO, LIVE, VIDEO, CINEMA }

class CameraViewModel(app: Application) : AndroidViewModel(app) {
    val controller = CameraController(app)
    private val liveCapture = MotionPhotoCapture(app, controller)
    private val _mode = MutableStateFlow(CameraMode.LIVE)
    val mode = _mode.asStateFlow()
    private val _filter = MutableStateFlow(CinematicFilter.NONE)
    val filter = _filter.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _recording = MutableStateFlow(false)
    val recording = _recording.asStateFlow()
    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs = _elapsedMs.asStateFlow()
    private val _toast = MutableStateFlow<String?>(null)
    val toast = _toast.asStateFlow()

    fun setMode(m: CameraMode) {
        if (_recording.value) stopVideo()
        _mode.value = m
        if (m == CameraMode.CINEMA && _filter.value == CinematicFilter.NONE) _filter.value = CinematicFilter.CINEMA
        if (m != CameraMode.CINEMA && m != CameraMode.VIDEO) _filter.value = CinematicFilter.NONE
    }

    fun setFilter(f: CinematicFilter) { _filter.value = f }

    fun shutter() {
        when (_mode.value) {
            CameraMode.PHOTO -> capturePhoto()
            CameraMode.LIVE -> captureLive()
            CameraMode.VIDEO, CameraMode.CINEMA -> toggleVideo()
        }
    }

    private fun capturePhoto() {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val ts = System.currentTimeMillis()
            val raw = File(getApplication<Application>().cacheDir, "photo_$ts.jpg")
            val ok = controller.takePhotoToFile(raw)
            if (ok) {
                val filtered = applyFilter(android.graphics.BitmapFactory.decodeFile(raw.absolutePath), _filter.value)
                val out = File(getApplication<Application>().cacheDir, "photoF_$ts.jpg")
                out.outputStream().use { filtered.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it) }
                val saved = GallerySaver.saveFileAsJpeg(getApplication(), out)
                raw.delete(); out.delete()
                _toast.value = if (saved) "Foto tersimpan" else "Gagal simpan"
            } else _toast.value = "Gagal ambil foto"
            _busy.value = false
        }
    }

    private fun captureLive() {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val ok = liveCapture.capture()
            _toast.value = if (ok) "Live Photo tersimpan" else "Gagal simpan"
            _busy.value = false
        }
    }

    private fun toggleVideo() { if (_recording.value) stopVideo() else startVideo() }

    private fun startVideo() {
        val ts = System.currentTimeMillis()
        val file = File(getApplication<Application>().cacheDir, "VID_$ts.mp4")
        controller.startRecording(file, { elapsed -> _elapsedMs.value = elapsed }, { success ->
            _recording.value = false; _elapsedMs.value = 0
            if (success) {
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    val saved = GallerySaver.saveFileAsMp4(getApplication(), file)
                    file.delete()
                    _toast.value = if (saved) "Video tersimpan" else "Gagal simpan"
                }
            } else _toast.value = "Rekaman gagal"
        })
        _recording.value = true
    }

    fun stopVideo() { if (_recording.value) controller.stopRecording() }
    fun consumeToast() { _toast.value = null }
}
