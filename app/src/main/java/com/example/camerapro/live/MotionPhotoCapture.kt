package com.example.camerapro.live

import android.content.Context
import com.example.camerapro.camera.CameraController
import com.example.camerapro.gallery.GallerySaver
import kotlinx.coroutines.*
import java.io.File

class MotionPhotoCapture(private val context: Context, private val controller: CameraController) {
    suspend fun capture(): Boolean = withContext(Dispatchers.IO) {
        val ts = System.currentTimeMillis()
        val cacheDir = File(context.cacheDir, "motion").apply { mkdirs() }
        val mp4 = File(cacheDir, "clip_$ts.mp4")
        val jpg = File(cacheDir, "still_$ts.jpg")
        val merged = File(cacheDir, "motion_$ts.jpg")

        val videoJob = async { controller.recordClipToFile(mp4, 1500L) }
        delay(350)
        val photoOk = controller.takePhotoToFile(jpg)
        val videoOk = videoJob.await()

        if (!photoOk || !videoOk) {
            if (photoOk) {
                val savedFallback = GallerySaver.saveFileAsJpeg(context, jpg)
                mp4.delete(); jpg.delete()
                return@withContext savedFallback
            }
            return@withContext false
        }

        val mergedOk = MotionPhotoMuxer.merge(jpg, mp4, merged)
        val resultFile = if (mergedOk) merged else jpg
        val saved = GallerySaver.saveFileAsJpeg(context, resultFile)
        
        runCatching { mp4.delete(); jpg.delete(); if (mergedOk) merged.delete() }
        return@withContext saved
    }
}
