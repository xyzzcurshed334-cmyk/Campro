package com.example.camerapro.ui

import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

@Composable
fun CameraScreen(vm: CameraViewModel = viewModel()) {
    val lifecycle = LocalLifecycleOwner.current
    val mode by vm.mode.collectAsState()
    val isLiveOn by vm.isLivePhotoEnabled.collectAsState()
    val flashMode by vm.flashMode.collectAsState()
    val busy by vm.busy.collectAsState()
    val recording by vm.recording.collectAsState()
    val elapsed by vm.elapsedMs.collectAsState()
    val toast by vm.toast.collectAsState()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(toast) { toast?.let { snack.showSnackbar(it); vm.consumeToast() } }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // PREVIEW KAMERA
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            },
            update = { pv ->
                scope.launch { vm.controller.bind(lifecycle, pv) }
            },
            modifier = Modifier.fillMaxSize()
        )

        // TOP BAR
        Row(
            Modifier.align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 40.dp, start = 20.dp, end = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // TOMBOL FLASH (Kiri)
            Text(
                text = when(flashMode) {
                    FlashMode.AUTO -> "⚡ Auto"
                    FlashMode.ON -> "⚡ On"
                    FlashMode.OFF -> "⚡ Off"
                },
                color = if (flashMode == FlashMode.OFF) Color.Gray else Color.Yellow,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { vm.toggleFlash() }
            )

            // Indikator Resolusi (Tengah)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("1080p", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("60fps", color = Color.White, fontSize = 10.sp)
            }

            // TOGGLE LIVE PHOTO (Kanan)
            if (mode == CameraMode.PHOTO) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.Refresh,
                    contentDescription = "Live Photo Toggle",
                    tint = if (isLiveOn) Color.Yellow else Color.Gray,
                    modifier = Modifier
                        .size(28.dp)
                        .clickable { vm.toggleLivePhoto() }
                )
            } else {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
            }
        }

        // Timer Rekaman
        if (recording) {
            Row(
                Modifier.align(Alignment.TopCenter).padding(top = 100.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(10.dp).background(Color.Red, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(formatMs(elapsed), color = Color.White, fontSize = 14.sp)
            }
        }

        // BOTTOM CONTROLS
        Column(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Teks Mode Kamera
            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                modifier = Modifier.padding(bottom = 30.dp)
            ) {
                ModeText("FOTO", mode == CameraMode.PHOTO) { vm.setMode(CameraMode.PHOTO) }
                ModeText("VIDEO", mode == CameraMode.VIDEO) { vm.setMode(CameraMode.VIDEO) }
                ModeText("CINEMA", mode == CameraMode.CINEMA) { vm.setMode(CameraMode.CINEMA) }
            }

            // Baris Tombol Utama
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 30.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = "Galeri", tint = Color.White, modifier = Modifier.size(36.dp))

                // TOMBOL SHUTTER
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(80.dp)
                        .border(4.dp, Color.White, CircleShape)
                        .padding(6.dp)
                        .background(if (recording) Color.Red else Color.White, CircleShape)
                        .clickable(enabled = !busy) { vm.shutter() }
                ) {
                    if (recording) {
                        Box(Modifier.size(24.dp).background(Color.White, RoundedCornerShape(4.dp)))
                    }
                }

                Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Ganti Kamera", tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }

        if (busy) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        }

        SnackbarHost(hostState = snack, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 150.dp))
    }
}

@Composable
private fun ModeText(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (selected) Color.Yellow else Color.White,
        fontSize = 14.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier.clickable { onClick() }
    )
}

private fun formatMs(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d".format(s / 60, s % 60)
}
