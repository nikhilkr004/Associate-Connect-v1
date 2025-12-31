package com.example.associateconnect.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

object ImageCompressor {

    /**
     * Compress image from URI and return a new URI pointing to the compressed file
     * @param context Application context
     * @param imageUri Original image URI
     * @param maxWidth Maximum width (default 800px for max compression)
     * @param maxHeight Maximum height (default 800px for max compression)
     * @param quality Compression quality 0-100 (default 60 for max compression)
     * @return URI of compressed image or null if failed
     */
    fun compressImage(
        context: Context,
        imageUri: Uri,
        maxWidth: Int = 800,
        maxHeight: Int = 800,
        quality: Int = 60
    ): Uri? {
        return try {
            // Read original bitmap
            val inputStream = context.contentResolver.openInputStream(imageUri)
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (originalBitmap == null) {
                Log.e("ImageCompressor", "Failed to decode bitmap")
                return imageUri
            }

            // Get image orientation
            val orientation = getImageOrientation(context, imageUri)

            // Resize bitmap
            val resizedBitmap = resizeBitmap(originalBitmap, maxWidth, maxHeight)

            // Rotate if needed
            val rotatedBitmap = rotateBitmap(resizedBitmap, orientation)

            // Compress to JPEG
            val compressedFile = createCompressedFile(context, rotatedBitmap, quality)

            // Clean up
            if (resizedBitmap != originalBitmap) resizedBitmap.recycle()
            if (rotatedBitmap != resizedBitmap) rotatedBitmap.recycle()
            originalBitmap.recycle()

            Uri.fromFile(compressedFile)
        } catch (e: Exception) {
            Log.e("ImageCompressor", "Compression failed: ${e.message}")
            imageUri // Return original URI on failure
        }
    }

    /**
     * Resize bitmap to fit within max dimensions while maintaining aspect ratio
     */
    private fun resizeBitmap(bitmap: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        if (width <= maxWidth && height <= maxHeight) {
            return bitmap // No resizing needed
        }

        val aspectRatio = width.toFloat() / height.toFloat()
        val newWidth: Int
        val newHeight: Int

        if (aspectRatio > 1) {
            // Landscape
            newWidth = maxWidth
            newHeight = (maxWidth / aspectRatio).toInt()
        } else {
            // Portrait or square
            newHeight = maxHeight
            newWidth = (maxHeight * aspectRatio).toInt()
        }

        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    /**
     * Get image orientation from EXIF data
     */
    private fun getImageOrientation(context: Context, imageUri: Uri): Int {
        return try {
            val inputStream = context.contentResolver.openInputStream(imageUri)
            val exif = ExifInterface(inputStream!!)
            inputStream.close()

            when (exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (e: IOException) {
            Log.e("ImageCompressor", "Failed to read EXIF: ${e.message}")
            0
        }
    }

    /**
     * Rotate bitmap by specified degrees
     */
    private fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap

        val matrix = Matrix()
        matrix.postRotate(degrees.toFloat())
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /**
     * Create compressed JPEG file
     */
    private fun createCompressedFile(context: Context, bitmap: Bitmap, quality: Int): File {
        val cacheDir = context.cacheDir
        val compressedFile = File(cacheDir, "compressed_${System.currentTimeMillis()}.jpg")

        val outputStream = FileOutputStream(compressedFile)
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
        outputStream.flush()
        outputStream.close()

        return compressedFile
    }

    /**
     * Get compressed file size in KB
     */
    fun getFileSizeKB(context: Context, uri: Uri): Long {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val size = inputStream?.available()?.toLong() ?: 0
            inputStream?.close()
            size / 1024
        } catch (e: Exception) {
            0
        }
    }

    /**
     * Compress image to ByteArray (useful for direct upload)
     */
    fun compressToByteArray(
        context: Context,
        imageUri: Uri,
        maxWidth: Int = 1024,
        maxHeight: Int = 1024,
        quality: Int = 80
    ): ByteArray? {
        return try {
            val inputStream = context.contentResolver.openInputStream(imageUri)
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (originalBitmap == null) return null

            val resizedBitmap = resizeBitmap(originalBitmap, maxWidth, maxHeight)
            val outputStream = ByteArrayOutputStream()
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)

            originalBitmap.recycle()
            if (resizedBitmap != originalBitmap) resizedBitmap.recycle()

            outputStream.toByteArray()
        } catch (e: Exception) {
            Log.e("ImageCompressor", "ByteArray compression failed: ${e.message}")
            null
        }
    }
}
