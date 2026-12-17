package com.example.siaga.helpers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Copies user-selected images to compressed JPEG files (longest side max 1280px, quality 80)
 * in `cacheDir` so report uploads (`UC04`, `UC14`) stay fast and within server payload limits.
 */
object PhotoCompressionHelper {

    private const val MAX_DIMENSION_PX = 1280
    private const val JPEG_QUALITY = 80

    suspend fun compressUris(context: Context, uris: List<Uri>, maxCount: Int = 3): List<File> =
        withContext(Dispatchers.IO) {
            val uploadDir = File(context.cacheDir, "siaga_uploads").apply { mkdirs() }
            uris.take(maxCount).mapIndexedNotNull { index, uri ->
                compressSingle(context, uri, uploadDir, index)
            }
        }

    fun cleanupFiles(files: List<File>) {
        files.forEach { file ->
            try {
                if (file.exists()) file.delete()
            } catch (_: Exception) {
                // Best-effort temporary cache cleanup.
            }
        }
    }

    private fun compressSingle(context: Context, uri: Uri, dir: File, index: Int): File? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_DIMENSION_PX * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val oriented = applyExifRotation(context, uri, decoded)
        val scaled = scaleDownIfNeeded(oriented)
        if (oriented !== decoded) decoded.recycle()
        if (scaled !== oriented) oriented.recycle()

        val outFile = File(dir, "siaga_${System.currentTimeMillis()}_$index.jpg")
        return try {
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
            }
            outFile
        } catch (_: Exception) {
            null
        } finally {
            scaled.recycle()
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= MAX_DIMENSION_PX) return bitmap
        val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun applyExifRotation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val degrees = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
