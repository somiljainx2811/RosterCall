package com.somil.rostercall

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.max

/** Decodes an image upright (EXIF applied) and no larger than maxDim on its long side. */
fun loadBitmap(maxDim: Int = 1280, open: () -> InputStream?): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
    var bmp = open()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
    val deg = runCatching {
        open()?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }
    }.getOrNull() ?: 0
    val long = max(bmp.width, bmp.height)
    val scale = if (long > maxDim) maxDim.toFloat() / long else 1f
    if (deg != 0 || scale < 1f) {
        val m = Matrix().apply { postRotate(deg.toFloat()); postScale(scale, scale) }
        bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }
    return bmp
}

fun loadBitmapFile(file: File, maxDim: Int = 1280): Bitmap? =
    loadBitmap(maxDim) { if (file.exists()) FileInputStream(file) else null }

fun saveJpeg(bmp: Bitmap, file: File, quality: Int = 92) {
    file.parentFile?.mkdirs()
    FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, quality, it) }
}
