package com.example.util

object GoogleDriveUtils {

    /**
     * Extracts Google Drive file ID from various sharing formats and returns
     * a direct, streamable image URL for Coil/AsyncImage.
     */
    fun formatImageUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""

        // Case 1: https://drive.google.com/file/d/<FILE_ID>/view...
        if (trimmed.contains("drive.google.com/file/d/")) {
            val fileId = trimmed
                .substringAfter("drive.google.com/file/d/")
                .substringBefore("/")
                .substringBefore("?")
            if (fileId.isNotBlank()) {
                return "https://lh3.googleusercontent.com/d/$fileId"
            }
        }

        // Case 2: https://drive.google.com/open?id=<FILE_ID> or uc?id=<FILE_ID>
        if (trimmed.contains("drive.google.com/") && trimmed.contains("id=")) {
            val fileId = trimmed
                .substringAfter("id=")
                .substringBefore("&")
                .substringBefore("?")
            if (fileId.isNotBlank()) {
                return "https://lh3.googleusercontent.com/d/$fileId"
            }
        }

        // Case 3: Already in lh3 format
        if (trimmed.contains("lh3.googleusercontent.com/d/")) {
            return trimmed
        }

        // Case 4: Any standard web URL (Unsplash, Cloudinary, AWS S3, etc.)
        return trimmed
    }
}
