package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object ProofImageUtils {

    private const val MAX_DIMENSION_PX = 720
    private const val MAX_DATA_URI_CHARS = 220_000

    suspend fun encodeUriToDataUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver

            // Pass 1: Read bounds only
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: return@withContext null

            var sampleSize = 1
            val maxSide = maxOf(boundsOptions.outWidth, boundsOptions.outHeight)
            while (maxSide / sampleSize > MAX_DIMENSION_PX * 2) {
                sampleSize *= 2
            }

            // Pass 2: Decode sampled bitmap
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }
            val sampled = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext null

            val scaled = if (maxOf(sampled.width, sampled.height) > MAX_DIMENSION_PX) {
                val ratio = MAX_DIMENSION_PX.toFloat() / maxOf(sampled.width, sampled.height).toFloat()
                val targetW = (sampled.width * ratio).toInt().coerceAtLeast(1)
                val targetH = (sampled.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(sampled, targetW, targetH, true).also {
                    if (it != sampled) sampled.recycle()
                }
            } else {
                sampled
            }

            val qualities = listOf(72, 55, 40, 28)
            var result: String? = null
            for (q in qualities) {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, q, baos)
                val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                val candidate = "data:image/jpeg;base64,$encoded"
                if (candidate.length <= MAX_DATA_URI_CHARS) {
                    result = candidate
                    break
                }
            }
            scaled.recycle()
            result
        } catch (_: Exception) {
            null
        }
    }

    fun isImageDataUri(content: String): Boolean {
        return content.startsWith("data:image/") && content.contains(";base64,")
    }

    fun resolveProofImageModel(proofContent: String): Any? {
        val trimmed = proofContent.trim()
        if (trimmed.isBlank()) return null
        if (isImageDataUri(trimmed)) {
            return try {
                val base64Part = trimmed.substringAfter(";base64,")
                Base64.decode(base64Part, Base64.DEFAULT)
            } catch (_: Exception) {
                null
            }
        }
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return GoogleDriveUtils.formatImageUrl(trimmed)
        }
        return null
    }
}
