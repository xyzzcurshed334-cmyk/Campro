package com.example.camerapro.ui

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
    val mode by vm.mode.collectAsState()
    val zoom by vm.zoom.collectAsState()
    val flashMode by vm.flashMode.collectAsState()
    val currentLut by vm.lutFilter.collectAsState()
    val isLiveOn by vm.isLivePhotoEnabled.collectAsState()
    val lastUri by vm.lastMediaUri.collectAsState()
    val recording by vm.recording.collectAsState()
    val elapsed by vm.elapsedMs.collectAsState()
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        
        // PREVIEW KAMERA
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

        // TOP BAR (Flash, Zoom, Live Photo)
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Tombol Flash
            Text(
                text = when(flashMode) { 0 -> "⚡ Auto"; 1 -> "⚡ On"; else -> "⚡ Off" },
                color = if (flashMode == 2) Color.Gray else Color.Yellow,
                modifier = Modifier.clickable { vm.toggleFlash() }
            )
            
            // Zoom (0.6x - 10x)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(0.6f, 1f, 2f, 5f, 10f).forEach { z ->
                    Text("${z}x", color = if (zoom == z) Color.Yellow else Color.White, fontSize = 12.sp, modifier = Modifier.clickable { vm.setZoom(z) })
                }
            }

            // Tombol Live Photo (Hanya di mode FOTO)
            if (mode == CameraMode.PHOTO) {
                Text("LIVE", color = if(isLiveOn) Color.Yellow else Color.Gray, modifier = Modifier.clickable { vm.toggleLivePhoto() })
            } else { Spacer(Modifier.width(20.dp)) }
        }

        // TIMER REKAMAN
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
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // SCROLLABLE LUT FILTER
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 20.dp)
            ) {
                items(LutFilter.entries) { lut ->
                    Box(
                        Modifier
                            .background(if (currentLut == lut) Color.Yellow else Color.DarkGray, RoundedCornerShape(20.dp))
                            .clickable { vm.setLut(lut) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(lut.name, color = if (currentLut == lut) Color.Black else Color.White, fontSize = 12.sp)
                    }
                }
            }

            // MODE TEXT (FOTO, VIDEO, CINEMA)
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp), modifier = Modifier.padding(bottom = 20.dp)) {
                ModeText("FOTO", mode == CameraMode.PHOTO) { vm.setMode(CameraMode.PHOTO) }
                ModeText("VIDEO", mode == CameraMode.VIDEO) { vm.setMode(CameraMode.VIDEO) }
                ModeText("CINEMA", mode == CameraMode.CINEMA) { vm.setMode(CameraMode.CINEMA) }
            }

            // SHUTTER & THUMBNAIL
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 30.dp),
                contentAlignment = Alignment.Center
            ) {
                // Thumbnail Galeri (Bisa Diklik)
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .size(60.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.DarkGray)
                        .border(2.dp, Color.White, RoundedCornerShape(8.dp))
                        .clickable {
                            // Perintah untuk membuka Galeri HP
                            if (lastUri != null) {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(lastUri, "image/*")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    // Jika video, coba buka sebagai video
                                    val videoIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(lastUri, "video/*")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(videoIntent)
                                }
                            }
                        }
                ) {
                    if (lastUri != null) {
                        AsyncImage(model = lastUri, contentDescription = "Thumbnail", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }

                // Shutter Button (Tengah)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(80.dp).border(4.dp, Color.White, CircleShape).padding(6.dp)
                        .background(if (recording) Color.Red else Color.White, CircleShape)
                        .clickable { vm.shutter() }
                ) {
                    if (recording) Box(Modifier.size(24.dp).background(Color.White))
                }
            }
        }
    }
}

@Composable
private fun ModeText(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(text = text, color = if (selected) Color.Yellow else Color.White, fontSize = 14.sp, modifier = Modifier.clickable { onClick() })
}
