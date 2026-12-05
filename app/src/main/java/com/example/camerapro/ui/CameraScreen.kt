package com.example.camerapro.ui

import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

@Composable
fun CameraScreen(vm: CameraViewModel = viewModel()) {
    val lifecycle = LocalLifecycleOwner.current
    val mode by vm.mode.collectAsState()
    val zoom by vm.zoom.collectAsState()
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

        // TOP BAR: Indikator Zoom & Tombol Stabilizer
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Tombol Stabilizer (Hanya muncul jika HP support)
            if (vm.controller.isStabilizationSupported) {
                Text(
                    text = "Stab: ${if(isStabEnabled) "On" else "Off"}",
                    color = if(isStabEnabled) Color.Green else Color.Red,
                    modifier = Modifier.clickable { 
                        isStabEnabled = !isStabEnabled
                        vm.controller.setStabilization(isStabEnabled)
                    }
                )
            } else {
                Spacer(Modifier.width(1.dp)) // Placeholder jika tidak support
            }

            // Indikator Zoom
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(0.6f, 1f, 2f, 5f, 10f).forEach { z ->
                    Text(
                        text = "${z}x",
                        color = if (zoom == z) Color.Yellow else Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable { vm.setZoom(z) }
                    )
                }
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

            Box(
                Modifier.size(80.dp).border(4.dp, Color.White, CircleShape).padding(6.dp)
                    .background(Color.White, CircleShape)
                    .clickable { /* Logika jepret */ }
            )
        }
    }
}

@Composable
private fun ModeText(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(text = text, color = if (selected) Color.Yellow else Color.White, fontSize = 14.sp, modifier = Modifier.clickable { onClick() })
}
