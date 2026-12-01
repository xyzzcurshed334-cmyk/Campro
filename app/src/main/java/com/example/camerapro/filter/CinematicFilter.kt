package com.example.camerapro.filter

import android.graphics.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset

fun CinematicFilter.colorMatrix(): ColorMatrix = when (this) {
    CinematicFilter.NONE -> ColorMatrix()
    CinematicFilter.CINEMA -> ColorMatrix(floatArrayOf(1.08f, 0f, 0f, 0f, 5f, 0f, 0.98f, 0f, 0f, 3f, 0f, 0f, 1.06f, 0f, 8f, 0f, 0f, 0f, 1f, 0f))
    CinematicFilter.NOIR -> ColorMatrix().apply { setSaturation(0f) }
    CinematicFilter.VINTAGE -> ColorMatrix(floatArrayOf(1.10f, 0f, 0f, 0f, 10f, 0f, 0.96f, 0f, 0f, 5f, 0f, 0f, 0.82f, 0f, -5f, 0f, 0f, 0f, 1f, 0f))
    CinematicFilter.WARM -> ColorMatrix(floatArrayOf(1.12f, 0f, 0f, 0f, 8f, 0f, 1.02f, 0f, 0f, 2f, 0f, 0f, 0.90f, 0f, -3f, 0f, 0f, 0f, 1f, 0f))
}

fun applyFilter(bitmap: Bitmap, filter: CinematicFilter): Bitmap {
    if (filter == CinematicFilter.NONE) return bitmap
    val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(filter.colorMatrix()) }
    canvas.drawBitmap(bitmap, 0f, 0f, paint)
    return out
}

@Composable
fun CinematicVignetteOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(brush = androidx.compose.ui.graphics.Brush.radialGradient(
            colors = listOf(androidx.compose.ui.graphics.Color.Transparent, androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f)),
            center = Offset(size.width / 2, size.height / 2), radius = size.maxDimension * 0.75f
        ))
    }
}
