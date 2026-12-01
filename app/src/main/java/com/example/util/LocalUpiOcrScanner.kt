package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.InputStream
import java.util.regex.Pattern
import kotlin.coroutines.resume

data class OcrScanResult(
    val isSuccess: Boolean,
    val detectedUtr: String? = null,
    val detectedApp: String? = null,
    val rawTextSnippet: String? = null,
    val errorMessage: String? = null
)

object LocalUpiOcrScanner {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /**
     * Extracts a 12-digit UPI UTR / Transaction ID from the user's selected screenshot.
     */
    suspend fun extractUtrFromScreenshot(context: Context, imageUri: Uri): OcrScanResult {
        val bitmap = loadBitmapFromUri(context, imageUri)
            ?: return OcrScanResult(
                isSuccess = false,
                errorMessage = "Could not load image from device storage."
            )

        return try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val visionText = suspendCancellableCoroutine { continuation ->
                recognizer.process(inputImage)
                    .addOnSuccessListener { text ->
                        if (continuation.isActive) continuation.resume(text)
                    }
                    .addOnFailureListener { e ->
                        if (continuation.isActive) continuation.resume(null)
                    }
            }

            val fullText = visionText?.text ?: ""
            findUtrInText(fullText)
        } catch (e: Exception) {
            OcrScanResult(
                isSuccess = false,
                errorMessage = "OCR processing encountered an issue: ${e.localizedMessage}"
            )
        }
    }

    /**
     * Analyzes extracted text using comprehensive UPI payment patterns
     */
    fun findUtrInText(text: String): OcrScanResult {
        if (text.isBlank()) {
            return OcrScanResult(
                isSuccess = false,
                errorMessage = "No readable text detected in screenshot."
            )
        }

        // Identify UPI App
        val detectedApp = when {
            text.contains("Google Pay", ignoreCase = true) || text.contains("GPay", ignoreCase = true) -> "Google Pay"
            text.contains("PhonePe", ignoreCase = true) -> "PhonePe"
            text.contains("Paytm", ignoreCase = true) -> "Paytm"
            text.contains("BHIM", ignoreCase = true) -> "BHIM UPI"
            text.contains("Cred", ignoreCase = true) -> "CRED"
            text.contains("Amazon Pay", ignoreCase = true) -> "Amazon Pay"
            else -> "UPI App"
        }

        // Pattern 1: Explicit labels with UTR or Transaction ID (alphanumeric 1 to 12 chars)
        val labeledRegex = Pattern.compile(
            "(?i)(?:utr|ref(?:erence)?(?:\\s*no)?|rrn|txn|trans(?:action)?(?:\\s*(?:id|reference))?|payment\\s*id|order\\s*id)[^0-9a-zA-Z]{0,5}([a-zA-Z0-9]{4,12})"
        )
        val labeledMatcher = labeledRegex.matcher(text)
        if (labeledMatcher.find()) {
            val utr = labeledMatcher.group(1)
            if (utr != null && utr.length in 1..12) {
                return OcrScanResult(
                    isSuccess = true,
                    detectedUtr = utr,
                    detectedApp = detectedApp,
                    rawTextSnippet = text.take(150)
                )
            }
        }

        // Pattern 2: Any standalone 12-digit or alphanumeric reference (up to 12 chars)
        val standaloneRegex = Pattern.compile("(?<![a-zA-Z0-9])([a-zA-Z0-9]{8,12})(?![a-zA-Z0-9])")
        val standaloneMatcher = standaloneRegex.matcher(text)
        val candidateUtrs = mutableListOf<String>()
        while (standaloneMatcher.find()) {
            standaloneMatcher.group(1)?.let { candidateUtrs.add(it) }
        }

        if (candidateUtrs.isNotEmpty()) {
            val valid = candidateUtrs.firstOrNull { candidate ->
                candidate.toSet().size > 2
            } ?: candidateUtrs.first()

            return OcrScanResult(
                isSuccess = true,
                detectedUtr = valid,
                detectedApp = detectedApp,
                rawTextSnippet = text.take(150)
            )
        }

        return OcrScanResult(
            isSuccess = false,
            detectedApp = detectedApp,
            rawTextSnippet = text.take(100),
            errorMessage = "UTR or Transaction ID not found in image text."
        )
    }

    private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        var inputStream: InputStream? = null
        return try {
            inputStream = context.contentResolver.openInputStream(uri)
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeStream(inputStream, null, options)
        } catch (e: Exception) {
            null
        } finally {
            inputStream?.close()
        }
    }
}
