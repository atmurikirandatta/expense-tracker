package com.expensetracker.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max

/**
 * Imports a picked/captured bill photo: fixes EXIF rotation, downscales it so
 * the longest side is <= MAX_DIMENSION, compresses to JPEG, and stores a copy
 * under filesDir/bills/. The same bytes are sent to Gemini.
 */
class BillImageStore(private val context: Context) {

    class ImportedImage(val relativePath: String, val jpegBytes: ByteArray)

    fun newCameraCaptureUri(): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "capture-${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(context, AUTHORITY, file)
    }

    fun import(uri: Uri): ImportedImage {
        val bitmap = decodeDownscaled(uri)
        val bytes = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.toByteArray()
        }
        val dir = File(context.filesDir, "bills").apply { mkdirs() }
        val file = File(dir, "bill-${UUID.randomUUID()}.jpg")
        file.writeBytes(bytes)
        return ImportedImage("bills/${file.name}", bytes)
    }

    fun resolve(relativePath: String): File = File(context.filesDir, relativePath)

    private fun decodeDownscaled(uri: Uri): Bitmap {
        val resolver = context.contentResolver

        // A bounds-only decode always returns null; only the out* fields matter.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        (resolver.openInputStream(uri) ?: error("Could not open the selected image")).use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            error("This file is not a readable image")
        }

        var sampleSize = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= MAX_DIMENSION) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        var bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Could not read the selected image")

        val longest = max(bitmap.width, bitmap.height)
        if (longest > MAX_DIMENSION) {
            val scale = MAX_DIMENSION.toFloat() / longest
            bitmap = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        }

        // Best-effort: a photo with unreadable EXIF should still import, just unrotated.
        val rotation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
        if (rotation != 0f) {
            val matrix = Matrix().apply { postRotate(rotation) }
            bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }
        return bitmap
    }

    companion object {
        const val AUTHORITY = "com.expensetracker.fileprovider"
        private const val MAX_DIMENSION = 1536
        private const val JPEG_QUALITY = 85
    }
}
