package com.example.util

import java.util.UUID

/**
 * Shared validation and ID sanitization helpers matching firestore.rules constraints
 * so UI forms and repository writes validate identically before hitting Cloud Firestore.
 */
object CatalogValidation {
    private val VALID_FIRESTORE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun sanitizeFirestoreId(raw: String, fallbackPrefix: String = "prod"): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return "${fallbackPrefix}_${UUID.randomUUID().toString().take(8)}"
        }
        val replaced = trimmed
            .replace(Regex("[^a-zA-Z0-9_\\-]+"), "_")
            .trim('_')
            .take(120)
        return if (replaced.isNotBlank() && VALID_FIRESTORE_ID_REGEX.matches(replaced)) {
            replaced
        } else {
            "${fallbackPrefix}_${UUID.randomUUID().toString().take(8)}"
        }
    }

    fun isValidFirestoreId(id: String): Boolean {
        return id.isNotEmpty() && id.length <= 128 && VALID_FIRESTORE_ID_REGEX.matches(id)
    }

    fun isValidUpiVpa(vpa: String): Boolean {
        val trimmed = vpa.trim()
        return trimmed.length in 3..140 &&
            trimmed.contains("@") &&
            !trimmed.contains(" ") &&
            trimmed.substringBefore("@").isNotBlank() &&
            trimmed.substringAfter("@").isNotBlank()
    }

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.length in 5..160 && EMAIL_REGEX.matches(trimmed)
    }

    data class ValidatedProductInput(
        val productId: String,
        val title: String,
        val brand: String,
        val categoryId: String,
        val description: String,
        val badge: String,
        val denominationInr: Int,
        val sellingPriceInr: Int,
        val stockCount: Int,
        val promoOffer: String,
        val imageUrl: String
    )

    fun validateNewProduct(
        title: String,
        categoryId: String,
        brand: String,
        description: String,
        badge: String,
        originalPriceText: String,
        sellingPriceText: String,
        stockCountText: String,
        promoOffer: String,
        customProductId: String,
        imageUrl: String
    ): Result<ValidatedProductInput> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter a product title."))
        }
        val cleanBrand = brand.trim().ifBlank { cleanTitle.split(" ").firstOrNull().orEmpty().ifBlank { "RedeemHub" } }.take(100)
        val cleanCategoryId = sanitizeFirestoreId(categoryId.ifBlank { "cat_gaming" }, "cat")

        val orig = originalPriceText.trim().toIntOrNull()
            ?: return Result.failure(IllegalArgumentException("Enter a valid numeric Original MRP (₹)."))
        if (orig <= 0) {
            return Result.failure(IllegalArgumentException("Original MRP must be greater than ₹0."))
        }

        val sell = if (sellingPriceText.isBlank()) orig else sellingPriceText.trim().toIntOrNull()
            ?: return Result.failure(IllegalArgumentException("Enter a valid numeric Selling Price (₹)."))
        if (sell <= 0 || sell > orig) {
            return Result.failure(IllegalArgumentException("Selling Price must be between ₹1 and ₹$orig."))
        }

        val stock = if (stockCountText.isBlank()) 0 else stockCountText.trim().toIntOrNull()
            ?: return Result.failure(IllegalArgumentException("Stock count must be a valid whole number."))
        if (stock < 0) {
            return Result.failure(IllegalArgumentException("Stock count cannot be negative."))
        }

        val resolvedProductId = sanitizeFirestoreId(customProductId, "prod")
        if (!isValidFirestoreId(resolvedProductId)) {
            return Result.failure(IllegalArgumentException("Product ID may only contain letters, numbers, '-' or '_'."))
        }

        return Result.success(
            ValidatedProductInput(
                productId = resolvedProductId,
                title = cleanTitle,
                brand = cleanBrand,
                categoryId = cleanCategoryId,
                description = description.trim().take(1000),
                badge = badge.trim().ifBlank { "FEATURED" }.take(60),
                denominationInr = orig,
                sellingPriceInr = sell,
                stockCount = stock,
                promoOffer = promoOffer.ifBlank { "NONE" },
                imageUrl = imageUrl.trim().take(2000)
            )
        )
    }
}
