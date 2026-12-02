package com.example.camerapro.gallery

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import java.io.File

object GallerySaver {
    fun saveFileAsJpeg(ctx: Context, file: File): Boolean {
        return save(ctx, file, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/jpeg", "Pictures/CameraPro")
    }

    fun saveFileAsMp4(ctx: Context, file: File): Boolean {
        return save(ctx, file, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "video/mp4", "Movies/CameraPro")
    }

    private fun save(ctx: Context, file: File, collection: android.net.Uri, mime: String, dir: String): Boolean {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, dir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = ctx.contentResolver.insert(collection, values) ?: return false
            ctx.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            ctx.contentResolver.update(uri, values, null, null)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
