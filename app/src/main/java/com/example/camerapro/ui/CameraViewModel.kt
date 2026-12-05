package com.example.camerapro.ui

import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun CameraScreen(vm: CameraViewModel = viewModel()) {
    val lifecycle = LocalLifecycleOwner.current
    val mode by vm.mode.collectAsState()
    val zoom by vm.zoom.collectAsState()
    val flashMode by vm.flashMode.collectAsState()
    val isLiveOn by vm.isLivePhotoEnabled.collectAsState()
    val lastUri by vm.lastMediaUri.collectAsState()
    val recording by vm.recording.collectAsState()
    val elapsed by vm.elapsedMs.collectAsState()
    var isStabEnabled by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            },
            update = { pv -> scope.launch { vm.controller.bind(lifecycle, pv) } },
            modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                detectTransformGestures { _, _, zoomChange, _ -> vm.updateZoomFromPinch(zoomChange) }
            }
        )

        // TOP BAR
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Kiri: Flash & Stab
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = when(flashMode) { 0 -> "⚡ Auto"; 1 -> "⚡ On"; else -> "⚡ Off" },
                    color = if (flashMode == 2) Color.Gray else Color.Yellow,
                    modifier = Modifier.clickable { vm.toggleFlash() }
                )
                if (vm.controller.isStabilizationSupported) {
                    Text(
                        text = "Stab: ${if(isStabEnabled) "On" else "Off"}",
                        color = if(isStabEnabled) Color.Green else Color.Red,
                        modifier = Modifier.clickable { 
                            isStabEnabled = !isStabEnabled
                            vm.controller.setStabilization(isStabEnabled)
                        }
                    )
                }
            }

            // Tengah: Zoom
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(0.6f, 1f, 2f, 5f, 10f).forEach { z ->
                    Text("${z}x", color = if (zoom == z) Color.Yellow else Color.White, fontSize = 12.sp, modifier = Modifier.clickable { vm.setZoom(z) })
                }
            }

            // Kanan: Live Photo
            if (mode == CameraMode.PHOTO) {
                Text("LIVE", color = if(isLiveOn) Color.Yellow else Color.Gray, modifier = Modifier.clickable { vm.toggleLivePhoto() })
            } else { Spacer(Modifier.width(1.dp)) }
        }

        // Timer Rekaman
        if (recording) {
            Row(
                Modifier.align(Alignment.TopCenter).padding(top = 80.dp).background(Color.Red, RoundedCornerShape(8.dp)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("● ${elapsed/1000}s", color = Color.White)
            }
        }

        // BOTTOM CONTROLS
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp), modifier = Modifier.padding(bottom = 30.dp)) {
                ModeText("FOTO", mode == CameraMode.PHOTO) { vm.setMode(CameraMode.PHOTO) }
                ModeText("VIDEO", mode == CameraMode.VIDEO) { vm.setMode(CameraMode.VIDEO) }
                ModeText("CINEMA", mode == CameraMode.CINEMA) { vm.setMode(CameraMode.CINEMA) }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 30.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Thumbnail Galeri
                Box(Modifier.size(60.dp).clip(RoundedCornerShape(8.dp)).background(Color.DarkGray).border(2.dp, Color.White, RoundedCornerShape(8.dp))) {
                    if (lastUri != null) {
                        AsyncImage(model = lastUri, contentDescription = "Thumbnail", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }

                // Shutter Button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(80.dp).border(4.dp, Color.White, CircleShape).padding(6.dp)
                        .background(if (recording) Color.Red else Color.White, CircleShape)
                        .clickable { vm.shutter() }
                ) {
                    if (recording) Box(Modifier.size(24.dp).background(Color.White))
                }

                Spacer(Modifier.size(60.dp))
            }
        }
    }
}

@Composable
private fun ModeText(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(text = text, color = if (selected) Color.Yellow else Color.White, fontSize = 14.sp, modifier = Modifier.clickable { onClick() })
}
