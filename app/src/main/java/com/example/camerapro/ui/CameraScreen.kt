package com.example.camerapro.ui

import android.view.ViewGroup
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.camerapro.filter.CinematicFilter
import com.example.camerapro.filter.CinematicVignetteOverlay
import kotlinx.coroutines.launch

@Composable
fun CameraScreen(vm: CameraViewModel = viewModel()) {
    val lifecycle = LocalLifecycleOwner.current
    val mode by vm.mode.collectAsState()
    val busy by vm.busy.collectAsState()
    val recording by vm.recording.collectAsState()
    val elapsed by vm.elapsedMs.collectAsState()
    val filter by vm.filter.collectAsState()
    val toast by vm.toast.collectAsState()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(toast) { toast?.let { snack.showSnackbar(it); vm.consumeToast() } }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            },
            update = { pv ->
                val fps = if (mode == CameraMode.CINEMA) 24 else 30
                scope.launch { vm.controller.bind(lifecycle, pv, fps) }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (mode == CameraMode.CINEMA) {
            CinematicVignetteOverlay(Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(0.06f).background(Color.Black))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.06f).background(Color.Black))
        }

        if (recording) {
            Row(Modifier.align(Alignment.TopCenter).padding(top = 48.dp).background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(Color.Red, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(formatMs(elapsed), color = Color.White, fontSize = 14.sp)
            }
        }

        if (mode == CameraMode.CINEMA || mode == CameraMode.VIDEO) {
            LazyRow(Modifier.align(Alignment.BottomCenter).padding(bottom = 230.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
                items(CinematicFilter.entries) { f ->
                    Box(Modifier.background(if (filter == f) Color(0xFFFFD700) else Color.Black.copy(alpha = 0.4f), RoundedCornerShape(20.dp)).clickable { vm.setFilter(f) }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(f.displayName, color = if (filter == f) Color.Black else Color.White, fontSize = 13.sp)
                    }
                }
            }
        }

        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 140.dp).background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            ModeLabel("FOTO", mode == CameraMode.PHOTO) { vm.setMode(CameraMode.PHOTO) }
            ModeLabel("LIVE", mode == CameraMode.LIVE) { vm.setMode(CameraMode.LIVE) }
            ModeLabel("VIDEO", mode == CameraMode.VIDEO) { vm.setMode(CameraMode.VIDEO) }
            ModeLabel("CINEMA", mode == CameraMode.CINEMA) { vm.setMode(CameraMode.CINEMA) }
        }

        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp).size(84.dp).border(4.dp, Color.White, CircleShape).padding(6.dp).background(if (recording) Color.Red else Color.White, if (recording) RoundedCornerShape(8.dp) else CircleShape).clickable(enabled = !busy) { vm.shutter() })
            if (recording) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 61.dp).size(22.dp).background(Color.White, RoundedCornerShape(4.dp)))
        }

        if (busy) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        }

        SnackbarHost(hostState = snack, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 160.dp))
    }
}

@Composable
private fun ModeLabel(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(text = text, color = if (selected) Color(0xFFFFD700) else Color.White, fontSize = if (selected) 15.sp else 13.sp, modifier = Modifier.clickable { onClick() }.padding(6.dp))
}

private fun formatMs(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d".format(s / 60, s % 60)
}
