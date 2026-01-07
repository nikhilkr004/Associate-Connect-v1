package com.example.associateconnect.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.util.UUID

class StorageRepository(private val context: Context) {

    private val storageRef = FirebaseStorage.getInstance().reference

    fun uploadFile(uri: Uri, type: String, callback: (String?) -> Unit) {
        val path = if (type == "image") "chat_images/${UUID.randomUUID()}.jpg" else "chat_documents/${UUID.randomUUID()}_${getFileName(uri)}"
        val ref = storageRef.child(path)

        if (type == "image") {
            val data = compressImage(uri)
            if (data != null) {
                ref.putBytes(data)
                    .addOnSuccessListener {
                        ref.downloadUrl.addOnSuccessListener { uri -> callback(uri.toString()) }
                    }
                    .addOnFailureListener {
                        Log.e("StorageRepository", "Upload failed: ${it.message}")
                        callback(null)
                    }
            } else {
                callback(null)
            }
        } else {
            ref.putFile(uri)
                .addOnSuccessListener {
                    ref.downloadUrl.addOnSuccessListener { uri -> callback(uri.toString()) }
                }
                .addOnFailureListener {
                    Log.e("StorageRepository", "Upload failed: ${it.message}")
                    callback(null)
                }
        }
    }

    private fun compressImage(uri: Uri): ByteArray? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()
            
            // Resize bitmap to max 800x800 for better compression
            val maxSize = 800
            val width = bitmap.width
            val height = bitmap.height
            
            val resizedBitmap = if (width > maxSize || height > maxSize) {
                val aspectRatio = width.toFloat() / height.toFloat()
                val newWidth: Int
                val newHeight: Int
                
                if (aspectRatio > 1) {
                    newWidth = maxSize
                    newHeight = (maxSize / aspectRatio).toInt()
                } else {
                    newHeight = maxSize
                    newWidth = (maxSize * aspectRatio).toInt()
                }
                
                Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
            } else {
                bitmap
            }
            
            val outputStream = ByteArrayOutputStream()
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 60, outputStream) // Reduced from 60 to 60%
            
            if (resizedBitmap != bitmap) resizedBitmap.recycle()
            bitmap.recycle()
            
            outputStream.toByteArray()
        } catch (e: Exception) {
            Log.e("StorageRepository", "Compression failed: ${e.message}")
            null
        }
    }

    fun getFileName(uri: Uri): String {
        return try {
            var result: String? = null
            if (uri.scheme == "content") {
                val cursor = context.contentResolver.query(uri, null, null, null, null)
                try {
                    if (cursor != null && cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) {
                            result = cursor.getString(index)
                        }
                    }
                } finally {
                    cursor?.close()
                }
            }
            if (result == null) {
                result = uri.path
                val cut = result?.lastIndexOf('/')
                if (cut != null && cut != -1) {
                    result = result!!.substring(cut + 1)
                }
            }
            result ?: "document"
        } catch (e: Exception) {
            "document"
        }
    }

    suspend fun uploadAdvisorDocument(userId: String, uri: Uri, docType: String): com.example.associateconnect.utils.Resource<String> {
        return try {
            val fileName = "${docType}_${System.currentTimeMillis()}.pdf"
            val ref = storageRef.child("advisors/$userId/documents/$fileName")
            
            ref.putFile(uri).await()
            val downloadUrl = ref.downloadUrl.await()
            com.example.associateconnect.utils.Resource.Success(downloadUrl.toString())
        } catch (e: Exception) {
            com.example.associateconnect.utils.Resource.Error(e.message ?: "Upload failed")
        }
    }
    
    suspend fun uploadAdvisorProfileImage(userId: String, uri: Uri): com.example.associateconnect.utils.Resource<String> {
        return try {
            Log.d("StorageRepository", "🔄 Compressing profile image...")
            
            // Compress image
            val compressedData = compressImage(uri)
            if (compressedData == null) {
                Log.e("StorageRepository", "❌ Image compression failed")
                return com.example.associateconnect.utils.Resource.Error("Image compression failed")
            }
            
            Log.d("StorageRepository", "📤 Uploading to: advisors/$userId/profile.jpg")
            
            // Upload to advisors/{userId}/profile.jpg
            val ref = storageRef.child("advisors/$userId/profile.jpg")
            ref.putBytes(compressedData).await()
            
            // Get download URL
            val downloadUrl = ref.downloadUrl.await()
            
            Log.d("StorageRepository", "✅ Upload complete: ${downloadUrl.toString()}")
            com.example.associateconnect.utils.Resource.Success(downloadUrl.toString())
        } catch (e: Exception) {
            Log.e("StorageRepository", "❌ Profile image upload failed: ${e.message}", e)
            com.example.associateconnect.utils.Resource.Error(e.message ?: "Upload failed")
        }
    }

    suspend fun uploadAwardImage(userId: String, uri: Uri): com.example.associateconnect.utils.Resource<String> {
        return try {
            Log.d("StorageRepository", "🔄 Compressing award image...")
            val compressedData = compressImage(uri)
            if (compressedData == null) {
                return com.example.associateconnect.utils.Resource.Error("Image compression failed")
            }
            
            val fileName = "award_${UUID.randomUUID()}.jpg"
            val ref = storageRef.child("advisors/$userId/awards/$fileName")
            
            ref.putBytes(compressedData).await()
            val downloadUrl = ref.downloadUrl.await()
            
            com.example.associateconnect.utils.Resource.Success(downloadUrl.toString())
        } catch (e: Exception) {
             com.example.associateconnect.utils.Resource.Error(e.message ?: "Upload failed")
        }
    }
}
